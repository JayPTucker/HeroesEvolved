"""Build every power's signature sounds from scratch: no recordings, only synthesis.

Each power gets one small palette of cues, played by ``sounds/PowerSounds`` whenever one of its actions is used:

* ``cast``    a light move (most presses, skill-tree actives)
* ``heavy``   an ultimate, a class ability or a signature move
* ``charge``  a wind-up that a release finishes (a spear, a skyburst, Critical Mass)
* ``impact``  a power's blow landing on someone (and most free follow-ups)
* ``end``     a held effect let go or dismissed
* ``strike``  a fighting-style blow (only powers with a style)
* ``dodge``   a fighting-style dodge (only powers with a style)

Every power has its own material (fire is filtered noise with crackle, ice is crystalline partials over hiss,
lightning is discharge trains and N-wave thunder (generate-electro-audio.py), water is bubbles and spray, and so on), and the cues of one power share it, so a
fighter can be told by ear. Sonic Resonance, Vibe and Space-Time follow the themes of their existing hand-made cues
(cello and glass; chirp and grit; clockwork), which these never replace.

Writes 48 kHz mono Ogg Vorbis into ``assets/heroesevolved/sounds/power/<power>/<cue>_<n>.ogg``, adds an entry per
cue to ``sounds.json`` and a subtitle per cue to ``en_us.json`` (leaving every other entry as it is).

    py -3 tools/generate-power-audio.py            # everything
    py -3 tools/generate-power-audio.py pyrokinesis cryokinesis

Requires numpy, scipy and soundfile (kept in build/audio-tools: ``pip install --target build/audio-tools``). Without
scipy or soundfile it runs on numpy alone and encodes with ffmpeg (``tools/audio_fallback.py``: the same filters).
"""
from pathlib import Path
import json
import re
import sys
import zlib

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "build" / "audio-tools"))
import numpy as np
try:
    import soundfile as sf
    from scipy.signal import butter, sosfilt, stft, istft, fftconvolve
except ImportError:
    # No scipy or soundfile here: numpy and ffmpeg stand in (the same Butterworth filters, run exactly).
    sys.path.insert(0, str(ROOT / "tools"))
    from audio_fallback import sf, butter, sosfilt, stft, istft, fftconvolve

RATE = 48000
ASSETS = ROOT / "src/main/resources/assets/heroesevolved"
OUT = ASSETS / "sounds/power"
rng = np.random.default_rng(0)

# ---------------------------------------------------------------------------------------------------------------
# Building blocks
# ---------------------------------------------------------------------------------------------------------------


def T(duration):
    return np.arange(int(duration * RATE)) / RATE


def white(n):
    return rng.standard_normal(n)


def pink(n):
    spectrum = np.fft.rfft(rng.standard_normal(n))
    f = np.fft.rfftfreq(n, 1 / RATE)
    spectrum /= np.sqrt(np.maximum(f, 20))
    out = np.fft.irfft(spectrum, n)
    return out / (np.std(out) + 1e-9)


def brown(n):
    out = hp(np.cumsum(rng.standard_normal(n)), 18, 2)
    return out / (np.std(out) + 1e-9)


def _sos(kind, f, order):
    nyq = RATE / 2
    if isinstance(f, (list, tuple)):
        f = [min(max(x, 10), nyq * 0.98) for x in f]
    else:
        f = min(max(f, 10), nyq * 0.98)
    return butter(order, f, kind, fs=RATE, output="sos")


def lp(x, f, order=2):
    return sosfilt(_sos("lowpass", f, order), x)


def hp(x, f, order=2):
    return sosfilt(_sos("highpass", f, order), x)


def bp(x, lo, hi, order=2):
    return sosfilt(_sos("bandpass", [lo, hi], order), x)


def path(t, points):
    """A value that glides geometrically through (time, value) points (values must be positive)."""
    times = [p[0] for p in points]
    values = np.log([p[1] for p in points])
    return np.exp(np.interp(t, times, values))


def sweep(x, centre, width=0.8):
    """Band-pass whose centre (Hz, an array as long as x) moves over time; width is in octaves."""
    n = len(x)
    f, frames, z = stft(x, RATE, nperseg=1024, noverlap=768, boundary="even")
    fc = np.interp(frames, np.arange(n) / RATE, centre)
    octave = np.log2(np.maximum(f[:, None], 1) / fc[None, :])
    z *= np.exp(-0.5 * (octave / width) ** 2)
    _, y = istft(z, RATE, nperseg=1024, noverlap=768, boundary=True)
    y = y[:n]
    return np.pad(y, (0, n - len(y)))


def env(t, attack, decay, start=0.0):
    """Linear attack, exponential decay, silent before start."""
    u = t - start
    return np.where(u < 0, 0, np.minimum(np.maximum(u, 0) / attack, 1) * np.exp(-np.maximum(u - attack, 0) / decay))


def swell(t, peak, end=None, power=2.0):
    """Rises to 1 at peak and falls to 0 at end (the clip's end by default)."""
    end = t[-1] if end is None else end
    rise = np.clip(t / peak, 0, 1) ** power
    fall = np.clip((end - t) / max(end - peak, 1e-3), 0, 1) ** 1.5
    return np.where(t < peak, rise, fall)


def ramp(t, start, end, power=1.0):
    return np.clip((t - start) / max(end - start, 1e-6), 0, 1) ** power


def tone(freq):
    return np.sin(phase(freq))


def phase(freq):
    assert np.ndim(freq) == 1, "pass a frequency per sample"
    return 2 * np.pi * np.cumsum(np.asarray(freq, dtype=float)) / RATE


def saw(freq, harmonics=30, rolloff=1.0):
    freq = np.asarray(freq, dtype=float)
    ph = phase(freq)
    out = np.zeros_like(ph)
    for k in range(1, harmonics + 1):
        mask = (k * freq) < 17000
        out += mask * np.sin(k * ph) / k ** rolloff
    return out * 0.6


def square(freq, harmonics=15):
    freq = np.asarray(freq, dtype=float)
    ph = phase(freq)
    out = np.zeros_like(ph)
    for k in range(1, 2 * harmonics, 2):
        out += ((k * freq) < 17000) * np.sin(k * ph) / k
    return out * 0.7


def thump(t, f0, f1, decay, start=0.0, glide=0.04, attack=0.002, knock=0.35):
    """A pitched body blow: a sine that drops from f0 to f1, with a short mid-range knock so that small
    speakers, which can't play the body, still hear the blow land."""
    u = np.maximum(t - start, 0)
    freq = f1 + (f0 - f1) * np.exp(-u / glide)
    body = tone(freq) * env(t, attack, decay, start)
    if knock:
        body += knock * bp(white(len(t)), 250, 2200) * env(t, .001, .014, start)
    return body


def ring(t, freq, decay, start=0.0, attack=0.001):
    return np.sin(2 * np.pi * freq * np.maximum(t - start, 0)) * env(t, attack, decay, start)


def burst(t, decay, lo=200, hi=12000, start=0.0, attack=0.001):
    return bp(white(len(t)), lo, hi) * env(t, attack, decay, start)


def grains(t, times, kernel_decay, lo, hi, gains=None):
    """Short noise grains at given times: crackle, clicks, pebbles, debris."""
    impulses = np.zeros(len(t))
    for i, at in enumerate(times):
        k = int(at * RATE)
        if 0 <= k < len(t):
            impulses[k] += (gains[i] if gains is not None else rng.exponential(1.0))
    m = int(kernel_decay * RATE * 6) + 8
    kt = np.arange(m) / RATE
    kernel = rng.standard_normal(m) * np.exp(-kt / kernel_decay)
    return bp(fftconvolve(impulses, kernel)[:len(t)], lo, hi)


def poisson(t, rate, start=0.0, end=None):
    """Event times for a (possibly time-varying) rate in events per second."""
    end = t[-1] if end is None else end
    rate = np.broadcast_to(np.asarray(rate, dtype=float), t.shape)
    chance = rate / RATE
    hits = rng.random(len(t)) < chance
    times = t[hits]
    return times[(times >= start) & (times <= end)]


def crackle(t, rate, decay=0.0004, lo=1500, hi=12000, start=0.0, end=None):
    return grains(t, poisson(t, rate, start, end), decay, lo, hi)


def clicks(t, times, freqs, decay=0.012, gains=None):
    """Resonant clicks: each a struck partial (plates, ratchets, clockwork)."""
    out = np.zeros(len(t))
    for i, (at, f) in enumerate(zip(times, freqs)):
        g = gains[i] if gains is not None else 1.0
        out += g * (ring(t, f, decay, at) + 0.5 * ring(t, f * 1.51, decay * 0.6, at))
        out += g * 0.4 * burst(t, 0.0015, f * 0.5, min(f * 3, 16000), at)
    return out


def bubbles(t, rate, fmin, fmax, decay=(0.015, 0.05), rise=(6, 30), start=0.0, end=None):
    """Bubble chirps: a sine that rises as the bubble surfaces."""
    out = np.zeros(len(t))
    for at in poisson(t, rate, start, end):
        f0 = np.exp(rng.uniform(np.log(fmin), np.log(fmax)))
        d = rng.uniform(*decay)
        s = rng.uniform(*rise)
        i0 = int(at * RATE)
        n = min(int(d * 7 * RATE), len(t) - i0)
        if n <= 8:
            continue
        u = np.arange(n) / RATE
        out[i0:i0 + n] += np.sin(2 * np.pi * f0 * (u + 0.5 * s * u * u)) * np.exp(-u / d) * rng.uniform(0.3, 1)
    return out


def tinkles(t, rate, fmin, fmax, decay=(0.05, 0.25), start=0.0, end=None):
    """Glassy struck partials with an inharmonic overtone: ice, glass, sparkle."""
    out = np.zeros(len(t))
    for at in poisson(t, rate, start, end):
        f = np.exp(rng.uniform(np.log(fmin), np.log(fmax)))
        d = rng.uniform(*decay)
        g = rng.uniform(0.25, 1)
        out += g * (ring(t, f, d, at) + 0.35 * ring(t, f * 2.76, d * 0.5, at))
    return out


def bell(t, freq, decay, start=0.0, ratios=(1, 2.01, 2.76, 4.07, 5.4), gains=(1, .5, .4, .25, .15)):
    out = np.zeros(len(t))
    for r, g in zip(ratios, gains):
        out += g * ring(t, freq * r, decay / (1 + 0.6 * (r - 1)), start, 0.002)
    return out


def chorus(t, freq, voices=3, cents=6, vibrato=(5.0, 0.004), partials=(1, .3, .12)):
    """A soft sung or bowed voice: a few detuned copies with vibrato."""
    out = np.zeros(len(t))
    freq = np.broadcast_to(np.asarray(freq, dtype=float), t.shape)
    for v in range(voices):
        detune = 2 ** ((v - (voices - 1) / 2) * cents / 1200)
        vib = 1 + vibrato[1] * np.sin(2 * np.pi * vibrato[0] * t + v * 1.7)
        ph = phase(freq * detune * vib)
        for k, g in enumerate(partials, start=1):
            out += g * np.sin(k * ph)
    return out / voices


def flange(x, depth=0.003, rate=0.7, mix=0.7):
    n = np.arange(len(x))
    delay = (depth * 0.5 * (1 + np.sin(2 * np.pi * rate * n / RATE))) * RATE + 1
    return x + mix * np.interp(n - delay, n, x, left=0)


def flutter(t, rate, depth):
    """Turbulent amplitude: smoothed noise around 1."""
    raw = lp(rng.standard_normal(len(t)), rate, 2)
    raw /= (np.std(raw) + 1e-9)
    return np.clip(1 + depth * raw, 0, None)


def crush(x, hold=6, bits=5):
    held = np.repeat(x[::hold], hold)[:len(x)]
    q = 2 ** bits
    return np.round(held * q) / q


def reverb(x, decay=0.6, mix=0.3, tone=5000, predelay=0.012):
    m = int(decay * 5 * RATE)
    kt = np.arange(m) / RATE
    ir = lp(rng.standard_normal(m), tone) * np.exp(-kt / decay)
    ir = np.concatenate([np.zeros(int(predelay * RATE)), ir])
    wet = fftconvolve(x, ir)[:len(x)]
    wet *= np.std(x) / (np.std(wet) + 1e-9)
    return x * (1 - mix * 0.5) + wet * mix


def echoes(x, taps):
    out = x.copy()
    for delay, gain in taps:
        k = int(delay * RATE)
        if k < len(x):
            out[k:] += x[:-k] * gain
    return out


def master(x, target):
    """Same loudness for every cue: the loudest 100 ms sits at `target` RMS, peaks under -1 dBFS."""
    x = hp(x, 28, 2)
    x = np.nan_to_num(x)
    w = int(0.1 * RATE)
    heard = hp(x, 150, 2) * 0.75 + x * 0.25  # sub-bass counts for little: most speakers can't play it
    sq = np.convolve(heard * heard, np.ones(w) / w, mode="same")
    loudest = np.sqrt(np.max(sq)) + 1e-9
    x = x * (target / loudest)
    x = np.tanh(x * 1.15) / 1.15  # gentle limiting of the few peaks that stick out
    peak = np.max(np.abs(x)) + 1e-9
    if peak > 0.8:
        x *= 0.8 / peak
    fade = min(int(0.03 * RATE), len(x) // 4)
    x[-fade:] *= np.linspace(1, 0, fade) ** 2
    x[:48] *= np.linspace(0, 1, 48)
    return x.astype(np.float32)


def write_ogg(path, samples, ceiling=0.95):
    """Vorbis overshoots on sharp transients: a spark's sub-millisecond jump, mastered to a 0.8 peak, decoded at 1.05
    and clipped. Encode, decode, and scale down until the decoded peak fits under `ceiling`."""
    for _ in range(4):
        sf.write(path, samples, RATE, format="OGG", subtype="VORBIS")
        peak = float(np.max(np.abs(sf.read(path, dtype="float32")[0])))
        if peak <= ceiling:
            return
        samples = (samples * (ceiling * 0.98 / peak)).astype(np.float32)


LOUDNESS = {"cast": 0.21, "heavy": 0.25, "charge": 0.2, "impact": 0.22, "end": 0.17, "strike": 0.17, "dodge": 0.16}

# ---------------------------------------------------------------------------------------------------------------
# Recipes: one function per power, returning {cue: function(k) -> samples}; k is a small pitch factor per variant.
# ---------------------------------------------------------------------------------------------------------------


def cryokinesis():
    def cast(k):
        t = T(.65)
        hiss = sweep(white(len(t)), path(t, [(0, 2400 * k), (.25, 7200 * k), (.6, 5000 * k)]), .7) * env(t, .02, .17)
        frost = crackle(t, 260 * np.exp(-t / .15), .0003, 3000, 12000) * .35
        return reverb(hiss + tinkles(t, 34, 2600 * k, 7800 * k, start=.01, end=.3) * .5 + frost, .35, .25, 9000)

    def heavy(k):
        t = T(1.9)
        groan = lp(saw(path(t, [(0, 62 * k), (1.8, 44 * k)]) * (1 + .03 * np.sin(2 * np.pi * 2.6 * t))), 520) * swell(t, .18, 1.7)
        crack = burst(t, .035, 900, 11000) * 1.6 + thump(t, 110, 38, .35, glide=.06) * 1.2
        shatter = tinkles(t, 140 * np.exp(-t / .3), 1800 * k, 8500 * k, (.08, .5))
        frost = crackle(t, 400 * np.exp(-t / .4), .0004, 2500, 11000) * .4
        return reverb(groan * .6 + crack + shatter * .7 + frost, .9, .4, 8000)

    def charge(k):
        t = T(1.35)
        rise = ramp(t, 0, 1.3, 1.6)
        whistle = sweep(white(len(t)), path(t, [(0, 1600 * k), (1.35, 8200 * k)]), .35) * rise
        sparkle = tinkles(t, 10 + 90 * rise, 2400 * k, 8800 * k, (.04, .18)) * .55
        shimmer = tone(path(t, [(0, 1180 * k), (1.35, 2360 * k)])) * rise * .12
        return reverb(whistle + sparkle + shimmer, .5, .3, 9000)

    def impact(k):
        t = T(.5)
        crack = burst(t, .028, 800, 10000) * 1.4 + thump(t, 300 * k, 120 * k, .05) * .8
        spray = tinkles(t, 90, 2200 * k, 8000 * k, (.04, .2), 0, .16) * .6
        return reverb(crack + spray + crackle(t, 600 * np.exp(-t / .05), .0003, 3000, 12000) * .3, .3, .2, 9000)

    def end(k):
        t = T(.95)
        hiss = sweep(white(len(t)), path(t, [(0, 6400 * k), (.9, 1500 * k)]), .8) * env(t, .05, .32)
        drips = bubbles(t, 7, 1400 * k, 2600 * k, (.01, .03), (8, 20), .15) * .35
        return reverb(hiss + tinkles(t, 14, 1800 * k, 5000 * k, (.08, .35), 0, .6) * .4 + drips, .45, .3, 8000)

    def strike(k):
        t = T(.3)
        swish = sweep(white(len(t)), path(t, [(0, 1500 * k), (.2, 6200 * k)]), .6) * swell(t, .07, .28)
        return swish + tinkles(t, 18, 3000 * k, 7000 * k, (.04, .12), .04, .16) * .45

    def dodge(k):
        t = T(.45)
        scrape = sweep(white(len(t)), path(t, [(0, 2800 * k), (.15, 5200 * k), (.45, 2400 * k)]), .5)
        scrape *= swell(t, .12, .43) * flutter(t, 40, .5)
        return scrape + crackle(t, 220, .0003, 4000, 12000, 0, .3) * .2

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end, strike=strike, dodge=dodge)


