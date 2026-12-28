"""One of Them Knows: a power wakes, and the Endborn feel it (newworld/FeltGeometry, client/newworld/FeltFilm; Volume Two, Chapter One). D, with an E flat leaning on it.

    py -3 -I tools/music/one_of_them_knows.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/one_of_them_knows.wav and .mp3. The clock is the film's own, seconds from its first tick.

NOTHING IS PLAYED UNTIL EVERY HEAD COMES ROUND (FEELS). For three seconds nobody in that hall moves, and there is only its own hum. Then all of it at once, and what they have felt: the man, from very
far off, once. He has the Endborn's own two notes, a half step down, but a fifth above theirs.

The First doesn't look up, and has its two notes (the_landing.py), one to each word: "Too", "late". They are there again as it looks. And "One of them knows" is the great tune (what_the_sky_let_go.py),
its first bar, going up out of the low strings, because that is who it is talking about. It would come home on the next note. The black comes there instead, with a low D under it that rings on while
their own eyes open.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import scene  # noqa: E402
from scene import P, desk  # noqa: E402

FEELS, BESIDE, SAYS, LOOKS, KNOWS, CUT, FILM_ENDS = 3.1, 4.4, 5.0, 6.4, 6.8, 9.0, 9.4
LENGTH = 14.0
LATE = 5.7                                                                     # its second word
HALF = (CUT - KNOWS) / 4

CHORDS = [
    (FEELS, "D1", ["D2", "A2"], ["F3", "A3"]), (SAYS, "D1", ["D2", "Bb2"], ["Eb3", "G3"]), (LATE, "D1", ["D2", "A2"], ["F3", "A3"]), (LOOKS, "D1", ["D2", "Bb2"], ["Eb3", "G3"]),
    (KNOWS, "Bb1", ["Bb2", "F3"], ["Bb3", "D4"]), (KNOWS + 2 * HALF, "A1", ["A2", "E3"], ["A3", "E4"]), (CUT, "D1", ["D2", "A2"], [None, None]),
]
SWELL = [(0, 0), (FEELS - .02, 0), (FEELS, .9), (3.6, .74), (4.6, .5), (5.0, .56), (6.4, .56), (6.8, .7), (8.0, .84), (8.9, 1), (9.1, .9), (10, .5), (12, .2), (LENGTH, 0)]

TWO = [(SAYS, "Eb3", LATE - SAYS), (LATE, "D3", LOOKS - LATE), (LOOKS, "Eb3", KNOWS - LOOKS)]
# The great tune's first bar.
GREAT = [(LOOKS, "A4", KNOWS - LOOKS), (KNOWS, "F5", 2 * HALF), (KNOWS + 2 * HALF, "E5", HALF), (KNOWS + 3 * HALF, "D5", HALF)]


def melody():
    return [(t, P.midi(n), s) for t, n, s in TWO + GREAT]


S = scene.Scene("one_of_them_knows", LENGTH, CHORDS, SWELL, 223)
harmony = S.harmony


def down(notes):
    return [(t, P.midi(n) - 12, s) for t, n, s in notes]


def piano():
    hands = [(FEELS, n, 3, v) for n, v in (("D1", .96), ("D2", .84), ("A2", .6), ("F3", .5))]
    hands += [(SAYS, "D1", 1, .6), (SAYS, "Eb2", .8, .56), (LATE, "D1", 1, .56), (LATE, "D2", .9, .5), (LOOKS, "D1", .6, .6), (LOOKS, "Eb2", .5, .56)]
    for k in range(8):
        q = S.chord(KNOWS + HALF * k / 2)
        hands.append((KNOWS + HALF * k / 2, [q[0], q[2], q[1], q[2]][k % 4], .5, .58 + .04 * k))
    hands += [(CUT, "D1", 5, 1), (CUT, "D2", 5, .86), (CUT, "A2", 4, .5)]
    return S.keys([(t, n, s + .3, .46 + .06 * k) for k, (t, n, s) in enumerate(GREAT)], hands)


def bells():
    return S.struck([], [(FEELS, "D6", .56), (FEELS, "A5", .4), (KNOWS, "D6", .4)])


def violins():
    out, light = S.blank(), S.blank()
    up = [(6.4, .4), (6.8, .56), (8, .76), (8.95, 1)]
    S.section(out, "violins", GREAT, up, -.35, attack=.08, overlap=.16, first=.12, last=.1)
    S.section(out, "violins", down(GREAT), up, .35, attack=.08, overlap=.16, first=.12, last=.1)
    S.section(out, "violas", [(KNOWS, "D4", 2 * HALF), (KNOWS + 2 * HALF, "A4", 2 * HALF)], up, .1, attack=.1, overlap=.2, first=.1, last=.1)
    # What the hall goes on hearing.
    S.section(light, "violins", [(FEELS, "A5", 3.3)], [(3.1, .5), (4.4, .34), (6.4, .3)], -.2, attack=.04, overlap=.3, first=.03, last=.5)
    return {"violins": out, "light": light}


def cellos():
    out, motor = S.blank(), S.blank()
    S.section(out, "cellos", [(FEELS, "D3", SAYS - FEELS)] + TWO + [(KNOWS, "Bb2", 2 * HALF), (KNOWS + 2 * HALF, "C#3", 2 * HALF), (CUT, "D3", 1.6)], [(3.1, .9), (4.4, .5), (5, .6), (6.4, .6), (6.8, .66), (8.9, 1), (9.2, .8), (10.6, .16)], .2, attack=.05, overlap=.14, first=.03, last=1.4)
    bows = []
    for k in range(16):
        t = KNOWS + HALF * k / 4
        q = S.chord(t)
        bows.append((t, [q[1] + 12, q[2], q[-1], q[2]][k % 4], .1, .4 + .034 * k + (.06 if k % 4 == 0 else 0)))
    return {"cello_song": out, "motor": S.short(motor, bows)}


def horns():
    parts = [(FEELS, BESIDE + .2, ["D3", "A3"], .96, .4, .03, .4), (SAYS, LATE, ["Eb3", "Bb2"], .7, .54, .05, .1), (LATE, LOOKS, ["D3", "A2"], .6, .4, .06, .1), (LOOKS, KNOWS, ["Eb3", "Bb2"], .66, .7, .05, .05),
             (KNOWS, KNOWS + 2 * HALF, ["F3", "Bb3"], .7, .8, .05, .06), (KNOWS + 2 * HALF, CUT, ["E3", "A3"], .82, 1, .05, .06), (CUT, 10.4, ["D3", "A2"], 1, .26, .03, 1.8)]
    return {"horns": S.chorale(S.blank(), "horns", parts, -.15)}


CALLS = [(FEELS + .1, [("Bb4", 1.0), ("A4", .8)], .8, "far")]


def singer():
    return S.man(CALLS)


def air():
    return S.clouds([(FEELS, SAYS, ["A5", "D5"], .6, .03, .5), (SAYS, KNOWS, ["D5", "G5"], .44, .3, .2), (KNOWS, CUT, ["D5", "A5"], .54, .2, .1), (CUT, 12, ["D5", "A4"], .46, .06, 2)])


def crowd():
    return S.crowd([(FEELS, SAYS, ["D3", "A3", "D4"], "ah", .8, .03, .6), (SAYS, KNOWS, ["D3", "Eb3"], "uh", .5, .1, .1), (KNOWS, KNOWS + 2 * HALF, ["F3", "Bb3", "D4"], "ah", .66, .1, .08), (KNOWS + 2 * HALF, CUT, ["E3", "A3", "C#4"], "ah", .84, .08, .06), (CUT, 10.6, ["D3", "A3"], "uh", .7, .04, 1.8)])


def drums():
    return S.drums([(FEELS, .96), (SAYS, .56), (LATE, .5), (LOOKS, .6), (KNOWS, .66), (KNOWS + HALF, .56), (KNOWS + 2 * HALF, .74), (KNOWS + 3 * HALF, .8), (CUT, 1)], [(CUT, -8)])


PLAYED = {"piano": piano, "singer": singer, "beds": S.beds, "violins": violins, "cellos": cellos, "horns": horns, "bells": bells, "air": air, "crowd": crowd, "drums": drums}
DESK = scene.desk_with(without=("pluck", "box", "voice"), light=-31)
SCORE = desk.Score(S.name, LENGTH, PLAYED, DESK, S.silent, scene.GIVE_WAY)
LEVEL = [(0, 0), (3.1, -1), (4.6, 1), (6.4, 1), (8.9, -1.5), (9.5, -1), (LENGTH, 0)]

if __name__ == "__main__":
    SCORE.main(scene.levelled(LEVEL))
