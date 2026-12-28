/**
 * Calendar web UI helpers (XER-79, Phase 2.2).
 *
 * Pure, dependency-free date math + RFC 5545 CalTime/recurrence builders for
 * the client. Reuses the canonical domain types from `@calendarx/calendar` so
 * the UI and the service stay in lock-step. All day-window math is Monday-first
 * (matches the recurrence engine's WKST=MO default).
 */
import { attendee, isTaskComplete, resolveLocalToUtc, resolveUtcToLocal, uriEmail } from '@calendarx/calendar'
import type { Alarm, Attendee, ByDayEntry, CalTime, HMS, RecurrenceRule, Weekday, YMD, Occurrence, CalendarTask } from '@calendarx/calendar'
import {
  addDays as addDaysIso,
  addMonths as addMonthsIso,
  addYears as addYearsIso,
  daysBetween,
  endOfMonth,
  endOfWeek,
  firstDayOfWeek,
  formatDate,
  formatDateRange,
  monthGrid as sdkMonthGrid,
  monthNames,
  startOfMonth,
  startOfWeek,
  weekdayNames,
} from '@ui-sdk/core/date'

export type { HMS, YMD, Weekday } from '@calendarx/calendar'
export type { ByDayEntry } from '@calendarx/calendar'

/* ── YMD / JS Date conversions (local wall clock) ───────────────────────── */

export function dateToYmd(d: Date): YMD {
  return { year: d.getFullYear(), month: d.getMonth() + 1, day: d.getDate() }
}

export function ymdToDate(y: YMD): Date {
  return new Date(y.year, y.month - 1, y.day, 0, 0, 0, 0)
}

export function todayYmd(): YMD {
  return dateToYmd(new Date())
}

/** Sortable "YYYY-MM-DD" key for a YMD. */
export function ymdKey(y: YMD): string {
  return `${y.year}-${pad2(y.month)}-${pad2(y.day)}`
}

/** Parse a "YYYY-MM-DD" key back into a YMD (null on malformed input). */
export function parseYmdKey(s: string): YMD | null {
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(s.trim())
  if (!m) return null
  const y: YMD = { year: Number(m[1]), month: Number(m[2]), day: Number(m[3]) }
  return isValidYmd(y) ? y : null
}

export function isValidYmd(y: YMD): boolean {
  return y.month >= 1 && y.month <= 12 && y.day >= 1 && y.day <= daysInMonth(y)
}

export function daysInMonth(y: YMD): number {
  return new Date(y.year, y.month, 0).getDate()
}

export function ymdEqual(a: YMD, b: YMD): boolean {
  return a.year === b.year && a.month === b.month && a.day === b.day
}

export function addDays(y: YMD, n: number): YMD {
  const d = ymdToDate(y)
  d.setDate(d.getDate() + n)
  return dateToYmd(d)
}

export function addMonths(y: YMD, n: number): YMD {
  const first = ymdToDate({ year: y.year, month: y.month, day: 1 })
  first.setMonth(first.getMonth() + n)
  const ymd = dateToYmd(first)
  const maxDay = daysInMonth(ymd)
  return { year: ymd.year, month: ymd.month, day: Math.min(y.day, maxDay) }
}

export function addYears(y: YMD, n: number): YMD {
  return { year: y.year + n, month: y.month, day: Math.min(y.day, daysInMonth({ year: y.year + n, month: y.month, day: 1 })) }
}

/** Offset in days from the Monday of the week containing `y` (Mon-first). */
export function weekdayIndexMon(y: YMD): number {
  return (new Date(y.year, y.month - 1, y.day).getDay() + 6) % 7 // Sun=0 → shift Mon=0
}

/** The Monday that starts the week containing `y`. */
export function weekStart(y: YMD): YMD {
  return addDays(y, -weekdayIndexMon(y))
}

/** A full ISO-style week: Monday → Sunday. */
export function weekWindow(anchor: YMD): YMD[] {
  const start = weekStart(anchor)
  return Array.from({ length: 7 }, (_, i) => addDays(start, i))
}

