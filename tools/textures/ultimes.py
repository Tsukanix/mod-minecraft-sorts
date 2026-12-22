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

# ================================================================ Aube première
def dawn():
    S = 384
    x, y = grid(S)
    dx, h = (x - .5) * 2, 1 - y                                                                 # h : hauteur au-dessus de l'horizon
    r = np.hypot(dx, h)
    core = np.clip((.60 - r) * 26, 0, 1)
    rim = np.exp(-((r - .60) / .022) ** 2)
    band = np.clip(1 - np.abs(r - .72) / .012, 0, 1) * .5 + np.clip(1 - np.abs(r - .80) / .008, 0, 1) * .3
    halo = np.exp(-((r - .58).clip(0) / .15) ** 2) * (r > .55)
    foot = np.clip(h * 14, 0, 1)
    t = np.clip(r / .60, 0, 1)
    col = ramp(np.clip(t ** 1.6 * .78 + .22 * (r > .6) * np.clip((r - .6) / .25, 0, 1), 0, 1), 0xFFFBEF, 0xFFF0CB, 0xFFDFA0, 0xFFB7A8)
    a = np.clip(core * .93 + rim * .5 + halo * .55 + band, 0, 1) * foot * np.clip((1 - r) * 8, 0, 1)
    fx_texture('dawn_disc', image(col, a))
    Model().box((-16, -16, 8), (32, 32, 8), 'dawn_disc', light=15, shade=False, faces=('north', 'south')).save('dawn_disc')
    x, y = grid(64, 256)
    d = np.abs(x - .5) * 2 / (.35 + .65 * (1 - y))                                              # le rayon s'élargit en montant
    a = np.exp(-(d / .5) ** 2) * np.clip((1 - d) * 3, 0, 1) * np.clip(y * 1.25, 0, 1) ** 1.3 * .62
    fx_texture('dawn_ray', image(ramp(np.clip(1 - y + .2 * d, 0, 1), 0xFFF3D2, 0xFFE0A8, 0xFFB7A8), a))
    Model().box((-16, -16, 8), (32, 32, 8), 'dawn_ray', light=15, shade=False, faces=('north', 'south')).save('dawn_ray')
    x, y = grid(256, 32)
    k = np.exp(-(np.abs(y - .5) / .10) ** 2) + .5 * np.exp(-(np.abs(y - .5) / .28) ** 2)
    fx_texture('dawn_line', image(ramp(np.clip(k, 0, 1), 0xFF9E90, 0xFFD69A, 0xFFFFF4), np.clip(k, 0, 1) * np.sin(np.pi * x) ** .6))
    Model().box((-16, 5, 8), (32, 11, 8), 'dawn_line', light=15, shade=False, faces=('north', 'south')).save('dawn_line')
    # Bord de la zone : un trait, de petits demi-soleils tournés vers le dedans (v bas).
    def edge(d, n):
        w = n // 70
        d.line([(0, n * .80), (n, n * .80)], fill=255, width=w * 2)
        d.line([(0, n * .87), (n, n * .87)], fill=150, width=w)
        for c in (.25, .75):
            for q in (.10, .15):
                d.arc((n * (c - q), n * (.80 - q), n * (c + q), n * (.80 + q)), 180, 360, fill=255, width=w)
            for i in range(1, 6):
                a = math.pi * i / 6
                d.line([(n * (c - .19 * math.cos(a)), n * (.80 - .19 * math.sin(a))), (n * (c - .29 * math.cos(a)), n * (.80 - .29 * math.sin(a)))], fill=230, width=w)
    line = drawn(192, edge)
    a = np.clip(line + soft(line, 3) * .8 + soft(line, 9) * .7, 0, 1)
    fx_texture('dawn_edge', image(ramp(np.clip(line + .3 * soft(line, 3), 0, 1), 0xFFB07E, 0xFFE8B8, 0xFFFFFF), a))
    Model().box((-16, 8, -16), (32, 8, 32), 'dawn_edge', light=15, shade=False, faces=('up',)).save('dawn_edge')

    def bloom(kind):
        n = 512
        img = Image.new('RGBA', (n, n))
        d = ImageDraw.Draw(img)
        green, pale = fill(0x5FAF6B), fill(0xA9DE9A)
        if kind == 'grass':
            for i, (x0, lean, l) in enumerate(((.30, -.13, .55), (.38, -.05, .80), (.47, .02, .62), (.55, .07, .90), (.63, .12, .66), (.70, .20, .48))):
                p = curve((x0, 1), (x0 + lean * .3, 1 - l * .55), (x0 + lean, 1 - l), n=16)
                for j in range(len(p) - 1):
                    w = int(n * .030 * (1 - j / len(p)) + 3)
                    c = tuple(int(u + (v - u) * j / len(p)) for u, v in zip(rgb(0x4E9E62), rgb(0xFFF2B0))) + (255,)
                    d.line([(p[j][0] * n, p[j][1] * n), (p[j + 1][0] * n, p[j + 1][1] * n)], fill=c, width=w)
        else:
            stem = curve((.5, 1), (.47, .72), (.5, .42), n=20)
            d.line([(u * n, v * n) for u, v in stem], fill=green, width=n // 30, joint='curve')
            for s in (-1, 1):
                d.polygon([(n * .49, n * .82), (n * (.49 + s * .17), n * .66), (n * (.49 + s * .06), n * .80)], fill=pale)
            c = (n * .5, n * .33)
            out, mid, heart, count = dict(gold=(0xF2B85C, 0xFFE8B8, 0xFFFFFF, 7), pink=(0xE98A86, 0xFFC4B8, 0xFFF3D2, 5), white=(0xE8D9C4, 0xFFFFFF, 0xFFD27A, 9))[kind]
            for ring, (l, w, co) in enumerate(((.27, .085, out), (.21, .070, mid))):
                for i in range(count):
                    a = math.tau * (i + .5 * ring) / count - math.pi / 2
                    t, m = (math.cos(a), math.sin(a)), (-math.sin(a), math.cos(a))
                    side = [(f, math.sin(math.pi * f ** .7)) for f in np.linspace(0, 1, 12)]
                    d.polygon([(c[0] + (t[0] * f * l + m[0] * q * w * s) * n, c[1] + (t[1] * f * l + m[1] * q * w * s) * n) for s, run in ((1, side), (-1, side[::-1])) for f, q in run], fill=fill(co))
            q = n * .062
            d.ellipse((c[0] - q, c[1] - q, c[0] + q, c[1] + q), fill=fill(heart))
        name = f'dawn_{kind}'
        fx_texture(name, img.resize((96, 96), Image.LANCZOS))
    for kind in ('gold', 'pink', 'white', 'grass'):
        bloom(kind)
    rng = np.random.default_rng(301)
    for name, kinds in (('a', ('gold', 'grass', 'white', 'grass', 'gold', 'grass')), ('b', ('pink', 'grass', 'pink', 'white', 'grass', 'grass')), ('c', ('white', 'grass', 'gold', 'grass', 'pink', 'grass'))):
        m = Model()                                                                             # un parterre de 3 blocs : trois fleurs, trois touffes
        for i, kind in enumerate(kinds):
            a = math.tau * i / 6 + rng.uniform(-.3, .3)
            r, h = (rng.uniform(9, 15) if i else 2), rng.uniform(12, 18) * (.8 if kind == 'grass' else 1)
            cx, cz, w = 8 + r * math.cos(a), 8 + r * math.sin(a), h / 2
            t = rng.uniform(0, 90)
            for q in (t, t + 90):
                m.box((cx - w, 0, cz), (cx + w, h, cz), f'dawn_{kind}', rot=(0, q - 90, 0, (cx, 0, cz)), light=13, shade=False, faces=('north', 'south'))
        m.save(f'dawn_bed_{name}')
    # Le voile de nuit autour de la zone, puis le même à l'aube : bandes de ciel qui s'effacent vers le haut.
    S = 256
    x, y = grid(S)
    h = 1 - y
    cloud = noise(302, S, S, (3, 9), 4)
    stars = np.zeros((S, S))
    for _ in range(46):
        sx, sy = rng.integers(3, S - 3), rng.integers(int(S * .12), int(S * .86))
        stars[sy, sx] = 1
        if rng.random() < .3:
            for k in (1, 2):
                stars[sy, [sx - k, sx + k]] = stars[[sy - k, sy + k], sx] = .55 / k
    glow = np.clip(stars + soft(stars, 1.2) * 2.2, 0, 1)
    fade = np.clip(h * 9, 0, 1) * np.clip((1 - h) * 1.35, 0, 1) ** .8
    night = ramp(np.clip(h * 1.1 + .25 * (cloud - .5), 0, 1), 0x2A2550, 0x161C44, 0x0C1230)
    fx_texture('dawn_night', image(night + (rgb(0xF4F0FF) - night) * glow[..., None], np.clip(fade * (.74 + .3 * (cloud - .5)) + glow * fade, 0, 1)))
    sky, veil = ramp(np.clip(h * 1.2 + .3 * (cloud - .5), 0, 1), 0xFFF0C8, 0xFFD0A0, 0xFFB7A8, 0xC9A6D8), np.clip(fade * (.50 + .45 * (cloud - .5)), 0, 1)
    fx_texture('dawn_sky', image(sky, veil))
    fx_texture('dawn_sky_side', image(sky, veil * np.clip(1 - x, 0, 1) ** 1.3))                 # s'efface vers u = 1, du côté du soleil
    for name, u, v in (('a', 0, 16), ('b', 16, 0)):
        Model().box((-16, -16, 8), (32, 32, 8), 'dawn_sky_side', light=15, shade=False, faces=('north', 'south'), south=('dawn_sky_side', (u, 0, v, 16)), north=('dawn_sky_side', (v, 0, u, 16))).save(f'dawn_sky_{name}')
    for name in ('dawn_night', 'dawn_sky'):
        Model().box((-16, -16, 8), (32, 32, 8), name, light=15, shade=False, faces=('north', 'south')).save(name)
    # Oiseau de lumière : un corps effilé, une queue fourchue, deux ailes ; deux battements.
    n = 384
    img = Image.new('RGBA', (n, n))
    d = ImageDraw.Draw(img)
    for i in range(6):                                                                          # aile : l'épaule en bas à gauche, six plumes
        a = math.radians(8 + i * 14)
        l = n * (.95 - .10 * i)
        w = n * .10
        t, m_ = (math.cos(a), -math.sin(a)), (math.sin(a), math.cos(a))
        o = (n * .02, n * .92)
        c = ramp(np.array([[i / 5]]), 0xFFFFFF, 0xFFE8B8, 0xFFC9BC)[0, 0]
        d.polygon([o, (o[0] + t[0] * l * .6 - m_[0] * w * .5, o[1] + t[1] * l * .6 - m_[1] * w * .5), (o[0] + t[0] * l, o[1] + t[1] * l), (o[0] + t[0] * l * .6 + m_[0] * w * .5, o[1] + t[1] * l * .6 + m_[1] * w * .5)],
            fill=tuple(int(v) for v in c) + (245,))
    fx_texture('dawn_wing', img.resize((96, 96), Image.LANCZOS))
    x, y = grid(16)
    fx_texture('dawn_feather', image(ramp(y, 0xFFFFFF, 0xFFF0CB)))
    for name, flap in (('a', 34), ('b', -26)):
        m, kw = Model(), dict(light=15, shade=False)
        m.box((7, 7, 2), (9, 9, 11), 'dawn_feather', **kw)
        m.box((7.3, 7.6, -1), (8.7, 9.2, 2.5), 'dawn_feather', **kw)                             # tête
        m.box((7.8, 8.0, -2.6), (8.2, 8.4, -1), 'dawn_feather', **kw)
        for s in (-1, 1):
            m.box((8 + s * .3 - .5, 7.8, 10.5), (8 + s * .3 + .5, 8.1, 17), 'dawn_feather', rot=(0, s * 14, 0, (8, 8, 11)), **kw)
            uv = (0, 0, 16, 16) if s > 0 else (16, 0, 0, 16)
            m.box((8, 8.2, 0), (8 + s * 13, 8.2, 11), 'dawn_wing', rot=(0, 0, s * flap, (8, 8.2, 6)), faces=('up', 'down'), up=('dawn_wing', uv), down=('dawn_wing', (uv[0], 16, uv[2], 0)), **kw)
        m.save(f'dawn_bird_{name}')

    def core_(d, c, r, w, polar):
        b = c + r * .30
        for q in (.42, .50):
            d.arc((c - r * q, b - r * q, c + r * q, b + r * q), 180, 360, fill=255, width=w)
        for i in range(1, 8):
            a = math.pi + math.pi * i / 8
            l = 1.02 if i % 2 == 0 else .86
            d.line([(c + r * .58 * math.cos(a), b + r * .58 * math.sin(a)), (c + r * l * math.cos(a), b + r * l * math.sin(a))], fill=255, width=w)
        d.line([(c - r * .93, b), (c + r * .93, b)], fill=255, width=w)
        for i, l in enumerate((.62, .36)):
            y0 = b + r * .18 * (i + 1)
            d.line([(c - r * l, y0), (c + r * l, y0)], fill=230, width=w)
    circle_textures('first_dawn', DAWN, 9, 2, core_, 30, runes=18, ticks=54)

    def art(img, n, cx=.5, cy=.66, u=.36, full=True):
        d = ImageDraw.Draw(img)
        cx, cy, u = cx * n, cy * n, u * n
        for i in range(9 if full else 7):                                                       # rayons larges
            m = 8 if full else 6
            a = math.pi + math.pi * i / m
            l, w = (1.50 if i % 2 == 0 else 1.20), .085
            t, q = (math.cos(a), math.sin(a)), (-math.sin(a), math.cos(a))
            d.polygon([(cx + t[0] * u * .74 - q[0] * u * w * .5, cy + t[1] * u * .74 - q[1] * u * w * .5), (cx + t[0] * u * l - q[0] * u * w * 1.5, cy + t[1] * u * l - q[1] * u * w * 1.5),
                (cx + t[0] * u * l + q[0] * u * w * 1.5, cy + t[1] * u * l + q[1] * u * w * 1.5), (cx + t[0] * u * .74 + q[0] * u * w * .5, cy + t[1] * u * .74 + q[1] * u * w * .5)], fill=fill(0xFFB7A8 if i % 2 else 0xFFDFA0))
        for r, c in ((.68, 0xFFB7A8), (.60, 0xFFDFA0), (.48, 0xFFF0CB), (.32, 0xFFFFFF)):
            d.pieslice((cx - u * r, cy - u * r, cx + u * r, cy + u * r), 180, 360, fill=fill(c))
        d.rounded_rectangle((cx - u * 1.2, cy - u * .02, cx + u * 1.2, cy + u * .07), u * .04, fill=fill(0xFFF8E4))
        if full:
            for i, l in enumerate((.86, .52)):
                y0 = cy + u * (.20 + .15 * i)
                d.rounded_rectangle((cx - u * l, y0, cx + u * l, y0 + u * .055), u * .03, fill=fill(0xE98A86))
            for bx, by, k in ((-.72, -.98, 1.), (.62, -1.16, .8)):                               # deux oiseaux
                x0, y0 = cx + bx * u, cy + by * u
                for s in (-1, 1):
                    p = curve((x0, y0), (x0 + s * u * .13 * k, y0 - u * .10 * k), (x0 + s * u * .30 * k, y0 - u * .01 * k), n=12)
                    d.line(p, fill=fill(0xFFFFFF), width=int(u * .055 * k), joint='curve')
    icon('first_dawn', DAWN, art)
    staff('first_dawn', 'bloom', lambda img, k: art(img, 64 * k, .66, .40, .20, False))

if __name__ == '__main__':
    every = dict(cohort=cohort, dawn=dawn)
    for name in sys.argv[1:] or every:
        every[name]()
