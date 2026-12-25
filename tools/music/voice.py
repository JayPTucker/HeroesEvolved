"""Recorded men singing our own line: the high wordless call the series' music is known by.

    parts = sing([(12.5, ["C5", ("D5", 2.7), ("C5", .5)], ["G4", "A4", "G4"], 1, "near"), ...], frames)     # what a song uses
    x = echoing(x)                                    # the quarter-second echo he sings through, and the whole call coming back

One singer alone:

    v = Voice("m3")                                   # one singer of VocalSet (build/vocalset, never committed)
    v.call(out, start, [("G4", .5), ("A4", 2.6, .35), ("F4", 3.4, .8)], dyn=[(0, .3), (2.5, .7), (6.5, .1)],
           vowels=[(0, "i"), (1.5, "ea"), (3.5, "a")])  # a third number is how many seconds the slide into the note takes

Every sound in it is a person's voice: single periods of a real held note (VocalSet, twenty professional singers, CC BY
4.0: credit it), laid down again at the pitch and pace of our line (pitch-synchronous overlap-add). The mouth's shape
stays as recorded, so a slide sounds like a slide and not like a tape speeding up. Nothing is synthesized: no formants,
no oscillator, ever (docs/agents/audio.md).

A take is any stretch where the singer holds one note. For each note the nearest takes in pitch, vowel and loudness are
read side by side, and because their periods are lined up they melt into one another: "ee" opens into "ah", soft grows
into loud, one note's recording into the next one's, without a crossfade being heard.
"""
import functools
import glob
import hashlib
import inspect
import os
import pickle
import sys
from concurrent.futures import ProcessPoolExecutor

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import players as P  # noqa: E402  (first: it puts build/audio-tools on the path)
import numpy as np  # noqa: E402
from scipy.ndimage import gaussian_filter1d, median_filter, uniform_filter1d  # noqa: E402

RATE = P.RATE
HOP = 220                                      # 5 ms
SOURCE = os.path.join(P.kit.BUILD, "vocalset")


# ----------------------------------------------------------------------
# Finding the held notes in a recording
# ----------------------------------------------------------------------

