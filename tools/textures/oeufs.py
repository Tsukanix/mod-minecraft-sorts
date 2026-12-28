"""Les œufs d'apparition des monstres : une image de 16 × 16 par œuf, son modèle, et une planche pour les regarder.

Lancer depuis la racine du dépôt : python tools/textures/oeufs.py [planche.png]
Un œuf : sa couleur, son motif, puis des rectangles « couleur x y [largeur hauteur] ». « = » devant : le même rectangle de l'autre côté.
"""
import json
import pathlib
import random
import sys

from PIL import Image

ASSETS = pathlib.Path(__file__).parents[2] / "src/main/resources/assets/arcanum"
# premier et dernier pixel de la coquille, de la ligne 2 à la ligne 14
SHELL = [(6, 9), (5, 10), (4, 11), (4, 11), (3, 12), (3, 12), (3, 12), (3, 12), (3, 12), (3, 12), (3, 12), (4, 11), (5, 10)]

EGGS = {
    # Braséane
    "scorion": ("2f292b", "fissures ff9a2e", "=2f292b 1 8 2 1; =3c3537 0 5 2 3; =ff9a2e 1 5; =ffd76a 5 6; =1f1b1d 1 11 2 1; =1f1b1d 2 13 1 1"),
    "souffleur": ("734931", "plis 44291a", "44291a 7 0 2 3; =ffb03a 5 5 2 1; 1f1210 6 8 4 4; ff9a2e 7 9 2 2; ffd76a 7 10 2 1"),
    "haut_fourneau": ("332828", "briques 151315", "=151315 4 0 2 4; =ff9a2e 4 5 2 2; ff5a14 4 8 8 4; ffd76a 5 9 6 2; =332828 6 8 1 4; 332828 4 10 8 1; =b27d4d 2 7 1 3"),
    # Liesse
    "cabotin": ("e9dbb4", "lisse", "=a7221e 3 0 1 3; =d8a93c 3 0; a7221e 7 0 2 3; d8a93c 7 0 2 1; =3d1d34 5 5 2 2; =d8a93c 5 6; =a7221e 4 8 1 1; 3d1d34 5 9 6 1; 3d1d34 6 10 4 1; a7221e 4 12 8 1; d8a93c 5 13 6 1"),
    "porte_fanfare": ("8b1d19", "lisse", "a7221e 5 0 6 3; d8a93c 7 1 2 1; 2d1821 4 3 8 1; e0b58a 5 4 6 2; =2d1821 6 4; d8a93c 3 7 10 1; =efdba3 4 8; =efdba3 5 9; =efdba3 6 10; =efdba3 7 11; =efdba3 7 9; d8a93c 3 12 10 1; =efdba3 2 6 1 1"),
    "taureau_finale": ("5c1e16", "taches 29150e", "=efdba3 1 2 2 1; =efdba3 0 1 1 2; =8f6d2a 3 3 2 1; =ffcf5a 5 6; b08730 6 9 4 3; =29150e 6 10; =d8a93c 2 8 2 4; =a7221e 2 9 1 2; d8a93c 7 12 2 1"),
    # Murval
    "marche_mur": ("60625f", "joints 343633", "=454744 1 6 2 1; =454744 0 7 1 3; =454744 1 10 2 1; =343633 1 11 1 3; =343633 2 13 1 1; 343633 5 6 6 3; bfe9ff 7 6 2 3"),
    "belier_de_tuf": ("6b7360", "joints 464b40", "=8b9180 1 4 3 2; =8b9180 1 6 1 3; =5b644d 2 8 2 1; =373a34 2 6 1 1; =d8f4ff 5 6 2 1; 8b9180 6 8 4 4; 373a34 6 11 4 1; =373a34 6 9"),
    "porte_qui_marche": ("737573", "joints 424240", "=8e9395 3 1 2 3; 8e9395 7 1 2 2; =bfe9ff 4 6 1 3; 241d19 6 5 4 9; 5a3a24 6 6 1 8; 5a3a24 8 6 1 8; 241d19 6 9 4 1; d8a93c 7 11; =5c5e5b 2 13 3 1"),
    # Haute-Sève
    "grimpe_lierre": ("3d602a", "feuilles 78af47", "=b6ff5a 5 6 2 2; =353e21 3 2 2 2; =282618 2 11 2 2; 538035 7 1 2 2; 282618 6 10 4 1; b6ff5a 1 13 3 1; 282618 0 14 2 1"),
    "cerf_racine": ("4b3624", "ecorce 2a1f15", "=8a6a44 4 1 1 3; =8a6a44 3 1; =58792f 1 0 3 1; =78af47 2 1 1 1; =58792f 5 0; =2a1f15 5 5 1 2; 97754b 6 6 4 4; 1a120c 7 6 2 1; 9dff4e 6 11 4 2"),
    "vieille_souche": ("402e1f", "ecorce 1d140e", "=2f2217 3 1 2 3; 538035 6 0 4 2; 78af47 7 0 2 1; =9dff4e 5 6 1 2; =9dff4e 3 10; 9dff4e 8 11 1 2; =2f2217 1 12 3 1; =2f2217 0 13 3 1; =1d140e 4 14 2 1"),
    # Ondelune
    "meduse_de_clocher": ("58735e", "lisse", "8a5a36 7 0 2 2; 639887 5 3 6 1; 6cc6b2 3 7 10 1; =36493e 4 7; =36493e 6 7; 36493e 2 10 12 1; 639887 2 9 12 1; 6cf0e0 6 11 4 4; =36493e 4 12 1 3; bfffff 7 12 2 2"),
    "pecheur_de_voix": ("22353d", "lisse", "b5c5b3 3 4 10 1; 58635c 5 2 6 2; 141a1c 5 5 6 4; =f2ead0 6 6; =58635c 3 8 2 4; 6cf0e0 5 12 6 1; 8a6a44 13 1 1 11; 8a6a44 12 0; bfffff 14 2 1 5; 6cf0e0 14 7 1 2"),
    "maree_debout": ("184757", "vagues 3f7c8d", "=dcf7f9 4 2 2 2; dcf7f9 6 1 4 2; b0ccd1 4 4 8 1; 5a3a24 6 0 4 1; =ffd76a 5 6 2 1; 5fafc1 3 8 10 1; 5fafc1 4 11 8 1; =dcf7f9 2 12 2 2; b0ccd1 5 14 6 1"),
    # Hautes-Brises
    "volevent": ("f5f2e1", "lisse", "=c0392b 4 3 3 3; =5fafc1 4 10 3 3; 8a5a36 7 2 1 12; 8a5a36 3 8 10 1; =1c2430 5 7; =d8a93c 10 14 1 1; c0392b 12 13 2 1; 5fafc1 13 14 2 1; d8a93c 14 15 2 1"),
    "coupe_corde": ("33465e", "plumes 273649", "=c2c5b7 1 5 3 1; =273649 0 6 3 2; =273649 1 8 2 1; =f0a02c 5 5 1 1; e6e9df 6 7 4 1; 9aa6a6 7 8 1 5; e6e9df 8 8 1 5; 3f556e 6 1 4 1; =d8a93c 5 14"),
    "roc_des_iles": ("202837", "plumes 3a4558", "=3a4558 1 4 2 2; =d3f4fd 0 5 2 4; =abcbd4 2 7 1 3; 58792f 5 1 6 1; 78af47 7 0 2 2; 5a3a24 8 2; =ffd76a 5 5; c98f2e 6 6 4 2; a26c1c 7 8 2 1; =c98f2e 5 14 2 1; d3f4fd 6 11 4 1"),
    # Blancveille
    "lanternier": ("2e374b", "lisse", "1f2734 4 3 8 2; =1f2734 3 5 2 5; 11161f 5 5 6 3; =bfe4f0 6 6; 444f68 5 9 6 5; 1f2734 6 8 4 1; dff8ff 6 9 4 4; ffffff 7 10 2 2; 1f2734 6 13 4 1"),
    "dort_sous_neige": ("818e9b", "taches 47505a", "f4fafc 5 2 6 2; f4fafc 4 4 8 1; =f4fafc 4 5; 1a1f28 6 6 4 6; bfe4f0 7 7 2 1; bfe4f0 6 8 1 2; bfe4f0 7 10 2 1; f4fafc 2 13 12 1; f4fafc 1 14 14 1; b4c1cd 2 15 12 1"),
    "veuve_de_glace": ("374858", "lisse", "=bfe4f0 3 1 1 2; bfe4f0 7 0 2 2; =bfe4f0 5 1 1 1; 82aec6 4 3 8 1; fafdfe 5 4 6 4; =181b25 6 5; =82aec6 3 5 2 6; 181b25 7 8 2 6; =bfe4f0 5 10 1 4; fafdfe 3 14 10 1"),
    # Midi
    "scarabee_miroir": ("58452b", "lisse", "d7a64a 5 4 6 8; =d7a64a 4 5 1 6; fce27a 6 5 4 1; e8fbff 5 6 6 4; ffffff 6 6 2 2; 1c5560 7 8 2 2; =30231c 1 6 2 1; =30231c 1 9 2 1; =30231c 1 12 2 1; =30231c 5 1 1 2"),
    "oeil_errant": ("ad612f", "lisse", "=c9a86b 2 2 2 2; c9a86b 7 0 2 2; =c9a86b 1 8 2 1; =c9a86b 2 13 2 1; ede2bd 4 5 8 6; ede2bd 5 4 6 8; ff9a2e 6 6 4 4; 1a1210 7 7 2 2; ffffff 6 6"),
    "sphinx_aveugle": ("bca26a", "lisse", "=2b5f7a 3 4 2 8; =d6b97a 3 5 2 1; =d6b97a 3 7 2 1; =d6b97a 3 9 2 1; 2b5f7a 5 3 6 1; ffe9a0 7 2 2 2; f2da96 5 4 6 1; 595445 5 6 6 1; 998151 7 7 2 2; 595445 6 10 4 1; =bca26a 4 14 2 1; =8a4a2c 3 1 1 3"),
    # Colossie
    "main_perdue": ("939694", "joints 717575", "=c7c5b9 3 3 1 4; =939694 4 1 2 4; 939694 7 0 2 4; =585c60 6 1 1 5; =c7c5b9 4 1 1 1; c7c5b9 7 0 2 1; 7d8180 13 7 2 3; 585c60 6 10 4 1"),
    "porte_chaines": ("64696f", "joints 484c52", "484c52 5 4 6 4; 2b2a2b 5 5 6 2; ffcf5a 7 5 2 2; =9fa2a1 3 8; =2b2a2b 4 9; =9fa2a1 5 10; =2b2a2b 6 11; 9fa2a1 7 12 2 1; =9fa2a1 1 9 1 2; =2b2a2b 1 11 1 1; =9fa2a1 1 12 1 2"),
    "orphelin": ("debf8e", "lisse", "ba8a3c 5 1 6 2; ba8a3c 4 3 8 2; =ba8a3c 3 4 1 4; =8a5f26 5 4; 8a5f26 8 4; =ffffff 5 6 2 2; =2a1a14 6 6 1 2; =7fd0ee 5 8 1 2; 8a4a3a 7 9 2 1; 4e7486 4 11 8 1; 4e7486 4 12 8 2; 786a53 7 11 2 3"),
    # Marge
    "feuille_folle": ("fdf6d7", "lignes c2b087", "=d4c7a6 1 3 3 2; ecdebb 0 7 2 3; ecdebb 13 9 3 2; b5a888 13 11 2 1; =7a4fd0 5 7 2 1; 85715b 9 2 2 2; b5a888 2 13 3 1; ecdebb 10 13 3 2"),
    "correcteur": ("1a1b26", "lisse", "cdb275 5 3 6 1; ede2bd 6 4 5 4; 1a1b26 8 5 2 2; ffffff 8 5; cdb275 5 4 1 4; cdb275 5 8 6 1; b31f33 1 2 2 8; b31f33 3 4 1 6; 6a1a28 2 3 1 7; f0e6d0 2 10 1 3; 111118 2 13; dfd8b5 6 10 5 3; b31f33 7 11 3 1"),
    "chapitre_manquant": ("582f38", "lisse", "=c9983e 3 5; =c9983e 3 12; c9983e 4 4 8 1; c9983e 4 13 8 1; dfd8b5 6 2 4 12; c2b087 7 2 1 12; b31f33 8 1 1 13; =c9983e 4 8 1 2; =c9983e 1 8 2 1"),
    # Cendreval
    "casque_vide": ("5d5046", "taches 4d392e", "737069 6 1 4 2; aec1c5 7 0 2 1; 737069 1 5 14 1; 0c0b0d 4 7 8 1; =0c0b0d 5 8 2 1; 737069 7 6 2 7; =8a4a2c 4 10; =1a1918 5 11; =1a1918 5 13; aec1c5 7 7"),
    "gueule_de_tranchee": ("5c442f", "taches 483322", "322217 4 7 8 4; 160e0a 5 8 6 2; =d9c49a 4 7; =d9c49a 6 7; =d9c49a 5 10; =d9c49a 7 10; 765b40 7 2 2 3; ffb03a 6 1 4 2; 1a1210 7 1 2 1; 765b40 2 13 12 1; 483322 1 14 14 1"),
    "canon_sourd": ("474038", "taches 5e3d25", "887d6c 5 3 6 8; 887d6c 4 4 8 6; 1a1614 5 4 6 6; 0b090a 6 5 4 4; ff7a2a 7 6 2 2; =5e3d25 1 8 2 5; =887d6c 1 10 2 1; =35302a 4 13 2 2"),
    # Le monde sans nom
    "sans_visage": ("c8cfce", "lisse", "f9f8f3 5 3 6 1; a96d7d 5 4 6 6; f2c3c8 6 5 4 4; ffffff 6 5 2 1; e3e7b8 8 7 2 1; 7d8180 7 4 1 6; b3adb5 5 10 6 1; b3adb5 4 12 8 1"),
    "brume_oubli": ("dddde0", "taches ffffff", "=ffffff 1 9 3 2; =f2f2f6 0 11 3 2; =cbcbcf 2 13 3 1; a0919e 5 7 2 1; a0919e 9 7 2 1; f2f2f6 4 14 8 1; =cbcbcf 3 3 2 1; ffffff 7 1 2 1"),
    "grand_blanc": ("f9f8f3", "lisse", "=8a7a72 3 1 1 3; 8a7a72 3 4 10 1; 8a7a72 3 11 10 1; =8a7a72 3 4 1 8; =8a7a72 2 12 1 3; d16557 5 9 2 1; 5d5e92 9 6 2 1; aadbd8 6 7 3 1; f1e7a9 8 8 2 1; 8a7a72 7 0 2 2"),
    # Les Héritiers
    "ramasseur": ("5d4934", "lisse", "9f8050 4 2 8 1; 64261e 3 4 10 1; d9a97e 5 5 6 3; =2a1a14 6 6; 64261e 5 8 6 1; 3d2a1b 7 9 2 5; =9f8050 3 9 2 3; 8f5fd0 11 1 2 2; c9a2ff 11 1"),
    "recitant": ("3a3336", "lisse", "252022 5 2 6 1; e8c9a4 5 4 6 4; =2a1a14 6 5; 7a3a30 7 7 2 1; c9b89a 6 9 4 5; 482627 7 10 2 1; 482627 7 12 2 1; =be9f7e 5 9 1 1; =5b4a45 3 6 1 4"),
    "porte_cage": ("4b4648", "lisse", "=ab9d7e 3 1 1 5; =ab9d7e 5 0 1 4; ab9d7e 7 0 2 3; 442d22 3 5 10 1; d9a97e 5 6 6 3; =2a1a14 6 7; 442d22 4 10 8 1; 8f5fd0 6 11 4 2; =ab9d7e 6 11 1 3; c9a2ff 7 11"),
    "notaire": ("120f14", "lisse", "2c161b 4 0 8 2; bca173 4 2 8 1; e8c9a4 5 3 6 4; =2a1a14 6 4; 766a5e 6 6 4 1; f2ead0 7 7 2 3; =653739 4 8 2 5; dfd8b5 9 10 4 4; 653739 10 11 2 1; b31f33 11 13"),
}


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def lit(color, k):
    return tuple(max(0, min(255, round(c * k))) for c in color) + (255,)