/**
 * A month grid as an array of weeks (each 7 YMDs, Monday-first). Days outside
 * the month are included so the grid stays a clean rectangle (Linear tiles).
 */
export function monthGrid(anchor: YMD): YMD[][] {
  const first = { year: anchor.year, month: anchor.month, day: 1 }
  const start = weekStart(first) // Monday on or before the 1st
  const dim = daysInMonth(anchor)
  // number of cells to cover: offset to the 1st, plus all days of the month,
  // rounded up to whole weeks
  const offset = weekdayIndexMon(first)
  const cells = offset + dim
  const rows = Math.ceil(cells / 7)
  const weeks: YMD[][] = []
  let cur = { ...start }
  for (let r = 0; r < rows; r++) {
    const week: YMD[] = []
    for (let c = 0; c < 7; c++) {
      week.push({ ...cur })
      cur = addDays(cur, 1)
    }
    weeks.push(week)
  }
  return weeks
}

const MONTH_NAMES = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December']
const WEEKDAY_SHORT = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun']

export function monthLabel(y: YMD): string {
  return `${MONTH_NAMES[y.month - 1]} ${y.year}`
}

export function weekdayShort(i: number): string {
  return WEEKDAY_SHORT[((i % 7) + 7) % 7]!
}

/* ── Locale + grid via @ui-sdk/core/date (XER-549) ────────────────────────
 * The UI SDK owns the date math now (month grids, week starts, range labels,
 * typed-date parsing). These thin wrappers keep the old `YMD` domain type and
 * the Monday-first default the recurrence engine (WKST=MO) expects, so the
 * CalDAV expansion window and the rendered grid never disagree.
 */

/** The page's language, deterministic on server and client (SSR-safe). */
export function uiLocale(): string {
  if (typeof document !== 'undefined') {
    const lang = document.documentElement.lang
    if (lang) return lang
  }
  if (typeof navigator !== 'undefined' && navigator.language) return navigator.language
  return 'en-US'
}

/**
 * First weekday of the grid for a locale, 0 = Sunday.
 * English locales keep Monday: the app has always been Monday-first and the
 * recurrence engine writes WKST=MO, so a Sunday flip would silently misplace
 * every weekly rule's column. Other locales follow their own first day.
 */
export function appWeekStartsOn(locale: string = uiLocale()): number {
  const first = firstDayOfWeek(locale)
  return first === 0 && /^en\b/i.test(locale) ? 1 : first
}

/** Locale-aware month grid as weeks of YMDs (Monday-first for `en`). */
export function monthGridLocale(anchor: YMD, weekStartsOn: number = appWeekStartsOn()): YMD[][] {
  const iso = ymdKey({ year: anchor.year, month: anchor.month, day: 1 })
  return sdkMonthGrid(iso, { weekStartsOn, fixedWeeks: false }).map((week) =>
    week.map((d) => parseYmdKey(d) ?? { year: anchor.year, month: anchor.month, day: 1 }),
  )
}

/** Locale-aware week window (7 YMDs) around `anchor`. */
export function weekWindowLocale(anchor: YMD, weekStartsOn: number = appWeekStartsOn()): YMD[] {
  const startIso = startOfWeek(ymdKey(anchor), weekStartsOn)
  const start = parseYmdKey(startIso) ?? anchor
  return Array.from({ length: 7 }, (_, i) => addDays(start, i))
}

/** "November 2026" in the page's language. */
export function monthLabelLocale(anchor: YMD, locale: string = uiLocale()): string {
  return timeZoneFreeFormat(ymdKey({ year: anchor.year, month: anchor.month, day: 1 }), locale, {
    month: 'long',
    year: 'numeric',
  })
}

/** Localized short weekday names in grid order (7 entries). */
export function weekdayNamesLocale(locale: string = uiLocale(), weekStartsOn: number = appWeekStartsOn()): string[] {
  return weekdayNames(locale, 'short', weekStartsOn)
}

