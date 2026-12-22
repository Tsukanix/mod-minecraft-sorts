"""Musique et sons de la Cohorte de pierre, composition originale entièrement synthétisée : une marche où un cuivre s'ajoute à chaque tour.

Temps forts lus dans StoneCohortSpell (20 ticks = 1 s) :
  levée (rise)    : 0 s, la pierre grince, un tambour seul ; 2,5 s (tick 50), le sol s'ouvre ; 4,5 s (tick 90), premier pas.
  marche (march)  : 16 s à 120 à la minute (un pas toutes les 10 ticks), quatre tours de 4 s : tuba, cors, trompettes, chœur.
  charge (charge) : 0 s, cor de guerre et roulement (lances baissées) ; 0,5 s, course ; fracas vers 1,2 s ; fin à 4 s.

Lancer : python cohorte_pierre.py [dossier de sortie]   (numpy, scipy, soundfile)
"""
import os
import sys
import numpy as np
import soundfile as sf
from but_cosmique import SR, OUT, add, filt, hz, n_of
from partition import brass, choir, drum, edges, master, metal, mix, reverb, riser, save, snare, times

BEAT = .5
# Mi mineur, seconde abaissée au retour. (note, début, durée) en temps, sur deux mesures.
THEME = ((52, 0, 1.5), (55, 1.5, .5), (57, 2, 1), (59, 3, 1), (62, 4, 1.5), (60, 5.5, .5), (59, 6, .75), (53, 6.75, .25), (52, 7, 1))
ANSWER = ((64, 0, 1), (62, 1, .5), (59, 1.5, 1.5), (64, 3, .5), (67, 3.5, .5), (65, 4, 1.5), (64, 5.5, .5), (62, 6, 1), (59, 7, 1))
BASS = (28, 28, 33, 35, 31, 36, 35, 29)

def grind(rng, d, lo=120, hi=1400):
    """Pierre qui frotte : bruit haché par des à-coups irréguliers."""
    t = times(d)
    n = filt(rng.normal(size=len(t)), 'bandpass', [lo, hi])
    jolts = np.interp(t, np.arange(0, d + .06, .03), rng.random(len(np.arange(0, d + .06, .03))) ** 3)
    return edges(n * jolts * 2.2, .05, .2)

def boot(rng, d=.35):
    """Douze pieds de pierre d'un seul coup."""
    x = .9 * drum(rng, 50, 45, 11, .9, d)
    t = times(d)
    return x + edges(filt(rng.normal(size=len(t)), 'bandpass', [500, 3800]) * np.exp(-26 * t) * .8, .001, .05)

def crack(rng, d=.6):
    t = times(d)
    n = rng.normal(size=len(t))
    x = filt(n, 'bandpass', [300, 6000]) * np.exp(-14 * t)
    for _ in range(9):                                                     # éclats qui retombent
        i = n_of(rng.uniform(.03, d * .7))
        k = n_of(.03)
        x[i:i + k] += (filt(rng.normal(size=k), 'bandpass', [900, 5000]) * np.exp(-np.arange(k) / k * 5) * rng.uniform(.3, .9))[:len(x) - i]
    return edges(x, .001, .1)

def rise():
    rng = np.random.default_rng(2801)
    buf = np.zeros((2, n_of(5.2)))
    add(buf, grind(rng, 2.5) * np.linspace(.3, 1, n_of(2.5)), 0, .55, -.3)
    add(buf, grind(rng, 2.0, 90, 900) * np.linspace(1, .5, n_of(2.0)), 2.5, .9, .3)
    for at, g in ((0, .55), (1, .65), (2, .75)):
        add(buf, drum(rng, 46, 60, 4.5, .6, 1.1), at, g)
    add(buf, riser(rng, 2.5, 90, 1500), 0, .5)
    add(buf, drum(rng, 34, 110, 2.6, 1, 1.8), 2.5, 1.1)
    for i in range(3):
        add(buf, crack(rng), 2.5 + .18 * i, .5 - .1 * i, (-.6, .6, 0)[i])
    for i in range(4):                                                     # la cadence s'installe
        add(buf, boot(rng), 2.5 + BEAT * i, .35 + .12 * i)
    add(buf, brass(28, 2.0, .5, .5, .15), 2.5, .32)
    for i in range(6):
        add(buf, snare(rng, .12), 4.0 + i * BEAT / 6, .10 + .035 * i, .3)
    buf = reverb(rng, buf, 2.4, .3)
    x = master(buf, .62)
    x[:, -n_of(.7):] *= np.linspace(1, 0, n_of(.7)) ** 1.5
    return x

