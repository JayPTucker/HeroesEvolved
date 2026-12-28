"""Draws the Lighthouse Lens (item/LighthouseLensItem), Sunborn's relic: the bullseye out of the middle of the keeper's lamp.

    py -3 tools/generate-lighthouse-lens.py [--sheet out.png]

Writes four textures and four models, from no daylight in it to full (item/lighthouse_lens_N), and models/item/lighthouse_lens.json,
which picks one by the "light" property (client/DungeonClient). It stands, facing south (+z), 13 across and thick in the middle. Our own
design: rings of thick glass, each standing further out than the one round it, in a brass hoop with the two lugs it hung by; the same
brass, glass and warm white as the lens in his lamp room (client/effects/setpiece/KeeperArt). With daylight in it the glass shines by itself.
"""
import math
import sys

from relic_boxes import ASSETS, disc, mix, model, noise, paint, picture, sheet_of, solid, tone, write

LEVELS, PER = 4, 8
BRASS_D, BRASS, BRASS_L, DARK = (128, 88, 34), (206, 156, 70), (250, 220, 142), (64, 40, 18)
GLASS_D, GLASS, GLASS_L, GLINT = (38, 92, 100), (92, 160, 160), (176, 226, 218), (240, 255, 251)
GOLD, WARM, LIGHT = (240, 160, 50), (255, 214, 128), (255, 250, 226)
C = 8.0
HOOP, OPEN = 6.3, 5.35
# Each ring of glass: how far out it goes, how far in the next one starts, half its thickness.
RINGS = ((OPEN, 4.1, .55), (4.1, 2.75, 1.0), (2.75, 1.45, 1.45), (1.45, 0, 1.85))


def brass(p):
    c = mix(BRASS, BRASS_L, .7) if p.i == 0 or p.j == 0 else BRASS_D if p.i == p.w - 1 or p.j == p.h - 1 else BRASS
    return tone(c, 10 * (noise(p.i, p.j) - .5))


def polished(p):
    a, r = math.atan2(p.y - C, p.x - C), math.hypot(p.x - C, p.y - C)
    c = mix(BRASS_D, BRASS_L, .5 + .34 * math.cos(2 * (a - 2.2)) + .16 * math.cos(a - 2.2))
    if abs(r - (HOOP + OPEN) / 2) < .2 and min((a / math.tau * 12) % 1, 1 - (a / math.tau * 12) % 1) < .07:      # a dozen screws
        return DARK
    return mix(c, DARK, .45) if r > HOOP - .12 or r < OPEN + .1 else c


def rim(p):
    """The hoop's edge, lighter along the middle of it."""
    across = abs(p.z - C) / 1.05
    return tone(mix(BRASS_L, BRASS_D, .25 + .6 * across), 8 * (noise(p.i, p.j) - .5))


def glass(k, ring):
    """One ring's face: thick glass, bright where it bends the light, dark where it steps down to the next."""
    out, start, _ = RINGS[ring]

    def on(p):
        dx, dy = p.x - C, p.y - C
        r, a = math.hypot(dx, dy), math.atan2(dy, dx)
        t = (r - start) / (out - start)
        lit = .5 + .5 * math.cos(a - 2.2)
        c = mix(GLASS_D, GLASS_L, .25 + .5 * lit * (1 - .6 * t) + .25 * (1 - t))
        if t > .82:
            c = mix(c, GLASS_D, .6)
        elif start and t < .14:
            c = mix(c, GLINT, .35 + .4 * lit)
        warm = mix(LIGHT, mix(WARM, GOLD, min(1, r / OPEN)), min(1, r / 3.2))
        c = mix(c, warm, k * (.96 - .2 * t))
        if abs(a - 2.2) < .32 and .25 < t < .55 or ring == 3 and math.hypot(dx + .5, dy - .55) < .32:
            c = mix(c, GLINT, .75)
        return (*c, 205 + 40 * k)
    return on


