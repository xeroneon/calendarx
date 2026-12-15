import { useSearch } from '@tanstack/react-router'
import * as React from 'react'
import { CalendarBrowser, type CalendarView } from '~/components/calendar/CalendarBrowser'
import { ConnectionScreen } from '~/components/connection/ConnectionScreen'
import { parseYmdKey } from '~/lib/calendar'
import { useConnectionStatus } from '~/hooks/useConnectionStatus'
import { AuthGate } from '~/components/AuthGate'

const VIEWS: CalendarView[] = ['agenda', 'month', 'week', 'day', 'tasks']

/**
 * Shared calendar page body (XER-693). Rendered identically at `/` (the new
 * home page) and at `/calendar` so the two routes can never drift apart. It owns
 * `view`/`date` parsing from the route search plus the AuthGate +
 * ConnectionScreen gating that used to live in the `/calendar` route file.
 */
export function CalendarPage(): React.ReactElement {
  const search = useSearch({ strict: false }) as Record<string, unknown>
  const rawView = typeof search.view === 'string' ? (search.view as CalendarView) : 'agenda'
  const view = VIEWS.includes(rawView) ? rawView : 'agenda'
  const rawDate = typeof search.date === 'string' ? search.date : undefined
  const date = rawDate && parseYmdKey(rawDate) ? rawDate : undefined
  return (
    <AuthGate>
      <CalendarRouteGate view={view} date={date} />
    </AuthGate>
  )
}

/** Show the "add your CalDAV server" screen on first run instead of an empty calendar. */
function CalendarRouteGate({ view, date }: { view: CalendarView; date?: string }): React.ReactElement {
  const status = useConnectionStatus()
  if (status.state === 'loading') return <div className="cl-empty">Loading…</div>
  if (status.state === 'empty') {
    return (
      <div className="cl-connect-wrap">
        <ConnectionScreen />
      </div>
    )
  }
  return <CalendarBrowser view={view} date={date} />
}
