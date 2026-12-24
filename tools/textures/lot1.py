"""Premier lot de nouveaux sorts (docs/FICHES-SORTS.md) : Grappin runique, Mur levé, Mascaret, Orgue des tempêtes.

Lancer : python lot1.py   (numpy et Pillow). Écrit textures, modèles, cercles, icônes et bâtons. Designs à nous.
"""
import math
import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter
from atelier import (Model, circle_textures, curve, fx_texture, grid, icon, image, luminous, noise, ramp, rgb, shaded, staff)

GRAPPLE, RAMPART, BORE, ORGAN = 0xFFB347, 0xFFC46B, 0x3FB4D0, 0x7FD6FF

# ================================================================ Grappin runique
def grapple():
    x, y = grid(64)
    brushed = noise(1, 64, 64, (4, 32), 3)
    fx_texture('grapple_steel', image(ramp(.15 + .7 * brushed + .15 * np.sin(x * 12), 0x7C8696, 0xC9D1DC, 0xF4F7FB)))
    fx_texture('grapple_rune', image(ramp(np.abs(x - .5) + np.abs(y - .5), 0xFFFFFF, 0xFFE2A8, 0xFFB347, 0xE08320)))
    hook = Model()
    hook.box((6.4, 6.4, -4), (9.6, 9.6, 14), 'grapple_steel', (2, 0, 6, 16))
    hook.box((7, 7, -10), (9, 9, -4), 'grapple_steel', (6, 0, 9, 8))
    hook.box((5.4, 5.4, 1), (10.6, 10.6, 5), 'grapple_rune', light=15)                # noyau de runes
    hook.box((5.8, 5.8, 12), (10.2, 10.2, 15), 'grapple_steel', (8, 0, 12, 4))
    for i in range(3):                                                                 # trois griffes recourbées vers l'arrière
        a = 90 + i * 120
        def claw(p, q, w, tex='grapple_steel', light=0):
            # p, q : (distance à l'axe, z). Une barre de p à q dans le plan de la griffe, puis tournée autour de l'axe.
            mid, d = ((p[0] + q[0]) / 2, (p[1] + q[1]) / 2), math.hypot(q[0] - p[0], q[1] - p[1])
            tilt = math.degrees(math.atan2(q[1] - p[1], q[0] - p[0]))
            r, t = math.radians(a), math.radians(tilt)
            o = (8 + mid[0] * math.cos(r), 8 + mid[0] * math.sin(r), mid[1])
            hook.box((o[0] - d / 2, o[1] - w / 2, o[2] - w / 2), (o[0] + d / 2, o[1] + w / 2, o[2] + w / 2), tex, (0, 0, 16, 5),
                rot=(0, -tilt, a, o), light=light)
        claw((1, -5), (7.5, -6.5), 2.2)
        claw((7, -6.8), (11, -1.5), 2.0)
        claw((10.8, -2), (11, 4), 1.6)
        claw((10.7, 3.6), (9.4, 8), 1.1, 'grapple_rune', 15)
    hook.save('grapple_hook')
    chain = Model()
    n = 14
    step = 48 / n
    for i in range(n):                                                                 # maillons croisés, un sur trois gravé de runes
        z0, z1 = -16 + i * step - (.35 if i else 0), -16 + (i + 1) * step + (.35 if i < n - 1 else 0)
        flat, w, t = i % 2 == 0, 1.25, .42
        tex, light = ('grapple_rune', 15) if i % 3 == 1 else ('grapple_steel', 0)
        def bar(u0, u1, a, b):
            lo, hi = (8 + u0, 8 - t, a), (8 + u1, 8 + t, b)
            if not flat:
                lo, hi = (8 - t, 8 + u0, a), (8 + t, 8 + u1, b)
            chain.box(lo, hi, tex, (3, 0, 7, 8), light=light)
        bar(-w, -w + 2 * t, z0, z1)
        bar(w - 2 * t, w, z0, z1)
        bar(-w + 2 * t, w - 2 * t, z0, z0 + 2 * t)
        bar(-w + 2 * t, w - 2 * t, z1 - 2 * t, z1)
    chain.save('grapple_chain')

    def core(d, c, r, w, polar):
        for i in range(3):
            a = math.tau * i / 3 - math.pi / 2
            pts = [polar(c, r * .12, a)] + [polar(c, r * (.12 + .7 * t), a + 1.25 * t ** 2.2) for t in np.linspace(0, 1, 14)]
            d.line(pts, fill=255, width=int(w * 1.6), joint='curve')
            e = polar(c, r * .82, a + 1.25)
            d.polygon([polar(c, r * .95, a + 1.1), polar(c, r * .62, a + 1.62), (e[0], e[1])], fill=255)
        d.ellipse((c - r * .16, c - r * .16, c + r * .16, c + r * .16), outline=255, width=w)
    circle_textures('runic_grapple', GRAPPLE, 6, 2, core, 11)

    def hook_art(img, n, ox=0, oy=0, k=1.0):
        d = ImageDraw.Draw(img)
        P = lambda *p: [(ox + n * (.5 + (a - .5) * k), oy + n * (.5 + (b - .5) * k)) for a, b in p]
        steel = lambda pts, w: (d.line(pts, fill=(58, 66, 82, 255), width=int(w * n * k * 1.45), joint='curve'),
            d.line(pts, fill=(201, 209, 220, 255), width=int(w * n * k), joint='curve'), d.line([(a - w * n * .18 * k, b - w * n * .22 * k) for a, b in pts], fill=(255, 255, 255, 255), width=max(1, int(w * n * k * .28)), joint='curve'))
        steel(P((.42, .58), (.66, .34)), .062)
        steel(P(*curve((.64, .36), (.80, .30), (.86, .44), (.80, .56))), .05)
        steel(P(*curve((.64, .36), (.70, .20), (.56, .14), (.44, .20))), .05)
        steel(P(*curve((.62, .38), (.74, .42), (.72, .56), (.62, .62))), .042)
        for a, b in P((.80, .575), (.425, .205), (.61, .63)):
            r = .026 * n * k
            d.ellipse((a - r, b - r, a + r, b + r), fill=(255, 226, 168, 255))
        q = P((.565, .435))[0]
        r = .058 * n * k
        d.polygon([(q[0], q[1] - r), (q[0] + r, q[1]), (q[0], q[1] + r), (q[0] - r, q[1])], fill=(255, 179, 71, 255))
        r *= .5
        d.polygon([(q[0], q[1] - r), (q[0] + r, q[1]), (q[0], q[1] + r), (q[0] - r, q[1])], fill=(255, 246, 220, 255))
    def art(img, n):
        d = ImageDraw.Draw(img)
        for i in range(4):
            c = (.385 - i * .083, .615 + i * .083)
            glow = i % 2 == 1
            pts = [(n * (c[0] + a * .7071 - b * .7071), n * (c[1] - a * .7071 - b * .7071)) for a, b in
                [(math.cos(t) * .072, math.sin(t) * (.034 if i % 2 == 0 else .014)) for t in np.linspace(0, math.tau, 40)]]
            d.line(pts, fill=(58, 66, 82, 255), width=int(.034 * n), joint='curve')
            d.line(pts, fill=(255, 179, 71, 255) if glow else (201, 209, 220, 255), width=int(.022 * n), joint='curve')
        hook_art(img, n)
    icon('runic_grapple', GRAPPLE, art)
    staff('runic_grapple', 'watchers', lambda img, k: hook_art(img, 64 * k, 9 * k, -6.5 * k, .78))

