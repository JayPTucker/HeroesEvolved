"""Redshift's own sounds: air, a note that drops as it goes by, and one deep thump when the light gets home.

    PYTHONPATH=<audio-tools> py -3 tools/generate-redshift-audio.py [--check]

Synthesized from nothing: no recordings, nothing from the reference library. It uses the same three materials as the
power's cues (passing, rush and home in generate-power-audio.py), so everything Redshift does sounds like one thing.
Writes 48 kHz mono Ogg Vorbis into assets/heroesevolved/sounds/redshift/, and its keys in sounds.json and en_us.json.
RedshiftSounds says what each one means.
"""
import importlib.util
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location("power_audio", ROOT / "tools/generate-power-audio.py")
A = importlib.util.module_from_spec(spec)
spec.loader.exec_module(A)
np, sf = A.np, A.sf
T, white, pink, sweep, path, env, swell, ramp, tone, phase, burst, thump, lp, hp, bp, reverb, flutter, crackle = (
    A.T, A.white, A.pink, A.sweep, A.path, A.env, A.swell, A.ramp, A.tone, A.phase, A.burst, A.thump, A.lp, A.hp, A.bp, A.reverb, A.flutter, A.crackle)
passing, rush, home = A.passing, A.rush, A.home
ASSETS = A.ASSETS
OUT = ASSETS / "sounds/redshift"


def pass_(k):
    """A body going past, close."""
    t = T(.7)
    return reverb(passing(t, .16, 587 * k, .055, .38) + rush(t, .16, .065, 6000, 380) * 1.3 + thump(t, 105 * k, 52, .06, .16) * .35, .4, .2, 9000)


def swing(k):
    """Round something and off: the note leans in, hangs and is thrown."""
    t = T(.75)
    turn = path(t, [(0, 392 * k), (.2, 523 * k), (.34, 659 * k), (.46, 494 * k), (.75, 262 * k)])
    lean = swell(t, .3, .62)
    return reverb((sweep(white(len(t)), turn, .05) * 2.4 + tone(turn) * .25) * lean + sweep(pink(len(t)), turn * 6, .6) * lean * 1.1 + rush(t, .42, .06, 5200, 400) * .8, .4, .22, 9000)


def stop(k):
    """Dead still. A hole where the sound was, and then the wind gets there."""
    t = T(1.0)
    planted = burst(t, .012, 500, 6000) * .8 + thump(t, 190 * k, 74, .045, 0, .02) * .8
    wind = rush(t, .3, .11, 3400, 240) * np.clip((t - .14) / .06, 0, 1)
    return reverb(planted + wind * 1.4, .5, .24, 7500)


def coming(k):
    """The light has set off down the road: a long note rising toward you out of the distance."""
    t = T(1.5)
    near = ramp(t, 0, 1.25, 2.2) * np.clip((1.45 - t) / .2, 0, 1)
    pitch = path(t, [(0, 147 * k), (1.25, 233 * k), (1.5, 247 * k)])
    beat = .6 + .4 * np.sin(phase(path(t, [(0, 4), (1.3, 15)])))
    return reverb((sweep(white(len(t)), pitch * 2, .05) * 2 + tone(pitch) * .5) * near * beat + sweep(pink(len(t)), pitch * 9, .7) * near ** 1.5 * .9, 1.0, .34, 6500)


def through(k):
    """An image going through somebody: pressed flat, and out of the far side."""
    t = T(.5)
    flat = burst(t, .014, 400, 7000) + thump(t, 230 * k, 80, .06, 0, .02)
    return reverb(flat * .9 + passing(t, .03, 784 * k, .06, .44) * .8 + rush(t, .06, .07, 4200, 300) * .8, .35, .2, 9000)


def home_(k):
    """An image home."""
    t = T(.9)
    return reverb(home(t, .02, 66 * k, .26) * 1.2 + rush(t, .05, .09, 2400, 240) * .5, .5, .26, 6000)


def late(k):
    """A blow that met only light: a hand through a curtain, and the note of it bending."""
    t = T(.6)
    gone = sweep(pink(len(t)), path(t, [(0, 1600), (.12, 5200), (.6, 900)]), .5) * swell(t, .08, .5)
    return reverb(gone * 1.1 + passing(t, .1, 988 * k, .06, .3) * .6, .5, .3, 9000)


