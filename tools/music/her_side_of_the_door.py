"""Her Side of the Door: Lily, the iron door, and the sky over it (reborn/TowerGeometry, client/reborn/DoorFilm; the end of Volume Two, Chapter One). D minor, and F major for her.

    py -3 -I tools/music/her_side_of_the_door.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/her_side_of_the_door.wav and .mp3. The clock is the film's own, seconds from its first tick.

LILY'S TUNE (nine_evenings.py) has eleven notes, and here the last but two of them, the F that is home, is what she has once and then never again. It gets there as her glass opens
(OPENS). In stopped time it goes by as slowly as her scarf does, and stops on the note before (E). Through the window it has all of its notes, but there is a minor chord under the F; and
the second time she is still on that E as they are dragged off the door. On the wall, after "Lily...", it is a music box that runs down on the E; and the F comes at last, an octave up, and it
isn't hers: it is the first note of the great tune (what_the_sky_let_go.py), as the next title comes into the picture (TITLE).

THE RUN keeps no time of its own, it only gets quicker, and so does the film: from the glass to the slam its cuts are 2.1, 2.0, 1.9, 1.7, 1.5, 1.4 and 1.35 s apart. So those are the bars
(DOWN), and the great tune's eight of them are the eight from "We have to go!" to the button: her face, as she knows, is the bar where it waits, and she runs in on the top of it.

STOPPED TIME goes at a beat to 1.2 s, which is the heart the film has there. The end of it, from "Lily..." to the strike, goes at .8 s (W), and both cracks and the tear fall on that.

The man has six lines and no two are alike (calls.py). As everything stops he hangs on an E that isn't in the chord, and drops. As it fills the room he dips and leaps; under the shadow he climbs, and his
last note is there before its chord is, so it is all there is in the white. Under the title he has the great tune's own first notes, from below its top. Far off: a sigh for what she says last, and after the
strike one note, from nothing and back. The sky has the F as well, on bowed metal: it is the first note of Claire's own tune (the_name_on_the_sign.py), and that is what comes down out
of it, once, half as fast. Nobody has heard it yet, and nobody is told.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import scene  # noqa: E402
from scene import P, desk  # noqa: E402

SEES, GOES, HANDS, CLEARS, OPENS, CAUGHT, NEEDLES, HURRY, RUNS, NO_BUTTON, DIALS, KNOWS, BACK_IN, SLAMS, SLOW = 2.5, 4.4, 7.15, 10.4, 11.3, 12.8, 14.9, 16.9, 18.8, 22.2, 25.2, 26.6, 28.0, 30.7, 31.8
NEARS, SHAKES, SHUT, GATHERS, BLASTS, FADES, WINDOW, SAYS, SAYS_2, SAYS_3, TELLS, DRAGGED = 33.4, 34.6, 37.75, 39.65, 41.15, 42.55, 44.75, 48.1, 52.35, 58.35, 62.9, 67.55
JOINED, BLUE, FILLS, SHADOW, WHITE, STRIKES, QUAKES, YARD, LEAKS, NEARLY, SPENT = 70.25, 71.05, 71.9, 74.4, 76.55, 76.85, 79.65, 81.35, 83.35, 85.95, 87.25
SCARF, LILY, TITLE, CRACKS, TEARS, SOMEONE, LOST, HEARD, FILM_ENDS = 91.25, 94.45, 101.65, 106.45, 108.05, 108.85, 112.85, 113.65, 115.65
LENGTH = 122.6
# The run's bars, four beats to each; the fill's beats; and the last part's.
DOWN = [12.8, 14.9, 16.9, 18.8, 20.5, 22.2, 23.7, 25.2, 26.6, 28.0, 29.35, 30.7, 31.8]
FILL = scene.curve([(0, DRAGGED), (2, 68.45), (6, JOINED), (8, BLUE), (10, FILLS), (12, 72.8), (16, SHADOW), (21, WHITE)])


def r(bar, beat=0.0):
    """Seconds at a beat of the run."""
    a, b = DOWN[bar], DOWN[bar + 1]
    return a + (b - a) * beat / 4


def f(beat):
    return float(FILL(beat))


def w(beat):
    """Seconds at a beat of the wall and the sky, from "Lily..."."""
    return LILY + .8 * beat


CHORDS = [
    (0, "D1", ["D2", "A2"], [None, "D4"]), (SEES, "F1", ["F2", "C3"], ["A3", "C4"]), (GOES, "D1", ["D2", "A2"], ["F3", "D4"]), (HANDS, "Bb1", ["Bb2", "F3"], ["Bb3", "D4"]), (8.1, "G1", ["G2", "D3"], ["Bb3", "D4"]), (9.0, "C2", ["C3", "G3"], ["C4", "E4"]), (CLEARS, "C2", ["C3", "G3"], ["Bb3", "E4"]),
    (OPENS, "F1", ["F2", "C3"], ["A3", "C4"]), (13.85, "F1", ["F2", "C3"], ["Ab3", "C4"]), (NEEDLES, "D1", ["D2", "A2"], ["F3", "D4"]), (HURRY, "Bb1", ["Bb2", "F3"], ["D4", "F4"]),
    (RUNS, "D1", ["D2", "A2"], ["F3", "D4"]), (r(4), "F1", ["F2", "C3"], ["A3", "C4"]), (NO_BUTTON, "Bb1", ["Bb2", "F3"], ["D4", "F4"]), (r(6), "G1", ["G2", "D3"], ["Bb3", "D4"]), (DIALS, "A1", ["A2", "F3"], ["A3", "C4"]), (KNOWS, "A1", ["A2", "E3"], ["A3", "C#4"]),
    (BACK_IN, "Bb1", ["Bb2", "F3"], ["D4", "F4"]), (r(10), "C2", ["C3", "G3"], ["C4", "E4"]), (SLAMS, "G1", ["G2", "D3"], ["Bb3", "D4"]),
    (SLOW, "Bb1", ["Bb2", "F3"], ["D4", "F4"]), (NEARS, "F1", ["F2", "C3"], ["A3", "C4"]), (SHAKES, "C2", ["C3", "G3"], ["C4", "E4"]), (35.8, "A1", ["A2", "F3"], ["A3", "C4"]), (37.0, "A1", ["A2", "E3"], ["A3", "C#4"]), (SHUT, "D1", ["D2", "A2"], [None, None]),
    (GATHERS, "Bb1", ["Bb2", "F3"], ["D4", "F4"]), (40.4, "C2", ["C3", "G3"], ["C4", "E4"]), (BLASTS, "D1", ["D2", "A2"], ["D4", "F#4"]), (FADES, "D1", ["D2", "A2"], ["D4", "F4"]), (43.65, "C2", ["C3", "G3"], ["Bb3", "E4"]),
    (WINDOW, "F1", ["F2", "C3"], ["A3", "C4"]), (SAYS, "E1", ["E2", "C3"], ["G3", "C4"]), (48.95, "D1", ["D2", "A2"], ["F3", "C4"]), (50.65, "Bb1", ["Bb2", "F3"], ["Bb3", "D4"]), (SAYS_2, "G1", ["G2", "D3"], ["Bb3", "D4"]), (54.05, "C2", ["C3", "G3"], ["Bb3", "E4"]), (54.9, "D1", ["D2", "A2"], ["F3", "D4"]), (56.6, "A1", ["A2", "F3"], ["A3", "C4"]),
    (SAYS_3, "D1", ["D2", "A2"], ["F3", "C4"]), (60.45, "C2", ["C3", "G3"], ["C4", "E4"]), (61.25, "A1", ["A2", "F3"], ["A3", "C4"]), (TELLS, "Bb1", ["Bb2", "F3"], ["Bb3", "D4"]), (64.6, "G1", ["G2", "D3"], ["Bb3", "D4"]), (66.2, "C2", ["C3", "G3"], ["Bb3", "E4"]),
    (DRAGGED, "D1", ["D2", "A2"], ["F3", "D4"]), (JOINED, "Bb1", ["Bb2", "F3"], ["D4", "F4"]), (BLUE, "F1", ["F2", "C3"], ["A3", "C4"]), (FILLS, "C2", ["C3", "G3"], ["C4", "E4"]), (72.8, "A1", ["A2", "F3"], ["A3", "C4"]), (SHADOW, "G1", ["G2", "D3"], ["Bb3", "D4"]), (75.45, "A1", ["A2", "E3"], ["A3", "C#4"]),
    (STRIKES, "D1", ["D2", "A2"], ["D4", "F4"]), (78.55, "Bb1", ["Bb2", "F3"], ["D4", "F4"]), (QUAKES, "G1", ["G2", "D3"], ["Bb3", "D4"]), (YARD, "Bb1", ["Bb2", "F3"], ["D4", "F4"]), (LEAKS, "C2", ["C3", "G3"], ["C4", "E4"]), (84.65, "F1", ["F2", "C3"], ["A3", "C4"]), (NEARLY, "A1", ["A2", "E3"], ["A3", "C#4"]),
    (SPENT, "D1", ["D2", "A2"], [None, None]), (90.85, "D1", ["D2", "A2"], ["F3", "C4"]), (LILY, "D1", ["D2", "A2"], ["F3", "D4"]), (w(1), "G1", ["G2", "D3"], ["Bb3", "D4"]), (w(3), "C2", ["C3", "G3"], ["Bb3", "E4"]),
    (w(5), "D1", ["D2", "A2"], ["F3", "D4"]), (w(7), "F1", ["F2", "C3"], ["A3", "C4"]), (TITLE, "Bb1", ["Bb2", "F3"], ["D4", "F4"]), (w(11), "C2", ["C3", "G3"], ["C4", "E4"]), (w(13), "A1", ["A2", "E3"], ["A3", "C#4"]), (CRACKS, "Bb1", ["Bb2", "F3"], ["D4", "F4"]), (w(16), "C2", ["C3", "G3"], ["E4", "G4"]),
    (TEARS, "D1", ["D2", "A2"], [None, "D4"]), (w(20), "C2", ["C3", "G3"], [None, "E4"]), (w(21), "F1", ["F2", "C3"], ["A3", "C4"]), (w(22), "Bb1", ["Bb2", "F3"], ["Bb3", "D4"]),
]
SWELL = [(0, .14), (2.3, .3), (4.4, .3), (7.1, .36), (9.0, .42), (11.2, .56), (11.5, .6), (12.8, .5), (13.8, .4), (14.8, .5), (15, .68), (18.7, .7), (25.2, .82), (26.6, .7), (27.2, .5), (27.9, .6), (28.1, .92), (30.6, 1), (31.7, .98), (32, .84), (34.6, .74), (36.2, .6), (37.6, .92), (38, .8), (39.2, .42), (39.7, .5), (41.1, .96), (41.4, .98),
         (42.5, .74), (44.2, .42), (44.8, .34), (50, .34), (54, .38), (58.3, .4), (61, .46), (63, .54), (66.2, .56), (67.4, .5), (68.5, .5), (70.3, .74), (72.8, .86), (75.4, 1), (76.4, 1), (76.6, .62), (76.85, 1), (78, .96), (83.3, 1), (85.9, 1), (87.2, .84), (88.2, .46), (89.5, .34), (92.8, .36), (97.5, .4),
         (98.4, .5), (101.5, .72), (101.8, .88), (104.8, .88), (107.9, 1), (108.4, .96), (109.4, .5), (112.6, .42), (113.6, .5), (114, .56), (115.6, .42), (118.5, .24), (LENGTH, 0)]

# Her tune: as they see her, and get to her, and home, once. (second, note, seconds, weight)
GLASS = [(SEES + .05, "C5", 1.0, 0), (3.5, "A4", .45, -.04), (3.95, "F4", .5, -.04)]
OPEN = [(7.2, "Bb4", .9, .02), (8.1, "G4", .45, -.02), (8.55, "D4", .45, -.04), (9.0, "E4", 2.25, 0), (OPENS, "F4", 1.5, .12), (CAUGHT, "C4", 1.0, .02)]
# In stopped time; and through the window; and once more, as far as it gets.
STOPS = [(SLAMS, "Bb4", SLOW - SLAMS, .1), (SLOW, "G4", NEARS - SLOW, .06), (NEARS, "D4", 1.2, 0), (SHAKES, "E4", 1.2, .04)]
THROUGH = [(WINDOW, "C5", 1.7, .04), (46.45, "A4", .85, 0), (47.3, "F4", .8, -.02), (SAYS, "G4", .85, 0), (48.95, "A4", 1.7, .02), (50.65, "Bb4", 1.7, .06), (SAYS_2, "G4", .85, 0), (53.2, "D4", .85, -.03), (54.05, "E4", .85, -.02), (54.9, "F4", 1.7, .06), (56.6, "C4", 1.6, -.02)]
AGAIN = [(SAYS_3, "C5", 1.05, .06), (59.4, "A4", .53, .01), (59.93, "F4", .52, .01), (60.45, "G4", .8, .03), (61.25, "A4", 1.65, .06), (TELLS, "Bb4", 1.7, .1), (64.6, "G4", .8, .04), (65.4, "D4", .8, .02), (66.2, "E4", 1.35, .04)]
# The great tune, all eight bars of it, by the run's own beats: (bar, beat, note, beats, weight).
RUN = [(2, 3, "A4", 1, 0), (3, 0, "F5", 2, .06), (3, 2, "E5", 1, 0), (3, 3, "D5", 1, 0), (4, 0, "C5", 3, .02), (4, 3, "A4", 1, 0), (5, 0, "F5", 2, .06), (5, 2, "E5", 1, 0), (5, 3, "C5", 1, 0), (6, 0, "D5", 3, .02), (6, 3, "C5", 1, 0),
       (7, 0, "A5", 1.5, .08), (7, 1.5, "Bb5", .5, .02), (7, 2, "G5", 1, .02), (7, 3, "F5", 1, .02), (8, 0, "E5", 3.5, .04), (8, 3.5, "D5", .5, 0), (9, 0, "Bb5", 2, .14), (9, 2, "A5", 1.5, .1), (9, 3.5, "F5", .5, .06), (10, 0, "E5", 2, .1), (10, 2, "G5", 2, .12)]
# Two curtains, one line each, that meet (JOINED); and one line up, as it fills the room, and what is left of it in the white.
LEFT = [(2, "A4", 1), (3, "C5", 1), (4, "E5", 1), (5, "F5", 1)]
RIGHT = [(2, "D4", 1), (3, "F4", 1), (4, "A4", 1), (5, "C5", 1)]
ONE = [(6, "D5", 2), (8, "F5", 2), (10, "G5", 2), (12, "A5", 4)]
# What holds, and what it costs: (second, note, seconds).
HOLDS = [(STRIKES, "D6", 1.7), (78.55, "F5", 1.1), (QUAKES, "G5", 1.7), (YARD, "Bb5", 1.3), (82.65, "A5", .7), (LEAKS, "G5", 1.3), (84.65, "F5", 1.3), (NEARLY, "E5", 1.3)]
# The box, for what whoever ran has of her; it runs down.
WINDS_DOWN = [(SCARF, "C5", .8, -.06), (92.05, "A4", .4, -.03), (92.45, "F4", .4, -.03), (92.85, "G4", .45, -.02), (93.3, "A4", 1.1, 0), (w(1), "Bb4", .85, -.02), (w(1) + .85, "G4", .45, -.05), (w(1) + 1.3, "D4", .5, -.07), (w(1) + 1.8, "E4", 1.2, -.06)]
# The great tune on the wall, and what the cracks make of its last note.
WALL = [(w(4), "A4", .8, 0), (w(5), "F5", 1.6, .06), (w(7), "E5", .8, 0), (w(8), "C5", .8, 0), (TITLE, "Bb5", 1.6, .16), (w(11), "A5", 1.2, .12), (w(12.5), "F5", .4, .06), (w(13), "E5", 1.6, .1), (CRACKS, "F5", .8, .12), (w(16), "G5", .8, .16), (TEARS, "A5", .8, .2)]
# Claire's own, and she is a long way off.
FALLING = [(SOMEONE, "F5", 1.6, 0), (w(20), "E5", .8, 0), (w(21), "C5", .8, 0), (w(22), "D5", 6.2, 0)]


def run():
    return [(r(bar, beat), n, r(bar, beat + s) - r(bar, beat), v) for bar, beat, n, s, v in RUN]


def fill(line):
    return [(f(k), n, f(k + s) - f(k)) for k, n, s in line]


def melody():
    out = [(t, P.midi(n), s) for t, n, s, _ in GLASS + OPEN + run() + STOPS + THROUGH + AGAIN + WINDS_DOWN + WALL + FALLING]
    return out + [(t, P.midi(n), s) for t, n, s in fill(LEFT + RIGHT + ONE) + HOLDS]


S = scene.Scene("her_side_of_the_door", LENGTH, CHORDS, SWELL, 190)
harmony = S.harmony


def low(notes, by=12):
    return [(q[0], P.midi(q[1]) - by) + tuple(q[2:]) for q in notes]


def bare(notes):
    return [q[:3] for q in notes]


def piano():
    lead = [(t, n, s + .8, .42 + v) for t, n, s, v in GLASS + OPEN + THROUGH] + [(t, n, s + .7, .46 + v) for t, n, s, v in AGAIN] + [(t, n - 0, s + .6, .36 + v) for t, n, s, v in low(AGAIN)]
    lead += [(t, n, s + .35, .54 + v) for t, n, s, v in run() if t < KNOWS + .2 or t > BACK_IN - .1] + [(t, n, s + .3, .5 + v) for t, n, s, v in low(run()) if t < KNOWS - .1 or t > BACK_IN - .1]
    lead += [(t, n, 3, .44 + v) for t, n, _, v in STOPS]
    lead += [(BLASTS, "F#5", 2, .72), (BLASTS, "A5", 2, .72), (FADES, "F5", 1.6, .5), (43.65, "E5", 1.2, .42)]
    lead += [(t, n, s + .3, .56 + .012 * k) for k, (t, n, s) in enumerate(fill(ONE))] + [(t, n, s + .4, .7) for t, n, s in HOLDS]
    lead += [(t, n, s + .8, .5 + v) for t, n, s, v in WALL] + [(t, n, s + .6, .44 + v) for t, n, s, v in low(WALL) if t > w(8.5)]
    lead += [(SOMEONE, "F5", 2, .34), (w(20), "E5", 1.4, .3), (w(21), "C5", 1.4, .3), (w(22), "D5", 4, .34), (117.4, "D5", 5, .28)]
    hands = [(0, "D1", 5, .44), (SEES, "F1", 4, .4), (SEES + .9, "C3", 3, .3), (GOES, "D1", 4, .52), (GOES, "D2", 4, .42), (HANDS, "Bb1", 1.6, .42), (8.1, "G1", 1.6, .4), (9.0, "C2", 2.4, .42), (CLEARS, "C2", 1.6, .46), (CLEARS + .45, "G2", 1, .38), (OPENS, "F1", 4, .62), (OPENS, "F2", 4, .5), (12.05, "C3", 2, .4), (13.85, "Ab2", 1.2, .42)]
    for bar in range(1, 12):                                                   # the run: a low octave to a bar, the fifth on its third beat, and the beats between them as it gets quicker
        a, q = r(bar), S.chord(r(bar))
        v = .56 + .022 * bar
        if bar == 8:
            hands += [(a, q[0], 1.4, .6), (a, q[0] + 12, 1.4, .5)]
            continue
        hands += [(a, q[0], r(bar, 2) - a + .1, v + .08), (a, q[0] + 12, r(bar, 2) - a + .1, v), (r(bar, 2), q[2], r(bar, 2) - a, v - .06), (r(bar, 2), q[0] + 12, r(bar, 2) - a, v - .08)]
        if bar >= 3:
            hands += [(r(bar, k), q[-1], .5, v - .14) for k in (1, 3)]
    hands += [(SLOW, "Bb0", 5, .86), (SLOW, "Bb1", 5, .78), (NEARS, "F1", 3, .4), (SHAKES, "C2", 3, .4), (35.8, "A1", 2, .42), (37.0, "A1", .7, .56), (SHUT, "D1", 5, .92), (SHUT, "D2", 5, .8), (GATHERS, "Bb1", .8, .5), (40.4, "C2", .8, .6), (BLASTS, "D1", 3, .86), (BLASTS, "D2", 3, .78), (43.65, "C2", 1.4, .4)]
    for t, n, up, s in ((WINDOW, "F1", "C3", 3.2), (SAYS, "E2", "C3", .8), (48.95, "D2", "A2", 1.7), (50.65, "Bb1", "F2", 1.7), (SAYS_2, "G1", "D2", 1.7), (54.05, "C2", "G2", .8), (54.9, "D1", "A2", 1.7), (56.6, "A1", "F2", 1.7), (SAYS_3, "D2", "A2", 2.0), (60.45, "C2", "G2", .8), (61.25, "A1", "F2", 1.6), (TELLS, "Bb1", "F2", 1.7), (64.6, "G1", "D2", 1.6), (66.2, "C2", "Bb2", 1.4)):
        hands += [(t, n, s + 1, .42), (t + min(.85, s / 2), up, s, .32)] + ([(t + 1.7, "A2", 1.6, .28)] if s > 3 else [])
    hands += [(DRAGGED, "D1", 2.6, .6), (DRAGGED, "D2", 2.6, .5)]
    for k in range(6, 21):
        q, v = S.chord(f(k)), .54 + .02 * (k - 6)
        hands += [(f(k), q[0], .8, v), (f(k), q[0] + 12, .8, v - .06)] if k % 2 == 0 or k in (17, 19) else [(f(k), q[2], .5, v - .1)]
    for a, n in ((STRIKES, "D1"), (78.55, "Bb0"), (QUAKES, "G1"), (YARD, "Bb0"), (LEAKS, "C1"), (84.65, "F1"), (NEARLY, "A0")):
        hands += [(a, n, 1.8, .9), (a, P.midi(n) + 12, 1.8, .82), (a + .85, P.midi(n) + 19, .9, .6)]
    hands += [(SPENT, "D1", 6, .66), (SPENT, "D2", 6, .5), (90.85, "D2", 3, .28), (LILY, "D1", 2, .3), (w(1), "G1", 2, .32), (w(3), "C2", 2, .32), (w(5), "D1", 3, .46), (w(5), "D2", 3, .4), (w(6), "A2", 1.6, .36), (w(7), "F1", 2, .46), (w(8), "C3", 1, .38), (TITLE, "Bb1", 2, .66), (TITLE, "Bb0", 2, .66), (w(10), "F2", 1, .46), (w(11), "C2", 2, .6), (w(12), "G2", 1, .46), (w(13), "A1", 2, .62), (w(14), "E2", 1, .5)]
    hands += [(CRACKS, "Bb0", 1, .82), (CRACKS, "Bb1", 1, .76), (w(16), "C1", 1, .86), (w(16), "C2", 1, .8), (TEARS, "D1", 5, .94), (TEARS, "D2", 5, .86), (w(22), "Bb1", 4, .34), (HEARD, "Bb0", 6, .68), (HEARD, "Bb1", 6, .54), (HEARD + 1.6, "F2", 4, .3)]
    return S.keys(lead, hands)


def box():
    ring = [(t, n, .31 + v) for t, n, _, v in GLASS] + [(OPENS, "F4", .44)] + [(t, n, .5 + v) for t, n, _, v in STOPS[1:]] + [(t, n, .27 + v) for t, n, _, v in THROUGH[:5]] + [(t, n, .33 + v) for t, n, _, v in WINDS_DOWN]
    return S.struck(ring, [(SEES + .05, "C6", .3), (OPENS, "F6", .36), (SLOW + .4, "D6", .5), (33.4, "C6", .4), (SHAKES, "G5", .4), (35.8, "A5", .38), (WINDOW, "C6", .24), (50.65, "D6", .28), (54.9, "A5", .28), (TELLS, "D6", .32), (66.2, "Bb5", .28), (w(5), "F6", .38), (TITLE, "D6", .44), (SOMEONE, "F6", .4), (w(22), "D6", .3), (116.4, "F6", .26)])


def violins():
    out, light = S.blank(), S.blank()
    S.section(out, "violas", bare(OPEN), [(7.1, .26), (9, .36), (11.2, .62), (11.5, .7), (12.8, .5), (13.8, .3)], .15, attack=.14, overlap=.26, first=.6, last=.6)
    S.section(out, "violins", [(9.0, "G4", 1.4), (CLEARS, "Bb4", .9), (OPENS, "A4", 1.5), (CAUGHT, "C5", 2.0), (NEEDLES, "A4", 2.0), (HURRY, "Bb4", 1.45)], [(9, .2), (11.2, .64), (12.8, .56), (13.8, .4), (14.8, .44), (15.1, .66), (18.3, .7)], -.25, attack=.16, overlap=.28, first=.8, last=.2)
    # The run: the great tune, and the violas under it an octave down; her face; and the top of it.
    dyn = [(18, .6), (20.5, .74), (25.2, .86), (26.5, .8), (27.3, .56), (27.9, .72), (28.05, 1), (30.6, .98)]
    S.section(out, "violins", bare(run()), dyn, -.3, attack=.07, overlap=.16, first=.08, last=.12)
    S.section(out, "violas", low(bare(run())), dyn, .25, attack=.07, overlap=.16, first=.08, last=.12)
    # Everything stops: her tune goes by, and over it one note that doesn't move until the chord does.
    S.section(out, "violas", bare(STOPS), [(SLAMS, .95), (31.7, .9), (32.4, .66), (34.6, .56), (35.8, .3)], .2, attack=.14, overlap=.3, first=.05, last=1.2)
    S.section(light, "violins", [(SLAMS, "D5", 1.1), (SLOW, "F5", NEARS - SLOW), (NEARS, "A5", 1.2), (SHAKES, "G5", 1.2), (35.8, "A5", 1.95)], [(SLAMS, .9), (31.7, .94), (32.6, .6), (34.6, .5), (35.8, .5), (36.4, .56), (37.7, .92)], -.2, attack=.2, overlap=.4, first=.05, last=.16)
    P.cloud(light, SLOW, 5.6, ["D6", "A5"], "violins", .44, .3, .6, .4, 4600, seed=1901)
    # The sun at the door, and it has their light's note (F sharp, the_gap.py); and then it hasn't.
    S.section(out, "violins", [(GATHERS, "D5", .75), (40.4, "E5", .75), (BLASTS, "F#5", 1.4), (FADES, "F5", 1.1), (43.65, "E5", 1.05), (WINDOW, "C5", 1.7), (46.45, "C5", 1.65)], [(GATHERS, .4), (41.1, .96), (42.5, .74), (44.6, .36), (46, .22), (48, .12)], -.25, attack=.12, overlap=.24, first=.35, last=1.2)
    S.section(out, "violins", [(GATHERS, "F5", .75), (40.4, "G5", .75), (BLASTS, "A5", 1.4), (FADES, "A5", 1.1), (43.65, "G5", 1.0)], [(GATHERS, .36), (41.1, .96), (42.5, .66), (44.6, .16)], .3, attack=.12, overlap=.24, first=.35, last=.9)
    # Through the window: hers is the piano's, and the violins only say what she isn't saying, until the second time.
    S.section(out, "violas", [(50.65, "F4", 1.7), (SAYS_2, "D4", 1.7), (54.05, "C4", .85), (54.9, "A3", 1.7), (56.6, "C4", 1.75)], [(50.6, .16), (54, .3), (56, .26), (58.3, .24)], .15, attack=.3, overlap=.4, first=1.2, last=.6)
    sings = [(58.3, .3), (61.2, .42), (62.8, .56), (63.4, .66), (66.1, .6), (67.5, .4)]
    S.section(out, "violins", [(t, P.midi(n) + 12, s) for t, n, s, _ in AGAIN], sings, -.3, attack=.16, overlap=.28, first=.6, last=.7)
    S.section(out, "violas", bare(AGAIN), sings, .2, attack=.16, overlap=.28, first=.6, last=.7)
    # One curtain, and the other; and it fills the room.
    two = [(67.5, .3), (70.1, .72), (72.8, .88), (75.4, 1), (76.6, .96), (76.8, .9)]
    S.section(out, "violins", fill(LEFT + ONE), two, -.5, attack=.08, overlap=.18, first=.4, last=.4)
    S.section(out, "violas", fill(RIGHT) + [(t, n, s) for t, n, s in low(fill(ONE))], two, .5, attack=.08, overlap=.18, first=.4, last=.4)
    S.section(out, "violins", fill([(6, "D5", 2), (8, "C5", 2), (10, "E5", 2), (12, "F5", 4)]) + [(SHADOW, "Bb5", 1.05), (75.45, "C#6", 1.1)], two, .35, attack=.08, overlap=.18, first=.2, last=.1)
    S.section(light, "violins", [(SHADOW, "D6", 1.05), (75.45, "E6", 1.1), (WHITE, "D6", .3)], [(SHADOW, .86), (76.4, 1), (76.6, .84), (76.9, .8)], -.2, attack=.06, overlap=.12, first=.1, last=.5)
    # It hits the door.
    top = [(76.85, 1), (79.6, .92), (81.3, 1), (85.9, 1), (87.2, .8), (88.4, .3)]
    S.section(out, "violins", HOLDS + [(SPENT, "D5", 1.4)], top, -.35, attack=.07, overlap=.16, first=.03, last=2.2)
    S.section(out, "violins", low(HOLDS) + [(SPENT, "D4", 1.4)], top, .35, attack=.07, overlap=.16, first=.03, last=2.2)
    S.section(out, "violas", [(STRIKES, "A4", 1.7), (78.55, "Bb4", 1.1), (QUAKES, "Bb4", 1.7), (YARD, "D4", 2.0), (LEAKS, "E4", 1.3), (84.65, "A4", 1.3), (NEARLY, "A4", 1.3), (SPENT, "A4", 1.4)], top, .1, attack=.07, overlap=.16, first=.03, last=2.2)
    # After it, one note, a long way up.
    S.section(light, "violins", [(SPENT + .2, "A5", LILY - SPENT - .2)], [(87.4, .44), (89, .4), (93, .34), (94.4, .2)], -.1, first=.8, last=1.6)
    # The wall: the great tune, and it takes in more of them as it goes up.
    wall = [(97.6, .42), (98.5, .62), (101.3, .78), (101.7, 1), (104.8, .94), (106.4, .94), (107.9, 1), (108.6, .84), (109.3, .3)]
    S.section(out, "violins", bare(WALL), wall, -.3, attack=.12, overlap=.24, first=.4, last=1.2)
    S.section(out, "violas", low(bare(WALL)), wall, .25, attack=.12, overlap=.24, first=.4, last=1.2)
    S.section(out, "violins", [(TITLE, "D5", 1.6), (w(11), "E5", 1.6), (w(13), "C#5", 1.6), (CRACKS, "D5", .8), (w(16), "E5", .8), (TEARS, "D6", .8)], wall, .4, attack=.12, overlap=.24, first=.3, last=1.2)
    # Somebody comes down out of it.
    S.section(light, "violins", bare(FALLING), [(SOMEONE, .5), (111, .42), (112.2, .4), (113.7, .46), (115.6, .32), (118.6, .12)], -.35, attack=.24, overlap=.4, first=.4, last=2.6)
    return {"violins": out, "light": light}


def hangs():
    """The sky's own note, bowed on metal; and it leans as it shuts."""
    out = S.blank()
    P.cloud(out, TEARS + .3, 5.6, ["F5", "F4"], "vibes_bowed", .62, 1.0, 2.0, .5, 5000, seed=1905)
    return {"glass": scene.bend(out, [(TEARS, 0), (109.8, 0), (111.0, -.5), (112.0, 0), (LENGTH, 0)])}


