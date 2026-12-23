"""Deuxième passage sur des sorts qui se voyaient mal : Floraison, Bourrasque, Braise, Jet doré, Tir écarlate, Tranche-horizon.

Lancer : python visuels.py [bloom gust ember golden scarlet horizon sceaux rafale trace secteur faille sillage]   (numpy et Pillow). Écrit des textures et des modèles nouveaux, rien d'autre. Dessins à nous.
"""
import math
import sys
import numpy as np
from atelier import Model, fx_texture, grid, image, noise, ramp

FLAT = dict(light=15, shade=False)
HALF = 70    # demi-angle de Tranche-horizon, en degrés

# ================================================================ Floraison : un pétale de lumière, la pointe en haut
def bloom():
    x, y = grid(128, 192)
    u, v = (x - .5) * 2, 1 - y                                                                    # v : 0 à la base, 1 à la pointe
    wide = .16 + .80 * np.sin(np.clip(v, 0, 1) ** .8 * math.pi) ** .9 * (1 - .25 * v)
    notch = .10 * np.exp(-(u / .16) ** 2)                                                         # la pointe est un peu fendue
    d = np.minimum(wide - np.abs(u), (.97 - notch - v) * 1.6)
    inside = np.clip(d * 22, 0, 1)
    rim = np.exp(-(np.clip(d, 0, 1) / .07) ** 2) * inside
    veins = sum(np.exp(-((u - k * wide * .8) / .022) ** 2) for k in (-.75, -.38, 0, .38, .75)) * np.clip(1.15 - v, 0, 1)
    k = np.clip(v * 1.05 + .10 * noise(601, 128, 192, (4, 5), 3) - .05, 0, 1)
    c = ramp(k, 0x3FA65A, 0x9CE08C, 0xFFC4E0, 0xFF8FC4)
    white = np.clip(rim * .85 + veins * .35, 0, 1)[..., None]
    fx_texture('bloom_petal', image(c + (255 - c) * white, inside * np.clip(.74 + .26 * rim + .25 * veins, 0, 1)))
    # Le pied du pétale est à l'origine : il pivote autour de lui.
    Model().box((-4, 8, 8), (20, 32, 8), 'bloom_petal', faces=('north', 'south'), **FLAT).save('bloom_petal')

# ================================================================ Bourrasque : un anneau de vent, de face, en trois états
def gust():
    x, y = grid(256)
    dx, dy = (x - .5) * 2, (y - .5) * 2
    r, a = np.hypot(dx, dy), np.arctan2(dy, dx) / math.tau + .5
    turn = (a + .32 * r) % 1                                                                      # les filets tournent en s'écartant
    n = noise(611, 512, 256, (6, 14), 4)
    s = n[np.clip(r * 255, 0, 255).astype(int), np.clip(turn * 511, 0, 511).astype(int)]
    band = np.exp(-((r - .78) / .17) ** 2) * np.clip((1 - r) * 12, 0, 1)
    for name, cut, force in (('a', .40, 1.), ('b', .47, .8), ('c', .54, .55)):
        k = np.clip((s - cut) * 5, 0, 1) * band
        edge = np.exp(-((r - .90) / .02) ** 2) * np.clip((s - cut + .10) * 5, 0, 1)
        k = np.clip(k + .8 * edge, 0, 1)
        fx_texture('gust_ring_' + name, image(ramp(k, 0xA9D8C6, 0xE4F6EE, 0xFFFFFF), k * force))
        Model().box((-16, -16, 8), (32, 32, 8), 'gust_ring_' + name, faces=('north', 'south'), **FLAT).save('gust_ring_' + name)

    # Le souffle vu de côté : deux plans croisés dans l'axe, la pointe au bâton. Le lanceur les voit par la tranche : rien ne le gêne.
    x, y = grid(256, 128)
    h = (y - .5) * 2
    wide = .10 + .88 * x
    n = noise(612, 256, 128, (3, 12), 4)
    fan = n[np.clip((h / wide * .5 + .5) * 127, 0, 127).astype(int), (x * 255).astype(int)]         # les filets suivent l'ouverture du cône
    soft_edge = np.clip((1 - np.abs(h) / wide) * 3.5, 0, 1) * np.clip(x * 8, 0, 1) * np.clip((1 - x) * 4, 0, 1)
    for name, cut, force in (('a', .42, .90), ('b', .49, .72), ('c', .56, .50)):
        k = np.clip((fan - cut) * 6, 0, 1) * soft_edge
        img = image(ramp(k, 0xA9D8C6, 0xE4F6EE, 0xFFFFFF), k * force)
        fx_texture('gust_jet_' + name, img)
        fx_texture('gust_jet_top_' + name, img.transpose(5))
        m = Model()
        m.box((8, -16, -16), (8, 32, 32), 'gust_jet_' + name, faces=('east', 'west'), west=('gust_jet_' + name, (16, 0, 0, 16)), **FLAT)
        m.box((-16, 8, -16), (32, 8, 32), 'gust_jet_top_' + name, faces=('up', 'down'), up=('gust_jet_top_' + name, (0, 16, 16, 0)), **FLAT)
        m.save('gust_jet_' + name)

