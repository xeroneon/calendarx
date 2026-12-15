/**
 * Agenda model (XER-683) — pure, so it is unit-testable in the node test env
 * (apps/web has no jsdom; see the Test constraint in the calendarx-app skill).
 *
 * The agenda answers the question a month grid cannot: "what is next?". It
 * groups expanded occurrences and dated tasks into one chronological list, with
 * multi-day/all-day events pinned to the day they start and unscheduled tasks in
 * a trailing section.
 */
import type { CalendarItem, CalendarTask, Occurrence } from '@calendarx/sdk'
import { addDays, formatIsoDate, occDay, taskDueKey, ymdKey, type YMD } from './calendar'

export interface AgendaEvent {
  kind: 'event'
  id: string
  summary: string
  /** "09:00 – 10:30" for timed items, "All day" otherwise. */
  timeLabel: string
  allDay: boolean
  startUtc: string
}

export interface AgendaTask {
  kind: 'task'
  id: string
  summary: string
  /** "Oct 19 06:40" or "Oct 19" — '' when the task has no date. */
  dueLabel: string
  done: boolean
  percent: number | null
}

export type AgendaEntry = AgendaEvent | AgendaTask

export interface AgendaSection {
  /** Day key `YYYY-MM-DD`. */
  date: string
  /** "Today", "Tomorrow", or a locale-formatted weekday + date. */
  label: string
  entries: AgendaEntry[]
}

export interface Agenda {
  sections: AgendaSection[]
  /** Open tasks with no due/start — shown after the dated list. */
  undated: AgendaTask[]
  /** Events + dated tasks in the window (undated tasks excluded). */
  total: number
}

/** The rolling window the agenda looks at: today plus `count - 1` days. */
export function agendaWindowDays(today: YMD, count = 14): YMD[] {
  return Array.from({ length: Math.max(1, count) }, (_, i) => addDays(today, i))
}

function timeRange(startUtc: string, endUtc: string, locale: string): string {
  const fmt = (iso: string): string => {
    const d = new Date(iso)
    if (Number.isNaN(d.getTime())) return ''
    return new Intl.DateTimeFormat(locale, { hour: '2-digit', minute: '2-digit' }).format(d)
  }
  const a = fmt(startUtc)
  const b = fmt(endUtc)
  return a && b && a !== b ? `${a} – ${b}` : a || '—'
}

/**
 * Build the agenda. `tasks` may include completed/cancelled rows — they are
 * carried through with `done` so the row can strike them, never silently hidden.
 */
export function buildAgenda({
  occurrences,
  byUid,
  tasks,
  days,
  today,
  locale = 'en-US',
}: {
  occurrences: Occurrence[]
  /** uid → item, for summaries (an Occurrence carries only times). */
  byUid: Map<string, CalendarItem>
  tasks: CalendarTask[]
  days: YMD[]
  today: YMD
  locale?: string
}): Agenda {
  const todayKey = ymdKey(today)
  const tomorrowKey = ymdKey(addDays(today, 1))
  const inWindow = new Set(days.map((d) => ymdKey(d)))

  const byDay = new Map<string, AgendaEntry[]>()
  const push = (day: string, entry: AgendaEntry): void => {
    const list = byDay.get(day) ?? []
    list.push(entry)
    byDay.set(day, list)
  }

  for (const o of occurrences) {
    const day = ymdKey(occDay(o))
    if (!inWindow.has(day)) continue
    push(day, {
      kind: 'event',
      id: `${o.uid}|${o.startLocal}`,
      summary: byUid.get(o.uid)?.summary ?? '',
      allDay: o.allDay,
      startUtc: o.startUtc,
      timeLabel: o.allDay ? 'All day' : timeRange(o.startUtc, o.endUtc, locale),
    })
  }

  const undated: AgendaTask[] = []
  for (const t of tasks) {
    const entry: AgendaTask = {
      kind: 'task',
      id: t.uid,
      summary: t.summary ?? '',
      dueLabel: taskDueLabel(t, locale),
      done: t.status === 'COMPLETED',
      percent: t.percentComplete ?? null,
    }
    const key = taskDueKey(t)
    if (!key) {
      undated.push(entry)
      continue
    }
    const day = key.split('|')[0]!
    if (!inWindow.has(day)) continue
    push(day, entry)
  }

  const sections: AgendaSection[] = []
  let total = 0
  for (const day of days) {
    const key = ymdKey(day)
    const entries = byDay.get(key)
    if (!entries || entries.length === 0) continue
    entries.sort(compareEntries)
    total += entries.length
    sections.push({
      date: key,
      label: key === todayKey ? 'Today' : key === tomorrowKey ? 'Tomorrow' : dayLabel(key, locale),
      entries,
    })
  }

  undated.sort((a, b) => a.summary.localeCompare(b.summary))
  return { sections, undated, total }
}

/** All-day first, then by start instant; tasks after events at the same time. */
function compareEntries(a: AgendaEntry, b: AgendaEntry): number {
  if (a.kind === 'event' && a.allDay !== (b.kind === 'event' && b.allDay)) return a.allDay ? -1 : 1
  if (a.kind === 'event' && b.kind === 'event') return a.startUtc.localeCompare(b.startUtc)
  if (a.kind === 'event') return -1
  if (b.kind === 'event') return 1
  return a.dueLabel.localeCompare(b.dueLabel) || a.summary.localeCompare(b.summary)
}

function dayLabel(iso: string, locale: string): string {
  return formatIsoDate(iso, locale, { weekday: 'long', month: 'short', day: 'numeric', timeZone: 'UTC' })
}

function taskDueLabel(t: CalendarTask, locale: string): string {
  const d = t.due ?? t.dtstart
  if (!d) return ''
  const day = formatIsoDate(ymdKey(d.date), locale, { month: 'short', day: 'numeric', timeZone: 'UTC' })
  if (d.kind === 'date') return day
  const time = formatHmsShort(d.time)
  return time ? `${day} ${time}` : day
}

function formatHmsShort(t: { hour: number; minute: number }): string {
  return `${String(t.hour).padStart(2, '0')}:${String(t.minute).padStart(2, '0')}`
}
