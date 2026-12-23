/**
 * CalendarX device API tokens (XER-860 / plan §2).
 *
 * Long-lived per-device bearer tokens for the native client. Same persistence
 * pattern as the auth + connection stores: `api-tokens.json` in
 * `CALENDARX_DATA_DIR` (mode 0600, atomic tmp+rename), envelope
 * `{ tokens: [...] }`. Only `sha256(token)` is stored — the raw token is
 * returned once by `create()` and never persisted or logged.
 *
 * Entries: `{ id, userId, label, tokenHash, createdAt, lastUsedAt, revokedAt }`.
 * Revoking sets `revokedAt` (entries stay on disk for audit); lookups reject
 * revoked and unknown tokens. `lastUsedAt` is touched at most every ~5 minutes
 * so an authenticated request does not rewrite the file every time.
 */
import { createHash, randomBytes, randomUUID } from 'node:crypto'
import { promises as fs } from 'node:fs'
import path from 'node:path'

/** Maximum number of active (non-revoked) device tokens per account. */
export const MAX_ACTIVE_TOKENS_PER_USER = 20
/** Minimum interval between `lastUsedAt` writes for a token. */
export const LAST_USED_TOUCH_INTERVAL_MS = 5 * 60 * 1000

export interface ApiTokenEntry {
  id: string
  userId: string
  label: string
  tokenHash: string
  createdAt: string
  lastUsedAt: string | null
  revokedAt: string | null
}

/** Public view of a device token — never includes `tokenHash` or the raw value. */
export interface ApiTokenView {
  id: string
  label: string
  createdAt: string
  lastUsedAt: string | null
  revokedAt: string | null
}

export interface CreatedApiToken {
  /** Raw bearer token — returned only once, at creation. */
  token: string
  entry: ApiTokenEntry
}

/** Raised when a user already holds the maximum number of active tokens. */
export class TokenLimitError extends Error {
  constructor(limit: number = MAX_ACTIVE_TOKENS_PER_USER) {
    super(`too many active device tokens (max ${limit})`)
    this.name = 'TokenLimitError'
  }
}

interface PersistedShape {
  tokens: ApiTokenEntry[]
}

function dataDir(): string {
  return process.env.CALENDARX_DATA_DIR ?? path.join(process.cwd(), '.data')
}

function sha256(s: string): string {
  return createHash('sha256').update(s).digest('hex')
}

export function toApiTokenView(entry: ApiTokenEntry): ApiTokenView {
  return {
    id: entry.id,
    label: entry.label,
    createdAt: entry.createdAt,
    lastUsedAt: entry.lastUsedAt,
    revokedAt: entry.revokedAt,
  }
}

export class ApiTokenStore {
  private byId = new Map<string, ApiTokenEntry>()
  private byHash = new Map<string, ApiTokenEntry>()
  private get file(): string {
    return path.join(dataDir(), 'api-tokens.json')
  }

  async load(): Promise<void> {
    try {
      const raw = await fs.readFile(this.file, 'utf8')
      const data = JSON.parse(raw) as PersistedShape
      this.byId.clear()
      this.byHash.clear()
      for (const t of data.tokens ?? []) {
        if (!t?.id || !t?.userId || !t?.tokenHash) continue
        const entry: ApiTokenEntry = {
          id: t.id,
          userId: t.userId,
          label: t.label ?? '',
          tokenHash: t.tokenHash,
          createdAt: t.createdAt ?? new Date(0).toISOString(),
          lastUsedAt: t.lastUsedAt ?? null,
          revokedAt: t.revokedAt ?? null,
        }
        this.byId.set(entry.id, entry)
        this.byHash.set(entry.tokenHash, entry)
      }
    } catch (err) {
      // Nonexistent or corrupt store → start empty (first run / migrate).
      if ((err as NodeJS.ErrnoException).code === 'ENOENT') return
      console.warn(`[api-tokens] could not load ${this.file}: ${(err as Error).message}`)
    }
  }

