"""Draws the Red Signal Lamp (item/RedSignalLampItem), Redshift's relic: the lamp Hugh was carrying when the 9:14 was held.

    python3 tools/generate-red-signal-lamp.py [--sheet out.png]

Writes item/red_signal_lamp_0 (as it always is: lit, and low) and _1 (all the way up, while it holds something), and
models/item/red_signal_lamp.json, which picks one by the "held" property (client/DungeonClient). It stands with its bail up, 14 high. Our own
design (tools/effect-sketches/signalman.js, lampOf): a brass foot, a red glass with the flame in it, a wire cage round that, a vented brass cap,
and the wire it hangs by.
"""
import math
import sys

from relic_boxes import ASSETS, disc, mix, model, noise, paint, picture, sheet_of, solid, tone, write

PER = 8
BRASS_D, BRASS, BRASS_L, DARK = (120, 80, 32), (196, 144, 64), (244, 210, 130), (52, 32, 16)
IRON_D, IRON, IRON_L = (38, 38, 42), (74, 74, 80), (128, 128, 136)
GLASS_D, GLASS, GLASS_L = (96, 14, 8), (214, 42, 24), (255, 120, 84)
FLAME, CORE = (255, 196, 96), (255, 246, 214)
C = 8.0
FOOT, GLASS_LO, GLASS_HI, CAP = 1.0, 3.1, 8.5, 9.3


def worn(c, p, k=12):
    return tone(c, k * (noise(p.i, p.j, len(p.face)) - .5))


def round_brass(p):
    """A turned rim: light along the top of it, and it has been knocked about."""
    c = mix(BRASS_L, BRASS_D, p.b * .9)
    if noise(p.i * 3, p.j, 2) > .93:
        c = mix(c, DARK, .45)
    return worn(c, p)


def plate(p):
    r, a = math.hypot(p.x - C, p.z - C), math.atan2(p.z - C, p.x - C)
    c = mix(BRASS_D, BRASS_L, .45 + .3 * math.cos(2 * (a - .8)) + .1 * math.cos(a - .8))
    return worn(mix(c, DARK, .4) if r > 3.2 else c, p)


def vented(p):
    """The cap's chimney: slots, and soot over them."""
    c = mix(BRASS_L, BRASS_D, .3 + .5 * p.b)
    return mix(DARK, FLAME, .12) if p.i % 4 in (1, 2) and .3 < p.b < .75 else worn(c, p)


def glass(k):
    def on(p):
        up = (p.y - GLASS_LO) / (GLASS_HI - GLASS_LO)
        c = mix(GLASS, GLASS_D, .7 * abs(up - .42) * 1.6)
        c = mix(c, GLASS_L, (.35 + .4 * k) * max(0, 1 - abs(up - .42) * 2.4))
        if p.a < .2 and .2 < up < .9:
            c = mix(c, (255, 226, 214), .45)
        return (*c, 188 + 34 * k)
    return on


def flame(k):
    def on(p):
        up = (p.y - GLASS_LO) / (GLASS_HI - GLASS_LO)
        return mix(mix(CORE, FLAME, min(1, up * 1.6)), (255, 90, 40), max(0, up - .5) * (1.6 - k))
    return on


def wire(p):
    return worn(mix(IRON_L, IRON_D, p.a if p.w > 1 else .4), p, 16)


