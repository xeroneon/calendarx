'use client'

/**
 * Week + day time grid (XER-549, sink "Block out the week" / "Stack the day").
 *
 * One column per day, hour gutter on the left, events positioned by minute and
 * laid out by the UI SDK: drag on empty grid draws, drag an edge resizes, drag
 * the body moves, and overlapping events share the column width. Every change
 * is reported to the browser, which persists it through the existing server
 * action.
 */
import * as React from 'react'
import type { CalendarItem, Occurrence } from '@calendarx/sdk'
import { stackSpans } from '@ui-sdk/core'
import { formatIsoDate, occDay, todayYmd, ymdKey, type YMD } from '~/lib/calendar'
import {
  DAY_MINUTES,
  occurrencesToSpans,
  spanEndLabel,
  spanIdFor,
  spanTimeLabel,
  splitSpanSegments,
  type EventSpan,
  type SpanSegment,
} from '~/lib/span-model'
import { WeekGrid, WeekGridCanvas, WeekGridSpan, WeekGridTrack, type SpanChangeAction } from './week-grid-primitive'

const HOUR_PX = 44
const GUTTER_PX = 52

export interface TimeGridProps {
  days: YMD[]
  occurrences: Occurrence[]
  byUid: Map<string, CalendarItem>
  /** Per-occurrence colour resolver (each item painted from its own calendar). */
  colorFor: (o: Occurrence) => string
  locale: string
  selected: { uid: string; startLocal: string } | null
  /** Tap/click/Enter on an event: open its details (XER-695). */
  onOpen: (o: Occurrence) => void
  /** A drag (or click) drew a new block: create it and open the editor. */
  onCreate: (span: EventSpan) => void
  onMove: (span: EventSpan, original: EventSpan) => void
  onResize: (span: EventSpan, original: EventSpan) => void
  onDelete: (span: EventSpan) => void
  /** Double-click on a day header jumps to that day. */
  onDayClick: (day: YMD) => void
}

