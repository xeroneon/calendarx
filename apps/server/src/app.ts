/**
 * CalendarX server bootstrap — thin CalDAV proxy app.
 */
import express, { type Express, type Request, type Response } from 'express'
import cors from 'cors'
import { pino } from 'pino'
import { pinoHttp } from 'pino-http'
import { authRouter } from './routes/auth.js'
import { authV1Router, meV1Router } from './routes/auth-v1.js'
import { tokensRouter } from './routes/tokens.js'
import { authMiddleware, requireAuth } from './auth.js'
import { bearerAuthMiddleware } from './bearer-auth.js'
import { connectionRouter, calendarRouter, sweepAllSubscribedUsers } from './routes/calendar-and-connections.js'
import { pushRouter } from './routes/push.js'
import { geocodeRouter } from './routes/geocode.js'

const VERSION = '0.1.0'

function buildApp(silent = false): Express {
  const app = express()
  app.disable('x-powered-by')
  const requestLogger = silent
    ? pino({ enabled: false })
    : pino({
        // Never log credentials: bearer tokens, cookie session tokens, or
        // response Set-Cookie headers (plan §10 risk 4).
        redact: {
          paths: ['req.headers.authorization', 'req.headers.cookie', 'res.headers["set-cookie"]'],
          censor: '[redacted]',
        },
      })
  app.use(pinoHttp({ logger: requestLogger }))
  app.use(cors())
  app.use(express.json({ limit: '10mb' }))

  // Public health + info.
  const health = (_req: Request, res: Response): void => {
    res.json({
      ok: true,
      data: { service: 'server', name: 'calendarx', version: VERSION, status: 'ok' },
    })
  }
  app.get('/api/health', health)
  app.get('/api/v1/health', health)

  // Bearer-token /api/v1 surface for the native client (XER-860 / plan §2).
  // Only `Authorization: Bearer <token>` is parsed here; cookies are never
  // consulted. The existing routers are reused verbatim under the new prefix.
  app.use('/api/v1/auth', authV1Router)
  app.use('/api/v1/me', meV1Router)
  app.use('/api/v1/connections', bearerAuthMiddleware, requireAuth, connectionRouter)
  app.use('/api/v1/calendar', bearerAuthMiddleware, requireAuth, calendarRouter)
  app.use('/api/v1/push', bearerAuthMiddleware, requireAuth, pushRouter)
  app.use('/api/v1/geocode', bearerAuthMiddleware, requireAuth, geocodeRouter)

  // Cookie /api/* surface — unchanged byte-for-byte for the web/PWA. Cookie
  // auth is mounted per route so it can never apply to /api/v1.
  app.use('/api/auth', authMiddleware, authRouter)
  app.use('/api/tokens', authMiddleware, requireAuth, tokensRouter)
  app.use('/api/connections', authMiddleware, requireAuth, connectionRouter)
  app.use('/api/calendar', authMiddleware, requireAuth, calendarRouter)
  app.use('/api/push', authMiddleware, requireAuth, pushRouter)
  app.use('/api/geocode', authMiddleware, requireAuth, geocodeRouter)

  // Central error handler — respond 500 JSON, never leak a stack.
  // eslint-disable-next-line @typescript-eslint/no-unused-vars
  app.use((err: Error, _req: Request, res: Response, _next: unknown) => {
    res.status(500).json({ ok: false, error: { code: 'server_error', message: err.message } })
  })

  return app
}

export async function startServer(): Promise<void> {
  const port = Number(process.env.PORT ?? 3101)
  const app = buildApp()
  // Load persisted accounts/sessions + CalDAV connections + push subscriptions
  // (all survive restarts).
  const { authStore } = await import('./auth.js')
  await authStore.load()
  const { apiTokenStore } = await import('./api-tokens.js')
  await apiTokenStore.load()
  const { connectionStore } = await import('./routes/calendar-and-connections.js')
  await connectionStore.load()
  const { pushSubscriptionStore } = await import('./push/registry.js')
  await pushSubscriptionStore.load()
  app.listen(port, () => {
    // eslint-disable-next-line no-console
    console.log(`calendarx server listening on :${port}`)
    // Re-arm reminders for every registered device from their CalDAV server.
    void sweepAllSubscribedUsers().catch((err) =>
      console.warn(`[push] boot sweep failed: ${(err as Error).message}`),
    )
    // XER-686: the server is a thin proxy, so a collection the user never opens
    // stayed un-armed after its reminders fired. Re-sweep on a timer so alarms
    // keep working without anyone visiting the calendar.
    const rearmMinutes = Number(process.env.CALENDARX_REARM_MINUTES ?? 60)
    if (rearmMinutes > 0) {
      const timer = setInterval(() => {
        void sweepAllSubscribedUsers().catch((err) =>
          console.warn(`[push] periodic re-arm failed: ${(err as Error).message}`),
        )
      }, rearmMinutes * 60_000)
      if (typeof timer.unref === 'function') timer.unref()
    }
  })
}

export { buildApp }