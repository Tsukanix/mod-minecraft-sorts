"""Deuxième passage sur des sorts qui se voyaient mal : Floraison, Bourrasque, Braise, Jet doré, Tir écarlate, Tranche-horizon.

Lancer : python visuels.py [bloom gust ember golden scarlet horizon]   (numpy et Pillow). Écrit des textures et des modèles nouveaux, rien d'autre. Dessins à nous.
"""
import math
import sys
import numpy as np
from atelier import Model, fx_texture, grid, image, noise, ramp

FLAT = dict(light=15, shade=False)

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

ALL = dict(bloom=bloom, gust=gust, ember=ember, golden=golden, scarlet=scarlet, horizon=horizon)
for name in sys.argv[1:] or ALL:
    ALL[name]()
