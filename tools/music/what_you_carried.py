"""What You Carried: the Dragon speaks to whoever was thrown down before it, and then the fight (endgame/Greeting, endportal/PlungeGeometry). D minor, and by the end E, because the fight's own track
(the user's, sounds/music/end_dragon_fight.ogg) begins there.

    py -3 -I tools/music/what_you_carried.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/what_you_carried.wav and .mp3. Its clock begins with the Dragon's first word (PlungeGeometry.SPEAKS), as the last chord of the titles' music (all_the_way_down.py) dies away.

NOBODY SINGS, not even a crowd: the user wants "just instrumentals" here.

IT HAS FOUR THINGS TO SAY, AND THE CELLOS SAY THEM: two bars to a line, as long as the line is, and each a little higher than the one before, as its head comes down to them. For the first there is nobody
else, only a low D. With "before your kind had a word for the sky" the sky is there, one line of violins a very long way up. "Everyone does" is where it stops being sad.

"SHOW ME WHAT YOU CARRIED ALL THIS WAY." What they carried is the great tune (what_the_sky_let_go.py), and so they show it: from "Come, then" there is a beat, for the first time, three to a bar of 1.965 s.
That wasn't chosen: it roars, leaves the ground and is on them three, four and five of those bars after that word. The tune climbs over the bars, out of its own key, and the last of them is the fight's.

Nothing in it may say who the Dragon is, because nobody knows yet: no clock, and nothing of Sylar's.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import scene  # noqa: E402
from scene import P, desk  # noqa: E402

CHAINED, WANT, COME, ROARS, LEAVES, FIGHTS = 6.2, 12.6, 17.8, 23.7, 25.7, 27.6
BAR = 1.965
LENGTH = 32.6


def n(bar, beat=0.0):
    """The beat, from "Come, then": bar 3 is the roar, bar 4 its wings, bar 5 the fight."""
    return COME + BAR * (bar + beat / 3)


SECOND = [3.1, 9.4, 15.2]                                                      # each line's second bar
CHORDS = [
    (0, "D1", ["D2", "A2"], [None, None]), (SECOND[0], "D1", ["D2", "Bb2"], [None, "F3"]), (CHAINED, "G1", ["G2", "D3"], ["Bb3", None]), (SECOND[1], "Eb1", ["Eb2", "Bb2"], ["G3", None]),
    (WANT, "F1", ["F2", "C3"], ["A3", "C4"]), (SECOND[2], "A1", ["A2", "E3"], [None, "D4"]), (SECOND[2] + 1.3, "A1", ["A2", "E3"], [None, "C#4"]),
    (n(0), "D1", ["D2", "A2"], ["F3", "D4"]), (n(1), "F1", ["F2", "C3"], ["A3", "C4"]), (n(2), "A1", ["A2", "E3"], ["A3", "C4"]), (n(3), "C2", ["C3", "G3"], ["C4", "E4"]), (n(4), "B1", ["B2", "F#3"], ["B3", "D#4"]), (n(5), "E1", ["E2", "B2"], [None, None]),
]
SWELL = [(0, .3), (2, .4), (6, .36), (6.3, .44), (9.4, .5), (12.4, .42), (12.7, .5), (15.2, .54), (17.6, .4), (17.8, .56), (n(1), .64), (n(2), .74), (n(3) - .1, .84), (n(3), .96), (n(4), .92), (n(5) - .1, 1), (n(5), .96), (28.8, .66), (30.4, .36), (LENGTH, 0)]

# What it says. (Second, note, seconds.)
SAYS = [(.1, "A2", 1.0), (1.1, "D3", 2.0), (3.1, "F3", 1.5), (4.6, "D3", 1.4), (6.2, "Bb3", 2.1), (8.3, "G3", 1.1), (9.4, "F3", 1.6), (11.0, "Eb3", 1.4), (12.6, "C4", 1.75), (14.35, "A3", .85), (15.2, "D4", 1.3), (16.5, "C#4", 1.2)]
# What they carried: the great tune's first bars, and then it goes on up. (Bar, beat, note, beats.)
CARRIED = [(0, 2, "A4", 1), (1, 0, "F5", 2), (1, 2, "E5", 1), (2, 0, "C5", 2), (2, 2, "E5", 1), (3, 0, "G5", 2), (3, 2, "E5", 1), (4, 0, "F#5", 3), (5, 0, "E5", 3.6)]


def carried():
    return [(n(bar, beat), note, s * BAR / 3) for bar, beat, note, s in CARRIED]


def melody():
    return [(t, P.midi(q), s) for t, q, s in SAYS + carried()]


S = scene.Scene("what_you_carried", LENGTH, CHORDS, SWELL, 233)
harmony = S.harmony


def shift(notes, by):
    return [(q[0], P.midi(q[1]) + by) + tuple(q[2:]) for q in notes]


def piano():
    hands = [(0, "D1", 5, .5), (0, "D2", 5, .4), (SECOND[0], "D1", 4, .34), (CHAINED, "G1", 4, .46), (SECOND[1], "Eb1", 4, .44), (WANT, "F1", 4, .44), (SECOND[2], "A1", 3, .46)]
    # Where it stops for breath, somebody is still there: two notes, high up, and another two.
    lead = [(5.0, "A4", 1.8, .3), (5.5, "D5", 2.4, .27), (11.2, "Bb4", 1.6, .3), (11.7, "D5", 2.4, .28)]
    for bar in range(5):
        q = S.chord(n(bar))
        hands += [(n(bar), q[0], 1.9, .5 + .08 * bar), (n(bar), q[0] + 12, 1.9, .42 + .08 * bar), (n(bar, 1), q[2], .6, .34 + .06 * bar), (n(bar, 2), q[2], .6, .34 + .07 * bar)]
    hands += [(n(5), "E1", 4, .92), (n(5), "E2", 4, .8), (n(5), "B2", 3, .5)]
    return S.keys(lead + [(t, q, s + .4, .46 + .035 * k) for k, (t, q, s) in enumerate(carried())], hands)


def nobody():
    return {"voice": S.blank()}


def bells():
    return S.struck([], [(CHAINED + .2, "D6", .36), (SECOND[1], "D6", .3), (WANT, "C6", .34), (n(0), "A5", .4), (n(3), "G5", .44), (n(5), "B5", .4)])


def violins():
    out, light = S.blank(), S.blank()
    # The sky: a D that is in the chord, and then isn't; and it comes down as the word is said for all of them.
    S.section(light, "violins", [(CHAINED + .2, "D6", SECOND[1] - CHAINED), (SECOND[1] + .2, "D6", WANT - SECOND[1] - .2), (WANT, "C6", SECOND[2] - WANT), (SECOND[2], "A5", 2.3)], [(6.4, .14), (8.6, .4), (11, .46), (12.6, .4), (15.2, .42), (17.5, .16)], -.25, attack=.5, overlap=.5, first=1.4, last=.9)
    S.section(out, "violas", [(SECOND[0], "F3", 2.7), (CHAINED, "D4", 3.2), (SECOND[1], "Bb3", 3.0), (WANT, "F4", 2.6), (SECOND[2], "E4", 2.3)], [(3.1, .24), (6.2, .3), (9.4, .38), (12.6, .4), (15.2, .46), (17.5, .3)], .2, attack=.4, overlap=.4, first=1.2, last=.5)
    up = [(n(0), .44), (n(1), .6), (n(2), .68), (n(3) - .05, .8), (n(3), .92), (n(4), .88), (n(5) - .05, 1), (n(5), .95), (28.6, .6), (30.0, .24)]
    S.section(out, "violins", carried(), up, -.35, attack=.08, overlap=.16, first=.2, last=1.3)
    S.section(out, "violins", shift(carried(), -12), up, .35, attack=.08, overlap=.16, first=.2, last=1.3)
    S.section(out, "violas", [(n(1), "A4", BAR), (n(2), "A4", BAR), (n(3), "C5", BAR), (n(4), "B4", BAR), (n(5), "B4", 2.3)], up, .1, attack=.1, overlap=.2, first=.2, last=1.2)
    return {"violins": out, "light": light}


def cellos():
    out, motor = S.blank(), S.blank()
    said = [(0, .4), (1.4, .62), (3.1, .6), (5.8, .34), (6.2, .6), (8.3, .66), (9.4, .7), (12.2, .44), (12.6, .7), (15.2, .8), (17.4, .5)]
    for a, b in ((0, 4), (4, 8), (8, 12)):                                     # (a breath between two lines)
        S.section(out, "cellos", SAYS[a:b], said, .15, attack=.12, overlap=.22, first=.35, last=.5)
    S.section(out, "cellos", [(n(0), "D3", BAR), (n(1), "C3", BAR), (n(2), "A2", BAR), (n(3), "G3", BAR), (n(4), "F#3", BAR), (n(5), "E3", 2.4)], [(n(0), .5), (n(2), .7), (n(3), .92), (n(5) - .05, 1), (n(5), .9), (28.6, .6), (30.0, .24)], .25, attack=.07, overlap=.14, first=.1, last=1.2)
    bows, loud = [], scene.curve([(n(0), .3), (n(2), .5), (n(3), .76), (n(5), .96)])
    for k in range(30):                                                        # two to a beat, three beats to a bar
        t = n(0, k / 2)
        q = S.chord(t)
        bows.append((t, [q[1], q[2], q[1] + 12, q[2], q[1] + 12, q[2]][k % 6], .14, float(loud(t)) - (0 if k % 6 == 0 else .1)))
    return {"cello_song": out, "motor": S.short(motor, bows)}


def horns():
    parts = [(SECOND[2], COME - .2, ["A2", "E3"], .2, .4, 1.0, .3), (n(2), n(3), ["A2", "E3"], .4, .7, .3, .06), (n(3), n(4), ["G3", "C4"], .92, .8, .03, .08), (n(4), n(5), ["F#3", "B3"], .84, 1, .05, .05), (n(5), 28.7, ["E3", "B2"], .98, .4, .03, 1.4)]
    return {"horns": S.chorale(S.blank(), "horns", parts, -.15)}


def air():
    return S.clouds([(0, CHAINED, ["D4", "A4"], .34, 1.6, 1), (CHAINED, WANT, ["D5", "G4"], .42, 1.2, .8), (WANT, SECOND[2], ["C5", "F4"], .44, .6, .6), (SECOND[2], COME, ["A4", "E4"], .42, .6, .3), (COME, n(2), ["D5", "A4"], .44, .4, .4), (n(2), n(3), ["E5", "A4"], .5, .4, .1),
                     (n(3), n(4), ["G5", "C5"], .62, .05, .2), (n(4), n(5), ["F#5", "B4"], .64, .2, .06), (n(5), 30, ["E5", "B4"], .52, .05, 2)])


def drums():
    # Its heart, under what it says: one beat to a bar and no more. Then theirs.
    hits = [(0, .44), (SECOND[0], .34), (CHAINED, .44), (SECOND[1], .36), (WANT, .46), (SECOND[2], .42)]
    hits += [(n(bar, beat), (.6, .4, .46)[beat] + .07 * bar) for bar in range(5) for beat in range(3) if beat == 0 or bar > 0]
    return S.drums(hits + [(n(5), 1)], [(n(5), -7)])


PLAYED = {"piano": piano, "singer": nobody, "beds": S.beds, "violins": violins, "cellos": cellos, "horns": horns, "bells": bells, "air": air, "drums": drums}
DESK = scene.desk_with(without=("pluck", "box", "voice", "voice_far", "answer", "voices"), light=-29, cello_song=-23, motor=-29)
SCORE = desk.Score(S.name, LENGTH, PLAYED, DESK, S.silent, scene.GIVE_WAY)
# It speaks low and long over this, so what is quiet is only ever thin, never faint: the whole of it is within 5 dB until it roars.
LEVEL = [(0, 7), (5.5, 7), (6.5, 5.5), (9, 5), (12, 4.5), (14, 4), (17, 6), (18, 4.5), (21, 3), (23.6, .5), (23.8, -1), (25.7, -2), (27.5, -3), (27.7, -2.5), (29.5, 0), (LENGTH, 1)]

if __name__ == "__main__":
    SCORE.main(scene.levelled(LEVEL))