def march():
    rng = np.random.default_rng(2802)
    buf = np.zeros((2, n_of(17.6)))
    for turn in range(4):
        base = turn * 4.0
        for b in range(8):
            at = base + b * BEAT
            add(buf, boot(rng), at, .78, (-.25, .25)[b % 2])
            if b % 4 == 0:
                add(buf, drum(rng, 42, 80, 4.5, .7, 1.1), at, .75)
            for k, g in ((.5, .16), (.75, .22)) if b % 2 else ((.5, .14),):
                add(buf, snare(rng, .14), at + BEAT * k, g * (1 + .25 * turn), .35)
            add(buf, brass(BASS[b], BEAT * .92, .75, .03), at, .40, -.15)
        if turn >= 1:
            for m, s, d in THEME:
                for v, g in ((m, .24), (m - 12, .16)):
                    add(buf, brass(v, d * BEAT * .96, .8), base + s * BEAT, g, -.4)
        if turn >= 2:
            for m, s, d in (ANSWER if turn == 3 else THEME):
                add(buf, brass(m if turn == 3 else m + 7, d * BEAT * .94, 1.25, .03), base + s * BEAT, .19, .45)
        if turn == 3:
            for i, ch in enumerate(((52, 59, 64), (50, 57, 62), (48, 55, 64), (47, 53, 59))):
                for m in ch:
                    mix(buf, choir(rng, m, 1.02, 'o', 'a', .08, .1, 3), base + i * 1.0, .20)
            for b in (0, 4):
                add(buf, metal(330, 1.6, 3), base + b * BEAT, .10, .5)
    add(buf, riser(rng, 1.8, 200, 5000), 14.2, .45)
    buf = reverb(rng, buf, 1.9, .26)
    x = master(buf, .58)
    x[:, -n_of(1.5):] *= np.linspace(1, 0, n_of(1.5)) ** 1.5
    return x

def horn(d):
    """Cor de guerre : deux notes jointes, rauques."""
    x = np.zeros(n_of(d))
    for m, at, l in ((45, 0, .22), (52, .2, d - .2)):
        v = brass(m, l, 1.5, .04, .15) + .5 * brass(m + .1, l, 1.2, .05, .15) + .3 * brass(m - 12, l, 1, .05, .15)
        i = n_of(at)
        x[i:i + len(v)] += v[:len(x) - i]
    return np.tanh(x * .8)

def charge():
    rng = np.random.default_rng(2803)
    buf = np.zeros((2, n_of(4.3)))
    add(buf, horn(1.7), 0, .75, -.1)
    for i in range(10):
        add(buf, snare(rng, .1), i * .05, .10 + .025 * i, .3 * (-1) ** i)
    add(buf, riser(rng, 1.2, 200, 6000), 0, .7)
    for i in range(12):                                                    # douze foulées, de plus en plus fortes
        add(buf, boot(rng, .25), .5 + i * .125, .45 + .035 * i, .4 * (-1) ** i)
    for s, m, d in ((.5, 52, .5), (1.0, 55, .25), (1.25, 57, .25), (1.5, 59, .5)):
        for v, g in ((m, .26), (m + 7, .18), (m + 12, .16)):
            add(buf, brass(v, d * .95, 1.4, .02), s, g, (v - 58) / 14)
    for i, at in enumerate((1.15, 1.3, 1.45, 1.65, 2.0)):                  # le fracas, en vague
        add(buf, crack(rng), at, .5, .7 * (-1) ** i)
        add(buf, drum(rng, 44 - 2 * i, 90, 5, 1, .8), at, .5 + .1 * i)
    for m in (28, 40, 52, 59, 64):
        add(buf, brass(m, 1.5, .9, .02, .9) * np.exp(-1.2 * times(1.5)), 2.0, .30, (m - 46) / 26)
    add(buf, grind(rng, 1.5, 200, 2500) * np.linspace(1, 0, n_of(1.5)) ** 2, 2.1, .7)
    buf = reverb(rng, buf, 2.8, .32)
    x = master(buf, .60)
    x[:, -n_of(1.3):] *= np.linspace(1, 0, n_of(1.3)) ** 1.4
    return x

def sample(name, x, out):
    """Son placé dans l'espace : mono."""
    x = x / np.abs(x).max() * .8
    f = os.path.abspath(os.path.join(out, '..', 'stone_cohort', name + '.ogg'))
    os.makedirs(os.path.dirname(f), exist_ok=True)
    with sf.SoundFile(f, 'w', SR, 1, format='OGG', subtype='VORBIS', compression_level=.5) as o:
        for i in range(0, len(x), 4096):
            o.write(x[i:i + 4096].astype(np.float32))
    print(name, '%.2f s' % (len(x) / SR), os.path.getsize(f) // 1024, 'Ko')

def room(rng, x, d, wet):
    y = np.pad(x, (0, n_of(d)))
    return edges(reverb(rng, np.array([y, y]), d, wet)[0], .001, .15)

if __name__ == '__main__':
    out = sys.argv[1] if len(sys.argv) > 1 else OUT
    save('stone_cohort_rise', rise(), out)
    save('stone_cohort_march', march(), out)
    save('stone_cohort_charge', charge(), out)
    rng = np.random.default_rng(2804)
    sample('step', room(rng, boot(rng), .5, .25), out)
    sample('shield', room(rng, .7 * crack(rng, .3) + .5 * metal(620, .3, 16), .5, .25), out)
    sample('break', room(rng, crack(rng, .7) + .5 * np.pad(grind(rng, .5, 200, 3000), (0, n_of(.7) - n_of(.5))), .5, .2), out)
