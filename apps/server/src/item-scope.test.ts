import { describe, expect, it } from 'vitest'
import type { CalTime, CalendarItem } from '@calendarx/calendar'
import { sameCalTime, splitSeriesEdit } from './item-scope.js'

const occ = (day: number): CalTime => ({ kind: 'zoned', date: { year: 2026, month: 12, day }, time: { hour: 9, minute: 0, second: 0 }, tzid: 'America/Los_Angeles' })

const master = (over: Partial<CalendarItem> = {}): CalendarItem =>
  ({
    kind: 'event',
    uid: 'evt_master',
    summary: 'Weekly standup',
    dtstart: { kind: 'zoned', date: { year: 2026, month: 12, day: 1 }, time: { hour: 9, minute: 0, second: 0 }, tzid: 'America/Los_Angeles' },
    recurrence: { freq: 'WEEKLY', interval: 1 },
    ...over,
  }) as CalendarItem

describe('recurring edit scope (XER-685)', () => {
  it('compares authored times by content', () => {
    expect(sameCalTime(occ(8), occ(8))).toBe(true)
    expect(sameCalTime(occ(8), occ(9))).toBe(false)
    expect(sameCalTime(occ(8), { ...occ(8), time: { hour: 10, minute: 0, second: 0 } } as CalTime)).toBe(false)
    expect(sameCalTime(occ(8), { ...occ(8), tzid: 'UTC' } as CalTime)).toBe(false)
  })

  it('excludes one occurrence on the master and detaches the edit', () => {
    const edit = { ...master(), summary: 'Standup (moved)' }
    const { master: next, detached, alreadyExcluded } = splitSeriesEdit(master(), edit, occ(8), 'evt_new')
    expect(alreadyExcluded).toBe(false)
    expect(next.uid).toBe('evt_master')
    expect(next.recurrence).toEqual({ freq: 'WEEKLY', interval: 1 })
    expect(next.exdate).toEqual([occ(8)])
    expect(detached.uid).toBe('evt_new')
    expect(detached.summary).toBe('Standup (moved)')
    expect(detached.recurrence).toBeUndefined()
    expect(detached.recurrenceId).toBeUndefined()
    expect(detached.exdate).toBeUndefined()
    // The master's other fields are untouched.
    expect(next.summary).toBe('Weekly standup')
  })

  it('keeps earlier exclusions and is idempotent on re-save', () => {
    const once = splitSeriesEdit(master(), master(), occ(8), 'evt_new')
    const again = splitSeriesEdit(once.master, master({ summary: 'Edited again' }), occ(8), 'evt_new2')
    expect(again.alreadyExcluded).toBe(true)
    expect(again.master.exdate).toHaveLength(1)
    expect(again.detached.summary).toBe('Edited again')
  })
})
