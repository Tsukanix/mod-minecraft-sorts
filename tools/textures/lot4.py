"""Quatrième lot, tier 2 (docs/FICHES-SORTS.md) : Moulin à runes, Doubles d'encre, Pluie claire, Deux-Portes.

Lancer : python lot4.py   (numpy et Pillow). Écrit textures, modèles, cercles, icônes et bâtons. Designs à nous.
"""
import math
import random
import numpy as np
from PIL import Image, ImageDraw
from atelier import (Model, circle_textures, curve, fx_texture, grid, icon, image, noise, ramp, shaded, staff, write)
from lot3 import drawn, fill, soft

MILL, INK, RAIN, GATE = 0xFF7A1A, 0x6B4BD8, 0x7FB4D9, 0xFFD98A
FLAT = dict(light=15, shade=False)

def animated(name, frames, time=1):
    """Images empilées, lues l'une après l'autre par le jeu."""
    w, h = frames[0].size
    sheet = Image.new('RGBA', (w, h * len(frames)))
    for i, f in enumerate(frames):
        sheet.paste(f, (0, h * i))
    fx_texture(name, sheet)
    write(f'textures/item/fx/{name}.png.mcmeta', dict(animation=dict(frametime=time)))

def disc(d, x, y, r, col):
    d.ellipse((x - r, y - r, x + r, y + r), fill=col)

