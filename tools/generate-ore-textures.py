"""Generate the textures of 2.0's four ores and what is made of them (docs/new-ores.md): Polarite, Dayglass, Nightglass and
Ballast, their blocks, the Daylight Lamp, One-Way Glass, the magnet, the Counterweight Boots, the Eclipse
cores, and the Block of Lead. Standard library only.

Run: py -3 tools/generate-ore-textures.py [sheet.png]   (the sheet needs Pillow: every texture enlarged, for looking at)
Output is deterministic, so regenerating does not change committed files.

One palette each, so a shard, its ore and its machine read as one matter:
  Polarite    graphite steel with two poles, red and blue
  Dayglass    fused sand, white-gold, lit from inside
  Nightglass  violet so deep it is nearly black, with a cold star in it
  Ballast     bronze-green, the dullest and densest thing there is
Light falls from the top left, as on vanilla's.
"""
import math
import pathlib
import random
import struct
import sys
import zlib

root = pathlib.Path(__file__).resolve().parents[1]
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from ore_overlay import overlay  # noqa: E402

tex = root / "src/main/resources/assets/heroesevolved/textures"

POLARITE = [(26, 28, 36), (58, 63, 78), (104, 113, 136), (188, 200, 222)]
NORTH, SOUTH = [(120, 22, 24), (206, 48, 44), (255, 122, 100)], [(24, 48, 128), (54, 104, 214), (138, 190, 255)]
DAYGLASS = [(190, 112, 28), (248, 184, 62), (255, 226, 134), (255, 252, 228)]
NIGHTGLASS = [(20, 12, 48), (54, 34, 128), (106, 80, 226), (222, 214, 255)]
BALLAST = [(14, 24, 20), (34, 54, 46), (64, 95, 80), (134, 170, 148)]
LEAD = [(58, 62, 70), (100, 108, 120), (150, 158, 172), (196, 204, 214), (232, 236, 242)]
AEROLITE = [(96, 78, 140), (164, 140, 214), (214, 196, 246), (250, 244, 255)]
STEEL = [(40, 44, 52), (70, 76, 88), (112, 120, 134), (170, 178, 192)]
T = (0, 0, 0, 0)

sheet = []


def png(path, pixels):
    h, w = len(pixels), len(pixels[0])
    raw = b"".join(b"\x00" + bytes(max(0, min(255, int(round(c)))) for px in row for c in px) for row in pixels)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
    sheet.append((path.stem, pixels))


def canvas(w=16, h=16, fill=T):
    return [[list(fill) for _ in range(w)] for _ in range(h)]


def lerp(a, b, k):
    return [a[i] + (b[i] - a[i]) * k for i in range(3)]


def put(px, x, y, c, a=255):
    if 0 <= y < len(px) and 0 <= x < len(px[0]):
        px[y][x] = [*c[:3], a]


def outline(px, colour):
    """A dark edge round whatever is drawn, as vanilla's items have."""
    h, w = len(px), len(px[0])
    edge = [(x, y) for y in range(h) for x in range(w) if px[y][x][3] == 0 and any(
        0 <= x + dx < w and 0 <= y + dy < h and px[y + dy][x + dx][3] == 255 for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))]
    for x, y in edge:
        put(px, x, y, colour)
    return px


# ---------------------------------------------------------------- in the ground

