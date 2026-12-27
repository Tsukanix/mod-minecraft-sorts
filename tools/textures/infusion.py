"""Table d'infusion, Bassin des souvenirs, bibliothèques enchantées, écran : textures, modèles, recettes. Lancer : python infusion.py"""
import json, os
import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage
from minerais import RES, TEX, N, rgb, bruit, cellules, coeur

A, D = f'{RES}/assets/arcanum', f'{RES}/data/arcanum'
y, x = np.mgrid[0:N, 0:N] + .5
TROP = 4                                            # les traits sont dessinés quatre fois trop grands, puis réduits

def j(chemin, o):
    os.makedirs(os.path.dirname(chemin), exist_ok=True)
    with open(chemin, 'w', encoding='utf-8', newline='\n') as f: f.write(json.dumps(o, indent=2, ensure_ascii=False) + '\n')

def ecrire(im, nom, alpha=None):
    os.makedirs(os.path.dirname(f'{TEX}/{nom}'), exist_ok=True)
    a = np.full(im.shape[:2], 255.) if alpha is None else alpha
    Image.fromarray(np.uint8(np.clip(np.dstack([im, a]), 0, 255)), 'RGBA').save(f'{TEX}/{nom}.png', optimize=True)

def trait(dessin, n=N):
    """Masque adouci (0 à 1) d'un dessin au trait, en unités de pixels finaux."""
    im = Image.new('L', (n * TROP, n * TROP)); d = ImageDraw.Draw(im); dessin(d, TROP)
    return np.asarray(im.resize((n, n), Image.BOX), float) / 255

def rune(d, k, c=32, r=26, e=1.6):
    """La rune de l'Accord : deux cercles, douze points dont un vide, et onze rayons qui n'atteignent pas le centre."""
    cercle = lambda q, w: d.ellipse([(c - q) * k, (c - q) * k, (c + q) * k, (c + q) * k], outline=255, width=round(w * k))
    cercle(r, e); cercle(r * .62, e * .8)
    for i in range(12):
        a = i / 12 * 2 * np.pi - np.pi / 2; px, py = c + np.cos(a) * r * .81, c + np.sin(a) * r * .81; q = r * .075
        d.ellipse([(px - q) * k, (py - q) * k, (px + q) * k, (py + q) * k], outline=255, width=round(e * .5 * k), fill=0 if i == 0 else 255)
        if i: d.line([(c + np.cos(a) * r * .28) * k, (c + np.sin(a) * r * .28) * k, (c + np.cos(a) * r * .55) * k, (c + np.sin(a) * r * .55) * k], fill=255, width=round(e * .8 * k))

def pierre(rng, teinte, k=.28):
    return rgb(teinte) * (1 - k / 2 + k * bruit(rng, 2.2) + (rng.random((N, N)) - .5) * .06)[..., None]

def cadre(im, larg, clair, sombre):
    """Bord biseauté : clair en haut et à gauche, sombre en bas et à droite."""
    b = np.minimum(np.minimum(x, y), np.minimum(N - x, N - y)) < larg
    haut = (np.minimum(x, y) <= np.minimum(N - x, N - y))
    return np.where(b[..., None], im * np.where(haut, clair, sombre)[..., None], im)

def lueur(im, masque, coul, halo=2.2, force=.75):
    flou = ndimage.gaussian_filter(masque, halo)
    im = im + rgb(coul) * np.clip(flou * 1.7, 0, 1)[..., None] * force
    return np.where((masque > .35)[..., None], rgb(coul) * .55 + 255 * .45 * masque[..., None], im)

