/**
 * Sync status copy (XER-686) — pure so the wording is testable without a DOM.
 */
import { uiLocale } from './calendar'

/**
 * Human label for the last successful calendar read.
 *
 * `updatedAt` is React Query's `dataUpdatedAt` (epoch ms); 0 means "not yet".
 * Under a minute reads "just now" so a 60s poll doesn't flicker between values.
 */
export function lastSyncedLabel(updatedAt: number, now: number = Date.now(), locale: string = uiLocale()): string {
  if (!updatedAt) return 'Not synced yet'
  const deltaSec = Math.max(0, Math.round((now - updatedAt) / 1000))
  if (deltaSec < 60) return 'Synced just now'
  const deltaMin = Math.round(deltaSec / 60)
  if (deltaMin < 60) return `Synced ${deltaMin} min ago`
  const time = new Intl.DateTimeFormat(locale, { hour: '2-digit', minute: '2-digit' }).format(new Date(updatedAt))
  return `Synced ${time}`
}
