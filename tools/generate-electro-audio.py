"""Electrokinesis's sounds, modelled on how electricity really makes sound (December 2026).

The first palette (November 2026) was a band-passed saw wave with soft noise crackle: a smooth, pitched synth buzz
that the user heard as low quality, and the moves topped it up with vanilla beacons, respawn anchors and lightning
pitched up to 2x. Real electricity is not a waveform. Everything here is built from three physical models:

* **Discharges.** A spark is a near-instant pressure jump (a tiny N-wave, under 0.4 ms) that rings the air's spark
  formants and a 10 ms falling chirp (Andy Farnell, *Designing Sound*, Practical 16: formants at 1.8 x 4600, 7200,
  480 and 720 Hz, a snap whose sine falls from 7 kHz in 10 ms). Every crackle, zap and buzz is a train of these.
* **Arcs.** A held arc (a Tesla coil, a stun gun, a Jacob's ladder) is a nearly periodic train of discharges: its rate
  is the pitch you hear (120 Hz for mains, 150 to 400 for a stun gun or coil), but each pulse is jittered, some are
  missing, some restrike within a millisecond, and the loudness wanders slowly (Farnell's noise, low-passed and
  squared). That jitter is what makes a real arc rasp instead of hum. A faint dense "fry" of tiny clicks is the plasma.
* **Lightning.** Thunder is the sum of N-shaped shock wavelets from every few metres of a crooked channel (Ribner and
  Roy's thunder model). Each wavelet is louder the nearer and the more side-on its piece of channel is (80% of the
  energy leaves within 30 degrees of the perpendicular), longer the farther it has travelled, and duller, because air
  eats the highs. The nearest piece arrives first as the crack, the rest tear and roll after it.

A mains hum (two detuned saws clipped, through a 20 ms comb, Farnell again) and a capacitor's charging whine are used
sparingly, under the discharges, never as the sound itself.

This file makes the Electrokinesis cue palette for ``generate-power-audio.py`` (which imports ``cues()``) and the
power's own events (``electro.zap``, ``electro.bolt``, ``electro.thunder``, ``electro.power_up``,
``electro.power_down``, ``electro.arc``, ``electro.fry``), which replace the vanilla stand-ins the moves used to play.

    py -3 tools/generate-power-audio.py electrokinesis   # the cue palette (sounds/power/electrokinesis)
    py -3 tools/generate-electro-audio.py                # the events (sounds/electro), sounds.json, subtitles

The first command also re-sorts sounds.json and en_us.json; when no cue was added or renamed, restore those two files
(git checkout) and let the second command add its own keys, so the diff holds only what changed.

Writes 48 kHz mono Ogg Vorbis. Requires numpy, scipy and soundfile in build/audio-tools.
"""
from pathlib import Path
import importlib.util
import json
import re
import sys

ROOT = Path(__file__).resolve().parents[1]


def _power_audio():
    """generate-power-audio.py's building blocks, as one shared module (it imports this file back for its cues)."""
    module = sys.modules.get("power_audio")
    if module is None:
        spec = importlib.util.spec_from_file_location("power_audio", ROOT / "tools/generate-power-audio.py")
        module = importlib.util.module_from_spec(spec)
        sys.modules["power_audio"] = module
        spec.loader.exec_module(module)
    return module


pa = _power_audio()
np = pa.np
RATE = pa.RATE
fftconvolve = pa.fftconvolve
T, env, swell, ramp, path, hp, lp, bp = pa.T, pa.env, pa.swell, pa.ramp, pa.path, pa.hp, pa.lp, pa.bp

ASSETS = pa.ASSETS
OUT = ASSETS / "sounds/electro"
SPEED_OF_SOUND = 343.0


def R():
    """The generator's random source for this cue (power-audio reseeds it per cue and variant)."""
    return pa.rng


# ---------------------------------------------------------------------------------------------------------------
# Discharges
# ---------------------------------------------------------------------------------------------------------------


