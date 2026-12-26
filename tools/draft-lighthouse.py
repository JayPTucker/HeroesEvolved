"""Drafts the_lighthouse.blueprint: the lighthouse with no sea (dungeon/Lighthouse), standing on dry land with its lamp lit.

Change this script, never the blueprint: py -3 tools/draft-lighthouse.py

The numbers are LighthouseGeometry's (LighthouseGameTests compares them). It is round, so nearly everything here asks how far a
cell is from the middle (CX, CZ) and at which angle: 0 is east (+x), a quarter turn is south (+z). y goes up from the cellar's floor.
  cellar floors    0, 8, 16      Sunborn's half: nine pods, the oil store, the works
  the house        24, 38, 52    the hall (24 is the ground outside), the bunks, the watch room
  the lamp room    66            boards, four posts, three mirrors, the lamp in the middle
Down the middle goes the light: every floor of the house has glass there, and every floor of the cellar a grate.
A stair winds up the wall from each floor to the next, behind bars; the gate at its foot is the code's (Run.build shuts it).
Every cell drawn is sealed ground (dungeon/Sealed), so the air outside is left undrawn.

Cells code reads (markers):
  @pod:N           the lower half of pod N (0 to 8 theirs, 9 Sunborn's)
  @burn:N          the plates Sunborn burns through, in the roof of cellar floor N
  @mirror:N        the foot of the mirror on floor N of the house; @lampmirror:N the three in the lamp room
  @rung:N          the last of the ladder under each: the code puts one more over it once the plate is gone
  @spawn:hall, @spawn:bunks, @spawn:watch, @spawn:store, @spawn:works, @spawn:keeper
  @chest:<table>   chests filled each time it is built
"""
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from blueprint_draft import StateGrid  # noqa: E402

OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "src", "main", "resources", "data", "heroesevolved", "blueprints", "the_lighthouse.blueprint")
# The tower's middle: west of it lies the jetty.
LONG, WIDE, HEIGHT, CX, CZ = 62, 35, 97, 44, 17
CELLAR, HOUSE, LAMP, RISE = (0, 8, 16), (24, 38, 52), 66, 14
TOP = 91            # where the roof comes to its point
GROUND = 24
IN = 9.6            # how far the rooms of the house reach
DEEP = 11.6         # and those of the cellar
STAIR = 7.0         # the stair keeps outside this, behind bars
ARC = 210           # degrees a stair takes to climb one floor
FOOT = (0, 270, 180)    # where each starts
g = StateGrid(LONG, HEIGHT, WIDE)


def h(x, y, z=0, k=0):
    v = (x * 73856093) ^ (y * 19349663) ^ (z * 83492791) ^ (k * 2654435761)
    v = (v ^ (v >> 13)) * 1274126177
    return ((v ^ (v >> 16)) & 0x7FFFFFFF) % 100


def put(x, y, z, s):
    if 0 <= x < LONG and 0 <= y < HEIGHT and 0 <= z < WIDE:
        g.put(x, y, z, s)


def get(x, y, z):
    return g.get(x, y, z) if 0 <= x < LONG and 0 <= y < HEIGHT and 0 <= z < WIDE else "_"


def far(x, z):
    return math.hypot(x - CX, z - CZ)


def turn(x, z):
    return math.degrees(math.atan2(z - CZ, x - CX)) % 360


def at(deg, r):
    return CX + round(math.cos(math.radians(deg)) * r), CZ + round(math.sin(math.radians(deg)) * r)


CELLS = [(x, z, far(x, z), turn(x, z)) for x in range(CX - 17, CX + 18) for z in range(WIDE)]


def facing(deg):
    """The compass way that angle points."""
    return ("east", "south", "west", "north")[round((deg % 360) / 90) % 4]


OPP = {"east": "west", "west": "east", "north": "south", "south": "north"}


