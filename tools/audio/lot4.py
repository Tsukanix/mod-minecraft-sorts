"""Sons du quatrième lot, tier 2 : Moulin à runes, Doubles d'encre, Pluie claire, Deux-Portes. Tout est synthétisé par nous.

Sons placés dans l'espace : mono, courts, sans musique. Lancer : python lot4.py [dossier de sortie]   (numpy, scipy, soundfile)
"""
import os
import sys
import numpy as np
import soundfile as sf
from but_cosmique import SR, OUT, filt, n_of
from partition import drum, edges, metal, reverb, times
from lot2 import put, sweep
from lot3 import tone

def hiss(rng, d, lo, hi, decay):
    t = times(d)
    return filt(rng.normal(size=len(t)), 'bandpass', [lo, hi]) * np.exp(-decay * t)

def mill_spin(rng):
    d = 1.05                                                                                   # la mise en route : une seconde
    t = times(d)
    f = 60 + 420 * (t / d) ** 1.6
    ph = 2 * np.pi * np.cumsum(f) / SR
    x = (.6 * np.sin(ph) + .4 * np.sin(2.01 * ph) + .3 * np.sign(np.sin(ph * .5)) * .5) * (.25 + .75 * t / d)
    x = filt(x, 'lowpass', 2600)
    buf = x * .7
    k = 0.
    while k < d - .05:                                                                         # cliquetis de plus en plus serrés
        put(buf, metal(1500, .05, 60), k, .25)
        k += .16 * (1 - k / d) + .028
    return buf

def mill_shot(rng):
    buf = np.zeros(n_of(.22))
    put(buf, drum(rng, 240, 90, 38, .5, .3), 0, 1)
    put(buf, hiss(rng, .06, 1200, 6500, 80), 0, .8)
    put(buf, tone(740, .12, 40), 0, .2)
    return buf

def mill_steam(rng):
    buf = np.zeros(n_of(1.4))
    t = times(1.3)
    put(buf, filt(rng.normal(size=len(t)), 'highpass', 2600) * np.minimum(1, t / .05) * np.exp(-2.6 * t), 0, 1)
    put(buf, sweep(rng, .9, 900, 160, lambda q: (1 - q) ** 2), 0, .6)
    return buf

def mill_stop(rng):
    d = .7
    t = times(d)
    ph = 2 * np.pi * np.cumsum(420 * np.exp(-4 * t) + 40) / SR
    buf = (np.sin(ph) + .4 * np.sin(2 * ph)) * (1 - t / d) ** 1.5 * .7
    for k in (.05, .12, .21, .33, .48):
        put(buf, metal(1300, .05, 60), k, .3)
    return buf

def bubble(rng, buf, at, f0, f1, d, g):
    t = times(d)
    f = f0 + (f1 - f0) * (t / d) ** 2
    put(buf, np.sin(2 * np.pi * np.cumsum(f) / SR) * np.sin(np.pi * t / d) ** .5 * np.exp(-6 * t), at, g)

def ink_drop(rng):
    buf = np.zeros(n_of(.9))
    bubble(rng, buf, 0, 190, 620, .16, 1.2)
    put(buf, drum(rng, 95, 50, 14, .3, .1), .02, .9)
    for i in range(6):
        bubble(rng, buf, .15 + rng.uniform(0, .4), rng.uniform(200, 380), rng.uniform(500, 900), .09, rng.uniform(.2, .5))
    return buf

def ink_hit(rng):
    buf = np.zeros(n_of(.4))
    put(buf, sweep(rng, .12, 3000, 600, lambda q: (1 - q)), 0, .7)
    put(buf, drum(rng, 170, 70, 24, .4, .2), .03, 1)
    bubble(rng, buf, .06, 260, 700, .1, .5)
    return buf

def ink_burst(rng):
    buf = np.zeros(n_of(.9))
    put(buf, drum(rng, 120, 45, 12, .8, .4), 0, 1.1)
    put(buf, hiss(rng, .4, 300, 2600, 11), 0, 1)
    for i in range(12):
        bubble(rng, buf, rng.uniform(.02, .5), rng.uniform(180, 420), rng.uniform(500, 1200), rng.uniform(.05, .12), rng.uniform(.2, .6))
    return buf

def ink_swap(rng):
    buf = np.zeros(n_of(.6))
    put(buf, sweep(rng, .22, 400, 1800, lambda q: q ** 1.5), 0, .8)
    put(buf, sweep(rng, .22, 1800, 300, lambda q: (1 - q) ** 1.5), .2, .8)
    bubble(rng, buf, .18, 220, 760, .15, .9)
    return buf