def resonance(x, centre, q):
    half = centre / (2 * q)
    return bp(x, max(centre - half, 20), min(centre + half, RATE * 0.49), 1)


def spark_kernel(bright=1.0, body=1.0, k=1.0):
    """One discharge: an N-shaped jump under 0.4 ms, the spark formants ringing a few milliseconds, a falling chirp."""
    r = R()
    n = int(0.03 * RATE)
    u = np.arange(n) / RATE
    out = np.zeros(n)
    width = max(2, int(r.uniform(0.00006, 0.0003) * RATE))
    out[:width] = np.linspace(1.0, -0.75, width)
    thick = int(r.uniform(0.0007, 0.0016) * RATE)  # the air pushed aside: a longer, weaker N-wave gives the snap weight
    out[:thick] += .45 * body * np.linspace(1.0, -1.0, thick)
    noise = r.standard_normal(n)
    for centre, q, gain, decay in ((8280, 5, 1.0, .0014), (12960, 5, .7 * bright, .0009), (4300, 2, .8, .0018),
                                   (1296, 8, .55 * body, .0035), (864, 7, .45 * body, .005)):
        ring = resonance(noise, centre * k * r.uniform(.88, 1.12), q) * np.exp(-u / decay)
        out += gain * ring / (np.max(np.abs(ring)) + 1e-9) * .6
    chirp_env = np.exp(-u / .01)
    out += .22 * np.sin(2 * np.pi * np.cumsum(chirp_env * 7000 * k + 20) / RATE) * chirp_env
    return out / (np.max(np.abs(out)) + 1e-9)


def place(length, times, amps, bright=1.0, body=1.0, k=1.0, bank=12):
    """Discharges at the given times (seconds) and strengths, each drawn from a bank of slightly different sparks."""
    if len(times) == 0:
        return np.zeros(length)
    r = R()
    kernels = [spark_kernel(bright, body, k) for _ in range(bank)]
    which = r.integers(0, bank, len(times))
    out = np.zeros(length)
    for b in range(bank):
        impulses = np.zeros(length)
        for at, amp in zip(np.asarray(times)[which == b], np.asarray(amps)[which == b]):
            i = int(at * RATE)
            if 0 <= i < length:
                impulses[i] += amp
        if impulses.any():
            out += fftconvolve(impulses, kernels[b])[:length]
    return out


def wander(t, rate, depth):
    """The arc's slowly wandering strength: low-passed noise, squared (Farnell), around 1."""
    raw = lp(R().standard_normal(len(t)), rate, 2)
    raw /= np.std(raw) + 1e-9
    return np.clip(1 + depth * raw, 0.05, None) ** 2


def arc_times(t, rate, start=0.0, end=None, jitter=0.15, drop=0.1):
    """Discharge times of an arc: nearly periodic at `rate` Hz (a number or one per sample), jittered, some missing."""
    r = R()
    end = t[-1] if end is None else end
    rate = np.broadcast_to(np.asarray(rate, dtype=float), t.shape)
    count = np.cumsum(rate) / RATE
    ticks = np.nonzero(np.diff(np.floor(count)) > 0)[0] + 1
    times = t[ticks]
    local = rate[ticks]
    jitter = np.interp(times, t, np.broadcast_to(np.asarray(jitter, dtype=float), t.shape))
    times = times + r.normal(0, 1, len(times)) * jitter / np.maximum(local, 1)
    drop = np.broadcast_to(np.asarray(drop, dtype=float), t.shape)
    keep = r.random(len(times)) >= np.interp(times, t, drop)
    times = times[keep]
    return np.sort(times[(times >= start) & (times <= end)])


