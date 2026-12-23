/**
 * CalendarX /api/v1 auth routes (XER-860 / plan §2) — Bearer device tokens for
 * the native client.
 *
 * `POST /api/v1/auth/signup` and `POST /api/v1/auth/login` are public and mint
 * a device token returned ONCE in `{ ok: true, data: { user, token } }` (same
 * envelope and user shape as the cookie routes; no cookie is set here).
 * `POST /api/v1/auth/logout` and `GET /api/v1/me` are gated by the bearer
 * middleware in `bearer-auth.ts`.
 */
import { Router, type Request, type Response } from 'express'
import { authStore, currentAuthUser, type User } from '../auth.js'
import { apiTokenStore, TokenLimitError } from '../api-tokens.js'
import { bearerAuthMiddleware } from '../bearer-auth.js'
import { signupEnabled, validEmail, validPassword } from './auth.js'

const DEFAULT_LABEL = 'Unlabeled device'
const MAX_LABEL_LENGTH = 80

/** Label the device from an optional body field; never empty, bounded length. */
function deviceLabel(raw: unknown): string {
  if (typeof raw !== 'string') return DEFAULT_LABEL
  const trimmed = raw.trim()
  return trimmed ? trimmed.slice(0, MAX_LABEL_LENGTH) : DEFAULT_LABEL
}

function authError(res: Response, code: string, message: string, status = 400): void {
  res.status(status).json({ ok: false, error: { code, message } })
}

async function respondWithDeviceToken(res: Response, user: User, label: string, status: number): Promise<void> {
  try {
    const { token } = await apiTokenStore.create(user.id, label)
    res.status(status).json({ ok: true, data: { user: authStore.toAuthUser(user), token } })
  } catch (err) {
    if (err instanceof TokenLimitError) {
      authError(res, 'token_limit', err.message, 409)
      return
    }
    throw err
  }
}

export const authV1Router = Router()

/** POST /api/v1/auth/signup — create an account and mint a device token. */
authV1Router.post('/signup', async (req: Request, res: Response) => {
  if (!signupEnabled()) {
    authError(res, 'signup_disabled', 'public signup is disabled on this server', 403)
    return
  }
  const { email, password, label } = (req.body ?? {}) as { email?: string; password?: string; label?: string }
  if (!validEmail(email) || !validPassword(password)) {
    authError(res, 'invalid', 'a valid email and a password of 8+ characters are required')
    return
  }
  const norm = email.trim().toLowerCase()
  if (authStore.findByEmail(norm)) {
    authError(res, 'exists', 'an account with that email already exists', 409)
    return
  }
  const user = await authStore.createUser(norm, password)
  await respondWithDeviceToken(res, user, deviceLabel(label), 201)
})

/** POST /api/v1/auth/login — verify credentials and mint a device token. */
authV1Router.post('/login', async (req: Request, res: Response) => {
  const { email, password, label } = (req.body ?? {}) as { email?: string; password?: string; label?: string }
  if (typeof email !== 'string' || typeof password !== 'string' || !email || !password) {
    authError(res, 'invalid', 'email and password are required')
    return
  }
  const user = await authStore.verifyPassword(email, password)
  if (!user) {
    authError(res, 'bad_credentials', 'invalid email or password', 401)
    return
  }
  await respondWithDeviceToken(res, user, deviceLabel(label), 200)
})

/** POST /api/v1/auth/logout — revoke the caller's bearer token. */
authV1Router.post('/logout', bearerAuthMiddleware, async (req: Request, res: Response) => {
  const entry = req.apiToken
  if (entry) await apiTokenStore.revokeForUser(entry.userId, entry.id)
  res.json({ ok: true, data: { signedOut: true } })
})

export const meV1Router = Router()

/** GET /api/v1/me — the token's account plus the token's label/createdAt. */
meV1Router.get('/', bearerAuthMiddleware, (req: Request, res: Response) => {
  const user = currentAuthUser(req)
  const entry = req.apiToken
  if (!user || !entry) {
    authError(res, 'auth_required', 'authentication required', 401)
    return
  }
  res.json({
    ok: true,
    data: {
      user: authStore.toAuthUser(user),
      token: { label: entry.label, createdAt: entry.createdAt },
    },
  })
})
