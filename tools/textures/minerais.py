"""Les minerais des mondes : textures (64 × 64) et fichiers de chaque bloc. Lancer depuis tools/textures : python minerais.py"""
import json, os
import numpy as np
from PIL import Image
from scipy import ndimage

RES = '../../src/main/resources'
TEX = f'{RES}/assets/arcanum/textures'
N = 64
rgb = lambda h: np.array([h >> 16 & 255, h >> 8 & 255, h & 255], float)

def bruit(rng, s):
    """Bruit doux qui se répète d'un bord à l'autre."""
    a = ndimage.gaussian_filter(rng.random((N, N)), s, mode='wrap')
    return (a - a.min()) / (a.max() - a.min())

def cellules(rng, n):
    """Distance au bord des morceaux d'une pierre cassée, et numéro du morceau ; se répète aussi."""
    pts = rng.random((n, 2)) * N
    y, x = np.mgrid[0:N, 0:N] + .5
    d = np.stack([np.min([np.hypot(x - px - i * N, y - py - j * N) for i in (-1, 0, 1) for j in (-1, 0, 1)], 0) for px, py in pts])
    o = np.sort(d, 0)
    return o[1] - o[0], d.argmin(0)

def ardoise(rng):
    """La pierre profonde : des lits horizontaux, sombres."""
    a = ndimage.gaussian_filter(rng.random((N, N)), (1.1, 5), mode='wrap'); a = (a - a.min()) / (a.max() - a.min())
    k = .72 + .5 * a + (rng.random((N, N)) - .5) * .08
    k[a < .3] *= .72
    return rgb(0x504F55) * k[..., None]

def coeur(rng, n):
    """Noir fendu de rouge : la braise est au fond des fentes, plus claire au milieu."""
    bord, num = cellules(rng, n)
    ton = rng.random(n)[num]
    im = rgb(0x1B1718) * (.75 + .7 * ton + .5 * (bruit(rng, 1) - .5))[..., None]
    im += (rgb(0x5C4A48) * np.clip(1 - np.abs(bord - 3.2), 0, 1)[..., None]) * .55      # l'arête accroche la lumière
    feu = np.clip(1.9 - bord, 0, 1.9) / 1.9 * (.55 + .75 * bruit(rng, 5))
    for seuil, c in ((.18, 0x5E1408), (.38, 0xB4300C), (.6, 0xF2701A), (.82, 0xFFC04A)):
        im = np.where((feu > seuil)[..., None], rgb(c), im)
    return im, feu

def ecrire(im, chemin, alpha=None):
    a = np.full((N, N), 255.) if alpha is None else alpha
    Image.fromarray(np.uint8(np.clip(np.dstack([im, a]), 0, 255)), 'RGBA').save(f'{TEX}/{chemin}.png', optimize=True)

def forge_heart():
    rng = np.random.default_rng(41)
    im, _ = coeur(rng, 26)
    ecrire(im, 'block/forge_heart_block')
    # le minerai : trois éclats pris dans l'ardoise, une ombre autour, la roche rougie de près
    roche = ardoise(rng); y, x = np.mgrid[0:N, 0:N] + .5
    dist = np.min([np.hypot((x - cx) / rx, (y - cy) / ry) for cx, cy, rx, ry in ((21, 20, 13, 10), (45, 33, 11, 13), (20, 47, 11, 9), (47, 55, 6, 5), (50, 9, 6, 5))], 0) + (bruit(rng, 2) - .5) * .5
    eclat, feu = coeur(rng, 34)
    chaud = np.clip(1.75 - dist, 0, 1)[..., None] * (dist > 1)[..., None]
    im = roche * (1 - .25 * chaud) + rgb(0x8A2408) * chaud * .3
    im = np.where(((dist > .93) & (dist < 1.1))[..., None], rgb(0x120E0F), im)
    im = np.where((dist <= .93)[..., None], eclat, im)
    ecrire(im, 'block/forge_heart_ore')
    # le morceau : un caillou anguleux, une grande fente en travers
    ang = np.arctan2(y - 32, x - 32); r = np.hypot(x - 32, (y - 33) * 1.08)
    bords = 22 + 3.2 * np.cos(ang * 3 + .6) + 2.4 * np.cos(ang * 5 + 2) + 1.2 * np.cos(ang * 9)
    im, feu = coeur(np.random.default_rng(5), 9)
    lum = np.clip(1.25 - ((x - 20) + (y - 18)) / 70, .55, 1.35)[..., None]
    im = np.where((feu > .18)[..., None], im, im * lum * 1.35)
    im = np.where((r > bords - 1.6)[..., None], rgb(0x0C090A), im)
    ecrire(im, 'item/forge_heart', np.where(r < bords, 255., 0))