def front(k):
    """The front let go: air pushed faster than it can get out of the way."""
    t = T(1.1)
    push = thump(t, 140 * k, 41, .2, .01, .05) * 1.1 + burst(t, .05, 180, 2600, .005) * .8
    return reverb(push + rush(t, .1, .16, 3600, 180) * 1.3 + passing(t, .08, 220 * k, .14, .36) * .7, .9, .32, 6500)


def wake(k):
    """Things dragged along behind: a low long pull with a flutter in it."""
    t = T(1.2)
    pull = swell(t, .35, 1.15)
    pitch = path(t, [(0, 131 * k), (.35, 196 * k), (1.2, 110 * k)])
    return reverb((sweep(pink(len(t)), pitch * 4, .5) * 1.3 + sweep(white(len(t)), pitch, .06) * 2 + tone(pitch) * .3) * pull * flutter(t, 13, .5), .7, .3, 6000)


def slow(k):
    """Light held back: everything sinks an octave and more, and stays down there."""
    t = T(2.4)
    sink = path(t, [(0, 440 * k), (.18, 415 * k), (1.1, 98 * k), (2.4, 82 * k)])
    body = np.clip(t / .05, 0, 1) * np.clip((2.35 - t) / 1.1, 0, 1)
    air = sweep(pink(len(t)), sink * 7, .6)
    beat = 1 - .35 * ramp(t, .5, 1.4) * (.5 + .5 * np.sin(phase(path(t, [(0, 6), (2.4, 2.2)]))))
    return reverb(((sweep(white(len(t)), sink, .04) * 2.2 + tone(sink) * .5 + tone(sink * .5) * .35) * beat + air * .8) * body + home(t, .95, 46 * k, .7) * .8, 1.6, .42, 4200)


def resume(k):
    """Time picking up again: the same way back up, quicker, and let go at the top."""
    t = T(1.2)
    rise = path(t, [(0, 92 * k), (.55, 330 * k), (.72, 440 * k), (1.2, 392 * k)])
    body = ramp(t, 0, .6, 1.4) * np.clip((1.1 - t) / .4, 0, 1)
    return reverb((sweep(white(len(t)), rise, .045) * 2.3 + tone(rise) * .4 + sweep(pink(len(t)), rise * 7, .6) * .8) * body + rush(t, .64, .08, 6500, 700) * .9, .8, .3, 8000)


def ready(k):
    """Full speed, or the Starbow closed: three blown notes closing into one."""
    t = T(1.3)
    out = np.zeros(len(t))
    for start, end, g in ((311, 392, .8), (466, 392, .7), (587, 784, .45)):
        f = path(t, [(0, start * k), (.42, end * k), (1.3, end * k)])
        out += (sweep(white(len(t)), f, .035) * 2 + tone(f) * .35) * g
    return reverb(out * swell(t, .4, 1.25, 1.4), 1.0, .4, 8500)


def past_red(k):
    """The last of the light stretched until nobody can hear it."""
    t = T(2.6)
    f = path(t, [(0, 988 * k), (.5, 587 * k), (1.3, 165 * k), (2.6, 41 * k)])
    long = np.clip(t / .04, 0, 1) * np.clip((2.55 - t) / 1.3, 0, 1) ** 1.2
    three = sum((sweep(white(len(t)), f * r, .04) * 2 + tone(f * r) * .4) * g for r, g in ((1, 1), (1.5, .5), (2.01, .4)))
    return reverb(three * long + rush(t, .12, .12, 7000, 300) * 1.2 + home(t, .1, 52 * k, .6), 1.6, .42, 7000)


def shutter(k):
    """An old camera's: two leaves, opened and shut."""
    t = T(.42)
    leaf = lambda at, f: burst(t, .004, f * k, 6500, at) + thump(t, 420 * k, 210 * k, .012, at, .01, .001, .5) * .6
    cloth = sweep(pink(len(t)), path(t, [(0, 2600), (.42, 1200)]), .5) * swell(t, .06, .2)
    return reverb(leaf(.004, 900) + leaf(.052, 700) * .7 + leaf(.13, 1100) * .9 + cloth * .35, .3, .2, 8000)


