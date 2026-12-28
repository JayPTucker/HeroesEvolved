"""Nine, and One: the lighthouse's people are counted in (reborn/CountedGeometry, client/reborn/CountedFilm; Volume Two, Chapter Two). G major, and G minor for the last page.

    py -3 -I tools/music/nine_and_one.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/nine_and_one.wav and .mp3. The clock is the film's own, seconds from its first tick.

LILY'S TUNE (nine_evenings.py) has eleven notes, and there are eleven pages: the nine she drew, the one Peter drew, and DAD. So every page that goes aside gives one more
note of it. The box says the tune again from its beginning each time and gets one further, landing on the new note as the page goes aside and there is the face it was
of; and the strings sing it once through the whole film, a note to a face. An eighth is a quarter of a second (at()), and with that every one of the pages falls on
the beat by itself, a tenth of a second out at most; the bars between them are as long as they need to be, in fours and threes (heads()).

The ninth is an F sharp, that wants to go home and can't: "Where is she?" Everything that was counting stops, and nobody answers her. The tenth is the G it wanted.
For the last, everybody goes round once more, and where the last note of it should be there is nothing. It comes when he is back up on the wall: the D, and it is in G minor by then.

Somebody without a tenth page sees the film without it (CountedGeometry.shows), and the music crosses over from that page to the last.

The man calls twice, far off both times (CALLS): when nobody answers her, and for the page on the wall.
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
LOWERS, WAIT, KNOCKS, WHERE, NOBODY, STILL, OH, REACHES, HAS, GOES, TENTH, TEN, DAD, EMPTY, NOT_NINE, LEAVES, THOUGH, PINNED, BLACK, FILM_ENDS = 3.9, 8.2, [28.6, 29.0], 41.35, 44.05, 47.45, 48.35, 49.35, 50.15, 51.45, 53.55, 58.9, 61.5, 63.8, 65.6, 67.0, 67.7, 70.15, 74.05, 75.35
# When each page comes in before the lens, when it goes aside, and when it is ticked.
UP = [7.8, 14.85, 19.5, 21.8, 23.65, 27.65, 30.95, 34.85, 37.15, 53.55, 61.5]
OFF = [9.6, 16.05, 20.4, 22.5, 24.35, 29.35, 31.75, 35.6, 38.55, 58.0, 63.8]
TICKS = [13.75, 18.25, 21.1, 23.05, 26.55, 30.2, 33.75, 36.35, 59.5]
EIGHTH, FROM = .25, .07
LENGTH = 82.0
FRAMES = int(LENGTH * RATE)


def blank():
    return np.zeros((FRAMES, 2), np.float32)


def at(k):
    """The second of its `k`th eighth."""
    return FROM + k * EIGHTH


def near(t):
    return round((t - FROM) / EIGHTH)


FACES = [near(t) for t in OFF]                                                 # 38 64 81 90 97 117 127 142 154, 232, 255
# Her tune: (note, eighths).
HERS = [("D5", 2), ("B4", 1), ("G4", 1), ("A4", 1), ("B4", 1), ("C5", 2), ("A4", 1), ("E4", 1), ("F#4", 1), ("G4", 2), ("D4", 4)]
STOPS = FACES[8]                                                               # nothing counts any more

CHORDS = [
    (0, None, ["G2", "D3"], [None, "B3"]), (at(16), "C2", ["C3", "G3"], ["E3", "B3"]), (at(24), "A1", ["A2", "E3"], ["G3", "C4"]), (at(31), "D1", ["D2", "A2"], ["G3", "C4"]),
    (at(38), "G1", ["G2", "D3"], ["G3", "B3"]), (at(46), "E1", ["E2", "B2"], ["G3", "B3"]), (at(52), "C2", ["C3", "G3"], ["E3", "C4"]), (at(59), "F#1", ["F#2", "D3"], ["A3", "C4"]),
    (at(64), "E1", ["E2", "B2"], ["G3", "B3"]), (at(72), "C2", ["C3", "G3"], ["E3", "B3"]), (at(78), "B1", ["B2", "D3"], ["G3", "D4"]),
    (at(81), "C2", ["C3", "G3"], ["E3", "G3"]), (at(87), "E1", ["E2", "B2"], ["G3", "B3"]), (at(90), "D1", ["D2", "A2"], ["F#3", "A3"]), (at(94), "D1", ["D2", "A2"], ["F#3", "C4"]),
    (at(97), "G1", ["G2", "D3"], ["B3", "D4"]), (at(105), "C2", ["C3", "G3"], ["C4", "E4"]), (at(110), "G#1", ["G#2", "E3"], ["B3", "E4"]),
    (at(117), "A1", ["A2", "E3"], ["C4", "E4"]), (at(124), "E1", ["E2", "C3"], ["A3", "E4"]), (at(127), "F#1", ["F#2", "D3"], ["A3", "D4"]), (at(135), "G1", ["G2", "D3"], ["B3", "D4"]), (at(139), "A1", ["A2", "E3"], ["A3", "C4"]),
    (at(142), "C2", ["C3", "G3"], ["C4", "E4"]), (at(149), "F#1", ["F#2", "E3"], ["A3", "C4"]), (at(154), "B1", ["B2", "F#3"], ["B3", "D4"]),
    (WHERE + .1, "E1", ["E2", "B2"], ["G3", "D4"]), (NOBODY, "C2", ["C3", "G3"], ["E3", "B3"]), (STILL, "A1", ["A2", "E3"], ["G3", "C4"]), (REACHES + .3, "B1", ["B2", "D3"], ["G3", "D4"]), (GOES, "C2", ["C3", "G3"], ["E3", "C4"]),
    (at(214), "D1", ["D2", "A2"], ["G3", "C4"]), (at(222), "E1", ["E2", "B2"], ["G3", "B3"]), (at(228), "D1", ["D2", "A2"], ["F#3", "C4"]),
    (at(232), "G1", ["G2", "D3"], ["B3", "D4"]), (at(240), "C2", ["C3", "G3"], ["C4", "E4"]), (at(246), "A1", ["A2", "E3"], ["G3", "C4"]), (at(250), "D1", ["D2", "A2"], ["F#3", "C4"]), (at(253), "D1", ["D2", "A2"], ["G3", "C4"]),
    (at(255), "C2", ["C3", "G3"], [None, "E3"]), (THOUGH, "C2", ["C3", "G3"], [None, "Eb3"]), (PINNED, "G1", ["G2", "D3"], ["G3", "Bb3"]), (BLACK - .9, "Eb1", ["Eb2", "Bb2"], ["G3", "Bb3"]), (FILM_ENDS + .4, "G1", ["G2", "D3"], [None, None]),
]
SWELL = [(0, .24), (3.8, .3), (6.2, .56), (8, .42), (9.7, .36), (16, .38), (20.4, .42), (22.6, .46), (24.4, .66), (26.6, .62), (28, .46), (31.8, .4), (35.7, .5), (38.6, .74), (40.8, .56), (42, .42), (44.2, .34), (47.4, .3), (49.6, .32), (51.6, .36),
         (53.4, .28), (56, .36), (58.1, .72), (60, .64), (63.6, .72), (64.2, .3), (66, .22), (70, .24), (71.2, .46), (73.6, .5), (76, .34), (LENGTH, 0)]


def swell(t):
    return float(np.interp(t, [q[0] for q in SWELL], [q[1] for q in SWELL]))


def round_to(page):
    """The box, once more from the beginning, as far as this page's note: [(when, note, seconds, is it the new one)]."""
    k = FACES[page] - sum(n for _, n in HERS[:page])
    out = []
    for i, (note, n) in enumerate(HERS[:page + 1]):
        out.append((at(k), note, n * EIGHTH if i < page else 3 * EIGHTH, i == page))
        k += n
    return out


