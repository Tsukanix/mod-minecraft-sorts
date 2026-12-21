"""Génère le pack de données intégré « Royaume médiéval » (resourcepacks/medieval_realm).

Tout est fait maison, par programme :
  - relief : copie des fonctions de densité vanilla offset / factor / jaggedness du monde normal,
    mélangées vers celles du monde « amplifié » => montagnes bien plus hautes, plaines gardées ;
  - cités : gabarits NBT (place du château, parvis de la cathédrale, grand marché, rues, maisons
    à colombages, échoppes, taverne, portes fortifiées, tours de garde) assemblés par jigsaw.

Usage (depuis la racine du dépôt) :
  python3 tools/medieval/generer_cite.py --vanilla <dossier mcmeta 26.4-data> [--blocs blocks.json]

--vanilla : extraction des données vanilla 26.4 (github.com/misode/mcmeta, tag 26.4-data), pour
            relire les fonctions de densité à mélanger.
--blocs   : (facultatif) blocks/data.json du tag 26.4-summary de mcmeta, pour vérifier chaque bloc
            et chaque propriété avant d'écrire les gabarits.
Ne pas importer ce script depuis tools/ (pas de __pycache__ à committer).
"""
import argparse
import json
import math
import os
import random
import sys

sys.dont_write_bytecode = True
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from nbt_ecriture import Int, Double, ecrire  # noqa: E402

DATA_VERSION = 5136  # 26.4
RACINE = "src/main/resources/resourcepacks/medieval_realm"
NS = "arcanum"

STREET = "arcanum:street"
ENTRANCE = "arcanum:building_entrance"
BOTTOM = "minecraft:bottom"
P_STREETS = "arcanum:medieval/streets"
P_HOUSES = "arcanum:medieval/houses"
P_VILLAGERS = "minecraft:village/plains/villagers"
P_GOLEM = "minecraft:village/common/iron_golem"
P_CATS = "minecraft:village/common/cats"

BLOCS = None  # rempli par --blocs : {id: [props possibles, défauts]}


def nid(i):
    return i if ":" in i else "minecraft:" + i


# ---------------------------------------------------------------- gabarit


class Gabarit:
    def __init__(self, sx, sy, sz, nom):
        self.sx, self.sy, self.sz = sx, sy, sz
        self.nom = nom
        self.b = {}  # (x,y,z) -> (id, props dict, nbt dict|None)

    def dans(self, x, y, z):
        return 0 <= x < self.sx and 0 <= y < self.sy and 0 <= z < self.sz

    def set(self, x, y, z, bid, nbt=None, **props):
        if not self.dans(x, y, z):
            raise ValueError(f"{self.nom} : ({x},{y},{z}) hors du gabarit {self.sx}x{self.sy}x{self.sz}")
        self.b[(x, y, z)] = (nid(bid), {k: str(v).lower() for k, v in props.items()}, nbt)

    def get(self, x, y, z):
        v = self.b.get((x, y, z))
        return v[0] if v else None

    def fill(self, x0, y0, z0, x1, y1, z1, bid, **props):
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1):
                    self.set(x, y, z, bid, **props)

    def air(self, x0, y0, z0, x1, y1, z1):
        self.fill(x0, y0, z0, x1, y1, z1, "air")

    def jigsaw(self, x, y, z, orientation, name, target, pool, final_state, joint="aligned"):
        nbt = {
            "joint": joint,
            "final_state": final_state,
            "name": name,
            "pool": pool,
            "id": "minecraft:jigsaw",
            "target": target,
            "selection_priority": Int(0),
            "placement_priority": Int(0),
        }
        self.set(x, y, z, "jigsaw", nbt=nbt, orientation=orientation)

    def habitant(self, x, y, z, sol, pool=P_VILLAGERS):
        """Jigsaw vers le haut : fait apparaître un villageois (ou chat, golem) juste au-dessus."""
        self.jigsaw(x, y, z, "up_north", BOTTOM, BOTTOM, pool, sol, joint="rollable")

    # -------- connexions des barrières / murets / vitres

    def _plein(self, bid):
        if bid is None:
            return False
        n = bid.split(":")[1]
        creux = ("air", "structure_void", "jigsaw", "stairs", "slab", "fence", "pane", "bars", "_wall",
                 "door", "trapdoor", "lantern", "torch", "bed", "ladder", "banner", "carpet", "candle",
                 "campfire", "bell", "pot", "water", "lectern", "grindstone", "brewing_stand", "cauldron",
                 "anvil", "chest", "stonecutter", "chain", "button", "plate", "flower", "rose", "sapling")
        return not any(c in n for c in creux)

    def _famille(self, bid):
        if bid is None:
            return None
        n = bid.split(":")[1]
        if n.endswith("_fence") and "nether" not in n:
            return "fence"
        if n.endswith("pane") or n == "iron_bars":
            return "pane"
        if n.endswith("_wall") and not any(s in n for s in ("banner", "torch", "sign", "head", "skull", "fan")):
            return "wall"
        return None

    def connecter(self):
        dirs = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0)}
        maj = {}
        for (x, y, z), (bid, props, nbt) in self.b.items():
            fam = self._famille(bid)
            if fam is None:
                continue
            p = dict(props)
            for d, (dx, dy, dz) in dirs.items():
                v = self.get(x + dx, y, z + dz)
                vf = self._famille(v)
                lien = self._plein(v) or vf == fam or (fam in ("pane", "wall") and vf in ("pane", "wall"))
                if fam == "wall":
                    p[d] = "low" if lien else "none"
                else:
                    p[d] = "true" if lien else "false"
            if fam == "wall":
                p["up"] = "true"
            maj[(x, y, z)] = (bid, p, nbt)
        self.b.update(maj)

    # -------- vérif + écriture

    def verifier(self):
        if BLOCS is None:
            return
        for pos, (bid, props, _) in self.b.items():
            n = bid.split(":")[1]
            if n not in BLOCS:
                raise ValueError(f"{self.nom} : bloc inconnu en 26.4 : {bid} @ {pos}")
            possibles = BLOCS[n][0] if BLOCS[n] else {}
            for k, v in props.items():
                if k not in possibles or v not in possibles[k]:
                    raise ValueError(f"{self.nom} : propriété invalide {bid}[{k}={v}] @ {pos} (possibles : {possibles})")

    def ecrire(self, chemin):
        self.connecter()
        self.verifier()
        palette, index, blocs = [], {}, []
        for (x, y, z) in sorted(self.b, key=lambda p: (p[1], p[2], p[0])):
            bid, props, nbt = self.b[(x, y, z)]
            cle = (bid, tuple(sorted(props.items())))
            if cle not in index:
                index[cle] = len(palette)
                e = {"id": bid}
                if props:
                    e["properties"] = dict(sorted(props.items()))
                palette.append(e)
            bloc = {"pos": [Int(x), Int(y), Int(z)], "state": Int(index[cle])}
            if nbt is not None:
                bloc["nbt"] = nbt
            blocs.append(bloc)
        racine = {
            "size": [Int(self.sx), Int(self.sy), Int(self.sz)],
            "entities": [],
            "blocks": blocs,
            "palette": palette,
            "DataVersion": Int(DATA_VERSION),
        }
        os.makedirs(os.path.dirname(chemin), exist_ok=True)
        ecrire(chemin, racine)
        return len(blocs)


# ---------------------------------------------------------------- petits éléments