def arc(t, rate, level, start=0.0, end=None, jitter=0.15, drop=0.1, restrike=0.25, bright=1.0, body=1.0, k=1.0,
        fry=0.12):
    """A held arc: the discharge train, its restrikes, its wandering strength, and the plasma's fry under it."""
    r = R()
    times = arc_times(t, rate, start, end, jitter, drop)
    strength = wander(t, 14, .45)
    level = np.broadcast_to(np.asarray(level, dtype=float), t.shape)
    amps = np.interp(times, t, level * strength) * r.lognormal(0, .45, len(times))
    extra_t, extra_a = [], []
    for at, amp in zip(times, amps):
        if r.random() < restrike:
            for j in range(r.integers(1, 4)):
                extra_t.append(at + r.uniform(.0002, .0022) * (j + 1))
                extra_a.append(amp * r.uniform(.2, .6))
    times = np.concatenate([times, extra_t])
    amps = np.concatenate([amps, extra_a])
    out = place(len(t), times, amps, bright, body, k)
    if fry:
        window = (t >= start) & (t <= (t[-1] if end is None else end))
        out += fry * plasma(t, 3500, np.where(window, level, 0) * strength)
    return out


def plasma(t, rate, level):
    """The fry of a live arc or a sizzling burn: a dense rain of tiny clicks, high-passed."""
    level = np.broadcast_to(np.asarray(level, dtype=float), t.shape)
    times = pa.poisson(t, rate)
    amps = np.interp(times, t, level) * R().exponential(1.0, len(times))
    impulses = np.zeros(len(t))
    idx = (times * RATE).astype(int)
    np.add.at(impulses, idx[idx < len(t)], amps[idx < len(t)])
    m = 24
    kernel = R().standard_normal(m) * np.exp(-np.arange(m) / 5)
    return hp(fftconvolve(impulses, kernel)[:len(t)], 2600, 2)


def snaps(t, count, start, end, strength=1.0, decay=None):
    """A few loose sparks scattered between start and end, weaker as they go (decay seconds) or level."""
    r = R()
    times = np.sort(r.uniform(start, end, count))
    amps = strength * r.uniform(.35, 1.0, count)
    if decay:
        amps *= np.exp(-(times - start) / decay)
    return times, amps


# ---------------------------------------------------------------------------------------------------------------
# Hum and whine, kept under the discharges
# ---------------------------------------------------------------------------------------------------------------


def hum(t, freq=120.0, level=1.0):
    """Mains hum (Farnell): two saws a fraction of a hertz apart, clipped, through a ~20 ms comb, slowly wandering."""
    freq = np.broadcast_to(np.asarray(freq, dtype=float), t.shape)
    a = np.clip(pa.saw(freq * 1.002, 40) * 2.2, -.5, .5)
    b = np.clip(pa.saw(freq * 0.998, 40) * 2.2, -.5, .5)
    x = (a + b) * wander(t, 2, .25)
    delay = int(.02 * RATE)
    y = x.copy()
    for _ in range(3):
        y[delay:] = x[delay:] + .2 * lp(y[:-delay], 3000, 1)
    return hp(y, 90, 2) * level


def whine(t, freq, level):
    """A capacitor charging (a flash gun's rising whine): a thin sine with a little second harmonic and tremble."""
    freq = np.broadcast_to(np.asarray(freq, dtype=float), t.shape)
    ph = pa.phase(freq * (1 + .002 * np.sin(2 * np.pi * 31 * t)))
    return (np.sin(ph) + .18 * np.sin(2 * ph) + .06 * np.sin(3 * ph)) * level


# ---------------------------------------------------------------------------------------------------------------
# Lightning: N-wavelets from a crooked channel
# ---------------------------------------------------------------------------------------------------------------


def nwave(width):
    n = max(3, int(width * RATE))
    return np.linspace(1.0, -1.0, n)