ROUNDS = [q for page in range(10) for q in round_to(page)] + [q for q in round_to(10) if not q[3]]
# As she goes home with hers; what somebody tries, with the pencil in the air; and the note that wasn't there.
SHE = [(HAS + .05, "D5", .95, .02), (51.15, "B4", .5, -.02), (51.65, "G4", .5, -.02), (52.15, "A4", 1.3, 0)]
TRIES = [(66.65, "E4", .45, -.08), (67.1, "F#4", .5, -.08), (67.6, "G4", 1.6, -.06)]
LAST = [(PINNED + .05, "D4", 3.5, .04)]
# The strings: a note to a face, all through the film.
SUNG = [(at(a), P.midi(HERS[i][0]), (at(b) if b else NOBODY + 3) - at(a)) for i, (a, b) in enumerate(zip(FACES[:9], FACES[1:9] + [None]))]


def heads():
    """[(eighth, how many)]: the bars between one face and the next, in fours, with what is over just before the next one, in threes and twos."""
    out = []
    for a, b in [(16, 31), (31, 38)] + list(zip(FACES[:8], FACES[1:9])) + [(214, FACES[9]), (FACES[9], FACES[10])]:
        n = b - a
        fours, over = divmod(n, 4)
        last = {0: [], 1: [3, 2] if fours else [1], 2: [3, 3] if fours else [2], 3: [3]}[over]
        parts = [4] * (fours - (1 if over in (1, 2) and fours else 0)) + last
        for p in parts:
            out.append((a, p))
            a += p
    return out


