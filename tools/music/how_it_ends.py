"""How It Ends: the music of the whole ending, from Sylar's last hit to coming round in the new world, on the films' own clock.
D minor throughout, as is What the Sky Let Go, whose tune it takes apart on the way down and gives back under the title.

    py -3 -I tools/music/how_it_ends.py                     # plays every part (all at once), then mixes
    py -3 -I tools/music/how_it_ends.py --mix               # mixes what was last played
    py -3 -I tools/music/how_it_ends.py --only singer,drums # plays those again, then mixes

Writes build/music-preview/how_it_ends.wav and .mp3. Not in the mod: it waits on the user's ear.

THE CLOCK is seconds from his last hit, with both Peter and Claire there: endgame/UndoneGeometry from 0, LastCutGeometry from 37.2,
ReckoningGeometry's talk from 55.9 and his last words from 102.6, and G(0) = 126.65 for everything from his last line on
(EndGeometry, HoleGeometry, HaltGeometry, DriftGeometry, LoadingGeometry, VolumeGeometry, ThroneGeometry). The times below were
read off the finished films' own sound, to a hundredth. In the game the scenes' lengths change (who came, how long the
island takes, how long the world loads), so this is cut into cues (CUES), each started by its own beat: a cue ends in a hold or a
silence wherever the length can change.

WHERE THERE IS NO MUSIC, on purpose (SILENT):
  stopped time (one sound as it stops, then nothing: the user's own rule); Sylar cracking and Peter getting hold of him;
  Peter's "NO!" as the hole has Claire; the sun being struck and the whole of the loading fall (nobody can say how long that is);
  the strike in the crater; the breath after the Endborn king's order.

The voice is What the Sky Let Go's (voice.py, the tenor m3), and what he does here follows the user's second example, l1-E6pZtW-4 from
3:00 to 4:50, measured: two-note sighs, up a step, held dead still for two seconds, down again over most of a second; twelve
to twenty-five seconds apart; the answer a fifth lower and farther off; each coming back two and a half seconds later; very slow
glides behind them, seconds long; under it a chord that hardly moves and gets 20 dB louder over a hundred seconds. The notes are
our own (his goes up a tone from the fourth; ours goes up a third, from the fifth). Nothing from it is copied, sampled or encoded here.

Recorded instruments only (players.py); the one oscillator is a sine under the basses. VocalSet 1.2, CC BY 4.0: credit it
where this ships.
"""
import os
import sys
from concurrent.futures import ProcessPoolExecutor

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import players as P  # noqa: E402  (first: it puts build/audio-tools on the path)
import numpy as np  # noqa: E402

import what_the_sky_let_go as sky  # noqa: E402

RATE = P.RATE
NAME = "how_it_ends"
PARTS = os.path.join(sky.ROOT, "build", "music-parts", NAME)
PREVIEW = sky.PREVIEW


def G(seconds):
    """A time in the second film (from his last line on), on the whole ending's clock."""
    return 126.65 + seconds


LENGTH = G(178.0)
FRAMES = int(LENGTH * RATE)

# The beats, in seconds.
WAVES, OFF, STOP, BACK, STAB = 12.85, 16.1, 25.15, 29.35, 32.96
FADES, CUT, THRUST, GRIP, BURST, CRACK = 35.8, 37.2, 38.23, 40.15, 42.02, 51.9
TALK, WORDS, STRIKE = 55.93, 102.6, G(0)
THROWN, HOLE, SLIP, CLOCK, BREAK, GONE, LEAP = G(4.2), G(8.0), G(27.29), G(32.77), G(36.2), G(37.18), G(39.6)
SPACE, STRUCK, FALLING, LANDED = G(84.0), G(91.5), G(104.4), G(112.8)
TITLE, THRONE, SAYS, ANSWERS, ORDERED, WAKES = G(115.15), G(145.5), G(150.3), G(154.05), G(159.1), G(160.9)

# Where the music stops dead, and until when: (from, to, how long it takes to go).
SILENT = [(STOP, BACK, .035), (CRACK, TALK - .1, .3), (G(37.75), LEAP - .06, .35), (STRUCK, FALLING, 1.4), (LANDED, TITLE - 1.1, .05),
          (ORDERED, WAKES, .06)]

# The cues, for the game: (name, from, to). Each starts on its own beat.
CUES = [("undone", 0, STOP), ("wound_back", BACK, STAB), ("last_cut", STAB, 46.0), ("is_it_over", 46.0, CRACK), ("every_one_of_them", TALK, WORDS),
        ("last_words", WORDS, STRIKE), ("all_of_you", STRIKE, G(37.75)), ("the_end_of_the_end", LEAP, SPACE), ("adrift", SPACE, STRUCK),
        ("falling", FALLING, LANDED), ("volume_two", TITLE - 1.1, THRONE), ("find_out", THRONE, ORDERED)]


_put = P.put


def put(out, start, x, pan=0.0, gain=1.0):
    """A note that is still ringing when a silence begins is not heard again on its far side."""
    for a, b, fall in SILENT:
        if start < a:
            n = int((a + fall + .4 - start) * RATE)                            # (inside the silence, where nobody hears it go)
            if n < len(x):
                x = x[:n].copy()
                k = min(n, int(.35 * RATE))
                x[-k:] *= np.linspace(1, 0, k, dtype=np.float32)[:, None] if x.ndim > 1 else np.linspace(1, 0, k, dtype=np.float32)
            break
    _put(out, start, x, pan, gain)


P.put = put


def stretches():
    """From the end of each silence to the end of the next, in frames."""
    edges = [0.0] + [b for _, b, _ in SILENT] + [LENGTH]
    return [(int(a * RATE), int(b * RATE)) for a, b in zip(edges, edges[1:])]


def apart(x, effect):
    """An echo or a room, for each stretch by itself."""
    out = np.zeros((FRAMES, 2))
    for i, j in stretches():
        out[i:j] = effect(x[i:j])
    return out


def blank():
    return np.zeros((FRAMES, 2), np.float32)


def human(rng, spread=.006):
    return float(np.clip(rng.normal(0, spread), -2.5 * spread, 2.5 * spread))


# ----------------------------------------------------------------------
# The held chords: (from, basses, cellos, violas), and how hard they lean, by the second
# ----------------------------------------------------------------------

BAR5 = (WORDS - TALK) / 14          # the talk: fourteen bars, about 72 beats a minute
BAR7 = (SLIP - HOLE) / 8            # the hole: eight bars, 100 beats a minute
BAR8 = (SPACE - LEAP) / 11          # the island going in: eleven slow bars of four seconds
BAR11 = 3.78                        # the title: 63 beats a minute


def talk(bar, beat=0.0): return TALK + (bar + beat / 4) * BAR5
def drive(bar, beat=0.0): return HOLE + (bar + beat / 4) * BAR7
def eaten(bar, beat=0.0): return LEAP + (bar + beat / 4) * BAR8
def title(bar, beat=0.0): return TITLE + (bar + beat / 4) * BAR11