def table():
    rng = np.random.default_rng(7)
    fond = cadre(pierre(rng, 0x2A2138), 3, 1.5, .65)
    r = trait(lambda d, k: rune(d, k, r=23))
    ecrire(lueur(fond, r, 0xB78CFF), 'block/infusion_table_top')
    # le côté : le plateau, une arche de quartz, l'améthyste qui remonte dedans (les douze pixels du haut du bloc)
    im = pierre(rng, 0x241C32); _, num = cellules(rng, 24)
    cristal = rgb(0x7B4FC8) * (.55 + .75 * rng.random(24)[num])[..., None]
    arche = (np.abs(x - 32) < 21) & (y > 30 + np.abs(x - 32) ** 2 / 60)
    quartz = (np.abs(x - 32) < 25) & (y > 26 + np.abs(x - 32) ** 2 / 60) & ~arche
    im = np.where(quartz[..., None], pierre(rng, 0xCFC6D8, .16), im)
    haut = 62 - 26 * np.exp(-((x - 32) / 9) ** 2) - 4 * np.abs(((x / 5) % 2) - 1)
    im = np.where(arche[..., None], np.where((y > haut)[..., None], cristal, im * .55), im)
    im = np.where(((y >= 16) & (y < 24))[..., None], pierre(rng, 0x3A2D50) * np.where(y < 18, 1.5, 1)[..., None], im)
    im = np.where((y >= 60)[..., None], im * .6, im)
    ecrire(im, 'block/infusion_table_side')
    r = trait(rune); halo = np.clip(ndimage.gaussian_filter(r, 2) * 2, 0, 1)
    ecrire(rgb(0xA070FF) * (1 - r[..., None]) + rgb(0xF2E8FF) * r[..., None], 'entity/infusion_rune', np.clip(r * 255 + halo * 120, 0, 255))
    boite = lambda a, b, f: {'from': a, 'to': b, 'faces': f}
    cote = {'texture': '#side', 'uv': [0, 4, 16, 16]}
    j(f'{A}/models/block/infusion_table.json', {'parent': 'minecraft:block/block', 'textures': {'particle': '#side', 'side': 'arcanum:block/infusion_table_side', 'top': 'arcanum:block/infusion_table_top'},
        'elements': [boite([0, 0, 0], [16, 12, 16], {**{f: {**cote, 'cullface': f} for f in ('north', 'south', 'east', 'west')}, 'up': {'texture': '#top', 'uv': [0, 0, 16, 16]}, 'down': {'texture': '#top', 'uv': [0, 0, 16, 16], 'cullface': 'down'}})]})

def bassin():
    rng = np.random.default_rng(12)
    bord, num = cellules(rng, 22); ton = rng.random(22)[num]
    im = rgb(0x7A55C0) * (.62 + .62 * ton)[..., None] + rgb(0xD9C4FF) * np.clip(1 - np.abs(bord - 1.2), 0, 1)[..., None] * .5
    ecrire(im, 'block/memory_basin')
    # l'eau claire : des anneaux qui s'éloignent, et des lueurs qui dorment au fond
    d = np.hypot(x - 32, y - 32); o = np.sin(d * .62 + bruit(rng, 5) * 3) * .5 + .5
    eau = rgb(0x4A66C8) * (.8 + .35 * o)[..., None] + rgb(0xBFD8FF) * np.clip(o - .82, 0, 1)[..., None] * 2.6
    for _ in range(9):
        px, py = rng.uniform(10, 54, 2); eau += rgb(0xE0C8FF) * np.exp(-((x - px) ** 2 + (y - py) ** 2) / 7)[..., None] * .85
    ecrire(eau, 'block/memory_basin_water')
    F = ('north', 'south', 'east', 'west', 'up', 'down')
    boite = lambda a, b, t='#stone': {'from': a, 'to': b, 'faces': {f: {'texture': t} for f in F}}
    j(f'{A}/models/block/memory_basin.json', {'parent': 'minecraft:block/block', 'textures': {'particle': '#stone', 'stone': 'arcanum:block/memory_basin', 'water': 'arcanum:block/memory_basin_water'}, 'elements': [
        boite([3, 0, 3], [13, 2, 13]), boite([5, 2, 5], [11, 5, 11]), boite([2, 5, 2], [14, 7, 14]),
        boite([1, 7, 1], [15, 13, 3]), boite([1, 7, 13], [15, 13, 15]), boite([1, 7, 3], [3, 13, 13]), boite([13, 7, 3], [15, 13, 13]),
        {'from': [3, 7, 3], 'to': [13, 12.2, 13], 'shade': False, 'light_emission': 9, 'faces': {'up': {'texture': '#water', 'uv': [0, 0, 16, 16]}}}]})

def bibliotheque(nom, graine, bois, clair, dos, brille, motif=None):
    rng = np.random.default_rng(graine)
    im = motif(rng) if motif else pierre(rng, bois)
    im = cadre(im, 4, 1.35, .7)
    for y0 in (6, 36):
        niche = (x > 5) & (x < 59) & (y > y0) & (y < y0 + 23); im = np.where(niche[..., None], rgb(bois) * .28, im)
        px = 6
        while px < 57:
            w = int(rng.integers(4, 8)); h = int(rng.integers(15, 21)); w = min(w, 58 - px)
            c = rgb(dos[int(rng.integers(len(dos)))]); livre = (x > px) & (x < px + w) & (y > y0 + 22 - h) & (y < y0 + 23)
            u = (x - px) / max(w, 1); im = np.where(livre[..., None], c * (1.15 - .6 * np.abs(u - .35))[..., None], im)
            if w > 4 and rng.random() < .75:
                for q in ((.25, .32) if rng.random() < .5 else (.5,)):
                    ligne = livre & (np.abs(y - (y0 + 22 - h * (1 - q))) < 1.1); im = np.where(ligne[..., None], rgb(brille), im)
            px += w
        im = np.where(((y >= y0 + 23) & (y < y0 + 26) & (x > 3) & (x < 61))[..., None], rgb(clair) * (.85 + .3 * bruit(rng, 2))[..., None], im)
    ecrire(im, f'block/library_{nom}_side')
    haut = cadre(motif(rng) if motif else pierre(rng, bois), 5, 1.35, .7)
    ecrire(lueur(haut, trait(lambda d, k: rune(d, k, r=15, e=1.3)), brille, 1.6, .5), f'block/library_{nom}_top')
    j(f'{A}/models/block/library_{nom}.json', {'parent': 'minecraft:block/cube_column', 'textures': {'end': f'arcanum:block/library_{nom}_top', 'side': f'arcanum:block/library_{nom}_side'}})

