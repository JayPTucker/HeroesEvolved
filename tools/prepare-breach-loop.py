"""Makes the hum heard from an open Vibe breach from the user's own recording.

    PYTHONPATH=build/audio-tools py -3 tools/prepare-breach-loop.py sfx_breach_loop_01.wav

The source is the user's `sfx_breach_loop_01.wav` (December 7, 2026: 13.5 s, 44.1 kHz stereo, peak 0.72, -16.7 dBFS
rms), already made to loop. The recording itself is never committed (like the user's music, docs/agents/audio.md).

1. **Mono.** Minecraft places only mono sounds in the world; a stereo file plays at full level wherever you stand.
2. **The join.** The last CROSSFADE of the file is faded (equal power) over its head and cut off, so the step from the
   last sample back to the first is no bigger than any other.
3. **Level.** One gain to a 0.9 peak (a 0.95 ceiling overshoots after Vorbis); how loud it is in the world is set where
   it plays (client/sound/BreachHum).
"""
import sys
from pathlib import Path

import numpy as np
import soundfile as sf

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "src/main/resources/assets/heroesevolved/sounds/ability/breach_loop.ogg"
CROSSFADE = 0.25
PEAK = 0.9


def main():
    data, rate = sf.read(sys.argv[1], always_2d=True, dtype="float64")
    print(f"source: {len(data) / rate:.2f} s, {rate} Hz, {data.shape[1]} ch, peak {np.abs(data).max():.3f}")
    mono = data.mean(axis=1)
    x = int(CROSSFADE * rate)
    loop = mono[:-x].copy()
    w = np.linspace(0, np.pi / 2, x)
    loop[:x] = loop[:x] * np.sin(w) + mono[-x:] * np.cos(w)
    loop *= PEAK / np.abs(loop).max()
    loop = loop.astype(np.float32)
    OUT.parent.mkdir(parents=True, exist_ok=True)
    with sf.SoundFile(str(OUT), "w", samplerate=rate, channels=1, format="OGG", subtype="VORBIS") as f:
        for i in range(0, len(loop), 4096):
            f.write(np.ascontiguousarray(loop[i:i + 4096]))
    twice = np.concatenate([loop, loop])
    step = abs(twice[len(loop)] - twice[len(loop) - 1])
    typical = np.median(np.abs(np.diff(loop)))
    rms = 20 * np.log10(np.sqrt(np.mean(loop ** 2)))
    print(f"OGG {OUT.relative_to(ROOT)}: {len(loop) / rate:.2f} s mono, rms {rms:.1f} dBFS; "
          f"step across the join {step:.5f} (typical {typical:.5f})")


if __name__ == "__main__":
    main()
