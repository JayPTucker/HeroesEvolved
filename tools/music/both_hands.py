"""Both Hands: the tracker on Guynorman's table, the two who reach for it, and the beam (reborn/BeamGeometry, client/reborn/BeamFilm; Volume Two, Chapter One). D, with nothing in the middle of it,
and D major once it is Lily they are all thinking of again.

    py -3 -I tools/music/both_hands.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/both_hands.wav and .mp3. The clock is the film's own, seconds from its first tick.

IT IS THE FIRST TIME THE TWO OF THEM TOUCH, and what they are in the last film of Chapter Two (the_gap.py) begins here: a line each, his to the left and hers to the right, a fifth apart, which go up and
become one note. The film's own sounds were on that fifth already: the beam rings out on D and A (reborn/beam_1), and the hum before it slides from one D to the next (reborn/hum_1). So
this is in D, and has no third while it shines. The tracker beeps a B, so it begins on the chord that has that for its third.

Six steps of .567 s go from where their hands meet (MEET) to where it goes off (OFF); four of about the same, out over the roofs, to where it is spent.

Then two notes that have come apart, and his clocks, ticking, until one of them falls: nobody plays then. He isn't looking at the hole. That is Lily's tune, with the third back in it, and it gets
half way: "Could you do that to a ship?"

The man calls once, near, as it goes off: from above, down through the chords it goes out over, past the note and home to it.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import scene  # noqa: E402
from scene import P, desk  # noqa: E402

REACH, MEET, RUNS, HELD, BLUE, OFF, OUTSIDE, SPENT, CLOCK, FLOOR, LOOKS, FILM_ENDS = 1.2, 1.9, 2.4, 3.1, 4.3, 5.3, 5.55, 7.5, 10.0, 10.45, 11.1, 13.1
LENGTH = 21.0


def m(beat):
    return MEET + (OFF - MEET) * beat / 6


def o(beat):
    return OFF + .5625 * beat


CHORDS = [
    (0, "G1", ["G2", "D3"], ["B3", "D4"]), (REACH, "E1", ["E2", "B2"], ["G3", "D4"]), (m(0), "D1", ["D2", "A2"], [None, "D4"]), (m(2), "D1", ["D2", "C3"], ["G3", "E4"]), (m(3), "D1", ["D2", "Bb2"], ["F3", "D4"]), (m(4), "D1", ["D2", "G2"], ["Bb3", "D4"]), (m(5), "A1", ["A2", "E3"], ["A3", "C#4"]),
    (OFF, "D1", ["D2", "A2"], ["A3", "D4"]), (o(2), "G1", ["G2", "D3"], ["B3", "D4"]), (o(3), "A1", ["A2", "E3"], ["C#4", "E4"]), (o(4), "D1", ["D2", "A2"], ["A3", "D4"]), (9.0, "D1", ["D2", "A2"], [None, None]),
    (LOOKS, "B1", ["B2", "F#3"], ["B3", "D4"]), (LOOKS + 1.8, "G1", ["G2", "D3"], ["B3", "D4"]), (LOOKS + 3.6, "E1", ["E2", "B2"], ["G3", "D4"]), (LOOKS + 5.4, "A1", ["A2", "E3"], [None, "D4"]),
]
SWELL = [(0, .26), (1.8, .3), (2, .42), (3.1, .5), (4.3, .74), (5.2, .96), (5.35, 1), (7.4, .9), (7.8, .66), (8.8, .4), (10, .24), (11, .26), (12, .42), (14.7, .48), (16.5, .4), (18.4, .2), (LENGTH, 0)]

# The two of them, a line each; and one note.
HERS = [(m(0), "A4", .567), (m(1), "Bb4", .567), (m(2), "C5", .567), (m(3), "D5", .567), (m(4), "D5", .567), (m(5), "E5", .567)]
HIS = [(m(0), "D4", .567), (m(1), "D4", .567), (m(2), "G4", .567), (m(3), "Bb4", .567), (m(4), "G4", .567), (m(5), "C#5", .567)]
ONE = [(OFF, "D6", 1.125), (o(2), "B5", .5625), (o(3), "C#6", .5625), (o(4), "D6", 2.2)]
# Let go of: the same two notes, one to each side.
APART = [(8.1, "A5", .9), (8.65, "D5", 1.2), (9.2, "A4", .8), (9.75, "D4", .6)]
# Lily's tune, as far as its G. (second, note, seconds, weight)
LILYS = [(LOOKS, "A4", 1.2, .04), (LOOKS + 1.2, "F#4", .6, 0), (LOOKS + 1.8, "D4", .6, -.02), (LOOKS + 2.4, "E4", .6, 0), (LOOKS + 3, "F#4", .6, .02), (LOOKS + 3.6, "G4", 2.6, .04)]


def melody():
    return [(t, P.midi(n), s) for t, n, s in HERS + HIS + ONE + APART] + [(t, P.midi(n), s) for t, n, s, _ in LILYS]


S = scene.Scene("both_hands", LENGTH, CHORDS, SWELL, 199)
harmony = S.harmony


def under(notes, by=12):
    return [(q[0], P.midi(q[1]) - by) + tuple(q[2:]) for q in notes]


def piano():
    lead = [(t, n, s + .4, .38 + .035 * k) for line in (HERS, HIS) for k, (t, n, s) in enumerate(line)]
    lead += [(t, n, 1.6, .7) for t, n, _ in ONE[:3]] + [(t, n, 1.6, .64) for t, n, _ in under(ONE[:3])] + [(o(4), "D6", 3, .56), (o(4), "A5", 3, .5)]
    lead += [(t, n, s + 1.2, .36 - .02 * k) for k, (t, n, s) in enumerate(APART)] + [(t, n, s + 1, .44 + v) for t, n, s, v in LILYS]
    hands = [(0, "G1", 1.6, .4), (0, "D2", 1.6, .32), (.6, "B2", 1, .28), (REACH, "E1", 1, .42), (REACH, "B1", 1, .34)]
    for k in range(6):
        q = S.chord(m(k))
        hands += [(m(k), q[0], .8, .5 + .05 * k), (m(k), q[1], .8, .44 + .05 * k), (m(k + .5), q[2], .5, .36 + .05 * k)]
    hands += [(OFF, n, 3, v) for n, v in (("D1", 1), ("D2", .9), ("A2", .74))]
    for k in range(1, 8):
        q = S.chord(o(k / 2))
        hands.append((o(k / 2), [q[0], q[2], q[1], q[2]][k % 4], .9, .72 - .02 * k))
    hands += [(o(4), "D1", 4, .66), (o(4), "D2", 4, .56), (LOOKS, "B1", 2.4, .4), (LOOKS + .6, "F#2", 1.6, .32), (LOOKS + 1.8, "G1", 2.4, .42), (LOOKS + 2.4, "D2", 1.6, .32), (LOOKS + 3.6, "E1", 2.4, .4), (LOOKS + 4.2, "B1", 1.8, .3), (LOOKS + 5.4, "A1", 4, .38), (LOOKS + 6, "E2", 3.4, .28)]
    return S.keys(lead, hands)


def box():
    """The tracker's own note; his clocks, which stop as one of them falls; and her tune."""
    ticks = [(7.9 + .35 * k, "D6" if k % 2 == 0 else "A5", .3 - .012 * k) for k in range(6)]
    return S.struck([(t, n, .36 + v) for t, n, _, v in LILYS], [(.1, "B5", .3), (.65, "B5", .34), (MEET, "A5", .4), (OFF, "D6", .6), (o(2), "D6", .44), (o(4), "A5", .4)] + ticks + [(LOOKS + 5.4, "A5", .28)])


