"""Drafts company_camp.blueprint: the Company's holding camp (company/Camp), where the taken are held for a day.

Change this script, never the blueprint: py -3 tools/draft-company-camp.py

Coordinates here are from the camp's middle: x east, z south, y the layer (layer 1 is where people stand, layer 0 the
ground surface under them). The camp is pitched with layer 1 on its middle's ground; Camp levels the pad and feathers it
into the land round it, so the grid only draws the ground it changes (paths, pads, footings).

Cells code reads (markers; CampGameTests compares the lamps with CampLayout):
  @prisoner        where the taken stands, in the middle pen
  @cell:gate       the middle pen's gate (open it, and they follow you)
  @cell:bar        the middle pen's bars (break one, and the cell is open)
  @patrol          the four points the guards walk between, round the pens
  @guard           where the two guards start
  @suppressor      where the Suppressor stands, in front of the cell
  @drone           the two drone pads' middles (drones lift off above them)
  @lamp            the four floodlights (the night beams start here)
  @locker          the field office's locker: a captured player's gear (capture/Capture)
  @code            the note on the desk with the locker's code, written per camp
  @doctor          where the Company doctor waits, on the field office's front step (an iron door: he could never leave from inside)
"""
import os
import random
import sys

sys.path.insert(0, os.path.join(os.path.dirname(__file__)))
from blueprint_draft import StateGrid  # noqa: E402

R = 13            # the fence line, as CampLayout.R
LAMP_UP = 8       # the floodlights' layer, as CampLayout.LAMP_UP + 1
X0, X1 = -15, 15
Z0, Z1 = -15, 18
H = 12

g = StateGrid(X1 - X0 + 1, H, Z1 - Z0 + 1)


def put(x, y, z, state):
    g.put(x - X0, y, z - Z0, state)


def get(x, y, z):
    return g.get(x - X0, y, z - Z0)


def box(x0, y0, z0, x1, y1, z1, state):
    for y in range(min(y0, y1), max(y0, y1) + 1):
        for z in range(min(z0, z1), max(z0, z1) + 1):
            for x in range(min(x0, x1), max(x0, x1) + 1):
                put(x, y, z, state)


def h(x, z, k=0):
    """A stable 0..99 from a cell, for patches that look scattered but never change between drafts."""
    v = (x * 73856093) ^ (z * 19349663) ^ (k * 83492791)
    return (v ^ (v >> 13)) % 100


# ---------------------------------------------------------------- palette
POST = "polished_deepslate_wall"
FOOT = "polished_andesite"
BARS = "iron_bars"
CANVAS = "white_wool"
CANVAS_STAIR = "smooth_quartz_stairs"
CANVAS_SLAB = "smooth_quartz_slab"
PANEL = "light_gray_concrete"
FRAME = "gray_concrete"
ROOF = "polished_deepslate_slab"
ACCENT = "yellow_concrete"
LAMP = "sea_lantern"
GRAVEL = "gravel"
DIRT = "coarse_dirt"
PATH = "dirt_path"
BODY = "black_concrete"
GLASS = "tinted_glass"

# ---------------------------------------------------------------- ground: roads, the yard, paths
# Gravel trodden into clumps of coarse dirt where the vans turn and the guards stand, ragged at the edges. The clumps are
# placed blobs, not a per-cell hash: a hash read as a checkerboard from the air.

def rng(*k):
    return random.Random(",".join(map(str, k)))


ROAD = set()
for z in range(4, R + 1):                   # the road in from the gate
    for x in range(-2, 3):
        ROAD.add((x, z))
for z in range(3, 6):                       # the yard in front of the pens
    for x in range(-11, 12):
        ROAD.add((x, z))
for z in range(-4, 3):                      # round the pens
    for x in (-10, -9, 9, 10):
        ROAD.add((x, z))
for x in range(-11, 12):                    # the walk along the north row
    for z in (-4, -5):
        ROAD.add((x, z))
for (x, z) in ROAD:
    put(x, 0, z, GRAVEL)