export function TimeGrid({
  days,
  occurrences,
  byUid,
  colorFor,
  locale,
  selected,
  onOpen,
  onCreate,
  onMove,
  onResize,
  onDelete,
  onDayClick,
}: TimeGridProps): React.ReactElement {
  const today = todayYmd()
  const dayKeys = React.useMemo(() => days.map((d) => ymdKey(d)), [days])

  const spans = React.useMemo(
    () => occurrencesToSpans(occurrences, byUid, colorFor),
    [occurrences, byUid, colorFor],
  )

  // The occurrence each span belongs to, so a commit knows what to patch.
  const occById = React.useMemo(() => {
    const map = new Map<string, Occurrence>()
    for (const o of occurrences) map.set(spanIdFor(o), o)
    return map
  }, [occurrences])

  // The previous committed span, to diff a move/resize against the server state.
  const prevSpans = React.useRef<EventSpan[]>(spans)
  React.useEffect(() => {
    prevSpans.current = spans
  }, [spans])

  // All-day occurrences render in their own strip, one chip per day.
  const allDayByDay = React.useMemo(() => {
    const map = new Map<string, Occurrence[]>()
    for (const o of occurrences) {
      if (!o.allDay) continue
      const key = ymdKey(occDay(o))
      const list = map.get(key) ?? []
      list.push(o)
      map.set(key, list)
    }
    return map
  }, [occurrences])

  // Each span project into one segment per day it covers, with the lane each
  // segment gets from stacking the day's segments (cross-midnight tail included,
  // XER-603). A single-day span has exactly one non-tail segment.
  type GridRenderSeg = { span: EventSpan; seg: SpanSegment; lane: { lane: number; lanes: number } }
  const renderByDay = React.useMemo(() => {
    const map = new Map<string, GridRenderSeg[]>()
    for (const span of spans) {
      for (const seg of splitSpanSegments(span)) {
        const list = map.get(seg.track) ?? []
        list.push({ span, seg, lane: { lane: 0, lanes: 1 } })
        map.set(seg.track, list)
      }
    }
    for (const [day, list] of map) {
      const lanes = stackSpans(list.map((r) => ({ id: r.span.id, track: day, start: r.seg.start, end: r.seg.end })))
      for (const r of list) r.lane = lanes.get(r.span.id) ?? { lane: 0, lanes: 1 }
    }
    return map
  }, [spans])

  const handleChange = (next: EventSpan[], details: { id: string; action: SpanChangeAction }): void => {
    const changed = next.find((s) => s.id === details.id)
    if (!changed) return
    const original = prevSpans.current.find((s) => s.id === details.id)
    if (details.action === 'draw') {
      onCreate(changed)
      return
    }
    if (!original) return
    if (details.action === 'delete') {
      onDelete(original)
      return
    }
    if (details.action === 'move') onMove(changed, original)
    if (details.action === 'resize') onResize(changed, original)
  }

  const openSpan = (id: string): void => {
    const o = occById.get(id)
    if (o) onOpen(o)
  }

  // A tap/click on a block opens its details. Enter/Space do the same for a
  // keyboard user; drags never reach here (the SDK swallows the click after a drag).
  const spanOpenProps = (id: string) => ({
    onClick: () => openSpan(id),
    onKeyDown: (e: React.KeyboardEvent) => {
      if (e.key === 'Enter' || e.key === ' ') {
        e.preventDefault()
        openSpan(id)
      }
    },
  })

  const hours = React.useMemo(() => Array.from({ length: 24 }, (_, h) => h), [])

  // "Now" line (XER-687): only when today is one of the visible days; ticks with
  // the minute so the line doesn't freeze at mount time.
  const todayIdx = dayKeys.indexOf(ymdKey(today))
  const [nowMin, setNowMin] = React.useState(() => {
    const d = new Date()
    return d.getHours() * 60 + d.getMinutes()
  })
  React.useEffect(() => {
    const t = setInterval(() => {
      const d = new Date()
      setNowMin(d.getHours() * 60 + d.getMinutes())
    }, 60_000)
    return () => clearInterval(t)
  }, [])
  const hourHeight = HOUR_PX
  const bodyHeight = (DAY_MINUTES / 60) * hourHeight

  // Scroll to the first event of the day (or 7am) once, on mount.
  const scroller = React.useRef<HTMLDivElement | null>(null)
  React.useEffect(() => {
    const el = scroller.current
    if (!el) return
    const first = spans.reduce((min, s) => (s.start < min ? s.start : min), 7 * 60)
    el.scrollTop = Math.max(0, (first / 60) * hourHeight - 24)
    // Only on mount: re-scrolling on every data change would fight the user.
  }, [])

  return (
    <div className="cl-tg" data-cl-tg data-days={days.length}>
      <div className="cl-tg-scroll" ref={scroller}>
      <div className="cl-tg-head" style={{ gridTemplateColumns: `${GUTTER_PX}px repeat(${days.length}, minmax(0, 1fr))` }}>
        <span className="cl-tg-gutter-head" aria-hidden />
        {days.map((d) => {
          const key = ymdKey(d)
          const isToday = key === ymdKey(today)
          return (
            <button
              key={key}
              type="button"
              className={`cl-tg-col-head${isToday ? ' today' : ''}`}
              onClick={() => onDayClick(d)}
              aria-label={formatIsoDate(key, locale, { weekday: 'long', day: 'numeric', month: 'long' })}
            >
              <span className="cl-tg-dow">{formatIsoDate(key, locale, { weekday: 'short' })}</span>
              <span className="cl-tg-daynum">{formatIsoDate(key, locale, { day: 'numeric' })}</span>
            </button>
          )
        })}
      </div>

      <div className="cl-tg-allday" style={{ gridTemplateColumns: `${GUTTER_PX}px repeat(${days.length}, minmax(0, 1fr))` }}>
        <span className="cl-tg-gutter-label">All day</span>
        {days.map((d) => {
          const key = ymdKey(d)
          const list = allDayByDay.get(key) ?? []
          return (
            <div key={key} className="cl-tg-allday-cell">
              {list.map((o) => {
                const item = byUid.get(o.uid)
                return (
                  <button
                    key={`${o.uid}${o.startLocal}`}
                    type="button"
                    className={`cl-chip${selected && selected.uid === o.uid && selected.startLocal === o.startLocal ? ' sel' : ''}`}
                    style={{ ['--span-color' as string]: colorFor(o) }}
                    onClick={() => onOpen(o)}
                  >
                    <span className="cl-chip-summary">{item?.summary ?? o.uid}</span>
                  </button>
                )
              })}
            </div>
          )
        })}
      </div>

        <div className="cl-tg-body" style={{ gridTemplateColumns: `${GUTTER_PX}px repeat(${days.length}, minmax(0, 1fr))`, height: bodyHeight }}>
          <div className="cl-tg-gutter" aria-hidden>
            {hours.map((h) => (
              <span key={h} className="cl-tg-hour" style={{ top: h * hourHeight }}>
                {spanTimeLabel(h * 60)}
              </span>
            ))}
          </div>

          <WeekGrid
            spans={spans}
            days={dayKeys}
            step={15}
            onSpansChange={(next, details) => handleChange(next, details)}
          >
            <WeekGridCanvas className="cl-tg-canvas" style={{ gridTemplateColumns: `repeat(${days.length}, minmax(0, 1fr))` }}>
              {days.map((d, i) => {
                const key = ymdKey(d)
                const segs = renderByDay.get(key) ?? []
                return (
                  <WeekGridTrack key={key} value={key} className="cl-tg-track" data-col={i}>
                    {segs.map(({ span, seg, lane }) => {
                      if (seg.tail) {
                        // Continuation of a cross-midnight span: rendering-only, a
                        // flat "continues" block on the following day (XER-603).
                        const top = (seg.start / DAY_MINUTES) * 100
                        const height = ((seg.end - seg.start) / DAY_MINUTES) * 100
                        const insetStart = (lane.lane / lane.lanes) * 100
                        const width = (1 / lane.lanes) * 100
                        return (
                          <div
                            key={`${span.id}-tail`}
                            className="cl-tg-span cl-tg-span-tail"
                            data-span-id={span.id}
                            data-continues="true"
                            aria-hidden="true"
                            onPointerDown={(e) => e.stopPropagation()}
                            onClick={() => openSpan(span.id)}
                            style={{ position: 'absolute', top: `${top}%`, height: `${height}%`, insetInlineStart: `${insetStart}%`, width: `${width}%`, ['--span-color' as string]: span.color }}
                          >
                            <span className="cl-tg-span-time">
                              {spanTimeLabel(seg.start)}–{spanTimeLabel(seg.end)}
                            </span>
                            <span className="cl-tg-span-title">{span.summary}</span>
                          </div>
                        )
                      }
                      return (
                        <WeekGridSpan key={span.id} value={span.id} className="cl-tg-span" {...spanOpenProps(span.id)}>
                          <span className="cl-tg-span-edge" data-span-edge="start" aria-hidden />
                          <span className="cl-tg-span-time">
                            {spanTimeLabel(span.start)}–{spanEndLabel(span.end)}
                          </span>
                          <span className="cl-tg-span-title">{span.summary}</span>
                          <span className="cl-tg-span-edge" data-span-edge="end" aria-hidden />
                        </WeekGridSpan>
                      )
                    })}
                  </WeekGridTrack>
                )
              })}
            </WeekGridCanvas>
          </WeekGrid>
          <div className="cl-tg-lines" aria-hidden>
            {hours.map((h) => (
              <span key={h} className="cl-tg-line" style={{ top: h * hourHeight }} />
            ))}
          </div>
          {todayIdx >= 0 ? (
            <div
              className="cl-tg-now"
              style={{ top: `${(nowMin / DAY_MINUTES) * 100}%` }}
              aria-hidden
              data-cl-now
            />
          ) : null}
        </div>
      </div>

      <p className="cl-tg-hint">
        Tap an event for details · drag on a day to add · drag an edge to stretch · drag a block to move
        {occById.size ? '' : ' · nothing on the grid yet'}
      </p>
    </div>
  )
}