def cellos():
    out, motor = S.blank(), S.blank()
    S.section(out, "cellos", [(GOES, "D3", 2.75), (HANDS, "F3", .95), (8.1, "G3", .9), (9.0, "G3", 1.4), (CLEARS, "Bb3", .9), (OPENS, "A3", 1.5), (CAUGHT, "C4", 1.05), (13.85, "Ab3", 1.05), (NEEDLES, "F3", 1.0), (15.9, "E3", .5), (16.4, "F3", .5), (HURRY, "D3", 1.9)], [(4.4, .3), (7.1, .36), (11.4, .66), (13.8, .5), (15, .72), (18.7, .66)], .2, attack=.14, overlap=.24, first=.8, last=.3)
    # Under the run they climb against it.
    S.section(out, "cellos", [(r(3), "A3", r(3, 2) - r(3)), (r(3, 2), "C4", r(3, 2) - r(3)), (r(4), "A3", 1.7), (r(5), "D4", .75), (r(5, 2), "C4", .75), (r(6), "Bb3", 1.5), (r(7), "C4", .7), (r(7, 2), "D4", .7), (r(8), "C#4", 1.4), (r(9), "D4", .7), (r(9, 2), "F4", .65), (r(10), "E4", .7), (r(10, 2), "G4", .65), (r(11), "D4", 1.1)],
              [(18.8, .66), (25.2, .82), (26.6, .7), (27.3, .46), (28.05, .94), (30.6, .98), (31.7, .9)], .25, attack=.08, overlap=.16, first=.1, last=.7)
    S.section(out, "cellos", low(bare(STOPS[1:])), [(SLOW, .8), (33, .6), (34.6, .5), (35.8, .34)], .25, attack=.2, overlap=.36, first=.2, last=1.0)
    S.section(out, "cellos", [(GATHERS, "F3", .75), (40.4, "G3", .75), (BLASTS, "A3", 1.4), (FADES, "A3", 1.1), (43.65, "G3", 1.05), (WINDOW, "A3", 1.7)], [(GATHERS, .5), (41.1, .94), (42.6, .7), (44.8, .4), (46.4, .16)], .2, attack=.12, overlap=.22, first=.2, last=1.0)
    # They answer her: under every phrase one of their own.
    S.section(out, "cellos", [(46.45, "F3", 1.6), (SAYS, "E3", .85), (48.95, "F3", .85), (49.8, "E3", .85), (50.65, "D3", 1.7), (SAYS_2, "Bb3", .85), (53.2, "A3", .85), (54.05, "G3", .85), (54.9, "F3", 1.7), (56.6, "A3", 1.75), (SAYS_3, "A3", 2.1), (60.45, "G3", .8), (61.25, "F3", .8), (62.05, "C4", .85), (TELLS, "D4", 1.7), (64.6, "Bb3", 1.6), (66.2, "G3", 1.35), (DRAGGED, "F3", 1.6)],
              [(46.4, .2), (50, .32), (54, .4), (58.3, .42), (62.9, .6), (66, .56), (67.6, .46), (69.4, .3)], .25, attack=.18, overlap=.3, first=1.0, last=.8)
    S.section(out, "cellos", fill([(6, "F3", 2), (8, "A3", 2), (10, "G3", 2), (12, "C4", 4)]) + [(SHADOW, "Bb3", 1.05), (75.45, "C#4", 1.1)], [(70.2, .8), (75.4, 1), (76.5, .96)], .25, attack=.08, overlap=.16, first=.1, last=.3)
    S.section(out, "cellos", [(STRIKES, "D4", 1.7), (78.55, "D4", 1.1), (QUAKES, "Bb3", 1.7), (YARD, "F4", 2.0), (LEAKS, "E4", 1.3), (84.65, "C4", 1.3), (NEARLY, "C#4", 1.3), (SPENT, "D4", 1.2)], [(76.8, 1), (86, 1), (87.3, .7), (88.4, .3)], .2, attack=.07, overlap=.16, first=.03, last=2.0)
    S.section(out, "cellos", [(90.85, "A2", 3.6), (LILY, "A3", .8), (w(1), "G3", 1.6), (w(3), "G3", 1.6), (w(5), "A3", 1.6), (w(7), "C4", 1.6), (TITLE, "D4", 1.6), (w(11), "C4", 1.6), (w(13), "A3", 1.6), (CRACKS, "Bb3", .8), (w(16), "C4", .8), (TEARS, "D4", .8), (SOMEONE, "D3", 1.6)],
              [(90.8, .2), (94.4, .3), (98.4, .46), (101.7, .76), (106.4, .8), (107.9, 1), (108.7, .8), (110, .3)], .25, attack=.16, overlap=.3, first=1.4, last=1.4)
    bows = []
    k, t = 0, 4.5                                                              # as they run in: a clock, and nobody has said so yet
    while t < 13.4:
        q = S.chord(t)
        bows.append((t, [q[1] + 12, q[2]][k % 2], .13, (.24 + .03 * (t - 4.5)) * (1 if k % 4 == 0 else .8)))
        k, t = k + 1, t + .225
    for bar in range(0, 12):
        for k in range(8):
            t = r(bar, k / 2)
            if t < 13.4:
                continue
            q = S.chord(t)
            v = .5 + .034 * bar + (.1 if k % 4 == 0 else 0)
            if KNOWS + .4 < t < BACK_IN - .02:                                 # her face
                v = .3
            bows.append((t, [q[1] + 12, q[2], q[-1], q[2]][k % 4], .11 if bar < 9 else .1, v))
            if bar in (9, 10):
                bows.append((r(bar, k / 2 + .25), q[2 + k % 2], .08, v - .1))
    for t in (37.95, 38.6, 39.2):                                              # their hands on it
        bows += [(t, "D3", .16, .84), (t + .012, "A3", .16, .8)]
    for k in range(8):
        t = GATHERS + .1875 * k
        q = S.chord(t)
        bows.append((t, [q[1] + 12, q[2], q[-1], q[2]][k % 4], .11, .42 + .065 * k))
    for k in range(10):
        q = S.chord(BLASTS + .2 * k)
        bows.append((BLASTS + .2 * k, [q[1] + 12, q[2], q[-1], q[2]][k % 4], .11, max(.12, .92 - .085 * k)))
    for k in range(4, 42):                                                     # the curtains, and the room
        q, t = S.chord(f(k / 2)), f(k / 2)
        v = .26 + .02 * k
        bows.append((t, [q[1] + 12, q[2], q[-1], q[2]][k % 4], .11, v + (.08 if k % 4 == 0 else 0)))
        if k >= 20:
            bows.append((f(k / 2 + .25), q[2 + k % 2], .08, v - .1))
    n = 49                                                                     # it holds, and holds, and is spent
    for k in range(n):
        t = STRIKES + (SPENT - STRIKES) * k / n
        q = S.chord(t)
        bows.append((t, [q[1] + 12, q[2], q[-1], q[2]][k % 4], .12, .94 + (.06 if k % 4 == 0 else 0)))
    for k in range(6):
        bows.append((SPENT + .24 * k * (1 + .08 * k), ["D3", "A2"][k % 2], .13, .6 - .1 * k))
    for k in range(34):                                                        # up the wall
        t = w(5 + k / 2)
        if t > TEARS - .02:
            break
        q = S.chord(t)
        v = float(scene.curve([(98, .16), (101.6, .3), (104.8, .46), (108, .96)])(t))
        bows.append((t, [q[1] + 12, q[2], q[-1], q[2]][k % 4], .13, v))
        if t > w(12.9):
            bows.append((t + .2, q[2 + k % 2], .11, v - .06))
    return {"cello_song": out, "motor": S.short(motor, bows)}


