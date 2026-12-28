"""The instruments the mod's music is played on: recorded samples from two public-domain (CC0 1.0) libraries by
Versilian Studios, downloaded once into build/ and never committed or shipped as samples:

- build/vsco2: VSCO 2 Community Edition (https://github.com/sgossner/VSCO-2-CE), the orchestra.
- build/vcsl: the Versilian Community Sample Library (https://github.com/sgossner/VCSL): the Steinway B grand,
  percussion, metals, glass and much else.
- build/choir-src/audio: real voices for the choir (Choir below): a crowd holding vowels, CC0 on Freesound, fetched
  with `py -3 -I tools/music/kit.py --fetch-choir`.

A track renders from these; what ships is the rendered music, which CC0 allows. See docs/agents/audio.md.

    piano = kit.load("piano")
    piano.play(out, start_seconds, midi_note, seconds, velocity 0..1, pan -1..1)   # out: (n, 2) float32 at RATE

Each instrument maps its files by name (note, dynamic layer, round robin), checks its octave numbering against a measured
pitch (the libraries don't number octaves alike), and evens out its level, so the arrangement sets every balance. A note
takes the nearest sampled note, the dynamic layer nearest its velocity and the next round robin, and is pitched with a
polyphase resampler (no linear interpolation, which dulls and aliases). Sustained styles can hold a note longer than
their recording by crossfading through its steady middle, and a legato line starts each later note past its attack.
"""
import glob
import os
import re
import sys
from fractions import Fraction

HERE = os.path.dirname(os.path.abspath(__file__))


def find_build():
    """The build folder that holds the libraries: this checkout's, or (in a git worktree, whose own build is empty) the
    main checkout's above it."""
    here = HERE
    while True:
        build = os.path.join(here, "build")
        if os.path.isdir(os.path.join(build, "vsco2")):
            return build
        up = os.path.dirname(here)
        if up == here:
            return os.path.abspath(os.path.join(HERE, "..", "..", "build"))
        here = up


BUILD = find_build()
sys.path.insert(0, os.path.join(BUILD, "audio-tools"))
sys.path.insert(0, os.path.join(HERE, "..", "trailer"))
import numpy as np  # noqa: E402
from scipy.signal import resample_poly  # noqa: E402

import orchestra  # noqa: E402  (read, measured, midi)

RATE = 44100
VSCO = os.path.join(BUILD, "vsco2")
VCSL = os.path.join(BUILD, "vcsl")
NOTE = r"(?P<n>[A-G][#b]?-?\d)"
LEVEL = 0.12  # the RMS every instrument's loudest layer is evened to at velocity 1


def midi(name):
    return orchestra.midi(name) if isinstance(name, str) else name


