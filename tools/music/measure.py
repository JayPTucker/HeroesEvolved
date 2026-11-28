"""Measures music the same way for references and for our own tracks, so a new track can be designed to a reference's
numbers and checked against them. It reads audio and writes numbers and pictures; nothing it reads is copied anywhere.

    py -3 -I tools/music/measure.py <file> [<file> ...] [--from S] [--to S] [--sheet out.png] [--json out.json]

For each file: length, loudness (integrated LUFS by ITU BS.1770 with gating, RMS dBFS, peak, crest), the loudness arc
(short-term LUFS every 4 s), stereo width (side over mid energy), spectral centroid, a five-band energy split (sub under
60 Hz, low to 250, low-mid to 1 kHz, mid to 4 kHz, top), the percussive share (median-filter HPSS), onsets per second
under 200 Hz and over 3 kHz, tempo candidates (onset autocorrelation), the likeliest keys (Krumhansl profiles on a
chroma average) and the likeliest chord root every bar-sized window. --sheet stacks every file's log-frequency
spectrogram, one lane each with a red peak lane for samples over 0.75, into one PNG to look at.

Reads WAV, FLAC and OGG through soundfile from build/audio-tools.
"""
import argparse
import json
import os
import struct
import sys
import zlib

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "build", "audio-tools"))
import numpy as np  # noqa: E402
import soundfile as sf  # noqa: E402
from scipy.ndimage import median_filter  # noqa: E402
from scipy.signal import lfilter, stft  # noqa: E402

NAMES = ["C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"]
MAJOR = np.array([6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88])
MINOR = np.array([6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17])
BANDS = [(0, 60, "sub"), (60, 250, "low"), (250, 1000, "lowmid"), (1000, 4000, "mid"), (4000, 24000, "top")]


def load(path, start=None, end=None):
    x, rate = sf.read(path, dtype="float32", always_2d=True)
    if x.shape[1] == 1:
        x = np.repeat(x, 2, axis=1)
    x = x[:, :2]
    a = int((start or 0) * rate)
    b = int(end * rate) if end else len(x)
    return x[a:b], rate


def biquad(kind, fc, rate, q=0.7071, gain_db=0.0):
    a_ = 10 ** (gain_db / 40)
    w0 = 2 * np.pi * fc / rate
    alpha = np.sin(w0) / (2 * q)
    c = np.cos(w0)
    if kind == "shelf":
        sa = 2 * np.sqrt(a_) * alpha
        b = [a_ * ((a_ + 1) + (a_ - 1) * c + sa), -2 * a_ * ((a_ - 1) + (a_ + 1) * c), a_ * ((a_ + 1) + (a_ - 1) * c - sa)]
        a = [(a_ + 1) - (a_ - 1) * c + sa, 2 * ((a_ - 1) - (a_ + 1) * c), (a_ + 1) - (a_ - 1) * c - sa]
    else:  # high pass
        b = [(1 + c) / 2, -(1 + c), (1 + c) / 2]
        a = [1 + alpha, -2 * c, 1 - alpha]
    return np.array(b) / a[0], np.array(a) / a[0]


def k_weight(x, rate):
    b1, a1 = biquad("shelf", 1681.97, rate, 0.7072, 3.9998)
    b2, a2 = biquad("high", 38.135, rate, 0.5003)
    return lfilter(b2, a2, lfilter(b1, a1, x, axis=0), axis=0)


def block_loudness(xk, rate, window, hop):
    n, h = int(window * rate), int(hop * rate)
    if len(xk) < n:
        n = len(xk)
    out = []
    for i in range(0, len(xk) - n + 1, h):
        ms = np.mean(xk[i:i + n] ** 2, axis=0).sum()
        out.append(-0.691 + 10 * np.log10(ms + 1e-12))
    return np.array(out)


def lufs(x, rate):
    """Integrated loudness (BS.1770-4): 400 ms blocks, 75% overlap, absolute gate -70, relative gate -10."""
    xk = k_weight(x.astype(np.float64), rate)
    blocks = block_loudness(xk, rate, 0.4, 0.1)
    blocks = blocks[blocks > -70]
    if not len(blocks):
        return -70.0
    gate = 10 * np.log10(np.mean(10 ** (blocks / 10))) - 10
    kept = blocks[blocks > gate]
    return float(10 * np.log10(np.mean(10 ** (kept / 10))))


