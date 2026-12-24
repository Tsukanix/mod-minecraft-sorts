"""Cinquième lot, tier 3 (docs/FICHES-SORTS.md, n° 15 à 21 et 23).

Lancer : python lot5.py   (numpy et Pillow). Écrit textures, modèles, cercles, icônes et bâtons. Designs à nous.
"""
import math
import random
import numpy as np
from PIL import Image, ImageDraw
from atelier import (Model, circle_textures, curve, fx_texture, glyph, grid, icon, image, noise, ramp, shaded, staff)
from lot3 import drawn, fill, soft
from lot4 import FLAT, animated, disc, star

CHAIN, BIRD, BEE, HOUR, STORM, ROAD, BELL, GROVE = 0xE0364C, 0xFF6A2B, 0xC8743C, 0xF3E3B3, 0x8FE3FF, 0xCFF7EE, 0xC79A4B, 0x7CFFB0
C8 = (8, 8, 8)

def flat(name, y=8):
    return Model().box((-16, y, -16), (32, y, 32), name, faces=('up',), **FLAT)

def lit(size, draw, cols, near=4, far=12, a=.9, b=.7, base=None):
    """Un dessin lumineux : trait net, halo proche, halo large."""
    c = drawn(size, draw)
    al = np.clip(c + soft(c, near) * a + soft(c, far) * b + (0 if base is None else base), 0, 1)
    return image(ramp(np.clip(c + .35 * soft(c, near), 0, 1), *cols), al)

def on(c, r, a):
    return c + r * math.cos(a), c + r * math.sin(a)

def ellipse(d, c, r, w, v=255):
    d.ellipse((c - r, c - r, c + r, c + r), outline=v, width=int(w))

def runes(d, c, r, s, n, w, seed, v=255):
    rng = random.Random(seed)
    for i in range(n):
        a = math.tau * i / n
        u, t = (math.cos(a), math.sin(a)), (-math.sin(a), math.cos(a))
        x0, y0 = on(c, r, a)
        d.line([(x0 + t[0] * x * s + u[0] * y * s, y0 + t[1] * x * s + u[1] * y * s) for x, y in glyph(rng)], fill=v, width=int(w), joint='curve')

