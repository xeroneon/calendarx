/**
 * Per-calendar colour resolution.
 *
 * CalDAV collections may carry a `calendar-color` (`CalendarCollection.color`,
 * read from `cs:calendar-color`), but plenty of servers/calendars leave it unset.
 * Every calendar must still be visually distinct in the combined views, so a
 * missing/invalid colour falls back to a stable palette entry derived from the
 * collection key — the same calendar always gets the same colour.
 */
import type { CalendarCollection, Occurrence } from '@calendarx/sdk'

/** Server-expanded occurrence tagged with the collection it came from. */
export type CalOccurrence = Occurrence & { calKey?: string }

/** Fallback palette — mid-tone hues that keep contrast on light and dark surfaces. */
export const FALLBACK_CALENDAR_COLORS = [
  '#4f46e5', // indigo
  '#0ea5e9', // sky
  '#10b981', // emerald
  '#f59e0b', // amber
  '#ef4444', // red
  '#8b5cf6', // violet
  '#ec4899', // pink
  '#14b8a6', // teal
] as const

const HEX_COLOR = /^#(?:[0-9a-f]{3}|[0-9a-f]{4}|[0-9a-f]{6}|[0-9a-f]{8})$/i
const FUNC_COLOR = /^(?:rgb|hsl)a?\(\s*[\d.%\s,/]+\)$/i

/** A value safe to drop into a CSS `--span-color` custom property. */
export function isCalendarColor(value: string | null | undefined): value is string {
  if (!value) return false
  const v = value.trim()
  return HEX_COLOR.test(v) || FUNC_COLOR.test(v)
}

/** Stable palette colour for a calendar key with no usable server colour. */
export function fallbackCalendarColor(key: string): string {
  let hash = 0
  for (let i = 0; i < key.length; i++) hash = (hash * 31 + key.charCodeAt(i)) >>> 0
  return FALLBACK_CALENDAR_COLORS[hash % FALLBACK_CALENDAR_COLORS.length]!
}

/** Server colour when valid, otherwise a deterministic palette colour. */
export function resolveCalendarColor(key: string, color?: string | null): string {
  return isCalendarColor(color) ? color.trim() : fallbackCalendarColor(key)
}

/** `calKey → color` for a list of collections. */
export function calendarColorMap(calendars: CalendarCollection[]): Record<string, string> {
  const out: Record<string, string> = {}
  for (const c of calendars) out[c.key] = resolveCalendarColor(c.key, c.color)
  return out
}
