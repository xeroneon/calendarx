import { describe, expect, it } from 'vitest'
import type { CalendarItem, CalendarTask, Occurrence } from '@calendarx/sdk'
import { agendaWindowDays, buildAgenda } from './agenda'
import { addDays, occDay, ymdKey, type YMD } from './calendar'

const TODAY: YMD = { year: 2026, month: 12, day: 15 }

const allDayOcc = (uid: string, day: YMD, over: Partial<Occurrence> = {}): Occurrence =>
  ({
    uid,
    startUtc: `${ymdKey(day)}T08:00:00Z`,
    endUtc: `${ymdKey(day)}T08:00:00Z`,
    startLocal: `${day.year}-${day.month}-${day.day}`,
    endLocal: `${day.year}-${day.month}-${day.day}`,
    allDay: true,
    recurrenceId: { kind: 'date', date: day },
    ...over,
  }) as Occurrence

const timedOcc = (uid: string, startUtc: string, endUtc: string): Occurrence =>
  ({
    uid,
    startUtc,
    endUtc,
    startLocal: '2026-12-15T09:0',
    endLocal: '2026-12-15T10:0',
    allDay: false,
    recurrenceId: { kind: 'utc', date: TODAY, time: { hour: 9, minute: 0, second: 0 } },
  }) as Occurrence

const item = (uid: string, summary: string, over: Partial<CalendarItem> = {}): CalendarItem =>
  ({ uid, kind: 'event', summary, ...over }) as CalendarItem

const task = (over: Partial<CalendarTask> & { uid: string; summary: string }): CalendarTask =>
  ({ kind: 'task', ...over }) as CalendarTask

function byUid(...items: CalendarItem[]): Map<string, CalendarItem> {
  const map = new Map<string, CalendarItem>()
  for (const it of items) map.set(it.uid, it)
  return map
}

describe('agenda model (XER-683)', () => {
  it('builds a rolling window from today', () => {
    const days = agendaWindowDays(TODAY, 3)
    expect(days.map(ymdKey)).toEqual(['2026-12-15', '2026-12-16', '2026-12-17'])
    expect(agendaWindowDays(TODAY, 1)).toHaveLength(1)
    expect(agendaWindowDays(TODAY, 0)).toHaveLength(1)
  })

  it('groups by day with Today/Tomorrow labels and all-day first', () => {
    const a = item('a', 'Holiday party')
    const b = item('b', 'Standup')
    const c = item('c', 'Dentist')
    const agenda = buildAgenda({
      occurrences: [
        timedOcc('b', '2026-12-15T17:00:00Z', '2026-12-15T17:30:00Z'),
        allDayOcc('a', TODAY),
        allDayOcc('c', addDays(TODAY, 1)),
      ],
      byUid: byUid(a, b, c),
      tasks: [],
      days: agendaWindowDays(TODAY, 3),
      today: TODAY,
      locale: 'en-US',
    })
    expect(agenda.sections.map((s) => s.label)).toEqual(['Today', 'Tomorrow'])
    expect(agenda.sections[0]!.entries.map((e) => e.summary)).toEqual(['Holiday party', 'Standup'])
    expect(agenda.sections[0]!.entries[0]!.kind).toBe('event')
    expect(agenda.total).toBe(3)
  })

  it('skips empty days and keeps tasks in their day with a due label', () => {
    const t = task({
      uid: 't1',
      summary: 'File taxes',
      due: { kind: 'date', date: addDays(TODAY, 2) },
    })
    const agenda = buildAgenda({
      occurrences: [],
      byUid: byUid(),
      tasks: [t],
      days: agendaWindowDays(TODAY, 5),
      today: TODAY,
      locale: 'en-US',
    })
    expect(agenda.sections).toHaveLength(1)
    expect(agenda.sections[0]!.date).toBe('2026-12-17')
    expect(agenda.sections[0]!.entries[0]).toMatchObject({ kind: 'task', dueLabel: 'Dec 17', done: false })
  })

  it('rings undated open tasks out separately and keeps completed ones visible', () => {
    const agenda = buildAgenda({
      occurrences: [],
      byUid: byUid(),
      tasks: [
        task({ uid: 't1', summary: 'Someday', status: 'NEEDS-ACTION' }),
        task({ uid: 't2', summary: 'Done thing', status: 'COMPLETED', due: { kind: 'date', date: TODAY } }),
      ],
      days: agendaWindowDays(TODAY, 2),
      today: TODAY,
      locale: 'en-US',
    })
    expect(agenda.undated.map((t) => t.summary)).toEqual(['Someday'])
    expect(agenda.sections[0]!.entries[0]).toMatchObject({ summary: 'Done thing', done: true })
  })

  it('drops occurrences outside the window and uses the item summary', () => {
    const outside = allDayOcc('x', addDays(TODAY, 40))
    const inside = allDayOcc('y', TODAY)
    const agenda = buildAgenda({
      occurrences: [outside, inside],
      byUid: byUid(item('x', 'Far away'), item('y', 'Today thing')),
      tasks: [],
      days: agendaWindowDays(TODAY, 7),
      today: TODAY,
      locale: 'en-US',
    })
    expect(agenda.total).toBe(1)
    expect(agenda.sections[0]!.entries[0]!.summary).toBe('Today thing')
    expect(occDay(outside)).not.toBe(occDay(inside))
  })
})
