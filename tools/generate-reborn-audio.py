"""Volume Two, Chapter One's small sounds: a sliver of steel in a dish, Guynorman's radio opening, the bell over Peter's door (December 2026).

Built from what each really is:

* **The dish**: a splinter of sword steel, a gram or two, dropped a hand's height into an enamel dish. It is tiny, so its own
  ring is high (5 to 9 kHz) and gone in a tenth of a second; the dish answers lower and longer. It lands four times, each
  bounce sooner and softer than the last (a bounce keeps about 0.55 of the speed), and then turns over once and lies still.
* **The radio** opening: the click of the relay, a burst of static through a speaker the size of a coin (300 Hz to 3.4 kHz)
  that the squelch shuts again, and the tail it leaves.
* **The shop bell**: a brass bell the size of a plum on a curl of spring steel. The door knocks it, and it goes on by itself:
  five strokes, slower and softer, each a little out of time, with a bell's own uneven overtones.

    py -3 tools/generate-reborn-audio.py           # writes sounds/reborn, sounds.json, subtitles
    py -3 tools/generate-reborn-audio.py --check   # measures every file, writes nothing

48 kHz mono Ogg Vorbis, all synthesized here. Requires numpy, scipy and soundfile in build/audio-tools.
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
OUT = ASSETS / "sounds/reborn"
SUBTITLES = {"dish": "Something small rings in a dish", "radio": "A radio crackles", "shop_bell": "A shop bell rings"}
VARIANTS = {"dish": 1, "radio": 3, "shop_bell": 2}


def time(seconds):
    return np.arange(int(seconds * RATE)) / RATE


def band(x, low, high):
    return sosfilt(butter(2, (low, high), "band", fs=RATE, output="sos"), x)


def struck(t, start, modes):
    """Something struck at ``start``: (Hz, loudness, seconds to die to a third)."""
    d = np.maximum(0, t - start)
    return sum(a * np.sin(2 * np.pi * f * d) * np.exp(-d / s) for f, a, s in modes) * (t >= start)


def tick(rng, t, start, seconds, low, high):
    """The knock of the touch itself."""
    d = np.maximum(0, t - start)
    return band(rng.standard_normal(len(t)), low, high) * np.exp(-d / seconds) * (t >= start)


def dish(rng):
    t = time(1.5)
    out, at, gap, loud = np.zeros(len(t)), .02, .15, 1.0
    for i in range(5):
        d = rng.uniform(.98, 1.02)
        steel = struck(t, at, [(5230 * d, .5, .05), (7410 * d, .45, .035), (9020 * d, .25, .02)])
        bowl = struck(t, at, [(1840, .5, .22), (2790, .38, .17), (4310, .24, .10), (1846, .3, .25)])
        out += loud * (steel + .8 * bowl + .3 * tick(rng, t, at, .002, 2500, 12000))
        at, gap, loud = at + gap, gap * .62, loud * .58
    # It turns over on its edge, and is still.
    return out + .12 * struck(t, at + .10, [(5230, .5, .03), (1840, .5, .12)])


def radio(rng):
    t = time(rng.uniform(.62, .8))
    end = t[-1] - .16
    noise = band(rng.standard_normal(len(t)), 300, 3400)
    # Static isn't even: it breathes, and spits.
    breath = .55 + .45 * np.abs(np.interp(t, np.linspace(0, t[-1], 14), rng.uniform(.1, 1, 14)))
    spit = np.zeros(len(t))
    for at in rng.uniform(.03, end, 16):
        spit += rng.uniform(.4, 1.3) * tick(rng, t, at, rng.uniform(.002, .007), 700, 3300)
    gate = np.clip((t - .018) / .004, 0, 1) * np.clip((end - t) / .012, 0, 1)
    tail = np.exp(-np.maximum(0, t - end) / .03) * (t >= end) * .35
    click = tick(rng, t, .012, .0025, 900, 4200) + .8 * tick(rng, t, end, .003, 700, 3600)
    return (noise / np.abs(noise).max() * breath + .8 * spit / np.abs(spit).max()) * (gate + tail) + .9 * click / np.abs(click).max()


def shop_bell(rng):
    t = time(2.4)
    d = rng.uniform(.99, 1.01)
    out, at, gap, loud = np.zeros(len(t)), .02, .115, 1.0
    for i in range(6):
        w = rng.uniform(.8, 1)
        out += loud * struck(t, at, [(2093 * d, .9, .55), (2101 * d, .35, .6), (4380 * d, .5 * w, .28), (6250 * d, .35 * w, .15), (8760 * d, .2 * w, .07), (1046 * d, .12, .4)])
        out += loud * .25 * tick(rng, t, at, .0018, 3000, 11000)
        at, gap, loud = at + gap * rng.uniform(.85, 1.2), gap * 1.16, loud * .66
    spring = struck(t, .02, [(310, .12, .09), (455, .08, .07)])
    return out + spring


MAKE = {"dish": dish, "radio": radio, "shop_bell": shop_bell}
LOUD = {"dish": .07, "radio": .06, "shop_bell": .08}      # over the loudest 100 ms, above 150 Hz


def loudness(x):
    x = sosfiltfilt(butter(2, 150, "high", fs=RATE, output="sos"), x)
    n = int(.1 * RATE)
    return np.sqrt(np.convolve(x * x, np.ones(n) / n, "same").max())


def finish(x, loud):
    x = x * loud / loudness(x)
    x = np.tanh(x / .75) * .75
    fade = int(.04 * RATE)
    x[-fade:] *= np.linspace(1, 0, fade)
    x[:32] *= np.linspace(0, 1, 32)
    return x


def check():
    wrong = []
    for name, count in VARIANTS.items():
        for i in range(1, count + 1):
            x, rate = sf.read(OUT / ("%s_%d.ogg" % (name, i)))
            power, hz = np.abs(np.fft.rfft(x)) ** 2, np.fft.rfftfreq(len(x), 1 / rate)
            loud = loudness(x)
            print("%-10s %d  peak %.2f  loud %.3f  centre %5.0f Hz  %.2f s" % (name, i, np.abs(x).max(), loud, (power * hz).sum() / power.sum(), len(x) / rate))
            if np.abs(x).max() > .95 or x.ndim != 1 or rate != RATE or not .6 < loud / LOUD[name] < 1.5 or np.abs(x[-200:]).max() > .01:
                wrong.append("%s_%d" % (name, i))
    if wrong:
        raise SystemExit("CHECK: " + ", ".join(wrong))


def main():
    if "--check" not in sys.argv:
        OUT.mkdir(parents=True, exist_ok=True)
        for n, (name, count) in enumerate(VARIANTS.items()):
            for i in range(1, count + 1):
                sf.write(OUT / ("%s_%d.ogg" % (name, i)), finish(MAKE[name](np.random.default_rng(900 + 10 * n + i)), LOUD[name]), RATE, format="OGG", subtype="VORBIS")
        # Only this file's own keys are added, so the rest of each file stays as it is.
        for path, keys in ((ASSETS / "sounds.json", {"reborn." + n: {"subtitle": "subtitles.heroesevolved.reborn." + n, "sounds": [
                {"name": "heroesevolved:reborn/%s_%d" % (n, i)} for i in range(1, c + 1)]} for n, c in VARIANTS.items()}),
                (ASSETS / "lang/en_us.json", {"subtitles.heroesevolved.reborn." + n: s for n, s in SUBTITLES.items()})):
            text = path.read_text(encoding="utf-8")
            have = json.loads(text)
            new = {k: v for k, v in keys.items() if k not in have}
            if new:
                body = json.dumps(new, indent=2, ensure_ascii=False)[1:-2]
                path.write_text(text.rstrip()[:-1].rstrip() + "," + body + "\n}\n", encoding="utf-8", newline="\n")
    check()


if __name__ == "__main__":
    main()
