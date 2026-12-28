"""Les armes de la 1.0 : textures (64 × 64), modèles, objets, recettes et étiquettes. Lancer depuis tools/textures : python armes.py"""
import json, os
import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage

RES = '../../src/main/resources'
A, D = f'{RES}/assets/arcanum', f'{RES}/data'
N, TROP = 64, 4                                     # dessiné quatre fois trop grand, puis réduit
R2 = 2 ** .5

# matière : (sombre, moyen, clair, éclat), ingrédient de la recette
MATIERES = {
    'wooden': ((0x4A3318, 0x7A5A2E, 0xA8834A, 0xC9A468), '#minecraft:planks'),
    'stone': ((0x4A4A4E, 0x74747A, 0x9C9CA3, 0xC2C2C8), '#minecraft:stone_tool_materials'),
    'copper': ((0x7A3A22, 0xB8603C, 0xE08A62, 0xFFC09A), 'minecraft:copper_ingot'),
    'golden': ((0x9A6A12, 0xDDA52A, 0xFFD95A, 0xFFF6B8), 'minecraft:gold_ingot'),
    'iron': ((0x5E6672, 0x9AA3AE, 0xD2D9E0, 0xFFFFFF), 'minecraft:iron_ingot'),
    'diamond': ((0x146A72, 0x2FB5B0, 0x74EBDD, 0xD8FFF6), 'minecraft:diamond'),
    'netherite': ((0x241F24, 0x40383F, 0x62555D, 0x94828A), None),
}
CUIR, BOIS, OR, SOIE = (0x2A1A12, 0x54331F, 0x7D5232), (0x3C2612, 0x6A4522, 0x986A38), (0x7A5214, 0xC8952E, 0xFFDC82), (0x3A1420, 0x8A2A3E, 0xD0556A)

def rvb(h): return (h >> 16 & 255, h >> 8 & 255, h & 255, 255)

class Dessin:
    """Une arme posée en diagonale : s va du pommeau (en bas à gauche) à la pointe, t est la largeur (positif : en haut à gauche)."""
    def __init__(self): self.im = Image.new('RGBA', (N * TROP,) * 2); self.d = ImageDraw.Draw(self.im)
    def px(self, s, t): return ((5 + (s - t) / R2) * TROP, (59 - (s + t) / R2) * TROP)
    def forme(self, pts, c): self.d.polygon([self.px(*p) for p in pts], fill=rvb(c))
    def trait(self, pts, c, w): self.d.line([self.px(*p) for p in pts], fill=rvb(c), width=round(w * TROP), joint='curve')
    def rond(self, s, t, r, c): x, y = self.px(s, t); r *= TROP; self.d.ellipse([x - r, y - r, x + r, y + r], fill=rvb(c))
    def deux(self, haut, bas, clair, sombre):
        """Une forme en deux pans : celui du haut prend la lumière."""
        self.forme(bas, sombre); self.forme(haut, clair)
    def fin(self, nom, bord=0x17121C):
        im = np.asarray(self.im.resize((N, N), Image.BOX), float); a = im[..., 3] > 110
        c = np.where(a[..., None], im[..., :3] / np.maximum(im[..., 3:], 1) * 255, 0)
        tour = ndimage.binary_dilation(a) & ~a
        c[tour] = rvb(bord)[:3]
        out = np.dstack([c, np.where(a | tour, 255, 0)])
        Image.fromarray(np.uint8(np.clip(out, 0, 255)), 'RGBA').save(f'{A}/textures/item/{nom}.png', optimize=True)

def poignee(g, s0, s1, w, tons, pas=3):
    """Une poignée ronde, avec ses tours de cuir ou de soie."""
    g.trait([(s0, 0), (s1, 0)], tons[0], w); g.trait([(s0, w * .18), (s1, w * .18)], tons[1], w * .55)
    s = s0 + 1
    while s < s1: g.trait([(s, -w / 2), (s + 1.3, w / 2)], tons[2], .8); s += pas

def epee(m):
    g = Dessin(); k = MATIERES[m][0]
    poignee(g, 4, 20, 3.6, CUIR); g.rond(3, 0, 2.8, OR[1]); g.rond(2.6, .8, 1.3, OR[2])
    lame = lambda q: [(21, 0), (21, q), (62, q * .82), (72, 0)]
    g.deux(lame(5.4), lame(-5.4), k[2], k[1])
    g.trait([(24, 0), (60, 0)], k[0], 1.5); g.trait([(24, 4.5), (62, 3.8), (71, .4)], k[3], .9); g.trait([(24, -4.6), (62, -3.9)], k[0], .7)
    g.forme([(19, -11), (22.5, -9.5), (22.5, 9.5), (19, 11), (17.6, 9), (19, 0), (17.6, -9)], OR[1]); g.trait([(21.6, 9), (21.6, -9)], OR[2], 1)
    g.rond(20.3, 0, 2.4, k[1]); g.rond(20.7, .6, 1, k[3])
    g.fin(f'{m}_greatsword')