def ores():
    # Polarite: each lump is a little magnet, one end red and the other blue.
    px = overlay([(1, 2, "wide"), (9, 1, "chunk"), (5, 7, "blob"), (12, 7, "pair"), (1, 11, "bar"), (8, 12, "wide")], POLARITE, "stone", 21)
    for x, y, pole in ((1, 3, NORTH), (4, 3, SOUTH), (9, 1, NORTH), (11, 3, SOUTH), (6, 7, NORTH), (5, 9, SOUTH), (12, 7, NORTH), (13, 8, SOUTH),
                       (1, 11, NORTH), (2, 12, SOUTH), (8, 13, NORTH), (11, 13, SOUTH)):
        put(px, x, y, pole[1])
    png(tex / "block/polarite_ore_overlay.png", px)
    # Dayglass: sand run together into branching threads, the way lightning leaves it, with a bright knot where it struck.
    px = overlay([(6, 5, "blob"), (2, 2, "tick"), (12, 3, "slant"), (1, 9, "slant"), (11, 10, "chunk"), (5, 12, "bar"), (14, 14, "dot")], DAYGLASS, "sand", 22)
    for x, y in ((4, 4), (5, 5), (3, 3), (9, 6), (10, 5), (11, 5), (5, 8), (4, 9), (9, 8), (10, 9), (7, 9), (7, 10), (6, 11)):
        put(px, x, y, DAYGLASS[1] if (x + y) % 3 else DAYGLASS[2])
    png(tex / "block/dayglass_ore_overlay.png", px)
    # Nightglass: seen only in the dark, so it is all glint: thin splinters and single stars.
    px = overlay([(2, 1, "tick"), (3, 3, "tick"), (10, 2, "slant"), (6, 7, "cross"), (13, 8, "tick"), (1, 11, "slant"), (9, 12, "tick"), (10, 13, "dot"),
                  (14, 13, "dot"), (7, 2, "dot")], [NIGHTGLASS[1], NIGHTGLASS[2], (160, 140, 255), (240, 236, 255)], "deepslate", 23)
    # (It is drawn at full light over rock nobody can see: no crevice, which would shine too.)
    for row in px:
        for q in row:
            if q[:3] == [34, 34, 40]:
                q[:] = T
    png(tex / "block/nightglass_ore_overlay.png", px)
    # Ballast: a few big blunt lumps, sunk deep.
    px = overlay([(1, 1, "wide"), (2, 3, "blob"), (9, 3, "chunk"), (10, 6, "pair"), (3, 9, "chunk"), (10, 11, "wide"), (4, 12, "pair")], BALLAST, "netherrack", 24)
    png(tex / "block/ballast_ore_overlay.png", px)


# ---------------------------------------------------------------- blocks

def polarite_block():
    """A bar magnet the size of a block: a red end and a blue end on graphite, and the field's lines scored between them."""
    rng = random.Random(31)
    px = canvas()
    for y in range(16):
        for x in range(16):
            c = lerp(POLARITE[1], POLARITE[2], .2 + .35 * rng.random() + (.2 if x + y < 14 else 0))
            # Lines of force, bowed from one end to the other.
            bow = (y - 7.5) * (1 + .55 * (1 - abs(x - 7.5) / 4) * .5)
            if 4 <= x <= 11 and abs(bow) % 3.1 < .8:
                c = lerp(c, POLARITE[0], .7)
            pole = NORTH if x < 4 else SOUTH if x > 11 else None
            if pole:
                c = lerp(pole[1], pole[2] if x + y < 14 else pole[0], .15 + .25 * rng.random())
            if x in (4, 11):
                c = POLARITE[0]
            if x in (0, 15) or y in (0, 15):
                lit = (x == 0 or y == 0) and not (x == 15 or y == 15)
                c = lerp(c, (255, 255, 255) if lit else (0, 0, 0), .45 if lit else .55)
            px[y][x] = [*c, 255]
    png(tex / "block/polarite_block.png", px)


def ballast_block():
    """Cast, not cut: a plain slab with a deep bevel and a lifting eye nobody will ever use."""
    rng = random.Random(32)
    px = canvas()
    for y in range(16):
        for x in range(16):
            e = min(x, y, 15 - x, 15 - y)
            lit = x + y < 15
            if e == 0:
                c = BALLAST[2] if lit else BALLAST[0]
            elif e == 1:
                c = BALLAST[3] if lit else BALLAST[0]
            elif e == 2:
                c = BALLAST[0] if lit else BALLAST[2]
            else:
                c = lerp(BALLAST[1], BALLAST[2], .25 * rng.random() + (.25 if (x * 7 + y * 3) % 11 == 0 else 0))
            px[y][x] = [*c, 255]
    for x, y in ((6, 6), (7, 6), (8, 6), (9, 6), (6, 7), (9, 7), (6, 8), (9, 8), (6, 9), (7, 9), (8, 9), (9, 9)):
        put(px, x, y, BALLAST[3] if x + y < 14 else BALLAST[2])
    for x, y in ((7, 7), (8, 7), (7, 8), (8, 8)):
        put(px, x, y, BALLAST[0])
    png(tex / "block/ballast_block.png", px)


