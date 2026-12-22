"""Musiques des trois derniers ultimes, compositions originales entièrement synthétisées (docs/FICHES-SORTS.md, n° 24 à 26).

Temps forts lus dans le code (20 ticks = 1 s) :
  zenith_column : montée 4 s (nappe qui grimpe, sans percussion), la colonne tombe à 4 s ; brasier 8 s, une frappe par seconde ; fin 2 s,
                  une seule note qui refroidit.
  horizon_cut   : dégainé 3 s (cordes pincées de plus en plus lentes, un cœur) ; coupe : 0,2 s de silence, une note claire, puis à 1 s
                  l'orchestre grave ; résonance et vent.
  sealed_court  : porte 2,5 s (orgue de verre) ; marche 13 s à quatre temps, une voix de plus toutes les 3 s, les lames tombent à 13 s ;
                  accord suspendu, puis rien.

Lancer : python derniers_ultimes.py [dossier de sortie]   (numpy, scipy, soundfile)
"""
import sys
import numpy as np
from but_cosmique import SR, OUT, add, filt, hz, n_of
from partition import brass, choir, drum, edges, master, metal, mix, reverb, riser, save, times

def tail(x, d, p=1.5):
    x[:, -n_of(d):] *= np.linspace(1, 0, n_of(d)) ** p
    return x

def glass(m, d, attack=.25, release=.4, rub=.15):
    """Orgue de verre : sinus presque purs, léger battement, un souffle de doigt mouillé."""
    t = times(d)
    f = hz(m)
    x = np.sin(2 * np.pi * f * t) + .7 * np.sin(2 * np.pi * f * 1.0035 * t + 1) + .16 * np.sin(2 * np.pi * f * 2.76 * t) + .22 * np.sin(4 * np.pi * f * t)
    n = np.random.default_rng(m).normal(size=len(t))
    return edges(x * .4 + rub * filt(n, 'bandpass', [min(f * 1.9, 9000), min(f * 2.3, 11000)]), attack, min(release, d / 2))

def pluck(m, d=1.6, bright=.5):
    """Corde pincée (Karplus-Strong) : bruit filtré qui tourne en rond."""
    n = int(SR / hz(m))
    rng = np.random.default_rng(m * 7)
    ring = filt(rng.normal(size=n + 400), 'lowpass', 2500 + 5000 * bright)[400:]
    out = np.zeros(n_of(d))
    for i in range(0, len(out), n):
        k = min(n, len(out) - i)
        out[i:i + k] = ring[:k]
        ring = .996 * (.5 + .5 * bright) * ring + .996 * (.5 - .5 * bright) * np.roll(ring, 1)
    return edges(out / (np.abs(out).max() + 1e-9), .001, .2)

# ================================================================ Colonne du zénith
def zenith_rise():
    rng = np.random.default_rng(2401)
    buf = np.zeros((2, n_of(5.0)))
    t = times(4.2)
    for i, m in enumerate((50, 57, 62, 69, 74, 81)):                      # la nappe grimpe : une voix toutes les 0,6 s
        at = i * .6
        mix(buf, choir(rng, m, 4.15 - at, 'o', 'e', .5, .15, 3) * np.linspace(.3, 1, n_of(4.15 - at)), at, .20)
    glide = np.sin(2 * np.pi * np.cumsum(880 * 2 ** (t / 4.2)) / SR) + .4 * np.sin(4 * np.pi * np.cumsum(880 * 2 ** (t / 4.2)) / SR)
    add(buf, edges(glide * np.linspace(0, 1, len(t)) ** 1.6, .4, .05), 0, .14, .2)   # la note tenue, très aiguë
    add(buf, riser(rng, 2.2, 600, 9000), 2.0, .45)
    breath = filt(rng.normal(size=n_of(1.0)), 'bandpass', [300, 1800]) * np.linspace(0, 1, n_of(1.0)) ** 2
    add(buf, edges(breath, .1, .03), 3.05, .5)
    return tail(master(reverb(rng, buf, 2.4, .32), .60), .8)

