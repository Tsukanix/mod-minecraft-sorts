"""Coupe le vide autour des cercles magiques, sans rééchantillonner : l'atlas des objets passe de 16384 x 8192 à 8192 x 8192.

Pourquoi : le jeu range toutes les images d'objet dans une seule texture, sans mipmaps et lue en « plus proche voisin ».
Réduire un cercle en 256 x 256 montrerait donc de gros pixels ; mais sa couche « core » est vide tout autour. On ne garde
que le carré central qui contient le dessin, et le modèle dessine un carré plus petit d'autant, au même centre.

Marge gardée : au moins MARGE pixels vides de chaque côté du dessin (alpha 0 partout), puis on arrondit la taille au
multiple de 16 au-dessus. Avec une image de 512 pixels pour 16 unités de modèle, 16 pixels font une demi-unité, donc
from/to tombent sur des quarts d'unité : exacts en virgule flottante, sans décalage d'un demi-pixel.

Laissés entiers : toute couche dont le dessin touche presque le bord (les « ring », et moon_disc et sun_disc, dont le
« core » est un disque plein).

    python tools/textures/rogner_cercles.py                       # coupe ce qui est encore en 512 x 512
    python tools/textures/rogner_cercles.py --sortie un/dossier   # écrit dans un pack de ressources à part
    python tools/textures/rogner_cercles.py --verifier REVISION   # compare avec les images entières d'une révision git

Un générateur de cercles relancé réécrit des images de 512 x 512 : relancer ensuite ce script (il ne touche pas aux
images déjà coupées, et arrête tout si une image coupée est accompagnée d'un modèle qui ne lui correspond pas).
"""
import argparse
import json
import subprocess
import sys
from concurrent.futures import ProcessPoolExecutor
from fractions import Fraction
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from alleger_png import alleger, lire  # noqa: E402

ASSETS = Path("src/main/resources/assets/arcanum")
IMAGES = "textures/item/fx/circle"
ENTIER = 512
MARGE = 2
PAS = 16
COUCHES = ("core",)


