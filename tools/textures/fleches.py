"""Les flèches élémentaires : objets (64 × 64), modèles et flèches en vol (32 × 32). Lancer depuis tools/textures : python fleches.py"""
from PIL import Image
from armes import A, BOIS, Dessin, j, rvb

# élément : (sombre, moyen, clair, éclat) ; les tons moyens suivent Element.color
ELEMENTS = {
    'fire': (0x8A2A08, 0xFF7A1A, 0xFFB648, 0xFFF0B0), 'frost': (0x2E6E96, 0x7CCDF0, 0xB8EEFF, 0xFFFFFF),
    'wind': (0x4E8A74, 0x9ADCBE, 0xCBF5E2, 0xFFFFFF), 'storm': (0x8A6A08, 0xF2CC1E, 0xFFEE72, 0xFFFFE0),
    'water': (0x12388A, 0x2F8BFF, 0x7CC0FF, 0xDFF2FF), 'life': (0x1E6A2C, 0x55C257, 0x9CEB8A, 0xEBFFD8),
    'star': (0x4A549A, 0x98A8F4, 0xCCD6FF, 0xFFFFFF), 'void': (0x2A0C4E, 0x7430C8, 0xB070F4, 0xEBCBFF),
    'steel': (0x4C545E, 0x949EAA, 0xD2D9E0, 0xFFFFFF), 'force': (0x5E3A16, 0xB27C42, 0xDDAE74, 0xFFE8C4),
}

def objet(nom, k):
    """Une flèche en diagonale : empennage, bois et pointe de cristal."""
    g = Dessin()
    g.trait([(5, 0), (58, 0)], BOIS[0], 3.4); g.trait([(5, .5), (58, .5)], BOIS[1], 2.2); g.trait([(7, 1.1), (56, 1.1)], BOIS[2], .8)
    for c, t in ((1, k[2]), (-1, k[1])):                                    # les plumes, de chaque côté du bois
        g.forme([(3, 7.5 * c), (7, 1.4 * c), (20, 1.4 * c), (15, 7.5 * c)], t)
        for s in (6, 10, 14): g.trait([(s, 7 * c), (s + 4, 1.6 * c)], k[0], .9)
    for s in (23, 53): g.trait([(s, -2), (s, 2)], k[1], 2)                  # deux liens de couleur
    g.forme([(55, 0), (51, 8), (60, 6), (74, 0)], k[2]); g.forme([(55, 0), (51, -8), (60, -6), (74, 0)], k[1])
    g.trait([(56, 0), (72, 0)], k[0], 1); g.trait([(54, 7), (60, 5), (72, .8)], k[3], 1.1)
    g.fin(f'{nom}_arrow')

def en_vol(nom, k):
    """La place de chaque partie est celle du modèle de flèche du jeu : une face, son miroir, puis l'arrière."""
    im = Image.new('RGBA', (32, 32))
    def face(x, y, c): im.putpixel((x, y), rvb(c)); im.putpixel((31 - x, y), rvb(c))
    for x in range(16): face(x, 2, BOIS[1 + x % 2])
    for y, x0, c in ((0, 0, k[2]), (1, 1, k[1]), (3, 1, k[1]), (4, 0, k[0])):
        for x in range(x0, x0 + 3): face(x, y, c)
    for x, y, c in ((13, 1, k[2]), (14, 1, k[3]), (13, 3, k[0]), (14, 3, k[1]), (12, 2, k[1]), (13, 2, k[1]), (14, 2, k[2]), (15, 2, k[3])): face(x, y, c)
    for d in (0, 5):                                                        # l'arrière : quatre plumes en croix
        for i in range(5): im.putpixel((d + i, 7), rvb(BOIS[1] if i == 2 else k[1])); im.putpixel((d + 2, 5 + i), rvb(BOIS[1] if i == 2 else k[2]))
    im.save(f'{A}/textures/entity/projectiles/{nom}_arrow.png', optimize=True)

if __name__ == '__main__':
    import os
    os.makedirs(f'{A}/textures/entity/projectiles', exist_ok=True)
    for nom, k in ELEMENTS.items():
        objet(nom, k); en_vol(nom, k)
        j(f'{A}/models/item/{nom}_arrow.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'arcanum:item/{nom}_arrow'}})
        j(f'{A}/items/{nom}_arrow.json', {'model': {'type': 'minecraft:model', 'model': f'arcanum:item/{nom}_arrow'}})
