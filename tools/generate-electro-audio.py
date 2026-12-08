"""Electrokinesis's sounds, modelled on how electricity really makes sound (December 2026).

History, so nobody walks back into either hole:

* **November 2026:** a band-passed saw wave with soft crackle, plus vanilla beacons, respawn anchors and lightning
  pitched to 2.0 in the moves. Heard as "low quality and bad": a synth tone, not electricity.
* **First rebuild (December 2026):** periodic discharge trains at 38 to 300 Hz, each spark with a low-mid "body".
  Heard as "a fart", and rightly: a periodic pulse train at 30 to 300 Hz with its energy at 80 to 1000 Hz *is* how a
  fart is synthesised. It measured 18 to 62% of its energy at 80 Hz to 1 kHz with that band's envelope repeating at
  0.5 to 0.86 (autocorrelation at 30 to 400 Hz lags); the charge even swept 38 to 330 Hz and the release fell 240 to
  22 Hz.

What real electricity is, and what this file now builds (measured by ``FART`` targets in ``check()``):

* **A spark has no body.** It is two to six breakdowns inside about a millisecond, each a jump under 0.2 ms, ringing
  the spark formants (Farnell, *Designing Sound*, Practical 16: about 4.3, 8.3 and 13 kHz, with 1.7 and 2.6 kHz
  added for the crack; his 480 and 720 Hz formants are left out on purpose, they were the fart), all above 900 Hz.
  Weight comes from loudness and brightness, never from low end.
* **Crackle is random and bursty, never in step.** Clusters of one to a dozen snaps inside 2 to 25 ms, the clusters
  at random times (``crackle``). Real arcs, stun guns and short circuits crackle like this.
* **A buzz is bright noise, modulated.** An AC arc (a Jacob's ladder, a welder, a coil) is plasma hiss whose
  intensity pulses with the current, 100 or 120 times a second or faster: ``sizzle`` is noise above 1.1 kHz, with
  a harsh presence near 3.4 kHz, amplitude-modulated by a sharpened rectified sine with a jittered phase. The pitch you
  hear is the modulation; nothing below 1 kHz pulses.
* **A close strike rips.** Thousands of snaps a second for a quarter second, thinning and dulling as the farther
  channel arrives (``tear``), then the thunder roll: N-shaped wavelets from a crooked channel (``lightning``, after
  Ribner and Roy), and only then a low boom.
* **Machines hum smoothly.** A transformer is sines at 120, 240 and 360 Hz (``transformer``), never a clipped saw,
  and only quietly under a power-up or power-down; a capacitor charging is a thin high whine (``whine``).

This file makes the Electrokinesis cue palette for ``generate-power-audio.py`` (which imports ``cues()``) and the
power's own events (``electro.zap``, ``electro.bolt``, ``electro.thunder``, ``electro.power_up``,
``electro.power_down``, ``electro.arc``, ``electro.fry``), which replace the vanilla stand-ins the moves used to play.

    py -3 tools/generate-power-audio.py electrokinesis   # the cue palette (sounds/power/electrokinesis)
    py -3 tools/generate-electro-audio.py                # the events (sounds/electro), sounds.json, subtitles
    py -3 tools/generate-electro-audio.py --check        # measure every file against the targets, write nothing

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


def resonance(x, centre, q):
    half = centre / (2 * q)
    return bp(x, max(centre - half, 20), min(centre + half, RATE * 0.49), 1)


def wander(t, rate, depth):
    """A slowly wandering strength: low-passed noise around 1, squared (Farnell)."""
    raw = lp(R().standard_normal(len(t)), rate, 2)
    raw /= np.std(raw) + 1e-9
    return np.clip(1 + depth * raw, 0.05, None) ** 2


def level_at(t, level):
    return np.broadcast_to(np.asarray(level, dtype=float), t.shape)


# ---------------------------------------------------------------------------------------------------------------
# Sparks and crackle
# ---------------------------------------------------------------------------------------------------------------


def snap_kernel(bright=1.0, k=1.0):
    """One spark: two to six breakdowns inside ~1.3 ms, each an N-jump under 0.2 ms, a breath of hiss, the spark
    formants ringing a millisecond or two, a short chirp falling from 9 to 1.5 kHz. High-passed at 900 Hz."""
    r = R()
    n = int(.014 * RATE)
    u = np.arange(n) / RATE
    out = np.zeros(n)
    for j in range(int(r.integers(2, 7))):
        at = 0 if j == 0 else int(r.uniform(.00005, .0013) * RATE)
        width = max(2, int(r.uniform(.00004, .00016) * RATE))
        seg = np.linspace(1.0, -.7, width)[:n - at]
        out[at:at + len(seg)] += seg * (1.0 if j == 0 else r.uniform(.2, .8) * r.choice((-1.0, 1.0)))
    out += .5 * bp(r.standard_normal(n), 1400, 7000, 2) * np.exp(-u / r.uniform(.0005, .0016))
    noise = r.standard_normal(n)
    for centre, q, gain, decay in ((8280, 5, .35, .0010), (12960, 5, .2 * bright, .0007), (4300, 2.5, .8, .0018),
                                   (2600, 3, .7, .0016), (1700, 3, .55, .0014)):
        ring = resonance(noise, centre * k * r.uniform(.88, 1.12), q) * np.exp(-u / decay)
        out += gain * .5 * ring / (np.max(np.abs(ring)) + 1e-9)
    chirp = np.exp(-u / .004)
    out += .1 * np.sin(2 * np.pi * np.cumsum(1500 + 7500 * chirp) / RATE) * chirp
    out = hp(out, 900, 2)
    return out / (np.max(np.abs(out)) + 1e-9)


def place(length, times, amps, bright=1.0, k=1.0, bank=16):
    """Sparks at the given times (seconds) and strengths, each drawn from a bank of slightly different ones."""
    times = np.asarray(times, dtype=float)
    amps = np.asarray(amps, dtype=float)
    if len(times) == 0:
        return np.zeros(length)
    r = R()
    kernels = [snap_kernel(bright, k) for _ in range(bank)]
    which = r.integers(0, bank, len(times))
    out = np.zeros(length)
    for b in range(bank):
        impulses = np.zeros(length)
        idx = (times[which == b] * RATE).astype(int)
        ok = (idx >= 0) & (idx < length)
        np.add.at(impulses, idx[ok], amps[which == b][ok])
        if impulses.any():
            out += fftconvolve(impulses, kernels[b])[:length]
    return out


def cluster(start, strength, spark_count=(2, 4), spread=.004):
    """The opening of a discharge: a few sparks in a few milliseconds, the first the loudest."""
    r = R()
    m = int(r.integers(spark_count[0], spark_count[1] + 1))
    times = start + np.concatenate([[0.0], np.sort(r.uniform(.0006, spread, m - 1))])
    amps = strength * np.concatenate([[1.0], r.uniform(.35, .75, m - 1)])
    return times, amps


def crackle(t, rate, level=1.0, start=0.0, end=None, size=(1, 9), spread=(.002, .025), bright=1.0, k=1.0):
    """Crackle as it really comes: clusters of 1 to `size` snaps inside 2 to 25 ms, the clusters at random times
    (`rate` clusters a second, a number or one per sample), never in step."""
    r = R()
    level = level_at(t, level)
    seeds = pa.poisson(t, rate, start, end)
    times, amps = [], []
    for s in seeds:
        m = int(r.integers(size[0], size[1] + 1))
        width = r.uniform(*spread)
        offsets = np.sort(np.minimum(r.exponential(width / 3, m), width))
        offsets[0] = 0.0
        loud = np.interp(s, t, level) * r.lognormal(0, .5)
        times.extend(s + offsets)
        amps.extend(loud * np.concatenate([[1.0], r.uniform(.2, .8, m - 1)]))
    return place(len(t), times, amps, bright, k)


def tear(t, start, length=.25, rate=5000.0, level=1.0, k=1.0, dull=2500.0):
    """A close strike's rip: thousands of sparks a second, thinning over `length`, and duller as they go (the
    farther channel's sound arrives later and through more air): tearing canvas, very loud."""
    r = R()
    u = np.maximum(t - start, 0)
    density = rate * np.exp(-u / (length / 3)) * (t >= start)
    times = pa.poisson(t, density, start, start + length * 2)
    amps = level * np.exp(-(times - start) / (length / 2.5)) * r.lognormal(0, .5, len(times))
    x = place(len(t), times, amps, 1.2, k)
    late = ramp(t, start, start + length, 1)
    return x * (1 - late) + lp(x, dull, 2) * late


