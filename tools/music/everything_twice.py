"""Everything Twice: Guynorman's fight, as the arm has him (guynorman/GuyFight; Volume Two, Chapter Two). D minor, with the E flat of the Endborn's king in it (the_landing.py), and D major up on
the light.

    py -3 -I tools/music/everything_twice.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/everything_twice.wav and .mp3. A stretch for each part of the fight, which goes round until the next begins (fight.py), and how it ends; guynorman/GuyScore says where
they are, so nothing here may move without that.

WHAT HE BREAKS, HE BREAKS TWICE: a blow of his hangs in the air, and when he closes his hand it lands again. So here everything is heard twice. A bar is 1.3 s, which is the time he winds the light in
with (come_down_love.py), the time her lullaby rocks in (up_you_get.py) and, to a tick, how long his fist takes to come down; and every bar is said, and then the next is the same bar again, from the
other side and with its body gone. At the end of every stretch it is done to the whole orchestra: they come down on a chord, it is held in the air for a bar, and it lands again.

THERE ARE TWO OF HIM, and they don't count the same. A bar has six in it. The arm takes them by threes, two great steps to a bar; he takes them by twos, as he walks (six_oclock.py): one, two, three.

He is still asking after her. LILY'S TUNE (nine_evenings.py) is what he fights to. In the yard it is in the minor, low, and never gets past its second bar. Up the tower it is gone, and there is only
the stair: the arm takes hold a step higher every time, D to D, and whatever his other hand had hold of it still has when the arm has gone on, and is dragged after it (not_that_way.py). At the top the
arm falls back to the bottom, and begins again. On her light it is in the major, whole, with the F sharp that is her light over it (the_gap.py); then the arm has him back; and then it is sung by all of
them, first where she had it, in G, and then with its third let down.

The man calls six times, twice to a part, and no two of them are the same (CALLS).
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import fight  # noqa: E402
import scene  # noqa: E402
from scene import P, desk, np  # noqa: E402

G = fight.Grid(1.3, 12)                                                        # (twelve steps: two to each of the six)
YARD, STAIR, LIGHT = fight.Stretch(0, 4, 48), fight.Stretch(54, 4, 48), fight.Stretch(108, 4, 48)
PARTS = [YARD, STAIR, LIGHT]
ENDS = LIGHT.ends                                                              # he is down
LENGTH = G(ENDS + 8) + 4
BAR, SIX = G.bar, G.bar / 6
# Where they all come down, and what they came down on hangs for a bar, and lands again.
HANGS = [50, 104, 158]

# ---- what they stand on: a chord is two bars, the one that is said and the one that says it again

DM, GM6, BB, GM, EB, A, F, C = (("D1", ["D2", "A2"], ["F3", "A3"]), ("D1", ["D2", "Bb2"], ["E3", "G3"]), ("Bb1", ["Bb2", "F3"], ["Bb3", "D4"]), ("G1", ["G2", "D3"], ["Bb3", "D4"]), ("Eb1", ["Eb2", "Bb2"], ["G3", "Bb3"]),
                                ("A1", ["A2", "E3"], ["A3", "C#4"]), ("F1", ["F2", "C3"], ["A3", "C4"]), ("C2", ["C3", "G3"], ["C4", "E4"]))
FA, CE, DA, AC, TOP, DTOP = ("A1", ["A2", "F3"], ["A3", "C4"]), ("E1", ["E2", "C3"], ["G3", "C4"]), ("A1", ["A2", "F3"], ["A3", "D4"]), ("C#2", ["C#3", "A3"], ["A3", "E4"]), ("D2", ["D3", "A3"], ["D4", "F4"]), ("D2", ["D3", "A3"], ["D4", "F#4"])
D, ACS, BM, G_, DF, EM, DAM = ("D1", ["D2", "A2"], ["F#3", "A3"]), ("C#2", ["C#3", "G3"], ["A3", "E4"]), ("B1", ["B2", "F#3"], ["B3", "D4"]), ("G1", ["G2", "D3"], ["B3", "D4"]), ("F#1", ["F#2", "D3"], ["A3", "D4"]), ("E1", ["E2", "B2"], ["G3", "B3"]), ("A1", ["A2", "F#3"], ["A3", "D4"])
BLOW = ("D1", ["D2", "Eb2"], ["Eb3", "A3"])


def by_two(begins, chords, each=2):
    return [(begins + each * i,) + c for i, c in enumerate(chords)]


BARS = (YARD.round([(0,) + DM, (2,) + BLOW] + by_two(4, [DM, GM6, DM, BB, DM, GM, EB, A]) + by_two(20, [BB, FA, GM, A, BB, C, DM, BLOW]) + by_two(36, [DM, BB, F, C, GM, EB, A, A]))
        + STAIR.round([(54,) + BLOW, (56,) + GM6] + by_two(58, [DM, EB, F, GM, A, BB, C, TOP]) + by_two(74, [DM, CE, F, GM, DA, BB, AC, DTOP]) + by_two(90, [DM, EB, F, GM, A, BB, C], 1) + [(97,) + TOP] + by_two(98, [DM, EB, GM6, A]))
        + LIGHT.round([(108,) + D] + by_two(112, [D, ACS, BM, G_, DF, EM, BB, A]) + by_two(128, [DM, DM, BB, F, GM, EB, A, A]) + by_two(144, [BB, C, D, BM, G_, GM, DAM, A]))
        + [(ENDS, "D1", ["D2", "A2"], ["D3", "A3"]), (ENDS + 2, "D1", ["D2", "A2"], [None, "D3"])])
BARS.sort(key=lambda q: q[0])
CHORDS = [(G(q[0]),) + tuple(q[1:]) for q in BARS]
SWELL = [(0, .8), (3, .56), (4, .5), (20, .56), (28, .62), (36, .6), (44, .74), (50, .9), (52, .5), (54, .9), (56, .7), (58, .54), (72, .74), (74, .5), (88, .78), (90, .7), (98, .92), (104, .94), (106, .54),
         (108, .86), (110, .7), (112, .56), (126, .66), (128, .7), (142, .76), (144, .74), (152, .84), (158, .95), (160, .56), (ENDS - .1, .56), (ENDS, .8), (ENDS + 3, .4), (ENDS + 9, .2), (ENDS + 11, 0)]

S = scene.Scene("everything_twice", LENGTH, CHORDS, fight.straight(SWELL, G), 311)
harmony = S.harmony


def chord(bar, step=0.0):
    return S.chord(G(bar, step))


# ---- Lily's tune, as he has it: (bar, note, how many of the six). A bar is said, and then said again.

RUN = [2, 1, 1, 1, 1]


def said(bar, notes, lengths=RUN):
    out, at = [], 0
    for n, s in zip(notes.split(), lengths):
        out.append((bar, 2 * at, n, s))
        at += s
    return out


LOW = (said(4, "A4 F4 D4 E4 F4") + said(6, "G4 E4 Bb3 C#4 D4") + said(8, "A3", [6]) + said(10, "F4 D4", [3, 3]) + said(12, "A4 F4 D4 E4 F4") + said(14, "Bb4 A4 G4 F4 G4") + said(16, "G4 Eb4", [3, 3]) + said(18, "E4 C#4", [3, 3]))
OVER = (said(36, "D5 A4 F4 G4 A4") + said(38, "D5 Bb4 F4 G4 Bb4") + said(40, "C5 A4 F4 G4 A4") + said(42, "E5 C5", [3, 3]) + said(44, "D5 Bb4 G4 A4 Bb4") + said(46, "G5 Eb5", [3, 3]) + said(48, "E5 C#5 A4 B4 C#5"))
WHOLE = (said(112, "A4 F#4 D4 E4 F#4") + said(114, "G4 E4 B3 C#4 E4") + said(116, "D4 F#4", [3, 3]) + said(118, "B4 G4 D4 E4 G4") + said(120, "D5 A4 F#4 G4 A4") + said(122, "B4 G4 E4 F#4 G4") + said(124, "F4 D4", [3, 3]) + said(126, "E4 A4", [3, 3]))
ALL = (said(144, "D5 F5", [3, 3]) + said(146, "E5 D5 C5 D5 E5") + said(148, "F#5 D5", [3, 3]) + said(150, "F#5 D5 B4 C#5 D5") + said(152, "D5 B4 G4 A4 B4") + said(154, "D5 Bb4 G4 A4 Bb4") + said(156, "A4 F#4 D4 E4 F#4"))
LOW, OVER, WHOLE = YARD.round(LOW), OVER, LIGHT.round(WHOLE)
# The arm goes on, and he is dragged after it: (when the arm has gone, what he still has, where he is dragged to). Up the first stair, the second and the third.
DRAGGED = [(58, "A4", "A4"), (60, "A4", "Bb4"), (62, "Bb4", "C5"), (64, "C5", "D5"), (66, "D5", "E5"), (68, "E5", "F5"), (70, "F5", "G5"), (72, "G5", "A5")]
HURRIED = [(90, "A4", "A4"), (91, "A4", "Bb4"), (92, "Bb4", "C5"), (93, "C5", "D5"), (94, "D5", "E5"), (95, "E5", "F5"), (96, "F5", "G5"), (97, "G5", "A5")]


def tune(notes, up=0, bars=0, ring=1.0):
    return [(G(bar + bars, step), P.midi(n) + up, SIX * s * ring) for bar, step, n, s in notes]


def melody():
    return tune(LOW + OVER + WHOLE + ALL)


def loud(points):
    return fight.straight(points, G)


# ---- who plays

def piano():
    lead, hands = [], []
    for notes, v in ((LOW, .5), (WHOLE, .5)):
        lead += [(t, n, s + .3, v) for t, n, s in tune(notes)]
    lead += [(t, n + 12, s + .3, .4) for t, n, s in tune(WHOLE)]
    lead += [(t, n, s + .4, .56) for t, n, s in tune(ALL)] + [(t, n - 12, s + .4, .5) for t, n, s in tune(ALL)]
    # The arm's two steps to a bar, at the bottom of the keyboard: hard, and again.
    for bar, low, _, _ in BARS:
        n = P.midi(low)
        hands += [(G(bar), n, 2.2, .7), (G(bar), n + 12, 2.2, .6), (G(bar + 1), n + 12, 1.1, .4)]
    for bar in HANGS:
        q = chord(bar)
        for b, v in ((bar, .9), (bar + 1, .84)):
            hands += [(G(b), q[0], 1.6, v), (G(b), q[0] + 12, 1.6, v - .04)] + [(G(b), n, 1.4, v - .2) for n in q[2:]]
    # By twos, as he walks: quietly under the call, and on her light.
    for a, b, v in ((20, 36, .34), (74, 88, .36), (112, 126, .34), (160, 162, .34)):
        for bar in range(a, b):
            q = chord(bar)
            hands += [(G(bar, 2 * k), [q[1] + 12, q[2], q[3], q[4], q[3], q[2]][k], .5, v + (.08 if k % 2 == 0 else 0) - (.06 if (bar - a) % 2 else 0)) for k in range(6)]
    hands += [(G(ENDS), "D1", 7, .84), (G(ENDS), "D2", 7, .74), (G(ENDS + 1), "D1", 6, .5), (G(ENDS + 1), "D2", 6, .42)]
    lead += [(G(ENDS + 2, 2 * k), n, s, .4 - .02 * i) for i, (k, n, s) in enumerate(((0, "A4", .6), (2, "F#4", .4), (3, "D4", .4), (4, "E4", .4), (5, "F#4", 4)))]
    return S.keys(lead, hands)


def box():
    """What was said, said again, on the box she had it on."""
    again = tune(WHOLE, 0, 1) + tune([q for q in ALL if q[0] in (148, 152, 154, 156)], 0, 1)
    out = [(t, n, .5) for t, n, _ in again] + [(t, n, .42) for t, n, _ in tune([q for q in LOW if q[0] in (4, 6, 12, 14, 52)], 0, 1)]
    out += [(G(ENDS + 3, 2 * k), n, .4 - .02 * i) for i, (k, n) in enumerate(((0, "A4"), (2, "F#4"), (3, "D4"), (4, "E4"), (5, "F#4")))] + [(G(ENDS + 5), "F#4", .3)]
    vibes = [(G(b), n, .4) for b, n in ((20, "A5"), (28, "A5"), (74, "A5"), (88, "D6"), (112, "D6"), (120, "D6"), (144, "D6"), (148, "D6"), (160, "D6"), (ENDS, "A5"))]
    return S.struck(out, vibes)


def cellos():
    out, motor = S.blank(), S.blank()
    # In the yard it is theirs, with the violas to say it again.
    S.section(out, "cellos", tune(LOW, -12, 0, 1.05), loud([(4, .62), (10, .56), (12, .64), (18, .74), (20, .3), (51, .5), (54, .6)]), .2, attack=.07, overlap=.12, first=.06, last=.5)
    S.section(out, "violas", tune(LOW, 0, 1, 1.05), loud([(4, .34), (12, .38), (18, .46), (20, .2), (51, .34), (54, .34)]), -.35, attack=.09, overlap=.12, first=.1, last=.5)
    # Under the calls, and against the tune: its own way, a note to a chord.
    under = [(20, "D3"), (22, "C3"), (24, "Bb2"), (26, "C#3"), (28, "D3"), (30, "E3"), (32, "F3"), (34, "Eb3"), (36, "F3"), (38, "D3"), (40, "C3"), (42, "G3"), (44, "Bb3"), (46, "Bb3"), (48, "A3")]
    stair = [(74, "A2"), (76, "C3"), (78, "C3"), (80, "D3"), (82, "D3"), (84, "F3"), (86, "E3"), (88, "F#3")]
    light = [(112, "F#3"), (114, "E3"), (116, "D3"), (118, "B2"), (120, "A2"), (122, "B2"), (124, "Bb2"), (126, "C#3"), (128, "D3"), (130, "A2"), (132, "Bb2"), (134, "C3"), (136, "D3"), (138, "Eb3"), (140, "E3")]
    for notes, until in ((under, 50), (stair, 90), (light, 142)):
        ends = [q[0] for q in notes[1:]] + [until]
        S.section(out, "cellos", [(G(a), n, G(b) - G(a)) for (a, n), b in zip(notes, ends)], loud([(20, .4), (34, .56), (36, .46), (49, .76), (50, .5), (74, .42), (89, .66), (90, .4), (112, .4), (126, .54), (128, .56), (142, .76)]), .2, attack=.25, overlap=.3, first=.5, last=.4)
    S.section(out, "cellos", tune(ALL, -12, 0, 1.03), loud([(144, .66), (152, .76), (158, .8)]), .25, attack=.07, overlap=.12, first=.06, last=.4)
    # Short bows. The arm's figure, by threes; and from the stair on there is no rest in it.
    bows = []

    def go(a, b, pattern, v):
        for bar in range(a, b):
            q = chord(bar)
            at = [q[1], q[2], q[3], q[1] + 12]
            for k, (which, weight) in enumerate(pattern):
                if which is not None:
                    bows.append((G(bar, 12 * k / len(pattern)), at[which], .17 if len(pattern) == 6 else .1, float(np.interp(bar, *v)) + weight - (.09 if (bar - a) % 2 else 0)))
    six = [(0, .16), (1, -.12), (3, 0), (0, .1), (1, -.12), (3, .02)]
    steady = [(0, .14), (1, -.06), (3, 0), (1, .06), (3, -.05), (1, 0)]
    twelve = [(0, .14), (1, -.14), (3, -.08), (0, .06), (1, -.12), (3, -.06), (0, .1), (1, -.12), (3, -.06), (0, .04), (1, -.1), (3, 0)]
    go(4, 20, six, ([4, 20], [.46, .52]))
    go(52, 54, six, ([4, 20], [.46, .52]))
    go(20, 36, steady, ([20, 28, 36], [.34, .4, .5]))
    go(36, 50, steady, ([36, 50], [.5, .7]))
    go(58, 74, twelve, ([58, 74], [.4, .62]))
    go(106, 108, twelve, ([58, 74], [.4, .62]))
    go(74, 90, steady, ([74, 90], [.32, .5]))
    go(90, 104, twelve, ([90, 98, 104], [.52, .7, .74]))
    go(112, 128, steady, ([112, 128], [.34, .48]))
    go(160, 162, steady, ([112, 128], [.34, .48]))
    go(128, 142, six, ([128, 142], [.52, .64]))
    go(144, 158, twelve, ([144, 158], [.46, .66]))
    return {"cello_song": out, "motor": S.short(motor, [(t, n, s * .8, v) for t, n, s, v in bows]), "spic": fight.spiccato(S.blank(), [(t, n, v) for t, n, _, v in bows] + [(t, P.midi(n) + 12, v - .1) for t, n, _, v in bows if G(36) <= t < G(50) or G(90) <= t < G(104) or t >= G(144)])}


def bass():
    """The arm: two great steps to a bar, one string of basses digging in."""
    out = S.blank()
    s = P.Strings("basses", .12, 0, 71)
    for a, b, v in ((0, 50, .72), (52, 54, .72), (58, 104, .74), (106, 108, .74), (128, 142, .76), (144, 158, .72)):
        for bar in range(a, b):
            n, again = chord(bar)[0] + 12, (bar - a) % 2
            while n < 28:
                n += 12
            s.play(out, G(bar), n, .42, v - (.1 if again else 0), attack=.02, release=.22)
            s.play(out, G(bar, 6), n, .3, v - .12 - (.1 if again else 0), attack=.02, release=.2)
            if not again:
                s.play(out, G(bar, 10), n + (1 if n % 12 == 2 else 0), .16, v - .24, attack=.02, release=.12)
    return {"arm": out}


def violins():
    out, light = S.blank(), S.blank()
    # Long and thin over the first call, a step at a time.
    S.section(out, "violins", [(G(24), "D5", 2 * BAR), (G(26), "C#5", 2 * BAR), (G(28), "D5", 2 * BAR), (G(30), "E5", 2 * BAR), (G(32), "F5", 2 * BAR), (G(34), "Eb5", 2 * BAR)], loud([(24, .24), (30, .4), (34, .6), (36, .5)]), -.3, attack=.3, overlap=.35, first=1.2, last=.3)
    line, high = tune(OVER, 0, 0, 1.04), loud([(36, .56), (42, .68), (44, .66), (48, .84), (50, .7)])
    S.section(out, "violins", line, high, -.25, attack=.06, overlap=.12, first=.05, last=.3)
    S.section(out, "violas", tune(OVER, -12, 0, 1.04), high, .3, attack=.06, overlap=.12, first=.05, last=.3)
    S.section(out, "violins", tune(OVER, 0, 1, 1.04), [(t, v * .55) for t, v in high], .45, attack=.1, overlap=.12, first=.1, last=.3)
    # The stair: what he had hold of he has still.
    for steps, each, late, dyn in ((STAIR.round(DRAGGED), 2, 1.0, [(58, .42), (66, .6), (73, .86), (74, .4), (105, .4), (108, .5)]), (HURRIED, 1, .5, [(90, .62), (97, .92), (98, .9)])):
        for up, who, pan in ((0, "violins", -.25), (-12, "violas", .3)):
            line = []
            for bar, had, to in steps:
                line += [(G(bar), P.midi(had) + up, late * BAR), (G(bar + late), P.midi(to) + up, (each - late) * BAR)]
            runs = [[q for q in line if G(a) - .01 <= q[0] < G(b)] for a, b in ((58, 74), (90, 98), (106, 108))]
            for r in runs:
                if r:
                    S.section(out, who, r, loud(dyn), pan, attack=.14, overlap=.3, first=.3, last=.4)
    S.section(out, "violins", [(G(80), "Bb4", 2 * BAR), (G(82), "A4", 2 * BAR), (G(84), "Bb4", 2 * BAR), (G(86), "C#5", 2 * BAR), (G(88), "D5", 2 * BAR)], loud([(80, .26), (86, .5), (88, .74), (90, .66)]), -.3, attack=.3, overlap=.35, first=1.0, last=.3)
    S.section(out, "violins", [(G(98), "A5", 2 * BAR), (G(100), "G5", 2 * BAR), (G(102), "G5", 2 * BAR)], loud([(98, .9), (104, .84)]), -.25, attack=.06, overlap=.2, first=.04, last=.2)
    S.section(out, "violins", [(G(98), "D5", 2 * BAR), (G(100), "Eb5", 2 * BAR), (G(102), "E5", 2 * BAR)], loud([(98, .86), (104, .8)]), .3, attack=.06, overlap=.2, first=.04, last=.2)
    # On her light, and it is over everything: F sharp, until the arm has him back and it is drawn down off its place.
    S.section(light, "violins", [(G(108), "F#5", 16 * BAR)], loud([(108, .7), (111, .56), (120, .5), (124, .4)]), -.1, attack=.5, overlap=.4, first=.2, last=.6)
    S.section(light, "violins", [(G(124), "F5", 2 * BAR), (G(126), "E5", 2 * BAR)], loud([(124, .44), (128, .5)]), -.1, attack=.5, overlap=.4, first=.3, last=.4)
    S.section(light, "violins", [(G(148), "A5", 4 * BAR)], loud([(148, .6), (152, .4)]), .1, attack=.5, overlap=.4, first=.2, last=.8)
    S.section(light, "violins", [(G(160), "F#5", 2 * BAR + .4)], loud([(160, .56), (163, .5)]), -.1, attack=.5, overlap=.4, first=.2, last=.3)
    S.section(light, "violins", [(G(ENDS + 1), "F#5", 7 * BAR)], loud([(ENDS + 1, .3), (ENDS + 3, .44), (ENDS + 7, .2), (ENDS + 9, .04)]), -.1, attack=.5, overlap=.4, first=1.2, last=2.0)
    # With the arm: high, and by a half step.
    S.section(out, "violins", [(G(132), "D5", 2 * BAR), (G(134), "C5", 2 * BAR), (G(136), "Bb4", 2 * BAR), (G(138), "Bb4", 2 * BAR), (G(140), "A4", 2 * BAR)], loud([(132, .4), (138, .6), (142, .78)]), -.3, attack=.2, overlap=.3, first=.6, last=.3)
    line, high = tune(ALL, 0, 0, 1.04), loud([(144, .74), (148, .84), (152, .82), (156, .92), (158, .9)])
    S.section(out, "violins", line, high, -.25, attack=.06, overlap=.12, first=.05, last=.3)
    S.section(out, "violas", tune(ALL, -12, 0, 1.04), high, .3, attack=.06, overlap=.12, first=.05, last=.3)
    # In the air.
    for bar in HANGS:
        q = chord(bar)
        for who, notes, pan in (("violins", [q[3] + 12, q[4] + 12], -.2), ("violas", [q[3], q[4]], .25)):
            for n in notes:
                S.section(out, who, [(G(bar), n, BAR), (G(bar + 1), n, .8 * BAR)], loud([(bar, .84), (bar + .5, .7), (bar + 1, .9), (bar + 2, .5)]), pan, attack=.03, overlap=.05, first=.03, last=.3)
    return {"violins": out, "light": light}


def horns():
    parts = []
    for bar, chords in ((0, ["D2", "A2"]), (2, ["D2", "Eb3"]), (54, ["D2", "Eb3"]), (56, ["D2", "E3"]), (108, ["D2", "A2", "F#3"])):
        parts += [(G(bar), G(bar + 1), chords, .9, .5, .03, .2), (G(bar + 1), G(bar + 2), chords, .66, .4, .04, .3)]
    for bar in (36, 38, 40, 42, 44, 46, 48, 98, 100, 102, 128, 130, 132, 134, 136, 138, 140, 144, 146, 148, 150, 152, 154, 156):
        q = chord(bar)
        v = .5 if bar < 44 else .62 if bar < 50 else .8 if bar < 104 else .54 if bar < 142 else .72
        parts.append((G(bar), G(bar + 2), [q[1], q[2]], v, v - .1, .06, .2))
    for bar in HANGS:
        q = chord(bar)
        parts += [(G(bar), G(bar + 1), [q[1], q[2], q[3]], .9, .76, .03, .1), (G(bar + 1), G(bar + 1, 9), [q[1], q[2], q[3]], .94, .6, .03, .4)]
    parts += [(G(ENDS), G(ENDS + 2), ["D2", "A2"], .84, .3, .03, 1.6)]
    return {"horns": S.chorale(S.blank(), "horns", parts, -.12)}


# (when, his line, how hard, from how near). No two have one shape: calls.py says so.
CALLS = [
    (G(20, 4), [("F4", .5), ("C5", 2.0), ("Bb4", .75), ("A4", 1.5)], .82, "near"),
    (G(42, 2), [("A4", 1.9), ("G4", .6), ("D5", 2.4)], .74, "far"),
    (G(80, 2), [("G4", .65), ("A4", 1.7), ("Bb4", .6), ("D5", 2.6)], .84, "near"),
    (G(100, 4), [("F5", 1.5), ("Eb5", .6), ("D5", 2.1)], .86, "near"),
    (G(134, 2), [("D5", 1.75), ("G4", .7), ("Bb4", 2.2)], .84, "near"),
    (G(147, 9), [("D5", .5), ("E5", 1.7), ("C#5", .5), ("D5", .6), ("F#4", 1.9)], .88, "near"),
]


def singer():
    return S.man(CALLS)


def air():
    parts = [(G(0), G(4), ["D4", "A4"], .5, .05, .6), (G(4), G(20), ["D4", "A4"], .34, .8, .6), (G(20), G(28), ["D5", "F4"], .42, .8, .6), (G(28), G(36), ["D5", "A4"], .5, .6, .4), (G(36), G(50), ["D5", "F5"], .44, .4, .2),
             (G(52), G(54), ["D4", "A4"], .34, .3, .2), (G(54), G(58), ["Eb4", "A4"], .56, .04, .4), (G(58), G(74), ["D5", "A4"], .4, .6, .3), (G(74), G(90), ["D5", "A4"], .44, .6, .3), (G(90), G(104), ["D5", "A5"], .56, .3, .1),
             (G(106), G(108), ["D5", "A4"], .4, .3, .2), (G(108), G(124), ["F#5", "D5"], .5, .05, .4), (G(124), G(128), ["F5", "D5"], .44, .4, .4), (G(128), G(142), ["D5", "A4"], .44, .3, .2), (G(144), G(148), ["D5", "F5"], .5, .1, .2),
             (G(148), G(152), ["F#5", "A5"], .6, .1, .2), (G(152), G(158), ["D5", "G5"], .56, .1, .1), (G(160), G(162), ["F#5", "D5"], .5, .2, .2), (G(ENDS), G(ENDS + 7), ["D5", "A4"], .5, .04, 3.0)]
    for bar in HANGS:                                                          # nothing moves, and nothing gets quieter
        q = chord(bar)
        parts.append((G(bar) + .05, G(bar + 1), [q[3] + 12, q[4] + 12, q[2] + 12], .95, .04, .06))
    return S.clouds(parts)


def crowd():
    parts = [(G(44), G(46), ["Bb3", "D4", "G3"], "uh", .5, .5, .2), (G(46), G(48), ["G3", "Bb3", "Eb4"], "ah", .56, .2, .2), (G(48), G(50), ["A3", "C#4", "E4"], "ah", .66, .2, .05),
             (G(97), G(98), ["A3", "D4", "F4"], "ah", .66, .2, .1), (G(98), G(100), ["A3", "D4", "F4"], "ah", .8, .04, .1), (G(100), G(102), ["G3", "Bb3", "Eb4"], "ah", .8, .06, .1), (G(102), G(104), ["G3", "Bb3", "E4"], "ah", .8, .06, .05),
             (G(108), G(112), ["F#3", "A3", "D4"], "oo", .6, .1, 1.0), (G(120), G(124), ["F#3", "A3", "D4"], "oo", .42, .8, .6), (G(144), G(146), ["F3", "Bb3", "D4"], "ah", .6, .2, .1), (G(146), G(148), ["G3", "C4", "E4"], "ah", .66, .1, .1),
             (G(148), G(150), ["F#3", "A3", "D4"], "ah", .78, .05, .1), (G(150), G(152), ["F#3", "B3", "D4"], "ah", .7, .1, .1), (G(152), G(154), ["G3", "B3", "D4"], "ah", .7, .1, .1), (G(154), G(156), ["G3", "Bb3", "D4"], "ah", .7, .1, .1),
             (G(156), G(158), ["F#3", "A3", "D4"], "ah", .74, .1, .05)]
    for bar in HANGS:
        q = [n % 12 + 48 + (12 if n % 12 < 3 else 0) for n in chord(bar)[2:]]
        parts += [(G(bar), G(bar + 1), q, "ah", .92, .03, .05), (G(bar + 1), G(bar + 1, 9), q, "ah", .9, .03, .4)]
    return S.crowd(parts)


# ---- the drums: what is said, a step at a time. (step, who, how hard)

DRAGS = [(0, "deep", .92), (0, "doum", .8), (3, "ka", .3), (5, "ka", .3), (6, "low", .72), (6, "doum", .5), (8, "tek", .5), (10, "tek", .62), (11, "ka", .4)]
WALKS = [(0, "low", .6), (0, "doum", .6), (4, "tek", .42), (6, "ka", .3), (8, "tek", .5), (10, "doum", .42)]
RUNS = [(0, "deep", .9), (0, "doum", .84), (2, "ka", .36), (3, "ka", .4), (4, "tek", .6), (5, "ka", .34), (6, "low", .8), (6, "doum", .6), (8, "tek", .62), (9, "ka", .4), (10, "tek", .66), (11, "slap", .5)]
PULLS = [(0, "deep", 1.0), (0, "doum", .9), (2, "slap", .4), (3, "ka", .42), (4, "doum", .6), (5, "ka", .36), (6, "tek", .66), (7, "ka", .36), (8, "low", .8), (8, "doum", .6), (9, "slap", .5), (10, "tek", .66), (11, "tek", .5)]
ROCKS = [(0, "deep", .8), (0, "doum", .5), (3, "ka", .3), (4, "log", .5), (6, "low", .66), (8, "log", .56), (9, "ka", .3), (10, "tek", .4)]
FILLS = [(6, "slap", .5), (7, "slap", .5), (8, "doum", .66), (9, "slap", .6), (10, "doum", .74), (11, "tek", .76)]


def skins():
    out, under, rng = S.blank(), S.blank(), fight.Skins(17)

    def play(a, b, pattern, lift=0.0, grows=0.0):
        """Every other bar is played, and the one after is that bar again (fight.later), with only the ground of it under it."""
        for i, bar in enumerate(range(a, b)):
            v, again = lift + grows * i / max(1, b - a), i % 2 == 1
            for step, who, how in pattern:
                if not again or who in ("deep", "low"):
                    rng.play(under if again else out, G(bar, step), who, how + v - (.14 if again else 0))
    play(4, 20, DRAGS, -.04, .06)
    play(52, 54, DRAGS, -.04)
    play(20, 34, WALKS, -.02, .08)
    play(34, 36, RUNS, -.06)
    play(36, 50, RUNS, -.02, .1)
    play(58, 74, PULLS, -.06, .12)
    play(106, 108, PULLS, -.06)
    play(74, 88, WALKS, .02, .1)
    play(88, 90, RUNS, 0)
    play(90, 104, PULLS, .02, .08)
    play(112, 124, ROCKS, 0, .06)
    play(160, 162, ROCKS, 0)
    play(124, 128, WALKS, .06)
    play(128, 142, DRAGS, .02, .08)
    play(144, 158, RUNS, .02, .08)
    ghost = fight.later(out, BAR)
    for a, b, steps, v in ((4, 20, 6, .5), (52, 54, 6, .5), (36, 50, 12, .5), (58, 74, 12, .5), (106, 108, 12, .5), (90, 104, 12, .6), (112, 142, 6, .5), (160, 162, 6, .5), (144, 158, 12, .6)):
        for bar in range(a, b):
            for k in range(steps):
                rng.play(under, G(bar, k * 12 / steps), "shake", v + (.24 if k % (steps // 2) == 0 else .1 if k % (steps // 6 or 1) == 0 else 0) - .1 * ((bar - a) % 2))
    # What isn't said again: the blows, and what leads to the next of them.
    x = under
    for bar in HANGS:
        for b in (bar, bar + 1):
            for who, v in (("deep", 1.0), ("low", .9), ("doum", .9)):
                rng.play(x, G(b), who, v)
        for step, who, v in FILLS:
            rng.play(x, G(bar + 1, step), who, v)
    for bar in (19, 35, 73, 89, 127, 143, 57, 111, 3):
        for step, who, v in FILLS:
            rng.play(x, G(bar, step), who, v - .08)
    for bar in (0, 2, 54, 56, 108, ENDS):
        for b, k in ((bar, 0), (bar + 1, .2)):
            for who, v in (("deep", 1.0), ("low", .9), ("doum", .8)):
                rng.play(x, G(b), who, v - k)
    for step in range(24):                                                     # it grows
        rng.play(x, G(56, step), "low" if step % 3 == 0 else "doum" if step % 3 == 1 else "slap", .2 + .024 * step)
    return {"skins": out + ghost + x}


def iron():
    """What he has torn up: rails and lamp posts, a long way down in it. Struck, and struck again."""
    out, rng = S.blank(), fight.Skins(18)
    hits = [(0, 0, .8), (2, 0, .7), (54, 0, .9), (56, 0, .6), (108, 0, .5)] + [(b, 0, .4) for b in (4, 8, 12, 16, 36, 40, 44, 52, 58, 66, 74, 90, 98, 100, 102, 106, 128, 132, 136, 140, 144)] + [(b, 0, .85) for b in HANGS] + [(ENDS, 0, .7)]
    rails = [(b, 10, .5) for b in list(range(6, 20, 4)) + list(range(38, 50, 4)) + list(range(60, 74, 4)) + list(range(130, 142, 4))]
    for bar, step, v in hits:
        rng.play(out, G(bar, step), "iron", v)
        rng.play(out, G(bar + 1, step), "iron", v - .2, -1)
    for bar, step, v in rails:
        rng.play(out, G(bar, step), "rail", v)
        rng.play(out, G(bar + 1, step), "rail", v - .16, -1)
    return {"iron": out}


def drums():
    hits = []
    for a, b, v in ((0, 4, .9), (4, 20, .74), (20, 36, .6), (36, 50, .76), (52, 54, .74), (54, 58, .92), (58, 74, .76), (74, 90, .62), (90, 104, .82), (106, 108, .76), (108, 112, .8), (112, 128, .64), (128, 142, .76), (144, 158, .78), (160, 162, .64)):
        for bar in range(a, b):
            again = (bar - a) % 2
            hits.append((G(bar), v - (.16 if again else 0)))
            if v > .6 and not again and a not in (0, 54, 108):
                hits.append((G(bar, 6), v - .22))
    for bar in HANGS:
        hits += [(G(bar), .98), (G(bar + 1), .96)]
    hits += [(G(ENDS), .96), (G(ENDS + 1), .6)]
    return S.drums(hits, [(G(b), db) for b, db in ((36, -9), (51, -6), (58, -7), (90, -8), (98, -7), (105, -5), (108, -5), (144, -7), (148, -7), (159, -5))])


def hangs():
    """The blow itself, drawn back up to where it fell from: the same chord on the piano, backwards, so that it is loudest where it lands again."""
    out, p = S.blank(), P.Piano(seed=77)
    for bar in HANGS + [ENDS - 1]:
        x = np.zeros((int(3 * P.RATE), 2), np.float32)
        for n in chord(bar):
            p.play(x, 0, n, 2.6, .8)
        fight.drawn_in(out, x, G(bar + 1), BAR * .92)
    return {"hangs": out}


PLAYED = {"piano": piano, "singer": singer, "beds": S.beds, "violins": violins, "cellos": cellos, "bass": bass, "horns": horns, "box": box, "air": air, "crowd": crowd, "drums": drums, "skins": skins, "iron": iron, "hangs": hangs}
DESK = dict(scene.desk_with(without=("pluck", "voice_glide"), light=-30, motor=-27, piano_lead=-25.5, piano_hands=-25, bed=-26, basses=-29, sub=-29, cello_song=-24, violins=-23, horns=-25.5, air=-30, voices=-28.5, voice=-22, voice_far=-27, drums=-22, box=-31),
            arm=(-24.5, 30, (1400, -2), .06, .0, .9), skins=(-19.5, 40, (3500, 2), .09, .03, 1.15), iron=(-36, 160, (2600, -4), .5, .5, 1.3), hangs=(-30, 60, (2500, -2), .4, .2, 1.2), spic=(-25, 60, (3500, 2), .10, .02, 1.1))
DESK = {name: fight.nearer(bus) if name in ("motor", "drums", "piano_hands", "cello_song", "violins", "bed", "horns") else bus for name, bus in DESK.items()}
SCORE = desk.Score(S.name, LENGTH, PLAYED, DESK, S.silent, scene.GIVE_WAY, lufs=-18)
LEVEL = fight.straight([(0, .5), (6, .5), (20, 0), (36, -.5), (50, -1), (51.9, -1), (52, .5), (54, .5), (60, 0), (90, -.8), (105.9, -1), (106, 0), (107.9, 0), (108, 2), (114, 1.8), (127, 1), (128, 0), (144, -.8), (159.9, -1), (160, 1.8), (161.9, 1.8), (162, 1), (ENDS + 12, 1)], G)

if __name__ == "__main__":
    SCORE.main(scene.levelled(LEVEL))
