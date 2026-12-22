"""Sons du cinquième lot, tier 3 (docs/FICHES-SORTS.md, n° 15 à 21 et 23). Tout est synthétisé par nous.

Sons placés dans l'espace : mono, courts, sans musique. Lancer : python lot5.py [dossier de sortie]   (numpy, scipy, soundfile)
"""
import numpy as np
from but_cosmique import SR, filt, n_of
from partition import drum, metal, times
from lot2 import put, sweep
from lot3 import tone
from lot4 import bubble, chord, hiss, save

def glide(d, f0, f1, power=1., parts=((1, 1), (2, .4), (3, .2))):
    """Son dont la hauteur glisse."""
    t = times(d)
    ph = 2 * np.pi * np.cumsum(f0 + (f1 - f0) * (t / d) ** power) / SR
    return sum(g * np.sin(k * ph) for k, g in parts)

def bell(root, d, decay, gain=1.):
    """Cloche : bourdon, prime, tierce mineure, quinte, nominal ; chacun bat un peu."""
    x = np.zeros(n_of(d))
    for k, g, q in ((.5, .7, .6), (1, 1, 1), (1.19, .6, 1.4), (1.5, .4, 1.8), (2, .7, 2.2), (2.74, .3, 3.2), (4.07, .2, 5)):
        for beat in (0, .7):
            put(x, tone(root * k + beat, d - .01, decay * q, ((1, 1),), .003), 0, g * gain * .5)
    return x

# ---------------------------------------------------------------- Chaînes du silence
def chains_whisper(rng):
    d = 1.5
    t = times(d)
    x = np.zeros(len(t))
    for i in range(9):                                                                          # murmures sans mots : souffles aux couleurs de voyelles
        a = rng.uniform(.12, .28)
        q = times(a)
        put(x, filt(rng.normal(size=len(q)), 'bandpass', [f := rng.uniform(500, 1500), f * 1.7]) * np.sin(np.pi * q / a) ** 2, rng.uniform(0, d - .32), rng.uniform(.4, 1))
    return x + .5 * filt(rng.normal(size=len(t)), 'lowpass', 160) * (t / d) ** 2 * np.minimum(1, (d - t) / .1)

def chains_hit(rng):
    x = np.zeros(n_of(.5))
    put(x, metal(410, .45, 11), 0, .8)
    put(x, metal(930, .2, 26), .03, .5)
    put(x, drum(rng, 150, 70, 22, .5, .2), 0, 1)
    for i in range(4):
        put(x, metal(rng.uniform(1100, 1900), .06, 60), .05 + .035 * i, .3)
    return x

def chains_lock(rng):
    x = np.zeros(n_of(.9))
    put(x, metal(620, .12, 45), 0, .7)
    put(x, metal(300, .7, 7), .11, 1)
    put(x, drum(rng, 90, 50, 14, .6, .4), .11, 1.2)
    return x

def chains_break(rng):
    x = np.zeros(n_of(1.1))
    put(x, hiss(rng, .1, 900, 7000, 30), 0, 1)
    put(x, metal(520, .5, 9), 0, .9)
    for i in range(12):
        put(x, metal(rng.uniform(700, 2400), .12, 30), .06 + .7 * rng.random() ** 1.4, rng.uniform(.15, .5))
    return x

# ---------------------------------------------------------------- Obus-faucon
def falcon_unfold(rng):
    x = np.zeros(n_of(.7))
    for i in range(7):
        put(x, metal(800 + 130 * i, .08, 48), .05 * i, .35)
    put(x, sweep(rng, .4, 500, 2400, lambda q: q ** 1.6), .05, .5)
    return x

def falcon_launch(rng):
    x = np.zeros(n_of(.9))
    put(x, drum(rng, 130, 60, 12, .7, .5), 0, 1.2)
    put(x, sweep(rng, .8, 2600, 400, lambda q: (1 - q) ** 1.6), 0, 1)
    return x

def falcon_wing(rng):
    x = np.zeros(n_of(.32))
    put(x, sweep(rng, .22, 900, 260, lambda q: np.sin(np.pi * q)), 0, 1)
    put(x, metal(540, .1, 40), .02, .3)
    return x

def falcon_whistle(rng):
    d = 1.3                                                                                     # le piqué
    t = times(d)
    x = glide(d, 1500, 480, .8, ((1, 1), (2, .15))) * (.3 + .7 * t / d) * np.minimum(1, (d - t) / .05)
    return x * .6 + filt(rng.normal(size=len(t)), 'bandpass', [700, 3000]) * (t / d) ** 2 * .5

