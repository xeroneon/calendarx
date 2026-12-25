#!/usr/bin/env python3
"""Status-bar notification icon candidate (Day Rail, 24dp) — SVG master + mockup preview.

Status-bar icons are alpha masks: white shapes on transparent, tinted by the system
(white on dark status bars, near-black on light ones). Geometry is authored on a 24x24
viewport so the same numbers go straight into a VectorDrawable.
"""
import subprocess
from pathlib import Path

OUT = Path(__file__).resolve().parent
FONT = "Inter,DejaVu Sans,sans-serif"
INK = "#0A0A0B"
DARKBAR = "#111318"


def n(v):
    """Compact number: drop trailing zeros, max 2 decimals."""
    return f"{round(v, 2):g}"


def rrect(x, y, w, h, r):
    x, y, w, h, r = (round(v, 2) for v in (x, y, w, h, r))
    iw, ih = n(w - 2 * r), n(h - 2 * r)
    return (f"M{n(x+r)},{n(y)} h{iw} a{n(r)},{n(r)} 0 0,1 {n(r)},{n(r)} v{ih} "
            f"a{n(r)},{n(r)} 0 0,1 -{n(r)},{n(r)} h-{iw} a{n(r)},{n(r)} 0 0,1 -{n(r)},-{n(r)} "
            f"v-{ih} a{n(r)},{n(r)} 0 0,1 {n(r)},-{n(r)} z")


def circle(cx, cy, r):
    return f"M{n(cx-r)},{n(cy)} a{n(r)},{n(r)} 0 1,0 {n(2*r)},0 a{n(r)},{n(r)} 0 1,0 -{n(2*r)},0 z"


# ------------------------------------------------ candidate geometry (24dp grid)
# Day Rail: hour rail + ticks, one event block, now-line with its dot on the rail.
RAIL = rrect(5.4, 3.0, 1.6, 18.0, 0.8)
TICKS = " ".join([
    rrect(2.3, 6.35, 2.1, 1.3, 0.65),
    rrect(2.3, 10.35, 2.1, 1.3, 0.65),
    rrect(2.3, 16.35, 2.1, 1.3, 0.65),
])
EVENT = rrect(8.8, 6.3, 11.4, 5.4, 2.7)
NOWLINE = rrect(3.3, 14.0, 17.2, 1.7, 0.85)
DOT = circle(6.2, 14.85, 2.2)

CANDIDATE_SHAPES = [
    ("rail", RAIL),
    ("ticks", TICKS),
    ("event", EVENT),
    ("nowline", NOWLINE),
    ("dot", DOT),
]


def glyph(fill="#FFFFFF", opacity=1.0, extra=""):
    paths = "\n".join(f'<path d="{d}" fill="{fill}" opacity="{opacity}"/>' for _, d in CANDIDATE_SHAPES)
    return f'<g {extra}>{paths}</g>'


# ------------------------------------------------ old icon (current res path, for comparison)
OLD_PATH = ("M19,3h-1V1h-2v2H8V1H6v2H5C3.9,3 3,3.9 3,5v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V5C21,3.9 "
            "20.1,3 19,3zM19,19H5V8h14V19zM7,10h2v2H7V10zM11,10h2v2h-2V10zM15,10h2v2h-2V10zM7,14h2v2H7V14z"
            "M11,14h2v2h-2V14zM15,14h2v2h-2V14z")


def old_glyph(fill="#FFFFFF"):
    return f'<path d="{OLD_PATH}" fill="{fill}"/>'


def svg_doc(body, defs="", w=1400, h=900, vb=None):
    vb = vb or f"0 0 {w} {h}"
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="{vb}">\n'
            f'<defs>{defs}</defs>\n{body}\n</svg>\n')


