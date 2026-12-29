"""And a Second: the Signalman is fought (signal/SignalFight; docs/the-nine-fourteen.md). G minor, and it never gets to its G.

    py -3 -I tools/music/and_a_second.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/and_a_second.wav and .mp3. A stretch for each part of the fight, which goes round until the next begins (fight.py), and how it ends; signal/SignalScore says where they are, so
nothing here may move without that.

ON RED NOTHING ARRIVES, ON CLEAR ALL OF IT DOES. So nothing in here arrives either. It is a train: wheels over the joints of a rail, short bows, a bass that runs. And every few bars, where a tune would come
home, his arm goes up: all of it is struck once and is left hanging in the air, there is a clock and one thin note, and then it lands, everybody at once. Nine-fourteen. And a second.

THE TUNE has a last note, and that is the one it doesn't get: it stops on the A over it, or on the F sharp under it, every time. The film that comes after the fight (nine_fifteen.py) is the same tune, in
the major, and there it is played to the end.

One arm: it runs, and it hangs. Two arms: one half of the hall is red and the other isn't, so what is on the left plays while what is on the right hangs, and then they change over; and then it is all of
them. A cracked lamp: he is holding a train up with it. There is one note that must not come down, over drums that go half as fast and weigh twice as much, and every fourth bar it slips, and he
hauls it back up. And when he is on one knee, and it is people who are being carried out: a heart, a clock, the same note, and the tune by itself on a piano, which has more of them round it each time it
comes.

A bar is two of his hammer's blows (52 ticks).
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import fight  # noqa: E402
import scene  # noqa: E402
from scene import P, desk, np  # noqa: E402

G = fight.Grid(2.6, 16)
ONE, TWO, THREE, KNEE = fight.Stretch(0, 4, 24), fight.Stretch(30, 2, 24), fight.Stretch(58, 2, 20), fight.Stretch(82, 2, 24)
PARTS = [ONE, TWO, THREE, KNEE]
ENDS = KNEE.ends                                                               # he lets it go
LENGTH = G(ENDS) + 6
BAR, STEP = G.bar, G.step

GM, EB, BB, F, CM, AB = (("G1", ["G2", "D3"], ["A#3", "D4"]), ("D#1", ["D#2", "A#2"], ["G3", "A#3"]), ("A#1", ["A#2", "F3"], ["A#3", "D4"]), ("F1", ["F2", "C3"], ["A3", "C4"]), ("C2", ["C3", "G3"], ["G3", "D#4"]),
                         ("G#1", ["G#2", "D#3"], ["C4", "D#4"]))
OPEN, HANG, D7, MAJOR = ("G1", ["G2", "D3"], ["A3", "D4"]), ("D1", ["D2", "A2"], ["G3", "A3"]), ("D1", ["D2", "A2"], ["F#3", "C4"]), ("G1", ["G2", "D3"], ["B3", "D4"])


def each(begins, chords):
    return [(begins + i,) + c for i, c in enumerate(chords)]


BARS = (ONE.round(each(0, [OPEN, OPEN, GM, HANG]) + each(4, [GM, GM, EB, HANG, GM, BB, F, HANG, EB, F, GM, D7, CM, GM, HANG, D7, GM, BB, CM, HANG, EB, CM, AB, D7]))
        + TWO.round(each(30, [OPEN, D7]) + each(32, [GM, GM, EB, HANG, CM, CM, F, D7, EB, EB, F, HANG, GM, BB, AB, D7, GM, GM, CM, HANG, EB, F, AB, D7]))
        + THREE.round(each(58, [HANG, HANG]) + each(60, [GM, EB, CM, HANG, GM, BB, F, D7, EB, F, GM, HANG, CM, GM, EB, D7, GM, AB, CM, D7]))
        + KNEE.round(each(82, [HANG, OPEN]) + each(84, [GM, GM, EB, HANG, GM, BB, F, HANG, EB, F, GM, D7, CM, BB, F, HANG, MAJOR, EB, CM, D7, MAJOR, BB, F, HANG]))
        + [(ENDS, "D1", ["D2", "A2"], [None, "A3"])])
BARS.sort(key=lambda q: q[0])
CHORDS = [(G(q[0]),) + tuple(q[1:]) for q in BARS]
# Where his arm is up. (The two in the last bars of a round are its first ones' again only if its first bars have one: they don't.)
HANGS = [3, 7, 11, 18, 23, 35, 43, 51, 63, 71, 87, 91, 99, 107]
SWELL = [(0, .8), (1, .46), (3.9, .6), (4, .5), (12, .56), (16, .6), (20, .56), (27.9, .74), (28, .5), (30, .86), (31, .6), (31.9, .8), (32, .54), (44, .64), (55.9, .82), (56, .54), (58, .94), (59, .6), (59.9, .84), (60, .66), (68, .72), (79.9, .88), (80, .66),
         (82, .8), (82.6, .3), (84, .34), (92, .42), (100, .56), (107.9, .7), (108, .34), (ENDS - .05, .4), (ENDS, .86), (ENDS + .5, .3), (ENDS + 1.1, 0)]

S = scene.Scene("and_a_second", LENGTH, CHORDS, fight.straight(SWELL, G), 914)
harmony = S.harmony


def chord(bar, step=0.0):
    return S.chord(G(bar, step))


def loud(points):
    return fight.straight(points, G)


def said(bar, notes, lengths):
    """(bar, step, note, steps)"""
    out, at = [], 0
    for n, s in zip(notes.split(), lengths):
        out.append((bar, at, n, s))
        at += s
    return out


def tune(notes, up=0, ring=1.0):
    return [(G(bar, step), P.midi(n) + up, STEP * s * ring) for bar, step, n, s in notes]


# ---- the tune, four bars at a time, and the last bar of each is a note short of home
def a(bar):
    return said(bar, "G4 A4 A#4", [6, 2, 8]) + said(bar + 1, "A4 D5", [6, 10]) + said(bar + 2, "C5 A#4 A4", [6, 2, 8]) + said(bar + 3, "A4", [3])


def b(bar):
    return said(bar, "A#4 C5 D5", [6, 2, 8]) + said(bar + 1, "D#5 D5 C5", [6, 2, 8]) + said(bar + 2, "A#4 C5 A4", [6, 2, 8]) + said(bar + 3, "F#4", [14])


def c(bar):
    return said(bar, "D5 D#5 F5", [6, 2, 8]) + said(bar + 1, "D5 C5 A#4", [6, 2, 8]) + said(bar + 2, "C5 D5 A#4 A4", [4, 4, 4, 4]) + said(bar + 3, "A4", [3])


FIRST = a(4) + b(12) + said(16, "D#5 D5 C5", [6, 2, 8]) + said(17, "A#4 G4 A4", [6, 4, 6]) + c(20) + said(24, "G4 A#4 D#5", [6, 2, 8]) + said(25, "D5 C5", [8, 8]) + said(26, "D#5 C5 G#4", [6, 4, 6]) + said(27, "A4 F#4", [10, 4])
LEFT = said(32, "G4 A4 A#4", [6, 2, 8]) + said(36, "C5 D5 D#5", [6, 2, 8]) + said(40, "A#4 G4 A#4", [6, 2, 8]) + said(44, "G4 A4 A#4", [6, 2, 8]) + said(48, "D5 C5 A#4", [6, 2, 8]) + said(52, "G4 A#4 D#5", [6, 2, 8])
RIGHT = said(33, "D5 C5 A4", [6, 2, 8]) + said(37, "G5 F5 D#5", [6, 2, 8]) + said(41, "D#5 F5 G5", [6, 2, 8]) + said(45, "F5 D#5 D5", [6, 2, 8]) + said(49, "A4 A#4 D5", [6, 2, 8]) + said(53, "F5 D#5 C5", [6, 2, 8])
BOTH = (said(34, "C5 A#4 A4", [6, 2, 8]) + said(35, "A4", [3]) + said(38, "C5 D5 C5", [6, 2, 8]) + said(39, "C5 A4 F#4", [6, 4, 4]) + said(42, "C5 A#4 A4", [6, 2, 8]) + said(43, "A4", [3]) + said(46, "D#5 D5 C5", [6, 4, 6]) + said(47, "D5 C5 A4", [6, 4, 4])
        + said(50, "C5 D5 A#4 A4", [4, 4, 4, 4]) + said(51, "A4", [3]) + said(54, "D#5 C5 G#4", [6, 4, 6]) + said(55, "A4 C5 F#5", [6, 4, 6]))
GREAT = c(60)[:-1] + said(63, "A4", [3]) + b(64)[:-1] + said(67, "F#4 A4", [8, 8]) + said(68, "G4 A#4 D#5", [6, 2, 8]) + said(69, "F5 D#5 C5", [6, 2, 8]) + said(70, "D5 C5 A#4", [6, 2, 8]) + said(71, "A4", [3]) + said(76, "D5 D#5 F5", [6, 2, 8]) + said(77, "D#5 D5 C5", [6, 2, 8]) + said(78, "G5 F5 D#5", [6, 2, 8]) + said(79, "D5 C5 F#4", [6, 4, 6])
KNELT = [a(84), a(88)[:3] + said(89, "D5 F5", [6, 10]) + said(90, "C5 A#4 A4", [6, 2, 8]) + said(91, "A4", [3]), b(92), said(96, "D#5 D5 C5", [6, 2, 8]) + said(97, "D5 C5 A#4", [6, 2, 8]) + said(98, "C5 A#4 A4", [6, 2, 8]) + said(99, "A4", [3]),
         said(100, "G4 A4 B4", [6, 2, 8]) + said(101, "A#4 D#5", [6, 10]) + said(102, "D5 C5 D#5", [6, 2, 8]) + said(103, "D5 F#4", [10, 6]), said(104, "D5 D5 G5", [6, 2, 8]) + said(105, "F5 D5", [6, 10]) + said(106, "C5 A#4 A4", [6, 2, 8]) + said(107, "A4", [3])]


def melody():
    return tune(FIRST + LEFT + RIGHT + BOTH + GREAT + [q for p in KNELT for q in p])


# ---- who plays

def runs(a_, b_):
    """The bars between these in which it runs: all those in which his arm isn't up."""
    return [bar for bar in range(a_, b_) if bar not in HANGS]