# ================================================================ Mur levé
def rampart():
    W, H = 64, 256
    rng = np.random.default_rng(7)
    seams, layout = {}, {}
    for name, rows in (('a', (0, 44, 100, 160, 212, 256)), ('b', (0, 44, 76, 136, 188, 256))):
        x, y = np.arange(W)[None, :] + .5, np.arange(H)[:, None] + .5
        rock = .45 * noise(31 + ord(name), W, H, (5, 20), 4) + .55 * noise(61 + ord(name), W, H, (21, 85), 2)   # grain franc
        rock = np.floor(np.clip((rock - .5) * 1.7 + .5, 0, .999) * 7) / 6
        col = ramp(rock, 0x5B606C, 0x80858F, 0xA2A6AE, 0xC6C9CD)
        edge = np.minimum(x, W - x) * np.ones((H, W))
        for r in rows:
            edge = np.minimum(edge, np.abs(y - r) * np.ones((H, W)))
        up = np.min([np.where(y - r >= 0, y - r, 999) for r in rows], axis=0) * np.ones((H, W))
        col += (np.clip(1 - np.abs(up - 6) / 3, 0, 1) * 34 - np.clip(1 - np.abs(edge - 5) / 3, 0, 1) * 18)[..., None]
        for i in range(len(rows) - 1):
            col[rows[i]:rows[i + 1]] *= rng.uniform(.9, 1.08)
        joint = np.clip((3.6 - edge) / 1.2, 0, 1)
        col = col * (1 - joint[..., None]) + rgb(0x4A3A22) * joint[..., None]
        line = np.clip((3.0 - edge) / 1.4, 0, 1)
        halo = np.asarray(Image.fromarray((line * 255).astype('uint8')).filter(ImageFilter.GaussianBlur(3.2)), float) / 255
        glow_a = np.clip(line * .95 + halo * .55, 0, 1)
        glow_c = ramp(line, 0xFF7A14, 0xFFA63A, 0xFFDF92)
        # Frise de runes au sommet
        r = Image.new('L', (W * 4, H * 4))
        d = ImageDraw.Draw(r)
        P = lambda *p: [(a * 4, b * 4) for a, b in p]
        if name == 'a':
            d.line(P((18, 34), (18, 14), (32, 24), (46, 14), (46, 34)), fill=255, width=14, joint='curve')
        else:
            d.line(P((32, 10), (46, 22), (32, 34), (18, 22), (32, 10)), fill=255, width=14, joint='curve')
            d.line(P((32, 18), (32, 27)), fill=255, width=14)
        rune = np.asarray(r.resize((W, H), Image.LANCZOS), float) / 255
        rh = np.asarray(r.resize((W, H), Image.LANCZOS).filter(ImageFilter.GaussianBlur(3)), float) / 255
        glow_c = glow_c * (1 - rune[..., None]) + rgb(0xFFF6DC) * rune[..., None]
        glow_a = np.clip(glow_a + rune + rh * .8, 0, 1)
        seams[name] = (col, glow_c, glow_a)
        layout[name] = rows
    for stage in range(3):
        for name, (col, gc, ga) in seams.items():
            c, a = col.copy(), ga.copy()
            if stage:
                m = Image.new('L', (W * 4, H * 4))
                d = ImageDraw.Draw(m)
                rr = np.random.default_rng(90 + ord(name))
                for _ in range(3 + 4 * (stage - 1)):                                   # fissures qui se ramifient
                    p, ang = [rr.uniform(8, 56), rr.uniform(40, 240)], rr.uniform(0, math.tau)
                    for s in range(9 + 4 * stage):
                        q = [p[0] + math.cos(ang) * 9, p[1] + math.sin(ang) * 9]
                        d.line([p[0] * 4, p[1] * 4, q[0] * 4, q[1] * 4], fill=255, width=int((3 + 3 * stage) * (1 - s / 24)))
                        if rr.random() < .3:
                            b = ang + rr.choice((-1, 1)) * 1.1
                            d.line([q[0] * 4, q[1] * 4, (q[0] + math.cos(b) * 11) * 4, (q[1] + math.sin(b) * 11) * 4], fill=255, width=4 + stage)
                        ang += rr.uniform(-.7, .7)
                        p = q
                crack = np.asarray(m.resize((W, H), Image.LANCZOS), float) / 255
                c = c * (1 - .85 * crack[..., None]) + rgb(0x17130F) * (.85 * crack[..., None])
                a *= (1 - crack) * (1 - .3 * stage)
            fx_texture(f'rampart_{name}{stage}', image(c))
            fx_texture(f'rampart_{name}{stage}_glow', image(gc, a))
    for stage in range(3):
        for name in 'ab':
            m = Model()
            t, g = f'rampart_{name}{stage}', f'rampart_{name}{stage}_glow'
            # Une colonne de 1 x 4 x 1 blocs, réduite de 4 à 3 en hauteur (la pose l'étire) : un noyau, dont la lumière passe
            # entre des pierres en relief. Une colonne sur deux est plus basse : le haut du mur est crénelé.
            low = 0 if name == 'a' else 3
            y = lambda v: 32 - low - v * (48 - low) / 256
            q = lambda u0, v0, u1, v1: (u0 / 4, v0 / 16, u1 / 4, v1 / 16)
            m.box((.9, -16, .9), (15.1, y(3), 15.1), t, (0, 0, 16, 16))
            for a, b in zip(layout[name], layout[name][1:]):
                out = (.55, 0, .35, .1, .45)[layout[name].index(a)]                    # chaque pierre avance plus ou moins
                side = q(3, a + 3, 61, b - 3)
                m.box((.55, y(b - 3), out), (15.45, y(a + (3 if a else 0)), 16 - out), t, side, up=(t, (3, 1, 13, 2.4)), down=(t, (3, 1, 13, 2.4)))
            for z, f in ((.8, 'north'), (15.2, 'south')):
                m.box((0, -16, z), (16, y(0), z), g, faces=(f,), light=15, shade=False)
            m.box((.45, -16, .8), (.45, y(0), 15.2), g, faces=('west',), light=15, shade=False)
            m.box((15.55, -16, .8), (15.55, y(0), 15.2), g, faces=('east',), light=15, shade=False)
            # La rune du sommet est gravée sur la pierre du haut.
            for z, f in ((.46, 'north'), (15.54, 'south')):
                m.box((2, y(40), z), (14, y(6), z), g, q(8, 6, 56, 40), faces=(f,), light=15, shade=False)
            m.save(f'rampart_{name}{stage}')

    def core(d, c, r, w, polar):
        s = r * .62
        for row in range(4):                                                           # un pan de mur crénelé
            y = c - s * .6 + row * s * .45
            d.line([(c - s, y), (c + s, y)], fill=255, width=w)
            for i in range(5):
                xx = c - s + (i + (row % 2) * .5) * s / 2
                if row < 3 and xx <= c + s:
                    d.line([(xx, y), (xx, y + s * .45)], fill=255, width=w)
        d.line([(c - s, c - s * .6), (c - s, c + s * .75)], fill=255, width=w)
        d.line([(c + s, c - s * .6), (c + s, c + s * .75)], fill=255, width=w)
        for i in (-1, 0, 1):
            d.rectangle((c + i * s * .8 - s * .2, c - s * .95, c + i * s * .8 + s * .2, c - s * .6), outline=255, width=w)
    circle_textures('raised_rampart', RAMPART, 8, 2, core, 12, runes=16, ticks=32)

    def wall(img, x0, y0, u, cols, rows):
        d = ImageDraw.Draw(img)
        d.rectangle((x0 - u * .08, y0 - u * .5, x0 + cols * u + u * .08, y0 + rows * u * .62 + u * .08), fill=(0, 0, 0, 0))
        for i in range(cols):
            if i % 2 == 0:
                shaded(img, [(x0 + i * u, y0 - u * .5), (x0 + (i + 1) * u, y0 - u * .5), (x0 + (i + 1) * u, y0), (x0 + i * u, y0)], 0xC8CCD4, 0x8E939C, outline=0xFFC46B, width=max(1, int(u * .1)))
        for j in range(rows):
            for i in range(-1, cols):
                a, b = max(0, i + (j % 2) * .5), min(cols, i + 1 + (j % 2) * .5)
                if b <= a:
                    continue
                y = y0 + j * u * .62
                shaded(img, [(x0 + a * u, y), (x0 + b * u, y), (x0 + b * u, y + u * .62), (x0 + a * u, y + u * .62)],
                    *((0xBFC3CB, 0x8E939C) if (i + j) % 2 else (0xA7ACB5, 0x767B86)), outline=0xFFC46B, width=max(1, int(u * .1)))
    def art(img, n):
        wall(img, n * .2, n * .36, n * .12, 5, 5)
        d = ImageDraw.Draw(img)
        d.line([(n * .44, n * .60), (n * .44, n * .47), (n * .5, n * .53), (n * .56, n * .47), (n * .56, n * .60)], fill=(255, 246, 220, 255), width=int(n * .022), joint='curve')
        rr = np.random.default_rng(5)
        for i in range(9):                                                             # mottes au pied
            cx, s = n * (.16 + .085 * i), n * rr.uniform(.02, .042)
            cy = n * (.775 + rr.uniform(-.02, .02))
            shaded(img, [(cx - s, cy + s * .6), (cx - s * .6, cy - s * .7), (cx + s * .5, cy - s * .8), (cx + s, cy + s * .5)], 0x9A7B52, 0x54402A)
    icon('raised_rampart', RAMPART, art)
    def head(img, k):
        a = Image.new('RGBA', (22 * k, 22 * k))
        wall(a, 2.5 * k, 5.2 * k, 5.6 * k, 3, 4)
        a = a.rotate(-45, expand=True, resample=Image.BICUBIC)
        img.alpha_composite(a, (int(29.5 * k), int(3 * k)))
    staff('raised_rampart', 'thunder_lance', head)

