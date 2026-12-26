"""A Lamp in the Window: that night, upstairs in Peter's shop, and the last page (reborn/MendGeometry's second half, client/reborn/MendFilm; Volume Two, Chapter Two).
D minor and F major, which are the same three notes but one. It ends the chapter, and what_he_held.py comes before it.

    py -3 -I tools/music/a_lamp_in_the_window.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/a_lamp_in_the_window.wav and .mp3. The clock is the film's own, seconds from its first tick.

There is a clock downstairs, all through the night, and it is the film's own sound: a tick to a second. So a beat is a second here, and there is no other.

The page is THE GAP (the_gap.py): a D to the right and an A to the left. Somebody's shadow is on it, and an F comes up between them, as slowly as she does; his finger is on it, and it
fits (FITS). He lowers the page, and there she is, and the piano has her tune, which begins on that note (the_name_on_the_sign.py).

He burns it from the gap outward: the F is drawn off its place and goes, and then the two with their arms out. Then he puts a blanket over her, and her tune has the end it had when
there was only one man in town who could do it. It gets home as her hand is in his. The window has what the shop's window had before.

And then the title: the fifth again, low down, everyone; and a second later, by itself, in the middle of it, the F.

The man calls near as it burns, and over the title.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import scene  # noqa: E402
from scene import P, desk  # noqa: E402

LAMP, TURNS_DOWN, PAGE, OPEN, AGAINST, SHADOW, FINGER, FITS, LOWERS, LOWERED, FACE, AT_HER, AT_STOVE, STOVE, DOOR, IN, CATCHES, BURNT, COVERS, HOLDS, HELD_FAST, WINDOW, BLACK, TITLE, FILM_ENDS = \
    .5, 2.2, 4.4, 6.5, 7.3, 8.6, 11.9, 12.8, 15.4, 16.5, 20.0, 22.0, 24.9, 26.4, 27.1, 28.4, 29.5, 35.7, 36.5, 39.6, 40.7, 43.8, 48.6, 49.8, 55.0
LENGTH = 63.0

CHORDS = [
    (0, None, ["F2", "C3"], ["A3", "C4"]), (2, None, ["Bb2", "F3"], ["A3", "D4"]), (PAGE, None, ["D3", "A3"], [None, None]), (SHADOW, "D1", ["D2", "A2"], [None, None]), (FITS, "D1", ["D2", "A2"], ["F3", "D4"]),
    (LOWERS, "Bb1", ["Bb2", "F3"], ["A3", "D4"]), (19, "C2", ["C3", "G3"], ["C4", "E4"]), (21, "Bb1", ["Bb2", "F3"], ["Bb3", "D4"]), (24, "G1", ["G2", "D3"], ["Bb3", "D4"]), (STOVE, "A1", ["A2", "E3"], ["A3", "D4"]), (28.2, "A1", ["A2", "E3"], ["G3", "C#4"]),
    (CATCHES, "D1", ["D2", "A2"], ["F3", "D4"]), (31, "Bb1", ["Bb2", "F3"], ["D4", "F4"]), (32.5, "G1", ["G2", "D3"], ["Bb3", "D4"]), (34, "A1", ["A2", "E3"], ["A3", "D4"]), (BURNT, "D1", ["D2", "A2"], [None, None]),
    (37, "Bb1", ["Bb2", "F3"], ["D4", "F4"]), (39, "C2", ["C3", "G3"], ["Bb3", "E4"]), (41, "F1", ["F2", "C3"], ["A3", "C4"]), (44, "Bb1", ["Bb2", "F3"], ["A3", "D4"]), (46, "C2", ["C3", "G3"], ["C4", "E4"]),
    (48, "D2", ["D3", "A3"], [None, None]), (TITLE, "D1", ["D2", "A2"], [None, "D4"]), (55.5, "D1", ["D2", "A2"], [None, None]),
]
SWELL = [(0, .3), (4, .3), (6.5, .26), (8.6, .3), (12.7, .42), (13, .5), (15.2, .4), (16.5, .46), (20, .4), (24, .34), (26.4, .36), (29.3, .48), (29.8, .6), (32.5, .78), (34, .72), (35.6, .36), (37, .34), (39, .44), (41.1, .54), (43.6, .34), (48, .3), (49.5, .5), (49.85, .94), (52, .72), (55, .46), (58, .3), (LENGTH, 0)]
# Her tune, a beat to a second: (second, note, seconds, weight).
HERS = [(16.45, "A4", .5, -.02), (17, "F5", 2, .05), (19, "E5", 1, 0), (20, "C5", 1, -.03), (21, "D5", 3, .02), (24, "A4", 1, -.05), (25, "D5", 1.4, -.05)]
HOME = [(37, "A4", 1, .02), (38, "G4", .5, -.02), (38.5, "F4", .5, -.03), (39, "Bb4", 1, .05), (40, "A4", .5, 0), (40.5, "G4", .5, 0), (41, "F4", 2.6, .04)]
LAST = [(44, "F5", 2, -.04), (46, "E5", 1, -.06), (47, "C5", 1, -.08), (48, "A4", 1.6, -.09)]


def tune():
    return HERS + HOME + LAST


def melody():
    return [(t, P.midi(n), s) for t, n, s, _ in tune()]


S = scene.Scene("a_lamp_in_the_window", LENGTH, CHORDS, SWELL, 178)
harmony = S.harmony


def piano():
    lead = [(t, n, s + .9, .44 + w) for t, n, s, w in tune()]
    lead += [(1, "C5", 1.6, .32), (2, "A4", 1.6, .32), (3, "F4", 1.8, .3), (AGAINST - .3, "D4", 3, .32), (8, "A4", 3, .32), (SHADOW + 1.4, "F4", 3, .34), (12, "F4", 1.2, .36), (FITS, "F4", 3, .5), (FITS, "F5", 3, .42), (14, "D4", 1.8, .34)]
    lead += [(TITLE + 1.2, "F5", 5, .56), (TITLE + 1.2, "F4", 5, .5), (55, "F5", 5, .36)]
    hands = [(0, "F2", 2.4, .34), (2, "Bb2", 2.4, .34), (PAGE, "D3", 3, .32), (SHADOW, "D2", 4, .34), (FITS, "D1", 3, .5), (FITS, "D2", 3, .44)]
    for t, end in ((LOWERS, 19), (19, 21), (21, 24), (24, STOVE), (37, 39), (39, 41), (41, 44), (44, 46), (46, 48)):      # with the clock: low, and two after it
        q = S.chord(t + .1)
        v = .4 if t < 24 else .36 if t < 30 else .4 if t < 44 else .33
        k = 0
        while (at := t + k if t != LOWERS else (LOWERS if k == 0 else 15.0 + k)) < end - .1:
            hands.append((at, q[0] if k == 0 else q[1 + (k - 1) % 3], 1.8, v - (.05 if k else 0)))
            if t >= 37 or 17 <= at < 24:
                hands.append((at + .5, q[-1 - k % 2], 1.1, v - .1))
            k += 1
    hands += [(STOVE, "A1", 2, .36), (28.2, "A1", 2, .4)]
    for k in range(25):                                                        # it burns
        t = CATCHES + .25 * k
        q = S.chord(t)
        v = .4 + .2 * float(scene.curve([(CATCHES, 0), (32.5, 1), (34, .7), (BURNT, -.2)])(t))
        if any(abs(t - c[0]) < .13 for c in CHORDS):
            hands += [(t, q[0], 1.6, v + .1), (t, q[0] + 12, 1.6, v + .04)]
        else:
            hands.append((t, q[1:][k % (len(q) - 1)] + (12 if k % 4 == 3 else 0), .7, v - .04))
    hands += [(BURNT, "D2", 3, .34), (48, "D2", 3, .34), (TITLE, "D1", 9, .82), (TITLE, "D2", 9, .72), (TITLE, "A1", 9, .6), (55.5, "D1", 7, .4)]
    return S.keys(lead, hands)


def box():
    return S.struck([(t, n, .34 + w) for t, n, _, w in HERS[1:]] + [(t, n, .32 + w) for t, n, _, w in HOME] + [(t, n, .36 + w) for t, n, _, w in LAST] + [(FITS, "F4", .5), (TITLE + 1.2, "F4", .56), (55, "F4", .4)],
                    [(OPEN, "D5", .3), (OPEN + .5, "A5", .3), (FITS, "F5", .4), (17, "C6", .26), (21, "A5", .26), (41, "C6", .32), (44, "A5", .28), (48, "D5", .26), (TITLE + 1.2, "F5", .5), (55, "F5", .36)])


def violins():
    out, light = S.blank(), S.blank()
    # The page: her on the one side, and on the other.
    two = [(OPEN - .6, .08), (8, .26), (12, .34), (FITS, .44), (LOWERS, .24), (16.4, .08)]
    S.section(out, "violins", [(OPEN - .6, "A5", LOWERED - OPEN)], two, -.6, first=1.2, last=1.2)
    S.section(out, "violas", [(OPEN - .3, "D5", LOWERED - OPEN)], two, .6, first=1.2, last=1.2)
    S.section(out, "violas", [(SHADOW, "F4", LOWERS - SHADOW)], [(SHADOW, .04), (FINGER, .34), (FITS, .54), (LOWERS, .3)], 0, first=2.4, last=.8)
    S.section(out, "violins", [(t, n, s) for t, n, s, _ in HERS[1:5]], [(17, .3), (19, .4), (22, .36), (24, .14)], -.2, attack=.2, overlap=.3, first=.8, last=1.2)
    # It burns from the middle.
    burns = [(DOOR, .1), (CATCHES, .4), (31, .66), (32.6, .9), (34, .8), (BURNT, .24), (37, .05)]
    S.section(light, "violins", [(DOOR, "F5", 6)], [(DOOR, .1), (CATCHES, .56), (30.4, .7), (31.6, .3), (32.4, .05)], 0, first=1.2, last=.4)
    light = scene.bend(light, [(CATCHES, 0), (30, -.4), (31.2, -1), (32.6, -2)])
    S.section(out, "violins", [(DOOR + .2, "A5", 6.7), (34, "A5", 1.7)], burns, -.6, attack=.3, overlap=.4, first=1.2, last=1.8)
    S.section(out, "violas", [(DOOR + .4, "D5", 6.5), (34, "D5", 1.7)], burns, .6, attack=.3, overlap=.4, first=1.2, last=1.8)
    # And he covers her up.
    S.section(out, "violins", [(t, P.midi(n) + 12, s) for t, n, s, _ in HOME], [(37, .24), (39, .4), (41, .46), (43.6, .1)], -.2, attack=.18, overlap=.28, first=.8, last=1.6)
    S.section(out, "violas", [(t, n, s) for t, n, s, _ in HOME], [(37, .28), (39, .44), (41, .5), (43.6, .1)], .15, attack=.18, overlap=.28, first=.8, last=1.6)
    # The title: the two of them, everyone; and what is between them.
    name = [(BLACK, .1), (TITLE - .1, .6), (TITLE + .1, .94), (52, .7), (55, .4), (59, .1)]
    S.section(out, "violins", [(BLACK, "A4", TITLE - BLACK), (TITLE, "A5", 7)], name, -.6, attack=.06, overlap=.1, first=.9, last=4)
    S.section(out, "violas", [(BLACK, "D4", TITLE - BLACK), (TITLE, "D5", 7)], name, .6, attack=.06, overlap=.1, first=.9, last=4)
    S.section(out, "violins", [(TITLE + 1.2, "F5", 6)], [(51, .3), (52.4, .66), (55, .44), (58, .12)], 0, first=.5, last=4)
    return {"violins": out, "light": light}


def cellos():
    out, motor = S.blank(), S.blank()
    S.section(out, "cellos", [(FITS, "F3", 2.4), (LOWERS, "D3", 2.6), (18, "F3", 1), (19, "G3", 1), (FACE, "E3", 1), (21, "F3", 2), (23, "D3", 1), (24, "Bb2", 2.3), (STOVE, "A2", 2.9)], [(12.7, .4), (15, .34), (20, .4), (23, .34), (28, .36)], .2, attack=.24, overlap=.34, first=.4, last=.6)
    S.section(out, "cellos", [(CATCHES, "D4", 1.5), (31, "F4", 1), (32, "D4", .5), (32.5, "Bb3", 1.5), (34, "A3", 1.7)], [(CATCHES, .5), (32.5, .88), (34, .66), (BURNT, .2)], .2, attack=.14, overlap=.24, first=.3, last=1.4)
    S.section(out, "cellos", [(37, "F3", 2), (39, "G3", 1), (40, "E3", 1), (41, "F3", 3), (44, "D3", 2), (46, "C3", 2)], [(37, .26), (39, .4), (41, .46), (44, .3), (48, .1)], .2, attack=.24, overlap=.34, first=.8, last=1.6)
    S.section(out, "cellos", [(TITLE, "D3", 6)], [(TITLE, .9), (52, .6), (56, .2)], .2, first=.06, last=3)
    bows = []
    for k in range(27):
        t = CATCHES + .25 * k
        q = S.chord(t)
        v = float(scene.curve([(CATCHES, .3), (32.5, .8), (34, .62), (36, .06)])(t))
        bows.append((t, [q[1] + 12, q[2], q[-1], q[2]][k % 4], .12, v + (.08 if k % 4 == 0 else 0)))
    return {"cello_song": out, "motor": S.short(motor, bows)}


def horns():
    return {"horns": S.chorale(S.blank(), "horns", [(FITS, LOWERS, ["D3", "F3"], .4, .2, .3, 1), (31, 32.5, ["F3", "Bb3"], .5, .7, .4, .2), (32.5, 34, ["G3", "D4"], .72, .6, .15, .2), (34, BURNT, ["E3", "A3"], .56, .24, .2, 1), (41, 43.6, ["C3", "A3"], .34, .22, .5, 1.4),
                                                    (BLACK, TITLE, ["D3", "A3"], .2, .7, .8, .1), (TITLE, 56, ["D3", "A3"], .92, .3, .05, 3)], -.15)}


CALLS = [(30.1, [("D5", .3), ("E5", 2.0), ("D5", 1.6)], .84, "near"), (TITLE + 1.75, [("G4", .3), ("Bb4", 2.2), ("A4", 2.0)], .84, "near")]


def singer():
    return S.man(CALLS)


def air():
    return S.clouds([(0, PAGE, ["C5", "F5"], .4, .8, 1.6), (PAGE, SHADOW + 1, ["A5", "D5"], .4, 1.6, 2), (SHADOW, LOWERS, ["D5", "F5"], .44, 3, 1), (LOWERS, 24, ["D5", "F5"], .42, 1, 2), (24, CATCHES, ["D5", "A4"], .4, 1.4, .6), (CATCHES, BURNT, ["D5", "A5"], .54, .4, 1.4),
                     (37, BLACK, ["C5", "F5"], .42, 1.4, 1), (BLACK, 60, ["D5", "A5"], .56, 1.2, 3)])


def crowd():
    return S.crowd([(FITS, LOWERS, ["D3", "F3", "A3"], "oo", .46, .4, 1.2), (31, 32.5, ["F3", "Bb3", "D4"], "ah", .56, .8, .3), (32.5, 34.2, ["G3", "Bb3", "D4"], "ah", .66, .2, .6), (34, BURNT, ["E3", "A3", "D4"], "uh", .5, .4, 1.2), (41, 44, ["F3", "A3", "C4"], "oo", .46, .8, 1.6),
                    (TITLE, 56, ["D3", "A3", "D4"], "ah", .8, .06, 3), (TITLE + 1.2, 56, ["F3"], "ah", .6, .6, 3)])


def drums():
    return S.drums([(FITS, .46), (CATCHES, .5), (31, .54), (32.5, .66), (34, .5), (TITLE, 1), (55.5, .4)], [(32.5, -13), (TITLE, -5)])


PLAYED = {"piano": piano, "singer": singer, "beds": S.beds, "violins": violins, "cellos": cellos, "horns": horns, "box": box, "air": air, "crowd": crowd, "drums": drums}
SCORE = desk.Score(S.name, LENGTH, PLAYED, scene.desk_with(without=("pluck",), light=-28, box=-33), S.silent, scene.GIVE_WAY)
LEVEL = [(0, 1), (4, 1.5), (12, 1), (13, 0), (28, 0), (30, -2.5), (31, -4.5), (34, -4.5), (36, -.5), (38, 0), (43, 0), (48.6, 0), (49.7, -2), (52, -2), (56, 0), (LENGTH, 1)]

if __name__ == "__main__":
    SCORE.main(scene.levelled(LEVEL))
