/**
 * Recurring-series edit scope (XER-685) — pure, so the destructive part is
 * unit-tested instead of only exercised through a live CalDAV server.
 *
 * CalendarX's server is a thin proxy: one item = one `.ics` resource. There are
 * two honest ways to change a single occurrence of a series:
 *
 *  - `EXDATE` on the master + a standalone replacement event (what we do — it
 *    also works on servers that reject detached `RECURRENCE-ID` overrides), and
 *  - a `RECURRENCE-ID` override resource.
 *
 * `splitSeriesEdit` builds the first: the master keeps its UID/RRULE and gains
 * the excluded occurrence, while the edited fields move into a fresh standalone
 * item with a new UID. Nothing else in the series changes.
 */
import type { CalTime, CalendarItem } from '@calendarx/calendar'

export interface SeriesSplit {
  master: CalendarItem
  /** Standalone replacement — same content as the edit, no RRULE. */
  detached: CalendarItem
  /** True when the occurrence was already excluded (idempotent re-save). */
  alreadyExcluded: boolean
}

/** Compare two authored times by their field content (kind, date, time, zone). */
export function sameCalTime(a: CalTime, b: CalTime): boolean {
  if (a.kind !== b.kind) return false
  if (a.date.year !== b.date.year || a.date.month !== b.date.month || a.date.day !== b.date.day) return false
  const at = 'time' in a ? a.time : undefined
  const bt = 'time' in b ? b.time : undefined
  if ((at?.hour ?? 0) !== (bt?.hour ?? 0) || (at?.minute ?? 0) !== (bt?.minute ?? 0)) return false
  const az = a.kind === 'zoned' ? a.tzid : ''
  const bz = b.kind === 'zoned' ? b.tzid : ''
  return az === bz
}

/**
 * Apply a single-occurrence edit to a recurring master.
 *
 * @param existing  the stored master item (must carry a recurrence rule)
 * @param merged    the edited item (patch already applied, same uid as master)
 * @param occurrence the occurrence the user edited (its RECURRENCE-ID)
 * @param newUid    uid for the standalone replacement
 */
export function splitSeriesEdit(
  existing: CalendarItem,
  merged: CalendarItem,
  occurrence: CalTime,
  newUid: string,
): SeriesSplit {
  const exdate = existing.exdate ?? []
  const alreadyExcluded = exdate.some((e) => sameCalTime(e, occurrence))
  const master: CalendarItem = {
    ...existing,
    exdate: alreadyExcluded ? exdate : [...exdate, occurrence],
  }
  const detached: CalendarItem = {
    ...merged,
    uid: newUid,
    recurrence: undefined,
    recurrenceId: undefined,
    exdate: undefined,
  }
  return { master, detached, alreadyExcluded }
}
