"""What the scores for one film each have in common (up_you_get.py, not_that_way.py, the_gap.py, what_he_held.py, a_lamp_in_the_window.py): the held chords, who
plays a list of notes into which bus, the one drum, the crowd, the man, and a desk to begin from. A score is then its own notes and little else:

    S = scene.Scene("the_gap", 87, CHORDS, SWELL, seed=170)
    def piano(): return S.keys(lead=[(second, note, ring, velocity), ...], hands=[...])
    PLAYED = {"beds": S.beds, "piano": piano, ...}
    SCORE = desk.Score(S.name, S.length, PLAYED, scene.desk_with(...), S.silent, scene.GIVE_WAY)

CHORDS is [(second, bass, [two cellos], [two violas]), ...], None for whoever rests; SWELL is how loud they are, [(second, 0..1), ...]. All seconds are the film's own.
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import players as P  # noqa: E402  (first: it puts build/audio-tools on the path)
import numpy as np  # noqa: E402

import desk  # noqa: E402
import how_it_ends as before  # noqa: E402

RATE = P.RATE
human = before.human

# bus: (loudness of its loudest ten seconds in LUFS, low cut, high shelf corner and dB, hall, far, width)
DESK = {
    "piano_lead": (-24, 80, (4000, .5), .36, .18, 1.0), "piano_hands": (-25, 30, (2500, -2), .30, .10, 1.2), "bed": (-24.5, 55, (2800, -1), .40, .12, 1.15), "basses": (-25, 28, (900, -5), .14, .0, .9),
    "sub": (-28, 24, None, 0, 0, 0), "violins": (-22.5, 150, (3200, -1.5), .48, .22, 1.1), "light": (-25, 200, (4000, -1), .50, .3, 1.1), "cello_song": (-24.5, 60, (3000, -1), .42, .12, 1.0),
    "motor": (-28, 70, (3000, 1), .24, .05, 1.1), "pluck": (-28, 60, (3500, 0), .28, .08, 1.1), "horns": (-26, 80, (2200, -1), .55, .22, 1.1), "box": (-28, 250, (3500, 0), .34, .25, 1.2),
    "vibes": (-33, 250, (4000, 0), .35, .8, 1.2), "voice": (-22, 130, None, .62, .36, 1.0), "voice_far": (-28, 150, None, .70, .9, 1.0), "answer": (-32, 150, None, .5, .3, 1.0),
    "air": (-29, 140, (2500, 0), .25, .30, 1.2), "voices": (-27.5, 130, (3000, 0), .40, .45, 1.25), "drums": (-28, 26, (1800, -1), .30, .16, .9), "cymbal": (-36, 300, (6000, 0), .35, .15, 1.0),
}
# One note of his, from nothing and back.
GLIDE = (-30, 180, (3000, -2), .5, 1.0, 1.3)
GIVE_WAY = {"violins": 4, "cello_song": 3, "voices": 4, "horns": 3, "piano_lead": 2, "bed": 1.5, "piano_hands": 1}


def desk_with(without=(), **louder):
    """The desk above, with some buses set to another loudness and without some."""
    return {name: (louder.get(name, bus[0]),) + bus[1:] for name, bus in DESK.items() if name not in without}


class curve:
    """[(second, value), ...] as a function of the second. (A class, because the players are other processes, and a closure can't be sent there.)"""

    def __init__(self, points):
        self.at, self.values = [q[0] for q in points], [q[1] for q in points]

    def __call__(self, t):
        return np.interp(t, self.at, self.values)


def bend(x, points):
    """What was played, drawn off its note as a string is: [(second, half steps), ...]. It is read slower or faster, so the rest of it is that much later or sooner."""
    off = curve(points)(np.arange(len(x)) / RATE)
    at = np.cumsum(2 ** (off / 12)) - 1
    return np.stack([np.interp(at, np.arange(len(x)), x[:, side], right=0) for side in (0, 1)], axis=1).astype(np.float32)


class Scene:
    def __init__(self, name, length, chords, swell, seed):
        self.name, self.length, self.chords, self.seed = name, length, chords, seed
        self.frames, self.swell = int(length * RATE), curve(swell)
        self.silent = [(length - .3, length, .25)]

    def blank(self):
        return np.zeros((self.frames, 2), np.float32)

    def harmony(self):
        return [(t, [n for n in [low] + c + v if n]) for t, low, c, v in self.chords]

    def chord(self, t):
        """Its notes at `t`, from the bottom, as numbers."""
        return next([P.midi(n) for n in notes] for when, notes in reversed(self.harmony()) if when <= t + .01)

    # ---- who plays

    def beds(self, end=3.0):
        return desk.held(self.frames, self.chords, lambda t: float(self.swell(t)), self.length - end)

    def keys(self, lead=(), hands=()):
        """The piano: [(second, note, ring, velocity), ...] for either hand."""
        out = {"piano_lead": self.blank(), "piano_hands": self.blank()}
        p, rng = P.Piano(), np.random.default_rng(self.seed)
        for bus, notes, pan in (("piano_lead", lead, .08), ("piano_hands", hands, None)):
            for t, n, ring, v in notes:
                p.play(out[bus], max(0, t + human(rng, .004)), n, ring, v + rng.uniform(-.012, .012), pan=pan)
        return out

    def struck(self, box=(), vibes=(), pluck=()):
        """Kalimba, vibraphone and plucked cellos: [(second, note, velocity), ...]. The kalimba speaks an octave over what is written, as a music box would."""
        out, rng = {}, np.random.default_rng(self.seed + 1)
        for bus, name, notes, width, ring, pan, tone, up in (("box", "kalimba", box, .1, 2.4, .2, 4600, 12), ("vibes", "vibes", vibes, .3, 6, -.3, 6000, 0), ("pluck", "cellos_pizz", pluck, .25, 1.8, .12, 3800, 0)):
            if notes:
                out[bus], who = self.blank(), P.Struck(name, width, self.seed + len(bus))
                for t, n, v in notes:
                    who.play(out[bus], max(0, t + human(rng, .004)), P.midi(n) + up, v, ring, pan, tone)
        return out

    def section(self, out, who, notes, dyn, pan=0.0, **shape):
        """A section sings a line: [(second, note, seconds), ...], as loud as [(second, 0..1), ...] says."""
        P.Strings(who, .35, pan, self.seed + 7 * len(notes) + len(who)).line(out, [(t, P.midi(n), s) for t, n, s in notes], dyn, **shape)
        return out

    def chorale(self, out, who, parts, pan=0.0):
        """Held notes with a swell each: [(from, to, [notes], how loud, and at the end, attack, release), ...]."""
        s = P.Strings(who, .25, pan, self.seed + 3)
        for a, b, notes, v, w, attack, release in parts:
            for n in notes:
                s.play(out, max(0, a - .02), n, b - a + .1, [(0, v), (b - a, w)], attack=attack, release=release)
        return out

    def short(self, out, bows):
        """Short bows, cellos and violas by turns: [(second, note, seconds, 0..1), ...]."""
        c, d = P.Strings("cellos", .3, .2, self.seed + 4), P.Strings("violas", .3, -.2, self.seed + 5)
        rng = np.random.default_rng(self.seed + 6)
        for k, (t, n, s, v) in enumerate(bows):
            (c if k % 2 == 0 else d).play(out, max(0, t + human(rng, .003)), n, s, float(np.clip(v, .05, 1)), attack=.022, release=.15)
        return out

    def clouds(self, parts):
        """The air over it: [(from, to, [notes], level, attack, release), ...]; the violins, and cellos an octave under the lower two."""
        out = self.blank()
        for i, (a, b, notes, level, up, down) in enumerate(parts):
            P.cloud(out, max(0, a - .3), b - a + .3, notes, "violins", level, up, down, .6, 2300, seed=10 * self.seed + i)
            P.cloud(out, max(0, a - .3), b - a + .3, [P.midi(n) - 12 for n in notes[:2]], "cellos", level, up, down, .6, 1200, seed=10 * self.seed + 50 + i)
        return {"air": out}

    def crowd(self, parts):
        """[(from, to, [notes], vowel, level, attack, release), ...]"""
        out = self.blank()
        for i, (a, b, notes, vowel, level, up, down) in enumerate(parts):
            P.cloud(out, a, b - a, notes, "choir:" + vowel, level, up, down, .35, 2800, seed=10 * self.seed + 80 + i, side=.75)
        return {"voices": out}

    def man(self, calls, swells=()):
        """With `swells` [(when, note, seconds, how hard), ...] there is one bus more, "voice_glide": put GLIDE on the desk for it."""
        import voice
        parts = voice.sing(calls, self.frames, swells, self.harmony(), self.seed)
        return {name: parts[name] for name in ("voice", "voice_low", "voice_far", "answer") + (("voice_glide",) if swells else ())}

    def drums(self, hits, tops=()):
        """The one big drum, [(second, velocity), ...], and a cymbal that swells to each of `tops`, [(second, dB), ...]."""
        import kit
        out, metal, bass = self.blank(), self.blank(), kit.hits("bass_drum")
        for t, v in hits:
            P.put(out, t, P.lowpass(P.seated(bass.render(v), .15), 300, 2) * P.db(-22 * (1 - v)))
        if not tops:
            return {"drums": out}
        x, rate = kit.orchestra.read(os.path.join(kit.VCSL, "Idiophones", "Struck Idiophones", "Suspended Cymbal 1", "susCymb1_cresc_4s.wav"))
        x = P.lowpass(P.seated(P.pitched(x, rate / RATE), .3), 4500, 1)
        x = x * P.db(P.REF - P.loudness(x))
        top = int(np.argmax(np.convolve(np.abs(x).max(axis=1), np.ones(2000) / 2000, "same"))) / RATE
        for t, db in tops:
            P.put(metal, t - top, x, .15, P.db(db))
        return {"drums": out, "cymbal": metal}


def levelled(points):
    """The finished mix evened out: [(second, dB), ...]."""
    by = curve(points)
    return lambda x: x * P.db(by(np.arange(len(x)) / RATE))[:, None]
