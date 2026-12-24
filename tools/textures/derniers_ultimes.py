"""Trois derniers ultimes (docs/FICHES-SORTS.md, n° 24 à 26) : Colonne du zénith, Tranche-horizon, Domaine du verdict.

Lancer : python derniers_ultimes.py [zenith horizon court]   (numpy et Pillow). Écrit textures, modèles, cercles, icônes et bâtons. Designs à nous.
"""
import math
import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from atelier import (Model, circle_textures, fx_texture, grid, icon, image, noise, ramp, rgb, shaded, staff)
from lot3 import drawn, fill, soft

ZENITH, HORIZON, COURT = 0xFF9A3D, 0xFF2D3F, 0xB9A8FF
FLAT = dict(light=15, shade=False)

def flat(name, faces=('up',)):
    Model().box((-16, 8, -16), (32, 8, 32), name, faces=faces, **FLAT).save(name)

def wall(name, faces=('north', 'south')):
    Model().box((-16, -16, 8), (32, 32, 8), name, faces=faces, **FLAT).save(name)

# ================================================================ Colonne du zénith
def tube(name, tex, inward):
    """Cylindre à huit pans, rayon 1,5 bloc, haut de 3. {@code inward} : seules les faces du fond se voient, le cœur reste devant."""
    m = Model()
    r = 24
    s = r * math.tan(math.pi / 8)
    for rot in (None, (0, 45, 0, (8, 8, 8))):
        for a, b, out, back in (((8 - s, -16, 8 - r), (8 + s, 32, 8 - r), 'north', 'south'), ((8 - s, -16, 8 + r), (8 + s, 32, 8 + r), 'south', 'north'),
                                ((8 - r, -16, 8 - s), (8 - r, 32, 8 + s), 'west', 'east'), ((8 + r, -16, 8 - s), (8 + r, 32, 8 + s), 'east', 'west')):
            m.box(a, b, tex, rot=rot, faces=(back if inward else out,), **FLAT)
    m.save(name)

