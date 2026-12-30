#!/usr/bin/env python3
"""CalendarX — Paper Signal agenda icon options (A/B/C).

Authoring space: Android adaptive icon 108x108. The launcher shows the centre 72 units
(18..90) through the mask; glyph ink is kept inside the safe circle r<=33 around (54,54).

Each option is a single-day agenda metaphor (hour rail, ticks, one event ticket, now-line
and dot) derived from the old Day Rail logo, rebuilt in the Paper Signal tokens:
paper #F0EFE8, paper-hi #FBFAF4, paper-dim #E6E3D7, ink #0A0B09, lime #C8FF14, alert #FF5A1F.

Run from this directory: python3 generate_options.py
Needs rsvg-convert. Python stdlib only (PNG decoder included for safe-circle QA).
"""
from __future__ import annotations

import base64
import struct
import subprocess
import zlib
from pathlib import Path

OUT = Path(__file__).resolve().parent

PAPER = "#F0EFE8"
PAPER_HI = "#FBFAF4"
PAPER_DIM = "#E6E3D7"
INK = "#0A0B09"
LIME = "#C8FF14"
ALERT = "#FF5A1F"


# ---------------------------------------------------------------- geometry helpers
def cut_rect(x, y, w, h, cut_tl=0, cut_tr=0, cut_br=0, cut_bl=0):
    """Axis-aligned rectangle with optional 45-degree chamfers."""
    pts = []
    # top edge (left -> right)
    pts.append((x + cut_tl, y))
    pts.append((x + w - cut_tr, y))
    if cut_tr:
        pts.append((x + w, y + cut_tr))
    pts.append((x + w, y + h - cut_br))
    if cut_br:
        pts.append((x + w - cut_br, y + h))
    pts.append((x + cut_bl, y + h)) if False else None
    pts.append((x + cut_bl, y + h))
    if cut_bl:
        pts.append((x, y + h - cut_bl))
    pts.append((x, y + cut_tl))
    if cut_tl:
        pts.append((x + cut_tl, y)) if False else None
    # dedupe consecutive duplicates
    clean = []
    for p in pts:
        if not clean or p != clean[-1]:
            clean.append(p)
    return "M" + " L".join(f"{px:g},{py:g}" for px, py in clean) + " Z"


def svg_doc(body, defs="", w=256, h=256, vb="0 0 108 108"):
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="{vb}">\n'
        f"<defs>{defs}</defs>\n{body}\n</svg>\n"
    )


