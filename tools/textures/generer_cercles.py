#!/usr/bin/env python3
# NB (HD lot 2) : les textures écrites ici sont remplacées en HD par tools/textures/hd/appliquer_hd_lot2.ps1 (et appliquer_hd.ps1) : relancer ceux-ci après.
"""Génère les cercles magiques d'Arcanum (issue #37, équipe J).

Chaque style produit 3 couches PNG 256 × 256, blanches sur fond transparent
(la couleur du sort est appliquée en jeu par teinte custom_model_data) :
    <style>_ring.png   double anneau extérieur et graduations
    <style>_runes.png  bande de runes (alphabet inventé pour Arcanum)
    <style>_core.png   figure inscrite et motif central propre au sort
et, pour chaque couche, le modèle models/fx/circle_<style>_<couche>.json
et la définition items/circle/<style>_<couche>.json.

Les runes sont un alphabet inventé : chaque glyphe relie 2 à 4 points d'une
grille 3 × 3, tiré au sort avec une graine fixe. Rien n'est copié d'un autre jeu.
Tout est reproductible : relancer le script redonne exactement les mêmes images.

Dépendance : Pillow (pip install pillow).
Utilisation, depuis la racine du dépôt :
    python tools/textures/generer_cercles.py            tous les styles
    python tools/textures/generer_cercles.py ember rime  seulement ceux-là
    python tools/textures/generer_cercles.py --apercu    + planche d'aperçu (build/apercu_cercles.png)
"""
import json
import math
import os
import random
import sys
import zlib

from PIL import Image, ImageChops, ImageDraw, ImageFilter

RACINE = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(RACINE, "src", "main", "resources", "assets", "arcanum")
TEXTURES = os.path.join(ASSETS, "textures", "item", "fx", "circle")
MODELES = os.path.join(ASSETS, "models", "fx")
ITEMS = os.path.join(ASSETS, "items", "circle")

TAILLE = 256        # taille finale
SUR = 4             # suréchantillonnage pour des traits nets
COUCHES = ("ring", "runes", "core")

# ---------------------------------------------------------------- styles
# figure : (branches, saut) du polygone étoilé inscrit ; saut 1 = polygone simple.
# motif : dessin central (voir MOTIFS). graduations : traits sur l'anneau extérieur.
STYLES = {
    "arcane":        dict(figure=(7, 3), motif="noeud", graduations=48, runes=18),
    # Vague 1 (équipe J)
    "ember":         dict(figure=(3, 1), motif="flamme", graduations=36, runes=15),
    "rime":          dict(figure=(6, 1), motif="flocon", graduations=60, runes=18),
    "gust":          dict(figure=(4, 1), motif="spirale", graduations=32, runes=16, bras=4),
    "bloom":         dict(figure=(5, 2), motif="petales", graduations=40, runes=15),
    # Vague 2 (équipe T)
    "starfall":      dict(figure=(8, 3), motif="etoile", graduations=64, runes=20),
    "void_maw":      dict(figure=(5, 1), motif="spirale", graduations=30, runes=14, bras=3, serre=True),
    "cyclone":       dict(figure=(4, 1), motif="tourbillon", graduations=48, runes=16),
    "abyss_orb":     dict(figure=(7, 2), motif="orbites", graduations=42, runes=14, perles=7),
    # Vague 3
    "stasis":        dict(figure=(12, 5), motif="cadran", graduations=60, runes=12),
    "rift":          dict(figure=(4, 1), motif="faille", graduations=40, runes=16),
    "blade_dome":    dict(figure=(6, 1), motif="lames", graduations=48, runes=18),
    "watchers":      dict(figure=(6, 2), motif="oeil", graduations=36, runes=15),
    "thunder_lance": dict(figure=(3, 1), motif="eclair", graduations=45, runes=15),
    "apogee":        dict(figure=(5, 1), motif="chevrons", graduations=40, runes=15, sens=1),
    "plunge":        dict(figure=(3, 1), motif="chevrons", graduations=36, runes=15, sens=-1),
    "star_sigils":   dict(figure=(10, 3), motif="sceaux", graduations=50, runes=20),
    "scarlet_shot":  dict(figure=(3, 1), motif="viseur", graduations=36, runes=12),
    "amass":         dict(figure=(9, 4), motif="orbites", graduations=36, runes=18, perles=9),
    # Ultimes
    "cataclysm":     dict(figure=(11, 4), motif="fissures", graduations=66, runes=22),
    "stolen_sun":    dict(figure=(12, 5), motif="soleil", graduations=72, runes=24),
    # Idées de Tommy-Jean
    "annihilation":  dict(figure=(8, 3), motif="neant", graduations=56, runes=20),
    "golden_stream": dict(figure=(4, 1), motif="goutte", graduations=40, runes=16),
}


