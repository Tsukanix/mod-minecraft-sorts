"""Les peaux des gens de Hautaccord (64 × 64, format des joueurs). Lancer depuis tools/textures : python personnages.py"""
import os
import numpy as np
from PIL import Image

OUT = '../../src/main/resources/assets/arcanum/textures/entity/npc'
rng = np.random.default_rng(7)

def rgb(h):
    return np.array([(h >> 16) & 255, (h >> 8) & 255, h & 255], float)

class Skin:
    def __init__(self, slim):
        self.a = np.zeros((64, 64, 4))
        w = 3 if slim else 4
        # nom : (u, v, largeur, hauteur, profondeur) ; la seconde couche porte un 2
        self.boxes = dict(head=(0, 0, 8, 8, 8), body=(16, 16, 8, 12, 4), rarm=(40, 16, w, 12, 4), larm=(32, 48, w, 12, 4), rleg=(0, 16, 4, 12, 4), lleg=(16, 48, 4, 12, 4),
            head2=(32, 0, 8, 8, 8), body2=(16, 32, 8, 12, 4), rarm2=(40, 32, w, 12, 4), larm2=(48, 48, w, 12, 4), rleg2=(0, 32, 4, 12, 4), lleg2=(0, 48, 4, 12, 4))

    def face(self, part, side):
        u, v, w, h, d = self.boxes[part]
        return dict(right=(u, v + d, d, h), front=(u + d, v + d, w, h), left=(u + d + w, v + d, d, h), back=(u + 2 * d + w, v + d, w, h), top=(u + d, v, w, d), bottom=(u + d + w, v, w, d))[side]

    def fill(self, part, color, y0=0, y1=99, sides=('right', 'front', 'left', 'back', 'top', 'bottom'), noise=5, fold=0):
        """Une couleur, avec un grain, le bas et les bords un peu plus sombres ; fold : des plis verticaux."""
        for s in sides:
            u, v, w, h = self.face(part, s)
            for y in range(h):
                if s in ('top', 'bottom'):
                    if (s == 'top' and y0 > 0) or (s == 'bottom' and y1 < 99):
                        continue
                elif not y0 <= y < y1:
                    continue
                for x in range(w):
                    k = 1.05 - .16 * y / max(1, h) - (.07 if x in (0, w - 1) else 0) - (.12 if s == 'bottom' else 0) - (fold if x % 3 == 1 else 0) - (.05 if s == 'back' else 0)
                    self.a[v + y, u + x] = [*np.clip(rgb(color) * k + rng.normal(0, noise), 0, 255), 255]

    def dot(self, part, side, x, y, color, w=1, h=1):
        u, v, _, _ = self.face(part, side)
        self.a[v + y:v + y + h, u + x:u + x + w] = [*rgb(color), 255]

    def clear(self, part, side, x, y, w=1, h=1):
        u, v, _, _ = self.face(part, side)
        self.a[v + y:v + y + h, u + x:u + x + w] = 0

    def look(self, skin, eye, brow, mouth, y=4):
        self.fill('head', skin, noise=3)
        for x in (1, 5):
            self.dot('head', 'front', x, y, 0xF4F1EA, 2)
        self.dot('head', 'front', 2, y, eye)
        self.dot('head', 'front', 5, y, eye)
        self.dot('head', 'front', 1, y - 1, brow, 2)
        self.dot('head', 'front', 5, y - 1, brow, 2)
        self.dot('head', 'front', 3, y + 1, dark(skin, .86), 2)
        self.dot('head', 'front', 3, y + 2, mouth, 2)

    def hair(self, color, front=2, side=5, back=8, layer='head'):
        self.fill(layer, color, 0, 99, ('top',), 8)
        self.fill(layer, color, 0, front, ('front',), 8)
        self.fill(layer, color, 0, side, ('right', 'left'), 8, .1)
        self.fill(layer, color, 0, back, ('back',), 8, .1)

    def hands(self, skin):
        for p in ('rarm', 'larm'):
            self.fill(p, skin, 10, 99, ('right', 'front', 'left', 'back', 'bottom'), 3)

    def save(self, name):
        os.makedirs(OUT, exist_ok=True)
        Image.fromarray(np.uint8(self.a), 'RGBA').save(f'{OUT}/{name}.png', optimize=True)

def dark(h, k):
    r = np.clip(rgb(h) * k, 0, 255).astype(int)
    return int(r[0]) << 16 | int(r[1]) << 8 | int(r[2])

def robe(s, color, trim, arms=True, long=True):
    s.fill('body', color, fold=.06)
    for p in ('rarm', 'larm'):
        s.fill(p, color, fold=.05)
        for side in ('right', 'front', 'left', 'back'):
            s.dot(p, side, 0, 9, trim, s.face(p, side)[2])
    for p in ('rleg', 'lleg'):
        s.fill(p, dark(color, .9) if long else 0x3A3230, fold=.06)
        s.fill(p, 0x2A211C, 10, 99, ('right', 'front', 'left', 'back', 'bottom'), 4)
        if long:
            for side in ('right', 'front', 'left', 'back'):
                s.dot(p, side, 0, 9, trim, 4)

