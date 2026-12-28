'use client'

/**
 * Create/edit dialog (XER-549 keeps the XER-306 field set, swaps the date and
 * time fields onto the UI SDK).
 *
 * The date field is a `DatePicker`: type `31.12.2026` in the visitor's own
 * order, a calendar opens on demand, and invalid input sets `aria-invalid`
 * while the previous value stays. Times are SDK `TimeInput` spinbuttons (hour /
 * minute / AM-PM, keyboard driven) instead of the native inputs.
 */
import * as React from 'react'
import { useMutation } from '@tanstack/react-query'
import { Button, Checkbox, Dialog, Select } from '@calendarx/ui'
import type { CalendarCollection, CalendarItem, CalTime } from '@calendarx/sdk'
import type { Alarm, GeoLocation, HMS, YMD } from '@calendarx/calendar'
import {
  DatePicker,
  DatePickerContent,
  DatePickerHint,
  DatePickerInput,
  DatePickerTrigger,
} from '@ui-sdk/react/date-picker'
import { TimeInput } from '@ui-sdk/react/time-input'
import { createItem, geocodePlace, updateItem } from '~/server/calendar'
import { authCall } from '~/lib/auth-call'
import {
  ALARM_PRESETS,
  RECUR_FREQS,
  WEEKDAY_CODES,
  alarmLabelFor,
  alarmMinutesFrom,
  attendeesToText,
  parseAttendeeEmails,
  buildRule,
  calTimeFromInputs,
  formatHms,
  hmsFromInput,
  recurLabel,
  ruleToState,
  triggerForMinutes,
  ymdKey,
  type ByDayEntry,
  type RecurFreq,
  type Weekday,
} from '~/lib/calendar'
import { durationFromMinutes, itemDurationMinutes, spanEndLabel, spanTimeLabel } from '~/lib/span-model'

export interface EditTarget {
  kind: 'event' | 'task'
  item?: CalendarItem
  /** Collection the item belongs to (editing) — defaults to the active calendar. */
  calKey?: string
  /** Optional pre-filled creation date (set when creating from a grid cell). */
  date?: YMD
  /** Optional pre-filled time range (set when a drag drew a block). */
  range?: { start: number; end: number }
  /** RECURRENCE-ID of the occurrence being edited (enables recurrence scope). */
  occurrenceStart?: CalTime
}

/** Parse an item's DTSTART/DUE into (allDay, date, time) for the form. */
function calTimeToForm(t?: { kind: string; date: YMD; time?: HMS } | null): { allDay: boolean; ymd: YMD; hms: HMS | null } | null {
  if (!t) return null
  return { allDay: t.kind === 'date', ymd: t.date, hms: t.kind === 'date' ? null : (t.time ?? null) }
}

