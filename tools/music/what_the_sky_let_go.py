"""What the Sky Let Go: for the new world's first quiet, from lying in the crater after the fall, under the volume's title
(newworld/Landfall, "the strike, and the new world's first quiet after it"). D minor (written in F minor and played a minor
third lower), about 62 beats a minute, 42 bars.

    py -3 -I tools/music/what_the_sky_let_go.py             # plays every part (all at once, about a minute), then mixes
    py -3 -I tools/music/what_the_sky_let_go.py --mix       # mixes what was last played
    py -3 -I tools/music/what_the_sky_let_go.py --only piano,strings   # plays those again, then mixes

Writes build/music-preview/what_the_sky_let_go.wav and .mp3. Not in the mod: it waits on the user's ear.

THE TUNE (notes named as written) is one gesture, a leap up of a sixth and a fall back down by steps: C, up to A flat, G, F; and each time it
tries again it reaches higher (C to A flat, E flat to C, F to D flat). It is someone thrown out of the sky, reaching
back up. The first time it is a piano alone. The second time the bass refuses to move under it (the series' own habit:
a pedal held for a minute while everything over it changes) and something wooden starts to tick. The third time it
turns out to have been in A flat major all along, and everyone plays it. Then the piano is alone again and stops on the
second-last note.

Over it one man's voice calls without words (CALLS), as in the series: a slide up into a note, held without a shake while it
opens, then a glide down onto a lower one, and the whole call coming back out of the distance. He is far off in the crater,
near from bar 13, hardest at bar 31, where everything stops and leaves him hanging, and far off again at the end.

The form (bars counted from 0; the title's film begins at 0 and its lettering comes under the lens as the tune starts):
   0-1   what is left of the strike, a long way off; the air over the crater.
   2-9   the tune, piano alone, in the low octave.
  10-17  the tune again over a held F: low strings, a kalimba and a marimba ticking, the cellos singing against it; at
         bar 16 the bass moves for the first time, up a half step, to G flat.
  18-25  the climb: the violins take the tune's falling half and carry it up a bass line that rises D flat, E flat, F, G.
  26-33  the tune in A flat, everyone; bar 32 is G flat again, then all of it stops.
  34-41  the piano, low and slower, and the air; its last try is the one that goes up.

Provenance: designed to the user's references of December 25, 2026, measured (nothing from any of them is copied,
sampled or encoded here): Heroes, Peter's theme (fm7PQha9BPE and the user's own copy of it: one 113-second build from -31 to
-15 LUFS, a pedal under changing chords, energy even from 40 to 500 Hz and falling about 5 dB an octave above, side
signal 3 to 5 dB under the middle) and "Nathan Says Goodbye to Peter" (l1-E6pZtW-4: quiet, slow, single notes over
held chords, one swell). Played on recorded instruments (players.py); the only oscillator is a sine under the basses. The voice is a real singer's
held notes (voice.py; VocalSet 1.2, CC BY 4.0: credit it where this ships).
"""
import os
import sys
from concurrent.futures import ProcessPoolExecutor

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import players as P  # noqa: E402  (first: it puts build/audio-tools on the path)
import numpy as np  # noqa: E402

RATE = P.RATE
NAME = "what_the_sky_let_go"
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
PARTS = os.path.join(ROOT, "build", "music-parts", NAME)
PREVIEW = os.path.join(ROOT, "build", "music-preview")
BARS, TAIL = 42, 9.0
SINGER = "m3"      # voice.py: a tenor of VocalSet, the nearest of its eleven men in tone to the voice in the references
KEY = -3            # written in F minor, sounding in D minor: a minor third lower the tune sits in the piano's warm octave


def pitch(note):
    """The sounding note, from a written name or number."""
    return (P.midi(note) if isinstance(note, str) else note) + KEY


# ----------------------------------------------------------------------
# Time: nobody plays to a click. Every beat has its own length.
# ----------------------------------------------------------------------


def beats():
    out = []
    for bar in range(BARS):
        bpm = (58 if bar < 2 else 59 if bar < 10 else 62.5 if bar < 18 else 64.5 if bar < 26 else 63 if bar < 34 else 54)
        for beat in range(4):
            stretch = 1.0
            if 2 <= bar < 10 or bar >= 34:             # alone, the piano leans and breathes
                stretch *= (1.02, .985, 1.0, 1.05)[beat]
                if bar % 2 == 1:
                    stretch *= (1.0, 1.0, 1.02, 1.05)[beat]
            if bar == 9:
                stretch *= (1.0, 1.04, 1.1, 1.18)[beat]
            if bar == 17:
                stretch *= (1.0, 1.0, 1.02, 1.05)[beat]
            if bar == 25:
                stretch *= (1.0, 1.03, 1.08, 1.2)[beat]
            if bar == 32:
                stretch *= (1.0, 1.0, 1.02, 1.05)[beat]
            if bar == 33:
                stretch *= (1.05, 1.1, 1.15, 1.25)[beat]
            if bar in (37, 38):
                stretch *= (1.02, 1.05, 1.1, 1.2)[beat]
            out.append(60 / bpm * stretch)
    return np.array(out)


GRID = np.concatenate([[0], np.cumsum(beats())])
LENGTH = float(GRID[-1])
FRAMES = int((LENGTH + TAIL) * RATE)


def at(bar, beat=0.0):
    """Seconds at a bar and beat."""
    k = bar * 4 + beat
    return float(np.interp(k, np.arange(len(GRID)), GRID) if k <= len(GRID) - 1 else GRID[-1] + (k - len(GRID) + 1) * .97)


