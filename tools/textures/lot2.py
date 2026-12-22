"""Deuxième lot, tier 1 (docs/FICHES-SORTS.md) : Éventail d'acier, Fouet d'eau, Croissant de vent, Rune-piège.

Lancer : python lot2.py   (numpy et Pillow). Écrit textures, modèles, cercles, icônes et bâtons. Designs à nous.
"""
import math
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from atelier import (Model, circle_textures, curve, fx_texture, grid, icon, image, noise, ramp, rgb, shaded, staff)

FAN, LASH, WIND, SNARE = 0x8FB8FF, 0x3FA9F5, 0xB8FFE0, 0xA66BFF

def fill(h, a=255):
    return tuple(int(v) for v in rgb(h)) + (a,)

# ================================================================ Éventail d'acier
def fan():
    x, y = grid(64)
    brushed = noise(21, 64, 64, (32, 4), 3)
    fx_texture('fan_steel', image(ramp(.25 + .6 * brushed + .2 * np.abs(x - .5), 0x8D97A8, 0xE6ECF5, 0xFFFFFF)))
    fx_texture('fan_edge', image(ramp(.5 + .5 * np.sin(y * 9), 0x8FB8FF, 0xCFE2FF)))
    grain = noise(22, 64, 64, (6, 20), 3)
    wrap = (np.floor(y * 8 + x) % 2) * .5
    fx_texture('fan_lacquer', image(ramp(.2 + .5 * grain + wrap * .5, 0x5C0F1C, 0xA32638, 0xE0596B)))
    x, y = grid(32, 128)
    core = np.exp(-((x - .5) / .16) ** 2)
    fx_texture('fan_trail', image(ramp(core, 0x6FA2FF, 0xFFFFFF), core * (1 - y) ** 1.6 * .9))
    m = Model()
    m.box((7.2, 7.3, 12), (8.8, 8.7, 20), 'fan_lacquer', (0, 0, 6, 16))                       # manche laqué, fin : de derrière on doit voir la lame
    m.box((6.6, 7.1, 11.4), (9.4, 8.9, 12.6), 'fan_lacquer', (0, 0, 8, 4))                    # garde
    m.box((4.9, 7.6, 0), (11.1, 8.4, 11.6), 'fan_steel', (0, 0, 8, 16))
    m.box((7.3, 7.3, 0), (8.7, 8.7, 11.6), 'fan_steel', (6, 0, 9, 16))                        # arête centrale
    for a, b in ((4.0, 4.9), (11.1, 12.0)):
        m.box((a, 7.75, 0), (b, 8.25, 11), 'fan_edge', light=15, shade=False)
    s = 5.66                                                                                  # pointe : un carré sur la pointe, prolongé
    m.box((8 - s / 2, 7.55, -s / 2), (8 + s / 2, 8.45, s / 2), 'fan_edge', rot=(0, 45, 0, (8, 8, 0)), light=15, shade=False)
    m.box((7.0, 7.6, -6), (9.0, 8.4, -1), 'fan_edge', light=15, shade=False)
    m.box((7.5, 7.7, -8), (8.5, 8.3, -6), 'fan_edge', light=15, shade=False)
    m.box((4.0, 8, 12), (12.0, 8, 32), 'fan_trail', light=15, shade=False, faces=('up', 'down'), up=('fan_trail', (0, 0, 16, 16)), down=('fan_trail', (0, 16, 16, 0)))
    m.save('fan_blade')

    def core_(d, c, r, w, polar):
        for i in range(7):
            a = -math.pi / 2 + math.radians((i - 3) * 22)
            b = (c, c + r * .55)
            tip = (b[0] + math.cos(a) * r * 1.3, b[1] + math.sin(a) * r * 1.3)
            for off in (-.055, .055):
                mid = (b[0] + math.cos(a + off) * r * 1.0, b[1] + math.sin(a + off) * r * 1.0)
                d.line([b, mid, tip], fill=255, width=w)
    circle_textures('steel_fan', FAN, 7, 3, core_, 31, runes=14, ticks=42)

    def fan_art(img, cx, cy, u, spread=20, tilt=0.):
        d = ImageDraw.Draw(img)
        for i in (0, 6, 1, 5, 2, 4, 3):
            a = math.radians(-90 + tilt + (i - 3) * spread)
            t, n = (math.cos(a), math.sin(a)), (-math.sin(a), math.cos(a))
            p = lambda f, s: (cx + t[0] * f * u + n[0] * s * u, cy + t[1] * f * u + n[1] * s * u)
            d.line([p(.02, 0), p(.34, 0)], fill=fill(0x5C0F1C), width=int(u * .12))
            d.line([p(.02, 0), p(.34, 0)], fill=fill(0xC23A4D), width=int(u * .07))
            d.polygon([p(.32, -.085), p(.84, -.095), p(1.08, 0), p(.84, .095), p(.32, .085)], fill=fill(0x6FA2FF))
            d.polygon([p(.34, -.05), p(.83, -.06), p(1.0, 0), p(.34, 0)], fill=fill(0xFFFFFF))
            d.polygon([p(.34, .05), p(.83, .06), p(1.0, 0), p(.34, 0)], fill=fill(0xC3CEDF))
        r = u * .085
        d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=fill(0xE8D29A), outline=fill(0x6E5A34), width=max(1, int(u * .02)))
    icon('steel_fan', FAN, lambda img, n: fan_art(img, n * .5, n * .74, n * .47))
    staff('steel_fan', 'blade_dome', lambda img, k: fan_art(img, 35 * k, 29 * k, 25 * k, 17, 45))

