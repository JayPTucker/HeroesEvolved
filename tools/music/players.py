"""The session players: the same recorded libraries as kit.py, played so that nothing gives them away as samples.

kit.py evened an instrument's level on ONE note and trusted the library for the rest. Measured (December 25, 2026), the
library can't be trusted: neighbouring notes differ by up to 9 dB, a glass was 58 cents sharp, the quiet layers carry
hiss only 35 dB under the note, the stereo image jumps from note to note, and soft notes speak anything from 0.1 to 1.8
seconds late. That is what the user heard as "really poor quality". Here every single recording is measured before it is
played, and put right:

- **in tune:** its pitch is measured to a cent over six harmonics and corrected;
- **in balance:** its K-weighted loudness is evened, so a melody's loudness is the player's, never the library's;
- **in place:** its side signal is held to one width per instrument, its sides evened;
- **clean:** only the loud layers of the strings are used (noise 60 dB and more under them); softness is made the way a
  desk of players makes it, darker as well as quieter;
- **on time:** it starts where it speaks.

    piano = players.Piano()
    piano.play(out, start, "C5", ring, velocity)
    violins = players.Strings("violins")
    violins.line(out, [(start, "Ab5", seconds), ...], dyn=[(t, 0..1), ...])
    players.cloud(out, start, seconds, ["F3", "C4"], source="violas")   # a recorded instrument held still: the pads

`out` is (n, 2) float32 at RATE. Docs: docs/agents/audio.md, "The session players".
"""
import functools
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import kit  # noqa: E402  (first: it puts build/audio-tools on the path)
import numpy as np  # noqa: E402
from fractions import Fraction  # noqa: E402
from scipy.ndimage import uniform_filter1d  # noqa: E402
from scipy.signal import butter, resample_poly, sosfilt, sosfiltfilt  # noqa: E402

import measure  # noqa: E402
import orchestra  # noqa: E402

RATE = 44100
REF = -20.0  # K-weighted loudness (dB) every recording is evened to


def midi(note):
    return orchestra.midi(note) if isinstance(note, str) else note


def hz(note):
    return 440.0 * 2 ** ((midi(note) - 69) / 12)


def db(x):
    return 10 ** (x / 20)


def lowpass(x, f, order=2):
    return sosfilt(butter(order, min(f, RATE * .45), fs=RATE, output="sos"), x, axis=0)


def highpass(x, f, order=2):
    return sosfilt(butter(order, f, btype="high", fs=RATE, output="sos"), x, axis=0)


# ----------------------------------------------------------------------
# Measuring one recording
# ----------------------------------------------------------------------

def loudness(x):
    """K-weighted loudness of a stretch, ungated."""
    k = measure.k_weight(x.astype(np.float64), RATE)
    return -0.691 + 10 * np.log10(np.mean(k ** 2, axis=0).sum() + 1e-12)


def tuning(x, note):
    """(octaves, cents) between the pitch a recording is named and the one it sounds: the shift whose first six harmonics
    hold the most of its spectrum and whose half-harmonics the least."""
    n = min(len(x), int(2.5 * RATE))
    seg = x[:n].mean(axis=1) * np.hanning(n)
    size = 1 << int(np.ceil(np.log2(n)) + 2)
    spec = np.abs(np.fft.rfft(seg, size))
    step = RATE / size
    cents = np.arange(-70, 71, 1.0)
    best = (-1e30, 0, 0.0)
    for octave in (-2, -1, 0, 1, 2):
        f0 = hz(note) * 2.0 ** octave
        if not 25 < f0 < 5000:
            continue
        f = f0 * 2 ** (cents / 1200)
        score = np.zeros(len(cents))
        for h in range(1, 7):
            for k, w in ((h, 1.0), (h - .5, -.7)):
                i = np.round(f * k / step).astype(int)
                ok = i < len(spec)
                score[ok] += w * np.sqrt(spec[i[ok]])
        j = int(np.argmax(score))
        if score[j] > best[0]:
            best = (score[j], octave, cents[j])
    return best[1], best[2]


