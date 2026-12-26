"""Come Down, Love: Guynorman comes for the third mast's light (reborn/KiteGeometry.Comes, client/reborn/KiteFilm; Volume Two, Chapter Two). F sharp, major while
somebody is thought to be there; and D minor. over_there.py is the film after the fight.

    py -3 -I tools/music/come_down_love.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/come_down_love.wav and .mp3. The clock is the film's own, seconds from its first tick.

THE LIGHT is one note, held high up (LIGHT). It is the third of a chord whose other two are there already: that's three. Something plucks at it, and it is pulled a half
step flat, and comes back; the fourth time it doesn't. Then it is wound in, a bar to a pull (1.3 s), and comes down the scale two notes to a pull.

From the other end of it, where she would be, he has Lily's tune (nine_evenings.py) in the major, all of it but the last note. The note before that, the F that wants to
go home, is what he has in his palm. It is a third over D by then: it is in the minor, and has nobody on it. It goes out when the light does.

The man calls twice (CALLS): far off as the hand closes, and near, over the palm.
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
RISES, UP, TUGS, HAND, WINDS, FROM, PALM, LOOKS_UP, OUT, SEES, SLIPS, DOWN, FALLS, FILM_ENDS = .2, 2.2, [4.9, 5.8, 7.1, 7.7], 8.3, 10.7, 15.9, 21.2, 24.1, 24.5, 25.8, 27.7, 27.9, 31.9, 33.6
PULLS, PULL, EIGHTH = 10.8, 1.3, .325
LENGTH = 38.0
FRAMES = int(LENGTH * RATE)


def blank():
    return np.zeros((FRAMES, 2), np.float32)


def at(pull, eighth=0):
    """The second of an eighth of his `pull`th pull; there are eight, and the ninth is his palm."""
    return PULLS + pull * PULL + eighth * EIGHTH


CHORDS = [
    (0, "F#1", ["F#2", "C#3"], [None, "C#4"]), (UP, "F#1", ["F#2", "C#3"], ["Bb3", "C#4"]), (3.5, "Eb1", ["Eb2", "Bb2"], ["F#3", "C#4"]), (TUGS[1], "B1", ["B2", "F#3"], ["F#3", "C#4"]), (TUGS[2], "B1", ["B2", "F#3"], ["F#3", "D4"]),
    (TUGS[3], "D1", ["D2", "A2"], ["F#3", "C#4"]),
    (at(0), "F#1", ["F#2", "C#3"], ["A3", "C#4"]), (at(1), "D1", ["D2", "A2"], ["F#3", "A3"]), (at(2), "A1", ["A2", "E3"], ["A3", "C#4"]), (at(3), "C#1", ["C#2", "G#2"], ["F3", "B3"]),
    (at(4), "F#1", ["F#2", "C#3"], ["Bb3", "C#4"]), (at(5), "Eb1", ["Eb2", "Bb2"], ["Bb3", "C#4"]), (at(5, 2), "B1", ["B2", "F#3"], ["B3", "Eb4"]), (at(6), "G#1", ["G#2", "Eb3"], ["B3", "Eb4"]), (at(6, 2), "C#1", ["C#2", "G#2"], ["B3", "F4"]), (at(7), "C#1", ["C#2", "G#2"], ["C#4", "F4"]),
    (at(8), "D1", [None, "A2"], [None, None]), (22.2, "D1", ["D2", "A2"], [None, "F3"]), (OUT, "D1", ["D2", "A2"], [None, None]),
    (SEES, "D1", ["D2", "A2"], [None, "F3"]), (SLIPS, "D1", ["D2", "Bb2"], ["Eb3", "G3"]), (28.95, "D1", ["D2", "Bb2"], ["E3", "G3"]), (29.95, "D1", ["D2", "B2"], ["F3", "Ab3"]), (30.95, "D1", ["D2", "C3"], ["F#3", "A3"]),
    (FALLS, "D1", ["D2", "Eb2"], [None, None]), (FILM_ENDS + .6, "D1", ["D2", "A2"], [None, None]),
]
SWELL = [(0, .3), (2, .5), (3.4, .46), (4.9, .34), (7.6, .34), (8.4, .5), (10, .4), (10.9, .46), (13.4, .54), (15.6, .66), (16.1, .7), (18.6, .84), (20, .8), (21, .96), (21.3, .3), (22.4, .26), (24.4, .26), (25.7, .2), (26, .34), (27.7, .46),
         (30, .7), (31.7, 1), (32.3, .6), (33.6, .34), (LENGTH, 0)]
# The light: (from, note, to). Where it is plucked at it goes flat, and then it is wound in.
LIGHT = [(UP - .1, "Bb5", TUGS[0]), (TUGS[0], "A5", 5.25), (5.25, "Bb5", TUGS[1]), (TUGS[1], "A5", 6.35), (6.35, "Bb5", TUGS[2]), (TUGS[2], "A5", 7.4), (7.4, "Bb5", TUGS[3]), (TUGS[3], "A5", at(0)),
         (at(0), "A5", at(0, 2.5)), (at(0, 2.5), "G#5", at(1)), (at(1), "F#5", at(1, 2.5)), (at(1, 2.5), "E5", at(2)), (at(2), "C#5", at(2, 2.5)), (at(2, 2.5), "B4", at(3)), (at(3), "B4", at(3, 2.5)), (at(3, 2.5), "G#4", at(4))]
PALMED = (at(6, 2), "F5", OUT)
# Her tune: (from, note, seconds, weight). Twice "There you are", in the minor; and then all of it but the last.
THERE = [(at(0, 2), "C#5", .65, -.04), (at(1), "A4", .9, -.06), (at(2), "C#5", .65, 0), (at(2, 2), "A4", .65, -.02), (at(3), "G#4", 1.1, -.04)]
TUNE = [(at(4), "C#5", 2 * EIGHTH, .06), (at(4, 2), "Bb4", EIGHTH, .02), (at(4, 3), "F#4", EIGHTH, .02), (at(5), "G#4", EIGHTH, .04), (at(5, 1), "Bb4", EIGHTH, .04), (at(5, 2), "B4", 2 * EIGHTH, .07), (at(6), "G#4", EIGHTH, .04), (at(6, 1), "Eb4", EIGHTH, .02), (at(6, 2), "F4", 1.9, .08)]
MINOR = [(24.75, "A4", .6, -.12), (25.35, "F4", 1, -.16)]


def swell(t):
    return float(np.interp(t, [q[0] for q in SWELL], [q[1] for q in SWELL]))


def harmony():
    return [(t, [n for n in [low] + c + v if n]) for t, low, c, v in CHORDS]


def tune():
    return THERE + TUNE + MINOR


def melody():
    return [(t, P.midi(n), s) for t, n, s, _ in tune()]


def beds():
    return desk.held(FRAMES, CHORDS, swell, LENGTH - 3)


def rising():
    """The light going up: [(when, note)], the last of them its own."""
    return [(RISES + (UP - RISES) * k / 7, n) for k, n in enumerate(["F#3", "C#4", "F#4", "G#4", "C#5", "F#5", "G#5", "Bb5"])]


def piano():
    lead, hands = blank(), blank()
    p = P.Piano()
    rng = np.random.default_rng(131)

    def play(out, t, note, ring, v, pan=None):
        p.play(out, max(0, t + human(rng, .004)), note, ring, v + rng.uniform(-.012, .012), pan=pan)

    for t, n, s, w in tune():
        play(lead, t, n, s + .5, .44 + w, .08)
        if at(4) <= t < PALM:
            play(lead, t, P.midi(n) + 12, s + .4, .42 + w, .1)
    for i, (t, n) in enumerate(rising()):
        play(lead, t, n, 1.6, .3 + .02 * i, .1)
    for t, n, v in [(0, "F#2", .36), (0, "C#3", .28), (UP, "F#1", .46), (UP, "F#2", .38), (3.5, "Eb2", .34), (TUGS[3], "D1", .5), (TUGS[3], "D2", .4), (22.2, "D2", .28), (22.2, "A2", .2), (SEES, "D1", .44), (SEES, "D2", .36), (FALLS, "D1", .82), (FALLS, "Eb1", .7), (FALLS, "D2", .74)]:
        play(hands, t, n, 5, v)
    for k in range(8):                                                         # the left hand hauls with him
        c = chord(at(k))
        v = .42 + .02 * k
        play(hands, at(k), c[0], 1.1, v + .06)
        play(hands, at(k), c[0] + 12, 1.1, v)
        if k < 7:
            for e in (1, 2, 3):
                d = chord(at(k, e))
                play(hands, at(k, e), [d[2], d[3], d[2]][e - 1], .5, v - .12)
    return {"piano_lead": lead, "piano_hands": hands}


def chord(t):
    low, c, v = next((q[1], q[2], q[3]) for q in reversed(CHORDS) if q[0] <= t + .01)
    return [P.midi(n) for n in [low] + c + v if n]


def box():
    b, g = P.Struck("kalimba", .1, 132), P.Struck("vibes", .3, 133)
    rng = np.random.default_rng(134)
    out, far = blank(), blank()
    for t, n, s, w in tune():
        b.play(out, t + human(rng, .004), P.midi(n) + 12, .42 + w, 2.2, .2, 4400)
    for i, (t, n) in enumerate(rising()):
        b.play(out, t, P.midi(n) + (12 if P.midi(n) < 70 else 0), .32 + .02 * i, 2, .1, 5000)
        g.play(far, t, n, .2 + .02 * i, 5, -.3, 6000)
    for t, n, v in [(TUGS[0], "A5", .26), (TUGS[1], "A5", .3), (TUGS[2], "A5", .34), (TUGS[3], "A5", .4), (at(6, 2), "F5", .3), (PALM, "F6", .34), (22.7, "F6", .24), (OUT - .3, "F6", .16)]:
        g.play(far, t, n, v, 5, -.2, 6500)
    return {"box": out, "vibes": far}


def light():
    """The light itself: one violin line, with the frozen sound of the same note round it."""
    out = blank()
    s = P.Strings("violins", .3, -.1, 135)
    dyn = [(UP, .4), (3, .46), (4.8, .36), (7, .4), (8.4, .52), (10.6, .4), (13, .54), (15.8, .46)]
    s.line(out, [(a, P.midi(n), b - a) for a, n, b in LIGHT], dyn, attack=.07, overlap=.16, first=.5, last=.4)
    for a, n, b in LIGHT:
        if b - a > .6:
            P.cloud(out, a, b - a, [n], "violins", .36, .12, .2, .4, 3600, seed=int(a * 100))
    a, n, b = PALMED
    s.play(out, PALM - .3, n, b - PALM + .3, [(0, .3), (.6, .62), (2.4, .46), (b - PALM + .3, .34)], attack=.4, release=.12)       # (it goes out: no ringing on)
    P.cloud(out, PALM - .2, b - PALM + .2, [n, P.midi(n) + 12], "violins", .52, .3, .1, .4, 4200, seed=136)
    return {"light": out}


def pulling():
    """What pulls: plucked cellos on everything that plucks at it, and bows that go with his arms, twice as quick from the far end."""
    pluck, bows = blank(), blank()
    z = P.Struck("cellos_pizz", .25, 137)
    c, v = P.Strings("cellos", .25, .2, 138), P.Strings("violas", .3, -.2, 139)
    rng = np.random.default_rng(140)
    for i, t in enumerate(TUGS):
        for n, up in (("A2", 0), ("A3", .015), ("A4", .03)):
            z.play(pluck, t + up, n, .46 + .08 * i, 1.6, .1, 4200)
    for k in range(8):
        q = chord(at(k))
        for n, x in ((q[1], .64), (q[1] + 12, .5)):
            z.play(pluck, at(k), n, x + .02 * k, 1.4, .15, 3800)
        if k == 7:
            break
        n = 8 if k >= 4 else 4
        for j in range(n):
            t = at(k, j * 4 / n)
            d = chord(t)
            x = [d[1], d[2], d[3], d[2], d[4], d[2], d[3], d[2]][j if n == 8 else 2 * j]
            (c if j % 2 == 0 else v).play(bows, t + human(rng, .003), x + (12 if x < 45 else 0), .14 if n == 4 else .1, .3 + .035 * k + (.12 if j == 0 else 0), attack=.02, release=.14)
    for j in range(8):                                                         # the last pull: all of them on one note, towards his hand
        for s, n in ((c, "C#3"), (v, "G#3"), (v, "F4")):
            s.play(bows, at(7, j / 2) + human(rng, .003), n, .1, .5 + .05 * j, attack=.02, release=.12)
    beats = np.arange(SEES + .1, FALLS - .05, PULL / 8)
    for j, t in enumerate(beats):                                              # and nobody has hold of the arm
        d = chord(t)
        up = (t - SEES) / (FALLS - SEES)
        if t < SLIPS and j % 4:
            continue
        (c if j % 2 == 0 else v).play(bows, t + human(rng, .003), [d[1], d[2], d[3], d[2]][j % 4] + 12 * (up > .72), .1, .26 + .6 * up + (.1 if j % 4 == 0 else 0), attack=.02, release=.12)
    return {"pluck": pluck, "motor": bows}


def violins():
    out = blank()
    hi, mid = P.Strings("violins", .4, -.25, 141), P.Strings("violas", .35, 0, 142)
    line = [(t, P.midi(n), s) for t, n, s, _ in TUNE]
    dyn = [(at(4), .7), (at(5, 2), .86), (at(6, 2), .8), (20.4, .84), (PALM - .1, 1)]
    hi.line(out, [(t, n + 12, s) for t, n, s in line], dyn, attack=.12, overlap=.2, first=.2, last=.2)
    mid.line(out, line, [(t, v * .86) for t, v in dyn], attack=.12, overlap=.2, first=.2, last=.2)
    # It comes down again: what goes up meanwhile.
    climb = [(27.8, "D5"), (28.45, "Eb5"), (29.1, "E5"), (29.75, "F5"), (30.4, "F#5"), (31.0, "G5"), (31.45, "Ab5")]
    steps = [(t, P.midi(n), (climb[i + 1][0] if i + 1 < len(climb) else FALLS) - t) for i, (t, n) in enumerate(climb)]
    hi.line(out, steps, [(27.8, .14), (29.1, .34), (30.4, .62), (31.8, 1)], attack=.1, overlap=.14, first=.5, last=.12)
    mid.line(out, [(t, n - 12, s) for t, n, s in steps], [(27.8, .2), (29.1, .38), (30.4, .62), (31.8, 1)], attack=.1, overlap=.14, first=.5, last=.12)
    hi.play(out, 22.2, "D5", 2.6, [(0, .06), (1.2, .26), (2.6, .1)], attack=.9, release=1.2)
    return {"violins": out}


def cellos():
    out = blank()
    c = P.Strings("cellos", .3, .2, 143)
    c.line(out, [(at(4), P.midi("Bb3"), 1.3), (at(5), P.midi("C#4"), .65), (at(5, 2), P.midi("Eb4"), .65), (at(6), P.midi("B3"), .65), (at(6, 2), P.midi("G#3"), .65), (at(7), P.midi("B3"), .65), (at(7, 2), P.midi("C#4"), .62)],
           [(at(4), .66), (at(6), .74), (PALM - .1, .96)], attack=.12, overlap=.2, first=.3, last=.2)
    c.line(out, [(22.2, P.midi("A3"), 1.2), (23.4, P.midi("G3"), 1.1), (OUT, P.midi("F3"), 1.2)], [(22.2, .16), (23.4, .36), (25.6, .1)], attack=.3, overlap=.3, first=.8, last=1)
    for t, a, b in [(DOWN + .1, "Bb2", "Eb2"), (28.95, "B2", "E2"), (29.95, "C3", "F2"), (30.95, "Eb3", "A2")]:      # it comes down again
        for n, s, d in ((a, .32, 0), (b, .62, .32)):
            v = .5 + .4 * (t - 28) / 3
            c.play(out, t + d, n, s, v, attack=.06, release=.3)
            c.play(out, t + d, P.midi(n) + 12, s, v * .8, attack=.06, release=.3)
    return {"cello_song": out}


def horns():
    out = blank()
    h = P.Strings("horns", .25, -.15, 144)
    for a, b, notes, v, w, attack, release in [(UP, 4.7, ["F#3", "C#4"], .42, .2, .3, 1), (TUGS[3], at(0) - .2, ["D3", "A3"], .3, .5, .7, .8), (at(4), at(5), ["F#3", "C#4"], .56, .5, .2, .3), (at(5), at(6), ["Eb3", "Bb3"], .56, .6, .2, .3), (at(6), PALM - .1, ["C#3", "G#3"], .56, .9, .2, .2),
                                               (SLIPS, 29.9, ["D3", "Eb3"], .16, .5, .8, .3), (29.95, FALLS - .05, ["D3", "Ab3"], .5, .96, .2, .15), (FALLS, FILM_ENDS, ["D2", "Eb2"], .95, .2, .03, 1.6)]:
        for n in notes:
            h.play(out, a - .02, n, b - a + .1, [(0, v), (b - a, w)], attack=attack, release=release)
    return {"horns": out}


AIR = [(0, 5, ["F#4", "C#5"], .44, 1, 1.4), (4.6, TUGS[3] + .3, ["F#4", "C#5"], .4, 1, .9), (TUGS[3], at(0) + .3, ["F#4", "A4"], .48, .8, 1), (at(2), at(4), ["B4", "C#4"], .36, 1, .5), (at(4) - .1, PALM, ["C#5", "F#4"], .5, .4, .2), (22, 25.8, ["D5", "A4"], .4, 1.2, 1.2),
       (SLIPS, FALLS, ["D5", "Ab4"], .5, 2.6, .1), (FALLS + .2, 36, ["D4", "A4"], .24, 1, 2)]
CROWD = [(UP - .2, 5, ["F#3", "C#4", "Bb3"], "ah", .46, .5, 1.4), (TUGS[3], at(0), ["F#3", "A3", "D4"], "uh", .5, .7, 1), (at(4), at(5), ["F#3", "C#4", "Bb3"], "ah", .6, .3, .4), (at(5), at(6), ["F#3", "B3", "Eb4"], "ah", .62, .3, .4), (at(6), PALM - .1, ["G#3", "C#4", "F4"], "ah", .68, .3, .15), (SLIPS + .6, FALLS, ["D3", "Ab3", "Eb4"], "ah", .6, 2.8, .1)]
CALLS = [(HAND + .25, [("A4", .3), ("B4", 1.3), ("A4", .95)], .5, "far"), (22.45, [("A4", .32), ("Bb4", 1.35), ("A4", 1.1)], .7, "near")]


def air():
    out = blank()
    for i, (a, b, notes, level, up, down) in enumerate(AIR):
        P.cloud(out, max(0, a - .3), b - a + .3, notes, "violins", level, up, down, .6, 2300, seed=1310 + i)
        P.cloud(out, max(0, a - .3), b - a + .3, [P.midi(n) - 12 for n in notes[:2]], "cellos", level, up, down, .6, 1200, seed=1330 + i)
    return {"air": out}


def crowd():
    out = blank()
    for i, (a, b, notes, vowel, level, up, down) in enumerate(CROWD):
        P.cloud(out, a, b - a, notes, "choir:" + vowel, level, up, down, .35, 2800, seed=1350 + i, side=.75)
    return {"voices": out}


def singer():
    import voice
    parts = voice.sing(CALLS, FRAMES, harmony=harmony(), seed=1316)
    return {name: parts[name] for name in ("voice", "voice_low", "voice_far", "answer")}


def drums():
    import kit
    out, metal = blank(), blank()
    bass, skin = kit.hits("bass_drum"), kit.hits("frame_drum_muted")
    for t, v in [(UP, .42), (TUGS[3], .6), (FALLS, 1)] + [(at(k), .64 + .03 * k) for k in range(8)] + [(SEES, .4), (26.45, .36), (27.1, .4), (SLIPS + .05, .56), (28.95, .62), (29.95, .7), (30.95, .8)]:
        P.put(out, t, P.lowpass(P.seated(bass.render(v), .15), 300, 2) * P.db(-22 * (1 - v)))
    for k in range(4, 8):
        for e in (1, 2, 3):
            skin.play(out, at(k, e), .36 + .03 * k, .2)
    x, rate = kit.orchestra.read(os.path.join(kit.VCSL, "Idiophones", "Struck Idiophones", "Suspended Cymbal 1", "susCymb1_cresc_4s.wav"))
    x = P.lowpass(P.seated(P.pitched(x, rate / RATE), .3), 4500, 1)
    x = x * P.db(P.REF - P.loudness(x))
    top = int(np.argmax(np.convolve(np.abs(x).max(axis=1), np.ones(2000) / 2000, "same"))) / RATE
    P.put(metal, at(4) - top, x, .15, P.db(-9))
    P.put(metal, FALLS - top, x, -.15, P.db(-5))
    return {"drums": out, "cymbal": metal}


PLAYED = {"piano": piano, "singer": singer, "beds": beds, "light": light, "pulling": pulling, "violins": violins, "cellos": cellos, "horns": horns, "box": box, "air": air, "crowd": crowd, "drums": drums}
# bus: (loudness of its loudest ten seconds in LUFS, low cut, high shelf corner and dB, hall, far, width)
DESK = {
    "piano_lead": (-24.5, 80, (4000, .5), .34, .16, 1.0), "piano_hands": (-25, 30, (2500, -2), .28, .08, 1.2), "bed": (-25, 55, (2800, -1), .40, .12, 1.15), "light": (-27, 250, (4500, 0), .50, .35, 1.0),
    "basses": (-25, 28, (900, -5), .14, .0, .9), "cello_song": (-25, 60, (3000, -1), .42, .12, 1.0), "motor": (-27, 70, (3000, 1), .24, .05, 1.1), "pluck": (-26, 60, (3500, 0), .28, .08, 1.1),
    "voice": (-23, 130, None, .62, .36, 1.0), "voice_far": (-29, 150, None, .70, .9, 1.0), "answer": (-32, 150, None, .5, .3, 1.0), "violins": (-23, 150, (3200, -1.5), .48, .22, 1.1),
    "horns": (-26, 80, (2200, -1), .55, .22, 1.1), "box": (-28.5, 250, (3500, 0), .32, .22, 1.2), "vibes": (-33, 250, (4000, 0), .35, .8, 1.2),
    "air": (-29, 140, (2500, 0), .25, .30, 1.2), "voices": (-28, 130, (3000, 0), .40, .45, 1.25), "sub": (-27, 24, None, 0, 0, 0),
    "drums": (-26.5, 26, (1800, -1), .30, .16, .9), "cymbal": (-35, 300, (6000, 0), .35, .15, 1.0),
}
GIVE_WAY = {"violins": 4, "cello_song": 3, "voices": 4, "horns": 3, "piano_lead": 2, "bed": 1.5, "piano_hands": 1, "light": 2}
SCORE = desk.Score("come_down_love", LENGTH, PLAYED, DESK, [(LENGTH - .3, LENGTH, .25)], GIVE_WAY)
# The finished mix, evened out: (second, dB).
LEVEL = [(0, 1.5), (8, 0), (12, .5), (15.8, 0), (16.2, -.5), (21, -.5), (22, -1), (25, -.5), (26.2, 2.5), (29.6, 2.5), (31.4, 0), (LENGTH, 0)]


def level(x):
    return x * P.db(np.interp(np.arange(len(x)) / RATE, [q[0] for q in LEVEL], [q[1] for q in LEVEL]))[:, None]


if __name__ == "__main__":
    SCORE.main(level)
