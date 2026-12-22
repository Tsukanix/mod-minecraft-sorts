"""But cosmique (docs/PROMPT-BUT-COSMIQUE.md) : textures, modèles 3D, bâton et icône. Designs à nous.

Lancer : python but_cosmique.py [dossier d'aperçus]   (numpy et Pillow). Les cercles : tools/textures/hd/but_cosmique.ps1.
Repère des modèles : 16 px = 1 bloc, limites -16..32, avant = z bas (nord), centre (8, 8, 8) = origine de la pose.
"""
import json, math, os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.normpath(os.path.join(HERE, '..', '..', 'src', 'main', 'resources', 'assets', 'arcanum'))
S = 128
TEX = {}

# ---------------------------------------------------------------- textures
def rgb(h): return np.array([(h >> 16) & 255, (h >> 8) & 255, h & 255], float)
def grid(): return np.mgrid[0:S, 0:S][::-1] / (S - 1.0)
def ramp(t, *cols):
    t = np.clip(t, 0, 1) * (len(cols) - 1)
    i = np.minimum(t.astype(int), len(cols) - 2)
    c = np.array([rgb(k) for k in cols])
    return c[i] + (c[i + 1] - c[i]) * (t - i)[..., None]
def save(name, col, a=None):
    a = np.full((S, S), 255.0) if a is None else a * 255.0
    TEX[name] = Image.fromarray(np.dstack([np.clip(col, 0, 255), np.clip(a, 0, 255)]).astype('uint8'), 'RGBA')
def star(cx, cy, r, inner=.45, n=5, rot=-90):
    return [(cx + math.cos(math.radians(rot + k * 180 / n)) * r * (1 if k % 2 == 0 else inner),
             cy + math.sin(math.radians(rot + k * 180 / n)) * r * (1 if k % 2 == 0 else inner)) for k in range(2 * n)]
def aa(draw_fn, base):
    big = base.resize((S * 4, S * 4), Image.BICUBIC)
    draw_fn(ImageDraw.Draw(big))
    return big.resize((S, S), Image.LANCZOS)

