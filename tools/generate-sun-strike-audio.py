"""The day the new world's sun is struck: a bang over the town, the blow, and the ground shaking (December 2026).

Three sounds on the ticks of ``flare/StrikeGeometry``, played to everyone in the new world as they are (no place of their own: it is the
whole sky, and then the whole ground). Built from what each would be:

* **The bang**: something enormous arriving faster than sound. A pressure wave is a crack, a drop and a second crack (an N, 90 ms
  across); the ground answers it lower (38 to 70 Hz) and the fronts of the street give it back, each a little later, duller and further
  to one side; and it rolls off over the fields as thunder does. Over it, from the first tenth of a second, the light itself going by overhead:
  air tearing, high as it comes and falling as it goes away, thinning to nothing by the time it is in the sun (2.8 seconds on).
* **The blow**: ninety million miles off, so nobody ought to hear a thing. What they get is felt: one long push of air on the
  ears, under 60 Hz with a soft edge, and then every wire and pane in the street humming very quietly after it, no two together.
* **The ground**: it comes up through the feet first (20 to 80 Hz, never even: three slow rockings that get in each other's way),
  grit and slates over it, window panes chattering in their frames, and the scaffolding's tubes knocking in their clamps. It dies down over the
  last second, before the rope is heard to creak.

    py -3 tools/generate-sun-strike-audio.py           # writes sounds/sun, sounds.json, subtitles
    py -3 tools/generate-sun-strike-audio.py --check   # measures every file, writes nothing

48 kHz stereo Ogg Vorbis, all synthesized here. Requires numpy, scipy and soundfile in build/audio-tools.
"""
from pathlib import Path
import json
import sys

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "build/audio-tools"))
import numpy as np
import soundfile as sf
from scipy.signal import butter, sosfilt, sosfiltfilt

RATE = 48000
ASSETS = ROOT / "src/main/resources/assets/heroesevolved"
OUT = ASSETS / "sounds/sun"
SUBTITLES = {"bang": "An explosion over the town", "struck": "Something hits the sun", "quake": "The ground shakes"}


def time(seconds):
    return np.arange(int(seconds * RATE)) / RATE


def band(x, low, high):
    return sosfilt(butter(2, (low, high), "band", fs=RATE, output="sos"), x)


def low(x, hz, order=2):
    return sosfilt(butter(order, hz, "low", fs=RATE, output="sos"), x)


def unit(x):
    return x / np.abs(x).max()


def pan(x, side):
    """One sound, ``side`` from -1 (left) to 1 (right), as loud wherever it is."""
    a = (side + 1) * np.pi / 4
    return np.stack([x * np.cos(a), x * np.sin(a)], 1)


def wide(rng, t, lo, hi):
    """Noise that is nowhere: a little of the same in both ears, and the rest each its own."""
    same = rng.standard_normal(len(t))
    return np.stack([band(.45 * same + .9 * rng.standard_normal(len(t)), lo, hi) for _ in range(2)], 1)


def late(x, seconds):
    n = int(seconds * RATE)
    return np.concatenate([np.zeros((n,) + x.shape[1:]), x[:len(x) - n]])


def moving(rng, t, high, falls, ends):
    """Air torn by something going by and away: noise whose upper edge falls, cut into short pieces so each has its own filter."""
    out, n, step = np.zeros((len(t), 2)), int(.12 * RATE), int(.06 * RATE)
    noise, window = [rng.standard_normal(len(t)) for _ in range(2)], np.hanning(n)
    for at in range(0, len(t) - n, step):
        s = at / RATE
        if s > ends:
            break
        top = max(260, high * np.exp(-s / falls))
        for ear in range(2):
            out[at:at + n, ear] += band(noise[ear][at:at + n], top * .22, top) * window
    return out


