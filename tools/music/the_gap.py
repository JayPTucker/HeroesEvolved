"""The Gap: her door, the shard, and the shield round the whole Earth, which doesn't hold (reborn/LastNightGeometry.Holds, client/reborn/LastNightFilm; Volume Two,
Chapter Two). G and D major for the two who had supper on, and then D with nothing in the middle of it.

    py -3 -I tools/music/the_gap.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/the_gap.wav and .mp3. The clock is the film's own, seconds from its first tick.

ONE PICTURE runs through the film and nobody says so, two people with their arms held out and a gap between them, and the music has it too: A FIFTH, D and A, without the third
between them that would say whether it is major or minor.

Lily's light is that third, as it was in up_you_get.py: an F sharp. "She's been holding it up by herself": it comes in as he looks up (LILY) and is held for sixteen seconds, and every
chord there is hangs from it, seven of them; and when the floor goes from under him, it is all that is left. Then the two take over, and it can let go.

The two are one line each, his to the left and hers to the right (Aurora has the violins). They set out a fifth apart and go up as their beams do, his over the top and hers from below, and
where the two beams become one light (MEET) they are one note. From there they are one line, which goes round the Earth and is back on that note, an octave up, as it closes (CLOSED). When their
hands don't reach, they are a G and an E, and the F between them isn't played; that is where it tears.

And something hangs down out of the gap, and it is that F, on bowed metal. It is the first note of Claire's own tune (the_name_on_the_sign.py), and when the lens finds her the
piano has it as well. "...I didn't see anything", and it is gone.

As the mirror bursts, her light is there once more. Then the flare lets go of the Earth, and slides off, and slows down, and stands there (SPACE, STANDS): the bass goes down as the violins go
up, away from each other, and the violins have three steps to go to that F sharp again. D, E, and it is an F. "No. It's only further off." It isn't home, and it doesn't go away: it is still there,
thin and high, over the night. (Peter's two low notes there are the ones he had when he said that he hadn't seen anything.)

The night has the great tune (what_the_sky_let_go.py) with its thirds left out, and the candle is what is in the gap: an F sharp, on the box, until it goes dark.

The pulse is .675 s from where it rises (BEATS); nearly every picture falls on it. The man calls near for the shard, as the two of them are one, and as it bursts, and far off for the night.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import scene  # noqa: E402
from scene import P, desk  # noqa: E402

RADIO, EAT, PLATE, SUPPER, LOOK, LILY, STEPS, IN, OUT, SHARD, FALLS, CAUGHT, LAID, TWO = 3.1, 5.6, 8.1, 9.5, 12.3, 16.2, 20.2, 21.8, 23.5, 25.6, 27.0, 29.0, 31.2, 33.0
RISES, ROUND, MEET, CLOSED, BREAKS, HANDS, TEARS, SAID, LEANS, SHE, HE, NOTHING, PUSH, BURSTS = 35.3, 38.0, 39.3, 43.4, 44.2, 47.6, 50.3, 51.7, 54.3, 55.8, 58.8, 60.5, 63.1, 65.0
SLIDES, SPACE, GONE, STANDS, NO, NIGHT, KNEES, CANDLE, BLACK, FILM_ENDS = 65.9, 66.9, 67.6, 69.6, 69.8, 72.3, 75.3, 78.9, 82.9, 83.8
LENGTH = 90.2
# The pulse: which beat falls on which second.
BEATS = scene.curve([(-4, 32.6), (0, RISES), (4, ROUND), (8, 40.7), (12, CLOSED), (13, BREAKS), (18, HANDS), (22, TEARS), (28, LEANS), (36, 59.8), (41, PUSH), (44, BURSTS)])


def b(beat):
    return float(BEATS(beat))


CHORDS = [
    (0, "D1", ["D2", "A2"], ["Eb3", None]), (1.55, "D1", ["D2", "Bb2"], ["Eb3", "G3"]),
    (RADIO, "G1", ["G2", "D3"], ["B3", "D4"]), (EAT, "C2", ["C3", "G3"], ["B3", "E4"]), (PLATE, "B1", ["B2", "D3"], ["G3", "D4"]), (SUPPER, "E1", ["E2", "B2"], ["G3", "D4"]), (11.0, "C2", ["C3", "G3"], ["E4", "G4"]), (LOOK, "A1", ["A2", "E3"], ["G3", "C#4"]),
    (LILY, "D1", ["D2", "A2"], ["F#3", "D4"]), (18.2, "B1", ["B2", "F#3"], ["B3", "D4"]), (19.3, "E1", ["E2", "B2"], ["G3", "D4"]), (20.7, "A1", ["A2", "E3"], ["G3", "C#4"]), (IN, "C1", ["C2", "G2"], ["Bb3", "E4"]), (OUT, "B1", ["B2", "F#3"], ["B3", "D4"]), (SHARD, "G1", ["G2", "D3"], ["B3", "D4"]),
    (FALLS, None, [None, None], [None, "F#4"]), (CAUGHT, "G1", ["G2", "D3"], ["B3", "D4"]), (LAID, "D1", ["D2", "A2"], ["F#3", "D4"]),
    (TWO, "D1", ["D2", "A2"], [None, None]), (b(0), "D1", ["D2", "A2"], [None, "D4"]), (b(2), "C1", ["C2", "G2"], [None, "D4"]),
    (b(4), "Bb1", ["Bb2", "F3"], ["D4", "F4"]), (b(8), "G1", ["G2", "D3"], ["Bb3", "D4"]), (b(11), "A1", ["A2", "E3"], ["C#4", "E4"]), (b(12), "D1", ["D2", "A2"], ["A3", "D4"]),
    (b(13), "Bb1", ["Bb2", "F3"], ["D4", "F4"]), (b(15), "F1", ["F2", "C3"], ["A3", "C4"]), (b(17), "C2", ["C3", "G3"], ["C4", "E4"]), (b(18), "G1", ["G2", "D3"], ["Bb3", "D4"]), (b(20), "A1", ["A2", "E3"], ["A3", "E4"]),
    (TEARS, "D1", ["D2", "A2"], [None, None]), (LEANS, "D1", ["D2", "A2"], [None, "D4"]), (SHE, "Bb1", ["Bb2", "F3"], ["A3", "D4"]), (57.7, "G1", ["G2", "D3"], ["Bb3", "D4"]), (HE, "A1", ["A2", "D3"], [None, "D4"]), (60.1, "A1", ["A2", "E3"], ["G3", "D4"]), (NOTHING, "A1", ["A2", "E3"], ["G3", "C#4"]), (61.8, "A1", ["A2", "E3"], ["A3", "C#4"]),
    (PUSH, "Bb1", ["Bb2", "F3"], ["D4", "F4"]), (b(42.5), "C2", ["C3", "G3"], ["E4", "G4"]), (BURSTS, "D1", ["D2", "A2"], ["D4", "F#4"]),
    (SPACE, "C2", ["C3", "G3"], ["D4", "G4"]), (68.25, "C2", ["C3", "G3"], ["D4", "E4"]), (STANDS, "Bb1", ["Bb2", "F3"], ["A3", "D4"]), (71.0, "Bb1", ["Bb2", "E3"], ["A3", "D4"]),
    (NIGHT, "D1", ["D2", "A2"], ["A3", "D4"]), (KNEES + .5, "G1", ["G2", "D3"], ["A3", "D4"]), (77.9, "A1", ["A2", "E3"], ["A3", "D4"]), (CANDLE, "D1", ["D2", "A2"], [None, None]),
]
SWELL = [(0, .52), (2.7, .42), (3.2, .3), (8, .3), (12.2, .34), (14.6, .5), (16, .72), (16.5, .74), (18.2, .56), (20.2, .46), (21.8, .44), (23.3, .78), (23.7, .8), (25.4, .5), (26.9, .54), (27.1, .34), (28.8, .34), (29.1, .6), (31.2, .42), (33, .32), (35.2, .54), (38, .74), (40.7, .82), (43.3, .98),
         (44.2, 1), (47.3, .84), (47.7, .54), (50.1, .74), (50.4, .94), (51.4, .5), (54.3, .32), (58.8, .36), (60.5, .3), (62, .42), (63.1, .68), (64.8, .98), (65.1, 1), (66.7, .8), (68.2, .66), (69.7, .66), (71.4, .46), (72.4, .4), (75.3, .32), (78.9, .28), (82.7, .24), (86.2, .14), (LENGTH, 0)]

# Before he looks up: supper's own tune, and then a climb that has to be let go of. (second, note, seconds, weight)
SUPPERS = [(RADIO + .1, "D5", 1.2, -.06), (4.35, "B4", 1.1, -.08), (EAT, "E5", 1.25, -.06), (6.85, "B4", 1.1, -.1), (PLATE + .3, "D5", .7, .02), (9.1, "B4", .45, 0), (SUPPER + .05, "G4", .55, 0), (10.1, "A4", .45, 0), (10.55, "B4", .45, .02), (11.0, "C5", 1.2, .04)]
CLIMB = [(LOOK, "A4", .65, 0), (12.95, "B4", .65, .02), (13.6, "C#5", .65, .05), (14.25, "E5", 1.9, .08)]
# Lily's tune, all of it, under her own light: it is waiting on its last note but one as the hand goes in, and gets home as the shard comes out.
LILYS = [(LILY + .4, "A4", .9, .04), (17.5, "F#4", .45, 0), (17.95, "D4", .45, 0), (18.4, "E4", .45, 0), (18.85, "F#4", .45, .02), (19.3, "G4", .85, .04), (STEPS, "E4", .5, .02), (20.7, "B3", .45, 0), (21.15, "C#4", .6, .02), (OUT, "D4", 1.8, .16)]
# The two of them, by beats: his to the left, over the top; hers to the right, from below; and one note.
LEFT = [(0, "A4", 1), (1, "C5", 1), (2, "D5", 1), (3, "E5", 1), (4, "F5", 1), (5, "E5", 1)]
RIGHT = [(0, "D4", 1), (1, "E4", 1), (2, "G4", 1), (3, "A4", 1), (4, "Bb4", 1), (5, "C5", 1)]
# And one line, round the Earth.
ONE = [(6, "D5", 2), (8, "G5", 1), (9, "Bb5", 1), (10, "A5", 1), (11, "C#6", 1), (12, "D6", 1)]
# The flare breaks on it: the great tune's top, everyone. And their hands.
TOP = [(13, "Bb5", 2), (15, "A5", 1.5), (16.5, "F5", .5), (17, "E5", 1)]
REACH = [(18, "Bb5", 1), (19, "A5", 1), (20, "G5", 2)], [(18, "C5", 1), (19, "D5", 1), (20, "E5", 2)]
# And what is left of them: apart again.
APART = [(TEARS, "A5", 3.6)], [(TEARS, "D5", 3.6)]
HERS = [(55.5, "A4", .4, -.06), (55.9, "F5", 2.6, .02)]
KNOWS = [(HE + .1, "F3", 1.2), (60.1, "E3", 1.2)]
# The night: the great tune, and where it has a third it has nothing. The candle has the last of those places.
AFTER = [(NIGHT + .1, "A4", 1.6, 0), (74.4, "E5", .7, -.02), (75.1, "D5", .75, -.04), (75.85, "A4", 1.9, -.06), (78.0, "A4", .8, -.06), (80.3, "E5", .75, -.08), (81.05, "D5", 3, -.08)]
# It lets go, and goes, and stands there: three steps up, and the last is half a step short.
FURTHER = [(BURSTS, "A5", 1.1), (66.1, "B5", .8), (SPACE, "D6", 1.35), (68.25, "E6", 1.35), (STANDS, "F6", 7.6)]
TELLS = [(NO, "F3", 1.2), (71.0, "E3", 1.3)]
LIT = [(CANDLE, "F#4", 3.6)]


def tune():
    return SUPPERS + CLIMB + LILYS


def melody():
    out = [(t, P.midi(n), s) for t, n, s, _ in tune() + HERS + AFTER]
    out += [(b(k), P.midi(n), b(k + s) - b(k)) for line in (LEFT, RIGHT, ONE, TOP) + REACH for k, n, s in line]
    return out + [(LILY, P.midi("F#5"), TWO - LILY)] + [(t, P.midi(n), s) for t, n, s in KNOWS + FURTHER + TELLS]


S = scene.Scene("the_gap", LENGTH, CHORDS, SWELL, 174)
harmony = S.harmony


def beats(line):
    return [(b(k), n, b(k + s) - b(k)) for k, n, s in line]


def piano():
    lead = [(t, n, s + .8, .43 + w) for t, n, s, w in tune() + HERS + AFTER]
    lead += [(t, P.midi(n) + 12, s + .6, .42 + w) for t, n, s, w in LILYS if t > 17]
    lead += [(t, n, s + .4, .5 + (.1 if t >= b(12) else 0)) for t, n, s in beats(LEFT[4:] + ONE + TOP + REACH[0])] + [(t, P.midi(n) - 12, s + .4, .52) for t, n, s in beats(TOP)]
    # He goes over; and nothing is under him.
    lead += [(FALLS + .1 + .2 * k, n, 1.6, .4 - .015 * k) for k, n in enumerate(["F#6", "D6", "B5", "A5", "F#5", "D5", "B4", "A4", "F#4"])]
    lead += [(TEARS, "A5", 3, .6), (TEARS, "D5", 3, .58), (BURSTS, "F#5", 3, .72), (BURSTS, "A5", 3, .7), (66.1, "B5", 2, .56), (SPACE, "D6", 2.4, .56), (68.25, "E6", 2.4, .52), (STANDS, "F6", 4, .54), (STANDS, "F5", 4, .46)]
    # "Is it gone?"
    lead += [(GONE, "D5", .8, .36), (GONE + .65, "E5", 1.3, .36)]
    hands = [(0, "D1", 3, .6), (0, "D2", 3, .5), (1.55, "D2", 2, .4), (RADIO, "G2", 3, .36), (RADIO, "D3", 3, .3), (EAT, "C2", 3, .36), (EAT + .3, "G2", 2.4, .3), (PLATE, "B1", 2, .36), (SUPPER, "E2", 2, .36), (11.0, "C2", 2, .38), (LOOK, "A1", 4, .42), (13.6, "E2", 2, .38), (14.25, "A2", 2, .42),
             (LILY, "D1", 5, .68), (LILY, "D2", 5, .6), (18.2, "B1", 3, .46), (19.3, "E1", 2, .44), (20.7, "A1", 1.6, .44), (IN, "C2", 2.6, .46), (OUT, "B1", 4, .74), (OUT, "B2", 4, .64), (SHARD, "G1", 2, .44), (CAUGHT, "G1", 4, .62), (CAUGHT, "G2", 4, .52), (LAID, "D2", 3, .42), (TWO, "D1", 3, .4)]
    for k in range(0, 23):                                                     # a low note to a beat, and its fifth between
        q = S.chord(b(k))
        v = .4 + .014 * min(k, 14)
        if k in (12, 13, 15, 18, 20) or k % 2 == 0:
            hands += [(b(k), q[0], 1.5, v + .1), (b(k), q[0] + 12, 1.5, v + .04)]
        else:
            hands.append((b(k), q[2], 1, v))
        if 4 <= k < 18 and k != 12:
            hands.append((b(k + .5), q[-1], .7, v - .04))
    hands += [(TEARS, "D1", 5, .84), (TEARS, "D2", 5, .74), (SAID, "D2", 3, .34), (LEANS, "D1", 4, .34), (SHE, "Bb1", 3, .34), (57.7, "G1", 3, .32), (HE, "A1", 4, .34), (61.8, "A1", 2, .42), (PUSH, "Bb1", 2, .66), (b(42.5), "C2", 2, .7)]
    hands += [(BURSTS, "D1", 6, .88), (BURSTS, "D2", 6, .8), (SPACE, "C2", 3, .56), (SPACE + .68, "G2", 2, .4), (68.25, "C2", 2, .44), (STANDS, "Bb1", 4, .6), (STANDS, "Bb2", 4, .5), (NIGHT, "D1", 5, .46), (NIGHT + .7, "A2", 4, .34), (KNEES + .5, "G1", 4, .38), (77.9, "A1", 2.5, .34), (CANDLE, "D2", 5, .32), (CANDLE + .7, "A2", 4, .26), (BLACK, "D1", 7, .44), (BLACK, "A1", 7, .3)]
    return S.keys(lead, hands)


def box():
    ring = [(t, n, .2 + w) for t, n, _, w in SUPPERS[4:]] + [(t, n, .42 + w) for t, n, _, w in LILYS]
    ring += [(CANDLE, "F#4", .5), (CANDLE + 1.4, "F#4", .4), (CANDLE + 2.8, "F#4", .32)]
    stars = [(NIGHT + .1, "A5", .34), (73.7, "D6", .28), (74.6, "E6", .24), (75.9, "D6", .28), (77.0, "A5", .24), (78.0, "E6", .2)]
    return S.struck(ring, [(LILY, "F#5", .44), (18.2, "D6", .3), (OUT, "F#5", .46), (LAID, "A5", .26), (b(6), "D6", .5), (CLOSED, "D6", .56), (BURSTS, "F#6", .6), (STANDS, "F6", .34)] + stars + [(CANDLE, "F#5", .3)])


def violins():
    out, light = S.blank(), S.blank()
    S.section(out, "violins", [(t, n, s) for t, n, s, _ in CLIMB], [(LOOK, .22), (14.2, .48), (16.1, .84)], -.25, attack=.2, overlap=.3, first=.9, last=.5)
    S.section(out, "violas", [(t, P.midi(n) - 12, s) for t, n, s, _ in CLIMB], [(LOOK, .22), (14.2, .48), (16.1, .8)], .1, attack=.2, overlap=.3, first=.9, last=.5)
    # The one note, and what hangs from it.
    S.section(light, "violins", [(LILY, "F#5", TWO - LILY)], [(LILY, .84), (17.4, .66), (20, .46), (21.8, .5), (23.4, .84), (24.6, .56), (26.9, .62), (28.8, .56), (29.4, .44), (31.2, .34), (33, .12)], -.1, first=.25, last=1.8)
    P.cloud(light, LILY, TWO - LILY - 1, ["F#6"], "violins", .4, .3, 3, .4, 4600, seed=1741)
    S.section(out, "violas", [(IN, "Bb3", .57), (IN + .57, "C4", .57), (IN + 1.14, "C#4", .56), (OUT, "D4", 2)], [(IN, .3), (OUT - .1, .84), (24.6, .5), (25.6, .3)], .1, attack=.06, overlap=.14, first=.3, last=1)
    # The two of them.
    two = [(TWO, .16), (35.2, .42), (38, .74), (40.7, .78), (43.3, .96), (44.2, 1), (47.4, .84), (47.7, .56), (50.1, .84), (50.4, .96), (51.6, .5), (54, .16)]
    S.section(out, "violins", [(TWO, "A4", RISES - TWO)] + beats(LEFT + ONE), two, -.6, attack=.12, overlap=.24, first=1.6, last=.6)
    S.section(out, "violas", [(TWO + .4, "D4", RISES - TWO - .4)] + beats(RIGHT) + [(t, P.midi(n) - 12, s) for t, n, s in beats(ONE)], two, .6, attack=.12, overlap=.24, first=1.6, last=.6)
    S.section(out, "violins", beats(ONE), two, .55, attack=.12, overlap=.24, first=.4, last=.6)
    S.section(out, "violins", [(b(12), "D6", b(13) - b(12))] + beats(TOP + REACH[0]) + APART[0], two, -.45, attack=.1, overlap=.2, first=.1, last=2.6)
    S.section(out, "violas", [(t, P.midi(n) - 12, s) for t, n, s in beats(TOP)] + beats(REACH[1]) + APART[1], two, .45, attack=.1, overlap=.2, first=.1, last=2.6)
    # The masts give what they have.
    S.section(out, "violins", [(62, "A4", 1.1), (PUSH, "D5", .63), (b(42), "F5", .32), (b(42.5), "G5", .5), (b(43.25), "C6", .5)], [(62, .2), (PUSH, .6), (64.9, .98)], -.25, attack=.08, overlap=.14, first=.6, last=.2)
    S.section(out, "violins", FURTHER[:4], [(BURSTS, 1), (SPACE, .8), (68.2, .64), (69.6, .66)], -.25, attack=.14, overlap=.3, first=.06, last=.5)
    S.section(out, "violins", FURTHER[4:], [(STANDS, .62), (71, .44), (NIGHT, .24), (75, .16), (77.2, .06)], -.25, attack=.3, overlap=.3, first=.25, last=1.6)
    S.section(out, "violins", [(BURSTS, "F#5", 1.9), (SPACE, "G5", 1.35), (68.25, "C6", 1.35), (STANDS, "D6", 2.4)], [(BURSTS, 1), (SPACE, .74), (69.6, .56), (72, .16)], .3, attack=.14, overlap=.3, first=.06, last=1.6)
    S.section(out, "violas", [(KNEES + .5, "A4", 2), (77.9, "E4", 1), (CANDLE, "D4", 4.4)], [(75.7, .16), (78.7, .2), (81.7, .14), (83.7, .05)], .1, attack=.5, overlap=.6, first=1.2, last=2.6)
    return {"violins": out, "light": light}


def hangs():
    """What hangs down out of the gap: an F, bowed on metal, and it leans."""
    out = S.blank()
    P.cloud(out, TEARS + 1, NOTHING - TEARS - 1, ["F5"], "vibes_bowed", .62, 2.6, .5, .5, 5000, seed=1745)
    P.cloud(out, LEANS, NOTHING - LEANS, ["F4"], "vibes_bowed", .5, 1.2, .5, .5, 4000, seed=1746)
    return {"glass": scene.bend(out, [(TEARS, 0), (LEANS, 0), (LEANS + .8, -.45), (SHE, 0), (NOTHING, 0)])}


def cellos():
    out, motor = S.blank(), S.blank()
    # At her door: one hand, and the other.
    S.section(out, "cellos", [(0, "Eb3", .7), (.7, "D3", .85), (1.55, "Eb3", .75), (2.3, "D3", .8)], [(0, .6), (2.4, .5), (3, .2)], .2, attack=.2, overlap=.3, first=.1, last=.8)
    S.section(out, "cellos", [(t, P.midi(n) - 12 if t < STEPS - 1 or t > 23 else n, s) for t, n, s, _ in LILYS], [(LILY, .5), (19.3, .5), (21.2, .4), (OUT, .8), (25, .4)], .2, attack=.14, overlap=.24, first=.4, last=.8)
    S.section(out, "cellos", [(CAUGHT, "B3", 1.1), (30.1, "A3", .55), (30.65, "G3", .55), (LAID, "F#3", 1.6)], [(CAUGHT, .6), (31.2, .4), (32.6, .16)], .2, attack=.18, overlap=.28, first=.1, last=1.4)
    S.section(out, "cellos", beats([(k, P.midi(n) - 12, s) for k, n, s in RIGHT[4:]] + [(k, P.midi(n) - 24, s) for k, n, s in ONE]), [(38, .7), (43.4, .95)], .3, attack=.12, overlap=.22, first=.3, last=.4)
    S.section(out, "cellos", beats([(13, "D4", 2), (15, "C4", 1.5), (16.5, "A3", .5), (17, "G3", 1), (18, "Bb3", 2), (20, "A3", 2)]) + [(TEARS, "D3", 2.6)], [(44.2, .94), (47.4, .8), (47.8, .56), (50.3, .92), (52.6, .3)], .25, attack=.12, overlap=.22, first=.1, last=1.8)
    S.section(out, "cellos", KNOWS, [(HE, .3), (60, .34), (61.3, .16)], .2, attack=.3, overlap=.4, first=.5, last=.7)
    S.section(out, "cellos", [(61.8, "A3", 1.3), (PUSH, "Bb3", 1), (b(42.5), "C4", .95), (BURSTS, "D4", 1.9), (SPACE, "C4", 1.35), (68.25, "G3", 1.4)] + TELLS + [(NIGHT, "A3", 3)], [(61.8, .3), (PUSH, .6), (65, .98), (66.9, .7), (69.5, .4), (69.9, .5), (72, .4), (75.3, .12)], .2, attack=.12, overlap=.24, first=.6, last=2)
    bows = []
    for k in range(0, 48):                                                     # two bows to a beat, from where it rises to where it closes; four, out in space
        beat = k / 2
        if beat >= 22:
            break
        q, t = S.chord(b(beat)), b(beat)
        v = float(scene.curve([(0, .3), (4, .54), (12, .84), (13, .9), (17.8, .8), (18, .4), (21.9, .84)])(beat))
        bows.append((t, [q[1] + 12, q[2], q[-1], q[2]][k % 4], .14, v + (.1 if k % 4 == 0 else 0)))
        if beat >= 4:
            bows.append((b(beat + .25), q[2 + k % 2], .1, v - .08))
    for k in range(16):                                                        # their hands: nothing but a pulse; the push: all of it
        t = 62.0 + (BURSTS - 62.0) * k / 16
        q = S.chord(t)
        bows.append((t, [q[1] + 12, q[2], q[-1], q[2]][k % 4], .11, .3 + .042 * k))
    t, step = BURSTS, .27                                                      # and it slows down, and stands there
    for k in range(17):
        q = S.chord(t)
        bows.append((t, [q[1] + 12, q[2], q[-1], q[2]][k % 4], .13, max(.12, .86 - .045 * k)))
        t += step
        if t > SPACE - .1:
            step *= 1.18
        if t > STANDS - .1:
            break
    return {"cello_song": out, "motor": S.short(motor, bows)}


def horns():
    parts = [(LILY, 18.2, ["D3", "A3"], .7, .4, .15, .8), (OUT, 25.4, ["B2", "F#3"], .74, .34, .06, 1), (CAUGHT, 31, ["G2", "D3"], .56, .3, .12, 1),
             (b(2), b(4), ["C3", "G3"], .4, .6, .4, .15), (b(4), b(8), ["D3", "F3"], .66, .66, .1, .2), (b(8), b(11), ["D3", "Bb3"], .7, .78, .1, .12), (b(11), b(12), ["E3", "A3"], .8, .9, .08, .1), (b(12), b(13), ["D3", "D4"], .95, .9, .05, .1),
             (b(13), b(15), ["F3", "Bb3"], .96, .84, .05, .15), (b(15), b(17), ["F3", "C4"], .84, .76, .08, .15), (b(17), b(18), ["G3", "C4"], .76, .66, .08, .3), (b(20), b(22), ["E3", "A3"], .4, .76, .5, .08), (TEARS, 52.6, ["D3", "A3"], .94, .3, .04, 1.4),
             (PUSH, b(42.5), ["F3", "Bb3"], .6, .8, .2, .1), (b(42.5), BURSTS, ["G3", "C4"], .8, .97, .08, .06), (BURSTS, SPACE, ["D3", "A3", "F#4"], 1, .74, .04, .3), (SPACE, STANDS, ["C3", "G3"], .64, .5, .15, .3), (STANDS, 72, ["Bb2", "F3"], .6, .2, .12, 1.4)]
    return {"horns": S.chorale(S.blank(), "horns", parts, -.15)}


CALLS = [(OUT + .12, [("D5", .3), ("E5", 1.5), ("D5", 1.5)], .84, "near"), (b(6), [("D5", .3), ("E5", 1.95), ("D5", 1.05)], .95, "near"),
         (BURSTS + .1, [("D5", .3), ("E5", 1.95), ("D5", 1.9)], .95, "near"), (NIGHT + .9, [("A4", .3), ("B4", 1.6), ("A4", 1.5)], .36, "far")]


def singer():
    return S.man(CALLS)


def air():
    return S.clouds([(RADIO, LOOK, ["B4", "D5"], .4, 1.6, 1), (LOOK, LILY, ["A4", "E5"], .46, 1.6, .3), (LILY - .1, STEPS, ["A5", "D5"], .54, .4, 1), (OUT, FALLS, ["D5", "B4"], .46, .3, 1), (FALLS - .3, CAUGHT + .4, ["B5", "F#5"], .5, .6, .8), (CAUGHT, TWO + 1, ["D5", "A4"], .42, .8, 1.6),
                     (TWO, ROUND, ["D5", "A5"], .48, 2.4, .6), (ROUND - .2, b(8), ["F5", "D5"], .56, .4, .5), (b(8), CLOSED, ["D5", "E5"], .56, .4, .2), (CLOSED, BREAKS + .1, ["D6", "D5"], .64, .06, .3), (BREAKS, HANDS, ["F5", "D5"], .6, .1, .6), (HANDS, TEARS, ["D5", "A4"], .42, .6, .1),
                     (TEARS, LEANS + 1, ["A5", "D5"], .54, .1, 2.4), (HE, PUSH, ["A4", "E5"], .4, 1.4, .3), (BURSTS, SPACE + .2, ["F#5", "A5"], .64, .06, .8), (SPACE, STANDS + .2, ["G5", "D6"], .5, .5, .8), (STANDS, 77.6, ["F6", "D5"], .46, .5, 3), (NIGHT - .4, BLACK + 1, ["A5", "D5"], .44, 1.6, 3)])


def crowd():
    return S.crowd([(LILY, 20, ["F#3", "A3", "D4"], "ah", .56, .4, 1.4), (IN, OUT, ["E3", "Bb3", "C4"], "uh", .5, 1.4, .1), (OUT, 26, ["F#3", "B3", "D4"], "ah", .62, .1, 1.6), (FALLS, CAUGHT, ["F#3", "B3"], "oo", .44, .6, .6),
                    (b(1), b(4), ["D3", "A3"], "uh", .5, 1.4, .3), (b(4), b(8), ["F3", "Bb3", "D4"], "ah", .64, .3, .3), (b(8), b(11), ["G3", "Bb3", "D4"], "ah", .68, .2, .15), (b(11), b(12), ["E3", "A3", "C#4"], "ah", .74, .12, .1), (b(12), b(13), ["D3", "A3", "D4"], "ah", .8, .06, .1),
                    (b(13), b(15), ["F3", "Bb3", "D4"], "ah", .84, .06, .2), (b(15), b(18), ["F3", "A3", "C4"], "ah", .76, .15, .5), (b(18.5), b(22), ["G3", "A3", "D4"], "uh", .5, 1.2, .1), (TEARS, 53, ["D3", "A3", "D4"], "ah", .8, .06, 2.4),
                    (PUSH, b(42.5), ["F3", "Bb3", "D4"], "ah", .64, .3, .15), (b(42.5), BURSTS, ["G3", "C4", "E4"], "ah", .74, .15, .08), (BURSTS, SPACE + .1, ["F#3", "A3", "D4"], "ah", .88, .05, .5), (SPACE, STANDS, ["G3", "C4", "D4"], "ah", .58, .4, .6), (STANDS, 71.6, ["F3", "A3", "D4"], "uh", .56, .3, 2.2)])


def drums():
    hits = [(0, .6), (LILY, .66), (OUT, .86), (CAUGHT, .72)] + [(b(k), .5 + .03 * k) for k in range(0, 12, 2)] + [(b(6) + .001, .7), (b(12), .9), (b(13), 1), (b(15), .76), (b(16.5), .6), (b(17), .7)]
    return S.drums(hits + [(b(20), .5), (b(21), .6), (TEARS, 1), (PUSH, .76), (b(42.5), .78), (b(43.25), .7), (BURSTS, 1), (SPACE, .5), (STANDS, .66), (KNEES + .1, .36), (BLACK, .3)], [(LILY, -12), (CLOSED, -9), (BREAKS, -4), (TEARS, -9), (BURSTS, -3)])


PLAYED = {"piano": piano, "singer": singer, "beds": S.beds, "violins": violins, "cellos": cellos, "horns": horns, "box": box, "hangs": hangs, "air": air, "crowd": crowd, "drums": drums}
DESK = scene.desk_with(without=("pluck",), voice_far=-32)
DESK["glass"] = (-28, 200, (4000, 0), .5, .5, 1.2)
SCORE = desk.Score(S.name, LENGTH, PLAYED, DESK, S.silent, scene.GIVE_WAY)
LEVEL = [(0, 5), (2.8, 4), (12, 3.5), (15.5, 1), (22, 1), (24, 0), (28, 1.5), (31, 5), (35, 5), (38, 0), (43, -1), (47, -.5), (50, .5), (53, 3), (55, 5), (61, 5), (63.5, 2), (65, -1), (67, 0), (72.7, .5), (76, 1.5), (78.9, 3), (LENGTH, 4)]

if __name__ == "__main__":
    SCORE.main(scene.levelled(LEVEL))
