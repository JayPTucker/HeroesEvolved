"""Not That Way: he has had enough, and the arm hasn't (reborn/LastNightGeometry.Climbs, client/reborn/LastNightFilm; Volume Two, Chapter Two). D minor, with the E
flat of the Endborn's king in it (the_landing.py), and D major where the light comes out to meet them. Between up_you_get.py and the_gap.py.

    py -3 -I tools/music/not_that_way.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/not_that_way.wav and .mp3. The clock is the film's own, seconds from its first tick.

Two hands. The arm's is in the bass: it takes hold on every pull (.85 s, PULL), and up the wall it is a step higher every time, D to D, eight steps to the octave: seven
pulls, and the eighth is the light. His own holds on to everything they pass: whatever the violins had hold of they still have when the arm has gone on, and
half a pull later they are dragged after it (LATE).

The man calls once, near, as there is something to stand on.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import scene  # noqa: E402
from scene import P, desk  # noqa: E402

FINGERS, GOES, WALL, OVER, OUT, SPREADS, FILM_ENDS = [.75, 1.1, 1.45, 1.8, 2.15], 2.2, 5.2, 10.3, 11.2, 11.6, 14.1
PULL, LATE = .85, .425
LENGTH = 19.0
DRAGS = [GOES + PULL * k for k in range(4)]
PULLS = [WALL + PULL * k for k in range(6)] + [OVER]

# The eight steps: (bass, cellos, violas).
STEPS = [("D1", ["D2", "A2"], ["F3", "A3"]), ("Eb1", ["Eb2", "Bb2"], ["G3", "Bb3"]), ("F1", ["F2", "C3"], ["A3", "C4"]), ("G1", ["G2", "D3"], ["Bb3", "D4"]),
         ("A1", ["A2", "E3"], ["C4", "E4"]), ("Bb1", ["Bb2", "F3"], ["D4", "F4"]), ("C2", ["C3", "G3"], ["E4", "G4"])]
CHORDS = [(0, "D1", ["D2", "A2"], [None, None])] + [(t, "D1" if k % 2 == 0 else "Eb1", ["D2" if k % 2 == 0 else "Eb2", "A2"], [None, "D3" if k % 2 == 0 else "C3"]) for k, t in enumerate(DRAGS)] + [(t, *step) for t, step in zip(PULLS, STEPS)] + [
    (SPREADS, "D1", ["D2", "A2"], ["F#3", "D4"]), (14.4, "D1", ["D2", "A2"], ["F#3", None]), (16.2, "D1", ["D2", "A2"], [None, None])]
SWELL = [(0, .3), (2.1, .34), (2.3, .5), (5, .5), (5.3, .6), (8.6, .72), (10.3, .9), (11.5, .96), (11.7, .92), (13.4, .8), (14.6, .6), (16.4, .42), (LENGTH, 0)]
# What his own hand has hold of.
HIS = ["A4", "Bb4", "C5", "D5", "E5", "F5", "G5"]


def tune():
    dragged = [(PULLS[k] + LATE, n, PULL if k < 6 else SPREADS - OVER - LATE, .02 * k) for k, n in enumerate(HIS)]
    return dragged + [(SPREADS, "A5", 2.4, .14)]


def melody():
    return [(t, P.midi(n), s) for t, n, s, _ in tune()]


S = scene.Scene("not_that_way", LENGTH, CHORDS, SWELL, 172)
harmony = S.harmony


def piano():
    lead = [(t, n, s + .5, .42 + w) for t, n, s, w in tune()]
    # "Please."
    lead += [(1.5, "F4", .7, .34), (2.2, "E4", .8, .34), (3.05, "D4", 1.4, .3)]
    # The light goes out from under them, both ways at once.
    out = [("D5", "D4"), ("E5", "B3"), ("F#5", "A3"), ("A5", "F#3"), ("B5", "E3"), ("D6", "D3")]
    lead += [(OUT + .2125 * k, pair[0], 1.8, .44 + .02 * k) for k, pair in enumerate(out)]
    hands = [(t, n, .5, .4 + .02 * k) for k, (t, n) in enumerate(zip(FINGERS, ["D2", "Eb2", "F2", "Ab2", "A2"]))]
    hands += [(t, low, 1.1, .58) for t, low in zip(DRAGS, ["D1", "Eb1", "D1", "Eb1"])] + [(t, P.midi(low) + 12, 1.1, .5) for t, low in zip(DRAGS, ["D1", "Eb1", "D1", "Eb1"])]
    for k, (t, step) in enumerate(zip(PULLS, STEPS)):
        hands += [(t, step[0], 1.0, .6 + .025 * k), (t, P.midi(step[0]) + 12, 1.0, .54 + .025 * k)]
    hands += [(OUT + .2125 * k, pair[1], 1.8, .4) for k, pair in enumerate(out)] + [(SPREADS, "D1", 5, .74), (SPREADS, "D2", 5, .66), (14.4, "D1", 4, .44)]
    return S.keys(lead, hands)


def box():
    up = ["D5", "F#5", "A5", "D6"]
    return S.struck([(OUT + .2125 * k, n, .36 + .02 * k) for k, n in enumerate(["D5", "E5", "F#5", "A5", "B5", "D6"])] + [(12.9 + .425 * k, up[k % 4], .32 - .02 * k) for k in range(8)],
                    [(SPREADS, "F#5", .4), (12.9, "A5", .34), (14.4, "D6", .28)], [(t, n, .6 + .03 * k) for k, (t, n) in enumerate(zip(FINGERS, ["D2", "Eb2", "F2", "Ab2", "A2"]))] + [(t, "D2", .6) for t in DRAGS])


def violins():
    out = S.blank()
    held = [(t, n, s) for t, n, s, _ in tune()]
    S.section(out, "violins", [(1.5, "F4", .7), (2.2, "E4", .85), (3.05, "D4", .85), (3.9, "E4", .85), (4.75, "F4", .85)] + held, [(1.5, .18), (3, .28), (5.6, .4), (8, .6), (10.3, .82), (11.6, 1), (13, .8), (14.2, .4)], -.25, attack=.14, overlap=.3, first=.5, last=1.8)
    S.section(out, "violas", [(t, P.midi(n) - 12, s) for t, n, s in held], [(5.6, .4), (8, .6), (10.3, .8), (11.6, .92), (14, .4)], .1, attack=.14, overlap=.3, first=.3, last=1.6)
    # One of them on either side.
    S.section(out, "violins", [(OUT, "D5", .8), (12, "F#5", 2.4)], [(OUT, .4), (12.4, .7), (14.2, .4)], .6, attack=.3, overlap=.4, first=.4, last=2)
    return {"violins": out}


def cellos():
    out, motor = S.blank(), S.blank()
    S.section(out, "cellos", [(t, P.midi(low) + 12, PULL if k != 3 else WALL - DRAGS[3]) for k, (t, low) in enumerate(zip(DRAGS, ["D1", "Eb1", "D1", "Eb1"]))] + [(t, P.midi(step[0]) + 24 if k < 5 else P.midi(step[0]) + 12, PULL if k < 6 else SPREADS - OVER) for k, (t, step) in enumerate(zip(PULLS, STEPS))]
              + [(SPREADS, "D3", 2.6)], [(2.2, .5), (5.2, .6), (8.6, .8), (11.6, .92), (13.6, .5)], .2, attack=.06, overlap=.16, first=.08, last=1.6)
    bows = []
    for k in range(30):                                                        # four to a pull, up the wall
        t = WALL + k * PULL / 4
        q = S.chord(t)
        bows.append((t, [q[1] + 12, q[2], q[3], q[2]][k % 4], .11, .4 + .016 * k + (.14 if k % 4 == 0 else 0)))
    for k in range(28):                                                        # and on the light, on and down into the fight
        t = SPREADS + k * PULL / 4
        bows.append((t, ["D3", "A3", "F#3" if t < 16 else "D3", "A3"][k % 4], .11, max(.08, .84 - .028 * k)))
    return {"cello_song": out, "motor": S.short(motor, bows)}


def horns():
    parts = [(t, t + PULL * .8, [P.midi(step[0]) + 24 if k < 3 else P.midi(step[0]) + 12, P.midi(step[1][1]) + (12 if k < 3 else 0)], .44 + .06 * k, .4 + .06 * k, .07, .2) for k, (t, step) in enumerate(zip(PULLS, STEPS))]
    return {"horns": S.chorale(S.blank(), "horns", parts + [(SPREADS, 14, ["D3", "A3", "F#4"], .84, .5, .1, 2)], -.15)}


CALLS = [(OUT + .02, [("D5", .3), ("E5", 1.45), ("D5", 1.5)], .84, "near")]


def singer():
    return S.man(CALLS)


def air():
    return S.clouds([(.2, 5.2, ["D4", "A4"], .36, 1, .6), (WALL, OVER, ["D5", "A4"], .4, 2, .5), (OUT, 16.6, ["F#5", "A5"], .54, .5, 2.6)])


def crowd():
    return S.crowd([(7.75, 9.45, ["G3", "C4", "E4"], "uh", .42, .8, .3), (9.45, 11.3, ["F3", "C4", "D4"], "ah", .56, .4, .3), (OUT + .1, 14.6, ["F#3", "A3", "D4"], "ah", .72, .35, 2.4)])


def drums():
    return S.drums([(t, .5) for t in DRAGS] + [(t, .6 + .04 * k) for k, t in enumerate(PULLS)] + [(SPREADS, 1), (13.3, .5), (15, .4)], [(SPREADS, -5)])


PLAYED = {"piano": piano, "singer": singer, "beds": S.beds, "violins": violins, "cellos": cellos, "horns": horns, "box": box, "air": air, "crowd": crowd, "drums": drums}
SCORE = desk.Score(S.name, LENGTH, PLAYED, scene.desk_with(without=("light",), motor=-27, pluck=-27), S.silent, scene.GIVE_WAY)
LEVEL = [(0, 3.5), (5, 3), (8, 1.5), (10.3, 0), (LENGTH, 0)]

if __name__ == "__main__":
    SCORE.main(scene.levelled(LEVEL))
