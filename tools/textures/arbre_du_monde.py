"""Arbre du monde : textures des quatre blocs, cercle, icône et bâton. Designs à nous.

Lancer : python arbre_du_monde.py   (numpy et Pillow)
"""
import math
import random
import numpy as np
from PIL import Image, ImageDraw
from atelier import circle_textures, curve, grid, icon, image, noise, path, ramp, rgb, shaded, staff

COLOR = 0x9FFFC0
S = 32

# ---------------------------------------------------------------- blocs
def block(name, img):
    img.save(path('textures', 'block', name + '.png'))

def bark(seed):
    """Écorce argentée : longues fibres verticales qui se répètent d'un bloc à l'autre."""
    fibre = noise(seed, S, S, (8, 2), 3)
    crack = np.abs(noise(seed + 1, S, S, (5, 1), 2) - .5) * 2
    return np.clip(.15 + .75 * fibre - .55 * np.clip(.22 - crack, 0, 1) / .22, 0, 1)

def blocks():
    k = np.round(bark(301) * 9) / 9
    wood = ramp(k, 0x3B3129, 0x6E5C4A, 0xA08B70, 0xCDBB9A)
    block('world_tree_wood', image(wood))
    x, y = grid(S)
    vein = np.abs(x - .5 - .13 * np.sin(y * math.tau) - .05 * np.sin(y * math.tau * 2 + 1))
    glow = np.clip(1 - vein / .07, 0, 1)
    halo = np.clip(1 - vein / .26, 0, 1) ** 1.5
    sap = wood * (1 - .6 * halo[..., None]) + rgb(0x4FC98A) * .6 * halo[..., None]
    sap = sap * (1 - glow[..., None]) + rgb(0xE6FFE9) * glow[..., None]
    block('world_tree_sap', image(sap))

    # Feuillage : petites feuilles posées de l'ombre vers la lumière, en boucle sur les bords. Les trous gardent un vert sombre.
    rng = random.Random(303)
    tone = np.full((S, S), -1.)
    for i in range(260):
        cx, cy, a = rng.random() * S, rng.random() * S, rng.random() * math.pi
        shade = i / 260 * .75 + rng.random() * .25
        for v in range(S):
            for u in range(S):
                dx, dy = (u - cx + S / 2) % S - S / 2, (v - cy + S / 2) % S - S / 2
                p, q = dx * math.cos(a) + dy * math.sin(a), -dx * math.sin(a) + dy * math.cos(a)
                if (p / 3.1) ** 2 + (q / 1.5) ** 2 < 1:
                    tone[v, u] = shade * (.72 if abs(q) < .45 else 1)
    holes = noise(304, S, S, 6, 2) < .30
    tone[holes] = -1
    leaf = ramp(np.clip(tone, 0, 1), 0x12402E, 0x1F6B45, 0x3FA05C, 0x9BE08A)
    leaf[tone < 0] = rgb(0x0E3325)
    block('world_tree_leaves', image(leaf, (tone >= 0).astype(float)))
    # Fleur : le même feuillage, avec une fleur de lumière à cinq pétales.
    r, t = np.hypot(x - .5, y - .5), np.arctan2(y - .5, x - .5)
    petal = r < .27 + .13 * np.cos(5 * t)
    flower = ramp(r / .4, 0xFFF6C8, 0xFFE08A, 0xF6B6D8, 0xD58AC8)
    bloom = np.where(petal[..., None], flower, leaf)
    block('world_tree_bloom', image(bloom, ((tone >= 0) | petal).astype(float)))

# ---------------------------------------------------------------- arbre dessiné : cercle, icône, bâton
def tree_lines(d, c, r, w, polar):
    """Arbre et racines en miroir, dans un cercle."""
    def go(x, y, a, length, depth):
        ex, ey = x + math.cos(a) * length, y + math.sin(a) * length
        d.line([(x, y), (ex, ey)], fill=255, width=max(1, int(w * (.5 + .45 * depth))))
        if depth:
            for turn in (-.52, .52) if depth < 3 else (-.6, 0, .6):
                go(ex, ey, a + turn, length * .70, depth - 1)
    size = 2.6 * r
    go(c, c + size * .03, -math.pi / 2, size * .14, 3)
    go(c, c + size * .03, math.pi / 2, size * .10, 3)

