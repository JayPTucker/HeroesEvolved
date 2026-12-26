"""The sigh of the one who has tried it 2,473 times (December 2026; endgame/TriesGeometry.SIGHS).

A breath is noise from a narrowing: in, it is made at the nose, thin and high; out, in the throat, and the mouth it goes
through is an open "ah", so what is heard is wide noise through that vowel's own resonances, falling a little as the chest runs
down. Nothing in it is voiced, so it is anybody's. On the beats of ``endgame/TriesMotion``: the chest is full 9 ticks in, held until 14,
and empty at 29 (a tick is 50 ms).

    py -3 tools/generate-sigh-audio.py           # writes sounds/story/sigh.ogg, sounds.json, its subtitle
    py -3 tools/generate-sigh-audio.py --check   # measures it, writes nothing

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
TICK = .05
ASSETS = ROOT / "src/main/resources/assets/heroesevolved"
OUT = ASSETS / "sounds/story/sigh.ogg"
FULL, GOES, EMPTY = 9 * TICK, 14 * TICK, 29 * TICK
LOUD = .1                                                              # over the loudest 100 ms


def band(x, low, high, order=2):
    return sosfilt(butter(order, (low, high), "band", fs=RATE, output="sos"), x)


def resonance(x, centre, width):
    """Noise through one resonance whose centre moves (a state-variable filter, as in generate-katana-audio.py)."""
    out, low, on = np.zeros(len(x)), 0.0, 0.0
    f, q = 2 * np.sin(np.pi * centre / RATE), width / centre
    for i in range(len(x)):
        low += f[i] * on
        on += f[i] * (x[i] - low - q[i] * on)
        out[i] = on
    return out * np.sqrt(q)


def sigh(rng):
    t = np.arange(int(1.75 * RATE)) / RATE
    noise = rng.standard_normal(len(t))
    # In: quick, through the nose, a little louder as it fills.
    k = np.clip(t / FULL, 0, 1)
    breath_in = band(rng.standard_normal(len(t)), 1300, 5200) + .5 * band(rng.standard_normal(len(t)), 500, 1100)
    breath_in *= np.sin(np.pi * k ** 1.5) ** 1.3 * (t < FULL)
    # Out: let go all at once, and then less and less of it.
    d = np.clip((t - GOES) / (EMPTY - GOES), 0, 1.25)
    loud = np.clip(d / .13, 0, 1) ** 1.5 * np.exp(-2.4 * np.maximum(0, d - .13)) * (1 - np.clip((d - .85) / .38, 0, 1)) ** 1.5
    flutter = 1 + .16 * sosfiltfilt(butter(2, 11, "low", fs=RATE, output="sos"), rng.standard_normal(len(t))) * 40
    falls = 1 - .13 * np.clip(d, 0, 1)
    out = sum(a * resonance(noise, np.full(len(t), hz) * falls, np.full(len(t), wide)) for hz, wide, a in ((640, 190, 1), (1120, 230, .8), (2450, 420, .42), (3500, 700, .22)))
    out += .1 * band(noise, 3800, 9000)
    out *= loud * np.clip(flutter, .6, 1.4)
    x = .34 * breath_in / np.abs(breath_in).max() + out / np.abs(out).max()
    return sosfilt(butter(2, 170, "high", fs=RATE, output="sos"), x)


def loudness(x):
    n = int(.1 * RATE)
    return np.sqrt(np.convolve(x * x, np.ones(n) / n, "same").max())


def finish(x):
    x = np.tanh(x * LOUD / loudness(x) / .75) * .75
    fade = int(.04 * RATE)
    x[-fade:] *= np.linspace(1, 0, fade)
    x[:64] *= np.linspace(0, 1, 64)
    return x


def check():
    x, rate = sf.read(OUT)
    at = lambda a, b: np.sqrt(np.mean(x[int(a * rate):int(b * rate)] ** 2))
    quiet, falls = at(FULL + .06, GOES - .03), [at(GOES + .1 + .3 * i, GOES + .4 + .3 * i) for i in range(3)]
    print("sigh  peak %.2f  loud %.3f  in %.3f  held %.4f  out %s  %.2f s" % (np.abs(x).max(), loudness(x), at(.1, FULL), quiet, " ".join("%.3f" % f for f in falls), len(x) / rate))
    if x.ndim != 1 or rate != RATE or np.abs(x).max() > .95 or not .6 < loudness(x) / LOUD < 1.5 or quiet > .1 * falls[0] or sorted(falls, reverse=True) != falls:
        raise SystemExit("CHECK: the sigh")


def main():
    if "--check" not in sys.argv:
        OUT.parent.mkdir(parents=True, exist_ok=True)
        sf.write(OUT, finish(sigh(np.random.default_rng(2473))), RATE, format="OGG", subtype="VORBIS")
        # Only its own keys are added, so the rest of each file stays as it is.
        for path, key, value in ((ASSETS / "sounds.json", "story.sigh", {"subtitle": "subtitles.heroesevolved.story.sigh", "sounds": [{"name": "heroesevolved:story/sigh"}]}),
                                 (ASSETS / "lang/en_us.json", "subtitles.heroesevolved.story.sigh", "Somebody sighs")):
            text = path.read_text(encoding="utf-8")
            if key not in json.loads(text):
                body = json.dumps({key: value}, indent=2, ensure_ascii=False)[1:-2]
                path.write_text(text.rstrip()[:-1].rstrip() + "," + body + "\n}\n", encoding="utf-8", newline="\n")
    check()


if __name__ == "__main__":
    main()