# ================================================================ Fouet d'eau
def lash():
    W, H = 64, 64
    x, y = grid(W, H)
    flow = noise(41, W, H, (4, 2), 4)
    warp = .10 * np.sin(math.tau * (y + flow * .3))                                            # se répète d'un segment à l'autre
    d = np.abs(x - .5 - warp * .4) * 2
    streak = .5 + .5 * np.sin((x * 9 + flow * 3) * math.pi)
    a = np.clip((1 - d) * 2.4, 0, 1) * (.35 + .45 * streak * (1 - d))
    fx_texture('lash_water', image(ramp(.15 + .75 * (1 - d) * streak, 0x1B6FC4, 0x3FA9F5, 0xBDEBFF), a))
    fx_texture('lash_core', image(ramp(.4 + .6 * flow, 0x7CCBFF, 0xBDEBFF, 0xFFFFFF)))
    fx_texture('lash_skin', image(ramp(flow, 0x1B6FC4, 0x3FA9F5, 0x9BDCFF), .30 + .35 * flow))
    x, y = grid(128)
    r = np.hypot(x - .5, y - .5) * 2
    foam, rng = np.zeros((128, 128)), np.random.default_rng(43)
    for i in range(46):                                                                        # un bouquet de bulles, plus petites vers le bord
        q, an = .40 * rng.random() ** .7, rng.uniform(0, math.tau)
        rad = (.135 - .24 * q) * rng.uniform(.6, 1.1)
        d = np.hypot(x - .5 - q * math.cos(an), y - .5 - q * math.sin(an)) / rad
        foam = np.maximum(foam, np.clip((1 - d) * 6, 0, 1) * (.62 + .38 * np.clip(d, 0, 1) ** 3))
    fx_texture('lash_foam', image(ramp(foam * (1.25 - r * .5), 0x3FA9F5, 0xBDEBFF, 0xFFFFFF, 0xFFFFFF), foam))
    m = Model()
    m.box((7.1, 7.1, -.5), (8.9, 8.9, 16.5), 'lash_core', light=15, shade=False, faces=('up', 'down', 'east', 'west'))
    m.box((5.6, 5.6, 0), (10.4, 10.4, 16), 'lash_skin', light=12, shade=False, faces=('up', 'down', 'east', 'west'))
    m.box((1.5, 8, -.5), (14.5, 8, 16.5), 'lash_water', light=13, shade=False, faces=('up', 'down'))
    m.box((2.5, 8, -.5), (13.5, 8, 16.5), 'lash_water', rot=(0, 0, 90, (8, 8, 8)), light=13, shade=False, faces=('up', 'down'))
    m.save('lash_seg')
    m = Model()
    for rot in ((0, 0, 0), (90, 0, 0), (0, 0, 90)):
        m.box((-2, 8, -2), (18, 8, 18), 'lash_foam', rot=(*rot, (8, 8, 8)), light=15, shade=False, faces=('up', 'down'))
    m.save('lash_tip')

    def core_(d, c, r, w, polar):
        for i in range(2):                                                                     # deux coups : deux boucles
            s = 1 if i == 0 else -1
            pts = [(c + s * r * .86 * math.cos(t) * (1 - t / 9), c + s * r * .86 * math.sin(t) * (1 - t / 9)) for t in np.linspace(0, 5.6, 60)]
            d.line(pts, fill=255, width=int(w * 1.5), joint='curve')
        for i in range(3):
            q = polar(c, r * .2, math.tau * i / 3)
            d.ellipse((q[0] - w * 1.6, q[1] - w * 1.6, q[0] + w * 1.6, q[1] + w * 1.6), fill=255)
    circle_textures('water_lash', LASH, 8, 3, core_, 32, runes=16)

    def lash_art(img, u, ox, oy, foam=True):
        dr = ImageDraw.Draw(img)
        P = [(ox + a * u, oy + b * u) for a, b in curve((.02, .98), (.20, .74), (.52, .72), (.70, .50), (.50, .30), (.32, .42), (.46, .56), (.74, .34), (.94, .10), n=30)]
        n = len(P)
        for wide, col in ((.135, 0x12508F), (.10, 0x3FA9F5), (.045, 0xBDEBFF), (.016, 0xFFFFFF)):
            for i, (a, b) in enumerate(P):
                r = u * wide * (1 - .62 * i / n) / 1.6
                k = -.25 * r if wide < .1 else 0
                dr.ellipse((a - r + k, b - r + k, a + r + k, b + r + k), fill=fill(col))
        if foam:
            for a, b, r in ((.94, .10, .05), (.86, .05, .026), (.99, .19, .028), (1.0, .03, .02), (.88, .21, .018), (.80, .12, .016)):
                dr.ellipse((ox + (a - r) * u, oy + (b - r) * u, ox + (a + r) * u, oy + (b + r) * u), fill=fill(0xFFFFFF), outline=fill(0x9BDCFF), width=max(1, int(u * .008)))
    icon('water_lash', LASH, lambda img, n: lash_art(img, n * .70, n * .14, n * .15))
    staff('water_lash', 'thunder_lance', lambda img, k: lash_art(img, 31 * k, 27 * k, 3 * k))