# ================================================================ Option A — Day Rail Carbon
A_DEFS = f"""
<radialGradient id="a-bg" cx="0.45" cy="0.38" r="0.9">
  <stop offset="0" stop-color="#1D2118"/>
  <stop offset="0.55" stop-color="#11130E"/>
  <stop offset="1" stop-color="{INK}"/>
</radialGradient>
<radialGradient id="a-halo" cx="0.55" cy="0.42" r="0.42">
  <stop offset="0" stop-color="{LIME}" stop-opacity="0.16"/>
  <stop offset="1" stop-color="{LIME}" stop-opacity="0"/>
</radialGradient>
"""
A_PLATE = """<rect x="0" y="0" width="108" height="108" fill="url(#a-bg)"/>
<rect x="0" y="0" width="108" height="108" fill="url(#a-halo)"/>"""
A_GLYPH = f"""
<!-- hour rail + left ticks -->
<rect x="37.4" y="26" width="5.2" height="56" fill="{PAPER_HI}" opacity="0.46"/>
<rect x="29.5" y="33" width="5.6" height="3.8" fill="{PAPER_HI}" opacity="0.66"/>
<rect x="29.5" y="45.8" width="5.6" height="3.8" fill="{LIME}"/>
<rect x="29.5" y="72" width="5.6" height="3.8" fill="{PAPER_HI}" opacity="0.66"/>
<!-- ghost later event -->
<path d="{cut_rect(46, 68, 22, 11.5, cut_tr=3.6, cut_bl=3.6)}" fill="{PAPER_HI}" opacity="0.30"/>
<!-- event ticket: paper back + lime front -->
<path d="{cut_rect(49, 39.4, 31, 16.6, cut_tr=4.2, cut_bl=4.2)}" fill="{PAPER_HI}" opacity="0.28"/>
<path d="{cut_rect(46, 37, 31, 16.6, cut_tr=4.2, cut_bl=4.2)}" fill="{LIME}"/>
<rect x="52" y="42" width="18" height="4.4" fill="{INK}"/>
<rect x="52" y="48.6" width="10" height="2.6" fill="{INK}" opacity="0.62"/>
<!-- now line + dot on the rail -->
<rect x="29.5" y="58.4" width="50.5" height="4.2" fill="{PAPER_HI}"/>
<circle cx="40" cy="60.5" r="5.6" fill="{LIME}"/>
<circle cx="40" cy="60.5" r="2.4" fill="{INK}"/>
"""
A_MONO = f"""
<rect x="37.4" y="26" width="5.6" height="56" fill="#FFFFFF"/>
<rect x="29.5" y="33" width="5.6" height="3.8" fill="#FFFFFF"/>
<rect x="29.5" y="45.8" width="5.6" height="3.8" fill="#FFFFFF"/>
<rect x="29.5" y="72" width="5.6" height="3.8" fill="#FFFFFF"/>
<path d="{cut_rect(46, 68, 22, 11.5, cut_tr=3.6, cut_bl=3.6)}" fill="none" stroke="#FFFFFF" stroke-width="2.4"/>
<path d="{cut_rect(46, 37, 31, 16.6, cut_tr=4.2, cut_bl=4.2)}" fill="#FFFFFF"/>
<rect x="29.5" y="58.4" width="50.5" height="4.2" fill="#FFFFFF"/>
<circle cx="40" cy="60.5" r="5.6" fill="#FFFFFF"/>
"""

# ================================================================ Option B — Paper Slab
B_DEFS = f"""
<clipPath id="b-wedge"><path d="M108,12 V108 H12 Z"/></clipPath>
<linearGradient id="b-card" x1="0.1" y1="0" x2="0.9" y2="1">
  <stop offset="0" stop-color="#FFFEF9"/>
  <stop offset="1" stop-color="{PAPER_HI}"/>
</linearGradient>
"""
B_PLATE = f"""<rect x="0" y="0" width="108" height="108" fill="{PAPER}"/>
<rect x="0" y="0" width="108" height="108" fill="{LIME}" clip-path="url(#b-wedge)"/>"""
B_GLYPH = f"""
<!-- hour rail + ticks -->
<rect x="37.4" y="26" width="5.6" height="56" fill="{INK}"/>
<rect x="29.5" y="32.5" width="5.6" height="4" fill="{INK}"/>
<rect x="29.5" y="45.4" width="5.6" height="4" fill="{INK}"/>
<rect x="29.5" y="70.5" width="5.6" height="4" fill="{INK}"/>
<!-- ghost later event: paper card with ink edge -->
<path d="{cut_rect(47, 67.5, 22, 11.5, cut_tr=3.6, cut_bl=3.6)}" fill="{PAPER_HI}"/>
<path d="{cut_rect(47, 67.5, 22, 11.5, cut_tr=3.6, cut_bl=3.6)}" fill="none" stroke="{INK}" stroke-width="1.8"/>
<!-- event ticket: ink hard shadow + paper card with lime tab -->
<path d="{cut_rect(49, 39.2, 31, 16.6, cut_tr=4.2, cut_bl=4.2)}" fill="{INK}"/>
<path d="{cut_rect(46, 36.8, 31, 16.6, cut_tr=4.2, cut_bl=4.2)}" fill="url(#b-card)"/>
<path d="{cut_rect(46, 36.8, 31, 16.6, cut_tr=4.2, cut_bl=4.2)}" fill="none" stroke="{INK}" stroke-width="2"/>
<rect x="52" y="41.8" width="18" height="4.4" fill="{INK}"/>
<rect x="52" y="48.4" width="10" height="2.6" fill="{INK}" opacity="0.6"/>
<rect x="69" y="41.8" width="4.6" height="4.4" fill="{LIME}"/>
<!-- now line + dot -->
<rect x="29.5" y="58.4" width="51" height="4.2" fill="{INK}"/>
<circle cx="40.6" cy="60.5" r="5.8" fill="{PAPER_HI}" stroke="{INK}" stroke-width="2.2"/>
"""
B_MONO = f"""
<rect x="37.4" y="26" width="5.6" height="56" fill="#FFFFFF"/>
<rect x="29.5" y="32.5" width="5.6" height="4" fill="#FFFFFF"/>
<rect x="29.5" y="45.4" width="5.6" height="4" fill="#FFFFFF"/>
<rect x="29.5" y="70.5" width="5.6" height="4" fill="#FFFFFF"/>
<path d="{cut_rect(47, 67.5, 22, 11.5, cut_tr=3.6, cut_bl=3.6)}" fill="none" stroke="#FFFFFF" stroke-width="2.4"/>
<path d="{cut_rect(46, 36.8, 31, 16.6, cut_tr=4.2, cut_bl=4.2)}" fill="#FFFFFF"/>
<rect x="29.5" y="58.4" width="51" height="4.2" fill="#FFFFFF"/>
<circle cx="40.6" cy="60.5" r="5.8" fill="#FFFFFF"/>
"""

