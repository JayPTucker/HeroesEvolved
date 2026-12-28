"""All the Way Down: the End portal opens and takes everyone in the room (endportal/PlungeGeometry, ChapterGeometry, client/hole/PlungeFilm; Volume One, Chapter Five, "Unsealed"). D minor.

    py -3 -I tools/music/all_the_way_down.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/all_the_way_down.wav and .mp3. The scene is in parts that wait for one another (the End loads, the others are still falling), so this has a clock of its own, and
endportal/PlungeScore says where in it the scene is: nothing here may move without that.

THERE ARE FOUR OF THEM, because it takes four to open it, so there are four voices, D5 Bb4 F4 D4. It has hold of them from 1.1 s, and every tug (one in .45 s) draws all four off their note. Then it
has the first off their feet, and that voice goes down with them, and the next a third of a second after. As the breach throws them out, one by one, each comes back down onto the note it was taken
from.

THE FALL IS A LINE THAT ONLY GOES DOWN AND NEVER GETS THERE: by the time one player is at the bottom of it, another has begun it again at the top. It is on the scene's own heartbeat, one in 1.4 s, which is
two beats; the night tears on its ninth beat and has them on its eleventh. (The hum of the portal is a G, so there is a G or its chord wherever it hums loudest.)

THE TITLE HAS THE GREAT TUNE FROM ITS BEGINNING (what_the_sky_let_go.py). Volume Two's has the second half of it, so they are one tune, and the man's call is the same under both chapters' names. A bar is
3.45 s, four of them from the light to the Dragon's feet on the ground, which is where the tune leaps up; and it stops on the chord before home, because the fight is still to come.

Two stretches go round for as long as they have to: UNDER (the End loads) and LIGHT (the others are still on their way). Nothing in them begins or ends.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import scene  # noqa: E402
from scene import P, desk  # noqa: E402

HELD, TUG, SWEPT, TAKES = 1.1, .45, [2.4, 2.75, 3.1, 3.45], 1.0                 # it has them; a tug; each off their feet; how long until they are through it
UNDER_FROM, UNDER_TO = 5.6, 11.2
FALL, BEAT = 14.0, .7
LIGHT = FALL + 8.6
LIGHT_FROM, LIGHT_TO = 23.8, 29.4
BREACH, THROWN, FLIGHT = 31.4, [1.2, 1.6, 2.0, 2.4], .85
TITLES = BREACH + 5.25
BAR = 3.45
FIRST = TITLES + 1.6
LANDS, CUT, SPEAKS = TITLES + 15.4, TITLES + 20.8, TITLES + 22.3
LENGTH = 61.4
VOICES = ["D5", "Bb4", "F4", "D4"]


def f(beat):
    return FALL + BEAT * beat


def T(bar, beat=0.0):
    return FIRST + BAR * (bar + beat / 4)


CHORDS = [
    (0, "D1", ["D2", "A2"], ["A3", "D4"]), (HELD, "D1", ["D2", "Bb2"], ["F3", "D4"]), (4.45, "D1", ["D2", "A2"], [None, "A3"]), (8.4, "D1", ["D2", "Bb2"], [None, "F3"]), (UNDER_TO, "D1", ["D2", "A2"], [None, "A3"]),
    (f(0), "D1", ["D2", "A2"], ["F3", "A3"]), (f(4), "Bb1", ["Bb2", "F3"], ["Bb3", "D4"]), (f(8), "G1", ["G2", "D3"], ["Bb3", "D4"]), (f(10), "A1", ["A2", "E3"], ["A3", "C#4"]), (LIGHT, "Bb1", ["Bb2", "F3"], ["A3", "D4"]),
    (BREACH, "G1", ["G2", "D3"], ["Bb3", "D4"]), (BREACH + 3.6, "A1", ["A2", "E3"], ["A3", "D4"]), (TITLES - .3, "A1", ["A2", "E3"], ["A3", "C#4"]),
    (T(0), "D1", ["D2", "A2"], ["F3", "A3"]), (T(1), "Bb1", ["Bb2", "F3"], ["D3", "A3"]), (T(2), "A1", ["A2", "F3"], ["C4", "F4"]), (T(3), "G1", ["G2", "D3"], ["Bb3", "D4"]),
    (T(4), "Bb1", ["Bb2", "F3"], ["A3", "D4"]), (T(5), "A1", ["A2", "E3"], ["A3", "D4"]), (T(5, 1.6), "A1", ["A2", "E3"], ["A3", "C#4"]),
]
SWELL = [(0, .3), (HELD, .6), (3.4, .86), (4.6, .56), (UNDER_FROM, .5), (FALL - .1, .5), (FALL, .74), (f(4), .56), (f(8), .8), (f(12), .96), (LIGHT + .6, .74), (LIGHT_FROM, .6), (BREACH - .1, .6), (BREACH, .94), (BREACH + 2.6, .8), (TITLES - .6, .5), (TITLES + .4, .36),
         (T(0), .38), (T(1), .46), (T(2), .56), (T(3), .72), (T(4) - .1, .84), (T(4), .98), (T(5), .84), (T(5, 2), .6), (SPEAKS, .22), (LENGTH, 0)]

# The great tune, as far as its first leap. (bar, beat, note, beats)
TUNE = [(-1, 3, "A4", 1), (0, 0, "F5", 2), (0, 2, "E5", 1), (0, 3, "D5", 1), (1, 0, "C5", 3), (1, 3, "A4", 1), (2, 0, "F5", 2), (2, 2, "E5", 1), (2, 3, "C5", 1), (3, 0, "D5", 3), (3, 3, "C5", 1),
        (4, 0, "A5", 1.5), (4, 1.5, "Bb5", .5), (4, 2, "G5", 1), (4, 3, "F5", 1), (5, 0, "E5", 3.4)]
# What only goes down: a step to a beat, from the top of the violins to the bottom of the cellos, in the fall's own chords. The next player begins a bar after the last.
DOWN = {0: ["A5", "G5", "E5", "D5", "D5", "C5", "Bb4", "F4", "G4", "D4", "E4", "A3"], 4: ["F5", "D5", "C5", "Bb4", "Bb4", "G4", "A4", "E4"], 8: ["D6", "Bb5", "A5", "E5"]}


def tune():
    return [(T(bar, beat), n, s * BAR / 4) for bar, beat, n, s in TUNE]


def melody():
    return [(t, P.midi(n), s) for t, n, s in tune()] + [(f(k), P.midi(n), BEAT) for k, n in enumerate(DOWN[0])]


S = scene.Scene("all_the_way_down", LENGTH, CHORDS, SWELL, 223)
harmony = S.harmony


def shift(notes, by):
    return [(q[0], P.midi(q[1]) + by) + tuple(q[2:]) for q in notes]


def tugs():
    """[(second, how hard), ...]: from when it has them until the last is off their feet."""
    return [(HELD + TUG * k, .5 + .07 * k) for k in range(6)]


def falling(k):
    """The `k`th small note of the fall, four to a beat: down the chord from high up, and round to the top again every two beats, a little lower each time."""
    q = sorted({n % 12 for n in S.chord(f(k / 4))})
    ladder = [n for n in range(88, 40, -1) if n % 12 in q]
    return ladder[k % 8 + (k // 8) % 3]


def piano():
    lead, hands = [], []
    for t, v in tugs():
        hands += [(t, "D1", .8, v), (t, "D2", .8, v - .04)]
    hands += [(FALL, "D1", 5, .74), (FALL, "D2", 5, .66), (FALL, "A2", 5, .5), (f(4), "Bb1", 3, .56), (f(4), "F2", 3, .46), (f(8), "G1", 1.6, .74), (f(8), "G2", 1.6, .66), (f(10), "A1", 1.8, .78), (f(10), "A2", 1.8, .7), (LIGHT, "Bb1", 5, .7), (LIGHT, "F2", 5, .56)]
    lead += [(f(k / 4), falling(k), .5, (.3 if k < 16 else .36) + .004 * k + (.05 if k % 4 == 0 else 0)) for k in range(2, 49)]
    hands += [(BREACH, "G1", 3.4, .84), (BREACH, "G2", 3.4, .76), (BREACH, "D3", 3.4, .6)]
    hands += [(BREACH + THROWN[i] + FLIGHT, n, .9, .62) for i, n in enumerate(["G1", "G1", "G1", "G1"])] + [(BREACH + 3.6, "A1", 2.4, .46), (BREACH + 3.6, "E2", 2.4, .36)]
    lead += [(t, n, s + .5, .44 + .012 * k + (.1 if t >= T(4) - .01 else 0)) for k, (t, n, s) in enumerate(tune())] + [(t, n, s + .4, .5) for t, n, s in shift(tune()[-5:], -12)]
    low = [["D2", "A2", "F3", "A2"], ["Bb1", "F2", "D3", "F2"], ["A1", "F2", "C3", "F3"], ["G1", "D2", "Bb2", "D3"], ["Bb1", "F2", "D3", "F3"], ["A1", "E2", "A2", None]]
    for bar, notes in enumerate(low):
        hands += [(T(bar, k), n, 1.5, .36 + .035 * bar + (.06 if k == 0 else 0) + (.12 if bar == 4 else 0)) for k, n in enumerate(notes) if n]
    hands += [(T(4), "Bb0", 3.4, .8), (T(5), "A0", 4, .56)]
    return S.keys(lead, hands)


def box():
    vibes = [(FALL, "A5", .42), (f(2), "F5", .3), (f(4), "D6", .36), (f(6), "Bb5", .3), (f(8), "G5", .4), (LIGHT, "D6", .5), (LIGHT + .5, "A5", .36), (T(0), "A5", .3), (T(2), "C6", .3), (T(4), "D6", .46), (T(5), "E5", .3)]
    return S.struck((), vibes)


def violins():
    out, light = S.blank(), S.blank()
    # The four it takes, and the four it throws back.
    for i, n in enumerate(VOICES):
        who, pan = ("violins", (-.45, .3, -.15, .45)[i]) if i < 3 else ("violas", .2)
        a, x = SWEPT[i], S.blank()
        S.section(x, who, [(.1, n, a + 3)], [(0, .2), (HELD, .5), (a, .84), (a + TAKES, .8), (a + 2, 0)], pan, attack=.7, overlap=.1, first=.9, last=.3)
        off = [(0, 0), (HELD - .02, 0)]
        for t, v in tugs():
            if t < a - .1:
                off += [(t, 0), (t + .09, -.9 * v - .3), (t + min(.4, a - t - .02), -.12)]
        x = scene.bend(x, off + [(a, -.12), (a + .35, -2.2), (a + .7, -7), (a + TAKES + .2, -16), (LENGTH, -16)])
        out += x * scene.curve([(0, 1), (a + .55, 1), (a + TAKES + .1, 0), (LENGTH, 0)])(scene.np.arange(len(x)) / P.RATE)[:, None]
        a, x = BREACH + THROWN[i], S.blank()
        S.section(x, who, [(a, n, 3.4)], [(a, .74), (a + FLIGHT, .84), (BREACH + 3.6, .6), (TITLES, .3)], pan, attack=.05, overlap=.1, first=.05, last=.8)
        x = scene.bend(x, [(0, 0), (a - .01, 0), (a, 12), (a + .3, 9), (a + FLIGHT, 0), (LENGTH, 0)])
        out += x * scene.curve([(0, 1), (BREACH + 3.5, 1), (BREACH + 4.6, .0), (LENGTH, 0)])(scene.np.arange(len(x)) / P.RATE)[:, None]
    loud = [(FALL, .5), (f(4), .52), (f(8), .76), (f(12), .96), (LIGHT + .8, .6), (LIGHT_FROM, .4)]
    for at, line in DOWN.items():
        for by, pan in ((0, -.3 if at != 4 else .35),) + (((-12, .3),) if at == 0 else ()):
            S.section(out, "violins" if by == 0 or at else "violas", shift([(f(at + k), n, BEAT) for k, n in enumerate(line)], by if at == 0 else 0), loud, pan, attack=.12, overlap=.2, first=.25 if at else .1, last=.5)
    S.section(out, "violins", [(LIGHT, "D5", 1.6)], loud, 0, attack=.1, overlap=.2, first=.1, last=1.2)
    S.section(light, "violins", [(LIGHT, "D6", BREACH - LIGHT)], [(LIGHT, .5), (LIGHT_FROM, .3), (BREACH, .3)], -.2, attack=.3, overlap=.5, first=.3, last=.5)
    S.section(light, "violins", [(UNDER_FROM - 1.2, "A5", FALL - UNDER_FROM + 1.2)], [(UNDER_FROM - 1.2, .2), (UNDER_FROM, .24), (FALL, .24)], .2, attack=.8, overlap=.5, first=1.0, last=.2)
    # The tune: the violas have it with the piano from the second bar, the violins from the third, and all of them as it lands.
    t = tune()
    S.section(out, "violas", shift(t[4:11], -12), [(T(1), .3), (T(2), .42), (T(3), .6), (T(4), .8)], .15, attack=.2, overlap=.25, first=.7, last=.3)
    S.section(out, "violins", t[6:], [(T(2), .32), (T(3), .56), (T(4) - .1, .8), (T(4), .96), (T(5), .86), (T(5, 2), .5), (SPEAKS, .1)], -.3, attack=.1, overlap=.2, first=.5, last=1.8)
    S.section(out, "violins", shift(t[11:], -12), [(T(4), .94), (T(5), .84), (T(5, 2), .5), (SPEAKS, .1)], .35, attack=.06, overlap=.2, first=.05, last=1.8)
    S.section(out, "violas", [(T(4), "D4", BAR), (T(5), "D4", BAR * .4), (T(5, 1.6), "C#4", BAR * .5)], [(T(4), .9), (T(5), .8), (T(5, 2), .5), (SPEAKS, .1)], .1, attack=.06, overlap=.2, first=.05, last=1.6)
    return {"violins": out, "light": light}


def cellos():
    out, motor = S.blank(), S.blank()
    S.section(out, "cellos", [(f(0), "D3", 4 * BEAT), (f(4), "Bb2", 4 * BEAT), (f(8), "G3", 2 * BEAT), (f(10), "A3", LIGHT - f(10)), (LIGHT, "Bb3", 2)], [(FALL, .7), (f(4), .56), (f(8), .8), (f(12), .96), (LIGHT + 2, .3)], .2, attack=.08, overlap=.2, first=.05, last=1.4)
    S.section(out, "cellos", [(BREACH, "G2", 3.6), (BREACH + 3.6, "A2", 2.2)], [(BREACH, .96), (BREACH + 3, .7), (TITLES, .3)], .2, attack=.05, overlap=.2, first=.03, last=1.0)
    # Against the tune, its own way: up as it comes down.
    S.section(out, "cellos", [(T(0, 2), "A2", BAR / 2), (T(1), "D3", BAR * .75), (T(1, 3), "E3", BAR / 4), (T(2), "F3", BAR * .5), (T(2, 2), "A3", BAR / 2), (T(3), "Bb3", BAR / 2), (T(3, 2), "G3", BAR / 2), (T(4), "D3", BAR), (T(5), "E3", BAR)],
              [(T(0, 2), .3), (T(2), .46), (T(3), .66), (T(4), .96), (T(5), .84), (T(5, 2), .5), (SPEAKS, .1)], .25, attack=.12, overlap=.25, first=.7, last=1.8)
    loud = scene.curve([(0, .3), (HELD, .5), (3.4, .84), (4.4, .5), (5.6, .2), (FALL, .3), (f(4), .4), (f(8), .72), (f(12), .96), (LIGHT, .4), (T(2), .3), (T(3), .5), (T(4) - .1, .8), (T(4), .9), (T(5), .6), (T(5, 2), .2)])
    bows = []
    for k in range(16):                                                        # two to a tug, until there is nobody left to tug at
        t = HELD + TUG * k / 2
        bows.append((t, ["D2", "D3", "D2", "Bb2"][k % 4], .13, float(loud(t)) + (.08 if k % 2 == 0 else -.08)))
    for k in range(16, 49):
        t, q = f(k / 4), S.chord(f(k / 4))
        bows.append((t, [q[1] + 12, q[2], q[-1], q[2]][k % 4], .11, float(loud(t)) - (0 if k % 2 == 0 else .1)))
    for k in range(44):
        t = T(2, k / 2)
        if t > T(5, 1.4):
            break
        q = S.chord(t)
        bows.append((t, [q[1], q[2], q[1] + 12, q[2]][k % 4], .2, float(loud(t)) - (0 if k % 2 == 0 else .1)))
    return {"cello_song": out, "motor": S.short(motor, bows)}


def horns():
    parts = [(HELD, 4.4, ["D3"], .3, .7, .4, .6), (f(8), f(10), ["G2", "D3"], .7, .8, .08, .1), (f(10), LIGHT, ["A2", "E3"], .8, .96, .06, .1), (LIGHT, LIGHT + 1.6, ["Bb2", "F3"], .86, .3, .05, 1.2),
             (BREACH, BREACH + 3.4, ["G2", "D3"], .96, .5, .03, .8), (T(3), T(4), ["G2", "D3"], .4, .8, .6, .06), (T(4), T(5), ["Bb2", "F3"], .96, .8, .03, .1), (T(5), T(5, 2.6), ["A2", "E3"], .8, .24, .06, 1.6)]
    return {"horns": S.chorale(S.blank(), "horns", parts, -.15)}


CALLS = [(FALL + .35, [("D5", .3), ("E5", 1.9), ("D5", 1.5)], .34, "far"), (f(9) + .1, [("C5", .3), ("D5", 1.35), ("C#5", .55), ("D5", 1.7)], .95, "near"),
         (T(1, 1.2) + .18, [("C5", .32), ("D5", 2.1), ("C5", 1.5)], .34, "far"), (T(4) + .18, [("C5", .32), ("D5", 2.5), ("C5", .55), ("Bb4", .4), ("A4", 2.0)], .95, "near")]


def singer():
    return S.man(CALLS)


def air():
    return S.clouds([(0, 4.6, ["D4", "A4"], .4, 1.0, 1.2), (3.8, FALL, ["A4", "D5"], .34, 1.4, .2), (FALL, f(4), ["A5", "D5"], .5, .1, .4), (f(4), f(8), ["D5", "F5"], .46, .4, .3), (f(8), f(10), ["D5", "Bb5"], .6, .1, .1), (f(10), LIGHT, ["E5", "A5"], .7, .1, .1),
                     (LIGHT, BREACH, ["F5", "D5"], .62, .1, .3), (BREACH, BREACH + 3.6, ["G5", "D5"], .6, .05, .8), (BREACH + 3.4, TITLES + 1.2, ["A4", "E5"], .4, .8, 1.0), (T(0) - .5, T(2), ["D4", "A4"], .36, 1.4, .8), (T(2), T(3), ["C5", "F4"], .44, .8, .6), (T(3), T(4), ["D5", "Bb4"], .56, .6, .1),
                     (T(4), T(5), ["D5", "A5"], .68, .06, .3), (T(5), SPEAKS + .6, ["E5", "A4"], .5, .3, 2.2)])


def crowd():
    return S.crowd([(UNDER_FROM - 1.4, FALL, ["D3", "A3"], "uh", .36, 1.6, .2), (FALL, f(4), ["D3", "A3", "D4"], "uh", .5, .1, .4), (f(8), f(10), ["G3", "Bb3", "D4"], "ah", .7, .1, .1), (f(10), LIGHT, ["A3", "C#4", "E4"], "ah", .86, .06, .1), (LIGHT, BREACH, ["Bb3", "D4", "F4"], "ah", .5, .1, .3),
                    (BREACH, BREACH + 3.4, ["G3", "Bb3", "D4"], "ah", .84, .04, 1.2), (T(3), T(4), ["G3", "Bb3", "D4"], "uh", .5, 1.4, .1), (T(4), T(5), ["F3", "Bb3", "D4"], "ah", .88, .04, .2), (T(5), T(5, 3), ["E3", "A3", "D4"], "ah", .6, .2, 1.8)])


def drums():
    hits = [(t, v + .1) for t, v in tugs()] + [(t + TAKES, .7) for t in SWEPT]
    hits += [(UNDER_FROM + 1.4 * k, .4) for k in range(7)] + [(FALL, .8), (f(2), .4), (f(4), .5), (f(6), .5), (f(8), .9), (f(9), .56), (f(10), .92), (f(11), .7), (f(11.5), .74), (LIGHT, .84)]
    hits += [(BREACH, .96), (BREACH + .4, .8)] + [(BREACH + t + FLIGHT, .74) for t in THROWN]
    hits += [(T(2), .4), (T(2, 2), .4), (T(3), .56), (T(3, 1), .44), (T(3, 2), .56), (T(3, 3), .64), (T(4), 1), (T(4, 1), .5), (T(4, 2), .7), (T(4, 3), .54), (T(5), .74)]
    return S.drums(hits, [(LIGHT, -7), (T(4), -6)])


PLAYED = {"piano": piano, "singer": singer, "beds": S.beds, "violins": violins, "cellos": cellos, "horns": horns, "box": box, "air": air, "crowd": crowd, "drums": drums}
DESK = scene.desk_with(without=("pluck", "box"), light=-33, voice_far=-30, motor=-28, piano_lead=-25)
SCORE = desk.Score(S.name, LENGTH, PLAYED, DESK, S.silent, scene.GIVE_WAY)
LEVEL = [(0, 0), (13.9, 0), (LIGHT - 2, -1.8), (LIGHT, -2.5), (BREACH, -2.5), (BREACH + 3, -.8), (TITLES, 1.5), (T(0), 4), (T(2), 3), (T(3, 2), 1), (T(4) - .1, -.8), (T(4), -2.6), (T(5), -2), (SPEAKS, 1), (LENGTH, 1)]

if __name__ == "__main__":
    SCORE.main(scene.levelled(LEVEL))