# ================================================================ Moulin à runes
def mill():
    x, y = grid(32)
    n = noise(201, 32, 32, 6, 3)
    fx_texture('mill_bronze', image(ramp(np.clip(.25 + .5 * n + .35 * np.exp(-((x - .3) / .12) ** 2), 0, 1), 0x5A3516, 0xB5793A, 0xF0C07A)))
    fx_texture('mill_dark', image(ramp(n, 0x2A1A10, 0x4A3020, 0x6B4A2E)))
    S = 128
    def runes(d, k):
        rng = random.Random(12)
        for i in range(4):
            c = (i + .5) * k / 4
            pts = [(c + rng.choice((-1, 0, 1)) * k * .07, k * (.22 + .14 * j)) for j in range(5)]
            d.line(pts, fill=255, width=k // 40, joint='curve')
            d.line([(c - k * .07, k * .5), (c + k * .07, k * (.36 + .28 * rng.random()))], fill=255, width=k // 40)
        d.line([(0, k * .08), (k, k * .08)], fill=255, width=k // 30)
        d.line([(0, k * .92), (k, k * .92)], fill=255, width=k // 30)
    c = drawn(S, runes)
    a = np.clip(c + soft(c, 4) * .9 + soft(c, 10) * .7, 0, 1)
    fx_texture('mill_runes', image(ramp(np.clip(c + .3 * soft(c, 4), 0, 1), 0xFF5A10, 0xFF9A3A, 0xFFF0CF), a))
    m = Model()
    for i in range(6):                                                                          # six tubes, la bouche vers +z
        t = math.tau * i / 6
        cx, cy = 8 + 4.6 * math.cos(t), 8 + 4.6 * math.sin(t)
        m.box((cx - 1.5, cy - 1.5, -6), (cx + 1.5, cy + 1.5, 26), 'mill_bronze', (0, 0, 3, 16), rot=(0, 0, math.degrees(t), (cx, cy, 8)))
        m.box((cx - 1.0, cy - 1.0, 26), (cx + 1.0, cy + 1.0, 26.6), 'mill_dark', rot=(0, 0, math.degrees(t), (cx, cy, 8)))
        m.box((cx - 2, cy - 2, 22), (cx + 2, cy + 2, 24), 'mill_dark', rot=(0, 0, math.degrees(t), (cx, cy, 8)))
    m.box((5.6, 5.6, -8), (10.4, 10.4, 22), 'mill_dark')
    for z0, r in ((-7, 9.0), (6, 8.2)):                                                          # deux bagues de runes
        for i in range(8):
            w = r * math.tan(math.pi / 8)
            m.box((8 - w, 8 + r, z0), (8 + w, 8 + r + .1, z0 + 6), 'mill_runes', ((i % 4) * 4, 0, (i % 4) * 4 + 4, 16), rot=(0, 0, 45 * i, (8, 8, 8)), faces=('up', 'down'), **FLAT)
            m.box((8 - w, 8 + r - 1, z0 + .6), (8 + w, 8 + r - .1, z0 + 5.4), 'mill_dark', rot=(0, 0, 45 * i, (8, 8, 8)))
    m.save('rune_mill')
    x, y = grid(32, 128)                                                                        # le trait : pointe pâle en bas de l'image, queue orange
    c = np.exp(-((x - .5) / (.06 + .10 * y)) ** 2) * np.clip(y * 1.3, 0, 1) ** 1.5 * np.clip((1 - y) * 14, 0, 1)
    fx_texture('mill_bolt', image(ramp(np.clip(c * y * 1.2, 0, 1), 0xFF5A10, 0xFF9A3A, 0xFFD9A0, 0xFFFFFF), np.clip(c * 1.3, 0, 1)))
    m = Model()
    for turn in (0, 90):
        m.box((3, 8, -16), (13, 8, 32), 'mill_bolt', rot=(0, 0, turn, (8, 8, 8)), faces=('up', 'down'), up=('mill_bolt', (0, 0, 16, 16)), down=('mill_bolt', (0, 16, 16, 0)), **FLAT)
    m.save('mill_bolt')

    def core(d, c, r, w, polar):
        for i in range(6):
            q = polar(c, r * .62, math.tau * i / 6)
            for k in (.24, .13):
                d.ellipse((q[0] - r * k, q[1] - r * k, q[0] + r * k, q[1] + r * k), outline=255, width=w)
        d.ellipse((c - r * .28, c - r * .28, c + r * .28, c + r * .28), outline=255, width=int(w * 1.4))
    circle_textures('rune_mill', MILL, 6, 1, core, 51, runes=24, ticks=24)
    def art(img, n, cx=.46, cy=.54, u=.30, bolts=True):
        d = ImageDraw.Draw(img)
        cx, cy, u = cx * n, cy * n, u * n
        if bolts:
            for a, l in ((-.52, 1.75), (-.78, 1.95), (-1.05, 1.72)):                             # trois traits partent vers le haut à droite
                p, q = (cx + 1.0 * u * math.cos(a), cy + 1.0 * u * math.sin(a)), (cx + l * u * math.cos(a), cy + l * u * math.sin(a))
                d.line([p, q], fill=fill(0xFF7A1A), width=int(u * .16))
                d.line([p, q], fill=fill(0xFFF0CF), width=int(u * .07))
        disc(d, cx, cy, u * 1.12, fill(0x3A2212))
        disc(d, cx, cy, u * 1.04, fill(0xB5793A))
        disc(d, cx, cy, u * .92, fill(0x5A3516))
        for i in range(6):
            a = math.tau * i / 6 + .26
            q = (cx + u * .60 * math.cos(a), cy + u * .60 * math.sin(a))
            disc(d, *q, u * .29, fill(0x2A1A10))
            disc(d, q[0] - u * .02, q[1] - u * .02, u * .255, fill(0xE0A860))
            disc(d, *q, u * .165, fill(0x2A1408))
            disc(d, *q, u * .10, fill(0xFF7A1A if i % 2 else 0xFFD9A0))
        disc(d, cx, cy, u * .22, fill(0xF0C07A))
        disc(d, cx, cy, u * .12, fill(0xFF7A1A))
    icon('rune_mill', MILL, art)
    staff('rune_mill', 'watchers', lambda img, k: art(img, 64 * k, .66, .32, .21, False))

# ================================================================ Doubles d'encre
def ink():
    S = 256
    x, y = grid(S)
    X, Y = x - .5, y - .5
    r, a = np.hypot(X, Y) * 2, np.arctan2(Y, X)
    edge = .62 + .10 * np.sin(3 * a + 1) + .07 * np.sin(5 * a + 2.1) + .05 * np.sin(9 * a)
    body = np.clip((edge - r) * 16, 0, 1)
    drops = np.zeros((S, S))
    rng = random.Random(7)
    for i in range(16):
        t, q, s = rng.uniform(0, math.tau), rng.uniform(.74, .95), rng.uniform(.02, .055)
        drops = np.maximum(drops, np.clip((s - np.hypot(X * 2 - q * math.cos(t), Y * 2 - q * math.sin(t))) * 60, 0, 1))
    mask = np.maximum(body, drops)
    rim = np.clip(1 - np.abs(edge - r - .04) / .05, 0, 1) * body
    swirl = np.clip(noise(212, S, S, 5, 4) * 1.6 - .5, 0, 1)
    fx_texture('ink_pool', image(ramp(np.clip(.15 + .35 * swirl + .8 * rim, 0, 1), 0x0B0912, 0x1F1838, 0x6B4BD8, 0xC9B8FF), mask * .96))
    Model().box((-16, 8, -16), (32, 8, 32), 'ink_pool', faces=('up',), **FLAT).save('ink_pool')
    def person(d, cx, cy, u, col, lean=0.):
        P = lambda a, b: (cx + (a + lean * -b) * u, cy + b * u)
        q = P(0, -.62)
        disc(d, *q, u * .21, col)
        d.polygon([P(-.30, -.34), P(.30, -.34), P(.22, .22), P(.38, .92), P(-.38, .92), P(-.22, .22)], fill=col)
        for s in (-1, 1):
            d.line([P(s * .24, -.26), P(s * .44, .22)], fill=col, width=int(u * .17))
            disc(d, *P(s * .44, .22), u * .085, col)
    def core(d, c, r, w, polar):
        for s in (-1, 1):
            person(d, c + s * r * .42, c, r * .62, 255)
        d.line([(c, c - r * .8), (c, c + r * .8)], fill=255, width=w)
    circle_textures('ink_doubles', INK, 7, 2, core, 52, runes=16, ticks=44)
    def art(img, n, cx=.5, cy=.50, u=.40):
        d = ImageDraw.Draw(img)
        cx, cy, u = cx * n, cy * n, u * n
        d.ellipse((cx - u * 1.1, cy + u * .62, cx + u * 1.1, cy + u * 1.08), fill=fill(0x0B0912))
        d.ellipse((cx - u * .95, cy + u * .68, cx + u * .95, cy + u * .98), fill=fill(0x2A1F52))
        for s in (-1, 1):
            person(d, cx + s * u * .60, cy + u * .02, u * .86, fill(0x7A5AF0))
            person(d, cx + s * u * .60, cy + u * .02, u * .78, fill(0x15121F))
            for q in (-.03, .10):                                                                 # yeux violets
                disc(d, cx + s * u * .60 + (q - .035) * u, cy - u * .47, u * .035, fill(0xD9CCFF))
        person(d, cx, cy + u * .10, u * 1.0, fill(0x15121F))
        person(d, cx, cy + u * .10, u * .90, fill(0xC9B8FF))
        person(d, cx + u * .03, cy + u * .13, u * .80, fill(0x8C6BFF))
    icon('ink_doubles', INK, art)
    def head(img, k):
        d = ImageDraw.Draw(img)
        n = 64 * k
        for a, b, r, c in ((.66, .32, .20, 0x6B4BD8), (.66, .32, .175, 0x15121F), (.60, .26, .06, 0x8C6BFF), (.72, .39, .035, 0x6B4BD8)):
            disc(d, a * n, b * n, r * n, fill(c))
        for a, b, r in ((.84, .16, .05), (.90, .30, .032), (.52, .12, .035)):
            disc(d, a * n, b * n, r * n, fill(0x15121F))
            disc(d, (a - .01) * n, (b - .01) * n, r * n * .5, fill(0x6B4BD8))
        d.polygon([(.66 * n, .60 * n), (.61 * n, .46 * n), (.71 * n, .46 * n)], fill=fill(0x15121F))
    staff('ink_doubles', 'void_maw', head)

# ================================================================ Pluie claire
def rain():
    S = 64
    x, y = grid(S)
    n = noise(221, S, S, 5, 4)
    fx_texture('rain_puff', image(ramp(np.clip(.35 + .7 * n, 0, 1), 0xD2E2EE, 0xE8F1F7, 0xFFFFFF), np.full((S, S), .93)))
    fx_texture('rain_belly', image(ramp(n, 0x5E97C4, 0x7FB4D9, 0xB9D8EC), np.full((S, S), .93)))
    fx_texture('rain_side', image(ramp(np.clip(1.05 - .75 * y + .3 * (n - .5), 0, 1), 0x9CC4DF, 0xD2E2EE, 0xF4F9FC), np.full((S, S), .93)))
    rng = random.Random(3)
    m = Model()
    for i in range(18):                                                                         # un nuage de pavés arrondis, le plus haut au milieu
        a, q = rng.uniform(0, math.tau), 13 * math.sqrt(rng.random())
        w, h, l = rng.uniform(4, 7), rng.uniform(5, 9), rng.uniform(4, 7)
        cx, cz = 8 + q * math.cos(a), 8 + q * math.sin(a)
        h *= 1.35 - q / 15
        m.box((cx - w, 7 + rng.uniform(-.6, .6), cz - l), (cx + w, 8 + h, cz + l), 'rain_puff', down=('rain_belly', (0, 0, 16, 16)), north=('rain_side', (0, 0, 16, 16)), south=('rain_side', (0, 0, 16, 16)), light=15, shade=False)
    m.save('rain_cloud')
    # La pluie : de longs traits qui défilent ; huit images, la texture se répète en hauteur.
    W, F = 128, 8
    rng = random.Random(4)
    base = Image.new('L', (W * 2, W * 4))
    d = ImageDraw.Draw(base)
    for i in range(90):
        a, b, l, v = rng.randrange(W * 2), rng.randrange(W * 4), rng.randrange(40, 95), rng.randrange(110, 255)
        for k in (0, -W * 4):
            d.line([(a, b + k), (a, b + k + l)], fill=v, width=2)
    base = np.asarray(base.resize((W, W), Image.LANCZOS), float) / 255
    animated('rain_sheet', [image(ramp(np.roll(base, i * W // F, 0), 0x7FC4F0, 0xA9E1FF, 0xF2FBFF), np.clip(np.roll(base, i * W // F, 0) * 1.1, 0, .8)) for i in range(F)])
    m = Model()
    for q in (-14, 0, 14):
        w = math.sqrt(23.5 ** 2 - q * q)
        for turn in (0, 90):
            m.box((8 - w, -16, 8 + q), (8 + w, 32, 8 + q), 'rain_sheet', (8 - w / 3, 0, 8 + w / 3, 16), rot=(0, turn + 12, 0, (8, 8, 8)), faces=('north', 'south'), **FLAT)
    m.save('rain_sheet')
    W, F = 256, 12                                                                              # ronds dans l'eau
    x, y = grid(W)
    X, Y = (x - .5) * 2, (y - .5) * 2
    rad = np.hypot(X, Y)
    rng = random.Random(5)
    drops = [(.92 * math.sqrt(rng.random()), rng.uniform(0, math.tau), rng.random(), rng.uniform(.09, .17)) for _ in range(46)]
    frames = []
    for i in range(F):
        a = .16 * np.clip((1 - rad) * 14, 0, 1)
        for q, t, ph, size in drops:
            u = (i / F + ph) % 1
            r = np.hypot(X - q * math.cos(t), Y - q * math.sin(t))
            a = np.maximum(a, (1 - u) * np.exp(-((r - size * u) / .009) ** 2))
        a = np.maximum(a * (rad < 1), .5 * np.exp(-((rad - .985) / .01) ** 2))
        frames.append(image(ramp(np.clip(a, 0, 1), 0x4F92C4, 0xA9E1FF, 0xFFFFFF), a * .85))
    animated('rain_ripples', frames, 2)
    Model().box((-16, 8, -16), (32, 8, 32), 'rain_ripples', faces=('up',), **FLAT).save('rain_ripples')
    S = 256
    x, y = grid(S)
    r = np.hypot((x - .5) * 2, (1 - y) * 2 * .5 * 2 / 2 * 1.0)
    r = np.hypot((x - .5) * 2, (1 - y))
    t = np.clip((.96 - r) / .20, 0, 1)
    col = ramp(t, 0xFF8FA0, 0xFFC48A, 0xFFF1A0, 0xA8F0B8, 0x9AD4FF, 0xC4A8FF)
    a = np.clip(np.minimum(t, 1 - t) * 7, 0, 1) * .55 * np.clip((1 - y) * 3.5, 0, 1)
    fx_texture('rain_bow', image(col, a))
    Model().box((-16, 4, 8), (32, 28, 8), 'rain_bow', faces=('north', 'south'), **FLAT).save('rain_bow')

    def drop(cx, cy, u):
        return [(cx + u * .62 * math.sin(math.tau * f) * math.sin(math.pi * f) ** .9, cy - u * .95 * math.cos(math.tau * f) + (0 if .25 < f < .75 else -u * .25 * math.cos(math.tau * f))) for f in np.linspace(0, 1, 40)]
    def core(d, c, r, w, polar):
        p = drop(c, c + r * .05, r * .55)
        d.line(p + p[:1], fill=255, width=int(w * 1.4), joint='curve')
        for i in range(8):
            a = math.tau * i / 8
            d.line([polar(c, r * .74, a), polar(c, r * .92, a)], fill=255, width=w)
    circle_textures('clear_rain', RAIN, 8, 3, core, 53, runes=20, ticks=56)
    def art(img, n, cx=.5, cy=.5, u=.40, bow=True):
        d = ImageDraw.Draw(img)
        cx, cy, u = cx * n, cy * n, u * n
        if bow:
            for i, c in enumerate((0xFF8FA0, 0xFFC48A, 0xFFF1A0, 0xA8F0B8, 0x9AD4FF)):
                r = u * (1.12 - .10 * i)
                d.arc((cx - r, cy - r, cx + r, cy + r), 180, 360, fill=fill(c), width=int(u * .11))
        for a, b, l in ((-.55, .34, .34), (-.18, .52, .38), (.20, .36, .34), (.56, .50, .34)):
            d.line([(cx + a * u, cy + b * u), (cx + (a - .08) * u, cy + (b + l) * u)], fill=fill(0x3F92D0), width=int(u * .13))
            d.line([(cx + a * u, cy + b * u), (cx + (a - .08) * u, cy + (b + l) * u)], fill=fill(0xD5F2FF), width=int(u * .06))
        blobs = ((-.52, .02, .34), (-.10, -.18, .46), (.38, -.06, .38), (.68, .08, .26), (-.80, .10, .22), (0, .10, .36))
        for grow, dy, c in ((.05, .03, 0x3A6E9A), (0, .02, 0x7FB4D9), (-.03, -.05, 0xE8F1F7), (-.13, -.12, 0xFFFFFF)):
            for a, b, r in blobs:
                if r + grow > .08:
                    disc(d, cx + a * u, cy + (b + dy) * u, (r + grow) * u, fill(c))
    icon('clear_rain', RAIN, art)
    staff('clear_rain', 'rime', lambda img, k: art(img, 64 * k, .66, .28, .24, False))

# ================================================================ Deux-Portes
def star(cx, cy, r, inner=.22, turn=-math.pi / 2, n=4):
    return [(cx + r * (1 if i % 2 == 0 else inner) * math.cos(math.pi * i / n + turn), cy + r * (1 if i % 2 == 0 else inner) * math.sin(math.pi * i / n + turn)) for i in range(2 * n)]

def gates():
    S = 256
    x, y = grid(S)
    r = np.hypot(x - .5, y - .5) * 2
    for name, deep, main in (('gate_gold', 0xC98A2E, 0xFFD98A), ('gate_blue', 0x2F5FC8, 0x6FA8FF)):
        def ring(d, n):
            c = n / 2
            for q, w in ((.475, 70), (.415, 150)):
                d.ellipse((c - q * n, c - q * n, c + q * n, c + q * n), outline=255, width=n // w)
            for i in range(12):
                a = math.tau * i / 12
                d.polygon(star(c + .445 * n * math.cos(a), c + .445 * n * math.sin(a), n * (.052 if i % 3 == 0 else .03), .25, a), fill=255)
        c = drawn(S, ring)
        band = np.clip(1 - np.abs(r - .89) / .09, 0, 1)
        a = np.clip(c + soft(c, 4) * .9 + soft(c, 12) * .8 + band * .25, 0, 1)
        fx_texture(name, image(ramp(np.clip(c + .35 * soft(c, 4), 0, 1), deep, main, 0xFFFFFF), a))
        m = Model()
        m.box((-16, -16, 8), (32, 32, 8), name, faces=('north', 'south'), **FLAT)
        m.box((-16, -16, 7), (32, 32, 9), name, faces=('north', 'south'), rot=(0, 0, 45, (8, 8, 8)), **FLAT)
        m.save(name)
    F = 16                                                                                      # la nuit, où les étoiles glissent
    rng = random.Random(9)
    stars = [(rng.uniform(0, 1), rng.uniform(0, math.tau), rng.uniform(.5, 1), rng.choice((0xFFFFFF, 0xFFD98A, 0x9FC3FF))) for _ in range(80)]
    mist = noise(241, S, S, 4, 4)
    frames = []
    ang = np.arctan2(y - .5, x - .5)
    for i in range(F):
        t = i / F
        spiral = .5 + .5 * np.sin(3 * ang + r * 7 - math.tau * t)
        col = ramp(np.clip(.10 + .45 * mist * spiral + .25 * r ** 3, 0, 1), 0x060A20, 0x0B1030, 0x24346E, 0x5A74C8)
        img = Image.new('RGB', (S * 2, S * 2))
        d = ImageDraw.Draw(img)
        for q, a, s, c in stars:                                                                # elles tombent vers le centre
            q = (q - t) % 1
            b = math.sin(math.pi * q) ** .6
            p = (S + S * .86 * q * math.cos(a + .5 * (1 - q)), S + S * .86 * q * math.sin(a + .5 * (1 - q)))
            disc(d, *p, 1 + 3 * s * q, tuple(int(v * b) for v in fill(c)[:3]))
        lit = np.asarray(img.resize((S, S), Image.LANCZOS), float)
        frames.append(image(np.maximum(col, lit * 1.2), np.clip((.90 - r) * 24, 0, 1) * .94))
    animated('gate_night', frames, 2)
    Model().box((-16, -16, 8), (32, 32, 8), 'gate_night', faces=('north', 'south'), **FLAT).save('gate_night')

    def core(d, c, r, w, polar):
        for s in (-1, 1):
            q = c + s * r * .40
            d.ellipse((q - r * .30, c - r * .58, q + r * .30, c + r * .58), outline=255, width=int(w * 1.3))
            p = star(q, c, r * .24)
            d.line(p + p[:1], fill=255, width=w)
    circle_textures('twin_gates', GATE, 8, 3, core, 54, runes=22, ticks=64)
    def art(img, n, cx=.5, cy=.5, u=.40):
        d = ImageDraw.Draw(img)
        cx, cy, u = cx * n, cy * n, u * n
        d.line([(cx - u * .5, cy + u * .1), (cx + u * .5, cy - u * .1)], fill=fill(0xFFFFFF, 150), width=int(u * .10))
        for s, dark, main, light in ((1, 0x1F3F8C, 0x6FA8FF, 0xDCEBFF), (-1, 0x8A5A14, 0xFFD98A, 0xFFF6DA)):
            q, h = cx + s * u * .56, cy - s * u * .14
            for g, c in ((0, dark), (.05, main), (.13, light), (.17, main), (.21, 0x060A20)):
                d.ellipse((q - u * (.50 - g), h - u * (.86 - g), q + u * (.50 - g), h + u * (.86 - g)), fill=fill(c))
            d.ellipse((q - u * .22, h - u * .55, q + u * .22, h + u * .55), fill=fill(0x18245A))
            d.polygon(star(q, h, u * .24, .2), fill=fill(light))
            for a, b in ((-.12, -.38), (.13, .34), (.10, -.30), (-.14, .30)):
                disc(d, q + a * u, h + b * u, u * .025, fill(0xFFFFFF))
    icon('twin_gates', GATE, art)
    staff('twin_gates', 'star_sigils', lambda img, k: art(img, 64 * k, .67, .31, .24))

if __name__ == '__main__':
    mill()
    ink()
    rain()
    gates()