def struck_once(bar, ring=1.1, v=.8):
    """What is there when it stops: the chord, once."""
    q = chord(bar)
    return [(G(bar), n, ring, v) for n in (q[0], q[0] + 12)] + [(G(bar), n, ring, v - .2) for n in q[1:]]


def piano():
    lead, hands = [], []
    for i, p in enumerate(KNELT):
        lead += [(t, n, s + .5, .5 + .02 * i) for t, n, s in tune(p)]
        if i > 2:
            lead += [(t, n - 12, s + .4, .44 + .02 * i) for t, n, s in tune(p)]
    lead += [(t, n, s + .2, .54) for t, n, s in tune(GREAT)] + [(t, n - 12, s + .2, .5) for t, n, s in tune(GREAT)]
    for bar in (0, 30, 58, 82):
        q = chord(bar)
        hands += [(G(bar), q[0], 5, .9), (G(bar), q[0] + 12, 5, .86)] + [(G(bar), n, 4, .64) for n in q[2:]]
    for bar in HANGS:
        if bar < 82:
            hands += struck_once(bar)
        else:
            hands += [(G(bar), n, 2.4, .42) for n in chord(bar)[:3]]
    for bar in runs(4, 30) + runs(32, 58) + runs(60, 82):
        q, v = chord(bar), .54 if bar < 30 else .58 if bar < 58 else .68
        hands += [(G(bar), q[0], 1.2, v + .08), (G(bar), q[0] + 12, 1.2, v)] + ([(G(bar, 6), q[0] + 12, .5, v - .1), (G(bar, 12), q[0] + 12, .4, v - .08)] if bar < 58 else [(G(bar, 8), q[0], 1.0, v - .02), (G(bar, 8), q[1], 1.0, v - .08)])
    # The rail: two notes on top of one another, over and over, from far down the line.
    for bar in runs(1, 30):
        q = chord(bar)
        for k in (0, 2, 8, 10):
            hands.append((G(bar, k), q[3] + 12, .3, .26 + .02 * min(bar, 8) + (.08 if k in (0, 8) else 0)))
            hands.append((G(bar, k), q[4] + 12, .3, .2 + .02 * min(bar, 8)))
    for bar in runs(84, 110):
        q = chord(bar)
        for k, n in ((0, q[0] + 12), (6, q[2]), (8, q[3]), (14, q[2])):
            hands.append((G(bar, k), n, 1.6 if k else 2.4, .36 + .006 * (bar - 84 if bar < 108 else 0) + (.06 if k == 0 else 0)))
    hands += [(G(ENDS), n, 4.5, v) for n, v in ((26, .9), (38, .84), (45, .6))]
    return S.keys(lead, hands)