def maud():                                                     # tablier de cuir, chignon gris, clés à la ceinture
    s = Skin(True)
    s.look(0xC98F6B, 0x3B5D4A, 0x8A8480, 0x9A5A4A)
    s.hair(0xB9B4AE, 2, 6, 7)
    s.fill('head2', 0xA9A39C, 1, 5, ('back',), 6)
    s.dot('head2', 'back', 0, 1, 0, 2, 4); s.clear('head2', 'back', 0, 1, 2, 4); s.clear('head2', 'back', 6, 1, 2, 4)
    robe(s, 0x4A3A66, 0xC9A24A)
    s.fill('body2', 0x7A4E2C, 2, 99, ('front',), 6)
    s.clear('body2', 'front', 0, 2, 1, 10); s.clear('body2', 'front', 7, 2, 1, 10)
    s.dot('body2', 'front', 1, 8, 0x3E2716, 6)
    s.dot('body2', 'front', 5, 9, 0xE8C25A, 1, 2)
    s.dot('body2', 'front', 2, 4, 0x5E3A1E, 2, 2)
    for p in ('rleg2', 'lleg2'):
        s.fill(p, 0x7A4E2C, 0, 5, ('front',), 6)
    s.hands(0xC98F6B)
    s.save('maud')

def tibalt():                                                   # barbe rousse, bonnet, cache-oreilles, cordes de cloche
    s = Skin(False)
    s.look(0xE0AE8A, 0x4A6E9A, 0xB4602E, 0x8E4A3A, 3)
    s.hair(0xB4602E, 1, 5, 6)
    s.fill('head', 0xB4602E, 5, 99, ('front',), 8)
    s.dot('head', 'front', 3, 5, 0x8E4A3A, 2)
    s.fill('head', 0xB4602E, 5, 99, ('right', 'left', 'bottom'), 8)
    s.fill('head2', 0x2F5E6E, 0, 2, ('front', 'right', 'left', 'back', 'top'), 5)
    for side in ('right', 'left'):
        s.dot('head2', side, 2, 2, 0xD8CDB8, 4, 3)
        s.dot('head2', side, 3, 3, 0xB8AA92, 2, 1)
    s.fill('body', 0xD9CDB4, fold=.06)
    s.fill('body2', 0x6E3B2A, sides=('right', 'left', 'back'), fold=.05)
    s.dot('body2', 'front', 0, 0, 0x6E3B2A, 2, 12); s.dot('body2', 'front', 6, 0, 0x6E3B2A, 2, 12)
    s.dot('body', 'front', 0, 9, 0x33261C, 8); s.dot('body', 'front', 3, 9, 0xE8C25A, 2)
    for i in range(8):
        s.dot('body2', 'front', i, 1 + i, 0xC8A878); s.dot('body2', 'back', 7 - i, 1 + i, 0xC8A878)
    for p in ('rarm', 'larm'):
        s.fill(p, 0xD9CDB4, fold=.06)
        s.fill(p, 0x5A4030, 7, 10, ('right', 'front', 'left', 'back'), 5)
    for p in ('rleg', 'lleg'):
        s.fill(p, 0x44506A, fold=.05)
        s.fill(p, 0x33261C, 8, 99, ('right', 'front', 'left', 'back', 'bottom'), 4)
    s.hands(0xE0AE8A)
    s.save('tibalt')

def anselme():                                                  # jeune, lunettes rondes, écharpe, taches d'encre
    s = Skin(False)
    s.look(0x8C5E42, 0x2A1C14, 0x241812, 0x6A3E30)
    s.hair(0x241812, 2, 4, 7)
    s.dot('head', 'front', 0, 2, 0x241812); s.dot('head', 'front', 7, 2, 0x241812)
    for x in (0, 3, 4, 7):
        s.dot('head2', 'front', x, 4, 0xE8C25A)
    for x in (1, 5):
        s.dot('head2', 'front', x, 3, 0xE8C25A, 2); s.dot('head2', 'front', x, 5, 0xE8C25A, 2)
    robe(s, 0x2F4A7A, 0xD8D2C0)
    for side in ('right', 'front', 'left', 'back'):
        w = s.face('body2', side)[2]
        s.fill('body2', 0xA83A3A, 0, 2, (side,), 6)
    s.dot('body2', 'front', 5, 2, 0xA83A3A, 2, 6); s.dot('body2', 'front', 5, 7, 0xE4DCC8, 2)
    s.dot('body', 'front', 1, 7, 0xE4DCC8, 3, 3); s.dot('body', 'front', 1, 8, 0x8A8270, 3)
    s.hands(0x8C5E42)
    for p, x in (('rarm', 1), ('rarm', 2), ('larm', 0)):
        s.dot(p, 'front', x, 11, 0x1C1C34)
    s.save('anselme')

def passante():                                                 # longs cheveux clairs, manteau couleur de pluie, liseré d'or
    s = Skin(True)
    s.look(0xE8C4AC, 0x5A8AB8, 0xBFB4A4, 0xB06A64)
    s.hair(0xDCD2C0, 2, 8, 8)
    s.hair(0xD0C4AE, 1, 7, 8, 'head2')
    s.clear('head2', 'front', 2, 0, 4, 1)
    s.fill('body2', 0xD0C4AE, 0, 7, ('back',), 7, .1)
    robe(s, 0x7C93AC, 0xE8D08A)
    s.dot('body', 'front', 3, 0, 0xF0EADC, 2, 12)
    for y in range(12):
        s.dot('body', 'front', 2, y, 0xE8D08A); s.dot('body', 'front', 5, y, 0xE8D08A)
    s.dot('body', 'front', 2, 7, 0x4E6078, 4)
    s.hands(0xE8C4AC)
    s.save('passante')