def marked(kind, x, y, r):
    """Ce pixel de la coquille porte-t-il le motif ?"""
    return {
        "lisse": False,
        "fissures": (x * 3 + y * 5) % 11 in (0, 4) and r.random() < 0.7,
        "plis": y % 2 == 0,
        "briques": y % 3 == 1 or (x + (y // 3) * 2) % 4 == 0 and r.random() < 0.7,
        "joints": y % 4 == 1 or (x + (y // 4) * 3) % 5 == 0,
        "taches": r.random() < 0.22,
        "feuilles": (x + 2 * y) % 5 < 2 and r.random() < 0.7,
        "ecorce": x % 3 == 0 and r.random() < 0.8,
        "vagues": (y + (x // 2) % 2) % 3 == 0,
        "plumes": (x + (y % 4 > 1) * 2) % 4 < 2 and y % 2 == 1,
        "lignes": y % 2 == 1 and 4 < x < 11,
    }[kind]


def draw(name):
    color, pattern, extra = EGGS[name]
    base, (kind, *ink), r = rgb(color), pattern.split(), random.Random(name)
    im = Image.new("RGBA", (16, 16))
    for y, (a, b) in enumerate(SHELL, 2):
        for x in range(a, b + 1):
            hue = rgb(ink[0]) if ink and marked(kind, x, y, r) else base
            light = 1.16 - 0.035 * (x - 3) - 0.028 * (y - 2)  # la lumière vient d'en haut à gauche
            light *= 0.72 if x in (a, b) or y == 14 else 1
            im.putpixel((x, y), lit(hue, light + r.uniform(-0.04, 0.04)))
    for x, y in ((6, 4), (5, 5)):
        im.putpixel((x, y), lit(im.getpixel((x, y))[:3], 1.25))
    for part in extra.split(";"):
        part = part.strip()
        twin, (hue, *at) = part[0] == "=", part.lstrip("=").split()
        x, y, w, h = [int(v) for v in at] + [1, 1] * (len(at) == 2)
        for px in range(x, x + w):
            for py in range(y, y + h):
                k = 1.06 - 0.02 * (py - y) - (0.12 if h > 2 and py == y + h - 1 else 0)
                for qx in {px, 15 - px} if twin else {px}:
                    im.putpixel((qx, py), lit(rgb(hue), k))
    return im


def main():
    for name in EGGS:
        item = f"{name}_spawn_egg"
        draw(name).save(ASSETS / f"textures/item/{item}.png")
        model = {"parent": "minecraft:item/generated", "textures": {"layer0": f"arcanum:item/{item}"}}
        (ASSETS / f"models/item/{item}.json").write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")
        (ASSETS / f"items/{item}.json").write_text(json.dumps({"model": {"type": "minecraft:model", "model": f"arcanum:item/{item}"}}, indent=2) + "\n", encoding="utf-8")
    if len(sys.argv) > 1:
        sheet = Image.new("RGB", (9 * 136, 5 * 136), "#8b8b8b")
        for i, name in enumerate(EGGS):
            im = draw(name).resize((128, 128), Image.NEAREST)
            sheet.paste(im, (i % 9 * 136 + 4, i // 9 * 136 + 4), im)
        sheet.save(sys.argv[1])


if __name__ == "__main__":
    main()
