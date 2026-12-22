"""Ultimes des raids (docs/FICHES-SORTS.md, n° 27, 28 et 30) : Cohorte de pierre, Aube première, Baleine céleste.

Lancer : python ultimes.py [cohort dawn whale]   (numpy et Pillow). Écrit textures, modèles, cercles, icônes et bâtons. Designs à nous.
"""
import math
import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from atelier import (Model, circle_textures, curve, fx_texture, grid, icon, image, noise, ramp, rgb, shaded, staff)
from lot3 import drawn, fill, soft

COHORT, DAWN, WHALE = 0x8FE8FF, 0xFFE8B8, 0x4FB7D9

def eye(d, c, r, w, k=1.):
    """L'œil gravé de la cohorte : un losange, sa pupille, et trois traits au-dessus."""
    d.line([(c - r * .8 * k, c), (c, c - r * .42 * k), (c + r * .8 * k, c), (c, c + r * .42 * k), (c - r * .8 * k, c)], fill=255, width=w, joint='curve')
    q = r * .17 * k
    d.ellipse((c - q, c - q, c + q, c + q), fill=255)
    for i, l in enumerate((.5, .3)):
        y = c - r * (.62 + .17 * i) * k
        d.line([(c - r * l * k, y), (c + r * l * k, y)], fill=255, width=w)

# ================================================================ Cohorte de pierre
def cohort():
    S = 192
    def cell(d, n):
        e, w = n * .06, n // 52
        d.rectangle((e, e, n - e, n - e), outline=255, width=w)
        d.rectangle((e * 2.1, e * 2.1, n - e * 2.1, n - e * 2.1), outline=140, width=w // 2)
        for x in (e, n - e):                                                                    # coins renforcés
            for y in (e, n - e):
                sx, sy = (1 if x < n / 2 else -1), (1 if y < n / 2 else -1)
                d.line([(x + sx * n * .16, y), (x, y), (x, y + sy * n * .16)], fill=255, width=w * 3)
        eye(d, n / 2, n * .30, int(w * 1.5))
    core = drawn(S, cell)
    x, y = grid(S)
    dust = noise(281, S, S, 10, 4)
    inside = (np.minimum(np.minimum(x, 1 - x), np.minimum(y, 1 - y)) > .06) * (.10 + .22 * dust)
    a = np.clip(core + soft(core, 3) * .8 + soft(core, 10) * .6 + inside, 0, 1)
    fx_texture('cohort_cell', image(ramp(np.clip(core + .3 * soft(core, 3), 0, 1), 0x4AA6C8, 0x8FE8FF, 0xFFFFFF), a))
    Model().box((-16, 8, -16), (32, 8, 32), 'cohort_cell', light=15, shade=False, faces=('up',)).save('cohort_cell')

    def core_(d, c, r, w, polar):
        eye(d, c, r * .98, w)
        for s in (-1, 1):
            d.line([(c + s * r * .45, c + r * .55), (c + s * r * .45, c + r * .84)], fill=255, width=w)
    circle_textures('stone_cohort', COHORT, 12, 3, core_, 28, runes=12, ticks=36)

    def art(img, n, cx=.5, cy=.5, u=.40, full=True):
        d = ImageDraw.Draw(img)
        P = lambda a, b: ((cx + a * u) * n, (cy + b * u) * n)
        def lance(x):
            shaded(img, [P(x - .035, -.62), P(x + .035, -.62), P(x + .035, .92), P(x - .035, .92)], 0xA79F8A, 0x6E6757)
            shaded(img, [P(x - .10, -.60), P(x, -1.02), P(x + .10, -.60)], 0xF6F0DE, 0xB8AF98)
        def slab(x, y, k, dark):
            w, h = .34 * k, .62 * k
            pts = [P(x - w * .8, y - h), P(x + w * .8, y - h), P(x + w, y - h * .8), P(x + w, y + h * .7), P(x, y + h), P(x - w, y + h * .7), P(x - w, y - h * .8)]
            shaded(img, pts, *((0x9A927E, 0x6B6555) if dark else (0xE9E2CF, 0xCFC7B4, 0x99917D)), outline=0x4C4739, width=max(1, int(n * u * .035)))
            for i in range(9):                                                                  # mousse sur l'arête
                q = P(x - w * .85 + w * 1.7 * i / 8, y - h * (.97 - .10 * (i * 7 % 3)))
                r = n * u * .055 * k * (1 + .5 * (i * 5 % 3))
                d.ellipse((q[0] - r, q[1] - r * .8, q[0] + r, q[1] + r), fill=fill(0x5E7A48 if dark else 0x7E9A63))
            g = fill(0x4FA9C4 if dark else 0x9FEDFF)
            lw = max(1, int(n * u * .05 * k))
            d.line([P(x - w * .62, y), P(x, y - h * .26), P(x + w * .62, y), P(x, y + h * .26), P(x - w * .62, y)], fill=g, width=lw, joint='curve')
            r = n * u * .065 * k
            q = P(x, y)
            d.ellipse((q[0] - r, q[1] - r, q[0] + r, q[1] + r), fill=fill(0xFFFFFF) if not dark else g)
        if full:
            for x in (-.62, .62):
                lance(x)
            lance(0)
            for x in (-.56, .56):
                slab(x, .10, .92, True)
        slab(0, .16, 1.12 if full else 1.5, False)
    icon('stone_cohort', COHORT, art)
    staff('stone_cohort', 'raised_rampart', lambda img, k: art(img, 64 * k, .68, .30, .30, False))

if __name__ == '__main__':
    every = dict(cohort=cohort)
    for name in sys.argv[1:] or every:
        every[name]()