def pave(rng, bord=False):
    if bord:
        return rng.choice(["stone_bricks", "stone_bricks", "polished_andesite", "cracked_stone_bricks"])
    r = rng.random()
    if r < 0.45:
        return "cobblestone"
    if r < 0.65:
        return "stone_bricks"
    if r < 0.78:
        return "andesite"
    if r < 0.88:
        return "mossy_cobblestone"
    if r < 0.95:
        return "polished_andesite"
    return "cracked_stone_bricks"


def lampadaire(g, x, z, y=1):
    g.set(x, y, z, "stone_brick_wall")
    g.set(x, y + 1, z, "spruce_fence")
    g.set(x, y + 2, z, "spruce_fence")
    g.set(x, y + 3, z, "lantern", hanging="false")


COULEURS_ETAL = ["red", "yellow", "blue", "green", "orange", "purple", "white", "cyan", "lime", "magenta"]
MARCHANDISES = ["hay_block", "melon", "pumpkin", "barrel", "barrel", "composter", "bookshelf", "cauldron",
                "smoker", "loom", "fletching_table", "carved_pumpkin", "dried_kelp_block", "bee_nest"]


def etal(g, x0, z0, rng, couleur=None, y=1, face="north"):
    """Étal de marché 3x3 : 4 poteaux, auvent en laine, marchandises."""
    c = couleur or rng.choice(COULEURS_ETAL)
    for dx in (0, 2):
        for dz in (0, 2):
            g.set(x0 + dx, y, z0 + dz, "spruce_fence")
            g.set(x0 + dx, y + 1, z0 + dz, "spruce_fence")
    for dx in range(3):
        for dz in range(3):
            g.set(x0 + dx, y + 2, z0 + dz, f"{c}_wool_slab", type="bottom")
    g.set(x0 + 1, y + 2, z0 + 1, f"{c}_wool")
    # comptoir côté face + marchandises au fond
    zc = z0 if face == "north" else z0 + 2
    zf = z0 + 2 if face == "north" else z0
    g.set(x0 + 1, y, zc, "spruce_slab", type="top")
    m = rng.choice(MARCHANDISES)
    props = {}
    if m in ("barrel",):
        props = {"facing": "up"}
    if m in ("smoker", "loom", "carved_pumpkin", "bee_nest"):
        props = {"facing": face}
    if m == "bee_nest":
        m, props = "barrel", {"facing": "up"}
    g.set(x0 + 1, y, zf, m, **props)


def puits(g, x0, z0, y=0):
    """Puits 5x5 (eau, toit de bois)."""
    g.fill(x0, y, z0, x0 + 4, y, z0 + 4, "stone_bricks")
    g.fill(x0, y + 1, z0, x0 + 4, y + 1, z0 + 4, "stone_brick_wall")
    g.fill(x0 + 1, y + 1, z0 + 1, x0 + 3, y + 1, z0 + 3, "air")
    g.fill(x0 + 1, y, z0 + 1, x0 + 3, y, z0 + 3, "water", level=0)
    for dx in (0, 4):
        for dz in (0, 4):
            g.set(x0 + dx, y + 2, z0 + dz, "spruce_fence")
            g.set(x0 + dx, y + 3, z0 + dz, "spruce_fence")
    g.fill(x0, y + 4, z0, x0 + 4, y + 4, z0 + 4, "spruce_slab", type="bottom")
    g.set(x0 + 2, y + 4, z0 + 2, "spruce_planks")
    g.set(x0 + 2, y + 3, z0 + 2, "iron_chain", axis="y")


def fontaine(g, cx, cz, y=0):
    """Fontaine 7x7 : bassin d'eau et colonne centrale qui crache de l'eau."""
    for dx in range(-3, 4):
        for dz in range(-3, 4):
            bord = abs(dx) == 3 or abs(dz) == 3
            g.set(cx + dx, y, cz + dz, "stone_bricks")
            if bord:
                g.set(cx + dx, y + 1, cz + dz, "stone_brick_slab", type="bottom")
            else:
                g.set(cx + dx, y + 1, cz + dz, "water", level=0)
    for yy in range(1, 5):
        g.set(cx, y + yy, cz, "chiseled_stone_bricks" if yy in (1, 4) else "stone_brick_wall")
    g.set(cx, y + 5, cz, "water", level=0)


# ---------------------------------------------------------------- maisons


ROOFS = [("dark_oak_stairs", "dark_oak_planks"), ("spruce_stairs", "spruce_planks"),
         ("brick_stairs", "bricks"), ("deepslate_tile_stairs", "deepslate_tiles"),
         ("nether_brick_stairs", "nether_bricks"), ("mud_brick_stairs", "mud_bricks")]
FRAMES = ["dark_oak", "spruce", "oak", "dark_oak"]
INFILLS = ["white_terracotta", "white_terracotta", "packed_mud", "calcite", "bricks", "light_gray_terracotta"]
BASES = ["cobblestone", "stone_bricks", "cobblestone", "polished_andesite"]
FLOORS = ["spruce_planks", "oak_planks", "dark_oak_planks"]
DOORS = ["spruce_door", "dark_oak_door", "oak_door"]
BEDS = ["red", "blue", "green", "yellow", "white", "brown", "cyan", "purple", "orange"]

METIERS = {
    "maison": None,
    "boulangerie": ("smoker", {"facing": "north"}),
    "forge": ("blast_furnace", {"facing": "north"}),
    "armurerie": ("smithing_table", {}),
    "armes": ("grindstone", {"face": "floor", "facing": "north"}),
    "librairie": ("lectern", {"facing": "north"}),
    "cartographe": ("cartography_table", {}),
    "tisserand": ("loom", {"facing": "north"}),
    "tanneur": ("cauldron", {}),
    "pecheur": ("barrel", {"facing": "up"}),
    "apothicaire": ("brewing_stand", {}),
    "macon": ("stonecutter", {"facing": "north"}),
    "fleches": ("fletching_table", {}),
    "fermier": ("composter", {}),
    "taverne": ("barrel", {"facing": "up"}),
}