export function ItemDialog({
  target,
  defaultDate,
  calKey,
  calendars,
  locale,
  onClose,
  onSaved,
}: {
  target: EditTarget
  defaultDate: YMD
  calKey: string
  calendars: CalendarCollection[]
  locale: string
  onClose: () => void
  onSaved: () => void
}): React.ReactElement {
  const existing = target.item
  const editKind = existing?.kind ?? target.kind
  const existingTask = existing?.kind === 'task' ? existing : null
  const existingEvent = existing?.kind === 'event' ? existing : null
  const dt = existing ? calTimeToForm(editKind === 'task' ? (existingTask?.due ?? existingTask?.dtstart) : existingEvent?.dtstart) : null
  const ruleState = ruleToState(existing?.recurrence)

  // Resolve the calendar the item actually lives on (an edited item is fixed to
  // its source collection; a new item goes to the active calendar when visible).
  const effectiveCalKey = existing
    ? (target.calKey ?? calKey)
    : calendars.some((c) => c.key === calKey)
      ? calKey
      : (calendars[0]?.key ?? calKey)

  const [summary, setSummary] = React.useState(existing?.summary ?? '')
  const [kind, setKind] = React.useState<'event' | 'task'>(editKind)
  const [allDay, setAllDay] = React.useState(dt?.allDay ?? false)
  const [startDate, setStartDate] = React.useState(dt ? ymdKey(dt.ymd) : ymdKey(defaultDate))
  const [startTime, setStartTime] = React.useState(
    target.range ? spanTimeLabel(target.range.start) : dt?.hms ? formatHms(dt.hms) : '09:00',
  )
  const [durMin, setDurMin] = React.useState(
    target.range
      ? target.range.end - target.range.start
      : dt
        ? itemDurationMinutes(existing && existing.kind === 'event' ? existing : undefined)
        : 60,
  )
  const [dueDate, setDueDate] = React.useState(dt ? ymdKey(dt.ymd) : ymdKey(defaultDate))
  const [dueTime, setDueTime] = React.useState(dt?.hms ? formatHms(dt.hms) : '17:00')
  const [location, setLocation] = React.useState(existing?.location ?? '')
  const [attendeesText, setAttendeesText] = React.useState(attendeesToText(existing?.attendees))
  const [desc, setDesc] = React.useState(existing?.description ?? '')
  const [done, setDone] = React.useState(existing?.kind === 'task' && existing.status === 'COMPLETED')

  // Recurrence rule-builder state (XER-306).
  const [freq, setFreq] = React.useState<RecurFreq>(ruleState.freq)
  const [interval, setInterval] = React.useState(ruleState.interval)
  const [byday, setByday] = React.useState<ByDayEntry[]>(ruleState.byday)
  // Alarms list — display minutes-before per time-based alarm (XER-306 full dialog).
  // Geofenced alarms (proximity) are tracked separately below.
  const [alarms, setAlarms] = React.useState<number[]>(
    (existing?.alarms ?? []).filter((a) => !a.proximity).map((a) => alarmMinutesFrom(a)),
  )

  // Geofenced reminders: structured location + RFC 9074 PROXIMITY alarms.
  const initialGeo = existing?.geo
  const [geoLat, setGeoLat] = React.useState(initialGeo ? String(initialGeo.lat) : '')
  const [geoLon, setGeoLon] = React.useState(initialGeo ? String(initialGeo.lon) : '')
  const [geoRadius, setGeoRadius] = React.useState(String(initialGeo?.radius ?? 150))
  const [geoTitle, setGeoTitle] = React.useState(initialGeo?.title ?? '')
  const [geoAddress, setGeoAddress] = React.useState(initialGeo?.address ?? '')
  const [arrive, setArrive] = React.useState((existing?.alarms ?? []).some((a) => a.proximity === 'ARRIVE'))
  const [depart, setDepart] = React.useState((existing?.alarms ?? []).some((a) => a.proximity === 'DEPART'))
  const [geoNotice, setGeoNotice] = React.useState<string | null>(null)
  const [geoBusy, setGeoBusy] = React.useState(false)

  const [destCal, setDestCal] = React.useState<string>(effectiveCalKey)

  /* ---- validation + focus + recurrence scope (XER-685) ------------------ */
  // Submitting with no title used to do nothing at all (the button was disabled),
  // so the dialog looked broken. Now it explains itself and puts focus on the
  // field it is complaining about.
  const [error, setError] = React.useState<string | null>(null)
  const summaryRef = React.useRef<HTMLInputElement | null>(null)
  // Editing one occurrence of a series must not silently rewrite the series.
  const recurring = !!existing?.recurrence && kind === 'event' && !!target.occurrenceStart
  const [scope, setScope] = React.useState<'all' | 'this'>('all')

  // Return focus to the control that opened the dialog (WCAG 2.4.3).
  React.useEffect(() => {
    const opener = document.activeElement as HTMLElement | null
    return () => {
      if (opener && opener !== document.body && document.contains(opener)) opener.focus()
    }
  }, [])

  const save = useMutation({
    mutationFn: (payload: { kind: 'event' | 'task'; calKey: string; uid?: string; body: Record<string, unknown>; scope?: 'all' | 'this'; occurrenceStart?: CalTime }) => {
      if (payload.uid) {
        const uid = payload.uid // widened-safe capture (closure doesn't preserve narrowing)
        return authCall(() =>
          updateItem({
            data: {
              key: payload.calKey,
              uid,
              patch: payload.body,
              ...(payload.scope === 'this' ? { scope: 'this' as const, occurrenceStart: payload.occurrenceStart } : {}),
            },
          }),
        )
      }
      return authCall(() => createItem({ data: { key: payload.calKey, item: payload.body as unknown as CalendarItem } }))
    },
    onSuccess: () => {
      onSaved()
      onClose()
    },
  })

  const useMyLocation = (): void => {
    if (typeof navigator === 'undefined' || !navigator.geolocation) {
      setGeoNotice('Location is not available in this browser.')
      return
    }
    setGeoBusy(true)
    setGeoNotice(null)
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setGeoLat(pos.coords.latitude.toFixed(6))
        setGeoLon(pos.coords.longitude.toFixed(6))
        setGeoBusy(false)
        setGeoNotice('Coordinates filled from your current location.')
      },
      (err) => {
        setGeoBusy(false)
        setGeoNotice(err.message ? `Couldn’t get location: ${err.message}` : 'Couldn’t get location.')
      },
      { enableHighAccuracy: true, timeout: 10_000 },
    )
  }

  const findCoordinates = (): void => {
    const query = location.trim()
    if (!query) {
      setGeoNotice('Type an address or place in Location first.')
      return
    }
    setGeoBusy(true)
    setGeoNotice(null)
    void authCall(() => geocodePlace({ data: { query } }))
      .then((res) => {
        setGeoBusy(false)
        if (!res.place) {
          setGeoNotice(`No match for “${query}”.`)
          return
        }
        setGeoLat(res.place.lat.toFixed(6))
        setGeoLon(res.place.lon.toFixed(6))
        if (!geoAddress.trim()) setGeoAddress(res.place.displayName)
        if (!geoTitle.trim()) setGeoTitle(location.trim())
        setGeoNotice(`Found: ${res.place.displayName || query}`)
      })
      .catch((err: unknown) => {
        setGeoBusy(false)
        setGeoNotice(`Couldn’t look up that place: ${err instanceof Error ? err.message : String(err)}`)
      })
  }

  const submit = (): void => {
    if (!summary.trim()) {
      setError(kind === 'task' ? 'Give the task a title before saving.' : 'Give the event a title before saving.')
      summaryRef.current?.focus()
      return
    }
    setError(null)
    const startYmd = startDate ? { year: Number(startDate.slice(0, 4)), month: Number(startDate.slice(5, 7)), day: Number(startDate.slice(8, 10)) } : null
    if (!startYmd) {
      setError('Pick a valid date (for example 31.12.2026).')
      return
    }
    // Geofence validation: lat+lon must be a valid pair; arrive/depart needs one.
    const latRaw = geoLat.trim()
    const lonRaw = geoLon.trim()
    const hasGeoInput = latRaw !== '' || lonRaw !== ''
    const lat = Number(latRaw)
    const lon = Number(lonRaw)
    const geoValid = latRaw !== '' && lonRaw !== '' && Number.isFinite(lat) && Number.isFinite(lon) && Math.abs(lat) <= 90 && Math.abs(lon) <= 180
    if (hasGeoInput && !geoValid) {
      setGeoNotice('Latitude must be -90..90 and longitude -180..180 (or clear both to remove the geofence).')
      return
    }
    if ((arrive || depart) && !geoValid) {
      setGeoNotice('Set coordinates (or use “Find coordinates”) for the arrive/depart reminder.')
      return
    }
    const body: Record<string, unknown> = {
      summary: summary.trim(),
      description: desc,
    }
    const locationTrim = location.trim()
    if (locationTrim) body.location = locationTrim
    const attendees = parseAttendeeEmails(attendeesText)
    if (attendees.length) body.attendees = attendees
    const alarmList: Alarm[] = alarms
      .filter((m) => m >= 0)
      .map((m) => ({ action: 'DISPLAY' as Alarm['action'], trigger: triggerForMinutes(m) }))
    if (geoValid && arrive) alarmList.push({ action: 'DISPLAY', trigger: 'PT0S', proximity: 'ARRIVE' })
    if (geoValid && depart) alarmList.push({ action: 'DISPLAY', trigger: 'PT0S', proximity: 'DEPART' })
    if (alarmList.length) body.alarms = alarmList
    else if (existing?.alarms?.length) body.alarms = []
    if (geoValid) {
      const radius = Math.round(Number(geoRadius))
      const geo: GeoLocation = {
        lat: Number(lat.toFixed(6)),
        lon: Number(lon.toFixed(6)),
        radius: Number.isFinite(radius) && radius > 0 ? Math.max(50, radius) : 150,
      }
      const address = geoAddress.trim()
      if (address) geo.address = address
      const title = geoTitle.trim() || summary.trim()
      if (title) geo.title = title
      body.geo = geo
    } else if (existing?.geo) {
      body.geo = null // explicit clear — server mergeItemPatch removes the property
    }
    const rule = buildRule(freq, { interval, byday })
    body.recurrence = rule
    if (kind === 'event') {
      body.kind = 'event'
      body.dtstart = calTimeFromInputs(allDay, startYmd, hmsFromInput(startTime))
      body.duration = durationFromMinutes(durMin, allDay)
      void save.mutate({
        kind: 'event',
        calKey: destCal,
        uid: existing?.uid,
        body,
        scope: recurring ? scope : undefined,
        occurrenceStart: recurring ? target.occurrenceStart : undefined,
      })
    } else {
      body.kind = 'task'
      const dueYmd = dueDate
        ? { year: Number(dueDate.slice(0, 4)), month: Number(dueDate.slice(5, 7)), day: Number(dueDate.slice(8, 10)) }
        : startYmd
      body.due = calTimeFromInputs(allDay, dueYmd, hmsFromInput(dueTime))
      body.status = done ? 'COMPLETED' : 'NEEDS-ACTION'
      body.percentComplete = done ? 100 : 0
      void save.mutate({ kind: 'task', calKey: destCal, uid: existing?.uid, body })
    }
  }

  const toggleDay = (w: Weekday): void => {
    setByday((prev) => {
      const has = prev.some((d) => d.weekday === w)
      return has ? prev.filter((d) => d.weekday !== w) : [...prev, { weekday: w }]
    })
  }

  const addAlarm = (minutes: number): void => {
    setAlarms((prev) => (prev.includes(minutes) ? prev : [...prev, minutes].sort((a, b) => a - b)))
  }
  const removeAlarm = (minutes: number): void => {
    setAlarms((prev) => prev.filter((m) => m !== minutes))
  }

  return (
    <Dialog
      title={existing ? (kind === 'task' ? 'Edit task' : 'Edit event') : kind === 'task' ? 'New task' : 'New event'}
      width={480}
      open
      onOpenChange={(o) => {
        if (!o) onClose()
      }}
    >
      <form
        noValidate
        onSubmit={(e) => {
          e.preventDefault()
          submit()
        }}
      >
        <div className="cl-form-row" style={{ marginBottom: 12 }}>
          <label htmlFor="cl-kind">Event / task</label>
          <Select id="cl-kind" size="sm" value={kind} onChange={(e) => setKind(e.target.value as 'event' | 'task')} disabled={!!existing}>
            <option value="event">Event</option>
            <option value="task">Task</option>
          </Select>
        </div>

        {calendars.length > 0 && (
          <div className="cl-form-row split">
            <label htmlFor="cl-cal">Calendar</label>
            <Select id="cl-cal" size="sm" value={destCal} onChange={(e) => setDestCal(e.target.value)} disabled={!!existing}>
              {calendars.map((c) => (
                <option key={c.key} value={c.key}>
                  {c.displayName}
                </option>
              ))}
            </Select>
          </div>
        )}

        <label className="cl-field-label" htmlFor="cl-summary">
          Title
        </label>
        <input
          id="cl-summary"
          ref={summaryRef}
          autoFocus
          className="cl-input cl-input-lg"
          placeholder="Add title"
          value={summary}
          aria-invalid={error ? true : undefined}
          aria-describedby={error ? 'cl-summary-error' : undefined}
          onChange={(e) => {
            setSummary(e.target.value)
            if (error) setError(null)
          }}
        />
        {error ? (
          <p id="cl-summary-error" role="alert" className="cl-field-error">
            {error}
          </p>
        ) : null}

        <div className="cl-form-row">
          <label className="cl-check-label">
            <Checkbox checked={allDay} onCheckedChange={setAllDay} /> All day
          </label>
        </div>

        {kind === 'event' ? (
          <>
            <div className="cl-form-row split">
              <label htmlFor="cl-start-date">Date</label>
              <DatePicker
                value={startDate}
                onValueChange={(value) => {
                  if (typeof value === 'string') setStartDate(value)
                }}
                locale={locale}
                aria-label="Event date"
              >
                <div className="cl-sdk-field">
                  <DatePickerInput id="cl-start-date" className="cl-input" aria-label="Event date" />
                  <DatePickerTrigger className="cl-sdk-field-btn" aria-label="Choose date">
                    ▦
                  </DatePickerTrigger>
                </div>
                <DatePickerHint className="cl-sdk-hint" />
                <DatePickerContent className="cl-sdk-popup" />
              </DatePicker>
            </div>
            {!allDay && (
              <>
                <div className="cl-form-row split">
                  <label htmlFor="cl-start-time">Start</label>
                  <TimeInput
                    value={startTime}
                    onValueChange={(value) => {
                      if (value) setStartTime(value)
                    }}
                    id="cl-start-time"
                    hourCycle={24}
                    locale={locale}
                    aria-label="Start time"
                    className="cl-sdk-time"
                  />
                </div>
                <div className="cl-form-row split">
                  <label>End</label>
                  <span className="cl-sdk-time-end" data-cl-time-end>
                    {spanEndLabel(minutesOfTime(startTime) + durMin)}
                  </span>
                </div>
                <div className="cl-form-row split">
                  <label htmlFor="cl-duration">Duration</label>
                  <Select id="cl-duration" size="sm" value={allDay ? '1440' : String(durMin)} onChange={(e) => setDurMin(Number(e.target.value))}>
                    {allDay ? <option value="1440">All day</option> : (
                      <>
                        <option value="15">15 min</option>
                        <option value="30">30 min</option>
                        <option value="45">45 min</option>
                        <option value="60">1 hour</option>
                        <option value="90">1.5 hours</option>
                        <option value="120">2 hours</option>
                        <option value="180">3 hours</option>
                      </>
                    )}
                  </Select>
                </div>
              </>
            )}
          </>
        ) : (
          <>
            <div className="cl-form-row split">
              <label htmlFor="cl-due-date">Due date</label>
              <DatePicker
                value={dueDate}
                onValueChange={(value) => {
                  if (typeof value === 'string') setDueDate(value)
                }}
                locale={locale}
                aria-label="Due date"
              >
                <div className="cl-sdk-field">
                  <DatePickerInput id="cl-due-date" className="cl-input" aria-label="Due date" />
                  <DatePickerTrigger className="cl-sdk-field-btn" aria-label="Choose due date">
                    ▦
                  </DatePickerTrigger>
                </div>
                <DatePickerHint className="cl-sdk-hint" />
                <DatePickerContent className="cl-sdk-popup" />
              </DatePicker>
            </div>
            {!allDay && (
              <div className="cl-form-row split">
                <label htmlFor="cl-due-time">Due time</label>
                <TimeInput
                  value={dueTime}
                  onValueChange={(value) => {
                    if (value) setDueTime(value)
                  }}
                  id="cl-due-time"
                  hourCycle={24}
                  locale={locale}
                  aria-label="Due time"
                  className="cl-sdk-time"
                />
              </div>
            )}
            <div className="cl-form-row">
              <label className="cl-check-label">
                <Checkbox checked={done} onCheckedChange={setDone} /> Completed
              </label>
            </div>
          </>
        )}

        <div className="cl-form-row split">
          <label htmlFor="cl-location">Location</label>
          <input id="cl-location" className="cl-input" placeholder="Room, link, or address" value={location} onChange={(e) => setLocation(e.target.value)} />
        </div>

        {kind === 'event' && (
          <div className="cl-geo">
            <div className="cl-form-row split">
              <label>Geofenced reminder</label>
              <div className="cl-inline-row" style={{ gap: 6, flexWrap: 'wrap' }}>
                <Button type="button" size="sm" variant="ghost" onClick={findCoordinates} disabled={geoBusy}>
                  Find coordinates
                </Button>
                <Button type="button" size="sm" variant="ghost" onClick={useMyLocation} disabled={geoBusy}>
                  Use my location
                </Button>
                {geoLat || geoLon ? (
                  <Button
                    type="button"
                    size="sm"
                    variant="ghost"
                    onClick={() => {
                      setGeoLat('')
                      setGeoLon('')
                      setArrive(false)
                      setDepart(false)
                      setGeoNotice('Geofence cleared.')
                    }}
                  >
                    Clear
                  </Button>
                ) : null}
              </div>
            </div>
            <div className="cl-form-row split">
              <label htmlFor="cl-geo-lat">Latitude</label>
              <input
                id="cl-geo-lat"
                className="cl-input"
                inputMode="decimal"
                placeholder="38.3566"
                value={geoLat}
                onChange={(e) => setGeoLat(e.target.value)}
              />
            </div>
            <div className="cl-form-row split">
              <label htmlFor="cl-geo-lon">Longitude</label>
              <input
                id="cl-geo-lon"
                className="cl-input"
                inputMode="decimal"
                placeholder="-121.9877"
                value={geoLon}
                onChange={(e) => setGeoLon(e.target.value)}
              />
            </div>
            <div className="cl-form-row split">
              <label htmlFor="cl-geo-radius">Radius (m)</label>
              <input
                id="cl-geo-radius"
                className="cl-input cl-num-input"
                type="number"
                min={50}
                max={5000}
                value={geoRadius}
                onChange={(e) => setGeoRadius(e.target.value)}
              />
            </div>
            <div className="cl-form-row split">
              <label htmlFor="cl-geo-title">Place name</label>
              <input
                id="cl-geo-title"
                className="cl-input"
                placeholder="Defaults to the event title"
                value={geoTitle}
                onChange={(e) => setGeoTitle(e.target.value)}
              />
            </div>
            <div className="cl-form-row split">
              <label htmlFor="cl-geo-address">Address</label>
              <input
                id="cl-geo-address"
                className="cl-input"
                placeholder="Filled by Find coordinates"
                value={geoAddress}
                onChange={(e) => setGeoAddress(e.target.value)}
              />
            </div>
            <div className="cl-form-row" style={{ gap: 12 }}>
              <label className="cl-check-label">
                <Checkbox checked={arrive} onCheckedChange={setArrive} /> Remind me on arrival
              </label>
              <label className="cl-check-label">
                <Checkbox checked={depart} onCheckedChange={setDepart} /> Remind me on departure
              </label>
            </div>
            <p className="cl-muted cl-geo-hint">
              Arrive/depart reminders fire on your phone when it crosses this geofence (radius in metres, min 50). They need coordinates — use “Find coordinates” with a Location typed above, or “Use my location”.
            </p>
            {geoNotice ? (
              <p className="cl-muted" role="status">
                {geoNotice}
              </p>
            ) : null}
          </div>
        )}

        {kind === 'event' && (
          <div className="cl-form-row split">
            <label htmlFor="cl-attendees">Attendees</label>
            <input id="cl-attendees" className="cl-input" placeholder="alice@example.com, bob@…" value={attendeesText} onChange={(e) => setAttendeesText(e.target.value)} />
          </div>
        )}

        {/* Recurrence rule builder (XER-306) */}
        <div className="cl-form-row split">
          <label htmlFor="cl-recur">Repeats</label>
          <Select id="cl-recur" size="sm" value={freq} onChange={(e) => setFreq(e.target.value as RecurFreq)}>
            {RECUR_FREQS.map((f) => (
              <option key={f} value={f}>
                {recurLabel(f)}
              </option>
            ))}
          </Select>
        </div>

        {freq !== 'NONE' && (
          <div className="cl-form-row split">
            <label>Every</label>
            <div className="cl-inline-row">
              <input
                className="cl-input cl-num-input"
                type="number"
                min={1}
                max={99}
                value={interval}
                onChange={(e) => setInterval(Math.max(1, Number(e.target.value) || 1))}
                aria-label="Repeat interval"
              />
              <span className="cl-muted">{unitFor(freq, interval)}</span>
            </div>
          </div>
        )}

        {freq === 'WEEKLY' && (
          <div className="cl-form-row" style={{ display: 'flex', gap: 4, flexWrap: 'wrap' }}>
            {WEEKDAY_CODES.map((w) => {
              const on = byday.some((d) => d.weekday === w)
              return (
                <button
                  key={w}
                  type="button"
                  aria-pressed={on}
                  onClick={() => toggleDay(w)}
                  className={`cl-byday-btn${on ? ' on' : ''}`}
                >
                  {w.slice(0, 2)}
                </button>
              )
            })}
          </div>
        )}

        {recurring ? (
          <div className="cl-form-row split">
            <label htmlFor="cl-scope">Apply to</label>
            <Select id="cl-scope" size="sm" value={scope} onChange={(e) => setScope(e.target.value as 'all' | 'this')}>
              <option value="all">All events in the series</option>
              <option value="this">Only this event</option>
            </Select>
          </div>
        ) : null}

        {/* Alarms (XER-306) */}
        {!allDay && kind === 'event' && (
          <div className="cl-alarm-row">
            <label className="cl-field-label">Reminders</label>
            {alarms.length > 0 && (
              <ul className="cl-alarm-list">
                {alarms.map((m) => (
                  <li key={m}>
                    <span className="cl-muted">{alarmLabelFor(m)}</span>
                    <button type="button" className="cl-alarm-remove" aria-label={`Remove ${alarmLabelFor(m)}`} onClick={() => removeAlarm(m)}>
                      ×
                    </button>
                  </li>
                ))}
              </ul>
            )}
            <div className="cl-form-row" style={{ gap: 4, flexWrap: 'wrap' }}>
              {ALARM_PRESETS.map((p) => (
                <button key={p.minutes} type="button" className="cl-alarm-add" onClick={() => addAlarm(p.minutes)} disabled={alarms.includes(p.minutes)}>
                  {p.label}
                </button>
              ))}
            </div>
          </div>
        )}

        <label className="cl-field-label" htmlFor="cl-notes">
          Notes
        </label>
        <textarea id="cl-notes" className="cl-input cl-notes" rows={2} placeholder="Optional description" value={desc} onChange={(e) => setDesc(e.target.value)} />

        <div className="cl-dialog-actions">
          <Button type="button" size="sm" variant="ghost" onClick={onClose}>
            Cancel
          </Button>
          <Button type="submit" size="sm" variant="primary" disabled={save.isPending}>
            {save.isPending ? 'Saving…' : existing ? 'Save changes' : 'Create'}
          </Button>
        </div>
      </form>
    </Dialog>
  )
}

/* ── small pure helpers ─────────────────────────────────────────────────── */

function minutesOfTime(hhmm: string): number {
  const h = hmsFromInput(hhmm)
  return h ? h.hour * 60 + h.minute : 0
}

function unitFor(freq: RecurFreq, interval: number): string {
  const plural = interval !== 1
  switch (freq) {
    case 'DAILY':
      return plural ? 'days' : 'day'
    case 'WEEKLY':
      return plural ? 'weeks' : 'week'
    case 'MONTHLY':
      return plural ? 'months' : 'month'
    default:
      return plural ? 'years' : 'year'
  }
}