# ================================================================ Braise : la boule de feu, tournée vers chacun
def ember():
    x, y = grid(128)
    dx, dy = (x - .5) * 2, (y - .5) * 2
    r, a = np.hypot(dx, dy), np.arctan2(dy, dx) / math.tau + .5
    n = noise(621, 256, 128, (9, 4), 4)
    tongues = n[np.clip(r * 90, 0, 127).astype(int), np.clip(((a + .22 * r) % 1) * 255, 0, 255).astype(int)]
    lump = noise(622, 128, 128, 5, 3)
    d = r + (tongues - .5) * .62 * np.clip(r * 1.6, 0, 1)
    k = np.clip(1.10 - d * 1.28 + (lump - .5) * .22, 0, 1)
    fx_texture('ember_ball', image(ramp(k, 0xB3260C, 0xF05A14, 0xFF9A2A, 0xFFD86A, 0xFFF8DC), np.clip(k * 3.4, 0, 1) * np.clip((1 - r) * 8, 0, 1)))
    Model().box((-8, -8, 8), (24, 24, 8), 'ember_ball', faces=('north', 'south'), **FLAT).save('ember_ball')

# ================================================================ Jet doré : un tuyau de liquide long de trois blocs
def golden():
    x, y = grid(64)
    n = noise(631, 64, 64, 4, 3)
    shine = np.clip((noise(632, 64, 64, 6, 2) - .60) * 6, 0, 1)
    c = ramp(np.clip(n * 1.5 - .25, 0, 1), 0xC98F00, 0xF0C21E, 0xFFE458)
    fx_texture('golden_jet', image(c + (255 - c) * (shine * .75)[..., None], .86 + .14 * shine))
    Model().round(2, (8, 8, 8), 4, -16, 32, 'golden_jet', steps=3, light=15).save('golden_jet')

# ================================================================ Tir écarlate : un éclat effilé et sa traîne
def scarlet():
    x, y = grid(256, 48)                                                                          # la tête à gauche, la traîne à droite
    h = np.abs(y - .5) * 2
    head = np.clip(x / .14, 0, 1) ** .7
    tail = np.clip(1 - (x - .14) / .86, 0, 1)
    wide = np.where(x < .14, head, tail ** 1.4)
    core = np.exp(-(h / np.maximum(.24 * wide, 1e-3)) ** 4) * (wide > .02)
    halo = np.exp(-(h / np.maximum(.60 * wide, 1e-3)) ** 2) * np.clip(tail * 1.3, 0, 1)
    k = np.clip(core * (.35 + .65 * tail), 0, 1)
    img = image(ramp(k, 0xE0102C, 0xFF4256, 0xFFB3B8, 0xFFFFFF), np.clip(core * np.clip(tail * 1.8, 0, 1) + halo * .55, 0, 1) * np.clip((1 - h) * 6, 0, 1))
    fx_texture('scarlet_bolt', img)
    fx_texture('scarlet_bolt_top', img.transpose(5))                                              # la même, la tête en haut
    m = Model()
    m.box((8, 2, -16), (8, 14, 32), 'scarlet_bolt', faces=('east', 'west'), east=('scarlet_bolt', (16, 0, 0, 16)), **FLAT)
    m.box((2, 8, -16), (14, 8, 32), 'scarlet_bolt_top', faces=('up', 'down'), down=('scarlet_bolt_top', (0, 16, 16, 0)), **FLAT)
    m.save('scarlet_bolt')

