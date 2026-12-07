#!/usr/bin/env python3
"""Draws the map on each tribe's topic page: the land of the twelve tribes, with
that tribe's portion filled in.

The boundaries follow the tribal allotments of Joshua 13-19 as Bible atlases
commonly draw them. They are a reconstruction, approximate, and the atlases
differ in places, which is what each page's caption says. The coast, the Jordan
and the two seas are drawn from a handful of points each: an outline to find
the portion by, not a survey.

    /usr/bin/python3 scripts/site/make_tribe_maps.py

writes app/src/main/resources/META-INF/resources/images/tribes/<slug>.svg, one
per tribe page, served at /images/tribes/<slug>.svg. Rerun it after changing a
boundary; the output is deterministic, so an unchanged map gives no diff.
"""
from __future__ import annotations

import math
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "app/src/main/resources/META-INF/resources/images/tribes"

# ── the frame: lon/lat, drawn equirectangular at the latitude of the middle ─────
WEST, EAST, SOUTH, NORTH = 33.95, 36.40, 30.55, 33.65
WIDTH = 400
KX = math.cos(math.radians((SOUTH + NORTH) / 2))
SCALE = WIDTH / ((EAST - WEST) * KX)
HEIGHT = round((NORTH - SOUTH) * SCALE)

# ── colours: the map carries its own background, so it reads on a light or dark page
SEA, LAND, TRIBE, EDGE = "#cfe0ea", "#f3efe6", "#e6dfcf", "#9c917c"
FILL, FILL_EDGE, INK, WATER_INK = "#dc9d55", "#8a5a1f", "#2e271d", "#4d6f86"

# ── shared lines (lon, lat) ─────────────────────────────────────────────────────
COAST = [  # north to south
    (35.40, 33.65), (35.37, 33.56), (35.19, 33.27), (35.10, 33.05), (35.07, 32.92),
    (35.05, 32.80), (34.95, 32.83), (34.93, 32.68), (34.92, 32.61), (34.89, 32.50),
    (34.85, 32.30), (34.80, 32.16), (34.80, 32.10), (34.75, 32.05), (34.69, 31.92),
    (34.64, 31.80), (34.55, 31.67), (34.44, 31.52), (34.25, 31.31), (34.05, 31.20),
    (33.95, 31.16),
]
JORDAN = [  # Dead Sea to the Sea of Galilee
    (35.55, 31.77), (35.55, 31.85), (35.55, 31.92), (35.54, 32.02), (35.53, 32.10),
    (35.53, 32.20), (35.54, 32.30), (35.55, 32.42), (35.56, 32.55), (35.58, 32.70),
]
UPPER_JORDAN = [(35.62, 32.89), (35.61, 33.07), (35.65, 33.25), (35.68, 33.45), (35.70, 33.65)]
DEAD_SEA = [
    (35.55, 31.77), (35.59, 31.62), (35.58, 31.45), (35.57, 31.25), (35.53, 31.10),
    (35.45, 31.00), (35.38, 31.02), (35.37, 31.20), (35.40, 31.40), (35.40, 31.55),
    (35.44, 31.70), (35.48, 31.77),
]
GALILEE = [
    (35.58, 32.70), (35.64, 32.72), (35.65, 32.80), (35.63, 32.86), (35.62, 32.89),
    (35.57, 32.89), (35.53, 32.86), (35.52, 32.80), (35.55, 32.74),
]


def coast(a: tuple, b: tuple) -> list:
    """The coast from point a to point b, either way round."""
    i, j = COAST.index(a), COAST.index(b)
    return COAST[i:j + 1] if i <= j else COAST[j:i + 1][::-1]


def jordan(a: tuple, b: tuple) -> list:
    i, j = JORDAN.index(a), JORDAN.index(b)
    return JORDAN[i:j + 1] if i <= j else JORDAN[j:i + 1][::-1]


