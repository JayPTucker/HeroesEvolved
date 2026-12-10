"""Drafts asylum.blueprint: one wing of the Asylum, where a fighter who spent their last life against a boss wakes
(Trello #257; asylum/Asylum places it once per fallen player and reads its markers).

Run from the repository root:  py -3 tools/draft-asylum.py
Change this script, not the blueprint.

The Asylum is a trial set by the universe: is this one worthy to go back? A pale place between, calcite and quartz with
gold for the light that brought you; every room is shut by a veil of white glass that melts when its trial is passed.
The plan (x west to east, z north to south; you walk south):

  z   1..9    the Waiting Room: benches, Hiro by the first veil.
  z  11..21   I    the Bells: four bells on posts; ring back the tune they play, three times, longer each time.
  z  23..33   II   the Lamps: five lamps in the east wall and a lever for each on a post; every lever flips its own
                   lamp and the ones beside it. Light them as the west wall shows. Both walls use the same two blocks,
                   shroomlight lit and polished blackstone dark (lit and unlit redstone lamps barely differed in this
                   bright room), and asylum/Asylum sets them.
  z  35..47   III  the Lit Path: a dark floor; a light runs across it once and is gone.
  z  49..63   IV   the Leap: a pit from wall to wall, and five stones standing in it.
  z  65..75   V    the Weights: four gold plates held down at once, by one person and what they carry.
  z  77..91   VI   the Unlit Maze: walls to the ceiling (asylum/Asylum carves a new maze for every stay) and nothing to
                   see by once you're inside.
  z  93..103  VII  the Riddle: the one in black asks; one answer is right.
  z 105..115  VIII the Two Doors: two guides, one who only lies; one question; two doorways in the south wall.
  z 117..133  the Threshold: the way back, a column of light, and Hiro again.
"""
import sys

sys.path.insert(0, "tools")
from blueprint_draft import StateGrid  # noqa: E402

W, H, D = 15, 10, 135
AX, AY, AZ = 7, 3, 3            # the anchor: the floor where you wake; three layers below it for the Leap's pit
g = StateGrid(W, H, D)

WALL = "calcite"
PILLAR = "quartz_pillar[axis=y]"
TRIM = "quartz_bricks"
FLOOR, FLOOR2 = "polished_diorite", "smooth_quartz"
CEIL = "smooth_quartz"
LIGHT = "pearlescent_froglight[axis=y]"
GOLD = "gold_block"
VEIL = "white_stained_glass"
ABYSS = "black_concrete"

VEILS = [10, 22, 34, 48, 64, 76, 92, 104]
DOOR_WALL = 116

# The shell: solid quartz under the floor, calcite walls, a quartz ceiling.
g.box(0, 0, 0, W - 1, H - 1, D - 1, WALL)
g.box(0, 0, 0, W - 1, AY - 1, D - 1, "smooth_quartz")
g.box(1, AY, 1, W - 2, AY, D - 2, FLOOR)
g.box(1, AY + 1, 1, W - 2, H - 2, D - 2, ".")
g.box(0, H - 1, 0, W - 1, H - 1, D - 1, CEIL)
g.weather(WALL, "diorite", every=29, seed=5)

# A runner of smooth quartz down the middle, a raw gold inlay every few steps: the floor leads you on.
g.box(6, AY, 1, 8, AY, D - 2, FLOOR2)
for z in range(2, D - 2, 6):
    g.put(7, AY, z, "raw_gold_block")

# Pilasters every four blocks on both long walls, quartz pillars with a brick cap, and lights in the ceiling between.
for z in range(2, D - 1, 4):
    for x in (1, W - 2):
        for y in range(AY + 1, H - 2):
            g.put(x, y, z, PILLAR)
        g.put(x, H - 2, z, TRIM)
for z in range(4, D - 1, 4):
    for x in (4, 10):
        g.put(x, H - 1, z, LIGHT)


def wall_with_veil(z, veil):
    """A cross wall at z, its middle three by three a veil of white glass in a gold-studded quartz frame."""
    g.box(1, AY + 1, z, W - 2, H - 2, z, WALL)
    g.box(5, AY + 1, z, 9, AY + 4, z, TRIM)
    g.box(6, AY + 1, z, 8, AY + 3, z, VEIL + " @veil:%d" % veil)
    for x in (5, 9):
        g.put(x, AY + 2, z, GOLD)
    g.put(7, AY + 4, z, "chiseled_quartz_block")


for i, z in enumerate(VEILS):
    wall_with_veil(z, i + 1)


def hiro(n, x, z):
    """Where Hiro waits in room n (0 the Waiting Room, 9 the Threshold): a marker on whatever floor is there."""
    g.put(x, AY, z, g.get(x, AY, z) + " @hiro:%d" % n)