def speaks(x, below=26.0):
    """The frame a recording starts to sound at: the first 5 ms within `below` dB of its loudest."""
    hop = int(.005 * RATE)
    n = len(x) // hop
    e = np.sqrt(np.mean(x[:n * hop].mean(axis=1).reshape(n, hop) ** 2, axis=1)) + 1e-9
    return int(np.argmax(e > e.max() * db(-below))) * hop


def seated(x, width):
    """Evens the two sides and holds the side signal to `width` (its share of the middle's energy)."""
    left, right = np.sqrt(np.mean(x ** 2, axis=0)) + 1e-9
    x = x * np.array([np.sqrt(right / left), np.sqrt(left / right)])
    mid, side = x.mean(axis=1), (x[:, 0] - x[:, 1]) / 2
    # Two spaced microphones can put a note mostly in the side: then the stronger of the two is the middle.
    if np.sum(side ** 2) > np.sum(mid ** 2):
        mid, side = side, mid
    have = np.sum(side ** 2) / (np.sum(mid ** 2) + 1e-12)
    if have > width:
        side = side * np.sqrt(width / have)
    return np.stack([mid + side, mid - side], axis=1).astype(np.float32)


def pitched(x, ratio):
    """Resampled so it sounds `ratio` times as high (polyphase, no interpolation dullness)."""
    if abs(ratio - 1) < 2e-5:
        return x
    f = Fraction(1 / ratio).limit_denominator(900)
    return resample_poly(x, f.numerator, f.denominator, axis=0).astype(np.float32)


# ----------------------------------------------------------------------
# A library instrument, every recording measured
# ----------------------------------------------------------------------

