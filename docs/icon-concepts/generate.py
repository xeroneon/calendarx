#!/usr/bin/env python3
"""Generate CalendarX app-icon concept previews (SVG masters + PNG preview sheets).

Authoring space is the Android adaptive-icon 108x108 viewport, so the same geometry can
be turned into vector drawables once an option is picked.
Safe zone: centred circle r=33 (66dp). Launcher masks show the centre 72dp (circle r=36).
Run from this directory:  python3 generate.py   (needs rsvg-convert)
"""
import math
import subprocess
from pathlib import Path

OUT = Path(__file__).resolve().parent

# app brand palette (apps/android .../ui/theme/Tokens.kt CxAccent)
I200 = "#C7CDFF"
I300 = "#A5ABFB"
I500 = "#6366F1"
I600 = "#4F46E5"
I800 = "#3730A3"
I900 = "#312E81"
INK = "#0A0A0B"


def svg_doc(body, defs="", w=512, h=512, vb="0 0 108 108"):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="{vb}">\n'
            f'<defs>{defs}</defs>\n{body}\n</svg>\n')


# ================================================================ Option A — Indigo Glass
A_DEFS = f'''
<linearGradient id="a-bg" x1="0" y1="0" x2="1" y2="1">
  <stop offset="0" stop-color="#7C83FB"/>
  <stop offset="0.5" stop-color="{I600}"/>
  <stop offset="1" stop-color="{I900}"/>
</linearGradient>
<radialGradient id="a-glow" cx="0.22" cy="0.16" r="0.85">
  <stop offset="0" stop-color="#FFFFFF" stop-opacity="0.30"/>
  <stop offset="0.55" stop-color="#FFFFFF" stop-opacity="0.04"/>
  <stop offset="1" stop-color="#FFFFFF" stop-opacity="0"/>
</radialGradient>'''
A_BG = '''<rect x="0" y="0" width="108" height="108" fill="url(#a-bg)"/>
<rect x="0" y="0" width="108" height="108" fill="url(#a-glow)"/>'''
A_GLYPH = f'''
<!-- binder rings -->
<rect x="43" y="26.5" width="4.6" height="12" rx="2.3" fill="#FFFFFF"/>
<rect x="60.4" y="26.5" width="4.6" height="12" rx="2.3" fill="#FFFFFF"/>
<!-- card (soft indigo drop for depth) -->
<rect x="33.6" y="34.6" width="40.8" height="44.4" rx="9.5" fill="{I900}" opacity="0.35"/>
<rect x="33" y="33" width="40.8" height="43.6" rx="9.5" fill="#FFFFFF"/>
<!-- event grid -->
<rect x="42.5" y="46.5" width="6" height="6" rx="1.8" fill="{I300}"/>
<rect x="51" y="46.5" width="6" height="6" rx="1.8" fill="{I300}"/>
<rect x="59.5" y="46.5" width="6" height="6" rx="1.8" fill="{I300}"/>
<rect x="42.5" y="56.5" width="15.5" height="6.2" rx="3.1" fill="{I600}"/>
<rect x="60.5" y="56.5" width="5.8" height="6.2" rx="1.9" fill="{I200}"/>
<rect x="42.5" y="66.2" width="6" height="4.6" rx="1.6" fill="{I200}"/>
<rect x="51" y="66.2" width="15.3" height="4.6" rx="2.3" fill="{I200}"/>'''

