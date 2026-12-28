"""Draws the Ship's Compass (item/ShipsCompassItem), Aurora's relic: a gimballed brass ship's compass, not a pocket one.

    py -3 tools/generate-ships-compass.py [--sheet out.png]

Writes one texture (textures/item/ships_compass.png) and sixteen models, the needle turned clockwise from straight ahead
(models/item/ships_compass_NN.json), and models/item/ships_compass.json, which picks one by the "angle" property as vanilla's compass
does (client/DungeonClient says where it points). Lying, its north is -z: ahead of whoever holds it. The brass eye on that side is what
it hangs by when it is worn (client/RelicLayer). Our own design: a square walnut box with brass corners, the bowl hung in it on a ring,
an ivory card with the points marked, and the field's cold light under the glass.
"""
import math
import sys

from relic_boxes import ASSETS, Box, disc, mix, model, noise, paint, picture, sheet_of, solid, tone, write

FRAMES, PER = 16, 8
WOOD_D, WOOD, WOOD_L = (66, 38, 24), (102, 62, 36), (138, 88, 52)
BRASS_D, BRASS, BRASS_L = (128, 88, 34), (206, 156, 70), (250, 220, 142)
CARD, CARD_D, INK, FIELD, FIELD_D = (238, 229, 204), (206, 195, 168), (74, 62, 52), (120, 236, 240), (60, 168, 180)
RED, RED_L, STEEL, STEEL_L = (200, 40, 32), (250, 104, 78), (62, 70, 80), (128, 138, 150)
DARK = (30, 20, 16)
C = 8.0
LO, HI, FOOT, TOP = 3.0, 13.0, 4.2, 7.0          # the box
WELL, RIM, GLASS = 4.35, 3.75, 3.3               # the opening, the bowl's rim, and what of it is glass
FACE, NEEDLE, PANE, LIP = 7.05, 7.3, 7.6, 7.75   # how high the card, the needle, the glass and the rim are


def round_about(p):
    return math.hypot(p.x - C, p.z - C)


def wood(p):
    """Walnut: long grain, a lit edge on top and a dark foot."""
    along, over = (p.x, p.z) if p.face in ("up", "down") else (p.x if p.face in ("north", "south") else p.z, p.y * 1.7)
    c = mix(WOOD_D, WOOD, .55 + .4 * math.sin(over * 5.3 + .8 * math.sin(along * .9)) * .5 + .25 * noise(int(along * 2), int(over * 8)))
    if p.face in SIDE:
        c = WOOD_L if p.j == 0 else WOOD_D if p.j == p.h - 1 else c
    return c


SIDE = ("north", "south", "east", "west")


def lid(p):
    if round_about(p) < WELL - .05:
        return None
    edge = min(p.x - LO, HI - p.x, p.z - LO, HI - p.z)
    if edge < .13:
        return WOOD_L
    if .62 < edge < .8 and round_about(p) > WELL + .2:       # a line of brass let into the wood
        return BRASS_D
    return DARK if round_about(p) < WELL + .15 else wood(p)


def brass(p):
    c = mix(BRASS, BRASS_L, .7) if p.i == 0 or p.j == 0 else BRASS_D if p.i == p.w - 1 or p.j == p.h - 1 else BRASS
    return tone(c, 10 * (noise(p.i, p.j) - .5))


def polished(p):
    """Turned brass: light goes round it."""
    a = math.atan2(p.z - C, p.x - C)
    return mix(BRASS_D, BRASS_L, .5 + .34 * math.cos(2 * (a + 2.2)) + .16 * math.cos(a + 2.4))


def rim_side(p):
    return mix(BRASS_L, BRASS_D, p.b)


def well(p):
    return DARK


def inside(p):
    return mix(BRASS_D, DARK, .35 + .4 * p.b)


def corner(sx, sz):
    """A corner piece's picture: a triangle on the lid, a curved bracket down each side, a rivet in it."""
    reach = 2.3
    x0, z0 = (LO if sx < 0 else HI), (LO if sz < 0 else HI)

    def on(p):
        dx, dz, down = abs(p.x - x0), abs(p.z - z0), TOP - p.y
        if p.face == "up":
            if dx + dz > reach:
                return None
            if math.hypot(dx - .72, dz - .72) < .24:
                return BRASS_L if dx + dz < 1.4 else BRASS_D
            return BRASS_D if dx + dz > reach - .16 else BRASS_L if min(dx, dz) < .14 else BRASS
        along = dx if p.face in ("north", "south") else dz
        if along > reach - .9 * min(1, min(down, TOP - FOOT - down) / .7) and .02 < down < TOP - FOOT:
            return None
        return BRASS_L if down < .14 else BRASS_D if down > TOP - FOOT - .16 else mix(BRASS, BRASS_L, .3 * (1 - along / reach))
    return on