r = rng("clumps")
for _ in range(16):
    cx, cz = r.choice(sorted(ROAD))
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            if (cx + dx, cz + dz) in ROAD and (dx == 0 or dz == 0 or r.random() < 0.4):
                put(cx + dx, 0, cz + dz, DIRT)
# ragged edges
for z in range(-6, R + 1):
    for x in range(-12, 13):
        if (x, z) in ROAD or get(x, 0, z) != "_":
            continue
        if any((x + dx, z + dz) in ROAD for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))) and rng("edge", x, z).random() < 0.3:
            put(x, 0, z, DIRT if rng("edge2", x, z).random() < 0.75 else GRAVEL)
# outside the gate: two ruts fading into the grass
for z in range(R + 1, Z1 + 1):
    fade = 1 - (z - R) * 0.18
    for x in (-2, -1, 1, 2):
        if rng("rut", x, z).random() < fade and abs(x) != (2 if z % 2 else 1):
            put(x, 0, z, DIRT)

# ---------------------------------------------------------------- the perimeter fence and its gate

def is_post(x, z):
    if abs(x) == R and abs(z) == R:
        return True
    if z == R and abs(x) == 3:
        return True
    if abs(z) == R and x % 4 == 0:
        return True
    if abs(x) == R and z % 4 == 0:
        return True
    return False


for i in range(-R, R + 1):
    for (x, z, axis) in ((i, -R, "x"), (i, R, "x"), (-R, i, "z"), (R, i, "z")):
        if z == R and abs(x) <= 2:
            continue                      # the way in, five wide
        if abs(x) == R and abs(z) == R:
            continue                      # the floodlight masts, below
        put(x, 0, z, FOOT)
        if is_post(x, z):
            box(x, 1, z, x, 4, z, POST)
        else:
            box(x, 1, z, x, 3, z, BARS)
            put(x, 4, z, f"chain[axis={axis}]")

# gate posts: taller, a lamp on each, the Company's notice on the outside
for x in (-3, 3):
    box(x, 1, R, x, 5, R, POST)
    put(x, 6, R, "lantern")
put(-3, 2, R + 1, "birch_wall_sign[facing=south] @sign:gate_west")
put(3, 2, R + 1, "birch_wall_sign[facing=south] @sign:gate_east")
# a hazard kerb across the opening
for x in range(-2, 3):
    put(x, 0, R, ACCENT if x % 2 == 0 else "black_concrete")

# ---------------------------------------------------------------- floodlight masts at the corners
for sx in (-1, 1):
    for sz in (-1, 1):
        x, z = sx * R, sz * R
        put(x, 0, z, FOOT)
        put(x, 1, z, "polished_deepslate")
        box(x, 2, z, x, LAMP_UP - 1, z, POST)
        # bracing feet
        put(x - sx, 1, z, f"polished_deepslate_stairs[facing={'east' if sx < 0 else 'west'}]")
        put(x, 1, z - sz, f"polished_deepslate_stairs[facing={'south' if sz < 0 else 'north'}]")
        put(x - sx, 0, z, FOOT)
        put(x, 0, z - sz, FOOT)
        # the head: a lamp in a hood, its back to the dark
        put(x, LAMP_UP, z, LAMP + " @lamp")
        put(x, LAMP_UP + 1, z, "iron_trapdoor[half=bottom]")
        put(x + sx, LAMP_UP, z, f"iron_trapdoor[facing={'west' if sx < 0 else 'east'},open=true]")
        put(x, LAMP_UP, z + sz, f"iron_trapdoor[facing={'north' if sz < 0 else 'south'},open=true]")

# ---------------------------------------------------------------- the holding pens (the middle one holds the taken)
# A concrete slab under all three, a hazard line in front of the gates.
for x in range(-7, 8):
    for z in range(-3, 4):
        put(x, 0, z, FOOT if (x + z) % 5 else "andesite")
