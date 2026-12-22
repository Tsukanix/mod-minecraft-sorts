"""Écrit tous les modèles de raid. À lancer depuis la racine du dépôt : python tools/raid/modeles.py [nom…]"""
import sys

from atelier import Material, Model, humanoid, rgb

STEEL = Material("#aeb4bd", "metal", 0.1, 0.3)
GOLD = Material("#c9973a", "metal", 0.12, 0.3)
LEATHER = Material("#5b3a24", "leather", 0.14, 0.15)
WOOD = Material("#6e4a2b", "wood", 0.16, 0.1)


def weapons(m, blade, shaft, trim):
    """1 lance, 2 deux lames, 3 marteau : dans la main droite (et la gauche pour la seconde lame)."""
    lance = m.bone("form_1_lance", "fore_r", (0, 5, 0), (90, 0, 0))
    m.box(lance, (-0.5, -30, -0.5), (1, 40, 1), shaft, 0.2)
    m.box(lance, (-1, -34, -1), (2, 5, 2), trim)
    m.box(lance, (-1.5, -42, -0.5), (3, 8, 1), blade)
    m.box(lance, (-0.5, -45, -0.5), (1, 3, 1), blade)
    for side in ("r", "l"):
        sword = m.bone("form_2_blade_" + side, "fore_" + side, (0, 5, 0), (80, 0, 0))
        m.box(sword, (-0.5, -2, -0.5), (1, 5, 1), shaft, 0.1)
        m.box(sword, (-0.5, -3, -2.5), (1, 1, 5), trim, 0.1)
        m.box(sword, (-0.5, -17, -1.5), (1, 14, 3), blade, -0.15)
        m.box(sword, (-0.5, -20, -0.5), (1, 3, 1), blade, -0.1)
    hammer = m.bone("form_3_hammer", "fore_r", (0, 5, 0), (85, 0, 0))
    m.box(hammer, (-0.5, -22, -0.5), (1, 29, 1), shaft, 0.3)
    m.box(hammer, (-4, -29, -6), (8, 8, 12), blade)
    m.box(hammer, (-4, -29, -7), (8, 8, 1), trim, 0.4)
    m.box(hammer, (-4, -29, 6), (8, 8, 1), trim, 0.4)


def statue():
    """Combattant de grès ranimé par la foule : fissures d'or, visage effacé."""
    m = Model("statue", seed=11)
    r = m.random
    stone, dark = Material("#c8b083", grain=0.16), Material("#a88f64", grain=0.16)

    def cracked(density):
        cracks = {}

        def paint(face, x, y, w, h):
            if face not in cracks:
                path, cx = set(), r.randrange(w)
                if r.random() < density:
                    for cy in range(h):
                        cx = max(0, min(w - 1, cx + r.choice((-1, 0, 0, 1))))
                        path.add((cx, cy))
                cracks[face] = path
            return (rgb("#ffcf5e"), True) if (x, y) in cracks[face] else None
        return paint

    def face(side, x, y, w, h):
        if side == "front" and h // 2 - 1 <= y <= h // 2 and (w // 4 <= x < w // 4 + 3 or w - w // 4 - 3 <= x < w - w // 4):
            return rgb("#ffe08a"), True
        return None
    humanoid(m, stone, stone, dark)
    for b in m.boxes:
        b[5] = cracked(0.45)
    m.box("head", (-4, -8, -4), (8, 8, 8), stone, 0, face)
    m.box("head", (-5, -8, -5), (10, 3, 10), dark)          # bord du casque
    m.box("head", (-1, -12, -4), (2, 4, 9), dark)           # cimier
    m.box("body", (-5, -12, -3), (10, 3, 6), dark)          # épaules
    m.box("body", (-4, 0, -3), (8, 5, 1), dark)             # tablier
    m.box("body", (-4, 0, 2), (8, 5, 1), dark)
    m.box("fore_l", (-3, 0, -1), (1, 8, 8), dark)           # bouclier brisé
    weapons(m, dark, stone, Material("#e0b04c", "metal"))
    m.save()


