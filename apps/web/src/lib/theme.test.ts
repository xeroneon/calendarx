import { describe, expect, it } from 'vitest'
import { normalizeThemePreference, resolveThemePreference } from './theme'

describe('theme preference helpers', () => {
  it('normalizes stored values to a supported preference', () => {
    expect(normalizeThemePreference('light')).toBe('light')
    expect(normalizeThemePreference('dark')).toBe('dark')
    expect(normalizeThemePreference('system')).toBe('system')
    expect(normalizeThemePreference(null)).toBe('system')
    expect(normalizeThemePreference('sepia')).toBe('system')
  })

  it('resolves explicit preferences regardless of the system scheme', () => {
    expect(resolveThemePreference('light', true)).toBe('light')
    expect(resolveThemePreference('dark', false)).toBe('dark')
  })

  it('follows the system scheme when set to system', () => {
    expect(resolveThemePreference('system', true)).toBe('dark')
    expect(resolveThemePreference('system', false)).toBe('light')
  })
})
