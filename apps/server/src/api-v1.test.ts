import { afterAll, beforeAll, describe, expect, it } from 'vitest'
import { mkdtempSync } from 'node:fs'
import { createServer, type Server } from 'node:http'
import type { AddressInfo } from 'node:net'
import os from 'node:os'
import path from 'node:path'
import request from 'supertest'
import type { Express } from 'express'
import { buildApp } from './app.js'
import { authStore } from './auth.js'
import { apiTokenStore, MAX_ACTIVE_TOKENS_PER_USER } from './api-tokens.js'
import { connectionStore } from './routes/calendar-and-connections.js'
import { pushSubscriptionStore } from './push/registry.js'
import { reminderScheduler } from './push/scheduler.js'

const PASSWORD = 'correct-horse-battery'
const DATA_DIR = mkdtempSync(path.join(os.tmpdir(), 'cx-v1-'))

function app(): Express {
  return buildApp(true)
}

function bearer(token: string): string {
  return `Bearer ${token}`
}

/* ---------- tiny fake CalDAV upstream (principal → home → one calendar) ---------- */

function multistatus(...responses: string[]): string {
  const blocks = responses.map((r) => `<d:response>${r}</d:response>`).join('')
  return (
    '<?xml version="1.0" encoding="utf-8"?>' +
    '<d:multistatus xmlns:d="DAV:" xmlns:c="urn:ietf:params:xml:ns:caldav" xmlns:cs="http://calendarserver.org/ns/">' +
    blocks +
    '</d:multistatus>'
  )
}

async function startCalDavStub(): Promise<{ url: string; server: Server }> {
  const server = createServer((req, res) => {
    const chunks: Buffer[] = []
    req.on('data', (c: Buffer) => chunks.push(c))
    req.on('end', () => {
      const url = new URL(req.url ?? '/', 'http://127.0.0.1')
      const xml = (status: number, body: string): void => {
        res.writeHead(status, { 'Content-Type': 'application/xml; charset=utf-8' })
        res.end(body)
      }
      if (req.method === 'PROPFIND' && url.pathname === '/') {
        xml(
          207,
          multistatus(
            '<d:href>/</d:href><d:propstat><d:prop><d:current-user-principal><d:href>/principals/u/</d:href></d:current-user-principal></d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat>',
          ),
        )
        return
      }
      if (req.method === 'PROPFIND' && url.pathname === '/principals/u/') {
        xml(
          207,
          multistatus(
            '<d:href>/principals/u/</d:href><d:propstat><d:prop><c:calendar-home-set><d:href>/calendars/u/</d:href></c:calendar-home-set></d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat>',
          ),
        )
        return
      }
      if (req.method === 'PROPFIND' && url.pathname === '/calendars/u/') {
        xml(
          207,
          multistatus(
            '<d:href>/calendars/u/</d:href><d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat>',
            '<d:href>/calendars/u/demo/</d:href><d:propstat><d:prop><d:displayname>Demo</d:displayname><d:resourcetype><d:collection/><d:calendar/></d:resourcetype><d:getetag>"demo-1"</d:getetag><cs:calendar-color>#3b82f6</cs:calendar-color><c:supported-calendar-component-set><c:comp name="VEVENT"/><c:comp name="VTODO"/></c:supported-calendar-component-set></d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat>',
          ),
        )
        return
      }
      if (req.method === 'REPORT' && url.pathname === '/calendars/u/demo/') {
        xml(207, multistatus())
        return
      }
      res.writeHead(404, { 'Content-Type': 'text/plain' })
      res.end('not found')
    })
  })
  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve))
  const port = (server.address() as AddressInfo).port
  return { url: `http://127.0.0.1:${port}`, server }
}

let upstreamUrl = ''
let upstreamServer: Server

async function saveConnection(token: string, principalUrl = upstreamUrl, name = 'Stub Demo'): Promise<void> {
  const res = await request(app())
    .post('/api/v1/connections')
    .set('Authorization', bearer(token))
    .send({ name, principalUrl, auth: 'basic', username: 'u', password: 'upstream-secret' })
  expect(res.status).toBe(201)
  expect(res.body.data.connection.password).toBeUndefined()
}

