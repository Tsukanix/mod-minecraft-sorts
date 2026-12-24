"""Outils communs aux musiques de sorts synthétisées (annihilation.py, colosse_spectral.py et les suivantes).

Instruments maison (aucun échantillon), réverbération, gain final fixe et encodage Vorbis exact à l'échantillon près
(soundfile/libsndfile : VLC coupe environ 0,1 s à la fin, ce qui casserait une boucle).

Une boucle se rejoue par le serveur tous les N ticks : son fichier dure N ticks PLUS une queue (réverbération) qui couvre
le début du passage suivant. Un tick de retard ne s'entend donc pas comme un trou.
"""
import os
import numpy as np
import soundfile as sf
from scipy.signal import fftconvolve
from but_cosmique import SR, OUT, F, add, filt, hz, n_of

TICK = 0.05

def times(d):
    return np.arange(n_of(d)) / SR

def edges(x, attack, release):
    a, r = n_of(attack), n_of(release)
    x[:a] *= np.linspace(0, 1, a)
    x[-r:] *= np.linspace(1, 0, r) ** 1.5
    return x

def drum(rng, f=48, drop=70, decay=5.0, skin=.5, d=1.2):
    """Grand tambour : fondamentale qui tombe, peau (bruit grave) et claque du maillet."""
    t = times(d)
    body = np.sin(2 * np.pi * (f * t + drop / 22 * (1 - np.exp(-22 * t)))) * np.exp(-decay * t)
    n = rng.normal(size=len(t))
    x = 1.4 * body + skin * filt(n, 'bandpass', [90, 700]) * np.exp(-16 * t) * 2 + .25 * filt(n, 'bandpass', [1200, 5000]) * np.exp(-60 * t)
    return edges(np.tanh(x), .001, .1)

def snare(rng, d=.2):
    t = times(d)
    n = rng.normal(size=len(t))
    return edges(filt(n, 'bandpass', [700, 6000]) * np.exp(-24 * t) + .5 * np.sin(2 * np.pi * 190 * t) * np.exp(-30 * t), .001, .02)

def metal(f, d, decay, ratios=(1, 1.483, 2.137, 2.93, 3.71, 5.18, 6.63)):
    """Métal ou verre : partiels inharmoniques, les aigus meurent en premier."""
    t = times(d)
    return edges(sum(np.sin(2 * np.pi * f * r * t + i) * np.exp(-decay * (1 + .5 * i) * t) / (1 + .45 * i) for i, r in enumerate(ratios)), .001, .05)

def brass(m, d, bright=1.0, attack=.05, release=.12):
    """Cuivre grave : harmoniques qui s'ouvrent à l'attaque puis se referment."""
    t = times(d)
    f = hz(m)
    ph = 2 * np.pi * (f * t + f * .004 * np.cumsum(np.sin(2 * np.pi * 4.6 * t) * np.clip((t - .3) / .4, 0, 1)) / SR)
    b = np.clip(t / attack, 0, 1) * (.55 + .45 * np.exp(-3 * t))
    x = np.zeros_like(t)
    for k in range(1, min(40, int(9000 / f)) + 1):
        x += np.sin(k * ph) / k ** .8 * np.exp(-(k - 1) * .16 / (bright * (b + .05)))
    return edges(x * .5, attack, min(release, d / 2))

def choir(rng, m, d, v0='o', v1='a', attack=.14, release=.3, singers=5):
    """Chœur synthétique : plusieurs sources désaccordées sous des formants. Il ne dit aucun mot et n'imite personne."""
    t = times(d)
    q = np.clip(t / (d * .6), 0, 1)
    out = np.zeros((2, len(t)))
    for s in range(singers):
        det = rng.normal(0, .07)
        vib = .13 * np.sin(2 * np.pi * rng.uniform(4.3, 5.7) * t + rng.uniform(0, 6)) * np.clip(t / .6, 0, 1)
        f0 = hz(m + det)
        ph = 2 * np.pi * np.cumsum(hz(m + det + vib)) / SR
        x = np.zeros_like(t)
        for k in range(1, min(30, int(6000 / f0)) + 1):
            g = [sum(a / np.sqrt(1 + ((k * f0 - F[v][c]) / w) ** 2) for c, (w, a) in enumerate(((110, 1), (130, .7), (190, .35), (280, .2)))) for v in (v0, v1)]
            x += np.sin(k * ph + rng.uniform(0, 6.28)) * k ** -.4 * (g[0] + (g[1] - g[0]) * q)
        add(out, x, 0, .35, rng.uniform(-.8, .8))
    e = edges(np.ones(len(t)), attack, release)
    return out * e

def mix(buf, x, at, gain=1.0):
    i = n_of(at)
    x = x[:, :max(0, buf.shape[1] - i)]
    buf[:, i:i + x.shape[1]] += x * gain

def riser(rng, d, lo=300, hi=6000):
    """Souffle qui monte : bruit dont la bande glisse de lo à hi."""
    t = times(d)
    n = rng.normal(size=len(t))
    p = t / d * 7
    out = np.zeros_like(t)
    for i in range(8):
        c = lo * (hi / lo) ** (i / 7)
        out += filt(n, 'bandpass', [c * .75, c * 1.33]) * np.clip(1 - np.abs(p - i), 0, 1)
    return out * (t / d) ** 1.5

def reverb(rng, x, d, wet, dark=3500):
    t = times(d)
    ir = np.array([filt(rng.normal(size=len(t)), 'lowpass', dark) for _ in range(2)]) * np.exp(-6.2 * t / d)
    ir[:, :n_of(.012)] = 0
    ir /= np.sqrt((ir ** 2).sum(axis=1, keepdims=True))
    return x + wet * np.array([fftconvolve(c, i)[:x.shape[1]] for c, i in zip(x, ir)])

def master(x, gain, ceiling=.68):
    """Gain fixe (le même pour les pistes d'un même sort) puis limiteur doux : droit jusqu'à 60 %, arrondi au-delà."""
    x = np.array([filt(c, 'highpass', 28) for c in x]) * gain
    a, k = np.abs(x), .6
    return np.where(a > k, np.sign(x) * (k + (1 - k) * np.tanh((a - k) / (1 - k))), x) * ceiling

def save(name, x, out=OUT):
    ogg = os.path.abspath(os.path.join(out, name + '.ogg'))
    x = np.clip(x, -1, 1).T.astype(np.float32)
    with sf.SoundFile(ogg, 'w', SR, 2, format='OGG', subtype='VORBIS', compression_level=.55) as f:
        for i in range(0, len(x), 4096):
            f.write(x[i:i + 4096])
    report(ogg)

def report(ogg):
    """Contrôle : durée, crête, niveau moyen par seconde (dB)."""
    x, sr = sf.read(ogg)
    db = lambda v: 20 * np.log10(v + 1e-6)
    print('%s : %.3f s, crête %.1f dB, moyenne %.1f dB, %d Ko' % (os.path.basename(ogg), len(x) / sr, db(np.abs(x).max()),
        db(np.sqrt((x ** 2).mean())), os.path.getsize(ogg) // 1024))
    print('   par seconde :', ' '.join('%.0f' % db(np.sqrt((x[i:i + sr] ** 2).mean())) for i in range(0, len(x), sr)))

if __name__ == '__main__':
    import sys
    for piste in sys.argv[1:]:
        report(piste)