def lead_block():
    rng = random.Random(33)
    px = canvas()
    for y in range(16):
        for x in range(16):
            seam = y % 8 == 7 or x == 15 or (x == 7 and y > 7)
            top = y % 8 == 0 or x == 0 or (x == 8 and y > 7)
            c = LEAD[0] if seam else LEAD[3] if top else lerp(LEAD[1], LEAD[2], .35 + .4 * rng.random())
            px[y][x] = [*c, 255]
    png(tex / "block/lead_block.png", px)


def daylight_lamp():
    """Dayglass caged in Helixite steel: a small sun behind four bars, breathing. Three frames, blended."""
    frames = []
    for f in range(3):
        breath = .5 + .5 * math.sin(2 * math.pi * f / 3)
        px = canvas()
        for y in range(16):
            for x in range(16):
                dx, dy = x - 7.5, y - 7.5
                r, a = math.hypot(dx, dy), math.atan2(dy, dx)
                ray = max(0, math.cos(a * 8)) * max(0, 1 - r / 9)
                c = DAYGLASS[3] if r < 3.2 + .5 * breath else lerp(DAYGLASS[2], DAYGLASS[1], min(1, (r - 3.2) / 5))
                c = lerp(c, DAYGLASS[3], ray * (.35 + .3 * breath))
                px[y][x] = [*c, 255]
        for i in range(16):
            for x, y in ((i, 0), (0, i), (i, 15), (15, i)):
                lit = x == 0 or y == 0
                put(px, x, y, STEEL[2] if lit and not (x == 15 or y == 15) else STEEL[0])
        for i in range(1, 15):
            for x, y in ((i, 4), (i, 11), (4, i), (11, i)):
                if i in (1, 2, 13, 14):
                    put(px, x, y, STEEL[1] if (x + y) % 2 else STEEL[2])
        for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
            put(px, x, y, (96, 222, 208))
        frames += px
    png(tex / "block/daylight_lamp.png", frames)
    (tex / "block/daylight_lamp.png.mcmeta").write_text('{\n  "animation": {\n    "frametime": 14,\n    "interpolate": true\n  }\n}\n', encoding="utf-8", newline="\n")


def one_way_glass():
    """The face nobody sees through (night, with a star or two), and the clear side: only its thin frame."""
    rng = random.Random(34)
    px = canvas()
    for y in range(16):
        for x in range(16):
            sheen = max(0, 1 - abs((x + y) - 11) / 3) * .5 + max(0, 1 - abs((x + y) - 21) / 2) * .25
            c = lerp((10, 8, 22), (34, 26, 72), .25 * rng.random() + sheen)
            px[y][x] = [*c, 255]
    for x, y in ((4, 10), (12, 4), (9, 13)):
        put(px, x, y, NIGHTGLASS[2])
    frame = canvas()
    for i in range(16):
        for x, y in ((i, 0), (0, i), (i, 15), (15, i)):
            c = NIGHTGLASS[2] if (x == 0 or y == 0) and not (x == 15 or y == 15) else NIGHTGLASS[0]
            put(frame, x, y, c)
            put(px, x, y, lerp(c, (10, 8, 22), .45))
    for x, y in ((3, 4), (4, 3), (11, 12), (12, 11)):
        put(frame, x, y, NIGHTGLASS[2])
    png(tex / "block/one_way_glass_dark.png", px)
    png(tex / "block/one_way_glass_clear.png", frame)