def step(k, ring):
    def on(p):
        c = mix(GLASS_D, GLASS, .6 * p.b if p.face in ("up", "down") else .6 * p.a)
        return (*mix(c, mix(GOLD, WARM, .4 + .2 * (3 - ring)), k * .9), 220 + 30 * k)
    return on


def boxes(level):
    # It fills from the middle out: the eye, then the two rings round it, then all of it.
    full = [level >= first for first in (3, 2, 2, 1)]
    out = disc("hoop", (C, C), HOOP, C - 1.05, C + 1.05, "z", polished, polished, rim, OPEN, rim)
    out += disc("bead", (C, C), HOOP + .22, C - .4, C + .4, "z", polished, polished, rim, HOOP - .3)
    for sign, name in ((1, "top"), (-1, "foot")):
        y = lambda *v: tuple(sorted(C + sign * q for q in v))
        for part, x, ys, z in (("neck", 1.0, y(HOOP - .2, HOOP + .75), .7), ("left", None, None, .5)):
            if x:
                out.append(solid("lug, %s %s" % (name, part), (C - x, ys[0], C - z), (C + x, ys[1], C + z), brass))
        a, b = y(HOOP + .75, HOOP + 1.45), y(HOOP + 1.45, HOOP + 1.9)
        out.append(solid("lug, %s left" % name, (C - 1.0, a[0], C - .45), (C - .5, a[1], C + .45), brass))
        out.append(solid("lug, %s right" % name, (C + .5, a[0], C - .45), (C + 1.0, a[1], C + .45), brass))
        out.append(solid("lug, %s end" % name, (C - 1.0, b[0], C - .45), (C + 1.0, b[1], C + .45), brass))
    for i, (r, _, thick) in enumerate(RINGS):
        out += disc("glass %d" % i, (C, C), r, C - thick, C + thick, "z", glass(full[i], i), glass(full[i], i), step(full[i], i) if i else None, glow=15 if full[i] else 0)
    return out


DISPLAY = {
    # Held out by its rim, facing ahead.
    "thirdperson_righthand": ((-80, 0, 0), (0, 2.6, 1.6), .62), "thirdperson_lefthand": ((-80, 0, 0), (0, 2.6, 1.6), .62),
    "firstperson_righthand": ((4, -22, 0), (-2.4, 3.9, 0), .54), "firstperson_lefthand": ((4, -22, 0), (-2.4, 3.9, 0), .54),
    "gui": ((14, -28, 0), (0, 0, 0), .98), "ground": ((0, 0, 0), (0, 2.5, 0), .55), "fixed": ((0, 180, 0), (0, 0, 0), 1),
}


def main():
    every = [boxes(i) for i in range(LEVELS)]
    sheets = [paint(b, PER) for b in every]
    if "--sheet" in sys.argv:
        shots = [picture(b, s, DISPLAY["gui"]) for b, s in zip(every, sheets)]
        shots += [picture(every[0], sheets[0], ((0, -75, 0), (0, 0, 0), 1)), picture(every[2], sheets[2], ((-20, 150, 0), (0, 0, 0), 1))]
        sheet_of(shots).save(sys.argv[sys.argv.index("--sheet") + 1])
        return
    models, overrides = ASSETS / "models/item", []
    for i in range(LEVELS):
        name = "lighthouse_lens_%d" % i
        sheets[i].save(ASSETS / ("textures/item/%s.png" % name))
        write(models / (name + ".json"), model(every[i], name, DISPLAY, "Heroes Evolved: the Lighthouse Lens, our own design, written by tools/generate-lighthouse-lens.py with its texture.", True))
        if i:
            overrides.append({"predicate": {"heroesevolved:light": round(i / (LEVELS - 1) - .01 if i == LEVELS - 1 else i / LEVELS, 3)}, "model": "heroesevolved:item/" + name})
    write(models / "lighthouse_lens.json", {"parent": "heroesevolved:item/lighthouse_lens_0", "overrides": overrides})
    print("wrote the Lighthouse Lens: %d boxes, a %d texture, %d models" % (len(every[0]), sheets[0].width, LEVELS))


main()