def violins():
    out, light = S.blank(), S.blank()
    grow = [(1.9, .24), (3.1, .4), (4.3, .7), (5.2, .96)]
    S.section(out, "violins", HERS, grow, .6, attack=.1, overlap=.2, first=.3, last=.1)
    S.section(out, "violas", HIS, grow, -.6, attack=.1, overlap=.2, first=.3, last=.1)
    top = [(5.3, 1), (7.4, .9), (8.2, .5), (9.7, .14)]
    S.section(out, "violins", ONE, top, -.35, attack=.07, overlap=.18, first=.04, last=.8)
    S.section(out, "violins", under(ONE), top, .35, attack=.07, overlap=.18, first=.04, last=.8)
    S.section(out, "violas", [(OFF, "A4", 1.125), (o(2), "G4", .5625), (o(3), "E4", .5625), (o(4), "A4", 2.0)], top, .1, attack=.07, overlap=.18, first=.04, last=.8)
    # The morning, in between the two of them.
    P.cloud(light, OFF, 10.6 - OFF, ["A6", "D6"], "violins", .2, .1, 2.6, .5, 5200, seed=1991)
    S.section(light, "violins", [(LOOKS - .3, "F#5", 3.9), (LOOKS + 3.6, "D5", 1.8), (LOOKS + 5.4, "E5", 2.2)], [(10.8, .1), (12.6, .34), (14.7, .36), (16.5, .3), (18.6, .08)], -.15, attack=.6, overlap=.5, first=1.0, last=1.6)
    return {"violins": out, "light": light}


