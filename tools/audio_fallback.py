"""numpy and ffmpeg in place of scipy.signal and soundfile, for the sound generators on a machine without them.

Only what ``tools/generate-power-audio.py`` uses:

* ``butter`` (second-order sections) and ``sosfilt``: the same Butterworth designs scipy makes (analog prototype,
  pre-warped bilinear transform), run exactly, a block at a time through each section's state-space form, so a long
  low filter isn't truncated and nothing runs sample by sample in Python;
* ``fftconvolve`` (full mode);
* ``stft`` and ``istft``: a matched pair with scipy's frame times, so what ``stft`` gives ``istft`` puts back (the
  generator only reshapes the spectrum between them);
* ``sf``, with ``write`` and ``read`` for 48 kHz mono Ogg Vorbis: ffmpeg (with libvorbis) encodes and decodes.

``py -3 tools/audio_fallback.py`` checks the filters against what a Butterworth must do (-3 dB at the cutoff, the
passband flat) and the block filter against a plain sample-by-sample one.
"""
import shutil
import subprocess

import numpy as np

FFMPEG = shutil.which("ffmpeg")


# ---------------------------------------------------------------------------------------------------------------
# Butterworth design
# ---------------------------------------------------------------------------------------------------------------


def _prototype(order):
    m = np.arange(-order + 1, order, 2)
    return np.array([], dtype=complex), -np.exp(1j * np.pi * m / (2 * order)), 1.0


def butter(order, wn, btype="low", fs=2.0, output="sos"):
    assert output == "sos", "only second-order sections"
    kind = {"low": "lowpass", "high": "highpass", "band": "bandpass"}.get(btype, btype)
    wn = 2 * np.atleast_1d(np.asarray(wn, dtype=float)) / fs
    warped = 4 * np.tan(np.pi * wn / 2)  # pre-warped for a bilinear transform at fs = 2
    z, p, k = _prototype(order)
    degree = len(p) - len(z)
    if kind == "lowpass":
        z, p, k = z * warped[0], p * warped[0], k * warped[0] ** degree
    elif kind == "highpass":
        k = k * np.real(np.prod(-z) / np.prod(-p))
        z, p = warped[0] / z, warped[0] / p
        z = np.append(z, np.zeros(degree))
    elif kind == "bandpass":
        bw, wo = warped[1] - warped[0], np.sqrt(warped[0] * warped[1])
        zl, pl = z * bw / 2, p * bw / 2
        z = np.concatenate([zl + np.sqrt(zl ** 2 - wo ** 2), zl - np.sqrt(zl ** 2 - wo ** 2)])
        p = np.concatenate([pl + np.sqrt(pl ** 2 - wo ** 2), pl - np.sqrt(pl ** 2 - wo ** 2)])
        z = np.append(z, np.zeros(degree))
        k = k * bw ** degree
    else:
        raise ValueError(kind)
    # Bilinear transform at fs = 2.
    degree = len(p) - len(z)
    k = k * np.real(np.prod(4 - z) / np.prod(4 - p))
    z = np.append((4 + z) / (4 - z), -np.ones(degree))
    p = (4 + p) / (4 - p)
    return _sections(z, p, k)


def _sections(z, p, k):
    """Pairs poles (conjugates together) and zeros into biquads; the gain goes on the first."""
    upper = sorted([x for x in p if x.imag > 1e-12], key=lambda x: -abs(x))
    real = sorted([x.real for x in p if abs(x.imag) <= 1e-12], key=lambda x: -abs(x))
    pole_pairs = [(x, np.conj(x)) for x in upper]
    while real:
        pole_pairs.append((real.pop(0), real.pop(0) if real else None))
    zeros = sorted(np.real_if_close(z).real if np.all(np.abs(np.imag(z)) < 1e-9) else z, key=lambda x: np.real(x))
    zeros = list(zeros)
    sos = []
    for i, (a, b) in enumerate(pole_pairs):
        poles = [a] if b is None else [a, b]
        # A zero from each end of the sorted list: a band-pass section gets one at +1 and one at -1.
        zs = []
        for _ in range(len(poles)):
            if zeros:
                zs.append(zeros.pop(0) if len(zs) == 0 else zeros.pop(-1))
        num = np.real(np.poly(zs)) if zs else np.array([1.0])
        den = np.real(np.poly(poles))
        num = np.pad(num, (0, 3 - len(num)))
        den = np.pad(den, (0, 3 - len(den)))
        if i == 0:
            num = num * k
        sos.append(np.concatenate([num, den]))
    return np.array(sos)


