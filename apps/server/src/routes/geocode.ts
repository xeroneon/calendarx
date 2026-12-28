/**
 * Place geocoding for geofenced reminders — address/location text → lat/lon.
 *
 * Server-side so the browser and the mobile apps share one seam and no API key
 * ships in the client. Uses OpenStreetMap Nominatim by default (self-hostable
 * via CALENDARX_GEOCODER_URL); never Google. Results are cached in memory.
 */
import { Router, type Request, type Response } from 'express'

export interface GeocodePlace {
  lat: number
  lon: number
  displayName: string
}

/** Parse the Nominatim JSON list into our minimal place shape. */
export function parseNominatim(json: unknown): GeocodePlace | null {
  if (!Array.isArray(json) || json.length === 0) return null
  const first = json[0] as Record<string, unknown>
  const lat = Number(first.lat)
  const lon = Number(first.lon)
  if (!Number.isFinite(lat) || !Number.isFinite(lon)) return null
  if (lat < -90 || lat > 90 || lon < -180 || lon > 180) return null
  const displayName = typeof first.display_name === 'string' ? first.display_name : ''
  return { lat, lon, displayName }
}

function geocoderUrl(): string {
  return (process.env.CALENDARX_GEOCODER_URL ?? 'https://nominatim.openstreetmap.org/search').replace(/\/$/, '')
}

const CACHE_MAX = 200
const cache = new Map<string, { place: GeocodePlace | null; at: number }>()
const CACHE_TTL_MS = 12 * 60 * 60 * 1000

export const geocodeRouter = Router()

geocodeRouter.get('/', async (req: Request, res: Response) => {
  const q = String(req.query.q ?? '').trim()
  if (!q) {
    res.status(400).json({ ok: false, error: { code: 'bad_query', message: 'q is required' } })
    return
  }
  if (q.length > 200) {
    res.status(400).json({ ok: false, error: { code: 'bad_query', message: 'q is too long (max 200 chars)' } })
    return
  }
  const cacheKey = q.toLowerCase()
  const now = Date.now()
  const hit = cache.get(cacheKey)
  if (hit && now - hit.at < CACHE_TTL_MS) {
    res.json({ ok: true, data: { place: hit.place } })
    return
  }
  try {
    const url = `${geocoderUrl()}?format=jsonv2&limit=1&q=${encodeURIComponent(q)}`
    const resp = await fetch(url, {
      headers: { Accept: 'application/json', 'User-Agent': 'CalendarX/0.1 (self-hosted calendar)' },
      signal: AbortSignal.timeout(8000),
    })
    if (!resp.ok) throw new Error(`geocoder responded HTTP ${resp.status}`)
    const place = parseNominatim(await resp.json())
    if (cache.size >= CACHE_MAX) {
      const oldest = cache.keys().next().value
      if (oldest !== undefined) cache.delete(oldest)
    }
    cache.set(cacheKey, { place, at: now })
    res.json({ ok: true, data: { place } })
  } catch (err) {
    res.status(502).json({ ok: false, error: { code: 'geocode_error', message: (err as Error).message } })
  }
})
