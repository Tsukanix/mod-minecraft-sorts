"""Musique de l'Orgue des tempêtes, composition originale entièrement synthétisée : neuf accords d'orgue, un par éclair.

Temps forts lus dans TempestOrganSpell (20 ticks = 1 s) :
  montée (rise)  : 0 s, la soufflerie se remplit, pédale grave de ré ; 2 s (tick 40), première note jouée par le lanceur ;
                   2,8 s (tick 56), premier éclair.
  tempête (storm): commence au premier éclair. Neuf accords toutes les 0,6 s (12 ticks, 100 à la minute), chacun sur un
                   éclair ; le neuvième (4,8 s, tick 152) est l'accord entier de ré majeur ; il se relâche à 6,2 s.
Le sort joue lui-même les notes du lanceur (organ_note) et leur octave sur l'éclair (organ_strike) : un seul échantillon
de chaque, en la (69 et 81), transposé par le jeu. MELODY est la même liste que TempestOrganSpell.MELODY.

Lancer : python orgue_tempetes.py [dossier de sortie]   (numpy, scipy, soundfile)
"""
import os
import sys
import numpy as np
import soundfile as sf
from but_cosmique import SR, OUT, add, filt, hz, n_of
from partition import TICK, drum, edges, master, metal, reverb, riser, save, times

BEAT, FIRST_NOTE, FIRST_BOLT = 12 * TICK, 40 * TICK, 56 * TICK
MELODY = (62, 65, 67, 69, 70, 74, 73, 76, 78)
CHORDS = ((38, 50, 57, 62, 65), (34, 50, 58, 62, 65), (36, 52, 55, 60, 67), (41, 53, 57, 60, 69), (31, 50, 55, 58, 70),
    (34, 53, 58, 62, 74), (33, 52, 57, 61, 73), (33, 55, 61, 64, 76), (38, 50, 57, 62, 66, 69, 74, 78))
# Jeux de l'orgue : (rang, force). Fonds de 8 et 4 pieds, quinte, doublette, un peu de plein-jeu.
FULL = ((.5, .35), (1, 1), (2, .62), (3, .30), (4, .36), (6, .12), (8, .16))
FLUTE = ((1, 1), (2, .30), (3, .16), (4, .08))

def pipe(rng, m, d, stops=FULL, attack=.035, release=.09, chiff=.5):
    """Un tuyau : rangs légèrement désaccordés, souffle, et le petit crachement de l'attaque."""
    t = times(d)
    out = np.zeros_like(t)
    for rank, g in stops:
        f = hz(m) * rank * 2 ** (rng.normal(0, 2.2) / 1200)
        if f > 9000:
            continue
        ph = 2 * np.pi * f * t + rng.uniform(0, 6)
        # Chaque rang : une fondamentale et quelques harmoniques douces.
        out += g * (np.sin(ph) + .28 * np.sin(2 * ph) + .13 * np.sin(3 * ph) + .06 * np.sin(4 * ph)) * (1 - np.exp(-t / (attack / rank ** .5)))
    n = rng.normal(size=len(t))
    f = min(hz(m) * 2, 6000)
    out += chiff * filt(n, 'bandpass', [f * .8, f * 1.6]) * np.exp(-t / .03) + .035 * filt(n, 'bandpass', [900, 5000])
    return edges(out / 2.4, .004, release)

def chord(rng, buf, notes, at, d, gain, stops=FULL):
    for i, m in enumerate(notes):
        low = m < 45
        x = pipe(rng, m, d, ((.5, .5), (1, 1), (2, .5), (3, .2)) if low else stops)
        add(buf, x, at, gain * (1.25 if low else 1) / len(notes) ** .5, 0 if low else (i / (len(notes) - 1) - .5) * 1.4)

