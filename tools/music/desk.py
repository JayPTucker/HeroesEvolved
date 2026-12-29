"""One mixing desk for the scores written to a film (how_it_ends.py, the_landing.py), as What the Sky Let Go is mixed.

    SCORE = desk.Score("how_it_ends", seconds, PLAYED, DESK, silent=[...])
    if __name__ == "__main__": SCORE.main()

PLAYED is {name: function}, each giving {bus: (frames, 2)} (several may play into one bus); DESK is {bus: (loudness of its loudest ten seconds in LUFS, low cut,
high shelf corner and dB, hall, far, width)}. `silent` is where there is no music at all, [(from, to, seconds it takes to go)]: what was ringing
when a silence begins never comes back after it. `wordless` is where the man is not heard, not even an echo of him: [(from, to)]. `fixed` pins every gain ({bus: dB, "master": dB, "after": dB}), for a score whose sound is
settled and must stay as it was heard whatever else is written round it.
"""
import os
import sys
from concurrent.futures import ProcessPoolExecutor

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import players as P  # noqa: E402  (first: it puts build/audio-tools on the path)
import numpy as np  # noqa: E402

import voice  # noqa: E402
import what_the_sky_let_go as sky  # noqa: E402

RATE = P.RATE
PREVIEW = sky.PREVIEW
# While the voice calls, whoever else has a tune steps back this far (dB).
GIVE_WAY = {"violins": 3.5, "cello_song": 3, "voices": 4, "horns": 3, "piano_lead": 2, "bed": 1.5, "piano_hands": 1}
_put = P.put


def held(frames, chords, swell, end):
    """{"bed", "basses", "sub"}: the low strings holding `chords`, [(from, basses, [cellos], [violas]), ...] with None for whoever rests. A note two chords share
    stays under one bow, every change is a crossfade, whoever has nothing more to play fades out, and `swell(t)` is how loud all of them are. A sine lies under
    the basses, felt more than heard."""
    bed, low, sub = (np.zeros((frames, 2), np.float32) for _ in range(3))
    s = {"basses": P.Strings("basses", .15, .1, 11), "cellos": P.Strings("cellos", .3, .28, 12), "violas": P.Strings("violas", .35, -.12, 13)}
    starts = [c[0] for c in chords] + [end]
    for name, notes in [("basses", [c[1] for c in chords])] + [(n, [c[k][v] for c in chords]) for n, k in (("cellos", 2), ("violas", 3)) for v in range(2)]:
        i = 0
        while i < len(notes):
            j = i + 1
            while j < len(notes) and notes[j] == notes[i] and starts[j] - starts[i] < 14:
                j += 1
            if notes[i]:
                a, b = starts[i], starts[j]
                fresh, leaves = i == 0 or not notes[i - 1], j == len(notes) or not notes[j]
                early = 0 if fresh else .28
                shape = [(t - a + early, swell(t)) for t in np.arange(a - early, b + 2.6, .2)]
                s[name].play(low if name == "basses" else bed, max(0, a - early), notes[i], b - a + early + (0 if leaves else .3), shape, attack=1.3 if fresh else .5, release=2.2 if leaves else .8)
            i = j
    for k, c in enumerate(chords):
        if not c[1]:
            continue
        n, a, b = P.midi(c[1]), starts[k], starts[k + 1]
        while n > 33:
            n -= 12
        t = np.arange(int((b - a + .5) * RATE)) / RATE
        env = np.sin(np.clip(t / .3, 0, 1) * np.pi / 2) ** 2 * np.cos(np.clip((t - (b - a) + .05) / .5, 0, 1) * np.pi / 2) ** 2
        x = np.sin(2 * np.pi * P.hz(n) * t) * env * .1 * 10 ** (-24 * (1 - swell(a)) / 20)
        P.put(sub, a, np.stack([x, x], axis=1).astype(np.float32))
    return {"bed": bed, "basses": low, "sub": sub}


