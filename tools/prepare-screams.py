"""Cuts single screams, shouts and a child's crying out of clean CC0 recordings, for the Last Day's panic.

The old voices were lifted out of one crowd recording with a harmonic mask (tools/prepare-panic-voices.py), which left
them hollow and underwater, and a runner screamed in several people's voices one after another. These come from
recordings of one performer each (credited in assets/heroesevolved/audio/panic/credits.txt), so every clip of a voice is
the same person: the client gives each runner one voice and plays only its clips (client/sound/PanicSounds.java).

Sources: the HQ previews of the Freesound sounds in SOURCES, fetched once (with the user's permission, December 2026)
into build/scream-sources/ and never committed. For each, this script finds the utterances by their loudness (a gate
with hysteresis on a 10 ms envelope), measures each one's signal over the recording's own noise floor, and keeps the
cleanest up to a few per voice. Each kept cut is high-passed, faded, levelled to a common loudness, and written as
Ogg Vorbis, mono, 44.1 kHz, to assets/heroesevolved/audio/panic/<voice>_<n>.ogg (screams and shouts) or
assets/heroesevolved/audio/cry/<voice>_<n>.ogg (Lily's crying).

Usage: PYTHONPATH=build/audio-tools py -3 tools/prepare-screams.py [--report]
       (numpy, scipy and soundfile with libsndfile 1.1 or later, which reads MP3)
"""
from pathlib import Path
import sys

import numpy as np
import soundfile as sf
from scipy.signal import butter, sosfiltfilt, resample_poly

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / 'build' / 'scream-sources'
OUT = ROOT / 'src' / 'main' / 'resources' / 'assets' / 'heroesevolved' / 'audio'
RATE = 44100

# Freesound id: (voice, kind, author, title, how many cuts to keep at most)
SOURCES = {
    547964: ('m1', 'scream', 'Klangkobold', 'Panic-stricken screaming #2', 4),
    759458: ('m2', 'scream', 'akridiy', 'A single scream of a young male', 3),
    583595: ('m3', 'scream', 'Jerome_Walter_Bigoli_Bang', 'Male Screams.wav', 6),
    873718: ('m4', 'scream', 'VanEngelen', 'VOXScrm_Loud Scream Male Medium Distance In Forest LCR', 3),
    690702: ('m5', 'scream', 'Capt_Bligh1', 'Man Screams.WAV', 4),
    173945: ('m6', 'scream', 'JohnsonBrandEditing', 'human male scream small crowd panic fear.mp3', 5),
    439518: ('w1', 'scream', 'Volonda', 'Girl_Screams_Raw_File_mp3_v1.mp3', 7),
    609973: ('w2', 'scream', 'starnezio', 'woman scream.wav', 2),
    261419: ('w3', 'scream', 'Archeos', 'WomanScream.wav', 2),
    208893: ('w4', 'scream', 'peridactyloptrix', 'Scream, female x2', 3),
    220312: ('w5', 'scream', 'Ellenskellington', 'womanshout.wav', 2),
    220656: ('w6', 'scream', 'ritola27', 'grito_mujer9.wav', 2),
    220646: ('w6', 'scream', 'ritola27', 'grito_mujer4.wav', 2),
    457961: ('h1', 'scream', 'Fabrizio84', 'Screaming "Help"', 4),
    316648: ('k1', 'scream', 'bevibeldesign', 'yell kid male help help.aiff', 3),
    824914: ('c1', 'cry', 'rebeccagray', 'Child crying', 6),
    684941: ('c2', 'cry', 'Mpuddler', 'Female Child Crying.m4a', 6),
    540462: ('c3', 'cry', 'wjoojoo', 'kay_crying01.WAV', 6),
}

FRAME = 0.01          # the loudness envelope's step, in seconds
OPEN_DB, CLOSE_DB = -24, -34   # the gate opens this far under the recording's loudest frame, and shuts this far under
MIN_LEN = {'scream': 0.32, 'cry': 0.9}
MAX_LEN = {'scream': 3.2, 'cry': 4.5}
MERGE = {'scream': 0.10, 'cry': 0.45}   # gaps shorter than this inside one utterance (a breath, a sob) are kept
MIN_SNR = 20          # dB over the recording's own noise floor
TARGET_RMS = -17      # dBFS for every kept cut, so the voices sit together