class Sampler:
    def __init__(self, name, root, pattern, rx, release=.4, layers=None, fixed=False, prefer=None, shift=None,
                 curve=1.0, floor=.3, sustain=False, trim=0.0, gain=1.0, keymap=None):
        self.name, self.release, self.fixed, self.curve, self.floor = name, release, fixed, curve, floor
        self.sustain, self.trim, self.gain = sustain, trim, gain
        self.regions = {}
        files = sorted(glob.glob(os.path.join(root, pattern)))
        if prefer:
            kept = [f for f in files if prefer in os.path.basename(f)]
            files = kept or files
        for f in files:
            m = re.search(rx, os.path.basename(f))
            if not m:
                continue
            d = m.groupdict()
            if keymap is not None:
                note = keymap[d["k"]]
            elif fixed:
                note = int(d.get("k") or 0)
            else:
                note = orchestra.midi(d["n"].replace("b", "b"))
            layer = d.get("v") or "1"
            layer = layers.index(layer) + 1 if layers else int(layer)
            self.regions.setdefault(note, {}).setdefault(layer, []).append(f)
        if not self.regions:
            raise FileNotFoundError("no samples for %s in %s/%s (is the library downloaded?)" % (name, root, pattern))
        self.raw, self.pitched_cache, self.turn = {}, {}, {}
        if shift is not None:
            self.regions = {n + shift: v for n, v in self.regions.items()}
            self.shift = shift
        elif not fixed and keymap is None:
            notes = sorted(self.regions)
            probe = notes[len(notes) // 2]
            x, rate = orchestra.read(self.regions[probe][sorted(self.regions[probe])[-1]][0])
            self.shift = 12 * orchestra.measured(x, rate, probe)
            if self.shift:
                self.regions = {n + self.shift: v for n, v in self.regions.items()}
        else:
            self.shift = 0
        # Even out the level: the loudest layer of the middle note at LEVEL RMS over its loudest 1.5 s (a slow swell,
        # a bowed glass, is nearly silent over its first 1.5 s, which once gave it 35 times the gain).
        notes = sorted(self.regions)
        probe = notes[len(notes) // 2]
        x = self.sample(self.regions[probe][sorted(self.regions[probe])[-1]][0])
        self.norm = LEVEL / loudest(x)

    def sample(self, path):
        if path not in self.raw:
            x, rate = orchestra.read(path)
            if rate != RATE:
                frac = Fraction(RATE, rate).limit_denominator(1000)
                x = resample_poly(x, frac.numerator, frac.denominator, axis=0).astype(np.float32)
            if self.trim:
                x = x[int(self.trim * RATE):]
            self.raw[path] = x
        return self.raw[path]

    def pitched(self, path, ratio):
        key = (path, round(ratio, 6))
        if key not in self.pitched_cache:
            x = self.sample(path)
            if abs(ratio - 1) > 1e-6:
                frac = Fraction(1 / ratio).limit_denominator(240)
                x = resample_poly(x, frac.numerator, frac.denominator, axis=0).astype(np.float32)
            self.pitched_cache[key] = x
        return self.pitched_cache[key]

    def pick(self, note, velocity):
        near = min(self.regions, key=lambda n: (abs(n - note), n))
        layers = sorted(self.regions[near])
        layer = layers[min(len(layers) - 1, int(round(max(0, min(1, velocity)) * (len(layers) - 1))))]
        paths = self.regions[near][layer]
        i = self.turn.get((near, layer), 0)
        self.turn[(near, layer)] = i + 1
        return near, paths[i % len(paths)]

    def render(self, note, seconds, velocity=.7, offset=0.0, fade_in=0.003, release=None):
        note = midi(note)
        near, path = self.pick(note, velocity)
        ratio = 1.0 if self.fixed else 2 ** ((note - near) / 12)
        x = self.pitched(path, ratio)
        rel = self.release if release is None else release
        want = int((seconds + rel) * RATE)
        start = int(offset * RATE)
        if self.sustain and start + want > len(x):
            x = extend(x, start + want)
        seg = x[start:start + want].copy()
        if len(seg) == 0:
            return np.zeros((1, 2), np.float32)
        end = int(seconds * RATE)
        if end < len(seg):
            tail = len(seg) - end
            seg[end:] *= (np.cos(np.linspace(0, np.pi / 2, tail)) ** 2)[:, None]
        a = min(len(seg), max(1, int(fade_in * RATE)))
        seg[:a] *= np.sin(np.linspace(0, np.pi / 2, a))[:, None] ** 2
        v = max(0.0, min(1.0, velocity))
        return seg * (self.norm * self.gain * (self.floor + (1 - self.floor) * v ** self.curve))

    def play(self, out, start, note, seconds, velocity=.7, pan=0.0, offset=0.0, fade_in=0.003, release=None):
        add(out, start, self.render(note, seconds, velocity, offset, fade_in, release), pan)


def loudest(x, window=1.5):
    """The RMS of the loudest `window` seconds of a sound (hops of a quarter window). The window shrinks for a short
    sound (a third of its length), or a spiccato is levelled on mostly silence and gets 17 times the gain."""
    power = np.mean(x.astype(np.float64) ** 2, axis=1)
    db = 10 * np.log10(power + 1e-12)
    sounding = np.count_nonzero(db > db.max() - 40) / RATE
    n = int(min(window, max(.05, sounding / 3)) * RATE)
    if len(power) <= n:
        return max(1e-6, float(np.sqrt(np.mean(power))))
    c = np.concatenate([[0.0], np.cumsum(power)])
    starts = np.arange(0, len(power) - n + 1, max(1, n // 4))
    return max(1e-6, float(np.sqrt((c[starts + n] - c[starts]).max() / n)))


def extend(x, need):
    """Holds a sustained sample past its end: crossfades fresh stretches of its steady middle onto it."""
    rng = np.random.default_rng(len(x))
    lo, hi = int(len(x) * .3), int(len(x) * .85)
    span = hi - lo
    fade = min(int(.35 * RATE), span // 3)
    y = x[:hi].copy()
    while len(y) < need:
        s = lo + int(rng.uniform(0, max(1, span - 2 * fade)))
        seg = x[s:hi]
        w = np.sin(np.linspace(0, np.pi / 2, fade))[:, None]
        y[-fade:] = y[-fade:] * np.cos(np.linspace(0, np.pi / 2, fade))[:, None] + seg[:fade] * w
        y = np.concatenate([y, seg[fade:]])
    return y


def add(out, start, x, pan=0.0):
    """Adds a stereo sound into `out` from `start` seconds, balanced by `pan` (equal power)."""
    if x.ndim == 1:
        x = np.stack([x, x], axis=1)
    i = int(round(start * RATE))
    if i >= len(out) or i + len(x) <= 0:
        return
    if i < 0:
        x, i = x[-i:], 0
    n = min(len(x), len(out) - i)
    left, right = np.cos((pan + 1) * np.pi / 4) * 1.414, np.sin((pan + 1) * np.pi / 4) * 1.414
    out[i:i + n, 0] += x[:n, 0] * left
    out[i:i + n, 1] += x[:n, 1] * right


def legato(inst, out, notes, velocity=.7, pan=0.0, overlap=.12, offset=.09):
    """A connected line: [(start, note, seconds), ...] (velocity per note optional as a fourth item). Each later note
    starts past its attack and fades in over the overlap while the last one rings on into it."""
    for i, item in enumerate(notes):
        start, note, seconds = item[:3]
        vel = item[3] if len(item) > 3 else velocity
        last = i == len(notes) - 1
        hold = seconds + (0 if last else overlap)
        if i == 0:
            inst.play(out, start, note, hold, vel, pan, release=None if last else overlap * 1.5)
        else:
            inst.play(out, start - overlap * .5, note, hold + overlap * .5, vel, pan, offset=offset, fade_in=overlap,
                      release=None if last else overlap * 1.5)


# name: (library, pattern, regex, release seconds, options)
KIT = {
    # The Steinway B grand, sustain pedal down (three layers, normalised: the velocity curve gives the dynamics).
    "piano": (VCSL, "Chordophones/Zithers/Grand Piano, Steinway B/Sus/*.wav", NOTE + r"_vl(?P<v>\d)", 1.6,
              {"layers": ["2", "3", "4"], "curve": 1.7, "floor": .08}),
    "piano_dry": (VCSL, "Chordophones/Zithers/Grand Piano, Steinway B/NoSus/*.wav", NOTE + r"_vl(?P<v>\d)", .5,
                  {"layers": ["2", "3", "4"], "curve": 1.7, "floor": .08}),
    # Strings.
    "violins": (VSCO, "Strings/Violin Section/susVib/*.wav", NOTE + r"_v(?P<v>\d)", .7, {"sustain": True, "floor": .2}),
    "violins_trem": (VSCO, "Strings/Violin Section/Trem/*.wav", NOTE + r"_v(?P<v>\d)", .5, {"sustain": True}),
    "violins_spic": (VSCO, "Strings/Violin Section/Spic/*.wav", NOTE + r"_v(?P<v>\d)", .15, {}),
    "violin_solo": (VSCO, "Strings/Solo Violin/Arco Vib/*.wav", NOTE + r"_(?P<v>p|f)\.wav", .6,
                    {"layers": ["p", "f"], "sustain": True, "floor": .25}),
    "violas": (VSCO, "Strings/Viola Section/susvib/*.wav", NOTE + r"_v(?P<v>\d)", .7, {"sustain": True, "floor": .2}),
    "cellos": (VSCO, "Strings/Cello Section/susvib/*.wav", NOTE + r"_v(?P<v>\d)", .7, {"sustain": True, "floor": .2}),
    "cellos_trem": (VSCO, "Strings/Cello Section/trem/*.wav", NOTE + r"_v(?P<v>\d)", .5, {"sustain": True, "shift": 12}),
    "cellos_spic": (VSCO, "Strings/Cello Section/spic/*.wav", NOTE + r"_v(?P<v>\d)", .18, {}),
    "cellos_pizz": (VSCO, "Strings/Cello Section/pizzT/*.wav", NOTE + r"_v(?P<v>\d)", .6, {}),
    "basses": (VSCO, "Strings/Solo Contrabass/SusVib/*.wav", NOTE + r"_v(?P<v>\d)", .7, {"sustain": True, "floor": .2}),
    "basses_spic": (VSCO, "Strings/Solo Contrabass/Spic/*.wav", NOTE + r"_v(?P<v>\d)", .18, {}),
    # The Dan Tranh, a Vietnamese plucked zither: a bright, bending pluck that echoes well.
    "dan_tranh": (VCSL, "Chordophones/Zithers/Dan Tranh/Normal/*.wav", NOTE + r"_(?P<v>mf|f|ff)_", 2.5,
                  {"layers": ["mf", "f", "ff"]}),
    "flute": (VSCO, "Woodwinds/Flute/susvib/*.wav", NOTE + r"_v(?P<v>\d)", .5, {"sustain": True, "floor": .25}),
    "harp": (VSCO, "Strings/Harp/*.wav", NOTE + r"_(?P<v>mf)", 2.0, {"layers": ["mf"]}),
    # Brass.
    "horns": (VSCO, "Brass/F Horn/sus/*.wav", NOTE + r"_v(?P<v>\d)", .6, {"sustain": True, "floor": .15}),
    "trombones": (VSCO, "Brass/Tenor Trombone/sus/*.wav", NOTE + r"_v(?P<v>\d)", .5, {"sustain": True, "floor": .15}),
    "tuba": (VSCO, "Brass/Tuba/sus/*.wav", NOTE + r"_v(?P<v>\d)", .5, {"sustain": True, "floor": .15}),
    # Colours.
    # Rubbed wine glasses: only D#4, F#4, A#4 and D5, so keep them near those notes.
    "glass": (VCSL, "Idiophones/Friction Idiophones/Wine Glasses/Sustains/Slow/*.wav", r"_" + NOTE + r"_Slow", 1.5,
              {"sustain": True, "fixed": False}),
    "vibes_bowed": (VCSL, "Idiophones/Struck Idiophones/Vibraphone/Bowed/*.wav", NOTE + r"_rr", 2.5, {"sustain": True}),
    "vibes": (VCSL, "Idiophones/Struck Idiophones/Vibraphone/Soft Mallets/*.wav", NOTE + r"_v(?P<v>\d)", 2.5, {}),
    # A Kenyan kalimba (one strong layer) and a marimba: the ticking, wooden pulse under a scene.
    "kalimba": (VCSL, "Idiophones/Plucked Idiophones/Kalimba, Kenya/*.wav", NOTE + r"_k\d+_vl(?P<v>\d)", 1.0, {}),
    "marimba": (VCSL, "Idiophones/Struck Idiophones/Marimba/*.wav", NOTE + r"_(?P<v>soft|med|loud)", 1.0,
                {"layers": ["soft", "med", "loud"]}),
    "chimes": (VCSL, "Idiophones/Struck Idiophones/Hand Chimes/*.wav", r"sus_" + NOTE, 3.0, {}),
    # Tubular bells, loudest an octave over what is written. Under C4 they are slowed down, and are a clock in a big room.
    "bells": (VCSL, "Idiophones/Struck Idiophones/Tubular Bells 2/*.wav", r"hit_" + NOTE + r"_v(?P<v>\d)", 4.0, {}),
}


def files(library, pattern):
    return sorted(glob.glob(os.path.join(library, pattern)))


_loaded = {}


def load(name):
    if name not in _loaded:
        library, pattern, rx, release, extra = KIT[name]
        _loaded[name] = Sampler(name, library, pattern, rx, release, **extra)
    return _loaded[name]


class OneShots:
    """Unpitched hits picked by name pattern and dynamic: a bass drum, a gong, a cymbal. play(out, start, velocity)."""

    def __init__(self, name, library, pattern, order, release=3.0, gain=1.0):
        self.name, self.release, self.gain = name, release, gain
        paths = files(library, pattern)
        if not paths:
            raise FileNotFoundError("no samples for %s in %s/%s" % (name, library, pattern))
        rank = []
        for p in paths:
            base = os.path.basename(p).lower()
            score = next((i for i, key in enumerate(order) if key in base), len(order) // 2)
            rank.append((score, p))
        rank.sort()
        self.paths = [p for _, p in rank]
        self.cache, self.turn = {}, 0
        self.norm = LEVEL / loudest(self.get(self.paths[-1]), .5)

    def get(self, path):
        if path not in self.cache:
            x, rate = orchestra.read(path)
            if rate != RATE:
                frac = Fraction(RATE, rate).limit_denominator(1000)
                x = resample_poly(x, frac.numerator, frac.denominator, axis=0).astype(np.float32)
            self.cache[path] = x
        return self.cache[path]

    def render(self, velocity=.7, seconds=None, pitch=0.0):
        n = len(self.paths)
        i = min(n - 1, int(round(max(0, min(1, velocity)) * (n - 1))))
        # Alternate between neighbours of the same strength, so repeats differ.
        self.turn += 1
        if n > 2 and self.turn % 2:
            i = max(0, i - 1) if i == n - 1 else i + 1 if i == 0 else i + (1 if self.turn % 4 == 1 else -1)
        x = self.get(self.paths[i])
        if pitch:
            frac = Fraction(1 / 2 ** (pitch / 12)).limit_denominator(240)
            x = resample_poly(x, frac.numerator, frac.denominator, axis=0).astype(np.float32)
        if seconds is not None:
            want = int((seconds + self.release) * RATE)
            x = x[:want].copy()
            end = int(seconds * RATE)
            if end < len(x):
                x[end:] *= (np.cos(np.linspace(0, np.pi / 2, len(x) - end)) ** 2)[:, None]
        return x * self.norm * self.gain * (.25 + .75 * velocity)

    def play(self, out, start, velocity=.7, pan=0.0, seconds=None, pitch=0.0):
        add(out, start, self.render(velocity, seconds, pitch), pan)


HITS = {
    "bass_drum": (VCSL, "Membranophones/Struck Membranophones/Bass Drum 2/bassdrum_hit_*.wav",
                  ["_pp", "_mp", "_mf", "_f.", "_ff"]),
    "bass_drum_roll": (VCSL, "Membranophones/Struck Membranophones/Bass Drum 2/bassdrum_roll_*[!l].wav",
                       ["_pp", "_mp", "_mf", "_f.", "_ff"]),
    "gong": (VSCO, "VSCO 1 Percussion/varMetal/Gong/gong_hit_*.wav", ["_mp.", "mp-mf", "_mf", "_f.", "_ff", "_fff"]),
    "crash": (VSCO, "VSCO 1 Percussion/varMetal/Cymbals/clash/crash_hit_*.wav", ["_pp_", "_mp_", "_ff_", "_fff_"]),
    "frame_drum": (VCSL, "Membranophones/Struck Membranophones/Frame Drum/HDrumL_Hit_*.wav", ["_v2", "_v3"]),
    "frame_drum_muted": (VCSL, "Membranophones/Struck Membranophones/Frame Drum/HDrum?_HitMuted_*.wav", ["_v2", "_v3"]),
    # Darbuka strokes, measured: 1 is the deep "doum" (centroid 172 Hz), 2 and 3 the bright "tek" and "ka".
    "darbuka_doum": (VCSL, "Membranophones/Struck Membranophones/Darbuka/Darbuka_1_hit_*.wav", ["_vl1", "_vl2"]),
    "darbuka_tek": (VCSL, "Membranophones/Struck Membranophones/Darbuka/Darbuka_2_hit_*.wav", ["_vl1", "_vl2"]),
    "darbuka_ka": (VCSL, "Membranophones/Struck Membranophones/Darbuka/Darbuka_3_hit_*.wav", ["_vl1", "_vl2"]),
    "timpani": (VSCO, "Percussion/Timpani/Timpani1_Hit_*_Sum.wav", ["_v1", "_v3", "_v5"]),
    "timpani_roll": (VSCO, "Percussion/Timpani/Rolls/Timpani1_Roll_*.wav", ["_v3", "_v5"]),
}


def hits(name):
    key = "hits:" + name
    if key not in _loaded:
        library, pattern, order = HITS[name]
        _loaded[key] = OneShots(name, library, pattern, order)
    return _loaded[key]


CHOIR = os.path.join(BUILD, "choir-src", "audio")
# Real voices: a crowd singing in unison near F3 (men) and F4 (women), recorded by ShangusBurger (Shane Vincent) at
# GameSoundCon 2024 and released under CC0 1.0 on Freesound (the MS-decoded takes). Fetched as Freesound's public HQ
# previews into build/choir-src/audio/<id>.mp3, never committed; see docs/agents/audio.md, "The choir".
VOWELS = {"ah": [764220, 764221], "oh": [764230, 764231], "oo": [764232, 764233], "uh": [764234, 764235], "mm": [764229]}
CHOIR_USER = 11744683  # ShangusBurger's Freesound user id, part of each preview's address


def fetch_choir():
    """Downloads the choir takes (Freesound's public HQ previews, about 1.7 MB in all) into build/choir-src/audio.
    Run once: py -3 -I tools/music/kit.py --fetch-choir. Every take is CC0 1.0 (checked on its page, November 2026)."""
    from urllib.request import Request, urlopen
    os.makedirs(CHOIR, exist_ok=True)
    for ids in VOWELS.values():
        for sid in ids:
            path = os.path.join(CHOIR, "%d.mp3" % sid)
            if os.path.exists(path):
                continue
            url = "https://cdn.freesound.org/previews/%d/%d_%d-hq.mp3" % (sid // 1000, sid, CHOIR_USER)
            with urlopen(Request(url, headers={"User-Agent": "generic-client"}), timeout=60) as r, open(path, "wb") as f:
                f.write(r.read())
            print("fetched", path)


class Choir:
    """A choir from the crowd's held vowels. Every take is one pitch (about F3, with the women an octave above), so a
    note is the nearest take shifted at most five or six semitones (further and the voices turn chipmunk or giant):
    notes outside C3..B3 fold into it by octaves. Held notes crossfade through the steady middle of the take."""

    LOW, HIGH = midi("C3"), midi("B3")

    def __init__(self):
        self.takes, self.turn, self.cache = {}, {}, {}
        for vowel, ids in VOWELS.items():
            for sid in ids:
                path = os.path.join(CHOIR, "%d.mp3" % sid)
                if not os.path.exists(path):
                    raise FileNotFoundError("choir take %s missing: fetch build/choir-src (docs/agents/audio.md)" % path)
                x, rate = sf_read(path)
                if rate != RATE:
                    frac = Fraction(RATE, rate).limit_denominator(1000)
                    x = resample_poly(x, frac.numerator, frac.denominator, axis=0).astype(np.float32)
                x = voiced(x)
                self.takes.setdefault(vowel, []).append((x, pitch_near(x, 174.6), LEVEL / loudest(x)))

    def render(self, note, seconds, vowel="ah", velocity=.7, attack=.8, release=1.5):
        note = midi(note)
        while note < self.LOW:
            note += 12
        while note > self.HIGH:
            note -= 12
        takes = self.takes[vowel]
        i = self.turn.get(vowel, 0)
        self.turn[vowel] = i + 1
        x, base, norm = takes[i % len(takes)]
        ratio = 440.0 * 2 ** ((note - 69) / 12) / base
        key = (vowel, i % len(takes), round(ratio, 5))
        if key not in self.cache:
            frac = Fraction(1 / ratio).limit_denominator(240)
            self.cache[key] = resample_poly(x, frac.numerator, frac.denominator, axis=0).astype(np.float32)
        y = self.cache[key]
        want = int((seconds + release) * RATE)
        if want > len(y):
            y = extend(y, want)
        y = y[:want].copy()
        t = np.arange(len(y)) / RATE
        env = np.clip(t / max(attack, .01), 0, 1) ** 1.5
        end = seconds
        env *= np.clip((end + release - t) / max(release, .01), 0, 1) ** 1.2
        return y * env[:, None] * norm * (.25 + .75 * velocity)

    def play(self, out, start, note, seconds, vowel="ah", velocity=.7, pan=0.0, attack=.8, release=1.5):
        add(out, start, self.render(note, seconds, vowel, velocity, attack, release), pan)

    def chord(self, out, start, notes, seconds, vowel="ah", velocity=.7, attack=.8, release=1.5, spread=.7, rng=None):
        """A held chord, each voice a different take, spread across the sides and a few tens of milliseconds apart."""
        rng = rng or np.random.default_rng(len(notes))
        k = len(notes)
        for j, n in enumerate(notes):
            pan = (j / (k - 1) * 2 - 1) * spread if k > 1 else 0
            self.play(out, start + rng.uniform(0, .06), n, seconds, vowel, velocity, pan, attack, release)


def sf_read(path):
    import soundfile as sf
    x, rate = sf.read(path, dtype="float32", always_2d=True)
    if x.shape[1] == 1:
        x = np.repeat(x, 2, axis=1)
    return x[:, :2], rate


def voiced(x, below=10.0):
    """Trims a held take to where it sings: from the first to the last 50 ms within `below` dB of its loudest second,
    with short fades so the cut never clicks."""
    hop = int(.05 * RATE)
    power = np.array([np.mean(x[i:i + hop] ** 2) for i in range(0, len(x) - hop, hop)])
    db = 10 * np.log10(power + 1e-12)
    top = np.max(np.convolve(db, np.ones(20) / 20, mode="same"))
    keep = np.flatnonzero(db > top - below)
    a, b = keep[0] * hop, (keep[-1] + 1) * hop
    y = x[a:b].copy()
    f = min(len(y) // 4, int(.03 * RATE))
    y[:f] *= np.linspace(0, 1, f)[:, None]
    y[-f:] *= np.linspace(1, 0, f)[:, None]
    return y


def pitch_near(x, guess, width=.12):
    """The fundamental within +-`width` (as a ratio) of `guess`, from the middle of a held take."""
    mid = x[len(x) // 4: len(x) // 4 + (1 << 16), :].mean(axis=1)
    n = 1 << int(np.log2(len(mid)))
    spec = np.abs(np.fft.rfft(mid[:n] * np.hanning(n)))
    freqs = np.fft.rfftfreq(n, 1 / RATE)
    sel = np.flatnonzero((freqs > guess * (1 - width)) & (freqs < guess * (1 + width)))
    i = sel[np.argmax(spec[sel])]
    a, b, c = np.log(spec[i - 1] + 1e-30), np.log(spec[i] + 1e-30), np.log(spec[i + 1] + 1e-30)
    return (i + .5 * (a - c) / (a - 2 * b + c)) * RATE / n


_choir = None


def choir():
    global _choir
    if _choir is None:
        _choir = Choir()
    return _choir


if __name__ == "__main__":
    if "--fetch-choir" in sys.argv:
        fetch_choir()
    try:
        c = choir()
        for vowel, takes in c.takes.items():
            print("choir %-3s" % vowel, ", ".join("%.1f Hz %.1f s" % (b, len(x) / RATE) for x, b, _ in takes))
    except FileNotFoundError as e:
        print("choir MISSING", e)
    # Lists every instrument: its notes, layers and octave shift.
    for name in KIT:
        try:
            inst = load(name)
        except FileNotFoundError as e:
            print("%-14s MISSING %s" % (name, e))
            continue
        notes = sorted(inst.regions)
        layers = sorted({l for v in inst.regions.values() for l in v})
        print("%-14s %3d notes %3d..%-3d layers %s shift %+d norm %.2f" % (name, len(notes), notes[0], notes[-1], layers,
                                                                        inst.shift, inst.norm))
    for name in HITS:
        try:
            h = hits(name)
            print("%-14s %d hits: %s" % (name, len(h.paths), ", ".join(os.path.basename(p) for p in h.paths[:4])))
        except FileNotFoundError as e:
            print("%-14s MISSING %s" % (name, e))
