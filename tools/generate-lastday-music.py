"""Builds two of the Last Day's sounds: original synthesis, no samples.

    py -3 tools/generate-lastday-music.py

Writes src/main/resources/assets/heroesevolved/sounds/story/lastday_*.ogg (mono, 44.1 kHz).

The two synthesized music stems this once also made (lastday_evening, lastday_run) were deleted on 2026-12-03 at the
user's request: the Last Day's music is now the user's own recorded tracks (story_after_blast, story_peter).

- lastday_shatter  every window on the avenue bursting at once: a pressure boom, then a cascade of glass, thinning out.
- lastday_ringing  the ringing in your ears after it: a high tone that fades over eight seconds, a heartbeat under it.
"""
from pathlib import Path
import importlib.util
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "build" / "audio-tools"))
import numpy as np  # noqa: E402
from scipy.signal import butter, lfilter, sosfilt  # noqa: E402

_spec = importlib.util.spec_from_file_location("story_cues", Path(__file__).with_name("generate-story-cues.py"))
cues = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(cues)
hz, time, env, lowpass, bandpass, voice, pad, mallet, thump, finish = (cues.hz, cues.time, cues.env, cues.lowpass, cues.bandpass,
                                                                      cues.voice, cues.pad, cues.mallet, cues.thump, cues.finish)
RATE = cues.RATE
RNG = np.random.default_rng(614)

BPM = 75
BEAT = 60 / BPM
BAR = 4 * BEAT
BARS = 24
LOOP = BARS * BAR          # 76.8 s
TAIL = 6.0

# Our progression, a chord a bar: the street at evening (A), something wrong (B), and the build back round to A.
CHORDS = [
    ("A", ["A2", "E3", "C4"]), ("A", ["A2", "E3", "C4"]), ("F", ["F2", "C3", "A3"]), ("G", ["G2", "D3", "B3"]),
    ("A", ["A2", "E3", "C4"]), ("A", ["A2", "C3", "E3"]), ("D", ["D3", "F3", "A3"]), ("E", ["E2", "B2", "G#3"]),
    ("F", ["F2", "A2", "C3"]), ("G", ["G2", "B2", "D3"]), ("A", ["A2", "E3", "C4"]), ("G", ["G2", "C3", "E3"]),
    ("F", ["F2", "A2", "C3"]), ("G", ["G2", "B2", "D3"]), ("E", ["E2", "B2", "G#3"]), ("E", ["E2", "B2", "D3"]),
    ("A", ["A2", "E3", "C4"]), ("F", ["F2", "C3", "A3"]), ("C", ["C3", "E3", "G3"]), ("G", ["G2", "D3", "B3"]),
    ("D", ["D3", "F3", "A3"]), ("F", ["F2", "A2", "C3"]), ("E", ["E2", "B2", "G#3"]), ("E", ["E2", "G#2", "D3"]),
]
ROOT = {"A": "A1", "F": "F1", "G": "G1", "D": "D2", "E": "E1", "C": "C2"}


def fast_reverb(x, wet=0.28, size=1.0):
    """The same Schroeder room as the story cues' (four combs into two allpasses), filtered instead of looped."""
    out = np.zeros_like(x)
    for delay_ms, feedback in ((29.7, 0.80), (37.1, 0.78), (41.1, 0.76), (43.7, 0.74)):
        d = int(RATE * delay_ms * size / 1000)
        a = np.zeros(d + 1); a[0] = 1; a[d] = -feedback
        out += lfilter([1.0], a, x) / 4
    for delay_ms, g in ((5.0, 0.7), (1.7, 0.7)):
        d = int(RATE * delay_ms / 1000)
        b = np.zeros(d + 1); b[0] = -g; b[d] = 1
        a = np.zeros(d + 1); a[0] = 1; a[d] = -g
        out = lfilter(b, a, out)
    return (1 - wet) * x + wet * lowpass(out, 5000)


