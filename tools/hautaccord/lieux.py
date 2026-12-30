"""Écrit les biomes que demande chaque ruine et chaque camp : l'étiquette arcanum:has_structure/<lieu>, lue par city/Places.java.
À lancer depuis la racine du dépôt. Ajouter une ruine : une ligne.

Une ruine va dans un pays qui ressemble à son monde (docs/histoire/mondes.md). Un biome absent près de la ville n'est pas une erreur :
la ruine prend alors n'importe quel sol sec.
"""
import json
import pathlib

TAGS = pathlib.Path("src/main/resources/data/arcanum/tags/worldgen/biome/has_structure")
OUTPOST = ["plains", "sunflower_plains", "meadow", "forest", "birch_forest", "flower_forest", "taiga", "snowy_plains", "snowy_taiga", "savanna", "desert", "badlands", "windswept_forest"]
SITES = {
    "fauconniers": ["badlands", "eroded_badlands", "wooded_badlands", "savanna_plateau", "windswept_savanna", "savanna"],  # Braséane, volcans
    "lames": ["plains", "sunflower_plains", "savanna"],  # Liesse, terrain de jeu
    "macons": ["taiga", "old_growth_pine_taiga", "old_growth_spruce_taiga", "windswept_hills", "windswept_forest", "windswept_gravelly_hills", "meadow", "grove"],  # Murval, cols
    "puisatiers": ["forest", "flower_forest", "dark_forest", "jungle", "sparse_jungle", "bamboo_jungle"],  # Haute-Sève, forêt vivante
    "cavaliers": ["windswept_hills", "windswept_gravelly_hills", "windswept_forest", "windswept_savanna", "meadow", "cherry_grove", "plains"],  # Hautes-Brises, vent
    "horlogers": ["snowy_plains", "snowy_taiga", "ice_spikes", "grove", "snowy_slopes"],  # Blancveille, hiver
    "eclusiers": ["swamp", "mangrove_swamp", "beach", "stony_shore"],  # Ondelune, la mer partie
    "vigies": ["desert", "badlands", "savanna"],  # Midi, plein soleil
    "geometres": ["stony_peaks", "windswept_hills", "windswept_gravelly_hills", "savanna_plateau", "old_growth_pine_taiga", "old_growth_spruce_taiga"],  # Colossie, géants
    "juges": ["birch_forest", "old_growth_birch_forest", "dark_forest", "pale_garden"],  # Marge, papier et bois sombre
    "choristes": ["pale_garden", "dark_forest", "taiga", "plains", "savanna"],  # Cendreval, champs de guerre
    "porteurs": ["sunflower_plains", "flower_forest", "birch_forest", "meadow", "cherry_grove", "snowy_plains"],  # Le monde sans nom, clair
    "camp_siege": ["swamp", "mangrove_swamp", "beach", "plains", "meadow", "stony_shore"],  # une cathédrale d'Ondelune
} | {f"camp_{c}": OUTPOST for c in ["est", "sud_est", "sud", "sud_ouest", "ouest", "nord_ouest", "nord"]}

for name, biomes in SITES.items():
    (TAGS / f"{name}.json").write_text(json.dumps({"values": ["minecraft:" + b for b in biomes]}, indent=2) + "\n", encoding="utf-8", newline="\n")


# Les avant-postes sans fin (city/Outpost.java) : la même rareté que ceux des pillards. Une place sur vingt environ est bonne.
def write(path, value):
    f = pathlib.Path("src/main/resources/data/arcanum") / path
    f.parent.mkdir(parents=True, exist_ok=True)
    f.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8", newline="\n")


write("tags/worldgen/biome/has_structure/sect_outpost.json", {"values": ["minecraft:" + b for b in OUTPOST]})
write("worldgen/structure/sect_outpost.json", {"type": "arcanum:sect_outpost", "biomes": "#arcanum:has_structure/sect_outpost", "spawn_overrides": {}, "step": "surface_structures", "terrain_adaptation": "none"})
write("worldgen/structure_set/sect_outpost.json", {"placement": {"type": "minecraft:random_spread", "salt": 73190417, "spacing": 28, "separation": 12,
      "exclusion_zone": {"other_set": "minecraft:villages", "chunk_count": 10}}, "structures": [{"structure": "arcanum:sect_outpost", "weight": 1}]})
