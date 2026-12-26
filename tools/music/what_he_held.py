"""What He Held: the evening after, in Peter's barn (reborn/MendGeometry's first half, client/reborn/MendFilm; Volume Two, Chapter Two). F major, which is what it was with
Claire's arms round him (the_name_on_the_sign.py), and at the end the fifth of the_gap.py with her in the middle of it. a_lamp_in_the_window.py goes on from there.

    py -3 -I tools/music/what_he_held.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/what_he_held.wav and .mp3. The clock is the film's own, seconds from its first tick.

"I mostly held things for him." So the harmony holds things: a note of nearly every chord is still there when the next has come, and is let go of late.

The lantern goes along the arm for as long as the arm goes on, and so does the piano's line, without a rest. His hands shake: a shaken note, and another comes and holds it still.

THE PLATE goes round, and it is Lily's tune (nine_evenings.py), a beat to .9 s (ROUND), and it is handed on: the piano has two beats of it, then the violas, the cellos, a horn, the box,
the violins. Its last note is due as the plate comes to the empty chair, and there is nobody to play it. It is owed for eight seconds. Then his own hand shuts on the scarf, and
the cellos have it, low down, where nobody in the barn is looking.

Then Claire has her own tune, and is pleased with it; and when she sits between the two of them its F is between their A and D.

The man calls twice and far off both times.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import scene  # noqa: E402
from scene import P, desk  # noqa: E402

MATCH, ALONG, WORKED, JAR, HELD, BLANKET, WATCHED, HER, CAN_YOU, HANDS, START = .7, 1.3, 1.9, 9.1, 9.6, 13.3, 14.5, 17.8, 18.5, 21.7, 23.0
PLATE, NOBODY, DOWN, ASKED, DID, CLOSES, BANDAGE, OFF, SCAR, CLAIRE, REALLY, NEVER, BETWEEN, STOPS, BLACK, FILM_ENDS = 26.3, 37.1, 38.4, 39.0, 44.65, 45.25, 48.85, 51.75, 51.95, 55.0, 55.4, 58.25, 61.8, 63.5, 67.0, 67.5
ROUND = .9
LENGTH = 74.0


def turn(beat):
    """The second of a beat of the plate's going round; at the twelfth there is nobody."""
    return PLATE + beat * ROUND


