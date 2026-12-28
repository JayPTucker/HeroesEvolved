"""How It Ends: the music of the ending from Sylar's last hit to the loading fall, on the films' own clock. the_landing.py goes on from
there (the fall, the title, the Endborn king). D minor, and the tune is What the Sky Let Go's, all the way through.

    py -3 -I tools/music/how_it_ends.py                     # plays every part (all at once), then mixes
    py -3 -I tools/music/how_it_ends.py --mix               # mixes what was last played
    py -3 -I tools/music/how_it_ends.py --only singer,drums # plays those again, then mixes

Writes build/music-preview/how_it_ends.wav and .mp3. ship.py puts it in the mod.

ONE PIECE, NEVER CUT. The first version stopped dead in six places (stopped time, Sylar cracking, "NO!", the struck sun and the loading
fall) and jumped back in after each. The user, December 25, 2026: "the random stops and cut offs are bad. Especially with time stopping",
and they liked everything from the fall on, which is the tune over a steady bar with its chords moving. So this is that, for four minutes:

- the held chords never let go (CHORDS is one unbroken list; SWELL is the one long breath over it, and nothing in it falls faster than a
  hand can be lifted);
- the bars are measured so that the scene's blows fall on their first beats, and a blow is a downbeat, never an ending;
- inside stopped time are his tries, 2,473 of them (MORE seconds, which the user asked for on December 25, 2026, and for more of two days later): the tune sets off
  and is thrown back to its first note, eleven times, less far each time; he counts, on his knees (the tune an octave down, and it stops a note short), has an idea (one
  lift, whose third goes flat), talks it over with himself, and goes at it alone until it is too much (THINK); what is left is one low fifth, and the tune once, gently,
  as he was before all this, a note short again; then all of him at once, on the tune's fifth bar; and then one of him, and one note, held through both his
  lines, that the tune goes on from as he goes back;
- when time stops, the drums and the low end have already gone by and the tune goes on, very quietly, over the chord it was on, with the
  man's last note hanging in the air; going back is a slow swell into the next bar;
- three more parts went in on December 26, 2026, with the user's changes to the story: Q, what Peter and the one who stabbed him have to say (the tune low and
  alone on the piano under one high note, and the man far off as he fades, on the notes he went back on); X, Claire's last line (the top of the tune again, lower);
  and CRACKS, Sylar not healing (the bass and the violins go up a step every time he breaks, from the A to the A over it, in the hole's own time already, and it
  all lands on the hole). There is a breath in the drums, never in the music, where Claire doesn't get to finish her word;
- the top of the tune comes three times: as the blade bursts, at "It stops here", and with the last of the island.

THE CLOCK is seconds from where the film begins, with both Peter and Claire there; G(0) is the end of his last words. In the game the lengths
change: endgame/EndingScore.java has these beats too, and finds its place by them. Move one here and it moves there.

The voice is What the Sky Let Go's (voice.py: one high man, his own octave under him on the near calls), after the user's three examples,
measured: he aches on a note outside the chord for two seconds and more, comes home a step down, into it, and stays, far apart, through a quarter-second echo,
the whole call coming back two and a half seconds later. The notes are our own; nothing from them is copied, sampled or encoded here.

Recorded instruments only (players.py); the one oscillator is a sine under the basses. VocalSet 1.2, CC BY 4.0: credit it where this ships.
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import players as P  # noqa: E402  (first: it puts build/audio-tools on the path)
import numpy as np  # noqa: E402

import desk  # noqa: E402
import what_the_sky_let_go as sky  # noqa: E402

RATE = P.RATE


# Parts put into the scene after the rest was written: (where, on the clock the rest is written in; how long). Everything after one of them is that much later.
# The tries, inside stopped time; what Peter and the one who stabbed him have to say; one more line of Claire's; and Sylar not healing, and rising.
MORE, PLEA, HERS, RISE = 46.0, 16.5, 6.7, 9.1
PUT_IN = [(28.7, MORE), (52.4, PLEA), (102.55, HERS), (134.5, RISE)]


def late(seconds):
    """A time on the clock the rest is written in, as it is with the parts that were put in."""
    return seconds + sum(length for where, length in PUT_IN if seconds >= where - 1e-6)


def G(seconds):
    """A time in the second film (from his last line on), on the whole ending's clock."""
    return late(126.65 + seconds)


# The beats, in seconds.
OFF, STOP = 16.1, 25.15
BACK, STAB, THRUST, BURST, CRACK = late(29.35), late(32.96), late(38.23), late(42.02), late(52.4) - .55
TALK, WORDS, STRIKE = late(55.93), late(102.6), G(0)
HOLE, SLIP, CLOCK, GONE, LEAP = G(7.9), G(27.29), G(32.77), G(37.18), G(39.6)
SPACE, STRUCK, FALLING = G(84.0), G(91.5), G(104.4)
# The tries (endgame/UndoneGeometry's ticks): thrown back here again, and gone again; two of them talking, three times over; all of them at once; they
# go, faster and faster; there is one; he looks at the sword, sighs, and says his two lines.
THROWN_BACK = [u / 20 for u in (608, 647, 678, 701, 716, 726, 733, 739, 743, 747, 751)]
GOES = [u / 20 for u in (596, 640, 672, 696, 712, 723, 731, 737, 742, 746, 750, 754)]
TALKING, ALL, FEWER, ONE, LOOKS, SIGHS, ONLY, DAMN, REWIND = (48.1, 50.0, 51.6), 63.8, 65.6, 67.3, 68.0, 68.9, 70.0, 73.5, 75.6
# Before they talk, one of him on his knees: (a mark scratched into the ground from 38.3 to 39.0, so nothing sets off there) "395... didn't work"; he nods off; an idea,
# and it lifts; "... no that didn't work"; and it sinks.
KNEELS, COUNTS, DOZES, HOPES, LIFTS, NOT_THAT, SINKS = 37.8, 40.2, 41.3, 42.4, 43.9, 45.45, 46.8
# After they have talked, one alone, and all the others come up round him; "THINK." "THINK!"; all of it gone at once; on his knees; a hand held out to him, by who he
# was before all this; and it isn't there. (His heart is the film's own sound, faster and faster from COPIES on: no drum beats against it.)
ALONE, COPIES, THINK, THINKS, QUIET, KNEES, HAND, NOBODY = 53.1, 53.4, 55.6, 56.7, 57.4, 59.6, 60.6, 62.4
# Out of his control (endgame/EndGeometry's ticks): he cracks, the light draws in, the blast gets away from him; he is not healing; what he promises them; he rises;
# three waves come off him; he goes in on himself; and there is the hole. CRACKS: every time more of him breaks, and the music goes up a step.
CRACKS = [STRIKE + u / 20 for u in (22, 56, 96, 146, 236, 258, 282, 304)]
THROWN, PANICS, HAUNTS, RISES, IMPLODES = CRACKS[1], STRIKE + 5.0, STRIKE + 9.2, CRACKS[4], STRIKE + 16.2
HOLY, LIFTED = HOLE + 2.0, HOLE + 2.5                                          # what Claire doesn't get to finish; and she is off the ground
LENGTH = FALLING + 9.0                                                         # its last chord dies away under the fall's first bars



class Bars:
    """A stretch of equal bars, from and to a time on the clock the rest is written in (`put_in`: a stretch of a part that was put in): at(bar, beat) in seconds."""

    def __init__(self, start, end, count, put_in=False):
        self.start, self.count, self.put_in, self.bar = start, count, put_in, (end - start) / count

    def at(self, bar, beat=0.0):
        t = self.start + (bar + beat / 4) * self.bar
        return t if self.put_in else late(t) if t >= self.start else t + late(self.start) - self.start      # (what leads into it goes with it)

    def beats(self, count):
        return count * self.bar / 4


A = Bars(0, 16.1, 4)                 # all of them on him; he has them; it builds in him
B = Bars(16.1, 32.96, 4)            # he goes off; bar 2 is where time stops, and the tries; bar 3 is the way back
T = Bars(ALL, ONE, 1, put_in=True)   # every one of him there is, for one bar of the tune
C = Bars(32.96, 42.02, 2)            # the one behind him; the last cut
D = Bars(42.02, 55.93, 4)            # the blade bursts; is it over?
E = Bars(55.93, 102.6, 14)           # what they have to say to him
F = Bars(102.6, 126.65, 6)           # what he has to say to them: one beat a second, near enough
I = Bars(134.55, 153.94, 8)          # the hole
Q = Bars(late(52.4) - PLEA + .0525, late(52.4) + .0525, 5, put_in=True)        # what the two of them have to say, inside D: before its last bar
X = Bars(late(102.6) - HERS, late(102.6), 2, put_in=True)                      # Claire's last line, after E
R = Bars(HOLE - 5 * I.bar, HOLE, 5, put_in=True)                               # he isn't healing: already in the hole's own time
J = Bars(153.94, 159.42, 1)          # she slips
K = Bars(159.42, 163.83, 2)          # stop time, now
L = Bars(163.83, 166.25, 1)          # NO!
M = Bars(166.25, 210.65, 11)         # he goes after her; and the island
N = Bars(210.65, 231.05, 5)          # adrift, and the loading fall

SCORE_FRAMES = int(LENGTH * RATE)


def blank():
    return np.zeros((SCORE_FRAMES, 2), np.float32)


def human(rng, spread=.006):
    return float(np.clip(rng.normal(0, spread), -2.5 * spread, 2.5 * spread))


# ----------------------------------------------------------------------
# The chords, unbroken: (when, basses, cellos, violas); and the one long swell
# ----------------------------------------------------------------------

Dm, Dm9 = ("D1", ["D2", "A2"], ["F3", "D4"]), ("D1", ["D2", "A2"], ["F3", "E4"])
BbD, GmD = ("D1", ["D2", "Bb2"], ["F3", "D4"]), ("D1", ["D2", "Bb2"], ["G3", "D4"])
Bb, FA, CG = ("Bb1", ["Bb2", "F3"], ["A3", "D4"]), ("A1", ["A2", "F3"], ["C4", "E4"]), ("G1", ["G2", "D3"], ["C4", "E4"])
Gm, Eb, As = ("G1", ["G2", "D3"], ["Bb3", "D4"]), ("Eb1", ["Eb2", "Bb2"], ["G3", "D4"]), ("A1", ["A2", "E3"], ["G3", "D4"])
A7, EbD, CE = ("A1", ["A2", "E3"], ["G3", "Db4"]), ("D1", ["D2", "Bb2"], ["Eb3", "G3"]), ("C2", ["C3", "G3"], ["C4", "E4"])