def katana(m):
    g = Dessin(); k = MATIERES[m][0]
    courbe = lambda s: 3.4 * ((s - 20) / 50) ** 2 * -1 + 1.4              # la lame se courbe vers le tranchant
    s = np.linspace(20, 68, 14); dos = [(a, courbe(a) + 1.9) for a in s]; fil = [(a, courbe(a) - 1.9) for a in s]; mil = [(a, courbe(a)) for a in s]
    pointe = (72, courbe(72) + .6)
    g.forme(dos + [pointe] + mil[::-1], k[1]); g.forme(mil + [pointe] + fil[::-1], k[2]); g.trait(fil[1:] + [pointe], k[3], .8); g.trait(dos, k[0], .8)
    poignee(g, 3, 18, 3.4, SOIE, 2.6); g.rond(3, 0, 1.9, OR[1])
    g.forme([(18, -4.6), (20.4, -4.6), (20.4, 4.8), (18, 4.8)], OR[1]); g.trait([(19.9, -4), (19.9, 4.4)], OR[2], .8)
    g.fin(f'{m}_katana')

def dague(m):
    g = Dessin(); k = MATIERES[m][0]; z = 13                                # posée au milieu de la case
    poignee(g, z + 2, z + 14, 3.6, CUIR); g.rond(z + 2, 0, 2.6, OR[1]); g.rond(z + 1.6, .7, 1.1, OR[2])
    lame = lambda q: [(z + 16, 0), (z + 16, q * .8), (z + 24, q), (z + 35, q * .6), (z + 43, 0)]
    g.deux(lame(4.4), lame(-4.4), k[2], k[1]); g.trait([(z + 17, 0), (z + 36, 0)], k[0], 1.1); g.trait([(z + 17, 3), (z + 24, 3.8), (z + 35, 2.2)], k[3], .9)
    g.forme([(z + 13.6, -6.5), (z + 17, -8), (z + 16.8, 8), (z + 13.6, 6.5)], OR[1]); g.trait([(z + 16, -6.6), (z + 16, 6.6)], OR[2], .9)
    g.fin(f'{m}_dagger')

def hache(m):
    g = Dessin(); k = MATIERES[m][0]
    g.trait([(3, 0), (68, 0)], BOIS[0], 3.6); g.trait([(3, .7), (68, .7)], BOIS[1], 2); g.trait([(6, 1.2), (66, 1.2)], BOIS[2], .7)
    poignee(g, 5, 19, 4, CUIR); g.rond(3, 0, 2.4, k[1])
    for c in (1, -1):                                                       # deux fers en croissant
        a, b, t = (k[1], k[2], k[3]) if c > 0 else (k[0], k[1], k[2])
        fer = [(50, 1.5), (47, 8), (41, 14.5), (47, 17.5), (55, 18.6), (63, 17.5), (69, 14.5), (63, 8), (60, 1.5)]
        g.forme([(p, q * c) for p, q in fer], a); g.forme([(p, q * c) for p, q in fer[2:7]] + [(62, 12.6 * c), (55, 13.6 * c), (48, 12.6 * c)], b)
        g.trait([(p, q * c) for p, q in ((42, 14.8), (47, 17), (55, 18), (63, 17), (68, 14.8))], t, 1)
    g.forme([(48.5, -3), (61.5, -3), (61.5, 3), (48.5, 3)], k[1]); g.trait([(49.5, 2.2), (60.5, 2.2)], k[3], .8); g.rond(55, 0, 1.6, OR[2])
    g.fin(f'{m}_greataxe')

