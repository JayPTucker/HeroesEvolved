"""Build intro/pod_blast.ogg: the blast the sleepers feel through a hundred feet of rock in the prologue's pods.

It replaces the city blast played there at pitch 0.62, which resampled a synthesized noise burst into mud, and was
started as a loop by mistake so it boomed three times (Trello, November 2026). This one is made for the pods and plays at
pitch 1, once.

Layers, all at 44.1 kHz stereo:
- a real gran cassa, fortissimo (VSCO 1 percussion, CC0): the blow itself, with its own room;
- the lowest timpani, struck (VSCO 2 CE, CC0): the bunker's steel answering;
- a low timpani roll (VSCO 2 CE, CC0) swelling under the tail: the ground still moving;
- a synthesized sub rumble and a gritty debris trickle as texture only, never standing in for an instrument;
- everything low-passed near 2.4 kHz, as rock passes it, with a mid knock kept so laptop speakers hear the blow.

Nothing comes from the user's reference library. Needs numpy (Blender's bundled Python has it) and ffmpeg on PATH,
which encodes the Vorbis file. The samples are read from build/vsco2 (tools/music/kit.py downloads it).

Run: "C:/Program Files/Blender Foundation/Blender 5.0/5.0/python/bin/python.exe" tools/generate-pod-blast.py
"""
from pathlib import Path
import subprocess
import tempfile
import wave

import numpy as np

ROOT = Path(__file__).resolve().parents[1]
VSCO = ROOT / "build" / "vsco2"
OUT = ROOT / "src/main/resources/assets/heroesevolved/sounds/intro/pod_blast.ogg"
RATE = 44100
LENGTH = 7.5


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
    data = data.reshape(-1, channels)
    return data if channels == 2 else np.repeat(data, 2, axis=1)


def place(track, sound, at, gain):
    start = int(at * RATE)
    end = min(len(track), start + len(sound))
    track[start:end] += sound[:end - start] * gain


def lowpass(signal, cutoff, order=4):
    """A smooth spectral low-pass (no ringing), per channel."""
    out = np.empty_like(signal)
    freqs = np.fft.rfftfreq(len(signal), 1 / RATE)
    shape = 1 / np.sqrt(1 + (freqs / cutoff) ** (2 * order))
    for ch in range(signal.shape[1]):
        out[:, ch] = np.fft.irfft(np.fft.rfft(signal[:, ch]) * shape, n=len(signal))
    return out


def band(rng, n, low, high, slope=0.0):
    spectrum = np.fft.rfft(rng.normal(size=n))
    freqs = np.fft.rfftfreq(n, 1 / RATE)
    spectrum *= ((freqs >= low) & (freqs <= high)) / np.maximum(freqs, 1) ** slope
    noise = np.fft.irfft(spectrum, n=n)
    return noise / np.sqrt(np.mean(noise ** 2))


def main():
    n = int(LENGTH * RATE)
    t = np.arange(n) / RATE
    rng = np.random.default_rng(170)  # the pods' blast lands 170 ticks in
    track = np.zeros((n, 2))

    drum = read(VSCO / "VSCO 1 Percussion/drums/bass/bdrum_fff_1.wav")
    timpani = read(VSCO / "Percussion/Timpani/Timpani1_Hit_v3_rr1_Sum.wav")
    roll = read(VSCO / "Percussion/Timpani/Rolls/Timpani1_Roll_v3_rr1_Sum.wav")
    drum /= np.max(np.abs(drum))
    timpani /= np.max(np.abs(timpani))
    roll /= np.max(np.abs(roll))

    place(track, drum, 0.0, 1.0)
    place(track, timpani, 0.015, 0.55)
    # The roll swells in under the drum's decay and dies away with the rumble.
    roll = roll[: int(5.5 * RATE)].copy()
    rt = np.arange(len(roll)) / RATE
    roll *= (np.minimum(1, rt / 0.9) ** 2 * np.exp(-np.maximum(0, rt - 1.2) / 1.6))[:, None]
    place(track, roll, 0.35, 0.42)

    # Texture: the ground's sub rumble (decorrelated left and right) and grit sifting down after the blow.
    for ch in range(2):
        rumble = band(rng, n, 22, 140, 0.4)
        track[:, ch] += rumble * (1 - np.exp(-t / 0.04)) * np.exp(-t / 2.4) * 0.16
        grit = band(rng, n, 900, 5000)
        grains = (rng.random(n) < 0.0016).astype(float)
        grains = np.convolve(grains, np.exp(-np.arange(400) / 60.0), mode="same")
        envelope = np.clip((t - 0.25) / 0.6, 0, 1) * np.exp(-np.maximum(0, t - 0.8) / 1.5)
        track[:, ch] += grit * grains * envelope * 0.05

    # Through rock: the highs go, the knock stays.
    track = lowpass(track, 2400)
    # A gentle shelf so the blow is still felt on small speakers (around 120 to 300 Hz).
    knock = lowpass(track, 300, 2) - lowpass(track, 110, 2)
    track += knock * 0.35
    fade = int(RATE * 0.6)
    track[-fade:] *= np.linspace(1, 0, fade)[:, None]
    # Soft limit, then leave codec headroom: Vorbis reconstruction overshoots the input peaks.
    track = np.tanh(track * 1.1)
    track *= 0.78 / np.max(np.abs(track))

    pcm = (track * 32767).astype("<i2")
    with tempfile.TemporaryDirectory() as tmp:
        wav = Path(tmp) / "pod_blast.wav"
        with wave.open(str(wav), "wb") as w:
            w.setnchannels(2)
            w.setsampwidth(2)
            w.setframerate(RATE)
            w.writeframes(pcm.tobytes())
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(wav), "-c:a", "libvorbis", "-q:a", "7",
                        str(OUT)], check=True)
    rms = np.sqrt(np.mean(track[: RATE] ** 2))
    print(f"Wrote {OUT.relative_to(ROOT)}: {LENGTH} s stereo, first-second RMS {20 * np.log10(rms):.1f} dBFS")


if __name__ == "__main__":
    main()