Cm, BbDb, Low = ("C2", ["C3", "G3"], ["C4", "Eb4"]), ("Bb1", ["Bb2", "F3"], ["Db4", "G4"]), ("D1", ["D2", "A2"], ["D3", "A3"])       # his idea gone flat; too much; what is left

CHORDS = [(s.at(bar), chord) for s, chords in [
    (A, [Dm, BbD, GmD, As]), (B, [Dm, Bb, FA, CG]), (C, [Bb, FA]), (D, [Eb, As, Dm9, BbD]),
    (E, [Dm, Bb, FA, CG, Bb, FA, Gm, As, Bb, CE, Gm, FA, Eb, As]), (F, [Dm, BbD, GmD, EbD, BbD, As]), (Q, [Bb, CG, Dm9, Gm, As]), (X, [BbD, A7]),
    (I, [Dm, Bb, FA, CG, Gm, FA, Eb, A7]), (J, [Dm9]), (K, [Bb, A7]), (L, [Dm]), (M, [Dm, Bb, FA, CG, BbD, GmD, Dm9, Gm, FA, Eb, As]),
    (N, [Dm9, BbD, GmD, BbD, Dm])] for bar, chord in enumerate(chords)]
# Inside stopped time: down through the tries to the chord that wants to go home and doesn't; and up through the talk to all of them.
# Out of control: the bottom goes up a step every time he breaks, all the way from the A to the A over it.
CLIMB = [EbD, A7, Bb, ("C2", ["C3", "G3"], ["Bb3", "E4"]), ("Eb2", ["Eb3", "Bb3"], ["G3", "D4"]), ("F2", ["F3", "C4"], ["A3", "Eb4"]), ("G2", ["G3", "D4"], ["Bb3", "F4"]), ("A2", ["A3", "E4"], ["Db4", "G4"])]
UP = list(zip([STRIKE] + CRACKS[1:4] + [HAUNTS] + CRACKS[4:] + [IMPLODES, HOLE - .1], ["G4", "A4", "Bb4", "C5", "D5", "Eb5", "F5", "G5", "Bb5", "Db6", None]))          # and the top with it
CHORDS = sorted(CHORDS + list(zip([STRIKE] + CRACKS[1:], CLIMB)) + [(HAUNTS, ("D2", ["D3", "A3"], ["F3", "C4"]))] + [(GOES[0], Dm), (THROWN_BACK[1], BbD), (THROWN_BACK[2], GmD), (THROWN_BACK[3], As), (THROWN_BACK[5], A7), (KNEELS, Dm9), (DOZES, GmD), (HOPES, Bb), (LIFTS, CE), (NOT_THAT, Cm), (SINKS, GmD), (TALKING[0], Dm9), (TALKING[1], Bb), (TALKING[2], CE),
                          (ALONE, Dm), (COPIES + 1, EbD), (THINK, A7), (THINKS, BbDb), (QUIET, Low), (HAND, Bb), (NOBODY, As), (ALL, Gm), (ONE, FA), (ONLY, Dm9)],
                key=lambda q: q[0])

SWELL = [(0, .34), (5.3, .42), (9, .46), (13, .6), (OFF, .88), (20, .8), (23.5, .78), (STOP, .66), (STOP + 2.2, .40), (GOES[0], .46), (THROWN_BACK[2], .6), (THROWN_BACK[5], .78), (KNEELS - .2, .9), (KNEELS + .8, .46), (COUNTS, .48), (DOZES, .5), (HOPES - .1, .46), (LIFTS - .5, .5), (NOT_THAT - .4, .66), (NOT_THAT, .6), (SINKS - .3, .48), (TALKING[0], .48), (TALKING[1], .5),
         (ALONE, .54), (THINK - .1, .74), (THINKS, .9), (QUIET - .05, .93), (QUIET + .9, .44), (KNEES, .42), (HAND - .1, .4), (HAND + .5, .46), (NOBODY, .46), (ALL - .1, .88), (FEWER, .82), (ONE, .46), (LOOKS + .4, .35), (ONLY, .31), (DAMN + .7, .31), (BACK, .37), (late(31.4), .48), (STAB, .56), (late(35), .46), (THRUST, .56),
         (BURST, .88), (late(44.5), .62), (late(47.5), .4), (Q.at(0), .36), (Q.at(1), .33), (Q.at(2), .4), (Q.at(3), .43), (Q.at(4), .5), (Q.at(4, 3), .4), (D.at(3, 1), .38), (TALK, .34), (late(66), .36), (late(73), .44), (late(80), .54), (late(88), .68), (E.at(10), .84), (E.at(12), .92), (E.at(13), .78), (X.at(0), .64), (X.at(1), .6), (WORDS, .54), (late(107), .38),
         (late(118), .42), (STRIKE, .5), (THROWN - .3, .72), (THROWN, .92), (THROWN + 1.5, .62), (CRACKS[2], .64), (CRACKS[3], .71), (HAUNTS, .76), (RISES, .84), (CRACKS[5], .87), (CRACKS[7], .94), (IMPLODES + .3, .8), (HOLE - .05, .96), (HOLE, .9), (HOLE + 2.5, .68), (late(146), .74), (late(152), .9), (SLIP + .4, .84), (SLIP + 2.8, .5), (CLOCK, .46), (GONE - .3, .84), (GONE + 1.2, .66),
         (LEAP - .3, .74), (LEAP, .96), (M.at(1.5), .88), (M.at(2.5), .62), (M.at(3.5), .4), (M.at(5), .42), (M.at(6), .54), (M.at(7), .7), (M.at(8), .84), (M.at(9), .98), (M.at(10), .84),
         (SPACE, .5), (SPACE + 3, .36), (STRUCK, .34), (STRUCK + 5, .28), (FALLING - 2, .28), (FALLING, .32), (FALLING + 4, .2), (LENGTH, .02)]


def swell(t):
    return np.interp(t, [q[0] for q in SWELL], [q[1] for q in SWELL])


def beds():
    """The section holding the chords. A note two chords share stays under one bow, and every change is a crossfade."""
    bed, low, sub = blank(), blank(), blank()
    s = {"basses": P.Strings("basses", .15, .1, 11), "cellos": P.Strings("cellos", .3, .28, 12), "violas": P.Strings("violas", .35, -.12, 13)}
    starts = [t for t, _ in CHORDS] + [LENGTH - 1.5]
    lines = [("basses", [c[0] for _, c in CHORDS])] + [("cellos", [c[1][v] for _, c in CHORDS]) for v in range(2)] + [("violas", [c[2][v] for _, c in CHORDS]) for v in range(2)]
    for name, notes in lines:
        i = 0
        while i < len(notes):
            j = i + 1
            while j < len(notes) and notes[j] == notes[i] and starts[j] - starts[i] < 14:
                j += 1
            a, b = starts[i], starts[j]
            early, over = (0 if i == 0 else .28), .3
            shape = [(t - a + early, float(swell(t))) for t in np.arange(a - early, b + 1.6, .2)]
            s[name].play(low if name == "basses" else bed, max(0, a - early), notes[i], b - a + early + over, shape, attack=1.4 if i == 0 else .5, release=.8 if j < len(notes) else 1.4)
            i = j
    for k, (a, c) in enumerate(CHORDS):                                       # a sine under the basses, felt more than heard
        n, b = P.midi(c[0]), starts[k + 1]
        while n > 33:
            n -= 12
        t = np.arange(int((b - a + .5) * RATE)) / RATE
        env = np.sin(np.clip(t / .3, 0, 1) * np.pi / 2) ** 2 * np.cos(np.clip((t - (b - a) + .05) / .5, 0, 1) * np.pi / 2) ** 2
        x = np.sin(2 * np.pi * P.hz(n) * t) * env * .1 * 10 ** (-24 * (1 - swell(t + a)) / 20)
        P.put(sub, a, np.stack([x, x], axis=1).astype(np.float32))
    return {"bed": bed, "basses": low, "sub": sub}


# ----------------------------------------------------------------------
# The tune
# ----------------------------------------------------------------------

def tune(stretch, first, bars, octave=0, pickup=True, ends=1.0):
    """The tune's `bars` (its own numbers, 0 to 7) with its bar bars[0] at `first` of `stretch`: [(seconds, note, seconds, weight)]."""
    out = []
    for bar, beat, note, length, weight in sky.TUNE:
        lead = bar == bars[0] - 1 and beat == 3
        if bar in bars and not (bar == bars[-1] and beat == 3 and length == 1 and bar < 7) or lead and pickup:
            t = stretch.at(first + bar - bars[0], beat)
            out.append((t, P.midi(note) + sky.KEY + 12 * octave, stretch.beats(length), weight))
    if ends != 1.0:
        t, n, s, w = out[-1]
        out[-1] = (t, n, s * ends, w)
    return out


def lift(line, dyn, by=0.0):
    return [(t, n, s) for t, n, s, _ in line], [(t, max(.04, v + by)) for t, v in dyn]