def textures():
    x, y = grid()
    gloss = 34 * np.exp(-((x * .6 + y - .45) / .13) ** 2)[..., None]
    save('paint', ramp(y * .9 + x * .1, 0xFF6A55, 0xFF4F78, 0xB23BD6, 0x5A2BC8) + gloss)
    save('trim', ramp(y, 0x3A2F66, 0x1B1536) + gloss * .4)
    save('gold', ramp((np.sin(y * 9 + x * 3) + 1) / 2, 0xB9791C, 0xFFD25E, 0xFFF3C0))
    save('glass', ramp(y + .3 * x, 0xBFF6FF, 0x3DA6D8, 0x123A66) + gloss * 1.6)
    save('glow', ramp(np.abs(y - .5) * 2, 0xFFFFFF, 0xFFE9A8, 0xFFB04A))
    r = np.hypot(x - .5, y - .5) * 2
    ang = np.arctan2(y - .5, x - .5)
    w = ramp(r, 0x2A2140, 0x2A2140)
    rim = (r < .68)
    w[rim] = ramp(r / .68, 0xFFF3C0, 0xFFC94A, 0xC07A1E)[rim]
    hole = rim & (r > .2) & (np.cos(ang * 5) < -.1)
    w[hole] = rgb(0x241A3C)
    w[(r > .68) & (r < .76)] = rgb(0xFF6A8C)
    save('wheel', w)
    save('tread', ramp((np.sin(y * 80) + 1) / 2, 0x171222, 0x342A4C))
    save('flame', ramp(y, 0xFFFFFF, 0xFFE27A, 0xFF7A3A, 0xE0409A), np.clip(1.15 - y * 1.1, 0, 1) * np.clip(1.25 - np.abs(x - .5) * 1.6, 0, 1))
    # ballon : hexagones clairs, joints lumineux
    s = .27
    q, best = np.full((S, S), 9.0), np.full((S, S), 9.0)
    idx = np.zeros((S, S))
    for i in range(-1, 6):
        for j in range(-1, 7):
            cx, cy = (i + (j % 2) * .5) * s, j * s * .866
            d = np.maximum(np.abs(x - cx), np.maximum(np.abs((x - cx) * .5 + (y - cy) * .866), np.abs((x - cx) * .5 - (y - cy) * .866)))
            m = d < best
            q = np.where(m, best, np.minimum(q, d)); idx = np.where(m, (i * 2 + j) % 3, idx); best = np.where(m, d, best)
    edge = np.clip(1 - (s / 2 - best) / .022, 0, 1)[..., None]
    base = np.where((idx == 0)[..., None], rgb(0x6A5AA8), rgb(0xE9ECFA)) * (1 - best[..., None] * .8)
    save('ball', base * (1 - edge) + rgb(0x7CF6FF) * edge)
    # Nova
    strands = (np.sin(x * 70) * .5 + np.sin(x * 31 + 2) * .5) * 14
    save('hair', ramp(y, 0x8A5CFF, 0x5B34D6, 0x35208F) + strands[..., None] + gloss * .8)
    save('ribbon', ramp(y, 0xFFC2A8, 0xFF7A6E, 0xFF4FA3) + 40 * np.exp(-((x - .5) / .12) ** 2)[..., None])
    save('skin', ramp(y, 0xFFE6D6, 0xFBD0BC))
    save('dress', ramp(y, 0x34307E, 0x1A1748, 0x100E30))
    TEX['dress'] = aa(lambda d: [d.polygon(star(px * 4, py * 4, pr * 4, .4), fill=(255, 214, 102, 255)) for px, py, pr in
        ((20, 24, 7), (66, 14, 4), (104, 34, 6), (40, 62, 4), (86, 70, 8), (16, 98, 5), (58, 104, 6), (112, 108, 4))], TEX['dress'])
    def face(d):
        for cx in (150, 362):
            d.ellipse((cx - 52, 180, cx + 52, 336), fill=(255, 255, 255, 255))
            d.ellipse((cx - 42, 192, cx + 42, 332), fill=(70, 40, 160, 255))
            d.ellipse((cx - 34, 246, cx + 34, 326), fill=(255, 122, 150, 255))
            d.ellipse((cx - 17, 226, cx + 17, 296), fill=(26, 14, 60, 255))
            d.ellipse((cx - 28, 200, cx + 2, 240), fill=(255, 255, 255, 255))
            d.arc((cx - 60, 166, cx + 60, 300), 195, 345, fill=(44, 24, 96, 255), width=15)
            d.arc((cx - 46, 118, cx + 46, 190), 210, 330, fill=(110, 70, 210, 255), width=8)
            d.ellipse((cx - 66 if cx < 256 else cx + 8, 346, cx - 8 if cx < 256 else cx + 66, 378), fill=(255, 150, 150, 200))
        d.pieslice((206, 340, 306, 462), 0, 180, fill=(176, 40, 74, 255))
        d.pieslice((226, 392, 286, 454), 0, 180, fill=(255, 130, 140, 255))
    TEX['face'] = aa(face, TEX['skin'])
    # éclat du but et confetti
    ray = .5 + .5 * np.cos(ang * 12) ** 3
    a = np.clip(1 - r, 0, 1) ** 1.3 * (.35 + .65 * ray) + np.exp(-(r / .28) ** 2) + .8 * np.exp(-((r - .78) / .05) ** 2)
    save('burst', ramp(r, 0xFFFFFF, 0xFFF0B0, 0xFF7A8C, 0xA04BFF), np.clip(a, 0, 1) * (r < .97))
    save('decal', ramp(y, 0xFFF3C0, 0xFFC23D), np.zeros((S, S)))
    TEX['decal'] = aa(lambda d: d.polygon(star(256, 266, 236), fill=(255, 214, 90, 255)), TEX['decal'])