CHORDS = [
    (MATCH, "D2", ["D3", "A3"], [None, "E4"]), (WORKED + .3, "D2", ["D3", "A3"], ["F3", "D4"]), (4.5, "Bb1", ["Bb2", "F3"], ["A3", "D4"]), (6.9, "G1", ["G2", "D3"], ["Bb3", "D4"]),
    (JAR, "C2", ["C3", "G3"], ["Bb3", "F4"]), (11.2, "C2", ["C3", "G3"], ["Bb3", "E4"]), (BLANKET, "A1", ["A2", "F3"], ["C4", "E4"]), (14.1, "A1", ["A2", "F3"], ["C4", "F4"]), (15.5, "Bb1", ["Bb2", "F3"], ["C4", "D4"]), (16.6, "Bb1", ["Bb2", "F3"], ["Bb3", "D4"]),
    (HER, "G1", ["G2", "D3"], ["Bb3", "D4"]), (19.8, "Eb2", ["Eb3", "Bb3"], ["D4", "G4"]), (HANDS, "C2", ["C3", "G3"], ["Db4", None]), (START, "F1", ["F2", "C3"], ["A3", "F4"]), (24.7, "Bb1", ["Bb2", "F3"], ["A3", "D4"]), (25.5, "Bb1", ["Bb2", "F3"], ["Bb3", "D4"]),
    (turn(0), "F1", ["F2", "C3"], ["A3", "C4"]), (turn(2), "D2", ["D3", "A3"], ["A3", "F4"]), (turn(4), "G1", ["G2", "D3"], ["Bb3", "D4"]), (turn(6), "Eb2", ["Eb3", "Bb3"], ["G3", "D4"]), (turn(8), "Bb1", ["Bb2", "F3"], ["Bb3", "D4"]), (turn(10), "C2", ["C3", "G3"], ["Bb3", "E4"]),
    (NOBODY, None, ["C3", "G3"], ["Bb3", "E4"]), (DOWN, "A1", ["A2", "E3"], ["C4", "G4"]), (40.2, "A1", ["A2", "E3"], ["C4", "E4"]), (41.6, "G1", ["G2", "D3"], ["Bb3", "D4"]), (43.7, "C2", ["C3", "G3"], ["Bb3", "E4"]),
    (CLOSES, "F1", ["F2", "C3"], ["A3", "C4"]), (47.1, "D2", ["D3", "A3"], ["A3", "C4"]), (BANDAGE, "Bb1", ["Bb2", "F3"], ["A3", "D4"]), (50.4, "C2", ["C3", "G3"], ["Bb3", "E4"]), (OFF, "D2", ["D3", "A3"], ["C4", "F4"]), (53.4, "Bb1", ["Bb2", "F3"], ["Bb3", "D4"]),
    (CLAIRE, "F1", ["F2", "C3"], ["A3", "C4"]), (57.3, "Bb1", ["Bb2", "F3"], ["A3", "D4"]), (59.6, "C2", ["C3", "G3"], ["Bb3", "F4"]), (60.7, "C2", ["C3", "G3"], ["Bb3", "E4"]),
    (BETWEEN, None, ["D3", "A3"], [None, None]), (STOPS, "D1", ["D2", "A2"], [None, None]), (BLACK, "D1", ["D2", "A2"], [None, None]),
]
SWELL = [(0, .1), (1, .3), (6, .36), (9, .36), (13, .4), (16.6, .44), (18.4, .46), (21.5, .4), (22.2, .34), (23.2, .5), (26, .46), (30, .5), (34, .58), (36.8, .6), (37.2, .4), (38.4, .36), (43, .36), (45.1, .42), (45.5, .6), (48, .5), (52, .42), (55, .52), (59.6, .6), (61.6, .62), (62.2, .44), (63.7, .44), (66, .5), (67, .46), (70, .24), (LENGTH, 0)]
# As long as the arm goes on.
ARM = [(ALONG + .6 * k, n, .6, (.02 if k % 3 == 0 else -.02)) for k, n in enumerate("D4 E4 F4 A4 G4 E4 F4 G4 A4 C5 Bb4 G4".split())] + [(8.5, "A4", .6, -.03)]
# Things he has held: (second, note, seconds, weight).
THINGS = [(JAR, "C5", 1.05, .02), (10.15, "Bb4", 1.05, 0), (11.2, "G4", 2, -.02), (BLANKET, "A4", .8, 0), (14.1, "C5", 1.4, .02), (15.5, "D5", 1.1, .04), (16.6, "Bb4", 1.2, 0), (HER + .2, "G4", 1.7, .02), (19.9, "Bb4", 1.7, .02), (START, "A4", .85, .06), (23.85, "C5", .85, .06), (24.7, "D5", .8, .06), (25.5, "Bb4", .8, .03)]
# Lily's tune in F, by the beats of the plate, and whose it is.
TUNE = [(0, "C5", 2, "piano"), (2, "A4", 1, "violas"), (3, "F4", 1, "violas"), (4, "G4", 1, "cellos"), (5, "A4", 1, "cellos"), (6, "Bb4", 2, "horns"), (8, "G4", 1, "box"), (9, "D4", 1, "box"), (10, "E4", 2, "violins")]
OWED = (CLOSES + .05, "F3", 3)
HERS = [(54.6, "A4", .4, -.04), (CLAIRE, "F5", 1.15, .05), (56.15, "E5", .57, .01), (56.72, "C5", .57, -.02), (57.3, "D5", 1.7, .04), (59.05, "A4", .55, -.02), (59.6, "F5", 1.1, .06), (60.7, "G5", .55, .05), (61.25, "A5", .55, .06), (BETWEEN, "F5", 4.6, .06)]


def tune():
    return ARM + THINGS + [(turn(k), n, s * ROUND, .04) for k, n, s, _ in TUNE] + HERS


def melody():
    return [(t, P.midi(n), s) for t, n, s, _ in tune()] + [(OWED[0], P.midi(OWED[1]), OWED[2])]


S = scene.Scene("what_he_held", LENGTH, CHORDS, SWELL, 176)
harmony = S.harmony


