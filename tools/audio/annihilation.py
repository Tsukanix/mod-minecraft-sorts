"""Musique d'Annihilation, composition originale entièrement synthétisée : une menace qui se resserre, le silence, le choc.

Temps forts lus dans AnnihilationSpell (20 ticks = 1 s) :
  montée : 0 s, la voix rouge (grave) et la voix bleue (aiguë) tournent et se rapprochent ; 1,8 s (tick 36, FUSE_AT),
           elles se rejoignent sur la même note ; 3 s (tick 60, charge pleine), coupure nette. Tant que le joueur garde
           la charge pleine, c'est le silence.
  choc   : 0 s, le tir ; 2,05 s (tick 41 : 100 blocs à 2,5 par tick), la sphère s'effondre ; puis la retombée.

Lancer : python annihilation.py [dossier de sortie]   (numpy, scipy, soundfile)
"""
import sys
import numpy as np
from but_cosmique import SR, OUT, add, filt, hz, n_of
from partition import TICK, brass, drum, edges, master, metal, reverb, riser, save, times

FUSE, FULL, COLLAPSE = 36 * TICK, 60 * TICK, 41 * TICK
GAIN = .62

def glide(notes, harmonics, power=1.0):
    ph = 2 * np.pi * np.cumsum(hz(notes)) / SR
    return sum(np.sin(k * ph) / k ** power for k in range(1, harmonics + 1))

def pan_add(buf, x, pan):
    a = (pan + 1) * np.pi / 4
    buf[0] += x * np.cos(a) * 1.414
    buf[1] += x * np.sin(a) * 1.414

def rise():
    rng = np.random.default_rng(2101)
    buf = np.zeros((2, n_of(FULL)))
    t = times(FULL)
    p = np.clip(t / FUSE, 0, 1)
    # Deux voix : ré grave qui monte, mi bémol aigu qui descend ; elles se croisent dans l'espace, de plus en plus vite.
    orbit = np.sin(2 * np.pi * (.6 * t + 1.0 * t ** 2)) * (1 - p)
    red = 26 + 24 * p ** 2.2
    blue = 87 - 37 * p ** 2.2
    env = np.where(t < FUSE, .25 + .75 * p, 0)
    env = np.convolve(env, np.ones(441) / 441, 'same')
    pan_add(buf, np.tanh(glide(red, 14) * .8) * env * .55, orbit * .85)
    pan_add(buf, glide(blue, 5, 1.6) * (1 + .5 * np.sin(2 * np.pi * (5 * t + 5 * t ** 2))) * env * .26, -orbit * .85)
    # Le pouls qui se resserre, sans jamais ralentir : de 0,45 s à 0,05 s entre deux coups.
    at, gap = 0.0, .45
    while at < FULL - .03:
        k = at / FULL
        add(buf, drum(rng, 44 + 30 * k, 60, 9 + 14 * k, .5, .5), at, .45 + .35 * k, .3 * (-1) ** int(at * 10))
        at, gap = at + gap, max(.05, gap * .87)
    # Fusion : verre et cuivre, puis une grappe serrée (demi-tons) qui se contracte vers une seule note.
    add(buf, metal(hz(62), 1.2, 3.2), FUSE, .30)
    add(buf, drum(rng, 40, 110, 5, .7), FUSE, .8)
    u = times(FULL - FUSE)
    q = u / u[-1]
    grow = (.35 + .65 * q ** 1.4) * np.minimum(1, u / .02)
    for i, off in enumerate((-6, -3.5, -1, 1, 3.5, 6)):
        x = glide(50 + 12 * q ** 1.6 + off * (1 - q), 12, .9)
        add(buf, filt(x, 'lowpass', 3500) * grow, FUSE, .15, (i - 2.5) / 3.2)
    add(buf, riser(rng, FULL), 0, .7, -.4)
    add(buf, riser(rng, FULL - FUSE, 800, 9000), FUSE, .7, .4)
    buf = reverb(rng, buf, .8, .22)
    # Coupure nette à la charge pleine (12 ms), puis un peu de vrai silence.
    buf[:, -n_of(.012):] *= np.linspace(1, 0, n_of(.012))
    return np.pad(master(buf, GAIN), ((0, 0), (0, n_of(.25))))

def shock():
    rng = np.random.default_rng(2102)
    total = 8.0
    buf = np.zeros((2, n_of(total)))
    # Le choc : sous-grave qui s'enfonce, mur de cuivres (ré et mi bémol frottés), éclat de verre, souffle.
    t = times(3.2)
    sub = np.sin(2 * np.pi * (31 * t + 95 / 5 * (1 - np.exp(-5 * t)))) * np.exp(-1.3 * t)
    add(buf, edges(np.tanh(2.2 * sub), .001, .2), 0, .72)
    n = rng.normal(size=len(t))
    add(buf, edges(filt(n, 'lowpass', 1200) * np.exp(-3.0 * t) * 1.6 + filt(n, 'highpass', 2500) * np.exp(-9 * t) * .5, .001, .2), 0, .85)
    for m, p in ((26, 0), (33, -.4), (38, .4), (39, -.7), (45, .7), (50, 0), (51, .5)):
        add(buf, brass(m, 2.0, 1.5, .008, 1.2) * np.exp(-1.0 * times(2.0)), 0, .50, p)
    for f, p in ((293.7, -.6), (311.1, .6), (1108.7, .2)):
        add(buf, metal(f, 3, 1.8), 0, .24, p)
    # La course : roulement qui s'éloigne, aspiré vers l'effondrement.
    d = times(COLLAPSE)
    rumble = filt(rng.normal(size=len(d)), 'lowpass', 180) * (2.0 + .8 * np.sin(2 * np.pi * (6 * d + 2 * d ** 2)))
    add(buf, edges(rumble, .3, .03), 0, .6)
    add(buf, edges(riser(rng, .9, 200, 2500), .01, .01), COLLAPSE - .9, .9)
    # L'effondrement, plus sourd que le choc.
    add(buf, drum(rng, 34, 80, 2.2, .9, 2.2), COLLAPSE, 1.05)
    add(buf, metal(hz(38), 4, .9), COLLAPSE, .22, -.2)
    for m, p in ((26, 0), (32, -.5), (38, .5)):
        add(buf, brass(m, 2.4, .8, .02, 1.8), COLLAPSE, .34, p)
    # La retombée : bourdon de ré, et quatre éclats de verre qui descendent en s'espaçant.
    d = times(total - COLLAPSE)
    drone = (np.sin(2 * np.pi * hz(38) * d) + .6 * np.sin(2 * np.pi * hz(38.09) * d) + .5 * np.sin(2 * np.pi * hz(45) * d)) * np.exp(-.62 * d)
    add(buf, edges(drone, .3, 1.5), COLLAPSE, .22)
    for at, m, g, p in ((2.9, 81, .13, -.5), (3.5, 75, .11, .5), (4.3, 74, .09, -.3), (5.4, 62, .10, .2)):
        add(buf, metal(hz(m), 2.4, 1.9), at, g, p)
    buf = reverb(rng, buf, 3.0, .34)
    x = master(buf, GAIN)
    x[:, -n_of(1.5):] *= np.linspace(1, 0, n_of(1.5)) ** 1.5
    return x

if __name__ == '__main__':
    out = sys.argv[1] if len(sys.argv) > 1 else OUT
    save('annihilation_rise', rise(), out)
    save('annihilation_shock', shock(), out)