# ================================================================ Chaînes du silence
def chains():
    n = noise(301, 32, 32, 7, 3)
    x, y = grid(32)
    fx_texture('chain_iron', image(ramp(np.clip(.2 + .6 * n + .3 * np.exp(-((x - .3) / .14) ** 2), 0, 1), 0x15161D, 0x2C2F3A, 0x5B6070)))
    em = np.clip(noise(302, 32, 32, 5, 4) * 1.9 - .55, 0, 1)
    fx_texture('chain_ember', image(ramp(em, 0x6A0E1C, 0xE0364C, 0xFF9AA0, 0xFFF0EE)))
    def seal(d, k):
        c = k / 2
        ellipse(d, c, k * .47, k / 60)
        ellipse(d, c, k * .33, k / 90)
        runes(d, c, k * .40, k * .026, 14, k / 110, 31)
        q = [on(c, k * .33, math.tau * i / 3 - math.pi / 2) for i in range(3)]
        d.line(q + q[:2], fill=255, width=k // 70)
        d.ellipse((c - k * .09, c - k * .09, c + k * .09, c + k * .09), outline=255, width=k // 60)
        d.rectangle((c - k * .012, c - k * .30, c + k * .012, c + k * .30), fill=255)
    r = np.hypot(*(v - .5 for v in grid(192))) * 2
    fx_texture('silence_seal', lit(192, seal, (0xA01428, 0xE0364C, 0xFFE4E0), base=.30 * np.clip((.95 - r) * 12, 0, 1)))
    Model().box((-2, 8, -2), (18, 8, 18), 'silence_seal', faces=('up',), **FLAT).save('silence_seal')
    m = Model()                                                                                 # huit maillons sur trois blocs, un sur deux couché
    for i in range(8):
        z = -16 + 6 * i
        t = 45 if i % 2 else -45
        kw = dict(rot=(0, 0, t, C8))
        m.box((5.4, 7.2, z), (6.9, 8.8, z + 6), 'chain_iron', **kw)
        m.box((9.1, 7.2, z), (10.6, 8.8, z + 6), 'chain_iron', **kw)
        m.box((5.4, 7.2, z), (10.6, 8.8, z + 1.3), 'chain_iron', **kw)
        m.box((5.4, 7.2, z + 4.7), (10.6, 8.8, z + 6), 'chain_iron', **kw)
        m.box((6.9, 7.7, z + 1.3), (7.3, 8.3, z + 4.7), 'chain_ember', light=15, shade=False, **kw)
        m.box((8.7, 7.7, z + 1.3), (9.1, 8.3, z + 4.7), 'chain_ember', light=15, shade=False, **kw)
    m.save('silence_chain')
    m = Model()                                                                                 # cadenas
    m.box((2, 1, 5), (14, 10, 11), 'chain_iron')
    m.box((1.4, .4, 5.6), (14.6, 2, 10.4), 'chain_iron').box((1.4, 9, 5.6), (14.6, 10.6, 10.4), 'chain_iron')
    for a in (3.4, 10.8):
        m.box((a, 10, 7), (a + 1.8, 15, 9), 'chain_iron')
    m.box((3.4, 14, 7), (12.6, 16, 9), 'chain_iron')
    m.box((7, 5, 4.7), (9, 7.4, 11.3), 'chain_ember', light=15, shade=False).box((7.5, 2.6, 4.7), (8.5, 5, 11.3), 'chain_ember', light=15, shade=False)
    for a in (2.4, 12.8):
        m.box((a, 2.4, 4.8), (a + .8, 8.6, 11.2), 'chain_ember', light=15, shade=False)
    m.save('silence_lock')

    def link(d, cx, cy, a, l, w, t, col):
        u, v = (math.cos(a), math.sin(a)), (-math.sin(a), math.cos(a))
        p = [(cx + u[0] * l * math.cos(q) + v[0] * w * math.sin(q), cy + u[1] * l * math.cos(q) + v[1] * w * math.sin(q)) for q in np.linspace(0, math.tau, 40)]
        d.line(p + p[:2], fill=col, width=int(t), joint='curve')
    def core(d, c, r, w, polar):
        d.rectangle((c - r * .34, c - r * .10, c + r * .34, c + r * .46), outline=255, width=int(w * 1.4))
        d.arc((c - r * .24, c - r * .50, c + r * .24, c + r * .20), 180, 360, fill=255, width=int(w * 1.4))
        d.line([(c, c + r * .06), (c, c + r * .30)], fill=255, width=int(w * 1.6))
        for i in range(6):
            link(d, *polar(c, r * .78, math.tau * i / 6), math.tau * i / 6, r * .17, r * .09, w, 255)
    circle_textures('silence_chains', CHAIN, 6, 2, core, 61, runes=18, ticks=36)
    def lock(d, cx, cy, u):
        for g, c in ((.05, 0x0A0A10), (0, 0x4A4F60)):
            d.arc((cx - u * (.42 + g), cy - u * (1.05 + g), cx + u * (.42 + g), cy + u * (.05 - g)), 180, 360, fill=fill(c), width=int(u * (.18 + 2 * g)))
            for s in (-1, 1):
                d.rectangle((cx + s * u * .33 - u * (.09 + g), cy - u * .52, cx + s * u * .33 + u * (.09 + g), cy), fill=fill(c))
            d.rounded_rectangle((cx - u * (.66 + g), cy - u * (.18 + g), cx + u * (.66 + g), cy + u * (.82 + g)), u * .14, fill=fill(c if g else 0x2C2F3A))
        d.rounded_rectangle((cx - u * .58, cy - u * .10, cx + u * .58, cy + u * .10), u * .06, fill=fill(0x6B7184))
        disc(d, cx, cy + u * .26, u * .20, fill(0xE0364C))
        d.polygon([(cx - u * .10, cy + u * .30), (cx + u * .10, cy + u * .30), (cx + u * .17, cy + u * .68), (cx - u * .17, cy + u * .68)], fill=fill(0xE0364C))
        disc(d, cx, cy + u * .24, u * .10, fill(0xFFE0DC))
    def art(img, n):
        d = ImageDraw.Draw(img)
        c = n / 2
        for a in (.62, -.62, math.pi - .62, math.pi + .62):
            for i in range(4):
                p = on(c, n * (.16 + .095 * i), a)
                link(d, *p, a, n * .055, n * (.030 if i % 2 else .012), n * .026, fill(0x0A0A10))
                link(d, *p, a, n * .055, n * (.030 if i % 2 else .012), n * .016, fill(0x8A90A4 if i < 3 else 0xE0364C))
        lock(d, c, c - n * .0, n * .27)
    icon('silence_chains', CHAIN, art)
    staff('silence_chains', 'void_maw', lambda img, k: lock(ImageDraw.Draw(img), 43 * k, 20 * k, 14 * k))

# ================================================================ Obus-faucon
def falcon():
    x, y = grid(32)
    n = noise(311, 32, 32, 6, 3)
    fx_texture('falcon_steel', image(ramp(np.clip(.25 + .5 * n + .25 * (1 - y), 0, 1), 0x20232C, 0x3B3F4A, 0x6E7688, 0xA8B2C6)))
    hot = np.clip(1.15 * y + .3 * (n - .5), 0, 1)
    fx_texture('falcon_hot', image(ramp(hot, 0x3B3F4A, 0x8A3A20, 0xFF6A2B, 0xFFE9A8)))
    S = 64
    x, y = grid(S)
    f = np.abs(((x * 5) % 1) - .5) * 2                                                          # plumes : bandes sombres, pointes chauffées
    n = noise(312, S, S, 8, 3)
    c = np.clip(.12 + .25 * n + .95 * y ** 2.2 - .25 * (f > .82), 0, 1)
    tip = np.clip((1 - y - .16 * f ** 2) * 30, 0, 1)
    fx_texture('falcon_feather', image(ramp(c, 0x23262F, 0x3B3F4A, 0xC24A1E, 0xFF6A2B, 0xFFD98A), tip))
    fx_texture('falcon_eye', image(ramp(np.clip(1.2 - np.hypot(*(v - .5 for v in grid(16))) * 2, 0, 1), 0xFFB020, 0xFFE066, 0xFFFFFF)))
    def body(m):
        m.box((4.5, 5.5, -2), (11.5, 11, 14), 'falcon_steel')
        m.box((5.3, 4.8, 0), (10.7, 11.8, 11), 'falcon_steel')
        m.box((5.4, 7, 13), (10.6, 12.2, 19), 'falcon_steel')                                   # tête
        m.box((6.6, 7.6, 19), (9.4, 10, 22.5), 'falcon_steel').box((7.2, 6.4, 20.5), (8.8, 8, 23.6), 'falcon_hot')
        for s in (5.1, 10.4):
            m.box((s, 9.4, 15.8), (s + .5, 11, 17.8), 'falcon_eye', light=15, shade=False)
        m.box((5.6, 12, 11), (10.4, 13, 17), 'falcon_steel', rot=(-12, 0, 0, (8, 12, 14)))       # crête
        for i, a in enumerate((-16, 0, 16)):                                                    # queue
            m.box((6, 8 + .1 * i, -14), (10, 8.5 + .1 * i, -1), 'falcon_feather', rot=(0, a, 0, (8, 8, 0)), up=('falcon_feather', (0, 16, 16, 0)), down=('falcon_feather', (0, 16, 16, 0)), light=9)
        m.box((6.2, 6, -4), (9.8, 9.6, -2), 'falcon_hot', light=15, shade=False)
        return m
    def wing(m, lift):
        for s in (-1, 1):
            q = 8 + s * 3.4
            for x0, x1, z0, z1, a in ((0, 10, 1, 13, lift), (8, 19, -3, 10, lift * .55)):
                lo, hi = sorted((q + s * x0, q + s * x1))
                m.box((lo, 9, z0), (hi, 9.8, z1), 'falcon_feather', rot=(0, 0, s * a, (q, 9, 8)), up=('falcon_feather', (0, 16, 16, 0)), down=('falcon_feather', (0, 16, 16, 0)), light=7)
                m.box((lo, 8.6, z1 - 1.6), (hi, 10.2, z1 + .4), 'falcon_steel', rot=(0, 0, s * a, (q, 9, 8)))
        return m
    wing(body(Model()), 24).save('falcon_shell')
    wing(body(Model()), -18).save('falcon_down')
    m = body(Model())
    for s in (-1, 1):                                                                           # ailes repliées le long du corps
        q = 8 + s * 4
        m.box((q - .5, 5.5, -9), (q + .5, 12, 12), 'falcon_feather', rot=(0, s * -5, 0, (q, 8, 8)), east=('falcon_feather', (0, 0, 16, 16)), west=('falcon_feather', (0, 0, 16, 16)), light=7)
        m.box((q - .8, 10.6, -4), (q + .8, 12.4, 12), 'falcon_steel', rot=(0, s * -5, 0, (q, 8, 8)))
    m.save('falcon_folded')

    def core(d, c, r, w, polar):
        for s in (-1, 1):
            d.line(curve((c, c + r * .12), (c + s * r * .38, c - r * .34), (c + s * r * .86, c - r * .12)), fill=255, width=int(w * 1.5), joint='curve')
            for i in range(4):
                q = .24 + .18 * i
                d.line([(c + s * r * q, c - r * (.26 - .05 * abs(i - 1))), (c + s * r * (q + .02), c + r * (.24 - .07 * i))], fill=255, width=w)
        d.polygon([(c, c + r * .70), (c - r * .15, c - r * .05), (c, c - r * .22), (c + r * .15, c - r * .05)], outline=255, width=w)
    circle_textures('falcon_shell', BIRD, 5, 2, core, 62, runes=20, ticks=40)
    def art(img, n, cx=.5, cy=.5, u=.42):
        """Le faucon pique vers le bas à gauche, ailes ouvertes."""
        d = ImageDraw.Draw(img)
        a = 2.28
        F, L = (math.cos(a), math.sin(a)), (-math.sin(a), math.cos(a))
        P = lambda f, s: ((cx + u * (F[0] * f + L[0] * s)) * n, (cy + u * (F[1] * f + L[1] * s)) * n)
        for s in (-1, 1):
            for i in range(6):                                                                  # plumes
                o = .26 + .17 * i
                d.polygon([P(.26 - .05 * i, s * (o - .10)), P(.22 - .05 * i, s * (o + .12)), P(-.52 - .06 * i + .05 * i * i * .5, s * (o + .16)), P(-.44, s * (o - .02))], fill=fill(0x14161C))
                d.polygon([P(.22 - .05 * i, s * (o - .08)), P(.18 - .05 * i, s * (o + .09)), P(-.46 - .05 * i + .05 * i * i * .5, s * (o + .13)), P(-.38, s * (o))], fill=fill((0xFF6A2B, 0xE0521C)[i % 2]))
                d.polygon([P(.20 - .05 * i, s * (o - .08)), P(.16 - .05 * i, s * (o + .08)), P(-.10, s * (o + .09)), P(-.08, s * (o - .03))], fill=fill((0x596173, 0x474D5C)[i % 2]))
            d.line([P(.30, s * .10), P(.32, s * .55), P(.02, s * 1.20)], fill=fill(0xA8B2C6), width=int(n * u * .10), joint='curve')
        for q in (-.18, 0, .18):
            d.polygon([P(-.45, q * .4), P(-1.02, q * 1.5 - .08), P(-1.02, q * 1.5 + .08)], fill=fill(0xFF9A3A))
        d.polygon([P(.78, 0), P(.45, -.20), P(-.55, -.13), P(-.55, .13), P(.45, .20)], fill=fill(0x14161C))
        d.polygon([P(.72, 0), P(.42, -.15), P(-.50, -.09), P(-.50, .09), P(.42, .15)], fill=fill(0x7E889C))
        d.polygon([P(1.0, 0), P(.70, -.10), P(.70, .10)], fill=fill(0xFFE066))
        for s in (-1, 1):
            disc(d, *P(.55, s * .09), n * u * .05, fill(0xFFE066))
    icon('falcon_shell', BIRD, art)
    staff('falcon_shell', 'watchers', lambda img, k: art(img, 64 * k, .66, .31, .27))

# ================================================================ Essaim de cuivre
def swarm():
    x, y = grid(32)
    n = noise(321, 32, 32, 6, 4)
    p = np.clip(noise(322, 32, 32, 5, 4) * 2.4 - 1.25, 0, 1)
    col = ramp(np.clip(.15 + .7 * n + .2 * (1 - y), 0, 1), 0x6E3416, 0xC8743C, 0xF5B47C)
    fx_texture('bee_copper', image(col * (1 - p[..., None]) + ramp(n, 0x3F8A78, 0x5FB8A0, 0x9BE0CC) * p[..., None]))
    fx_texture('bee_dark', image(ramp(n, 0x2A150C, 0x4A2817, 0x6B3E24)))
    S = 64
    x, y = grid(S)
    r = np.hypot((x - .5) / .5, (y - .5) / .42)
    veins = np.clip(1 - np.abs(np.sin((x * 3 + y * 1.4) * math.pi)) * 7, 0, 1)
    a = np.clip((1 - r) * 9, 0, 1) * (.42 + .5 * np.maximum(veins, np.clip(1 - np.abs(r - .9) * 9, 0, 1)))
    fx_texture('bee_wing', image(ramp(veins, 0xFFF1D6, 0xFFFFFF), a))
    fx_texture('bee_amber', image(ramp(np.clip(1.2 - np.hypot(*(v - .5 for v in grid(16))) * 2, 0, 1), 0xFF9A1A, 0xFFC24A, 0xFFF4C8)))
    for name, lift in (('copper_bee', 32), ('copper_bee_up', -8)):
        m = Model()
        m.box((4, 5, 5), (12, 12, 13), 'bee_copper').box((5, 4.2, 6), (11, 12.8, 12), 'bee_copper')
        for i, (z0, z1, g) in enumerate(((1, 5, 3.4), (-3.4, 1, 3.0), (-7, -3.4, 2.2))):         # abdomen à anneaux
            m.box((8 - g, 8 - g, z0), (8 + g, 8 + g, z1), 'bee_copper' if i % 2 else 'bee_dark')
            m.box((8 - g - .3, 8 - g - .3, z0), (8 + g + .3, 8 + g + .3, z0 + 1), 'bee_copper')
        m.box((7.4, 7.4, -13), (8.6, 8.6, -7), 'bee_amber', light=15, shade=False)               # dard
        m.box((4.8, 5.4, 13), (11.2, 11, 17.5), 'bee_dark')
        for s in (3.9, 10.3):
            m.box((s, 7, 14), (s + 1.8, 10.6, 18), 'bee_amber', light=15, shade=False)
        for s in (-1, 1):
            m.box((8 + s * 1.4 - .3, 10.6, 16), (8 + s * 1.4 + .3, 11.2, 22), 'bee_dark', rot=(-28, s * 16, 0, (8, 11, 16)))
            q = 8 + s * 2.6
            for z, l, w in ((9.5, 17, 7), (5, 13, 5.5)):
                lo, hi = sorted((q, q + s * l))
                m.box((lo, 12.6, z - w / 2), (hi, 12.6, z + w / 2), 'bee_wing', rot=(0, s * (14 if z > 6 else 34), s * lift, (q, 12.6, z)), faces=('up', 'down'), light=12, shade=False)
            for z in (6.5, 9, 11.5):
                m.box((8 + s * 4 - .4, 1.8, z), (8 + s * 4 + .4, 5.6, z + .8), 'bee_dark', rot=(0, 0, s * 24, (8 + s * 4, 5.6, z)))
        m.save(name)

    def bug(d, cx, cy, a, u, wing, main, dark, eye):
        F, L = (math.cos(a), math.sin(a)), (-math.sin(a), math.cos(a))
        P = lambda f, s: (cx + u * (F[0] * f + L[0] * s), cy + u * (F[1] * f + L[1] * s))
        oval = lambda f, s, l, w, t=0.: [P(f + l * math.cos(q) * math.cos(t) - w * math.sin(q) * math.sin(t), s + l * math.cos(q) * math.sin(t) + w * math.sin(q) * math.cos(t)) for q in np.linspace(0, math.tau, 30)]
        for s in (-1, 1):
            for t, l in ((1.95, .52), (2.45, .42)):
                d.polygon(oval(.10 + l * math.cos(t) * .95, s * (.12 + l * math.sin(t) * .95), l, .17, s * t), fill=wing)
        for f, l, w, c in ((-.42, .50, .24, dark), (.12, .27, .27, dark), (.48, .19, .20, dark), (-.42, .44, .19, main), (.12, .22, .22, main)):
            d.polygon(oval(f, 0, l, w), fill=c)
        for f in (-.62, -.42, -.22):
            d.line([P(f, -.17), P(f, .17)], fill=dark, width=int(u * .09))
        d.polygon([P(-1.12, 0), P(-.86, -.06), P(-.86, .06)], fill=eye)
        for s in (-1, 1):
            disc(d, *P(.52, s * .13), u * .085, eye)
            d.line([P(.62, s * .06), P(.92, s * .22)], fill=dark, width=max(1, int(u * .05)))
    def core(d, c, r, w, polar):
        for i in range(3):
            a = math.tau * i / 3 - math.pi / 2
            bug(d, *polar(c, r * .52, a), a + math.pi / 2, r * .42, 110, 255, 60, 255)
        p = [polar(c, r * .20, math.tau * i / 6) for i in range(6)]
        d.line(p + p[:2], fill=255, width=w)
    circle_textures('copper_swarm', BEE, 6, 1, core, 63, runes=16, ticks=48)
    def art(img, n):
        d = ImageDraw.Draw(img)
        c = n / 2
        for a, q, u in ((.4, .37, .11), (1.7, .36, .10), (2.9, .38, .12), (4.1, .37, .10), (5.3, .38, .11)):
            bug(d, *on(c, n * q, a), a + 1.9, n * u, fill(0xFFF1D6, 170), fill(0xC8743C), fill(0x3A1D10), fill(0xFFC24A))
        bug(d, c, c + n * .02, -2.2, n * .33, fill(0xFFF1D6, 215), fill(0xE08A4C), fill(0x3A1D10), fill(0xFFC24A))
    icon('copper_swarm', BEE, art)
    staff('copper_swarm', 'ember', lambda img, k: bug(ImageDraw.Draw(img), 42 * k, 21 * k, -.80, 17 * k, fill(0xFFF1D6), fill(0xE08A4C), fill(0x4A2817), fill(0xFFC24A)))

# ================================================================ Heure lente
def hour():
    S = 512
    def dial(d, k):
        c = k / 2
        for r, w in ((.488, 170), (.470, 300), (.375, 260), (.205, 220), (.195, 420)):
            ellipse(d, c, r * k, k / w)
        for i in range(60):
            a = math.tau * i / 60
            d.line([on(c, k * (.470 if i % 5 else .455), a), on(c, k * .488, a)], fill=255, width=k // (420 if i % 5 else 190))
        runes(d, c, k * .422, k * .024, 12, k / 190, 41)
        for i in range(12):
            a = math.tau * (i + .5) / 12
            d.polygon(star(*on(c, k * .422, a), k * .010, .3, a), fill=200)
            b = math.tau * i / 12
            d.line([on(c, k * .375, b), on(c, k * .205, b)], fill=110, width=k // 700)
            d.polygon([on(c, k * .368, b), on(c, k * .335, b - .035), on(c, k * .300, b), on(c, k * .335, b + .035)], outline=255, width=k // 420)
        for i in range(24):                                                                      # rouage au cœur
            a = math.tau * i / 24
            d.line([on(c, k * .158, a), on(c, k * .180, a)], fill=255, width=k // 150)
        ellipse(d, c, k * .158, k / 220)
        for i in range(6):
            a = math.tau * i / 6
            d.line([on(c, k * .05, a), on(c, k * .158, a)], fill=220, width=k // 260)
        ellipse(d, c, k * .05, k / 200)
    r = np.hypot(*(v - .5 for v in grid(S))) * 2
    fx_texture('hour_dial', lit(S, dial, (0xB08A3C, 0xF3E3B3, 0xFFFFFF), 3, 12, .7, .5, .16 * np.clip((.97 - r) * 30, 0, 1)))
    flat('hour_dial').save('hour_dial')
    for name, l, w in (('hour_hand', .455, .017), ('hour_short', .285, .026)):
        def hand(d, k):
            c = k / 2
            d.polygon([(c - k * w, c), (c - k * w * .45, c - k * l * .55), (c - k * w * 1.6, c - k * l * .70), (c, c - k * l), (c + k * w * 1.6, c - k * l * .70), (c + k * w * .45, c - k * l * .55), (c + k * w, c), (c, c + k * l * .20)], fill=255)
            d.ellipse((c - k * .03, c - k * .03, c + k * .03, c + k * .03), fill=255)
        fx_texture(name, lit(256, hand, (0x8A5E1C, 0xC79A3A, 0xFFF1C8), 3, 9))
        flat(name).save(name)

    def core(d, c, r, w, polar):
        d.ellipse((c - r * .78, c - r * .78, c + r * .78, c + r * .78), outline=255, width=w)
        for i in range(12):
            d.line([polar(c, r * .66, math.tau * i / 12), polar(c, r * .78, math.tau * i / 12)], fill=255, width=w)
        d.line([(c, c), polar(c, r * .58, -math.pi / 2)], fill=255, width=int(w * 1.8))
        d.line([(c, c), polar(c, r * .40, .35)], fill=255, width=int(w * 2.2))
    circle_textures('slow_hour', HOUR, 12, 5, core, 64, runes=12, ticks=60)
    def art(img, n, cx=.5, cy=.5, u=.40):
        d = ImageDraw.Draw(img)
        cx, cy, u = cx * n, cy * n, u * n
        for g, c in ((1.04, 0x6E4E18), (1.0, 0xF3E3B3), (.90, 0xC79A3A), (.84, 0x1A2142)):
            disc(d, cx, cy, u * g, fill(c))
        for i in range(12):
            a = math.tau * i / 12
            d.line([(cx + u * q * math.cos(a), cy + u * q * math.sin(a)) for q in ((.62 if i % 3 == 0 else .70), .80)], fill=fill(0xFFF6DA), width=int(u * (.09 if i % 3 == 0 else .045)))
        for i in range(7):                                                                      # échos de l'aiguille : le temps traîne
            a = -math.pi / 2 - .16 * (7 - i)
            d.line([(cx, cy), (cx + u * .66 * math.cos(a), cy + u * .66 * math.sin(a))], fill=fill(0x9FC3FF, 24 + 20 * i), width=int(u * .08))
        for a, l, w in ((-math.pi / 2, .70, .10), (.42, .44, .13)):
            v = (math.cos(a), math.sin(a))
            o = (-v[1], v[0])
            d.polygon([(cx + o[0] * u * w * .5, cy + o[1] * u * w * .5), (cx + v[0] * u * l * .7 + o[0] * u * w, cy + v[1] * u * l * .7 + o[1] * u * w), (cx + v[0] * u * l, cy + v[1] * u * l),
                (cx + v[0] * u * l * .7 - o[0] * u * w, cy + v[1] * u * l * .7 - o[1] * u * w), (cx - o[0] * u * w * .5, cy - o[1] * u * w * .5)], fill=fill(0xFFE9A8))
        disc(d, cx, cy, u * .11, fill(0xFFF6DA))
        disc(d, cx, cy, u * .055, fill(0x6E4E18))
    icon('slow_hour', HOUR, art)
    staff('slow_hour', 'star_sigils', lambda img, k: art(img, 64 * k, .67, .32, .23))

# ================================================================ Parure d'orage
def bolt(rng, p, q, amp, n=7):
    out = [p]
    for i in range(1, n):
        t = i / n
        out.append((p[0] + (q[0] - p[0]) * t + rng.uniform(-amp, amp), p[1] + (q[1] - p[1]) * t + rng.uniform(-amp, amp)))
    return out + [q]

def regalia():
    S, F = 128, 4
    frames = []
    for f in range(F):                                                                          # filaments qui changent
        rng = random.Random(500 + f)
        def net(d, k):
            for i in range(5):
                a = (i + .5) * k / 5
                d.line(bolt(rng, (a, 0), (a + rng.uniform(-.1, .1) * k, k), k * .05, 9), fill=255, width=k // 60, joint='curve')
            for i in range(4):
                b = (i + .5) * k / 4
                d.line(bolt(rng, (0, b), (k, b), k * .05, 9), fill=190, width=k // 90, joint='curve')
        c = drawn(S, net)
        a = np.clip(c + soft(c, 3) * .8 + soft(c, 8) * .5 + .22, 0, .92)
        frames.append(image(ramp(np.clip(c + .4 * soft(c, 3), 0, 1), 0x14204A, 0x4FA8E8, 0x8FE3FF, 0xFFFFFF), a))
    animated('storm_net', frames, 2)
    x, y = grid(64)
    c = np.exp(-((x - .5) / (.05 + .22 * y)) ** 2) * np.clip((y - .02) * 8, 0, 1)
    fx_texture('storm_point', image(ramp(np.clip(c * (1.2 - .6 * y), 0, 1), 0x2A5FB8, 0x8FE3FF, 0xFFFFFF), np.clip(c * 1.4, 0, 1)))
    m = Model()
    kw = dict(light=15, shade=False)
    m.box((3.2, 1, 5), (12.8, 14, 11), 'storm_net', faces=('north', 'south', 'east', 'west'), **kw)  # plastron
    for s in (-1, 1):                                                                           # épaulières et pans dans le dos
        a, b = sorted((8 + s * 4.4, 8 + s * 10.4))
        m.box((a, 11.6, 4.4), (b, 15, 11.6), 'storm_net', rot=(0, 0, s * -14, (8 + s * 4.4, 13, 8)), **kw)
        m.box((a, 13.8, 5.4), (b + s * .8 if s > 0 else b, 16.4, 10.6), 'storm_net', rot=(0, 0, s * -30, (8 + s * 4.4, 13, 8)), **kw)
        a, b = sorted((8 + s * .4, 8 + s * 6.4))
        m.box((a, -14, 4), (b, 13, 4), 'storm_net', rot=(16, 0, s * 7, (8, 13, 4)), faces=('north', 'south'), **kw)
    m.save('storm_mantle')
    def ring(d, k):
        rng = random.Random(77)
        c = k / 2
        for q, w in ((.40, 70), (.30, 110)):
            p = [on(c, k * (q + rng.uniform(-.045, .045)), math.tau * i / 26) for i in range(26)]
            d.line(p + p[:2], fill=255, width=k // w, joint='curve')
        for i in range(7):
            a = rng.uniform(0, math.tau)
            d.line(bolt(rng, on(c, k * .32, a), on(c, k * .48, a + .3), k * .02, 5), fill=220, width=k // 110)
    fx_texture('storm_ring', lit(128, ring, (0x2A6FC8, 0x8FE3FF, 0xFFFFFF)))
    Model().box((-6, 8, -6), (22, 8, 22), 'storm_ring', faces=('up', 'down'), **FLAT).save('storm_ring')
    m = Model()
    for t in (0, 90):
        m.box((4.5, 1, 8), (11.5, 17, 8), 'storm_point', rot=(0, t, 0, C8), faces=('north', 'south'), **FLAT)
    m.box((7.2, 2, 7.2), (8.8, 8, 8.8), 'storm_net', rot=(0, 45, 0, C8), **kw)
    m.save('storm_spike')

    def crown(cx, cy, u, h=1.):
        p = [(cx - u, cy + u * .42)]
        for i in range(5):
            q = -1 + .5 * i
            top = -.95 + .30 * abs(i - 2) * .8
            p.append((cx + q * u * 1.06, cy + top * u * h))
            if i < 4:
                p.append((cx + (q + .25) * u, cy - .02 * u))
        return p + [(cx + u, cy + u * .42)]
    def core(d, c, r, w, polar):
        p = crown(c, c + r * .16, r * .60)
        d.line(p + p[:1], fill=255, width=int(w * 1.4), joint='curve')
        rng = random.Random(8)
        for i in range(5):
            a = math.tau * i / 5 + math.pi / 2
            d.line(bolt(rng, polar(c, r * .70, a), polar(c, r * .97, a), r * .05, 4), fill=255, width=w)
    circle_textures('storm_regalia', STORM, 5, 2, core, 65, runes=18, ticks=30)
    def art(img, n, cx=.5, cy=.52, u=.31, arcs=True):
        d = ImageDraw.Draw(img)
        cx, cy, u = cx * n, cy * n, u * n
        rng = random.Random(21)
        if arcs:
            for i in range(9):
                a = math.tau * i / 9 + .2
                p = bolt(rng, (cx + u * .8 * math.cos(a), cy + u * .6 * math.sin(a)), (cx + u * 1.45 * math.cos(a), cy + u * 1.35 * math.sin(a)), u * .09, 5)
                d.line(p, fill=fill(0x4FA8E8), width=int(u * .085), joint='curve')
                d.line(p, fill=fill(0xE8FBFF), width=int(u * .035), joint='curve')
        p = crown(cx, cy, u)
        d.line(p + p[:2], fill=fill(0x0A1230), width=int(u * .20), joint='curve')
        shaded(img, p, 0xE8FBFF, 0x6FC4F5, 0x1C2F70, outline=0x8FE3FF, width=int(u * .06))
        d.rounded_rectangle((cx - u * 1.05, cy + u * .32, cx + u * 1.05, cy + u * .62), u * .08, fill=fill(0x14204A), outline=fill(0x8FE3FF), width=int(u * .055))
        for i in range(5):
            q = -1 + .5 * i
            disc(d, cx + q * u * 1.06, cy + (-.95 + .24 * abs(i - 2)) * u, u * .11, fill(0xFFFFFF))
            d.polygon(star(cx + q * u * .80, cy + u * .47, u * .10, .4), fill=fill(0xE8FBFF))
    icon('storm_regalia', STORM, art)
    staff('storm_regalia', 'thunder_lance', lambda img, k: art(img, 64 * k, .66, .34, .20))

# ================================================================ Route des vents
def road():
    W, H, F = 96, 96, 8
    x, y = grid(W, H)
    frames = []
    for f in range(F):
        t = f / F
        a = np.zeros((H, W))
        for i in range(7):                                                                      # brins tressés, sans couture d'un tronçon à l'autre
            c = .5 + (.05 + .055 * i) * np.sin(math.tau * (y - t) + i * 2.4)
            a = np.maximum(a, (.95 - .08 * i) * np.exp(-((x - c) / .022) ** 2))
        dash = .5 + .5 * np.sin(math.tau * (2 * (y - t) + x * 3))
        edge = np.exp(-((np.minimum(x, 1 - x) - .045) / .025) ** 2)
        body = .46 * np.clip(np.minimum(x, 1 - x) * 16, 0, 1) * (.65 + .35 * dash)
        al = np.clip(body + .85 * a + edge, 0, .95)
        col = ramp(np.clip(a + .25 * dash, 0, 1), 0xA8E6DC, 0xCFF7EE, 0xFFFFFF)
        col = col * (1 - edge[..., None]) + ramp(np.clip(edge, 0, 1), 0x9FD6E6, 0xF2FCFF) * edge[..., None]
        frames.append(image(col, al))
    animated('wind_road', frames, 1)
    m = Model()                                                                                 # deux blocs de long, bords relevés
    uv = dict(up=('wind_road', (0, 16, 16, 0)), down=('wind_road', (0, 0, 16, 16)))
    m.box((-16, 8, -8), (32, 8, 24), 'wind_road', faces=('up', 'down'), **uv, **FLAT)
    for s in (0, 1):
        q = 32 if s else -16
        m.box((q, 7.6, -8), (q, 12, 24), 'wind_road', faces=('east', 'west'), east=('wind_road', (0, 0, 2, 16)), west=('wind_road', (0, 0, 2, 16)), **FLAT)
    m.save('wind_road')

    def core(d, c, r, w, polar):
        for i in (-1, 0, 1):
            d.line(curve(*[(c + (i * .20 + .20 * math.sin(q * 3 + i)) * r * (1.25 - q * .5), c + (.78 - 1.56 * q) * r) for q in np.linspace(0, 1, 6)]), fill=255, width=int(w * 1.3), joint='curve')
        for s in (-1, 1):
            p = [polar(c + s * r * .52, r * (.05 + .20 * q), 0) for q in ()]
            pts = [(c + s * r * (.58 + .22 * q * math.cos(q * 7)), c - s * r * .15 + r * .22 * q * math.sin(q * 7)) for q in np.linspace(0, 1, 30)]
            d.line(pts, fill=255, width=w, joint='curve')
    circle_textures('wind_road', ROAD, 7, 2, core, 66, runes=16, ticks=52)
    def art(img, n, cx=.5, cy=.5, u=.42):
        d = ImageDraw.Draw(img)
        P = lambda a, b: ((cx + a * u) * n, (cy + b * u) * n)
        mid = curve((-.10, 1.0), (.42, .55), (-.36, .10), (.22, -.36), (.02, -.92), n=30)        # la route s'éloigne en serpentant
        N = len(mid)
        def rail(k):
            out = []
            for i, (a, b) in enumerate(mid):
                a2, b2 = mid[min(N - 1, i + 1)]
                a1, b1 = mid[max(0, i - 1)]
                l = math.hypot(a2 - a1, b2 - b1) or 1
                w = .44 * (1 - i / N) ** 1.2 + .035
                out.append(P(a + k * w * -(b2 - b1) / l, b + k * w * (a2 - a1) / l * .45))
            return out
        d.polygon(rail(-1.12) + rail(1.12)[::-1], fill=fill(0x2E6F86))
        d.polygon(rail(-1) + rail(1)[::-1], fill=fill(0x9FD6E6))
        d.polygon(rail(-.8) + rail(.8)[::-1], fill=fill(0xCFF7EE))
        for k, c in ((-.45, 0x7FC4C8), (0, 0xFFFFFF), (.45, 0x7FC4C8)):
            r_ = rail(k)
            for i in range(N - 1):
                d.line([r_[i], r_[i + 1]], fill=fill(c), width=max(1, int(n * u * .07 * (1 - i / N))))
        for a, b, t, l in ((-.72, .12, .5, .17), (.76, -.02, -.6, .15), (-.52, -.55, .2, .12), (.58, -.66, -.4, .10)):   # feuilles
            v = (math.cos(t), math.sin(t))
            d.polygon([P(a - v[0] * l, b - v[1] * l), P(a - v[1] * l * .45, b + v[0] * l * .45), P(a + v[0] * l, b + v[1] * l), P(a + v[1] * l * .45, b - v[0] * l * .45)], fill=fill(0xA8F0B8))
    icon('wind_road', ROAD, art)
    def head(img, k):
        d = ImageDraw.Draw(img)
        for w, c in ((7.5, 0x3E8AA0), (5.2, 0x9FD6E6), (2.4, 0xFFFFFF)):
            pts = [((42 + (15 - 11.5 * q) * math.cos(q * 8.6 + 2.2)) * k, (21 + (15 - 11.5 * q) * math.sin(q * 8.6 + 2.2)) * k) for q in np.linspace(0, 1, 60)]
            for i in range(59):
                d.line([pts[i], pts[i + 1]], fill=fill(c), width=int(k * w * (.55 + .45 * i / 59)))
            for p in pts:
                disc(d, *p, k * w * .26, fill(c))
    staff('wind_road', 'gust', head)

# ================================================================ Cloche du serment
def bell():
    S = 128
    x, y = grid(S)
    n = noise(371, S, S, 7, 4)
    rng = random.Random(33)
    def oath(d, k):                                                                             # trois lignes de serments, à lire de l'intérieur
        for row, b in enumerate((.26, .50, .74)):
            for i in range(9):
                cx = (i + .5 + .5 * (row % 2)) * k / 9 % k
                d.line([(cx - a * k * .026, b * k + q * k * .040) for a, q in glyph(rng)], fill=255, width=k // 90, joint='curve')
        for b in (.12, .385, .625, .87):
            d.line([(0, b * k), (k, b * k)], fill=255, width=k // 110)
    script = drawn(S, oath)
    crack_rng = random.Random(6)
    paths = []
    for i in range(9):
        p = [(crack_rng.random(), crack_rng.choice((0., 1.)))]
        s = 1 if p[0][1] == 0 else -1
        for j in range(8):
            p.append((p[-1][0] + crack_rng.uniform(-.07, .07), p[-1][1] + s * crack_rng.uniform(.03, .11)))
        paths.append(p)
    for name, cracks, heat in (('bell_bronze', 0, 0.), ('bell_warm', 4, .28), ('bell_red', 9, .62)):
        def split(d, k):
            for p in paths[:cracks]:
                d.line([(a * k, b * k) for a, b in p], fill=255, width=k // 60, joint='curve')
        c = drawn(S, split)
        col = ramp(np.clip(.2 + .7 * n, 0, 1), 0x7A5420, 0xC79A4B, 0xF2CF8A)
        col = col * (1 - heat * .45) + ramp(n, 0x8A1A10, 0xE0482A, 0xFF9A5C) * heat * .45
        w = np.clip(script + soft(script, 3) * .6, 0, 1)[..., None]
        col = col * (1 - w) + ramp(np.clip(script, 0, 1), 0xFFD070, 0xFFE9B0, 0xFFFFFF) * w
        g = np.clip(c + soft(c, 4) * .9, 0, 1)[..., None]
        col = col * (1 - g) + ramp(c, 0xD0281A, 0xFF5A3C, 0xFFF0DC) * g
        fx_texture(name, image(col, np.clip(.40 + .10 * n + .55 * w[..., 0] + .55 * g[..., 0], 0, .96)))
        m = Model()
        # Une cloche : anneaux de pans qui s'évasent vers le bas, y de 8 (le sol) à 32.
        rows = ((8, 10, 23.6), (10, 13, 22.4), (13, 17, 20.2), (17, 21.5, 17.8), (21.5, 25, 15.0), (25, 27.6, 11.2), (27.6, 29, 6.4))
        N = 16
        for j, (y0, y1, R) in enumerate(rows):
            h = R * math.tan(math.pi / N)
            for i in range(N):
                u0 = (i % 4) * 4
                m.box((8 - h, y0, 8 + R), (8 + h, y1, 8 + R), name, (u0, 16 - (y1 - 8) / 21 * 16, u0 + 4, 16 - (y0 - 8) / 21 * 16), rot=(0, 360 / N * i, 0, C8), faces=('north', 'south'), light=13, shade=False)
        for j in range(len(rows) - 1):                                                          # rebords entre deux anneaux
            y1, R, r2 = rows[j][1], rows[j][2], rows[j + 1][2]
            for i in range(N):
                h = R * math.tan(math.pi / N)
                m.box((8 - h, y1, 8 + r2), (8 + h, y1, 8 + R), name, (0, 2, 16, 4), rot=(0, 360 / N * i, 0, C8), faces=('up', 'down'), light=13, shade=False)
        m.box((4.5, 29, 4.5), (11.5, 30.2, 11.5), name, light=13, shade=False)
        m.box((6.2, 30.2, 7), (7.2, 32, 9), name, light=13, shade=False).box((8.8, 30.2, 7), (9.8, 32, 9), name, light=13, shade=False)
        m.save({'bell_bronze': 'oath_bell', 'bell_warm': 'oath_bell_warm', 'bell_red': 'oath_bell_red'}[name])
    S = 256
    def shade(d, k):
        c = k / 2
        ellipse(d, c, k * .485, k / 110)
        ellipse(d, c, k * .405, k / 200)
        runes(d, c, k * .445, k * .021, 22, k / 210, 45)
        for i in range(8):
            a = math.tau * i / 8
            d.polygon(star(*on(c, k * .36, a), k * .022, .3, a), fill=200)
    r = np.hypot(*(v - .5 for v in grid(S))) * 2
    fx_texture('bell_shade', lit(S, shade, (0x5A3A10, 0xC79A4B, 0xFFE9B0), base=.42 * np.clip((.97 - r) * 20, 0, 1)))
    flat('bell_shade').save('bell_shade')
    x, y = grid(128, 64)
    n = noise(372, 128, 64, 6, 3)
    a = np.clip(np.exp(-((y - .78) / .14) ** 2) + .75 * np.clip(y * 1.1, 0, 1) * (.5 + .7 * n) * (y < .8), 0, 1)
    fx_texture('bell_wave', image(ramp(np.clip(.75 * a + .25 * n, 0, 1), 0xE08A2B, 0xFFB84A, 0xFFDC8A, 0xFFF6DA), a * .92))
    m = Model()
    N = 20
    for i in range(N):
        h = 23.6 * math.tan(math.pi / N)
        m.box((8 - h, 2, 31.6), (8 + h, 16, 31.6), 'bell_wave', ((i % 4) * 4, 0, (i % 4) * 4 + 4, 16), rot=(0, 360 / N * i, 0, C8), faces=('north', 'south'), **FLAT)
    m.save('bell_wave')

    def outline(cx, cy, u):
        half = curve((0, -.80), (.26, -.74), (.44, -.36), (.52, .18), (.82, .62), n=14)
        return [(cx + a * u, cy + b * u) for a, b in half] + [(cx - a * u, cy + b * u) for a, b in half[::-1]]
    def core(d, c, r, w, polar):
        p = outline(c, c, r * .86)
        d.line(p + p[:2], fill=255, width=int(w * 1.5), joint='curve')
        d.line([(c - r * .50, c + r * .22), (c + r * .50, c + r * .22)], fill=255, width=w)
        d.ellipse((c - r * .12, c + r * .54, c + r * .12, c + r * .78), outline=255, width=int(w * 1.3))
    circle_textures('oath_bell', BELL, 8, 2, core, 67, runes=24, ticks=48)
    def art(img, n, cx=.5, cy=.5, u=.44, waves=True):
        d = ImageDraw.Draw(img)
        cx, cy, u = cx * n, cy * n, u * n
        if waves:
            for q, a in ((1.02, 235), (.86, 150)):
                for s in (0, 180):
                    d.arc((cx - u * q, cy - u * q, cx + u * q, cy + u * q), s - 38, s + 38, fill=fill(0xFFD98A, a), width=int(u * .07))
        disc(d, cx, cy + u * .66, u * .15, fill(0x5A3A10))
        disc(d, cx, cy + u * .65, u * .115, fill(0xFFE9B0))
        d.ellipse((cx - u * .13, cy - u * 1.0, cx + u * .13, cy - u * .72), outline=fill(0xC79A4B), width=int(u * .07))
        p = outline(cx, cy, u * .92)
        d.line(p + p[:2], fill=fill(0x3A240A), width=int(u * .13), joint='curve')
        shaded(img, p, 0xFFE9B0, 0xD8A850, 0x8A5C20, axis=(1, .35))
        for b, h in ((-.34, .40), (.16, .50), (.42, .66)):
            d.line([(cx - u * h * .93, cy + b * u), (cx + u * h * .93, cy + b * u)], fill=fill(0xFFF1CC), width=int(u * .045))
        rng = random.Random(5)
        for i in range(5):
            q = cx + (i - 2) * u * .165
            d.line([(q + a * u * .05, cy - u * .09 + b * u * .11) for a, b in glyph(rng)], fill=fill(0x5A3410), width=int(u * .04), joint='curve')
        crack = [(cx + a * u, cy + b * u) for a, b in ((.60, .55), (.44, .40), (.47, .28), (.30, .20), (.34, .05), (.22, -.04))]
        d.line(crack, fill=fill(0xB02818), width=int(u * .075), joint='curve')
        d.line(crack, fill=fill(0xFFB49A), width=int(u * .03), joint='curve')
    icon('oath_bell', BELL, art)
    staff('oath_bell', 'blade_dome', lambda img, k: art(img, 64 * k, .67, .32, .28, False))

# ================================================================ Bosquet-cœur
def grove():
    x, y = grid(64)
    n = noise(381, 64, 64, 5, 4)
    bark = .5 + .5 * np.sin((x * 6 + 1.6 * n) * math.tau)
    sap = np.exp(-((x - (.5 + .22 * np.sin(y * math.tau) + .06 * np.sin(y * math.tau * 3))) / .035) ** 2)
    col = ramp(np.clip(.15 + .45 * bark + .4 * n, 0, 1), 0x8A6A44, 0xC9A77A, 0xEBD3AE)
    s = np.clip(sap * 1.2, 0, 1)[..., None]
    fx_texture('grove_bark', image(col * (1 - s) + ramp(sap, 0x3FBF80, 0x7CFFB0, 0xEFFFF6) * s))
    for name, seed, cols in (('grove_mint', 382, (0x3E9A78, 0x7FD8AC, 0xC8F8DC)), ('grove_pink', 383, (0xC46F96, 0xF7B8D0, 0xFFE9F2))):
        n = noise(seed, 32, 32, 9, 3)
        rng = np.random.default_rng(seed)
        fx_texture(name, image(ramp(np.clip(.1 + .9 * n + .15 * (rng.random((32, 32)) - .5), 0, 1), *cols), (n > .36).astype(float)))
    c = np.clip(1.15 - np.hypot(*(v - .5 for v in grid(32))) * 1.7, 0, 1)
    fx_texture('grove_lamp', image(ramp(c, 0xFFB02E, 0xFFE18A, 0xFFFFFF)))
    m = Model()
    for y0, y1, r, a in ((-16, -8, 5.6, 0), (-9, 2, 4.4, 14), (1, 14, 3.8, 30), (13, 32, 3.3, 8)):
        m.box((8 - r, y0, 8 - r), (8 + r, y1, 8 + r), 'grove_bark', rot=(0, a, 0, C8), light=6)
        m.box((8 - r, y0, 8 - r), (8 + r, y1, 8 + r), 'grove_bark', rot=(0, a + 45, 0, C8), light=6)
    m.box((6.4, 0, 12), (9.6, 5, 12.6), 'grove_lamp', rot=(0, 0, 45, (8, 2.5, 12)), light=15, shade=False)   # le cœur, dans le tronc
    m.save('grove_trunk')
    m = Model()
    for i in range(6):                                                                          # branches qui montent en éventail
        m.box((6.8, 2, 6.8), (9.2, 24, 9.2), 'grove_bark', rot=(48 if i % 2 else 34, 0, 0, (8, 2, 8)) if i == 0 else (0, 0, (48 if i % 2 else 34), (8, 2, 8)) if i == 1
            else (-40, 0, 0, (8, 2, 8)) if i == 2 else (0, 0, -44, (8, 2, 8)) if i == 3 else (30, 0, 30, (8, 2, 8)) if i == 4 else (-30, 0, -30, (8, 2, 8)), light=6)
    m.save('grove_boughs')
    rng = random.Random(14)
    m = Model()                                                                                 # une boule de feuillage
    for i in range(16):
        t, h = rng.uniform(0, math.tau), rng.uniform(-1, 1)
        q = 13 * math.sqrt(max(0, 1 - h * h)) * rng.uniform(.5, 1)
        w, g = rng.uniform(5, 8.5), rng.uniform(4, 6.5)
        cx, cy, cz = 8 + q * math.cos(t), 8 + 9 * h, 8 + q * math.sin(t)
        lo = [max(-16, v - e) for v, e in ((cx, w), (cy, g), (cz, w))]
        hi = [min(32, v + e) for v, e in ((cx, w), (cy, g), (cz, w))]
        m.box(lo, hi, 'grove_pink' if rng.random() < .48 else 'grove_mint', rot=(0, rng.uniform(-30, 30), 0, C8) if q < 8 else None, light=9)
    m.save('grove_crown')
    m = Model()
    for i in range(7):                                                                          # racines
        a = 360 / 7 * i + 9
        m.box((6.4, 4, 10), (9.6, 9.4, 20), 'grove_bark', rot=(0, a, 0, C8), light=6)
        m.box((6.9, 4, 19), (9.1, 7, 29), 'grove_bark', rot=(0, a, 0, C8), light=6)
    m.save('grove_roots')
    m = Model()                                                                                 # le fruit : une lanterne
    m.box((3, 2, 3), (13, 12, 13), 'grove_lamp', light=15, shade=False).box((4.4, .6, 4.4), (11.6, 13.4, 11.6), 'grove_lamp', light=15, shade=False)
    for a in (2.6, 12.4):
        for b in (2.6, 12.4):
            m.box((a, 2, b), (a + 1, 12.4, b + 1), 'grove_bark')
    m.box((3.4, 12.6, 3.4), (12.6, 14.2, 12.6), 'grove_mint').box((7.3, 14, 7.3), (8.7, 18, 8.7), 'grove_bark')
    m.box((8, 15, 6), (15, 15.4, 10), 'grove_mint', rot=(0, 20, 18, (8, 15, 8)))
    m.save('grove_fruit')
    S = 512
    def zone(d, k):                                                                             # des racines de lumière qui dessinent le cercle
        rng = random.Random(23)
        c = k / 2
        ellipse(d, c, k * .488, k / 200)
        ellipse(d, c, k * .470, k / 420)
        def root(a, q, l, w):
            p = [on(c, k * q, a)]
            for i in range(8):
                a += rng.uniform(-.14, .14)
                q += l / 8
                if q > .46:
                    break
                p.append(on(c, k * q, a))
                if w > 8 and rng.random() < .42 and i > 1:
                    root(a + rng.choice((-1, 1)) * .10, q, l * .45, w * .55)
            if len(p) > 2:
                d.line(curve(*p, n=6), fill=255, width=max(1, int(w)), joint='curve')
        for i in range(11):
            root(math.tau * i / 11, .05, .44, k / 150)
        for i in range(22):
            a = math.tau * i / 22
            q = on(c, k * .455, a)
            d.polygon([on(c, k * .478, a), on(c, k * .455, a + .022), on(c, k * .430, a), on(c, k * .455, a - .022)], fill=210)
    r = np.hypot(*(v - .5 for v in grid(S))) * 2
    fx_texture('grove_zone', lit(S, zone, (0x2E9A68, 0x7CFFB0, 0xF2FFF8), 3, 10, .8, .5, .08 * np.clip((.97 - r) * 30, 0, 1)))
    flat('grove_zone').save('grove_zone')

    def tree(d, c, r, w):
        for a in (-.62, -.32, 0, .32, .62):
            d.line(curve((c, c + r * .62), (c + a * r * .15, c + r * .05), (c + a * r * .95, c - r * (.52 - .25 * abs(a)))), fill=255, width=w, joint='curve')
        for a in (-.55, -.22, .22, .55):
            d.line(curve((c, c + r * .52), (c + a * r * .5, c + r * .70), (c + a * r * 1.2, c + r * .84)), fill=255, width=w, joint='curve')
    def core(d, c, r, w, polar):
        tree(d, c, r, int(w * 1.3))
        for a, b in ((-.60, -.40), (-.31, -.58), (0, -.66), (.31, -.58), (.60, -.40)):
            d.ellipse((c + (a - .10) * r, c + (b - .10) * r, c + (a + .10) * r, c + (b + .10) * r), outline=255, width=w)
    circle_textures('heartwood_grove', GROVE, 9, 2, core, 68, runes=18, ticks=36)
    def art(img, n, cx=.5, cy=.5, u=.42, root=True):
        d = ImageDraw.Draw(img)
        P = lambda a, b: ((cx + a * u) * n, (cy + b * u) * n)
        U = u * n
        if root:
            for a in (-.75, -.35, .35, .75):
                d.line([P(*p) for p in curve((a * .2, .52), (a * .7, .74), (a * 1.15, .90))], fill=fill(0x9A7A50), width=int(U * .11), joint='curve')
        d.polygon([P(-.20, .86), P(-.12, .10), P(-.42, -.30), P(-.28, -.36), P(0, -.02), P(.28, -.36), P(.42, -.30), P(.12, .10), P(.20, .86)], fill=fill(0x5E4526))
        d.polygon([P(-.14, .82), P(-.07, .10), P(-.30, -.28), P(0, .06), P(.30, -.28), P(.07, .10), P(.14, .82)], fill=fill(0xDDBE92))
        d.line([P(*p) for p in curve((.02, .80), (-.06, .45), (.05, .10), (0, -.15))], fill=fill(0x7CFFB0), width=int(U * .07), joint='curve')
        for grow, dy, cols in ((.04, .03, (0x1F5A44, 0x7A3A58)), (0, 0, (0x5CC498, 0xE896B6)), (-.10, -.05, (0xA8F0C8, 0xFFD6E4))):
            for i, (a, b, r) in enumerate(((-.62, -.28, .30), (.62, -.28, .30), (-.30, -.58, .33), (.32, -.60, .32), (0, -.40, .30), (0, -.78, .24))):
                disc(d, *P(a, b + dy), (r + grow) * U, fill(cols[i % 2]))
        for a, b in ((-.60, .08), (.58, .10), (.24, -.22)):
            disc(d, *P(a, b), U * .135, fill(0x9A5A10))
            disc(d, *P(a, b), U * .11, fill(0xFFE18A))
            disc(d, *P(a - .02, b - .03), U * .05, fill(0xFFFFFF))
    icon('heartwood_grove', GROVE, art)
    staff('heartwood_grove', 'bloom', lambda img, k: art(img, 64 * k, .66, .33, .27, False))

if __name__ == '__main__':
    chains()
    falcon()
    swarm()
    hour()
    regalia()
    road()
    bell()
    grove()
