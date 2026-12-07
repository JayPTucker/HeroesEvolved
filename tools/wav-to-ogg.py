"""Writes a WAV as the Ogg Vorbis the mod ships, unchanged but for a peak ceiling (the user's own music is never remixed).

    PYTHONPATH=build/audio-tools py -3 tools/wav-to-ogg.py IN.wav OUT.ogg [--peak 0.95] [--normalize | --rms DBFS] [--loop]

--normalize turns the whole track up (one gain, nothing else) until its loudest sample reaches the ceiling: a track
that arrives quiet (the Last Day film's song peaked at 0.45) would otherwise play far under the game's sounds.
--rms DBFS sets one gain so the track's average loudness lands there (still never past the ceiling): for matching a
track to the others (after-explosion-1 arrived at -13 dBFS, mastered loud, and went in at -19, a little under the film's -17).

--loop makes a track that plays looped join without a gap: a track that ends with its last notes ringing out (the
Company raid's arrived with 0.8 s of tail after the music stops) would drop out for that long at every turn. It finds
where the music stops (the last moment the level is within LOOP_DROP dB of the track's own), ends the file there and
adds the tail onto the start, so the ring-out plays under the first beat as it would after a repeat. Nothing else in
the music changes.

For an .m4a, first run tools/m4a-to-wav.ps1 (Windows' own decoder). Prints the length and the peak and loudness, so a
track can be checked against the others (docs/agents/audio.md).
"""
import sys

import numpy as np
import soundfile as sf

#: How far (dB, 20 ms windows) under the track's median level counts as its music having stopped.
LOOP_DROP = 9.0


def loop(data, rate):
    """Ends `data` where its music stops and adds what rings on after onto its start."""
    w = int(0.02 * rate)
    mono = data.mean(axis=1)
    windows = len(mono) // w
    level = 20 * np.log10(np.sqrt(np.mean(mono[:windows * w].reshape(windows, w) ** 2, axis=1)) + 1e-9)
    floor = np.median(level) - LOOP_DROP
    last = int(np.nonzero(level >= floor)[0][-1])
    cut = (last + 1) * w
    tail = data[cut:].copy()
    looped = data[:cut].copy()
    n = min(len(tail), len(looped))
    looped[:n] += tail[:n]
    print(f"loop: music stops at {cut / rate:.3f} s; {len(tail) / rate:.3f} s of tail added onto the start")
    return looped


src, out = sys.argv[1], sys.argv[2]
ceiling = float(sys.argv[sys.argv.index("--peak") + 1]) if "--peak" in sys.argv else 0.95
data, rate = sf.read(src, always_2d=True, dtype="float32")
if "--loop" in sys.argv and data.size:
    data = loop(data, rate)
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
