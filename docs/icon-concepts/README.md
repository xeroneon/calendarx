# CalendarX app icon — concepts

Current launcher icon (`apps/android/app/src/main/res/drawable/ic_launcher_foreground.xml` +
`values/themes.xml`) is the AOSP-blue (`#1A73E8`) default-style glyph: flat white card,
blue divider, 5 dots. These three directions modernize it on the **app's own accent ramp**
(`Tokens.kt` → `CxAccent`: `#6366F1` / `#4F46E5` / `#312E81`) and the Android adaptive-icon
108dp grid (66dp safe circle respected by every glyph).

| Option | Name | Direction |
| --- | --- | --- |
| A | **Indigo Glass** | Brand-indigo gradient plate, soft top-left glow, crisp white card with an indigo event row. Closest to the current metaphor, brought onto the brand palette. Best in both light and dark launchers. |
| B | **Midnight Line** | Near-black plate with a faint indigo halo, thin gradient-stroked outline glyph, one glowing white "today" tile. Dark-first, Linear-ish; reads best on dark wallpapers and in dark mode. |
| C | **Sunrise Indigo** | Soft light plate, indigo gradient card with white binder rings and white event bars. Light, calm, stands out in a row of dark/blue calendar icons. |
| D | **Year Orbit** | No paper page: the year as an orbit — 12 month marks on a ring, one lit, today at the centre. |
| E | **Day Rail** | The day view: hour rail + ticks, one event block, a white "now" line with its dot. |
| F | **X Mark** | Typographic monogram: a two-tone indigo X on a soft light plate. No calendar cliché at all. |

## Status-bar notification icon

`ic_stat_calendar` is a 24dp alpha-mask version of the Day Rail glyph (hour rail, ticks, event
block, now-line + dot; the ghost event is dropped at this size). Sources:
`generate_status_icon.py`, previews `status-preview.png` / `status-icon.png`, candidate XML
`ic_stat_calendar-dayrail.xml` (shipped in `drawable/ic_stat_calendar.xml`). In the Android 12+
notification shade the system draws the small icon centred inside a tinted circle; the status
bar shows it as a white mask.

## Files

- `preview-set1.png` — set 1 (A/B/C), calendar-form concepts, side by side.
- `preview-set2.png` — set 2 (D/E/F), non-paper metaphors, side by side.
- `option-{A..F}-sheet.png` — full sheet for one option: rounded icon, circle mask (dark home),
  squircle mask (light home), 96/72/54/40 px ladder, monochrome themed icon tints.
- `option-{A..F}-master.svg` — 108×108 (scaled 512) vector master of the launcher tile.
- `generate.py` — source of truth; edits the geometry and re-renders every preview with
  `rsvg-convert` (`python3 generate.py` in this directory). Needs `rsvg-convert`.

## Chosen: Option E — Day Rail (shipped, Android v1.2.4+)

Landed in `apps/android/app/src/main/res`: `drawable/ic_launcher_background.xml` (radial plate +
indigo glow), `drawable/ic_launcher_foreground.xml` (the rail glyph), `drawable/ic_launcher_monochrome.xml`
(themed silhouette); `mipmap-anydpi-v26/ic_launcher*.xml` point the background layer at the drawable.
Options A–D and F remain only as concepts in this folder.

## Applying another option

The Android project uses adaptive icons, so a chosen option becomes:

1. `values/themes.xml` → `ic_launcher_background` (solid) or a gradient vector drawable for the
   plate (A/C use a gradient + glow; B a radial dark gradient).
2. `drawable/ic_launcher_foreground.xml` — glyph paths on the 108dp viewport.
3. `drawable/ic_launcher_monochrome.xml` — single-colour glyph (white fill; the launcher tints it),
   from the `MONO_*` / `D_MONO` / `E_MONO` / `F_MONO` definitions in `generate.py`.
4. `mipmap-anydpi-v26/ic_launcher*.xml` stay as-is (they already wire background/foreground/monochrome).
5. `ic_stat_calendar.xml` (notification small icon) can optionally pick up the new glyph silhouette.

All geometry is authored at 108×108 with the safe circle at r=33 so the vector drawables are a
1:1 transcription of the SVG (rounded rects + circles only; no filters/shadows).