# ---------------------------------------------------------------------------------------------------------------
# Sizzle, hum and whine
# ---------------------------------------------------------------------------------------------------------------


def sizzle(t, level, mod=120.0, depth=.55, sharp=3.0, opening=1.0):
    """An arc's plasma: noise above 1.1 kHz with a harsh presence near 3.4 kHz, its intensity pulsing `mod` times a
    second (a sharpened rectified sine, phase jittered), flickering. `opening` (0 to 1) brightens it from a 2.2 to
    6 kHz band to a 1.1 to 14 kHz one, as an arc stretches and heats."""
    r = R()
    n = len(t)
    dull = bp(r.standard_normal(n), 1300, 6000, 2)
    bright = lp(bp(r.standard_normal(n), 1100, 14000, 2), 9000, 2)
    presence = resonance(r.standard_normal(n), 3400, 1.2)
    dull /= np.std(dull) + 1e-9
    bright /= np.std(bright) + 1e-9
    presence /= np.std(presence) + 1e-9
    o = level_at(t, opening)
    x = dull * (1 - o) + bright * o + .8 * presence
    mod = level_at(t, mod)
    jitter = lp(r.standard_normal(n), 30, 1)
    jitter *= .35 / (np.std(jitter) + 1e-9)
    am = (1 - depth) + depth * np.abs(np.sin(pa.phase(mod / 2) + jitter)) ** sharp
    return x * am * wander(t, 30, .3) * level_at(t, level) / 1.6