def electrokinesis():
    """Real electricity's discharges, arcs and lightning (December 2026): built in generate-electro-audio.py, which
    also makes the power's own events. Its first palette here was a band-passed saw buzz the user heard as cheap."""
    import importlib.util
    sys.modules.setdefault("power_audio", sys.modules[__name__])
    module = sys.modules.get("electro_audio")
    if module is None:
        spec = importlib.util.spec_from_file_location("electro_audio", ROOT / "tools/generate-electro-audio.py")
        module = importlib.util.module_from_spec(spec)
        sys.modules["electro_audio"] = module
        spec.loader.exec_module(module)
    return module.cues()


def flight():
    def cast(k):
        t = T(.85)
        gust = sweep(pink(len(t)), path(t, [(0, 300 * k), (.25, 1600 * k), (.8, 520 * k)]), .9) * swell(t, .24, .82)
        return reverb(gust * flutter(t, 10, .25) + thump(t, 70, 45, .2) * .25, .5, .25, 6000)

    def heavy(k):
        t = T(1.8)
        boom = thump(t, 75, 30, .32, glide=.08) * 1.2 + lp(white(len(t)), 900) * env(t, .002, .08)
        rush = sweep(pink(len(t)), path(t, [(0, 220 * k), (.5, 2600 * k), (1.75, 600 * k)]), 1.0) * swell(t, .4, 1.75)
        return reverb(boom + rush * flutter(t, 12, .3) * 1.2, .8, .35, 6000)

    def charge(k):
        t = T(1.4)
        rise = ramp(t, 0, 1.35, 1.3)
        swirl = sweep(pink(len(t)), path(t, [(0, 200 * k), (1.4, 1700 * k)]), .7)
        swirl *= rise * (1 + .45 * np.sin(phase(path(t, [(0, 3.5), (1.4, 9.0)]))))
        return reverb(swirl, .5, .3, 6000)

    def impact(k):
        t = T(.6)
        slam = thump(t, 95 * k, 35, .16) * 1.2 + lp(white(len(t)), 1500) * env(t, .002, .12)
        return reverb(slam + sweep(pink(len(t)), path(t, [(0, 1200), (.5, 300)]), .8) * env(t, .01, .2) * .5, .45, .3, 5000)

    def end(k):
        t = T(.9)
        return reverb(sweep(pink(len(t)), path(t, [(0, 1300 * k), (.85, 240 * k)]), .9) * env(t, .04, .32), .5, .3, 5000)

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end)


def hydrokinesis():
    def cast(k):
        t = T(.72)
        swish = sweep(pink(len(t)), path(t, [(0, 400 * k), (.2, 2500 * k), (.7, 900 * k)]), .7) * swell(t, .19, .7)
        return reverb(swish + bubbles(t, 45, 400 * k, 1500 * k, start=.05, end=.5) * .45, .4, .28, 7000)

    def heavy(k):
        t = T(2.0)
        build = lp(pink(len(t)), 900) * ramp(t, 0, .35, 2) * (t < .4)
        crash = lp(white(len(t)), 6500) * env(t, .01, .7, .35) * 1.3 + thump(t, 70, 32, .4, .35) * .9
        foam = bubbles(t, 160 * np.exp(-np.maximum(t - .4, 0) / .5) * (t > .4), 300 * k, 2400 * k) * .5
        return reverb(build * .6 + crash + foam, 1.0, .4, 6000)

    def charge(k):
        t = T(1.3)
        rise = ramp(t, 0, 1.25, 1.2)
        gurgle = bubbles(t, 20 + 220 * rise, 280 * k, 1300 * k, (.01, .04))
        swirl = sweep(pink(len(t)), path(t, [(0, 160 * k), (1.3, 650 * k)]), .6) * rise * .6
        return reverb(gurgle * .7 + swirl, .45, .3, 6000)

    def impact(k):
        t = T(.55)
        splash = bp(white(len(t)), 700, 6500) * env(t, .002, .09) * 1.2 + thump(t, 160 * k, 80, .06) * .6
        drops = bubbles(t, 140, 1500 * k, 4200 * k, (.006, .02), (10, 40), 0, .22) * .5
        return reverb(splash + drops, .35, .25, 8000)

    def end(k):
        t = T(.95)
        drain = bubbles(t, 60 * np.exp(-t / .35), 600 * k, 1400 * k, (.015, .05), (2, 8))
        trickle = bp(white(len(t)), 1500, 5000) * env(t, .05, .3) * flutter(t, 30, .8) * .25
        return reverb(drain * .6 + trickle, .5, .3, 7000)

    def strike(k):
        t = T(.3)
        whip = sweep(pink(len(t)), path(t, [(0, 600 * k), (.11, 4200 * k)]), .5) * swell(t, .09, .13)
        crack = bp(white(len(t)), 1000, 6000) * env(t, .0005, .01, .11) * .55
        return whip + crack + bubbles(t, 120, 1800 * k, 4000 * k, (.005, .015), (10, 40), .1, .22) * .4

    def dodge(k):
        t = T(.45)
        slide = sweep(pink(len(t)), path(t, [(0, 500 * k), (.2, 1900 * k), (.45, 900 * k)]), .6) * swell(t, .14, .43)
        return slide + bubbles(t, 50, 600 * k, 1800 * k, start=.05, end=.35) * .35

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end, strike=strike, dodge=dodge)


def _glass_chord(t, k, pitch=1.0, beat=0.7):
    pitch = np.broadcast_to(np.asarray(pitch, dtype=float), t.shape)
    out = np.zeros(len(t))
    for f, g in ((523.25, 1), (784, .7), (1046.5, .5), (1568, .3)):
        out += g * (tone(f * k * pitch) + tone((f * k + beat) * pitch)) * .5
    return out


def invisibility():
    def cast(k):
        t = T(.85)
        chord = _glass_chord(t, k) * env(t, .08, .4)
        ping = bell(t, 2093 * k, .35, .02) * .35
        air = sweep(white(len(t)), path(t, [(0, 3000), (.5, 6000)]), .8) * env(t, .05, .2) * .25
        return reverb(chord * .6 + ping + air, .6, .35, 9000)

    def heavy(k):
        t = T(1.6)
        boom = thump(t, 64, 28, .4, glide=.07) * 1.2 + hp(white(len(t)), 2000) * env(t, .001, .03) * .6
        chord = _glass_chord(t, k, path(t, [(0, .98), (.3, 1.0)])) * swell(t, .12, 1.5) * .8
        return reverb(boom + chord + tinkles(t, 40 * np.exp(-t / .3), 2000 * k, 6000 * k) * .3, .9, .4, 8000)

    def charge(k):
        t = T(1.3)
        rise = ramp(t, 0, 1.25, 1.4)
        chord = _glass_chord(t, k, path(t, [(0, .8), (1.3, 1.0)]), path(t, [(0, .5), (1.3, 6)])) * rise
        return reverb(chord * .8 + sweep(white(len(t)), path(t, [(0, 1500), (1.3, 7000)]), .4) * rise * .2, .6, .35, 9000)

    def impact(k):
        t = T(.45)
        thunk = ring(t, 320 * k, .08) + .6 * ring(t, 640 * k, .05) + .4 * ring(t, 2600 * k, .12)
        return reverb(thunk + lp(white(len(t)), 2000) * env(t, .001, .02) * .8, .35, .25, 9000)

    def end(k):
        t = T(.9)
        chord = _glass_chord(t, k, path(t, [(0, 1.0), (.9, .7)])) * env(t, .01, .35)
        return reverb(chord * .6 + tinkles(t, 18, 2200 * k, 6000 * k, (.05, .2), 0, .5) * .35, .6, .35, 9000)

    def strike(k):
        t = T(.26)
        return thump(t, 180 * k, 90, .05) + ring(t, 1800 * k, .06) * .3 + lp(white(len(t)), 1800) * env(t, .002, .03) * .5

    def dodge(k):
        t = T(.36)
        swoosh = sweep(white(len(t)), path(t, [(0, 1000 * k), (.3, 4200 * k)]), .6) * swell(t, .1, .34)
        return swoosh + _glass_chord(t, k) * env(t, .03, .12) * .3

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end, strike=strike, dodge=dodge)


def matter_assembly():
    def clunk(t, at, k=1.0, size=1.0):
        return (thump(t, 170 * k / size, 110 * k / size, .07 * size, at) +
                .5 * ring(t, 900 * k / size, .15 * size, at) + .3 * ring(t, 1350 * k / size, .1 * size, at) +
                .5 * lp(white(len(t)), 3000) * env(t, .001, .02, at))

    def cast(k):
        t = T(.75)
        times = np.cumsum([.06 * .82 ** i for i in range(10)])
        tick = clicks(t, times, [(1800, 2600, 3400)[i % 3] * k for i in range(10)], .01)
        return reverb(tick * .5 + clunk(t, times[-1] + .05, k), .35, .25, 8000)

    def heavy(k):
        t = T(1.65)
        times = np.sort(rng.uniform(0, .6, 30))
        cascade = clicks(t, times, rng.uniform(1500, 4200, 30) * k, .012) * .4
        locks = sum(clunk(t, at, k, s) for at, s in ((.25, 1.1), (.45, 1.25), (.62, 1.5)))
        boom = thump(t, 60, 32, .5, .64, .06) * 1.1
        return reverb(cascade + locks * .7 + boom, .8, .35, 7000)

    def charge(k):
        t = T(1.25)
        times, at, gap = [], 0.0, .12
        while at < 1.2:
            times.append(at)
            at += gap
            gap = max(gap * .9, .022)
        freqs = path(np.array(times), [(0, 1400 * k), (1.2, 3800 * k)])
        return reverb(clicks(t, times, freqs, .009, np.linspace(.4, 1, len(times))) * .7, .3, .25, 8000)

    def impact(k):
        t = T(.42)
        hit = burst(t, .02, 600, 9000) + ring(t, 2400 * k, .1) * .5 + ring(t, 3700 * k, .08) * .35 + thump(t, 200, 90, .05)
        return reverb(hit, .3, .2, 8000)

    def end(k):
        t = T(.85)
        times = np.cumsum([.03 * 1.22 ** i for i in range(9)])
        tick = clicks(t, times, rng.uniform(1300, 3000, 9) * k, .01, np.linspace(1, .3, 9))
        crumble = crackle(t, 260 * np.exp(-t / .3), .002, 300, 2500) * .5
        return reverb(tick * .5 + crumble, .4, .25, 6000)

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end)


C5, E5, G5 = 523.25, 659.25, 783.99


def empathic_mimicry():
    def note(t, f, at, decay):
        return chorus(t, f) * env(t, .03, decay, at)

    def cast(k):
        t = T(1.0)
        arp = sum(note(t, f * k, at, .32) for f, at in ((C5, 0), (E5, .07), (G5, .14)))
        return reverb(echoes(arp * .5, [(.18, .4), (.36, .2)]), .6, .35, 8000)

    def heavy(k):
        t = T(1.8)
        chord = sum(chorus(t, f * k) * g for f, g in ((261.6, 1), (392, .8), (C5, .7), (E5, .5), (G5, .4))) * swell(t, .32, 1.75)
        sparkle = tinkles(t, 30, 1800 * k, 5200 * k, (.1, .4), .2, 1.3) * .2
        return reverb(echoes(chord * .35, [(.2, .35)]) + sparkle, 1.0, .45, 8000)

    def charge(k):
        t = T(1.3)
        glide = path(t, [(0, .8), (1.3, 1.0)])
        chord = sum(chorus(t, f * k * glide) * g for f, g in ((C5, 1), (E5, .7), (G5, .5)))
        return reverb(chord * ramp(t, 0, 1.25, 1.6) * .4, .6, .35, 8000)

    def impact(k):
        t = T(.55)
        hit = bell(t, 1046.5 * k, .35) + bell(t, 1318.5 * k, .3) * .6
        return reverb(echoes(hit * .5, [(.12, .35)]), .4, .3, 9000)

    def end(k):
        t = T(1.0)
        arp = sum(note(t, f * k, at, .3) for f, at in ((G5, 0), (E5, .09), (C5, .18)))
        return reverb(echoes(arp * .45, [(.2, .35), (.4, .15)]), .6, .35, 7000)

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end)


