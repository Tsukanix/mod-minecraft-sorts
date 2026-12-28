"""Écrit les succès (advancements) d'Arcanum et leurs textes. À lancer depuis la racine du dépôt. Le code les donne (Feats.java)."""
import json
import pathlib
import re

DATA = pathlib.Path("src/main/resources/data/arcanum/advancement")
LANG = pathlib.Path("src/main/resources/assets/arcanum/lang")
# id : (parent, icône, cadre, (titre fr, texte fr), (titre en, texte en))
FEATS = {
    "root": (None, "arcanum:staff", "task", ("Arcanum", "Un bâton garde un geste. À toi de le refaire."), ("Arcanum", "A staff keeps a gesture. Yours to repeat.")),
    "tier_1": ("root", "arcanum:ember_staff", "task", ("Premier geste", "Fabrique un bâton de tier 1 : 2 bâtons, un lingot de cuivre, un silex et un objet du thème."), ("First Gesture", "Craft a tier 1 staff: 2 sticks, a copper ingot, a flint and a themed item.")),
    "tier_2": ("tier_1", "arcanum:thunder_lance_staff", "task", ("La main s'affirme", "Trouve un bâton de tier 2 dans un sanctuaire."), ("A Steadier Hand", "Find a tier 2 staff in a sanctuary.")),
    "tier_3": ("tier_2", "arcanum:cyclone_staff", "task", ("Ça tremble un peu", "Trouve un bâton de tier 3."), ("It Shakes a Little", "Find a tier 3 staff.")),
    "compass": ("tier_1", "arcanum:guardian_compass", "task", ("Quelqu'un attend", "Fabrique la boussole des gardiens : elle montre le lieu du prochain raid."), ("Someone Is Waiting", "Craft the guardian compass: it points to the next raid.")),
    "raid_colosseum": ("compass", "arcanum:garance_ribbon", "goal", ("Elle peut rentrer", "Bats Garance Rohl, le Champion sans couronne."), ("She Can Go Home", "Defeat Garance Rohl, the Uncrowned Champion.")),
    "raid_citadel": ("raid_colosseum", "arcanum:vault_nail", "goal", ("La porte tenait bien", "Bats Odon Brack, le Maître des engins."), ("The Gate Held Well", "Defeat Odon Brack, the Siegewright.")),
    "raid_forge": ("raid_citadel", "arcanum:ildric_tongs", "goal", ("Elle est droite", "Bats Ildric Vane, le Forgeron de magma."), ("It's Straight", "Defeat Ildric Vane, the Magma Smith.")),
    "raid_world_trees": ("raid_forge", "arcanum:patient_seed", "goal", ("Alors ça va", "Bats Liriane Aube, le Cœur-racine."), ("Then So Am I", "Defeat Liriane Aube, the Rootheart.")),
    "raid_cathedral": ("raid_world_trees", "arcanum:silver_mouth", "goal", ("C'est juste", "Bats Sébille Morn, la Chantre des abysses."), ("In Tune", "Defeat Sébille Morn, the Abyssal Cantor.")),
    "raid_sky_isles": ("raid_cathedral", "arcanum:anchor_feather", "goal", ("Terre ? Déjà ?", "Réveille Corvin Hale et calme le Léviathan des nuées."), ("Land? Already?", "Wake Corvin Hale and calm the Cloud Leviathan.")),
    "raid_necropolis": ("raid_sky_isles", "arcanum:pit_key", "goal", ("Il restait une place", "Bats Hector Lys, le Roi sans tombe."), ("One Place Left", "Defeat Hector Lys, the Tombless King.")),
    "raid_sand_temple": ("raid_necropolis", "arcanum:golden_lid", "goal", ("Fermer les yeux", "Bats Nadir Sol, le Gardien aux mille yeux."), ("Close Your Eyes", "Defeat Nadir Sol, the Thousand-Eyed Warden.")),
    "raid_bridge": ("raid_sand_temple", "arcanum:broken_link", "goal", ("Assieds-toi un peu", "Libère Brume Oster, le Titan enchaîné."), ("Sit for a While", "Free Brume Oster, the Chained Titan.")),
    "raid_library": ("raid_bridge", "arcanum:torn_page", "goal", ("La page manquante", "Pousse Ephraïm Quill, l'Archiviste, à avouer."), ("The Missing Page", "Make Ephraim Quill, the Archivist, confess.")),
    "raid_battlefield": ("raid_library", "arcanum:cracked_helm", "challenge", ("Le quinzième geste", "Rends son nom au Général des cendres."), ("The Fifteenth Gesture", "Give the Ashen General back a name.")),
    "tier_4": ("raid_colosseum", "arcanum:cosmic_goal_staff", "goal", ("Un geste interdit", "Reçois un ultime, donné par un gardien."), ("A Forbidden Gesture", "Receive an ultimate, given by a guardian.")),
    "heroic": ("raid_colosseum", "minecraft:golden_sword", "challenge", ("On recommence ?", "Gagne un raid en héroïque."), ("Again?", "Win a raid on heroic.")),
    "mythic": ("heroic", "minecraft:netherite_sword", "challenge", ("Digne de l'Accord", "Gagne un raid en mythique."), ("Worthy of the Accord", "Win a raid on mythic.")),
    "all_guardians": ("raid_battlefield", "arcanum:oath_shard", "challenge", ("Le dernier silence", "Bats les onze gardiens."), ("The Last Silence", "Defeat all eleven guardians.")),
    "archmage": ("tier_3", "arcanum:archmage_robe", "goal", ("Habillé pour ça", "Porte les quatre pièces de l'archimage."), ("Dressed for It", "Carry all four archmage pieces.")),
    "master_staff": ("tier_4", "arcanum:memory_staff", "challenge", ("Tous les gestes", "Fabrique le bâton des souvenirs."), ("Every Gesture", "Craft the Staff of Memories.")),
    "parry": ("tier_1", "minecraft:shield", "task", ("Pas cette fois", "Pare un coup au bon moment."), ("Not This Time", "Parry a blow at the right moment.")),
    "rescue": ("compass", "minecraft:golden_apple", "task", ("Debout !", "Relève un allié tombé pendant un raid."), ("On Your Feet!", "Raise a fallen ally during a raid.")),
}

