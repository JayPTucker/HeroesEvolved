"""Drafts the_freighter.blueprint: the Halcyon Drift, Aurora's dungeon (dungeon/Freighter), lying in a field.

Change this script, never the blueprint: py -3 tools/draft-freighter.py

The numbers are FreighterGeometry's (FreighterGameTests compares them): x runs from the torn bow (0) to the stern (136),
z across her (her middle line is 11), y up from the keel. Layer 2 is the deck plates everyone walks on, level with the
ground outside. Every cell drawn here is sealed ground (dungeon/Sealed), so the outside air round her is left undrawn.
The gates between rooms are the code's (Run.build shuts them); here their passages are plain air.

Cells code reads (markers):
  @breaker:N       the hold's three breakers (levers): 0 on the wall by the deck, 1 and 2 under the ceiling's gantry
  @lurk            where a Strider waits in a cabin; @lurk:gifted is the one with a power
  @spawn:hold      where Striders fold in; @spawn:hauler, @spawn:gifted the engine room's
  @spawn:navigator where she stands at her wheel
  @machine:hold/engine  the machinery an Ability Dampener's field has to reach to calm the room
  @chest:log / @chest:ore / @chest:mess    chests filled each time she is built
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from blueprint_draft import StateGrid  # noqa: E402

LENGTH, WIDTH, HEIGHT = 137, 23, 34
FLOOR, MID = 2, 11
DECK = 16           # the weather deck's plating
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "data", "heroesevolved",
                   "blueprints", "the_freighter.blueprint")

g = StateGrid(LENGTH, HEIGHT, WIDTH)


def h(x, y, z=0, k=0):
    """A stable 0..99 from a cell: patches that look scattered but never change between drafts."""
    v = (x * 73856093) ^ (y * 19349663) ^ (z * 83492791) ^ (k * 2654435761)
    v = (v ^ (v >> 13)) * 1274126177
    return ((v ^ (v >> 16)) & 0x7FFFFFFF) % 100


def put(x, y, z, s):
    if 0 <= x < LENGTH and 0 <= y < HEIGHT and 0 <= z < WIDTH:
        g.put(x, y, z, s)


def get(x, y, z):
    return g.get(x, y, z)


def box(x0, y0, z0, x1, y1, z1, s):
    for y in range(min(y0, y1), max(y0, y1) + 1):
        for z in range(min(z0, z1), max(z0, z1) + 1):
            for x in range(min(x0, x1), max(x0, x1) + 1):
                put(x, y, z, s(x, y, z) if callable(s) else s)


# ------------------------------------------------------------------------------------------------ palettes
def hull(x, y, z):
    """Red below the old waterline, black above, rust weeping down from the deck and the hawse pipes."""
    # Whole plates differ, five long and three high and lapped like bricks, not single blocks: noise reads as camouflage.
    side = z > MID
    n = h((x + (y // 3 % 2) * 2) // 5, y // 3, side)
    streak = h(x, 0, side, 7)
    if streak < 13 and y > 6 + streak:
        return "brown_terracotta" if y > 9 + streak // 2 else "brown_concrete"
    if y < 7:
        return "red_terracotta" if n < 70 else "red_concrete" if n < 88 else "brown_terracotta"
    if y == 7:
        return "white_terracotta" if h(x, y, side) < 88 else "light_gray_terracotta"
    return "black_concrete" if n < 66 else "gray_concrete" if n < 84 else "polished_blackstone"


def plate(x, y, z):
    n = h(x, z, y)
    return "waxed_exposed_cut_copper" if n < 7 else "polished_andesite" if n < 24 else "iron_block" if n < 30 else "smooth_stone"


def wall(x, y, z):
    """Painted plate: a dark kick at the deck, a painted band to shoulder height, pale plate above it, rust run down from the seams."""
    engine, column = 73 <= x <= 97, h(x, 0, z, 3)
    if y <= 3:
        return "polished_deepslate"
    if y <= 5:
        return "waxed_oxidized_cut_copper" if engine else "waxed_weathered_cut_copper"
    if y == 6:
        return "gray_concrete"
    if column < 9 and h(x, y // 2, z, 4) < 70:
        return "light_gray_terracotta"
    return "smooth_stone" if (x + z + y // 3 * 2) // 4 % 3 == 0 else "light_gray_concrete"


def half(x):
    """Half her width at x: a raked bow, straight sides, a rounded stern."""
    if x < 19:
        return min(11, 6 + int(round(5 * math.sin(min(1, x / 18) * math.pi / 2))))
    if x > 127:
        return max(6, 11 - int(round(((x - 127) / 9) ** 2 * 5)))
    return 11


# ------------------------------------------------------------------------------------------------ the hull
for x in range(LENGTH):
    w = half(x)
    top = DECK + (4 if x < 17 else 0)
    for y in range(0, top + 1):
        # The keel narrows below the deck plates.
        ww = w - (2 - y if y < 2 else 0)
        for z in range(MID - ww, MID + ww + 1):
            put(x, y, z, hull(x, y, z) if abs(z - MID) >= ww - 1 or y < 2 else "gray_concrete")

# The torn bow: ragged at the edge, so the way in reads as a wound and not a door.
for x in range(0, 7):
    for y in range(0, DECK + 5):
        for z in range(WIDTH):
            tear = 3.2 + 2.6 * math.sin(y * 1.1 + z * .7) + h(x, y, z, 5) / 45
            if get(x, y, z) != "_" and x < tear and y > FLOOR:
                put(x, y, z, "_")

# ------------------------------------------------------------------------------------------------ rooms cut into her
ROOMS = {"forepeak": (0, 3, 6, 17, 8, 16), "hold": (20, 3, 2, 44, 13, 20), "crew": (47, 3, 2, 71, 6, 20),
         "engine": (74, 3, 2, 96, 11, 20), "after": (99, 3, 2, 125, 14, 20), "locker": (128, 3, 7, 133, 6, 15)}
GATES = [(18, 19), (45, 46), (72, 73), (97, 98), (126, 127), (134, 136)]
for name, (x0, y0, z0, x1, y1, z1) in ROOMS.items():
    box(x0, y0, z0, x1, y1, z1, ".")
    box(max(x0, 0), FLOOR, z0, x1, FLOOR, z1, plate)
    # A lining round it, so walls inside aren't the hull's outside.
    for y in range(y0, y1 + 1):
        for x in range(max(x0, 1) - 1, x1 + 2):
            for z in (z0 - 1, z1 + 1):
                if get(x, y, z) not in ("_", ".") and 0 < z < WIDTH - 1:
                    put(x, y, z, wall(x, y, z))
    for z in range(z0, z1 + 1):
        for y in range(y0, y1 + 1):
            for x in (x0 - 1, x1 + 1):
                if x > 0 and get(x, y, z) not in ("_", "."):
                    put(x, y, z, wall(x, y, z))
for a, b in GATES:
    box(a, 3, 10, b, 6, 12, ".")
    box(a, FLOOR, 10, b, FLOOR, 12, "waxed_exposed_cut_copper")
    # Hazard striping round each doorway.
    for x in (a - 1, b + 1):
        if x >= LENGTH or x < 0:
            continue
        for z in (9, 13):
            for y in range(3, 7):
                if get(x, y, z) not in ("_", "."):
                    put(x, y, z, "yellow_terracotta" if y % 2 else "black_concrete")
        for z in range(9, 14):
            if get(x, 7, z) not in ("_", "."):
                put(x, 7, z, "yellow_terracotta" if z % 2 else "black_concrete")


def lamp(x, y, z):
    put(x, y, z, "waxed_copper_bulb[lit=true]")


def bulkhead_light(x, y, z, state="ochre_froglight"):
    if get(x, y, z) not in ("_", "."):
        put(x, y, z, state)


# ------------------------------------------------------------------------------------------------ 0 the forepeak
# The outside opening: air from the tear to the room, deck plates running out onto the grass.
for x in range(0, 7):
    for z in range(6, 17):
        put(x, FLOOR, z, plate(x, FLOOR, z) if h(x, z, 1) > 18 or x > 3 else "coarse_dirt")
        for y in range(3, 9):
            if get(x, y, z) == "_":
                put(x, y, z, ".")
for z, y in ((6, 3), (6, 4), (7, 3), (16, 3), (16, 4), (15, 3)):
    for x in (9, 10):
        put(x, y, z, "barrel[facing=up]" if (x + z + y) % 3 else "stripped_spruce_wood")
put(12, 3, 16, "chest[facing=north] @chest:log")
put(13, 3, 16, "barrel[facing=up]")
put(11, 3, 16, "stripped_spruce_wood")
for x in range(8, 16):                                  # the anchor chain, run down from the hawse pipe
    if x % 2 == 0:
        put(x, 8, 8, "chain[axis=y]")
        put(x, 7, 8, "chain[axis=y]") if x % 4 == 0 else None
box(14, 3, 6, 16, 3, 7, "iron_block")
put(15, 4, 6, "anvil[facing=east]")
for x in (9, 15):
    lamp(x, 9, MID)

# ------------------------------------------------------------------------------------------------ 1 Number One Hold
X0, Y0, Z0, X1, Y1, Z1 = ROOMS["hold"]
# Frames up the walls, with the light strips the Turn runs up; a warm strip along the deck and one along the ceiling.
for x in range(X0 + 1, X1, 4):
    for z, inner in ((Z0 - 1, Z0), (Z1 + 1, Z1)):
        for y in range(3, Y1 + 1):
            put(x, y, z, "polished_deepslate")
        for y in (4, 8, 12):
            put(x + 2, y, z, "waxed_copper_bulb[lit=true]" if y != 8 else "verdant_froglight")
# The gantry: a walk along both sides and across the far end, high up, with rails.
for x in range(X0, X1 + 1):
    for z in (2, 3, 19, 20):
        put(x, 9, z, "waxed_exposed_copper_grate")
    put(x, 10, 4, "iron_bars[east=true,west=true]") if x < X1 - 2 else None
    put(x, 10, 18, "iron_bars[east=true,west=true]") if x < X1 - 2 else None
for z in range(4, 19):
    put(X1, 9, z, "waxed_exposed_copper_grate")
    put(X1 - 1, 9, z, "waxed_exposed_copper_grate")
for z in range(5, 18):
    put(X1 - 2, 10, z, "iron_bars[north=true,south=true]")
# The way up without the Turn: a ladder in the near corner, in the open.
for y in range(3, 10):
    put(X0, y, 3, "ladder[facing=east]")
put(X0, 9, 3, "ladder[facing=east]")
# Breakers.
put(X0 + 12, 5, Z1, "lever[face=wall,facing=north,powered=false] @breaker:0")
box(X0 + 11, 4, Z1 + 1, X0 + 13, 6, Z1 + 1, "waxed_copper_block")
put(X0 + 6, 13, 2, "lever[face=ceiling,facing=north,powered=false] @breaker:1")
put(X0 + 18, 13, 20, "lever[face=ceiling,facing=north,powered=false] @breaker:2")
for x, z in ((X0 + 6, 2), (X0 + 18, 20)):
    box(x - 1, 14, z, x + 1, 14, z, "waxed_copper_block")
# Cargo made fast to the deck: low cover, and crates chained to the ceiling to stand on once she's turned.
for cx, cz, tall in ((26, 6, 2), (27, 15, 3), (33, 9, 2), (35, 16, 2), (39, 6, 3), (30, 12, 1)):
    for dx in range(2):
        for dz in range(2):
            for dy in range(tall):
                put(cx + dx, 3 + dy, cz + dz, "stripped_spruce_wood" if (dx + dz + dy) % 2 else "barrel[facing=up]")
for cx, cz, deep in ((24, 10, 1), (31, 7, 2), (32, 14, 1), (37, 11, 2)):
    for dx in range(2):
        for dz in range(2):
            for dy in range(deep):
                put(cx + dx, 13 - dy, cz + dz, "stripped_spruce_wood" if (dx + dz + dy) % 2 else "barrel[facing=down]")
# The magnets: two coils sunk in the deck and their pair overhead.
for cx in (29, 37):
    for y, s in ((FLOOR, "waxed_copper_block"), (14, "waxed_copper_block")):
        box(cx - 1, y, MID - 1, cx + 1, y, MID + 1, s)
        put(cx, y, MID, "pearlescent_froglight")
put(29, FLOOR, MID, "pearlescent_froglight @machine:hold")
for x, z in ((X1 - 3, 8), (X1 - 4, 14), (X0 + 14, 11), (X0 + 10, 5), (X0 + 9, 17)):
    put(x, 3, z, "air @spawn:hold") if get(x, 3, z) == "." else None

# ------------------------------------------------------------------------------------------------ 2 the crew deck
X0, Y0, Z0, X1, Y1, Z1 = ROOMS["crew"]
for z in (8, 14):                                       # the passage's walls
    box(X0, 3, z, X1, 6, z, lambda x, y, zz: "stripped_dark_oak_wood" if h(x, y, zz, 2) < 70 else "dark_oak_planks")
box(X0, 3, 9, X1, 3, 13, lambda x, y, z: "red_carpet" if 10 <= z <= 12 and h(x, z, 4) > 24 else ".")
cabins = [47, 53, 59, 65]                               # each five long, a wall between
for i, cx in enumerate(cabins):
    for side in (-1, 1):
        lo, hi = (2, 7) if side < 0 else (15, 20)
        if cx > X0:
            box(cx - 1, 3, lo, cx - 1, 6, hi, lambda x, y, zz: "dark_oak_planks")
        door = 8 if side < 0 else 14
        if i == 3 and side < 0:                         # the last on the port side is the Navigator's (below)
            continue
        dx = cx + 2
        box(dx, 3, door, dx, 5, door, ".")              # a doorway with its door gone
        if i == 2 and side > 0:                         # half of this one is the companionway up to the throne room (below)
            continue
        far = lo if side < 0 else hi
        near = hi if side < 0 else lo
        # A bunk, a locker, a porthole; whatever was on the table is on the floor.
        colour = ("gray", "blue", "green", "brown")[i]
        put(cx, 3, far, f"{colour}_bed[facing=west,part=head]")
        put(cx + 1, 3, far, f"{colour}_bed[facing=west,part=foot]")
        put(cx + 4, 3, far, "barrel[facing=up]")
        put(cx + 4, 4, far, "barrel[facing=up]")
        put(cx + 2, 5, far + side, "black_stained_glass")
        put(cx + 4, 3, near, "spruce_fence")
        put(cx + 4, 4, near, "brown_carpet")
        if (i + (side > 0)) % 2 == 0:
            put(cx + 2, 3, MID - 5 if side < 0 else MID + 5, "air @lurk")
        else:                                           # a light left on where nobody is: the dark cabins are the ones to fear
            put(cx + 3, 6, lo + 2, "lantern[hanging=true]")
put(cabins[3] + 2, 3, 18, "air @lurk:gifted")
put(cabins[2] + 3, 3, 3, "chest[facing=south] @chest:mess")
for x in (49, 55, 61, 67):                              # the passage's lamps still burn, dim ones
    put(x, 7, MID, "waxed_exposed_copper_bulb[lit=true]")
for z in (8, 14):
    for x in (56, 68):
        put(x, 5, z, "redstone_lamp[lit=false]")
# The chart room: her wall of photographs and string, seen from the passage through a doorway cut wide (landfalls/ChartBlock, ChartLayout).
box(67, 3, 8, 69, 5, 8, ".")
for part in range(15):
    put(66 + part % 5, 6 - part // 5, 2, f"heroesevolved:landing_chart[facing=south,part={part}]" + (" @landfalls:chart" if part == 7 else ""))
for x in range(66, 71):                                 # her shelf under it
    put(x, 3, 2, "barrel[facing=south]" if x in (66, 70) else "chiseled_bookshelf[facing=south,slot_0_occupied=true,slot_1_occupied=%s,slot_2_occupied=true,slot_3_occupied=%s,slot_4_occupied=true,slot_5_occupied=%s]"
        % tuple("true" if h(x, k, 3) % 3 else "false" for k in range(3)))
put(65, 3, 4, "lectern[facing=east,has_book=true] @landfalls:book")
put(71, 3, 3, "cartography_table")
put(71, 4, 3, "candle[candles=3,lit=true]")
put(71, 3, 4, "barrel[facing=up]")
put(71, 3, 7, "barrel[facing=up]")
put(65, 3, 7, "barrel[facing=up]")
put(65, 4, 7, "candle[candles=2,lit=true]")
for x in (65, 71):
    put(x, 6, 4, "lantern[hanging=true]")
put(68, 6, 4, "light[level=15]")                        # the lamps' light, gathered on the wall she reads by
box(67, 3, 4, 69, 3, 6, "brown_carpet")

# ------------------------------------------------------------------------------------------------ 2b the throne room
# Between the crew deck's ceiling and the weather deck: her saloon once, and the End has grown down through it from the
# stern end, where the one who leads them sits (newworld/ThroneGeometry; the film as people land shows this very drawing,
# client/newworld/ThroneFilm). People find it with the seat empty, up a stair that is shut until the crew deck is won.
HX0, HY0, HZ0, HX1, HY1, HZ1 = 47, 9, 2, 71, 15, 20
SEAT = 69                                               # the seat; it faces the doors, down her length
RIBS = (51, 56, 61)


def grown(x, z, wide=1.0):
    """How far up a wall the End has come at x: over the ceiling behind the throne, a lip along the floor by the doors."""
    k = (x - HX0) / (HX1 - HX0)
    return HY0 - 2.2 + 10.5 * k ** 1.7 * wide + 1.1 * math.sin(x * .9 + z * 1.7) + .8 * math.sin(x * .37 + z)


def saloon(x, y, z):
    """Her own plate where the End hasn't reached it, and what it is made of where it has."""
    reach = grown(x, z)
    if y < reach - 1.2:
        return "end_stone" if h(x // 2, y // 2, z // 2, 11) < 64 else "end_stone_bricks"
    if y < reach:
        return "purpur_block" if h(x, y, z, 12) < 55 else "end_stone"
    if y <= HY0:
        return "polished_blackstone"
    if y == HY0 + 1:
        return "waxed_weathered_cut_copper"
    return "gray_concrete" if h(x // 3, y // 3, z, 13) < 62 else "cyan_terracotta"


def saloon_floor(x, z):
    if abs(z - MID) <= 1:
        return "obsidian"
    if abs(z - MID) == 2:
        return "crying_obsidian"
    if h(x, z, 14) < (x - 50) * 3.4 - 12:
        return "end_stone" if h(x, z, 15) < 60 else "end_stone_bricks"
    return "polished_deepslate" if h(x // 2, z // 2, 16) < 58 else "deepslate_tiles"


box(HX0, HY0, HZ0, HX1, HY1, HZ1, ".")
for x in range(HX0, HX1 + 1):
    for z in range(HZ0, HZ1 + 1):
        put(x, HY0 - 1, z, saloon_floor(x, z))
    for y in range(HY0, HY1 + 1):
        for z in (HZ0 - 1, HZ1 + 1):
            put(x, y, z, saloon(x, y, z))
for z in range(HZ0, HZ1 + 1):
    for y in range(HY0, HY1 + 1):
        put(HX0 - 1, y, z, saloon(HX0, y, z))
        put(HX1 + 1, y, z, saloon(HX1, y, z))
# Ribs: her frames stand out of the walls and cross the ceiling, and a pillar on either side of the way up to the seat.
for x in RIBS + (66,):
    for z in (HZ0, HZ1):
        for y in range(HY0, HY1):
            put(x, y, z, "purpur_pillar" if y < grown(x, z) else "polished_deepslate")
    for z in range(HZ0, HZ1 + 1):
        put(x, HY1, z, "polished_deepslate" if x < 60 or h(x, z, 17) < 45 else "obsidian")
for x in RIBS:
    for z, way in ((6, "south"), (16, "north")):
        put(x, HY0, z, "polished_blackstone_bricks")
        for y in range(HY0 + 1, HY1):
            put(x, y, z, "purpur_pillar" if y < grown(x, z, 1.5) + 1 else "polished_deepslate")
        put(x, HY1 - 1, z, "chiseled_polished_blackstone")
        put(x, HY0 + 3, z + (1 if way == "south" else -1), f"end_rod[facing={way}]")
        for dx, dz, facing in ((-1, 0, "east"), (1, 0, "west"), (0, -1, "south"), (0, 1, "north")):
            put(x + dx, HY0, z + dz, f"polished_blackstone_brick_stairs[facing={facing}]")
# Lamps of its own hung down the sides, on her own chain.
for x in (53, 58):
    for z in (4, 18):
        put(x, HY1, z, "chain[axis=y]")
        put(x, HY1 - 1, z, "chain[axis=y]")
        put(x, HY1 - 2, z, "pearlescent_froglight")
        put(x, HY1 - 3, z, "purpur_slab[type=top]")
# What it is raised on: two steps the whole width of the aisle, then two more.
for x in range(65, HX1 + 1):
    for z in range(4, 19):
        put(x, HY0, z, "end_stone_bricks" if h(x, z, 18) < 70 else "end_stone")
for z in range(5, 18):
    put(64, HY0, z, "end_stone_brick_stairs[facing=east]")
for x in range(68, HX1 + 1):
    for z in range(7, 16):
        put(x, HY0 + 1, z, "obsidian" if abs(z - MID) <= 1 else "purpur_block")
for z in range(7, 16):
    put(67, HY0 + 1, z, "purpur_stairs[facing=east]")
# The light it sits against: a disc in the wall at its back, so whoever is in the seat is a shape with eyes in it.
for z in range(HZ0, HZ1 + 1):
    for y in range(HY0, HY1 + 1):
        d = math.hypot(z - MID, y - 13)
        if d < 3.3 and (abs(z - MID) < 3 or y > 12):         # (never a corner of it low down, showing past the horns)
            put(HX1 + 1, y, z, "pearlescent_froglight")
        elif d < 4.4:
            put(HX1 + 1, y, z, "crying_obsidian" if h(y, z, 19) < 45 else "obsidian")
        elif d < 5.3:
            put(HX1 + 1, y, z, "purpur_block")
# The seat, and the horns that stand up on either side of whoever is in it: her own black plate, bent.
put(SEAT, HY0 + 2, MID, "obsidian")
for s in (-1, 1):
    put(SEAT, HY0 + 2, MID + s, "polished_deepslate")
    put(SEAT - 1, HY0 + 2, MID + s, "polished_deepslate_stairs[facing=east,half=top]")
    for x in (SEAT - 1, SEAT):
        put(x, HY0 + 3, MID + s, "polished_deepslate_slab")
for dz, top in ((0, 12), (1, 12), (2, 13), (3, 15)):
    for s in (-1, 1):
        for y in range(HY0 + 2, top + 1):
            if dz == 3 and y < 13:
                continue
            put(SEAT + 1, y, MID + dz * s, "obsidian" if y < top else "polished_blackstone_bricks")
for s in (-1, 1):
    put(SEAT + 1, 12, MID + 3 * s, f"polished_blackstone_brick_stairs[facing={'north' if s > 0 else 'south'},half=top]")
# What came through with them, never quite down: pieces of the End on chain either side of it.
for x, z, n, s in ((65, 4, 2, "end_stone"), (68, 18, 1, "end_stone"), (63, 18, 1, "obsidian"), (70, 4, 2, "obsidian")):
    for y in range(n):
        put(x, HY1 - y, z, "chain[axis=y]")
    put(x, HY1 - n, z, s)
    put(x, HY1 - n - 1, z, "amethyst_cluster[facing=down]")
# The doors the runner comes in by: onto the first hold's gantry, and barred on this side ever since.
for y in range(HY0 + 1, HY0 + 5):
    for z in range(MID - 1, MID + 2):
        put(46, y, z, "waxed_oxidized_cut_copper" if y in (HY0 + 1, HY0 + 4) else "waxed_oxidized_copper")
        put(45, y, z, "iron_block" if y in (HY0 + 2, HY0 + 3) else "waxed_oxidized_cut_copper")
for x in (45, 46):
    for z in (MID - 2, MID + 2):
        for y in range(HY0, HY0 + 6):
            put(x, y, z, "yellow_terracotta" if y % 2 else "black_concrete")
    for z in range(MID - 1, MID + 2):
        put(x, HY0 + 5, z, "yellow_terracotta" if z % 2 else "black_concrete")
        put(x, HY0, z, "polished_blackstone_bricks")
for z in range(MID - 1, MID + 2):                       # a step down from the gantry's height, and the bar across them
    put(47, HY0, z, "polished_blackstone_brick_stairs[facing=west]")
    put(47, HY0 + 2, z, "chain[axis=z]")
# The companionway: up from the crew deck through the cabin on the starboard side with nobody in it.
box(58, 3, 19, 63, 6, 20, ".")
for x, top in ((61, 7), (60, 8), (59, 9), (58, 10)):    # (headroom over each step, and no more of the floor above than that)
    box(x, 7, 19, x, top, 20, ".")
box(59, 3, 18, 63, 6, 18, wall)
box(62, 3, 18, 63, 5, 18, ".")
box(58, 3, 19, 58, 6, 20, wall)
for i, x in enumerate((62, 61, 60, 59, 58)):
    for z in (19, 20):
        for y in range(3, 3 + i):
            put(x, y, z, "gray_concrete" if i < 3 else "end_stone")
        put(x, 3 + i, z, ("waxed_exposed_cut_copper_stairs" if i < 2 else "end_stone_brick_stairs") + "[facing=west]")
put(61, 5, 21, "pearlescent_froglight")
for x in range(58, 62):                                 # a rail round the well
    put(x, HY0, 18, "polished_blackstone_wall")
put(61, HY0, 19, "polished_blackstone_wall")
# The cabin that is left: a bunk, and a table with nothing on it.
put(59, 3, 17, "green_bed[facing=west,part=head]")
put(60, 3, 17, "green_bed[facing=west,part=foot]")
put(59, 3, 15, "barrel[facing=up]")
put(59, 4, 15, "barrel[facing=up]")
put(63, 3, 15, "spruce_fence")
put(63, 4, 15, "brown_carpet")
put(62, 6, 16, "lantern[hanging=true]")

# ------------------------------------------------------------------------------------------------ 3 the engine room
X0, Y0, Z0, X1, Y1, Z1 = ROOMS["engine"]
for ez in (6, 14):                                      # two great engines, a walk between and round them
    box(X0 + 4, 3, ez, X0 + 17, 5, ez + 2, lambda x, y, z: ("polished_deepslate", "waxed_oxidized_cut_copper", "gray_concrete")[y - 3])
    box(X0 + 5, 6, ez + 1, X0 + 16, 6, ez + 1, "polished_deepslate")
    for x in range(X0 + 5, X0 + 17, 3):
        put(x, 6, ez, "waxed_copper_block")
        put(x, 6, ez + 2, "waxed_copper_block")
        put(x, 7, ez + 1, "lightning_rod[facing=up]")
    for x in (X0 + 6, X0 + 11, X0 + 15):
        put(x, 4, ez if ez == 14 else ez + 2, "shroomlight")
# Gaps in the engines where the steam lanes cross (FreighterGeometry.STEAM_X), so a jet runs wall to wall.
for sx in (78, 83, 88, 93):
    for x in (sx - 1, sx, sx + 1):
        box(x, 3, 6, x, 8, 16, ".")
    for z, facing in ((1, "south"), (21, "north")):
        for y in (3, 4, 5):
            put(sx, y, z, "waxed_oxidized_copper_grate")
        put(sx - 1, 4, z, "waxed_copper_block")
        put(sx + 1, 4, z, "waxed_copper_block")
        put(sx, 6, z, "redstone_lamp[lit=false]")
    for x in (sx - 1, sx, sx + 1):
        for z in range(2, 21):
            if get(x, FLOOR, z) != "_":
                put(x, FLOOR, z, "waxed_weathered_copper_grate" if x == sx else plate(x, FLOOR, z))
for x in range(X0, X1 + 1):                             # pipes overhead
    for z, s in ((3, "waxed_copper_block"), (19, "waxed_oxidized_copper")):
        put(x, 10, z, s if x % 5 else "polished_deepslate")
    put(x, 11, 5, "chain[axis=x]")
for x in (X0 + 2, X0 + 8, X0 + 14, X0 + 20):
    lamp(x, 12, MID)
    put(x, 12, 4, "waxed_exposed_copper_bulb[lit=true]")
    put(x, 12, 18, "waxed_exposed_copper_bulb[lit=true]")
put(X0 + 9, FLOOR, MID, "pearlescent_froglight @machine:engine")
put(X1 - 6, 3, 9, "air @spawn:hauler")
put(X1 - 6, 3, 13, "air @spawn:hauler")
put(X1 - 2, 3, MID, "air @spawn:gifted")
put(X0 + 1, 3, 20, "furnace[facing=north,lit=false]")
put(X0 + 2, 3, 20, "furnace[facing=north,lit=false]")
put(X0 + 3, 3, 20, "coal_block")

# ------------------------------------------------------------------------------------------------ 4 the after hold
X0, Y0, Z0, X1, Y1, Z1 = ROOMS["after"]
CX, CZ = 112, 11
for x in range(X0, X1 + 1):                             # the deck: dark plates, a pale ring where the rose is drawn
    for z in range(Z0, Z1 + 1):
        d = math.hypot(x - CX, z - CZ)
        s = "polished_deepslate" if h(x, z, 9) < 72 else "deepslate_tiles"
        if 8 <= d < 9:
            s = "waxed_exposed_cut_copper"
        elif d < 1.2:
            s = "waxed_copper_block" if d < .5 else "waxed_copper_bulb[lit=true]"   # she stands in their light
        put(x, FLOOR, z, s)
for i in range(16):                                     # lamps let into the deck round the ring, two to a point of the rose: she is lit from below
    a = math.pi * 2 * (i + .5) / 16
    put(round(CX + math.cos(a) * 8.4), FLOOR, round(CZ + math.sin(a) * 8.4), "waxed_exposed_copper_bulb[lit=true]")
for px, pz in ((103, 5), (121, 5), (103, 17), (121, 17)):   # the coils' pads
    box(px - 1, FLOOR, pz - 1, px + 1, FLOOR, pz + 1, "waxed_copper_block")
    put(px, FLOOR, pz, "pearlescent_froglight")
for x in range(X0 + 1, X1, 5):                          # frames, their lamps, and the strips the Turn runs up
    for z in (1, 21):
        for y in range(3, 15):
            put(x, y, z, "polished_deepslate")
        for y in (4, 9, 13):
            if x + 2 <= X1:
                put(x + 2, y, z, "waxed_copper_bulb[lit=true]" if y != 9 else "verdant_froglight")
# The bridge, fallen through the deck: its wheelhouse on its side against the far bulkhead, high on the wall, out of the way.
for z in range(5, 18):
    for y in range(9, 15):
        if h(z, y, 0, 6) < 74 or y > 12:
            put(125, y, z, "white_concrete" if y > 9 else "light_gray_concrete")
        if y in (11, 12) and z % 2 == 0:
            put(125, y, z, "light_blue_stained_glass")
for z in range(7, 16):
    for y in range(11, 15):
        if h(z, y, 3, 6) < 62:
            put(124, y, z, "white_concrete")
for z in (8, 11, 14):
    put(125, 10, z, "ochre_froglight")
for x, z, n in ((108, 4, 4), (116, 18, 5), (119, 8, 3), (105, 13, 3)):   # cables hanging where it came through
    for y in range(n):
        put(x, 14 - y, z, "chain[axis=y]")
for x in (104, 112, 120):
    for z in (6, 16):
        put(x, 15, z, "ochre_froglight")
put(118, 3, MID, "air @spawn:navigator")

# ------------------------------------------------------------------------------------------------ 5 the locker
put(130, 3, 7, "chest[facing=south] @chest:ore")
put(132, 3, 15, "chest[facing=north] @chest:ore")
put(128, 3, 7, "barrel[facing=up]")
put(133, 3, 7, "barrel[facing=up]")
put(133, 4, 7, "lantern[hanging=false]")
put(128, 3, 15, "barrel[facing=up]")
lamp(131, 7, MID)
box(128, 7, 8, 133, 7, 14, lambda x, y, z: get(x, y, z) if get(x, y, z).startswith("waxed_copper_bulb") else wall(x, y, z))

# ------------------------------------------------------------------------------------------------ on deck
def rail(x, y, z):
    if get(x, y, z) == "_":
        put(x, y, z, "iron_bars[east=true,west=true]" if z != MID else "iron_bars")


for x in range(18, 134):                                # deck plates over everything, rails along both sides
    w = half(x)
    for z in range(MID - w, MID + w + 1):
        put(x, DECK, z, "waxed_weathered_cut_copper" if h(x // 3, z // 3, 8) < 10 else "polished_andesite" if h(x // 5, z // 3, 9) < 60 else "gray_concrete")
    if x % 9 not in (3, 4):
        rail(x, DECK + 1, MID - w)
        rail(x, DECK + 1, MID + w)
for x0, x1 in ((23, 41), (102, 122)):                   # hatch covers over the holds; the after one is stove in, and wedged
    broken = x0 > 100
    for x in range(x0, x1 + 1):
        for z in range(5, 18):
            edge = x in (x0, x1) or z in (5, 17)
            if broken and not edge and h(x, z, 3) < 45:
                put(x, DECK, z, "white_concrete" if h(x, z, 4) < 50 else "gray_concrete")
                continue
            put(x, DECK + 1, z, "cyan_terracotta" if edge else "waxed_exposed_cut_copper" if (x - x0) % 5 else "gray_concrete")
for mx in (48, 72):                                     # two masts with their derricks
    for y in range(DECK + 1, DECK + 15):
        put(mx, y, MID, "white_concrete" if y % 4 else "yellow_terracotta")
    for i in range(1, 11):
        yy = DECK + 4 + i // 2
        for s in (-1, 1):
            put(mx + s * i, yy, MID, "yellow_terracotta" if i % 3 else "black_concrete")
    put(mx, DECK + 15, MID, "sea_lantern")
    box(mx - 1, DECK + 1, MID - 1, mx + 1, DECK + 1, MID + 1, "gray_concrete")
# The stump of her bridge behind the after hold's hatch, and the funnel.
for y in range(DECK + 1, DECK + 8):
    for x in range(125, 133):
        for z in range(5, 18):
            shell = x in (125, 132) or z in (5, 17)
            ragged = DECK + 3 + h(x // 2, z // 2, 0, 4) // 18
            if not shell and y > DECK + 1:
                continue
            if y <= ragged:
                put(x, y, z, "white_concrete" if h(x, y, z, 1) < 74 else "light_gray_terracotta" if h(x, y, z, 1) < 90 else "brown_terracotta")
for y in range(DECK + 1, DECK + 13):
    for x in range(84, 91):
        for z in range(8, 15):
            d = math.hypot(x - 87, (z - MID))
            if d < 3.6 and (d > 2.3 or y == DECK + 1):
                band = DECK + 7 <= y <= DECK + 9
                put(x, y, z, "yellow_terracotta" if band else "black_concrete" if y > DECK + 10 else "red_terracotta" if h(x, y, z) < 70 else "brown_terracotta")
for x in range(76, 82):                                 # a boat still in its davits, another gone
    for z in range(18, 21):
        put(x, DECK + 2, z, "orange_terracotta" if x in (76, 81) or z != 19 else "spruce_planks")
for x in (77, 80):
    put(x, DECK + 1, 19, "polished_deepslate_wall")
# The forecastle: a breakwater, the windlass, her name on both bows in raised white.
for z in range(MID - 9, MID + 10):
    if get(16, DECK + 4, z) != "_" and get(16, DECK + 5, z) == "_":
        put(16, DECK + 5, z, "gray_concrete")
box(10, DECK + 5, MID - 2, 12, DECK + 5, MID + 2, "polished_deepslate")

# Every cell of hollow shell left inside her is filled above, so there is nowhere in her that is neither room nor wall.
g.write(OUT, "the_freighter", anchor=(0, 0, 0), notes=(
    "The Halcyon Drift, Aurora's dungeon. Drafted by tools/draft-freighter.py: change the script, not this file.",))
print("wrote", os.path.normpath(OUT))