def measure(path, start=None, end=None):
    x, rate = load(path, start, end)
    mono = x.mean(axis=1)
    seconds = len(x) / rate
    rms = float(np.sqrt(np.mean(x ** 2)) + 1e-12)
    peak = float(np.abs(x).max() + 1e-12)
    xk = k_weight(x.astype(np.float64), rate)
    arc = block_loudness(xk, rate, 3.0, 4.0)
    mid, side = (x[:, 0] + x[:, 1]) / 2, (x[:, 0] - x[:, 1]) / 2
    width = float(np.sum(side ** 2) / (np.sum(mid ** 2) + 1e-12))

    f, _, z = stft(mono, rate, nperseg=4096, noverlap=4096 - 2048)
    mag = np.abs(z).astype(np.float32)
    power = mag ** 2
    total = power.sum() + 1e-12
    centroid = float((f[:, None] * power).sum() / total)
    bands = {name: float(power[(f >= lo) & (f < hi)].sum() / total) for lo, hi, name in BANDS}

    harm = median_filter(mag, size=(1, 17))
    perc = median_filter(mag, size=(17, 1))
    mask_p = perc ** 2 / (harm ** 2 + perc ** 2 + 1e-12)
    percussive = float((power * mask_p).sum() / total)

    def onsets(lo, hi):
        sel = (f >= lo) & (f < hi)
        band = np.log1p(mag[sel] * 100).sum(axis=0)
        flux = np.maximum(0, np.diff(band, prepend=band[0]))
        thr = median_filter(flux, size=9) + flux.std() * 0.8
        peaks = (flux > thr) & (flux >= np.roll(flux, 1)) & (flux >= np.roll(flux, -1))
        return float(peaks.sum() / seconds), flux

    low_onsets, _ = onsets(0, 200)
    high_onsets, _ = onsets(3000, 20000)

    # Tempo from a finer onset envelope.
    f2, _, z2 = stft(mono, rate, nperseg=2048, noverlap=2048 - 512)
    m2 = np.log1p(np.abs(z2) * 100)
    env = np.maximum(0, np.diff(m2, axis=1)).sum(axis=0)
    env = env - env.mean()
    fps = rate / 512
    ac = np.correlate(env, env, "full")[len(env) - 1:]
    tempos = []
    for bpm in np.arange(55, 181, 0.5):
        lag = fps * 60 / bpm
        i = int(round(lag))
        if i < len(ac):
            score = ac[i] + 0.5 * ac[min(len(ac) - 1, int(round(lag * 2)))]
            tempos.append((score, bpm))
    tempos.sort(reverse=True)
    picked = []
    for _, bpm in tempos:
        if all(abs(bpm - p) > 3 for p in picked):
            picked.append(float(bpm))
        if len(picked) == 3:
            break

    # Chroma from 55 Hz to 2 kHz.
    sel = (f >= 55) & (f <= 2000)
    pitch = np.round(12 * np.log2(f[sel] / 440.0) + 69).astype(int) % 12
    chroma_t = np.zeros((12, mag.shape[1]), np.float32)
    for pc in range(12):
        chroma_t[pc] = power[sel][pitch == pc].sum(axis=0)
    chroma = chroma_t.sum(axis=1)
    chroma = chroma / (chroma.sum() + 1e-12)
    keys = []
    for k in range(12):
        for name, prof in (("major", MAJOR), ("minor", MINOR)):
            keys.append((float(np.corrcoef(chroma, np.roll(prof, k))[0, 1]), "%s %s" % (NAMES[k], name)))
    keys.sort(reverse=True)

    # Likeliest triad root per window of four beats at the first tempo.
    hop_s = 2048 / rate
    window = 4 * 60 / picked[0] if picked else 2.5
    roots = []
    per = max(1, int(round(window / hop_s)))
    for i in range(0, chroma_t.shape[1], per):
        c = chroma_t[:, i:i + per].sum(axis=1)
        if c.sum() <= 0:
            roots.append("-")
            continue
        best = max(((c[r] + c[(r + 7) % 12] + max(c[(r + 3) % 12], c[(r + 4) % 12]), r) for r in range(12)))
        r = best[1]
        roots.append(NAMES[r] + ("m" if c[(r + 3) % 12] > c[(r + 4) % 12] else ""))

    return {
        "file": os.path.basename(path), "seconds": round(seconds, 2), "rate": rate,
        "lufs": round(lufs(x, rate), 1), "rms_dbfs": round(20 * np.log10(rms), 1), "peak": round(peak, 3),
        "crest_db": round(20 * np.log10(peak / rms), 1), "width": round(width, 3),
        "arc_lufs_every_4s": [round(float(v), 1) for v in arc],
        "centroid_hz": round(centroid), "bands": {k: round(v, 3) for k, v in bands.items()},
        "percussive": round(percussive, 3), "onsets_low_per_s": round(low_onsets, 2),
        "onsets_high_per_s": round(high_onsets, 2), "tempo_candidates": picked,
        "keys": [(k, round(s, 3)) for s, k in keys[:3]], "roots_per_bar": " ".join(roots),
    }