def transformer(t, freq, level):
    """A transformer's hum: smooth sines at the mains harmonics, never a clipped saw. Strong upper harmonics make its
    envelope pulse 120 times a second, which the fart check catches (power_up_2 did): keep them faint and offset."""
    ph = pa.phase(level_at(t, freq))
    x = np.sin(ph) + .3 * np.sin(2 * ph + .7) + .08 * np.sin(3 * ph + 1.9)
    return hp(x, 100, 2) * wander(t, 3, .12) * level_at(t, level)


def whine(t, freq, level):
    """A capacitor charging (a flash gun's rising whine): a thin sine with a little second harmonic and tremble."""
    ph = pa.phase(level_at(t, freq) * (1 + .002 * np.sin(2 * np.pi * 31 * t)))
    return (np.sin(ph) + .18 * np.sin(2 * ph) + .06 * np.sin(3 * ph)) * level_at(t, level)


# ---------------------------------------------------------------------------------------------------------------
# Lightning: N-wavelets from a crooked channel
# ---------------------------------------------------------------------------------------------------------------


def nwave(width):
    n = max(3, int(width * RATE))
    return np.linspace(1.0, -1.0, n)


def lightning(t, start=0.0, distance=12.0, height=260.0, width=0.004, step=1.5, bends=0.28, clap=1.0, fall=1.0,
              front=1.0, floor=0.06):
    """The roll of a bolt `distance` metres away whose channel climbs `height` metres.

    The channel is a random walk of `step`-metre pieces. Each piece sends an N-wave toward the listener: its strength
    falls with distance (`fall`) and with how far off side-on the piece is (80% of the energy leaves within 30 degrees
    of the perpendicular; `floor` keeps a little of the rest), its length grows with the fourth root of the distance,
    and the air dulls it (a low-pass per distance band). Each wavelet's front carries a bright click (`front`),
    strongest on the nearest pieces. The first arrival is moved to `start`.
    """
    r = R()
    pieces = int(height / step)
    direction = np.array([0.0, 0.0, 1.0])
    points = [np.zeros(3)]
    for _ in range(pieces):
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
    click = hp(r.standard_normal(m) * np.exp(-np.arange(m) / (.0007 * RATE)), 1200, 2)
    click /= np.max(np.abs(click)) + 1e-9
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
        wave += front * 1.5 * min(1.0, (12 / mid) ** .6) * fftconvolve(impulses, click)[:len(t)]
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


def close(x, decay=.15, mix=.12):
    """A little air round a spark: short, bright, nothing that smears the snaps."""
    return pa.reverb(x, decay, mix, 12000, .004)


def stutter(t, rate_from, rate_to, until, keep=-.2):
    """A failing current's on-off gate, slowing from `rate_from` to `rate_to` flickers a second."""
    gate = np.sin(pa.phase(path(t, [(0, rate_from), (until, rate_to)])))
    return (gate > keep).astype(float)


# ---------------------------------------------------------------------------------------------------------------
# The cue palette (generate-power-audio.py's electrokinesis)
# ---------------------------------------------------------------------------------------------------------------