# ------------------------------------------------------------------------------------------------ what it is made of
def patch(x, y, z, s=3, k=0):
    """The same number for a whole patch of wall, so wear comes in patches and not in speckles."""
    a = round(turn(x, z) / 360 * 72) // s
    return h(a, y // 2, 0, k)


def stone(x, y, z):
    n = patch(x, y, z, 2)
    return "mossy_stone_bricks" if n < 26 - (y - GROUND) * 3 else "cracked_stone_bricks" if n < 40 else "stone_bricks"


def white(x, y, z):
    """Lime wash, gone in patches down to the stone, and grey where the rain runs."""
    n = patch(x, y, z)
    return "stone_bricks" if n < 7 else "light_gray_concrete_powder" if n < 17 else "calcite" if n < 45 else "white_concrete_powder" if h(x, y, z, 2) < 30 else "white_concrete"


def red(x, y, z):
    n = patch(x, y, z, 3, 5)
    return "stone_bricks" if n < 6 else "granite" if n < 14 else "red_terracotta" if n < 52 else "bricks" if n < 62 else "red_concrete" if n < 80 else "red_concrete_powder"


def skin(x, y, z):
    if y < GROUND + 4:
        return stone(x, y, z)
    if y >= LAMP - 5:
        return "polished_andesite" if y >= LAMP - 1 else "stone_bricks" if h(x, y, z) < 85 else "cracked_stone_bricks"
    band = (y - GROUND - 4) // BAND
    return "polished_andesite" if (y - GROUND - 4) % BAND == 0 and band else white(x, y, z) if band % 2 == 0 else red(x, y, z)


BAND = 9


def outer(y):
    """How far the wall reaches at a height: it narrows as it climbs, then steps out again under the lamp room."""
    if y < GROUND:
        return 14.0
    if y < GROUND + 2:
        return 14.6
    if y < GROUND + 4:
        return 13.6
    if y < LAMP - 5:
        band, course = divmod(y - GROUND - 4, BAND)
        return 12.6 - band * 0.45 + (0.5 if course == 0 and band else 0)
    return min(16.4, 11.6 + (y - LAMP + 5) * 0.96)


# ------------------------------------------------------------------------------------------------ walls and floors
BOARDS = ("spruce_planks", "spruce_planks", "stripped_spruce_wood", "dark_oak_planks")


def boards(x, y, z):
    """Boards laid east and west, each four long, so the seams don't line up."""
    return BOARDS[h((x + z % 3 * 2) // 4, y, z, 7) % 4]


def plates(x, y, z):
    n = h((x + z % 2) // 2, y, z // 2, 3)
    return "polished_deepslate" if n < 46 else "deepslate_tiles" if n < 80 else "cracked_deepslate_tiles" if n < 90 else "polished_basalt[axis=x]"


for y in range(0, LAMP + 1):
    for x, z, r, a in CELLS:
        if r > outer(y):
            continue
        if y < GROUND:
            put(x, y, z, "deepslate_bricks" if h(x, y, z) < 70 else "cracked_deepslate_bricks" if h(x, y, z) < 84 else "deepslate_tiles")
        elif r > outer(y) - 1.01:
            put(x, y, z, skin(x, y, z))
        else:
            # inside: brick below the rail, plaster over it
            put(x, y, z, "stone_bricks" if h(x, y, z, 9) < 82 else "cracked_stone_bricks")
for base, top in [(0, 8), (8, 16), (16, 24), (24, 38), (38, 52), (52, 66)]:
    for x, z, r, a in CELLS:
        if r > (IN if base >= GROUND else DEEP):
            continue
        for y in range(base + 1, top):
            put(x, y, z, ".")
        put(x, base, z, plates(x, base, z) if base < GROUND else "polished_andesite" if base == GROUND and (x + z) % 2 else "stone" if base == GROUND else boards(x, base, z))
for x, z, r, a in CELLS:
    if r <= outer(LAMP):
        put(x, LAMP, z, boards(x, LAMP, z) if r <= 11.6 else "polished_andesite")

# Rings: a beam under each floor of the house, a rail of darker brick at the hand's height.
for floor in (38, 52, 66):
    for x, z, r, a in CELLS:
        if IN - 1 < r <= IN and round(a / 15) % 2 == 0:
            put(x, floor - 1, z, "stripped_dark_oak_wood")
for floor in (0, 8, 16):
    for x, z, r, a in CELLS:
        if DEEP - 1 < r <= DEEP and round(a / 18) % 2 == 0:
            # (Nobody sees a corner of the ring with stone on all four sides, and a wall block there never settles.)
            seen = any(far(x + dx, z + dz) <= DEEP - 1 for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            for y in range(floor + 1, floor + 8):
                put(x, y, z, "deepslate_tile_wall" if seen and y not in (floor + 1, floor + 7) else "polished_deepslate")

# The middle: glass on every floor of the house, ringed in copper; grates in the cellar.
for floor in (*CELLAR, *HOUSE, LAMP):
    for x, z, r, a in CELLS:
        if r < 1.9:
            put(x, floor, z, "waxed_copper_grate" if floor < GROUND else "glass" if floor < LAMP else "glass")
        elif r < 2.9:
            put(x, floor, z, "waxed_cut_copper" if floor >= GROUND else "waxed_oxidized_cut_copper" if h(x, floor, z) < 55 else "waxed_weathered_cut_copper")
for x, z, r, a in CELLS:
    if r < 1.9:
        put(x, 0, z, "polished_deepslate")

# ------------------------------------------------------------------------------------------------ the stairs
for n, base in enumerate(HOUSE):
    a0 = FOOT[n]
    for x, z, r, a in CELLS:
        s = (a - a0) % 360
        if r <= STAIR - 1.0 or r > IN:
            continue
        # The gate stands across the foot, on the line itself.
        line = (x == CX) if a0 == 270 else (z == CZ)
        ahead = {0: x > CX, 270: z < CZ, 180: x < CX}[a0]
        rail = r < STAIR
        if line and ahead:
            if rail:
                for y in range(base + 1, base + RISE):
                    put(x, y, z, "polished_andesite" if y in (base + 1, base + 4) else "stone_bricks")
            else:
                for y in range(base + 4, base + RISE):
                    put(x, y, z, "polished_andesite" if y == base + 4 else "iron_bars")
            continue
        if not 0 < s < ARC + 6:
            continue
        climb = min(RISE, RISE * s / ARC)
        half = max(1, round(climb * 2))          # half blocks over this floor
        top = base + half // 2                   # the last whole block
        if s >= ARC:
            continue
        if rail:
            # bars from the tread to the ceiling
            for y in range(base + 1, base + RISE):
                over = y - base
                put(x, y, z, "stone_bricks" if over <= climb - 2 and climb < 3.2 else "." if over < climb - 1.5 else "polished_andesite" if over < climb + .2 else "iron_bars")
            continue
        for y in range(base + 1, base + RISE):
            put(x, y, z, ".")
        low = base + 1 if climb < 3.2 else top - 1
        for y in range(low, top + 1):
            if y > base:
                put(x, y, z, "stone_bricks" if y == top or climb < 3.2 else "smooth_stone_slab[type=top]" if y == low else "stone_bricks")
        if half % 2 and top + 1 <= base + RISE:
            put(x, top + 1, z, "stone_brick_slab")
        # open the floor over the last of it
        if climb > RISE - 3.4:
            for y in range(base + RISE, base + RISE + 1):
                if top + (half % 2) < y:
                    put(x, y, z, ".")
    # a rail round the opening upstairs
    up = base + RISE
    for x, z, r, a in CELLS:
        s = (a - a0) % 360
        open_ = lambda q, w: STAIR <= far(q, w) <= IN and 0 < (turn(q, w) - a0) % 360 < ARC and RISE * ((turn(q, w) - a0) % 360) / ARC > RISE - 3.4
        if open_(x, z) or r > IN or get(x, up + 1, z) != ".":
            continue
        beside = any(open_(x + i, z + j) for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        if beside and s < ARC - 1:
            put(x, up + 1, z, "polished_andesite_slab @rail" if False else "iron_bars")

# ------------------------------------------------------------------------------------------------ the way in
for y in range(GROUND + 1, GROUND + 5):
    for z in range(CZ - 1, CZ + 2):
        for x in range(CX - 16, CX - 8):
            if get(x, y, z) not in ("_", "."):
                put(x, y, z, "." if y < GROUND + 4 else "polished_andesite")
for z in (CZ - 2, CZ + 2):
    for y in range(GROUND + 1, GROUND + 5):
        x = next(q for q in range(CX - 17, CX) if get(q, y, CZ + 3) not in ("_", "."))
        put(x, y, z, "chiseled_stone_bricks" if y == GROUND + 4 else "polished_andesite")

# Windows, deep in the wall, one over the other: they look north, south and to the corners.
for floor in HOUSE:
    for deg in (40, 90, 140, 220, 270, 320):
        for up in (6, 7, 8, 9):
            for r in [q / 2 for q in range(20, 32)]:
                x, z = at(deg, r)
                if get(x, floor + up, z) in ("_", "."):
                    continue
                put(x, floor + up, z, "." if r < outer(floor + up) - 1.6 or r > outer(floor + up) - .9 else "gray_stained_glass_pane")

# ------------------------------------------------------------------------------------------------ the lamp room
for x, z, r, a in CELLS:
    for y in range(LAMP + 1, LAMP + 12):
        if r <= 11.5:
            put(x, y, z, ".")
        elif r <= 12.6:
            post = min((a - q) % 360 for q in range(0, 360, 30)) < 4.5 or min((q - a) % 360 for q in range(0, 360, 30)) < 4.5
            put(x, y, z, "polished_blackstone_bricks" if y <= LAMP + 1 or y == LAMP + 11 else "waxed_oxidized_cut_copper" if post else "glass")
    if 12.6 < r <= outer(LAMP):
        put(x, LAMP + 1, z, "polished_blackstone_wall" if r > outer(LAMP) - 1.05 and round(a / 7.5) % 4 == 0 else "iron_bars" if r > outer(LAMP) - 1.05 else "_")
for n in range(4):                                       # the four posts
    x, z = at(45 + n * 90, 6.2)
    for y in range(LAMP + 1, LAMP + 11):
        put(x, y, z, "waxed_cut_copper" if y in (LAMP + 1, LAMP + 10) else "polished_blackstone_bricks")
# The roof: a copper dome with a ball and a rod, gone green, over a ceiling of dark boards.
for x, z, r, a in CELLS:
    if r <= 11.5:
        put(x, LAMP + 11, z, "dark_oak_planks" if round(a / 15) % 2 or r < 2 else "stripped_dark_oak_wood")
    for y in range(LAMP + 12, TOP):
        up = y - (LAMP + 12)
        # steep at the foot, hollow in the middle, and up to a point: a hat and not a ball
        edge = 13.9 * (1 - up / (TOP - LAMP - 12)) ** 1.25 + (0.5 if up == 0 else 0.6)
        if r <= edge and (r > edge - 2.4 or up > 9):
            n = h(x // 2, y // 2, z // 2, 4)
            put(x, y, z, "waxed_oxidized_cut_copper" if round(a / 15) % 4 == 0 else "waxed_oxidized_copper" if n < 72 else "waxed_weathered_copper")
        elif r <= edge:
            put(x, y, z, ".")
for i, s in enumerate(("waxed_weathered_copper", "waxed_oxidized_copper", "waxed_oxidized_copper", "lightning_rod[facing=up]")):
    put(CX, TOP + i, CZ, s)

# ------------------------------------------------------------------------------------------------ what is in it
def wall(floor, deg, up=1, inside=IN):
    """The cell against the wall at that angle, and the way out of the wall there."""
    for q in range(60, 0, -1):
        x, z = at(deg, inside * q / 50)
        if get(x, floor + up, z) == ".":
            return x, z, facing(deg + 180)
    raise ValueError(deg)


def mark(x, y, z, name):
    assert get(x, y, z) in (".", "_") or get(x, y, z).startswith("air"), (name, x, y, z, get(x, y, z))
    put(x, y, z, "air @" + name)


# --- the hall: a table laid for nine, his oilskins on their pegs, and sand by the door, with no beach in two hundred miles
F = 24
for x in range(CX - 12, CX - 2):
    for z in range(CZ - 1, CZ + 2):
        if get(x, F + 1, z) == "." and h(x, z, 0, 11) < 64 - (x - CX + 12) * 6:
            put(x, F + 1, z, "sand" if h(x, z, 0, 12) < 18 and x < CX - 9 else "light_gray_carpet" if h(x, z, 0, 13) < 30 else "air")
for i, deg in enumerate((228, 238, 248, 258)):                          # oilskins
    x, z, way = wall(F, deg, 3)
    behind = {"south": (0, -1), "north": (0, 1), "east": (-1, 0), "west": (1, 0)}[way]
    if get(x + behind[0], F + 3, z + behind[1]) not in (".", "_"):
        put(x, F + 3, z, f"yellow_wall_banner[facing={way}]")
for x in range(CX - 4, CX + 5):                                          # the table, along the north side
    put(x, F + 1, CZ - 5, "stripped_dark_oak_log[axis=x]" if x in (CX - 4, CX + 4) else "dark_oak_slab[type=top]")
    put(x, F + 2, CZ - 5, "white_candle[candles=1,lit=false]" if x in (CX - 2, CX + 2) else "white_carpet")
for x in range(CX - 4, CX + 5, 2):
    put(x, F + 1, CZ - 7, "spruce_stairs[facing=north]")
    if x < CX + 4:
        put(x + 1, F + 1, CZ - 4, "spruce_stairs[facing=south]")
for deg, s in ((300, "cauldron"), (308, "barrel[facing=up]"), (316, "smoker[facing=west]"), (324, "barrel[facing=up]"), (333, "water_cauldron[level=1]")):
    x, z, way = wall(F, deg)
    put(x, F + 1, z, s)
x, z, way = wall(F, 120)                                                  # under the stair: what the sea would bring
for i, (dx, dz) in enumerate(((0, 0), (1, 0), (-1, 0), (0, -1), (2, 0))):
    if get(x + dx, F + 1, z + dz) == ".":
        put(x + dx, F + 1, z + dz, ("barrel[facing=up]", "dead_brain_coral_block", "composter", "hay_block[axis=x]", "dead_tube_coral_block")[i])
x, z, way = wall(F, 100)
put(x, F + 1, z, f"chest[facing={way}] @chest:hall")
put(CX - 5, F + 1, CZ + 4, "lectern[facing=west] @log:keeper")
for deg in (215, 340):                                                   # lamps on the wall
    x, z, way = wall(F, deg, 5)
    put(x, F + 5, z, "lantern[hanging=true]") if get(x, F + 6, z) not in (".", "_") else None
put(CX, F + 13, CZ - 6, "chain[axis=y]"), put(CX, F + 12, CZ - 6, "chain[axis=y]"), put(CX, F + 11, CZ - 6, "chain[axis=y]")
for q in range(6, 11):
    put(CX, F + q, CZ - 6, "chain[axis=y]")
put(CX, F + 5, CZ - 6, "lantern[hanging=true]")

# --- the bunks: nine beds made, and nine pairs of boots
F = 38
BEDS = [(CX + 8, CZ + d, "east") for d in (-3, -1, 1, 3)] + [(CX + d, CZ + 8, "south") for d in (-4, -2, 0, 2, 4)]
for i, (x, z, way) in enumerate(BEDS):
    dx, dz = (1, 0) if way == "east" else (0, 1)
    if way == "south" and abs(x - CX) == 4:
        z -= 1
    put(x, F + 1, z, f"gray_bed[facing={way},part=head]")
    put(x - dx, F + 1, z - dz, f"gray_bed[facing={way},part=foot]")
    put(x - 2 * dx, F + 1, z - 2 * dz, "brown_candle[candles=2,lit=false]")
for x, z, s in ((CX + 8, CZ, "barrel[facing=up]"), (CX - 1, CZ + 9, "barrel[facing=up]"), (CX + 1, CZ + 9, "barrel[facing=up]")):
    if get(x, F + 1, z) == ".":
        put(x, F + 1, z, s)
for i, deg in enumerate((222, 234, 246)):                                 # their clothes, folded on shelves
    x, z, way = wall(F, deg)
    for up, s in ((1, "chiseled_bookshelf[facing=%s]" % way), (2, "spruce_slab[type=top]"), (3, ("blue_carpet", "red_carpet", "green_carpet")[i])):
        put(x, F + up, z, s)
x, z, way = wall(F, 258)
put(x, F + 1, z, f"chest[facing={way}] @chest:bunks")
for x, z in ((CX - 5, CZ - 3), (CX + 5, CZ - 4), (CX + 3, CZ + 4)):
    for y in range(F + 6, F + RISE):
        if get(x, y, z) == ".":
            put(x, y, z, "chain[axis=y]")
    put(x, F + 5, z, "lantern[hanging=true]")

# --- the watch room: he painted himself a sea all round it, over the windows too
F = 52
for x, z, r, a in CELLS:
    for up in range(1, RISE):
        y = F + up
        if IN < r <= IN + 1.0 and get(x, y, z) not in (".", "_"):
            if get(x, y, z).startswith(("iron_bars",)):
                continue
            crest = 5 + round(math.sin(math.radians(a * 9)) * 0.8)
            n = h(round(a / 6), up, 0, 21)
            put(x, y, z, "dark_prismarine" if up < 3 else "prismarine_bricks" if up < 4 and n < 60 else "cyan_terracotta" if up < crest else "white_concrete_powder" if up == crest and n < 55 else
                "light_blue_terracotta" if up < 8 else "light_blue_concrete_powder" if up < 11 else "white_terracotta")
for deg in (40, 90, 140, 220, 270, 320):
    for up in (6, 7, 8, 9):
        x, z = at(deg, 10)
for i, deg in enumerate((250, 285, 320, 355)):                            # a chair at each painted window, looking out
    x, z = at(deg, 7.0 if deg not in (355,) else 6.6)
    if get(x, F + 1, z) == ".":
        put(x, F + 1, z, f"dark_oak_stairs[facing={facing(deg + 180)}]")
put(CX + 5, F + 1, CZ + 2, "cartography_table"), put(CX + 5, F + 1, CZ + 3, "lectern[facing=west] @log:list")
x, z, way = wall(F, 150)
put(x, F + 1, z, f"chest[facing={way}] @chest:watch")
for x, z in ((CX - 4, CZ - 4), (CX + 4, CZ - 4), (CX - 3, CZ + 5)):
    for y in range(F + 6, F + RISE):
        if get(x, y, z) == ".":
            put(x, y, z, "chain[axis=y]")
    put(x, F + 5, z, "lantern[hanging=true]")
for i in range(3):                                                       # a boat of paper weights on the floor
    pass

# --- the store: ten pods in the dark
F = 0
PODS = [0, 36, 72, 108, 144, 216, 252, 288, 324, 180]
for n, deg in enumerate(PODS):
    x, z, way = wall(F, deg, 1, DEEP - 0.6)
    put(x, F + 1, z, f"heroesevolved:cryochamber[facing={way},half=lower,open=false] @pod:{n}")
    put(x, F + 2, z, f"heroesevolved:cryochamber[facing={way},half=upper,open=false]")
    for up in range(3, 8):
        put(x, F + up, z, "chain[axis=y]" if up > 3 else "waxed_oxidized_cut_copper")
for x, z, r, a in CELLS:
    if 2.9 <= r <= DEEP and get(x, 0, z) != "." and h(x // 2, z // 2, 0, 31) < 34 and r > 6:
        put(x, 0, z, "packed_ice" if h(x, z, 0, 32) < 45 else "blue_ice")
    if r > 8.2 and r <= DEEP and get(x, 1, z) == "." and h(x, z, 0, 33) < 45:
        put(x, 1, z, f"snow[layers={1 + h(x, z, 0, 34) % 3}]") if "ice" not in get(x, 0, z) else None
for deg in (54, 162, 270):
    x, z = at(deg, 8.5)
    if get(x, 7, z) == ".":
        put(x, 7, z, "soul_lantern[hanging=true]")

# --- the oil store
F = 8
for deg, kind in ((20, 0), (140, 1), (200, 0), (260, 1), (320, 0)):
    x0, z0 = at(deg, 8.0)
    for dx in range(-1, 2):
        for dz in range(-1, 2):
            if kind == 0:
                corner = abs(dx) + abs(dz) == 2
                for up in range(1, 6):
                    put(x0 + dx, F + up, z0 + dz, "." if corner and up in (1, 5) else "waxed_weathered_copper" if up in (1, 5) else "waxed_oxidized_cut_copper" if up == 3 else "waxed_oxidized_copper")
            else:
                top = 1 + (h(x0 + dx, z0 + dz, 0, 41) % 3)
                for up in range(1, top + 1):
                    put(x0 + dx, F + up, z0 + dz, "barrel[facing=up]" if h(dx, dz, up, 42) < 70 else "spruce_planks")
for deg in (80, 110):
    x0, z0 = at(deg, 8.6)
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            up = 3 - abs(dx) - abs(dz) + h(x0 + dx, z0 + dz, 1, 43) % 2
            for y in range(1, up + 1):
                if get(x0 + dx, F + y, z0 + dz) == ".":
                    put(x0 + dx, F + y, z0 + dz, "coal_block" if h(x0 + dx, y, z0 + dz) < 60 else "black_concrete_powder")
for deg in (50, 170, 290):
    x, z = at(deg, 6)
    put(x, F + 7, z, "soul_lantern[hanging=true]") if get(x, F + 7, z) == "." else None

# --- the works: the wheels that turn the lamp
F = 16
for deg in (30, 150, 210, 270):
    x0, z0 = at(deg, 8.8)
    flat = facing(deg) in ("north", "south")
    for d in range(-3, 4):
        for up in range(1, 8):
            rr = math.hypot(d, up - 4)
            x, z = (x0 + d, z0) if flat else (x0, z0 + d)
            tooth = 2.9 < rr <= 3.45 and round(math.degrees(math.atan2(up - 4, d)) / 45) * 45 == round(math.degrees(math.atan2(up - 4, d)))
            if get(x, F + up, z) == ".":
                put(x, F + up, z, "waxed_cut_copper" if rr < 0.6 else "waxed_oxidized_cut_copper" if 1.9 < rr <= 2.9 or tooth else f"lightning_rod[facing={'east' if flat else 'south'}]" if up == 4 and rr < 2.5 else "chain[axis=y]" if d == 0 and rr < 2.5 else ".")
for deg in (0, 60, 120, 180, 240, 300):
    x, z = at(deg, 5.5)
    if get(x, F + 7, z) == ".":
        put(x, F + 7, z, "soul_lantern[hanging=true]" if deg % 120 == 0 else "chain[axis=y]")

# --- the plates over each, thin with rust, that a little sun would go through
BURN = ((0, 200, 6), (8, 80, 6), (16, 320, 5))
for n, (floor, deg, r) in enumerate(BURN):
    x0, z0 = at(deg, r)
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            for up in range(1, 8):
                if abs(dx) < 2 and abs(dz) < 2 and get(x0 + dx, floor + up, z0 + dz) not in (".", "_"):
                    put(x0 + dx, floor + up, z0 + dz, ".")
                if abs(dx) < 2 and abs(dz) < 2 and get(x0 + dx, floor + 8 + min(up, 3), z0 + dz) not in (".", "_"):
                    put(x0 + dx, floor + 8 + min(up, 3), z0 + dz, ".")
            put(x0 + dx, floor + 8, z0 + dz, f"waxed_exposed_cut_copper @burn:{n}" if abs(dx) < 2 and abs(dz) < 2 else "polished_andesite" if floor == 16 else "polished_deepslate")
    for up in range(1, 8):                                  # an old ladder to a hatch somebody shut for good
        put(x0, floor + up, z0 - 2, "polished_basalt[axis=y]")
        put(x0, floor + up, z0 - 1, "ladder[facing=south]" + (f" @rung:{n}" if up == 7 else ""))

# --- the marks the fights read
for n, (floor, deg) in enumerate(((24, 90), (38, 180), (52, 300))):
    x, z = at(deg, 4)
    mark(x, floor + 1, z, f"mirror:{n}")
for n, deg in enumerate((20, 126, 252)):
    x, z = at(deg, 9.2)
    mark(x, LAMP + 1, z, f"lampmirror:{n}")
for name, floor, spots in (("hall", 24, ((200, 5), (300, 4), (60, 5), (20, 5))), ("bunks", 38, ((230, 5), (320, 5), (40, 4), (130, 5))), ("watch", 52, ((160, 6), (240, 6), (20, 5), (100, 5))),
                           ("store", 8, ((0, 5), (170, 5), (290, 5))), ("works", 16, ((90, 5), (180, 5), (240, 5)))):
    for deg, r in spots:
        x, z = at(deg, r)
        if get(x, floor + 1, z) == "." and get(x, floor + 2, z) == ".":
            mark(x, floor + 1, z, "spawn:" + name)
x, z = at(150, 5)
mark(x, LAMP + 1, z, "spawn:keeper")

# ------------------------------------------------------------------------------------------------ a jetty, and nothing under it
for x in range(2, CX - 14):
    for z in range(CZ - 1, CZ + 2):
        if get(x, GROUND, z) == "_":
            put(x, GROUND, z, "spruce_slab[type=top]" if h(x, z, 0, 51) < 92 or z == CZ else "_")
        for y in range(GROUND + 1, GROUND + 5):
            if get(x, y, z) == "_":
                put(x, y, z, ".")
for x in range(3, CX - 15, 5):
    for z in (CZ - 2, CZ + 2):
        for y in range(GROUND - 5, GROUND + 2):
            put(x, y, z, "stripped_spruce_log[axis=y]")
        put(x, GROUND + 2, z, "lantern[hanging=false]" if (x // 5) % 2 == 0 else "spruce_slab")
# a rowing boat tied up to it, on the grass
for i, x in enumerate(range(8, 15)):
    for dz in (0, 1, 2):
        edge = dz != 1 or i in (0, 6)
        if i in (0, 6) and dz != 1:
            continue
        put(x, GROUND, CZ + 4 + dz, "stripped_oak_log[axis=x]" if dz == 1 else "oak_planks") if dz == 1 else None
        if edge:
            put(x, GROUND + 1, CZ + 4 + dz, "blue_concrete" if i in (0, 6) else "white_concrete" if i % 5 else "blue_concrete")
        elif i in (2, 4):
            put(x, GROUND + 1, CZ + 5, "oak_slab[type=top]")
        else:
            put(x, GROUND + 1, CZ + 5, ".")
for x, z in ((22, CZ + 5), (24, CZ + 6), (25, CZ + 4)):                  # pots for lobsters
    put(x, GROUND + 1, z, "composter")
for x, z in ((18, CZ - 6), (26, CZ - 9)):                                 # a buoy, on its side of nothing
    put(x, GROUND + 1, z, "red_concrete"), put(x, GROUND + 2, z, "white_concrete"), put(x, GROUND + 3, z, "red_wool"), put(x, GROUND + 4, z, "redstone_torch[lit=false]")

g.connect()
g.write(OUT, "the_lighthouse", anchor=(CX, GROUND, CZ), notes=("The lighthouse with no sea. Drafted by tools/draft-lighthouse.py: change the script, not this file.",))
print("wrote", os.path.normpath(OUT))
