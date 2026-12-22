"""Musique du But cosmique (docs/PROMPT-BUT-COSMIQUE.md) : tout est synthétisé ici, air et paroles à nous.

  montée : 3,6 s, moteur, coup dans le ballon à 0,8 s (tick 16), souffle qui monte -> cosmic_goal_rise.ogg
  hymne  : explosion du but à 0 s, entrée d'une mesure, 8 mesures chantées, coup final -> cosmic_goal_anthem.ogg
150 BPM : un temps = 8 ticks, une mesure = 32 ticks ; la mesure n commence donc au tick 32 n après l'impact.
Voix : somme d'harmoniques sous une enveloppe de formants (aucun échantillon, aucune banque de voix).

Lancer : python but_cosmique.py [dossier des .wav]   (numpy et scipy ; VLC pour l'encodage Vorbis)
"""
import os, subprocess, sys, tempfile
import numpy as np
from scipy.io import wavfile
from scipy.signal import butter, sosfilt
from ogg_fin import trim

SR = 44100
BEAT = 0.4
BAR = 4 * BEAT
rng = np.random.default_rng(2612)
HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', '..', 'src', 'main', 'resources', 'assets', 'arcanum', 'sounds', 'music')

hz = lambda m: 440.0 * 2 ** ((m - 69) / 12)
n_of = lambda s: int(round(s * SR))

def filt(x, kind, f, order=2):
    return sosfilt(butter(order, f, kind, fs=SR, output='sos'), x)

def add(buf, x, at, gain=1.0, pan=0.0):
    i = n_of(at)
    x = x[:max(0, buf.shape[1] - i)]
    a = (pan + 1) * np.pi / 4
    buf[0, i:i + len(x)] += x * gain * np.cos(a) * 1.414
    buf[1, i:i + len(x)] += x * gain * np.sin(a) * 1.414

def saw(f, t, phase=0.0):
    """Dent de scie à bande limitée (série de Fourier), f constant."""
    out = np.zeros_like(t)
    for k in range(1, min(60, int(15000 / f)) + 1):
        out += np.sin(2 * np.pi * k * f * t + phase * k) / k
    return out * 0.6

# ---------------------------------------------------------------- batterie et bruitages
def kick():
    t = np.arange(n_of(0.32)) / SR
    return np.tanh(2.2 * np.sin(2 * np.pi * (48 * t + 130 / 28 * (1 - np.exp(-28 * t)))) * np.exp(-9 * t)) + 0.25 * np.exp(-400 * t)

def clap():
    t = np.arange(n_of(0.22)) / SR
    e = sum(np.where(t >= d, np.exp(-(t - d) * 60), 0) for d in (0, .011, .022)) * .5 + np.exp(-t * 20) * .6
    return filt(rng.normal(size=len(t)), 'bandpass', [900, 6500]) * e

def hat(open_=False):
    t = np.arange(n_of(0.16 if open_ else 0.05)) / SR
    return filt(rng.normal(size=len(t)), 'highpass', 8000) * np.exp(-t * (18 if open_ else 80))

def boom(d=2.6):
    t = np.arange(n_of(d)) / SR
    sub = np.sin(2 * np.pi * (34 * t + 90 / 6 * (1 - np.exp(-6 * t)))) * np.exp(-1.9 * t)
    n = rng.normal(size=len(t))
    return np.tanh(1.6 * sub + 1.6 * filt(n, 'lowpass', 900) * np.exp(-3.2 * t) + .35 * filt(n, 'highpass', 2500) * np.exp(-5 * t))

def crowd(d):
    """Foule : bruit autour des voyelles, avec des ondulations lentes."""
    t = np.arange(n_of(d)) / SR
    x = sum(filt(rng.normal(size=len(t)), 'bandpass', [f * .85, f * 1.15]) * g for f, g in ((520, 1), (900, .8), (1500, .5), (2700, .3)))
    wob = 1 + .25 * np.sin(2 * np.pi * 3.1 * t) * np.sin(2 * np.pi * .7 * t)
    return x * wob * np.minimum(1, t / .15) * np.minimum(1, (d - t) / (d * .6))