# ---------------------------------------------------------------- les dix autres : une matière, un signe à reconnaître, une silhouette
Y, X = np.mgrid[0:N, 0:N] + .5
def pierre(rng):
    a = bruit(rng, 2.2) * .6 + bruit(rng, .8) * .4
    return rgb(0x7E7E80) * (.78 + .42 * a)[..., None]

def matiere(rng, tons, n=0, s=4):
    """Du plus sombre au plus clair, par plaques nettes ; avec n, la pierre est cassée en n morceaux."""
    t = bruit(rng, s) * .7 + bruit(rng, 1.2) * .3
    if n:
        bord, num = cellules(rng, n); t = t * .45 + rng.random(n)[num] * .55; t = np.where(bord < 1.1, t * .35, np.where(bord < 2.2, np.minimum(1, t + .3), t))
    t = (t - t.min()) / (t.max() - t.min())
    return np.array([rgb(c) for c in tons])[np.minimum((t * len(tons)).astype(int), len(tons) - 1)]

def etincelles(im, rng, c, k=16):
    for px, py in rng.integers(4, 60, (k, 2)): im[(abs(X - px - .5) + abs(Y - py - .5)) < 2.1] = rgb(c); im[int(py), int(px)] = rgb(0xFFF0C0)
    return im
def ligne(im, rng, c, k=1): im[abs(Y - 32 - 1.5 * np.sin(X / 9)) < 2.2] = rgb(c); im[abs(Y - 32 - 1.5 * np.sin(X / 9)) < .9] = 255; return im
def feuille(im, rng, c, k=1):
    for cx, cy, a in ((32, 32, .7),):
        u = (X - cx) * np.cos(a) + (Y - cy) * np.sin(a); v = -(X - cx) * np.sin(a) + (Y - cy) * np.cos(a); f = abs(v) < 7.5 * np.cos(np.clip(u / 15, -1, 1) * np.pi / 2)
        im[f] = im[f] * .25 + rgb(c) * .75; im[f & ((abs(v) < .8) | (abs((u - abs(v)) % 6 - 3) < .6))] = rgb(0xCFF08A)
    return im
def nacre(im, rng, c, k=1): d = np.hypot(X - 24, Y - 22); im = im * (1.25 - d / 95)[..., None]; im[abs(d - 17) < 1.2] = rgb(c); im[d < 5] = 255; return im
def barbes(im, rng, c, k=1): im[(abs((X + Y * .5) % 11 - 5.5) < .8) & (bruit(rng, 3) > .35)] = rgb(c); im[abs(X - Y * .5 - 16) < 1] = 255; return im
def coeur_clair(im, rng, c, k=1): d = np.hypot(X - 32, Y - 34); w = np.clip(1 - d / 17, 0, 1)[..., None]; return im * (1 - w) + rgb(c) * w
def rayons(im, rng, c, k=1): im[abs((X + Y) % 32 - 10) < 2.2] = rgb(c); im[abs((X + Y) % 32 - 15) < .8] = rgb(c); return im
def pores(im, rng, c, k=22):
    for px, py in rng.integers(2, 62, (k, 2)): im[np.hypot((X - px) * .6, Y - py) < 1.7] = rgb(c)
    return im
def lettres(im, rng, c, k=9):
    for px, py in rng.integers(6, 54, (k, 2)):
        for i in range(3):
            a = int(rng.integers(0, 6)); im[py:py + 7, px + (a % 3) * 2] = rgb(c); im[py + a, px:px + 5] = rgb(c)
    return im