def violins():
    out = blank()
    hi, mid = P.Strings("violins", .4, -.25, 19), P.Strings("violas", .35, 0, 20)

    def sing(line, dyn, below=True, first=.5, last=1.8, attack=.18):
        notes, d = lift(line, dyn)
        hi.line(out, notes, d, attack=attack, overlap=.28, first=first, last=last)
        if below:
            mid.line(out, [(t, n - 12, s) for t, n, s in notes], [(t, v * .92) for t, v in d], attack=attack, overlap=.3, first=first, last=last)

    # It builds in him: long notes, a step at a time, into the tune.
    hi.line(out, [(A.at(1), P.midi("A4"), A.bar), (A.at(2), P.midi("Bb4"), A.bar), (A.at(3), P.midi("D5"), A.beats(3))], [(A.at(1), .16), (A.at(3), .46), (OFF, .8)], attack=.6, overlap=.8, first=2.2, last=.5)
    # He goes off; time stops in the third bar, and the tune goes on over it as if from another room; and it swells again on the way back.
    line = tune(B, 0, (0, 1, 2, 3))
    k = next(i for i, q in enumerate(line) if q[0] >= B.at(3) - .01)
    t, n, s, w = line[k - 1]
    sing(line[:k - 1] + [(t, n, GOES[0] - t + .4, w)], [(A.at(3, 3), .72), (OFF, .95), (B.at(1), .82), (B.at(2) - .4, .84), (STOP, .66), (STOP + 1.6, .30), (GOES[0], .26)], first=.35, last=1.6)
    # The tries: a step higher every time, and never there.
    rise = [(THROWN_BACK[0], "A4"), (THROWN_BACK[1], "Bb4"), (THROWN_BACK[2], "D5"), (THROWN_BACK[3], "E5"), (THROWN_BACK[5], "G5"), (THROWN_BACK[7], "A5"), (KNEELS, None)]
    hi.line(out, [(a, P.midi(n), b - a) for (a, n), (b, _) in zip(rise, rise[1:])], [(THROWN_BACK[0], .1), (THROWN_BACK[2], .34), (THROWN_BACK[5], .62), (KNEELS, .86)], attack=.2, overlap=.25, first=1.0, last=.8)
    # All of him at once: the tune, wide open; and when there is one of him left, one note of it, which stays through everything he says and is what the tune goes on from.
    every = tune(T, 0, (4, 5))
    t, n, s, w = every[-1]
    sing(every[:-1] + [(t, n, B.at(3) - t, w)] + line[k:], [(T.at(-1, 3), .5), (ALL, .92), (FEWER, .82), (ONE, .56), (LOOKS + .3, .52), (ONLY, .5), (DAMN, .48), (B.at(3), .42), (BACK, .36), (BACK + 2, .38), (STAB, .46)], first=.4, last=1.4)
    # The last cut: the tune again, low down, climbing to its top note as the blade bursts, and coming off it slowly.
    low = tune(C, 0, (4, 5), octave=-1)
    notes, d = lift(low, [(STAB - 1, .3), (STAB, .44), (C.at(1), .6), (BURST, .84)])
    mid.line(out, notes, d, attack=.18, overlap=.3, first=.6, last=.7)
    hi.line(out, [(C.at(0, 2), P.midi("D5"), C.beats(2)), (C.at(1), P.midi("E5"), C.beats(3))], [(STAB, .1), (C.at(1), .4), (BURST, .8)], attack=.6, overlap=.6, first=2, last=.4)
    sing(tune(D, 0, (6, 7), ends=1.25), [(C.at(1, 3), .8), (BURST, .98), (D.at(0, 2), .82), (D.at(1), .6), (D.at(1, 2), .4), (D.at(2), .14)], first=.3, last=2.6)
    # What the two of them have to say: one note, high up and hardly there, that every chord under it can live with; and it goes with him.
    hi.play(out, Q.at(0, 1), "A5", Q.at(4, 3) - Q.at(0, 1), [(0, 0), (3, .2), (7, .24), (11, .32), (Q.at(4, 3) - Q.at(0, 1), .12)], attack=1.2, release=2.4)
    # What they say: the violins only when it has gone on long enough, up a step at a time, and then the top half of the tune.
    climb = [(E.at(8), P.midi("F5"), E.beats(2)), (E.at(8, 2), P.midi("D5"), E.beats(2)), (E.at(9), P.midi("G5"), E.beats(3))]
    hi.line(out, climb, [(E.at(8), .26), (E.at(9), .5), (E.at(10), .7)], attack=.25, overlap=.3, first=2.2, last=.5)
    sing(tune(E, 10, (4, 5, 6, 7)) + tune(X, 0, (6, 7), octave=-1, pickup=False),      # (and once more, lower, as it is Claire who has the last word)
         [(E.at(9, 3), .6), (E.at(10), .8), (E.at(11), .82), (E.at(12), 1), (E.at(13), .84), (E.at(13, 3), .56), (X.at(0), .5), (X.at(1), .46), (WORDS, .26)], first=.4, last=2.4)
    # Out of control: from nothing, and a step higher every time he breaks, to the tune's own first note.
    sing([(a, P.midi(n), b - a, 0) for (a, n), (b, _) in zip(UP, UP[1:])], [(STRIKE, .14), (THROWN - .2, .6), (THROWN, .82), (CRACKS[2], .54), (CRACKS[3], .62), (HAUNTS, .67), (RISES, .76), (CRACKS[6], .88), (IMPLODES, .96), (HOLE, .9)],
         first=2.0, last=.3, attack=.12)
    # The hole: the whole tune, at a run.
    sing(tune(I, 0, (0, 1, 2, 3, 4, 5, 6, 7), pickup=False, ends=.95), [(I.at(0), .92), (I.at(1), .74), (I.at(3), .74), (I.at(4), .84), (I.at(6), 1), (SLIP, .84)], first=.2, last=2.2, attack=.12)
    # She slips: one note, high and still, under the man.
    hi.play(out, SLIP - .2, "A5", CLOCK - SLIP + 1.2, [(0, .5), (2, .3), (4, .3), (7, .44)], attack=.6, release=1.6)
    up = [(K.at(0, k), P.midi(n), K.beats(1)) for k, n in enumerate(["D5", "Eb5", "F5", "G5", "A5", "Bb5", "Db6"])]
    sing([(t, n, s, 0) for t, n, s in up], [(CLOCK, .36), (GONE, .95)], first=.6, last=1.6, attack=.12)
    # On his knees: nothing, until he has an idea; it goes up two steps, and the third is not the one it was going to.
    hi.line(out, [(HOPES + .2, P.midi("F5"), LIFTS - HOPES - .2), (LIFTS, P.midi("G5"), NOT_THAT - LIFTS), (NOT_THAT, P.midi("Eb5"), 1.6)],
            [(HOPES + .2, .08), (LIFTS, .4), (LIFTS + .9, .56), (NOT_THAT, .4), (NOT_THAT + 1.6, .1)], attack=.3, overlap=.3, first=1.0, last=1.4)
    # Alone with all of them: up, and up, and it is gone.
    sing([(COPIES, P.midi("D5"), 1.0, 0), (COPIES + 1, P.midi("Eb5"), THINK - COPIES - 1, 0), (THINK, P.midi("G5"), THINKS - THINK, 0), (THINKS, P.midi("Bb5"), QUIET - THINKS - .1, 0)],
         [(COPIES, .1), (COPIES + 1, .4), (THINK - .1, .62), (THINK, .8), (THINKS, .96)], first=.9, last=.4, attack=.12)
    # He goes after her: the tune at its slowest and greatest, and it goes down with the light.
    sing(tune(M, 0, (0, 1, 2, 3)), [(LEAP - 1, .6), (LEAP, 1), (M.at(1), .94), (M.at(2), .8), (M.at(3), .5), (M.at(3, 3), .22)], first=.4, last=3.0)
    # The last of the island: the top half of it, everyone.
    sing(tune(M, 7, (4, 5, 6, 7)), [(M.at(6, 3), .4), (M.at(7), .66), (M.at(8), .8), (M.at(9), 1), (M.at(9, 3), .92), (M.at(10), .8), (M.at(10, 2), .56), (SPACE, .24)], first=1.2, last=4.0)
    return {"violins": out}