def glass_blocks():
    """Nine shards fused in one pane. Dayglass: warm, seen through, rays in it. Nightglass: a window on nothing, one star."""
    rng = random.Random(36)
    day, night = canvas(), canvas()
    for y in range(16):
        for x in range(16):
            edge = min(x, y, 15 - x, 15 - y)
            lit = (x == 0 or y == 0) and not (x == 15 or y == 15)
            ray = max(0, 1 - abs((x - y) + 3) / 2.2) * .8 + max(0, 1 - abs((x - y) - 6) / 1.4) * .5
            c = lerp(DAYGLASS[1], DAYGLASS[2], .35 + .3 * rng.random())
            c = lerp(c, DAYGLASS[3], min(1, ray))
            put(day, x, y, DAYGLASS[3 if lit else 0] if edge == 0 else DAYGLASS[2 if lit or x + y < 14 else 1] if edge == 1 else c, 255 if edge == 0 else 205 if edge == 1 else 118 + int(70 * min(1, ray)))
            c = lerp(NIGHTGLASS[0], NIGHTGLASS[1], .2 * rng.random() + max(0, 1 - abs((x + y) - 12) / 3) * .45)
            put(night, x, y, NIGHTGLASS[2] if edge == 0 and lit else NIGHTGLASS[0] if edge == 0 else lerp(c, (6, 4, 18), .35), 255 if edge == 0 else 214)
    for x, y in ((10, 5), (9, 5), (11, 5), (10, 4), (10, 6)):
        put(night, x, y, NIGHTGLASS[3 if (x, y) == (10, 5) else 2], 255)
    for x, y in ((4, 11), (5, 3), (12, 12)):
        put(night, x, y, NIGHTGLASS[2], 255)
    png(tex / "block/dayglass_block.png", day)
    png(tex / "block/nightglass_block.png", night)


# ---------------------------------------------------------------- items

def rock(path, palette, seed, poles=False):
    """A raw lump: a lit top left, a shadowed foot, a chipped edge."""
    rng = random.Random(seed)
    px = canvas()
    for y in range(16):
        for x in range(16):
            a = math.atan2(y - 8.4, x - 7.8)
            r = math.hypot((x - 7.8) / 5.6, (y - 8.4) / 4.9)
            if r > .93 + .12 * math.sin(a * 5 + seed) + .05 * math.sin(a * 9):
                continue
            k = .62 - (x + y - 16) / 17 + rng.uniform(-.14, .14)
            put(px, x, y, palette[0] if k < .28 else palette[1] if k < .58 else palette[2] if k < .95 else palette[3])
    if poles:
        for x, y in ((4, 7), (5, 7), (4, 8), (5, 6)):
            put(px, x, y, NORTH[1])
        for x, y in ((10, 9), (11, 9), (11, 10), (10, 10)):
            put(px, x, y, SOUTH[1])
    png(path, outline(px, [c * .45 for c in palette[0]]))


def ingot(path, palette, poles=False):
    """Vanilla's ingot, seen from the same corner."""
    top = {6: (7, 12), 7: (4, 13), 8: (2, 13), 9: (2, 11)}
    px = canvas()
    for y, (x0, x1) in top.items():
        for x in range(x0, x1 + 1):
            put(px, x, y, palette[3] if x - x0 < 2 or y == 6 else palette[2])
    for y in (10, 11, 12):
        for x in range(2, 14 - (y - 10) * 2):
            if x < 9:
                put(px, x, y, palette[1] if y < 12 else palette[0])
    for y in range(8, 12):
        for x in range(9, 14):
            if px[y][x][3] == 0 or y > 9:
                if x + y < 24:
                    put(px, x, y, palette[1] if x < 12 else palette[0])
    if poles:
        for x, y in ((3, 8), (4, 8), (3, 9), (4, 9), (3, 10), (3, 11), (4, 10)):
            put(px, x, y, NORTH[1 + (y < 9)])
        for x, y in ((11, 7), (12, 7), (12, 8), (12, 9), (11, 8), (12, 10)):
            put(px, x, y, SOUTH[1 + (y < 8)])
    png(path, outline(px, [c * .45 for c in palette[0]]))