def span(bar, beat, length):
    return at(bar, beat + length) - at(bar, beat)


def blank():
    return np.zeros((FRAMES, 2), np.float32)


# ----------------------------------------------------------------------
# The notes
# ----------------------------------------------------------------------

# The tune: (bar from its pickup's bar, beat, note, beats, weight). Its pickup is the last beat of the bar before.
TUNE = [(-1, 3, "C5", 1, -.06),
        (0, 0, "Ab5", 2, .08), (0, 2, "G5", 1, 0), (0, 3, "F5", 1, -.03),
        (1, 0, "Eb5", 3, 0), (1, 3, "C5", 1, -.06),
        (2, 0, "Ab5", 2, .08), (2, 2, "G5", 1, 0), (2, 3, "Eb5", 1, -.03),
        (3, 0, "F5", 3, 0), (3, 3, "Eb5", 1, -.04),
        (4, 0, "C6", 1.5, .12), (4, 1.5, "Db6", .5, .02), (4, 2, "Bb5", 1, .04), (4, 3, "Ab5", 1, 0),
        (5, 0, "G5", 3, .02), (5, 3, "F5", 1, -.03),
        (6, 0, "Db6", 2, .15), (6, 2, "C6", 1.5, .08), (6, 3.5, "Ab5", .5, 0),
        (7, 0, "G5", 4, 0)]

# The left hand, alone (bars 2 to 9): (beat, note, weight).
ALONE = {2: [(0, "F2", 0), (1, "C3", -.05), (2, "Ab3", -.02), (3, "C3", -.08)],
         3: [(0, "Db2", 0), (1, "Ab2", -.05), (2, "F3", 0), (3, "Ab2", -.09)],
         4: [(0, "C2", 0), (1, "Ab2", -.05), (2, "Eb3", -.02), (3, "C4", -.07)],
         5: [(0, "Bb1", 0), (1, "Bb2", -.06), (2, "G3", 0), (3, "Eb3", -.08)],
         6: [(0, "Db2", .02), (1, "Ab2", -.03), (2, "F3", 0), (3, "Ab3", -.05)],
         7: [(0, "C2", .02), (1, "Ab2", -.03), (2, "Eb3", 0), (3, "Ab3", -.05)],
         8: [(0, "Bb1", .05), (1, "F2", 0), (2, "Db3", .02), (3, "F3", -.02)],
         9: [(0, "C2", .02), (1, "G2", -.04), (2, "F3", 0), (3, "E3", -.06)]}
UNDER = {2: "C5", 4: "Eb5", 6: "F5", 8: "F5"}          # one note held under the tune's top ones

# The held chords, bar by bar: basses, cellos, violas.
HELD = {10: ("F1", ["F2", "C3"], ["Ab3", "G4"]), 11: ("F1", ["F2", "Db3"], ["Ab3", "F4"]),
        12: ("F1", ["F2", "C3"], ["Ab3", "Eb4"]), 13: ("F1", ["F2", "Bb2"], ["G3", "Eb4"]),
        14: ("F1", ["F2", "Db3"], ["Ab3", "F4"]), 15: ("F1", ["F2", "Bb2"], ["G3", "Eb4"]),
        16: ("Gb1", ["Gb2", "Db3"], ["Bb3", "F4"]), 17: ("C2", ["C3", "G3"], ["Bb3", "G4"]),
        18: ("Db2", ["Db3", "Ab3"], ["C4", "F4"]), 19: ("Db2", ["Db3", "Bb3"], ["Eb4", "G4"]),
        20: ("C2", ["C3", "G3"], ["Bb3", "Eb4"]), 21: ("F1", ["F2", "C3"], ["Ab3", "C4"]),
        22: ("Db2", ["Db3", "Ab3"], ["C4", "F4"]), 23: ("Eb2", ["Eb3", "Bb3"], ["G4", "Bb4"]),
        24: ("F2", ["F3", "C4"], ["Ab4", "C5"]), 25: ("G2", ["G2", "C4"], ["E4", "Bb4"]),
        26: ("Ab1", ["Ab2", "Eb3"], ["C4", "Eb4"]), 27: ("G1", ["G2", "Eb3"], ["Bb3", "Eb4"]),
        28: ("F1", ["F2", "C3"], ["Ab3", "Eb4"]), 29: ("Db2", ["Db3", "Ab3"], ["C4", "F4"]),
        30: ("Bb1", ["Bb2", "F3"], ["Db4", "F4"]), 31: ("C2", ["C3", "Ab3"], ["Eb4", "G4"]),
        32: ("Gb1", ["Gb2", "Db3"], ["Bb3", "F4"]), 33: ("C2", ["C3", "G3"], ["Bb3", "F4"])}

# The cellos' own song against the tune (bars 10 to 17).
AGAINST = [(10, 2, "C4", 1), (10, 3, "Eb4", 1), (11, 0, "F4", 3), (11, 3, "Eb4", 1), (12, 0, "Eb4", 2), (12, 2, "C4", 2),
           (13, 0, "Bb3", 3), (13, 3, "C4", 1), (14, 0, "F4", 2), (14, 2, "Ab4", 2), (15, 0, "G4", 2), (15, 2, "Eb4", 2),
           (16, 0, "Db4", 2), (16, 2, "F4", 2), (17, 0, "F4", 2), (17, 2, "E4", 2)]