/** Format an ISO date for display; `options` are Intl.DateTimeFormat options. */
export function formatIsoDate(iso: string, locale: string = uiLocale(), options?: Intl.DateTimeFormatOptions): string {
  return formatDate(iso, locale, options)
}

/** `formatDate` wrapper that keeps UTC-safe rendering for bare ISO dates. */
function timeZoneFreeFormat(iso: string, locale: string, options: Intl.DateTimeFormatOptions): string {
  return formatDate(iso, locale, { ...options, timeZone: 'UTC' })
}

/* ── Quick ranges (XER-549, sink "This week / next week / …") ───────────── */

export type QuickRangeKind = 'this-week' | 'next-week' | 'this-month' | 'next-month' | 'next-year'

export const QUICK_RANGES: readonly { kind: QuickRangeKind; label: string }[] = [
  { kind: 'this-week', label: 'This week' },
  { kind: 'next-week', label: 'Next week' },
  { kind: 'this-month', label: 'This month' },
  { kind: 'next-month', label: 'Next month' },
  { kind: 'next-year', label: 'A year out' },
]

/** Resolve a quick range to inclusive ISO start/end dates in the locale's calendar. */
export function resolveQuickRange(
  kind: QuickRangeKind,
  todayIso: string = ymdKey(todayYmd()),
  weekStartsOn: number = appWeekStartsOn(),
): { start: string; end: string } {
  switch (kind) {
    case 'this-week': {
      const start = startOfWeek(todayIso, weekStartsOn)
      return { start, end: endOfWeek(todayIso, weekStartsOn) }
    }
    case 'next-week': {
      const next = addDaysIso(todayIso, 7)
      return { start: startOfWeek(next, weekStartsOn), end: endOfWeek(next, weekStartsOn) }
    }
    case 'this-month':
      return { start: startOfMonth(todayIso), end: endOfMonth(todayIso) }
    case 'next-month': {
      const next = addMonthsIso(todayIso, 1)
      return { start: startOfMonth(next), end: endOfMonth(next) }
    }
    case 'next-year': {
      const next = addYearsIso(todayIso, 1)
      return { start: todayIso, end: next }
    }
  }
}

/** "Nov 12 – 16, 2026" in the page's language. */
export function quickRangeLabel(range: { start: string; end: string }, locale: string = uiLocale()): string {
  return formatDateRange(range.start, range.end, locale)
}

/** "5 days · November" — the sink's second summary line. */
export function quickRangeMeta(range: { start: string; end: string }, locale: string = uiLocale()): string {
  const days = daysBetween(range.start, range.end) + 1
  const month = monthNames(locale)[Number(range.start.slice(5, 7)) - 1] ?? ''
  return `${days} day${days === 1 ? '' : 's'} · ${month}`
}

/** Anchor date (YMD) a quick range should scroll the browser to. */
export function quickRangeAnchor(range: { start: string; end: string }): YMD {
  return parseYmdKey(range.start) ?? todayYmd()
}

/* ── CalTime + recurrence builders (create/edit form) ───────────────────── */

export function pad2(n: number): string {
  return (n < 10 ? '0' : '') + n
}

export function hmsFromInput(s?: string): HMS | null {
  if (!s) return null
  const m = /^(\d{1,2}):(\d{2})$/.exec(s.trim())
  if (!m) return null
  const hour = Number(m[1])
  const minute = Number(m[2])
  if (hour < 0 || hour > 23 || minute < 0 || minute > 59) return null
  return { hour, minute, second: 0 }
}

export function formatHms(h: HMS): string {
  return `${pad2(h.hour)}:${pad2(h.minute)}`
}

/**
 * Build a CalTime the server accepts from the create/edit form: all-day →
 * RFC DATE, otherwise a UTC DATE-TIME that is the ABSOLUTE instant the user
 * picked (local wall clock in the browser's timezone, converted to UTC).
 *
 * XER-332 fix: previously we copied the local wall-clock straight into a
 * `kind:'utc'` field, so an event set for "06:40 PDT" was stored as 06:40Z —
 * seven hours earlier. The reminder scheduler reads `dtstart` as UTC, saw the
 * event as already past, and dropped the reminder before it could ever fire
 * ("I set a 5-minute reminder and got nothing"). Convert here so a zoned
 * wall-clock yields the correct absolute UTC instant.
 */