def chord(k):
    low, c, v = next((q[1], q[2], q[3]) for q in reversed(CHORDS) if q[0] <= at(k) + .01)
    return [P.midi(low or c[0])] + [P.midi(n) for n in c + v if n]


def many(k):
    """How many of them there are by then."""
    return sum(1 for f in FACES[:9] if f <= k) if k < 200 else 5 if k < FACES[9] else 10


def harmony():
    return [(t, [n for n in [low] + c + v if n]) for t, low, c, v in CHORDS]


def melody():
    return [(t, P.midi(n), s) for t, n, s, _ in ROUNDS + SHE + TRIES + LAST]


def beds():
    return desk.held(FRAMES, CHORDS, swell, LENGTH - 3.6)


def piano():
    lead, hands = blank(), blank()
    p = P.Piano()
    rng = np.random.default_rng(113)

    def play(out, t, note, ring, v, pan=None):
        p.play(out, max(0, t + human(rng, .004)), note, ring, v + rng.uniform(-.012, .012), pan=pan)

    for t, n, s, new in ROUNDS:
        play(lead, t, n, s + (1.6 if new else .25), .5 if new else .38, .08)
        if new and t > at(FACES[4]) - .1:
            play(lead, t, P.midi(n) + 12, 1.6, .42, .1)
    for t, n, s, w in SHE + TRIES + LAST:
        play(lead, t, n, s + 1.2, .44 + w, .08)
    play(lead, at(0), "D5", 3, .4)
    for t, n, v in [(1.13, "G4", .3), (2.13, "B4", .32), (WHERE + .1, "E2", .36), (NOBODY, "C2", .4), (STILL, "A1", .36), (REACHES + .3, "B1", .34), (GOES, "C2", .34), (at(255), "C2", .34), (THOUGH, "Eb3", .3), (PINNED, "G1", .46), (PINNED, "G2", .36), (PINNED + .05, "D5", .3), (BLACK - .9, "Eb1", .4), (FILM_ENDS + .4, "G1", .36)]:
        play(hands, t, n, 4, v)
    for k, n in heads():
        c, v = chord(k), .3 + .012 * many(k)
        play(hands, at(k), c[0] if c[0] >= 28 else c[0] + 12, n * EIGHTH + .2, v + (.05 if k in FACES else 0))
        play(hands, at(k), c[1], n * EIGHTH + .2, v - .03)
        if n > 2:
            play(hands, at(k + 2), c[2], .5, v - .07)
    return {"piano_lead": lead, "piano_hands": hands}


def box():
    b, g = P.Struck("kalimba", .1, 114), P.Struck("vibes", .3, 115)
    rng = np.random.default_rng(116)
    out, far = blank(), blank()
    for t, n, s, new in ROUNDS:
        b.play(out, t + human(rng, .004), P.midi(n) + 12, .5 if new else .4, 2.4, .2, 4600)
        if new:
            g.play(far, t, P.midi(n) + 12, .3, 5, -.3, 6000)
    for t, n, s, w in SHE + TRIES + LAST:
        b.play(out, t + human(rng, .004), P.midi(n) + 12, .4 + w, 2.4, .2, 4200)
    g.play(far, PINNED + .05, "D5", .34, 6, -.2, 6000)
    b.play(out, at(0), "D6", .34, 2.4, .2, 4200)
    b.play(out, FILM_ENDS + .4, "D5", .3, 3, .2, 3600)
    return {"box": out, "vibes": far}