# ================================================================ Option B — Midnight Line
B_DEFS = f'''
<radialGradient id="b-bg" cx="0.5" cy="0.42" r="0.85">
  <stop offset="0" stop-color="#1E1E32"/>
  <stop offset="0.55" stop-color="#121219"/>
  <stop offset="1" stop-color="{INK}"/>
</radialGradient>
<radialGradient id="b-halo" cx="0.5" cy="0.52" r="0.36">
  <stop offset="0" stop-color="{I500}" stop-opacity="0.55"/>
  <stop offset="0.6" stop-color="{I600}" stop-opacity="0.16"/>
  <stop offset="1" stop-color="{I600}" stop-opacity="0"/>
</radialGradient>
<linearGradient id="b-line" x1="0" y1="0" x2="1" y2="1">
  <stop offset="0" stop-color="{I300}"/>
  <stop offset="0.55" stop-color="{I500}"/>
  <stop offset="1" stop-color="{I600}"/>
</linearGradient>'''
B_BG = f'''<rect x="0" y="0" width="108" height="108" fill="url(#b-bg)"/>
<circle cx="54" cy="56" r="40" fill="url(#b-halo)"/>'''
B_GLYPH = f'''
<!-- inside halo so it layers over the glow -->
<rect x="31.5" y="33.5" width="45" height="43" rx="11.5" fill="none" stroke="url(#b-line)" stroke-width="4.6"/>
<!-- binder ticks -->
<rect x="41.2" y="26" width="4.6" height="12.5" rx="2.3" fill="#F4F4F5"/>
<rect x="62.2" y="26" width="4.6" height="12.5" rx="2.3" fill="#F4F4F5"/>
<!-- subtle day dots -->
<circle cx="42.8" cy="48.6" r="2.1" fill="#4F5BC7"/>
<circle cx="54" cy="48.6" r="2.1" fill="#4F5BC7"/>
<circle cx="65.2" cy="48.6" r="2.1" fill="#4F5BC7"/>
<!-- glowing today tile -->
<circle cx="54" cy="61.5" r="12.5" fill="#818CF8" opacity="0.22"/>
<rect x="46.5" y="54" width="15" height="15" rx="4.6" fill="#FAFAFA"/>
<rect x="51.2" y="58.7" width="5.6" height="5.6" rx="1.8" fill="{I600}"/>'''

# ================================================================ Option C — Sunrise Indigo
C_DEFS = f'''
<linearGradient id="c-bg" x1="0" y1="0" x2="0.4" y2="1">
  <stop offset="0" stop-color="#FFFFFF"/>
  <stop offset="1" stop-color="#E7E7EF"/>
</linearGradient>
<linearGradient id="c-card" x1="0.1" y1="0" x2="0.9" y2="1">
  <stop offset="0" stop-color="#7379F6"/>
  <stop offset="0.55" stop-color="{I600}"/>
  <stop offset="1" stop-color="{I800}"/>
</linearGradient>
<radialGradient id="c-glow" cx="0.85" cy="0.1" r="0.9">
  <stop offset="0" stop-color="{I200}" stop-opacity="0.55"/>
  <stop offset="0.6" stop-color="{I200}" stop-opacity="0"/>
</radialGradient>'''
C_BG = '''<rect x="0" y="0" width="108" height="108" fill="url(#c-bg)"/>
<rect x="0" y="0" width="108" height="108" fill="url(#c-glow)"/>'''
C_GLYPH = f'''
<!-- binder rings -->
<rect x="43" y="25.5" width="4.8" height="12.5" rx="2.4" fill="{I600}"/>
<rect x="60.2" y="25.5" width="4.8" height="12.5" rx="2.4" fill="{I600}"/>
<!-- card -->
<rect x="34" y="37" width="42" height="44" rx="10.5" fill="{I900}" opacity="0.16"/>
<rect x="32.5" y="32.5" width="43" height="43.5" rx="10.5" fill="url(#c-card)"/>
<!-- event rows -->
<rect x="43" y="46" width="6" height="6" rx="1.9" fill="#FFFFFF"/>
<rect x="51.5" y="46" width="6" height="6" rx="1.9" fill="#FFFFFF" opacity="0.5"/>
<rect x="60" y="46" width="6" height="6" rx="1.9" fill="#FFFFFF" opacity="0.5"/>
<rect x="43" y="56" width="23" height="6.4" rx="3.2" fill="#FFFFFF"/>
<rect x="43" y="66" width="11.5" height="4.8" rx="2.4" fill="#FFFFFF" opacity="0.55"/>
<rect x="57" y="66" width="9" height="4.8" rx="2.4" fill="#FFFFFF" opacity="0.55"/>'''


# ---------------------------------------------------------------- monochrome (themed icon)
def rrect(x, y, w, h, r):
    return (f"M{x+r} {y} h{w-2*r} a{r} {r} 0 0 1 {r} {r} v{h-2*r} a{r} {r} 0 0 1 -{r} {r} "
            f"h-{w-2*r} a{r} {r} 0 0 1 -{r} -{r} v-{h-2*r} a{r} {r} 0 0 1 {r} -{r} z")