def box():
    """The clock, and what is seen through a window: a child's."""
    out = [(G(b, s), n, v) for b in (87, 91, 99, 107) for s, n, v in ((4, "A4", .44), (8, "D5", .38), (12, "A4", .34))]
    vibes = [(G(b), "A5", .46) for b in HANGS if b < 82] + [(G(b), n, .4) for b, n in ((82, "A5"), (92, "D5"), (100, "B5"), (104, "D6"))] + [(G(ENDS), "A5", .6)]
    return S.struck(out, vibes)


def glass():
    """What is left while his arm is up: one thin note, and it is the one over home. In the third part it is all there is that holds, and it slips."""
    out, light = S.blank(), S.blank()
    for bar in HANGS:
        v = .7 if bar < 58 else .62 if bar < 82 else .5
        for bus, who, up in ((out, "glass", -12), (light, "violins", 0)):
            P.Strings(who, .2, 0, 300 + bar).play(bus, G(bar), P.midi("A5") + up, BAR - .02, [(0, .25), (BAR * .7, v), (BAR, v + .1)], attack=.25, release=.12)
    held, slips = [], [(0, 0)]
    for bar in range(60, 82, 4):
        held.append((G(bar), "A5", G(min(4, 82 - bar))))
        if bar + 4 <= 82:                                                      # it comes down, further each time, and he gets under it again
            far = {60: .5, 64: .7, 68: .9, 72: 1.2, 76: 1.6}[bar]
            slips += [(G(bar + 2, 8), 0), (G(bar + 3, 8), -far), (G(bar + 3, 13), -far), (G(bar + 4) - .02, 0)]
    slips += [(LENGTH, 0)]
    shape = loud([(58, .9), (59, .6), (60, .56), (62, .7), (63.6, .5), (64, .8), (67.6, .5), (68, .8), (71.6, .55), (72, .84), (75.6, .55), (76, .88), (79.6, .6), (80, .6), (82, .6)])
    for bus, who, up in ((out, "glass", -12), (light, "violins", 0), (light, "violins", -7)):
        x = S.blank()
        S.section(x, who, [(G(58), P.midi("A5") + up, G(2))] + [(t, P.midi(n) + up, s) for t, n, s in held], shape, 0, attack=.06, overlap=.3, first=.04, last=.2)
        bus += scene.bend(x, slips)
    # On his knee it is very quiet, and it doesn't slip as long as there are hands under it.
    x = [(G(b_), "A5" if n != "D5" else "D5", G(k)) for b_, n, k in ((82, "A5", 2), (84, "A5", 3), (88, "A5", 3), (92, "A5", 4), (96, "A5", 3), (100, "D5", 4), (104, "D5", 3), (108, "A5", 2))]
    S.section(out, "glass", [(t, P.midi(n) - 12, s) for t, n, s in x], loud([(82, .6), (84, .4), (100, .5), (107, .56), (ENDS, .5)]), 0, attack=.4, overlap=.4, first=.05, last=.1)
    S.section(light, "violins", x[4:], loud([(96, .3), (104, .5), (107, .56), (108, .3), (ENDS, .3)]), 0, attack=.6, overlap=.4, first=.6, last=.1)
    # He lets it go.
    for bus, who, up in ((out, "glass", -12), (light, "violins", 0)):
        x = S.blank()
        S.section(x, who, [(G(ENDS), P.midi("A5") + up, 1.6)], loud([(ENDS, .8), (ENDS + .3, .6), (ENDS + .6, .1)]), 0, attack=.04, first=.03, last=.3)
        bus += scene.bend(x, [(0, 0), (G(ENDS) + .25, 0), (G(ENDS) + 1.4, -7), (LENGTH, -7)])
    return {"glass": out, "light": light}


