"""The Waking (story_wake_music): the bunker's music when the pods open 103 years on, and the first statement of the
mod's main theme. A seamless loop of 32 bars at 72 bpm in D minor (128 beats, 106.7 s) that BunkerMusic fades in once
the alarm is over and plays until the player leaves the bunker.

    py -3 -I tools/music/the_waking.py          # writes sounds/story/story_wake_music.ogg and build/music-preview/
    py -3 -I tools/music/the_waking.py --report # each part's share of each section, then renders

Played on recorded instruments (tools/music/kit.py: the VCSL Steinway B, Dan Tranh zither, darbuka and frame drum, and
VSCO 2 CE strings, horns, low brass and percussion, all CC0) and real voices (kit.Choir: a crowd holding vowels near F3,
recorded at GameSoundCon 2024 by ShangusBurger, CC0 on Freesound), with a quiet electronic layer under them (studio.py:
a drone, a pad, a filtered pulse, a riser) as the sound brief in docs/agents/audio.md asks. Nothing here is synthesized
to imitate an instrument or a voice.

THE MAIN THEME is built on one cell, D-A-Bb: a rising fifth and a half step up that sighs back down (Bb-A). Each time it
returns it climbs higher, the fifth, then the seventh, then the octave (D-A-Bb, D-A-C-Bb, D-A-D), the way the people in
this story grow into what they are. The cell is everywhere: the theme, the zither's echoes, the solo violin in the
hush, the horns at the height, and in sixteenths as the low strings' ostinato (root, fifth, the step above, fifth).
Reuse it in later tracks so the score is one body of work.

Provenance: designed to the user's references of November 28, 2026 (measured with tools/music/measure.py, or the same
measures taken in the browser for the videos; nothing from any of them is copied, sampled or encoded here):
  - Gemini: Heroes Reborn, "Exploring-1": D minor, a bar about every 3.8 s, a held low chord per bar, almost all of its
    energy under 250 Hz (centroid 104 Hz), a hush at 33 to 48 s and one swell near 60 s, -23.8 LUFS.
  - Gemini: Heroes Reborn, Music_06 layer 183300580: A minor, 75 bpm, sixteenths, 21% percussion, centroid 445 Hz.
  - Gemini: Heroes Reborn, Score 01 Stingers 01 to 03: 6.4 s choral swells about -16 LUFS (louder than the music
    around them), 67 to 74% of their energy at 250 Hz to 1 kHz, wide: a choir and a hit rising together (01), a dark low
    swell that blooms in its middle (02), a wide chord that strikes and rings away (03).
  - Heroes (the series' score), "Fire and Regeneration": one long crescendo from about -25 to -11 LUFS over two
    minutes; 59% of its energy at 250 Hz to 1 kHz, wide (side/mid 0.40), few attacks, modal.
  - Heroes, "HRG is the Pilot / Hold on to Peter" from 5:17: C# minor over a pedal, i-VI-IV, a quiet opening, a huge
    sustained climax and a long quiet tail; 72% of its energy at 60 to 250 Hz, side/mid 0.41.
  - Heroes, "Peter Jumps" (the show's opening): a crescendo into a big sustained finish.
  - Heroes, "Nathan Says Goodbye to Peter": intimate, very wide (0.94), almost no attacks, one swell near the end.
The user's verdict on the first version (November 28): the stingers weren't noticeable, it wasn't Heroes enough, and
the melody was forgettable. So the stingers are now events 4 to 6 dB over the music around them, the theme is one
climbing cell, and the score has the series' colours: a pedal under i-VI-iv, a driving ostinato, hand drums, plucked
echoes and voices.

The form (bars counted from 0):
   0-3   the pods open: a drone on D, a hum ringing on from the loop's end, the cell plucked far off on the zither.
   4-11  the theme on the piano over the low strings (Dm Bb Gm F Dm Bb Gm A).
  12     STINGER (dark): low brass and a low "uh" bloom out of a sub boom and a gong, Stinger 02's shape.
  12-19  the hush: Bb, G minor, E-flat, A under the choir's "ooh"; the solo violin sings the cell high and slow, the
         zither echoes it; the ostinato wakes (14), the hand drums (16), the pulse, and it all builds into
  18-19  STINGER (rise): the choir's "ahh" and the strings' tremolo swell with the drum rolls into
  20-27  the revelation: the theme on the strings in three octaves, horns joining it at its height, the choir under it,
         the ostinato driving in sixteenths, hand drums and low drums, a restrained impact at bars 20 and 24.
  28     STINGER (strike): a wide D minor chord on everything, ringing away (Stinger 03's shape), into
  28-31  the fall: the cell once more on the piano, the drone and a hum that rings across the join into the opening.
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import kit  # noqa: E402  (first: it puts build/audio-tools on the path)
import numpy as np  # noqa: E402

import studio  # noqa: E402
from kit import midi  # noqa: E402

ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "heroesevolved", "sounds", "story")
PREVIEW = os.path.join(ROOT, "build", "music-preview")
RATE = studio.RATE

BPM, BARS = 72, 32
THEME_CHORDS = ["Dm", "Bb", "Gm", "F", "Dm", "Bb", "Gm", "A"]
CHART = (["Dm"] * 4 + THEME_CHORDS + ["Bb", "Bb", "Gm", "Gm", "Eb", "Eb", "Asus", "A"] + THEME_CHORDS
         + ["Dm", "Bb", "Dm", "Dm"])
BASS = {"Dm": "D", "Bb": "Bb", "G": "G", "Gm": "G", "F": "F", "Eb": "Eb", "Asus": "A", "A": "A"}
OCTAVE = {"D": 3, "Eb": 3, "F": 2, "G": 2, "A": 2, "Bb": 2}          # the cellos' root; the basses an octave under
# Piano left hand: four notes of each chord, low to high.
ROLL = {"Dm": ["D3", "A3", "D4", "F4"], "Bb": ["Bb2", "F3", "Bb3", "D4"], "Gm": ["G2", "D3", "G3", "Bb3"],
        "F": ["F2", "C3", "F3", "A3"], "Eb": ["Eb3", "Bb3", "Eb4", "G4"], "Asus": ["A2", "E3", "A3", "D4"],
        "A": ["A2", "E3", "A3", "C#4"]}
INNER = {"Dm": ["F3", "A3"], "Bb": ["F3", "D4"], "Gm": ["Bb3", "D4"], "F": ["A3", "C4"], "Eb": ["G3", "Bb3"],
         "Asus": ["D4", "E4"], "A": ["C#4", "E4"]}
HORNS = {"Dm": ["A3", "D4", "F4"], "Bb": ["F3", "Bb3", "D4"], "Gm": ["G3", "Bb3", "D4"], "F": ["F3", "A3", "C4"],
         "A": ["E3", "A3", "C#4"]}
PAD = {"Dm": ["D3", "A3", "F4", "E5"], "Bb": ["Bb2", "F3", "D4", "C5"], "Gm": ["G2", "D3", "Bb3", "A4"],
       "F": ["F2", "C3", "A3", "G4"], "Eb": ["Eb3", "Bb3", "G4", "F5"], "Asus": ["A2", "E3", "D4", "B4"],
       "A": ["A2", "E3", "C#4", "B4"]}
VOICES = {"Dm": ["D3", "F3", "A3"], "Bb": ["D3", "F3", "A#3"], "Gm": ["D3", "G3", "A#3"], "F": ["C3", "F3", "A3"],
          "Eb": ["D#3", "G3", "A#3"], "Asus": ["D3", "E3", "A3"], "A": ["C#3", "E3", "A3"]}
# The cell in each chord: root, fifth, the step above the fifth, fifth (D-A-Bb-A on D minor).
CELL = {"Dm": ["D", "A", "Bb", "A"], "Bb": ["Bb", "F", "G", "F"], "Gm": ["G", "D", "Eb", "D"], "F": ["F", "C", "D", "C"],
        "Eb": ["Eb", "Bb", "C", "Bb"], "Asus": ["A", "E", "F", "E"], "A": ["A", "E", "F", "E"]}

# The main theme: (bar within the phrase, beat, note, beats). Written for the piano's octave; the strings take it in
# three octaves at the revelation.
THEME = [(0, 0, "D5", 1.5), (0, 1.5, "A5", .5), (0, 2, "Bb5", 2),
         (1, 0, "A5", 4),
         (2, 0, "D5", 1.5), (2, 1.5, "A5", .5), (2, 2, "C6", 1), (2, 3, "Bb5", 1),
         (3, 0, "A5", 4),
         (4, 0, "D5", 1.5), (4, 1.5, "A5", .5), (4, 2, "D6", 2),
         (5, 0, "C6", 1), (5, 1, "Bb5", 1), (5, 2, "A5", 1), (5, 3, "G5", 1),
         (6, 0, "A5", 3), (6, 3, "Bb5", 1),
         (7, 0, "A5", 4)]
# The hush's high line: the cell slowed down, climbing, then falling to the C# that resolves into the theme's D.
HUSH = [(12, 0, "D6", 2), (12, 2, "A5", 2), (13, 0, "Bb5", 4), (14, 0, "D6", 2), (14, 2, "A5", 1), (14, 3, "C6", 1),
        (15, 0, "Bb5", 4), (16, 0, "G5", 2), (16, 2, "D6", 2), (17, 0, "C6", 2), (17, 2, "Bb5", 2), (18, 0, "A5", 2),
        (18, 2, "E5", 2), (19, 0, "C#5", 4)]


def note_in(name, octave):
    return midi("%s%d" % (name, octave))


def circular(x, loop_frames, fade_frames):
    """Wraps a continuous layer rendered past the loop into exactly one loop: the overrun crossfades onto the start."""
    y = x[:loop_frames].copy()
    over = x[loop_frames:loop_frames + fade_frames]
    k = len(over)
    w = np.sin(np.linspace(0, np.pi / 2, k))[:, None] ** 2
    y[:k] = y[:k] * w + over * (1 - w)
    return y


def swell(x, peak_at, rise=1.6, fall=1.0):
    """Shapes a sound into a swell: rising to `peak_at` seconds (a curve with power `rise`), then dying away."""
    t = np.arange(len(x)) / RATE
    env = np.where(t < peak_at, (t / peak_at) ** rise, np.exp(-(t - peak_at) * fall))
    return x * env[:, None]


def main():
    song = studio.Song(BPM, BARS, tail=10.0, seed=614)
    rng = song.rng
    beat, bar = song.beat, song.bar
    loop_frames = int(song.length * RATE)

    piano, zither = kit.load("piano"), kit.load("dan_tranh")
    violins, violas, cellos, basses = (kit.load(n) for n in ("violins", "violas", "cellos", "basses"))
    solo, horns = kit.load("violin_solo"), kit.load("horns")
    trombones, tuba = kit.load("trombones"), kit.load("tuba")
    spic, bass_spic = kit.load("cellos_spic"), kit.load("basses_spic")
    vtrem, ctrem = kit.load("violins_trem"), kit.load("cellos_trem")
    glass = kit.load("glass")
    choir = kit.choir()

    keys = song.bus("piano", hall=.42, big=.12, lowcut=45, eq=[("high", 3000, -2.5)], width=1.15)
    melody = song.bus("piano_theme", hall=.45, big=.2, lowcut=80, eq=[("high", 3500, -2.0)],
                      echo=(beat * .75, .3, .14, 3000))
    strings = song.bus("strings", hall=.38, big=.15, lowcut=35, eq=[("low", 160, 2.5), ("high", 3000, -2.0)])
    high = song.bus("high_strings", hall=.5, big=.28, lowcut=150, highcut=6500, eq=[("high", 1200, -4.0),
                                                                                   ("high", 3000, -3.0)])
    ostinato = song.bus("ostinato", gain=-9, hall=.25, big=.08, lowcut=40, eq=[("high", 3500, -3.0)])
    brass = song.bus("horns", hall=.5, big=.2, lowcut=60, highcut=7000)
    plucks = song.bus("zither", hall=.4, big=.35, lowcut=200, highcut=8000, echo=(beat * .75, .45, .4, 3200), width=1.3)
    colours = song.bus("colours", hall=.5, big=.45, lowcut=200, highcut=6000, eq=[("high", 2500, -2.0)])
    voices = song.bus("choir", gain=-9, hall=.5, big=.4, lowcut=140, highcut=9000, eq=[("high", 3000, -2.0)], width=1.25)
    drums = song.bus("hand_drums", hall=.28, big=.08, lowcut=60, width=1.2)
    perc = song.bus("percussion", gain=3, hall=.3, big=.15, lowcut=28)
    stinger = song.bus("stingers", hall=.45, big=.45, lowcut=30, width=1.3, stops=False)
    elec = song.bus("electronic", hall=.25, big=.25, lowcut=90, highcut=9000, width=1.4)
    pulse = song.bus("pulse", hall=.18, big=.1, lowcut=160, highcut=3500, echo=(beat * .75, .4, .32, 2200))
    low = song.bus("low", lowcut=24, highcut=500, stops=False)

    def spans(first, last):
        """(bar, bars held) for each run of one chord between two bars."""
        out, i = [], first
        while i < last:
            n = 1
            while i + n < last and CHART[i + n] == CHART[i] and n < 2:
                n += 1
            out.append((i, n))
            i += n
        return out

    # --- The drone and the pad: continuous, wrapped so the loop has no seam. ---------------------------------
    fade = int(6 * RATE)
    d = studio.drone("D2", song.length + 7, rng, attack=.01, release=.01, air=.3)
    level = np.interp(np.arange(len(d)) / RATE, [0, song.at(12), song.at(20), song.at(28), song.length + 7],
                      [1.0, 1.1, .9, 1.0, 1.0])
    low.x[:loop_frames] += circular(d * level[:, None] * .24, loop_frames, fade)
    pad_layer = np.zeros((loop_frames + fade + int(4 * RATE), 2), np.float32)
    for i, n in spans(0, BARS):
        kit.add(pad_layer, song.at(i) - .3, studio.pad(PAD[CHART[i]], n * bar + .6, rng, cutoff=(420, 1500),
                                                       attack=1.2, release=1.8))
    elec.x[:len(pad_layer)] += pad_layer * .075

    # --- The zither: the cell plucked far off, echoing (the opening and the hush). ---------------------------
    def pluck_cell(b, octave=5, vel=.55, beats=(0, .5, 1, 1.5)):
        names = CELL[CHART[b]]
        base = note_in(names[0], octave)
        for k, (name, bt) in enumerate(zip(names, beats)):
            n = note_in(name, octave)
            while n < base:
                n += 12
            zither.play(plucks.x, song.human(song.at(b, bt), .01), n, 1.5, vel * (1.0 if k == 0 else .85),
                        pan=-.35 + .23 * k)

    for b in (1, 3):
        pluck_cell(b, 5, .5, beats=(0, 1, 1.5, 2))
    for b in (13, 15, 17):
        pluck_cell(b, 4, .45, beats=(2, 2.5, 3, 3.5))

    # --- The piano: its left hand under the theme, the theme, and the cell once more as it falls. ------------
    def left_hand(first, last, vel):
        for b in range(first, last):
            tones = ROLL[CHART[b]]
            for k, idx in enumerate([0, 1, 3, 1, 0, 1, 2, 1]):
                ring = beat * (2 if idx == 0 else 1.2)
                piano.play(keys.x, song.human(song.at(b, k * .5), .007), tones[idx], ring,
                           vel * (1.0 if k % 4 == 0 else .8) * rng.uniform(.93, 1.06), pan=-.15 + idx * .1)

    left_hand(4, 12, .3)
    for b, bt, n, ln in THEME:
        piano.play(melody.x, song.human(song.at(4 + b, bt), .008), n, ln * beat + .5,
                   .66 + .1 * (bt == 2) + .06 * (n in ("C6", "D6")), pan=.05)
    for b in range(12, 16):
        tones = ROLL[CHART[b]]
        for k, idx in enumerate([0, 2]):
            piano.play(keys.x, song.human(song.at(b, k * 2)), tones[idx], beat * 2 + .5, .4 - .03 * (b - 12), pan=-.1)
    left_hand(20, 28, .22)
    for b, bt, n, ln in [(29, 0, "D5", 1.5), (29, 1.5, "A5", .5), (29, 2, "Bb5", 2), (30, 0, "A5", 4)]:
        piano.play(melody.x, song.human(song.at(b, bt)), n, ln * beat + 1.2, .5, pan=.05)

    # --- Low strings: roots and inner voices, legato from chord to chord. --------------------------------------
    def low_strings(first, last, vel, with_basses=True, with_inner=True, vel_inner=None):
        for i, n in spans(first, last):
            c = CHART[i]
            start, length = song.at(i), n * bar
            o = OCTAVE[BASS[c]]
            cellos.play(strings.x, start, note_in(BASS[c], o), length + .2, vel, pan=.35, fade_in=.25)
            if with_basses:
                basses.play(strings.x, start, note_in(BASS[c], o - 1), length + .2, vel * .9, pan=.45, fade_in=.3)
            if with_inner:
                for nn in INNER[c]:
                    violas.play(strings.x, start, nn, length + .2, vel_inner or vel * .85, pan=.15, fade_in=.35)

    low_strings(4, 12, .5, with_basses=False)
    low_strings(12, 20, .3, vel_inner=.25)
    low_strings(20, 28, .55)
    low_strings(29, 31, .3, with_basses=False, with_inner=False)
    strings.automate((0, -6), (song.at(4), -2), (song.at(6), 2), (song.at(12), 2), (song.at(17), 1),
                     (song.at(20), -3), (song.at(26), -2), (song.at(28), -6), (song.at(31), -7), (song.length, -6))

    # --- The ostinato: the cell in sixteenths on the low strings, waking in the hush, driving the revelation. ---
    for b in range(14, 28):
        names = CELL[CHART[b]]
        o = OCTAVE[BASS[CHART[b]]]
        base = note_in(names[0], o)
        for k in range(16):
            n = note_in(names[k % 4], o)
            while n < base:
                n += 12
            accent = 1.0 if k % 4 == 0 else .72
            grow = .55 + .45 * min(1, (b - 14) / 6)
            spic.play(ostinato.x, song.human(song.at(b, k * .25), .004), n, beat * .22, .55 * accent * grow, pan=.3)
            if b >= 18 and k % 2 == 0:
                bass_spic.play(ostinato.x, song.human(song.at(b, k * .25), .004), n - 12, beat * .3, .6 * accent, pan=.45)
    ostinato.automate((song.at(14), -10), (song.at(18), -4), (song.at(20), 0), (song.at(27), 0), (song.at(28), -30))

    # --- High strings: the solo violin's hush, then the theme in three octaves. -------------------------------
    kit.legato(solo, high.x, [(song.at(b, bt), n, ln * beat, .4 + .06 * (b >= 17)) for b, bt, n, ln in HUSH],
               pan=-.25, overlap=.18)
    line = [(song.at(20 + b, bt), n, ln * beat, .55 + .2 * (b >= 4)) for b, bt, n, ln in THEME]
    kit.legato(violins, high.x, line, pan=-.35, overlap=.12)
    kit.legato(violas, high.x, [(t, midi(n) - 12, s, v * .85) for t, n, s, v in line], pan=.1, overlap=.12)
    kit.legato(cellos, strings.x, [(t, midi(n) - 24, s, v * .8) for t, n, s, v in line], pan=.3, overlap=.12)
    high.automate((0, 0), (song.at(12), 5), (song.at(17), 5), (song.at(20), 1), (song.at(24), 2.5), (song.at(28), 0))

    # --- Horns: holding the chords, then joining the theme at its height. ------------------------------------
    for i, n in spans(20, 24):
        for nn in HORNS[CHART[i]]:
            horns.play(brass.x, song.at(i) + .05, nn, n * bar - .1, .55, pan=-.2, fade_in=.4)
    kit.legato(horns, brass.x, [(song.at(20 + b, bt), midi(n) - 12, ln * beat, .7) for b, bt, n, ln in THEME if b >= 4],
               pan=-.2, overlap=.12)
    brass.automate((song.at(20), -4), (song.at(24), 1), (song.at(27), 0), (song.at(28), -10))

    # --- The choir. ---------------------------------------------------------------------------------------------
    for i, n in spans(12, 18):
        choir.chord(voices.x, song.at(i), VOICES[CHART[i]], n * bar + .2, "oo", .5, attack=1.6, release=1.6, rng=rng)
    for i, n in spans(20, 28):
        choir.chord(voices.x, song.at(i) - .04, VOICES[CHART[i]], n * bar + .2, "ah", .75 if i < 24 else .85,
                    attack=.35 if i in (20, 24) else .8, release=1.4, rng=rng)
        if i >= 24:
            choir.chord(voices.x, song.at(i) + .02, VOICES[CHART[i]][1:], n * bar + .2, "oh", .6, attack=.6,
                        release=1.4, rng=rng)
    choir.chord(voices.x, song.at(29), VOICES["Dm"], 4.5 * bar, "mm", .6, attack=2.5, release=3.0, rng=rng)
    voices.automate((0, -7), (song.at(2), -9), (song.at(12), -4), (song.at(17), -3), (song.at(18), -6),
                    (song.at(20), 0), (song.at(24), 0), (song.at(27), 1), (song.at(28), -6), (song.at(29), -7),
                    (song.length, -7))

    # --- Colours: glass over the opening and the hush. --------------------------------------------------------
    for b, n, ln, v in [(2, "A5", 6, .5), (13, "D6", 6, .5), (16, "A#5", 8, .5), (30, "D6", 16, .45)]:
        glass.play(colours.x, song.at(b), n, ln * beat, v, pan=.4, fade_in=1.2)
    colours.automate((0, -6), (song.at(12), -5), (song.at(20), -11), (song.at(28), -6))

    # --- Hand drums: a heartbeat in the theme, the darbuka's groove from the hush on. -------------------------
    doum, tek, ka = kit.hits("darbuka_doum"), kit.hits("darbuka_tek"), kit.hits("darbuka_ka")
    frame = kit.hits("frame_drum")
    for b in range(8, 12):
        frame.play(drums.x, song.human(song.at(b, 0)), .45, pan=-.05)
        frame.play(drums.x, song.human(song.at(b, .75)), .25, pan=-.05)
    groove = [("D", 0), ("T", .5), ("T", 1.5), ("D", 2), ("T", 3), ("K", 3.5)]
    for b in range(16, 28):
        lift = 1.0 if b >= 20 else .7 + .075 * (b - 16)
        for kind, bt in groove:
            hit = {"D": doum, "T": tek, "K": ka}[kind]
            hit.play(drums.x, song.human(song.at(b, bt), .006), (.75 if kind == "D" else .55) * lift,
                     pan={"D": 0, "T": .25, "K": -.25}[kind])
        if b >= 20:
            for bt in (.75, 1.25, 2.75, 3.25):
                ka.play(drums.x, song.human(song.at(b, bt), .006), .25, pan=-.3)
            frame.play(drums.x, song.at(b, 0), .6, pan=0)
            frame.play(drums.x, song.at(b, 2), .45, pan=0)
    drums.automate((song.at(8), -6), (song.at(16), -6), (song.at(20), 0), (song.at(27), 0), (song.at(28), -30))

    # --- The pulse: soft electronic sixteenths under the hush and the revelation. -----------------------------
    pattern = [0, 0, 1, 0, 0, 1, 0, 2, 0, 0, 1, 0, 2, 1, 0, 1]
    for b in range(15, 28):
        c = CHART[b]
        root = note_in(BASS[c], 3)
        tones = [root, root + 7, root + 12]
        cut = 900 + 2600 * min(1, (b - 15) / 5)
        for k, idx in enumerate(pattern):
            v = (1.0 if k % 4 == 0 else .7) * (.6 if b < 18 else 1.0)
            kit.add(pulse.x, song.at(b, k * .25), studio.pluck(tones[idx], rng, cutoff=cut) * v * .5,
                    pan=.3 if k % 2 else -.3)
    pulse.automate((song.at(15), -14), (song.at(18), -8), (song.at(20), -7), (song.at(27), -8), (song.at(28), -30))

    # --- The stingers: three events that stand out over the music around them. -------------------------------
    gong, crash, bdrum = kit.hits("gong"), kit.hits("crash"), kit.hits("bass_drum")
    timp, timp_roll, roll_bd = kit.hits("timpani"), kit.hits("timpani_roll"), kit.hits("bass_drum_roll")

    # 1. Dark (bar 12, Stinger 02's shape): a reversed gong into a sub boom, then low brass and a low "uh" choir that
    #    bloom about three seconds in and die away into the hush.
    t12 = song.at(12)
    kit.add(stinger.x, t12 - 2.2, studio.reverse_swell(gong.render(.8), 2.2) * .7, pan=.15)
    gong.play(stinger.x, t12 + .01, .6, pan=.2)
    kit.add(stinger.x, t12, studio.sub("Bb1", 3.0, drop=2) * .45)
    for n, inst, v in (("Bb1", tuba, .7), ("F2", trombones, .65), ("Bb2", trombones, .6), ("D3", horns, .5)):
        kit.add(stinger.x, t12 + .05, swell(inst.render(n, 6.0, v, fade_in=.3), 3.0, 1.6, .5), pan=-.1)
    for n in VOICES["Bb"]:
        kit.add(stinger.x, t12 + .1, swell(choir.render(n, 6.0, "uh", .9, attack=.2, release=1.5), 3.2, 1.4, .45),
                pan=rng.uniform(-.5, .5))

    # 2. Rise (bars 18-19 into 20, Stinger 01's shape): the choir and the strings' tremolo swell with the drum rolls.
    t18, t20 = song.at(18), song.at(20)
    rise = t20 - t18
    for n in VOICES["A"]:
        kit.add(stinger.x, t18, choir.render(n, rise, "ah", .95, attack=rise * .95, release=.25),
                pan=rng.uniform(-.6, .6))
    for n in ("A4", "C#5", "E5"):
        vtrem.play(stinger.x, t18, n, rise, .8, pan=-.35, fade_in=rise * .9, release=.15)
    for n in ("A2", "E3"):
        ctrem.play(stinger.x, t18, n, rise, .8, pan=.35, fade_in=rise * .9, release=.15)
    r = timp_roll.render(.95, seconds=rise)
    kit.add(stinger.x, t18, r * np.linspace(.05, 1, len(r))[:, None] ** 1.8)
    bd = roll_bd.render(.85, seconds=rise * .75)
    kit.add(stinger.x, t20 - rise * .75, bd * np.linspace(0, 1, len(bd))[:, None] ** 2, pan=.1)
    kit.add(stinger.x, t20 - 3.0, studio.reverse_swell(crash.render(.6), 3.0) * .6, pan=.2)
    kit.add(elec.x, t18, studio.riser(rise, rng) * .6)
    # The impacts: bar 20 (the stinger's landing) and bar 24 (the theme's height).
    for b, v in ((20, 1.0), (24, .75)):
        bdrum.play(stinger.x if b == 20 else perc.x, song.at(b), v, pan=0)
        timp.play(stinger.x if b == 20 else perc.x, song.at(b) + .01, v * .9, pan=-.1)
        kit.add(low.x, song.at(b), studio.sub("D1", 2.5, drop=3) * .3)
    gong.play(stinger.x, t20 + .02, .55, pan=.25)

    # 3. Strike (bar 28, Stinger 03's shape): a wide D minor chord on everything, ringing away.
    t28 = song.at(28)
    for n in VOICES["Dm"]:
        kit.add(stinger.x, t28, choir.render(n, 1.2, "ah", .95, attack=.04, release=4.0), pan=rng.uniform(-.7, .7))
    for n, inst, pan in (("D5", violins, -.4), ("F5", violins, -.4), ("A4", violas, .1), ("D4", violas, .1),
                         ("D3", cellos, .35), ("D2", basses, .45), ("D4", horns, -.2), ("F4", horns, -.2),
                         ("A3", horns, -.2), ("D2", trombones, -.1)):
        inst.play(stinger.x, t28, n, 1.0, .85, pan=pan, release=3.0)
    for n in ("D3", "A3", "D4", "F4", "A4", "D5"):
        piano.play(stinger.x, t28, n, 4.0, .8, pan=0)
    bdrum.play(stinger.x, t28, .95)
    timp.play(stinger.x, t28 + .01, .9, pan=-.1)
    crash.play(stinger.x, t28 + .01, .6, pan=.25)
    gong.play(stinger.x, t28 + .02, .5, pan=-.2)
    kit.add(low.x, t28, studio.sub("D1", 3.0, drop=2) * .35)

    # --- Mix and master. ----------------------------------------------------------------------------------------
    keys.automate((0, -2), (song.at(4), 0), (song.at(12), -1), (song.at(20), -4), (song.at(28), -1), (song.length, -2))
    # Each stinger 4 to 6 dB over the music around it (the first render had them 10 dB over), and the dark one and
    # the strike land out of a full stop (Music_06's), so they hit instead of arriving under the music.
    song.stop(t12 - beat * .5, t12)
    song.stop(t20 - .2, t20)          # a gasp before the rise lands: only the swell itself carries into the hit
    song.stop(t28 - beat, t28)
    stinger.automate((t12 - 3, -4), (t12 + 7, -4), (t18 - .5, -3.5), (t20 + 4, -3.5), (t28 - .5, -1.5), (song.length, -1.5))
    melody.automate((0, 0), (song.length, 0))
    plucks.automate((0, -3), (song.at(12), -2), (song.at(20), -3))
    elec.automate((0, -2), (song.at(12), 1), (song.at(20), -2), (song.at(28), -1), (song.length, -2))
    low.automate((0, -3), (song.at(20), -1), (song.at(28), -3), (song.length, -3))
    if "--bands" in sys.argv:
        song.report_bands()
    if "--report" in sys.argv:
        song.report({"open": (0, song.at(4)), "theme": (song.at(4), song.at(12)),
                     "sting1": (song.at(12), song.at(12) + 6), "hush": (song.at(13) + 3, song.at(18)),
                     "sting2": (song.at(18), song.at(20)), "reveal": (song.at(20), song.at(28)),
                     "sting3": (song.at(28), song.at(28) + 6), "fall": (song.at(29) + 3, song.length)})
    path, x = song.master("story_wake_music", OUT, lufs=-21.5, loop=True, preview_dir=PREVIEW)
    print("wrote", path, "%.1f s" % (len(x) / RATE))


if __name__ == "__main__":
    main()