# The climb: the falling half of the tune, each bar higher (bars 18 to 25).
CLIMB = [(17, 3, "C5", 1), (18, 0, "F5", 2), (18, 2, "Eb5", 1), (18, 3, "C5", 1), (19, 0, "G5", 3), (19, 3, "Eb5", 1),
         (20, 0, "G5", 2), (20, 2, "F5", 1), (20, 3, "Eb5", 1), (21, 0, "Ab5", 3), (21, 3, "F5", 1),
         (22, 0, "Ab5", 2), (22, 2, "G5", 1), (22, 3, "F5", 1), (23, 0, "Bb5", 3), (23, 3, "G5", 1),
         (24, 0, "C6", 2), (24, 2, "Bb5", 1), (24, 3, "Ab5", 1), (25, 0, "Bb5", 2), (25, 2, "G5", 1)]

# What ticks: four notes a bar, low to high.
TICK = {10: "F4 C5 G5 Ab5", 11: "F4 Db5 F5 Ab5", 12: "F4 C5 Eb5 Ab5", 13: "F4 Bb4 Eb5 G5", 14: "F4 Db5 F5 Ab5",
        15: "F4 Bb4 Eb5 G5", 16: "Gb4 Db5 F5 Bb5", 17: "G4 Bb4 C5 G5", 18: "F4 C5 F5 Ab5", 19: "G4 Bb4 Eb5 G5",
        20: "G4 C5 Eb5 G5", 21: "F4 C5 F5 Ab5", 22: "F4 C5 F5 Ab5", 23: "G4 Bb4 Eb5 Bb5", 24: "Ab4 C5 F5 C6",
        25: "G4 C5 E5 Bb5"}
ORDER = [0, 2, 1, 3, 0, 2, 3, 1]

# The piano's sixteenths under everyone (bars 26 to 32), and its octaves below.
ROLL = {26: "Ab3 Eb4 Ab4 C5", 27: "G3 Eb4 Bb4 Eb5", 28: "Ab3 Eb4 F4 C5", 29: "Ab3 F4 C5 F5", 30: "Bb3 F4 Db5 F5",
        31: "Ab3 Eb4 C5 Eb5", 32: "Bb3 F4 Db5 F5"}
LOW = {26: "Ab1", 27: "G1", 28: "F1", 29: "Db2", 30: "Bb1", 31: "C2", 32: "Gb1", 33: "C2"}

# The horns, holding (bars 26 to 33).
HORNS = {26: ["Eb3", "Ab3", "C4"], 27: ["Eb3", "G3", "Bb3"], 28: ["Eb3", "Ab3", "C4"], 29: ["F3", "Ab3", "Db4"],
         30: ["F3", "Bb3", "Db4"], 31: ["Eb3", "Ab3", "C4"], 32: ["Db3", "Gb3", "Bb3"], 33: ["C3", "F3", "Bb3"]}


# ----------------------------------------------------------------------
# The parts (each plays in its own process)
# ----------------------------------------------------------------------

def human(rng, spread=.007):
    return float(np.clip(rng.normal(0, spread), -2.5 * spread, 2.5 * spread))


def piano():
    """Alone, then under everyone, then alone. The pedal goes down with each bar and comes up at the next."""
    rng = np.random.default_rng(41)
    p = P.Piano()
    lead, hands = blank(), blank()

    def tune(first, base, only=None, octave=0, double=None, out=lead):
        for bar, beat, note, length, weight in TUNE:
            if only and not only(bar):
                continue
            b, n = first + bar, pitch(note) + 12 * octave
            t = at(b, beat) + human(rng, .006) + (.012 if beat == 0 else 0)      # the top note a breath after the bass
            ring = span(b, beat, length) + (.5 if length < 2 else .9)
            p.play(out, t, n, ring, base + weight + rng.uniform(-.015, .015), pan=.08)
            if double:
                p.play(out, t - .008, n - 12, ring, base + weight - double, pan=-.02)

    def left(notes, bar, base, pan=None):
        for beat, note, weight in notes:
            p.play(hands, at(bar, beat) + human(rng), pitch(note), at(bar + 1) - at(bar, beat) + .12,
                   base + weight + rng.uniform(-.02, .02), pan=pan)

    # A note or two, far off, before it can find the tune.
    p.play(lead, at(0, 2.5), pitch("C6"), 5, .36, pan=.25)
    p.play(lead, at(1, .5), pitch("G5"), 5, .33, pan=.1)
    tune(2, .60, octave=-1)                                                  # low, close to the hands
    for bar, notes in ALONE.items():
        left(notes, bar, .47)
        if bar in UNDER:
            p.play(lead, at(bar) + .004, pitch(UNDER[bar]) - 12, span(bar, 0, 2), .42, pan=0)
    # Over the held F: in octaves, the left hand only marking the bars.
    tune(10, .64, double=.13)
    for bar in range(10, 18):
        low = HELD[bar][0]
        left([(0, P.midi(low), .02), (0, P.midi(low) + 12, 0), (2, P.midi(HELD[bar][1][1]), -.08)], bar, .46)
    # The climb: broken chords in eighths, growing.
    for bar in range(18, 26):
        tones = [P.midi(HELD[bar][0]) + 12] + [P.midi(n) for n in HELD[bar][1][1:] + HELD[bar][2]]
        grow = .37 + .022 * (bar - 18)
        for k in range(8):
            n = tones[(0, 1, 2, 3, 2, 3, 1, 2)[k]]
            p.play(hands, at(bar, k * .5) + human(rng), pitch(n), span(bar, k * .5, 1.5 if k else 4), grow + (.05 if k == 0 else 0)
                   + rng.uniform(-.025, .025))
    # Everyone: octaves far below, sixteenths in the middle, the tune in octaves on top.
    for bar, low in LOW.items():
        left([(0, low, .1), (0, P.midi(low) + 12, .06)] + ([(2, P.midi(low) + 12, -.02)] if bar < 33 else []), bar, .60)
    for bar, tones in ROLL.items():
        tones = tones.split()
        for k in range(16):
            n = tones[(0, 1, 2, 3, 2, 1, 2, 3, 0, 1, 2, 3, 2, 3, 2, 1)[k]]
            p.play(hands, at(bar, k * .25) + human(rng, .005), pitch(n), span(bar, k * .25, 1), .46 + (.05 if k % 4 == 0 else 0)
                   + rng.uniform(-.03, .03))
    tune(26, .69, only=lambda b: b < 7, double=.06)
    p.play(lead, at(33), pitch("G5"), 5.5, .54, pan=.08)
    # Alone again.
    slow = [(33, 3, "C5", 1, .46), (34, 0, "Ab5", 2, .60), (34, 2, "G5", 1, .54), (34, 3, "F5", 1, .50),
            (35, 0, "Eb5", 3, .53), (35, 3, "C5", 1, .45), (36, 0, "Ab5", 2, .57), (36, 2, "G5", 1, .51), (36, 3, "Eb5", 1, .47),
            (37, 0, "F5", 3, .50), (37, 3, "C5", 1, .41), (38, 0, "Ab5", 3, .50), (38, 3, "G5", 8, .40)]
    for bar, beat, note, length, v in slow:
        p.play(lead, at(bar, beat) + human(rng, .008) + .012, pitch(note) - (12 if bar < 38 else 0), span(bar, beat, length) + (.6 if length < 8 else 4), v, pan=.08)
    ending = {34: ALONE[2], 35: ALONE[3], 36: ALONE[4], 37: [(0, "Bb1", 0), (1, "F2", -.05), (2, "Db3", -.02), (3, "F3", -.09)]}
    for bar, notes in ending.items():
        left(notes, bar, .43)
    for beat, note, v in [(0, "Db2", .41), (1, "Ab2", .36), (2, "F3", .36)]:
        p.play(hands, at(38, beat) + human(rng), pitch(note), at(41, 3) - at(38, beat), v)
    p.play(lead, at(40, 1), pitch("C6"), 8, .27, pan=.25)
    return {"piano_lead": lead, "piano_hands": hands}