class Score:
    def __init__(self, name, length, played, desk, silent=(), give_way=None, fixed=None, lufs=-17.5, wordless=()):
        self.name, self.length, self.played, self.desk = name, length, played, desk
        self.wordless = list(wordless)
        self.silent, self.give_way, self.fixed, self.lufs = list(silent), give_way or GIVE_WAY, fixed, lufs
        self.frames = int(length * RATE)
        self.parts = os.path.join(sky.ROOT, "build", "music-parts", name)
        P.put = self.put

    # ---- playing

    def blank(self):
        return np.zeros((self.frames, 2), np.float32)

    def put(self, out, start, x, pan=0.0, gain=1.0):
        """A note that runs into a silence ends inside it, where nobody hears it go."""
        if start < 0:
            x, start = x[int(-start * RATE):], 0.0
        for a, b, fall in self.silent:
            if start < a:                                                      # (the first silence it meets)
                n = int((a + fall + .4 - start) * RATE)
                if n < len(x):
                    x = x[:n].copy()
                    k = min(n, int(.35 * RATE))
                    x[-k:] *= np.linspace(1, 0, k, dtype=np.float32)[:, None] if x.ndim > 1 else np.linspace(1, 0, k, dtype=np.float32)
                break
        _put(out, start, x, pan, gain)

    def play(self, name):
        import time
        began = time.time()
        for part, x in self.played[name]().items():
            if not np.isfinite(x).all():
                raise ValueError("%s: not a number somewhere" % part)
            np.save(os.path.join(self.parts, name + "." + part + ".npy"), x)
        return "%s %.0f s" % (name, time.time() - began)

    # ---- mixing

    def load(self, name):
        files = [os.path.join(self.parts, "%s.%s.npy" % (part, name)) for part in self.played]
        return sum(np.load(f).astype(np.float64) for f in files if os.path.exists(f))

    def apart(self, x, effect):
        """An echo or a room, for each stretch between two silences by itself."""
        edges = [0.0] + [b for _, b, _ in self.silent] + [self.length]
        out = np.zeros((self.frames, 2))
        for a, b in zip(edges, edges[1:]):
            i, j = int(a * RATE), int(b * RATE)
            if j - i > 5 * RATE:                                               # (a shorter one is only the breath before a score begins)
                out[i:j] = effect(x[i:j])
        return out

    def gate(self, x):
        """Nothing at all in the silences, not even the room."""
        t = np.arange(len(x)) / RATE
        for a, b, fall in self.silent:
            x = x * np.where(t < a, 1, np.where(t < b, np.cos(np.clip((t - a) / fall, 0, 1) * np.pi / 2) ** 2, 1))[:, None]
        return x

    def calling(self):
        """0 to 1: how much the voice is singing, at every sample."""
        from scipy.ndimage import gaussian_filter1d, maximum_filter1d
        x = self.load("voice")
        if np.ndim(x) == 0:                                                    # (nobody sings in this one, or his recordings aren't here)
            return np.zeros(self.frames)
        x = x.mean(axis=1)
        hop = 441
        level = np.sqrt(np.mean(x[:len(x) // hop * hop].reshape(-1, hop) ** 2, axis=1))
        if not (level > 1e-5).any():                                           # (nobody sings near in this one)
            return np.zeros(len(x))
        top = self.fixed["calling"] if self.fixed else np.percentile(level[level > 1e-5], 85)
        level = np.clip(level / (top + 1e-12), 0, 1) ** .7
        level = gaussian_filter1d(maximum_filter1d(level, 25), 18)
        return np.interp(np.arange(len(x)), np.arange(len(level)) * hop, level)

    def treat(self, name):
        loud, low, high, _, _, width = self.desk[name]
        x = P.highpass(self.load(name), low)
        if high:
            x = x + (10 ** (high[1] / 20) - 1) * P.highpass(x, high[0], 1)
        mid, side = x.mean(axis=1), (x[:, 0] - x[:, 1]) / 2 * width
        x = np.stack([mid + side, mid - side], axis=1)
        if name in ("voice", "voice_far"):
            x = self.apart(x, voice.echoing)
        if name in ("piano_lead", "vibes"):
            x = x + self.apart(x, lambda y: P.echoes(y, 1.45, .28, 4, 1800)) * .7
        gain = P.db(self.fixed[name] if self.fixed else loud - sky.loudest(x))
        if name == "voice":                                                    # his chest goes with him, whatever he is set to
            x = x + self.apart(P.highpass(self.load("voice_low"), 120), voice.beneath)
        x = x * gain
        if name.startswith("voice_") or name == "voice":
            t = np.arange(len(x)) / RATE
            for a, b in self.wordless:                                         # gone a second before, as a breath goes
                x = x * np.interp(t, [a - 1, a, b, b + .2], [1, 0, 0, 1])[:, None]
        if name in self.give_way:
            x = x * P.db(-self.give_way[name] * self.calling())[:, None]
        if name in ("piano_lead", "piano_hands", "drums"):
            x = sky.limit(x, .36, .02)[0]
        np.save(os.path.join(self.parts, "_" + name + ".npy"), x.astype(np.float32))
        return name

    def room(self, kind):
        send = np.zeros((self.frames, 2))
        for name, s in self.desk.items():
            amount = s[3] if kind == "hall" else s[4]
            if amount:
                send += np.load(os.path.join(self.parts, "_" + name + ".npy")) * amount
        send = self.gate(send)
        if kind == "hall":
            return self.apart(send, lambda y: P.reverb(y, 180, 8000, low=3.4, high=1.0, predelay=.03, seed=21))
        return self.apart(send, lambda y: P.reverb(y, 240, 5500, low=8.0, high=1.8, predelay=.06, seed=22, build=.12))

    def master(self, x, ceiling=.86):
        """What the Sky Let Go's, with its two gains pinned if the score is settled."""
        from scipy.signal import lfilter
        x = P.highpass(x, 24)
        x = x + (10 ** (4 / 20) - 1) * P.highpass(x, 5000, 1)
        x = x - .28 * P.highpass(P.lowpass(x, 850, 1), 270, 1)
        x = x * P.db(self.fixed["master"] if self.fixed else self.lufs - P.measure.lufs(x, RATE))
        a = np.exp(-1 / (.25 * RATE))
        over = np.maximum(0, 10 * np.log10(lfilter([1 - a], [1, -a], np.mean(x ** 2, axis=1)) + 1e-12) + 17)
        x = x * (10 ** (-(over * .3) / 20))[:, None]
        x = x * P.db(self.fixed["after"] if self.fixed else self.lufs - P.measure.lufs(x, RATE))
        x = sky.limit(x, ceiling * 1.25, .04)[0]
        x, gain = sky.limit(x, ceiling)
        print("limiter: %.1f dB at most, working %.1f%% of the time" % (20 * np.log10(gain.min()), 100 * np.mean(gain < .99)))
        return np.clip(x, -ceiling, ceiling)

    def mix(self, pool, finish=None):
        list(pool.map(self.treat, self.desk))
        dry = np.zeros((self.frames, 2))
        for name in self.desk:
            dry += np.load(os.path.join(self.parts, "_" + name + ".npy"))
        hall, far = pool.map(self.room, ["hall", "far"])
        x = self.gate(self.master(self.gate(dry + hall + far)))
        return finish(x) if finish else x

    def write(self, x, name=None):
        import soundfile as sf
        path = os.path.join(PREVIEW, name or self.name)
        sf.write(path + ".wav", x.astype(np.float32), RATE, subtype="PCM_24")
        # (libsndfile's encoders overflow the stack on one long write.)
        with sf.SoundFile(path + ".mp3", "w", RATE, 2, format="MP3", subtype="MPEG_LAYER_III", compression_level=.0) as f:
            for i in range(0, len(x), 4096):
                f.write(x[i:i + 4096].astype(np.float32))
        print("wrote", path + ".wav and .mp3")

    def main(self, finish=None):
        os.makedirs(self.parts, exist_ok=True)
        os.makedirs(PREVIEW, exist_ok=True)
        only = next((a.split(",") for a in sys.argv[sys.argv.index("--only") + 1:][:1]), None) if "--only" in sys.argv else None
        # (Each holds a few whole tracks at once: a long piece on a machine with little memory wants MUSIC_JOBS=2.)
        with ProcessPoolExecutor(int(os.environ.get("MUSIC_JOBS", 6))) as pool:
            if "--mix" not in sys.argv:
                print("; ".join(pool.map(self.play, only or self.played)), flush=True)
            x = self.mix(pool, finish)
        self.write(x)
