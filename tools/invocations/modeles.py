"""Créatures invoquées par les sorts : soldat de la Cohorte de pierre, Baleine céleste. Même atelier que les raids.

À lancer depuis la racine du dépôt : python tools/invocations/modeles.py [nom…]
Écrit assets/arcanum/summon_models/<nom>.json et textures/entity/summon/<nom>.png (+ _glow : ce qui brille, _team : teinté).
"""
import pathlib
import sys

from PIL import Image

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent.parent / "raid"))
import atelier  # noqa: E402
from atelier import ASSETS, SCALE, Material, Model, humanoid, mix, rgb  # noqa: E402


def rect(box):
    """Zone de la texture occupée par un pavé."""
    w, h, d = box[2]
    u, v = box[6]
    return tuple(k * SCALE for k in (u, v, u + 2 * (w + d), v + h + d))


def save(m, team=(), clear=()):
    """Range les fichiers chez les invocations. {@code team} : pavés dessinés à part, à teinter ; {@code clear} : (pavé, transparence)."""
    m.save()
    src, dst = ASSETS / "textures/entity/raid", ASSETS / "textures/entity/summon"
    dst.mkdir(parents=True, exist_ok=True)
    image = Image.open(src / f"{m.name}.png").copy()
    if team:
        layer = Image.new("RGBA", image.size)
        for box in team:
            layer.paste(image.crop(rect(box)), rect(box))
            image.paste((0, 0, 0, 0), rect(box))
        layer.save(dst / f"{m.name}_team.png", optimize=True)
    for box, alpha in clear:
        part = image.crop(rect(box))
        part.putalpha(part.getchannel("A").point(lambda v, a=alpha: int(v * a)))
        image.paste(part, rect(box))
    image.save(dst / f"{m.name}.png", optimize=True)
    (src / f"{m.name}.png").unlink()
    if (src / f"{m.name}_glow.png").exists():
        (src / f"{m.name}_glow.png").replace(dst / f"{m.name}_glow.png")
    (ASSETS / "summon_models").mkdir(exist_ok=True)
    (ASSETS / f"raid_models/{m.name}.json").replace(ASSETS / f"summon_models/{m.name}.json")


