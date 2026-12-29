"""Nine-fifteen: how the red lamp's tunnel ends (reborn/NineFifteen, client/reborn/NineFifteenFilm; docs/the-nine-fourteen.md). G minor that won't come to its G, and then G major.

    py -3 -I tools/music/nine_fifteen.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/nine_fifteen.wav and .mp3. The clock is the film's own, seconds from its first tick.

And a Second (and_a_second.py) is a tune with a last note, and that is the one it never got: it stopped on the A over it, every time, and hung there. So it does here, twice more. There is the clock and
the one thin note; it arrives, and what is left is a cello by itself, which gets as far as the F sharp. Then there are feet in the dust, and a note for each of the six as they can be seen, nearer
together and higher, with a B natural among them for the first time; and it is all of them in the air, and up goes her hand.

Nothing is played under the wave. It is as long as it is.

Her hand comes down, and it is the tune, in the major: on a music box, because it is hers, and a piano under it. It goes on for as long as they have hold of each other, and gets to the A over its last
note as there is nobody left in the picture but some bricks. The arm drops to clear; and on clear all of it does. That is the G.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import scene  # noqa: E402
from scene import P, desk  # noqa: E402

BOOM, FACE, UNCAPS, DUST, COMES, HER, WAVES, DOWN, REACHES, LATE, KNOW, BRICKS, CLEAR, FILM_ENDS = 3.5, 4.8, 4.9, 7.5, 10.0, 12.5, 13.3, 15.3, 17.3, 17.5, 19.0, 21.1, 22.35, 23.7
BAR = (CLEAR - DOWN) / 3                                                       # three bars of it, and then the note
STEP = BAR / 16
LENGTH = 30.0
# When each of the six can be seen (NineFifteenGeometry.SIX, and most of a second to be out of the dark).
SEEN = [8.7, 9.3, 9.8, 10.1, 10.4, 10.7]
THEIRS = ["D4", "A4", "B4", "D5", "F#5", "A5"]


def at(bar, step=0.0):
    return DOWN + bar * BAR + step * STEP


CHORDS = [
    (0, "D1", ["D2", "A2"], [None, None]), (BOOM, "D1", ["D2", "A2"], ["D3", "A3"]), (UNCAPS, "D1", ["D2", None], [None, None]), (DUST, "D1", ["D2", "A2"], [None, None]),
    (SEEN[0], "D1", ["D2", "A2"], ["D3", "A3"]), (SEEN[2], "C2", ["C3", "G3"], ["B3", "D4"]), (SEEN[4], "D1", ["D2", "A2"], ["F#3", "D4"]), (11.6, "D1", ["D2", "A2"], ["A3", "D4"]),
    (HER + .15, None, [None, None], [None, None]),
    (at(0), "G1", ["G2", "D3"], ["B3", "D4"]), (at(1), "F#1", ["F#2", "D3"], ["A3", "D4"]), (at(1, 6), "E1", ["E2", "B2"], ["G3", "D4"]), (at(2), "C2", ["C3", "G3"], ["E3", "C4"]),
    (at(2, 8), "D1", ["D2", "A2"], ["F#3", "C4"]), (CLEAR, "G1", ["G2", "D3"], ["B3", "D4"]),
]
SWELL = [(0, .16), (3.3, .4), (3.5, .9), (4.6, .3), (4.9, .16), (7.4, .16), (8.7, .3), (10.7, .6), (12.3, .84), (12.5, .5), (13.1, 0), (15.2, 0), (15.35, .34), (17.6, .56), (18.6, .7), (20, .66), (21.2, .5), (22.2, .44), (22.4, .66), (23.7, .56), (26.5, .3), (LENGTH, 0)]

# (second, note, seconds, weight): his, and hers.
HANGS = [(.7, "G4", .55, 0), (1.3, "A4", .25, 0), (1.55, "A#4", .75, .02), (2.35, "A4", 1.1, .04)]
ALONE = [(UNCAPS + .1, "A#3", .75, 0), (5.75, "A3", .45, 0), (6.2, "F#3", 1.5, 0)]
TUNE = [(at(0), "G4", 6, 0), (at(0, 6), "A4", 2, 0), (at(0, 8), "B4", 8, .02), (at(1), "A4", 6, .04), (at(1, 6), "D5", 10, .08), (at(2), "C5", 6, .05), (at(2, 6), "B4", 2, .02), (at(2, 8), "A4", 8, 0), (CLEAR, "G4", 24, .04)]
TUNE = [(t, n, k * STEP, w) for t, n, k, w in TUNE]


def melody():
    return [(t, P.midi(n), s) for t, n, s, _ in HANGS + ALONE + TUNE]


S = scene.Scene("nine_fifteen", LENGTH, CHORDS, SWELL, 915)
harmony = S.harmony


def piano():
    lead = [(t, n, s + .5, .34 + w) for t, n, s, w in HANGS] + [(t, n, s + 1.0, .42 + w) for t, n, s, w in TUNE]
    lead += [(t, n, 2.4, .36 + .025 * i) for i, (t, n) in enumerate(zip(SEEN, THEIRS))]
    hands = [(BOOM, "D1", 4, .96), (BOOM, "D2", 4, .9), (BOOM, "A2", 3, .7), (BOOM, "D3", 3, .6), (UNCAPS, "D2", 2.6, .3)]
    # Feet: two at first, and then a good many.
    walk, k = DUST + .1, 0
    while walk < HER - .1:
        q = S.chord(walk)
        hands.append((walk, [q[0] + 12, q[2]][k % 2] if walk < SEEN[0] else [q[0] + 12, q[2], q[1], q[3]][k % 4], .6, .3 + .022 * k))
        walk += .5 if walk < SEEN[0] else .3
        k += 1
    for bar, step, notes in ((0, 0, "G1 D3 G3 B3"), (0, 8, "G2 D3 G3 D4"), (1, 0, "F#1 D3 A3 D4"), (1, 6, "E1 B2 G3 B3"), (1, 12, "E2 B2 G3 D4"), (2, 0, "C2 G3 C4 E4"), (2, 8, "D1 A2 F#3 C4")):
        for i, n in enumerate(notes.split()):                                  # rolled up, and slowly
            hands.append((at(bar, step + 2 * i if step != 6 else step + 1.5 * i), n, 2.2, (.46 if i == 0 else .32) + .04 * bar))
    hands += [(CLEAR, "G1", 6, .56), (CLEAR, "G2", 6, .48)] + [(CLEAR + .16 * (i + 1), n, 5, .34) for i, n in enumerate(("D3", "B3", "D4"))]
    return S.keys(lead, hands)


def box():
    """The clock's note, a string of lamps, and what is hers."""
    taps = [(.4 + .6 * k, "A4", .3 + .02 * k) for k in range(5)]
    hers = [(t, n, .5 + w) for t, n, s, w in TUNE[:5]] + [(CLEAR, "G4", .44), (23.3, "D5", .36), (23.75, "G5", .34), (24.2, "B5", .3), (25.4, "D5", .24), (25.85, "G5", .22)]
    vibes = [(t, n, .34 + .02 * i) for i, (t, n) in enumerate(zip(SEEN, THEIRS))] + [(at(1, 6), "D5", .4), (CLEAR, "G5", .5), (CLEAR + 2.4, "D6", .3)]
    return S.struck(taps + [(t, n, .3 + .03 * i) for i, (t, n) in enumerate(zip(SEEN, THEIRS))] + hers, vibes)