def _zap(t, k, length, strength=1.4):
    """A spark jumping from the hand: an opening cluster, a short pulsing sizzle, crackle that thins out."""
    r = R()
    lead_t, lead_a = cluster(0.0, strength)
    lead = place(len(t), lead_t, lead_a, k=k)
    buzz = sizzle(t, env(t, .002, length * .5) * (t < length * 1.6), r.uniform(180, 300) * k, .5, 3, .9) * .7
    crack = crackle(t, 140 * np.exp(-t / (length * 1.2)), np.exp(-t / .12), 0, .4, k=k)
    return lead + buzz + crack


def cues():
    def cast(k):
        t = T(.55)
        return close(_zap(t, k, .1))

    def strike(k):
        t = T(.28)
        hit = _zap(t, k, .035, 1.5)
        air = pa.sweep(pa.white(len(t)), path(t, [(0, 1600 * k), (.15, 6000 * k)]), .5) * swell(t, .04, .2) * .22
        return hit + air

    def impact(k):
        t = T(.45)
        lead_t, lead_a = cluster(0.0, 1.7, (3, 5), .006)
        lead = place(len(t), lead_t, lead_a, k=k)
        rip = tear(t, 0, .07, 3500, .7, k)
        buzz = sizzle(t, env(t, .002, .05), 300 * k, .45) * .5
        burn = sizzle(t, env(t, .01, .14), 0, 0, opening=1) * .25
        return close(lead + rip + buzz + burn, .16, .14)

    def dodge(k):
        t = T(.38)
        r = R()
        a_t, a_a = cluster(0.0, 1.3)
        b_t, b_a = cluster(.23 + r.uniform(0, .04), .9)
        ends_ = place(len(t), np.concatenate([a_t, b_t]), np.concatenate([a_a, b_a]), k=k)
        streak = sizzle(t, swell(t, .12, .3) * .6, 420 * k, .35, opening=swell(t, .12, .3))
        rush = pa.sweep(pa.white(len(t)), path(t, [(0, 2200 * k), (.14, 9500 * k), (.36, 5500 * k)]), .45)
        crack = crackle(t, 70 * swell(t, .12, .3), 1, 0, .3, k=k)
        return ends_ + streak + crack + rush * swell(t, .1, .34) * .22

    def charge(k):
        t = T(1.35)
        up = ramp(t, 0, 1.3, 1.4)
        press_t, press_a = cluster(0.0, 1.0)
        press = place(len(t), press_t, press_a, k=k)
        buzz = sizzle(t, .25 + .75 * up, path(t, [(0, 50 * k), (1.35, 240 * k)]), .7 - .3 * up, 3, up) * .7
        crack = crackle(t, 6 + 60 * up, .4 + .6 * up, k=k)
        sing = whine(t, path(t, [(0, 1800 * k), (1.35, 7500 * k)]), up ** 1.5 * .05)
        return close(press + buzz + crack + sing, .3, .2)

    def end(k):
        t = T(.85)
        r = R()
        fading = env(t, .005, .3) * stutter(t, 30, 7, .7)
        buzz = sizzle(t, fading, path(t, [(0, 240 * k), (.7, 60 * k)]), .6) * .7
        crack = crackle(t, 50 * np.exp(-t / .2), 1, 0, .7, k=k)
        sing = whine(t, path(t, [(0, 6500 * k), (.7, 1600 * k)]), .035 * env(t, .005, .3))
        last_t, last_a = cluster(.5 + r.uniform(0, .12), .8)
        return close(buzz + crack + sing + place(len(t), last_t, last_a, k=k), .3, .2)

    def heavy(k):
        t = T(2.4)
        leader = sizzle(t, ramp(t, 0, .05, 2) * (t < .06) * .5, 600, .3) + crackle(t, 400 * (t < .055), .6, k=k)
        rip = tear(t, .055, .3, 6000, 1.0, k) * 1.3
        roll = lightning(t, .055, 9, 230, .004 * k) * 2.4
        rumble = boom(t, .06, .75, .7)
        after = crackle(t, 25 * np.exp(-np.maximum(t - .1, 0) / .4) * (t > .1), .5, k=k)
        return outdoors(leader + rip + roll + rumble + after, 1.0, .3)

    return dict(cast=cast, heavy=heavy, charge=charge, impact=impact, end=end, strike=strike, dodge=dodge)


# ---------------------------------------------------------------------------------------------------------------
# The power's own events (sounds/electro), in place of the vanilla stand-ins
# ---------------------------------------------------------------------------------------------------------------


def zap(k):
    """A spark jumping: an opening cluster, a short pulsing sizzle, crackle (was lightning_bolt.impact at 1.6 to 2)."""
    t = T(.4)
    return close(_zap(t, k, R().uniform(.04, .1)))


