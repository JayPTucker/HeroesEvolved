"""Under the Crown: VOLUME ONE, CHAPTER FOUR, "Fight or Flight" (wither/ChapterFourGeometry, client/effects/ChapterFilm): the lettering on the Ossuary's floor, Claire shut in her cage under the
crown, and the Wither coming down before them. D minor, to A, which is the Wither's own key (client/sound/WitherMusic begins as this rings out).

    py -3 -I tools/music/under_the_crown.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/under_the_crown.wav and .mp3. The clock is the film's own, seconds from its first tick.

It is the title's music as Chapter Five has it (all_the_way_down.py): the great tune from its beginning, four bars from the light to the great beast's feet on the ground, the tune's leap as it lands
under the chapter's name, and the chord before home. What is different is who has the third bar and the fourth. THE GREAT TUNE'S THIRD BAR IS CLAIRE'S OWN TUNE
(the_name_on_the_sign.py: F E C, D), so as the lens leaves the floor and goes up to her, everyone else leaves too, and it is hers, on a music box and one line of violins, very high up.

Under it from the second bar on there is a heart, two knocks to a beat. It is at its fastest just before it goes quiet for her.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import scene  # noqa: E402
from scene import P, desk  # noqa: E402

FIRST, BAR = 1.6, 3.375
LOOKS_UP, HER, TEAR, LANDS, CARD, FILM_ENDS = 4.6, 11.1, 13.6, 15.1, 15.8, 21.6
LENGTH = 28.6


def T(bar, beat=0.0):
    return FIRST + BAR * (bar + beat / 4)


CHORDS = [
    (0, "D1", ["D2", "A2"], ["A3", None]), (T(0), "D1", ["D2", "A2"], ["F3", "A3"]), (T(1), "Bb1", ["Bb2", "F3"], ["D3", "A3"]), (T(2), "A1", ["A2", "F3"], ["C4", "F4"]), (T(3), "G1", ["G2", "D3"], ["Bb3", "D4"]),
    (T(4), "Bb1", ["Bb2", "F3"], ["A3", "D4"]), (T(5), "A1", ["A2", "E3"], ["A3", "D4"]), (T(5, 1.6), "A1", ["A2", "E3"], ["A3", "C4"]), (T(6), "A1", ["A2", "E3"], [None, "A3"]),
]
SWELL = [(0, .3), (T(0), .42), (T(1), .54), (T(1, 3), .66), (T(2), .52), (T(2, 3), .42), (T(3), .36), (TEAR, .48), (T(4) - .1, .84), (T(4), .98), (T(5), .84), (T(5, 2), .62), (FILM_ENDS, .5), (24, .46), (26, .36), (LENGTH, 0)]

# The great tune, as far as its first leap. (bar, beat, note, beats)
TUNE = [(-1, 3, "A4", 1), (0, 0, "F5", 2), (0, 2, "E5", 1), (0, 3, "D5", 1), (1, 0, "C5", 3), (1, 3, "A4", 1), (2, 0, "F5", 2), (2, 2, "E5", 1), (2, 3, "C5", 1), (3, 0, "D5", 3), (3, 3, "C5", 1),
        (4, 0, "A5", 1.5), (4, 1.5, "Bb5", .5), (4, 2, "G5", 1), (4, 3, "F5", 1), (5, 0, "E5", 3.6)]


def tune():
    return [(T(bar, beat), n, s * BAR / 4) for bar, beat, n, s in TUNE]


def melody():
    return [(t, P.midi(n), s) for t, n, s in tune()]


S = scene.Scene("under_the_crown", LENGTH, CHORDS, SWELL, 229)
harmony = S.harmony


def shift(notes, by):
    return [(q[0], P.midi(q[1]) + by) + tuple(q[2:]) for q in notes]


def heart():
    """[(second, how hard), ...]: knock-knock, once a beat, from the second bar; quicker to come and harder until the lens is on her; then once a bar."""
    out = []
    for k in range(7):
        t = T(1, k)
        out += [(t, .36 + .06 * k), (t + .2, .24 + .05 * k)]
    return out + [(T(2, 3), .4), (T(3), .36), (T(3, 1), .3)]


def piano():
    t = tune()
    lead = [(q, n, s + .5, .5) for q, n, s in t[:6]] + [(q, n, s + .8, .38) for q, n, s in t[6:11]] + [(q, n, s + .5, .62) for q, n, s in t[11:]] + [(q, n, s + .4, .52) for q, n, s in shift(t[11:], -12)]
    low = [["D2", "A2", "F3", "A2"], ["Bb1", "F2", "D3", "F2"], ["A1", "F2", "C3", None], ["G2", None, None, None], ["Bb1", "F2", "D3", "F3"], ["A1", "E2", "A2", None]]
    hands = [(T(bar, k), n, 1.5, (.4, .46, .44, .34, .6, .5)[bar] + (.06 if k == 0 else 0)) for bar, notes in enumerate(low) for k, n in enumerate(notes) if n]
    hands += [(T(4), "Bb0", 3.4, .82), (T(5), "A0", 5, .58), (T(6), "A1", 4, .32)]
    lead += [(T(5, 2), "A4", 2, .36), (T(6), "E5", 4, .28)]
    return S.keys(lead, hands)


def box():
    t = tune()
    hers = [(q, n, .4) for q, n, _ in t[5:11]]
    return S.struck(hers, [(T(0), "A5", .3), (T(1), "D6", .28), (T(2), "C6", .34), (T(3), "D6", .32), (T(4), "D6", .48), (T(5), "E5", .32), (T(6), "A5", .24)])


def violins():
    out, light, t = S.blank(), S.blank(), tune()
    S.section(out, "violas", shift(t[:6], -12), [(T(0), .36), (T(1), .5), (T(1, 3), .56), (T(2), .4)], .15, attack=.2, overlap=.25, first=.7, last=.8)
    S.section(out, "violins", [(T(1), "D5", BAR * .75), (T(1, 3), "E5", BAR / 4)], [(T(1), .3), (T(1, 3), .6), (T(2), .5)], -.3, attack=.3, overlap=.25, first=1.2, last=.8)
    # Hers: an octave over the box, nobody under them.
    S.section(light, "violins", shift(t[6:10], 12), [(T(2), .34), (T(2, 2), .44), (T(3), .5), (TEAR, .4), (T(4), .5)], -.2, attack=.3, overlap=.4, first=.8, last=.3)
    S.section(out, "violas", [(T(3), "D4", BAR * .55)], [(T(3), .3), (TEAR, .3)], .2, attack=.4, overlap=.3, first=.6, last=.3)
    # It comes: everyone climbs to where the tune leaps.
    climb = [(TEAR, "D4", .375), (TEAR + .375, "F4", .375), (TEAR + .75, "G4", .375), (TEAR + 1.125, "Bb4", .36)]
    S.section(out, "violins", climb, [(TEAR, .4), (T(4), .94)], -.3, attack=.05, overlap=.1, first=.2, last=.1)
    S.section(out, "violas", shift(climb, -12)[2:], [(TEAR, .4), (T(4), .94)], .2, attack=.05, overlap=.1, first=.1, last=.1)
    loud = [(T(4), .96), (T(5), .86), (T(5, 2), .54), (FILM_ENDS, .4), (25.6, .26), (LENGTH, .05)]
    S.section(out, "violins", t[11:-1] + [(T(5), "E5", 7)], loud, -.3, attack=.06, overlap=.2, first=.04, last=3)
    S.section(out, "violins", shift(t[11:], -12), loud, .35, attack=.06, overlap=.2, first=.04, last=2.4)
    S.section(out, "violas", [(T(4), "D4", BAR), (T(5), "D4", BAR * .4), (T(5, 1.6), "C4", 5.4)], loud, .1, attack=.06, overlap=.2, first=.04, last=2)
    return {"violins": out, "light": light}


def cellos():
    out, motor = S.blank(), S.blank()
    S.section(out, "cellos", [(T(0, 2), "A2", BAR / 2), (T(1), "F3", BAR * .5), (T(1, 2), "D3", BAR * .5), (T(2), "A2", BAR), (T(3), "Bb2", BAR * .55)], [(T(0, 2), .34), (T(1), .5), (T(1, 3), .66), (T(2), .6), (T(3), .3), (TEAR, .3)], .25, attack=.15, overlap=.25, first=.7, last=.4)
    S.section(out, "cellos", [(TEAR, "G2", .75), (TEAR + .75, "D2", .74), (T(4), "D3", BAR), (T(5), "E3", 7)], [(TEAR, .5), (T(4) - .1, .9), (T(4), .97), (T(5), .84), (T(5, 2), .54), (FILM_ENDS, .42), (25.6, .28), (LENGTH, .05)], .2, attack=.06, overlap=.15, first=.05, last=3)
    loud = scene.curve([(T(1), .3), (T(2), .62), (T(2, 2), .5), (T(3), .2), (TEAR, .4), (T(4) - .1, .86), (T(4), .92), (T(5), .64), (T(5, 2), .24)])
    bows = []
    for k in range(80):                                                        # two to a beat; four as it comes down, and after
        t = T(1, k / 4)
        if t > T(5, 1.4):
            break
        slow = t < TEAR - .1
        if T(2, 3) < t < TEAR - .1 or slow and k % 2:
            continue
        q = S.chord(t)
        bows.append((t, [q[1], q[2], q[1] + 12, q[2]][(k // 2 if slow else k) % 4], .17 if slow else .12, float(loud(t)) - (0 if k % 4 == 0 else .08)))
    return {"cello_song": out, "motor": S.short(motor, bows)}


def horns():
    parts = [(T(1), T(2), ["D3", "F3"], .3, .6, .8, .5), (TEAR, T(4), ["G2", "D3"], .4, .92, .3, .06), (T(4), T(5), ["Bb2", "F3"], .97, .8, .03, .1), (T(5), T(6), ["A2", "E3"], .8, .3, .06, 1.8)]
    return {"horns": S.chorale(S.blank(), "horns", parts, -.15)}


# A sigh, far off, when her tune has ended and before it comes; and once the tune has leapt and is standing on its last note, he comes down past it, from the top. (Neither is a step up and back: he had
# done that in every scene there was, and the user heard it. "It doesn't need to seem like it's the same thing over and over.")
CALLS = [(T(3, .25), [("C5", 1.35), ("Bb4", 1.7)], .4, "far"), (T(5) + .25, [("D5", 1.5), ("C5", .9), ("A4", 3.0)], .9, "near")]


def singer():
    return S.man(CALLS)


def air():
    return S.clouds([(0, T(1), ["D4", "A4"], .4, .8, .8), (T(1), T(2), ["D5", "F4"], .48, .6, .6), (T(2), T(3), ["C5", "F5"], .42, .8, .6), (T(3), TEAR + .4, ["D5", "Bb4"], .42, .5, .4), (TEAR, T(4), ["D5", "G4"], .54, .4, .1),
                     (T(4), T(5), ["D5", "A5"], .68, .06, .3), (T(5), 25.8, ["E5", "A4"], .54, .3, 2.6)])


def crowd():
    return S.crowd([(T(1), T(2), ["F3", "A3", "D4"], "uh", .46, .8, .5), (T(3) + .4, T(4), ["G3", "Bb3", "D4"], "uh", .54, 1.2, .1), (T(4), T(5), ["F3", "Bb3", "D4"], "ah", .88, .04, .2), (T(5), T(6), ["E3", "A3"], "ah", .62, .2, 2.0)])


def drums():
    hits = heart() + [(TEAR, .56), (TEAR + .375, .5), (TEAR + .75, .62), (TEAR + 1.125, .74), (T(4), 1), (T(4, 1), .5), (T(4, 2), .7), (T(4, 3), .54), (T(5), .76), (T(6), .4)]
    return S.drums(hits, [(T(4), -5)])


PLAYED = {"piano": piano, "singer": singer, "beds": S.beds, "violins": violins, "cellos": cellos, "horns": horns, "box": box, "air": air, "crowd": crowd, "drums": drums}
DESK = scene.desk_with(without=("pluck",), box=-32, light=-29, voice_far=-30, motor=-28)
SCORE = desk.Score(S.name, LENGTH, PLAYED, DESK, S.silent, scene.GIVE_WAY)
LEVEL = [(0, 3), (T(0), 3), (T(1), 1.5), (T(1, 3), .5), (T(2), -.5), (T(2, 3), -.5), (T(3), 1), (TEAR, .5), (T(4) - .1, -.8), (T(4), -2.4), (T(5), -2.6), (FILM_ENDS, -1.2), (24, 2), (LENGTH, 3.5)]

if __name__ == "__main__":
    SCORE.main(scene.levelled(LEVEL))