def cello_song():
    """A line of their own against the tune; the tune itself, down where he talks; and the motor of the hole."""
    out, motor = blank(), blank()
    c, d = P.Strings("cellos", .3, .2, 17), P.Strings("violas", .3, -.2, 18)

    def own(stretch, first, notes, dyn, first_=1.0, last=1.4):
        line, t = [], stretch.at(first)
        for note, beats in notes:
            line.append((t, P.midi(note), stretch.beats(beats)))
            t += stretch.beats(beats)
        c.line(out, line, dyn, attack=.22, overlap=.32, first=first_, last=last)

    own(A, 0, [("D3", 4), ("F3", 3), ("E3", 1), ("D3", 2), ("G3", 2), ("E3", 2), ("A3", 1.8)], [(0, .3), (A.at(2), .42), (A.at(3), .56), (OFF, .8)], 2.4)
    c.line(out, [(TALKING[0] + .1, P.midi("A3"), 1.8), (TALKING[1], P.midi("D4"), 1.0), (TALKING[1] + 1, P.midi("F4"), .6), (TALKING[2], P.midi("E4"), 1.0), (TALKING[2] + 1, P.midi("C4"), .5), (ALL, P.midi("D4"), 1.75), (ALL + 1.75, P.midi("Bb3"), 1.75)],
           [(TALKING[0], .2), (TALKING[1], .42), (TALKING[2], .56), (ALL, .8), (FEWER, .6), (ONE, .14)], attack=.22, overlap=.32, first=1.0, last=1.4)
    own(D, 2, [("A3", 3), ("F3", .9)], [(D.at(2), .12), (D.at(2, 2), .3), (Q.at(0), .3)], 2.2, .5)
    own(Q, 0, [("D4", 2), ("Bb3", 2), ("G3", 3), ("E3", 1), ("A3", 2), ("D4", 2), ("Bb3", 3), ("D4", 1), ("E4", 2), ("D4", 2)],      # his own answer to the tune, which is all he has
        [(Q.at(0), .3), (Q.at(1), .34), (Q.at(2), .46), (Q.at(3), .44), (Q.at(4), .52), (D.at(3), .32)], .4, .6)
    own(D, 3, [("Bb3", 3), ("A3", 1)], [(D.at(3), .32), (TALK, .2)], .4, 1.6)
    own(E, 4, [("D4", 2), ("F4", 2), ("E4", 3), ("C4", 1), ("Bb3", 3), ("D4", 1), ("E4", 3), ("D4", 1), ("F4", 2), ("A4", 2), ("G4", 3), ("E4", 1), ("D4", 2), ("Bb3", 2), ("C4", 3), ("A3", 1),
               ("G3", 2), ("Bb3", 2), ("E4", 2), ("D4", 2)], [(E.at(4), .22), (E.at(6), .38), (E.at(8), .52), (E.at(10), .68), (E.at(12), .8), (X.at(0), .56)], 1.6, .8)
    own(X, 0, [("F3", 2), ("D3", 2), ("E3", 3), ("G3", 1)], [(X.at(0), .5), (WORDS, .4)], .4, 1.6)
    low, dyn = lift(tune(F, 0, (0, 1, 2, 3), octave=-2), [(WORDS - 1, .4), (F.at(0), .56), (F.at(1), .46), (F.at(2), .58), (F.at(3), .5), (F.at(4), .3)])
    c.line(out, low, dyn, attack=.24, overlap=.34, first=.8, last=2.2)
    own(F, 4, [("F3", 2), ("D3", 2), ("E3", 2), ("G3", 2)], [(F.at(4), .34), (STRIKE, .5)], 1.2, 1.6)
    own(M, 3, [("E3", 4), ("D4", 3), ("Bb3", 1), ("G3", 3), ("A3", 1), ("F3", 2), ("A3", 2), ("Bb3", 2), ("D4", 2), ("C4", 3), ("A3", 1), ("Bb3", 2), ("G3", 2), ("E4", 2), ("D4", 2)],
        [(M.at(3), .2), (M.at(4), .36), (M.at(6), .48), (M.at(8), .7), (M.at(9), .84), (M.at(10), .66), (SPACE, .3)], 2.4, 3.4)
    rng = np.random.default_rng(71)

    def short(who, start, note, v, length=.16):
        who.play(motor, start + human(rng, .004), note, length, v, attack=.03, release=.2)

    fifth = {"D1": ("D3", "A3", "D2"), "G1": ("G2", "D3", "G2"), "Bb1": ("Bb2", "F3", "Bb2"), "A1": ("A2", "E3", "A2"), "Eb1": ("Eb3", "Bb3", "Eb2")}
    roots = [c0[1][0] for c0 in CHORDS if HOLE - .01 <= c0[0] < SLIP - .01]
    upper = [c0[1][2] for c0 in CHORDS if HOLE - .01 <= c0[0] < SLIP - .01]
    for i, a in enumerate(THROWN_BACK):                                        # the tries: short bows, quicker every time, and never to the end of the bar
        b = GOES[i + 1]
        n = max(1, round((b - a) / max(.1, .2 - .012 * i)))
        for k in range(n):
            short(c if k % 2 == 0 else d, a + k * (b - a) / n, (("D3", "A3", "F3", "A3"), ("D3", "Bb3", "F3", "Bb3"), ("G3", "D4", "Bb3", "D4"), ("A3", "E4", "G3", "E4"), ("A3", "E4", "Db4", "G4"))[min(i if i < 4 else 3 + (i > 4), 4)][k % 4],
                  min(.92, .36 + .05 * i + (.14 if k == 0 else 0)), .1)
    for k in range(80):                                                        # he isn't healing: it begins as a pulse, and is at a run by the time he is off the ground
        t = R.at(0, k * .25)
        if k % 2 and t < RISES or t > IMPLODES:
            continue
        root = [q for when, q in CHORDS if when <= t + .08][-1]
        n = (root[1][0], root[1][1], root[2][0], root[1][1])[k // 2 % 4 if t < RISES else k % 4]
        near = min(abs(t - q) for q in CRACKS) < I.beats(.13)
        short(c if k % 4 < 2 else d, t, n, min(.95, .34 + .0058 * k + (.2 if near else .06 if k % 4 == 0 else 0)))
    for bar in range(8):
        level = .52 + .045 * bar
        for k in range(8):
            strong = k in (0, 3, 6)
            short(c, I.at(bar, k * .5), fifth[roots[bar]][2 if k == 0 else 0 if strong else k % 2], min(1, level + (.14 if strong else 0)))
            if bar >= 2:
                short(d, I.at(bar, k * .5 + .25), upper[bar][k % 2], min(1, level - .12))
    for k in range(6):                                                         # and dies away under her as she slips
        short(c, SLIP + k * I.beats(.5), ("D3", "A3")[k % 2], .7 - .1 * k)
    for k in range(18):
        short(c if k % 2 == 0 else d, CLOCK + k * (GONE - CLOCK) / 18, ("D3", "A3", "Bb2", "F3")[k % 4] if k < 9 else ("A2", "E4", "A2", "G3")[k % 4], .32 + .036 * k)
    # On his knees, low down; with his idea they go up as the violins do, and come back without it.
    c.line(out, [(KNEELS + 1.4, P.midi("F3"), 1.0), (COUNTS, P.midi("E3"), 1.1), (DOZES, P.midi("D3"), 1.0), (HOPES, P.midi("D4"), .8), (HOPES + .8, P.midi("F4"), .7), (LIFTS, P.midi("G4"), NOT_THAT - LIFTS),
                 (NOT_THAT, P.midi("Eb4"), SINKS - NOT_THAT), (SINKS, P.midi("D4"), TALKING[0] - SINKS)],
           [(KNEELS + 1.4, .16), (COUNTS, .34), (DOZES, .26), (HOPES, .3), (LIFTS, .5), (NOT_THAT - .3, .58), (NOT_THAT + .4, .36), (TALKING[0], .2)], attack=.24, overlap=.32, first=.7, last=1.0)
    c.line(out, [(HAND, P.midi("F3"), 1.0), (HAND + 1, P.midi("D3"), NOBODY - HAND - 1)], [(HAND, .16), (HAND + .9, .4), (NOBODY, .2)], attack=.3, overlap=.32, first=.8, last=.9)
    t, k = COPIES, 0                                                           # it goes round in his head, faster and faster
    while t < QUIET - .06:
        root = [q for when, q in CHORDS if when <= t + .04][-1]
        near = any(0 <= t - q < .12 for q in (THINK, THINKS))
        short(c if k % 2 == 0 else d, t, (root[1][0], root[2][0], root[1][1], root[2][1])[k % 4], min(.95, .3 + .6 * (t - COPIES) / (QUIET - COPIES) + (.14 if near else 0)), .11)
        t, k = t + float(np.interp(t, [COPIES, THINK, QUIET], [.3, .16, .1])), k + 1
    return {"cello_song": out, "motor": motor}


def horns():
    out = blank()
    h = P.Strings("horns", .25, -.15, 23)

    def chord(start, end, notes, a, b, release=1.0, attack=.5):
        for n in notes:
            h.play(out, start - .08, n, end - start + .16, [(0, a), (end - start, b)], attack=attack, release=release)

    chord(A.at(2, 2), OFF, ["D3", "G3"], .12, .7, .6, 2.5)
    chord(B.at(0), B.at(1), ["D3", "A3", "D4"], .8, .66, .8, .12)
    chord(B.at(1), B.at(2), ["D3", "F3", "Bb3"], .66, .6)
    chord(B.at(2), B.at(2) + 1.2, ["C3", "F3", "A3"], .56, .3, 3.0)
    chord(THROWN_BACK[3], KNEELS, ["A3", "E4"], .14, .66, .7, 1.6)
    chord(ALL, ONE, ["D3", "G3", "Bb3"], .8, .3, 1.4, .2)
    chord(C.at(1), BURST, ["C3", "F3", "A3"], .3, .74, .6, 1.2)
    chord(D.at(0), D.at(1), ["Eb3", "G3", "Bb3"], .84, .5, 2.6, .12)
    chord(E.at(10), E.at(11), ["D3", "G3", "Bb3"], .46, .58, .8, 1.0)
    chord(E.at(11), E.at(12), ["C3", "F3", "A3"], .6, .68)
    chord(E.at(12), E.at(13), ["Eb3", "G3", "Bb3"], .84, .8)
    chord(E.at(13), E.at(13, 3), ["D3", "E3", "A3"], .7, .46, 2.4)
    chord(CRACKS[0], THROWN, ["Eb3", "G3"], .14, .6, .5, 1.0)                    # the light draws in, and gets away from him
    chord(THROWN, CRACKS[2], ["Db3", "G3", "A3"], .88, .34, 1.2, .08)
    chord(RISES, CRACKS[5], ["Eb3", "G3", "Bb3"], .4, .56, .4, .5)
    chord(CRACKS[5], CRACKS[6], ["F3", "A3", "C4"], .6, .66, .4, .15)
    chord(CRACKS[6], CRACKS[7], ["G3", "Bb3", "D4"], .7, .76, .4, .15)
    chord(CRACKS[7], HOLE - .1, ["A3", "Db4", "G4"], .8, .95, .3, .12)
    low = [(t, n - 12, s) for t, n, s, _ in tune(I, 0, (0, 1, 2, 3, 4, 5, 6, 7), pickup=False, ends=.9)]
    h.line(out, low, [(HOLE, .74), (I.at(3), .66), (I.at(6), .92), (SLIP, .7)], attack=.09, overlap=.16, first=.12, last=1.6)
    chord(K.at(1), GONE, ["Db3", "G3", "A3"], .3, .86, .8, 1.0)
    chord(GONE, LEAP, ["D3", "A3"], .7, .6, .8, .1)
    chord(M.at(0), M.at(1), ["D3", "A3", "D4"], .92, .84, .8, .1)
    chord(M.at(1), M.at(2), ["D3", "F3", "Bb3"], .84, .66)
    chord(M.at(2), M.at(2, 2), ["C3", "F3", "A3"], .6, .4, 3.0)
    chord(M.at(7), M.at(8), ["D3", "G3", "Bb3"], .4, .56, .8, 1.6)
    chord(M.at(8), M.at(9), ["C3", "F3", "A3"], .58, .72)
    chord(M.at(9), M.at(10), ["Eb3", "G3", "Bb3"], .9, .84)
    chord(M.at(10), M.at(10, 2), ["D3", "E3", "A3"], .7, .46, 4.0)
    chord(LIFTS - .5, NOT_THAT - .1, ["C3", "G3"], .12, .5, .7, .9)               # his idea
    chord(THINKS, QUIET - .1, ["F3", "Bb3", "Db4"], .92, .94, .3, .06)            # (only at the second one: it is the greater)
    return {"horns": out}


def piano():
    lead, hands = blank(), blank()
    p = P.Piano()
    rng = np.random.default_rng(41)

    def play(out, t, note, ring, v, pan=None):
        p.play(out, max(0.0, t + human(rng)), note, ring, v, pan=pan)

    def broken(stretch, bar, v, thick=8, grow=0.0):
        """The bar's own chord, broken: eighths or sixteenths, the bottom note ringing through it."""
        c = next(c for t, c in reversed(CHORDS) if t <= stretch.at(bar) + .01)
        root = P.midi(c[0]) + 12
        tones = [root, P.midi(c[1][1]), P.midi(c[2][0]), P.midi(c[2][1])]
        order = (0, 1, 2, 3, 2, 3, 1, 2) if thick == 8 else (0, 1, 2, 3, 2, 1, 2, 3, 1, 2, 3, 2, 3, 2, 1, 2)
        step = 4 / thick
        for k in range(thick):
            play(hands, stretch.at(bar, k * step), tones[order[k]], stretch.bar if k == 0 else stretch.beats(1.5 if thick == 8 else 1), v + grow * k / thick + (.06 if k == 0 else 0)
                 + rng.uniform(-.025, .025))

    def low(t, chord, v, ring=4.5):
        n = P.midi(chord[0])
        play(hands, t, n, ring, v)
        play(hands, t, n + 12, ring, v - .05)

    def sing(line, v, double=None):
        for t, n, s, w in line:
            play(lead, t + .01, n, s + (.5 if s < 2 else .9), v + w, .08)
            if double:
                play(lead, t, n - 12, s + (.5 if s < 2 else .9), v + w - double, -.02)

    low(.02, Dm, .5, 7)
    for t, note, v in [(A.at(0, 2), "A4", .36), (A.at(1), "F4", .4), (A.at(1, 2), "D4", .36), (A.at(2), "G4", .44), (A.at(2, 2), "Bb4", .44)]:
        play(lead, t, note, 5, v, .15)
    broken(A, 2, .3, grow=.06)
    broken(A, 3, .38, grow=.2)
    low(OFF, Dm, .8)
    broken(B, 0, .54, 16)
    low(B.at(1), Bb, .7)
    broken(B, 1, .52, 16)
    low(B.at(2), FA, .56, 7)
    # Time has stopped: the tune's own notes, one by one, a long way off. Then it gathers.
    for beat, note, v in [(2, "E5", .38), (3, "C5", .36)]:
        play(lead, B.at(2, beat), note, 6, v, .25)
    # The tries: the tune sets off, and is back at its first note before it has got anywhere; every time it gets less far.
    for i, a in enumerate(THROWN_BACK):
        b = (THROWN_BACK + [KNEELS])[i + 1]
        n = (5, 5, 4, 3, 2, 2, 2, 1, 1, 1, 2)[i]
        for k, note in enumerate(("A4", "F5", "E5", "D5", "C5")[:n]):
            t, v = a + k * (b - a) / n, .46 + .028 * i + (.06 if k == 1 else 0)
            play(lead, t, note, .5 + .5 * (b - a), v, .12)
            play(lead, t, P.midi(note) - 12, .5 + .5 * (b - a), v - .12, -.04)
        if i < 6:
            low(a, (Dm, BbD, GmD, As, As, A7)[i], .5 + .045 * i, 2.5)
    for t, chord, v in [(TALKING[0], Dm9, .46), (TALKING[1], Bb, .46), (TALKING[2], CE, .5), (ALL, Gm, .78)]:
        low(t, chord, v, 5)
    for t, note, v in [(TALKING[0] + .5, "E5", .34), (TALKING[1] + .4, "D5", .36), (TALKING[1] + 1.1, "A4", .34), (TALKING[2] + .3, "E5", .38)]:
        play(lead, t, note, 3, v, .2)
    broken(T, 0, .54, 16, grow=-.26)
    sing(tune(T, 0, (4, 5)), .6, .06)
    play(hands, ONLY - .1, "D2", 8, .32)                                       # and under what he says, one note
    broken(B, 3, .3, grow=.14)
    low(C.at(0), Bb, .56)
    broken(C, 0, .38, grow=.06)
    broken(C, 1, .44, 16, grow=.16)
    low(D.at(0), Eb, .8, 6)
    broken(D, 0, .5, 16, grow=-.14)
    broken(D, 1, .38, grow=-.08)
    broken(D, 2, .32)
    # The one who has seen how it goes, and what it costs: the tune, low and alone, as slowly as he can say it.
    for bar, chord in enumerate([Bb, CG, Dm9, Gm, As]):
        low(Q.at(bar), chord, .42 if bar else .46, 5)
    sing(tune(Q, 0, (0, 1, 2, 3), octave=-1), .42)
    for beat, note, v in [(1, "E5", .34), (2.5, "D5", .3)]:                      # and as he fades, a long way off
        play(lead, Q.at(4, beat), note, 5, v, .25)
    broken(D, 3, .32)
    # The talk: the tune, alone and low; then under everyone.
    sing(tune(E, 0, (0, 1, 2, 3, 4, 5, 6, 7), octave=-1), .56)
    for bar in range(8):
        for b, note, w in sky.ALONE[bar + 2]:
            if bar not in (6, 7):
                play(hands, E.at(bar, b), P.midi(note) + sky.KEY, E.beats(4 - b) + .1, .42 + w)
    broken(E, 6, .4)
    broken(E, 7, .4, grow=.04)
    for bar in range(8, 10):
        broken(E, bar, .42 + .04 * (bar - 8))
    for bar, chord in ((10, Gm), (11, FA), (12, Eb), (13, As)):
        low(E.at(bar), chord, .66 if bar < 12 else .74)
        broken(E, bar, .48 if bar < 13 else .42, 16, grow=0 if bar < 13 else -.1)
    sing(tune(E, 10, (4, 5, 6, 7)), .64, .06)
    low(X.at(0), BbD, .5)
    broken(X, 0, .4, grow=-.04)
    low(X.at(1), A7, .46)
    broken(X, 1, .36, grow=-.06)
    # His last words: only the bottom of the chords, and a note now and then.
    for bar, chord in enumerate([Dm, BbD, GmD, EbD, BbD, As]):
        low(F.at(bar), chord, .44, 5)
    for bar, b, note, v in [(1, 2, "A4", .34), (2, 2, "Bb4", .36), (3, 1, "G4", .36), (3, 3, "Eb4", .34), (4, 2, "F4", .36), (5, 1, "E4", .38)]:
        play(lead, F.at(bar, b), note, 5, v, .15)
    low(CRACKS[0], EbD, .5, 3)
    low(THROWN, A7, .86, 3)
    for t, chord, v in zip(CRACKS[2:], CLIMB[2:], (.56, .6, .7, .74, .8, .86)):
        low(t, chord, v, 3)
    for k in range(R.count * 16):                                              # and from when he is off the ground, all the way up with him
        t = R.at(0, k * .25)
        if RISES - .02 < t < IMPLODES:
            c = [q for when, q in CHORDS if when <= t + .08][-1]
            play(hands, t, (P.midi(c[1][0]) + 12, P.midi(c[1][1]) + 12, P.midi(c[2][0]) + 12, P.midi(c[2][1]) + 12)[k % 4], .5, .4 + .008 * (k - 48) + rng.uniform(-.02, .02))
    for bar, chord in enumerate([Dm, Bb, FA, CG, Gm, FA, Eb, A7]):
        low(I.at(bar), chord, .78 if bar in (0, 6) else .64, I.bar + .3)
    sing(tune(I, 4, (4, 5, 6, 7)), .62, .06)
    low(SLIP, Dm, .66, 7)
    broken(J, 0, .42, grow=-.12)
    broken(K, 0, .36, 16, grow=.1)
    broken(K, 1, .46, 16, grow=.2)
    low(GONE, Dm, .78, 5)
    low(LEAP, Dm, .9, 5)
    broken(M, 0, .54, 16)
    low(M.at(1), Bb, .76)
    broken(M, 1, .52, 16)
    broken(M, 2, .46, 16, grow=-.08)
    broken(M, 3, .36, grow=-.04)
    for bar in (4, 5, 6):
        broken(M, bar, .33 + .04 * (bar - 4))
    for bar, chord in ((7, Gm), (8, FA), (9, Eb), (10, As)):
        low(M.at(bar), chord, .62 + .06 * min(2, bar - 7))
        broken(M, bar, .46 if bar < 10 else .42, 16 if bar < 10 else 8, grow=0 if bar < 10 else -.12)
    sing(tune(M, 7, (4, 5, 6, 7)), .62, .06)
    # Adrift: the tune's first bar and its second, as slowly as it can go and still be a tune; and in the loading fall, the odd note.
    for t, note, v in [(N.at(0, 1.5), "A4", .42), (N.at(0, 3), "F5", .48), (N.at(1, 1), "E5", .43), (N.at(1, 2), "D5", .42), (N.at(1, 3.4), "C5", .42),
                       (N.at(2, 3), "A4", .36), (N.at(3, 2), "F4", .34), (N.at(4, 1), "D4", .32)]:
        play(lead, t, note, 8, v, .15)
    for bar, chord in enumerate([Dm9, BbD, GmD, BbD, Dm]):
        play(hands, N.at(bar), P.midi(chord[1][0]), 5, .36 if bar < 2 else .3)
    # He counts: the tune, an octave down, and it stops a note short of where it was going. He starts awake, has an idea, and hasn't.
    low(KNEELS, Dm9, .5, 5)
    for t, note, v in [(COUNTS - .3, "A3", .4), (COUNTS + .06, "F4", .46), (COUNTS + .72, "E4", .4), (DOZES, "D4", .34)]:
        play(lead, t, note, 2.2, v, -.05)
    low(HOPES, Bb, .5, 3)
    low(LIFTS, CE, .52, 3)
    for k, note in enumerate(("F3", "A3", "D4", "F4", "G3", "C4", "E4", "G4")):
        play(hands, (HOPES if k < 4 else LIFTS) + .375 * (k % 4), note, 1.6, .32 + .02 * k)
    for t, note, v in [(HOPES + .5, "D5", .38), (HOPES + 1.0, "F5", .42), (LIFTS, "G5", .48), (LIFTS + .75, "C6", .5)]:
        play(lead, t, note, 2.4, v, .15)
    for note, v in (("C3", .38), ("Eb4", .4)):
        play(hands, NOT_THAT, note, 4, v)
    play(lead, SINKS, "D4", 4, .32, .05)
    # All the others come up round him, each with the first two notes of it, one on top of another.
    low(ALONE, Dm, .5, 3)
    for k in range(7):
        t = COPIES + .33 * k
        for j, note in enumerate(("A4", "F5") if t < COPIES + .95 else ("Bb4", "G5")):
            play(lead, t + .165 * j, P.midi(note) - (12 if k % 3 == 2 else 0), .8, .36 + .035 * k, (-.4, .35, 0)[k % 3])
    low(THINK, A7, .8, 1.0)
    low(THINKS, BbDb, .94, .7)
    for k in range(int((QUIET - THINK - .1) / .11)):                           # the same two notes, and nothing after them
        play(hands, THINK + .11 * k, "A4" if k % 2 == 0 else ("G5", "Bb5")[THINK + .11 * k >= THINKS], .2, .46 + .022 * k)
    play(hands, KNEES, "D2", 5, .4)
    # And as he was before all this: the same four notes, where they belong, warm; and the fifth never comes.
    play(hands, HAND, "Bb2", 3, .33)
    play(hands, HAND + .36, "F3", 3, .32)
    for t, note, v in [(HAND, "A4", .36), (HAND + .36, "F5", .45), (HAND + 1.08, "E5", .41), (HAND + 1.44, "D5", .37)]:
        play(lead, t, note, 2.4, v, .1)
    return {"piano_lead": lead, "piano_hands": hands}


def ticking():
    """Wood, always in the bar's own eighths: under the build, the talk and the hole. While he speaks it is one tick a beat, a watch."""
    rng = np.random.default_rng(29)
    out, watch, far = blank(), blank(), blank()
    m, k, h, w = P.Struck("marimba", .15, 31), P.Struck("kalimba", .1, 32), P.Struck("vibes", .2, 33), P.Struck("marimba", .05, 34)

    def eighths(stretch, bar, v, thin=False, bright=2600):
        c = next(c for t, c in reversed(CHORDS) if t <= stretch.at(bar) + .01)
        tones = sorted({P.midi(n) + 12 for n in c[2]} | {P.midi(c[1][1]) + 24, P.midi(c[1][0]) + 24})
        tones = (tones + [tones[0] + 12])[:4]
        for e in range(8):
            if thin and e in (1, 4, 6):
                continue
            n, t = tones[sky.ORDER[e]], stretch.at(bar, e * .5) + human(rng)
            u = v(t) + (.06 if e == 0 else 0) + rng.uniform(-.05, .03)
            m.play(out, t, n - 12, u, 2.5, -.35 + .1 * (e % 3), bright)
            if e % 2:
                k.play(out, t + .004, n + (12 if n < 66 else 0), u - .16, 2.5, .35 - .1 * (e % 3), 3200)   # (lower down, the thumb is louder than the note)

    def ramp(a, va, b, vb):
        return lambda t: float(np.interp(t, [a, b], [va, vb]))

    for bar in (1, 2, 3):
        eighths(A, bar, ramp(A.at(1), .2, OFF, .56), bar == 1)
    for i, a in enumerate(THROWN_BACK):
        b = (THROWN_BACK + [KNEELS])[i + 1]
        n = max(2, round((b - a) / max(.1, .2 - .012 * i)))
        for q in range(n):
            m.play(out, a + q * (b - a) / n, ("A4", "F5", "D5", "A5")[q % 4], .3 + .035 * i + (.08 if q == 0 else 0), 1.2, .35 if q % 2 else -.35, 3300)
    for q in range(10):                                                        # a watch, where no time goes by
        w.play(watch, TALKING[0] + .5 * q, "A5" if q % 2 == 0 else "E5", .34 + .01 * q, .5, .12 if q % 2 == 0 else -.12, 7000)
    for q in range(5):
        w.play(watch, LOOKS + q, "A5" if q % 2 == 0 else "E5", .3 - .03 * q, .5, .12 if q % 2 == 0 else -.12, 7000)
    t, step = FEWER, .3                                                        # they go one by one: a note each, lower and nearer together
    for q in range(40):
        if t > ONE - .03:
            break
        k.play(out, t, ("D6", "Bb5", "G5", "F5", "D5", "Bb4", "G4")[min(6, q // 3)], .5 - .008 * q, 2.0, (-.5, .4, .1, -.2, .5)[q % 5], 4200)
        t, step = t + step, max(.055, step * .84)
    for bar in (2, 3):
        eighths(D, bar, ramp(D.at(2), .2, TALK, .36), True)
    for bar in range(14):
        eighths(E, bar, ramp(TALK, .36, WORDS, .58), bar < 4)
    eighths(X, 0, ramp(X.at(0), .5, WORDS, .4), True)
    eighths(X, 1, ramp(X.at(0), .5, WORDS, .4), True)
    eighths(C, 0, ramp(STAB, .3, C.at(1), .42))
    eighths(C, 1, ramp(C.at(1), .42, BURST, .58))
    for s in range(24):
        w.play(watch, F.at(0, s), "A5" if s % 2 == 0 else "E5", float(np.interp(s, [0, 3, 19, 23], [.3, .5, .5, .26])), .5, .12 if s % 2 == 0 else -.12, 7000)
    for s in range(19):                                                        # a watch again, where he has so little left; quicker, once he is off the ground
        t = PANICS + .6 * s if s < 11 else RISES + .3 * (s - 11)
        w.play(watch, t, "A5" if s % 2 == 0 else "E5", .4 + .012 * s, .5, .12 if s % 2 == 0 else -.12, 7000)
    for bar in range(8):
        root = P.midi(CHORDS[[round(t, 2) for t, _ in CHORDS].index(round(I.at(bar), 2))][1][0]) + 36
        while root > 67:
            root -= 12
        for s in range(16):
            m.play(out, I.at(bar, s * .25) + human(rng, .003), root + (0, 7, 12, 7)[s % 4], .36 + .025 * bar + (.09 if s in (0, 6, 12) else 0), 1.2, .35 if s % 2 else -.35, 3300)
    for s in range(12):
        m.play(out, SLIP + s * I.beats(.25), P.midi("D4") + (0, 7, 12, 7)[s % 4], .5 - .03 * s, 1.5, .35 if s % 2 else -.35, 2800)
    for s in range(36):
        n = (("Bb3", "F4", "Bb4", "F4") if s < 18 else ("A3", "E4", "Bb4", "E4"))[s % 4]
        m.play(out, CLOCK + s * (GONE - CLOCK) / 36, n, .3 + .008 * s, 1.2, .35 if s % 2 else -.35, 3300)
    for bar in range(5, 10):
        eighths(M, bar, ramp(M.at(5), .24, M.at(9), .52), bar < 7)
    for t, n, v in [(A.at(0, 3), "A5", .28), (B.at(2, 1.5), "C6", .3), (B.at(2, 3.5), "A5", .3), (TALKING[0], "E6", .3), (TALKING[1], "D6", .3), (TALKING[2], "C6", .3), (ONE, "E6", .3), (B.at(3, 1), "E5", .28), (D.at(1, 2), "A5", .3), (Q.at(0, 2), "A5", .28), (Q.at(2, 2.5), "E6", .28), (Q.at(4), "D6", .32), (Q.at(4, 2), "A5", .28), (D.at(3, 2), "F5", .28), (THROWN + 1.2, "Bb5", .3), (CRACKS[2], "E6", .3), (CRACKS[3], "G5", .3), (SLIP + 2.4, "D6", .32), (M.at(3, 2), "C6", .3), (M.at(4, 2), "A5", .3),
                    (M.at(5, 3), "D6", .3), (N.at(0, 2.2), "D6", .28), (N.at(2, 1), "A5", .28), (N.at(3, 1), "D6", .24)]:
        h.play(far, t, n, v, 9, .3 if P.midi(n) > 81 else -.3, 6000)
    for q, t in enumerate((COUNTS - .8, COUNTS + .2, COUNTS + 1.0, NOT_THAT + .3, NOT_THAT + 1.1, NOT_THAT + 1.9)):       # (it stops while he sleeps)
        w.play(watch, t, "A5" if q % 2 == 0 else "E5", .34, .5, .12 if q % 2 == 0 else -.12, 7000)
    for q in range(8):
        k.play(out, HOPES + .375 * q, ("D5", "F5", "A5", "D6", "C5", "E5", "G5", "C6")[q], .34 + .02 * q, 2.2, (-.4, .1, .4, -.1)[q % 4], 3600)
    for t, n, v in [(KNEELS, "E6", .3), (HAND, "D6", .28), (HAND + 1.08, "A5", .28)]:
        h.play(far, t, n, v, 5, .3, 6000)
    return {"ticking": out, "watch": watch, "vibes": far}


# ----------------------------------------------------------------------
# The air, the crowd and the man
# ----------------------------------------------------------------------

def clouds(spans, source, tone, seed, octave=0, level=0.0):
    """One pad made of many, each a couple of seconds over the next: (from, to, notes, how much)."""
    out = blank()
    for i, (a, b, notes, v) in enumerate(spans):
        a0 = max(0, a - 1.2)
        P.cloud(out, a0, b - a0 + .6, [P.midi(n) + 12 * octave for n in notes], source, v + level, 2.2 if a else 3, 2.6, .6, tone, seed=seed + i, side=.7)
    return out


HANG = ["C4", "E4", "A4"]                                                      # what is left in the air when time stops
AIR = [(0, A.at(2), ["D4", "A4"], .4), (A.at(2), OFF, ["D4", "G4", "A4"], .5), (OFF, B.at(1), ["D4", "F4", "A4", "E5"], .7), (B.at(1), B.at(2), ["D4", "F4", "Bb4"], .68), (B.at(2), GOES[0], HANG, .62), (GOES[0], KNEELS, ["D4", "A4"], .6), (TALKING[0], ALONE, ["D4", "A4"], .5), (ALL, ONE, ["D4", "G4", "Bb4"], .72), (ONE, BACK, ["A4", "E5"], .42), (BACK, STAB, ["C4", "E4", "G4"], .56),
       (STAB, C.at(1), ["D4", "F4", "A4"], .5), (C.at(1), BURST, ["C4", "F4", "A4"], .6), (BURST, D.at(1), ["D4", "G4", "Bb4"], .7), (D.at(1), D.at(2), ["D4", "G4", "A4"], .54), (D.at(2), Q.at(0), ["D4", "F4", "A4"], .44), (Q.at(0), Q.at(1), ["D4", "F4", "A4"], .42), (Q.at(1), Q.at(2), ["C4", "E4", "A4"], .4), (Q.at(2), Q.at(3), ["D4", "E4", "A4"], .46), (Q.at(3), Q.at(4), ["D4", "G4", "A4"], .46), (Q.at(4), D.at(3), ["D4", "E4", "A4"], .54), (D.at(3), TALK, ["D4", "F4", "A4"], .42),
       (TALK, E.at(4), ["D4", "A4"], .36), (E.at(4), E.at(8), ["D4", "F4", "A4"], .44), (E.at(8), E.at(10), ["D4", "G4", "A4"], .54), (E.at(10), E.at(12), ["D4", "F4", "A4"], .62), (E.at(12), E.at(13), ["D4", "G4", "Bb4"], .72),
       (E.at(13), X.at(0), ["D4", "G4", "A4"], .62), (X.at(0), X.at(1), ["D4", "F4", "Bb4"], .56), (X.at(1), WORDS, ["Db4", "E4", "A4"], .5), (WORDS, F.at(3), ["D4", "A4"], .42), (F.at(3), F.at(5), ["Eb4", "G4"], .42), (F.at(5), STRIKE, ["D4", "G4"], .44), (STRIKE, THROWN, ["Eb4", "G4"], .56), (THROWN, CRACKS[2], ["Db4", "G4", "A4"], .72), (CRACKS[2], CRACKS[3], ["D4", "F4", "Bb4"], .5), (CRACKS[3], HAUNTS, ["E4", "G4", "Bb4"], .54), (HAUNTS, RISES, ["F4", "A4", "C5"], .54), (RISES, CRACKS[5], ["Eb4", "G4", "Bb4"], .62), (CRACKS[5], CRACKS[6], ["F4", "A4", "C5"], .66), (CRACKS[6], CRACKS[7], ["F4", "G4", "Bb4", "D5"], .72), (CRACKS[7], HOLE, ["Db4", "E4", "G4", "A4"], .8), (HOLE, I.at(4), ["D4", "F4", "A4"], .58),
       (I.at(4), SLIP, ["D4", "F4", "Bb4"], .6), (SLIP, CLOCK, ["D4", "A4", "E5"], .62), (CLOCK, GONE, ["Db4", "F4", "A4"], .56), (GONE, LEAP, ["D4", "A4"], .62), (LEAP, M.at(2), ["D4", "F4", "A4", "D5"], .74), (M.at(2), M.at(4), ["C4", "E4", "A4"], .6),
       (M.at(4), M.at(6), ["D4", "F4", "A4"], .5), (M.at(6), M.at(8), ["D4", "E4", "A4"], .56), (M.at(8), M.at(9), ["C4", "F4", "A4"], .64), (M.at(9), M.at(10), ["D4", "G4", "Bb4"], .76), (M.at(10), SPACE, ["D4", "G4", "A4"], .66),
       (SPACE, N.at(2), ["D4", "A4", "E5"], .5), (N.at(2), N.at(4), ["D4", "G4", "Bb4"], .44), (N.at(4), FALLING + 1.5, ["D4", "A4"], .4),
       (KNEELS, HOPES, ["D4", "A4"], .46), (HOPES, LIFTS, ["D4", "F4", "A4"], .5), (LIFTS, NOT_THAT, ["C4", "E4", "G4"], .56), (NOT_THAT, TALKING[0], ["C4", "G4"], .4), (ALONE, THINK, ["D4", "A4"], .5),
       (QUIET, HAND, ["D4", "A4"], .44), (HAND, NOBODY, ["D4", "F4", "A4"], .5), (NOBODY, ALL, ["D4", "G4"], .5)]
CROWD = [("ah", [(OFF, B.at(2), ["D3", "F3", "A3"], .74)]), ("oo", [(B.at(2), GOES[0], ["C3", "E3", "A3"], .62), (GOES[0], KNEELS, ["D3", "A3"], .6), (TALKING[0], ALONE, ["D3", "A3"], .46), (BACK, STAB, ["C3", "E3", "G3"], .56)]), ("ah", [(ALL, ONE - .6, ["D3", "G3", "Bb3"], .8), (BURST, D.at(1), ["D3", "G3", "Bb3"], .72)]), ("oo", [(D.at(1), D.at(2), ["D3", "A3"], .46), (Q.at(2), Q.at(4), ["D3", "A3"], .4), (Q.at(4), D.at(3), ["D3", "E3", "A3"], .52)]),
         ("ah", [(E.at(10), E.at(12), ["D3", "F3", "A3"], .58), (E.at(12), E.at(13, 2), ["Eb3", "G3", "Bb3"], .78)]), ("mm", [(WORDS, F.at(3), ["D3", "A3"], .5), (F.at(3), STRIKE, ["Eb3", "G3"], .5)]), ("ah", [(THROWN, CRACKS[2], ["Db3", "G3", "A3"], .76), (CRACKS[5], CRACKS[6], ["F3", "A3", "C4"], .6), (CRACKS[6], CRACKS[7], ["G3", "Bb3", "D4"], .7), (CRACKS[7], HOLE, ["A3", "Db4", "G4"], .84)]), ("oo", [(HAUNTS, RISES, ["D3", "A3"], .5)]),
         ("ah", [(I.at(4), SLIP, ["D3", "G3", "Bb3"], .56)]), ("oo", [(SLIP, CLOCK, ["D3", "A3"], .62)]), ("ah", [(GONE, LEAP, ["D3", "F3", "A3"], .7), (LEAP, M.at(2), ["D3", "F3", "A3"], .88)]), ("oo", [(M.at(2), M.at(5), ["C3", "E3", "A3"], .54), (M.at(5), M.at(7), ["D3", "A3"], .54)]),
         ("oh", [(M.at(7), M.at(9), ["D3", "F3", "A3"], .66)]), ("ah", [(M.at(9), M.at(10, 2), ["Eb3", "G3", "Bb3"], .88)]), ("oo", [(M.at(10, 2), N.at(1), ["D3", "A3"], .6), (N.at(1), FALLING, ["D3", "G3"], .44)])]


def gone_at(when, takes=.45):
    """For what stops all at once: as fast as a room lets it, and no faster."""
    t = np.arange(SCORE_FRAMES) / RATE
    return (np.cos(np.clip((t - when) / takes, 0, 1) * np.pi / 2) ** 2)[:, None].astype(np.float32)


def air():
    return {"air": clouds(AIR, "violins", 2300, 50) + clouds([(a, b, n[:2], v) for a, b, n, v in AIR], "cellos", 1200, 90, -1)}


def crowd():
    out = blank()
    for i, (vowel, spans) in enumerate(CROWD):
        out += clouds(spans, "choir:" + vowel, 2800, 140 + 10 * i)
    out += clouds([(KNEELS, HOPES, ["D3", "A3"], .4), (HOPES, LIFTS, ["D3", "F3", "A3"], .46), (LIFTS, NOT_THAT, ["C3", "E3", "G3"], .54), (NOT_THAT, TALKING[0], ["C3", "G3"], .36)], "choir:oo", 2800, 310)
    all_of_him = clouds([(COPIES + 1.2, THINK, ["D3", "G3", "Bb3"], .56), (THINK, THINKS, ["Db3", "G3", "A3"], .74), (THINKS, QUIET, ["F3", "Bb3", "Db4"], .86)], "choir:ah", 2800, 320)
    out += all_of_him * gone_at(QUIET)
    return {"voices": out}


# The man (voice.py): (when it starts, his line, how hard, how far off). He aches on a note outside the chord and comes home a step down, into it, and stays
# (docs/agents/audio.md, "The wail"; degrees.py checks it). Never over the D5 at the top of the voice in the references.
CALLS = [
    (9.24, [("G4", .32), ("A4", 2.3), ("G4", 1.5)], .34, "far"),
    (17.18, [("A4", .32), ("C5", 2.77), ("Bb4", 1.7)], .92, "near"),                                 # the fire takes them
    (22.38, [("C5", .32), ("D5", 3.0), ("C5", 1.9)], .86, "near"),                                   # time stops while he holds it, and he comes down off it alone
    (late(29.85), [("G4", .32), ("Bb4", 2.75), ("A4", 1.7)], .62, "near"),                                 # one more time; and he is home as the blade goes in
    (BURST + .38, [("Bb4", .32), ("C5", 2.6), ("Bb4", .48), ("A4", 1.9)], .85, "near"),              # the blade
    (Q.at(4) - .3, [("G4", .32), ("Bb4", 2.0), ("A4", 1.25)], .36, "far"),                                   # the notes he went back on, and he is gone
    (late(70.39), [("G4", .32), ("Bb4", 2.3), ("A4", 1.5)], .28, "far"),
    (late(86.48), [("G4", .32), ("A4", 2.2), ("G4", 1.5)], .5, "far"),
    (late(95.91), [("C5", .32), ("D5", 2.6), ("Bb4", .95), ("A4", 1.9)], .92, "near"),                     # it stops here
    (late(107.79), [("G4", .32), ("A4", 2.5), ("G4", 1.5)], .28, "far"),
    (late(115.81), [("F4", .32), ("G4", 2.9), ("F4", 1.6)], .28, "far"),
    (HOLE - 2.42, [("A4", .32), ("Bb4", 2.1), ("A4", 1.7)], .95, "near"),                                # it takes him; and he is done before Claire has seen it
    (SLIP + .48, [("A4", .32), ("C5", 2.6), ("Bb4", .35), ("A4", 1.7)], .92, "near"),                # she slips
    # From here to the end of the island as in the sample the user said was going the right way (December 25, 2026).
    (late(166.62), [("Bb4", 1.0), ("C5", .62), ("Bb4", .3), ("A4", 2.1)], 1, "near"),                      # he goes after her
    (late(174.55), [("F4", .32), ("G4", 2.45), ("F4", 1.0)], .72, "near"),                                 # and from here the island: far apart
    (late(182.75), [("D4", .32), ("E4", 2.2), ("D4", 1.7)], .6, "far"),
    (late(187.05), [("G4", .32), ("A4", 2.3), ("G4", .85), ("F4", 1.6)], .74, "near"),
    (late(194.85), [("Bb4", .32), ("C5", 2.55), ("Bb4", .75), ("A4", 1.7)], .9, "near"),
    (late(202.5), [("C5", .32), ("D5", 2.7), ("C5", .6), ("Bb4", .45), ("A4", 2.3)], 1, "near"),
    (late(209.42), [("G4", .32), ("Bb4", 2.1), ("A4", 1.6)], .4, "far"),
    (late(219.4), [("G4", .32), ("A4", 1.9), ("G4", 1.2)], .28, "far"),
    (late(225.11), [("D4", .32), ("E4", 2.0), ("D4", 1.7)], .22, "far"),
]
# Behind them, one note from nothing and back, so slow that nobody hears it begin: (when, note, seconds, how hard).
SWELLS = [(M.at(3, 1), "A4", 8.5, .5), (M.at(5, 2), "F4", 8.0, .55), (STOP - .6, "A4", 3.8, .5)]


def singer():
    import voice
    return voice.sing(CALLS, SCORE_FRAMES, SWELLS, harmony(), seed=149)            # (so the island's six are sung as they were in that sample)


def harmony():
    return [(t, [c[0]] + c[1] + c[2]) for t, c in CHORDS]


def melody():
    """Whoever has the tune, for degrees.py: [(when, note, seconds)]."""
    had = [(B, 0, (0, 1, 2, 3)), (T, 0, (4, 5)), (Q, 0, (0, 1, 2, 3)), (C, 0, (4, 5)), (D, 0, (6, 7)), (E, 10, (4, 5, 6, 7)), (F, 0, (0, 1, 2, 3)), (I, 0, (0, 1, 2, 3, 4, 5, 6, 7)), (M, 0, (0, 1, 2, 3)), (M, 7, (4, 5, 6, 7))]
    return [q[:3] for stretch, first, bars in had for q in tune(stretch, first, bars, pickup=stretch is not I)] + [(a, P.midi(n), b - a) for (a, n), (b, _) in zip(UP, UP[1:])] + [(SLIP - .2, 81, CLOCK - SLIP + 1.2)]


# ----------------------------------------------------------------------
# Drums: they come in from nothing and go out the same way
# ----------------------------------------------------------------------

def drums():
    import kit
    out, metal = blank(), blank()
    bass, frame, gong = kit.hits("bass_drum"), kit.hits("frame_drum"), kit.hits("gong")
    rng = np.random.default_rng(37)

    def hit(what, t, v, tone, pan=0.0, gain=1.0):
        x = P.lowpass(P.seated(what.render(v), .15), tone, 2) * P.db(-22 * (1 - v)) * gain
        P.put(out, max(0, t + (human(rng, .004) if v < .8 else 0)), x, pan)

    def heart(stretch, bar, v, both=True):
        for b, w in ((0, 0), (.5, -.12)) + (((2, -.05), (2.5, -.16)) if both else ()):
            hit(bass, stretch.at(bar, b), v + w, 260)

    def groove(stretch, bar, v):
        """What the Sky Let Go's, at its fullest."""
        for b, w in ((0, .95), (1.5, .55), (2, .72), (3.5, .58)):
            hit(bass, stretch.at(bar, b), min(1, w * v), 420)
        for b, w in ((.5, .4), (1, .5), (1.75, .42), (2.5, .42), (3, .52), (3.25, .4), (3.75, .46)):
            hit(frame, stretch.at(bar, b), w * v, 1500, .25 if b % 1 else -.25, .8)

    hit(bass, 0, .62, 220)
    heart(A, 1, .4)
    heart(A, 2, .5)
    heart(A, 3, .62)
    groove(B, 0, 1)
    groove(B, 1, .94)
    for b, v in ((0, .76), (1.5, .4), (2, .34)):                                # time stops, and the last beats only fall away
        hit(bass, B.at(2, b), v, 240)
    for i, a in enumerate(THROWN_BACK):                                        # thrown down again, and gone again
        hit(bass, a, min(.92, .56 + .036 * i), 300)
        if i < 7:
            hit(frame, GOES[i + 1], .4 + .03 * i, 1500, .25 if i % 2 else -.25, .8)
    for q in range(4):
        hit(bass, NOBODY + .35 * q, .32 + .07 * q, 220)
    hit(bass, ALL, .94, 420)
    for b, v in ((1.5, .5), (2, .56)):
        hit(bass, T.at(0, b), v, 300)
    heart(B, 3, .36)
    heart(C, 0, .5)
    heart(C, 1, .62)
    for b, v in ((1, .5), (3, .6), (3.5, .62)):
        hit(bass, C.at(1, b), v, 260)
    groove(D, 0, .96)
    heart(D, 1, .5)
    heart(D, 2, .36, False)
    for bar in range(5):
        hit(bass, Q.at(bar), .36 if bar < 4 else .44, 160)
    for bar in range(4, 10):
        heart(E, bar, .36 + .035 * (bar - 4), bar >= 6)
    for bar in (10, 11, 12):
        groove(E, bar, .84 if bar < 12 else 1)
    heart(E, 13, .62)
    heart(X, 0, .48)
    heart(X, 1, .4, False)
    for bar in range(6):
        hit(bass, F.at(bar), .42 if bar else .52, 200)
    for t, v in zip(CRACKS, (.56, .98, .62, .66, .8, .84, .88, .94)):          # every time he breaks
        hit(bass, t, v, 420 if v > .9 else 300)
        if t > RISES - .1:
            hit(frame, t, v - .2, 1600, .2, .85)
    for k in range(6):
        hit(bass, THROWN - .9 + .15 * k, .3 + .06 * k, 220)
    for k in range(40):                                                        # his heart, and it runs away with him
        t = R.at(0, k * .5)
        if t < IMPLODES - .1 and k % 8 in ((0, 1) if t < HAUNTS else (0, 1, 4, 5) if t < RISES else range(8)):
            hit(bass, t, min(.78, .36 + .011 * k + (.06 if k % 2 == 0 else 0)), 260)
    hit(bass, IMPLODES, .9, 300)                                               # and then nothing hits anything until the hole does
    for bar in range(8):                                                       # the hole: three, three, two (and a breath in the drums, not in the music, where Claire doesn't get to finish)
        for k in range(8 if bar else 6):
            v = .6 + .035 * bar if k in (0, 3, 6) else .34 + .035 * bar
            hit(frame, I.at(bar, k * .5), min(.95, v), 1600, .28 if k % 2 else -.28, .85)
        for b, v in ((0, .84), (1.5, .6), (3, .66))[:3 if bar else 2]:
            hit(bass, I.at(bar, b), min(.98, v + .02 * bar), 400)
    hit(bass, SLIP, .9, 300)
    for b, v in ((1.5, .5), (3, .42), (6, .34)):
        hit(bass, SLIP + I.beats(b), v, 220)
    for k in range(12):
        hit(bass, CLOCK + k * (GONE - CLOCK) / 12, .34 + .04 * k, 280)
    hit(bass, GONE, .94, 340)
    hit(bass, GONE + 1.2, .5, 220)
    groove(M, 0, 1.04)
    groove(M, 1, .98)
    heart(M, 2, .6)
    heart(M, 3, .42, False)
    heart(M, 5, .38, False)
    heart(M, 6, .5)
    groove(M, 7, .82)
    groove(M, 8, .92)
    groove(M, 9, 1.04)
    heart(M, 10, .64)
    for bar in range(5):
        hit(bass, N.at(bar), .4 if bar < 2 else .34, 160)
    for t, v in ((OFF, .7), (THROWN, .6), (HOLE, .78), (LEAP, .78)):
        hit(gong, t, v, 1600, 0, .55)
    swell_ = os.path.join(kit.VCSL, "Idiophones", "Struck Idiophones", "Suspended Cymbal 1", "susCymb1_cresc_4s.wav")
    x, rate = kit.orchestra.read(swell_)
    x = P.lowpass(P.seated(P.pitched(x, rate / RATE), .3), 5000, 1)
    x = x * P.db(P.REF - P.loudness(x))
    top = int(np.argmax(np.convolve(np.abs(x).max(axis=1), np.ones(2000) / 2000, "same"))) / RATE
    for t, gain in ((OFF, -6), (KNEELS, -13), (STAB, -16), (BURST, -8), (E.at(12), -8), (THROWN, -9), (HOLE, -6), (GONE, -10), (LEAP, -7), (M.at(9), -5)):
        P.put(metal, t - top, x, .15, P.db(gain))
    for t, gain, begins, ends in ((THINKS, -11, THINK - 1, QUIET), (ALL, -8, NOBODY - .3, ALL + 60)):      # (neither is heard under the hand held out to him)
        one = blank()
        P.put(one, t - top, x, .15, P.db(gain))
        metal += one * gone_at(ends) * (1 - gone_at(begins, .8))
    for t, v in ((HOPES, .3), (THINK, .84), (THINK + .55, .5), (THINKS, .97), (THINKS + .35, .6), (KNEES - .1, .36)):
        hit(bass, t, v, 420 if v > .8 else 220)
    return {"drums": out, "cymbal": metal}


PLAYED = {"piano": piano, "singer": singer, "beds": beds, "violins": violins, "cellos": cello_song, "horns": horns, "ticking": ticking, "air": air, "crowd": crowd,
          "drums": drums}

# bus: (loudness of its loudest ten seconds in LUFS, low cut, high shelf corner and dB, hall, far, width)
DESK = {
    "piano_lead": (-20.6, 80, (4000, .5), .36, .18, 1.0),
    "piano_hands": (-20.8, 30, (2500, -2), .30, .10, 1.2),
    "bed": (-21.6, 55, (2800, -1), .42, .14, 1.15),
    "basses": (-21.0, 28, (900, -5), .14, .0, .9),
    "cello_song": (-22.5, 60, (3000, -1), .44, .14, 1.0),
    "motor": (-25.0, 70, (3000, 0), .28, .06, 1.1),
    "voice": (-17.8, 130, None, .62, .36, 1.0),
    "voice_far": (-27.0, 150, None, .70, .9, 1.0),
    "answer": (-31.0, 150, None, .5, .3, 1.0),
    "voice_glide": (-30.0, 180, (3000, -2), .5, 1.0, 1.3),
    "violins": (-19.6, 150, (3200, -1.5), .50, .24, 1.1),
    "horns": (-23.5, 80, (2200, -1), .55, .22, 1.1),
    "ticking": (-28.0, 150, (3500, 0), .30, .20, 1.2),
    "watch": (-35.0, 200, (5000, 0), .25, .5, 1.0),
    "vibes": (-33.0, 250, (4000, 0), .35, .8, 1.2),
    "air": (-27.0, 140, (2500, 0), .25, .30, 1.2),
    "voices": (-26.5, 130, (3000, 0), .40, .45, 1.25),
    "sub": (-26.0, 24, None, 0, 0, 0),
    "drums": (-23.0, 26, (1800, -1), .30, .16, .9),
    "cymbal": (-29.0, 300, (6000, 0), .35, .15, 1.0),
}
SCORE = desk.Score("how_it_ends", LENGTH, PLAYED, DESK, wordless=[(GOES[0], REWIND)])   # (the user: "no wails during the timelapse of him going back")


def finish(x):
    """Its last chord goes down under the fall, which begins by itself."""
    t = np.arange(len(x)) / RATE
    return x * (np.cos(np.clip((t - FALLING) / (LENGTH - FALLING - .05), 0, 1) * np.pi / 2) ** 2)[:, None]


if __name__ == "__main__":
    SCORE.main(finish)
