"""Musiques des raids, compositions originales entièrement synthétisées.

Un raid = une fiche dans RAIDS. Toutes ses pistes ont le même tempo et la même longueur (8 mesures) : le jeu passe de l'une à
l'autre sur une mesure (RaidScore.java), donc la musique suit les phases sans trou.
  <raid>_stages : avant le boss, discret       <raid>_boss_1, _2… : une par phase       <raid>_end : victoire (jouée une fois)
Chaque boucle a une queue de 1,6 s qui passe sous le tour suivant (voir partition.py).

Lancer : python raids.py [raid…]   (numpy, scipy, soundfile)
"""
import sys
import numpy as np
from but_cosmique import SR, add, filt, hz, n_of, saw
from partition import brass, choir, drum, edges, master, metal, mix, reverb, riser, save, snare, times

BARS, TAIL = 8, 1.6

# ---------------------------------------------------------------- instruments

def bowed(m, d, dark=2200):
    """Cordes frottées : trois archets désaccordés, attaque lente."""
    t = times(d)
    vib = .12 * np.sin(2 * np.pi * 5.1 * t) * np.clip((t - .25) / .3, 0, 1)
    x = sum(filt(saw(hz(m + v), t, v * 9), 'lowpass', dark) for v in (-.07, 0, .08))
    x *= 1 + vib
    return edges(np.tanh(x * .8), min(.07, d / 4), min(.14, d / 3))

def pluck(rng, m, d, damp=.5):
    """Corde pincée (Karplus-Strong) : luth, clavecin si damp est petit."""
    n = n_of(max(d, .3))
    p = max(2, int(round(SR / hz(m))))
    line = rng.uniform(-1, 1, p)
    out = np.empty(n)
    for i in range(0, n, p):
        k = min(p, n - i)
        out[i:i + k] = line[:k]
        line = .996 * ((1 - damp) * line + damp * .5 * (line + np.roll(line, 1)))
    return edges(out * .9, .001, .06)

def flute(rng, m, d):
    t = times(d)
    ph = 2 * np.pi * np.cumsum(hz(m + .15 * np.sin(2 * np.pi * 5 * t) * np.clip(t / .5, 0, 1))) / SR
    x = np.sin(ph) + .3 * np.sin(2 * ph) + .1 * np.sin(3 * ph) + .12 * filt(rng.normal(size=len(t)), 'bandpass', [1500, 5000])
    return edges(x * .7, min(.06, d / 4), min(.12, d / 3))

def organ(m, d):
    t = times(d)
    x = sum(np.sin(2 * np.pi * hz(m) * k * t + k) * g for k, g in ((.5, .5), (1, 1), (2, .7), (3, .35), (4, .4), (6, .2), (8, .2)))
    return edges(x * .4, .02, min(.1, d / 3))

def clap(rng):
    """Une foule qui tape dans ses mains : une vingtaine de claques presque ensemble."""
    out = np.zeros(n_of(.35))
    for _ in range(18):
        x = filt(rng.normal(size=n_of(.06)), 'bandpass', [900, 3800]) * np.exp(-70 * times(.06))
        i = n_of(rng.uniform(0, .035))
        out[i:i + len(x)] += x * rng.uniform(.4, 1)
    return edges(out * .4, .001, .03)

def ram(rng):
    """Coup de bélier : tambour très grave et bois qui craque."""
    t = times(1.4)
    x = drum(rng, 34, 90, 3.2, 1.0, 1.4)
    return np.tanh(x + .5 * filt(rng.normal(size=len(t)), 'bandpass', [250, 1600]) * np.exp(-26 * t))

def anvil(rng):
    return metal(620, .9, 6) + .3 * metal(1240, .9, 10)