async function signupV1(email: string, label?: string): Promise<{ user: { id: string; email: string }; token: string }> {
  const res = await request(app())
    .post('/api/v1/auth/signup')
    .send({ email, password: PASSWORD, ...(label ? { label } : {}) })
  expect(res.status).toBe(201)
  return res.body.data
}

async function loginV1(email: string, label?: string): Promise<{ user: { id: string; email: string }; token: string }> {
  const res = await request(app())
    .post('/api/v1/auth/login')
    .send({ email, password: PASSWORD, ...(label ? { label } : {}) })
  expect(res.status).toBe(200)
  return res.body.data
}

beforeAll(async () => {
  process.env.CALENDARX_DATA_DIR = DATA_DIR
  await authStore.resetAndLoad()
  await apiTokenStore.resetAndLoad()
  await connectionStore.resetAndLoad()
  await pushSubscriptionStore.resetAndLoad()
  reminderScheduler.dispose()
  const upstream = await startCalDavStub()
  upstreamUrl = upstream.url
  upstreamServer = upstream.server
})

afterAll(async () => {
  reminderScheduler.dispose()
  upstreamServer.closeAllConnections?.()
  await new Promise<void>((resolve) => upstreamServer.close(() => resolve()))
})

describe('@calendarx/server — /api/v1 bearer-token surface (XER-860)', () => {
  it('serves /api/v1/health publicly and rejects /api/v1/calendar without a Bearer token (401 auth_required)', async () => {
    const health = await request(app()).get('/api/v1/health')
    expect(health.status).toBe(200)
    expect(health.body.ok).toBe(true)
    expect(health.body.data.name).toBe('calendarx')

    const anonymous = await request(app()).get('/api/v1/calendar')
    expect(anonymous.status).toBe(401)
    expect(anonymous.body).toEqual({ ok: false, error: { code: 'auth_required', message: 'authentication required' } })

    const basic = await request(app()).get('/api/v1/calendar').set('Authorization', 'Basic dTpw')
    expect(basic.status).toBe(401)
    expect(basic.body.error.code).toBe('auth_required')

    const malformed = await request(app()).get('/api/v1/calendar').set('Authorization', 'Bearer')
    expect(malformed.status).toBe(401)
    expect(malformed.body.error.code).toBe('auth_required')

    const unknown = await request(app()).get('/api/v1/calendar').set('Authorization', bearer('a'.repeat(64)))
    expect(unknown.status).toBe(401)
    expect(unknown.body.error.code).toBe('auth_required')

    // A cookie session never authenticates the bearer surface.
    const cookieAgent = request.agent(app())
    expect((await cookieAgent.post('/api/auth/signup').send({ email: 'v1-cookie-only@example.com', password: PASSWORD })).status).toBe(201)
    const cookieOnV1 = await cookieAgent.get('/api/v1/calendar')
    expect(cookieOnV1.status).toBe(401)
    expect(cookieOnV1.body.error.code).toBe('auth_required')
  })

  it('signs up and logs in with device tokens, labels them, and /api/v1/me reports user + token', async () => {
    const email = 'v1-auth@example.com'
    const signup = await signupV1(email, 'Pixel · Android')
    expect(signup.user.email).toBe(email)
    expect(signup.user).not.toHaveProperty('passHash')
    expect(signup.token).toMatch(/^[0-9a-f]{64}$/)

    const login = await loginV1(email, 'Tablet')
    expect(login.token).toMatch(/^[0-9a-f]{64}$/)
    expect(login.token).not.toBe(signup.token)

    const me = await request(app()).get('/api/v1/me').set('Authorization', bearer(login.token))
    expect(me.status).toBe(200)
    expect(me.body.data.user.email).toBe(email)
    expect(me.body.data.user).not.toHaveProperty('passHash')
    expect(me.body.data.token.label).toBe('Tablet')
    expect(typeof me.body.data.token.createdAt).toBe('string')
    expect(Object.keys(me.body.data.token).sort()).toEqual(['createdAt', 'label'])

    const defaultLabel = await loginV1(email)
    const meDefault = await request(app()).get('/api/v1/me').set('Authorization', bearer(defaultLabel.token))
    expect(meDefault.body.data.token.label).toBe('Unlabeled device')

    const bad = await request(app()).post('/api/v1/auth/login').send({ email, password: 'wrong-password' })
    expect(bad.status).toBe(401)
    expect(bad.body.error.code).toBe('bad_credentials')
  })

  it('obeys CALENDARX_ALLOW_SIGNUP on /api/v1/auth/signup (403 signup_disabled; existing accounts still log in)', async () => {
    const email = 'v1-locked@example.com'
    await signupV1(email)

    process.env.CALENDARX_ALLOW_SIGNUP = 'false'
    try {
      const blocked = await request(app())
        .post('/api/v1/auth/signup')
        .send({ email: 'v1-blocked@example.com', password: PASSWORD })
      expect(blocked.status).toBe(403)
      expect(blocked.body.error.code).toBe('signup_disabled')

      const login = await request(app()).post('/api/v1/auth/login').send({ email, password: PASSWORD })
      expect(login.status).toBe(200)
      expect(login.body.data.token).toMatch(/^[0-9a-f]{64}$/)
    } finally {
      delete process.env.CALENDARX_ALLOW_SIGNUP
    }
  })

  it('GET /api/v1/calendar returns 200 with a valid token, reuses items/occurrences, and 401 after logout revokes it', async () => {
    const email = 'v1-calendar@example.com'
    const { token } = await signupV1(email, 'Pixel · Android')

    // Valid token passes auth; no connection yet gives the existing 503 shape.
    const noConn = await request(app()).get('/api/v1/calendar').set('Authorization', bearer(token))
    expect(noConn.status).toBe(503)
    expect(noConn.body.error.code).toBe('no_connection')

    await saveConnection(token)

    const list = await request(app()).get('/api/v1/calendar').set('Authorization', bearer(token))
    expect(list.status).toBe(200)
    const demoKey = encodeURIComponent('/calendars/u/demo/')
    expect(list.body).toEqual({
      ok: true,
      data: { calendars: [{ key: demoKey, displayName: 'Demo', color: '#3b82f6' }] },
    })

    const items = await request(app())
      .get(`/api/v1/calendar/${demoKey}?kind=all`)
      .set('Authorization', bearer(token))
    expect(items.status).toBe(200)
    expect(items.body.data.calendar.key).toBe(demoKey)
    expect(items.body.data.items).toEqual([])

    const occurrences = await request(app())
      .get(`/api/v1/calendar/${demoKey}/occurrences?start=2026-12-01T00:00:00Z&end=2026-12-02T00:00:00Z`)
      .set('Authorization', bearer(token))
    expect(occurrences.status).toBe(200)
    expect(occurrences.body.data.calendar).toBe('/calendars/u/demo/')
    expect(occurrences.body.data.occurrences).toEqual([])

    const logout = await request(app()).post('/api/v1/auth/logout').set('Authorization', bearer(token))
    expect(logout.status).toBe(200)
    expect(logout.body.data.signedOut).toBe(true)

    const afterRevoke = await request(app()).get('/api/v1/calendar').set('Authorization', bearer(token))
    expect(afterRevoke.status).toBe(401)
    expect(afterRevoke.body.error.code).toBe('auth_required')
  })

  it('logout revokes only the caller token; another device token for the same account keeps working', async () => {
    const email = 'v1-two-devices@example.com'
    const phone = await signupV1(email, 'Phone')
    const tablet = await loginV1(email, 'Tablet')

    expect((await request(app()).post('/api/v1/auth/logout').set('Authorization', bearer(phone.token))).status).toBe(200)
    expect((await request(app()).get('/api/v1/me').set('Authorization', bearer(phone.token))).status).toBe(401)
    const still = await request(app()).get('/api/v1/me').set('Authorization', bearer(tablet.token))
    expect(still.status).toBe(200)
    expect(still.body.data.token.label).toBe('Tablet')
  })

  it('isolates connections, calendars and push registrations between accounts (cross-user)', async () => {
    const alice = await signupV1('v1-alice@example.com', 'Alice phone')
    const bob = await signupV1('v1-bob@example.com', 'Bob phone')

    await saveConnection(alice.token, upstreamUrl, 'Alice Demo')

    const aliceCals = await request(app()).get('/api/v1/calendar').set('Authorization', bearer(alice.token))
    expect(aliceCals.status).toBe(200)
    expect(aliceCals.body.data.calendars).toHaveLength(1)

    const bobConns = await request(app()).get('/api/v1/connections').set('Authorization', bearer(bob.token))
    expect(bobConns.status).toBe(200)
    expect(bobConns.body.data.connections).toEqual([])
    const bobCals = await request(app()).get('/api/v1/calendar').set('Authorization', bearer(bob.token))
    expect(bobCals.status).toBe(503)
    expect(bobCals.body.error.code).toBe('no_connection')

    const alicePush = await request(app())
      .put('/api/v1/push/subscription')
      .set('Authorization', bearer(alice.token))
      .send({ transport: 'unifiedpush', endpoint: 'https://notify.local/alice' })
    expect(alicePush.status).toBe(201)
    const bobPush = await request(app()).get('/api/v1/push/subscription').set('Authorization', bearer(bob.token))
    expect(bobPush.status).toBe(200)
    expect(bobPush.body.data.subscription).toBeNull()
  })

  it('exposes push registration under /api/v1/push with the existing shape (bearer-gated)', async () => {
    expect((await request(app()).get('/api/v1/push/subscription')).status).toBe(401)

    const { token } = await signupV1('v1-push@example.com', 'Push phone')
    const empty = await request(app()).get('/api/v1/push/subscription').set('Authorization', bearer(token))
    expect(empty.status).toBe(200)
    expect(empty.body.data.subscription).toBeNull()

    const reg = await request(app())
      .put('/api/v1/push/subscription')
      .set('Authorization', bearer(token))
      .send({ transport: 'unifiedpush', endpoint: 'https://notify.local/pixel' })
    expect(reg.status).toBe(201)
    expect(reg.body.data.subscription.transport).toBe('unifiedpush')
    expect(reg.body.data.subscription.endpoint).toBe('https://notify.local/pixel')
    expect(typeof reg.body.data.subscription.updatedAt).toBe('string')

    const got = await request(app()).get('/api/v1/push/subscription').set('Authorization', bearer(token))
    expect(got.body.data.subscription.endpoint).toBe('https://notify.local/pixel')

    const del = await request(app()).delete('/api/v1/push/subscription').set('Authorization', bearer(token))
    expect(del.status).toBe(200)
    expect(del.body.data.removed).toBe(true)
  })

  it('enforces the ~20 active device-token cap on /api/v1/auth/login (409 token_limit) and frees slots on revoke', async () => {
    const email = 'v1-cap@example.com'
    const original = await signupV1(email, 'First device')
    const seeds = []
    for (let i = 1; i < MAX_ACTIVE_TOKENS_PER_USER; i += 1) {
      seeds.push(await apiTokenStore.create(original.user.id, `Seed ${i}`))
    }
    expect(apiTokenStore.activeCount(original.user.id)).toBe(MAX_ACTIVE_TOKENS_PER_USER)

    const blocked = await request(app())
      .post('/api/v1/auth/login')
      .send({ email, password: PASSWORD, label: 'Overflow' })
    expect(blocked.status).toBe(409)
    expect(blocked.body.error.code).toBe('token_limit')
    expect(blocked.body.error.message).toContain(String(MAX_ACTIVE_TOKENS_PER_USER))

    // Existing token still authenticates.
    expect((await request(app()).get('/api/v1/me').set('Authorization', bearer(original.token))).status).toBe(200)

    await apiTokenStore.revokeForUser(original.user.id, seeds[0]!.entry.id)
    const freed = await request(app())
      .post('/api/v1/auth/login')
      .send({ email, password: PASSWORD, label: 'Freed slot' })
    expect(freed.status).toBe(200)
    expect(freed.body.data.token).toMatch(/^[0-9a-f]{64}$/)
  })

  it('keeps the /api/* cookie path unchanged: cookie session works, Bearer alone does not authenticate /api/*', async () => {
    const email = 'v1-cookie-path@example.com'
    expect((await request(app()).get('/api/calendar')).status).toBe(401)

    const agent = request.agent(app())
    const signup = await agent.post('/api/auth/signup').send({ email, password: PASSWORD })
    expect(signup.status).toBe(201)
    expect((await agent.get('/api/auth/me')).status).toBe(200)

    // Same behaviour as before P1: cookie-authed but no connection → 503.
    const noConn = await agent.get('/api/calendar')
    expect(noConn.status).toBe(503)
    expect(noConn.body.error.code).toBe('no_connection')

    // A valid bearer token for the same account is ignored on /api/*.
    const { token } = await loginV1(email, 'Cookie-path phone')
    expect((await request(app()).get('/api/calendar').set('Authorization', bearer(token))).status).toBe(401)
    expect((await request(app()).get('/api/connections').set('Authorization', bearer(token))).status).toBe(401)

    const save = await agent
      .post('/api/connections')
      .send({ name: 'Cookie Save', principalUrl: upstreamUrl, auth: 'basic', username: 'u', password: 'upstream-secret' })
    expect(save.status).toBe(201)
    const cal = await agent.get('/api/calendar')
    expect(cal.status).toBe(200)
    expect(cal.body.data.calendars).toHaveLength(1)
    expect(cal.body.data.calendars[0].displayName).toBe('Demo')

    // Cookie session still does not authenticate /api/v1.
    expect((await agent.get('/api/v1/calendar')).status).toBe(401)
  })

  it('manages device tokens from cookie-authed GET/DELETE /api/tokens without leaking hashes or raw tokens', async () => {
    const email = 'v1-tokens@example.com'
    const agent = request.agent(app())
    expect((await agent.post('/api/auth/signup').send({ email, password: PASSWORD })).status).toBe(201)

    const phoneA = await loginV1(email, 'Phone A')
    const phoneB = await loginV1(email, 'Phone B')

    // /api/tokens is cookie-session only.
    expect((await request(app()).get('/api/tokens')).status).toBe(401)
    expect((await request(app()).get('/api/tokens').set('Authorization', bearer(phoneA.token))).status).toBe(401)
    expect((await request(app()).delete('/api/tokens/tok_whatever')).status).toBe(401)

    const list = await agent.get('/api/tokens')
    expect(list.status).toBe(200)
    expect(list.body.data.tokens).toHaveLength(2)
    expect(list.body.data.tokens.map((t: { label: string }) => t.label).sort()).toEqual(['Phone A', 'Phone B'])
    const rawList = JSON.stringify(list.body)
    expect(rawList).not.toContain(phoneA.token)
    expect(rawList).not.toContain(phoneB.token)
    expect(rawList).not.toContain('tokenHash')
    for (const view of list.body.data.tokens) {
      expect(Object.keys(view).sort()).toEqual(['createdAt', 'id', 'label', 'lastUsedAt', 'revokedAt'])
    }

    const idA = (list.body.data.tokens as Array<{ id: string; label: string }>).find((t) => t.label === 'Phone A')!.id
    const idB = (list.body.data.tokens as Array<{ id: string; label: string }>).find((t) => t.label === 'Phone B')!.id

    // Another account's cookie session cannot revoke Alice's token (404).
    const otherAgent = request.agent(app())
    expect(
      (await otherAgent.post('/api/auth/signup').send({ email: 'v1-tokens-other@example.com', password: PASSWORD })).status,
    ).toBe(201)
    const cross = await otherAgent.delete(`/api/tokens/${idA}`)
    expect(cross.status).toBe(404)
    const crossList = await otherAgent.get('/api/tokens')
    expect(crossList.body.data.tokens).toEqual([])
    expect((await request(app()).get('/api/v1/me').set('Authorization', bearer(phoneA.token))).status).toBe(200)

    // Revoke Phone A from the cookie session; its bearer token stops working.
    const revoke = await agent.delete(`/api/tokens/${idA}`)
    expect(revoke.status).toBe(200)
    expect(revoke.body.data).toEqual({ revoked: true, id: idA })
    expect((await request(app()).get('/api/v1/me').set('Authorization', bearer(phoneA.token))).status).toBe(401)
    expect((await request(app()).get('/api/v1/me').set('Authorization', bearer(phoneB.token))).status).toBe(200)

    const after = await agent.get('/api/tokens')
    const revokedView = (after.body.data.tokens as Array<{ id: string; revokedAt: string | null }>).find((t) => t.id === idA)
    const activeView = (after.body.data.tokens as Array<{ id: string; revokedAt: string | null }>).find((t) => t.id === idB)
    expect(revokedView?.revokedAt).not.toBeNull()
    expect(activeView?.revokedAt).toBeNull()

    expect((await agent.delete('/api/tokens/tok_missing')).status).toBe(404)
  })
})