def place(content, x, y, size, tint=None, clip_circle=None, bg=None, uid="u"):
    """Place 24-unit art into a size x size box at (x, y)."""
    inner = content
    if tint:
        inner = content.replace('fill="#FFFFFF"', f'fill="{tint}"')
    parts = []
    if clip_circle:
        parts.append(f'<clipPath id="{uid}"><circle cx="12" cy="12" r="{clip_circle}"/></clipPath>')
    g = f'fill="#FFFFFF"'
    body = f'<g transform="translate({x},{y}) scale({size/24})">'
    if bg:
        body += f'<rect x="0" y="0" width="24" height="24" rx="5" fill="{bg}"/>'
    if clip_circle:
        body += f'<g clip-path="url(#{uid})">{inner}</g>'
    else:
        body += inner
    body += '</g>'
    parts.append(body)
    return "".join(parts)


def candidate_xml():
    lines = []
    for name, d in CANDIDATE_SHAPES:
        lines.append(f'''    <path
        android:fillColor="#FFFFFFFF"
        android:pathData="{d}" />''')
    return f'''<?xml version="1.0" encoding="utf-8"?>
<!--
  Status-bar small icon for CalendarX notifications (candidate — Day Rail, 24dp).
  Android renders status-bar icons as a monochrome alpha mask (white on transparent);
  the system tints it for dark/light status bars.
-->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
{chr(10).join(lines)}
</vector>
'''