def load(path):
    data, sr = sf.read(str(path), always_2d=True)
    mono = data.mean(axis=1)
    if sr != RATE:
        from math import gcd
        g = gcd(sr, RATE)
        mono = resample_poly(mono, RATE // g, sr // g)
    return mono


def db(x):
    return 20 * np.log10(np.maximum(x, 1e-9))


def envelope(x):
    n = int(RATE * FRAME)
    frames = len(x) // n
    return np.sqrt(np.mean(x[:frames * n].reshape(frames, n) ** 2, axis=1) + 1e-12)


def segments(x, kind):
    env = db(envelope(x))
    top = np.percentile(env, 99.5)
    floor = np.percentile(env, 10)
    out, start, on = [], 0, False
    for i, e in enumerate(env):
        if not on and e > top + OPEN_DB:
            on, start = True, i
        elif on and e < top + CLOSE_DB:
            on = False
            out.append([start, i])
    if on:
        out.append([start, len(env)])
    merged = []
    for s in out:
        if merged and (s[0] - merged[-1][1]) * FRAME < MERGE[kind]:
            merged[-1][1] = s[1]
        else:
            merged.append(s)
    result = []
    for s, e in merged:
        # A little before the gate opens (the breath in) and after it shuts (the tail).
        s = max(0, s - 6)
        e = min(len(env), e + 12)
        length = (e - s) * FRAME
        if length < MIN_LEN[kind]:
            continue
        if length > MAX_LEN[kind]:
            e = s + int(MAX_LEN[kind] / FRAME)
        seg_env = env[s:e]
        snr = np.percentile(seg_env, 90) - floor
        result.append((s * FRAME, e * FRAME, float(snr), float(np.percentile(seg_env, 90))))
    return result, float(floor), float(top)


def clipped(cut):
    return float(np.mean(np.abs(cut) > 0.985))


def process(cut):
    sos = butter(4, 110, 'highpass', fs=RATE, output='sos')
    cut = sosfiltfilt(sos, cut)
    sos = butter(2, 14000, 'lowpass', fs=RATE, output='sos')
    cut = sosfiltfilt(sos, cut)
    rms = np.sqrt(np.mean(cut ** 2))
    cut = cut * (10 ** (TARGET_RMS / 20) / max(rms, 1e-9))
    peak = np.max(np.abs(cut))
    if peak > 0.89:
        cut = cut * 0.89 / peak
    fade_in, fade_out = int(0.012 * RATE), int(0.08 * RATE)
    cut[:fade_in] *= np.linspace(0, 1, fade_in)
    cut[-fade_out:] *= np.linspace(1, 0, fade_out) ** 1.5
    return cut


def write(path, cut):
    """Ogg Vorbis, mono, at a quality where a scream keeps its edge: about a tenth the size of the WAV."""
    path.parent.mkdir(parents=True, exist_ok=True)
    sf.write(str(path), np.clip(cut, -1, 1).astype(np.float32), RATE, format='OGG', subtype='VORBIS',
             compression_level=0.35)


def main():
    report = '--report' in sys.argv
    lines = []
    kept_by_voice = {}
    for old in [p for d in ('panic', 'cry') for p in (OUT / d).glob('*') if p.suffix in ('.wav', '.ogg')]:
        if not report:
            old.unlink()
    for fid, (voice, kind, author, title, most) in SOURCES.items():
        files = list(SRC.glob(f'{fid}_*.mp3'))
        if not files:
            lines.append(f'{fid} MISSING')
            continue
        x = load(files[0])
        segs, floor, top = segments(x, kind)
        good = [s for s in segs if s[2] >= MIN_SNR and clipped(x[int(s[0] * RATE):int(s[1] * RATE)]) < 0.002]
        # The loudest and cleanest first, in the order they were performed.
        good.sort(key=lambda s: -s[2])
        good = sorted(good[:most], key=lambda s: s[0])
        lines.append(f'{fid} {voice} {kind} "{title}" by {author}: {len(x) / RATE:.1f}s, floor {floor:.0f} dB, top {top:.0f} dB, '
                     f'{len(segs)} utterances, keeping {len(good)}')
        for s in segs:
            mark = '*' if s in good else ' '
            lines.append(f'   {mark} {s[0]:6.2f}-{s[1]:6.2f}  {s[1] - s[0]:4.2f}s  snr {s[2]:5.1f}')
        for s in good:
            n = kept_by_voice.get(voice, 0) + 1
            kept_by_voice[voice] = n
            cut = process(x[int(s[0] * RATE):int(s[1] * RATE)].copy())
            if not report:
                write(OUT / ('cry' if kind == 'cry' else 'panic') / f'{voice}_{n:02d}.ogg', cut)
    lines.append('kept: ' + ', '.join(f'{v} {n}' for v, n in sorted(kept_by_voice.items())))
    text = '\n'.join(lines)
    print(text)
    (ROOT / 'build' / 'scream-report.txt').write_text(text, encoding='utf-8')


if __name__ == '__main__':
    main()