def boxes(k):
    out = disc("foot", (C, C), 3.5, FOOT, FOOT + 1.2, "y", plate, plate, round_brass)
    out += disc("step", (C, C), 2.8, FOOT + 1.2, GLASS_LO, "y", plate, None, round_brass)
    high = 2.2 + 1.5 * k
    out.append(solid("wick", (C - .4, GLASS_LO, C - .4), (C + .4, GLASS_LO + .8, C + .4), lambda p: DARK))
    out.append(solid("flame", (C - .55 - .2 * k, GLASS_LO + .7, C - .55 - .2 * k), (C + .55 + .2 * k, GLASS_LO + .7 + high, C + .55 + .2 * k), flame(k), glow=15))
    out.append(solid("flame's tip", (C - .28, GLASS_LO + .7 + high, C - .28), (C + .28, GLASS_LO + 1.5 + high, C + .28), flame(k), glow=15))
    out += disc("glass", (C, C), 2.05, GLASS_LO, GLASS_HI, "y", None, None, glass(k), glow=12 + int(3 * k))
    for turn in (0, 45):                                                       # eight wires up it, and two round
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            x, z = C + 2.72 * dx, C + 2.72 * dz
            out.append(solid("wire", (x - .17, GLASS_LO, z - .17), (x + .17, GLASS_HI, z + .17), wire, ("up", "down"), turn=("y", 45, (C, C, C)) if turn else None))
    for y in (4.7, 6.7):
        out += disc("hoop", (C, C), 2.95, y, y + .3, "y", wire, wire, wire, 2.62, wire)
    out += disc("cap", (C, C), 3.2, GLASS_HI, CAP, "y", plate, plate, round_brass)
    out += disc("chimney", (C, C), 2.1, CAP, CAP + 1.3, "y", None, None, vented)
    out += disc("lid", (C, C), 2.45, CAP + 1.3, CAP + 1.75, "y", plate, plate, round_brass)
    out += disc("knob", (C, C), .7, CAP + 1.75, CAP + 2.2, "y", plate, None, round_brass)
    for s in (-1, 1):                                                          # the bail, from two lugs on the cap
        x = lambda a, b: (C + s * a, C + s * b) if s > 0 else (C - b, C - a)
        lo, hi = x(3.0, 3.5)
        out.append(solid("lug", (lo, GLASS_HI - .1, C - .5), (hi, CAP + .2, C + .5), round_brass))
        lo, hi = x(3.1, 3.4)
        out.append(solid("bail", (lo, CAP, C - .16), (hi, 13.6, C + .16), wire))
        lo, hi = x(1.0, 3.4)
        out.append(solid("bail's shoulder", (lo, 13.6, C - .16), (hi, 13.9, C + .16), wire))
    out.append(solid("bail's grip", (C - 1.1, 13.45, C - .32), (C + 1.1, 14.05, C + .32), lambda p: worn(mix((96, 58, 32), (58, 34, 20), p.b), p, 20)))
    return out


DISPLAY = {
    # Carried by its bail, hanging from the hand.
    "thirdperson_righthand": ((-90, 0, 0), (0, -5.2, -1.2), .6), "thirdperson_lefthand": ((-90, 0, 0), (0, -5.2, -1.2), .6),
    "firstperson_righthand": ((0, -20, 0), (-1.5, .6, 0), .62), "firstperson_lefthand": ((0, -20, 0), (-1.5, .6, 0), .62),
    "gui": ((18, -35, 0), (0, .3, 0), 1.06), "ground": ((0, 0, 0), (0, 2, 0), .55), "fixed": ((0, 180, 0), (0, 0, 0), 1), "head": ((0, 0, 0), (0, 14, 0), 1),
}


def main():
    every = [boxes(k) for k in (0, 1)]
    sheets = [paint(b, PER) for b in every]
    if "--sheet" in sys.argv:
        shots = [picture(b, s, DISPLAY["gui"]) for b, s in zip(every, sheets)]
        shots += [picture(every[0], sheets[0], ((0, 0, 0), (0, 0, 0), 1)), picture(every[1], sheets[1], ((55, 30, 0), (0, 0, 0), 1))]
        sheet_of(shots).save(sys.argv[sys.argv.index("--sheet") + 1])
        return
    models = ASSETS / "models/item"
    for i, (b, s) in enumerate(zip(every, sheets)):
        name = "red_signal_lamp_%d" % i
        s.save(ASSETS / ("textures/item/%s.png" % name))
        write(models / (name + ".json"), model(b, name, DISPLAY, "Heroes Evolved: the Red Signal Lamp, our own design, written by tools/generate-red-signal-lamp.py with its texture.", True))
    write(models / "red_signal_lamp.json", {"parent": "heroesevolved:item/red_signal_lamp_0", "overrides": [{"predicate": {"heroesevolved:held": 1}, "model": "heroesevolved:item/red_signal_lamp_1"}]})
    print("wrote the Red Signal Lamp: %d boxes, a %d texture, 2 models" % (len(every[0]), sheets[0].width))


main()