def rise():
    rng = np.random.default_rng(2901)
    total = FIRST_BOLT + 1.0
    buf = np.zeros((2, n_of(total)))
    t = times(FIRST_BOLT)
    # La soufflerie : trois respirations, de plus en plus pressées.
    n = rng.normal(size=len(t))
    breath = sum(np.exp(-((t - c) / w) ** 2) * g for c, w, g in ((.45, .28, .5), (1.25, .24, .75), (1.95, .2, 1.0)))
    add(buf, filt(n, 'bandpass', [180, 900]) * breath + .3 * filt(n, 'bandpass', [1500, 5000]) * breath, 0, .8, -.2)
    # Pédale de ré qui gonfle, puis la quinte et la tierce s'ajoutent.
    for m, at, g in ((26, 0, .75), (38, .3, .5), (45, 1.0, .34), (50, 1.5, .30), (53, 2.0, .24), (57, 2.4, .22)):
        d = FIRST_BOLT - at
        x = pipe(rng, m, d, FULL if m > 40 else ((.5, .4), (1, 1), (2, .6), (3, .3)), .3, .06, .1)
        add(buf, x * np.clip(times(d) / (d * .8), .05, 1) ** .8, at, g, (m - 40) / 30)
    # Les tuyaux qui sortent du sol : neuf coups sourds, du milieu vers les bords.
    for i in range(9):
        add(buf, drum(rng, 40 + 3 * i, 40, 9, .7, .5), .08 + i * .2, .34 + .03 * i, .7 * (-1) ** i * i / 9)
    add(buf, riser(rng, FIRST_BOLT, 250, 7000), 0, .55)
    buf = reverb(rng, buf, 2.2, .3)
    x = master(buf, .60)
    x[:, -n_of(1.0):] *= np.linspace(1, 0, n_of(1.0)) ** 1.5
    return x

def storm():
    rng = np.random.default_rng(2902)
    total = 7.4
    buf = np.zeros((2, n_of(total)))
    for i, notes in enumerate(CHORDS):
        at, last = i * BEAT, i == 8
        chord(rng, buf, notes, at, 1.45 if last else BEAT * .94, .62 if last else .50 + .012 * i)
        add(buf, drum(rng, 42, 85, 4.0, .8, 1.3), at, .85 + (.25 if last else 0))
        t = times(.5)
        crack = rng.normal(size=len(t))
        add(buf, edges(filt(crack, 'highpass', 2200) * np.exp(-22 * t), .001, .1), at, .28, .6 * (-1) ** i)
        if not last:                                                       # triolets de timbale entre deux éclairs
            for k, g in ((.5, .26), (.75, .34)):
                add(buf, drum(rng, 58, 40, 10, .5, .35), at + BEAT * k, g, .3 * (-1) ** i)
        add(buf, metal(hz(MELODY[i] + 12), 1.6 if last else .9, 3.4), at, .10, -.5 * (-1) ** i)
    add(buf, riser(rng, BEAT * 2, 400, 8000), 6 * BEAT, .6)
    # Sous l'accord final : un ré très grave qui tremble avec le tonnerre.
    d = times(2.2)
    add(buf, edges(filt(rng.normal(size=len(d)), 'lowpass', 140) * np.exp(-1.3 * d) * 3, .02, .4), 8 * BEAT, .5)
    buf = reverb(rng, buf, 3.4, .32)
    x = master(buf, .60)
    x[:, -n_of(1.2):] *= np.linspace(1, 0, n_of(1.2)) ** 1.4
    return x

def sample(name, x, out):
    """Son placé dans l'espace : mono."""
    x = x / np.abs(x).max() * .8
    f = os.path.abspath(os.path.join(out, '..', 'tempest_organ', name + '.ogg'))
    os.makedirs(os.path.dirname(f), exist_ok=True)
    with sf.SoundFile(f, 'w', SR, 1, format='OGG', subtype='VORBIS', compression_level=.5) as o:
        for i in range(0, len(x), 4096):
            o.write(x[i:i + 4096].astype(np.float32))
    print(name, '%.2f s' % (len(x) / SR), os.path.getsize(f) // 1024, 'Ko')

def room(rng, x, d, wet):
    y = np.pad(x, (0, n_of(d)))
    return edges(reverb(rng, np.array([y, y]), d, wet)[0], .002, .2)

def note():
    rng = np.random.default_rng(2903)
    return room(rng, pipe(rng, 69, .55, FULL, .02, .12, .9), .9, .22)

def strike():
    rng = np.random.default_rng(2904)
    x = pipe(rng, 81, .5, FLUTE, .006, .25, 1.0) * np.exp(-3.5 * times(.5))
    x = x + .5 * metal(hz(81), .5, 5)[:len(x)]
    t = times(.5)
    x += .6 * filt(rng.normal(size=len(t)), 'highpass', 2500) * np.exp(-30 * t)
    return room(rng, x, 1.1, .3)

if __name__ == '__main__':
    out = sys.argv[1] if len(sys.argv) > 1 else OUT
    save('tempest_organ_rise', rise(), out)
    save('tempest_organ_storm', storm(), out)
    sample('note', note(), out)
    sample('strike', strike(), out)