# ================================================================ Tranche-horizon : la même lumière, posée à plat pour se voir d'en haut
def horizon():
    x, y = grid(16, 64)
    h = np.abs(y - .5) * 2
    k = np.exp(-(h / .30) ** 4)
    fx_texture('horizon_band', image(ramp(k, 0xD8D8D8, 0xFFFFFF, 0xFFFFFF), np.clip(.92 * k + .45 * np.exp(-(h / .55) ** 2) * np.clip((1 - h) * 4, 0, 1), 0, 1)))
    for name, lo, hi in (('horizon_line', 5, 11), ('horizon_front', 0, 16)):
        m = Model()
        m.box((-16, lo, 8), (32, hi, 8), name, faces=('north', 'south'), **FLAT)
        m.box((-16, 8, 0), (32, 8, 16), 'horizon_band', faces=('up', 'down'), **FLAT)
        m.save(name)

# ================================================================ Sceaux stellaires : un disque de nuit à étoile d'or, et l'étoile filante
def star(dx, dy, points, inner, turn=0.):
    """Distance au bord d'une étoile (positive dedans), rayon 1 aux pointes."""
    r, a = np.hypot(dx, dy), np.arctan2(dy, dx) - turn - math.pi / 2
    half = math.pi / points
    t = np.abs((a + half) % (2 * half) - half)
    px, py = r * np.cos(t), r * np.sin(t)
    qx, qy = inner * math.cos(half), inner * math.sin(half)
    nx, ny = qy, 1 - qx
    return (nx - (px * nx + py * ny)) / math.hypot(nx, ny)

def sceaux():
    x, y = grid(128)
    dx, dy = (x + 1 / 256 - .5) * 2.04, (y + 1 / 256 - .5) * 2.04
    r, a = np.hypot(dx, dy), np.arctan2(dy, dx)
    soft = lambda d, k=40: np.clip(d * k + .5, 0, 1)
    disc = soft(.97 - r)
    line = lambda at, w: np.exp(-((r - at) / w) ** 2)
    big, small = star(dx / .74, dy / .74, 4, .30), star(dx / .56, dy / .56, 4, .34, math.pi / 4)
    gold = np.clip(line(.90, .035) + line(.77, .016) + soft(np.maximum(big, small)) + line(.835, .03) * (np.cos(a * 16) > .55), 0, 1)
    heart = np.clip(np.exp(-(r / .20) ** 2) * 1.2 + soft(big - .05), 0, 1)
    night = ramp(np.clip(r + .25 * (noise(641, 128, 128, 5, 3) - .5), 0, 1), 0x3A2C8C, 0x1B1650, 0x0E0B33)
    c = night + (ramp(1 - r, 0xFFB020, 0xFFD86A) - night) * gold[..., None]
    fx_texture('star_seal', image(c + (255 - c) * heart[..., None], disc * np.clip(.80 + gold + heart, 0, 1)))
    Model().box((-8, -8, 8), (24, 24, 8), 'star_seal', faces=('north', 'south'), **FLAT).save('star_seal')     # deux blocs de large

    x, y = grid(128, 32)                                                                          # l'étoile filante : la tête à gauche
    h = np.abs(y + 1 / 64 - .5) * 2
    tail = np.clip(1 - x, 0, 1)
    core, halo = np.exp(-(h / np.maximum(.34 * tail ** 1.2, 1e-3)) ** 4), np.exp(-(h / np.maximum(.80 * tail ** .8, 1e-3)) ** 2)
    img = image(ramp(core * (.3 + .7 * tail), 0x3A3FD0, 0xFFC23A, 0xFFF0B0, 0xFFFFFF), np.clip(core * tail * 2 + halo * .75 * tail, 0, 1) * np.clip((1 - h) * 5, 0, 1))
    fx_texture('star_bolt', img)
    fx_texture('star_bolt_top', img.transpose(5))
    x, y = grid(64)
    dx, dy = (x + 1 / 128 - .5) * 2.04, (y + 1 / 128 - .5) * 2.04
    d = star(dx, dy, 4, .26)
    k = np.clip(d * 5, 0, 1)
    fx_texture('star_head', image(ramp(k, 0xFFA81E, 0xFFE58A, 0xFFFFFF), np.clip(d * 30 + .5, 0, 1)))
    m = Model()
    m.box((8, 3, -16), (8, 13, 32), 'star_bolt', faces=('east', 'west'), east=('star_bolt', (16, 0, 0, 16)), **FLAT)
    m.box((3, 8, -16), (13, 8, 32), 'star_bolt_top', faces=('up', 'down'), down=('star_bolt_top', (0, 16, 16, 0)), **FLAT)
    m.box((0, 0, -14), (16, 16, -14), 'star_head', faces=('north', 'south'), **FLAT)
    m.save('star_bolt')

