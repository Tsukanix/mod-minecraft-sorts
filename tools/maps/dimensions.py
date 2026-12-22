"""Écrit les fichiers de dimension d'une carte à partir de ceux du Colisée : dimension, type, horloge, jour et lune.

    python tools/maps/dimensions.py training
    python tools/maps/dimensions.py copies citadel      (seulement les deux copies pour le raid)
    python tools/maps/dimensions.py volcano sky=#2a0e0a fog=#3a1208 cloud=#00000000 light=#30140c fog_start=10 fog_end=380 particle=minecraft:ash@0.004

fog_start et fog_end : début et fin de la brume, en blocs. particle : poussière dans l'air, avec sa fréquence.
sun : teinte de la lumière du jour sur les blocs.
Chaque carte a sa propre horloge : voler le soleil dans l'une ne change pas l'heure des autres.
À lancer depuis la racine du dépôt.
"""
import json
import pathlib
import sys

DATA = pathlib.Path("src/main/resources/data/arcanum")
COLORS = {"sky": "minecraft:visual/sky_color", "fog": "minecraft:visual/fog_color", "cloud": "minecraft:visual/cloud_color",
          "light": "minecraft:visual/ambient_light_color"}
NUMBERS = {"fog_start": "minecraft:visual/fog_start_distance", "fog_end": "minecraft:visual/fog_end_distance",
           "sky_fog_end": "minecraft:visual/sky_fog_end_distance"}


def read(folder):
    return json.loads((DATA / folder).read_text(encoding="utf-8"))


def write(folder, value):
    (DATA / folder).write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8", newline="\n")


def main(name, options):
    if name == "colosseum":
        sys.exit("Le Colisée est le modèle : il ne se réécrit pas.")
    key = "arcanum:" + name
    write(f"dimension/{name}.json", {"type": key, "generator": {"type": "arcanum:colosseum", "biome": "minecraft:the_void", "map": name}})
    kind = read("dimension_type/colosseum.json")
    kind["default_clock"] = key
    kind["timelines"] = [key + "_day", key + "_moon"]
    for option in options:
        what, value = option.split("=")
        if what in NUMBERS:
            kind["attributes"][NUMBERS[what]] = float(value)
        elif what == "particle":
            particle, probability = value.split("@")
            kind["attributes"]["minecraft:visual/ambient_particles"] = [{"particle": {"type": particle}, "probability": float(probability)}]
        elif what != "sun":
            kind["attributes"][COLORS[what]] = value
    write(f"dimension_type/{name}.json", kind)
    write(f"world_clock/{name}.json", {})
    for part in ("day", "moon"):
        line = read(f"timeline/colosseum_{part}.json")
        line["clock"] = key
        for option in options:
            what, value = option.split("=")
            if what == "sun" and part == "day":  # teinte de la lumière du jour
                for frame in line["tracks"]["minecraft:visual/sky_light_color"]["keyframes"]:
                    frame["value"] = value if frame["value"] == "#ffffff" else frame["value"]
        write(f"timeline/{name}_{part}.json", line)


def copies(name):
    """Les deux copies du décor pour le raid : mêmes ciels et couleurs, autres horloges."""
    for copy in (name + "_raid", name + "_raid_2"):
        for f in (f"dimension/{name}.json", f"dimension_type/{name}.json", f"world_clock/{name}.json", f"timeline/{name}_day.json", f"timeline/{name}_moon.json"):
            text = (DATA / f).read_text(encoding="utf-8")
            text = text.replace(f'"arcanum:{name}', f'"arcanum:{copy}').replace(f'"map": "{name}"', f'"map": "{copy}"')
            (DATA / f.replace(name, copy)).write_text(text, encoding="utf-8", newline="\n")


if sys.argv[1] == "copies":
    copies(sys.argv[2])
else:
    main(sys.argv[1], sys.argv[2:])
    if sys.argv[1] != "training" and "_raid" not in sys.argv[1]:
        copies(sys.argv[1])