# ---------------------------------------------------------------- modèles
FACES = ('north', 'south', 'east', 'west', 'up', 'down')
TILT = 46
class Model:
    def tilt(self):
        """Éclairage : le jeu ombre une face selon son axe le plus proche. On incline tout de 46 degrés (l'avant compte alors
        comme « haut », bien éclairé) ; le sort redresse avec la pose (CosmicGoalSpell.UNTILT)."""
        for e in self.e:
            assert not e['rot']
            e['rot'] = ('x', TILT, [8, 8, 8])
        return self
    def __init__(self): self.e = []
    def box(self, x0, y0, z0, x1, y1, z1, tex, bb=None, rot=None, only=None, **per):
        """bb : boîte dont la texture est la projection (défaut : la pièce elle-même). rot = (axe, angle, origine)."""
        self.e.append(dict(a=[x0, y0, z0], b=[x1, y1, z1], tex=tex, bb=bb or (x0, y0, z0, x1, y1, z1), rot=rot, only=only, per=per))
        return self
    def round(self, axis, c, r, h0, h1, tex, per=None, steps=3):
        """Cylindre lissé (boîtes superposées) d'axe x, y ou z ; per : texture des bouts."""
        ends = {'x': ('east', 'west'), 'y': ('up', 'down'), 'z': ('north', 'south')}[axis]
        o = [i for i in 'xyz' if i != axis]
        for k in range(1, steps + 1):
            t = math.pi / 2 * k / (steps + 1)
            lo, hi, bl, bh = {axis: h0}, {axis: h1}, {axis: h0}, {axis: h1}
            for n, (i, v) in enumerate(zip(o, (r * math.cos(t), r * math.sin(t)))):
                lo[i], hi[i], bl[i], bh[i] = c[n] - v, c[n] + v, c[n] - r, c[n] + r
            self.box(*[lo[i] for i in 'xyz'], *[hi[i] for i in 'xyz'], tex, bb=tuple(bl[i] for i in 'xyz') + tuple(bh[i] for i in 'xyz'),
                     **({e: per for e in ends} if per else {}))
        return self
    def scaled(self, k, off, swap=False):
        """Copie réduite autour du centre, décalée ; swap : l'avant passe de z bas à x bas."""
        m = Model()
        for e in self.e:
            f = lambda p: [(v - 8) * k + 8 for v in p]
            a, b, bb = f(e['a']), f(e['b']), f(e['bb'])
            rot = e['rot'] and (e['rot'][0], e['rot'][1], f(e['rot'][2]))
            per, only = dict(e['per']), e['only']
            if swap:
                a, b, bb = a[::-1], b[::-1], bb[2::-1] + bb[:2:-1]
                names = {'north': 'west', 'west': 'north', 'south': 'east', 'east': 'south', 'up': 'up', 'down': 'down'}
                per = {names[n]: t for n, t in per.items()}
                only = only and [names[n] for n in only]
                rot = rot and ({'x': 'z', 'z': 'x', 'y': 'y'}[rot[0]], -rot[1], rot[2][::-1])
            mv = lambda p: [v + off[i % 3] for i, v in enumerate(p)]
            m.e.append(dict(a=mv(a), b=mv(b), bb=mv(bb), tex=e['tex'], rot=rot and (rot[0], rot[1], mv(rot[2])), only=only, per=per, swap=swap))
        return m
    def json(self, extra=None, tint=True):
        used, els = set(), []
        for e in self.e:
            (x0, y0, z0), (x1, y1, z1) = e['a'], e['b']
            X0, Y0, Z0, X1, Y1, Z1 = e['bb']
            nx, ny, nz = (lambda lo, hi: (lambda v: 16 * (v - lo) / max(hi - lo, 1e-6)))(X0, X1), (lambda v: 16 * (Y1 - v) / max(Y1 - Y0, 1e-6)), (lambda v: 16 * (v - Z0) / max(Z1 - Z0, 1e-6))
            uv = dict(north=(16 - nx(x1), ny(y1), 16 - nx(x0), ny(y0)), south=(nx(x0), ny(y1), nx(x1), ny(y0)),
                      west=(nz(z0), ny(y1), nz(z1), ny(y0)), east=(16 - nz(z1), ny(y1), 16 - nz(z0), ny(y0)),
                      up=(nx(x0), nz(z0), nx(x1), nz(z1)), down=(nx(x0), 16 - nz(z1), nx(x1), 16 - nz(z0)))
            faces = {}
            for n in FACES:
                if e['only'] and n not in e['only']: continue
                t = e['per'].get(n, e['tex'])
                used.add(t)
                faces[n] = dict(uv=[round(min(16, max(0, v)), 3) for v in uv[n]], texture='#' + t)
                if e.get('swap') and n in ('up', 'down'): faces[n]['rotation'] = 90
                if tint: faces[n]['tintindex'] = 0
            el = {'from': [round(v, 3) for v in e['a']], 'to': [round(v, 3) for v in e['b']], 'faces': faces}
            if e['rot']: el['rotation'] = dict(origin=[round(v, 3) for v in e['rot'][2]], axis=e['rot'][0], angle=e['rot'][1])
            assert all(-16 <= v <= 32 for v in el['from'] + el['to']), el
            els.append(el)
        tex = {t: 'arcanum:item/fx/cosmic_' + t for t in sorted(used)}
        return dict(textures=dict(particle=next(iter(tex.values())), **tex), **(extra or {}), elements=els)