def phasing():
    def warble(t, freq):
        freq = np.broadcast_to(np.asarray(freq, dtype=float), t.shape)
        return sum(tone(freq * d) for d in (1, 1.012, .988)) / 3

    def cast(k):
        t = T(.75)
        ghost = warble(t, path(t, [(0, 420 * k), (.7, 240 * k)])) * swell(t, .12, .7) * .5
        air = flange(bp(white(len(t)), 500, 3200), .004, 1.3) * swell(t, .15, .7) * .5
        return reverb(ghost + air, .6, .35, 6000)

    def heavy(k):
        t = T(1.6)
        dense = thump(t, 58 * k, 27, .5, glide=.07) * 1.3 + lp(white(len(t)), 400) * env(t, .002, .1)
        crunch = crackle(t, 500 * np.exp(-t / .25), .002, 300, 2600) * .6
        return reverb(dense + crunch + flange(warble(t, 110 * k), .004, .5) * env(t, .1, .4) * .3, .8, .35, 4000)

    def charge(k):
        t = T(1.3)
        rise = ramp(t, 0, 1.25, 1.3)
        ghost = flange(warble(t, path(t, [(0, 150 * k), (1.3, 470 * k)])), .006, path(t, [(0, .5), (1.3, 3)]).mean())
        return reverb(ghost * rise * .6 + flange(bp(white(len(t)), 400, 2500), .005, 1.0) * rise * .3, .6, .35, 6000)

    def impact(k):
        t = T(.45)
        return reverb(thump(t, 115 * k, 48, .1) * 1.2 + lp(white(len(t)), 700) * env(t, .001, .05) * .7, .3, .2, 4000)

    def end(k):
        t = T(.8)
        ghost = warble(t, path(t, [(0, 500 * k), (.7, 180 * k)])) * env(t, .02, .3) * .5
        return reverb(ghost + thump(t, 300 * k, 100, .03, .62) * .6, .5, .35, 6000)

    def strike(k):
        t = T(.3)
        whoosh = flange(sweep(white(len(t)), path(t, [(0, 600 * k), (.2, 2600 * k)]), .6), .003, 2) * swell(t, .08, .2) * .7
        return whoosh + thump(t, 130 * k, 60, .05, .09)

    def dodge(k):
        t = T(.45)
        return flange(sweep(white(len(t)), path(t, [(0, 500 * k), (.2, 2400 * k), (.45, 900 * k)]), .6), .004, 1.6) * swell(t, .14, .43)

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end, strike=strike, dodge=dodge)


def pyrokinesis():
    def roar(t, cutoff):
        body = lp(brown(len(t)) * .6 + pink(len(t)) * .4, cutoff)
        return body * flutter(t, 14, .5)

    def cast(k):
        t = T(.72)
        whoosh = sweep(pink(len(t)), path(t, [(0, 250 * k), (.15, 1400 * k), (.7, 600 * k)]), 1.0) * swell(t, .14, .7)
        return reverb(whoosh * flutter(t, 18, .35) + crackle(t, 160 * np.exp(-t / .3), .0006, 1500, 8000) * .5 +
                      roar(t, 300) * env(t, .03, .2) * .4, .4, .25, 6000)

    def heavy(k):
        t = T(2.0)
        fire = roar(t, 950 * k) * swell(t, .25, 1.95) * 1.2
        pop = thump(t, 85, 38, .3, glide=.06)
        return reverb(fire + pop + crackle(t, 240, .0007, 1200, 8000) * .55 * swell(t, .2, 1.9), .8, .35, 5000)

    def charge(k):
        t = T(1.4)
        rise = ramp(t, 0, 1.35, 1.4)
        body = sweep(pink(len(t)) * flutter(t, 14, .5), path(t, [(0, 260 * k), (1.4, 1900 * k)]), 1.1) * rise
        return reverb(body + crackle(t, 20 + 380 * rise, .0006, 1500, 8000) * .5 * rise, .5, .3, 6000)

    def impact(k):
        t = T(.55)
        blast = thump(t, 105 * k, 45, .1) + lp(white(len(t)), 3600) * env(t, .003, .12) * 1.1
        return reverb(blast + crackle(t, 700 * np.exp(-t / .1), .0006, 1500, 9000) * .6, .4, .25, 6000)

    def end(k):
        t = T(.62)
        snuff = sweep(pink(len(t)), path(t, [(0, 1500 * k), (.6, 280 * k)]), .9) * env(t, .01, .18)
        return reverb(snuff + hp(white(len(t)), 4000) * env(t, .003, .05) * .3 + crackle(t, 40, .0006, 1500, 7000, 0, .4) * .4, .35, .25, 6000)

    def strike(k):
        t = T(.3)
        whoosh = sweep(pink(len(t)), path(t, [(0, 420 * k), (.14, 1900 * k)]), .8) * swell(t, .08, .2)
        return whoosh * flutter(t, 25, .3) + thump(t, 200 * k, 80, .03, .1) * .7 + crackle(t, 200, .0005, 2000, 8000, .08, .28) * .3

    def dodge(k):
        t = T(.4)
        jet = bp(pink(len(t)), 320, 2600) * (1 + .5 * np.sin(2 * np.pi * 34 * t)) * env(t, .01, .16)
        return jet + roar(t, 250) * env(t, .01, .12) * .5

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end, strike=strike, dodge=dodge)


def quake():
    def rumble(t, cutoff=180):
        grind = bp(brown(len(t)), 180, 1400) * .35
        return (lp(brown(len(t)), cutoff) + grind) * flutter(t, 7, .6)

    def cast(k):
        t = T(.8)
        return reverb(thump(t, 72 * k, 34, .22, glide=.05) * 1.2 + rumble(t) * env(t, .02, .33) +
                      crackle(t, 50 * np.exp(-t / .2), .002, 400, 3200) * .5, .5, .3, 4000)

    def heavy(k):
        t = T(2.3)
        quake_ = rumble(t, 150) * swell(t, .12, 2.25) * 1.6 + thump(t, 60 * k, 26, .6, glide=.1) * 1.2
        cracks = crackle(t, 18, .004, 400, 4000, .05, 1.6) * .7
        return reverb(quake_ + cracks, 1.0, .35, 3000)

    def charge(k):
        t = T(1.4)
        rise = ramp(t, 0, 1.35, 1.3)
        drone = tone(path(t, [(0, 30 * k), (1.4, 62 * k)])) * .7 + rumble(t, 220)
        return reverb(drone * rise + crackle(t, 5 + 70 * rise, .002, 400, 3500) * .5 * rise, .6, .3, 3500)

    def impact(k):
        t = T(.55)
        rock = bp(white(len(t)), 300, 5000) * env(t, .001, .05) * 1.2 + thump(t, 125 * k, 50, .12) * 1.1
        return reverb(rock + crackle(t, 120 * np.exp(-t / .12), .002, 500, 4000) * .6, .4, .25, 4000)

    def end(k):
        t = T(.9)
        return reverb(rumble(t) * env(t, .02, .35) + crackle(t, 18, .002, 600, 3500, 0, .7) * .5, .5, .3, 3500)

    def strike(k):
        t = T(.3)
        return thump(t, 92 * k, 45, .07) * 1.2 + lp(white(len(t)), 1200) * env(t, .002, .04) * .6

    def dodge(k):
        t = T(.4)
        scrape = bp(white(len(t)), 420, 2600) * flutter(t, 28, .8) * swell(t, .08, .38)
        return scrape + thump(t, 80, 40, .06) * .5

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end, strike=strike, dodge=dodge)


def radiation():
    def geiger(t, rate, start=0.0, end=None):
        return grains(t, poisson(t, rate, start, end), .00015, 2000, 12000)

    def hum(t, freq):
        freq = np.broadcast_to(np.asarray(freq, dtype=float), t.shape)
        return (tone(freq) + .5 * tone(freq * 2) + .3 * tone(freq * 3) + .15 * square(freq * 4, 4)) * .5

    def cast(k):
        t = T(.72)
        glow = sweep(pink(len(t)), path(t, [(0, 300 * k), (.3, 1200 * k), (.7, 500 * k)]), .7) * swell(t, .2, .7) * .6
        return reverb(geiger(t, 90 * np.exp(-t / .3)) * .6 + hum(t, 60 * k) * swell(t, .15, .7) * .5 + glow, .45, .3, 7000)

    def heavy(k):
        t = T(2.0)
        boom = thump(t, 62, 26, .5, glide=.08) * 1.3 + lp(brown(len(t)), 650) * swell(t, .15, 1.95) * flutter(t, 10, .5)
        return reverb(boom + geiger(t, 260 * swell(t, .1, 1.9)) * .5 + hum(t, 50 * k) * swell(t, .1, 1.9) * .6, 1.0, .4, 5000)

    def charge(k):
        t = T(1.4)
        rise = ramp(t, 0, 1.35, 1.3)
        return reverb(hum(t, path(t, [(0, 45 * k), (1.4, 112 * k)])) * rise * .7 + geiger(t, 8 + 360 * rise) * .55, .5, .3, 7000)

    def impact(k):
        t = T(.5)
        return reverb(hum(t, 120 * k) * env(t, .002, .07) + geiger(t, 400, 0, .16) * .6 + thump(t, 110, 50, .07) * .8, .3, .25, 8000)

    def end(k):
        t = T(.9)
        return reverb(hum(t, path(t, [(0, 110 * k), (.85, 40 * k)])) * env(t, .02, .35) * .7 + geiger(t, 140 * np.exp(-t / .3)) * .5, .5, .3, 7000)

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end)


def regeneration():
    def beat(t, at, k=1.0, gain=1.0):
        return gain * lp(thump(t, 62 * k, 44, .07, at, .03, knock=.6) + .7 * thump(t, 72 * k, 50, .06, at + .18, .03, knock=.6), 700)

    def pad(t, k):
        return sum(chorus(t, f * k, 3, 8, (4.5, .003), (1, .25)) * g for f, g in ((220, 1), (277.2, .7), (329.6, .6)))

    def cast(k):
        t = T(.9)
        return reverb(beat(t, 0, k, 1.4) + pad(t, k) * swell(t, .2, .88) * .35 +
                      tinkles(t, 16, 2500 * k, 6000 * k, (.06, .25), .1, .55) * .15, .5, .35, 6000)

    def heavy(k):
        t = T(1.7)
        whoosh = sweep(pink(len(t)), path(t, [(0, 300), (.6, 1400), (1.6, 500)]), .9) * swell(t, .55, 1.6) * .4
        return reverb(beat(t, 0, k, 1.6) + beat(t, .55, k, 1.8) + pad(t, k) * swell(t, .45, 1.65) * .5 + whoosh, .8, .4, 5000)

    def charge(k):
        t = T(1.4)
        times = [0, .45, .8, 1.07, 1.27]
        return reverb(sum(beat(t, at, k, .8 + .25 * i) for i, at in enumerate(times)) + pad(t, k * path(t, [(0, .9), (1.4, 1.0)])) * ramp(t, 0, 1.3, 1.5) * .3, .5, .3, 5000)

    def impact(k):
        t = T(.4)
        wet = thump(t, 92 * k, 40, .06) * 1.2 + lp(white(len(t)), 600) * env(t, .003, .05) + bp(white(len(t)), 400, 1200) * env(t, .004, .03) * .5
        return reverb(wet, .25, .2, 4000)

    def end(k):
        t = T(.8)
        exhale = sweep(pink(len(t)), path(t, [(0, 1500 * k), (.75, 320 * k)]), .9) * env(t, .06, .25) * .6
        return reverb(exhale + pad(t, k) * env(t, .02, .3) * .3, .5, .35, 5000)

    def strike(k):
        t = T(.25)
        return thump(t, 112 * k, 55, .05) * 1.2 + lp(white(len(t)), 900) * env(t, .002, .03) * .7

    def dodge(k):
        t = T(.35)
        return sweep(pink(len(t)), path(t, [(0, 260 * k), (.2, 950 * k)]), .7) * swell(t, .1, .33) + bp(white(len(t)), 800, 3000) * env(t, .002, .03, .2) * .3

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end, strike=strike, dodge=dodge)


def shapeshifting():
    def ripple(t, start, end, count, f0, f1, decel=False):
        u = np.linspace(0, 1, count) ** (1.6 if decel else .65)
        times = start + (end - start) * u + rng.normal(0, .004, count)
        freqs = path(np.linspace(0, 1, count), [(0, f0), (1, f1)]) * rng.uniform(.92, 1.08, count)
        return clicks(t, times, freqs, .014, rng.uniform(.4, 1, count))

    def slither(t, peak, end):
        return bp(white(len(t)), 2000, 6500) * swell(t, peak, end) * flutter(t, 60, .6)

    def cast(k):
        t = T(.8)
        return reverb(ripple(t, 0, .4, 24, 2400 * k, 4800 * k) * .45 + slither(t, .2, .5) * .25 +
                      (ring(t, 880 * k, .22, .42) + .6 * ring(t, 1320 * k, .16, .42)) * .35, .45, .3, 8000)

    def heavy(k):
        t = T(1.7)
        growl = bp(saw(72 * k * (1 + .02 * np.sin(2 * np.pi * 3 * t))), 300, 1500) * (1 + .5 * np.sin(2 * np.pi * 21 * t)) * swell(t, .3, 1.2)
        brass = sum(ring(t, f * k, .5, .7) * g for f, g in ((440, 1), (660, .7), (880, .5)))
        return reverb(growl * .5 + ripple(t, 0, .7, 60, 1800 * k, 5200 * k) * .4 + brass * .4, .8, .35, 7000)

    def charge(k):
        t = T(1.3)
        rise = ramp(t, 0, 1.25, 1.2)
        return reverb(ripple(t, 0, 1.25, 45, 2000 * k, 5200 * k) * .4 + slither(t, 1.2, 1.3) * .3 * rise, .4, .3, 8000)

    def impact(k):
        t = T(.45)
        clank = ring(t, 700 * k, .12) + .7 * ring(t, 1050 * k, .1) + .5 * ring(t, 1900 * k, .08)
        return reverb(clank * .6 + thump(t, 150, 70, .05) + burst(t, .01, 1000, 8000) * .5, .3, .25, 8000)

    def end(k):
        t = T(.8)
        return reverb(ripple(t, 0, .5, 20, 4200 * k, 2000 * k, True) * .45 + clicks(t, [.58], [1200 * k], .03) * .6, .45, .3, 7000)

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end)


def sonic_resonance():
    def cello(t, freq, brightness=1.0):
        partials = tuple((1 / n) * brightness ** (n - 1) for n in range(1, 9))
        bow = bp(white(len(t)), 800, 4000) * .04
        return chorus(t, freq, 2, 4, (5.5, .005), partials) + bow

    def glass(t, freqs, decay, start=0.0):
        return sum(ring(t, f, decay, start) * g for f, g in zip(freqs, (1, .6, .4)))

    def cast(k):
        t = T(.85)
        note = (cello(t, 220 * k) + .5 * cello(t, 330 * k)) * swell(t, .06, .8) * .35
        return reverb(note + glass(t, (1760 * k, 2640 * k, 3520 * k), .4, .03) * .25, .7, .4, 9000)

    def heavy(k):
        t = T(1.8)
        chord = sum(cello(t, f * k) * g for f, g in ((110, 1), (164.8, .8), (220, .7))) * swell(t, .25, 1.75) * .35
        shimmer = tinkles(t, 26, 2000 * k, 6000 * k, (.15, .5), .1, 1.3) * .2
        return reverb(chord + shimmer + thump(t, 90, 40, .15) * .6, 1.0, .45, 8000)

    def charge(k):
        t = T(1.4)
        rise = ramp(t, 0, 1.35, 1.3)
        return reverb(cello(t, 220 * k * path(t, [(0, .97), (1.4, 1.0)]), .6 + .4 * rise.mean()) * rise * .4, .7, .4, 8000)

    def impact(k):
        t = T(.5)
        return reverb(glass(t, (1320 * k, 1980 * k, 2970 * k), .2) * .5 + thump(t, 160, 80, .04) * .6, .45, .35, 9000)

    def end(k):
        t = T(.9)
        fall = glass(t, (1760 * k, 2640 * k), .3) * .3 + sweep(white(len(t)), path(t, [(0, 4000), (.85, 900)]), .7) * env(t, .05, .3) * .4
        return reverb(fall + cello(t, path(t, [(0, 220 * k), (.9, 196 * k)])) * env(t, .02, .3) * .25, .7, .4, 8000)

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end)


