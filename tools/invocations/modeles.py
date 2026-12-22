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


if __name__ == "__main__":
    every = {"stone_soldier": stone_soldier}
    for name in sys.argv[1:] or every:
        every[name]()