export function calTimeFromInputs(
  allDay: boolean,
  y: YMD,
  h: HMS | null,
  timeZone: string = browserTimeZone(),
): CalTime | undefined {
  if (allDay) return { kind: 'date', date: y }
  if (!h) return undefined
  if (timeZone === 'UTC' || timeZone === 'Etc/UTC' || timeZone === '') {
    return { kind: 'utc', date: y, time: h }
  }
  // Convert the user's LOCAL wall clock (in the browser's IANA zone) to the
  // correct absolute UTC instant. The engine's resolveLocalToUtc handles DST
  // transitions; if the zone is unknown we fall back to treating the wall clock
  // as UTC (the old, lossy behavior) rather than dropping the event.
  const resolved = resolveLocalToUtc(timeZone, y, h)
  if (!resolved) return { kind: 'utc', date: y, time: h }
  const utcWall = resolveUtcToLocal('UTC', resolved.epochUtc)
  if (!utcWall) return { kind: 'utc', date: y, time: h }
  return { kind: 'utc', date: utcWall.ymd, time: utcWall.hms }
}

/** The browser's IANA timezone id (e.g. America/Los_Angeles), safe for SSR. */
function browserTimeZone(): string {
  if (typeof Intl === 'undefined' || typeof Intl.DateTimeFormat !== 'function') return 'UTC'
  try {
    return Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC'
  } catch {
    return 'UTC'
  }
}

export type RecurFreq = 'NONE' | 'DAILY' | 'WEEKLY' | 'MONTHLY' | 'YEARLY'

export const RECUR_FREQS: RecurFreq[] = ['NONE', 'DAILY', 'WEEKLY', 'MONTHLY', 'YEARLY']

export function recurLabel(f: RecurFreq): string {
  switch (f) {
    case 'NONE':
      return 'Does not repeat'
    case 'DAILY':
      return 'Daily'
    case 'WEEKLY':
      return 'Weekly'
    case 'MONTHLY':
      return 'Monthly'
    case 'YEARLY':
      return 'Yearly'
  }
}

/** Map a form RecurFreq to an RRULE (compact freq-only form). */
export function ruleForFreq(f: RecurFreq, interval = 1): RecurrenceRule | undefined {
  if (f === 'NONE') return undefined
  return { freq: f, interval: Math.max(1, Math.round(interval)) }
}

/** WEEKDAY codes in UI order (Mon-first, matching the grid). */
export const WEEKDAY_CODES: readonly Weekday[] = ['MO', 'TU', 'WE', 'TH', 'FR', 'SA', 'SU']

/** Inverse of ruleForFreq — recover the form frequency from a stored RRULE. */
export function freqFromRule(r?: RecurrenceRule | null): RecurFreq {
  if (!r) return 'NONE'
  switch (r.freq) {
    case 'DAILY':
    case 'WEEKLY':
    case 'MONTHLY':
    case 'YEARLY':
      return r.freq
    default:
      return 'NONE'
  }
}

/**
 * Build a full RRULE from the reccurrence rule-builder state (XER-306).
 * Supports the monthly/day anchors the UI exposes: a normal FREQ, an optional
 * interval, and (WEEKLY only) an explicit BYDAY set. Returns undefined for
 * NONE. The weekly byday defaults to the rule's existing BYDAY; when a caller
 * passes `byday`, it replaces the existing set so multi-select UI round-trips.
 */
export function buildRule(
  freq: RecurFreq,
  opts: { interval?: number; byday?: ByDayEntry[] } = {},
): RecurrenceRule | undefined {
  if (freq === 'NONE') return undefined
  const rule: RecurrenceRule = { freq, interval: Math.max(1, Math.round(opts.interval ?? 1)) }
  if (freq === 'WEEKLY' && opts.byday && opts.byday.length) rule.byday = opts.byday
  return rule
}

