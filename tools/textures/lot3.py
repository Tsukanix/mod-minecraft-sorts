"""Troisième lot (docs/FICHES-SORTS.md) : Rémanence, Paume-miroir, Fil de vie, Mines de givre.

Lancer : python lot3.py   (numpy et Pillow). Écrit textures, modèles, cercles, icônes et bâtons. Designs à nous.
"""
import math
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from atelier import (Model, circle_textures, curve, fx_texture, grid, icon, image, noise, ramp, rgb, shaded, staff)

REMNANT, PALM, THREAD, MINES = 0x5CC8FF, 0xFFD36B, 0xFFE79A, 0x9FE3FF

def fill(h, a=255):
    return tuple(int(v) for v in rgb(h)) + (a,)

def soft(mask, blur):
    return np.asarray(Image.fromarray((np.clip(mask, 0, 1) * 255).astype('uint8')).filter(ImageFilter.GaussianBlur(blur)), float) / 255

def drawn(size, fn, k=4):
    """Masque lisse (0 à 1) : {@code fn(d, n)} dessine sur n = size * k pixels."""
    m = Image.new('L', (size * k, size * k))
    fn(ImageDraw.Draw(m), size * k)
    return np.asarray(m.resize((size, size), Image.LANCZOS), float) / 255

# ================================================================ Rémanence
def remnant():
    x, y = grid(64)
    edge = np.minimum(np.minimum(x, 1 - x), np.minimum(y, 1 - y))
    rim = np.clip(1 - edge / .09, 0, 1) ** .7
    scan = .5 + .5 * np.sin(y * 64 * math.pi / 4)
    for name, deep, main, light in (('a', 0x1F7FE0, 0x5CC8FF, 0xF2FBFF), ('b', 0x241C66, 0x4B3BC0, 0xC9C2FF)):
        fx_texture(f'remnant_{name}', image(ramp(np.clip(.30 + .16 * scan + rim, 0, 1), deep, main, light), .42 + .12 * scan + .46 * rim))
        t = np.clip(1 - y, 0, 1)
        wisps = np.clip(noise(71, 64, 64, (12, 2), 3) * 1.7 - .45, 0, 1)
        fx_texture(f'remnant_{name}_trail', image(ramp(wisps * t, deep, main, light), wisps * t ** 1.3 * np.clip(np.sin(np.pi * x) * 1.6, 0, 1)))
        m, tex = Model(), f'remnant_{name}'
        kw = dict(light=15, shade=False)
        lean = -14
        m.box((4, 4, 6), (12, 16, 10), tex, rot=(lean, 0, 0, (8, 4, 8)), **kw)                   # buste penché vers l'avant (z bas)
        m.box((4, 16, 1), (12, 24, 9), tex, rot=(-6, 0, 0, (8, 16, 6)), **kw)
        for side, a, l in ((0, 58, -46), (1, -58, 40)):                                           # en pleine foulée : bras et jambes opposés
            u = 0.2 if side == 0 else 12
            m.box((u, 4.5, 3), (u + 3.8, 16, 7), tex, rot=(a, 0, 0, (8, 15, 5)), **kw)
            u = 4 if side == 0 else 8.1
            m.box((u, -8, 6), (u + 3.9, 4.2, 10), tex, rot=(l, 0, 0, (8, 4, 8)), **kw)
        for h, w in ((21, 3.5), (12, 5), (3, 3)):                                                 # l'air déchiré derrière lui
            m.box((8 - w, h, 10), (8 + w, h, 31), tex + '_trail', faces=('up', 'down'), up=(tex + '_trail', (0, 0, 16, 16)), down=(tex + '_trail', (0, 16, 16, 0)), **kw)
        m.box((8, -2, 10), (8, 22, 31), tex + '_trail', faces=('east', 'west'), rot=(0, 0, 0, (8, 8, 8)),
            east=(tex + '_trail', (0, 0, 16, 16)), west=(tex + '_trail', (0, 0, 16, 16)), **kw)
        m.save(f'remnant_{name}')
    W = 256
    pts = curve((.50, 0), (.42, .13), (.60, .22), (.38, .36), (.58, .50), (.42, .63), (.61, .76), (.45, .88), (.52, 1), n=2)
    def bolt(d, n):
        d.line([(a * n, b * n) for a, b in pts], fill=255, width=n // 26)
        for i in range(3, len(pts) - 2, 3):
            a, b = pts[i]
            s = 1 if i % 2 else -1
            d.line([(a * n, b * n), ((a + s * .13) * n, (b + .05) * n), ((a + s * .22) * n, (b + .02) * n)], fill=210, width=n // 60)
    core = drawn(W, bolt)
    a = np.clip(core + soft(core, 5) * .9 + soft(core, 14) * 1.1, 0, 1)
    fx_texture('remnant_streak', image(ramp(np.clip(core + .25 * soft(core, 5), 0, 1), 0x3A5CE8, 0x5CC8FF, 0xF2FBFF), a))
    Model().box((-16, 8, -16), (32, 8, 32), 'remnant_streak', light=15, shade=False, faces=('up',)).save('remnant_streak')

    def runner(img, cx, cy, u, cols, alpha=255, wide=.0):
        """Un coureur stylisé, penché vers la droite."""
        d = ImageDraw.Draw(img)
        P = lambda a, b: (cx + a * u, cy + b * u)
        limbs = (((-.02, -.10), (.10, .16), .20), ((.10, .16), (-.0, .16), .17),
            ((-.05, .16), (.16, .34), .13), ((.16, .34), (.10, .62), .11), ((-.06, .16), (-.22, .38), .13), ((-.22, .38), (-.50, .36), .11),
            ((.0, -.14), (.24, -.02), .10), ((.24, -.02), (.36, -.20), .09), ((-.02, -.14), (-.24, -.04), .10), ((-.24, -.04), (-.34, .16), .09))
        for a, b, w in limbs:
            w = (w + wide) * u
            a, b = P(*a), P(*b)
            d.line([a, b], fill=fill(cols, alpha), width=int(w))
            for q in (a, b):
                d.ellipse((q[0] - w / 2, q[1] - w / 2, q[0] + w / 2, q[1] + w / 2), fill=fill(cols, alpha))
        r = (.125 + wide / 2) * u
        q = P(.05, -.33)
        d.ellipse((q[0] - r, q[1] - r, q[0] + r, q[1] + r), fill=fill(cols, alpha))
    def art(img, n, cx=.60, cy=.48, u=.62):
        for off, dark, main in ((-.30, 0x2A2070, 0x3A2E8C), (-.15, 0x2A56C8, 0x3F8CF0), (0, 0xF2FBFF, 0x5CC8FF)):
            layer = Image.new('RGBA', img.size)
            runner(layer, n * (cx + off), n * cy, n * u, dark, wide=.05)
            runner(layer, n * (cx + off), n * cy, n * u, main)
            img.alpha_composite(layer)
    def core_(d, c, r, w, polar):
        for i in range(3):                                                                       # trois éclairs qui filent
            o = (i - 1) * r * .5
            z = [(c + o - r * .12, c - r * .75), (c + o + r * .14, c - r * .15), (c + o - r * .10, c + r * .05), (c + o + r * .16, c + r * .75)]
            d.line(z, fill=255, width=int(w * 1.4), joint='curve')
    circle_textures('afterimage', REMNANT, 9, 4, core_, 41, runes=12, ticks=36)
    icon('afterimage', REMNANT, art)
    staff('afterimage', 'thunder_lance', lambda img, k: art(img, 40 * k, .98, .52, .84))

# ================================================================ Paume-miroir
def hexagon(cx, cy, r, turn=0.):
    return [(cx + r * math.cos(math.tau * i / 6 + turn), cy + r * math.sin(math.tau * i / 6 + turn)) for i in range(6)]

def star6(cx, cy, r, inner=.32, turn=-math.pi / 2):
    return [(cx + r * (1 if i % 2 == 0 else inner) * math.cos(math.pi * i / 6 + turn), cy + r * (1 if i % 2 == 0 else inner) * math.sin(math.pi * i / 6 + turn)) for i in range(12)]

def palm():
    S = 256
    x, y = grid(S)
    body = drawn(S, lambda d, n: d.polygon(hexagon(n / 2, n / 2, n * .46), fill=255))
    def lines(d, n):
        p = hexagon(n / 2, n / 2, n * .45)
        q = hexagon(n / 2, n / 2, n * .30)
        d.line(q + q[:2], fill=255, width=n // 90)
        for a, b in zip(p, q):
            d.line([a, b], fill=230, width=n // 110)
        s = star6(n / 2, n / 2, n * .22)
        d.line(s + s[:2], fill=255, width=n // 80)
    line = drawn(S, lines)
    rim = drawn(S, lambda d, n: d.line(hexagon(n / 2, n / 2, n * .45) + hexagon(n / 2, n / 2, n * .45)[:2], fill=255, width=n // 24, joint='curve'))
    glare = np.exp(-((x + y * .55 - .62) / .07) ** 2) + .6 * np.exp(-((x + y * .55 - .86) / .03) ** 2)
    r = np.hypot(x - .5, y - .5) * 2
    for name, force in (('palm_glass', 1.), ('palm_flash', 2.6)):
        a = body * np.clip((.10 + .22 * r ** 3 + .34 * glare) * force, 0, .9)
        gold = np.clip(line + rim, 0, 1)
        col = ramp(np.clip(.35 + glare, 0, 1), 0xBFE9FF, 0xDFF6FF, 0xFFFFFF)
        warm = ramp(np.clip(rim + .2, 0, 1), 0xFFC14A, 0xFFD36B, 0xFFF3CF)
        fx_texture(name, image(col + (warm - col) * gold[..., None], np.clip(a + gold * .95 + soft(rim, 6) * .5, 0, 1)))
        m = Model()
        m.box((-16, -16, 8), (32, 32, 8), name, light=15, shade=False, faces=('north', 'south'))
        for i in range(6):                                                                       # cadre d'or en relief
            R = 48 * .45 * math.cos(math.pi / 6)
            m.box((8 + R - .8, -3, 7.1), (8 + R + .8, 19, 8.9), 'palm_gold', (0, 0, 2, 16), rot=(0, 0, 60 * i + 30, (8, 8, 8)), light=15, shade=False)
        m.save(name)
    n = noise(81, 32, 32, 6, 3)
    fx_texture('palm_gold', image(ramp(n, 0xC98A1E, 0xFFD36B, 0xFFF6DA)))
    st = drawn(S, lambda d, n: d.polygon(star6(n / 2, n / 2, n * .46, .16), fill=255))
    a = np.clip(st + soft(st, 6) + soft(st, 20) * .8, 0, 1)
    fx_texture('palm_star', image(ramp(np.clip(st + .3 * (1 - r), 0, 1), 0xFFB52E, 0xFFE7A8, 0xFFFFFF), a))
    x2, y2 = grid(32, 128)
    c = np.exp(-((x2 - .5) / .15) ** 2)
    fx_texture('palm_trail', image(ramp(c, 0xFFB52E, 0xFFF3CF), c * (1 - y2) ** 1.5))
    m = Model()
    m.box((0, 0, 4), (16, 16, 4), 'palm_star', light=15, shade=False, faces=('north', 'south'))
    for rot in ((0, 0, 0), (0, 0, 90)):
        m.box((4, 8, 4), (12, 8, 32), 'palm_trail', rot=(*rot, (8, 8, 8)), light=15, shade=False, faces=('up', 'down'), up=('palm_trail', (0, 0, 16, 16)), down=('palm_trail', (0, 16, 16, 0)))
    m.save('palm_star')
    # Au sol : les 120 degrés protégés, sur 3 blocs (modèle à l'échelle 2, le lanceur au centre).
    X, Y = (x - .5) * 6, (.5 - y) * 6                                                          # blocs ; l'avant est en haut
    R, A = np.hypot(X, Y), np.abs(np.degrees(np.arctan2(X, Y)))
    inside = np.clip((60 - A) * R * .35, 0, 1) * np.clip((3 - R) * 14, 0, 1) * np.clip((R - .7) * 6, 0, 1)
    arc = np.exp(-((R - 2.86) / .07) ** 2) * (A < 60) + .55 * np.exp(-((R - 2.5) / .035) ** 2) * (A < 58) * (np.floor(A / 6) % 2)
    side = np.exp(-(((60 - A) * R * math.pi / 180) / .06) ** 2) * (R > .7) * (R < 2.9)
    a = np.clip(inside * (.10 + .16 * (R / 3) ** 2) + arc + side * .9, 0, 1)
    fx_texture('palm_fan', image(ramp(np.clip(arc + side, 0, 1), 0xFFC14A, 0xFFE39A, 0xFFFFFF), a))
    Model().box((-16, 8, -16), (32, 8, 32), 'palm_fan', light=15, shade=False, faces=('up',)).save('palm_fan')

    def core_(d, c, r, w, polar):
        p = hexagon(c, c, r * .9)
        d.line(p + p[:2], fill=255, width=int(w * 1.3), joint='curve')
        s = star6(c, c, r * .62)
        d.line(s + s[:2], fill=255, width=w, joint='curve')
    circle_textures('mirror_palm', PALM, 6, 2, core_, 42, runes=18, ticks=60)

    def art(img, n, cx=.5, cy=.5, u=.36):
        d = ImageDraw.Draw(img)
        cx, cy, u = cx * n, cy * n, u * n
        t = math.pi / 6
        shaded(img, hexagon(cx, cy, u, t), 0xF6FDFF, 0x9CD6F2, 0x4E9CCB, axis=(1, 1))
        for a, b in ((-.62, .20), (-.28, .08)):                                                  # reflet
            d.polygon([(cx + a * u, cy + .72 * u), (cx + (a + b) * u, cy + .72 * u), (cx + (a + b + .62) * u, cy - .72 * u), (cx + (a + .62) * u, cy - .72 * u)], fill=(255, 255, 255, 120))
        h = hexagon(cx, cy, u, t)
        d.line(h + h[:2], fill=fill(0x7A4E10), width=int(u * .24), joint='curve')
        d.line(h + h[:2], fill=fill(0xFFD36B), width=int(u * .15), joint='curve')
        d.line(h + h[:2], fill=fill(0xFFF6DA), width=max(1, int(u * .04)), joint='curve')
        d.polygon(star6(cx, cy, u * .62, .30), fill=fill(0xE09A1E))
        d.polygon(star6(cx, cy, u * .52, .26), fill=fill(0xFFF3CF))
    icon('mirror_palm', PALM, art)
    staff('mirror_palm', 'watchers', lambda img, k: art(img, 64 * k, .66, .32, .23))

# ================================================================ Fil de vie
def leaf(d, x, y, a, l, w, dark, main, vein):
    t, n = (math.cos(a), math.sin(a)), (-math.sin(a), math.cos(a))
    P = lambda f, s: (x + t[0] * f * l + n[0] * s * w, y + t[1] * f * l + n[1] * s * w)
    side = [P(f, math.sin(math.pi * f ** .8) * .5) for f in np.linspace(0, 1, 14)] + [P(f, -math.sin(math.pi * f ** .8) * .5) for f in np.linspace(1, 0, 14)]
    d.polygon(side, fill=dark)
    d.polygon([P(f, math.sin(math.pi * f ** .8) * .5) for f in np.linspace(0, 1, 14)] + [P(0, 0)], fill=main)
    d.line([P(0, 0), P(.92, 0)], fill=vein, width=max(1, int(w * .09)))

def thread():
    x, y = grid(32)
    n = noise(91, 32, 32, (3, 8), 3)
    fx_texture('thread_gold', image(ramp(.25 + .75 * n, 0xFFC94F, 0xFFE79A, 0xFFFCEB)))
    fx_texture('thread_green', image(ramp(.2 + .8 * n, 0x37B868, 0x7BE08A, 0xDDFFD8)))
    x, y = grid(64)
    d = np.abs(x - .5) * 2
    glow = np.exp(-(d / .42) ** 2) * (.8 + .2 * np.sin(math.tau * y * 3))
    fx_texture('thread_halo', image(ramp(glow, 0x6FD67C, 0xFFE28A, 0xFFF6D0), glow * .62 * np.clip((1 - d) * 4, 0, 1)))
    m, N = Model(), 24                                                                          # deux brins qui s'enroulent : deux tours sur 3 blocs
    for i in range(N):
        t = (i + .5) / N
        z = -16 + 48 * t
        for tex, ph, r in (('thread_gold', 0., 2.0), ('thread_green', math.pi, 2.0)):
            a = math.tau * 2 * t + ph
            c = (8 + r * math.cos(a), 8 + r * math.sin(a), z)
            slope = math.degrees(math.atan2(r * math.tau * 2 / 48, 1))
            w = 1.15 if tex == 'thread_gold' else .9
            m.box((c[0] - w, c[1] - w, max(-16, z - 1.35)), (c[0] + w, c[1] + w, min(32, z + 1.35)), tex, (0, 0, 6, 6), rot=(-slope * math.cos(a), -slope * math.sin(a) * 1., 0, c), light=15, shade=False)
    for rot in ((0, 0, 45), (0, 0, -45)):
        m.box((-1, 8, -16), (17, 8, 32), 'thread_halo', rot=(*rot, (8, 8, 8)), light=15, shade=False, faces=('up', 'down'))
    m.save('thread_seg')
    S = 128
    x, y = grid(S)
    r = np.hypot(x - .5, y - .5) * 2
    ball = np.clip((.42 - r) * 14, 0, 1)
    halo = np.exp(-(r / .45) ** 2) * np.clip((1 - r) * 3, 0, 1)
    fx_texture('thread_pearl', image(ramp(np.clip(ball + .3 * halo - .25 * r, 0, 1), 0x7BE08A, 0xFFE79A, 0xFFFFFF), np.clip(ball + halo * .85, 0, 1)))
    m = Model()
    for rot in ((0, 0, 0), (90, 0, 0), (0, 0, 90)):
        m.box((-2, 8, -2), (18, 8, 18), 'thread_pearl', rot=(*rot, (8, 8, 8)), light=15, shade=False, faces=('up', 'down'))
    m.save('thread_pearl')
    img = Image.new('RGBA', (S * 4, S * 4))
    dr = ImageDraw.Draw(img)
    for a, l in ((-90, .60), (-28, .46), (-152, .46)):
        leaf(dr, S * 2, S * 3.1, math.radians(a), S * 4 * l, S * 4 * .24, fill(0x3FBF6B), fill(0x9AF0A2), fill(0xFFF3BE))
    fx_texture('thread_leaf', img.resize((S, S), Image.LANCZOS))
    m = Model()
    for a in (0, 60, 120):
        m.box((0, 0, 8), (16, 16, 8), 'thread_leaf', rot=(0, a, 0, (8, 8, 8)), light=15, shade=False, faces=('north', 'south'))
    m.save('thread_leaf')

    def core_(d, c, r, w, polar):
        for ph in (0, math.pi):                                                                 # la tresse
            pts = [(c + r * .30 * math.sin(math.tau * 1.5 * t + ph), c - r * .88 + r * 1.76 * t) for t in np.linspace(0, 1, 60)]
            d.line(pts, fill=255, width=int(w * 1.4), joint='curve')
        for s in (-1, 1):
            for v in (-.4, .4):
                q = [(c + s * r * (.36 + .42 * f), c + r * (v + .20 * math.sin(math.pi * f) * g - .12 * f)) for g in (1, -1) for f in (np.linspace(0, 1, 12) if g > 0 else np.linspace(1, 0, 12))]
                d.line(q + q[:1], fill=230, width=w, joint='curve')
    circle_textures('life_thread', THREAD, 8, 2, core_, 43, runes=16, ticks=32)

    def art(img, n, ox=.14, oy=.14, u=.72):
        d = ImageDraw.Draw(img)
        P = lambda a, b: ((ox + a * u) * n, (oy + b * u) * n)
        path = curve((.08, .94), (.26, .66), (.60, .60), (.52, .34), (.90, .08), n=34)
        for a, b, an in ((.08, .94, -170), (.08, .94, 100), (.90, .08, -70), (.90, .08, 20), (.52, .45, 175), (.42, .62, 70)):
            leaf(d, *P(a, b), math.radians(an), n * u * .27, n * u * .13, fill(0x2E9E55), fill(0x8CEB97), fill(0xE9FFD9))
        M = len(path)
        def strand(ph, col, light, w):
            for i, (a, b) in enumerate(path):
                q = path[min(i + 1, M - 1)] if i + 1 < M else (2 * a - path[i - 1][0], 2 * b - path[i - 1][1])
                l = math.hypot(q[0] - a, q[1] - b) or 1
                s = .042 * math.sin(i / M * math.tau * 4 + ph)
                x, y = P(a - (q[1] - b) / l * s, b + (q[0] - a) / l * s)
                r = n * u * w
                yield x, y, r, col, light, math.cos(i / M * math.tau * 4 + ph)
        dots = [*strand(0, 0x37B868, 0xBDF7C2, .034), *strand(math.pi, 0xE0A028, 0xFFF3BE, .040)]
        for x, y, r, col, light, z in sorted(dots, key=lambda q: q[5]):
            d.ellipse((x - r, y - r, x + r, y + r), fill=fill(col))
            d.ellipse((x - r * .75, y - r * .85, x + r * .45, y + r * .35), fill=fill(light))
        x, y = P(.56, .50)
        r = n * u * .115
        d.ellipse((x - r, y - r, x + r, y + r), fill=fill(0xFFD974))
        d.ellipse((x - r * .8, y - r * .85, x + r * .7, y + r * .6), fill=fill(0xFFFBE6))
    icon('life_thread', THREAD, art)
    staff('life_thread', 'bloom', lambda img, k: art(img, 64 * k, .42, .06, .52))

# ================================================================ Mines de givre
def mines():
    x, y = grid(64)
    n = noise(101, 64, 64, 7, 4)
    d1, d2 = np.abs(x - y), np.abs(x + y - 1)
    facet = np.clip(1 - np.minimum(d1, d2) / .035, 0, 1)
    edge = np.clip(1 - np.minimum(np.minimum(x, 1 - x), np.minimum(y, 1 - y)) / .07, 0, 1)
    tone = np.where((x > y) == (x + y > 1), .62, .40) + .10 * ((x > y) & (x + y < 1)) + .25 * n
    fx_texture('mine_ice', image(ramp(np.clip(tone + edge * .5 + facet * .3, 0, 1), 0x4FA9DC, 0xA9E4FF, 0xCFF3FF, 0xFFFFFF), .62 + .36 * np.clip(edge + facet, 0, 1)))
    fx_texture('mine_core', image(ramp(n, 0x0D2C52, 0x1C4E80, 0x3F8FD6)))
    fx_texture('mine_shard', image(ramp(np.clip(1 - y + .25 * (n - .5) + .5 * np.clip(1 - np.abs(x - .5) / .05, 0, 1), 0, 1), 0x4FA9DC, 0xA9E4FF, 0xF4FDFF), .60 + .35 * (1 - y)))
    def ball(m, s=1.):
        kw = dict(light=13, shade=False)
        for rot in ((0, 0, 0), (45, 0, 0), (0, 45, 0), (0, 0, 45)):
            h = 5.7 * s
            m.box((8 - h, 8 - h, 8 - h), (8 + h, 8 + h, 8 + h), 'mine_ice', rot=(*rot, (8, 8, 8)), **kw)
        m.box((4.6, 4.6, 4.6), (11.4, 11.4, 11.4), 'mine_core', rot=(45, 0, 45, (8, 8, 8)), light=8, shade=False)
        return m
    ball(Model()).save('mine_ball')
    def spike(m, a, tilt, r, l, w, base=8.):
        """Cristal planté au rayon r, penché vers l'extérieur ; deux boîtes : le fût et la pointe."""
        A = math.radians(a)
        o = (8 + r * math.sin(A), base, 8 + r * math.cos(A))
        rx, rz = tilt * math.cos(A), -tilt * math.sin(A)
        for h0, h1, v in ((0, .62, 1.), (.62, .86, .66), (.86, 1, .30)):
            m.box((o[0] - w * v, base + l * h0, o[2] - w * v), (o[0] + w * v, base + l * h1, o[2] + w * v), 'mine_shard',
                (0, 16 - 16 * h1, 16, 16 - 16 * h0), rot=(rx, 0, rz, o), light=15, shade=False)
    m = ball(Model())
    for i in range(6):
        spike(m, i * 60 + 15, 34, 4.4, 11, 1.1, 11)
    spike(m, 0, 0, 0, 13, 1.3, 13)
    m.save('mine_armed')
    m = Model()                                                                                 # la couronne : à l'échelle 2, 3 blocs de rayon
    for i in range(12):
        spike(m, i * 30, 62 if i % 2 else 48, 2.5, 22 if i % 2 else 20, 1.9 if i % 2 else 1.5, 6)
    for i in range(5):
        spike(m, i * 72 + 10, 18, 1.5, 22, 1.8, 6)
    m.save('frost_burst')
    # L'étoile de givre au sol : le cercle est le rayon de déclenchement (2 blocs, modèle à l'échelle 4 / 3).
    S = 256
    def star(d, n, ring):
        c = n / 2
        for i in range(6):
            a = math.tau * i / 6
            P = lambda q, s: (c + q * n * math.cos(a) - s * n * math.sin(a), c + q * n * math.sin(a) + s * n * math.cos(a))
            d.line([P(0, 0), P(.44, 0)], fill=255, width=n // 60)
            for q, l in ((.14, .07), (.24, .10), (.34, .06)):
                for s in (-1, 1):
                    d.line([P(q, 0), P(q + l * .8, s * l)], fill=255, width=n // 85)
        if ring:
            r = n * .485
            d.ellipse((c - r, c - r, c + r, c + r), outline=255, width=n // 75)
    x, y = grid(S)
    r = np.hypot(x - .5, y - .5) * 2
    frost = noise(102, S, S, 12, 5)
    for name, ring in (('mine_spot', True), ('mine_star', True)):
        core = drawn(S, lambda d, n: star(d, n, ring))
        sheet = np.clip(1.15 - r, 0, 1) * np.clip(frost * 1.8 - .5, 0, 1) * (.55 if name == 'mine_star' else .15)
        a = np.clip(core * .95 + soft(core, 4) * .7 + sheet * (r < .97), 0, 1)
        fx_texture(name, image(ramp(np.clip(core + .4 * sheet, 0, 1), 0x3F9FE0, 0xA9E4FF, 0xFFFFFF), a * (.75 if name == 'mine_spot' else 1)))
        Model().box((-16, 8, -16), (32, 8, 32), name, light=15, shade=False, faces=('up',)).save(name)

    def core_(d, c, r, w, polar):
        for i in range(6):
            a = math.tau * i / 6
            d.line([(c, c), polar(c, r * .92, a)], fill=255, width=w)
            for q in (.42, .68):
                for s in (-.32, .32):
                    d.line([polar(c, r * q, a), polar(c, r * (q + .22), a + s * (.9 - q * .4))], fill=255, width=w)
        d.ellipse((c - r * .2, c - r * .2, c + r * .2, c + r * .2), outline=255, width=w)
    circle_textures('frost_mines', MINES, 5, 2, core_, 44, runes=20, ticks=40)

    def art(img, n, cx=.5, cy=.52, u=.30):
        d = ImageDraw.Draw(img)
        cx, cy, u = cx * n, cy * n, u * n
        for i in range(8):                                                                      # pointes
            a = math.tau * i / 8 + math.pi / 8
            l = 1.42 if i % 2 else 1.26
            t, m = (math.cos(a), math.sin(a)), (-math.sin(a), math.cos(a))
            P = lambda f, s: (cx + t[0] * f * u + m[0] * s * u, cy + t[1] * f * u + m[1] * s * u)
            d.polygon([P(.7, -.17), P(l, 0), P(.7, .17)], fill=fill(0x4FA9DC))
            d.polygon([P(.7, -.17), P(l, 0), P(.7, 0)], fill=fill(0xF4FDFF))
        O = [(cx + u * .96 * math.cos(math.tau * i / 8), cy + u * .96 * math.sin(math.tau * i / 8)) for i in range(8)]
        I = [(cx + u * .56 * math.cos(math.tau * (i + .5) / 8), cy + u * .56 * math.sin(math.tau * (i + .5) / 8)) for i in range(8)]
        for i in range(8):
            q = (i + 1) % 8
            up = .5 - .5 * math.sin(math.tau * (i + .5) / 8 + .5)
            c1 = ramp(np.array([[.15 + .8 * up]]), 0x3C93CC, 0xA9E4FF, 0xFFFFFF)[0, 0]
            c2 = ramp(np.array([[.05 + .7 * up]]), 0x2F7FBA, 0x8FD6F8, 0xEAFBFF)[0, 0]
            d.polygon([O[i], O[q], I[i]], fill=tuple(int(v) for v in c1) + (255,))
            d.polygon([I[i], I[(i - 1) % 8], O[i]], fill=tuple(int(v) for v in c2) + (255,))
        d.polygon(I, fill=fill(0x1C4E80))
        r = u * .40
        d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=fill(0x0D2C52))
        w = max(1, int(u * .07))
        for i in range(3):
            a = math.tau * i / 6 + math.pi / 2
            d.line([(cx - r * .8 * math.cos(a), cy - r * .8 * math.sin(a)), (cx + r * .8 * math.cos(a), cy + r * .8 * math.sin(a))], fill=fill(0x9FE3FF), width=w)
    icon('frost_mines', MINES, art)
    staff('frost_mines', 'rime', lambda img, k: art(img, 64 * k, .67, .33, .20))

if __name__ == '__main__':
    remnant()
    palm()
    thread()
    mines()
