"""Two Hundred and Eleven: Ambrose Pell, the Director, is fought in Noonday's yard (turning/NoonFight; Volume Two, Chapter One, and again whenever he is). G, in the scale that has neither side (below).

    py -3 -I tools/music/two_hundred_and_eleven.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/two_hundred_and_eleven.wav and .mp3. A stretch for each part of the fight, which goes round until the next begins (fight.py), and how it ends; turning/DirectorScore says where
they are, so nothing here may move without that. It begins as he comes out of his own front door.

HE NEVER GOT TO NOON. Two hundred and eleven times he ran it, and he wrote No under each. So a bar has eleven steps in it, three and three and three and two: the hand of the clock comes round one step
short. A step is three ticks of the game. There is a bell for every chord, and the chords go by twelves: eleven strokes, and where the twelfth should be there is his No, the low drums and an E flat. He gets
the twelfth when he is down, and it is the first of all of them that is let ring (counting_for_years.py, in the hall behind him, is a clock that does strike twelve).

THE LIGHT IS AN E, and it is his No that takes it down to E flat, by half a step, every time.

HE FIGHTS WITH MIRRORS. The scale is G A B flat C D E F, which upside down is the same scale: what goes up from G by some steps, goes down from it by the same, and every chord has one that it is seen as
(G minor and C, F and D minor, B flat and A minor). So his tune is said, and then it is said in the mirror (`mirrored`), over the mirrored chords and from the other side of the room; and the short bows go up on
one side as they go down on the other. There are two mirrors in the first part, one says and one answers. In the second there are three, and it is said over itself. In the last there are four, a chord is one bar and
no longer two, and it has to go somewhere: it goes up, from G to A to B flat, and falls back.

When he is down it is said once more, slowly, with a B natural and with twelve steps to the bar.

The man calls six times, twice to a part, and no two of them are the same (CALLS).
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import fight  # noqa: E402
import scene  # noqa: E402
from scene import P, desk, np  # noqa: E402

G = fight.Grid(1.65, 11)
GLASS, NOON, WICK = fight.Stretch(0, 4, 48), fight.Stretch(54, 2, 48), fight.Stretch(106, 2, 36)
PARTS = [GLASS, NOON, WICK]
ENDS = WICK.ends                                                               # he is down, and it is noon
BAR, STEP = G.bar, G.step
FALLS = G(ENDS) + 2.8                                                          # the light comes down on him (NoonGeometry.DEATH - 34)
LENGTH = G(ENDS) + 17
AXIS, SCALE = 67, [0, 2, 3, 5, 7, 9, 10]

# The twelves: (the bar it begins in, half steps up, bars to a chord).
TWELVES = [(4, 0, 2), (28, 0, 2), (56, 0, 2), (80, 5, 2), (108, 0, 1), (120, 2, 1), (132, 3, 1)]


def part_of(bar):
    return next(p for p in reversed(PARTS) if p.begins <= bar)


# ---- what they stand on

GM, F, BB, C, DM, AM, NO = (("G1", ["G2", "D3"], ["Bb3", "D4"]), ("F1", ["F2", "C3"], ["A3", "C4"]), ("Bb1", ["Bb2", "F3"], ["Bb3", "D4"]), ("C2", ["C3", "G3"], ["C4", "E4"]), ("D1", ["D2", "A2"], ["A3", "F4"]),
                            ("A1", ["A2", "E3"], ["A3", "C4"]), ("Eb1", ["Eb2", "Bb2"], ["G3", "Bb3"]))
OPEN, FLASH, LAST, DOM, DAY = ("G1", ["G2", "D3"], [None, "D4"]), ("G1", ["G2", "E3"], ["C4", "E4"]), ("G1", ["G2", "Eb3"], ["Bb3", "Eb4"]), ("D1", ["D2", "A2"], ["F#3", "C4"]), ("G1", ["G2", "D3"], ["B3", "D4"])
SAID, SEEN, ASKED = [GM, F, BB, C], [C, DM, AM, GM], [GM, DM, C, NO]


def up_by(q, up):
    def at(n):
        return None if n is None else P.midi(n) + up
    return at(q[0]), [at(n) for n in q[1]], [at(n) for n in q[2]]


BARS = [(0,) + OPEN, (2,) + GM, (54,) + FLASH, (55,) + NO, (106,) + LAST, (107,) + DOM, (ENDS,) + OPEN]
for _b, _up, _each in TWELVES:
    BARS += part_of(_b).round([(_b + _each * i,) + up_by(q, _up) for i, q in enumerate(SAID + SEEN + ASKED)])
BARS.sort(key=lambda q: q[0])
CHORDS = [(G(q[0]),) + tuple(q[1:]) for q in BARS] + [(FALLS,) + FLASH, (FALLS + 4.6,) + DAY]
SWELL = [(0, .8), (1, .5), (4, .44), (20, .5), (26, .62), (27.9, .5), (28, .46), (36, .54), (44, .66), (50, .84), (52, .5), (53.9, .46), (54, .95), (56, .62), (72, .66), (78, .84), (80, .6), (88, .66), (96, .74), (102, .92), (104, .64),
         (105.9, .62), (106, .95), (108, .7), (119, .82), (120, .74), (131, .88), (132, .8), (143, .98), (144, .72), (ENDS - .1, .7), (ENDS, .9), (ENDS + 1.6, .34), (ENDS + 2.4, .46), (ENDS + 5, .4), (ENDS + 8, .2), (ENDS + 9.8, 0)]

S = scene.Scene("two_hundred_and_eleven", LENGTH, CHORDS, fight.straight(SWELL, G), 353)
harmony = S.harmony


def chord(bar, step=0.0):
    return S.chord(G(bar, step))


def loud(points):
    return fight.straight(points, G)


# ---- his tune: (bar, step, note, steps)

def said(bar, notes, lengths):
    out, at = [], 0
    for n, s in zip(notes.split(), lengths):
        out.append((bar + at // 11, at % 11, P.midi(n), s))
        at += s
    return out


def mirrored(notes, bars):
    """The same thing upside down, so many bars later."""
    out = []
    for bar, step, n, s in notes:
        octave, half = divmod(n - AXIS, 12)
        k = -(7 * octave + SCALE.index(half))
        out.append((bar + bars, step, AXIS + 12 * (k // 7) + SCALE[k % 7], s))
    return out


SLOW = said(0, "D5 E5 F5 D5 Bb4 C5 Bb4 A4 Bb4 C5 D5 F5 D5 E5 C5", [6, 3, 2, 6, 5, 9, 2, 11, 6, 3, 2, 6, 5, 11, 11])
ASKS = said(16, "D5 E5 F5 G5 A5 F5 D5 G5 E5 E5 Eb5", [6, 3, 2, 11, 6, 5, 11, 6, 5, 11, 16])
QUICK = said(0, "D5 E5 D5 Bb4 C5 A4 Bb4 C5 D5 F5 E5", [3, 3, 3, 2, 6, 5, 3, 3, 3, 2, 11])
BEGS = said(8, "D5 E5 F5 A5 F5 G5 E5 Eb5", [3, 3, 5, 6, 5, 6, 5, 11])


def phrase(twelve, which):
    """Of one of the twelves: what is said (0), what is seen in the mirror (1), what is asked (2)."""
    b, up, each = twelve
    notes = (SLOW, mirrored(SLOW, 8), ASKS)[which] if each == 2 else (QUICK, mirrored(QUICK, 4), BEGS)[which]
    return [(b + q[0], q[1], q[2] + up, q[3]) for q in notes]


def tune(notes, up=0, ring=1.0):
    return [(G(bar, step), n + up, STEP * s * ring) for bar, step, n, s in notes]


def again(notes, bar):
    return part_of(bar).round(notes)


ONE, TWO, THREE, FOUR = TWELVES[:4]
LAST3 = TWELVES[4:]
# Who says what: the piano and the low strings first, the violins once he has called for noon.
LOW = again(phrase(ONE, 0), 4) + phrase(ONE, 2) + phrase(TWO, 2)
GLASSY = phrase(ONE, 1) + phrase(TWO, 1)
HIGH = again(phrase(THREE, 0), 56) + phrase(THREE, 2) + phrase(FOUR, 1) + phrase(FOUR, 2)
UNDER = phrase(THREE, 1) + phrase(FOUR, 0)
FAST = again(sum([phrase(q, k) for q in LAST3 for k in range(3)], []), 108)
# When it is noon: (seconds after the light comes down, note, seconds). Twelve to a bar.
NOW = [(1.4, "D5", 1.2), (2.6, "E5", 1.2), (3.8, "D5", 1.2), (5.0, "B4", 1.6), (6.9, "G4", 4.5)]


def melody():
    return tune(LOW, -12) + tune(GLASSY) + tune(HIGH) + tune(UNDER, -12) + tune(FAST) + [(FALLS + t, P.midi(n), s) for t, n, s in NOW]


# ---- the clock

def strokes():
    """(bar, which of the twelve) for every chord of every twelve, and the two before the first of them."""
    out = [(0, 0), (2, 1)]
    for b, _, each in TWELVES:
        out += part_of(b).round([(b + each * i, i) for i in range(12)])
    return sorted(out)


def refused():
    return [bar for bar, k in strokes() if k == 11]


def clock():
    out, who = S.blank(), P.Struck("bells", .3, 3530)
    for bar, k in strokes():
        if k < 11:
            who.play(out, G(bar), "G3", .46 + .02 * k + (.06 if bar >= 54 else 0), 5 if bar < 108 else 2.6, .1, 1500 + 110 * k, detune=-15)
    for n, v in (("G3", 1.0), ("D4", .7)):
        who.play(out, G(ENDS), n, v, 9, 0, 3200, detune=-15)
    who.play(out, FALLS + 6.9, "G3", .4, 7, .1, 1500, detune=-15)
    return {"clock": out}


def tick():
    """The hand itself: from side to side, and one step short."""
    out, rng = S.blank(), fight.Skins(31)
    for bar in range(ENDS):
        near = .5 if bar < 4 or 27 <= bar < 28 else .34
        for k, step in enumerate((0, 3, 6, 9)):
            x = S.blank()[:int(1.0 * P.RATE)]
            rng.play(x, .01, "tap", near + (.12 if k == 0 else .04 if k == 2 else -.04))
            P.put(out, G(bar, step) - .01, x, (.5, -.5)[k % 2])
    return {"tick": out}


# ---- who plays

def piano():
    lead, hands = [], []
    lead += [(t, n - 12, s + .4, .52) for t, n, s in tune(LOW)]
    lead += [(t, n, s + .4, .44) for t, n, s in tune(phrase(TWO, 1))] + [(t, n + 12, s + .3, .4) for t, n, s in tune(phrase(TWO, 1))]
    lead += [(t, n, s + .4, .46) for t, n, s in tune(phrase(TWO, 2))]
    lead += [(t, n - 12, s + .4, .56) for t, n, s in tune(HIGH)] + [(t, n - 12, s + .3, .56) for t, n, s in tune(FAST)]
    lead += [(FALLS + t, n, s + .8, .46 - .02 * i) for i, (t, n, s) in enumerate(NOW)] + [(FALLS + 6.9, "D4", 5, .34), (FALLS + 6.9, "B4", 5, .3)]
    # At the bottom of it: the long steps, three and three and three and two.
    for bar in list(range(1, 54)) + list(range(56, 106)) + list(range(108, ENDS)):
        q = chord(bar)
        v = .5 if bar < 28 else .54 if bar < 54 else .64 if bar < 106 else .7
        hands += [(G(bar), q[0], 1.6, v), (G(bar), q[0] + 12, 1.6, v - .06), (G(bar, 6), q[0] + 12, .7, v - .16), (G(bar, 9), q[2] if len(q) > 3 else q[1], .4, v - .16)]
    # Broken, and it goes up on the way there and down in the mirror.
    for b, up, each in TWELVES:
        for i in range(12):
            for bar in range(b + each * i, b + each * (i + 1)):
                if i == 11 or b == 4 and i < 8:
                    continue
                q = chord(bar)
                ladder = [q[2], q[3], q[4], q[2] + 12, q[3] + 12]
                order = [0, 1, 2, 3] if i < 4 else [3, 2, 1, 0] if i < 8 else [1, 2, 3, 4]
                for k, step in enumerate((0, 3, 6, 9)):
                    hands.append((G(bar, step), ladder[order[k]], .6, (.34 if b < 54 else .42) + (.06 if k == 0 else 0)))
    for bar, v in ((0, .86), (54, .96), (106, .98), (ENDS, .96)):
        q = chord(bar)
        hands += [(G(bar), q[0], 5, v), (G(bar), q[0] + 12, 5, v - .04)] + [(G(bar), n, 3, v - .24) for n in q[2:]]
    for bar in refused():
        q = chord(bar)
        hands += [(G(bar), q[0], 2.6, .9), (G(bar), q[0] + 12, 2.6, .86), (G(bar), q[1], 2, .7)]
    return S.keys(lead, hands)


def box():
    ring = [(t, n, .42) for t, n, _ in tune(GLASSY)] + [(t, n, .36) for t, n, _ in tune(phrase(FOUR, 1), -12)]
    ring += [(FALLS + t, n, .3) for t, n, _ in NOW]
    vibes = [(G(bar), "E5", .42) for bar in (10, 12, 24, 34, 36, 48, 62, 64, 76)] + [(FALLS, "E6", .46), (FALLS, "C6", .4), (FALLS + 6.9, "B5", .3)]
    return S.struck(ring, vibes)


def glass():
    """The light: it is there while the chord has its E, and he takes it down by half a step. In the last part it is always there, and only comes to its E to be refused."""
    out, light = S.blank(), S.blank()
    spans = []                                                                 # (from, to, note, refused)
    for b, up, each in TWELVES:
        e = P.midi("E5") + up
        if each == 2:
            spans += [(b + 6, b + 10, e, False), (b + 20, b + 22, e, True)]
        else:
            spans += [(b, b + 10, e + 3, False), (b + 10, b + 11, e, True)]
    spans += [(144, 146, P.midi("G5"), False), (54, 55, P.midi("E5"), True)]
    for bus, who, up, level in ((out, "glass", 0, .6), (light, "violins", 0, .5)):
        for a, b, n, no in spans:
            x = S.blank()
            quick = a >= 106
            much = level + (.1 if a >= 54 else 0)
            until = G(b) + (1.3 if no else 0)
            dyn = [(G(a), much * (.5 if quick else .3)), (G(a) + (until - G(a)) * .5, much * (.7 if quick else 1)), (G(b), much), (until, much * .4)]
            S.section(x, who, [(G(a), n + up, until - G(a))], dyn, 0, attack=.1 if a == 54 or no and quick else .6, first=.1 if a == 54 or no and quick else .5, last=.5)
            bus += scene.bend(x, [(0, 0), (G(b) - .02, 0), (G(b) + .26, -1), (LENGTH, -1)]) if no else x
        S.section(bus, who, [(FALLS, P.midi("E5") + up, 4.6)], [(FALLS, .3), (FALLS + 1.6, .6), (FALLS + 4.6, .4)], 0, attack=.5, first=.8, last=1.4)
        S.section(bus, who, [(FALLS + 4.6, P.midi("D5") + up, 6)], [(FALLS + 4.6, .4), (FALLS + 7, .34), (FALLS + 10.6, .04)], 0, attack=.6, first=.8, last=2.4)
    return {"glass": out, "light": light}


def cellos():
    out = S.blank()
    S.section(out, "cellos", tune(LOW, -12, 1.03), loud([(4, .46), (12, .5), (20, .56), (28, .66), (44, .62), (52, .84), (53, .5)]), .2, attack=.08, overlap=.13, first=.1, last=.5)
    # In the mirror, and from the other side.
    S.section(out, "violas", tune(GLASSY, 0, 1.03), loud([(12, .6), (20, .7), (36, .62), (44, .74)]), -.4, attack=.1, overlap=.13, first=.15, last=.5)
    # Under his calls: a note to a chord, the other way.
    for a, notes, v in ((28, ["D3", "C3", "D3", "E3"], (.46, .56)), (88, ["A3", "Bb3", "A3", "G3"], (.6, .7))):
        S.section(out, "cellos", [(G(a + 2 * i), n, 2 * BAR) for i, n in enumerate(notes)], loud([(a, v[0]), (a + 8, v[1])]), .2, attack=.2, overlap=.3, first=.4, last=.4)
    for who, pan in (("cellos", .3), ("violas", -.35)):
        S.section(out, who, tune(phrase(THREE, 1), 0 if who == "violas" else -12, 1.03), loud([(64, .7), (72, .8)]), pan, attack=.07, overlap=.13, first=.06, last=.4)
        S.section(out, who, tune(phrase(FOUR, 0), -12, 1.03), loud([(80, .66), (88, .74)]), pan, attack=.07, overlap=.13, first=.06, last=.4)
    # Against the violins, the other way; and in the last part all the time.
    counter = said(56, "G3 Bb3 A3 C4 D4 Bb3 C4 E4", [11, 11, 11, 11, 11, 11, 11, 11]) + said(72, "Bb3 G3 F3 A3 E3 G3 G3", [11, 11, 11, 11, 11, 11, 16])
    counter += [(q[0] + 24, q[1], q[2] + 5, q[3]) for q in said(72, "Bb3 G3 F3 A3 E3 G3 G3", [11, 11, 11, 11, 11, 11, 16])]
    S.section(out, "cellos", tune(NOON.round(counter), 0, 1.03), loud([(56, .56), (64, .66), (72, .62), (80, .8), (96, .66), (104, .86)]), .3, attack=.1, overlap=.16, first=.1, last=.4)
    fast = []
    for b, up, _ in LAST3:
        fast += [(q[0], q[1], q[2] + up, q[3]) for q in said(b, "G3 Bb3 A3 C4 D4 Bb3 C4 G3 E4 C4 D4 F3 E3 A3 Bb3 D4 Bb3 G3 F3 A3 C4 E3 G3", [6, 5, 6, 5, 6, 5, 6, 5, 6, 5, 6, 5, 6, 5, 6, 5, 6, 5, 6, 5, 6, 5, 11])]
    S.section(out, "cellos", tune(WICK.round(fast), 0, 1.03), loud([(108, .66), (120, .76), (143, .94), (144, .7), (146, .7)]), .3, attack=.07, overlap=.13, first=.06, last=.3)
    return {"cello_song": out}


def spic():
    """Bows that bounce. In the first part one side says it and the other shows it; then both at once, one going up as the other goes down."""
    out = S.blank()
    climbs = [0, 1, 2, 1, 2, 3, 2, 3, 4, 3, 2]
    falls = [4 - k for k in climbs]
    weights = [.18, -.06, -.04, .1, -.08, -.04, .14, -.08, -.04, .08, -.02]

    def go(bar, order, side, up, v, every=1):
        q = chord(bar)
        ladder = [q[1], q[2], q[3], q[4], q[2] + 12] if len(q) > 4 else [q[1], q[2], q[3], q[1] + 12, q[2] + 12]
        fight.spiccato(out, [(G(bar, k), ladder[order[k]] + up, v + weights[k]) for k in range(0, 11, every)], pan=side, seed=2000 + 40 * bar + 7 * (up > 0) + (side > 0))
    for b, _, each in TWELVES:
        for i in range(12):
            for bar in range(b + each * i, b + each * (i + 1)):
                quiet = i == 11 and each == 2 and bar % 2 == 1                 # he has said No
                v = {4: .36, 28: .42, 56: .56, 80: .6, 108: .6, 120: .64, 132: .7}[b] + .012 * i - (.12 if quiet else 0)
                if b < 54:
                    if i < 4 or i >= 8:
                        go(bar, climbs, .35, 0, v)
                    if 4 <= i:
                        go(bar, falls, -.35, 12 if i < 8 else 0, v)
                else:
                    go(bar, climbs, .4, 0, v)
                    go(bar, falls, -.4, 12, v - .04)
                    if b >= 108 or i >= 8:
                        go(bar, climbs, .15, 12, v - .1)
    for bar in (2, 3, 52, 53, 104, 105, 144, 145):
        first = bar < 54
        v = {2: .3, 3: .4, 52: .36, 53: .36, 104: .56, 105: .56, 144: .6, 145: .61}[bar]
        go(bar, climbs, .35 if first else .4, 0, v)
        if not first:
            go(bar, falls, -.4, 12, v - .04)
            if bar >= 144:
                go(bar, climbs, .15, 12, v - .1)
    for bar in (55, 107):                                                      # on the way in, all on one note
        q = chord(bar)
        fight.spiccato(out, [(G(bar, k / 2), q[1] + (12 if k % 6 == 0 else 0), .3 + .024 * k) for k in range(22)], pan=.2, seed=2900 + bar)
    return {"spic": out}


def bass():
    out, s = S.blank(), P.Strings("basses", .12, 0, 71)
    for a, b, v in ((4, 54, .6), (56, 106, .74), (108, ENDS, .78)):
        for bar in range(a, b):
            n = chord(bar)[0] + 12
            while n < 28:
                n += 12
            for step, seconds, less in ((0, .38, 0), (3, .2, .2), (6, .36, .08), (9, .24, .1)) if a > 4 or bar % 2 else ((0, .5, 0), (6, .36, .1), (9, .2, .16)):
                s.play(out, G(bar, step), n, seconds, v - less, attack=.02, release=.2)
    return {"arm": out}


def violins():
    out = S.blank()
    # Long and thin over his second call, then what is asked, with everybody.
    S.section(out, "violins", [(G(28), "D5", 2 * BAR), (G(30), "C5", 2 * BAR), (G(32), "D5", 2 * BAR), (G(34), "E5", 2 * BAR)], loud([(28, .2), (32, .34), (36, .3)]), -.3, attack=.3, overlap=.35, first=1.2, last=.6)
    for up, who, pan, v in ((0, "violins", -.25, 0), (-12, "violas", .3, -.04)):
        S.section(out, who, tune(phrase(TWO, 2), up, 1.03), loud([(44, .6 + v), (50, .84 + v), (52, .7)]), pan, attack=.07, overlap=.13, first=.06, last=.4)
        S.section(out, who, tune(again(phrase(THREE, 0), 56), up, 1.03), loud([(56, .7 + v), (62, .8 + v), (64, .66), (104, .72 + v), (106, .74 + v)]), pan, attack=.06, overlap=.13, first=.05, last=.3)
        S.section(out, who, tune(phrase(THREE, 2), up, 1.03), loud([(72, .76 + v), (78, .9 + v), (80, .7)]), pan, attack=.06, overlap=.13, first=.05, last=.3)
        S.section(out, who, tune(phrase(FOUR, 1), up, 1.03), loud([(88, .66 + v), (96, .78 + v)]), pan, attack=.06, overlap=.13, first=.05, last=.3)
        S.section(out, who, tune(phrase(FOUR, 2), up, 1.03), loud([(96, .8 + v), (102, .96 + v), (104, .7)]), pan, attack=.06, overlap=.13, first=.05, last=.3)
        S.section(out, who, tune(FAST, up, 1.03), loud([(108, .74 + v), (119, .86 + v), (120, .8 + v), (131, .9 + v), (132, .84 + v), (143, .98 + v), (144, .74 + v), (146, .74 + v)]), pan, attack=.05, overlap=.12, first=.04, last=.25)
    # Over the mirror in the second part: the third of the three.
    S.section(out, "violins", [(G(64), "G5", 2 * BAR), (G(66), "A5", 4 * BAR), (G(70), "G5", 2 * BAR)], loud([(64, .46), (72, .6)]), -.25, attack=.25, overlap=.3, first=.4, last=.4)
    S.section(out, "violins", [(G(80), "G5", 2 * BAR), (G(82), "F5", 2 * BAR), (G(84), "G5", 2 * BAR), (G(86), "A5", 2 * BAR)], loud([(80, .44), (88, .62)]), -.25, attack=.25, overlap=.3, first=.4, last=.4)
    return {"violins": out}


def horns():
    parts = [(G(0), G(2), ["G2", "D3"], .84, .3, .03, .8), (G(54), G(55), ["G2", "C3", "E3"], .94, .8, .03, .06), (G(55), G(56), ["Eb2", "Bb2", "G3"], .84, .94, .05, .1), (G(106), G(107), ["G2", "Eb3"], .96, .8, .03, .06),
             (G(107), G(108), ["D2", "A2", "F#3"], .8, .96, .05, .1), (G(ENDS), FALLS - .3, ["G2", "D3"], .9, .24, .03, 1.2)]
    for bar in refused():
        q = chord(bar)
        each = 1 if bar >= 108 else 2
        parts.append((G(bar), G(bar + each) - (.5 if each == 2 else 0), [q[1], q[2], q[3]], .9 if bar > 30 else .8, .5, .03, .3))
    for b, _, each in TWELVES[1:]:
        for i in range(8 if b == 28 else 0, 11):
            for bar in WICK.round([(b + each * i,)]) if b >= 108 else NOON.round([(b + each * i,)]) if b >= 54 else [(b + each * i,)]:
                q = chord(bar[0])
                v = {28: .56, 56: .6, 80: .64, 108: .66, 120: .7, 132: .76}[b] + .01 * i
                parts.append((G(bar[0]), G(bar[0] + each), [q[1], q[2]], v, v - .1, .05, .15))
    return {"horns": S.chorale(S.blank(), "horns", parts, -.12)}


# (when, his line, how hard, from how near). No two have one shape: calls.py says so.
CALLS = [
    (G(25, 3), [("E5", 1.45), ("Eb5", 2.75), ("D5", 1.9)], .76, "far"),
    (G(30, 8), [("F4", .5), ("C5", 2.1), ("D5", .6), ("Bb4", 1.9)], .82, "near"),
    (G(65, 9), [("E5", 1.95), ("D5", .7), ("A4", 2.1)], .84, "near"),
    (G(82, 4), [("C5", 2.0), ("D5", .7), ("G4", 1.9)], .84, "near"),
    (G(124, 5), [("A4", .5), ("E5", 2.5), ("D5", .9), ("C5", 1.8)], .88, "near"),
    (G(136, 8), [("Db5", 1.7), ("C5", .6), ("Eb5", 1.6), ("Bb4", 2.1)], .88, "near"),
]


def singer():
    return S.man(CALLS)


def air():
    parts = [(G(0), G(4), ["D4", "G4"], .46, .05, .8), (G(4), G(12), ["D4", "G4"], .32, .8, .8), (G(12), G(20), ["E4", "G4"], .34, .8, .8), (G(20), G(28), ["D4", "G4"], .36, .8, .4), (G(28), G(36), ["D5", "G4"], .44, .8, .6),
             (G(36), G(44), ["E5", "G4"], .42, .8, .6), (G(44), G(52), ["D5", "G4"], .44, .6, .3), (G(52), G(54), ["D4", "G4"], .32, .4, .3), (G(54), G(55), ["E5", "C5"], .6, .04, .1), (G(55), G(56), ["Eb5", "Bb4"], .56, .06, .1)]
    for b, up, each in TWELVES[2:]:
        for a, k, notes, v in ((0, 4, ["D5", "G4"], .44), (4, 8, ["C5", "G4"], .44), (8, 11, ["D5", "A4"], .5), (11, 12, ["Eb5", "G4"], .56)):
            parts.append((G(b + each * a), G(b + each * k), [P.midi(n) + up for n in notes], v + (.04 if b > 100 else 0), .3, .25))
    parts += [(G(104), G(106), ["D5", "G4"], .44, .3, .1), (G(106), G(107), ["Eb5", "Bb4"], .6, .04, .1), (G(107), G(108), ["D5", "F#4"], .56, .1, .1), (G(144), G(146), ["D5", "G4"], .48, .3, .1),
              (G(ENDS), FALLS, ["D5", "G4"], .5, .04, .6), (FALLS, FALLS + 4.6, ["E5", "C5"], .5, .5, 1.0), (FALLS + 4.6, FALLS + 10, ["D5", "B4"], .4, .8, 3.0)]
    return S.clouds(parts)


def crowd():
    parts = [(G(48), G(50), ["G3", "C4", "E4"], "oo", .54, .4, .1), (G(54), G(55), ["G3", "C4", "E4"], "ah", .9, .03, .05), (G(55), G(56), ["G3", "Bb3", "Eb4"], "ah", .86, .04, .1), (G(106), G(107), ["G3", "Bb3", "Eb4"], "ah", .94, .03, .05),
             (G(107), G(108), ["F#3", "A3", "D4"], "ah", .9, .05, .1), (FALLS, FALLS + 4.6, ["G3", "C4", "E4"], "oo", .5, 1.0, .8), (FALLS + 4.6, FALLS + 9.4, ["G3", "B3", "D4"], "oo", .4, .8, 2.6)]

    def sat(notes):
        return [n % 12 + 48 + (12 if n % 12 < 4 else 0) for n in notes]
    for b, _, each in TWELVES:
        for i in range(12):
            a, k = b + each * i, b + each * (i + 1)
            if i == 11:                                                        # No.
                parts.append((G(a), G(k) - (.9 if each == 2 else 0), sat(chord(a)[2:]), "ah", .56 if b == 4 else .72 if b == 28 else .84, .03, .4))
            elif b == 80 and i >= 8 or b == 56 and i >= 9 or b >= 108 and (i >= 8 or b > 108 and i < 4):
                parts.append((G(a), G(k), sat(chord(a)[2:]), "ah", .6 + .02 * i, .12, .1))
            elif b >= 108:
                parts.append((G(a), G(k), sat(chord(a)[2:]), "uh", .56, .12, .1))
    return S.crowd(parts)


# ---- hands on drums. (step, who, how hard), by three and three and three and two
MEASURES = [(0, "deep", .86), (0, "doum", .66), (2, "ka", .28), (3, "tek", .42), (5, "ka", .32), (6, "low", .7), (6, "doum", .46), (8, "ka", .34), (9, "doum", .54), (10, "ka", .36)]
COUNTS = [(0, "deep", .84), (0, "low", .6), (3, "tek", .3), (6, "low", .6), (9, "ka", .34)]
CALLS_OUT = [(0, "deep", .96), (0, "doum", .84), (2, "ka", .38), (3, "tek", .6), (3, "low", .5), (4, "ka", .34), (5, "slap", .38), (6, "low", .84), (6, "doum", .62), (8, "ka", .42), (9, "tek", .66), (9, "low", .62), (10, "slap", .5)]
BURNS = [(0, "deep", 1.0), (0, "doum", .9), (1, "ka", .34), (2, "slap", .44), (3, "doum", .66), (3, "tek", .5), (4, "ka", .38), (5, "ka", .44), (6, "low", .88), (6, "tek", .6), (7, "slap", .44), (8, "doum", .6), (9, "low", .82), (9, "tek", .68), (10, "slap", .62)]


def skins():
    out, rng = S.blank(), fight.Skins(37)

    def play(bar, pattern, lift=0.0, side=1):
        for step, who, how in pattern:
            rng.play(out, G(bar, step), who, how + lift, side)
    for b, _, each in TWELVES:
        pattern, less = {4: (MEASURES, -.06), 28: (MEASURES, 0), 56: (CALLS_OUT, -.02), 80: (CALLS_OUT, .02), 108: (BURNS, -.04), 120: (BURNS, 0), 132: (BURNS, .03)}[b]
        for i in range(12):
            for bar in range(b + each * i, b + each * (i + 1)):
                side = -1 if 4 <= i < 8 else 1                                 # in the mirror the hands change places
                if i == 11:                                                    # No: the blow, and what leads back
                    for who, v in (("deep", 1.0), ("low", .94), ("doum", .9), ("rail", .6)):
                        if bar == b + each * i:
                            rng.play(out, G(bar), who, v - (.1 if b == 4 else 0), side)
                    if bar == b + 12 * each - 1:
                        for step, who, v in ((3, "low", .5), (5, "doum", .5), (6, "low", .66), (7, "slap", .5), (8, "doum", .66), (9, "low", .74), (10, "slap", .66), (10.5, "doum", .6)):
                            rng.play(out, G(bar, step), who, v + less - (.06 if b == 4 else 0), side)
                    if each == 2 and bar == b + 22:
                        play(bar, [q for q in COUNTS if q[0]], less)
                elif b == 28 and i < 4:
                    play(bar, COUNTS, .0, side)
                else:
                    play(bar, pattern, less + .004 * i, side)
    for bar in (52, 53):
        play(bar, MEASURES, -.06)
    for bar in (104, 105):
        play(bar, CALLS_OUT, -.02)
    for bar in (144, 145):
        play(bar, BURNS, -.04)
    play(2, COUNTS, -.06)
    for step, who, v in ((3, "low", .4), (6, "low", .5), (8, "doum", .5), (9, "low", .6), (10, "slap", .5)):
        rng.play(out, G(3, step), who, v)
    for bar, v in ((0, .96), (54, 1.0), (55, .9), (106, 1.0), (107, .9), (ENDS, 1.0)):
        for who, less in (("deep", 0), ("low", .06), ("doum", .06), ("iron", .3)):
            rng.play(out, G(bar), who, v - less)
    for bar in (55, 107):
        for k in range(1, 22):
            rng.play(out, G(bar, k / 2), ("low", "slap", "doum")[k % 3], .26 + .026 * k)
    for a, b, v in ((28, 54, .4), (56, 106, .48), (108, ENDS, .52)):
        for bar in range(a, b):
            for k in range(11):
                rng.play(out, G(bar, k), "shake", v + (.22 if k in (0, 3, 6, 9) else 0))
    return {"skins": out}


def drums():
    hits = [(G(0), .94), (G(1), .64), (G(2), .74), (G(2, 6), .52), (G(3), .82), (G(3, 6), .6), (G(3, 9), .62), (G(54), .98), (G(55), .9), (G(106), .98), (G(107), .92), (G(ENDS), .98), (FALLS, .4)]
    for b, _, each in TWELVES:
        v = {4: .64, 28: .68, 56: .8, 80: .82, 108: .84, 120: .86, 132: .88}[b]
        for bar in range(b, b + 12 * each):
            no = bar >= b + 11 * each
            if no and bar == b + 11 * each:
                hits.append((G(bar), .96))
            elif not no:
                hits += [(G(bar), v), (G(bar, 6), v - .2)] + ([(G(bar, 9), v - .24)] if b >= 54 else [])
    for a, v, third in ((52, .64, 0), (104, .8, 1), (144, .84, 1)):
        for bar in (a, a + 1):
            hits += [(G(bar), v), (G(bar, 6), v - .2)] + ([(G(bar, 9), v - .24)] if third else [])
    return S.drums(hits, [(G(b), db) for b, db in ((26, -11), (50, -8), (54, -6), (78, -8), (102, -7), (106, -6), (119, -9), (131, -8), (143, -7))] + [(FALLS, -12)])


PLAYED = {"piano": piano, "singer": singer, "beds": S.beds, "glass": glass, "violins": violins, "cellos": cellos, "spic": spic, "bass": bass, "horns": horns, "box": box, "air": air, "crowd": crowd, "drums": drums, "skins": skins,
          "clock": clock, "tick": tick}
DESK = dict(scene.desk_with(without=("pluck", "voice_glide", "motor"), light=-32, piano_lead=-26, piano_hands=-26, bed=-26.5, basses=-29, sub=-29, cello_song=-24, violins=-23, horns=-25.5, air=-31, voices=-28.5, voice=-22, voice_far=-30, drums=-22, box=-32),
            arm=(-24, 30, (1400, -2), .06, .0, .9), skins=(-19.5, 40, (3500, 2), .09, .03, 1.15), spic=(-25, 60, (3500, 2), .10, .02, 1.15), glass=(-32, 250, (5000, 0), .4, .4, 1.2), clock=(-30, 90, (2500, 0), .4, .2, 1.0), tick=(-35, 200, (3000, 0), .2, .1, 1.3))
DESK = {name: fight.nearer(bus) if name in ("drums", "piano_hands", "cello_song", "violins", "bed", "horns") else bus for name, bus in DESK.items()}
SCORE = desk.Score(S.name, LENGTH, PLAYED, DESK, S.silent, scene.GIVE_WAY, lufs=-18)
LEVEL = fight.straight([(0, 1.5), (.9, 1.5), (1.1, 4), (3.9, 4), (4.1, 3), (20, 2.6), (27, 1.2), (28, .6), (35, .6), (37, 2), (44, 1.4), (51.8, .8), (52, 3), (53.9, 3), (54, 0), (56, .8), (64, .4), (78, 0), (104, 0), (120, -.6), (132, -1.2), (143.9, -1.2), (144, 0), (146, 0), (148, 2), (LENGTH / BAR, 2)], G)

if __name__ == "__main__":
    SCORE.main(scene.levelled(LEVEL))
