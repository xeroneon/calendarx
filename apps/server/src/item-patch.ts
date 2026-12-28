/**
 * Merge a PATCH body over an existing item (pure).
 *
 * The route's PATCH contract is a shallow merge, which means a field the client
 * wants REMOVED has to arrive as an explicit JSON `null` (Android's `due: null`
 * when a reminder is changed to "No due date"). A plain spread would leave the
 * old value in place, so null sentinels that mean "clear" are deleted here.
 */
import type { CalendarItem } from '@calendarx/calendar'

/** Fields where an explicit `null` in the patch body removes the stored property. */
const CLEARABLE_FIELDS = ['due', 'dtstart', 'dtend', 'recurrence', 'geo'] as const

export function mergeItemPatch(base: CalendarItem, patchBody: Record<string, unknown>): CalendarItem {
  const merged = { ...base, ...patchBody } as CalendarItem & Record<string, unknown>
  for (const field of CLEARABLE_FIELDS) {
    if (Object.prototype.hasOwnProperty.call(patchBody, field) && patchBody[field] === null) {
      delete merged[field]
    }
  }
  return merged
}
