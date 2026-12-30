# CalendarX Paper Signal — agenda icon options (for approval)

Generated from `generate_options.py` on the 108×108 Android adaptive grid. **Option B (Paper Daylight Rail) was approved and shipped in v1.4.0**; A and C remain reference options in this folder.

Brief: keep the focus on the **agenda / day timeline** like the old Day Rail logo (hour rail, ticks, one event ticket, now-line + dot), rebuilt in the Paper Signal palette (`paper #F0EFE8`, `paper-hi #FBFAF4`, `ink #0A0B09`, `lime #C8FF14`).

| Option | Name | Construction | Plate mood | Max glyph radius (safe ≤33) | Ink centroid |
|---|---|---|---|---|---|
| A | Day Rail / Carbon | Ink plate; paper hour rail + ticks; lime event ticket; paper now-line + lime dot; ghost later event | Carbon ink | 32.70 | (55.23, 52.50) |
| B | Paper Daylight Rail | Warm paper plate with lime corner wedge; ink hour rail + ticks; paper-hi event card with ink shadow and lime tab; ink now-line + paper dot | Paper | 32.48 | (54.59, 55.12) |
| C | Lime Ledger | Full lime plate; ink rail + ticks; ink event ticket with paper-lift shadow; ink now-line + paper dot | Signal lime | 32.14 | (54.68, 54.39) |

## Files
- `a-day-rail-carbon.svg/.png` — Option A rounded-tile master + 256 px preview
- `b-paper-daylight-rail.svg/.png` — Option B
- `c-lime-ledger.svg/.png` — Option C
- `agenda-options-sheet.svg/.png` — combined comparison sheet (hero, circle mask on dark, squircle on paper, 72/48/32/24 ladder, themed monochrome)
- `generate_options.py` — single source of truth for geometry, previews, safe-circle raster QA and sheet. Also exports the approved Option B to `assets/icon.svg` and the web app assets under `apps/web/public/` (`favicon.svg`, 16/32 PNGs, `apple-touch-icon.png`, `icon-192.png`, `icon-512.png`) — used by the web brand mark and the T3 Code project icon.

## QA
- Raster safe-circle check: glyph layer alone rendered at 648 px (6×), furthest alpha pixel from (54,54) ÷ 6 ≤ 33.0 for all options.
- Vision review: Gemini 3 Flash and Claude Sonnet reviewed the sheet and per-option 256 px PNGs; the paper Day Rail (B) was picked as strongest for legibility and brand fit, with A as the closest nod to the old dark logo and C as the bold lime field.

## Applying the chosen option
Replace `res/drawable/ic_launcher_foreground.xml`, `ic_launcher_background.xml` and `ic_launcher_monochrome.xml` from the selected option's geometry, verify on-device in App info, then release per the CalendarX release rule. Mixing parts (e.g. A's plate with B's ticket) becomes a new option letter and keeps these files.