# ================================================================ Cohorte de pierre
def stone_soldier():
    """Statue de calcaire moussu. Pas un légionnaire : casque en chapiteau de colonne brisée, grand bouclier-dalle à œil gravé."""
    m = Model("stone_soldier", seed=28, size=160)
    r = m.random
    lime, dark, deep = Material("#e9e1cc", grain=0.13, edge=0.3), Material("#bdb49d", grain=0.16, edge=0.3), Material("#7d7666", grain=0.16)
    moss, light = rgb("#7e9a63"), rgb("#8fe8ff")

    def mossy(amount, joint=None):
        """Mousse en haut des faces, coulures ; {@code joint} : rangée de pixels lumineux (articulation)."""
        drips = {}

        def paint(face, x, y, w, h):
            if joint is not None and face not in ("top", "bottom") and (y if joint >= 0 else y - h + 1) == (joint if joint >= 0 else 0):
                return light, True
            if face == "bottom":
                return None
            if face not in drips:
                drips[face] = [r.random() ** 2.2 * h * amount * (1.6 if face == "top" else 1) for _ in range(w + 1)]
                for i in range(1, w):
                    drips[face][i] = (drips[face][i - 1] + drips[face][i]) / 2
            if y < drips[face][x] or r.random() < 0.05 * amount:
                return mix(moss, (60, 84, 48), r.random() * 0.5)
            return None
        return paint

    humanoid(m, lime, lime, dark)
    for b in m.boxes:
        b[5] = mossy(0.35, 0 if b[0].startswith(("fore", "shin")) else None)

    def visor(side, x, y, w, h):
        if side == "front" and y in (h // 2 - 1, h // 2) and 2 <= x < w - 2 and abs(x - (w - 1) / 2) > 1:
            return light, True
        if side == "front" and y > h // 2 and abs(x - (w - 1) / 2) < 1:
            return rgb("#7d7666")
        return None
    m.box("head", (-4, -8, -4), (8, 8, 8), dark, 0, visor)
    top = mossy(0.7)
    m.box("head", (-5, -10, -5), (10, 3, 10), lime, 0, top)              # chapiteau : deux dalles et des volutes
    m.box("head", (-4, -11, -4), (8, 1, 8), dark, 0.2)
    m.box("head", (-6, -9, -5), (2, 3, 3), lime, 0, top)
    m.box("head", (4, -9, -5), (2, 3, 3), lime, 0, top)
    m.box("head", (-1, -15, -3), (2, 4, 7), dark, 0, mossy(0.8))         # reste de fût cassé, en biais
    m.box("head", (-1, -17, 0), (2, 2, 4), dark, 0, mossy(1))
    m.box("body", (-5, -13, -3), (10, 3, 6), dark, 0, mossy(0.8))        # épaules
    m.box("arm_r", (-3, -3, -3), (5, 4, 6), lime, 0.1, mossy(0.8))
    m.box("arm_l", (-2, -3, -3), (5, 4, 6), lime, 0.1, mossy(0.8))
    m.box("body", (-4, 0, -3), (8, 5, 1), dark, 0, mossy(0.3))           # tabliers
    m.box("body", (-4, 0, 2), (8, 6, 1), dark, 0, mossy(0.3))

    def slab(side, x, y, w, h):
        """Le bouclier : une dalle gravée d'un œil ouvert sous trois traits ; les traits brillent."""
        if side != "front":
            return slab_moss(side, x, y, w, h)
        cx, cy = (w - 1) / 2, h * 0.52
        dx, dy = abs(x - cx), y - cy
        eye = dx / (w * 0.36) + abs(dy) / (h * 0.13)
        if 0.82 < eye < 1.18 or (dx ** 2 + dy ** 2) ** 0.5 < 1.7:
            return light, True
        if y in (int(h * 0.22), int(h * 0.29)) and dx < w * (0.3 if y < h * 0.25 else 0.18):
            return light, True
        if min(x, y, w - 1 - x, h - 1 - y) in (2, 3):
            return rgb("#8b8371")
        return slab_moss(side, x, y, w, h)
    slab_moss = mossy(0.4)
    shield = m.bone("shield", "body", (3, -4, -9))
    m.box(shield, (-7, -9, -1), (13, 22, 2), lime, 0, slab)
    m.box(shield, (-6, -11, -1), (11, 2, 2), dark, 0, mossy(1))
    m.box(shield, (-5, 13, -1), (9, 2, 2), dark)
    m.box(shield, (-2, 0, 1), (3, 2, 3), deep)

    lance = m.bone("lance", "fore_r", (0, 5, 0))
    m.box(lance, (-1, -26, -1), (2, 40, 2), deep, -0.25)
    m.box(lance, (-1, -30, -1), (2, 4, 2), dark, 0.35)

    def point(side, x, y, w, h):
        return (light, True) if side in ("front", "back") and abs(x - (w - 1) / 2) < 1 and y > 2 else None
    m.box(lance, (-2, -39, -0.5), (4, 9, 1), lime, 0, point)
    m.box(lance, (-1, -43, -0.5), (2, 4, 1), lime, 0, point)

    banner = m.bone("form_1_banner", "body", (0, -8, 4))                  # bannière claire, à la couleur de l'équipe
    m.box(banner, (-1, -34, -1), (2, 38, 2), deep, -0.3)
    m.box(banner, (-8, -33, -1), (16, 2, 2), dark, -0.2)
    m.box(banner, (-1, -38, -1), (2, 4, 2), lime, 0, lambda *a: (light, True))
    cloth = m.bone("cloth", banner, (0, -31, 0))

    def woven(side, x, y, w, h):
        cx = (w - 1) / 2
        if y < 2 or y > h - 3 and side in ("front", "back"):
            return rgb("#ffffff")
        d = abs(x - cx) / (w * 0.34) + abs(y - h * 0.42) / (h * 0.2)
        return rgb("#a8a8a8") if 0.75 < d < 1.1 else rgb("#ffffff")
    m.box(cloth, (-7, 0, 0), (14, 17, 1), Material("#ffffff", "cloth", 0.05, 0.05), 0, woven)
    flag = m.boxes[-1]
    m.box(cloth, (-7, 17, 0), (4, 4, 1), Material("#ffffff", "cloth", 0.05, 0.05))
    m.box(cloth, (3, 17, 0), (4, 4, 1), Material("#ffffff", "cloth", 0.05, 0.05))
    save(m, team=(flag, *m.boxes[-2:]))


# ================================================================ Baleine céleste
def sky_whale():
    """Baleine de nuit : corps fuselé en cinq tronçons, ventre d'étoiles sillonné, longues nageoires d'eau à deux articulations."""
    m = Model("sky_whale", rig="whale", seed=27, size=256)
    r = m.random
    night, deep, belly = Material("#1b3d63", "skin", 0.10, 0.10), Material("#14304f", "skin", 0.10, 0.10), Material("#5f9fc4", "skin", 0.08, 0.05)
    water = Material("#4fb7d9", "skin", 0.10, 0.0)
    star, pale, line = rgb("#ffffff"), rgb("#d8f2ff"), rgb("#7fd0ea")

    def lit(face, c):
        """On la voit surtout d'en dessous : l'atelier assombrit cette face, on compense."""
        return tuple(min(255, int(v * 1.5)) for v in c) if face == "bottom" else c

    def sky(density, stripe=None):
        """Dos : étoiles semées, plus denses vers le bas des flancs, qui s'éclaircissent ; {@code stripe} : une constellation (points, traits)."""
        def paint(face, x, y, w, h):
            low = y / max(1, h - 1) if face not in ("top", "bottom") else (0 if face == "top" else 1)
            if stripe and face in ("left", "right"):
                u = x / (w - 1) if face == "left" else 1 - x / (w - 1)
                v = y / (h - 1)
                for (ax, ay), (bx, by) in zip(stripe, stripe[1:]):
                    if abs(u - ax) * w < 1.2 and abs(v - ay) * h < 1.2:
                        return star, True
                    if ax < u < bx and abs(v - ay - (by - ay) * (u - ax) / (bx - ax)) * h < 0.6:
                        return line, True
            if r.random() < density * (0.4 + low):
                return (star if r.random() < 0.5 else line), True
            base = mix(rgb("#14304f"), rgb("#2f6f98"), max(0, low - 0.35) * 0.9)
            return mix(base, rgb("#0d2038"), 0.35 * (r.random() < 0.12))
        return paint

    def grooves(face, x, y, w, h):
        """Ventre : sillons en long, et la Voie lactée au milieu."""
        across = x if face in ("top", "bottom", "front", "back") else y
        if across % 4 == 3:
            return lit(face, rgb("#2b6289"))
        mid = abs(x / (w - 1) - 0.5) if face == "bottom" else 0.5
        if r.random() < 0.05 + 0.20 * max(0, 0.32 - mid):
            return star, True
        return lit(face, mix(rgb("#a9d8ee"), rgb("#4d94bd"), 0.2 + 0.7 * mid + 0.1 * r.random()))

    def fin(tip, veins=3):
        """Eau : plus claire au bord de fuite, nervures lumineuses ; {@code tip} : côté du bout (-1 : x = 0)."""
        def paint(face, x, y, w, h):
            if face not in ("top", "bottom"):
                return pale, True
            u = x / (w - 1) if tip > 0 else 1 - x / (w - 1)
            v = y / (h - 1)
            for k in range(1, veins + 1):
                if abs(v - (k / (veins + 1)) * (0.7 + 0.3 * u)) * h < 0.7 and r.random() < 0.92 - 0.35 * u:
                    return pale, True
            if min(y, h - 1 - y) == 0 or u > 0.985:
                return pale, True
            return lit(face, mix(rgb("#2f86ad"), rgb("#7fd2ea"), 0.15 + 0.6 * u + 0.12 * r.random()))
        return paint

    m.bone("root", "", (0, 14, 0))
    m.bone("body", "root")
    m.box("body", (-10, -7, -14), (20, 13, 26), night, 0, sky(0.012, [(.06, .30), (.22, .18), (.38, .34), (.55, .22), (.74, .36), (.93, .24)]))
    m.box("body", (-8, -9, -12), (16, 2, 22), deep, 0, sky(0.02))
    m.box("body", (-9, 6, -14), (18, 3, 24), belly, 0, grooves)
    m.box("body", (-1, -12, 4), (2, 3, 7), deep, 0, sky(0.02))                       # petite dorsale
    m.bone("head", "body", (0, 0, -14))
    m.box("head", (-9, -6, -13), (18, 9, 13), night, 0, sky(0.012, [(.05, .5), (.35, .25), (.7, .4), (.95, .3)]))
    m.box("head", (-7, -8, -11), (14, 2, 11), deep, 0, sky(0.02))
    m.box("head", (-7, -5, -22), (14, 7, 9), night, 0, sky(0.012))
    m.box("head", (-5, -4, -27), (10, 5, 5), deep, 0, sky(0.02))
    m.box("head", (-2, -9, -9), (4, 1, 4), deep)                                      # évents
    for side in (-1, 1):
        def eye(face, x, y, w, h):
            d = max(abs(x - (w - 1) / 2), abs(y - (h - 1) / 2))
            return (star, True) if d < 1.1 else (rgb("#081522") if d < 2.2 else (line, True))
        m.box("head", (8 if side > 0 else -10, 0, -9), (2, 3, 3), deep, 0, eye)
        for k in range(3):                                                             # callosités, comme des îles
            m.box("head", (side * (3 + k) - 1, -7 + (k == 2), -15 - 3 * k), (2, 2, 2), belly, -0.3 + 0.1 * k)
    m.bone("jaw", "head", (0, 3, 0))
    m.box("jaw", (-8, 0, -13), (16, 5, 13), belly, 0, grooves)
    m.box("jaw", (-6, 0, -21), (12, 4, 8), belly, 0, grooves)
    m.box("jaw", (-4, 0, -26), (8, 3, 5), belly, 0, grooves)
    m.bone("tail1", "body", (0, -1, 11))
    m.box("tail1", (-8, -6, 0), (16, 11, 14), night, 0, sky(0.014, [(.05, .3), (.4, .45), (.75, .3), (.95, .42)]))
    m.box("tail1", (-7, 5, 0), (14, 2, 13), belly, 0, grooves)
    m.bone("tail2", "tail1", (0, -1, 13))
    m.box("tail2", (-5, -4, 0), (10, 8, 14), night, 0, sky(0.016))
    m.box("tail2", (-4, 4, 0), (8, 1, 12), belly, 0, grooves)
    m.bone("tail3", "tail2", (0, 0, 13))
    m.box("tail3", (-3, -2, 0), (6, 5, 11), deep, 0, sky(0.02))
    m.bone("fluke", "tail3", (0, 0, 9))
    clear = []
    for side, s in (("r", -1), ("l", 1)):
        def at(x0, w):
            return x0 if s > 0 else -x0 - w
        def plate(bone, x0, z0, w, d, alpha, veins=3):
            m.box(bone, (at(x0, w), 0, z0), (w, 1, d), water, -0.2, fin(s, veins))
            clear.append((m.boxes[-1], alpha))
        a = m.bone("fluke_" + side, "fluke", (s, 0, 0), (0, -s * 18, 0))
        plate(a, 0, -1, 12, 11, 0.80)
        plate(a, 12, 2, 8, 9, 0.68, 2)
        plate(a, 20, 5, 5, 6, 0.55, 1)
        f = m.bone("fin_" + side, "body", (s * 9, 5, -8), (0, -s * 14, 0))
        plate(f, 0, -5, 20, 11, 0.82)
        g = m.bone("wing_" + side, f, (s * 20, 0, 0), (0, -s * 10, 0))
        plate(g, 0, -4, 18, 9, 0.70)
        plate(g, 18, -2, 10, 6, 0.55, 2)
        t = m.bone("veil_" + side, "tail1", (s * 7, 2, 6), (0, -s * 24, 0))            # petites nageoires de derrière
        plate(t, 0, -2, 12, 6, 0.62, 2)
    save(m, clear=clear)


if __name__ == "__main__":
    every = {"stone_soldier": stone_soldier, "sky_whale": sky_whale}
    for name in sys.argv[1:] or every:
        every[name]()