def bang(rng):
    t = time(6.2)
    at, d = .01, np.maximum(0, t - .01)
    n_wave = np.where((d > 0) & (d < .09), 1 - 2 * d / .09, 0)
    crack = low(n_wave, 5200) + .8 * band(rng.standard_normal(len(t)), 300, 9000) * (np.exp(-d / .006) + .8 * np.exp(-np.maximum(0, t - at - .09) / .009) * (t >= at + .09)) * (t >= at)
    ground = (np.sin(2 * np.pi * (38 * d + 32 * .09 * (1 - np.exp(-d / .09)))) + .5 * np.sin(2 * np.pi * (61 * d + 20 * .06 * (1 - np.exp(-d / .06))))) * np.exp(-d / .55) * (t >= at)
    # The street gives it back: each wall later, duller and further round.
    walls = np.zeros((len(t), 2))
    for seconds, side, loud, top in ((.13, -.7, .5, 2600), (.21, .8, .42, 2100), (.36, -.4, .3, 1500), (.55, .5, .24, 1100), (.83, -.9, .17, 800), (1.2, .9, .12, 600)):
        walls += loud * late(pan(low(crack, top), side), seconds)
    # Rolling off over the fields: thunder is the same bang from further and further along the line of it.
    roll = np.zeros((len(t), 2))
    for s in np.sort(rng.uniform(.15, 4.2, 26)):
        body = band(rng.standard_normal(int(.9 * RATE)), 36, 420 * np.exp(-s / 2.2) + 90) * np.hanning(int(.9 * RATE)) ** .7
        i = int(s * RATE)
        body = body[:len(t) - i]
        roll[i:i + len(body)] += pan(body, rng.uniform(-.8, .8)) * rng.uniform(.4, 1) * np.exp(-s / 1.7)
    tears = moving(rng, t, 7800, .95, 2.9) * (np.clip((t - .06) / .22, 0, 1) * np.exp(-np.maximum(0, t - .35) / .85) * np.clip((2.9 - t) / .5, 0, 1))[:, None]
    mid = np.stack([crack] * 2, 1)
    return 1.15 * unit(mid) + .85 * unit(np.stack([ground] * 2, 1)) + .6 * unit(walls) + .5 * unit(roll) + .42 * unit(tears)


def struck(rng):
    t = time(4.6)
    d = np.maximum(0, t - .02)
    push = np.sin(2 * np.pi * (31 * d + 26 * .16 * (1 - np.exp(-d / .16)))) * np.clip(d / .03, 0, 1) * np.exp(-d / .75)
    knee = np.sin(2 * np.pi * 92 * d) * np.exp(-d / .22) * np.clip(d / .02, 0, 1)
    air = wide(rng, t, 60, 700) * (np.clip(d / .05, 0, 1) * np.exp(-d / .5))[:, None]
    # Every wire in the street, each at its own note and its own time.
    wires = np.zeros((len(t), 2))
    for hz, side in ((311, -.8), (373.5, .6), (468, -.3), (559.5, .85), (702, -.6), (839, .2), (1046, .7), (1249, -.9)):
        start, slow = rng.uniform(.08, .5), rng.uniform(2.1, 5.3)
        e = np.clip((t - start) / .7, 0, 1) ** 2 * np.exp(-np.maximum(0, t - start - .7) / rng.uniform(.8, 1.3))
        wires += pan((np.sin(2 * np.pi * hz * t + .7 * np.sin(2 * np.pi * slow * t)) + .3 * np.sin(2 * np.pi * hz * 2.003 * t)) * e, side) * 180 / hz
    return 1.1 * unit(np.stack([push] * 2, 1)) + .4 * unit(np.stack([knee] * 2, 1)) + .34 * unit(air) + .16 * unit(wires)