def lightning(t, start=0.0, distance=12.0, height=260.0, width=0.004, step=1.5, bends=0.28, clap=1.0, fall=1.0,
              tear=1.0, floor=0.06):
    """The crack, tear and roll of a bolt `distance` metres away whose channel climbs `height` metres.

    The channel is a random walk of `step`-metre pieces. Each piece sends an N-wave toward the listener: its strength
    falls with distance and with how far off side-on the piece is, its length grows with the fourth root of the
    distance, and the air dulls it (a low-pass per distance band). The first arrival is moved to `start`.
    Each wavelet's front is a shock, steeper than any line can draw: a bright click rides on it, strongest on the
    nearest pieces, which is the tearing-canvas sound of a close strike. `fall` above 1 lets far pieces fade faster
    (rain and air), so a long channel's roll dies away.
    """
    r = R()
    pieces = int(height / step)
    direction = np.array([0.0, 0.0, 1.0])
    points = [np.zeros(3)]
    for i in range(pieces):
        turn = r.normal(0, bends, 3)
        if r.random() < .04:
            turn *= 4  # a macro bend: a long side-on stretch gives a clap
        direction = direction + turn
        direction[2] = abs(direction[2]) + .15
        direction /= np.linalg.norm(direction)
        points.append(points[-1] + direction * step)
    points = np.array(points)
    mids = (points[1:] + points[:-1]) / 2
    along = points[1:] - points[:-1]
    listener = np.array([distance, 0.0, 1.6])
    sight = listener - mids
    reach = np.linalg.norm(sight, axis=1)
    side_on = np.linalg.norm(np.cross(along / step, sight / reach[:, None]), axis=1)
    strength = (side_on ** 8 + floor) / reach ** fall
    strength *= 1 + clap * (side_on > .97)
    arrival = reach / SPEED_OF_SOUND
    arrival -= arrival.min()
    out = np.zeros(len(t))
    m = int(.003 * RATE)
    front = r.standard_normal(m) * np.exp(-np.arange(m) / (.0007 * RATE))
    front = hp(front, 1200, 2)
    front /= np.max(np.abs(front)) + 1e-9
    edges = np.geomspace(reach.min() * .999, reach.max() * 1.001, 13)
    for lo, hi in zip(edges[:-1], edges[1:]):
        band = (reach >= lo) & (reach < hi)
        if not band.any():
            continue
        mid = np.sqrt(lo * hi)
        impulses = np.zeros(len(t))
        idx = ((start + arrival[band]) * RATE).astype(int)
        ok = idx < len(t)
        np.add.at(impulses, idx[ok], strength[band][ok] * r.uniform(.6, 1.0, ok.sum()))
        if not impulses.any():
            continue
        wave = fftconvolve(impulses, nwave(width * (mid / 10) ** .25))[:len(t)]
        wave += tear * 1.5 * min(1.0, (12 / mid) ** .6) * fftconvolve(impulses, front)[:len(t)]
        cutoff = 19000 * (10 / mid) ** .85
        out += lp(wave, cutoff, 2) if cutoff < 19000 else wave
    return out / (np.max(np.abs(out)) + 1e-9)


def boom(t, start, decay, level=1.0):
    """The deep body under thunder (Farnell): noise, low-passed at 80 Hz, driven and clipped, low-passed again."""
    x = lp(lp(R().standard_normal(len(t)), 80, 2), 80, 2)
    x = np.clip(x / (np.std(x) + 1e-9) * 1.6, -1, 1)
    x = lp(x, 110, 2)
    return x / (np.max(np.abs(x)) + 1e-9) * env(t, .04, decay, start) * level


def outdoors(x, decay=1.2, mix=.35):
    """Open air: a dull tail and a couple of late echoes off far terrain."""
    x = pa.reverb(x, decay, mix, 4500, .03)
    return pa.echoes(x, ((.37, .12), (.81, .07)))


# ---------------------------------------------------------------------------------------------------------------
# The cue palette (generate-power-audio.py's electrokinesis)
# ---------------------------------------------------------------------------------------------------------------