def horns():
    parts = [(OPENS, 13.7, ["F3", "C4"], .54, .3, .1, .6), (NEEDLES, HURRY, ["D3", "A3"], .7, .5, .06, .3), (HURRY, RUNS, ["F3", "Bb3"], .56, .7, .15, .1), (RUNS, r(4), ["D3", "A3"], .74, .66, .06, .1), (r(4), NO_BUTTON, ["C3", "F3"], .66, .7, .08, .1), (NO_BUTTON, r(6), ["F3", "Bb3"], .74, .7, .06, .1), (r(6), DIALS, ["D3", "Bb3"], .7, .76, .08, .1), (DIALS, KNOWS, ["F3", "C4"], .8, .7, .06, .2), (KNOWS, 27.3, ["E3", "A3"], .6, .3, .1, .5),
             (BACK_IN, r(10), ["F3", "Bb3", "D4"], .96, .92, .05, .08), (r(10), SLAMS, ["G3", "C4", "E4"], .92, .98, .06, .06), (SLAMS, SLOW, ["G3", "D4"], .9, .94, .05, .06), (SLOW, 33.8, ["F3", "Bb3", "D4"], .96, .36, .04, 1.4),
             (37.0, SHUT, ["E3", "A3"], .6, .9, .2, .05), (SHUT, 39.4, ["D3", "A3"], .92, .3, .03, 1.0), (GATHERS, 40.4, ["F3", "Bb3"], .5, .7, .2, .06), (40.4, BLASTS, ["G3", "C4"], .7, .92, .06, .05), (BLASTS, FADES, ["D3", "A3", "F#4"], .98, .74, .03, .15), (FADES, 44.2, ["D3", "A3"], .56, .2, .1, .8),
             (TELLS, 64.5, ["F3", "D4"], .34, .4, .5, .3), (64.6, 66.1, ["D3", "Bb3"], .4, .4, .2, .3), (66.2, DRAGGED, ["E3", "G3"], .4, .34, .2, .3), (DRAGGED, JOINED, ["D3", "A3"], .4, .7, .3, .08), (JOINED, BLUE, ["F3", "Bb3"], .74, .76, .06, .06), (BLUE, FILLS, ["F3", "C4"], .78, .8, .06, .06), (FILLS, 72.8, ["G3", "C4"], .82, .84, .06, .06), (72.8, SHADOW, ["F3", "A3"], .84, .9, .06, .06), (SHADOW, 75.45, ["G3", "Bb3", "D4"], .9, .95, .06, .06), (75.45, WHITE, ["E3", "A3", "C#4"], .95, 1, .05, .12),
             (STRIKES, 78.55, ["D3", "A3", "F4"], 1, .86, .02, .1), (78.55, QUAKES, ["D3", "F3", "Bb3"], .9, .86, .05, .1), (QUAKES, YARD, ["D3", "G3", "Bb3"], .9, .9, .05, .08), (YARD, LEAKS, ["F3", "Bb3", "D4"], .98, .92, .04, .08), (LEAKS, 84.65, ["G3", "C4", "E4"], .94, .92, .05, .08), (84.65, NEARLY, ["F3", "A3", "C4"], .92, .94, .05, .08), (NEARLY, SPENT, ["E3", "A3", "C#4"], .98, .9, .04, .1), (SPENT, 88.8, ["D3", "A3"], .7, .16, .05, 1.2),
             (w(7), TITLE, ["C3", "F3"], .44, .64, .5, .1), (TITLE, w(11), ["F3", "Bb3", "D4"], .9, .8, .08, .12), (w(11), w(13), ["G3", "C4"], .8, .74, .1, .12), (w(13), CRACKS, ["E3", "A3"], .64, .7, .1, .06), (CRACKS, w(16), ["F3", "Bb3", "D4"], .84, .86, .04, .06), (w(16), TEARS, ["G3", "C4", "E4"], .9, .96, .04, .05), (TEARS, 109.8, ["D3", "A3", "D4"], 1, .4, .03, 1.2), (HEARD, 115.6, ["Bb2", "F3"], .5, .2, .08, 1.8)]
    return {"horns": S.chorale(S.blank(), "horns", parts, -.15)}