# ================================================================ Bourrasque de loin : des filets pleins, bordés de vert sombre, que le ciel et le sol laissent lire
def rafale():
    x, y = grid(512, 256)                                                                         # dessiné en grand, réduit ensuite : des bords doux
    h = (y - .5) * 2
    wide = .12 + .84 * x
    n = noise(651, 512, 256, (2, 9), 2)
    fan = n[np.clip((h / wide * .5 + .5) * 255, 0, 255).astype(int), (x * 511).astype(int)]
    edge = np.clip((1 - np.abs(h) / wide) * 5, 0, 1) * np.clip(x * 6, 0, 1) * np.clip((1 - x) * 5, 0, 1)
    for name, cut, force in (('a', .46, 1.), ('b', .53, .85), ('c', .60, .6)):
        k = np.clip((fan - cut) * 9, 0, 1) * edge
        img = image(ramp(k, 0x2C7F72, 0x9FE6D2, 0xFFFFFF, 0xFFFFFF), np.clip(k * 1.8, 0, 1) * force).resize((128, 64), 4)
        fx_texture('gust_gale_' + name, img)
        fx_texture('gust_gale_top_' + name, img.transpose(5))
        m = Model()
        m.box((8, -16, -16), (8, 32, 32), 'gust_gale_' + name, faces=('east', 'west'), west=('gust_gale_' + name, (16, 0, 0, 16)), **FLAT)
        m.box((-16, 8, -16), (32, 8, 32), 'gust_gale_top_' + name, faces=('up', 'down'), up=('gust_gale_top_' + name, (0, 16, 16, 0)), **FLAT)
        m.save('gust_gale_' + name)

# ================================================================ Tir écarlate : la trace qui s'éteint
def trace():
    x, y = grid(128, 16)
    h = np.abs(y + 1 / 32 - .5) * 2
    tail = np.clip(1 - x, 0, 1)
    k = np.exp(-(h / np.maximum(.55 * tail ** .8, 1e-3)) ** 2) * np.clip((1 - h) * 5, 0, 1) * np.clip(tail * 2, 0, 1)
    img = image(ramp(k, 0xB00820, 0xFF2E46, 0xFF8A92), k * .8)
    fx_texture('scarlet_trace', img)
    fx_texture('scarlet_trace_top', img.transpose(5))
    m = Model()
    m.box((8, 4, -16), (8, 12, 32), 'scarlet_trace', faces=('east', 'west'), east=('scarlet_trace', (16, 0, 0, 16)), **FLAT)
    m.box((4, 8, -16), (12, 8, 32), 'scarlet_trace_top', faces=('up', 'down'), down=('scarlet_trace_top', (0, 16, 16, 0)), **FLAT)
    m.save('scarlet_trace')