def swelling(points):
    return lambda bar, beat=0.0: float(np.interp(bar + beat / 4, [p[0] for p in points], [p[1] for p in points]))


LEAN = [(9.5, .20), (11, .42), (14, .52), (16, .60), (17.5, .50), (18, .50), (22, .62), (25, .78), (25.8, .84), (26, .82),
        (30, .88), (32, .92), (33, .62), (34, .2)]


def beds():
    """The section holding the chords: each chord's notes that stay, stay (one bow over the change)."""
    lean = swelling(LEAN)
    bed, low = blank(), blank()
    sections = {"basses": P.Strings("basses", .15, .1, 11), "cellos": P.Strings("cellos", .3, .28, 12),
                "violas": P.Strings("violas", .35, -.12, 13)}
    voices = {"basses": [[HELD[b][0]] for b in HELD], "cellos": [HELD[b][1] for b in HELD], "violas": [HELD[b][2] for b in HELD]}
    first = min(HELD)
    for name, chords in voices.items():
        for v in range(len(chords[0])):
            i = 0
            while i < len(chords):
                j = i + 1
                while j < len(chords) and chords[j][v] == chords[i][v]:
                    j += 1
                a, b = first + i, first + j
                start, end = at(a), at(b)
                shape = [((s - start), lean(np.interp(s, [at(k) for k in range(a, b + 2)], range(a, b + 2))))
                         for s in np.arange(start, end + 1.5, .5)]
                sections[name].play(low if name == "basses" else bed, start - (.35 if i else .1), pitch(chords[i][v]), end - start + .35,
                                    shape, attack=.6 if i else 2.4, release=.8 if b < 34 else 2.6)
                i = j
    return {"bed": bed, "basses": low}


def cello_song():
    out = blank()
    dyn = [(at(10, 2), .3), (at(11), .46), (at(12), .4), (at(13), .36), (at(14), .5), (at(14, 2), .6), (at(15), .56),
           (at(16), .5), (at(16, 2), .62), (at(17), .55), (at(18), .4)]
    P.Strings("cellos", .3, .2, 17).line(out, [(at(b, bt), pitch(n), span(b, bt, ln)) for b, bt, n, ln in AGAINST], dyn, attack=.2,
                                         overlap=.3, first=.9, last=1.6)
    return {"cello_song": out}


def violins():
    out = blank()
    high, mid = P.Strings("violins", .4, -.25, 19), P.Strings("violas", .35, .0, 20)
    climb = [(at(b, bt), pitch(n), span(b, bt, ln)) for b, bt, n, ln in CLIMB]
    grow = [(at(17, 3), .36), (at(18), .48), (at(20), .54), (at(22), .62), (at(24), .76), (at(25, 2), .84), (at(26), .82)]
    high.line(out, climb, grow, attack=.18, overlap=.28, first=.8, last=.3)
    mid.line(out, [(t, n - 12, s) for t, n, s in climb[6:]], [(t, v * .85) for t, v in grow], attack=.2, overlap=.28,
             first=.9, last=.3)
    song = [(at(26 + b, bt), pitch(n), span(26 + b, bt, ln)) for b, bt, n, ln, _ in TUNE]
    dyn = [(at(25, 3), .66), (at(26), .84), (at(27), .74), (at(28), .84), (at(29), .76), (at(30), .92), (at(31), .84), (at(32), .98),
           (at(33), .74), (at(33, 1.5), .4), (at(34), .12)]
    high.line(out, song, dyn, attack=.15, overlap=.24, first=.3, last=1.6)
    mid.line(out, [(t, n - 12, s) for t, n, s in song], [(t, v * .92) for t, v in dyn], attack=.16, overlap=.26, first=.3,
             last=1.8)
    return {"violins": out}