# ---------------------------------------------------------------------------------------------------------------
# Filtering
# ---------------------------------------------------------------------------------------------------------------

BLOCK = 512
_MATRICES = {}


def _matrices(b, a):
    key = (tuple(np.round(b, 15)), tuple(np.round(a, 15)))
    found = _MATRICES.get(key)
    if found is not None:
        return found
    b0, b1, b2 = b / a[0]
    a1, a2 = a[1] / a[0], a[2] / a[0]
    # Transposed direct form II as a state-space: s' = A s + B x, y = s[0] + b0 x.
    A = np.array([[-a1, 1.0], [-a2, 0.0]])
    B = np.array([b1 - a1 * b0, b2 - a2 * b0])
    rows, drive, h = np.empty((BLOCK, 2)), np.empty((BLOCK, 2)), np.empty(BLOCK)
    power = np.eye(2)
    h[0] = b0
    for i in range(BLOCK):
        rows[i] = power[0]          # C A^i: what the starting state adds to sample i
        drive[i] = power @ B        # A^i B
        if i + 1 < BLOCK:
            h[i + 1] = drive[i][0]  # the impulse response, C A^i B
        power = A @ power
    lag = np.subtract.outer(np.arange(BLOCK), np.arange(BLOCK))
    toeplitz = np.where(lag >= 0, h[np.clip(lag, 0, BLOCK - 1)], 0.0)
    found = (toeplitz.T.copy(), rows, drive[::-1].copy(), power)
    if len(_MATRICES) > 4096:
        _MATRICES.clear()
    _MATRICES[key] = found
    return found