def falcon_cry(rng):
    d = .55
    t = times(d)
    f = 1250 + 500 * np.sin(np.pi * t / d) + 40 * np.sin(2 * np.pi * 34 * t)
    ph = 2 * np.pi * np.cumsum(f) / SR
    x = (np.sin(ph) + .6 * np.sin(2.02 * ph) + .4 * np.sin(3.05 * ph)) * np.sin(np.pi * t / d) ** .6
    return x + .3 * filt(rng.normal(size=len(t)), 'bandpass', [2000, 6000]) * np.sin(np.pi * t / d)

def falcon_blast(rng):
    x = np.zeros(n_of(1.5))
    put(x, hiss(rng, .05, 1500, 9000, 70), 0, 1.4)
    put(x, drum(rng, 110, 38, 6, .8, 1.2), 0, 1.8)
    put(x, hiss(rng, .9, 90, 900, 6), .01, 1.2)
    for i in range(6):
        put(x, metal(rng.uniform(600, 1500), .15, 22), .12 + .5 * rng.random(), .18)
    return x

# ---------------------------------------------------------------- Essaim de cuivre
def buzz(rng, d, f, n=5):
    t = times(d)
    x = np.zeros(len(t))
    for i in range(n):
        ph = 2 * np.pi * np.cumsum(f * rng.uniform(.93, 1.07) * (1 + .03 * np.sin(2 * np.pi * rng.uniform(2, 5) * t + rng.uniform(0, 6)))) / SR
        x += sum(np.sin(k * ph) / k for k in range(1, 9)) * (.6 + .4 * np.sin(2 * np.pi * rng.uniform(.8, 2.2) * t + rng.uniform(0, 6)))
    return filt(x / n, 'bandpass', [160, 3200])

def swarm_hive(rng):
    d = 1.
    t = times(d)
    x = buzz(rng, d, 190, 8) * (t / d) ** 1.3 * np.minimum(1, (d - t) / .1)
    for i in range(8):
        put(x, metal(1300 + 90 * i, .1, 40), .09 * i, .22)
    return x

def swarm_hum(rng):
    d = 1.3
    t = times(d)
    return buzz(rng, d, 205, 6) * np.minimum(1, np.minimum(t / .25, (d - t) / .3))

def swarm_go(rng):
    d = .4
    t = times(d)
    ph = 2 * np.pi * np.cumsum(230 + 260 * (t / d)) / SR
    return filt(sum(np.sin(k * ph) / k for k in range(1, 8)), 'bandpass', [200, 4000]) * np.sin(np.pi * np.minimum(1, t / d + .15)) ** .7

def swarm_sting(rng):
    x = np.zeros(n_of(.28))
    put(x, glide(.09, 3100, 1700) * np.exp(-26 * times(.09)), 0, .6)
    put(x, metal(1750, .2, 24), .01, .7)
    put(x, drum(rng, 260, 90, 40, .4, .1), 0, .7)
    return x

def swarm_block(rng):
    x = np.zeros(n_of(.5))
    put(x, metal(2050, .4, 12), 0, 1)
    put(x, hiss(rng, .05, 2000, 9000, 80), 0, .6)
    return x

def swarm_end(rng):
    d = .9
    t = times(d)
    ph = 2 * np.pi * np.cumsum(200 * np.exp(-1.8 * t) + 30) / SR
    x = filt(sum(np.sin(k * ph) / k for k in range(1, 8)), 'bandpass', [80, 2400]) * (1 - t / d) ** 1.4
    for k in (.35, .5, .62):
        put(x, metal(1500, .06, 50), k, .4)
    return x

# ---------------------------------------------------------------- Heure lente
def hour_tick(rng):
    x = np.zeros(n_of(.3))
    put(x, metal(1150, .2, 26), 0, .7)
    put(x, tone(420, .12, 40), 0, .8)
    put(x, hiss(rng, .02, 2500, 9000, 160), 0, .6)
    return x

def hour_stop(rng):
    d = 2.
    t = times(d)                                                                                # tout ralentit : la note tombe, les battements s'écartent
    x = glide(d, 520, 90, .45, ((1, 1), (1.5, .5), (2.01, .4), (3, .15))) * np.exp(-1.1 * t) * np.minimum(1, t / .02)
    k, step = 0., .06
    while k < d - .3:
        put(x, metal(1150, .15, 30), k, .6 * (1 - k / d))
        step *= 1.35
        k += step
    return x