def png(path, rgb):
    h, w, _ = rgb.shape
    raw = b"".join(b"\x00" + rgb[y].astype(np.uint8).tobytes() for y in range(h))

    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    with open(path, "wb") as fh:
        fh.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0))
                 + chunk(b"IDAT", zlib.compress(raw, 6)) + chunk(b"IEND", b""))


def lane(path, start, end, width=1400, height=220, seconds=None):
    """A log-frequency spectrogram (40 Hz to 16 kHz) over `seconds` (or the file's own length), and a peak lane."""
    x, rate = load(path, start, end)
    mono = x.mean(axis=1)
    f, _, z = stft(mono, rate, nperseg=4096, noverlap=4096 - 1024)
    db = 20 * np.log10(np.abs(z) + 1e-9)
    span = seconds or len(x) / rate
    cols = int(width * min(1.0, (len(x) / rate) / span))
    edges = np.geomspace(40, 16000, height + 1)
    img = np.zeros((height, cols))
    t_idx = np.linspace(0, db.shape[1] - 1, cols).astype(int)
    for r in range(height):
        sel = (f >= edges[r]) & (f < edges[r + 1])
        row = db[sel].max(axis=0) if sel.any() else db[np.argmin(abs(f - edges[r]))]
        img[height - 1 - r] = row[t_idx]
    lo, hi = np.percentile(img, 5), img.max()
    v = np.clip((img - lo) / (hi - lo + 1e-9), 0, 1)
    rgb = np.zeros((height + 12, width, 3))
    heat = np.stack([np.clip(v * 3, 0, 1), np.clip(v * 3 - 1, 0, 1), np.clip(v * 3 - 2, 0, 1) * 0.6 + v * 0.4], -1)
    rgb[:height, :cols] = heat * 255
    seg = np.array_split(np.abs(x).max(axis=1), cols)
    hot = np.array([s.max() > 0.75 if len(s) else False for s in seg])
    rgb[height + 2:height + 10, :cols] = 60
    rgb[height + 2:height + 10, np.flatnonzero(hot)] = [255, 40, 40]
    # A tick every 10 s along the top.
    for s in range(0, int(span) + 1, 10):
        c = int(s / span * width)
        if c < width:
            rgb[:6, c] = 255
    return rgb


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("files", nargs="+")
    ap.add_argument("--from", dest="start", type=float)
    ap.add_argument("--to", dest="end", type=float)
    ap.add_argument("--sheet")
    ap.add_argument("--json")
    a = ap.parse_args()
    results = []
    for path in a.files:
        r = measure(path, a.start, a.end)
        results.append(r)
        print(json.dumps(r, indent=1))
    if a.json:
        with open(a.json, "w", encoding="utf-8") as fh:
            json.dump(results, fh, indent=1)
    if a.sheet:
        longest = max(r["seconds"] for r in results)
        png(a.sheet, np.concatenate([lane(p, a.start, a.end, seconds=longest) for p in a.files], axis=0))


if __name__ == "__main__":
    main()