def cues():
    def cast(k):
        t = T(.55)
        lead = place(len(t), [0.0], [1.0], k=k) * 1.6
        burst = arc(t, path(t, [(0, 230 * k), (.16, 150 * k)]), env(t, .003, .06), .004, .17, .18, .12, k=k)
        tail_t, tail_a = snaps(t, 5, .12, .42, .5, .12)
        tail = place(len(t), tail_t, tail_a, .8, .7, k)
        return pa.reverb(lead + burst + tail, .18, .14, 12000)

    def heavy(k):
        t = T(2.4)
        leader = arc(t, path(t, [(0, 260 * k), (.05, 520 * k)]), ramp(t, 0, .05, 2) * .35, 0, .055, .3, .1, k=k)
        crack = lightning(t, .055, 9, 230, .004 * k) * 2.2
        rumble = boom(t, .06, .75, .16)
        after_t, after_a = snaps(t, 14, .1, .7, .5, .25)
        after = place(len(t), after_t, after_a, k=k)
        return outdoors(leader + crack + rumble + after, 1.0, .3)

    def charge(k):
        t = T(1.35)
        up = ramp(t, 0, 1.3, 1.4)
        press = place(len(t), [0.0], [1.0], k=k)
        held = press + arc(t, path(t, [(0, 38 * k), (1.35, 330 * k)]), .35 + .65 * up, 0, None, .3 - .2 * up, .6 - .55 * up,
                   k=k, fry=.2)
        pops_t = pa.poisson(t, 2 + 14 * up, .1)
        pops = place(len(t), pops_t, R().uniform(.6, 1.2, len(pops_t)), k=k)
        sing = whine(t, path(t, [(0, 900 * k), (1.35, 4200 * k)]), up ** 1.5 * .045)
        under = hum(t, 120 * k, .12 * up)
        return pa.reverb(held + pops + sing + under, .3, .2, 10000)

    def impact(k):
        t = T(.45)
        lead = place(len(t), [0.0], [1.0], k=k) * 2.0
        burst = arc(t, 270 * k, env(t, .002, .035), .002, .09, .12, .08, .4, k=k)
        sizzle = plasma(t, 5000, env(t, .004, .1)) * .35
        knock = pa.thump(t, 150 * k, 70 * k, .05, knock=.35) * .45
        return pa.reverb(lead + burst + sizzle + knock, .16, .14, 11000)

    def end(k):
        t = T(.85)
        fade = arc(t, path(t, [(0, 240 * k), (.7, 22 * k)]), env(t, .005, .3), 0, .72, .25, path(t, [(0, .05), (.7, .7)]),
                   k=k)
        sag = hum(t, path(t, [(0, 120 * k), (.7, 60 * k)]), .1) * env(t, .01, .2)
        last = place(len(t), [.55 + R().uniform(0, .12)], [.8], k=k)
        return pa.reverb(fade + sag + last, .3, .2, 9000)

    def strike(k):
        t = T(.28)
        lead = place(len(t), [0.0], [1.0], k=k) * 1.5
        burst = arc(t, 300 * k, env(t, .002, .025), .002, .06, .12, .08, k=k)
        air = pa.sweep(pa.white(len(t)), path(t, [(0, 1400 * k), (.15, 5200 * k)]), .5) * pa.swell(t, .04, .2) * .25
        return lead + burst + air

    def dodge(k):
        t = T(.38)
        ends_ = place(len(t), [0.0, .23 + R().uniform(0, .04)], [1.0, .8], k=k) * 1.3
        streak = arc(t, 420 * k, swell(t, .12, .3) * .45, 0, .3, .2, .15, k=k, fry=.3)
        rush = pa.sweep(pa.white(len(t)), path(t, [(0, 2000 * k), (.14, 9000 * k), (.36, 5000 * k)]), .45)
        return ends_ + streak + rush * swell(t, .1, .34) * .2

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end, strike=strike, dodge=dodge)


# ---------------------------------------------------------------------------------------------------------------
# The power's own events (sounds/electro), in place of the vanilla stand-ins
# ---------------------------------------------------------------------------------------------------------------


