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

# ================================================================ Baleine céleste
def whale():
    S = 384
    x, y = grid(S)
    dx, dy = (x - .5) * 2, (y - .5) * 2
    r, a = np.hypot(dx, dy), np.arctan2(dy, dx)
    rng = np.random.default_rng(271)
    # Eau noire : un miroir de nuit, des ronds, des étoiles qui s'y reflètent, un bord d'écume.
    w = noise(272, S, S, (5, 5), 3)
    edge = .90 + .035 * np.sin(a * 7 + 2 * w) + .02 * np.sin(a * 13 + 1)
    inside = np.clip((edge - r) * 40, 0, 1)
    rings = np.clip(1 - np.abs(((r * 5.5 + .5 * w) % 1) - .5) * 9, 0, 1) * np.clip(r * 1.6, 0, 1) * .55
    foam = np.exp(-((r - edge + .03) / .022) ** 2) + .55 * np.exp(-((r - edge + .10) / .012) ** 2) * (noise(273, S, S, (24, 24), 2) > .45)
    stars = np.zeros((S, S))
    for _ in range(90):
        q, b = math.sqrt(rng.random()) * .84, rng.random() * math.tau
        i, j = int((.5 + q * math.sin(b) / 2) * S), int((.5 + q * math.cos(b) / 2) * S)
        stars[i, j] = 1
        if rng.random() < .3:
            for k in (1, 2, 3):
                stars[i, [j - k, j + k]] = stars[[i - k, i + k], j] = .6 / k
    glint = np.clip(stars + 2 * soft(stars, 1.2), 0, 1)
    light = np.clip(rings * .55 + foam + glint, 0, 1)
    c = ramp(np.clip(light * .85 + .10 * w, 0, 1), 0x060D1C, 0x14304F, 0x4FB7D9, 0xD8F2FF, 0xFFFFFF)
    fx_texture('whale_pool', image(c, np.clip(inside * .90 + foam * .9, 0, 1) * np.clip((1 - r) * 20, 0, 1)))

    def flat(name):
        Model().box((-16, 8, -16), (32, 8, 32), name, light=15, shade=False, faces=('up',)).save(name)
    flat('whale_pool')

    # Son ombre : une vraie silhouette de baleine, l'avant vers le haut de l'image.
    def silhouette(d, n):
        body = curve((.50, .05), (.60, .10), (.61, .30), n=24) + curve((.61, .30), (.60, .62), (.52, .84), n=24)
        d.polygon([(u * n, v * n) for u, v in body + [(1 - u, v) for u, v in body[::-1]]], fill=255)
        for s in (1, -1):
            fin = curve((.58, .28), (.80, .30), (.97, .50), n=20) + curve((.97, .50), (.76, .44), (.58, .42), n=20)
            tail = curve((.505, .82), (.60, .82), (.74, .95), n=16) + curve((.74, .95), (.58, .92), (.50, .90), n=16)
            for p in (fin, tail):
                d.polygon([((u if s > 0 else 1 - u) * n, v * n) for u, v in p], fill=255)
    shape = drawn(256, silhouette)
    sh = np.clip(soft(shape, 5) * .75 + soft(shape, 14) * .35, 0, 1)
    rim = np.clip(soft(shape, 2) - soft(shape, 5), 0, 1) * 1.6
    fx_texture('whale_shadow', image(ramp(np.clip(rim, 0, 1), 0x050B18, 0x2E7FA8), np.clip(sh * .62 + rim * .25, 0, .8)))
    flat('whale_shadow')

    # Cible du plongeon : trois anneaux d'eau, des vagues qui convergent, une queue de baleine au centre.
    def target(d, n):
        c0 = n / 2
        for q, wd in ((.97, 7), (.92, 3), (.60, 4), (.56, 2)):
            d.ellipse((c0 - c0 * q, c0 - c0 * q, c0 + c0 * q, c0 + c0 * q), outline=255, width=wd * n // 768)
        for i in range(24):                                                                     # crêtes tournées vers le centre
            b = math.tau * i / 24
            p = [(c0 + c0 * (.86 - .20 * t) * math.cos(b + .15 * math.sin(t * math.pi)), c0 + c0 * (.86 - .20 * t) * math.sin(b + .15 * math.sin(t * math.pi))) for t in np.linspace(0, 1, 12)]
            d.line(p, fill=255 if i % 2 == 0 else 150, width=(6 if i % 2 == 0 else 4) * n // 768, joint='curve')
        for s in (1, -1):                                                                       # la queue
            p = curve((0, .22), (.05, .02), (.05, -.04), n=12) + curve((.05, -.04), (.20, -.20), (.40, -.16), n=20) + curve((.40, -.16), (.22, -.05), (0, -.10), n=20)
            d.line([(c0 + s * u * c0 * .95, c0 + v * c0 * .95) for u, v in p], fill=255, width=6 * n // 768, joint='curve')
    line = drawn(384, target)
    a_ = np.clip(line + .8 * soft(line, 3) + .7 * soft(line, 9), 0, 1)
    disc = np.clip((.97 - r) * 30, 0, 1) * (.20 + .18 * np.clip(r, 0, 1) ** 2)
    fx_texture('whale_target', image(ramp(np.clip(line + .35 * soft(line, 3), 0, 1), 0x14507A, 0x4FB7D9, 0xFFFFFF), np.clip(a_ + disc, 0, 1)))
    flat('whale_target')

    # Vague : une paroi d'eau, crête d'écume, traits qui montent.
    n = 192
    x, y = grid(n)
    h = 1 - y
    crest = .80 + .07 * np.sin(x * math.tau * 2) + .035 * np.sin(x * math.tau * 5 + 1)
    body = np.clip((crest - h) * 26, 0, 1)
    froth = np.exp(-((h - crest + .02) / .045) ** 2) + .6 * np.exp(-((h - crest + .14) / .03) ** 2) * (noise(275, n, n, (14, 14), 2) > .5)
    lines = np.clip(noise(276, n, n, (26, 5), 2) - .45, 0, 1) * 1.4
    fx_texture('whale_wave', image(ramp(np.clip(h * .55 + lines * .4 + froth, 0, 1), 0x14304F, 0x2F86AD, 0x7FD2EA, 0xFFFFFF), np.clip(body * (.55 + .3 * h) + froth, 0, 1)))
    Model().box((-16, 0, 8), (32, 16, 8), 'whale_wave', rot=(-22, 0, 0, (8, 0, 8)), light=15, shade=False, faces=('north', 'south')).save('whale_wave')

    # Gerbe : une colonne d'eau qui s'évase, en deux plans croisés.
    x, y = grid(128, 256)
    h = 1 - y
    d = np.abs(x - .5) * 2
    width = .30 + .62 * h ** 1.6
    streak = noise(277, 128, 128, (18, 3), 3)
    streak = np.repeat(streak, 2, axis=0)[:256]
    fall = np.clip((width - d) * 7, 0, 1) * np.clip((1 - h) * 2.6, 0, 1) * np.clip(h * 14 + .3, 0, 1)
    k = np.clip((d / width) ** 3 * .8 + streak * .6 + .3 * h, 0, 1)
    fx_texture('whale_jet', image(ramp(k, 0x1F5F88, 0x4FB7D9, 0xBDEBFA, 0xFFFFFF), fall * np.clip(.35 + .75 * streak + .3 * (d / width) ** 2, 0, 1)))
    m = Model()
    for q in (0, 90):
        m.box((-8, -16, 8), (24, 32, 8), 'whale_jet', rot=(0, q - 45, 0, (8, 8, 8)), light=15, shade=False, faces=('north', 'south'))
    m.save('whale_jet')

    def beast(d, cx, cy, u, col, w=0):
        """Baleine de profil qui jaillit vers la droite ; {@code u} : demi-longueur."""
        def P(pts):
            q = -.62
            return [(cx + u * (a * math.cos(q) - b * math.sin(q)), cy + u * (a * math.sin(q) + b * math.cos(q))) for a, b in pts]
        back = curve((1., -.02), (.62, -.36), (.0, -.30), n=24) + curve((.0, -.30), (-.50, -.22), (-.86, .02), n=24)
        under = curve((-.86, .08), (-.45, .22), (.05, .30), n=24) + curve((.05, .30), (.70, .36), (1., -.02), n=24)
        tail = curve((-.84, .02), (-1.02, -.10), (-1.12, -.36), n=12) + curve((-1.12, -.36), (-.98, -.18), (-.98, .06), n=8) + curve((-.98, .06), (-1.10, .16), (-1.30, .16), n=8) + curve((-1.30, .16), (-1.05, .26), (-.84, .08), n=12)
        fin = curve((.34, .16), (.20, .55), (-.22, .74), n=16) + curve((-.22, .74), (-.06, .42), (.06, .18), n=16)
        belly = curve((-.40, .15), (.10, .22), (.94, .04), n=24) + under[::-1][:36]
        if w:
            for part in (back + under, tail, fin):
                pts = P(part)
                d.line(pts + pts[:1], fill=col, width=w, joint='curve')
        else:
            d.polygon(P(tail), fill=fill(0x3E8FBC))
            d.polygon(P(back + under), fill=fill(0x2A628F))
            d.polygon(P(belly), fill=fill(0xD8F2FF))
            for i in range(3):
                d.line(P(curve((-.05 + .12 * i, .21 + .02 * i), (.4, .20 + .035 * i), (.84, .08 + .02 * i), n=12)), fill=fill(0x6FB3D6), width=max(1, int(u * .022)))
            d.polygon(P(fin), fill=fill(0x7FD2EA))
            for a, b, s in ((.30, -.16, .035), (.02, -.14, .028), (-.28, -.08, .03), (-.55, .0, .022), (.14, .0, .02)):
                (q, t), = P([(a, b)])
                d.ellipse((q - u * s, t - u * s, q + u * s, t + u * s), fill=fill(0xFFFFFF))
            (q, t), = P([(.62, -.02)])
            d.ellipse((q - u * .045, t - u * .045, q + u * .045, t + u * .045), fill=fill(0x081522))

    def core_(d, c, r, w, polar):
        beast(d, c + r * .05, c - r * .02, r * .66, 255, w)
        for i, l in enumerate((.60, .42)):
            y0 = c + r * (.58 + .14 * i)
            pts = [(c - r * l + 2 * r * l * t, y0 + r * .035 * math.sin(t * math.tau * 3)) for t in np.linspace(0, 1, 40)]
            d.line(pts, fill=230, width=w, joint='curve')
    circle_textures('sky_whale', WHALE, 7, 3, core_, 27, runes=21, ticks=48)

    def art(img, n, cx=.52, cy=.46, u=.36, full=True):
        d = ImageDraw.Draw(img)
        if full:
            for i, (l, y0) in enumerate(((.40, .80), (.30, .88))):                               # l'eau d'où elle sort
                pts = [(n * (.5 - l + 2 * l * t), n * (y0 + .014 * math.sin(t * math.tau * 3 + i))) for t in np.linspace(0, 1, 50)]
                d.line(pts, fill=fill(0x7FD2EA if i == 0 else 0x3E8FBC), width=int(n * .022), joint='curve')
            for a, b, s in ((.18, .20, .016), (.30, .12, .010), (.86, .66, .012), (.13, .46, .010), (.80, .12, .014)):
                d.polygon([(n * a, n * (b - 2.6 * s)), (n * (a + .6 * s), n * (b - .6 * s)), (n * (a + 2.6 * s), n * b), (n * (a + .6 * s), n * (b + .6 * s)), (n * a, n * (b + 2.6 * s)),
                    (n * (a - .6 * s), n * (b + .6 * s)), (n * (a - 2.6 * s), n * b), (n * (a - .6 * s), n * (b - .6 * s))], fill=fill(0xFFFFFF))
        beast(d, n * cx, n * cy, n * u, None)
        if full:
            for i in range(9):                                                                   # gouttes projetées
                b = math.pi * (1.05 + .11 * i)
                q, t = n * (.34 + .26 * math.cos(b)), n * (.80 + .20 * math.sin(b) * (1 + .3 * (i % 2)))
                d.ellipse((q - n * .012, t - n * .012, q + n * .012, t + n * .012), fill=fill(0xD8F2FF))
    icon('sky_whale', WHALE, art)
    staff('sky_whale', 'tidal_bore', lambda img, k: art(img, 64 * k, .68, .33, .24, False))

if __name__ == '__main__':
    every = dict(cohort=cohort, dawn=dawn, whale=whale)
    for name in sys.argv[1:] or every:
        every[name]()