# Judah's northern border, Joshua 15:5-11: the mouth of the Jordan, south of
# Jerusalem, Kiryat-jearim, Beth-shemesh, Ekron, Jabneel, the sea.
JUDAH_NORTH = [
    (35.55, 31.77), (35.50, 31.82), (35.40, 31.80), (35.30, 31.78), (35.235, 31.77),
    (35.20, 31.79), (35.10, 31.81), (34.98, 31.75), (34.92, 31.78), (34.85, 31.78),
    (34.74, 31.87), (34.69, 31.92),
]
# Benjamin's northern border and Ephraim's southern, Joshua 16:1-3 and 18:12-13:
# by Jericho, Bethel, to lower Beth-horon.
BENJAMIN_NORTH = [(35.55, 31.92), (35.45, 31.90), (35.35, 31.92), (35.22, 31.93), (35.10, 31.88)]
# Dan's eastern edge, from Beth-horon by Gezer to the Yarkon (Me-jarkon, Joshua 19:46).
DAN_EAST = [(35.10, 31.88), (35.05, 31.92), (35.00, 32.00), (34.92, 32.10), (34.80, 32.10)]
# Ephraim's northern border, Joshua 16:6-8 and 17:7-9: the brook Kanah, Tappuah,
# Michmethah, Taanath-shiloh, Janoah, the Jordan.
EPHRAIM_NORTH = [
    (34.80, 32.16), (34.95, 32.15), (35.10, 32.16), (35.22, 32.12), (35.30, 32.20),
    (35.38, 32.17), (35.42, 32.12), (35.53, 32.10),
]
# Manasseh's northern border west of the Jordan: below Carmel, Jokneam, Megiddo,
# Taanach, Ibleam, Gilboa, the Jordan.
MANASSEH_NORTH = [
    (34.93, 32.68), (35.11, 32.66), (35.18, 32.58), (35.22, 32.52), (35.29, 32.44),
    (35.40, 32.42), (35.55, 32.42),
]
# Issachar's northern border, Joshua 19:22: by Tabor to the Jordan.
ISSACHAR_NORTH = [(35.18, 32.58), (35.22, 32.62), (35.30, 32.64), (35.39, 32.69), (35.50, 32.69), (35.58, 32.70)]
# Zebulun's northern edge, toward Hannathon and Rimmon (Joshua 19:13-14).
ZEBULUN_NORTH = [(35.11, 32.66), (35.10, 32.72), (35.18, 32.80), (35.25, 32.84), (35.35, 32.85), (35.40, 32.78), (35.39, 32.69)]
# Asher's eastern edge, against Zebulun and Naphtali, to the frame's top.
ASHER_EAST = [(35.25, 32.84), (35.30, 32.95), (35.33, 33.10), (35.40, 33.30), (35.48, 33.45), (35.50, 33.65)]
JUDAH_SOUTH = [  # Joshua 15:2-4: the Salt Sea's south bay, Akrabbim, Zin, Kadesh-barnea, the brook of Egypt
    (35.45, 31.00), (35.20, 30.85), (34.80, 30.72), (34.42, 30.65), (34.20, 30.80), (34.02, 31.00), (33.95, 31.16),
]
# East of the Jordan, Joshua 13:15-31.
REUBEN_NORTH = [(35.55, 31.85), (35.65, 31.85), (35.81, 31.80), (35.95, 31.82), (36.05, 31.82)]
ARNON = [(35.58, 31.45), (35.70, 31.46), (35.80, 31.45), (35.95, 31.47), (36.05, 31.48)]
GAD_EAST = [(35.58, 32.70), (35.65, 32.70), (35.63, 32.40), (35.68, 32.20), (35.85, 32.15), (35.95, 32.00), (36.05, 31.95), (36.05, 31.82)]

def R(pts: list) -> list:  # noqa: N802
    """The points in reverse order."""
    return list(reversed(pts))

