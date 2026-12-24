"""Atelier : outils communs aux textures, modèles, cercles, icônes et bâtons des nouveaux sorts (voir lot1.py). Tout est dessiné par nous.

Repère des modèles : 16 px = 1 bloc, limites -16..32, centre (8, 8, 8) = origine de la pose, AVANT = z bas (le jeu retourne
les objets affichés : l'avant du modèle regarde alors vers +Z de la pose, comme ThunderDragonSpell.facing).
"""
import json, math, os, random
import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.normpath(os.path.join(HERE, '..', '..', 'src', 'main', 'resources', 'assets', 'arcanum'))
BLUR = '{\n\t"texture": {\n\t\t"blur": true\n\t}\n}\n'

# ---------------------------------------------------------------- fichiers
def path(*p):
    f = os.path.join(A, *p)
    os.makedirs(os.path.dirname(f), exist_ok=True)
    return f

def write(rel, obj):
    with open(path(rel), 'w', encoding='utf8', newline='\n') as f:
        json.dump(obj, f, separators=(',', ':'))
        f.write('\n')

def item(rel, model):
    """Définition d'objet teintée par le sort (custom_model_data)."""
    write(rel, dict(model=dict(type='minecraft:model', model=model, tints=[dict(type='minecraft:custom_model_data', index=0, default=0xFFFFFF)])))

# ---------------------------------------------------------------- couleurs et bruit
def rgb(h):
    return np.array([(h >> 16) & 255, (h >> 8) & 255, h & 255], float)

def ramp(t, *cols):
    t = np.clip(t, 0, 1) * (len(cols) - 1)
    i = np.minimum(t.astype(int), len(cols) - 2)
    c = np.array([rgb(k) for k in cols])
    return c[i] + (c[i + 1] - c[i]) * (t - i)[..., None]

def grid(w, h=None):
    h = h or w
    y, x = np.mgrid[0:h, 0:w]
    return x / w, y / h

def noise(seed, w, h, cells, octaves=4):
    """Bruit doux qui se répète dans les deux sens (de 0 à 1)."""
    rng = np.random.default_rng(seed)
    out, amp, total = np.zeros((h, w)), 1.0, 0
    cx, cy = cells if isinstance(cells, tuple) else (cells, cells)
    for _ in range(octaves):
        g = rng.random((cy, cx))
        x, y = np.arange(w) * cx / w, np.arange(h) * cy / h
        xi, yi = x.astype(int), y.astype(int)
        fx, fy = x - xi, y - yi
        fx, fy = fx * fx * (3 - 2 * fx), (fy * fy * (3 - 2 * fy))[:, None]
        a, b = g[np.ix_(yi % cy, xi % cx)], g[np.ix_(yi % cy, (xi + 1) % cx)]
        c, d = g[np.ix_((yi + 1) % cy, xi % cx)], g[np.ix_((yi + 1) % cy, (xi + 1) % cx)]
        out += amp * ((a + (b - a) * fx) * (1 - fy) + (c + (d - c) * fx) * fy)
        total += amp
        amp *= .5
        cx, cy = min(w, cx * 2), min(h, cy * 2)
    return out / total

def image(col, alpha=None):
    h, w = col.shape[:2]
    a = np.full((h, w), 1.0) if alpha is None else alpha
    return Image.fromarray(np.dstack([np.clip(col, 0, 255), np.clip(a, 0, 1) * 255]).astype('uint8'), 'RGBA')

def fx_texture(name, img):
    img.save(path('textures', 'item', 'fx', name + '.png'))

# ---------------------------------------------------------------- lignes lumineuses (cercles)
def luminous(size, draw_fn, color, width=1.6):
    """Lignes blanches au cœur, halo de la couleur : {@code draw_fn(d, k, w)} dessine à l'échelle k, trait de w pixels."""
    k = 4
    mask = Image.new('L', (size * k, size * k))
    draw_fn(ImageDraw.Draw(mask), k, max(1, round(width * k)))
    core = np.asarray(mask.resize((size, size), Image.LANCZOS), float) / 255
    img = Image.fromarray((core * 255).astype('uint8'))
    near = np.asarray(img.filter(ImageFilter.GaussianBlur(size / 170)), float) / 255
    far = np.asarray(img.filter(ImageFilter.GaussianBlur(size / 50)), float) / 255
    c = rgb(color)
    light = c + (255 - c) * .78
    halo = np.clip(near * 1.1 + far * 1.5, 0, .85)
    a = np.clip(core + halo * (1 - core), 0, 1)
    col = np.where(a[..., None] > 0, (light * core[..., None] + c * (halo * (1 - core))[..., None]) / np.maximum(a, 1e-6)[..., None], c)
    return image(col, a)