def horns():
    out = blank()
    h = P.Strings("horns", .25, -.15, 23)
    names = sorted(HORNS)
    for i, bar in enumerate(names):
        v = float(np.interp(bar, [26, 28, 30, 32, 33], [.5, .52, .6, .7, .45]))
        for note in HORNS[bar]:
            h.play(out, at(bar) - .1, pitch(note), at(bar + 1) - at(bar) + .15, [(0, v * .8), (1.6, v), (4, v * .85)], attack=.5,
                   release=.6 if bar < 33 else 2.2)
    return {"horns": out}


def ticking():
    """Wood: a marimba and a kalimba passing eighths between them, always a little different, echoing."""
    rng = np.random.default_rng(29)
    out = blank()
    m, k = P.Struck("marimba", .15, 31), P.Struck("kalimba", .1, 32)
    for bar, tones in TICK.items():
        tones = tones.split()
        lift = float(np.interp(bar, [10, 12, 18, 25], [.36, .5, .5, .62]))
        for e in range(8):
            if bar < 12 and e in (1, 4, 6):
                continue
            n = pitch(tones[ORDER[e]])
            v = lift + (.07 if e == 0 else 0) + rng.uniform(-.06, .04)
            t = at(bar, e * .5) + human(rng, .005)
            m.play(out, t, n - 12, v, 2.5, -.35 + .1 * (e % 3), 2600)
            if e % 2 == 1 or bar >= 18:
                k.play(out, t + .004, n, v - .16, 2.5, .35 - .1 * (e % 3), 3200)
    # High up, far off: a vibraphone, let ring.
    h = P.Struck("vibes", .2, 33)
    far = blank()
    for bar, beat, note, v in [(1, 1.5, "Ab5", .3), (9, 2, "C6", .34), (17, 0, "G5", .4), (33, 1, "C6", .42), (35, 1, "Ab5", .3),
                               (37, 2, "C6", .3), (39, 2, "F5", .3), (40, 3, "Ab5", .26)]:
        h.play(far, at(bar, beat), pitch(note), v, 9, .3 if bar % 4 == 1 else -.3, 6000)
    return {"ticking": out, "vibes": far}


CLOUDS = [(0, 2.2, ["F3", "C4", "G4"], .44), (2, 4, ["C4", "G4"], .2), (6, 3, ["C4", "Eb4"], .24), (9, 1.3, ["C4", "G4"], .32), (10, 6, ["C4", "Eb4", "Ab4"], .4), (16, 1, ["Db4", "F4", "Bb4"], .46),
          (17, 1, ["C4", "G4", "Bb4"], .46), (18, 2, ["C4", "F4", "Ab4"], .5), (20, 2, ["C4", "Eb4", "G4"], .52),
          (22, 1, ["C4", "F4", "Ab4"], .56), (23, 1, ["Eb4", "G4", "Bb4"], .6), (24, 1, ["F4", "Ab4", "C5"], .62), (25, 1, ["E4", "G4", "C5"], .64),
          (26, 2, ["C4", "Eb4", "Ab4"], .66), (28, 2, ["C4", "Eb4", "Ab4"], .66), (30, 1, ["Db4", "F4", "Bb4"], .68),
          (31, 1, ["C4", "Eb4", "Ab4"], .66), (32, 1, ["Db4", "F4", "Bb4"], .7), (33, 1, ["C4", "F4", "G4"], .62),
          (34, 4, ["C4", "F4", "Ab4"], .3), (38, 4, ["Db4", "F4", "G4", "C5"], .42)]


def air():
    out = blank()
    for i, (bar, bars, notes, level) in enumerate(CLOUDS):
        start, end = at(bar), at(bar + bars)
        P.cloud(out, start - (1.2 if i else 0), end - start + 1.2, [pitch(n) for n in notes], "violins", level, 5 if i == 0 else 1.8, 2.6, .6, 2200, seed=50 + i)
        P.cloud(out, start - (1.2 if i else 0), end - start + 1.2, [pitch(n) - 12 for n in notes[:2]], "cellos", level, 4 if i == 0 else 1.8,
                2.6, .6, 1200, seed=80 + i)
    # The first note, backwards: the hall it will ring in, arriving before it.
    chord = np.zeros((int(7 * RATE), 2), np.float32)
    p = P.Piano()
    for note in ("F3", "C4", "G4", "C5"):
        p.play(chord, .01, pitch(note), 1.2, .5)
    wash = P.reverb(chord, 200, 5000, low=5, high=1.6, predelay=.0, seed=5)[:int(4.5 * RATE)][::-1]
    wash = wash * np.linspace(0, 1, len(wash))[:, None] ** 2
    P.put(out, at(1, 3) - 4.5, (wash * P.db(-33 - P.loudness(wash))).astype(np.float32))
    return {"air": out}