def lead(kind, rng, m, d):
    if kind == 'brass':
        return brass(m, d, 1.1, .03, .1) * .95
    if kind == 'bowed':
        return bowed(m, d) * .75
    if kind == 'bell':
        return metal(hz(m), max(d, .9), 3, (1, 2, 3.01, 4.2, 5.4)) * .32
    if kind == 'lute':
        return pluck(rng, m, d * 1.4, .5) * .9
    if kind == 'harpsichord':
        return (pluck(rng, m, d, .12) + .5 * pluck(rng, m + 12, d, .12)) * .6
    if kind == 'flute':
        return flute(rng, m, d) * .55
    if kind == 'organ':
        return organ(m, d) * .7
    if kind == 'celesta':
        return metal(hz(m + 12), max(d, .7), 4.5, (1, 4.0, 6.9)) * .42
    raise ValueError(kind)

HITS = {'clap': clap, 'ram': ram, 'anvil': anvil, 'snare': snare}

# ---------------------------------------------------------------- fiches

# chords : (basse, notes du chœur), une par mesure. theme : (note ou None, temps), 8 mesures de 4 temps.
# Couche d'une phase : lead (instrument), octave, choir (0 à 1), drums (0 à 3), pulse (cordes graves), hits {coup : temps dans la mesure}.
RAIDS = {
    # Fanfare et mains qui claquent ; un instrument remplacé à chaque arme.
    'colosseum': dict(beat=8, seed=4100, gain=.5,
        chords=[(38, (57, 62, 66)), (38, (57, 62, 66)), (43, (59, 62, 67)), (45, (57, 61, 64)), (35, (59, 62, 66)), (43, (59, 62, 67)), (40, (59, 64, 67)), (45, (57, 61, 67))],
        theme=[(62, 1), (62, .5), (66, .5), (69, 2), (74, 1.5), (73, .5), (69, 2), (71, 1), (71, .5), (74, .5), (67, 2), (69, 1), (67, 1), (64, 2),
               (66, 1), (66, .5), (69, .5), (74, 2), (76, 1.5), (74, .5), (71, 2), (71, 1), (67, 1), (64, 1), (67, 1), (69, 2), (73, 2)],
        stages=dict(lead=None, choir=0, drums=1, pulse=.6, hits={'clap': (1, 3)}),
        boss=[dict(lead='brass', choir=.4, drums=2, pulse=.8, hits={'clap': (1, 3)}),
              dict(lead='bowed', choir=.5, drums=2, pulse=1, hits={'clap': (1, 2.5, 3)}),
              dict(lead='bell', choir=.8, drums=3, pulse=.7, hits={'clap': (1, 3), 'anvil': (0,)}),
              dict(lead=None, choir=1, drums=3, pulse=.4, hits={'clap': (0, 1, 2, 3, 3.5)})]),
    # Tambours, cordes frottées, coups de bélier en mesure.
    'citadel': dict(beat=11, seed=4200, gain=.5,
        chords=[(33, (57, 60, 64)), (33, (57, 60, 64)), (29, (57, 60, 65)), (31, (55, 59, 62)), (33, (57, 60, 64)), (38, (57, 62, 65)), (29, (53, 57, 60)), (28, (56, 59, 64))],
        theme=[(57, 2), (60, 1), (59, 1), (57, 3), (52, 1), (53, 2), (57, 1), (60, 1), (59, 2), (55, 2),
               (57, 1), (59, 1), (60, 1), (64, 1), (65, 3), (62, 1), (60, 1), (57, 1), (53, 2), (56, 2), (59, 2)],
        stages=dict(lead=None, choir=0, drums=1, pulse=.8, hits={'ram': (0,)}),
        boss=[dict(lead='bowed', choir=0, drums=2, pulse=.8, hits={'ram': (0, 2)}),
              dict(lead='bowed', octave=12, choir=.4, drums=2, pulse=1, hits={'ram': (0,), 'anvil': (1, 3)}),
              dict(lead='brass', choir=.8, drums=3, pulse=1, hits={'ram': (0, 2, 3)})]),
    # Chœur grave, fer et grosse caisse ; tout en haut, un thème doux.
    'bridge': dict(beat=12, seed=6100, gain=.5,
        chords=[(31, (55, 58, 62)), (31, (55, 58, 62)), (39, (55, 58, 63)), (34, (53, 58, 62)), (36, (55, 60, 63)), (31, (55, 58, 62)), (39, (55, 58, 63)), (38, (54, 57, 62))],
        theme=[(55, 3), (58, 1), (62, 4), (63, 2), (62, 1), (58, 1), (58, 4), (60, 3), (63, 1), (62, 4), (58, 2), (63, 1), (62, 1), (57, 4)],
        stages=dict(lead=None, choir=.5, drums=1, pulse=.3, hits={'anvil': (3,)}),
        boss=[dict(lead='brass', choir=.7, drums=2, pulse=.6, hits={'ram': (0,), 'anvil': (3,)}),
              dict(lead='celesta', octave=12, choir=.4, drums=1, pulse=.6, hits={'anvil': (2,)}),
              dict(lead='brass', choir=.9, drums=3, pulse=.8, hits={'ram': (0, 2), 'anvil': (3,)}),
              dict(lead='bowed', octave=12, choir=1, drums=1, pulse=.5, hits={'anvil': (0, 2)})]),
    # Clavecin inquiet, plumes et pages.
    'library': dict(beat=9, seed=6500, gain=.55,
        chords=[(33, (57, 60, 64)), (32, (56, 59, 64)), (31, (55, 58, 62)), (30, (54, 57, 62)), (29, (53, 57, 60)), (38, (53, 57, 62)), (40, (56, 59, 62)), (33, (57, 60, 64))],
        theme=[(69, 1), (72, 1), (76, 1), (74, 1), (71, 2), (68, 2), (70, 1), (67, 1), (74, 2), (69, 1), (66, 1), (62, 2), (65, 2), (69, 1), (72, 1), (74, 3), (77, 1), (76, 2), (71, 1), (68, 1), (69, 4)],
        stages=dict(lead='harpsichord', choir=0, drums=0, pulse=.4, hits={'clap': (3,)}),
        boss=[dict(lead='harpsichord', choir=.2, drums=1, pulse=.7, hits={'clap': (1, 3)}),
              dict(lead='harpsichord', octave=12, choir=.4, drums=2, pulse=.9, hits={'clap': (1, 2.5, 3)}),
              dict(lead='bowed', choir=.9, drums=3, pulse=1, hits={'ram': (0,), 'clap': (1, 3)})]),
    # Marche brisée ; un thème doux qui revient par morceaux, entier seulement à la fin.
    'battlefield': dict(beat=11, seed=6900, gain=.55,
        chords=[(33, (57, 60, 64)), (33, (57, 60, 64)), (29, (53, 57, 60)), (31, (55, 59, 62)), (26, (53, 57, 62)), (28, (52, 56, 59)), (29, (53, 57, 60)), (28, (52, 56, 59))],
        theme=[(69, 2), (72, 2), (76, 3), (74, 1), (72, 2), (69, 2), (71, 4), (74, 2), (77, 2), (76, 2), (71, 2), (72, 3), (69, 1), (68, 4)],
        stages=dict(lead=None, choir=.3, drums=2, pulse=.6, hits={'ram': (0,)}),
        boss=[dict(lead='brass', choir=.4, drums=3, pulse=.8, hits={'ram': (0, 2)}),
              dict(lead='brass', choir=.6, drums=3, pulse=1, hits={'ram': (0,), 'anvil': (1, 3)}),
              dict(lead='celesta', choir=.7, drums=2, pulse=.7, hits={'ram': (0,)}),
              dict(lead='bowed', octave=12, choir=1, drums=0, pulse=.3, hits={})]),
    # Percussions sèches, luth, bourdon : une mélodie qui surveille, puis s'emballe.
    'sand_temple': dict(beat=9, seed=5900, gain=.5,
        chords=[(38, (57, 62, 69)), (38, (57, 62, 69)), (39, (58, 63, 67)), (38, (57, 62, 66)), (43, (58, 62, 67)), (39, (58, 63, 67)), (36, (55, 60, 63)), (38, (57, 62, 66))],
        theme=[(62, 1), (63, .5), (66, .5), (67, 1), (69, 1), (69, .5), (70, .5), (69, 1), (67, .5), (66, .5), (63, 1), (67, 1.5), (66, .5), (63, 1), (62, 1), (62, 2), (None, 1), (69, 1),
               (70, 1), (74, .5), (73, .5), (70, 1), (69, 1), (67, 1), (70, .5), (69, .5), (67, 1), (63, 1), (60, 1), (63, .5), (67, .5), (66, 1), (63, 1), (62, 3), (None, 1)],
        stages=dict(lead='lute', choir=0, drums=1, pulse=.3, hits={'clap': (1.5, 3)}),
        boss=[dict(lead='lute', choir=.15, drums=2, pulse=.6, hits={'clap': (1.5, 3)}),
              dict(lead='lute', octave=12, choir=.4, drums=2, pulse=.8, hits={'clap': (.5, 1.5, 3), 'ram': (0,)}),
              dict(lead='bowed', choir=.8, drums=3, pulse=1, hits={'clap': (1, 1.5, 3), 'ram': (0, 2.5)})]),
    # Célesta et violoncelle, des pas dans la neige ; les cloches comptent ceux qui se relèvent.
    'necropolis': dict(beat=12, seed=5700, gain=.5,
        chords=[(33, (57, 60, 64)), (41, (57, 60, 65)), (38, (57, 62, 65)), (40, (56, 59, 64)), (33, (57, 60, 64)), (36, (55, 60, 64)), (41, (53, 57, 60)), (40, (56, 59, 62))],
        theme=[(69, 2), (76, 2), (77, 1), (76, 1), (72, 2), (74, 3), (72, 1), (71, 2), (68, 2), (69, 1), (72, 1), (76, 2), (79, 2), (76, 2), (77, 1), (72, 1), (69, 2), (71, 3), (68, 1)],
        stages=dict(lead='celesta', choir=.25, drums=0, pulse=.2, hits={}),
        boss=[dict(lead='celesta', choir=.4, drums=1, pulse=.6, hits={}),
              dict(lead='bowed', octave=-12, choir=.8, drums=2, pulse=.7, hits={'ram': (0,)}),
              dict(lead='bell', choir=1.1, drums=3, pulse=.9, hits={'ram': (0, 2)})]),
    # Cuivres lointains, vent et grands silences ; le thème monte par sauts, comme on passe d'une île à l'autre.
    'sky_isles': dict(beat=11, seed=5600, gain=.5,
        chords=[(40, (59, 64, 67)), (36, (60, 64, 67)), (43, (59, 62, 67)), (38, (57, 62, 66)), (40, (59, 64, 71)), (45, (57, 60, 64)), (36, (60, 67, 71)), (35, (59, 63, 66))],
        theme=[(64, 1.5), (71, 2.5), (None, 1), (72, 1), (71, 1), (67, 1), (69, 1.5), (74, 2.5), (None, 2), (66, 1), (69, 1),
               (76, 2), (71, 1), (67, 1), (69, 1.5), (72, 2.5), (71, 2), (67, 1), (64, 1), (66, 1), (71, 3)],
        stages=dict(lead=None, choir=.35, drums=1, pulse=.35, hits={}),
        boss=[dict(lead='brass', choir=.4, drums=2, pulse=.7, hits={}),
              dict(lead='brass', choir=.7, drums=3, pulse=.9, hits={'ram': (0, 2.5)}),
              dict(lead='flute', choir=1.1, drums=3, pulse=1, hits={'ram': (0,), 'snare': (1, 3)})]),
    # Orgue et chœur, sans presque rien d'autre : la cathédrale chante.
    'cathedral': dict(beat=12, seed=5500, gain=.5,
        chords=[(38, (57, 62, 65)), (34, (58, 62, 65)), (41, (57, 60, 65)), (36, (55, 60, 64)), (43, (58, 62, 67)), (38, (57, 62, 65)), (40, (55, 58, 64)), (45, (57, 61, 64))],
        theme=[(74, 3), (77, 1), (76, 1), (74, 1), (72, 2), (69, 3), (72, 1), (67, 4), (70, 2), (74, 1), (79, 1), (77, 2), (74, 2), (76, 1), (74, 1), (70, 2), (73, 2), (69, 2)],
        stages=dict(lead=None, choir=.5, drums=0, pulse=.2, hits={}),
        boss=[dict(lead='organ', choir=.6, drums=1, pulse=.4, hits={}),
              dict(lead='organ', choir=1, drums=2, pulse=.6, hits={'ram': (0,)}),
              dict(lead='organ', octave=-12, choir=1.2, drums=3, pulse=.8, hits={'ram': (0, 2)})]),
    # Flûtes, bois frappé, voix sans paroles.
    'world_trees': dict(beat=12, seed=4400, gain=.5,
        chords=[(40, (59, 64, 67)), (36, (55, 60, 64)), (43, (59, 62, 67)), (38, (57, 62, 66)), (40, (59, 64, 67)), (45, (57, 60, 64)), (36, (55, 60, 67)), (47, (59, 63, 66))],
        theme=[(76, 1.5), (74, .5), (71, 2), (67, 1), (71, 1), (72, 2), (74, 1.5), (71, .5), (67, 1), (69, 1), (69, 2), (66, 2),
               (64, 1), (67, 1), (71, 1), (76, 1), (72, 1.5), (71, .5), (69, 2), (67, 1), (72, 1), (76, 2), (75, 2), (71, 2)],
        stages=dict(lead=None, choir=.3, drums=1, pulse=.3, hits={}),
        boss=[dict(lead='flute', choir=.5, drums=2, pulse=.5, hits={}),
              dict(lead='flute', choir=.9, drums=1, pulse=.8, hits={'ram': (0,)}),
              dict(lead='bowed', octave=-12, choir=1, drums=3, pulse=.8, hits={'ram': (0, 2.5)})]),
    # Enclume, basse et chant de gorge ; le marteau tombe sur les temps.
    'forge': dict(beat=10, seed=4300, gain=.5,
        chords=[(31, (55, 58, 62)), (31, (55, 58, 62)), (32, (56, 60, 63)), (31, (55, 58, 62)), (36, (55, 60, 63)), (34, (53, 58, 62)), (32, (56, 60, 63)), (38, (54, 57, 62))],
        theme=[(55, 1.5), (55, .5), (58, 1), (55, 1), (56, 1.5), (55, .5), (50, 2), (56, 1), (58, 1), (60, 2), (58, 1), (56, 1), (55, 2),
               (60, 1.5), (60, .5), (63, 1), (60, 1), (62, 1), (58, 1), (53, 2), (56, 1), (58, 1), (60, 1), (63, 1), (62, 2), (54, 2)],
        stages=dict(lead=None, choir=.3, drums=1, pulse=.7, hits={'anvil': (0,)}),
        boss=[dict(lead='brass', octave=-12, choir=.5, drums=2, pulse=.7, hits={'anvil': (0, 2)}),
              dict(lead='organ', choir=.8, drums=2, pulse=1, hits={'anvil': (0, 2, 3), 'ram': (0,)}),
              dict(lead='brass', choir=1, drums=3, pulse=1, hits={'anvil': (0, 1, 2, 3)})]),
}