# ================================================================ Mascaret
def bore():
    W, H = 256, 512
    x, y = grid(W, H)                                                                  # y : 0 en haut (crête), 1 au pied
    warp = noise(3, W, H, (4, 4), 4) - .5
    flow = noise(4, W, H, (16, 3), 5)                                                  # filets d'eau qui montent
    flow = np.roll(flow, 0, 0) + .25 * warp
    fine = noise(5, W, H, (32, 6), 3)
    body = ramp(np.clip(1.02 - y + .22 * (flow - .5), 0, 1), 0x0C4460, 0x146083, 0x1F7FA6, 0x3FA9C8, 0x66D3E8, 0xA8F0F6)
    body += ((np.clip(flow - .56, 0, 1) * 260) + (np.clip(fine - .62, 0, 1) * 150))[..., None]
    foam = np.clip((.20 - y + .16 * (noise(6, W, H, (8, 8), 5) - .45) * 2) / .07, 0, 1)
    lace = np.clip(1 - np.abs(noise(7, W, H, (10, 10), 3) - .5) / .035, 0, 1) * np.clip((.52 - y) / .3, 0, 1) * .8
    white = np.clip(foam + lace, 0, 1)
    front = body * (1 - white[..., None]) + rgb(0xF4FEFF) * white[..., None]
    fish = Image.new('L', (W, H))
    d = ImageDraw.Draw(fish)
    for cx, cy, s, a in ((60, 300, 26, -.5), (170, 360, 34, -.35), (120, 430, 22, -.6), (215, 250, 18, -.4)):  # poissons d'ombre
        P = lambda u, v: (cx + s * (u * math.cos(a) - v * math.sin(a)), cy + s * (u * math.sin(a) + v * math.cos(a)))
        d.polygon([P(math.cos(t), .36 * math.sin(t)) for t in np.linspace(0, math.tau, 30)], fill=150)
        d.polygon([P(-.8, 0), P(-1.5, -.42), P(-1.3, 0), P(-1.5, .42)], fill=150)
        d.polygon([P(.1, -.3), P(-.3, -.62), P(-.35, -.25)], fill=150)
    f = np.asarray(fish.filter(ImageFilter.GaussianBlur(1.6)), float)[..., None] / 255
    front = front * (1 - f) + rgb(0x062C42) * f
    fx_texture('tidal_front', image(front, np.clip(.86 + .14 * white, 0, 1)))
    back = ramp(np.clip(1 - y + .25 * (flow - .5), 0, 1), 0x0C4460, 0x14678B, 0x2C93B4, 0x57C3DA) + (np.clip(flow - .58, 0, 1) * 220)[..., None]
    bw = np.clip((.16 - y + .3 * (noise(8, W, H, (8, 8), 5) - .45)) / .09, 0, 1)
    fx_texture('tidal_back', image(back * (1 - bw[..., None]) + rgb(0xF4FEFF) * bw[..., None], np.clip(.88 + .12 * bw, 0, 1)))
    fx, fy = grid(128)
    lump = noise(9, 128, 128, (6, 6), 5)
    fx_texture('tidal_foam', image(ramp(lump * 1.3 - .15, 0x9FDDE8, 0xDDF7FA, 0xFFFFFF)))
    r = np.hypot(fx - .5, fy - .5) * 2
    edge = np.clip((.82 + .3 * (noise(10, 128, 128, (5, 5), 4) - .5) - r) / .1, 0, 1)
    rim = np.clip(1 - np.abs(edge - .5) * 2, 0, 1)
    shine = np.clip(noise(12, 128, 128, (4, 10), 3) - .55, 0, 1) * 3
    fx_texture('tidal_wet', image(ramp(shine + rim * .6, 0x15536E, 0x3FA9C8, 0xD8FBFF), edge * (.42 + .3 * shine) + rim * .35))

    m = Model()
    def sheet(points, tex, thick=.7):
        """Lame d'eau courbe : une plaque par segment ; la texture suit la courbe (points donnés du haut vers le pied)."""
        L = [math.dist(points[i], points[i + 1]) for i in range(len(points) - 1)]
        s = 0
        for i, l in enumerate(L):
            (z0, y0), (z1, y1) = points[i], points[i + 1]
            y0, y1 = y0 - 11, y1 - 11                                                  # le sol est à y = -11 (19 px sous le centre)
            o = (8, (y0 + y1) / 2, (z0 + z1) / 2)
            tilt = math.degrees(math.atan2(z0 - z1, y0 - y1))
            v0, v1 = 16 * s / sum(L), 16 * (s + l) / sum(L)
            m.box((0, o[1] - l / 2 - .25, o[2] - thick / 2), (16, o[1] + l / 2 + .25, o[2] + thick / 2), tex, (0, v0, 16, v1), rot=(tilt, 0, 0, o), faces=('north', 'south'), shade=False)
            s += l
    # Profil (z, y), avant = z bas : la lèvre retombe devant, le creux, puis le pied ; et le dos en pente douce.
    lip = curve((-11, 29), (-9.5, 34), (-4, 37.6), (3, 37), (8, 32.5), (10.6, 26), (11, 18), (9, 9), (5, 2), (1, -1), n=2)
    sheet(lip, 'tidal_front')
    sheet(curve((-7, 36.2), (0, 39.6), (8, 38), (15, 31), (20.5, 21), (25.5, 10), (31, -1), n=2), 'tidal_back')
    rng = np.random.default_rng(3)
    for i in range(6):                                                                 # rouleau d'écume au pied et sur la lèvre
        x0 = i * 16 / 6
        for z, yy, s in ((rng.uniform(-3, 0), 0, rng.uniform(3, 4.4)), (rng.uniform(-11.5, -9.5), 27.5 + rng.uniform(-1.5, 1), rng.uniform(2, 3.2))):
            yy -= 11
            o = (8, yy + s / 2, z + s / 2)
            m.box((x0, yy, z), (x0 + 16 / 6, yy + s, z + s), 'tidal_foam', (i * 2.6, 0, i * 2.6 + 2.6, 4), rot=(rng.uniform(0, 90), 0, 0, o), faces=('north', 'south', 'up', 'down'), shade=False)
    m.save('tidal_wave')
    Model().box((0, 8, 0), (16, 8, 16), 'tidal_wet', faces=('up',), shade=False).save('tidal_wet')

    def core(d, c, r, w, polar):
        for j in range(3):                                                             # trois vagues qui déferlent
            s, oy = r * .5, c + r * (.5 - j * .42)
            for i in (-1, 0, 1):
                ox = c + i * s * .95 + (j % 2) * s * .4 - s * .2
                if math.hypot(ox - c, oy - c) > r * .74:
                    continue
                d.line(curve((ox - s * .6, oy), (ox - s * .15, oy - s * .12), (ox + s * .18, oy - s * .5), (ox - s * .1, oy - s * .62), (ox - s * .22, oy - s * .42)), fill=255, width=int(w * 1.3), joint='curve')
                d.line(curve((ox + s * .18, oy - s * .5), (ox + s * .3, oy - s * .15), (ox + s * .55, oy)), fill=255, width=int(w * 1.3), joint='curve')
    circle_textures('tidal_bore', BORE, 7, 3, core, 13, runes=20)

    def wave(img, n, k=1.0, ox=0, oy=0):
        P = lambda *p: [(ox + n * a * k, oy + n * b * k) for a, b in p]
        shell = curve((.10, .80), (.13, .56), (.26, .34), (.46, .22), (.66, .24), (.80, .36), (.83, .50), (.77, .58))
        hollow = curve((.77, .58), (.74, .48), (.64, .42), (.53, .46), (.49, .58), (.56, .72), (.74, .79), (.90, .80))
        shaded(img, P(*shell, *hollow, (.10, .80)), 0xA8F0F6, 0x3FA9C8, 0x1F7FA6, 0x0F5674)
        d = ImageDraw.Draw(img)
        for t, w, c in ((.30, .016, (168, 240, 246, 255)), (.62, .012, (102, 211, 232, 255))):
            line = [(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t) for a, b in zip(
                curve((.13, .78), (.2, .52), (.34, .34), (.5, .27), (.66, .3), (.76, .4)), curve((.52, .76), (.46, .62), (.46, .5), (.54, .42), (.64, .39), (.72, .44)))]
            d.line(P(*line), fill=c, width=int(w * n * k), joint='curve')
        d.line(P(*shell[-120:]), fill=(244, 254, 255, 255), width=int(.045 * n * k), joint='curve')
        for a, b, r in ((.30, .29, .035), (.42, .215, .045), (.55, .195, .05), (.68, .215, .05), (.79, .30, .05), (.845, .42, .045), (.83, .53, .04), (.77, .61, .03)):
            q = P((a, b))[0]
            r *= n * k
            d.ellipse((q[0] - r, q[1] - r, q[0] + r, q[1] + r), fill=(244, 254, 255, 255))
        for a, b, r in ((.88, .22, .014), (.93, .34, .011), (.72, .12, .013), (.70, .66, .012), (.80, .69, .010), (.58, .10, .009)):
            q = P((a, b))[0]
            r *= n * k
            d.ellipse((q[0] - r, q[1] - r, q[0] + r, q[1] + r), fill=(216, 251, 255, 255))
        d.line(P((.08, .815), (.92, .815)), fill=(244, 254, 255, 255), width=int(.03 * n * k))
    icon('tidal_bore', BORE, lambda img, n: wave(img, n, .92, n * .035, n * .05))
    def head(img, k):
        a = Image.new('RGBA', (26 * k, 26 * k))
        wave(a, 26 * k)
        a = a.rotate(-28, resample=Image.BICUBIC)
        img.alpha_composite(a, (32 * k, 6 * k))
    staff('tidal_bore', 'mana_bulwark', head)

