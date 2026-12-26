"""Nine Evenings: how supper at Guynorman's ends (reborn/SupperGeometry; Volume Two, Chapter Two). G major while she is at the table, G minor
after, and D with an E flat rubbing on it for what he keeps in his drawer.

    py -3 -I tools/music/nine_evenings.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/nine_evenings.wav and .mp3.

The clock is the film's own, seconds from its first tick. A clock ticks through the whole film (the game's own sound, twice a second while he
remembers), so the music has no wood of its own and nothing that clicks: its notes fall on the ticks and leave the top of the sound to them.

LILY'S TUNE is a music box's: three evenings long, a phrase to each, and whole. Then come six evenings without her. The tune begins again on each of
them, on the same D, and gets less far each time, while the chord under that D goes down and down. When he breaks his clocks the strings climb a
step with every one and the basses go down one, quicker as he is quicker; before the last he stops, and so do they, all but one note; and the
last is her first evening again, in the major, for as long as its glass holds. Alone with her candle he has it once more, in the minor, as far
as its fourth note. The drawer answers with the king of the Endborn's two notes, a half step apart (the_landing.py): that is where it is from.

The man calls twice (CALLS): near, while everything he has thrown hangs in the air, and far off as he stands before the last clock.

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
EVENINGS = [2.1, 5.1, 7.4, 9.7, 11.6, 12.85, 13.75, 14.45, 15.05]
TONIGHT, OUT, AGAIN, DRAWER, SHOUT, SWEEP, HUNG, SPENT, DARK, SLAM, BOLT = 15.6, 17.4, 20.0, 21.2, 22.9, 23.25, 26.05, 26.7, 28.7, 29.9, 30.75
CLOCKS = [32.15, 33.85, 35.35, 36.65, 37.75, 38.65, 39.45, 40.15, 43.25]
BREAKS, LAMPS, ALONE, PINCHED, ANSWERS, REACHED, FILM_ENDS = 44.45, 45.4, 47.6, 51.3, 52.4, 54.4, 57.8
LENGTH = 63.0
FRAMES = int(LENGTH * RATE)


def blank():
    return np.zeros((FRAMES, 2), np.float32)


# (from, basses, cellos, violas); None rests.
CHORDS = [
    (EVENINGS[0], None, ["G2", "D3"], ["G3", "B3"]), (EVENINGS[1], None, ["A2", "E3"], ["G3", "C4"]), (EVENINGS[1] + 1.5, None, ["D3", "F#3"], ["A3", "C4"]), (EVENINGS[2], "G1", ["G2", "D3"], ["G3", "B3"]),
    (EVENINGS[3], "E1", ["E2", "B2"], ["G3", "B3"]), (EVENINGS[4], "C2", ["C3", "G3"], ["G3", "B3"]), (EVENINGS[5], "B1", ["B2", "F#3"], ["F#3", "B3"]), (EVENINGS[6], "Bb1", ["Bb2", "F3"], ["F3", "Bb3"]),
    (EVENINGS[7], "G1", ["G2", "D3"], ["G3", "Bb3"]), (EVENINGS[8], "Eb1", ["Eb2", "Bb2"], ["G3", "Bb3"]), (TONIGHT, "D1", ["D2", "G2"], ["D3", "G3"]), (AGAIN, "D1", ["D2", "A2"], ["D3", "Bb3"]), (DRAWER, "D1", ["D2", "Ab2"], ["D3", "C4"]),
    (SWEEP, "C1", ["C2", "G2"], ["Eb3", "Bb3"]), (SPENT, "Bb1", ["Bb2", "D3"], ["G3", "Bb3"]), (DARK, "D1", ["D2", "A2"], ["G3", "A3"]),
    (CLOCKS[0], "G1", ["G2", "D3"], ["Bb3", "D4"]), (CLOCKS[1], "F1", ["F2", "C3"], ["A3", "C4"]), (CLOCKS[2], "Eb1", ["Eb2", "Bb2"], ["G3", "Bb3"]), (CLOCKS[3], "D1", ["D2", "A2"], ["F3", "C4"]), (CLOCKS[4], "C1", ["C2", "G2"], ["Eb3", "G3"]),
    (CLOCKS[5], "Ab1", ["Ab2", "Eb3"], ["C4", "Eb4"]), (CLOCKS[6], "F1", ["F2", "D3"], ["Bb3", "F4"]), (CLOCKS[7], "Eb1", ["Eb2", "Bb2"], ["G3", "Eb4"]), (CLOCKS[7] + 1.6, None, [None, "Bb2"], ["G3", "Eb4"]),
    (CLOCKS[8], None, ["G2", "D3"], ["G3", "B3"]), (BREAKS + .35, "D1", ["D2", "A2"], [None, None]), (ALONE, None, ["G2", "D3"], [None, "Bb3"]), (ALONE + 2.4, None, ["D2", "C3"], [None, "F#3"]),
    (PINCHED, "D1", ["D2", None], [None, None]), (ANSWERS, "D1", ["D2", "Eb2"], [None, "A2"]), (REACHED, "D1", ["D2", "Ab2"], ["Eb3", "A3"]),
]
SWELL = [(0, .12), (1.9, .34), (7.4, .4), (9.7, .4), (15, .46), (15.8, .3), (21, .34), (22.9, .6), (23.3, .95), (25.8, .7), (26.7, .42), (28.7, .28), (32, .4), (35.4, .56), (38.6, .8), (40.2, 1), (41.2, .6), (42.6, .24), (43.3, .26), (44.5, .2),
         (47.6, .26), (51, .26), (52.4, .32), (54.4, .55), (57.6, .95), (58.2, .7), (60, .3), (LENGTH, 0)]
# Her tune: (from, note, seconds, weight); and as far as it gets without her.
TUNE = [(2.1, "D5", 1, .04), (3.1, "B4", .5, -.02), (3.6, "G4", .5, -.02), (4.1, "A4", .5, 0), (4.6, "B4", .5, -.02), (5.1, "C5", 1, .04), (6.1, "A4", .5, -.02), (6.6, "E4", .5, -.04), (7.1, "F#4", .3, -.02), (7.4, "G4", 1, .02), (8.4, "D4", 1.3, -.06)]
WITHOUT = [(9.7, "D5", .8, 0), (10.5, "B4", .4, -.04), (10.9, "G4", .8, -.06), (11.6, "D5", .6, 0), (12.2, "B4", .65, -.05), (12.85, "D5", .5, 0), (13.35, "B4", .4, -.05), (13.75, "D5", .7, 0), (14.45, "D5", .6, .02), (15.05, "D5", 1.6, .05)]
FIRST = [(43.25, "D5", 1, .02), (44.25, "B4", .3, -.02)]
CANDLE = [(47.75, "D5", 1.2, .02), (48.95, "Bb4", .6, -.02), (49.55, "G4", .6, -.03), (50.15, "A4", 1.6, 0)]
# A step up for every clock.
CLIMB = ["G4", "A4", "Bb4", "C5", "D5", "Eb5", "F5", "G5"]


def swell(t):
    return float(np.interp(t, [q[0] for q in SWELL], [q[1] for q in SWELL]))


def harmony():
    return [(t, [n for n in [low] + c + v if n]) for t, low, c, v in CHORDS]


def melody():
    climb = [(CLOCKS[k], n, CLOCKS[k + 1] - CLOCKS[k]) for k, n in enumerate(CLIMB)]
    return [(t, P.midi(n), s) for t, n, s, _ in TUNE + WITHOUT + FIRST + CANDLE] + [(t, P.midi(n), s) for t, n, s in climb]


def beds():
    return desk.held(FRAMES, CHORDS, swell, LENGTH - 4.4)


def piano():
    lead, hands = blank(), blank()
    p = P.Piano()
    rng = np.random.default_rng(47)

    def play(out, t, note, ring, v, pan=None):
        p.play(out, max(0, t + human(rng, .004)), note, ring, v + rng.uniform(-.012, .012), pan=pan)

    play(lead, .4, "D4", 4, .3, .1)                                            # his eyes go to her place
    play(lead, 1.1, "G4", 4, .28, .15)
    for notes, base, octave in ((TUNE, .4, 0), (WITHOUT, .43, 0), (FIRST, .38, 0), (CANDLE, .46, -1)):
        for t, n, s, w in notes:
            play(lead, t, P.midi(n) + 12 * octave, s + (.5 if s < .9 else .9), base + w, .08)
    for t, n, v in [(2.1, "G2", .34), (3.1, "D3", .3), (3.6, "B3", .28), (5.1, "A2", .34), (5.6, "E3", .3), (6.6, "D3", .32), (7.4, "G2", .36), (7.9, "D3", .3), (8.4, "B3", .28), (9.7, "E2", .4), (11.6, "C2", .42), (12.85, "B1", .43),
                    (13.75, "Bb1", .45), (14.45, "G1", .47), (15.05, "Eb1", .5), (15.6, "D1", .48), (17.4, "D2", .3), (20.0, "D2", .34), (21.2, "D1", .42), (SPENT, "Bb1", .46), (27.7, "D3", .34), (DARK, "D1", .4),
                    (43.25, "G2", .32), (43.75, "D3", .28), (47.75, "G2", .36), (48.95, "D3", .3), (50.15, "D2", .34), (ANSWERS, "D1", .44), (REACHED, "D1", .62), (REACHED, "Eb1", .5), (FILM_ENDS - .2, "D1", .74), (FILM_ENDS - .2, "D2", .6)]:
        play(hands, t, n, 4 if t > 15 else 2.2, v)
    for n, v in (("C1", .86), ("C2", .8), ("G2", .66), ("Eb3", .6)):           # his arm goes along the table
        play(hands, SWEEP, n, 5, v)
    for k, t in enumerate(CLOCKS[:8]):                                         # and his clocks
        low = P.midi(CHORDS[[c[0] for c in CHORDS].index(t)][1])
        play(hands, t, low, 2.4, .46 + .045 * k)
        play(hands, t, low + 12, 2.4, .42 + .045 * k)
        play(lead, t, CLIMB[k], 1.6, .38 + .035 * k, .05)
    return {"piano_lead": lead, "piano_hands": hands}


def box():
    """A music box and something that glows: only where she is."""
    k, v = P.Struck("kalimba", .1, 32), P.Struck("vibes", .2, 33)
    rng = np.random.default_rng(31)
    out, far = blank(), blank()
    for t, n, s, w in TUNE + FIRST:
        k.play(out, t + human(rng, .004), P.midi(n) + 12, .4 + w, 2.2, .25, 4200)
    for t, n, x in [(2.1, "G5", .24), (3.6, "B4", .2), (5.1, "E5", .24), (6.6, "C5", .2), (7.4, "D5", .24), (43.25, "G5", .26), (43.75, "B5", .22), (47.75, "G5", .2), (PINCHED + .1, "D5", .18)]:
        v.play(far, t, n, x, 6, -.3, 6000)
    return {"box": out, "vibes": far}


def violins():
    out = blank()
    hi, mid = P.Strings("violins", .4, -.25, 19), P.Strings("violas", .35, 0, 20)

    def hold(a, b, n, points, attack=1, release=1.4, who=hi):
        who.play(out, a, n, b - a, [(t - a, v) for t, v in points], attack=attack, release=release)

    hold(EVENINGS[0], EVENINGS[3], "D5", [(2.1, .06), (5, .2), (8, .22), (9.7, .16)], 1.4)
    hold(EVENINGS[3], TONIGHT + .3, "D6", [(9.7, .08), (13, .2), (15.6, .4)], 1.4, 1.2)
    hold(OUT, SHOUT + .2, "D6", [(17.4, .08), (20, .2), (21.2, .26), (22.9, .5)], 1.4, .3)
    hold(AGAIN, SHOUT + .2, "Eb6", [(20, .05), (21.2, .14), (22.9, .5)], 1.6, .3)
    for n, v in (("G5", .9), ("Eb5", .8), ("D6", .74)):                        # it all hangs in the air
        hold(SWEEP, SPENT, n, [(SWEEP, v), (24.4, v * .8), (26.1, v * .62), (SPENT, .3)], .06, 1.8)
    hold(SPENT, CLOCKS[0], "D5", [(26.7, .28), (28.7, .16), (31, .16), (32.1, .3)], .8, .5)
    song = [(CLOCKS[k], P.midi(n), CLOCKS[k + 1] - CLOCKS[k] if k < 7 else 1.6) for k, n in enumerate(CLIMB)]
    dyn = [(CLOCKS[k], .42 + .075 * k) for k in range(8)] + [(CLOCKS[7] + .8, .8), (CLOCKS[7] + 1.6, .4)]
    hi.line(out, song, dyn, attack=.1, overlap=.2, first=.2, last=1.2)
    mid.line(out, [(t, n - 12, s) for t, n, s in song], [(t, v * .9) for t, v in dyn], attack=.1, overlap=.22, first=.2, last=1.2)
    hold(CLOCKS[7] + .6, CLOCKS[8] + .1, "G5", [(40.8, .3), (42, .26), (43.2, .12)], 1, .6)       # the one that is left
    hold(ALONE + .3, PINCHED, "D5", [(47.9, .06), (49.6, .16), (51.2, .08)], 1.4, .6)
    hold(REACHED, FILM_ENDS, "Eb5", [(54.4, .1), (56, .3), (57.6, .8)], 1.6, 2)
    hold(REACHED, FILM_ENDS, "D5", [(54.4, .12), (56, .34), (57.6, .84)], 1.6, 2.4)
    return {"violins": out}


def cellos():
    out, motor = blank(), blank()
    c, d = P.Strings("cellos", .3, .2, 17), P.Strings("violas", .3, -.2, 18)
    c.line(out, [(7.4, P.midi("B2"), 1), (8.4, P.midi("D3"), 1.3), (9.7, P.midi("E3"), 1.9), (11.6, P.midi("E3"), 1.25), (12.85, P.midi("D3"), .9), (13.75, P.midi("D3"), .7), (14.45, P.midi("D3"), .6), (15.05, P.midi("Eb3"), .6), (15.6, P.midi("D3"), 2.4)],
           [(7.5, .24), (9.7, .36), (13, .44), (15.1, .56), (15.8, .46), (17.6, .2)], attack=.16, overlap=.24, first=.8, last=1.2)
    k = P.Strings("cellos", .25, .1, 27)
    for start, v in [(DRAWER, .5), (ANSWERS, .5), (ANSWERS + 2.05, .72)]:      # what he keeps in the drawer
        for at, n, s in [(0, "D2", .8), (.8, "Eb2", .4), (1.2, "Ab2" if start != ANSWERS + 2.05 else "A2", .45 if start == DRAWER else .8 if start == ANSWERS else 1.9)]:
            k.play(out, start + at, n, s, v, attack=.09, release=.3)
            k.play(out, start + at, P.midi(n) + 12, s, v - .12, attack=.09, release=.3)
    rng = np.random.default_rng(71)
    figure = {0: "G2 D3 Bb2 D3", 1: "F2 C3 A2 C3", 2: "Eb2 Bb2 G2 Bb2", 3: "D2 A2 F2 A2", 4: "C2 G2 Eb2 G2", 5: "Ab2 Eb3 C3 Eb3", 6: "F2 D3 Bb2 D3", 7: "Eb2 Bb2 G2 Bb2"}
    for i in range(8):                                                         # quicker as he is quicker: so many bows to a clock, however soon the next one is
        step = (CLOCKS[i + 1] - CLOCKS[i]) / 8 if i < 5 else (CLOCKS[i + 1] - CLOCKS[i]) / 6 if i < 7 else .14
        for j in range(8 if i < 5 else 6 if i < 7 else 7):
            n = P.midi(figure[i].split()[j % 4]) + 12
            v = .34 + .05 * i if i < 7 else .66 - .08 * j
            (c if j % 2 == 0 else d).play(motor, CLOCKS[i] + j * step + human(rng, .003), n, min(.15, step * .8), v + (.07 if j % 4 == 0 else 0), attack=.025, release=.14)
    return {"cello_song": out, "motor": motor}


def horns():
    out = blank()
    h = P.Strings("horns", .25, -.15, 23)
    for a, b, notes, v, w, attack, release in [(SWEEP, SPENT, ["C3", "G3", "Eb3"], .85, .34, .05, 1.4), (CLOCKS[3], CLOCKS[4], ["D3", "A3"], .34, .42, .4, .5), (CLOCKS[4], CLOCKS[5], ["C3", "G3"], .44, .52, .3, .4), (CLOCKS[5], CLOCKS[6], ["Eb3", "Ab3"], .56, .62, .2, .4),
                                               (CLOCKS[6], CLOCKS[7], ["D3", "F3", "Bb3"], .66, .74, .15, .3), (CLOCKS[7], CLOCKS[7] + 1.3, ["Eb3", "G3", "Bb3"], .86, .4, .08, 1.4), (REACHED, FILM_ENDS, ["D3", "Ab3"], .24, .82, 1.2, 1.8)]:
        for n in notes:
            h.play(out, a - .02, n, b - a + .1, [(0, v), (b - a, w)], attack=attack, release=release)
    return {"horns": out}


AIR = [(0, 9.6, ["D4", "G4"], .34, 1.4, 2), (9.7, TONIGHT, ["D4", "G4"], .4, 2, 1), (TONIGHT, SHOUT, ["D4", "A4"], .42, 1.6, .4), (SWEEP, SPENT, ["G4", "D5"], .6, .3, 1.6), (SPENT, CLOCKS[0] + .4, ["D4", "A4"], .36, 1.6, 1.4),
       (CLOCKS[0], CLOCKS[4], ["D4", "G4"], .4, 2, 1), (CLOCKS[4], CLOCKS[7] + 1, ["G4", "Eb5"], .56, 1.4, 1.6), (CLOCKS[7] + 1, ALONE + .4, ["G4", "D5"], .4, 1.6, 2), (ALONE, PINCHED + .4, ["G4", "D4"], .32, 1.6, 1.2),
       (PINCHED - .4, REACHED + .4, ["D4", "A4"], .38, 1.2, 1.2), (REACHED, FILM_ENDS, ["D4", "Ab4", "Eb5"], .56, 1.6, 3)]
CROWD = [(SWEEP, SPENT - .4, ["G3", "C3", "Eb3"], "ah", .72, .2, 1.6), (CLOCKS[4], CLOCKS[6], ["C3", "Eb3", "Ab3"], "ah", .5, 1.2, .5), (CLOCKS[6], CLOCKS[7] + .9, ["Eb3", "G3", "Bb3"], "ah", .72, .5, 1.6), (ANSWERS + .1, REACHED, ["D3", "Eb3"], "uh", .44, 1.2, .5),
         (REACHED, FILM_ENDS, ["D3", "Eb3", "Ab3"], "oh", .74, 1.6, 2.4)]
CALLS = [(SWEEP + .2, [("C5", .3), ("D5", 1.85), ("C5", 1.05)], .85, "near"), (CLOCKS[7] + .35, [("Bb4", .3), ("C5", 1.35), ("Bb4", .95)], .5, "far")]


def air():
    out = blank()
    for i, (a, b, notes, level, up, down) in enumerate(AIR):
        P.cloud(out, max(0, a - .3), b - a + .3, notes, "violins", level, up, down, .6, 2300, seed=470 + i)
        P.cloud(out, max(0, a - .3), b - a + .3, [P.midi(n) - 12 for n in notes[:2]], "cellos", level, up, down, .6, 1200, seed=510 + i)
    return {"air": out}


def crowd():
    out = blank()
    for i, (a, b, notes, vowel, level, up, down) in enumerate(CROWD):
        P.cloud(out, a, b - a, notes, "choir:" + vowel, level, up, down, .35, 2800, seed=548 + i, side=.75)
    return {"voices": out}


def singer():
    import voice
    parts = voice.sing(CALLS, FRAMES, harmony=harmony(), seed=476)
    return {name: parts[name] for name in ("voice", "voice_low", "voice_far", "answer")}


def drums():
    """Under his arm along the table, under each clock, and under what turns round: low, for the clocks and the glass are the film's own."""
    import kit
    out, metal = blank(), blank()
    bass, gong = kit.hits("bass_drum"), kit.hits("gong")

    def hit(what, t, v, tone, gain=1.0):
        P.put(out, t, P.lowpass(P.seated(what.render(v), .15), tone, 2) * P.db(-22 * (1 - v)) * gain)

    for t, v in [(TONIGHT, .5), (DRAWER, .42), (SWEEP, .95), (SPENT, .45), (ANSWERS, .5), (REACHED, .66), (FILM_ENDS - .2, .92)] + [(t, .5 + .05 * k) for k, t in enumerate(CLOCKS[:8])]:
        hit(bass, t, v, 300)
    hit(gong, SWEEP, .8, 1400, .6)
    hit(gong, FILM_ENDS - .2, .7, 900, .6)
    x, rate = kit.orchestra.read(os.path.join(kit.VCSL, "Idiophones", "Struck Idiophones", "Suspended Cymbal 1", "susCymb1_cresc_4s.wav"))
    x = P.lowpass(P.seated(P.pitched(x, rate / RATE), .3), 4500, 1)
    x = x * P.db(P.REF - P.loudness(x))
    top = int(np.argmax(np.convolve(np.abs(x).max(axis=1), np.ones(2000) / 2000, "same"))) / RATE
    for t, gain in ((SWEEP, -10), (CLOCKS[7], -9), (FILM_ENDS, -9)):
        P.put(metal, t - top, x, .15, P.db(gain))
    return {"drums": out, "cymbal": metal}