def orsane():                                                   # forgeronne : tresse rousse, tablier brûlé, gants épais, braise au cou
    s = Skin(True)
    s.look(0x9A5F42, 0xD8722A, 0x3A2018, 0x7A3E30)
    s.hair(0x8E2F1C, 2, 6, 8)
    s.fill('head', 0x9A5F42, 1, 6, ('left',), 3)
    s.fill('head2', 0x8E2F1C, 3, 8, ('back',), 8, .1)
    s.dot('head', 'front', 6, 5, 0x6E3A2A, 1, 2)                # une vieille brûlure
    s.fill('body', 0x5A2A22, fold=.06)
    for p in ('rarm', 'larm'):
        s.fill(p, 0x9A5F42, noise=3)
        s.fill(p, 0x5A2A22, 0, 4, fold=.05)
        s.fill(p + '2', 0x33261F, 7, 99, ('right', 'front', 'left', 'back', 'bottom'), 6)
        for side in ('right', 'front', 'left', 'back'):
            s.dot(p + '2', side, 0, 7, 0xC46A3A, s.face(p, side)[2])
    s.fill('body2', 0x3A302B, 2, 99, ('front',), 7)
    s.clear('body2', 'front', 0, 2, 1, 5); s.clear('body2', 'front', 7, 2, 1, 5)
    s.dot('body2', 'front', 3, 1, 0xFF8A2A, 2); s.dot('body2', 'front', 2, 8, 0x1E1815, 2, 2); s.dot('body2', 'front', 5, 10, 0x1E1815)
    s.dot('body', 'back', 0, 8, 0xC46A3A, 8)
    for p in ('rleg', 'lleg'):
        s.fill(p, 0x2E2623, fold=.06)
        s.fill(p, 0x1C1613, 8, 99, ('right', 'front', 'left', 'back', 'bottom'), 4)
        s.fill(p + '2', 0x3A302B, 0, 6, ('front',), 7)
    s.save('orsane')

def taule():                                                    # garçon couvert de suie, lunettes de soudeur, plume de cuivre
    s = Skin(False)
    s.look(0xD79A74, 0x3E7A5A, 0x2A211C, 0x9A5A4A, 5)
    s.hair(0x2A211C, 3, 5, 6)
    for x in (0, 1, 3, 4, 6):
        s.dot('head2', 'front', x, 3, 0x2A211C)
    for side in ('front', 'right', 'left', 'back'):
        s.dot('head2', side, 0, 1, 0x4A3324, 8)
    for x in (1, 5):
        s.dot('head2', 'front', x, 0, 0xC46A3A, 2, 2); s.dot('head2', 'front', x, 1, 0x7FD0C4, 2)
    s.dot('head2', 'left', 2, 0, 0xE08A4A, 1, 3)
    s.dot('head', 'front', 0, 6, 0x8A6450, 2); s.dot('head', 'front', 6, 5, 0x8A6450)
    s.fill('body', 0xC9B48E, fold=.06)
    s.fill('body2', 0x7E4A2C, 4, 99, ('front',), 6)
    s.dot('body2', 'front', 1, 0, 0x7E4A2C, 1, 4); s.dot('body2', 'front', 6, 0, 0x7E4A2C, 1, 4)
    s.dot('body2', 'front', 2, 6, 0x5C3420, 4, 3); s.dot('body2', 'front', 3, 5, 0xE08A4A, 1, 2)
    for p in ('rarm', 'larm'):
        s.fill(p, 0xC9B48E, 0, 6, fold=.06)
        s.fill(p, 0xD79A74, 6, 99, ('right', 'front', 'left', 'back', 'bottom'), 4)
        s.dot(p, 'front', 1, 9, 0x8A6450, 2)
    for p in ('rleg', 'lleg'):
        s.fill(p, 0x5B5348, fold=.06)
        s.fill(p, 0x2A211C, 9, 99, ('right', 'front', 'left', 'back', 'bottom'), 4)
    s.save('taule')