# ---------------------------------------------------------------- voix
F = {  # F1, F2, F3, F4 (Hz), gain, part de souffle
    'a': (860, 1450, 2850, 4200, 1.0, .02), 'e': (470, 2300, 3000, 4300, 1.0, .02), 'E': (680, 2000, 2900, 4300, 1.0, .02),
    'i': (330, 2650, 3350, 4400, .95, .02), 'o': (500, 920, 2750, 4100, 1.05, .02), 'O': (620, 1050, 2700, 4100, 1.05, .02),
    'u': (360, 820, 2600, 4000, 1.1, .02), 'y': (340, 2050, 2700, 4100, 1.0, .02), '@': (520, 1550, 2750, 4200, .95, .02),
    'on': (540, 960, 2500, 3900, .85, .02), 'un': (640, 1500, 2600, 4000, .85, .02),
    'n': (280, 1650, 2600, 3800, .34, 0), 'm': (270, 1100, 2400, 3700, .34, 0), 'l': (380, 1350, 2850, 4000, .5, 0),
    'w': (330, 760, 2500, 3900, .6, 0), 'H': (320, 1950, 2700, 4000, .6, 0), 'v': (300, 1300, 2500, 4000, .28, .10),
    'r': (520, 1250, 2500, 3800, .38, .12), 'b': (250, 900, 2300, 3800, .10, 0), 'd': (260, 1750, 2700, 3900, .10, 0),
    't': (400, 1800, 2900, 4200, 0, .30), 'k': (400, 1500, 2700, 4200, 0, .26),
}
LEN = {'n': .06, 'm': .06, 'l': .05, 'w': .05, 'H': .05, 'v': .06, 'r': .06, 'b': .045, 'd': .045, 't': .05, 'k': .06}
# (attaque, voyelle, finale, durée en croches, note)
SONG = [
    # Nova, l'étoile allume la nuit
    ('n', 'o', '', 1, 69), ('v', 'a', '', 2, 72), ('l', 'e', '', 1, 72), ('t w', 'a', 'l', 3, 76), ('', 'a', '', 1, 74),
    ('l', 'y', 'm', 2, 74), ('l', 'a', '', 2, 71), ('n H', 'i', '', 4, 74),
    # On vole, on marque, on revit
    ('', 'on', '', 1, 72), ('v', 'O', 'l', 2, 76), ('', 'on', '', 1, 76), ('m', 'a', 'r k', 3, 79), ('', 'on', '', 1, 76),
    ('r', '@', '', 2, 74), ('v', 'i', '', 6, 76),
    # Nova, la lune est un ballon
    ('n', 'o', '', 1, 69), ('v', 'a', '', 2, 72), ('l', 'a', '', 1, 72), ('l', 'y', 'n', 3, 77), ('', 'e', '', 1, 76),
    ('t', 'un', '', 2, 74), ('b', 'a', '', 2, 74), ('l', 'on', '', 4, 79),
    # Tout le monde crie : Nova !
    ('t', 'u', '', 1, 71), ('l', '@', '', 1, 71), ('m', 'on', 'd', 2, 76), ('k r', 'i', '', 4, 71),
    ('n', 'o', '', 2, 76), ('v', 'a', '', 9, 81),
]
EIGHTH = BEAT / 2

def voice(transpose=0, detune=0.0, breath=1.0):
    total = sum(s[3] for s in SONG) * EIGHTH + .3
    HOP = .005
    nf = int(total / HOP) + 2
    par, pitch, loud = np.zeros((nf, 6)), np.zeros(nf), np.zeros(nf)
    par[:, :4] = F['@'][:4]
    t0 = 0.0
    for on, vow, off, dur, midi in SONG:
        d = dur * EIGHTH
        a, z = on.split(), off.split()
        seg = [(p, LEN[p]) for p in a]
        rest = d - sum(LEN[p] for p in a + z) - (.03 if dur > 3 else .012)
        seg += [(vow, rest)] + [(p, LEN[p]) for p in z]
        t = t0
        for p, l in seg:
            i, j = int(round(t / HOP)), int(round((t + l) / HOP))
            par[i:j] = F[p]
            t += l
        i, j = int(round(t0 / HOP)), min(nf, int(round((t0 + d) / HOP)))
        u = np.arange(j - i) * HOP
        vib = .28 * np.clip((u - .22) / .25, 0, 1) * np.sin(2 * np.pi * 5.8 * u)
        scoop = -.9 * np.exp(-u / .025)
        pitch[i:j] = midi + transpose + detune + vib + scoop
        e = np.minimum(1, (d - u) / .04)
        loud[i:j] = np.clip(e, 0, 1) * (1 if dur < 4 else np.linspace(1, .85, j - i))
        t0 += d
    pitch[pitch == 0] = pitch[pitch > 0][-1]
    # transitions douces entre phonèmes (25 ms)
    ker = np.hanning(7); ker /= ker.sum()
    for c in range(6):
        par[:, c] = np.convolve(np.pad(par[:, c], 3, 'edge'), ker, 'valid')
    pitch = np.convolve(np.pad(pitch, 3, 'edge'), ker, 'valid')
    N = n_of(total)
    ts, tf = np.arange(N) / SR, np.arange(nf) * HOP
    f0 = hz(np.interp(ts, tf, pitch))
    phase = 2 * np.pi * np.cumsum(f0) / SR
    ff0 = hz(pitch)
    out = np.zeros(N)
    BW, GA = (95, 120, 170, 260), (1.0, .75, .5, .32)
    for k in range(1, 28):
        fk = ff0 * k
        env = sum(g / np.sqrt(1 + ((fk - par[:, c]) / (b * .9)) ** 2) for c, (b, g) in enumerate(zip(BW, GA)))
        env *= (fk < 11000) * (k ** -.35)
        out += np.interp(ts, tf, env * par[:, 4] * loud) * np.sin(phase * k + k * k * .11)
    noise = filt(rng.normal(size=N), 'bandpass', [2500, 9000])
    return out * .5 + breath * noise * np.interp(ts, tf, par[:, 5] * loud) * 1.4

