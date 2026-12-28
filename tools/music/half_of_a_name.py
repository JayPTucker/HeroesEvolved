"""Half of a Name: the Navigator's hold, and Lily taken out of the glass (reborn/ShipGeometry, client/reborn/ColdFilm; Volume Two, Chapter One). D minor, and F for as long as Lily has seen
them.

    py -3 -I tools/music/half_of_a_name.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/half_of_a_name.wav and .mp3. The clock is the film's own, seconds from its first tick.

SOMEBODY IS COUNTING THEM OFF. A beat of .98 s (b(0) is where Lily sees them) has nearly every picture on it: the faces three before, her hand on the first, the Navigator's first name on the third, her own
hand lifted on the eighth, the glass on the twelfth, Lily in its arms on the thirteenth, half of a name on the fourteenth, and on the fifteenth it folds. The Navigator says their names one after another, so
there is one low note to each of them, and it is never another note.

Lily's tune (nine_evenings.py) begins as she sees them, and gets as far as the names. "Take her to the light" is the F sharp her light has in the hall and up the tower (counting_for_years.py): it is
the first time anybody hears it, and it isn't kind.

THE LAMP has the rest. It rolls down the deck to them slower and slower (ShipGeometry.lamp), and the music box has a note at every ninth part of the way it goes: C A F G A, Bb G D E. That is all of her first
phrase but its last note, and it stops where the lamp does. Then the Navigator lets go of the wheel, and what is left are the two notes the Endborn have (the_landing.py).

The man has two notes each time, because that is all anybody gets to say: down a fourth, far off, for the faces; and near, a step up, as she is folded away. The second comes when she is gone.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import scene  # noqa: E402
from scene import P, desk  # noqa: E402

FACES, SEES, HAND, NAMES, LIFTS, WORDS, OPENS, TAKES, CALLS_OUT, FOLDS, GONE, STOPS, LETS_GO, TURNED, FILM_ENDS = 2.3, 5.2, 6.2, 8.2, 13.1, 13.5, 17.0, 17.8, 18.9, 19.9, 20.5, 23.1, 24.0, 25.4, 26.2
LENGTH = 32.6


def b(beat):
    return SEES + .98 * beat


def rolls(k):
    """When the lamp has gone `k` ninths of the way (the last of them is where it stops)."""
    return GONE + .05 + (STOPS - GONE - .05) * (1 - (1 - k / 8) ** (1 / 2.4))


CHORDS = [
    (0, "D1", ["D2", "A2"], [None, None]), (b(-3), "D1", ["D2", "A2"], ["F3", "D4"]), (b(-1.5), "Bb1", ["Bb2", "F3"], ["A3", "D4"]),
    (b(0), "F1", ["F2", "C3"], ["A3", "C4"]), (b(2), "Bb1", ["Bb2", "F3"], ["Bb3", "D4"]),
    (b(3), "D1", ["D2", "A2"], ["F3", None]), (b(4), "D1", ["D2", "Bb2"], ["Eb3", "G3"]), (b(5), "D1", ["D2", "A2"], ["F3", "A3"]), (b(6), "D1", ["D2", "Bb2"], ["G3", "Bb3"]), (b(7), "D1", ["D2", "A2"], ["A3", "C#4"]),
    (b(8), "G1", ["G2", "D3"], ["Bb3", "D4"]), (b(10), "D1", ["D2", "A2"], ["F#3", "D4"]), (b(11), "Eb1", ["Eb2", "Bb2"], ["G3", "Eb4"]),
    (b(12), "Bb1", ["Bb2", "F3"], ["D4", "F4"]), (b(13), "C2", ["C3", "G3"], ["E4", "G4"]), (b(14), "G1", ["G2", "D3"], ["Bb3", "D4"]), (b(15), "Bb1", ["Bb2", "F3"], ["D4", "F4"]),
    (GONE, "D1", ["D2", "A2"], ["F3", "D4"]), (21.4, "Bb1", ["Bb2", "F3"], [None, "D4"]), (22.6, "A1", ["A2", "E3"], [None, None]),
    (LETS_GO, "D1", ["D2", "Bb2"], ["Eb3", "G3"]), (24.7, "D1", ["D2", "A2"], ["F3", "A3"]), (TURNED, "D1", ["D2", "Bb2"], ["Eb3", "G3"]), (FILM_ENDS, "D1", ["D2", "A2"], ["D3", "A3"]), (28.4, "D1", ["D2", "A2"], [None, None]),
]
SWELL = [(0, .24), (2.1, .3), (2.4, .42), (5, .44), (5.3, .6), (7.8, .56), (8.2, .46), (12.6, .54), (13.1, .62), (14.8, .66), (16.2, .74), (17, .86), (19.7, 1), (20.5, .9), (21.4, .56), (22.6, .38), (23.8, .3), (24.1, .74), (25.2, .7), (25.5, .84), (26.2, .96), (27.2, .7), (29, .4), (LENGTH, 0)]

# Lily's tune, as she sees them: (second, note, seconds, weight). It would go on to a Bb, and there is somebody at the wheel.
SEEN = [(b(0), "C5", .98, .04), (b(1), "A4", .49, 0), (b(1.5), "F4", .49, -.02), (b(2), "G4", .49, 0), (b(2.5), "A4", .9, .04)]
# The names, and the two hands.
SAID = [(b(3 + k), "D3", .8) for k in range(5)]
# Lifted out: up to where she calls.
LIFTED = [(b(12), "D5", .49), (b(12.5), "F5", .49), (b(13), "G5", .49), (b(13.5), "A5", .49), (b(14), "Bb5", .98), (b(15), "A5", GONE - b(15)), (GONE, "F5", 1.0), (21.5, "D5", 1.3)]
# What rolls down the deck: her tune, but for its last note.
ROLLED = [(rolls(k), n) for k, n in enumerate(["C5", "A4", "F4", "G4", "A4", "Bb4", "G4", "D4", "E4"])]
TURNS = [(LETS_GO, "Eb3", .7), (24.7, "D3", .7), (TURNED, "Eb3", .8), (FILM_ENDS, "D3", 2.6)]


def melody():
    out = [(t, P.midi(n), s) for t, n, s, _ in SEEN] + [(t, P.midi(n), s) for t, n, s in SAID + LIFTED + TURNS]
    return out + [(t, P.midi(n), (ROLLED + [(STOPS + .8, None)])[k + 1][0] - t) for k, (t, n) in enumerate(ROLLED)]


S = scene.Scene("half_of_a_name", LENGTH, CHORDS, SWELL, 197)
harmony = S.harmony


def under(notes, by=12):
    return [(q[0], P.midi(q[1]) - by) + tuple(q[2:]) for q in notes]


def piano():
    lead = [(t, n, s + .9, .44 + v) for t, n, s, v in SEEN] + [(t, n, s + .5, .54 + .02 * k) for k, (t, n, s) in enumerate(LIFTED[:6])] + [(GONE, "F5", 2, .46), (21.5, "D5", 2, .32)]
    lead += [(b(-3), "A5", 1.6, .34), (b(-2.5), "D6", 1.6, .3), (b(-1.5), "F5", 1.6, .34), (b(-1), "A5", 1.4, .32)]
    lead += [(b(10), "F#5", 1.8, .5), (b(10.5), "A5", 1.4, .42), (b(11), "Bb5", 1.2, .44)]
    lead += [(STOPS, "E4", 1.4, .26)]
    hands = [(0, "D1", 3, .5), (0, "D2", 3, .4), (b(-3), "D1", 2.4, .46), (b(-1.5), "Bb1", 2, .42), (b(0), "F1", 2.4, .52), (b(0), "F2", 2.4, .44), (b(1), "C3", 1.4, .36), (b(2), "Bb1", 1.4, .46), (b(2.5), "F2", .9, .38)]
    # One low note to a name.
    hands += [(b(3 + k), n, .9, .58 + .03 * k) for k in range(5) for n in ("D1", "D2")]
    hands += [(b(8), "G1", 2, .62), (b(8), "G2", 2, .54), (b(8.5), "D1", 1.4, .5), (b(10), "D1", 1.4, .58), (b(10), "D2", 1.4, .5), (b(11), "Eb1", 1.2, .64), (b(11), "Eb2", 1.2, .56)]
    for k in range(6):
        q = S.chord(b(12 + k / 2))
        hands += [(b(12 + k / 2), q[0] if k % 2 == 0 else q[1], .8, .7 + .02 * k), (b(12.25 + k / 2), q[2], .4, .5 + .02 * k)]
    hands += [(b(15), "Bb1", .8, .84), (b(15), "Bb2", .8, .76), (GONE, "D1", 3, .74), (GONE, "D2", 3, .62), (21.4, "Bb1", 2, .4), (22.6, "A1", 2, .32),
              (LETS_GO, "D1", 2, .86), (LETS_GO, "Eb2", 1.4, .62), (24.7, "D1", 1.2, .6), (TURNED, "D1", 1.4, .82), (TURNED, "Eb2", 1.2, .66), (FILM_ENDS, "D1", 5, .94), (FILM_ENDS, "D2", 5, .82)]
    return S.keys(lead, hands)


def box():
    ring = [(t, n, .34 + v) for t, n, _, v in SEEN] + [(t, n, .54 - .012 * k) for k, (t, n) in enumerate(ROLLED)]
    return S.struck(ring, [(b(-3), "D6", .32), (b(-2), "A5", .28), (b(0), "F6", .34), (HAND, "A5", .3), (b(10), "F#6", .46), (b(12), "D6", .36), (STOPS, "E5", .24)], [(b(3 + k), "D3", .5 + .02 * k) for k in range(5)] + [(b(3.5 + k), "A2", .34) for k in range(5)])


def cold():
    """The glass: bowed metal, a fifth, and the light's own note when she says it."""
    out = S.blank()
    P.cloud(out, 0, b(0), ["D5", "A5"], "vibes_bowed", .3, 1.2, 1.8, .5, 5000, seed=1971)
    P.cloud(out, b(8.5), b(11) - b(8.5), ["F#5", "D5"], "vibes_bowed", .6, 1.2, .5, .5, 5000, seed=1972)
    P.cloud(out, GONE, LETS_GO - GONE, ["D5", "A5"], "vibes_bowed", .26, .8, .8, .5, 5000, seed=1973)
    return {"glass": out}


