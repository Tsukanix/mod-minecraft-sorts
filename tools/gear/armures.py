"""Les armures de mage : repeint les textures de l'archimage (faites pour ce mod) avec d'autres couleurs et d'autres motifs, et écrit
modèles, recettes et apparences. À lancer depuis la racine du dépôt."""
import json
import pathlib

from PIL import Image

A = pathlib.Path("src/main/resources/assets/arcanum")
R = pathlib.Path("src/main/resources/data/arcanum/recipe")
PIECES = ("hood", "robe", "leggings", "boots")
WOOL = "#minecraft:wool"


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


# tissu (sombre, clair), bordures, gemme, motif ; recette : clés communes, puis dessin par pièce
SETS = {
    "apprentice": dict(cloth=("#4a3018", "#a9783f"), trim="#5f8f9a", gem="#d7f0a0", pattern="patch",
        keys={"W": WOOL, "A": "minecraft:amethyst_shard"}, shapes=(("WWW", "WAW"), ("W W", "WAW", "WWW"), ("WAW", "W W", "W W"), ("W W", "A A"))),
    "runeguard": dict(cloth=("#1d3038", "#5f8a94"), trim="#cfd8dc", gem="#6fe0d8", pattern="plates",
        keys={"I": "minecraft:iron_ingot", "L": "minecraft:lapis_lazuli"}, base="apprentice", shapes=(("LIL", "IBI"), ("I I", "LBL", "III"), ("LIL", "IBI", "I I"), ("IBI", "L L"))),
    "oath": dict(cloth=("#2a2024", "#e8e0d0"), trim="#b0303a", gem="#ffcf6a", pattern="seams",
        keys={"D": "minecraft:diamond", "S": "arcanum:oath_shard"}, base="runeguard", shapes=((" S ", "DBD"), ("DSD", " B ", " D "), ("DSD", " B "), ("DBD", " S "))),
}


def paint(image, s, unit):
    out = image.copy()
    dark, light, trim, gem = rgb(s["cloth"][0]), rgb(s["cloth"][1]), rgb(s["trim"]), rgb(s["gem"])
    for y in range(image.height):
        for x in range(image.width):
            r, g, b, a = image.getpixel((x, y))
            if not a:
                continue
            v = max(r, g, b) / 255
            if r > b and v > 0.4:                                      # l'or des bordures
                k = 0.55 + 0.45 * v
                c = tuple(int(q * k) for q in trim)
            elif b > 200 and g > 100:                                  # la gemme et les runes
                k = v
                c = tuple(min(255, int(q * k + (255 - q) * max(0, g / 255 - 0.6))) for q in gem)
            else:
                t = min(1, max(0, (v - 0.12) / 0.6))
                u, w = x // unit, y // unit
                if s["pattern"] == "patch":
                    t *= 1.18 if (u // 5 + w // 4) % 3 == 0 else 0.92
                    t *= 0.8 if (u % 5 == 0 or w % 4 == 0) and (u // 5 + w // 4) % 3 == 0 and (u + w) % 2 else 1
                elif s["pattern"] == "plates":
                    t *= 1.3 if w % 4 == 0 else 0.6 if w % 4 == 3 else 1
                    t *= 0.75 if (u + (w // 4) * 2) % 5 == 0 else 1
                else:
                    t *= 0.35 if (u - w) % 9 == 0 else 1.1
                t = min(1, t)
                c = tuple(int(p + (q - p) * t) for p, q in zip(dark, light))
            out.putpixel((x, y), c + (a,))
    return out


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8", newline="\n")


for name, s in SETS.items():
    for layer in ("humanoid", "humanoid_leggings"):
        d = A / "textures/entity/equipment" / layer
        paint(Image.open(d / "archmage.png").convert("RGBA"), s, 2).save(d / f"{name}.png", optimize=True)
    write(A / f"equipment/{name}.json", {"layers": {k: [{"texture": f"arcanum:{name}"}] for k in ("humanoid", "humanoid_baby", "humanoid_leggings")}})
    for piece, shape in zip(PIECES, s["shapes"]):
        id = f"{name}_{piece}"
        paint(Image.open(A / f"textures/item/archmage_{piece}.png").convert("RGBA"), s, 4).save(A / f"textures/item/{id}.png", optimize=True)
        write(A / f"items/{id}.json", {"model": {"type": "minecraft:model", "model": f"arcanum:item/{id}"}})
        write(A / f"models/item/{id}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"arcanum:item/{id}"}})
        keys = dict(s["keys"], **({"B": f"arcanum:{s['base']}_{piece}"} if "base" in s else {}))
        write(R / f"{id}.json", {"type": "minecraft:crafting_shaped", "category": "equipment", "key": {k: v for k, v in keys.items() if any(k in row for row in shape)},
              "pattern": list(shape), "result": {"id": f"arcanum:{id}"}})
