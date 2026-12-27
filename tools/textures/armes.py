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

def arc(nom, haut, creux, tons, orne, etape):
    """Un arc bandé jusqu'à l'étape 0 à 2, ou au repos (None). La corde est du côté du tireur, en bas à droite."""
    g = Dessin(); c = 34; tire = 0 if etape is None else (5, 10, 14)[etape]; plie = tire * .28
    # l'axe de la flèche est la diagonale : on dessine en échangeant s et t
    q = np.linspace(-1, 1, 25); dos = [(c + 10 + creux * (1 - v * v) - plie * v * v * .9, v * (haut - plie * .6)) for v in q]
    bouts = [(dos[0][0] - 1, dos[0][1]), (dos[-1][0] - 1, dos[-1][1])]
    g.trait([bouts[0], (bouts[0][0] - tire * 1.6, 0), bouts[1]] if tire else bouts, 0xE8E4D8, .9)
    g.trait(dos, tons[0], 4.4); g.trait(dos, tons[1], 2.8); g.trait([(a + .8, b) for a, b in dos[2:-2]], tons[2], .9)
    for v in (dos[0], dos[-1]): g.rond(*v, 1.9, orne[1])
    m = [p for p in dos if abs(p[1]) < haut * .2]; g.trait(m, CUIR[1], 5); g.trait(m, CUIR[2], 1.4)
    for i in (6, -7): g.rond(*dos[i], 1.7, orne[2])
    if tire:
        a = bouts[0][0] - tire * 1.6; b = a + 36
        g.trait([(a, 0), (b, 0)], BOIS[2], 1.3); g.forme([(b - 1, -2.6), (b + 5, 0), (b - 1, 2.6)], 0xD2D9E0); g.forme([(a, -2.4), (a + 6, -1), (a + 6, 1), (a, 2.4)], 0xEDEDED)
    g.fin(nom if etape is None else f'{nom}_pulling_{etape}')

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

def modele(nom, parent='minecraft:item/handheld', taille=None):
    o = {'parent': parent, 'textures': {'layer0': f'arcanum:item/{nom}'}}
    if taille: o['display'] = tenue(taille)
    j(f'{A}/models/item/{nom}.json', o)
    return {'type': 'minecraft:model', 'model': f'arcanum:item/{nom}'}

def recette(nom, motif, cles, rangement='equipment'):
    j(f'{D}/arcanum/recipe/{nom}.json', {'type': 'minecraft:crafting_shaped', 'category': rangement, 'key': cles, 'pattern': motif, 'result': {'id': f'arcanum:{nom}'}})

MOTIFS = {'greatsword': ['XXX', 'XXX', ' # '], 'katana': ['  X', ' X ', '#S '], 'dagger': ['X', '#'], 'greataxe': ['XXX', 'X#X', ' # ']}
MOTIFS['dagger'] = ['X ', ' #']                      # en biais : la colonne droite est déjà celle de la pelle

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
    for nom, haut, creux, tons, orne, vitesse in (('shortbow', 18, 9, (0x2F3D1C, 0x5E7A34, 0x9FC25C), OR, 1.7), ('longbow', 30, 9, (0x1E2A3E, 0x3F5C82, 0x86AEDC), ((0x5E6672), 0x9AA3AE, 0xE6ECF2), .65)):
        for e in (None, 0, 1, 2): arc(nom, haut, creux, tons, orne, e)
        tire = [modele(f'{nom}_pulling_{e}', 'minecraft:item/bow') for e in range(3)]
        j(f'{A}/items/{nom}.json', {'model': {'type': 'minecraft:condition', 'property': 'minecraft:using_item', 'on_false': modele(nom, 'minecraft:item/bow'),
            'on_true': {'type': 'minecraft:range_dispatch', 'property': 'minecraft:use_duration', 'scale': round(.05 * vitesse, 4), 'fallback': tire[0],
                'entries': [{'threshold': .65, 'model': tire[1]}, {'threshold': .9, 'model': tire[2]}]}}})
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
