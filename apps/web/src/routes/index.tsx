import { createFileRoute } from '@tanstack/react-router'
import { CalendarPage } from '~/components/calendar/CalendarPage'

/**
 * Home page (XER-693): the calendar is now the front door. `/` renders the exact
 * same component as `/calendar`, and the old Welcome splash is gone.
 */
export const Route = createFileRoute('/')({
  component: () => <CalendarPage />,
})