def superspeed():
    def whine(t, points):
        return tone(path(t, points))

    def cast(k):
        t = T(.42)
        zip_ = sweep(white(len(t)), path(t, [(0, 700 * k), (.12, 6500 * k), (.4, 2500 * k)]), .5) * swell(t, .07, .4)
        return zip_ + whine(t, [(0, 900 * k), (.4, 300 * k)]) * env(t, .005, .12) * .15 + crackle(t, 500 * np.exp(-t / .08), .0003, 2500, 12000) * .4

    def heavy(k):
        t = T(1.4)
        crack = white(len(t)) * env(t, .0005, .01) * 1.8 + thump(t, 110, 40, .2) * .8
        rush = sweep(pink(len(t)), path(t, [(0, 4000), (1.35, 300)]), .9) * env(t, .01, .45) * 1.1
        return reverb(crack + rush + crackle(t, 700 * np.exp(-t / .3), .0004, 2000, 12000) * .5, .7, .3, 7000)

    def charge(k):
        t = T(1.3)
        rise = ramp(t, 0, 1.25, 1.3)
        return reverb(whine(t, [(0, 300 * k), (1.3, 2400 * k)]) * rise * .3 + crackle(t, 40 + 700 * rise, .0003, 2500, 12000) * .45 * rise +
                      sweep(pink(len(t)), path(t, [(0, 400), (1.3, 3000)]), .7) * rise * .6, .4, .25, 8000)

    def impact(k):
        t = T(.4)
        return thump(t, 122 * k, 50, .07) * 1.2 + hp(white(len(t)), 3000) * env(t, .0005, .008) * .35 + crackle(t, 900 * np.exp(-t / .05), .0003, 2500, 10000) * .35

    def end(k):
        t = T(.7)
        return reverb(sweep(pink(len(t)), path(t, [(0, 3000 * k), (.65, 300 * k)]), .8) * env(t, .01, .25) + whine(t, [(0, 1600 * k), (.7, 200 * k)]) * env(t, .01, .2) * .15, .4, .25, 7000)

    def strike(k):
        t = T(.28)
        blows = sum(thump(t, 130 * k, 60, .03, at) for at in (0, .05, .1))
        return blows + sweep(white(len(t)), path(t, [(0, 1500), (.15, 7000)]), .5) * swell(t, .05, .2) * .4

    def dodge(k):
        t = T(.3)
        return sweep(white(len(t)), path(t, [(0, 800 * k), (.1, 7200 * k), (.3, 3000 * k)]), .45) * swell(t, .05, .29) + crackle(t, 400, .0003, 2500, 12000, 0, .15) * .3

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end, strike=strike, dodge=dodge)


PENTA = (880, 990, 1110, 1320, 1480, 1760, 1980, 2220, 2640)


def telekinesis():
    def thrum(t, freq):
        freq = np.broadcast_to(np.asarray(freq, dtype=float), t.shape)
        return (tone(freq + 3 * np.sin(2 * np.pi * 2.2 * t)) + .5 * tone(freq * 2.005)) * (1 + .3 * np.sin(2 * np.pi * 3 * t))

    def cast(k):
        t = T(.8)
        pull = lp(pink(len(t)), 1300) * ramp(t, 0, .32, 2.5) * (t < .34)
        return reverb(pull * .9 + thrum(t, 66 * k) * swell(t, .3, .78) * .45 +
                      sweep(white(len(t)), path(t, [(0, 1600), (.8, 500)]), .8) * env(t, .01, .2, .33) * .4, .6, .35, 5000)

    def heavy(k):
        t = T(1.8)
        suck = sweep(pink(len(t)), path(t, [(0, 200 * k), (.62, 3200 * k)]), .8) * ramp(t, 0, .62, 2.2) * (t < .62)
        boom = thump(t, 62, 25, .5, .65, .07) * 1.4 + lp(white(len(t)), 2500) * env(t, .001, .1, .65)
        return reverb(suck + boom, .9, .4, 5000)

    def charge(k):
        t = T(1.4)
        rise = ramp(t, 0, 1.35, 1.3)
        return reverb(thrum(t, path(t, [(0, 50 * k), (1.4, 110 * k)])) * rise * .6 + sweep(pink(len(t)), path(t, [(0, 300), (1.4, 1200)]), .6) * rise * .4, .6, .35, 5000)

    def impact(k):
        t = T(.45)
        return reverb(thump(t, 100 * k, 40, .1) * 1.3 + lp(white(len(t)), 1500) * env(t, .002, .05) * .8, .35, .25, 4000)

    def end(k):
        t = T(.8)
        return reverb(sweep(pink(len(t)), path(t, [(0, 1500 * k), (.75, 200 * k)]), .8) * env(t, .02, .25) + thrum(t, path(t, [(0, 90 * k), (.8, 45 * k)])) * env(t, .02, .3) * .35, .5, .3, 5000)

    def strike(k):
        t = T(.25)
        return thump(t, 140 * k, 70, .04) * 1.2 + lp(white(len(t)), 1500) * env(t, .002, .03) * .6

    def dodge(k):
        t = T(.36)
        return flange(sweep(pink(len(t)), path(t, [(0, 400 * k), (.3, 1500 * k)]), .7), .005, .8) * swell(t, .1, .34)

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end, strike=strike, dodge=dodge)


def telepathy():
    def whisper(t, gain_env):
        syllables = np.clip(np.sin(phase(6.5 + 2 * lp(rng.standard_normal(len(t)), 2) * 3)), 0, None) ** 2
        f1 = 700 + 200 * np.sin(2 * np.pi * 1.3 * t)
        voice = sweep(white(len(t)), f1, .35) + .6 * sweep(white(len(t)), f1 * 2.6, .3)
        return voice * syllables * gain_env

    def cast(k):
        t = T(1.0)
        return reverb(bell(t, 880 * k, .9) * .35 + whisper(t, swell(t, .3, .95)) * .5, 1.0, .5, 8000)

    def heavy(k):
        t = T(1.9)
        cluster = sum(tone(f * k * (1 + .006 * np.sin(2 * np.pi * (4 + i) * t))) for i, f in enumerate((440, 466.2, 523.3, 554.4)))
        return reverb(cluster * swell(t, .7, 1.85) * .25 + whisper(t, swell(t, .5, 1.85)) * .7 + tone(np.full(len(t), 55 * k)) * swell(t, .4, 1.85) * .4, 1.3, .55, 7000)

    def charge(k):
        t = T(1.4)
        rise = ramp(t, 0, 1.35, 1.4)
        return reverb(whisper(t, rise) * .7 + tone(path(t, [(0, 300 * k), (1.4, 900 * k)])) * rise * .15, 1.0, .5, 8000)

    def impact(k):
        t = T(.5)
        return reverb((bell(t, 1244.5 * k, .35) + bell(t, 1318.5 * k, .3)) * .35 + hp(white(len(t)), 3000) * env(t, .001, .02) * .15, .7, .45, 9000)

    def end(k):
        t = T(.9)
        return reverb(bell(t, 440 * k, .7) * .35 + whisper(t, env(t, .02, .3)) * .4, 1.0, .5, 7000)

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end)


def time_manipulation():
    def tick(t, at, f):
        return clicks(t, [at], [f], .007) + .3 * lp(white(len(t)), 6000) * env(t, .0005, .003, at)

    def reverse_swell(t, until):
        return sweep(pink(len(t)), path(t, [(0, 400), (until, 3000)]), .8) * ramp(t, 0, until, 2.5) * (t < until)

    def cast(k):
        t = T(.8)
        ticks = sum(tick(t, at, f * k) for at, f in ((0, 3500), (.12, 2400), (.24, 3500)))
        return reverb(ticks * .5 + reverse_swell(t, .5) * .4 + bell(t, 1568 * k, .4, .5) * .3, .6, .35, 8000)

    def heavy(k):
        t = T(1.8)
        toll = bell(t, 392 * k, 1.5, .55, (1, 2, 2.4, 3, 4.2), (1, .6, .5, .3, .2))
        return reverb(reverse_swell(t, .55) * .7 + toll * .6 + sum(tick(t, .55 + i * .25, 3000 * k) for i in range(4)) * .3, 1.1, .45, 7000)

    def charge(k):
        t = T(1.3)
        times, at, gap = [], 0.0, .2
        while at < 1.25:
            times.append(at)
            at += gap
            gap = max(gap * .85, .03)
        ticks = sum(tick(t, a, (3500 if i % 2 == 0 else 2400) * k) for i, a in enumerate(times))
        return reverb(ticks * .5 + tone(path(t, [(0, 400 * k), (1.3, 1200 * k)])) * ramp(t, 0, 1.25, 1.5) * .12, .5, .3, 8000)

    def impact(k):
        t = T(.45)
        return reverb(tick(t, 0, 3800 * k) + burst(t, .02, 1500, 9000) * .5 + bell(t, 2349 * k, .2) * .3, .4, .3, 9000)

    def end(k):
        t = T(.9)
        times = np.cumsum([0, .08, .11, .15, .21, .3])
        return reverb(sum(tick(t, a, 3000 * k) * (1 - i * .12) for i, a in enumerate(times)) * .5 +
                      tone(path(t, [(0, 1100 * k), (.9, 300 * k)])) * env(t, .01, .3) * .1, .6, .35, 8000)

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end)


def vibe():
    def chirp(t, start, end, time, vibrato=0):
        frequency = end + (start - end) * np.exp(-t / time) + vibrato * np.sin(2 * np.pi * 11 * t)
        return np.sin(2 * np.pi * np.cumsum(frequency) / RATE)

    def grit(t):
        noise = rng.normal(0, 1, t.size)
        soft = np.convolve(noise, np.ones(21) / 21, mode="same")
        return soft * np.sin(t * np.pi * 2 * 32) + .12 * noise

    def tail(t, attack, decay):
        return np.minimum(t / attack, 1) * np.exp(-t / decay)

    def space(x):
        return echoes(x, [(.027, .16), (.049, .10), (.088, -.06)])

    def cast(k):
        t = T(.55)
        return space(.55 * chirp(t, 300 * k, 90 * k, .05) * tail(t, .008, .11) + .25 * chirp(t, 900 * k, 260 * k, .07, 14) * tail(t, .01, .09) + .2 * grit(t) * tail(t, .006, .1))

    def heavy(k):
        t = T(1.4)
        return space(.55 * chirp(t, 130 * k, 34 * k, .14, 4) * tail(t, .02, .45) + .3 * chirp(t, 520 * k, 90 * k, .2, 30) * tail(t, .02, .35) + .28 * grit(t) * tail(t, .012, .4))

    def charge(k):
        t = T(1.2)
        rise = ramp(t, 0, 1.15, 1.3)
        return space(.4 * chirp(t, 60 * k, 210 * k, .5, 4 + 20 * rise.mean()) * rise + .3 * chirp(t, 400 * k, 820 * k, .45, 18) * rise * .6 + .18 * grit(t) * rise)

    def impact(k):
        t = T(.4)
        return space(.6 * chirp(t, 220 * k, 58 * k, .03) * tail(t, .004, .08) + .25 * grit(t) * tail(t, .004, .07))

    def end(k):
        t = T(.6)
        return space(.5 * chirp(t, 600 * k, 80 * k, .06, 10) * tail(t, .012, .14) + .2 * grit(t) * tail(t, .008, .12))

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end)


def power_amplification():
    """Ando's red lightning and the Supercharge: an amplifier's growl. Electrokinesis is a clean saw buzz; this is a
    square-ish hum driven into soft clipping (warmer, lower, dirtier), with a rising "power-up" whine for anything it
    winds up or hands to someone, and crackle that is bit-crushed so it sounds overloaded rather than crisp. Made from
    scratch: the reference library has no amplifier sound, and nothing in it was used."""

    def growl(t, freq, drive=2.2):
        ph = phase(freq)
        raw = np.sin(ph) + .45 * np.sin(2 * ph + .3) + .3 * np.sign(np.sin(ph)) * .5
        return bp(np.tanh(raw * drive) / np.tanh(drive), 90, 5200)

    def whine(t, freq):
        ph = phase(freq)
        return np.sin(ph) * .6 + np.sin(2 * ph) * .25 + np.sin(3 * ph) * .12

    def grit(t, rate, lo=1800, hi=11000):
        # Crushed at full scale, then put back: quiet crackle would otherwise round away to silence.
        raw = crackle(t, rate, .0004, lo, hi)
        scale = np.max(np.abs(raw)) + 1e-9
        return crush(raw / scale, 4, 6) * scale

    def cast(k):
        t = T(.6)
        surge = growl(t, path(t, [(0, 85 * k), (.12, 175 * k), (.55, 120 * k)])) * env(t, .006, .14)
        lift = sweep(white(len(t)), path(t, [(0, 700 * k), (.18, 5200 * k)]), .5) * swell(t, .06, .3) * .45
        spark = grit(t, 800 * np.exp(-t / .13)) * .45
        return reverb(surge * 1.2 + lift + spark, .3, .22, 8500)

    def heavy(k):
        t = T(2.4)
        crack = white(len(t)) * env(t, .0006, .02) * 1.8 + bp(white(len(t)), 700, 8000) * env(t, .002, .08)
        hum = growl(t, np.full(len(t), 55 * k), 3) * env(t, .01, .9) * flutter(t, 7, .6) * 1.1
        rise = whine(t, path(t, [(0, 220 * k), (.7, 520 * k), (2.3, 440 * k)])) * swell(t, .5, 2.2) * .35
        sub = thump(t, 70 * k, 38 * k, .5, knock=.4)
        spark = grit(t, 1300 * np.exp(-t / .3), 1400, 12000) * .7
        return reverb(crack + hum + rise + sub + spark, 1.15, .4, 6500)

    def charge(k):
        t = T(1.4)
        up = ramp(t, 0, 1.35, 1.5)
        hum = growl(t, path(t, [(0, 48 * k), (1.4, 150 * k)]), 1.6 + 1.6 * up)
        hum *= (1 + .55 * np.sin(phase(path(t, [(0, 4), (1.4, 26)])))) * (.35 + .65 * up)
        pitch = whine(t, path(t, [(0, 170 * k), (1.4, 1150 * k)])) * up ** 1.3 * .4
        return reverb(hum + pitch + grit(t, 30 + 900 * up) * .55 * up, .35, .25, 8500)

    def impact(k):
        t = T(.45)
        snap = hp(white(len(t)), 2200) * env(t, .0005, .012) * .6
        hit = growl(t, 160 * k * (1 + .35 * np.sin(2 * np.pi * 31 * t)), 3) * env(t, .002, .07)
        return reverb(snap + hit * 1.25 + grit(t, 1500 * np.exp(-t / .06)) * .45, .25, .2, 9000)

    def end(k):
        t = T(.85)
        gate = (np.sin(phase(path(t, [(0, 18), (.8, 6)]))) > -.3).astype(float)
        down = growl(t, path(t, [(0, 190 * k), (.8, 36 * k)])) * env(t, .01, .3) * (.5 + .5 * gate)
        return reverb(down + grit(t, 420 * np.exp(-t / .18)) * .45, .35, .25, 7500)

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end)


