"""Hiro's sword: its cut, its two-handed cut, coming out of the sheath and going home (December 2026).

Built from what each really is, on the beats of ``sword/KatanaMotion`` (a tick is 50 ms), so sound and blade agree:

* **A cut** is air shed off a thin edge. Its pitch goes with the blade's speed over its thickness (Strouhal: about 0.2 v / d,
  some 700 Hz to 1.9 kHz for a point at 20 to 50 m/s), so it is narrow noise whose centre and loudness rise and fall together
  with the swing, loudest as the blade crosses the middle (tick 2.2), with a breath of wider air round it. No metal: a blade
  that touches nothing doesn't ring.
* **Karatake** (both hands) is the same, slower, lower and longer, with more air moved under it.
* **Drawing it**: the hand on the grip, then steel along the wood of the mouth, a scrape that climbs as it speeds up, and
  the blade's own thin ring left over once it is free (KatanaMotion.CLEAR).
* **Putting it back**: the flick to the side, the slide down (falling as it slows), and the guard's knock on the horn mouth
  (KatanaMotion.HOME).

    py -3 tools/generate-katana-audio.py           # writes sounds/katana, sounds.json, subtitles
    py -3 tools/generate-katana-audio.py --check   # measures every file, writes nothing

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
OUT = ASSETS / "sounds/katana"
TICK = .05
SUBTITLES = {"draw": "Sword drawn", "sheathe": "Sword sheathed", "cut": "Sword cuts the air", "heavy": "Sword cuts down hard"}
VARIANTS = {"draw": 2, "sheathe": 2, "cut": 4, "heavy": 2}


def time(seconds):
    return np.arange(int(seconds * RATE)) / RATE


def bump(t, peak, rise, fall):
    """Loudness that swells to 1 at ``peak`` and dies away, each side its own width."""
    d = t - peak
    return np.exp(-(d / np.where(d < 0, rise, fall)) ** 2)


def swept(rng, centre, width):
    """Noise in a band that moves: ``centre`` is its pitch in Hz at every sample, ``width`` the band over the centre."""
    n = len(centre)
    out, low, band = np.zeros(n), 0.0, 0.0
    x = rng.standard_normal(n)
    f = 2 * np.sin(np.pi * np.minimum(centre, RATE / 7) / RATE)
    for i in range(n):                       # a state-variable filter: the one kind that can be swept this fast
        low += f[i] * band
        high = x[i] - low - width * band
        band += f[i] * high
        out[i] = band
    return out * np.sqrt(width)


def highpass(x, hz):
    return sosfilt(butter(2, hz, "high", fs=RATE, output="sos"), x)


def lowpass(x, hz):
    return sosfilt(butter(2, hz, "low", fs=RATE, output="sos"), x)


def modes(t, start, list_of):
    """Something struck at ``start``: (Hz, loudness, seconds to die to a third)."""
    d = np.maximum(0, t - start)
    return sum(a * np.sin(2 * np.pi * f * d) * np.exp(-d / s) for f, a, s in list_of) * (t >= start)


def whoosh(rng, t, peak, rise, fall, low, high):
    loud = bump(t, peak, rise, fall)
    edge = swept(rng, low + (high - low) * loud, .34) * loud ** 1.6
    air = lowpass(highpass(rng.standard_normal(len(t)), 260), 900 + high) * loud ** 2.2
    return edge / np.abs(edge).max() + .3 * air / np.abs(air).max()


def cut(rng):
    t = time(.42)
    return whoosh(rng, t, 2.2 * TICK, .036, .062, 520, rng.uniform(1650, 2000))


def heavy(rng):
    t = time(.55)
    body = lowpass(rng.standard_normal(len(t)), 320) * bump(t, 2.5 * TICK, .05, .09)
    return whoosh(rng, t, 2.45 * TICK, .05, .095, 330, rng.uniform(1150, 1320)) + .4 * body / np.abs(body).max()


def scrape(rng, t, start, end, low, high, rough):
    """Steel along wood: grains of bright noise, coming faster and higher with its speed, from low to high."""
    k = np.clip((t - start) / (end - start), 0, 1)
    loud = np.sin(np.pi * np.clip(k, 0, 1)) ** .6 * ((t >= start) & (t <= end))
    grain = .55 + .45 * np.sin(2 * np.pi * np.cumsum(rough * (.5 + k)) / RATE) * lowpass(rng.standard_normal(len(t)), 400) * 6
    out = swept(rng, low + (high - low) * k, .5) * loud * np.clip(grain, 0, 1.6)
    return out / np.abs(out).max()


def draw(rng):
    t = time(1.05)
    grip, clear = 2.75 * TICK, 4.75 * TICK
    touch = modes(t, grip - .012, [(310, .5, .012), (840, .3, .008)]) + .25 * highpass(rng.standard_normal(len(t)), 900) * np.exp(-np.maximum(0, t - grip + .012) / .006) * (t >= grip - .012)
    out = scrape(rng, t, grip, clear + .015, 2100, 5600, 170)
    d = rng.uniform(.985, 1.015)
    ring = modes(t, clear - .02, [(2310 * d, .42, .17), (3870 * d, .55, .21), (5640 * d, .4, .15), (7920 * d, .22, .09), (3883 * d, .3, .2)])
    swing = whoosh(rng, t, 6.1 * TICK, .04, .07, 480, 1500)
    return .5 * touch + .95 * out + .30 * ring + .5 * swing


def sheathe(rng):
    t = time(.8)
    mouth, home = 6 * TICK, 8.5 * TICK
    flick = whoosh(rng, t, 1.6 * TICK, .03, .045, 500, 1450)
    slide = scrape(rng, t, mouth, home, 4300, 1700, 120)
    d = rng.uniform(.97, 1.03)
    knock = modes(t, home, [(410 * d, .8, .022), (930 * d, .6, .016), (1720 * d, .4, .012), (3150 * d, .22, .02)])
    knock += .3 * highpass(rng.standard_normal(len(t)), 1200) * np.exp(-np.maximum(0, t - home) / .004) * (t >= home)
    ring = modes(t, home, [(3870 * d, .5, .06), (5640 * d, .3, .04)])
    return .5 * flick + .5 * slide + 1.0 * knock + .06 * ring


MAKE = {"draw": draw, "sheathe": sheathe, "cut": cut, "heavy": heavy}
LOUD = {"draw": .085, "sheathe": .075, "cut": .11, "heavy": .125}      # over the loudest 100 ms, above 150 Hz


def loudness(x):
    x = sosfiltfilt(butter(2, 150, "high", fs=RATE, output="sos"), x)
    n = int(.1 * RATE)
    return np.sqrt(np.convolve(x * x, np.ones(n) / n, "same").max())


def finish(x, loud):
    x = x * loud / loudness(x)
    x = np.tanh(x / .75) * .75                                         # peaks under .75
    fade = int(.02 * RATE)
    x[-fade:] *= np.linspace(1, 0, fade)
    x[:32] *= np.linspace(0, 1, 32)
    return x


def measure(path):
    x, rate = sf.read(path)
    power = np.abs(np.fft.rfft(x)) ** 2
    hz = np.fft.rfftfreq(len(x), 1 / rate)
    peak_at = np.argmax(np.convolve(x * x, np.ones(480) / 480, "same")) / rate
    return dict(peak=np.abs(x).max(), loud=loudness(x), centre=(power * hz).sum() / power.sum(), at=peak_at, seconds=len(x) / rate, channels=x.ndim, rate=rate)


def check():
    wrong = []
    for name, count in VARIANTS.items():
        for i in range(1, count + 1):
            m = measure(OUT / ("%s_%d.ogg" % (name, i)))
            print("%-10s %d  peak %.2f  loud %.3f  centre %5.0f Hz  loudest at %3.0f ms  %.2f s" % (name, i, m["peak"], m["loud"], m["centre"], m["at"] * 1000, m["seconds"]))
            if m["peak"] > .95 or m["channels"] != 1 or m["rate"] != RATE or not .6 < m["loud"] / LOUD[name] < 1.5:
                wrong.append(name)
            if name in ("cut", "heavy") and not 1.6 * TICK < m["at"] < 3.2 * TICK:
                wrong.append(name + " off its beat")
            if name == "sheathe" and not 8.2 * TICK < m["at"] < 9.2 * TICK:
                wrong.append("the knock off its beat")
    if wrong:
        raise SystemExit("CHECK: " + ", ".join(wrong))


def main():
    if "--check" not in sys.argv:
        OUT.mkdir(parents=True, exist_ok=True)
        for n, (name, count) in enumerate(VARIANTS.items()):
            for i in range(1, count + 1):
                sf.write(OUT / ("%s_%d.ogg" % (name, i)), finish(MAKE[name](np.random.default_rng(700 + 10 * n + i)), LOUD[name]), RATE, format="OGG", subtype="VORBIS")
        # Only this file's own keys are added, so the rest of each file stays as it is.
        for path, keys in ((ASSETS / "sounds.json", {"katana." + n: {"subtitle": "subtitles.heroesevolved.katana." + n, "sounds": [
                {"name": "heroesevolved:katana/%s_%d" % (n, i)} for i in range(1, c + 1)]} for n, c in VARIANTS.items()}),
                (ASSETS / "lang/en_us.json", {"subtitles.heroesevolved.katana." + n: s for n, s in SUBTITLES.items()})):
            text = path.read_text(encoding="utf-8")
            have = json.loads(text)
            new = {k: v for k, v in keys.items() if k not in have}
            if new:
                body = json.dumps(new, indent=2, ensure_ascii=False)[1:-2]
                path.write_text(text.rstrip()[:-1].rstrip() + "," + body + "\n}\n", encoding="utf-8", newline="\n")
    check()


if __name__ == "__main__":
    main()
