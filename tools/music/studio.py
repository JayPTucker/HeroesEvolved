"""The studio a track is mixed in: a timeline in bars and beats, buses with their own EQ, level automation and sends, a
real-sounding stereo hall (convolution with an impulse response built here: decorrelated noise decaying faster in the
highs than the lows, with early reflections), tempo-synced delay, the electronic layer the sound brief asks for (pads,
drones, pulses, sub, risers: synthesis as texture, never imitating an instrument), and a master chain (glue compression,
a look-ahead limiter, loudness to a target in LUFS) that keeps a loop seamless.

    song = studio.Song(bpm=88, bars=32)
    strings = song.bus("strings", hall=.35, lowcut=60)
    kit.load("cellos").play(strings.x, song.at(4), "D2", song.beats(8), .6, pan=.35)
    song.master("story_wake_music", out_dir, lufs=-21, loop=True)

Docs: docs/agents/audio.md, "Music: synthesis is retired" and the kit's notes.
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "..", "build", "audio-tools"))
import numpy as np  # noqa: E402
import soundfile as sf  # noqa: E402
from scipy.ndimage import maximum_filter1d  # noqa: E402
from scipy.signal import butter, lfilter, oaconvolve, sosfilt, sosfiltfilt  # noqa: E402

import measure  # noqa: E402

RATE = 44100


# ----------------------------------------------------------------------
# Filters
# ----------------------------------------------------------------------

def highpass(x, f, order=2):
    return sosfilt(butter(order, f, btype="high", fs=RATE, output="sos"), x, axis=0)


def lowpass(x, f, order=2):
    return sosfilt(butter(order, min(f, RATE / 2 - 100), btype="low", fs=RATE, output="sos"), x, axis=0)


def bandpass(x, lo, hi, order=2):
    return sosfilt(butter(order, [lo, min(hi, RATE / 2 - 100)], btype="band", fs=RATE, output="sos"), x, axis=0)


def shelf(x, f, gain_db, kind="low"):
    """A gentle shelf: the signal plus (or minus) its band below/above f."""
    band = lowpass(x, f) if kind == "low" else highpass(x, f)
    return x + (10 ** (gain_db / 20) - 1) * band


def peak(x, f, gain_db, q=1.0):
    bw = f / q
    band = sosfiltfilt(butter(2, [max(20, f - bw / 2), min(RATE / 2 - 100, f + bw / 2)], btype="band", fs=RATE,
                              output="sos"), x, axis=0)
    return x + (10 ** (gain_db / 20) - 1) * band


def saturate(x, drive=1.5):
    """Soft tape-like warmth: a tanh, level-matched."""
    return np.tanh(x * drive) / np.tanh(drive)


def widen(x, amount=1.3):
    mid, side = (x[:, 0] + x[:, 1]) / 2, (x[:, 0] - x[:, 1]) / 2
    side = side * amount
    return np.stack([mid + side, mid - side], axis=1)


# ----------------------------------------------------------------------
# Space
# ----------------------------------------------------------------------

def hall_ir(seconds=3.4, low_rt=3.6, high_rt=1.4, predelay=.024, early=True, seed=7, bright=1.0):
    """A stereo impulse response: decorrelated noise in eight bands, each decaying at its own rate (long lows, shorter
    highs, like a wood-and-plaster hall), a soft onset, and a few early reflections that differ left and right."""
    rng = np.random.default_rng(seed)
    n = int(seconds * RATE)
    t = np.arange(n) / RATE
    edges = [20, 150, 350, 700, 1400, 2800, 5600, 11000, 20000]
    ir = np.zeros((n, 2))
    for i in range(len(edges) - 1):
        lo, hi = edges[i], edges[i + 1]
        centre = np.sqrt(lo * hi)
        k = np.clip(np.log(centre / 150) / np.log(11000 / 150), 0, 1)
        rt = low_rt * (1 - k) + high_rt * k
        noise = rng.normal(0, 1, (n, 2))
        band = sosfilt(butter(2, [lo, min(hi, RATE / 2 - 200)], btype="band", fs=RATE, output="sos"), noise, axis=0)
        level = 1.0 if centre < 5000 else bright * (5000 / centre) ** .5
        ir += band * (10 ** (-3 * t / rt))[:, None] * level
    ir *= np.clip(t / .04, 0, 1)[:, None] ** 1.5
    if early:
        for delay, gain, side in ((.011, .55, 0), (.017, .45, 1), (.023, .4, 0), (.031, .32, 1), (.043, .26, 0),
                                  (.052, .22, 1), (.067, .16, 0)):
            j = int(delay * RATE)
            ir[j, side] += gain * 6
            ir[j + int(.0013 * RATE), 1 - side] += gain * 3.5
    pre = int(predelay * RATE)
    ir = np.concatenate([np.zeros((pre, 2)), ir])
    return (ir / np.sqrt(np.sum(ir ** 2) / 2)).astype(np.float32)


_IRS = {}


def reverb(x, kind="hall"):
    """Fully wet reverb of a stereo signal: each side into its own response, a little crossfeed."""
    if kind not in _IRS:
        _IRS[kind] = {"hall": lambda: hall_ir(), "big": lambda: hall_ir(5.5, 6.0, 2.2, .035, seed=11),
                      "room": lambda: hall_ir(1.2, 1.1, .5, .008, seed=3)}[kind]()
    ir = _IRS[kind]
    a = oaconvolve(x[:, 0], ir[:, 0])[:len(x)]
    b = oaconvolve(x[:, 1], ir[:, 1])[:len(x)]
    out = np.stack([a + .25 * b, b + .25 * a], axis=1)
    return highpass(lowpass(out, 9000), 120)


def delay(x, seconds, feedback=.35, mix=.3, tone=3500, pingpong=True):
    """Tempo-synced echoes, darkening each repeat, bouncing between the sides."""
    d = int(seconds * RATE)
    out = np.zeros_like(x)
    tap = x.copy()
    level = mix
    for k in range(10):
        tap = lowpass(np.roll(tap, d, axis=0), tone)
        tap[:d] = 0
        if pingpong:
            tap = tap[:, ::-1]
        out += tap * level
        level *= feedback
        if level < .01:
            break
    return out


# ----------------------------------------------------------------------
# The electronic layer (texture, never an imitation of an instrument)
# ----------------------------------------------------------------------

def _blep(phase, dt):
    out = np.zeros_like(phase)
    a = phase < dt
    t = phase[a] / dt[a]
    out[a] = t + t - t * t - 1
    b = phase > 1 - dt
    t = (phase[b] - 1) / dt[b]
    out[b] = t * t + t + t + 1
    return out


def saw(freq, n, rng, phase0=None):
    """A band-limited sawtooth (polyBLEP). `freq` may be a number or a per-sample array."""
    f = np.broadcast_to(np.asarray(freq, float), (n,))
    dt = f / RATE
    phase = (np.cumsum(dt) + (rng.uniform() if phase0 is None else phase0)) % 1.0
    return 2 * phase - 1 - _blep(phase, dt)


def hz(note):
    from kit import midi
    return 440.0 * 2 ** ((midi(note) - 69) / 12)


def pad(notes, seconds, rng, voices=6, detune=11, cutoff=(500, 1600), motion=.07, attack=1.5, release=2.0):
    """An analogue-style pad: detuned saws spread across the sides, through a filter that slowly opens and closes
    (two filtered copies crossfaded by a slow wave, so it never zips), with a soft chorus. Stereo (n, 2)."""
    n = int((seconds + release) * RATE)
    t = np.arange(n) / RATE
    raw = np.zeros((n, 2))
    for note in notes:
        f0 = hz(note)
        for v in range(voices):
            cents = detune * (v / (voices - 1) * 2 - 1) if voices > 1 else 0
            drift = 1 + .0015 * np.sin(2 * np.pi * rng.uniform(.05, .15) * t + rng.uniform(0, 6.3))
            s = saw(f0 * 2 ** (cents / 1200) * drift, n, rng)
            pan = (v / (voices - 1) * 2 - 1) * .8 if voices > 1 else 0
            raw[:, 0] += s * np.cos((pan + 1) * np.pi / 4)
            raw[:, 1] += s * np.sin((pan + 1) * np.pi / 4)
    raw /= max(1, len(notes) * voices) ** .5
    dark = lowpass(raw, cutoff[0], 2)
    bright = lowpass(raw, cutoff[1], 2)
    mix = .5 + .5 * np.sin(2 * np.pi * motion * t + rng.uniform(0, 6.3))
    x = dark * (1 - mix[:, None]) + bright * mix[:, None]
    env = np.clip(t / attack, 0, 1) ** 2 * np.clip((seconds + release - t) / release, 0, 1)
    return (x * env[:, None]).astype(np.float32)


def drone(note, seconds, rng, attack=4.0, release=4.0, air=.25):
    """A deep, slowly breathing drone: two detuned saws through a low filter, an octave sine under them, and a breath
    of filtered noise ("air") that swells with it."""
    n = int(seconds * RATE)
    t = np.arange(n) / RATE
    f0 = hz(note)
    body = saw(f0 * 1.002, n, rng) + saw(f0 * .998, n, rng)
    body = lowpass(body, 280, 2)
    sine = np.sin(2 * np.pi * f0 / 2 * t) * .5
    breathe = .75 + .25 * np.sin(2 * np.pi * .06 * t + rng.uniform(0, 6.3))
    noise = bandpass(rng.normal(0, 1, (n, 2)), 300, 2400) * air
    noise *= (.6 + .4 * np.sin(2 * np.pi * .045 * t + rng.uniform(0, 6.3)))[:, None]
    mono = (body * .5 + sine) * breathe
    x = np.stack([mono, mono], axis=1) * .5 + noise * .3
    env = np.clip(t / attack, 0, 1) ** 2 * np.clip((seconds - t) / release, 0, 1)
    return (x * env[:, None]).astype(np.float32)


def pluck(note, rng, length=.32, cutoff=2200, decay=9.0):
    """One soft electronic pulse note: a saw with a closing filter envelope, rounded at the front."""
    n = int(length * RATE)
    t = np.arange(n) / RATE
    s = saw(hz(note), n, rng) * .7 + saw(hz(note) * 1.004, n, rng) * .3
    env = np.minimum(1, t / .004) * np.exp(-t * decay)
    # The filter closes as the note dies: three fixed filters blended by the envelope.
    a, b, c = lowpass(s, cutoff * .25), lowpass(s, cutoff * .6), lowpass(s, cutoff)
    e = np.exp(-t * decay * .8)
    x = c * e ** 2 + b * (e - e ** 2) * 2 + a * (1 - e)
    return (x * env).astype(np.float32)


def sub(note, seconds, attack=.02, release=.4, drop=0.0):
    """A sine sub with a touch of second harmonic (so it reads on small speakers), optionally falling `drop` semitones."""
    n = int((seconds + release) * RATE)
    t = np.arange(n) / RATE
    f = hz(note) * 2 ** (-drop * np.clip(t / max(seconds, .01), 0, 1) / 12)
    ph = 2 * np.pi * np.cumsum(f) / RATE
    x = np.sin(ph) + .18 * np.sin(2 * ph)
    env = np.minimum(1, t / attack) * np.clip((seconds + release - t) / release, 0, 1)
    return np.stack([x * env, x * env], axis=1).astype(np.float32)


def riser(seconds, rng, lo=300, hi=6000):
    """A swell of filtered noise rising into the next section (the end is the arrival)."""
    n = int(seconds * RATE)
    t = np.arange(n) / RATE
    noise = rng.normal(0, 1, (n, 2))
    k = (t / seconds) ** 2
    lowband, highband = bandpass(noise, lo, lo * 3), bandpass(noise, hi / 3, hi)
    x = lowband * (1 - k[:, None]) + highband * k[:, None]
    return (x * (k ** 1.5)[:, None] * .5).astype(np.float32)


def reverse_swell(x, seconds):
    """A recorded hit played backwards, so it swells into its downbeat: the last `seconds` of the reversed sound."""
    r = x[::-1]
    n = int(seconds * RATE)
    r = r[-n:] if len(r) > n else r
    fade = np.linspace(0, 1, len(r)) ** 2
    return (r * fade[:, None]).astype(np.float32)


# ----------------------------------------------------------------------
# The song
# ----------------------------------------------------------------------

class Bus:
    def __init__(self, song, name, gain=0.0, hall=0.0, room=0.0, big=0.0, lowcut=None, highcut=None, eq=None,
                 echo=None, width=1.0, drive=None, stops=True):
        self.song, self.name, self.stops = song, name, stops
        self.x = np.zeros((song.frames, 2), np.float32)
        self.gain, self.hall, self.room, self.big = gain, hall, room, big
        self.lowcut, self.highcut, self.eq, self.echo, self.width, self.drive = lowcut, highcut, eq or [], echo, width, drive
        self.points = []

    def automate(self, *points):
        """Level in dB over time: (seconds, dB) pairs, held flat before the first and after the last."""
        self.points.extend(points)
        return self

    def processed(self):
        x = self.x.astype(np.float64)
        if self.lowcut:
            x = highpass(x, self.lowcut)
        if self.highcut:
            x = lowpass(x, self.highcut)
        for kind, f, g in self.eq:
            x = shelf(x, f, g, kind) if kind in ("low", "high") else peak(x, f, g)
        if self.drive:
            x = saturate(x, self.drive)
        if self.width != 1.0:
            x = widen(x, self.width)
        if self.echo:
            x = x + delay(x, *self.echo)
        level = 10 ** (self.gain / 20)
        if self.points:
            pts = sorted(self.points)
            t = np.arange(len(x)) / RATE
            db = np.interp(t, [p[0] for p in pts], [p[1] for p in pts])
            level = level * (10 ** (db / 20))[:, None]
        return x * level


class Song:
    def __init__(self, bpm, bars, tail=8.0, beats_per_bar=4, seed=1):
        self.bpm, self.bars, self.per_bar = bpm, bars, beats_per_bar
        self.beat = 60.0 / bpm
        self.bar = beats_per_bar * self.beat
        self.length = bars * self.bar
        self.tail = tail
        self.frames = int((self.length + tail) * RATE)
        self.rng = np.random.default_rng(seed)
        self.buses = []
        self.stops = []

    def stop(self, start, end):
        """A full stop: every bus that obeys stops falls silent from `start` to `end` seconds (its reverb rings on into
        the hole), so what lands after it (a stinger) hits out of silence."""
        self.stops.append((start, end))

    def at(self, bar, beat=0.0):
        """Seconds at a bar (counted from 0) and beat."""
        return bar * self.bar + beat * self.beat

    def beats(self, n):
        return n * self.beat

    def human(self, seconds, amount=.006):
        return seconds + self.rng.normal(0, amount)

    def bus(self, name, **kw):
        b = Bus(self, name, **kw)
        self.buses.append(b)
        return b

    def report(self, sections):
        """Prints each bus's share of each named section ({"theme": (start_s, end_s), ...}): its ungated K-weighted
        loudness over the whole section, dry, so a part that plays briefly reads as quiet."""
        names = list(sections)
        print("%-14s" % "bus" + "".join("%9s" % n[:8] for n in names))
        for b in self.buses:
            xk = measure.k_weight(b.processed(), RATE)
            row = []
            for n in names:
                a, e = (int(s * RATE) for s in sections[n])
                ms = np.mean(xk[a:e] ** 2, axis=0).sum()
                row.append(-0.691 + 10 * np.log10(ms + 1e-12))
            print("%-14s" % b.name + "".join("%9.1f" % v for v in row))

    def report_bands(self):
        """Prints each bus's share of the whole mix's energy in each band (dry), to find what makes a mix bright or
        heavy."""
        edges = [(0, 60, "sub"), (60, 250, "low"), (250, 1000, "lowmid"), (1000, 4000, "mid"), (4000, 22000, "top")]
        spectra = {}
        for b in self.buses:
            x = b.processed().mean(axis=1)
            spec = np.abs(np.fft.rfft(x)) ** 2
            spectra[b.name] = spec
        f = np.fft.rfftfreq(self.frames, 1 / RATE)
        total = {name: sum(s[(f >= lo) & (f < hi)].sum() for s in spectra.values()) for lo, hi, name in edges}
        print("%-14s" % "bus" + "".join("%8s" % e[2] for e in edges) + "  centroid")
        for name, s in spectra.items():
            row = [s[(f >= lo) & (f < hi)].sum() / (total[n] + 1e-12) for lo, hi, n in edges]
            print("%-14s" % name + "".join("%8.2f" % v for v in row) + "  %6.0f" % ((f * s).sum() / (s.sum() + 1e-12)))

    def mix(self):
        dry = np.zeros((self.frames, 2))
        sends = {"hall": np.zeros((self.frames, 2)), "room": np.zeros((self.frames, 2)), "big": np.zeros((self.frames, 2))}
        gate = np.ones(self.frames)
        ramp = int(.02 * RATE)
        for a, e in self.stops:
            i, j = int(a * RATE), int(e * RATE)
            gate[i:j] = np.minimum(gate[i:j], .03)
            gate[max(0, i - ramp):i] = np.minimum(gate[max(0, i - ramp):i], np.linspace(1, .03, i - max(0, i - ramp)))
            gate[j:j + ramp] = np.minimum(gate[j:j + ramp], np.linspace(.03, 1, len(gate[j:j + ramp])))
        for b in self.buses:
            x = b.processed()
            if b.stops and self.stops:
                x = x * gate[:, None]
            dry += x
            for kind in sends:
                amount = getattr(b, kind)
                if amount:
                    sends[kind] += x * amount
        wet = sum(reverb(v, k) for k, v in sends.items() if np.any(v))
        return dry + wet

    def master(self, name, out_dir, lufs=-21.0, loop=False, preview_dir=None, ceiling=.89):
        x = self.mix()
        n = int(self.length * RATE)
        if loop:
            # The tail rings on into the start, so the loop joins itself.
            head = x[:n].copy()
            head[:len(x) - n] += x[n:]
            x = head
        x = finish(x, lufs, loop, ceiling)
        os.makedirs(out_dir, exist_ok=True)
        path = os.path.join(out_dir, name + ".ogg")
        write_ogg(path, x)
        if preview_dir:
            os.makedirs(preview_dir, exist_ok=True)
            sf.write(os.path.join(preview_dir, name + ".wav"), x.astype(np.float32), RATE, subtype="PCM_16")
        return path, x


def compress(x, threshold_db=-18.0, ratio=2.0, window=.08, loop=False):
    """Glue: a gentle RMS compressor (the level is smoothed over `window`), the same gain on both sides."""
    pad_n = int(2 * RATE) if loop else 0
    y = np.concatenate([x[-pad_n:], x]) if loop else x
    power = np.mean(y ** 2, axis=1)
    a = np.exp(-1 / (window * RATE))
    env = lfilter([1 - a], [1, -a], power)
    if loop:
        env = env[pad_n:]
    db = 10 * np.log10(env + 1e-12)
    over = np.maximum(0, db - threshold_db)
    gain = 10 ** (-(over - over / ratio) / 20)
    return x * gain[:, None]


def limit(x, ceiling=.89, lookahead=.005, release=.08, loop=False):
    """A look-ahead peak limiter: never over `ceiling`, gain changes smoothed so it doesn't distort."""
    pad_n = int(RATE) if loop else 0
    y = np.concatenate([x[-pad_n:], x, x[:pad_n]]) if loop else x
    need = np.minimum(1.0, ceiling / (np.abs(y).max(axis=1) + 1e-12))
    la = max(1, int(lookahead * RATE))
    held = -maximum_filter1d(-need, size=2 * la + 1)
    a = np.exp(-1 / (release * RATE))
    smooth = lfilter([1 - a], [1, -a], held - 1) + 1
    gain = np.minimum(held, smooth)
    y = y * gain[:, None]
    if loop:
        y = y[pad_n:pad_n + len(x)]
    return np.clip(y, -ceiling, ceiling)


def finish(x, lufs=-21.0, loop=False, ceiling=.89):
    x = x - x.mean(axis=0)
    x = compress(x, -20, 1.8, .1, loop)
    for _ in range(3):
        now = measure.lufs(x, RATE)
        x = x * 10 ** ((lufs - now) / 20)
        x = limit(x, ceiling, loop=loop)
    if not loop:
        fade = int(.05 * RATE)
        x[-fade:] *= np.linspace(1, 0, fade)[:, None]
    return x


def write_ogg(path, x, quality=.25):
    """Stereo Ogg Vorbis, written in blocks (libsndfile's encoder overflows the stack on a long write)."""
    with sf.SoundFile(path, "w", RATE, 2, format="OGG", subtype="VORBIS", compression_level=quality) as f:
        x = x.astype(np.float32)
        for i in range(0, len(x), 4096):
            f.write(x[i:i + 4096])