def violins():
    out, light = S.blank(), S.blank()
    S.section(light, "violins", [(b(-3), "D6", b(0) - b(-3)), (b(0), "C6", b(3) - b(0))], [(2.3, .16), (4.8, .28), (5.2, .4), (7, .4), (8, .22)], -.2, attack=.7, overlap=.5, first=1.0, last=.8)
    S.section(out, "violins", [(t, n, s) for t, n, s, _ in SEEN], [(5.2, .4), (6.4, .46), (8, .34)], -.25, attack=.2, overlap=.3, first=.5, last=.6)
    # Nobody turns round: one note over the names, and it gets nearer.
    S.section(light, "violins", [(b(3), "A5", b(8) - b(3)), (b(8), "Bb5", b(9.5) - b(8)), (b(9.5), "A5", .49), (b(10), "F#5", .98), (b(11), "G5", .98)], [(8.2, .1), (11, .24), (13, .46), (15, .6), (16.9, .74)], -.2, attack=.3, overlap=.35, first=1.2, last=.2)
    S.section(out, "violas", [(b(10), "A4", .98), (b(11), "Bb4", .98)], [(15, .4), (16.9, .66)], .1, attack=.2, overlap=.3, first=.4, last=.2)
    lift = [(17, .66), (18.9, .94), (19.9, 1), (20.6, .84), (21.5, .4), (22.7, .14)]
    S.section(out, "violins", LIFTED, lift, -.35, attack=.08, overlap=.18, first=.12, last=1.4)
    S.section(out, "violins", under(LIFTED), lift, .35, attack=.08, overlap=.18, first=.12, last=1.4)
    S.section(out, "violas", [(b(12), "F4", .98), (b(13), "G4", .98), (b(14), "D4", .98), (b(15), "F4", GONE - b(15)), (GONE, "D4", 2)], lift, .1, attack=.08, overlap=.2, first=.12, last=1.4)
    S.section(out, "violins", [(LETS_GO, "Bb4", .7), (24.7, "A4", .7), (TURNED, "Bb4", .8), (FILM_ENDS, "A4", 1.6)], [(24, .5), (25.4, .7), (26.2, .94), (27.8, .2)], -.1, attack=.06, overlap=.1, first=.08, last=2.0)
    return {"violins": out, "light": light}