def rouille(im, rng, c, k=1): t = bruit(rng, 4); im[t > .62] = rgb(c); im[(t > .74)] = rgb(0xC06A34); return im

# nom : graine, tons, morceaux, signe, couleur du signe, silhouette (rayon, lobes, étirement)
AUTRES = {
    'feast_amber': (51, (0x7A3E08, 0xB8660E, 0xE8981C, 0xFFC63C, 0xFFE68A), 14, etincelles, 0xE02818, (21, (5, 2.0), 1.0)),
    'watchstone': (52, (0x3A3E44, 0x555B63, 0x727983, 0x8F97A2), 16, ligne, 0xDDE8F4, (22, (4, 3.0), 1.15)),
    'sapstone': (53, (0x0F4A24, 0x1E7034, 0x36964A, 0x62BE66, 0x9ADF8C), 0, feuille, 0x2C5A14, (22, (3, 2.6), .95)),
    'tide_pearl': (54, (0x0E5C66, 0x1D8A90, 0x46B8B2, 0x8AE0D2, 0xD4FFF2), 0, nacre, 0xB8F6FF, (20, (3, 0), 1.0)),
    'plumestone': (55, (0xA9BBD2, 0xC8D7E8, 0xE2ECF6, 0xF6FAFF), 0, barbes, 0x8FA8CC, (23, (2, 5.5), .8)),
    'vigil_tear': (56, (0x3E78B4, 0x68A4D8, 0x98CAEE, 0xC8E8FC), 9, coeur_clair, 0xF4FFFF, (20, (1, 5.0), .82)),
    'noon_glass': (57, (0xD8A838, 0xF0CC5C, 0xFFE68C, 0xFFF6C4), 0, rayons, 0xFFFFF0, (22, (6, 2.2), 1.0)),
    'giant_bone': (58, (0xA8966E, 0xCDBE96, 0xE6DBB8, 0xF6F0DA), 0, pores, 0x7A6844, (21, (2, 6.0), 1.25)),
    'hard_ink': (59, (0x07060E, 0x12101F, 0x211D36, 0x383258), 12, lettres, 0x9A8CF0, (21, (4, 2.4), 1.0)),
    'cinder_iron': (60, (0x26272A, 0x3A3B40, 0x505258, 0x6C6F76), 18, rouille, 0x7E3A1C, (22, (5, 3.0), 1.1)),
}
def autre(nom):
    graine, tons, n, signe, c, (r0, (lobes, creux), haut) = AUTRES[nom]; rng = np.random.default_rng(graine)
    plein = lambda: np.array(signe(np.array(matiere(rng, tons, n), float), rng, c), float)
    im = plein(); bord = np.minimum.reduce([X, Y, N - X, N - Y]); im = np.where((bord < 2)[..., None], im * .62, np.where((bord < 4)[..., None], np.minimum(255, im * 1.18), im)); ecrire(im, f'block/{nom}_block')
    taches = [(18 + rng.random() * 8, 18 + rng.random() * 6, 13, 11), (44, 28 + rng.random() * 8, 11, 12), (22 + rng.random() * 6, 47, 12, 9), (50, 53, 7, 6), (48, 9, 6, 5)]
    dist = np.min([np.hypot((X - cx) / rx, (Y - cy) / ry) for cx, cy, rx, ry in taches], 0) + (bruit(rng, 1.8) - .5) * .5
    roche = pierre(rng); im = np.where((dist < 1.12)[..., None], roche * .5, roche); ecl = plein(); lum = np.clip(1.3 - (X + Y) / 210, .8, 1.3)[..., None]
    im = np.where((dist < .95)[..., None], ecl * lum, im); im = np.where(((dist < .95) & (dist > .84))[..., None], im * .7, im); ecrire(im, f'block/{nom}_ore')
    ang = np.arctan2(Y - 32, X - 32) + np.pi / 2; r = np.hypot((X - 32) * haut, (Y - 33) / max(haut, .9)); bords = r0 + creux * np.cos(ang * lobes) + (1.2 * np.cos(ang * 7) if creux and lobes > 1 else 0)
    im = plein() * np.clip(1.3 - ((X - 20) + (Y - 18)) / 80, .6, 1.35)[..., None]; im = np.where((r > bords - 1.8)[..., None], rgb(tons[0]) * .45, im); ecrire(im, f'item/{nom}', np.where(r < bords, 255., 0))