CALLS = [(SLOW + .05, [("E5", 1.55), ("C5", 2.3)], .95, "near"), (64.55, [("A4", 1.6), ("G4", 1.25)], .44, "far"),
         (69.95, [("C5", 1.15), ("A4", .8), ("E5", .85)], .88, "near"), (74.35, [("Bb4", 1.1), ("C#5", 1.0), ("D5", 2.1)], 1, "near"),
         (TITLE - .3, [("A4", .3), ("F5", 2.0), ("E5", 1.25), ("C#5", 1.5)], .86, "near")]
SWELLS = [(LOST - .2, "F4", 5.0, .42)]


def singer():
    return S.man(CALLS, SWELLS)


def air():
    return S.clouds([(0, GOES + .4, ["A5", "D5"], .4, 1.6, 1), (GOES, OPENS, ["D5", "A4"], .38, 1.4, .5), (OPENS - .1, NEEDLES, ["C5", "F5"], .52, .4, 1), (SLOW - .05, NEARS + .3, ["D5", "F5"], .64, .06, .6), (NEARS, SHAKES + .2, ["C5", "A5"], .58, .4, .5), (SHAKES, 35.9, ["G5", "C5"], .54, .4, .4), (35.8, SHUT, ["A5", "C5"], .5, .4, .12), (SHUT, 40.4, ["A4", "D5"], .4, .3, 1), (BLASTS, FADES + .2, ["F#5", "A5"], .6, .06, .8),
                     (WINDOW - .4, SAYS, ["C5", "F5"], .44, 1.2, .8), (SAYS, 50.9, ["C5", "G5"], .4, .8, .8), (50.6, 54.2, ["D5", "Bb4"], .42, .8, .8), (54, 58.6, ["C5", "A4"], .42, .8, .8), (SAYS_3, TELLS + .2, ["C5", "A5"], .46, .8, .8), (TELLS, 66.3, ["D5", "Bb4"], .5, .5, .8), (66.2, DRAGGED + .3, ["C5", "G5"], .5, .5, .8), (DRAGGED, JOINED, ["A5", "D5"], .46, .6, .3), (JOINED, FILLS, ["F5", "C5"], .56, .3, .3), (FILLS, SHADOW, ["C6", "G5"], .56, .3, .3), (SHADOW, STRIKES, ["D6", "A5"], .62, .3, .3),
                     (STRIKES, 81.5, ["D6", "F5"], .6, .05, .6), (YARD, 86, ["F5", "C6"], .58, .4, .5), (NEARLY - .1, SPENT, ["E5", "A5"], .58, .3, .4), (SPENT, 91.5, ["D5", "A5"], .44, .5, 2.5), (90.85, LILY + 1, ["C5", "F5"], .36, 1.4, 1.4), (w(1), w(5), ["D5", "G5"], .36, 1, .8), (w(5) - .2, TITLE, ["A5", "D5"], .46, .8, .5), (TITLE - .1, w(13), ["D5", "F5"], .58, .3, .6), (w(13), CRACKS, ["E5", "A5"], .54, .4, .2),
                     (TEARS, 111, ["A5", "D5"], .6, .05, 2), (w(22) - .3, 119, ["D5", "F5"], .46, 1, 3)])