def champion():
    """Garance Rohl : armure de parade ternie, une couronne qu'on ne lui a jamais donnée, un ruban rouge au bras."""
    m = Model("champion", seed=5)
    skin, hair = Material("#c98d6b", "skin", 0.06, 0.05), Material("#7a2f1c", "hair", 0.2, 0.05)
    plate, dark = Material("#8f8a86", "metal", 0.12, 0.35), Material("#4a4650", "metal", 0.12, 0.3)
    red, red_dark = Material("#a3252f", "cloth", 0.12, 0.1), Material("#6e1722", "cloth", 0.12, 0.1)

    def face(side, x, y, w, h):
        if side == "front":
            if y in (8, 9) and x in (3, 4, 11, 12):
                return rgb("#fff3d6") if x in (3, 12) else rgb("#4a2b18")
            if y == 6 and x in (2, 3, 4, 11, 12, 13):
                return rgb("#5a2415")
            if y == 13 and 6 <= x <= 9:
                return rgb("#9a5a48")
            if x == 12 and 9 <= y <= 13 or x == 11 and y in (12, 13):
                return rgb("#e2b49c")                      # vieille cicatrice
        if y < 4 or side == "back" or side in ("left", "right") and y < 9:
            return hair.color
        return None

    def trim(side, x, y, w, h):
        return GOLD.color if y >= h - 2 or side == "front" and abs(x - (w - 1) / 2) < 1 else None

    def sun(side, x, y, w, h):
        if side == "front":
            d = ((x - w / 2 + 0.5) ** 2 + (y - h / 2 + 0.5) ** 2) ** 0.5
            if d < 2.5 or 3.6 < d < 4.6:
                return GOLD.color
        return GOLD.color if y >= h - 1 else None

    def worn(side, x, y, w, h):
        return GOLD.color if y >= h - 2 else None
    humanoid(m, LEATHER, dark, LEATHER)
    m.box("head", (-4, -8, -4), (8, 8, 8), skin, 0, face)
    m.box("head", (-4, -9, -3), (8, 3, 8), hair, 0.3)
    m.bone("plume", "head", (0, -7, 4))
    m.box("plume", (-1, 0, 0), (2, 11, 2), hair)            # tresse
    m.box("plume", (-1, 9, 0), (2, 2, 2), red, 0.3)
    m.box("head", (-5, -7, -5), (10, 1, 10), GOLD, -0.4)    # le bandeau où manque la couronne
    m.box("body", (-4, -12, -2), (8, 7, 4), plate, 0.6, sun)
    m.box("body", (-4, -1, -2), (8, 2, 4), LEATHER, 0.55, lambda s, x, y, w, h: GOLD.color if s == "front" and abs(x - w / 2 + 0.5) < 2 else None)
    m.box("arm_r", (-3, -3, -3), (5, 4, 6), plate, 0.2, trim)
    m.box("arm_r", (-3, 1, -3), (5, 2, 6), dark, -0.1)
    m.box("arm_l", (-2, -3, -3), (4, 3, 6), dark, 0.1, worn)
    m.box("fore_r", (-2, 1, -2), (4, 4, 4), plate, 0.35, worn)
    m.box("fore_l", (-2, 1, -2), (4, 4, 4), plate, 0.35, worn)
    m.box("arm_l", (-2, 1, -2), (4, 2, 4), red, 0.4)        # le ruban de Garance
    m.bone("ribbon", "arm_l", (2.4, 2, 1))
    m.box("ribbon", (0, 0, -1), (1, 9, 2), red, -0.3)
    for side in ("r", "l"):
        m.box("leg_" + side, (-2, 0, -2), (4, 5, 4), dark, 0.3)
        m.box("shin_" + side, (-2, 0, -2), (4, 6, 4), plate, 0.35, worn)
        m.box("shin_" + side, (-2, -1, -3), (4, 2, 1), GOLD, 0.1)
    m.bone("skirt_f", "body", (0, 0, -2.4))
    m.box("skirt_f", (-3, 0, 0), (6, 9, 1), red, -0.1, lambda s, x, y, w, h: GOLD.color if y >= h - 2 else None)
    m.bone("skirt_b", "body", (0, 0, 1.6))
    m.box("skirt_b", (-4, 0, 0), (8, 10, 1), red_dark, -0.1)
    m.bone("cape", "body", (0, -11.5, 2.8))
    m.box("cape", (-5, 0, 0), (10, 20, 1), red, -0.1, lambda s, x, y, w, h: GOLD.color if y >= h - 2 else red_dark.color if (x * 7 + y * 3) % 23 == 0 or y > h - 9 and (x // 3) % 3 == 0 and s in ("front", "back") and y > h - 3 - (x * 5) % 7 else None)
    weapons(m, STEEL, WOOD, GOLD)
    m.save()


def crossbow(m, bone):
    b = m.bone("form_4_crossbow", bone, (0, 5, 0), (90, 0, 0))
    m.box(b, (-1, -9, -1), (2, 13, 2), WOOD)
    m.box(b, (-6, -9, -1), (12, 1, 1), STEEL, 0.1)


def defender():
    """Garde de la citadelle : maille, tabard bleu et or, casque à nasal, visage dans l'ombre."""
    m = Model("defender", seed=21)
    mail, blue = Material("#6f747c", "metal", 0.2, 0.15), Material("#2c4a86", "cloth", 0.12, 0.1)

    def face(side, x, y, w, h):
        if side == "front" and y > 6:
            if y in (8, 9) and x in (4, 5, 10, 11):
                return rgb("#9fd0ff"), True
            return rgb("#1b1a20") if 2 < x < 13 and not 7 <= x <= 8 else None
        return None

    def tabard(side, x, y, w, h):
        gold = side in ("front", "back") and (abs(x - w / 2 + 0.5) < 1.2 or abs(y - 6) < 1.2) or y >= h - 1
        return GOLD.color if gold else None
    humanoid(m, mail, mail, LEATHER)
    m.box("head", (-4, -8, -4), (8, 8, 8), STEEL, 0.1, face)
    m.box("head", (-5, -7, -5), (10, 1, 10), STEEL)
    m.box("body", (-4, -12, -2), (8, 11, 4), blue, 0.45, tabard)
    m.bone("skirt_f", "body", (0, -1, -2.4))
    m.box("skirt_f", (-3, 0, 0), (6, 8, 1), blue, 0, tabard)
    m.bone("skirt_b", "body", (0, -1, 1.5))
    m.box("skirt_b", (-3, 0, 0), (6, 8, 1), blue)
    for s in "rl":
        m.box("arm_" + s, (-2, -2, -2), (4, 3, 4), STEEL, 0.4)
        m.box("shin_" + s, (-2, 1, -2), (4, 5, 4), LEATHER, 0.3)
    weapons(m, STEEL, WOOD, GOLD)
    crossbow(m, "fore_r")
    m.save()


def siegewright():
    """Odon Brack : barbe grise, armure de fonte rivetée, dos nu de métal où pend un sac d'outils, marteau de maçon."""
    m = Model("siegewright", seed=22)
    iron, dark = Material("#5c5f66", "metal", 0.12, 0.4), Material("#33353c", "metal", 0.12, 0.3)
    beard, skin = Material("#b9b3a6", "hair", 0.2, 0.05), Material("#b98463", "skin", 0.06, 0.05)
    apron = Material("#6b4326", "leather", 0.16, 0.15)

    def rivets(side, x, y, w, h):
        return rgb("#c9a45a") if x % 5 == 2 and y in (2, h - 3) else None

    def face(side, x, y, w, h):
        if side == "front":
            if y == 7 and x in (3, 4, 11, 12):
                return rgb("#e8f0ff") if x in (3, 12) else rgb("#24303c")
            if y == 5 and (2 <= x <= 5 or 10 <= x <= 13):
                return beard.color
        return beard.color if side in ("left", "right", "back") and y > 5 else None
    humanoid(m, apron, dark, apron, wide=10, arm=5)
    m.box("head", (-4, -8, -4), (8, 8, 8), skin, 0, face)
    m.box("head", (-4, -4, -5), (8, 7, 2), beard, 0.2)
    m.box("head", (-5, -9, -5), (10, 3, 10), dark, 0, rivets)
    m.box("body", (-6, -13, -4), (12, 10, 5), iron, 0.3, rivets)            # plastron : rien dans le dos
    m.box("body", (-5, -3, -3), (10, 4, 2), iron, 0.2, rivets)
    m.box("body", (-3, -11, 2), (6, 7, 2), Material("#c23b2e", "cloth"), 0, lambda s, x, y, w, h: (rgb("#ff8a4a"), True) if s == "back" and 3 < x < w - 4 and 4 < y < h - 5 else None)
    for s in "rl":
        m.box("arm_" + s, (-3, -3, -4), (6, 6, 8), iron, 0.3, rivets)
        m.box("fore_" + s, (-3, 1, -3), (6, 5, 6), dark, 0.1, rivets)
        m.box("leg_" + s, (-2, 0, -3), (4, 5, 5), iron, 0.3)
        m.box("shin_" + s, (-2, 0, -3), (4, 6, 5), iron, 0.45, rivets)
    m.bone("skirt_f", "body", (0, 0, -3.2))
    m.box("skirt_f", (-4, 0, 0), (8, 9, 1), apron)
    h = m.bone("form_1_hammer", "fore_r", (0, 5, 0), (85, 0, 0))
    m.box(h, (-1, -20, -1), (2, 27, 2), WOOD)
    m.box(h, (-4, -28, -7), (8, 8, 14), Material("#8a857c", grain=0.18), 0, lambda s, x, y, w, h: GOLD.color if s in ("left", "right") and abs(x - w / 2) < 2 else None)
    m.save()


def siege_tower():
    """La tour roulante : charpente, peaux, meurtrière allumée, bélier de bronze."""
    m = Model("siege_tower", rig="engine", seed=23, size=256)
    hide, plank = Material("#7a5a3c", "leather", 0.2, 0.2), Material("#5f4126", "wood", 0.18, 0.15)

    def slit(side, x, y, w, h):
        if side in ("front", "left", "right") and abs(x - w / 2 + 0.5) < 3 and 6 < y < 10:
            return rgb("#ff9a3c"), True
        return rgb("#3b2615") if y % 8 == 7 else None
    m.bone("root")
    m.box("root", (-13, 17, -13), (26, 3, 26), plank)
    m.box("root", (-11, -3, -11), (22, 20, 22), plank, 0, lambda s, x, y, w, h: rgb("#3b2615") if x % 8 == 7 or abs(x - y) < 2 else None)
    m.box("root", (-9, -19, -9), (18, 16, 18), hide, 0, slit)
    m.box("root", (-11, -21, -11), (22, 2, 22), plank)
    for x, z in ((-11, -11), (8, -11), (-11, 8), (8, 8)):
        m.box("root", (x, -25, z), (3, 4, 3), plank)
    m.box("root", (-2, 7, -26), (4, 4, 18), WOOD)
    m.box("root", (-3, 6, -30), (6, 6, 5), Material("#b5773a", "metal", 0.12, 0.35))
    m.box("root", (-1, -33, -1), (2, 12, 2), WOOD)
    m.box("root", (1, -33, 0), (9, 6, 1), Material("#2c4a86", "cloth"), 0, lambda s, x, y, w, h: GOLD.color if y < 2 or y > h - 3 else None)
    m.save()


def wheel():
    m = Model("wheel", rig="engine", seed=24, size=64)
    m.bone("root")
    m.bone("spin", "root", (0, 14, 0))
    rim = Material("#6b4a2a", "wood", 0.18, 0.2)
    for i in range(4):
        b = m.bone(f"rim{i}", "spin", (0, 0, 0), (45 * i, 0, 0))
        m.box(b, (-1, -10, -4), (3, 2, 8), rim, 0.05 * i)
        m.box(b, (-1, 8, -4), (3, 2, 8), rim, 0.05 * i)
        m.box(b, (0, -8, -1), (1, 16, 2), WOOD)
    m.box("spin", (-3, -2, -2), (7, 4, 4), STEEL, 0, lambda s, x, y, w, h: (rgb("#ffb347"), True) if s in ("left", "right") and 2 < x < 5 and 2 < y < 5 else None)
    m.save()


def winch():
    m = Model("winch", rig="engine", seed=25, size=64)
    m.bone("root")
    for x in (-8, 6):
        m.box("root", (x, 4, -3), (2, 20, 6), WOOD)
    m.bone("spin", "root", (0, 11, 0))
    m.box("spin", (-6, -4, -4), (12, 8, 8), Material("#b99a64", "cloth", 0.2, 0.1), 0, lambda s, x, y, w, h: rgb("#6a5230") if x % 4 == 3 and s not in ("left", "right") else None)
    m.box("spin", (-10, -1, -1), (20, 2, 2), STEEL)
    m.box("spin", (-10, -7, -1), (1, 14, 2), WOOD)
    m.box("spin", (9, -7, -1), (1, 14, 2), WOOD)
    m.save()


ALL = {f.__name__: f for f in (statue, champion, defender, siegewright, siege_tower, wheel, winch)}
for name in sys.argv[1:] or ALL:
    ALL[name]()