def shard(path, palette, seed):
    """A splinter of glass, standing, with its bright edge."""
    px = canvas()
    for y in range(1, 15):
        half = 3.2 * min(1, (y - .4) / 5) * min(1, (15.2 - y) / 4)
        mid = 9.6 - y * .28
        for x in range(16):
            d = x - mid
            if abs(d) <= half:
                put(px, x, y, palette[3] if d < -half + 1.1 else palette[2] if d < 0 else palette[1] if d < half - .8 else palette[0])
    for y in range(8, 14):
        for x in range(16):
            d = x - (11.7 - (y - 8) * .1)
            if abs(d) <= 1.3 * min(1, (y - 7.2) / 2.5) and px[y][x][3] == 0:
                put(px, x, y, palette[2] if d < 0 else palette[1])
    put(px, 8, 5, palette[3])
    png(path, outline(px, [c * .5 for c in palette[0]]))


def magnet(path, on):
    """A horseshoe, its poles up. Off, its tips are cold steel."""
    px = canvas()
    for y in range(2, 15):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 8.5)
            leg = y < 8.5 and 3 <= abs(x - 7.5) <= 6
            bend = y >= 8.5 and 2.6 <= r <= 6
            if not (leg or bend):
                continue
            pole = NORTH if x < 7.5 else SOUTH
            c = POLARITE[2] if (x < 3 or (7 < x < 12)) else POLARITE[1]
            if y > 11:
                c = POLARITE[1 if x < 8 else 0]
            if y < 8:
                c = pole[1] if on else lerp(pole[0], POLARITE[1], .5)
                if x in (2, 11):
                    c = pole[2] if on else pole[1]
            if y < 4:
                c = (232, 236, 242) if on else STEEL[2]
            put(px, x, y, c)
    outline(px, (14, 15, 20))
    if on:
        for x, y in ((6, 1), (7, 0), (8, 0), (9, 1)):
            put(px, x, y, (255, 226, 134))
    png(path, px)


def core(path, palette, seed):
    """An Eclipse core: a bead of the ore in a ring of corona gold, four prongs holding it."""
    rng = random.Random(seed)
    gold = [(122, 74, 24), (243, 176, 74), (255, 216, 106)]
    px = canvas()
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 7.5)
            if r <= 3.7:
                k = .75 - (x + y - 11) / 9 + rng.uniform(-.06, .06)
                put(px, x, y, palette[0] if k < .25 else palette[1] if k < .55 else palette[2] if k < .95 else palette[3])
            elif r <= 5.6:
                put(px, x, y, gold[2] if x + y < 13 else gold[1] if x + y < 18 else gold[0])
    for x, y in ((7, 1), (8, 1), (1, 7), (1, 8), (14, 7), (14, 8), (7, 14), (8, 14)):
        put(px, x, y, gold[1])
    png(path, outline(px, (38, 22, 8)))


def ringfire_core(path):
    """The core a ring of fire makes: no bead of ore, but the ring itself, a black moon with the sun burning all round it."""
    fire = [(150, 34, 12), (236, 92, 22), (255, 168, 58), (255, 228, 150), (255, 252, 232)]
    px = canvas()
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            r, a = math.hypot(dx, dy), math.atan2(dy, dx)
            if r <= 2.9:
                put(px, x, y, (16, 10, 14) if r <= 2.2 else (54, 18, 12))
            elif r <= 4.3:
                put(px, x, y, fire[4] if dx + dy < 0 else fire[3])
            elif r <= 5.3:
                put(px, x, y, fire[2] if dx + dy < 2 else fire[1])
            elif r <= 5.3 + 1.7 * max(0, math.sin(a * 4 + .6)) ** .7:
                put(px, x, y, fire[1] if dx + dy < 0 else fire[0])
    png(path, outline(px, (52, 14, 8)))


