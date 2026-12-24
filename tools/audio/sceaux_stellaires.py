"""Musique des Sceaux stellaires, composition originale entièrement synthétisée.

Temps forts lus dans le code (20 ticks = 1 s) :
  montée : un cercle toutes les 0,6 s (12 ticks), cinq au plus ; chaque cercle ajoute sa note, à 3 s l'accord est complet et s'éteint.
  rafale : part au relâchement ; les étoiles pleuvent 3,5 s (70 ticks), les dernières touchent, puis la mélodie retombe.

Lancer : python sceaux_stellaires.py [dossier de sortie]   (numpy, scipy, soundfile)
"""
import sys
import numpy as np
from but_cosmique import SR, OUT, add, filt, hz, n_of
from partition import brass, choir, drum, edges, master, metal, mix, reverb, riser, save, times

RATE = .125                                                                # une étoile de la mélodie tous les huitièmes de seconde

def star(m, d=1.4, decay=3.2):
    """Une étoile : cloche de verre, presque pure, avec un grain très aigu à l'attaque."""
    t = times(d)
    f = hz(m)
    x = np.sin(2 * np.pi * f * t) + .45 * np.sin(2 * np.pi * f * 2.003 * t) * np.exp(-3 * t) + .22 * np.sin(2 * np.pi * f * 4.02 * t) * np.exp(-9 * t)
    return edges(x * np.exp(-decay * t), .002, .1)

def fade(x, d, p=1.5):
    x[:, -n_of(d):] *= np.linspace(1, 0, n_of(d)) ** p
    return x

def rise():
    rng = np.random.default_rng(1601)
    buf = np.zeros((2, n_of(5.2)))
    for i, m in enumerate((69, 73, 76, 80, 83)):                           # la majeur, note par note, jusqu'à la neuvième
        at = .6 * (i + 1)
        pan = (i - 2) / 2.6                                                # de gauche à droite, comme les cercles
        add(buf, star(m, 2.2, 1.7), at, .46, pan)
        add(buf, star(m + 12, 1.2, 4), at + .06, .16, -pan)
        add(buf, metal(hz(m + 24), .5, 14), at, .05, pan)
        mix(buf, choir(rng, m - 12, 4.4 - at, 'o', 'e', .35, 1.2, 3), at, .10)
    t = times(3.0)
    dust = filt(rng.normal(size=len(t)), 'bandpass', [4500, 11000]) * (.5 + .5 * np.sin(2 * np.pi * t / .6 - np.pi / 2)) * t / 3
    add(buf, edges(dust, .2, .05), 0, .10)
    add(buf, edges(np.sin(2 * np.pi * hz(45) * t) * t / 3, .3, .1), 0, .20)
    return fade(master(reverb(rng, buf, 2.6, .36), .72), 1.6)

def burst():
    rng = np.random.default_rng(1602)
    buf = np.zeros((2, n_of(7.4)))
    add(buf, drum(rng, 36, 120, 3, 1, 1.6), 0, 1.0)
    chords = ((45, 57, 64, 69, 73), (42, 54, 61, 66, 69), (38, 50, 57, 62, 66), (40, 52, 59, 64, 68))   # la, fa dièse mineur, ré, mi
    fall = ((93, 88, 85, 81, 90, 85, 81), (90, 85, 81, 78, 88, 81, 78), (90, 86, 81, 78, 85, 81, 74), (92, 88, 83, 80, 86, 83, 76))
    for i, ch in enumerate(chords):                                        # quatre accords de 0,875 s : 3,5 s, la durée de la rafale
        at = i * .875
        for m in ch:
            mix(buf, choir(rng, m, .95, 'o', 'a', .05, .1, 3), at, .20 if m < 55 else .15)
        add(buf, brass(ch[0], .85, .7, .03), at, .30)
        add(buf, drum(rng, 44, 80, 6, .8, .7), at, .65)
        add(buf, drum(rng, 60, 60, 10, .6, .3), at + .5, .30)
        for k, m in enumerate(fall[i]):                                    # la pluie d'étoiles, d'un cercle à l'autre
            pan = ((i * 7 + k) % 5 - 2) / 2.6
            add(buf, star(m, 1.0, 4.5), at + k * RATE, .30, pan)
            add(buf, star(m + 12, .5, 9), at + k * RATE + RATE / 2, .12, -pan)
    lead = ((76, 0, .875), (73, .875, .5), (78, 1.375, .375), (81, 1.75, .875), (80, 2.625, .875))
    for m, s, d in lead:
        add(buf, brass(m, d * .97, 1.2, .03), s, .20, -.25)
    add(buf, riser(rng, .9, 800, 9000), 2.6, .30)
    add(buf, drum(rng, 34, 130, 2.4, 1, 2.0), 3.5, 1.1)                    # la dernière étoile touche
    for m in (45, 57, 64, 69, 73, 76):
        mix(buf, choir(rng, m, 2.6, 'a', 'o', .03, 2.0, 3), 3.5, .17)
    add(buf, brass(45, 1.6, .8, .02, .9), 3.5, .30)
    at = 3.6
    for k, m in enumerate((93, 88, 85, 81, 76, 73, 69)):                   # ce qui reste retombe, de plus en plus lentement
        add(buf, star(m, 1.8, 2.2), at, .30 - .025 * k, ((k * 2) % 5 - 2) / 2.6)
        at += .16 + .055 * k
    return fade(master(reverb(rng, buf, 2.8, .32), .56), 1.8)

if __name__ == '__main__':
    out = sys.argv[1] if len(sys.argv) > 1 else OUT
    for name, fn in (('star_sigils_rise', rise), ('star_sigils_burst', burst)):
        save(name, fn(), out)