def sub(x, y, w, h, r):
    return rrect(x, y, w, h, r) + " "


# ================================================================ Option D — Year Orbit
# No paper page: the year as an orbit — 12 month markers on a ring, one lit, "now" at the centre.
D_DEFS = f'''
<linearGradient id="d-bg" x1="0" y1="0" x2="1" y2="1">
  <stop offset="0" stop-color="#7C83FB"/>
  <stop offset="0.5" stop-color="{I600}"/>
  <stop offset="1" stop-color="{I900}"/>
</linearGradient>
<radialGradient id="d-glow" cx="0.24" cy="0.14" r="0.9">
  <stop offset="0" stop-color="#FFFFFF" stop-opacity="0.26"/>
  <stop offset="0.6" stop-color="#FFFFFF" stop-opacity="0.03"/>
  <stop offset="1" stop-color="#FFFFFF" stop-opacity="0"/>
</radialGradient>
<radialGradient id="d-hit" cx="0.5" cy="0.5" r="0.5">
  <stop offset="0" stop-color="#FFFFFF" stop-opacity="0.55"/>
  <stop offset="1" stop-color="#FFFFFF" stop-opacity="0"/>
</radialGradient>'''


def _orbit():
    import math
    dots = []
    for k in range(12):
        a = math.radians(-90 + k * 30)
        x, y = 54 + 24 * math.cos(a), 54 + 24 * math.sin(a)
        if k == 2:  # the lit month (top-right)
            dots.append(f'<circle cx="{x:.2f}" cy="{y:.2f}" r="10.5" fill="url(#d-hit)"/>')
            dots.append(f'<circle cx="{x:.2f}" cy="{y:.2f}" r="4.9" fill="#FFFFFF"/>')
            dots.append(f'<circle cx="{x:.2f}" cy="{y:.2f}" r="2.0" fill="{I600}"/>')
        else:
            dots.append(f'<circle cx="{x:.2f}" cy="{y:.2f}" r="2.7" fill="#FFFFFF" opacity="0.88"/>')
    return "\n".join(dots)


D_BG = '''<rect x="0" y="0" width="108" height="108" fill="url(#d-bg)"/>
<rect x="0" y="0" width="108" height="108" fill="url(#d-glow)"/>'''
D_GLYPH = f'''
<!-- year ring + 12 month marks, one lit -->
<circle cx="54" cy="54" r="24" fill="none" stroke="#FFFFFF" stroke-width="2.6" opacity="0.34"/>
{_orbit()}
<!-- centre = today -->
<circle cx="54" cy="54" r="6.6" fill="url(#d-hit)"/>
<circle cx="54" cy="54" r="3.4" fill="#FFFFFF"/>'''
def _orbit_points():
    return [(54 + 24 * math.cos(math.radians(-90 + k * 30)),
             54 + 24 * math.sin(math.radians(-90 + k * 30))) for k in range(12)]


D_MONO = ('<circle cx="54" cy="54" r="24" fill="none" stroke="#FFFFFF" stroke-width="3.2"/>\n'
          + "\n".join(f'<circle cx="{x:.2f}" cy="{y:.2f}" r="5.2" fill="#FFFFFF"/>'
                      for x, y in _orbit_points())
          + '\n<circle cx="54" cy="54" r="5.2" fill="#FFFFFF"/>')

