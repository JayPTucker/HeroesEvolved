"""Counting for Years: Noonday's locked hall, the sun on its table, and what has been waiting behind it (reborn/TowerGeometry, client/reborn/HallFilm; Volume Two,
Chapter One). D minor, and D major for as long as anybody looks at the light.

    py -3 -I tools/music/counting_for_years.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/counting_for_years.wav and .mp3. The clock is the film's own, seconds from its first tick.

A CLOCK STRIKES TWELVE. "We've been counting for years", says the First, and "Noon will tell us". From the open case (CASE) to the last lamp in the building (OUT) is 25.2 s, which is eleven
even steps of 2.29 s, and the film's own beats are on them without being asked: the fifth stroke is Lily at the top of the light, the tenth is "Noon", the eleventh is when it folds itself away.
So there is a bell on every one, and the twelfth is the dark. (c(stroke, quarter) is a time by that clock.)

LILY'S TUNE (nine_evenings.py) is in the light before anybody knows whose shadow that is: its first phrase, in D major, its F sharp the note her light has (up_you_get.py). Up the shaft is the scale, twelve
steps of it, and the F sharp at the top is her. Then somebody is across the table, and the F sharp is gone: the Endborn's king had two notes, a half step apart (the_landing.py), and so has
the First. What it says about the ones they kept is said over her tune again, in the minor, and it stops one note short of home.

As the lamps go, the piano goes down with them, a step to a lamp, and the strings go up the other way. The man is near twice: two notes up as she is there, and into the dark he drops past the note he wants and comes back up to it. And the low strings go on counting, because by
then somebody has to run.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import scene  # noqa: E402
from scene import P, desk  # noqa: E402

CASE, SUN, UP, HER, FIRST, READ, BURNS, NOON, LEAVES, DARK, OUT, FILM_ENDS = 2.6, 5.7, 10.0, 11.8, 13.8, 14.5, 18.2, 23.1, 25.6, 26.0, 27.8, 29.1
LENGTH = 35.6


def c(stroke, quarter=0.0):
    """Seconds at a quarter after a stroke of the clock; the first of the twelve is stroke 0."""
    return CASE + (OUT - CASE) * (stroke + quarter / 4) / 11


CHORDS = [
    (0, "D1", ["D2", "A2"], [None, None]), (c(0), "D1", ["D2", "A2"], ["F3", "D4"]), (c(1), "Bb1", ["Bb2", "F3"], ["Bb3", "D4"]),
    (c(1, 1.5), "D1", ["D2", "A2"], ["F#3", "D4"]), (c(2), "B1", ["B2", "F#3"], ["B3", "D4"]), (c(3), "G1", ["G2", "D3"], ["B3", "D4"]), (c(3, 1), "A1", ["A2", "E3"], ["A3", "C#4"]), (c(4), "D1", ["D2", "A2"], ["D4", "F#4"]),
    (FIRST, "D1", ["D2", "A2"], ["Eb3", None]), (c(5, 1.5), "D1", ["D2", "A2"], ["F3", None]), (c(6), "D1", ["D2", "Bb2"], ["Eb3", "G3"]), (c(6, 1.5), "D1", ["D2", "A2"], ["F3", "D4"]),
    (c(6, 3), "Bb1", ["Bb2", "F3"], ["Bb3", "D4"]), (c(7, 3), "G1", ["G2", "D3"], ["Bb3", "D4"]), (c(8, 3), "A1", ["A2", "E3"], ["G3", "C#4"]),
    (c(9), "D1", ["D2", "A2"], [None, None]), (c(9, 2), "D1", ["D2", "Bb2"], ["Eb3", "G3"]), (c(9, 3), "D1", ["D2", "A2"], ["D3", "F3"]), (c(10), "Bb1", ["Bb2", "F3"], ["D4", "F4"]), (c(10, 1), "G1", ["G2", "D3"], ["Bb3", "D4"]), (c(10, 2), "A1", ["A2", "E3"], ["C#4", "E4"]),
    (OUT, "D1", ["D2", "A2"], [None, "D4"]), (31.6, "D1", ["D2", "A2"], [None, None]),
]
SWELL = [(0, .2), (2.5, .34), (5.6, .4), (5.9, .56), (8.4, .5), (9.5, .6), (11.7, .96), (11.9, 1), (13.7, .86), (13.9, .6), (16.3, .44), (18, .48), (20.3, .58), (22.5, .64), (23.1, .44), (23.4, .34), (24.4, .4), (25.4, .6), (25.7, .8), (27.7, 1), (28.6, .96), (30, .6), (32, .36), (LENGTH, 0)]

# Her tune, in the light: (second, note, seconds, weight). It has got as far as its G as the lens goes up.
LIGHT = [(c(1, 1.5), "A4", c(2) - c(1, 1.5), .02), (c(2), "F#4", .57, 0), (c(2, 1), "D4", .57, -.02), (c(2, 2), "E4", .57, 0), (c(2, 3), "F#4", .57, .03), (c(3), "G4", .57, .06)]
SCALE = ["A3", "B3", "C#4", "D4", "E4", "F#4", "G4", "A4", "B4", "C#5", "D5", "E5"]
# And again, for the ones they kept: in the minor, and one note short.
KEPT = [(c(6, 3), "A4", .86, 0), (c(7, .5), "F4", .29, -.04), (c(7, 1), "D4", .29, -.05), (c(7, 1.5), "E4", .29, -.04), (c(7, 2), "F4", .57, -.02), (c(7, 3), "Bb4", 1.15, .04), (c(8, 1), "G4", .57, 0), (c(8, 2), "D4", .57, -.03), (c(8, 3), "E4", 1.3, 0)]
# The First's two notes.
TWO = [(FIRST, "Eb3", c(5, 1.5) - FIRST), (c(5, 1.5), "D3", c(6) - c(5, 1.5)), (c(6), "Eb3", .86), (c(6, 1.5), "D3", .86)]
AGAIN = [(c(9, 2), "Eb3", .57), (c(9, 3), "D3", .57)]
# The lamps go down, and the strings go up.
LAMPS = ["D6", "C6", "Bb5", "A5", "G5", "F5", "E5", "D5", "C5", "Bb4", "A4", "E4"]
RISES = [(c(10), "D5", .57), (c(10, 1), "F5", .57), (c(10, 2), "A5", .57), (c(10, 3), "C#6", .57), (OUT, "D6", 2.0)]


def scale():
    return [(c(3, 1 + k / 4), n, .15) for k, n in enumerate(SCALE)] + [(c(4), "F#5", FIRST - c(4))]


def melody():
    return [(t, P.midi(n), s) for t, n, s, _ in LIGHT + KEPT] + [(t, P.midi(n), s) for t, n, s in scale() + TWO + AGAIN + RISES]


S = scene.Scene("counting_for_years", LENGTH, CHORDS, SWELL, 191)
harmony = S.harmony


def low(notes, by=12):
    return [(q[0], P.midi(q[1]) - by) + tuple(q[2:]) for q in notes]


def bare(notes):
    return [q[:3] for q in notes]


def clock():
    """The bell: twelve, and it gets nearer."""
    out, who = S.blank(), P.Struck("bells", .3, 1910)
    for k in range(12):
        who.play(out, c(k), "D3", [.42, .44, .48, .5, .62, .6, .6, .62, .64, .74, .82, 1][k], 7, .1, 1500 + 130 * k, detune=-15)
    return {"clock": out}


def piano():
    lead = [(t, n, s + .9, .42 + v) for t, n, s, v in LIGHT] + [(t, n, s + .8, .4 + v) for t, n, s, v in KEPT]
    lead += [(t, n, .5, .42 + .018 * k) for k, (t, n, _) in enumerate(scale()[:-1])] + [(c(4), "F#5", 2.4, .68), (c(4), "A5", 2.4, .62), (c(4), "D6", 2.4, .56)]
    lead += [(c(0), "D5", 2, .32), (c(0, 1), "A4", 1.6, .28), (c(0, 2), "F5", 2, .32), (c(1), "D5", 1, .3)]
    lead += [(c(10, 1 + k / 4), n, .6, .6 + .012 * k) for k, n in enumerate(LAMPS)] + [(OUT, "D4", 4, .7), (OUT, "A4", 4, .6)]
    hands = [(0, "D1", 3, .5), (0, "D2", 3, .4)]
    for k in range(12):                                                        # under every stroke, its lowest note
        q = S.chord(c(k))
        v = [.44, .42, .46, .48, .84, .6, .52, .5, .52, .62, .74, 1][k]
        hands += [(c(k), q[0], 2.6, v), (c(k), q[0] + 12, 2.6, v - .08)]
    hands += [(c(1, 1.5), "D1", 2, .5), (c(1, 1.5), "D2", 2, .44), (c(2, 2), "F#3", 1, .32), (c(3, 1), "A1", 2, .56), (c(3, 2), "E3", 1, .46), (c(3, 3), "A2", 1, .52), (c(4, 1), "A2", 1.4, .5), (c(4, 2), "F#3", 1.4, .46),
              (FIRST, "D1", 3, .78), (FIRST, "Eb1", 2.6, .56), (c(6, 3), "Bb1", 2.4, .5), (c(7, 1), "F2", 1.4, .4), (c(7, 3), "G1", 2.4, .5), (c(8, 1), "D2", 1.4, .4), (c(8, 3), "A1", 1.4, .52), (c(10, 1), "G1", .6, .74), (c(10, 2), "A1", .6, .82), (c(10, 3), "A1", .6, .88), (c(10, 3), "A2", .6, .8),
              (31.6, "D1", 4, .4), (31.6, "D2", 4, .3)]
    return S.keys(lead, hands)


def box():
    ring = [(t, n, .34 + v) for t, n, _, v in LIGHT] + [(t, n, .36 + v) for t, n, _, v in KEPT]
    return S.struck(ring, [(c(0, 2), "A5", .3), (c(1, 1.5), "F#6", .4), (c(2), "D6", .3), (c(4), "F#6", .56), (c(4, 2), "D6", .4), (c(7, 3), "Bb5", .28), (c(9, 1), "D6", .3), (32.4, "F5", .26)])


def violins():
    out, light = S.blank(), S.blank()
    # The light's own note, before anybody knows; and up it.
    S.section(light, "violins", [(c(1, 1.5), "F#5", c(3, 1) - c(1, 1.5))], [(5.7, .2), (7.5, .4), (9.4, .36), (10.2, .3)], -.1, attack=.8, first=.9, last=.8)
    S.section(out, "violins", scale(), [(10, .42), (11.7, .92), (11.9, 1), (12.8, .84), (13.7, .8)], -.3, attack=.05, overlap=.1, first=.08, last=.12)
    S.section(out, "violas", low(scale()), [(10, .42), (11.7, .92), (11.9, 1), (12.8, .84), (13.7, .8)], .25, attack=.05, overlap=.1, first=.08, last=.12)
    S.section(light, "violins", [(c(4), "A5", FIRST - c(4))], [(11.7, .92), (13.7, .8)], .3, attack=.06, first=.06, last=.14)
    # Across the table: something thin and high that doesn't move.
    S.section(light, "violins", [(c(5), "D6", c(6, 3) - c(5)), (c(6, 3), "D6", c(8, 3) - c(6, 3)), (c(8, 3), "C#6", c(9) - c(8, 3)), (c(9), "D6", c(10) - c(9))], [(14, .1), (16, .22), (20, .3), (22.9, .42), (23.3, .24), (25.4, .4)], -.3, attack=.6, overlap=.4, first=1.0, last=.3)
    S.section(out, "violas", [(c(6, 3), "F4", 1.72), (c(7, 2), "D4", .57), (c(7, 3), "D4", 1.72), (c(8, 2), "Bb3", .57), (c(8, 3), "C#4", .57)], [(18, .22), (20.4, .4), (22.6, .56), (23.2, .3)], .2, attack=.2, overlap=.3, first=.6, last=.3)
    rise = [(25.4, .5), (26.1, .7), (27.7, .98), (28.4, 1), (29.6, .5), (30.2, .16)]
    S.section(out, "violins", RISES, rise, -.35, attack=.07, overlap=.14, first=.12, last=1.4)
    S.section(out, "violins", low(RISES), rise, .35, attack=.07, overlap=.14, first=.12, last=1.4)
    S.section(out, "violas", [(c(10), "F4", .57), (c(10, 1), "Bb4", .57), (c(10, 2), "C#4", .57), (c(10, 3), "E4", .57), (OUT, "A4", 2)], rise, .1, attack=.07, overlap=.14, first=.12, last=1.4)
    return {"violins": out, "light": light}


def cellos():
    out, motor = S.blank(), S.blank()
    S.section(out, "cellos", [(c(0), "A2", 1.15), (c(0, 2), "F3", 1.15), (c(1), "D3", .86), (c(1, 1.5), "D3", 1.43), (c(2), "D3", 1.15), (c(2, 2), "C#3", .57), (c(2, 3), "B2", .57), (c(3), "B2", .57), (c(3, 1), "E3", 1.72), (c(4), "D3", FIRST - c(4))], [(2.5, .24), (5.7, .4), (9.4, .4), (11.7, .9), (13.7, .74)], .2, attack=.2, overlap=.3, first=.8, last=.12)
    S.section(out, "cellos", TWO, [(FIRST, .86), (14.6, .6), (16.3, .62), (18, .34)], .25, attack=.08, overlap=.14, first=.05, last=.5)
    S.section(out, "cellos", [(c(6, 3), "F3", 1.15), (c(7, 1), "G3", .57), (c(7, 2), "A3", .57), (c(7, 3), "Bb3", 1.15), (c(8, 1), "A3", .57), (c(8, 2), "G3", .57), (c(8, 3), "E3", .57)], [(18, .4), (20.4, .62), (22.7, .66), (23.2, .36)], .25, attack=.14, overlap=.24, first=.4, last=.3)
    S.section(out, "cellos", AGAIN, [(24.3, .4), (25.4, .7)], .25, attack=.12, overlap=.16, first=.3, last=.2)
    S.section(out, "cellos", [(c(10), "D4", .57), (c(10, 1), "Bb3", .57), (c(10, 2), "A3", .57), (c(10, 3), "G3", .57), (OUT, "A3", 2.2), (c(12, 2.5), "Eb3", 1.0), (c(13, .25), "D3", 2.6)], [(25.5, .7), (27.7, .98), (28.6, .9), (30, .4), (31.4, .44), (33, .24), (34.6, .06)], .25, attack=.08, overlap=.16, first=.1, last=1.4)
    # They count: from the first word of it, and on into the dark.
    bows = []
    for k in range(10, 128):
        stroke = 4 + k / 8
        t = c(stroke)
        if t > 33.6:
            break
        q = S.chord(t)
        v = float(scene.curve([(14, .16), (18, .26), (22.7, .4), (23.1, .3), (24.4, .4), (25.5, .6), (27.6, .96), (28.8, .8), (30.5, .56), (33.4, .1)])(t))
        bows.append((t, [q[1] + 12, q[2], q[1] + 12, q[-1]][k % 4], .11, v + (.08 if k % 8 == 0 else 0)))
        if c(10) <= t < OUT - .1:
            bows.append((t + c(.0625) - c(0), q[2 + k % 2], .08, v - .1))
    return {"cello_song": out, "motor": S.short(motor, bows)}


def horns():
    parts = [(c(3, 1), c(4), ["E3", "A3"], .4, .86, .5, .05), (c(4), FIRST, ["D3", "A3", "F#4"], .95, .7, .05, .1), (FIRST, c(5, 1.5), ["Eb3", "A2"], .9, .5, .03, .3), (c(5, 1.5), c(6), ["D3", "A2"], .5, .3, .1, .4), (c(6), c(6, 1.5), ["Eb3", "Bb2"], .44, .4, .1, .2), (c(6, 1.5), c(6, 3), ["D3", "A2"], .4, .24, .1, .5),
             (c(8, 3), c(9), ["E3", "A3"], .3, .5, .2, .2), (c(9, 2), c(10), ["Eb3", "Bb2"], .3, .56, .2, .1), (c(10), c(10, 1), ["F3", "Bb3"], .7, .74, .05, .06), (c(10, 1), c(10, 2), ["G3", "Bb3"], .76, .82, .05, .06), (c(10, 2), OUT, ["A3", "C#4"], .84, .98, .05, .05), (OUT, 30.4, ["D3", "A3", "D4"], 1, .4, .03, 1.2)]
    return {"horns": S.chorale(S.blank(), "horns", parts, -.15)}


CALLS = [(c(4) + .08, [("B4", 1.05), ("D5", .9)], .86, "near"), (OUT + .1, [("E5", 1.6), ("C5", .8), ("D5", 1.7)], .95, "near")]


def singer():
    return S.man(CALLS)


def air():
    return S.clouds([(0, c(0) + .3, ["D5", "A4"], .36, 1, .8), (c(0), c(1, 1.5), ["F5", "D5"], .4, .8, .4), (c(1, 1.5) - .1, c(3, 1), ["F#5", "A5"], .52, .6, .4), (c(3, 1), c(4), ["E5", "A5"], .5, .4, .1), (c(4), FIRST, ["F#5", "D6"], .62, .06, .12), (FIRST, c(6, 3), ["Eb5", "A4"], .42, .1, .8),
                     (c(6, 3), c(7, 3), ["D5", "F5"], .4, .6, .4), (c(7, 3), c(8, 3), ["D5", "Bb4"], .42, .4, .3), (c(8, 3), c(9), ["E5", "G5"], .44, .3, .2), (c(9), c(10), ["D5", "A4"], .34, .4, .3), (c(10), OUT, ["F5", "D5"], .5, .2, .1), (OUT, 33, ["A5", "D5"], .56, .05, 2.4)])


def crowd():
    return S.crowd([(c(3, 1), c(4), ["E3", "A3", "C#4"], "oo", .5, 1.0, .08), (c(4), FIRST, ["F#3", "A3", "D4"], "ah", .8, .06, .14), (FIRST, c(6), ["Eb3", "A3"], "uh", .56, .1, 1.2), (c(7, 3), c(9), ["D3", "G3"], "uh", .4, 1.2, .4),
                    (c(10), c(10, 1), ["F3", "Bb3", "D4"], "ah", .6, .2, .1), (c(10, 1), c(10, 2), ["G3", "Bb3", "D4"], "ah", .68, .1, .1), (c(10, 2), OUT, ["A3", "C#4", "E4"], "ah", .78, .1, .06), (OUT, 30.6, ["D3", "A3", "D4"], "ah", .9, .04, 1.8)])


def drums():
    hits = [(c(k), [.3, .3, .34, .36, .86, .5, .42, .42, .44, .56, .7, 1][k]) for k in range(12)]
    hits += [(FIRST, .86), (c(3, 2), .4), (c(3, 3), .54), (c(10, 1), .72), (c(10, 2), .78), (c(10, 3), .84), (c(10, 3.5), .8)]
    hits += [(c(11 + k / 2), v) for k, v in ((1, .6), (2, .54), (3, .46), (4, .36))]
    return S.drums(hits, [(c(4), -6), (OUT, -3)])


PLAYED = {"piano": piano, "singer": singer, "beds": S.beds, "violins": violins, "cellos": cellos, "horns": horns, "box": box, "clock": clock, "air": air, "crowd": crowd, "drums": drums}
DESK = scene.desk_with(without=("pluck", "voice_far"), box=-34)
DESK["clock"] = (-25, 90, (2500, -2), .5, .7, .8)
SCORE = desk.Score(S.name, LENGTH, PLAYED, DESK, S.silent, scene.GIVE_WAY)
LEVEL = [(0, 3), (5.5, 3), (9.6, 2.5), (11.6, -1), (13.6, -1.5), (14, 1.5), (18, 2.5), (22.8, 2), (25.2, 1), (26.2, -1.5), (27.7, -1.5), (28.6, -2.5), (30.5, 0), (LENGTH, 1)]

if __name__ == "__main__":
    SCORE.main(scene.levelled(LEVEL))
