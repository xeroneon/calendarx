# CalendarX Android — Paper Signal (v1.3.0)

Real 1080×2340 emulator captures of the native Compose app after the Paper Signal redesign (release `android-v1.3.0`, source `8af5fb6`). Captured 2026-12-29 on an API 34 pixel_5 AVD against the live server.

| File | Screen |
|---|---|
| `sheet.png` | 6-up contact sheet (Agenda, Month, Week, Reminders, Detail, Editor) |
| `agenda.png` | Agenda — ink die-cut date slab, live week strip, sync strip, paper event tickets, ink bottom nav |
| `month.png` | Month — paper-hi calendar card, ink selected day, square markers, selected-day list |
| `week.png` | Week — ink week board, solid lime / paper / alert event blocks, lime now-line |
| `reminders.png` | Reminders — cut search, lime section stamps, paper ticket cards, square checkboxes, repeat chips |
| `detail.png` | Event detail sheet — ink top strip, cut-corner paper sheet, fact rows, lime Edit |
| `editor.png` | New event editor — ink header with lime Save, cut fields, square toggle |
| `settings.png` | Settings — paper cards, ink/mono headings; fixed-skin (theme picker removed) |

## Design system as shipped

- Tokens in `apps/android/app/src/main/java/dev/calendarx/app/ui/theme/Tokens.kt`: `Paper`, `PaperHi`, `PaperInk`, `PaperLime`, `PaperAlert`, `CxCut*` shapes, `CxFonts.sans/mono/display`, `PaperSignal` + `CxInkBoard` palettes.
- Fonts: `res/font/archivo.ttf`, `anton.ttf`, `plex_mono_{regular,medium,semibold}.ttf`.
- Chrome in `ui/components/Chrome.kt`: `CxBrandMark`, paper `CxTopBar`, cut `CxIconButton`, ink top-rule bottom nav with lime active tab, sticker `CxFab` with hard shadow, square `CxCheckbox`.
- `DaySwitcher.kt` is the Agenda hero (week strip is tappable, prev/next arrows still present, whole date area opens the date picker).
- Server calendar colours are remapped into Paper Signal ink/lime/alert tones by `parseCxColor` in `Chrome.kt`.
- Fixed skin on Android: `CalendarXTheme` always uses `PaperSignal`, `resolveDark` returns false, and the Settings appearance picker was removed.

## Known trade-offs

- Week view column width on phones is narrow; long event titles ellipsize. The week board is a dark ink overview, not a replacement for the Day timeline.
- The launcher icon is still the previous Day Rail icon; a Paper Signal icon pass is a follow-up.
- Agenda keeps the real time-proportional timeline (7:00–3:30 Work spans the block), not the mockup's compact receipt list.