def hour_spring(rng):
    d = 1.
    t = times(d)
    f = 150 + 720 * np.minimum(1, t / .45) ** 2 * (1 + .12 * np.sin(2 * np.pi * 26 * t) * np.exp(-3 * t))
    ph = 2 * np.pi * np.cumsum(f) / SR
    x = (np.sin(ph) + .5 * np.sin(2.4 * ph)) * np.exp(-3.4 * np.maximum(0, t - .4)) * np.minimum(1, t / .03)
    put(x, metal(1400, .4, 9), .44, .6)
    return x

# ---------------------------------------------------------------- Parure d'orage
def crackle(rng, d, rate, lo=1800):
    x = np.zeros(n_of(d))
    for _ in range(int(d * rate)):
        put(x, hiss(rng, rng.uniform(.004, .02), lo, 11000, 160), rng.uniform(0, d - .03), rng.uniform(.2, 1))
    return x

def thunder(rng, pitch=1., d=.8):
    x = np.zeros(n_of(d))
    put(x, hiss(rng, .05, 1800, 11000, 60), 0, 1.3)
    put(x, hiss(rng, d - .05, 120 * pitch, 1900 * pitch, 9), .008, 1.3)
    put(x, drum(rng, 140 * pitch, 60 * pitch, 13, .7, .5), .005, 1.2)
    return x

def regalia_dress(rng):
    d = .95
    t = times(d)
    x = crackle(rng, d, 90) * (t / d) + .5 * glide(d, 120, 480, 1.5, ((1, 1), (2, .5), (3, .4), (5, .2))) * (t / d) ** 1.5 * np.minimum(1, (d - t) / .2)
    put(x, thunder(rng, 1.3, .4), .52, .8)
    return x

def regalia_hum(rng):
    d = 1.3
    t = times(d)
    x = crackle(rng, d, 28) * .5 + .25 * (np.sin(2 * np.pi * 100 * t) + .6 * np.sin(2 * np.pi * 200 * t) + .4 * np.sin(2 * np.pi * 300 * t))
    return x * np.minimum(1, np.minimum(t / .2, (d - t) / .2))

def regalia_leap(rng):
    x = np.zeros(n_of(.6))
    put(x, thunder(rng, 1.7, .4), 0, .8)
    put(x, sweep(rng, .4, 700, 4200, lambda q: (1 - q) ** .8 * q ** .3), 0, .9)
    return x

def regalia_land(rng):
    x = thunder(rng, 1., 1.1)
    put(x, crackle(rng, .5, 80), .08, .6)
    return x

def regalia_end(rng):
    d = 1.
    t = times(d)
    return crackle(rng, d, 60) * (1 - t / d) ** 1.6 + .5 * glide(d, 380, 60, .6, ((1, 1), (2, .5), (3, .4))) * (1 - t / d) ** 1.5

# ---------------------------------------------------------------- Route des vents
def road_blow(rng):
    x = np.zeros(n_of(1.7))
    put(x, sweep(rng, 1.6, 260, 1500, lambda q: np.sin(np.pi * q) ** .8), 0, 1.2)
    put(x, sweep(rng, 1.2, 1200, 3200, lambda q: np.sin(np.pi * q) ** 1.5), .3, .4)
    return x

def road_flute(rng):
    d = .85
    t = times(d)
    env = np.minimum(1, t / .07) * np.minimum(1, (d - t) / .3)
    ph = 2 * np.pi * np.cumsum(659.3 * (1 + .006 * np.sin(2 * np.pi * 5.2 * t) * np.minimum(1, t / .3))) / SR
    x = (np.sin(ph) + .22 * np.sin(2 * ph) + .08 * np.sin(3 * ph)) * env
    return x + .22 * filt(rng.normal(size=len(t)), 'bandpass', [600, 2400]) * env

def road_cloth(rng):
    x = np.zeros(n_of(.6))
    for k, g in ((0, 1), (.13, .7), (.24, .45)):
        put(x, sweep(rng, .11, 1500, 380, lambda q: (1 - q) ** .7), k, g)
        put(x, drum(rng, 190, 80, 40, .6, .1), k, .5 * g)
    return x

def road_snap(rng):
    x = np.zeros(n_of(.8))
    put(x, hiss(rng, .07, 900, 8000, 50), 0, 1.2)
    put(x, sweep(rng, .6, 2400, 240, lambda q: (1 - q) ** 1.5), .02, 1)
    return x

# ---------------------------------------------------------------- Cloche du serment
def oath_shadow(rng):
    d = .75
    t = times(d)
    return filt(rng.normal(size=len(t)), 'lowpass', 300) * (t / d) ** 2 * 1.6 + .6 * glide(d, 420, 110, 1.4) * (t / d) ** 1.5