def cellos():
    out, motor = S.blank(), S.blank()
    S.section(out, "cellos", [(m(0), "D3", 1.7), (m(3), "D3", 1.134), (m(5), "C#3", .567), (OFF, "D3", 1.125), (o(2), "D3", .5625), (o(3), "E3", .5625), (o(4), "D3", 1.8)], [(1.9, .3), (4.3, .7), (5.3, 1), (7.4, .84), (9.2, .2)], .2, attack=.1, overlap=.2, first=.3, last=1)
    S.section(out, "cellos", [(LOOKS, "D3", 1.2), (LOOKS + 1.2, "C#3", .6), (LOOKS + 1.8, "B2", 1.2), (LOOKS + 3, "D3", .6), (LOOKS + 3.6, "B2", 1.8), (LOOKS + 5.4, "A2", 2.2)], [(11.1, .3), (13, .42), (15, .4), (18.6, .1)], .2, attack=.3, overlap=.4, first=.6, last=1.6)
    bows = []
    for k in range(24):                                                        # it won't let go of them: four bows to a step
        q = S.chord(m(k / 4))
        bows.append((m(k / 4), [q[1] + 12, q[2], q[-1], q[2]][k % 4], .1, .24 + .028 * k + (.08 if k % 4 == 0 else 0)))
    for k in range(16):
        q = S.chord(o(k / 4))
        bows.append((o(k / 4), [q[1] + 12, q[2], q[-1], q[2]][k % 4], .1, .86 - .02 * k + (.08 if k % 4 == 0 else 0)))
    return {"cello_song": out, "motor": S.short(motor, bows)}


def horns():
    parts = [(m(2), m(4), ["D3"], .3, .5, .4, .1), (m(4), OFF, ["D3", "G3"], .5, .86, .1, .05), (OFF, o(2), ["D3", "A3", "D4"], 1, .84, .03, .1), (o(2), o(3), ["D3", "G3", "B3"], .86, .84, .05, .06), (o(3), o(4), ["E3", "A3"], .86, .9, .05, .06), (o(4), 9.3, ["D3", "A3"], .86, .24, .05, 1.0)]
    return {"horns": S.chorale(S.blank(), "horns", parts, -.15)}


CALLS = [(OFF + .1, [("E5", 1.02), ("D5", .57), ("C#5", .56), ("D5", 1.6)], .95, "near")]


def singer():
    return S.man(CALLS)


def air():
    return S.clouds([(0, MEET, ["B4", "D5"], .4, .6, .5), (m(0), m(3), ["A4", "D5"], .4, .5, .4), (m(3), OFF, ["D5", "Bb5"], .52, .4, .1), (OFF, o(4), ["A5", "D5"], .66, .04, .4), (o(4), LOOKS + .3, ["D5", "A5"], .48, .3, 1.4), (LOOKS, LOOKS + 3.6, ["F#5", "D5"], .42, 1, .8), (LOOKS + 3.6, 18.6, ["D5", "G5"], .38, .8, 2)])


def crowd():
    return S.crowd([(m(3), OFF, ["D3", "Bb3"], "uh", .5, 1.0, .06), (OFF, o(2), ["D3", "A3", "D4"], "ah", .9, .04, .12), (o(2), o(3), ["D3", "B3", "D4"], "ah", .78, .1, .08), (o(3), o(4), ["E3", "A3", "C#4"], "ah", .8, .08, .08), (o(4), 9.4, ["D3", "A3", "D4"], "ah", .74, .06, 1.8)])


def drums():
    hits = [(m(0), .5), (m(2), .5), (m(3), .56), (m(4), .64), (m(5), .74), (m(5.5), .7), (OFF, 1), (o(1), .6), (o(2), .8), (o(3), .7), (o(3.5), .6), (o(4), .8)]
    return S.drums(hits, [(OFF, -4)])


PLAYED = {"piano": piano, "singer": singer, "beds": S.beds, "violins": violins, "cellos": cellos, "horns": horns, "box": box, "air": air, "crowd": crowd, "drums": drums}
DESK = scene.desk_with(without=("pluck", "voice_far"), box=-32, light=-31)
SCORE = desk.Score(S.name, LENGTH, PLAYED, DESK, S.silent, scene.GIVE_WAY)
LEVEL = [(0, 1), (1.8, 1), (5, -2), (7.4, -2.5), (9, 1), (11, 2.5), (LENGTH, 3)]

if __name__ == "__main__":
    SCORE.main(scene.levelled(LEVEL))
