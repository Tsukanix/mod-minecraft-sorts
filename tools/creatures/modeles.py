"""Les monstres des mondes : même atelier que les raids. Lancer depuis la racine du dépôt : python tools/creatures/modeles.py [nom…]"""
import math
import pathlib
import random
import sys

sys.path.insert(0, str(pathlib.Path(__file__).parent.parent / "raid"))
from atelier import Material, Model, rgb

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


ALL = [crue, scorion, souffleur, haut_fourneau]
if __name__ == "__main__":
    for f in ALL:
        if len(sys.argv) < 2 or f.__name__ in sys.argv[1:]:
            f()