def light():
    """The note he was holding a train up with: it is still there, over the tunnel, till it lands. And afterwards there is no harm in it."""
    out = S.blank()
    s = P.Strings("violins", .3, 0, 916)
    s.play(out, 0, "A5", BOOM, [(0, .2), (2.4, .4), (BOOM, .7)], attack=.4, release=.12)
    s.play(out, 11, "A5", HER - 11 + .1, [(0, .1), (1.5, .66)], attack=.6, release=.5)
    s.play(out, at(1, 6), "D6", BRICKS - at(1, 6), [(0, .1), (1.2, .4), (BRICKS - at(1, 6), .2)], attack=1, release=1)
    s.play(out, BRICKS, "A5", CLEAR - BRICKS, [(0, .3), (CLEAR - BRICKS, .5)], attack=.4, release=.2)
    s.play(out, CLEAR, "G5", 3.6, [(0, .5), (3.6, .1)], attack=.1, release=2)
    return {"light": out}


def violins():
    out = S.blank()
    for who, up, pan in (("violins", 0, -.3), ("violas", -12, .1)):            # behind each of them as they are seen: whoever is there already stays
        S.section(out, who, [(SEEN[2], P.midi("B4") + up, SEEN[3] - SEEN[2]), (SEEN[3], P.midi("D5") + up, SEEN[4] - SEEN[3]), (SEEN[4], P.midi("F#5") + up, 11.6 - SEEN[4]), (11.6, P.midi("A5") + up, HER - 11.6 + .1)],
                  [(SEEN[2], .24), (11, .6), (12.5, .92)], pan, attack=.16, overlap=.3, first=.4, last=.5)
    # Over the two of them, a third and a sixth from the tune.
    S.section(out, "violins", [(at(0, 8), "D5", 8 * STEP), (at(1), "F#5", 6 * STEP), (at(1, 6), "G5", 10 * STEP), (at(2), "E5", 8 * STEP), (at(2, 8), "F#5", 8 * STEP), (CLEAR, "B5", 3)], [(at(0, 8), .12), (at(1, 6), .6), (at(2), .56), (BRICKS, .36), (CLEAR, .56), (25.4, .1)],
              -.25, attack=.2, overlap=.35, first=.9, last=2.2)
    return {"violins": out}


