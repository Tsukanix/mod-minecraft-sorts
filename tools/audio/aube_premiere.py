"""Musique et sons de l'Aube première, composition originale entièrement synthétisée : quintes à vide dans la nuit, puis un thème large en sol majeur.

Temps forts lus dans FirstDawnSpell (20 ticks = 1 s) :
  prière (rise)  : 0 s, le vent, un premier oiseau ; les quintes montent ; 4 s (tick 80), le soleil paraît.
  thème (theme)  : 10 s, une phrase de 5 s (six temps à 72 à la minute) jouée deux fois, la seconde plus pleine.
  retombée (end) : 0 s (tick 280), une corde seule, les oiseaux reviennent ; éteint à 4 s.

Lancer : python aube_premiere.py [dossier de sortie]   (numpy, scipy, soundfile)
"""
import os
import sys
import numpy as np
import soundfile as sf
from but_cosmique import SR, OUT, add, filt, hz, n_of
from partition import choir, drum, edges, master, metal, mix, reverb, riser, save, times

BEAT = 5 / 6
MELODY = (((71, 0, 1), (74, 1, 1), (79, 2, 1.75), (78, 3.75, .25), (76, 4, .75), (74, 4.75, 1.25)),
    ((71, 0, 1), (74, 1, 1), (81, 2, 1.75), (79, 3.75, .25), (78, 4, .75), (79, 4.75, 1.25)))
CHORDS = (((43, 50, 59, 62), (40, 52, 55, 60), (36, 52, 55, 64)), ((43, 50, 59, 67), (48, 52, 60, 67), (38, 50, 57, 66)))

def strings(rng, m, d, attack=.3, release=.5, bright=1., players=5):
    """Pupitre de cordes : plusieurs archets un peu désaccordés, vibrato lent."""
    t = times(d)
    out = np.zeros((2, len(t)))
    for _ in range(players):
        vib = .10 * np.sin(2 * np.pi * rng.uniform(4.6, 5.8) * t + rng.uniform(0, 6)) * np.clip(t / .8, 0, 1)
        ph = 2 * np.pi * np.cumsum(hz(m + rng.normal(0, .06) + vib)) / SR
        x = np.zeros_like(t)
        for k in range(1, min(22, int(7000 / hz(m))) + 1):
            x += np.sin(k * ph + rng.uniform(0, 6.28)) / k ** (1.35 / bright)
        add(out, x, 0, .45, rng.uniform(-.7, .7))
    return out * edges(np.ones(len(t)), min(attack, d / 2), min(release, d / 2))

def bird(rng, kind=0):
    """Un chant court : des sifflements qui glissent. Trois phrases à nous."""
    motif = (((3100, 3900, .09), (3900, 3300, .12), (3500, 4300, .07), (4300, 3700, .16)), ((4200, 4700, .05), (4200, 4700, .05), (4200, 4700, .05), (3600, 2900, .22)),
        ((2700, 3400, .16), (3600, 3500, .10), (2900, 3800, .20)))[kind % 3]
    parts = []
    for a, b, d in motif:
        t = times(d)
        f = a + (b - a) * (t / d) ** .7
        ph = 2 * np.pi * np.cumsum(f * (1 + .012 * np.sin(2 * np.pi * 38 * t))) / SR
        parts += [edges((np.sin(ph) + .18 * np.sin(2 * ph)) * np.sin(np.pi * np.clip(t / d, 0, 1)) ** .7, .004, .01), np.zeros(n_of(rng.uniform(.02, .06)))]
    return np.concatenate(parts)

def bell(m, d=2.6):
    return metal(hz(m), d, 1.5, (1, 2.0, 2.4, 3.0, 4.2, 5.4)) * .8 + .4 * metal(hz(m - 12), d, 1.1, (1, 2.0, 3.0))

def rise():
    rng = np.random.default_rng(3001)
    buf = np.zeros((2, n_of(5.2)))
    t = times(4.6)
    wind = filt(rng.normal(size=len(t)), 'bandpass', [220, 1100]) * (.5 + .5 * np.sin(2 * np.pi * .23 * t - 1)) + .35 * filt(rng.normal(size=len(t)), 'bandpass', [1500, 4200]) * (.5 + .5 * np.sin(2 * np.pi * .31 * t))
    add(buf, edges(wind, .8, .8), 0, .55, -.2)
    for m, at, g in ((31, .2, .5), (43, .6, .42), (50, 1.4, .36), (55, 2.2, .30), (62, 2.9, .26)):
        x = strings(rng, m, 4.3 - at, 1.2, .3, .8)
        mix(buf, x * np.clip(times(4.3 - at) / 3, .15, 1), at, g)
    for at, k, g, p in ((.9, 0, .20, .5), (2.3, 1, .16, -.6), (3.3, 0, .2, .3)):
        add(buf, bird(rng, k), at, g, p)
    add(buf, riser(rng, 1.6, 500, 5000), 2.4, .28)
    buf = reverb(rng, buf, 3.0, .38)
    x = master(buf, .62)
    x[:, -n_of(1.1):] *= np.linspace(1, 0, n_of(1.1)) ** 1.5
    return x