def zap(k):
    """A spark jumping: one snap and a short ragged arc (was lightning_bolt.impact pitched to 1.6 to 2.0)."""
    r = R()
    t = T(.4)
    length = r.uniform(.035, .09)
    lead = place(len(t), [0.0], [1.0], k=k) * 1.5
    burst = arc(t, r.uniform(170, 280) * k, env(t, .002, length * .6), .003, length, .18, .12, k=k)
    tail_t, tail_a = snaps(t, int(r.integers(2, 5)), length, .3, .45, .1)
    return pa.reverb(lead + burst + place(len(t), tail_t, tail_a, k=k), .15, .12, 12000)


def bolt(k):
    """A bolt striking close: leader sizzle, the crack, a short tear and roll (was lightning_bolt.impact near 1)."""
    t = T(1.7)
    leader = arc(t, path(t, [(0, 300 * k), (.04, 600 * k)]), ramp(t, 0, .04, 2) * .3, 0, .045, .3, .1, k=k)
    crack = lightning(t, .045, 7 * k, 150, .0035, tear=1.6) * 2.2
    rumble = boom(t, .05, .45, .12)
    after_t, after_a = snaps(t, 10, .08, .5, .45, .2)
    return outdoors(leader + crack + rumble + place(len(t), after_t, after_a), .8, .28)


def thunder(k):
    """A big strike and its thunder rolling away (was lightning_bolt.thunder and trident.thunder)."""
    t = T(4.6)
    crack = lightning(t, .02, 18 * k, 1500, .005, 2.0, .6, 1.5, .7, 1.0, .2) * 2.0
    rumble = boom(t, .1, 1.1, .12)
    return outdoors(crack + rumble, 1.6, .4)


def power_up(k):
    """Power coming on: a contactor clunk, the hum swelling, a charging whine and sparks (was beacon.activate,
    beacon.power_select and respawn_anchor.charge)."""
    t = T(1.25)
    up = ramp(t, 0, 1.0, 1.3)
    clunk = pa.thump(t, 110 * k, 60 * k, .06, knock=.5) * .7 + place(len(t), [0.0], [.7], .6, 1.3, k)
    mains = hum(t, 120 * k, .35 * up) * (1 - ramp(t, 1.05, 1.25))
    sing = whine(t, path(t, [(0, 600 * k), (1.1, 3800 * k)]), .05 * up ** 1.4) * (1 - ramp(t, 1.1, 1.25))
    held = arc(t, path(t, [(0, 60 * k), (1.1, 260 * k)]), .1 + .5 * up, .05, 1.12, .3, path(t, [(0, .8), (1.1, .2)]), k=k)
    ready = place(len(t), [1.1], [1.4], k=k)
    return pa.reverb(clunk + mains + sing + held + ready, .35, .2, 9000)


def power_down(k):
    """Power dying: the hum and whine sag away, the current sputters, a last pop and the clicks of cooling metal
    (was beacon.deactivate and conduit.deactivate)."""
    r = R()
    t = T(1.5)
    down = env(t, .005, .45)
    mains = hum(t, path(t, [(0, 120 * k), (1.0, 45 * k)]), .35) * down
    gate = (np.sin(pa.phase(path(t, [(0, 22), (1.0, 5)]))) > -.2).astype(float)
    sing = whine(t, path(t, [(0, 3600 * k), (.9, 180 * k)]), .045) * down * (.4 + .6 * gate)
    sputter = arc(t, path(t, [(0, 200 * k), (.9, 15 * k)]), down * gate, 0, .95, .3, path(t, [(0, .1), (.9, .75)]), k=k)
    last = place(len(t), [.95 + r.uniform(0, .1)], [1.1], k=k)
    tick_t = np.sort(r.uniform(1.1, 1.45, 3))
    ticks = pa.clicks(t, tick_t, r.uniform(2400, 3600, 3) * k, .006, [.12, .08, .06])
    return pa.reverb(mains + sing + sputter + last + ticks, .35, .2, 8000)


