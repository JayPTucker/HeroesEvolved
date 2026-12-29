"""Drafts the_nine_fourteen.blueprint: the railway tunnel the 9:14 never came out of (dungeon/Tunnel, docs/the-nine-fourteen.md).

Change this script, never the blueprint: py -3 tools/draft-nine-fourteen.py

The numbers are TunnelGeometry's (TunnelGameTests compares them). x runs into the hill, west to east; the middle of the bore is z = CZ,
the two lines are LINE to either side of it, and people's feet are at y = FEET. The ground outside is y = GROUND.
  x 0 to 32        a cutting, open to the sky: steps, the hut Hugh kept, a signal with no arm on it
  x 33 to 36       the mouth
  x 37 to 96       the line: two lines, holes in the wall to stand in
  x 93 to 151      the way beside it (north): what the men who kept the line used
  x 100 to 141     the hall, on the other side of the wall
  x 142 to 150     where the roof came down. The engine is in it. A heading was dug past it, on the south side
  x 151 to 190     the carriages
  x 101 to 109     an air shaft (south of the hall) with a stair up it: the way out
The train itself is not here: it is drawn (client/effects/setpiece/TrainArt), tilted as it hangs, and what is here is what stops people walking through it.
Every cell drawn is sealed ground (dungeon/Sealed), so rock nobody can reach is left undrawn.

Cells code reads (markers):
  @lever:N         where the levers of the line stand (1 and 2, by their refuge); @points the one in the hall
  @spawn:line, @spawn:signalman, @spawn:hall
  @hugh            where he waits, outside; @chair where he sat; @slate the board he kept count on
  @chest:<table>   chests filled each time it is built; @lectern:register, Hugh's
"""
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from blueprint_draft import StateGrid  # noqa: E402

OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "src", "main", "resources", "data", "heroesevolved", "blueprints", "the_nine_fourteen.blueprint")
LONG, WIDE, HEIGHT, CZ, FLOOR, GROUND = 194, 35, 28, 16, 3, 18
FEET, LINE = FLOOR + 1, 3
MOUTH, LINE_END = 33, 96                 # the mouth, and the end of the line
HALL, HALL_END = 100, 141
FALL, FALL_END = 142, 150
CHAMBER, CHAMBER_END = 151, 190
WAY = (CZ - 13, CZ - 11)                 # the way beside it, z from and to
HEAD = (CZ + 5, CZ + 7)                  # the heading past the engine
REFUGES = (46, 60, 88)                   # the west one of the two cells of each, in both walls
SHAFT = (105, CZ + 13)
# The train as it hangs: middle (x, y over the floor, z from the middle), yaw, pitch. Heading west. (TunnelGeometry.CARS.)
CARS = ((143.5, 0.4, 0.0, 0.0, -0.05), (152.0, 1.9, 0.6, 0.2, -0.28), (161.2, 1.9, -0.4, -0.16, 0.26), (170.6, 0.2, 0.0, 0.0, 0.02))
g = StateGrid(LONG, HEIGHT, WIDE)


def h(x, y, z=0, k=0):
    v = (x * 73856093) ^ (y * 19349663) ^ (z * 83492791) ^ (k * 2654435761)
    v = (v ^ (v >> 13)) * 1274126177
    return ((v ^ (v >> 16)) & 0x7FFFFFFF) % 100


def smooth_noise(x, y, z, size, k):
    """0 to 1, in lumps about that many blocks across."""
    fx, fy, fz = x / size, y / size, z / size
    x0, y0, z0 = math.floor(fx), math.floor(fy), math.floor(fz)
    s = lambda t: t * t * (3 - 2 * t)
    tx, ty, tz = s(fx - x0), s(fy - y0), s(fz - z0)
    v = 0
    for i in (0, 1):
        for j in (0, 1):
            for n in (0, 1):
                v += h(x0 + i, y0 + j, z0 + n, k) / 99 * (tx if i else 1 - tx) * (ty if j else 1 - ty) * (tz if n else 1 - tz)
    return v


def put(x, y, z, s):
    if 0 <= x < LONG and 0 <= y < HEIGHT and 0 <= z < WIDE:
        g.put(x, y, z, s)


def get(x, y, z):
    return g.get(x, y, z) if 0 <= x < LONG and 0 <= y < HEIGHT and 0 <= z < WIDE else "_"


def air(x, y, z):
    return get(x, y, z) in (".",) or get(x, y, z).startswith(("air", "light["))


def fill(x0, y0, z0, x1, y1, z1, s):
    for x in range(min(x0, x1), max(x0, x1) + 1):
        for y in range(min(y0, y1), max(y0, y1) + 1):
            for z in range(min(z0, z1), max(z0, z1) + 1):
                put(x, y, z, s(x, y, z) if callable(s) else s)


# ------------------------------------------------------------------------------------------------ what it is made of
def brick(x, y, z):
    """Railway brick: sound at the hand's height, green and wet by the floor, black with a hundred years of smoke at the crown."""
    up = y - FLOOR
    soot = smooth_noise(x, y, z, 5, 1) + (up - 6.2) * 0.22
    wet = smooth_noise(x, y * 2, z, 6, 2) - up * 0.17
    n = h(x, y, z, 3)
    if soot > 0.86:
        return "polished_blackstone_bricks" if n < 62 else "cracked_polished_blackstone_bricks" if n < 76 else "deepslate_bricks"
    if soot > 0.68:
        return "deepslate_bricks" if n < 34 else "mud_bricks" if n < 72 else "bricks"
    if wet > 0.44:
        return "mossy_stone_bricks" if n < 30 else "mud_bricks" if n < 62 else "bricks"
    return "bricks" if n < 74 else "mud_bricks" if n < 84 else "granite" if n < 93 else "polished_granite"


def stone(x, y, z):
    n = h(x, y, z, 4)
    if y - FLOOR < 3 and smooth_noise(x, y, z, 4, 5) > 0.58:
        return "mossy_stone_bricks"
    return "stone_bricks" if n < 70 else "cracked_stone_bricks" if n < 84 else "polished_andesite"


def backing(x, y, z):
    return "stone" if h(x, y, z, 6) < 60 else "cobblestone"


def rock(x, y, z):
    n = smooth_noise(x, y, z, 4, 7)
    if y > GROUND - 5:
        return "rooted_dirt" if n > 0.62 else "coarse_dirt" if n > 0.36 else "dirt"
    return "stone" if n < 0.42 else "andesite" if n < 0.6 else "tuff" if n < 0.76 else "coarse_dirt"