# Each stretch is one bow: (its chords, where it ends, how it goes away, its swell).
HELD = [
    # Nobody knows it is over yet; then he has them; then five waves; then he goes off.
    ([(0, "D1", ["D2", "A2"], ["D3", "F3"]), (5.3, "D1", ["D2", "Ab2"], ["D3", "F3"]), (9.2, "D1", ["D2", "A2"], ["Eb3", "G3"]),
      (WAVES, "D1", ["D2", "Bb2"], ["F3", "Ab3"])], OFF, .25,
     [(0, .5), (3, .42), (5.3, .62), (8.5, .42), (11, .46), (WAVES, .58), (OFF, .92)]),
    ([(OFF, "D1", ["D2", "A2"], ["F3", "E4"]), (OFF + 3.017, "D1", ["D2", "Bb2"], ["F3", "D4"]), (OFF + 6.033, "G1", ["G2", "D3"], ["Bb3", "F4"])], STOP + .5, .3,
     [(OFF, .92), (OFF + 2, .78), (OFF + 5, .82), (STOP, 1)]),
    # The other one, behind him; the thrust; the blade in his hands; and it is held back on the chord before home.
    ([(STAB, "D1", ["D2", "Eb2"], ["A2", "Eb3"]), (CUT, "D1", ["D2", "Ab2"], ["F3", "B3"]), (THRUST + .1, "D1", ["D2", "Bb2"], ["G3", "Db4"]),
      (GRIP, "E1", ["E2", "Bb2"], ["G3", "Db4"]), (GRIP + 1, "A1", ["A2", "E3"], ["Bb3", "Db4"])], BURST, .06,
     [(STAB, .72), (STAB + 1, .4), (CUT, .34), (THRUST, .55), (GRIP, .7), (BURST, 1)]),
    ([(47.1, "D1", ["D2", "A2"], ["A3", "F3"]), (50.1, "Bb1", ["Bb2", "F3"], ["A3", "D3"])], CRACK + .4, .5, [(47, .12), (49, .3), (51.5, .34)]),
    # What they have to say to him: one bass note for eight bars, then it walks.
    ([(talk(0), "D1", ["D2", "A2"], ["F3", "E3"]), (talk(2), "D1", ["D2", "Bb2"], ["F3", "A3"]), (talk(4), "D1", ["D2", "Bb2"], ["G3", "D4"]),
      (talk(6), "D1", ["D2", "A2"], ["F3", "E4"]), (talk(8), "Bb1", ["Bb2", "F3"], ["A3", "D4"]), (talk(10), "C2", ["C3", "G3"], ["D4", "E4"]),
      (talk(12), "G1", ["G2", "D3"], ["Bb3", "F4"]), (talk(13), "A1", ["A2", "E3"], ["G3", "D4"])], WORDS, .5,
     [(talk(0), .16), (talk(2), .3), (talk(6), .4), (talk(8), .5), (talk(10), .64), (talk(12), .86), (talk(13.6), .92), (WORDS, .7)]),
    # What he has to say to them.
    ([(WORDS - .2, "D1", ["D2", "Eb2"], ["A2", "D3"]), (WORDS + 12, "D1", ["D2", "Eb2"], ["Ab2", "D3"])], STRIKE - .9, .9,
     [(WORDS, .5), (WORDS + 3, .3), (WORDS + 12, .4), (STRIKE - 1.5, .56)]),
    ([(THROWN, "D1", ["D2", "Ab2"], ["Eb3", "A3"])], HOLE, .2, [(THROWN, .75), (THROWN + 1.3, .45), (HOLE, .95)]),
    ([(drive(0), "D1", ["D2", "A2"], ["D3", "F3"]), (drive(2), "D1", ["D2", "Bb2"], ["D3", "F3"]), (drive(4), "G1", ["G2", "D3"], ["Bb3", "D4"]),
      (drive(5), "C2", ["C3", "G3"], ["Bb3", "E4"]), (drive(6), "Bb1", ["Bb2", "F3"], ["A3", "D4"]), (drive(7), "A1", ["A2", "E3"], ["A3", "Db4"])], SLIP, .12,
     [(drive(0), .9), (drive(1), .55), (drive(3), .6), (drive(5), .74), (drive(7), .88), (SLIP, 1)]),
    ([(CLOCK, "A1", ["A2", "E3"], ["Bb3", "E4"]), (BREAK, "D1", ["D2", "Eb2"], ["Ab2", "D3"])], GONE + .1, .5, [(CLOCK, .45), (BREAK, .95), (GONE, .8)]),
    # The island goes in: two great bars, then hardly anything, and a hundred seconds' worth of growing in thirty.
    ([(eaten(0), "D1", ["D2", "A2"], ["F3", "A3"]), (eaten(1), "Bb1", ["Bb2", "F3"], ["D4", "F4"])], eaten(2), 2.8,
     [(eaten(0), .98), (eaten(1), .86), (eaten(1.6), .7), (eaten(2), .3)]),
    ([(eaten(2.2), "D1", ["D2", "A2"], ["E3", "F3"]), (eaten(4), "D1", ["D2", "Bb2"], ["F3", "A3"]), (eaten(5), "D1", ["D2", "Bb2"], ["G3", "D4"]),
      (eaten(6), "D1", ["D2", "A2"], ["F3", "E4"]), (eaten(7), "Bb1", ["Bb2", "F3"], ["A3", "D4"]), (eaten(8), "C2", ["C3", "G3"], ["D4", "E4"]),
      (eaten(9), "Bb1", ["Bb2", "F3"], ["D4", "F4"]), (eaten(10), "A1", ["A2", "E3"], ["G3", "D4"])], eaten(10.7), 3.0,
     [(eaten(2.2), .1), (eaten(3), .2), (eaten(4), .3), (eaten(5), .4), (eaten(6), .52), (eaten(7), .66), (eaten(8), .82), (eaten(9), .98), (eaten(9.8), .85),
      (eaten(10.3), .5), (eaten(10.8), .2)]),
    ([(FALLING, "D1", ["D2", "A2"], ["D3", "F3"]), (FALLING + 2.4, "D1", ["D2", "Bb2"], ["F3", "Bb3"]), (FALLING + 4.8, "G1", ["G2", "D3"], ["Bb3", "D4"]),
      (FALLING + 7.2, "A1", ["A2", "E3"], ["Db4", "G4"])], LANDED + .2, .2, [(FALLING, .3), (FALLING + 4, .55), (LANDED, 1)]),
    # The title: the tune's own chords, and it ends on the one before home.
    ([(title(1), "Bb1", ["Bb2", "F3"], ["D3", "A3"]), (title(2), "A1", ["A2", "F3"], ["C4", "E4"]), (title(3), "G1", ["G2", "D3"], ["C4", "E4"]),
      (title(4), "G1", ["G2", "D3"], ["Bb3", "D4"]), (title(5), "A1", ["A2", "F3"], ["C4", "E4"]), (title(6), "Eb1", ["Eb2", "Bb2"], ["G3", "D4"]),
      (title(7), "A1", ["A2", "E3"], ["G3", "D4"])], title(7.55), 1.6,
     [(title(1), .16), (title(2), .3), (title(3), .44), (title(4), .7), (title(5), .8), (title(6), .98), (title(7), .8), (title(7.6), .4)]),
    # The king of the Endborn.
    ([(THRONE + .4, "D1", ["D2", "Eb2"], ["Ab2", "D3"]), (SAYS, "D1", ["D2", "Ab2"], ["Eb3", "A3"]), (ANSWERS, "Db1", ["Db2", "Ab2"], ["D3", "A3"]),
      (ANSWERS + 2.4, "D1", ["D2", "Ab2"], ["Eb3", "A3"])], ORDERED + .3, .2,
     [(THRONE, .25), (THRONE + 3, .42), (SAYS, .5), (SAYS + 3, .62), (ANSWERS, .8), (ANSWERS + 1, .6), (ORDERED, 1)]),
]


def beds():
    """The section holding the chords: a note two chords share stays under one bow."""
    bed, low, sub = blank(), blank(), blank()
    s = {"basses": P.Strings("basses", .15, .1, 11), "cellos": P.Strings("cellos", .3, .28, 12), "violas": P.Strings("violas", .35, -.12, 13)}
    for chords, end, release, swell in HELD:
        ts, vs = [q[0] for q in swell], [q[1] for q in swell]
        starts = [c[0] for c in chords] + [end]
        lines = [("basses", [c[1] for c in chords])] + [("cellos", [c[2][v] for c in chords]) for v in range(2)] \
            + [("violas", [c[3][v] for c in chords]) for v in range(2)]
        for name, notes in lines:
            i = 0
            while i < len(notes):
                j = i + 1
                while j < len(notes) and notes[j] == notes[i]:
                    j += 1
                a, b = starts[i], starts[j]
                early = .12 if i else .05
                shape = [(t - a + early, float(np.interp(t, ts, vs))) for t in np.arange(a - early, b + release + .3, .25)]
                hard = np.interp(a, ts, vs) > .7
                s[name].play(low if name == "basses" else bed, a - early, notes[i], b - a + early + (.2 if j < len(notes) else 0), shape,
                             attack=.35 if i else .12 if hard else 1.2, release=.5 if j < len(notes) else release)
                i = j
        for i, c in enumerate(chords):                                       # and a sine under the basses, felt more than heard
            n = P.midi(c[1])
            while n > 33:
                n -= 12
            while n < 24:
                n += 12
            a, b = starts[i], starts[i + 1]
            t = np.arange(int((b - a + .5) * RATE)) / RATE
            env = np.sin(np.clip(t / .15, 0, 1) * np.pi / 2) ** 2 * np.cos(np.clip((t - (b - a)) / min(.4, release + .05), 0, 1) * np.pi / 2) ** 2
            x = np.sin(2 * np.pi * P.hz(n) * t) * env * .1 * 10 ** (-20 * (1 - np.interp(t + a, ts, vs)) / 20)
            P.put(sub, a, np.stack([x, x], axis=1).astype(np.float32))
    return {"bed": bed, "basses": low, "sub": sub}