def theme():
    rng = np.random.default_rng(3002)
    buf = np.zeros((2, n_of(12.2)))
    add(buf, drum(rng, 40, 60, 2.6, .3, 1.8), 0, .7)
    add(buf, bell(67), 0, .28, .2)
    for i in range(7):                                                     # la lumière qui se répand
        add(buf, metal(hz((67, 71, 74, 79, 83, 86, 91)[i]), 1.4, 3), .06 * i, .07, (i - 3) / 4)
    for turn in range(2):
        base = turn * 5.0
        for i, ch in enumerate(CHORDS[turn]):
            for m in ch:
                mix(buf, strings(rng, m, BEAT * 2 + .25, .25, .4, .85, 4), base + i * 2 * BEAT, .24 if m < 48 else .17)
            if turn:
                for m in ch[1:]:
                    mix(buf, choir(rng, m + (12 if m < 55 else 0), BEAT * 2 + .15, 'o', 'a', .2, .3, 3), base + i * 2 * BEAT, .15)
                add(buf, drum(rng, 44, 50, 4, .3, 1.0), base + i * 2 * BEAT, .32)
        for m, s, d in MELODY[turn]:
            at = base + s * BEAT
            mix(buf, strings(rng, m, d * BEAT + .18, .12, .22, 1.15, 5), at, .34)
            if turn:
                mix(buf, strings(rng, m - 12, d * BEAT + .18, .12, .22, 1.0, 4), at, .24)
            add(buf, metal(hz(m + 12), 1.2, 4), at, .05, .4)
        for k in range(12):                                                # harpe : l'accord qui s'égrène
            ch = CHORDS[turn][k // 4]
            m = ch[1 + k % 3] + 12
            t = times(.9)
            add(buf, edges((np.sin(2 * np.pi * hz(m) * t) + .4 * np.sin(4 * np.pi * hz(m) * t)) * np.exp(-4.5 * t), .003, .1), base + k * BEAT / 2, .12, .6 * np.sin(k))
    add(buf, bell(62), 5.0, .22, -.3)
    for at, k, p in ((1.6, 2, .7), (4.3, 0, -.7), (7.1, 1, .5), (9.2, 2, -.4)):
        add(buf, bird(rng, k), at, .09, p)
    buf = reverb(rng, buf, 3.0, .34)
    x = master(buf, .56)
    x[:, -n_of(2.1):] *= np.linspace(1, 0, n_of(2.1)) ** 1.5
    return x

def end():
    rng = np.random.default_rng(3003)
    buf = np.zeros((2, n_of(4.6)))
    for m, s, d in ((79, 0, 1.0), (78, 1.0, .5), (74, 1.5, 1.9)):
        mix(buf, strings(rng, m, d + .15, .15, .5, .9, 2), s, .42)
    for m in (43, 50):
        mix(buf, strings(rng, m, 3.2, .2, 2.4, .7, 3), 0, .22)
    for at, k, p in ((.8, 0, .6), (1.7, 1, -.6), (2.4, 2, .2), (3.0, 0, -.3)):
        add(buf, bird(rng, k), at, .17, p)
    add(buf, bell(67), 1.5, .12)
    buf = reverb(rng, buf, 3.2, .4)
    x = master(buf, .60)
    x[:, -n_of(1.6):] *= np.linspace(1, 0, n_of(1.6)) ** 1.4
    return x

def sample(name, x, out):
    """Son placé dans l'espace : mono."""
    x = x / np.abs(x).max() * .8
    f = os.path.abspath(os.path.join(out, '..', 'first_dawn', name + '.ogg'))
    os.makedirs(os.path.dirname(f), exist_ok=True)
    with sf.SoundFile(f, 'w', SR, 1, format='OGG', subtype='VORBIS', compression_level=.5) as o:
        for i in range(0, len(x), 4096):
            o.write(x[i:i + 4096].astype(np.float32))
    print(name, '%.2f s' % (len(x) / SR), os.path.getsize(f) // 1024, 'Ko')

def room(rng, x, d, wet):
    y = np.pad(x, (0, n_of(d)))
    return edges(reverb(rng, np.array([y, y]), d, wet)[0], .001, .2)

if __name__ == '__main__':
    out = sys.argv[1] if len(sys.argv) > 1 else OUT
    save('first_dawn_rise', rise(), out)
    save('first_dawn_theme', theme(), out)
    save('first_dawn_end', end(), out)
    rng = np.random.default_rng(3004)
    sample('bird', room(rng, bird(rng, 0), .8, .3), out)
    sample('bell', room(rng, bell(67), 1.2, .3), out)
