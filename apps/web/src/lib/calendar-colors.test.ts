import { describe, expect, it } from 'vitest'
import type { CalendarCollection } from '@calendarx/sdk'
import {
  FALLBACK_CALENDAR_COLORS,
  calendarColorMap,
  fallbackCalendarColor,
  isCalendarColor,
  resolveCalendarColor,
} from './calendar-colors'

describe('calendar colours', () => {
  it('accepts hex (incl. 8-digit CalDAV alpha) and rgb/hsl colours', () => {
    expect(isCalendarColor('#4f46e5')).toBe(true)
    expect(isCalendarColor('#FF0000FF')).toBe(true)
    expect(isCalendarColor('#abc')).toBe(true)
    expect(isCalendarColor(' rgb(1, 2, 3) ')).toBe(true)
    expect(isCalendarColor('hsl(200 50% 40%)')).toBe(true)
    expect(isCalendarColor('not-a-color')).toBe(false)
    expect(isCalendarColor('')).toBe(false)
    expect(isCalendarColor(undefined)).toBe(false)
    expect(isCalendarColor('url(javascript:alert(1))')).toBe(false)
  })

  it('uses the server colour when valid and trims it', () => {
    expect(resolveCalendarColor('work', ' #123456 ')).toBe('#123456')
  })

  it('falls back to a deterministic palette colour per key', () => {
    const a = resolveCalendarColor('work', undefined)
    const b = resolveCalendarColor('work', null)
    expect(a).toBe(b)
    expect(FALLBACK_CALENDAR_COLORS).toContain(a)
    expect(resolveCalendarColor('work', 'bogus')).toBe(a)
    // Different keys should not all collapse onto one colour.
    const colors = new Set(['work', 'personal', 'birthdays', 'holidays'].map((k) => fallbackCalendarColor(k)))
    expect(colors.size).toBeGreaterThan(1)
  })

  it('builds a colour per collection', () => {
    const cals: CalendarCollection[] = [
      { key: '/a/', displayName: 'A', color: '#111111' },
      { key: '/b/', displayName: 'B' },
    ]
    const map = calendarColorMap(cals)
    expect(map['/a/']).toBe('#111111')
    expect(map['/b/']).toBe(fallbackCalendarColor('/b/'))
  })
})