def ballast(x, z, k=0):
    n = h(x, 0, z, 8 + k)
    return "gravel" if n < 48 else "andesite" if n < 66 else "tuff" if n < 82 else "cobblestone" if n < 92 else "coarse_dirt"


def bed(x0, x1, half, lines=True):
    """Stone under the line, a sleeper every other block of it, and a gutter by each wall."""
    for x in range(x0, x1 + 1):
        for z in range(CZ - half, CZ + half + 1):
            d = z - CZ
            put(x, FLOOR - 1, z, backing(x, 0, z))
            put(x, FLOOR - 2, z, "stone")
            s = ballast(x, z)
            if lines and abs(abs(d) - LINE) <= 1 and x % 2 == 0:
                s = "stripped_spruce_log[axis=z]" if h(x, 1, d // 3, 9) < 80 else "stripped_dark_oak_log[axis=z]"
            elif abs(d) == half:
                s = "stone_bricks" if h(x, 2, z) < 60 else "mossy_stone_bricks"
            elif abs(d) <= 1 and h(x // 2, 3, 0, 10) < 60:
                s = "cobblestone" if h(x, 4, z) < 55 else "stone"
            put(x, FLOOR, z, s)


# ------------------------------------------------------------------------------------------------ a bore
def crown(d, half, spring, rise):
    """How high it is over the floor, in half blocks, at that many blocks from its middle."""
    return round((spring + rise * math.sqrt(max(0, 1 - (d / (half + 0.8)) ** 2))) * 2)


def bore(x0, x1, half, spring, rise, every, base, deep=True):
    """A bore from x0 to x1: brick, with a rib of stone every so often that stands in from the wall."""
    prof = [crown(d, half, spring, rise) for d in range(half + 1)] + [0] * 4
    for x in range(x0, x1 + 1):
        rib = (x - base) % every == 0
        for z in range(CZ - half - 2, CZ + half + 3):
            d = abs(z - CZ)
            tall = prof[d] if d <= half else 0
            for y in range(FEET, FEET + 14):
                up = (y - FLOOR) * 2             # this cell's top, in half blocks over the floor
                if tall and up <= tall:
                    put(x, y, z, ".")
                    continue
                if tall and up - 1 == tall:
                    put(x, y, z, "brick_slab[type=top]" if y < FEET + 6 else "polished_blackstone_brick_slab[type=top]")
                    continue
                # how far into the wall this is
                near = any(prof[min(abs(z + dz - CZ), half + 3)] >= (y + dy - FLOOR) * 2 and y + dy >= FEET and abs(z + dz - CZ) <= half for dz in (-1, 0, 1) for dy in (-1, 0, 1))
                far = any(prof[min(abs(z + dz - CZ), half + 3)] >= (y + dy - FLOOR) * 2 and y + dy >= FEET and abs(z + dz - CZ) <= half for dz in (-2, -1, 0, 1, 2) for dy in (-2, -1, 0, 1, 2))
                if near:
                    put(x, y, z, stone(x, y, z) if rib else brick(x, y, z))
                elif far:
                    put(x, y, z, backing(x, y, z))
        # The rib: a pier up each wall, and over the top a course that hangs a slab lower than the brick.
        if rib:
            for s in (-1, 1):
                z = CZ + s * half
                top = prof[half] // 2
                for y in range(FEET, FEET + top + 1):
                    if get(x, y, z) != "_":
                        put(x, y, z, "chiseled_stone_bricks" if y == FEET + 3 else stone(x, y, z))
                for d in range(half):
                    z, y = CZ + s * d, FLOOR + prof[d] // 2
                    if air(x, y, z) or "slab" in get(x, y, z):
                        side = CZ + s * (d + 1)
                        # where the arch steps down there is a corner to fill
                        if prof[d + 1] // 2 < prof[d] // 2 and d + 1 <= half:
                            put(x, y, z, f"stone_brick_stairs[facing={'south' if s > 0 else 'north'},half=top]")
                        else:
                            put(x, y, z, "stone_brick_slab[type=top]")
        else:
            for s in (-1, 1):
                for d in range(half):
                    z, y = CZ + s * d, FLOOR + prof[d] // 2
                    if prof[d + 1] // 2 < prof[d] // 2 and d + 1 <= half and prof[d] % 2 == 0 and air(x, y, z):
                        put(x, y, z, f"{'polished_blackstone_brick' if y >= FEET + 6 else 'brick'}_stairs[facing={'south' if s > 0 else 'north'},half=top]")
    bed(x0, x1, half)


def lamp(x, s, half, lit=True, up=3):
    """A lamp under a bracket built into the wall."""
    z = CZ + s * half
    put(x, FLOOR + up + 1, z, "polished_deepslate_wall")
    put(x, FLOOR + up, z, "lantern[hanging=true]" if lit else "chain[axis=y]")


def glimmer(x, y, z, level):
    """Light with nothing to be seen for it: what the eye would have got used to."""
    if get(x, y, z) == ".":
        put(x, y, z, f"light[level={level}]")


# ------------------------------------------------------------------------------------------------ the line
bore(MOUTH, LINE_END, 5, 3, 4.4, 8, MOUTH + 5)
for n, x0 in enumerate(REFUGES):
    for s in (-1, 1):
        for x in range(x0 - 1, x0 + 3):
            for up in range(0, 5):
                for deep in range(1, 5):
                    z, y = CZ + s * (5 + deep), FLOOR + up
                    hole = x0 <= x <= x0 + 1 and 1 <= up <= 3 and deep <= 2
                    if hole:
                        put(x, y, z, ".")
                    elif deep == 1 and 1 <= up <= 4:
                        # lime wash round it, so a man running could see it
                        put(x, y, z, "white_concrete" if h(x, y, z, 11) < 55 else "calcite" if h(x, y, z, 11) < 85 else "light_gray_concrete_powder")
                    elif deep <= 3:
                        put(x, y, z, stone(x, y, z) if up == 0 else brick(x, y, z))
        put(x0 + (s > 0), FLOOR + 3, CZ + s * 7, "lantern[hanging=true]")      # somebody still sees to these
        for x in (x0, x0 + 1):                       # a shallow arch over it
            put(x, FLOOR + 3, CZ + s * 6, f"stone_brick_stairs[facing={'west' if x == x0 else 'east'},half=top]")
for x in range(MOUTH + 9, LINE_END, 8):
    s = -1 if (x // 8) % 2 else 1
    if any(x0 - 2 <= x <= x0 + 3 for x0 in REFUGES):
        continue
    lamp(x, s, 5, h(x, 1, 1, 12) < 85)
for x in range(MOUTH + 6, LINE_END, 6):              # and between the lamps, enough to see your feet by
    glimmer(x, FEET + 4, CZ, 8)
for x in range(MOUTH + 4, LINE_END + 1):             # the telegraph's wires, sagging off their hooks here and there
    for y in (FLOOR + 5,):
        if air(x, y, CZ - 5) and h(x // 3, y, 0, 13) < 90 and (x - MOUTH - 5) % 8 != 0:
            put(x, y, CZ - 5, "chain[axis=x]")
# The end of it: boards over the bore, and nailed on tight.
for z in range(CZ - 7, CZ + 8):
    for y in range(FEET, FEET + 9):
        if air(LINE_END + 1, y, z) or air(LINE_END, y, z) or "slab" in get(LINE_END, y, z) or "stairs" in get(LINE_END, y, z):
            put(LINE_END + 1, y, z, ("spruce_planks", "stripped_spruce_wood", "dark_oak_planks", "spruce_planks")[h((z + y % 2) // 3, y, 0, 14) % 4])
            put(LINE_END + 2, y, z, "black_concrete")
        elif get(LINE_END, y, z) != "_":
            put(LINE_END + 1, y, z, brick(LINE_END + 1, y, z))
for z in range(CZ - 5, CZ + 6):
    put(LINE_END + 1, FLOOR, z, "stone_bricks"), put(LINE_END + 1, FLOOR - 1, z, "stone")
    put(LINE_END + 2, FLOOR, z, "stone_bricks"), put(LINE_END + 2, FLOOR - 1, z, "stone")
for z, y0 in ((CZ - 3, 0), (CZ + 3, 0)):             # sleepers propped against it, and a red board
    for up in range(1, 5):
        put(LINE_END, FLOOR + up, z, "stripped_spruce_log[axis=y]")
for z in range(CZ - 2, CZ + 3):
    put(LINE_END, FLOOR + 3, z, "red_concrete" if z % 2 else "white_concrete")

# ------------------------------------------------------------------------------------------------ the hall
bore(HALL, FALL_END + 1, 7, 3, 5.4, 7, HALL + 4)
for x in range(HALL + 7, HALL_END - 2, 7):
    lamp(x, -1 if (x - HALL) % 2 else 1, 7, True, 4)
# Its west end is the same boards from behind; the 9:14's light comes through them. Two dark mouths, one to a line.
for z in range(CZ - 9, CZ + 10):
    for y in range(FEET, FEET + 10):
        if get(HALL, y, z) == "_":
            continue
        open_ = air(HALL, y, z) or "slab" in get(HALL, y, z) or "stairs" in get(HALL, y, z)
        d = min(abs(z - (CZ - LINE)), abs(z - (CZ + LINE)))
        dark = open_ and y - FLOOR <= (5 if d == 0 else 5 if d == 1 else 4 if d == 2 else 0)
        ring = open_ and not dark and y - FLOOR <= (6 if d <= 1 else 5 if d == 2 else 4 if d == 3 else 0)
        put(HALL - 1, y, z, "black_concrete" if dark else stone(HALL - 1, y, z) if ring else brick(HALL - 1, y, z))
        if dark:
            put(HALL - 2, y, z, "black_concrete")
for z in range(CZ - 7, CZ + 8):
    put(HALL - 1, FLOOR, z, "stone_bricks"), put(HALL - 1, FLOOR - 1, z, "stone")
# The gantry the arms hung on.
GANTRY = 128
for z in (CZ - 7, CZ - 6, CZ + 6, CZ + 7):
    for up in range(1, 6 if abs(z - CZ) == 7 else 7):
        if air(GANTRY, FLOOR + up, z) or "slab" in get(GANTRY, FLOOR + up, z) or "stairs" in get(GANTRY, FLOOR + up, z):
            put(GANTRY, FLOOR + up, z, "polished_deepslate" if up == 1 else "polished_deepslate_wall" if abs(z - CZ) == 6 else "iron_bars")
for z in range(CZ - 5, CZ + 6):
    put(GANTRY, FLOOR + 6, z, "iron_bars"), put(GANTRY, FLOOR + 7, z, "polished_deepslate_slab[type=bottom]")
put(GANTRY, FLOOR + 5, CZ, "bell[attachment=ceiling,facing=north]"), put(GANTRY, FLOOR + 6, CZ, "polished_deepslate_wall")

# ------------------------------------------------------------------------------------------------ where the roof came down
def room(x, y, z):
    """How far inside the hollow over the carriages a cell is: over 0 is air."""
    along = min(x - 149.0, 187.0 - x)
    if along < -1:
        return -1
    wide = 7.4 + 2.3 * smooth_noise(x, y, 0, 6, 21) - max(0, 4 - along) * 0.7
    d = abs(z - CZ) / wide
    arch = min(1, max(0.0, along) / 7)
    high = 6.5 + (3.6 + 4.2 * smooth_noise(x, 0, z, 7, 22)) * arch
    e = (y - FLOOR - 0.5) / high
    return 1 - (d ** 3 + max(0, e) ** 2.4)


for x in range(CHAMBER - 2, CHAMBER_END + 1):
    for z in range(1, WIDE - 1):
        if z < WAY[1] + 2 and x < CHAMBER + 2:
            continue
        for y in range(FEET, GROUND):
            if x >= CHAMBER and room(x, y, z) > 0:
                put(x, y, z, ".")
    for z in range(1, WIDE - 1):
        for y in range(FLOOR - 1, GROUND + 1):
            if get(x, y, z) in (".",):
                continue
            seen = any(get(x + a, y + b, z + c) == "." for a, b, c in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)) if y + b >= FEET)
            near = seen or any(get(x + a, y + b, z + c) == "." for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1) if y + b >= FEET)
            if not near or (get(x, y, z) != "_" and x < CHAMBER):
                continue
            if y >= FEET:
                wall = abs(z - CZ) <= 9 and y - FLOOR <= 4 + 2 * smooth_noise(x, y, z, 5, 23)
                put(x, y, z, brick(x, y, z) if wall else rock(x, y, z))
bed(CHAMBER, CHAMBER_END - 3, 7)
for x in range(CHAMBER, CHAMBER_END + 1):            # rubble at the feet of the walls, and grit over the sleepers
    for z in range(CZ - 11, CZ + 12):
        if get(x, FEET, z) != ".":
            continue
        put(x, FLOOR, z, get(x, FLOOR, z) if get(x, FLOOR, z) != "_" else ballast(x, z, 1))
        put(x, FLOOR - 1, z, "stone")
        if h(x, 5, z, 24) < 14 and abs(z - CZ) < 8:
            put(x, FLOOR, z, ("coarse_dirt", "mud_bricks", "bricks", "cobblestone")[h(x, 6, z) % 4])
for x in range(FALL - 4, FALL_END + 3):              # the fall itself: thick in the middle, spilling both ways
    for z in range(CZ - 9, CZ + 10):
        for y in range(FEET, FEET + 10):
            if get(x, y, z) == "_" or not (air(x, y, z) or "slab" in get(x, y, z) or "stairs" in get(x, y, z)):
                continue
            up, d = y - FLOOR, abs(z - CZ)
            face = (FALL + 1 - x if x < FALL + 1 else x - (FALL_END - 1) if x > FALL_END - 1 else 0)   # how far out of the thick of it
            lump = 2.2 * smooth_noise(x, y, z, 3, 25)
            bore_ = math.hypot(z - CZ, (up - 2.4) * 0.95) < 2.9 + 0.6 * smooth_noise(x, y, z, 2, 26)      # what the engine pushed through
            solid = face <= 0 or up < 5.4 - face * 1.5 + lump and d > 1.5 or up > 7.6 - lump + face * 0.4
            if solid and not bore_:
                n = h(x, y, z, 27)
                put(x, y, z, "bricks" if n < 42 else "mud_bricks" if n < 56 else "stone_bricks" if n < 68 else "cobblestone" if n < 80 else "coarse_dirt" if n < 92 else "granite")
            else:
                put(x, y, z, ".")
# The heading: men dug it past the engine to get to them, and put timbers in as they went.
# (Whoever carries them runs it, there and back, in the red: nothing lies in it, or before either end of it.)
for x in (*range(FALL - 5, FALL - 1), *range(FALL_END + 2, FALL_END + 6)):
    for z in range(HEAD[0], HEAD[1] + 1):
        for up in (1, 2, 3):
            put(x, FLOOR + up, z, ".")
for x in range(FALL - 1, FALL_END + 2):
    for z in range(HEAD[0] - 1, HEAD[1] + 1):
        for up in range(1, 5):
            y = FLOOR + up
            inside = HEAD[0] <= z <= HEAD[1] and up <= 3
            if inside:
                put(x, y, z, ".")
            elif FALL <= x <= FALL_END:
                put(x, y, z, "spruce_planks" if h(x, y, z, 28) < 60 else "stripped_spruce_wood" if h(x, y, z, 28) < 80 else rock(x, 5, z))
    if FALL <= x <= FALL_END and (x - FALL) % 4 == 0:
        for z in range(HEAD[0], HEAD[1] + 1):
            put(x, FLOOR + 4, z, "stripped_dark_oak_log[axis=z]")
        for up in (1, 2, 3):
            put(x, FLOOR + up, HEAD[0] - 1, "stripped_dark_oak_log[axis=y]")
            put(x, FLOOR + up, HEAD[1] + 1, "stripped_dark_oak_log[axis=y]")
    if x in (FALL + 2, FALL_END - 2):
        put(x, FLOOR + 3, HEAD[0] + 1, "lantern[hanging=true]")
# Bricks and stone that haven't come down yet: hanging where they were.
for x in range(FALL_END - 3, CHAMBER_END - 4):
    for z in range(CZ - 7, CZ + 8):
        for y in range(FEET + 3, GROUND - 2):
            if get(x, y, z) != "." or HEAD[0] - 1 <= z <= HEAD[1] + 1 and y < FEET + 4 and x < CHAMBER + 2:
                continue
            thick = 5.5 * max(0, 1 - (x - FALL_END) / 34) + 1.2
            if h(x, y, z, 29) < thick and h(x, y, z, 30) < 80:
                n = h(x, y, z, 31)
                put(x, y, z, "bricks" if n < 40 else f"brick_slab[type={'top' if n % 2 else 'bottom'}]" if n < 56 else f"brick_stairs[facing={('north', 'south', 'east', 'west')[n % 4]},half={'top' if n % 3 else 'bottom'}]" if n < 72 else "stone_bricks" if n < 82 else "cobblestone" if n < 92 else "stripped_spruce_log[axis=x]")
for x in range(CHAMBER_END - 9, CHAMBER_END + 1):    # and behind the last carriage it all came down for good
    for z in range(1, WIDE - 1):
        for y in range(FEET, GROUND - 1):
            if get(x, y, z) == "." and y - FLOOR < (x - (CHAMBER_END - 9)) * 1.5 + 2.4 * smooth_noise(x, y, z, 3, 32) - 1:
                n = h(x, y, z, 33)
                put(x, y, z, "bricks" if n < 30 else "mud_bricks" if n < 42 else "stone_bricks" if n < 54 else rock(x, y, z))
for x in range(CHAMBER, CHAMBER_END):                # roots through the roof
    for z in range(CZ - 9, CZ + 10):
        for y in range(FEET + 6, GROUND):
            if get(x, y, z) == "." and get(x, y + 1, z) in ("dirt", "rooted_dirt", "coarse_dirt") and h(x, y, z, 34) < 26:
                put(x, y, z, "hanging_roots")

# ------------------------------------------------------------------------------------------------ the way beside it
def way(x0, z0, x1, z1, high=4):
    for x in range(x0 - 2, x1 + 3):
        for z in range(z0 - 2, z1 + 3):
            for y in range(FLOOR - 1, FLOOR + high + 3):
                if x0 <= x <= x1 and z0 <= z <= z1 and FEET <= y < FEET + high:
                    put(x, y, z, ".")
                elif get(x, y, z) in ("_",) or get(x, y, z) in ("stone", "cobblestone") and y >= FEET:
                    edge = x0 - 1 <= x <= x1 + 1 and z0 - 1 <= z <= z1 + 1
                    put(x, y, z, ("stone_bricks" if h(x, y, z) < 45 else "cobblestone" if h(x, y, z) < 70 else "gravel") if y == FLOOR and edge else brick(x, y, z) if edge and y >= FLOOR and y <= FLOOR + high + 1 else backing(x, y, z))


way(LINE_END - 3, WAY[0], CHAMBER + 1, WAY[1])
way(LINE_END - 3, WAY[1], LINE_END - 1, CZ - 8)
for z in range(CZ - 7, CZ - 4):                      # its door off the line
    for x in range(LINE_END - 4, LINE_END + 1):
        for up in range(1, 6):
            if LINE_END - 3 <= x <= LINE_END - 1 and up <= 4:
                put(x, FLOOR + up, z, ".")
            elif z == CZ - 6:
                put(x, FLOOR + up, z, "polished_andesite" if up < 5 else "chiseled_stone_bricks" if x == LINE_END - 2 else "stone_bricks")
        put(x, FLOOR, z, "stone_bricks")
for x in range(LINE_END - 3, CHAMBER + 1):
    if (x - LINE_END) % 6 == 0:                      # timbers
        for up in range(1, 4):
            put(x, FLOOR + up, WAY[0], "spruce_fence"), put(x, FLOOR + up, WAY[1], "spruce_fence") if x > LINE_END else None
        for z in range(WAY[0], WAY[1] + 1):
            put(x, FLOOR + 4, z, "stripped_spruce_log[axis=z]")
    if (x - LINE_END) % 18 == 3:
        put(x, FLOOR + 4, WAY[0] + 1, "lantern[hanging=true]")
# What the men kept in it: coats, shovels, oil. And at three places a grating into the hall, too high to see through but for the red.
for x, s in ((104, "barrel[facing=up]"), (105, "barrel[facing=south]"), (113, "cauldron"), (121, "composter"), (122, "barrel[facing=up]"), (137, "spruce_slab"), (138, "spruce_slab")):
    put(x, FEET, WAY[0], s)
put(105, FEET + 1, WAY[0], "lantern[hanging=false]")
put(128, FEET, WAY[0], "chest[facing=south] @chest:way")
for x in (110, 118, 134):
    for a in (0, 1):
        for z in range(WAY[1] + 1, CZ - 7):
            put(x + a, FLOOR + 4, z, "iron_bars" if z in (WAY[1] + 1, CZ - 8) else "red_stained_glass")

# ------------------------------------------------------------------------------------------------ the carriages' room: what Hugh kept there
for x in range(CHAMBER, CHAMBER + 3):                # out of the way beside it
    for z in range(WAY[1] - 1, CZ - 5):
        for up in range(1, 5):
            if up <= 3 or z > WAY[1]:
                put(x, FLOOR + up, z, ".")
        put(x, FLOOR, z, "cobblestone" if h(x, 0, z) < 50 else "gravel")
        put(x, FLOOR - 1, z, "stone")
CHAIR = (161, CZ - 6)
fill(CHAIR[0] - 3, FEET, CHAIR[1] - 2, CHAIR[0] + 5, FEET + 3, CHAIR[1] + 1, ".")
for x in range(CHAIR[0] - 3, CHAIR[0] + 6):
    for z in range(CHAIR[1] - 2, CHAIR[1] + 2):
        put(x, FLOOR, z, "spruce_planks" if h(x // 2, 0, z, 35) < 70 else "stripped_spruce_wood"), put(x, FLOOR - 1, z, "stone")
    for up in range(1, 5):
        put(x, FLOOR + up, CHAIR[1] - 3, brick(x, FLOOR + up, CHAIR[1] - 3))
        put(x, FLOOR + up, CHAIR[1] - 4, backing(x, up, 0))
put(CHAIR[0], FEET, CHAIR[1], "spruce_stairs[facing=north] @chair")
put(CHAIR[0] + 1, FEET, CHAIR[1], "barrel[facing=up]"), put(CHAIR[0] + 1, FEET + 1, CHAIR[1], "white_candle[candles=2,lit=true]")
for i in range(3):
    put(CHAIR[0] + 3 + i, FEET, CHAIR[1] - 2, "barrel[facing=up]" if i != 1 else "cauldron")
put(CHAIR[0] + 3, FEET + 1, CHAIR[1] - 2, "lantern[hanging=false]")
for x in range(CHAIR[0] - 2, CHAIR[0] + 1):          # the slate
    for up in (2, 3):
        put(x, FLOOR + up, CHAIR[1] - 2, "air @slate" if x == CHAIR[0] - 1 and up == 2 else ".")
        put(x, FLOOR + up, CHAIR[1] - 3, "black_concrete")

# What nobody can walk through: the train, as it hangs.
def inside(car, x, y, z, grow=0.0):
    ox, oy, oz, yaw, pitch = car
    dx, dy, dz = x - ox, y - (FEET + oy), z - (CZ + 0.5 + oz)
    c, s = math.cos(yaw), math.sin(yaw)
    dx, dz = dx * c + dz * s, -dx * s + dz * c
    c, s = math.cos(pitch), -math.sin(pitch)     # over 0 its front is up, and its front is west
    dx, dy = dx * c + dy * s, -dx * s + dy * c
    long_ = 4.3 if car is CARS[0] else 4.6
    return abs(dx) < long_ + grow and 0.2 - grow < dy < 4.0 + grow and abs(dz) < 1.35 + grow


for x in range(FALL - 5, CHAMBER_END - 6):
    for z in range(CZ - 4, CZ + 5):
        for y in range(FEET, FEET + 9):
            for car in CARS:
                if inside(car, x + 0.5, y + 0.5, z + 0.5, 0.35):
                    put(x, y, z, "barrier" if inside(car, x + 0.5, y + 0.5, z + 0.5) else ".")
                    break

# Nothing hangs between the chair and her window: it is why he put it there.
LOW, HER = (CHAIR[0] + 0.7, FEET + 1.6, CHAIR[1] + 0.8), (CHAIR[0] + 0.8, FEET + 4.7, CZ - 1.6)
for i in range(25):
    at = [a + (b - a) * i / 24 for a, b in zip(LOW, HER)]
    for x in range(int(at[0] - 1.7), int(at[0] + 2.7)):
        for y in range(int(at[1] - 0.6), int(at[1] + 2.4)):
            for z in range(int(at[2] - 1), int(at[2] + 2)):
                if y >= FEET + 1 and z > CHAIR[1] and get(x, y, z) not in ("barrier", "_", ".") and math.dist((x + .5, y + .5, z + .5), at) < 1.75:
                    put(x, y, z, ".")

# ------------------------------------------------------------------------------------------------ the air shaft, and the stair up it
SX, SZ = SHAFT
for x in range(SX - 6, SX + 7):
    for z in range(SZ - 6, SZ + 7):
        r = math.hypot(x - SX, z - SZ)
        a = math.degrees(math.atan2(z - SZ, x - SX)) % 360
        if r > 5.3:
            continue
        for y in range(FLOOR - 1, GROUND + 6):
            if get(x, y, z) not in ("_", "stone", "cobblestone") and z <= CZ + 9:
                continue
            if y <= FLOOR:
                put(x, y, z, "stone_bricks" if y == FLOOR and r < 3.6 else backing(x, y, z)) if r < 4.6 else None
            elif r <= 3.55:
                put(x, y, z, ".")
            elif r <= 4.6:
                put(x, y, z, brick(x, min(y, FLOOR + 5), z) if y < GROUND else stone(x, FLOOR + 6, z) if y in (GROUND, GROUND + 5) else brick(x, FLOOR + 4, z))
            elif y <= GROUND and r <= 5.3:
                put(x, y, z, backing(x, y, z)) if y < GROUND - 1 else None
TURN, FIRST = 7.5, 300                               # blocks climbed in one time round, and where it starts
for x in range(SX - 4, SX + 5):
    for z in range(SZ - 4, SZ + 5):
        r = math.hypot(x - SX, z - SZ)
        a = (math.degrees(math.atan2(z - SZ, x - SX)) - FIRST) % 360
        if r > 3.55:
            continue
        if r < 1.2:
            for y in range(FEET, GROUND + 2):
                put(x, y, z, "polished_andesite" if r == 0 else get(x, y, z))
            continue
        for n in range(3):
            climb = (a / 360 + n) * TURN
            half = round(climb * 2)
            y = FLOOR + half // 2
            if half < 1 or half > (GROUND - FLOOR) * 2:
                continue
            if half % 2:
                put(x, y + 1, z, "stone_brick_slab")
                if climb > 2:
                    put(x, y, z, "stone_brick_slab[type=top]") if y > FLOOR and get(x, y, z) == "." else None
            else:
                put(x, y, z, "stone_bricks") if y > FLOOR else None
for x in range(SX - 1, SX + 2):                      # its door off the hall, and the one at the top of it
    for z in range(CZ + 8, SZ - 2):
        for up in range(1, 5):
            put(x, FLOOR + up, z, ".")
        put(x, FLOOR, z, "stone_bricks"), put(x, FLOOR - 1, z, "stone"), put(x, FLOOR + 5, z, "stone_bricks")
    for z in range(SZ - 5, SZ - 2):
        for up in range(1, 4):
            put(x, GROUND + up, z, ".")
        put(x, GROUND, z, "stone_bricks")
for z in range(CZ + 8, SZ - 3):
    for up in range(1, 6):
        for x in (SX - 2, SX + 2):
            if get(x, FLOOR + up, z) in ("_", "stone", "cobblestone", "."):
                put(x, FLOOR + up, z, brick(x, FLOOR + up, z))
for x in range(SX - 4, SX + 5):                      # a grating over the top
    for z in range(SZ - 4, SZ + 5):
        r = math.hypot(x - SX, z - SZ)
        if r <= 3.55:
            put(x, GROUND + 5, z, "iron_bars")
        elif r <= 4.6:
            put(x, GROUND + 6, z, "stone_brick_slab")

# ------------------------------------------------------------------------------------------------ the mouth
for x in range(MOUTH - 1, MOUTH + 4):
    for z in range(CZ - 11, CZ + 12):
        d = z - CZ
        for y in range(FEET, GROUND + 3):
            up = y - FLOOR
            open_ = abs(d) <= 5 and up * 2 <= crown(abs(d), 5, 3, 4.4)
            if x == MOUTH - 1:                       # what stands out from the face: two piers, a cornice, the keystone
                pier = 8 <= abs(d) <= 9
                if pier and y <= GROUND + 1:
                    put(x, y, z, "polished_andesite" if up in (1, GROUND - FLOOR - 1) else "chiseled_stone_bricks" if up == 7 and abs(d) == 8 else stone(x, y, z))
                elif y == GROUND - 1 and abs(d) < 8:
                    put(x, y, z, "stone_brick_stairs[facing=east,half=top]")
                elif abs(d) <= 1 and 8 <= up <= 9:
                    put(x, y, z, "chiseled_stone_bricks" if d == 0 else "polished_andesite_stairs[facing=east,half=top]" if up == 8 else "polished_andesite")
                else:
                    put(x, y, z, ".") if abs(d) <= 7 else None
                continue
            if open_:
                put(x, y, z, ".")
                continue
            r = math.hypot(d / 1.06, max(0, up - 3))
            ring = up <= 3 and 6 <= abs(d) <= 7 or up > 3 and r < 6.9 and x == MOUTH
            if y > GROUND:
                put(x, y, z, "stone_bricks" if y == GROUND + 1 else "stone_brick_slab") if x <= MOUTH + 1 else None
            elif x == MOUTH and ring:
                put(x, y, z, "polished_andesite" if (round(math.degrees(math.atan2(max(0, up - 3), abs(d))) / 14) + (up if up <= 3 else 0)) % 2 else "stone_bricks")
            elif x == MOUTH and 11 <= up <= 12 and abs(d) <= 3:
                put(x, y, z, "smooth_stone")         # the panel with the year on it
            elif x == MOUTH:
                put(x, y, z, brick(x, FLOOR + 2 + h(x, y, z) % 3, z) if smooth_noise(x, y, z, 4, 41) < 0.66 or up < 9 else "mossy_stone_bricks")
            elif x <= MOUTH + 2 and get(x, y, z) in ("_",) and y <= GROUND - 1:
                put(x, y, z, backing(x, y, z))
for z in range(CZ - 5, CZ + 6):
    for x in range(MOUTH - 1, MOUTH + 1):
        put(x, FLOOR, z, "stone_bricks" if x == MOUTH else ballast(x, z))

# ------------------------------------------------------------------------------------------------ the cutting
def bank(x, y, z):
    n = smooth_noise(x, y, z, 5, 42)
    return "mossy_stone_bricks" if n > 0.66 else "stone_bricks" if h(x, y, z, 43) < 60 else "cobblestone" if h(x, y, z, 43) < 74 else "bricks"


SLIP = 15                                            # how far the bank that slid down over the line reaches
for x in range(0, MOUTH):
    for z in range(CZ - 11, CZ + 12):
        d = abs(z - CZ)
        low = FLOOR if d <= 7 else 10 if d == 9 else None
        pier = x % 6 == 2
        for y in range(FLOOR - 1, HEIGHT):
            if d <= 7:
                s = "stone" if y < FLOOR else "." if y > FLOOR else ballast(x, z)
            elif d == 8:
                s = "." if y > 11 else "polished_andesite" if y == 11 else bank(x, y, z)
            elif d == 9:
                s = "." if y > 11 else "grass_block" if y == 11 else "dirt" if y == 10 else bank(x, y, z)
            elif d == 10:
                s = "." if y > GROUND + 1 else "stone_brick_slab" if y == GROUND + 1 else "polished_andesite" if y == GROUND else bank(x, y, z)
            else:
                s = backing(x, y, z) if 5 < y < GROUND else "_"
            if x == MOUTH - 1 and d >= 7:
                if get(x, y, z) != "_" and d <= 9:
                    continue
            if x == MOUTH - 1 and d <= 7 and y > FLOOR:
                continue
            put(x, y, z, s)
        if pier and d == 7:                          # piers up the wall
            for y in range(FEET, 11):
                put(x, y, z, "stone_bricks" if y < 10 else "stone_brick_slab")
        if pier and d == 9 and x < MOUTH - 2:
            for y in range(12, GROUND):
                put(x, y, z, "stone_bricks" if y < GROUND - 1 else "stone_brick_slab")
for x in range(0, MOUTH - 1):                        # the line, out in the weather
    for z in range(CZ - 7, CZ + 8):
        d = z - CZ
        if abs(abs(d) - LINE) <= 1 and x % 2 == 0:
            put(x, FLOOR, z, "stripped_spruce_log[axis=z]")
        elif abs(abs(d) - LINE) > 1 and h(x, 1, z, 44) < 46:
            put(x, FLOOR, z, "grass_block" if h(x, 2, z, 45) < 60 else "coarse_dirt")
        if get(x, FLOOR, z) in ("grass_block", "coarse_dirt") and air(x, FEET, z) and h(x, 3, z, 46) < 44 and not (x > 23 and abs(z - CZ) < 4):  # (nothing where Hugh stands: the last film is there)
            put(x, FEET, z, "short_grass" if h(x, 4, z) < 60 else "fern" if h(x, 4, z) < 80 else "dandelion" if h(x, 4, z) < 88 else "dead_bush")
for x in range(0, SLIP + 3):                         # the bank slid down over it at the west end, a long time ago, and grew over
    for z in range(CZ - 3, CZ + 8):
        top = GROUND - x * (GROUND - FLOOR) / SLIP + 2.4 * (smooth_noise(x, 0, z, 5, 47) - 0.5) - max(0, (CZ - z) * 0.5)
        top = min(GROUND, round(top))
        for y in range(FLOOR, top + 1):
            put(x, y, z, "grass_block" if y == top else "dirt" if y > top - 3 else rock(x, 5, z))
        if top > FLOOR and h(x, 5, z, 48) < 30:
            put(x, top + 1, z, "short_grass" if h(x, 6, z) < 62 else "fern" if h(x, 6, z) < 84 else "poppy" if h(x, 6, z) < 92 else "oxeye_daisy")
for i in range(GROUND - FLOOR + 1):                  # the steps down, along the north wall
    x, y = 1 + i, GROUND - i
    for z in range(CZ - 7, CZ - 4):
        for q in range(FLOOR, y):
            put(x, q, z, bank(x, q, z))
        for q in range(y + 1, HEIGHT):
            put(x, q, z, ".")
        put(x, y, z, "stone_brick_stairs[facing=west]" if y > FLOOR and i else "stone_bricks")
        if y == GROUND:
            put(x, y, z, "stone_bricks"), put(0, y, z, "stone_bricks")
            for q in range(FLOOR, y):
                put(0, q, z, bank(0, q, z))
    if y > FLOOR:
        put(x, y, CZ - 4, bank(x, y, CZ - 4) if h(x, y, 0) < 0 else "stone_bricks")
        for q in range(FLOOR, y):
            put(x, q, CZ - 4, bank(x, q, CZ - 4))
        put(x, y + 1, CZ - 4, "spruce_fence")
        for q in range(y + 2, HEIGHT):
            put(x, q, CZ - 4, ".")
put(1 + GROUND - FLOOR - 1, FEET + 1, CZ - 4, "spruce_fence")
for x in range(2, MOUTH - 2):                        # green on the ledges, hanging down
    for s, side in ((-1, "north"), (1, "south")):
        z = CZ + s * 9
        if air(x, 12, z) and h(x, 1, s, 49) < 70:
            put(x, 12, z, ("fern", "short_grass", "azalea", "flowering_azalea", "short_grass", "fern")[h(x, 2, s) % 6])
        for wall, top in ((8, 10), (10, GROUND - 1)):
            z = CZ + s * (wall - 1)
            if h(x, 3, wall * s, 50) < 44 and x % 6 != 2:
                for y in range(top, top - 2 - h(x, 4, wall) % 5, -1):
                    if air(x, y, z):
                        put(x, y, z, f"vine[{side}=true]")
# The signal at the mouth of it: a post, a ladder, and no arm.
SIGNAL = (28, CZ - 6)
for y in range(FEET, FEET + 9):
    put(SIGNAL[0], y, SIGNAL[1], "polished_deepslate" if y == FEET else "diorite_wall" if y < FEET + 8 else "polished_deepslate_wall")
put(SIGNAL[0], FEET + 9, SIGNAL[1], "lightning_rod[facing=up]")
put(SIGNAL[0], FEET + 6, SIGNAL[1] + 1, "iron_bars"), put(SIGNAL[0], FEET + 6, SIGNAL[1] - 1, "iron_bars")
# The telegraph, down one side.
for x in (20,):
    for y in range(FEET, FEET + 12):
        put(x, y, CZ - 7, "stripped_spruce_log[axis=y]")
    for z in range(CZ - 7, CZ - 4):
        if z != CZ - 7:
            put(x, FEET + 10, z, "spruce_fence")
# Hugh's hut, let into the south bank: a stove, a table, and a hook with nothing on it.
HUT = (17, CZ + 8)
for x in range(HUT[0], HUT[0] + 8):
    for z in range(HUT[1], HUT[1] + 6):
        for y in range(FLOOR - 1, FLOOR + 6):
            edge = x in (HUT[0], HUT[0] + 7) or z in (HUT[1], HUT[1] + 5)
            up = y - FLOOR
            put(x, y, z, "stone" if up < 0 else "spruce_planks" if up == 0 and not edge else "dark_oak_planks" if up == 5 else (brick(x, y, z) if (x + y) % 7 else "stone_bricks") if edge else "." if up < 5 else "spruce_planks")
for x in range(HUT[0], HUT[0] + 8):
    put(x, FLOOR + 5, HUT[1], "polished_andesite") if get(x, 11, HUT[1]) else None
X, Z = HUT[0] + 2, HUT[1]
put(X, FEET, Z, "spruce_door[facing=south,half=lower,hinge=left,open=true]"), put(X, FEET + 1, Z, "spruce_door[facing=south,half=upper,hinge=left,open=true]")
put(X, FLOOR, Z, "stone_bricks")
for a in (4, 5):
    put(HUT[0] + a, FEET + 1, Z, "glass_pane")
    put(HUT[0] + a, FEET, Z - 1, "spruce_trapdoor[facing=north,half=top,open=false]") if air(HUT[0] + a, FEET, Z - 1) else None
    put(HUT[0] + a, FEET + 1, Z - 1, "potted_dandelion" if a == 4 else "potted_red_tulip")
put(HUT[0] + 6, FEET, HUT[1] + 4, "smoker[facing=west,lit=false]"), put(HUT[0] + 6, FEET + 1, HUT[1] + 4, "iron_bars"), put(HUT[0] + 6, FEET + 2, HUT[1] + 4, "iron_bars"), put(HUT[0] + 6, FEET + 3, HUT[1] + 4, "iron_bars")
put(HUT[0] + 4, FEET, HUT[1] + 1, "spruce_slab[type=top]"), put(HUT[0] + 5, FEET, HUT[1] + 1, "spruce_slab[type=top]"), put(HUT[0] + 5, FEET + 1, HUT[1] + 1, "white_candle[candles=1,lit=false]")
put(HUT[0] + 4, FEET, HUT[1] + 2, "spruce_stairs[facing=south]")
put(HUT[0] + 1, FEET, HUT[1] + 4, "brown_bed[facing=west,part=head]"), put(HUT[0] + 2, FEET, HUT[1] + 4, "brown_bed[facing=west,part=foot]")
put(HUT[0] + 4, FEET, HUT[1] + 4, "chest[facing=north] @chest:hut")
put(HUT[0] + 1, FEET, HUT[1] + 2, "lectern[facing=east] @lectern:register")
put(HUT[0] + 1, FEET + 2, HUT[1] + 2, "tripwire_hook[facing=east]")
put(HUT[0] + 3, FEET + 3, HUT[1] + 2, "lantern[hanging=true]")
for y in range(FLOOR + 6, 14):                       # its chimney, up through the ledge
    put(HUT[0] + 6, y, HUT[1] + 1, "bricks" if y < 13 else "campfire[lit=false,signal_fire=false]") if y > 10 else None
# A wagon nobody came back for, on the south line.
W = 15
for x in range(W, W + 6):
    for z in range(CZ + LINE - 1, CZ + LINE + 2):
        rim = x in (W, W + 5) or z != CZ + LINE
        put(x, FEET, z, "polished_blackstone_wall" if x in (W + 1, W + 4) and z != CZ + LINE else "." if z != CZ + LINE else "dark_oak_fence" if x in (W + 1, W + 4) else ".")
        put(x, FEET + 1, z, "dark_oak_planks" if h(x, 1, z) < 80 else "spruce_planks")
        put(x, FEET + 2, z, ("spruce_trapdoor[facing=%s,open=true,half=bottom]" % {CZ + LINE - 1: "south", CZ + LINE + 1: "north"}.get(z, "east" if x == W else "west")) if rim and h(x, 2, z, 51) < 82 else "coal_block" if not rim and h(x, 3, z) < 60 else ".")

# ------------------------------------------------------------------------------------------------ the marks the code reads
def mark(x, y, z, name):
    assert air(x, y, z), (name, x, y, z, get(x, y, z))
    put(x, y, z, "air @" + name)


mark(REFUGES[1] + 2, FEET, CZ - 4, "lever:1")
mark(REFUGES[2] + 2, FEET, CZ - 4, "lever:2")
mark(118, FEET, CZ - 6, "points")
for x, z in ((54, CZ + 4), (70, CZ - 1), (76, CZ + 3), (82, CZ - 3)):
    mark(x, FEET, z, "spawn:line")
mark(124, FEET, CZ, "spawn:signalman")
for x, z in ((103, CZ - 3), (103, CZ + 3), (109, CZ + 6), (109, CZ - 6)):
    mark(x, FEET, z, "spawn:hall")
mark(30, FEET, CZ, "hugh")
for x in range(HALL + 3, FALL - 3, 5):               # the hall is a place to see a blow coming in
    for z in (CZ - 4, CZ + 4):
        glimmer(x, FEET + 3, z, 10)
for x in range(CHAMBER + 1, CHAMBER_END - 6, 4):     # and the carriages' own lamps are lit: it falls on what hangs round them
    for z in (CZ - 5, CZ + 5):
        glimmer(x, FEET + 1, z, 11), glimmer(x, FEET + 6, z, 11)
for x in (FALL - 6, FALL - 2):
    glimmer(x, FEET + 1, CZ - 4, 12), glimmer(x, FEET + 1, CZ + 4, 12)
for x in (FALL - 3, FALL, FALL_END + 1, FALL_END + 4):
    glimmer(x, FEET + 1, HEAD[0] + 1, 13)

if __name__ == "__main__":
    g.connect()
    g.write(OUT, "the_nine_fourteen", anchor=(MOUTH, GROUND, CZ), notes=("The tunnel the 9:14 never came out of. Drafted by tools/draft-nine-fourteen.py: change the script, not this file.",))
    print("wrote", os.path.normpath(OUT))
