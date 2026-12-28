'use client'

/**
 * Multi-calendar picker: every selected calendar is drawn (each item coloured
 * by its own collection); the checkbox list controls visibility and the select
 * chooses which calendar receives new items.
 */
import * as React from 'react'
import { Select } from '@calendarx/ui'
import type { CalendarCollection } from '@calendarx/sdk'

export interface CalendarPickerProps {
  calendars: CalendarCollection[]
  /** Resolved colour per collection key (server colour or palette fallback). */
  colors: Record<string, string>
  visibleKeys: string[]
  activeKey: string
  onToggle: (key: string) => void
  onActivate: (key: string) => void
}

export function CalendarPicker({
  calendars,
  colors,
  visibleKeys,
  activeKey,
  onToggle,
  onActivate,
}: CalendarPickerProps): React.ReactElement {
  const [open, setOpen] = React.useState(false)
  const rootRef = React.useRef<HTMLDivElement | null>(null)

  React.useEffect(() => {
    if (!open) return
    const onDown = (e: PointerEvent): void => {
      if (e.target instanceof Node && rootRef.current && !rootRef.current.contains(e.target)) setOpen(false)
    }
    const onKey = (e: KeyboardEvent): void => {
      if (e.key === 'Escape') setOpen(false)
    }
    const t = setTimeout(() => document.addEventListener('pointerdown', onDown), 0)
    document.addEventListener('keydown', onKey)
    return () => {
      clearTimeout(t)
      document.removeEventListener('pointerdown', onDown)
      document.removeEventListener('keydown', onKey)
    }
  }, [open])

  const visibleLabels = calendars.filter((c) => visibleKeys.includes(c.key) && c.displayName)
  const summary =
    calendars.length > 0 && visibleKeys.length === calendars.length
      ? calendars.length === 1
        ? calendars[0]!.displayName
        : 'All calendars'
      : `${visibleKeys.length} of ${calendars.length} calendars`

  return (
    <div className="cl-cal-picker" ref={rootRef}>
      <button
        type="button"
        className="cl-cal-trigger"
        aria-haspopup="dialog"
        aria-expanded={open}
        aria-label={`Calendars: ${summary}`}
        onClick={() => setOpen((o) => !o)}
      >
        <span className="cl-cal-dots" aria-hidden>
          {(visibleLabels.length ? visibleLabels : calendars).slice(0, 4).map((c) => (
            <span key={c.key} className="cl-cal-dot" style={{ background: colors[c.key] }} />
          ))}
        </span>
        <span className="cl-cal-trigger-label">{summary}</span>
        <span className="cl-cal-caret" aria-hidden>
          ▾
        </span>
      </button>

      {open ? (
        <div className="cl-cal-menu-panel" role="group" aria-label="Calendars">
          {calendars.map((c) => {
            const checked = visibleKeys.includes(c.key)
            const onlyOne = checked && visibleKeys.length === 1
            return (
              <label key={c.key} className="cl-cal-row">
                <input
                  type="checkbox"
                  className="cl-cal-check"
                  checked={checked}
                  disabled={onlyOne}
                  onChange={() => onToggle(c.key)}
                />
                <span className="cl-cal-dot" style={{ background: colors[c.key] }} aria-hidden />
                <span className="cl-cal-name">{c.displayName}</span>
                {c.key === activeKey ? <span className="cl-cal-active-tag">new items</span> : null}
              </label>
            )
          })}
          <div className="cl-cal-menu-foot">
            <label htmlFor="cl-cal-dest">New items go to</label>
            <Select
              id="cl-cal-dest"
              size="sm"
              value={activeKey}
              onChange={(e) => onActivate(e.target.value)}
            >
              {calendars
                .filter((c) => visibleKeys.includes(c.key))
                .map((c) => (
                  <option key={c.key} value={c.key}>
                    {c.displayName}
                  </option>
                ))}
            </Select>
          </div>
        </div>
      ) : null}
    </div>
  )
}