def bolt(k):
    """A bolt striking close: the leader's sizzle, the rip, the roll (was lightning_bolt.impact near pitch 1)."""
    t = T(1.7)
    leader = sizzle(t, ramp(t, 0, .04, 2) * (t < .05) * .5, 700, .3) + crackle(t, 500 * (t < .045), .6, k=k)
    rip = tear(t, .045, .22, 7000, 1.0, k) * 1.3
    roll = lightning(t, .045, 7 * k, 150, .0035) * 2.4
    rumble = boom(t, .05, .45, .6)
    after = crackle(t, 20 * np.exp(-np.maximum(t - .08, 0) / .3) * (t > .08), .45, k=k)
    return outdoors(leader + rip + roll + rumble + after, .8, .28)


def thunder(k):
    """A big strike and its thunder rolling away (was lightning_bolt.thunder and trident.thunder)."""
    t = T(4.6)
    rip = lp(tear(t, .02, .35, 4000, .9, k, 1800), 4500, 2) * .8
    roll = lightning(t, .02, 18 * k, 1500, .005, 2.0, .6, 1.5, .7, 1.0, .2) * 1.6
    rumble = boom(t, .1, 1.1, .3)
    return outdoors(rip + roll + rumble, 1.6, .4)


def power_up(k):
    """Power coming on: a contactor's clack with its spark, a transformer's hum swelling under a charging whine,
    the arc sizzling up, and a bright snap as it is ready (was beacon.activate, beacon.power_select and
    respawn_anchor.charge)."""
    t = T(1.25)
    up = ramp(t, 0, 1.0, 1.3)
    on = 1 - ramp(t, 1.05, 1.2)
    clack = pa.clicks(t, [0.0, .004], [2300 * k, 3100 * k], .008, [1.0, .6]) * .5
    contact = place(len(t), [.001], [.6], k=k)
    hum = transformer(t, 120 * k, .06 * up) * on
    sing = whine(t, path(t, [(0, 900 * k), (1.1, 6500 * k)]), .05 * up ** 1.4) * on
    buzz = sizzle(t, (.1 + .6 * up) * (t < 1.12), 120 * k, .6, 3, up) * .6
    crack = crackle(t, 4 + 40 * up, .5 + .5 * up, 0, 1.1, k=k)
    ready_t, ready_a = cluster(1.1, 1.3)
    return close(clack + contact + hum + sing + buzz + crack + place(len(t), ready_t, ready_a, k=k), .35, .2)


def power_down(k):
    """Power dying: the hum sags, the whine falls, the current stutters out, a last pop and the ticks of cooling metal
    (was beacon.deactivate and conduit.deactivate)."""
    r = R()
    t = T(1.5)
    down = env(t, .005, .45)
    gate = stutter(t, 22, 5, 1.0)
    hum = transformer(t, path(t, [(0, 120 * k), (1.0, 50 * k)]), .06) * down
    sing = whine(t, path(t, [(0, 6500 * k), (.9, 700 * k)]), .045) * down * (.4 + .6 * gate)
    buzz = sizzle(t, down * gate * .6, path(t, [(0, 120 * k), (1.0, 40 * k)]), .7)
    crack = crackle(t, 40 * down, down, 0, 1.0, k=k)
    last_t, last_a = cluster(.95 + r.uniform(0, .1), 1.0)
    tick_t = np.sort(r.uniform(1.1, 1.45, 3))
    ticks = pa.clicks(t, tick_t, r.uniform(2400, 3600, 3) * k, .006, [.12, .08, .06])
    return close(hum + sing + buzz + crack + place(len(t), last_t, last_a, k=k) + ticks, .35, .2)


def arc_event(k):
    """A live arc held a moment, a Jacob's ladder: plasma sizzle pulsing 120 times a second and brightening as it
    climbs, crackle on top, a faint transformer hum, then the arc breaks with a pop (was guardian.attack and
    respawn_anchor.charge as a drawn current)."""
    r = R()
    t = T(.7)
    held = swell(t, .06, .58, 1.0) * (t < .58)
    buzz = sizzle(t, held, 120 * k * (1 + .03 * np.sin(2 * np.pi * r.uniform(3, 6) * t)), .7, 4, ramp(t, 0, .5)) * .8
    crack = crackle(t, 30 * held, held, 0, .58, k=k)
    hum = transformer(t, 120 * k, .05) * held
    pop_t, pop_a = cluster(.58, 1.2)
    return close(buzz + crack + hum + place(len(t), pop_t, pop_a, k=k), .2, .16)