# ================================================================ Orgue des tempêtes
def bolt_mask(seed, w, h, k=4):
    """Éclair ramifié : un tronc en zigzag du haut vers le bas, et des branches."""
    rng = np.random.default_rng(seed)
    m = Image.new('L', (w * k, h * k))
    d = ImageDraw.Draw(m)
    def walk(x, y, end, width, drift, sway):
        p = (x, y)
        while p[1] < end:
            q = (float(np.clip(p[0] + drift + rng.uniform(-1, 1) * sway, w * .06, w * .94)), p[1] + rng.uniform(.03, .065) * h)
            if drift == 0:
                q = (q[0] + (w / 2 - q[0]) * min(1, max(0, (q[1] / h - .6) / .4)) ** 1.5, q[1])
            d.line([p[0] * k, p[1] * k, q[0] * k, q[1] * k], fill=255, width=max(1, int(width * k)), joint='curve')
            if drift == 0 and rng.random() < .55 and q[1] < h * .85:
                walk(q[0], q[1], min(h * .97, q[1] + rng.uniform(.10, .28) * h), width * .45, rng.choice((-1, 1)) * w * .07, w * .05)
            p = q
    walk(w / 2, 0, h, w * .035, 0, w * .13)
    return m.resize((w, h), Image.LANCZOS)