# ---------------------------------------------------------------- composition

def percussion(buf, rng, at, beat, level):
    if level >= 1:
        add(buf, drum(rng, 44, 75, 4, .6), at, .8, -.2)
        add(buf, drum(rng, 48, 75, 4.4, .6), at + 2 * beat, .6, .2)
    if level >= 2:
        for b, g in ((1.5, .34), (2.75, .24), (3.5, .4)):
            add(buf, drum(rng, 66, 60, 8, .6, .7), at + b * beat, g, .45)
        for b, g in ((1, .26), (3, .26), (3.75, .16)):
            add(buf, snare(rng), at + b * beat, g, .15)
    if level >= 3:
        for i in range(8):
            add(buf, snare(rng, .1), at + i * beat / 2, .1 + .06 * (i % 2), -.3)
        add(buf, drum(rng, 44, 75, 4, .7), at + beat, .5, 0)
        add(buf, drum(rng, 44, 75, 4, .7), at + 3 * beat, .5, 0)

def loop(r, rng, layer):
    beat = r['beat'] * .05
    bar = 4 * beat
    dry = np.zeros((2, n_of(BARS * bar + TAIL)))
    for b, (bass, chord) in enumerate(r['chords']):
        at = b * bar
        percussion(dry, rng, at, beat, layer['drums'])
        for kind, beats in layer['hits'].items():
            for k in beats:
                add(dry, HITS[kind](rng), at + k * beat, {'ram': .8, 'clap': .5, 'anvil': .13}.get(kind, .4), 0)
        for i, g in enumerate((1, .5, .6, .9, .5, .6, .8, .65)):
            add(dry, bowed(bass + 12, beat / 2 * .9, 900) * np.exp(-3 * times(beat / 2 * .9)), at + i * beat / 2, .26 * g * layer['pulse'], -.15)
        add(dry, brass(bass, bar * .96, .6, .05, .2), at, .16 + .06 * (layer['drums'] > 1), 0)
        if layer['choir']:
            for m in chord:
                mix(dry, choir(rng, m, bar + .12, 'o', 'a', .10, .22, 4), at, .18 * layer['choir'])
    if layer['lead']:
        t = 0.0
        for m, d in r['theme']:
            if m is not None:
                x = lead(layer['lead'], rng, m + layer.get('octave', 0), d * beat * .97)
                add(dry, x, t * beat, .42, .2)
                add(dry, lead(layer['lead'], rng, m + layer.get('octave', 0) - 12, d * beat * .97), t * beat, .22, -.3)
            t += d
        assert t == 4 * BARS, t
    if layer['drums'] >= 3:
        add(dry, edges(riser(rng, bar, 250, 5000), .01, .02), (BARS - 1) * bar, .3)
    return finish(r, dry, rng)