def fry(k):
    """A circuit frying: a hard pop and a rip, a sizzle that dies, a few late crackles and a breath of smoke (was
    redstone_torch.burnout and fire.extinguish)."""
    t = T(.6)
    pop_t, pop_a = cluster(0.0, 2.0, (3, 5), .005)
    pop = place(len(t), pop_t, pop_a, k=k)
    rip = tear(t, 0, .05, 3000, .7, k)
    burn = sizzle(t, env(t, .003, .16), 0, 0, opening=1) * .45
    late = crackle(t, 30 * np.exp(-t / .15), 1, .04, .5, k=k)
    smoke = pa.sweep(pa.white(len(t)), np.full(len(t), 5200.0), .9) * env(t, .08, .18, .1) * .05
    return close(pop + rip + burn + late + smoke, .2, .16)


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

# The fart check: share of energy at 80 Hz to 1 kHz, and how strongly that band's envelope repeats at 30 to 400
# pulses a second. Lightning may be low (its boom and roll are low), but never pulsing like a buzz.
FART = {"default": (8.0, .35), "lightning": (60.0, .45)}  # a roll is clustered N-waves
# Not hiss either: a spark's harshness sits at 2 to 6 kHz. The first rebuild of this rebuild measured 9 kHz centroids
# with half the energy above 8 kHz (a spray, not a zap); real stun guns and coils peak near 3 to 5 kHz.
CENTROID = {"default": (2500, 6500), "lightning": (700, 4500)}
LIGHTNING = {"heavy", "bolt", "thunder"}


def fartiness(x):
    """Share of energy at 80 Hz to 1 kHz, and how periodic that band's envelope is at 30 to 400 pulses a second (the
    rise of its autocorrelation after a dip: a smooth or random envelope never rises again, a buzz does)."""
    from scipy.signal import butter, sosfilt
    spec = np.abs(np.fft.rfft(x)) ** 2
    f = np.fft.rfftfreq(len(x), 1 / RATE)
    low = spec[(f >= 80) & (f < 1000)].sum() / (spec.sum() + 1e-12) * 100
    band = sosfilt(butter(4, [80, 1000], "bandpass", fs=RATE, output="sos"), x)
    e = sosfilt(butter(2, 600, fs=RATE, output="sos"), np.abs(band))[:RATE]
    e = e - np.mean(e)
    spectrum = np.fft.rfft(e, 2 * len(e))
    ac = np.fft.irfft(spectrum * np.conj(spectrum))[:len(e)]
    ac /= ac[0] + 1e-12
    lo, hi = RATE // 400, RATE // 30
    seg = ac[lo // 2:hi]
    rise = seg - np.minimum.accumulate(seg)
    return low, float(np.max(rise[lo - lo // 2:]))


def centroid(x):
    spec = np.abs(np.fft.rfft(x)) ** 2
    f = np.fft.rfftfreq(len(x), 1 / RATE)
    return float((spec * f).sum() / (spec.sum() + 1e-12))


def check():
    """Measure every file: not a fart (little 80 Hz to 1 kHz, and that band never pulsing like a buzz when it holds
    anything), not a hiss (a centroid where real electricity's harshness is), and no clipping after encoding."""
    failed = 0
    files = sorted((ASSETS / "sounds/power/electrokinesis").glob("*.ogg")) + sorted(OUT.glob("*.ogg"))
    for file in files:
        x, _ = pa.sf.read(file)
        low, pulse = fartiness(x)
        name = file.stem.rsplit("_", 1)[0]
        kind = "lightning" if name in LIGHTNING else "default"
        limit_low, limit_pulse = FART[kind]
        lo, hi = CENTROID[kind]
        c = centroid(x)
        peak = float(np.max(np.abs(x)))
        bad = low > limit_low or (low > 5 and pulse > limit_pulse) or not lo <= c <= hi or peak > .97
        failed += bad
        print(f"{'FAIL' if bad else 'ok  '} {file.parent.name:15s} {file.stem:14s} 80-1k {low:5.1f}% (<{limit_low:.0f})"
              f"  pulse {pulse:4.2f} (<{limit_pulse} if over 5%)  centroid {c:5.0f} ({lo}-{hi})  peak {peak:4.2f}")
    return failed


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
    if "--check" in sys.argv:
        sys.exit(1 if check() else 0)
    build()
    update_sounds_json()
    update_lang()
    sys.exit(1 if check() else 0)
