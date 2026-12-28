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


def lava(r, density=0.5):
    """Fissures de lave : un chemin brillant par face, plus ou moins souvent."""
    cracks = {}

    def paint(face, x, y, w, h):
        if face not in cracks:
            path, cx = {}, r.randrange(w)
            if r.random() < density:
                for cy in range(h):
                    path[cx, cy] = rgb("#ffb03a") if r.random() < 0.5 else rgb("#ff6a1c")
                    if r.random() < 0.55:
                        cx = max(0, min(w - 1, cx + r.choice((-1, 1))))
                        path[cx, cy] = rgb("#d23a10")
            cracks[face] = path
        c = cracks[face].get((x, y))
        return (c, True) if c else None
    return paint


def slag_worker():
    """Ouvrier de scorie : une croûte noire autour du métal en fusion, un vieux tablier, pas de visage : une fente."""
    m = Model("slag_worker", seed=31)
    crust, dark = Material("#3d3735", grain=0.22), Material("#2a2527", grain=0.2)
    apron = Material("#6a4a30", "leather", 0.18, 0.15)

    def face(side, x, y, w, h):
        if side == "front" and 7 <= y <= 9 and 2 <= x < w - 2:
            return (rgb("#ffd27a") if y == 8 else rgb("#ff7a22")), True
        return None
    humanoid(m, crust, crust, dark)
    m.box("head", (-4, -7, -4), (8, 7, 8), crust, 0, face)
    m.box("head", (-3, -10, -2), (3, 3, 4), dark)
    m.box("head", (1, -9, 0), (3, 2, 3), dark)
    m.box("body", (-5, -13, -3), (10, 4, 6), dark, 0.1, lava(m.random, 0.9))
    m.box("body", (-3, -9, -3), (6, 6, 1), dark, 0, lava(m.random, 1))
    m.bone("skirt_f", "body", (0, -2, -2.6))
    m.box("skirt_f", (-3, 0, 0), (6, 10, 1), apron)
    for s in "rl":
        m.box("arm_" + s, (-3, -3, -3), (5, 4, 6), dark, 0, lava(m.random, 0.8))
        m.box("fore_" + s, (-2, 2, -2), (4, 5, 4), dark, 0.35, lava(m.random, 0.9))
        m.box("shin_" + s, (-2, 1, -2), (4, 5, 4), dark, 0.3, lava(m.random, 0.6))
    weapons(m, Material("#4a4448", "metal", 0.15, 0.4), Material("#2a2527", grain=0.2), Material("#ff8a2a", glow=True))
    crossbow(m, "fore_r")
    m.save()


def magma_smith():
    """Ildric Vane : un vieux forgeron immense, barbe de braises, tablier brûlé. Armure 1 : en fusion ; 2 : froide et fendue ; 3 : aucune."""
    m = Model("magma_smith", seed=32, size=256)
    skin, soot = Material("#8a4f38", "skin", 0.1, 0.08), Material("#3a2a28", "cloth", 0.2, 0.1)
    apron, iron = Material("#5a3a24", "leather", 0.18, 0.15), Material("#55525a", "metal", 0.14, 0.4)

    def face(side, x, y, w, h):
        if side == "front":
            if y == 7 and x in (3, 4, 11, 12):
                return rgb("#ffe08a"), True
            if y in (5, 6) and (2 <= x <= 5 or 10 <= x <= 13):
                return rgb("#2a1a16")
            if y > 9 and (x * 7 + y * 3) % 11 == 0:
                return rgb("#5a2f22")
        return None

    def beard(side, x, y, w, h):
        k = y / h + ((x * 5) % 4) * 0.08
        return ((rgb("#ffd06a") if k > 0.85 else rgb("#ff8a2a") if k > 0.55 else rgb("#c8401a")), True) if (x * 3 + y) % 5 or k > 0.7 else rgb("#4a1a10")

    def burnt(side, x, y, w, h):
        if side == "front" and y > h - 6 and (x * 5) % 7 > h - y:
            return rgb("#1a1210")
        return rgb("#c9973a") if side == "front" and y < 2 else None
    humanoid(m, skin, skin, soot, wide=12, arm=5)
    m.box("head", (-4, -8, -4), (8, 8, 8), skin, 0, face)
    m.box("head", (-5, -9, -4), (10, 2, 9), soot)                                # bandeau
    m.bone("beard", "head", (0, -2, -4))
    m.box("beard", (-4, -1, -2), (8, 5, 3), Material("#ff8a2a"), 0.2, beard)
    m.box("beard", (-3, 4, -2), (6, 4, 2), Material("#ff8a2a"), 0, beard)
    m.box("body", (-4, -9, -3), (8, 9, 1), apron, 0.1, burnt)
    m.bone("skirt_f", "body", (0, 0, -2.8))
    m.box("skirt_f", (-5, 0, 0), (10, 11, 1), apron, 0, burnt)
    m.box("body", (-7, -1, -3), (14, 2, 6), Material("#3a2416", "leather"), 0.1)
    m.box("body", (5, 0, -2), (2, 6, 1), iron)                                   # la pince, à la ceinture
    m.box("body", (7, 0, -2), (1, 6, 1), iron)
    for s in "rl":
        m.box("fore_" + s, (-3, 2, -3), (6, 4, 6), soot, 0.1)
        m.box("shin_" + s, (-3, 1, -3), (6, 5, 6), soot)
    hammer = m.bone("hammer", "fore_r", (0, 5, 0), (85, 0, 0))
    m.box(hammer, (-1, -19, -1), (2, 26, 2), WOOD)
    m.box(hammer, (-5, -28, -8), (10, 10, 16), iron, 0, lava(m.random, 1))
    m.box(hammer, (-4, -27, -9), (8, 8, 1), iron, 0, lambda s, x, y, w, h: (rgb("#ff8a2a"), True) if s == "front" and abs(x - w / 2 + .5) + abs(y - h / 2 + .5) < 5 else None)
    for form, plate, trim in ((1, Material("#7a2a14", grain=0.25), "hot"), (2, Material("#4d535e", "metal", 0.2, 0.5), "cold")):
        def paint(side, x, y, w, h, hot=trim == "hot", crack=lava(m.random, 1)):
            if hot:
                edge = min(x, y, w - 1 - x, h - 1 - y)
                heat = y / h + ((x * 7 + y * 3) % 5) * 0.06          # le bas des plaques est encore en fusion
                if crack(side, x, y, w, h):
                    return rgb("#ffb84a"), True
                if heat > 0.95:
                    return rgb("#ff9a32"), True
                if heat > 0.7:
                    return rgb("#d8481a"), True
                return rgb("#a63a1a") if edge == 0 else None
            c = crack(side, x, y, w, h)
            return (rgb("#bfe4ff"), True) if c else rgb("#8f9aa8") if min(x, y) == 0 else None
        k = f"form_{form}_"
        b = m.bone(k + "chest", "body")
        m.box(b, (-7, -13, -4), (14, 9, 8), plate, 0.2, paint)
        m.box(b, (-3, -16, 1), (6, 4, 4), plate, 0, paint)                       # cheminée du dos
        b = m.bone(k + "helm", "head")
        m.box(b, (-5, -10, -5), (10, 4, 10), plate, 0.1, paint)
        m.box(b, (-1, -14, -4), (2, 4, 8), plate, 0, paint)
        for s, d in (("r", -1), ("l", 1)):
            b = m.bone(k + "arm_" + s, "arm_" + s)
            m.box(b, (-4, -4, -4), (8, 6, 8), plate, 0.1, paint)
            b = m.bone(k + "fore_" + s, "fore_" + s)
            m.box(b, (-3, -1, -3), (6, 5, 6), plate, 0.4, paint)
            b = m.bone(k + "leg_" + s, "leg_" + s)
            m.box(b, (-3, 0, -3), (6, 6, 6), plate, -0.1, paint)
    m.save()