def quake(rng):
    t = time(4.4)
    rise, end = np.clip(t / .16, 0, 1) ** 1.5, np.clip((3.9 - t) / 1.6, 0, 1) ** 1.4
    rock = .55 + .45 * np.clip(.5 * np.sin(2 * np.pi * 2.3 * t) + .42 * np.sin(2 * np.pi * 3.7 * t + 1.1) + .3 * np.sin(2 * np.pi * 5.9 * t + 2.4), -1, 1)
    shape = (rise * end * rock)[:, None]
    under = np.stack([low(rng.standard_normal(len(t)), 80, 4)] * 2, 1) + .35 * wide(rng, t, 20, 80)
    grinds = wide(rng, t, 80, 420)
    grit = wide(rng, t, 1400, 6000) * (rng.random(len(t)) < .012)[:, None]
    grit = np.stack([band(grit[:, e], 900, 7000) for e in range(2)], 1)

    def knocks(count, first, last, modes, loud):
        out = np.zeros((len(t), 2))
        for s in np.sort(rng.uniform(first, last, count)):
            e, tune = np.maximum(0, t - s), rng.uniform(.93, 1.08)
            one = sum(a * np.sin(2 * np.pi * f * tune * e) * np.exp(-e / die) for f, a, die in modes) * (t >= s)
            out += pan(one, rng.uniform(-.95, .95)) * rng.uniform(.3, 1) * loud * np.interp(s, t[::480], (rise * end * rock)[::480])
        return out
    panes = knocks(75, .12, 3.3, ((2350, .5, .010), (3920, .5, .007), (5610, .3, .005), (1180, .3, .012)), 1)
    tubes = knocks(17, .2, 3.2, ((486, .5, .16), (1340, .6, .11), (2627, .5, .07), (4343, .3, .04)), 1)
    return 1.2 * unit(under * shape) + .5 * unit(grinds * shape) + .22 * unit(grit * shape) + .3 * unit(panes) + .3 * unit(tubes)


MAKE = {"bang": bang, "struck": struck, "quake": quake}
LOUD = {"bang": .24, "struck": .06, "quake": .13}      # over the loudest 100 ms, above 150 Hz


def loudness(x):
    x = sosfiltfilt(butter(2, 150, "high", fs=RATE, output="sos"), x, axis=0)
    n = int(.1 * RATE)
    return max(np.sqrt(np.convolve(x[:, e] ** 2, np.ones(n) / n, "same").max()) for e in range(2))


def finish(x, loud):
    x = sosfiltfilt(butter(2, 18, "high", fs=RATE, output="sos"), x, axis=0)
    x = x * loud / loudness(x)
    x = np.tanh(x / .82) * .82
    fade = int(.25 * RATE)
    x[-fade:] *= (np.linspace(1, 0, fade) ** 2)[:, None]
    x[:32] *= np.linspace(0, 1, 32)[:, None]
    return x


def check():
    wrong = []
    for name in MAKE:
        x, rate = sf.read(OUT / (name + ".ogg"))
        power, hz = np.abs(np.fft.rfft(x[:, 0])) ** 2, np.fft.rfftfreq(len(x), 1 / rate)
        loud = loudness(x)
        print("%-7s peak %.2f  loud %.3f  centre %5.0f Hz  %.2f s" % (name, np.abs(x).max(), loud, (power * hz).sum() / power.sum(), len(x) / rate))
        if np.abs(x).max() > .97 or x.shape[1] != 2 or rate != RATE or not .6 < loud / LOUD[name] < 1.5 or np.abs(x[-200:]).max() > .01:
            wrong.append(name)
    if wrong:
        raise SystemExit("CHECK: " + ", ".join(wrong))


def main():
    if "--check" not in sys.argv:
        OUT.mkdir(parents=True, exist_ok=True)
        for n, name in enumerate(MAKE):
            sf.write(OUT / (name + ".ogg"), finish(MAKE[name](np.random.default_rng(1700 + n)), LOUD[name]), RATE, format="OGG", subtype="VORBIS")
        # Only this file's own keys are added, so the rest of each file stays as it is.
        for path, keys in ((ASSETS / "sounds.json", {"sun." + n: {"subtitle": "subtitles.heroesevolved.sun." + n, "sounds": [{"name": "heroesevolved:sun/" + n}]} for n in MAKE}),
                (ASSETS / "lang/en_us.json", {"subtitles.heroesevolved.sun." + n: s for n, s in SUBTITLES.items()})):
            text = path.read_text(encoding="utf-8")
            have = json.loads(text)
            new = {k: v for k, v in keys.items() if k not in have}
            if new:
                body = json.dumps(new, indent=2, ensure_ascii=False)[1:-2]
                path.write_text(text.rstrip()[:-1].rstrip() + "," + body + "\n}\n", encoding="utf-8", newline="\n")
    check()


if __name__ == "__main__":
    main()