/** Read the builder state (freq / interval / weekly byday set) back off a stored rule. */
export function ruleToState(r?: RecurrenceRule | null): { freq: RecurFreq; interval: number; byday: ByDayEntry[] } {
  const freq = freqFromRule(r)
  const interval = r?.interval && r.interval > 0 ? r.interval : 1
  const byday = r?.freq === 'WEEKLY' && r.byday?.length ? r.byday : []
  return { freq, interval, byday }
}

/* ── Alarm helpers (VALARM, relative "minutes before") ──────────────────── */

export const ALARM_PRESETS: readonly { minutes: number; label: string }[] = [
  { minutes: 0, label: 'At time of event' },
  { minutes: 5, label: '5 minutes before' },
  { minutes: 15, label: '15 minutes before' },
  { minutes: 30, label: '30 minutes before' },
  { minutes: 60, label: '1 hour before' },
  { minutes: 120, label: '2 hours before' },
  { minutes: 1440, label: '1 day before' },
]

/** Parse an RFC 5545 relative trigger (e.g. "-PT15M", "-PT1H30M", "PT0S") → minutes before. */
export function alarmMinutes(trigger: string): number | null {
  const m = /^(-?)P(?:(\d+)W)?(?:(\d+)D)?(?:T(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?)?$/.exec(trigger.trim())
  if (!m) return null
  if (!m[2] && !m[3] && !m[4] && !m[5] && !m[6]) return null
  const weeks = m[2] ? Number(m[2]) : 0
  const days = m[3] ? Number(m[3]) : 0
  const hours = m[4] ? Number(m[4]) : 0
  const mins = m[5] ? Number(m[5]) : 0
  const secs = m[6] ? Number(m[6]) : 0
  const total = weeks * 10080 + days * 1440 + hours * 60 + mins + Math.ceil(secs / 60)
  if (total === 0) return 0
  return m[1] ? total : -total
}

/** Build a relative "minutes before" trigger string (ISO 8601; 0 → `PT0S`). */
export function triggerForMinutes(minutes: number): string {
  const m = Math.max(0, Math.round(minutes))
  if (m === 0) return 'PT0S'
  const d = Math.floor(m / 1440)
  const h = Math.floor((m % 1440) / 60)
  const mm = m % 60
  let s = '-P'
  if (d) s += `${d}D`
  if (h || mm) {
    s += 'T'
    if (h) s += `${h}H`
    if (mm) s += `${mm}M`
  }
  return s
}

/** Human label for an alarm's negative minutes (e.g. 15 → "15 minutes before"). */
export function alarmLabelFor(minutes: number): string {
  const preset = ALARM_PRESETS.find((p) => p.minutes === minutes)
  if (preset) return preset.label
  if (minutes <= 0) return 'At time of event'
  return `${minutes} minutes before`
}

/** Extract a display minutes value from a stored alarm (clamp negatives to 0). */
export function alarmMinutesFrom(a?: Alarm | null): number {
  if (!a) return 0
  const m = alarmMinutes(a.trigger)
  return m !== null ? Math.max(0, m) : 0
}

/* ── Attendee helpers (XER-306 full event dialog) ───────────────────────── */

/** Join an item's attendees into a comma-separated email string for the form. */
export function attendeesToText(attendees?: Attendee[] | null): string {
  return (attendees ?? []).map((a) => uriEmail(a.uri)).join(', ')
}

/** Parse a comma/newline-separated email list into RFC 5545 Attendee[] (deduped). */
export function parseAttendeeEmails(text: string): Attendee[] {
  const seen = new Set<string>()
  const out: Attendee[] = []
  for (const tok of text.split(/[\s,;]+/)) {
    const raw = tok.trim()
    if (!raw) continue
    const email = raw.replace(/^mailto:/i, '')
    const lower = email.toLowerCase()
    if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email) || seen.has(lower)) continue
    seen.add(lower)
    out.push(attendee(email))
  }
  return out
}

