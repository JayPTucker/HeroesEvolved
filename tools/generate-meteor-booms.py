"""Build meteor/boom_near.ogg and meteor/boom_far.ogg: a meteor striking, heard close by and from far away.

The client plays one of them when a meteor's boom reaches the listener (client/MeteorBooms): the near one inside
MeteorGeometry.NEAR (GREAT_NEAR for a great meteor), the far one past it, each at pitch 1 (audio.md: a far version gets
its own file, never a pitched-down copy). Both are mono, because the client places them in the boom's direction.

Layers, at 44.1 kHz:
- real bass drums, fortissimo (VSCO 2 CE "BDrumNewhit" and VSCO 1 percussion "bdrum_fff", CC0): the blow;
- the lowest timpani, struck (VSCO 2 CE, CC0): the ground answering;
- a low timpani roll (VSCO 2 CE, CC0) swelling under the tail: the ground still moving, the sky still rolling;
- far off, the blow again, softer and duller, as it comes back off the hills;
- a synthesized sub rumble and, close by, a gritty debris trickle, as texture only, never standing in for an instrument;
- near: low-passed near 6 kHz, the beater's bite kept; far: low-passed near 500 Hz, as air eats the highs over
  hundreds of blocks, with a mid knock kept so laptop speakers still hear the blow.

Nothing comes from the user's reference library. The samples are read from build/vsco2 (tools/music/kit.py downloads
it); the Vorbis files are written by soundfile from build/audio-tools (audio.md, "Making OGGs here").

Run: py -3 tools/generate-meteor-booms.py
"""
from pathlib import Path
import sys
import wave

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "build" / "audio-tools"))

import numpy as np  # noqa: E402
import soundfile as sf  # noqa: E402

VSCO = ROOT / "build" / "vsco2"
OUT = ROOT / "src/main/resources/assets/heroesevolved/sounds/meteor"
RATE = 44100


def read(path):
    with wave.open(str(path)) as w:
        channels, width, rate, frames = w.getnchannels(), w.getsampwidth(), w.getframerate(), w.getnframes()
        raw = w.readframes(frames)
    if rate != RATE:
        raise ValueError(f"{path} is {rate} Hz")
    if width == 3:
        bytes3 = np.frombuffer(raw, dtype=np.uint8).reshape(-1, 3)
        ints = (bytes3[:, 0].astype(np.int32) | bytes3[:, 1].astype(np.int32) << 8 | bytes3[:, 2].astype(np.int32) << 16)
        ints = np.where(ints & 0x800000, ints - 0x1000000, ints)
        data = ints / float(1 << 23)
    elif width == 2:
        data = np.frombuffer(raw, dtype=np.int16) / 32768.0
    else:
        raise ValueError(f"{path}: {width}-byte samples")
    mono = data.reshape(-1, channels).mean(axis=1)
    return mono / np.max(np.abs(mono))


def place(track, sound, at, gain):
    start = int(at * RATE)
    end = min(len(track), start + len(sound))
    if end > start:
        track[start:end] += sound[:end - start] * gain


def lowpass(signal, cutoff, order=4):
    """A smooth spectral low-pass (no ringing)."""
    freqs = np.fft.rfftfreq(len(signal), 1 / RATE)
    shape = 1 / np.sqrt(1 + (freqs / cutoff) ** (2 * order))
    return np.fft.irfft(np.fft.rfft(signal) * shape, n=len(signal))


def highpass(signal, cutoff, order=2):
    return signal - lowpass(signal, cutoff, order)


def band(rng, n, low, high, slope=0.0):
    spectrum = np.fft.rfft(rng.normal(size=n))
    freqs = np.fft.rfftfreq(n, 1 / RATE)
    spectrum *= ((freqs >= low) & (freqs <= high)) / np.maximum(freqs, 1) ** slope
    noise = np.fft.irfft(spectrum, n=n)
    return noise / np.sqrt(np.mean(noise ** 2))


def finish(track, cutoff, knock_gain, fade_seconds):
    track = lowpass(track, cutoff)
    # A gentle shelf so the blow is still felt on small speakers (around 120 to 300 Hz).
    knock = lowpass(track, 300, 2) - lowpass(track, 110, 2)
    track = track + knock * knock_gain
    # Nothing below 25 Hz: speakers can't play it and it eats headroom.
    track = highpass(track, 25)
    fade = int(RATE * fade_seconds)
    track[-fade:] *= np.linspace(1, 0, fade) ** 2
    # Soft limit, then leave codec headroom: Vorbis reconstruction overshoots the input peaks.
    track = np.tanh(track * 1.2)
    return track * (0.78 / np.max(np.abs(track)))