def car():
    m = Model()
    bb = (0, 2, -12, 16, 14, 28)
    P = dict(tex='paint', bb=bb)
    m.box(2.5, 3, -9, 13.5, 6, 26, 'trim')                       # châssis
    m.box(1.5, 5, -10, 14.5, 8, 3, rot=('x', -10, [8, 5, 3]), **P)     # capot en coin
    m.box(4, 3.2, -12, 12, 5, -9, 'gold')                         # lame avant
    m.box(1.2, 5, 5, 14.8, 9.2, 15, **P)                          # flancs
    m.box(2, 5, 14, 14, 9.8, 26, **P)                             # arrière
    m.box(3.4, 9, 4, 12.6, 13, 15, 'glass', bb=(3, 9, 3, 13, 13, 16)) # verrière
    m.box(4, 12.8, 6, 12, 13.8, 14, **P)                          # toit
    m.box(3.2, 8.2, -.5, 12.8, 9.4, 6, 'glass', rot=('x', -22.5, [8, 9, 6]))
    m.box(5.2, 8.35, -8, 10.8, 8.45, -2.4, 'decal', rot=('x', -10, [8, 5, 3]), only=['up'])
    m.box(6.8, 13.7, 7, 9.2, 14.1, 13, 'gold')
    for s in (-1, 1):
        c = 8 + s * 5.4
        m.box(c - .6, 9, 17, c + .6, 15.5, 25, rot=('x', -22.5, [8, 9, 21]), **P)     # ailerons
        m.box(c - .8, 14.6, 19, c + .8, 15.8, 27, 'gold', rot=('x', -22.5, [8, 9, 21]))
        m.box(8 + s * 4.6 - 1.3, 6, -10.6, 8 + s * 4.6 + 1.3, 7.2, -9.4, 'glow')            # phares
        m.box(8 + s * 6.9 - .3, 4.2, 4, 8 + s * 6.9 + .3, 5.2, 16, 'glow')                  # filet lumineux
        for z in (-4.5, 19.5):                                                             # garde-boue
            m.box(8 + s * 6.1 - .7, 4.5, z - 3.4, 8 + s * 6.1 + .7, 9.2, z + 3.4, **P)
            m.box(8 + s * 8.2 - 1.8, 8.6, z - 4.6, 8 + s * 8.2 + 1.8, 9.8, z + 4.6, **P)
    m.round('z', (8, 7.4), 3.9, 25, 28.6, 'gold', per='trim')      # tuyère
    m.round('z', (8, 7.4), 2.7, 28.5, 29, 'glow')
    return m

def axle():
    m = Model()
    for s in (-1, 1):
        x = 8 + s * 8.3
        m.round('x', (8, 8), 4.2, x - 1.6, x + 1.6, 'tread', per='wheel')
    m.box(1, 7.4, 7.4, 15, 8.6, 8.6, 'gold')
    return m

def flame():
    m = Model()
    bb = (3.6, 3.6, 8, 12.4, 12.4, 30)
    # la texture descend le long de y : on construit la flamme vers le bas, le sort la couche
    for a in (0, 45, 90, 135):
        m.box(3.4, -14, 7.99, 12.6, 8, 8.01, 'flame', rot=('y', a - 90 if a > 45 else a, [8, 8, 8]), only=['north', 'south'])
    m.e[2]['rot'] = ('y', -45, [8, 8, 8]); m.e.pop(3)
    m.box(7.99, -14, 3.4, 8.01, 8, 12.6, 'flame', only=['east', 'west'])
    return m