def maison(nom, w, d, etages, rng, metier="maison"):
    """Maison de ville à colombages, pignon sur rue, étages en encorbellement.

    Face avant au nord (z=0 : perron + encorbellement), entrée au milieu (x=w//2).
    y=0 : sol au niveau du terrain ; chaque étage fait 4 blocs.
    """
    frame = rng.choice(FRAMES)
    log = f"{frame}_log"
    beam = f"stripped_{frame}_log"
    infill = rng.choice(INFILLS)
    base = rng.choice(BASES)
    roof_st, roof_full = rng.choice(ROOFS)
    floor = rng.choice(FLOORS)
    door = rng.choice(DOORS)
    lits = rng.choice(BEDS)
    couches = (w + 1) // 2
    Y = 4 * etages  # plancher du grenier
    cheminee = rng.random() < 0.6 and w >= 7
    sy = Y + couches + (3 if cheminee else 1)
    g = Gabarit(w, sy, d, nom)
    cx = w // 2

    # vide intérieur (efface le terrain) sur tout le volume du bâtiment
    g.air(0, 1, 0, w - 1, sy - 1, d - 1)

    # rez-de-chaussée : z=1..d-1 ; perron z=0
    g.fill(0, 0, 0, w - 1, 0, 0, base)
    g.fill(0, 0, 1, w - 1, 0, d - 1, base)
    g.fill(1, 0, 2, w - 2, 0, d - 2, floor)
    for y in range(1, 4):
        for x in range(w):
            for z in (1, d - 1):
                g.set(x, y, z, base)
        for z in range(1, d):
            for x in (0, w - 1):
                g.set(x, y, z, base)
    for x in (0, w - 1):
        for z in (1, d - 1):
            g.fill(x, 1, z, x, 3, z, log, axis="y")
    # porte + fenêtres du rez-de-chaussée
    g.set(cx, 1, 1, door, half="lower", facing="south", hinge="left", open="false", powered="false")
    g.set(cx, 2, 1, door, half="upper", facing="south", hinge="left", open="false", powered="false")
    for x in range(1, w - 1):
        if abs(x - cx) >= 2 and x % 2 == 1:
            g.set(x, 2, 1, "glass_pane")
    for z in range(3, d - 2, 3):
        g.set(0, 2, z, "glass_pane")
        g.set(w - 1, 2, z, "glass_pane")
    g.set(cx - 1 if cx - 1 > 0 else cx + 1, 3, 0, "wall_torch", facing="north") if w >= 7 else None
    # perron : marche devant la porte
    g.jigsaw(cx, 0, 0, "north_up", ENTRANCE, ENTRANCE, "minecraft:empty", nid(base))

    # étages : z=0..d-1 (encorbellement d'un bloc au-dessus du perron)
    for k in range(1, etages + 1):
        y0 = 4 * k
        # plancher + poutres de rive
        g.fill(0, y0, 0, w - 1, y0, d - 1, floor)
        for x in range(w):
            g.set(x, y0, 0, beam, axis="x")
            g.set(x, y0, d - 1, beam, axis="x")
        for z in range(1, d - 1):
            g.set(0, y0, z, beam, axis="z")
            g.set(w - 1, y0, z, beam, axis="z")
        if k == etages:
            break  # dernier plancher = sol du grenier
        for y in range(y0 + 1, y0 + 4):
            for x in range(w):
                for z in (0, d - 1):
                    g.set(x, y, z, infill)
            for z in range(d):
                for x in (0, w - 1):
                    g.set(x, y, z, infill)
        # colombages : poteaux aux coins et tous les 2-3 blocs, croix de Saint-André au milieu
        for x in range(0, w, 2 if w <= 7 else 3):
            for z in (0, d - 1):
                g.fill(x, y0 + 1, z, x, y0 + 3, z, log, axis="y")
        for x in (w - 1,):
            for z in (0, d - 1):
                g.fill(x, y0 + 1, z, x, y0 + 3, z, log, axis="y")
        for z in range(0, d, 3):
            for x in (0, w - 1):
                g.fill(x, y0 + 1, z, x, y0 + 3, z, log, axis="y")
        for x in (0, w - 1):
            g.fill(x, y0 + 1, d - 1, x, y0 + 3, d - 1, log, axis="y")
        # fenêtres
        for x in range(1, w - 1):
            if g.get(x, y0 + 2, 0) == nid(infill):
                g.set(x, y0 + 2, 0, "glass_pane")
                g.set(x, y0 + 2, d - 1, "glass_pane")
        for z in range(1, d - 1):
            if g.get(0, y0 + 2, z) == nid(infill) and z % 2 == 0:
                g.set(0, y0 + 2, z, "glass_pane")
                g.set(w - 1, y0 + 2, z, "glass_pane")
        # bacs à fleurs sous quelques fenêtres de façade
        for x in range(1, w - 1):
            if g.get(x, y0 + 2, 0) == nid("glass_pane") and rng.random() < 0.5:
                g.set(x, y0 + 1, 0, "spruce_trapdoor", facing="south", half="top", open="false")

    # toit à deux pans, faîtage perpendiculaire à la rue (pignon sur rue)
    for i in range(couches):
        y = Y + i
        xa, xb = i, w - 1 - i
        for z in range(d):
            if xa < xb:
                g.set(xa, y, z, roof_st, facing="east", half="bottom")
                g.set(xb, y, z, roof_st, facing="west", half="bottom")
            elif xa == xb:
                g.set(xa, y, z, roof_full)
        # pignons avant / arrière
        for x in range(xa + 1, xb):
            for z in (0, d - 1):
                g.set(x, y, z, infill if i % 3 else beam, **({} if i % 3 else {"axis": "x"}))
        if i == 1 and xb - xa >= 4:
            g.set(cx, y, 0, "glass_pane")
            g.set(cx, y, d - 1, "glass_pane")
    # sous-face des pans : planches pour boucher les trous vus de l'intérieur
    # cheminée en briques avec feu de camp qui fume
    if cheminee:
        xc, zc = w - 2, d - 2
        top = Y + 1 + 2
        for y in range(1, top + 1):
            g.set(xc, y, zc, "bricks")
        g.set(xc, top + 1, zc, "campfire", lit="true", signal_fire="false", facing="north", waterlogged="false")
        g.set(xc, 1, zc - 1 if zc - 1 > 1 else zc, "furnace", facing="north") if d >= 8 else None

    # intérieur : échelle, lits, lanternes, coffre, métier
    xl, zl = 1, d - 2
    for y in range(1, Y + 1):
        g.set(xl, y, zl, "ladder", facing="east")
    lit_x = w - 2 if not cheminee else max(2, w - 3)
    for k in range(1, etages):
        y0 = 4 * k
        if lit_x != xl and d >= 7:
            g.set(lit_x, y0 + 1, d - 4, f"{lits}_bed", part="foot", facing="south", occupied="false")
            g.set(lit_x, y0 + 1, d - 3, f"{lits}_bed", part="head", facing="south", occupied="false")
        g.set(cx, y0 + 3, 2, "lantern", hanging="true")
        if w >= 7:
            g.set(1, y0 + 1, 1, "chest", facing="east", type="single", waterlogged="false")
    g.set(cx, 3, d - 3 if d - 3 > 2 else 2, "lantern", hanging="true")
    job = METIERS.get(metier)
    if job:
        bid, props = job
        g.set(w - 2, 1, 2, bid, **props)
    if metier == "taverne":
        for x in range(2, w - 2, 3):
            g.set(x, 1, d // 2, "spruce_fence")
            g.set(x, 2, d // 2, "spruce_pressure_plate", powered="false")
        for z in range(2, d - 2):
            g.set(1, 1, z, "barrel", facing="up") if z % 2 == 0 and z != zl else None
    if metier == "librairie":
        for z in range(2, d - 2):
            if z != zl:
                g.set(w - 2, 2, z, "bookshelf")
    # villageois au rez-de-chaussée
    g.habitant(cx, 0, d // 2 + (1 if d >= 9 else 0), nid(floor))
    if w >= 9 and etages >= 2:
        g.habitant(cx + 1, 4, d // 2, nid(floor))
    return g


# ---------------------------------------------------------------- rues


def rue(nom, rng, longueur=16, villageois=True, lampes=True):
    """Rue pavée de 7 de large le long de z, sorties nord/sud, façades à l'ouest et à l'est."""
    w = 7
    g = Gabarit(w, 5, longueur, nom)
    for z in range(longueur):
        for x in range(w):
            g.set(x, 0, z, pave(rng, bord=x in (0, w - 1)))
    g.jigsaw(3, 1, 0, "north_up", STREET, STREET, P_STREETS, "minecraft:structure_void")
    g.jigsaw(3, 1, longueur - 1, "south_up", STREET, STREET, P_STREETS, "minecraft:structure_void")
    for z in range(2, longueur - 1, 5):
        g.jigsaw(0, 1, z, "west_up", ENTRANCE, ENTRANCE, P_HOUSES, "minecraft:structure_void")
        g.jigsaw(w - 1, 1, z, "east_up", ENTRANCE, ENTRANCE, P_HOUSES, "minecraft:structure_void")
    if lampes:
        lampadaire(g, 0, 5)
        lampadaire(g, w - 1, 10)
    if villageois:
        g.habitant(3, 0, longueur // 2, "minecraft:cobblestone")
    return g


def carrefour(nom, rng, sorties):
    """Croisement 7x7 : sorties parmi north/south/west/east."""
    g = Gabarit(7, 5, 7, nom)
    for x in range(7):
        for z in range(7):
            g.set(x, 0, z, pave(rng))
    pos = {"north": (3, 0), "south": (3, 6), "west": (0, 3), "east": (6, 3)}
    for s in sorties:
        x, z = pos[s]
        g.jigsaw(x, 1, z, f"{s}_up", STREET, STREET, P_STREETS, "minecraft:structure_void")
    # côtés fermés : façades de maisons
    for s in set(pos) - set(sorties):
        x, z = pos[s]
        g.jigsaw(x, 1, z, f"{s}_up", ENTRANCE, ENTRANCE, P_HOUSES, "minecraft:structure_void")
    lampadaire(g, 0 if "west" not in sorties else 6, 0 if "north" not in sorties else 6)
    return g


def placette(nom, rng):
    """Petite place 17x17 avec puits, deux étals, maisons tout autour."""
    n = 17
    g = Gabarit(n, 6, n, nom)
    for x in range(n):
        for z in range(n):
            g.set(x, 0, z, pave(rng, bord=x in (0, n - 1) or z in (0, n - 1)))
    puits(g, 6, 6)
    etal(g, 2, 2, rng)
    etal(g, 12, 12, rng, face="south")
    lampadaire(g, 2, 12)
    lampadaire(g, 14, 4)
    m = n // 2
    for s, (x, z) in {"north": (m, 0), "south": (m, n - 1), "west": (0, m), "east": (n - 1, m)}.items():
        g.jigsaw(x, 1, z, f"{s}_up", STREET, STREET, P_STREETS, "minecraft:structure_void")
    for x in (3, 13):
        g.jigsaw(x, 1, 0, "north_up", ENTRANCE, ENTRANCE, P_HOUSES, "minecraft:structure_void")
        g.jigsaw(x, 1, n - 1, "south_up", ENTRANCE, ENTRANCE, P_HOUSES, "minecraft:structure_void")
    for z in (3, 13):
        g.jigsaw(0, 1, z, "west_up", ENTRANCE, ENTRANCE, P_HOUSES, "minecraft:structure_void")
        g.jigsaw(n - 1, 1, z, "east_up", ENTRANCE, ENTRANCE, P_HOUSES, "minecraft:structure_void")
    g.habitant(4, 0, 9, "minecraft:cobblestone")
    g.habitant(11, 0, 6, "minecraft:cobblestone")
    g.habitant(9, 0, 13, "minecraft:cobblestone", pool=P_CATS)
    return g


# ---------------------------------------------------------------- remparts / portes / tours


def creneaux(g, x0, z0, x1, z1, y, bloc="stone_bricks"):
    """Merlons un bloc sur deux sur le pourtour du rectangle."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                if (x + z) % 2 == 0:
                    g.set(x, y, z, bloc)


def tour(g, x0, z0, cote, h, y=0, toit=None, porte=None):
    """Tour carrée creuse en pierre, sols tous les 5 blocs, créneaux (ou toit pointu)."""
    x1, z1 = x0 + cote - 1, z0 + cote - 1
    g.air(x0, y + 1, z0, x1, y + h, z1)
    for yy in range(y, y + h + 1):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1) or yy == y:
                    g.set(x, yy, z, "stone_bricks")
        if yy > y and (yy - y) % 5 == 0:
            g.fill(x0 + 1, yy, z0 + 1, x1 - 1, yy, z1 - 1, "spruce_planks")
        if yy > y and (yy - y) % 5 == 3 and cote >= 5:
            mx, mz = (x0 + x1) // 2, (z0 + z1) // 2
            for (ax, az) in ((mx, z0), (mx, z1), (x0, mz), (x1, mz)):
                g.set(ax, yy, az, "iron_bars")
    # échelle dans un coin intérieur
    for yy in range(y + 1, y + h + 1):
        g.set(x0 + 1, yy, z0 + 1, "ladder", facing="south")
    if toit:
        st, full = toit
        couches = (cote + 1) // 2
        for i in range(couches):
            yy = y + h + 1 + i
            a, b = x0 + i, x1 - i
            c, e = z0 + i, z1 - i
            if a > b or c > e:
                break
            if a == b or c == e:
                g.fill(a, yy, c, b, yy, e, full)
                continue
            for x in range(a, b + 1):
                g.set(x, yy, c, st, facing="south", half="bottom")
                g.set(x, yy, e, st, facing="north", half="bottom")
            for z in range(c + 1, e):
                g.set(a, yy, z, st, facing="east", half="bottom")
                g.set(b, yy, z, st, facing="west", half="bottom")
            if a + 1 <= b - 1 and c + 1 <= e - 1:
                g.fill(a + 1, yy, c + 1, b - 1, yy, e - 1, full)
        g.set((x0 + x1) // 2, y + h + 1 + couches, (z0 + z1) // 2, "lightning_rod", facing="up")
    else:
        g.fill(x0, y + h, z0, x1, y + h, z1, "stone_bricks")
        g.fill(x0 + 1, y + h, z0 + 1, x1 - 1, y + h, z1 - 1, "spruce_planks")
        creneaux(g, x0, z0, x1, z1, y + h + 1)
        g.set(x0 + 1, y + h, z0 + 1, "spruce_trapdoor", facing="south", half="top", open="true")
    if porte:
        px, pz, fac = porte
        g.set(px, y + 1, pz, "spruce_door", half="lower", facing=fac, hinge="left", open="false", powered="false")
        g.set(px, y + 2, pz, "spruce_door", half="upper", facing=fac, hinge="left", open="false", powered="false")


def muraille(g, x0, x1, z0, h, ep=3, y=0):
    """Pan de rempart le long de x (z0..z0+ep-1), chemin de ronde crénelé."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z0 + ep):
            g.fill(x, y, z, x, y + h, z, "stone_bricks")
        g.set(x, y + h, z0 + 1, "spruce_planks") if ep >= 3 else None
        if x % 2 == 0:
            g.set(x, y + h + 1, z0, "stone_bricks")
            g.set(x, y + h + 1, z0 + ep - 1, "stone_bricks")


def porte_fortifiee(nom, rng, remparts=0):
    """Porte de ville : deux tours, passage voûté avec herse, bout de rempart de chaque côté.

    Côté ville au nord (jigsaw de rue en (cx,1,0)), la route continue vers le sud hors des murs.
    """
    cote = 7
    passage = 5
    w = 2 * cote + passage + 2 * remparts
    d = 9
    h = 16
    g = Gabarit(w, h + 9, d, nom)
    cx = w // 2
    ox = remparts
    # sol pavé du passage
    for x in range(cx - 2, cx + 3):
        for z in range(d):
            g.set(x, 0, z, pave(rng))
    tour(g, ox, 1, cote, h, toit=rng.choice([None, ("deepslate_tile_stairs", "deepslate_tiles")]),
         porte=(ox + cote - 1, 4, "west"))
    tour(g, ox + cote + passage, 1, cote, h, toit=rng.choice([None, ("deepslate_tile_stairs", "deepslate_tiles")]),
         porte=(ox + cote + passage, 4, "east"))
    # corps de la porte au-dessus du passage
    xa, xb = ox + cote, ox + cote + passage - 1
    g.air(xa, 1, 1, xb, 6, d - 1)
    for x in range(xa, xb + 1):
        for z in range(2, d - 1):
            for y in range(7, 12):
                g.set(x, y, z, "stone_bricks")
        # voûte
        for z in (2, d - 2):
            g.set(x, 6, z, "stone_bricks" if x in (xa, xb) else "stone_brick_stairs", **(
                {} if x in (xa, xb) else {"facing": "west" if x < cx else "east", "half": "top"}))
    for x in range(xa, xb + 1):
        g.set(x, 6, d // 2, "iron_bars")  # herse relevée
        g.set(x, 5, d // 2, "iron_bars")
    creneaux(g, xa - 1, 2, xb + 1, d - 2, 12)
    g.fill(xa, 12, 3, xb, 12, d - 3, "air")
    # bannières sur la façade côté ville
    coul = rng.choice(["red", "blue", "yellow", "black"])
    for x in (xa, xb):
        g.set(x, 10, 1, f"{coul}_wall_banner", facing="north")
        g.set(x, 10, d - 1, f"{coul}_wall_banner", facing="south")
    # remparts
    if remparts:
        muraille(g, 0, ox - 1, 3, 9)
        muraille(g, w - ox, w - 1, 3, 9)
    g.jigsaw(cx, 1, 0, "north_up", STREET, STREET, "minecraft:empty", "minecraft:air")
    g.habitant(cx - 1, 0, 3, "minecraft:cobblestone", pool=P_GOLEM)
    return g


def poste_de_garde(nom, rng):
    """Petite tour de garde au bout d'une rue."""
    g = Gabarit(7, 20, 7, nom)
    tour(g, 0, 0, 7, 13, toit=rng.choice([None, ("dark_oak_stairs", "dark_oak_planks"), ("deepslate_tile_stairs", "deepslate_tiles")]),
         porte=(3, 0, "south"))
    g.jigsaw(3, 1, 0, "north_up", STREET, STREET, "minecraft:empty", "minecraft:air")
    return g


def cul_de_sac(nom, rng):
    """Bout de rue avec un puits et un lampadaire."""
    g = Gabarit(7, 6, 7, nom)
    for x in range(7):
        for z in range(7):
            g.set(x, 0, z, pave(rng))
    puits(g, 1, 2)
    lampadaire(g, 6, 6)
    g.jigsaw(3, 1, 0, "north_up", STREET, STREET, "minecraft:empty", "minecraft:structure_void")
    return g


# ---------------------------------------------------------------- centres


def place_paves(g, n, rng):
    for x in range(n):
        for z in range(n):
            g.set(x, 0, z, pave(rng, bord=x in (0, n - 1) or z in (0, n - 1)))


def sorties_place(g, n, maisons_par_cote=(5, 11, 29, 35)):
    m = n // 2
    for s, (x, z) in {"north": (m, 0), "south": (m, n - 1), "west": (0, m), "east": (n - 1, m)}.items():
        g.jigsaw(x, 1, z, f"{s}_up", STREET, STREET, P_STREETS, "minecraft:structure_void")
    for a in maisons_par_cote:
        if a >= n - 1:
            continue
        g.jigsaw(a, 1, 0, "north_up", ENTRANCE, ENTRANCE, P_HOUSES, "minecraft:structure_void")
        g.jigsaw(a, 1, n - 1, "south_up", ENTRANCE, ENTRANCE, P_HOUSES, "minecraft:structure_void")
        g.jigsaw(0, 1, a, "west_up", ENTRANCE, ENTRANCE, P_HOUSES, "minecraft:structure_void")
        g.jigsaw(n - 1, 1, a, "east_up", ENTRANCE, ENTRANCE, P_HOUSES, "minecraft:structure_void")


def place_du_chateau(nom, rng):
    """Grande place de 41x41 avec un donjon de 15x15 et quatre tourelles au centre."""
    n = 41
    H = 28
    g = Gabarit(n, H + 16, n, nom)
    place_paves(g, n, rng)
    k0, k1 = 13, 27  # donjon 15x15
    g.air(k0 - 2, 1, k0 - 2, k1 + 2, H + 14, k1 + 2)
    for y in range(0, H + 1):
        for x in range(k0, k1 + 1):
            for z in range(k0, k1 + 1):
                mur = x in (k0, k1) or z in (k0, k1)
                if mur or y == 0:
                    g.set(x, y, z, "stone_bricks" if y > 0 else "polished_andesite")
                elif y % 7 == 0:
                    g.set(x, y, z, "spruce_planks")
        if y > 0 and y % 7 == 4:
            for a in range(k0 + 3, k1 - 2, 3):
                for (x, z) in ((a, k0), (a, k1), (k0, a), (k1, a)):
                    g.set(x, y, z, "iron_bars")
                    g.set(x, y + 1, z, "iron_bars")
    creneaux(g, k0, k0, k1, k1, H + 1)
    # quatre tourelles 5x5 aux coins, plus hautes, toits pointus
    toit = rng.choice([("deepslate_tile_stairs", "deepslate_tiles"), ("dark_oak_stairs", "dark_oak_planks"),
                       ("brick_stairs", "bricks")])
    for (tx, tz) in ((k0 - 2, k0 - 2), (k1 - 2, k0 - 2), (k0 - 2, k1 - 2), (k1 - 2, k1 - 2)):
        tour(g, tx, tz, 5, H + 5, toit=toit)
    # porte principale (double) au nord + perron
    m = n // 2
    for y in range(1, 5):
        for x in (m - 1, m, m + 1):
            g.set(x, y, k0, "air")
    g.set(m - 1, 1, k0, "dark_oak_door", half="lower", facing="south", hinge="left", open="false", powered="false")
    g.set(m - 1, 2, k0, "dark_oak_door", half="upper", facing="south", hinge="left", open="false", powered="false")
    g.set(m + 1, 1, k0, "dark_oak_door", half="lower", facing="south", hinge="right", open="false", powered="false")
    g.set(m + 1, 2, k0, "dark_oak_door", half="upper", facing="south", hinge="right", open="false", powered="false")
    g.set(m, 1, k0, "dark_oak_door", half="lower", facing="south", hinge="left", open="true", powered="false")
    g.set(m, 2, k0, "dark_oak_door", half="upper", facing="south", hinge="left", open="true", powered="false")
    g.fill(m - 1, 3, k0, m + 1, 4, k0, "stone_bricks")
    g.set(m, 3, k0, "chiseled_stone_bricks")
    # bannières
    coul = rng.choice(["red", "blue", "purple", "yellow"])
    for a in (k0 + 3, k1 - 3):
        g.set(a, H - 3, k0 - 1, f"{coul}_wall_banner", facing="north")
        g.set(a, H - 3, k1 + 1, f"{coul}_wall_banner", facing="south")
        g.set(k0 - 1, H - 3, a, f"{coul}_wall_banner", facing="west")
        g.set(k1 + 1, H - 3, a, f"{coul}_wall_banner", facing="east")
    # intérieur : tapis rouge, trône, lustres, échelle jusqu'au toit
    for z in range(k0 + 1, k1):
        g.set(m, 1, z, "red_carpet")
    g.set(m, 1, k1 - 1, "gold_block")
    g.set(m, 2, k1 - 1, "dark_oak_stairs", facing="south", half="bottom")
    for y in range(1, H + 1):
        g.set(k0 + 1, y, k1 - 1, "ladder", facing="north")
    g.set(k0 + 1, H, k1 - 1, "spruce_trapdoor", facing="north", half="top", open="true")
    for f in range(0, H, 7):
        g.set(m, f + 6, m, "lantern", hanging="true")
        g.set(k0 + 2, f + 1, k0 + 1, "chest", facing="south", type="single", waterlogged="false")
    # place : étals, lampadaires, cloche, habitants
    for (x, z, f) in ((3, 3, "north"), (35, 3, "north"), (3, 35, "south"), (35, 35, "south"),
                      (7, 25, "north"), (31, 13, "south")):
        etal(g, x, z, rng, face=f)
    for (x, z) in ((10, 10), (30, 10), (10, 30), (30, 30), (m - 3, 5), (m + 3, 5), (m - 3, 35), (m + 3, 35)):
        lampadaire(g, x, z)
    g.set(m + 4, 1, k0 - 4, "bell", attachment="floor", facing="north", powered="false")
    for (x, z) in ((6, 8), (34, 8), (8, 33), (33, 32), (m - 5, 9), (m + 6, 32), (9, m), (31, m)):
        g.habitant(x, 0, z, "minecraft:stone_bricks")
    g.habitant(m - 6, 0, 6, "minecraft:stone_bricks", pool=P_GOLEM)
    g.habitant(m + 6, 0, 35, "minecraft:stone_bricks", pool=P_GOLEM)
    g.habitant(5, 0, 20, "minecraft:stone_bricks", pool=P_CATS)
    g.habitant(36, 0, 22, "minecraft:stone_bricks", pool=P_CATS)
    sorties_place(g, n)
    return g


VITRAUX = ["red", "blue", "yellow", "purple", "light_blue", "orange", "magenta"]


def parvis_cathedrale(nom, rng):
    """Place de 41x41 avec une cathédrale (nef, transept, abside, clocher à flèche)."""
    n = 41
    g = Gabarit(n, 58, n, nom)
    place_paves(g, n, rng)
    m = n // 2
    nx0, nx1 = m - 6, m + 6       # nef : 13 de large
    nz0, nz1 = 12, 32             # nef de z=12 à 32
    hn = 15                       # hauteur des murs de la nef
    g.air(nx0 - 6, 1, 4, nx1 + 6, 57, 37)
    sol = "polished_andesite"

    def mur_rect(x0, z0, x1, z1, h, ouvert=()):
        for y in range(0, h + 1):
            for x in range(x0, x1 + 1):
                for z in range(z0, z1 + 1):
                    bord = x in (x0, x1) or z in (z0, z1)
                    if y == 0:
                        g.set(x, y, z, "stone_bricks" if bord else (sol if (x + z) % 2 else "polished_deepslate"))
                    elif bord and (x, z) not in ouvert:
                        g.set(x, y, z, "stone_bricks")

    def toit_long(x0, x1, z0, z1, y0, st, full):
        """Toit à deux pans, faîtage le long de z."""
        w = x1 - x0 + 1
        for i in range((w + 1) // 2):
            a, b = x0 + i, x1 - i
            for z in range(z0, z1 + 1):
                if a < b:
                    g.set(a, y0 + i, z, st, facing="east", half="bottom")
                    g.set(b, y0 + i, z, st, facing="west", half="bottom")
                else:
                    g.set(a, y0 + i, z, full)
            for x in range(a + 1, b):
                for z in (z0, z1):
                    g.set(x, y0 + i, z, "stone_bricks")

    def toit_large(x0, x1, z0, z1, y0, st, full):
        """Toit à deux pans, faîtage le long de x."""
        dd = z1 - z0 + 1
        for i in range((dd + 1) // 2):
            a, b = z0 + i, z1 - i
            for x in range(x0, x1 + 1):
                if a < b:
                    g.set(x, y0 + i, a, st, facing="south", half="bottom")
                    g.set(x, y0 + i, b, st, facing="north", half="bottom")
                else:
                    g.set(x, y0 + i, a, full)
            for z in range(a + 1, b):
                for x in (x0, x1):
                    g.set(x, y0 + i, z, "stone_bricks")

    # nef
    mur_rect(nx0, nz0, nx1, nz1, hn)
    # transept (croisillons) x élargi
    tz0, tz1 = 22, 28
    mur_rect(nx0 - 6, tz0, nx1 + 6, tz1, hn - 2)
    g.air(nx0, 1, tz0 + 1, nx1, hn - 1, tz1 - 1)
    for z in range(tz0 + 1, tz1):
        for y in range(1, hn - 2):
            g.set(nx0, y, z, "air")
            g.set(nx1, y, z, "air")
    for x in range(nx0 + 1, nx1):
        for y in range(1, hn - 2):
            pass
    # abside
    mur_rect(m - 4, nz1, m + 4, nz1 + 4, hn - 3)
    g.air(m - 3, 1, nz1, m + 3, hn - 4, nz1)
    # vitraux : hautes fenêtres de 2x6
    for z in range(nz0 + 2, nz1 - 1, 3):
        if tz0 <= z <= tz1:
            continue
        c = rng.choice(VITRAUX)
        for y in range(4, 11):
            g.set(nx0, y, z, f"{c}_stained_glass_pane")
            g.set(nx1, y, z, f"{c}_stained_glass_pane")
    for x in range(m - 2, m + 3):
        for y in range(4, 10):
            g.set(x, y, nz1 + 4, f"{rng.choice(VITRAUX)}_stained_glass_pane")
    # rosace au-dessus des portes du transept
    for (x, f) in ((nx0 - 6, "west"), (nx1 + 6, "east")):
        for z in range(tz0 + 2, tz1 - 1):
            for y in range(5, 10):
                g.set(x, y, z, f"{rng.choice(VITRAUX)}_stained_glass_pane")
    st, full = ("deepslate_tile_stairs", "deepslate_tiles")
    toit_long(nx0, nx1, nz0, nz1, hn + 1, st, full)
    toit_large(nx0 - 6, nx1 + 6, tz0, tz1, hn - 1, st, full)
    toit_long(m - 4, m + 4, nz1 + 1, nz1 + 4, hn - 2, st, full)
    # piliers intérieurs, bancs, autel, bougies, lustres
    for z in range(nz0 + 3, nz1 - 1, 4):
        for x in (nx0 + 3, nx1 - 3):
            g.fill(x, 1, z, x, hn - 1, z, "stone_brick_wall")
    for z in range(nz0 + 4, tz0, 2):
        for x in list(range(nx0 + 1, m - 1)) + list(range(m + 2, nx1)):
            if x not in (nx0 + 3, nx1 - 3):
                g.set(x, 1, z, "spruce_stairs", facing="south", half="bottom")
    for x in range(m - 1, m + 2):
        for z in range(nz0 + 1, nz1 + 3):
            if g.get(x, 1, z) in (None, "minecraft:air"):
                g.set(x, 1, z, "red_carpet")
    g.fill(m - 2, 1, nz1 + 1, m + 2, 1, nz1 + 2, "quartz_block")
    g.set(m, 2, nz1 + 2, "lectern", facing="north")
    for x in (m - 2, m + 2):
        g.set(x, 2, nz1 + 1, "candle", candles=4, lit="true", waterlogged="false")
    for z in range(nz0 + 4, nz1, 5):
        g.set(m, hn - 1, z, "iron_chain", axis="y")
        g.set(m, hn - 2, z, "lantern", hanging="true")
    # clocher-porche à flèche devant la nef
    bx0, bz0 = m - 4, 4
    tour(g, bx0, bz0, 9, 34, toit=None)
    # flèche
    for i in range(5):
        yy = 35 + i * 3
        a, b = bx0 + i, bx0 + 8 - i
        for sub in range(3):
            y = yy + sub
            if a > b:
                break
            for x in range(a, b + 1):
                g.set(x, y, bz0 + i, st, facing="south", half="bottom")
                g.set(x, y, bz0 + 8 - i, st, facing="north", half="bottom")
            for z in range(bz0 + i, bz0 + 9 - i):
                g.set(a, y, z, st, facing="east", half="bottom")
                g.set(b, y, z, st, facing="west", half="bottom")
    g.set(m, 50, bz0 + 4, "deepslate_tiles")
    g.set(m, 51, bz0 + 4, "lightning_rod", facing="up")
    # cloches dans le clocher
    for (x, z) in ((m - 2, bz0 + 4), (m + 2, bz0 + 4)):
        g.set(x, 29, z, "bell", attachment="ceiling", facing="north", powered="false")
    g.fill(bx0 + 1, 30, bz0 + 1, bx0 + 7, 30, bz0 + 7, "spruce_planks")
    for (x, z) in ((m, bz0), (m, bz0 + 8), (bx0, bz0 + 4), (bx0 + 8, bz0 + 4)):
        g.fill(x, 26, z, x, 29, z, "air")
    # portail (porte double) : clocher ouvert sur la place et sur la nef
    for y in range(1, 5):
        for x in (m - 1, m, m + 1):
            g.set(x, y, bz0, "air")
            g.set(x, y, bz0 + 8, "air")
            g.set(x, y, nz0, "air")
    for (x, hinge) in ((m - 1, "left"), (m + 1, "right")):
        g.set(x, 1, bz0, "dark_oak_door", half="lower", facing="south", hinge=hinge, open="false", powered="false")
        g.set(x, 2, bz0, "dark_oak_door", half="upper", facing="south", hinge=hinge, open="false", powered="false")
    g.fill(bz0 + 1, 0, bz0 + 1, bz0 + 1, 0, bz0 + 1, "stone_bricks")
    g.fill(bx0 + 1, 5, bz0 + 1, bx0 + 7, 5, bz0 + 7, "air")
    g.set(bx0 + 1, 5, bz0 + 1, "ladder", facing="south")
    # portes latérales du transept
    for (x, f) in ((nx0 - 6, "east"), (nx1 + 6, "west")):
        g.set(x, 1, m + 4, "spruce_door", half="lower", facing=f, hinge="left", open="false", powered="false")
        g.set(x, 2, m + 4, "spruce_door", half="upper", facing=f, hinge="left", open="false", powered="false")
    # place : étals, lampadaires, cimetière, habitants
    for (x, z, f) in ((3, 3, "north"), (35, 3, "north"), (3, 35, "south"), (35, 35, "south")):
        etal(g, x, z, rng, face=f)
    for (x, z) in ((nx0 - 3, 6), (nx1 + 3, 6), (nx0 - 3, 34), (nx1 + 3, 34), (4, m - 3), (36, m + 3)):
        lampadaire(g, x, z)
    for (x, z) in ((nx1 + 2, 13), (nx1 + 4, 13), (nx1 + 2, 16), (nx1 + 4, 16), (nx1 + 3, 19)):
        g.set(x, 1, z, "mossy_cobblestone_wall")
    g.set(nx0 - 3, 1, 10, "bell", attachment="floor", facing="north", powered="false")
    for (x, z) in ((6, 8), (34, 9), (8, 33), (33, 31), (m - 6, 2), (m + 6, 38), (4, 26), (36, 15)):
        g.habitant(x, 0, z, "minecraft:stone_bricks")
    g.habitant(m - 4, 0, 1, "minecraft:stone_bricks", pool=P_GOLEM)
    g.habitant(6, 0, 15, "minecraft:stone_bricks", pool=P_CATS)
    g.habitant(m, 0, nz0 + 2, nid(sol))
    sorties_place(g, n)
    return g


def grand_marche(nom, rng):
    """Place du marché 35x35 : fontaine, une douzaine d'étals, puits, cloche, foule."""
    n = 35
    g = Gabarit(n, 8, n, nom)
    place_paves(g, n, rng)
    m = n // 2
    fontaine(g, m, m)
    pos = []
    for a in (4, 9, 23, 28):
        for b in (4, 28):
            pos.append((a, b))
            pos.append((b, a))
    for (x, z) in sorted(set(pos)):
        etal(g, x - 1, z - 1, rng, face="north" if z < m else "south")
    puits(g, 4, m - 2)
    for (x, z) in ((m - 5, m - 5), (m + 5, m - 5), (m - 5, m + 5), (m + 5, m + 5), (2, 2), (32, 32), (2, 32), (32, 2)):
        lampadaire(g, x, z)
    g.set(m + 5, 1, m, "bell", attachment="floor", facing="west", powered="false")
    for (x, z) in ((m - 7, m), (m, m - 7), (m, m + 7), (m + 7, m + 3), (12, 12), (22, 12), (12, 22), (22, 22),
                   (15, 3), (19, 31), (3, 19), (31, 15)):
        g.habitant(x, 0, z, "minecraft:cobblestone")
    g.habitant(m - 2, 0, m + 5, "minecraft:cobblestone", pool=P_GOLEM)
    g.habitant(20, 0, 7, "minecraft:cobblestone", pool=P_CATS)
    g.habitant(7, 0, 24, "minecraft:cobblestone", pool=P_CATS)
    sorties_place(g, n, maisons_par_cote=(5, 11, 23, 29))
    return g


# ---------------------------------------------------------------- JSON


def ecrire_json(rel, obj):
    p = os.path.join(RACINE, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")


def element(loc, poids, projection="rigid", processors="minecraft:empty"):
    return {
        "element": {
            "element_type": "minecraft:single_pool_element",
            "location": loc,
            "processors": processors,
            "projection": projection,
        },
        "weight": poids,
    }


def melanger_relief(vanilla):
    """Fonctions de densité du monde normal mélangées vers celles du monde amplifié."""
    base = os.path.join(vanilla, "data/minecraft/worldgen/density_function")
    taux = {"offset": 0.6, "factor": 0.3, "jaggedness": 1.0}

    def mix(a, b, t):
        if isinstance(a, dict):
            return {k: mix(a[k], b[k], t) for k in a}
        if isinstance(a, list):
            return [mix(x, y, t) for x, y in zip(a, b)]
        if isinstance(a, (int, float)) and not isinstance(a, bool) and a != b:
            return round(a + (b - a) * t, 7)
        return a

    for nomf, t in taux.items():
        a = json.load(open(os.path.join(base, "overworld", nomf + ".json")))
        b = json.load(open(os.path.join(base, "overworld_amplified", nomf + ".json")))
        ecrire_json(f"data/minecraft/worldgen/density_function/overworld/{nomf}.json", mix(a, b, t))


def main():
    global BLOCS
    ap = argparse.ArgumentParser()
    ap.add_argument("--vanilla", required=True)
    ap.add_argument("--blocs")
    args = ap.parse_args()
    if args.blocs:
        BLOCS = json.load(open(args.blocs))
    rng = random.Random(1347)
    struct = os.path.join(RACINE, "data", NS, "structure", "medieval")
    tot = 0

    def save(g, rel):
        nonlocal tot
        tot += g.ecrire(os.path.join(struct, rel + ".nbt"))
        return f"{NS}:medieval/{rel}"

    # centres
    centres = [
        element(save(place_du_chateau("chateau", rng), "centers/castle_square"), 2),
        element(save(parvis_cathedrale("cathedrale", rng), "centers/cathedral_square"), 2),
        element(save(grand_marche("marche", rng), "centers/market_square"), 1),
    ]
    # rues
    street_proc = f"{NS}:medieval_street"
    rues = []
    for i in range(4):
        rues.append(element(save(rue(f"rue_{i}", rng, villageois=i % 2 == 0, lampes=i != 3), f"streets/straight_{i}"),
                            3, "terrain_matching", street_proc))
    rues.append(element(save(rue("rue_longue", rng, longueur=26), "streets/straight_long"), 2, "terrain_matching", street_proc))
    rues.append(element(save(carrefour("croisement", rng, ["north", "south", "west", "east"]), "streets/crossroad"), 3, "terrain_matching", street_proc))
    rues.append(element(save(carrefour("te", rng, ["north", "west", "east"]), "streets/t_junction"), 3, "terrain_matching", street_proc))
    rues.append(element(save(carrefour("coin", rng, ["north", "east"]), "streets/corner"), 2, "terrain_matching", street_proc))
    rues.append(element(save(placette("placette", rng), "streets/small_square"), 1, "terrain_matching", street_proc))
    # maisons
    maisons = []
    house_proc = "minecraft:mossify_10_percent"
    specs = [
        ("maison_etroite_a", 5, 8, 3, "maison", 4), ("maison_etroite_b", 5, 9, 3, "maison", 4),
        ("maison_etroite_c", 5, 7, 2, "boulangerie", 2),
        ("maison_a", 7, 9, 2, "maison", 4), ("maison_b", 7, 10, 3, "maison", 3), ("maison_c", 7, 8, 2, "tisserand", 2),
        ("echoppe_pain", 7, 9, 2, "boulangerie", 2), ("forge", 9, 10, 2, "forge", 2), ("armurerie", 7, 9, 2, "armurerie", 1),
        ("armes", 7, 9, 2, "armes", 1), ("librairie", 9, 11, 3, "librairie", 1), ("cartographe", 7, 9, 3, "cartographe", 1),
        ("tanneur", 7, 8, 2, "tanneur", 1), ("pecheur", 7, 8, 2, "pecheur", 1), ("apothicaire", 7, 9, 3, "apothicaire", 1),
        ("macon", 7, 9, 2, "macon", 1), ("fleches", 7, 9, 2, "fleches", 1), ("fermier", 7, 8, 2, "fermier", 1),
        ("grande_maison", 9, 11, 3, "maison", 2), ("taverne", 11, 13, 3, "taverne", 2),
    ]
    for (nom, w, d, et, metier, poids) in specs:
        maisons.append(element(save(maison(nom, w, d, et, rng, metier), f"houses/{nom}"), poids, "rigid", house_proc))
    # bouts de rue (repli quand une rue ne peut plus avancer)
    fins = [
        element(save(porte_fortifiee("porte_remparts", rng, remparts=8), "terminators/gate_walls"), 3, "rigid", house_proc),
        element(save(porte_fortifiee("porte", rng), "terminators/gate"), 2, "rigid", house_proc),
        element(save(poste_de_garde("poste", rng), "terminators/guard_tower"), 2, "rigid", house_proc),
        element(save(cul_de_sac("cul_de_sac", rng), "terminators/well_end"), 1, "terrain_matching", street_proc),
    ]
    print(f"{tot} blocs écrits dans les gabarits")

    pools = "worldgen/template_pool/medieval"
    # La plupart des petits quartiers démarrent sur un carrefour : une place (et ses golems) pour environ 1 quartier sur 5.
    centres += [
        element(f"{NS}:medieval/streets/crossroad", 8, "terrain_matching", street_proc),
        element(f"{NS}:medieval/streets/t_junction", 6, "terrain_matching", street_proc),
        element(f"{NS}:medieval/streets/small_square", 6, "terrain_matching", street_proc),
    ]
    ecrire_json(f"data/{NS}/{pools}/centers.json", {"fallback": "minecraft:empty", "elements": centres})
    ecrire_json(f"data/{NS}/{pools}/streets.json", {"fallback": f"{NS}:medieval/terminators", "elements": rues})
    # Optimisation (21 déc. 2026) : îlots de 3-4 maisons créés ensuite par tools/medieval/optimiser_cite.ps1 (NbtTool.java),
    # prioritaires ; les maisons seules ne servent plus qu à boucher les trous. Les poids ci-dessous sont ceux du pack.
    for e in maisons:
        if e["element"]["location"].split("/")[-1] not in ("grande_maison", "taverne"):
            e["weight"] = 1
    for nom, poids in (("ilot_rangee", 6), ("ilot_bourgeois", 6), ("ilot_marchand", 5), ("ilot_artisans", 5),
                       ("ilot_grand_hotel", 4), ("ilot_savants", 5)):
        maisons.append(element(f"{NS}:medieval/houses/{nom}", poids, "rigid", house_proc))
    ecrire_json(f"data/{NS}/{pools}/houses.json", {"fallback": "minecraft:empty", "elements": maisons})
    ecrire_json(f"data/{NS}/{pools}/terminators.json", {"fallback": "minecraft:empty", "elements": fins})

    # rues : pavés sur l'eau -> planches (ponts), un peu de terre battue
    ecrire_json(f"data/{NS}/worldgen/processor_list/medieval_street.json", {"processors": [{
        "processor_type": "minecraft:rule",
        "rules": [
            {"input_predicate": {"predicate_type": "minecraft:block_match", "block": "minecraft:cobblestone"},
             "location_predicate": {"predicate_type": "minecraft:block_match", "block": "minecraft:water"},
             "output_state": "minecraft:spruce_planks"},
            {"input_predicate": {"predicate_type": "minecraft:random_block_match", "block": "minecraft:cobblestone",
                                 "probability": 0.08},
             "location_predicate": {"predicate_type": "minecraft:always_true"},
             "output_state": "minecraft:coarse_dirt"},
        ]}]})

    ecrire_json(f"data/{NS}/worldgen/structure/medieval_city.json", {
        "type": "minecraft:jigsaw",
        "biomes": "#minecraft:is_overworld",  # vague 15 : métropole unique, tous les biomes
        # Optimisation (21 déc. 2026, docs/PROMPT-OPTIMISATION-CITE.md) : petits quartiers (rayon 40, profondeur 5) tous les
        # 5 tronçons (80 blocs) au lieu de 37 gros (116, 14) : assemblage 4,5 fois moins cher, pire quartier 40 fois moins long.
        "max_distance_from_center": 40,
        "project_start_to_heightmap": "WORLD_SURFACE_WG",
        "size": 5,
        "spawn_overrides": {},
        "start_height": {"absolute": 0},
        "start_pool": f"{NS}:medieval/centers",
        "step": "surface_structures",
        "terrain_adaptation": "beard_box",
        "use_expansion_hack": False,
    })
    ecrire_json(f"data/{NS}/worldgen/structure_set/medieval_cities.json", {
        # Vague 14 (Tsukanix) : métropole = grappe de ~40 cités (CityClusterPlacement.java), ~50 fois la surface d'une cité.
        "placement": {"type": "arcanum:city_cluster", "salt": 41813371, "cell": 200, "radius": 52, "step": 5, "single": True},
        "structures": [{"structure": f"{NS}:medieval_city", "weight": 1}],
    })
    ecrire_json(f"data/{NS}/tags/worldgen/biome/has_structure/medieval_city.json", {
        "values": ["minecraft:plains", "minecraft:sunflower_plains", "minecraft:meadow", "minecraft:savanna",
                   "minecraft:snowy_plains", "minecraft:forest", "minecraft:flower_forest",
                   "minecraft:birch_forest", "minecraft:savanna_plateau"]})
    melanger_relief(args.vanilla)
    ecrire_json("pack.mcmeta", {"pack": {
        "description": {"translate": "pack.arcanum.medieval_realm.description",
                        "fallback": "Royaume médiéval : hautes montagnes et grandes cités fortifiées"},
        "min_format": 129, "max_format": 2048}})


if __name__ == "__main__":
    main()