/** "09:00" for a wall-clock HMS (HH:MM), used in task due labels. */
export function hourMinute(h: HMS): string {
  return `${pad2(h.hour)}:${pad2(h.minute)}`
}

/* ── Task list helpers (XER-307 Tasks UI) ──────────────────────────────── */

/** True when a task records a DUE (or DTSTART) — lets dated tasks float first. */
export function hasTaskDue(t: CalendarTask): boolean {
  return !!(t.due ?? t.dtstart)
}

/**
 * Sortable key for a task's due/start instant ('' when none → sorts last within
 * its group). Date-only and dated DUE both compare by calendar day first, then
 * by wall-clock time when present, so overdue/pending tasks order predictably.
 */
export function taskDueKey(t: CalendarTask): string {
  const d = t.due ?? t.dtstart
  if (!d) return ''
  const base = ymdKey(d.date)
  return d.kind === 'date' ? `${base}|` : `${base}|${pad2(d.time.hour)}:${pad2(d.time.minute)}`
}

/**
 * Filter tasks by a case-insensitive substring on summary. An empty query keeps
 * every task; completion state does NOT hide a matching task.
 */
export function filterTasks(tasks: CalendarTask[], q: string): CalendarTask[] {
  const query = q.trim().toLowerCase()
  if (!query) return tasks
  return tasks.filter((t) => (t.summary ?? '').toLowerCase().includes(query))
}

/**
 * Sort the task list (XER-307): open tasks first, then completed, then cancelled;
 * within the open group, tasks with a due/start date float ahead in Earliest-due
 * order. Stable for identical keys (Array#sort is stable in modern engines).
 */
export function sortTasks(tasks: CalendarTask[]): CalendarTask[] {
  const group = (t: CalendarTask): number => {
    if (t.status === 'CANCELLED') return 3
    if (isTaskComplete(t)) return 2
    return hasTaskDue(t) ? 0 : 1
  }
  return [...tasks].sort((a, b) => {
    const ga = group(a)
    const gb = group(b)
    if (ga !== gb) return ga - gb
    const da = taskDueKey(a)
    const db = taskDueKey(b)
    if (da && db) return da.localeCompare(db)
    return da ? -1 : db ? 1 : 0
  })
}

/* ── Occurrence placement ───────────────────────────────────────────────── */

/** Parse the authored wall-clock key "2026-1-5T17:0" → YMD (and HMS). */
export function parseLocalKey(key: string): { ymd: YMD; hms: HMS | null } | null {
  const m = /^(\d+)-(\d+)-(\d+)(?:T(\d+):(\d+))?$/.exec(key)
  if (!m) return null
  const ymd: YMD = { year: Number(m[1]), month: Number(m[2]), day: Number(m[3]) }
  const hms: HMS | null = m[4] ? { hour: Number(m[4]), minute: Number(m[5] ?? 0), second: 0 } : null
  return { ymd, hms }
}

/** Local (wall-clock) day an occurrence lands on, for grid placement. */
export function occDay(o: Occurrence): YMD {
  // `startLocal` is the authored wall-clock key and is timezone-deterministic
  // across the SSR server and browsers — prefer it over the host TZ.
  const local = parseLocalKey(o.startLocal)
  if (local) return local.ymd
  const d = new Date(o.startUtc)
  if (Number.isNaN(d.getTime())) return { year: 1970, month: 1, day: 1 }
  return dateToYmd(d)
}

/** Local (wall-clock) time of a timed occurrence. */
export function occTime(o: Occurrence): HMS | null {
  if (o.allDay) return null
  const local = parseLocalKey(o.startLocal)
  if (local?.hms) return local.hms
  const d = new Date(o.startUtc)
  if (Number.isNaN(d.getTime())) return null
  return { hour: d.getHours(), minute: d.getMinutes(), second: 0 }
}