def counting():
    """What keeps count: a marimba on every eighth, from the second face on; plucked cellos under it; a bow or two more with everybody who comes."""
    wood, pluck, bows = blank(), blank(), blank()
    m, z = P.Struck("marimba", .3, 117), P.Struck("cellos_pizz", .25, 118)
    c, v = P.Strings("cellos", .25, .2, 119), P.Strings("violas", .3, -.2, 120)
    rng = np.random.default_rng(121)
    for k, n in heads():
        q, there = chord(k), many(k)
        z.play(pluck, at(k) + human(rng, .004), q[1], .46 + .02 * there, 1.4, .15, 3500)
        if n > 2:
            z.play(pluck, at(k + 2) + human(rng, .004), q[2], .34 + .02 * there, 1, .1, 3500)
        up = sorted({x + 12 if x < 55 else x for x in q[2:]})
        for j in range(n):
            t = at(k + j)
            if there >= 2 or k >= 200:
                small = 127 <= k < 135                                          # (she is only little)
                x = up[[0, 1, 2, 1][j] % len(up)] + (12 if small else 0)
                m.play(wood, t + human(rng, .003), x, (.32 if small else .36 + .016 * there) + (.06 if j == 0 else 0), .7, -.25 + .12 * (j % 4), 3500)
            if there >= 3 and not 127 <= k < 135:
                x = [q[1], q[2], up[0], q[2]][j]
                (c if j % 2 == 0 else v).play(bows, t + human(rng, .003), x, .13, .2 + .028 * there + (.06 if j == 0 else 0), attack=.02, release=.13)
    for i, t in enumerate(TICKS):                                              # the pencil
        q = chord(near(t))
        z.play(pluck, at(near(t)), q[2] + 12, .5, .8, -.1, 4500)
        z.play(pluck, at(near(t)) + .02, q[3] + 12, .44, .8, .1, 4500)
    return {"wood": wood, "pluck": pluck, "motor": bows}


def singing():
    """Her tune, a note to a face."""
    out, low_ = blank(), blank()
    hi, mid, c = P.Strings("violins", .4, -.25, 122), P.Strings("violas", .35, .05, 123), P.Strings("cellos", .3, .2, 124)
    dyn = [(9.6, .3), (12, .34), (16, .3), (20.4, .38), (22.6, .46), (24.4, .62), (27, .5), (29.4, .54), (31.9, .4), (35.6, .5), (38.6, .72), (40.6, .5), (42, .36), (44, .3), (46, .26), (47.2, .12)]
    mid.line(out, [(t, n - 12, s) for t, n, s in SUNG[:4]] + [(SUNG[4][0], SUNG[4][1] - 12, 1.2)], dyn, attack=.24, overlap=.3, first=.8, last=1.4)
    hi.line(out, [(t, n + (12 if n < 71 else 0), s) for t, n, s in SUNG[4:]], dyn, attack=.2, overlap=.3, first=.5, last=2)
    mid.line(out, [(t, n, s) for t, n, s in SUNG[4:]], [(t, v * .8) for t, v in dyn], attack=.2, overlap=.3, first=.5, last=2)
    c.line(low_, [(at(k), P.midi(n), e * EIGHTH) for k, n, e in [(97, "D3", 4), (101, "G3", 4), (105, "E3", 5), (110, "B3", 7), (117, "C4", 7), (124, "B3", 3), (127, "A3", 8), (135, "B3", 4), (139, "D4", 3), (142, "E4", 7), (149, "C4", 5), (154, "D4", 10)]],
           [(at(97), .5), (at(110), .4), (at(117), .46), (at(127), .3), (at(142), .46), (at(154), .56), (at(164), .24)], attack=.2, overlap=.3, first=.6, last=1.6)
    # The walk up the street; the tenth of them; and once more round.
    hi.line(out, [(at(16), P.midi("G4"), 1), (at(20), P.midi("B4"), 1), (at(24), P.midi("C5"), 1), (at(28), P.midi("E5"), .75), (at(31), P.midi("D5"), 1.6)], [(4, .2), (6.6, .46), (8.4, .3), (9.6, .1)], attack=.24, overlap=.3, first=.9, last=1.2)
    hi.line(out, [(at(228), P.midi("F#5"), 1), (at(232), P.midi("G5"), 2), (at(240), P.midi("A5"), .5), (at(242), P.midi("B5"), 1), (at(246), P.midi("C6"), 1), (at(250), P.midi("A5"), 1.1)], [(at(228), .2), (at(232), .66), (at(238), .52), (at(246), .56), (at(250), .7), (at(255), .5)], attack=.18, overlap=.26, first=.6, last=.5)
    mid.line(out, [(at(232), P.midi("G4"), 2), (at(240), P.midi("E4"), 1.5), (at(246), P.midi("G4"), 1), (at(250), P.midi("F#4"), 1.1)], [(at(232), .54), (at(240), .44), (at(250), .56), (at(255), .4)], attack=.18, overlap=.26, first=.4, last=.5)
    c.line(low_, [(at(232), P.midi("B3"), 2), (at(240), P.midi("C4"), 1.5), (at(246), P.midi("E4"), 1), (at(250), P.midi("D4"), 1.1)], [(at(232), .56), (at(250), .5), (at(255), .3)], attack=.18, overlap=.26, first=.4, last=.5)
    hi.play(out, at(255) + .1, "G5", THOUGH - at(255) - .1, [(0, .06), (1.4, .2), (3.6, .1)], attack=1.2, release=1.4)         # one of them left, high up
    hi.play(out, PINNED, "D5", 4.6, [(0, .05), (1.6, .36), (4.6, .14)], attack=.8, release=2.4)
    mid.play(out, PINNED, "D4", 5, [(0, .1), (1.6, .4), (5, .14)], attack=.6, release=2.4)
    c.play(low_, PINNED, "D3", 5, [(0, .16), (1.6, .46), (5, .16)], attack=.5, release=2.4)
    return {"violins": out, "cello_song": low_}