# ================================================================ Option C — Lime Ledger
C_DEFS = f"""
<linearGradient id="c-bg" x1="0" y1="0" x2="1" y2="1">
  <stop offset="0" stop-color="#D4FF3C"/>
  <stop offset="0.55" stop-color="{LIME}"/>
  <stop offset="1" stop-color="#AEE30A"/>
</linearGradient>
"""
C_PLATE = f"""<rect x="0" y="0" width="108" height="108" fill="url(#c-bg)"/>"""
C_GLYPH = f"""
<!-- hour rail + ticks -->
<rect x="38" y="26" width="5.6" height="56" fill="{INK}"/>
<rect x="30" y="32.5" width="5.4" height="4" fill="{INK}"/>
<rect x="30" y="45.4" width="5.4" height="4" fill="{INK}"/>
<rect x="30" y="70.5" width="5.4" height="4" fill="{INK}"/>
<!-- ghost later event: paper with ink edge -->
<path d="{cut_rect(47, 67.5, 22, 11, cut_tr=3.5, cut_bl=3.5)}" fill="{PAPER_HI}" opacity="0.88"/>
<path d="{cut_rect(47, 67.5, 22, 11, cut_tr=3.5, cut_bl=3.5)}" fill="none" stroke="{INK}" stroke-width="1.6"/>
<!-- event ticket: paper hard shadow + ink front -->
<path d="{cut_rect(49, 37.4, 31, 17, cut_tr=4.2, cut_bl=4.2)}" fill="{PAPER_HI}"/>
<path d="{cut_rect(46, 35, 31, 17, cut_tr=4.2, cut_bl=4.2)}" fill="{INK}"/>
<rect x="52.4" y="40.2" width="18" height="4.2" fill="{PAPER_HI}"/>
<rect x="52.4" y="46.5" width="10" height="2.6" fill="{LIME}"/>
<!-- now line + dot -->
<rect x="29.5" y="58.4" width="51" height="4.2" fill="{INK}"/>
<circle cx="40.6" cy="60.5" r="5.8" fill="{PAPER_HI}" stroke="{INK}" stroke-width="2.2"/>
"""
C_MONO = f"""
<rect x="38" y="26" width="5.6" height="56" fill="#FFFFFF"/>
<rect x="30" y="32.5" width="5.4" height="4" fill="#FFFFFF"/>
<rect x="30" y="45.4" width="5.4" height="4" fill="#FFFFFF"/>
<rect x="30" y="70.5" width="5.4" height="4" fill="#FFFFFF"/>
<path d="{cut_rect(47, 67.5, 22, 11, cut_tr=3.5, cut_bl=3.5)}" fill="none" stroke="#FFFFFF" stroke-width="2.8"/>
<path d="{cut_rect(46, 35, 31, 17, cut_tr=4.2, cut_bl=4.2)}" fill="#FFFFFF"/>
<rect x="29.5" y="58.4" width="51" height="4.2" fill="#FFFFFF"/>
<circle cx="40.6" cy="60.5" r="5.8" fill="#FFFFFF"/>
"""

