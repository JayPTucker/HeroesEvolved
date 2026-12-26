"""Up You Get: Guynorman has his arm round the light, as you hold a child who has dropped off (reborn/LastNightGeometry.Pulls, client/reborn/LastNightFilm; Volume Two,
Chapter Two). D major until he pulls, and then D minor. not_that_way.py and the_gap.py are the other two films of that night.

    py -3 -I tools/music/up_you_get.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/up_you_get.wav and .mp3. The clock is the film's own, seconds from its first tick.

A lullaby, and it rocks in the time he wound the light in with (1.3 s, ROCK: come_down_love.py). It is Lily's tune (nine_evenings.py) where it got home (over_there.py), and
it gets home here too, on "Home". Her light is one note over it, an F sharp, the third of the chord: it is what makes it major. He pulls, and the note is drawn
down off its place, and does not come back to it: an F. Nothing else has to change for everything to be different.

Then it is minutes. A beat is half a second, and he asks three times, the same three notes, two seconds apart, and each time there is other ground under them.

The man calls twice (CALLS): far off, on the way up the wall; and near, as the sky drops.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import scene  # noqa: E402
from scene import P, desk  # noqa: E402

COLD, WALL, CROWN, YARD, STIRS, PULLS, LURCHES, SEES, ASKS, AGAIN, THRICE, STEPS, LANDS, FILM_ENDS = 1.3, 3.7, 6.4, 10.3, 13.4, 15.0, 16.1, 20.4, 22.1, 24.1, 26.1, 27.4, 28.7, 29.8
ROCK, EIGHTH = 1.3, 1.3 / 6
LENGTH = 35.0


def rock(bar, eighth=0.0):
    """The second of an eighth of a bar of the lullaby; bar 0 is where we see him."""
    return CROWN + bar * ROCK + eighth * EIGHTH


CHORDS = [
    (0, None, ["D3", "A3"], [None, None]), (rock(-4), None, ["D3", "A3"], [None, "F#4"]), (rock(-2), None, ["F#2", "D3"], ["A3", "F#4"]),
    (rock(0), "D2", ["D3", "A3"], ["F#3", "D4"]), (rock(1), "B1", ["B2", "F#3"], ["D4", "F#4"]), (rock(2), "G1", ["G2", "D3"], ["B3", "D4"]), (rock(3), "E1", ["E2", "B2"], ["G3", "D4"]), (rock(4), "A1", ["A2", "E3"], ["G3", "C#4"]),
    (STIRS, "D1", ["D2", "A2"], ["F#3", "D4"]), (PULLS + .3, "D1", ["D2", "A2"], ["F3", "D4"]),
    (LURCHES, "Bb1", ["Bb2", "F3"], ["D4", "F4"]), (18.1, "G1", ["G2", "D3"], ["Bb3", "D4"]), (20.1, "A1", ["A2", "F3"], ["C4", "F4"]),
    (ASKS, "D1", ["D2", "A2"], ["F3", "D4"]), (AGAIN, "Bb1", ["Bb2", "F3"], ["D4", "F4"]), (THRICE, "G1", ["G2", "D3"], ["F3", "D4"]), (STEPS, "A1", ["A2", "E3"], ["G3", "C#4"]),
    (LANDS, "D1", ["D2", "A2"], ["F3", "D4"]), (31, "D1", ["D2", "A2"], [None, None]),
]
SWELL = [(0, .2), (1.2, .28), (6.2, .34), (6.6, .4), (10.3, .4), (13.4, .42), (14.9, .4), (15.9, .7), (16.2, .98), (17.4, .8), (20.2, .56), (22, .44), (24.1, .5), (26.1, .64), (27.4, .76), (28.6, .94), (28.8, 1), (30, .72), (32.4, .4), (LENGTH, 0)]
# Her tune, by the lullaby's bars: (bar, eighth, note, eighths, weight). It gets home as he says so.
TUNE = [(-4, 0, "A4", 4, -.06), (-4, 4, "F#4", 2, -.08), (-3, 0, "D4", 5, -.08), (0, 0, "A4", 4, 0), (0, 4, "F#4", 2, -.03), (1, 0, "D4", 4, -.02), (1, 4, "E4", 2, -.02), (2, 0, "F#4", 2, 0), (2, 2, "G4", 4, .03), (3, 0, "E4", 4, 0), (3, 4, "B3", 2, -.03), (4, 0, "C#4", 8, 0)]
HOME = (STIRS, "D4", 1.6, .02)
# What he asks: the tune's first three notes, in the minor.
QUESTIONS = [(ASKS, ["A4", "F4", "D4"], .0), (AGAIN, ["Bb4", "F4", "D4"], .04), (THRICE, ["A4", "F4", "D4"], .1)]


def tune():
    asked = [(t + (0, .5, 1)[k], n, (.5, .5, .9 if t < THRICE else .3)[k], w) for t, notes, w in QUESTIONS for k, n in enumerate(notes)]
    return [(rock(b, e), n, k * EIGHTH, w) for b, e, n, k, w in TUNE] + [HOME] + asked


def melody():
    return [(t, P.midi(n), s) for t, n, s, _ in tune()]


S = scene.Scene("up_you_get", LENGTH, CHORDS, SWELL, 170)
harmony = S.harmony


def piano():
    lead = [(t, n, s + .8, .44 + w) for t, n, s, w in tune()]
    lead += [(t, P.midi(n) + 12, s + .5, .4 + w) for t, n, s, w in tune() if t > THRICE - .1] + [(STEPS, "E5", 1.2, .56), (STEPS + .65, "C#5", 1.2, .58), (LANDS, "D5", 3.5, .62)]
    hands = []
    for bar in range(-4, 5):                                                   # it rocks: low, and back
        q = S.chord(rock(bar) + .05)
        for e, n, v in ((0, q[0], .36), (2, q[1], .3), (3, q[0] + 12 if q[0] < 45 else q[1], .3), (5, q[-2], .28)):
            hands.append((rock(bar, e), n, 1.3, v - (.05 if bar < 0 else 0)))
    hands += [(STIRS, "D2", 3, .36), (LURCHES, "Bb1", 5, .8), (LURCHES, "Bb2", 5, .7), (18.1, "G1", 4, .54), (20.1, "A1", 4, .46), (ASKS, "D1", 3, .44), (AGAIN, "Bb1", 3, .5), (THRICE, "G1", 2.5, .58), (STEPS, "A1", 2, .62), (LANDS, "D1", 6, .8), (LANDS, "D2", 6, .72)]
    return S.keys(lead, hands)


def box():
    ring = [(t, n, .4 + w) for t, n, _, w in tune() if t < PULLS]
    return S.struck(ring, [(rock(b), n, .2) for b, n in ((-2, "A5"), (0, "F#5"), (2, "D6"), (4, "E5"))] + [(STIRS, "F#5", .3)], [(t, "D2", .4 + w) for t, _, w in QUESTIONS])


def violins():
    out, light = S.blank(), S.blank()
    # Her light: he draws it down two half steps, and lets it go as far as the one between.
    S.section(light, "violins", [(rock(-1), "F#5", 15.4)], [(5, .16), (7, .4), (13, .4), (15, .46), (16, .8), (17.6, .56), (20.4, .3), (21, .16)], -.2, first=1.6, last=1.6)
    P.cloud(light, rock(-1), 14.4, ["F#6"], "violins", .24, 2, 2.5, .4, 4200, seed=1701)
    light = scene.bend(light, [(PULLS, 0), (PULLS + .3, -.25), (LURCHES - .25, -1.75), (LURCHES, -2), (17.1, -2), (18.8, -1.35), (SEES, -1)])
    # The sky comes down.
    S.section(out, "violins", [(LURCHES, "D5", 2), (18.1, "Bb4", 1), (19.1, "G4", 1), (20.1, "F4", 1.6)], [(LURCHES, .94), (17.2, .7), (19, .5), (21, .28)], -.25, attack=.2, overlap=.3, first=.08, last=1)
    S.section(out, "violas", [(LURCHES, "F4", 2), (18.1, "D4", 2), (20.1, "C4", 1.6)], [(LURCHES, .9), (17.2, .66), (21, .28)], .1, attack=.2, overlap=.3, first=.08, last=1)
    for (t, notes, _), v in zip(QUESTIONS, (.34, .46, .66)):
        S.section(out, "violas", [(t + (0, .5, 1)[k], n, (.5, .5, .85 if t < THRICE else .3)[k]) for k, n in enumerate(notes)], [(t, v), (t + 1.8, v - .1)], .1, attack=.12, overlap=.2, first=.2, last=.5)
    S.section(out, "violins", [(THRICE, "A5", .5), (THRICE + .5, "F5", .5), (THRICE + 1, "D5", .3), (STEPS, "E5", .65), (STEPS + .65, "G5", .65), (LANDS, "A5", 2.2)], [(THRICE, .4), (STEPS, .7), (LANDS - .1, .94), (30, .6), (31, .3)], -.25, attack=.1, overlap=.18, first=.3, last=2)
    return {"violins": out, "light": light}


def cellos():
    out, motor = S.blank(), S.blank()
    S.section(out, "cellos", [(rock(2), "D3", 1.3), (rock(3), "G3", 1.3), (rock(4), "E3", 1.8), (STIRS, "F#3", 1.6)], [(9, .24), (11, .36), (13.4, .4), (15, .3)], .2, attack=.3, overlap=.4, first=1.2, last=.5)
    S.section(out, "cellos", [(SEES, "F3", 1.7), (ASKS, "D3", 2), (AGAIN, "D3", 1), (AGAIN + 1, "F3", 1), (THRICE, "G3", 1.3), (STEPS, "A3", 1.3), (LANDS, "D3", 2)], [(20.4, .3), (24, .44), (26.1, .62), (28.6, .9), (30.5, .4)], .2, attack=.18, overlap=.28, first=.6, last=1.6)
    beats = [LURCHES + .25 * k for k in range(40)] + [THRICE + .26 * k for k in range(10)] + [LANDS + .25 * k for k in range(14)]
    loud = scene.curve([(16, .66), (17.2, .46), (20.4, .3), (22.1, .3), (24.1, .4), (26.1, .54), (28.6, .86), (28.8, .8), (30.2, .5), (32.3, .1)])
    bows = []
    for k, t in enumerate(beats):
        q = S.chord(t)
        bows.append((t, [q[1], q[2], q[3], q[2]][k % 4] if len(q) > 3 else q[1 + k % 2], .13, float(loud(t)) + (.08 if k % 4 == 0 else 0)))
    return {"cello_song": out, "motor": S.short(motor, bows)}


def horns():
    return {"horns": S.chorale(S.blank(), "horns", [(LURCHES, 19.6, ["Bb2", "F3", "D4"], .86, .3, .06, .8), (THRICE, STEPS, ["G3", "D4"], .4, .6, .4, .2), (STEPS, LANDS, ["A3", "E4"], .6, .9, .15, .15), (LANDS, 31, ["D3", "A3"], .86, .3, .05, 1.5)], -.15)}


CALLS = [(3.95, [("A4", .3), ("B4", 1.1), ("A4", 1.0)], .3, "far"), (16.55, [("D5", .3), ("E5", 1.5), ("D5", 1.5)], .84, "near")]


def singer():
    return S.man(CALLS)


def air():
    return S.clouds([(.2, 6.2, ["F#4", "A4"], .4, 1.4, 1.2), (6, 14.6, ["F#4", "D5"], .46, 1.4, .8), (LURCHES - .4, 20, ["D5", "F5"], .56, .4, 2), (24, LANDS, ["D5", "A4"], .44, 2.4, .3), (LANDS, 32, ["D5", "A5"], .5, .1, 2.4)])


def crowd():
    return S.crowd([(LURCHES - .1, 19.4, ["F3", "Bb3", "D4"], "ah", .72, .12, 2.4), (THRICE, STEPS, ["G3", "Bb3", "D4"], "ah", .5, .8, .3), (STEPS, LANDS, ["A3", "C#4", "E4"], "ah", .62, .3, .15), (LANDS, 30.6, ["D3", "A3", "F4"], "ah", .7, .1, 2.4)])


def drums():
    return S.drums([(LURCHES, 1), (16.5, .7), (18.1, .5), (ASKS, .46), (AGAIN, .52), (THRICE, .6), (THRICE + 1, .5), (STEPS, .66), (STEPS + .65, .66), (LANDS, 1), (30.7, .4)], [(LURCHES, -8), (LANDS, -5)])


PLAYED = {"piano": piano, "singer": singer, "beds": S.beds, "violins": violins, "cellos": cellos, "horns": horns, "box": box, "air": air, "crowd": crowd, "drums": drums}
SCORE = desk.Score(S.name, LENGTH, PLAYED, scene.desk_with(light=-26, box=-27, voice_far=-33), S.silent, scene.GIVE_WAY)
LEVEL = [(0, 2), (3.7, 2), (6.4, 0), (15.6, 0), (16.1, -2), (18, -2), (20, 0), (25, 0), (28.5, -1.5), (30, -1), (32, 0), (LENGTH, 0)]

if __name__ == "__main__":
    SCORE.main(scene.levelled(LEVEL))