class Library:
    """The recordings of one kit.KIT instrument: regions[note][layer] = paths, notes corrected to what really sounds."""

    def __init__(self, name, width=.3, held=False):
        import glob
        import re
        root, pattern, rx, _, extra = kit.KIT[name]
        self.name, self.width, self.held = name, width, held
        layers = extra.get("layers")
        self.regions = {}
        for path in sorted(glob.glob(os.path.join(root, pattern))):
            m = re.search(rx, os.path.basename(path))
            if not m:
                continue
            d = m.groupdict()
            layer = d.get("v") or "1"
            layer = layers.index(layer) if layers else int(layer)
            self.regions.setdefault(orchestra.midi(d["n"]), {}).setdefault(layer, []).append(path)
        if not self.regions:
            raise FileNotFoundError("no recordings for %s: is build/%s downloaded?" % (name, os.path.basename(root)))
        # The library numbers some octaves a step off, for a whole instrument at a time: the median says by how much.
        notes = sorted(self.regions)
        votes = [tuning(self._raw(self._top(n)), n)[0] for n in notes[::max(1, len(notes) // 7)]]
        self.shift = 12 * int(np.median(votes))
        self.regions = {n + self.shift: v for n, v in self.regions.items()}

    def _top(self, note):
        return self.regions[note][max(self.regions[note])][0]

    @functools.lru_cache(maxsize=None)
    def _raw(self, path):
        x, rate = orchestra.read(path)
        if rate != RATE:
            x = pitched(x, rate / RATE)
        return x[speaks(x):]

    @functools.lru_cache(maxsize=None)
    def ready(self, path, note):
        """A recording put right: (frames, cents it was out)."""
        x = seated(self._raw(path), self.width)
        _, cents = tuning(x[int(.12 * RATE):], note) if not self.held else (0, self._held_cents(x, note))
        if self.held:
            # Held notes: even out the bow's own swells too (the arrangement shapes them), then level on the middle.
            power = uniform_filter1d(np.mean(x.astype(np.float64) ** 2, axis=1), int(.45 * RATE), mode="nearest")
            env = np.sqrt(np.maximum(power, 0)) + 1e-7
            body = env[int(.3 * RATE):int(len(env) * .8)]
            x = x * (np.clip(np.median(body) / env, .25, 4) ** .8)[:, None].astype(np.float32)
            level = loudness(x[int(.5 * RATE):int(len(x) * .75)])
        else:
            level = loudness(x[:int(.9 * RATE)])
        return x * db(REF - level), cents

    @staticmethod
    def _held_cents(x, note):
        """A bowed note wanders with its vibrato: the middle of what it sounds (the centre of the energy round each of
        its first harmonics) over the stretch the players use."""
        starts = np.linspace(.4, max(.5, len(x) / RATE * .8 - 2.6), 4)
        rough = float(np.median([tuning(x[int(a * RATE):], note)[1] for a in starts]))
        seg = x[int(.4 * RATE):int(len(x) * .8)].mean(axis=1)
        spec = np.abs(np.fft.rfft(seg * np.hanning(len(seg)))) ** 2
        freqs = np.fft.rfftfreq(len(seg), 1 / RATE)
        found, weights = [], []
        for h in range(1, 5):
            centre = hz(note) * h * 2 ** (rough / 1200)
            sel = (freqs > centre * 2 ** (-45 / 1200)) & (freqs < centre * 2 ** (45 / 1200))
            if sel.sum() > 5 and centre < 6000:
                found.append(1200 * np.log2((spec[sel] * freqs[sel]).sum() / spec[sel].sum() / (hz(note) * h)))
                weights.append(np.sqrt(spec[sel].sum()))
        return float(np.average(found, weights=weights))

    def near(self, note, count=1, layer=1.0):
        """The `count` recordings nearest `note`, from the layer at `layer` (0 softest, 1 loudest): (note, path)."""
        found = sorted(self.regions, key=lambda n: (abs(n - note), n))[:count]
        out = []
        for n in found:
            layers = sorted(self.regions[n])
            out.append((n, self.regions[n][layers[int(round(layer * (len(layers) - 1)))]]))
        return out

    @functools.lru_cache(maxsize=None)
    def tuned(self, path, sampled, note, detune=0.0):
        x, cents = self.ready(path, sampled)
        return pitched(x, 2 ** ((note - sampled) / 12 + (detune - cents) / 1200))


@functools.lru_cache(maxsize=None)
def library(name, width=.3, held=False):
    return Library(name, width, held)


def put(out, start, x, pan=0.0, gain=1.0):
    kit.add(out, start, x * gain, pan)


# ----------------------------------------------------------------------
# Struck and plucked
# ----------------------------------------------------------------------

class Piano:
    """The Steinway B, close: soft notes are darker, not just quieter; a note rings by itself until its damper falls."""

    def __init__(self, name="piano", width=.22, soft=9.0, span=26.0, seed=5):
        self.lib, self.soft, self.span = library(name, width), soft, span
        self.rng = np.random.default_rng(seed)

    def play(self, out, start, note, ring, velocity=.5, pan=None, damper=.45):
        note = midi(note)
        v = float(np.clip(velocity, .02, 1))
        sampled, paths = self.lib.near(note, 1, .0 if v < .5 else .5 if v < .8 else 1.0)[0]
        x = self.lib.tuned(paths[0], sampled, note)
        n = min(len(x), int((ring + damper * 4) * RATE))
        x = x[:n].copy()
        # The hammer: less of it, and less above it, the softer the key goes down.
        dark = lowpass(x, 1100, 1)
        x = dark + (x - dark) * db(-self.soft * (1 - v) * 1.5)
        end = int(ring * RATE)
        if end < n:
            t = np.arange(n - end) / RATE
            x[end:] *= np.exp(-t / damper * 2.2)[:, None]
            tail = min(int(.03 * RATE), n - end)
            x[-tail:] *= np.linspace(1, 0, tail)[:, None]
        k = max(1, int(.0015 * RATE))
        x[:k] *= np.linspace(0, 1, k)[:, None]
        pan = float(np.clip((note - 64) / 48, -.45, .45)) if pan is None else pan
        put(out, start, x, pan, db(-self.span * (1 - v)))


class Struck:
    """A mallet or a pluck: kalimba, marimba, vibraphone, harp, chimes."""

    def __init__(self, name, width=.2, seed=9):
        self.lib = library(name, width)
        self.rng = np.random.default_rng(seed)
        self.turn = {}

    def play(self, out, start, note, velocity=.5, ring=6.0, pan=0.0, tone=6000, detune=0.0):
        note = midi(note)
        sampled, paths = self.lib.near(note, 1, velocity)[0]
        i = self.turn.get(sampled, 0)
        self.turn[sampled] = i + 1
        x = self.lib.tuned(paths[i % len(paths)], sampled, note, detune)
        x = x[:int(ring * RATE)].copy()
        fade = min(len(x) // 2, int(.4 * RATE))
        x[-fade:] *= (np.cos(np.linspace(0, np.pi / 2, fade)) ** 2)[:, None]
        k = int(.0015 * RATE)
        x[:k] *= np.linspace(0, 1, k)[:, None]
        put(out, start, lowpass(x, tone, 1), pan, db(-24 * (1 - velocity)))


# ----------------------------------------------------------------------
# Bowed
# ----------------------------------------------------------------------

class Strings:
    """A string section made bigger than the one recorded: each note is played by three desks, three neighbouring
    recordings brought to the same pitch a few cents and a few hundredths of a second apart, so no single recording's
    vibrato or bow change can be picked out. Dynamics change the colour with the level."""

    DESKS = {"violins": 3, "violas": 3, "cellos": 3, "basses": 2, "horns": 2}

    def __init__(self, name, width=.35, pan=0.0, seed=3):
        self.name, self.pan = name, pan
        self.lib = library(name, width, held=True)
        self.rng = np.random.default_rng(seed)

    def held(self, path, sampled, note, n, detune):
        """`n` frames of a held note from a random place past its attack, joined out of long crossfades."""
        x = self.lib.tuned(path, sampled, note, round(detune, 1))
        lo, hi = int(.35 * RATE), int(len(x) * .8)
        fade = min(int(1.1 * RATE), (hi - lo) // 3)
        at = lo + int(self.rng.uniform(0, .3) * (hi - lo - fade))
        y = x[at:hi].copy()
        up, down = np.sin(np.linspace(0, np.pi / 2, fade))[:, None], np.cos(np.linspace(0, np.pi / 2, fade))[:, None]
        while len(y) < n:
            s = lo + int(self.rng.uniform(0, .45) * (hi - lo - fade))
            seg = x[s:hi]
            y = np.concatenate([y[:-fade], y[-fade:] * down + seg[:fade] * up, seg[fade:]])
        return y[:n]

    def play(self, out, start, note, seconds, dyn=.5, attack=.5, release=.9, pan=None):
        """`dyn` is how hard they lean on the bow: a number, or [(seconds from the start, 0..1), ...]."""
        note = midi(note)
        n = int((seconds + release) * RATE)
        t = np.arange(n) / RATE
        points = dyn if isinstance(dyn, (list, tuple)) else [(0, dyn)]
        d = np.interp(t, [p[0] for p in points], [p[1] for p in points])
        d = np.clip(d, .02, 1)
        desks = self.lib.near(note, self.DESKS.get(self.name, 2), 1.0)
        x = np.zeros((n, 2), np.float32)
        for k, (sampled, paths) in enumerate(desks):
            y = self.held(paths[0], sampled, note, n, (0, 4, -4)[k] + self.rng.uniform(-1, 1))
            late = int(self.rng.uniform(0, .035) * RATE)
            y = np.concatenate([np.zeros((late, 2), np.float32), y])[:n]
            kit.add(x, 0, y * (1.0 if k == 0 else .75), (k - (len(desks) - 1) / 2) * .28)
        x /= np.sqrt(1 + .56 * (len(desks) - 1))
        # Softly: the bow's edge goes first. Three colours of the same sound, blended by how hard they play.
        dark, warm = lowpass(x, 520, 1), lowpass(x, 1500, 1)
        full = lowpass(x, 6500, 1)
        a, b = np.clip(d * 2, 0, 1)[:, None], np.clip(d * 2 - 1, 0, 1)[:, None]
        x = (dark * (1 - a) + warm * a) * (1 - b) + full * b
        env = np.sin(np.clip(t / attack, 0, 1) * np.pi / 2) ** 2
        off = np.clip((t - seconds) / release, 0, 1)
        env = env * np.cos(off * np.pi / 2) ** 2
        gain = env * 10 ** (-24 * (1 - d) / 20)
        put(out, start, (x * gain[:, None]).astype(np.float32), self.pan if pan is None else pan)

    def line(self, out, notes, dyn, attack=.16, overlap=.22, first=.5, last=1.4, pan=None):
        """A sung line: [(start, note, seconds), ...]; each note grows out of the one before. `dyn` is in song time."""
        ts, vs = [p[0] for p in dyn], [p[1] for p in dyn]
        for i, (start, note, seconds) in enumerate(notes):
            end = start + seconds
            inside = [(s - start, v) for s, v in dyn if start < s < end + 1]
            shape = [(0, float(np.interp(start, ts, vs)))] + inside + [(seconds + 1, float(np.interp(end + 1, ts, vs)))]
            begin = start - (0 if i == 0 else overlap * .5)
            self.play(out, begin, note, end - begin + (0 if i == len(notes) - 1 else overlap * .5), shape,
                      attack=first if i == 0 else attack, release=last if i == len(notes) - 1 else overlap * 1.6, pan=pan)


# ----------------------------------------------------------------------
# Clouds: the pads, made of the recorded instruments themselves
# ----------------------------------------------------------------------

def still(x, seconds, window=.5, seed=1, side=.6):
    """A recording held perfectly still and let shimmer: overlapping windows of its spectrum with their phases thrown
    away, creeping through it. What an oscillator pad is not: every partial is the instrument's own."""
    rng = np.random.default_rng(seed)
    size = int(window * RATE) // 2 * 2
    hop = size // 2
    n = int(seconds * RATE) + size
    out = np.zeros((n + size, 2))
    w = (1 - np.linspace(-1, 1, size) ** 2) ** 1.25
    mono = x.mean(axis=1)
    lo, hi = int(.4 * RATE), max(int(.4 * RATE) + 1, int(len(mono) * .75) - size)
    frames = n // hop + 1
    for i in range(frames):
        # Back and forth through the recording, never past its ends.
        where = lo + (hi - lo) * (.5 - .5 * np.cos(np.pi * (i / max(1, frames - 1)) * 1.7 + rng.uniform(0, .25)))
        seg = mono[int(where):int(where) + size]
        if len(seg) < size:
            seg = np.pad(seg, (0, size - len(seg)))
        mag = np.abs(np.fft.rfft(seg * w))
        a = np.fft.irfft(mag * np.exp(2j * np.pi * rng.random(len(mag))), size) * w
        b = np.fft.irfft(mag * np.exp(2j * np.pi * rng.random(len(mag))), size) * w * side
        out[i * hop:i * hop + size, 0] += a + b
        out[i * hop:i * hop + size, 1] += a - b
    return out[hop:hop + int(seconds * RATE)].astype(np.float32)


@functools.lru_cache(maxsize=None)
def _choir_source(vowel, take):
    c = kit.choir()
    x, base, _ = c.takes[vowel][take % len(c.takes[vowel])]
    x = seated(x, .3)
    return x * db(REF - loudness(x)), base


def cloud(out, start, seconds, notes, source="violas", level=.5, attack=2.5, release=3.0, window=.5, tone=2500, pan=0.0,
          seed=1, side=.6):
    """A chord held still. `source` is a string section, or "choir:oo" (any of kit.VOWELS)."""
    for k, name in enumerate(notes):
        note = midi(name)
        if source.startswith("choir:"):
            while note > 60:   # the crowd sings near F3; much further and it stops sounding like people
                note -= 12
            x, base = _choir_source(source[6:], k)
            x = pitched(x, hz(note) / base)
        else:
            lib = library(source, .3, True)
            sampled, paths = lib.near(note, 1, 1.0)[0]
            x = lib.tuned(paths[0], sampled, note)
        y = still(x, seconds + release, window, seed * 101 + k, side)
        y = lowpass(y, tone, 2)
        y *= db(REF - loudness(y))
        t = np.arange(len(y)) / RATE
        env = np.sin(np.clip(t / attack, 0, 1) * np.pi / 2) ** 2 * np.cos(np.clip((t - seconds) / release, 0, 1) * np.pi / 2) ** 2
        put(out, start, y * env[:, None].astype(np.float32), pan + (k / max(1, len(notes) - 1) - .5) * .5,
            db(-24 * (1 - level)) / len(notes) ** .5)


# ----------------------------------------------------------------------
# The room
# ----------------------------------------------------------------------

@functools.lru_cache(maxsize=None)
def room(low=4.2, high=1.1, predelay=.028, seed=21, build=.035):
    """A true-stereo hall (left and right each into both sides): dense noise in ten bands, each dying at its own rate, the
    lows slowest, rising over `build` seconds so nothing slaps back."""
    rng = np.random.default_rng(seed)
    n = int((low * 1.15) * RATE)
    t = np.arange(n) / RATE
    edges = [60, 120, 240, 420, 750, 1300, 2300, 4000, 7000, 12000, 18000]
    irs = np.zeros((4, n))
    for i in range(len(edges) - 1):
        centre = np.sqrt(edges[i] * edges[i + 1])
        k = np.clip(np.log(centre / 150) / np.log(10000 / 150), 0, 1)
        rt = low * (high / low) ** (k ** 1.4)
        sos = butter(2, [edges[i], edges[i + 1]], btype="band", fs=RATE, output="sos")
        irs += sosfilt(sos, rng.normal(0, 1, (4, n)), axis=1) * 10 ** (-3 * t / rt)
    irs *= np.clip(t / build, 0, 1) ** 1.3
    irs[1:3] *= .7
    irs = np.concatenate([np.zeros((4, int(predelay * RATE))), irs], axis=1)
    return (irs / np.sqrt(np.sum(irs[0] ** 2 + irs[1] ** 2))).astype(np.float32)


def reverb(x, lowcut=170, highcut=7000, **shape):
    from scipy.signal import oaconvolve
    ir = room(**shape)
    x = lowpass(highpass(x, lowcut, 2), highcut, 1)
    n = len(x)
    left = oaconvolve(x[:, 0], ir[0])[:n] + oaconvolve(x[:, 1], ir[2])[:n]
    right = oaconvolve(x[:, 0], ir[1])[:n] + oaconvolve(x[:, 1], ir[3])[:n]
    return np.stack([left, right], axis=1)


def echoes(x, seconds, feedback=.45, count=7, tone=2200, lowcut=250):
    """Echoes from side to side, each darker than the last (wet only)."""
    out = np.zeros_like(x)
    tap, d = x, int(seconds * RATE)
    for k in range(count):
        tap = lowpass(highpass(np.concatenate([np.zeros((d, 2)), tap[:-d]]), lowcut, 1), tone, 1)[:, ::-1] * feedback
        out += tap
    return out
