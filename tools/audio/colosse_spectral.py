"""Musique du Colosse spectral, composition originale entièrement synthétisée : marche guerrière en ré mineur.

120 BPM : un temps = 10 ticks, une mesure = 40 ticks = 2 s. Temps forts lus dans SpectralColossusSpell :
  apparition : 3 mesures (120 ticks). Coups à 0, 5, 10, 15 et 20 ticks : jambes, buste, bras, tête, épée. Puis la marche.
  combat     : 12 mesures (480 ticks), donc de 6 s à 30 s, la durée du sort (DURATION = 600). Les 60 derniers ticks
               montent, comme l'avertissement du sort (« il reste 3 s »). La boucle repart juste si on allonge le sort.
  fin        : le coup final tombe quand le géant se dissout, puis le chœur s'élève et s'éteint.
Apparition et combat ont une queue de 1,6 s qui passe sous la piste suivante (voir partition.py).

Lancer : python colosse_spectral.py [dossier de sortie]   (numpy, scipy, soundfile)
"""
import sys
import numpy as np
from but_cosmique import OUT, add, filt, hz, n_of, saw
from partition import brass, choir, drum, edges, master, metal, mix, reverb, riser, save, snare, times

BEAT, BAR, TAIL = .5, 2.0, 1.6
GAIN = .50
# Un accord par mesure : (basse, voix du chœur)
CHORDS = [
    (38, (50, 57, 62, 65)), (38, (50, 57, 62, 65)), (34, (50, 58, 62, 65)), (36, (52, 55, 60, 67)),
    (38, (50, 57, 62, 65)), (41, (53, 57, 60, 69)), (31, (50, 55, 58, 67)), (33, (49, 57, 61, 64)),
    (34, (53, 58, 62, 70)), (36, (52, 60, 64, 67)), (31, (50, 58, 62, 67)), (33, (52, 57, 61, 69)),
]
# Le thème des cuivres : (note, durée en temps), une ligne par mesure
THEME = [
    (62, 1.5), (64, .5), (65, 2),
    (69, 1.5), (67, .5), (62, 2),
    (65, 1.5), (67, .5), (70, 2),
    (69, 1), (67, 1), (64, 2),
    (62, 1.5), (64, .5), (69, 2),
    (72, 1.5), (70, .5), (69, 2),
    (70, 1), (69, 1), (67, 2),
    (69, 3), (73, 1),
    (74, 2), (70, 2),
    (72, 2), (67, 2),
    (70, 1), (69, 1), (67, 1), (62, 1),
    (64, 1), (69, 1), (73, 2),
]

def percussion(buf, rng, at, full=True):
    """Une mesure de marche : pied gauche, pied droit, et la caisse qui répond."""
    add(buf, drum(rng, 42, 75, 3.8, .7), at, 1.0, -.2)
    add(buf, drum(rng, 46, 75, 4.2, .7), at + 2 * BEAT, .92, .2)
    add(buf, drum(rng, 70, 60, 8, .6, .7), at + 1.5 * BEAT, .42, .5)
    add(buf, drum(rng, 62, 60, 8, .6, .7), at + 3.5 * BEAT, .46, -.5)
    if full:
        for b, g in ((1, .34), (3, .34), (3.25, .13), (3.5, .18), (3.75, .24)):
            add(buf, snare(rng), at + b * BEAT, g, .15)
        add(buf, metal(415, .9, 5), at + 2 * BEAT, .07, .4)

def ostinato(buf, bass, at, gain):
    """Cordes graves en 3 + 3 + 2 croches."""
    for i, g in enumerate((1, .5, .55, 1, .5, .55, 1, .65)):
        t = times(BEAT / 2 * .92)
        x = sum(filt(saw(hz(bass + o + d), t, o + d), 'lowpass', 1100) for o in (0, 12) for d in (-.05, .06))
        add(buf, edges(np.tanh(x) * np.exp(-3 * t), .004, .04), at + i * BEAT / 2, gain * g, -.15)

def roll(buf, rng, at, d, g0, g1, step=BEAT / 4):
    n = int(round(d / step))
    for i in range(n):
        k = i / max(1, n - 1)
        add(buf, drum(rng, 58, 60, 9, .7, .5), at + i * step, g0 + (g1 - g0) * k, .4 * (-1) ** i)
        add(buf, snare(rng), at + i * step, (g0 + (g1 - g0) * k) * .4, -.2)

