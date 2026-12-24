"""Musique et sons de la Baleine céleste, composition originale entièrement synthétisée : un chant de deux notes, des tambours d'eau, une mesure à trois temps.

Temps forts lus dans SkyWhaleSpell (20 ticks = 1 s) :
  montée (rise)    : 0 s, le chant du lanceur ; 1,2 s, la réponse sous l'eau ; 3 s (tick 60), la baleine jaillit ; 5 s, elle plane.
  nage (swim)      : 8 s, quatre mesures à trois temps de 2 s ; bouclée si besoin.
  plongeon (plunge): 0 s, tout se tait sauf une basse ; 1,5 s (30 ticks), le choc ; la vague, puis la pluie jusqu'à 5 s.

Lancer : python baleine_celeste.py [dossier de sortie]   (numpy, scipy, soundfile)
"""
import os
import sys
import numpy as np
import soundfile as sf
from but_cosmique import SR, OUT, add, filt, hz, n_of
from partition import choir, drum, edges, master, metal, mix, reverb, riser, save, times
from aube_premiere import strings

BEAT = 2 / 3

def song(rng, notes, breath=.05):
    """Le chant : une voix grave qui glisse d'une note à l'autre ; {@code notes} : (hauteur, durée)."""
    d = sum(n[1] for n in notes)
    t = times(d)
    pitch, at = np.full(len(t), float(notes[0][0])), 0
    for (a, da), (b, _) in zip(notes, notes[1:]):
        at += da
        k = 1 / (1 + np.exp(-(t - at) / .055))
        pitch += (b - a) * k
    pitch += .22 * np.sin(2 * np.pi * 4.3 * t) * np.clip(t / .8, 0, 1) - 1.2 * np.exp(-t / .07)
    ph = 2 * np.pi * np.cumsum(hz(pitch)) / SR
    x = sum(np.sin(k * ph) * g for k, g in ((1, 1), (2, .62), (3, .34), (4, .20), (5, .10), (6, .07), (8, .03)))
    x += .3 * np.sin(ph * .5)
    x += breath * filt(rng.normal(size=len(t)), 'bandpass', [300, 1500])
    return edges(x * (.72 + .28 * np.sin(np.pi * np.clip(t / d, 0, 1))), .16, min(.5, d * .3))

def water_drum(rng, m, d=.7):
    """Tambour d'eau : une peau molle dont la note remonte, et une goutte."""
    t = times(d)
    f = hz(m) * (1 + .55 * np.exp(-t * 26) + .10 * np.clip(t / d, 0, 1))
    x = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t * 7)
    x += .35 * filt(rng.normal(size=len(t)), 'bandpass', [500, 2400]) * np.exp(-t * 34)
    return edges(x, .002, .05)

def drop(rng, m):
    t = times(.22)
    return edges(np.sin(2 * np.pi * np.cumsum(hz(m) * (1 + .5 * t / .22)) / SR) * np.exp(-t * 20), .002, .02)

def rain(rng, d, low=900, high=7000):
    t = times(d)
    x = filt(rng.normal(size=len(t)), 'bandpass', [low, high]) * .5
    for _ in range(int(d * 26)):
        y, i = drop(rng, rng.uniform(80, 98)), n_of(rng.uniform(0, max(.01, d - .3)))
        x[i:i + len(y)] += y * rng.uniform(.02, .10)
    return x

def splash(rng, d=2.0):
    t = times(d)
    x = filt(rng.normal(size=len(t)), 'bandpass', [140, 5200]) * np.exp(-t * 2.4) * np.clip(t / .03, 0, 1)
    return x + .8 * filt(rng.normal(size=len(t)), 'lowpass', 220) * np.exp(-t * 3)

def rise():
    rng = np.random.default_rng(2701)
    buf = np.zeros((2, n_of(6.0)))
    t = times(3.4)
    deep = np.sin(2 * np.pi * hz(26) * t) + .5 * np.sin(2 * np.pi * hz(38) * t + .4 * np.sin(2 * np.pi * .7 * t))
    add(buf, edges(deep, .9, .4), 0, .34)
    add(buf, song(rng, ((50, .55), (57, .75))), 0, .22, -.3)
    add(buf, song(rng, ((38, .75), (45, 1.15))), 1.2, .42, .25)                     # la réponse, une octave plus bas
    for i, at in enumerate((0, .67, 1.33, 1.67, 2.0, 2.33, 2.5, 2.67, 2.83)):       # les tambours se resserrent
        add(buf, water_drum(rng, 40 + (i % 3) * 3), at, .20 + .035 * i, .5 * (-1) ** i)
    add(buf, riser(rng, 1.4, 200, 3500), 1.6, .30)
    add(buf, splash(rng, 2.4), 3.0, .52)
    add(buf, drum(rng, 32, 62, 2.4, .3, 2.2), 3.0, .85)
    for m, g in ((38, .26), (50, .22), (57, .20), (62, .18), (65, .16)):
        mix(buf, choir(rng, m, 2.3, 'o', 'a', .10, .5, 4), 3.0, g)
        mix(buf, strings(rng, m + (12 if m < 45 else 0), 2.3, .08, .5, 1.1, 4), 3.0, g * .7)
    add(buf, song(rng, ((50, .7), (57, 1.3))), 3.05, .34)
    buf = reverb(rng, buf, 3.2, .36)
    x = master(buf, .66)
    x[:, -n_of(.95):] *= np.linspace(1, 0, n_of(.95)) ** 1.3
    return x