def cellos():
    out, left = S.blank(), S.blank()
    for at, notes in ((4, a(4)), (12, b(12)), (20, c(20)), (24, [q for q in FIRST if 24 <= q[0] < 28])):
        S.section(out, "cellos", tune(notes, -12, 1.0), loud([(at, .5 + .008 * at), (at + 2.6, .68 + .006 * at), (at + 3, .72), (at + 3.3, .3), (at + 4, .3)] if at in (4, 20) else [(at, .56 + .008 * at), (at + 3, .74), (at + 3.9, .6)]), .22, attack=.07, overlap=.13, first=.08, last=.25)
    S.section(out, "cellos", tune([q for q in FIRST if 16 <= q[0] < 18], -12), loud([(16, .6), (18, .76)]), .22, attack=.07, overlap=.13, first=.08, last=.2)
    for bar in (8, 9, 10):                                                     # nobody has the tune: they hold
        S.section(out, "cellos", [(G(bar), chord(bar)[2] + 12, BAR)], loud([(8, .4), (11, .64)]), .22, attack=.2, overlap=.2, first=.2, last=.1)
    for q in range(32, 56, 4):                                                 # one side of the hall
        S.section(left, "cellos", tune([n for n in LEFT if n[0] == q], -12), loud([(32, .7), (56, .86)]), -.6, attack=.06, overlap=.12, first=.05, last=.25)
        S.section(left, "violas", tune([n for n in LEFT if n[0] == q], 0), loud([(32, .56), (56, .74)]), -.7, attack=.06, overlap=.12, first=.05, last=.25)
        S.section(out, "cellos", tune([n for n in BOTH if q + 2 <= n[0] < q + 4], -12), loud([(32, .72), (56, .9)]), -.2, attack=.06, overlap=.12, first=.05, last=.2)
    for a_, b_ in ((60, 64), (64, 68), (68, 72), (76, 80)):
        for up, who, pan in ((-12, "cellos", .25), (-12, "violas", -.3)):
            S.section(out, who, tune([n for n in GREAT if a_ <= n[0] < b_], up), loud([(60, .76), (72, .84), (80, .94)]), pan, attack=.06, overlap=.12, first=.05, last=.25)
    for i, p in enumerate(KNELT):
        if i > 0:
            S.section(out, "cellos", tune(p, -12), loud([(88, .4), (96, .54), (107, .72)]), .2, attack=.1, overlap=.18, first=.3, last=.4)
        if i > 3:
            S.section(out, "violas", tune(p, -12 if i < 5 else 0), loud([(100, .44), (107, .66)]), -.3, attack=.1, overlap=.18, first=.3, last=.4)
    return {"cello_song": out, "left": left}