# ----------------------------------------------------------------------
# The tunes
# ----------------------------------------------------------------------

def violins():
    """The tune whenever it is everyone's; the climbs; and one note nobody lets go of while she falls."""
    out = blank()
    hi, mid = P.Strings("violins", .4, -.25, 19), P.Strings("violas", .35, 0, 20)

    def sing(notes, dyn, below=True, first=.3, last=1.2, attack=.16):
        hi.line(out, [(t, P.midi(n), s) for t, n, s in notes], dyn, attack=attack, overlap=.24, first=first, last=last)
        if below:
            mid.line(out, [(t, P.midi(n) - 12, s) for t, n, s in notes], [(t, v * .9) for t, v in dyn], attack=attack, overlap=.26, first=first, last=last)

    def run(start, beat, notes):
        out_, t = [], start
        for note, beats in notes:
            out_.append((t, note, beats * beat))
            t += beats * beat
        return out_

    # Five waves, a step higher each; and he goes off, and it is the tune, slowly.
    sing(run(WAVES, .65, [("D5", 1), ("Eb5", 1), ("F5", 1), ("G5", 1), ("Ab5", 1)]), [(WAVES, .4), (OFF, .88)], last=.2)
    slow = run(OFF, .754, [("F5", 2), ("E5", 1), ("D5", 1), ("C5", 3), ("A4", 1), ("A5", 1.5), ("Bb5", .5), ("G5", 1), ("F5", 1.6)])
    sing(slow, [(OFF, .95), (OFF + 2, .8), (OFF + 5, .78), (OFF + 6, .95), (STOP, 1)], first=.12)
    # The last cut: up by thirds, to nowhere.
    hi.play(out, STAB + .05, "D6", FADES - STAB + 1, [(0, .34), (2, .2), (4, .1)], attack=.05, release=1.2)
    sing(run(THRUST, .6317, [("Bb4", 1), ("Db5", 1), ("E5", 1), ("G5", 1), ("Bb5", 1), ("Db6", 1)]), [(THRUST, .4), (GRIP, .62), (BURST, 1)], last=.06)
    hi.play(out, BURST + .1, "A5", 2.6, [(0, .22), (3, .12)], attack=.8, release=1.6)
    # The talk: only when it has gone on long enough.
    sing(run(talk(8), BAR5 / 4, [("A4", 2), ("D5", 2), ("C5", 3), ("A4", 1), ("G4", 2), ("C5", 2), ("E5", 3), ("C5", 1), ("F5", 2), ("D5", 2), ("E5", 2), ("D5", 1.8)]),
         [(talk(8), .25), (talk(10), .45), (talk(12), .82), (talk(13.5), .9), (WORDS, .5)], first=1.2, last=.7)
    # The hole.
    sing(run(THROWN + 1.4, .4, [("A4", 1), ("Bb4", 1), ("C5", 1), ("D5", 1), ("Eb5", 1)]) + [(THROWN + 3.4, "E5", .4)], [(THROWN + 1.4, .3), (HOLE, .9)], last=.08)
    sing(run(drive(2), BAR7 / 4, [("A4", 4), ("D5", 4), ("Bb4", 2), ("D5", 2), ("C5", 2), ("E5", 2), ("F5", 2), ("A5", 2), ("G5", 2), ("E5", 2)]),
         [(drive(2), .4), (drive(4), .6), (drive(6), .85), (SLIP, 1)], last=.15)
    hi.play(out, SLIP + .1, "A5", CLOCK - SLIP + .2, [(0, .34), (2, .2), (4, .26), (6, .4)], attack=.5, release=.3)
    sing(run(CLOCK, .49, [("D5", 1), ("Eb5", 1), ("E5", 1), ("F5", 1), ("Gb5", 1), ("G5", 1), ("Ab5", 1)]), [(CLOCK, .35), (BREAK, 1)], last=.1, attack=.08)
    # He goes after her: the tune, as high as it ever is.
    beat = BAR8 / 4
    sing(run(eaten(0), beat, [("F5", 2), ("E5", 1), ("D5", 1), ("Bb5", 1.5), ("A5", .5), ("F5", 2)]), [(eaten(0), 1), (eaten(1), .9), (eaten(1.6), .75), (eaten(2), .25)],
         first=.1, last=2.4)
    sing(run(eaten(6), beat, [("A4", 2), ("C5", 2), ("D5", 3), ("C5", 1), ("E5", 2), ("G5", 2), ("F5", 1), ("A5", 2), ("G5", .5), ("F5", .5), ("E5", 2.4)]),
         [(eaten(6), .3), (eaten(7), .5), (eaten(8), .75), (eaten(9), 1), (eaten(9.8), .85), (eaten(10.5), .25)], first=1.6, last=2.4)
    # Falling: a scale with no top.
    climb = ["D5", "E5", "F5", "G5", "A5", "Bb5", "C6", "Db6", "D6", "E6", "F6", "G6", "A6", "Bb6"]
    hi.line(out, [(FALLING + .6 * k, P.midi(n), .6) for k, n in enumerate(climb)], [(FALLING, .2), (FALLING + 5, .6), (LANDED, .95)], attack=.1, overlap=.2, first=.6, last=.05)
    # The title, from its second half: the tune (it is written a minor third up in What the Sky Let Go).
    second = [(title(bar, b), P.midi(n) + sky.KEY, ln * BAR11 / 4) for bar, b, n, ln, _ in sky.TUNE if bar >= 4 or (bar == 3 and b == 3)]
    second[-1] = (second[-1][0], second[-1][1], 2.4 * BAR11 / 4)
    sing(second, [(title(3, 3), .5), (title(4), .72), (title(5), .74), (title(6), 1), (title(7), .8), (title(7.6), .4)], first=.35, last=1.6)
    return {"violins": out}


