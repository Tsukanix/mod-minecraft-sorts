"""Musique de l'Arbre du monde, « The Seed Remembers », composition originale entièrement synthétisée.

Temps forts lus dans le code (20 ticks = 1 s) :
  graine : 3 s d'incantation (60 ticks) ; une note grave s'ouvre, la lumière remonte de la terre.
  pousse : part au relâchement ; le tronc monte 7 s, la couronne s'ouvre de 7 à 10 s, la bénédiction finit à 15 s, puis tout retombe.
Ré majeur, trois temps, 100 à la noire (une mesure = 1,8 s) : une berceuse qui devient un hymne.

Lancer : python arbre_du_monde.py [dossier de sortie]   (numpy, scipy, soundfile)
"""
import sys
import numpy as np
from but_cosmique import SR, OUT, add, filt, hz, n_of
from partition import brass, choir, drum, edges, master, metal, mix, reverb, riser, save, times

BAR = 1.8
BEAT = BAR / 3

def fade(x, d, p=1.5):
    x[:, -n_of(d):] *= np.linspace(1, 0, n_of(d)) ** p
    return x

def harp(m, d=1.6, decay=3.0):
    """Corde pincée : les partiels hauts s'éteignent les premiers."""
    t = times(d)
    f = hz(m)
    x = sum(np.sin(2 * np.pi * f * k * t) * np.exp(-(decay + 1.4 * k) * t) / k ** 1.3 for k in range(1, 8) if f * k < SR / 2.2)
    return edges(x, .002, .08)

def flute(rng, m, d):
    """Flûte de bois : un souffle, un vibrato qui arrive tard."""
    t = times(d)
    vib = 1 + .004 * np.sin(2 * np.pi * 5.1 * t) * np.clip(t / .5, 0, 1)
    ph = 2 * np.pi * hz(m) * np.cumsum(vib) / SR
    air = filt(rng.normal(size=len(t)), 'bandpass', [hz(m) * .9, hz(m) * 2.4])
    return edges(np.sin(ph) + .22 * np.sin(2 * ph) + .08 * np.sin(3 * ph) + .10 * air, .07, .12)

def wood(rng, d=.9):
    """Le bois qui grandit : un craquement grave et lent."""
    t = times(d)
    x = filt(rng.normal(size=len(t)), 'bandpass', [90, 420]) * (np.sin(2 * np.pi * (9 + 6 * t) * t) > .2)
    return edges(x * np.exp(-2.5 * t), .02, .2)

def rise():
    rng = np.random.default_rng(1701)
    buf = np.zeros((2, n_of(5.0)))
    t = times(3.4)
    add(buf, edges(np.sin(2 * np.pi * hz(38) * t) * np.clip(t / 3, 0, 1), .4, .3), 0, .30)
    for i, m in enumerate((50, 57, 62, 66)):                                # la note grave s'ouvre en accord de ré
        mix(buf, choir(rng, m, 3.6 - .6 * i, 'u', 'o', .8, .9, 3), .6 * i, .13)
    for i, m in enumerate((62, 69, 74, 78, 81)):                            # une feuille par temps
        add(buf, harp(m), BEAT * i, .34, (i - 2) / 3)
        add(buf, metal(hz(m + 24), .5, 14), BEAT * i, .04, (2 - i) / 3)
    add(buf, wood(rng, 1.4), .2, .35, -.3)
    add(buf, wood(rng, 1.2), 1.7, .45, .3)
    add(buf, riser(rng, 1.4, 300, 5000), 1.6, .22)
    return fade(master(reverb(rng, buf, 2.8, .36), .72), 1.6)

def bloom():
    rng = np.random.default_rng(1702)
    buf = np.zeros((2, n_of(19.5)))
    add(buf, drum(rng, 34, 110, 2.6, 1, 1.8), 0, 1.0)
    #          ré            si mineur     sol            la             ré/fa dièse    sol            la             ré
    chords = ((38, 57, 62, 66), (35, 54, 59, 66), (43, 55, 59, 62), (45, 57, 61, 64), (42, 57, 62, 69), (43, 59, 62, 67), (45, 57, 64, 69), (38, 57, 66, 74))
    for i, ch in enumerate(chords):
        at, big = i * BAR, i >= 4                                          # la couronne s'ouvre à la cinquième mesure (7,2 s)
        for m in ch:
            mix(buf, choir(rng, m, BAR * 1.12, 'o', 'a' if big else 'o', .12, .25, 3), at, (.17 if big else .11))
        add(buf, brass(ch[0], BAR * .95, .8, .05), at, .28 if big else .18)
        add(buf, drum(rng, 40, 80, 5, .8, .8), at, .8 if big else .5)
        for b in (1, 2):
            add(buf, drum(rng, 52, 60, 9, .5, .3), at + b * BEAT, .30 if big else .16)
        for k in range(6):                                                  # la harpe grimpe comme une liane
            m = (*ch[1:], *(q + 12 for q in ch[1:]))[k] + (12 if big else 0)
            add(buf, harp(m, 1.3), at + k * BEAT / 2, .24, (k - 2.5) / 3.5)
        if i < 4:
            add(buf, wood(rng, 1.0), at + BEAT, .5, (-1) ** i * .4)
    tune = ((74, 0, 2), (76, 2, 1), (78, 3, 2), (74, 5, 1), (71, 6, 1.5), (74, 7.5, .5), (76, 8, 1), (73, 9, 2), (69, 11, 1),
            (81, 12, 2), (78, 14, 1), (79, 15, 1), (81, 16, 1), (83, 17, 1), (81, 18, 2), (76, 20, 1), (78, 21, 3))
    for m, s, d in tune:
        add(buf, flute(rng, m, d * BEAT * .98), s * BEAT, .19, -.2)
        if s >= 12:
            add(buf, brass(m - 12, d * BEAT * .96, 1.1, .04), s * BEAT, .17, .25)
            add(buf, metal(hz(m + 12), .9, 6), s * BEAT, .05, .1)
    add(buf, riser(rng, 1.5, 500, 8000), 5.7, .26)
    add(buf, drum(rng, 33, 130, 2.2, 1, 2.0), 4 * BAR, 1.0)
    end = 8 * BAR                                                          # 14,4 s : la bénédiction s'achève sur ré
    for m in (38, 50, 57, 62, 66, 69):
        mix(buf, choir(rng, m, 3.4, 'a', 'u', .05, 2.6, 3), end, .13)
    add(buf, drum(rng, 34, 90, 2.4, 1, 1.8), end, .8)
    at = end
    for k, m in enumerate((86, 81, 78, 74, 69, 66, 62)):                    # les pétales retombent
        add(buf, harp(m, 2.0, 1.8), at, .30 - .02 * k, ((k * 2) % 5 - 2) / 2.8)
        at += .26 + .05 * k
    return fade(master(reverb(rng, buf, 2.9, .32), .60), 2.4)

if __name__ == '__main__':
    out = sys.argv[1] if len(sys.argv) > 1 else OUT
    for name, fn in (('world_tree_rise', rise), ('world_tree_bloom', bloom)):
        save(name, fn(), out)