def voices():
    """The crowd, held still: people, but nobody in particular."""
    out = blank()
    for i, (bar, bars, notes, level) in enumerate(CLOUDS):
        if 2 <= bar < 14 or bar == 34:
            continue
        start, end = at(bar), at(min(bar + bars, 4) if bar == 0 else bar + bars)
        P.cloud(out, start - (1 if i else 0), end - start + 1, [pitch(n) for n in notes[:3]], "choir:oo" if bar < 26 or bar > 33 else "choir:ah", level,
                4 if i == 0 else 1.6, 2.4, .35, 2600, seed=120 + i, side=.75)
    return {"voices": out}


def ground():
    """The held F at the start, and a sine under the basses that is felt more than heard."""
    out, sub = blank(), blank()
    P.cloud(out, 0, at(3), [pitch("F2"), pitch("C3")], "cellos", .5, 3.5, 5, .8, 600, seed=7, side=.3)
    P.cloud(out, at(2), at(10) + 1 - at(2), [pitch("F2")], "cellos", .28, 3.5, 4, .8, 600, seed=9, side=.3)
    P.cloud(out, at(34) - 1, at(41) - at(34) + 2, [pitch("F2")], "cellos", .32, 3, 5, .8, 600, seed=8, side=.3)
    lean = swelling(LEAN)
    for bar in HELD:
        n = pitch(HELD[bar][0])
        while n > 33:
            n -= 12
        start, seconds = at(bar), at(bar + 1) - at(bar)
        m = int((seconds + .5) * RATE)
        t = np.arange(m) / RATE
        env = np.sin(np.clip(t / .25, 0, 1) * np.pi / 2) ** 2 * np.cos(np.clip((t - seconds) / .5, 0, 1) * np.pi / 2) ** 2
        x = np.sin(2 * np.pi * P.hz(n) * t) * env * .1 * 10 ** (-20 * (1 - lean(bar + .5)) / 20)
        P.put(sub, start, np.stack([x, x], axis=1).astype(np.float32))
    return {"ground": out, "sub": sub}


def drums():
    """Few, low and a long way back."""
    import kit
    out, metal = blank(), blank()
    bass, deep = kit.hits("bass_drum"), kit.hits("frame_drum")

    def soft(hit, v, tone):
        return P.lowpass(P.seated(P.pitched(hit.render(v), 2 ** (KEY / 12)), .15), tone, 2) * P.db(-22 * (1 - v))

    P.put(out, .05, soft(bass, .62, 160))                                    # what is left of the strike
    rng = np.random.default_rng(37)
    for bar in range(14, 26):                                                 # a heart, once it is sure of the tune
        lift = float(np.interp(bar, [14, 18, 25], [.55, .62, .74]))
        for beat, v in ((0, 0), (.5, -.12)) + (((2, -.05), (2.5, -.16)) if bar >= 20 else ()):
            P.put(out, at(bar, beat) + human(rng, .004), soft(bass, lift + v, 260))
    for bar in range(26, 33):
        for beat, v in ((0, .95 if bar % 2 == 0 else .8), (1.5, .55), (2, .72), (3.5, .58)):
            P.put(out, at(bar, beat) + human(rng, .004), soft(bass, v, 420))
        for beat, v in ((.5, .4), (1, .5), (1.75, .42), (2.5, .42), (3, .52), (3.25, .4), (3.75, .46)):
            P.put(out, at(bar, beat) + human(rng, .005), soft(deep, v, 1500) * .8, .25 if beat % 1 else -.25)
    P.put(out, at(33), soft(bass, .9, 300))
    swell = os.path.join(kit.VCSL, "Idiophones", "Struck Idiophones", "Suspended Cymbal 1", "susCymb1_cresc_4s.wav")
    x, rate = kit.orchestra.read(swell)
    x = P.lowpass(P.seated(P.pitched(x, rate / RATE), .3), 5000, 1)
    x = x * P.db(P.REF - P.loudness(x))
    top = int(np.argmax(np.convolve(np.abs(x).max(axis=1), np.ones(2000) / 2000, "same"))) / RATE
    for bar, gain in ((18, -14), (26, -5), (30, -8), (32, -8)):
        P.put(metal, at(bar) - top, x, .15, P.db(gain))
    return {"drums": out, "cymbal": metal}


# The voice: one man, no words, calling. In both of the user's references he does the same few things: slides up a step into a
# note, stands on it without the least shake, lets go and glides down onto a lower one, and stays there while the
# room carries it off. (bar, beat, [(note, beats[, seconds the slide takes])], how hard he cries at the top, how far off)
# He starts where a man speaks and never goes over the D5 (F5 as written) that is the top of the voice in Peter's theme:
# any higher and a man's voice is heard as a woman's.
CALLS = [(0, 1, [("Bb4", .5), ("C5", 2.2, .3), ("Ab4", 3.4, .8)], .45, "far"),
         (9, 1, [("G4", .5), ("Bb4", 2.6, .35), ("G4", 3.6, .8)], .45, "far"),
         (13, 1, [("G4", .5), ("Bb4", 2.4, .35), ("Ab4", 3.6, .7)], .6, "near"),
         (15, 1, [("C5", .5), ("Eb5", 2.6, .35), ("Db5", 3.8, .8)], .68, "near"),
         (19, 1, [("Bb4", .5), ("Eb5", 3, .4), ("C5", 3.3, .7)], .72, "near"),
         (21, 1, [("C5", .5), ("F5", 3, .4), ("Eb5", 3.3, .7)], .8, "near"),
         (23, 1, [("Bb4", .5), ("Eb5", 3, .4), ("F5", 3.5, .3), ("E5", 4, .5)], .95, "near"),
         (27, 1, [("C5", .5), ("Eb5", 2.8, .35), ("C5", 3.5, .7)], .85, "near"),
         (29, 1, [("C5", .5), ("F5", 3, .4), ("Db5", 3.3, .8)], .92, "near"),
         (31, 1, [("C5", .5), ("Eb5", 3, .35), ("F5", 3.8, .3), ("C5", 5, 1.1)], 1, "near"),
         (39, 2, [("Bb4", .5), ("C5", 2.6, .35), ("Ab4", 3.8, .9)], .42, "far")]