# ================================================================ Croissant de vent
def wind():
    x, y = grid(64)
    n = noise(51, 64, 64, (3, 10), 4)
    fx_texture('wind_body', image(ramp(n, 0x6FE3B8, 0xB8FFE0, 0xF2FFFA), .34 + .42 * n))
    fx_texture('wind_edge', image(ramp(n, 0xE4FFF4, 0xFFFFFF)))
    N = 256
    x, y = grid(N)                                                                             # plan vu de dessus : l'avant est en haut (v = 0)
    X, Y = (x - .5) * 48, y * 48 - 16
    r, a = np.hypot(X, Y - 20), np.arctan2(X, 20 - Y)
    lines = .5 + .5 * np.sin(r * 2.1 + 6 * noise(52, N, N, 5, 3))
    fade = np.clip(1 - np.abs(a) / 1.45, 0, 1)
    tail = np.where(r < 18, np.clip(1 - (18 - r) / (15 * fade + .01), 0, 1), np.clip(1 - (r - 18) / 2.2, 0, 1))
    alpha = tail ** 1.5 * fade ** .6 * (.18 + .62 * lines * tail)
    fx_texture('wind_plane', image(ramp(tail * .9, 0x54CFA2, 0xB8FFE0, 0xFFFFFF), alpha * (Y < 24)))
    m = Model()
    n, span, R = 17, math.radians(82), 17.0
    for i in range(n):
        a = -span + 2 * span * (i + .5) / n
        k = math.cos(a / span * math.pi / 2) ** .75
        half = R * span / n * 1.12
        px, pz = 8 + R * math.sin(a), 20 - R * math.cos(a)
        rot = (0, -math.degrees(a), 0, (px, 8, pz))
        th, h = .8 + 5.2 * k, .5 + 2.6 * k
        u = i / n * 14
        m.box((px - half, 8 - h, pz), (px + half, 8 + h, pz + th), 'wind_body', (u, 0, u + 2, 8), rot=rot, light=14, shade=False, faces=('north', 'south', 'up', 'down'))
        m.box((px - half, 8 - h * .32, pz - .5 - .5 * k), (px + half, 8 + h * .32, pz + .3), 'wind_edge', (0, 0, 8, 4), rot=rot, light=15, shade=False, faces=('north', 'south', 'up', 'down'))
    m.box((-16, 8, -16), (32, 8, 32), 'wind_plane', light=15, shade=False, faces=('up', 'down'), up=('wind_plane', (0, 0, 16, 16)), down=('wind_plane', (0, 16, 16, 0)))
    m.save('wind_crescent')

    def moon(c, r, a0, thick, k=40, reach=1.25):
        out = [(c[0] + r * math.cos(a0 + t), c[1] + r * math.sin(a0 + t)) for t in np.linspace(-reach, reach, k)]
        inn = [(c[0] + (r - thick * math.cos(t / reach * math.pi / 2)) * math.cos(a0 + t), c[1] + (r - thick * math.cos(t / reach * math.pi / 2)) * math.sin(a0 + t)) for t in np.linspace(reach, -reach, k)]
        return out, inn
    def core_(d, c, r, w, polar):
        for i in range(3):
            o, n_ = moon((c, c), r * .9, math.tau * i / 3 - math.pi / 2, r * .38, reach=.92)
            d.line(o + n_ + o[:1], fill=255, width=w, joint='curve')
        d.ellipse((c - r * .12, c - r * .12, c + r * .12, c + r * .12), outline=255, width=w)
    circle_textures('wind_crescent', WIND, 6, 1, core_, 33, runes=18, ticks=36)

    def wind_art(img, c, r, streaks=True):
        d = ImageDraw.Draw(img)
        a0 = -math.pi / 4
        if streaks:
            for q, l, w in ((.62, .7, .035), (.40, .85, .026), (.20, .55, .02)):
                pts = [(c[0] + r * q * math.cos(a0 + t), c[1] + r * q * math.sin(a0 + t)) for t in np.linspace(-l, l, 30)]
                d.line(pts, fill=fill(0x6FE3B8, 210), width=max(1, int(r * w)), joint='curve')
        o, n_ = moon(c, r, a0, r * .36)
        shaded(img, o + n_, 0xF2FFFA, 0x9FF5D2, 0x4FC79B, axis=(0, 1))
        d.line(o, fill=(255, 255, 255, 255), width=max(1, int(r * .055)), joint='curve')
        d.line(n_, fill=fill(0x2F9C78), width=max(1, int(r * .025)), joint='curve')
    icon('wind_crescent', WIND, lambda img, n: wind_art(img, (n * .36, n * .66), n * .50))
    staff('wind_crescent', 'gust', lambda img, k: wind_art(img, (21 * k, 35 * k), 24 * k, False))