def ball():
    m, r, n = Model(), 14.0, 14
    bb = (8 - r,) * 3 + (8 + r,) * 3
    for i in range(n):
        h0, h1 = -r + i * 2 * r / n, -r + (i + 1) * 2 * r / n
        w = math.sqrt(r * r - ((h0 + h1) / 2) ** 2)
        for t in (22.5, 45, 67.5):
            a, b = w * math.cos(math.radians(t)), w * math.sin(math.radians(t))
            m.box(8 - a, 8 + h0, 8 - b, 8 + a, 8 + h1, 8 + b, 'ball', bb=bb)
    return m

def burst():
    return Model().box(-8, -8, 7.99, 24, 24, 8.01, 'burst', only=['north', 'south'])

FONT = {'B': '11110 10001 10001 11110 10001 10001 11110', 'U': '10001 10001 10001 10001 10001 10001 01110',
        'T': '11111 00100 00100 00100 00100 00100 00100', '!': '1 1 1 1 1 0 1'}
def text():
    m, p = Model(), 2.2
    cells, x = [], 0
    for ch in 'BUT!':
        rows = FONT[ch].split()
        for j, row in enumerate(rows):
            for g in __import__('re').finditer('1+', row): cells.append((x + g.start(), x + g.end(), j))
        x += len(rows[0]) + 1
    W = (x - 1) * p
    X = lambda c: 8 + W / 2 - c * p   # lu depuis le nord : x décroît vers la droite
    for a, b, j in cells:
        y = 8 + 3.5 * p - j * p
        m.box(X(b), y - p, 6.4, X(a), y, 9.6, 'gold', bb=(X(x - 1), 8 - 3.5 * p, 6, X(0), 8 + 3.5 * p, 10), north='paint', south='paint')
        m.box(X(b) - .45, y - p - .45, 7.2, X(a) + .45, y + .45, 8.8, 'glow')
    return m

def nova_body():
    m = Model()
    for s in (-1, 1):
        c = 8 + s * 2.1
        m.box(c - 1.5, -16, 5.2, c + 1.5, -14.8, 10, 'gold')
        m.round('y', (c, 8), 1.6, -15, -5, 'dress')
        m.round('y', (c, 8), 1.75, -5.6, -4.6, 'gold')
        m.round('y', (c, 8), 1.35, -5, 3, 'skin')
    for r, y0, y1, t in ((7.2, 0, .7, 'gold'), (7, .7, 2.6, 'dress'), (5.9, 2.6, 4.6, 'dress'), (4.7, 4.6, 6.4, 'dress'), (3.4, 6.4, 7.4, 'gold')):
        m.round('y', (8, 8), r, y0, y1, t)
    m.round('y', (8, 8), 2.9, 7.4, 13, 'dress')
    m.round('y', (8, 8), 3.6, 12.4, 17.4, 'dress')
    m.box(7, 8, 4.6, 9, 17, 5.2, 'ribbon')
    m.box(5.9, 13.6, 3.6, 10.1, 17.6, 4.3, 'decal', only=['north'])
    m.round('y', (8, 8), 3.9, 17.4, 18.4, 'gold')
    m.box(4.4, 16.6, 6.6, 11.6, 19, 9.4, 'skin')
    m.round('y', (8, 8), 1.15, 18.4, 22, 'skin')
    m.round('y', (8, 8), 1.5, 19.6, 20.5, 'ribbon')
    return m