def ecran():
    """Le fond de l'écran : un panneau d'ardoise violette, trois places, un grand cadre pour les sorts."""
    im = Image.new('RGBA', (256, 256)); d = ImageDraw.Draw(im); W, H = 200, 192
    d.rounded_rectangle([0, 0, W - 1, H - 1], 4, fill=(0x12, 0x0C, 0x1E, 255)); d.rounded_rectangle([1, 1, W - 2, H - 2], 3, fill=(0xC9, 0xBE, 0xD8, 255))
    d.rectangle([3, 3, W - 2, H - 2], fill=(0x6E, 0x5F, 0x86, 255)); d.rectangle([3, 3, W - 4, H - 4], fill=(0xA8, 0x9B, 0xBC, 255))
    def creux(a, b, c, e, fond):
        d.rectangle([a - 1, b - 1, c + 1, e + 1], fill=(0xE4, 0xDC, 0xF0, 255)); d.rectangle([a - 1, b - 1, c, e], fill=(0x2E, 0x24, 0x40, 255)); d.rectangle([a, b, c, e], fill=fond)
    case = (0x7D, 0x70, 0x94, 255); gris = (0x5F, 0x53, 0x76, 255)
    for i, sy in enumerate((22, 44, 66)):
        creux(15, sy, 30, sy + 15, case)
        if i == 0: d.line([18, sy + 12, 27, sy + 3], fill=gris, width=2); d.line([18, sy + 8, 22, sy + 12], fill=gris)      # une épée
        if i == 1: d.line([19, sy + 13, 25, sy + 5], fill=gris, width=2); d.ellipse([23, sy + 2, 28, sy + 7], outline=gris)  # un bâton
        if i == 2: d.polygon([(23, sy + 2), (28, sy + 7), (25, sy + 13), (20, sy + 13), (18, sy + 7)], outline=gris)          # un minerai
    creux(41, 22, 191, 77, (0x17, 0x10, 0x2A, 255))
    for r in range(3):
        for c in range(9): creux(20 + c * 18, 110 + r * 18, 35 + c * 18, 125 + r * 18, case)
    for c in range(9): creux(20 + c * 18, 168, 35 + c * 18, 183, case)
    os.makedirs(f'{TEX}/gui', exist_ok=True); im.save(f'{TEX}/gui/infusion_table.png', optimize=True)

def bloc(nom):
    j(f'{A}/blockstates/{nom}.json', {'variants': {'': {'model': f'arcanum:block/{nom}'}}})
    j(f'{A}/items/{nom}.json', {'model': {'type': 'minecraft:model', 'model': f'arcanum:block/{nom}'}})
    j(f'{D}/loot_table/blocks/{nom}.json', {'type': 'minecraft:block', 'pools': [{'condition': {'type': 'minecraft:survives_explosion'}, 'entries': [{'type': 'minecraft:item', 'name': f'arcanum:{nom}'}], 'rolls': 1}], 'random_sequence': f'arcanum:blocks/{nom}'})

def recette(nom, motif, **cle):
    j(f'{D}/recipe/{nom}.json', {'type': 'minecraft:crafting_shaped', 'category': 'misc', 'key': cle, 'pattern': motif, 'result': {'id': f'arcanum:{nom}'}})

