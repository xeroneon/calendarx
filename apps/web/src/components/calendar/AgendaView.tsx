'use client'

/**
 * Agenda view (XER-683).
 *
 * The list a person actually lives in: Today / Tomorrow / weekday sections,
 * all-day events pinned to the top of their day, timed events in clock order and
 * dated tasks inline. Undated open tasks ring out at the end instead of hiding.
 *
 * Pure grouping lives in `lib/agenda.ts`; this file only renders.
 */
import * as React from 'react'
import { Checkbox } from '@calendarx/ui'
import type { Agenda, AgendaEntry } from '~/lib/agenda'
import type { CalendarItem, CalendarTask } from '@calendarx/sdk'

export interface AgendaViewProps {
  agenda: Agenda
  byUid: Map<string, CalendarItem>
  /** Colour of the item's owning calendar (multi-calendar agenda dots). */
  colorForUid?: (uid: string) => string | undefined
  rows?: number
  onOpen: (entry: AgendaEntry) => void
  onToggleTask: (task: CalendarTask) => void
  onCreate: () => void
}

export function AgendaView({ agenda, byUid, colorForUid, onOpen, onToggleTask, onCreate }: AgendaViewProps): React.ReactElement {
  if (agenda.total === 0 && agenda.undated.length === 0) {
    return (
      <div className="cl-empty">
        <p className="cl-empty-title">Nothing scheduled in the next two weeks</p>
        <p className="cl-muted">Events from your CalDAV server and dated tasks will show up here in order.</p>
        <button type="button" className="cl-empty-cta" onClick={onCreate}>
          New event
        </button>
      </div>
    )
  }

  return (
    <div className="cl-agenda" aria-label="Agenda">
      {agenda.sections.map((section) => (
        <section key={section.date} className="cl-agenda-section" aria-label={`${section.label}, ${section.date}`}>
          <h3 className="cl-agenda-day">
            <span className="cl-agenda-day-label">{section.label}</span>
            <span className="cl-agenda-day-date">{section.date}</span>
          </h3>
          <ul className="cl-agenda-list">
            {section.entries.map((entry) => {
              const item = byUid.get(entry.kind === 'task' ? entry.id : entry.id.split('|')[0]!)
              const isTask = entry.kind === 'task'
              return (
                <li key={`${entry.kind}:${entry.id}`} className={`cl-agenda-row${isTask && entry.done ? ' done' : ''}`}>
                  {isTask ? (
                    <span className="cl-agenda-check">
                      <Checkbox
                        checked={entry.done}
                        aria-label={`Mark ${entry.summary || 'task'} ${entry.done ? 'open' : 'complete'}`}
                        onCheckedChange={() => item && onToggleTask(item as CalendarTask)}
                      />
                    </span>
                  ) : (
                    <span
                      className="cl-agenda-dot"
                      aria-hidden
                      style={{ background: colorForUid?.(entry.id.split('|')[0]!) ?? 'var(--cx-accent)' }}
                    />
                  )}
                  <button
                    type="button"
                    className="cl-agenda-main"
                    onClick={() => onOpen(entry)}
                  >
                    <span className={`cl-agenda-time${entry.kind === 'event' && entry.allDay ? ' allday' : ''}`}>
                      {isTask ? entry.dueLabel || 'No date' : entry.timeLabel}
                    </span>
                    <span className="cl-agenda-summary">{entry.summary || 'Untitled'}</span>
                    {isTask ? <span className="cl-agenda-kind">task</span> : null}
                  </button>
                </li>
              )
            })}
          </ul>
        </section>
      ))}

      {agenda.undated.length > 0 && (
        <section className="cl-agenda-section" aria-label="Tasks without a date">
          <h3 className="cl-agenda-day">
            <span className="cl-agenda-day-label">No date</span>
            <span className="cl-agenda-day-date">{agenda.undated.length} task{agenda.undated.length === 1 ? '' : 's'}</span>
          </h3>
          <ul className="cl-agenda-list">
            {agenda.undated.map((entry) => {
              const item = byUid.get(entry.id)
              return (
                <li key={`task:${entry.id}`} className={`cl-agenda-row${entry.done ? ' done' : ''}`}>
                  <span className="cl-agenda-check">
                    <Checkbox
                      checked={entry.done}
                      aria-label={`Mark ${entry.summary || 'task'} ${entry.done ? 'open' : 'complete'}`}
                      onCheckedChange={() => item && onToggleTask(item as CalendarTask)}
                    />
                  </span>
                  <button type="button" className="cl-agenda-main" onClick={() => onOpen(entry)}>
                    <span className="cl-agenda-time muted">No date</span>
                    <span className="cl-agenda-summary">{entry.summary || 'Untitled'}</span>
                    <span className="cl-agenda-kind">task</span>
                  </button>
                </li>
              )
            })}
          </ul>
        </section>
      )}
    </div>
  )
}
