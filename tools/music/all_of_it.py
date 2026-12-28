"""All of It: how the lighthouse's keeper ends (reborn/Morning, client/reborn/MorningFilm; Volume Two, Chapter Two). D, with neither F in it, and then D major.

    py -3 -I tools/music/all_of_it.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/all_of_it.wav and .mp3. The clock is the film's own, seconds from its first tick.

All he has ever had of that land was a slice at a time, going round. THE LAMP is a note that goes round, from the left to the right, once a turn (TURNS, a second and a
half), and with every turn there is one more of them, each a fifth over the last: D, A, E, B. Nobody can say of those four whether they are happy. He sits down
in the third and the light comes up in the fourth. As the eye that was a man's opens the turn is held back, and has an F sharp in it, the first there has been; and when
the lids are up there are no turns any more, they all sound at once, and the sixth fifth, the C sharp, is the man's own (CALLS): once, near.

Then he puts his hat down, the tune comes down to him, and he is gone in the middle of it. The pole goes over on the last turn there is. What he leaves is the lens,
with the morning through it: the same fifths once more, a hand's breadth of them, on a harp.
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
GLASS, BEHIND, SITS, FACE, LOOKS, SEES, WIDE, LIT, GOES, EMPTY, TAPS, LENS, CHIME, BLACK, FILM_ENDS = 1.4, 2.2, 3.6, 5.2, 7.4, 8.7, 9.6, 10.2, 11.6, 11.8, 13.3, 14.1, 14.3, 15.8, 16.5
TURNS = [.7, 2.2, 3.7, 5.2, 6.7, SEES]
FIFTHS = ["D4", "A4", "E4", "B4", "F#5"]
LENGTH = 22.5
FRAMES = int(LENGTH * RATE)


def blank():
    return np.zeros((FRAMES, 2), np.float32)


CHORDS = [
    (0, "D1", ["D2", "A2"], [None, None]), (TURNS[3], "B1", ["B2", "D3"], [None, "E3"]), (TURNS[4], "A1", ["A2", "E3"], ["B3", "D4"]),
    (SEES, "G1", ["G2", "D3"], ["B3", "D4"]), (LIT, "F#1", ["F#2", "D3"], ["A3", "D4"]), (EMPTY - .05, "E1", ["E2", "B2"], ["G3", "D4"]), (12.55, "E1", ["E2", "B2"], ["G3", "B3"]), (TAPS, "A1", ["A2", "E3"], ["B3", "D4"]),
    (LENS, "D1", ["D2", "A2"], ["F#3", "D4"]),
]
SWELL = [(0, .2), (2.2, .26), (5.2, .3), (6.7, .4), (8.4, .46), (9.5, .8), (10.2, .78), (11.6, .56), (12.6, .46), (13.3, .36), (14.2, .42), (16.5, .4), (19, .24), (LENGTH, 0)]
# (from, note, seconds, weight)
TUNE = [(LIT + .1, "F#5", .7, .02), (11.0, "A5", .75, .05), (11.75, "G5", .5, 0), (12.25, "F#5", .3, -.02), (12.55, "E5", .75, -.02), (TAPS, "E5", .4, -.06), (13.7, "D5", .4, -.06), (LENS, "F#5", 2.6, -.02)]


def swell(t):
    return float(np.interp(t, [q[0] for q in SWELL], [q[1] for q in SWELL]))


def harmony():
    return [(t, [n for n in [low] + c + v if n]) for t, low, c, v in CHORDS]


def melody():
    return [(t, P.midi(n), s) for t, n, s, _ in TUNE]


def beds():
    return desk.held(FRAMES, CHORDS, swell, LENGTH - 2.8)


def lamp():
    """The notes that go round: a swell to a turn, from one side to the other, and the newest of them in front."""
    out = blank()
    v, w = P.Strings("violas", .15, 0, 101), P.Strings("violins", .15, 0, 102)
    for i, (a, b) in enumerate(zip(TURNS, TURNS[1:])):
        x = blank()
        top = [.52, .52, .53, .55, .58][i]
        for j, n in enumerate(FIFTHS[:i + 1]):
            loud = top - (0 if j == i else .16)
            (w if P.midi(n) > 66 else v).play(x, a - .1, n, b - a, [(0, .02), ((b - a) * .5, loud), ((b - a) * .95, .05)], attack=.3, release=.5)
        t = np.arange(FRAMES) / RATE
        side = np.interp(t, [a, b], [-.85, .85])
        both = x.mean(axis=1)
        out += np.stack([both * np.cos((side + 1) * np.pi / 4), both * np.sin((side + 1) * np.pi / 4)], axis=1).astype(np.float32) * 1.3
    # And all of them, everywhere.
    for n, p in [("D4", -.5), ("A4", .5), ("E5", -.2), ("B4", .3), ("F#5", 0)]:
        (w if P.midi(n) > 66 else v).play(out, SEES - .05, n, LIT - SEES + .5, [(0, .16), (WIDE - SEES, .62), (LIT - SEES + .5, .44)], attack=.5, release=1.1, pan=p)
    return {"lamp": out}


def piano():
    lead, hands = blank(), blank()
    p = P.Piano()
    rng = np.random.default_rng(103)

    def play(out, t, note, ring, v, pan=None):
        p.play(out, max(0, t + human(rng, .004)), note, ring, v + rng.uniform(-.012, .012), pan=pan)

    for i, (t, n) in enumerate(zip(TURNS, FIFTHS)):
        for j, m in enumerate(FIFTHS[:i + 1]):                                  # the ones there were, and then the new one
            play(hands if j < i else lead, t + .14 * j, m, 2.6, (.3 if j < i else .42) + .012 * i)
    for t, n, v in [(0, "D1", .4), (TURNS[1], "D2", .34), (TURNS[2], "D1", .38), (TURNS[3], "B0", .42), (TURNS[4], "A0", .46), (SEES, "G1", .5), (LIT, "F#1", .5), (LIT, "F#2", .4), (EMPTY - .05, "E1", .46), (TAPS, "A1", .36), (LENS, "D1", .42), (LENS, "D2", .34)]:
        play(hands, t, n, 4.5, v)
    for t, n, s, w in TUNE:
        play(lead, t, n, s + 1.2, .46 + w, .08)
    for t, n in [(LIT + .37, "A3"), (LIT + .75, "D4"), (EMPTY + .33, "B3"), (EMPTY + .7, "D4"), (TAPS + .4, "B3")]:
        play(hands, t, n, 1.6, .32)
    return {"piano_lead": lead, "piano_hands": hands}


def harp():
    h, g = P.Struck("harp", .3, 104), P.Struck("vibes", .3, 105)
    out, far = blank(), blank()
    for i, t in enumerate(TURNS[:5]):
        h.play(out, t, P.midi(FIFTHS[i]) - 12, .3, 4, -.4 + .2 * i, 3500)
    for k, n in enumerate(["G2", "D3", "A3", "E4", "B4", "F#5"]):                # up through all of them as the lids go
        h.play(out, SEES + .3 + .13 * k, n, .34 + .03 * k, 4, -.4 + .16 * k, 4500)
    for k, n in enumerate(["D4", "A4", "E5", "B5", "F#6"]):                      # and through the glass
        h.play(out, CHIME + .1 * k, n, .46 - .03 * k, 5, -.35 + .17 * k, 6000)
        g.play(far, CHIME + .1 * k, n, .3, 6, .35 - .17 * k, 6000)
    for k, n in enumerate(["D4", "A4", "E5"]):
        h.play(out, 17.3 + .34 * k, n, .26, 5, -.2 + .2 * k, 4000)
    return {"harp": out, "vibes": far}


def violins():
    out = blank()
    hi, lo = P.Strings("violins", .4, -.25, 106), P.Strings("violas", .35, .1, 107)
    line = [(t, P.midi(n), s) for t, n, s, _ in TUNE]
    dyn = [(LIT, .5), (11.2, .62), (12.2, .46), (13.3, .3), (14.1, .26), (15.4, .34), (17, .12)]
    hi.line(out, line, dyn, attack=.18, overlap=.28, first=.5, last=2.4)
    lo.line(out, [(t, n - 12, s) for t, n, s in line], [(t, v * .8) for t, v in dyn], attack=.18, overlap=.28, first=.5, last=2.4)
    hi.play(out, TURNS[3], "D6", SEES - TURNS[3], [(0, .03), (2, .2), (3.4, .26)], attack=1.6, release=.8)             # the first of the light
    hi.play(out, SEES, "D6", 1.8, [(0, .2), (.9, .5), (1.8, .3)], attack=.4, release=1.4)
    hi.play(out, LENS, "A5", 4.4, [(0, .04), (1.4, .22), (4.4, .05)], attack=1.2, release=2)
    return {"violins": out}


def low():
    out, horns = blank(), blank()
    c, h = P.Strings("cellos", .3, .2, 108), P.Strings("horns", .25, -.15, 109)
    c.line(out, [(SEES, P.midi("B3"), .75), (SEES + .75, P.midi("D4"), .75), (LIT, P.midi("A3"), 1.5), (EMPTY - .05, P.midi("G3"), 1.5), (TAPS, P.midi("E3"), .8), (LENS, P.midi("F#3"), 2.6)], [(SEES, .36), (WIDE, .62), (11, .5), (12.5, .4), (14.1, .26), (16.6, .16)], attack=.2, overlap=.3, first=.6, last=1.8)
    for a, b, notes, v, w in [(SEES + .1, LIT, ["G3", "D4"], .22, .5), (LIT, EMPTY, ["F#3", "D4"], .5, .3), (LENS, 17, ["D3", "A3"], .16, .26)]:
        for n in notes:
            h.play(horns, a - .02, n, b - a + .1, [(0, v), (b - a, w)], attack=.5, release=1)
    return {"cello_song": out, "horns": horns}


AIR = [(0, FACE + .4, ["D4", "A4"], .34, 1.4, 1.4), (FACE - .4, SEES + .2, ["D4", "A4"], .42, 1.6, .8), (SEES - .2, 12.2, ["D5", "A4"], .6, 1, 1.6), (11.6, LENS + .4, ["B4", "E4"], .44, .8, 1), (LENS - .3, 21, ["D4", "A4"], .42, 1, 3.4)]
CROWD = [(SEES + .1, LIT, ["G3", "D4", "B3"], "ah", .56, .8, .5), (LIT - .1, EMPTY + .3, ["F#3", "D4", "A3"], "ah", .52, .4, 1.2), (LENS, 18.5, ["D3", "A3", "F#3"], "uh", .34, 1.2, 2.6)]
CALLS = [(SEES + .3, [("B4", .28), ("C#5", 1.28), ("A4", 1.05)], .72, "near")]


def air():
    out = blank()
    for i, (a, b, notes, level, up, down) in enumerate(AIR):
        P.cloud(out, max(0, a - .3), b - a + .3, notes, "violins", level, up, down, .6, 2300, seed=1010 + i)
        P.cloud(out, max(0, a - .3), b - a + .3, [P.midi(n) - 12 for n in notes[:2]], "cellos", level, up, down, .6, 1200, seed=1030 + i)
    return {"air": out}


def crowd():
    out = blank()
    for i, (a, b, notes, vowel, level, up, down) in enumerate(CROWD):
        P.cloud(out, a, b - a, notes, "choir:" + vowel, level, up, down, .35, 2800, seed=1050 + i, side=.75)
    return {"voices": out}


def singer():
    import voice
    parts = voice.sing(CALLS, FRAMES, harmony=harmony(), seed=1016)
    return {name: parts[name] for name in ("voice", "voice_low", "voice_far", "answer")}


def drums():
    import kit
    out, metal = blank(), blank()
    bass = kit.hits("bass_drum")
    for t, v in [(q, .36 + .02 * i) for i, q in enumerate(TURNS[:5])] + [(SEES, .46), (LIT, .5), (TAPS, .3)]:
        P.put(out, t, P.lowpass(P.seated(bass.render(v), .15), 260, 2) * P.db(-22 * (1 - v)))
    x, rate = kit.orchestra.read(os.path.join(kit.VCSL, "Idiophones", "Struck Idiophones", "Suspended Cymbal 1", "susCymb1_cresc_4s.wav"))
    x = P.lowpass(P.seated(P.pitched(x, rate / RATE), .3), 4500, 1)
    x = x * P.db(P.REF - P.loudness(x))
    top = int(np.argmax(np.convolve(np.abs(x).max(axis=1), np.ones(2000) / 2000, "same"))) / RATE
    P.put(metal, WIDE - top, x, .15, P.db(-13))
    return {"drums": out, "cymbal": metal}


PLAYED = {"piano": piano, "singer": singer, "beds": beds, "lamp": lamp, "violins": violins, "low": low, "harp": harp, "air": air, "crowd": crowd, "drums": drums}
# bus: (loudness of its loudest ten seconds in LUFS, low cut, high shelf corner and dB, hall, far, width)
DESK = {
    "piano_lead": (-24.5, 80, (4000, .5), .38, .22, 1.0), "piano_hands": (-26, 30, (2500, -2), .32, .12, 1.2), "bed": (-25, 55, (2800, -1), .42, .14, 1.15),
    "basses": (-25, 28, (900, -5), .14, .0, .9), "cello_song": (-26, 60, (3000, -1), .42, .12, 1.0), "lamp": (-25, 120, (3000, -.5), .45, .22, 1.0),
    "voice": (-22.5, 150, None, .42, .30, 1.0), "voice_far": (-28, 150, None, .70, .9, 1.0), "answer": (-32, 150, None, .5, .3, 1.0), "violins": (-25, 150, (3200, -1.5), .48, .22, 1.1),
    "horns": (-28.5, 80, (2200, -1), .55, .22, 1.1), "harp": (-28, 100, (4000, .5), .42, .3, 1.2), "vibes": (-35, 250, (4000, 0), .35, .8, 1.2),
    "air": (-29, 140, (2500, 0), .25, .30, 1.2), "voices": (-29, 130, (3000, 0), .40, .45, 1.25), "sub": (-27.5, 24, None, 0, 0, 0),
    "drums": (-30, 26, (1800, -1), .30, .16, .9), "cymbal": (-38, 300, (6000, 0), .35, .15, 1.0),
}
GIVE_WAY = {"violins": 4, "cello_song": 3, "voices": 4, "horns": 3, "piano_lead": 2, "bed": 1.5, "piano_hands": 1, "lamp": 2.5}
SCORE = desk.Score("all_of_it", LENGTH, PLAYED, DESK, [(LENGTH - .3, LENGTH, .25)], GIVE_WAY)
# The finished mix, evened out: (second, dB).
LEVEL = [(0, 3), (5.5, 2.5), (7.8, 1), (9.2, -2), (11.4, -2.5), (13, -1.5), (14.2, 0), (17, 1), (LENGTH, 1)]


def level(x):
    return x * P.db(np.interp(np.arange(len(x)) / RATE, [q[0] for q in LEVEL], [q[1] for q in LEVEL]))[:, None]


if __name__ == "__main__":
    SCORE.main(level)