def cellos():
    out, motor = S.blank(), S.blank()
    S.section(out, "cellos", [(b(-3), "D3", 1.47), (b(-1.5), "F3", 1.47), (b(0), "A3", .98), (b(1), "C4", .98), (b(2), "D4", .9)], [(2.3, .3), (5.2, .5), (7, .5), (8, .34)], .2, attack=.24, overlap=.34, first=.8, last=.5)
    S.section(out, "cellos", [(b(8), "D3", .49), (b(8.5), "Bb2", .98), (b(9.5), "G2", .49), (b(10), "F#3", .98), (b(11), "Eb3", .98)], [(13, .5), (15, .6), (16.9, .8)], .25, attack=.12, overlap=.22, first=.2, last=.2)
    S.section(out, "cellos", [(b(12), "Bb3", .98), (b(13), "C4", .98), (b(14), "G3", .98), (b(15), "F3", GONE - b(15)), (GONE, "A3", .95), (21.45, "F3", 1.1), (22.6, "E3", 1.2)], [(17, .7), (19.9, .96), (20.6, .8), (21.5, .4), (23.6, .16)], .25, attack=.08, overlap=.2, first=.1, last=.9)
    S.section(out, "cellos", TURNS, [(24, .84), (25.2, .66), (25.4, .9), (26.2, 1), (28.8, .2)], .25, attack=.05, overlap=.1, first=.05, last=2.2)
    bows = []
    for k in range(0, 26):                                                     # from her lifted hand: something very tall is on its way
        beat = 8.5 + k / 4
        if beat >= 15:
            break
        q = S.chord(b(beat))
        v = float(scene.curve([(8.5, .26), (11.8, .56), (12, .66), (14.9, .92)])(beat))
        bows.append((b(beat), [q[1] + 12, q[2], q[1] + 12, q[-1]][k % 4], .11, v + (.1 if k % 4 == 2 else 0)))
    for k in range(9):                                                         # and she turns round
        t = 24.7 + (FILM_ENDS - 24.7) * k / 9
        bows.append((t, [38, 45, 50, 45][k % 4], .1, .44 + .055 * k))
    return {"cello_song": out, "motor": S.short(motor, bows)}


