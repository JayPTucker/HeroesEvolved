"""Draws the Haitian's necklace (item/HaitianNecklaceItem; from the user's reference photo, December 2026): an off-white
pendant in the shape of the mark on Hiro's sword (hiro_mark.py), carved out of bone and rounded, hung from a small silver ring on a brown suede cord.

    py -3 tools/generate-haitian-necklace.py [--sheet out.png]

Writes textures/item/haitian_necklace.png and two models: models/item/haitian_necklace.json, the item, its cord in a loop, and
haitian_necklace_worn.json, what client/NecklaceLayer hangs on the chest: 16 of its units are the chest's 8 pixels, its top the collar, and
the cord comes down from both sides of the neck to the ring.
"""
import math
import sys

import hiro_mark
from relic_boxes import ASSETS, Box, disc, mix, model, noise, paint, picture, sheet_of, tone, write

PER = 8
CORD_D, CORD, CORD_L = (78, 52, 34), (122, 86, 58), (164, 124, 88)
RING_D, RING, RING_L = (104, 107, 116), (176, 179, 188), (238, 240, 246)
BONE_D, BONE, BONE_L, WORN = (158, 146, 120), (222, 214, 192), (250, 246, 235), (120, 104, 78)
C = 8.0
TALL, ROW = 11.2, .15                           # the pendant, and how finely it is cut into boxes: everything about it is for this size
ASIDE = -.5                                     # it hangs by the top of its upper bend, which is off its middle
ON = .5                                         # and on a chest it is this much of that (the user, December 28, 2026: "half the size")


def inside(x, y):
    """How far inside the pendant a point is, up to where the bevel ends (less than nothing outside it): x from the ring, y from its top."""
    there = lambda more: hiro_mark.on((x - ASIDE) / TALL, y / TALL + 1, more / TALL)
    if not there(PLUMP):
        return -.1
    return next((PLUMP - m for m in (-.12, -.06, 0) if there(m)), 0)


PLUMP = .03                                     # a hair thicker than it is drawn, or it is wire on a chest


def bone(top, size):
    def on(p):
        x, y = (p.x - C) / size, (p.y - top) / size
        d = inside(x, y)
        lit = (inside(x + .13, y - .13) - inside(x - .13, y + .13)) * 5     # which way the surface leans
        c = mix(BONE, BONE_L if lit > 0 else BONE_D, min(1, abs(lit)))
        if p.face not in ("north", "south"):
            c = mix(BONE, BONE_D, .35)
        c = tone(c, 9 * (noise(int(x * 5), int(y * 2)) - .5))
        return mix(c, WORN, .55 * noise(p.i, p.j, 3)) if d < .04 and noise(p.i, p.j, 7) > .75 else c
    return on


def pendant(top, size=1):
    """The S in rows of small boxes, thicker in the middle of the stroke than at its edge."""
    boxes, painter = [], bone(top, size)
    for deep, thick in ((-.01, .3), (.09, .46)):
        y = -TALL - ROW
        while y < ROW:
            x, run = -2.4, None
            while x < 2.4:
                on = inside(x + ROW / 2, y + ROW / 2) > deep
                if on and run is None:
                    run = x
                if not on and run is not None or x + ROW >= 2.4 and run is not None:
                    boxes.append(Box("pendant", (C + run * size, top + y * size, C - thick * size), (C + x * size, top + (y + ROW) * size, C + thick * size), {f: painter for f in ("north", "south", "east", "west", "up", "down")}))
                    run = None
                x += ROW
            y += ROW
    return merged(boxes)


def merged(boxes):
    """Rows that are the same width, one over the other, are one box."""
    out = []
    for b in boxes:
        last = next((o for o in out if o.lo[0] == b.lo[0] and o.hi[0] == b.hi[0] and o.lo[2] == b.lo[2] and abs(o.hi[1] - b.lo[1]) < 1e-6), None)
        if last:
            last.hi = (last.hi[0], b.hi[1], last.hi[2])
        else:
            out.append(b)
    return out


def suede(p):
    return tone(mix(CORD_L, CORD_D, .3 + .4 * abs(p.b - .35) + .3 * (p.face == "down")), 22 * (noise(p.i, p.j) - .5))


def silver(p):
    return mix(RING_L, RING_D, min(1, p.a * .7 + p.b * .7))


def ring(y, size=1):
    return disc("ring", (C, y), 1.05 * size, C - .3 * size, C + .3 * size, "z", silver, silver, silver, .62 * size, silver)


def strand(x, y, long, angle, z=C, wide=.36 * ON, deep=.3 * ON):
    """A length of cord from (x, y), going down to the right at {@code angle}."""
    a = math.radians(angle)
    mx, my = x + math.cos(a) * long / 2, y + math.sin(a) * long / 2
    return Box("cord", (mx - long / 2, my - wide, z - deep), (mx + long / 2, my + wide, z + deep), {f: suede for f in ("north", "south", "up", "down", "east", "west")}, turn=("z", angle, (mx, my, z)))


def item():
    return disc("cord", (C, 12.0), 2.8, C - .3, C + .3, "z", suede, suede, suede, 2.15, suede) + ring(8.75) + pendant(8.0)


def worn():
    boxes = ring(13.0, ON) + pendant(12.6, ON)
    x, y = 2.1, 16.5                            # the collar; then steeper, then flatter, into the ring
    for long, angle in ((3.3, -45), (3.7, -22.5)):
        a = strand(x, y, long + .12, angle)
        boxes.append(a)
        left = Box("cord", (16 - a.hi[0], a.lo[1], a.lo[2]), (16 - a.lo[0], a.hi[1], a.hi[2]), dict(a.faces), turn=("z", -angle, (16 - a.turn[2][0], a.turn[2][1], C)))
        boxes.append(left)
        x, y = x + math.cos(math.radians(angle)) * long, y + math.sin(math.radians(angle)) * long
    return boxes


DISPLAY = {
    # It hangs from the fist by its cord.
    "thirdperson_righthand": ((74, 180, 0), (0, 2.75, -2.6), .32), "thirdperson_lefthand": ((74, 180, 0), (0, 2.75, -2.6), .32),
    "firstperson_righthand": ((0, -24, 0), (-2.6, 7.2, 0), .28), "firstperson_lefthand": ((0, -24, 0), (-2.6, 7.2, 0), .28),
    "gui": ((8, -26, 0), (0, 1.8, 0), .84), "ground": ((0, 0, 0), (0, 2, 0), .3), "fixed": ((0, 180, 0), (0, 1.8, 0), .84),
}


def main():
    held, on = item(), worn()
    sheet = paint(held + on, PER)
    if "--sheet" in sys.argv:
        sheet_of([picture(held, sheet, DISPLAY["gui"]), picture(held, sheet, ((0, 50, 0), (0, 0, 0), 1)), picture(on, sheet, ((0, 0, 0), (0, 0, 0), 1)), picture(on, sheet, ((0, -40, 0), (0, 0, 0), 1))]).save(sys.argv[sys.argv.index("--sheet") + 1])
        return
    sheet.save(ASSETS / "textures/item/haitian_necklace.png")
    credit = "Heroes Evolved: the Haitian's necklace, written by tools/generate-haitian-necklace.py with its texture."
    write(ASSETS / "models/item/haitian_necklace.json", model(held, "haitian_necklace", DISPLAY, credit))
    write(ASSETS / "models/item/haitian_necklace_worn.json", model(on, "haitian_necklace", None, credit))
    print("wrote the Haitian's necklace: %d boxes, %d worn, a %d texture" % (len(held), len(on), sheet.width))


main()
