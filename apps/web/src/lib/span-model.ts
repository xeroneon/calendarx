/**
 * Time-grid span model (XER-549).
 *
 * The UI SDK's `createSpans`/`stackSpans` work in "the track's own units" —
 * for a calendar that is minutes from midnight, one track per day. This module
 * is the only place that translates between that geometry and our CalDAV
 * occurrence/item data, so the drag math stays pure and unit-testable.
 */
import type { CalendarItem, Occurrence } from '@calendarx/sdk'
import { calTimeToUtcEpoch } from '@calendarx/calendar'
import type { CalTime, HMS, YMD } from '@calendarx/calendar'
import { addDays, calTimeFromInputs, occDay, occTime, ymdKey, parseYmdKey } from './calendar'

/** A day has 1440 minutes. Spans may cross midnight (the tail renders on the
 * following day's track — see `splitSpanSegments`), so an end can exceed this. */
export const DAY_MINUTES = 1440

/** Grid snap / minimum event length, in minutes. */
export const GRID_STEP = 15

/** One event as the time grid draws it: a SDK `Span` plus what we render. */
export interface EventSpan {
  id: string
  track: string
  start: number
  end: number
  summary: string
  color: string
  kind: 'event' | 'task'
  /** Recurring occurrences can't be dragged: a move would rewrite the master. */
  locked: boolean
}

/** `HH:MM` → minutes from midnight. */
export function minutesOfHms(h: HMS): number {
  return h.hour * 60 + h.minute
}

/** Minutes from midnight → `HH:MM`, clamped into a single day. */
export function hmsOfMinutes(minutes: number): HMS {
  const clamped = Math.max(0, Math.min(DAY_MINUTES - 1, Math.round(minutes)))
  return { hour: Math.floor(clamped / 60), minute: clamped % 60, second: 0 }
}

/** Stable span id for an occurrence (uid + its local start key). */
export function spanIdFor(occurrence: Occurrence): string {
  return `${occurrence.uid}|${occurrence.startLocal}`
}

/** ISO duration ("PT30M", "PT1H30M", "P1DT2H", "P1W") → integer minutes, null when absent. */
export function durationMinutes(d?: string | null): number | null {
  if (!d) return null
  if (d === 'P1W') return 10080
  const m = /^P(?:(\d+)W)?(?:(\d+)D)?(?:T(?:(\d+(?:\.\d+)?)H)?(?:(\d+(?:\.\d+)?)M)?(?:(\d+(?:\.\d+)?)S)?)?$/.exec(d.trim())
  if (!m) return null
  const [, weeks, days, hours, minutes, seconds] = m
  if (!weeks && !days && !hours && !minutes && !seconds) return null
  const total =
    Number(weeks ?? 0) * 10080 +
    Number(days ?? 0) * 1440 +
    Number(hours ?? 0) * 60 +
    Number(minutes ?? 0) +
    Math.round(Number(seconds ?? 0) / 60)
  return total
}

/** Minutes between an occurrence's UTC start/end, when the pair is usable (DTEND/DURATION-derived). */
export function occurrenceMinutes(o: Pick<Occurrence, 'startUtc' | 'endUtc'>): number | null {
  const s = Date.parse(o.startUtc)
  const e = Date.parse(o.endUtc)
  if (Number.isNaN(s) || Number.isNaN(e) || e <= s) return null
  return Math.round((e - s) / 60_000)
}

/**
 * Duration of an occurrence in minutes. An explicit item DURATION wins, then the
 * occurrence's own UTC span — which is how DTEND-only events (every external ICS,
 * and anything we PUT by hand) carry their length — then the 60-minute default.
 */
export function occDurationMinutes(o: Pick<Occurrence, 'startUtc' | 'endUtc'>, item: CalendarItem | undefined): number {
  return durationMinutes(item?.duration) ?? occurrenceMinutes(o) ?? 60
}

/** Duration of a stored item in minutes (DURATION or DTEND−DTSTART), else 60. */
export function itemDurationMinutes(item: CalendarItem | undefined): number {
  if (!item) return 60
  const d = durationMinutes(item.duration)
  if (d !== null) return d
  if (item.kind === 'event' && item.dtstart && item.dtend) {
    const s = calTimeToUtcEpoch(item.dtstart)
    const e = calTimeToUtcEpoch(item.dtend)
    if (s !== null && e !== null && e > s) return Math.round((e - s) / 60)
  }
  return 60
}

/** Build the RFC 5545 duration string for an event of `minutes`. */
export function durationFromMinutes(minutes: number, allDay = false): string {
  const mins = Math.max(GRID_STEP, Math.round(minutes))
  return allDay ? `P${Math.max(1, Math.round(mins / DAY_MINUTES))}D` : `PT${mins}M`
}

