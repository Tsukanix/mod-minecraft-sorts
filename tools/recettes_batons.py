"""Recettes des bâtons de tier 2 et 3 : on améliore un bâton plus petit. Lancer depuis la racine du dépôt : python tools/recettes_batons.py

Tier 2 : bâton de tier 1, objet du thème, deux améthystes, un lingot d'or. Tier 3 : bâton de tier 2, objet du thème, deux diamants, un éclat
de serment (donné par les raids). Tier 4 : jamais fabriqué, les raids les donnent.
"""
import json

TIER_2 = dict(starfall=('ember', 'glowstone'), thunder_lance=('afterimage', 'lightning_rod'), watchers=('snare_rune', 'ender_eye'), amass=('mirror_palm', 'iron_block'),
    abyss_orb=('water_lash', 'nautilus_shell'), ward=('mana_bulwark', 'shield'), raised_rampart=('apogee', 'obsidian'), frost_mines=('rime', 'packed_ice'),
    rune_mill=('ember', 'blaze_powder'), ink_doubles=('scarlet_shot', 'ink_sac'), clear_rain=('life_thread', 'water_bucket'), twin_gates=('runic_grapple', 'ender_pearl'))
TIER_3 = dict(blade_dome=('ward', 'diamond_sword'), rift=('ink_doubles', 'echo_shard'), stasis=('starfall', 'clock'), cyclone=('abyss_orb', 'wind_charge'),
    void_maw=('ink_doubles', 'ender_eye'), golden_stream=('clear_rain', 'gold_block'), thunder_dragon=('thunder_lance', 'dragon_breath'), star_sigils=('starfall', 'amethyst_block'),
    sunpiercer=('rune_mill', 'spyglass'), tidal_bore=('abyss_orb', 'prismarine_crystals'), silence_chains=('watchers', 'iron_chain'), falcon_shell=('rune_mill', 'firework_rocket'),
    copper_swarm=('amass', 'honeycomb'), slow_hour=('twin_gates', 'clock'), storm_regalia=('thunder_lance', 'lightning_rod'), wind_road=('twin_gates', 'breeze_rod'),
    oath_bell=('ward', 'bell'), heartwood_grove=('clear_rain', 'cherry_sapling'))

def save(spell, pattern, key):
    with open(f'src/main/resources/data/arcanum/recipe/{spell}_staff.json', 'w', encoding='utf-8', newline='\n') as f:
        json.dump(dict(type='minecraft:crafting_shaped', category='equipment', pattern=pattern, key=key, result=dict(id=f'arcanum:{spell}_staff', count=1), show_notification=False), f, indent=2)
        f.write('\n')

for spell, (base, theme) in TIER_2.items():
    save(spell, ['ATA', ' B ', ' G '], dict(A='minecraft:amethyst_shard', T='minecraft:' + theme, B=f'arcanum:{base}_staff', G='minecraft:gold_ingot'))
for spell, (base, theme) in TIER_3.items():
    save(spell, ['DTD', ' B ', ' O '], dict(D='minecraft:diamond', T='minecraft:' + theme, B=f'arcanum:{base}_staff', O='arcanum:oath_shard'))