def cellos():
    out = S.blank()
    S.section(out, "cellos", [(t, n, s) for t, n, s, _ in ALONE], [(4.9, .3), (5.5, .56), (6.4, .5), (7.7, .1)], .15, attack=.16, overlap=.2, first=.3, last=.9)
    S.section(out, "cellos", [(t, P.midi(n) - 12, s) for t, n, s, _ in TUNE[2:]], [(at(0, 8), .2), (at(1), .5), (at(1, 6), .8), (at(2), .7), (BRICKS, .5), (CLEAR, .64), (25.6, .1)], .2, attack=.14, overlap=.25, first=.6, last=2.2)
    return {"cello_song": out}


def horns():
    return {"horns": S.chorale(S.blank(), "horns", [(BOOM, BOOM + .9, ["D2", "A2"], .96, .3, .03, 1.2), (SEEN[4], HER + .05, ["D3", "A3"], .3, .74, .5, .4), (at(1), at(1, 6), ["D3", "A3"], .3, .44, .4, .4), (at(1, 6), at(2), ["E3", "B3"], .44, .5, .2, .4), (at(2), at(2, 8), ["E3", "C4"], .46, .4, .2, .4),
                                                    (at(2, 8), CLEAR, ["D3", "C4"], .34, .4, .2, .3), (CLEAR, 25.4, ["D3", "B3"], .5, .2, .08, 2)], -.15)}


def air():
    return S.clouds([(0, BOOM, ["D4", "A4"], .34, 1.6, .05), (BOOM, 6.6, ["D4", "A4"], .5, .04, 2), (DUST, HER, ["D5", "A4"], .5, 2.6, .5), (DOWN + .4, BRICKS, ["D5", "B4"], .4, 1.8, 1), (CLEAR, 27.5, ["D5", "B4"], .44, .3, 3.4)])


def drums():
    return S.drums([(BOOM, 1), (BOOM + .55, .5), (UNCAPS + 1.3, .24), (SEEN[4], .36), (11.6, .5), (CLEAR, .44)], [(BOOM, -12), (HER - .02, -11), (CLEAR, -17)])


PLAYED = {"piano": piano, "beds": S.beds, "light": light, "violins": violins, "cellos": cellos, "horns": horns, "box": box, "air": air, "drums": drums}
SCORE = desk.Score(S.name, LENGTH, PLAYED, scene.desk_with(without=("motor", "pluck", "voice", "voice_far", "answer", "voices"), light=-29, box=-27, vibes=-32, drums=-26), S.silent, scene.GIVE_WAY)
LEVEL = [(0, 2), (3.4, 0), (4.8, 4), (7.5, 3.5), (10, 1), (12.5, 0), (15, 3), (17.6, 1), (22, 1.5), (LENGTH, 0)]

if __name__ == "__main__":
    SCORE.main(scene.levelled(LEVEL))
