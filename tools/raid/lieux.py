"""Écrit la génération des lieux de raid : une structure, son placement et ses biomes par raid. À lancer depuis la racine du dépôt.

Le dessin de chaque lieu est dans RaidSites.java. Ajouter un raid ici : une ligne.
"""
import json
import pathlib

DATA = pathlib.Path("src/main/resources/data/arcanum")
# raid : (écart moyen entre deux lieux, écart minimal, en tronçons de 16 blocs ; biomes)
SITES = {
    "colosseum": (44, 18, ["plains", "sunflower_plains", "savanna", "meadow", "flower_forest", "forest", "birch_forest"]),
    "citadel": (40, 16, ["windswept_hills", "windswept_gravelly_hills", "windswept_forest", "stony_peaks", "meadow", "cherry_grove", "grove", "snowy_slopes", "old_growth_spruce_taiga", "taiga"]),
    "bridge": (42, 17, ["windswept_hills", "windswept_gravelly_hills", "stony_peaks", "stony_shore", "savanna_plateau", "windswept_savanna"]),
    "library": (44, 18, ["dark_forest", "old_growth_birch_forest", "birch_forest", "flower_forest"]),
    "battlefield": (46, 20, ["plains", "sunflower_plains", "savanna"]),
    "sand_temple": (40, 16, ["desert"]),
    "necropolis": (38, 15, ["snowy_plains", "ice_spikes", "snowy_beach"]),
    "sky_isles": (40, 16, ["windswept_hills", "windswept_gravelly_hills", "windswept_forest", "stony_peaks", "jagged_peaks", "frozen_peaks", "snowy_slopes", "grove", "meadow", "cherry_grove", "windswept_savanna", "savanna_plateau", "plains", "taiga"]),
    "cathedral": (42, 17, ["swamp", "mangrove_swamp", "beach", "plains", "sunflower_plains", "meadow", "river", "snowy_plains"]),
    "world_trees": (42, 17, ["forest", "flower_forest", "birch_forest", "old_growth_birch_forest", "dark_forest", "jungle", "sparse_jungle", "taiga", "old_growth_pine_taiga", "swamp"]),
    "forge": (42, 17, ["badlands", "eroded_badlands", "wooded_badlands", "savanna_plateau", "windswept_savanna", "savanna", "desert", "stony_shore", "stony_peaks", "windswept_hills"]),
}

# Les mêmes lieux ailleurs que dans le monde de départ : raid : (écart moyen, écart minimal ; biomes). Plus serrés : une place sur plusieurs n'a pas de sol assez grand.
# Ils se posent à la toute dernière étape : sinon les coulées des deltas de basalte recouvrent le sceau.
NETHER = {
    "forge": (12, 5, ["nether_wastes", "basalt_deltas", "crimson_forest"]),
}


def write(path, value):
    f = DATA / path
    f.parent.mkdir(parents=True, exist_ok=True)
    f.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8", newline="\n")


for i, (raid, (spacing, separation, biomes)) in enumerate(SITES.items()):
    write(f"tags/worldgen/biome/has_structure/raid_{raid}.json", {"values": ["minecraft:" + b for b in biomes]})
    write(f"worldgen/structure/raid_{raid}.json", {"type": "arcanum:raid_site", "raid": raid, "biomes": f"#arcanum:has_structure/raid_{raid}",
          "spawn_overrides": {}, "step": "surface_structures", "terrain_adaptation": "beard_thin"})
    write(f"worldgen/structure_set/raid_{raid}.json", {"placement": {"type": "minecraft:random_spread", "salt": 72018341 + 7919 * i,
          "spacing": spacing, "separation": separation,
          "exclusion_zone": {"other_set": "minecraft:villages", "chunk_count": 6}}, "structures": [{"structure": f"arcanum:raid_{raid}", "weight": 1}]})

for i, (raid, (spacing, separation, biomes)) in enumerate(NETHER.items()):
    name = f"raid_{raid}_nether"
    write(f"tags/worldgen/biome/has_structure/{name}.json", {"values": ["minecraft:" + b for b in biomes]})
    write(f"worldgen/structure/{name}.json", {"type": "arcanum:raid_site", "raid": raid, "cave": True, "biomes": f"#arcanum:has_structure/{name}",
          "spawn_overrides": {}, "step": "top_layer_modification", "terrain_adaptation": "beard_thin"})
    write(f"worldgen/structure_set/{name}.json", {"placement": {"type": "minecraft:random_spread", "salt": 72118341 + 7919 * i,
          "spacing": spacing, "separation": separation}, "structures": [{"structure": f"arcanum:{name}", "weight": 1}]})