def ending(r, rng):
    """L'accord final : la dernière note du thème résolue, puis le silence revient."""
    dry = np.zeros((2, n_of(6)))
    bass, chord = r['chords'][0]
    add(dry, drum(rng, 38, 90, 2.4, .9, 2.2), 0, 1.1)
    for m, p in ((bass - 12, 0), (bass, -.3), (bass + 12, .3)) + tuple((m, .1) for m in chord):
        add(dry, brass(m, 2.2, 1.2, .015, 1.6), 0, .22, p)
    for m in chord:
        mix(dry, choir(rng, m, 3.4, 'a', 'o', .05, 1.8), .1, .2)
        mix(dry, choir(rng, m + 12, 2.6, 'o', 'u', .6, 1.5, 4), 2.2, .1)
    x = finish(r, dry, rng)
    x[:, -n_of(1.5):] *= np.linspace(1, 0, n_of(1.5)) ** 1.5
    return x

def finish(r, dry, rng):
    x = master(reverb(rng, dry, 1.5, .3), r['gain'])
    x[:, -n_of(.4):] *= np.linspace(1, 0, n_of(.4))
    return x

def track(name, i):
    """0 : avant le boss ; 1, 2… : ses phases ; la dernière : la victoire."""
    r = RAIDS[name]
    assert len(r['chords']) == BARS
    rng = np.random.default_rng(r['seed'] + i)
    if i > len(r['boss']):
        save(f'raid_{name}_end', ending(r, rng))
    elif i:
        save(f'raid_{name}_boss_{i}', loop(r, rng, r['boss'][i - 1]))
    else:
        save(f'raid_{name}_stages', loop(r, rng, r['stages']))

if __name__ == '__main__':
    from multiprocessing import Pool
    jobs = [(name, i) for name in sys.argv[1:] or RAIDS for i in range(len(RAIDS[name]['boss']) + 2)]
    with Pool(4) as pool:
        pool.starmap(track, jobs)
