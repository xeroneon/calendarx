/**
 * Web-side device-token management (XER-860 / plan §2) behind the existing
 * cookie session (`authMiddleware` + `requireAuth` on `/api/tokens`).
 *
 * `GET /api/tokens` lists the signed-in account's device tokens so a lost
 * phone can be identified and revoked from the web UI. Listings never include
 * `tokenHash` or a raw token value. `DELETE /api/tokens/:id` revokes one token
 * owned by the caller (sets `revokedAt`); another account's id is a 404.
 */
import { Router, type Request, type Response } from 'express'
import { apiTokenStore } from '../api-tokens.js'
import { currentAuthUser } from '../auth.js'

export const tokensRouter = Router()

/** GET /api/tokens — the caller's device tokens (safe views only). */
tokensRouter.get('/', (req: Request, res: Response) => {
  const user = currentAuthUser(req)
  if (!user) {
    res.status(401).json({ ok: false, error: { code: 'auth_required', message: 'authentication required' } })
    return
  }
  res.json({ ok: true, data: { tokens: apiTokenStore.listForUser(user.id) } })
})

/** DELETE /api/tokens/:id — revoke one of the caller's device tokens. */
tokensRouter.delete('/:id', async (req: Request, res: Response) => {
  const user = currentAuthUser(req)
  if (!user) {
    res.status(401).json({ ok: false, error: { code: 'auth_required', message: 'authentication required' } })
    return
  }
  const entry = await apiTokenStore.revokeForUser(user.id, String(req.params.id))
  if (!entry) {
    res.status(404).json({ ok: false, error: { code: 'not_found', message: 'token not found' } })
    return
  }
  res.json({ ok: true, data: { revoked: true, id: entry.id } })
})