def violins():
    out, right = S.blank(), S.blank()
    # Over the tune where it comes for the third time: down, as it goes up.
    S.section(out, "violins", [(G(20, k), n, STEP * s) for k, n, s in ((0, "A#5", 16), (16, "A5", 8), (24, "G5", 8), (32, "F5", 8), (40, "D5", 8))], loud([(20, .4), (23, .62)]), -.25, attack=.12, overlap=.25, first=.3, last=.1)
    S.section(out, "violins", tune([q for q in FIRST if q[0] >= 24], 0), loud([(24, .56), (28, .84)]), -.25, attack=.06, overlap=.12, first=.1, last=.15)
    for q in range(32, 56, 4):                                                 # the other
        S.section(right, "violins", tune([n for n in RIGHT if n[0] == q + 1], 0), loud([(32, .66), (56, .84)]), .65, attack=.05, overlap=.12, first=.04, last=.25)
        S.section(right, "violas", tune([n for n in RIGHT if n[0] == q + 1], -12), loud([(32, .56), (56, .76)]), .7, attack=.05, overlap=.12, first=.04, last=.25)
        S.section(out, "violins", tune([n for n in BOTH if q + 2 <= n[0] < q + 4], 0), loud([(32, .64), (56, .88)]), .2, attack=.05, overlap=.12, first=.04, last=.2)
    for a_, b_ in ((60, 64), (64, 68), (68, 72), (76, 80)):
        S.section(out, "violins", tune([n for n in GREAT if a_ <= n[0] < b_], 0), loud([(60, .7), (72, .8), (80, .94)]), -.2, attack=.05, overlap=.12, first=.04, last=.25)
    # The four bars of it with no tune: everybody pulls.
    S.section(out, "violins", [(G(72, 8 * i), n, STEP * 8) for i, n in enumerate(("G4", "D#5", "D5", "A#4", "G4", "A#4", "F#4", "A4"))], loud([(72, .6), (76, .86)]), -.2, attack=.06, overlap=.13, first=.05, last=.15)
    S.section(out, "violins", tune(KNELT[4]) + [], loud([(100, .4), (104, .56)]), -.2, attack=.12, overlap=.2, first=.5, last=.3)
    S.section(out, "violins", tune(KNELT[5]), loud([(104, .54), (107, .7), (107.3, .4)]), -.2, attack=.12, overlap=.2, first=.2, last=.4)
    return {"violins": out, "right": right}


