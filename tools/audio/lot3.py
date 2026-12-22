"""Sons du troisième lot : Rémanence, Paume-miroir, Fil de vie, Mines de givre. Tout est synthétisé par nous.

Sons placés dans l'espace : mono, courts, sans musique. Lancer : python lot3.py [dossier de sortie]   (numpy, scipy, soundfile)
"""
import os
import sys
import numpy as np
import soundfile as sf
from but_cosmique import SR, OUT, filt, n_of
from partition import drum, edges, metal, reverb, times
from lot2 import put, sweep

def tone(f, d, decay, parts=((1, 1), (2.01, .35), (3.02, .15)), attack=.004):
    t = times(d)
    x = sum(g * np.sin(2 * np.pi * f * k * t) * np.exp(-decay * k ** .5 * t) for k, g in parts)
    return x * np.minimum(1, t / attack)

def remnant_dash(rng):
    buf = np.zeros(n_of(.42))
    t = times(.03)
    put(buf, filt(rng.normal(size=len(t)), 'highpass', 2500) * np.exp(-160 * t), 0, 1.5)       # claquement sec
    for i in range(7):                                                                         # crépitement
        u = times(.012)
        put(buf, filt(rng.normal(size=len(u)), 'bandpass', [1500, 8000]) * np.exp(-300 * u), .01 + rng.uniform(0, .16), rng.uniform(.4, 1))
    put(buf, sweep(rng, .26, 5200, 500, lambda q: (1 - q) ** 1.5), .005, .9)
    put(buf, drum(rng, 190, 70, 26, .4, .15), 0, .8)
    return buf

def remnant_land(rng):
    buf = sweep(rng, .30, 420, 1500, lambda q: np.sin(np.pi * q ** .6) ** 2, 1.9)
    put(buf, tone(880, .28, 16), .02, .10)
    return buf

def palm_open(rng):
    buf = np.zeros(n_of(.8))
    for i, f in enumerate((784, 988, 1319, 1568)):                                             # note de cristal qui monte
        put(buf, tone(f, .6, 8, ((1, 1), (2.76, .30), (5.4, .10))), .035 * i, .3 + .08 * i)
    return buf

def palm_gong(rng):
    buf = np.zeros(n_of(1.3))
    put(buf, tone(196, 1.2, 4, ((1, 1), (1.48, .6), (2.09, .5), (2.93, .35), (4.1, .2)), .002), 0, .7)
    put(buf, metal(1180, .6, 8), 0, .5)
    t = times(.03)
    put(buf, filt(rng.normal(size=len(t)), 'highpass', 3000) * np.exp(-150 * t), 0, .6)
    return buf

def thread_hum(rng):
    t = times(1.2)
    x = sum(g * np.sin(2 * np.pi * f * t + 1.5 * np.sin(2 * np.pi * v * t)) for f, g, v in ((196, 1, 3.1), (293.7, .6, 4.3), (392, .35, 5.2), (98, .5, 2.1)))
    return x * np.sin(np.pi * t / 1.2) ** .8

def thread_bell(rng):
    buf = np.zeros(n_of(.8))
    put(buf, tone(1174.7, .7, 7, ((1, 1), (2.4, .25), (4.2, .08))), 0, .7)
    put(buf, tone(1568, .6, 8, ((1, 1), (2.4, .2))), .05, .4)
    return buf

def thread_snap(rng):
    buf = np.zeros(n_of(.6))
    d = .45
    t = times(d)
    put(buf, np.sin(2 * np.pi * np.cumsum(330 * np.exp(-3 * t) + 60) / SR) * np.exp(-9 * t), .01, .9)   # la corde retombe
    u = times(.04)
    put(buf, filt(rng.normal(size=len(u)), 'bandpass', [900, 5000]) * np.exp(-110 * u), 0, 1)
    return buf

def ice(rng, buf, count, spread, lo, hi, gain, power=1.):
    for i in range(count):
        put(buf, tone(rng.uniform(lo, hi), .22, rng.uniform(16, 34), ((1, 1), (2.32, .5), (3.9, .25)), .001), spread * rng.random() ** power, gain * rng.uniform(.4, 1))

def mines_throw(rng):
    buf = np.zeros(n_of(.7))
    put(buf, sweep(rng, .22, 700, 2600, lambda q: np.sin(np.pi * q)), 0, .4)
    ice(rng, buf, 9, .4, 1900, 4200, .4)
    return buf

def mines_arm(rng):
    buf = np.zeros(n_of(.5))
    for i in range(9):                                                                         # la glace craque
        u = times(.02)
        put(buf, filt(rng.normal(size=len(u)), 'bandpass', [700, 4500]) * np.exp(-190 * u), .015 * i + rng.uniform(0, .02), rng.uniform(.5, 1.2))
    put(buf, tone(620, .3, 12), .13, .35)
    return buf

def mines_alarm(rng):
    buf = np.zeros(n_of(.75))
    for i in range(6):                                                                         # carillon de plus en plus rapide : 0,5 s
        put(buf, tone(1568 * 1.06 ** i, .25, 18, ((1, 1), (2.76, .4))), .5 * (1 - (1 - i / 6) ** 1.5), .5 + .08 * i)
    return buf

def mines_burst(rng):
    buf = np.zeros(n_of(1.3))
    put(buf, drum(rng, 110, 55, 13, .9, .4), 0, 1.3)
    t = times(.5)
    put(buf, filt(rng.normal(size=len(t)), 'highpass', 2200) * np.exp(-16 * t), 0, .8)
    ice(rng, buf, 34, .7, 1500, 6000, .42, 2.2)
    return buf

SOUNDS = dict(afterimage=(remnant_dash, remnant_land), mirror_palm=(palm_open, palm_gong), life_thread=(thread_hum, thread_bell, thread_snap),
    frost_mines=(mines_throw, mines_arm, mines_alarm, mines_burst))

if __name__ == '__main__':
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(OUT, '..')
    for i, (spell, makers) in enumerate(SOUNDS.items()):
        for j, make in enumerate(makers):
            rng = np.random.default_rng(4100 + 10 * i + j)
            x = np.pad(make(rng), (0, n_of(.25)))
            if make is not thread_hum:
                x = reverb(rng, np.array([x, x]), .4, .12)[0][:len(x)]
            x = edges(x, .002, .12)
            x = x / np.abs(x).max() * .8
            name = make.__name__.split('_')[1]
            f = os.path.abspath(os.path.join(out, spell, name + '.ogg'))
            os.makedirs(os.path.dirname(f), exist_ok=True)
            with sf.SoundFile(f, 'w', SR, 1, format='OGG', subtype='VORBIS', compression_level=.5) as o:
                for k in range(0, len(x), 4096):
                    o.write(x[k:k + 4096].astype(np.float32))
            print(spell, name, '%.2f s' % (len(x) / SR), 'force %.3f' % np.sqrt((x ** 2).mean()), os.path.getsize(f) // 1024, 'Ko')
