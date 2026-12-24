"""Assemble les captures d'un sort en une seule planche, facile à regarder d'un coup.

    python tools/labo/planche.py captures planches [sort ...]

Une planche par sort : une rangée par vue et par heure, les instants de gauche à droite.
"""
import collections
import pathlib
import re
import sys

from PIL import Image, ImageDraw

WIDTH = 480
ROWS = [(h, v) for h in ("jour", "nuit") for v in ("lanceur", "cible", "loin")]


def main(source, dest, wanted):
    shots = collections.defaultdict(lambda: collections.defaultdict(list))
    for f in sorted(pathlib.Path(source).glob("sort_*.png")):
        m = re.fullmatch(r"sort_(.+)_(jour|nuit)_(lanceur|cible|loin)_(\d+)", f.stem)
        if m and (not wanted or m[1] in wanted):
            shots[m[1]][m[2], m[3]].append((int(m[4]), f))
    out = pathlib.Path(dest)
    out.mkdir(parents=True, exist_ok=True)
    for spell, rows in shots.items():
        kept = [r for r in ROWS if r in rows]
        columns = min(18, max(len(v) for v in rows.values()))
        height = WIDTH * 9 // 16
        sheet = Image.new("RGB", (columns * WIDTH, len(kept) * height))
        draw = ImageDraw.Draw(sheet)
        for y, row in enumerate(kept):
            for x, (n, f) in enumerate(sorted(rows[row])[:columns]):
                with Image.open(f) as image:
                    sheet.paste(image.convert("RGB").resize((WIDTH, height)), (x * WIDTH, y * height))
                draw.text((x * WIDTH + 6, y * height + 4), f"{row[0]} {row[1]} {n}", fill="white", stroke_width=2, stroke_fill="black")
        sheet.save(out / f"{spell}.jpg", quality=86)
        print(out / f"{spell}.jpg")


main(sys.argv[1], sys.argv[2], set(sys.argv[3:]))
