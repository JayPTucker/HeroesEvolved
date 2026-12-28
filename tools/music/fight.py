"""What the music of a boss fight needs that a film's doesn't (everything_twice.py, one_slice_at_a_time.py, two_hundred_and_eleven.py): bars, drums played by hand, and stretches that go round.

A fight is as long as it is, so its piece is one recording with a stretch for each part of the fight that goes round until the next part begins. A stretch is an entry, which is
heard once and begins on a blow (the game strikes it in), then the bars that go round, and then a bar or two more (its pad), which are the first of those bars over again: the game crosses
over from one to the other while both play the same thing, so nobody hears where it was. The game has these places from the piece's own class (guynorman/GuyScore.java,
keeper/KeeperScore.java, turning/DirectorScore.java); a test compares them with what is written here.

    G = fight.Grid(1.3, 12)                          # a bar and the steps in it
    ONE = fight.Stretch(0, 4, 48)                    # begins in bar 0 with four bars of entry, then forty-eight that go round
    notes = ONE.round([...])                         # [(bar, step, ...), ...] with the pad's added
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import players as P  # noqa: E402  (first: it puts build/audio-tools on the path)
import numpy as np  # noqa: E402

RATE = P.RATE
PAD = 2


class Grid:
    def __init__(self, bar, steps):
        self.bar, self.steps, self.step = bar, steps, bar / steps

    def __call__(self, bar, step=0.0):
        return self.bar * bar + self.step * step


class Stretch:
    """Bars `begins` to `ends` of the recording: the entry, what goes round, and the pad."""

    def __init__(self, begins, entry, goes, pad=PAD):
        self.begins, self.first, self.last = begins, begins + entry, begins + entry + goes
        self.goes, self.pad, self.ends = goes, pad, begins + entry + goes + pad

    def round(self, events, key=0):
        """`events` have their bar at `key`; the ones in the first bars of the round are played again in the pad."""
        out = list(events)
        for e in events:
            if self.first <= e[key] < self.first + self.pad:
                out.append(tuple(e[:key]) + (e[key] + self.goes,) + tuple(e[key + 1:]))
        return out


# kind: (files, soft to loud, low pass, width, where it stands, dB, how long it may ring)
DRUM = "Membranophones/Struck Membranophones/"
METAL = "Idiophones/Struck Idiophones/"
SKINS = {
    "deep": (DRUM + "Frame Drum/HDrumL_Hit_*.wav", ["_v2", "_v3"], 900, .3, 0, 0, 2.6),
    "low": (DRUM + "Conga/Tumba_HitFM_*.wav", ["_v1", "_v2", "_v3", "_v4"], 900, .25, -.12, 0, .9),
    "doum": (DRUM + "Darbuka/Darbuka_1_hit_*.wav", ["_vl1", "_vl2"], 4000, .3, .1, -1, 1.1),
    "tek": (DRUM + "Darbuka/Darbuka_2_hit_*.wav", ["_vl1", "_vl2"], 8000, .3, .3, -4, .4),
    "ka": (DRUM + "Darbuka/Darbuka_3_hit_*.wav", ["_vl1", "_vl2"], 7000, .3, -.32, -5, .4),
    "slap": (DRUM + "Bongos/BongoL_HitMuted2_*.wav", ["_v1", "_v2", "_v3"], 7000, .25, -.4, -4, .4),
    "log": (METAL + "Slit Drum/LogDrumLo_MedM_*.wav", ["_v1", "_v2", "_v3"], 1400, .3, .35, -2, .9),
    "shake": (METAL + "Shaker, Small/Mid_ShakerHighFaster_Down_*.wav", ["_rr"], 5200, .3, .2, -14, .25),
    "tap": (METAL + "Claves/Claves1_Hit_*.wav", ["_v1", "_v2", "_v3"], 2600, .2, 0, -6, .3),
    "rail": (METAL + "Brake Drum/BrakeDrum1_YarnM_*.wav", ["_v1", "_v2", "_v3"], 2400, .3, 0, -6, 1.4),
    "iron": (METAL + "Brake Drum/BrakeDrum1_Susp_*.wav", ["_v1", "_v3"], 2600, .45, -.2, -5, 3.0),
}


class Skins:
    """Hands on drums. `play(out, second, kind, 0..1)`: softly it is darker too, no two strokes are the same recording, and none is quite in time."""

    def __init__(self, seed=1):
        import kit
        self.kit, self.rng, self.made, self.turn = kit, np.random.default_rng(seed), {}, {}

    def _takes(self, kind):
        if kind not in self.made:
            files, order = SKINS[kind][:2]
            names = sorted(self.kit.files(self.kit.VCSL, files))
            by = [[n for n in names if key in os.path.basename(n)] for key in order]
            out = []
            for layer in [b for b in by if b]:
                got = []
                for n in layer:
                    x, rate = self.kit.orchestra.read(n)
                    x = x if rate == RATE else P.pitched(x, rate / RATE)
                    x = P.lowpass(P.seated(x, SKINS[kind][3]), SKINS[kind][2], 1)[:int(SKINS[kind][6] * RATE)].copy()
                    k = min(len(x) // 3, int(.2 * RATE))
                    x[-k:] *= np.linspace(1, 0, k)[:, None]
                    got.append(x * (.12 / max(1e-6, float(np.sqrt((x[:int(.12 * RATE)] ** 2).mean())))))
                out.append(got)
            self.made[kind] = out
        return self.made[kind]

    def play(self, out, t, kind, v, side=1, tight=.004):
        v = float(np.clip(v + self.rng.uniform(-.03, .03), .03, 1))
        layers = self._takes(kind)
        takes = layers[min(len(layers) - 1, int(v * len(layers)))]
        i = self.turn[kind] = self.turn.get(kind, -1) + 1
        x = takes[i % len(takes)]
        if v < .7:
            x = P.lowpass(x, 900 + 7000 * v, 1)
        P.put(out, max(0, t + self.rng.normal(0, tight)), x, SKINS[kind][4] * side, P.db(SKINS[kind][5] - 17 * (1 - v)))


def spiccato(out, bows, pan=.2, tone=5200, seed=5):
    """Bows that bounce: [(second, note, 0..1), ...], the cellos below B3 and the violins above it. Short, dry, and every one of them has an edge."""
    low, high, rng = P.Struck("cellos_spic", .3, seed), P.Struck("violins_spic", .3, seed + 1), np.random.default_rng(seed)
    for t, n, v in bows:
        who, side = (low, 1) if P.midi(n) < 59 else (high, -1)
        who.play(out, max(0, t + float(np.clip(rng.normal(0, .003), -.008, .008))), n, float(np.clip(v, .05, 1)), .45, pan * side, tone)
    return out


def later(x, seconds, low=220, high=2200, by=-5.0):
    """The same thing again, `seconds` later and from the other side, with its body gone: what hung in the air comes down."""
    n = int(seconds * RATE)
    y = np.zeros_like(x)
    y[n:] = x[:-n, ::-1]
    return (P.lowpass(P.highpass(y, low), high, 1) * P.db(by)).astype(np.float32)


def only(x, stretches, fade=.02):
    """`x` between these seconds, [(from, to), ...], and nothing anywhere else."""
    env = np.zeros(len(x), np.float32)
    k = int(fade * RATE)
    for a, b in stretches:
        i, j = max(0, int(a * RATE)), min(len(x), int(b * RATE))
        if j - i > 2 * k:
            env[i:j], env[i:i + k], env[j - k:j] = 1, np.linspace(0, 1, k), np.linspace(1, 0, k)
    return x * env[:, None]


def drawn_in(out, x, t, seconds, gain=0.0):
    """What was struck, backwards, so that it is loudest at `t`: it comes back to where it was."""
    y = x[:int(seconds * RATE)][::-1].copy()
    y *= (np.linspace(0, 1, len(y)) ** 1.5)[:, None]
    k = int(.01 * RATE)
    y[-k:] *= np.linspace(1, 0, k)[:, None]
    P.put(out, t - len(y) / RATE, y, 0, P.db(gain))


def nearer(bus, hall=.5):
    """A bus of the desk with less of the hall: a fight is in the room with you."""
    return bus[:3] + (bus[3] * hall, bus[4] * hall) + bus[5:]


def straight(points, grid):
    """[(bar, value), ...] as [(second, value), ...]."""
    return [(grid(q[0]), q[1]) for q in points]