/** UTC window covering a set of YMDs (for the expand query). */
export function windowUtc(ymds: YMD[]): { start: string; end: string } {
  const sorted = [...ymds].sort((a, b) => ymdKey(a).localeCompare(ymdKey(b)))
  const first = sorted[0] ?? todayYmd()
  const last = sorted[sorted.length - 1] ?? first
  const endDay = addDays(last, 1)
  return { start: `${ymdKey(first)}T00:00:00Z`, end: `${ymdKey(endDay)}T00:00:00Z` }
}

/* ── Small formatting for event chips ───────────────────────────────────── */

/** "09:00–10:30" for a timed event, or "All day" when all-day. */
export function timeRangeLabel(startHms: HMS | null, endHms: HMS | null, allDay: boolean): string {
  if (allDay || !startHms) return 'All day'
  if (endHms) return `${formatHms(startHms)}–${formatHms(endHms)}`
  return formatHms(startHms)
}

/* ── Event details sheet (XER-695) ──────────────────────────────────────── */

const DETAIL_DATE: Intl.DateTimeFormatOptions = {
  weekday: 'short',
  month: 'long',
  day: 'numeric',
  year: 'numeric',
  timeZone: 'UTC',
}

/**
 * Human "when" line for the details sheet: "Sat, December 20, 2026 · 09:00–10:30"
 * (or "… · All day"). A timed block that runs past midnight appends its end date.
 */
export function detailWhenLabel(
  when: { day: YMD; endDay?: YMD; allDay: boolean; startHms: HMS | null; endHms: HMS | null },
  locale: string = uiLocale(),
): string {
  const dayText = formatIsoDate(ymdKey(when.day), locale, DETAIL_DATE)
  if (when.allDay || !when.startHms) return `${dayText} · All day`
  const range = timeRangeLabel(when.startHms, when.endHms, false)
  const spansDays = !!when.endDay && ymdKey(when.endDay) !== ymdKey(when.day)
  const endText = spansDays
    ? ` (+${formatIsoDate(ymdKey(when.endDay!), locale, { month: 'short', day: 'numeric', timeZone: 'UTC' })})`
    : ''
  return `${dayText} · ${range}${endText}`
}

const WEEKDAY_NAMES: Record<Weekday, string> = {
  MO: 'Mon',
  TU: 'Tue',
  WE: 'Wed',
  TH: 'Thu',
  FR: 'Fri',
  SA: 'Sat',
  SU: 'Sun',
}

const RECUR_UNITS: Record<RecurFreq, [string, string]> = {
  NONE: ['', ''],
  DAILY: ['day', 'days'],
  WEEKLY: ['week', 'weeks'],
  MONTHLY: ['month', 'months'],
  YEARLY: ['year', 'years'],
}

/** Readable recurrence rule for the details sheet ("Weekly on Mon, Wed", "Every 2 weeks"). */
export function recurrenceText(rule?: RecurrenceRule | null, locale: string = uiLocale()): string {
  if (!rule) return ''
  const freq = freqFromRule(rule)
  const interval = rule.interval && rule.interval > 1 ? Math.round(rule.interval) : 1
  let text: string
  if (freq === 'NONE') {
    // A FREQ the builder doesn't expose (HOURLY/MINUTELY/SECONDLY) — still say it.
    text = rule.freq.charAt(0) + rule.freq.slice(1).toLowerCase()
  } else if (interval > 1) {
    const [one, many] = RECUR_UNITS[freq]
    text = `Every ${interval} ${interval === 1 ? one : many}`
  } else {
    text = recurLabel(freq)
  }
  if (freq === 'WEEKLY' && rule.byday?.length) {
    text += ` on ${rule.byday.map((d) => WEEKDAY_NAMES[d.weekday]).join(', ')}`
  }
  if (rule.count) {
    text += ` · ${rule.count} times`
  } else if (rule.until) {
    const until = formatIsoDate(ymdKey(rule.until.date), locale, { month: 'short', day: 'numeric', year: 'numeric', timeZone: 'UTC' })
    text += ` · until ${until}`
  }
  return text
}