# ================================================================ Option E — Day Rail
# A single day's timeline: hour rail, one event block, a white "now" line with its dot.
E_DEFS = f'''
<radialGradient id="e-bg" cx="0.5" cy="0.42" r="0.88">
  <stop offset="0" stop-color="#1E1E32"/>
  <stop offset="0.55" stop-color="#121219"/>
  <stop offset="1" stop-color="{INK}"/>
</radialGradient>
<linearGradient id="e-ev" x1="0" y1="0" x2="1" y2="1">
  <stop offset="0" stop-color="#A5ABFB"/>
  <stop offset="0.55" stop-color="{I500}"/>
  <stop offset="1" stop-color="{I600}"/>
</linearGradient>
<radialGradient id="e-glow" cx="0.5" cy="0.35" r="0.42">
  <stop offset="0" stop-color="{I500}" stop-opacity="0.38"/>
  <stop offset="1" stop-color="{I600}" stop-opacity="0"/>
</radialGradient>'''
E_BG = f'''<rect x="0" y="0" width="108" height="108" fill="url(#e-bg)"/>
<circle cx="54" cy="44" r="44" fill="url(#e-glow)"/>'''
E_GLYPH = f'''
<!-- hour rail -->
<rect x="37.6" y="27" width="3.6" height="54" rx="1.8" fill="#FFFFFF" opacity="0.34"/>
<!-- hour ticks (left of rail) -->
<rect x="29.5" y="33" width="5.2" height="3" rx="1.5" fill="#FFFFFF" opacity="0.30"/>
<rect x="29.5" y="45" width="5.2" height="3" rx="1.5" fill="#FFFFFF" opacity="0.30"/>
<rect x="29.5" y="73" width="5.2" height="3" rx="1.5" fill="#FFFFFF" opacity="0.30"/>
<!-- ghost later event -->
<rect x="44" y="68" width="20" height="11.5" rx="5.75" fill="#FFFFFF" opacity="0.20"/>
<!-- the event -->
<rect x="44" y="38.5" width="31" height="14.5" rx="7.25" fill="url(#e-ev)"/>
<rect x="49.5" y="43.75" width="14" height="3.6" rx="1.8" fill="#FFFFFF" opacity="0.92"/>
<!-- now line + its dot on the rail -->
<rect x="29.5" y="59.4" width="49" height="3.2" rx="1.6" fill="#FFFFFF"/>
<circle cx="39.4" cy="61" r="4.4" fill="#FFFFFF"/>'''
E_MONO = (f'<path fill="#FFFFFF" d="{rrect(37.6,27,3.6,54,1.8)}"/>\n'
          f'<path fill="#FFFFFF" d="{rrect(29.5,33,5.2,3,1.5)}{rrect(29.5,45,5.2,3,1.5)}'
          f'{rrect(29.5,73,5.2,3,1.5)}"/>\n'
          f'<path fill="#FFFFFF" d="{rrect(44,68,20,11.5,5.75)}"/>\n'
          f'<path fill="#FFFFFF" d="{rrect(44,38.5,31,14.5,7.25)}"/>\n'
          f'<path fill="#FFFFFF" d="{rrect(29.5,59.4,49,3.2,1.6)}"/>\n'
          '<circle cx="39.4" cy="61" r="4.4" fill="#FFFFFF"/>')

# ================================================================ Option F — X Mark
# Typographic monogram: a two-tone indigo X on a soft light plate. No calendar cliché at all.
F_DEFS = f'''
<linearGradient id="f-bg" x1="0" y1="0" x2="0.35" y2="1">
  <stop offset="0" stop-color="#FFFFFF"/>
  <stop offset="1" stop-color="#E7E7EF"/>
</linearGradient>
<linearGradient id="f-xa" x1="0" y1="0" x2="1" y2="1">
  <stop offset="0" stop-color="{I800}"/>
  <stop offset="1" stop-color="{I600}"/>
</linearGradient>
<linearGradient id="f-xb" x1="1" y1="0" x2="0" y2="1">
  <stop offset="0" stop-color="#6F76F7"/>
  <stop offset="1" stop-color="{I500}"/>
</linearGradient>
<radialGradient id="f-glow" cx="0.82" cy="0.08" r="0.9">
  <stop offset="0" stop-color="{I200}" stop-opacity="0.6"/>
  <stop offset="0.65" stop-color="{I200}" stop-opacity="0"/>
</radialGradient>'''
F_BG = '''<rect x="0" y="0" width="108" height="108" fill="url(#f-bg)"/>
<rect x="0" y="0" width="108" height="108" fill="url(#f-glow)"/>'''
F_GLYPH = '''
<!-- crossing strokes; draw the lighter one first so the darker arm sits on top -->
<path d="M39.5 37.5 L68.5 70.5" fill="none" stroke="url(#f-xb)" stroke-width="12.4" stroke-linecap="round"/>
<path d="M68.5 37.5 L39.5 70.5" fill="none" stroke="url(#f-xa)" stroke-width="12.4" stroke-linecap="round"/>'''
F_MONO = '''
<path d="M39.5 37.5 L68.5 70.5" fill="none" stroke="#FFFFFF" stroke-width="12.4" stroke-linecap="round"/>
<path d="M68.5 37.5 L39.5 70.5" fill="none" stroke="#FFFFFF" stroke-width="12.4" stroke-linecap="round"/>'''


