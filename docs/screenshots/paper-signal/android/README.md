# CalendarX Android — Paper Signal (v1.3.1)

Real 1080×2340 emulator captures of the native Compose app after the Paper Signal redesign plus the Mac Hermes readability review pass and new launcher icon (release `android-v1.3.1`). Captured 2026-12-29 on an API 34 pixel_5 AVD against the live server.

| File | Screen |
|---|---|
| `sheet.png` | 6-up contact sheet (Agenda, Month, Week, Reminders, Detail, Editor) |
| `icon.png` | Shipped Paper Signal adaptive launcher icon — Paper Daylight Rail (option B, rounded-tile preview) |
| `agenda.png` | Agenda — ink die-cut date slab, tappable week strip, WK sticker, sync strip, paper event tickets, ink bottom nav |
| `month.png` | Month — paper-hi calendar card, ink selected day, bigger square markers, selected-day list |
| `week.png` | Week — ink week board, stacked full-width overlap tickets (+N), compact times, 2-line wrapped titles, ALL DAY label, layered now-line |
| `reminders.png` | Reminders — cut search, lime section stamps, bordered COMPLETED toggle, paper tickets, square checkboxes, repeat chips |
| `detail.png` | Event detail sheet — ink top strip, cut-corner paper sheet, fact rows, bordered actions + lime Edit |
| `editor.png` | New event editor — ink header with lime Save, cut fields, square toggle with ON/OFF, 96dp bottom padding |
| `settings.png` | Settings — separated notification cards, bordered status badges, cut-top cards; fixed-skin (no theme picker) |

## Design system as shipped

- Tokens in `apps/android/app/src/main/java/dev/calendarx/app/ui/theme/Tokens.kt`: `Paper`, `PaperHi`, `PaperInk`, `PaperLime`, `PaperAlert`, `CxCut*` shapes, `CxFonts.sans/mono/display`, `PaperSignal` + `CxInkBoard` palettes. Base mono metadata is 11sp; screen-specific micro-labels were raised and contrast tightened after the Mac Hermes review.
- Fonts: `res/font/archivo.ttf`, `anton.ttf`, `plex_mono_{regular,medium,semibold}.ttf`.
- Launcher icon (v1.4.0): `res/drawable/ic_launcher_{foreground,background,monochrome}.xml` — Paper Daylight Rail: paper plate + lime corner wedge; ink hour rail and ticks; paper-hi event card with ink hard shadow and lime tab; ink now-line with paper dot. Generator + options: `docs/icon-concepts/paper-signal-agenda/`.
- Chrome in `ui/components/Chrome.kt`: `CxBrandMark`, paper `CxTopBar`, cut `CxIconButton`, ink bottom nav with lime top rule + lime active tab, sticker `CxFab` with hard shadow, square `CxCheckbox`, bordered `CxTextAction`.
- `DaySwitcher.kt` is the Agenda hero (week strip is tappable, prev/next arrows still present, whole date area opens the date picker).
- Server calendar colours are remapped into Paper Signal ink/lime/alert tones by `parseCxColor` in `Chrome.kt`.
- Fixed skin on Android: `CalendarXTheme` always uses `PaperSignal`, `resolveDark` returns false, and the Settings appearance picker was removed.

## Known trade-offs

- Week view column width on phones is narrow: overlapping events stack on one full-width ticket with a `+N` badge; long titles wrap to two lines, very short blocks use a 7sp two-line label and may still ellipsize. The week board is a dark ink overview, not a replacement for the Day timeline.
- Agenda keeps the real time-proportional timeline (7:00–3:30 Work spans the block), not the mockup's compact receipt list.
- Mixed time formats in some event details come from server/source data, not the UI layer.
