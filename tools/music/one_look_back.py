"""One Look Back: Lily holds the street with her arms out, everyone runs, and somebody stops (reborn/LeavingGeometry, client/reborn/LeavingFilm; Volume Two, Chapter One). D minor, and F for as long as
somebody looks back.

    py -3 -I tools/music/one_look_back.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/one_look_back.wav and .mp3. The clock is the film's own, seconds from its first tick.

It is five pictures with the dark between them, and the run has one beat all through them, .475 s: nine to the first, eight to the street, eight to the last lamp (b(0), b(9), b(17), b(25)). So the dark is only
somebody's eyes shutting, and the music never stops for it. The tune is the great one (what_the_sky_let_go.py), a bar to each half of a picture, and it is on its way up to its top (A5) as whoever looks
back stops.

THE RUN STOPS WITH THEM. What is under the lamp is one small figure, and that is Lily's own tune on the box (nine_evenings.py), in F, with nobody else moving. It gets to its fourth bar's Bb, and
she turns to go home, and the dark takes it. Then the wheat, and everybody is running again.

The man is one note for her, from nothing and back, that stays where it is while her tune goes round it; and near for the wheat, where he leaps.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import scene  # noqa: E402
from scene import P, desk  # noqa: E402

STREET, LAMP, LOOK, STOPS, TURNS_ROUND, SHE_GOES, WHEAT, FILM_ENDS = 4.3, 8.1, 11.9, 13.1, 13.7, 14.7, 17.8, 22.0
LENGTH = 28.6
BEAT = .475


def b(beat):
    return BEAT * beat


def w(beat):
    """The wheat has its own beginning, half a beat off the rest of it."""
    return WHEAT + BEAT * beat


CHORDS = [
    (0, "D1", ["D2", "A2"], ["F3", "D4"]), (b(4), "Bb1", ["Bb2", "F3"], ["F3", "D4"]), (b(7), "A1", ["A2", "E3"], ["A3", "C#4"]),
    (b(9), "D1", ["D2", "A2"], ["A3", "D4"]), (b(13), "F1", ["F2", "C3"], ["A3", "C4"]), (b(17), "Bb1", ["Bb2", "F3"], ["Bb3", "D4"]), (b(21), "C2", ["C3", "G3"], ["C4", "E4"]), (b(23), "Bb1", ["Bb2", "F3"], ["Bb3", "D4"]),
    (b(25), "F1", ["F2", "C3"], ["A3", "C4"]), (STOPS, "F1", ["F2", "C3"], ["A3", None]), (15.2, "C2", ["C3", "G3"], ["C4", "E4"]), (16.2, "Bb1", ["Bb2", "F3"], [None, "D4"]),
    (w(0), "D1", ["D2", "A2"], ["F3", "D4"]), (w(4), "Bb1", ["Bb2", "F3"], ["Bb3", "D4"]), (w(8), "G1", ["G2", "D3"], ["Bb3", "D4"]), (w(10), "A1", ["A2", "E3"], ["A3", "C#4"]), (w(12), "D1", ["D2", "A2"], ["A3", "D4"]), (w(16), "D1", ["D2", "A2"], [None, None]),
]
SWELL = [(0, .4), (1.9, .46), (3.6, .6), (4.3, .7), (8.0, .76), (10.4, .84), (11.8, .92), (12.8, .8), (13.6, .46), (15.2, .36), (16.6, .44), (17.4, .66), (17.9, .92), (20, .94), (22.4, .9), (23.6, .8), (25, .5), (LENGTH, 0)]

# The great tune, a bar to four beats. (beat, note, beats)
GREAT = [(8, "A4", 1), (9, "F5", 2), (11, "E5", 1), (12, "D5", 1), (13, "C5", 3), (16, "A4", 1), (17, "F5", 2), (19, "E5", 1), (20, "C5", 1), (21, "D5", 3), (24, "C5", 1)]
TOP = [(b(25), "A5", 1.9)]
# And in the wheat, what is left of it, under the man. (beat, note, beats)
AFTER = [(0, "A4", 4), (4, "Bb4", 2), (6, "F4", 2), (8, "G4", 1), (9, "F4", 1), (10, "E4", 2), (12, "D4", 5)]
# Lily's, for one small figure under a lamp. (second, note, seconds, weight)
HERS = [(13.4, "C5", 1.0, .04), (14.4, "A4", .5, 0), (14.9, "F4", .5, -.02), (15.4, "G4", .5, 0), (15.9, "A4", .5, .02), (16.4, "Bb4", 1.2, .04)]


def great():
    return [(b(k), n, b(s)) for k, n, s in GREAT] + TOP


def after():
    return [(w(k), n, b(s)) for k, n, s in AFTER]


def melody():
    return [(t, P.midi(n), s) for t, n, s in great() + after()] + [(t, P.midi(n), s) for t, n, s, _ in HERS]


S = scene.Scene("one_look_back", LENGTH, CHORDS, SWELL, 211)
harmony = S.harmony


def shift(notes, by):
    return [(q[0], P.midi(q[1]) + by) + tuple(q[2:]) for q in notes]


def piano():
    lead = [(t, n, s + .2, .5) for t, n, s in great()[:-1]] + [(t, n, s + .2, .42) for t, n, s in shift(great()[5:-1], 12)] + [(TOP[0][0], "A5", 2, .52), (TOP[0][0], "A4", 2, .44)]
    lead += [(t, n, s + .9, .42 + v) for t, n, s, v in HERS] + [(t, n, s + .3, .5) for t, n, s in shift(after(), 12)[:-1]] + [(w(12), "D5", 3, .46), (w(14), "A5", 2.4, .34), (w(16), "F5", 3, .32)]
    hands = []
    for k in range(27):                                                        # feet
        q = S.chord(b(k))
        hands.append((b(k), [q[0], q[2], q[1], q[2]][k % 4], .44, .5 + .006 * k + (.1 if k in (0, 4, 9, 13, 17, 21, 25) else 0)))
        if k in (0, 4, 9, 13, 17, 21, 25):
            hands.append((b(k), q[0] + 12, .8, .5 + .006 * k))
    hands += [(STOPS, "F1", 2.6, .42), (STOPS, "C2", 2.6, .34), (15.2, "C2", 1.2, .34), (16.2, "Bb1", 1.6, .36)]
    for k in range(12):
        q = S.chord(w(k))
        hands.append((w(k), [q[0], q[2], q[1], q[2]][k % 4], .44, .66 + (.12 if k % 4 == 0 else 0)))
        if k % 4 == 0:
            hands.append((w(k), q[0] + 12, .8, .66))
    hands += [(w(12), "D1", 5, .72), (w(12), "D2", 5, .62), (w(14), "A2", 3, .4), (w(16), "D2", 4, .34)]
    return S.keys(lead, hands)


def box():
    return S.struck([(t, n, .36 + v) for t, n, _, v in HERS], [(b(9), "D6", .34), (b(17), "D6", .36), (b(25), "A5", .4), (13.4, "F5", .3), (15.4, "E5", .26), (WHEAT, "D6", .4), (w(16), "A5", .28)])


def violins():
    out, light = S.blank(), S.blank()
    loud = [(0, .4), (3.7, .56), (4.3, .7), (8, .78), (11.8, .96), (12.8, .74), (13.7, .3)]
    # Her arms out, and they go past behind her: three steps up to where the tune is.
    S.section(out, "violins", [(0, "D5", b(2)), (b(2), "E5", b(2)), (b(4), "F5", b(3)), (b(7), "E5", b(1))] + great(), loud, -.3, attack=.08, overlap=.16, first=.2, last=1.0)
    S.section(out, "violins", shift(great(), -12), loud, .35, attack=.08, overlap=.16, first=.1, last=1.0)
    S.section(out, "violas", [(b(9), "A4", b(4)), (b(13), "F4", b(4)), (b(17), "D4", b(4)), (b(21), "G4", b(2)), (b(23), "F4", b(2)), (b(25), "C5", 1.9)], loud, .1, attack=.1, overlap=.2, first=.2, last=1.0)
    S.section(light, "violins", [(STOPS, "C6", 3.1), (16.2, "D6", 1.7)], [(13.1, .3), (14.6, .3), (16.4, .26), (17.7, .3)], -.2, attack=.5, overlap=.5, first=.8, last=.6)
    run = [(17.8, .92), (19.8, .94), (22, .92), (23.6, .8), (25, .4), (26.4, .12)]
    S.section(out, "violins", shift(after(), 12), run, -.35, attack=.08, overlap=.18, first=.05, last=2.4)
    S.section(out, "violins", after(), run, .35, attack=.08, overlap=.18, first=.05, last=2.4)
    S.section(out, "violas", [(w(0), "F4", b(4)), (w(4), "D4", b(4)), (w(8), "D4", b(2)), (w(10), "C#4", b(2)), (w(12), "F4", b(5))], run, .1, attack=.08, overlap=.18, first=.05, last=2.4)
    return {"violins": out, "light": light}


def cellos():
    out, motor = S.blank(), S.blank()
    S.section(out, "cellos", [(0, "D3", b(4)), (b(4), "Bb2", b(3)), (b(7), "C#3", b(2)), (b(9), "D3", b(3)), (b(12), "E3", b(1)), (b(13), "F3", b(3)), (b(16), "G3", b(1)), (b(17), "Bb3", b(4)), (b(21), "G3", b(2)), (b(23), "F3", b(2)), (b(25), "F3", 1.4)], [(0, .6), (4.3, .74), (11.8, .92), (13.2, .4)], .2, attack=.08, overlap=.16, first=.05, last=.9)
    S.section(out, "cellos", [(13.4, "A3", 1.8), (15.2, "G3", 1.0), (16.2, "F3", 1.4)], [(13.4, .26), (15, .34), (17.4, .3)], .2, attack=.4, overlap=.4, first=.6, last=.6)
    S.section(out, "cellos", [(w(0), "D3", b(4)), (w(4), "F3", b(4)), (w(8), "Bb2", b(2)), (w(10), "A2", b(2)), (w(12), "D3", b(5))], [(17.8, .94), (22.8, .9), (25, .4), (26.4, .1)], .2, attack=.06, overlap=.16, first=.04, last=2.2)
    bows, loud = [], scene.curve([(0, .44), (4.2, .62), (8, .72), (11.8, .9), (12.4, .7), (13.2, .24), (17.3, .3), (17.8, .92), (22.4, .84), (23.6, .66), (25.4, .12)])
    for k in range(110):                                                       # four bows to a step, until somebody stands still
        t = b(k / 4)
        if t > STOPS + .1:
            break
        q = S.chord(t)
        bows.append((t, [q[1] + 12, q[2], q[-1], q[2]][k % 4], .09, loud(t) - (0 if k % 2 == 0 else .1) + (.06 if k % 4 == 0 else 0)))
    for k in range(-4, 64):
        t = w(k / 4)
        q = S.chord(max(t, w(0)))
        bows.append((t, [q[1] + 12, q[2], q[-1], q[2]][k % 4], .09, loud(t) - (0 if k % 2 == 0 else .1) + (.06 if k % 4 == 0 else 0)))
    return {"cello_song": out, "motor": S.short(motor, bows)}


def horns():
    parts = [(0, b(4), ["D3", "A3"], .5, .4, .06, .2), (b(4), b(7), ["Bb2", "F3"], .5, .56, .1, .1), (b(7), b(9), ["A2", "E3"], .6, .7, .06, .06), (b(9), b(13), ["D3", "A3"], .74, .6, .05, .1), (b(13), b(17), ["F3", "C4"], .66, .66, .08, .1),
             (b(17), b(21), ["F3", "Bb3"], .74, .72, .06, .1), (b(21), b(25), ["G3", "C4"], .74, .86, .08, .06), (b(25), 13.0, ["F3", "C4"], .92, .4, .05, 1.0),
             (w(0), w(4), ["D3", "A3"], .94, .8, .03, .1), (w(4), w(8), ["F3", "Bb3"], .84, .84, .05, .1), (w(8), w(10), ["G3", "Bb3"], .84, .84, .05, .06), (w(10), w(12), ["A3", "C#4"], .86, .9, .05, .06), (w(12), 25.2, ["D3", "A3"], .86, .24, .05, 1.6)]
    return {"horns": S.chorale(S.blank(), "horns", parts, -.15)}


CALLS = [(WHEAT + .1, [("C5", 1.75), ("F5", 1.9), ("D5", .95)], .95, "near")]
SWELLS = [(TURNS_ROUND - .05, "C5", 2.6, .42)]


def singer():
    return S.man(CALLS, SWELLS)


def air():
    return S.clouds([(0, b(9), ["D5", "A4"], .48, .3, .4), (b(9), b(17), ["A5", "D5"], .5, .2, .4), (b(17), b(25), ["D5", "F5"], .54, .2, .2), (b(25), STOPS + .5, ["C5", "A5"], .56, .1, 1), (STOPS, WHEAT - .2, ["C5", "F5"], .44, .8, .6), (WHEAT, w(8), ["A5", "D5"], .6, .06, .3), (w(8), w(12), ["G5", "D5"], .54, .1, .2), (w(12), 26, ["A5", "D5"], .5, .1, 2.6)])


def crowd():
    return S.crowd([(b(9), b(13), ["D3", "A3", "D4"], "uh", .56, .2, .2), (b(13), b(17), ["F3", "A3", "C4"], "ah", .6, .2, .2), (b(17), b(21), ["F3", "Bb3", "D4"], "ah", .66, .1, .1), (b(21), b(25), ["G3", "C4", "E4"], "ah", .72, .1, .1), (b(25), 13.0, ["F3", "A3", "C4"], "ah", .8, .06, 1.2),
                    (w(0), w(4), ["D3", "A3", "D4"], "ah", .86, .04, .1), (w(4), w(8), ["F3", "Bb3", "D4"], "ah", .8, .06, .1), (w(8), w(10), ["G3", "Bb3", "D4"], "ah", .76, .06, .06), (w(10), w(12), ["A3", "C#4", "E4"], "ah", .8, .06, .06), (w(12), 25, ["D3", "A3", "D4"], "ah", .74, .06, 2.2)])


def drums():
    hits = [(0, .7), (b(2), .4), (b(4), .6), (b(6), .44), (b(8), .5)] + [(b(9 + k), .74 if k % 4 == 0 else .5) for k in range(0, 16, 2)] + [(b(24), .6), (b(25), .84)]
    hits += [(w(k), (.96 if k == 0 else .8) if k % 4 == 0 else .56) for k in range(0, 13, 2)]
    return S.drums(hits, [(STREET, -12), (WHEAT, -5)])


PLAYED = {"piano": piano, "singer": singer, "beds": S.beds, "violins": violins, "cellos": cellos, "horns": horns, "box": box, "air": air, "crowd": crowd, "drums": drums}
DESK = dict(scene.desk_with(without=("pluck", "voice_far"), box=-34, light=-33, motor=-27), voice_glide=scene.GLIDE)
SCORE = desk.Score(S.name, LENGTH, PLAYED, DESK, S.silent, scene.GIVE_WAY)
LEVEL = [(0, 1), (4, 0), (11, -1), (12.6, -.5), (14, 0), (16.4, .5), (17.4, 2), (17.8, -2), (22, -2), (25, 1), (LENGTH, 1)]

if __name__ == "__main__":
    SCORE.main(scene.levelled(LEVEL))