def rain_gather(rng):
    d = 1.6
    t = times(d)
    x = filt(rng.normal(size=len(t)), 'bandpass', [180, 900]) * (t / d) ** 1.4 * np.minimum(1, (d - t) / .15)
    for i, f in enumerate((293.7, 370, 440, 554.4)):
        put(x, tone(f, d - .3 * i - .1, 1.2, attack=.3), .3 * i, .16)
    return x

def rain_thunder(rng):
    d = 2.2
    t = times(d)
    x = filt(rng.normal(size=len(t)), 'lowpass', 160) * (np.exp(-2 * t) + .6 * np.exp(-((t - .7) / .25) ** 2)) * np.minimum(1, t / .08)
    return x * 3

def rain_rain(rng):
    d = 2.35                                                                                   # rejoué toutes les 2 s, en se recouvrant
    t = times(d)
    x = filt(rng.normal(size=len(t)), 'bandpass', [1400, 9000]) * .35 + filt(rng.normal(size=len(t)), 'bandpass', [300, 1200]) * .25
    for i in range(60):
        f = rng.uniform(900, 2600)
        put(x, tone(f, .05, 70), rng.uniform(0, d - .1), rng.uniform(.03, .16))
    return x * np.minimum(1, np.minimum(t / .35, (d - t) / .35)) ** .7

def rain_harp(rng):
    buf = np.zeros(n_of(1.9))
    for i, f in enumerate((587.3, 740, 1174.7)):
        put(buf, tone(f, 1.4, 3.6, ((1, 1), (2, .5), (3, .22), (4, .1)), .003), .19 * i, .5)
    return buf

def chord(notes, d, step, decay=3.):
    buf = np.zeros(n_of(d))
    for i, f in enumerate(notes):
        put(buf, tone(f, d - step * i - .02, decay, ((1, 1), (1.5, .3), (2.01, .4), (4.02, .12)), .02), step * i, .5)
    return buf

def gate_first(rng):
    return chord((392, 587.3), 1.2, .09)                                                       # la question : quinte ouverte

def gate_second(rng):
    return chord((494, 740, 987.8), 1.4, .08)                                                  # la réponse

def gate_pass(rng):
    buf = np.zeros(n_of(.55))
    put(buf, sweep(rng, .28, 500, 3400, lambda q: q ** 2), 0, .9)
    put(buf, tone(1174.7, .3, 14), .24, .4)
    put(buf, drum(rng, 130, 60, 20, .2, .1), .25, .6)
    return buf

def gate_close(rng):
    buf = chord((740, 494, 392), .9, .09, 5)
    put(buf, sweep(rng, .5, 2400, 200, lambda q: (1 - q) ** 1.5), .05, .4)
    return buf

SOUNDS = dict(rune_mill=(mill_spin, mill_shot, mill_steam, mill_stop), ink_doubles=(ink_drop, ink_hit, ink_burst, ink_swap),
    clear_rain=(rain_gather, rain_thunder, rain_rain, rain_harp), twin_gates=(gate_first, gate_second, gate_pass, gate_close))

def save(sounds, seed, dry=()):
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(OUT, '..')
    for i, (spell, makers) in enumerate(sounds.items()):
        for j, make in enumerate(makers):
            rng = np.random.default_rng(seed + 10 * i + j)
            x = np.pad(make(rng), (0, n_of(.02 if make in dry else .25)))
            if make not in dry:
                x = reverb(rng, np.array([x, x]), .4, .12)[0][:len(x)]
            x = edges(x, .002, .02 if make in dry else .12)
            x = x / np.abs(x).max() * .8
            name = make.__name__.split('_')[1]
            f = os.path.abspath(os.path.join(out, spell, name + '.ogg'))
            os.makedirs(os.path.dirname(f), exist_ok=True)
            with sf.SoundFile(f, 'w', SR, 1, format='OGG', subtype='VORBIS', compression_level=.5) as o:
                for k in range(0, len(x), 4096):
                    o.write(x[k:k + 4096].astype(np.float32))
            print(spell, name, '%.2f s' % (len(x) / SR), 'force %.3f' % np.sqrt((x ** 2).mean()), os.path.getsize(f) // 1024, 'Ko')

if __name__ == '__main__':
    save(SOUNDS, 4200, (rain_rain, mill_shot))
