"""Six: the night Guynorman comes to town, the second of its two films (reborn/NightGeometry.Six; Volume Two, Chapter Two). F sharp major, which is the
scale the street's lamps sing as they come on again; and G rubbing on it where nobody is. is_she_in.py is the first.

    py -3 -I tools/music/six_oclock.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/six_oclock.wav and .mp3. The clock is the film's own, seconds from its first tick.

It is six o'clock, and she will be home: he has her tune (nine_evenings.py) in the major, a scrap of it, as he says so. Then he walks home, and the music walks
with him: a beat is one of his steps (.55 s, WALK), three to a bar. For the first time since supper her tune is played right through, and more join in with every
lamp; the lamps ring over it out of the same scale, whenever they come (that depends on the street, so nothing here waits for them). The second time through it
gets as far as the note before the last. That note is what the last lamp comes on over, a half step out, with nobody under it. The tune is never finished.
What knocks on the glass, a long way down, has the dark to itself; and then the king of the Endborn's two notes (the_landing.py).

The man calls once, far off, at the top of it (CALLS).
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
HOME, LAYS, DOWN, DOOR, STANDS, KNOCKS, STREET, GONE, OKAY, LAST, WAIT, BLACK, GLASS, FILM_ENDS = 2.4, 4.1, 6.9, 8.2, 10.0, [11.8, 12.35], 13.4, 28.4, 28.8, 29.8, 31.95, 34.6, [35.9, 36.45, 37.0], 38.5
WALK, STEP = 13.7, .55
LENGTH = 44.0
FRAMES = int(LENGTH * RATE)


def blank():
    return np.zeros((FRAMES, 2), np.float32)


def at(beat):
    """The second of his `beat`th step up the street."""
    return WALK + beat * STEP


CHORDS = [
    (0, "B1", ["B2", "F#3"], ["F#3", "Eb4"]), (HOME, None, ["Bb2", "F#3"], ["F#3", "C#4"]), (LAYS, "Eb1", ["Eb2", "Bb2"], ["F#3", "Bb3"]), (DOWN, "C#1", ["C#2", "G#2"], [None, "F#3"]), (DOOR, "C#1", ["C#2", "D2"], [None, None]), (STANDS, "C#1", ["C#2", "G#2"], [None, "F#3"]),
    (at(0), "F#1", ["F#2", "C#3"], ["Bb3", "C#4"]), (at(3), "Eb1", ["Eb2", "Bb2"], ["Bb3", "C#4"]), (at(6), "B1", ["B2", "F#3"], ["B3", "Eb4"]), (at(9), "C#1", ["C#2", "G#2"], ["B3", "F4"]), (at(12), "Eb1", ["Eb2", "Bb2"], ["Bb3", "F#4"]), (at(15), "B1", ["B2", "F#3"], ["C#4", "F#4"]),
    (at(18), "Bb1", ["Bb2", "F#3"], ["C#4", "F#4"]), (at(21), "B1", ["B2", "F#3"], ["Eb4", "F#4"]), (at(24), "G#1", ["G#2", "Eb3"], ["B3", "Eb4"]), (at(26.6), "C#1", ["C#2", "G#2"], ["C#4", "F4"]),
    (LAST, "C#1", ["C#2", "G2"], [None, "F4"]), (WAIT, "C#1", ["C#2", None], [None, None]), (BLACK, None, ["C#2", None], [None, None]), (GLASS[2] + .5, "C#1", ["C#2", "D2"], [None, None]), (FILM_ENDS + 1.4, "C#1", ["C#2", "G#2"], [None, None]),
]
SWELL = [(0, .3), (2.4, .36), (4.1, .42), (6.8, .56), (7.4, .36), (8.2, .22), (11.6, .24), (13.6, .28), (at(9), .44), (at(18), .66), (at(23), .84), (at(26), .7), (LAST, .36), (WAIT, .26), (BLACK, .16), (37.2, .16), (38.6, .5), (40.4, .4), (LENGTH, 0)]
# Her tune, by his steps: (beat, note, beats, weight). It gets to the end of it once.
FIRST = [(0, "C#5", 2, .02), (2, "Bb4", 1, -.02), (3, "F#4", 1, -.02), (4, "G#4", 1, 0), (5, "Bb4", 1, -.02), (6, "B4", 2, .03), (8, "G#4", 1, -.02), (9, "Eb4", 1, -.04), (10, "F4", 2, -.01), (12, "F#4", 3, .02), (15, "C#4", 2.6, -.05)]
SECOND = [(18, "C#5", 2, .04), (20, "Bb4", 1, 0), (21, "F#4", 1, 0), (22, "G#4", 1, .02), (23, "Bb4", 1, .02), (24, "B4", 2, .05), (26, "G#4", .6, 0), (26.6, "Eb4", .7, -.02), (27.3, "F4", 5, .02)]
# And two notes of it, once somebody has seen who isn't there.
LOST = [(33.0, "C#5", .9, -.05), (33.9, "Bb4", 1, -.09)]
SCRAP = [(2.45, "C#5", .8, .02), (3.25, "Bb4", .4, -.02), (3.65, "F#4", 1.4, -.02)]


def swell(t):
    return float(np.interp(t, [q[0] for q in SWELL], [q[1] for q in SWELL]))


def harmony():
    return [(t, [n for n in [low] + c + v if n]) for t, low, c, v in CHORDS]


def tune():
    return SCRAP + [(at(b), n, k * STEP, w) for b, n, k, w in FIRST + SECOND] + LOST


def melody():
    return [(t, P.midi(n), s) for t, n, s, _ in tune()]


def beds():
    return desk.held(FRAMES, CHORDS, swell, LENGTH - 3)


def piano():
    lead, hands = blank(), blank()
    p = P.Piano()
    rng = np.random.default_rng(83)

    def play(out, t, note, ring, v, pan=None):
        p.play(out, max(0, t + human(rng, .004)), note, ring, v + rng.uniform(-.012, .012), pan=pan)

    for t, n, s, w in tune():
        play(lead, t, n, s + .8, .42 + w, .08)
        if at(18) <= t < LAST:
            play(lead, t, P.midi(n) - 12, s + .6, .38 + w, .04)
    for t, n, v in [(0, "B1", .4), (.55, "F#3", .28), (1.2, "Eb4", .28), (HOME, "Bb2", .32), (LAYS, "Eb1", .42), (LAYS + .1, "Eb2", .34), (DOWN, "C#1", .6), (DOWN, "C#2", .48), (DOOR, "C#2", .3), (STANDS, "C#1", .36), (LAST, "C#1", .4), (LAST, "G2", .34), (WAIT, "C#2", .26), (FILM_ENDS, "C#1", .5), (FILM_ENDS + .9, "D1", .4)]:
        play(hands, t, n, 4, v)
    for i, (t, low, c, v) in enumerate(q for q in CHORDS if at(0) <= q[0] < LAST):       # left hand: a low note on the first step of a bar, two on the others
        loud = .34 + .022 * i
        n = P.midi(low)
        play(hands, t, n, 1.6, loud)
        play(hands, t, n + 12, 1.6, loud - .04)
        for k, up in ((1, c[1]), (2, v[0])):
            if t + k * STEP < LAST - .8:
                play(hands, t + k * STEP, up, 1.2, loud - .1)
    return {"piano_lead": lead, "piano_hands": hands}


def box():
    k, v = P.Struck("kalimba", .1, 84), P.Struck("vibes", .2, 85)
    rng = np.random.default_rng(86)
    out, far = blank(), blank()
    for t, n, s, w in tune():
        k.play(out, t + human(rng, .004), P.midi(n) + 12, .4 + w, 2.2, .25, 4200)
    for b, n, x in [(0, "F#5", .2), (3, "Eb5", .18), (6, "F#5", .2), (9, "G#5", .2), (12, "Bb5", .22), (15, "C#5", .2), (18, "F#5", .26), (21, "F#5", .24), (24, "Eb5", .24)]:
        v.play(far, at(b), n, x, 6, -.3, 6000)
    v.play(far, .1, "F#5", .22, 6, -.3, 6000)
    v.play(far, LAST + .1, "G5", .26, 6, -.3, 6000)
    return {"box": out, "vibes": far}


def violins():
    out = blank()
    hi, mid = P.Strings("violins", .4, -.25, 87), P.Strings("violas", .35, 0, 88)

    def hold(a, b, n, points, attack=1, release=1.4, who=hi):
        who.play(out, a, n, b - a, [(t - a, v) for t, v in points], attack=attack, release=release)

    hold(.1, LAYS, "F#5", [(.1, .08), (1.5, .24), (4, .16)], 1)
    hold(LAYS, DOWN + .3, "Eb5", [(4.1, .12), (6.8, .4)], 1, .8)
    hold(DOWN + .1, WALK, "C#6", [(7, .1), (8.4, .22), (11.6, .24), (13.6, .14)], 1.2, 1.2)
    hold(DOOR, STANDS + .6, "D6", [(8.2, .05), (9.4, .2), (10.4, .08)], 1, .8)
    hold(at(0), at(9), "C#6", [(13.7, .08), (16, .2), (18.6, .16)], 1.4)
    line = [(at(b), P.midi(n), k * STEP) for b, n, k, _ in FIRST if b >= 6]
    mid.line(out, line, [(at(6), .3), (at(12), .4), (at(17), .3)], attack=.16, overlap=.26, first=.7, last=1)
    line = [(at(b), P.midi(n), k * STEP) for b, n, k, _ in SECOND]
    dyn = [(at(18), .5), (at(21), .62), (at(24), .82), (at(26), .74), (at(27.3), .5), (LAST, .34), (31, .22), (31.8, .1)]
    hi.line(out, [(t, n + 12, s) for t, n, s in line], dyn, attack=.14, overlap=.24, first=.5, last=1.6)
    hi.line(out, line, [(t, v * .86) for t, v in dyn], attack=.14, overlap=.24, first=.5, last=1.4)
    hold(LAST, GLASS[2] + .6, "G5", [(29.8, .05), (31, .22), (33, .2), (35, .14), (37.4, .18)], 1.2, 1.4)
    return {"violins": out}


def cellos():
    out, motor = blank(), blank()
    c, d = P.Strings("cellos", .3, .2, 89), P.Strings("violas", .3, -.2, 90)
    c.line(out, [(at(12), P.midi("Bb3"), 1.65), (at(15), P.midi("C#4"), 1.65), (at(18), P.midi("Bb3"), 1.1), (at(20), P.midi("C#4"), .55), (at(21), P.midi("Eb4"), 1.1), (at(23), P.midi("C#4"), .55), (at(24), P.midi("B3"), 1.43), (at(26.6), P.midi("G#3"), 1.8)],
           [(at(12), .3), (at(18), .5), (at(24), .72), (at(26.6), .5), (LAST, .2)], attack=.16, overlap=.26, first=.9, last=1.2)
    k = P.Strings("cellos", .25, .1, 91)
    for n, s, t in [("C#2", .9, FILM_ENDS), ("D2", .45, FILM_ENDS + .9), ("G2", 1.8, FILM_ENDS + 1.35)]:
        k.play(out, t, n, s, .5, attack=.09, release=.4)
        k.play(out, t, P.midi(n) + 12, s, .36, attack=.09, release=.4)
    rng = np.random.default_rng(92)
    bars = [q for q in CHORDS if at(0) <= q[0] < LAST - 1]
    for i, (t, low, cs, vs) in enumerate(bars):                                # two bows to a step
        b = bars[i + 1][0] if i + 1 < len(bars) else at(29)
        notes = [cs[0], cs[1], vs[0], cs[1], vs[1], cs[1]]
        for j in range(round((b - t) / (STEP / 2))):
            s = t + j * STEP / 2
            v = float(np.interp(s, [at(0), at(9), at(18), at(24), at(27), at(29)], [.16, .28, .44, .58, .44, .2]))
            (c if j % 2 == 0 else d).play(motor, s + human(rng, .003), P.midi(notes[j % 6]) + (12 if j % 6 == 0 else 0), .17, v + (.06 if j % 2 == 0 else 0), attack=.025, release=.16)
    return {"cello_song": out, "motor": motor}


def horns():
    out = blank()
    h = P.Strings("horns", .25, -.15, 93)
    for a, b, notes, v, w, attack, release in [(LAYS + .6, DOWN + .1, ["Eb3", "Bb3"], .2, .5, 1, .7), (at(18), at(21), ["C#3", "F#3"], .34, .46, .6, .5), (at(21), at(24), ["Eb3", "F#3"], .5, .6, .3, .5), (at(24), at(27), ["Eb3", "B3"], .62, .44, .3, 1.2)]:
        for n in notes:
            h.play(out, a - .02, n, b - a + .1, [(0, v), (b - a, w)], attack=attack, release=release)
    return {"horns": out}


AIR = [(0, LAYS + .4, ["F#4", "C#5"], .4, .8, 1.4), (LAYS, DOOR, ["Eb4", "Bb4"], .4, 1.4, 1.2), (DOOR - .4, WALK + .4, ["C#4", "G#4"], .36, 1.2, 1.4), (at(0), at(9), ["F#4", "C#5"], .4, 1.6, 1.6), (at(9), at(18), ["F#4", "C#5"], .46, 1.6, 1.6), (at(18), LAST - .2, ["F#4", "C#5"], .58, 1.6, 1.4),
       (LAST - .4, BLACK, ["C#4", "G4"], .42, 1, 2), (BLACK - 1, 42.5, ["C#4", "G#4"], .28, 1.4, 3)]
CROWD = [(at(12), at(18), ["Bb3", "F#3"], "uh", .42, 1.8, 1), (at(18), at(21), ["F#3", "C#4", "Bb3"], "ah", .56, 1, .5), (at(21), at(24), ["F#3", "B3", "Eb4"], "ah", .66, .5, .5), (at(24), at(27), ["G#3", "B3", "Eb4"], "ah", .66, .5, 1.6), (FILM_ENDS, 41, ["C#3", "D3"], "uh", .4, .8, 1.8)]
CALLS = [(at(21) + .1, [("Bb4", .3), ("C#5", 1.3), ("B4", 1.1)], .6, "far")]


def air():
    out = blank()
    for i, (a, b, notes, level, up, down) in enumerate(AIR):
        P.cloud(out, max(0, a - .3), b - a + .3, notes, "violins", level, up, down, .6, 2300, seed=870 + i)
        P.cloud(out, max(0, a - .3), b - a + .3, [P.midi(n) - 12 for n in notes[:2]], "cellos", level, up, down, .6, 1200, seed=890 + i)
    return {"air": out}


def crowd():
    out = blank()
    for i, (a, b, notes, vowel, level, up, down) in enumerate(CROWD):
        P.cloud(out, a, b - a, notes, "choir:" + vowel, level, up, down, .35, 2800, seed=910 + i, side=.75)
    return {"voices": out}


def singer():
    import voice
    parts = voice.sing(CALLS, FRAMES, harmony=harmony(), seed=876)
    return {name: parts[name] for name in ("voice", "voice_low", "voice_far", "answer")}


def drums():
    import kit
    out, metal = blank(), blank()
    bass = kit.hits("bass_drum")
    for t, v in [(DOWN, .6), (LAST, .36), (FILM_ENDS, .5)] + [(at(b), .3 + .014 * b) for b in range(0, 27, 3)]:
        P.put(out, t, P.lowpass(P.seated(bass.render(v), .15), 260, 2) * P.db(-22 * (1 - v)))
    x, rate = kit.orchestra.read(os.path.join(kit.VCSL, "Idiophones", "Struck Idiophones", "Suspended Cymbal 1", "susCymb1_cresc_4s.wav"))
    x = P.lowpass(P.seated(P.pitched(x, rate / RATE), .3), 4500, 1)
    x = x * P.db(P.REF - P.loudness(x))
    top = int(np.argmax(np.convolve(np.abs(x).max(axis=1), np.ones(2000) / 2000, "same"))) / RATE
    P.put(metal, at(18) - top, x, .15, P.db(-12))
    return {"drums": out, "cymbal": metal}


PLAYED = {"piano": piano, "singer": singer, "beds": beds, "violins": violins, "cellos": cellos, "horns": horns, "box": box, "air": air, "crowd": crowd, "drums": drums}
# bus: (loudness of its loudest ten seconds in LUFS, low cut, high shelf corner and dB, hall, far, width)
DESK = {
    "piano_lead": (-24, 80, (4000, .5), .36, .20, 1.0), "piano_hands": (-24.5, 30, (2500, -2), .30, .10, 1.2), "bed": (-24.5, 55, (2800, -1), .40, .12, 1.15),
    "basses": (-24.5, 28, (900, -5), .14, .0, .9), "cello_song": (-25, 60, (3000, -1), .42, .12, 1.0), "motor": (-29, 70, (3000, 1), .24, .05, 1.1),
    "voice_far": (-28, 150, None, .70, .9, 1.0), "answer": (-32, 150, None, .5, .3, 1.0), "violins": (-23.5, 150, (3200, -1.5), .48, .22, 1.1),
    "horns": (-27, 80, (2200, -1), .55, .22, 1.1), "box": (-29, 250, (3500, 0), .34, .25, 1.2), "vibes": (-34, 250, (4000, 0), .35, .8, 1.2),
    "air": (-29, 140, (2500, 0), .25, .30, 1.2), "voices": (-28.5, 130, (3000, 0), .40, .45, 1.25), "sub": (-27, 24, None, 0, 0, 0),
    "drums": (-28, 26, (1800, -1), .30, .16, .9), "cymbal": (-37, 300, (6000, 0), .35, .15, 1.0),
}
GIVE_WAY = {"violins": 4, "cello_song": 3, "voices": 4, "horns": 3, "piano_lead": 2, "bed": 1.5, "piano_hands": 1}
SCORE = desk.Score("six_oclock", LENGTH, PLAYED, DESK, [(LENGTH - .3, LENGTH, .25)], GIVE_WAY)
# The finished mix, evened out: (second, dB).
LEVEL = [(0, 2), (8, 2), (11, 4), (13.7, 1), (18, 0), (21, -1), (23, -2.5), (25, -4.5), (28.5, -4.5), (30, -1), (32, 2), (34, 4), (37.5, 4), (38.5, 1), (LENGTH, 1)]


def level(x):
    return x * P.db(np.interp(np.arange(len(x)) / RATE, [q[0] for q in LEVEL], [q[1] for q in LEVEL]))[:, None]


if __name__ == "__main__":
    SCORE.main(level)