def intro():
    rng = np.random.default_rng(3001)
    dry = np.zeros((2, n_of(3 * BAR + TAIL)))
    # Le géant s'assemble : un coup par morceau, chacun plus haut.
    for i, (m, g) in enumerate(((26, .7), (26, .75), (33, .8), (38, .9), (38, 1.1))):
        at = i * .25
        add(dry, drum(rng, 40 + 3 * i, 80, 4.5, .8), at, g, (-.4, .4, -.5, .5, 0)[i])
        long = i == 4
        for o in (0, 7) + ((12, 24) if long else ()):
            add(dry, brass(m + o, 1.9 if long else .24, 1.3, .012, 1.2 if long else .06), at, .34, (o - 9) / 20)
    for f in (587.3, 880, 1174.7):  # l'épée
        add(dry, metal(f, 2.2, 2.2), 1.0, .09, .3)
    for m in (50, 57, 62):
        mix(dry, choir(rng, m, 3.1, 'o', 'a', .5, .5), 1.0, .20)
    # La marche s'installe.
    add(dry, drum(rng, 42, 75, 3.8, .7), BAR, .95, -.2)
    add(dry, drum(rng, 46, 75, 4.2, .7), BAR + 2 * BEAT, .9, .2)
    add(dry, drum(rng, 62, 60, 8, .6, .7), BAR + 3.5 * BEAT, .4, -.5)
    ostinato(dry, 38, BAR, .17)
    percussion(dry, rng, 2 * BAR, False)
    ostinato(dry, 38, 2 * BAR, .24)
    for m in (49, 57, 64):
        mix(dry, choir(rng, m, BAR + .2, 'o', 'a', .8, .2), 2 * BAR, .24)
    roll(dry, rng, 2 * BAR + 2 * BEAT, 2 * BEAT, .10, .55)
    add(dry, edges(riser(rng, BAR, 300, 5000), .01, .02), 2 * BAR, .35)
    return finish(dry, rng)

def combat():
    rng = np.random.default_rng(3002)
    dry = np.zeros((2, n_of(12 * BAR + TAIL)))
    for b, (bass, chord) in enumerate(CHORDS):
        at = b * BAR
        percussion(dry, rng, at)
        ostinato(dry, bass, at, .27)
        for m, p in ((bass - 12, 0), (bass, -.3)):
            add(dry, brass(m, BAR * .96, .7, .03, .2), at, .22, p)
        lift = 1.25 if b >= 8 else 1.0
        for m in chord:
            mix(dry, choir(rng, m, BAR + .12, 'o', 'a', .10, .22), at, .175 * lift)
    t = 0.0
    for m, d in THEME:
        for o, g, p in ((0, .30, .25), (-12, .26, -.25)) + (((7, .10, .6),) if t >= 32 and m != 73 else ()):
            add(dry, brass(m + o, d * BEAT * .97, 1.1, .035, .12), t * BEAT, g, p)
        t += d
    assert t == 48
    for b in (3, 7):  # relances en fin de phrase
        roll(dry, rng, b * BAR + 3 * BEAT, BEAT, .2, .5)
    # Les 3 dernières secondes (ticks 540 à 600 du sort).
    roll(dry, rng, 12 * BAR - 3, 3, .10, .62)
    add(dry, edges(riser(rng, 3, 250, 6000), .01, .02), 12 * BAR - 3, .5)
    return finish(dry, rng)

def ending():
    rng = np.random.default_rng(3003)
    dry = np.zeros((2, n_of(6.0)))
    add(dry, drum(rng, 38, 90, 2.4, .9, 2.2), 0, 1.25)
    add(dry, drum(rng, 60, 60, 6, .8), 0, .6)
    for m, p in ((26, 0), (38, -.3), (45, .3), (50, -.5), (53, .5), (57, 0), (62, .2)):
        add(dry, brass(m, 1.8, 1.3, .012, 1.4), 0, .27, p)
    for f in (587.3, 880):
        add(dry, metal(f, 2.5, 2), 0, .08, .3)
    for m in (50, 57, 62, 65):
        mix(dry, choir(rng, m, 2.6, 'a', 'o', .03, 1.3), 0, .22)
    # Les braises montent : le chœur s'élève, deux pas lointains, puis plus rien.
    for at, notes, g in ((1.5, (58, 62, 65, 70), .15), (2.7, (57, 62, 69, 74), .12)):
        for m in notes:
            mix(dry, choir(rng, m, 2.4, 'o', 'u', .5, 1.4, 4), at, g)
    add(dry, drum(rng, 42, 60, 4, .5), 2.0, .45, -.3)
    add(dry, drum(rng, 42, 60, 4, .4), 3.0, .28, .3)
    x = finish(dry, rng)
    x[:, -n_of(1.5):] *= np.linspace(1, 0, n_of(1.5)) ** 1.5
    return x

def finish(dry, rng):
    x = master(reverb(rng, dry, 1.5, .30), GAIN)
    x[:, -n_of(.4):] *= np.linspace(1, 0, n_of(.4))
    return x

if __name__ == '__main__':
    out = sys.argv[1] if len(sys.argv) > 1 else OUT
    save('spectral_colossus_rise', intro(), out)
    save('spectral_colossus_march', combat(), out)
    save('spectral_colossus_end', ending(), out)