def piano():
    lead = [(t, n, s + .9, .43 + w) for t, n, s, w in ARM + THINGS + HERS] + [(turn(0), "C5", 2.4, .54)]
    lead += [(39.6, "E5", 1.6, .32), (41.6, "D5", 1.8, .32), (43.7, "C5", 1.4, .34), (CLOSES + 1.2, "C5", 2, .34), (47.1, "A4", 1.6, .34), (BANDAGE, "D5", .8, .36), (49.65, "C5", .75, .34), (50.4, "Bb4", 1.3, .34), (SCAR, "A4", 1.4, .38), (53.4, "F4", 1.1, .34)]
    hands = []
    marks = [q[0] for q in CHORDS if q[1]]
    for t, end in zip(marks, marks[1:] + [LENGTH]):                            # each chord is taken hold of, and what is in it comes after
        if turn(0) - .1 < t < NOBODY or t > BETWEEN:
            continue
        q = S.chord(t)
        v = .32 + .16 * float(S.swell(t + .2))
        hands.append((t, q[0], min(4, end - t + .6), v))
        for k, n in enumerate(q[1:4]):
            if t + .45 * (k + 1) < end - .1:
                hands.append((t + .45 * (k + 1), n, min(3, end - t), v - .07))
    for k in range(12):                                                        # round it goes: low, and high
        q = S.chord(turn(k))
        hands.append((turn(k), q[0] if k % 2 == 0 else q[2], 1.2, .42 if k % 2 == 0 else .34))
        hands.append((turn(k + .5), q[-1], .8, .31))
    hands += [(CLOSES, "F1", 4, .48), (CLOSES, "F2", 4, .44), (STOPS, "D1", 6, .46), (STOPS, "D2", 6, .36), (BLACK, "D1", 6, .4)]
    return S.keys(lead, hands)


def box():
    return S.struck([(turn(k), n, .56) for k, n, _, who in TUNE if who == "box"] + [(t, n, .3 + w) for t, n, _, w in HERS[1:]], [(JAR, "C6", .3), (START, "F5", .3), (NOBODY, "C5", .26), (CLOSES + .1, "A5", .34), (CLAIRE, "C6", .28), (BETWEEN, "F5", .36), (STOPS, "F5", .3), (65.4, "F5", .22)],
                    [(turn(k), S.chord(turn(k))[1], .42) for k in range(0, 12, 2)])


def strings():
    out, low, shaken = S.blank(), S.blank(), S.blank()
    mine = {who: [(turn(k), n, s * ROUND) for k, n, s, w in TUNE if w == who] for who in ("violas", "cellos", "violins", "horns")}
    # What is held over: a note of the chord before, let go of late.
    S.section(out, "violins", [(JAR, "F5", 2.1), (11.2, "E5", 2), (BLANKET, "E5", .8), (14.1, "F5", 1.4), (15.5, "C5", 1.1), (16.6, "Bb4", 1.2), (HER, "Bb4", 2), (19.8, "G4", 1.8)], [(9, .1), (11, .24), (14.4, .34), (17, .3), (19, .36), (21.4, .16)], -.25, attack=.3, overlap=.4, first=1.4, last=1)
    # One of them shakes; and the other takes hold of it.
    for k in range(13):
        P.Strings("violas", .35, -.1, 1760 + k).play(shaken, HANDS + .1 * k, "Db4" if k % 2 == 0 else "C4", .08, .44 - .016 * k, attack=.03, release=.1)
    S.section(out, "violas", [(HANDS + .75, "C4", 1.6), (START + .75, "A3", 2.2)], [(22.4, .3), (23.2, .5), (25.4, .3)], .1, attack=.3, overlap=.4, first=.4, last=1.2)
    S.section(out, "violins", [(START, "F4", 1.7), (24.7, "F4", 1.5)], [(23, .4), (24, .5), (26, .24)], -.25, attack=.3, overlap=.4, first=.4, last=1)
    # From hand to hand.
    S.section(out, "violas", mine["violas"], [(turn(2), .6), (turn(4), .5)], .3, attack=.12, overlap=.2, first=.14, last=.6)
    S.section(low, "cellos", mine["cellos"], [(turn(4), .62), (turn(6), .56)], -.2, attack=.12, overlap=.2, first=.14, last=.6)
    S.section(out, "violins", mine["violins"], [(turn(10), .46), (turn(11), .62), (NOBODY, .34), (NOBODY + 1, .1)], -.2, attack=.2, overlap=.2, first=.3, last=1.4)
    # Owed; and paid.
    S.section(out, "violas", [(DOWN, "G4", 1.8), (40.2, "E4", 1.4), (41.6, "D4", 2.1), (43.7, "E4", 1.55)], [(38.4, .14), (40, .3), (43, .3), (45, .44), (46, .1)], .1, attack=.3, overlap=.4, first=1, last=.5)
    S.section(low, "cellos", [OWED, (OWED[0] + OWED[2], "A3", 1.4)], [(45.2, .6), (46.4, .6), (48.6, .34), (50, .1)], .15, attack=.4, overlap=.5, first=.18, last=1.4)
    # She has never had one.
    S.section(out, "violins", [(t, n, s) for t, n, s, _ in HERS[1:9]] + [(BETWEEN, "A5", 5.2)], [(CLAIRE, .3), (57.3, .4), (59.6, .56), (61.6, .72), (62.4, .5), (63.5, .4), (66, .44), (67.2, .2)], -.55, attack=.16, overlap=.26, first=.4, last=2.4)
    S.section(out, "violas", [(CLAIRE, "A4", 2.3), (57.3, "Bb4", 2.3), (59.6, "Bb4", 1.1), (60.7, "C5", 1.1), (BETWEEN, "D5", 5.2)], [(55, .26), (59.6, .5), (61.6, .66), (62.4, .48), (63.5, .4), (66, .44), (67.2, .2)], .55, attack=.2, overlap=.3, first=.5, last=2.4)
    S.section(low, "cellos", [(CLAIRE, "C4", 2.3), (57.3, "D4", 1.75), (59.05, "C4", .55), (59.6, "F4", 1.1), (60.7, "E4", 1.1)], [(55, .3), (59, .46), (61.4, .56)], .2, attack=.2, overlap=.3, first=.5, last=.6)
    return {"violins": out, "cello_song": low, "shaken": shaken}


