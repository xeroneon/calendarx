'use client'

/**
 * Cross-midnight aware spans engine (XER-603).
 *
 * `@ui-sdk/core`'s `createSpans` models every track as a single 0–1440 axis and
 * clamps a span to it, so an event can never split across the day boundary.
 * This wrapper keeps `createSpans` for the value/draft plumbing, `spanStyle`
 * (per-day percentages), `stackSpans` lanes, keyboard, `update`/`remove`, and
 * the a11y announcements, but overrides the two drag entry points with versions
 * that let a span's `end` exceed `DAY_MINUTES` (or a move land a start that
 * overflows the day) and then normalise the span's `track` to its start day.
 *
 * The geometry is the only thing we own; nothing here renders a look.
 */
import {
  announce,
  bindDrag,
  createAutoScroll,
  createSpans,
  dragThreshold,
  settleDraft,
  spansMessage,
  type Span,
  type Spans,
  type SpansDraft,
  type SpansOptions,
} from '@ui-sdk/core'
import { DAY_MINUTES } from '~/lib/span-model'
import { addDays, parseYmdKey, ymdKey } from '~/lib/calendar'

/** Day key one day after (or before) `track`, or null when malformed. */
function shiftDay(track: string, by: number): string | null {
  const ymd = parseYmdKey(track)
  if (!ymd) return null
  return ymdKey(addDays(ymd, by))
}

type StoreOf<State extends object> = {
  get(): State
  set(patch: Partial<State>, delivered?: boolean): void
  subscribe(listener: () => void): () => void
}

/**
 * Which day column the pointer is nearest to (by x), among the given, ordered
 * track elements. Mirrors the SDK's `trackAt` for an `axis: 'y'` grid.
 */
function nearestTrackByX(trackEls: ReadonlyMap<string, HTMLElement>, x: number): string | undefined {
  let best: string | undefined
  let bestDistance = Infinity
  for (const [track, el] of trackEls) {
    if (!el.isConnected) continue
    const rect = el.getBoundingClientRect()
    const distance = x < rect.left ? rect.left - x : x > rect.right ? x - rect.right : 0
    if (distance < bestDistance) {
      bestDistance = distance
      best = track
    }
  }
  return best
}

/** Minutes the cursor reads within one column, in that column's own frame
 * (0–max), overflowing past the column bottom/top by the pixel distance so a
 * drag that runs off the bottom of a day continues into the next one. */
function valueInTrack(trackEls: ReadonlyMap<string, HTMLElement>, track: string, x: number, y: number, min: number, max: number): number {
  const el = trackEls.get(track)
  if (!el) return min
  const rect = el.getBoundingClientRect()
  const pxPerMinute = rect.height / (max - min || 1)
  let value = min + ((y - rect.top) / rect.height) * (max - min)
  if (y > rect.bottom) value = max + (y - rect.bottom) / pxPerMinute
  else if (y < rect.top) value = min - (rect.top - y) / pxPerMinute
  return value
}

/**
 * The cursor's value as minutes from `track`'s midnight, even when the pointer
 * has crossed into a later (or earlier) day column: the pointer's own column
 * gives the intra-day minutes and the column jump adds the whole days. A drag
 * below the day's bottom also overflows (see `valueInTrack`). So a Thu span's
 * end dragged into Friday reads `1440 + fridayMinutes`, and one dragged straight
 * past the day's bottom reads `1440 + overflow`, instead of clamping to the day.
 */
function valueAtAcross(
  trackEls: ReadonlyMap<string, HTMLElement>,
  days: readonly string[],
  track: string,
  x: number,
  y: number,
  min: number,
  max: number,
): number {
  const pointerTrack = nearestTrackByX(trackEls, x) ?? track
  const inTrack = valueInTrack(trackEls, pointerTrack, x, y, min, max)
  const fromIdx = days.indexOf(track)
  const toIdx = days.indexOf(pointerTrack)
  const dayOffset = fromIdx >= 0 && toIdx >= 0 ? toIdx - fromIdx : 0
  return inTrack + dayOffset * DAY_MINUTES
}

/** Snap a value onto the `step` grid (no clamp to `max`, so overflow survives). */
function onGridValue(value: number, min: number, step: number, round: (n: number) => number = Math.round): number {
  if (!(step > 0)) return value
  return Number((min + round((value - min) / step) * step).toFixed(6))
}