def nova_head():
    m = Model()
    m.box(3.6, 8.4, 4, 12.4, 17.6, 12, 'skin', north='face')
    m.box(4.6, 7.6, 5, 11.4, 8.6, 11, 'skin')
    H = (1.8, 7, 2, 14.2, 20.6, 14)
    m.box(2.8, 16.4, 3.4, 13.2, 19.4, 13.4, 'hair', bb=H)
    m.box(3.8, 19.2, 4.4, 12.2, 20.6, 12.4, 'hair', bb=H)
    m.box(2.6, 7, 10, 13.4, 17, 13.8, 'hair', bb=H)
    for s in (-1, 1):
        x = 8 + s * 5.2
        m.box(x - .8, 7, 4.2, x + .8, 17, 13, 'hair', bb=H)
        m.box(x - .7, 5.8, 3.4, x + .7, 13, 6, 'hair', bb=H, rot=('z', s * 6, [x, 13, 5]))
        m.round('x', (12.6, 8.4), 2.6, x + s * 1.1 - .7, x + s * 1.1 + .7, 'trim', per='decal')
        m.round('x', (12.6, 8.4), 2.9, x + s * .8 - .5, x + s * .8 + .5, 'gold')
    for k, (x, l, a) in enumerate(((4.4, 3.2, 10), (6.3, 2.5, 5), (8.2, 3.4, -4), (10, 2.4, -8), (11.7, 3.2, -12))):  # frange
        m.box(x - 1.15, 17.4 - l, 3, x + 1.15, 18.4, 4.3, 'hair', bb=H, rot=('z', a, [x, 18, 4]))
    m.box(3, 20.4, 7.4, 13, 21.3, 9.4, 'gold')                    # arceau du casque
    m.box(9.6, 16.6, 2.3, 13.4, 20.4, 2.9, 'decal', only=['north'], rot=('z', -10, [11.5, 18.5, 2.6]))
    return m

def nova_face():
    return Model().box(3.6, 8.4, 3.85, 12.4, 17.6, 3.95, 'face', only=['north']).tilt()

def nova_arm(mic):
    m = Model()
    m.round('y', (8, 8), 1.5, 5.4, 9.2, 'dress')
    m.round('y', (8, 8), 1.65, 5, 5.7, 'gold')
    m.round('y', (8, 8), 1.0, -.6, 5.2, 'skin')
    m.round('y', (8, 8), 1.25, -5.5, -.4, 'dress')
    m.round('y', (8, 8), 1.4, -.7, 0, 'gold')
    m.round('y', (8, 8), 1.15, -7.6, -5.4, 'skin')
    if mic:
        m.round('z', (8, -6.6), .65, 3, 11, 'trim')
        m.round('z', (8, -6.6), 1.4, .4, 3.2, 'gold', per='glow')
    return m

def ribbon():
    m = Model()
    m.round('y', (8, 8), 1.7, 7, 9.4, 'gold')
    y = 7.4
    for i in range(6):
        w = 1.5 + 1.1 * math.sin(math.pi * (i + 1) / 7)
        m.box(8 - w, y - 4.2, 7.3 + (i % 2) * .5, 8 + w, y, 8.2 + (i % 2) * .5, 'ribbon', bb=(5, -16, 7, 11, 8, 9))
        y -= 3.75
    return m

def staff():
    m = Model()
    for y0, y1, r, t in ((-12, 15, .75, 'trim'), (-13, -11.4, 1.15, 'gold'), (-1.5, -.7, 1.05, 'gold'), (4.3, 5.1, 1.05, 'gold'), (14.2, 16.4, 1.5, 'gold')):
        m.round('y', (8, 8), r, y0, y1, t, steps=2)
    for k in range(4):
        m.box(7.1, -1 + k * 1.4, 7.1, 8.9, -.4 + k * 1.4, 8.9, 'paint')
    c = car()
    for z in (-4.5, 19.5):
        c.e += [dict(e, a=[e['a'][0], e['a'][1] - 3.6, e['a'][2] + z - 8], b=[e['b'][0], e['b'][1] - 3.6, e['b'][2] + z - 8],
                     bb=tuple(v + (0, -3.6, z - 8)[i % 3] for i, v in enumerate(e['bb']))) for e in axle().e]
    m.e += c.scaled(.52, (0, 11.6, -4.1), swap=False).e
    return m

DISPLAY = dict(
    thirdperson_righthand=dict(rotation=[0, -90, -25], translation=[0, 4, 1], scale=[.6] * 3),
    thirdperson_lefthand=dict(rotation=[0, 90, 25], translation=[0, 4, 1], scale=[.6] * 3),
    firstperson_righthand=dict(rotation=[0, -90, -12], translation=[1.6, 2.4, 0], scale=[.4] * 3),
    firstperson_lefthand=dict(rotation=[0, 90, 12], translation=[1.6, 2.4, 0], scale=[.4] * 3),
    gui=dict(rotation=[24, 130, 0], translation=[0, -2.6, 0], scale=[.62] * 3),
    ground=dict(rotation=[0, 0, 0], translation=[0, 3, 0], scale=[.5] * 3),
    fixed=dict(rotation=[0, 90, 0], translation=[0, -2, 0], scale=[.6] * 3))