def power_absorption():
    """Power Absorption: something pulled out of a chest. Its material is suction: noise that swells toward you and
    cuts off as if swallowed (a reverse swell), under a low hum of voices sliding down into the body; a grip closing is
    a muffled thump with a short wet catch; letting go breathes out and rises. No chimes (Mimicry's echoes) and no
    plain heartbeat (Regeneration's): the thumps here only land as something is taken. Made from scratch."""

    def drawn(t, f_from, f_to, at, width=.65):
        """Noise swept down from f_from to f_to over [0, at], swelling until it is swallowed at `at`."""
        n = len(t)
        return sweep(pink(n), path(t, [(0, f_from), (at, f_to), (t[-1] + 1e-3, f_to * .8)]), width)             * swell(t, at, at + .06, 2.4)

    def voices(t, freq, cents=10):
        return chorus(t, freq, voices=4, cents=cents, vibrato=(4.2, .003), partials=(1, .45, .2, .08))

    def cast(k):
        t = T(.75)
        suck = drawn(t, 3400 * k, 380 * k, .46)
        hum = voices(t, path(t, [(0, 150 * k), (.5, 72 * k), (.75, 66 * k)])) * swell(t, .42, .75) * .45
        catch = thump(t, 120 * k, 52 * k, .11, start=.47, knock=.3) * .9
        return reverb(suck * 1.1 + hum + catch, .45, .3, 6000)

    def heavy(k):
        t = T(2.6)
        pull = drawn(t, 5200 * k, 240 * k, 1.58, .75) * 1.2
        hum = voices(t, path(t, [(0, 210 * k), (1.6, 58 * k), (2.6, 52 * k)]), 14) * swell(t, 1.25, 2.6) * .55
        beats = sum(g * thump(t, 95 * k, 44 * k, .1, start=s, knock=.2) for s, g in ((.3, .35), (.75, .5), (1.12, .65), (1.42, .8)))
        tear = burst(t, .16, 260, 5200, start=1.6) * 1.2
        boom = thump(t, 88 * k, 31 * k, .95, start=1.6, glide=.08, knock=.5) * 1.4
        return reverb(pull + hum + beats + tear + boom, 1.2, .38, 5500)

    def charge(k):
        t = T(1.4)
        up = ramp(t, 0, 1.35, 1.4)
        pulse = .55 + .45 * np.cos(phase(path(t, [(0, 1.4), (1.4, 5.2)]))) ** 6
        hum = voices(t, path(t, [(0, 64 * k), (1.4, 118 * k)])) * (.25 + .75 * up) * pulse
        breath = sweep(pink(len(t)), path(t, [(0, 520 * k), (1.4, 2600 * k)]), .8) * up ** 1.5 * .7
        return reverb(hum + breath, .4, .3, 6500)

    def impact(k):
        t = T(.5)
        grip = thump(t, 150 * k, 58 * k, .085, knock=.5)
        catch = bp(white(len(t)), 500 * k, 3600 * k) * env(t, .002, .035) * .55
        sinew = ring(t, 240 * k, .09, .004) * .18 + ring(t, 361 * k, .05, .004) * .1
        return reverb(grip * 1.2 + catch + sinew, .3, .25, 6500)

    def end(k):
        t = T(.9)
        out = sweep(pink(len(t)), path(t, [(0, 360 * k), (.8, 3800 * k)]), .7) * env(t, .012, .26)
        hum = voices(t, path(t, [(0, 70 * k), (.8, 175 * k)])) * env(t, .02, .22) * .45
        return reverb(out + hum, .5, .35, 7000)

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end)


def aurora():
    """Aurora: iron and the field that holds it. The field is a whistler (what the planet's own magnetism sounds like on
    a radio: a clear tone falling away through the air) over a slow magnetic hum; the iron is struck slivers that shimmer
    as they turn. A cast throws iron off a whistler, a hit is a short iron clank, and letting go is slivers coming home
    one by one. No glass (Invisibility's), no plates locking (Matter Assembly's), no discharge (Electrokinesis's)."""

    def whistler(t, hi, lo, at, fall):
        u = np.maximum(t - at, 0)
        freq = lo + (hi - lo) / (1 + u / (fall * .35)) ** 1.6
        soft = tone(freq) + .35 * tone(freq * 1.004) + .16 * tone(freq * 2)
        air = sweep(pink(len(t)), np.maximum(freq, 60), .22) * .5
        return (soft * .6 + air) * env(t, .02, fall, at)

    def hum(t, freq):
        f = np.broadcast_to(np.asarray(freq, dtype=float), t.shape)
        return lp(saw(f, 9, 1.2) + .8 * saw(f * 1.011, 7, 1.3), 900) * (1 + .25 * np.sin(2 * np.pi * 7 * t))

    def iron(t, at, f, decay=.12, spin=0.0):
        out = np.zeros(len(t))
        for r, g in ((1, 1), (1.47, .7), (2.09, .5), (2.56, .4), (3.39, .22)):
            out += g * ring(t, f * r, decay / (1 + .35 * (r - 1)), at)
        if spin:
            out *= 1 + .6 * np.sin(2 * np.pi * spin * t)
        return out + .35 * burst(t, .003, f, 9000, at)

    def cast(k):
        t = T(.75)
        blades = sum(iron(t, .015 + i * .045, f * k, .16, 26) for i, f in enumerate((1240, 1490, 1110)))
        return reverb(whistler(t, 2600 * k, 420 * k, 0, .28) * .7 + blades * .22 + hum(t, 82 * k) * env(t, .02, .2) * .35, .6, .32, 7500)

    def heavy(k):
        t = T(1.9)
        groan = sweep(saw(path(t, [(0, 58 * k), (.5, 74 * k), (1.9, 41 * k)]), 34, .8), path(t, [(0, 260), (.55, 900), (1.9, 240)]), .7) * swell(t, .4, 1.85, 1.2)
        slam = thump(t, 88 * k, 34, .4, .42, .06) + iron(t, .43, 310 * k, .7) * .5
        veil = whistler(t, 3400 * k, 300 * k, .4, .8) * .6 + whistler(t, 2500 * k, 240 * k, .52, .9) * .4
        return reverb(groan * .9 + slam + veil + iron(t, .6, 900 * k, .3, 14) * .15, 1.2, .42, 6500)

    def charge(k):
        t = T(1.35)
        rise = ramp(t, 0, 1.3, 1.5)
        times, at, gap = [], .05, .13
        while at < 1.28:
            times.append(at)
            at += gap
            gap = max(gap * .88, .026)
        rattle = sum(iron(t, a, rng.uniform(900, 1700) * k, .05) * (.35 + .65 * a / 1.3) for a in times)
        return reverb(hum(t, path(t, [(0, 62 * k), (1.35, 176 * k)])) * rise * .8 + rattle * .2 +
                      tone(path(t, [(0, 380 * k), (1.35, 1500 * k)])) * rise * .12, .6, .3, 7000)

    def impact(k):
        t = T(.5)
        return reverb(iron(t, 0, 540 * k, .11) * .7 + thump(t, 210 * k, 92, .06) + whistler(t, 1900 * k, 500 * k, .01, .12) * .3, .35, .22, 8000)

    def end(k):
        t = T(.95)
        times = (0, .11, .2, .27, .33, .38)
        home = sum(iron(t, a, f * k, .09) * (.6 + .08 * i) for i, (a, f) in enumerate(zip(times, (1650, 1480, 1750, 1390, 1580, 1240))))
        return reverb(home * .3 + hum(t, path(t, [(0, 110 * k), (.95, 52 * k)])) * env(t, .02, .32) * .6, .5, .3, 7500)

    def strike(k):
        t = T(.3)
        return thump(t, 190 * k, 84, .05) + iron(t, .002, 780 * k, .05) * .35 + hum(t, 96 * k) * env(t, .004, .05) * .3

    def dodge(k):
        t = T(.42)
        slide = sweep(pink(len(t)), path(t, [(0, 2600 * k), (.36, 520 * k)]), .35) * swell(t, .07, .4)
        return slide * .8 + whistler(t, 1500 * k, 380 * k, 0, .14) * .4 + iron(t, .03, 1350 * k, .06, 30) * .1

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end, strike=strike, dodge=dodge)


def sunborn():
    """Sunborn: gathered light. Its material is warmth that opens: a stack of clean harmonics (a horn's shape with no
    breath in it) whose brightness swells and snaps shut, and a lens's rim singing one high note as it comes to a point.
    A shot is the snap alone, dry and quick. Never fire: no crackle, no roar, nothing that burns (Pyrokinesis's), and no
    glass chord (Invisibility's)."""

    def warm(t, root, opens):
        """Harmonics of root up to a brightness that moves over time (opens: Hz per sample)."""
        ph = phase(np.broadcast_to(np.asarray(root, dtype=float), t.shape))
        out = np.zeros(len(t))
        for h in range(1, 26):
            f = root * h if np.ndim(root) == 0 else np.asarray(root) * h
            out += np.sin(h * ph + h * .7) / h ** .75 * np.exp(-np.maximum(f / np.maximum(opens, 30) - 1, 0) * 2.2)
        return out * .5

    def chord(t, k, opens):
        return sum(g * warm(t, r * k, opens) for r, g in ((146.8, 1), (220, .7), (329.6, .5), (370, .35)))

    def rim(t, f, at, decay):
        return (ring(t, f, decay, at, .012) + .5 * ring(t, f * 1.003, decay, at, .012) + .22 * ring(t, f * 2, decay * .5, at, .01))

    def snap(t, at, k=1.0):
        whip = 900 + 5200 * np.exp(-np.maximum(t - at, 0) / .012)
        return tone(whip * k) * env(t, .0008, .016, at) + burst(t, .008, 1800, 13000, at) * .55

    def cast(k):
        t = T(.6)
        return reverb(snap(t, 0, k) * .8 + chord(t, k, path(t, [(0, 3600), (.18, 700), (.6, 150)])) * env(t, .004, .13) * .7 +
                      rim(t, 2349 * k, .005, .22) * .2 + thump(t, 170 * k, 82, .06) * .6, .5, .28, 9500)

    def heavy(k):
        t = T(1.9)
        dawn = chord(t, k, path(t, [(0, 180), (.5, 1500), (.62, 7000), (1.9, 260)])) * swell(t, .6, 1.85, 1.6)
        low = warm(t, 73.4 * k, path(t, [(0, 100), (.6, 900), (1.9, 120)])) * swell(t, .62, 1.8, 2)
        blow = thump(t, 74 * k, 31, .5, .58, .07) * 1.1 + snap(t, .58, k * .8) * .7
        return reverb(dawn * .75 + low * .6 + blow + rim(t, 1760 * k, .6, .8) * .22, 1.2, .42, 8500)

    def charge(k):
        t = T(1.35)
        rise = ramp(t, 0, 1.3, 1.6)
        gather = chord(t, k, path(t, [(0, 160), (1.35, 5200)])) * rise
        point = tone(path(t, [(0, 880 * k), (1.35, 2637 * k)]) * (1 + .004 * np.sin(2 * np.pi * 6 * t))) * rise ** 1.5
        return reverb(gather * .75 + point * .16 + sweep(white(len(t)), path(t, [(0, 2500), (1.35, 9000)]), .35) * rise * .12, .6, .32, 9500)

    def impact(k):
        t = T(.45)
        return reverb(snap(t, 0, k * .9) + thump(t, 230 * k, 96, .055) + chord(t, k, path(t, [(0, 5200), (.12, 500), (.45, 120)])) * env(t, .002, .07) * .55 +
                      rim(t, 1975 * k, .004, .14) * .2, .35, .22, 9500)

    def end(k):
        t = T(1.0)
        dusk = chord(t, k * path(t, [(0, 1.0), (1.0, .84)]), path(t, [(0, 1900), (1.0, 110)])) * env(t, .012, .34)
        return reverb(dusk * .8 + rim(t, 1568 * k, 0, .3) * .14, .7, .35, 7000)

    def strike(k):
        t = T(.26)
        return snap(t, 0, k * 1.1) * .9 + thump(t, 210 * k, 100, .04) * .6 + rim(t, 2637 * k, .002, .05) * .2

    def dodge(k):
        t = T(.38)
        wink = snap(t, .0, k * 1.3) * .35 + sweep(white(len(t)), path(t, [(0, 6500 * k), (.12, 2200 * k), (.34, 7000 * k)]), .4) * swell(t, .1, .36) * .8
        return wink + rim(t, 2093 * k, .11, .1) * .25

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end, strike=strike, dodge=dodge)


def worldwalking():
    """Worldwalking: a broken blade, and the air it opens. The steel is a struck bar (its own uneven partials, each a pair
    a hair apart so it beats as it dies), always reached by an edge sliding first, never by a plain hit. A seam is cloth
    tearing: thousands of threads going one after another, faster as it runs, and behind it another evening's air, low
    and warm, heard only while it is open. Shards come home as slivers slotting into place, each a little lower. Not iron
    clanks (Aurora's), no glass chord (Invisibility's), no ticking (Space-Time's), no chirp (Vibe's)."""

    def steel(t, at, f, decay, edge=1.0):
        out = np.zeros(len(t))
        for r, g in ((1, 1), (2.76, .62), (5.40, .3), (8.93, .12)):
            if f * r < 15000:
                d = decay / (1 + .55 * (r - 1))
                out += g * (ring(t, f * r, d, at, .003) + .7 * ring(t, f * r * 1.0035, d * .9, at, .003))
        return out * .55 * edge

    def slide(t, at, long, lo, hi):
        """The edge leaving the scabbard: bright, rough, rising."""
        u = np.clip((t - at) / long, 0, 1)
        rough = 1 + .5 * np.sin(2 * np.pi * (170 + 160 * u) * t)
        return sweep(white(len(t)), lo * (hi / lo) ** u, .32) * rough * np.where((t >= at) & (t < at + long * 1.25), np.sin(np.pi * np.clip((t - at) / (long * 1.25), 0, 1)) ** .7, 0)

    def tear(t, at, long, first, last):
        """Threads parting, from first to last a second; each a tiny snap, the cloth's body under them."""
        u = np.clip((t - at) / long, 0, 1)
        rate = first * (last / first) ** u
        threads = crackle(t, rate, .0005, 900, 9000, at, at + long)
        body = bp(white(len(t)), 420, 2600) * flutter(t, 60, .7) * np.where((t >= at) & (t < at + long), .25 + .75 * u, 0)
        return threads * .5 + body * .4

    def evening(t, opens):
        """The air on the other side: wind and a far warm fifth, as loud as the seam is open."""
        wind = lp(pink(len(t)), 700) * flutter(t, 3, .3)
        warm = sum(g * ring(t, f, 9, 0, .05) for f, g in ((196, .5), (294, .34), (392, .16)))
        return (wind * .8 + warm * .5) * opens

    def cast(k):
        t = T(.85)
        return reverb(slide(t, 0, .11, 1700 * k, 6200 * k) * .8 + steel(t, .1, 830 * k, .3) * .7 + evening(t, swell(t, .16, .7)) * .22 +
                      thump(t, 150 * k, 86, .05, .09) * .35, .55, .3, 8500)

    def heavy(k):
        t = T(2.0)
        open_ = swell(t, .62, 1.95, 1.4)
        slam = thump(t, 92 * k, 33, .42, .5, .06) * 1.1
        return reverb(slide(t, 0, .2, 1200 * k, 5200 * k) * .5 + tear(t, .12, .46, 90, 1500) * 1.1 + slam + evening(t, open_) * .75 +
                      steel(t, .5, 415 * k, .9) * .55 + steel(t, .53, 622 * k, .7) * .3, 1.2, .42, 7000)

    def charge(k):
        t = T(1.35)
        rise = ramp(t, 0, 1.3, 1.5)
        times, at, gap = [], .04, .17
        while at < 1.26:
            times.append(at)
            at += gap
            gap = max(gap * .84, .03)
        slivers = sum(steel(t, a, (1100 + 900 * a) * k, .07) * (.3 + .7 * a / 1.3) for a in times)
        return reverb(slivers * .5 + tone(path(t, [(0, 415 * k), (1.35, 830 * k)])) * rise * .18 + slide(t, .5, .8, 1300 * k, 5200 * k) * rise * .35 +
                      evening(t, rise) * .25, .6, .32, 8000)

    def impact(k):
        t = T(.5)
        bite = burst(t, .012, 900, 7500) * 1.1 + slide(t, 0, .035, 2600 * k, 5200 * k) * .7
        panes = tinkles(t, 26, 2400, 5200, (.02, .07), .03, .22) * .16
        return reverb(bite + thump(t, 215 * k, 90, .06) + steel(t, .004, 1180 * k, .1) * .5 + panes, .32, .22, 9000)

    def end(k):
        t = T(1.05)
        times = (0, .12, .22, .3, .37, .43)
        slots = sum((steel(t, a + .02, f * k, .07) * .7 + slide(t, a, .03, 3600 * k, 2200 * k) * .5) * (.6 + .08 * i)
                    for i, (a, f) in enumerate(zip(times, (1660, 1480, 1320, 1245, 1110, 990))))
        shut = thump(t, 170 * k, 78, .07, .5) * .8 + steel(t, .5, 415 * k, .3) * .4
        return reverb(slots * .6 + shut + evening(t, np.clip(1 - t / .5, 0, 1) ** 1.5) * .3, .5, .3, 8000)

    def strike(k):
        t = T(.3)
        swish = sweep(white(len(t)), path(t, [(0, 1500 * k), (.07, 5600 * k), (.3, 1300 * k)]), .5) * swell(t, .06, .22)
        return swish * 1.1 + steel(t, .06, 1245 * k, .05) * .45 + thump(t, 200 * k, 95, .035, .055) * .45

    def dodge(k):
        t = T(.45)
        apart = sum(steel(t, a, f * k, .035) for a, f in ((0, 1480), (.028, 1760), (.05, 1320), (.24, 1175), (.262, 1400), (.28, 1660)))
        air = sweep(pink(len(t)), path(t, [(0, 4200 * k), (.16, 900 * k), (.3, 3800 * k), (.45, 1200 * k)]), .5) * swell(t, .05, .42)
        return apart * .4 + air * .9

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end, strike=strike, dodge=dodge)