# ---------------------------------------------------------------- morceau
CHORDS = [(53, 57, 60), (55, 59, 62), (57, 60, 64), (60, 64, 67), (53, 57, 60), (55, 59, 62), (52, 56, 59), (57, 60, 64)]

def anthem():
    total = 9 * BAR + 2.6
    N = n_of(total)
    drums, synth, vox = (np.zeros((2, N)) for _ in range(3))
    duck = np.ones(N)
    ts = np.arange(N) / SR
    add(drums, boom(), 0, .95)
    for c, p in ((3.2, -.5), (3.6, .5)):
        add(drums, crowd(c), .05, .8, p)
    bars = [CHORDS[7]] + CHORDS  # mesure d'entrée en la mineur
    for b, ch in enumerate(bars):
        at = b * BAR
        for q in range(4):
            if b > 0 or q > 0:
                add(drums, kick(), at + q * BEAT, .85)
            i = n_of(at + q * BEAT)
            m = min(n_of(BEAT), N - i)
            duck[i:i + m] = np.minimum(duck[i:i + m], .3 + .7 * np.clip(np.arange(m) / SR / .22, 0, 1))
            add(drums, hat(True), at + (q + .5) * BEAT, .30, .2)
            for s in (0, .25, .75):
                add(drums, hat(), at + (q + s) * BEAT, .16, -.25)
            if q % 2:
                add(drums, clap(), at + q * BEAT, .62)
            for off in (.5, .75):  # basse à contretemps
                t = np.arange(n_of(BEAT * .25)) / SR
                x = np.tanh(2 * filt(saw(hz(ch[0] - 24 if ch[0] > 54 else ch[0] - 12), t), 'lowpass', 700)) * np.minimum(1, (t[-1] - t) / .02)
                add(synth, x, at + (q + off) * BEAT, .55)
        t = np.arange(n_of(BAR)) / SR
        edge = np.minimum(1, t / .01) * np.minimum(1, (BAR - t) / .03)
        for j, m in enumerate(ch + (ch[0] + 12,)):
            for d, p in ((-.09, -.8), (0, 0), (.08, .8)):
                add(synth, filt(saw(hz(m + d), t, rng.uniform(0, 6)), 'lowpass', 4200) * edge, at, .085, p)
        arp = (ch[0] + 24, ch[2] + 12, ch[1] + 24, ch[2] + 24)
        for s in range(16):
            t = np.arange(n_of(.2)) / SR
            add(synth, (np.sin(2 * np.pi * hz(arp[s % 4]) * t) + .3 * np.sin(4 * np.pi * hz(arp[s % 4]) * t)) * np.exp(-t * 18), at + s * BEAT / 4, .13, .6 if s % 2 else -.6)
    for b in (0, 4, 8):  # roulement de caisse avant les temps forts
        for s in range(8):
            add(drums, clap(), (b + 1) * BAR - BEAT + s * BEAT / 8, .12 + .05 * s)
    end = 9 * BAR
    add(drums, boom(), end, .9)
    add(drums, crowd(2.5), end, .75, -.4); add(drums, crowd(2.5), end, .75, .4)
    t = np.arange(n_of(2.4)) / SR
    for m in (45, 57, 61, 64, 69):  # accord final en la majeur
        for d, p in ((-.08, -.7), (.08, .7)):
            add(synth, filt(saw(hz(m + d), t, rng.uniform(0, 6)), 'lowpass', 5000) * np.exp(-t * 1.8), end, .12, p)
    synth *= duck
    lead = voice()
    add(vox, lead, BAR, .60)
    add(vox, voice(detune=.09), BAR + .012, .24, -.7)
    add(vox, voice(detune=-.09), BAR + .017, .24, .7)
    add(vox, voice(transpose=-12, breath=.3), BAR, .20)
    wet = np.zeros_like(vox)  # échos croisés
    for k, (dl, g) in enumerate(((.3, .22), (.6, .12), (.041, .16), (.067, .12), (.097, .09))):
        d = n_of(dl)
        wet[:, d:] += (vox[::-1] if k % 2 else vox)[:, :-d] * g
    vox = np.array([filt(c, 'highpass', 170) for c in vox + wet])
    mix = .72 * drums + .72 * synth * (1 - .18 * (ts > BAR)) + 1.0 * vox
    return finish(mix, .02, .6), vox

