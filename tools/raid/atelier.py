"""Atelier des modèles de raid : range les pavés dans une texture, la peint, et écrit le modèle lu par RaidModel.

Repères : comme le jeu, y vers le bas, le sol à y = 24, l'avant vers -z, le côté droit de la créature vers -x.
Une unité vaut 1/16 de bloc ; la texture a SCALE pixels par unité.
"""
import json
import pathlib
import random

from PIL import Image, ImageChops, ImageFilter

ASSETS = pathlib.Path("src/main/resources/assets/arcanum")
SCALE = 2


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


def mix(a, b, t):
    return tuple(int(x + (y - x) * t) for x, y in zip(a, b))


class Material:
    """Couleur, grain (0 à 1), usure des arêtes (éclaircies si > 0), et motif : stone, metal, cloth, leather, skin, hair, wood."""

    def __init__(self, color, kind="stone", grain=0.12, edge=0.25, glow=False):
        self.color, self.kind, self.grain, self.edge, self.glow = rgb(color), kind, grain, edge, glow


class Model:
    def __init__(self, name, rig="humanoid", size=128, seed=1):
        self.name, self.rig, self.size = name, rig, size
        self.bones, self.boxes = [], []
        self.random = random.Random(seed)
        self.under = 0.62    # lumière des faces du dessous : plus haut pour ce qu'on voit surtout d'en bas

    def bone(self, name, parent="", pivot=(0, 0, 0), rotation=(0, 0, 0)):
        self.bones.append({"name": name, "parent": parent, "pivot": list(pivot), "rotation": list(rotation), "cubes": []})
        return name

    def box(self, bone, at, size, material, inflate=0, paint=None):
        """``paint(face, x, y, w, h)`` : couleur d'un pixel, (couleur, True) s'il brille, ou None ; faces front back left right top bottom."""
        assert all(isinstance(v, int) and v > 0 for v in size), (self.name, bone, size)
        self.boxes.append([bone, at, size, material, inflate, paint])

    def _pack(self):
        order = sorted(self.boxes, key=lambda b: -(b[2][2] + b[2][1]))
        x = y = row = 0
        for b in order:
            w, h, d = b[2]
            bw, bh = 2 * (w + d), h + d
            if x + bw > self.size:
                x, y, row = 0, y + row, 0
            assert y + bh <= self.size, f"{self.name} : texture trop petite"
            b.append((x, y))
            x, row = x + bw, max(row, bh)

    def _face(self, image, glow, box, face, rect):
        material, paint = box[3], box[5]
        x0, y0, w, h = (v * SCALE for v in rect)
        light = {"top": 1.12, "bottom": self.under, "front": 1.0, "back": 0.9, "left": 0.84, "right": 0.84}[face]
        r = self.random
        streak = [r.random() for _ in range(max(w, h) + 1)]
        for py in range(h):
            for px in range(w):
                c = material.color
                n = r.random() - 0.5
                if material.kind == "metal":
                    n = n * 0.4 + (streak[px] - 0.5) * 0.7
                    c = mix(c, (255, 255, 255), max(0, 0.22 - abs(px / max(1, w) - 0.3)) * 0.8)
                elif material.kind == "cloth":
                    n = n * 0.5 + ((px + py) % 2 - 0.5) * 0.3 + (streak[px // 2] - 0.5) * 0.6
                elif material.kind in ("hair", "wood"):
                    n = n * 0.3 + (streak[px] - 0.5) * 1.3
                elif material.kind == "skin":
                    n *= 0.4
                k = light * (1 + n * 2 * material.grain) * (1.06 - 0.16 * py / max(1, h))
                border = min(px, py, w - 1 - px, h - 1 - py)
                if border == 0 and min(w, h) > 3:
                    k *= 1 + material.edge * (0.5 if r.random() < 0.8 else 1)
                elif border == 1 and min(w, h) > 5:
                    k *= 1 - material.edge * 0.35
                shine = material.glow
                over = paint(face, px, py, w, h) if paint else None
                if over is not None:
                    c, shine = over if isinstance(over[0], tuple) else (over, False)
                    if shine:
                        k = 1
                pixel = tuple(max(0, min(255, int(v * k))) for v in c) + (255,)
                image.putpixel((x0 + px, y0 + py), pixel)
                if shine:
                    glow.putpixel((x0 + px, y0 + py), pixel)

    def save(self):
        self._pack()
        side = self.size * SCALE
        image, glow = Image.new("RGBA", (side, side)), Image.new("RGBA", (side, side))
        cubes = {b["name"]: b["cubes"] for b in self.bones}
        for box in self.boxes:
            bone, at, (w, h, d), _, inflate, _, (u, v) = box
            for face, rect in {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
                               "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}.items():
                self._face(image, glow, box, face, rect)
            cubes[bone].append([u, v, *at, w, h, d, inflate])
        shining = glow.getbbox() is not None
        textures = ASSETS / "textures/entity/raid"
        textures.mkdir(parents=True, exist_ok=True)
        image.save(textures / f"{self.name}.png", optimize=True)
        if shining:
            glow.save(textures / f"{self.name}_glow.png", optimize=True)
        (ASSETS / "raid_models").mkdir(exist_ok=True)
        (ASSETS / "raid_models" / f"{self.name}.json").write_text(
            json.dumps({"rig": self.rig, "size": self.size, "glow": shining, "bones": self.bones}, separators=(",", ":")) + "\n", encoding="utf-8", newline="\n")
        print(self.name, len(self.boxes), "pavés")


def humanoid(m, limb, torso, waist, wide=8, arm=4):
    """Squelette humain à coudes et genoux. Rend les noms d'os : root, body, head, arm_r, fore_r, arm_l, fore_l, leg_r, shin_r, leg_l, shin_l."""
    m.bone("root")
    m.bone("body", "root", (0, 12, 0))
    m.box("body", (-wide / 2, -12, -2), (wide, 8, 4), torso)
    m.box("body", (-wide / 2 + 0.5, -4, -2), (wide - 1, 4, 4), waist)
    m.bone("head", "body", (0, -12, 0))
    for side, s in (("r", -1), ("l", 1)):
        m.bone("arm_" + side, "body", (s * (wide / 2 + arm / 2 - 0.5), -10.5, 0))
        m.box("arm_" + side, (-arm / 2, -1.5, -2), (arm, 7, 4), limb)
        m.bone("fore_" + side, "arm_" + side, (0, 5, 0))
        m.box("fore_" + side, (-arm / 2, 0, -2), (arm, 6, 4), limb, -0.15)
        m.bone("leg_" + side, "root", (s * 2, 12, 0))
        m.box("leg_" + side, (-2, 0, -2), (4, 6, 4), limb)
        m.bone("shin_" + side, "leg_" + side, (0, 6, 0))
        m.box("shin_" + side, (-2, 0, -2), (4, 6, 4), limb, -0.1)