def crowd():
    return S.crowd([(OPENS, 13.8, ["F3", "A3", "C4"], "ah", .52, .2, 1.2), (BACK_IN, r(10), ["F3", "Bb3", "D4"], "ah", .74, .08, .15), (r(10), SLAMS, ["G3", "C4", "E4"], "ah", .78, .1, .1), (SLAMS, SLOW, ["G3", "Bb3", "D4"], "ah", .76, .08, .08), (SLOW, NEARS + .3, ["F3", "Bb3", "D4"], "ah", .8, .05, .8), (NEARS, SHAKES + .2, ["F3", "A3", "C4"], "oo", .6, .5, .5), (SHAKES, 36, ["G3", "C4", "E4"], "oo", .56, .5, .6),
                    (GATHERS, BLASTS, ["F3", "C4"], "uh", .46, 1, .1), (BLASTS, 43, ["F#3", "A3", "D4"], "ah", .74, .06, .8), (SAYS_3, 60.5, ["F3", "A3"], "oo", .36, 1.2, .6), (60.45, TELLS, ["F3", "A3", "C4"], "oo", .4, .6, .6), (TELLS, 64.7, ["F3", "Bb3", "D4"], "oo", .46, .6, .5), (64.6, 66.3, ["G3", "Bb3", "D4"], "oo", .46, .4, .4), (66.2, 68, ["G3", "Bb3", "E4"], "oo", .44, .4, .8),
                    (68.45, JOINED, ["D3", "A3"], "uh", .52, 1.2, .1), (JOINED, FILLS, ["F3", "A3", "C4"], "ah", .66, .2, .2), (FILLS, SHADOW, ["G3", "C4"], "ah", .72, .2, .15), (SHADOW, 75.45, ["G3", "Bb3", "D4"], "ah", .8, .1, .1), (75.45, WHITE + .05, ["A3", "C#4", "E4"], "ah", .86, .08, .15),
                    (STRIKES, 78.55, ["F3", "A3", "D4"], "ah", .9, .04, .2), (78.55, QUAKES, ["F3", "Bb3", "D4"], "ah", .84, .1, .15), (QUAKES, YARD, ["G3", "Bb3", "D4"], "ah", .84, .1, .12), (YARD, LEAKS, ["F3", "Bb3", "D4"], "ah", .9, .06, .12), (LEAKS, 84.65, ["G3", "C4", "E4"], "ah", .86, .1, .12), (84.65, NEARLY, ["F3", "A3", "C4"], "ah", .86, .1, .12), (NEARLY, SPENT + .1, ["A3", "C#4", "E4"], "ah", .9, .08, .5),
                    (TITLE, w(11), ["F3", "Bb3", "D4"], "ah", .66, .3, .3), (w(11), w(13), ["G3", "C4", "E4"], "ah", .62, .3, .3), (w(13), CRACKS, ["A3", "C#4", "E4"], "ah", .62, .3, .1), (CRACKS, w(16), ["F3", "Bb3", "D4"], "ah", .72, .06, .08), (w(16), TEARS, ["G3", "C4", "E4"], "ah", .8, .06, .06), (TEARS, 110.4, ["D3", "A3", "D4"], "ah", .88, .04, 1.8), (HEARD, 117.6, ["F3", "Bb3"], "oo", .46, 1, 2.6)])