def zenith_theme():
    rng = np.random.default_rng(2402)
    buf = np.zeros((2, n_of(10.0)))
    t = times(8.2)
    rumble = filt(rng.normal(size=len(t)), 'lowpass', 180) * 2.2 + .35 * filt(rng.normal(size=len(t)), 'bandpass', [400, 2500]) * (.6 + .4 * np.sin(2 * np.pi * .5 * t))
    add(buf, edges(rumble, .02, .5), 0, .55)
    chords = ((38, 50, 57, 62, 65), (34, 50, 58, 62, 65), (36, 48, 55, 60, 64), (33, 49, 57, 61, 64))   # ré mineur, si bémol, do, la majeur
    lead = ((74, 0, 1), (77, 1, 1), (76, 2, 1.5), (74, 3.5, .5), (72, 4, 1), (76, 5, 1), (81, 6, 2))
    add(buf, drum(rng, 32, 130, 2.0, 1, 2.6), 0, 1.3)
    for i in range(5):
        add(buf, metal(hz(74 + 7 * i), 1.8, 2.5), .02 * i, .10, (i - 2) / 3)
    for b in range(9):                                                     # une frappe par seconde, calée sur les coups
        add(buf, drum(rng, 36, 100, 3, 1, 1.4), b * 1.0, 1.0)
        add(buf, metal(196, 1.0, 5), b * 1.0, .12, .4 * (-1) ** b)
        if b < 8:
            add(buf, drum(rng, 60, 60, 9, .6, .4), b + .5, .35)
            add(buf, drum(rng, 60, 60, 9, .6, .4), b + .75, .45)
    for i, ch in enumerate(chords):
        for m in ch:
            mix(buf, choir(rng, m, 2.08, 'o', 'a', .06, .12, 4), i * 2.0, .26 if m < 55 else .19)
        add(buf, brass(ch[0], 1.9, .9, .03), i * 2.0, .34)
        add(buf, brass(ch[2], 1.9, .8, .03), i * 2.0, .18, .4)
    for m, s, d in lead:
        add(buf, brass(m, d * .97, 1.3, .03), s, .22, -.3)
        mix(buf, choir(rng, m, d, 'a', 'a', .05, .1, 3), s, .16)
    return tail(master(reverb(rng, buf, 2.6, .28), .56), 1.7)

def zenith_end():
    rng = np.random.default_rng(2403)
    buf = np.zeros((2, n_of(3.6)))
    d = 3.0
    t = times(d)
    f = 1174.7 * 2 ** (-t / 14)                                           # une seule note, qui refroidit
    x = np.sin(2 * np.pi * np.cumsum(f) / SR) + .3 * np.sin(2 * np.pi * np.cumsum(2.756 * f) / SR) * np.exp(-3 * t)
    add(buf, edges(x * np.exp(-1.1 * t), .01, .5), 0, .5)
    for i in range(22):                                                    # le verre craque
        at = .1 + 2.2 * rng.random() ** 1.4
        add(buf, metal(rng.uniform(1800, 5200), .25, 22), at, .07 + .06 * rng.random(), rng.uniform(-.8, .8))
    add(buf, edges(filt(rng.normal(size=n_of(2.4)), 'bandpass', [1500, 7000]) * np.exp(-2.2 * times(2.4)), .01, .4), 0, .20)
    return tail(master(reverb(rng, buf, 3.0, .4), .56), 1.2)

# ================================================================ Tranche-horizon
def heart(rng):
    x = drum(rng, 44, 40, 12, .2, .5)
    y = np.zeros(n_of(.75))
    y[:len(x)] += x
    k = n_of(.22)
    y[k:k + len(x)] += .7 * x[:len(y) - k]
    return y

def horizon_rise():
    rng = np.random.default_rng(2501)
    buf = np.zeros((2, n_of(3.4)))
    for at, m, g in ((0, 64, .8), (.22, 71, .7), (.48, 69, .7), (.80, 66, .7), (1.20, 64, .75), (1.72, 59, .8), (2.4, 57, .85)):
        add(buf, pluck(m, 1.8, .6), at, g * .5, .15 * (-1) ** int(at * 10))
    for at in (.4, 1.1, 1.7):
        add(buf, heart(rng), at, .55)
    add(buf, edges(filt(rng.normal(size=n_of(1.2)), 'bandpass', [5000, 11000]) * np.linspace(0, 1, n_of(1.2)) ** 3, .1, .02), 1.8, .12)
    x = master(reverb(rng, buf, 1.8, .22), .60)
    cut = n_of(3.0)                                                        # plus rien : la coupe part
    x[:, cut - n_of(.12):cut] *= np.linspace(1, 0, n_of(.12))
    x[:, cut:] = 0
    return x[:, :n_of(3.05)]