def horns():
    out = blank()
    h = P.Strings("horns", .25, -.15, 125)
    for a, b, notes, v, w, attack, release in [(at(97), at(105), ["D3", "B3"], .46, .3, .3, .8), (at(149), at(162), ["F#3", "B3"], .3, .4, .6, 1.4), (at(228), at(240), ["D3", "B3"], .3, .46, .6, .8), (PINNED + .2, BLACK, ["D3", "Bb3"], .16, .36, 1, 1.6)]:
        for n in notes:
            h.play(out, a - .02, n, b - a + .1, [(0, v), (b - a, w)], attack=attack, release=release)
    return {"horns": out}


AIR = [(0, at(16) + .4, ["D5", "G4"], .36, 1.6, 1.4), (at(16) - .3, at(38), ["G4", "E5"], .44, 1.4, 1.6), (at(97) - .3, at(110), ["D5", "G4"], .44, 1.2, 1.4), (at(154) - .4, NOBODY + .4, ["F#4", "B4"], .46, 1.2, 1.2), (NOBODY - .3, STILL + .4, ["F#4", "B4"], .46, .9, 1.2), (STILL - .2, at(214) + .4, ["G4", "D5"], .38, 1, 1.4),
       (at(232) - .3, at(255), ["G4", "D5"], .46, .8, .5), (at(255) - .1, THOUGH + .3, ["G4", "E4"], .36, .8, 1), (THOUGH - .2, PINNED + .4, ["G4", "Eb4"], .36, .8, 1), (PINNED - .2, 79.5, ["D5", "G4"], .46, 1, 3)]
CROWD = [(at(97), at(110), ["G3", "D4", "B3"], "ah", .44, .6, 1.4), (at(154) - .1, WHERE + .3, ["F#3", "B3", "D4"], "ah", .5, .4, 1.4), (NOBODY, STILL, ["E3", "B3"], "uh", .36, .8, 1.4), (at(232), at(246), ["G3", "D4", "B3"], "ah", .54, .3, 1), (PINNED, 76, ["G3", "D4", "Bb3"], "uh", .46, 1, 2.6)]
CALLS = [(NOBODY + .25, [("B4", .3), ("D5", 1.4), ("B4", 1.2)], .5, "far"), (PINNED + .55, [("Bb4", .3), ("C5", 1.35), ("Bb4", 1.1)], .6, "far")]


def air():
    out = blank()
    for i, (a, b, notes, level, up, down) in enumerate(AIR):
        P.cloud(out, max(0, a - .3), b - a + .3, notes, "violins", level, up, down, .6, 2300, seed=1210 + i)
        P.cloud(out, max(0, a - .3), b - a + .3, [P.midi(n) - 12 for n in notes[:2]], "cellos", level, up, down, .6, 1200, seed=1230 + i)
    return {"air": out}