def arc(nom, bout, coude, tons, orne, etape):
    """Un arc de 16 x 16, tenu comme celui de Minecraft : la flèche part vers le haut à gauche, la corde est du côté du tireur, en bas à droite.
    L'étape va de 0 à 2, ou None au repos. `bout` est le haut de l'arc ; le bas est son reflet, x et y échangés."""
    G = 16; im = np.zeros((G, G, 4), np.uint8); e = -1 if etape is None else etape
    (bx, by), plie = bout, (0, .5, .9, 1.4)[e + 1]
    a, z = np.array([bx, by + plie]), np.array([by + plie, bx]); c = np.array([coude - plie * .45] * 2)
    def px(x, y, h):
        if 0 <= x < G and 0 <= y < G: im[y, x] = rvb(h)
    def ligne(p, q, h):
        n = int(max(abs(q[0] - p[0]), abs(q[1] - p[1])))
        for i in range(n + 1): px(int(p[0] + (q[0] - p[0]) * i / max(n, 1) + .5), int(p[1] + (q[1] - p[1]) * i / max(n, 1) + .5), h)
    main = None if etape is None else (10, 11, 12)[etape]                   # où la main tire la corde
    if main: ligne(a, (main, main), 0x4A4A4A); ligne(z, (main, main), 0x3E3E3E)
    else: ligne(a, z, 0x4A4A4A)
    t = np.linspace(0, 1, 400)[:, None]; dos = (1 - t) ** 2 * a + 2 * t * (1 - t) * c + t ** 2 * z
    for y in range(G):
        for x in range(G):
            d = np.hypot(*(dos - (x, y)).T); i = d.argmin()
            if d[i] > 1.12: continue
            dehors = (dos[i] - (x, y)).sum()                                # vers la cible : le dos de l'arc prend la lumière
            bas = i > 200
            px(x, y, tons[0] if dehors < -.5 else tons[1] if dehors < .55 or bas else tons[2])
    for i in (0, 399): px(*np.rint(dos[i]).astype(int), orne[1])
    m = np.rint(dos[200]).astype(int)                                       # la poignée, au milieu
    for (dx, dy), h in (((0, 0), orne[1]), ((1, 0), orne[0]), ((0, 1), orne[0]), ((-1, 1), orne[1]), ((1, -1), orne[2]), ((-1, 0), orne[2]), ((0, -1), orne[2])):
        if im[m[1] + dy, m[0] + dx, 3]: px(m[0] + dx, m[1] + dy, h)
    if main:
        tete = e
        for i in range(tete + 2, main + 1): px(i, i, BOIS[2]); px(i, i - 1, BOIS[1])
        for x, y, h in ((0, 0, 0xFFFFFF), (1, 1, 0xD8D8D8), (1, 0, 0xB4B4B4), (0, 1, 0xB4B4B4)): px(tete + x, tete + y, h)
        px(main, main, 0xEDEDED)
    Image.fromarray(im, 'RGBA').save(f'{A}/textures/item/{nom if etape is None else f"{nom}_pulling_{etape}"}.png', optimize=True)

def baguette():
    g = Dessin(); z = 9
    corps = [(z, 0), (z + 12, .8), (z + 25, -.5), (z + 40, .4)]
    g.trait(corps, 0x2B1B38, 4); g.trait(corps, 0x5A3D78, 2.6); g.trait([(a, b + .7) for a, b in corps], 0x8C68B0, .8)
    poignee(g, z + 1, z + 11, 4.4, SOIE); g.rond(z, 0, 2.5, OR[1]); g.rond(z + 12, .8, 2.7, OR[1]); g.rond(z + 12.4, 1.4, 1, OR[2])
    g.forme([(z + 38, -3.6), (z + 40, 0), (z + 38, 3.6), (z + 45, 4.4), (z + 42, 0), (z + 45, -4.4)], OR[1])
    g.forme([(z + 41, 0), (z + 46, 3.4), (z + 54, 0), (z + 46, -3.4)], 0x8A4FE0); g.forme([(z + 41, 0), (z + 46, 3.4), (z + 54, 0)], 0xC79BFF); g.trait([(z + 45, 1.4), (z + 50, .8)], 0xF6ECFF, 1)
    g.fin('wand')

def j(chemin, o):
    os.makedirs(os.path.dirname(chemin), exist_ok=True)
    with open(chemin, 'w', encoding='utf-8', newline='\n') as f: f.write(json.dumps(o, indent=2, ensure_ascii=False) + '\n')

def tenue(taille):
    """Une arme à deux mains est plus grande en main, tenue plus bas ; dans l'inventaire elle garde la taille d'une case."""
    main = lambda y, r, t, s: {'rotation': [0, r, y], 'translation': t, 'scale': [s] * 3}
    return {'thirdperson_righthand': main(55, -90, [0, 7.5, 1.5], taille), 'thirdperson_lefthand': main(-55, 90, [0, 7.5, 1.5], taille),
        'firstperson_righthand': main(25, -90, [1.13, 4.6, 1.13], taille * .8), 'firstperson_lefthand': main(-25, 90, [1.13, 4.6, 1.13], taille * .8)}

def tenue_arc(taille):
    """La tenue de l'arc de Minecraft, en plus petit ou en plus grand."""
    main = lambda r, t, s: {'rotation': r, 'translation': t, 'scale': [round(s * taille, 3)] * 3}
    return {'thirdperson_righthand': main([-80, 260, -40], [-1, -2, 2.5], .9), 'thirdperson_lefthand': main([-80, -280, 40], [-1, -2, 2.5], .9),
        'firstperson_righthand': main([0, -90, 25], [1.13, 3.2, 1.13], .68), 'firstperson_lefthand': main([0, 90, -25], [1.13, 3.2, 1.13], .68)}

