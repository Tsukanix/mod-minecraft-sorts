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


ALL = {f.__name__: f for f in (statue, champion)}
for name in sys.argv[1:] or ALL:
    ALL[name]()