def crowd():
    out = blank()
    for i, (a, b, notes, vowel, level, up, down) in enumerate(CROWD):
        P.cloud(out, a, b - a, notes, "choir:" + vowel, level, up, down, .35, 2800, seed=1250 + i, side=.75)
    return {"voices": out}


def singer():
    import voice
    parts = voice.sing(CALLS, FRAMES, harmony=harmony(), seed=1216)
    return {name: parts[name] for name in ("voice", "voice_low", "voice_far", "answer")}


def drums():
    import kit
    out = blank()
    bass, skin = kit.hits("bass_drum"), kit.hits("frame_drum_muted")
    for k, n in heads():
        there = many(k)
        if there >= 5 and not 113 <= k < 117 and not 127 <= k < 135:            # (she knocks there herself)
            P.put(out, at(k), P.lowpass(P.seated(bass.render(.28 + .02 * there), .15), 260, 2) * P.db(-22 * (.72 - .02 * there)))
            for j in range(2, n, 2):
                skin.play(out, at(k + j), .3 + .01 * there, .2)
    for t, v in [(PINNED, .42), (FILM_ENDS + .4, .3)]:
        P.put(out, t, P.lowpass(P.seated(bass.render(v), .15), 260, 2) * P.db(-22 * (1 - v)))
    return {"drums": out}


PLAYED = {"piano": piano, "singer": singer, "beds": beds, "counting": counting, "singing": singing, "horns": horns, "box": box, "air": air, "crowd": crowd, "drums": drums}
# bus: (loudness of its loudest ten seconds in LUFS, low cut, high shelf corner and dB, hall, far, width)
DESK = {
    "piano_lead": (-24, 80, (4000, .5), .34, .16, 1.0), "piano_hands": (-26, 30, (2500, -2), .28, .08, 1.2), "bed": (-26, 55, (2800, -1), .40, .12, 1.15),
    "basses": (-26, 28, (900, -5), .14, .0, .9), "cello_song": (-26, 60, (3000, -1), .42, .12, 1.0), "motor": (-29.5, 70, (3000, 1), .24, .05, 1.1), "wood": (-27.5, 120, (3500, 0), .26, .08, 1.15), "pluck": (-26, 60, (3500, 0), .28, .08, 1.1),
    "voice_far": (-28, 150, None, .70, .9, 1.0), "answer": (-32, 150, None, .5, .3, 1.0), "violins": (-24, 150, (3200, -1.5), .48, .22, 1.1),
    "horns": (-28.5, 80, (2200, -1), .55, .22, 1.1), "box": (-27, 250, (3500, 0), .32, .22, 1.2), "vibes": (-34, 250, (4000, 0), .35, .8, 1.2),
    "air": (-30, 140, (2500, 0), .25, .30, 1.2), "voices": (-29.5, 130, (3000, 0), .40, .45, 1.25), "sub": (-28.5, 24, None, 0, 0, 0),
    "drums": (-31, 26, (1800, -1), .28, .12, .9),
}
GIVE_WAY = {"violins": 4, "cello_song": 3, "voices": 4, "horns": 3, "piano_lead": 2, "bed": 1.5, "piano_hands": 1}
SCORE = desk.Score("nine_and_one", LENGTH, PLAYED, DESK, [(LENGTH - .3, LENGTH, .25)], GIVE_WAY)
# The finished mix, evened out: (second, dB).
LEVEL = [(0, 4.5), (3.6, 4), (5, 2), (9, 1.5), (19, 1.5), (23.5, -.5), (29, -1), (33, 0), (37, -2), (40, -2), (42.5, 2.5), (47, 1), (49, 3), (55, 2), (57.5, -1), (59, -3), (63.6, -2.5), (64.6, 2), (66, 4.5), (69.6, 4.5), (71, 0), (73, -2.5), (75, -.5), (77, 1.5), (LENGTH, 1.5)]


def level(x):
    return x * P.db(np.interp(np.arange(len(x)) / RATE, [q[0] for q in LEVEL], [q[1] for q in LEVEL]))[:, None]


if __name__ == "__main__":
    SCORE.main(level)