def fichiers(nom):
    A, D = f'{RES}/assets/arcanum', f'{RES}/data'
    def j(chemin, o):
        os.makedirs(os.path.dirname(chemin), exist_ok=True)
        with open(chemin, 'w', encoding='utf-8', newline='\n') as f: f.write(json.dumps(o, indent=2, ensure_ascii=False) + '\n')
    for b in (f'{nom}_ore', f'{nom}_block'):
        j(f'{A}/blockstates/{b}.json', {'variants': {'': {'model': f'arcanum:block/{b}'}}})
        j(f'{A}/models/block/{b}.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'arcanum:block/{b}'}})
        j(f'{A}/items/{b}.json', {'model': {'type': 'minecraft:model', 'model': f'arcanum:block/{b}'}})
    j(f'{A}/models/item/{nom}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'arcanum:item/{nom}'}})
    j(f'{A}/items/{nom}.json', {'model': {'type': 'minecraft:model', 'model': f'arcanum:item/{nom}'}})
    entier = lambda b: {'type': 'minecraft:item', 'name': f'arcanum:{b}'}
    j(f'{D}/arcanum/loot_table/blocks/{nom}_block.json', {'type': 'minecraft:block', 'pools': [{'condition': {'type': 'minecraft:survives_explosion'}, 'entries': [entier(f'{nom}_block')], 'rolls': 1}], 'random_sequence': f'arcanum:blocks/{nom}_block'})
    j(f'{D}/arcanum/loot_table/blocks/{nom}_ore.json', butin(nom))
    j(f'{D}/arcanum/recipe/{nom}_block.json', {'type': 'minecraft:crafting_shaped', 'category': 'building', 'key': {'#': f'arcanum:{nom}'}, 'pattern': ['###'] * 3, 'result': {'id': f'arcanum:{nom}_block'}})
    j(f'{D}/arcanum/recipe/{nom}_from_block.json', {'type': 'minecraft:crafting_shapeless', 'category': 'misc', 'ingredients': [f'arcanum:{nom}_block'], 'result': {'id': f'arcanum:{nom}', 'count': 9}})

# comme le minerai de diamant du jeu : toucher de soie, sinon un morceau, plus avec Fortune
def butin(nom):
    return {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:alternatives', 'children': [
        {'type': 'minecraft:item', 'name': f'arcanum:{nom}_ore', 'condition': 'minecraft:tool/can_silk_touch'},
        {'type': 'minecraft:item', 'name': f'arcanum:{nom}', 'modifier': [{'type': 'minecraft:apply_bonus', 'enchantment': 'minecraft:fortune', 'formula': 'minecraft:ore_drops'}, {'type': 'minecraft:explosion_decay'}]}]}]}],
        'random_sequence': f'arcanum:blocks/{nom}_ore'}

if __name__ == '__main__':
    for dessin in (forge_heart,):
        dessin()
        fichiers(dessin.__name__)
    for nom in AUTRES:
        autre(nom)
        fichiers(nom)
    noms = [f'arcanum:{d}_{b}' for d in ('forge_heart', *AUTRES) for b in ('ore', 'block')]
    for tag in ('mineable/pickaxe', 'needs_iron_tool'):
        p = f'{RES}/data/minecraft/tags/block/{tag}.json'
        o = json.load(open(p, encoding='utf-8')) if os.path.exists(p) else {'replace': False, 'values': []}
        o['values'] += [n for n in noms if n not in o['values']]
        with open(p, 'w', encoding='utf-8', newline='\n') as f: f.write(json.dumps(o, indent=2) + '\n')
