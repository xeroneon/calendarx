import { describe, expect, it } from 'vitest'
import type { CalendarItem } from '@calendarx/sdk'
import { foldText, searchItems } from './search'
import { lastSyncedLabel } from './sync'

const event = (uid: string, summary: string, over: Partial<CalendarItem> = {}): CalendarItem =>
  ({
    uid,
    kind: 'event',
    summary,
    dtstart: { kind: 'date', date: { year: 2026, month: 10, day: 23 } },
    ...over,
  }) as CalendarItem

describe('palette search (XER-684)', () => {
  it('folds accents and case', () => {
    expect(foldText('  Café Olé ')).toBe('cafe ole')
  })

  it('ranks prefix matches above substring matches', () => {
    const hits = searchItems(
      [event('1', 'Lunch with Bob'), event('2', 'Bob’s birthday'), event('3', 'Standup')],
      'bob',
    )
    expect(hits.map((h) => h.label)).toEqual(['Bob’s birthday', 'Lunch with Bob'])
    expect(hits[0]!.hint).toBe('Oct 23')
  })

  it('matches location and description, and is empty for a blank query', () => {
    const items = [event('1', 'Sync', { location: 'Room 4B' }), event('2', 'Retro', { description: 'Zoom call' })]
    expect(searchItems(items, 'room').map((h) => h.uid)).toEqual(['1'])
    expect(searchItems(items, 'zoom').map((h) => h.uid)).toEqual(['2'])
    expect(searchItems(items, '   ')).toEqual([])
    expect(searchItems(items, 'nothing-matches')).toEqual([])
  })

  it('caps the number of rows and marks tasks', () => {
    const many = Array.from({ length: 60 }, (_, i) => event(String(i), `Event ${i}`))
    const hits = searchItems(many, 'event', 10)
    expect(hits).toHaveLength(10)
    const t = { uid: 't', kind: 'task', summary: 'Pay invoice', status: 'NEEDS-ACTION' } as CalendarItem
    expect(searchItems([t], 'invoice')[0]!.kind).toBe('task')
    expect(searchItems([t], 'invoice')[0]!.hint).toBe('No date')
  })
})

describe('sync label (XER-686)', () => {
  const now = 1_766_000_000_000
  it('reads sensibly at every scale', () => {
    expect(lastSyncedLabel(0, now)).toBe('Not synced yet')
    expect(lastSyncedLabel(now - 5_000, now)).toBe('Synced just now')
    expect(lastSyncedLabel(now - 4 * 60_000, now)).toBe('Synced 4 min ago')
    expect(lastSyncedLabel(now - 3 * 3600_000, now, 'en-US')).toMatch(/^Synced \d{2}:\d{2}/)
  })

  it('never reports a negative delta', () => {
    expect(lastSyncedLabel(now + 10_000, now)).toBe('Synced just now')
  })
})