/**
 * Project an occurrence onto the grid. Returns null for all-day occurrences
 * (they render in the all-day strip, not as timed spans).
 *
 * A span's `track` is always the day its start falls on; the `end` may exceed
 * `DAY_MINUTES` when the event crosses midnight (XER-603). The tail is split
 * out at render time via `splitSpanSegments`.
 */
export function occToSpan(occurrence: Occurrence, item: CalendarItem | undefined, color: string): EventSpan | null {
  if (occurrence.allDay) return null
  const startTime = occTime(occurrence)
  if (!startTime) return null
  const start = minutesOfHms(startTime)
  const minutes = occDurationMinutes(occurrence, item)
  // No clamp to the day: an event running past midnight keeps its true end so
  // the tail renders on the next day (before, this was Math.min(DAY_MINUTES, …)).
  const end = Math.max(start + GRID_STEP, start + minutes)
  const kind = item?.kind === 'task' ? 'task' : 'event'
  return {
    id: spanIdFor(occurrence),
    track: ymdKey(occDay(occurrence)),
    start,
    end,
    summary: item?.summary ?? occurrence.uid,
    color,
    kind,
    locked: kind === 'task' || !!item?.recurrence,
  }
}

/** A fixed colour or a per-occurrence resolver (multi-calendar views). */
export type OccurrenceColor = string | ((occurrence: Occurrence) => string)

/** Everything on the grid for a set of occurrences. */
export function occurrencesToSpans(
  occurrences: Occurrence[],
  byUid: Map<string, CalendarItem>,
  color: OccurrenceColor,
): EventSpan[] {
  const spans: EventSpan[] = []
  const resolve = typeof color === 'function' ? color : () => color
  for (const o of occurrences) {
    const span = occToSpan(o, byUid.get(o.uid), resolve(o))
    if (span) spans.push(span)
  }
  return spans
}

/** The day (track key) a span sits on. */
export function trackToYmd(track: string): YMD | null {
  return parseYmdKey(track)
}

/** A span's wall-clock start/end, for the edit dialog and the server patch. */
export function spanToTimes(span: { track: string; start: number; end: number }, timeZone?: string): { start: CalTime; duration: string } | null {
  const day = parseYmdKey(span.track)
  if (!day) return null
  const start = calTimeFromInputs(false, day, hmsOfMinutes(span.start), timeZone)
  if (!start) return null
  return { start, duration: durationFromMinutes(span.end - span.start) }
}

/** "09:00" label for a span edge. */
export function spanTimeLabel(minutes: number): string {
  const h = hmsOfMinutes(minutes)
  return `${String(h.hour).padStart(2, '0')}:${String(h.minute).padStart(2, '0')}`
}

/** "01:00" label for span end — wraps past midnight (1440 → "00:00", 1500 → "01:00"). */
export function spanEndLabel(minutes: number): string {
  return spanTimeLabel(minutes % DAY_MINUTES)
}

/** One visual slice of a span, on one day's track. */
export interface SpanSegment {
  track: string
  start: number
  end: number
  /** `true` for the continuation on a later day (the "continues" tail). */
  tail: boolean
}

/** The day key one day after `track` ("YYYY-MM-DD"), or null when malformed. */
export function nextYmdKey(track: string): string | null {
  const ymd = parseYmdKey(track)
  if (!ymd) return null
  return ymdKey(addDays(ymd, 1))
}

/**
 * Split a span (whose `end` may exceed `DAY_MINUTES`) into one segment per day
 * it covers, in visual order. A single-day span yields exactly one segment with
 * `tail: false`, so callers can run the same path for every span. For example
 * Thu 23:00 → Fri 01:00 (`track`=`…`, `start`=1380, `end`=1500) becomes
 * `[Thu 1380–1440 (tail:false), Fri 0–60 (tail:true)]`.
 */
export function splitSpanSegments(span: { track: string; start: number; end: number }): SpanSegment[] {
  const segments: SpanSegment[] = []
  let day = span.track
  let at = span.start
  let remaining = span.end
  while (remaining > at) {
    const sliceEnd = Math.min(remaining, DAY_MINUTES)
    segments.push({ track: day, start: at, end: sliceEnd, tail: segments.length > 0 })
    at = 0
    const prev = remaining
    remaining = Math.max(0, prev - DAY_MINUTES)
    if (segments.length > 0) {
      const next = nextYmdKey(day)
      if (!next) break
      day = next
    }
  }
  return segments
}


/**
 * Whether a press on the week/day grid may start a draw/move/resize drag.
 * Only a mouse may: a touch or pen press has to stay a native scroll/pan so a
 * phone user can scroll the week grid instead of drawing a new event on tap
 * (the SDK's trackPointerdown always preventDefaults + starts a drag).
 */
export function canDragSpans(pointerType: string | undefined | null): boolean {
  return !pointerType || pointerType === 'mouse'
}