# Redshift's material (generate-redshift-audio.py uses the same three): a blown note that drops as it goes by, the air it
# drags, and one deep thump when the light gets home.
def passing(t, at, f, width=.07, speed=.32, breath=.045):
    """A note heard from the roadside: high while it comes, falling through its own pitch as it passes, low as it goes.
    Air over the mouth of a bottle, not an oscillator: a narrow band of noise with a little pitch at its core."""
    x = (t - at) / width
    away = x / np.sqrt(1 + x * x)
    pitch = f / (1 + speed * away)
    near = 1 / (1 + (x * .8) ** 2) ** .8
    return (sweep(white(len(t)), pitch, breath) * 2.6 + sweep(white(len(t)), pitch * 2.01, breath) * .9 + tone(pitch) * .32) * near


def rush(t, at, width, hi=5200, lo=420):
    """The air dragged by: bright until it is level, dull behind it, and it arrives a little late."""
    x = (t - at - width * .3) / width
    return sweep(pink(len(t)), path(t, [(0, hi), (at, hi * .8), (at + width, lo * 1.8), (t[-1], lo)]), .75) * 1.5 / (1 + x * x) * flutter(t, 26, .25)


def home(t, at, f=64, decay=.3):
    """The light gets home: felt more than heard, with a breath pushed out ahead of it."""
    return thump(t, f * 1.9, f * .62, decay, at, .05, .004, .22) + lp(pink(len(t)), 420) * env(t, .012, decay * .7, at) * .5


def redshift():
    """Redshift: somebody going past, faster than their own light. Everything is air and distance: a blown note that drops
    as it goes by, wind that gets there after it, and one deep soft thump when the light comes home. No crackle and no
    whip crack (Superspeed's), no ticking (Space-Time's), no chirp (Vibe's)."""

    def cast(k):
        t = T(.6)
        return reverb(passing(t, .13, 660 * k, .06) * .9 + rush(t, .13, .07) * 1.1 + thump(t, 120 * k, 60, .05, .11) * .3, .45, .24, 9000)

    def heavy(k):
        t = T(2.1)
        coming = sum(passing(t, a, f * k, w, .4) * g for a, f, w, g in ((.42, 392, .16, 1), (.5, 587, .13, .6), (.56, 294, .2, .8)))
        return reverb(coming * .9 + rush(t, .5, .2, 6000, 220) * 1.4 + home(t, .56, 58 * k, .55) * 1.3 + rush(t, .8, .4, 1800, 160) * .7, 1.4, .4, 6500)

    def charge(k):
        t = T(1.35)
        up = ramp(t, 0, 1.3, 1.4)
        pitch = path(t, [(0, 196 * k), (1.35, 523 * k)])
        waves = .55 + .45 * np.sin(phase(path(t, [(0, 3), (1.35, 17)])))
        return reverb((sweep(white(len(t)), pitch, .05) * 2.4 + tone(pitch) * .25) * up * waves * .8 + sweep(pink(len(t)), pitch * 5, .6) * up ** 2 * .8, .6, .3, 8000)

    def impact(k):
        t = T(.5)
        return reverb(burst(t, .02, 300, 5200) * .9 + thump(t, 170 * k, 58, .1, 0, .03) * 1.1 + passing(t, .02, 494 * k, .07, .4) * .7 + rush(t, .05, .08, 3200, 300) * .6, .4, .24, 8000)

    def end(k):
        t = T(1.0)
        return reverb(home(t, .3, 62 * k, .32) * 1.1 + rush(t, .22, .14, 3000, 260) * .8 + passing(t, .2, 330 * k, .14, .3) * .5, .7, .32, 6500)

    def strike(k):
        t = T(.32)
        return passing(t, .06, 880 * k, .035, .36) * .8 + rush(t, .06, .04, 6400, 800) * 1.1 + thump(t, 210 * k, 88, .035, .055) * .6

    def dodge(k):
        t = T(.45)
        gone = rush(t, .05, .05, 7000, 900) * 1.1 + passing(t, .05, 740 * k, .045, .4) * .7
        late = rush(t, .24, .06, 2400, 500) * .6
        return gone + late

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end, strike=strike, dodge=dodge)


def heavyweight():
    """Heavyweight: weight, and the hands that have it. A blow is a door slammed far underground: a body so low it is
    mostly felt, a wooden knock on top of it, and a long dull room under. Slabs landing are flat slate on slate, dry, one
    after another. The hands are chalk: a rasp in short strokes, and a clap with dust in it. What it costs is a rope
    taking the strain. No crack and no gravel (Geokinesis's), no rolling rumble (Quake's), no iron (Aurora's)."""

    def door(t, at, k, decay=.4, low=30):
        """The slam itself: the body, the panel's own dull notes, the latch."""
        body = thump(t, 96 * k, low, decay, at, .055, .003, .15)
        panel = sum(g * ring(t, f * k, d, at, .002) for f, g, d in ((71, .8, .22), (118, .5, .13), (187, .34, .08), (263, .2, .05)))
        knock = lp(white(len(t)), 900) * env(t, .001, .022, at) * .9
        return body + panel * .7 + knock

    def slate(t, at, k, hard=1.0):
        """One flat slab laid on another."""
        clack = sum(g * ring(t, f * k, d, at, .0008) for f, g, d in ((348, .7, .026), (811, .5, .016), (1390, .3, .01), (2240, .16, .006)))
        return hard * (clack * .7 + thump(t, 150 * k, 62, .07, at, .02, .001, .5) * .8)

    def rasp(t, at, long, k, rough=74):
        """Chalk dragged over something: dry, high, catching as it goes."""
        u = np.clip((t - at) / long, 0, 1)
        catch = np.clip(.5 + .5 * np.sin(2 * np.pi * rough * t + 2.4 * np.sin(2 * np.pi * 11 * t)), 0, 1) ** 1.4
        gate = np.where((t >= at) & (t < at + long), np.sin(np.pi * u) ** .6, 0)
        return bp(white(len(t)), 1700 * k, 6400 * k) * (.25 + catch) * gate

    def rope(t, at, long, k):
        """Strain: something that doesn't want to stretch, stretching."""
        u = np.clip((t - at) / long, 0, 1)
        creak = saw((52 + 46 * u + 7 * np.sin(2 * np.pi * 3.1 * t)) * k, 24, .7) * np.clip(np.sin(2 * np.pi * (8 + 9 * u) * t), 0, 1) ** 2
        return bp(creak, 220 * k, 1500 * k) * np.where((t >= at) & (t < at + long), .3 + .7 * u, 0)

    def far(x, wet=.4, long=1.0):
        """Underground: a long room with no top to it."""
        return x + lp(reverb(x, long, 1.0, 1100), 1100) * wet

    def cast(k):
        t = T(.75)
        # Both palms on, and it comes up.
        return far(rasp(t, 0, .09, k) * .5 + rasp(t, .1, .13, k * .9, 58) * .55 + rope(t, .08, .3, k) * .5 + thump(t, 74 * k, 41, .16, .17, .05, .01) * .9 + slate(t, .34, k, .55), .3, .6)

    def heavy(k):
        t = T(2.1)
        slabs = sum(slate(t, .34 + .085 * i, k * (1 - .035 * i), .5 + .12 * i) for i in range(5))
        return far(rope(t, 0, .36, k * .9) * .55 + rasp(t, .16, .16, k * .8, 46) * .3 + door(t, .36, k * .9, .62, 27) * 1.25 + slabs * .55 + brown(len(t)) * env(t, .02, .3, .38) * .22, .6, 1.9)

    def charge(k):
        t = T(1.4)
        rise = ramp(t, 0, 1.3, 1.3)
        steps = sum(slate(t, .1 + .235 * i, k * (.86 + .04 * i), .3 + .1 * i) for i in range(5))
        return far(rope(t, 0, 1.36, k) * (.4 + .6 * rise) + steps * .6 + tone(path(t, [(0, 38 * k), (1.4, 61 * k)])) * rise * .6 + lp(brown(len(t)), 240) * rise * .3, .35, .9)

    def impact(k):
        t = T(.75)
        return far(door(t, 0, k * 1.12, .2, 36) + slate(t, .035, k, .6) + slate(t, .085, k * .94, .4) + rasp(t, .015, .1, k * .8, 90) * .22, .45, .8)

    def end(k):
        t = T(1.15)
        # Let go of: it lands a moment later, somewhere behind, and the breath comes out.
        breath = bp(pink(len(t)), 420 * k, 1900 * k) * swell(t, .5, 1.1) * .3
        return far(rasp(t, 0, .12, k * 1.05) * .5 + door(t, .24, k * .95, .26, 34) * .8 + breath, .45, 1.1)

    def strike(k):
        t = T(.42)
        swing = lp(pink(len(t)), 700) * swell(t, .06, .2) * .55
        return far(swing + door(t, .05, k * 1.3, .1, 48) + slate(t, .065, k * 1.1, .5), .25, .4)

    def dodge(k):
        t = T(.55)
        return far(rasp(t, 0, .26, k * .78, 40) * .7 + lp(pink(len(t)), 900) * swell(t, .09, .42) * .5 + thump(t, 92 * k, 50, .09, .27, .03) * .7, .2, .4)

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end, strike=strike, dodge=dodge)


def shade():
    """Shade: something flat, moving over the ground, and the room going quiet round it. A heavy cloth dragged over stone
    (dark noise in small catches, never a bright hiss), the light being drawn out of a room (the air's own hush falling
    in pitch and then stopping dead), knuckles on wood from the wrong side of the door, and one low string drawn down.
    Everything is close, dull and dry. Not breath and whispers (Telepathy's), not wind (Flight's), no chime anywhere."""

    def drag(t, at, long, lo, hi, catch=34):
        """Cloth over flagstones: it sticks and slips."""
        u = np.clip((t - at) / long, 0, 1)
        grip = .45 + .55 * np.clip(np.sin(2 * np.pi * (catch * u * long + .8 * np.sin(2 * np.pi * 5 * t))), 0, 1) ** 1.6
        on = np.where((t >= at) & (t < at + long), np.sin(np.pi * u) ** .6, 0)
        return (sweep(pink(len(t)), lo * (hi / lo) ** u, .9) * 1.2 + lp(white(len(t)), 480) * .5) * grip * on

    def hush(t, at, long, top):
        """The air of the room, sucked out of it: louder and lower, then nothing."""
        u = np.clip((t - at) / long, 0, 1)
        return sweep(pink(len(t)), top * (90 / top) ** (u ** .8), .8) * np.where((t >= at) & (t < at + long), u ** 1.7, 0)

    def knuckle(t, at, f, g=1.0):
        """On wood, and from underneath."""
        return g * (thump(t, f * 1.5, f, .035, at) + .55 * ring(t, f * 2.31, .045, at, .001) + .3 * ring(t, f * 3.9, .022, at, .001) + burst(t, .006, 240, 1900, at) * .35)

    def string(t, f0, f1, a, b):
        """One low string, bowed and slackened."""
        f = path(t, [(0, f0), (a, f0), (b, f1), (float(t[-1]), f1)])
        ph = 2 * np.pi * np.cumsum(f) / RATE
        body = sum(np.sin(ph * n + .6 * n) / n ** 1.25 for n in range(1, 9))
        return lp(body, 1100) * (1 + .12 * np.sin(2 * np.pi * 5.2 * t)) * flutter(t, 17, .18)

    def cast(k):
        t = T(.7)
        return reverb(drag(t, 0, .34, 420 * k, 1150 * k) * 1.1 + hush(t, .05, .3, 900 * k) * .55 + knuckle(t, .33, 118 * k, .55), .22, .14, 3800)

    def heavy(k):
        t = T(1.7)
        shut = knuckle(t, .72, 58 * k, 1.35) + thump(t, 74 * k, 31, .34, .72, .01) * 1.1
        return reverb(hush(t, 0, .72, 2600 * k) * 1.15 + string(t, 98 * k, 49 * k, .2, .75) * swell(t, .55, 1.5, 1.3) * .34 + shut +
                      drag(t, .74, .5, 500 * k, 190 * k, 22) * .6, .5, .24, 3200)

    def charge(k):
        t = T(1.35)
        rise = ramp(t, 0, 1.3, 1.4)
        wings = lp(white(len(t)), 900) * np.clip(np.sin(2 * np.pi * np.cumsum(9 + 17 * t) / RATE), 0, 1) ** 4
        return reverb(string(t, 55 * k, 82 * k, .1, 1.3) * rise * .3 + drag(t, 0, 1.33, 260 * k, 900 * k, 16) * rise * .8 + wings * rise * .5 +
                      sum(knuckle(t, a, 88 * k * (1 + .12 * i), .22 + .06 * i) for i, a in enumerate((.3, .62, .86, 1.04, 1.17))), .35, .18, 3600)

    def impact(k):
        t = T(.42)
        return reverb(drag(t, 0, .07, 900 * k, 1700 * k, 60) * .5 + knuckle(t, .05, 104 * k, 1.25) + thump(t, 150 * k, 62, .07, .05) * .9 +
                      drag(t, .08, .16, 800 * k, 260 * k, 48) * .55, .16, .12, 3400)

    def end(k):
        t = T(1.0)
        u = np.clip(t / .8, 0, 1)
        # The room comes back: the hush the other way round, and the cloth sliding home.
        air = sweep(pink(len(t)), 110 * (2300 / 110) ** (u ** 1.4) * k, .8) * (1 - u) ** .8 * ramp(t, 0, .12, 1)
        return reverb(air * .75 + drag(t, .1, .55, 800 * k, 330 * k, 26) * .7 + knuckle(t, .66, 92 * k, .35), .35, .18, 4200)

    def strike(k):
        t = T(.28)
        return drag(t, 0, .09, 700 * k, 1900 * k, 70) * .8 + knuckle(t, .07, 128 * k, .95) + burst(t, .012, 300, 2400, .07) * .35

    def dodge(k):
        t = T(.42)
        return hush(t, 0, .13, 1500 * k) * .8 + thump(t, 96 * k, 44, .07, .12) * .7 + drag(t, .13, .26, 340 * k, 980 * k, 40) * .95

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end, strike=strike, dodge=dodge)


