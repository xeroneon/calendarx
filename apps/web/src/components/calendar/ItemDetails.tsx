'use client'

/**
 * Read-only event/task details sheet (XER-695).
 *
 * Tapping an event in the week or day grid used to do nothing at all — the
 * time-grid spans only knew how to drag. Now a tap opens this sheet: the full
 * summary, the tapped occurrence's date/time, location, attendees, reminders
 * and notes, plus an Edit button that hands off to `ItemDialog`.
 */
import * as React from 'react'
import { Button, Dialog } from '@calendarx/ui'
import type { CalendarItem, CalTime, Occurrence } from '@calendarx/sdk'
import type { Attendee, HMS, YMD } from '@calendarx/calendar'
import {
  addDays,
  alarmLabelFor,
  alarmMinutesFrom,
  dateToYmd,
  detailWhenLabel,
  occDay,
  occTime,
  recurrenceText,
} from '~/lib/calendar'
import { hmsOfMinutes, itemDurationMinutes } from '~/lib/span-model'

export interface ItemDetailTarget {
  item: CalendarItem
  /** The occurrence that was tapped (recurring events expand to many). */
  occurrence?: Occurrence
  /** RECURRENCE-ID of the tapped occurrence, so Edit keeps its scope. */
  occurrenceStart?: CalTime
}

export interface ItemDetailsProps extends ItemDetailTarget {
  calendarName?: string
  calendarColor?: string
  locale: string
  onEdit: () => void
  onDelete: () => void
  onClose: () => void
}

/** Start date/time + end for the tapped occurrence, or the item's own start. */
function whenParts(item: CalendarItem, occurrence: Occurrence | undefined): {
  day: YMD
  endDay?: YMD
  allDay: boolean
  startHms: HMS | null
  endHms: HMS | null
} {
  if (occurrence) {
    const start = occTime(occurrence)
    const endDate = new Date(occurrence.endUtc)
    const hasEnd = !Number.isNaN(endDate.getTime())
    const endDay = hasEnd ? dateToYmd(endDate) : undefined
    return {
      day: occDay(occurrence),
      endDay,
      allDay: occurrence.allDay,
      startHms: start,
      endHms: hasEnd ? { hour: endDate.getHours(), minute: endDate.getMinutes(), second: 0 } : null,
    }
  }
  const time = item.kind === 'task' ? (item.due ?? item.dtstart) : item.dtstart
  if (!time) return { day: { year: 1970, month: 1, day: 1 }, allDay: true, startHms: null, endHms: null }
  if (time.kind === 'date') return { day: time.date, allDay: true, startHms: null, endHms: null }
  const startMin = time.time.hour * 60 + time.time.minute
  const total = startMin + itemDurationMinutes(item)
  const dayOffset = Math.floor(total / 1440)
  return {
    day: time.date,
    endDay: dayOffset > 0 ? addDays(time.date, dayOffset) : time.date,
    allDay: false,
    startHms: { hour: time.time.hour, minute: time.time.minute, second: 0 },
    endHms: hmsOfMinutes(total % 1440),
  }
}

function attendeeLabel(a: Attendee): string {
  const email = a.uri.replace(/^mailto:/i, '')
  return a.cn ? `${a.cn} (${email})` : email
}

export function ItemDetails({
  item,
  occurrence,
  calendarName,
  calendarColor,
  locale,
  onEdit,
  onDelete,
  onClose,
}: ItemDetailsProps): React.ReactElement {
  const isTask = item.kind === 'task'
  const title = item.summary?.trim() || (isTask ? 'Untitled task' : 'Untitled event')
  const when = whenParts(item, occurrence)
  const whenLabel = detailWhenLabel(when, locale)
  const repeats = recurrenceText(item.recurrence, locale)
  const reminders = (item.alarms ?? []).map((a) =>
    a.proximity === 'ARRIVE'
      ? 'On arrival'
      : a.proximity === 'DEPART'
        ? 'On departure'
        : alarmLabelFor(alarmMinutesFrom(a)),
  )
  const geo = item.geo
  const geofence = geo
    ? `${geo.title || geo.address || `${geo.lat.toFixed(4)}, ${geo.lon.toFixed(4)}`}${geo.radius ? ` · ${geo.radius} m radius` : ''}`
    : ''
  const attendees = (item.attendees ?? []).map(attendeeLabel)
  const notes = item.description?.trim()

  const allRows: [string, string][] = [
    [isTask ? 'Due' : 'When', whenLabel],
    ['Repeats', repeats],
    ['Location', item.location?.trim() ?? ''],
    ['Geofence', geofence],
    ['Attendees', attendees.join(', ')],
    ['Reminders', reminders.join(', ')],
  ]
  const rows = allRows.filter((r) => r[1].length > 0)

  const subtitle = (
    <span className="cl-detail-sub">
      {calendarColor ? <span className="cl-detail-dot" style={{ background: calendarColor }} aria-hidden /> : null}
      {isTask ? 'Task' : 'Event'}
      {calendarName ? ` · ${calendarName}` : ''}
    </span>
  )

  return (
    <Dialog
      open
      onOpenChange={(open) => {
        if (!open) onClose()
      }}
      title={title}
      description={subtitle}
      width={440}
    >
      <div className="cl-detail">
        {isTask && item.status === 'COMPLETED' ? <p className="cl-detail-state">Completed</p> : null}
        {rows.length > 0 ? (
          <dl className="cl-detail-list">
            {rows.map(([label, value]) => (
              <div key={label} className="cl-detail-row">
                <dt>{label}</dt>
                <dd>{value}</dd>
              </div>
            ))}
          </dl>
        ) : null}
        {notes ? (
          <div className="cl-detail-notes-wrap">
            <span className="cl-detail-label">Notes</span>
            <p className="cl-detail-notes">{notes}</p>
          </div>
        ) : null}
        <div className="cl-detail-actions">
          <Button type="button" size="sm" variant="ghost" onClick={onDelete} className="cl-detail-delete">
            Delete
          </Button>
          <div className="cl-detail-actions-right">
            <Button type="button" size="sm" variant="ghost" onClick={onClose}>
              Close
            </Button>
            <Button type="button" size="sm" variant="primary" onClick={onEdit}>
              Edit
            </Button>
          </div>
        </div>
      </div>
    </Dialog>
  )
}