  private async persist(): Promise<void> {
    try {
      await fs.mkdir(path.dirname(this.file), { recursive: true })
      const out: PersistedShape = { tokens: [...this.byId.values()] }
      // Atomic write: temp file + rename so a concurrent/restarting reader
      // never sees a partially-written (torn) api-tokens.json.
      const tmp = `${this.file}.tmp`
      await fs.writeFile(tmp, JSON.stringify(out, null, 2), { mode: 0o600 })
      await fs.rename(tmp, this.file)
    } catch (err) {
      console.warn(`[api-tokens] could not persist ${this.file}: ${(err as Error).message}`)
    }
  }

  /** Test hook: drop in-memory tokens and reload from the data dir. */
  async resetAndLoad(): Promise<void> {
    this.byId.clear()
    this.byHash.clear()
    await this.load()
  }

  /** Number of non-revoked device tokens for an account. */
  activeCount(userId: string): number {
    let count = 0
    for (const t of this.byId.values()) {
      if (t.userId === userId && !t.revokedAt) count += 1
    }
    return count
  }

  /** Mint a new device token. Throws `TokenLimitError` at the per-user cap. */
  async create(userId: string, label: string): Promise<CreatedApiToken> {
    if (this.activeCount(userId) >= MAX_ACTIVE_TOKENS_PER_USER) throw new TokenLimitError()
    const token = randomBytes(32).toString('hex')
    const entry: ApiTokenEntry = {
      id: `tok_${randomUUID()}`,
      userId,
      label,
      tokenHash: sha256(token),
      createdAt: new Date().toISOString(),
      lastUsedAt: null,
      revokedAt: null,
    }
    this.byId.set(entry.id, entry)
    this.byHash.set(entry.tokenHash, entry)
    await this.persist()
    return { token, entry }
  }

  /**
   * Resolve a raw bearer token to its entry (unknown/revoked → null). Touches
   * `lastUsedAt` at most once per `LAST_USED_TOUCH_INTERVAL_MS`.
   */
  async resolve(token: string | undefined): Promise<ApiTokenEntry | null> {
    if (!token) return null
    const entry = this.byHash.get(sha256(token))
    if (!entry || entry.revokedAt) return null
    const now = Date.now()
    const last = entry.lastUsedAt ? Date.parse(entry.lastUsedAt) : Number.NaN
    if (!Number.isFinite(last) || now - last >= LAST_USED_TOUCH_INTERVAL_MS) {
      entry.lastUsedAt = new Date(now).toISOString()
      await this.persist()
    }
    return entry
  }

  /** Safe listings for an account (newest first); never includes hashes or raw values. */
  listForUser(userId: string): ApiTokenView[] {
    return [...this.byId.values()]
      .filter((t) => t.userId === userId)
      .sort((a, b) => b.createdAt.localeCompare(a.createdAt) || a.id.localeCompare(b.id))
      .map(toApiTokenView)
  }

  /**
   * Revoke one token owned by `userId` (idempotent). Returns the entry (with
   * `revokedAt`) or null when the token is unknown or belongs to another user.
   */
  async revokeForUser(userId: string, id: string): Promise<ApiTokenEntry | null> {
    const entry = this.byId.get(id)
    if (!entry || entry.userId !== userId) return null
    if (!entry.revokedAt) {
      entry.revokedAt = new Date().toISOString()
      await this.persist()
    }
    return entry
  }

  /** Revoke by raw token (bearer logout). Unknown tokens return false. */
  async revokeToken(token: string | undefined): Promise<boolean> {
    if (!token) return false
    const entry = this.byHash.get(sha256(token))
    if (!entry) return false
    if (!entry.revokedAt) {
      entry.revokedAt = new Date().toISOString()
      await this.persist()
    }
    return true
  }
}

export const apiTokenStore = new ApiTokenStore()
