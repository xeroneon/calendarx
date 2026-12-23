/**
 * Bearer-token gate for the /api/v1 surface (XER-860 / plan §2).
 *
 * Parses ONLY `Authorization: Bearer <token>` (never cookies or query params),
 * resolves the token through the hashed device-token store, and attaches the
 * owning account as `req.authUser` — the exact shape `currentAuthUser(req)` and
 * `requireAuth` already read. Missing/unknown/revoked tokens get the standard
 * `401 { ok: false, error: { code: 'auth_required' } }`.
 *
 * Mounted only on `/api/v1/*`; cookie `/api/*` keeps using `authMiddleware`.
 */
import type { NextFunction, Request, Response } from 'express'
import { authStore } from './auth.js'
import { apiTokenStore, type ApiTokenEntry } from './api-tokens.js'

/** Extract the token from an `Authorization: Bearer <token>` header only. */
export function bearerTokenFrom(req: Request): string | undefined {
  const header = req.headers.authorization
  if (typeof header !== 'string') return undefined
  const match = /^Bearer\s+(\S+)$/.exec(header.trim())
  return match?.[1]
}

/** Express middleware: require a valid device bearer token (401 otherwise). */
export async function bearerAuthMiddleware(req: Request, res: Response, next: NextFunction): Promise<void> {
  try {
    const entry = await apiTokenStore.resolve(bearerTokenFrom(req))
    const user = entry ? authStore.findById(entry.userId) : null
    if (!entry || !user) {
      res.status(401).json({ ok: false, error: { code: 'auth_required', message: 'authentication required' } })
      return
    }
    req.authUser = user
    req.apiToken = entry
    next()
  } catch (err) {
    next(err)
  }
}

/* eslint-disable @typescript-eslint/no-namespace */
declare global {
  namespace Express {
    interface Request {
      /** Device token resolved by the /api/v1 bearer middleware. */
      apiToken?: ApiTokenEntry
    }
  }
}
/* eslint-enable @typescript-eslint/no-namespace */