def living_anvil():
    """L'enclume vivante : quatre pattes trapues, une gueule de forge sous la table."""
    m = Model("living_anvil", rig="engine", seed=33, size=128)
    iron, dark = Material("#4e4c55", "metal", 0.14, 0.45), Material("#34323a", "metal", 0.14, 0.4)

    def mouth(side, x, y, w, h):
        if side == "front":
            cx = abs(x - w / 2 + 0.5)
            if y in (3, 4) and 5 < cx < 8:
                return rgb("#ffe08a"), True
            if 8 <= y <= 13 and cx < w / 2 - 2:
                return (rgb("#2a1210") if (x // 2) % 2 and y in (8, 9, 12, 13) else rgb("#ff7a22")), (x // 2) % 2 == 0 or y in (10, 11)
        return None
    m.bone("root")
    m.bone("tilt", "root", (0, 24, 0))
    m.box("tilt", (-8, -22, -10), (16, 5, 20), iron, 0.1, lambda s, x, y, w, h: (rgb("#ffb04a"), True) if s == "top" and (x * 11 + y * 5) % 37 == 0 else None)
    m.box("tilt", (-3, -21, -17), (6, 4, 7), iron)
    m.box("tilt", (-2, -20, -20), (4, 2, 3), iron)
    m.box("tilt", (-6, -17, -7), (12, 8, 14), dark, 0, mouth)
    m.box("tilt", (-8, -9, -9), (16, 4, 18), iron, 0, lava(m.random, 0.8))
    for x in (-9, 5):
        for z in (-9, 5):
            m.box("tilt", (x, -5, z), (4, 5, 4), dark, 0, lava(m.random, 0.7))
    m.save()


def ice_cart():
    """Le wagonnet de glace."""
    m = Model("ice_cart", rig="engine", seed=34, size=128)
    ice = Material("#a9d8f5", grain=0.08, edge=0.4)

    def frost(side, x, y, w, h):
        return (rgb("#e8f8ff"), True) if (x * 5 + y * 9) % 23 == 0 or x == y else None
    m.bone("root")
    m.box("root", (-8, 13, -11), (16, 2, 22), WOOD)
    for x, w in ((-9, 2), (7, 2)):
        m.box("root", (x, 7, -11), (w, 7, 22), WOOD, 0, lambda s, x, y, w, h: rgb("#8f8a86") if x % 14 < 2 else None)
    m.box("root", (-7, 7, -12), (14, 7, 2), WOOD)
    m.box("root", (-7, 7, 10), (14, 7, 2), WOOD)
    m.box("root", (-6, 2, -9), (8, 11, 9), ice, 0, frost)
    m.box("root", (-3, 4, 0), (9, 9, 9), ice, 0, frost)
    m.box("root", (1, 1, -8), (5, 8, 6), ice, 0, frost)
    for name, z in (("spin", -7), ("spin_b", 7)):
        m.bone(name, "root", (0, 20, z))
        for x in (-8, 6):
            m.box(name, (x, -4, -4), (2, 8, 8), STEEL, 0, lambda s, x, y, w, h: rgb("#4a4650") if s in ("left", "right") and (abs(x - w / 2 + .5) < 1 or abs(y - h / 2 + .5) < 1) else None)
        m.box(name, (-7, -1, -1), (14, 2, 2), STEEL)
    m.save()


def vein(r, light, deep, density=0.8):
    """Une veine de sève par face."""
    faces = {}

    def paint(face, x, y, w, h):
        if face not in faces:
            path, cx = {}, r.randrange(w)
            if r.random() < density:
                for cy in range(h):
                    path[cx, cy] = rgb(light if r.random() < 0.6 else deep)
                    if r.random() < 0.4:
                        cx = max(0, min(w - 1, cx + r.choice((-1, 1))))
            faces[face] = path
        c = faces[face].get((x, y))
        return (c, True) if c else None
    return paint


BARK, ROOTWOOD, LEAF = Material("#5a4632", "wood", 0.2, 0.2), Material("#6b5238", "wood", 0.2, 0.2), Material("#4f7a34", "cloth", 0.25, 0.2)


def thornling():
    """Épineux : un pantin de racines et de mousse, une fleur fermée pour tête, deux yeux de sève."""
    m = Model("thornling", seed=41)

    def face(side, x, y, w, h):
        if side == "front" and y in (7, 8, 9) and (3 <= x <= 5 or w - 6 <= x <= w - 4):
            return rgb("#d8ff9a" if y == 8 else "#8ce04a"), True
        return None
    humanoid(m, ROOTWOOD, BARK, ROOTWOOD, wide=6, arm=3)
    m.box("head", (-3, -7, -3), (6, 7, 6), BARK, 0.2, face)
    m.box("head", (-4, -9, -4), (8, 3, 8), LEAF)
    m.box("head", (-2, -12, -2), (4, 3, 4), Material("#8a3f9a", "cloth", 0.15, 0.2))
    m.box("body", (-4, -13, -3), (8, 5, 6), LEAF, 0, lambda s, x, y, w, h: BARK.color if (x * 7 + y * 5) % 11 < 3 else None)
    m.bone("skirt_f", "body", (0, -1, -2.4))
    m.box("skirt_f", (-3, 0, 0), (6, 7, 1), LEAF)
    m.bone("cape", "body", (0, -11, 2.4))
    m.box("cape", (-3, 0, 0), (6, 13, 1), LEAF)
    for s in "rl":
        m.box("arm_" + s, (-2, -3, -2), (4, 3, 4), BARK, 0.2)
        m.box("fore_" + s, (-1, 1, -3), (1, 1, 6), Material("#d9cfa8"))
        m.box("shin_" + s, (-2, 2, -2), (4, 4, 4), BARK, 0.2)
    weapons(m, Material("#d9cfa8", grain=0.1, edge=0.4), ROOTWOOD, LEAF)
    crossbow(m, "fore_r")
    m.save()


def root():
    """Racine : une tige épaisse qui se dresse et fouette vers l'avant."""
    m = Model("root", rig="plant", seed=42)
    m.bone("root")
    m.box("root", (-7, 20, -7), (14, 4, 14), BARK)
    parent, y = "root", 21
    for i, (w, h) in enumerate(((9, 8), (8, 8), (6, 8), (5, 7), (3, 7), (2, 6))):
        b = m.bone(f"seg{i}", parent, (0, y, 0))
        m.box(b, (-w // 2, -h, -w // 2), (w, h + 1, w), ROOTWOOD, 0, vein(m.random, "#c8ff8a", "#6fc03a"))
        if i % 2:
            m.box(b, (w // 2, -h // 2, -1), (3, 1, 2), Material("#d9cfa8"))
            m.box(b, (-w // 2 - 4, -h + 1, -1), (3, 1, 2), Material("#d9cfa8"))
        parent, y = b, -h
    m.save()


def seed_pod():
    m = Model("seed_pod", rig="plant", seed=43, size=64)
    m.bone("root")
    m.bone("beat", "root", (0, 24, 0))
    m.box("beat", (-5, -9, -5), (10, 8, 10), Material("#7a2f6a", "leather", 0.2, 0.3), 0, vein(m.random, "#ffb0f0", "#d050b0", 1))
    m.box("beat", (-3, -12, -3), (6, 3, 6), Material("#b04a8a", "leather", 0.2, 0.3), 0, lambda s, x, y, w, h: (rgb("#ffe0a0"), True) if s == "top" and 3 < x < w - 4 and 3 < y < h - 4 else None)
    m.box("beat", (-6, -2, -6), (12, 2, 12), LEAF)
    m.save()


def rootheart():
    """Liriane Aube : un tronc creux aux racines étalées ; dedans, une silhouette de bois clair autour d'un cœur de sève.
    1 : tronc fermé ; 2 : ouvert ; 3 : ouvert et couvert de fleurs noires."""
    m = Model("rootheart", rig="plant", seed=44, size=256)
    pale, hair = Material("#c9b48a", "wood", 0.12, 0.2), Material("#7fae4a", "hair", 0.2, 0.1)
    sap = vein(m.random, "#c8ff8a", "#6fc03a", 0.7)
    m.bone("root")
    m.box("root", (-10, 14, -8), (20, 10, 18), BARK, 0, sap)
    m.box("root", (-10, -12, 2), (20, 26, 8), BARK, 0, sap)                      # le dos du tronc
    m.box("root", (-12, -10, -4), (4, 26, 12), BARK, 0, sap)
    m.box("root", (8, -10, -4), (4, 26, 12), BARK, 0, sap)
    m.box("root", (-11, -18, -5), (22, 7, 15), BARK, 0, sap)
    for x, z, w, d in ((-20, -4, 10, 5), (10, -2, 11, 5), (-6, -20, 5, 12), (4, -17, 5, 9), (-14, 8, 6, 10), (8, 8, 6, 11)):
        m.box("root", (x, 19, z), (w, 5, d), ROOTWOOD)
    # Liriane, prise dans le bois jusqu'à la taille.
    m.box("root", (-4, 2, -3), (8, 12, 5), pale)
    m.box("root", (-3, -8, -4), (6, 7, 6), pale, 0, lambda s, x, y, w, h: rgb("#4a3a22") if s == "front" and y == 7 and x in (2, 3, 8, 9) else rgb("#8a6a4a") if s == "front" and y == 11 and 4 <= x <= 7 else None)
    m.box("root", (-4, -10, -4), (8, 4, 7), hair)
    m.box("root", (-4, -6, 0), (8, 14, 2), hair)
    m.box("root", (-9, 0, -3), (5, 3, 3), pale)
    m.box("root", (4, 0, -3), (5, 3, 3), pale)
    m.bone("beat", "root", (0, 5, -4))
    m.box("beat", (-2, -2, -2), (4, 4, 3), Material("#b8ff8a", glow=True), 0.3)
    # Les battants d'écorce, quand elle est fermée.
    b = m.bone("form_1_door", "root")
    m.box(b, (-8, -11, -6), (9, 25, 4), BARK, 0.1, vein(m.random, "#8ce04a", "#4a8a2a", 1))
    m.box(b, (0, -11, -7), (8, 25, 4), ROOTWOOD, 0.1, vein(m.random, "#8ce04a", "#4a8a2a", 1))
    for form, leaf in ((1, LEAF), (2, LEAF), (3, Material("#3a2444", "cloth", 0.3, 0.3))):
        c = m.bone(f"form_{form}_crown", "root")
        glow = (lambda s, x, y, w, h: (rgb("#e08aff"), True) if (x * 13 + y * 7) % 29 == 0 else None) if form == 3 else lambda s, x, y, w, h: rgb("#8cc05a") if (x * 5 + y * 3) % 13 == 0 else None
        m.box(c, (-15, -24, -9), (30, 7, 22), leaf, 0, glow)
        m.box(c, (-9, -30, -5), (20, 6, 15), leaf, 0, glow)
    for i, (x, y, z, l, s) in enumerate(((-11, -12, 0, 16, -1), (11, -12, 0, 16, 1), (-11, -2, 2, 11, -1), (11, -3, 2, 12, 1))):
        k = m.bone(f"branch_{i}", "root", (x, y, z), (0, 0, 25 * s))
        m.box(k, (-l if s < 0 else 0, -2, -2), (l, 3, 3), ROOTWOOD)
        m.box(k, (-l - 3 if s < 0 else l - 5, -4, -4), (8, 6, 8), LEAF)
    m.save()


PEARL, WEED = Material("#cfe0dc", "metal", 0.1, 0.35), Material("#2f6a5a", "cloth", 0.25, 0.2)


def drowned_singer():
    """Choriste noyé : robe de chœur délavée, col de coquillage, visage de porcelaine sans bouche, algues."""
    m = Model("drowned_singer", seed=51)
    robe, dark = Material("#3f6f86", "cloth", 0.15, 0.15), Material("#27475a", "cloth", 0.15, 0.15)

    def face(side, x, y, w, h):
        if side == "front" and y in (7, 8) and (3 <= x <= 5 or w - 6 <= x <= w - 4):
            return rgb("#bff6ff") if y == 7 else rgb("#4ab8d8"), True
        if side == "front" and y > 8 and (x + y * 3) % 11 == 0:
            return rgb("#7fa8a8")
        return None

    def hem(side, x, y, w, h):
        return PEARL.color if y >= h - 1 else WEED.color if (x * 5 + y * 3) % 17 == 0 else None
    humanoid(m, robe, robe, dark, wide=7, arm=3)
    m.box("head", (-4, -8, -4), (8, 8, 8), PEARL, -0.2, face)
    m.box("head", (-4, -9, -3), (8, 4, 8), WEED, 0.2)
    m.box("head", (-4, -6, 3), (8, 9, 2), WEED)
    m.box("body", (-5, -13, -4), (10, 2, 8), PEARL, 0, lambda s, x, y, w, h: dark.color if x % 3 == 0 else None)
    m.bone("skirt_f", "body", (0, -1, -2.6))
    m.box("skirt_f", (-4, 0, 0), (8, 11, 1), robe, 0, hem)
    m.bone("skirt_b", "body", (0, -1, 1.8))
    m.box("skirt_b", (-4, 0, 0), (8, 11, 1), robe, 0, hem)
    for s in "rl":
        m.box("fore_" + s, (-2, 1, -3), (4, 6, 6), robe, 0.1, hem)
    weapons(m, PEARL, dark, Material("#5ac8e8", "metal"))
    crossbow(m, "fore_r")
    m.save()


def cantor():
    """Sébille Morn : robe de nef en lambeaux qui flotte, masque de nacre à la bouche d'argent, cheveux d'eau, un orgue dans le dos."""
    m = Model("cantor", seed=52, size=256)
    skin, gown, deep = Material("#a9c4c4", "skin", 0.08, 0.05), Material("#1f4a66", "cloth", 0.15, 0.15), Material("#122c42", "cloth", 0.15, 0.15)
    silver, hair = Material("#dfe8ee", "metal", 0.08, 0.4), Material("#3a8fae", "hair", 0.2, 0.1)

    def face(side, x, y, w, h):
        if side == "front":
            if y == 7 and (2 <= x <= 5 or 10 <= x <= 13):
                return rgb("#e8ffff"), True
            if y == 8 and x in (3, 4, 11, 12):
                return rgb("#5ac8e8"), True
            if y in (11, 12, 13) and 5 <= x <= 10:
                return rgb("#1a2430") if y == 12 and 6 <= x <= 9 else silver.color
        return None

    def lace(side, x, y, w, h):
        if y >= h - 2 and (x // 2) % 2:
            return silver.color
        return (rgb("#5ac8e8"), True) if (x * 7 + y * 11) % 53 == 0 else deep.color if (x + y // 3) % 7 == 0 else None
    humanoid(m, gown, gown, silver, wide=7, arm=3)
    m.box("head", (-4, -8, -4), (8, 8, 8), skin, 0, face)
    m.box("head", (-4, -10, -3), (8, 4, 8), hair, 0.3)
    m.box("head", (-6, -10, 0), (12, 2, 2), silver)
    for x in (-5, -2, 1, 4):
        m.box("head", (x, -14 if abs(x) < 3 else -12, 0), (1, 5, 1), silver)
    m.box("body", (-4, -12, -2), (8, 9, 4), gown, 0.4, lambda s, x, y, w, h: silver.color if s == "front" and abs(x - w / 2 + .5) < 1 or y >= h - 1 else None)
    parent, y, z = "head", -6, 4
    for i in range(3):                                             # cheveux qui flottent
        b = m.bone(f"hang{i}", parent, (0, y, z))
        m.box(b, (-4 + i, 0, 0), (8 - 2 * i, 8, 2), hair)
        parent, y, z = b, 8, 0
    for s in "rl":
        m.box("fore_" + s, (-2, 1, -4), (4, 9, 8), gown, 0.1, lace)
    parent, y = "body", 0
    for i, (w, h) in enumerate(((10, 7), (13, 7), (15, 7), (12, 6))):          # la robe, sans pieds
        b = m.bone(f"hang{i + 3}", parent, (0, y, 0))
        m.box(b, (-w // 2, -1, -w // 2 + 1), (w, h + 1, w - 2), gown if i % 2 == 0 else deep, 0, lace)
        parent, y = b, h
    for i, (x, h) in enumerate(((-12, 16), (-9, 21), (-6, 26), (-3, 30), (3, 30), (6, 26), (9, 21), (12, 16))):
        b = m.bone(f"pipe{i}", "body", (x, -4, 6 - abs(x) * 0.25))
        m.box(b, (-1, -h, -1), (3, h, 3), silver, 0, lambda s, px, py, w, hh: (rgb("#8cecff"), True) if s == "front" and hh - 12 <= py <= hh - 9 and 1 <= px <= w - 2 else GOLD.color if py < 2 else None)
    m.save()


def stained_glass():
    """Vitrail : une ogive de plomb et de verre de quatre couleurs, un œil d'eau au milieu."""
    m = Model("stained_glass", rig="plant", seed=53, size=128)
    m.bone("root")
    lead_ = Material("#2a3038", "metal", 0.1, 0.3)
    colors = [rgb(c) for c in ("#e05a6a", "#5ac8e8", "#f0c85a", "#7a6af0", "#6ae0a0")]

    def glass(side, x, y, w, h):
        if side not in ("front", "back") or x < 2 or x >= w - 2 or y < 2 or y >= h - 2:
            return None
        d = ((x - w / 2 + .5) ** 2 + (y - h * 0.36) ** 2) ** 0.5
        if d < 4:
            return rgb("#f4ffff"), True
        if 7 < d < 8.3 or x % 8 == 0 or y % 11 == 0:
            return lead_.color
        return colors[(x // 8 * 3 + y // 11 * 2 + (d < 7)) % 5], True
    m.box("root", (-10, -8, -1), (20, 32, 2), lead_, 0, glass)
    m.box("root", (-7, -13, -1), (14, 5, 2), lead_, 0, glass)
    m.box("root", (-3, -16, -1), (6, 3, 2), lead_)
    m.save()


def drown_bubble():
    """Bulle de noyade : douze arêtes d'eau claire autour du prisonnier, qu'on voit encore."""
    m = Model("drown_bubble", rig="plant", seed=54, size=128)
    m.bone("root")
    m.bone("beat", "root", (0, 8, 0))
    w = Material("#7ae0ff", glow=True)
    for a in (-10, 9):
        for b in (-10, 9):
            m.box("beat", (a, -8, b), (1, 16, 1), w)
            m.box("beat", (-8, a, b), (16, 1, 1), w)
            m.box("beat", (a, b, -8), (1, 1, 16), w)
    m.save()


SKYBACK, SKYBELLY = Material("#5f7fa6", "skin", 0.14, 0.12), Material("#e6eef4", "skin", 0.08, 0.08)


def runes(rng, color, share):
    """Lignes de lumière brisées sur une peau sombre."""
    seeds = [(rng.randrange(9), rng.randrange(5, 11)) for _ in range(12)]

    def paint(side, x, y, w, h):
        k, step = seeds[(x // 9 + y // 9) % 12]
        if (x + k) % 9 == 0 and y % step < step * share or (y + k) % 9 == 0 and x % step < step * share * 0.6:
            return rgb(color), True
        return None
    return paint


def leviathan():
    """Le Léviathan : une baleine-raie au dos bleu d'orage, ventre de nuage, nageoires en deux temps, lignes d'éclair, une ancre et sa chaîne au cou."""
    m = Model("leviathan", rig="wings", seed=61, size=256)
    m.under = 1.5
    lines = runes(m.random, "#bff0ff", 0.55)
    rock, iron = Material("#8d8a86", "stone", 0.2, 0.3), Material("#4a4f58", "metal", 0.12, 0.35)

    def grooves(side, x, y, w, h):
        return rgb("#c2d2de") if x % 6 < 1 else None

    def head(side, x, y, w, h):
        if side in ("left", "right"):
            ex = w - 12 if side == "right" else 11
            d = ((x - ex) ** 2 + (y - 13) ** 2) ** 0.5
            if d < 1.6:
                return rgb("#16202c")
            if d < 3.4:
                return rgb("#fff2b8"), True
            if d < 4.4:
                return rgb("#33485f")
        return lines(side, x, y, w, h) if side == "top" else None
    m.bone("root", "", (0, 14, 0))
    m.box("root", (-12, -8, -18), (24, 9, 32), SKYBACK, 0, lambda s, *a: lines(s, *a) if s in ("top", "left", "right") else None)
    m.box("root", (-11, 1, -17), (22, 5, 30), SKYBELLY, 0, grooves)
    m.box("root", (-10, -7, -36), (20, 9, 18), SKYBACK, 0.2, head)
    m.box("root", (-7, -5, -41), (14, 6, 5), SKYBACK, 0, None)
    m.bone("jaw", "root", (0, 2, -18))
    m.box("jaw", (-9, 0, -21), (18, 4, 22), SKYBELLY, 0, grooves)
    for i, z in enumerate((-10, -2, 6)):                                   # crête de rochers, restes d'une île
        m.box("root", (-3 + i, -11 - i % 2, z), (5, 4, 5), rock, 0, lambda s, x, y, w, h: rgb("#6f9a4a") if s == "top" or y < 2 and s != "bottom" else None)
    m.box("root", (-13, -9, -14), (26, 17, 2), iron, 0.1, lambda s, x, y, w, h: rgb("#7a8290") if (x // 3 + y // 3) % 2 else None)
    m.box("root", (13, -2, -15), (2, 11, 3), iron)
    m.box("root", (13, 7, -19), (2, 3, 11), iron)
    for side, s in (("r", -1), ("l", 1)):
        a = m.bone("fin_" + side, "root", (s * 11, 0, -6), (0, 0, 6 * s))
        m.box(a, (-14 if s < 0 else 0, -1, -7), (14, 3, 17), SKYBACK, 0, lambda f, *k: lines(f, *k) if f == "top" else SKYBELLY.color if f == "bottom" else None)
        b = m.bone("tip_" + side, a, (s * 14, 0, 1))
        m.box(b, (-11 if s < 0 else 0, -1, -6), (11, 2, 12), SKYBACK, 0, lambda f, *k: lines(f, *k) if f == "top" else SKYBELLY.color if f == "bottom" else None)
        m.box(b, (-15 if s < 0 else 11, -1, -1), (4, 1, 8), SKYBELLY)
    parent, z = "root", 14
    for i, (w, h, d) in enumerate(((18, 10, 11), (13, 8, 11), (8, 6, 11), (5, 4, 7))):
        b = m.bone(f"tail{i}", parent, (0, 0 if i else -2, z))
        m.box(b, (-w // 2, -h // 2, -1), (w, h, d + 1), SKYBACK, 0, lambda f, *k: lines(f, *k) if f in ("top", "left", "right") else SKYBELLY.color)
        parent, z = b, d
    m.box(parent, (-17, -1, 4), (15, 2, 9), SKYBACK, 0, lambda f, *k: lines(f, *k) if f == "top" else None)
    m.box(parent, (2, -1, 4), (15, 2, 9), SKYBACK, 0, lambda f, *k: lines(f, *k) if f == "top" else None)
    m.save()


def cloud_ray():
    """Raie de nuage : un losange pâle, deux yeux clairs, une queue fine. Forme 1 : d'orage, avec deux cornes d'éclair."""
    m = Model("cloud_ray", rig="wings", seed=62, size=128)
    m.under = 1.5
    top, under = Material("#b9cbe0", "skin", 0.12, 0.15), Material("#f4f8fc", "skin", 0.06, 0.08)

    def back(side, x, y, w, h):
        if side == "front" and y in (2, 3) and (2 <= x <= 4 or w - 5 <= x <= w - 3):
            return rgb("#ffe9a0"), True
        return under.color if side == "bottom" else rgb("#7fa0c4") if (x * 5 + y * 3) % 17 == 0 else None
    m.bone("root", "", (0, 18, 0))
    m.box("root", (-5, -2, -8), (10, 5, 15), top, 0, back)
    for side, s in (("r", -1), ("l", 1)):
        a = m.bone("fin_" + side, "root", (s * 5, 0, 0))
        m.box(a, (-8 if s < 0 else 0, -1, -5), (8, 2, 11), top, 0, back)
        b = m.bone("tip_" + side, a, (s * 8, 0, 1))
        m.box(b, (-6 if s < 0 else 0, -1, -3), (6, 1, 6), top, 0, back)
        h = m.bone("form_1_horn_" + side, "root", (s * 3, -2, -7), (-35, 0, 14 * s))
        m.box(h, (-1, -7, -1), (2, 7, 2), Material("#ffe27a", glow=True))
        m.box(h, (-1, -11, -2), (1, 4, 1), Material("#ffffff", glow=True))
    parent, z = "root", 7
    for i, w in enumerate((4, 3, 2)):
        b = m.bone(f"tail{i}", parent, (0, 0, z))
        m.box(b, (-w // 2, -1, 0), (w, 2, 7), top)
        parent, z = b, 7
    m.save()


def storm_nest():
    """Le nid de foudre : une couronne de branches noires et de paratonnerres tordus, un œuf de foudre au milieu."""
    m = Model("storm_nest", rig="plant", seed=63, size=256)
    twig, rod = Material("#3a3440", "wood", 0.2, 0.2), Material("#b8794a", "metal", 0.12, 0.35)
    m.bone("root")
    r = m.random
    for k in range(16):
        b = m.bone(f"twig{k}", "root", (0, 18 - k % 3 * 3, 0), (r.randrange(-8, 9), k * 22.5, r.randrange(-6, 7)))
        m.box(b, (-11, -1, 9 - k % 2 * 2), (22, 3, 4), twig if k % 5 else rod)
    m.box("root", (-9, 19, -9), (18, 4, 18), twig)
    m.bone("beat", "root", (0, 15, 0))
    egg = lambda s, x, y, w, h: rgb("#4a6fa0") if (x * 7 + y * 5) % 23 < 2 else None
    m.box("beat", (-5, -8, -5), (10, 12, 10), Material("#dff6ff", glow=True), 0, egg)
    m.box("beat", (-3, -11, -3), (6, 3, 6), Material("#ffffff", glow=True))
    for i in range(6):
        import math
        a = math.radians(i * 60 + 15)
        b = m.bone(f"branch_{i}", "root", (round(12 * math.sin(a), 2), 15, round(12 * math.cos(a), 2)), (0, i * 60 + 15, 0))
        m.box(b, (-1, -15, 0), (2, 16, 2), rod if i % 2 else twig)
        m.box(b, (-1, -20, -3), (2, 6, 2), rod if i % 2 else twig)
        m.box(b, (-1, -22, -3), (1, 2, 1), Material("#bfe8ff", glow=True))
    m.save()


def corvin():
    """Corvin Hale endormi : assis contre un gros coquillage de nuage, manteau de voyage, foulard, sac ; un rêve luit au-dessus de lui.
    Forme 1 : il se réveille, les yeux ouverts et le rêve brisé."""
    m = Model("corvin", rig="plant", seed=64, size=256)
    cloud, coat, dark = Material("#eef3f8", "cloth", 0.08, 0.1), Material("#7a4a34", "cloth", 0.15, 0.15), Material("#3c3440", "cloth", 0.15, 0.15)
    skin, hair, scarf = Material("#c89a78", "skin", 0.08, 0.05), Material("#4a3226", "hair", 0.2, 0.1), Material("#e8b84a", "cloth", 0.15, 0.2)
    m.bone("root")
    for x, y, z, w, h, d in ((-13, 18, -6, 26, 6, 20), (-12, 4, 5, 24, 15, 8), (-15, 10, 0, 7, 10, 11), (8, 10, 0, 7, 10, 11), (-8, -1, 7, 16, 6, 6)):
        m.box("root", (x, y, z), (w, h, d), cloud, 0, lambda s, a, b, c, e: rgb("#c4d4e4") if b > e - 3 else None)
    m.box("root", (-4, 6, 0), (8, 12, 5), coat, 0.2, lambda s, x, y, w, h: rgb("#c9973a") if s == "front" and abs(x - w / 2 + .5) < 1 and y % 5 == 1 else None)
    m.box("root", (-5, 5, -1), (10, 3, 7), scarf)
    m.box("root", (3, 8, -2), (2, 9, 1), scarf)
    for x in (-4, 1):
        m.box("root", (x, 16, -8), (3, 3, 9), dark)
        m.box("root", (x, 15, -11), (3, 4, 3), LEATHER)
    m.box("root", (-7, 8, -3), (3, 8, 4), coat)
    m.box("root", (4, 8, -3), (3, 8, 4), coat)
    m.box("root", (-10, 12, -4), (5, 7, 4), LEATHER, 0, lambda s, x, y, w, h: GOLD.color if s == "front" and y == 4 else None)
    for form in (0, 1):
        def face(side, x, y, w, h, form=form):
            if side == "front" and y in (7, 8) and (2 <= x <= 5 or 10 <= x <= 13):
                if form:
                    return (rgb("#8fe0ff"), True) if x in (3, 4, 11, 12) else rgb("#f4f4f4")
                return rgb("#6a4634") if y == 8 else None
            if side == "front" and y == 12 and 6 <= x <= 9:
                return rgb("#8a5644")
            return None
        b = m.bone(f"form_{form}_head", "root", (0, 5, 2), (18 if form == 0 else -4, 0, 10 if form == 0 else 0))
        m.box(b, (-4, -8, -4), (8, 8, 8), skin, 0, face)
        m.box(b, (-4, -9, -4), (8, 4, 8), hair, 0.3)
        m.box(b, (-4, -6, 2), (8, 6, 3), hair)
    m.bone("beat", "root", (0, -12, 1))
    m.box("beat", (-3, -3, -3), (6, 6, 6), Material("#c8b4ff", glow=True), 0, lambda s, x, y, w, h: rgb("#8a6af0") if (x + y) % 5 == 0 else None)
    for i, (x, y) in enumerate(((-8, -8), (8, -10), (-5, -17), (6, -18))):
        b = m.bone(f"branch_{i}", "root", (x, y, 2))
        m.box(b, (-1, -1, -1), (2, 2, 2), Material("#e4d8ff", glow=True))
    m.save()


def sleep_chain():
    """Chaîne de sommeil : un gros piton, cinq maillons qui ondulent, un cadenas de cristal violet."""
    m = Model("sleep_chain", rig="plant", seed=65, size=128)
    iron = Material("#5a6070", "metal", 0.12, 0.4)
    m.bone("root")
    m.box("root", (-6, 20, -6), (12, 4, 12), iron)
    parent, y = "root", 20
    for i in range(5):
        b = m.bone(f"seg{i}", parent, (0, y, 0), (0, 90 * (i % 2), 0))
        for x in (-4, 2):
            m.box(b, (x, -8, -1), (2, 9, 2), iron)
        m.box(b, (-2, -8, -1), (4, 2, 2), iron)
        m.box(b, (-2, -1, -1), (4, 2, 2), iron)
        parent, y = b, -6
    m.bone("beat", parent, (0, -8, 0))
    m.box("beat", (-5, -6, -3), (10, 9, 6), Material("#a884ff", glow=True), 0, lambda s, x, y, w, h: rgb("#5a34b0") if s in ("front", "back") and 8 <= x <= 11 and 6 <= y <= 12 else None)
    m.box("beat", (-3, -11, -1), (2, 6, 2), iron)
    m.box("beat", (1, -11, -1), (2, 6, 2), iron)
    m.box("beat", (-3, -12, -1), (6, 2, 2), iron)
    m.save()


FROST, BONE = Material("#a8d8f0", "metal", 0.08, 0.4), Material("#cfd6d4", "skin", 0.12, 0.12)


def rime(rng, share=0.3):
    """Givre accroché au bord haut des pavés, en dents inégales."""
    teeth = [rng.random() for _ in range(64)]

    def paint(side, x, y, w, h):
        if side == "top":
            return rgb("#e6f6ff") if teeth[(x * 3 + y) % 64] < 0.7 else None
        return rgb("#dff2ff") if side != "bottom" and y < h * share * teeth[x % 64] * 1.6 else None
    return paint


def frozen_dead():
    """Veillé : un mort calme, linceul bleu-gris noué à la taille, bandeau sur les yeux, pièces de monnaie gelées, givre aux épaules."""
    m = Model("frozen_dead", seed=71)
    shroud, tie = Material("#b9bfae", "cloth", 0.16, 0.15), Material("#6e6a58", "cloth", 0.15, 0.15)

    def face(side, x, y, w, h):
        if side in ("front", "left", "right") and 6 <= y <= 9:
            return (rgb("#a8ecff"), True) if side == "front" and y in (7, 8) and x in (3, 4, w - 5, w - 4) else rgb("#e8eef2")
        if side == "front" and y == 12 and 5 <= x <= w - 6:
            return rgb("#7c8886")
        return None
    humanoid(m, shroud, shroud, tie, wide=7, arm=3)
    m.box("head", (-4, -8, -4), (8, 8, 8), BONE, -0.2, face)
    m.box("head", (-4, -9, -3), (8, 6, 8), shroud, 0.35, rime(m.random))
    m.box("body", (-4, -13, -3), (8, 4, 6), shroud, 0.3, rime(m.random, 0.6))
    m.bone("skirt_f", "body", (0, -1, -2.6))
    m.box("skirt_f", (-3, 0, 0), (6, 11, 1), shroud, 0, lambda s, x, y, w, h: tie.color if y > h - 4 and (x * 3 + y) % 5 else None)
    m.bone("skirt_b", "body", (0, -1, 1.8))
    m.box("skirt_b", (-4, 0, 0), (8, 12, 1), shroud)
    for s in "rl":
        m.box("arm_" + s, (-2, -3, -3), (4, 4, 6), FROST, -0.1, rime(m.random, 0.8))
        m.box("fore_" + s, (-2, 2, -2), (4, 3, 4), tie, 0.1)
    weapons(m, FROST, Material("#3a4452", "wood", 0.15, 0.1), Material("#5a6a80", "metal"))
    crossbow(m, "fore_r")
    m.save()


def gravedigger():
    """Le fossoyeur : dos rond, grand chapeau couvert de neige, lanterne à la ceinture, une pelle plus haute que lui."""
    m = Model("gravedigger", seed=72, size=256)
    coat, dark = Material("#4c4438", "leather", 0.18, 0.15), Material("#2c2a2c", "cloth", 0.15, 0.15)

    def face(side, x, y, w, h):
        if side == "front" and y in (8, 9) and (3 <= x <= 4 or w - 5 <= x <= w - 4):
            return rgb("#ffcf6a"), True
        return rgb("#5a5046") if side == "front" and y > 10 and x % 2 else None
    humanoid(m, coat, coat, dark, wide=10, arm=5)
    m.box("head", (-4, -7, -5), (8, 8, 8), BONE, 0, face)
    m.box("head", (-8, -8, -9), (16, 1, 16), dark, 0.2, rime(m.random, 1))
    m.box("head", (-4, -13, -4), (8, 5, 8), dark, 0.2, rime(m.random, 0.5))
    m.box("body", (-7, -14, -3), (14, 8, 9), coat, 0.2, rime(m.random, 0.3))
    m.box("body", (-6, -4, -3), (12, 2, 6), LEATHER, 0.2)
    m.box("body", (4, -2, -5), (3, 5, 3), Material("#ffcf6a", glow=True), 0, lambda s, x, y, w, h: rgb("#3a3430") if x in (0, w - 1) or y in (0, h - 1) else None)
    m.bone("skirt_b", "body", (0, -1, 2.4))
    m.box("skirt_b", (-6, 0, 0), (12, 11, 1), coat)
    m.bone("skirt_f", "body", (0, -1, -3))
    m.box("skirt_f", (-5, 0, 0), (10, 8, 1), LEATHER)
    b = m.bone("shovel", "fore_r", (0, 5, 0), (85, 0, 0))
    m.box(b, (-1, -24, -1), (2, 34, 2), WOOD)
    m.box(b, (-5, -36, -1), (10, 13, 2), Material("#6a7480", "metal", 0.15, 0.5), 0, lambda s, x, y, w, h: rgb("#4a3a2a") if y < 6 and (x * 5 + y * 3) % 4 else None)
    m.box(b, (-3, 9, -1), (6, 2, 2), WOOD)
    m.save()


def tombless_king():
    """Hector Lys : très grand, maigre, manteau de deuil sans fin, couronne de stalactites, une clé de tombeau en guise de lance, une dalle dans le dos."""
    m = Model("tombless_king", seed=73, size=256)
    robe, lining = Material("#4a4f9a", "cloth", 0.15, 0.2), Material("#a9b6ee", "cloth", 0.12, 0.15)
    slab_, silver = Material("#8a93a0", "stone", 0.22, 0.35), Material("#eef4fa", "metal", 0.08, 0.4)

    def face(side, x, y, w, h):
        if side != "front":
            return None
        if y in (7, 8) and (2 <= x <= 5 or 10 <= x <= 13):
            return (rgb("#bfeaff"), True) if x in (3, 4, 11, 12) else rgb("#3a4452")
        if y == 6 and (2 <= x <= 5 or 10 <= x <= 13):
            return rgb("#8f9a9a")
        if y == 13 and 5 <= x <= 10:
            return rgb("#6d7876")
        return None

    def trim(side, x, y, w, h):
        return silver.color if y >= h - 2 or x in (0, w - 1) or side == "front" and abs(x - w / 2 + .5) < 1 and y % 4 < 2 else None
    humanoid(m, robe, robe, lining, wide=8, arm=4)
    m.box("head", (-4, -8, -4), (8, 8, 8), BONE, 0, face)
    m.box("head", (-4, -4, -5), (8, 7, 2), Material("#dfe8ea", "hair", 0.15, 0.1))
    m.box("head", (-5, -10, -5), (10, 2, 10), silver, 0.1)
    for i, (x, z, h) in enumerate(((-5, -5, 6), (-2, -6, 9), (1, -6, 11), (4, -5, 7), (5, -1, 9), (5, 3, 6), (-6, -1, 8), (-6, 3, 6), (-1, 4, 8))):
        m.box("head", (x, -10 - h, z), (2, h, 2), Material("#bfe6ff", "metal", 0.05, 0.5, glow=True))
    m.box("body", (-7, -14, -4), (14, 5, 8), Material("#dfe8ea", "hair", 0.2, 0.15), 0.2, rime(m.random, 0.5))
    m.box("body", (-5, -9, -3), (10, 6, 1), robe, 0, trim)
    m.box("body", (-7, -20, 4), (14, 22, 3), slab_, 0, lambda s, x, y, w, h: rgb("#39414c") if s == "back" and (4 < y < 7 and 5 < x < w - 6 or y in (12, 16) and 7 < x < w - 8) else rgb("#e6f6ff") if s == "top" else None)
    for s in "rl":
        m.box("fore_" + s, (-3, 1, -3), (6, 6, 7), robe, 0.1, trim)
    m.bone("skirt_f", "body", (0, -1, -3))
    m.box("skirt_f", (-5, 0, 0), (10, 13, 1), robe, 0, trim)
    m.bone("cape", "body", (0, -10, 7))
    m.box("cape", (-8, 0, 0), (16, 22, 1), robe, 0, lambda s, x, y, w, h: rgb("#cfe6f4") if y > h - 5 - (x * 7) % 5 else lining.color if (x * 5 + y * 3) % 37 == 0 else None)
    b = m.bone("key", "fore_r", (0, 5, 0), (85, 0, 0))
    m.box(b, (-1, -34, -1), (2, 44, 2), silver)
    m.box(b, (-1, -34, -8), (2, 3, 7), silver)
    m.box(b, (-1, -28, -7), (2, 3, 6), silver)
    m.box(b, (-1, -22, -5), (2, 2, 4), silver)
    for y, z, h, d in ((10, -4, 2, 8), (16, -4, 2, 8), (12, -4, 4, 2), (12, 2, 4, 2)):
        m.box(b, (-1, y, z), (2, h, d), Material("#a99aff", glow=True) if d == 2 else silver)
    m.save()


def brazier():
    """Brasero : trois pieds de fer, une vasque, du charbon ; forme 1 : allumé."""
    m = Model("brazier", rig="plant", seed=74)
    iron, coal = Material("#3c4048", "metal", 0.15, 0.4), Material("#1e1c20", grain=0.3)
    m.bone("root")
    for i in range(3):
        b = m.bone(f"leg{i}", "root", (0, 14, 0), (0, i * 120, 0))
        k = m.bone(f"leg{i}b", b, (0, 0, 3), (18, 0, 0))
        m.box(k, (-1, -1, -1), (2, 11, 2), iron)
    m.box("root", (-6, 8, -6), (12, 5, 12), iron, 0, lambda s, x, y, w, h: rgb("#6a7480") if y == 2 or s != "top" and x % 6 == 0 else None)
    m.box("root", (-5, 6, -5), (10, 3, 10), coal)
    f = m.bone("form_1_fire", "root")
    m.box(f, (-4, 5, -4), (8, 2, 8), Material("#ff9a3a", glow=True))
    m.bone("beat", f, (0, 6, 0))
    m.box("beat", (-3, -6, -3), (6, 7, 6), Material("#ffc25a", glow=True))
    m.box("beat", (-1, -11, -1), (3, 6, 3), Material("#fff0b0", glow=True))
    m.save()


def tomb():
    """Tombeau debout : une porte entre deux colonnes ; l'emblème sur la porte dit qui est dedans (1 lances, 2 épées, 4 arcs)."""
    m = Model("tomb", rig="plant", seed=75, size=128)
    stone_, door = Material("#6a727c", "stone", 0.2, 0.3), Material("#444c56", "stone", 0.18, 0.3)
    m.bone("root")
    m.box("root", (-9, 0, -4), (18, 24, 9), stone_, 0, rime(m.random, 0.2))
    m.box("root", (-6, 5, -5), (12, 19, 2), door)
    for x in (-11, 8):
        m.box("root", (x, 0, -6), (3, 24, 3), stone_)
    m.box("root", (-12, -4, -7), (24, 4, 13), stone_, 0, rime(m.random, 1))
    m.box("root", (-7, -8, -5), (14, 4, 9), stone_, 0, rime(m.random, 1))
    lit = Material("#a8ecff", glow=True)
    a, b, c = m.bone("form_1_a", "root"), m.bone("form_2_b", "root"), m.bone("form_4_c", "root")
    m.box(a, (-1, 8, -6), (2, 13, 1), lit)
    m.box(a, (-2, 9, -6), (4, 3, 1), lit)
    k = m.bone("form_2_x", b, (0, 14, 0), (0, 0, 40))
    j = m.bone("form_2_y", b, (0, 14, 0), (0, 0, -40))
    m.box(k, (-1, -6, -6), (2, 12, 1), lit)
    m.box(j, (-1, -6, -7), (2, 12, 1), lit)
    for x, y, h in ((-3, 8, 2), (-2, 9, 11), (-3, 19, 2)):
        m.box(c, (x, y, -6), (2, h, 1), lit)
    m.box(c, (-3, 13, -6), (8, 1, 1), lit)
    m.save()


CREAM, SANDY, OCHRE = Material("#efe3c4", "cloth", 0.12, 0.12), Material("#d9b878", grain=0.18), Material("#a8763c", grain=0.18)
AZURE = Material("#2f7f9c", "cloth", 0.12, 0.2)


def eye_paint(iris="#ffb52e", white="#fff6dc", lid=None):
    """Un grand œil peint sur la face avant : blanc, iris, pupille en fente ; ``lid`` : part de paupière fermée en haut."""
    def paint(side, x, y, w, h):
        if side != "front":
            return None
        cx, cy = (w - 1) / 2, (h - 1) / 2
        dx, dy = (x - cx) / (w / 2), (y - cy) / (h / 2)
        if lid is not None and y < h * lid or abs(dy) > 1.02 * (1 - dx * dx) ** .5 if abs(dx) < 1 else True:
            return None
        r = (dx * dx * (w / h) ** 2 + dy * dy) ** .5
        if abs(dx) * w < 1.6 and r < .62:
            return rgb("#1c1210")
        return (rgb(iris), True) if r < .66 else (rgb(white), True)
    return paint


def sand_watcher():
    """Guetteur : manteau de sable et d'azur, turban, visage caché par une plaque de cuivre à un seul œil."""
    m = Model("sand_watcher", seed=81)
    copper = Material("#b9713f", "metal", 0.12, 0.35)
    humanoid(m, CREAM, AZURE, OCHRE, wide=7, arm=3)
    m.box("head", (-4, -8, -4), (8, 8, 8), CREAM)
    m.box("head", (-4, -7, -5), (8, 6, 1), copper, 0, eye_paint())
    m.box("head", (-5, -10, -4), (10, 3, 9), AZURE, 0.1, lambda s, x, y, w, h: GOLD.color if y == h - 1 else None)
    m.box("head", (-3, -12, -3), (6, 2, 6), AZURE)
    m.box("body", (-5, -13, -3), (10, 4, 6), CREAM, 0.2, lambda s, x, y, w, h: AZURE.color if y >= h - 2 and x % 4 < 2 else None)
    m.bone("skirt_f", "body", (0, -1, -2.6))
    m.box("skirt_f", (-3, 0, 0), (6, 11, 1), AZURE, 0, lambda s, x, y, w, h: GOLD.color if x in (1, w - 2) else None)
    m.bone("skirt_b", "body", (0, -1, 1.8))
    m.box("skirt_b", (-4, 0, 0), (8, 11, 1), CREAM)
    for s in "rl":
        m.box("arm_" + s, (-2, -3, -3), (4, 4, 6), copper, -0.1)
        m.box("fore_" + s, (-2, 2, -2), (4, 3, 4), OCHRE, 0.1)
    weapons(m, copper, Material("#6e4a2b", "wood", 0.15, 0.1), GOLD)
    crossbow(m, "fore_r")
    m.save()


def sand_beast():
    """La bête de sable : un lutteur de dune, dos en crête, poings énormes, deux cornes de grès, une gueule de lumière."""
    m = Model("sand_beast", seed=82, size=256)
    flow = lambda s, x, y, w, h: OCHRE.color if (y * 3 + int(2 * __import__("math").sin(x * .7))) % 9 < 2 else None

    def face(side, x, y, w, h):
        if side == "front" and y in (4, 5) and (2 <= x <= 4 or w - 5 <= x <= w - 3):
            return rgb("#fff0b0"), True
        if side == "front" and 9 <= y <= 13 and 2 <= x < w - 2:
            return SANDY.color if (y in (9, 13)) and x % 2 else (rgb("#ff9a3a"), True)
        return flow(side, x, y, w, h)
    humanoid(m, SANDY, SANDY, OCHRE, wide=11, arm=6)
    m.box("head", (-5, -6, -7), (10, 8, 9), SANDY, 0, face)
    for s, x in (("r", -8), ("l", 5)):
        m.box("head", (x, -8, -4), (3, 4, 4), OCHRE)
        m.box("head", (x + (-1 if s == "r" else 1), -14, -5), (3, 6, 3), Material("#efe0ba", grain=0.12))
        m.box("arm_" + s, (-5, -5, -5), (10, 8, 10), SANDY, 0.2, flow)
        m.box("fore_" + s, (-4, 0, -5), (9, 9, 10), OCHRE, 0.2, flow)
        m.box("shin_" + s, (-4, 3, -4), (8, 6, 8), OCHRE, 0.2)
    m.box("body", (-10, -15, -6), (20, 11, 13), SANDY, 0.2, flow)
    m.box("body", (-7, -5, -4), (14, 6, 9), OCHRE, 0.1, flow)
    for i, (y, h) in enumerate(((-19, 6), (-14, 7), (-8, 6))):
        m.box("body", (-2, y, 6), (4, h, 5 - i), Material("#efe0ba", grain=0.12))
    m.save()


def thousand_eyed():
    """Nadir Sol : une haute silhouette voilée sans jambes, une couronne d'yeux en roue derrière la tête ; forme 1 : un seul œil immense."""
    import math
    m = Model("thousand_eyed", rig="plant", seed=83, size=512)
    veil, gold = Material("#f3e7c9", "cloth", 0.12, 0.15), Material("#d9a441", "metal", 0.1, 0.35)
    r = m.random
    spots = [(r.randrange(200), r.randrange(200)) for _ in range(60)]

    def eyes(side, x, y, w, h):
        """Petits yeux brodés, tous ouverts."""
        gx, gy = x % 7, (y + (x // 7) * 4) % 8
        if side in ("top", "bottom") or (x // 7 * 5 + (y + (x // 7) * 4) // 8 * 3) % 4 == 0:
            return None
        if gy == 3 and 1 <= gx <= 5 or gy in (2, 4) and 2 <= gx <= 4:
            return (rgb("#ff9a2e"), True) if gx == 3 else rgb("#fffaf0") if gy == 3 else rgb("#2f7f9c")
        return None
    m.bone("root")
    # La robe : une cloche en quatre étages, qui ne touche pas le sol.
    for y, hh, k in ((12, 8, 9), (4, 8, 8), (-4, 8, 7), (-14, 10, 6)):
        m.box("root", (-k, y, -k + 1), (2 * k, hh, 2 * k - 2), veil, 0, eyes)
        m.box("root", (-k, y + hh - 1, -k + 1), (2 * k, 1, 2 * k - 2), gold, 0.3)
    m.box("root", (-10, -18, -5), (20, 5, 10), veil, 0.2, eyes)
    m.box("root", (-4, -17, -7), (8, 14, 2), Material("#2f7f9c", "cloth", 0.12, 0.2), 0, lambda s, x, y, w, h: gold.color if x in (0, w - 1) or y in (0, h - 1) else None)
    # Quatre bras longs et fins, qui se balancent.
    for i, (x, y, z, a) in enumerate(((-10, -15, 0, 35), (10, -15, 0, -35), (-8, -9, 1, 60), (8, -9, 1, -60))):
        m.bone(f"arm{i}", "root", (x, y, z), (0, 0, a))
        b = m.bone(f"branch_{i}", f"arm{i}", (0, 0, 0))
        m.box(b, (-2, 0, -2), (4, 11, 4), veil)
        m.box(b, (-1, 11, -1), (2, 9, 2), Material("#c98f5a", "skin", 0.1, 0.1))
        m.box(b, (-2, 19, -2), (4, 4, 3), gold, 0, eye_paint())
    # La tête voilée et sa roue d'yeux.
    m.bone("form_0_head", "root", (0, -18, 0))
    m.box("form_0_head", (-5, -11, -5), (10, 11, 10), veil)
    m.box("form_0_head", (-4, -9, -6), (8, 7, 1), gold, 0, eye_paint())
    m.box("form_0_head", (-6, -13, -6), (12, 3, 12), Material("#2f7f9c", "cloth", 0.12, 0.2), 0, lambda s, x, y, w, h: gold.color if y == h - 1 else None)
    m.bone("form_0_wheel", "root", (0, -26, 6))
    for i in range(12):
        b = m.bone(f"form_0_spoke{i}", "form_0_wheel", (0, 0, 0), (0, 0, i * 30))
        m.box(b, (-1, -15, 0), (2, 8, 1), gold)
        m.box(b, (-3, -20, -1), (6, 5, 2), gold, 0, eye_paint("#ffb52e" if i % 2 else "#7ad0ff"))
    # L'œil unique.
    m.bone("form_1_eye", "root", (0, -30, 0))
    m.bone("beat", "form_1_eye", (0, 0, 0))
    m.box("beat", (-12, -9, -6), (24, 18, 12), Material("#fff6dc", "skin", 0.05, 0.1), 0, eye_paint("#ff6a2a"))
    m.box("beat", (-9, -11, -5), (18, 22, 10), Material("#fff6dc", "skin", 0.05, 0.1), -0.2)
    for s, y in ((1, -14), (-1, 10)):
        m.box("form_1_eye", (-13, y, -7), (26, 4, 14), veil, 0, eyes)
        m.box("form_1_eye", (-13, y + (4 if s > 0 else -1), -8), (26, 1, 15), gold)
    for i in range(8):
        b = m.bone(f"form_1_ray{i}", "form_1_eye", (0, 0, 2), (0, 0, i * 45 + 22))
        m.box(b, (-1, -25, 0), (2, 9, 1), Material("#ffd86a", glow=True))
    m.save()


def watch_eye():
    """Un œil qui veille : fermé à moitié (0) ou brillant (1), avec deux petites ailes de paupière."""
    m = Model("watch_eye", rig="plant", seed=84)
    m.bone("root")
    ball = Material("#fff6dc", "skin", 0.05, 0.12)
    m.bone("beat", "root", (0, 17, 0))
    a, b = m.bone("form_0_dim", "beat"), m.bone("form_1_lit", "beat")
    m.box(a, (-6, -6, -6), (12, 12, 12), Material("#c9b98e", "skin", 0.08, 0.12), 0, lambda s, x, y, w, h: rgb("#6e4a2b") if s == "front" and y in (6, 7) and 2 <= x < w - 2 else None)
    m.box(b, (-6, -6, -6), (12, 12, 12), ball, 0, eye_paint("#ff8a1e"))
    for y in (-8, 6):
        m.box("beat", (-7, y, -6), (14, 2, 13), GOLD, 0, lambda s, x, y, w, h: AZURE.color if (x + y) % 5 == 0 else None)
    m.save()


def sun_mirror():
    """Miroir de cuivre poli sur un pied : forme 1, il renvoie la lumière."""
    m = Model("sun_mirror", rig="plant", seed=85)
    copper = Material("#b9713f", "metal", 0.12, 0.35)
    m.bone("root")
    m.box("root", (-5, 21, -5), (10, 3, 10), SANDY)
    m.box("root", (-2, 13, -2), (4, 8, 4), copper)
    glass = lambda s, x, y, w, h: rgb("#dff2f4") if s == "front" and 1 < x < w - 2 and 1 < y < h - 2 and (x + y) % 9 else None
    shine = lambda s, x, y, w, h: (rgb("#fff4c0") if (x + y) % 9 else rgb("#ffffff"), True) if s == "front" and 1 < x < w - 2 and 1 < y < h - 2 else None
    for n, paint in (("form_0_dull", glass), ("form_1_bright", shine)):
        m.bone(n, "root")
        m.box(n, (-7, -3, -1), (14, 16, 2), copper, 0, paint)
        m.box(n, (-5, -5, -1), (10, 2, 2), copper)
    m.box("root", (-9, 2, -1), (2, 7, 3), GOLD)
    m.box("root", (7, 2, -1), (2, 7, 3), GOLD)
    m.save()


def stone_lid():
    """Une paupière de pierre : grande dalle bombée, cils de cuivre au bord."""
    m = Model("stone_lid", rig="plant", seed=86, size=256)
    m.bone("root")
    m.box("root", (-32, -4, -3), (64, 28, 6), SANDY, 0, lambda s, x, y, w, h: OCHRE.color if s in ("front", "back") and (abs(y - 8 - 6 * abs(x - w / 2) / w) < 1 or y == h - 3) else AZURE.color if s in ("front", "back") and y == 3 and x % 6 < 4 else None)
    for x in range(-29, 28, 8):
        m.box("root", (x, -9, -1), (3, 5, 2), Material("#b9713f", "metal", 0.12, 0.35))
    m.save()


def trap_idol():
    """L'idole des pièges : un bloc à quatre faces, un œil sur chacune, un collier de fléchettes."""
    m = Model("trap_idol", rig="plant", seed=87)
    m.bone("root")
    m.box("root", (-8, 20, -8), (16, 4, 16), OCHRE)
    m.box("root", (-6, 2, -6), (12, 18, 12), SANDY, 0, lambda s, x, y, w, h: OCHRE.color if s != "top" and y in (12, 15) else rgb("#2a1c12") if s != "top" and y == 13 and x % 3 == 1 else None)
    m.bone("beat", "root", (0, 6, 0))
    four = eye_paint()
    m.box("beat", (-7, -3, -7), (14, 8, 14), GOLD, 0, lambda s, x, y, w, h: four("front", x, y, w, h) if s in ("front", "back", "left", "right") else None)
    m.box("root", (-7, -1, -7), (14, 3, 14), OCHRE)
    m.box("root", (-4, -4, -4), (8, 3, 8), SANDY)
    m.save()


ROCK, MOSS, IRON = Material("#8a8f86", grain=0.24), Material("#66784a", grain=0.26), Material("#4a4c54", "metal", 0.14, 0.4)
EMBER = Material("#ff9a4a", glow=True)


def weathered(r, moss=0.3, runes_=0.0):
    """Pierre de géant : mousse en haut, coulures, et parfois des runes de braise."""
    top = [r.random() for _ in range(64)]

    def paint(side, x, y, w, h):
        if side == "top" and top[(x * 5 + y * 3) % 64] < moss * 2:
            return MOSS.color
        if side != "bottom" and y < h * moss * top[x % 64]:
            return MOSS.color
        if runes_ and side in ("front", "left", "right") and (x * 7 + (y // 3) * 11) % 31 < 2 and y % 3:
            return EMBER.color, True
        return rgb("#6e736c") if (x * 3 + y * 7 + w) % 29 == 0 else None
    return paint


def chain_guard():
    """Garde-chaîne : cuirasse de fer rouillé, heaume en cadenas, une chaîne en bandoulière."""
    m = Model("chain_guard", seed=91)
    cloth, rust = Material("#5a4a44", "cloth", 0.16, 0.15), Material("#8a5a3c", "metal", 0.16, 0.35)

    def face(side, x, y, w, h):
        if side == "front" and 5 <= y <= 9 and abs(x - w / 2 + .5) < (2 if y < 7 else 1):
            return rgb("#ffb066"), True
        return None
    humanoid(m, cloth, cloth, IRON, wide=8, arm=4)
    m.box("head", (-5, -8, -5), (10, 9, 10), rust, 0, face)
    m.box("head", (-4, -13, -1), (2, 5, 2), IRON)
    m.box("head", (2, -13, -1), (2, 5, 2), IRON)
    m.box("head", (-4, -14, -1), (8, 2, 2), IRON)
    m.box("body", (-5, -13, -3), (10, 9, 6), rust, 0.1)
    for i in range(5):
        m.box("body", (-5 + i * 2, -12 + i * 2, -5), (3, 2, 2), IRON, 0.1)
    for s in "rl":
        m.box("arm_" + s, (-3, -3, -3), (5, 5, 6), rust)
        m.box("fore_" + s, (-2, 2, -2), (4, 3, 4), IRON, 0.2)
    weapons(m, IRON, WOOD, rust)
    crossbow(m, "fore_r")
    m.save()


def jailer():
    """Le geôlier : énorme, tablier de cuir, une cage en guise de tête, un trousseau de clés et une chaîne à boulet."""
    m = Model("jailer", seed=92, size=256)
    hide, rust = Material("#6d5548", "leather", 0.18, 0.15), Material("#8a5a3c", "metal", 0.16, 0.35)
    humanoid(m, hide, hide, IRON, wide=11, arm=5)
    m.box("head", (-3, -7, -3), (6, 6, 6), EMBER)
    for x in (-5, -2, 1, 4):
        for z in (-5, 4):
            m.box("head", (x, -9, z), (1, 10, 1), IRON)
    for z in (-2, 1):
        for x in (-5, 4):
            m.box("head", (x, -9, z), (1, 10, 1), IRON)
    m.box("head", (-6, -11, -6), (12, 2, 12), rust)
    m.box("head", (-6, 0, -6), (12, 2, 12), rust)
    m.box("body", (-9, -15, -5), (18, 9, 10), hide, 0.2)
    m.box("body", (-6, -8, -6), (12, 9, 1), LEATHER)
    m.bone("skirt_f", "body", (0, -1, -5))
    m.box("skirt_f", (-6, 0, 0), (12, 12, 1), LEATHER)
    for i in range(3):
        m.box("body", (5 + i, -3 + i, -7), (1, 6, 2), GOLD)
    for s in "rl":
        m.box("arm_" + s, (-4, -5, -4), (8, 6, 8), rust, 0.1)
        m.box("fore_" + s, (-3, 2, -3), (6, 4, 6), IRON, 0.2)
    b = m.bone("flail", "fore_r", (0, 6, 0), (60, 0, 0))
    for i in range(7):
        m.box(b, (-1, -4 - i * 4, -1 + i % 2), (2, 4, 1 + i % 2), IRON)
    # Le boulet : fer noir, coins rabattus, une pointe sur chaque face. Même centre et même rayon (5) qu'avant : RaidAnimator le pose au sol.
    black, spike = Material("#23252b", "metal", 0.2, 0.55), Material("#565b66", "metal", 0.12, 0.45)
    m.box(b, (-4, -40, -4), (8, 8, 8), black)
    m.box(b, (-5, -39, -3), (10, 6, 6), black)
    m.box(b, (-3, -41, -3), (6, 10, 6), black)
    m.box(b, (-3, -39, -5), (6, 6, 10), black)
    for x, y, z in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
        for at, wide, long in ((4, 3, 2), (6, 1, 2)):               # une embase, puis la pointe
            size = tuple(long if v else wide for v in (x, y, z))
            c = [v * (at + long / 2) for v in (x, y, z)]
            m.box(b, (c[0] - size[0] / 2, c[1] - 36 - size[1] / 2, c[2] - size[2] / 2), size, spike, 0.2 if wide == 1 else 0)
    m.save()


def chained_titan():
    """Brume Oster : tête et épaules d'une géante de pierre moussue, yeux doux, un joug de fer ; forme 1 : le joug brisé, des larmes de lumière."""
    m = Model("chained_titan", rig="plant", seed=93, size=512)
    w8 = weathered(m.random, 0.3)
    m.bone("root")
    m.box("root", (-22, 6, -5), (44, 18, 16), ROCK, 0, weathered(m.random, 0.5, 0.1))
    m.box("root", (-28, 9, -4), (8, 14, 13), ROCK, 0.3, w8)
    m.box("root", (20, 9, -4), (8, 14, 13), ROCK, 0.3, w8)
    m.box("root", (-6, 1, -3), (12, 7, 10), ROCK, 0, w8)

    def face(side, x, y, w, h):
        if side != "front":
            return w8(side, x, y, w, h)
        if y in (9, 10) and (4 <= x <= 7 or w - 8 <= x <= w - 5):
            return EMBER.color, True
        if y == 8 and (3 <= x <= 8 or w - 9 <= x <= w - 4):
            return rgb("#5a5f58")
        if y == 17 and 8 <= x <= w - 9 or y == 16 and x in (7, w - 8):
            return rgb("#4c514b")
        return w8(side, x, y, w, h)
    m.bone("head", "root", (0, 2, 0))
    m.box("head", (-11, -21, -9), (22, 22, 19), ROCK, 0, face)
    m.box("head", (-3, -12, -12), (6, 7, 4), ROCK)
    m.box("head", (-12, -14, -10), (24, 2, 3), ROCK, 0.2, w8)
    # Une chevelure de racines et un petit arbre, poussés pendant qu'elle attendait.
    m.box("head", (-12, -25, -9), (24, 5, 21), MOSS, 0.2)
    for i in range(6):
        b = m.bone(f"branch_{i}", "head", (-12 if i % 2 else 12, -20, -5 + i * 3))
        m.box(b, (-1, 0, -1), (2, 18 + i % 3 * 4, 2), MOSS)
    m.box("head", (4, -36, 0), (2, 12, 2), WOOD)
    m.box("head", (-1, -43, -5), (12, 9, 12), Material("#7f9a4e", grain=0.3))
    y = m.bone("form_0_yoke", "root", (0, 0, 0))
    m.box(y, (-18, 1, -11), (36, 5, 24), IRON, 0, lambda s, x, yy, w, h: rgb("#8a5a3c") if (x + yy) % 9 == 0 else None)
    for x in (-17, 13):
        m.box(y, (x, 6, -12), (4, 14, 3), IRON)
    z = m.bone("form_1_free", "root")
    for x in (-7, 5):
        m.box(z, (x, -12 + 5, -10), (1, 9, 1), Material("#8fe0ff", glow=True))
    m.save()


def titan_hand():
    """Une main de géante, paume au sol, un bracelet de fer ; forme 1 : clouée, le bracelet éclaté."""
    m = Model("titan_hand", rig="plant", seed=94, size=256)
    w8 = weathered(m.random, 0.4)
    m.bone("root")
    m.box("root", (-11, 14, -6), (22, 10, 18), ROCK, 0, weathered(m.random, 0.4, 0.1))
    for i, (x, l) in enumerate(((-11, 11), (-5, 14), (1, 15), (7, 12))):
        b = m.bone(f"finger{i}", "root", (x + 2, 17, -6), (-8, 0, 0))
        m.box(b, (-2, -2, -l), (4, 6, l), ROCK, 0.1, w8)
        k = m.bone(f"tip{i}", b, (0, 1, -l), (30, 0, 0))
        m.box(k, (-2, -2, -6), (4, 5, 7), ROCK, 0, w8)
    t = m.bone("thumb", "root", (-11, 19, 2), (0, 50, 0))
    m.box(t, (-3, -3, -12), (6, 7, 13), ROCK, 0, w8)
    m.box("root", (-8, 11, 11), (16, 12, 14), ROCK, 0, w8)
    # Le poignet et l'avant-bras, qui repartent vers elle.
    arm = m.bone("forearm", "root", (0, 17, 24), (-14, 0, 0))
    m.box(arm, (-7, -5, -2), (14, 12, 24), ROCK, 0, w8)
    m.box(arm, (-9, -7, 20), (18, 15, 26), ROCK, 0, w8)
    m.box(arm, (-6, -9, 24), (12, 3, 18), MOSS)
    b = m.bone("form_0_cuff", "root")
    m.box(b, (-10, 9, 14), (20, 15, 6), IRON)
    m.box(b, (-2, 5, 15), (4, 5, 4), IRON)
    k = m.bone("form_1_pin", "root")
    m.box(k, (-2, -8, 0), (4, 24, 4), GOLD)
    m.box(k, (-4, -11, -2), (8, 4, 8), EMBER)
    m.save()


def body_seal():
    """Un sceau de fer planté dans la pierre : forme 1, il est fêlé et brille."""
    m = Model("body_seal", rig="plant", seed=95)
    m.bone("root")
    m.box("root", (-8, 20, -8), (16, 4, 16), IRON)
    m.box("root", (-3, 0, -3), (6, 20, 6), IRON)
    for n, mat in (("form_0_shut", Material("#7a5a44", "metal", 0.12, 0.3)), ("form_1_open", EMBER)):
        m.bone(n, "root")
        m.box(n, (-6, 2, -5), (12, 10, 2), mat)
        m.box(n, (-6, 2, 3), (12, 10, 2), mat)
    m.bone("beat", "root", (0, 7, 0))
    m.box("beat", (-5, -4, -5), (10, 8, 10), Material("#8a5a3c", "metal", 0.16, 0.35), 0, lambda s, x, y, w, h: EMBER.color if x == y or x == w - 1 - y else None)
    m.save()


def last_chain():
    """Une chaîne tendue, plus haute qu'un homme ; forme 1 : le maillon du milieu manque."""
    m = Model("last_chain", rig="plant", seed=96)
    m.bone("root")
    m.box("root", (-6, 20, -6), (12, 4, 12), ROCK, 0, weathered(m.random, 0.4))
    for i, bone in enumerate(("root", "root", "form_0_whole", "form_0_whole", "root", "root")):
        if bone != "root" and not any(b["name"] == bone for b in m.bones):
            m.bone(bone, "root")
        y = 14 - i * 6
        a, b = ((-4, 4), (1, 1)) if i % 2 == 0 else ((0, 0), (1, 1))
        if i % 2 == 0:
            for x in (-4, 2):
                m.box(bone, (x, y, -1), (2, 7, 2), IRON)
            for yy in (y - 1, y + 6):
                m.box(bone, (-4, yy, -1), (8, 2, 2), IRON)
        else:
            for z in (-4, 2):
                m.box(bone, (-1, y, z), (2, 7, 2), IRON)
            for yy in (y - 1, y + 6):
                m.box(bone, (-1, yy, -4), (2, 2, 8), IRON)
    m.save()


PAPER, INKED = Material("#e8dcb8", "cloth", 0.12, 0.1), Material("#2b2440", "cloth", 0.16, 0.2)


def written(share=0.5):
    """Des lignes d'écriture sur du papier."""
    return lambda s, x, y, w, h: INKED.color if y % 3 == 1 and 0 < x < w - 1 and (x * 5 + y * 3) % 11 < 11 * share + 2 else None


def copyist():
    """Copiste : une robe d'encre, un encrier en guise de tête, des feuilles cousues sur les épaules."""
    m = Model("copyist", seed=101)
    humanoid(m, INKED, INKED, PAPER, wide=7, arm=3)
    m.box("head", (-4, -7, -4), (8, 8, 8), Material("#3c4a6a", "metal", 0.1, 0.5), 0, lambda s, x, y, w, h: (rgb("#ffe6a0"), True) if s == "front" and y == 3 and x in (1, 2, w - 3, w - 2) else None)
    m.box("head", (-3, -9, -3), (6, 2, 6), BRASS if "BRASS" in globals() else GOLD)
    q = m.bone("quill", "head", (1, -9, 0), (0, 0, 18))
    m.box(q, (-1, -12, 0), (3, 12, 1), PAPER)
    m.bone("skirt_f", "body", (0, -1, -3))
    m.box("skirt_f", (-4, 0, 0), (8, 11, 1), PAPER, 0, written())
    for s in "rl":
        m.box("arm_" + s, (-3, -3, -3), (5, 2, 6), PAPER, 0, written())
        m.box("arm_" + s, (-3, -1, -4), (5, 5, 1), PAPER, 0, written())
    weapons(m, IRON, WOOD, GOLD)
    crossbow(m, "fore_r")
    m.save()


def index_swarm():
    """L'index : une tour de tiroirs ouverts d'où s'échappent des fiches."""
    m = Model("index_swarm", rig="plant", seed=102, size=256)
    drawer = Material("#7a5230", grain=0.2)
    m.bone("root")
    m.box("root", (-7, -6, -6), (14, 26, 12), drawer, 0, lambda s, x, y, w, h: rgb("#4a3020") if y % 6 == 5 or x == w // 2 else GOLD.color if s == "front" and y % 6 == 2 and x in (3, w - 4) else None)
    m.box("root", (-8, -8, -7), (16, 2, 14), WOOD)
    m.bone("beat", "root", (0, 4, -6))
    m.box("beat", (-3, -3, -3), (6, 6, 4), Material("#ffd98a", glow=True))
    for i in range(4):
        d = m.bone(f"drawer{i}", "root", (0, 0, 0), (0, i * 90 + 20, 0))
        m.box(d, (-3, -3 + i * 5, -13), (6, 4, 8), drawer)
        m.box(d, (-2, -6 + i * 5, -12), (4, 4, 5), PAPER, 0, written())
    for i in range(10):
        b = m.bone(f"branch_{i}", "root", (0, -4 + i * 2, 0), (0, i * 47, 0))
        m.box(b, (-3, -2, 11 + i % 3 * 3), (6, 4, 1), PAPER, 0, written())
    m.save()


def archivist():
    """Ephraïm Quill : très maigre, une robe de pages, des lunettes rondes, une plume plus grande que lui ; formes 1 et 2 : livres volés, page déchirée."""
    m = Model("archivist", seed=103, size=256)
    skin = Material("#c9b49a", "skin" if False else "cloth", 0.08, 0.1)
    humanoid(m, INKED, PAPER, skin, wide=7, arm=3)

    def face(side, x, y, w, h):
        if side != "front":
            return rgb("#d8d4cc") if y < 4 or side in ("left", "right", "back") and y < 6 else None
        if y in (3, 4) and x in (1, 2, w - 3, w - 2):
            return rgb("#fff0b8"), True
        return rgb("#d8d4cc") if y < 1 else None
    m.box("head", (-4, -8, -4), (8, 9, 8), skin, 0, face)
    for x in (-4, 0):
        m.box("head", (x, -6, -5), (4, 1, 1), GOLD)
        m.box("head", (x, -3, -5), (4, 1, 1), GOLD)
    m.box("head", (-3, 0, -5), (6, 7, 2), Material("#d8d4cc", "cloth", 0.12))
    m.box("head", (-5, -10, -5), (10, 3, 10), INKED)
    m.box("head", (-6, -11, -6), (12, 1, 12), GOLD)
    m.box("body", (-5, -13, -3), (10, 13, 6), INKED)
    m.box("body", (-3, -13, -4), (6, 13, 1), PAPER, 0, written(0.8))
    m.bone("skirt_f", "body", (0, -1, -4))
    m.box("skirt_f", (-6, 0, 0), (12, 13, 1), PAPER, 0, written())
    m.bone("skirt_b", "body", (0, -1, 3))
    m.box("skirt_b", (-6, 0, 0), (12, 13, 1), PAPER, 0, written())
    for s in "rl":
        m.box("arm_" + s, (-3, -3, -3), (5, 5, 6), INKED)
        m.box("fore_" + s, (-3, 0, -3), (6, 5, 6), PAPER, 0, written())
    q = m.bone("pen", "fore_r", (0, 6, 0), (75, 0, 0))
    m.box(q, (-0.5, -8, -0.5), (1, 14, 1), GOLD)
    m.box(q, (-3, -34, 0), (6, 27, 1), PAPER, 0, lambda s, x, y, w, h: rgb("#8a80b0") if x == w // 2 or (x + y) % 6 == 0 else None)
    for n in (1, 2):
        f = m.bone(f"form_{n}_books", "body", (0, -8, 6))
        for i in range(4):
            col = Material(("#7a2f34", "#2f5a7a", "#3c6a3a", "#6a4a86")[i], "leather", 0.14)
            b = m.bone(f"form_{n}_book{i}", f, (0, 0, 0), (0, 0, i * 90 + 45))
            m.box(b, (-3, -18, 0), (7, 9, 3), col, 0, lambda s, x, y, w, h: GOLD.color if s in ("front", "back") and (x in (1, w - 2) or y in (1, h - 2)) else None)
    t = m.bone("form_2_page", "body", (0, -7, -6))
    m.box(t, (-3, -4, 0), (6, 8, 1), Material("#ffd98a", glow=True), 0, written(0.9))
    m.save()


CINDER, CLOTH_RED = Material("#57504c", "metal", 0.22, 0.25), Material("#7a2a24", "cloth", 0.18, 0.15)


def cracked(share=0.08):
    """Des fentes de braise dans la cendre."""
    return lambda s, x, y, w, h: (EMBER.color, True) if (x * 7 + y * 3 + (x * y) % 5) % 23 < 23 * share else None


def _ash(name, seed, scale=0, banner=False, plume=None):
    m = Model(name, seed=seed, size=256)
    humanoid(m, CINDER, CINDER, CINDER, wide=8 + scale, arm=4)
    m.box("head", (-4 - scale // 2, -9, -5), (8 + scale, 10, 10), CINDER, 0.1, lambda s, x, y, w, h: (EMBER.color, True) if s == "front" and y in (4, 5) and 1 < x < w - 2 else None)
    m.box("body", (-5 - scale // 2, -13, -3), (10 + scale, 11, 6), CINDER, 0.1, cracked(0.1))
    for s in "rl":
        m.box("arm_" + s, (-3 - scale // 2, -4, -3), (6 + scale // 2, 5, 6), CINDER, 0.1, cracked(0.06))
    if plume:
        m.box("head", (-1, -14, -4), (2, 6, 10), plume)
    if banner:
        b = m.bone("pole", "body", (0, -6, 4))
        m.box(b, (-1, -30, 0), (2, 34, 2), WOOD)
        m.box(b, (-7, -30, 0), (14, 2, 2), WOOD)
        m.box(b, (-6, -28, 0), (12, 18, 1), CLOTH_RED, 0, lambda s, x, y, w, h: GOLD.color if abs(x - w / 2 + .5) + abs(y - 8) in (4, 4.5, 5) else None)
    return m


def ash_soldier():
    """Soldat de cendre : une armure vide, deux yeux de braise."""
    m = _ash("ash_soldier", 111)
    weapons(m, IRON, WOOD, CINDER)
    crossbow(m, "fore_r")
    m.save()


def banner_bearer():
    """Porte-bannière : le même, une grande bannière rouge dans le dos."""
    m = _ash("banner_bearer", 112, banner=True, plume=CLOTH_RED)
    weapons(m, IRON, WOOD, GOLD)
    m.save()


def ash_lieutenant():
    """Lieutenant : plus large, un cimier rouge."""
    m = _ash("ash_lieutenant", 113, scale=3, plume=CLOTH_RED)
    m.bone("skirt_f", "body", (0, -1, -4))
    m.box("skirt_f", (-5, 0, 0), (10, 11, 1), CLOTH_RED)
    weapons(m, STEEL, WOOD, GOLD)
    m.save()


def war_banner():
    """Bannière plantée dans la cendre."""
    m = Model("war_banner", rig="plant", seed=114)
    m.bone("root")
    m.box("root", (-5, 20, -5), (10, 4, 10), CINDER, 0, cracked(0.2))
    m.box("root", (-1, -14, -1), (2, 36, 2), WOOD)
    m.box("root", (-8, -14, -1), (16, 2, 2), WOOD)
    c = m.bone("seg_cloth", "root", (0, -12, 1))
    m.box(c, (-7, 0, 0), (14, 22, 1), CLOTH_RED, 0, lambda s, x, y, w, h: GOLD.color if abs(x - w / 2 + .5) + abs(y - 9) in (5, 5.5, 6) else None)
    m.save()


def ashen_general():
    """Le Général : armure trop grande pour ce qu'elle contient, cape brûlée, épée de braise ; forme 2 : des lueurs bleues ; forme 3 : le casque fendu, un visage de lumière."""
    m = _ash("ashen_general", 115, scale=2)
    m.bone("cape", "body", (0, -12, 4), (8, 0, 0))
    m.box("cape", (-7, 0, 0), (14, 24, 1), CLOTH_RED, 0, lambda s, x, y, w, h: rgb("#1c1816") if y > h - 3 - (x * 5) % 6 else None)
    m.bone("skirt_f", "body", (0, -1, -4))
    m.box("skirt_f", (-5, 0, 0), (10, 11, 1), CLOTH_RED)
    for x in (-6, 4):
        m.box("head", (x, -14, -2), (2, 8, 3), CINDER, 0, cracked(0.2))
    for s, x in (("r", -6), ("l", -3)):
        m.box("arm_" + s, (x, -7, -4), (9, 5, 8), CINDER, 0, cracked(0.14))
    w = m.bone("sword", "fore_r", (0, 6, 0), (80, 0, 0))
    m.box(w, (-1, -6, -1), (2, 10, 2), LEATHER)
    m.box(w, (-5, -8, -1), (10, 2, 2), GOLD)
    m.box(w, (-2, -36, -0.5), (4, 28, 1), CINDER, 0, lambda s, x, y, w_, h: (EMBER.color, True) if x in (1, 2) else None)
    blue = Material("#bfe8ff", glow=True)
    for n in (2, 3):
        f = m.bone(f"form_{n}_memory", "body", (0, -7, 0))
        for i in range(4):
            b = m.bone(f"form_{n}_glow{i}", f, (0, 0, 0), (0, i * 90 + 45, 0))
            m.box(b, (-1, -3, -10), (2, 6, 1), blue)
    f = m.bone("form_3_face", "head")
    m.box(f, (-2, -7, -6), (4, 7, 1), blue)
    m.save()


def weak_point():
    """Le cristal d'un point faible, le même sur tous les gardiens (WeakPoint.java) : rose, puis doré quand l'attaque peut être coupée. 8 unités de côté, centré."""
    m = Model("weak_point", rig="crystal", size=64, seed=130)
    m.bone("root")

    def facets(edge, middle):
        def paint(side, x, y, w, h):
            d = max(abs(x - (w - 1) / 2) / w, abs(y - (h - 1) / 2) / h) * 2     # 0 au milieu, 1 au bord
            if d > 0.8:
                return rgb(edge), True
            return (rgb("#ffffff") if d < 0.3 else rgb(middle)), True
        return paint
    for form, dark, edge, middle in ((0, "#8a0f4f", "#ff2f9c", "#ff9bd2"), (1, "#9a5a00", "#ffb300", "#ffe680")):
        body = m.bone(f"form_{form}_heart", "root")
        m.box(body, (-3, -3, -3), (6, 6, 6), Material(edge, glow=True), 0, facets(edge, middle))
        for name, turn in (("a", (45, 0, 0)), ("b", (0, 45, 0)), ("c", (0, 0, 45))):
            b = m.bone(f"form_{form}_{name}", body, (0, 0, 0), turn)
            m.box(b, (-2, -2, -2), (4, 4, 4), Material(edge, glow=True), 0.6, facets(dark, edge))
    m.save()


ALL = {f.__name__: f for f in (weak_point, ash_soldier, banner_bearer, ash_lieutenant, war_banner, ashen_general, copyist, index_swarm, archivist, chain_guard, jailer, chained_titan, titan_hand, body_seal, last_chain, sand_watcher, sand_beast, thousand_eyed, watch_eye, sun_mirror, stone_lid, trap_idol, frozen_dead, gravedigger, tombless_king, brazier, tomb, leviathan, cloud_ray, storm_nest, corvin, sleep_chain, drowned_singer, cantor, stained_glass, drown_bubble, thornling, root, seed_pod, rootheart, statue, champion, defender, siegewright, siege_tower, wheel, winch, slag_worker, magma_smith, living_anvil, ice_cart)}
for name in sys.argv[1:] or ALL:
    ALL[name]()