DATA.mkdir(parents=True, exist_ok=True)
fr, en = {}, {}
for id, (parent, icon, frame, f, e) in FEATS.items():
    display = {"icon": {"id": icon}, "title": {"translate": f"advancement.arcanum.{id}"}, "description": {"translate": f"advancement.arcanum.{id}.desc"},
               "frame": frame, "announce_to_chat": parent is not None, "show_toast": parent is not None}
    value = {"criteria": {"done": {"trigger": "minecraft:impossible"}}, "display": display, "requirements": [["done"]]}
    if parent:
        value = {"parent": "arcanum:" + parent, **value}
    else:
        display["background"] = "minecraft:block/deepslate_tiles"
    (DATA / f"{id}.json").write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8", newline="\n")
    for out, (title, text) in ((fr, f), (en, e)):
        out[f"advancement.arcanum.{id}"] = title
        out[f"advancement.arcanum.{id}.desc"] = text
for name, texts in (("fr_fr", fr), ("fr_ca", fr), ("en_us", en)):  # remplace les anciens textes, ajoute les nouveaux à la fin
    p = LANG / (name + ".json")
    t = p.read_text(encoding="utf-8")
    t = re.sub(r'\n  "advancement\.arcanum\.[^\n]*', "", t).rstrip()
    t = t[:-1].rstrip().rstrip(",")
    t += "".join(f",\n  {json.dumps(k)}: {json.dumps(v, ensure_ascii=False)}" for k, v in texts.items()) + "\n}\n"
    json.loads(t)
    p.write_text(t, encoding="utf-8", newline="\r\n")