def horizon_cut():
    rng = np.random.default_rng(2502)
    buf = np.zeros((2, n_of(7.5)))
    for r, g in ((1, .5), (2.0, .3), (2.99, .16)):                         # 0,2 s de silence, puis une note claire
        add(buf, metal(1318.5 * r, 3.0, 1.6, (1, 1.002, 2.01)), .2, g * .55)
    low = 1.0
    add(buf, drum(rng, 30, 140, 1.8, 1, 3.0), low, 1.4)
    for i in range(9):                                                     # tonnerre de pierre
        add(buf, drum(rng, 34 + 4 * (i % 3), 70, 5, 1, .9), low + .1 + .13 * i, .7 - .06 * i, .7 * (-1) ** i)
    for ch, at, d in (((28, 40, 47, 52, 55), low, 1.6), ((24, 36, 48, 52, 55), low + 1.5, 1.2), ((23, 35, 47, 51, 54), low + 2.6, 2.6)):
        for m in ch:
            add(buf, brass(m, d, 1.1, .03, .7), at, .30, (m - 40) / 28)
        for m in ch[2:]:
            mix(buf, choir(rng, m, d, 'o', 'o', .08, .7, 3), at, .22)
    for at, m in ((2.6, 71), (3.3, 69), (4.2, 64)):
        add(buf, pluck(m, 2.4, .6), at, .4)
    wind = filt(rng.normal(size=n_of(5.5)), 'bandpass', [260, 1300]) * np.sin(np.pi * np.linspace(0, 1, n_of(5.5))) ** 1.2
    add(buf, wind, 1.8, .42, -.2)
    return tail(master(reverb(rng, buf, 3.4, .34), .58), 2.0)

# ================================================================ Domaine du verdict
def court_rise():
    rng = np.random.default_rng(2601)
    buf = np.zeros((2, n_of(3.6)))
    for at, ch in ((0, (57, 64)), (.6, (60, 69)), (1.2, (65, 72)), (1.8, (68, 74))):
        for m in ch:
            add(buf, glass(m, 2.55 - at, .3, .1), at, .30, (m - 65) / 14)
    add(buf, riser(rng, 1.3, 200, 3000), 1.2, .35)
    add(buf, drum(rng, 30, 120, 2.2, 1, 1.1), 2.5, 1.3)                    # la porte
    add(buf, metal(98, 1.1, 3), 2.5, .45)
    return tail(master(reverb(rng, buf, 2.6, .36), .60), .9)

def court_march():
    rng = np.random.default_rng(2602)
    buf = np.zeros((2, n_of(14.6)))
    beat = 13.0 / 16                                                       # seize temps lents ; les lames tombent sur le dix-septième
    roots = (45, 41, 38, 40)
    voices = ((57, 60, 64, 68), (57, 60, 65, 69), (57, 62, 65, 69), (56, 59, 64, 68))
    theme = ((69, 0, 1.5), (72, 1.5, .5), (71, 2, 1), (68, 3, 1))
    for bar in range(4):
        base = bar * 4 * beat
        for b in range(4):
            at = base + b * beat
            add(buf, drum(rng, 40 if b % 2 == 0 else 52, 80, 5, .8, 1.0), at, .85 if b == 0 else .5)
            add(buf, filt(drum(rng, 150, 30, 26, 1.4, .25), 'highpass', 300), at + beat / 2, .22, .3)     # maillet de bois
            add(buf, brass(roots[bar], beat * .9, .6, .03), at, .36, -.1)
        for i, m in enumerate(voices[bar]):
            add(buf, glass(m, 4 * beat, .15, .3), base, .17, (i - 1.5) / 2)
        for v in range(bar + 1):                                           # une voix de plus à chaque mesure
            up = (0, -12, 7, 12)[v]
            for m, s, d in theme:
                shift = (0, -2, 1, 0)[bar]
                mix(buf, choir(rng, m + up + shift, d * beat, 'o', 'a', .08, .12, 3), base + s * beat, .20)
    add(buf, riser(rng, 1.6, 300, 8000), 11.4, .55)
    for i in range(4):
        add(buf, metal(1046 * (1 + .06 * i), .8, 5), 13.0 + .15 * i, .28, (-.6, .6, -.3, .3)[i])       # les lames
        add(buf, drum(rng, 44, 110, 5, 1, .8), 13.0 + .15 * i, .85)
    return tail(master(reverb(rng, buf, 2.6, .30), .56), .9)

def court_end():
    rng = np.random.default_rng(2603)
    buf = np.zeros((2, n_of(3.4)))
    for i, m in enumerate((45, 57, 62, 64, 71)):                           # accord suspendu : il ne se résout pas
        add(buf, glass(m, 2.4, .05, 1.6), 0, .32, (i - 2) / 3)
        mix(buf, choir(rng, m, 2.2, 'o', 'o', .08, 1.6, 3), 0, .16)
    for i in range(14):
        add(buf, metal(rng.uniform(1500, 4500), .4, 12), .05 + rng.random() * 1.1, .08, rng.uniform(-.8, .8))
    return tail(master(reverb(rng, buf, 2.6, .36), .56), 1.0)

if __name__ == '__main__':
    out = sys.argv[1] if len(sys.argv) > 1 else OUT
    for name, fn in (('zenith_column_rise', zenith_rise), ('zenith_column_theme', zenith_theme), ('zenith_column_end', zenith_end),
                     ('horizon_cut_rise', horizon_rise), ('horizon_cut_cut', horizon_cut),
                     ('sealed_court_rise', court_rise), ('sealed_court_march', court_march), ('sealed_court_end', court_end)):
        save(name, fn(), out)