PLAYED = {"piano": piano, "singer": singer, "beds": beds, "violins": violins, "cellos": cellos, "horns": horns, "box": box, "air": air, "crowd": crowd, "drums": drums}
# bus: (loudness of its loudest ten seconds in LUFS, low cut, high shelf corner and dB, hall, far, width)
DESK = {
    "piano_lead": (-24, 80, (4000, .5), .36, .20, 1.0), "piano_hands": (-24, 30, (2500, -2), .30, .10, 1.2), "bed": (-24, 55, (2800, -1), .40, .12, 1.15),
    "basses": (-24.5, 28, (900, -5), .14, .0, .9), "cello_song": (-25, 60, (3000, -1), .42, .12, 1.0), "motor": (-27, 70, (3000, 1), .24, .05, 1.1),
    "voice": (-23, 130, None, .62, .36, 1.0), "voice_far": (-31, 150, None, .70, .9, 1.0), "answer": (-32, 150, None, .5, .3, 1.0), "violins": (-23.5, 150, (3200, -1.5), .48, .22, 1.1),
    "horns": (-26, 80, (2200, -1), .55, .22, 1.1), "box": (-29, 250, (3500, 0), .34, .25, 1.2), "vibes": (-34, 250, (4000, 0), .35, .8, 1.2),
    "air": (-29, 140, (2500, 0), .25, .30, 1.2), "voices": (-28, 130, (3000, 0), .40, .45, 1.25), "sub": (-27, 24, None, 0, 0, 0),
    "drums": (-27, 26, (1800, -1), .30, .16, .9), "cymbal": (-35, 300, (6000, 0), .35, .15, 1.0),
}
GIVE_WAY = {"violins": 4, "cello_song": 3, "voices": 4, "horns": 3, "piano_lead": 2, "bed": 1.5, "piano_hands": 1}
SCORE = desk.Score("nine_evenings", LENGTH, PLAYED, DESK, [(LENGTH - .3, LENGTH, .25)], GIVE_WAY)
# The finished mix, evened out: (second, dB). A quiet scene's great moments stand 4 to 6 dB over the rest of it, no more (docs/agents/audio.md, "A piece for one scene").
LEVEL = [(0, 1), (15.6, 1), (17.5, 3), (22.6, 3), (23.2, -3.5), (26, -3.5), (28.5, 2.5), (31.8, 2.5), (34, 1), (37, -1), (38.6, -3.5), (41.5, -3.5), (43.1, -1), (45, 1), (54.4, 1), (56.5, -2), (59, -2), (61, 1)]


def level(x):
    return x * P.db(np.interp(np.arange(len(x)) / RATE, [q[0] for q in LEVEL], [q[1] for q in LEVEL]))[:, None]


if __name__ == "__main__":
    SCORE.main(level)