TRIBES = {   # drawn in this order: Simeon after Judah, since its portion lay within Judah's
    "judah": coast((34.69, 31.92), (33.95, 31.16)) + R(JUDAH_SOUTH)[1:] + DEAD_SEA[6:] + JUDAH_NORTH[:-1],
    "simeon": [(34.45, 31.40), (34.75, 31.42), (35.00, 31.30), (35.00, 31.12), (34.75, 31.02), (34.45, 31.10)],
    "benjamin": JUDAH_NORTH[:7] + R(BENJAMIN_NORTH) + R(jordan((35.55, 31.77), (35.55, 31.92)))[1:-1],
    "dan": JUDAH_NORTH[6:] + coast((34.69, 31.92), (34.80, 32.10))[1:] + R(DAN_EAST)[1:],
    "ephraim": BENJAMIN_NORTH + DAN_EAST[1:] + [(34.80, 32.16)] + EPHRAIM_NORTH[1:]
               + R(jordan((35.55, 31.92), (35.53, 32.10)))[1:-1],
    "manasseh": EPHRAIM_NORTH + jordan((35.53, 32.10), (35.55, 32.42))[1:] + R(MANASSEH_NORTH)[1:]
                + coast((34.93, 32.68), (34.80, 32.16))[1:-1],
    "manasseh-east": [
        (35.68, 32.20), (35.85, 32.15), (35.95, 32.00), (36.05, 31.95), (36.10, 32.05), (36.30, 32.40),
        (36.30, 33.00), (36.05, 33.25), (35.75, 33.20), (35.61, 33.07), (35.62, 32.89), (35.63, 32.86),
        (35.65, 32.80), (35.64, 32.72), (35.65, 32.70), (35.63, 32.40)],
    "issachar": MANASSEH_NORTH[2:] + jordan((35.55, 32.42), (35.58, 32.70))[1:] + R(ISSACHAR_NORTH)[1:-1],
    "zebulun": ZEBULUN_NORTH + [(35.30, 32.64), (35.22, 32.62), (35.18, 32.58)],
    "asher": coast((35.40, 33.65), (34.93, 32.68)) + [(35.11, 32.66)] + ZEBULUN_NORTH[1:4] + ASHER_EAST[1:],
    "naphtali": ASHER_EAST + R(UPPER_JORDAN) + [(35.57, 32.89), (35.53, 32.86), (35.52, 32.80), (35.55, 32.74),
                                                (35.58, 32.70), (35.50, 32.69), (35.39, 32.69), (35.40, 32.78),
                                                (35.35, 32.85)],
    "reuben": REUBEN_NORTH + R(ARNON) + [(35.59, 31.62), (35.55, 31.77)],
    "gad": jordan((35.55, 31.85), (35.58, 32.70)) + GAD_EAST[1:] + R(REUBEN_NORTH)[1:-1],
}

# Where each name sits (lon, lat), and its label.
LABELS = {
    "asher": ((35.17, 33.12), "Asher"), "naphtali": ((35.48, 33.02), "Naphtali"),
    "zebulun": ((35.25, 32.75), "Zebulun"), "issachar": ((35.42, 32.57), "Issachar"),
    "manasseh": ((35.17, 32.37), "Manasseh"), "manasseh-east": ((35.98, 32.62), "Manasseh"),
    "ephraim": ((35.22, 32.03), "Ephraim"), "benjamin": ((35.33, 31.855), "Benjamin"),
    "dan": ((34.89, 31.94), "Dan"), "judah": ((34.98, 31.55), "Judah"), "simeon": ((34.72, 31.22), "Simeon"),
    "reuben": ((35.80, 31.64), "Reuben"), "gad": ((35.76, 32.01), "Gad"),
}

# The tribe pages and what each fills in. Levi has no portion (Joshua 13:14, 21).
PAGES = {
    "reuben": ["reuben"], "simeon": ["simeon"], "levi": [], "judah": ["judah"], "dan": ["dan"],
    "naphtali": ["naphtali"], "gad": ["gad"], "asher": ["asher"], "issachar": ["issachar"],
    "zebulun": ["zebulun"], "benjamin": ["benjamin"], "ephraim": ["ephraim"],
    "manasseh": ["manasseh", "manasseh-east"],
}
LAISH = (35.65, 33.25)      # Dan's later city, Judges 18:27-29
JERUSALEM = (35.235, 31.78)


def xy(p: tuple) -> tuple:
    lon, lat = p
    return round((lon - WEST) * KX * SCALE, 1), round((NORTH - lat) * SCALE, 1)