def horns():
    parts = [(b(3), b(4), ["D3"], .3, .2, .1, .2), (b(4), b(5), ["Eb3"], .34, .22, .1, .2), (b(5), b(6), ["D3", "F3"], .36, .24, .1, .2), (b(6), b(7), ["Eb3", "G3"], .42, .3, .1, .2), (b(7), b(8), ["C#3", "A3"], .46, .5, .1, .2),
             (b(8), b(10), ["D3", "Bb3"], .6, .4, .06, .4), (b(10), b(11), ["D3", "F#3"], .5, .6, .2, .2), (b(11), b(12), ["Eb3", "Bb3"], .64, .8, .1, .1),
             (b(12), b(13), ["F3", "Bb3"], .84, .8, .05, .1), (b(13), b(14), ["G3", "C4"], .86, .86, .05, .1), (b(14), b(15), ["G3", "D4"], .9, .94, .05, .08), (b(15), GONE, ["F3", "D4"], .98, .94, .04, .1), (GONE, 22.2, ["D3", "A3"], .86, .24, .04, 1.2),
             (LETS_GO, 24.7, ["Eb3", "Bb2"], .94, .6, .03, .1), (24.7, TURNED, ["D3", "A2"], .6, .7, .06, .1), (TURNED, FILM_ENDS, ["Eb3", "Bb2"], .9, .9, .03, .06), (FILM_ENDS, 28.6, ["D3", "A2"], 1, .3, .03, 1.6)]
    return {"horns": S.chorale(S.blank(), "horns", parts, -.15)}