def swim():
    rng = np.random.default_rng(2702)
    buf = np.zeros((2, n_of(9.4)))
    chords = ((38, 53, 57, 62), (34, 53, 58, 62), (31, 50, 58, 62), (33, 52, 57, 61))   # ré mineur, si bémol, sol mineur, la
    tune = (((69, 0, 2), (67, 2, .5), (65, 2.5, .5)), ((70, 0, 2), (69, 2, 1)), ((74, 0, 1.5), (72, 1.5, .5), (70, 2, 1)), ((69, 0, 1), (73, 1, 1), (76, 2, 1)))
    for bar in range(4):
        at = bar * 2.0
        ch = chords[bar]
        for m in ch:
            mix(buf, strings(rng, m, 2.2, .15, .35, .9, 4), at, .24 if m < 45 else .13)
            if m > 45:
                mix(buf, choir(rng, m, 2.15, 'u', 'o', .2, .35, 3), at, .10)
        add(buf, drum(rng, 36, 54, 3.2, .25, 1.1), at, .50)
        for b in (1, 2):
            add(buf, water_drum(rng, 45 + 2 * b), at + b * BEAT, .30, .35 * (-1) ** b)
        add(buf, water_drum(rng, 52), at + 2.5 * BEAT, .16, -.5)
        for k in range(6):                                                          # gouttes : l'accord en croches
            add(buf, drop(rng, ch[1 + k % 3] + 24), at + k * BEAT / 2, .12, .7 * np.sin(1.3 * k + bar))
            add(buf, metal(hz(ch[1 + (k + bar) % 3] + 12), .8, 6), at + k * BEAT / 2, .045, -.6 * np.sin(k))
        for m, s, d in tune[bar]:
            mix(buf, strings(rng, m, d * BEAT + .16, .08, .2, 1.2, 5), at + s * BEAT, .30)
            mix(buf, strings(rng, m - 12, d * BEAT + .16, .08, .2, 1.0, 3), at + s * BEAT, .16)
    add(buf, song(rng, ((50, .7), (57, 1.2))), 0, .15, .5)
    add(buf, song(rng, ((55, .7), (50, 1.2))), 4.0, .15, -.5)
    buf = reverb(rng, buf, 2.6, .30)
    x = master(buf, .58)
    x[:, -n_of(1.35):] *= np.linspace(1, 0, n_of(1.35)) ** 1.4
    return x

def plunge():
    rng = np.random.default_rng(2703)
    buf = np.zeros((2, n_of(6.0)))
    t = times(1.5)
    f = hz(38) * (1 - .30 * (t / 1.5) ** 2)                                           # la basse descend, seule
    add(buf, edges((np.sin(2 * np.pi * np.cumsum(f) / SR) + .4 * np.sin(4 * np.pi * np.cumsum(f) / SR)) * (.45 + .55 * t / 1.5), .05, .02), 0, .30)
    wind = filt(rng.normal(size=n_of(.75)), 'bandpass', [250, 2200])
    add(buf, wind * np.linspace(0, 1, len(wind)) ** 2.5, .73, .32)
    t = times(2.6)
    boom = np.sin(2 * np.pi * np.cumsum(30 + 62 * np.exp(-t * 9)) / SR) * np.exp(-t * 1.9)
    add(buf, boom, 1.5, 1.05)
    add(buf, drum(rng, 30, 60, 1.8, .4, 2.6), 1.5, .8)
    add(buf, splash(rng, 2.8), 1.5, .70)
    for m, g in ((26, .30), (38, .30), (50, .24), (57, .20), (62, .20), (69, .16)):
        mix(buf, choir(rng, max(m, 38), 2.4, 'a', 'o', .04, 1.4, 4), 1.5, g * .8)
        mix(buf, strings(rng, m, 2.4, .03, 1.5, 1.1, 4), 1.5, g * .7)
    add(buf, splash(rng, 1.6), 2.0, .30, .5)                                          # la vague s'en va
    r_ = rain(rng, 3.4)
    add(buf, r_ * np.linspace(.2, 1, len(r_)) ** .5 * np.linspace(1, 0, len(r_)) ** 1.2, 2.4, .16)
    add(buf, song(rng, ((57, .6), (50, 1.3))), 3.3, .15, -.2)
    buf = reverb(rng, buf, 3.2, .34)
    buf[:, :n_of(1.49)] *= .8
    x = master(buf, .72)
    x[:, -n_of(1.6):] *= np.linspace(1, 0, n_of(1.6)) ** 1.3
    return x

def sample(name, x, out):
    """Son placé dans l'espace : mono."""
    x = x / np.abs(x).max() * .85
    f = os.path.abspath(os.path.join(out, '..', 'sky_whale', name + '.ogg'))
    os.makedirs(os.path.dirname(f), exist_ok=True)
    with sf.SoundFile(f, 'w', SR, 1, format='OGG', subtype='VORBIS', compression_level=.5) as o:
        for i in range(0, len(x), 4096):
            o.write(x[i:i + 4096].astype(np.float32))
    print(name, '%.2f s' % (len(x) / SR), os.path.getsize(f) // 1024, 'Ko')

def room(rng, x, d, wet):
    y = np.pad(x, (0, n_of(d)))
    return edges(reverb(rng, np.array([y, y]), d, wet)[0], .001, .3)

if __name__ == '__main__':
    out = sys.argv[1] if len(sys.argv) > 1 else OUT
    save('sky_whale_rise', rise(), out)
    save('sky_whale_swim', swim(), out)
    save('sky_whale_plunge', plunge(), out)
    rng = np.random.default_rng(2704)
    sample('song', room(rng, song(rng, ((45, .7), (52, 1.3))), 1.8, .4), out)
    sample('breach', room(rng, splash(rng, 2.2), .8, .25), out)
    t = times(2.4)
    hit = np.sin(2 * np.pi * np.cumsum(32 + 70 * np.exp(-t * 10)) / SR) * np.exp(-t * 2.2) + .55 * splash(rng, 2.4)
    sample('impact', room(rng, hit, 1.0, .25), out)
