"""Writes a WAV as the Ogg Vorbis the mod ships, unchanged but for a peak ceiling (the user's own music is never remixed).

    PYTHONPATH=build/audio-tools py -3 tools/wav-to-ogg.py IN.wav OUT.ogg [--peak 0.95] [--normalize | --rms DBFS]

--normalize turns the whole track up (one gain, nothing else) until its loudest sample reaches the ceiling: a track
that arrives quiet (the Last Day film's song peaked at 0.45) would otherwise play far under the game's sounds.
--rms DBFS sets one gain so the track's average loudness lands there (still never past the ceiling): for matching a
track to the others (after-explosion-1 arrived at -13 dBFS, mastered loud, and went in at -19, a little under the film's -17).

For an .m4a, first run tools/m4a-to-wav.ps1 (Windows' own decoder). Prints the length and the peak and loudness, so a
track can be checked against the others (docs/agents/audio.md).
"""
import sys

import numpy as np
import soundfile as sf

src, out = sys.argv[1], sys.argv[2]
ceiling = float(sys.argv[sys.argv.index("--peak") + 1]) if "--peak" in sys.argv else 0.95
data, rate = sf.read(src, always_2d=True, dtype="float32")
peak = float(np.max(np.abs(data))) if data.size else 0.0
if "--rms" in sys.argv and data.size:
    target = float(sys.argv[sys.argv.index("--rms") + 1])
    now = float(np.sqrt(np.mean(data ** 2)))
    data *= 10 ** (target / 20) / max(now, 1e-9)
    loud = float(np.max(np.abs(data)))
    if loud > ceiling:
        data *= ceiling / loud
elif peak > ceiling or "--normalize" in sys.argv and peak > 0:
    data *= ceiling / peak
rms = float(np.sqrt(np.mean(data ** 2))) if data.size else 0.0
# In blocks: libsndfile's Vorbis encoder overflows its stack (0xC00000FD) given a whole track in one write.
with sf.SoundFile(out, "w", samplerate=rate, channels=data.shape[1], format="OGG", subtype="VORBIS") as f:
    for i in range(0, data.shape[0], 4096):
        f.write(data[i:i + 4096])
print(f"OGG {out}: {data.shape[0] / rate:.2f} s, {rate} Hz, {data.shape[1]} ch, source peak {peak:.3f}, rms {20 * np.log10(max(rms, 1e-9)):.1f} dBFS")