# ---- The Waiting Room (z 1..9): benches along both walls, candles, Hiro by the first veil.
for z in (3, 4, 6, 7):
    g.put(2, AY + 1, z, "quartz_stairs[facing=east]")
    g.put(12, AY + 1, z, "quartz_stairs[facing=west]")
for x, z in ((2, 5), (12, 5)):
    g.put(x, AY + 1, z, "chiseled_quartz_block")
    g.put(x, AY + 2, z, "white_candle[candles=3,lit=true]")
g.put(AX, AY, AZ, FLOOR2 + " @spawn:arrival")
hiro(0, 7, 7)
g.put(7, H - 2, 5, "chain[axis=y]")
g.put(7, H - 3, 5, "lantern[hanging=true]")

# ---- I. The Bells (z 11..21): four bells on chiseled posts across the room, a gold step before each.
g.put(7, AY, 12, FLOOR2 + " @spawn:bells")
hiro(1, 3, 12)
for i, x in enumerate((4, 6, 8, 10)):
    g.put(x, AY + 1, 17, "chiseled_quartz_block")
    g.put(x, AY + 2, 17, "bell[attachment=floor,facing=north] @bell:%d" % i)
    g.put(x, AY, 16, GOLD)

# ---- II. The Lamps (z 23..33): lamps in the east wall, a lever on a post before each, the pattern in the west wall.
g.put(7, AY, 24, FLOOR2 + " @spawn:lamps")
hiro(2, 3, 24)
for i, z in enumerate((26, 27, 28, 29, 30)):
    for y in range(AY + 1, H - 1):
        g.put(1, y, z, ".")
        g.put(W - 2, y, z, ".")
    g.put(W - 1, AY + 2, z, "polished_blackstone @lamp:%d" % i)
    g.put(W - 3, AY + 1, z, "chiseled_quartz_block")
    g.put(W - 3, AY + 2, z, "lever[face=floor,facing=west,powered=false] @lever:%d" % i)
    g.put(0, AY + 2, z, "polished_blackstone @shown:%d" % i)
    for side in (0, W - 1):
        g.put(side, AY + 3, z, TRIM)
        g.put(side, AY + 1, z, TRIM)
g.put(7, AY + 4, 33, "dark_oak_wall_sign[facing=north] @sign:lamps")

# ---- III. The Lit Path (z 35..47): walls close in to seven wide; dark tiles from z 37 to 45.
for z in range(35, 48):
    for x in (1, 2, 3, 11, 12, 13):
        for y in range(AY, H - 1):
            g.put(x, y, z, WALL)
for x in range(4, 11):
    for z in (35, 36, 46, 47):
        g.put(x, AY, z, FLOOR2)
for z in range(37, 46):
    for x in range(4, 11):
        g.put(x, AY, z, "smooth_basalt @tile")
g.put(7, AY, 36, FLOOR2 + " @spawn:path")
hiro(3, 4, 35)

# ---- IV. The Leap (z 49..63): a pit from wall to wall (z 51..61), two deep, and stones standing in it.
g.put(7, AY, 50, FLOOR2 + " @spawn:leap")
hiro(4, 3, 49)
for z in range(51, 62):
    for x in range(1, W - 1):
        g.put(x, AY, z, ".")
        g.put(x, AY - 1, z, ".")
        g.put(x, AY - 2, z, ABYSS + (" @pit" if (x, z) == (7, 56) else ""))
    if z % 4 == 2:
        for x in (1, W - 2):
            for y in range(AY - 2, AY + 1):
                g.put(x, y, z, PILLAR)
# Stones (x, z, top): top 0 level with the floor, 1 a block above it. A short hop, a diagonal, a running climb across
# two, a sideways leap across two, a step down, and the far edge.
STONES = [(7, 52, 0), (9, 54, 0), (9, 57, 1), (6, 57, 1), (4, 59, 0)]
for i, (x, z, top) in enumerate(STONES):
    for y in range(AY - 2, AY + top):
        g.put(x, y, z, PILLAR)
    g.put(x, AY + top, z, "chiseled_quartz_block @stone:%d" % i)
for x in (6, 7, 8):
    g.put(x, AY, 62, GOLD + " @landing" if x == 7 else FLOOR2)

# ---- V. The Weights (z 65..75): four gold plates round a gold inlay, and a chest of weights.
g.put(7, AY, 66, FLOOR2 + " @spawn:weights")
hiro(5, 3, 66)
for i, (x, z) in enumerate(((4, 68), (10, 68), (4, 73), (10, 73))):
    g.put(x, AY, z, "chiseled_quartz_block")
    g.put(x, AY + 1, z, "light_weighted_pressure_plate @plate:%d" % i)
