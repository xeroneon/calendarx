'use client'

/**
 * Quick-range control (XER-549, revised XER-687).
 *
 * A `SegmentedControl` from the UI SDK picks the range (this week / next week /
 * this month / next month / a year out). It used to print its own "Dec 14 – 20,
 * 2026 · 7 days · December" summary underneath, which kept saying *today's* week
 * even while the grid showed another month — two competing date labels on one
 * screen. The toolbar title is now the single authority; this control is just
 * the jump buttons.
 */
import * as React from 'react'
import { SegmentedControl, SegmentedControlItem } from '@ui-sdk/react/segmented-control'
import { QUICK_RANGES, resolveQuickRange, todayYmd, ymdKey, type QuickRangeKind, type YMD } from '~/lib/calendar'

export interface QuickRangesProps {
  locale: string
  weekStartsOn: number
  /** Jump the browser to a resolved range. */
  onPick: (range: { kind: QuickRangeKind; start: string; end: string }) => void
}

export function QuickRanges({ weekStartsOn, onPick }: QuickRangesProps): React.ReactElement {
  const todayIso = ymdKey(todayYmd())
  const [kind, setKind] = React.useState<QuickRangeKind>('this-week')

  return (
    <div className="cl-quickrange" data-cl-quickrange>
      <SegmentedControl
        aria-label="Jump to range"
        value={kind}
        onValueChange={(value) => {
          const next = value as QuickRangeKind
          setKind(next)
          onPick({ kind: next, ...resolveQuickRange(next, todayIso, weekStartsOn) })
        }}
      >
        {QUICK_RANGES.map((r) => (
          <SegmentedControlItem key={r.kind} value={r.kind} className="cl-qr-item">
            {r.label}
          </SegmentedControlItem>
        ))}
      </SegmentedControl>
    </div>
  )
}

/** Anchor YMD for a quick range (exported for the browser's jump handler). */
export function quickRangeDay(start: string): YMD {
  return {
    year: Number(start.slice(0, 4)),
    month: Number(start.slice(5, 7)),
    day: Number(start.slice(8, 10)),
  }
}
