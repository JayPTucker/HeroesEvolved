"""Somewhere Else: everyone is down, and the Dragon throws them off the End (endgame/CastOffGeometry, client/hole/CastOffFilm). D minor, and F for waking up at home.

    py -3 -I tools/music/somewhere_else.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/somewhere_else.wav and .mp3. The clock is the film's own, seconds from the cut to black it begins with.

"STILL BREATHING? THEN GO AND DO IT SOMEWHERE ELSE." They have lost, and nobody is going to play them a lament for it: there is a low D, and the four notes the Dragon began with when it first spoke to them
(what_you_carried.py), in the same cellos, a little slower. It said a good deal then. Now it hasn't much to say.

THE FIRST BEAT OF ITS WINGS (BEATS) is the one great beat there is. The man goes with them: a step up, as they leave the ground, and then a sixth down, over the rim. As the lens drops under them everything
but him and one line of strings lets go; and that line climbs, because what is over their heads is the island, going away.

IT GOES ON THROUGH THE DARK AND THE LOADING, so the last part keeps to nothing (client/sound/SceneMusic, `carried`). They have every life back and everything they carried. So a piano has the great tune, the first
two bars, very quietly, in the major: it is home, and it is still up there.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import scene  # noqa: E402
from scene import P, desk  # noqa: E402

SEEN, LANDS, BOWS, SPEAKS, RAISES, BEATS, OUTSIDE, BELOW, DARK, HOME = 1.2, 3.1, 3.6, 4.6, 9.2, 10.3, 10.95, 12.6, 14.9, 15.5
WAKES, BEAT = 17.4, .92
LENGTH = 32.0


def h(beat):
    return WAKES + BEAT * beat


CHORDS = [
    (0, "D1", ["D2", "A2"], [None, None]), (LANDS, "Bb1", ["Bb2", "F3"], [None, "D4"]), (SPEAKS, "D1", ["D2", "A2"], ["F3", None]), (7.0, "G1", ["G2", "D3"], ["Bb3", None]), (RAISES, "A1", ["A2", "E3"], ["A3", "C#4"]),
    (BEATS, "Bb1", ["Bb2", "F3"], ["D4", "F4"]), (BELOW, "F1", ["F2", "C3"], ["A3", "C4"]), (DARK, "D1", ["D2", "A2"], [None, "D4"]),
    (h(0), "Bb1", ["Bb2", "F3"], ["D4", None]), (h(4), "F1", ["F2", "C3"], ["A3", None]), (h(8), "Bb1", ["Bb2", "F3"], ["A3", "D4"]), (h(10.5), "F1", ["F2", "C3"], ["A3", "C4"]),
]
SWELL = [(0, .5), (1.2, .4), (3.0, .5), (3.2, .7), (4.4, .44), (4.6, .4), (7, .46), (9.1, .5), (9.3, .6), (10.2, 1), (10.4, 1), (12.4, .82), (12.7, .6), (14.9, .5), (16.5, .44), (17.4, .46), (22, .5), (26, .5), (29, .34), (LENGTH, 0)]

# What it says, or rather the four notes it says it on. (Second, note, seconds.)
SAYS = [(SPEAKS, "A2", 1.2), (5.8, "D3", 1.2), (7.0, "F3", 1.1), (8.1, "D3", 1.05)]
# What is over their heads. (Second, note, seconds.)
RISES = [(BEATS, "D5", 1.15), (11.45, "F5", 1.15), (BELOW, "A5", 1.15), (13.75, "C6", 1.15), (DARK, "D6", 2.3)]
# The great tune, at home: (beat, note, beats).
TUNE = [(-1, "A4", 1), (0, "F5", 2), (2, "E5", 1), (3, "D5", 1), (4, "C5", 3), (7, "A4", 1), (8, "D5", 2.5), (10.5, "C5", 4)]


def tune():
    return [(h(k), n, BEAT * s) for k, n, s in TUNE]


def melody():
    return [(t, P.midi(n), s) for t, n, s in SAYS + RISES + tune()]


S = scene.Scene("somewhere_else", LENGTH, CHORDS, SWELL, 239)
harmony = S.harmony


def piano():
    hands = [(.5, "D1", 3, .6), (.5, "D2", 3, .5), (LANDS, "Bb0", 3, .7), (LANDS, "Bb1", 3, .56), (SPEAKS, "D2", 3, .34), (7.0, "G1", 3, .34), (BEATS, "Bb0", 4, .96), (BEATS, "Bb1", 4, .84), (BEATS, "F2", 4, .6), (BELOW, "F1", 4, .5), (DARK, "D1", 5, .46)]
    low = {0: "Bb1", 1: "F2", 2: "D3", 4: "F1", 5: "C2", 6: "A2", 8: "Bb1", 9: "F2", 10.5: "F1", 11.5: "C2", 12.5: "A2"}
    hands += [(h(k), n, 3.0, .3 if k in (0, 4, 8, 10.5) else .26) for k, n in low.items()]
    return S.keys([(t, n, s + 1.0, (.35 if k else .3)) for k, (t, n, s) in enumerate(tune())], hands)


def bells():
    return S.struck([], [(BELOW, "A5", .36), (DARK, "D6", .4), (h(4), "C6", .24), (h(10.5), "A5", .26), (h(12.5), "C6", .22)])


def violins():
    out, light = S.blank(), S.blank()
    S.section(out, "violins", RISES[:4], [(BEATS, .96), (12.4, .8), (BELOW, .62), (DARK, .4)], -.3, attack=.06, overlap=.25, first=.04, last=.8)
    S.section(out, "violins", [(t, P.midi(n) - 12, s) for t, n, s in RISES[:4]], [(BEATS, .96), (12.4, .7), (BELOW, .3), (DARK, .2)], .3, attack=.06, overlap=.25, first=.04, last=.8)
    S.section(out, "violas", [(RAISES, "E4", 1.08), (BEATS, "D4", 2.3)], [(RAISES, .2), (BEATS - .05, .96), (BEATS, .92), (BELOW, .4)], .1, attack=.1, overlap=.15, first=.3, last=.6)
    # One note, through the dark, until there is something to see.
    S.section(light, "violins", [(DARK - .2, "D6", 2.7), (h(0), "D6", 4 * BEAT), (h(4), "C6", 4 * BEAT), (h(8), "A5", 6.4 * BEAT)], [(DARK, .5), (17, .42), (22, .4), (26, .36), (29.5, .12)], -.2, attack=.3, overlap=.5, first=.6, last=1.6)
    S.section(out, "violas", [(h(4), "A3", 4 * BEAT), (h(8), "F4", 2.5 * BEAT), (h(10.5), "F4", 4 * BEAT)], [(h(4), .24), (h(8), .38), (h(12), .32), (30, .08)], .15, attack=.4, overlap=.4, first=1.2, last=1.4)
    return {"violins": out, "light": light}


def cellos():
    out, motor = S.blank(), S.blank()
    S.section(out, "cellos", [(LANDS, "Bb2", 1.45)], [(LANDS, .8), (4.5, .3)], .2, attack=.04, overlap=.2, first=.03, last=.5)
    S.section(out, "cellos", SAYS, [(SPEAKS, .44), (5.8, .6), (7, .6), (9, .44)], .15, attack=.12, overlap=.22, first=.3, last=.4)
    S.section(out, "cellos", [(RAISES, "A2", 1.08), (BEATS, "Bb2", 2.3), (BELOW, "F3", 2.2), (DARK, "D3", 2.2)], [(RAISES, .3), (BEATS - .05, 1), (BEATS, .96), (BELOW, .56), (DARK, .4), (17, .1)], .25, attack=.06, overlap=.18, first=.2, last=1.0)
    S.section(out, "cellos", [(h(0), "Bb2", 4 * BEAT), (h(4), "C3", 4 * BEAT), (h(8), "D3", 2.5 * BEAT), (h(10.5), "C3", 4 * BEAT)], [(h(0), .24), (h(4), .36), (h(9), .42), (h(12), .34), (30, .08)], .25, attack=.4, overlap=.4, first=1.4, last=1.6)
    q = S.chord(RAISES)
    bows = [(RAISES + 1.1 * k / 12, [q[1], q[2]][k % 2], .08, .3 + .055 * k) for k in range(12)]   # the wings go up
    return {"cello_song": out, "motor": S.short(motor, bows)}


def horns():
    parts = [(RAISES, BEATS, ["A2", "E3"], .3, 1, .3, .05), (BEATS, 12.4, ["Bb2", "F3"], 1, .5, .03, .6)]
    return {"horns": S.chorale(S.blank(), "horns", parts, -.15)}


# A step up as they leave the ground, and a sixth down.
CALLS = [(BEATS + .1, [("E5", .95), ("F5", .85), ("A4", 2.6)], .95, "near")]


def singer():
    return S.man(CALLS)


def air():
    return S.clouds([(0, LANDS, ["D4", "A4"], .4, .6, .5), (LANDS, SPEAKS + .4, ["D5", "F4"], .46, .05, .8), (SPEAKS, RAISES, ["D4", "A4"], .36, .8, .4), (RAISES, BEATS, ["C#5", "E4"], .5, .4, .06), (BEATS, BELOW, ["D5", "F5"], .68, .04, .4), (BELOW, DARK, ["C5", "A5"], .54, .4, .8), (DARK, h(0) + .5, ["D5", "A4"], .42, .5, 1),
                     (h(0), h(4), ["D5", "F4"], .32, 1, 1), (h(4), h(8), ["C5", "A4"], .32, 1, 1), (h(8), 29.4, ["C5", "F4"], .32, 1, 2)])


def crowd():
    return S.crowd([(BEATS, BELOW, ["F3", "Bb3", "D4"], "ah", .84, .04, .5), (BELOW, DARK, ["F3", "A3", "C4"], "oo", .46, .5, 1.0)])


def drums():
    hits = [(.5, .5), (LANDS, .8), (SPEAKS, .3), (7.0, .3), (RAISES, .5), (RAISES + .36, .5), (RAISES + .72, .64), (BEATS, 1), (BEATS + .4, .74), (BEATS + .8, .64), (BELOW, .5)]
    return S.drums(hits, [(BEATS, -6)])


PLAYED = {"piano": piano, "singer": singer, "beds": S.beds, "violins": violins, "cellos": cellos, "horns": horns, "bells": bells, "air": air, "crowd": crowd, "drums": drums}
DESK = scene.desk_with(without=("pluck", "box", "voice_far"), light=-30, motor=-29)
SCORE = desk.Score(S.name, LENGTH, PLAYED, DESK, S.silent, scene.GIVE_WAY)
# (It lands, and speaks, over this: what is quiet is thin, never faint.)
LEVEL = [(0, 4), (.6, 4), (1.4, 6.5), (2.8, 5), (3, 2), (3.6, 2), (4.8, 5.5), (9, 4), (9.3, 2), (10.2, -2.5), (12.5, -3), (13, -1), (14.9, .5), (17, 1), (18, -.5), (27, -.5), (LENGTH, 1)]

if __name__ == "__main__":
    SCORE.main(scene.levelled(LEVEL))