def wrap(x):
    """Folds what rings on past the loop back onto its start, so it joins itself without a seam."""
    n = int(LOOP * RATE)
    head = x[:n].copy()
    head[:len(x) - n] += x[n:]
    return head


def add(out, start, sig):
    """Adds `sig` into `out` from `start` seconds."""
    i = int(start * RATE)
    if i >= len(out):
        return
    j = min(len(out), i + len(sig))
    out[i:j] += sig[:j - i]


def note_env(length, attack=0.01, release=0.08):
    n = int(length * RATE)
    t = np.arange(n) / RATE
    e = np.minimum(1, t / max(attack, 1e-4)) * np.clip((length - t) / max(release, 1e-4), 0, 1)
    return t, e


# ----------------------------------------------------------------------
# The evening's bed
# ----------------------------------------------------------------------

def tink(f, length=0.08, level=1.0):
    """One shard: a few inharmonic partials, struck, gone in a moment."""
    n = int(length * RATE)
    tt = np.arange(n) / RATE
    x = np.zeros(n)
    for ratio, amp, k in ((1.0, 1.0, 1.0), (1.47, 0.6, 1.3), (2.09, 0.4, 1.7), (2.83, 0.25, 2.2)):
        x += amp * np.sin(2 * np.pi * f * ratio * tt + RNG.uniform(0, 6.28)) * np.exp(-tt * 55 * k)
    return level * x * np.minimum(1, tt * 4000)


def shatter():
    t = time(3.2)
    out = np.zeros_like(t)
    # The pressure wave: a deep boom you feel, with a knock and a roar of air.
    out += 1.2 * thump(t, 0.0, f=44, knock=420, level=1.0)
    out += 0.35 * lowpass(RNG.normal(0, 1, len(t)), 600) * env(t, 0.01, 0.03, 1.2, curve=2.5)
    # The crash: bright noise as a hundred panes give at once, falling away.
    crash = sosfilt(butter(2, 2200, btype="high", fs=RATE, output="sos"), RNG.normal(0, 1, len(t)))
    out += 0.45 * crash * env(t, 0.005, 0.06, 1.1, curve=2.2)
    # The shards: dense at first, then thinning as the last pieces hit the street.
    for i in range(520):
        when = 0.04 + RNG.exponential(0.45)
        if when > 3.0:
            continue
        f = RNG.uniform(2300, 8200)
        level = 0.22 * np.exp(-when / 1.4) * RNG.uniform(0.4, 1.0)
        add(out, when, tink(f, RNG.uniform(0.04, 0.12), level))
    finish("lastday_shatter", fast_reverb(out, 0.22, 1.4), -16.0)


def ringing():
    t = time(9.0)
    # The tone: high and thin, a second faint one beating against it, fading slowly once the first seconds pass.
    fade = np.where(t < 1.6, 1.0, np.exp(-(t - 1.6) / 2.4))
    fade *= np.minimum(1, t / 0.03)
    tone = np.sin(2 * np.pi * 4100 * t) + 0.35 * np.sin(2 * np.pi * 4127 * t + 0.7) + 0.08 * np.sin(2 * np.pi * 8200 * t)
    x = 0.42 * tone * fade
    # Under it, muffled: a heartbeat, and the low rumble of a city you can't quite hear.
    for k, beat in enumerate(np.arange(0.4, 8.6, 0.82)):
        lvl = 0.5 * (0.6 + 0.4 * np.exp(-beat / 4))
        x += lvl * thump(t, beat, f=48, knock=180, level=1.0) + 0.6 * lvl * thump(t, beat + 0.19, f=55, knock=200, level=0.8)
    x += 0.10 * lowpass(RNG.normal(0, 1, len(t)), 180) * np.clip(t / 0.5, 0, 1) * np.clip((9 - t) / 2, 0, 1)
    finish("lastday_ringing", x, -24.0)


if __name__ == "__main__":
    shatter()
    ringing()