OPTIONS = [
    {
        "key": "A",
        "slug": "day-rail-carbon",
        "name": "Day Rail / Carbon",
        "blurb": "Closest to the old Day Rail: carbon plate, paper hour rail, lime ticket and a paper now-line.",
        "defs": A_DEFS,
        "plate": A_PLATE,
        "glyph": A_GLYPH,
        "mono": A_MONO,
        "dark_plate": True,
    },
    {
        "key": "B",
        "slug": "paper-daylight-rail",
        "name": "Paper Daylight Rail",
        "blurb": "Warm paper field with the lime wedge; ink Day Rail, paper-hi event card with a lime tab.",
        "defs": B_DEFS,
        "plate": B_PLATE,
        "glyph": B_GLYPH,
        "mono": B_MONO,
        "dark_plate": True,
    },
    {
        "key": "C",
        "slug": "lime-ledger",
        "name": "Lime Ledger",
        "blurb": "Full lime plate, ink rail and ticks, ink event ticket with a paper lift and paper dot.",
        "defs": C_DEFS,
        "plate": C_PLATE,
        "glyph": C_GLYPH,
        "mono": C_MONO,
        "dark_plate": False,
    },
]


# ---------------------------------------------------------------- PNG decode (stdlib)
def decode_png(path):
    data = Path(path).read_bytes()
    assert data[:8] == b"\x89PNG\r\n\x1a\n"
    pos = 8
    idat = b""
    w = h = bit = ctype = None
    while pos < len(data):
        length = struct.unpack(">I", data[pos:pos + 4])[0]
        typ = data[pos + 4:pos + 8]
        chunk = data[pos + 8:pos + 8 + length]
        pos += 12 + length
        if typ == b"IHDR":
            w, h, bit, ctype, comp, filt, inter = struct.unpack(">IIBBBBB", chunk)
            assert bit == 8 and inter == 0 and ctype in (2, 6), (bit, ctype, inter)
        elif typ == b"IDAT":
            idat += chunk
        elif typ == b"IEND":
            break
    bpp = 4 if ctype == 6 else 3
    raw = zlib.decompress(idat)
    stride = w * bpp
    rows = []
    prev = bytearray(stride)
    p = 0
    for _ in range(h):
        f = raw[p]
        p += 1
        line = bytearray(raw[p:p + stride])
        p += stride
        if f == 1:
            for i in range(bpp, stride):
                line[i] = (line[i] + line[i - bpp]) & 0xFF
        elif f == 2:
            for i in range(stride):
                line[i] = (line[i] + prev[i]) & 0xFF
        elif f == 3:
            for i in range(stride):
                a = line[i - bpp] if i >= bpp else 0
                line[i] = (line[i] + ((a + prev[i]) >> 1)) & 0xFF
        elif f == 4:
            for i in range(stride):
                a = line[i - bpp] if i >= bpp else 0
                b = prev[i]
                c = prev[i - bpp] if i >= bpp else 0
                pa = abs(b - c)
                pb = abs(a - c)
                pc = abs(a + b - 2 * c)
                pr = a if pa <= pb and pa <= pc else (b if pb <= pc else c)
                line[i] = (line[i] + pr) & 0xFF
        rows.append(line)
        prev = line
    return w, h, bpp, rows


def raster_qa(opt, scale=6):
    """Render the glyph alone and measure max radius + ink centroid from alpha."""
    svg = svg_doc(
        f'<g>{opt["glyph"]}</g>',
        defs=opt["defs"],
        w=108 * scale,
        h=108 * scale,
    )
    glyph_svg = OUT / f'qa-glyph-{opt["key"]}.svg'
    glyph_png = OUT / f'qa-glyph-{opt["key"]}.png'
    glyph_svg.write_text(svg)
    subprocess.run(["rsvg-convert", "-w", str(108 * scale), "-h", str(108 * scale),
                    str(glyph_svg), "-o", str(glyph_png)], check=True)
    w, h, bpp, rows = decode_png(glyph_png)
    alpha_idx = bpp - 1
    max_r2 = 0.0
    sx = sy = sw = 0.0
    for yy in range(h):
        row = rows[yy]
        for xx in range(w):
            a = row[xx * bpp + alpha_idx]
            if a > 8:
                cx = (xx + 0.5) / scale
                cy = (yy + 0.5) / scale
                dx, dy = cx - 54.0, cy - 54.0
                r2 = dx * dx + dy * dy
                if r2 > max_r2:
                    max_r2 = r2
                sx += cx * a
                sy += cy * a
                sw += a
    max_r = max_r2 ** 0.5
    centroid = (sx / sw, sy / sw) if sw else (54, 54)
    glyph_svg.unlink()
    glyph_png.unlink()
    return max_r, centroid


