"""One of Five: Guynorman takes the steel out (reborn/SteelGeometry; Volume Two, Chapter One). G major in his kitchen, D minor over whoever is on the table, and
an E flat rubbing on the D for the piece that comes.

    py -3 -I tools/music/one_of_five.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/one_of_five.wav and .mp3. The clock is the film's own, seconds from its first tick.

FIVE PIECES, FIVE NOTES. From the ceiling the chord is built one note to a piece (PIECES). Each one he touches is struck and is gone out of the chord as it goes in, and
the bass goes down a step under what is left, until there is only the last of them, a half step off everybody's home. He pulls at that one, and as it comes out the music is
cut off in the middle of its bows, room and all (STOPS): for a second there is nothing. What is there afterwards is that same chord standing still (players.cloud), and
two things that go on in it: their heart (1.1 s, the film's own), and the clock that isn't his, which the film ticks by itself.

THE SAME THREE NOTES TWICE. D, E flat, A flat: what Guynorman keeps in his drawer plays them in Chapter Two (nine_evenings.py), and this is where he got it. The
cellos have them for the face in the steel. When it turns and the face is his, they come again, note for note, on the piano over his kitchen's own major chord. And at the very
end, as the dish goes, low down where nobody looks.

LILY'S TUNE (nine_evenings.py) starts as she clears the table, and is told "no" after two notes. The third is what she catches the jar on, and it goes on from there.

The four that went in are a chord of four notes that comes back with every beat of the heart, for as long as his hand is on them; only what is under it moves.
Nobody sings: it is a small room. Played on recorded instruments (players.py); the only oscillator is a sine under the basses.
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
NO, LEAVES, LAID, OH, EYES, CHEST = 1.85, 2.45, 3.4, 4.3, 7.8, 11.4
TOUCHED = [12.7, 15.0, 16.6, 17.3]
LAST, GRIPS, GRABS, OVER, STOPS, ROOM, LOOKS, MACRO, HIM, TURNS, HIS, BACK, THERE, RUNS, CATCHES = 18.0, 19.0, 19.7, 20.35, 20.7, 21.2, 24.5, 26.0, 26.8, 29.4, 29.9, 31.9, 33.6, 34.6, 34.75
DISH, RINGS, ONLY, PALM, THEM, UP, SLIDES, GONE, FILM_ENDS = 36.05, 36.75, 37.75, 39.3, 45.05, 47.95, 49.65, 51.45, 52.65
BEAT = 1.1
LENGTH = 59.0
FRAMES = int(LENGTH * RATE)
# As he touches them, the biggest first; the last is the one that comes.
PIECES = ["Bb3", "F4", "A4", "D4", "Eb5"]
STEEL = [(0, "D"), (1.2, "Eb"), (1.8, "Ab")]


def blank():
    return np.zeros((FRAMES, 2), np.float32)


# (from, basses, cellos, violas); None rests.
CHORDS = [
    (.1, None, ["G2", "D3"], ["G3", "B3"]), (NO, None, [None, None], [None, None]), (LEAVES, None, ["C3", "G3"], ["E3", None]), (LAID, "D1", ["D2", "A2"], [None, None]), (EYES, "D1", ["D2", None], [None, None]),
    (CHEST, "G1", ["G2", "D3"], [None, None]), (TOUCHED[0], "F1", ["F2", "C3"], [None, None]), (TOUCHED[1], "Eb1", ["Eb2", "Bb2"], [None, None]), (TOUCHED[2], "D1", ["D2", "A2"], [None, None]), (TOUCHED[3], "C1", ["C2", None], [None, None]),
    (LAST, None, [None, None], [None, None]), (GRIPS, "D1", ["D2", "Ab2"], ["D3", None]), (GRABS, "D1", ["D2", "Ab2"], ["Eb3", "C4"]), (STOPS, None, [None, None], [None, None]),
    (RUNS, "G1", ["G2", "D3"], ["G3", "B3"]), (DISH - .35, "D1", ["D2", "A2"], ["F#3", "C4"]), (RINGS, "Bb1", ["Bb2", "F3"], ["F3", "D4"]), (PALM, "G1", ["G2", "D3"], [None, None]), (41.8, "Eb1", ["Eb2", "Bb2"], [None, None]),
    (42.9, "C1", ["C2", "G2"], [None, "Eb3"]), (44.0, "F1", ["F2", "C3"], [None, "Eb3"]), (45.1, "Eb1", ["Eb2", "Bb2"], ["G3", "D4"]), (46.2, "Bb1", ["Bb2", "F3"], ["F3", "D4"]), (47.3, "F1", ["F2", "C3"], ["A3", "C4"]), (UP + .45, "D1", ["D2", "A2"], ["F3", "A3"]),
    (SLIDES, None, [None, None], [None, None]), (FILM_ENDS - .1, "D1", ["D2", None], [None, None]),
]
SWELL = [(0, .2), (1, .36), (1.8, .34), (2.5, .26), (3.4, .4), (5, .36), (7.8, .26), (11.3, .24), (12.7, .42), (13.8, .32), (15, .46), (16.6, .54), (17.3, .6), (18, .3), (19, .3), (19.7, .62), (20.35, .85), (20.7, 1),
         (21, .2), (34.5, .3), (34.62, .66), (35.6, .42), (36.7, .44), (37.8, .42), (39.3, .34), (41.8, .34), (44, .38), (45.1, .52), (46.5, .56), (47.9, .4), (49.6, .2), (52.5, .16), (54, .22), (LENGTH, .05)]
# (from, note, seconds, weight)
BEFORE = [(.75, "D5", .55, .03), (1.3, "B4", .5, -.01)]
AFTER = [(CATCHES, "G4", .4, .06), (35.15, "A4", .4, .02), (35.55, "B4", .5, .02), (DISH, "C5", .7, .05), (RINGS, "D5", 1.2, .02)]
SAYS = [(38.05, "Bb4", .5, -.02), (38.55, "C5", .55, 0), (39.1, "A4", 1.4, .01)]
# All of them, along the table.
SONG = [(45.1, "D5", 1.1), (46.2, "F5", .8), (47.0, "Eb5", .55), (47.55, "C5", .85), (48.4, "D5", 1.5)]


def swell(t):
    return float(np.interp(t, [q[0] for q in SWELL], [q[1] for q in SWELL]))


def beds():
    return desk.held(FRAMES, CHORDS, swell, LENGTH - 5.2)


def piano():
    lead, hands = blank(), blank()
    p = P.Piano()
    rng = np.random.default_rng(55)

    def play(out, t, note, ring, v, pan=None):
        p.play(out, max(0, t + human(rng, .004)), note, ring, v + rng.uniform(-.012, .012), pan=pan)

    for t, n, s, w in BEFORE + AFTER + SAYS:
        play(lead, t, n, s + (.5 if s < .9 else 1.2), .42 + w, .08)
    for t, n, v in [(.1, "G2", .36), (.75, "D3", .32), (LEAVES, "C3", .32), (LEAVES + .5, "G3", .26)]:
        play(hands, t, n, 1.1, v)
    # Five of them, and then each as it goes.
    for t, n in zip((LAID, OH, 5.1, 5.85, 6.75), PIECES):
        play(lead, t, n, 5.2, .36, .1)
    play(hands, LAID, "D1", 4, .44)
    for t, n, low, v in zip(TOUCHED, PIECES, ("F1", "Eb1", "D1", "C1"), (.5, .54, .58, .62)):
        play(lead, t, P.midi(n) + 12, 1.3, v, .1)
        play(lead, t, n, .8, v - .06, 0)
        play(hands, t, low, 2.2, v)
        play(hands, t, P.midi(low) + 12, 2.2, v - .06)
    play(lead, LAST, PIECES[4], 1.4, .34, .1)
    for t, v in ((GRIPS, .46), (GRABS, .66), (OVER, .8)):                      # he has hold of it
        play(hands, t, "D1", 1.2, v)
        play(hands, t, "Ab1", 1.2, v - .08)
    # Their heart, in a room where nothing else goes.
    for k in range(20, 32):
        t = k * BEAT
        play(hands, t, "D1", 1.5, .4 - .02 * abs(k - 25), -.05)
        play(hands, t + .25, "D1", 1.2, .28 - .015 * abs(k - 25), -.05)
    for t, n in zip((0, 1.2, 2.0), ("D4", "Eb4", "Ab4")):                       # the face is his
        play(lead, HIS + t, n, 2.2, .4, 0)
        play(lead, HIS + t, P.midi(n) - 12, 2.2, .32, 0)
    for n, v in (("G2", .36), ("D3", .32), ("B3", .3)):
        play(hands, HIS, n, 4.4, v)
    for n, v in (("G1", .62), ("G2", .56), ("D3", .46)):
        play(hands, RUNS, n, 1.8, v)
    for n, v in (("Bb1", .5), ("F2", .42), ("D3", .36)):
        play(hands, RINGS, n, 3.4, v)
    # The four that are in them still, with every beat; and only what is under them moves.
    for k, low, v in ((36, "G1", .36), (37, None, .33), (38, "Eb1", .36), (39, "C1", .36), (40, "F1", .37), (41, "Eb1", .42)):
        t = k * BEAT
        if low:
            play(hands, t, low, 2.6, v + .06)
        for i, n in enumerate(("Bb3", "D4", "F4", "A4")):
            play(hands, t + .02 * i, n, 1.3, v - .06, -.2 + .12 * i)
    for t, n, v in [(46.2, "Bb1", .44), (46.75, "F2", .32), (47.3, "F1", .42), (47.85, "C3", .3), (48.4, "D2", .4), (48.95, "A2", .28), (FILM_ENDS, "D1", .42), (FILM_ENDS, "D2", .34)]:
        play(hands, t, n, 2.4 if t < 52 else 5, v)
    return {"piano_lead": lead, "piano_hands": hands}


def box():
    """A music box for Lily, and what glows: the five of them, and what they leave."""
    k, v, g = P.Struck("kalimba", .1, 32), P.Struck("vibes", .2, 33), P.Struck("glass", .3, 35)
    out, far, glass = blank(), blank(), blank()
    rng = np.random.default_rng(31)
    for t, n, s, w in BEFORE + AFTER[:4]:
        k.play(out, t + human(rng, .004), P.midi(n) + 12, .42 + w, 2.0 if t > 3 else NO - t + .1, .25, 4200)
    for t, n in zip((LAID, OH, 5.1, 5.85, 6.75), PIECES):
        v.play(far, t, P.midi(n) + 12, .3, 7, .25, 5000)
    for t, n, x in [(RINGS, "Bb5", .34), (RINGS + .05, "F5", .24), (45.1, "D6", .22), (46.2, "F6", .2)] + [(q * BEAT, n, .16) for q, n in ((36, "A5"), (37, "F5"), (38, "D5"), (39, "Bb5"), (40, "A5"))]:
        v.play(far, t, n, x, 5, -.3, 6000)
    for t, n, x, s in [(ROOM + .2, "D5", .3, 5.2), (LOOKS + .1, "A4", .32, 5), (HIM, "Eb5", .4, 3.2), (HIS, "D5", .36, 3.8), (BACK + .3, "Ab4", .3, 2.3)]:
        g.play(glass, t, n, x, s, .1, 5000)
    return {"box": out, "vibes": far, "glass": glass}


def violins():
    out = blank()
    hi, mid = P.Strings("violins", .4, -.25, 19), P.Strings("violas", .35, 0, 20)

    def hold(a, b, n, points, attack=1, release=1.4, who=hi):
        who.play(out, a, n, b - a, [(t - a, v) for t, v in points], attack=attack, release=release)

    # Each of the five is held from when it is counted until it is touched.
    for t, n, gone in zip((LAID, OH, 5.1, 5.85, 6.75), PIECES, TOUCHED + [STOPS + .2]):
        points = [(t, .1), (t + 2, .24), (EYES, .2), (CHEST, .22)] + ([(gone - .4, .36), (gone, .5)] if n != "Eb5" else [(LAST - .2, .3), (LAST + .5, .26), (GRIPS, .32), (GRABS, .62), (OVER, .85), (STOPS, 1)])
        hold(t, gone, n, points, 1.4, .5, hi if P.midi(n) > 66 else mid)
    hold(GRIPS + .1, STOPS + .2, "D5", [(19.1, .1), (GRABS, .5), (OVER, .8), (STOPS, 1)], .6, .1)
    hold(GRABS, STOPS + .2, "Ab5", [(GRABS, .3), (OVER, .74), (STOPS, 1)], .3, .1)
    hold(OVER, STOPS + .2, "D6", [(OVER, .6), (STOPS, 1)], .12, .1)
    # It all goes on, from where it was.
    hold(RUNS - .5, CATCHES + .1, "D6", [(RUNS - .5, .04), (RUNS - .1, .34), (RUNS, .7), (CATCHES, .74)], .4, .8)
    hold(RUNS, 35.5, "G5", [(RUNS, .7), (35.4, .3)], .04, .8)
    hold(RUNS, 35.7, "B4", [(RUNS, .66), (35.6, .3)], .04, .8, mid)
    hold(RINGS + .1, PALM + .3, "D5", [(36.8, .08), (38, .22), (39.4, .12)], .9, 1.2)
    hold(40.7, 45.0, "A5", [(40.7, .05), (43, .16), (44.9, .3)], 1.6, .5)
    song = [(t, P.midi(n), s) for t, n, s in SONG]
    dyn = [(45, .4), (46.2, .58), (47, .56), (47.9, .42), (48.6, .3), (50, .1)]
    hi.line(out, song, dyn, attack=.14, overlap=.24, first=.3, last=1.6)
    mid.line(out, [(t, n - 12, s) for t, n, s in song], [(t, v * .85) for t, v in dyn], attack=.14, overlap=.24, first=.3, last=1.6)
    hold(GONE - .3, FILM_ENDS + 1.6, "Eb5", [(51.2, .04), (52.6, .2), (54.2, .06)], 1.4, 1.8)
    hold(GONE - .3, FILM_ENDS + 2.6, "D5", [(51.2, .04), (52.6, .22), (55, .05)], 1.4, 2.2)
    return {"violins": out}


def cellos():
    out, motor = blank(), blank()
    c, d = P.Strings("cellos", .3, .2, 17), P.Strings("violas", .3, -.2, 18)
    # Out of their own eyes: what is he doing?
    c.line(out, [(8.8, P.midi("D3"), 1.1), (9.9, P.midi("F3"), .55), (10.45, P.midi("E3"), 1.1)], [(8.8, .16), (9.9, .32), (11.4, .14)], attack=.2, overlap=.26, first=.7, last=1)
    c.line(out, [(GRIPS, P.midi("D3"), .7), (GRABS, P.midi("F3"), .33), (20.03, P.midi("Ab3"), .32), (OVER, P.midi("C4"), .5)], [(GRIPS, .3), (GRABS, .6), (OVER, .85), (STOPS, 1)], attack=.06, overlap=.14, first=.3, last=.1)
    for start, octave, v, lengths in ((HIM, 0, .52, (1.25, .65, .85)), (SLIDES, 0, .36, (1.25, .65, 1.3))):
        for (at, n), s in zip(STEEL, lengths):
            c.play(out, start + at, P.midi(n + "2") + octave, s, v, attack=.1, release=.35)
            c.play(out, start + at, P.midi(n + "3") + octave, s, v - .14, attack=.1, release=.35)
    # Quicker as it is quicker than he is: under the pieces as they go, and once more as everything does.
    rng = np.random.default_rng(71)
    figure = [(13.2, .55, "F2 C3 A3 C3"), (15.4, .275, "Eb2 Bb2 G3 Bb2 F3 Bb2 G3 Bb2"), (16.6, .1833, "D2 A2 D3 A2 F3 A2 D3 A2"), (17.3, .1375, "C2 G2 C3 G2 Eb3")]
    for (t0, step, notes), end in zip(figure, (15.0, 16.6, 17.3, 18.0)):
        notes = notes.split()
        i = 0
        while t0 + i * step < end - .05:
            (c if i % 2 == 0 else d).play(motor, t0 + i * step + human(rng, .003), P.midi(notes[i % len(notes)]) + 12, min(.16, step * .8), .3 + .22 * (t0 + i * step - 13) / 5 + (.06 if i % 4 == 0 else 0), attack=.025, release=.14)
            i += 1
    for i, n in enumerate("G3 D4 B3 D4 G3 D4 B3 D4 A3 C4".split()):
        (c if i % 2 == 0 else d).play(motor, RUNS + i * .15 + human(rng, .003), n, .11, .62 - .035 * i, attack=.02, release=.14)
    return {"cello_song": out, "motor": motor}


def horns():
    out = blank()
    h = P.Strings("horns", .25, -.15, 23)
    for a, b, notes, points, attack, release in [(GRIPS + .3, STOPS + .2, ["D3", "Ab3"], [(0, .2), (.5, .5), (1.4, .95)], .4, .1), (RUNS, DISH, ["G3", "D3"], [(0, .6), (1.3, .2)], .06, .8), (45.6, 48.2, ["Bb2", "F3"], [(0, .2), (1, .36), (2.4, .2)], .9, 1.2)]:
        for n in notes:
            h.play(out, a, n, b - a, points, attack=attack, release=release)
    return {"horns": out}


def air():
    """What stands still. (It is the chord it was cut off on; the cut itself is a second with nothing in it.)"""
    out, frozen = blank(), blank()
    for i, (a, b, notes, level, up, down) in enumerate([(LAID, CHEST, ["D4", "A4"], .32, 2.4, 1.6), (CHEST, LAST + .6, ["D4", "A4"], .34, 1.4, 1.2), (RINGS, THEM, ["D4", "F4"], .32, 1.6, 1.4), (THEM, SLIDES, ["D4", "Bb4"], .36, 1.4, 2)]):
        P.cloud(out, max(0, a - .3), b - a + .3, notes, "violins", level, up, down, .6, 2300, seed=570 + i)
    P.cloud(frozen, ROOM, RUNS - ROOM - .02, ["D5", "Eb5", "Ab4"], "violins", .5, .9, .05, .6, 2600, seed=580)
    P.cloud(frozen, ROOM, RUNS - ROOM - .02, ["D2", "Ab2"], "cellos", .46, 1.2, .05, .6, 900, seed=581)
    P.cloud(frozen, HIS - .3, BACK + 1.2 - HIS, ["G3", "B3", "D4"], "violas", .52, .8, 1.4, .6, 1800, seed=582)     # his kitchen, as it was
    return {"air": out, "frozen": frozen}


def drums():
    """Low, and only where he pulls: what falls, rings and beats in it is the film's own."""
    import kit
    out, metal = blank(), blank()
    bass = kit.hits("bass_drum")

    def hit(what, t, v, tone, gain=1.0):
        P.put(out, t, P.lowpass(P.seated(what.render(v), .15), tone, 2) * P.db(-22 * (1 - v)) * gain)

    for t, v in [(TOUCHED[0], .44), (TOUCHED[1], .46), (TOUCHED[2], .5), (TOUCHED[3], .56), (GRIPS, .5), (GRABS, .72), (OVER, .85), (RUNS, .66), (FILM_ENDS, .4)]:
        hit(bass, t, v, 300)
    x, rate = kit.orchestra.read(os.path.join(kit.VCSL, "Idiophones", "Struck Idiophones", "Suspended Cymbal 1", "susCymb1_cresc_4s.wav"))
    x = P.lowpass(P.seated(P.pitched(x, rate / RATE), .3), 4500, 1)
    x = x * P.db(P.REF - P.loudness(x))
    top = int(np.argmax(np.convolve(np.abs(x).max(axis=1), np.ones(2000) / 2000, "same"))) / RATE
    P.put(metal, STOPS + .05 - top, x, .15, P.db(-6))
    return {"drums": out, "cymbal": metal}