for x in range(-7, 8):
    put(x, 0, 3, ACCENT if (x // 2) % 2 == 0 else "black_concrete")
for x in range(-6, 7):
    for z in range(-2, 3):
        wall_x = x in (-6, -2, 2, 6)
        wall_z = z in (-2, 2)
        if not (wall_x or wall_z):
            box(x, 1, z, x, 2, z, ".")
            continue
        if wall_x and wall_z:
            box(x, 1, z, x, 2, z, POST)
            continue
        middle = -2 <= x <= 2 and -2 <= z <= 2
        if z == 2 and x in (-4, 0, 4):
            marker = " @cell:gate" if x == 0 else ""
            put(x, 1, z, "spruce_fence_gate[facing=south]" + marker)
            put(x, 2, z, BARS)
            continue
        state = BARS + (" @cell:bar" if middle else "")
        box(x, 1, z, x, 2, z, state)
# the roof: iron sheets on the bars, a dark lip at the eaves front and back
for x in range(-7, 8):
    for z in range(-3, 4):
        put(x, 3, z, ROOF)
for x in (-7, 7):
    for z in range(-3, 4):
        put(x, 3, z, ROOF)
# inside: bedrolls on the floor, a bucket, the taken in the middle
put(0, 1, 0, "air @prisoner")
for px in (-4, 4):
    put(px - 1, 1, -1, "light_gray_carpet")
    put(px - 1, 1, 0, "light_gray_carpet")
    put(px + 1, 1, -1, "cauldron")
put(-1, 1, -1, "light_gray_carpet")
put(1, 1, -1, "cauldron")
# the Suppressor stands at the gate
put(0, 1, 3, "air @suppressor")

# ---------------------------------------------------------------- tents (white canvas, a pallet floor, bedrolls)
# Seven wide with walls two high, so the ridge (layer 6) stands over the fence and the tents read from outside it.

def tent(x0, z0, length, beds=True):
    x1 = x0 + 6
    z1 = z0 + length - 1
    for z in range(z0, z1 + 1):
        for x in range(x0 + 1, x1):
            put(x, 0, z, "spruce_planks")
        put(x0, 0, z, "dirt")
        put(x1, 0, z, "dirt")
        box(x0, 1, z, x0, 2, z, CANVAS)
        box(x1, 1, z, x1, 2, z, CANVAS)
        put(x0, 3, z, f"{CANVAS_STAIR}[facing=east]")
        put(x1, 3, z, f"{CANVAS_STAIR}[facing=west]")
        put(x0 + 1, 4, z, f"{CANVAS_STAIR}[facing=east]")
        put(x1 - 1, 4, z, f"{CANVAS_STAIR}[facing=west]")
        put(x0 + 2, 5, z, f"{CANVAS_STAIR}[facing=east]")
        put(x1 - 2, 5, z, f"{CANVAS_STAIR}[facing=west]")
        put(x0 + 3, 6, z, CANVAS_SLAB)
        box(x0 + 1, 1, z, x1 - 1, 3, z, ".")
        box(x0 + 2, 4, z, x1 - 2, 4, z, ".")
        put(x0 + 3, 5, z, ".")
    # the closed back
    box(x0 + 1, 1, z0, x1 - 1, 3, z0, CANVAS)
    box(x0 + 2, 4, z0, x1 - 2, 4, z0, CANVAS)
    put(x0 + 3, 5, z0, CANVAS)
    # the open front: a door three wide and two high, canvas over it
    for (x, y) in ((x0 + 1, 1), (x0 + 1, 2), (x1 - 1, 1), (x1 - 1, 2)):
        put(x, y, z1, CANVAS)
    box(x0 + 1, 3, z1, x1 - 1, 3, z1, CANVAS)
    box(x0 + 2, 4, z1, x1 - 2, 4, z1, CANVAS)
    put(x0 + 3, 5, z1, CANVAS)
    # lamps from the ridge
    for z in (z0 + 2, z1 - 2):
        put(x0 + 3, 5, z, "lantern[hanging=true]")
    # pegs at the corners
    for z in (z0, z1):
        for x in (x0 - 1, x1 + 1):
            if abs(x) < R and abs(z) < R:          # never on the fence line
                put(x, 1, z, "spruce_fence")
    if beds:
        for z in range(z0 + 1, z1 - 1, 2):
            for x in (x0 + 1, x1 - 1):
                put(x, 1, z, "white_carpet")
                put(x, 1, z + 1, "light_gray_carpet")
            put(x0 + 2, 1, z, "spruce_trapdoor[half=bottom,facing=east]")
            put(x1 - 2, 1, z, "spruce_trapdoor[half=bottom,facing=west]")
    return x1, z1


tent(-12, -12, 8)                 # the guards' tent
tent(-4, -12, 7, beds=False)      # processing
# processing: a table, chairs either side, files and a lamp on the table
for z in (-10, -9):
    put(-1, 1, z, "spruce_fence")
    put(-1, 2, z, "smooth_stone_slab[type=top]")
put(-2, 1, -10, "spruce_stairs[facing=west]")
put(0, 1, -10, "spruce_stairs[facing=east]")
put(0, 1, -9, "spruce_stairs[facing=east]")
put(-1, 3, -9, "lantern")
put(-1, 3, -10, "white_carpet")
for z in (-11, -10):
    put(-3, 1, z, "barrel[facing=up]")
put(1, 1, -11, "barrel[facing=up]")

# ---------------------------------------------------------------- the command post (a prefab cabin on a plinth)
CX0, CX1, CZ0, CZ1 = 4, 11, -12, -7
DOOR = 7
box(CX0, 0, CZ0, CX1, 0, CZ1, FOOT)
box(CX0, 1, CZ0, CX1, 1, CZ1, FRAME)
for x in range(CX0, CX1 + 1):
    for z in range(CZ0, CZ1 + 1):
        wall = x in (CX0, CX1) or z in (CZ0, CZ1)
        corner = x in (CX0, CX1) and z in (CZ0, CZ1)
        for y in (2, 3, 4):
            if not wall:
                put(x, y, z, ".")
            elif corner:
                put(x, y, z, FRAME)
            else:
                put(x, y, z, PANEL)
# a frame round each window, in the wall's plane; glass between
for x in (CX0 + 1, CX0 + 2, DOOR + 2, DOOR + 3):
    put(x, 3, CZ1, "glass_pane")
for z in (CZ0 + 2, CZ0 + 3):
    put(CX0, 3, z, "glass_pane")
    put(CX1, 3, z, "glass_pane")
# a sill course under the windows, a lintel course over the door, on the front
for x in range(CX0, CX1 + 1):
    put(x, 1, CZ1 + 1, "polished_deepslate_slab[type=top]" if x != DOOR else "polished_andesite_stairs[facing=north]")
    put(x, 0, CZ1 + 1, FOOT)
# the door, its button and the post's name
put(DOOR, 2, CZ1, "iron_door[facing=north,half=lower,hinge=left]")
put(DOOR, 3, CZ1, "iron_door[facing=north,half=upper,hinge=left]")
put(DOOR + 1, 2, CZ1 + 1, "polished_blackstone_button[face=wall,facing=south]")
put(DOOR - 1, 2, CZ1 + 1, "air @doctor")
put(DOOR, 4, CZ1 + 1, "birch_wall_sign[facing=south] @sign:post")
put(DOOR - 2, 4, CZ1 + 1, "lantern[hanging=true]")
put(DOOR + 2, 4, CZ1 + 1, "lantern[hanging=true]")
# roof with an overhang
for x in range(CX0 - 1, CX1 + 2):
    for z in range(CZ0 - 1, CZ1 + 2):
        put(x, 5, z, ROOF)
for x in range(CX0, CX1 + 1):
    for z in range(CZ0, CZ1 + 1):
        put(x, 5, z, "polished_deepslate")
put(DOOR, 5, CZ0 + 3, LAMP)
put(DOOR - 2, 5, CZ0 + 2, LAMP)
# inside: the desk with its lamp and radio, the map table, the files, a chair
for x in (CX0 + 1, CX0 + 2, CX0 + 3):
    put(x, 2, CZ0 + 1, "smooth_stone_slab[type=top]")
put(CX0 + 1, 3, CZ0 + 1, "lantern")
put(CX0 + 3, 3, CZ0 + 1, "note_block[instrument=basedrum]")
put(CX0 + 2, 2, CZ0 + 2, "polished_andesite_stairs[facing=south]")
# the locker's code on a note propped on the desk (written per camp)
put(CX0 + 2, 3, CZ0 + 1, "birch_sign[rotation=8] @code")
put(CX1 - 2, 2, CZ0 + 1, "cartography_table")
put(CX1 - 1, 2, CZ0 + 1, "barrel[facing=up]")
put(CX1 - 1, 2, CZ0 + 2, "barrel[facing=up] @locker")
put(CX1 - 1, 3, CZ0 + 1, "barrel[facing=up]")
put(CX0 + 1, 2, CZ1 - 1, "gray_carpet")
put(CX0 + 2, 2, CZ1 - 1, "gray_carpet")
# on the roof: an air unit and the radio mast
put(CX0 + 1, 6, CZ0 + 1, "iron_block")
put(CX0 + 1, 7, CZ0 + 1, "iron_trapdoor[half=bottom]")
put(CX0 + 2, 6, CZ0 + 1, "iron_trapdoor[half=bottom]")
MX = CX1 - 1
box(MX, 6, CZ0 + 1, MX, 10, CZ0 + 1, BARS)
put(MX, 11, CZ0 + 1, "lightning_rod")
put(MX - 1, 9, CZ0 + 1, "iron_trapdoor[facing=west,open=true]")
put(MX + 1, 9, CZ0 + 1, "iron_trapdoor[facing=east,open=true]")
# the generator against its east wall, cabled in
put(12, 0, -10, FOOT)
put(12, 0, -9, FOOT)
put(12, 1, -10, "blast_furnace[facing=east]")
put(12, 1, -9, "blast_furnace[facing=east]")
put(12, 2, -10, "iron_trapdoor[half=bottom]")
put(12, 2, -9, "lightning_rod")

# ---------------------------------------------------------------- the drone pads, and their charging post
for (cx, cz) in ((-10, 8), (-6, 8)):
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            # a solid yellow square round a white mark: alternating colours read as a chessboard
            state = ACCENT
            if dx == 0 and dz == 0:
                state = "white_concrete @drone"
            put(cx + dx, 0, cz + dz, state)
put(-8, 0, 8, FOOT)
box(-8, 1, 8, -8, 2, 8, POST)
put(-8, 3, 8, "lantern")
put(-8, 1, 7, "chain[axis=z]")
put(-8, 1, 9, "chain[axis=z]")

# ---------------------------------------------------------------- the watchtower by the gate
TX0, TZ0 = -7, 10
for (x, z) in ((TX0, TZ0), (TX0 + 2, TZ0), (TX0, TZ0 + 2), (TX0 + 2, TZ0 + 2)):
    put(x, 0, z, FOOT)
    box(x, 1, z, x, 4, z, POST)
    box(x, 6, z, x, 7, z, POST)
# the ladder's back
box(TX0 + 1, 0, TZ0, TX0 + 1, 0, TZ0, FOOT)
box(TX0 + 1, 1, TZ0, TX0 + 1, 4, TZ0, "polished_deepslate")
for y in range(1, 6):
    put(TX0 + 1, y, TZ0 - 1, "ladder[facing=north]")
box(TX0, 5, TZ0, TX0 + 2, 5, TZ0 + 2, "polished_deepslate")
put(TX0 + 1, 5, TZ0, "polished_deepslate")
for x in range(TX0, TX0 + 3):
    for z in range(TZ0, TZ0 + 3):
        corner = x in (TX0, TX0 + 2) and z in (TZ0, TZ0 + 2)
        if corner:
            continue
        if x == TX0 + 1 and z == TZ0 + 1:
            put(x, 6, z, ".")
            continue
        put(x, 6, z, BARS)
put(TX0 + 1, 6, TZ0, ".")       # the top of the ladder
box(TX0 - 1, 8, TZ0 - 1, TX0 + 3, 8, TZ0 + 3, ROOF)
put(TX0 + 1, 7, TZ0 + 1, "lantern[hanging=true]")

# ---------------------------------------------------------------- two black vans, ready to move the taken in the morning

def van(x0, z0):
    """Three wide, five long, its nose to the south."""
    for x in range(x0, x0 + 3):
        for z in range(z0, z0 + 5):
            put(x, 0, z, DIRT)
    for z in range(z0, z0 + 5):
        for x in range(x0, x0 + 3):
            side = x != x0 + 1
            wheel = side and z in (z0 + 1, z0 + 3)
            put(x, 1, z, "polished_basalt[axis=x]" if wheel else BODY)
    for x in (x0, x0 + 2):
        put(x, 1, z0 + 4, "sea_lantern")
    put(x0 + 1, 1, z0 + 4, "iron_block")
    for z in range(z0, z0 + 3):
        for x in range(x0, x0 + 3):
            put(x, 2, z, GLASS if (x != x0 + 1 and z == z0 + 2) else BODY)
    for x in range(x0, x0 + 3):
        put(x, 2, z0 + 3, GLASS)
        put(x, 2, z0 + 4, "polished_blackstone_slab")
    for z in range(z0, z0 + 4):
        for x in range(x0, x0 + 3):
            put(x, 3, z, "polished_blackstone_slab")


van(4, 6)
van(8, 6)
# crates along the fence, a tarp on the high stack
for (x, z, y) in ((11, 3, 1), (12, 3, 1), (12, 4, 1), (11, 4, 1), (12, 3, 2), (12, 5, 1), (12, 11, 1), (11, 12, 1),
                  (12, 12, 1), (12, 12, 2)):
    put(x, 0, z, FOOT)
    put(x, y, z, "barrel[facing=up]" if (x + z + y) % 3 else "stripped_spruce_wood")
put(12, 3, 3, "gray_carpet")
put(12, 3, 12, "gray_carpet")
put(11, 2, 3, "gray_carpet")

# ---------------------------------------------------------------- lamp posts along the road and the yard
for (x, z) in ((-3, 7), (3, 7), (-3, 11), (3, 11), (-12, 4), (12, 7), (3, -6)):
    put(x, 0, z, FOOT)
    box(x, 1, z, x, 2, z, POST)
    put(x, 3, z, "lantern")

# ---------------------------------------------------------------- the guards' round and where they start
PATROL = ((-10, -4), (10, -4), (10, 4), (-10, 4))
for (x, z) in PATROL:
    put(x, 0, z, "gravel @patrol")
put(-10, 1, -3, "air @guard")
put(10, 1, 3, "air @guard")

# ---------------------------------------------------------------- footings: no grass left under a full block
FULL = {"white_wool", PANEL, FRAME, "polished_deepslate", BODY, "barrel[facing=up]", "stripped_spruce_wood",
        "blast_furnace[facing=east]", "iron_block", "polished_basalt[axis=x]", "sea_lantern"}
for z in range(Z0, Z1 + 1):
    for x in range(X0, X1 + 1):
        if get(x, 0, z) == "_" and get(x, 1, z) in FULL:
            put(x, 0, z, "dirt")

signs = {
    "gate_west": ("PRIMATECH|FIELD SITE 9|- - -|KEEP OUT", "black", False),
    "gate_east": ("RESTRICTED|AREA|AUTHORIZED|PERSONNEL ONLY", "black", False),
    "post": ("FIELD OFFICE|- - -|SITE 9", "black", False),
}
out = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "data", "heroesevolved", "blueprints",
                   "company_camp.blueprint")
g.write(out, "company_camp", anchor=(0 - X0, 1, 0 - Z0),
        notes=["The Company's holding camp (company/Camp). Drafted by tools/draft-company-camp.py: change the script, "
               "not this file.",
               "Layer 1 stands on the camp's middle; layer 0 is the ground it changes. Markers: @prisoner, @cell:gate, "
               "@cell:bar, @patrol, @guard, @suppressor, @drone, @lamp, @locker, @code, @doctor."],
        layer_notes={0: "the ground: roads, pads, footings", 1: "where people stand"},
        signs=signs,
        prefer={GRAVEL: "g", DIRT: "c", PATH: "p", FOOT: "f", POST: "W", BARS: "H", CANVAS: "w", PANEL: "L",
                FRAME: "G", ROOF: "r", LAMP: "S", ACCENT: "Y", BODY: "B"})
print("wrote", os.path.normpath(out))