# ---------------------------------------------------------------- preview files
def tile_svg(opt, masked=None, mono=False, mono_color=INK, plate_override=None, w=256):
    defs = opt["defs"]
    if mono:
        body = f'<g>{opt["mono"].replace("#FFFFFF", mono_color)}</g>'
        if masked == "circle":
            vb = "18 18 72 72"
            return svg_doc(
                '<defs><clipPath id="m"><circle cx="54" cy="54" r="36"/></clipPath></defs>'
                f'<g clip-path="url(#m)"><rect x="0" y="0" width="108" height="108" fill="{plate_override}"/>{body}</g>',
                w=w, h=w, vb=vb,
            )
        return svg_doc(f'<rect x="0" y="0" width="108" height="108" fill="{plate_override}"/>{body}', w=w, h=w)
    plate = plate_override if plate_override else opt["plate"]
    art = f'<rect x="0" y="0" width="108" height="108" fill="{opt["plate"] if plate_override else "none"}"/>{opt["plate"] if plate_override else opt["plate"]}{opt["glyph"]}'
    # simpler: always plate is opt["plate"]; overrides only for mono bg
    art = f'{opt["plate"]}{opt["glyph"]}'
    if masked == "circle":
        return svg_doc(
            '<defs><clipPath id="m"><circle cx="54" cy="54" r="36"/></clipPath></defs>'
            f'<g clip-path="url(#m)">{art}</g>',
            defs=defs, w=w, h=w, vb="18 18 72 72",
        )
    if masked == "squircle":
        return svg_doc(
            '<defs><clipPath id="m"><rect x="18" y="18" width="72" height="72" rx="17"/></clipPath></defs>'
            f'<g clip-path="url(#m)">{art}</g>',
            defs=defs, w=w, h=w, vb="18 18 72 72",
        )
    # rounded launcher tile master (full 108 art in a rounded 108 tile)
    return svg_doc(
        '<defs><clipPath id="tile"><rect x="0" y="0" width="108" height="108" rx="24"/></clipPath></defs>'
        f'<g clip-path="url(#tile)">{art}</g>',
        defs=defs, w=w, h=w,
    )


def render(svg_text, out_png, w=256, h=None):
    tmp = OUT / "_tmp.svg"
    tmp.write_text(svg_text)
    cmd = ["rsvg-convert", "-w", str(w)]
    if h:
        cmd += ["-h", str(h)]
    cmd += [str(tmp), "-o", str(out_png)]
    subprocess.run(cmd, check=True)
    tmp.unlink()


def data_uri(png_path):
    return "data:image/png;base64," + base64.b64encode(Path(png_path).read_bytes()).decode()