PLAYED = {"piano": piano, "beds": beds, "violins": violins, "cellos": cellos, "horns": horns, "box": box, "air": air, "drums": drums}
# bus: (loudness of its loudest ten seconds in LUFS, low cut, high shelf corner and dB, hall, far, width)
DESK = {
    "piano_lead": (-24, 80, (4000, .5), .36, .20, 1.0), "piano_hands": (-24.5, 28, (2500, -2), .30, .10, 1.2), "bed": (-25, 55, (2800, -1), .40, .12, 1.15),
    "basses": (-25.5, 28, (900, -5), .14, .0, .9), "cello_song": (-25, 55, (3000, -1), .42, .12, 1.0), "motor": (-28, 70, (3000, 1), .24, .05, 1.1),
    "violins": (-24, 150, (3200, -1.5), .48, .22, 1.1), "horns": (-28, 80, (2200, -1), .55, .22, 1.1), "box": (-30, 250, (3500, 0), .34, .25, 1.2), "vibes": (-34, 250, (4000, 0), .35, .8, 1.2),
    "glass": (-33, 200, (4000, 0), .5, .5, 1.2), "air": (-31, 140, (2500, 0), .25, .30, 1.2), "frozen": (-29, 50, (2500, 0), .15, .25, 1.3), "sub": (-28, 24, None, 0, 0, 0),
    "drums": (-28, 26, (1800, -1), .30, .16, .9), "cymbal": (-34, 300, (6000, 0), .2, .05, 1.0),
}
SCORE = desk.Score("one_of_five", LENGTH, PLAYED, DESK, [(STOPS, ROOM, .05), (LENGTH - .3, LENGTH, .25)])
# The finished mix, evened out: (second, dB). It gives way to the piece as it rings in the dish, and comes in under that.
LEVEL = [(0, 0), (RINGS - .3, 0), (RINGS - .03, -8), (RINGS + .3, -8), (RINGS + 1.0, -1), (RINGS + 1.6, 0), (LENGTH, 0)]


def level(x):
    return x * P.db(np.interp(np.arange(len(x)) / RATE, [q[0] for q in LEVEL], [q[1] for q in LEVEL]))[:, None]


if __name__ == "__main__":
    SCORE.main(level)
