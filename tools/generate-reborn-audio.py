"""Volume Two, Chapter One's small sounds: a sliver of steel in a dish, Guynorman's radio opening, the bell over Peter's door (December 2026).

Built from what each really is:

* **The dish**: a splinter of sword steel, a gram or two, dropped a hand's height into an enamel dish. It is tiny, so its own
  ring is high (5 to 9 kHz) and gone in a tenth of a second; the dish answers lower and longer. It lands four times, each
  bounce sooner and softer than the last (a bounce keeps about 0.55 of the speed), and then turns over once and lies still.
* **The radio** opening: the click of the relay, a burst of static through a speaker the size of a coin (300 Hz to 3.4 kHz)
  that the squelch shuts again, and the tail it leaves.
* **The shop bell**: a brass bell the size of a plum on a curl of spring steel. The door knocks it, and it goes on by itself:
  five strokes, slower and softer, each a little out of time, with a bell's own uneven overtones.

* **The rope**: hemp as thick as a wrist, up by its wheel. It creaks as the load leans on it, faster and higher, a strand or two
  tick, and it goes: a crack like a plank, the wheel's iron jumping in its hook, and the loose end whipping past.
* **The iron**: a ton and a half of girders into a paved street. The ground first (45 to 90 Hz, felt more than heard) with the
  paving breaking on top of it, then the girders themselves: each beam rings as a long free bar does, its overtones at 1, 2.76,
  5.40 and 8.93 times its lowest, seven of them a few hundredths of a second apart, and what is loose rolls and settles after.
* **The beep** of the tracker: a disc of brass as wide as a coin, pushed by a circuit: 1,960 Hz and the odd overtones a square
  push leaves, a tenth of a second, the case ringing after it.
* **Something stirs** under the skin: no note begins or ends. Five partials of one low chord swell and pass, each a little out
  with its neighbour so that they beat, and air with them. (Played higher for Aurora and lower for Sunborn.)
* **The hum**, 2.9 seconds: a low string of a tone and a thin high one, wrong together, that climb and fall toward each other.
  Their beating slows as they close, and they are one note on the tick it goes off.
* **The door**: half a ton of plate, as thick as a hand, run home into an iron frame. The frame first (52 and 81 Hz, the whole
  balcony under it), the plate ringing for a second and a half as a thick flat one does (short, low and out of tune with itself),
  grit shaken out of the rail; then behind it the wheel going round, six dogs home one after another, each a little sooner.
* **The beam**: that note let go. A crack and the wall with it (boards, plaster, stone), then 2.2 seconds of one steady roaring
  chord with the air tearing along it, and when it thins, what is left of the wall still coming down.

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
SUBTITLES = {"dish": "Something small rings in a dish", "radio": "A radio crackles", "shop_bell": "A shop bell rings", "rope": "A rope snaps",
             "iron": "Girders crash into the street", "beep": "A tracker beeps", "stir": "Something stirs", "hum": "Two powers hum",
             "beam": "Light tears through a wall", "door": "An iron door shuts"}
VARIANTS = {"dish": 1, "radio": 3, "shop_bell": 2, "rope": 1, "iron": 1, "beep": 1, "stir": 1, "hum": 1, "beam": 1, "door": 1}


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


def rope(rng):
    t = time(1.25)
    snap = .42
    # The creak: fibre slipping on fibre, a run of little ticks that come faster as it goes.
    creak, at = np.zeros(len(t)), .02
    while at < snap - .01:
        k = at / snap
        creak += (.25 + .75 * k) * struck(t, at, [(420 + 380 * k, .6, .010), (1130 + 700 * k, .5, .006), (2300, .25, .003)])
        at += (.030 - .021 * k) * rng.uniform(.8, 1.25)
    strands = sum(l * tick(rng, t, s, .004, 900, 6000) for s, l in ((.21, .5), (.33, .8)))
    crack = tick(rng, t, snap, .007, 700, 9000) + .9 * tick(rng, t, snap + .004, .028, 250, 2400)
    wheel = struck(t, snap + .02, [(612, .5, .13), (1487, .4, .10), (2904, .3, .06), (4410, .18, .04)]) + .5 * struck(t, snap + .16, [(612, .4, .10), (1487, .4, .07), (2904, .3, .04)])
    # The loose end going by: air, its pitch up and down again as it passes.
    whip = np.zeros(len(t))
    d = (t - snap - .05) / .32
    on = (d > 0) & (d < 1)
    for low, high, mid in ((500, 1400, .25), (1200, 3200, .5), (500, 1400, .8)):
        whip += band(rng.standard_normal(len(t)), low, high) * np.exp(-((d - mid) / .16) ** 2) * on
    n = lambda x: x / np.abs(x).max()
    return .35 * n(creak) + .3 * n(strands) + 1.1 * n(crack) + .45 * n(wheel) + .4 * n(whip)


def iron(rng):
    t = time(4.2)
    n = lambda x: x / np.abs(x).max()
    hit = .015
    # The ground under it, and the paving.
    d = np.maximum(0, t - hit)
    ground = np.sin(2 * np.pi * (48 * d + 40 * .05 * (1 - np.exp(-d / .05)))) * np.exp(-d / .26) * (t >= hit)
    paving = sum(rng.uniform(.4, 1) * tick(rng, t, hit + s, rng.uniform(.012, .05), 180, 3800) for s in np.sort(rng.exponential(.05, 22)))
    # The beams: free bars, no two alike, one after another.
    beams = np.zeros(len(t))
    for i in range(7):
        at, low = hit + .004 + .021 * i * rng.uniform(.6, 1.4), rng.uniform(88, 172)
        beams += rng.uniform(.6, 1) * struck(t, at, [(low * r * rng.uniform(.995, 1.005), a, s) for r, a, s in
                                                     ((1, .5, .9), (2.76, .8, .75), (5.40, .75, .5), (8.93, .55, .32), (13.34, .35, .2), (18.64, .2, .12))])
        beams += .35 * tick(rng, t, at, .006, 1200, 8000)
    # One of them comes down a second time, then rolls against the rest and is still.
    late = np.zeros(len(t))
    for at, loud in ((.46, .75), (.63, .4), (1.02, .34), (1.13, .24), (1.21, .17), (1.27, .12), (1.31, .08)):
        low = rng.uniform(120, 190)
        late += loud * struck(t, at, [(low, .4, .4), (low * 2.76, .8, .35), (low * 5.4, .7, .22), (low * 8.93, .4, .12)]) + loud * .4 * tick(rng, t, at, .008, 500, 6000)
    # Grit, running off it all.
    grit = np.zeros(len(t))
    for at in hit + .15 + rng.exponential(.6, 70):
        if at < 3.6:
            grit += rng.uniform(.2, 1) * np.exp(-at / 1.1) * tick(rng, t, at, rng.uniform(.002, .008), 1500, 9000)
    dust = band(rng.standard_normal(len(t)), 150, 1100) * np.clip(d / .05, 0, 1) * np.exp(-d / .6)
    return .75 * n(ground) + .75 * n(paving) + .95 * n(beams) + .7 * n(late) + .16 * n(grit) + .22 * n(dust)


def beep(rng):
    t = time(.34)
    gate = np.clip((t - .008) / .003, 0, 1) * np.clip((.105 - t) / .006, 0, 1)
    disc = sum(a * np.sin(2 * np.pi * 1960 * k * t) for k, a in ((1, 1), (3, .28), (5, .10)))
    case = struck(t, .008, [(3120, .16, .03), (4870, .1, .02)]) + struck(t, .102, [(1960, .3, .035), (3120, .14, .04)])
    return disc * gate + case


def stir(rng):
    t = time(3.0)
    n = lambda x: x / np.abs(x).max()
    out = np.zeros(len(t))
    for i, (hz, a) in enumerate(((196, .7), (293.7, .8), (440, .6), (587.3, .45), (880, .3))):
        mid = .75 + .32 * i
        swell = np.exp(-((t - mid) / (.62 + .05 * i)) ** 2)
        for off in (-.8, .9):
            out += a * swell * np.sin(2 * np.pi * (hz + off * (1 + .4 * i)) * t + rng.uniform(0, 6.28) + .5 * np.sin(2 * np.pi * 4.6 * t + i))
    air = band(rng.standard_normal(len(t)), 1800, 6500) * np.exp(-((t - 1.3) / .7) ** 2)
    return (n(out) + .16 * n(air)) * np.clip(t / .15, 0, 1) * np.clip((3.0 - t) / .5, 0, 1)


def hum(rng):
    t = time(2.9)
    k = t / t[-1]
    n = lambda x: x / np.abs(x).max()
    # They end on one note: the low one's fourth harmonic is where the high one comes down to.
    low, high = 73.4 * 2 ** (1.0 * k ** 1.6), 1046.5 * (587.3 / 1046.5) ** (k ** 1.3)
    a, b = 2 * np.pi * np.cumsum(low) / RATE, 2 * np.pi * np.cumsum(high) / RATE
    string = sum(np.sin(h * a + .3 * h) / h ** (1.5 - .6 * k) for h in range(1, 9))
    glass = np.sin(b) + .35 * np.sin(2.01 * b) + .5 * np.sin(b * (1 + .012 * (1 - k)))
    shiver = 1 + .35 * k * np.sin(2 * np.pi * (6 + 16 * k) * t)
    air = band(rng.standard_normal(len(t)), 500, 3200) * k ** 2.5
    return (n(string) + .42 * n(glass) + .3 * n(air)) * shiver * (.08 + .92 * k ** 1.7) * np.clip((t[-1] - t) / .03, 0, 1)


def beam(rng):
    t = time(4.6)
    n = lambda x: x / np.abs(x).max()
    hit, last = .012, 2.15
    d = np.maximum(0, t - hit)
    crack = tick(rng, t, hit, .006, 900, 11000) + .9 * tick(rng, t, hit + .003, .05, 160, 2600)
    thud = np.sin(2 * np.pi * (44 * d + 2.6 * (1 - np.exp(-d / .06)))) * np.exp(-d / .4) * (t >= hit)
    # The wall: boards that split, plaster and stone that go on falling.
    boards = np.zeros(len(t))
    for i in range(16):
        at, low = hit + rng.exponential(.10), rng.uniform(170, 520)
        boards += rng.uniform(.4, 1) * (struck(t, at, [(low, .6, .05), (low * 2.4, .4, .03), (low * 4.1, .25, .018)]) + .7 * tick(rng, t, at, .012, 400, 5200))
    falls = np.zeros(len(t))
    for at in np.sort(np.concatenate([rng.exponential(.55, 46) + .15, rng.uniform(last, 3.7, 9)])):
        if at < 4.2:
            falls += rng.uniform(.15, 1) * np.exp(-at / 1.9) * tick(rng, t, at, rng.uniform(.004, .02), 350, 5200)
    # The light itself: one chord held, everything in it moving.
    env = np.clip(d / .02, 0, 1) * (1 - np.clip((t - last + .55) / .85, 0, 1) ** 1.5)
    chord = np.zeros(len(t))
    for hz, a in ((73.4, 1), (146.8, 1), (220.2, .7), (293.7, .75), (440, .45), (587.3, .5), (880, .25), (1174.6, .22)):
        chord += a * np.sin(2 * np.pi * hz * t + 1.4 * np.sin(2 * np.pi * rng.uniform(5, 9) * t) + rng.uniform(0, 6.28))
    chord = np.tanh(1.6 * n(chord))
    tear = band(rng.standard_normal(len(t)), 260, 5200) * (.8 + .2 * np.sin(2 * np.pi * 13 * t))
    ring = struck(t, last - .2, [(587.3, .5, .55), (880, .35, .4), (1174.6, .25, .3)]) * np.clip((t - last + .2) / .1, 0, 1)
    return .9 * n(crack) + .8 * n(thud) + .5 * n(boards) + .4 * n(falls) + (.62 * chord + .5 * n(tear)) * env + .16 * n(ring)


def door(rng):
    t = time(3.1)
    n = lambda x: x / (np.abs(x).max() + 1e-9)
    hit = .02
    after = np.clip(t - hit, 0, None) * (t >= hit)
    on = (t >= hit).astype(float)
    # The frame, and everything it is bolted to.
    frame = on * (np.sin(2 * np.pi * (52 * after + 9 * (1 - np.exp(-after / .05)))) * np.exp(-after / .34) + .6 * np.sin(2 * np.pi * 81 * after) * np.exp(-after / .2))
    clap = band(rng.standard_normal(len(t)), 180, 2400) * on * np.exp(-after / .028)
    plate = struck(t, hit, [(118, 1, .6), (187, .8, .48), (263, .75, .42), (341, .6, .36), (468, .5, .3), (611, .42, .24), (846, .3, .18), (1183, .22, .12), (1740, .14, .08)])
    # It comes back off its stop once, a hair.
    again = struck(t, hit + .085, [(118, .4, .3), (263, .3, .2), (611, .22, .12), (1183, .14, .07)])
    grit = band(rng.standard_normal(len(t)), 1800, 6500) * on * np.exp(-((after - .16) / .2) ** 2) * (rng.random(len(t)) > .6)
    # The wheel, and the dogs going home behind it.
    turn = band(rng.standard_normal(len(t)), 240, 900) * np.clip((t - .62) / .1, 0, 1) * np.clip((2.35 - t) / .25, 0, 1) * (.6 + .4 * np.sin(2 * np.pi * (5.2 * t + .9 * t * t)))
    dogs, at = np.zeros(len(t)), .78
    for i in range(6):
        k = .8 + .3 * rng.random()
        dogs += k * struck(t, at, [(203 * k, 1, .07), (377, .7, .06), (692 * k, .6, .05), (1430, .35, .03)]) + .5 * k * tick(rng, t, at, .012, 700, 3800)
        at += .29 - .025 * i
    room = .85 * n(frame) + .55 * n(clap) + .62 * n(plate) + .3 * n(again) + .08 * n(grit) + .13 * n(turn) + .34 * n(dogs)
    # Heard in a shaft of a room with a mirror for a lid.
    far = np.zeros(len(t))
    for late, k in ((.061, .3), (.109, .2), (.173, .13), (.251, .08)):
        d = int(late * RATE)
        far[d:] += k * room[:-d]
    return room + band(far, 90, 1700)


MAKE = {"dish": dish, "radio": radio, "shop_bell": shop_bell, "rope": rope, "iron": iron, "beep": beep, "stir": stir, "hum": hum, "beam": beam, "door": door}
LOUD = {"dish": .07, "radio": .06, "shop_bell": .08, "rope": .12, "iron": .2, "beep": .06, "stir": .05, "hum": .12, "beam": .2, "door": .2}      # over the loudest 100 ms, above 150 Hz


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