def build_all():
    report = []
    for opt in OPTIONS:
        k, slug = opt["key"], opt["slug"]
        master_svg = tile_svg(opt, w=512)
        (OUT / f"{k.lower()}-{slug}.svg").write_text(master_svg)
        render(master_svg, OUT / f"{k.lower()}-{slug}.png", w=256)
        max_r, centroid = raster_qa(opt)
        report.append((k, max_r, centroid))
        assert max_r <= 33.0, f"{k} glyph ink at r={max_r:.2f} exceeds safe circle 33"
    for k, max_r, cen in report:
        print(f"option {k}: max glyph radius {max_r:.2f} (safe <=33)  centroid ({cen[0]:.2f},{cen[1]:.2f})")

    # pre-render preview family per option for the sheet
    assets = {}
    for opt in OPTIONS:
        k = opt["key"]
        paths = {}
        # hero rounded tile (already generated above) reuse k-slug.png; make 320 for sheet
        render(tile_svg(opt, w=320), OUT / f"_sheet-{k}-hero.png", w=320)
        # circle mask on dark wallpaper tile
        render(tile_svg(opt, masked="circle", w=320), OUT / f"_sheet-{k}-circle.png", w=320)
        # squircle on paper
        render(tile_svg(opt, masked="squircle", w=320), OUT / f"_sheet-{k}-squircle.png", w=320)
        # size ladder
        for px in (72, 48, 32, 24):
            render(tile_svg(opt, w=px), OUT / f"_sheet-{k}-{px}.png", w=px)
        # monochrome on paper-dim circle
        render(tile_svg(opt, masked="circle", mono=True, mono_color=INK, plate_override=PAPER_DIM, w=320),
               OUT / f"_sheet-{k}-mono.png", w=320)
        # glyph-only for composition? not needed
        assets[k] = paths
    make_sheet()
    for p in OUT.glob("_sheet-*.png"):
        p.unlink()


def make_sheet():
    W, row_h, head_h = 1560, 258, 96
    H = head_h + row_h * len(OPTIONS) + 36
    parts = [
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">',
        f'<rect width="{W}" height="{H}" fill="{PAPER_DIM}"/>',
        f'<text x="36" y="46" font-family="DejaVu Sans, sans-serif" font-size="25" font-weight="700" fill="{INK}">CalendarX — Paper Signal agenda icon options</text>',
        f'<text x="36" y="72" font-family="DejaVu Sans Mono, monospace" font-size="13" fill="{INK}" opacity="0.68">108×108 adaptive grid · safe circle r≤33 verified per glyph · launcher masks show the centre 72dp · nothing shipped yet</text>',
    ]
    for i, opt in enumerate(OPTIONS):
        k = opt["key"]
        y = head_h + i * row_h
        parts.append(f'<line x1="36" y1="{y}" x2="{W-36}" y2="{y}" stroke="{INK}" stroke-opacity="0.18"/>')
        # left text
        parts.append(f'<rect x="36" y="{y+24}" width="42" height="42" fill="{INK}"/>')
        parts.append(f'<text x="57" y="{y+53}" text-anchor="middle" font-family="DejaVu Sans, sans-serif" font-weight="700" font-size="23" fill="{LIME}">{k}</text>')
        parts.append(f'<text x="92" y="{y+44}" font-family="DejaVu Sans, sans-serif" font-weight="700" font-size="21" fill="{INK}">{opt["name"]}</text>')
        # wrap blurb in two lines
        words = opt["blurb"].split()
        mid = len(words) // 2 + 1
        line1, line2 = " ".join(words[:mid]), " ".join(words[mid:])
        parts.append(f'<text x="92" y="{y+72}" font-family="DejaVu Sans, sans-serif" font-size="13.5" fill="{INK}" opacity="0.78">{line1}</text>')
        parts.append(f'<text x="92" y="{y+92}" font-family="DejaVu Sans, sans-serif" font-size="13.5" fill="{INK}" opacity="0.78">{line2}</text>')
        # hero tile 184
        parts.append(f'<image href="{data_uri(OUT / head_hero(k))}" x="450" y="{y+32}" width="184" height="184"/>')
        # circle on dark wallpaper
        parts.append(f'<rect x="676" y="{y+28}" width="204" height="204" rx="18" fill="#141512"/>')
        parts.append(f'<image href="{data_uri(OUT / f"_sheet-{k}-circle.png")}" x="698" y="{y+50}" width="160" height="160"/>')
        # squircle on paper
        parts.append(f'<rect x="916" y="{y+28}" width="204" height="204" rx="18" fill="{PAPER}"/>')
        parts.append(f'<image href="{data_uri(OUT / f"_sheet-{k}-squircle.png")}" x="938" y="{y+50}" width="160" height="160"/>')
        # ladder
        x = 1160
        parts.append('<text x="1160" y="{0}" font-family="DejaVu Sans Mono, monospace" font-size="11" fill="{1}" opacity="0.55">LADDER</text>'.format(y - 4, INK))
        lx = x
        for px in (72, 48, 32, 24):
            parts.append(f'<image href="{data_uri(OUT / f"_sheet-{k}-{px}.png")}" x="{lx}" y="{y + 88 - px//2}" width="{px}" height="{px}"/>')
            lx += px + 14
        parts.append(f'<text x="{x}" y="{y+120}" font-family="DejaVu Sans Mono, monospace" font-size="10.5" fill="{INK}" opacity="0.55">72 / 48 / 32 / 24 px</text>')
        # mono preview
        parts.append(f'<image href="{data_uri(OUT / f"_sheet-{k}-mono.png")}" x="1408" y="{y+52}" width="112" height="112"/>')
        parts.append(f'<text x="{x+224}" y="{y+184}" font-family="DejaVu Sans Mono, monospace" font-size="10.5" fill="{INK}" opacity="0.55">THEMED</text>')
        # labels
        parts.append(f'<text x="450" y="{y+226}" font-family="DejaVu Sans Mono, monospace" font-size="10.5" fill="{INK}" opacity="0.55">ROUNDED TILE</text>')
        parts.append(f'<text x="698" y="{y+246}" font-family="DejaVu Sans Mono, monospace" font-size="10.5" fill="{INK}" opacity="0.55">CIRCLE MASK / DARK</text>')
        parts.append(f'<text x="938" y="{y+246}" font-family="DejaVu Sans Mono, monospace" font-size="10.5" fill="{INK}" opacity="0.55">SQUIRCLE / PAPER</text>')
    parts.append('</svg>')
    sheet_svg = OUT / "agenda-options-sheet.svg"
    sheet_svg.write_text("\n".join(parts))
    subprocess.run(["rsvg-convert", "-w", "1560", str(sheet_svg), "-o", str(OUT / "agenda-options-sheet.png")], check=True)