def oath_fall(rng):
    x = bell(98, 3.2, .95)
    put(x, drum(rng, 80, 32, 5, .7, 1.), 0, 2)
    put(x, hiss(rng, .3, 100, 1600, 14), 0, 1)
    return x

def oath_note(rng):
    x = bell(293.7, 1.3, 2.6)
    put(x, metal(1900, .05, 70), 0, .35)
    return x

def oath_chord(rng):
    x = np.zeros(n_of(3.))
    for k, f in ((0, 146.8), (.03, 220), (.06, 293.7), (.09, 370)):
        put(x, bell(f, 2.8, 1.3), k, .7)
    put(x, sweep(rng, 1.1, 300, 1700, lambda q: (1 - q)), 0, .7)
    put(x, drum(rng, 90, 40, 6, .5, .8), 0, 1.4)
    return x

# ---------------------------------------------------------------- Bosquet-cœur
def grove_seed(rng):
    x = np.zeros(n_of(1.6))
    for i, f in enumerate((1174.7, 987.8, 880, 740, 587.3)):
        put(x, tone(f, 1., 4, ((1, 1), (2, .3), (3, .1)), .01), .2 * i, .45)
    return x

def creak(rng, d, f0, f1):
    """Bois qui travaille : claquements serrés dont le rythme glisse."""
    x = np.zeros(n_of(d))
    k = 0.
    while k < d - .05:
        q = k / d
        put(x, hiss(rng, .012, 350, 2600, 200), k, rng.uniform(.5, 1) * np.sin(np.pi * q) ** .4)
        k += 1 / (f0 + (f1 - f0) * q) * rng.uniform(.85, 1.15)
    return x

def grove_grow(rng):
    x = np.zeros(n_of(1.7))
    put(x, creak(rng, 1.2, 28, 95), 0, 1.4)
    put(x, drum(rng, 80, 40, 7, .4, .8), 0, 1)
    put(x, sweep(rng, 1.2, 700, 3000, lambda q: q ** 1.4 * (1 - q) ** .3), .25, .6)
    put(x, chord((392, 494, 587.3, 784), 1.2, .07), .5, .7)
    return x

def grove_heart(rng):
    x = np.zeros(n_of(.8))
    put(x, drum(rng, 62, 30, 13, .15, .4), 0, 1)
    put(x, drum(rng, 54, 26, 13, .12, .4), .24, .7)
    return x

def grove_fruit(rng):
    x = np.zeros(n_of(1.1))
    for i, f in enumerate((1318.5, 1760)):
        put(x, metal(f, .9, 5, (1, 2.01, 3.03)), .1 * i, .5)
    return x

def grove_pick(rng):
    x = np.zeros(n_of(.8))
    bubble(rng, x, 0, 420, 1100, .09, .8)
    for i, f in enumerate((880, 1174.7, 1568)):
        put(x, tone(f, .5, 8, ((1, 1), (2, .3)), .003), .05 + .06 * i, .5)
    return x

def grove_petals(rng):
    x = np.zeros(n_of(1.8))
    put(x, sweep(rng, 1.7, 3400, 900, lambda q: np.sin(np.pi * q) ** 1.2), 0, .5)
    put(x, chord((784, 587.3, 494, 392), 1.6, .16), .05, .8)
    return x

def grove_break(rng):
    x = np.zeros(n_of(1.4))
    put(x, creak(rng, .35, 60, 20), 0, 1.3)
    put(x, hiss(rng, .1, 300, 4500, 34), .3, 1.8)
    put(x, drum(rng, 120, 42, 8, .8, .8), .31, 1.5)
    put(x, sweep(rng, .9, 3000, 700, lambda q: (1 - q)), .35, .5)
    return x

SOUNDS = dict(silence_chains=(chains_whisper, chains_hit, chains_lock, chains_break), falcon_shell=(falcon_unfold, falcon_launch, falcon_wing, falcon_whistle, falcon_cry, falcon_blast),
    copper_swarm=(swarm_hive, swarm_hum, swarm_go, swarm_sting, swarm_block, swarm_end), slow_hour=(hour_tick, hour_stop, hour_spring),
    storm_regalia=(regalia_dress, regalia_hum, regalia_leap, regalia_land, regalia_end), wind_road=(road_blow, road_flute, road_cloth, road_snap),
    oath_bell=(oath_shadow, oath_fall, oath_note, oath_chord), heartwood_grove=(grove_seed, grove_grow, grove_heart, grove_fruit, grove_pick, grove_petals, grove_break))

if __name__ == '__main__':
    save(SOUNDS, 5300, (swarm_hum, regalia_hum, falcon_wing, hour_tick))