# ================================================================ Rune-piège
def snare():
    S, k = 256, 4
    grain = noise(61, S, S, 64, 3)
    def draw(stage):
        mask = Image.new('L', (S * k, S * k))
        d = ImageDraw.Draw(mask)
        c, r, w = S * k / 2, S * k * .46, S * k // 60
        p = lambda q, a: (c + q * math.cos(a), c + q * math.sin(a))
        ends = [math.tau * i / 3 - math.pi / 2 for i in range(3)]
        if stage >= 1:
            d.line([p(r * .93, a) for a in (*ends, ends[0], ends[1])], fill=255, width=w, joint='curve')
        if stage >= 2:
            d.ellipse((c - r, c - r, c + r, c + r), outline=255, width=w)
        if stage >= 3:
            q = r * .82
            d.ellipse((c - q, c - q, c + q, c + q), outline=170, width=w // 2)
            q = r * .30
            d.ellipse((c - q, c - q, c + q, c + q), outline=255, width=w * 3 // 4)
            for i in range(4):                                                                 # quatre dents tournées vers le centre
                a = math.tau * i / 4 + math.pi / 4
                d.line([p(r * .30, a - .35), p(r * .10, a), p(r * .30, a + .35)], fill=255, width=w * 2 // 3)
            for i in range(24):
                a = math.tau * (i + .5) / 24
                d.line([p(r * .86, a), p(r * .95, a + (.05 if i % 2 else -.05))], fill=200, width=w // 2)
        core = np.asarray(mask.resize((S, S), Image.LANCZOS), float) / 255
        dots = np.zeros((S, S))
        if stage >= 1:
            x, y = grid(S)
            for a in ends:
                dots = np.maximum(dots, np.exp(-(np.hypot(x - .5 - .43 * math.cos(a), y - .5 - .43 * math.sin(a)) / .022) ** 2))
        chalk = core * np.clip(.35 + 1.5 * (grain - .22), 0, 1)                                # la craie accroche par endroits
        halo = np.asarray(Image.fromarray((core * 255).astype('uint8')).filter(ImageFilter.GaussianBlur(4)), float) / 255
        a = np.clip(chalk + halo * .45 + dots, 0, 1)
        return ramp(np.clip(core * .55 + dots, 0, 1), 0x7A3CE0, 0xA66BFF, 0xF0DFFF), a
    for stage in (1, 2, 3):
        col, a = draw(stage)
        fx_texture(f'snare_{stage}', image(col, a))
    col, a = draw(3)
    fx_texture('snare_armed', image(col, a * .15))
    for name in ('snare_1', 'snare_2', 'snare_3', 'snare_armed'):
        Model().box((-16, 8, -16), (32, 8, 32), name, light=15, shade=False, faces=('up',)).save(name)

    x, y = grid(64)
    n = noise(62, 64, 64, 6, 3)
    fx_texture('snare_jaw', image(ramp(.75 * (1 - y) + .4 * n, 0x6A2BD0, 0xA66BFF, 0xF0DFFF, 0xFFFFFF), .72 + .28 * (1 - y)))
    m = Model()
    at, ang = (8.0, 8.0), 0.0                                                                  # (z, y) : la mâchoire part à la verticale puis se courbe vers +z
    for i in range(8):
        t = i / 7
        step, w, th = 3.6, 5.6 * (1 - t) ** .8 + .7, 2.0 * (1 - t) + .6
        nz, ny = at[0] + step * math.sin(ang), at[1] + step * math.cos(ang)
        o = (8, (at[1] + ny) / 2, (at[0] + nz) / 2)
        m.box((8 - w, o[1] - step * .56, o[2] - th), (8 + w, o[1] + step * .56, o[2] + th), 'snare_jaw', (0, 14 - 2 * i, 16, 16 - 2 * i), rot=(math.degrees(ang), 0, 0, o),
            light=15, shade=False)
        at, ang = (nz, ny), ang + .20
    m.save('snare_jaw')

    def core_(d, c, r, w, polar):
        pts = [polar(c, r * .92, math.tau * i / 3 - math.pi / 2) for i in range(3)]
        d.line(pts + pts[:2], fill=255, width=int(w * 1.4), joint='curve')
        for i in range(4):
            a = math.tau * i / 4 + math.pi / 4
            d.polygon([polar(c, r * .42, a - .3), polar(c, r * .08, a), polar(c, r * .42, a + .3)], outline=255, width=w)
    circle_textures('snare_rune', SNARE, 9, 3, core_, 34, runes=20, ticks=60)

    def snare_art(img, cx, cy, u):
        d = ImageDraw.Draw(img)
        P = lambda q, a: (cx + q * u * math.cos(a), cy + q * u * math.sin(a))
        w = max(1, int(u * .10))
        d.ellipse((cx - u, cy - u, cx + u, cy + u), outline=fill(0x5A25B0), width=int(w * 1.5))
        d.ellipse((cx - u * .97, cy - u * .97, cx + u * .97, cy + u * .97), outline=fill(0xC79BFF), width=int(w * .8))
        t = [P(.86, math.tau * i / 3 - math.pi / 2) for i in range(3)]
        d.line(t + t[:2], fill=fill(0x7A3CE0), width=int(w * 1.4), joint='curve')
        d.line(t + t[:2], fill=fill(0xD9BEFF), width=int(w * .7), joint='curve')
        for i in range(4):
            a = math.tau * i / 4 + math.pi / 4
            q = [P(1.02, a - .24), P(.22, a), P(1.02, a + .24)]
            shaded(img, q, 0xFFFFFF, 0xC79BFF, 0x7A3CE0, outline=0x3A1480, width=max(1, w // 4))
        for p in t:
            r = u * .085
            d.ellipse((p[0] - r, p[1] - r, p[0] + r, p[1] + r), fill=fill(0xF0DFFF))
    icon('snare_rune', SNARE, lambda img, n: snare_art(img, n * .5, n * .51, n * .315))
    staff('snare_rune', 'watchers', lambda img, k: snare_art(img, 42 * k, 20 * k, 13 * k))

if __name__ == '__main__':
    fan()
    lash()
    wind()
    snare()
