/**
 * Command-palette search model (XER-684).
 *
 * The palette itself (packages/ui `CommandMenu`) filters on `label`/`keywords`,
 * so the app only has to hand it a flat, ranked, bounded list of commands built
 * from the loaded items. Keeping this pure means the ranking is unit-testable
 * (the web app has no jsdom — see the Test constraint in the calendarx-app skill).
 */
import type { CalendarItem } from '@calendarx/sdk'
import { formatIsoDate, uiLocale, ymdKey } from './calendar'

export type SearchHitKind = 'event' | 'task'

export interface SearchHit {
  kind: SearchHitKind
  uid: string
  /** Palette row label — the item's summary (or a placeholder). */
  label: string
  /** Right-hand hint — the item's day, so two "Standup"s are distinguishable. */
  hint: string
  /** Extra terms the palette matches: day key, location, description. */
  keywords: string[]
}

/** Strip accents + case so "cafe" finds "Café". */
export function foldText(s: string): string {
  return s
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .trim()
}

/**
 * Search loaded items by summary, location or description.
 *
 * Ranking: summary prefix > summary substring > location/description. Ties keep
 * the caller's order (already date-sorted by the server), and `limit` bounds the
 * palette so a huge collection cannot flood it.
 */
export function searchItems(items: CalendarItem[], query: string, limit = 40): SearchHit[] {
  const q = foldText(query)
  if (!q) return []
  const scored: { score: number; hit: SearchHit }[] = []
  for (const item of items) {
    const summary = foldText(item.summary ?? '')
    let score = 0
    if (summary.startsWith(q)) score = 3
    else if (summary.includes(q)) score = 2
    else if (foldText(item.location ?? '').includes(q)) score = 1
    else if (foldText(item.description ?? '').includes(q)) score = 1
    if (!score) continue
    const when = item.kind === 'task' ? (item.due ?? item.dtstart) : item.dtstart
    const day = when ? ymdKey(when.date) : ''
    scored.push({
      score,
      hit: {
        kind: item.kind === 'task' ? 'task' : 'event',
        uid: item.uid,
        label: item.summary?.trim() || 'Untitled',
        hint: day ? formatIsoDate(day, uiLocale(), { month: 'short', day: 'numeric', timeZone: 'UTC' }) : 'No date',
        keywords: [day, item.location ?? '', item.description ?? ''].filter(Boolean),
      },
    })
  }
  scored.sort((a, b) => b.score - a.score)
  return scored.slice(0, limit).map((s) => s.hit)
}