def drums():
    hits = [(0, .4), (GOES, .5), (OPENS, .54), (NEEDLES, .84), (r(1, 2), .5), (HURRY, .66), (r(2, 2), .54)]
    for bar in range(3, 12):
        if bar != 8:
            hits += [(r(bar), .7 + .02 * bar), (r(bar, 2), .5 + .02 * bar)] + ([(r(bar, 3), .5)] if bar in (7, 9, 10, 11) else [])
    hits += [(KNOWS, .6), (SLOW, 1), (SHUT, 1), (GATHERS, .44), (40.03, .5), (40.4, .58), (40.78, .66), (BLASTS, 1), (FADES, .5), (DRAGGED, .5)] + [(f(k), .46 + .03 * (k - 4)) for k in range(4, 20, 2)] + [(f(17), .8), (f(19), .86), (f(20), .9)]
    hits += [(STRIKES, 1), (77.75, .84), (78.55, .86), (79.2, .84), (QUAKES, .92), (80.5, .7), (YARD, .96), (82.35, .7), (LEAKS, .92), (84.65, .8), (85.3, .74), (NEARLY, .96), (86.6, .7), (SPENT, .7), (w(5), .42), (TITLE, .82), (w(11), .6), (w(13), .66), (CRACKS, .9), (w(16), .95), (TEARS, 1), (HEARD, .8)]
    return S.drums(hits, [(NEEDLES, -12), (BACK_IN, -6), (SLOW, -4), (BLASTS, -4), (JOINED, -10), (STRIKES, -3), (YARD, -8), (TITLE, -9), (TEARS, -2)])


PLAYED = {"piano": piano, "singer": singer, "beds": S.beds, "violins": violins, "cellos": cellos, "horns": horns, "box": box, "hangs": hangs, "air": air, "crowd": crowd, "drums": drums}
DESK = scene.desk_with(without=("pluck",), voice_far=-33.5, box=-35.5)
DESK["voice_glide"] = scene.GLIDE
DESK["glass"] = (-28, 200, (4000, 0), .5, .5, 1.2)
SCORE = desk.Score(S.name, LENGTH, PLAYED, DESK, S.silent, scene.GIVE_WAY)
LEVEL = [(0, 2), (4, 2), (11, 1.5), (15, 1.5), (20, 1), (27, 0), (28.5, -1), (31.5, -1.5), (36, -.5), (38, 0), (41, -1), (44, 1), (46, 3), (58, 3), (62, 2), (66, .5), (69.5, 0), (71, -1), (76, -1.5), (87, -1.5), (88.5, 1), (90, 3), (97, 3), (100, 1), (102, -.5), (108.5, -.5), (110, 1), (116, 2), (LENGTH, 3)]

if __name__ == "__main__":
    SCORE.main(scene.levelled(LEVEL))
