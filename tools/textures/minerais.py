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
    noms = [f'arcanum:{d.__name__}_{b}' for d in (forge_heart,) for b in ('ore', 'block')]
    for tag in ('mineable/pickaxe', 'needs_iron_tool'):
        p = f'{RES}/data/minecraft/tags/block/{tag}.json'
        o = json.load(open(p, encoding='utf-8')) if os.path.exists(p) else {'replace': False, 'values': []}
        o['values'] += [n for n in noms if n not in o['values']]
        with open(p, 'w', encoding='utf-8', newline='\n') as f: f.write(json.dumps(o, indent=2) + '\n')