def scuff(k):
    """A foot planted on a hard turn."""
    t = T(.4)
    grit = bp(white(len(t)), 700, 4200) * env(t, .006, .07) * flutter(t, 70, .7)
    return reverb(grit * 1.1 + thump(t, 160 * k, 70, .05, 0, .03) * .8 + rush(t, .1, .06, 2600, 500) * .4, .25, .16, 8000)


#          recipe, takes, loudness, subtitle
SOUNDS = {
    "pass": (pass_, 3, .20, "Something goes past"), "swing": (swing, 2, .19, "Air swings round"), "stop": (stop, 2, .19, "Wind catches up"),
    "coming": (coming, 2, .17, "Light comes down the road"), "through": (through, 3, .20, "Light goes through"), "home": (home_, 2, .20, "Light gets home"),
    "late": (late, 3, .16, "A blow meets only light"), "front": (front, 2, .22, "Air is thrown"), "wake": (wake, 2, .18, "Something is dragged"),
    "slow": (slow, 1, .20, "Everything slows"), "resume": (resume, 1, .19, "Time picks up"), "ready": (ready, 1, .15, "Colours close in"),
    "past_red": (past_red, 1, .21, "Light falls behind"), "shutter": (shutter, 2, .17, "Shutter clicks"), "scuff": (scuff, 3, .16, "A foot is planted")}
TAKES = (1.0, .945, 1.06)


def loudness(x):
    x = hp(x, 90)
    n = int(.12 * A.RATE)
    return np.sqrt(np.convolve(x * x, np.ones(n) / n, "same").max())


def finish(x, loud):
    x = hp(x, 28)
    x = x * loud / loudness(x)
    x = np.tanh(x / .8) * .8
    fade = int(.03 * A.RATE)
    x[-fade:] *= np.linspace(1, 0, fade)
    x[:48] *= np.linspace(0, 1, 48)
    return x


def check():
    wrong = []
    for name, (_, takes, loud, _) in SOUNDS.items():
        for i in range(1, takes + 1):
            x, rate = sf.read(str(OUT / f"{name}_{i}.ogg"))
            power = np.abs(np.fft.rfft(x)) ** 2
            hz = np.fft.rfftfreq(len(x), 1 / rate)
            got, peak = loudness(x), np.abs(x).max()
            at = np.argmax(np.convolve(x * x, np.ones(960) / 960, "same")) / rate
            print(f"{name:9s}{i}  peak {peak:.2f}  loud {got:.3f}  centre {(power * hz).sum() / power.sum():5.0f} Hz  loudest at {at * 1000:4.0f} ms  {len(x) / rate:.2f} s")
            if peak > .95 or x.ndim != 1 or rate != A.RATE or not .7 < got / loud < 1.4:
                wrong.append(f"{name}_{i}")
    if wrong:
        raise SystemExit("CHECK: " + ", ".join(wrong))


def main():
    if "--check" not in sys.argv:
        OUT.mkdir(parents=True, exist_ok=True)
        for name, (make, takes, loud, _) in SOUNDS.items():
            for i in range(takes):
                A.rng = np.random.default_rng(A.seed("redshift", name, str(i)))
                A.write_ogg(OUT / f"{name}_{i + 1}.ogg", finish(make(TAKES[i]), loud))
        # Only this file's own keys are written; the rest of each file stays as it is.
        for file, keys in ((ASSETS / "sounds.json", {f"redshift_{n}": {"subtitle": f"subtitles.heroesevolved.redshift_{n}", "sounds": [
                f"heroesevolved:redshift/{n}_{i}" for i in range(1, takes + 1)]} for n, (_, takes, _, _) in SOUNDS.items()}),
                (ASSETS / "lang/en_us.json", {f"subtitles.heroesevolved.redshift_{n}": s for n, (_, _, _, s) in SOUNDS.items()})):
            text = file.read_text(encoding="utf-8")
            have = json.loads(text)
            new = {k: v for k, v in keys.items() if k not in have}
            assert all(have.get(k, v) == v for k, v in keys.items()), f"{file.name} has an old row of these: change it by hand"
            if new:
                file.write_text(text.rstrip()[:-1].rstrip() + "," + json.dumps(new, indent=2, ensure_ascii=False)[1:-2] + "\n}\n", encoding="utf-8", newline="\n")
    check()


if __name__ == "__main__":
    main()