def preview():
    W, H = 1400, 900
    b = [f'<rect x="0" y="0" width="{W}" height="{H}" fill="#F4F4F5"/>']
    b.append(f'<text x="60" y="64" font-family="{FONT}" font-size="30" font-weight="700" fill="#18181B">'
             'Notification status-bar icon — Day Rail (24dp)</text>')
    b.append(f'<text x="60" y="96" font-family="{FONT}" font-size="15" fill="#52525B">'
             'Status-bar icons are single-colour alpha masks — the system tints them white on dark bars and dark on light bars. '
             'Candidate on the left, current icon on the right.</text>')

    # --- large comparison on dark panel
    b.append(f'<rect x="60" y="128" width="620" height="330" rx="26" fill="{INK}"/>')
    b.append(f'<text x="88" y="164" font-family="{FONT}" font-size="12" font-weight="700" fill="#818CF8">CANDIDATE</text>')
    b.append(place(glyph(), 104, 196, 208, uid="big-new"))
    b.append(f'<text x="208" y="440" text-anchor="middle" font-family="{FONT}" font-size="12" fill="#A1A1AA">'
             'new</text>')
    b.append(f'<line x1="360" y1="190" x2="360" y2="430" stroke="#26262A" stroke-width="2"/>')
    b.append(f'<text x="410" y="164" font-family="{FONT}" font-size="12" font-weight="700" fill="#71717A">CURRENT</text>')
    b.append(place(old_glyph(), 398, 196, 208, uid="big-old"))
    b.append(f'<text x="502" y="440" text-anchor="middle" font-family="{FONT}" font-size="12" fill="#A1A1AA">'
             'old</text>')

    # --- right: size ladder on dark
    b.append(f'<rect x="712" y="128" width="628" height="330" rx="26" fill="{INK}"/>')
    b.append(f'<text x="740" y="164" font-family="{FONT}" font-size="12" font-weight="700" fill="#818CF8">'
             'ACTUAL SIZES (px @1x)</text>')
    x = 760
    for sz in (48, 32, 24, 20, 16):
        b.append(place(glyph(), x, 210 + (48 - sz) // 2, sz, uid=f"l{sz}"))
        b.append(f'<text x="{x + sz/2}" y="300" text-anchor="middle" font-family="{FONT}" font-size="11" '
                 f'fill="#A1A1AA">{sz}</text>')
        x += sz + 46
    # monochrome tinted dot row (what a 24px glyph looks like tight in the bar)
    b.append(f'<text x="740" y="356" font-family="{FONT}" font-size="12" fill="#A1A1AA">'
             'at-android real proportions (24dp in a 24dp bar slot):</text>')
    b.append(f'<rect x="740" y="374" width="572" height="56" rx="14" fill="#26262A"/>')
    x = 756
    for sz in (24, 24, 24):
        b.append(place(glyph(), x, 390, 24, uid=f"r{x}"))
        x += 60
    b.append(f'<text x="946" y="406" font-family="{FONT}" font-size="13" fill="#A1A1AA">'
             '← three consecutive 24dp draws (retina-like spacing)</text>')

    # ================= status bar mockups
    # dark status bar + dark notification shade row
    bx, by = 60, 500
    b.append(f'<rect x="{bx}" y="{by}" width="620" height="200" rx="26" fill="{DARKBAR}" stroke="#26262A"/>')
    b.append(f'<text x="{bx+26}" y="{by-8}" font-family="{FONT}" font-size="12" font-weight="600" fill="#52525B">'
             'Dark mode: status bar + notification</text>')
    # status bar row
    b.append(f'<text x="{bx+28}" y="{by+46}" font-family="{FONT}" font-size="15" font-weight="600" fill="#F4F4F5">9:41</text>')
    # fake status icons + ours
    sx = bx + 430
    b.append(f'<path d="M{sx} {by+46} l0 -10 l3 0 l0 10 z M{sx+5} {by+46} l0 -14 l3 0 l0 14 z '
             f'M{sx+10} {by+46} l0 -18 l3 0 l0 18 z M{sx+15} {by+46} l0 -21 l3 0 l0 21 z" fill="#F4F4F5"/>')
    b.append(f'<path d="M{sx+32} {by+42} q10 -9 20 0 l-3 3 q-7 -6 -14 0 z" fill="#F4F4F5"/>')
    b.append(f'<circle cx="{sx+42}" cy="{by+45}" r="2.2" fill="#F4F4F5"/>')
    b.append(f'<rect x="{sx+64}" y="{by+34}" width="20" height="11" rx="3" fill="none" stroke="#F4F4F5" stroke-width="1.6"/>')
    b.append(f'<rect x="{sx+66.5}" y="{by+36.5}" width="13" height="6" rx="1.5" fill="#F4F4F5"/>')
    b.append(f'<rect x="{sx+85}" y="{by+37}" width="2" height="5" rx="1" fill="#F4F4F5"/>')
    # our icon in bar
    b.append(place(glyph(), sx - 30, by + 30, 24, uid="sb-new"))

    # notification card
    b.append(f'<rect x="{bx+18}" y="{by+70}" width="584" height="112" rx="22" fill="#1F1F22"/>')
    # Android 12+ draws the small icon CENTRED in a system-tinted circle in the shade header.
    b.append(f'<circle cx="{bx+62}" cy="{by+104}" r="20" fill="#313449"/>')
    b.append(place(glyph(), bx + 50, by + 92, 24, uid="notif-new"))
    b.append(f'<text x="{bx+102}" y="{by+98}" font-family="{FONT}" font-size="12" fill="#A1A1AA">CalendarX</text>')
    b.append(f'<text x="{bx+102}" y="{by+120}" font-family="{FONT}" font-size="15" font-weight="600" fill="#F4F4F5">'
             'Team standup in 15 min</text>')
    b.append(f'<text x="{bx+102}" y="{by+142}" font-family="{FONT}" font-size="12" fill="#A1A1AA">'
             'Today · 9:45 – 10:00</text>')

    # light status bar variant
    lx, ly = 720, 500
    b.append(f'<rect x="{lx}" y="{ly}" width="620" height="200" rx="26" fill="#FFFFFF" stroke="#E4E4E7"/>')
    b.append(f'<text x="{lx+26}" y="{ly-8}" font-family="{FONT}" font-size="12" font-weight="600" fill="#52525B">'
             'Light mode: system tints the mask dark</text>')
    b.append(f'<text x="{lx+28}" y="{ly+46}" font-family="{FONT}" font-size="15" font-weight="600" fill="#18181B">9:41</text>')
    sx = lx + 430
    b.append(f'<path d="M{sx} {ly+46} l0 -10 l3 0 l0 10 z M{sx+5} {ly+46} l0 -14 l3 0 l0 14 z '
             f'M{sx+10} {ly+46} l0 -18 l3 0 l0 18 z M{sx+15} {ly+46} l0 -21 l3 0 l0 21 z" fill="#18181B"/>')
    b.append(f'<path d="M{sx+32} {ly+42} q10 -9 20 0 l-3 3 q-7 -6 -14 0 z" fill="#18181B"/>')
    b.append(f'<circle cx="{sx+42}" cy="{ly+45}" r="2.2" fill="#18181B"/>')
    b.append(f'<rect x="{sx+64}" y="{ly+34}" width="20" height="11" rx="3" fill="none" stroke="#18181B" stroke-width="1.6"/>')
    b.append(f'<rect x="{sx+66.5}" y="{ly+36.5}" width="13" height="6" rx="1.5" fill="#18181B"/>')
    b.append(f'<rect x="{sx+85}" y="{ly+37}" width="2" height="5" rx="1" fill="#18181B"/>')
    b.append(place(glyph(), sx - 30, ly + 30, 24, tint="#18181B", uid="sb-new-light"))
    b.append(f'<rect x="{lx+18}" y="{ly+70}" width="584" height="112" rx="22" fill="#FAFAFA" stroke="#E4E4E7"/>')
    b.append(f'<circle cx="{lx+62}" cy="{ly+104}" r="20" fill="#E7E9FB"/>')
    b.append(place(glyph(), lx + 50, ly + 92, 24, tint="#4F46E5", uid="notif-light"))
    b.append(f'<text x="{lx+102}" y="{ly+98}" font-family="{FONT}" font-size="12" fill="#71717A">CalendarX</text>')
    b.append(f'<text x="{lx+102}" y="{ly+120}" font-family="{FONT}" font-size="15" font-weight="600" fill="#18181B">'
             'Team standup in 15 min</text>')
    b.append(f'<text x="{lx+102}" y="{ly+142}" font-family="{FONT}" font-size="12" fill="#71717A">'
             'Today · 9:45 – 10:00</text>')

    # footer note with geometry breakdown
    b.append(f'<rect x="60" y="730" width="1280" height="130" rx="24" fill="#FFFFFF" stroke="#E4E4E7"/>')
    b.append(f'<text x="88" y="766" font-family="{FONT}" font-size="13" font-weight="700" fill="#4F46E5">'
             '24×24 geometry (same shapes as the launcher glyph, simplified for 24px)</text>')
    labels = [("hour rail", "x 5.4 · y 3–21 · 1.6 wide"), ("ticks", "3× dashes left of rail"),
              ("event block", "x 8.8–20.2 · y 6.3–11.7"), ("now line", "x 3.3–20.5 · y 14.0"),
              ("now dot", "on the rail at y 14.85")]
    cx = 88
    for i, (t, sub) in enumerate(labels):
        b.append(f'<text x="{cx}" y="798" font-family="{FONT}" font-size="12" font-weight="600" fill="#18181B">{t}</text>')
        b.append(f'<text x="{cx}" y="816" font-family="{FONT}" font-size="11" fill="#71717A">{sub}</text>')
        cx += 248

    return svg_doc("\n".join(b), "", w=W, h=H)


if __name__ == "__main__":
    (OUT / "status-icon.svg").write_text(
        svg_doc(f'<rect width="24" height="24" fill="#111318"/>{glyph()}', "", w=512, h=512, vb="0 0 24 24"))
    (OUT / "status-preview.svg").write_text(preview())
    (OUT / "ic_stat_calendar-dayrail.xml").write_text(candidate_xml())
    for name in ("status-icon", "status-preview"):
        subprocess.run(["rsvg-convert", "-o", str(OUT / f"{name}.png"), str(OUT / f"{name}.svg")], check=True)
    print("wrote status-icon.svg/png, status-preview.svg/png, ic_stat_calendar-dayrail.xml")