def overgrowth():
    """Overgrowth: something green growing faster than it should, and what happens when it is pulled up. Growing is a
    stem's fibres stretching: stick and slip, hundreds of tiny jerks ringing a hollow wooden body, with leaves unrolling
    over it. Picking is a green stick broken (wet, two cracks, never a dry snap) and pods popping. Big wood groans low.
    Leaves are thousands of small brushes, each its own, never one hiss. Not stone (Geokinesis's), no water, no bells, no
    warm chord (Sunborn's): it is wood and leaf all the way down."""

    def wood(x, k, bodies=((228, 9), (540, 12), (1130, 14), (2240, 12))):
        """Whatever strikes it, heard through a trunk."""
        return sum(bp(x, f * k * (1 - .5 / q), f * k * (1 + .5 / q)) * g for (f, q), g in zip(bodies, (13, 9, 5.5, 2.6)))

    def creak(t, at, long, slow, fast, k=1.0, bodies=None):
        """Fibres sticking and slipping, from slow to fast a second, unevenly."""
        out, now, times, gains = np.zeros(len(t)), at, [], []
        while now < at + long:
            u = (now - at) / long
            times.append(now)
            gains.append((.35 + .65 * np.sin(np.pi * min(1, u * 1.05)) ** .6) * rng.uniform(.5, 1))
            now += rng.uniform(.7, 1.35) / (slow * (fast / slow) ** u)
        jerk = grains(t, times, .0011, 260, 6500, gains)
        return (wood(jerk, k) if bodies is None else wood(jerk, k, bodies)) * 1.5 + jerk * .12

    def leaves(t, rate, loud, lo=1500, hi=6200):
        """Leaf on leaf: small brushes, thick or thin by how many there are."""
        many = crackle(t, rate, .0032, lo, hi) * .8 + crackle(t, rate * .4, .009, lo * .7, hi * .55) * .7
        return many * loud * .55

    def earth(t, at, decay):
        """Soil thrown and pattering back."""
        fall = crackle(t, 160, .004, 180, 1500, at, at + decay * 3) * np.exp(-np.maximum(t - at, 0) / decay)
        return fall * .9 + burst(t, decay * .3, 90, 620, at) * .7

    def green(t, at, k=1.0):
        """A green stick broken: a wet tear between two cracks."""
        cracks = sum(wood(burst(t, .0035, 500, 9000, at + a), k * m) * g for a, m, g in ((0, 1.25, 1), (.021, 1.0, .8), (.034, 1.5, .4)))
        wet = bp(white(len(t)), 700, 3200) * flutter(t, 140, .9) * env(t, .003, .022, at)
        return cracks * 1.5 + wet * .5

    def pod(t, at, f):
        """A pod popping: air let out of something hollow."""
        return tone(f * (1 + 1.4 * np.clip((t - at) / .03, 0, 1))) * env(t, .001, .02, at) * .7 + burst(t, .004, 1500, 8000, at) * .4

    def cast(k):
        t = T(.7)
        return reverb(earth(t, 0, .05) * .5 + creak(t, .01, .3, 60, 260, 1.25 * k) * .9 + leaves(t, 520, swell(t, .2, .62)) * .55 +
                      wood(burst(t, .004, 300, 5000, .29), 1.5 * k) * .8 + thump(t, 140 * k, 82, .05) * .3, .35, .18, 7500)

    def heavy(k):
        t = T(2.1)
        big = ((92, 9), (210, 12), (465, 14), (980, 12))
        groan = creak(t, .05, 1.25, 16, 74, k, big)
        heave = thump(t, 78 * k, 32, .4, 0, .06) + earth(t, .02, .3) * .9 + sweep(brown(len(t)), path(t, [(0, 90), (.7, 260), (2.1, 90)]), .7) * swell(t, .5, 1.7) * .5
        crown = leaves(t, 900, swell(t, .95, 2.05, 1.4), 1400, 7600)
        return reverb(groan * 1.1 + heave + crown * .75 + wood(burst(t, .008, 150, 3000, 1.18), .6 * k) * .9, 1.0, .3, 5500)

    def charge(k):
        t = T(1.35)
        rise = ramp(t, 0, 1.3, 1.3)
        return reverb(creak(t, 0, 1.3, 14, 240, (.8 + .5 * .5) * k) * (.45 + .55 * rise) + leaves(t, 480, rise) * .6 +
                      tone(path(t, [(0, 92 * k), (1.35, 139 * k)])) * rise * .16, .4, .2, 7000)

    def impact(k):
        t = T(.55)
        pods = sum(pod(t, a, f * k) * g for a, f, g in ((.016, 420, 1), (.05, 560, .7), (.083, 480, .6), (.13, 690, .4)))
        return reverb(green(t, 0, k) + pods * .6 + thump(t, 190 * k, 84, .06) * .8 + leaves(t, 700, env(t, .01, .12)) * .5, .3, .18, 8000)

    def end(k):
        t = T(1.2)
        pats = sum(wood(burst(t, .003, 300, 3800, a), m * k) * g for a, m, g in ((.18, 1.7, .4), (.41, 1.4, .3), (.55, 2.0, .24), (.8, 1.6, .16)))
        return reverb(leaves(t, 620, np.clip(1 - t / 1.15, 0, 1) ** 1.4) * .8 + creak(t, 0, .4, 90, 22, .9 * k) * .5 + pats, .45, .22, 6500)

    def strike(k):
        t = T(.3)
        whip = sweep(white(len(t)), path(t, [(0, 700 * k), (.075, 4300 * k), (.3, 900 * k)]), .45) * swell(t, .075, .2)
        return whip * 1.0 + green(t, .072, 1.3 * k) * .55 + leaves(t, 600, env(t, .07, .05)) * .4 + thump(t, 180 * k, 92, .03, .072) * .35

    def dodge(k):
        t = T(.5)
        brush = leaves(t, 1100, swell(t, .11, .42), 1500, 7000)
        return brush * .8 + creak(t, .0, .2, 150, 70, 1.6 * k) * .55 + sweep(pink(len(t)), path(t, [(0, 600 * k), (.14, 1500 * k), (.5, 500 * k)]), .6) * swell(t, .13, .45) * .6

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end, strike=strike, dodge=dodge)


def entropy():
    """Entropy: everything dry. A bare palm laid on a thing (skin, no slap to it), and after it the sound of years: rust
    creeping, thousands of tiny flakes lifting, first a few and then all over, over a hinge that hasn't been moved for a
    century (stick and slip, low). What gives way does it hollow: one rotten crack with no ring left in it, then the pieces,
    then a long fall of grit that thins out to single grains. Never a clean strike of metal (Aurora's), no stone slam
    (Geokinesis's), no crackle that is hot (Pyrokinesis's): all of it is dull above and dry below."""

    def palm(t, at, k, weight=1.0):
        """An open hand: soft, wide, no attack to speak of, and the dry skin of it moving."""
        rub = bp(pink(len(t)), 500, 3400) * swell(t, at + .03, at + .2) * (.7 + .3 * np.sin(2 * np.pi * 23 * t))
        return thump(t, 126 * k, 74, .07, at, .03, .006, .12) * weight + rub * .4

    def creep(t, at, long, first, last, k=1.0):
        """Rust running: flakes lifting, from first to last a second."""
        u = np.clip((t - at) / long, 0, 1)
        flakes = crackle(t, first * (last / first) ** u, .0011, 700 * k, 5200 * k, at, at + long)
        grit = bp(white(len(t)), 1500, 4200) * flutter(t, 38, .85) * np.where((t >= at) & (t < at + long), u ** 1.4, 0)
        return flakes * .62 + grit * .12

    def hinge(t, at, long, f, k=1.0):
        """Stick and slip: a groan made of separate catches, that never settles on a note."""
        u = np.clip((t - at) / long, 0, 1)
        gone, now, times = at, at, []
        while now < at + long:
            times.append(now)
            now += rng.uniform(.6, 1.5) / (f * (1 + .7 * ((now - gone) / long)))
        catches = grains(t, times, .0022, 180, 1500 * k)
        body = sum(g * ring(t, r * k, .22, at, .05) for r, g in ((233, .2), (311, .14), (467, .1)))
        return (catches * .8 + body * .3) * np.where((t >= at) & (t < at + long), np.sin(np.pi * u) ** .6, 0)

    def rot(t, at, k, big=1.0):
        """It goes: one rotten crack, dead at once."""
        crack = burst(t, .006, 420, 3600, at) * 1.2 + burst(t, .014, 260, 1500, at + .013) * .9 + burst(t, .02, 200, 900, at + .031) * .7
        hollow = ring(t, 196 * k, .035, at) * .8 + ring(t, 331 * k, .022, at) * .5
        return (crack + hollow + thump(t, 112 * k, 46, .1 * big, at) * .8) * big

    def falls(t, at, long, much, lo=350, hi=5200):
        """What it was, coming down: pieces, grit, single grains."""
        u = np.clip((t - at) / long, 0, 1)
        pieces = grains(t, poisson(t, 34 * much * (1 - u) ** 2, at, at + long * .6), .006, 260, 2100)
        grit = crackle(t, 900 * much * (1 - u) ** 3 + 4, .0016, lo, hi, at, at + long)
        dust = bp(pink(len(t)), 300, 2200) * np.where(t >= at, (1 - u) ** 2 * np.clip((t - at) / .05, 0, 1), 0)
        return pieces * .7 + grit * .4 + dust * .3 * much

    def cast(k):
        t = T(.95)
        return reverb(palm(t, .01, k) * 1.1 + creep(t, .1, .72, 18, 420, k) * .85 + hinge(t, .22, .34, 30, k) * .16, .35, .16, 5200)

    def heavy(k):
        t = T(2.5)
        return reverb(palm(t, 0, k * .8, 1.3) + creep(t, .06, .55, 60, 1500, k) + hinge(t, .1, .5, 24, k * .7) * .55 + rot(t, .62, k * .7, 1.5) +
                      rot(t, .74, k * .9, .8) * .7 + falls(t, .66, 1.7, 2.2) * 1.1 + thump(t, 64 * k, 30, .5, .63) * .9, 1.0, .3, 4200)

    def charge(k):
        t = T(1.4)
        return reverb(creep(t, 0, 1.36, 12, 1700, k) * 1.1 + hinge(t, .15, 1.15, 17, k * .8) * .5 + lp(brown(len(t)), 190) * ramp(t, 0, 1.4, 2) * .4, .5, .2, 5000)

    def impact(k):
        t = T(.8)
        return reverb(rot(t, 0, k) * 1.1 + falls(t, .03, .7, 1.1) * .9, .3, .17, 5200)

    def end(k):
        t = T(1.2)
        return reverb(falls(t, 0, 1.1, .5, 500, 4600) * 1.2 + palm(t, .02, k * .9, .3) * .5, .4, .2, 5000)

    def strike(k):
        t = T(.32)
        return palm(t, .03, k, 1.2) * 1.1 + burst(t, .008, 350, 2100, .032) * .7 + creep(t, .06, .22, 90, 40, k) * .4

    def dodge(k):
        t = T(.5)
        cloth = sweep(pink(len(t)), path(t, [(0, 700 * k), (.14, 2300 * k), (.5, 600 * k)]), .7) * swell(t, .12, .42)
        along = bp(white(len(t)), 900, 3800) * flutter(t, 46, .8) * swell(t, .2, .4)
        return cloth + along * .35 + falls(t, .16, .3, .3) * .4

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end, strike=strike, dodge=dodge)


def duplication():
    """Duplication: paper, and more than one pair of hands. Everything is a sheet: the flick of an edge let go, a page
    drawn over a page, and a deck of cards run off a thumb, a leaf for each of them (each a hair apart in time and in
    pitch, because they are nearly together and never quite). A blow is several palms arriving as one. Dry, close and
    light; the only low thing in it is all their feet at once. Never wings (Flight's), no leaves (Overgrowth's), no
    dust (Entropy's): a sheet has an edge, and it snaps flat."""

    def sheet(t, at, long, k, up=True):
        """One page over another: a rush that opens (up) or shuts, with the stiffness of the paper in it."""
        path_ = [(0, 900 * k), (at, 900 * k), (at + long, 5200 * k)] if up else [(0, 5200 * k), (at, 5200 * k), (at + long, 1100 * k)]
        rush = sweep(white(len(t)), path(t, path_), .55) * swell(t, at + long * (.6 if up else .3), at + long)
        stiff = bp(white(len(t)), 700 * k, 2600 * k) * flutter(t, 61, .8) * np.where((t >= at) & (t < at + long), np.sin(np.pi * np.clip((t - at) / long, 0, 1)), 0)
        return rush * .8 + stiff * .35

    def flick(t, at, k, g=1.0):
        """The edge of a sheet let go: a tick, and the flat of it slapping home."""
        return (burst(t, .0016, 1500 * k, 9000, at) * 1.1 + burst(t, .007, 420 * k, 2600 * k, at + .003) * .8 + ring(t, 540 * k, .012, at) * .25) * g

    def riffle(t, at, long, first, last, k=1.0, g=1.0):
        """A deck off a thumb: from first to last a second, each a little higher than the one before."""
        out, now, u = 0 * t, at, 0
        while now < at + long:
            u = (now - at) / long
            out = out + flick(t, now, k * (.85 + .35 * u), g * (.5 + .5 * u))
            now += rng.uniform(.85, 1.15) / (first * (last / first) ** u)
        return out

    def palms(t, at, n, k, apart=.011, weight=1.0):
        """That many hands on one thing, as near together as they can be."""
        return sum(thump(t, 150 * k * f, 82, .05, at + i * apart * rng.uniform(.7, 1.3), .03, .008, .2) * weight + burst(t, .006, 380 * f, 2300 * f, at + i * apart) * .55
                   for i, f in enumerate((1, 1.12, .91, 1.21, .84, 1.06, .96, 1.16)[:n])) / n ** .55

    def cast(k):
        t = T(.75)
        return reverb(sheet(t, 0, .2, k) * .8 + flick(t, .19, k, 1.1) + flick(t, .235, k * 1.12, .7) + sheet(t, .24, .3, k * 1.2, False) * .3, .25, .14, 7000)

    def heavy(k):
        t = T(2.1)
        feet = sum(thump(t, 92 * k * f, 46, .12, .5 + d) * g for d, f, g in ((0, 1, 1), (.021, 1.1, .8), (.046, .92, .8), (.07, 1.05, .6)))
        return reverb(riffle(t, 0, .5, 14, 90, k * .8) * .8 + sheet(t, .2, .3, k * .7) + feet + palms(t, .505, 8, k * .8, .014, 1.2) * 1.3 +
                      riffle(t, .62, 1.0, 60, 9, k * 1.1, .5) + sheet(t, .55, .9, k * .8, False) * .4, .8, .26, 6000)

    def charge(k):
        t = T(1.3)
        return reverb(riffle(t, 0, 1.26, 7, 72, k, .9) + sheet(t, .2, 1.05, k * .7) * .4, .35, .16, 7000)

    def impact(k):
        t = T(.6)
        return reverb(palms(t, 0, 4, k) * 1.5 + riffle(t, .02, .16, 60, 45, k * 1.1, .7) + sheet(t, .02, .25, k, False) * .35, .25, .15, 6500)

    def end(k):
        t = T(.95)
        return reverb(riffle(t, 0, .42, 40, 16, k * .9, .6) + sheet(t, .04, .42, k, False) * .8 + flick(t, .5, k * .7, 1.2) + thump(t, 130 * k, 80, .05, .5) * .4, .35, .18, 6000)

    def strike(k):
        t = T(.3)
        return palms(t, .03, 2, k * 1.1, .02) * 1.2 + flick(t, .062, k * 1.15, .55) + sweep(pink(len(t)), path(t, [(0, 900 * k), (.04, 2600 * k), (.3, 700 * k)]), .6) * swell(t, .035, .14) * .4

    def dodge(k):
        t = T(.45)
        return sheet(t, 0, .17, k * 1.1) * .8 + sheet(t, .035, .2, k * .85) * .7 + flick(t, .24, k, .8) + flick(t, .262, k * 1.1, .6)

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end, strike=strike, dodge=dodge)


