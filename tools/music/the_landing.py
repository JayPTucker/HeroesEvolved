"""The Landing: the fall into the new world, the strike, VOLUME TWO and CHAPTER ONE over the first town, and the king of the Endborn.
It goes on from how_it_ends.py and hands over to what_the_sky_let_go.py as they come round. D minor.

    py -3 -I tools/music/the_landing.py            # plays every part (all at once), then mixes; --mix and --only as in how_it_ends.py

Writes build/music-preview/the_landing.wav and .mp3. ship.py puts it in the mod, after how_it_ends.wav, in one file.

The user, December 25, 2026: "I like everything you made in the part-2 after like 1:44", which is where this begins. So it is settled:
the notes and every gain (FIXED) are the ones they heard, all but the singer's, who was written again with the rest of the ending's. They heard it as the last part of the first How It Ends, which
`git show 38b9befd:tools/music/how_it_ends.py` still plays note for note; from here only the players' tiny unevenness is drawn afresh.

The clock is seconds from LEAD before the fall begins. The title is the second half of What the Sky Let Go's tune on its own chords: its top
note falls as CHAPTER ONE appears, and it stops on the chord before home. The king has two notes a half step apart, and is cut off as he
gives his order: the one silence in it, and the user kept it. There was another at the strike ("if we can fill in the gap from when the
music stops after the crash landing, then its pretty solid"), so now the climb comes down on the chord it was climbing to, and that rings on
under the title's first bar (`strike`).
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import players as P  # noqa: E402  (first: it puts build/audio-tools on the path)
import numpy as np  # noqa: E402

import desk  # noqa: E402
import how_it_ends as before  # noqa: E402
import what_the_sky_let_go as sky  # noqa: E402

RATE = P.RATE
human = before.human
LEAD = 1.0                                                                     # what comes in slowly has begun before it is heard


def G(seconds):
    """A time in the second film (from his last line on), on this clock."""
    return seconds - 104.4 + LEAD


FALLING, LANDED, TITLE, THRONE, SAYS, ANSWERS, ORDERED, WAKES = LEAD, G(112.8), G(115.15), G(145.5), G(150.3), G(154.05), G(159.1), G(160.9)
LENGTH = WAKES + .5
FRAMES = int(LENGTH * RATE)
BAR = 3.78                                                                     # the title: 63 beats a minute
SILENT = [(0, FALLING, .001), (ORDERED, LENGTH, .06)]


def blank():
    return np.zeros((FRAMES, 2), np.float32)


def title(bar, beat=0.0):
    return TITLE + (bar + beat / 4) * BAR


# Each stretch is one bow: (its chords (from, basses, cellos, violas), where it ends, how it goes away, its swell).
HELD = [
    ([(FALLING, "D1", ["D2", "A2"], ["D3", "F3"]), (FALLING + 2.4, "D1", ["D2", "Bb2"], ["F3", "Bb3"]), (FALLING + 4.8, "G1", ["G2", "D3"], ["Bb3", "D4"]),
      (FALLING + 7.2, "A1", ["A2", "E3"], ["Db4", "G4"])], LANDED + .2, .2, [(FALLING, .3), (FALLING + 4, .55), (LANDED, 1)]),
    ([(title(1), "Bb1", ["Bb2", "F3"], ["D3", "A3"]), (title(2), "A1", ["A2", "F3"], ["C4", "E4"]), (title(3), "G1", ["G2", "D3"], ["C4", "E4"]),
      (title(4), "G1", ["G2", "D3"], ["Bb3", "D4"]), (title(5), "A1", ["A2", "F3"], ["C4", "E4"]), (title(6), "Eb1", ["Eb2", "Bb2"], ["G3", "D4"]),
      (title(7), "A1", ["A2", "E3"], ["G3", "D4"])], title(7.55), 1.6,
     [(title(1), .16), (title(2), .3), (title(3), .44), (title(4), .7), (title(5), .8), (title(6), .98), (title(7), .8), (title(7.6), .4)]),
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
        for name, notes in [("basses", [c[1] for c in chords])] + [(n, [c[k][v] for c in chords]) for n, k in (("cellos", 2), ("violas", 3)) for v in range(2)]:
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
        for i, c in enumerate(chords):                                         # and a sine under the basses, felt more than heard
            n = P.midi(c[1])
            while n > 33:
                n -= 12
            a, b = starts[i], starts[i + 1]
            t = np.arange(int((b - a + .5) * RATE)) / RATE
            env = np.sin(np.clip(t / .15, 0, 1) * np.pi / 2) ** 2 * np.cos(np.clip((t - (b - a)) / min(.4, release + .05), 0, 1) * np.pi / 2) ** 2
            x = np.sin(2 * np.pi * P.hz(n) * t) * env * .1 * 10 ** (-20 * (1 - np.interp(t + a, ts, vs)) / 20)
            P.put(sub, a, np.stack([x, x], axis=1).astype(np.float32))
    return {"bed": bed, "basses": low, "sub": sub}


def violins():
    out = blank()
    hi, mid = P.Strings("violins", .4, -.25, 19), P.Strings("violas", .35, 0, 20)
    climb = ["D5", "E5", "F5", "G5", "A5", "Bb5", "C6", "Db6", "D6", "E6", "F6", "G6", "A6", "Bb6"]       # falling: a scale with no top
    hi.line(out, [(FALLING + .6 * k, P.midi(n), .6) for k, n in enumerate(climb)], [(FALLING, .2), (FALLING + 5, .6), (LANDED, .95)], attack=.1, overlap=.2, first=.6, last=.05)
    second = [(title(bar, b), P.midi(n) + sky.KEY, ln * BAR / 4) for bar, b, n, ln, _ in sky.TUNE if bar >= 4 or (bar == 3 and b == 3)]
    second[-1] = (second[-1][0], second[-1][1], 2.4 * BAR / 4)
    dyn = [(title(3, 3), .5), (title(4), .72), (title(5), .74), (title(6), 1), (title(7), .8), (title(7.6), .4)]
    hi.line(out, second, dyn, attack=.16, overlap=.24, first=.35, last=1.6)
    mid.line(out, [(t, n - 12, s) for t, n, s in second], [(t, v * .9) for t, v in dyn], attack=.16, overlap=.26, first=.35, last=1.6)
    return {"violins": out}


def cello_song():
    """The motor of the fall in short bows, and the king's two notes with the step he takes down from them."""
    out, motor = blank(), blank()
    c, d = P.Strings("cellos", .3, .2, 17), P.Strings("violas", .3, -.2, 18)
    rng = np.random.default_rng(71)
    for k in range(28):
        note = [("D3", "A3", "F3", "A3"), ("D3", "Bb3", "F3", "Bb3"), ("G3", "D4", "Bb3", "D4"), ("A3", "E4", "Db4", "G4")][min(3, k // 8)][k % 4]
        (c if k % 2 == 0 else d).play(motor, FALLING + k * .3 + human(rng, .004), note, .13, .32 + .024 * k + (.1 if k % 4 == 0 else 0), attack=.025, release=.14)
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

    chord(FALLING + 4.8, LANDED, ["D3", "G3", "Bb3"], .3, .95, .05, 1.5)
    chord(title(4), title(5), ["D3", "G3", "Bb3"], .5, .6)
    chord(title(5), title(6), ["C3", "F3", "A3"], .6, .68)
    chord(title(6), title(7), ["Eb3", "G3", "Bb3"], .85, .85)
    chord(title(7), title(7.5), ["D3", "E3", "A3"], .7, .4, 1.5)
    chord(ANSWERS, ANSWERS + 1.8, ["Db3", "Ab3"], .9, .45, .6, .04)
    chord(ANSWERS + 2.4, ORDERED + .3, ["D3", "Ab3", "Eb4"], .35, 1, .1)
    return {"horns": out}


def piano():
    """The tune alone with its own left hand, then in octaves over everyone."""
    lead, hands = blank(), blank()
    p = P.Piano()
    rng = np.random.default_rng(41)

    def play(out, t, note, ring, v, pan=None):
        p.play(out, t + human(rng), note, ring, v, pan=pan)

    for bar, b, note, length, w in sky.TUNE:
        t, n = title(bar, b) + (.012 if b == 0 else 0), P.midi(note) + sky.KEY
        ring = length * BAR / 4 + (.5 if length < 2 else .9)
        if bar < 3 or (bar == 3 and b < 3):
            play(lead, t, n - 12, ring, .6 + w, .08)
        else:
            play(lead, t, n, ring, .7 + w, .08)
            play(lead, t - .008, n - 12, ring, .62 + w, -.02)
    for bar in range(4):
        for b, note, w in sky.ALONE[bar + 2]:
            play(hands, title(bar, b), P.midi(note) + sky.KEY, (4 - b) * BAR / 4 + .1, .47 + w)
    for bar in range(4, 8):
        low = P.midi(sky.LOW[bar + 26]) + sky.KEY
        play(hands, title(bar), low, BAR, .7)
        play(hands, title(bar), low + 12, BAR, .66)
        if bar < 7:
            names = sky.ROLL[bar + 26].split()
            for k in range(16):
                play(hands, title(bar, k * .25), P.midi(names[(0, 1, 2, 3, 2, 1, 2, 3, 0, 1, 2, 3, 2, 3, 2, 1)[k]]) + sky.KEY, BAR / 4,
                     .46 + (.05 if k % 4 == 0 else 0) + rng.uniform(-.03, .03))
    for t, v in ((THRONE + .5, .5), (SAYS, .6), (ANSWERS, .85), (ANSWERS + 2.4, .75)):
        play(hands, t, "D1", 5, v)
    return {"piano_lead": lead, "piano_hands": hands}


def ticking():
    rng = np.random.default_rng(29)
    out, far = blank(), blank()
    m, k, h = P.Struck("marimba", .15, 31), P.Struck("kalimba", .1, 32), P.Struck("vibes", .2, 33)
    for s in range(56):
        m.play(out, FALLING + s * .15, ("D4", "A4", "F4", "D5")[s % 4] if s < 32 else ("G4", "D5", "Bb4", "F5")[s % 4], .3 + .008 * s, 1, .35 if s % 2 else -.35, 4000)
    for bar in (2, 3):
        names = sky.TICK[bar + 10].split()
        for e in range(8):
            n = P.midi(names[sky.ORDER[e]]) + sky.KEY
            m.play(out, title(bar, e * .5) + human(rng), n - 12, .46 + rng.uniform(-.05, .05), 2.5, -.3, 2600)
            if e % 2:
                k.play(out, title(bar, e * .5) + .004, n, .34, 2.5, .3, 3200)
    h.play(far, title(0, 1.5), "F5", .28, 8, -.3, 6000)
    return {"ticking": out, "vibes": far}


# (from, to, notes, how much, how slowly it comes, how it goes)
AIR = [(FALLING, LANDED, ["D4", "A4", "D5"], .55, 3, .1), (title(0) - .65, title(2), ["D4", "A4"], .3, 2.5, 2), (title(2), title(4), ["C4", "F4", "A4"], .42, 2, 1.6),
       (title(4), title(6), ["D4", "F4", "A4"], .6, 1.4, 1.4), (title(6), title(7.4), ["D4", "G4", "Bb4"], .74, .8, 2), (THRONE, ANSWERS, ["Eb4", "A4"], .4, 2.5, .6),
       (ANSWERS, ORDERED, ["D4", "Ab4", "Db5"], .56, .3, .1)]
# People, but nobody in particular: (from, to, notes, vowel, how much, attack, release).
CROWD = [(FALLING + 3, LANDED, ["D3", "G3", "Bb3"], "ah", .7, 4, .1), (title(4), title(6), ["D3", "G3", "Bb3"], "ah", .6, 1.4, 1.4),
         (title(6), title(7.5), ["Eb3", "G3", "Bb3"], "ah", .8, .6, 1.8), (THRONE + .5, ANSWERS, ["D3", "Eb3"], "uh", .6, 3, .4),
         (ANSWERS, ORDERED + .2, ["Db3", "D3", "Ab3"], "oh", .85, .25, .1)]
# The man (voice.py): VOLUME TWO, everyone, and CHAPTER ONE.
CALLS = [(title(1, 1.2) + .18, [("C5", .32), ("D5", 2.4), ("C5", 1.5)], .3, "far"),
         (title(4, 1) + .13, [("Bb4", .32), ("C5", 2.15), ("Bb4", .65), ("A4", 1.6)], .7, "near"),
         (title(6) + .18, [("C5", .32), ("D5", 2.5), ("C5", .55), ("Bb4", .4), ("A4", 2.0)], .98, "near")]
# As they strike: up on it, and he leaves the piano the note its tune begins on.
STRIKE = (LANDED - .32, [("C5", .32), ("D5", .9), ("C5", .45), ("A4", 1.1)], .8, "near")


def harmony():
    home = ["D3", "A3", "F3"]
    return sorted([(q[0], [q[1]] + q[2] + q[3]) for held in HELD for q in held[0]] + [(LANDED, home), (title(0), home)], key=lambda q: q[0])


def melody():
    return [(title(bar, b), P.midi(note) + sky.KEY, length * BAR / 4) for bar, b, note, length, _ in sky.TUNE]


def air():
    out = blank()
    for i, (a, b, notes, level, up, down) in enumerate(AIR):
        early = .4 if up > 1 else 0
        P.cloud(out, a - early, b - a + early, notes, "violins", level, up, down, .6, 2300, seed=70 + i)
        P.cloud(out, a - early, b - a + early, [P.midi(n) - 12 for n in notes[:2]], "cellos", level, up, down, .6, 1200, seed=110 + i)
    return {"air": out}


def crowd():
    out = blank()
    for i, (a, b, notes, vowel, level, up, down) in enumerate(CROWD):
        P.cloud(out, a, b - a, notes, "choir:" + vowel, level, up, down, .35, 2800, seed=148 + i, side=.75)
    return {"voices": out}


def singer():
    import voice
    parts = voice.sing(CALLS, FRAMES, harmony=harmony(), seed=176)
    return {name: parts[name] for name in ("voice", "voice_low", "voice_far", "answer")}


def drums():
    import kit
    out, metal = blank(), blank()
    bass, frame, gong = kit.hits("bass_drum"), kit.hits("frame_drum"), kit.hits("gong")
    rng = np.random.default_rng(37)

    def hit(what, t, v, tone, pan=0.0, gain=1.0):
        x = P.lowpass(P.seated(what.render(v), .15), tone, 2) * P.db(-22 * (1 - v)) * gain
        P.put(out, max(0, t + (human(rng, .004) if v < .8 else 0)), x, pan)

    for t, v in [(title(1), .55), (title(4), .85), (title(6), .98), (title(7), .8), (ANSWERS, .98), (SAYS, .7)]:
        hit(bass, t, v, 420 if v > .9 else 260)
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
    hit(gong, ANSWERS, .85, 1800, 0, .6)
    swell = os.path.join(kit.VCSL, "Idiophones", "Struck Idiophones", "Suspended Cymbal 1", "susCymb1_cresc_4s.wav")
    x, rate = kit.orchestra.read(swell)
    x = P.lowpass(P.seated(P.pitched(x, rate / RATE), .3), 5000, 1)
    x = x * P.db(P.REF - P.loudness(x))
    top = int(np.argmax(np.convolve(np.abs(x).max(axis=1), np.ones(2000) / 2000, "same"))) / RATE
    for t, gain in ((LANDED, -4), (title(4), -10), (title(6), -5)):
        P.put(metal, t - top, x, .15, P.db(gain))
    return {"drums": out, "cymbal": metal}


def strike():
    """They hit the ground: home, from the chord the whole fall leaned on, and nobody lets go of it until the title has begun."""
    import kit
    import voice
    parts = voice.sing([STRIKE], FRAMES, harmony=harmony(), seed=190)
    out = {name: blank() for name in ("bed", "basses", "sub", "violins", "horns", "piano_hands", "voices", "drums")}
    out.update({name: parts[name] for name in ("voice", "voice_low", "answer")})
    long = title(1) - LANDED + .2
    dies = [(0, 1), (.5, .86), (1.2, .54), (2.35, .28), (4, .16), (long, .08)]      # (small by the time the piano has the tune)
    P.Strings("basses", .15, .1, 61).play(out["basses"], LANDED - .02, "D1", long, dies, attack=.05, release=1.4)
    for note in ("D2", "A2"):
        P.Strings("cellos", .3, .28, 62).play(out["bed"], LANDED - .02, note, long, dies, attack=.03, release=1.4)
    for note in ("F3", "A3", "D4"):
        P.Strings("violas", .35, -.12, 63).play(out["bed"], LANDED - .02, note, long, dies, attack=.05, release=1.4)
    for note, v in (("A5", 1), ("D5", .9)):
        P.Strings("violins", .4, -.25, 64).play(out["violins"], LANDED - .02, note, 2.6, [(0, v), (.6, .7 * v), (1.4, .45 * v), (2.6, .2 * v)], attack=.05, release=1.8)
    for note in ("D3", "A3", "D4"):
        P.Strings("horns", .25, -.15, 65).play(out["horns"], LANDED - .03, note, 1.7, [(0, 1), (.8, .6), (1.7, .26)], attack=.05, release=1.6)
    p = P.Piano()
    for note, v in (("D1", 1), ("D2", .94), ("A2", .7)):
        p.play(out["piano_hands"], LANDED, note, 6, v)
    P.cloud(out["voices"], LANDED - .05, 1.3, ["D3", "F3", "A3"], "choir:ah", .8, .1, 3.0, .35, 2800, seed=163, side=.75)
    for name, tone, v, gain in (("bass_drum", 420, 1, 1.25), ("gong", 1500, .85, .7)):
        P.put(out["drums"], LANDED, P.lowpass(P.seated(kit.hits(name).render(v), .15), tone, 2) * P.db(-22 * (1 - v)) * gain)
    t = np.arange(int(3.5 * RATE)) / RATE                                      # the sine under it
    x = np.sin(2 * np.pi * P.hz(26) * t) * np.clip(t / .02, 0, 1) * np.exp(-t / 1.1) * np.clip((3.5 - t) / .3, 0, 1) * .1
    P.put(out["sub"], LANDED, np.stack([x, x], axis=1).astype(np.float32))
    return out


PLAYED = {"strike": strike, "piano": piano, "singer": singer, "beds": beds, "violins": violins, "cellos": cello_song, "horns": horns, "ticking": ticking, "air": air, "crowd": crowd,
          "drums": drums}
# bus: (not used here, low cut, high shelf corner and dB, hall, far, width); how loud each is stands in FIXED.
DESK = {
    "piano_lead": (0, 80, (4000, .5), .36, .20, 1.0), "piano_hands": (0, 30, (2500, -2), .30, .10, 1.2), "bed": (0, 55, (2800, -1), .40, .12, 1.15),
    "basses": (0, 28, (900, -5), .14, .0, .9), "cello_song": (0, 60, (3000, -1), .42, .12, 1.0), "motor": (0, 70, (3000, 1), .24, .05, 1.1),
    "voice": (0, 130, None, .62, .36, 1.0), "voice_far": (0, 150, None, .70, .9, 1.0), "answer": (0, 150, None, .5, .3, 1.0), "violins": (0, 150, (3200, -1.5), .48, .22, 1.1),
    "horns": (0, 80, (2200, -1), .55, .22, 1.1), "ticking": (0, 150, (3500, 0), .30, .18, 1.2), "vibes": (0, 250, (4000, 0), .35, .8, 1.2),
    "air": (0, 140, (2500, 0), .25, .30, 1.2), "voices": (0, 130, (3000, 0), .40, .45, 1.25), "sub": (0, 24, None, 0, 0, 0),
    "drums": (0, 26, (1800, -1), .30, .16, .9), "cymbal": (0, 300, (6000, 0), .35, .15, 1.0),
}
GIVE_WAY = {"violins": 4, "cello_song": 3, "voices": 4, "horns": 3, "piano_lead": 2, "bed": 1.5, "piano_hands": 1}
# What each was turned up by when the user heard it (dB); "calling" is how loud the voice was where everyone else had stepped right back.
# (The voice's three and "calling" are worked out again whenever he sings something new, so that he stands where he stood.)
FIXED = {"calling": .0778458, "piano_lead": 4.39, "piano_hands": 3.05, "bed": -4.88, "basses": .66, "cello_song": .41, "motor": 2.26, "voice": -1.69, "voice_far": 3.09, "answer": 11.47,
         "violins": 1.03, "horns": -1.75, "ticking": -4.19, "vibes": 3.12, "air": -4.32, "voices": -3.82, "sub": 2.85, "drums": 3.51, "cymbal": -4.43, "master": -.81, "after": .409}
SCORE = desk.Score("the_landing", LENGTH, PLAYED, DESK, SILENT, GIVE_WAY, FIXED)

if __name__ == "__main__":
    SCORE.main()