def carre(px):
    """Côté du carré central à garder, ou ENTIER s'il n'y a rien à gagner."""
    y, x = np.nonzero(px[..., 3])
    demi = ENTIER // 2
    dessin = max(demi - y.min(), y.max() + 1 - demi, demi - x.min(), x.max() + 1 - demi)
    return min(ENTIER, -(-2 * (int(dessin) + MARGE) // PAS) * PAS)


def modele(style, couche, cote):
    """Le plan de arcanum:fx/plane, réduit au carré gardé ; l'uv reste celui de l'image entière (0 à 16)."""
    a = (ENTIER - cote) * 16 / ENTIER / 2
    a, b = (int(v) if v == int(v) else v for v in (a, 16 - a))
    return f'''{{
	"parent": "arcanum:fx/plane",
	"textures": {{
		"layer": "arcanum:item/fx/circle/{style}_{couche}"
	}},
	"elements": [
		{{
			"from": [{a}, 8, {a}],
			"to": [{b}, 8, {b}],
			"shade": false,
			"faces": {{
				"up": {{ "uv": [0, 0, 16, 16], "texture": "#layer", "tintindex": 0 }},
				"down": {{ "uv": [0, 16, 16, 0], "texture": "#layer", "tintindex": 0 }}
			}}
		}}
	]
}}
'''


def controler(entiere, coupee, texte_modele, texte_plan):
    """Lève une erreur si la couche coupée ne donne pas exactement le même dessin, au même endroit, que l'image entière."""
    cote = coupee.shape[0]
    bord = (ENTIER - cote) // 2
    assert coupee.shape[:2] == (cote, cote) and entiere.shape[:2] == (ENTIER, ENTIER), "tailles"
    assert np.array_equal(entiere[bord:bord + cote, bord:bord + cote], coupee), "pixels du dessin différents"
    dehors = entiere[..., 3].copy()
    dehors[bord + MARGE:bord + cote - MARGE, bord + MARGE:bord + cote - MARGE] = 0
    assert not dehors.any(), "du dessin a été coupé, ou touche la marge"
    # le jeu choisit son mode de dessin d'après ces deux faits
    for fait in (lambda a: (a == 0).any(), lambda a: ((a > 0) & (a < 255)).any()):
        assert fait(entiere[..., 3]) == fait(coupee[..., 3]), "genre de transparence différent"
    plan = json.loads(texte_plan)["elements"]
    plaque = json.loads(texte_modele)["elements"]
    assert len(plan) == len(plaque) == 1
    p, q = dict(plan[0]), dict(plaque[0])
    f0, t0, f1, t1 = p.pop("from"), p.pop("to"), q.pop("from"), q.pop("to")
    assert p == q, "faces, uv, teinte ou ombrage différents"
    assert (f0, t0) == ([0, 8, 0], [16, 8, 16]) and all(-16 <= v <= 32 for v in f1 + t1)
    for axe in (0, 2):
        a, b = Fraction(f1[axe]), Fraction(t1[axe])
        assert a + b == 16, "centre déplacé"
        for n in range(cote + 1):  # chaque bord de pixel tombe à la même place dans le modèle
            assert a + (b - a) * n / cote == Fraction(16 * (bord + n), ENTIER), "pixel décalé"
    assert f1[1] == t1[1] == 8


def traiter(style, couche, image, json_modele, sortie, revision):
    """Coupe ou vérifie une couche ; rend (coupée ?, message)."""
    plan = (ASSETS / "models/fx/plane.json").read_text(encoding="utf-8")
    nom = f"{style}_{couche}"
    px = lire(image.read_bytes())
    cote = px.shape[0]
    if cote == ENTIER:
        assert "elements" not in json.loads(json_modele.read_text(encoding="utf-8")), f"{nom} : image entière mais modèle coupé"
        cote = carre(px)
        if cote == ENTIER:
            return False, f"{nom} : laissée entière, le dessin va jusqu'au bord"
        assert not revision, f"{nom} : pas encore coupée"
        bord = (ENTIER - cote) // 2
        coupee = px[bord:bord + cote, bord:bord + cote].copy()
        octets, texte = alleger(coupee), modele(style, couche, cote)
        controler(px, lire(octets), texte, plan)
        racine = sortie / "assets/arcanum" if sortie else ASSETS
        for chemin, contenu in ((racine / IMAGES / image.name, octets), (racine / "models/fx" / json_modele.name, texte.encode())):
            chemin.parent.mkdir(parents=True, exist_ok=True)
            chemin.write_bytes(contenu)
        return True, f"{nom} : {ENTIER} -> {cote}, même dessin, même place"
    texte = json_modele.read_text(encoding="utf-8")
    assert texte == modele(style, couche, cote), f"{nom} : le modèle ne correspond pas à l'image"
    if revision:
        origine = subprocess.run(["git", "show", f"{revision}:./{image.as_posix()}"], capture_output=True, check=True).stdout
        controler(lire(origine), px, texte, plan)
    return True, f"{nom} : {cote}, " + (f"identique à {revision}" if revision else "déjà coupée")


def couches():
    for f in sorted((ASSETS / IMAGES).glob("*.png")):
        style, _, couche = f.stem.rpartition("_")
        if couche in COUCHES:
            yield style, couche, f, ASSETS / "models/fx" / f"circle_{style}_{couche}.json"


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("--sortie", type=Path, help="dossier d'un pack de ressources")
    a.add_argument("--verifier", metavar="REVISION")
    a.add_argument("--fils", type=int, default=6)
    o = a.parse_args()
    liste = list(couches())
    coupes = 0
    with ProcessPoolExecutor(o.fils) as p:
        for tache in [p.submit(traiter, *c, o.sortie, o.verifier) for c in liste]:
            coupee, message = tache.result()
            coupes += coupee
            print(message, flush=True)
    print(f"{coupes} couche(s) coupée(s), {len(liste) - coupes} laissée(s) entière(s)")


if __name__ == "__main__":
    main()