CALLS = [(b(-3) + .15, [("G4", 1.3), ("D4", 1.45)], .4, "far"), (CALLS_OUT + .05, [("C5", 1.55), ("D5", 1.9)], .95, "near")]


def singer():
    return S.man(CALLS)


def air():
    return S.clouds([(0, b(0) + .4, ["A5", "D5"], .44, .8, 1), (b(0), b(3), ["C5", "F5"], .46, .5, 1), (b(3), b(8), ["D5", "A4"], .36, 1.4, .5), (b(8), b(10), ["Bb4", "D5"], .44, .4, .5), (b(10), b(11), ["F#5", "A5"], .56, .4, .3), (b(11), b(12), ["Eb5", "G5"], .54, .2, .1),
                     (b(12), b(14), ["F5", "D5"], .56, .1, .2), (b(14), GONE, ["D5", "Bb5"], .62, .1, .6), (GONE, LETS_GO + .2, ["A5", "D5"], .5, .4, 1.4), (LETS_GO, 30, ["Eb5", "A4"], .46, .1, 3)])


def crowd():
    return S.crowd([(b(-3), b(0), ["D3", "A3"], "oo", .46, 1.4, 1), (b(5), b(8), ["D3", "A3"], "uh", .44, 1.6, .5), (b(10), b(11), ["F#3", "A3", "D4"], "oo", .56, .4, .3), (b(12), b(13), ["F3", "Bb3", "D4"], "ah", .66, .1, .1), (b(13), b(14), ["G3", "C4", "E4"], "ah", .72, .1, .1),
                    (b(14), b(15), ["G3", "Bb3", "D4"], "ah", .8, .1, .1), (b(15), 21.6, ["F3", "Bb3", "D4"], "ah", .84, .06, 1.6), (LETS_GO, FILM_ENDS, ["D3", "Eb3"], "uh", .56, .1, .1), (FILM_ENDS, 28.6, ["D3", "A3"], "uh", .66, .05, 2.4)])


def drums():
    hits = [(b(3 + k), .5 + .03 * k) for k in range(5)] + [(b(8), .66), (b(9), .4), (b(10), .5), (b(11), .62), (b(11.5), .54), (b(12), .84), (b(13), .72), (b(13.5), .6), (b(14), .86), (b(14.5), .72), (b(15), .96), (GONE, .8), (LETS_GO, .9), (TURNED, .84), (25.8, .7), (FILM_ENDS, 1), (27.2, .5), (28.2, .4)]
    return S.drums(hits, [(OPENS, -10), (FOLDS, -5), (FILM_ENDS, -5)])


PLAYED = {"piano": piano, "singer": singer, "beds": S.beds, "violins": violins, "cellos": cellos, "horns": horns, "box": box, "cold": cold, "air": air, "crowd": crowd, "drums": drums}
DESK = scene.desk_with(box=-31, pluck=-33, voice_far=-30)
DESK["glass"] = (-29, 200, (4000, 0), .5, .5, 1.2)
SCORE = desk.Score(S.name, LENGTH, PLAYED, DESK, S.silent, scene.GIVE_WAY)
LEVEL = [(0, .5), (2.3, 1), (5, 1), (8, 2), (12.8, 2.5), (15, 0), (17, -1.5), (19, -2.5), (20.6, -2), (21.6, 1.5), (23.7, 2), (24.1, -.5), (26.5, -.5), (28.5, 1.5), (LENGTH, 2)]

if __name__ == "__main__":
    SCORE.main(scene.levelled(LEVEL))
