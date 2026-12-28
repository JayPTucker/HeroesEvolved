"""One Slice at a Time: the lighthouse's keeper is fought (keeper/KeeperFight; Volume Two, Chapter Two). E minor, and the F of the Endborn's king leaning on it (the_landing.py).

    py -3 -I tools/music/one_slice_at_a_time.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/one_slice_at_a_time.wav and .mp3. A stretch for each part of the fight, which goes round until the next begins (fight.py), and how it ends; keeper/KeeperScore says where they
are, so nothing here may move without that. It begins as the lamp comes on: until then there is nothing up there but his stick.

HE SEES WHAT HIS LIGHT TOUCHES, AND NOTHING ELSE. His lamp goes round once in twelve seconds, and that is four bars here. So in the first part the music goes round too: it comes from the left, it is on you
in the third bar, and it goes off to the right, and in between there are the drums and the stick, feeling along the copper to the left and to the right. The light is glass, and violins, on the fifths
all_of_it.py will be made of when he sees everything at once: D, A, E, B.

Then he takes the lens in his arm, and it looks where he looks. It doesn't go round any more, it is on you: the sixteenths never stop and the light is one note that is never let go.

Then he puts it out. The note is drawn down and is gone, and with it everything above the middle of the piano: what is left is what one hears in the dark, a heart, and the stick, three times as quick, and
close. Only one small thing is lit in there: a few notes on the box, and whoever has them is the one he is coming for.

HIS TUNE is the one that comes down to him when he sits in front of the glass at the end (all_of_it.py). There it is in D major. Here it is in the minor, and he doesn't know what it is.

It ends where that begins: on a D and an A with nothing between them.

The man calls six times, twice to a part, and no two of them are the same (CALLS).
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import fight  # noqa: E402
import scene  # noqa: E402
from scene import P, desk, np  # noqa: E402

G = fight.Grid(3.0, 16)
TURN = 4                                                                       # the lamp goes round once in so many bars, and is on you at the third
LAMP, LENS, DARK = fight.Stretch(0, 4, 24, 1), fight.Stretch(29, 2, 24, 1), fight.Stretch(56, 2, 20, 1)
PARTS = [LAMP, LENS, DARK]
ENDS = DARK.ends                                                               # it is morning
LENGTH = G(ENDS + 2) + 4
BAR, STEP = G.bar, G.step

EM, D, C, G_, AM, B, F, BM = (("E1", ["E2", "B2"], ["G3", "B3"]), ("D1", ["D2", "A2"], ["F#3", "A3"]), ("C2", ["C3", "G3"], ["G3", "E4"]), ("G1", ["G2", "D3"], ["B3", "D4"]), ("A1", ["A2", "E3"], ["A3", "C4"]),
                              ("B1", ["B2", "F#3"], ["A3", "D#4"]), ("F1", ["F2", "C3"], ["A3", "C4"]), ("B1", ["B2", "F#3"], ["B3", "D4"]))
OPEN, RUB, EG = ("E1", ["E2", "B2"], ["D3", "A3"]), ("E1", ["E2", "C3"], ["F3", "A3"]), ("G1", ["G2", "E3"], ["B3", "E4"])


def each(begins, chords):
    return [(begins + i,) + c for i, c in enumerate(chords)]


BARS = (LAMP.round(each(0, [OPEN, OPEN, EM, D]) + each(4, [EM, EM, OPEN, D, EM, EM, C, D, EM, G_, AM, BM, EM, EM, C, D, AM, EM, C, F, EM, C, AM, B]))
        + LENS.round(each(29, [RUB, RUB]) + each(31, [EM, EM, C, C, AM, AM, F, B, EM, C, G_, D, AM, C, D, B, C, D, EM, G_, AM, EG, F, B]))
        + DARK.round(each(56, [OPEN, RUB]) + each(58, [EM, EM, RUB, EM, EM, C, AM, EM, C, D, EM, EM, AM, EM, F, EM, C, D, AM, B]))
        + [(ENDS, "D1", ["D2", "A2"], [None, "A3"])])
BARS.sort(key=lambda q: q[0])
CHORDS = [(G(q[0]),) + tuple(q[1:]) for q in BARS]
SWELL = [(0, .8), (1, .5), (4, .46), (12, .54), (16, .6), (24, .62), (28, .5), (29, .9), (30, .7), (31, .6), (39, .66), (47, .74), (54.9, .86), (55, .6), (56, .8), (57, .46), (58, .5), (66, .64), (74, .74), (77.9, .86), (78, .5), (ENDS - .1, .5),
         (ENDS, .84), (ENDS + 1, .4), (ENDS + 2.6, .1), (ENDS + 3.3, 0)]

S = scene.Scene("one_slice_at_a_time", LENGTH, CHORDS, fight.straight(SWELL, G), 337)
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


# ---- his tune, eight bars of it
def his(bar):
    return (said(bar, "G4 B4 A4", [6, 6, 4]) + said(bar + 1, "G4 F#4 E4", [4, 8, 4]) + said(bar + 2, "D4 G4 B4", [6, 6, 4]) + said(bar + 3, "A4", [16]) + said(bar + 4, "C5 B4 A4", [6, 6, 4]) + said(bar + 5, "G4 C5 E5", [6, 6, 4]) + said(bar + 6, "D5 A4", [10, 6]))


SOFTLY = LAMP.round(said(6, "G4 B4 A4", [6, 6, 4]) + said(7, "G4 F#4", [4, 12]) + said(10, "G4 B4 A4", [6, 6, 4]) + said(11, "F#4", [16]) + said(16, "G4 B4 A4", [6, 6, 4]) + said(17, "G4 F#4 E4", [4, 8, 4]) + said(18, "D4 E4 G4", [6, 6, 4]) + said(19, "A4 F#4", [10, 6])
                    + said(24, "G4 B4 A4", [6, 6, 4]) + said(25, "G4 E4 G4", [4, 8, 4]) + said(26, "C5 A4", [10, 6]) + said(27, "B4 F#4", [8, 8]))
GREAT = his(39) + said(46, "F#4 B4", [8, 8])
UNDER = said(60, "A4 E4", [12, 4]) + said(61, "G4 B4 A4", [6, 6, 4]) + said(62, "G4 F#4 E4", [4, 8, 4]) + said(63, "C5 B4 G4", [6, 6, 4]) + said(64, "A4 E4", [10, 6]) + said(65, "G4 E4", [10, 6])
LAST = said(66, "G4 C5 B4", [6, 6, 4]) + said(67, "A4 F#4", [10, 6]) + said(68, "G4 B4 A4", [6, 6, 4]) + said(69, "G4 F#4 E4", [4, 8, 4]) + said(74, "E4 G4 C5", [6, 6, 4]) + said(75, "D5 A4", [10, 6]) + said(76, "C5 B4 A4", [6, 6, 4]) + said(77, "B4 D#4", [10, 6])


def tune(notes, up=0, ring=1.0):
    return [(G(bar, step), P.midi(n) + up, STEP * s * ring) for bar, step, n, s in notes]


def melody():
    return tune(SOFTLY + GREAT + UNDER + LAST)


# ---- the lamp

def turns():
    """The bar each turn of it begins in, for as long as it goes round by itself."""
    return [0] + list(range(4, 28, TURN)) + [28]


def light_on(bar):
    """0 to 1: how much of it is on you in the first part, a slow swell to the first beat of every third bar and away; and -1 to 1, which side of you it is."""
    k = (bar % TURN) - 2
    k = k + TURN if k < -2 else k
    return float(np.cos(np.clip(k / 1.9, -1, 1) * np.pi / 2) ** 2), float(np.clip(k / 1.3, -1, 1))


# ---- who plays

def piano():
    lead, hands = [], []
    lead += [(t, n, s + .4, .44) for t, n, s in tune(SOFTLY)] + [(t, n, s + .4, .56) for t, n, s in tune(GREAT)] + [(t, n - 12, s + .4, .5) for t, n, s in tune(GREAT)] + [(t, n - 12, s + .3, .46) for t, n, s in tune(UNDER)] + [(t, n - 12, s + .3, .54) for t, n, s in tune(LAST)]
    for bar, low, _, _ in BARS:
        n = P.midi(low)
        v = .56 if bar < 29 else .66 if bar < 55 else .6
        hands += [(G(bar), n, 2.6, v), (G(bar), n + 12, 2.6, v - .06)]
    for bar in (0, 29, 56, ENDS):
        q = chord(bar)
        hands += [(G(bar), q[0], 5, .88), (G(bar), q[0] + 12, 5, .84)] + [(G(bar), n, 4, .62) for n in q[2:]]
    for bar in range(31, 55):                                                  # on you, and it doesn't blink
        q = chord(bar)
        for k in range(16):
            hands.append((G(bar, k), [q[1] + 12, q[3], q[2] + 12, q[3]][k % 4], .3, .36 + (.1 if k in (0, 6, 12) else 0) + (.05 if bar >= 39 else 0)))
    return S.keys(lead, hands)


def box():
    """What is lit in the dark."""
    out = []
    for bar in DARK.round([(b,) for b in range(58, 78)]):
        b = bar[0]
        q = chord(b)
        for step, k, v in ((2, 3, .42), (10, 4, .36)) if b % 2 == 0 else ((6, 4, .4),):
            out.append((G(b, step), q[k], v))
    vibes = [(G(b + 2), n, .5) for b, n in zip(turns()[:-1], ("B5", "B5", "E6", "D6", "E6", "E6", "E6"))] + [(G(b), "B5", .44) for b in (31, 39, 47)] + [(G(ENDS), "A5", .5), (G(ENDS, 8), "E6", .34)]
    return S.struck(out, vibes)


def glass():
    """The light: glass, and violins over it. It goes round; it is held on you; it is drawn down and is gone."""
    out, light = S.blank(), S.blank()
    fifths = [("E5", "B5"), ("E5", "B5"), ("E5", "A5"), ("E5", "B5"), ("D5", "A5"), ("E5", "B5"), ("E5", "A5"), ("E5", "B5")]
    glasses, violins = P.Strings("glass", .2, 0, 91), P.Strings("violins", .2, 0, 92)
    t = np.arange(S.frames) / P.RATE
    side = np.array([light_on(b)[1] for b in np.arange(0, 29.01, .05)])
    pan = np.interp(t, G.bar * np.arange(0, 29.01, .05), side) * .75
    ring, bow = S.blank(), S.blank()
    for i, begins in enumerate(turns()):
        a = begins if begins != 28 else 28
        n = 4 if begins != 28 else 1
        shape = [(G(k) - G(a), .06 + .74 * light_on(k)[0]) for k in np.arange(a, a + n + .01, .25)]
        for who, bus, up in ((glasses, ring, -12), (violins, bow, 0)):        # (the glasses are written an octave under where they speak)
            for note in fifths[i if begins != 28 else 1]:
                who.play(bus, G(a), P.midi(note) + up, G(n) - .1, shape, attack=.5, release=.6)
    left, right = np.cos((pan + 1) * np.pi / 4) * 1.414, np.sin((pan + 1) * np.pi / 4) * 1.414
    for x, to in ((ring, out), (bow, light)):
        mid = x.mean(axis=1)
        to += (.3 * x + .7 * np.stack([mid * left, mid * right], axis=1)).astype(np.float32)
    # In his arm. (It is over every chord there is: a B, and where that would be wrong the A under it.)
    held = [(29, "B5", 2), (31, "B5", 4), (35, "A5", 3), (38, "B5", 2), (40, "B5", 2), (42, "A5", 2), (44, "G5", 1), (45, "A5", 1), (46, "B5", 1), (47, "B5", 1), (48, "A5", 1), (49, "B5", 2), (51, "A5", 1), (52, "B5", 1), (53, "A5", 1), (54, "B5", 2)]
    for bus, who, dyn in ((out, "glass", [(29, .6), (30, .5), (39, .56), (47, .6), (55, .76), (56, .7)]), (light, "violins", [(29, .5), (30, .4), (39, .5), (47, .56), (55, .72), (56, .7)])):
        up = -12 if who == "glass" else 0
        S.section(bus, who, [(G(b), P.midi(n) + up, G(k)) for b, n, k in held], loud(dyn), 0, attack=.3, overlap=.4, first=.1, last=.2)
        # He puts it out.
        x = S.blank()
        S.section(x, who, [(G(56), P.midi("B5") + up, BAR * 1.1)], loud([(56, .8), (56.4, .7), (57, .3), (57.2, .1)]), 0, attack=.05, first=.03, last=.3)
        bus += scene.bend(x, [(0, 0), (G(56) + .3, 0), (G(56) + 1.6, -3), (G(57), -12), (LENGTH, -12)])
    S.section(light, "violins", [(G(ENDS), "A5", 2.4 * BAR)], loud([(ENDS, .4), (ENDS + 1, .3), (ENDS + 2.4, .04)]), 0, attack=.4, first=.4, last=1.5)
    return {"glass": out, "light": light}


def cellos():
    out = S.blank()
    S.section(out, "cellos", tune(SOFTLY, -12, 1.02), loud([(6, .46), (12, .5), (16, .58), (24, .6), (28, .62), (30, .46)]), .2, attack=.08, overlap=.14, first=.1, last=.6)
    low = [(12, "E3"), (13, "D3"), (14, "E3"), (15, "F#3"), (20, "A2"), (21, "B2"), (22, "C3"), (23, "C3")]
    S.section(out, "cellos", [(G(b), n, BAR) for b, n in low[:4]], loud([(12, .4), (16, .56)]), .2, attack=.2, overlap=.3, first=.5, last=.4)
    S.section(out, "cellos", [(G(b), n, BAR) for b, n in low[4:]], loud([(20, .5), (24, .6)]), .2, attack=.2, overlap=.3, first=.3, last=.4)
    third = [(31, "E3", 2), (33, "E3", 2), (35, "E3", 2), (37, "F3", 1), (38, "D#3", 1), (47, "E3", 1), (48, "F#3", 1), (49, "G3", 1), (50, "B3", 1), (51, "C4", 1), (52, "B3", 1), (53, "A3", 1), (54, "B3", 1)]
    for a, b in ((0, 5), (5, 13)):
        S.section(out, "cellos", [(G(q[0]), q[1], G(q[2])) for q in third[a:b]], loud([(31, .5), (38, .7), (47, .6), (54, .84), (55, .8)]), .2, attack=.15, overlap=.3, first=.2, last=.3)
    S.section(out, "cellos", tune(GREAT, -12, 1.02), loud([(39, .66), (46, .78), (47, .7)]), .25, attack=.07, overlap=.14, first=.06, last=.4)
    for up, who, pan in ((-12, "cellos", .2), (-12, "violas", -.25)):
        S.section(out, who, tune(UNDER, up, 1.02), loud([(60, .46), (66, .62)]), pan, attack=.08, overlap=.14, first=.2, last=.4)
        S.section(out, who, tune([q for q in LAST if q[0] < 70], up, 1.02), loud([(66, .7), (70, .76)]), pan, attack=.07, overlap=.14, first=.06, last=.5)
        S.section(out, who, tune([q for q in LAST if q[0] > 70], up, 1.02), loud([(74, .76), (78, .92)]), pan, attack=.07, overlap=.14, first=.06, last=.3)
    S.section(out, "cellos", [(G(70), "C4", BAR), (G(71), "B3", BAR), (G(72), "A3", BAR), (G(73), "B3", BAR)], loud([(70, .6), (74, .74)]), .2, attack=.15, overlap=.3, first=.2, last=.3)
    return {"cello_song": out}


def spic():
    """Bows that bounce. In the first part they come round with the light: a note is as loud as the light is on you, and on the side it is. In his arm there is no gap in them. In the dark, only the cellos."""
    near, round_ = [], S.blank()
    for bar in list(range(2, 29)):
        q = chord(bar)
        up = [q[3] + 12, q[4] + 12, q[2] + 24, q[4] + 12]
        for k in range(16):
            much, side = light_on(bar + k / 16)
            if much > .06:
                fight.spiccato(round_, [(G(bar, k), up[k % 4], .1 + .62 * much + (.08 if k % 4 == 0 else 0))], pan=-.6 * side, seed=1000 + 16 * bar + k)
        if bar >= 4:
            near += [(G(bar, k), q[1] + (12 if k in (6, 12) else 0), .66 + (.16 if k in (0, 6, 12) else 0) - (.12 if k % 2 else 0)) for k in range(16) if k % 2 == 0 or k in (3, 7, 11, 15)]
    for bar in range(31, 56):
        q = chord(bar)
        at = [q[1], q[2], q[3], q[2]]
        for k in range(16):
            v = .5 + (.18 if k in (0, 6, 12) else 0) + .01 * (bar - 31)
            near.append((G(bar, k), at[k % 4], v))
            if bar >= 39:
                near.append((G(bar, k), at[k % 4] + 12, v - .1))
            if bar >= 47 and k % 2 == 0:
                near.append((G(bar, k), q[4] + 12, v - .1))
    for bar in range(58, 79):
        q = chord(bar)
        for k in range(16):
            if bar < 62 and k % 2 or bar == 78 and k % 2:
                continue
            near.append((G(bar, k), [q[1], q[1], q[2], q[1]][k % 4] if q[1] > 36 else [q[1] + 12, q[1], q[2], q[1]][k % 4], .4 + (.2 if k in (0, 3, 6, 9, 12) else 0) + (.01 * (bar - 58) if bar < 78 else 0)))
    return {"spic": fight.spiccato(S.blank(), near), "round": round_}


def bass():
    out, s = S.blank(), P.Strings("basses", .12, 0, 71)
    for a, b, v in ((4, 29, .56), (31, 56, .74), (58, 62, .6), (62, 78, .76), (78, 79, .6)):
        for bar in range(a, b):
            n = chord(bar)[0] + 12
            while n < 28:
                n += 12
            for step, seconds, less in ((0, .5, 0), (6, .4, .08), (10, .2, .16), (12, .3, .1), (14, .24, .14)) if b < 58 else ((0, .3, 0), (3, .24, .1), (6, .3, .06), (9, .24, .1), (12, .3, .06)):
                s.play(out, G(bar, step), n, seconds, v - less, attack=.02, release=.2)
    return {"arm": out}


def violins():
    out = S.blank()
    S.section(out, "violins", tune(GREAT, 12, 1.02), loud([(39, .66), (43, .74), (46, .84), (47, .7)]), -.25, attack=.06, overlap=.13, first=.05, last=.3)
    S.section(out, "violins", tune(GREAT, 0, 1.02), loud([(39, .66), (43, .74), (46, .84), (47, .7)]), .3, attack=.06, overlap=.13, first=.05, last=.3)
    # Behind the call: down, as he goes up.
    down = [(47, "E5"), (48, "D5"), (49, "B4"), (50, "B4"), (51, "C5"), (52, "E5"), (53, "F5"), (54, "F#5")]
    S.section(out, "violins", [(G(b), n, BAR) for b, n in down], loud([(47, .54), (50, .6), (54, .9), (55, .86)]), -.25, attack=.15, overlap=.3, first=.2, last=.3)
    S.section(out, "violas", [(G(b), P.midi(n) - 12, BAR) for b, n in down], loud([(47, .54), (50, .6), (54, .9), (55, .86)]), .3, attack=.15, overlap=.3, first=.2, last=.3)
    # In the dark nobody is above the middle of it: they shiver.
    trem = P.Strings("violas", .4, -.3, 95)
    for b, n in ((58, "E3"), (60, "F3"), (61, "E3"), (62, "G3"), (63, "G3"), (64, "A3"), (65, "G3"), (66, "G3"), (67, "F#3"), (68, "G3"), (69, "B3"), (70, "C4"), (71, "B3"), (72, "C4"), (73, "B3"), (74, "C4"), (75, "A3"), (76, "C4"), (77, "B3"), (78, "E3")):
        x = np.zeros((int((BAR + 1) * P.RATE), 2), np.float32)
        v = .34 + .02 * (b - 58) if b < 78 else .34
        trem.play(x, 0, n, BAR * (2 if b == 58 else 1), v, attack=.3, release=.4)
        w = np.arange(len(x)) / P.RATE
        P.put(out, G(b), x * (1 - .35 * (.5 + .5 * np.sin(2 * np.pi * w / (STEP * 1.0))))[:, None].astype(np.float32))
    return {"violins": out}


def horns():
    parts = [(G(0), G(1), ["E2", "B2"], .9, .4, .03, .6), (G(29), G(30), ["E2", "F3"], .94, .6, .03, .2), (G(30), G(31), ["E2", "F3"], .6, .84, .1, .1), (G(56), G(56, 12), ["E2", "B2"], .94, .3, .03, .8), (G(ENDS), G(ENDS + 1), ["D2", "A2"], .9, .3, .03, 1.5)]
    for bar in (6, 10, 14, 18, 22, 26):                                        # as it comes over you
        q = chord(bar)
        parts.append((G(bar), G(bar + 1), [q[1], q[2]], .62, .3, .08, .5))
    for bar in list(range(39, 55)) + list(range(66, 78)):
        q = chord(bar)
        v = .62 if bar < 47 else .7 if bar < 55 else .66
        parts.append((G(bar), G(bar + 1), [q[1], q[2]], v, v - .08, .06, .15))
    for bar in (37, 38):
        q = chord(bar)
        parts.append((G(bar), G(bar + 1), [q[1], q[2]], .7, .8, .05, .15))
    return {"horns": S.chorale(S.blank(), "horns", parts, -.12)}


# (when, his line, how hard, from how near). No two have one shape: calls.py says so.
CALLS = [
    (G(14, 0), [("B4", 1.75), ("C5", .7), ("F#4", 1.95)], .74, "far"),
    (G(21, 12), [("E4", .55), ("B4", 2.0), ("A4", .8), ("F4", 1.7)], .82, "near"),
    (G(36, 14), [("E5", 1.7), ("C5", .7), ("B4", 2.3)], .84, "near"),
    (G(46, 12), [("G4", .6), ("D5", 1.9), ("E5", .7), ("A4", 2.0)], .88, "near"),
    (G(59, 0), [("E4", .5), ("F#4", 1.9), ("D4", .6), ("E4", 2.2)], .7, "far"),
    (G(70, 2), [("D5", 1.7), ("C5", .6), ("G4", .5), ("B4", 2.4)], .86, "near"),
]


def singer():
    return S.man(CALLS)


def air():
    parts = [(G(0), G(2), ["E4", "B4"], .46, .1, 1.0), (G(1), G(4), ["E4", "A4"], .4, 1.4, .8), (G(4), G(16), ["E4", "B4"], .3, 1.0, 1.0), (G(16), G(28), ["E4", "A4"], .34, 1.0, .5), (G(28), G(29), ["E4", "B4"], .3, .4, .1),
             (G(29), G(31), ["F4", "B4"], .56, .05, .3), (G(31), G(39), ["E5", "B4"], .4, .4, .4), (G(39), G(47), ["E5", "G5"], .42, .4, .4), (G(47), G(55), ["E5", "A4"], .48, .4, .3), (G(55), G(56), ["E5", "B4"], .4, .3, .1),
             (G(56), G(58), ["E3", "B3"], .6, .05, .5), (G(58), G(66), ["E3", "B3"], .5, .5, .5), (G(66), G(78), ["E3", "B3"], .56, .5, .2), (G(78), G(79), ["E3", "B3"], .5, .3, .1), (G(ENDS), G(ENDS + 1.4), ["D4", "A4"], .5, .05, 2.0)]
    return S.clouds(parts)


def crowd():
    parts = [(G(b, 8), G(b + 2), ["E3", "B3", "E4"], "oo", .5, 1.3, 1.4) for b in range(5, 26, TURN)] + [(G(1, 8), G(3), ["E3", "B3", "E4"], "oo", .46, 1.3, 1.4)]
    parts += [(G(29), G(31), ["E3", "B3", "F4"], "uh", .6, .05, .1), (G(37), G(38), ["F3", "A3", "C4"], "ah", .5, .4, .1), (G(38), G(39), ["F#3", "B3", "D#4"], "ah", .6, .1, .1)]
    for b in list(range(43, 47)) + list(range(49, 55)):
        q = [n % 12 + 48 + (12 if n % 12 < 4 else 0) for n in chord(b)[2:]]
        parts.append((G(b), G(b + 1), q, "ah", .5 + .02 * (b - 43), .15, .12))
    for b in range(66, 78):
        q = [n % 12 + 48 for n in chord(b)[2:]]
        parts.append((G(b), G(b + 1), q, "uh", .54 + .02 * (b - 66), .15, .12))
    return S.crowd(parts)


# ---- hands on drums. (step, who, how hard)
FEELS = [(0, "deep", .84), (0, "doum", .68), (2, "ka", .3), (3, "low", .6), (6, "low", .78), (6, "doum", .5), (7, "ka", .34), (8, "doum", .5), (10, "low", .68), (11, "ka", .38), (12, "low", .74), (12, "doum", .56), (14, "tek", .5), (15, "ka", .36)]
LIT = [(0, "deep", .96), (0, "doum", .8), (2, "ka", .36), (3, "doum", .5), (4, "tek", .56), (6, "low", .8), (7, "ka", .36), (8, "tek", .5), (10, "doum", .68), (11, "ka", .4), (12, "low", .74), (12, "tek", .56), (14, "tek", .5), (15, "slap", .44)]
CARRIED = [(0, "deep", .96), (0, "doum", .84), (1, "ka", .3), (2, "ka", .38), (3, "doum", .56), (4, "tek", .64), (6, "low", .84), (6, "doum", .5), (7, "ka", .38), (8, "doum", .56), (9, "slap", .4), (10, "low", .72), (11, "ka", .42), (12, "tek", .68), (12, "low", .6), (13, "ka", .38), (14, "doum", .64), (15, "slap", .5)]
BLIND = [(0, "deep", 1.0), (0, "low", .8), (2, "log", .44), (3, "low", .72), (5, "log", .4), (6, "doum", .72), (8, "low", .74), (9, "doum", .5), (11, "log", .5), (12, "low", .8), (12, "doum", .6), (14, "log", .5), (15, "low", .56)]
HEART = [(0, "deep", .9), (0, "low", .8), (3, "low", .62), (8, "low", .74), (11, "low", .56)]


def skins():
    out, rng = S.blank(), fight.Skins(23)

    def play(bars, pattern, lift=0.0, grows=0.0):
        for i, bar in enumerate(bars):
            for step, who, how in pattern:
                rng.play(out, G(bar, step), who, how + lift + grows * i / max(1, len(bars) - 1))
    play([1, 3], HEART, -.1)
    play([2], FEELS, 0)
    for bar in range(4, 29):
        play([bar], LIT if bar % TURN == 2 else FEELS, (0 if bar % TURN == 2 else -.04) + .003 * (bar - 4 if bar < 28 else 0))
    play(range(31, 39), CARRIED, -.04, .04)
    play(range(39, 55), CARRIED, .0, .06)
    play([55], CARRIED, -.04)
    play([57], HEART, -.06)
    play(range(58, 62), BLIND, -.12, .06)
    play(range(62, 78), BLIND, -.02, .08)
    play([78], BLIND, -.12)
    for bar in (0, 29, 56, ENDS):
        for who, v in (("deep", 1.0), ("low", .9), ("doum", .9)):
            rng.play(out, G(bar), who, v)
    for bar in (3, 27, 38, 46, 54, 65, 77):
        for step, who, v in ((12, "slap", .5), (13, "doum", .6), (14, "slap", .6), (15, "doum", .74)):
            rng.play(out, G(bar, step), who, v - (.1 if bar < 28 else 0))
    for step in range(32):                                                     # he is getting it out of there
        rng.play(out, G(29, 8 + .75 * step), ("low", "log", "doum")[step % 3], .2 + .018 * step)
    for bar in range(31, 56):
        for k in range(16):
            rng.play(out, G(bar, k), "shake", .46 + (.22 if k in (0, 6, 12) else 0))
    return {"skins": out}


def stick():
    """He feels along the copper with it, to the left and to the right. In the dark it is quicker, and nearer."""
    out, rng, side = S.blank(), fight.Skins(24), 1
    places = [(b, k, .62 if k == 0 else .5) for b in range(0, 29) for k in (0, 6, 12) if light_on(b + k / 16)[0] < .5 and b > 0]
    places += [(b, k, .3) for b in range(31, 56) for k in (4, 12)]
    places += [(57, 0, .7), (57, 7, .6)] + [(b, k, .6 if k % 6 == 0 else .46) for b in range(58, 79) for k in range(0, 16, 3)]
    for bar, step, v in places:
        side = -side
        for who, much in (("rail", v), ("tap", v - .12)):
            x = S.blank()[:int(2 * P.RATE)]
            rng.play(x, .01, who, much, 1, 0)
            P.put(out, G(bar, step) - .01, x, side * (.55 if bar < 31 else .4))
    return {"stick": out}


def drums():
    hits = [(G(0), .94), (G(1), .4), (G(2), .6), (G(3), .4), (G(29), .98), (G(56), .98), (G(57), .5), (G(57, 3), .36), (G(ENDS), .96)]
    for bar in range(4, 29):
        hits += [(G(bar), .84 if bar % TURN == 2 else .66), (G(bar, 6 if bar % 2 else 10), .5)]
    for bar in range(31, 56):
        hits += [(G(bar), .8 if bar < 39 else .86), (G(bar, 6), .6), (G(bar, 10 if bar % 2 else 12), .56)]
    for bar in range(58, 79):
        v = .7 if bar < 62 or bar == 78 else .84
        hits += [(G(bar), v), (G(bar, 3), v - .22), (G(bar, 8), v - .1), (G(bar, 11), v - .24)]
    return S.drums(hits, [(G(b), db) for b, db in ((0, -6), (2, -12), (14, -12), (22, -11), (31, -6), (39, -7), (47, -7), (66, -10), (74, -9))])


PLAYED = {"piano": piano, "singer": singer, "beds": S.beds, "glass": glass, "violins": violins, "cellos": cellos, "spic": spic, "bass": bass, "horns": horns, "box": box, "air": air, "crowd": crowd, "drums": drums, "skins": skins, "stick": stick}
DESK = dict(scene.desk_with(without=("pluck", "voice_glide", "motor"), light=-31, piano_lead=-26, piano_hands=-26, bed=-25.5, basses=-29, sub=-29, cello_song=-24, violins=-23, horns=-25.5, air=-30, voices=-28.5, voice=-22, voice_far=-26, drums=-22, box=-31),
            arm=(-24, 30, (1400, -2), .06, .0, .9), skins=(-20, 40, (3500, 2), .09, .03, 1.15), spic=(-25, 60, (3500, 2), .10, .02, 1.1), round=(-27, 150, (4000, 1), .22, .10, 1.3), glass=(-31, 250, (5000, 0), .4, .4, 1.2), stick=(-30, 200, (3000, 0), .3, .25, 1.3))
DESK = {name: fight.nearer(bus) if name in ("drums", "piano_hands", "cello_song", "violins", "bed", "horns") else bus for name, bus in DESK.items()}
SCORE = desk.Score(S.name, LENGTH, PLAYED, DESK, S.silent, scene.GIVE_WAY, lufs=-18)
LEVEL = fight.straight([(0, .8), (4, 1.4), (28.95, 1.4), (29, 0), (31, .3), (47, -.3), (54.95, -.5), (55, .3), (55.95, .3), (56, .8), (58, .6), (62, .6), (66, .2), (77.95, 0), (78, .6), (78.95, .6), (79, 0), (LENGTH / BAR, 0)], G)

if __name__ == "__main__":
    SCORE.main(scene.levelled(LEVEL))