g.box(6, AY, 70, 8, AY, 71, "raw_gold_block")
g.put(12, AY + 1, 66, "chest[facing=west] @supply")

# ---- VI. The Unlit Maze (z 77..91): a bare antechamber (z 77..78), then solid quartz brick to the ceiling that
# asylum/Asylum carves into a new maze for every stay: halls one wide on even x and z offsets from the anchor.
g.put(7, AY, 77, FLOOR2 + " @spawn:maze")
hiro(6, 3, 77)
for z in range(79, 92):
    for x in range(1, W - 1):
        for y in range(AY + 1, H - 1):
            g.put(x, y, z, TRIM)
        g.put(x, AY, z, FLOOR + " @maze")
    for x in range(1, W - 1):
        g.put(x, H - 1, z, CEIL)

# ---- VII. The Riddle (z 93..103): a low dais where the one in black waits between two soul lanterns.
g.put(7, AY, 94, FLOOR2 + " @spawn:riddle")
hiro(7, 3, 95)
g.box(5, AY, 98, 9, AY, 101, "chiseled_quartz_block")
g.box(6, AY, 99, 8, AY, 100, "polished_blackstone")
g.put(7, AY, 99, "polished_blackstone @guide:riddle")
for x in (5, 9):
    g.put(x, AY + 1, 101, "polished_blackstone_wall")
    g.put(x, AY + 2, 101, "soul_lantern")

# ---- VIII. The Two Doors (z 105..115): two guides, two doorways in the south wall.
g.put(7, AY, 106, FLOOR2 + " @spawn:doors")
hiro(8, 3, 106)
g.put(5, AY, 111, FLOOR2 + " @guide:light")
g.put(9, AY, 111, FLOOR2 + " @guide:dark")
g.box(1, AY + 1, DOOR_WALL, W - 2, H - 2, DOOR_WALL, WALL)
for x0, side, frame in ((2, "west", "quartz_pillar[axis=y]"), (10, "east", "polished_blackstone_bricks")):
    for x in range(x0, x0 + 3):
        for y in range(AY + 1, AY + 4):
            g.put(x, y, DOOR_WALL, "air @door:%s" % side)
    for y in range(AY + 1, AY + 5):
        g.put(x0 - 1, y, DOOR_WALL, frame)
        g.put(x0 + 3, y, DOOR_WALL, frame)
    g.box(x0 - 1, AY + 4, DOOR_WALL, x0 + 3, AY + 4, DOOR_WALL, frame if "pillar" not in frame else "quartz_bricks")
# Behind the doorways a short passage each, joining in the Threshold's hall.
for z in range(DOOR_WALL + 1, DOOR_WALL + 5):
    for x in (5, 6, 7, 8, 9):
        for y in range(AY + 1, H - 1):
            g.put(x, y, z, WALL)

# ---- The Threshold (z 117..133): the column of light at the far end, Hiro beside it.
g.put(7, AY, 122, FLOOR2 + " @spawn:threshold")
hiro(9, 9, 127)
for x in range(6, 9):
    for z in range(129, 132):
        g.put(x, AY, z, "sea_lantern @light")
        g.put(x, H - 1, z, LIGHT)
for x, z in ((5, 128), (9, 128), (5, 132), (9, 132)):
    for y in range(AY + 1, H - 1):
        g.put(x, y, z, PILLAR)
    g.put(x, H - 2, z, GOLD)
g.put(7, H - 2, 130, "end_rod[facing=down]")

g.write("src/main/resources/data/heroesevolved/blueprints/asylum.blueprint", name="asylum", anchor=(AX, AY, AZ),
        notes=["One wing of the Asylum (asylum/Asylum, Trello #257). Drafted by tools/draft-asylum.py: change the script, not this file.",
               "@spawn:arrival/bells/lamps/path/leap/weights/maze/riddle/doors/threshold, @hiro:0..9 (where Hiro waits per room),",
               "@veil:1..8, @bell:0..3, @lamp:0..4, @lever:0..4 and @shown:0..4 (same z), @tile (the Lit Path),",
               "@pit (the Leap's pit floor), @stone:0..4, @landing (its far edge), @plate:0..3, @supply, @maze (the maze's floor),",
               "@guide:riddle/light/dark, @door:west/east (the two doorways' air), @light (the way back)."],
        signs={"lamps": ("AS ACROSS | SO HERE | EACH PULLS | ITS NEIGHBOURS", "black", False)},
        layer_notes={0: "base", AY - 2: "the pit's floor", AY: "floor", AY + 1: "rooms"})
print("wrote asylum.blueprint")
