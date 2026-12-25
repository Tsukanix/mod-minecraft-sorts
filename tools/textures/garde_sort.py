"""Le Garde-sort des ruines : textures et modèle. Lancer depuis tools/textures : python garde_sort.py"""
import numpy as np
from infusion import A, N, bruit, cadre, ecrire, j, pierre, rgb, rune, trait, x, y

F = ('north', 'south', 'east', 'west', 'up', 'down')

def textures():
    rng = np.random.default_rng(83)
    # la pierre : un noir bleuté, fendu de fines veines dorées, réparé comme les murs de la ville
    im = pierre(rng, 0x2B2A36, .34)
    veine = np.abs(bruit(rng, 6) - .5)
    im = np.where((veine < .012)[..., None], rgb(0xC9983E), np.where((veine < .028)[..., None], im * .6, im))
    ecrire(im, 'block/spell_keeper')
    # le métal des bagues et des griffes : vieil or, usé aux arêtes
    k = .72 + .42 * bruit(rng, 1.6) + .16 * np.sin(y * np.pi / 8)
    ecrire(rgb(0xC1903B) * k[..., None], 'block/spell_keeper_gold')
    # le plateau : la rune de l'Accord y est creusée ; c'est tout ce qui reste quand la récompense est prise
    im = cadre(pierre(rng, 0x343341, .26), 4, 1.45, .7); r = trait(lambda d, q: rune(d, q, r=23))
    ecrire(im * (1 - .62 * r[..., None]), 'block/spell_keeper_top')

def modele():
    def boite(a, b, t='#stone', haut=None):
        def uv(f):
            i, k = {'n': (0, 1), 's': (0, 1), 'e': (2, 1), 'w': (2, 1), 'u': (0, 2), 'd': (0, 2)}[f[0]]
            return [a[i], 16 - b[k], b[i], 16 - a[k]] if k == 1 else [a[i], a[k], b[i], b[k]]
        return {'from': a, 'to': b, 'faces': {f: {'texture': haut, 'uv': [0, 0, 16, 16]} if haut and f == 'up' else {'texture': t, 'uv': uv(f)} for f in F}}
    pieces = [boite([2, 0, 2], [14, 2, 14]), boite([3, 2, 3], [13, 3, 13], '#gold'), boite([5, 3, 5], [11, 8, 11]), boite([4.5, 5, 4.5], [11.5, 6, 11.5], '#gold'),
              boite([3, 8, 3], [13, 10, 13], haut='#top')]
    for gx in (2, 12):                              # quatre griffes : un pied dans l'angle, une pointe d'or
        for gz in (2, 12): pieces += [boite([gx, 7, gz], [gx + 2, 12, gz + 2]), boite([gx + .5, 12, gz + .5], [gx + 1.5, 14, gz + 1.5], '#gold')]
    j(f'{A}/models/block/spell_keeper.json', {'parent': 'minecraft:block/block', 'textures': {'particle': '#stone', 'stone': 'arcanum:block/spell_keeper', 'gold': 'arcanum:block/spell_keeper_gold', 'top': 'arcanum:block/spell_keeper_top'}, 'elements': pieces})
    j(f'{A}/blockstates/spell_keeper.json', {'variants': {'': {'model': 'arcanum:block/spell_keeper'}}})

if __name__ == '__main__': textures(); modele()