def path(pts: list, close: bool = True) -> str:
    d = " ".join(("M" if i == 0 else "L") + f"{x},{y}" for i, (x, y) in enumerate(map(xy, pts)))
    return d + (" Z" if close else "")


def label(p: tuple, text: str, size: float, weight: str = "normal", fill: str = INK, anchor: str = "middle",
          italic: bool = False) -> str:
    x, y = xy(p)
    style = ' font-style="italic"' if italic else ""
    return (f'<text x="{x}" y="{y}" font-size="{size}" font-weight="{weight}" fill="{fill}" '
            f'text-anchor="{anchor}" dominant-baseline="middle"{style}>{text}</text>')


def svg(page: str) -> str:
    filled = PAGES[page]
    parts = [
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {WIDTH} {HEIGHT}" width="{WIDTH}" height="{HEIGHT}" '
        f'font-family="Georgia, \'Times New Roman\', serif" role="img">',
        f'<rect width="{WIDTH}" height="{HEIGHT}" fill="{LAND}"/>',
        # the sea: everything west of the coast
        f'<path d="{path(COAST + [(WEST - 0.1, 31.16), (WEST - 0.1, NORTH + 0.1), (35.40, NORTH + 0.1)])}" fill="{SEA}"/>',
    ]
    for slug, pts in TRIBES.items():
        on = slug in filled
        parts.append(f'<path d="{path(pts)}" fill="{FILL if on else TRIBE}" stroke="{EDGE}" '
                     f'stroke-width="0.8" stroke-linejoin="round"/>')
    for slug in filled:   # their edges on top, so a filled portion reads whole
        parts.append(f'<path d="{path(TRIBES[slug])}" fill="none" stroke="{FILL_EDGE}" stroke-width="1.6" '
                     f'stroke-linejoin="round"/>')
    parts += [
        f'<path d="{path(DEAD_SEA)}" fill="{SEA}" stroke="{WATER_INK}" stroke-width="0.6"/>',
        f'<path d="{path(GALILEE)}" fill="{SEA}" stroke="{WATER_INK}" stroke-width="0.6"/>',
        f'<path d="{path(JORDAN, False)}" fill="none" stroke="{WATER_INK}" stroke-width="1.2"/>',
        f'<path d="{path(UPPER_JORDAN[:3], False)}" fill="none" stroke="{WATER_INK}" stroke-width="1.2"/>',
        f'<path d="{path(COAST, False)}" fill="none" stroke="{WATER_INK}" stroke-width="0.8"/>',
    ]
    for slug, (p, text) in LABELS.items():
        on = slug in filled
        parts.append(label(p, text, 12 if on else 9.5, "bold" if on else "normal"))
    jx, jy = xy(JERUSALEM)
    parts.append(f'<circle cx="{jx}" cy="{jy}" r="2.6" fill="{INK}"/>')
    parts.append(label((JERUSALEM[0] - 0.03, JERUSALEM[1] - 0.045), "Jerusalem", 8.5, anchor="end"))
    if page == "dan":
        lx, ly = xy(LAISH)
        parts.append(f'<circle cx="{lx}" cy="{ly}" r="3.4" fill="{FILL}" stroke="{FILL_EDGE}" stroke-width="1.2"/>')
        parts.append(label((LAISH[0] + 0.05, LAISH[1]), "Dan (Laish)", 10, "bold", anchor="start"))
    parts += [
        label((34.35, 32.55), "Mediterranean", 11, fill=WATER_INK, italic=True),
        label((34.35, 32.45), "Sea", 11, fill=WATER_INK, italic=True),
        label((35.48, 31.38), "Dead", 7.5, fill=WATER_INK, italic=True),
        label((35.48, 31.32), "Sea", 7.5, fill=WATER_INK, italic=True),
        label((35.95, 31.15), "Moab", 9, fill=EDGE, italic=True),
        "</svg>",
    ]
    return "\n".join(parts) + "\n"


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    for page in PAGES:
        (OUT / f"{page}.svg").write_text(svg(page), encoding="utf-8")
        print(f"{OUT / (page + '.svg')}")


if __name__ == "__main__":
    main()