MONO_A = (f'<path fill="#FFFFFF" d="{rrect(43,26.5,4.6,12,2.3)}"/>\n'
          f'<path fill="#FFFFFF" d="{rrect(60.4,26.5,4.6,12,2.3)}"/>\n'
          f'<path fill="#FFFFFF" fill-rule="evenodd" d="{rrect(33,33,40.8,43.6,9.5)} '
          f'{sub(42.5,46.5,6,6,1.8)}{sub(51,46.5,6,6,1.8)}{sub(59.5,46.5,6,6,1.8)}'
          f'{sub(42.5,56.5,15.5,6.2,3.1)}{sub(60.5,56.5,5.8,6.2,1.9)}'
          f'{sub(42.5,66.2,6,4.6,1.6)}{sub(51,66.2,15.3,4.6,2.3)}"/>')

MONO_B = (f'<path fill="#FFFFFF" fill-rule="evenodd" d="{rrect(29.2,31.2,49.6,47.6,13.8)} '
          f'{rrect(33.8,35.8,40.4,38.4,9.2)}"/>\n'
          f'<path fill="#FFFFFF" d="{rrect(41.2,26,4.6,12.5,2.3)}"/>\n'
          f'<path fill="#FFFFFF" d="{rrect(62.2,26,4.6,12.5,2.3)}"/>\n'
          f'<path fill="#FFFFFF" d="{rrect(46.5,54,15,15,4.6)}"/>')

MONO_C = (f'<path fill="#FFFFFF" fill-rule="evenodd" d="{rrect(43,25.5,4.8,12,2.4)} '
          f'{rrect(60.2,25.5,4.8,12,2.4)} {rrect(32.5,32.5,43,43.5,10.5)} '
          f'{sub(43,46,6,6,1.9)}{sub(51.5,46,6,6,1.9)}{sub(60,46,6,6,1.9)}'
          f'{sub(43,56,23,6.4,3.2)}'
          f'{sub(43,66,11.5,4.8,2.4)}{sub(57,66,9,4.8,2.4)}"/>')

CONCEPTS = {
    "A": dict(name="Indigo Glass",
              tag="Brand-indigo gradient plate · crisp white card · indigo event rows",
              defs=A_DEFS, bg=A_BG, glyph=A_GLYPH, mono=MONO_A),
    "B": dict(name="Midnight Line",
              tag="Near-black plate · thin gradient outline · glowing white “today” tile",
              defs=B_DEFS, bg=B_BG, glyph=B_GLYPH, mono=MONO_B),
    "C": dict(name="Sunrise Indigo",
              tag="Soft light plate · indigo gradient card · white rings and event bars",
              defs=C_DEFS, bg=C_BG, glyph=C_GLYPH, mono=MONO_C),
    "D": dict(name="Year Orbit",
              tag="No paper page: the year as an orbit — 12 month marks on a ring, one lit, today at the centre",
              defs=D_DEFS, bg=D_BG, glyph=D_GLYPH, mono=D_MONO),
    "E": dict(name="Day Rail",
              tag="The day view: hour rail, one event block, a white now-line with its dot",
              defs=E_DEFS, bg=E_BG, glyph=E_GLYPH, mono=E_MONO),
    "F": dict(name="X Mark",
              tag="Typographic monogram: a two-tone indigo X on a soft light plate — no calendar cliché",
              defs=F_DEFS, bg=F_BG, glyph=F_GLYPH, mono=F_MONO),
}

FONT = "Inter,DejaVu Sans,sans-serif"