def plate(p):
    """The maker's plate on the near side: two lines nobody can read any more."""
    if min(p.i, p.j, p.w - 1 - p.i, p.h - 1 - p.j) == 0:
        return BRASS_D
    if p.j in (3, 5) and 3 <= p.i < p.w - 3 and (p.i * 7 + p.j) % 5:
        return mix(BRASS_D, DARK, .3)
    return mix(BRASS_L, BRASS, p.b)


def card(p):
    """The ivory card: a ring of degrees, a star of eight points, half of each point in the shade."""
    dx, dz = p.x - C, p.z - C
    r, a = math.hypot(dx, dz), math.atan2(dx, -dz)             # 0 is north, clockwise
    c = mix(CARD, CARD_D, max(0, r - 2.4) / 1.6 + .12 * noise(p.i, p.j))
    if 2.72 < r < 3.02:
        tick = (a / math.tau * 32) % 1
        c = INK if min(tick, 1 - tick) < .2 else c
    elif 2.6 < r <= 2.72 or 3.02 <= r < 3.12:
        c = mix(INK, CARD_D, .3)
    for turn, long, wide in ((0, 2.45, .62), (math.pi / 4, 1.5, .5)):
        b = (a - turn + math.pi / 4) % (math.pi / 2) - math.pi / 4
        x, y = r * math.sin(b), r * math.cos(b)
        if y < long and abs(x) < wide * (1 - y / long) and (turn == 0 or r > .75):
            return mix(INK, CARD, .15) if x > 0 else mix(CARD_D, INK, .35)
    return c


def marks(p):
    """The field's cold light in it: a bead at each quarter, a longer one at north, and a breath of it round the edge."""
    dx, dz = p.x - C, p.z - C
    r = math.hypot(dx, dz)
    for x, z, wide, long in ((0, -2.86, .3, .36), (2.86, 0, .3, .2), (0, 2.86, .2, .3), (-2.86, 0, .3, .2)):
        if abs(dx - x) < wide and abs(dz - z) < long:
            return FIELD if abs(dx - x) < wide - .13 and abs(dz - z) < long - .1 else FIELD_D
    return None


def glass(p):
    dx, dz = p.x - C, p.z - C
    r = math.hypot(dx, dz)
    band = dx + dz
    if -2.75 < band < -1.95 and r < 2.95:
        return (255, 255, 255, 92)
    if -1.6 < band < -1.35 and r < 2.95:
        return (255, 255, 255, 60)
    return (190, 240, 240, 26 if r < 2.9 else 58)


def red(p):
    return RED_L if p.face in ("west", "north") or p.face == "up" and p.i % p.w < p.w / 2 else RED


def steel(p):
    return STEEL_L if p.face in ("west", "north") or p.face == "up" and p.i % p.w < p.w / 2 else STEEL


def needle(k):
    """The needle k sixteenths of a turn clockwise from north: a red half drawn to a point, a steel one, and its brass cap."""
    quarter, step = divmod(k, 4)
    if step == 3:
        quarter, step = (quarter + 1) % 4, -1
    # clockwise from above is a negative turn about y
    turn = ("y", -22.5 * step, (C, NEEDLE, C)) if step else None
    way = ((0, -1), (1, 0), (0, 1), (-1, 0))[quarter]
    boxes = []
    for name, painter, spans in (("red", red, ((.3, 1.5, .3), (1.5, 2.2, .2), (2.2, 2.75, .1))), ("steel", steel, ((-1.5, -.3, .3), (-2.1, -1.5, .2)))):
        for i, (a, b, wide) in enumerate(spans):
            ends = [(way[0] * v, way[1] * v) for v in (a, b)]
            xs, zs = sorted(e[0] for e in ends), sorted(e[1] for e in ends)
            grow = (wide if way[0] == 0 else 0, wide if way[1] == 0 else 0)
            boxes.append(solid("needle, %s %d" % (name, i), (C + xs[0] - grow[0], NEEDLE - .06, C + zs[0] - grow[1]), (C + xs[1] + grow[0], NEEDLE + .06, C + zs[1] + grow[1]), painter, ("down",), turn=turn))
    return boxes


