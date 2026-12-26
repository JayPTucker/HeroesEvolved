"""Is She In?: the night Guynorman comes to town, the first of its two films (reborn/NightGeometry.In; Volume Two, Chapter Two). D minor, with E flat rubbing on
the D whenever what he has become is in the picture. six_oclock.py is the second.

    py -3 -I tools/music/is_she_in.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/is_she_in.wav and .mp3. The clock is the film's own, seconds from its first tick.

THE LAMPS are voices. The street begins as one chord of eight, and with every lamp that goes out the highest of them stops: quicker and quicker, as
they do, until there are the basses and one thin high D. That D is the lamp that is left. It is there under everything after, and it goes when that lamp goes.
He asks after Lily to her own tune (nine_evenings.py), in the minor, on the music box it was on at supper. Peter and the others have a pulse. When he hears his
name and turns round, the man calls, near. Then the picture sticks, three times over, and so does the music: the same three notes of her tune, begun again
each time he begins again. The lamp goes; the arm comes down in the dark.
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
# The lamps, however many there are: the last eight before the one that stays go at these.
OUT = [2.1, 3.6, 5.1, 6.2, 7.0, 7.6, 8.05, 8.4]
ENTERS, STEPS, KNOCKS, INSIDE, OPENS, ASKS, PORCH, NOW, ACROSS, POLO, FACE, GUY = 8.8, [9.1 + .55 * i for i in range(5)], [12.0, 12.5, 13.0], 13.6, 14.9, 16.1, 20.65, 21.9, 25.0, 26.55, 28.7, 30.35
HEARD, ROUND, LOOKS, AGAIN, LAMP, FALLS, SMASH, FILM_ENDS = 32.15, 33.35, 35.35, [36.05, 36.9, 37.8], 39.25, 39.95, 40.3, 40.85
LENGTH = 46.5
FRAMES = int(LENGTH * RATE)
VOICES = ["C6", "A5", "F5", "D5", "C5", "A4", "F4", "D4"]
STAYS = "D6"


def blank():
    return np.zeros((FRAMES, 2), np.float32)


CHORDS = [
    (0, "D1", ["D2", "A2"], [None, None]), (OPENS, "D1", ["D2", "Ab2"], ["D3", "Eb3"]), (ASKS, "D1", ["D2", "G2"], ["D3", "Bb3"]), (ASKS + 2.2, "D1", ["D2", "A2"], ["C3", "F#3"]),
    (PORCH, "D1", ["D2", "A2"], ["F3", "A3"]), (23.2, "Bb1", ["Bb2", "F3"], ["F3", "D4"]), (ACROSS, "G1", ["G2", "D3"], ["G3", "D4"]), (POLO, "F1", ["F2", "C3"], ["A3", "C4"]), (FACE, "Bb1", ["Bb2", "F3"], ["A3", "D4"]),
    (GUY, "G1", ["G2", "D3"], ["Bb3", "D4"]), (HEARD, "D1", ["D2", "Eb2"], ["A3", "D4"]), (ROUND, "Ab1", ["Ab2", "Eb3"], ["Ab3", "C4"]), (LOOKS + .4, "D1", ["D2", "G2"], ["G3", "Bb3"]), (AGAIN[2], "Eb1", ["Eb2", "G2"], ["G3", "Bb3"]),
    (LAMP, "D1", ["D2", None], [None, None]), (SMASH, "D1", ["D2", "Eb2"], [None, None]), (FILM_ENDS + 1.6, "D1", ["D2", "A2"], [None, None]),
]
SWELL = [(0, .42), (3.6, .4), (8.4, .3), (11.6, .42), (13.2, .24), (14.9, .34), (16.1, .24), (20.4, .28), (21.9, .42), (25, .5), (26.6, .4), (28.7, .42), (30.4, .46), (32.2, .4), (33.4, .74), (35.4, .8), (36.1, .6), (37.8, .74), (39.1, .95), (39.4, .4),
         (40.2, .5), (40.4, .95), (41.4, .6), (43, .34), (LENGTH, 0)]
# (from, note, seconds, weight)
ASKED = [(16.3, "D5", 1, .02), (17.3, "Bb4", .5, 0), (17.8, "G4", .5, 0), (18.3, "A4", .5, 0), (18.8, "C5", .5, .01), (19.3, "A4", 1.2, -.02)]
STUCK = [(t + d, n, .28 if n != "G4" else .32, .05 * k) for k, t in enumerate(AGAIN) for d, n in ((0, "D5"), (.28, "Bb4"), (.56, "G4"))]
AFTER = [(42.3, "D5", 1.2, -.04)]
SAID = [(FACE, "D4", .9, .36), (29.6, "F4", .75, .42), (GUY, "Bb4", .6, .56), (30.95, "A4", .6, .54), (31.55, "G4", .65, .46), (32.2, "F4", 1.1, .3)]


def swell(t):
    return float(np.interp(t, [q[0] for q in SWELL], [q[1] for q in SWELL]))


def harmony():
    return [(t, [n for n in [low] + c + v if n]) for t, low, c, v in CHORDS]


def melody():
    return [(t, P.midi(n), s) for t, n, s, _ in ASKED + STUCK + AFTER + SAID]


def beds():
    return desk.held(FRAMES, CHORDS, swell, LENGTH - 3)


def lamps():
    """A voice to a lamp; and the one that stays."""
    out, one = blank(), blank()
    hi, mid = P.Strings("violins", .4, -.25, 61), P.Strings("violas", .35, .1, 62)
    for k, n in enumerate(VOICES):
        (hi if k < 5 else mid).play(out, 0, n, OUT[k], [(0, .08), (1.4, .4 - .02 * k), (max(1.5, OUT[k] - .1), .44 - .01 * k)], attack=1.4, release=.55)
    hi.play(one, .6, STAYS, LAMP - .6, [(0, .05), (2, .2), (8, .3), (11.6, .3), (15, .22), (20, .18), (31, .18), (34, .4), (LAMP - .7, .56)], attack=1.8, release=.12)
    return {"lamps": out, "one": one}


def piano():
    lead, hands = blank(), blank()
    p = P.Piano()
    rng = np.random.default_rng(63)

    def play(out, t, note, ring, v, pan=None):
        p.play(out, max(0, t + human(rng, .004)), note, ring, v + rng.uniform(-.012, .012), pan=pan)

    for k, n in enumerate(VOICES):                                             # each lamp as it goes, an octave down
        play(lead, OUT[k], P.midi(n) - 12, 3, .3 + .012 * k, .3 - .08 * k)
    for t, n, s, w in ASKED + AFTER:
        play(lead, t, P.midi(n) - 12, s + 1, .34 + w, .1)
    for t, n, s, w in STUCK:
        play(lead, t, n, .5, .5 + w, .08)
        play(lead, t, P.midi(n) - 12, .5, .44 + w, .02)
    for t, n, s, v in SAID:
        play(lead, t, n, s + .8, v - .1, .1)
    for t, n, v in [(.1, "D1", .44), (.1, "D2", .36), (8.4, "D1", .5), (OPENS, "D1", .4), (OPENS + .05, "Ab1", .3), (ASKS, "G2", .28), (18.3, "D2", .28), (PORCH, "D1", .42), (NOW, "D2", .42), (23.2, "Bb1", .42), (ACROSS, "G1", .46), (POLO, "F1", .36), (POLO + .8, "C3", .28),
                    (FACE, "Bb1", .38), (GUY, "G1", .42), (HEARD, "D1", .5), (ROUND, "Ab1", .72), (ROUND, "Eb2", .5), (LOOKS, "D1", .56), (SMASH, "D1", .84), (SMASH, "Eb1", .66), (SMASH, "D2", .7)]:
        play(hands, t, n, 4, v)
    for k, t in enumerate(AGAIN):
        for n in ("G1", "G2") if k < 2 else ("Eb1", "Eb2"):
            play(hands, t, n, 1 if k < 2 else 2, .54 + .07 * k)
    return {"piano_lead": lead, "piano_hands": hands}


def box():
    k = P.Struck("kalimba", .1, 64)
    v = P.Struck("vibes", .2, 65)
    rng = np.random.default_rng(66)
    out, far = blank(), blank()
    for t, n, s, w in ASKED + STUCK + AFTER:
        k.play(out, t + human(rng, .004), P.midi(n) + 12, .42 + w, 2.2 if s > .3 else .7, .25, 4200)
    for t, n, x in [(OUT[7] + .1, "D5", .22), (ASKS + .2, "D5", .2), (POLO, "A5", .24), (POLO + .55, "C6", .2), (42.3, "D5", .2)]:
        v.play(far, t, n, x, 5, -.3, 6000)
    return {"box": out, "vibes": far}


def cellos():
    song, motor = blank(), blank()
    c, d = P.Strings("cellos", .3, .2, 67), P.Strings("violas", .3, -.2, 68)
    c.line(song, [(t, P.midi(n), s) for t, n, s, _ in SAID], [(t, v + .06) for t, _, _, v in SAID] + [(33.2, .2)], attack=.14, overlap=.24, first=.5, last=.9)
    k = P.Strings("cellos", .25, .1, 69)
    rng = np.random.default_rng(70)
    for i, t in enumerate(STEPS):                                              # he comes up the street
        k.play(motor, t + human(rng, .004), "D2" if i % 2 == 0 else "Eb2", .3, .34 + .05 * i, attack=.03, release=.3)
    figure = [(PORCH + .15, "D3 A3 F3 A3"), (23.2, "Bb2 F3 D3 F3"), (ACROSS, "G2 D3 Bb2 D3"), (POLO, "F2 C3 A2 C3"), (FACE, None)]
    for (a, notes), (b, _) in zip(figure, figure[1:]):
        n = round((b - a) / .275)
        for j in range(n):
            t = a + j * (b - a) / n
            v = float(np.interp(t, [PORCH, NOW, ACROSS, POLO, FACE - .8, FACE], [.2, .38, .46, .36, .3, .14]))
            (c if j % 2 == 0 else d).play(motor, t + human(rng, .003), P.midi(notes.split()[j % 4]), .16, v + (.07 if j % 4 == 0 else 0), attack=.025, release=.14)
    for start, v in [(HEARD + .1, .5), (FILM_ENDS + .3, .56)]:                 # the king of the Endborn's two notes (the_landing.py)
        for at, n, s in [(0, "D2", .6), (.6, "Eb2", .3), (.9, "A2", .5 if start < 40 else 1.6)]:
            k.play(song, start + at, n, s, v, attack=.09, release=.4)
            k.play(song, start + at, P.midi(n) + 12, s, v - .1, attack=.09, release=.4)
    return {"cello_song": song, "motor": motor}


def violins():
    out = blank()
    hi, mid = P.Strings("violins", .4, -.2, 71), P.Strings("violas", .35, .05, 72)

    def hold(a, b, n, points, attack=1, release=1, who=hi):
        who.play(out, a, n, b - a, [(t - a, v) for t, v in points], attack=attack, release=release)

    hold(OPENS, ASKS + 2, "Eb5", [(14.9, .06), (15.8, .28), (18, .1)], .8, 1.2)
    hold(NOW, POLO, "A4", [(21.9, .12), (24.6, .34), (26.5, .26)], 1, .8)
    hold(ACROSS, POLO, "Bb4", [(25, .2), (26.5, .28)], .8, .6)
    hold(POLO, FACE, "C5", [(26.5, .24), (28.6, .22)], .6, .9)
    hold(FACE, HEARD, "D5", [(28.7, .16), (30.4, .36), (32.1, .3)], 1, .8)
    for n, v in (("Ab4", .72), ("Eb5", .78), ("C5", .7)):                      # all of him
        hold(ROUND - .1, AGAIN[0], n, [(33.3, v * .5), (34.2, v), (35.9, v * .85)], .5, .4)
    for k, t in enumerate(AGAIN):                                              # stuck
        for n in ("G4", "Bb4", "D5"):
            hold(t, AGAIN[k + 1] - .06 if k < 2 else LAMP, n, [(t, .56 + .1 * k), (t + .3, .4 + .1 * k)] + ([(LAMP - .1, .94)] if k == 2 else []), .03, .12 if k < 2 else .3)
    return {"violins": out}


def horns():
    out = blank()
    h = P.Strings("horns", .25, -.15, 73)
    for a, b, notes, v, w, attack, release in [(ROUND, AGAIN[0], ["C3", "Ab3"], .5, .8, .35, .4), (AGAIN[2], LAMP, ["Eb3", "G3", "Bb3"], .5, .95, .3, .3), (SMASH, SMASH + 1, ["D2", "D3"], .86, .4, .04, 1.4)]:
        for n in notes:
            h.play(out, a - .02, n, b - a + .1, [(0, v), (b - a, w)], attack=attack, release=release)
    return {"horns": out}


AIR = [(0, 8.6, ["D4", "A4"], .4, 1, 2.4), (8.4, OPENS, ["D4", "A4"], .3, 1.6, 1.4), (OPENS, PORCH + .4, ["D4", "Eb4"], .36, 1, 1.6), (PORCH, HEARD, ["D4", "F4"], .36, 1.4, 1.2), (HEARD, AGAIN[0], ["Eb4", "Ab4"], .54, 1.2, .6), (AGAIN[0], LAMP, ["G4", "D5"], .5, .4, .5),
       (LAMP - .3, 45, ["D4", "A4"], .36, .6, 3)]
CROWD = [(ENTERS, INSIDE, ["D3", "Eb3"], "uh", .4, 2.4, 1), (ROUND - .3, AGAIN[0], ["Eb3", "Ab3", "C4"], "ah", .7, .8, .6), (AGAIN[2], LAMP, ["G3", "Bb3", "Eb4"], "ah", .72, .6, .4), (SMASH, FILM_ENDS + 1.4, ["D3", "Eb3"], "oh", .6, .1, 2)]
CALLS = [(ROUND + .15, [("C5", .3), ("D5", 1.15), ("C5", .75)], .85, "near")]


def air():
    out = blank()
    for i, (a, b, notes, level, up, down) in enumerate(AIR):
        P.cloud(out, max(0, a - .3), b - a + .3, notes, "violins", level, up, down, .6, 2300, seed=670 + i)
        P.cloud(out, max(0, a - .3), b - a + .3, [P.midi(n) - 12 for n in notes[:2]], "cellos", level, up, down, .6, 1200, seed=690 + i)
    return {"air": out}


def crowd():
    out = blank()
    for i, (a, b, notes, vowel, level, up, down) in enumerate(CROWD):
        P.cloud(out, a, b - a, notes, "choir:" + vowel, level, up, down, .35, 2800, seed=710 + i, side=.75)
    return {"voices": out}


def singer():
    import voice
    parts = voice.sing(CALLS, FRAMES, harmony=harmony(), seed=676)
    return {name: parts[name] for name in ("voice", "voice_low", "voice_far", "answer")}


def drums():
    import kit
    out, metal = blank(), blank()
    bass, gong = kit.hits("bass_drum"), kit.hits("gong")

    def hit(what, t, v, tone, gain=1.0):
        P.put(out, t, P.lowpass(P.seated(what.render(v), .15), tone, 2) * P.db(-22 * (1 - v)) * gain)

    for t, v in [(OUT[7], .5), (OPENS, .4), (HEARD, .5), (ROUND, .8), (AGAIN[0], .56), (AGAIN[1], .62), (AGAIN[2], .7), (SMASH, 1)] + [(t, .34 + .04 * k) for k, t in enumerate(STEPS)]:
        hit(bass, t, v, 300)
    hit(gong, ROUND, .6, 900, .5)
    hit(gong, SMASH, .85, 1400, .6)
    x, rate = kit.orchestra.read(os.path.join(kit.VCSL, "Idiophones", "Struck Idiophones", "Suspended Cymbal 1", "susCymb1_cresc_4s.wav"))
    x = P.lowpass(P.seated(P.pitched(x, rate / RATE), .3), 4500, 1)
    x = x * P.db(P.REF - P.loudness(x))
    top = int(np.argmax(np.convolve(np.abs(x).max(axis=1), np.ones(2000) / 2000, "same"))) / RATE
    for t, gain in ((ROUND + .3, -12), (SMASH, -8)):
        P.put(metal, t - top, x, .15, P.db(gain))
    return {"drums": out, "cymbal": metal}


PLAYED = {"piano": piano, "singer": singer, "beds": beds, "lamps": lamps, "violins": violins, "cellos": cellos, "horns": horns, "box": box, "air": air, "crowd": crowd, "drums": drums}
# bus: (loudness of its loudest ten seconds in LUFS, low cut, high shelf corner and dB, hall, far, width)
DESK = {
    "piano_lead": (-25, 80, (4000, .5), .36, .20, 1.0), "piano_hands": (-25, 30, (2500, -2), .30, .10, 1.2), "bed": (-24.5, 55, (2800, -1), .40, .12, 1.15),
    "basses": (-24.5, 28, (900, -5), .14, .0, .9), "cello_song": (-25, 60, (3000, -1), .42, .12, 1.0), "motor": (-28, 60, (3000, 1), .24, .05, 1.1), "lamps": (-25, 150, (3200, -1.5), .5, .3, 1.2), "one": (-35, 400, (4000, -1), .5, .4, 1.0),
    "voice": (-23, 130, None, .62, .36, 1.0), "voice_far": (-31, 150, None, .70, .9, 1.0), "answer": (-32, 150, None, .5, .3, 1.0), "violins": (-24, 150, (3200, -1.5), .48, .22, 1.1),
    "horns": (-26, 60, (2200, -1), .55, .22, 1.1), "box": (-29, 250, (3500, 0), .34, .25, 1.2), "vibes": (-34, 250, (4000, 0), .35, .8, 1.2),
    "air": (-29, 140, (2500, 0), .25, .30, 1.2), "voices": (-28, 130, (3000, 0), .40, .45, 1.25), "sub": (-27, 24, None, 0, 0, 0),
    "drums": (-26, 26, (1800, -1), .30, .16, .9), "cymbal": (-35, 300, (6000, 0), .35, .15, 1.0),
}
GIVE_WAY = {"violins": 4, "cello_song": 3, "voices": 4, "horns": 3, "piano_lead": 2, "bed": 1.5, "piano_hands": 1}
SCORE = desk.Score("is_she_in", LENGTH, PLAYED, DESK, [(LENGTH - .3, LENGTH, .25)], GIVE_WAY)
# The finished mix, evened out: (second, dB).
LEVEL = [(0, 0), (12, 0), (14, 3), (16, 2), (23, 2), (26, 1), (31, 0), (33, -2), (34.5, -4), (41, -4), (43, -3), (LENGTH, -3)]


def level(x):
    return x * P.db(np.interp(np.arange(len(x)) / RATE, [q[0] for q in LEVEL], [q[1] for q in LEVEL]))[:, None]


if __name__ == "__main__":
    SCORE.main(level)