def masked(content, shape, size, x, y, uid):
    """Place `content` (108-unit art) as a masked launcher tile whose CENTRE 72 units fill the tile."""
    if shape == "circle":
        clip = f'<clipPath id="{uid}"><circle cx="54" cy="54" r="36"/></clipPath>'
    elif shape == "squircle":
        clip = f'<clipPath id="{uid}"><rect x="18" y="18" width="72" height="72" rx="23"/></clipPath>'
    else:
        clip = f'<clipPath id="{uid}"><rect x="0" y="0" width="108" height="108" rx="24.5"/></clipPath>'
    if shape in ("circle", "squircle"):
        inner = (f'<g clip-path="url(#{uid})"><svg x="0" y="0" width="108" height="108" '
                 f'viewBox="18 18 72 72">{content}</svg></g>')
    else:
        inner = f'<g clip-path="url(#{uid})">{content}</g>'
    return f'{clip}<g transform="translate({x},{y}) scale({size/108})">{inner}</g>'


def sheet(letter, c):
    W, H = 1320, 600
    full = c["bg"] + c["glyph"]
    b = []
    b.append(f'<text x="62" y="62" font-family="{FONT}" font-size="30" font-weight="700" fill="#18181B">'
             f'Option {letter} — {c["name"]}</text>')
    b.append(f'<text x="62" y="94" font-family="{FONT}" font-size="16" fill="#52525B">{c["tag"]}</text>')

    # hero rounded icon on white card
    b.append('<rect x="36" y="140" width="332" height="332" rx="28" fill="#FFFFFF" stroke="#E4E4E7"/>')
    b.append(masked(full, "rounded", 296, 54, 158, f"hs{letter}"))
    b.append(f'<text x="202" y="500" text-anchor="middle" font-family="{FONT}" font-size="14" fill="#71717A">'
             'Launcher icon (rounded)</text>')

    # dark wallpaper circle
    b.append(f'<rect x="404" y="140" width="236" height="236" rx="24" fill="{INK}"/>')
    b.append(masked(full, "circle", 204, 420, 156, f"dc{letter}"))
    b.append(f'<text x="522" y="404" text-anchor="middle" font-family="{FONT}" font-size="14" fill="#71717A">'
             'Circle mask · dark home</text>')

    # light wallpaper squircle
    b.append('<rect x="684" y="140" width="236" height="236" rx="24" fill="#FAFAFA" stroke="#E4E4E7"/>')
    b.append(masked(full, "squircle", 204, 700, 156, f"ls{letter}"))
    b.append(f'<text x="802" y="404" text-anchor="middle" font-family="{FONT}" font-size="14" fill="#71717A">'
             'Squircle mask · light home</text>')

    # size ladder on dark strip
    b.append(f'<rect x="404" y="432" width="516" height="120" rx="22" fill="#18181B"/>')
    x = 432
    for sz in (96, 72, 54, 40):
        b.append(masked(full, "circle", sz, x, 448, f"sz{letter}{sz}"))
        b.append(f'<text x="{x + sz/2}" y="536" text-anchor="middle" font-family="{FONT}" font-size="12" '
                 f'fill="#A1A1AA">{sz}px</text>')
        x += sz + 54

    # monochrome themed column
    b.append('<rect x="956" y="140" width="328" height="412" rx="24" fill="#1F1F22"/>')
    b.append(f'<text x="1120" y="176" text-anchor="middle" font-family="{FONT}" font-size="13" fill="#E4E4E7" '
             'font-weight="600">Monochrome (Android 13+ themed)</text>')
    tints = ("#E4E4F7", "#A5ABFB", "#D6D6E4")
    tints_labels = ("light wall", "mid wall", "accent wall")
    for i, (tint, lbl) in enumerate(zip(tints, tints_labels)):
        px = 984 + i * 96
        mono = f'<svg x="0" y="0" width="108" height="108" viewBox="24 24 60 60">{c["mono"].replace("#FFFFFF", tint)}</svg>'
        b.append(f'<g transform="translate({px},208) scale({66/108})">{mono}</g>')
        b.append(f'<text x="{px+33}" y="292" text-anchor="middle" font-family="{FONT}" font-size="11" '
                 f'fill="#A1A1AA">{lbl}</text>')
    b.append(f'<text x="1120" y="356" text-anchor="middle" font-family="{FONT}" font-size="13" fill="#818CF8" '
             'font-weight="600">CalendarX</text>')
    b.append(f'<text x="1120" y="380" text-anchor="middle" font-family="{FONT}" font-size="12" fill="#A1A1AA">'
             f'Option {letter} · {c["name"]}</text>')
    b.append(f'<text x="1120" y="486" text-anchor="middle" font-family="{FONT}" font-size="12" fill="#71717A">'
             'Adaptive icon · 108dp canvas</text>')
    b.append(f'<text x="1120" y="508" text-anchor="middle" font-family="{FONT}" font-size="12" fill="#71717A">'
             '66dp safe zone respected</text>')

    body = f'<rect x="0" y="0" width="{W}" height="{H}" fill="#F4F4F5"/>' + "\n".join(b)
    return svg_doc(body, c["defs"], w=W, h=H, vb=f"0 0 {W} {H}")


