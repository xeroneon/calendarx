import { describe, expect, it } from 'vitest'
import type { CalendarItem, CalendarTask } from '@calendarx/calendar'
import { mergeItemPatch } from './item-patch.js'

describe('mergeItemPatch — explicit-null clearing', () => {
  const due = { kind: 'date' as const, date: { year: 2026, month: 12, day: 25 } }
  const base = {
    kind: 'task',
    uid: 'chore-espresso@xeroneon.dev',
    summary: 'Clean espresso machine',
    due,
  } as CalendarItem

  it('clears due when the patch sends an explicit null (No due date)', () => {
    const merged = mergeItemPatch(base, { summary: 'Clean espresso machine', due: null })
    expect('due' in merged).toBe(false)
    expect(merged.summary).toBe('Clean espresso machine')
  })

  it('keeps due when the patch omits it', () => {
    const merged = mergeItemPatch(base, { summary: 'Renamed' })
    expect((merged as CalendarTask).due).toEqual(due)
  })

  it('replaces due when the patch carries a new date', () => {
    const next = { kind: 'utc' as const, date: { year: 2026, month: 12, day: 26 }, time: { hour: 17, minute: 0, second: 0 } }
    const merged = mergeItemPatch(base, { due: next })
    expect((merged as CalendarTask).due).toEqual(next)
  })

  it('clears recurrence with an explicit null and leaves null-valued fields absent', () => {
    const recurring = { ...base, recurrence: { freq: 'DAILY' } } as unknown as CalendarItem
    const merged = mergeItemPatch(recurring, { recurrence: null })
    expect('recurrence' in merged).toBe(false)
  })
})