def glyph(rng):
    """Une rune à nous : trois à cinq traits sur une grille de 3 x 3 points."""
    pts = [(x, y) for x in (-1, 0, 1) for y in (-1, 0, 1)]
    walk = [rng.choice(pts)]
    while len(walk) < rng.randint(3, 5):
        p = rng.choice(pts)
        if p not in walk:
            walk.append(p)
    return walk

def circle_textures(style, color, points, step, core, seed, runes=18, ticks=48, ring=None, size=512):
    """Les trois couches d'un cercle : anneau à runes, étoile {points/step}, cœur ({@code core(d, c, k, w)})."""
    rng = random.Random(seed)
    def polar(c, r, a):
        return c + r * math.cos(a), c + r * math.sin(a)
    def draw_ring(d, k, w):
        c = size * k / 2
        for r in (.482, .462, .398):
            d.ellipse((c - r * size * k, c - r * size * k, c + r * size * k, c + r * size * k), outline=255, width=w)
        for i in range(ticks):
            a = math.tau * i / ticks
            d.line([polar(c, .462 * size * k, a), polar(c, .482 * size * k, a)], fill=200, width=max(1, w // 2))
        if ring:
            ring(d, c, k, w, polar)
            return
        for i in range(runes):
            a = math.tau * i / runes
            s = .017 * size * k
            u, v = (math.cos(a), math.sin(a)), (-math.sin(a), math.cos(a))
            cx, cy = polar(c, .431 * size * k, a)
            line = [(cx + v[0] * x * s + u[0] * y * s, cy + v[1] * x * s + u[1] * y * s) for x, y in glyph(rng)]
            d.line(line, fill=255, width=max(1, w * 2 // 3), joint='curve')
            p = polar(c, .431 * size * k, a + math.pi / runes)
            d.ellipse((p[0] - w * .6, p[1] - w * .6, p[0] + w * .6, p[1] + w * .6), fill=160)
    def draw_star(d, k, w):
        c, r = size * k / 2, .385 * size * k
        d.ellipse((c - r, c - r, c + r, c + r), outline=255, width=w)
        p = [polar(c, r, math.tau * i / points - math.pi / 2) for i in range(points)]
        for i in range(points):
            d.line([p[i], p[(i + step) % points]], fill=255, width=w)
            q = .012 * size * k
            d.ellipse((p[i][0] - q, p[i][1] - q, p[i][0] + q, p[i][1] + q), outline=255, width=w)
    def draw_core(d, k, w):
        c, r = size * k / 2, .26 * size * k
        d.ellipse((c - r, c - r, c + r, c + r), outline=255, width=w)
        core(d, c, r, w, polar)
    for name, fn in (('ring', draw_ring), ('runes', draw_star), ('core', draw_core)):
        luminous(size, fn, color).save(path('textures', 'item', 'fx', 'circle', f'{style}_{name}.png'))
        write(f'models/fx/circle_{style}_{name}.json', dict(parent='arcanum:fx/plane', textures=dict(layer=f'arcanum:item/fx/circle/{style}_{name}')))
        item(f'items/circle/{style}_{name}.json', f'arcanum:fx/circle_{style}_{name}')

# ---------------------------------------------------------------- icône : cadre doré, fond noir, dessin lumineux
def icon(spell, color, draw_fn, size=128):
    """{@code draw_fn(img, k)} dessine sur une image transparente de size * k ; le halo est ajouté ici."""
    k = 4
    n = size * k
    art = Image.new('RGBA', (n, n))
    draw_fn(art, n)
    alpha = art.getchannel('A')
    x, y = grid(n)
    d = np.hypot(x - .5, y - .52)
    back = ramp(d * 1.5, 0x1C1E28, 0x0B0C12, 0x050609) + rgb(color) * (.16 * np.exp(-(d / .3) ** 2))[..., None]
    base = image(back)
    for blur, force in ((n / 14, .75), (n / 40, .8)):
        halo = alpha.filter(ImageFilter.GaussianBlur(blur)).point(lambda v, f=force: int(v * f))
        base.paste(Image.new('RGBA', (n, n), tuple(int(v) for v in rgb(color)) + (255,)), (0, 0), halo)
    base.alpha_composite(art)
    m, r = 4 * k, 13 * k
    mask = Image.new('L', (n, n))
    ImageDraw.Draw(mask).rounded_rectangle((m, m, n - m, n - m), r, fill=255)
    inner = Image.new('L', (n, n))
    e = m + int(3.6 * k)
    ImageDraw.Draw(inner).rounded_rectangle((e, e, n - e, n - e), r - 3 * k, fill=255)
    gold = image(ramp((x + y) / 2 + .08 * np.sin((x - y) * 7), 0xFFF2C4, 0xC9AE72, 0x8C7444, 0xE8D29A, 0x6E5A34))
    out = Image.new('RGBA', (n, n))
    out.paste(gold, (0, 0), mask)
    out.paste(base, (0, 0), inner)
    out.resize((size, size), Image.LANCZOS).save(path('textures', 'spell', spell + '.png'))
    with open(path('textures', 'spell', spell + '.png.mcmeta'), 'w', newline='\n') as f:
        f.write(BLUR)

def shaded(img, points, *cols, outline=None, width=0, axis=(0, 1)):
    """Polygone rempli d'un dégradé le long de {@code axis}."""
    w, h = img.size
    mask = Image.new('L', (w, h))
    ImageDraw.Draw(mask).polygon(points, fill=255)
    xs, ys = [p[0] for p in points], [p[1] for p in points]
    x, y = grid(w, h)
    t = (x * w - min(xs)) / max(1, max(xs) - min(xs)) * axis[0] + (y * h - min(ys)) / max(1, max(ys) - min(ys)) * axis[1]
    img.paste(image(ramp(t / max(1e-6, axis[0] + axis[1]), *cols)), (0, 0), mask)
    if outline is not None:
        ImageDraw.Draw(img).line(list(points) + [points[0], points[1]], fill=tuple(int(v) for v in rgb(outline)) + (255,), width=width, joint='curve')

def curve(*pts, n=24):
    """Courbe lisse (Catmull-Rom) qui passe par tous les points."""
    p = [pts[0], *pts, pts[-1]]
    out = []
    for i in range(1, len(p) - 2):
        for j in range(n):
            t = j / n
            out.append(tuple(.5 * (2 * p[i][a] + (p[i + 1][a] - p[i - 1][a]) * t + (2 * p[i - 1][a] - 5 * p[i][a] + 4 * p[i + 1][a] - p[i + 2][a]) * t * t
                + (3 * p[i][a] - p[i - 1][a] - 3 * p[i + 1][a] + p[i + 2][a]) * t ** 3) for a in (0, 1)))
    return out + [pts[-1]]

# ---------------------------------------------------------------- bâton 64 x 64, même manche que les autres
def staff(spell, handle, head):
    """{@code handle} : bâton existant à nous dont on reprend le manche ; {@code head(img, k)} dessine la tête (repère de 64)."""
    base = Image.open(path('textures', 'item', 'staff', handle + '.png')).convert('RGBA')
    keep = Image.new('L', (64, 64))
    ImageDraw.Draw(keep).polygon([(0, 64), (0, 44), (26, 20), (39, 31), (12, 64)], fill=255)
    out = Image.new('RGBA', (64, 64))
    out.paste(base, (0, 0), ImageChops.multiply(keep, base.getchannel('A')))
    k = 8
    art = Image.new('RGBA', (64 * k, 64 * k))
    head(art, k)
    small = np.asarray(art.resize((64, 64), Image.BOX), float)
    a = small[..., 3] >= 110
    # Contour sombre d'un pixel, comme les autres bâtons.
    pad = np.pad(a, 1)
    inside = pad[:-2, 1:-1] & pad[2:, 1:-1] & pad[1:-1, :-2] & pad[1:-1, 2:]
    col = small[..., :3] * np.where(a & ~inside, .62, 1)[..., None]
    out.alpha_composite(image(col, a.astype(float)))
    out.save(path('textures', 'item', 'staff', spell + '.png'))
    write(f'models/item/staff/{spell}.json', dict(parent='minecraft:item/handheld', textures=dict(layer0='arcanum:item/staff/' + spell)))
    write(f'items/{spell}_staff.json', dict(model=dict(type='minecraft:model', model='arcanum:item/staff/' + spell)))

# ---------------------------------------------------------------- modèles
FACES = ('north', 'south', 'east', 'west', 'up', 'down')

class Model:
    def __init__(self):
        self.e = []

    def box(self, a, b, tex, uv=None, rot=None, light=0, shade=True, faces=FACES, **per):
        """{@code uv} : (u0, v0, u1, v1) pour toutes les faces ; {@code per} : face = (texture, uv). {@code rot} : (x, y, z, origine) en degrés."""
        lo, hi = [min(p) for p in zip(a, b)], [max(p) for p in zip(a, b)]
        assert all(-16.001 <= v <= 32.001 for v in lo + hi), (a, b)
        self.e.append(dict(lo=lo, hi=hi, tex=tex, uv=uv, rot=rot, light=light, shade=shade, faces=faces, per=per))
        return self

    def round(self, axis, center, r, h0, h1, tex, uv=(0, 0, 16, 16), cap=None, steps=3, **kw):
        """Cylindre lissé : boîtes superposées. {@code uv} : bande de texture déroulée sur chaque côté."""
        o = [i for i in range(3) if i != axis]
        for s in range(1, steps + 1):
            t = math.pi / 2 * s / (steps + 1)
            a, b = [0, 0, 0], [0, 0, 0]
            a[axis], b[axis] = h0, h1
            spans = {}
            for c, i, v in zip(center, o, (r * math.cos(t), r * math.sin(t))):
                a[i], b[i] = c - v, c + v
                spans[i] = v / r
            per = {}
            names = {0: ('west', 'east'), 1: ('down', 'up'), 2: ('north', 'south')}
            for i in o:
                other = [q for q in o if q != i][0]
                u0, v0, u1, v1 = uv
                m, h = (u0 + u1) / 2, (u1 - u0) / 2 * spans[other]
                for n in names[i]:
                    per[n] = (tex, (m - h, v0, m + h, v1))
            for n in names[axis]:
                per[n] = (cap or tex, (8 - 8 * spans[o[0]], 8 - 8 * spans[o[1]], 8 + 8 * spans[o[0]], 8 + 8 * spans[o[1]]))
            self.box(a, b, tex, **kw, **per)
        return self

    def save(self, name):
        used, els = [], []
        for e in self.e:
            faces = {}
            for n in e['faces']:
                tex, uv = e['per'].get(n, (e['tex'], e['uv']))
                if tex not in used:
                    used.append(tex)
                faces[n] = dict(texture='#' + tex, tintindex=0, uv=[round(min(16, max(0, v)), 3) for v in (uv or (0, 0, 16, 16))])
            el = {'from': [round(v, 3) for v in e['lo']], 'to': [round(v, 3) for v in e['hi']], 'faces': faces}
            if e['light']:
                el['light_emission'] = e['light']
            if not e['shade']:
                el['shade'] = False
            if e['rot']:
                x, y, z, origin = e['rot']
                el['rotation'] = dict(origin=[round(v, 3) for v in origin], x=round(x, 3), y=round(y, 3), z=round(z, 3))
            els.append(el)
        tex = {t: 'arcanum:item/fx/' + t for t in used}
        write(f'models/fx/{name}.json', dict(textures=dict(particle=next(iter(tex.values())), **tex), elements=els))
        item(f'items/fx/{name}.json', f'arcanum:fx/{name}')
        return self
