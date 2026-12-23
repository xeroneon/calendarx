import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createHash } from 'node:crypto'
import { mkdtempSync, promises as fs } from 'node:fs'
import os from 'node:os'
import path from 'node:path'
import {
  apiTokenStore,
  LAST_USED_TOUCH_INTERVAL_MS,
  MAX_ACTIVE_TOKENS_PER_USER,
  TokenLimitError,
} from './api-tokens.js'

async function tokensFile(): Promise<string> {
  return path.join(process.env.CALENDARX_DATA_DIR as string, 'api-tokens.json')
}

beforeEach(async () => {
  vi.useRealTimers()
  process.env.CALENDARX_DATA_DIR = mkdtempSync(path.join(os.tmpdir(), 'cx-tokens-'))
  await apiTokenStore.resetAndLoad()
})

afterEach(() => {
  vi.useRealTimers()
})

describe('@calendarx/server — device API token store (XER-860)', () => {
  it('mints a 32-byte hex token and persists only its sha256 hash (0600 atomic file)', async () => {
    const { token, entry } = await apiTokenStore.create('user-hash', 'Pixel · Android')

    expect(token).toMatch(/^[0-9a-f]{64}$/)
    expect(entry.id).toMatch(/^tok_/)
    expect(entry.userId).toBe('user-hash')
    expect(entry.label).toBe('Pixel · Android')
    expect(entry.lastUsedAt).toBeNull()
    expect(entry.revokedAt).toBeNull()
    expect(entry.tokenHash).toBe(createHash('sha256').update(token).digest('hex'))
    expect(entry.tokenHash).not.toBe(token)

    const file = await tokensFile()
    const raw = await fs.readFile(file, 'utf8')
    const parsed = JSON.parse(raw) as { tokens: Array<Record<string, unknown>> }
    expect(Object.keys(parsed)).toEqual(['tokens'])
    expect(parsed.tokens).toHaveLength(1)
    expect(Object.keys(parsed.tokens[0] as object).sort()).toEqual(
      ['createdAt', 'id', 'label', 'lastUsedAt', 'revokedAt', 'tokenHash', 'userId'].sort(),
    )
    expect(parsed.tokens[0]?.tokenHash).toBe(entry.tokenHash)
    expect(raw).not.toContain(token)
    expect(parsed.tokens[0]).not.toHaveProperty('token')

    const stat = await fs.stat(file)
    expect(stat.mode & 0o777).toBe(0o600)
    await expect(fs.stat(`${file}.tmp`)).rejects.toMatchObject({ code: 'ENOENT' })
  })

  it('resolves valid tokens and touches lastUsedAt at most every 5 minutes, persisted across reload', async () => {
    vi.useFakeTimers()
    vi.setSystemTime(new Date('2026-01-01T00:00:00.000Z'))
    const { token } = await apiTokenStore.create('user-touch', 'Phone')

    const first = await apiTokenStore.resolve(token)
    expect(first?.lastUsedAt).toBe('2026-01-01T00:00:00.000Z')

    vi.setSystemTime(new Date(Date.parse('2026-01-01T00:00:00.000Z') + LAST_USED_TOUCH_INTERVAL_MS - 60_000))
    const early = await apiTokenStore.resolve(token)
    expect(early?.lastUsedAt).toBe('2026-01-01T00:00:00.000Z')

    vi.setSystemTime(new Date(Date.parse('2026-01-01T00:00:00.000Z') + LAST_USED_TOUCH_INTERVAL_MS + 60_000))
    const later = await apiTokenStore.resolve(token)
    expect(later?.lastUsedAt).toBe('2026-01-01T00:06:00.000Z')

    await apiTokenStore.resetAndLoad()
    const reloaded = await apiTokenStore.resolve(token)
    expect(reloaded).not.toBeNull()
    expect(reloaded?.lastUsedAt).toBe('2026-01-01T00:06:00.000Z')

    vi.useRealTimers()
    const raw = await fs.readFile(await tokensFile(), 'utf8')
    const parsed = JSON.parse(raw) as { tokens: Array<{ lastUsedAt: string | null }> }
    expect(parsed.tokens[0]?.lastUsedAt).toBe('2026-01-01T00:06:00.000Z')
  })

  it('rejects unknown and revoked tokens after revokeToken sets revokedAt', async () => {
    const { token, entry } = await apiTokenStore.create('user-revoke', 'Phone')
    expect(await apiTokenStore.resolve(token)).not.toBeNull()

    expect(await apiTokenStore.revokeToken(token)).toBe(true)
    expect(entry.revokedAt).not.toBeNull()
    expect(await apiTokenStore.resolve(token)).toBeNull()
    expect(await apiTokenStore.resolve('f'.repeat(64))).toBeNull()
    expect(await apiTokenStore.resolve(undefined)).toBeNull()
    expect(await apiTokenStore.revokeToken('f'.repeat(64))).toBe(false)

    // Revoking again is idempotent and keeps the original revokedAt.
    const revokedAt = entry.revokedAt
    expect(await apiTokenStore.revokeToken(token)).toBe(true)
    expect(entry.revokedAt).toBe(revokedAt)

    const raw = await fs.readFile(await tokensFile(), 'utf8')
    expect(raw).not.toContain(token)
    const parsed = JSON.parse(raw) as { tokens: Array<{ revokedAt: string | null; tokenHash: string }> }
    expect(parsed.tokens[0]?.revokedAt).not.toBeNull()
    expect(parsed.tokens[0]?.tokenHash).toBe(entry.tokenHash)
  })

  it('revokeForUser only revokes tokens owned by the caller (cross-user isolation)', async () => {
    const alice = await apiTokenStore.create('user-a', 'Alice phone')
    const bob = await apiTokenStore.create('user-b', 'Bob phone')

    // Bob cannot revoke Alice's token; Alice's token keeps working.
    expect(await apiTokenStore.revokeForUser('user-b', alice.entry.id)).toBeNull()
    expect(await apiTokenStore.resolve(alice.token)).not.toBeNull()
    // Alice can revoke her own token; Bob's stays live.
    expect(await apiTokenStore.revokeForUser('user-a', alice.entry.id)).not.toBeNull()
    expect(await apiTokenStore.resolve(alice.token)).toBeNull()
    expect(await apiTokenStore.revokeForUser('user-a', bob.entry.id)).toBeNull()
    expect(await apiTokenStore.resolve(bob.token)).not.toBeNull()
    expect(await apiTokenStore.revokeForUser('user-b', 'tok_missing')).toBeNull()
    expect(await apiTokenStore.revokeToken(bob.token)).toBe(true)
    expect(await apiTokenStore.resolve(bob.token)).toBeNull()
    // A second Alice token stays usable after revoking the first.
    const alice2 = await apiTokenStore.create('user-a', 'Alice tablet')
    expect(await apiTokenStore.resolve(alice2.token)).not.toBeNull()
    expect(await apiTokenStore.revokeForUser('user-b', alice2.entry.id)).toBeNull()
    expect(await apiTokenStore.resolve(alice2.token)).not.toBeNull()
  })

  it('caps active tokens at 20 per user; revoked tokens free a slot and other users are unaffected', async () => {
    const entries = []
    for (let i = 0; i < MAX_ACTIVE_TOKENS_PER_USER; i += 1) {
      entries.push((await apiTokenStore.create('user-cap', `Device ${i}`)).entry)
    }
    expect(apiTokenStore.activeCount('user-cap')).toBe(MAX_ACTIVE_TOKENS_PER_USER)

    await expect(apiTokenStore.create('user-cap', 'Overflow')).rejects.toBeInstanceOf(TokenLimitError)
    expect(apiTokenStore.listForUser('user-cap')).toHaveLength(MAX_ACTIVE_TOKENS_PER_USER)

    const other = await apiTokenStore.create('user-other', 'Other phone')
    expect(other.token).toMatch(/^[0-9a-f]{64}$/)

    const revoked = await apiTokenStore.revokeForUser('user-cap', entries[0]!.id)
    expect(revoked?.revokedAt).not.toBeNull()
    expect(apiTokenStore.activeCount('user-cap')).toBe(MAX_ACTIVE_TOKENS_PER_USER - 1)

    const replaced = await apiTokenStore.create('user-cap', 'Replacement')
    expect(replaced.token).toMatch(/^[0-9a-f]{64}$/)
    expect(apiTokenStore.activeCount('user-cap')).toBe(MAX_ACTIVE_TOKENS_PER_USER)
    expect(apiTokenStore.listForUser('user-cap')).toHaveLength(MAX_ACTIVE_TOKENS_PER_USER + 1)
  })

  it('lists only the caller tokens as safe views with no hash or raw token', async () => {
    const aliceA = await apiTokenStore.create('user-a', 'Phone A')
    const aliceB = await apiTokenStore.create('user-a', 'Phone B')
    await apiTokenStore.create('user-b', 'Bob phone')
    await apiTokenStore.revokeForUser('user-a', aliceA.entry.id)

    const views = apiTokenStore.listForUser('user-a')
    expect(views).toHaveLength(2)
    for (const view of views) {
      expect(Object.keys(view).sort()).toEqual(['createdAt', 'id', 'label', 'lastUsedAt', 'revokedAt'].sort())
    }
    const json = JSON.stringify(views)
    expect(json).not.toContain(aliceA.token)
    expect(json).not.toContain(aliceB.token)
    expect(json).not.toContain(aliceA.entry.tokenHash)
    expect(json).not.toContain(aliceB.entry.tokenHash)
    expect(json).not.toContain('tokenHash')
    expect(json).not.toContain('Bob phone')
    expect(views.find((v) => v.id === aliceA.entry.id)?.revokedAt).not.toBeNull()
    expect(views.find((v) => v.id === aliceB.entry.id)?.revokedAt).toBeNull()
  })
})
