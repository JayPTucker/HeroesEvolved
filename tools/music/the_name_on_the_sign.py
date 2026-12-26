"""The Name on the Sign: Claire comes home to Peter's shop (reborn/ReunionGeometry; Volume Two, Chapter Two). D minor, and F major when she
has hold of him. A bar is 3.53 seconds (68 beats a minute), stretched where the film waits.

    py -3 -I tools/music/the_name_on_the_sign.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/the_name_on_the_sign.wav and .mp3.

The clock is the film's own: seconds from its first tick, so a beat of ReunionGeometry at tick n is n / 20 here. The bars were laid through the
beats (BARS), and nearly every one falls on something: the light coming up on the shop, the string going out of his hands, "You're late", his
turning round, her arms round him, their letting go, his seeing her sleeve, "You can't heal any more", "I'll show you".

THE TUNE has the gesture of What the Sky Let Go in it, a leap up of a sixth and a fall by steps, because they fell out of the same sky. The
piano has it alone as he turns round; with her arms round him everyone has it, in the major; and it stops one note short of home, as the
wake-up song did, because he has seen her sleeve. The note it wants is an F, and it gets it at last under "There's only one man in town who
can do it". Wood begins to tick when she is told that she can be hurt: that is what a clock is to somebody who never needed one.

Over it the man calls (CALLS): far off while he won't turn round, once near, in the embrace, and far off again for what she has lost.

Played on recorded instruments (players.py); the only oscillator is a sine under the basses. The voice is a real singer's held notes (voice.py;
VocalSet 1.2, CC BY 4.0: credit it where this ships).
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import players as P  # noqa: E402  (first: it puts build/audio-tools on the path)
import numpy as np  # noqa: E402

import desk  # noqa: E402
import how_it_ends as before  # noqa: E402

RATE = P.RATE
human = before.human
# Where each bar begins, in the film's seconds. 0 to 5 are before he turns; 6 to 9 the piano's; 10 to 12 the embrace; 15 is her sleeve.
BARS = [0, 2.5, 6.0, 9.75, 13.1, 16.55, 20.2, 23.75, 27.25, 30.8, 34.3, 37.8, 41.3, 44.8, 48.4, 52.6, 56.2, 59.9, 63.6, 67.2, 70.9, 74.55, 78.2, 81.8, 85.4, 88.95, 92.5]
LENGTH, FILM_ENDS = 98.5, 92.8
FRAMES = int(LENGTH * RATE)


def blank():
    return np.zeros((FRAMES, 2), np.float32)


def at(bar, beat=0.0):
    k = bar + beat / 4
    return float(np.interp(k, range(len(BARS)), BARS)) if k <= len(BARS) - 1 else BARS[-1] + (k - len(BARS) + 1) * 3.53


def span(bar, beat, length):
    return at(bar, beat + length) - at(bar, beat)


# (bar, beat, basses, cellos, violas); None rests.
CHORDS = [
    (2, 0, None, ["D3", "A3"], [None, None]), (3, .3, "D2", ["D3", "A3"], ["C4", "E4"]), (4, 0, "D2", ["D3", "Bb3"], ["D4", "F4"]), (5, 0, "Bb1", ["Bb2", "F3"], ["D4", "F4"]),
    (6, 0, "D2", ["D3", "A3"], ["C4", "F4"]), (7, 0, "Bb1", ["Bb2", "F3"], ["A3", "D4"]), (8, 0, "A1", ["A2", "F3"], ["C4", "F4"]), (9, 0, "C2", ["C3", "G3"], ["D4", "F4"]), (9, 2, "C2", ["C3", "G3"], ["C4", "E4"]),
    (10, 0, "F1", ["F2", "C3"], ["A3", "F4"]), (11, 0, "E1", ["G2", "C3"], ["G3", "E4"]), (11, 2, "D1", ["A2", "D3"], ["A3", "F4"]), (12, 0, "Bb1", ["Bb2", "F3"], ["D4", "F4"]), (13, 0, "C2", ["C3", "G3"], ["D4", "F4"]), (13, 2, "C2", ["C3", "G3"], ["C4", "E4"]),
    (14, 0, "A1", ["A2", "E3"], ["G3", "C4"]), (15, 0, "Eb2", ["Bb2", "Eb3"], ["G3", "D4"]), (16, 0, "C2", ["C3", "Eb3"], ["G3", "D4"]), (17, 0, "D2", ["A2", "D3"], ["F3", "C4"]), (18, 0, None, [None, "A2"], ["A3", "C4"]),
    (19, 0, "Bb1", ["Bb2", "F3"], ["A3", "D4"]), (20, 0, "G1", ["G2", "D3"], ["F3", "Bb3"]), (21, 0, "A1", ["A2", "E3"], ["G3", "D4"]), (21, 2, "A1", ["A2", "E3"], ["G3", "Db4"]),
    (22, 0, "F1", ["F2", "C3"], ["A3", "C4"]), (23, 0, "Bb1", ["Bb2", "F3"], ["Bb3", "D4"]), (23, 2, "C2", ["C3", "G3"], ["Bb3", "E4"]), (24, 0, "F1", ["F2", "C3"], ["A3", "C4"]), (25, 0, "Bb1", ["Bb2", "F3"], ["A3", "D4"]),
    (26, 0, "D2", ["D3", "A3"], ["C4", "E4"]),
]
SWELL = [(0, .15), (6, .2), (9.8, .28), (16.5, .32), (20.2, .28), (27.2, .4), (33, .56), (34.6, .8), (41.3, .96), (44.8, .74), (48.4, .42), (52.6, .4), (56, .5), (60, .5), (63.4, .3), (67, .3), (74, .42),
         (78.2, .4), (81.8, .52), (85.4, .48), (89, .4), (92.5, .34), (95, .18), (LENGTH, 0)]

# The tune: (bar, beat, note, beats, weight). The piano alone, then everyone, then the piano that can't finish it; and the end of it.
ALONE = [(5, 3.5, "A4", .5, -.06), (6, 0, "F5", 2, .06), (6, 2, "E5", 1, 0), (6, 3, "C5", 1, -.04), (7, 0, "D5", 3, .02), (7, 3, "A4", 1, -.06),
         (8, 0, "F5", 2, .07), (8, 2, "G5", 1, .02), (8, 3, "A5", 1, .04), (9, 0, "G5", 3.3, .03), (9, 3.5, "C5", .5, -.04)]
ALL = [(10, 0, "A5", 2, .1), (10, 2, "G5", 1, 0), (10, 3, "F5", 1, 0), (11, 0, "G5", 2.5, .04), (11, 2.5, "A5", .5, .02), (11, 3, "C6", 1, .08), (12, 0, "D6", 2, .15), (12, 2, "C6", 1, .08), (12, 3, "A5", 1, .02), (13, 0, "G5", 3.5, .02)]
SHORT = [(14, 0, "E5", 2, .02), (14, 2, "D5", 1, -.02), (14, 3, "C5", 1, -.04), (15, 0, "D5", 3.5, 0)]
HOME = [(22, 0, "A4", 2, .05), (22, 2, "G4", 1, 0), (22, 3, "F4", 1, -.02), (23, 0, "Bb4", 1.5, .06), (23, 1.5, "A4", .5, 0), (23, 2, "G4", 2, .02), (24, 0, "F4", 4, .05)]
LAST = [(25, 0, "F5", 2, -.06), (25, 2, "E5", 1, -.09), (25, 3, "C5", 1, -.11), (26, 0, "A4", 6, -.12)]
# The left hand while it is alone: four notes a bar.
LEFT = {6: "D2 A2 F3 A2", 7: "Bb1 F2 D3 F2", 8: "A1 F2 C3 F2", 9: "C2 G2 E3 G2", 14: "A1 E2 C3 G2", 22: "F2 C3 A3 C3", 23: "Bb1 F2 C3 G2", 24: "F2 C3 A3 C3", 25: "Bb1 F2 D3 A2"}
ROLL = {10: "A3 C4 F4 A4", 11: "G3 C4 E4 G4", 12: "Bb3 D4 F4 Bb4", 13: "G3 C4 D4 G4"}


def swell(t):
    return float(np.interp(t, [q[0] for q in SWELL], [q[1] for q in SWELL]))


def harmony():
    return [(at(b, bt), [n for n in [low] + c + v if n]) for b, bt, low, c, v in CHORDS]


def melody():
    return [(at(b, bt), P.midi(n), span(b, bt, ln)) for b, bt, n, ln, _ in ALONE + ALL + SHORT + HOME + LAST]


def beds():
    """The section holding the chords. A note two chords share stays under one bow, and every change is a crossfade."""
    bed, low, sub = blank(), blank(), blank()
    s = {"basses": P.Strings("basses", .15, .1, 11), "cellos": P.Strings("cellos", .3, .28, 12), "violas": P.Strings("violas", .35, -.12, 13)}
    starts = [at(c[0], c[1]) for c in CHORDS] + [LENGTH - 2.5]
    for name, notes in [("basses", [c[2] for c in CHORDS])] + [(n, [c[k][v] for c in CHORDS]) for n, k in (("cellos", 3), ("violas", 4)) for v in range(2)]:
        i = 0
        while i < len(notes):
            j = i + 1
            while j < len(notes) and notes[j] == notes[i] and starts[j] - starts[i] < 14:
                j += 1
            if notes[i]:
                a, b = starts[i], starts[j]
                fresh, leaves = i == 0 or not notes[i - 1], j == len(notes) or not notes[j]
                early = 0 if fresh else .28
                shape = [(t - a + early, swell(t)) for t in np.arange(a - early, b + 2.6, .2)]
                s[name].play(low if name == "basses" else bed, max(0, a - early), notes[i], b - a + early + (0 if leaves else .3), shape, attack=1.3 if fresh else .5, release=2.2 if leaves else .8)
            i = j
    for k, c in enumerate(CHORDS):                                             # a sine under the basses, felt more than heard
        if not c[2]:
            continue
        n, a, b = P.midi(c[2]), starts[k], starts[k + 1]
        while n > 33:
            n -= 12
        t = np.arange(int((b - a + .5) * RATE)) / RATE
        env = np.sin(np.clip(t / .3, 0, 1) * np.pi / 2) ** 2 * np.cos(np.clip((t - (b - a) + .05) / .5, 0, 1) * np.pi / 2) ** 2
        x = np.sin(2 * np.pi * P.hz(n) * t) * env * .1 * 10 ** (-24 * (1 - swell(a)) / 20)
        P.put(sub, a, np.stack([x, x], axis=1).astype(np.float32))
    return {"bed": bed, "basses": low, "sub": sub}


def piano():
    lead, hands = blank(), blank()
    p = P.Piano()
    rng = np.random.default_rng(43)

    def play(out, t, note, ring, v, pan=None):
        p.play(out, max(0, t + human(rng)), note, ring, v + rng.uniform(-.015, .015), pan=pan)

    def tune(notes, base, double=None, octave=0):
        for b, bt, n, ln, w in notes:
            t, ring = at(b, bt) + (.012 if bt == 0 else 0), span(b, bt, ln) + (.5 if ln < 2 else 1)
            play(lead, t, P.midi(n) + 12 * octave, ring, base + w, .08)
            if double:
                play(lead, t - .008, P.midi(n) - 12 + 12 * octave, ring, base + w - double, -.02)

    # She is looking at an old man's back: a few notes that haven't found the tune.
    for b, bt, n, v in [(0, .6, "A5", .32), (1, 0, "E5", .34), (1, 2, "D5", .3), (2, .4, "A4", .4), (2, 2, "C5", .36), (3, .3, "D4", .42), (3, 2.4, "E5", .34), (4, 0, "F5", .4), (4, 2, "D5", .34), (5, 0, "D5", .42), (5, 1.6, "C5", .34)]:
        play(lead, at(b, bt), n, 4.5, v, .15)
    play(hands, at(3, .3), "D2", 7, .46)                                       # the string goes out of his hands
    play(hands, at(5), "Bb1", 4, .42)
    tune(ALONE, .56, octave=-1)                                                # low, close to the hands
    tune(ALL, .64, double=.08)
    tune(SHORT, .5, octave=-1)
    tune(HOME, .54)
    tune(LAST, .47)
    for bar, names in LEFT.items():
        base = .41 if bar < 14 else .37 if bar == 14 else .42
        for k, n in enumerate(names.split()):
            play(hands, at(bar, k), n, span(bar, k, 4 - k) + .15, base + (.03, -.03, 0, -.06)[k])
    for bar, names in ROLL.items():                                            # her arms are round him
        low, names = P.midi({10: "F1", 11: "E1", 12: "Bb1", 13: "C2"}[bar]), names.split()
        play(hands, at(bar), low, span(bar, 0, 4), .56 if bar < 13 else .46)
        play(hands, at(bar), low + 12, span(bar, 0, 4), .52 if bar < 13 else .42)
        for k in range(8 if bar == 13 else 16):
            step = .5 if bar == 13 else .25
            n = P.midi(names[(0, 1, 2, 3, 2, 1, 2, 3, 0, 1, 2, 3, 2, 3, 2, 1)[k]])
            n += {52: 1, 43: 2, 55: 2}.get(n, 0) if bar == 11 and k * step >= 2 else 0   # (C over E turns into D minor half way)
            play(hands, at(bar, k * step), n, span(bar, k * step, 1), (.42 if bar < 13 else .36) + (.04 if k % 4 == 0 else 0))
    play(hands, at(15), "Eb2", 6, .5)                                          # her sleeve
    play(hands, at(17), "D2", 5, .5)                                           # "It's gone."
    play(hands, at(18), "A2", 6, .36)
    for b, bt, n, v in [(18, 1, "E5", .34), (19, 1, "D5", .36), (19, 3, "F5", .33), (20, 1, "D5", .36), (20, 3, "Bb4", .34), (21, 0, "A4", .4), (21, 2, "E5", .34)]:
        play(lead, at(b, bt), n, 3.6, v, .1)
    play(hands, at(26), "D2", 7, .38)
    return {"piano_lead": lead, "piano_hands": hands}


def violins():
    """One of them, high, over what nobody is saying; the tune with everyone; and the light on it at the end."""
    out = blank()
    hi, mid = P.Strings("violins", .4, -.25, 19), P.Strings("violas", .35, 0, 20)
    song = [(at(b, bt), P.midi(n), span(b, bt, ln)) for b, bt, n, ln, _ in [ALONE[-1]] + ALL]
    dyn = [(at(9, 3), .4), (at(10), .7), (at(10, 3), .66), (at(11), .74), (at(12), .98), (at(12, 3), .8), (at(13), .66), (at(13, 3), .3), (at(14), .12)]
    hi.line(out, song, dyn, attack=.17, overlap=.26, first=.4, last=1.8)
    mid.line(out, [(t, n - 12, s) for t, n, s in song], [(t, v * .9) for t, v in dyn], attack=.18, overlap=.28, first=.4, last=1.8)
    for a, b, n, v in [(at(4), at(6), "A5", .3), (at(17, 2), at(19, 1), "A5", .52), (at(21), at(22), "E5", .3), (at(24), at(25), "C6", .22), (at(25), at(26, 1), "A5", .2)]:
        hi.play(out, a, n, b - a, [(0, .05), ((b - a) * .5, v), (b - a, .06)], attack=1.2, release=1.8)
    home = [(at(b, bt), P.midi(n) + 12, span(b, bt, ln)) for b, bt, n, ln, _ in HOME]
    hi.line(out, home, [(at(22), .2), (at(23), .42), (at(24), .4), (at(25), .1)], attack=.2, overlap=.3, first=.8, last=1.6)
    return {"violins": out}


# The cellos' own line: under the piano as he comes to her; what he has to tell her; and along with the end of the tune.
SONG = [(8, 0, "C4", 2, .4), (8, 2, "D4", 1, .42), (8, 3, "F4", 1, .46), (9, 0, "D4", 2, .5), (9, 2, "E4", 2, .56), (10, 0, "F4", 2, .66), (10, 2, "C4", 2, .6), (11, 0, "E4", 2, .62), (11, 2, "F4", 2, .68), (12, 0, "F4", 2, .8), (12, 2, "D4", 2, .7),
        (13, 0, "D4", 2, .56), (13, 2, "E4", 1.5, .44)]
TELLS = [(15, 1, "G3", 1, .4), (15, 2, "Bb3", 2, .46), (16, 0, "C4", 2.5, .54), (16, 2.5, "D4", .5, .5), (16, 3, "C4", 1, .5), (17, 0, "A3", 2, .52), (17, 2, "F3", 2, .4)]
WITH = [(22, 0, "C4", 4, .36), (23, 0, "D4", 2, .44), (23, 2, "E4", 2, .46), (24, 0, "C4", 3.5, .38)]


def cellos():
    out, motor = blank(), blank()
    c = P.Strings("cellos", .3, .2, 17)
    for notes in (SONG, TELLS, WITH):
        c.line(out, [(at(b, bt), P.midi(n), span(b, bt, ln)) for b, bt, n, ln, _ in notes], [(at(b, bt) + .3, v) for b, bt, _, _, v in notes], attack=.22, overlap=.3, first=.9, last=1.8)
    rng = np.random.default_rng(71)
    d = P.Strings("violas", .3, -.2, 18)                                       # the series' own habit: short bows that keep going under it all
    for bar, names in {10: "F3 C4 A3 C4", 11: "E3 C4 G3 C4", 12: "F3 D4 Bb3 D4", 13: "E3 C4 G3 C4"}.items():
        for k in range(16 if bar < 13 else 10):
            n = names.split()[k % 4]
            if bar == 11 and k >= 8:
                n = "D3 A3 F3 A3".split()[k % 4]
            v = (.42 if bar < 12 else .5) if bar < 13 else .4 - .025 * k
            (c if k % 2 == 0 else d).play(motor, at(bar, k * .25) + human(rng, .004), n, .16, v + (.06 if k % 4 == 0 else 0), attack=.03, release=.16)
    return {"cello_song": out, "motor": motor}


def horns():
    out = blank()
    h = P.Strings("horns", .25, -.15, 23)
    for a, b, notes, v, w in [(at(9, 2), at(10), ["C3", "G3"], .22, .42), (at(10), at(11), ["C3", "F3", "A3"], .46, .48), (at(11), at(12), ["C3", "G3"], .46, .5), (at(12), at(13), ["D3", "F3", "Bb3"], .62, .56),
                              (at(13), at(13, 3), ["C3", "G3"], .44, .2), (at(23), at(24), ["D3", "F3"], .26, .3), (at(24), at(25), ["C3", "F3"], .3, .2)]:
        for n in notes:
            h.play(out, a - .08, n, b - a + .15, [(0, v), (b - a, w)], attack=.5, release=1.0)
    return {"horns": out}


TICK = {19: "D4 A4 D5 F5", 20: "D4 Bb4 D5 F5", 21: "E4 A4 D5 E5", 22: "F4 A4 C5 F5", 23: "F4 Bb4 D5 F5", 24: "F4 A4 C5 F5", 25: "F4 A4 D5 F5"}
ORDER = [0, 2, 1, 3, 0, 2, 3, 1]


def ticking():
    """A clock, from the moment she is told that she needs one."""
    rng = np.random.default_rng(29)
    out, far = blank(), blank()
    m, k, h = P.Struck("marimba", .15, 31), P.Struck("kalimba", .1, 32), P.Struck("vibes", .2, 33)
    for bar, names in TICK.items():
        names, soft = names.split(), {19: -.08, 24: -.04, 25: -.1}.get(bar, 0)
        for e in range(8 if bar < 25 else 6):
            n = names[ORDER[e]]
            if bar == 23 and e >= 4:
                n = "G4 C5 E5 G5".split()[ORDER[e]]
            m.play(out, at(bar, e * .5) + human(rng), n, .4 + soft + (.05 if e % 4 == 0 else 0) + rng.uniform(-.04, .04), 2.5, -.3, 2600)
            if e % 2:
                k.play(out, at(bar, e * .5) + .004, P.midi(n) + 12 if P.midi(n) < 65 else n, .3 + soft, 2.5, .3, 3200)
    for b, bt, n, v in [(0, 0, "D5", .26), (1, .6, "A5", .24), (2, 3, "E5", .2), (4, 1, "D6", .2), (15, .5, "D6", .24), (18, 0, "A5", .26), (24, 1, "C6", .22), (26, .5, "E5", .24)]:
        h.play(far, at(b, bt), n, v, 8, -.3 if bt else .3, 6000)
    return {"ticking": out, "vibes": far}


AIR = [(0, at(3), ["D4", "A4"], .4, 1.6, 2.5), (at(2, 2), at(6), ["D4", "A4", "E5"], .42, 3, 2), (at(8), at(10), ["C4", "F4"], .36, 3, 1.5), (at(10), at(12), ["F4", "C5"], .56, 1.4, 1.5), (at(12), at(14), ["F4", "D5"], .62, 1.2, 2.5),
       (at(15), at(17), ["D4", "G4"], .42, 1.6, 2), (at(17), at(19, 2), ["D4", "A4"], .46, 2, 3), (at(22), at(25), ["F4", "C5"], .4, 2, 2.5), (at(25), at(26, 3), ["D4", "A4"], .36, 2, 3)]
CROWD = [(at(10), at(12), ["C3", "F3", "A3"], "ah", .5, 1.6, 1.4), (at(12), at(13, 2), ["D3", "F3", "Bb3"], "ah", .66, 1, 2.2)]
# The man (voice.py): his back; her arms; what she has lost; and as they go.
CALLS = [(at(4) + .2, [("Bb4", .32), ("C5", 2.1), ("Bb4", 1.5)], .4, "far"), (at(10) + .95, [("C5", .32), ("D5", 2.23), ("C5", 1.7)], .85, "near"),
         (at(18) + .45, [("C5", .32), ("D5", 1.75), ("C5", .5), ("Bb4", .4), ("A4", 1.7)], .5, "far"), (at(25) + .4, [("A4", .32), ("C5", 2.1), ("A4", 1.9)], .4, "far")]


def air():
    out = blank()
    for i, (a, b, notes, level, up, down) in enumerate(AIR):
        P.cloud(out, max(0, a - .4), b - a + .4, notes, "violins", level, up, down, .6, 2300, seed=270 + i)
        P.cloud(out, max(0, a - .4), b - a + .4, [P.midi(n) - 12 for n in notes[:2]], "cellos", level, up, down, .6, 1200, seed=310 + i)
    return {"air": out}


def crowd():
    out = blank()
    for i, (a, b, notes, vowel, level, up, down) in enumerate(CROWD):
        P.cloud(out, a, b - a, notes, "choir:" + vowel, level, up, down, .35, 2800, seed=348 + i, side=.75)
    return {"voices": out}


def singer():
    import voice
    parts = voice.sing(CALLS, FRAMES, harmony=harmony(), seed=276)
    return {name: parts[name] for name in ("voice", "voice_low", "voice_far", "answer")}


def drums():
    """Hardly any: it is a small shop. A breath of a cymbal into the embrace, and a heart under it."""
    import kit
    out, metal = blank(), blank()
    bass = kit.hits("bass_drum")
    for t, v in [(at(10), .62), (at(11), .4), (at(12), .74), (at(12, 2), .4), (at(13), .5), (at(15), .4)]:
        P.put(out, t, P.lowpass(P.seated(bass.render(v), .15), 240, 2) * P.db(-22 * (1 - v)))
    x, rate = kit.orchestra.read(os.path.join(kit.VCSL, "Idiophones", "Struck Idiophones", "Suspended Cymbal 1", "susCymb1_cresc_4s.wav"))
    x = P.lowpass(P.seated(P.pitched(x, rate / RATE), .3), 4500, 1)
    x = x * P.db(P.REF - P.loudness(x))
    top = int(np.argmax(np.convolve(np.abs(x).max(axis=1), np.ones(2000) / 2000, "same"))) / RATE
    for t, gain in ((at(10), -12), (at(12), -9)):
        P.put(metal, t - top, x, .15, P.db(gain))
    return {"drums": out, "cymbal": metal}


PLAYED = {"piano": piano, "singer": singer, "beds": beds, "violins": violins, "cellos": cellos, "horns": horns, "ticking": ticking, "air": air, "crowd": crowd, "drums": drums}
# bus: (loudness of its loudest ten seconds in LUFS, low cut, high shelf corner and dB, hall, far, width)
DESK = {
    "piano_lead": (-20.5, 80, (4000, .5), .36, .20, 1.0), "piano_hands": (-23, 30, (2500, -2), .30, .10, 1.2), "bed": (-23, 55, (2800, -1), .40, .12, 1.15),
    "basses": (-23.5, 28, (900, -5), .14, .0, .9), "cello_song": (-24, 60, (3000, -1), .42, .12, 1.0), "motor": (-30, 70, (3000, 1), .24, .05, 1.1),
    "voice": (-19.5, 130, None, .62, .36, 1.0), "voice_far": (-33, 150, None, .70, .9, 1.0), "answer": (-31, 150, None, .5, .3, 1.0), "violins": (-22, 150, (3200, -1.5), .48, .22, 1.1),
    "horns": (-27, 80, (2200, -1), .55, .22, 1.1), "ticking": (-29, 150, (3500, 0), .30, .18, 1.2), "vibes": (-35, 250, (4000, 0), .35, .8, 1.2),
    "air": (-29, 140, (2500, 0), .25, .30, 1.2), "voices": (-29, 130, (3000, 0), .40, .45, 1.25), "sub": (-26.5, 24, None, 0, 0, 0),
    "drums": (-28, 26, (1800, -1), .30, .16, .9), "cymbal": (-37, 300, (6000, 0), .35, .15, 1.0),
}
GIVE_WAY = {"violins": 4, "cello_song": 3, "voices": 4, "horns": 3, "piano_lead": 2, "bed": 1.5, "piano_hands": 1}
SCORE = desk.Score("the_name_on_the_sign", LENGTH, PLAYED, DESK, [(LENGTH - .3, LENGTH, .25)], GIVE_WAY)

if __name__ == "__main__":
    SCORE.main()