def zenith():
    x, y = grid(64, 256)
    streak = noise(241, 64, 256, (10, 2), 3)
    thin = noise(242, 64, 256, (24, 1), 2)
    k = np.clip(streak * 1.2 - .1 + .5 * np.clip(thin - .5, 0, 1), 0, 1)
    fx_texture('zenith_sheath', image(ramp(k, 0xE8641E, 0xFF9A3D, 0xFFD08A), .46 + .40 * k))
    tube('zenith_sheath', 'zenith_sheath', True)
    k = np.clip(noise(243, 64, 256, (8, 2), 3) * 1.3 - .2, 0, 1)
    fx_texture('zenith_veil', image(ramp(k, 0xA81E14, 0xD9341E, 0xFF7A3A), .16 + .42 * k))
    tube('zenith_veil', 'zenith_veil', True)

    x, y = grid(256)
    dx, dy = (x - .5) * 2, (y - .5) * 2
    r, a = np.hypot(dx, dy), np.arctan2(dy, dx)
    star = np.exp(-(r / .10) ** 2) + .55 * np.exp(-(r / .30) ** 2)
    for w, l, turn in ((.012, .95, 0), (.008, .55, math.pi / 4)):                                 # quatre branches longues, quatre courtes
        u, v = dx * math.cos(turn) + dy * math.sin(turn), -dx * math.sin(turn) + dy * math.cos(turn)
        for p, q in ((u, v), (v, u)):
            star = star + np.exp(-np.abs(q) / (w * (1.05 - np.clip(np.abs(p) / l, 0, 1)))) * np.clip(1 - np.abs(p) / l, 0, 1) ** .7
    fx_texture('zenith_star', image(ramp(np.clip(star, 0, 1), 0xFF7A2E, 0xFFC27A, 0xFFFDF0), np.clip(star, 0, 1) * np.clip((1 - r) * 6, 0, 1)))
    wall('zenith_star', ('north', 'south'))
    x, y = grid(16, 128)
    d = np.abs(x - .5) * 2
    b = np.exp(-(d / .34) ** 2)
    fx_texture('zenith_thread', image(ramp(b, 0xFF7A2E, 0xFFD9A0, 0xFFFFFF), np.clip(b * 1.1, 0, 1)))
    m = Model()
    m.box((-0, -16, 8), (16, 32, 8), 'zenith_thread', faces=('north', 'south'), **FLAT)
    m.box((8, -16, 0), (8, 32, 16), 'zenith_thread', faces=('east', 'west'), **FLAT)
    m.save('zenith_thread')

    S = 256
    def ring(d, n):
        c = n / 2
        for q, w in ((.485, 5), (.455, 2), (.36, 2)):
            d.ellipse((c - q * n, c - q * n, c + q * n, c + q * n), outline=255, width=n * w // 512)
        for i in range(24):
            t = math.tau * i / 24
            q0, q1 = (.36, .455) if i % 3 == 0 else (.40, .43)
            d.line([(c + q0 * n * math.cos(t), c + q0 * n * math.sin(t)), (c + q1 * n * math.cos(t), c + q1 * n * math.sin(t))], fill=255, width=n // 130)
    line = drawn(S, ring)
    fx_texture('zenith_ring', image(ramp(np.clip(line + .4 * soft(line, 4), 0, 1), 0xD9341E, 0xFFB45E, 0xFFFFFF), np.clip(line + soft(line, 3) * .8 + soft(line, 9) * .7, 0, 1)))
    flat('zenith_ring', ('up', 'down'))
    x, y = grid(S)
    r = np.hypot(x - .5, y - .5) * 2
    n1, n2 = noise(244, S, S, 9, 4), noise(245, S, S, 18, 3)
    edge = r + .22 * (n1 - .5)
    heat = np.clip(1.25 - edge * 1.15 + .5 * (n2 - .5), 0, 1)
    crack = np.clip(1 - np.abs(n1 - .5) / .035, 0, 1) * np.clip(1 - edge, 0, 1)
    fx_texture('zenith_melt', image(ramp(np.clip(heat + .35 * crack, 0, 1), 0x2A171C, 0xA8260F, 0xFF7A1E, 0xFFD27A, 0xFFFDF0), np.clip((1 - edge) * 5, 0, 1) * .95))
    flat('zenith_melt')

    def core(d, c, r, w, polar):
        d.ellipse((c - r * .30, c - r * .30, c + r * .30, c + r * .30), outline=255, width=w * 2)
        for i in range(8):
            t = math.tau * i / 8
            d.line([(c + math.cos(t) * r * .40, c + math.sin(t) * r * .40), (c + math.cos(t) * r * (.86 if i % 2 == 0 else .62), c + math.sin(t) * r * (.86 if i % 2 == 0 else .62))], fill=255, width=w)
        d.ellipse((c - r * .07, c - r * .07, c + r * .07, c + r * .07), fill=255)
    circle_textures('zenith_column', ZENITH, 8, 3, core, 24, runes=16, ticks=60)

    def art(img, n, cx=.5, cy=.5, u=.42, full=True):
        d = ImageDraw.Draw(img)
        P = lambda a, b: ((cx + a * u) * n, (cy + b * u) * n)
        if full:                                                                                  # le sol qui fond
            for q, c in ((.95, 0x5A1A14), (.78, 0xB5301A), (.55, 0xFF7A2E)):
                e = P(-q, .72 - q * .22) + P(q, .72 + q * .22)
                d.ellipse(e, fill=fill(c))
        base = .72 if full else .95
        shaded(img, [P(-.34, -1.05), P(.34, -1.05), P(.42, base), P(-.42, base)], 0xD9341E, 0xF0702A)
        shaded(img, [P(-.23, -1.05), P(.23, -1.05), P(.28, base), P(-.28, base)], 0xFF9A3D, 0xFFC27A)
        shaded(img, [P(-.11, -1.05), P(.11, -1.05), P(.14, base + .06), P(-.14, base + .06)], 0xFFFFFF, 0xFFF3D2)
        for y, w in ((-.62, .52), (-.12, .62), (.34, .74)) if full else ((-.35, .58), (.35, .70)):   # anneaux qui descendent
            d.arc(P(-w, y - w * .24) + P(w, y + w * .24), -12, 192, fill=fill(0xFFE9C4), width=max(1, int(n * u * .055)))
    icon('zenith_column', ZENITH, art)
    staff('zenith_column', 'ember', lambda img, k: art(img, 64 * k, .68, .30, .28, False))

# ================================================================ Tranche-horizon
def horizon():
    x, y = grid(32, 32)
    h = np.abs(y - .5) * 2
    k = np.exp(-(h / .16) ** 2)
    fx_texture('horizon_line', image(ramp(k, 0xD8D8D8, 0xFFFFFF, 0xFFFFFF), np.clip(k + .42 * np.exp(-(h / .5) ** 2), 0, 1)))
    Model().box((-16, 5, 8), (32, 11, 8), 'horizon_line', faces=('north', 'south'), **FLAT).save('horizon_line')
    x, y = grid(128, 64)
    h = np.abs(y - .5) * 2
    grain = noise(251, 128, 64, (6, 14), 3)
    k = np.exp(-(h / .07) ** 2)
    fx_texture('horizon_front', image(ramp(np.clip(k + .3 * grain * (1 - h), 0, 1), 0x8E9BB8, 0xC8D3E6, 0xFFFFFF), np.clip(k + .55 * np.exp(-(h / .3) ** 2) * (.4 + grain), 0, 1)))
    Model().box((-16, 0, 8), (32, 16, 8), 'horizon_front', faces=('north', 'south'), **FLAT).save('horizon_front')

    # Nappe de la coupe, vue d'en haut : secteur de 140 degrés, l'avant (z haut) vers le bas de l'image ; trois états, de moins en moins de lumière.
    x, y = grid(512)
    dx, dz = (x - .5) * 2, (y - .5) * 2
    r, off = np.hypot(dx, dz), np.degrees(np.abs(np.arctan2(dx, dz)))
    inside = np.clip((70 - off) * r * 4, 0, 1) * np.clip((1 - r) * 60, 0, 1)
    ang = (np.arctan2(dx, dz) + math.pi) / math.tau
    rays = noise(252, 512, 512, (64, 1), 2)[(np.clip(r * 60, 0, 511)).astype(int), np.clip(ang * 512, 0, 511).astype(int)]
    rim = np.exp(-((1 - r) / .05) ** 2) + .8 * np.exp(-((70 - off) / 1.2) ** 2)
    for name, full, k in (('a', .50, 1.), ('b', .24, .7), ('c', .07, .45)):
        a = inside * np.clip(full * r ** .8 + k * .55 * np.clip(rays * 2.2 - .9, 0, 1) * r + k * rim, 0, 1)
        fx_texture('horizon_sheet_' + name, image(ramp(np.clip(rays + rim, 0, 1), 0xB9C6DE, 0xE6EDF8, 0xFFFFFF), a))
        flat('horizon_sheet_' + name, ('up', 'down'))

    def sword(d, n):                                                                              # la pointe à droite
        m = n * .5
        d.polygon([(n * .10, m - n * .030), (n * .84, m - n * .022), (n * .99, m), (n * .84, m + n * .022), (n * .10, m + n * .030)], fill=255)
    a = drawn(256, sword)
    x, y = grid(256)
    glow = np.clip(soft(a, 4) * .9 + soft(a, 12) * .8, 0, 1)
    edge = np.clip(np.abs(y - .5) / .030, 0, 1)
    c = ramp(np.clip(1 - .55 * edge, 0, 1), 0xFF2D3F, 0xFFC4CC, 0xFFFFFF)
    c = c * a[..., None] + rgb(0xFF2D3F) * (1 - a[..., None])
    fx_texture('horizon_blade', image(c, np.clip(a + glow * .75, 0, 1))
               .crop((0, 64, 256, 192)))
    m = Model()
    m.box((-16, -4, 8), (32, 20, 8), 'horizon_blade', faces=('north', 'south'), south=('horizon_blade', (0, 0, 16, 16)), north=('horizon_blade', (16, 0, 0, 16)), **FLAT)
    m.box((-16, 8, -4), (32, 8, 20), 'horizon_blade', faces=('up', 'down'), **FLAT)
    m.save('horizon_blade')

    def core(d, c, r, w, polar):
        d.line([(c - r * .92, c), (c + r * .92, c)], fill=255, width=w * 2)
        d.arc((c - r * .62, c - r * .62, c + r * .62, c + r * .62), 195, 345, fill=255, width=w)
        d.arc((c - r * .62, c - r * .50, c + r * .62, c + r * .74), 15, 165, fill=150, width=w)
        d.polygon([(c + r * .18, c - r * .10), (c + r * .86, c), (c + r * .18, c + r * .10)], fill=255)
    circle_textures('horizon_cut', HORIZON, 7, 2, core, 25, runes=14, ticks=28)

    def art(img, n, cx=.5, cy=.5, u=.42, full=True):
        d = ImageDraw.Draw(img)
        P = lambda a, b: ((cx + a * u) * n, (cy + b * u) * n)
        if full:
            d.pieslice(P(-.72, -.88) + P(.72, .56), 180, 360, fill=fill(0xC8D3E6))                   # la moitié du haut a glissé
            d.pieslice(P(-.52, -.68) + P(.52, .36), 180, 360, fill=fill(0x8E9BB8))
            d.pieslice(P(-.94, -.50) + P(.50, .94), 0, 180, fill=fill(0x6B7690))
            d.pieslice(P(-.74, -.30) + P(.30, .74), 0, 180, fill=fill(0x424B62))
        y = .03 if full else 0
        s = 1.06
        d.polygon([P(-s, y), P(-.2, y - .13), P(s, y), P(-.2, y + .13)], fill=fill(HORIZON))
        d.polygon([P(-s, y), P(-.1, y - .055), P(s, y), P(-.1, y + .055)], fill=fill(0xFFFFFF))
        for a, b, q in ((.62, -.42, .10), (.80, .34, .07), (-.70, -.44, .07)) if full else ((.45, -.45, .16), (-.4, .42, .13)):   # pétales de métal
            d.polygon([P(a - q, b + q * .5), P(a, b - q), P(a + q, b - q * .3), P(a + q * .1, b + q)], fill=fill(0xE6EDF8))
    icon('horizon_cut', HORIZON, art)
    def head(img, k):
        art(img, 64 * k, .68, .32, .30, False)
        img.paste(img.rotate(45, center=(.68 * 64 * k, .32 * 64 * k), resample=Image.BICUBIC))
    staff('horizon_cut', 'steel_fan', head)

# ================================================================ Domaine du verdict
def night(S, H, seed):
    x, y = grid(S, H)
    cloud = noise(seed, S, H, 5, 4)
    col = ramp(np.clip(.15 + .7 * cloud * y + .15 * y, 0, 1), 0x07040F, 0x120A24, 0x2A1B4E, 0x43307A)
    rng = np.random.default_rng(seed)
    for _ in range(S // 2):
        u, v, b = rng.integers(0, S), rng.integers(0, H), rng.random() ** 2
        col[v, u] = col[v, u] * (1 - b) + rgb(0xECE8FF) * b
    return col

def column(d, n, h, cx, half, top, foot, tone):
    """Colonne peinte : fût cannelé, chapiteau en deux dalles."""
    d.rectangle((cx - half, top, cx + half, foot), fill=tone)
    for q in (-.5, 0, .5):
        d.line([(cx + q * half, top), (cx + q * half, foot)], fill=tone // 2, width=max(1, n // 300))
    for k, t in ((1.5, .012), (1.9, .024)):
        d.rectangle((cx - half * k, top - h * t, cx + half * k, top - h * (t - .012)), fill=tone)
    d.rectangle((cx - half * 1.6, foot, cx + half * 1.6, foot + h * .012), fill=tone)

def paint(S, H, fn):
    m = Image.new('L', (S * 4, H * 4))
    fn(ImageDraw.Draw(m), S * 4, H * 4)
    return np.asarray(m.resize((S, H), Image.LANCZOS), float) / 255

def court():
    S = 256
    base = night(S, S, 261)
    def hall(d, n, h):                                                                            # deux rangs de colonnes, le plus loin en gris
        for i in range(6):
            column(d, n, h, n * (i + .5) / 6, n * .014, h * .30, h * .93, 60)
        for i in range(3):
            column(d, n, h, n * (i + .5) / 3, n * .026, h * .16, h * .955, 130)
        d.rectangle((0, h * .13, n, h * .136), fill=150)
        d.rectangle((0, h * .10, n, h * .104), fill=90)
        for i in range(12):                                                                       # arcs entre les colonnes
            pass
        for i in range(3):
            d.arc((n * (i - .5) / 3 + n * .19, h * .135, n * (i + .5) / 3 + n * .145, h * .135 + n * .30), 180, 360, fill=90, width=n // 170)
    k = paint(S, S, hall)
    col = base * (1 - k[..., None]) + ramp(k, 0x3A2F66, 0x8A7CC8, 0xECE8FF) * k[..., None]
    fx_texture('court_wall', image(col, np.full((S, S), 1.)))
    wall('court_wall')

    x, y = grid(S)
    ratio = 11 / 20.9
    half = .5 * (ratio + (1 - ratio) * y)
    inside = np.clip((half + .006 - np.abs(x - .5)) * S, 0, 1)
    def ribs(d, n, h):
        for i in range(-3, 4):                                                                     # les nervures montent vers la clé de voûte
            q = i / 6
            d.line([(n * (.5 + q), h), (n * (.5 + q * ratio), 0)], fill=230 if i % 3 == 0 else 110, width=n // (90 if i % 3 == 0 else 200))
        for v in (.02, .36, .70, .97):
            d.line([(0, h * v), (n, h * v)], fill=120, width=n // 170)
    k = paint(S, S, ribs)
    b = night(S, S, 262)
    fx_texture('court_roof', image(b * (1 - k[..., None] * .8) + rgb(0xB9A8FF) * k[..., None] * .8, inside))
    wall('court_roof')

    S = 384
    x, y = grid(S)
    r = np.hypot(x - .5, y - .5) * 2
    def sky(d, n):
        c = n / 2
        for q in (.98, .90, .52, .46, .12):
            d.ellipse((c - q * c, c - q * c, c + q * c, c + q * c), outline=210, width=n // 260)
        for i in range(12):
            t = math.tau * i / 12
            d.line([(c + .12 * c * math.cos(t), c + .12 * c * math.sin(t)), (c + .98 * c * math.cos(t), c + .98 * c * math.sin(t))], fill=170, width=n // 200)
        for i in range(24):                                                                        # lames gravées, la pointe vers le centre
            t = math.tau * (i + .5) / 24
            p = lambda q, s: (c + q * c * math.cos(t) - s * c * math.sin(t), c + q * c * math.sin(t) + s * c * math.cos(t))
            d.polygon([p(.56, 0), p(.62, .012), p(.80, .012), p(.80, .035), p(.82, .035), p(.82, -.035), p(.80, -.035), p(.80, -.012), p(.62, -.012)], fill=235)
    k = drawn(S, sky)
    b = night(S, S, 263)
    fx_texture('court_sky', image(b * (1 - k[..., None]) + rgb(0xB9A8FF) * k[..., None], np.clip((1 - r) * 40, 0, 1)))
    flat('court_sky', ('up', 'down'))

    S = 512
    x, y = grid(S)
    dx, dy = x - .5, y - .5
    r, a = np.hypot(dx, dy) * 2, np.arctan2(dy, dx)
    def floor(d, n):
        c = n / 2
        for q, w in ((.985, 5), (.95, 2), (.66, 2), (.64, 2), (.30, 2), (.10, 3)):
            d.ellipse((c - q * c, c - q * c, c + q * c, c + q * c), outline=230, width=n * w // 1024)
        for i in range(24):
            t = math.tau * i / 24
            q0 = .66 if i % 2 else .30
            d.line([(c + q0 * c * math.cos(t), c + q0 * c * math.sin(t)), (c + .95 * c * math.cos(t), c + .95 * c * math.sin(t))], fill=110, width=n // 700)
        for i in range(8):
            t = math.tau * i / 8
            u = math.tau * (i + 3) / 8
            d.line([(c + .64 * c * math.cos(t), c + .64 * c * math.sin(t)), (c + .64 * c * math.cos(u), c + .64 * c * math.sin(u))], fill=150, width=n // 600)
    k = drawn(S, floor)
    mirror = np.clip(np.cos(a * 24) * 1.6 - .9, 0, 1) * np.clip((r - .55) / .45, 0, 1) * .34          # reflet des colonnes
    col = ramp(np.clip(.25 + .5 * noise(264, S, S, 6, 4) * (1 - .4 * r), 0, 1), 0x030208, 0x0B0716, 0x1E1338)
    col = col + (rgb(0x8A7CC8) - col) * mirror[..., None]
    col = col + (rgb(0xC9BEFF) - col) * np.clip(k + .35 * soft(k, 3), 0, 1)[..., None]
    fx_texture('court_floor', image(col, np.clip((1 - r) * 60, 0, 1) * .97))
    flat('court_floor')

    x, y = grid(32, 64)
    flute = .5 + .5 * np.cos(x * math.tau * 4)
    fx_texture('court_marble', image(ramp(np.clip(.30 + .45 * flute + .25 * noise(265, 32, 64, 4, 3), 0, 1), 0x6E62A0, 0xB9AEE0, 0xECE8FF), np.full(x.shape, 1.)))
    m = Model()
    kw = dict(light=9)
    m.box((4.6, -14.5, 4.6), (11.4, 29.5, 11.4), 'court_marble', **kw)
    m.box((5.2, -14.5, 3.9), (10.8, 29.5, 12.1), 'court_marble', **kw)
    m.box((3.9, -14.5, 5.2), (12.1, 29.5, 10.8), 'court_marble', **kw)
    for a_, b_, q in ((-16, -15.2, 6.6), (-15.2, -14.4, 5.4), (29.2, 30.2, 5.4), (30.2, 32, 7.2)):
        m.box((8 - q, a_, 8 - q), (8 + q, b_, 8 + q), 'court_marble', uv=(0, 0, 16, 2), **kw)
    m.save('court_pillar')

    S = 192
    def disc(d, n):
        c = n / 2
        pts = []
        for i in range(48):                                                                        # bord de cire irrégulier
            t = math.tau * i / 48
            q = .455 + .022 * math.sin(i * 2.7) + .014 * math.sin(i * 5.3)
            pts.append((c + q * n * math.cos(t), c + q * n * math.sin(t)))
        d.polygon(pts, fill=255)
    def mark(d, n):
        c = n / 2
        for q in (.375, .345):
            d.ellipse((c - q * n, c - q * n, c + q * n, c + q * n), outline=255, width=n // 90)
        d.polygon([(c, c + n * .30), (c - n * .035, c + n * .20), (c - n * .035, c - n * .10), (c + n * .035, c - n * .10), (c + n * .035, c + n * .20)], fill=255)      # une lame vers le bas
        d.rectangle((c - n * .13, c - n * .135, c + n * .13, c - n * .10), fill=255)
        d.rectangle((c - n * .018, c - n * .25, c + n * .018, c - n * .13), fill=255)
        for s in (-1, 1):
            for i in range(3):
                d.line([(c + s * n * (.14 + .055 * i), c + n * (.16 - .05 * i)), (c + s * n * (.14 + .055 * i), c - n * (.02 + .05 * i))], fill=255, width=n // 60)
    wax, sign = drawn(S, disc), drawn(S, mark)
    x, y = grid(S)
    light = np.clip(.45 + .5 * (soft(wax, 5) - np.roll(soft(wax, 5), 6, (0, 1))) * 3 + .35 * (noise(266, S, S, 7, 3) - .5), 0, 1)
    col = ramp(light, 0x5E1230, 0xB82A50, 0xE2466B, 0xFF9AB0)
    col = col + (rgb(0xFFE3EA) - col) * np.clip(sign, 0, 1)[..., None]
    halo = soft(wax, 9) * .5
    fx_texture('court_seal', image(col * wax[..., None] + rgb(0xE2466B) * (1 - wax[..., None]), np.clip(wax + halo, 0, 1)))
    wall('court_seal')

    H, W = 384, 128
    def blade(d, n, h):
        c = n / 2
        d.rectangle((c - n * .012, 0, c + n * .012, h * .42), fill=140)                             # le fil d'argent
        d.ellipse((c - n * .06, h * .40, c + n * .06, h * .44), fill=255)
        d.rectangle((c - n * .035, h * .435, c + n * .035, h * .525), fill=200)
        d.rectangle((c - n * .22, h * .525, c + n * .22, h * .545), fill=255)
        d.polygon([(c - n * .085, h * .545), (c + n * .085, h * .545), (c + n * .065, h * .90), (c, h * .995), (c - n * .065, h * .90)], fill=255)
    k = paint(W, H, blade)
    x, y = grid(W, H)
    ridge = np.clip(1 - np.abs(x - .5) / .085, 0, 1)
    c = ramp(np.clip(np.where(x < .5, .35 + .4 * ridge, .75 + .25 * ridge), 0, 1), 0x8A7CC8, 0xC9BEFF, 0xFFFFFF)
    glow = np.clip(soft(k, 4) * .8, 0, 1)
    fx_texture('court_blade', image(c * k[..., None] + rgb(0xB9A8FF) * (1 - k[..., None]), np.clip(k + glow * .7, 0, 1)))
    m = Model()
    m.box((0, -16, 8), (16, 32, 8), 'court_blade', faces=('north', 'south'), **FLAT)
    m.box((8, -16, 0), (8, 32, 16), 'court_blade', faces=('east', 'west'), **FLAT)
    m.save('court_blade')

    for i in range(1, 5):
        def number(d, n):
            w, g = n * .035, n * .15
            bars = {1: '|', 2: '||', 3: '|||', 4: '|V'}[i]
            wide = sum(g if b == '|' else g * 1.9 for b in bars)
            x0 = n / 2 - wide / 2
            for b in bars:
                if b == '|':
                    c = x0 + g / 2
                    d.rectangle((c - w, n * .28, c + w, n * .72), fill=255)
                    for y_ in (.28, .72):
                        d.rectangle((c - w * 1.9, n * y_ - w * .5, c + w * 1.9, n * y_ + w * .5), fill=255)
                    x0 += g
                else:
                    c = x0 + g * .95
                    d.line([(c - g * .62, n * .28), (c, n * .72)], fill=255, width=int(w * 2))
                    d.line([(c + g * .62, n * .28), (c, n * .72)], fill=255, width=int(w * 1.4))
                    for s in (-1, 1):
                        d.rectangle((c + s * g * .62 - w * 1.6, n * .28 - w * .5, c + s * g * .62 + w * 1.6, n * .28 + w * .5), fill=255)
                    x0 += g * 1.9
        k = drawn(128, number)
        dark = soft(k, 5)
        c = ramp(np.clip(k, 0, 1), 0x120A24, 0xFFFFFF)
        fx_texture(f'court_number_{i}', image(c, np.clip(k + dark * 1.3, 0, 1)))
        wall(f'court_number_{i}')

    def core(d, c, r, w, polar):
        d.polygon([(c, c + r * .86), (c - r * .09, c + r * .62), (c - r * .09, c - r * .28), (c + r * .09, c - r * .28), (c + r * .09, c + r * .62)], outline=255, width=w)
        d.line([(c - r * .34, c - r * .30), (c + r * .34, c - r * .30)], fill=255, width=w * 2)
        d.line([(c, c - r * .30), (c, c - r * .90)], fill=255, width=w)
        for s in (-1, 1):
            for i in range(2):
                q = .46 + .20 * i
                d.line([(c + s * r * q, c - r * (.45 - .22 * i)), (c + s * r * q, c + r * (.52 - .24 * i))], fill=255, width=w)
    circle_textures('sealed_court', COURT, 12, 4, core, 26, runes=24, ticks=48)

    def art(img, n, cx=.5, cy=.5, u=.42, full=True):
        d = ImageDraw.Draw(img)
        P = lambda a, b: ((cx + a * u) * n, (cy + b * u) * n)
        def post(x, w, tone):
            shaded(img, [P(x - w, -.66), P(x + w, -.66), P(x + w, .78), P(x - w, .78)], *tone, axis=(1, 0))
            for y, q in ((-.76, 1.7), (.76, 1.6)):
                d.rectangle(P(x - w * q, y) + P(x + w * q, y + .11), fill=fill(tone[0]))
        def drop(x, y, k):
            d.line([P(x, -1.05), P(x, y - .30 * k)], fill=fill(0xB9A8FF), width=max(1, int(n * u * .025)))
            d.rectangle(P(x - .035 * k, y - .32 * k) + P(x + .035 * k, y - .10 * k), fill=fill(0xE2466B))
            d.rectangle(P(x - .17 * k, y - .10 * k) + P(x + .17 * k, y - .04 * k), fill=fill(0xFFFFFF))
            d.polygon([P(x - .075 * k, y - .04 * k), P(x, y - .04 * k), P(x, y + .95 * k), P(x - .06 * k, y + .75 * k)], fill=fill(0xB9A8FF))
            d.polygon([P(x + .075 * k, y - .04 * k), P(x, y - .04 * k), P(x, y + .95 * k), P(x + .06 * k, y + .75 * k)], fill=fill(0xFFFFFF))
        if full:
            for x in (-.80, .80):
                post(x, .13, (0xECE8FF, 0x8A7CC8))
            d.arc(P(-.80, -1.02) + P(.80, .30), 180, 360, fill=fill(0x8A7CC8), width=max(1, int(n * u * .07)))
            drop(-.38, -.22, .72)
            drop(.38, -.22, .72)
            drop(0, -.16, 1.0)
        else:
            drop(0, -.35, 1.35)
    icon('sealed_court', COURT, art)
    def head(img, k):
        art(img, 64 * k, .68, .34, .30, False)
        for s in (-1, 1):
            ImageDraw.Draw(img).arc(((.68 - .24) * 64 * k, (.34 - .26) * 64 * k, (.68 + .24) * 64 * k, (.34 + .22) * 64 * k), 200 if s < 0 else 300, 240 if s < 0 else 340, fill=fill(0xB9A8FF), width=2 * k)
    staff('sealed_court', 'void_maw', head)

if __name__ == '__main__':
    every = dict(zenith=zenith, horizon=horizon, court=court)
    for name in sys.argv[1:] or every:
        every[name]()