def head_hero(k):
    opt = next(o for o in OPTIONS if o["key"] == k)
    return f"{k.lower()}-{opt['slug']}.png"


# ---------------------------------------------------------------- app assets (option B)
REPO = OUT.parents[2]
ASSETS = REPO / "assets"
WEB_PUBLIC = REPO / "apps" / "web" / "public"


def full_bleed_svg(opt, w=512):
    """Opaque square plate (no rounded corners) for apple-touch / maskable icons."""
    return svg_doc(f'{opt["plate"]}{opt["glyph"]}', defs=opt["defs"], w=w, h=w)


def png_alpha_min(path):
    w, h, bpp, rows = decode_png(path)
    if bpp != 4:
        return 255
    assert w is not None
    return min(min(row[i * bpp + 3] for i in range(w)) for row in rows)


def export_app_assets():
    """Export approved Option B (Paper Daylight Rail) to the web app + repo icon."""
    opt = next(o for o in OPTIONS if o["key"] == "B")
    ASSETS.mkdir(parents=True, exist_ok=True)
    WEB_PUBLIC.mkdir(parents=True, exist_ok=True)

    tile_svg_64 = tile_svg(opt, w=64)
    (ASSETS / "icon.svg").write_text(tile_svg_64, encoding="utf-8")
    (WEB_PUBLIC / "favicon.svg").write_text(tile_svg_64, encoding="utf-8")

    rounded = tile_svg(opt, w=108)
    full = full_bleed_svg(opt)
    render(rounded, WEB_PUBLIC / "favicon-16x16.png", 16)
    render(rounded, WEB_PUBLIC / "favicon-32x32.png", 32)
    render(full, WEB_PUBLIC / "apple-touch-icon.png", 180)
    render(full, WEB_PUBLIC / "icon-192.png", 192)
    render(full, WEB_PUBLIC / "icon-512.png", 512)

    for name in ("apple-touch-icon.png", "icon-192.png", "icon-512.png"):
        alpha = png_alpha_min(WEB_PUBLIC / name)
        if alpha != 255:
            raise SystemExit(f"{name} is not fully opaque (min alpha {alpha})")
    print("exported option B app assets: assets/icon.svg, apps/web/public/{favicon.svg,favicon-16x16.png,favicon-32x32.png,apple-touch-icon.png,icon-192.png,icon-512.png}")


if __name__ == "__main__":
    build_all()
    export_app_assets()