# ---------------------------------------------------------------- toile
class Toile:
    """Dessin en blanc sur une couche alpha suréchantillonnée. Coordonnées en pixels finaux (0..256)."""

    def __init__(self):
        self.n = TAILLE * SUR
        self.img = Image.new("L", (self.n, self.n), 0)
        self.d = ImageDraw.Draw(self.img)

    def _p(self, x, y):
        return (x * SUR, y * SUR)

    def ligne(self, pts, l=1.6):
        w = max(1, round(l * SUR))
        pts = [self._p(x, y) for x, y in pts]
        self.d.line(pts, fill=255, width=w, joint="curve")
        r = w / 2  # bouts arrondis
        for x, y in (pts[0], pts[-1]):
            self.d.ellipse((x - r, y - r, x + r, y + r), fill=255)

    def cercle(self, cx, cy, r, l=1.6):
        self.d.ellipse((
            (cx - r) * SUR, (cy - r) * SUR, (cx + r) * SUR, (cy + r) * SUR), outline=255, width=max(1, round(l * SUR)))

    def disque(self, cx, cy, r):
        self.d.ellipse(((cx - r) * SUR, (cy - r) * SUR, (cx + r) * SUR, (cy + r) * SUR), fill=255)

    def finir(self):
        """Trait net + halo doux (flou calculé à petite taille), réduit à 256 × 256, blanc + alpha."""
        net = self.img.resize((TAILLE, TAILLE), Image.Resampling.LANCZOS)
        petit = net.resize((TAILLE // 2, TAILLE // 2), Image.Resampling.BILINEAR)
        halo1 = petit.filter(ImageFilter.GaussianBlur(2.0)).resize((TAILLE, TAILLE), Image.Resampling.BILINEAR)
        halo2 = petit.filter(ImageFilter.GaussianBlur(5.0)).resize((TAILLE, TAILLE), Image.Resampling.BILINEAR)
        alpha = ImageChops.add(net, ImageChops.add(halo1.point(lambda v: v * 0.55), halo2.point(lambda v: v * 0.35)))
        blanc = Image.new("RGBA", (TAILLE, TAILLE), (255, 255, 255, 0))
        blanc.putalpha(alpha)
        return blanc


C = TAILLE / 2


def polaire(r, a, cx=C, cy=C):
    return (cx + r * math.cos(a), cy + r * math.sin(a))


def arc(t, r, a0, a1, l=1.6, cx=C, cy=C, pas=None):
    n = pas or max(8, int(abs(a1 - a0) * r / 3))
    t.ligne([polaire(r, a0 + (a1 - a0) * i / n, cx, cy) for i in range(n + 1)], l)


def graine(style, couche):
    return zlib.crc32(f"arcanum:{style}:{couche}".encode())


# ---------------------------------------------------------------- runes
GRILLE = [(x, y) for y in (-1, 0, 1) for x in (-1, 0, 1)]


def alphabet(taille=32):
    """Alphabet inventé d'Arcanum : 32 glyphes fixes (même graine pour tous les styles)."""
    rnd = random.Random(0xA7CA)
    glyphes, vus = [], set()
    while len(glyphes) < taille:
        traits = []
        for _ in range(rnd.randint(2, 4)):
            a, b = rnd.sample(range(9), 2)
            traits.append(tuple(sorted((a, b))))
        cle = tuple(sorted(set(traits)))
        if len(cle) < 2 or cle in vus:
            continue
        vus.add(cle)
        point = rnd.random() < 0.35  # certains glyphes portent un point
        glyphes.append((cle, point))
    return glyphes


ALPHABET = alphabet()


def rune(t, cx, cy, angle, taille, glyphe, l=1.3):
    traits, point = glyphe
    # Repère local : x tangent au cercle, y radial (le haut du glyphe vers l'extérieur).
    ux, uy = -math.sin(angle), math.cos(angle)
    vx, vy = math.cos(angle), math.sin(angle)

    def loc(i):
        gx, gy = GRILLE[i]
        return (cx + (gx * ux + gy * vx) * taille, cy + (gx * uy + gy * vy) * taille)

    for a, b in traits:
        t.ligne([loc(a), loc(b)], l)
    if point:
        x, y = loc(4)
        t.disque(x + vx * taille * 0.15, y + vy * taille * 0.15, l * 0.9)


# ---------------------------------------------------------------- couches
def couche_ring(style, s):
    t = Toile()
    t.cercle(C, C, 122, 2.0)
    t.cercle(C, C, 114, 1.4)
    n = s["graduations"]
    for i in range(n):
        a = 2 * math.pi * i / n
        long = 8 if i % 4 == 0 else 4
        t.ligne([polaire(114, a), polaire(114 - long, a)], 1.1)
    # Noeuds entre les deux anneaux, un par branche de la figure.
    b = s["figure"][0]
    for i in range(b):
        a = 2 * math.pi * i / b - math.pi / 2
        x, y = polaire(118, a)
        t.disque(x, y, 3.2)
    return t.finir()


def couche_runes(style, s):
    t = Toile()
    t.cercle(C, C, 100, 1.4)
    t.cercle(C, C, 76, 1.4)
    rnd = random.Random(graine(style, "runes"))
    n = s["runes"]
    for i in range(n):
        a = 2 * math.pi * i / n
        x, y = polaire(88, a)
        rune(t, x, y, a, 6.2, ALPHABET[rnd.randrange(len(ALPHABET))])
        # Petit séparateur entre deux runes.
        xs, ys = polaire(88, a + math.pi / n)
        t.disque(xs, ys, 1.2)
    return t.finir()


def polygramme(t, branches, saut, r, rot=-math.pi / 2, l=1.6):
    pts = [polaire(r, rot + 2 * math.pi * i / branches) for i in range(branches)]
    vus = set()
    for depart in range(branches):
        if depart in vus:
            continue
        chemin, i = [], depart
        while i not in vus:
            vus.add(i)
            chemin.append(pts[i])
            i = (i + saut) % branches
        chemin.append(pts[depart])
        t.ligne(chemin, l)


def couche_core(style, s):
    t = Toile()
    b, k = s["figure"]
    polygramme(t, b, k, 70)
    t.cercle(C, C, 70, 1.1)
    MOTIFS[s["motif"]](t, s)
    return t.finir()


# ---------------------------------------------------------------- motifs centraux
def m_noeud(t, s):
    for i in range(3):
        a = 2 * math.pi * i / 3 - math.pi / 2
        x, y = polaire(14, a)
        t.cercle(x, y, 18, 1.4)
    t.disque(C, C, 3)


def m_flamme(t, s):
    # Trois langues de feu qui montent vers le centre, triangle intérieur.
    polygramme(t, 3, 1, 36, rot=math.pi / 2)
    for i in range(3):
        a = 2 * math.pi * i / 3 - math.pi / 2
        pts = []
        for j in range(13):
            u = j / 12
            r = 40 - 34 * u
            pts.append(polaire(r, a + 0.35 * math.sin(u * math.pi * 1.5)))
        t.ligne(pts, 1.5)
    t.cercle(C, C, 7, 1.4)


def m_flocon(t, s):
    for i in range(6):
        a = 2 * math.pi * i / 6 - math.pi / 2
        t.ligne([polaire(6, a), polaire(48, a)], 1.6)
        for r, lg in ((22, 9), (36, 7)):
            base = polaire(r, a)
            for sgn in (-1, 1):
                t.ligne([base, polaire(r + lg, a + sgn * 0.32)], 1.2)
    polygramme(t, 6, 1, 14, rot=0)


def m_spirale(t, s):
    bras = s.get("bras", 4)
    serre = s.get("serre", False)
    for i in range(bras):
        a0 = 2 * math.pi * i / bras
        pts = []
        for j in range(60):
            u = j / 59
            r = 4 + 52 * (u ** (1.6 if serre else 1.0))
            pts.append(polaire(r, a0 + u * (3.6 if serre else 2.4)))
        t.ligne(pts, 1.5)
    if serre:
        t.cercle(C, C, 9, 2.2)
    else:
        t.disque(C, C, 3)


def m_petales(t, s):
    n = 5
    for i in range(n):
        a = 2 * math.pi * i / n - math.pi / 2
        pts = []
        for j in range(41):
            u = 2 * math.pi * j / 40
            x, y = 26 * math.cos(u) + 26, 10 * math.sin(u)  # ellipse posée sur le centre
            pts.append((C + x * math.cos(a) - y * math.sin(a), C + x * math.sin(a) + y * math.cos(a)))
        t.ligne(pts, 1.4)
        t.ligne([polaire(8, a + math.pi / n), polaire(30, a + math.pi / n)], 1.0)
    t.cercle(C, C, 8, 1.4)


def m_etoile(t, s):
    polygramme(t, 8, 3, 42, rot=-math.pi / 2 + math.pi / 8)
    polygramme(t, 4, 1, 20)
    t.disque(C, C, 3.5)


def m_tourbillon(t, s):
    # Cercles décalés qui tournent autour du centre.
    for i in range(6):
        a = 2 * math.pi * i / 6
        x, y = polaire(10 + i * 2, a)
        t.cercle(x, y, 18 + i * 5, 1.1)
    t.disque(C, C, 2.5)


def m_orbites(t, s):
    n = s.get("perles", 7)
    t.cercle(C, C, 44, 1.2)
    t.cercle(C, C, 26, 1.2)
    for i in range(n):
        a = 2 * math.pi * i / n
        x, y = polaire(44, a)
        t.disque(x, y, 3.4)
        x, y = polaire(26, a + math.pi / n)
        t.disque(x, y, 2.0)
    t.cercle(C, C, 9, 2.0)


def m_cadran(t, s):
    for i in range(12):
        a = 2 * math.pi * i / 12 - math.pi / 2
        long = 10 if i % 3 == 0 else 5
        t.ligne([polaire(50, a), polaire(50 - long, a)], 1.6 if i % 3 == 0 else 1.1)
    t.cercle(C, C, 52, 1.2)
    t.ligne([(C, C), polaire(40, -math.pi / 2)], 2.0)           # grande aiguille
    t.ligne([(C, C), polaire(26, -math.pi / 2 + 2.1)], 2.4)     # petite aiguille
    t.cercle(C, C, 5, 1.6)


def m_faille(t, s):
    a = -math.pi / 4
    t.ligne([polaire(56, a + math.pi), polaire(56, a)], 1.8)
    for d in (-36, -12, 12, 36):
        x, y = polaire(d, a)
        t.ligne([(x - 5, y), (x, y - 5), (x + 5, y), (x, y + 5), (x - 5, y)], 1.2)


def m_lames(t, s):
    for i in range(6):
        a = 2 * math.pi * i / 6
        cx, cy = polaire(22, a)
        arc(t, 24, a - 1.2, a + 1.2, 1.6, cx, cy)
        arc(t, 18, a - 1.0, a + 1.0, 1.0, *polaire(16, a))
    t.disque(C, C, 3)


def m_oeil(t, s):
    for sgn in (-1, 1):
        # Amande : deux arcs de grand cercle.
        cy = C + sgn * 30
        a0 = math.atan2(-sgn * 30, -44) if sgn < 0 else math.atan2(-sgn * 30, 44)
        pts = []
        for j in range(41):
            x = -44 + 88 * j / 40
            y = sgn * (24 - 24 * (x / 44) ** 2)
            pts.append((C + x, C - y))
        t.ligne(pts, 1.6)
    t.cercle(C, C, 16, 1.6)
    t.disque(C, C, 6)


def m_eclair(t, s):
    pts = [(C + 6, C - 52), (C - 10, C - 6), (C + 6, C - 2), (C - 8, C + 52)]
    t.ligne(pts, 2.2)
    for sgn in (-1, 1):
        t.ligne([(C + sgn * 24, C - 30), (C + sgn * 32, C - 14)], 1.1)
        t.ligne([(C + sgn * 26, C + 14), (C + sgn * 34, C + 30)], 1.1)


def m_chevrons(t, s):
    sens = s.get("sens", 1)  # 1 : vers l'extérieur (Apogée) ; -1 : vers le centre (Piqué)
    for i in range(4):
        a = 2 * math.pi * i / 4 - math.pi / 2
        for r in (18, 32, 46):
            pointe = polaire(r + 7 * sens, a)
            t.ligne([polaire(r, a - 0.35 * 22 / r), pointe, polaire(r, a + 0.35 * 22 / r)], 1.4)
    t.cercle(C, C, 7, 1.4)


def m_sceaux(t, s):
    polygramme(t, 5, 2, 30)
    for i in range(5):
        a = 2 * math.pi * i / 5 - math.pi / 2
        x, y = polaire(48, a)
        t.cercle(x, y, 7, 1.2)
        t.disque(x, y, 2)


def m_viseur(t, s):
    t.cercle(C, C, 30, 1.6)
    t.cercle(C, C, 12, 1.2)
    for i in range(4):
        a = math.pi / 2 * i
        t.ligne([polaire(18, a), polaire(52, a)], 1.6)
    t.disque(C, C, 3)


def m_fissures(t, s):
    rnd = random.Random(graine("cataclysm", "fissures"))
    for i in range(7):
        a = 2 * math.pi * i / 7 + rnd.uniform(-0.2, 0.2)
        pts, r = [(C, C)], 0
        while r < 56:
            r += rnd.uniform(8, 14)
            pts.append(polaire(min(r, 58), a + rnd.uniform(-0.18, 0.18)))
        t.ligne(pts, 1.5)
    t.cercle(C, C, 10, 2.0)


def m_soleil(t, s):
    t.cercle(C, C, 20, 2.0)
    t.cercle(C, C, 13, 1.2)
    for i in range(24):
        a = 2 * math.pi * i / 24
        long = 56 if i % 2 == 0 else 40
        t.ligne([polaire(25, a), polaire(long, a)], 1.6 if i % 2 == 0 else 1.0)
    t.disque(C, C, 5)


def m_neant(t, s):
    # Sphère qui se referme : cercles concentriques de plus en plus serrés, deux orbites croisées.
    for i, r in enumerate((46, 34, 25, 18, 13, 9)):
        t.cercle(C, C, r, 1.6 if i % 2 == 0 else 1.0)
    for sgn in (-1, 1):
        pts = []
        for j in range(61):
            u = 2 * math.pi * j / 60
            x, y = 50 * math.cos(u), 16 * math.sin(u)
            a = sgn * math.pi / 4
            pts.append((C + x * math.cos(a) - y * math.sin(a), C + x * math.sin(a) + y * math.cos(a)))
        t.ligne(pts, 1.2)
    t.disque(C, C, 4)


def m_goutte(t, s):
    # Goutte centrale et vaguelettes.
    pts = []
    for j in range(61):
        u = 2 * math.pi * j / 60
        r = 20 * (1 - math.sin(u)) ** 0.9 / 1.6
        pts.append((C + r * math.cos(u) * 1.1, C + 6 - r * math.sin(u) * 1.0 - 4))
    t.ligne(pts, 1.6)
    for r in (32, 42, 52):
        arc(t, r, math.pi * 0.15, math.pi * 0.85, 1.2)
    t.disque(C, C + 4, 3)


MOTIFS = {
    "noeud": m_noeud, "flamme": m_flamme, "flocon": m_flocon, "spirale": m_spirale, "petales": m_petales,
    "etoile": m_etoile, "tourbillon": m_tourbillon, "orbites": m_orbites, "cadran": m_cadran, "faille": m_faille,
    "lames": m_lames, "oeil": m_oeil, "eclair": m_eclair, "chevrons": m_chevrons, "sceaux": m_sceaux,
    "viseur": m_viseur, "fissures": m_fissures, "soleil": m_soleil, "neant": m_neant, "goutte": m_goutte,
}

DESSINS = {"ring": couche_ring, "runes": couche_runes, "core": couche_core}


# ---------------------------------------------------------------- fichiers
def ecrire_json(chemin, donnees):
    with open(chemin, "w", encoding="utf-8", newline="\n") as f:
        f.write(json.dumps(donnees, indent="\t") + "\n")


def disque_solaire(couche):
    """Style spécial « sun_disc » (vague 6) : le soleil qui grandit jusqu'à couvrir le ciel.
    core = disque plein au bord adouci ; ring = couronne qui s'estompe ; runes = rayons."""
    n = TAILLE
    px = []
    for y in range(n):
        for x in range(n):
            dx, dy = (x + 0.5 - C) / C, (y + 0.5 - C) / C
            r = math.hypot(dx, dy)
            if couche == "core":
                a = 255 if r < 0.60 else max(0.0, 1 - (r - 0.60) / 0.08) * 255
            elif couche == "ring":
                a = 0 if r > 1 else 170 * math.exp(-max(0.0, r - 0.58) / 0.16) * min(1.0, (1 - r) / 0.1)
            else:
                ang = math.atan2(dy, dx)
                rayons = max(0.0, math.cos(ang * 9)) ** 10 + 0.6 * max(0.0, math.cos(ang * 9 + math.pi / 2)) ** 14
                a = 0 if r > 1 or r < 0.55 else 230 * rayons * (1 - (r - 0.55) / 0.45)
            px.append(int(max(0, min(255, a))))
    alpha = Image.new("L", (n, n))
    alpha.putdata(px)
    img = Image.new("RGBA", (n, n), (255, 255, 255, 0))
    img.putalpha(alpha)
    return img


SPECIAUX = {"sun_disc": disque_solaire}


def ecrire_style(style):
    s = STYLES.get(style)
    images = {}
    for couche in COUCHES:
        nom = f"{style}_{couche}"
        img = SPECIAUX[style](couche) if style in SPECIAUX else DESSINS[couche](style, s)
        img.save(os.path.join(TEXTURES, nom + ".png"))
        images[couche] = img
        ecrire_json(os.path.join(MODELES, f"circle_{nom}.json"), {
            "parent": "arcanum:fx/plane",
            "textures": {"layer": f"arcanum:item/fx/circle/{nom}"},
        })
        ecrire_json(os.path.join(ITEMS, nom + ".json"), {
            "model": {
                "type": "minecraft:model",
                "model": f"arcanum:fx/circle_{nom}",
                "tints": [{"type": "minecraft:custom_model_data", "index": 0, "default": 16777215}],
            }
        })
    return images


def apercu(rendus):
    """Planche d'aperçu : chaque style, couches superposées, sur fond nuit. Non livrée avec le mod."""
    cote = 160
    cols = 7
    lignes = (len(rendus) + cols - 1) // cols
    planche = Image.new("RGBA", (cols * cote, lignes * cote), (14, 12, 24, 255))
    couleurs = {"arcane": (200, 170, 255)}
    try:
        with open(os.path.join(RACINE, "src", "main", "java", "com", "tsukanix", "arcanum", "particle", "SpellColors.java"),
                  encoding="utf-8") as f:
            for ligne in f:
                if 'Map.entry("' in ligne:
                    nom = ligne.split('"')[1]
                    hexa = int(ligne.split("0x")[1][:6], 16)
                    couleurs[nom] = (hexa >> 16, (hexa >> 8) & 255, hexa & 255)
    except OSError:
        pass
    for i, (style, images) in enumerate(rendus.items()):
        rgb = couleurs.get(style, (255, 255, 255))
        if sum(rgb) < 120:  # couleurs très sombres (Cataclysme, Gueule du vide) : éclaircies pour l'aperçu
            rgb = tuple(min(255, c + 110) for c in rgb)
        case = Image.new("RGBA", (TAILLE, TAILLE), (0, 0, 0, 0))
        for couche in COUCHES:
            teinte = Image.new("RGBA", (TAILLE, TAILLE), rgb + (0,))
            teinte.putalpha(images[couche].getchannel("A"))
            case = Image.alpha_composite(case, teinte)
        case = case.resize((cote, cote), Image.Resampling.LANCZOS)
        planche.alpha_composite(case, ((i % cols) * cote, (i // cols) * cote))
    sortie = os.path.join(RACINE, "build", "apercu_cercles.png")
    os.makedirs(os.path.dirname(sortie), exist_ok=True)
    planche.save(sortie)
    print("Aperçu :", sortie)


def principal(args):
    voir = "--apercu" in args
    noms = [a for a in args if not a.startswith("--")] or list(STYLES) + list(SPECIAUX)
    inconnus = [n for n in noms if n not in STYLES and n not in SPECIAUX]
    if inconnus:
        sys.exit(f"Styles inconnus : {inconnus}. Styles : {', '.join(STYLES)}")
    for dossier in (TEXTURES, MODELES, ITEMS):
        os.makedirs(dossier, exist_ok=True)
    rendus = {}
    for style in noms:
        rendus[style] = ecrire_style(style)
        print(f"{style} : {', '.join(COUCHES)}")
    if voir:
        apercu(rendus)


if __name__ == "__main__":
    principal(sys.argv[1:])
