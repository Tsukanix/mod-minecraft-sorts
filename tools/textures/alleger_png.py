"""Allège les PNG du mod SANS PERTE : mêmes pixels, au bit près, y compris la couleur cachée sous les pixels transparents.

Pour chaque image : essaie RGBA, RGB, gris, gris + alpha et palette (toujours 8 bits, sans entrelacement, formats que
Minecraft lit), plusieurs filtres de lignes et plusieurs réglages de zlib niveau 9, garde le plus petit, puis relit le
fichier obtenu et compare tous les pixels avant d'écrire. Une image déjà plus petite n'est pas touchée.
Les blocs annexes (pHYs, gAMA, sRGB) sont enlevés : le jeu ne les lit pas. Une image qui porte une marque d'origine
C2PA (bloc caBX, signature de l'outil qui l'a créée) est laissée telle quelle : la réécrire casserait la signature.

    python tools/textures/alleger_png.py                       # tout src/main/resources/assets
    python tools/textures/alleger_png.py --essai un/dossier    # ne rien écrire
    python tools/textures/alleger_png.py --comparer HEAD~1     # compare les pixels avec ceux d'une révision git
"""
import argparse
import io
import os
import struct
import subprocess
import sys
import zlib
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
from PIL import Image

SIGNATURE = b"\x89PNG\r\n\x1a\n"
GRIS, RGB, PALETTE, GRIS_ALPHA, RGBA = 0, 2, 3, 4, 6


def lire(octets):
    """Pixels RGBA 8 bits, ou None si le format perdrait quelque chose (16 bits, animation)."""
    if octets[24] > 8:
        return None
    with Image.open(io.BytesIO(octets)) as im:
        if getattr(im, "n_frames", 1) > 1:
            return None
        return np.asarray(im.convert("RGBA")).copy()


def formes(px):
    """Toutes les écritures exactes de l'image : (type de couleur, octets par pixel, PLTE, tRNS)."""
    h, w = px.shape[:2]
    yield RGBA, px, None, None
    opaque = bool((px[..., 3] == 255).all())
    gris = bool((px[..., 0] == px[..., 1]).all() and (px[..., 1] == px[..., 2]).all())
    if opaque:
        yield RGB, px[..., :3], None, None
    if gris:
        yield (GRIS, px[..., :1], None, None) if opaque else (GRIS_ALPHA, px[..., [0, 3]], None, None)
    plat = px.reshape(-1, 4)
    cles = plat.astype(np.uint32) @ np.array([1 << 24, 1 << 16, 1 << 8, 1], np.uint32)
    valeurs, inverse, compte = np.unique(cles, return_inverse=True, return_counts=True)
    if len(valeurs) > 256:
        return
    couleurs = np.stack([(valeurs >> d) & 255 for d in (24, 16, 8, 0)], 1).astype(np.uint8)
    clair = couleurs[:, :3].astype(int) @ np.array([299, 587, 114])
    opaques = couleurs[:, 3] == 255
    # tRNS s'arrête à la dernière couleur transparente : les opaques vont à la fin
    for ordre in (np.lexsort((clair, opaques)), np.lexsort((-compte, opaques)), np.lexsort((clair, couleurs[:, 3]))):
        rang = np.empty(len(ordre), np.uint8)
        rang[ordre] = np.arange(len(ordre))
        c = couleurs[ordre]
        n = int((c[:, 3] != 255).sum())
        yield PALETTE, rang[inverse].reshape(h, w, 1), c[:, :3].tobytes(), c[:n, 3].tobytes() if n else None


def filtres(img):
    """Les cinq filtres PNG de chaque ligne : tableau (5, h, octets)."""
    h, w, bpp = img.shape
    x = img.reshape(h, w * bpp).astype(np.int16)
    a = np.zeros_like(x)
    a[:, bpp:] = x[:, :-bpp]
    b = np.zeros_like(x)
    b[1:] = x[:-1]
    c = np.zeros_like(x)
    c[1:, bpp:] = x[:-1, :-bpp]
    p = a + b - c
    pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
    paeth = np.where((pa <= pb) & (pa <= pc), a, np.where(pb <= pc, b, c))
    return np.stack([x, x - a, x - b, x - ((a + b) >> 1), x - paeth]).astype(np.uint8)


def assembler(f, choix):
    h = f.shape[1]
    return np.concatenate([choix[:, None].astype(np.uint8), f[choix, np.arange(h)]], 1).tobytes()


def entropie(f):
    """Filtre le moins désordonné de chaque ligne."""
    _, h, n = f.shape
    cout = np.empty((5, h))
    logs = np.log2(np.maximum(np.arange(n + 1), 1)) * np.arange(n + 1)
    for k in range(5):
        for y in range(h):
            cout[k, y] = -logs[np.bincount(f[k, y], minlength=256)].sum()
    return cout.argmin(0)