def modele(nom, parent='minecraft:item/handheld', taille=None, arc=None):
    o = {'parent': parent, 'textures': {'layer0': f'arcanum:item/{nom}'}}
    if arc: o['display'] = tenue_arc(arc)
    if taille: o['display'] = tenue(taille)
    j(f'{A}/models/item/{nom}.json', o)
    return {'type': 'minecraft:model', 'model': f'arcanum:item/{nom}'}

def recette(nom, motif, cles, rangement='equipment'):
    j(f'{D}/arcanum/recipe/{nom}.json', {'type': 'minecraft:crafting_shaped', 'category': rangement, 'key': cles, 'pattern': motif, 'result': {'id': f'arcanum:{nom}'}})

MOTIFS = {'greatsword': ['XXX', 'XXX', ' # '], 'katana': ['  X', ' X ', '#S '], 'dagger': ['X', '#'], 'greataxe': ['XXX', 'X#X', ' # ']}
MOTIFS['dagger'] = ['X ', ' #']                      # en biais : la colonne droite est déjà celle de la pelle

def arcs_du_mod():
    for nom, bout, coude, tons, orne, vitesse, taille in (('shortbow', (12.6, 3), 2.8, (0x2F3D1C, 0x5E7A34, 0x9FC25C), OR, 1.7, .9),
            ('longbow', (14.6, 1), 1.6, (0x1E2A3E, 0x3F5C82, 0x86AEDC), (0x5E6672, 0x9AA3AE, 0xE6ECF2), .65, 1.2)):
        for e in (None, 0, 1, 2): arc(nom, bout, coude, tons, orne, e)
        tenu = lambda n: modele(n, 'minecraft:item/bow', arc=taille)
        tire = [tenu(f'{nom}_pulling_{e}') for e in range(3)]
        j(f'{A}/items/{nom}.json', {'model': {'type': 'minecraft:condition', 'property': 'minecraft:using_item', 'on_false': tenu(nom),
            'on_true': {'type': 'minecraft:range_dispatch', 'property': 'minecraft:use_duration', 'scale': round(.05 * vitesse, 4), 'fallback': tire[0],
                'entries': [{'threshold': .65, 'model': tire[1]}, {'threshold': .9, 'model': tire[2]}]}}})

def tout():
    for m, (_, matiere) in MATIERES.items():
        epee(m); katana(m); dague(m); hache(m)
        for arme, motif in MOTIFS.items():
            nom = f'{m}_{arme}'
            j(f'{A}/items/{nom}.json', {'model': modele(nom, taille={'greatsword': 1.25, 'greataxe': 1.25, 'katana': 1.0, 'dagger': .8}[arme])})
            if matiere:
                cles = {'X': matiere, '#': 'minecraft:stick'}
                if arme == 'katana': cles['S'] = 'minecraft:string'
                recette(nom, motif, cles)
            else:
                j(f'{D}/arcanum/recipe/{nom}_smithing.json', {'type': 'minecraft:smithing_transform', 'addition': '#minecraft:netherite_tool_materials', 'base': f'arcanum:diamond_{arme}',
                    'result': {'id': f'arcanum:{nom}'}, 'template': 'minecraft:netherite_upgrade_smithing_template'})
    arcs_du_mod()
    baguette(); j(f'{A}/items/wand.json', {'model': modele('wand')})
    recette('shortbow', [' #', '#S', ' #'], {'#': 'minecraft:stick', 'S': 'minecraft:string'})
    recette('longbow', [' #S', 'I S', ' #S'], {'#': 'minecraft:stick', 'S': 'minecraft:string', 'I': 'minecraft:iron_ingot'})
    recette('wand', ['  A', ' # ', 'G  '], {'A': 'minecraft:amethyst_shard', '#': 'minecraft:stick', 'G': 'minecraft:gold_nugget'})
    # Les lames sont des épées pour les enchantements. La hache à deux mains n'est pas dans « axes » : elle ne coupe pas les arbres.
    lames = [f'arcanum:{m}_{a}' for m in MATIERES for a in ('greatsword', 'katana', 'dagger')]
    haches = [f'arcanum:{m}_greataxe' for m in MATIERES]
    arcs = ['arcanum:shortbow', 'arcanum:longbow']
    for nom, v in (('swords', lames), ('enchantable/sharp_weapon', haches), ('enchantable/weapon', haches), ('enchantable/fire_aspect', haches), ('enchantable/melee_weapon', haches),
            ('enchantable/durability', haches + arcs + ['arcanum:wand']), ('enchantable/vanishing', haches + arcs + ['arcanum:wand']), ('enchantable/bow', arcs)):
        j(f'{D}/minecraft/tags/item/{nom}.json', {'values': v})

if __name__ == '__main__': tout()