def track(x, low=140.0, high=1300.0):
    """Pitch (Hz, 0 where unvoiced) every 5 ms: normalized autocorrelation over 30 ms, the shortest lag that is nearly the
    best one, refined between samples."""
    size = 2048
    n = max(0, (len(x) - size) // HOP)
    if n == 0:
        return np.zeros(0)
    lo, hi = int(RATE / high), int(RATE / low)
    f0 = np.zeros(n)
    w = 1323
    for first in range(0, n, 2000):
        idx = np.arange(first, min(n, first + 2000))[:, None] * HOP + np.arange(size)[None, :]
        seg = x[idx] - x[idx].mean(axis=1, keepdims=True)
        a = seg.copy()
        a[:, w:] = 0
        r = np.fft.irfft(np.conj(np.fft.rfft(a, 4096)) * np.fft.rfft(seg, 4096))[:, :hi + 2]
        c = np.concatenate([np.zeros((len(seg), 1)), np.cumsum(seg ** 2, axis=1)], axis=1)
        lags = np.arange(hi + 2)
        lags = lags[lags + w <= size]
        e = c[:, lags + w] - c[:, lags]
        r = r[:, :len(lags)] / np.sqrt(e[:, :1] * e + 1e-12)
        best = r[:, lo:-1].max(axis=1)
        for i in range(len(seg)):
            if best[i] < .86 or e[i, 0] < 1e-5:
                continue
            row = r[i]
            peaks = np.flatnonzero((row[lo:-1] >= row[lo - 1:-2]) & (row[lo:-1] > row[lo + 1:]) & (row[lo:-1] > best[i] - .06)) + lo
            if len(peaks) == 0:
                continue
            k = peaks[0]
            p, q, s = row[k - 1], row[k], row[k + 1]
            f0[first + i] = RATE / (k + .5 * (p - s) / (p - 2 * q + s - 1e-12))
    return f0


def held(f0, shortest=.7, within=.6):
    """The stretches (first, last frame) where one note is held: always voiced, within `within` semitones of its middle."""
    m = np.where(f0 > 0, 69 + 12 * np.log2(np.maximum(f0, 1) / 440), -99.0)
    m = np.where(m > 0, median_filter(m, 5), m)
    out, i, need = [], 0, int(shortest * RATE / HOP)
    while i < len(m):
        if m[i] < 0:
            i += 1
            continue
        j = i + 1
        while j < len(m) and m[j] > 0 and abs(m[j] - np.median(m[max(i, j - 80):j])) < within:
            j += 1
        if j - i >= need:
            out.append((i + 8, j - 8))
        i = j
    return out


class Take:
    """One held note: its samples, the middle of every period, and each period's length and loudness."""

    def __init__(self, x, f0, name="", vowel="a", loud=.5):
        self.name, self.vowel, self.loud = name, vowel, loud
        smooth = gaussian_filter1d(P.lowpass(x, 1800, 2), 3)
        if abs(smooth.min()) > smooth.max():
            x, smooth = -x, -smooth
        self.x = x.astype(np.float32)
        period = RATE / np.interp(np.arange(len(x)), np.arange(len(f0)) * HOP + 1024, f0)
        at = int(np.argmax(smooth[:int(period[0] * 2)]))
        marks = [at]
        while True:
            T = period[min(len(x) - 1, at)]
            lo, hi = int(at + T * .85), int(at + T * 1.15) + 1
            if hi + T * 1.5 >= len(x):
                break
            # The next period is where the last one fits best, leaning towards its own peak.
            h = int(T * .5)
            if at - h >= 0:
                ref = x[at - h:at + h]
                fit = np.array([np.dot(ref, x[k - h:k + h]) for k in range(lo, hi)])
                k = int(np.argmax(fit))
                if 0 < k < len(fit) - 1:
                    a, b, c = fit[k - 1:k + 2]
                    k = k + .5 * (a - c) / (a - 2 * b + c - 1e-12)
                nxt = lo + k
                near = smooth[int(nxt) - 4:int(nxt) + 5]
                nxt += .15 * (int(np.argmax(near)) - 4)
            else:
                nxt = lo + int(np.argmax(smooth[lo:hi]))
            marks.append(nxt)
            at = int(round(nxt))
        self.marks = np.array(marks)
        self.period = gaussian_filter1d(np.gradient(self.marks), 2)
        power = uniform_filter1d(x.astype(np.float64) ** 2, int(.03 * RATE))
        level = np.sqrt(np.maximum(power, 0))[np.round(self.marks).astype(int)] + 1e-6
        # What the singer did slowly is ours to decide; the flutter from period to period is theirs, and kept.
        self.gain = 1 / uniform_filter1d(level, 41, mode="nearest")
        pitch = 69 + 12 * np.log2(RATE / self.period / 440)
        self.note = float(np.median(pitch))
        self.wobble = pitch - gaussian_filter1d(pitch, 60)          # their own small unsteadiness, in semitones
        self.seconds = len(x) / RATE

    def grain(self, k, frac, half):
        """Two periods around mark k, moved by `frac` of a sample, windowed to `half` samples either side."""
        c = self.marks[k] - frac
        i = int(np.floor(c))
        f = c - i
        n = np.arange(-half, half + 1)
        a = np.clip(i + n, 0, len(self.x) - 3)
        # Four-point interpolation: flat enough to 10 kHz.
        x0, x1, x2, x3 = self.x[np.maximum(a - 1, 0)], self.x[a], self.x[a + 1], self.x[a + 2]
        y = x1 + .5 * f * (x2 - x0 + f * (2 * x0 - 5 * x1 + 4 * x2 - x3 + f * (3 * (x1 - x2) + x3 - x0)))
        return y * (self.gain[k] * (.5 + .5 * np.cos(np.pi * n / (half + 1))))


class Reader:
    """Walks one take at the speed it was sung, and walks back into it before it runs out."""

    def __init__(self, take, rng):
        self.take, self.rng = take, rng
        # Only the settled middle: the last periods before a singer lets go of a note crackle and droop.
        last = len(take.marks) - 6
        lo, hi = int(.08 * last) + 3, int(.93 * last)
        rough = np.flatnonzero(np.abs(np.diff(take.wobble)) > .08)
        lo = max([lo] + [k + 8 for k in rough if k < last * .35])
        hi = min([hi] + [k - 8 for k in rough if k > last * .65])
        self.lo, self.hi = lo, max(hi, lo + 20)
        self.at = float(self.lo + rng.uniform(0, .15) * (self.hi - self.lo))
        self.way = 1

    def step(self, seconds):
        """The mark to use now; moves on by `seconds`."""
        k = int(round(self.at))
        self.at += self.way * seconds * RATE / self.take.period[min(max(k, 0), len(self.take.period) - 1)]
        if self.at >= self.hi:
            self.at, self.way = float(self.hi), -1
        elif self.at <= self.lo:
            self.at, self.way = float(self.lo), 1
        return min(max(k, self.lo), self.hi)


# ----------------------------------------------------------------------
# The singer
# ----------------------------------------------------------------------

LOUD = {"pp": .15, "straight": .45, "messa": .5, "vibrato": .6, "forte": .9, "belt": 1.0}


@functools.lru_cache(maxsize=None)
def takes(singer, wanted=("straight", "belt", "forte"), vowels="iea"):
    """Every held note of one singer, in the techniques named (kept in build/vocalset once found)."""
    import soundfile as sf
    made = "".join(inspect.getsource(part) for part in (track, held, Take)) + repr((singer, wanted, vowels, LOUD))
    kept = os.path.join(SOURCE, "takes-%s-%s.pkl" % (singer, hashlib.sha1(made.encode()).hexdigest()[:10]))
    if os.path.exists(kept):
        with open(kept, "rb") as f:
            return pickle.load(f)
    out = []
    for path in sorted(glob.glob(os.path.join(SOURCE, "**", singer + "_*.wav"), recursive=True)):
        stem = os.path.splitext(os.path.basename(path))[0].lower()
        vowel = stem.split("_")[-1]
        how = next((w for w in wanted if "_" + w in stem), None)
        if how is None or vowel not in vowels:
            continue
        x, rate = sf.read(path, always_2d=True)
        x = x.mean(axis=1)
        if rate != RATE:
            x = P.pitched(np.stack([x, x], axis=1), rate / RATE)[:, 0]
        x = P.highpass(x, 110, 2)
        x = x / (np.abs(x).max() + 1e-9) * .8
        f0 = track(x)
        for a, b in held(f0):
            out.append(Take(x[a * HOP:b * HOP + 2048], f0[a:b], stem, vowel, LOUD[how]))
    if not out:
        raise FileNotFoundError("no recordings of singer %s in %s" % (singer, SOURCE))
    mine = "%s.%d" % (kept, os.getpid())
    with open(mine, "wb") as f:
        pickle.dump(out, f)
    os.replace(mine, kept)
    return out


class Voice:
    def __init__(self, singer=None, sources=None, seed=5, belted=.6, shake=.02, drift=.025, sag=.1, steady=.35, near=.45):
        """`belted`: how much of the loudest moment is the singer's belted take, the rest being the plain straight one.
        How still the singer stands, in semitones: `shake` (vibrato late in a long note), `drift`, `sag` (how far a long note
        sinks); `steady`: how much of the recording's own flutter is kept. The series' voice hardly shakes at all. `near`: how
        much it matters that a take was sung at the pitch it is used for."""
        self.takes = sources or takes(singer)
        self.belted, self.shake, self.drift, self.sag, self.steady = belted, shake, drift, sag, steady
        self.near = near
        self.rng = np.random.default_rng(seed)

    def pick(self, note, vowel, loud):
        """The take to read: the right vowel, then how hard it was sung, then the one bent least. (A cry is hard to fake
        from a soft note, but easy to carry up half an octave: the mouth stays as it was.)"""
        def cost(t):
            return self.near * abs(t.note - note) + 5 * (t.vowel != vowel) + 8 * abs(t.loud - loud) + (.4 if t.seconds < 1.2 else 0)
        return min(self.takes, key=cost)

    def contour(self, notes, slide=.13, scoop=2.0, seed=0):
        """The line's pitch (MIDI, every 5 ms). A note is (note, seconds) or (note, seconds, how long the slide into it takes).
        A slide up is a push that lands; a slide down lets go quickly and settles slowly. A long note sinks a little."""
        rng = np.random.default_rng(seed + 11)
        total = sum(q[1] for q in notes)
        n = int(total * RATE / HOP) + 1
        t = np.arange(n) * HOP / RATE
        p = np.full(n, float(P.midi(notes[0][0])))
        at = 0.0
        for a, b in zip(notes, notes[1:]):
            at += a[1]
            up = P.midi(b[0]) - P.midi(a[0])
            d = b[2] if len(b) > 2 else slide * (1 + .08 * abs(up)) * (1.25 if up > 0 else 1)
            if up > 0 or d < .3:
                z = np.clip((t - at + d * .6) / d, 0, 1)
                p += up * z * z * (3 - 2 * z)
            else:
                z = np.clip((t - at) / d, 0, 1)
                p += up * (1 - np.exp(-4.2 * z)) / (1 - np.exp(-4.2))
        p = gaussian_filter1d(p, 5, mode="nearest")
        p -= scoop * np.exp(-t / .075)
        drift = gaussian_filter1d(rng.normal(0, 1, n), 60)
        drift /= drift.std() + 1e-9
        p += self.drift * drift
        at = 0.0
        for q in notes:
            s = q[1]
            if s > 1.4:
                inside = np.clip((t - at - .3) / (s - .3), 0, 1) * (t < at + s)
                p -= gaussian_filter1d(self.sag * inside, 25)
                k = np.clip((t - at - .9) / 1.2, 0, 1) * (t < at + s - .12)
                k = gaussian_filter1d(k, 12)
                p += self.shake * k * np.sin(2 * np.pi * np.cumsum((5.1 + .25 * drift) * HOP / RATE))
            at += s
        return t, p

    def cry(self, notes, swing=(3.0, 1.3), climb=.17, fall=.13, lean=0.0, over=0.0, wave=0.0, seed=0):
        """The pitch of the series' own cry, as measured in two of its cues (MIDI, every 5 ms): he swings up into the first
        note from below (`swing`: from how far under, and how far past it), is on it for a moment, is up on the next within
        `climb` seconds, stands dead still, and drops off it (`fall`: two thirds of the way in that many seconds). Nothing in it slides
        slowly: a slide of a second is a whine. From "Kirby Plaza", in semitones: `lean`, how far he creeps up in the last moment before a
        step up; `over`, how far past the new note he lands; `wave`, the one slow swing he gives a short top note."""
        rng = np.random.default_rng(seed + 11)
        n = int(sum(q[1] for q in notes) * RATE / HOP) + 1
        t = np.arange(n) * HOP / RATE
        first = float(P.midi(notes[0][0]))
        p = np.full(n, first)
        under, past = swing
        p += np.interp(t, [0, .085, .13, .24], [-under, past, past * .55, 0])
        at = 0.0
        for a, b in zip(notes, notes[1:]):
            at += a[1]
            step = P.midi(b[0]) - P.midi(a[0])
            if step > 0:
                z = np.clip((t - at + climb * .5) / climb, 0, 1)
                p += step * z * z * (3 - 2 * z)
                if a[1] > .6:
                    p += lean * np.clip((t - at + .3) / .25, 0, 1) ** 2 * (t < at)
                past = np.maximum(0, t - at)
                p += over * np.clip(past / .04, 0, 1) * np.exp(-past / .07)
                if .4 < b[1] < 1.0:
                    p -= wave * np.sin(2 * np.pi * np.clip((past - .06) / (b[1] - .12), 0, 1))
            else:
                p += step * (1 - np.exp(-np.maximum(0, t - at) / fall))
        p = gaussian_filter1d(p, 2.5, mode="nearest")
        drift = gaussian_filter1d(rng.normal(0, 1, n), 60)
        p += self.drift * drift / (drift.std() + 1e-9)
        at = 0.0
        for q in notes:
            if q[1] > 1.4:
                p -= gaussian_filter1d(self.sag * np.clip((t - at - .3) / (q[1] - .3), 0, 1) * (t < at + q[1]), 10)
            at += q[1]
        return t, p

    def call(self, out, start, notes, dyn, vowels=((0, "i"),), pan=0.0, gain=1.0, attack=.16, release=.9, slide=.13, scoop=2.0,
             seed=1, opening=None, cry=None):
        """One breath. `notes` [(note, seconds) or (note, seconds, slide)], `dyn` [(seconds from the start, 0..1)], `vowels` [(seconds, vowel)]: the
        mouth moves from each to the next, and "eaa" is one part eh to two parts ah at once. `opening` [(seconds, 0..1)]: how open and how belted the tone is, from a closed
        dark one to the full cry; left out, it follows the loudness. `cry`: sing it as `cry` does (a dict of its numbers)."""
        rng = np.random.default_rng(seed)
        notes = list(notes)
        total = sum(q[1] for q in notes) + release
        notes[-1] = (notes[-1][0], notes[-1][1] + release) + tuple(notes[-1][2:])
        t, pitch = self.contour(notes, slide, scoop, seed) if cry is None else self.cry(notes, seed=seed, **cry)
        n = int(total * RATE)
        y = np.zeros(n + 4096)
        weight = np.zeros(n + 4096)
        dt, dv = [p[0] for p in dyn], [p[1] for p in dyn]
        ot, ov = zip(*(opening or [(t, min(1, max(0, (d - .3) / .6))) for t, d in dyn]))
        names = [v for _, v in vowels]
        vt = [v[0] for v in vowels]
        edges = np.concatenate([[0], np.cumsum([q[1] for q in notes])])
        readers = {}

        def reader(note, vowel, loud):
            take = self.pick(note, vowel, loud)
            if id(take) not in readers:
                readers[id(take)] = Reader(take, rng)
            return readers[id(take)]

        at = 0.002
        while at < total - .01:
            m = float(np.interp(at, t, pitch))
            # Which recordings this moment is made of, and how much of each.
            i = min(int(np.searchsorted(edges, at, "right")) - 1, len(notes) - 1)
            near = [(P.midi(notes[i][0]), 1.0)]
            if i + 1 < len(notes) and edges[i + 1] - at < .12:
                z = 1 - (edges[i + 1] - at) / .12
                near = [(P.midi(notes[i][0]), 1 - z), (P.midi(notes[i + 1][0]), z)]
            pos = float(np.interp(at, vt, range(len(vt))))
            v0, vz = int(pos), pos - int(pos)
            mouth = [(c, (1 - vz) / len(names[v0])) for c in names[v0]]
            mouth += [(c, vz / len(names[v0 + 1])) for c in names[v0 + 1]] if vz > 0 else []
            hard = self.belted * float(np.interp(at, ot, ov))
            parts = {}
            for note, a in near:
                for vowel, b in mouth:
                    for loud, c in ((.4, 1 - hard), (1.0, hard)):
                        if a * b * c > .01:
                            r = reader(note, vowel, loud)
                            parts[id(r)] = (r, parts.get(id(r), (r, 0))[1] + a * b * c)
            f = P.hz(m)
            main = max(parts.values(), key=lambda q: q[1])[0]
            f *= 2 ** (self.steady * main.take.wobble[int(round(main.at))] / 12)
            period = 1 / f
            c = at * RATE
            i0 = int(np.floor(c))
            total_w = np.sqrt(sum(w ** 2 for _, w in parts.values()))
            half = int(RATE / f)
            for r, w in parts.values():
                g = r.take.grain(r.step(period), c - i0, half)
                a = i0 - half
                g = g[max(0, -a):]
                a = max(0, a)
                m2 = min(len(g), len(y) - a)
                y[a:a + m2] += g[:m2] * (w / total_w)
            at += period
        y = y[:n]
        s = np.arange(n) / RATE
        d = np.interp(s, dt, dv)
        env = np.sin(np.clip(s / attack, 0, 1) * np.pi / 2) ** 2 * np.cos(np.clip((s - total + release) / release, 0, 1) * np.pi / 2) ** 2
        # Open is brighter, on top of what the takes themselves do: the top half of the tone comes in as the note goes on.
        soft = P.lowpass(y, 1500, 2)
        k = np.interp(s, ot, ov)
        y = (soft * (1 - k) + y * k) * env * P.db(-22 * (1 - d))
        y = y * .1 * gain
        P.put(out, start, np.stack([y, y], axis=1).astype(np.float32), pan)


# ----------------------------------------------------------------------
# The men, together
# ----------------------------------------------------------------------

# (singer, seconds late, semitones off, dB, side, his mouth while he holds the note)
HIGH = [("m9", 0, 0, 0, 0, "ea"), ("m9", .034, .05, -7, -.55, "e"), ("m11", .021, -.04, -4.5, .35, "eaa")]
LOW = [("m11", 0, 0, 0, 0, "eaa"), ("m3", .03, .05, -4, -.5, "e"), ("m7", .02, -.04, -6, .45, "a")]
UNDER = -6.0                                   # the lower men, against the high one (dB)
PICKUP = .32                                   # seconds on the first note, before he is up on the one he holds


def tone(x, shelf, dip):
    """More ring over 3,200 Hz and less round 1,500: what the takes lack against the voice of the series."""
    x = P.highpass(x, 150)
    x = x + (10 ** (shelf / 20) - 1) * P.highpass(x, 3200, 2)
    return x - dip * P.highpass(P.lowpass(x, 1750, 2), 1300, 2)


def echoing(x, back=2.5):
    """The echo he sings through, a quarter of a second and hardly quieter each time, and the whole call again `back` seconds later."""
    x = x + P.echoes(x, .25, .7, 5, 7000, 300) * 1.05
    return x + P.echoes(x, back, .42, 3, 3000, 300)


def _one(job):
    """One man's part in one call: (where it starts, his sound)."""
    kind, start, notes, height, man, seed = job
    who, late, off, db, side, mouth = man
    v = Voice(who, belted=1, near=1.2, steady=.6, drift=.03, sag=.12, seed=seed)
    notes = [(P.midi(q[0]) + off,) + tuple(q[1:]) for q in notes]
    end = sum(q[1] for q in notes)
    x = np.zeros((int((end + 5) * RATE), 2), np.float32)
    if kind == "swell":
        v.call(x, .05 + late, notes, [(0, .1), (end * .45, height), (end, .15)], [(0, "a"), (end, "ea")], opening=[(0, .05), (end * .5, .4), (end, .05)],
               attack=end * .3, release=3, scoop=0, pan=side, gain=P.db(db), seed=seed)
        return start - .05, x
    up, h = notes[0][1], height
    # He is hardest just before he lets go of the note he holds; in a line of long ones, of the last but one.
    top = end - notes[-1][1] if len(notes) > 3 and notes[2][1] > 1.4 else up + notes[1][1]
    v.call(x, .05 + late, notes, [(0, .72 * h), (up + .1, .86 * h), (top - .1, h), (top + .35, .74 * h), (end, .5 * h), (end + .7, .2 * h)],
           [(0, "e"), (up, mouth), (end + 1, mouth)], opening=[(0, .55), (up + .2, .7), (top - .1, 1), (top + .4, .6), (end + .7, .3)],
           attack=.05, release=.75, cry={}, pan=side, gain=P.db(db), seed=seed)
    return start - .05, x


def sing(calls, frames, swells=(), seed=1):
    """{"voice", "voice_far", "voice_glide"}. A call is (when he is up on the note he holds, high line, low line or None, how hard, "near" or
    "far"); a line is [first note, (note, seconds), (note, seconds), ...], and the low men's names go under the high ones, note for note.
    A swell is (when, note, seconds, how hard): one note from nothing and back, the other thing he does."""
    jobs, where = [], []
    for i, (arrives, high, low, height, place) in enumerate(calls):
        lengths = [PICKUP] + [q[1] for q in high[1:]]
        for group, men in (((high[0], *(q[0] for q in high[1:])), HIGH), (low, LOW)):
            for k, man in enumerate(men if group else ()):
                jobs.append(("cry", arrives - PICKUP, list(zip(group, lengths)), height, man, 10 * (seed + i) + k + (5 if men is LOW else 0)))
                where.append(("voice" if place == "near" else "voice_far", men is LOW))
    for i, (start, note, seconds, height) in enumerate(swells):
        for side in (-1, 1):                                                    # two of him, never quite together
            jobs.append(("swell", start + .23 * (side + 1), [(note, seconds)], height, ("m9", 0, .03 * side, 0, .45 * side, "ea"), 1000 * seed + 2 * i + side))
            where.append(("voice_glide", False))
    out = {}
    for singer in sorted({j[4][0] for j in jobs}):                              # (found once, not by every worker)
        takes(singer)
    with ProcessPoolExecutor(6) as pool:
        for (part, low), (start, x) in zip(where, pool.map(_one, jobs)):
            y = out.setdefault((part, low), np.zeros((frames, 2)))
            i = int(start * RATE)
            x = x[max(0, -i):]
            i = max(0, i)
            n = min(len(x), frames - i)
            if n > 0:
                y[i:i + n] += x[:n]
    parts = {name: np.zeros((frames, 2)) for name in ("voice", "voice_far", "voice_glide")}
    for (part, low), y in out.items():
        parts[part] += tone(y, 4, .3) * P.db(UNDER) if low else tone(y, 10, .45)
    return {name: y.astype(np.float32) for name, y in parts.items()}


def main():
    """Lists what a singer has: py -3 -I tools/music/voice.py f1"""
    for singer in sys.argv[1:]:
        for t in takes(singer):
            print("%-44s %s  note %.2f  %.1f s  loud %.2f  unsteady %.0f cents" % (t.name, t.vowel, t.note, t.seconds, t.loud,
                                                                                   100 * t.wobble.std()))


if __name__ == "__main__":
    main()