def circle():
    circle_textures('world_tree', COLOR, 9, 2, tree_lines, 305, runes=27, ticks=54)

def crown(img, n, cx, cy, r, seed, count):
    rng = random.Random(seed)
    d = ImageDraw.Draw(img)
    for i in range(count):
        a, q = rng.random() * math.tau, math.sqrt(rng.random())
        x, y = cx + math.cos(a) * q * r, cy + math.sin(a) * q * r * .62
        s = r * rng.uniform(.16, .27)
        lit = np.clip(.25 + .5 * i / count + .35 * (cy - y) / r, 0, 1)
        col = ramp(np.array([[lit]]), 0x14503A, 0x2F8F58, 0x8BE08A, 0xE4FFC0)[0, 0]
        d.ellipse((x - s, y - s * .8, x + s, y + s * .8), fill=tuple(int(v) for v in col) + (255,))
    for i in range(count // 7):
        a, q = rng.random() * math.tau, math.sqrt(rng.random()) * .9
        x, y, s = cx + math.cos(a) * q * r, cy + math.sin(a) * q * r * .6, r * .035
        d.ellipse((x - s, y - s, x + s, y + s), fill=(255, 240, 180, 255))

def picture(img, n):
    d = ImageDraw.Draw(img)
    ground = .80 * n
    for q, w in ((-.30, .020), (-.17, .03), (.17, .03), (.30, .020)):                     # racines
        pts = curve((.5 * n, ground - .10 * n), ((.5 + q * .5) * n, ground), ((.5 + q) * n, ground + .055 * n))
        d.line(pts, fill=(150, 126, 98, 255), width=int(w * n), joint='curve')
    shaded(img, [(.455 * n, .36 * n), (.545 * n, .36 * n), (.565 * n, .70 * n), (.63 * n, ground + .02 * n), (.37 * n, ground + .02 * n), (.435 * n, .70 * n)],
        0xE2D3B2, 0x9A8468, 0x4A3C30, axis=(1, 0))
    for q in (-.24, -.12, .13, .25):                                                          # branches
        d.line(curve((.5 * n, .52 * n), ((.5 + q * .6) * n, .43 * n), ((.5 + q) * n, .36 * n)), fill=(160, 138, 108, 255), width=int(.026 * n), joint='curve')
    d.line(curve((.5 * n, ground), (.485 * n, .66 * n), (.51 * n, .54 * n), (.497 * n, .42 * n)), fill=(214, 255, 226, 255), width=int(.012 * n), joint='curve')
    crown(img, n, .5 * n, .30 * n, .335 * n, 306, 190)
    for q, h in ((-.36, .72), (.36, .72)):                                                    # deux arbres ordinaires au pied, pour l'échelle
        x, y, s = (.5 + q) * n, (h + .10) * n, .018 * n
        d.line([(x, y), (x, y - 2.4 * s)], fill=(120, 98, 76, 255), width=int(s * .7))
        d.ellipse((x - 1.5 * s, y - 4.6 * s, x + 1.5 * s, y - 1.8 * s), fill=(70, 160, 100, 255))

def head(img, k):
    d = ImageDraw.Draw(img)
    wood, light = (176, 152, 118, 255), (226, 210, 178, 255)
    for pts in (((32, 27), (36, 21), (35, 12)), ((34, 25), (42, 21), (47, 14)), ((36, 28), (45, 28), (52, 24))):
        c = [(x * k, y * k) for x, y in curve(*pts)]
        d.line(c, fill=wood, width=int(2.6 * k), joint='curve')
        d.line([(x - k * .5, y - k * .5) for x, y in c], fill=light, width=int(.9 * k), joint='curve')
    crown(img, 64 * k, 45 * k, 15 * k, 15 * k, 307, 120)
    d.ellipse((41.5 * k, 11.5 * k, 48.5 * k, 18.5 * k), fill=(255, 224, 138, 255))
    d.ellipse((43.2 * k, 13 * k, 46.6 * k, 16.4 * k), fill=(255, 252, 226, 255))

if __name__ == '__main__':
    blocks()
    circle()
    icon('world_tree', COLOR, picture)
    staff('world_tree', 'heartwood_grove', head)