def rise():
    d = 3.6
    N = n_of(d)
    ts = np.arange(N) / SR
    buf = np.zeros((2, N))
    f = np.interp(ts, [0, .8, .85, 3.6], [55, 190, 120, 300])  # moteur
    ph = 2 * np.pi * np.cumsum(f) / SR
    eng = np.tanh(1.5 * sum(np.sin(ph * k) / k for k in range(1, 14)) * (1 + .35 * np.sin(ph / 2)))
    add(buf, filt(eng, 'lowpass', 1800) * np.interp(ts, [0, .1, .75, 1.3, 3.6], [0, .5, .8, .16, .1]), 0, .5)
    add(buf, filt(rng.normal(size=N), 'bandpass', [600, 5000]) * np.interp(ts, [0, .8, 1.1, 3.6], [.1, .55, .12, .7]), 0, .3)
    add(buf, boom(1.2), .8, .9)
    add(buf, kick(), .8, .8)
    s = np.interp(ts, [.8, 3.6], [57, 81])  # montée sur deux octaves
    p2 = 2 * np.pi * np.cumsum(hz(s)) / SR
    trem = .55 + .45 * np.sign(np.sin(2 * np.pi * ts / (BEAT / 2)))
    add(buf, sum(np.sin(p2 * k) / k for k in range(1, 10)) * trem * np.clip((ts - .8) / 2.8, 0, 1), 0, .30)
    add(buf, crowd(2.7)[::-1].copy(), .9, .5)
    return finish(buf, .005, .05)

def finish(x, fi, fo):
    n = x.shape[1]
    x = np.tanh(x / np.percentile(np.abs(x), 99.7) * 1.05)
    x[:, :n_of(fi)] *= np.linspace(.0 if fi > .01 else .5, 1, n_of(fi)) if fi <= .01 else 1
    x[:, -n_of(fo):] *= np.linspace(1, 0, n_of(fo)) ** 1.5
    return x * .8

def save(name, x, work):
    wav, ogg = (os.path.abspath(f) for f in (os.path.join(work, name + '.wav'), os.path.join(OUT, name + '.ogg')))
    wavfile.write(wav, SR, (np.clip(x, -1, 1).T * 32767).astype(np.int16))
    if os.path.exists(ogg):
        os.remove(ogg)
    subprocess.run([r'C:\Program Files\VideoLAN\VLC\vlc.exe', '-I', 'dummy', '--no-repeat', '--no-loop', wav, '--sout',
        '#transcode{acodec=vorb,ab=128,channels=2,samplerate=44100}:std{access=file,mux=ogg,dst=%s}' % ogg, 'vlc://quit'], timeout=60, check=True)
    trim(ogg)
    print(name, '%.2f s' % (x.shape[1] / SR), os.path.getsize(ogg) // 1024, 'Ko')

if __name__ == '__main__':
    work = sys.argv[1] if len(sys.argv) > 1 else tempfile.mkdtemp()
    song, vox = anthem()
    save('cosmic_goal_rise', rise(), work)
    save('cosmic_goal_anthem', song, work)
    wavfile.write(os.path.join(work, 'voix_seule.wav'), SR, (np.clip(vox / np.abs(vox).max(), -1, 1).T * 30000).astype(np.int16))