def samples():
    return {
        "blow": read(VSCO / "Percussion/BDrumNewhit_v7_rr1_Sum.wav"),
        "blow2": read(VSCO / "VSCO 1 Percussion/drums/bass/bdrum_fff_1.wav"),
        "low": read(VSCO / "Percussion/Timpani/Timpani1_Hit_v3_rr1_Sum.wav"),
        "low2": read(VSCO / "Percussion/Timpani/Timpani2_Hit_v4_rr1_Sum.wav"),
        "roll": read(VSCO / "Percussion/Timpani/Rolls/Timpani1_Roll_v5_rr1_Sum.wav"),
    }


def roll_shape(roll, length, rise, hold, decay):
    roll = roll[: int(length * RATE)].copy()
    rt = np.arange(len(roll)) / RATE
    return roll * (np.minimum(1, rt / rise) ** 2 * np.exp(-np.maximum(0, rt - hold) / decay))


def near(s, rng):
    """Close by: the blow with its bite, the ground answering, debris coming down."""
    length = 5.5
    n = int(length * RATE)
    t = np.arange(n) / RATE
    track = np.zeros(n)
    place(track, s["blow"], 0.0, 1.0)
    place(track, s["blow2"], 0.004, 0.8)
    place(track, s["low"], 0.010, 0.6)
    place(track, s["low2"], 0.030, 0.35)
    # The beater's bite, brought forward: up close a strike is a crack as much as a thud.
    place(track, highpass(s["blow"], 700, 2), 0.0, 1.6)
    place(track, highpass(s["blow2"], 900, 2), 0.004, 1.1)
    place(track, roll_shape(s["roll"], 4.5, 0.5, 0.8, 1.2), 0.25, 0.4)
    rumble = band(rng, n, 22, 120, 0.4)
    track += rumble * (1 - np.exp(-t / 0.03)) * np.exp(-t / 1.8) * 0.25
    grit = band(rng, n, 900, 6000)
    grains = (rng.random(n) < 0.0022).astype(float)
    grains = np.convolve(grains, np.exp(-np.arange(500) / 70.0), mode="same")
    envelope = np.clip((t - 0.3) / 0.5, 0, 1) * np.exp(-np.maximum(0, t - 0.9) / 1.2)
    track += grit * grains * envelope * 0.14
    return finish(track, 6000, 0.35, 0.8)


def far(s, rng):
    """Far off: a dull blow, felt more than heard, rolling on across the sky and back off the hills."""
    length = 7.0
    n = int(length * RATE)
    t = np.arange(n) / RATE
    track = np.zeros(n)
    blow = np.zeros(max(len(s["blow"]), len(s["blow2"])))
    place(blow, s["blow"], 0, 1.0)
    place(blow, s["blow2"], 0, 0.8)
    place(track, blow, 0.0, 1.0)
    place(track, s["low"], 0.02, 0.7)
    # The boom coming back off the hills: softer, duller, later.
    for at, gain, cutoff in ((0.55, 0.38, 380), (1.35, 0.2, 260), (2.4, 0.1, 200)):
        place(track, lowpass(np.concatenate([blow, np.zeros(RATE)]), cutoff), at, gain)
    place(track, roll_shape(s["roll"], 6.0, 0.9, 1.4, 1.8), 0.2, 0.55)
    rumble = band(rng, n, 22, 100, 0.5)
    track += rumble * (1 - np.exp(-t / 0.15)) * np.exp(-t / 2.6) * 0.22
    return finish(track, 520, 0.5, 1.2)


def measure(name, track):
    above = highpass(track, 150, 4)
    first = slice(0, RATE)
    rms = np.sqrt(np.mean(track[first] ** 2))
    rms_above = np.sqrt(np.mean(above[first] ** 2))
    spectrum = np.abs(np.fft.rfft(track))
    freqs = np.fft.rfftfreq(len(track), 1 / RATE)
    centroid = float(np.sum(freqs * spectrum) / np.sum(spectrum))
    tail = np.sqrt(np.mean(track[-RATE:] ** 2))
    print(f"{name}: {len(track) / RATE:.1f} s mono, peak {np.max(np.abs(track)):.2f}, first-second RMS "
          f"{20 * np.log10(rms):.1f} dBFS ({20 * np.log10(rms_above):.1f} above 150 Hz), centroid {centroid:.0f} Hz, "
          f"last-second RMS {20 * np.log10(max(tail, 1e-9)):.1f} dBFS")


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    s = samples()
    for name, make, seed in (("boom_near", near, 61), ("boom_far", far, 1400)):
        track = make(s, np.random.default_rng(seed))
        sf.write(str(OUT / f"{name}.ogg"), track.astype(np.float32), RATE, format="OGG", subtype="VORBIS")
        measure(name, track)


if __name__ == "__main__":
    main()
