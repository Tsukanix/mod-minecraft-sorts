"""Les monstres des mondes : même atelier que les raids. Lancer depuis la racine du dépôt : python tools/creatures/modeles.py [nom…]"""
import math
import pathlib
import random
import sys

sys.path.insert(0, str(pathlib.Path(__file__).parent.parent / "raid"))
from atelier import Material, Model, humanoid, rgb

SLAG = Material("#2c2729", "stone", 0.2, 0.35)
SLAG_LIGHT = Material("#4a4143", "stone", 0.2, 0.3)
IRON = Material("#4b4d55", "metal", 0.12, 0.35)
COPPER = Material("#b5673f", "metal", 0.12, 0.35)
LEATHER = Material("#7a4a2c", "leather", 0.14, 0.2)
DARK_LEATHER = Material("#4c2c1c", "leather", 0.14, 0.15)
WOOD = Material("#5a3a24", "wood", 0.16, 0.2)
EMBER = Material("#ff9a2e", "stone", 0.12, 0.1, glow=True)
BRICK = Material("#3a3336", "stone", 0.16, 0.2)
HOT = ("#ff5a14", "#ff9a2e", "#ffd76a")


def cracks(seed, density=0.75, branches=2):
    """Fissures de braise qui serpentent sur chaque face, plus claires au cœur."""
    r, seen = random.Random(seed), {}

    def paint(face, x, y, w, h):
        key = (face, w, h)
        if key not in seen:
            path = {}
            for _ in range(branches if min(w, h) > 8 else 1):
                if r.random() < density:
                    cx, cy, dx = r.randrange(w), 0 if r.random() < 0.6 else r.randrange(h), r.choice((-1, 1))
                    while 0 <= cx < w and cy < h:
                        path[(cx, cy)] = 1 + (r.random() < 0.35)
                        if r.random() < 0.55:
                            cy += 1
                        else:
                            cx += dx
                        if r.random() < 0.12:
                            dx = -dx
            seen[key] = path
        k = seen[key].get((x, y))
        return None if k is None else (rgb(HOT[k]), True)
    return paint


