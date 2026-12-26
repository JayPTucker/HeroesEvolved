"""You're Over There: they have made Guynorman let go, and he sees where the light comes down (reborn/KiteGeometry.Goes, client/reborn/KiteFilm; Volume Two,
Chapter Two). From F sharp major into D. come_down_love.py is the film before the fight.

    py -3 -I tools/music/over_there.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/over_there.wav and .mp3. The clock is the film's own, seconds from its first tick.

The light goes up through his fingers, eight notes of it, and stands: a C sharp, straight up. As it bends away the line bends down with it, a step at a time, and
what was home (F sharp) is still there at the end of it, and is the third of somewhere else. That is all "over there" is: the same note, and another ground under it.

Then he walks, and the music walks with him as it did down his street (six_oclock.py): a beat to a step (.55 s, WALK), three to a bar. Lily's tune (nine_evenings.py) never
got home there. Here it does, as he goes, in the new key. His own feet are the drum. And from high up there are three lines, and they come down on one note.

The man calls once, near (CALLS), and he comes down on that note too.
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
FREE, SKY, LEANS, LEANT, FACE, SAYS, SCARF, OVER, WALKS, FAR, NOONDAY, BLACK, FILM_ENDS = .2, 2.0, 2.6, 5.3, 5.9, 6.3, 8.4, 9.0, 12.3, 22.6, 24.6, 27.0, 27.6
WALK, STEP = 12.6, .55
LENGTH = 34.0
FRAMES = int(LENGTH * RATE)


def blank():
    return np.zeros((FRAMES, 2), np.float32)


def at(step):
    """The second his foot comes down for the `step`th time. The lens is far away at the eighteenth, and Peter knows where it is at the twenty-second."""
    return WALK + step * STEP


CHORDS = [
    (0, "F#1", ["F#2", "C#3"], ["Bb3", "C#4"]), (3.3, "B1", ["B2", "F#3"], ["B3", "D4"]), (4.2, "G1", ["G2", "D3"], ["B3", "F#4"]), (5.2, "D1", ["D2", "A2"], ["F#3", "A3"]),
    (7.2, "G1", ["G2", "D3"], ["F#3", "B3"]), (SCARF, "F#1", ["F#2", "D3"], ["A3", "D4"]), (9.75, "B1", ["B2", "F#3"], ["A3", "D4"]), (11.1, "A1", ["A2", "E3"], ["G3", "C#4"]),
    (at(0), "D1", ["D2", "A2"], ["F#3", "A3"]), (at(3), "B1", ["B2", "F#3"], ["B3", "D4"]), (at(6), "E1", ["E2", "B2"], ["G3", "D4"]), (at(9), "A1", ["A2", "E3"], ["G3", "C#4"]), (at(12), "D1", ["D2", "A2"], ["F#3", "D4"]), (at(15), "G1", ["G2", "D3"], ["B3", "D4"]), (at(17), "A1", ["A2", "E3"], ["A3", "C#4"]),
    (at(18), "D1", ["D2", "A2"], ["A3", "F#4"]), (at(19), "D1", ["D2", "B2"], ["G3", "D4"]), (at(20), "B1", ["B2", "F#3"], ["B3", "D4"]), (at(21), "A1", ["A2", "E3"], ["A3", "C#4"]), (at(22), "Bb1", ["Bb2", "F3"], ["Bb3", "D4"]), (at(25), "G1", ["G2", "D3"], ["Bb3", "D4"]), (BLACK + .3, "D1", ["D2", "A2"], [None, "D4"]), (30, "D1", ["D2", "A2"], [None, None]),
]
SWELL = [(0, .5), (1.8, .72), (2.4, .7), (4.2, .56), (5.9, .44), (8.2, .4), (11, .42), (12.4, .42), (at(6), .44), (at(12), .62), (at(16), .74), (at(17.6), .9), (at(21), .95), (at(22), .84), (26.2, .56), (27.4, .42), (29.4, .3), (LENGTH, 0)]
# Her tune, by his steps: (step, note, steps, weight). It gets home at the twelfth.
HERS = [(0, "A4", 2, .02), (2, "F#4", 1, -.02), (3, "D4", 1, -.02), (4, "E4", 1, 0), (5, "F#4", 1, 0), (6, "G4", 2, .04), (8, "E4", 1, 0), (9, "B3", 1, -.02), (10, "C#4", 2, .02), (12, "D4", 3, .08), (15, "A3", 2.6, .04)]
# As he looks at her scarf: (second, note, seconds, weight).
SCARFS = [(6.4, "F#4", 1.6, -.08), (8.45, "A4", .9, -.02), (9.35, "F#4", .4, -.05), (9.75, "D4", .45, -.05), (10.2, "E4", .45, -.03), (10.65, "F#4", .45, -.02), (11.1, "G4", 1.4, .02)]
# Three of them, and where they come down: (step, note, steps).
THREE = [[(18, "A5", 1), (19, "G5", 1), (20, "F#5", 1), (21, "E5", 1), (22, "D5", 7)], [(18, "F#5", 1), (19, "D5", 2), (21, "E5", 1), (22, "D5", 6)], [(18, "A4", 1), (19, "B4", 2), (21, "C#5", 1), (22, "D5", 6)]]


def swell(t):
    return float(np.interp(t, [q[0] for q in SWELL], [q[1] for q in SWELL]))


def harmony():
    return [(t, [n for n in [low] + c + v if n]) for t, low, c, v in CHORDS]


def tune():
    return SCARFS + [(at(b), n, k * STEP, w) for b, n, k, w in HERS]


def melody():
    return [(t, P.midi(n), s) for t, n, s, _ in tune()] + [(at(b), P.midi(n), k * STEP) for line in THREE for b, n, k in line]


def chord(t):
    low, c, v = next((q[1], q[2], q[3]) for q in reversed(CHORDS) if q[0] <= t + .01)
    return [P.midi(n) for n in [low] + c + v if n]


def beds():
    return desk.held(FRAMES, CHORDS, swell, LENGTH - 3)


# Through his fingers: from the string he had hold of up to where it stands.
RISING = [(FREE + (SKY - FREE) * k / 8, n) for k, n in enumerate(["F#3", "C#4", "F#4", "Bb4", "C#5", "F#5", "G#5", "Bb5", "C#6"])]


def piano():
    lead, hands = blank(), blank()
    p = P.Piano()
    rng = np.random.default_rng(151)

    def play(out, t, note, ring, v, pan=None):
        p.play(out, max(0, t + human(rng, .004)), note, ring, v + rng.uniform(-.012, .012), pan=pan)

    for i, (t, n) in enumerate(RISING):
        play(lead, t, n, 1.8, .42 + .015 * i, .08)
    for t, n, s, w in tune():
        play(lead, t, n, s + .9, .43 + w, .08)
        if t >= at(6) - .1:
            play(lead, t, P.midi(n) + 12, s + .7, .4 + w, .1)
    for b, n, k in THREE[0]:
        play(lead, at(b), n, k * STEP + .4, .5, .1)
    for t, n, v in [(FREE, "F#1", .66), (FREE, "F#2", .56), (SKY, "F#1", .5), (3.3, "B1", .38), (4.2, "G1", .38), (5.2, "D2", .36), (7.2, "G2", .26), (SCARF, "F#2", .28), (9.75, "B1", .3), (11.1, "A1", .32), (at(18), "D1", .62), (at(20), "B1", .54), (at(21), "A1", .56), (at(22), "Bb1", .6), (at(22), "Bb2", .46), (at(25), "G1", .4), (BLACK + .3, "D1", .38), (30, "D5", .24)]:
        play(hands, t, n, 4, v)
    for k in range(0, 18):                                                     # left hand: a low note on the first step of a bar, two on the others
        q = chord(at(k))
        v = .33 + .011 * k
        if k % 3 == 0:
            play(hands, at(k), q[0], 1.6, v)
            play(hands, at(k), q[0] + 12, 1.6, v - .04)
        else:
            play(hands, at(k), q[2] if k % 3 == 1 else q[3], 1.1, v - .08)
    return {"piano_lead": lead, "piano_hands": hands}


def box():
    b, g = P.Struck("kalimba", .1, 152), P.Struck("vibes", .3, 153)
    rng = np.random.default_rng(154)
    out, far = blank(), blank()
    for i, (t, n) in enumerate(RISING):
        b.play(out, t, P.midi(n) + (12 if P.midi(n) < 70 else 0), .4 + .01 * i, 2, .1, 5000)
        g.play(far, t, n, .28, 5, -.3, 6000)
    for t, n, s, w in tune():
        b.play(out, t + human(rng, .004), P.midi(n) + 12, .42 + w, 2.2, .2, 4400)
    for b_, n, v in [(0, "A5", .2), (3, "F#5", .2), (6, "D5", .2), (9, "E5", .2), (12, "F#5", .26), (15, "D5", .24), (18, "A5", .32), (22, "D5", .34), (22, "D6", .26)]:
        g.play(far, at(b_), n, v, 6, -.3, 6000)
    g.play(far, 30, "D6", .2, 6, -.2, 6000)
    return {"box": out, "vibes": far}


def violins():
    out, line_ = blank(), blank()
    hi, mid = P.Strings("violins", .4, -.25, 155), P.Strings("violas", .35, 0, 156)
    # The light: straight up, and then it bends.
    hi.line(line_, [(SKY - .2, P.midi("C#6"), 1.5), (3.3, P.midi("B5"), .9), (4.2, P.midi("A5"), 1), (5.2, P.midi("F#5"), 4.5), (9.75, P.midi("F#5"), 1.35), (11.1, P.midi("E5"), 1.5)], [(1.8, .5), (2.4, .74), (4.2, .62), (5.4, .44), (6.4, .3), (8.2, .22), (11, .26), (12.3, .32)], attack=.2, overlap=.34, first=.35, last=1.2)
    mid.line(line_, [(SKY - .1, P.midi("Bb4"), 1.4), (3.3, P.midi("B4"), .9), (4.2, P.midi("B4"), 1), (5.2, P.midi("A4"), 2), (7.2, P.midi("B4"), 1.2), (8.4, P.midi("A4"), 2.7), (11.1, P.midi("C#5"), 1.5)], [(1.9, .4), (2.6, .56), (5.4, .36), (7.4, .24), (11, .24), (12.3, .34)], attack=.2, overlap=.3, first=.4, last=1.4)
    P.cloud(line_, SKY - .1, 1.5, ["C#6"], "violins", .4, .2, .4, .4, 4200, seed=157)
    line = [(at(b), P.midi(n), k * STEP) for b, n, k, _ in HERS]
    dyn = [(at(0), .3), (at(3), .38), (at(6), .48), (at(10), .56), (at(12), .7), (at(15), .74), (at(17.5), .9)]
    mid.line(out, line, dyn, attack=.18, overlap=.28, first=.9, last=.5)
    hi.line(out, [(t, n + 12, s) for t, n, s in line[5:]], [(at(6), .3), (at(9), .5), (at(12), .72), (at(15), .74), (at(17.5), .9)], attack=.16, overlap=.26, first=.8, last=.5)
    dyn = [(at(18), .9), (at(20), .84), (at(22), .8), (at(24), .56), (BLACK, .4), (28.4, .14)]
    for who, part, x in ((hi, THREE[0], 1), (hi, THREE[1], .8), (mid, THREE[2], .9)):
        who.line(out, [(at(b), P.midi(n), k * STEP) for b, n, k in part], [(t, v * x) for t, v in dyn], attack=.12, overlap=.22, first=.2, last=2)
    return {"violins": out, "light": line_}


def cellos():
    out, motor, pluck = blank(), blank(), blank()
    c, d = P.Strings("cellos", .3, .2, 158), P.Strings("violas", .3, -.2, 159)
    z = P.Struck("cellos_pizz", .25, 160)
    c.line(out, [(at(6), P.midi("B3"), 1.65), (at(9), P.midi("G3"), .55), (at(10), P.midi("A3"), 1.1), (at(12), P.midi("F#3"), 1.1), (at(14), P.midi("A3"), .55), (at(15), P.midi("B3"), 1.1), (at(17), P.midi("C#4"), .55), (at(18), P.midi("D4"), 1.1), (at(20), P.midi("B3"), .55), (at(21), P.midi("C#4"), .55), (at(22), P.midi("D4"), 3)],
           [(at(6), .3), (at(12), .56), (at(17), .74), (at(21), .84), (at(23), .6), (28, .2)], attack=.16, overlap=.26, first=.9, last=1.6)
    for n, v in (("F#2", .7), ("F#3", .56)):                                   # it is out of his hand
        z.play(pluck, FREE, n, v, 2.4, .1, 4200)
    rng = np.random.default_rng(161)
    for k in range(44):                                                        # two bows to a step, from the second bar to where they come down
        t = at(3 + k / 2)
        if t > at(22) + .01:
            break
        q = chord(t)
        up = min(1, k / 32)
        j = k % 6
        x = [q[1], q[2], q[3], q[2], q[4], q[2]][j] + (12 if j == 0 else 0)
        (c if j % 2 == 0 else d).play(motor, t + human(rng, .003), x, .17 - .05 * up, .16 + .46 * up + (.07 if j % 2 == 0 else 0), attack=.022, release=.15)
        if k >= 18:                                                            # and four, from home on
            (d if j % 2 == 0 else c).play(motor, t + STEP / 4 + human(rng, .003), q[2], .1, .1 + .4 * up, attack=.02, release=.12)
    for k in range(0, 18, 3):
        q = chord(at(k))
        z.play(pluck, at(k), q[1], .4 + .012 * k, 1.6, .15, 3500)
    return {"cello_song": out, "motor": motor, "pluck": pluck}


def horns():
    out = blank()
    h = P.Strings("horns", .25, -.15, 162)
    for a, b, notes, v, w, attack, release in [(SKY - .1, 3.3, ["F#3", "C#4"], .5, .44, .4, .5), (3.3, 5.6, ["F#3", "B3"], .44, .2, .4, 1.4), (at(12), at(15), ["D3", "A3"], .36, .44, .5, .4), (at(15), at(17.9), ["D3", "B3"], .46, .7, .3, .3), (at(18), at(20), ["D3", "A3"], .72, .62, .2, .3), (at(20), at(21), ["D3", "B3"], .62, .62, .2, .3),
                                               (at(21), at(22), ["E3", "A3"], .62, .7, .2, .3), (at(22), 27, ["D3", "Bb3"], .7, .24, .2, 1.8)]:
        for n in notes:
            h.play(out, a - .02, n, b - a + .1, [(0, v), (b - a, w)], attack=attack, release=release)
    return {"horns": out}


AIR = [(0, 3.4, ["F#4", "C#5"], .46, .6, 1), (3.1, 5.4, ["F#4", "B4"], .46, .8, 1), (5.1, WALK + .3, ["F#4", "A4"], .5, 1, .8), (at(3), at(12), ["F#4", "D4"], .4, 1.6, 1.4), (at(12) - .3, at(18), ["F#4", "D5"], .46, 1.2, .6), (at(18) - .2, at(20), ["A4", "F#5"], .5, .4, .4), (at(20), at(22), ["B4", "D5"], .46, .4, .3), (at(22) - .1, 31.4, ["D5", "D4"], .5, .4, 3)]
CROWD = [(SKY - .2, 5.4, ["F#3", "B3", "F#4"], "ah", .5, .5, 1.8), (at(12), at(15), ["F#3", "A3", "D4"], "uh", .46, 1, .5), (at(15), at(18), ["G3", "B3", "D4"], "ah", .54, .5, .3), (at(18), at(20), ["F#3", "A3", "D4"], "ah", .68, .3, .4), (at(20), at(22), ["G3", "B3", "E4"], "ah", .62, .3, .3), (at(22), BLACK + .6, ["F3", "Bb3", "D4"], "ah", .6, .3, 2)]
CALLS = [(at(20) - .75, [("D5", .3), ("E5", 1.55), ("D5", 1.7)], .85, "near")]


def air():
    out = blank()
    for i, (a, b, notes, level, up, down) in enumerate(AIR):
        P.cloud(out, max(0, a - .3), b - a + .3, notes, "violins", level, up, down, .6, 2300, seed=1510 + i)
        P.cloud(out, max(0, a - .3), b - a + .3, [P.midi(n) - 12 for n in notes[:2]], "cellos", level, up, down, .6, 1200, seed=1530 + i)
    return {"air": out}


def crowd():
    out = blank()
    for i, (a, b, notes, vowel, level, up, down) in enumerate(CROWD):
        P.cloud(out, a, b - a, notes, "choir:" + vowel, level, up, down, .35, 2800, seed=1550 + i, side=.75)
    return {"voices": out}


def singer():
    import voice
    parts = voice.sing(CALLS, FRAMES, harmony=harmony(), seed=1516)
    return {name: parts[name] for name in ("voice", "voice_low", "voice_far", "answer")}


def drums():
    """Only where he isn't walking: his feet are the film's own."""
    import kit
    out, metal = blank(), blank()
    bass = kit.hits("bass_drum")
    for t, v in [(FREE, .7), (SKY, .5), (at(18), .8), (at(20), .6), (at(21), .64), (at(22), .76), (BLACK + .3, .36)]:
        P.put(out, t, P.lowpass(P.seated(bass.render(v), .15), 300, 2) * P.db(-22 * (1 - v)))
    x, rate = kit.orchestra.read(os.path.join(kit.VCSL, "Idiophones", "Struck Idiophones", "Suspended Cymbal 1", "susCymb1_cresc_4s.wav"))
    x = P.lowpass(P.seated(P.pitched(x, rate / RATE), .3), 4500, 1)
    x = x * P.db(P.REF - P.loudness(x))
    top = int(np.argmax(np.convolve(np.abs(x).max(axis=1), np.ones(2000) / 2000, "same"))) / RATE
    P.put(metal, at(18) - top, x, .15, P.db(-6))
    return {"drums": out, "cymbal": metal}


PLAYED = {"piano": piano, "singer": singer, "beds": beds, "violins": violins, "cellos": cellos, "horns": horns, "box": box, "air": air, "crowd": crowd, "drums": drums}
# bus: (loudness of its loudest ten seconds in LUFS, low cut, high shelf corner and dB, hall, far, width)
DESK = {
    "piano_lead": (-24, 80, (4000, .5), .36, .18, 1.0), "piano_hands": (-25, 30, (2500, -2), .30, .10, 1.2), "bed": (-24.5, 55, (2800, -1), .40, .12, 1.15), "light": (-24.5, 200, (4000, -1), .50, .3, 1.1),
    "basses": (-25, 28, (900, -5), .14, .0, .9), "cello_song": (-24.5, 60, (3000, -1), .42, .12, 1.0), "motor": (-28, 70, (3000, 1), .24, .05, 1.1), "pluck": (-28, 60, (3500, 0), .28, .08, 1.1),
    "voice": (-22, 130, None, .62, .36, 1.0), "voice_far": (-28, 150, None, .70, .9, 1.0), "answer": (-32, 150, None, .5, .3, 1.0), "violins": (-22.5, 150, (3200, -1.5), .48, .22, 1.1),
    "horns": (-26, 80, (2200, -1), .55, .22, 1.1), "box": (-28, 250, (3500, 0), .34, .25, 1.2), "vibes": (-33, 250, (4000, 0), .35, .8, 1.2),
    "air": (-29, 140, (2500, 0), .25, .30, 1.2), "voices": (-27.5, 130, (3000, 0), .40, .45, 1.25), "sub": (-28, 24, None, 0, 0, 0),
    "drums": (-28, 26, (1800, -1), .30, .16, .9), "cymbal": (-36, 300, (6000, 0), .35, .15, 1.0),
}
GIVE_WAY = {"violins": 4, "cello_song": 3, "voices": 4, "horns": 3, "piano_lead": 2, "bed": 1.5, "piano_hands": 1}
SCORE = desk.Score("over_there", LENGTH, PLAYED, DESK, [(LENGTH - .3, LENGTH, .25)], GIVE_WAY)
# The finished mix, evened out: (second, dB).
LEVEL = [(0, 0), (5.5, 0), (7, 1), (12, 1.5), (13, 2.5), (17, 2), (20.5, .5), (22.4, -1), (26, -1), (27.6, 1), (LENGTH, 1.5)]


def level(x):
    return x * P.db(np.interp(np.arange(len(x)) / RATE, [q[0] for q in LEVEL], [q[1] for q in LEVEL]))[:, None]


if __name__ == "__main__":
    SCORE.main(level)