export function createSpansDaySplit<State extends object, S extends Span = Span>(
  context: { store: StoreOf<State>; onDestroy?: (cleanup: () => void) => void },
  options: SpansOptions<State, S>,
): Spans {
  const base = createSpans(context as never, options as never)
  const store = context.store
  // The details object `options.set` (an `onSpansChange`) accepts.
  type ChangeDetails = Parameters<NonNullable<SpansOptions<State, S>['set']>>[1]
  const trackEls = new Map<string, HTMLElement>()
  const spanEls = new Map<string, HTMLElement>()
  let dragInProgress = false

  // Keep our own element maps, mirroring the SDK's internal ones.
  const originalBindTrack = base.bindTrack
  const originalBindSpan = base.bindSpan
  base.bindTrack = (el, track) => {
    trackEls.set(track, el)
    return originalBindTrack(el, track)
  }
  base.bindSpan = (el, id) => {
    spanEls.set(id, el)
    return originalBindSpan(el, id)
  }

  const value = (): S[] => (store.get() as Record<string, unknown>)[options.key] as S[]
  const draft = (): SpansDraft<S> | null => (store.get() as Record<string, unknown>)[options.draft] as SpansDraft<S> | null
  const setDraft = (next: SpansDraft<S> | null): void => store.set({ [options.draft]: next } as Partial<State>)

  const min = (): number => options.min?.() ?? 0
  const max = (): number => options.max?.() ?? 100
  const step = (): number => options.step?.() ?? 1
  const minSize = (): number => Math.max(options.minSize?.() ?? step(), step())
  const snap = (n: number, round: (x: number) => number = Math.round): number => onGridValue(n, min(), step(), round)
  const days = (): string[] => options.tracks?.() ?? [...trackEls.keys()]
  const label = (span: S): string => options.label?.(span) ?? `${span.track}, ${span.start} to ${span.end}`
  const say = (type: 'draw' | 'move' | 'resize' | 'delete' | 'cancel', span: S): void =>
    announce((options.message ?? spansMessage)({ type, span, label: label(span) }))

  /** The last day in the grid the span could reach from its start day. */
  const maxEndFrom = (track: string): number => {
    const list = days()
    const idx = list.indexOf(track)
    if (idx < 0) return max() + DAY_MINUTES
    return max() + (list.length - 1 - idx) * DAY_MINUTES
  }

  /** Move the track so it is the day `start` falls on (cross-midnight normalise). */
  function normaliseTrack(span: S): S {
    let track = span.track
    let start = span.start
    let end = span.end
    while (start >= DAY_MINUTES) {
      const next = shiftDay(track, 1)
      if (!next) break
      track = next
      start -= DAY_MINUTES
      end -= DAY_MINUTES
    }
    while (start < 0) {
      const prev = shiftDay(track, -1)
      if (!prev) break
      track = prev
      start += DAY_MINUTES
      end += DAY_MINUTES
    }
    return { ...span, track, start, end }
  }

  /** Cross-midnight clamp: stay inside the start day on the low side, but let the
   * end overflow into later days and normalise the track to the start day. */
  function fit(span: S, keep: 'start' | 'end' | 'size'): S {
    const lo = min()
    const hi = max()
    const longest = options.maxSize?.() ?? maxEndFrom(span.track) - lo
    let start = span.start
    let end = span.end
    if (keep === 'size') {
      const size = end - start
      start = Math.max(lo, Math.min(start, hi + 1))
      end = start + size
    } else if (keep === 'start') {
      end = Math.min(maxEndFrom(span.track), start + longest, Math.max(end, start + minSize()))
    } else {
      start = Math.max(lo, end - longest, Math.min(start, end - minSize()))
    }
    return normaliseTrack({ ...span, start, end })
  }

  const replaced = (spans2: S[], span: S): S[] =>
    spans2.some((other) => other.id === span.id) ? spans2.map((other) => (other.id === span.id ? span : other)) : [...spans2, span]
  const allowed = (spans2: S[], span: S): boolean => options.overlap !== false || isSpanFree(spans2, span)

  function isSpanFree(spans2: S[], span: S): boolean {
    return spans2.every((other) => other.id === span.id || other.track !== span.track || other.end <= span.start || other.start >= span.end)
  }

  function commit(spans2: S[], details: ChangeDetails): boolean {
    const span = spans2.find((other) => other.id === details.id) ?? value().find((other) => other.id === details.id)
    if (!options.set(spans2, details)) return false
    if (span) say(details.action, span)
    return true
  }

  /** A pointer drag that supports crossing the day boundary. */
  function drag(el: HTMLElement, event: PointerEvent, id: string, action: 'draw' | 'move' | 'resize', next: (x: number, y: number) => S | null, click?: () => void): void {
    if (dragInProgress) return
    const before = value()
    let dragging = false
    let moved = false
    let last: PointerEvent | undefined
    let point = { x: event.clientX, y: event.clientY }
    const update = (): void => {
      const span = next(point.x, point.y)
      const current = draft()
      if (!span || !current) return
      const spans2 = replaced(current.spans, span)
      if (!allowed(spans2, span)) return
      moved = true
      setDraft({ id, action, spans: spans2 })
    }
    const scroller = options.createAutoScroll === false ? undefined : createAutoScroll({ ...options.createAutoScroll, ignore: () => spanEls.get(id), onScroll: update })
    dragInProgress = true
    const cleanup = bindDrag(el, event, {
      threshold: dragThreshold,
      cancelOnEscape: true,
      onStart: () => {
        if (draft()) return false
        dragging = true
        moved = false
        setDraft({ id, action, spans: value() })
      },
      onMove: ({ x, y, event: moveEvent }) => {
        moveEvent.preventDefault()
        last = moveEvent
        point = { x, y }
        scroller?.update(x, y)
        update()
      },
      onEnd: (endEvent, canceled) => {
        dragInProgress = false
        scroller?.stop()
        const wasDragging = dragging
        dragging = false
        if (!wasDragging) return canceled ? undefined : click?.()
        const current = draft()
        if (canceled && action !== 'draw') {
          const span = before.find((other) => other.id === id)
          if (span) say('cancel', span)
        }
        if (!current || canceled || !moved) return setDraft(null)
        const base = value()
        if (!commit(current.spans, { reason: 'drag', event: last ?? endEvent, id, action })) {
          setDraft(null)
        } else {
          settleDraft(store, value, base, () => {
            if (draft() === current) setDraft(null)
          })
        }
      },
    })
    // Keep the cleanup so the prime's onDestroy can cancel a live drag.
    void cleanup
  }

  const originalCancel = base.cancel

  return {
    ...base,
    bindTrack: base.bindTrack,
    bindSpan: base.bindSpan,
    trackPointerdown(event, track) {
      if (event.button !== 0) return
      const el = trackEls.get(track)
      const target = event.target
      // Only start a draw on empty track; a press on an existing span belongs to it.
      if (!el || !options.create || (target instanceof Element && target.closest('[data-span-id]'))) return
      const at = snap(valueAtAcross(trackEls, days(), track, event.clientX, event.clientY, min(), max()), Math.floor)
      const baseSpan = options.create({ id: '', track, start: at, end: at + step() })
      if (!baseSpan) return
      const made = (start: number, end: number): S => fit({ ...baseSpan, track, start, end }, 'start')
      drag(
        el,
        event,
        baseSpan.id,
        'draw',
        (x, y) => {
          const v = valueAtAcross(trackEls, days(), track, x, y, min(), max())
          if (v >= at) return made(at, snap(v, Math.ceil))
          return fit({ ...baseSpan, start: snap(v, Math.floor), end: at + step() }, 'end')
        },
        () => {
          const size = options.size?.()
          if (size === undefined) return
          const span = fit({ ...baseSpan, start: at, end: at + size }, 'size')
          const next = replaced(value(), span)
          if (allowed(next, span)) commit(next, { reason: 'drag', event, id: span.id, action: 'draw' })
        },
      )
      event.preventDefault()
    },
    spanPointerdown(event, id) {
      if (event.button !== 0) return
      const el = spanEls.get(id)
      const span = value().find((other) => other.id === id)
      if (!el || !span || options.disabled?.(span)) return
      const edgeTarget = event.target instanceof Element ? event.target.closest('[data-span-edge]') : null
      const edge = edgeTarget?.getAttribute('data-span-edge')
      const grabbed = valueAtAcross(trackEls, days(), span.track, event.clientX, event.clientY, min(), max()) - span.start
      if (edge === 'start' || edge === 'end') {
        drag(el, event, id, 'resize', (x, y) => {
          const v = snap(valueAtAcross(trackEls, days(), span.track, x, y, min(), max()))
          return edge === 'start' ? fit({ ...span, start: v }, 'end') : fit({ ...span, end: v }, 'start')
        })
      } else {
        drag(el, event, id, 'move', (x, y) => {
          const track = nearestTrackByX(trackEls, x) ?? span.track
          const start = snap(valueAtAcross(trackEls, days(), track, x, y, min(), max()) - grabbed)
          return fit({ ...span, track, start, end: start + span.end - span.start }, 'size')
        })
      }
    },
    cancel: originalCancel,
  }
}