# ---------------------------------------------------------------- aperçu (petit moteur à tampon de profondeur)
def rotm(axis, deg):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return np.array({'x': [[1, 0, 0], [0, c, -s], [0, s, c]], 'y': [[c, 0, s], [0, 1, 0], [-s, 0, c]], 'z': [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[axis], float)

def render(parts, size=700, yaw=150, pitch=-18, zoom=None, bg=(24, 20, 44, 255)):
    """parts : (modèle json, matrice 3x3, décalage en blocs). La caméra regarde vers -z après rotation."""
    img = np.zeros((size, size, 4)); img[:] = bg
    zb = np.full((size, size), -1e9)
    V = rotm('x', -pitch) @ rotm('y', yaw)
    quads = []
    for js, M, off in parts:
        for e in js['elements']:
            f, t = np.array(e['from'], float), np.array(e['to'], float)
            for n, fc in e['faces'].items():
                (x0, y0, z0), (x1, y1, z1) = f, t
                P = dict(north=[(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)], south=[(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
                         west=[(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)], east=[(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
                         up=[(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], down=[(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)])[n]
                P = np.array(P, float)
                if 'rotation' in e:
                    o = np.array(e['rotation']['origin'], float)
                    P = (P - o) @ rotm(e['rotation']['axis'], e['rotation']['angle']).T + o
                P = ((P - 8) / 16) @ np.asarray(M).T + off
                quads.append((P @ V.T, fc['uv'], js['textures'][fc['texture'][1:]].split('cosmic_')[1]))
    pts = np.concatenate([q[0] for q in quads])
    lo, hi = pts.min(0), pts.max(0)
    k = zoom or size * .9 / max(hi[0] - lo[0], hi[1] - lo[1])
    c = (lo + hi) / 2
    T = {n: np.asarray(i, float) for n, i in TEX.items()}
    quads.sort(key=lambda q: q[0][:, 2].mean())
    for P, uv, tx in quads:
        sx, sy = size / 2 + (P[:, 0] - c[0]) * k, size / 2 - (P[:, 1] - c[1]) * k
        nrm = np.cross(P[1] - P[0], P[3] - P[0])
        ln = np.linalg.norm(nrm)
        if ln < 1e-9: continue
        shade = .72 + .28 * abs(nrm[1] / ln) if tx not in ('burst', 'flame', 'glow') else 1
        A2 = np.array([[sx[1] - sx[0], sx[3] - sx[0]], [sy[1] - sy[0], sy[3] - sy[0]]])
        if abs(np.linalg.det(A2)) < 1e-3: continue
        ax, bx = max(0, int(sx.min())), min(size, int(sx.max()) + 2)
        ay, by = max(0, int(sy.min())), min(size, int(sy.max()) + 2)
        if ax >= bx or ay >= by: continue
        gx, gy = np.meshgrid(np.arange(ax, bx) + .5, np.arange(ay, by) + .5)
        I = np.linalg.inv(A2)
        u = I[0, 0] * (gx - sx[0]) + I[0, 1] * (gy - sy[0]); v = I[1, 0] * (gx - sx[0]) + I[1, 1] * (gy - sy[0])
        z = P[0, 2] + u * (P[1, 2] - P[0, 2]) + v * (P[3, 2] - P[0, 2])
        tu = np.clip(((uv[0] + u * (uv[2] - uv[0])) / 16 * S).astype(int), 0, S - 1); tv = np.clip(((uv[1] + v * (uv[3] - uv[1])) / 16 * S).astype(int), 0, S - 1)
        tex = T[tx][tv, tu]
        a = tex[..., 3:] / 255
        ok = (u >= 0) & (u <= 1) & (v >= 0) & (v <= 1) & (z > zb[ay:by, ax:bx]) & (a[..., 0] > .1)
        sub = img[ay:by, ax:bx]
        col = np.dstack([tex[..., :3] * shade, np.full(tex.shape[:2], 255.0)])
        mix = col * a + sub * (1 - a); mix[..., 3] = np.maximum(sub[..., 3], tex[..., 3])
        sub[ok] = mix[ok]
        zb[ay:by, ax:bx][ok] = z[ok]
    return Image.fromarray(np.clip(img, 0, 255).astype('uint8'), 'RGBA')

# ---------------------------------------------------------------- sorties
def write(path, obj):
    with open(path, 'w', encoding='utf8', newline='\n') as f: json.dump(obj, f, separators=(',', ':')); f.write('\n')

def main():
    textures()
    for n, i in TEX.items(): i.save(f'{A}/textures/item/fx/cosmic_{n}.png')
    fx = dict(cosmic_car=car(), cosmic_axle=axle(), cosmic_flame=flame(), cosmic_ball=ball(), cosmic_burst=burst(), cosmic_text=text().tilt(),
              nova_body=nova_body(), nova_head=nova_head(), nova_face=nova_face(), nova_arm=nova_arm(False), nova_arm_mic=nova_arm(True), nova_ribbon=ribbon())
    J = {n: m.json() for n, m in fx.items()}
    for n, j in J.items():
        write(f'{A}/models/fx/{n}.json', j)
        write(f'{A}/items/fx/{n}.json', dict(model=dict(type='minecraft:model', model='arcanum:fx/' + n, tints=[dict(type='minecraft:custom_model_data', index=0, default=16777215)])))
    st = staff().json(dict(display=DISPLAY, gui_light='front'), tint=False)
    write(f'{A}/models/item/staff/cosmic_goal.json', st)
    write(f'{A}/items/cosmic_goal_staff.json', dict(model=dict(type='minecraft:model', model='arcanum:item/staff/cosmic_goal')))
    for l in ('core', 'ring', 'runes'):
        write(f'{A}/models/fx/circle_cosmic_goal_{l}.json', dict(parent='arcanum:fx/plane', textures=dict(layer=f'arcanum:item/fx/circle/cosmic_goal_{l}')))
        write(f'{A}/items/circle/cosmic_goal_{l}.json', dict(model=dict(type='minecraft:model', model=f'arcanum:fx/circle_cosmic_goal_{l}', tints=[dict(type='minecraft:custom_model_data', index=0, default=16777215)])))
    I = np.eye(3)
    CAR = [(J['cosmic_car'], I, np.zeros(3))] + [(J['cosmic_axle'], I, np.array([0, -3.6 / 16, (z - 8) / 16])) for z in (-4.5, 19.5)]
    icon = CAR + [(J['cosmic_ball'], I * .8, np.array([-.55, .75, -1.9]))]
    render(icon, 512, 125, -20, bg=(0, 0, 0, 0)).resize((128, 128), Image.LANCZOS).save(f'{A}/textures/spell/cosmic_goal.png')
    with open(f'{A}/textures/spell/cosmic_goal.png.mcmeta', 'w', newline='\n') as f: f.write('{\n\t"texture": {\n\t\t"blur": true\n\t}\n}\n')
    print({n: len(j['elements']) for n, j in J.items()}, 'bâton', len(st['elements']))
    if len(sys.argv) > 1:
        up = rotm('x', -160)
        nova = [(J['nova_body'], I, np.zeros(3)), (J['nova_head'], I, np.array([0, .875, 0])),
                (J['nova_arm_mic'], rotm('z', -12) @ rotm('x', 115), np.array([-.32, .62, 0])), (J['nova_arm'], rotm('z', 150), np.array([.32, .62, 0]))]
        nova += [(J['nova_ribbon'], rotm('z', s * 16), np.array([s * .42, 1.5, .12])) for s in (-1, 1)]
        sheet = Image.new('RGBA', (2100, 1400))
        for k, im in enumerate((render(CAR, yaw=130), render(icon, yaw=125), render(nova, yaw=165, pitch=-6), render([(st, I, np.zeros(3))], yaw=130),
                                render([(J['cosmic_text'], I, np.zeros(3))], yaw=165), render([(J['nova_head'], I, np.zeros(3))], yaw=155, pitch=-5))):
            sheet.paste(im, (k % 3 * 700, k // 3 * 700))
        sheet.save(os.path.join(sys.argv[1], 'modeles.png'))

if __name__ == '__main__':
    main()