def arc_event(k):
    """A live arc held for a moment, a Jacob's ladder: mains-rate discharges, the hum, the fry, then the arc breaks
    with a pop (was guardian.attack and breeze.shoot as a drawn current)."""
    r = R()
    t = T(.7)
    held = swell(t, .06, .58, 1.0) * (t < .58)
    burn = arc(t, 120 * k * (1 + .04 * np.sin(2 * np.pi * r.uniform(3, 6) * t)), held, 0, .58, .08, .03, .5, .9, 1.2,
               k, fry=.3)
    mains = hum(t, 120 * k, .18) * held
    pop = place(len(t), [.58], [1.2], k=k)
    return pa.reverb(burn + mains + pop, .2, .16, 11000)


def fry(k):
    """A circuit frying: a hard pop, a sizzle that dies, a few late crackles and a breath of smoke (was
    redstone_torch.burnout and fire.extinguish)."""
    r = R()
    t = T(.6)
    pop = place(len(t), [0.0, .003], [1.0, .6], .8, 1.4, k) * 2.0 + pa.thump(t, 130 * k, 55 * k, .04, knock=.6) * .9
    sizzle = plasma(t, 6000, env(t, .003, .16)) * .3
    late_t, late_a = snaps(t, 6, .05, .45, .5, .15)
    smoke = pa.sweep(pa.white(len(t)), np.full(len(t), 5200.0), .9) * env(t, .08, .18, .1) * .05
    return pa.reverb(pop + sizzle + place(len(t), late_t, late_a, k=k) + smoke, .2, .16, 10000)


EVENTS = {
    # name: (recipe, variants, loudness, subtitle, attenuation distance or None)
    "zap": (zap, 4, .2, "Spark snaps", None),
    "bolt": (bolt, 3, .25, "Lightning cracks", 32),
    "thunder": (thunder, 2, .26, "Thunder rolls", 64),
    "power_up": (power_up, 2, .19, "Power hums up", None),
    "power_down": (power_down, 2, .17, "Power dies", None),
    "arc": (arc_event, 3, .19, "Electric arc buzzes", None),
    "fry": (fry, 3, .18, "Circuit fries", None),
}
PITCH = (1.0, .94, 1.065, .97)


def build():
    OUT.mkdir(parents=True, exist_ok=True)
    for name, (make, variants, loud, _, _) in EVENTS.items():
        for v in range(variants):
            pa.rng = np.random.default_rng(pa.seed("electro", name, str(v)))
            samples = pa.master(make(PITCH[v]), loud)
            pa.write_ogg(OUT / f"{name}_{v + 1}.ogg", samples)
        print(f"electro {name:10s} {variants}")


def update_sounds_json():
    file = ASSETS / "sounds.json"
    sounds = json.loads(file.read_text(encoding="utf-8"))
    for key in [k for k in sounds if k.startswith("electro.")]:
        del sounds[key]
    for name, (_, variants, _, _, reach) in EVENTS.items():
        files = []
        for v in range(variants):
            entry = {"name": f"heroesevolved:electro/{name}_{v + 1}"}
            if reach:
                entry["attenuation_distance"] = reach
            files.append(entry)
        sounds[f"electro.{name}"] = {"subtitle": f"subtitles.heroesevolved.electro.{name}", "sounds": files}
    file.write_text(json.dumps(sounds, indent=2) + "\n", encoding="utf-8")


def update_lang():
    file = ASSETS / "lang/en_us.json"
    text = file.read_text(encoding="utf-8")
    text = re.sub(r'\n\s*"subtitles\.heroesevolved\.electro\.[^"]+": "[^"]*",?', "", text)
    lines = [f'  "subtitles.heroesevolved.electro.{name}": "{sub}"' for name, (_, _, _, sub, _) in EVENTS.items()]
    body = text.rstrip()
    assert body.endswith("}")
    body = body[:-1].rstrip()
    if not body.endswith(","):
        body += ","
    file.write_text(body + "\n" + ",\n".join(lines) + "\n}\n", encoding="utf-8")


if __name__ == "__main__":
    build()
    update_sounds_json()
    update_lang()
