"""Bâton des souvenirs : une vasque d'améthyste cerclée d'or, pleine de l'eau claire du Bassin. Lancer : python baton_souvenirs.py"""
import os
import numpy as np
from PIL import Image, ImageDraw
from atelier import curve, path, shaded, staff, write

def disque(img, cx, cy, r, *cols):
    a = np.linspace(0, 2 * np.pi, 64, endpoint=False)
    shaded(img, [(cx + np.cos(t) * r, cy + np.sin(t) * r) for t in a], *cols, axis=(1, 1))

def head(img, k):
    d = ImageDraw.Draw(img)
    p = lambda *q: [(x * k, y * k) for x, y in q]
    # la vasque : deux cornes d'améthyste ouvertes vers la pointe du bâton
    for s in (1, -1):
        # m : symétrie autour de l'axe du bâton (la diagonale)
        m = (lambda x, y: (x, y)) if s == 1 else (lambda x, y: (64 - y, 64 - x))
        corne = [m(*q) for q in curve((30, 36), (28, 25), (31, 14), (40, 5), n=10)] + [m(*q) for q in curve((40, 5), (37, 15), (37, 24), (39, 28), n=10)]
        shaded(img, p(*corne), 0xE3CCFF, 0x9A62E0, 0x5A2FA6, axis=(1, 1))
    # l'eau du Bassin, avec le vide au milieu de la rune
    disque(img, 46 * k, 18 * k, 9.2 * k, 0xE9FFFF, 0x6FE3E6, 0x2C8FC4)
    d.arc([(46 - 5.6) * k, (18 - 5.6) * k, (46 + 5.6) * k, (18 + 5.6) * k], 150, 420, fill=(240, 255, 255, 255), width=int(1.5 * k))
    disque(img, 46 * k, 18 * k, 2 * k, 0xFFFFFF, 0xCFFBFF)
    # la bague d'or
    shaded(img, p((27, 31), (33, 37), (37, 33), (31, 27)), 0xFFE9A0, 0xD9A93A, 0x8A6420, axis=(1, 1))

if __name__ == '__main__':
    # atelier.staff range les bâtons de sort dans item/staff/ : celui-ci n'est pas un sort, il va à côté du bâton maître.
    staff('memory', 'abyss_orb', head)
    os.replace(path('textures', 'item', 'staff', 'memory.png'), path('textures', 'item', 'memory_staff.png'))
    os.remove(path('models', 'item', 'staff', 'memory.json'))
    write('models/item/memory_staff.json', dict(parent='minecraft:item/handheld', textures=dict(layer0='arcanum:item/memory_staff')))
    write('items/memory_staff.json', dict(model=dict(type='minecraft:model', model='arcanum:item/memory_staff')))