# ================================================================ Tranche-horizon : la lame qui pâlit, et le secteur menacé
def secteur():
    x, y = grid(8, 32)
    h = np.abs(y + 1 / 64 - .5) * 2
    for name, w, force in (('b', .26, .62), ('c', .16, .32)):
        fx_texture('horizon_fade_' + name, image(np.full((32, 8, 3), 255.), np.exp(-(h / w) ** 2) * force))
        m = Model()
        m.box((-16, 5, 8), (32, 11, 8), 'horizon_fade_' + name, faces=('north', 'south'), **FLAT)
        m.box((-16, 8, 0), (32, 8, 16), 'horizon_fade_' + name, faces=('up', 'down'), **FLAT)
        m.save('horizon_fade_' + name)
    # Même repère que horizon_sheet : le lanceur au centre, l'avant en bas, 70 degrés de chaque côté.
    x, y = grid(256)
    dx, dy = (x + 1 / 512 - .5) * 2, (y + 1 / 512 - .5) * 2
    r, a = np.hypot(dx, dy), np.degrees(np.arctan2(dx, dy))                                       # 0 : droit devant
    inside = np.clip((HALF - np.abs(a)) * r * 1.6, 0, 1) * np.clip((.985 - r) * 90, 0, 1) * np.clip((r - .06) * 14, 0, 1)
    hatch = np.clip((np.cos((a / 6 + r * 9) * math.pi) - .1) * 3, 0, 1)                           # hachures : un danger, pas une lumière
    rim = np.clip(np.exp(-((r - .97) / .012) ** 2) + np.exp(-((HALF - np.abs(a)) * r / 1.0) ** 2), 0, 1)
    fx_texture('horizon_danger', image(ramp(rim, 0xE0142A, 0xFF5A66), inside * np.clip(.26 + .22 * hatch + .5 * rim, 0, 1)))
    # Le jeu calcule le brouillard aux coins de chaque face : d'un seul tenant (192 blocs), la nappe prenait la couleur du ciel. Donc des carreaux.
    n = 12
    for name in ('horizon_danger', 'horizon_sheet_a', 'horizon_sheet_b', 'horizon_sheet_c'):
        m = Model()
        for i in range(n):
            for j in range(n // 2, n):
                if np.any(inside[j * 256 // n:(j + 1) * 256 // n + 1, i * 256 // n:(i + 1) * 256 // n + 1] > 0):
                    u, v, w, k = 16 * i / n, 16 * j / n, 16 * (i + 1) / n, 16 * (j + 1) / n
                    m.box((3 * u - 16, 8, 3 * v - 16), (3 * w - 16, 8, 3 * k - 16), name, faces=('up', 'down'), up=(name, (u, v, w, k)), down=(name, (u, k, w, v)), **FLAT)
        m.save(name)

# ================================================================ Faille : une entaille chauffée à blanc, bordée de rouge
def faille():
    x, y = grid(16, 64)
    h = np.abs(y + 1 / 128 - .5) * 2
    def cut(force, w):
        core, halo = np.exp(-(h / (.11 * w)) ** 4), np.exp(-(h / (.72 * w)) ** 4) * np.clip((1 - h) * 4, 0, 1)   # surtout rouge : de loin, un cœur trop large vire au rose
        return image(ramp(np.clip(core + .25 * halo, 0, 1), 0xA00014, 0xF01428, 0xFFC9C4, 0xFFFFFF), np.clip(core + .95 * halo, 0, 1) * force)
    for name, force, w in (('rift_line', 1., 1.), ('rift_line_fade', .55, .6)):
        fx_texture(name, cut(force, w))
        m = Model()
        m.box((-16, 2, 8), (32, 14, 8), name, faces=('north', 'south'), **FLAT)
        m.box((-16, 8, 2), (32, 8, 14), name, faces=('up', 'down'), **FLAT)
        m.save(name)
    x, y = grid(256, 64)                                                                          # la lame : le bout à gauche, le lanceur à droite
    h = np.abs(y + 1 / 128 - .5) * 2
    wide = .05 + .95 * (1 - x)                                                                    # même largeur à l'écran sur cent blocs
    core, halo = np.exp(-(h / (.12 * wide)) ** 4), np.exp(-(h / (.75 * wide)) ** 4) * np.clip((1 - h) * 4, 0, 1)
    img = image(ramp(np.clip(core + .25 * halo, 0, 1), 0xA00014, 0xF01428, 0xFFC9C4, 0xFFFFFF), np.clip(core + .95 * halo, 0, 1) * np.clip((1 - x) * 14, 0, 1) * np.clip(x * 60, 0, 1))
    fx_texture('rift_blade', img)
    fx_texture('rift_blade_top', img.transpose(5))
    m = Model()
    m.box((8, 2, -16), (8, 14, 32), 'rift_blade', faces=('east', 'west'), east=('rift_blade', (16, 0, 0, 16)), **FLAT)
    m.box((2, 8, -16), (14, 8, 32), 'rift_blade_top', faces=('up', 'down'), down=('rift_blade_top', (0, 16, 16, 0)), **FLAT)
    m.save('rift_blade')

# ================================================================ Croissant de vent, Éventail d'acier : ce qu'ils laissent derrière eux
def streak(name, img, half):                                                                      # la tête en +Z, deux plans croisés de trois blocs
    fx_texture(name, img)
    fx_texture(name + '_top', img.transpose(5))
    m = Model()
    m.box((8, 8 - half, -16), (8, 8 + half, 32), name, faces=('east', 'west'), east=(name, (16, 0, 0, 16)), **FLAT)
    m.box((8 - half, 8, -16), (8 + half, 8, 32), name + '_top', faces=('up', 'down'), down=(name + '_top', (0, 16, 16, 0)), **FLAT)
    m.save(name)

def sillage():
    x, y = grid(128, 64)
    h = np.abs(y + 1 / 128 - .5) * 2
    tail = np.clip(1 - x, 0, 1)
    n = noise(641, 128, 64, (2, 11), 3)
    edge = np.exp(-((h - .84) / .09) ** 2)                                                        # les deux bouts de la lame marquent l'air
    air = np.clip((n - .40) * 4, 0, 1) * np.clip((1 - h) * 6, 0, 1) * .75
    k = np.clip(edge + air, 0, 1) * tail ** .8 * np.clip((1 - h) * 9, 0, 1)
    for name, force in (('wind_wake', .95), ('wind_wake_fade', .45)):
        streak(name, image(ramp(k, 0x7FE0BC, 0xC8FFE8, 0xFFFFFF), k * force), 8)
    x, y = grid(64, 16)
    h = np.abs(y + 1 / 32 - .5) * 2
    tail = np.clip(1 - x, 0, 1)
    k = np.exp(-(h / np.maximum(.60 * tail ** .7, 1e-3)) ** 2) * np.clip((1 - h) * 5, 0, 1) * np.clip(tail * 2, 0, 1)
    for name, force in (('steel_trace', .9), ('steel_trace_fade', .4)):
        streak(name, image(ramp(k, 0x5F8FE8, 0xBFD8FF, 0xFFFFFF), k * force), 3)

ALL = dict(bloom=bloom, gust=gust, ember=ember, golden=golden, scarlet=scarlet, horizon=horizon, sceaux=sceaux, rafale=rafale, trace=trace, secteur=secteur, faille=faille, sillage=sillage)
for name in sys.argv[1:] or ALL:
    ALL[name]()