def cello_song():
    """A line of their own under what is said, and the motor of the two chases, in short bows."""
    out, motor = blank(), blank()
    c, d = P.Strings("cellos", .3, .2, 17), P.Strings("violas", .3, -.2, 18)
    beat = BAR5 / 4
    line, t = [], talk(4)
    for note, beats in [("D4", 2), ("F4", 2), ("C4", 3), ("D4", 1), ("A3", 3), ("C4", 1), ("D4", 3), ("E4", 1), ("F4", 2), ("A4", 2), ("G4", 3), ("F4", 1), ("G4", 2),
                        ("E4", 2), ("C4", 3), ("D4", 1), ("Bb3", 2), ("D4", 2), ("E4", 2), ("D4", 1.8)]:
        line.append((t, P.midi(note), beats * beat))
        t += beats * beat
    c.line(out, line, [(talk(4), .3), (talk(6), .42), (talk(8), .55), (talk(10), .62), (talk(12), .85), (WORDS, .6)], attack=.2, overlap=.3, first=.9, last=.8)
    rng = np.random.default_rng(71)

    def short(who, start, note, v, length=.13):
        who.play(motor, start + human(rng, .004), note, length, v, attack=.025, release=.14)

    # The waves: eighths, getting harder.
    for k in range(20):
        t = OFF - (20 - k) * .325
        short(c, t, ("D3", "A2", "D3", "Eb3")[k % 4], .4 + .024 * k + (.1 if k % 2 == 0 else 0))
    # The hole: three, three and two.
    roots = ["D", "D", "D", "D", "G", "C", "Bb", "A"]
    fifth = {"D": ("D3", "A3", "D2"), "G": ("G2", "D3", "G2"), "C": ("C3", "G3", "C3"), "Bb": ("Bb2", "F3", "Bb2"), "A": ("A2", "E3", "A2")}
    upper = [("F3", "A3")] * 2 + [("F3", "Bb3")] * 2 + [("Bb3", "D4"), ("Bb3", "E4"), ("A3", "D4"), ("A3", "Db4")]
    for bar in range(8):
        lift = .5 + .05 * bar
        for k in range(8):
            strong = k in (0, 3, 6)
            short(c, drive(bar, k * .5), fifth[roots[bar]][2 if k == 0 else 0 if strong else k % 2], min(1, lift + (.16 if strong else 0)))
            if bar >= 2:
                short(d, drive(bar, k * .5 + .25), upper[bar][k % 2], min(1, lift - .1))
    for k in range(int((BREAK - CLOCK) / .245)):                              # time nearly stops for her
        short(c if k % 2 == 0 else d, CLOCK + k * .245, ("A2", "E4", "Bb2", "E4")[k % 4], min(1, .42 + .04 * k))
    for k in range(28):                                                       # falling
        lift = .32 + .024 * k
        note = [("D3", "A3", "F3", "A3"), ("D3", "Bb3", "F3", "Bb3"), ("G3", "D4", "Bb3", "D4"), ("A3", "E4", "Db4", "G4")][min(3, k // 8)][k % 4]
        short(c if k % 2 == 0 else d, FALLING + k * .3, note, lift + (.1 if k % 4 == 0 else 0))
    # The king's two notes, a half step apart, and the step he takes down from them.
    k = P.Strings("cellos", .25, .1, 27)
    for start, v in [(THRONE + 1.5, .42), (THRONE + 5.1, .5), (ANSWERS + .15, .85), (ANSWERS + 2.55, .92)]:
        for at, note, s in [(0, "D2", 1.2), (1.2, "Eb2", .6), (1.8, "Ab2" if start < ANSWERS + 1 else "A2", 1.5 if start < ANSWERS + 2 else 1)]:
            k.play(out, start + at, note, s, v, attack=.09, release=.25)
            k.play(out, start + at, P.midi(note) + 12, s, v - .12, attack=.09, release=.25)
    return {"cello_song": out, "motor": motor}


def horns():
    out = blank()
    h = P.Strings("horns", .25, -.15, 23)

    def chord(start, end, notes, a, b, release=.6, attack=.3):
        for n in notes:
            h.play(out, start, n, end - start, [(0, a), (end - start, b)], attack=attack, release=release)

    chord(5.3, 8.0, ["D3", "Ab3"], .6, .2, 1.2, .05)
    chord(WAVES, OFF, ["D3", "Ab3"], .3, .85, .1)
    chord(OFF, OFF + 3, ["D3", "A3", "F4"], .85, .7, .5, .06)
    chord(OFF + 3, OFF + 6, ["D3", "Bb3", "F4"], .7, .72, .5)
    chord(OFF + 6, STOP + .3, ["D3", "Bb3", "D4"], .75, .95, .2)
    chord(STAB, STAB + 1.2, ["D3", "Eb3"], .8, .3, 1, .04)
    chord(GRIP, BURST, ["Bb2", "E3", "Bb3"], .4, .95, .05)
    chord(talk(12), talk(13), ["D3", "G3", "Bb3"], .5, .66)
    chord(talk(13), WORDS, ["E3", "A3", "D4"], .66, .6, .6)
    chord(THROWN, THROWN + 1.5, ["D3", "Ab3"], .9, .4, 1, .04)
    chord(HOLE, drive(1), ["D3", "A3", "D4"], .95, .5, .4, .04)
    beat, t = BAR7 / 4, drive(2)
    theme = []
    for note, beats in [("F3", 4), ("A3", 4), ("Bb3", 2), ("D4", 2), ("C4", 4), ("D4", 2), ("F4", 2), ("E4", 4)]:   # the drive's own long tune
        theme.append((t, P.midi(note), beats * beat))
        t += beats * beat
    h.line(out, theme, [(drive(2), .6), (drive(4), .74), (drive(6), .92), (SLIP, 1)], attack=.08, overlap=.12, first=.1, last=.15)
    chord(BREAK, GONE + .2, ["D3", "Eb3", "Ab3"], .95, .7, .5, .03)
    chord(eaten(0), eaten(1), ["D3", "A3", "D4"], .95, .8, .5, .05)
    chord(eaten(1), eaten(1.8), ["D3", "F3", "Bb3"], .85, .5, 2)
    chord(eaten(7), eaten(8), ["D3", "F3", "Bb3"], .35, .55, .5, .8)
    chord(eaten(8), eaten(9), ["E3", "G3", "C4"], .55, .8, .5)
    chord(eaten(9), eaten(10), ["F3", "Bb3", "D4"], .92, .8, .6)
    chord(eaten(10), eaten(10.5), ["E3", "A3", "D4"], .6, .3, 2)
    chord(FALLING + 4.8, LANDED, ["D3", "G3", "Bb3"], .3, .95, .05, 1.5)
    chord(title(4), title(5), ["D3", "G3", "Bb3"], .5, .6)
    chord(title(5), title(6), ["C3", "F3", "A3"], .6, .68)
    chord(title(6), title(7), ["Eb3", "G3", "Bb3"], .85, .85)
    chord(title(7), title(7.5), ["D3", "E3", "A3"], .7, .4, 1.5)
    chord(ANSWERS, ANSWERS + 1.8, ["Db3", "Ab3"], .9, .45, .6, .04)
    chord(ANSWERS + 2.4, ORDERED + .3, ["D3", "Ab3", "Eb4"], .35, 1, .1)
    return {"horns": out}


def piano():
    lead, hands = blank(), blank()
    p = P.Piano()
    rng = np.random.default_rng(41)

    def play(out, t, note, ring, v, pan=None):
        p.play(out, t + human(rng), note, ring, v, pan=pan)

    play(hands, .02, "D2", 6, .6)
    play(hands, .02, "D1", 6, .55)
    for t, v in ((OFF, .8), (OFF + 3.017, .62), (OFF + 6.033, .7)):
        for n in ("D1", "D2") if t < OFF + 6 else ("G1", "G2"):
            play(hands, t, n, 3, v)
    play(hands, BURST + .06, "D1", 4.5, .62)
    play(hands, BURST + .06, "A2", 4.5, .4)
    # Is it over? The tune, alone and low, and he doesn't let it finish.
    for t, note, s, v in [(46.35, "A3", .9, .42), (47.1, "F4", 1.7, .56), (48.6, "E4", .9, .5), (49.35, "D4", .9, .47), (50.1, "C4", 2, .5), (51.45, "A3", 2, .4)]:
        play(lead, t, note, s, v, .08)
    for t, note, v in [(47.1, "D2", .42), (47.85, "A2", .36), (48.6, "F3", .38), (49.35, "A2", .33), (50.1, "Bb1", .43), (50.85, "F2", .37), (51.45, "D3", .36)]:
        play(hands, t, note, 3, v)
    # The talk: a few notes between what is said.
    for bar, b, note, v in [(0, 2, "A4", .42), (0, 3, "F4", .38), (1, 0, "E4", .42), (2, 1, "A4", .42), (2, 3, "Bb4", .4), (3, 0, "F4", .42), (4, 0, "D5", .44), (5, 2, "Bb4", .42),
                            (6, 0, "A4", .46), (6, 2, "C5", .44), (7, 0, "A4", .44)]:
        play(lead, talk(bar, b), note, 4, v, .1)
    low = ["D2", None, "D2", None, "D2", None, "D2", "D2", "Bb1", "Bb1", "C2", "C2", "G1", "A1"]
    for bar, n in enumerate(low):
        if n:
            play(hands, talk(bar), n, BAR5 + .2, .4 + .022 * bar)
            play(hands, talk(bar), P.midi(n) - 12 if P.midi(n) > 33 else P.midi(n) + 12, BAR5 + .2, .34 + .022 * bar)
    # His last words: the tune again, bent, in half steps, at the bottom.
    for t, note, s, v in [(2.4, "A2", .9, .46), (3.2, "F3", 2.2, .54), (5.2, "E3", .9, .48), (6, "Eb3", 3, .5), (12.4, "A2", .9, .48), (13.2, "F3", 2.2, .56), (15.2, "Eb3", .9, .5),
                          (16, "D3", 2.2, .52), (18.6, "Ab2", 4, .5), (20.6, "D1", 4, .55)]:
        play(hands, WORDS + t, note, s, v, -.1)
    for t, v in ((THROWN, .85), (HOLE, .9), (GONE, .85), (LEAP, .95), (eaten(1), .8)):
        root = 34 if t == eaten(1) else 26
        play(hands, t, root, 4, v)
        play(hands, t, root + 12, 4, v - .08)
    play(lead, SLIP + .05, "A5", 5, .5, .2)
    play(lead, SLIP + .05, "D5", 5, .46, .1)
    # The island: one note a bar, then broken chords, more and more of them.
    for bar, note, v in [(2, "A4", .44), (3, "F4", .42), (4, "A4", .46), (5, "D5", .48)]:
        play(lead, eaten(bar, 1), note, 4.5, v, .1)
        play(hands, eaten(bar), "D2", 4.2, .42)
    tones = {6: "D2 A2 F3 E4", 7: "Bb1 F2 D3 A3", 8: "C2 G2 E3 D4", 9: "Bb1 F2 D3 F4", 10: "A1 E2 D3 G3"}
    for bar, names in tones.items():
        names = names.split()
        for k in range(8 if bar < 10 else 5):
            play(hands, eaten(bar, k * .5), names[(0, 1, 2, 3, 2, 3, 1, 2)[k]], 1.8 if k else BAR8, .42 + .07 * (min(bar, 9) - 6) - (.2 + .02 * k if bar == 10 else 0) + (.06 if k == 0 else 0))
    # Adrift: three notes of the tune. The fourth never comes.
    for t, note, v in [(1.0, "A4", .44), (3.0, "F5", .5), (5.1, "E5", .44)]:
        play(lead, SPACE + t, note, 7, v, .15)
    # The title: the tune alone with its own left hand, then in octaves over everyone.
    for bar, b, note, length, w in sky.TUNE:
        t, n = title(bar, b) + (.012 if b == 0 else 0), P.midi(note) + sky.KEY
        ring = length * BAR11 / 4 + (.5 if length < 2 else .9)
        if bar < 3 or (bar == 3 and b < 3):
            play(lead, t, n - 12, ring, .6 + w, .08)
        else:
            play(lead, t, n, ring, .7 + w, .08)
            play(lead, t - .008, n - 12, ring, .62 + w, -.02)
    for bar in range(4):
        for b, note, w in sky.ALONE[bar + 2]:
            play(hands, title(bar, b), P.midi(note) + sky.KEY, (4 - b) * BAR11 / 4 + .1, .47 + w)
    for bar in range(4, 8):
        low = P.midi(sky.LOW[bar + 26]) + sky.KEY
        play(hands, title(bar), low, BAR11, .7)
        play(hands, title(bar), low + 12, BAR11, .66)
        if bar < 7:
            names = sky.ROLL[bar + 26].split()
            for k in range(16):
                play(hands, title(bar, k * .25), P.midi(names[(0, 1, 2, 3, 2, 1, 2, 3, 0, 1, 2, 3, 2, 3, 2, 1)[k]]) + sky.KEY, BAR11 / 4, .46 + (.05 if k % 4 == 0 else 0) + rng.uniform(-.03, .03))
    for t, v in ((THRONE + .5, .5), (SAYS, .6), (ANSWERS, .85), (ANSWERS + 2.4, .75)):
        play(hands, t, "D1", 5, v)
    return {"piano_lead": lead, "piano_hands": hands}


def ticking():
    """Wood. In the talk it is only time going by; while he speaks it is a watch (he mended them once), and it stops when he does."""
    rng = np.random.default_rng(29)
    out, watch, far = blank(), blank(), blank()
    m, k, h, w = P.Struck("marimba", .15, 31), P.Struck("kalimba", .1, 32), P.Struck("vibes", .2, 33), P.Struck("marimba", .05, 34)
    tones = [("D4", "A4", "E5", "F5")] * 2 + [("D4", "Bb4", "D5", "F5")] * 2 + [("D4", "G4", "Bb4", "D5")] * 2 + [("D4", "A4", "E5", "F5")] * 2 \
        + [("D4", "F4", "A4", "D5")] * 2 + [("E4", "G4", "C5", "D5")] * 2 + [("D4", "G4", "Bb4", "F5"), ("E4", "G4", "A4", "D5")]
    for bar in range(2, 14):
        for e in range(8):
            if bar < 6 and e in (1, 4, 6):
                continue
            n, v = tones[bar][sky.ORDER[e]], .36 + .02 * bar + (.07 if e == 0 else 0) + rng.uniform(-.06, .04)
            t = talk(bar, e * .5) + human(rng)
            m.play(out, t, P.midi(n) - 12, v, 2.5, -.35 + .1 * (e % 3), 2600)
            if e % 2 == 1 or bar >= 8:
                k.play(out, t + .004, P.midi(n) + (12 if P.midi(n) < 66 else 0), v - .16, 2.5, .35 - .1 * (e % 3), 3200)      # (lower down, the thumb is louder than the note)
    for s in range(23):                                                        # the watch: one a second, until it doesn't
        w.play(watch, WORDS + .4 + s, "A5" if s % 2 == 0 else "E5", .5, .5, .12 if s % 2 == 0 else -.12, 7000)
    for s in range(18):                                                        # the waves; the clock she needs; the fall
        m.play(out, OFF - (18 - s) * .325, ("D4", "A4", "Eb4", "A4")[s % 4], .4 + .02 * s, 1.5, .3 if s % 2 else -.3, 3000)
    for s in range(int((BREAK - CLOCK) / .1225)):
        m.play(out, CLOCK + s * .1225, ("D5", "A4", "Eb5", "A4")[s % 4], .45 + .012 * s, 1, .3 if s % 2 else -.3, 5000)
    for bar in range(8):
        for s in range(16):
            n = P.midi({"D": "D4", "G": "G4", "C": "C4", "Bb": "Bb3", "A": "A3"}[["D", "D", "D", "D", "G", "C", "Bb", "A"][bar]]) + (0, 7, 12, 7)[s % 4]
            m.play(out, drive(bar, s * .25) + human(rng, .003), n, .36 + .03 * bar + (.1 if s in (0, 6, 12) else 0), 1.2, .35 if s % 2 else -.35, 3500)
    for s in range(56):
        m.play(out, FALLING + s * .15, ("D4", "A4", "F4", "D5")[s % 4] if s < 32 else ("G4", "D5", "Bb4", "F5")[s % 4], .3 + .008 * s, 1, .35 if s % 2 else -.35, 4000)
    for bar in (2, 3):
        names = sky.TICK[bar + 10].split()
        for e in range(8):
            n = P.midi(names[sky.ORDER[e]]) + sky.KEY
            m.play(out, title(bar, e * .5) + human(rng), n - 12, .46 + rng.uniform(-.05, .05), 2.5, -.3, 2600)
            if e % 2:
                k.play(out, title(bar, e * .5) + .004, n, .34, 2.5, .3, 3200)
    # He comes apart, the other one: seven notes on their way down. And stars.
    for s, n in enumerate(["D6", "A5", "F5", "E5", "D5", "A4", "F4"]):
        h.play(far, FADES + s * .19, n, .46 - .025 * s, 6, .3 - .1 * s, 6000)
    for t, n, v in [(SLIP + 2.4, "D6", .34), (SPACE + 2.0, "A5", .3), (SPACE + 6.2, "D6", .28), (eaten(3, 2), "E5", .3), (eaten(4, 2), "A5", .3), (title(0, 1.5), "F5", .28)]:
        h.play(far, t, n, v, 8, .3 if P.midi(n) > 84 else -.3, 6000)
    return {"ticking": out, "watch": watch, "vibes": far}


# ----------------------------------------------------------------------
# The air, the crowd and the man
# ----------------------------------------------------------------------

# (from, to, notes, how much, how slowly it comes, how it goes)
AIR = [(0, STOP, ["D4", "A4"], .4, 2, .3), (WAVES - 3, OFF, ["Eb4", "Ab4", "D5"], .5, 3, .2), (OFF, STOP + .4, ["D4", "F4", "A4", "E5"], .72, .4, .3),
       (STAB, BURST, ["D4", "Eb4"], .4, .3, .1), (BURST, 46.5, ["D4", "A4", "E5"], .42, .5, 2.4), (46.5, CRACK + .4, ["D4", "F4"], .3, 1.5, .5),
       (TALK, talk(4), ["D4", "A4"], .34, 3, 2), (talk(4), talk(8), ["D4", "G4", "A4"], .4, 2, 2), (talk(8), talk(10), ["D4", "F4", "A4"], .5, 1.6, 1.6),
       (talk(10), talk(12), ["D4", "E4", "G4"], .56, 1.6, 1.6), (talk(12), WORDS, ["D4", "F4", "Bb4"], .62, 1.2, 1), (WORDS, STRIKE - .5, ["D4", "Eb4", "Ab4"], .3, 3, 1),
       (THROWN, HOLE, ["Eb4", "Ab4", "D5"], .6, .4, .3), (HOLE, SLIP, ["D4", "A4"], .5, .3, .8), (SLIP, CLOCK, ["D4", "A4", "E5"], .5, .5, .6), (CLOCK, GONE, ["Bb4", "E5"], .5, 1, .4),
       (eaten(0), eaten(2), ["D4", "F4", "A4", "D5"], .75, .2, 3), (eaten(2), eaten(5), ["D4", "A4", "E5"], .42, 3, 3), (eaten(5), eaten(7), ["D4", "G4", "A4"], .5, 3, 2.5),
       (eaten(7), eaten(9), ["D4", "E4", "A4"], .6, 2.5, 2), (eaten(9), eaten(10.3), ["D4", "F4", "A4", "D5"], .74, 1.5, 3), (SPACE - 1, STRUCK - 1.2, ["D4", "A4"], .3, 2, 2),
       (FALLING, LANDED, ["D4", "A4", "D5"], .55, 3, .1), (title(0) - .65, title(2), ["D4", "A4"], .3, 2.5, 2), (title(2), title(4), ["C4", "F4", "A4"], .42, 2, 1.6),
       (title(4), title(6), ["D4", "F4", "A4"], .6, 1.4, 1.4), (title(6), title(7.4), ["D4", "G4", "Bb4"], .74, .8, 2), (THRONE, ANSWERS, ["Eb4", "A4"], .4, 2.5, .6),
       (ANSWERS, ORDERED, ["D4", "Ab4", "Db5"], .56, .3, .1)]

# People, but nobody in particular: (from, to, notes, vowel, how much, attack, release).
CROWD = [(OFF, STOP + .4, ["D3", "F3", "A3"], "ah", .8, .3, .3), (WORDS, STRIKE - .6, ["D3", "Eb3"], "mm", .55, 4, .8), (THROWN, HOLE, ["D3", "Ab3"], "ah", .6, 1.5, .3),
         (drive(4), SLIP, ["D3", "G3", "Bb3"], "ah", .55, 3, .3), (eaten(0), eaten(2), ["D3", "F3", "A3"], "ah", .9, .3, 3), (eaten(4), eaten(7), ["D3", "A3"], "oo", .5, 4, 3),
         (eaten(7), eaten(9), ["D3", "F3", "A3"], "oh", .65, 3, 2), (eaten(9), eaten(10.4), ["D3", "F3", "Bb3"], "ah", .9, 1.2, 3), (FALLING + 3, LANDED, ["D3", "G3", "Bb3"], "ah", .7, 4, .1),
         (title(4), title(6), ["D3", "G3", "Bb3"], "ah", .6, 1.4, 1.4), (title(6), title(7.5), ["Eb3", "G3", "Bb3"], "ah", .8, .6, 1.8), (THRONE + .5, ANSWERS, ["D3", "Eb3"], "uh", .6, 3, .4),
         (ANSWERS, ORDERED + .2, ["Db3", "D3", "Ab3"], "oh", .85, .25, .1)]


def air():
    out = blank()
    for i, (a, b, notes, level, up, down) in enumerate(AIR):
        P.cloud(out, a - (.4 if up > 1 else 0), b - a + (.4 if up > 1 else 0), notes, "violins", level, up, down, .6, 2300, seed=50 + i)
        P.cloud(out, a - (.4 if up > 1 else 0), b - a + (.4 if up > 1 else 0), [P.midi(n) - 12 for n in notes[:2]], "cellos", level, up, down, .6, 1200, seed=90 + i)
    return {"air": out}


def crowd():
    out = blank()
    for i, (a, b, notes, vowel, level, up, down) in enumerate(CROWD):
        P.cloud(out, a, b - a, notes, "choir:" + vowel, level, up, down, .35, 2800, seed=140 + i, side=.75)
    return {"voices": out}


# The man: (when, [(note, seconds[, how long the slide takes])], how hard he cries, how far off). Never over the D5 at the top of his voice.
CALLS = [
    (16.55, [("A4", .4), ("D5", 2.2, .3), ("C5", 1.3, .7)], .9, "near"),                          # the fire takes them
    (20.6, [("G4", .35), ("Bb4", 1.2, .3), ("A4", .7, .5)], .7, "near"),
    (22.9, [("A4", .4), ("C5", .6, .3), ("D5", 3.4, .3)], 1, "near"),                            # and time is stopped in the middle of the note
    (talk(6, 1), [("D4", .5), ("F4", 2.4, .35), ("D4", 2.2, .9)], .3, "far"),
    (talk(12, .5), [("F4", .45), ("A4", 2.6, .35), ("G4", 2.4, .8)], .5, "far"),
    (WORDS + 8.4, [("D4", .5), ("Eb4", 2.6, .4), ("D4", 2.0, 1.1)], .28, "far"),
    (SLIP + .35, [("A4", .45), ("D5", 2.3, .35), ("A4", 2.0, 1.0)], .95, "near"),                 # she slips
    (LEAP + .25, [("A4", .4), ("D5", 2.6, .3), ("C5", .7, .4), ("A4", 1.5, .8)], 1, "near"),      # he goes after her
    (eaten(2, 1), [("A4", .5), ("C5", 2.2, .35), ("A4", 2.0, .9)], .34, "near"),                   # and from here the island: sighs, far apart
    (eaten(3, 3), [("D4", .5), ("F4", 2.1, .35), ("D4", 2.2, .9)], .34, "far"),
    (eaten(5, 0), [("A4", .5), ("C5", 2.2, .35), ("Bb4", 2.0, .8)], .52, "near"),
    (eaten(6, 2.4), [("D4", .5), ("F4", 2.0, .35), ("E4", 2.2, .9)], .5, "far"),
    (eaten(7, 2), [("G4", .45), ("C5", 2.2, .35), ("D5", 2.0, .3), ("A4", 1.6, 1.0)], .85, "near"),
    (eaten(9, 0) - .4, [("C5", .4), ("D5", 3.2, .3), ("C5", .7, .4), ("A4", 2.0, 1.0)], 1, "near"),
    (eaten(10, 2.2), [("A4", .5), ("C5", 1.9, .4), ("A4", 2.6, 1.1)], .4, "far"),
    (SPACE + 3.6, [("F4", .5), ("A4", 1.8, .4), ("F4", 2.0, 1.1)], .3, "far"),
    (title(1, 1.2), [("A4", .5), ("C5", 2.2, .35), ("A4", 2.2, .9)], .3, "far"),                  # the title: VOLUME TWO
    (title(4, 1), [("G4", .45), ("Bb4", 2.2, .35), ("A4", 1.8, .8)], .7, "near"),
    (title(6) + .1, [("Bb4", .4), ("D5", 3.1, .3), ("C5", .7, .4), ("A4", 1.8, .9)], .98, "near"),  # CHAPTER ONE
]
# Behind the sighs, so slow that nobody hears a note begin: (when, notes, how hard). The second example has these from 206 s on.
GLIDES = [(eaten(3, 0), [("A4", 1.6), ("D5", 4.2, 3.4), ("A4", 4.6, 3.6)], .5), (eaten(5, 2), [("D4", 1.6), ("A4", 4.4, 3.4), ("F4", 4.0, 3.2)], .55),
          (eaten(7, 3), [("A4", 1.4), ("D5", 5.0, 3.0), ("C5", 3.4, 2.6)], .6)]


def singer():
    import voice
    v = voice.Voice(sky.SINGER, belted=.75)
    parts = {"voice": blank(), "voice_far": blank(), "voice_glide": blank()}
    for i, (start, notes, height, where) in enumerate(CALLS):
        sung = [(P.midi(q[0]), *q[1:]) for q in notes]
        total, up = sum(q[1] for q in sung), sung[0][1]
        last = total - sung[-1][1]
        climbs = sung[-1][0] >= sung[-2][0]
        peak = total - .4 if climbs else last - .15
        end, cry = .95 if climbs else .22, .35 + .65 * height
        opening = [(0, .12), (up + .1, .2), ((up + peak) / 2, .55 * cry), (peak, cry), (max(last + .9, peak + .1), cry if climbs else .6 * cry), (total, .9 * cry if climbs else .08)]
        dyn = [(0, .6 * height), (up + .2, .85 * height), (peak, height), (max(last + 1, peak + .1), .85 * height), (total, end * height)]
        if height > .7:
            mouth = [(0, "i"), (up + .3, "i"), ((up + max(last, up + 1)) / 2 + .2, "e"), (max(last, up + 1.2), "e"), (max(last, up + 1.2) + .9, "e" if climbs else "ea"), (total + 1, "e" if climbs else "a")]
        else:
            mouth = [(0, "i"), (up + .15, "i"), (up + 1.1, "ea"), (last + .6, "eaa"), (total + .5, "a")]
        v.call(parts["voice" if where == "near" else "voice_far"], start, sung, dyn, mouth, opening=opening, gain=P.db(6 * (1 - height)),
               attack=.3 if where == "far" else .16, release=1.4, scoop=1.2, seed=160 + i)
    for i, (start, notes, height) in enumerate(GLIDES):
        sung = [(P.midi(q[0]), *q[1:]) for q in notes]
        total = sum(q[1] for q in sung)
        for side in (-1, 1):                                                   # two of him, never quite together
            v.call(parts["voice_glide"], start + .23 * (side + 1), sung, [(0, .1), (total * .45, height), (total, .15)], [(0, "a"), (total, "ea")],
                   opening=[(0, .05), (total * .5, .35), (total, .05)], gain=1, attack=2.2, release=3, scoop=0, seed=220 + 2 * i + side, pan=.45 * side)
    return parts


# ----------------------------------------------------------------------
# Drums
# ----------------------------------------------------------------------

def drums():
    import kit
    out, metal = blank(), blank()
    bass, frame, gong = kit.hits("bass_drum"), kit.hits("frame_drum"), kit.hits("gong")
    rng = np.random.default_rng(37)

    def hit(what, t, v, tone, pan=0.0, gain=1.0):
        x = P.lowpass(P.seated(what.render(v), .15), tone, 2) * P.db(-22 * (1 - v)) * gain
        P.put(out, max(0, t + (human(rng, .004) if v < .8 else 0)), x, pan)

    for t, v in [(0, .8), (3.3, .72), (5.33, .9), (OFF, 1), (OFF + 3.017, .75), (OFF + 6.033, .85), (STAB, .92), (BURST, .95), (THROWN, .98), (HOLE, 1), (BREAK, .95), (GONE, .98),
                 (LEAP, 1), (eaten(1), .9), (eaten(9), .98), (title(1), .55), (title(4), .85), (title(6), .98), (title(7), .8), (ANSWERS, .98), (SAYS, .7)]:
        hit(bass, t, v, 420 if v > .9 else 260)
    for k in range(5):                                                         # five waves out of him
        hit(bass, OFF - (5 - k) * .65, .62 + .06 * k, 420)
        hit(frame, OFF - (5 - k) * .65 + .325, .5 + .06 * k, 1500, .25, .8)
    t, gap = 34.4, 1.15                                                        # a heart, and it gets away from him
    while t < BURST - .12:
        v = float(np.interp(t, [34.4, CUT, BURST], [.5, .55, .85]))
        hit(bass, t, v, 220)
        hit(bass, t + min(.26, gap * .32), v - .12, 200)
        t += gap
        gap = max(.36, gap * (.985 if t < CUT else .87))
    for bar in range(8, 14):
        for b, v in ((0, .6), (.5, .46)) + (((2, .55), (2.5, .42)) if bar >= 10 else ()):
            hit(bass, talk(bar, b), v + .03 * (bar - 8), 240)
    for bar in range(8):                                                       # the hole: three, three, two
        for k in range(8):
            v = .62 + .035 * bar if k in (0, 3, 6) else .36 + .035 * bar
            hit(frame, drive(bar, k * .5), min(.95, v), 1600, .28 if k % 2 else -.28, .85)
            if bar >= 4 and k in (1, 5, 7):
                hit(frame, drive(bar, k * .5 + .25), .4 + .03 * bar, 1800, .4, .7)
        for b, v in ((0, .82), (1.5, .6), (3, .66)):
            hit(bass, drive(bar, b), min(.98, v + .02 * bar), 400)
    for k in range(7):
        hit(bass, CLOCK + k * .49, .5 + .06 * k, 300)
    for bar in range(6, 10):
        for b, v in ((0, 0), (.5, -.12), (2, -.06), (2.5, -.18)):
            if not (bar == 9 and b == 0):
                hit(bass, eaten(bar, b), .56 + .09 * (bar - 6) + v, 260)
        if bar >= 8:
            for b in (1, 1.5, 3, 3.25, 3.5, 3.75):
                hit(frame, eaten(bar, b), .5 + .06 * (bar - 8), 1500, .25 if b % 1 else -.25, .8)
    for k in range(14):
        hit(bass if k % 2 == 0 else frame, FALLING + k * .6, .42 + .035 * k, 300 if k % 2 == 0 else 1500)
    for bar in range(4, 7):
        for b, v in ((1.5, .55), (2, .72), (3.5, .58)):
            hit(bass, title(bar, b), v, 420)
        for b, v in ((.5, .4), (1, .5), (1.75, .42), (2.5, .42), (3, .52), (3.25, .4), (3.75, .46)):
            hit(frame, title(bar, b), v, 1500, .25 if b % 1 else -.25, .8)
    for k in range(int((ANSWERS - THRONE - .8) / .6)):                          # someone running, then only the pulse of the place
        hit(frame, THRONE + .8 + k * .6, .5 if k % 2 == 0 else .38, 700, -.1)
    for k in range(8):
        hit(bass, ANSWERS + .15 + k * .6, (.62, .42, .5, .42)[k % 4] + .035 * k, 320)
    for t, v in ((OFF, .75), (HOLE, .85), (LEAP, .8), (ANSWERS, .85)):
        hit(gong, t, v, 1800, 0, .6)
    swell = os.path.join(kit.VCSL, "Idiophones", "Struck Idiophones", "Suspended Cymbal 1", "susCymb1_cresc_4s.wav")
    x, rate = kit.orchestra.read(swell)
    x = P.lowpass(P.seated(P.pitched(x, rate / RATE), .3), 5000, 1)
    x = x * P.db(P.REF - P.loudness(x))
    top = int(np.argmax(np.convolve(np.abs(x).max(axis=1), np.ones(2000) / 2000, "same"))) / RATE
    for t, gain in ((OFF, -5), (BURST, -10), (HOLE, -6), (SLIP, -7), (eaten(9), -5), (LANDED, -4), (title(4), -10), (title(6), -5)):
        P.put(metal, t - top, x, .15, P.db(gain))
    return {"drums": out, "cymbal": metal}


PLAYED = {"piano": piano, "singer": singer, "beds": beds, "violins": violins, "cellos": cello_song, "horns": horns, "ticking": ticking, "air": air, "crowd": crowd,
          "drums": drums}

# ----------------------------------------------------------------------
# The mix
# ----------------------------------------------------------------------

# bus: (loudness of its loudest ten seconds in LUFS, low cut, high shelf corner and dB, hall, far, width)
DESK = {
    "piano_lead": (-22.0, 80, (4000, .5), .36, .20, 1.0),
    "piano_hands": (-22.5, 30, (2500, -2), .30, .10, 1.2),
    "bed": (-21.6, 55, (2800, -1), .40, .12, 1.15),
    "basses": (-21.6, 28, (900, -5), .14, .0, .9),
    "cello_song": (-22.5, 60, (3000, -1), .42, .12, 1.0),
    "motor": (-22.5, 70, (3000, 1), .24, .05, 1.1),
    "voice": (-17.8, 130, (3000, -1), .60, .36, 1.0),
    "voice_far": (-28.0, 150, (3000, -2), .60, .9, 1.0),
    "voice_glide": (-30.0, 180, (3000, -2), .5, 1.0, 1.3),
    "violins": (-19.0, 150, (3200, -1.5), .48, .22, 1.1),
    "horns": (-21.8, 80, (2200, -1), .55, .22, 1.1),
    "ticking": (-27.5, 150, (3500, 0), .30, .18, 1.2),
    "watch": (-32.0, 200, (5000, 0), .25, .5, 1.0),
    "vibes": (-32.0, 250, (4000, 0), .35, .8, 1.2),
    "air": (-27.5, 140, (2500, 0), .25, .30, 1.2),
    "voices": (-26.0, 130, (3000, 0), .40, .45, 1.25),
    "sub": (-25.0, 24, None, 0, 0, 0),
    "drums": (-21.0, 26, (1800, -1), .30, .16, .9),
    "cymbal": (-27.5, 300, (6000, 0), .35, .15, 1.0),
}
# While the voice calls, whoever else has a tune steps back this far (dB).
GIVE_WAY = {"violins": 4, "cello_song": 3, "voices": 4, "horns": 3, "piano_lead": 2, "bed": 1.5, "piano_hands": 1}


def load(name):
    return np.load(os.path.join(PARTS, name + ".npy")).astype(np.float64)


def calling():
    """0 to 1: how much the voice is singing, at every sample."""
    from scipy.ndimage import gaussian_filter1d, maximum_filter1d
    x = load("voice").mean(axis=1)
    hop = 441
    level = np.sqrt(np.mean(x[:len(x) // hop * hop].reshape(-1, hop) ** 2, axis=1))
    level = np.clip(level / (np.percentile(level[level > 1e-5], 85) + 1e-12), 0, 1) ** .7
    level = gaussian_filter1d(maximum_filter1d(level, 25), 18)
    return np.interp(np.arange(len(x)), np.arange(len(level)) * hop, level)


def treat(item):
    name, (loud, low, high, _, _, width) = item
    x = P.highpass(load(name), low)
    if high:
        x = x + (10 ** (high[1] / 20) - 1) * P.highpass(x, high[0], 1)
    mid, side = x.mean(axis=1), (x[:, 0] - x[:, 1]) / 2 * width
    x = np.stack([mid + side, mid - side], axis=1)
    if name in ("voice", "voice_far"):                                        # sung twice, once from each side, and the whole call comes back
        x = sky.doubled(x)
        x = x + apart(x, lambda y: P.echoes(y, 2.5, .4, 3, 2600))
    if name in ("piano_lead", "vibes"):
        x = x + apart(x, lambda y: P.echoes(y, 1.45, .28, 4, 1800)) * .7
    x = x * P.db(loud - sky.loudest(x))
    if name in GIVE_WAY:
        x = x * P.db(-GIVE_WAY[name] * calling())[:, None]
    if name in ("piano_lead", "piano_hands", "drums"):
        x = sky.limit(x, .36, .02)[0]
    np.save(os.path.join(PARTS, "_" + name + ".npy"), x.astype(np.float32))
    return name


def gate(x, spans=None):
    """Nothing at all in the silences, not even the room."""
    t = np.arange(len(x)) / RATE
    g = np.ones(len(x))
    for a, b, fall in spans or SILENT:
        g *= np.where(t < a, 1, np.where(t < b, np.cos(np.clip((t - a) / fall, 0, 1) * np.pi / 2) ** 2, 1))
    return x * g[:, None]


def room(kind):
    """Everything sent to one room. What was still ringing when a silence began never comes back after it."""
    send = np.zeros((FRAMES, 2))
    for name, s in DESK.items():
        amount = s[3] if kind == "hall" else s[4]
        if amount:
            send += np.load(os.path.join(PARTS, "_" + name + ".npy")) * amount
    send = gate(send)
    if kind == "hall":
        return apart(send, lambda y: P.reverb(y, 180, 8000, low=3.4, high=1.0, predelay=.03, seed=21))
    return apart(send, lambda y: P.reverb(y, 240, 5500, low=8.0, high=1.8, predelay=.06, seed=22, build=.12))


def wound_back(x):
    """Time goes the other way: the last of what was playing when it stopped, backwards, as far as the blow that was coming."""
    n = int((STAB - BACK) * RATE)
    back = x[int(STOP * RATE) - n:int(STOP * RATE)][::-1].copy()
    back = P.lowpass(P.highpass(back, 90), 5200, 1)
    t = np.linspace(0, 1, n)[:, None]
    back *= (.22 + .62 * t ** 1.6) * np.clip(t / .06, 0, 1) * np.clip((1 - t) / .006, 0, 1)
    x[int(BACK * RATE):int(BACK * RATE) + n] += back
    return x


def mix(pool):
    list(pool.map(treat, DESK.items()))
    dry = np.zeros((FRAMES, 2))
    for name in DESK:
        dry += np.load(os.path.join(PARTS, "_" + name + ".npy"))
    hall, far = pool.map(room, ["hall", "far"])
    x = wound_back(gate(dry + hall + far))
    x = gate(sky.master(x))
    # And where they come round, the song that begins there in the game goes on by itself, as far as the film does.
    import soundfile as sf
    song = os.path.join(PREVIEW, sky.NAME + ".wav")
    a = int(WAKES * RATE)
    s = sf.read(song, frames=FRAMES - a, always_2d=True)[0]
    x[a:a + len(s)] += s * np.clip((len(s) - np.arange(len(s))) / (2.5 * RATE), 0, 1)[:, None] ** 1.5
    return x


def play(name):
    import time
    began = time.time()
    for part, x in PLAYED[name]().items():
        if not np.isfinite(x).all():
            raise ValueError("%s: not a number somewhere" % part)
        np.save(os.path.join(PARTS, part + ".npy"), x)
    return "%s %.0f s" % (name, time.time() - began)


def main():
    import soundfile as sf
    os.makedirs(PARTS, exist_ok=True)
    os.makedirs(PREVIEW, exist_ok=True)
    only = next((a.split(",") for a in sys.argv[sys.argv.index("--only") + 1:][:1]), None) if "--only" in sys.argv else None
    with ProcessPoolExecutor(6) as pool:
        if "--mix" not in sys.argv:
            print("; ".join(pool.map(play, only or PLAYED)), flush=True)
        x = mix(pool)
    path = os.path.join(PREVIEW, NAME)
    sf.write(path + ".wav", x.astype(np.float32), RATE, subtype="PCM_24")
    # (libsndfile's encoders overflow the stack on one long write.)
    with sf.SoundFile(path + ".mp3", "w", RATE, 2, format="MP3", subtype="MPEG_LAYER_III", compression_level=.0) as f:
        for i in range(0, len(x), 4096):
            f.write(x[i:i + 4096].astype(np.float32))
    print("wrote", path + ".wav and .mp3")


if __name__ == "__main__":
    main()