def case():
    boxes = [Box("box", (LO, FOOT, LO), (HI, TOP, HI), {**{f: wood for f in SIDE}, "up": lid, "down": wood})]
    for sx in (-1, 1):
        for sz in (-1, 1):
            out, reach = .1, 2.3
            x = (LO - out, LO + reach) if sx < 0 else (HI - reach, HI + out)
            z = (LO - out, LO + reach) if sz < 0 else (HI - reach, HI + out)
            q = corner(sx, sz)
            boxes.append(Box("corner %d %d" % (sx, sz), (x[0], FOOT - .02, z[0]), (x[1], TOP + .08, z[1]), {"up": q, "west" if sx < 0 else "east": q, "north" if sz < 0 else "south": q}))
    boxes.append(Box("plate", (6.6, 5.1, HI), (9.4, 6.1, HI + .1), {"south": plate, "up": brass, "down": brass, "east": brass, "west": brass}))
    boxes += [solid("eye, %s" % n, lo, hi, brass) for n, lo, hi in (("left", (6.9, 5.2, 1.9), (7.4, 5.8, LO)), ("right", (8.6, 5.2, 1.9), (9.1, 5.8, LO)), ("over", (6.9, 5.2, 1.4), (9.1, 5.8, 1.9)))]
    boxes += disc("well", (C, C), WELL, 6.3, TOP, front=None, back=None, side=None, hole=WELL, inner=well)
    boxes.append(Box("bottom of the well", (C - WELL, 6.2, C - WELL), (C + WELL, 6.3, C + WELL), {"up": well}))
    boxes += disc("gimbal ring", (C, C), 4.2, 6.75, 7.2, front=polished, side=rim_side, hole=3.92, inner=inside)
    for x0, x1 in ((3.55, 4.35), (11.65, 12.45)):
        boxes.append(solid("pin %g" % x0, (x0, 6.9, C - .28), (x1, 7.32, C + .28), brass, ("down",)))
    boxes += disc("bowl", (C, C), RIM, 6.4, LIP, front=polished, side=rim_side, hole=GLASS, inner=inside)
    boxes.append(Box("card", (C - GLASS - .05, FACE - .1, C - GLASS - .05), (C + GLASS + .05, FACE, C + GLASS + .05), {"up": lambda p: card(p) if round_about(p) < GLASS + .07 else None}))
    boxes.append(Box("marks", (C - GLASS, FACE, C - GLASS), (C + GLASS, FACE + .02, C + GLASS), {"up": marks}, glow=15))
    boxes += disc("cap", (C, C), .34, NEEDLE - .1, NEEDLE + .16, front=polished, side=rim_side)
    return boxes


def pane():
    return disc("glass", (C, C), GLASS, PANE - .02, PANE, front=glass)


DISPLAY = {
    # Lying flat in the fist with its north ahead: up is up the hanging arm (the hand's frame is told in generate-hiro-sword.py).
    "thirdperson_righthand": ((75, 0, 0), (0, 1.5, 2.2), .62), "thirdperson_lefthand": ((75, 0, 0), (0, 1.5, 2.2), .62),
    # Held up where its card can be read.
    "firstperson_righthand": ((54, 0, 0), (-2.2, 4.6, 0), .68), "firstperson_lefthand": ((54, 0, 0), (-2.2, 4.6, 0), .68),
    "gui": ((58, 0, 0), (0, 1.2, 0), 1.42), "ground": ((0, 0, 0), (0, 2.5, 0), .6), "fixed": ((90, 0, 180), (0, 0, -1.8), 1.35),
}


def main():
    fixed, turning, clear = case(), [needle(k) for k in range(FRAMES)], pane()
    every = fixed + [b for n in turning for b in n] + clear
    sheet = paint(every, PER)
    if "--sheet" in sys.argv:
        shots = [picture(fixed + turning[2] + clear, sheet, DISPLAY["gui"])]
        shots += [picture(fixed + turning[k] + clear, sheet, v) for k, v in ((7, ((30, 45, 0), (0, 2, 0), 1.3)), (0, ((90, 0, 0), (0, 0, 0), 1.4)), (13, ((20, 200, 0), (0, 2, 0), 1.3)))]
        sheet_of(shots).save(sys.argv[sys.argv.index("--sheet") + 1])
        return
    sheet.save(ASSETS / "textures/item/ships_compass.png")
    credit = "Heroes Evolved: the Ship's Compass, our own design, written by tools/generate-ships-compass.py with its texture."
    models, overrides = ASSETS / "models/item", []
    for i in range(FRAMES + 1):
        overrides.append({"predicate": {"angle": round(max(0, (i - .5) / FRAMES), 6)}, "model": "heroesevolved:item/ships_compass_%02d" % (i % FRAMES)})
    for k, n in enumerate(turning):
        write(models / ("ships_compass_%02d.json" % k), model(fixed + n + clear, "ships_compass", DISPLAY, credit, True))
    write(models / "ships_compass.json", {"parent": "heroesevolved:item/ships_compass_00", "overrides": overrides})
    print("wrote the Ship's Compass: %d boxes, a %d texture, %d models" % (len(fixed) + len(turning[0]) + len(clear), sheet.width, FRAMES))


main()