def basile():                                                   # vieil arbitre : moustache blanche, casquette rouge, écharpe rouge et or, sifflet
    s = Skin(False)
    s.look(0xB07A55, 0x4A3A22, 0xEDE8DE, 0x8A4A3A)
    s.hair(0xEDE8DE, 1, 5, 6)
    s.dot('head', 'front', 2, 6, 0xEDE8DE, 4); s.dot('head', 'front', 1, 7, 0xEDE8DE); s.dot('head', 'front', 6, 7, 0xEDE8DE)
    s.fill('head2', 0xA32A22, 0, 99, ('top',), 5)
    s.fill('head2', 0xA32A22, 0, 2, ('front', 'right', 'left', 'back'), 5)
    s.dot('head2', 'front', 0, 2, 0x7A1C17, 8); s.dot('head2', 'front', 3, 0, 0xE8B83A, 2)
    s.fill('body', 0xE9DFC6, fold=.06)
    for x in (1, 4, 7):
        s.dot('body', 'front', x, 0, 0x2A2522, 1, 12); s.dot('body', 'back', x, 0, 0x2A2522, 1, 12)
    for y in range(12):
        s.dot('body2', 'front', 5 if y > 2 else 2 + y, y, 0xE8B83A if y // 2 % 2 else 0xA32A22, 2)
    for side in ('front', 'back', 'right', 'left'):
        s.dot('body2', side, 0, 0, 0xA32A22, s.face('body2', side)[2])
    s.dot('body2', 'front', 3, 4, 0xF2D67A)
    for p in ('rarm', 'larm'):
        s.fill(p, 0xE9DFC6, fold=.05)
        for side in ('right', 'front', 'left', 'back'):
            s.dot(p, side, 0, 8, 0xA32A22, 4)
    s.hands(0xB07A55)
    for p in ('rleg', 'lleg'):
        s.fill(p, 0x3B3029, fold=.06)
        s.fill(p, 0x1D1815, 10, 99, ('right', 'front', 'left', 'back', 'bottom'), 4)
    s.save('basile')

def gersende():                                                 # vieille maçonne : chignon gris, foulard de lin, manteau de tuf, toise en bandoulière, poussière aux mains
    s = Skin(True)
    s.look(0xC59478, 0x5F7A8C, 0xB9B6AE, 0x9A5E50)
    s.hair(0xB9B6AE, 2, 4, 6)
    s.fill('head2', 0xD8CFB8, 0, 99, ('top',), 5)
    s.fill('head2', 0xD8CFB8, 0, 2, ('front', 'right', 'left', 'back'), 5)
    s.fill('head2', 0xB9B6AE, 3, 6, ('back',), 6, .1)
    s.dot('head', 'front', 1, 5, 0xA87860); s.dot('head', 'front', 6, 5, 0xA87860)      # des rides de soleil
    s.fill('body', 0x6D6F66, fold=.07)
    s.fill('body2', 0x55574F, 7, 99, ('front', 'back', 'right', 'left'), 6)
    for y in range(12):                                         # la toise, marquée tous les pouces
        s.dot('body2', 'front', min(7, y * 7 // 11), y, 0x8A6238 if y % 2 else 0xE4D9B4)
        s.dot('body2', 'back', max(0, 7 - y * 7 // 11), y, 0x8A6238 if y % 2 else 0xE4D9B4)
    for p in ('rarm', 'larm'):
        s.fill(p, 0x6D6F66, fold=.06)
        for side in ('right', 'front', 'left', 'back'):
            s.dot(p, side, 0, 7, 0xD8CFB8, s.face(p, side)[2])
    s.hands(0xD6C8B8)
    for p in ('rleg', 'lleg'):
        s.fill(p, 0x3F3A34, fold=.06)
        s.fill(p, 0x2A2521, 9, 99, ('right', 'front', 'left', 'back', 'bottom'), 4)
        s.fill(p + '2', 0x55574F, 0, 4, ('right', 'front', 'left', 'back'), 6)
    s.save('gersende')

def garance():                                                  # herboriste : tresse brune piquée de feuilles, robe d'écorce, tablier de mousse, mains vertes
    s = Skin(True)
    s.look(0x9A6A4C, 0x5E7F3A, 0x3E2A1C, 0x7E4A3C)
    s.hair(0x4A3120, 2, 7, 7)
    s.fill('head2', 0x4A3120, 0, 99, ('back',), 6, .15)
    for x, y in ((0, 0), (2, 1), (5, 0), (7, 1)):                # une couronne de feuilles, pas de fleurs : elle attend
        s.dot('head2', 'front', x, y, 0x6E9A3E)
    for x in range(0, 8, 2):
        s.dot('head2', 'right', x, 1, 0x5B8433); s.dot('head2', 'left', x, 1, 0x7BA648)
    s.fill('body', 0x5C4630, fold=.08)
    s.fill('body2', 0x5B7A35, 4, 99, ('front',), 9)              # le tablier de mousse
    for y in range(4):
        s.dot('body2', 'front', 1, y, 0x4A3120); s.dot('body2', 'front', 6, y, 0x4A3120)
    s.dot('body2', 'front', 4, 6, 0xBFE07A); s.dot('body2', 'front', 3, 7, 0xBFE07A)      # la Sève-pierre dans la poche
    for p in ('rarm', 'larm'):
        s.fill(p, 0x6B5238, fold=.06)
        s.fill(p, 0x7C8A4A, 9, 99, ('right', 'front', 'left', 'back', 'bottom'), 5)       # les mains vertes jusqu'au poignet
    for p in ('rleg', 'lleg'):
        s.fill(p, 0x4C3A28, fold=.07)
        s.fill(p, 0x2E2318, 9, 99, ('right', 'front', 'left', 'back', 'bottom'), 4)
        s.fill(p + '2', 0x5C4630, 0, 6, ('right', 'front', 'left', 'back'), 7)
    s.save('garance')

def isaut():                                                    # factrice du ciel : casquette bleue à visière, lunettes de vol, écharpe blanche, sacoche, et des chaussettes sans une tache
    s = Skin(True)
    s.look(0xD9A583, 0x3F7FA8, 0xB5622E, 0xA85A4C)
    s.hair(0xB5622E, 1, 6, 8)
    s.fill('head2', 0x3E6E9A, 0, 99, ('top',), 5)
    s.fill('head2', 0x3E6E9A, 0, 2, ('front', 'right', 'left', 'back'), 5)
    s.dot('head2', 'front', 0, 2, 0x24435F, 8)                   # la visière
    s.dot('head2', 'front', 1, 0, 0x8A6238, 6)                   # les lunettes, relevées
    s.dot('head2', 'front', 1, 1, 0xBFE4F2, 2); s.dot('head2', 'front', 5, 1, 0xBFE4F2, 2)
    s.dot('head', 'front', 1, 5, 0xC98A6A); s.dot('head', 'front', 6, 5, 0xC98A6A)      # des joues de grand vent
    s.fill('head2', 0xB5622E, 3, 8, ('back',), 6, .1)
    s.fill('body', 0x4C7FAE, fold=.06)
    for side in ('front', 'back', 'right', 'left'):              # l'écharpe, qui part de côté
        s.dot('body2', side, 0, 0, 0xF2F4F2, s.face('body2', side)[2], 2)
    s.dot('body2', 'back', 5, 2, 0xE3E8EA, 2, 6)
    for y in range(3, 12):                                       # la bandoulière et la sacoche
        s.dot('body2', 'front', min(7, y * 7 // 11), y, 0x7A4E2C); s.dot('body2', 'back', max(0, 7 - y * 7 // 11), y, 0x7A4E2C)
    s.fill('body2', 0x8A5A34, 7, 12, ('left',), 5); s.dot('body2', 'left', 0, 7, 0xF2F4F2, 4)
    s.dot('body', 'front', 2, 4, 0xE8C25A); s.dot('body', 'front', 2, 7, 0xE8C25A)
    for p in ('rarm', 'larm'):
        s.fill(p, 0x4C7FAE, fold=.05)
        for side in ('right', 'front', 'left', 'back'):
            s.dot(p, side, 0, 8, 0xE8C25A, s.face(p, side)[2])
    s.hands(0xD9A583)
    for p in ('rleg', 'lleg'):
        s.fill(p, 0x35506B, fold=.06)
        s.fill(p, 0xF4F2EC, 8, 99, ('right', 'front', 'left', 'back', 'bottom'), 3)       # des chaussettes blanches : elle n'a jamais marché par terre
    s.save('isaut')

def ambroise():                                                 # veilleur : bonnet de nuit, moustache blanche, paupières lourdes, une couverture sur les épaules
    s = Skin(False)
    s.look(0xD9B9A2, 0x6E8296, 0xD8DADC, 0x9A6B5E)
    s.dot('head', 'front', 1, 4, 0xB08D78, 2); s.dot('head', 'front', 5, 4, 0xC9A68F, 2)  # un œil fermé, l'autre presque
    s.dot('head', 'front', 5, 4, 0x3E4C5A)
    s.dot('head', 'front', 2, 6, 0xECEEEF, 4); s.dot('head', 'front', 1, 7, 0xDADDE0, 6); s.dot('head', 'front', 3, 7, 0x9A6B5E, 2)
    s.hair(0xC9CDD1, 1, 5, 7)
    s.fill('head2', 0x3A4A5E, 0, 99, ('top',), 5)                # le bonnet
    s.fill('head2', 0x3A4A5E, 0, 2, ('right', 'front', 'left', 'back'), 5, .08)
    s.fill('head2', 0xC4CCD4, 2, 3, ('right', 'front', 'left', 'back'), 5)
    s.fill('head2', 0x3A4A5E, 3, 6, ('back',), 5, .08)
    s.dot('head2', 'back', 3, 6, 0xDCE2E8, 2, 2)                 # son pompon, qui pend
    s.fill('body', 0x39404A, fold=.07)
    for y in range(3, 12, 3):
        s.dot('body', 'front', 4, y, 0x9FC3E8)                   # des boutons de Larme
    s.fill('body2', 0x7F93A8, 0, 7, ('right', 'front', 'left', 'back', 'top'), 6, .06)    # la couverture, nouée devant
    for side in ('right', 'front', 'left', 'back'):
        w = s.face('body2', side)[2]
        for x in range(w):
            s.dot('body2', side, x, 2, 0xD5DCE3); s.dot('body2', side, x, 5, 0xD5DCE3)
            if x % 2: s.clear('body2', side, x, 6)
    for y in range(7):
        s.clear('body2', 'front', 3 + (y > 1), y, 1 + (y > 2))
    s.dot('body2', 'front', 3, 0, 0x5F7389, 2)
    for p in ('rarm', 'larm'):
        s.fill(p, 0x39404A, fold=.07)
        s.fill(p + '2', 0x7F93A8, 0, 5, ('right', 'front', 'left', 'back', 'top'), 6, .06)
        for side in ('right', 'front', 'left', 'back'):
            for x in range(s.face(p, side)[2]):
                s.dot(p + '2', side, x, 2, 0xD5DCE3)
    s.hands(0xD9B9A2)
    for p in ('rleg', 'lleg'):
        s.fill(p, 0x2C3038, fold=.07)
        s.fill(p, 0x5E4A3A, 9, 99, ('right', 'front', 'left', 'back', 'bottom'), 5)       # des pantoufles
        s.fill(p, 0xCFC7B8, 8, 9, ('right', 'front', 'left', 'back'), 5)
    s.save('ambroise')

def veille():                                                   # ceux de la ruelle des Chaises : pâles, à demi transparents, chacun avec un seul détail à lui
    for i in range(6):
        s = Skin(False)
        s.look(0xBFD8EA, 0x4F6F8C, 0x8FB0C8, 0x8FB0C8)
        for x in (1, 5):
            s.dot('head', 'front', x, 4, 0x6D8CA6, 2)            # les yeux fermés
        s.hair((0xE2ECF4, 0x7F9DB6, 0x9DB8CC, 0xE2ECF4, 0x7F9DB6, 0xD3E2EE)[i], 1 + (i in (1, 5)), 5 + (i in (1, 3, 5)), 8)
        s.fill('body', (0x7D9CB5, 0x8FB0C8, 0x6D8CA6, 0x9DB8CC, 0xA9C6DA, 0x86A6BE)[i], fold=.08)
        for p in ('rarm', 'larm'):
            s.fill(p, (0x7D9CB5, 0x8FB0C8, 0x6D8CA6, 0x9DB8CC, 0xA9C6DA, 0x86A6BE)[i], fold=.07)
        s.hands(0xBFD8EA)
        for p in ('rleg', 'lleg'):
            s.fill(p, 0x5E7D98, fold=.07)
        if i == 0:                                               # le chapeau du vieux à la canne
            s.fill('head2', 0x557391, 0, 2); s.fill('head2', 0x557391, 0, 99, ('top',))
        if i == 1:                                               # le tablier de la soupe
            s.fill('body2', 0xDCE9F3, 4, 99, ('front',))
        if i == 2:                                               # la moustache du rieur
            s.dot('head', 'front', 2, 5, 0xE8F1F8, 4); s.dot('head', 'front', 3, 6, 0x5E7D98, 2)
        if i == 3:                                               # le chignon et le tricot
            s.fill('head2', 0xE2ECF4, 1, 5, ('back',)); s.fill('body2', 0xDCE9F3, 6, 9, ('front',), fold=.15)
        if i == 4:                                               # le bonnet de l'enfant
            s.fill('head2', 0xE2ECF4, 0, 3); s.fill('head2', 0xE2ECF4, 0, 99, ('top',))
        if i == 5:                                               # le châle d'Ida
            s.fill('body2', 0xE8F1F8, 0, 6, ('right', 'front', 'left', 'back', 'top'), fold=.1)
            for p in ('rarm2', 'larm2'):
                s.fill(p, 0xE8F1F8, 0, 5, ('right', 'front', 'left', 'back', 'top'), fold=.1)
        s.a[..., 3] = np.where(s.a[..., 3] > 0, 205, 0)
        s.save(f'veille_{i}')

def firmin():                                                   # déménageur de marée : barbe blanche, ciré bleu nuit, bretelles de corde, pantalon mouillé jusqu'aux genoux
    s = Skin(False)
    s.look(0xC98F6B, 0x3E8C97, 0xE9E4D6, 0x9A5B48)
    s.fill('head', 0xE9E4D6, 6, 99, ('right', 'front', 'left'), 7)  # la barbe
    s.dot('head', 'front', 3, 6, 0x9A5B48, 2)
    s.fill('head2', 0xEDE8DB, 6, 99, ('front',), 7)
    s.clear('head2', 'front', 3, 6, 2)
    s.fill('head2', 0x24505C, 0, 2, ('right', 'front', 'left', 'back'), 5)  # bonnet de laine, un pompon de corail
    s.fill('head2', 0x24505C, 0, 99, ('top',), 5)
    s.fill('head2', 0x9FD6CF, 2, 3, ('right', 'front', 'left', 'back'), 4)
    s.dot('head2', 'top', 3, 3, 0xE58A6B, 2, 2)
    s.fill('body', 0xE4DCC6, fold=.05)
    for y in range(1, 12, 3):                                    # marinière
        for side in ('front', 'back'):
            s.dot('body', side, 0, y, 0x3A7F8C, 8)
    for x in (1, 6):
        for y in range(12):
            for side in ('front', 'back'):
                s.dot('body2', side, x, y, 0xA9864F if y % 2 else 0x8A6A3B)
    s.fill('body2', 0x8A6A3B, 9, 10, ('right', 'front', 'left', 'back'), 6)
    s.dot('body2', 'front', 3, 9, 0xBFF2EA, 2)
    for p in ('rarm', 'larm'):
        s.fill(p, 0xE4DCC6, 0, 6, noise=4)
        s.fill(p, 0xC98F6B, 6, 99, noise=4)
        for side in ('right', 'front', 'left', 'back'):
            for y in (1, 4):
                s.dot(p, side, 0, y, 0x3A7F8C, 4)
        s.fill(p + '2', 0x7A5A34, 9, 11, ('right', 'front', 'left', 'back'), 6)  # gants de corde
    for p in ('rleg', 'lleg'):
        s.fill(p, 0x35506A, 0, 6, noise=5, fold=.06)
        s.fill(p, 0x213646, 6, 9, ('right', 'front', 'left', 'back'), 4)  # la ligne de l'eau
        s.fill(p, 0x2A2A28, 9, 99, ('right', 'front', 'left', 'back', 'bottom'), 4)
        s.fill(p + '2', 0x2F3B3A, 8, 12, ('right', 'front', 'left', 'back'), 4)
    s.save('firmin')

def isarde():                                                   # guetteuse de Midi : peau brune, cheveux blancs tressés, voile ocre, lunettes d'or relevées sur le front
    s = Skin(True)
    s.look(0x8A5638, 0xE0A83A, 0xE8E0CE, 0x6E3B2A)
    s.hair(0xE8E0CE, 1, 5, 8)
    s.fill('head2', 0xC9772F, 0, 2, ('right', 'left', 'back'), 5)
    s.fill('head2', 0xC9772F, 0, 99, ('top',), 5)
    s.fill('head2', 0xB5652A, 2, 99, ('back',), 6)
    s.dot('head2', 'front', 0, 1, 0x8A5A1E, 8)                   # la monture, puis les deux verres
    for x in (1, 5):
        s.dot('head2', 'front', x, 0, 0xD9A441, 2, 3)
        s.dot('head2', 'front', x, 1, 0xFFF0B0, 2)
    s.fill('body', 0xE4CFA0, fold=.06)
    s.fill('body2', 0xC9772F, 0, 4, ('right', 'front', 'left', 'back'), 6)
    s.dot('body2', 'front', 3, 1, 0xD9A441, 2, 2)
    s.fill('body', 0x28527A, 8, 10, ('right', 'front', 'left', 'back'), 5)
    s.dot('body', 'front', 3, 8, 0xD9A441, 2, 2)
    for p in ('rarm', 'larm'):
        s.fill(p, 0xE4CFA0, 0, 8, noise=4)
        s.fill(p, 0x8A5638, 8, 99, noise=4)
        for side in ('right', 'front', 'left', 'back'):
            s.dot(p, side, 0, 7, 0xC9772F, 3)
            s.dot(p, side, 0, 9, 0xD9A441, 3)
    for p in ('rleg', 'lleg'):
        s.fill(p, 0xD6BE8C, 0, 9, noise=5, fold=.08)
        s.fill(p, 0x6B4526, 9, 99, ('right', 'front', 'left', 'back', 'bottom'), 4)
        s.fill(p + '2', 0xE4CFA0, 0, 6, ('right', 'front', 'left', 'back'), 5)
    s.save('isarde')

def ferreol():                                                   # charpentier : un chapeau trop haut, des favoris roux, un mètre autour du cou
    s = Skin(False)
    s.look(0xD9A583, 0x4B6B4A, 0xA5572B, 0x9A5A48)
    s.hair(0xA5572B, 1, 5, 6)
    for x in (0, 7):
        s.dot('head', 'front', x, 4, 0xA5572B, 1, 3)
    s.dot('head', 'front', 2, 7, 0xA5572B, 4)
    s.fill('head2', 0x5B4630, 0, 99, ('top',), 5)                # le chapeau, avec son ruban gradué
    s.fill('head2', 0x5B4630, 0, 1, ('right', 'front', 'left', 'back'), 5)
    s.fill('head2', 0x8B8F92, 1, 2, ('right', 'front', 'left', 'back'), 4)
    s.fill('head2', 0x4A3826, 2, 3, ('right', 'front', 'left', 'back'), 4)
    s.dot('head2', 'left', 2, 0, 0xDCD7BF, 4)                    # un crayon d'os derrière l'oreille
    s.fill('body', 0xCFC8B6, fold=.06)
    s.fill('body2', 0x6E4E30, 4, 99, ('front',), 5, .05)         # le tablier de cuir et sa poche
    s.dot('body2', 'front', 2, 7, 0x4A3420, 4); s.dot('body2', 'front', 3, 6, 0xDCD7BF); s.dot('body2', 'front', 5, 5, 0x8B8F92, 1, 2)
    for x in (1, 6):                                             # le mètre, gradué
        for y in range(0, 7):
            s.dot('body2', 'front', x, y, 0xE8D9A0 if y % 2 else 0x3A3128)
    s.fill('body2', 0xE8D9A0, 0, 1, ('right', 'left', 'back'), 3)
    for p in ('rarm', 'larm'):
        s.fill(p, 0xCFC8B6, fold=.06)
        s.fill(p, 0xD9A583, 7, 99, ('right', 'front', 'left', 'back', 'bottom'), 3)
        s.fill(p + '2', 0xE4DECF, 5, 7, ('right', 'front', 'left', 'back'), 4)   # les manches roulées
    for p in ('rleg', 'lleg'):
        s.fill(p, 0x59605F, fold=.07)
        s.fill(p, 0x3F2F20, 8, 99, ('right', 'front', 'left', 'back', 'bottom'), 5)
        s.dot(p, 'front', 0, 11, 0x8B8F92, 4)                    # des semelles un peu épaisses
    s.save('ferreol')

def colombe():                                                  # copiste de la Marge : lunettes, cheveux roux relevés par une plume, tablier taché, manches de lustrine
    s = Skin(True)
    s.look(0xEBC9AE, 0x5B3A22, 0x8E4A24, 0xB4665A)
    s.hair(0x9A4F25, 1, 4, 7)
    s.fill('head2', 0xA3552A, 0, 99, ('top',), 6)                # la frange et les tempes
    s.fill('head2', 0xA3552A, 0, 2, ('front',), 6)
    s.dot('head2', 'front', 0, 2, 0x8A4420, 2); s.dot('head2', 'front', 6, 2, 0x8A4420, 2)
    s.fill('head2', 0x9A4F25, 0, 5, ('right', 'left'), 6)
    s.fill('head2', 0x8A4420, 0, 3, ('back',), 6)
    s.dot('head2', 'back', 2, 0, 0xA85A2C, 4, 3)                 # le chignon
    s.dot('head2', 'top', 5, 1, 0xF4EDDA, 1, 5); s.dot('head2', 'right', 2, 0, 0xF4EDDA, 3); s.dot('head2', 'right', 1, 1, 0x2A2433)   # la plume, plantée dedans
    for x in (0, 4):                                             # les verres
        s.dot('head2', 'front', x + 1, 3, 0xC9A24B, 2); s.dot('head2', 'front', x + 1, 5, 0xC9A24B, 2)
        s.dot('head2', 'front', x if x else 0, 4, 0xC9A24B); s.dot('head2', 'front', x + 3, 4, 0xC9A24B)
    s.dot('head', 'front', 6, 6, 0x2A2433)                       # une tache d'encre sur la joue
    s.fill('body', 0x7A3B2E, fold=.07)                           # robe brique
    s.fill('body', 0xF1E8D3, 0, 2, ('front', 'back'), 5)         # le col
    s.dot('body', 'front', 3, 1, 0x2A2433, 2, 2)
    s.fill('body2', 0xE9DDC0, 4, 12, ('front',), 6)              # le tablier, et ses lignes écrites
    for y in (6, 8, 10):
        s.dot('body2', 'front', 1, y, 0x4A3F4E, 5 - (y == 10) * 2)
    s.dot('body2', 'front', 6, 9, 0x2A2433, 1, 2); s.fill('body2', 0x4B2E1C, 4, 5, ('right', 'left', 'back'), 4)
    for p in ('rarm', 'larm'):
        s.fill(p, 0x7A3B2E, 0, 6, noise=5)
        s.fill(p, 0x2F2A38, 5, 10, ('right', 'front', 'left', 'back'), 5)   # la lustrine
    s.hands(0xEBC9AE)
    s.dot('rarm', 'front', 1, 11, 0x2A2433, 2)
    for p in ('rleg', 'lleg'):
        s.fill(p, 0x6A3227, 0, 8, noise=5, fold=.08)
        s.fill(p, 0x3A2A20, 8, 99, ('right', 'front', 'left', 'back', 'bottom'), 4)
        s.fill(p + '2', 0x7A3B2E, 0, 7, ('right', 'front', 'left', 'back'), 6)
    s.save('colombe')

def ursule():                                                    # sergent à la retraite : une capote usée, un chapeau de paille, un coquelicot
    s = Skin(False)
    s.look(0xC98F6E, 0x4A5A66, 0x8C8C8A, 0x8E4E40)
    s.hair(0x9A9A98, 1, 3, 5)
    s.dot('head', 'front', 5, 5, 0xA86A52, 1, 2)                 # une vieille cicatrice, sur la joue
    s.fill('head2', 0xD8B65C, 0, 99, ('top',), 6)                # la paille
    s.fill('head2', 0xD8B65C, 0, 2, ('right', 'front', 'left', 'back'), 6)
    s.fill('head2', 0x5A6152, 2, 3, ('right', 'front', 'left', 'back'), 4)   # le ruban vient de l'uniforme
    s.dot('head2', 'right', 5, 1, 0xC9302A, 2, 2); s.dot('head2', 'right', 5, 2, 0x2A1614)
    s.fill('body', 0x6B7263, fold=.07)
    s.dot('body', 'front', 3, 0, 0xE0D8C4, 2)
    for y in (2, 4, 6):                                          # deux boutons d'origine, un en bois
        s.dot('body', 'front', 2, y, 0xC9A64A if y != 4 else 0x7A4E2C); s.dot('body', 'front', 5, y, 0xC9A64A)
    s.fill('body2', 0x7C5230, 7, 8, ('right', 'front', 'left', 'back'), 4)   # le ceinturon, et le sécateur à la place du pistolet
    s.dot('body2', 'front', 3, 7, 0xC9A64A, 2); s.dot('body2', 'left', 1, 8, 0x9AA0A3, 1, 3); s.dot('body2', 'left', 2, 8, 0xB03A2E, 1, 3)
    s.fill('body2', 0x5F6658, 8, 99, ('right', 'front', 'left', 'back'), 5)
    for p in ('rarm', 'larm'):
        s.fill(p, 0x6B7263, fold=.07)
        s.fill(p, 0x8A5A34, 8, 99, ('right', 'front', 'left', 'back', 'bottom'), 5)   # des gants de jardin
        s.fill(p + '2', 0x5A6152, 0, 1, ('top', 'right', 'front', 'left', 'back'), 4)
    for y in (3, 4, 5):                                          # les trois galons, sur la manche
        s.dot('larm2', 'left', 1 if y != 4 else 1, y, 0xC9A64A, 2)
    for p in ('rleg', 'lleg'):
        s.fill(p, 0x5A5046, fold=.07)
        s.dot(p, 'front', 1, 4, 0x8A7356, 2, 2)                  # des genoux reprisés
        s.fill(p, 0x3E4A35, 7, 99, ('right', 'front', 'left', 'back', 'bottom'), 5)   # des bottes en caoutchouc
    s.save('ursule')

def odilon():                                                  # un vieux monsieur tout blanc, sauf un mouchoir violet, avec des nœuds
    s = Skin(False)
    s.look(0xE3B79A, 0x7D93B8, 0xE9E6E0, 0xB0705F)
    s.hair(0xEDEAE4, 0, 6, 6)
    s.fill('head', 0xE3B79A, 0, 99, ('top',), 3)                 # le dessus du crâne est nu
    s.fill('head2', 0xF4F2EC, 3, 7, ('right', 'left', 'back'), 7, .1)
    s.dot('head', 'front', 0, 6, 0xEDEAE4, 8, 2); s.dot('head', 'front', 1, 5, 0xEDEAE4); s.dot('head', 'front', 6, 5, 0xEDEAE4); s.dot('head', 'front', 3, 6, 0xB0705F, 2)   # une barbe courte
    s.dot('head', 'front', 0, 5, 0xE79C8C); s.dot('head', 'front', 7, 5, 0xE79C8C)
    s.fill('body', 0xEFEDE7, fold=.08)
    s.fill('body2', 0xD9D6CF, 0, 99, ('right', 'left', 'back'), 4, .06)   # un gilet, boutonné de travers
    s.fill('body2', 0xD9D6CF, 0, 99, ('front',), 4, .06)
    for y in (2, 5, 8):
        s.dot('body2', 'front', 4 if y != 5 else 3, y, 0x8F8B84)
    s.dot('body2', 'front', 5, 3, 0x8E62C6, 2, 3); s.dot('body2', 'front', 5, 5, 0xB48AE6); s.dot('body2', 'front', 6, 6, 0x8E62C6)   # le mouchoir et son nœud
    for p in ('rarm', 'larm'):
        s.fill(p, 0xEFEDE7, fold=.07)
        s.hands(0xE3B79A)
    for p in ('rleg', 'lleg'):
        s.fill(p, 0xC9C6C0, fold=.07)
        s.fill(p, 0x9B8F86 if p == 'rleg' else 0x7F8C9A, 9, 99, ('right', 'front', 'left', 'back', 'bottom'), 4)   # deux pantoufles, pas la même paire
    s.save('odilon')

for f in (maud, tibalt, anselme, passante, orsane, taule, basile, gersende, garance, isaut, ambroise, veille, firmin, isarde, ferreol, colombe, ursule, odilon):
    f()