if __name__ == '__main__':
    table(); bassin(); ecran()
    noir = lambda rng: coeur(rng, 30)[0]
    bibliotheque('braseane', 21, 0x2B2527, 0xB4633E, (0x7A2A18, 0x3A3032, 0xB0562E, 0x55403A, 0x8C3A1C), 0xFF9A3C, noir)
    bibliotheque('nom', 22, 0xE4DEE6, 0xF6F2F4, (0xF2EDF2, 0xC9BED8, 0xDCD2E4, 0xB49AD8, 0xE8E2EA), 0x9A6BE0)
    # monde : bois, ferrure, cinq dos de livres, lueur, puis la fabrication (coins, haut, minerai, relique)
    MONDES = {
        'liesse': (0xD8C48C, 0xF0C040, (0xB82820, 0xE8A828, 0xF4E6C0, 0x8C1C18, 0xD46A20), 0xFFC83C, 'sandstone', 'red_banner', 'feast_amber', 'garance_ribbon'),
        'murval': (0x6E7074, 0x3C2E22, (0x4A4E56, 0x7C838C, 0x3A2C20, 0x949CA6, 0x5A4632), 0xDDE8F4, 'stone_bricks', 'dark_oak_log', 'watchstone', 'vault_nail'),
        'seve': (0x4A6A2C, 0x7A5A34, (0x3C8A3C, 0x86B848, 0xD8709C, 0x2C5A24, 0xC8B060), 0x9ADF8C, 'moss_block', 'flowering_azalea', 'sapstone', 'patient_seed'),
        'ondelune': (0x3E8A84, 0x9ADCD0, (0x1C5A78, 0x48B0B0, 0xD4FFF2, 0x2C7898, 0x86D0C8), 0x8AE0D2, 'prismarine', 'blue_stained_glass', 'tide_pearl', 'silver_mouth'),
        'brises': (0xD8CCA8, 0xF6FAFF, (0xF0F4FA, 0xA8C4E4, 0xE4D8B4, 0xC4D8F0, 0x8CA8D0), 0xC8E0FF, 'birch_planks', 'white_wool', 'plumestone', 'anchor_feather'),
        'blancveille': (0x7CB0E0, 0xE8F6FF, (0x4878A8, 0xC8E8FC, 0x305880, 0x98CAEE, 0xE4F4FF), 0xBFF0FF, 'blue_ice', 'soul_lantern', 'vigil_tear', 'pit_key'),
        'midi': (0xA85C38, 0xF0C040, (0xD8A838, 0xF4E2A8, 0x8C3C20, 0xE88C34, 0xFFE68C), 0xFFE68C, 'terracotta', 'gold_block', 'noon_glass', 'golden_lid'),
        'colossie': (0x8E8E8A, 0x44464A, (0xCDBE96, 0x7A7468, 0xE6DBB8, 0x5C5A54, 0xA8966E), 0xF6F0DA, 'chiseled_stone_bricks', 'iron_chain', 'giant_bone', 'broken_link'),
        'marge': (0x4A3420, 0xC8A860, (0x1A1628, 0x5C4C88, 0xE8DCC0, 0x2C2440, 0x8C7848), 0x9A8CF0, 'book', 'candle', 'hard_ink', 'torn_page'),
        'cendreval': (0x5C5E58, 0x8A8E94, (0x3A3B40, 0x7E3A1C, 0x9A9C9E, 0x5A2A18, 0x54565C), 0xE07038, 'tuff', 'iron_block', 'cinder_iron', 'cracked_helm')}
    for i, (nom, (bois, clair, dos, brille, *_)) in enumerate(MONDES.items()): bibliotheque(nom, 31 + i, bois, clair, dos, brille)
    for b in ('infusion_table', 'memory_basin', 'library_braseane', 'library_nom', *('library_' + n for n in MONDES)): bloc(b)
    m = 'minecraft:'
    for nom, (*_, coin, haut, gemme, relique) in MONDES.items(): recette('library_' + nom, ['PCP', 'HBH', 'PTP'], P=m + coin, C=m + haut, H='arcanum:' + gemme, B=m + 'bookshelf', T='arcanum:' + relique)
    recette('memory_basin', ['A A', 'ACA', ' D '], A=m + 'amethyst_block', C=m + 'cauldron', D=m + 'diamond')
    recette('infusion_table', [' D ', 'AQA', 'OOO'], D=m + 'diamond', A=m + 'amethyst_block', Q=m + 'book', O=m + 'obsidian')
    recette('library_braseane', ['PCP', 'HBH', 'PTP'], P=m + 'polished_blackstone', C=m + 'copper_block', H='arcanum:forge_heart', B=m + 'bookshelf', T='arcanum:ildric_tongs')
    recette('library_nom', ['QAQ', 'ABA', 'QTQ'], Q=m + 'quartz_block', A=m + 'amethyst_shard', B=m + 'bookshelf', T='arcanum:tome_2')
    for tag, noms in (('mineable/pickaxe', ('infusion_table', 'memory_basin', 'library_braseane', *(f'library_{n}' for n in MONDES if n not in ('brises', 'marge')))), ('mineable/axe', ('library_nom', 'library_brises', 'library_marge'))):
        p = f'{RES}/data/minecraft/tags/block/{tag}.json'; o = json.load(open(p, encoding='utf-8')); o['values'] += [f'arcanum:{n}' for n in noms if f'arcanum:{n}' not in o['values']]; j(p, o)