def mirage():
    """Mirage: hot air and nobody there. A shiver over a road at noon (a soft note split in two that never quite meet, with the
    air shaking between them) for a lie being told; two bare palms, once, and then a real thing's weight arriving under them for
    one that comes true. A lie found out goes like a breath let go. Never a chime on its own (Empathic Mimicry's), no whispering
    (Telepathy's), no hum that holds steady (Invisibility's): these wander, and they are always a little behind themselves."""

    def shiver(t, at, long, f, k=1.0, apart=.021):
        """Heat over a road: one airy note and the same note late, both wavering, so it beats against itself and never settles."""
        u = np.clip((t - at) / long, 0, 1)
        gate = np.where((t >= at) & (t < at + long), np.sin(np.pi * u ** .6) ** 1.3, 0)
        out = 0
        for lag, g in ((0, 1), (apart, .8), (apart * 2.3, .45)):
            wander = f * k * (1 + .02 * np.sin(2 * np.pi * 5.3 * (t - lag)) + .013 * np.sin(2 * np.pi * 8.9 * (t - lag) + 1))
            out = out + (sweep(white(len(t)), wander, .035) * 2.2 + sweep(white(len(t)), wander * 2.99, .04) * .8 + tone(wander) * .22) * g
        return out * gate * (.72 + .28 * np.sin(2 * np.pi * 13 * t))

    def air(t, at, long, lo=300, hi=2600):
        """The air folding: wide, soft, and it breathes in before it goes."""
        u = np.clip((t - at) / long, 0, 1)
        return sweep(pink(len(t)), path(t, [(0, lo), (at + long * .55, hi), (t[-1], lo)]), .8) * np.where((t >= at) & (t < at + long), np.sin(np.pi * u ** 1.5), 0)

    def clap(t, at, k=1.0):
        """Two palms, bare and dry, a little cupped: the only hard sound this power has."""
        return (burst(t, .004, 700, 6400, at) * 1.3 + burst(t, .011, 480 * k, 2400 * k, at + .001) * 1.1 +
                burst(t, .009, 600 * k, 3000 * k, at + .007) * .5 + ring(t, 860 * k, .012, at) * .5 + thump(t, 230 * k, 120, .025, at) * .4)

    def weight(t, at, k=1.0, big=1.0):
        """It has a shadow now: the ground takes something it wasn't holding before."""
        return thump(t, 96 * k, 38, .2 * big, at, .05, .004, .4) * 1.3 + burst(t, .03 * big, 120, 1300, at) * .8 + lp(brown(len(t)), 240) * env(t, .008, .24 * big, at) * .7

    def cast(k):
        t = T(.8)
        return reverb(air(t, 0, .5) * .8 + shiver(t, .05, .66, 520, k) * .95, .5, .24, 7000)

    def heavy(k):
        t = T(2.3)
        chord = shiver(t, .05, 1.0, 294, k) + shiver(t, .12, .95, 440, k, .033) * .7 + shiver(t, .2, .85, 588, k, .017) * .5
        return reverb(air(t, 0, .8, 160, 1700) * 1.1 + chord * .7 + clap(t, .92, k * .9) * .9 + weight(t, .97, k * .8, 2.2) * 1.4, 1.1, .3, 5200)

    def charge(k):
        t = T(1.4)
        up = ramp(t, 0, 1.36, 1.5)
        return reverb((shiver(t, 0, 1.4, 392, k) * 1.2 + shiver(t, .3, 1.1, 587, k, .03) * .8) * (.35 + .65 * up) + air(t, 0, 1.4, 200, 3200) * up * .7, .6, .26, 6500)

    def impact(k):
        t = T(.75)
        return reverb(clap(t, 0, k) * .9 + weight(t, .045, k) * 1.25 + shiver(t, .08, .4, 784, k) * .25, .4, .2, 6500)

    def end(k):
        t = T(.85)
        away = path(t, [(0, 620 * k), (.2, 470 * k), (.85, 210 * k)])
        return reverb((sweep(pink(len(t)), away * 2.4, .7) * 1.1 + sweep(white(len(t)), away, .05) * 1.5) * env(t, .05, .24) + shiver(t, 0, .4, 392, k) * .4, .5, .26, 5600)

    def strike(k):
        t = T(.34)
        there = shiver(t, 0, .13, 740, k) * .3 + air(t, 0, .12, 900, 3400) * .4
        return there + thump(t, 186 * k, 82, .05, .1) * 1.1 + burst(t, .012, 380, 3000, .1) * .9

    def dodge(k):
        t = T(.5)
        return reverb(sweep(pink(len(t)), path(t, [(0, 2600 * k), (.18, 900 * k), (.5, 2100 * k)]), .6) * swell(t, .16, .44) + shiver(t, .1, .34, 494, k, .04) * .55, .3, .16, 7000)

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end, strike=strike, dodge=dodge)


POWERS = dict(
    power_amplification=power_amplification, power_absorption=power_absorption,
    cryokinesis=cryokinesis, electrokinesis=electrokinesis, flight=flight, hydrokinesis=hydrokinesis,
    invisibility=invisibility, matter_assembly=matter_assembly, empathic_mimicry=empathic_mimicry, phasing=phasing,
    pyrokinesis=pyrokinesis, quake=quake, radiation=radiation, regeneration=regeneration, shapeshifting=shapeshifting,
    sonic_resonance=sonic_resonance, superspeed=superspeed, telekinesis=telekinesis,
    telepathy=telepathy, time_manipulation=time_manipulation, vibe=vibe,
    aurora=aurora, sunborn=sunborn, worldwalking=worldwalking, redshift=redshift,
    heavyweight=heavyweight,
    shade=shade,
    overgrowth=overgrowth,
    entropy=entropy,
    duplication=duplication,
    mirage=mirage)

VARIANTS = {"cast": 3, "impact": 3, "strike": 3, "dodge": 2, "heavy": 2, "charge": 1, "end": 2}
PITCH = (1.0, 0.94, 1.065)

SUBTITLES = {
    "power_amplification": ("Power surges", "Red lightning booms", "Power builds", "Red spark snaps", "Power drains away", None, None),
    "power_absorption": ("Power is drawn in", "Everything is torn out", "A pull builds", "A grip closes", "Taken power breathes out", None, None),
    "cryokinesis": ("Frost hisses", "Ice groans and shatters", "Frost gathers", "Ice cracks", "Ice melts away", "Ice swishes", "Skates carve"),
    "electrokinesis": ("Electricity zaps", "Thunder cracks", "Charge builds", "Shock lands", "Current fades", "Spark snaps", "Lightning flashes"),
    "flight": ("Wind gusts", "Air booms", "Wind gathers", "Air slams", "Wind settles", None, None),
    "hydrokinesis": ("Water swishes", "Wave crashes", "Water gathers", "Water splashes", "Water drains away", "Water whips", "Water slides"),
    "invisibility": ("Force field hums", "Force field booms", "Force field builds", "Force field thuds", "Force field fades", "Force palm thuds", "Force field shimmers"),
    "matter_assembly": ("Matter assembles", "Construct locks together", "Matter ratchets", "Shard strikes", "Construct comes apart", None, None),
    "empathic_mimicry": ("Echo chimes", "Echoes swell", "Echoes gather", "Echo rings", "Echoes fade", None, None),
    "phasing": ("Earth moves", "Earth thuds", "Ground rumbles", "Rock lands", "Ground settles", "Stone fist swings", "Ground slides"),
    "pyrokinesis": ("Fire whooshes", "Fire roars", "Flames build", "Fire bursts", "Flames die down", "Flame punch", "Flame jets"),
    "quake": ("Ground thumps", "Earth rumbles", "Tremor builds", "Rock cracks", "Ground settles", "Pressure palm thuds", "Ground scrapes"),
    "radiation": ("Radiation crackles", "Reactor booms", "Radiation builds", "Radiation burns", "Radiation cools", None, None),
    "regeneration": ("Heart beats", "Heart surges", "Heartbeat quickens", "Wet blow lands", "Body knits", "Punch lands", "Brawler ducks"),
    "shapeshifting": ("Plates ripple", "Body transforms", "Plates shift", "Plates clank", "Plates settle", None, None),
    "sonic_resonance": ("Note rings", "Chord swells", "Note builds", "Glass rings", "Sound hushes", None, None),
    "superspeed": ("Speedster zips", "Sonic boom", "Speed builds", "Blur strike lands", "Speedster slows", "Blur punches", "Speedster blurs"),
    "telekinesis": ("Telekinesis thrums", "Telekinetic implosion", "Telekinesis builds", "Telekinetic blow", "Telekinesis releases", "Telekinetic swat", "Telekinetic slide"),
    "telepathy": ("Minds whisper", "Psychic storm", "Whispers build", "Psychic stab", "Whispers fade", None, None),
    "time_manipulation": ("Clock ticks", "Clock tolls", "Ticking quickens", "Time cracks", "Ticking slows", None, None),
    "vibe": ("Vibration pulses", "Vibration surges", "Vibration builds", "Vibration strikes", "Vibration fades", None, None),
    "aurora": ("The field whistles", "Iron groans and slams", "Iron rattles", "Iron clanks", "Iron settles home", "Iron knuckles land", "The field slides"),
    "sunborn": ("Light snaps", "Light breaks like dawn", "Light gathers", "Light strikes", "Light dims", "Light snaps from the hip", "Light flickers"),
    "worldwalking": ("Steel sings", "The air tears open", "Glass gathers", "A blade bites", "Shards settle home", "A shard cuts", "A body comes apart"),
    "redshift": ("Something goes past", "Light roars down the road", "Air winds up", "Light goes through", "Light gets home", "A palm goes past", "Somebody was there"),
    "heavyweight": ("Hands take hold", "Something enormous lands", "Weight gathers", "A heavy blow lands", "Something is let go", "A fist lands heavily", "Boots skid in chalk"),
    "shade": ("A shadow slides", "Something closes in the dark", "The light dims", "A shadow strikes", "The light comes back", "A shadow snaps", "Someone drops into the ground"),
    "overgrowth": ("Leaves rustle", "Wood creaks upward", "Something puts down roots", "A pod bursts", "Petals settle", "A green cane whips", "A branch bends"),
    "entropy": ("Dust sifts", "Something old gives way", "Rust creeps", "Rust flakes and falls", "Dust settles", "An open palm lands", "Dust stirs"),
    "duplication": ("Paper opens", "A crowd of one lands together", "Pages riffle", "Several hands land as one", "Paper folds shut", "A hand is laid on", "Paper slips past"),
    "mirage": ("The air shivers", "Something that wasn't there lands", "Heat hums off the ground", "A lie comes true", "The haze clears", "A blow comes from nowhere", "The ground slides open"),
}
CUES = ("cast", "heavy", "charge", "impact", "end", "strike", "dodge")


def seed(*parts):
    return zlib.crc32("/".join(parts).encode())


def build(selected):
    global rng
    written = {}
    for power in selected:
        recipes = POWERS[power]()
        (OUT / power).mkdir(parents=True, exist_ok=True)
        for cue, make in recipes.items():
            names = []
            for v in range(VARIANTS[cue]):
                rng = np.random.default_rng(seed(power, cue, str(v)))
                samples = master(make(PITCH[v]), LOUDNESS[cue])
                name = f"{cue}_{v + 1}"
                write_ogg(OUT / power / f"{name}.ogg", samples)
                names.append(name)
            written[(power, cue)] = names
            print(f"{power:18s} {cue:7s} {len(names)}")
    return written


def every_cue():
    """Every cue of every power, whatever this run rebuilt (sounds.json lists them all)."""
    out = {}
    for power, make in POWERS.items():
        for cue in make():
            out[(power, cue)] = [f"{cue}_{v + 1}" for v in range(VARIANTS[cue])]
    return out


def update_sounds_json():
    file = ASSETS / "sounds.json"
    old = json.loads(file.read_text(encoding="utf-8"))
    entries = {f"power.{power}.{cue}": {"subtitle": f"subtitles.heroesevolved.power.{power}.{cue}",
                                        "sounds": [f"heroesevolved:power/{power}/{n}" for n in names]}
               for (power, cue), names in every_cue().items()}
    # The power cues go where they already were, so a run changes only the entries it adds.
    sounds, placed = {}, False
    for key, value in old.items():
        if key.startswith("power."):
            if not placed:
                sounds.update(entries)
                placed = True
            continue
        sounds[key] = value
    if not placed:
        sounds.update(entries)
    file.write_text(json.dumps(sounds, indent=2) + "\n", encoding="utf-8")


def update_lang():
    file = ASSETS / "lang/en_us.json"
    text = file.read_text(encoding="utf-8")
    lines = []
    for power in POWERS:
        for cue, subtitle in zip(CUES, SUBTITLES[power]):
            if subtitle is not None:
                lines.append(f'  "subtitles.heroesevolved.power.{power}.{cue}": "{subtitle}"')
    pattern = r'\n\s*"subtitles\.heroesevolved\.power\.[^"]+": "[^"]*",?'
    old = list(re.finditer(pattern, text))
    if old and all(a.end() == b.start() for a, b in zip(old, old[1:])) and old[-1].group().endswith(","):
        # Rewrite the block where it already is (anywhere but last), so a run changes only the lines it adds.
        block = "\n" + ",\n".join(lines) + ","
        file.write_text(text[:old[0].start()] + block + text[old[-1].end():], encoding="utf-8")
        return
    text = re.sub(pattern, "", text)
    body = text.rstrip()
    assert body.endswith("}")
    body = body[:-1].rstrip()
    if not body.endswith(","):
        body += ","
    file.write_text(body + "\n" + ",\n".join(lines) + "\n}\n", encoding="utf-8")


if __name__ == "__main__":
    chosen = sys.argv[1:] or list(POWERS)
    unknown = [p for p in chosen if p not in POWERS]
    if unknown:
        sys.exit(f"unknown powers: {unknown}")
    build(chosen)
    update_sounds_json()
    update_lang()