def bricks(seed, glow=0.0):
    """Briques sombres ; ``glow`` : part des joints qui rougeoient."""
    r, hot = random.Random(seed), {}

    def paint(face, x, y, w, h):
        row = y // 6
        if y % 6 == 0 or (x + (row % 2) * 5) % 10 == 0:
            key = (face, row, (x + (row % 2) * 5) // 10, y % 6 == 0)
            if key not in hot:
                hot[key] = r.random() < glow
            return (rgb(HOT[0]), True) if hot[key] else rgb("#1c181a")
        return None
    return paint


def scorion():
    """Un crabe de scorie : la croûte est froide, le dedans ne l'est pas."""
    m = Model("scorion", "crab", 128, 31)
    p = cracks(5)
    m.bone("root")
    m.bone("body", "root", (0, 17, 0))
    m.box("body", (-7, -3, -5), (14, 5, 11), SLAG, 0, p)
    m.box("body", (-8, -2, -3), (16, 3, 7), SLAG_LIGHT, 0, p)
    m.box("body", (-5, -6, -3), (10, 3, 8), SLAG, 0, p)
    m.box("body", (-3, -8, 0), (5, 2, 4), SLAG_LIGHT, 0, p)
    m.box("body", (-2, -8, 1), (3, 1, 2), EMBER, 0.15)       # l'évent du dos
    m.box("body", (3, -8, -1), (2, 3, 2), SLAG)
    m.box("body", (-6, -5, 4), (2, 3, 3), SLAG_LIGHT)
    m.box("body", (-3, -1, -6), (6, 2, 1), EMBER, -0.1)      # la bouche
    for side, s in (("r", -1), ("l", 1)):
        m.bone("eye_" + side, "body", (s * 2.5, -4, -5), (-12, 0, s * 12))
        m.box("eye_" + side, (-0.5, -3, -0.5), (1, 3, 1), SLAG_LIGHT)
        m.box("eye_" + side, (-1, -5, -1), (2, 2, 2), EMBER)
        m.bone("claw_" + side, "body", (s * 7, 0, -4), (0, -s * 12, 0))
        m.box("claw_" + side, (-1.5, -1.5, -5), (3, 3, 6), SLAG_LIGHT, 0, p)
        m.box("claw_" + side, (-3, -4, -12), (6, 4, 8), SLAG, 0, p)
        m.box("claw_" + side, (-3 if s < 0 else 1, -3, -14), (2, 2, 2), SLAG_LIGHT)
        m.bone("jaw_" + side, "claw_" + side, (0, 0, -5), (14, 0, 0))
        m.box("jaw_" + side, (-2.5, 0, -7), (5, 2, 7), SLAG_LIGHT, 0, p)
        for i in range(3):
            m.bone(f"leg_{side}{i}", "body", (s * 6.5, 0, -1 + i * 3), (0, s * (18 - 18 * i), 0))
            m.box(f"leg_{side}{i}", (-6 if s < 0 else 0, -1, -1), (6, 2, 2), SLAG_LIGHT)
            m.box(f"leg_{side}{i}", (-7 if s < 0 else 5, 0, -1), (2, 7, 2), SLAG, -0.1)
    m.save()


def souffleur():
    """Un soufflet de forge vivant : deux planches, le cuir plissé entre elles, et une tuyère pour bouche."""
    m = Model("souffleur", "bellows", 128, 32)

    def stare(face, x, y, w, h):
        if face == "front" and h * 0.16 < y < h * 0.34 and (w * 0.14 < x < w * 0.36 or w * 0.64 < x < w * 0.86):
            inner = w * 0.2 < x < w * 0.3 or w * 0.7 < x < w * 0.8
            return rgb(HOT[2] if inner else HOT[1]), True
        if min(x, y, w - 1 - x, h - 1 - y) < 2:
            return rgb("#b5673f")
        return None

    def rim(face, x, y, w, h):
        return rgb("#b5673f") if min(x, y, w - 1 - x, h - 1 - y) < 2 and face in ("front", "back") else None
    m.bone("root")
    m.bone("body", "root", (0, 13, 0))
    m.box("body", (-7, -9, -8), (14, 16, 2), WOOD, 0, stare)          # la planche de devant, qui regarde
    m.box("body", (-8, -10, -7), (3, 3, 2), COPPER)
    m.box("body", (5, -10, -7), (3, 3, 2), COPPER)
    m.bone("bag", "body", (0, 0, -6))
    for i, (w, h) in enumerate(((13, 14), (11, 12), (13, 14), (11, 12), (13, 14))):
        m.box("bag", (-w / 2, -1 - h / 2, i * 2), (w, h, 2), LEATHER if w == 13 else DARK_LEATHER, 0)
    m.bone("back", "body", (0, 0, 4))
    m.box("back", (-7, -9, 0), (14, 16, 2), WOOD, 0, rim)
    m.box("back", (-1.5, -13, 0), (3, 4, 2), WOOD)
    m.box("back", (-4, -15, 0), (8, 2, 2), COPPER)                    # la poignée
    m.bone("head", "body", (0, 1, -8))
    m.box("head", (-3.5, -3.5, -3), (7, 7, 3), COPPER)
    m.box("head", (-2.5, -2.5, -7), (5, 5, 4), IRON)
    m.box("head", (-3, -3, -9), (6, 6, 2), COPPER)
    m.box("head", (-2, -2, -9), (4, 4, 1), EMBER, 0.05)
    for side, s in (("r", -1), ("l", 1)):
        for i, z in enumerate((-5, 4)):
            m.bone(f"leg_{side}{i}", "root", (s * 5, 19, z))
            m.box(f"leg_{side}{i}", (-1.5, -1, -1.5), (3, 4, 3), IRON)
            m.box(f"leg_{side}{i}", (-2, 3, -2.5), (4, 2, 5), COPPER)
    m.save()


def haut_fourneau():
    """Un haut fourneau qui s'est levé. Forme 0 : la coque en fusion ; 1 : durcie par l'eau ; 2 : cassée, le cœur à nu."""
    m = Model("haut_fourneau", "furnace", 256, 33)

    def mouth(face, x, y, w, h):
        """La gueule : une arche, une grille de fer, et le feu derrière."""
        if face != "front":
            return bricks(9, 0.12)(face, x, y, w, h)
        cx, top = abs(x - w / 2 + 0.5), h * 0.34
        if y > top and cx < w * 0.36 and (y > top + 8 or (cx / (w * 0.36)) ** 2 + ((top + 8 - y) / 8) ** 2 < 1):
            if x % 7 < 2 or y % 9 < 2:
                return rgb("#1a1618")
            k = (y - top) / (h - top)
            return rgb(HOT[2] if k > 0.62 else HOT[1] if k > 0.3 else HOT[0]), True
        if y > top - 4 and cx < w * 0.42 and (y > top + 8 or (cx / (w * 0.42)) ** 2 + ((top + 8 - y) / 12) ** 2 < 1):
            return rgb("#6d5a50")
        if h * 0.1 < y < h * 0.24 and w * 0.18 < cx < w * 0.32 and abs(y - h * 0.17) < 5 - (cx - w * 0.18) * 0.35:
            return rgb(HOT[2]), True                                  # les yeux, au-dessus de la gueule
        return bricks(9, 0.12)(face, x, y, w, h)
    m.bone("root")
    m.bone("body", "root", (0, 6, 0))
    m.box("body", (-11, -26, -9), (22, 27, 18), BRICK, 0, mouth)
    m.box("body", (-12, -28, -10), (24, 3, 20), IRON)
    m.box("body", (-12, -1, -10), (24, 3, 20), IRON)
    m.box("body", (-8, -34, -7), (16, 6, 14), BRICK, 0, bricks(10, 0.1))
    for s in (-1, 1):
        m.box("body", (s * 5 - 2.5, -46, -1), (5, 12, 5), BRICK, 0, bricks(11 + s))
        m.box("body", (s * 5 - 3, -48, -1.5), (6, 2, 6), IRON)
        m.box("body", (s * 5 - 1.5, -48, 0), (3, 1, 3), EMBER, 0.2)
    m.bone("core", "body", (0, -13, -9))
    m.box("core", (-5, -5, -2), (10, 10, 3), EMBER, 0, cracks(12))
    lava, black = Material("#d2480f", "stone", 0.25, 0.3, glow=True), Material("#171517", "stone", 0.25, 0.5)
    for form, name, mat in ((0, "molten", lava), (1, "hard", black)):
        b = m.bone(f"form_{form}_{name}", "body", (0, 0, 0))
        for at, size in (((-13, -24, -8), (2, 20, 16)), ((11, -24, -8), (2, 20, 16)), ((-10, -24, 9), (20, 20, 2)), ((-12, -30, -11), (6, 7, 4)),
                         ((6, -30, -11), (6, 7, 4)), ((-12, -8, -11), (5, 8, 3)), ((7, -8, -11), (5, 8, 3))):
            m.box(b, at, size, mat, 0.3, cracks(20 + form, 0.9, 3) if form == 0 else None)
    for side, s in (("r", -1), ("l", 1)):
        m.bone("arm_" + side, "body", (s * 14, -21, 0))
        m.box("arm_" + side, (-4, -4, -4), (8, 8, 8), IRON)
        m.box("arm_" + side, (-3, 4, -3), (6, 9, 6), BRICK, 0, bricks(14, 0.15))
        m.bone("fore_" + side, "arm_" + side, (0, 13, 0))
        m.box("fore_" + side, (-4, 0, -4), (8, 9, 8), BRICK, 0, bricks(15, 0.25))
        m.box("fore_" + side, (-5, 9, -5), (10, 6, 10), IRON)
        m.box("fore_" + side, (-3, 14, -3), (6, 2, 6), EMBER)
        m.bone("leg_" + side, "root", (s * 6, 8, 0))
        m.box("leg_" + side, (-4, 0, -4), (8, 11, 8), BRICK, 0, bricks(16, 0.1))
        m.box("leg_" + side, (-5, 11, -6), (10, 5, 11), IRON)
    m.save()


# ------------------------------------------------------------------ Liesse : le rouge et l'or d'une fête qui n'a pas fini
FEAST_RED = Material("#a8231f", "cloth", 0.14, 0.15)
FEAST_GOLD = Material("#d9a02c", "metal", 0.12, 0.35)
IVORY = Material("#e9dcc0", "stone", 0.06, 0.3)
PLUM = Material("#4a2340", "cloth", 0.14, 0.12)
SKIN_DRUM = Material("#e6d3a8", "leather", 0.08, 0.15)
HIDE = Material("#5a2a1c", "leather", 0.2, 0.12)
DARK_HIDE = Material("#33180f", "leather", 0.18, 0.12)
HOOF = Material("#1f1a18", "stone", 0.14, 0.3)


def masque(weeps):
    """Le visage peint : deux yeux en amande et une bouche, vers le haut ou vers le bas."""
    def paint(face, x, y, w, h):
        if face != "front":
            return None
        u, v = (x + 0.5) / w * 2 - 1, (y + 0.5) / h
        side = abs(u)
        lid = 0.36 + (side - 0.45) * (0.18 if weeps else -0.18)
        if abs(side - 0.45) < 0.24 and abs(v - lid) < 0.055 * (1 - ((side - 0.45) / 0.24) ** 2) + 0.012:
            return rgb("#ffd76a"), True
        if abs(side - 0.45) < 0.32 and abs(v - lid) < 0.12 * (1 - ((side - 0.45) / 0.34) ** 2) + 0.01:
            return rgb("#1a1014")
        curve = 0.72 + (0.16 * side * side if weeps else 0.1 - 0.2 * side * side)
        if side < 0.6 and abs(v - curve) < 0.075 * (1 - (side / 0.62) ** 2) + 0.01:
            return rgb("#1a1014")
        if weeps and abs(side - 0.45) < 0.05 and 0.44 < v < 0.68:
            return rgb("#4f86c8")                                      # une larme peinte
        if not weeps and (side - 0.66) ** 2 + ((v - 0.6) * 1.1) ** 2 < 0.018:
            return rgb("#c8433a")                                      # les joues
        if min(x, y, w - 1 - x, h - 1 - y) < 1:
            return rgb("#d9a02c")
        return None
    return paint


def stripes(a, b, n=4):
    return lambda face, x, y, w, h: rgb(a if x // n % 2 == 0 else b) if face in ("front", "back", "left", "right") else None


def cabotin():
    """Un masque de théâtre plus grand que son acteur. Forme 0 : il rit, et il ment ; forme 1 : il pleure, et il frappe."""
    m = Model("cabotin", "mask", 128, 51)
    m.bone("root")
    m.bone("body", "root", (0, 14, 0))
    m.box("body", (-3, -5, -2), (6, 7, 4), PLUM, 0, stripes("#a8231f", "#4a2340", 2))
    m.box("body", (-3.5, 1, -2.5), (7, 2, 5), FEAST_GOLD)
    m.bone("head", "body", (0, -5, 0))
    for i, (w, y) in enumerate(((12, -1), (9, -2))):
        m.box("head", (-w / 2, y, -w / 2 + 1), (w, 1, w - 2), IVORY if i else FEAST_RED)   # la collerette
    for form, name, weeps in ((0, "laughs", False), (1, "weeps", True)):
        b = m.bone(f"form_{form}_{name}", "head", (0, -2, -1))
        m.box(b, (-6, -14, -3), (12, 13, 2), IVORY, 0, masque(weeps))
        m.box(b, (-5, -1, -3), (10, 1, 2), IVORY)
        m.box(b, (-5, -13, -1), (10, 11, 3), PLUM)
        m.box(b, (-1, -9, -4), (2, 4, 1), IVORY)
    for s in (-1, 0, 1):
        n = f"horn_{s + 1}"
        m.bone(n, "head", (s * 4.5, -15, 0), (0, 0, s * 38))
        m.box(n, (-1.5, -6 - (s == 0) * 2, -1.5), (3, 7 + (s == 0) * 2, 3), FEAST_RED if s else FEAST_GOLD)
        m.box(n, (-1, -8 - (s == 0) * 2, -1), (2, 2, 2), FEAST_GOLD if s else FEAST_RED)
    for side, s in (("r", -1), ("l", 1)):
        m.bone("arm_" + side, "body", (s * 3.5, -4, 0))
        m.box("arm_" + side, (-1, 0, -1), (2, 8, 2), FEAST_RED if s < 0 else PLUM)
        m.box("arm_" + side, (-1.5, 7, -1.5), (3, 3, 3), IVORY)
        m.bone("leg_" + side, "root", (s * 2, 16, 0))
        m.box("leg_" + side, (-1, 0, -1), (2, 5, 2), PLUM if s < 0 else FEAST_RED)
        m.bone("shin_" + side, "leg_" + side, (0, 4, 0))
        m.box("shin_" + side, (-1, 0, -1), (2, 4, 2), PLUM if s < 0 else FEAST_RED)
        m.box("shin_" + side, (-1.5, 2, -4), (3, 2, 5), FEAST_GOLD)
    m.save()


def porte_fanfare():
    """Un costume de tambour-major sans personne dedans : la caisse, le plumet et les baguettes ont continué."""
    m = Model("porte_fanfare", "drum", 128, 52)

    def void(face, x, y, w, h):
        if face == "front" and h * 0.35 < y < h * 0.8:
            if h * 0.48 < y < h * 0.62 and w * 0.12 < min(x, w - 1 - x) < w * 0.36:
                return rgb("#ffd76a"), True
            return rgb("#120c10")
        return None

    def ropes(face, x, y, w, h):
        if face in ("top", "bottom"):
            return None
        if y < 3 or y > h - 4:
            return rgb("#d9a02c")
        t = (x + y * 0.7) % 9, (x - y * 0.7) % 9
        return rgb("#e9dcc0") if min(t) < 1.1 else None
    m.bone("root")
    m.bone("body", "root", (0, 12, 0))
    m.box("body", (-4.5, -11, -2.5), (9, 11, 5), FEAST_RED)
    m.box("body", (-3, -10, -3), (6, 8, 1), FEAST_GOLD, -0.1, stripes("#d9a02c", "#a8231f", 2))
    m.box("body", (-5, -2, -3), (10, 2, 6), PLUM)
    for s in (-1, 1):
        m.box("body", (s * 6 - 2, -12, -3), (4, 2, 6), FEAST_GOLD)      # les épaulettes
    m.box("body", (-7, -7, -12), (14, 9, 9), FEAST_RED, 0, ropes)       # la caisse
    m.box("body", (-7.5, -8, -12.5), (15, 1, 10), FEAST_GOLD)
    m.box("body", (-6.5, -8.5, -11.5), (13, 1, 8), SKIN_DRUM, 0.1)
    m.bone("head", "body", (0, -11, 0))
    m.box("head", (-3.5, -7, -3.5), (7, 7, 7), PLUM, 0, void)
    m.box("head", (-4, -14, -4), (8, 8, 8), FEAST_RED)
    m.box("head", (-4.5, -8, -5.5), (9, 1, 9), HOOF)
    m.box("head", (-2, -13, -4.6), (4, 4, 1), FEAST_GOLD)
    m.box("head", (-1, -22, -3), (2, 9, 2), IVORY)
    m.box("head", (-1.5, -21, -3.5), (3, 6, 3), IVORY)
    for side, s in (("r", -1), ("l", 1)):
        m.bone("arm_" + side, "body", (s * 6, -10, 0))
        m.box("arm_" + side, (-1.5, -1, -1.5), (3, 9, 3), FEAST_RED)
        m.box("arm_" + side, (-2, 7, -2), (4, 3, 4), IVORY)
        m.box("arm_" + side, (-0.5, 8, -9), (1, 1, 9), WOOD)
        m.box("arm_" + side, (-1, 7.5, -11), (2, 2, 2), IVORY)
        m.bone("leg_" + side, "root", (s * 2.5, 12, 0))
        m.box("leg_" + side, (-2, 0, -2), (4, 6, 4), PLUM, 0, stripes("#4a2340", "#d9a02c", 3))
        m.bone("shin_" + side, "leg_" + side, (0, 6, 0))
        m.box("shin_" + side, (-2, 0, -2), (4, 6, 4), HOOF)
        m.box("shin_" + side, (-2, 4, -3.5), (4, 2, 2), HOOF)
    m.save()


def taureau_finale():
    """Le taureau de la plus grande finale : on l'a couvert de bannières et on n'est jamais venu les lui enlever."""
    m = Model("taureau_finale", "bull", 256, 53)

    def eyes(face, x, y, w, h):
        if face in ("left", "right") and h * 0.24 < y < h * 0.4 and abs(x - (w * 0.7 if face == "left" else w * 0.3)) < w * 0.12:
            return rgb("#ffb03a"), True
        if face == "front" and h * 0.2 < y < h * 0.34 and w * 0.06 < min(x, w - 1 - x) < w * 0.24:
            return rgb("#ffd76a"), True
        return None

    def banner(face, x, y, w, h):
        """Rouge, un galon d'or, et un soleil au milieu."""
        if min(x, w - 1 - x) < 2 or y > h - 4 or y < 2:
            return rgb("#d9a02c")
        d = math.hypot(x - w / 2 + 0.5, y - h * 0.45)
        if d < min(w, h) * 0.2 or d < min(w, h) * 0.36 and int(math.degrees(math.atan2(y - h * 0.45, x - w / 2 + 0.5)) + 360) // 22 % 2 == 0:
            return rgb("#f0c24a")
        return None
    m.bone("root")
    m.bone("body", "root", (0, 0, 4))
    m.box("body", (-10, -12, -18), (20, 19, 18), HIDE)                    # le garrot
    m.box("body", (-8, -9, 0), (16, 15, 17), HIDE)
    m.box("body", (-8, -16, -16), (16, 5, 14), DARK_HIDE)                 # la bosse
    m.box("body", (-11, -13, -11), (22, 3, 6), FEAST_GOLD)                # la sangle
    m.box("body", (-9, -10, 3), (18, 2, 12), FEAST_RED, 0.2, banner)
    for side, s in (("r", -1), ("l", 1)):
        m.bone("cloth_" + side, "body", (s * 10.5, -12, -8))
        m.box("cloth_" + side, (-0.5, 0, -8), (1, 20, 22), FEAST_RED, 0, banner)
        m.bone("flag_" + side, "body", (s * 7, -15, -4), (-14, 0, s * 12))
        m.box("flag_" + side, (-0.5, -26, -0.5), (1, 28, 1), WOOD)
        m.box("flag_" + side, (-1, -28, -1), (2, 2, 2), FEAST_GOLD)
        m.box("flag_" + side, (-0.5, -26, 0.5), (1, 18, 12), FEAST_RED if s < 0 else IVORY, 0, banner)
    m.bone("neck", "body", (0, -4, -17))
    m.box("neck", (-7, -7, -7), (14, 14, 9), DARK_HIDE)
    m.bone("head", "neck", (0, -1, -6))
    m.box("head", (-6, -5, -10), (12, 11, 10), HIDE, 0, eyes)
    m.box("head", (-4.5, 0, -15), (9, 7, 6), DARK_HIDE)
    m.box("head", (-2, 5, -16), (4, 3, 1), FEAST_GOLD)                    # l'anneau
    m.box("head", (-6.5, -6, -9), (13, 3, 6), FEAST_GOLD)
    for s in (-1, 1):
        n = "horn_" + ("r" if s < 0 else "l")
        m.bone(n, "head", (s * 6, -4, -5))
        m.box(n, (-7 if s < 0 else 0, -2, -2), (7, 4, 4), IVORY)
        m.box(n, (-10 if s < 0 else 6, -6, -3), (4, 6, 4), IVORY, -0.2)
        m.box(n, (-9.5 if s < 0 else 6.5, -9, -9), (3, 4, 9), IVORY, -0.3)
        m.box(n, (-9 if s < 0 else 7, -8.5, -13), (2, 3, 4), FEAST_GOLD, -0.1)
    for n, x, z in (("fr", -6, -10), ("fl", 6, -10), ("br", -5, 17), ("bl", 5, 17)):
        m.bone("leg_" + n, "root", (x, 6, z))
        m.box("leg_" + n, (-3.5, -3, -4), (7, 11, 8), HIDE)
        m.box("leg_" + n, (-2.5, 8, -2.5), (5, 7, 5), DARK_HIDE)
        m.box("leg_" + n, (-3, 14, -3.5), (6, 4, 6), HOOF)
        m.box("leg_" + n, (-3, 12, -3), (6, 1, 6), FEAST_GOLD, 0.1)
    m.bone("tail", "body", (0, -7, 17), (14, 0, 0))
    m.box("tail", (-1, 0, -1), (2, 14, 2), DARK_HIDE)
    m.box("tail", (-1.5, 13, -1.5), (3, 6, 3), FEAST_RED)
    m.save()


TUFF = Material("#6d6f66", "stone", 0.18, 0.3)
TUFF_DARK = Material("#4c4e49", "stone", 0.18, 0.25)
STONE = Material("#85868a", "stone", 0.16, 0.35)
OAK = Material("#3f2a1a", "wood", 0.18, 0.3)
MOSS = Material("#5d6f3a", "cloth", 0.25, 0.1)
SLIT = "#bfe0ff"


def masonry(seed, line="#3b3c3a", size=6):
    """Des pierres taillées, en quinconce."""
    r, shade = random.Random(seed), {}

    def paint(face, x, y, w, h):
        row = y // size
        u = x + (row % 2) * size
        if y % size == 0 or u % (size * 2) == 0:
            return rgb(line)
        k = shade.setdefault((face, row, u // (size * 2)), r.random())
        return rgb("#7c7e74") if k > 0.82 else rgb("#5a5c55") if k < 0.14 else None
    return paint


def slit(face, x, y, w, h):
    """Une meurtrière, et une lueur de veilleur derrière."""
    if face != "front":
        return None
    u = abs(x + 0.5 - w / 2)
    if u < 1 and h * 0.25 < y < h * 0.75:
        return rgb(SLIT), True
    if u < 2.2 and h * 0.18 < y < h * 0.82:
        return rgb("#17181a")
    return masonry(3)(face, x, y, w, h)


def marche_mur():
    """Un morceau de rempart plat, avec six pattes de crampons. Il tient encore, c'est tout ce qu'on lui a demandé."""
    m = Model("marche_mur", "clinger", 128, 61)
    m.bone("root")
    m.bone("body", "root", (0, 17, 0))
    m.box("body", (-7, -4, -7), (14, 5, 14), TUFF, 0, masonry(1))
    m.box("body", (-5, -6, -5), (10, 2, 10), STONE, 0, masonry(2))
    for x in (-6, -1, 4):                                                # des créneaux sur le dos
        for z in (-6, 4):
            m.box("body", (x, -8, z), (3, 4, 3), TUFF_DARK)
    m.box("body", (-7.5, -4.5, -2), (4, 1, 6), MOSS)
    m.bone("head", "body", (0, -1, -7))
    m.box("head", (-4, -3, -4), (8, 6, 5), STONE, 0, slit)
    m.bone("jaw", "head", (0, 2, -1))
    m.box("jaw", (-3.5, 0, -3.5), (7, 2, 4), IRON)
    for x in (-3, 0, 2):
        m.box("jaw", (x, -1, -3.5), (1, 1, 1), IRON)
    for i, z in enumerate((-5, 0, 5)):
        for side, s in (("r", -1), ("l", 1)):
            n = f"leg_{side}{i}"
            m.bone(n, "body", (s * 6.5, -1, z), (0, (i - 1) * -22 * s, 0))
            m.box(n, (-7 if s < 0 else 0, -1, -1), (7, 2, 2), TUFF_DARK)
            m.box(n, (-8 if s < 0 else 6, -2, -1.5), (2, 7, 3), STONE)
            m.box(n, (-8 if s < 0 else 7, 5, -0.5), (1, 3, 1), IRON)
    m.save()


def belier_de_tuf():
    """Un bélier de siège qui a pris pattes. Tout son front est un mur ; derrière, il n'y a que de la laine de mousse."""
    m = Model("belier_de_tuf", "ram", 128, 62)

    def wool(face, x, y, w, h):
        return rgb("#6f8344") if (x * 7 + y * 13) % 11 < 2 else None
    m.bone("root")
    m.bone("body", "root", (0, 11, 2))
    m.box("body", (-6, -6, -7), (12, 11, 15), MOSS, 0, wool)
    m.box("body", (-5, -8, -5), (10, 2, 11), MOSS, 0, wool)
    m.box("body", (-7, -4, -5), (14, 7, 11), MOSS, 0, wool)
    m.box("body", (-6.5, -5, -9), (13, 11, 3), TUFF, 0, masonry(4))
    m.bone("head", "body", (0, -2, -8))
    def eyes(face, x, y, w, h):
        if face == "front" and h * 0.62 < y < h * 0.8 and w * 0.12 < min(x, w - 1 - x) < w * 0.3:
            return rgb(SLIT), True
        return masonry(5)(face, x, y, w, h)
    m.box("head", (-6, -7, -5), (12, 8, 5), TUFF, 0, eyes)               # le front : un mur
    m.box("head", (-6.5, -8, -5.5), (13, 2, 6), TUFF_DARK)
    m.bone("snout", "head", (0, 1, -4), (12, 0, 0))
    m.box("snout", (-3.5, -1, -6), (7, 6, 8), STONE)                      # un vrai museau, long et baissé
    m.box("snout", (-2.5, 0, -6.5), (2, 1, 1), TUFF_DARK)
    m.box("snout", (0.5, 0, -6.5), (2, 1, 1), TUFF_DARK)
    m.box("snout", (-1.5, 5, -4), (3, 3, 2), MOSS)
    for side, s in (("r", -1), ("l", 1)):
        h = m.bone("horn_" + side, "head", (s * 6, -5, -2))
        for (a, b, c), (u, v, w), thin in (((0, -3, -2), (3, 4, 5), 0), ((1, -3, 2), (3, 4, 5), 0), ((1, 0, 5), (3, 6, 3), -0.1),
                                           ((1, 5, 0), (3, 3, 6), -0.15), ((2, 3, -4), (3, 3, 5), -0.25), ((2, 0, -5), (2, 4, 2), -0.1)):
            m.box(h, (-a - u if s < 0 else a, b, c), (u, v, w), IRON, thin)   # enroulée sur le côté, comme un vrai bélier
    for n, x, z in (("fr", -4, -4), ("fl", 4, -4), ("br", -4, 7), ("bl", 4, 7)):
        m.bone("leg_" + n, "root", (x, 14, z))
        m.box("leg_" + n, (-2, 0, -2), (4, 6, 4), TUFF_DARK)
        m.box("leg_" + n, (-2.5, 6, -2.5), (5, 4, 5), STONE)
    m.bone("tail", "body", (0, -3, 8), (25, 0, 0))
    m.box("tail", (-1.5, 0, -1), (3, 5, 2), MOSS, 0, wool)
    m.save()


def porte_qui_marche():
    """Une porte de forteresse avec ses deux tours, debout sur ses chaînes. Forme 0 : fermée ; forme 1 : ouverte, et on voit qu'il n'y a rien derrière."""
    m = Model("porte_qui_marche", "gate", 256, 63)

    def planks(face, x, y, w, h):
        if face in ("front", "back"):
            if y % 22 in (4, 5, 6):
                return rgb("#7f828a") if x % 8 == 3 and y % 22 == 5 else rgb("#4b4d55")
            if x % 8 == 0:
                return rgb("#241509")
        return None

    def void(face, x, y, w, h):
        if face != "front":
            return rgb("#101216")
        d = math.hypot((x + 0.5 - w / 2) / w * 1.6, (y + 0.5 - h * 0.5) / h * 1.3)
        if d < 0.2:
            return rgb("#eaf6ff"), True
        if d < 0.34:
            return rgb("#7fb4e6"), True
        return rgb("#1c2a3c") if d < 0.52 else rgb("#101216")
    m.bone("root")
    m.bone("body", "root", (0, 12, 0))
    for side, s in (("r", -1), ("l", 1)):
        t = m.bone("tower_" + side, "body", (s * 21, 0, 0))
        m.box(t, (-7, -46, -7), (14, 50, 14), STONE, 0, masonry(6 if s < 0 else 7, "#54565a", 8))
        m.box(t, (-8, -50, -8), (16, 5, 16), TUFF, 0, masonry(8))
        m.box(t, (-8, -2, -8), (16, 6, 16), TUFF_DARK, 0, masonry(9))
        for x in (-8, -2, 4):
            for z in (-8, 4):
                m.box(t, (x, -55, z), (4, 5, 4), TUFF)
        m.box(t, (-1, -32, -7.5), (2, 9, 1), Material(SLIT, "stone", 0.05, 0, glow=True))
        m.box(t, (-1.5, -18, -7.5), (3, 1, 1), IRON)
    m.box("body", (-15, -46, -5), (30, 12, 10), STONE, 0, masonry(10, "#54565a", 8))
    m.box("body", (-16, -49, -6), (32, 3, 12), TUFF)
    m.box("body", (-14, -34, 3), (28, 38, 1), Material("#101216", "stone", 0.05, 0), 0, void)
    m.bone("leaf_r", "body", (-14, -15, -3))
    m.box("leaf_r", (0, -19, -1), (14, 38, 3), OAK, 0, planks)
    m.box("leaf_r", (11, 0, -3), (2, 4, 2), IRON)
    m.bone("leaf_l", "body", (14, -15, -3))
    m.box("leaf_l", (-14, -19, -1), (14, 38, 3), OAK, 0, planks)
    m.box("leaf_l", (-13, 0, -3), (2, 4, 2), IRON)
    for side, s in (("r", -1), ("l", 1)):
        g = m.bone("leg_" + side, "root", (s * 21, 15, 0))
        m.box(g, (-4, 0, -4), (8, 5, 8), IRON)
        m.box(g, (-6, 4, -8), (12, 5, 15), TUFF_DARK, 0, masonry(11))
    m.save()


def crue():
    """Les fissures de la crue : une peau transparente qui va sur n'importe quel monstre du jeu, en violet et en rouge."""
    from PIL import Image, ImageChops, ImageDraw, ImageFilter
    n, k, r = 256, 4, random.Random(77)
    lines = Image.new("L", (n * k, n * k))
    d = ImageDraw.Draw(lines)

    def crack(x, y, angle, length, width):
        while length > 0 and width > 0.35:
            step = r.uniform(5, 11)
            angle += r.gauss(0, 0.5)
            u, v = x + math.cos(angle) * step, y + math.sin(angle) * step
            for ox in (-n, 0, n):
                for oy in (-n, 0, n):                       # la peau se répète sans couture
                    d.line([(x + ox) * k, (y + oy) * k, (u + ox) * k, (v + oy) * k], fill=255, width=round(width * k))
            if r.random() < 0.3:
                crack(u, v, angle + r.choice((-1, 1)) * r.uniform(0.6, 1.2), length * 0.45, width * 0.7)
            x, y, length, width = u % n, v % n, length - step, width * 0.95
    for i in range(17):
        crack(r.uniform(0, n), r.uniform(0, n), r.uniform(0, 6.28), r.uniform(50, 110), 2.4)
    core = lines.resize((n, n), Image.BOX)
    halo = ImageChops.lighter(core, core.filter(ImageFilter.GaussianBlur(2.2)).point(lambda v: min(255, int(v * 0.9))))
    for name, dark, light in (("violet", (120, 40, 230), (232, 200, 255)), ("red", (235, 14, 14), (255, 96, 72))):
        a, b = Image.new("RGB", (n, n), dark), Image.new("RGB", (n, n), light)
        im = Image.composite(b, a, core.point(lambda v: max(0, v - 90) * 255 // 165)).convert("RGBA")
        im.putalpha(halo)
        im.save(f"src/main/resources/assets/arcanum/textures/entity/flood_{name}.png", optimize=True)
    print("crue")


BARK = Material("#4a3524", "wood", 0.2, 0.25)
BARK_DARK = Material("#33241a", "wood", 0.2, 0.2)
HEARTWOOD = Material("#b98a52", "wood", 0.12, 0.2)
LEAF = Material("#4f7f34", "cloth", 0.28, 0.1)
LEAF_DARK = Material("#35592a", "cloth", 0.25, 0.1)
SAP_GREEN = "#a8f25a"
SAP = Material(SAP_GREEN, "stone", 0.12, 0.1, glow=True)


def foliage(seed):
    """Des feuilles qui se chevauchent, quelques-unes en plein soleil, et des creux d'ombre."""
    r, shade = random.Random(seed), {}

    def paint(face, x, y, w, h):
        k = shade.setdefault((face, (x + (y // 2 % 2)) // 2, y // 2), r.random())
        return rgb("#77a845") if k > 0.84 else rgb("#22391c") if k < 0.2 else None
    return paint


def rough(seed, sap=0.0):
    """Une écorce à longues gerces ; la sève luit au fond de certaines."""
    r, cut = random.Random(seed), {}

    def paint(face, x, y, w, h):
        if face in ("up", "down", "top", "bottom"):
            return None
        k = cut.setdefault((face, x), (r.random(), r.random(), r.random()))
        if k[0] < 0.24 and k[1] * h * 0.5 < y < h * (0.5 + k[2] * 0.5):
            return (rgb(SAP_GREEN), True) if k[0] < sap * 0.24 else rgb("#1d140d")
        return None
    return paint


def grimpe_lierre():
    """Du lierre qui a gardé la forme d'un coin de maison : deux montants, un linteau, et plus rien dedans."""
    m = Model("grimpe_lierre", "ivy", 128, 71)
    m.bone("root")
    m.bone("body", "root", (0, 15, 0))
    m.box("body", (-6, -8, -5), (12, 11, 10), LEAF, 0, foliage(1))
    m.box("body", (-7, -4, -6), (14, 5, 12), LEAF_DARK, 0, foliage(2))
    m.box("body", (-4, -11, -3), (8, 4, 7), LEAF, 0, foliage(3))
    m.box("body", (5, -9, 2), (3, 8, 3), BRICK, 0, masonry(3, "#231d20", 3))   # un reste du mur qu'il tenait
    m.bone("head", "body", (0, -4, -5))
    m.box("head", (-4, -4, -3), (8, 7, 4), LEAF_DARK, 0, foliage(4))
    m.box("head", (-3, -2, -3.4), (2, 2, 1), SAP)
    m.box("head", (1, -2, -3.4), (2, 2, 1), SAP)
    m.box("head", (-5, -5, -3.6), (10, 2, 3), BARK, 0, rough(5))               # le linteau lui fait un sourcil
    for i, (x, z) in enumerate(((-4, -3), (4, -3), (-4, 3), (4, 3))):
        m.bone(f"leg_{i}", "body", (x, 2, z))
        m.box(f"leg_{i}", (-1, 0, -1), (2, 7, 2), BARK, 0, rough(6 + i))
        m.box(f"leg_{i}", (-2, 3, -2), (4, 3, 4), LEAF, 0, foliage(6 + i))
    m.bone("whip_0", "body", (-7, 0, -3))                                      # le bras qui attrape
    m.box("whip_0", (-1.5, -1.5, -7), (3, 3, 8), BARK, 0, rough(11))
    m.box("whip_0", (-2, -2, -4), (4, 4, 3), LEAF, 0, foliage(12))
    m.bone("whip_1", "whip_0", (0, 0, -7))
    m.box("whip_1", (-1, -1, -6), (2, 2, 7), BARK, 0, rough(13))
    m.box("whip_1", (-1.5, -1.5, -4), (3, 3, 2), LEAF, 0, foliage(14))
    m.bone("whip_2", "whip_1", (0, 0, -6))
    m.box("whip_2", (-0.5, -0.5, -5), (1, 1, 6), SAP)
    for x in (-1.5, 0.5):
        m.box("whip_2", (x, -0.5, -6), (1, 1, 3), BARK_DARK)
    m.bone("arm", "body", (7, -1, -2), (-30, 0, -14))
    m.box("arm", (-1, 0, -1), (2, 8, 2), BARK, 0, rough(15))
    m.box("arm", (-1.5, 3, -1.5), (3, 3, 3), LEAF, 0, foliage(16))
    m.save()


def cerf_racine():
    """Un cerf tressé de racines. Ses bois sont deux petits arbres, et ils ont encore des feuilles."""
    m = Model("cerf_racine", "stag", 128, 72)
    m.bone("root")
    m.bone("body", "root", (0, 8, 0))
    m.box("body", (-4, -5, -9), (8, 9, 9), BARK, 0, rough(1, 0.3))
    m.box("body", (-3.5, -4, 0), (7, 7, 9), BARK, 0, rough(2, 0.3))
    m.box("body", (-4.5, -6, -8), (9, 3, 14), MOSS, 0, foliage(3))
    m.box("body", (-2, -1, -9.4), (4, 4, 1), SAP)                              # la sève bat dans le poitrail
    m.bone("neck", "body", (0, -3, -8), (22, 0, 0))
    m.box("neck", (-2.5, -10, -2.5), (5, 12, 5), BARK, 0, rough(4))
    m.box("neck", (-3, -4, -3.5), (6, 5, 3), MOSS, 0, foliage(5))
    m.bone("head", "neck", (0, -9, -1), (-14, 0, 0))
    m.box("head", (-2.5, -4, -4), (5, 5, 6), BARK, 0, rough(6))
    m.box("head", (-1.5, -2, -9), (3, 3, 5), HEARTWOOD)
    m.box("head", (-1, -2.3, -9.3), (2, 1, 1), BARK_DARK)
    for side, s in (("r", -1), ("l", 1)):
        def at(a, w):
            return -a - w if s < 0 else a
        m.box("head", (at(2.1, 1), -3, -3), (1, 1, 2), SAP)
        m.bone("ear_" + side, "head", (s * 2.5, -3, 1), (0, 0, s * 35))
        m.box("ear_" + side, (at(0, 4), -1, -0.5), (4, 2, 1), LEAF_DARK)
        a = m.bone("antler_" + side, "head", (s * 1.5, -4, 0), (0, 0, s * 18))
        for (u, y, z), (w, h, d) in (((0, -9, -1), (2, 9, 2)), ((1, -13, -1), (2, 5, 1)), ((2, -8, -4), (1, 1, 4)), ((2, -11, -5), (1, 4, 1)), ((3, -11, 0), (4, 1, 1)), ((6, -15, 0), (1, 5, 1)), ((1, -6, 1), (1, 1, 4)), ((1, -9, 4), (1, 4, 1))):
            m.box(a, (at(u, w), y, z), (w, h, d), HEARTWOOD)
        for (u, y, z), (w, h, d) in (((0, -16, -2), (4, 3, 3)), ((5, -17, -1), (3, 3, 3)), ((1, -13, -6), (3, 3, 3)), ((0, -11, 3), (3, 3, 3))):
            m.box(a, (at(u, w), y, z), (w, h, d), LEAF, 0, foliage(20 + int(u)))
    for n, x, z in (("fr", -2.5, -6), ("fl", 2.5, -6), ("br", -2.5, 6), ("bl", 2.5, 6)):
        m.bone("leg_" + n, "root", (x, 10, z))
        m.box("leg_" + n, (-1.5, 0, -1.5), (3, 7, 3), BARK, 0, rough(9))
        m.box("leg_" + n, (-1, 6, -1), (2, 7, 2), BARK_DARK)
        m.box("leg_" + n, (-2, 12, -2), (4, 2, 4), HEARTWOOD)
        m.box("leg_" + n, (-1.5, 7, 0.5), (1, 5, 1), LEAF)
    m.bone("tail", "body", (0, -3, 9), (30, 0, 0))
    m.box("tail", (-1.5, 0, -1), (3, 5, 2), LEAF, 0, foliage(12))
    m.save()


def vieille_souche():
    """La souche de l'arbre qui portait la ville. Dans son bois, des marches et une porte d'enfant : on habitait là."""
    m = Model("vieille_souche", "stump", 256, 73)

    def rings(face, x, y, w, h):
        """Le dessus : les cernes, et la sève qui monte encore au milieu."""
        d = math.hypot(x + 0.5 - w / 2, y + 0.5 - h / 2)
        if d < 2.5:
            return rgb(SAP_GREEN), True
        return rgb("#8a6236") if int(d * 1.1) % 3 == 0 else None

    def face_(face, x, y, w, h):
        if face != "front":
            return rough(3, 0.35)(face, x, y, w, h)
        u, v = abs(x + 0.5 - w / 2), y / h
        if 4 < u < 10 and 0.2 + (10 - u) * 0.012 < v < 0.36:
            return (rgb(SAP_GREEN), True) if 5.5 < u < 8.5 and v > 0.26 else rgb("#140d08")
        if u < 9 and abs(v - 0.62 - math.cos(u * 0.35) * 0.04) < 0.05 + (x % 4 < 2) * 0.03:
            return rgb("#140d08")
        return rough(3)(face, x, y, w, h)
    m.bone("root")
    m.bone("body", "root", (0, 8, 0))
    m.box("body", (-15, -28, -14), (30, 34, 28), BARK, 0, face_)
    m.box("body", (-17, -6, -16), (34, 13, 32), BARK_DARK, 0, rough(4, 0.3))
    m.box("body", (-13, -29.5, -12), (26, 2, 24), HEARTWOOD, 0, rings)
    for x, z, h, w in ((-15, -14, 7, 6), (-6, -14, 3, 7), (9, -14, 9, 6), (-15, 7, 11, 7), (0, 9, 5, 8), (9, 6, 13, 6), (-15, -4, 4, 5), (11, -5, 5, 4)):
        m.box("body", (x, -28 - h, z), (w, h + 1, 5), BARK, 0, rough(x * 7 + z))   # le tour, arraché
    m.box("body", (15, -14, -4), (1, 9, 5), HEARTWOOD)                             # la petite porte
    m.box("body", (15.6, -10, -3), (1, 1, 1), FEAST_GOLD)
    for i in range(5):
        m.box("body", (15, -4 + i * 2, -7 - i), (3, 1, 3), HEARTWOOD)
    m.box("body", (-17, -20, 2), (4, 5, 9), MOSS, 0, foliage(5))
    m.box("body", (-10, -30.5, 3), (9, 2, 7), MOSS, 0, foliage(6))
    m.bone("sprout", "body", (4, -29, 2))                                          # la seule branche verte
    m.box("sprout", (-1, -12, -1), (2, 13, 2), BARK)
    m.box("sprout", (-4, -17, -4), (8, 7, 8), LEAF, 0, foliage(7))
    m.box("sprout", (-6, -13, -2), (5, 4, 5), LEAF, 0, foliage(8))
    for side, s in (("r", -1), ("l", 1)):
        def at(a, w):
            return -a - w if s < 0 else a
        a = m.bone("arm_" + side, "body", (s * 15, -18, -4), (-18, 0, s * -16))
        m.box(a, (at(-2, 8), -3, -4), (8, 18, 8), BARK, 0, rough(12, 0.3))
        m.box(a, (at(-3, 10), -4, -5), (10, 6, 10), MOSS, 0, foliage(13))
        c = m.bone("claw_" + side, a, (s * 2, 14, 0), (-14, 0, 0))
        m.box(c, (at(-3, 7), 0, -3), (7, 12, 7), BARK_DARK, 0, rough(14, 0.3))
        for u, z in ((-4, -4), (0, -5), (3, -3), (0, 3)):
            m.box(c, (at(u, 2), 10, z), (2, 8, 2), HEARTWOOD)
    for i in range(6):
        t = i * 60 + 30
        f = m.bone(f"foot_{i}", "root", (round(math.sin(math.radians(t)) * 13, 2), 14, round(math.cos(math.radians(t)) * 13, 2)), (0, t, 0))
        m.box(f, (-4, -2, -3), (8, 9, 9), BARK_DARK, 0, rough(20 + i))
        m.box(f, (-3, 4, 3), (6, 6, 10), BARK, 0, rough(30 + i))
        m.box(f, (-2, 7, 11), (4, 3, 7), BARK)
    m.save()


def racine():
    """Une racine sortie de terre, avec sa poche de sève. C'est là qu'il faut couper."""
    m = Model("racine", "root", 64, 74)
    m.bone("root")
    m.bone("seg_0", "root", (0, 24, 0))
    m.box("seg_0", (-4, -9, -4), (8, 10, 8), BARK_DARK, 0, rough(1, 0.4))
    m.box("seg_0", (-6, -3, -6), (12, 4, 12), Material("#5b432c", "stone", 0.25, 0.1))
    m.bone("sap", "seg_0", (0, -9, 0))
    m.box("sap", (-3.5, -4, -3.5), (7, 5, 7), SAP)
    for x, z in ((-4, -4), (3, -4), (-4, 3), (3, 3)):
        m.box("sap", (x, -5, z), (1, 6, 1), BARK)
    m.bone("seg_1", "sap", (0, -4, 0), (12, 0, 0))
    m.box("seg_1", (-2.5, -8, -2.5), (5, 9, 5), BARK, 0, rough(2, 0.3))
    m.bone("seg_2", "seg_1", (0, -8, 0), (28, 0, 0))
    m.box("seg_2", (-1.5, -7, -1.5), (3, 8, 3), BARK, 0, rough(3))
    m.box("seg_2", (-1, -9, -1), (2, 3, 2), LEAF)
    m.save()


VERDIGRIS = Material("#4f9a86", "metal", 0.16, 0.3)
VERDIGRIS_DARK = Material("#2f6b61", "metal", 0.16, 0.25)
BRONZE = Material("#8f6a3c", "metal", 0.14, 0.35)
TIDE_GREEN = "#7ff5df"
PEARL = Material(TIDE_GREEN, "stone", 0.1, 0.1, glow=True)
SEA = Material("#1f6f86", "cloth", 0.12, 0.1)
SEA_LIGHT = Material("#3aa0ad", "cloth", 0.12, 0.1)
SEA_DEEP = Material("#134a62", "cloth", 0.12, 0.1)
FOAM = Material("#e6f7f3", "cloth", 0.1, 0.1)
OILSKIN = Material("#35505a", "leather", 0.14, 0.25)
OILSKIN_DARK = Material("#22363f", "leather", 0.14, 0.2)
SILVER = Material("#c9d3d8", "metal", 0.1, 0.4)
SHELL = Material("#d9c9ae", "stone", 0.12, 0.25)


def patina(seed, runes=False):
    """Bronze mangé de vert-de-gris : il coule vers le bas ; ``runes`` : la bande gravée luit encore."""
    r, drip = random.Random(seed), {}

    def paint(face, x, y, w, h):
        k = drip.setdefault((face, x // 2), r.random())
        if runes and face not in ("top", "bottom") and h // 2 - 2 <= y < h // 2 + 2:
            if (x * 5 + seed) % 7 in (0, 2) and (x + y) % 3:
                return rgb(TIDE_GREEN), True
            return rgb("#24564e")
        return rgb("#8f6a3c") if y > h * (0.35 + k * 0.9) else rgb("#7cc4ad") if k > 0.86 else None
    return paint


def water(seed, dense=0.5):
    """De l'eau debout : de longues veines claires qui montent, et quelques lueurs de marée au fond."""
    r = random.Random(seed)
    a, b, c = r.uniform(0, 6), r.uniform(0, 6), r.uniform(0.7, 1.3)

    def paint(face, x, y, w, h):
        if face in ("top", "bottom"):
            return None
        v = math.sin(x * 0.42 * c + a + math.sin(y * 0.16 + b) * 1.7) + 0.5 * math.sin(x * 0.17 - y * 0.11 + b)
        if v > 1.32:
            return rgb("#c4f2ea")
        if v > 1.32 - dense * 0.45:
            return rgb("#4fb6bd")
        if v < -1.36:
            return rgb("#35d0c4"), True
        return rgb("#0f3c52") if v < -1.05 else None
    return paint


def froth(seed):
    r, k = random.Random(seed), {}

    def paint(face, x, y, w, h):
        v = k.setdefault((face, x // 2, y // 2), r.random())
        return rgb("#a9dfdc") if v < 0.22 + 0.4 * y / max(1, h) * (face not in ("top", "bottom")) else None
    return paint


def meduse_de_clocher():
    """Une cloche d'église devenue méduse : les cordes des sonneurs lui font des bras, et sa voix pend encore au milieu."""
    m = Model("meduse_de_clocher", "bell", 128, 81)
    m.under = 0.8
    m.bone("root")
    m.bone("bell", "root", (0, -8, 0))
    m.box("bell", (-2, -4, -1), (4, 2, 2), BRONZE)                              # l'anse
    m.box("bell", (-2, -3, -1), (1, 3, 2), BRONZE)
    m.box("bell", (1, -3, -1), (1, 3, 2), BRONZE)
    m.box("bell", (-3, 0, -3), (6, 2, 6), VERDIGRIS, 0, patina(1))
    m.box("bell", (-5, 2, -5), (10, 5, 10), VERDIGRIS, 0, patina(2))
    m.box("bell", (-6, 6, -6), (12, 5, 12), VERDIGRIS, 0, patina(3, True))
    m.box("bell", (-7, 11, -7), (14, 2, 14), VERDIGRIS_DARK, 0, patina(4))
    m.box("bell", (-8, 13, -8), (16, 2, 16), VERDIGRIS, 0, patina(5))
    m.box("bell", (-6, 14.4, -6), (12, 1, 12), Material("#123c40", "stone", 0.1, 0.1))
    for x, y, z, k in ((5.4, 3, -4, 2), (-6.4, 4, 1, 2), (-3, 3, 4.6, 2), (3, 8, 5.4, 3)):   # des coquillages
        m.box("bell", (x, y, z), (k, k, k), SHELL)
    m.bone("clapper", "bell", (0, 13, 0))
    m.box("clapper", (-0.5, 0, -0.5), (1, 6, 1), BRONZE)
    m.box("clapper", (-2, 5, -2), (4, 4, 4), PEARL)
    for i in range(8):
        t = i * 45 + 22.5
        a = math.radians(t)
        rope = i % 2 == 0
        n = m.bone(f"arm_{i}", "bell", (round(math.sin(a) * 6.6, 2), 14, round(-math.cos(a) * 6.6, 2)), (0, -t, 0))
        m.box(n, (-1, 0, -0.5), (2, 8 if rope else 6, 1), SHELL if rope else SEA_LIGHT, 0, None if rope else water(i, 1))
        k = m.bone(f"tip_{i}", n, (0, 8 if rope else 6, 0))
        m.box(k, (-0.5, 0, -0.5), (1, 6 if rope else 8, 1), SHELL if rope else SEA)
        m.box(k, (-1, 5 if rope else 7, -1), (2, 3 if rope else 2, 2), BRONZE if rope else PEARL)
    m.save()


def pecheur_de_voix():
    """Un pêcheur en ciré, sans bouche : une conque lui sert de tête. À sa ceinture, trois bocaux où chantent des voix."""
    m = Model("pecheur_de_voix", "fisher", 128, 82)

    def seams(face, x, y, w, h):
        return rgb("#1b2b33") if y % 14 == 0 or (face == "front" and abs(x - w // 2) < 1) else rgb("#8fb0b0") if y > h - 5 and (x * 3) % 5 < 2 else None

    def spiral(face, x, y, w, h):
        d = math.hypot(x - w / 2, y - h / 2)
        return rgb("#a58462") if int(d + math.atan2(y - h / 2, x - w / 2) * 0.8) % 4 == 0 else None
    m.bone("root")
    m.bone("body", "root", (0, 13, 0), (14, 0, 0))
    m.box("body", (-4, -12, -2.5), (8, 12, 5), OILSKIN, 0, seams)
    m.box("body", (-5, -13, -3), (10, 4, 6), OILSKIN_DARK, 0, seams)
    m.box("body", (-4.5, -2, -3), (9, 2, 6), Material("#6b4a2e", "leather"))
    for side, s in (("r", -1), ("l", 1)):
        m.bone("tail_" + side, "body", (s * 2.2, 0, 1.5))
        m.box("tail_" + side, (-2.3, 0, -1), (5, 7, 2), OILSKIN, 0, seams)
        m.bone("leg_" + side, "root", (s * 2.2, 13, 0))
        m.box("leg_" + side, (-1.5, 0, -1.5), (3, 6, 3), OILSKIN_DARK)
        m.box("leg_" + side, (-2, 5, -2), (4, 6, 4), Material("#2a2320", "leather"), 0, lambda f, x, y, w, h: rgb("#c4d8d4") if h * 0.35 < y < h * 0.45 else None)   # la ligne de sel
        m.box("leg_" + side, (-2, 9, -3), (4, 2, 2), Material("#2a2320", "leather"))
    m.bone("head", "body", (0, -13, -1), (-14, 0, 0))
    m.box("head", (-4, -7, -3), (8, 7, 7), SHELL, 0, spiral)
    m.box("head", (-3, -9, -1), (6, 2, 5), SHELL, 0, spiral)
    m.box("head", (-2, -11, 1), (4, 2, 4), SHELL, 0, spiral)
    m.box("head", (-1, -12, 3), (2, 2, 3), SHELL)
    m.box("head", (-3, -5, -4), (6, 5, 1), Material("#3c2530", "stone", 0.1, 0.1), 0, lambda f, x, y, w, h: (rgb(TIDE_GREEN), True) if f == "front" and 2 <= y < 5 and x in (2, 3, w - 4, w - 3) else None)
    m.box("head", (-3.5, -6, -4.6), (7, 1, 2), SHELL)
    m.box("head", (-4.6, -6, -2), (1, 6, 5), OILSKIN_DARK)                      # le capuchon rabattu
    m.box("head", (3.6, -6, -2), (1, 6, 5), OILSKIN_DARK)
    m.bone("arm_r", "body", (-5.5, -11, 0))
    m.box("arm_r", (-1.5, -1, -1.5), (3, 11, 3), OILSKIN, 0, seams)
    m.box("arm_r", (-1, 9, -1), (2, 2, 2), SHELL)
    m.bone("rod_0", "arm_r", (0, 10, 0), (52, 0, 0))
    m.box("rod_0", (-0.5, -13, -0.5), (1, 17, 1), WOOD)
    m.box("rod_0", (-1.5, 0, -1.5), (3, 2, 3), SILVER)                          # le moulinet
    m.bone("rod_1", "rod_0", (0, -13, 0), (-12, 0, 0))
    m.box("rod_1", (-0.5, -11, -0.5), (1, 11, 1), HEARTWOOD)
    m.bone("rod_2", "rod_1", (0, -11, 0), (-16, 0, 0))
    m.box("rod_2", (-0.5, -8, -0.5), (1, 8, 1), SHELL)
    m.bone("line", "rod_2", (0, -8, 0), (-24, 0, 0))
    m.box("line", (0, 0, 0), (1, 10, 1), PEARL, -0.3)
    m.box("line", (-1, 9, -1), (3, 2, 3), SILVER)                               # l'hameçon : une petite bouche d'argent
    m.box("line", (-1, 12, -1), (3, 1, 3), SILVER)
    m.box("line", (0, 10.6, -0.4), (1, 2, 2), PEARL)
    m.bone("arm_l", "body", (5.5, -11, 0))
    m.box("arm_l", (-1.5, -1, -1.5), (3, 10, 3), OILSKIN, 0, seams)
    m.box("arm_l", (-1, 8, -1), (2, 2, 2), SHELL)
    for i, (x, z, r) in enumerate(((-4.4, -3, 0), (3.6, -3.2, 0), (5, 1, 0))):
        m.bone(f"jar_{i}", "body", (x, -1, z))
        m.box(f"jar_{i}", (-1, 1, -1), (2, 1, 2), WOOD)
        m.box(f"jar_{i}", (-1.5, 2, -1.5), (3, 4, 3), PEARL, 0, lambda f, x, y, w, h: rgb("#2c7d80") if min(x, y, w - 1 - x, h - 1 - y) < 1 else None)
    m.save()


def maree_debout():
    """La mer d'Ondelune, debout. Dedans tournent encore une fenêtre allumée, une cloche et une barque."""
    m = Model("maree_debout", "tide", 320, 83)
    m.bone("root")
    for i in range(6):                                                           # le pied : l'écume qui tourne autour d'elle
        t = i * 60
        f = m.bone(f"surf_{i}", "root", (round(math.sin(math.radians(t)) * 15, 2), 24, round(math.cos(math.radians(t)) * 13, 2)), (0, t, 0))
        m.box(f, (-10, -5, -5), (20, 5, 11), SEA_LIGHT, 0, water(40 + i, 1))
        m.box(f, (-8, -7, -2), (15, 3, 6), FOAM, 0, froth(i))
    m.bone("swell_0", "root", (0, 24, 5))
    m.box("swell_0", (-20, -16, -11), (40, 16, 20), SEA_DEEP, 0, water(1))
    m.box("swell_0", (-17, -10, -15), (34, 10, 6), SEA, 0, water(7))
    m.bone("swell_1", "swell_0", (0, -15, 2))
    m.box("swell_1", (-19, -16, -9), (38, 17, 14), SEA, 0, water(2))
    m.bone("lost", "swell_1", (0, -4, -8))                                       # ce qu'elle a gardé
    m.box("lost", (-13, -7, -3), (7, 10, 3), Material("#5d6f66", "stone"), 0, lambda f, x, y, w, h: (rgb("#ffd98a"), True) if f == "front" and 3 < x < w - 4 and 3 < y < h - 4 and x % 5 and (y - 3) % 6 else None)
    m.box("lost", (6, -4, -4), (6, 5, 5), BRONZE, 0, patina(6))
    m.box("lost", (5, 1, -4.5), (8, 1, 6), BRONZE)
    m.box("lost", (8, -6, -2), (2, 2, 2), BRONZE)
    m.bone("swell_2", "swell_1", (0, -15, 2), (6, 0, 0))
    m.box("swell_2", (-18, -15, -7), (36, 16, 10), SEA, 0, water(4, 0.8))
    for x in (-10, 4):                                                           # deux creux où luit la marée
        m.box("swell_2", (x, -7, -8), (6, 3, 2), Material("#06222e", "stone", 0.05, 0.05), 0, lambda f, x, y, w, h: (rgb(TIDE_GREEN), True) if f == "front" and 1 < y < h - 1 and 2 < x < w - 2 else None)
    m.bone("swell_3", "swell_2", (0, -14, 0), (30, 0, 0))
    m.box("swell_3", (-17, -10, -9), (34, 11, 11), SEA_LIGHT, 0, water(5, 1))
    m.box("swell_3", (-18, -11, -18), (36, 5, 13), SEA_LIGHT, 0, water(6, 1))
    for i in range(5):                                                           # la crête, en griffes d'écume
        f = m.bone(f"foam_{i}", "swell_3", (-14.4 + i * 7.2, -9 - (2 - abs(i - 2)) * 0.7, -17), (34, (2 - i) * 5, 0))
        m.box(f, (-4, -3, -6), (8, 6, 8), FOAM, 0, froth(20 + i))
        m.box(f, (-3, 0, -9), (6, 6, 5), FOAM, 0, froth(30 + i))
        m.box(f, (-2, 5, -10), (2, 5, 3), FOAM, 0, froth(35 + i))
        m.box(f, (1, 4, -9), (2, 3, 2), SEA_LIGHT)
    m.box("swell_3", (-3, -15, -9), (15, 4, 6), WOOD, 0, lambda f, x, y, w, h: rgb("#8fb0a0") if y % 5 == 0 else None)   # la barque, tout en haut
    m.box("swell_3", (-6, -16, -8), (4, 3, 4), WOOD)
    m.box("swell_3", (4, -29, -6), (1, 14, 1), HEARTWOOD)
    m.box("swell_3", (5, -28, -6), (6, 8, 1), Material("#b8c9bd", "cloth", 0.15, 0.1))
    for side, s in (("r", -1), ("l", 1)):                                        # les bords de la vague, qui se referment
        def at(a, w):
            return -a - w if s < 0 else a
        a = m.bone("arm_" + side, "swell_1", (s * 18, -2, 0), (0, s * 28, 0))
        m.box(a, (at(-2, 11), -13, -8), (11, 27, 10), SEA_DEEP, 0, water(8, 0.8))
        m.box(a, (at(-1, 9), -18, -9), (9, 6, 9), FOAM, 0, froth(60))
        h = m.bone("hand_" + side, a, (s * 7, 2, -4), (0, s * 34, 0))
        m.box(h, (at(-2, 8), -9, -9), (8, 21, 9), SEA_LIGHT, 0, water(9, 1))
        m.box(h, (at(-3, 9), -12, -10), (9, 4, 9), FOAM, 0, froth(61))
    for bone, spikes in (("swell_0", ((-20, -14, -13, 6, 14, 6), (13, -17, -14, 7, 17, 7), (-6, -9, -15, 9, 9, 5), (-20, -10, 6, 7, 10, 7), (12, -12, 7, 8, 12, 7))),
                         ("swell_1", ((-19, -14, -8, 6, 15, 7), (14, -12, -9, 5, 13, 7), (-4, -5, -12, 8, 6, 4), (-10, -15, 8, 9, 14, 5))),
                         ("swell_2", ((-16, -11, -7, 4, 12, 7), (12, -13, -6, 5, 13, 6), (-3, -13, -11, 6, 4, 4))),
                         ("swell_3", ((-10, 3, -12, 3, 10, 3), (-4, 3, -13, 3, 14, 3), (2, 3, -12, 3, 9, 3), (8, 3, -12, 3, 12, 3)))):
        ice = m.bone("form_2_" + bone, bone)                                     # gelée : la glace la prend
        at, size = {"swell_0": ((-20, -16, -11), (40, 15, 20)), "swell_1": ((-19, -16, -9), (38, 17, 14)), "swell_2": ((-18, -15, -7), (36, 16, 10)), "swell_3": ((-18, -11, -18), (36, 5, 20))}[bone]
        m.box(ice, at, size, ICE, 0.35, frost(len(spikes)))
        for x, y, z, w, h, d in spikes:
            m.box(ice, (x, y, z), (w, h, d), ICE, 0.05, frost(x + y))
    m.save()


ICE = Material("#a9dcf2", "stone", 0.08, 0.5)


def frost(seed):
    """De la glace claire, fendue en grands éclats, où l'on devine encore l'eau."""
    r = random.Random(seed * 13 + 5)
    lines = [(r.uniform(0, 80), r.uniform(-1.6, 1.6)) for _ in range(9)]

    def paint(face, x, y, w, h):
        for u, k in lines:
            d = abs(x - u % (w + 1) - (y - h / 2) * k) / math.hypot(1, k)
            if d < 0.6:
                return rgb("#f4fdff")
            if d < 1.5:
                return rgb("#5fa6d2")
        return rgb("#7dc3e2") if (x // 3 + y // 5 + seed) % 7 == 0 else None
    return paint


# ---------------------------------------------------------------- Hautes-Brises

SAIL = Material("#eef0ea", "cloth", 0.12, 0.2)
SAIL_BLUE = Material("#7fb4d8", "cloth", 0.14, 0.2)
SPAR = Material("#b98a55", "wood", 0.16, 0.3)
ROPE = Material("#cdb58a", "cloth", 0.2, 0.2)
WEATHERED = Material("#5f8f7e", "metal", 0.14, 0.35)
SLATE = Material("#33465e", "cloth", 0.16, 0.2)
SLATE_LIGHT = Material("#56708c", "cloth", 0.16, 0.2)
STEEL = Material("#c3ccd4", "metal", 0.1, 0.45)
STORM = Material("#39455a", "cloth", 0.16, 0.25)
STORM_DARK = Material("#232c3d", "cloth", 0.16, 0.25)
STORM_PALE = Material("#a9b8c9", "cloth", 0.14, 0.2)
HORN = Material("#d9a441", "stone", 0.12, 0.35)
VOLT = Material("#8fdcff", "stone", 0.08, 0.1, glow=True)
TURF = Material("#6f9a4b", "stone", 0.18, 0.2)
ISLE = Material("#8a8378", "stone", 0.18, 0.3)


def feather(seed, tip=None, spine="#8fa3ba"):
    """Une longue plume : la hampe claire, les barbes en biais, et le bout qui change de couleur."""
    def paint(face, x, y, w, h):
        if face not in ("top", "bottom"):
            return None
        if abs(x - w // 2) < 1:
            return rgb(spine)
        if tip and y > h * 0.72 + abs(x - w / 2) * 0.6:
            return rgb(tip)
        return rgb("#1c2433") if (y + abs(x - w // 2) + seed) % 7 == 0 else None
    return paint


def spark(seed):
    """La foudre dans la plume : un trait brisé, blanc au cœur."""
    r = random.Random(seed)
    turns = [r.uniform(-1, 1) for _ in range(12)]

    def paint(face, x, y, w, h):
        if face not in ("top", "bottom"):
            return rgb("#bff0ff"), True
        k = y / 6
        a, b = turns[int(k) % 12], turns[(int(k) + 1) % 12]
        d = abs(x - w / 2 - (a + (b - a) * (k % 1)) * w * 0.32)
        return (rgb("#f4fdff"), True) if d < 1.2 else (rgb("#8fdcff"), True) if d < 2.6 else (rgb("#3f8fd0"), True)
    return paint


def volevent():
    """Un cerf-volant en losange, recousu cent fois. Deux yeux, une bouche en fil, et la ficelle cassée qui pend encore."""
    m = Model("volevent", "kite", 128, 91)
    m.under = 0.85
    m.bone("root")
    m.bone("body", "root", (0, 12, 0), (-18, 0, 0))
    m.box("body", (-0.5, -15, -0.6), (1, 31, 1), SPAR)
    m.box("body", (-1.5, -4, -1), (3, 2, 2), WEATHERED)
    rows = ((-13, 10, 24), (-11, 8, 20), (-9, 6, 15), (-7, 3, 10), (-4, 1, 5))   # haut, bas (dessin), hauteur de chaque bande, du mât vers le bout
    for side, s in (("r", -1), ("l", 1)):
        w = m.bone("wing_" + side, "body", (0, 0, 0))
        for i, (top, _, tall) in enumerate(rows):
            stuff = (SAIL if (i // 2 + (s > 0)) % 2 == 0 else SAIL_BLUE)

            def patch(face, x, y, ww, h, i=i, s=s):
                if face not in ("front", "back"):
                    return None
                if i == 1 and face == "front" and 9 * 2 <= y < 12 * 2 + 1:                     # les yeux
                    return (rgb("#fff3a8"), True) if 0 < x < ww - 1 else rgb("#20303f")
                if i < 2 and face == "front" and abs(y - (15 * 2 + (2 if i == 0 else 0) + (x % 4 < 2))) < 1:
                    return rgb("#8c2f39")                                                        # la bouche, au point de croix
                if (x + y * 2 + i * 7) % 23 == 0:
                    return rgb("#b9a27a")
                return rgb("#8c2f39") if y < 2 or y >= h - 2 else None                            # l'ourlet
            m.box(w, (i * 2 + 0.0 if s > 0 else -i * 2 - 2, top, -0.5), (2, tall, 1), stuff, 0, patch)
        m.box(w, (0 if s > 0 else -11, -3, 0.2), (11, 1, 1), SPAR)
        st = m.bone("ribbon_" + side, w, (s * 10, -2, 0), (0, 0, 0))
        m.box(st, (-1, 0, 0), (2, 9, 1), SAIL_BLUE if s > 0 else Material("#8c2f39", "cloth", 0.14, 0.2), -0.2)
        k = m.bone("streamer_" + side, st, (0, 9, 0))
        m.box(k, (-1, 0, 0), (2, 8, 1), SAIL, -0.25)
    parent, y = "body", 15
    for i in range(6):                                                           # la queue et ses nœuds
        t = m.bone(f"tail_{i}", parent, (0, y, 0))
        m.box(t, (-0.5, 0, -0.5), (1, 5, 1), ROPE, -0.2)
        if i:
            c = (Material("#8c2f39", "cloth", 0.14, 0.2), SAIL_BLUE, HORN)[i % 3]
            m.box(t, (-3, 1, -0.5), (2, 3, 1), c)
            m.box(t, (1, 1, -0.5), (2, 3, 1), c)
            m.box(t, (-1, 1.5, -1), (2, 2, 2), c, -0.2)
        parent, y = t, 5
    m.bone("string", "body", (0, -3, -1), (-40, 0, 0))                           # la ficelle : cassée net, sa bobine est restée dans une main
    m.box("string", (-0.5, 0, -0.5), (1, 11, 1), ROPE, -0.3)
    m.bone("string_1", "string", (0, 11, 0))
    m.box("string_1", (-0.5, 0, -0.5), (1, 7, 1), ROPE, -0.3)
    m.bone("form_1_hole", "body", (0, 0, 0))                                     # déchiré
    dark = Material("#1a2430", "stone", 0.05, 0.05)
    for x, yy, h in ((3, -6, 9), (4.6, -3, 7), (-7, 0, 5), (-5.6, 1, 6), (6, -5, 4)):
        m.box("form_1_hole", (x, yy, -0.6), (2, h, 1), dark, 0.1)
    m.box("form_1_hole", (4, 4, -1.4), (3, 5, 1), SAIL)
    m.save()


def coupe_corde():
    """L'oiseau qui coupait les amarres : son bec est une paire de ciseaux, les anneaux lui font une crête. À ses pattes, des bouts de corde."""
    m = Model("coupe_corde", "shears", 192, 92)
    m.under = 0.8
    m.bone("root")
    m.bone("body", "root", (0, 6, 2), (8, 0, 0))
    m.box("body", (-3.5, -3, -7), (7, 7, 13), SLATE, 0, lambda f, x, y, w, h: rgb("#e9e4d3") if f == "bottom" or (f in ("left", "right", "front") and y > h * 0.62 + (x % 4 < 2) * 2) else rgb("#26364a") if (x + (y // 3 % 2) * 2) % 5 == 0 else None)
    m.box("body", (-3, 1, -8), (6, 4, 3), Material("#e9e4d3", "cloth", 0.12, 0.2))
    m.bone("neck", "body", (0, -1, -7), (28, 0, 0))
    m.box("neck", (-1.5, -2, -9), (3, 4, 10), SLATE_LIGHT)
    m.box("neck", (-2, -2.5, -4), (4, 5, 1), ROPE)                               # un collier de corde
    m.bone("head", "neck", (0, 0, -9), (-24, 0, 0))
    m.box("head", (-2.5, -3, -5), (5, 5, 6), SLATE, 0, lambda f, x, y, w, h: (rgb("#ffc94a"), True) if f in ("left", "right") and 3 <= y < 6 and 4 <= x < 7 else rgb("#e9e4d3") if f in ("left", "right") and 2 <= y < 7 and 3 <= x < 8 else None)
    for name, y, s in (("blade_up", -1, -1), ("blade_down", 0, 1)):               # le bec : deux lames qui se croisent
        b = m.bone(name, "head", (0, y, -4), (s * -5, 0, 0))
        m.box(b, (-0.5 + s * 0.4, -1, -13), (1, 2, 13), STEEL, 0, lambda f, x, y, w, h, s=s: rgb("#f6fbff") if f in ("left", "right") and (y >= h - 1 if s < 0 else y < 1) else None)
        m.box(b, (-0.5 + s * 0.4, -1 + s * 0.6, -9), (1, 2, 8), STEEL, 0.1)
        r = m.bone(name + "_ring", b, (0, 0, 3), (s * 38, 0, 0))                 # les anneaux, derrière la tête
        for at, size in (((-1, -1.5, 0), (2, 1, 6)), ((-1, 2.5, 0), (2, 1, 6)), ((-1, -1, 5.5), (2, 4, 1)), ((-1, -1, -0.5), (2, 4, 1))):
            m.box(r, (at[0] + s * 0.4, at[1], at[2]), size, WEATHERED)
    m.box("head", (-3, -1.5, -5), (6, 2, 2), WEATHERED)                          # la vis
    for side, s in (("r", -1), ("l", 1)):
        def at(a, w):
            return -a - w if s < 0 else a
        w = m.bone("wing_" + side, "body", (s * 3, -2, -4))
        m.box(w, (at(0, 13), -1, -2), (13, 2, 5), SLATE)
        for i in range(3):
            m.box(w, (at(0.4 + i * 4.3, 4), -0.4 + i * 0.05, 2), (4, 1, 10 + i), SLATE_LIGHT, 0, feather(i, "#e9e4d3"))
        k = m.bone("tip_" + side, w, (s * 13, 0, 0))
        m.box(k, (at(0, 12), -0.8, -2), (12, 1, 4), SLATE)
        for i in range(4):
            m.box(k, (at(0.2 + i * 3.2, 3), -0.4 + i * 0.05, 1.6), (3, 1, 13 - i * 2), SLATE, 0, feather(i + 4, "#e9e4d3"))
        g = m.bone("leg_" + side, "body", (s * 2, 3, 2))
        m.box(g, (-0.5, 0, -0.5), (1, 8, 1), HORN)
        f = m.bone("claw_" + side, g, (0, 8, 0))
        for x, a in ((-1.6, -14), (0, 0), (1.6, 14)):
            t = m.bone(f"toe_{side}{a}", f, (x * 0.4, 0, 0), (0, -a, 0))
            m.box(t, (-0.5, 0, -4), (1, 1, 4), HORN)
            m.box(t, (-0.5, 0.6, -5), (1, 3, 1), STEEL)
        m.box(f, (-0.5, 0, 0), (1, 1, 3), HORN)
        c = m.bone("cord_" + side, f, (s * 0.5, 0, 0))                           # la corde qu'il n'a jamais lâchée
        m.box(c, (-1, -2, -1), (2, 2, 2), ROPE)
        m.box(c, (-0.5, 0, 0.5), (1, 7 if s > 0 else 4, 1), ROPE, 0.1)
        m.box(c, (-1, 6 if s > 0 else 3, 0), (2, 2, 2), ROPE, -0.2, lambda f, x, y, w, h: rgb("#8f7a52") if x % 2 else None)
    m.bone("tail", "body", (0, -1, 6))
    for i, a in enumerate((-24, 0, 24)):
        t = m.bone(f"fan_{i}", "tail", (0, 0, 0), (0, a, 0))
        m.box(t, (-1.5, -0.5 - i * 0.06, 0), (3, 1, 13 if a else 9), SLATE, 0, feather(i, "#e9e4d3"))
    m.save()


def roc_des_iles():
    """L'oiseau qui portait les îles. Il en a gardé un morceau sur le dos : de l'herbe, un arbre, une échelle qui ne touche plus rien."""
    m = Model("roc_des_iles", "roc", 512, 93)
    m.under = 0.8

    def down(seed, belly=False):
        def paint(face, x, y, w, h):
            row = y // 5
            if belly and (face == "bottom" or face != "top" and y > h * 0.66):
                return rgb("#c9d3dd") if (x + row * 3) % 7 else rgb("#93a4b6")
            k = (x + (row % 2) * 4 + seed) % 8
            return rgb("#1d2534") if y % 5 == 4 and k not in (3, 4) else rgb("#5d6f89") if y % 5 == 0 and k in (3, 4) else None
        return paint
    m.bone("root")
    m.bone("body", "root", (0, -4, 4), (-6, 0, 0))
    m.box("body", (-12, -10, -18), (24, 21, 32), STORM, 0, down(1, True))
    m.box("body", (-10, -8, -25), (20, 18, 9), STORM, 0, down(2, True))
    m.box("body", (-9, -7, 13), (18, 14, 9), STORM_DARK, 0, down(3))
    m.bone("isle", "body", (0, -10, -2), (6, 0, 0))                              # le morceau d'île
    m.box("isle", (-9, -3, -10), (18, 4, 20), ISLE, 0, lambda f, x, y, w, h: rgb("#5f5a52") if (x * 3 + y * 5) % 17 < 2 else None)
    m.box("isle", (-10, -5, -11), (20, 2, 22), TURF, 0, lambda f, x, y, w, h: rgb("#8dbb5c") if (x * 7 + y * 11) % 13 < 3 else None)
    m.box("isle", (-6, -14, 2), (2, 9, 2), SPAR)
    m.box("isle", (-10, -21, -2), (10, 8, 10), TURF, 0, lambda f, x, y, w, h: rgb("#4f7a37") if (x * 5 + y * 3 + x * y) % 7 < 3 else None)
    m.box("isle", (-8, -24, 0), (6, 4, 6), TURF, 0, lambda f, x, y, w, h: rgb("#4f7a37") if (x * 5 + y * 3) % 7 < 2 else None)
    m.box("isle", (2, -11, -7), (6, 6, 6), Material("#e4dccb", "wood", 0.12, 0.2), 0, lambda f, x, y, w, h: (rgb("#ffd98a"), True) if f in ("front", "left") and 4 <= x < 8 and 4 <= y < 8 else None)
    m.box("isle", (1, -13, -8), (8, 2, 8), SAIL_BLUE)
    m.box("isle", (3, -15, -6), (4, 2, 4), SAIL_BLUE)
    lad = m.bone("ladder", "isle", (10, -3, 4))
    for z in (-2, 2):
        m.box(lad, (0, 0, z), (1, 20, 1), ROPE)
    for y in range(2, 20, 4):
        m.box(lad, (0, y, -2), (1, 1, 4), SPAR)
    m.bone("neck", "body", (0, -5, -22), (-24, 0, 0))
    m.box("neck", (-7, -7, -12), (14, 14, 15), STORM, 0, down(4, True))
    m.bone("throat", "neck", (0, 0, -11), (16, 0, 0))
    m.box("throat", (-6, -6, -10), (12, 12, 12), STORM, 0, down(5, True))
    for i, (x, y) in enumerate(((-8, -3), (7, -3), (-7, 3), (6, 3))):             # la collerette
        m.box("neck", (x, y, -8), (1, 6, 12), STORM_PALE)
    m.bone("head", "throat", (0, -1, -9), (14, 0, 0))

    def face(f, x, y, w, h):
        if f in ("left", "right"):
            back = x if f == "left" else w - 1 - x
            if 8 <= y < 13 and 6 <= back < 13:
                return (rgb("#f4fdff"), True) if 9 <= back < 11 and 9 <= y < 12 else (rgb("#8fdcff"), True)
            if 6 <= y < 8 and 4 <= back < 15:
                return rgb("#141a26")
        return down(6)(f, x, y, w, h)
    m.box("head", (-6, -8, -12), (12, 12, 14), STORM_PALE, 0, face)
    m.box("head", (-6.5, -7, -13), (13, 3, 9), STORM_DARK)                       # les sourcils
    m.box("head", (-3, -5, -20), (6, 6, 9), HORN)
    m.box("head", (-2.5, -4, -24), (5, 6, 5), HORN)
    m.box("head", (-1.5, 0, -26), (3, 7, 4), HORN)                               # le crochet
    m.bone("jaw", "head", (0, 2, -11))
    m.box("jaw", (-2.5, -1, -9), (5, 3, 10), Material("#b07f2c", "stone", 0.12, 0.3))
    for i, (x, l, a) in enumerate(((0, 20, 26), (-3.5, 15, 14), (3.5, 15, 14))):  # la crête
        c = m.bone(f"crest_{i}", "head", (x, -7, -4), (a, x * -4, 0))
        m.box(c, (-1.5, -1, 0), (3, 2, l), VOLT, 0, spark(10 + i))
    for side, s in (("r", -1), ("l", 1)):
        def at(a, w):
            return -a - w if s < 0 else a
        # trois segments : le bras, l'avant-bras, la main ; chacun ses plumes, et par-dessus ses plumes de foudre
        spans = (("wing_", "body", (s * 11, -6, -10), 26, 7, 16, 30), ("fore_", "wing_", (s * 25, 0, 0), 28, 6, 13, 34), ("tip_", "fore_", (s * 27, 0, 0), 24, 4, 9, 32))
        for k, (n, parent, pivot, long, thick, deep, plume) in enumerate(spans):
            w = m.bone(n + side, parent if parent == "body" else parent + side, pivot)
            m.box(w, (at(0, long), -thick / 2, -deep / 2), (long, thick, deep), STORM if k < 2 else STORM_DARK, 0, down(7 + k))
            m.box(w, (at(0, long), -thick / 2 - 0.6, -deep / 2 - 1), (long, 2, 6), STORM_PALE, 0, down(9))
            n_f = 4
            wide = long // n_f
            for i in range(n_f):
                l = plume - (k == 2) * i * 5
                m.box(w, (at(i * wide + 0.1, wide), -0.6 + i * 0.12, deep / 2 - 3), (wide, 1, l), STORM_DARK if (i + k) % 2 else STORM, 0, feather(i + k * 4, "#a9b8c9"))
            v = m.bone(f"volt_{side}{k}", w, (0, 0, 0))
            for i in range(n_f):
                l = plume - (k == 2) * i * 5 + 4
                m.box(v, (at(i * wide + wide / 2 - 1.4, 3), -1.4 + i * 0.12, deep / 2 - 1), (3, 2, l), VOLT, 0, spark(20 + i + k * 4))
        g = m.bone("leg_" + side, "body", (s * 7, 8, 4), (6, 0, 0))
        m.box(g, (-4, -3, -4), (8, 11, 8), STORM, 0, down(12))
        sh = m.bone("shin_" + side, g, (0, 8, 0))
        m.box(sh, (-2, 0, -2), (4, 9, 4), HORN)
        f = m.bone("claw_" + side, sh, (0, 9, 0))
        for i, a in enumerate((-26, 0, 26)):
            t = m.bone(f"toe_{side}{i}", f, (0, 0, 0), (0, -a, 0))
            m.box(t, (-1.5, 0, -10), (3, 3, 10), HORN)
            m.box(t, (-1, 1, -13), (2, 5, 3), STORM_DARK)
        m.box(f, (-1.5, 0, 0), (3, 3, 7), HORN)
        m.box(f, (-1, 1, 6), (2, 5, 2), STORM_DARK)
    m.bone("tail", "body", (0, -3, 20))
    for i in range(5):
        t = m.bone(f"fan_{i}", "tail", (0, i * 0.2, 0), (0, (i - 2) * 15, 0))
        m.box(t, (-3.5, -0.5, 0), (7, 1, 34 - abs(i - 2) * 4), STORM if i % 2 else STORM_DARK, 0, feather(i, "#a9b8c9"))
    m.save()


SLATE = Material("#3b4048", "stone", 0.14, 0.4)
SLATE_DARK = Material("#262a31", "stone", 0.14, 0.35)
SHROUD = Material("#3d4a68", "cloth", 0.16, 0.15)
SHROUD_LIGHT = Material("#5f7098", "cloth", 0.16, 0.2)
SNOWY = Material("#eef5fb", "cloth", 0.06, 0.1)
BLACK_IRON = Material("#343942", "metal", 0.12, 0.45)
FROST_FUR = Material("#b9c6d3", "hair", 0.12, 0.15)
FROST_FUR_DARK = Material("#8496aa", "hair", 0.14, 0.15)
LACE = Material("#1d2131", "cloth", 0.2, 0.3)
WAX = Material("#efe3c4", "stone", 0.06, 0.2)
SOUL = "#7fe9f5"


def snowed(seed, down=0.18, under=None):
    """De la neige posée dessus, qui coule un peu sur les côtés ; ``under`` peint le reste."""
    r, deep = random.Random(seed), {}

    def paint(face, x, y, w, h):
        k = deep.setdefault((face, x // 2), r.random())
        if face == "top" or face != "bottom" and y < 1 + h * down * k * 2:
            return rgb("#f4f9fd") if (x + y) % 5 else rgb("#d5e6f2")
        return under(face, x, y, w, h) if under else None
    return paint


def lanternier():
    """L'allumeur de lanternes : un réverbère drapé, sans tête. Sa seule figure est dans la flamme."""
    m = Model("lanternier", "lamp", 128, 91)

    def folds(face, x, y, w, h):
        if face in ("top", "bottom"):
            return None
        return rgb("#2a3450") if (x + y // 9) % 6 == 0 else rgb("#7486b4") if (x + y // 9) % 6 == 3 and y % 7 < 4 else None

    def face_in_flame(face, x, y, w, h):
        if face in ("top", "bottom"):
            return rgb("#e9ffff"), True
        if face == "front" and h * 0.36 < y < h * 0.62 and (w * 0.14 < x < w * 0.38 or w * 0.6 < x < w * 0.86):
            return rgb("#0d3a4c")
        return (rgb("#e9ffff") if abs(x - w / 2) < w * 0.3 and y > h * 0.25 else rgb(SOUL)), True
    m.bone("root")
    m.bone("robe", "root", (0, 24, 1))
    m.box("robe", (-3, -20, -2.5), (6, 16, 5), SHROUD, 0, folds)
    m.box("robe", (-4.5, -23, -3), (9, 9, 7), SHROUD, 0, folds)
    m.box("robe", (-6, -26, -3.5), (12, 5, 8), SHROUD_LIGHT, 0, snowed(3, 0.3, folds))
    m.box("robe", (-4, -28, -2.5), (8, 2, 6), SHROUD_LIGHT, 0, snowed(4))
    for i in range(8):                                                            # l'ourlet en lambeaux : il ne touche pas toujours terre
        t = i * 45
        a = math.radians(t)
        n = m.bone(f"hem_{i}", "robe", (round(math.sin(a) * 2.2, 2), -13, round(-math.cos(a) * 2, 2)), (-14, -t, 0))
        m.box(n, (-2, 0, -1), (4, (11, 8, 12, 9, 12, 8, 10, 9)[i], 1), SHROUD if i % 2 else SHROUD_LIGHT, 0, folds)
    m.bone("neck", "robe", (0, -26, 1), (20, 0, 0))
    m.box("neck", (-1, -13, -1), (2, 14, 2), BLACK_IRON)
    m.box("neck", (-1.5, -4, -1.5), (3, 2, 3), BLACK_IRON)
    m.box("neck", (-1.5, -13, -1.5), (3, 2, 3), BLACK_IRON)
    m.bone("crook", "neck", (0, -12, 0), (-20, 0, 0))
    m.box("crook", (-1, -3, -4), (2, 2, 5), BLACK_IRON, 0, snowed(5))
    m.box("crook", (-1, -4, -10), (2, 2, 7), BLACK_IRON, 0, snowed(6))
    m.box("crook", (-1, -3, -12), (2, 3, 2), BLACK_IRON)
    m.box("crook", (-0.5, -1, -5), (1, 4, 1), BLACK_IRON)                        # une volute
    m.box("crook", (-0.5, 2, -4), (1, 1, 3), BLACK_IRON)
    m.bone("lamp", "crook", (0, 0, -11))
    m.box("lamp", (-0.5, -1, -0.5), (1, 3, 1), BLACK_IRON)
    m.box("lamp", (-2, 1, -2), (4, 2, 4), BLACK_IRON, 0, snowed(7))
    m.box("lamp", (-4, 3, -4), (8, 2, 8), BLACK_IRON, 0, snowed(8))
    m.box("lamp", (-4, 13, -4), (8, 2, 8), BLACK_IRON)
    m.box("lamp", (-2, 15, -2), (4, 1, 4), BLACK_IRON)
    for x in (-4, 3):
        for z in (-4, 3):
            m.box("lamp", (x, 5, z), (1, 8, 1), BLACK_IRON)
    m.box("lamp", (-3.2, 5, -3.2), (6, 8, 6), Material("#10212c", "stone", 0.08, 0.1), -0.6)
    m.bone("form_1_flame", "lamp", (0, 13, 0))
    m.box("form_1_flame", (-3, -8, -3), (6, 8, 6), PEARL, 0.1, face_in_flame)
    for side, s in (("r", -1), ("l", 1)):
        a = m.bone("arm_" + side, "robe", (s * 5.4, -24, -1), (-62, 0, 0))
        m.box(a, (-1.5, -1, -1.5), (3, 9, 3), SHROUD, 0, folds)
        f = m.bone("fore_" + side, a, (0, 7, 0), (-22, 0, 0))
        m.box(f, (-1, 0, -1), (2, 8, 2), SLATE)
        m.box(f, (-2, 7, -1.5), (4, 3, 3), SLATE)
        for i in range(3):
            m.box(f, (-2 + i * 1.5, 10, -1), (1, 4, 1), SLATE)
    m.save()


def dort_sous_neige():
    """Un dormeur que la neige a bordé. Sa pierre lui sert de tête de lit, et il a gardé son oreiller."""
    m = Model("dort_sous_neige", "sleeper", 192, 92)
    r = random.Random(92)

    def carved(face, x, y, w, h):
        """La pierre : un croissant de lune, et un nom que la fonte a emporté."""
        if face not in ("front", "back"):
            return snowed(2, 0.05)(face, x, y, w, h)
        cx, cy = x - w / 2, y - h * 0.2
        if math.hypot(cx, cy) < 7 and math.hypot(cx - 3.4, cy + 1.5) > 6:
            return rgb("#9fd8ea"), True
        if y in (int(h * 0.5), int(h * 0.58)) and w * 0.2 < x < w * (0.52 if y > h * 0.55 else 0.72) and x % 7:
            return rgb("#23272e")
        return rgb("#5c6470") if (x * 7 + y * 13) % 97 == 0 else None

    def patch(face, x, y, w, h):
        """La courtepointe : des carreaux de neige et de laine passée."""
        i, j = x // 8, y // 8
        if x % 8 == 0 or y % 8 == 0:
            return rgb("#c3d3e2")
        return rgb(("#eef5fb", "#8fa6c4", "#dfeaf4", "#a9b9cf")[(i + j * 3) % 4])

    def lids(face, x, y, w, h):
        if face != "front":
            return None
        for cx in (w * 0.26, w * 0.74):
            if abs(x - cx) < 4 and abs(y - h * 0.4 - abs(x - cx) * -0.25) < 1:
                return rgb(SOUL), True
            if abs(x - cx) < 5 and h * 0.2 < y < h * 0.38:
                return rgb("#94a4b6")
        return rgb("#4b5566") if abs(x - w / 2) < 3 and h * 0.55 < y < h * 0.72 else None
    m.bone("root")
    f = m.bone("form_0_mound", "root", (0, 24, 0))
    m.box(f, (-13, -3, -12), (26, 3, 24), SNOWY, 0, snowed(20, 0.5))
    for i, (turn, w, y, h, d) in enumerate(((24, 25, -3, 3, 20), (-14, 22, -6, 4, 19), (33, 17, -8, 3, 18), (8, 15, -10, 3, 12), (-28, 9, -11, 2, 8))):   # un tas, pas un escalier
        k = m.bone(f"heap_{i}", f, ((i % 2) - 0.5, 0, 0), (0, turn, 0))
        m.box(k, (-w / 2, y, -d / 2), (w, h, d), SNOWY, 0, snowed(20 + i, 0.6))
    m.box(f, (-6, -13, 6), (12, 8, 3), SLATE, 0, snowed(23, 0.1))                 # un coin de pierre qui dépasse
    m.box(f, (-4, -15, 6), (8, 2, 3), SLATE, 0, snowed(24, 0.3))
    m.box(f, (-10, -4, -14), (6, 3, 4), FROST_FUR_DARK)                           # et le bout de ses doigts
    m.box(f, (4, -4, -14), (6, 3, 4), FROST_FUR_DARK)
    u = m.bone("form_1_up", "root", (0, 0, 0))
    m.bone("body", u, (0, 18, 1), (8, 0, 0))
    m.box("body", (-9, -14, -6), (18, 16, 12), FROST_FUR)
    m.box("body", (-10, -20, -5), (20, 10, 12), FROST_FUR_DARK)
    m.box("body", (-11, -31, 7), (22, 32, 4), SLATE, 0, carved)
    m.box("body", (-8, -34, 7), (16, 3, 4), SLATE, 0, snowed(25, 0.4))
    m.box("body", (-13, -2, 6.5), (26, 5, 5), SLATE_DARK, 0, snowed(26, 0.2))
    m.box("body", (-9, -29, 0), (18, 7, 8), SNOWY, 0, lambda fa, x, y, w, h: rgb("#a9bfd6") if min(x, y, w - 1 - x, h - 1 - y) < 1 else None)   # l'oreiller
    m.box("body", (-12, -22, -7), (24, 4, 15), SNOWY, 0, snowed(27, 0.6))
    for i, (x, w, h) in enumerate(((-12, 8, 15), (-4, 8, 11), (4, 8, 16))):       # la courtepointe, encore sur les épaules
        q = m.bone(f"quilt_{i}", "body", (0, -19, -6.5), (-6, 0, 0))
        m.box(q, (x, 0, -1), (w, h, 1), SNOWY, 0.05, patch)
    m.bone("head", "body", (0, -19, -6), (-6, 0, 0))
    m.box("head", (-7, -9, -8), (14, 10, 10), FROST_FUR, 0, lids)
    m.box("head", (-8, -10, -6), (16, 4, 8), SNOWY, 0, snowed(28, 0.6))
    m.box("head", (-3, -3, -10), (6, 4, 3), FROST_FUR_DARK)
    for s in (-1, 1):
        m.box("head", (s * 8 - 1.5, -8, -3), (3, 5, 3), FROST_FUR_DARK)
    for i in range(4):
        m.box("head", (-6 + i * 3.4, 1, -7.4), (2, 2 + i % 2, 1), ICE)
    m.bone("jaw", "head", (0, 1, 0))
    m.box("jaw", (-6, 0, -7), (12, 4, 8), FROST_FUR_DARK, 0, lambda fa, x, y, w, h: rgb("#30445c") if fa == "top" else None)
    m.box("jaw", (-4, 4, -6), (8, 3, 4), SNOWY)                                  # une barbe de givre
    m.box("jaw", (-1, 7, -5), (2, 3, 2), ICE)
    for side, s in (("r", -1), ("l", 1)):
        a = m.bone("arm_" + side, "body", (s * 11.5, -17, -1))
        m.box(a, (-3.5, -2, -3.5), (7, 13, 7), FROST_FUR, 0, snowed(30 + s, 0.2))
        m.box(a, (-4, 10, -4.5), (8, 9, 8), FROST_FUR_DARK)
        for i in range(3):
            m.box(a, (-3.5 + i * 2.6, 18, -6), (2, 4, 3), ICE, 0, frost(i))
        g = m.bone("leg_" + side, u, (s * 5, 18, 1))
        m.box(g, (-3.5, 0, -4), (7, 6, 8), FROST_FUR_DARK)
        m.box(g, (-3.5, 3, -6), (7, 3, 3), FROST_FUR)
    r.random()
    m.save()


def curtain(seed):
    """De la glace qui a coulé en rideau : des plis verticaux, plus sombres vers le haut."""
    r, tone = random.Random(seed), {}

    def paint(face, x, y, w, h):
        if face in ("top", "bottom"):
            return rgb("#dff2fb") if face == "top" else None
        k = tone.setdefault((face, x // 3), r.random())
        if x % 3 == 0 and k < 0.6:
            return rgb("#e9f8ff")
        if y < h * 0.35 * k:
            return rgb("#4c7fa8")
        return rgb("#76b4d6") if k > 0.72 else rgb("#2f6391") if k < 0.1 else None
    return paint


def veuve_de_glace():
    """Une robe de deuil que l'hiver a continuée : une cloche de glace, une taille de femme, et une chaise vide au bout du bras."""
    m = Model("veuve_de_glace", "widow", 384, 93)

    def lace(face, x, y, w, h):
        return rgb("#6d7fa6") if (x + y) % 6 == 0 and (x - y) % 6 == 0 else rgb("#0f121c") if x % 8 == 0 else rgb("#9fc6dd") if y > h - 3 and x % 4 < 2 else None

    def tears(face, x, y, w, h):
        if face == "front":
            for cx in (w * 0.28, w * 0.72):
                if abs(x + 0.5 - cx) < 1.6 and h * 0.42 < y < h * 0.52 or abs(x + 0.5 - cx) < 0.9 and y >= h * 0.52:
                    return rgb("#bff3ff"), True
        return lace(face, x, y, w, h)
    m.bone("root")
    m.bone("skirt", "root", (0, 24, 0))
    for j, (half, y, h) in enumerate(((11, -9, 9), (9, -20, 11), (6, -30, 10), (4, -39, 9))):   # le dedans, sombre
        m.box("skirt", (-half, y, -half), (half * 2, h, half * 2), SLATE_DARK)
    for i in range(8):                                                            # huit pans qui s'évasent, comme une cloche
        t = i * 45
        a = math.radians(t)
        n = m.bone(f"gore_{i}", "skirt", (round(math.sin(a) * 4, 2), -40, round(-math.cos(a) * 4, 2)), (0, -t, 0))
        u = m.bone(f"pan_{i}", n, (0, 0, 0), (-14, 0, 0))
        m.box(u, (-3, 0, -1), (6, 9, 2), ICE, 0, curtain(i))
        m.box(u, (-5, 8, -1), (10, 11, 2), ICE, 0, curtain(i + 8))
        v = m.bone(f"flare_{i}", u, (0, 18, 0), (-12, 0, 0))
        m.box(v, (-7, 0, -1), (14, 13, 2), ICE, 0, curtain(i + 16))
        m.box(v, (-8, 12, -1.5), (16, 5, 3), ICE, 0, curtain(i + 24))
        m.box(v, (-8, 11, -2), (16, 2, 3), SNOWY, 0, snowed(i, 0.5))
    for i in range(8):                                                            # l'ourlet : des stalactites qui raclent la neige
        t = i * 45 + 22.5
        a = math.radians(t)
        n = m.bone(f"fringe_{i}", "skirt", (round(math.sin(a) * 15.6, 2), -12, round(-math.cos(a) * 15.6, 2)), (0, -t, 0))
        m.box(n, (-3, 3, -2), (2, 8, 2), ICE, 0, frost(i))
        m.box(n, (0, 1, -2.4), (3, 11, 3), ICE, 0, frost(i + 9))
    m.bone("torso", "root", (0, -14, 0))
    m.box("torso", (-4, -13, -3), (8, 14, 6), LACE, 0, lace)
    m.box("torso", (-5, -1, -4), (10, 3, 8), LACE, 0, lace)
    m.box("torso", (-7, -15, -3.5), (14, 5, 7), LACE, 0, snowed(40, 0.25, lace))
    m.box("torso", (-2, -17, -2), (4, 3, 4), SLATE_DARK)
    m.box("torso", (-1, -10, -3.6), (2, 3, 1), PEARL, 0, lambda f, x, y, w, h: (rgb(SOUL), True))   # une larme en broche
    m.bone("head", "torso", (0, -16, 0))
    m.box("head", (-4, -9, -4), (8, 9, 8), LACE, 0, tears)
    m.box("head", (-5, -10, -2), (10, 8, 7), LACE, 0, lace)
    m.box("head", (-5, -11, -4), (10, 2, 8), LACE, 0, snowed(41, 0.3))
    for i in range(7):                                                            # le peigne de glace
        c = m.bone(f"comb_{i}", "head", ((i - 3) * 1.6, -9, 3), (-12, 0, (i - 3) * 15))
        m.box(c, (-1, -(16 - abs(i - 3) * 2), -1), (2, 16 - abs(i - 3) * 2, 2), ICE, 0, frost(i + 20))
    last = "head"
    for i, (w, h) in enumerate(((14, 14), (18, 15), (22, 15), (26, 14))):         # le voile, jusqu'à terre
        last = m.bone(f"veil_{i}", last, (0, -8, 4) if i == 0 else (0, (14, 15, 15)[i - 1] - 0.5, 0), ((30, -8, 2, 6)[i], 0, 0))
        m.box(last, (-w / 2, 0, 0), (w, h, 1), LACE, 0.02 * i, lace)
    for side, s in (("r", -1), ("l", 1)):
        a = m.bone("arm_" + side, "torso", (s * 7.6, -13, 0))
        m.box(a, (-1.5, -1.5, -1.5), (3, 12, 3), LACE, 0, lace)
        f = m.bone("fore_" + side, a, (0, 10, 0))
        m.box(f, (-1.5, 0, -1.5), (3, 9, 3), LACE, -0.2, lace)
        m.box(f, (-2.5, 6, -2.5), (5, 3, 5), LACE, 0, lace)
        m.box(f, (-1.5, 9, -1.5), (3, 3, 3), ICE)
        for i in range(3):
            m.box(f, (-1.5 + i, 12, -1), (1, 4, 1), ICE)
    m.bone("chair", "fore_r", (0, 13, 0))                                         # tenue par le haut du dossier
    WOODEN = Material("#4a3a34", "wood", 0.16, 0.3)
    for x in (-6, 4):
        m.box("chair", (x, -2, -1), (2, 18, 2), WOODEN, 0, snowed(50 + x, 0.05))
        m.box("chair", (x, 18, -1), (2, 10, 2), WOODEN)
        m.box("chair", (x, 18, -12), (2, 10, 2), WOODEN)
    m.box("chair", (-6, -1, -0.5), (12, 3, 1), WOODEN, 0, snowed(52, 0.3))
    m.box("chair", (-4, 5, -0.5), (8, 2, 1), WOODEN)
    m.box("chair", (-4, 10, -0.5), (8, 2, 1), WOODEN)
    m.box("chair", (-6, 16, -12), (12, 2, 13), WOODEN, 0, snowed(53, 0.4))
    m.box("chair", (-1, 18, -8), (2, 5, 2), ICE)
    m.box("chair", (3, 18, -4), (2, 3, 2), ICE)
    m.save()


def cierge():
    """Un cierge de veille, gros comme un enfant, dans son bougeoir d'ardoise."""
    m = Model("cierge", "taper", 96, 94)

    def drip(face, x, y, w, h):
        return rgb("#fff7de") if (x * 7) % 5 == 0 and y < h * (0.3 + (x * 13 % 7) / 9) else rgb("#cdbb93") if (x * 7) % 5 == 1 and y > h * 0.5 else None
    m.bone("root")
    m.box("root", (-7, 22, -7), (14, 2, 14), SLATE_DARK, 0, snowed(1))
    m.box("root", (-5.5, 19, -5.5), (11, 3, 11), SLATE, 0, snowed(2, 0.3))
    m.box("root", (-3.5, 3, -3.5), (7, 16, 7), WAX, 0, drip)
    m.box("root", (-4, 1, -2), (4, 7, 6), WAX, 0, drip)
    m.box("root", (1, 2, -4), (3, 11, 4), WAX, 0, drip)
    m.box("root", (-2, 13, -5), (4, 6, 3), WAX, 0, drip)
    m.box("root", (-0.5, -1, -0.5), (1, 4, 1), Material("#1e1a18", "stone"))
    f = m.bone("form_1_flame", "root", (0, 1, 0))
    hot = lambda c: Material(c, "stone", 0.05, 0, glow=True)
    m.box(f, (-2.5, -5, -2.5), (5, 5, 5), hot("#ff9a2e"))
    m.box(f, (-1.5, -8, -1.5), (3, 7, 3), hot("#ffd76a"))
    m.box(f, (-0.5, -11, -0.5), (1, 4, 1), hot("#fff2c0"))
    o = m.bone("form_0_wick", "root", (0, -1, 0))
    m.box(o, (-0.5, -1, -0.5), (1, 1, 1), hot("#ff5a14"), 0.1)
    m.save()


GOLD = Material("#d9a441", "metal", 0.1, 0.4)
GOLD_DARK = Material("#9a6a26", "metal", 0.12, 0.3)
NOON = Material("#ffe48a", "stone", 0.08, 0.1, glow=True)
SAND = Material("#d8bf86", "stone", 0.1, 0.25)
SAND_DARK = Material("#b0925c", "stone", 0.12, 0.25)
TERRACOTTA = Material("#a5562f", "stone", 0.1, 0.25)
LAPIS = Material("#28527a", "stone", 0.1, 0.2)
CHITIN = Material("#3a2a22", "leather", 0.12, 0.35)


def round_box(m, bone, r, z, depth, material, inflate=0, paint=None, step=2):
    """Un disque debout, en tranches ; ``paint(x, y)`` reçoit la place depuis le centre."""
    y = -r
    while y < r:
        half = int(round(math.sqrt(max(0, r * r - (y + step / 2) ** 2))))
        if half > 0:
            m.box(bone, (-half, y, z), (half * 2, step, depth), material, inflate,
                  None if paint is None else lambda f, x, v, w, h, y=y, half=half: paint(f, x / w * half * 2 - half, y + v / h * step) if f in ("front", "back") else None)
        y += step


def polished(f, x, y):
    """L'or poli : deux grands reflets en biais, et un œil gravé."""
    d = math.hypot(x, y)
    if 7.2 < d < 8.3:
        return rgb("#8a5a1e")
    k = (x + y) % 11
    if d < 7.2 and (k < 1.6 or 2.6 < k < 3.2):
        return rgb("#fff7d2"), True
    return rgb("#f3cf74") if d < 7.2 else None


def scarabee_miroir():
    """Un gros scarabée du désert, bas sur pattes, derrière un disque d'or plus haut que lui."""
    m = Model("scarabee_miroir", "scarab", 128, 91)
    m.bone("root")

    def shell(face, x, y, w, h):
        return rgb("#6f5a2a") if (y + x // 3) % 7 == 0 else rgb("#c79a3c") if face == "top" and x % 9 == 4 else None
    m.bone("body", "root", (0, 16, 2))
    m.box("body", (-6, -4, -4), (12, 7, 14), CHITIN, 0, shell)
    m.box("body", (-5, -7, -3), (10, 3, 11), CHITIN, 0, shell)
    m.box("body", (-4, 2, -3), (8, 2, 10), Material("#5a4632", "leather"))
    m.box("body", (-3, -6, 8), (6, 6, 4), CHITIN, 0, shell)
    m.box("body", (-3, -7.6, -1), (6, 1, 8), NOON, -0.1)                          # ce qui luit sous les ailes
    for side, s in (("r", -1), ("l", 1)):
        w = m.bone("wing_" + side, "body", (s * 1, -7, -3), (4, 0, s * 8))
        m.box(w, (-6.5 if s < 0 else -0.5, -2, -1), (7, 3, 14), GOLD_DARK, 0, lambda f, x, y, w, h: rgb("#28527a") if f == "top" and (x + y) % 6 < 2 else rgb("#e0b458") if f == "top" and x in (0, w - 1) else None)
        m.box(w, (-7 if s < 0 else 4, 0, 0), (3, 4, 12), GOLD_DARK)
        for i, (z, yaw) in enumerate(((-3, 34), (2, 4), (7, -30))):
            n = m.bone(f"leg_{side}{i}", "body", (s * 5.5, 1, z), (0, s * yaw, s * 24))
            m.box(n, (-7 if s < 0 else 0, -1, -1), (7, 2, 2), CHITIN)
            k = m.bone(f"foot_{side}{i}", n, (s * 6.5, 0, 0), (0, 0, s * 52))
            m.box(k, (-8 if s < 0 else 0, -0.5, -0.5), (8, 1, 1), GOLD_DARK)
            m.box(k, (-4 if s < 0 else 1, -1, -1), (3, 2, 2), CHITIN)
    m.bone("head", "body", (0, -1, -4))
    m.box("head", (-4, -3, -4), (8, 5, 4), CHITIN, 0, shell)
    m.box("head", (-5, -5, -5), (2, 3, 2), GOLD_DARK)                             # la petite couronne dentée
    m.box("head", (-1, -6, -5), (2, 4, 2), GOLD_DARK)
    m.box("head", (3, -5, -5), (2, 3, 2), GOLD_DARK)
    m.box("head", (-4.4, -2, -3), (2, 2, 2), NOON)
    m.box("head", (2.4, -2, -3), (2, 2, 2), NOON)
    m.bone("disc", "root", (0, 13, -9))
    round_box(m, "disc", 11, -1, 2, GOLD, 0, polished)
    round_box(m, "disc", 6, 1, 1, GOLD_DARK)
    round_box(m, "disc", 3, -2, 1, LAPIS, 0, lambda f, x, y: (rgb("#ffe48a"), True) if math.hypot(x, y) < 1.4 else None, 1)
    m.save()


def oeil_errant():
    """La fenêtre ronde d'une tour de guet, avec l'œil encore dedans. Trois chaînes pendent, comme si on l'avait arrachée."""
    m = Model("oeil_errant", "eye", 128, 92)
    m.under = 0.4
    m.bone("root")
    m.bone("body", "root", (0, 14, 0))
    m.bone("ring", "body")
    for i in range(8):
        a = i * 45
        r = m.bone(f"arc_{i}", "ring", (0, 0, 0), (0, 0, a))
        m.box(r, (-4, -11, -2.5), (8, 3, 5), TERRACOTTA if i % 2 else SAND, 0.02 * (i % 2), lambda f, x, y, w, h: rgb("#7a3c22") if x in (0, w - 1) else None)
        m.box(r, (-3, -8.6, -3), (6, 1, 6), GOLD)
    for i in range(6):
        a = math.radians(i * 60 + 30)
        r = m.bone(f"ray_{i}", "ring", (round(math.sin(a) * 10.5, 2), round(-math.cos(a) * 10.5, 2), 0), (0, 0, i * 60 + 30))
        m.box(r, (-1.5, -4, -1), (3, 4, 2), GOLD)
        m.box(r, (-0.5, -7, -0.5), (1, 3, 1), GOLD)
    m.bone("ball", "body")

    def veins(face, x, y, w, h):
        return rgb("#e07a4a") if (x * 7 + y * 3) % 23 == 0 and (x < w * 0.3 or x > w * 0.7) else None
    white = Material("#f4ead2", "stone", 0.05, 0.12)
    m.box("ball", (-5, -7, -5), (10, 14, 10), white, 0, veins)
    m.box("ball", (-7, -5, -5), (14, 10, 10), white, 0, veins)
    m.box("ball", (-5, -5, -7), (10, 10, 14), white, 0, veins)
    m.bone("iris", "ball", (0, 0, -7))

    def iris(face, x, y, w, h):
        d = math.hypot(x - (w - 1) / 2, y - (h - 1) / 2) / (w / 2)
        if d < 0.36:
            return rgb("#1a0f0a")
        if d > 1.02:
            return rgb("#f4ead2")
        return (rgb("#fff3b8") if d < 0.52 else rgb("#ffb52e") if (int(math.atan2(y - h / 2, x - w / 2) * 5)) % 2 else rgb("#ff8a1e")), True
    m.box("iris", (-4, -4, -0.6), (8, 8, 1), NOON, 0, lambda f, x, y, w, h: iris(f, x, y, w, h) if f == "front" else rgb("#c96f1e"))
    for name, y, tilt in (("lid_up", -8, 38), ("lid_low", 0, -46)):
        m.bone(name, "body", (0, 0, 0), (-tilt, 0, 0))
        m.box(name, (-7.5, y, -8), (15, 8, 9), GOLD_DARK if y else TERRACOTTA, 0, lambda f, x, y, w, h: rgb("#f0c86a") if (y >= h - 2 if tilt > 0 else y < 2) and f == "front" else rgb("#6e4a1c") if y % 5 == 0 else None)
    for i, x in enumerate((-5, 0, 5)):
        parent = "body"
        for k in range(1):
            n = m.bone(f"tail_{i}", parent, (x, 9 + (x == 0) * 1.5, 0))
            for c in range(5 if x == 0 else 3):
                m.box(n, (-1 if c % 2 else -0.5, c * 2.6, -0.5 if c % 2 else -1), (2 if c % 2 else 1, 3, 1 if c % 2 else 2), GOLD_DARK)
            m.box(n, (-1.5, (5 if x == 0 else 3) * 2.6, -1.5), (3, 3, 3), TERRACOTTA)
    m.save()


def sphinx_aveugle():
    """Une statue de guetteur : corps de lion, visage lisse sous un bandeau d'or, et des oreilles immenses, les seules qui servent."""
    m = Model("sphinx_aveugle", "sphinx", 384, 93)

    def stone(seed, bands=0):
        r = random.Random(seed)
        lines = [(r.uniform(0, 60), r.uniform(-1, 1)) for _ in range(4)]

        def paint(face, x, y, w, h):
            for u, k in lines:
                if abs(x - u % (w + 1) - (y - h / 2) * k + math.sin(y * 0.9 + u) * 1.2) < 0.5:
                    return rgb("#8f7342")
            if bands and face != "top" and y % bands == 0:
                return rgb("#c4a86c")
            return rgb("#e9d7a4") if y < 2 and face not in ("top", "bottom") else None
        return paint

    def striped(face, x, y, w, h):
        return rgb("#28527a") if (y if face not in ("top", "bottom") else x) % 6 < 3 else None
    m.bone("root")
    m.bone("body", "root", (0, 0, 2))
    m.box("body", (-12, -13, -18), (24, 21, 18), SAND, 0, stone(1, 7))
    m.box("body", (-10, -11, -21), (20, 16, 4), SAND, 0, stone(2, 7))
    m.box("body", (-10, -11, 0), (20, 17, 14), SAND, 0, stone(3, 7))
    m.box("body", (-11, -12, 13), (22, 19, 11), SAND, 0, stone(4, 7))
    m.box("body", (-8, -15, -14), (16, 3, 30), SAND_DARK, 0, stone(5))
    m.box("body", (-11, -10, -22), (22, 5, 3), GOLD, 0, lambda f, x, y, w, h: rgb("#28527a") if x % 6 < 3 and 1 < y < h - 1 else None)   # le pectoral
    m.box("body", (-5, -6, -23), (10, 7, 3), GOLD, 0, lambda f, x, y, w, h: (rgb("#ffe48a"), True) if f == "front" and math.hypot(x - w / 2, y - h / 2) < h * 0.3 else None)
    for side, s in (("r", -1), ("l", 1)):
        def at(a, w):
            return -a - w if s < 0 else a
        f = m.bone("fore_" + side, "body", (s * 8, 4, -13))
        m.box(f, (-4.5, -5, -5), (9, 15, 10), SAND, 0, stone(6 + s))
        p = m.bone("paw_" + side, f, (0, 9, 0))
        m.box(p, (-4, 0, -4), (8, 9, 8), SAND_DARK, 0, stone(9 + s))
        m.box(p, (-5, 6, -11), (10, 5, 15), SAND, 0, stone(12 + s))
        for c in (-4, -1, 2):
            m.box(p, (c, 8, -13), (2, 3, 3), GOLD)
        h = m.bone("hind_" + side, "body", (s * 9, 0, 18))
        m.box(h, (-4.5, -5, -7), (9, 17, 13), SAND, 0, stone(15 + s))
        m.box(h, (-3.5, 11, 0), (7, 8, 7), SAND_DARK)
        m.box(h, (-4, 17, -7), (8, 5, 13), SAND, 0, stone(18 + s))
        w = m.bone("wing_" + side, "body", (s * 9, -12, -8), (-12, s * 8, s * 14))
        for i in range(5):                                                       # une aile de pierre, plume par plume
            m.box(w, (at(1 + i * 0.4, 3), -5 + i * 3, 2 + i), (3, 4, 24 - i * 3), SAND_DARK if i % 2 else SAND, 0, lambda f, x, y, w, h, i=i: rgb("#28527a") if x > w - 5 and f in ("left", "right") else rgb("#d9a441") if y == 0 else None)
        m.box(w, (at(0, 5), -6, -3), (5, 14, 7), SAND, 0, stone(21 + s))
    m.bone("head", "body", (0, -11, -17))
    m.box("head", (-5, -5, -6), (10, 9, 9), SAND_DARK, 0, stone(30))             # le cou
    m.box("head", (-8, -21, -12), (16, 17, 15), SAND, 0, stone(31))
    m.box("head", (-9, -24, -11), (18, 5, 16), GOLD, 0, striped)                  # la coiffe
    m.box("head", (-7, -26, -8), (14, 3, 12), GOLD, 0, striped)
    m.box("head", (-9, -20, 1), (18, 15, 4), GOLD, 0, striped)
    m.box("head", (-8.6, -17, -13), (17, 5, 6), GOLD, 0, lambda f, x, y, w, h: rgb("#7a5220") if y in (0, h - 1) or (x + y) % 8 == 0 else None)   # le bandeau, à la place des yeux
    m.box("head", (-1.5, -14, -14), (3, 5, 3), SAND, 0, stone(33))
    m.box("head", (-3.5, -7.6, -12.6), (7, 1, 1), Material("#7a5f38", "stone", 0.08, 0.1))   # la bouche, fermée
    m.box("head", (-2, -5, -12), (4, 8, 3), GOLD, 0, striped)                     # la barbe tressée
    m.box("head", (-1.5, -29, -12), (3, 6, 3), GOLD)
    m.box("head", (-1, -31, -13), (2, 3, 2), NOON)
    for side, s in (("r", -1), ("l", 1)):
        def at(a, w):
            return -a - w if s < 0 else a
        e = m.bone("ear_" + side, "head", (s * 8, -20, -3), (0, s * -18, s * 34))
        dark = Material("#7a3c22", "stone", 0.08, 0.1)
        for y, wid in ((-4, 7), (-8, 9), (-12, 9), (-16, 7), (-20, 4)):
            m.box(e, (-wid // 2, y, 0), (wid, 4, 2), SAND, 0, stone(40 + y))
            if wid > 5:
                m.box(e, (-(wid - 4) // 2, y, -0.4), (wid - 4, 4, 1), dark, 0, lambda f, x, y, w, h: (rgb("#ffb52e"), True) if x == w // 2 and y % 3 == 0 else None)
        v = m.bone("veil_" + side, "head", (s * 9, -20, -4), (0, 0, s * -6))
        m.box(v, (at(-1, 4), 0, -4), (4, 18, 9), GOLD, 0, striped)
        m.box(v, (at(-0.5, 3), 17, -3), (3, 3, 7), GOLD_DARK)
    parent, at0 = "body", (0, -8, 23)
    for i in range(3):
        t = m.bone(f"tail_{i}", parent, at0, (-38 if i == 0 else 26, 0, 0))
        m.box(t, (-2 + i * 0.5, -2 + i * 0.5, 0), (4 - i, 4 - i, 12), SAND_DARK, 0, stone(50 + i))
        parent, at0 = t, (0, 0, 11)
    m.box("tail_2", (-2.5, -2.5, 10), (5, 5, 6), GOLD, 0, striped)
    m.save()


GRANITE = Material("#8b8f8e", "stone", 0.13, 0.35)
GRANITE_DARK = Material("#5f6466", "stone", 0.15, 0.3)
GRANITE_LIGHT = Material("#a9aca8", "stone", 0.1, 0.35)
GIANT_BONE = Material("#ece0c2", "stone", 0.07, 0.25)
CHAIN_IRON = Material("#4d525c", "metal", 0.14, 0.5)
CHAIN_LIGHT = Material("#767d89", "metal", 0.12, 0.5)
SPRUCE = Material("#6b4a2b", "wood", 0.18, 0.3)
SPRUCE_DARK = Material("#432c1a", "wood", 0.18, 0.25)
GIANT_SKIN = Material("#c9a88a", "skin", 0.08, 0.06)
SAILCLOTH = Material("#8a6a48", "cloth", 0.16, 0.12)
SAIL_BLUE = Material("#55708a", "cloth", 0.16, 0.12)
THATCH = Material("#c39a45", "hair", 0.2, 0.2)
THATCH_DARK = Material("#98732f", "hair", 0.2, 0.2)
IVORY_GLOW = "#ffe9b0"


def chiselled(seed, marks=0.5):
    """Pierre de statue : des coups de ciseau, et quelques veines d'ivoire."""
    r, cut = random.Random(seed), {}

    def paint(face, x, y, w, h):
        k = cut.setdefault((face, (x + y) // 5, y // 7), r.random())
        if (x + y) % 5 == 0 and k < marks:
            return rgb("#6c7172")
        return rgb("#b4b7b2") if (x + y) % 5 == 1 and k < marks * 0.6 else None
    return paint


def main_perdue():
    """La main d'une statue, cassée au poignet. Dos de pierre ; la paume a ses lignes, et elles luisent."""
    m = Model("main_perdue", "palm", 128, 101)
    m.under = 0.95
    p = chiselled(1)

    def palm(face, x, y, w, h):
        if face != "bottom":
            return p(face, x, y, w, h)
        u, v = x / w, y / h                                                      # la ligne de vie, de tête, de cœur
        for line in (abs(math.hypot(u - 0.05, v - 0.95) - 0.62), abs(v - 0.5 - 0.25 * (u - 0.5) ** 2 * 4 + 0.1), abs(v - 0.25 - 0.2 * u)):
            if line < 0.035:
                return rgb(IVORY_GLOW), True
        return rgb("#cdb9a0")
    m.bone("root")
    m.bone("hand", "root", (0, 13, 3))
    m.box("hand", (-9, -4, -9), (18, 7, 15), GRANITE, 0, palm)
    m.box("hand", (-8, -5.5, -7), (16, 2, 12), GRANITE_LIGHT, 0, p)
    m.box("hand", (-6, -4.5, 5), (12, 8, 7), GRANITE, 0, p)                       # le poignet
    m.box("hand", (-7, -5.5, 11), (14, 10, 4), CHAIN_IRON)                        # un bracelet de fer
    m.box("hand", (-5, -4, 14), (10, 7, 4), GRANITE_DARK, 0, p)
    m.box("hand", (-2, -2, 17), (4, 4, 5), GIANT_BONE)                            # l'os
    m.box("hand", (-1, -1, 21), (2, 2, 2), GIANT_BONE)
    m.bone("shackle", "hand", (8, 0, 13), (0, 0, -20))
    m.box("shackle", (-1, 0, -2), (2, 5, 4), CHAIN_IRON)
    m.box("shackle", (-2, 4, -1), (4, 5, 2), CHAIN_LIGHT)
    m.box("shackle", (-1, 8, -2), (2, 5, 4), CHAIN_IRON)
    for i in range(4):
        long = (11, 13, 12, 9)[i]
        x = -6.8 + i * 4.5
        f = m.bone(f"finger_{i}", "hand", (x, -1, -8), (-32, (9, 3, -3, -9)[i], 0))
        m.box(f, (-2, -2, -long), (4, 5, long + 1), GRANITE, 0, p)
        m.box(f, (-2.5, -2.6, -long - 1), (5, 5, 3), GRANITE_LIGHT, 0, p)         # la jointure
        t = m.bone(f"tip_{i}", f, (0, 0, -long), (92, 0, 0))
        m.box(t, (-1.8, -1.5, -(long + 4)), (4, 4, long + 4), GRANITE, -0.1, p)
        m.box(t, (-1.5, -2.2, -(long + 5)), (3, 1, 5), GIANT_BONE)                # l'ongle
    t = m.bone("finger_4", "hand", (-9, 1, 1), (8, 62, 0))
    m.box(t, (-2.5, -2, -9), (5, 5, 10), GRANITE, 0, p)
    u = m.bone("tip_4", t, (0, 0, -8), (45, -22, 0))
    m.box(u, (-2, -1.5, -9), (4, 4, 9), GRANITE, 0, p)
    m.box(u, (-1.5, -2.2, -10), (3, 1, 5), GIANT_BONE)
    m.save()


def porte_chaines():
    """Un porteur du grand pont : un corps de chaîne enroulée, et pour tête un maillon où pend un cadenas."""
    m = Model("porte_chaines", "hauler", 192, 102)

    def coil(face, x, y, w, h):
        """Des maillons couchés, un rang sur deux."""
        if face in ("top", "bottom"):
            return rgb("#2b2f36") if (x // 4 + y // 4) % 2 else None
        row, k = y // 6, (x + (y // 6) * 5) % 12
        if y % 6 == 0:
            return rgb("#22252b")
        return rgb("#8b93a0") if k < 7 and y % 6 in (1, 5) or k in (0, 6) else rgb("#2b2f36") if k < 7 else rgb("#5b616c") if row % 2 else None

    def lock(face, x, y, w, h):
        if face != "front":
            return None
        cx = abs(x + 0.5 - w / 2)
        if math.hypot(cx, y - h * 0.36) < w * 0.17 or cx < w * 0.08 + (y - h * 0.4) * 0.12 and h * 0.4 < y < h * 0.8:
            return rgb(IVORY_GLOW), True
        return rgb("#8a6a2c") if min(x, y, w - 1 - x, h - 1 - y) < 2 else None
    brass = Material("#c39a45", "metal", 0.12, 0.4)
    m.bone("root")
    for side, s in (("r", -1), ("l", 1)):
        g = m.bone("leg_" + side, "root", (s * 4, 14, 1))
        m.box(g, (-2.5, 0, -2.5), (5, 8, 5), GRANITE_DARK, 0, chiselled(3))
        m.box(g, (-3.5, 7, -5), (7, 3, 8), GRANITE, 0, chiselled(4))
    m.bone("body", "root", (0, 15, 1), (14, 0, 0))
    for i, (w, h) in enumerate(((14, 5), (17, 5), (19, 5), (17, 4), (13, 3))):    # des tours de chaîne, posés l'un sur l'autre
        n = m.bone(f"coil_{i}", "body", (((0, 0.8, -0.6, 0.7, 0)[i]), (0, -4.6, -9.4, -14, -17.6)[i], 0), (0, (0, 9, -7, 12, 0)[i], (0, 3, -3, 2, 0)[i]))
        m.box(n, (-w / 2, -h, -w / 2 + 1.5), (w, h, w - 3), CHAIN_IRON, 0, coil)
    m.box("body", (-4, -26, 9), (8, 25, 2), SPRUCE_DARK)                         # la planche où l'on accroche sa charge
    m.bone("head", "body", (0, -20, -2), (-4, 0, 0))
    m.box("head", (-9, -21, -2.5), (18, 5, 5), CHAIN_LIGHT, 0)
    m.box("head", (-9, -4, -2.5), (18, 5, 5), CHAIN_LIGHT, 0)
    for s in (-1, 1):
        m.box("head", (s * 7.5 - 2.5, -17, -2.5), (5, 14, 5), CHAIN_LIGHT)
        m.box("head", (s * 7.5 - 3, -12, -3), (6, 4, 6), CHAIN_IRON)
    m.bone("lock", "head", (0, -16, 0))
    m.box("lock", (-2.5, 0, -0.5), (1, 5, 1), CHAIN_IRON)
    m.box("lock", (1.5, 0, -0.5), (1, 5, 1), CHAIN_IRON)
    m.box("lock", (-2.5, -1, -0.5), (5, 1, 1), CHAIN_IRON)
    m.box("lock", (-4, 4, -2), (8, 8, 4), brass, 0, lock)
    for side, s in (("r", -1), ("l", 1)):
        a = m.bone("arm_" + side, "body", (s * 10, -15, -1), (0, 0, s * -8))
        m.box(a, (-3, -3, -3), (6, 6, 6), CHAIN_IRON, 0, coil)
        m.box(a, (-2, 2, -2), (4, 9, 4), GRANITE_DARK, 0, chiselled(5))
        f = m.bone("fore_" + side, a, (0, 10, 0), (-24, 0, 0))
        m.box(f, (-2.5, 0, -2.5), (5, 9, 5), GRANITE, 0, chiselled(6))
        m.box(f, (-3, 7, -3), (6, 3, 6), CHAIN_IRON)
        m.box(f, (-3, 10, -3), (6, 5, 6), GRANITE, 0, chiselled(7))
    m.bone("anchor", "fore_l", (0, 14, 0))                                        # à gauche, trois maillons qui traînent
    m.box("anchor", (-1, 0, -2.5), (2, 6, 5), CHAIN_LIGHT)
    m.box("anchor", (-2.5, 5, -1), (5, 6, 2), CHAIN_IRON)
    m.bone("hook", "fore_r", (0, 14, 0))
    m.box("hook", (-1, 0, -1), (2, 6, 2), CHAIN_LIGHT)
    m.box("hook", (-1, 5, -5), (2, 2, 5), CHAIN_LIGHT)
    m.box("hook", (-1, 1, -6), (2, 5, 2), GIANT_BONE)
    m.bone("chain", "root", (-6, 5, -9))                                          # la chaîne lancée : un maillon par demi-bloc
    for i in range(22):
        n = m.bone(f"link_{i}", "chain", (0, 0, -i * 8))
        if i % 2:
            m.box(n, (-2.5, -0.5, -9), (1, 1, 10), CHAIN_LIGHT)
            m.box(n, (1.5, -0.5, -9), (1, 1, 10), CHAIN_LIGHT)
            m.box(n, (-1.5, -0.5, -9), (3, 1, 1), CHAIN_IRON)
            m.box(n, (-1.5, -0.5, 0), (3, 1, 1), CHAIN_IRON)
        else:
            m.box(n, (-0.5, -2.5, -9), (1, 1, 10), CHAIN_LIGHT)
            m.box(n, (-0.5, 1.5, -9), (1, 1, 10), CHAIN_LIGHT)
            m.box(n, (-0.5, -1.5, -9), (1, 3, 1), CHAIN_IRON)
            m.box(n, (-0.5, -1.5, 0), (1, 3, 1), CHAIN_IRON)
    m.save()


def orphelin():
    """Un enfant de géant, dix blocs. Une tunique de voiles recousues, une barque pour soulier, et sa maison au bout d'une chaîne."""
    m = Model("orphelin", "child", 512, 103)
    m.under = 0.75
    r = random.Random(103)
    tone = {}

    def sewn(face, x, y, w, h):
        """Des voiles rapiécées, cousues à gros points."""
        i, j = x // 26, (y + (x // 26) * 9) // 30
        k = tone.setdefault((face, w, i, j), r.randrange(4))
        ex, ey = x % 26, (y + i * 9) % 30
        if ex < 2 or ey < 2:
            return rgb("#e9dcc0") if (ex < 1 or ey < 1) and (x + y) % 6 < 3 else rgb("#4a3520")
        return (None, rgb("#9c7d58"), rgb("#6f7f86"), None)[k]

    def visage(face, x, y, w, h):
        if face != "front":
            return None
        u, v = (x + 0.5) / w * 2 - 1, (y + 0.5) / h
        a = abs(u)
        if (a - 0.48) ** 2 / 0.036 + (v - 0.47) ** 2 / 0.021 < 1:                 # de grands yeux, et l'ivoire au fond
            if (u - (0.42 if u > 0 else -0.54)) ** 2 / 0.004 + (v - 0.42) ** 2 / 0.0022 < 1:
                return rgb("#fff7dc"), True
            return rgb("#2a2018") if (a - 0.48) ** 2 / 0.026 + (v - 0.48) ** 2 / 0.016 < 1 else rgb("#f3ead6")
        if 0.4 < a < 0.56 and 0.62 < v < 0.9:
            return rgb("#a9d8e6")                                                 # deux traces de larmes, jamais essuyées
        if abs(v - 0.27 - a * 0.1) < 0.02 and 0.28 < a < 0.7:
            return rgb("#98732f")                                                 # les sourcils, inquiets
        if (a - 0.72) ** 2 / 0.02 + (v - 0.68) ** 2 / 0.006 < 1:
            return rgb("#d98c78")
        if a < 0.2 and abs(v - 0.8 - u * u * 0.9) < 0.018:
            return rgb("#7a4436")
        return rgb("#b98f72") if a < 0.08 and 0.56 < v < 0.66 else None

    def knee(face, x, y, w, h):
        """Le genou écorché : rouge, et l'os qui luit au milieu ; c'est là qu'il faut viser."""
        d = math.hypot((x + 0.5) / w - 0.5, ((y + 0.5) / h - 0.5) * h / w)
        if face in ("top", "bottom"):
            return None
        if d < 0.16 + (x * 7 + y * 5) % 5 * 0.012:
            return rgb(IVORY_GLOW), True
        return rgb("#c8402f") if d < 0.34 + (x * 5 + y * 3) % 7 * 0.012 else None

    def planks(face, x, y, w, h):
        return rgb("#2f1e11") if y % 10 == 0 or (x + y // 10 * 17) % 34 == 0 and face != "top" else None

    def facade(face, x, y, w, h):
        """La petite maison : chaux, colombages, fenêtres encore éclairées."""
        if face in ("top", "bottom"):
            return rgb("#432c1a")
        if x < 3 or x > w - 4 or y < 3 or y > h - 4 or abs(y - h * 0.5) < 1.5:
            return rgb("#5a3a20")
        q = x % (w // 2)
        for top in (0.12, 0.6):
            if h * top < y < h * (top + 0.26) and w * 0.14 < q < w * 0.34:
                return rgb("#5a3a20") if abs(q - w * 0.24) < 1 else (rgb("#ffcf6b"), True)
        return rgb("#e6dfcf")

    def tiles(face, x, y, w, h):
        return rgb("#4a2c18") if y % 6 == 0 or (x + (y // 6) * 4) % 8 == 0 else None

    def straw(face, x, y, w, h):
        return rgb("#e0bd6c") if (x * 3 + y // 11) % 9 == 0 else rgb("#8a6526") if (x * 5 + y // 9) % 13 == 0 else None
    m.bone("root")
    for side, s in (("r", -1), ("l", 1)):
        g = m.bone("leg_" + side, "root", (s * 11, -30, 0))
        m.box(g, (-8, 0, -8), (16, 25, 16), GIANT_SKIN)
        q = m.bone("shin_" + side, g, (0, 24, 0))
        m.box(q, (-8.5, -5, -9.5), (17, 12, 10), GIANT_SKIN, 0, knee)
        m.box(q, (-7, 0, -7), (14, 27, 14), GIANT_SKIN)
        if s < 0:                                                                 # une barque en guise de soulier
            m.box(q, (-10, 24, -18), (20, 3, 28), SPRUCE_DARK, 0, planks)
            m.box(q, (-10, 18, -18), (2, 7, 28), SPRUCE, 0, planks)
            m.box(q, (8, 18, -18), (2, 7, 28), SPRUCE, 0, planks)
            m.box(q, (-8, 18, 8), (16, 7, 2), SPRUCE, 0, planks)
            m.box(q, (-8, 18, -20), (16, 7, 3), SPRUCE, 0, planks)
            m.box(q, (-5, 14, -22), (10, 9, 3), SPRUCE_DARK, 0, planks)
            m.box(q, (-9, 15, -4), (18, 2, 2), CHAIN_LIGHT)                       # le lacet : une chaîne
            m.box(q, (-9, 15, 2), (18, 2, 2), CHAIN_LIGHT)
        else:                                                                     # l'autre pied est nu
            m.box(q, (-8, 22, -14), (16, 5, 22), GIANT_SKIN)
            for i in range(5):
                m.box(q, (-8 + i * 3.3, 23, -17), (3, 4, 4), GIANT_SKIN)
    m.bone("body", "root", (0, -30, 0))
    m.box("body", (-21, -9, -13), (42, 14, 26), SAILCLOTH, 0.6, sewn)             # l'ourlet
    m.box("body", (-19, -50, -12), (38, 48, 24), SAILCLOTH, 0, sewn)
    m.box("body", (-22, -53, -11), (44, 13, 22), SAIL_BLUE, 0, sewn)
    for i in range(7):                                                            # une ceinture de maillons
        m.box("body", (-20 + i * 5.8, -14, -14), (5, 4, 2), CHAIN_LIGHT if i % 2 else CHAIN_IRON)
    m.box("body", (-5, -34, -13.5), (10, 10, 2), SPRUCE, 0, planks)               # un bouton : une trappe
    m.box("body", (-1, -30, -14.5), (2, 2, 1), CHAIN_LIGHT)
    m.bone("head", "body", (0, -52, 0))
    m.box("head", (-20, -38, -18), (40, 38, 35), GIANT_SKIN, 0, visage)
    m.box("head", (-3, -14, -21), (6, 5, 4), GIANT_SKIN)
    for s in (-1, 1):
        m.box("head", (s * 21 - 2, -22, -4), (4, 9, 7), GIANT_SKIN)
    m.box("head", (-22, -45, -20), (44, 10, 39), THATCH, 0, straw)
    m.box("head", (-22, -37, 0), (44, 24, 19), THATCH, 0.2, straw)
    m.box("head", (-17, -49, -15), (34, 5, 30), THATCH_DARK, 0, straw)
    for i, (x, y, z, a, b, w, h) in enumerate(((-16, -36, -20, 10, 14, 10, 9), (-5, -36, -21, 14, -6, 12, 7), (8, -36, -20, 8, -16, 11, 10), (-8, -48, 2, -18, -20, 9, 13), (6, -48, 6, -26, 24, 9, 15), (-20, -30, 10, 0, 22, 8, 20), (20, -30, 10, 0, -22, 8, 20))):
        t = m.bone(f"lock_{i}", "head", (x, y, z), (a, 0, b))                     # des mèches de chaume, jamais peignées
        up = i in (3, 4)
        m.box(t, (-w / 2, -h if up else 0, -3), (w, h, 6), THATCH if i % 2 else THATCH_DARK, 0, straw)
    m.bone("nest", "head", (10, -49, -6))                                         # un nid qu'il n'ose pas déranger
    m.box("nest", (-5, -3, -5), (10, 3, 10), SPRUCE_DARK, 0, straw)
    for x, z in ((-2, -1), (1, 1)):
        m.box("nest", (x, -5, z), (3, 3, 3), GIANT_BONE)
    for side, s in (("r", -1), ("l", 1)):
        a = m.bone("arm_" + side, "body", (s * 24, -46, 0), (0, 0, s * -5))
        m.box(a, (-7, -5, -7), (14, 19, 14), SAIL_BLUE, 0, sewn)
        m.box(a, (-5.5, 12, -5.5), (11, 10, 11), GIANT_SKIN)
        f = m.bone("fore_" + side, a, (0, 21, 0), (-10, 0, 0))
        m.box(f, (-5, 0, -5), (10, 17, 10), GIANT_SKIN)
        m.box(f, (-6, 16, -6), (12, 9, 12), GIANT_SKIN)
        for i in range(3):
            m.box(f, (-6 + i * 4.2, 24, -6), (3, 5, 5), GIANT_SKIN)
        m.box(f, (-s * 6 - 2, 18, -8), (4, 8, 4), GIANT_SKIN)
    m.bone("rock", "fore_r", (0, 33, -2))
    stone = chiselled(9, 0.7)
    m.box("rock", (-13, -11, -13), (26, 22, 26), GRANITE, 0, stone)
    m.box("rock", (-10, -14, -10), (20, 28, 20), GRANITE_DARK, 0, stone)
    m.bone("leash", "fore_l", (0, 27, 0), (0, 0, 0))                              # sa maison à traîner
    for i in range(3):
        m.box("leash", (-1 if i % 2 else -2.5, i * 6, -2.5 if i % 2 else -1), (2 if i % 2 else 5, 8, 5 if i % 2 else 2), CHAIN_LIGHT)
    m.bone("house", "leash", (0, 19, 0), (0, 24, 0))
    m.box("house", (-10, 9, -8), (20, 18, 16), Material("#e6dfcf", "stone", 0.05, 0.1), 0, facade)
    m.box("house", (-11, 26, -9), (22, 2, 18), GRANITE_DARK)
    for i in range(5):
        m.box("house", (-12, 7 - i * 2.4, -10 + i * 2), (24, 3, 20 - i * 4), SPRUCE, 0, tiles)
    m.box("house", (4, -6, 1), (4, 9, 4), GRANITE_DARK)
    for x in (-13, 10):
        for z in (-6, 2):
            m.box("house", (x, 24, z), (3, 6, 6), SPRUCE_DARK, 0, planks)
    m.save()


def rocher():
    """La balle de l'Orphelin."""
    m = Model("rocher", "ball", 160, 104)
    p = chiselled(9, 0.7)
    m.bone("root")
    m.bone("ball", "root", (0, 10, 0))
    m.box("ball", (-13, -11, -13), (26, 22, 26), GRANITE, 0, p)
    m.box("ball", (-10, -14, -10), (20, 28, 20), GRANITE_DARK, 0, p)
    m.save()


PAPER = Material("#ece0c2", "cloth", 0.05, 0.12)
PAPER_OLD = Material("#d3c094", "cloth", 0.08, 0.15)
INKY = Material("#17141f", "stone", 0.12, 0.35)
BINDING = Material("#5a2632", "leather", 0.14, 0.25)
BRASS = Material("#c49a45", "metal", 0.1, 0.4)
MAGE_INK = "#a678ff"
RED_INK = "#d8263a"


def written(seed, torn=0.2, margin=True):
    """Une page manuscrite : des lignes de mots, une marge rouge, un bord déchiré, et parfois une lettre qui luit."""
    r, words, cuts = random.Random(seed), {}, {}

    def paint(face, x, y, w, h):
        if face not in ("front", "back") or min(w, h) < 6:
            return rgb("#c9b78c") if (x + y) % 3 == 0 else None
        if y >= h - 1 - cuts.setdefault(x // 2, r.random() * h * torn):
            return rgb("#a98f5e")
        if margin and x == max(2, w // 7):
            return rgb("#c0705e")
        if y % 4 == 2 and w // 6 < x < w - 2 and 2 < y < h - 3:
            k = words.setdefault((face, y, x // 3), r.random())
            if k < 0.05:
                return rgb(MAGE_INK), True
            return rgb("#3a3142") if k < 0.74 else None
        return None
    return paint


def feuille_folle():
    """Une nuée de pages arrachées. Forme 0 : éparses, elles tournent autour de rien ; 1 : pliées ensemble en un oiseau de papier, le bec en avant."""
    m = Model("feuille_folle", "pages", 128, 101)
    m.under = 0.75
    r = random.Random(101)

    def stare(face, x, y, w, h):
        """La seule page qui regarde : deux pâtés d'encre qui ont coulé."""
        if face == "front":
            for cx, k in ((w * 0.3, 1), (w * 0.7, 1.15)):
                if math.hypot(x - cx, (y - h * 0.34) / 1.2) < w * 0.115 * k:
                    return (rgb(MAGE_INK), True) if math.hypot(x - cx, y - h * 0.34) < w * 0.045 else rgb("#120e18")
                if abs(x - cx) < 1 and h * 0.34 < y < h * (0.62 if k > 1 else 0.54):
                    return rgb("#120e18")
        return written(5, 0.12)(face, x, y, w, h)
    m.bone("root")
    s = m.bone("form_0_swirl", "root", (0, 24, 0))
    f = m.bone("face", s, (0, -21, -3), (-6, 0, 5))
    m.box(f, (-5, -7, 0), (10, 13, 1), PAPER, -0.3, stare)
    for i in range(18):                                                           # une vis qui s'ouvre vers le haut
        y = -3 - i * 1.65
        out = 2.5 + (i / 17) * 6.5
        n = m.bone(f"leaf_{i}", s, (0, round(y, 2), 0), (0, i * 67 % 360, 0))
        k = m.bone(f"sheet_{i}", n, (0, 0, round(-out, 2)), (r.randint(-28, 28), r.randint(-24, 24), r.randint(-35, 35)))
        w, h = (r.choice((3, 4)), r.choice((4, 5))) if i < 6 else (r.choice((5, 6, 7)), r.choice((7, 8, 9)))
        m.box(k, (-w / 2, -h / 2, 0), (w, h, 1), PAPER if i % 3 else PAPER_OLD, -0.32, written(20 + i, 0.3, i % 2 == 0))
    b = m.bone("form_1_bird", "root", (0, 12, 0))
    crease = lambda seed: written(seed, 0.05, False)
    m.box(b, (-1, -2, -9), (2, 4, 18), PAPER_OLD, -0.2, crease(60))               # la quille
    k = m.bone("beak", b, (0, -1, -8), (14, 0, 0))
    m.box(k, (-1.5, -2, -5), (3, 3, 6), PAPER, 0, None)
    m.box(k, (-0.5, -1.5, -10), (1, 2, 6), INKY)                                  # le bec trempé dans l'encre
    for q in (-1, 1):
        m.box(k, (q * 1.6 - 0.5, -1.6, -3), (1, 1, 1), Material(MAGE_INK, glow=True), 0.15)
    t = m.bone("tail", b, (0, -1, 8), (-32, 0, 0))
    m.box(t, (-3, -0.5, 0), (6, 1, 9), PAPER, -0.25, None)
    m.box(t, (-0.5, -5, 1), (1, 5, 7), PAPER_OLD, -0.25, crease(61))
    for side, q in (("r", -1), ("l", 1)):                                         # chaque aile : trois feuilles qui se recouvrent
        a = m.bone("wing_" + side, b, (q * 0.8, -1, -4), (0, q * -10, 0))
        for i, (length, deep) in enumerate(((8, 11), (7, 9), (6, 6))):
            m.box(a, ((-length - i * 6 if q < 0 else i * 6), -0.5 - i * 0.12, -1 + i * 2.2), (length, 1, deep), PAPER if i % 2 == 0 else PAPER_OLD, -0.28,
                  lambda fa, x, y, w, h, i=i: rgb("#4a4052") if fa in ("top", "bottom") and y % 5 == 3 and x % 7 and 2 < x < w - 2 else rgb("#b79c68") if fa in ("top", "bottom") and y == h - 1 else None)
    m.save()


def correcteur():
    """Un encrier à pattes de plume, un binocle, et une plume rouge plus haute que lui. Il ne lit que les fautes."""
    m = Model("correcteur", "corrector", 160, 102)
    GLASS = Material("#2a3342", "metal", 0.08, 0.55)
    STEEL = Material("#8f95a3", "metal", 0.1, 0.5)
    QUILL = Material("#b01f33", "hair", 0.14, 0.2)

    def level(face, x, y, w, h):
        """Le verre : l'encre rouge jusqu'aux deux tiers, et l'étiquette raturée."""
        if face in ("top", "bottom"):
            return None
        if face == "front" and w * 0.2 < x < w * 0.8 and h * 0.42 < y < h * 0.84:
            u, v = x / w, y / h
            if abs((u - 0.2) / 0.6 - (0.84 - v) / 0.42) < 0.07:
                return rgb(RED_INK), True
            return rgb("#40364a") if y % 4 == 1 and w * 0.28 < x < w * 0.72 else rgb("#e6d8b4")
        if x in (2, 3) and y > 3:
            return rgb("#93a8c2")
        if y > h * 0.34 + math.sin(x * 0.6) * 0.8:
            return rgb("#8d1526") if (x * 3 + y * 5) % 11 else rgb("#c02138")
        return None
    m.bone("root")
    m.bone("body", "root", (0, 13, 0))
    m.box("body", (-6, -8, -5), (12, 13, 10), GLASS, 0, level)
    m.box("body", (-7, 3, -6), (14, 2, 12), BRASS)
    m.box("body", (-5, -10, -4), (10, 2, 8), GLASS)
    m.bone("head", "body", (0, -10, 0))
    m.box("head", (-3, -4, -3), (6, 4, 6), GLASS)
    m.box("head", (-4, -6, -4), (8, 2, 8), BRASS)
    m.box("head", (-3, -7, -3), (6, 1, 6), INKY, 0, lambda f, x, y, w, h: (rgb(RED_INK), True) if f == "top" else None)
    lens = lambda f, x, y, w, h: ((rgb("#fff6dc"), True) if math.hypot(x - w / 2 + 0.5, y - h / 2 + 0.5) < w * 0.33 and not (abs(x - w * 0.5) < 1.2 and abs(y - h * 0.55) < 1.6)
                                  else rgb("#2a1210") if math.hypot(x - w / 2 + 0.5, y - h / 2 + 0.5) < w * 0.33 else None) if f == "front" else None
    m.bone("specs", "head", (0, -2, -5))
    for q in (-1, 1):                                                             # le binocle, trop grand
        m.box("specs", (q * 3.4 - 2.5, -3, -1), (5, 5, 1), BRASS, 0.2, lens)
        e = m.bone("brow_" + ("r" if q < 0 else "l"), "specs", (q * 3.4, -4, -1.2), (0, 0, q * -18))
        m.box(e, (-3, -1, -0.5), (6, 1, 1), INKY)
        m.box("specs", (q * 6 - 0.5, -1.5, -0.5), (1, 1, 5), BRASS)
    m.box("specs", (-1, -2, -1), (2, 1, 1), BRASS)
    for i, (x, z, yaw) in enumerate(((-4, -3, 40), (4, -3, -40), (0, 4, 180))):   # trois pattes, trois plumes d'acier
        l = m.bone(f"leg_{i}", "root", (x, 17, z), (16, yaw, 0))
        m.box(l, (-1, -1, -1), (2, 3, 2), BRASS)
        m.box(l, (-1.5, 2, -0.5), (3, 3, 1), STEEL)
        m.box(l, (-1, 5, -0.5), (2, 1, 1), STEEL)
        m.box(l, (-0.5, 5, -0.5), (1, 3, 1), INKY)
    for side, q in (("r", -1), ("l", 1)):
        a = m.bone("arm_" + side, "body", (q * 6.6, -6, -1))
        m.box(a, (-1, -1, -1), (2, 9, 2), INKY)
        m.box(a, (-1.5, -1.5, -1.5), (3, 3, 3), BRASS)
        f = m.bone("fore_" + side, a, (0, 8, 0))
        m.box(f, (-1, 0, -1), (2, 8, 2), INKY)
        m.box(f, (-1.5, 6, -1.5), (3, 2, 3), Material("#e6d8b4", "cloth"))        # la manchette de lustrine
        m.box(f, (-1.5, 8, -1.5), (3, 3, 3), INKY)
    m.bone("quill", "fore_r", (0, 9.5, 0), (90, 0, 0))                            # tenue comme une lance, la pointe en bas
    m.box("quill", (-0.5, -26, -0.5), (1, 36, 1), Material("#eadfc4", "wood", 0.1, 0.2))
    m.box("quill", (-1, 10, -0.5), (2, 4, 1), STEEL)
    m.box("quill", (-0.5, 13, -0.5), (1, 4, 1), Material(RED_INK, glow=True))
    for i, (w, y) in enumerate(((2, -8), (4, -12), (5, -16), (5, -20), (4, -24), (3, -28), (1, -31))):
        for q in (-1, 1):
            b = m.bone(f"vane_{i}_{'r' if q < 0 else 'l'}", "quill", (0, y + 4, 0), (0, 0, q * 14))
            m.box(b, (-w if q < 0 else 0, -4, -0.5), (w, 5, 1), QUILL, -0.12, lambda f, x, y, w, h: rgb("#e2566a") if (x + y) % 5 == 0 else None)
    m.box("fore_l", (-0.5, 9, -14), (1, 3, 16), Material("#c9a468", "wood", 0.1, 0.3), 0, lambda f, x, y, w, h: rgb("#3a2a1c") if f in ("left", "right") and x % 4 == 0 and y < 3 else None)   # la règle
    m.save()


def chapitre_manquant():
    """Un livre debout, ouvert, plus haut qu'une porte. Au milieu, les talons des pages arrachées font une bouche. Ce qu'il a copié s'y écrit."""
    m = Model("chapitre_manquant", "chapter", 384, 103)

    def tooled(face, x, y, w, h):
        """Le cuir : un filet doré, un losange, des griffures."""
        d = min(x, y, w - 1 - x, h - 1 - y)
        if face in ("front", "back") and w > 20:
            if d in (4, 5) or d == 8:
                return rgb("#c49a45")
            if abs(abs(x - w / 2) / 14 + abs(y - h / 2) / 26 - 1) < 0.07:
                return rgb("#c49a45")
            if (x * 5 + y * 3) % 71 == 0:
                return rgb("#35141c")
        return None

    def edge(face, x, y, w, h):
        """La tranche : le trait fin de chaque page."""
        return rgb("#b9a472") if (x if face in ("top", "bottom") else y) % 2 == 0 and face not in ("front", "back") else None
    m.bone("root")
    m.bone("body", "root", (0, -9, 4))
    m.box("body", (-3, -23, 0), (6, 46, 4), BINDING, 0, lambda f, x, y, w, h: rgb("#c49a45") if y % 18 in (0, 1, 2) else None)   # le dos et ses nerfs
    m.box("body", (-2, -21, -2), (4, 42, 2), Material("#2a1244", "stone", 0.1, 0), 0, lambda f, x, y, w, h: (rgb(MAGE_INK), True) if (x * 3 + y) % 9 < 2 and f == "front" else None)
    for side, q in (("r", -1), ("l", 1)):
        def at(a, w):
            return -a - w if q < 0 else a
        c = m.bone("cover_" + side, "body", (q * 3, 0, 2), (0, q * -20, 0))       # les plats s'ouvrent vers l'avant, comme deux ailes
        m.box(c, (at(0, 25), -24, -1), (25, 48, 3), BINDING, 0, tooled)
        for y in (-25, 19):
            m.box(c, (at(20, 6), y, -2), (6, 6, 5), BRASS)
        m.box(c, (at(24, 2), -4, -2), (2, 8, 5), BRASS)
        for i in range(4):                                                       # le bloc de pages, qui bâille
            p = m.bone(f"page_{side}{i}", "body", (q * 2.4, 0, 0.5 - i * 0.7), (0, q * (-26 - i * 11), 0))
            tall = 44 - i * 2
            m.box(p, (at(0, 22 - i), -tall / 2, -1), (22 - i, tall, 1 + (i == 0)), PAPER if i % 2 == 0 else PAPER_OLD, -0.15 * (i > 0), written(70 + i + 10 * q, 0.08 + 0.05 * i) if i else edge)
        for i in range(9):                                                       # les talons : des dents
            t = m.bone(f"stub_{side}{i}", "body", (q * 1.6, -19 + i * 4.7, -1.5), (0, q * (18 + i * 37 % 25), q * (i * 53 % 30 - 15)))
            m.box(t, (-1.5, -2, -(5 + i * 7 % 4)), (3, 4, 5 + i * 7 % 4), PAPER, -0.3, lambda f, x, y, w, h: rgb("#8f7a4c") if (x + y) % 4 == 0 else None)
        k = m.bone("clasp_" + side, "cover_" + side, (q * 25, 0, -1), (0, q * 30, 0))   # les fermoirs pendent : ils servent de mains
        m.box(k, (at(0, 8), -2, -1), (8, 4, 1), BINDING)
        m.box(k, (at(7, 4), -3, -2), (4, 6, 2), BRASS)
        m.box(k, (at(10, 3), -1, -2), (3, 2, 2), BRASS)
    m.box("body", (-10, 22, -5), (20, 3, 9), BINDING, 0, None)
    m.bone("ink", "root", (0, 13, 1))                                            # il tient debout sur ce qui a coulé de lui
    m.box("ink", (-5, 0, -4), (10, 7, 8), INKY)
    m.box("ink", (-3, 5, -3), (6, 5, 6), INKY)
    m.box("ink", (-7, 9, -6), (14, 2, 12), INKY)
    m.box("ink", (-10, 10, -8), (20, 1, 16), INKY, 0, lambda f, x, y, w, h: (rgb(MAGE_INK), True) if f == "top" and (x * 7 + y * 11) % 67 == 0 else None)
    for i in range(7):                                                            # des pages encore pendues par un fil
        a = math.radians(i * 360 / 7)
        h = m.bone(f"hem_{i}", "body", (round(math.sin(a) * 8, 2), 24, round(-math.cos(a) * 4, 2)), (-12, -i * 360 / 7, 0))
        m.box(h, (-4, 0, 0), (8, 8 + i * 5 % 4, 1), PAPER if i % 2 else PAPER_OLD, -0.3, written(90 + i, 0.4))
    last = "body"
    for i in range(6):                                                            # le signet : une langue rouge, trop longue
        last = m.bone(f"ribbon_{i}", last, (0, -18, -3) if i == 0 else (0, 8, 0), ((-34, 12, 10, 8, 6, 4)[i], 0, 0))
        m.box(last, (-2, 0, -0.5), (4, 9, 1), Material("#c0202f", "cloth", 0.12, 0.2), -0.1 - 0.02 * i)
    for i, c in enumerate(("#ff8a2e", "#6fd0ff", "#7df0a0", "#ffe066", "#c07cff")):   # la lettrine : la couleur du dernier sort copié
        k = m.bone(f"form_{i + 1}_mark", "body", (0, -2, -13))
        g = m.bone(f"glyph_{i}", k)

        def letter(f, x, y, w, h, c=c, i=i):
            u, v = abs(x - w / 2 + 0.5) / w * 2, (y + 0.5) / h * 2 - 1
            d = math.hypot(u, v)
            on = 0.8 < d < 1 or (abs(u - (1 - v) * 0.3) < 0.13 and abs(v) < 0.6, abs(d - 0.45) < 0.13, abs(abs(v) - u * 0.8) < 0.13 and d < 0.7, abs(u - abs(v)) < 0.13 and d < 0.7 or u < 0.1 and abs(v) < 0.65, u < 0.12 and abs(v) < 0.7 or abs(v) < 0.12 and u < 0.6)[i]
            return (rgb(c), True) if on else rgb("#1c1526")
        m.box(g, (-6, -6, -0.5), (12, 12, 1), INKY, 0, letter)
        for q in (0, 90, 180, 270):
            z = m.bone(f"spike_{i}_{q}", g, (0, 0, 0), (0, 0, q + 45))
            m.box(z, (-1, -10, -0.5), (2, 3, 1), Material(c, glow=True))
    m.save()


CINDER = Material("#4a4946", "metal", 0.16, 0.5)
CINDER_DARK = Material("#2f2e2d", "metal", 0.16, 0.4)
CINDER_LIGHT = Material("#6b6963", "metal", 0.14, 0.5)
RUST = Material("#8a4a26", "stone", 0.24, 0.25)
HOLLOW = Material("#0b0a0a", "stone", 0.05, 0)
MUD = Material("#5b4634", "stone", 0.22, 0.2)
MUD_DARK = Material("#3a2c21", "stone", 0.2, 0.15)
PLANK = Material("#7a5534", "wood", 0.2, 0.35)
PLANK_DARK = Material("#4a321e", "wood", 0.2, 0.25)
SACKING = Material("#a08c62", "cloth", 0.18, 0.2)
RAG = Material("#d8cdb2", "cloth", 0.14, 0.15)
GUNMETAL = Material("#5a564c", "metal", 0.14, 0.45)
CINDER_GLOW = "#ff8a3c"


def rusted(seed, much=0.35):
    """Des coulures de rouille, larges en haut, et quelques bosses de balles."""
    r, runs = random.Random(seed), {}

    def paint(face, x, y, w, h):
        k = runs.setdefault((face, w, h, x // 2), (r.random() < much, r.random() * h))
        if k[0] and y < k[1]:
            return rgb("#8a4a26") if (x + y) % 3 else rgb("#6b371c")
        d = runs.setdefault((face, w, h, "dent"), (r.randrange(max(1, w)), r.randrange(max(1, h))))
        q = math.hypot(x - d[0], y - d[1])
        return rgb("#1d1c1c") if q < 1.5 else rgb("#8f8c84") if q < 2.5 else None
    return paint


def casque_vide():
    """Une armure qui monte la garde. Rien entre les bottes et la cuirasse ; sous la visière, le noir, et un coquelicot."""
    m = Model("casque_vide", "helm", 256, 271)
    p = rusted(1)

    def visor(face, x, y, w, h):
        if face not in ("front", "back"):
            return p(face, x, y, w, h)
        if h * 0.2 < y < h * 0.36 and w * 0.12 < x < w * 0.88 and abs(x - w / 2 + 0.5) > 1.5:
            return rgb("#070707")                                                 # la fente, noire
        if h * 0.52 < y < h * 0.9 and x % 5 == 2 and y % 5 < 2 and w * 0.2 < x < w * 0.8:
            return rgb("#070707")
        if min(x, y, w - 1 - x, h - 1 - y) < 2:
            return rgb("#7d7a72")
        return p(face, x, y, w, h)

    def empty(face, x, y, w, h):
        return rgb("#0b0a0a")

    def cuirass(face, x, y, w, h):
        if face in ("bottom", "top"):
            return rgb("#0b0a0a") if min(x, y, w - 1 - x, h - 1 - y) > 1 else None
        if face == "front" and abs(x - w / 2 + 0.5) < 1:
            return rgb("#8f8c84")
        return p(face, x, y, w, h)
    m.bone("root")
    for side, s in (("r", -1), ("l", 1)):
        b = m.bone("boot_" + side, "root", (s * 5.5, 24, 0))
        m.box(b, (-3.5, -9, -3), (7, 8, 7), CINDER, 0, cuirass)
        m.box(b, (-4, -10, -3.5), (8, 2, 8), CINDER_LIGHT, 0, cuirass)
        m.box(b, (-4, -3, -7), (8, 3, 12), CINDER_DARK, 0, p)
    m.bone("body", "root", (0, 12, 0))
    m.box("body", (-8, -8, -5), (16, 9, 10), CINDER, 0, cuirass)
    m.box("body", (-9, 0, -6), (18, 2, 12), CINDER_DARK, 0, cuirass)
    m.box("body", (-6, -5, -6), (5, 4, 2), RUST)                                   # une pièce, d'une autre armure
    for s in (-1, 1):
        m.box("body", (s * 11 - 4, -9, -5), (8, 5, 10), CINDER_LIGHT, 0, p)
    m.bone("head", "body", (0, -8, 0))
    m.box("head", (-17, -9, -17), (34, 2, 34), CINDER_LIGHT, 0, p)                 # le bord, trop large
    m.box("head", (-12, -17, -12), (24, 9, 24), CINDER, 0, p)
    m.box("head", (-9, -20, -9), (18, 3, 18), CINDER, 0, p)
    m.box("head", (-1.5, -23, -11), (3, 4, 22), CINDER_DARK, 0, p)                 # l'arête, fendue
    m.box("head", (5, -21, -7), (4, 2, 6), RUST)
    m.box("head", (-12, -7, -11), (3, 9, 23), CINDER, 0, p)
    m.box("head", (9, -7, -11), (3, 9, 23), CINDER, 0, p)
    m.box("head", (-9, -7, 9), (18, 9, 3), CINDER, 0, p)
    m.box("head", (-9, -7, -5), (18, 8, 14), HOLLOW, 0, empty)
    m.bone("flower", "head", (0, 1, -8))
    m.box("flower", (-0.5, -5, -0.5), (1, 6, 1), Material("#4f7f34", "cloth", 0.2, 0.1))
    red = Material("#d8321f", "cloth", 0.1, 0.1, glow=True)
    m.box("flower", (-2.5, -7, -1), (5, 2, 2), red)
    m.box("flower", (-1, -8, -2.5), (2, 3, 5), red)
    m.box("flower", (-0.5, -7.2, -3), (1, 1, 1), HOLLOW)
    m.bone("visor", "head", (0, -7, -11))
    m.box("visor", (-12, 0, -2), (24, 11, 3), CINDER, 0, visor)
    m.box("visor", (-1, 1, -4), (2, 9, 2), CINDER_LIGHT)
    for side, s in (("r", -1), ("l", 1)):
        a = m.bone("arm_" + side, "body", (s * 13, -1, -2))
        m.box(a, (-3.5, 0, -3.5), (7, 5, 7), CINDER_LIGHT, 0, cuirass)
        m.box(a, (-3, 5, -4), (6, 6, 8), CINDER, 0, p)
        for i in range(3):
            m.box(a, (-3 + i * 2, 10, -4.5), (2, 4, 5), CINDER_DARK)
    f = m.bone("form_2_frost", "head", (0, 0, 0))                                  # gelée : le givre a tout pris
    ice = Material("#bfe6f5", "stone", 0.08, 0.5)
    for at, size in (((-16, -11, -16), (14, 2, 12)), ((3, -11, -15), (12, 2, 9)), ((-8, -21.5, -4), (13, 2, 11)), ((-15, -8, -17), (3, 6, 2)), ((-6, -8, -17.5), (2, 9, 2)), ((5, -8, -17.5), (3, 7, 2)), ((13, -8, -16), (2, 5, 2)), ((14, -11, 0), (3, 3, 12))):
        m.box(f, at, size, ice, 0.2)
    m.save()


def gueule_de_tranchee():
    """Un piège à loup en bois et en boue : deux parois de tranchée pour mâchoires, des pieux pour dents, un caillebotis pour langue."""
    m = Model("gueule_de_tranchee", "trench", 256, 272)
    m.under = 0.85

    def shore(face, x, y, w, h):
        """Des planches clouées ; dedans, la boue luit un peu."""
        if face == "top":
            d = min(x, y, w - 1 - x, h - 1 - y)
            if d < 3:
                return rgb("#4a321e")
            k = (x * 7 + y * 13 + x * y) % 23
            return (rgb(CINDER_GLOW), True) if k == 0 and d > 7 else rgb("#2a1a14") if k < 9 else rgb("#4a2a20")
        return rgb("#2f1e11") if y % 8 == 0 or x % 21 == 0 else None

    def slats(face, x, y, w, h):
        return rgb("#24170e") if face in ("top", "bottom") and y % 6 < 2 else None
    m.bone("root")
    m.bone("jaws", "root", (0, 23, 0))
    m.box("jaws", (-4, -1, -16), (8, 3, 32), MUD_DARK, 0, lambda f, x, y, w, h: (rgb("#c8501c"), True) if f == "top" and (x * 5 + y * 3) % 11 == 0 else rgb("#140d0a") if f == "top" else None)
    for side, s in (("r", -1), ("l", 1)):
        j = m.bone("jaw_" + side, "jaws", (s * 3, 0, 0))
        x0 = -21 if s < 0 else 0
        m.box(j, (x0, -1, -18), (21, 3, 36), PLANK, 0, shore)
        m.box(j, (x0, 1.5, -15), (20, 3, 30), MUD, 0)
        for z in (-19, -7, 5, 16):
            m.box(j, (x0, 0, z), (22, 3, 3), PLANK_DARK)
        for i in range(6):                                                         # les dents : des pieux, en quinconce d'un côté à l'autre
            z = -16.5 + i * 6 + (3 if s > 0 else 0)
            if z < 17:
                m.box(j, (s * 19 - 1.5, -10 - i % 2 * 2, z - 1.5), (3, 10 + i % 2 * 2, 3), PLANK_DARK)
                m.box(j, (s * 19 - 0.5, -13 - i % 2 * 2, z - 0.5), (1, 4, 1), HEARTWOOD)
        for i in range(4):                                                         # des sacs de sable, pour gencives
            m.box(j, (s * 23 - 3, -3, -17 + i * 9), (6, 5, 8), SACKING)
        for i in range(8):                                                         # le barbelé
            m.box(j, (s * 23 - 0.5, -6 + i % 2, -18 + i * 4.5), (1, 1, 5), CINDER_LIGHT)
    m.bone("tongue", "jaws", (0, -2, 15))
    m.box("tongue", (-3.5, -1, -25), (7, 1, 26), PLANK, 0, slats)
    m.box("tongue", (-4.5, -0.5, -25), (1, 2, 26), PLANK_DARK)
    m.box("tongue", (3.5, -0.5, -25), (1, 2, 26), PLANK_DARK)
    m.bone("mound", "root", (0, 24, 0))
    m.box("mound", (-13, -3, -16), (26, 4, 32), MUD)
    m.box("mound", (-9, -6, -12), (18, 4, 24), MUD_DARK)
    m.box("mound", (-5, -8, -7), (10, 3, 14), MUD)
    for i in range(5):
        for s in (-1, 1):
            m.box("mound", (s * 7 - 1, -9 - i % 2 * 2, -11 + i * 5), (2, 6, 2), HEARTWOOD if i % 2 else PLANK)
    for x, z in ((-12, -14), (6, 9), (-11, 6)):
        m.box("mound", (x, -6, z), (7, 4, 5), SACKING)
    m.bone("scope", "root", (0, 22, 17))                                           # le périscope : on le voit glisser de loin
    m.box("scope", (-1.5, -18, -1.5), (3, 19, 3), PLANK_DARK)
    m.box("scope", (-2, -10, -2), (4, 2, 4), CINDER_LIGHT)
    m.bone("lens", "scope", (0, -18, 0))
    m.box("lens", (-3.5, -7, -4), (7, 7, 7), PLANK)
    m.box("lens", (-4, -8, -4.5), (8, 1, 8), CINDER)
    m.box("lens", (-2.5, -6, -5), (5, 5, 1), Material("#ffb45c", "stone", 0.05, 0, glow=True), 0,
          lambda f, x, y, w, h: rgb("#141010") if f == "front" and math.hypot(x + 0.5 - w / 2, y + 0.5 - h / 2) < 2.2 else None)
    m.save()


def canon_sourd():
    """Un canon levé sur les poutres de son affût. Ses roues ne servent plus que de boucliers ; il a des chiffons dans les oreilles."""
    m = Model("canon_sourd", "cannon", 512, 273)
    m.under = 0.75
    p = rusted(4, 0.2)

    def chalk(face, x, y, w, h):
        """À la craie, sur le flanc : les jours, par paquets de cinq. Il y en a trop."""
        if face in ("left", "right") and h * 0.2 < y < h * 0.8:
            row, k = int((y - h * 0.2) // 11), (x + int((y - h * 0.2) // 11) * 3) % 15
            v = (y - h * 0.2) % 11
            if 5 < x < w - 5 and v < 8 and row < 3 and not (row == 2 and x > w * 0.6):
                if k in (1, 4, 7, 10) or abs(k - 1 - v * 1.25) < 0.7 and k < 12:
                    return rgb("#cfcabb")
        return p(face, x, y, w, h)

    def mouth(face, x, y, w, h):
        if face != "front":
            return p(face, x, y, w, h)
        d = math.hypot(x + 0.5 - w / 2, y + 0.5 - h / 2) / (w / 2)
        if d < 0.3:
            return rgb("#ff8a3c") if d < 0.12 else rgb("#8a2f10"), True
        if d < 0.68:
            return rgb("#0c0a0a")
        return rgb("#8f8a7a") if d < 0.76 else p(face, x, y, w, h)
    m.bone("root")
    m.bone("body", "root", (0, -2, 2))
    for s in (-1, 1):
        m.box("body", (s * 11.5 - 2.5, -10, -20), (5, 13, 44), PLANK, 0, lambda f, x, y, w, h: rgb("#2f1e11") if y % 13 == 0 else rgb("#8f8c84") if (x % 28, y % 13) in ((5, 6), (6, 6), (5, 7), (6, 7)) else None)
        m.box("body", (s * 11.5 - 3, -11, -21), (6, 15, 4), CINDER)
        m.box("body", (s * 11.5 - 3, -11, 20), (6, 15, 4), CINDER)
    m.box("body", (-9, -4, -16), (18, 6, 7), PLANK_DARK)
    m.box("body", (-9, -4, 10), (18, 6, 9), PLANK_DARK)
    for i, (x, y) in enumerate(((-8, -9), (0, -10), (-4, -14))):                   # ce qu'on lui a mis sur le dos
        m.box("body", (x, y + 1, 20 - i), (9, 5, 7), SACKING)
    m.box("body", (13.5, -24, 14), (2, 26, 2), PLANK)
    m.box("body", (12, -31, 14), (5, 8, 2), CINDER_LIGHT)                          # une pelle, jamais rendue
    b = m.bone("barrel", "body", (0, -17, 0))
    m.box(b, (-9, -9, -26), (18, 18, 42), GUNMETAL, 0, chalk)
    m.box(b, (-7, -10.5, -26), (14, 21, 42), GUNMETAL, 0, p)
    m.box(b, (-10.5, -7, -25), (21, 14, 41), GUNMETAL, 0, chalk)
    m.box(b, (-11, -11, 10), (22, 22, 14), CINDER, 0, p)
    m.box(b, (-8, -8, 24), (16, 16, 4), CINDER_DARK)
    m.box(b, (-3, -3, 28), (6, 6, 5), CINDER_LIGHT)
    m.box(b, (-11.5, -10, -10), (23, 20, 3), CINDER_LIGHT)
    m.box(b, (-10, -11.5, -10), (20, 23, 3), CINDER_LIGHT)
    m.box(b, (-8, -8, -34), (16, 16, 9), GUNMETAL, 0, p)
    m.box(b, (-11, -11, -41), (22, 22, 8), CINDER, 0, mouth)
    m.box(b, (-12.5, -8, -40), (25, 16, 5), CINDER)
    m.box(b, (-8, -12.5, -40), (16, 25, 5), CINDER)
    for s in (-1, 1):                                                              # deux anses, comme des sourcils inquiets
        n = m.bone("brow_" + ("r" if s < 0 else "l"), b, (s * 5, -11, -22), (0, 0, s * 14))
        m.box(n, (-3.5, -4, -2), (7, 2, 4), CINDER_LIGHT)
        m.box(n, (-3.5, -3, -2), (2, 5, 4), CINDER_LIGHT)
        m.box(n, (1.5, -3, -2), (2, 5, 4), CINDER_LIGHT)
        m.box(b, (s * 12 - 3, -4, -4), (6, 8, 8), CINDER_DARK)                     # les tourillons : ses oreilles
        g = m.bone("rag_" + ("r" if s < 0 else "l"), b, (s * 15, 0, 0))
        m.box(g, (-2.5, -6, -6), (5, 12, 12), RAG)
        m.box(g, (s * 2 - 1.5, -4, -4), (4, 8, 8), RAG, 0.3)
        m.box(g, (s * 2 - 0.5, 3, -3), (1, 14, 5), RAG)
    m.bone("fuse", b, (0, -11, 18), (-24, 0, 0))
    m.box("fuse", (-1, -13, -1), (2, 14, 2), SACKING)
    m.bone("spark", "fuse", (0, -13, 0))
    m.box("spark", (-2.5, -4, -2.5), (5, 5, 5), EMBER, 0.2)
    for side, s in (("r", -1), ("l", 1)):
        w = m.bone("wheel_" + side, "body", (s * 17, 0, 4))
        m.box(w, (-2.5, -3, -3), (5, 6, 6), CINDER_LIGHT)
        for i in range(8):
            if s < 0 and i in (0, 1) or s > 0 and i == 5:
                continue                                                          # il en manque
            n = m.bone(f"spoke_{side}{i}", w, (0, 0, 0), (i * 45, 0, 0))
            m.box(n, (-1, -13, -1), (2, 11, 2), PLANK)
            m.box(n, (-1.5, -15, -6), (3, 3, 12), PLANK_DARK)
            m.box(n, (-2, -16, -6), (4, 1, 12), CINDER)
    for i, (x, z) in enumerate(((-9, -14), (9, -14), (-9, 16), (9, 16))):
        g = m.bone(f"leg_{i}", "root", (x, 0, z), (0, 0, 0))
        m.box(g, (-4, -3, -4), (8, 14, 8), PLANK)
        m.box(g, (-4.5, 6, -4.5), (9, 3, 9), CINDER)
        q = m.bone(f"shin_{i}", g, (0, 10, 0))
        m.box(q, (-3, 0, -3), (6, 11, 6), PLANK_DARK)
        m.box(q, (-5, 10, -6), (10, 4, 11), CINDER_DARK, 0, p)
    m.save()


def boulet():
    """Un boulet gros comme un tonneau, et rouge encore."""
    m = Model("boulet", "shot", 128, 274)
    p, hot = rusted(8, 0.15), cracks(9, 0.9, 2)

    def skin(face, x, y, w, h):
        return hot(face, x, y, w, h) or p(face, x, y, w, h)
    m.bone("root")
    m.bone("ball", "root", (0, 12, 0))
    m.box("ball", (-9, -9, -9), (18, 18, 18), CINDER_DARK, 0, skin)
    m.box("ball", (-11, -6, -6), (22, 12, 12), CINDER, 0, skin)
    m.box("ball", (-6, -11, -6), (12, 22, 12), CINDER, 0, skin)
    m.box("ball", (-6, -6, -11), (12, 12, 22), CINDER, 0, skin)
    m.save()


CHALK = Material("#f1efe9", "stone", 0.04, 0.12)
CHALK_GREY = Material("#cfcdc9", "stone", 0.06, 0.15)
LINEN = Material("#e9e6de", "cloth", 0.06, 0.1)
LINEN_SHADE = Material("#c9c6c0", "cloth", 0.08, 0.1)
ASH_WOOD = Material("#cbbfae", "wood", 0.12, 0.2)
ASH_WOOD_DARK = Material("#a2968a", "wood", 0.14, 0.2)
GEODE = Material("#8d63c9", "stone", 0.16, 0.4)
LAVENDER = "#b38ef0"
INK = ("#ff7a2e", "#8fdcff", "#bff2d8", "#ffe14d", "#2f7be0", "#ff7fb0", "#b79cff", "#5a2a86", "#d23b3b", "#c08a4a")   # une couleur par élément


def sans_visage():
    """Un manteau sur un cintre, et un portrait que personne n'a fini. Le cadre prend la couleur du dernier sort reçu."""
    m = Model("sans_visage", "coat", 192, 105)
    m.under = 0.8

    def seams(face, x, y, w, h):
        """Une couture au milieu, et des boutons qui ne ferment rien."""
        if face == "front" and abs(x - w // 2) < 1:
            return rgb("#a9a6a4")
        if face == "front" and w > 14 and y % 14 == 6 and w // 2 + 2 < x < w // 2 + 6:
            return rgb(LAVENDER)
        return rgb("#bdbab6") if y > h - 3 and h > 12 else rgb("#d9d6d0") if (x + y // 9) % 11 == 0 else None

    def sketch(face, x, y, w, h):
        """Trois traits de crayon : là, il y aurait eu des yeux."""
        if face != "front":
            return None
        u, v = x / w - 0.5, y / h
        if abs(u) < 0.03 or abs(v - 0.42) < 0.02 or abs(v - 0.74) < 0.015 and abs(u) < 0.22:
            return rgb("#b9b3bd")
        return rgb("#fbfaf7")

    def smear(colour, seed):
        r = random.Random(seed)
        edge = [r.random() for _ in range(64)]

        def paint(face, x, y, w, h):
            if face not in ("front", "back"):
                return rgb(colour), True
            if abs(x / w - 0.5) < 0.05 + 0.02 * edge[y % 64] or abs(y / h - 0.4) < 0.03:
                return rgb("#fbfaf7")
            return rgb(colour), True
        return paint
    m.bone("root")
    m.bone("coat", "root", (0, -2, 0))
    m.box("coat", (-7, 0, -3), (14, 8, 6), LINEN, 0, seams)
    m.box("coat", (-6, 7, -3), (12, 6, 6), LINEN, -0.1, seams)
    m.box("coat", (-6, -2, -2), (12, 3, 4), LINEN_SHADE)                          # le col relevé, vide
    for side, s in (("r", -1), ("l", 1)):                                         # le cintre dépasse des épaules
        n = m.bone("hanger_" + side, "coat", (0, -3, 0), (0, 0, s * 14))
        m.box(n, (-9 if s < 0 else 0, -1, -1), (9, 2, 2), ASH_WOOD)
    m.box("coat", (-0.5, -8, -0.5), (1, 6, 1), CHAIN_LIGHT)
    for i, (y, w, d) in enumerate(((12, 13, 7), (18, 15, 9))):                    # les pans, qui ne touchent pas le sol
        n = m.bone(f"skirt_{i}", "coat" if i == 0 else "skirt_0", (0, 12 if i == 0 else 6, 0))
        m.box(n, (-w / 2, 0, -d / 2), (w, 7, d), LINEN, 0, seams)
    for i in range(4):                                                            # l'ourlet s'effiloche
        n = m.bone(f"hem_{i}", "skirt_1", (-5.6 + i * 3.7, 6, (-3, 2.5, -2, 3)[i]), (0, 0, 0))
        m.box(n, (-1.5, 0, -0.5), (3, (4, 3, 5, 3)[i], 1), LINEN_SHADE)
    m.bone("head", "coat", (0, -7, 0))
    m.box("head", (-5, -16, -0.5), (10, 14, 1), CHALK, 0, sketch)
    for x, y, w, h in ((-5, -19, 10, 3), (-5, -2, 10, 3), (-8, -15, 3, 12), (5, -15, 3, 12), (-7, -17, 3, 3), (4, -17, 3, 3), (-7, -4, 3, 3), (4, -4, 3, 3)):
        m.box("head", (x, y, -1.5), (w, h, 3), CHALK_GREY)
    m.box("head", (-1.5, -21, -1), (3, 3, 2), GEODE)
    for i, colour in enumerate(INK):
        n = m.bone(f"form_{i + 1}_face", "head", (0, 0, 0))
        m.box(n, (-4, -15, -1), (8, 12, 2), CHALK, 0, smear(colour, i))
    for side, s in (("r", -1), ("l", 1)):
        a = m.bone("arm_" + side, "coat", (s * 8, 1, 0), (0, 0, s * -4))
        m.box(a, (-2, -1, -2), (4, 11, 4), LINEN, 0)
        f = m.bone("fore_" + side, a, (0, 9, 0), (-8, 0, 0))
        m.box(f, (-2.5, 0, -2.5), (5, 9, 5), LINEN_SHADE)
        h = m.bone("hand_" + side, f, (0, 9, 0))
        m.box(h, (-1.5, -1, -1), (3, 4, 2), CHALK)
        for i in range(3):
            m.box(h, (-1.5 + i * 1.1, 2, -0.5), (1, (5, 6, 4)[i], 1), CHALK)
    m.save()


def brume_oubli():
    """Une nappe de brume, et ce que les gens ont perdu dedans : une clé, un soulier, une cuillère, une lettre, une poupée."""
    m = Model("brume_oubli", "fog", 256, 106)
    m.under = 0.92
    r = random.Random(106)
    mist = Material("#f3f3f6", "skin", 0.03, 0)
    mist_shade = Material("#d9dae3", "skin", 0.04, 0)
    m.bone("root")
    for i in range(11):
        a, d = i * 2.4, 0 if i == 0 else 7 + (i * 5) % 9
        w, h = 11 + (i * 7) % 7, 6 + (i * 5) % 5
        n = m.bone(f"puff_{i}", "root", (round(math.cos(a) * d, 1), 19 - (i * 3) % 8, round(math.sin(a) * d, 1)), (0, r.randrange(90), 0))
        m.box(n, (-w / 2, -h / 2, -w / 2), (w, h, w), mist if i % 3 else mist_shade)
        m.box(n, (-w / 2 + 2, -h / 2 - 2, -w / 2 + 2), (w - 4, h + 3, w - 4), mist)

    def letter(face, x, y, w, h):
        if face in ("front", "back"):
            if abs(y - abs(x - w / 2) * -0.8 - h * 0.6) < 1:
                return rgb("#b9b3bd")
            if (x - w / 2) ** 2 + (y - h * 0.6) ** 2 < 5:
                return rgb(LAVENDER), True
        return None
    things = [m.bone(f"thing_{i}", "root", (0, 6, 0)) for i in range(5)]
    k = things[0]                                                                 # une clé
    for x, y, w, h in ((-3, -9, 6, 2), (-3, -4, 6, 2), (-3, -8, 2, 5), (1, -8, 2, 5), (-1, -3, 2, 11), (1, 4, 3, 2), (1, 7, 2, 1)):
        m.box(k, (x, y, -1), (w, h, 2), GEODE)
    k = things[1]                                                                 # un soulier d'enfant
    m.box(k, (-2.5, 0, -6), (5, 3, 10), LEATHER)
    m.box(k, (-2.5, -5, 0), (5, 6, 4), LEATHER)
    m.box(k, (-3, 3, -6), (6, 1, 11), DARK_LEATHER)
    k = things[2]                                                                 # une cuillère
    m.box(k, (-2.5, -8, -1), (5, 7, 2), CHAIN_LIGHT)
    m.box(k, (-0.5, -2, -0.5), (1, 11, 1), CHAIN_LIGHT)
    k = things[3]                                                                 # une lettre jamais ouverte
    m.box(k, (-6, -4, -0.5), (12, 8, 1), CHALK, 0, letter)
    k = things[4]                                                                 # une poupée de chiffon
    m.box(k, (-2.5, -9, -2), (5, 5, 4), LINEN)
    m.box(k, (-2, -4, -1.5), (4, 6, 3), Material("#b7798c", "cloth", 0.12, 0.1))
    m.box(k, (-5, -4, -1), (3, 2, 2), LINEN)
    m.box(k, (2, -4, -1), (3, 2, 2), LINEN)
    m.box(k, (-2, 2, -1), (1, 5, 2), LINEN)
    m.box(k, (1, 2, -1), (1, 5, 2), LINEN)
    m.save()


def grand_blanc():
    """Un chevalet qui marche. La toile est vierge ; chaque sort y laisse une tache de sa couleur, trois places."""
    m = Model("grand_blanc", "easel", 320, 107)
    m.under = 0.8

    def canvas(face, x, y, w, h):
        """Du blanc sur du blanc : on voit les coups de brosse, et rien d'autre."""
        if face == "back":
            return rgb("#a2968a") if min(x, y, w - 1 - x, h - 1 - y) < 5 or abs(x - y * w / h) < 3 else rgb("#d6d0c4")
        if face != "front":
            return rgb("#d6d0c4")
        k = (x * 3 + y * 7 + (x // 13) * 31 + (y // 17) * 17) % 23
        return rgb("#e9e8ee") if k < 3 else rgb("#fffefa") if k < 12 else rgb("#f6f5f2")

    def bristles(face, x, y, w, h):
        return rgb("#ffffff") if y > h * 0.45 + (x * 5) % 4 else None
    m.bone("root")
    m.bone("frame", "root", (0, -28, 2))                                          # tout pend de la charnière du haut
    for side, s in (("r", -1), ("l", 1)):
        g = m.bone("leg_" + side, "frame", (s * 5, -2, 0), (-4, 0, s * -13))
        m.box(g, (-2, 0, -2), (4, 28, 4), ASH_WOOD)
        q = m.bone("shin_" + side, g, (0, 27, 0))
        m.box(q, (-1.5, -1, -1.5), (3, 26, 3), ASH_WOOD_DARK)
        m.box(q, (-2.5, -3, -2.5), (5, 4, 5), CHAIN_LIGHT)                        # la vis du genou
        m.box(q, (-2, 24, -2), (4, 2, 4), GEODE)
    g = m.bone("leg_b", "frame", (0, -2, 3), (24, 0, 0))
    m.box(g, (-2, 0, -1), (4, 28, 4), ASH_WOOD_DARK)
    q = m.bone("shin_b", g, (0, 27, 0))
    m.box(q, (-1.5, -1, -0.5), (3, 31, 3), ASH_WOOD_DARK)
    m.bone("board", "frame", (0, 26, -4), (-5, 0, 0))                             # la toile tourne autour de sa tablette
    m.box("board", (-20, -38, -1), (40, 38, 2), LINEN, 0, canvas)
    m.box("board", (-22, 0, -5), (44, 3, 8), ASH_WOOD)                            # la tablette, ses pots, ses brosses
    m.box("board", (-3, -44, -2), (6, 6, 5), ASH_WOOD_DARK)
    m.box("board", (-1.5, -50, -1), (3, 7, 3), ASH_WOOD)
    m.box("board", (-17, -5, -5), (5, 5, 4), CHAIN_LIGHT)
    m.box("board", (12, -4, -5), (6, 4, 4), CHALK_GREY)
    m.box("board", (-15, -11, -4), (1, 7, 1), ASH_WOOD_DARK)
    for place, (px, py) in enumerate(((-9, -27), (8, -19), (-5, -9))):
        for i, colour in enumerate(INK):
            n = m.bone(f"spot_{place}_{i}", "board", (px, py, -1), (0, 0, (8, -14, 5)[place]))
            wet = Material(colour, "skin", 0.08, 0.2, glow=True)
            for x, y, w, h, z in ((-6, -5, 12, 9, 1), (-8, -3, 16, 5, 1), (-3, -7, 6, 13, 1), (-9, 3, 2, 2, 1), (7, -8, 3, 3, 1), (-4, 5, 2, (7, 4, 5)[place], 1), (2, 4, 2, (4, 8, 3)[place], 1)):
                m.box(n, (x, y, -0.6 - (0.1 if h == 13 else 0.05 if w == 16 else 0)), (w, h, z), wet)
    for side, s in (("r", -1), ("l", 1)):                                         # des bras de mannequin de peintre
        a = m.bone("arm_" + side, "board", (s * 22, -30, 1), (0, 0, s * -10))
        m.box(a, (-2.5, -2.5, -2.5), (5, 5, 5), CHAIN_LIGHT)
        m.box(a, (-1.5, 2, -1.5), (3, 13, 3), ASH_WOOD)
        f = m.bone("fore_" + side, a, (0, 16, 0), (-35, 0, 0))
        m.box(f, (-2, -2, -2), (4, 4, 4), ASH_WOOD_DARK)
        m.box(f, (-1.5, 1, -1.5), (3, 13, 3), ASH_WOOD)
        m.box(f, (-2, 13, -2), (4, 4, 4), CHALK)
    m.bone("brush", "fore_r", (0, 15, 0), (-60, 0, 0))                            # une brosse de peintre en bâtiment
    m.box("brush", (-1, -8, -1), (2, 14, 2), ASH_WOOD_DARK)
    m.box("brush", (-5, 6, -1.5), (10, 4, 3), CHAIN_LIGHT)
    m.box("brush", (-5, 10, -1.5), (10, 8, 3), ASH_WOOD, 0, bristles)
    m.bone("bucket", "fore_l", (0, 16, 0), (35, 0, 0))
    m.box("bucket", (-4.5, 0, -0.5), (9, 1, 1), CHAIN_IRON)
    m.box("bucket", (-5, 1, -0.5), (1, 5, 1), CHAIN_IRON)
    m.box("bucket", (4, 1, -0.5), (1, 5, 1), CHAIN_IRON)
    m.box("bucket", (-5, 6, -5), (10, 9, 10), CHAIN_LIGHT, 0, lambda face, x, y, w, h: rgb("#ffffff") if face == "top" and min(x, y, w - 1 - x, h - 1 - y) > 1 or face == "front" and x // 4 % 3 == 1 and y < h * 0.7 else None)
    m.save()


SECT_BLACK = Material("#1d1a1f", "cloth", 0.14, 0.15)
SECT_GREY = Material("#3b3539", "cloth", 0.16, 0.15)
SECT_RED = Material("#8f1d24", "cloth", 0.14, 0.2)
SECT_WOOD = Material("#3a2718", "wood", 0.18, 0.25)
SECT_IRON = Material("#565a63", "metal", 0.14, 0.4)
SECT_SKIN = Material("#b98a68", "skin", 0.08, 0.05)
STOLEN = ("#ff9a2e", "#7df0a0", "#6fd0ff", "#c07cff", "#ffe066", "#f7a6d8")


def sect_face(mask=True, brow="#2a1a12"):
    """Un visage ordinaire, fatigué, sous un foulard noir : seulement les yeux."""
    def paint(face, x, y, w, h):
        if face == "front":
            if y in (7, 8) and x in (3, 4, 11, 12):
                return rgb("#e9e2d6") if x in (3, 12) else rgb("#2b2320")
            if y == 5 and x in (2, 3, 4, 11, 12, 13):
                return rgb(brow)
        if mask and y > 9:
            return rgb("#8f1d24") if y in (10, 15) else rgb("#1d1a1f")
        return None
    return paint


def torn(color, seed, depth=5):
    """Un bas d'étoffe usé, avec un liseré."""
    def paint(face, x, y, w, h):
        if face in ("top", "bottom"):
            return None
        if y > h - 2 - (x * 7 + seed) % depth:
            return rgb("#0f0d10")
        return rgb(color) if y == h - depth - 3 else None
    return paint


def ramasseur():
    """Un paysan sous un grand chapeau de paille, plié par une hotte pleine de choses qui ne sont pas à lui."""
    m = Model("ramasseur", "humanoid", 160, 41)
    straw = Material("#b8954e", "wood", 0.2, 0.25)
    shirt, trousers = Material("#6b5a48", "cloth", 0.18, 0.15), Material("#43382f", "cloth", 0.18, 0.15)
    humanoid(m, shirt, shirt, trousers)
    m.box("head", (-4, -8, -4), (8, 8, 8), SECT_SKIN, 0, sect_face())
    m.box("head", (-8, -8, -8), (16, 1, 16), straw, 0, lambda f, x, y, w, h: rgb("#8a6c34") if f in ("top", "bottom") and int(math.hypot(x - w / 2, y - h / 2)) % 4 == 0 else None)
    m.box("head", (-5, -9, -5), (10, 1, 10), SECT_RED)
    m.box("head", (-4, -12, -4), (8, 3, 8), straw)
    m.box("body", (-5, -13, -3), (10, 3, 6), SECT_BLACK, 0.1)                     # le foulard noué
    m.box("body", (1, -11, -3.4), (3, 6, 1), SECT_RED, 0, torn("#1d1a1f", 3, 3))
    m.box("body", (-4.5, -2, -2.5), (9, 2, 5), DARK_LEATHER)
    for s in "rl":
        m.box("fore_" + s, (-2, 3, -2), (4, 3, 4), DARK_LEATHER, 0.2)
        m.box("shin_" + s, (-2, 2, -2), (4, 4, 4), DARK_LEATHER, 0.3)
    m.bone("pack", "body", (0, -11, 2), (14, 0, 0))

    def wicker(face, x, y, w, h):
        return rgb("#3a2718") if (x // 3 + y // 3) % 2 and face not in ("top",) else rgb("#120d0a") if face == "top" else None
    m.box("pack", (-6, -3, 0), (12, 14, 9), Material("#6d4a2b", "wood", 0.18, 0.2), 0, wicker)
    m.box("pack", (-7, -4, -1), (14, 2, 11), SECT_WOOD)
    m.box("pack", (-6.5, 5, -0.5), (13, 1, 10), SECT_WOOD)
    m.bone("wheel", "pack", (4, -9, 4), (0, 0, 24))                               # une roue, un chandelier, un cadre vide, une cloche
    m.box("wheel", (-1, -8, -5), (2, 13, 10), SECT_WOOD, 0, lambda f, x, y, w, h: None if f in ("front", "back", "top", "bottom") else rgb("#6d4a2b") if (abs(x - w / 2 + 0.5) < 1 or abs(y - h / 2 + 0.5) < 1 or math.hypot(x - w / 2 + 0.5, y - h / 2 + 0.5) > w * 0.42) else rgb("#120d0a"))
    m.bone("candle", "pack", (-3, -4, 3), (0, 0, -12))
    m.box("candle", (-0.5, -11, -0.5), (1, 11, 1), BRASS)
    m.box("candle", (-3, -11, -0.5), (6, 1, 1), BRASS)
    for x in (-3, 0, 2):
        m.box("candle", (x, -14, -0.5), (1, 3, 1), Material("#e6dcc4", "stone", 0.05, 0.1))
    m.bone("frame", "pack", (-1, -4, 7), (-8, 0, 10))
    m.box("frame", (-4, -9, 0), (8, 10, 1), BRASS, 0, lambda f, x, y, w, h: rgb("#17131a") if f in ("front", "back") and 2 < x < w - 3 and 2 < y < h - 3 else None)
    m.box("pack", (-9, 1, 2), (3, 4, 4), Material("#8a5a36", "metal", 0.12, 0.4))   # une marmite accrochée
    m.bone("bow", "fore_r", (0, 5, 0), (90, 0, 0))
    m.box("bow", (-1, -10, -1), (2, 14, 2), SECT_WOOD)
    m.box("bow", (-7, -10, -1), (14, 1, 1), SECT_IRON, 0.1)
    m.box("bow", (-0.5, -11, -1.4), (1, 9, 1), SECT_RED, -0.2)
    m.save()


def recitant():
    """Un copiste : une longue robe, un capuchon pointu plus haut que lui, et son pupitre qu'il porte au cou, chandelles comprises."""
    m = Model("recitant", "humanoid", 160, 42)
    page = Material("#e4d6b2", "cloth", 0.08, 0.1)
    wax = Material("#d9cdb2", "stone", 0.05, 0.1)
    humanoid(m, SECT_GREY, SECT_GREY, SECT_GREY, 8, 3)
    m.box("head", (-4, -8, -4), (8, 8, 8), SECT_SKIN, 0, sect_face(False, "#5a4a3c"))
    m.box("head", (-4.5, -9, -3.5), (9, 10, 9), SECT_GREY, 0.2, lambda f, x, y, w, h: None if f != "front" or y < 4 else SECT_SKIN.color if 3 < x < w - 4 and y < h - 1 else None)
    m.box("head", (-4, -8, -4.2), (8, 8, 1), SECT_SKIN, 0, sect_face(False, "#5a4a3c"))
    m.bone("hood_0", "head", (0, -9, 1), (-10, 0, 0))
    m.box("hood_0", (-4, -5, -4), (8, 6, 8), SECT_GREY)
    m.bone("hood_1", "hood_0", (0, -5, 0), (-16, 0, 0))
    m.box("hood_1", (-3, -6, -3), (6, 7, 6), SECT_GREY)
    m.bone("hood_2", "hood_1", (0, -6, 0), (-30, 0, 0))
    m.box("hood_2", (-1.5, -7, -1.5), (3, 8, 3), SECT_GREY)
    m.box("hood_2", (-1, -9, -1), (2, 3, 2), SECT_RED)
    for x in (-3, 0, 2):                                                          # deux bouts de chandelle sur le front, un éteint
        m.box("head", (x, -12, -5), (1, 3, 1), wax)
        if x:
            m.box("head", (x, -14, -5), (1, 2, 1), Material("#ffcf6a", glow=True), -0.15)
    m.box("body", (-4, -12, -2), (8, 12, 4), SECT_GREY, 0.5)
    m.box("body", (-1, -12, -2.9), (2, 12, 1), SECT_RED)
    m.bone("skirt_f", "body", (0, 0, -1.5))
    m.box("skirt_f", (-5, -1, -1.5), (10, 12, 3), SECT_GREY, 0, torn("#8f1d24", 2))
    m.bone("skirt_b", "body", (0, 0, 1.5))
    m.box("skirt_b", (-5, -1, -1), (10, 12, 3), SECT_GREY, 0, torn("#8f1d24", 5))
    for s in "rl":
        m.box("fore_" + s, (-2.5, 1, -2.5), (5, 5, 5), SECT_GREY, 0, torn("#8f1d24", 1, 3))
        m.box("fore_" + s, (-1, 6, -1), (2, 2, 2), SECT_SKIN)
    m.bone("desk", "body", (0, -5, -3), (24, 0, 0))                               # le pupitre, pendu au cou par deux sangles
    m.box("desk", (-6, 0, -8), (12, 1, 9), SECT_WOOD)
    m.box("desk", (-6, 1, -1), (12, 3, 1), SECT_WOOD)
    m.box("body", (-3.5, -12, -3), (1, 8, 1), DARK_LEATHER)
    m.box("body", (2.5, -12, -3), (1, 8, 1), DARK_LEATHER)

    def text(face, x, y, w, h):
        if face == "top" and 1 < x < w - 2 and y % 3 == 1:
            return (rgb("#d8482a"), True) if (x * 5 + y * 3) % 7 else None
        return None
    for q in (-1, 1):
        l = m.bone("leaf_" + ("r" if q < 0 else "l"), "desk", (0, -1, -4), (0, 0, q * -8))
        m.box(l, (-5 if q < 0 else 0, -1, -4), (5, 1, 7), page, 0, text)
    m.box("desk", (-5.5, -0.5, -7.5), (11, 1, 8), SECT_RED, -0.1)
    m.bone("hang0", "desk", (0, 1, -8), (-24, 0, 0))                              # le texte est plus long que le pupitre
    m.box("hang0", (-2, 0, 0), (4, 13, 1), page, -0.2, lambda f, x, y, w, h: rgb("#5a4a3c") if y % 4 == 1 and 1 < x < w - 2 else None)
    m.save()


def porte_cage():
    """Un mineur large comme une porte, un joug sur les épaules, et derrière sa tête une cage où brûlent des minerais volés."""
    m = Model("porte_cage", "humanoid", 192, 43)
    coat = Material("#4a3a30", "leather", 0.16, 0.2)
    humanoid(m, coat, coat, SECT_BLACK, 11, 5)
    m.box("head", (-4, -7, -4), (8, 7, 8), SECT_SKIN, 0, lambda f, x, y, w, h: rgb("#3a2a20") if y > 8 and f != "top" and not (f == "front" and y in (10, 11) and 5 < x < 10) else sect_face(False)(f, x, y + 1, w, h))
    m.box("head", (-5, -9, -5), (10, 3, 10), SECT_IRON)
    m.box("head", (-4, -11, -4), (8, 2, 8), SECT_IRON)
    m.box("head", (-6, -7, -6), (12, 1, 12), SECT_IRON)
    m.box("head", (-1.5, -10, -6), (3, 3, 1), BRASS, 0, lambda f, x, y, w, h: rgb("#17131a") if f == "front" and 0 < x < w - 1 and 0 < y < h - 1 else None)   # sa lampe à lui est éteinte
    m.box("body", (-6, -13, -3), (12, 4, 6), SECT_BLACK, 0.1)
    m.box("body", (-4, -9, -2.8), (8, 9, 1), DARK_LEATHER)
    for s, q in (("r", -1), ("l", 1)):
        m.box("arm_" + s, (-3, -2.5, -3), (6, 4, 6), SECT_IRON, 0, lambda f, x, y, w, h: rgb("#8f1d24") if y >= h - 2 else None)
        m.box("fore_" + s, (-2.5, 3, -2.5), (5, 4, 5), DARK_LEATHER, 0.1)
        m.box("shin_" + s, (-2, 2, -2), (4, 4, 4), DARK_LEATHER, 0.4)
    m.box("body", (-13, -14, 1), (26, 2, 3), SECT_WOOD)                           # le joug
    for q in (-12, 11):
        m.box("body", (q, -12, 2), (1, 7, 1), SECT_IRON)
        m.box("body", (q - 1, -5, 1), (3, 3, 3), Material("#4a4143", "stone", 0.2, 0.3))
    m.bone("cage", "body", (0, -13, 7))
    m.box("cage", (-7, 4, -5), (14, 2, 12), SECT_WOOD)
    m.box("cage", (-7, -13, -5), (14, 2, 12), SECT_IRON)
    m.box("cage", (-4, -15, -2), (8, 2, 6), SECT_IRON)
    m.box("cage", (-1, -18, 0), (2, 3, 2), SECT_IRON)
    for x, z in ((-7, -5), (-3, -5), (2, -5), (6, -5), (-7, 6), (-3, 6), (2, 6), (6, 6), (-7, 1), (6, 1)):
        m.box("cage", (x, -11, z), (1, 15, 1), SECT_IRON)
    m.bone("form_0_ores", "cage")
    r = random.Random(9)
    for i, (x, y, z, s) in enumerate(((-4, -1, -2, 5), (1, 0, -2, 4), (-1, -4, 0, 4), (-5, 0, 2, 4), (1, -1, 2, 5), (-3, -7, 0, 3), (2, -5, 1, 3))):
        c = STOLEN[i % len(STOLEN)]
        g = m.bone(f"ore_{i}", "form_0_ores", (x + s / 2, y + s / 2, z + s / 2), (r.randrange(30), r.randrange(45), r.randrange(30)))
        m.box(g, (-s / 2, -s / 2, -s / 2), (s, s, s), Material(c, glow=True), 0, lambda f, x, y, w, h, c=c: rgb("#4a4143") if (x * 3 + y * 5) % 11 < 2 else None)
    m.bone("form_1_ores", "cage")                                                 # cassée : des cailloux, et des barreaux tordus
    for x, y, z, s in ((-4, 1, -2, 3), (1, 1, 1, 3), (-2, 2, 3, 2)):
        m.box("form_1_ores", (x, y, z), (s, s, s), Material("#2c2729", "stone", 0.2, 0.2))
    b = m.bone("bent", "form_1_ores", (2, 3, -6), (-40, 0, 12))
    m.box(b, (0, -10, 0), (1, 10, 1), SECT_IRON)
    m.save()


def notaire():
    """Le chef : un long manteau noir doublé de rouge, un grand livre enchaîné, et dans le dos un râtelier de onze crochets, tous vides."""
    m = Model("notaire", "humanoid", 192, 44)
    velvet = Material("#17141a", "cloth", 0.12, 0.2)
    lining = Material("#a3222b", "cloth", 0.12, 0.15)
    hair = Material("#8c8a90", "hair", 0.18, 0.1)
    humanoid(m, velvet, velvet, velvet, 8, 4)

    def face(f, x, y, w, h):
        if f == "front":
            if y in (7, 8) and x in (3, 4, 11, 12):
                return rgb("#f0e8da") if x in (3, 12) else rgb("#2b2320")
            if y == 5 and (2 < x < 6 or 10 < x < 14):
                return rgb("#5f5c63")
            if y == 12 and 5 < x < 10:
                return rgb("#7d4a3c")
            if x in (2, 13) and 9 < y < 13:
                return rgb("#8f6348")
        if y < 3 or f == "back" or f in ("left", "right") and (y < 7 or x < 4):
            return hair.color
        return None
    m.box("head", (-4, -8, -4), (8, 8, 8), Material("#c39a7a", "skin", 0.06, 0.05), 0, face)
    m.box("head", (-4, -9, -3), (8, 2, 8), hair, 0.2)
    m.box("head", (-5, -3, 1), (10, 5, 5), velvet, 0, lambda f, x, y, w, h: rgb("#a3222b") if y < 2 else None)   # le grand col
    m.box("body", (-4, -12, -2), (8, 13, 4), velvet, 0.5, lambda f, x, y, w, h: rgb("#a3222b") if f == "front" and abs(x - w / 2 + 0.5) < 2 else rgb("#c9a044") if f == "front" and abs(x - w / 2 + 0.5) < 3 and y % 5 == 2 else None)
    m.box("body", (-5.5, -13, -3), (11, 3, 6), velvet, 0.1, lambda f, x, y, w, h: rgb("#c9a044") if y >= h - 1 else None)
    m.bone("skirt_f", "body", (0, 0, -2))
    for q in (-5, 1):
        m.box("skirt_f", (q, 0, -0.6), (4, 10, 1), velvet, 0, lambda f, x, y, w, h: rgb("#a3222b") if y >= h - 2 else None)
    m.bone("cape", "body", (0, -11, 2.8))
    m.box("cape", (-6, 0, 0), (12, 21, 1), velvet, 0, lambda f, x, y, w, h: rgb("#a3222b") if f == "front" or y >= h - 3 else None)
    for s in "rl":
        m.box("fore_" + s, (-2.5, 2, -2.5), (5, 3, 5), lining, 0, lambda f, x, y, w, h: rgb("#c9a044") if y == 0 else None)
        m.box("fore_" + s, (-1.5, 6, -1.5), (3, 2, 3), Material("#c39a7a", "skin", 0.06, 0.05))
        m.box("shin_" + s, (-2, 0, -2), (4, 6, 4), DARK_LEATHER, 0.25)
    m.bone("rack", "body", (0, -9, 4))                                            # onze crochets en éventail, un par relique
    m.box("rack", (-3, -2, -0.5), (6, 6, 2), SECT_WOOD)
    for i in range(11):
        k = m.bone(f"hook_{i}", "rack", (0, 1, 0.5), (0, 0, -100 + i * 20))
        m.box(k, (-0.5, -17, -0.5), (1, 16, 1), SECT_IRON)
        m.box(k, (-0.5, -18, -3.5), (1, 1, 4), BRASS)
        m.box(k, (-0.5, -17, -3.5), (1, 2, 1), BRASS)
    m.bone("book", "fore_l", (0, 6, -2), (-10, 0, 0))
    m.box("book", (-1.5, -4, -8), (3, 10, 8), lining, 0, lambda f, x, y, w, h: rgb("#e4d6b2") if f in ("top", "bottom", "front") and 1 < (x if f != "front" else x) < w - 2 else rgb("#c9a044") if min(x, y, w - 1 - x, h - 1 - y) == 1 else None)
    m.box("book", (-2, 0, -9), (4, 2, 10), SECT_IRON, -0.1)
    m.bone("hang0", "book", (0, 6, -1), (10, 0, 0))
    m.box("hang0", (-0.5, 0, -0.5), (1, 8, 1), SECT_IRON)
    m.box("hang0", (-1.5, 8, -1.5), (3, 3, 3), SECT_IRON)
    m.bone("staff", "fore_r", (0, 6.5, 0), (84, 0, 0))                            # un bâton de l'Accord, dont il a arraché le cristal
    m.box("staff", (-0.5, -20, -0.5), (1, 32, 1), Material("#d8d2c4", "wood", 0.12, 0.2))
    m.box("staff", (-1.5, -22, -1.5), (3, 2, 3), BRASS)
    for x in (-3, 2):
        m.box("staff", (x, -27, -0.5), (1, 6, 1), BRASS)
    m.box("staff", (-1, -26, -1), (2, 2, 2), Material("#ff5a4a", glow=True), -0.3)
    m.save()


ALL = [crue, scorion, souffleur, haut_fourneau, cabotin, porte_fanfare, taureau_finale, marche_mur, belier_de_tuf, porte_qui_marche, grimpe_lierre, cerf_racine, vieille_souche, racine,
       meduse_de_clocher, pecheur_de_voix, maree_debout, volevent, coupe_corde, roc_des_iles,
       lanternier, dort_sous_neige, veuve_de_glace, cierge, scarabee_miroir, oeil_errant, sphinx_aveugle,
       main_perdue, porte_chaines, orphelin, rocher,
       feuille_folle, correcteur, chapitre_manquant,
       casque_vide, gueule_de_tranchee, canon_sourd, boulet,
       sans_visage, brume_oubli, grand_blanc,
       ramasseur, recitant, porte_cage, notaire]
if __name__ == "__main__":
    for f in ALL:
        if len(sys.argv) < 2 or f.__name__ in sys.argv[1:]:
            f()