def spic():
    """Bows that bounce: the train. While his arm is up there is nothing of it."""
    near, left, right = [], [], []
    accents = (0, 3, 6, 10, 13)
    for bar in runs(2, 30):
        q, grown = chord(bar), .3 if bar == 2 else 0
        for k in range(16):
            v = .5 + (.2 if k in accents else 0) - (.1 if k % 2 else 0) - grown + .006 * (bar - 4 if 4 <= bar < 28 else 0)
            near.append((G(bar, k), [q[1], q[1], q[2], q[1], q[3], q[2]][k % 6] if bar >= 8 else q[1] + (12 if k in accents else 0), v))
            if bar in (13, 14, 15, 16, 17, 21, 22, 24, 25, 26, 27):
                near.append((G(bar, k), [q[3], q[4], q[2] + 12, q[4]][k % 4] + 12, v - .12))
    for bar in runs(32, 58):
        q, beat = chord(bar), (bar - 32) % 4
        for k in range(16):
            v = .56 + (.2 if k in accents else 0) - (.08 if k % 2 else 0) + .006 * (bar - 32 if bar < 56 else 0)
            low, high = [q[1], q[1], q[2], q[1], q[3], q[2]][k % 6], [q[3], q[4], q[2] + 12, q[4]][k % 4] + 12
            if beat != 1:
                (left if beat == 0 else near).append((G(bar, k), low, v))
            if beat != 0:
                (right if beat == 1 else near).append((G(bar, k), high, v - .04))
    for bar in runs(60, 82):
        q = chord(bar)
        for k in range(16):                                                    # dug in, by twos
            if k % 4 != 3:
                near.append((G(bar, k), q[1] if k % 4 == 0 else q[2] if k % 4 == 1 else q[1], .62 + (.2 if k % 8 == 0 else .08 if k % 4 == 0 else 0) + .006 * (bar - 60 if bar < 80 else 0)))
        for k in (6, 7, 14, 15):
            near.append((G(bar, k), q[4] + 12, .6))
    for bar in runs(92, 108):                                                  # somebody is running, out and back
        q = chord(bar)
        for k in range(0, 16, 2 if bar < 100 else 1):
            near.append((G(bar, k), [q[3], q[2] + 12, q[4], q[2] + 12][(k // (2 if bar < 100 else 1)) % 4], .22 + .014 * (bar - 92) + (.08 if k % 8 == 0 else 0)))
    out, wide = fight.spiccato(S.blank(), near), S.blank()
    fight.spiccato(wide, left, pan=-.75, seed=15)
    fight.spiccato(wide, right, pan=-.75, seed=16)                             # (the violins sit on the other side from what it says)
    return {"spic": out, "wide": wide}


def bass():
    out, s = S.blank(), P.Strings("basses", .12, 0, 71)

    def low(bar):
        n = chord(bar)[0] + 12
        while n < 28:
            n += 12
        return n
    for bar in runs(4, 30) + runs(32, 58):
        for step, seconds, less in ((0, .34, 0), (3, .2, .12), (6, .3, .06), (10, .24, .1), (13, .24, .12)):
            s.play(out, G(bar, step), low(bar), seconds, (.62 if bar < 30 else .72) - less, attack=.02, release=.18)
    for bar in runs(60, 82):
        for step, seconds, less in ((0, .9, 0), (8, .7, .06), (14, .24, .12)):
            s.play(out, G(bar, step), low(bar), seconds, .84 - less, attack=.02, release=.25)
    for bar in HANGS:
        if bar < 82:
            s.play(out, G(bar), low(bar), .5, .84, attack=.015, release=.3)
    for bar in runs(92, 110):
        for step, seconds, less in ((0, 1.0, 0), (8, .6, .08)):
            s.play(out, G(bar, step), low(bar), seconds, .4 + .012 * (bar - 92 if bar < 108 else 0) - less, attack=.05, release=.3)
    return {"arm": out}


def horns():
    parts = [(G(0), G(1), ["G2", "D3"], .9, .4, .03, .6), (G(30), G(31), ["G2", "D3"], .94, .5, .03, .2), (G(31), G(32), ["D3", "F#3"], .6, .9, .1, .05), (G(58), G(59), ["D3", "A3"], .96, .6, .03, .2), (G(59), G(60), ["D3", "A3"], .6, .96, .1, .05), (G(82), G(83), ["D2", "A2"], .84, .2, .03, .9),
             (G(ENDS), G(ENDS, 8), ["D2", "A2"], .9, .3, .03, 1.2)]
    for bar in HANGS:                                                          # the blow it stops on
        if bar < 82:
            q = chord(bar)
            parts.append((G(bar), G(bar, 3), [q[1] + 12, q[2]], .86, .5, .02, .35))
    for bar in (8, 9, 10, 21, 22, 25, 26, 27, 38, 39, 46, 47, 50, 53, 54, 55):
        q = chord(bar)
        parts.append((G(bar), G(bar + 1), [q[1] + (12 if q[1] < 40 else 0), q[2]], .56 + .004 * bar, .5 + .006 * bar, .06, .15))
    for bar in runs(60, 82):
        q = chord(bar)
        parts.append((G(bar), G(bar + 1), [q[1] + (12 if q[1] < 40 else 0), q[2], q[3]], .74, .66, .04, .15))
    for bar in (100, 101, 102, 103, 104, 105, 106):
        q = chord(bar)
        parts.append((G(bar), G(bar + 1), [q[2], q[3]], .4 + .02 * (bar - 100), .42 + .02 * (bar - 100), .3, .3))
    return {"horns": S.chorale(S.blank(), "horns", parts, -.12)}


def air():
    parts = [(G(0), G(4), ["D4", "A4"], .44, .05, .6), (G(8), G(11), ["D5", "F5"], .36, .8, .1), (G(12), G(18), ["D5", "A#4"], .3, .6, .2), (G(20), G(23), ["D5", "F5"], .36, .4, .1), (G(24), G(28), ["D#5", "C5"], .4, .3, .1), (G(30), G(32), ["D4", "A4"], .56, .05, .2),
             (G(32), G(35), ["D5", "A#4"], .34, .3, .1), (G(36), G(40), ["D#5", "C5"], .36, .3, .1), (G(44), G(48), ["D5", "F5"], .4, .3, .1), (G(52), G(56), ["D#5", "C5"], .46, .3, .1), (G(58), G(60), ["A4", "D5"], .6, .05, .2), (G(60), G(71), ["D5", "A4"], .44, .3, .2), (G(72), G(82), ["D5", "A4"], .48, .3, .2),
             (G(82), G(84), ["D4", "A4"], .5, .05, 1.0), (G(84), G(96), ["D4", "A4"], .36, .8, .8), (G(96), G(107), ["D5", "A4"], .44, .8, .4), (G(107), G(ENDS), ["D4", "A4"], .36, .3, .1), (G(ENDS), G(ENDS, 6), ["D4", "A4"], .6, .03, 1.2)]
    return S.clouds(parts)


# (when, his line, how hard, from how near): the man, who has the note this is all short of no more than anybody has. No two have one shape: calls.py says so.
CALLS = [
    (G(10, 12), [("D5", .6), ("A4", 2.1)], .74, "far"),
    (G(18, 2), [("F5", 1.5), ("D#5", .5), ("D5", .5), ("A4", 1.9)], .84, "near"),
    (G(42, 14), [("A4", .5), ("D5", 1.9), ("C5", .6), ("A4", 1.7)], .84, "near"),
    (G(62, 14), [("D5", .5), ("G5", 1.8), ("F5", .5), ("D5", 2.0)], .9, "near"),
    (G(71, 2), [("G5", 1.4), ("D#5", .6), ("F5", .5), ("D5", 2.3)], .92, "near"),
    (G(98, 14), [("A4", 1.6), ("A#4", .6), ("G4", .6), ("A4", 1.9)], .72, "far"),
]


def singer():
    return S.man(CALLS)


def crowd():
    """The seven in the windows. They are only there while it hangs; and at the end, when it is them who are carried."""
    parts = [(G(b_) + .1, G(b_ + 1), ["D3", "A3", "D4"], "oo", .5 if b_ < 58 else .6, .8, .1) for b_ in HANGS if b_ < 82]
    for b_ in runs(68, 80):
        q = [n % 12 + 48 + (12 if n % 12 < 4 else 0) for n in chord(b_)[2:]]
        parts.append((G(b_), G(b_ + 1), q, "ah", .54 + .02 * (b_ - 68), .12, .12))
    for b_ in runs(92, 108):
        q = [n % 12 + 48 + (12 if n % 12 < 4 else 0) for n in chord(b_)[2:]]
        parts.append((G(b_), G(b_ + 1), q, "oo" if b_ < 100 else "ah", .4 + .012 * (b_ - 92), .3, .25))
    return S.crowd(parts)


# ---- hands on drums. (step, who, how hard): da-dum, da-dum, over the joints of a rail
WHEELS = [(0, "deep", .86), (0, "doum", .7), (1.5, "low", .54), (3, "ka", .34), (4, "doum", .5), (5.5, "ka", .4), (6, "low", .6), (8, "doum", .66), (8, "low", .5), (9.5, "low", .5), (11, "ka", .36), (12, "tek", .5), (13.5, "ka", .42), (14, "low", .52)]
FASTER = WHEELS + [(2, "ka", .3), (4, "tek", .54), (7, "ka", .36), (10, "slap", .4), (12, "low", .7), (15, "slap", .5)]
WEIGHT = [(0, "deep", 1.0), (0, "low", .9), (0, "doum", .8), (2, "log", .4), (4, "low", .54), (6, "log", .5), (7, "doum", .54), (8, "deep", .8), (8, "low", .86), (10, "log", .44), (11, "doum", .5), (12, "low", .6), (14, "low", .74), (15, "doum", .7)]
HEART = [(0, "deep", .74), (0, "low", .7), (3, "low", .5), (8, "low", .64), (11, "low", .46)]


def skins():
    out, rng = S.blank(), fight.Skins(23)

    def play(bars, pattern, lift=0.0, grows=0.0, side=1):
        for i, bar in enumerate(bars):
            for step, who, how in pattern:
                rng.play(out, G(bar, step), who, how + lift + grows * i / max(1, len(bars) - 1), side)
    play([1], WHEELS, -.28)
    play([2], WHEELS, -.14)
    play([b_ for b_ in runs(4, 12)] + [28, 29], WHEELS, -.02)
    play(runs(12, 28), FASTER, -.04, .08)
    play([31], WHEELS, -.1)
    for bar in runs(32, 58):
        beat = (bar - 32) % 4
        if beat < 2:                                                           # over there; and then over here
            for step, who, how in WHEELS:
                x = np.zeros((int(3.2 * P.RATE), 2), np.float32)
                rng.play(x, .02, who, how, 1)
                P.put(out, G(bar, step) - .02, x, -.6 if beat == 0 else .6)
        else:
            play([bar], FASTER, .04)
    play(runs(60, 82), WEIGHT, .0, .06)
    play(runs(84, 110), HEART, -.12, .14)
    play(runs(96, 108), WHEELS, -.34, .16)
    for bar in HANGS:
        for who, v in (("deep", .94), ("low", .84), ("slap", .7)):
            rng.play(out, G(bar), who, v if bar < 82 else v - .4)
    for bar in (0, 30, 58, 82, ENDS):
        for who, v in (("deep", 1.0), ("low", .9), ("doum", .9)):
            rng.play(out, G(bar), who, v)
    for bar in (27, 39, 47, 55, 67, 79, 31, 59):
        for step, who, v in ((12, "slap", .5), (13, "doum", .6), (14, "slap", .64), (15, "doum", .78)):
            rng.play(out, G(bar, step), who, v)
    for bar in runs(4, 30) + runs(32, 58):
        for k in range(16):
            rng.play(out, G(bar, k), "shake", .4 + (.2 if k in (0, 6, 12) else 0))
    return {"skins": out}


def clock():
    """A clock, which goes on when nothing else does. And iron: a joint in the rail, a long way off."""
    out, rng = S.blank(), fight.Skins(24)
    places = [(0, k, .3 + .02 * k) for k in (4, 8, 12)] + [(b_, k, .4) for b_ in (1, 2) for k in (0, 4, 8, 12)]
    places += [(b_, k, .74 if b_ < 82 else .6) for b_ in HANGS for k in (4, 8, 12)]
    places += [(b_, k, .34 if k else .42) for b_ in runs(83, 110) for k in (0, 4, 8, 12)] + [(ENDS, 8, .6), (ENDS, 12, .5), (ENDS + 1, 0, .4), (ENDS + 1, 4, .3)]
    side = 1
    for bar, step, v in places:
        side = -side
        rng.play(out, G(bar, step), "tap", v, side, 0)
    for bar in runs(4, 30) + runs(32, 58):
        rng.play(out, G(bar), "rail", .44, 1)
        rng.play(out, G(bar, 1.5), "rail", .34, 1)
    for bar in (0, 30, 58, 82):
        rng.play(out, G(bar), "iron", .8)
    for bar in runs(60, 82):
        rng.play(out, G(bar, 8), "iron", .5, -1 if bar % 2 else 1)
    return {"clock": out}


def drawn():
    """What hung, coming down: the chord of the next bar, backwards, into its first beat. (There is nothing louder than what lands.)"""
    out, p, rng = S.blank(), P.Piano(), fight.Skins(25)
    for bar in HANGS:
        if bar + 1 in (ONE.ends, TWO.ends, THREE.ends, KNEE.ends):
            continue
        x = np.zeros((int(3 * P.RATE), 2), np.float32)
        q = chord(bar + 1)
        for n in (q[0] + 12, q[1] + 12, q[2] + 12, q[3] + 12):
            p.play(x, 0, n, 2.6, .8)
        rng.play(x, 0, "iron", .9)
        fight.drawn_in(out, x, G(bar + 1), BAR * .8, 0 if bar < 82 else -7)
    return {"drawn": out}


def drums():
    hits = [(G(0), .94), (G(1), .4), (G(2), .5), (G(3), .8), (G(30), .98), (G(31), .6), (G(58), 1.0), (G(59), .7), (G(82), .98), (G(ENDS), .98)]
    for bar in HANGS:
        hits += [(G(bar), .9 if bar < 82 else .5), (G(bar + 1), .96 if bar < 82 else .56)]
    for bar in runs(4, 30) + runs(32, 58):
        hits += [(G(bar), .7 if bar < 30 else .78), (G(bar, 6), .46), (G(bar, 10 if bar % 2 else 13), .44)]
    for bar in runs(60, 82):
        hits += [(G(bar), .9), (G(bar, 8), .8), (G(bar, 14), .56)]
    for bar in runs(84, 110):
        hits += [(G(bar), .44 + .008 * (bar - 84 if bar < 108 else 0)), (G(bar, 3), .28)]
    return S.drums(hits, [(G(b_ + 1), -9 if b_ < 82 else -16) for b_ in HANGS if b_ not in (107,)] + [(G(30), -6), (G(32), -7), (G(58), -5), (G(60), -5), (G(68), -8), (G(76), -7), (G(100), -14)])


SOURCES = {"singer": os.path.join(P.kit.BUILD, "vocalset"), "crowd": os.path.join(P.kit.BUILD, "choir-src", "audio")}
PLAYED = {"piano": piano, "singer": singer, "beds": S.beds, "glass": glass, "violins": violins, "cellos": cellos, "spic": spic, "bass": bass, "horns": horns, "box": box, "air": air, "crowd": crowd, "drums": drums, "skins": skins, "clock": clock, "drawn": drawn}
MISSING = [who for who, where in SOURCES.items() if not os.path.isdir(where)]
NO_BUS = {"singer": ("voice", "voice_low", "voice_far", "answer"), "crowd": ("voices",)}
DESK = dict(scene.desk_with(without=("pluck", "voice_glide", "motor") + tuple(bus for who in MISSING for bus in NO_BUS[who]), light=-29, piano_lead=-26, piano_hands=-26, bed=-25.5, basses=-29, sub=-29, cello_song=-23.5, violins=-23, horns=-25, air=-30, drums=-22, box=-32, vibes=-34,
                            **({} if "singer" in MISSING else dict(voice=-22, voice_far=-26)), **({} if "crowd" in MISSING else dict(voices=-28))),
            arm=(-24, 30, (1400, -2), .06, .0, .9), skins=(-19.5, 40, (3500, 2), .09, .03, 1.15), spic=(-23.5, 60, (3500, 2), .10, .02, 1.1), wide=(-24.5, 60, (3500, 2), .10, .02, 1.3), glass=(-30, 250, (5000, 0), .4, .4, 1.2), clock=(-30, 200, (3000, 0), .24, .2, 1.3),
            left=(-25, 60, (3200, -.5), .2, .05, 1.2), right=(-25, 120, (3200, -.5), .2, .05, 1.2), drawn=(-27, 90, (3500, 1), .2, .1, 1.2))
DESK = {name: fight.nearer(bus) if name in ("drums", "piano_hands", "cello_song", "violins", "bed", "horns") else bus for name, bus in DESK.items()}
for who in MISSING:
    del PLAYED[who]
    print("without the", who, "(its recordings are not in build)")
SCORE = desk.Score(S.name, LENGTH, PLAYED, DESK, S.silent, scene.GIVE_WAY, lufs=-18)
LEVEL = fight.straight([(0, 0), (LENGTH / BAR, 0)], G)

if __name__ == "__main__":
    SCORE.main(scene.levelled(LEVEL))