def essai_ligne(f):
    """Choix glouton : chaque ligne prend le filtre qui se comprime le mieux après les lignes d'avant."""
    _, h, n = f.shape
    choix = np.zeros(h, np.int64)
    fenetre = b""
    garde = max(4 * (n + 1), 8192)
    for y in range(h):
        meilleur = None
        for k in range(5):
            ligne = bytes([k]) + f[k, y].tobytes()
            z = zlib.compressobj(6, zlib.DEFLATED, -15, 9, zlib.Z_DEFAULT_STRATEGY, fenetre[-32768:]) if fenetre else zlib.compressobj(6, zlib.DEFLATED, -15, 9)
            t = len(z.compress(ligne) + z.flush())
            if meilleur is None or t < meilleur[0]:
                meilleur = t, k, ligne
        choix[y] = meilleur[1]
        fenetre = (fenetre + meilleur[2])[-garde:]
    return choix


def comprimer(brut):
    meilleur = None
    for strategie in (zlib.Z_DEFAULT_STRATEGY, zlib.Z_FILTERED, zlib.Z_RLE):
        for memoire in (8, 9):
            z = zlib.compressobj(9, zlib.DEFLATED, 15, memoire, strategie)
            r = z.compress(brut) + z.flush()
            if meilleur is None or len(r) < len(meilleur):
                meilleur = r
    return meilleur


def bloc(nom, contenu):
    return struct.pack(">I", len(contenu)) + nom + contenu + struct.pack(">I", zlib.crc32(nom + contenu))


def alleger(px):
    h, w = px.shape[:2]
    essais = []  # (taille au premier tri, numéro de l'écriture, filtre de chaque ligne)
    ecritures = []
    for n, (couleur, img, plte, trns) in enumerate(formes(px)):
        entete = SIGNATURE + bloc(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, couleur, 0, 0, 0))
        if plte:
            entete += bloc(b"PLTE", plte)
        if trns:
            entete += bloc(b"tRNS", trns)
        f = filtres(img)
        ecritures.append((entete, f))
        somme = np.minimum(f, 256 - f.astype(np.int16)).sum(2).argmin(0)
        for choix in [np.full(h, k) for k in range(5)] + [somme, entropie(f)]:
            essais.append((len(entete) + len(zlib.compress(assembler(f, choix), 6)), n, choix))
    essais.sort(key=lambda e: e[0])
    # réglages lents seulement pour les trois meilleurs essais, plus le choix ligne à ligne sur la meilleure écriture
    finale = [(n, choix) for _, n, choix in essais[:3]] + [(essais[0][1], essai_ligne(ecritures[essais[0][1]][1]))]
    sorties = [ecritures[n][0] + bloc(b"IDAT", comprimer(assembler(ecritures[n][1], choix))) + bloc(b"IEND", b"") for n, choix in finale]
    return min(sorties, key=len)


def traiter(chemin, essai):
    avant = Path(chemin).read_bytes()
    if b"caBX" in avant:
        return chemin, len(avant), len(avant), "laissé (marque d'origine C2PA)"
    px = lire(avant)
    if px is None:
        return chemin, len(avant), len(avant), "laissé (format)"
    apres = alleger(px)
    relu = lire(apres)
    if relu.shape != px.shape or not np.array_equal(relu, px):
        return chemin, len(avant), len(avant), "PIXELS DIFFÉRENTS, laissé"
    if len(apres) >= len(avant):
        return chemin, len(avant), len(avant), "déjà petit"
    if not essai:
        provisoire = Path(chemin + ".tmp")
        provisoire.write_bytes(apres)
        os.replace(provisoire, chemin)
    return chemin, len(avant), len(apres), "allégé"


def comparer(fichiers, revision):
    faux = total = nouveaux = 0
    for f in fichiers:
        r = subprocess.run(["git", "show", f"{revision}:./{Path(f).as_posix()}"], capture_output=True)
        if r.returncode:
            nouveaux += 1
            continue
        a, b = lire(r.stdout), lire(Path(f).read_bytes())
        total += 1
        if a is None or b is None or a.shape != b.shape or not np.array_equal(a, b):
            faux += 1
            print("DIFFÉRENT", f)
    print(f"{total} images comparées à {revision} (RGBA, au bit près) : {faux} différente(s), {nouveaux} absente(s) de la révision")
    return faux


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("chemins", nargs="*", default=["src/main/resources/assets"])
    a.add_argument("--essai", action="store_true", help="ne rien écrire")
    a.add_argument("--comparer", metavar="REVISION")
    a.add_argument("--fils", type=int, default=6)
    o = a.parse_args()
    fichiers = sorted({str(f) for c in o.chemins for f in (Path(c).rglob("*.png") if Path(c).is_dir() else [Path(c)])})
    if o.comparer:
        sys.exit(1 if comparer(fichiers, o.comparer) else 0)
    avant = apres = touches = 0
    with ProcessPoolExecutor(o.fils) as p:
        for chemin, x, y, etat in p.map(traiter, fichiers, [o.essai] * len(fichiers)):
            avant, apres, touches = avant + x, apres + y, touches + (y < x)
            print(f"{x:9d} -> {y:9d}  {etat}  {chemin}", flush=True)
    print(f"TOTAL {avant} -> {apres} octets ({100 * (avant - apres) / max(avant, 1):.1f} % de moins), {touches} image(s) sur {len(fichiers)}")


if __name__ == "__main__":
    main()