BOOTS = ["", "", "", "",
         ".####......####.",
         ".####......####.",
         ".####......####.",
         ".####......####.",
         ".####......####.",
         ".####......####.",
         "#####......#####",
         "######....######",
         "######....######"]


def boots():
    """Aerolite boots with Ballast soles: pale above, dead weight below."""
    px = canvas()
    for y, row in enumerate(BOOTS):
        for x, c in enumerate(row):
            if c != "#":
                continue
            left = x < 8
            inner = x - (1 if left else 11)
            k = 3 if inner <= 0 else 2 if inner < 2 else 1 if inner < 3 else 0
            c = AEROLITE[max(k, 1)]
            if y == 4:
                c = AEROLITE[3]
            if y == 7:
                c = BALLAST[3] if inner < 2 else BALLAST[2]
            if y >= 11:
                c = BALLAST[2 if y == 11 else 1]
                if y == 11 and inner <= 0:
                    c = BALLAST[3]
            put(px, x, y, c)
    png(tex / "item/counterweight_boots.png", outline(px, (22, 18, 34)))


def worn_boots():
    """The worn layer, 64x32: vanilla's boot boxes only (each leg box at 0,16, its lower half)."""
    px = canvas(64, 32)
    rng = random.Random(41)
    for y in range(20, 32):
        for x in range(16):
            if y < 26:
                continue
            c = AEROLITE[2] if (x + y) % 5 else AEROLITE[3]
            c = lerp(c, AEROLITE[1], .5 * rng.random())
            if y == 26:
                c = AEROLITE[3]
            if y == 28:
                c = BALLAST[2]
            if y >= 30:
                c = BALLAST[2 if y == 30 else 1]
            put(px, x, y, c)
    for y in range(16, 20):
        for x in range(8, 12):
            put(px, x, y, BALLAST[1 if (x + y) % 3 else 0])
    png(tex / "models/armor/counterweight_layer_1.png", px)


def main():
    ores()
    polarite_block(); ballast_block(); lead_block(); daylight_lamp(); one_way_glass(); glass_blocks()
    rock(tex / "item/raw_polarite.png", POLARITE, 5, True)
    rock(tex / "item/raw_ballast.png", BALLAST, 8)
    ingot(tex / "item/polarite_ingot.png", POLARITE, True)
    ingot(tex / "item/ballast_ingot.png", BALLAST)
    shard(tex / "item/dayglass_shard.png", DAYGLASS, 1)
    shard(tex / "item/nightglass_shard.png", NIGHTGLASS, 2)
    magnet(tex / "item/polarite_magnet.png", False)
    magnet(tex / "item/polarite_magnet_on.png", True)
    for i, (name, palette) in enumerate((("polarite", [NORTH[0], POLARITE[1], POLARITE[2], SOUTH[2]]), ("dayglass", DAYGLASS), ("ballast", BALLAST), ("nightglass", NIGHTGLASS))):
        core(tex / f"item/{name}_core.png", palette, 50 + i)
    ringfire_core(tex / "item/ringfire_core.png")
    boots(); worn_boots()
    if len(sys.argv) > 1:
        from PIL import Image, ImageDraw
        cells = [(n, p[:16]) for n, p in sheet if len(p[0]) == 16]
        cols, size = 8, 160
        out = Image.new("RGB", (cols * size, -(-len(cells) // cols) * (size + 16)), (120, 120, 124))
        draw = ImageDraw.Draw(out)
        for i, (name, p) in enumerate(cells):
            im = Image.new("RGBA", (16, 16))
            im.putdata([tuple(max(0, min(255, int(round(c)))) for c in q) for row in p for q in row])
            im = im.resize((144, 144), Image.NEAREST)
            x, y = i % cols * size + 8, i // cols * (size + 16) + 4
            out.paste(im, (x, y), im)
            draw.text((x, y + 146), name, fill=(255, 255, 255))
        out.save(sys.argv[1])


if __name__ == "__main__":
    main()