def _biquad(b, a, x):
    toeplitz_t, rows, carry, a_block = _matrices(b, a)
    n = len(x)
    blocks = -(-n // BLOCK)
    xs = np.zeros(blocks * BLOCK)
    xs[:n] = x
    xs = xs.reshape(blocks, BLOCK)
    zero_state = xs @ toeplitz_t   # each block as if it started from rest
    pushed = xs @ carry            # each block's push on the state it leaves
    out = np.empty_like(zero_state)
    state = np.zeros(2)
    for i in range(blocks):
        out[i] = zero_state[i] + rows @ state
        state = a_block @ state + pushed[i]
    return out.reshape(-1)[:n]


def sosfilt(sos, x):
    y = np.asarray(x, dtype=float)
    for section in np.atleast_2d(sos):
        y = _biquad(section[:3], section[3:], y)
    return y


def fftconvolve(a, b):
    a, b = np.asarray(a, dtype=float), np.asarray(b, dtype=float)
    n = len(a) + len(b) - 1
    size = 1 << max(1, (n - 1).bit_length())
    return np.fft.irfft(np.fft.rfft(a, size) * np.fft.rfft(b, size), size)[:n]


# ---------------------------------------------------------------------------------------------------------------
# Short-time Fourier transform (a periodic Hann window, scipy's frame times)
# ---------------------------------------------------------------------------------------------------------------


def _hann(n):
    return 0.5 - 0.5 * np.cos(2 * np.pi * np.arange(n) / n)


def stft(x, fs, nperseg=256, noverlap=None, boundary="zeros"):
    noverlap = nperseg // 2 if noverlap is None else noverlap
    hop, pad = nperseg - noverlap, nperseg // 2
    x = np.asarray(x, dtype=float)
    if boundary == "even":
        x = np.concatenate([x[pad:0:-1], x, x[-2:-pad - 2:-1]])
    elif boundary is not None:
        x = np.pad(x, pad)
    x = np.pad(x, (0, (-(len(x) - nperseg)) % hop))
    count = 1 + (len(x) - nperseg) // hop
    window = _hann(nperseg)
    index = np.arange(nperseg)[:, None] + hop * np.arange(count)[None, :]
    z = np.fft.rfft(x[index] * window[:, None], axis=0)
    return np.fft.rfftfreq(nperseg, 1 / fs), np.arange(count) * hop / fs, z


def istft(z, fs, nperseg=256, noverlap=None, boundary=True):
    noverlap = nperseg // 2 if noverlap is None else noverlap
    hop = nperseg - noverlap
    window = _hann(nperseg)
    frames = np.fft.irfft(z, nperseg, axis=0) * window[:, None]
    count = frames.shape[1]
    n = nperseg + (count - 1) * hop
    out, weight = np.zeros(n), np.zeros(n)
    for i in range(count):
        out[i * hop:i * hop + nperseg] += frames[:, i]
        weight[i * hop:i * hop + nperseg] += window ** 2
    out /= np.where(weight > 1e-10, weight, 1)
    if boundary:
        out = out[nperseg // 2:n - nperseg // 2]
    return np.arange(len(out)) / fs, out


# ---------------------------------------------------------------------------------------------------------------
# Ogg Vorbis through ffmpeg
# ---------------------------------------------------------------------------------------------------------------


class _SoundFiles:
    RATE = 48000

    @staticmethod
    def write(path, samples, rate, format="OGG", subtype="VORBIS"):
        assert FFMPEG, "neither soundfile nor ffmpeg is installed"
        assert format == "OGG" and subtype == "VORBIS"
        data = np.asarray(samples, dtype="<f4").tobytes()
        subprocess.run([FFMPEG, "-v", "error", "-y", "-f", "f32le", "-ar", str(rate), "-ac", "1", "-i", "pipe:0",
                        "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact",
                        "-c:a", "libvorbis", "-q:a", "4", str(path)], input=data, check=True)

    @staticmethod
    def read(path, dtype="float32"):
        assert FFMPEG, "neither soundfile nor ffmpeg is installed"
        out = subprocess.run([FFMPEG, "-v", "error", "-i", str(path), "-f", "f32le", "-ac", "1",
                              "-ar", str(_SoundFiles.RATE), "pipe:1"], capture_output=True, check=True).stdout
        return np.frombuffer(out, dtype="<f4").astype(dtype), _SoundFiles.RATE


sf = _SoundFiles()


# ---------------------------------------------------------------------------------------------------------------
# Self-check
# ---------------------------------------------------------------------------------------------------------------


def _response(sos, f, fs):
    w = np.exp(-2j * np.pi * f / fs)
    h = 1.0
    for s in sos:
        h = h * (s[0] + s[1] * w + s[2] * w * w) / (s[3] + s[4] * w + s[5] * w * w)
    return abs(h)


def _plain(sos, x):
    y = np.array(x, dtype=float)
    for s in sos:
        b0, b1, b2, a0, a1, a2 = s / s[3]
        out, s1, s2 = np.empty_like(y), 0.0, 0.0
        for i, v in enumerate(y):
            o = b0 * v + s1
            s1 = b1 * v - a1 * o + s2
            s2 = b2 * v - a2 * o
            out[i] = o
        y = out
    return y


if __name__ == "__main__":
    fs = 48000
    half = 1 / np.sqrt(2)
    for order in (1, 2, 4):
        low = butter(order, 1000, "lowpass", fs=fs)
        assert abs(_response(low, 1e-3, fs) - 1) < 1e-6 and abs(_response(low, 1000, fs) - half) < 1e-6, ("low", order)
        high = butter(order, 150, "highpass", fs=fs)
        assert abs(_response(high, fs / 2 - 1, fs) - 1) < 1e-3 and abs(_response(high, 150, fs) - half) < 1e-6, ("high", order)
        band = butter(order, [250, 2200], "bandpass", fs=fs)
        assert abs(_response(band, 250, fs) - half) < 1e-6 and abs(_response(band, 2200, fs) - half) < 1e-6, ("band", order)
        assert _response(band, np.sqrt(250 * 2200), fs) > .99, ("band centre", order)
    rng = np.random.default_rng(1)
    x = rng.standard_normal(3000)
    for sos in (butter(2, 18, "highpass", fs=fs), butter(2, [90, 5200], "bandpass", fs=fs), butter(3, 9000, "lowpass", fs=fs)):
        assert np.max(np.abs(sosfilt(sos, x) - _plain(sos, x))) < 1e-9
    y = rng.standard_normal(20000)
    f, t, z = stft(y, fs, nperseg=1024, noverlap=768, boundary="even")
    _, back = istft(z, fs, nperseg=1024, noverlap=768, boundary=True)
    assert np.max(np.abs(back[:len(y)] - y)) < 1e-9
    assert np.allclose(fftconvolve(x[:50], x[50:90]), np.convolve(x[:50], x[50:90]))
    print("audio_fallback: filters, block filtering, STFT round trip and convolution all check out")
