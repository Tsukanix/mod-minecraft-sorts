"""Recettes des bâtons : un tier 2 ou 3 améliore un bâton du tier juste en dessous. Lancer depuis la racine du dépôt : python tools/recettes_batons.py

Tier 2 : bâton de tier 1, objet du thème, deux améthystes, un lingot d'or. Tier 3 : bâton de tier 2, objet du thème, deux diamants, un éclat
de serment (donné par les raids). Tier 4 : jamais fabriqué, les raids les donnent.
"""
import json

TIER_1 = dict(wind_crescent='feather', life_thread='#flowers')   # les autres recettes de tier 1 sont écrites à la main, sur le même patron
TIER_2 = dict(starfall=('ember', 'glowstone'), thunder_lance=('afterimage', 'lightning_rod'), watchers=('snare_rune', 'ender_eye'), amass=('mirror_palm', 'iron_block'),
    abyss_orb=('water_lash', 'nautilus_shell'), ward=('mana_bulwark', 'shield'), raised_rampart=('apogee', 'obsidian'), frost_mines=('rime', 'packed_ice'),
    rune_mill=('ember', 'blaze_powder'), ink_doubles=('scarlet_shot', 'ink_sac'), clear_rain=('life_thread', 'water_bucket'), twin_gates=('runic_grapple', 'ender_pearl'),
    gust=('wind_crescent', 'feather'), bloom=('life_thread', 'flowering_azalea'), plunge=('apogee', 'ladder'), wind_road=('wind_crescent', 'breeze_rod'),
    oath_bell=('mana_bulwark', 'bell'), heartwood_grove=('life_thread', 'cherry_sapling'), copper_swarm=('steel_fan', 'honeycomb'),
    silence_chains=('runic_grapple', 'iron_chain'), golden_stream=('water_lash', 'gold_block'), first_dawn=('life_thread', 'sunflower'))
TIER_3 = dict(blade_dome=('ward', 'diamond_sword'), rift=('ink_doubles', 'echo_shard'), stasis=('starfall', 'clock'), cyclone=('abyss_orb', 'wind_charge'),
    void_maw=('ink_doubles', 'ender_eye'), thunder_dragon=('thunder_lance', 'dragon_breath'), sunpiercer=('rune_mill', 'spyglass'), tidal_bore=('abyss_orb', 'prismarine_crystals'),
    falcon_shell=('rune_mill', 'firework_rocket'), slow_hour=('twin_gates', 'clock'), sky_whale=('clear_rain', 'heart_of_the_sea'))

def save(spell, pattern, key):
    with open(f'src/main/resources/data/arcanum/recipe/{spell}_staff.json', 'w', encoding='utf-8', newline='\n') as f:
        json.dump(dict(type='minecraft:crafting_shaped', category='equipment', pattern=pattern, key=key, result=dict(id=f'arcanum:{spell}_staff', count=1), show_notification=False), f, indent=2)
        f.write('\n')

for spell, theme in TIER_1.items():
    save(spell, [' TF', ' SC', 'S  '], dict(T=theme.replace('#', '#minecraft:') if theme[0] == '#' else 'minecraft:' + theme, F='minecraft:flint', S='minecraft:stick', C='minecraft:copper_ingot'))
for spell, (base, theme) in TIER_2.items():
    save(spell, ['ATA', ' B ', ' G '], dict(A='minecraft:amethyst_shard', T='minecraft:' + theme, B=f'arcanum:{base}_staff', G='minecraft:gold_ingot'))
for spell, (base, theme) in TIER_3.items():
    save(spell, ['DTD', ' B ', ' O '], dict(D='minecraft:diamond', T='minecraft:' + theme, B=f'arcanum:{base}_staff', O='arcanum:oath_shard'))