def singer():
    import voice
    v = voice.Voice(SINGER, belted=.75)
    parts = {"voice": blank(), "voice_far": blank()}
    for i, (bar, beat, notes, height, where) in enumerate(CALLS):
        sung, b = [], beat
        for note, length, *slide in notes:
            sung.append((pitch(note), span(bar, b, length), *slide))
            b += length
        total = sum(q[1] for q in sung)
        up = sung[0][1]
        last = total - sung[-1][1]                                                # where he lets go of the last-but-one note
        climbs = sung[-1][0] >= sung[-2][0] - 1                                    # it only leans: the cry goes on to the end
        peak = total - .5 if climbs else last - .15
        end = .9 if climbs else .22
        cry = .35 + .65 * height                                                  # how bright and belted the top is
        # The tone opens through the whole of the long note: closed at first, wide just before he lets go.
        opening = [(0, .12), (up + .1, .2), ((up + peak) / 2, .55 * cry), (peak, cry), (max(last + .9, peak + .1), .6 * cry if not climbs else cry),
                   (total, .8 * cry if climbs else .08)]
        dyn = [(0, .6 * height), (up + .2, .85 * height), (peak, height), (max(last + 1, peak + .1), .85 * height), (total, end * height)]
        if height > .7:
            mouth = [(0, "i"), (up + .4, "i"), ((up + last) / 2 + .2, "e"), (max(last, up + 1.5), "e"), (max(last, up + 1.5) + .9, "ea" if not climbs else "e"), (total, "a" if not climbs else "e")]
        else:
            mouth = [(0, "i"), (up + .15, "i"), (up + 1.1, "ea"), (last + .4, "eaa"), (total, "a")]
        v.call(parts["voice" if where == "near" else "voice_far"], at(bar, beat), sung, dyn, mouth, opening=opening,
               gain=P.db(6 * (1 - height)), attack=.3 if where == "far" else .16, release=1.6, scoop=1.2, seed=60 + i)
    return parts


PLAYED = {"piano": piano, "voice": singer, "beds": beds, "cello_song": cello_song, "violins": violins, "horns": horns, "ticking": ticking,
          "air": air, "voices": voices, "ground": ground, "drums": drums}

# ----------------------------------------------------------------------
# The mix
# ----------------------------------------------------------------------

# bus: (loudness of its loudest ten seconds in LUFS, low cut, high shelf corner and dB, hall, far, width)
DESK = {
    "piano_lead": (-20.3, 80, (4000, .5), .34, .16, 1.0),
    "piano_hands": (-20.8, 30, (2500, -2), .30, .10, 1.2),
    "bed": (-22.0, 55, (2800, -1), .40, .12, 1.15),
    "basses": (-20.0, 28, (900, -5), .14, .0, .9),
    "cello_song": (-22.5, 80, (3000, -1), .45, .14, 1.0),
    "voice": (-18.2, 130, (3000, -1), .60, .34, 1.0),
    "voice_far": (-27.0, 150, (3000, -2), .60, .9, 1.0),
    "violins": (-20.6, 150, (3200, -1.5), .48, .22, 1.1),
    "horns": (-25.0, 80, (2200, -2), .55, .22, 1.1),
    "ticking": (-28.5, 150, (3500, 0), .30, .22, 1.2),
    "vibes": (-34.0, 250, (4000, 0), .35, .8, 1.2),
    "air": (-28.5, 140, (2500, 0), .25, .30, 1.2),
    "voices": (-28.0, 160, (3000, 0), .40, .45, 1.25),
    "ground": (-28.5, 34, (700, -2), .10, .10, .9),
    "sub": (-26.0, 24, None, 0, 0, 0),
    "drums": (-25.0, 26, (1800, -2), .28, .16, .9),
    "cymbal": (-29.5, 300, (6000, 0), .35, .15, 1.0),
}


# While the voice calls, whoever else has a tune steps back this far (dB).
GIVE_WAY = {"violins": 3.5, "cello_song": 3.5, "voices": 4, "horns": 2.5, "piano_lead": 2, "bed": 1.5, "piano_hands": 1}