def light_from(mask, blur1, blur2, inner, outer):
    core = np.asarray(mask, float) / 255
    n1 = np.asarray(mask.filter(ImageFilter.GaussianBlur(blur1)), float) / 255
    n2 = np.asarray(mask.filter(ImageFilter.GaussianBlur(blur2)), float) / 255
    halo = np.clip(n1 * 1.2 + n2 * 1.3, 0, .8)
    a = np.clip(core + halo * (1 - core), 0, 1)
    c = (rgb(inner) * core[..., None] + rgb(outer) * (halo * (1 - core))[..., None]) / np.maximum(a, 1e-4)[..., None]
    return image(np.where(a[..., None] > .002, c, rgb(outer)), np.where(a > .012, a, 0))

def organ():
    W, H = 128, 512
    x, y = grid(W, H)
    metal = noise(21, W, H, (6, 24), 4)
    sheen = np.exp(-((x - .38) / .10) ** 2) * .55 + np.exp(-((x - .72) / .05) ** 2) * .22
    for lit in (0, 1):
        col = ramp(.12 + .30 * metal + sheen, 0x2B3140, 0x4A5367, 0x6E7A92, 0xAEBBD2, 0xE9F0FF)
        for v, w in ((.05, .016), (.30, .012), (.55, .012), (.72, .02), (.95, .02)):   # bagues
            t = np.clip(1 - np.abs(y - v) / w, 0, 1)[..., None]
            col = col * (1 - t) + ramp(np.clip(1 - np.abs(y - v) / w, 0, 1) * (.4 + sheen), 0x2B3140, 0xC3CEE4, 0xFFFFFF) * t
        if lit:
            col = col * .55 + rgb(0x7FD6FF) * .45 + 25
        fx_texture(f'organ_pipe{lit}', image(col))
    gx, gy = grid(64)
    r = np.hypot(gx - .5, gy - .5) * 2
    fx_texture('organ_mouth0', image(ramp(np.abs(gx - .5) * 2, 0xCDF3FF, 0x7FD6FF, 0x2F86C4)))
    fx_texture('organ_mouth1', image(ramp(np.abs(gx - .5) * 2, 0xFFFFFF, 0xF2FBFF, 0xA9E6FF)))
    # Colonne de runes le long du tuyau
    m = Image.new('L', (64 * 4, 512 * 4))
    d = ImageDraw.Draw(m)
    import random
    from atelier import glyph
    g = random.Random(77)
    for i in range(6):
        cy = 512 * 4 * (.10 + i * .105)
        d.line([(128 + a * 62, cy + b * 70) for a, b in glyph(g)], fill=255, width=22, joint='curve')
    m = m.resize((64, 512), Image.LANCZOS)
    fx_texture('organ_runes0', light_from(m, 3, 7, 0xBFEBFF, 0x5AA8E0))
    fx_texture('organ_runes1', light_from(m, 3, 9, 0xFFFFFF, 0xB48CFF))
    for lit in (0, 1):
        p = Model()
        t, mo, ru = f'organ_pipe{lit}', f'organ_mouth{lit}', f'organ_runes{lit}'
        e = 11 if lit else 0
        c = (8, 0, 8)
        p.round(1, c, 2.2, -16, -12, t, (0, 14.5, 16, 16), light=e)
        p.round(1, c, 3.6, -12, -9, t, (0, 13.5, 16, 14.5), light=e)
        p.round(1, c, 5.0, -9, -6.5, t, (0, 12.5, 16, 13.5), light=e)
        p.round(1, c, 6.0, -6.5, 30, t, (0, 0, 16, 12.5), light=e)
        p.round(1, c, 6.7, 29, 31.2, t, (0, .6, 16, 1.1), light=e)                       # couronne
        p.round(1, c, 6.6, -7, -5.6, t, (0, 11.2, 16, 11.8), light=e)
        p.round(1, c, 6.5, 11, 12, t, (0, 4.6, 16, 5.0), light=e)
        p.round(1, c, 4.6, 31.1, 31.6, mo, cap=mo, light=15, shade=False)                # souffle bleu dans le tuyau
        p.box((4.2, -3.2, 1.6), (11.8, .4, 3), mo, light=15, shade=False)                 # bouche
        p.box((3.4, .4, .6), (12.6, 1.6, 3), t, (0, 2, 16, 3), rot=(-18, 0, 0, (8, 1, 2)), light=e)
        p.box((3.4, -4.4, .9), (12.6, -3.2, 3), t, (0, 2, 16, 3), light=e)
        p.box((5, 3, 1.85), (11, 28, 1.85), ru, (0, 0, 16, 12), faces=('north',), light=15, shade=False)
        p.save(f'organ_pipe{lit}')
    for i, seed in enumerate((41, 58)):
        fx_texture(f'tempest_bolt{i}', light_from(bolt_mask(seed, 192, 512), 4, 13, 0xFFFFFF, 0xA66BFF))
        b = Model()
        for a in (0, 90):
            b.box((-1, -16, 8), (17, 32, 8), f'tempest_bolt{i}', rot=(0, a, 0, (8, 8, 8)), faces=('north', 'south'), light=15, shade=False)
        b.save(f'tempest_bolt{i}')
    # Nuage en spirale
    n = 384
    cx, cy = grid(n)
    r, th = np.hypot(cx - .5, cy - .5) * 2, np.arctan2(cy - .5, cx - .5)
    puff = noise(23, n, n, (7, 7), 6)
    arms = .5 + .5 * np.cos(3 * th + 7.5 * np.log(r + .12) + 2.2 * (puff - .5))
    dens = np.clip(.35 + .75 * arms + .9 * (puff - .5), 0, 1) * np.clip((1 - r) / .3, 0, 1) * np.clip(r / .10, .35, 1)
    lightning = np.clip(arms * 1.3 - .75, 0, 1) * np.exp(-(r / .55) ** 2)
    col = ramp(np.clip(.15 + .8 * puff * (.4 + .6 * arms), 0, 1), 0x171A2A, 0x2A2F45, 0x474E70, 0x7C86B4)
    col = col * (1 - lightning[..., None] * .85) + rgb(0x9D7BFF) * (lightning[..., None] * .85) + (np.exp(-(r / .13) ** 2) * 200)[..., None]
    fx_texture('tempest_cloud', image(col, np.clip(dens * 1.15, 0, .94)))
    Model().box((-16, 8, -16), (32, 8, 32), 'tempest_cloud', faces=('up', 'down'), light=9, shade=False).save('tempest_cloud')
    # Partition de lumière : un ruban circulaire de cinq lignes et de notes
    w, h = 1024, 96
    s = Image.new('L', (w * 4, h * 4))
    d = ImageDraw.Draw(s)
    for i in range(5):
        d.line([(0, (20 + i * 14) * 4), (w * 4, (20 + i * 14) * 4)], fill=190, width=7)
    notes = random.Random(4)
    for i in range(18):
        nx, row = (30 + i * 57) * 4, notes.randint(0, 8)
        ny = (76 - row * 7) * 4
        d.ellipse((nx - 30, ny - 21, nx + 30, ny + 21), fill=255)
        up = row < 5
        d.line([(nx + (27 if up else -27), ny), (nx + (27 if up else -27), ny + (-130 if up else 130))], fill=255, width=10)
        if i % 3 == 0:
            e = ny + (-130 if up else 130)
            d.line([(nx + (27 if up else -27), e), (nx + (70 if up else 16), e + (45 if up else -45))], fill=255, width=14)
        if i % 6 == 5:
            d.line([(nx + 110, 80), (nx + 110, 76 * 4)], fill=220, width=9)
    fx_texture('tempest_score', light_from(s.resize((w, h), Image.LANCZOS), 2, 5, 0xF4FBFF, 0x6FB8FF))
    ring = Model()
    parts = 20
    for i in range(parts):
        half = math.tan(math.pi / parts) * 23
        ring.box((8 - half, 4, -15), (8 + half, 12, -15), 'tempest_score', (16 - 16 * (i + 1) / parts, 0, 16 - 16 * i / parts, 16), rot=(0, 360 * i / parts, 0, (8, 8, 8)), faces=('north',), light=15, shade=False)
        ring.box((8 - half, 4, -15), (8 + half, 12, -15), 'tempest_score', (16 - 16 * i / parts, 0, 16 - 16 * (i + 1) / parts, 16), rot=(0, 360 * i / parts, 0, (8, 8, 8)), faces=('south',), light=15, shade=False)
    ring.save('tempest_score')

    def staves(d, c, k, w, polar):                                                      # l'anneau est une portée circulaire
        size = 512
        rg = random.Random(9)
        for i in range(1, 5):
            r = (.398 + .064 * i / 5) * size * k
            d.ellipse((c - r, c - r, c + r, c + r), outline=170, width=max(1, w // 2))
        for i in range(24):
            a = math.tau * i / 24
            q, up = rg.randint(1, 4), rg.random() < .5
            p = polar(c, (.398 + .064 * q / 5) * size * k, a)
            e = .0075 * size * k
            d.ellipse((p[0] - e, p[1] - e, p[0] + e, p[1] + e), fill=255)
            d.line([polar(c, (.398 + .064 * q / 5) * size * k, a + .013), polar(c, (.398 + .064 * (q + (2 if up else -2)) / 5) * size * k, a + .013)], fill=255, width=max(1, w * 2 // 3))
    def core(d, c, r, w, polar):
        for i in range(9):                                                             # neuf tuyaux en éventail, et l'éclair
            a = math.radians(-90 + (i - 4) * 17)
            l = .88 - .05 * abs(i - 4)
            d.line([polar(c, r * .30, a), polar(c, r * l, a)], fill=255, width=int(w * 2.2))
        z = r * .8
        d.polygon([(c + z * .12, c - z * .1), (c - z * .28, c + z * .42), (c - z * .02, c + z * .42), (c - z * .16, c + z * .98), (c + z * .30, c + z * .30), (c + z * .04, c + z * .30)], fill=255)
    circle_textures('tempest_organ', ORGAN, 9, 4, core, 14, ring=staves)

    def pipes(img, n, k=1.0, ox=0, oy=0, count=5):
        d = ImageDraw.Draw(img)
        P = lambda a, b: (ox + n * a * k, oy + n * b * k)
        u = .105
        for i in range(count):
            q = i - (count - 1) / 2
            xx, top = .5 + q * u * 1.12, .22 + .055 * abs(q) ** 1.4
            a, b = xx - u * .42, xx + u * .42
            shaded(img, [P(a, top), P(b, top), P(b, .62), P(xx + u * .1, .74), P(xx - u * .1, .74), P(a, .62)], 0x3A4254, 0x8D99B2, 0xF2F6FF, 0x8D99B2, 0x4A5367, axis=(1, 0), outline=0x1C2130, width=max(1, int(.008 * n * k)))
            d.rectangle((*P(a + .006, top - .012), *P(b - .006, top + .022)), fill=(233, 240, 255, 255))
            d.ellipse((*P(a + .012, top - .026), *P(b - .012, top + .008)), fill=(127, 214, 255, 255))
            d.rectangle((*P(a + .016, .545), *P(b - .016, .585)), fill=(168, 230, 255, 255))
    def art(img, n):
        pipes(img, n, 1, 0, n * .10)
        d = ImageDraw.Draw(img)
        z = [(.60, .08), (.36, .50), (.49, .50), (.38, .92), (.68, .42), (.53, .42), (.70, .08)]
        d.polygon([(a * n, b * n) for a, b in z], fill=(255, 255, 255, 255))
        d.line([(a * n, b * n) for a, b in z + z[:2]], fill=(166, 107, 255, 255), width=int(.014 * n), joint='curve')
    icon('tempest_organ', 0x8FA8FF, art)
    def head(img, k):
        a = Image.new('RGBA', (30 * k, 30 * k))
        pipes(a, 30 * k, 1.45, -6.7 * k, -3.5 * k, 3)
        a = a.rotate(-45, resample=Image.BICUBIC)
        img.alpha_composite(a, (28 * k, 6 * k))
    staff('tempest_organ', 'abyss_orb', head)

if __name__ == '__main__':
    grapple()
    rampart()
    bore()
    organ()
