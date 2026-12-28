import { describe, expect, it } from 'vitest'
import { parseNominatim } from './geocode.js'

describe('parseNominatim', () => {
  it('maps the first Nominatim result to lat/lon/displayName', () => {
    const place = parseNominatim([{ lat: '38.3566', lon: '-121.9877', display_name: 'Target, Vacaville, CA' }])
    expect(place).toEqual({ lat: 38.3566, lon: -121.9877, displayName: 'Target, Vacaville, CA' })
  })

  it('returns null for empty/invalid/out-of-range results', () => {
    expect(parseNominatim([])).toBeNull()
    expect(parseNominatim(null)).toBeNull()
    expect(parseNominatim([{ lat: 'abc', lon: '1' }])).toBeNull()
    expect(parseNominatim([{ lat: '91', lon: '0' }])).toBeNull()
    expect(parseNominatim([{ lat: '0', lon: '-181' }])).toBeNull()
  })
})