def calling():
    """0 to 1: how much the voice is singing, at every sample."""
    from scipy.ndimage import gaussian_filter1d, maximum_filter1d
    x = np.load(os.path.join(PARTS, "voice.npy")).mean(axis=1).astype(np.float64)
    hop = 441
    level = np.sqrt(np.mean(x[:len(x) // hop * hop].reshape(-1, hop) ** 2, axis=1))
    level = np.clip(level / (np.percentile(level, 90) + 1e-12), 0, 1) ** .7
    level = gaussian_filter1d(maximum_filter1d(level, 25), 18)
    return np.interp(np.arange(len(x)), np.arange(len(level)) * hop, level)


def loudest(x, seconds=10.0):
    k = P.measure.k_weight(x.astype(np.float64), RATE)
    c = np.concatenate([[0], np.cumsum(np.sum(k ** 2, axis=1))])
    n, hop = int(seconds * RATE), RATE // 2
    s = np.arange(0, len(k) - n, hop)
    return -0.691 + 10 * np.log10((c[s + n] - c[s]).max() / n + 1e-12)


def limit(x, ceiling, reach=.006):
    """Peaks only, looking ahead: the gain is already down when the peak arrives."""
    from scipy.ndimage import maximum_filter1d
    n = int(reach * RATE) * 2 + 1
    need = np.minimum(1, ceiling / (np.abs(x).max(axis=1) + 1e-12))
    w = np.hanning(n)
    held = np.pad(-maximum_filter1d(-need, n), n // 2, mode="edge")
    gain = np.convolve(held, w / w.sum(), "valid")
    return x * gain[:, None], gain


def doubled(x):
    """The one voice, with itself a few hundredths of a second and a few cents away at either side, quieter."""
    n = np.arange(len(x))
    y = x.astype(np.float64)
    for side, (late, depth, rate) in enumerate(((.021, .0016, .31), (.031, .0019, .23))):
        when = n - (late + depth * np.sin(2 * np.pi * rate * n / RATE + side)) * RATE
        y[:, side] += .42 * np.interp(when, n, x[:, side], left=0)
    return y


def treat(item):
    name, setting = item
    loud, low, high, hall, far, width = setting
    x = np.load(os.path.join(PARTS, name + ".npy")).astype(np.float64)
    x = P.highpass(x, low)
    if high:
        x = x + (10 ** (high[1] / 20) - 1) * P.highpass(x, high[0], 1)
    mid, side = x.mean(axis=1), (x[:, 0] - x[:, 1]) / 2 * width
    x = np.stack([mid + side, mid - side], axis=1)
    if name == "ticking":
        x = x + P.echoes(x, .72, .5)
    if name.startswith("voice"):                                              # sung twice, once from each side
        x = doubled(x)
    if name in ("piano_lead", "vibes"):
        x = x + P.echoes(x, 1.45, .28, 4, 1800) * .7
    if name.startswith("voice"):                                              # the whole call comes back, three beats on
        x = x + P.echoes(x, 2.86, .4, 3, 2600)
    x = x * P.db(loud - loudest(x))
    if name in GIVE_WAY:
        x = x * P.db(-GIVE_WAY[name] * calling())[:, None]
    if name in ("piano_lead", "piano_hands", "drums"):
        x = limit(x, .36, .02)[0]                                             # the few hardest blows, before the glue hears them
    np.save(os.path.join(PARTS, "_" + name + ".npy"), x.astype(np.float32))
    return name


def room(kind):
    """Everything sent to one room, in that room."""
    send = np.zeros((FRAMES, 2))
    for name, s in DESK.items():
        amount = s[3] if kind == "hall" else s[4]
        if amount:
            send += np.load(os.path.join(PARTS, "_" + name + ".npy")) * amount
    if kind == "hall":
        return P.reverb(send, 180, 8000, low=3.4, high=1.0, predelay=.03, seed=21)
    return P.reverb(send, 240, 5500, low=8.0, high=1.8, predelay=.06, seed=22, build=.12)


def mix(pool):
    list(pool.map(treat, DESK.items()))
    dry = np.zeros((FRAMES, 2))
    for name in DESK:
        dry += np.load(os.path.join(PARTS, "_" + name + ".npy"))
    hall, far = pool.map(room, ["hall", "far"])
    x = dry + hall + far
    # The one master fader ride: the last tail falls to nothing.
    t = np.arange(FRAMES) / RATE
    x *= (np.cos(np.clip((t - (LENGTH + TAIL - 6)) / 5.9, 0, 1) * np.pi / 2) ** 2)[:, None]
    return master(x)


def master(x, lufs=-17.5, ceiling=.86):
    from scipy.signal import lfilter
    x = P.highpass(x, 24)
    x = x + (10 ** (4 / 20) - 1) * P.highpass(x, 5000, 1)                     # air
    x = x - .28 * P.highpass(P.lowpass(x, 850, 1), 270, 1)                    # less of the crowded middle
    # Glue: slow and shallow, so the build stays a build.
    level = P.measure.lufs(x, RATE)
    x = x * P.db(lufs - level)
    power = np.mean(x ** 2, axis=1)
    a = np.exp(-1 / (.25 * RATE))
    env = 10 * np.log10(lfilter([1 - a], [1, -a], power) + 1e-12)
    over = np.maximum(0, env + 17)
    x = x * (10 ** (-(over * .3) / 20))[:, None]
    x = x * P.db(lufs - P.measure.lufs(x, RATE))
    x = limit(x, ceiling * 1.25, .04)[0]                                      # the downbeats, gently
    x, gain = limit(x, ceiling)                                               # should have almost nothing to do
    print("limiter: %.1f dB at most, working %.1f%% of the time" % (20 * np.log10(gain.min()), 100 * np.mean(gain < .99)))
    return np.clip(x, -ceiling, ceiling)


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
    print("%.1f s and a %.0f s tail" % (LENGTH, TAIL))
    only = next((a.split(",") for a in sys.argv[sys.argv.index("--only") + 1:][:1]), None) if "--only" in sys.argv else None
    with ProcessPoolExecutor(8) as pool:
        if "--mix" not in sys.argv:
            print("; ".join(pool.map(play, only or PLAYED)))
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