def horns():
    mine = [(turn(k), n, s * ROUND) for k, n, s, who in TUNE if who == "horns"]
    out = S.section(S.blank(), "horns", mine, [(turn(6), .6), (turn(8), .5)], 0, attack=.14, first=.14, last=.6)
    return {"horns": S.chorale(out, "horns", [(CLOSES + .3, 48.6, ["C3", "A3"], .34, .24, .6, 1.4), (59.6, BETWEEN, ["G3", "C4"], .3, .5, .5, .8)], -.15)}


CALLS = [(CLOSES + .6, [("C5", .3), ("D5", 1.4), ("C5", 1.2)], .42, "far"), (STOPS + .5, [("A4", .3), ("Bb4", 1.6), ("A4", 1.4)], .4, "far")]


def singer():
    return S.man(CALLS)


def air():
    return S.clouds([(MATCH, 9, ["D5", "A4"], .36, 2.4, 1), (JAR, HER, ["C5", "F5"], .38, 1.6, 1.4), (HER, HANDS, ["D5", "Bb4"], .38, 1, .8), (START, PLATE + 2, ["C5", "F5"], .44, .8, 2), (CLOSES, BANDAGE, ["C5", "F5"], .46, .5, 1.6), (CLAIRE, BETWEEN, ["C5", "F5"], .44, 1.4, .8), (BETWEEN, 70, ["A5", "D5"], .44, .8, 3)])


def crowd():
    return S.crowd([(START, 26, ["F3", "A3", "C4"], "oo", .4, .8, 1.4), (CLOSES, 48.4, ["F3", "A3", "C4"], "oo", .5, .5, 1.8), (59.6, 62.4, ["G3", "Bb3", "E4"], "uh", .4, 1, .8), (STOPS, 69, ["D3", "A3"], "uh", .46, 1.4, 2.6)])


def drums():
    return S.drums([(START, .3), (CLOSES, .4), (STOPS, .46), (BLACK, .4)])


PLAYED = {"piano": piano, "singer": singer, "beds": S.beds, "strings": strings, "horns": horns, "box": box, "air": air, "crowd": crowd, "drums": drums}
DESK = scene.desk_with(without=("voice", "light", "motor", "cymbal"), violins=-25, voice_far=-30, horns=-27, box=-31, vibes=-34, drums=-31, voices=-30)
DESK["shaken"] = (-31, 150, (3200, -1), .35, .15, 1.1)
SCORE = desk.Score(S.name, LENGTH, PLAYED, DESK, S.silent, scene.GIVE_WAY, lufs=-20)
LEVEL = [(0, 0), (LENGTH, 0)]

if __name__ == "__main__":
    SCORE.main(scene.levelled(LEVEL))
