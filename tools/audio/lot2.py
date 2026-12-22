"""Sons du deuxième lot, tier 1 : Éventail d'acier, Fouet d'eau, Croissant de vent, Rune-piège. Tout est synthétisé par nous.

Sons placés dans l'espace : mono, courts, sans musique. Lancer : python lot2.py [dossier de sortie]   (numpy, scipy, soundfile)
"""
import os
import sys
import numpy as np
import soundfile as sf
from but_cosmique import SR, OUT, filt, n_of
from partition import drum, edges, metal, reverb, times

def put(buf, x, at, gain=1.0):
    i = n_of(at)
    x = x[:max(0, len(buf) - i)]
    buf[i:i + len(x)] += gain * x

def sweep(rng, d, f0, f1, shape, width=1.6):
    """Souffle dont la hauteur glisse de f0 à f1, morceau par morceau ; {@code shape(q)} : force, q de 0 à 1."""
    out = np.zeros(n_of(d))
    step = .02
    n = rng.normal(size=len(out) + n_of(.1))
    for i in range(int(d / step)):
        q = (i + .5) * step / d
        f = f0 * (f1 / f0) ** q
        part = filt(n[n_of(i * step):n_of(i * step) + n_of(step * 2)], 'bandpass', [f / width, min(f * width, SR * .45)])
        put(out, part * np.hanning(len(part)), i * step, shape(q))
    return out

def fan_open(rng):
    buf = np.zeros(n_of(.5))
    for i in range(7):                                                                         # sept lames qui glissent l'une sur l'autre
        put(buf, metal(2100 + 170 * i, .14, 26), .012 + .021 * i, .16 + .02 * i)
        put(buf, sweep(rng, .06, 3000, 7000, lambda q: np.sin(np.pi * q)), .021 * i, .35)
    put(buf, metal(1500, .32, 12), .16, .35)
    return buf

def fan_clink(rng):
    buf = np.zeros(n_of(.45))
    t = times(.05)
    put(buf, filt(rng.normal(size=len(t)), 'highpass', 3000) * np.exp(-90 * t), 0, .6)
    put(buf, metal(2400, .4, 11), .001, .7)
    put(buf, metal(3650, .3, 16), .006, .3)
    put(buf, drum(rng, 150, 90, 30, .5, .12), 0, .5)
    return buf

def lash_swing(rng):
    buf = sweep(rng, .42, 350, 1900, lambda q: np.sin(np.pi * q ** 1.6) ** 1.4)
    t = times(.42)
    gurgle = np.sin(2 * np.pi * (240 * t + 9 * np.sin(2 * np.pi * 17 * t) + 6 * np.sin(2 * np.pi * 29 * t)))  # bulles dans le jet
    return buf * 1.4 + .22 * gurgle * np.sin(np.pi * t / .42) ** 2

def lash_crack(rng):
    buf = np.zeros(n_of(.65))
    put(buf, sweep(rng, .10, 900, 5000, lambda q: q ** 2), 0, .7)
    t = times(.25)
    n = rng.normal(size=len(t))
    put(buf, filt(n, 'highpass', 1800) * np.exp(-55 * t), .09, 1.2)
    put(buf, filt(n, 'bandpass', [250, 1400]) * np.exp(-22 * t), .092, 1.1)
    for i in range(12):                                                                        # gouttes qui retombent
        f = rng.uniform(700, 2300)
        u = times(.05)
        put(buf, np.sin(2 * np.pi * (f * u + 9000 * u * u)) * np.exp(-70 * u), .16 + rng.uniform(0, .4), .12)
    return buf

def wind_flight(rng):
    d = 1.0
    t = times(d)
    pulse = .55 + .45 * np.sin(2 * np.pi * 9 * t) ** 2                                          # la lame tourne
    x = filt(rng.normal(size=len(t)), 'bandpass', [260, 950]) * 1.6 + .5 * filt(rng.normal(size=len(t)), 'bandpass', [1800, 4200])
    hum = np.sin(2 * np.pi * (196 * t + 1.2 * np.sin(2 * np.pi * 9 * t))) * .25
    return (x + hum) * pulse * np.minimum(1, t / .06) * np.exp(-1.3 * t)

def wind_catch(rng):
    buf = sweep(rng, .30, 2200, 420, lambda q: (1 - q) * min(1, q * 8), 1.8) * 1.2
    put(buf, drum(rng, 120, 60, 18, .8, .2), .05, .7)
    return buf

def snare_chalk(rng):
    buf = np.zeros(n_of(1.0))
    at = 0.0
    for d in (.17, .17, .17, .34):                                                             # trois côtés, puis le cercle
        t = times(d)
        n = filt(rng.normal(size=len(t)), 'bandpass', [1900, 5200])
        grit = .5 + .5 * np.sign(np.sin(2 * np.pi * 70 * t + 3 * np.sin(2 * np.pi * 11 * t)))
        put(buf, edges(n * (.35 + .65 * grit), .01, .04), at, .8)
        at += d + .03
    put(buf, metal(620, .3, 9), .72, .10)
    return buf

def snare_hum(rng):
    t = times(1.3)
    x = np.sin(2 * np.pi * 55 * t) + .6 * np.sin(2 * np.pi * 110.7 * t) + .3 * np.sin(2 * np.pi * 165.4 * t) + .12 * np.sin(2 * np.pi * 332 * t)
    return x * (.75 + .25 * np.sin(2 * np.pi * 4 * t)) * np.sin(np.pi * t / 1.3) ** .7

def snare_snap(rng):
    buf = np.zeros(n_of(.9))
    put(buf, metal(1900, .1, 40), 0, .45)                                                      # déclic, puis les mâchoires 0,3 s après le contact
    t = times(.12)
    put(buf, filt(rng.normal(size=len(t)), 'bandpass', [900, 5000]) * np.exp(-50 * t), .03, 1.1)
    put(buf, drum(rng, 62, 80, 9, .9, .5), .03, 1.3)
    put(buf, metal(310, .7, 6), .035, .5)
    put(buf, metal(930, .5, 9), .04, .25)
    return buf

SOUNDS = dict(steel_fan=(fan_open, fan_clink), water_lash=(lash_swing, lash_crack), wind_crescent=(wind_flight, wind_catch),
    snare_rune=(snare_chalk, snare_hum, snare_snap))

if __name__ == '__main__':
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(OUT, '..')
    for i, (spell, makers) in enumerate(SOUNDS.items()):
        for j, make in enumerate(makers):
            rng = np.random.default_rng(3100 + 10 * i + j)
            x = np.pad(make(rng), (0, n_of(.25)))
            if make is not snare_hum:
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