def combined(letters, title, subtitle, out_name):
    W, H = 1500, 740
    defs = "".join(CONCEPTS[l]["defs"] for l in letters)
    b = [f'<rect x="0" y="0" width="{W}" height="{H}" fill="#F4F4F5"/>']
    b.append(f'<text x="64" y="70" font-family="{FONT}" font-size="34" font-weight="700" fill="#18181B">{title}</text>')
    b.append(f'<text x="64" y="104" font-family="{FONT}" font-size="16" fill="#52525B">{subtitle}</text>')
    for i, letter in enumerate(letters):
        c = CONCEPTS[letter]
        x0 = 64 + i * 464
        full = c["bg"] + c["glyph"]
        b.append(f'<rect x="{x0}" y="140" width="432" height="540" rx="28" fill="#FFFFFF" stroke="#E4E4E7"/>')
        b.append(f'<text x="{x0+32}" y="186" font-family="{FONT}" font-size="14" font-weight="700" fill="#4F46E5">'
                 f'OPTION {letter}</text>')
        b.append(f'<text x="{x0+32}" y="218" font-family="{FONT}" font-size="24" font-weight="700" fill="#18181B">'
                 f'{c["name"]}</text>')
        b.append(f'<text x="{x0+32}" y="244" font-family="{FONT}" font-size="12" fill="#71717A">{c["tag"]}</text>')
        b.append(masked(full, "rounded", 248, x0 + 92, 268, f"ch{letter}"))
        b.append(f'<rect x="{x0+28}" y="552" width="376" height="104" rx="20" fill="{INK}"/>')
        x = x0 + 48
        for sz in (88, 64, 48):
            b.append(masked(full, "circle", sz, x, 564, f"cm{letter}{sz}"))
            b.append(f'<text x="{x+sz/2}" y="648" text-anchor="middle" font-family="{FONT}" font-size="10" '
                     f'fill="#A1A1AA">{sz}</text>')
            x += sz + 36
        b.append(masked(full, "squircle", 76, x0 + 322, 566, f"cs{letter}"))
    (OUT / out_name).write_text(svg_doc("\n".join(b), defs, w=W, h=H, vb=f"0 0 {W} {H}"))


def write_all():
    for letter, c in CONCEPTS.items():
        (OUT / f"option-{letter}-master.svg").write_text(
            svg_doc(f'<clipPath id="m{letter}"><rect x="0" y="0" width="108" height="108" rx="24.5"/></clipPath>'
                    f'<g clip-path="url(#m{letter})">{c["bg"] + c["glyph"]}</g>', c["defs"]))
        (OUT / f"option-{letter}-sheet.svg").write_text(sheet(letter, c))
    combined(("A", "B", "C"),
             "CalendarX — app icon concepts (set 1: calendar forms)",
             "Three directions on the app’s indigo accent ramp (#6366F1 → #312E81) and the 108dp adaptive-icon grid.",
             "preview-set1.svg")
    combined(("D", "E", "F"),
             "CalendarX — app icon concepts (set 2: beyond the paper calendar)",
             "Year as an orbit · day as a timeline · the X as a monogram. Same ramp, same 108dp grid.",
             "preview-set2.svg")
    for p in sorted(OUT.glob("*.svg")):
        subprocess.run(["rsvg-convert", "-o", str(p.with_suffix(".png")), str(p)], check=True)


if __name__ == "__main__":
    write_all()
    print("\n".join(sorted(x.name for x in OUT.iterdir())))
