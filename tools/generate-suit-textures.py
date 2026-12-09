"""Generate the original textures for lead, the protective suits, the Suit Fabricator and the ember body under a burning
player's skin (standard library only).

Run: py -3 tools/generate-suit-textures.py
Output is deterministic, so regenerating does not change committed files.

The suits' worn textures are 128x64 and painted box by box (see "worn armour" below): every detail box of
client/SuitModels is listed here too, and the script stops if the two disagree or two boxes share texture.

Palettes:
  lead / galena   blue-grey metal          (58,62,70) .. (226,232,238)
  radiation suit  hazard-yellow cloth 3A2C06..F8E296 (creased), black rubber 060607..8E9198 (visor frame, respirator,
                  harness, gauntlets, over-boots, belt), silver tape 4E5258..F6F7F8, steel 2C3036..E4E8EC (tank,
                  cartridges), brass valve, amber leaded-glass visor 2E1603..FFEFC4 with a streak of sky
  velocity suit   the dye: greyscale 4C4C4C..F6F6F6 in panels (red by default); undyed over it, white ceramic
                  5E6066..FFFFFF (fins, chest plate with the V cut through it, spine plate, shoulder caps, forearm and
                  knee guards, belt, boots) and the charcoal under-suit 121316..383B43 (sides, elbows, hands, soles),
                  pale lenses
  aramid fibre    Kevlar gold              (214,170,58)
  ember body      charred muscle (92,20,14), charcoal bones (30,8,6), glowing cracks (255,120,30)
"""
import pathlib
import random
import re
import struct
import zlib

root = pathlib.Path(__file__).resolve().parents[1]
tex = root / "src/main/resources/assets/heroesevolved/textures"

T = (0, 0, 0, 0)


def png(path, pixels):
    h, w = len(pixels), len(pixels[0])
    raw = b"".join(b"\x00" + bytes(max(0, min(255, int(c))) for px in row for c in px) for row in pixels)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def png_strip(path, frames, frametime):
    """An animated block texture (frames stacked top to bottom) and its .mcmeta."""
    png(path, [row for frame in frames for row in frame])
    with open(str(path) + ".mcmeta", "w", encoding="utf-8", newline="\n") as meta:
        meta.write('{\n  "animation": {\n    "frametime": %d\n  }\n}\n' % frametime)


def canvas(w, h, fill=T):
    return [[list(fill) for _ in range(w)] for _ in range(h)]


def shade(c, k):
    return [c[0] * k, c[1] * k, c[2] * k, c[3] if len(c) > 3 else 255]


def rgba(c, a=255):
    return [c[0], c[1], c[2], a]


def mix(a, b, k):
    return [a[i] + (b[i] - a[i]) * k for i in range(3)] + [255]


# ---------------------------------------------------------------- blocks

GALENA = [(58, 62, 70), (100, 108, 120), (150, 158, 172), (196, 204, 214), (232, 236, 242)]


def lead_ores():
    """Overlays drawn over vanilla stone and deepslate by the block models (tools/ore_overlay.py, Trello #246): blocky
    galena lumps, blue-grey and bright where lit."""
    import sys
    sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
    from ore_overlay import overlay
    ore = [GALENA[0], GALENA[2], GALENA[3], GALENA[4]]
    png(tex / "block/lead_ore_overlay.png", overlay(
        [(2, 2, "pair"), (9, 1, "bar"), (6, 6, "chunk"), (12, 7, "pair"), (2, 11, "blob"), (9, 12, "bar"), (13, 13, "dot")],
        ore, "stone", 1))
    png(tex / "block/deepslate_lead_ore_overlay.png", overlay(
        [(1, 1, "bar"), (10, 2, "pair"), (5, 6, "blob"), (12, 8, "tick"), (1, 11, "pair"), (8, 11, "chunk"), (13, 13, "dot")],
        ore, "deepslate", 2))
    for old in ("lead_ore.png", "deepslate_lead_ore.png"):
        (tex / "block" / old).unlink(missing_ok=True)


def leaded_glass():
    """A leaded window: dark lead cames in a diamond lattice holding pale amber panes."""
    px = canvas(16, 16)
    for y in range(16):
        for x in range(16):
            came = x in (0, 15) or y in (0, 15) or (x + y) % 8 == 0 or (x - y) % 8 == 0
            if came:
                px[y][x] = [70, 74, 80, 255]
            else:
                glint = 40 if (x + 2 * y) % 11 == 0 else 0
                px[y][x] = [226 + glint // 4, 198 + glint // 3, 140 + glint, 72 + glint]
    png(tex / "block/leaded_glass.png", px)


STEEL = [(54, 58, 64), (92, 98, 106), (132, 138, 146), (170, 176, 184)]


def bench_side(seed, top=False, front=False, bottom=False, press=None):
    rng = random.Random(seed)
    px = canvas(16, 16)
    for y in range(16):
        for x in range(16):
            edge = x in (0, 15) or y in (0, 15)
            px[y][x] = rgba(STEEL[0] if edge else STEEL[1 + (rng.random() < 0.25)])
    if bottom:
        return px
    if top:
        # A green cutting mat with a grid, a bolt of ember-red cloth and a sheet of lead.
        for y in range(2, 14):
            for x in range(2, 14):
                px[y][x] = [46, 104, 70, 255] if (x % 4 and y % 4) else [80, 150, 104, 255]
        for y in range(3, 7):
            for x in range(3, 10):
                px[y][x] = rgba(shade((176, 46, 32), 0.85 + 0.15 * (y % 2)))
        for y in range(9, 13):
            for x in range(8, 13):
                px[y][x] = rgba(GALENA[2 + (x + y) % 2])
        px[11][3] = px[11][4] = [210, 210, 214, 255]  # shears
        px[10][5] = px[12][5] = [210, 210, 214, 255]
        return px
    if front:
        # A press with a hazard stripe, a lit gauge and a drawer.
        for x in range(1, 15):
            for y in (2, 3):
                px[y][x] = [214, 170, 40, 255] if (x + y) % 4 < 2 else [30, 30, 32, 255]
        if press is None:
            for y in range(5, 10):
                for x in range(3, 13):
                    px[y][x] = rgba(STEEL[2] if y == 5 else STEEL[0])
            px[7][7] = px[7][8] = [255, 140, 50, 255]
        else:
            # Pressing: the platen drops onto the bed and lifts again, the gauge burns and sparks fly at the bite.
            drop = (0, 1, 2, 3, 4, 3, 2, 1)[press]
            for y in range(5, 11):
                for x in range(3, 13):
                    px[y][x] = [26, 26, 30, 255]
            for x in range(3, 13):
                px[10][x] = [255, 196, 96, 255] if drop == 4 else rgba(STEEL[3])
            for y in range(5 + drop, 7 + drop):
                for x in range(3, 13):
                    px[y][x] = rgba(STEEL[2] if y == 5 + drop else STEEL[0])
            px[4][7] = px[4][8] = rgba(STEEL[3])
            px[7 + drop if drop < 3 else 6][1] = [255, 200, 80, 255]
            px[3][13] = [255, 140 + 20 * drop, 50, 255]
            if drop >= 3:
                px[9][2] = px[9][13] = [255, 230, 150, 255]
                px[8][1] = px[8][14] = [255, 170, 60, 255]
        for x in range(4, 12):
            px[12][x] = rgba(STEEL[3])
        px[13][7] = px[13][8] = rgba(STEEL[0])
        return px
    # Sides: rolls of lead sheet and aramid cloth on rails.
    for y in range(4, 7):
        for x in range(2, 14):
            px[y][x] = rgba(GALENA[1 + (y == 4) + (x % 5 == 0)])
    for y in range(9, 12):
        for x in range(2, 14):
            px[y][x] = rgba(shade((214, 170, 58), 0.8 + 0.2 * (y == 9)))
    return px


def fabricator():
    png(tex / "block/suit_fabricator_top.png", bench_side(3, top=True))
    png(tex / "block/suit_fabricator_front.png", bench_side(4, front=True))
    png_strip(tex / "block/suit_fabricator_front_on.png", [bench_side(4, front=True, press=f) for f in range(8)], 2)
    png(tex / "block/suit_fabricator_side.png", bench_side(5))
    png(tex / "block/suit_fabricator_bottom.png", bench_side(6, bottom=True))


# ---------------------------------------------------------------- material items

def sprite(mask, colors):
    """A 16x16 icon from a mask of characters, each mapped to a colour; '.' is clear. Edges are shaded."""
    px = canvas(16, 16)
    for y, row in enumerate(mask):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            c = list(colors[ch]) + [255]
            up = y == 0 or mask[y - 1][x] == "."
            left = x == 0 or row[x - 1] == "."
            down = y == 15 or mask[y + 1][x] == "."
            right = x == 15 or row[x + 1] == "."
            if ch == "#":
                if up or left:
                    c = shade(c, 1.18)
                if down or right:
                    c = shade(c, 0.62)
            px[y][x] = c
    return px


INGOT = [
    "................",
    "................",
    "................",
    "................",
    "................",
    ".......####.....",
    ".....########...",
    "...###########..",
    "..############..",
    "..###########...",
    "..#########.....",
    "...######.......",
    "................",
    "................",
    "................",
    "................",
]
RAW = [
    "................",
    "................",
    "................",
    "......###.......",
    "....######......",
    "...########.....",
    "..##########....",
    "..###########...",
    "...##########...",
    "...#########....",
    "....#######.....",
    ".....####.......",
    "................",
    "................",
    "................",
    "................",
]
SKEIN = [
    "................",
    "................",
    "....######......",
    "...#lllll##.....",
    "..##l###ll##....",
    "..#l##.##l##....",
    "..#l#...#l##....",
    "..#l##.##l##....",
    "..##l###l##.....",
    "...##lll##......",
    "....######......",
    ".......##.......",
    "........##......",
    ".........##.....",
    "..........#.....",
    "................",
]
TILE = [
    "................",
    "................",
    "................",
    "...##########...",
    "...#llllllll#...",
    "...#l######d#...",
    "...#l######d#...",
    "...#l######d#...",
    "...#l######d#...",
    "...#l######d#...",
    "...#dddddddd#...",
    "...##########...",
    "................",
    "................",
    "................",
    "................",
]
FILTER = [
    "................",
    "................",
    ".....######.....",
    "....#llllll#....",
    "....########....",
    "....#yyyyyy#....",
    "....########....",
    "....#dddddd#....",
    "....#d#d#d##....",
    "....#dddddd#....",
    "....#d#d#d##....",
    "....########....",
    ".....######.....",
    "................",
    "................",
    "................",
]


def materials():
    lead = {"#": (130, 138, 150)}
    png(tex / "item/lead_ingot.png", sprite(INGOT, lead))
    png(tex / "item/raw_lead.png", sprite(RAW, {"#": (112, 116, 126)}))
    png(tex / "item/aramid_fiber.png", sprite(SKEIN, {"#": (190, 146, 44), "l": (238, 204, 104)}))
    png(tex / "item/unfired_ceramic_plate.png", sprite(TILE, {"#": (166, 150, 132), "l": (196, 182, 164), "d": (128, 114, 98)}))
    png(tex / "item/ceramic_plate.png", sprite(TILE, {"#": (232, 228, 216), "l": (252, 250, 244), "d": (60, 58, 56)}))
    png(tex / "item/respirator_filter.png", sprite(FILTER, {"#": (60, 62, 66), "l": (120, 124, 130), "y": (214, 170, 40), "d": (34, 34, 36)}))


# ---------------------------------------------------------------- suit icons
#
# Redrawn with the suits (5 December 2026) so each icon shows what the worn piece is: the hood's framed visor and
# cartridges, the coat's label, gauntlets and belt, the trousers' pockets, the over-boots' taped cuffs; the velocity
# suit's fins and slanted lenses, white plates and charcoal under-suit. Every opaque pixel is shaded by the item's
# outline (lit where the pixel above or to the left is clear, dark where the one below or to the right is).

# The radiation suit: # cloth, k rubber, v amber glass, w its glint, g steel grille, s steel cartridge, y yellow band,
# L and K the label's caution stripes, p a pocket, t tape. (A trefoil in six pixels read as a smiling face.)
RAD_HOOD = [
    "................",
    "................",
    ".....######.....",
    "....########....",
    "...##########...",
    "...#kkkkkkkk#...",
    "...#kvvvwvvk#...",
    "...#kvvwvvvk#...",
    "...#kkkkkkkk#...",
    "...###kkkk###...",
    "..ssy#kggk#yss..",
    "..ssy#kkkk#yss..",
    "....kkkkkkkk....",
    "................",
    "................",
    "................",
]
RAD_COAT = [
    "................",
    "..###......###..",
    ".####......####.",
    ".#####....#####.",
    ".##############.",
    ".kk##KKLLKK##kk.",
    "..k##KLLKKL##k..",
    "...##LLKKLL##...",
    "...##LKKLLK##...",
    "...##KKLLKK##...",
    "...kkkkggkkkk...",
    "...##########...",
    "...##########...",
    "...##########...",
    "....########....",
    "................",
]
RAD_TROUSERS = [
    "................",
    "...kkkkkkkkkk...",
    "...##########...",
    "...####..####...",
    "...###....###...",
    "...pp#....#pp...",
    "...pp#....#pp...",
    "...###....###...",
    "...###....###...",
    "...###....###...",
    "...###....###...",
    "...###....###...",
    "...###....###...",
    "...###....###...",
    "................",
    "................",
]
RAD_BOOTS = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "..ttt......ttt..",
    "..kkk......kkk..",
    "..kkk......kkk..",
    "..kkk......kkk..",
    ".kkkk.....kkkk..",
    ".rrrrr...rrrrr..",
    ".rrrrr...rrrrr..",
    "................",
]
RAD_ICON = {"#": (201, 162, 39), "k": (40, 40, 44), "v": (196, 128, 40), "w": (250, 214, 140), "g": (150, 156, 164),
            "s": (140, 146, 156), "y": (226, 186, 60), "L": (240, 206, 88), "K": (22, 22, 24), "p": (168, 132, 28),
            "t": (196, 200, 206), "r": (24, 24, 26)}

# The velocity suit: # the dye (the base layer, light grey), v the dye showing through the V cut; w white ceramic,
# c charcoal and e lenses (the undyed overlay).
VEL_COWL = [
    "................",
    "................",
    "....########....",
    "..w##########w..",
    ".ww##########ww.",
    "..w##########w..",
    "...#ee####ee#...",
    "...##e####e##...",
    "...##########...",
    "...###....###...",
    "...###....###...",
    "....##....##....",
    "................",
    "................",
    "................",
    "................",
]
VEL_SUIT = [
    "................",
    "..www......www..",
    ".wwww......wwww.",
    ".#####....#####.",
    ".c##wvwwwwvw##c.",
    ".cc#wwvwwvww#cc.",
    "..c#wwwvvwww#c..",
    "...cwwwwwwwwc...",
    "...c########c...",
    "...c########c...",
    "...c########c...",
    "...wwww##wwww...",
    "...c########c...",
    "...c########c...",
    "....########....",
    "................",
]
VEL_LEGGINGS = [
    "................",
    "...##########...",
    "...##########...",
    "...####..####...",
    "...c##....##c...",
    "...c##....##c...",
    "...cww....wwc...",
    "...cww....wwc...",
    "...c##....##c...",
    "...c##....##c...",
    "...c##....##c...",
    "...c##....##c...",
    "...c##....##c...",
    "...c##....##c...",
    "................",
    "................",
]
VEL_BOOTS = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "..www......www..",
    "..www......www..",
    "..www......www..",
    "..www......www..",
    ".wwww.....wwww..",
    ".wwwww...wwwww..",
    ".ccccc...ccccc..",
    "................",
]
VEL_BASE = {"#": (210, 210, 210), "v": (186, 186, 186)}
VEL_TRIM = {"w": (240, 240, 242), "c": (40, 42, 48), "e": (206, 226, 240)}
# The velocity suit's chest mark: a bold V (for velocity) cut through a white plate, so the suit's own colour shows in
# it. 1 marks a cut.
CHEVRONS = [
    "100001",
    "110011",
    "011110",
    "001100",
    "000000",
]


def icon(mask, colours):
    """A 16x16 icon of the mask's characters that have a colour here; '.' is clear, and so is any character this layer
    leaves to the other. Every pixel is shaded by the whole mask's outline, so a layer drawn over another shades the
    same way."""
    assert len(mask) == 16 and all(len(row) == 16 for row in mask), mask
    px = canvas(16, 16)
    for y, row in enumerate(mask):
        for x, ch in enumerate(row):
            if ch not in colours:
                continue
            c = list(colours[ch]) + [255]
            if y == 0 or mask[y - 1][x] == "." or x == 0 or row[x - 1] == ".":
                c = shade(c, 1.15)
            if y == 15 or mask[y + 1][x] == "." or x == 15 or row[x + 1] == ".":
                c = shade(c, .7)
            px[y][x] = c
    return px


def suit_icons():
    for name, mask in (("radiation_hood", RAD_HOOD), ("radiation_coat", RAD_COAT), ("radiation_trousers", RAD_TROUSERS),
                       ("radiation_boots", RAD_BOOTS)):
        png(tex / f"item/{name}.png", icon(mask, RAD_ICON))
    for name, mask in (("velocity_cowl", VEL_COWL), ("velocity_suit", VEL_SUIT), ("velocity_leggings", VEL_LEGGINGS),
                       ("velocity_boots", VEL_BOOTS)):
        png(tex / f"item/{name}.png", icon(mask, VEL_BASE))
        png(tex / f"item/{name}_overlay.png", icon(mask, VEL_TRIM))


# ---------------------------------------------------------------- worn armour (128x64: vanilla's layout in the corner)
#
# Rebuilt 5 December 2026 the way Rime and Bedrock Mail were (docs/agents/conjuring.md, "Armour reads as armour"):
# each suit reads through separate panels with a lit top edge and a shadowed foot, a dark under-layer showing between
# them, a silhouette that breaks the body's outline and one emblem, painted box by box so every face gets the shading of
# its direction. The boxes below repeat every detail box of client/SuitModels with the same texture offset and size;
# check_layout() fails if they disagree with the Java or if two boxes share texture.

AW, AH = 128, 64
TONE = {"top": 4.0, "front": 3.1, "right": 2.6, "left": 2.6, "back": 2.8, "bottom": 1.2}
SUITS_JAVA = root / "src/main/java/com/jayptucker/heroesevolved/client/SuitModels.java"


def faces(ox, oy, w, h, d):
    """A box's six faces in a texture: name -> (x, y, width, height). A side face's column next to the front is its last
    ("right", the -x side) or its first ("left"); the top face's row next to the front is its last."""
    return {"top": (ox + d, oy, w, d), "bottom": (ox + d + w, oy, w, d), "right": (ox, oy + d, d, h),
            "front": (ox + d, oy + d, w, h), "left": (ox + d + w, oy + d, d, h), "back": (ox + 2 * d + w, oy + d, w, h)}


def paint(px, face, fn):
    x0, y0, w, h = face
    for y in range(h):
        for x in range(w):
            c = fn(x, y, w, h)
            if c is not None:
                px[y0 + y][x0 + x] = list(c)


# The vanilla parts: (u, v, width, height, depth).
V_HEAD, V_BODY, V_ARM, V_LEG = (0, 0, 8, 8, 8), (16, 16, 8, 12, 4), (40, 16, 4, 12, 4), (0, 16, 4, 12, 4)
VANILLA = {"head": V_HEAD, "body": V_BODY, "arm": V_ARM, "leg": V_LEG}

# Every detail box of SuitModels, per layer method: (u, v, width, height, depth). Mirrored left-side boxes share their
# texture and are listed once.
RAD_OUTER = {
    "visor": (32, 0, 8, 5, 1),
    "cup": (32, 6, 4, 3, 2),
    "cartridge": (50, 0, 2, 2, 3),
    "neck seal": (64, 0, 8, 1, 8),
    "label": (64, 9, 7, 7, 1),
    "trefoil blade": (80, 9, 1, 1, 1),
    "trefoil blade's end": (80, 12, 3, 1, 1),
    "trefoil dot": (86, 9, 1, 1, 1),
    "belt": (64, 17, 8, 2, 4),
    "glove": (64, 23, 4, 4, 4),
    "boot cuff": (88, 17, 4, 2, 4),
    "tank": (96, 0, 4, 9, 3),
    "sole": (104, 17, 4, 1, 4),
    "valve": (110, 0, 2, 2, 2),
    "toe cap": (110, 4, 4, 2, 1),
    "handwheel": (110, 7, 3, 1, 1),
}
RAD_INNER = {"pocket": (32, 0, 1, 3, 3)}
VEL_OUTER = {
    "fin": (32, 0, 1, 2, 5),
    "fin tip": (44, 0, 1, 2, 2),
    "chest plate": (50, 0, 6, 5, 1),
    "forearm guard": (32, 7, 4, 3, 4),
    "spine plate": (48, 7, 4, 7, 1),
    "shoulder cap": (64, 0, 4, 2, 4),
    "boot cuff": (64, 6, 4, 1, 4),
    "belt": (80, 0, 8, 2, 4),
    "sole": (80, 6, 4, 1, 4),
    "toe cap": (96, 6, 4, 2, 1),
}
VEL_INNER = {"knee guard": (32, 0, 3, 3, 1)}


def java_boxes(method):
    """(u, v, width, height, depth) of every textured box in one of SuitModels' layer methods."""
    src = SUITS_JAVA.read_text(encoding="utf-8")
    start = src.index(f"static LayerDefinition {method}()")
    body = src[start:src.index("return LayerDefinition.create", start)]
    found = set()
    for m in re.finditer(r"texOffs\((\d+),\s*(\d+)\)(?:(?!texOffs).)*?\.addBox\(", body, re.S):
        depth, args, arg = 1, [], ""
        for ch in body[m.end():]:  # the arguments up to the matching bracket, split at the top level's commas
            depth += (ch == "(") - (ch == ")")
            if depth == 0 or (ch == "," and depth == 1):
                args.append(arg.strip())
                arg = ""
                if depth == 0:
                    break
            else:
                arg += ch
        found.add((int(m.group(1)), int(m.group(2))) + tuple(int(float(a.rstrip("F"))) for a in args[3:6]))
    return found


def check_layout(method, boxes):
    """The generator's boxes are SuitModels' boxes, and no two (the vanilla parts included) paint the same pixel."""
    want, have = java_boxes(method), set(boxes.values())
    if want != have:
        raise SystemExit(f"{method}: SuitModels has {sorted(want - have)} that the generator lacks, "
                         f"and the generator has {sorted(have - want)} that SuitModels lacks")
    used = {}
    for label, box in {**VANILLA, **boxes}.items():
        for x, y, w, h in faces(*box).values():
            for yy in range(y, y + h):
                for xx in range(x, x + w):
                    if not (0 <= xx < AW and 0 <= yy < AH):
                        raise SystemExit(f"{method}: {label} runs off the texture at {xx},{yy}")
                    other = used.setdefault((xx, yy), label)
                    if other != label:
                        raise SystemExit(f"{method}: {label} and {other} share texture at {xx},{yy}")


def rgb(h):
    return [(h >> 16) & 255, (h >> 8) & 255, h & 255]


def ramp(colours, t):
    t = max(0.0, min(len(colours) - 1.0, t))
    i = min(int(t), len(colours) - 2)
    return mix(colours[i], colours[i + 1], t - i)[:3]


def rows(rect, r0, r1):
    """Rows r0 to r1 of a face."""
    x, y, w, h = rect
    return (x, y + r0, w, r1 - r0 + 1)


def shaded(px, rect, kind, rng, colours, shift=0.0, lit=1.2, dark=1.5, noise=.1, folds=(), sheen=None):
    """One face of a panel: the face's tone, a lit top row and a shadowed foot so each piece reads apart from the next
    (soft bevels read as one flat colour at Minecraft's scale), the left column a little lit and the right a little dark.
    folds are rows creased darker under a lit row (cloth); sheen is a column with a gloss highlight (rubber)."""
    fx, fy, fw, fh = rect
    for j in range(fh):
        for i in range(fw):
            t = TONE[kind] + shift
            if fh > 1 and j == 0:
                t += lit
            if fh > 1 and j == fh - 1:
                t -= dark
            if fw > 2 and i == 0:
                t += .4
            if fw > 2 and i == fw - 1:
                t -= .6
            if j in folds:
                t -= 1.0
            if j + 1 in folds:
                t += .35
            if sheen is not None and i == sheen and 0 < j < fh - 1:
                t += 1.3
            t += rng.uniform(-noise, noise)
            px[fy + j][fx + i] = ramp(colours, t) + [255]


def each(px, box, fn):
    for kind, rect in faces(*box).items():
        fn(kind, rect)


# ---------------------------------------------------------------- the radiation suit

HAZ_YELLOW = [rgb(0x3A2C06), rgb(0x6E5410), rgb(0xA8801C), rgb(0xCFA22A), rgb(0xE8C04A), rgb(0xF8E296)]
HAZ_RUBBER = [rgb(0x060607), rgb(0x111114), rgb(0x1E1F23), rgb(0x303238), rgb(0x50535A), rgb(0x8E9198)]
HAZ_TAPE = [rgb(0x4E5258), rgb(0x7C8087), rgb(0xA8ACB2), rgb(0xCDD0D5), rgb(0xE6E8EB), rgb(0xF6F7F8)]
HAZ_STEEL = [rgb(0x2C3036), rgb(0x4C525A), rgb(0x737A83), rgb(0x9AA1AA), rgb(0xC0C6CD), rgb(0xE4E8EC)]
HAZ_BRASS = [rgb(0x3A2A0E), rgb(0x6E5220), rgb(0xA8843A), rgb(0xD0AC58), rgb(0xEAD08A), rgb(0xFAF0C8)]
HAZ_AMBER = [rgb(0x2E1603), rgb(0x6A3A0C), rgb(0xA86A1A), rgb(0xD89A34), rgb(0xF2C868), rgb(0xFFEFC4)]


def cloth(px, rect, kind, rng, shift=0.0, folds=()):
    shaded(px, rect, kind, rng, HAZ_YELLOW, shift, lit=.8, dark=1.0, noise=.12, folds=folds)


def rubber(px, rect, kind, rng, shift=0.0, sheen=None):
    shaded(px, rect, kind, rng, HAZ_RUBBER, shift - 1.2, lit=1.1, dark=.8, noise=.08, sheen=sheen)


def taped(px, box, rng):
    """A rubber cuff with a band of tape round its top: tape on the top face and the top row of each side."""
    for kind, rect in faces(*box).items():
        if kind == "top":
            shaded(px, rect, kind, rng, HAZ_TAPE, -.4, noise=.05)
        elif kind == "bottom":
            rubber(px, rect, kind, rng)
        else:
            shaded(px, rows(rect, 0, 0), kind, rng, HAZ_TAPE, .2, noise=.05)
            rubber(px, rows(rect, 1, rect[3] - 1), kind, rng, sheen=1 if kind in ("front", "right") else None)


def radiation_outer():
    """The hood, the coat and the over-boots (radiation_suit_layer_1.png)."""
    check_layout("radiationOuter", RAD_OUTER)
    rng = random.Random(1201)
    px = canvas(AW, AH)

    # The hood: cloth, creased at the sides and back, with the mask's harness round it: straps level with the visor and
    # the respirator, joined at a pad behind.
    head = faces(*V_HEAD)
    for kind, rect in head.items():
        cloth(px, rect, kind, rng, .1, folds=(5,) if kind in ("right", "left", "back") else ())
    for kind in ("right", "left", "back"):
        for j in (2, 6):
            rubber(px, rows(head[kind], j, j), kind, rng, .2)
    x, y, w, h = head["back"]
    rubber(px, (x + 3, y + 2, 2, 5), "back", rng, .3)

    # The coat: cloth, a lead-grey seam down each side, the tank's straps over the shoulders and down the back.
    body = faces(*V_BODY)
    for kind, rect in body.items():
        cloth(px, rect, kind, rng, folds=(11,) if kind in ("front", "back") else (7,))
    for kind in ("right", "left"):
        shaded(px, (body[kind][0] + 2, body[kind][1], 1, 12), kind, rng, HAZ_TAPE, -1.6, noise=.04)
    for kind, length in (("back", 10), ("top", 4)):
        x, y, w, h = body[kind]
        for i in (1, 6):
            rubber(px, (x + i, y, 1, length), kind, rng, .3)

    # Sleeves creased at the elbow, rubber hands (the gauntlets cover the forearms).
    arm = faces(*V_ARM)
    for kind, rect in arm.items():
        if kind == "top":
            cloth(px, rect, kind, rng)
        elif kind == "bottom":
            rubber(px, rect, kind, rng)
        else:
            cloth(px, rows(rect, 0, 7), kind, rng, folds=(4,))
            rubber(px, rows(rect, 8, 11), kind, rng)

    # Over-boots: rubber from the cuff down, nothing above, so boots worn alone stop at the shin.
    leg = faces(*V_LEG)
    for kind, rect in leg.items():
        if kind == "bottom":
            rubber(px, rect, kind, rng, -.6)
        elif kind != "top":
            rubber(px, rows(rect, 7, 11), kind, rng, sheen=1 if kind == "front" else None)

    # The visor: amber glass in a rubber frame, a streak of sky reflected across it.
    each(px, RAD_OUTER["visor"], lambda kind, rect: rubber(px, rect, kind, rng))
    x, y, w, h = faces(*RAD_OUTER["visor"])["front"]
    for j in range(1, 4):
        for i in range(1, 7):
            t = 2.9 + (.7 if j == 1 else -.5 if j == 3 else 0) + (.3 if i == 1 else -.3 if i == 6 else 0)
            px[y + j][x + i] = ramp(HAZ_AMBER, t + rng.uniform(-.06, .06)) + [255]
    for i, j, t in ((5, 1, 4.9), (4, 2, 4.4), (3, 3, 3.8)):
        px[y + j][x + i] = ramp(HAZ_AMBER, t) + [255]

    # The respirator: a rubber cup with a steel exhalation grille, a filter cartridge either side (steel, a yellow band
    # round it, a dark perforated face).
    each(px, RAD_OUTER["cup"], lambda kind, rect: rubber(px, rect, kind, rng, .2))
    x, y, w, h = faces(*RAD_OUTER["cup"])["front"]
    for i in (1, 2):
        px[y + 1][x + i] = ramp(HAZ_STEEL, 3.6 - .5 * (i - 1)) + [255]
        px[y + 2][x + i] = ramp(HAZ_STEEL, 1.6) + [255]
    for kind, (x, y, w, h) in faces(*RAD_OUTER["cartridge"]).items():
        if kind == "front":
            for j in range(h):
                for i in range(w):
                    px[y + j][x + i] = ramp(HAZ_STEEL, 1.0 if (i + j) % 2 else 2.4) + [255]
            continue
        shaded(px, (x, y, w, h), kind, rng, HAZ_STEEL, -.4 if kind == "back" else .1, noise=.05)
        if kind in ("right", "left"):
            shaded(px, (x + 1, y, 1, h), kind, rng, HAZ_YELLOW, .5, noise=.05)
        elif kind in ("top", "bottom"):
            shaded(px, (x, y + 1, w, 1), kind, rng, HAZ_YELLOW, .3, noise=.05)
    each(px, RAD_OUTER["neck seal"], lambda kind, rect: rubber(px, rect, kind, rng, -.2))

    # The label: bright yellow, its black edges framing it from any angle but straight on. The trefoil stands off it in
    # 3D, black (SuitModels: drawn flat in seven pixels, every version read as a face).
    for kind, rect in faces(*RAD_OUTER["label"]).items():
        if kind == "front":
            shaded(px, rect, kind, rng, HAZ_YELLOW, 1.0, lit=.5, dark=.7, noise=.05)
        else:
            rubber(px, rect, kind, rng, -.3)
    for name in ("trefoil blade", "trefoil blade's end", "trefoil dot"):
        each(px, RAD_OUTER[name], lambda kind, rect: rubber(px, rect, kind, rng, -.5))

    # The belt, a steel buckle at the front.
    each(px, RAD_OUTER["belt"], lambda kind, rect: rubber(px, rect, kind, rng, -.1))
    x, y, w, h = faces(*RAD_OUTER["belt"])["front"]
    for j in range(h):
        for i in (3, 4):
            px[y + j][x + i] = ramp(HAZ_TAPE, 3.6 - 1.4 * j - .3 * (i - 3)) + [255]

    # Gauntlets and boot cuffs taped at the top; soles with a tread; toe caps.
    taped(px, RAD_OUTER["glove"], rng)
    taped(px, RAD_OUTER["boot cuff"], rng)
    for kind, rect in faces(*RAD_OUTER["sole"]).items():
        rubber(px, rect, kind, rng, -.5)
        if kind == "bottom":
            x, y, w, h = rect
            for j in range(0, h, 2):
                for i in range(w):
                    px[y + j][x + i] = ramp(HAZ_RUBBER, .2) + [255]
    each(px, RAD_OUTER["toe cap"], lambda kind, rect: rubber(px, rect, kind, rng, .1, sheen=1 if kind == "front" else None))

    # The air tank: a steel cylinder (lit down one side, dark at the edges), held by two straps, a yellow band round it.
    roll = {4: [-.9, .9, .2, -1.1], 3: [-.6, .6, -.8]}
    for kind, (x, y, w, h) in faces(*RAD_OUTER["tank"]).items():
        for j in range(h):
            for i in range(w):
                t = TONE[kind] + (roll[w][i] if kind not in ("top", "bottom") else 0) + rng.uniform(-.05, .05)
                if kind in ("top", "bottom"):
                    px[y + j][x + i] = ramp(HAZ_STEEL, t + (.4 if kind == "top" else 0)) + [255]
                    continue
                t += .7 if j == 0 else -.8 if j == h - 1 else 0
                c = ramp(HAZ_RUBBER, t - 1.6) if j in (1, 7) else ramp(HAZ_YELLOW, t + .4) if j in (3, 4) else ramp(HAZ_STEEL, t)
                px[y + j][x + i] = c + [255]
    each(px, RAD_OUTER["valve"], lambda kind, rect: shaded(px, rect, kind, rng, HAZ_BRASS, -.2, noise=.05))
    each(px, RAD_OUTER["handwheel"], lambda kind, rect: rubber(px, rect, kind, rng, .4))
    png(tex / "models/armor/radiation_suit_layer_1.png", px)


def radiation_inner():
    """The trousers (radiation_suit_layer_2.png): an elastic waist, cloth creased at the knee, a seam down the outside
    of each leg and a pocket on it."""
    check_layout("radiationInner", RAD_INNER)
    rng = random.Random(1202)
    px = canvas(AW, AH)
    for kind, rect in faces(*V_BODY).items():
        if kind in ("top", "bottom"):
            cloth(px, rect, kind, rng)
        else:
            rubber(px, rows(rect, 8, 8), kind, rng)
            cloth(px, rows(rect, 9, 11), kind, rng)
    leg = faces(*V_LEG)
    for kind, rect in leg.items():
        cloth(px, rect, kind, rng, folds=(6,) if kind not in ("top", "bottom") else ())
    shaded(px, (leg["right"][0] + 1, leg["right"][1], 1, 12), "right", rng, HAZ_TAPE, -1.6, noise=.04)
    for kind, rect in faces(*RAD_INNER["pocket"]).items():
        cloth(px, rect, kind, rng, -.1)
        if kind == "right":  # the outer face: a flap over the top and a steel snap
            x, y, w, h = rect
            shaded(px, (x, y, w, 1), kind, rng, HAZ_YELLOW, .9, noise=.05)
            px[y][x + 1] = ramp(HAZ_TAPE, 3.4) + [255]
    png(tex / "models/armor/radiation_suit_layer_2.png", px)


# ---------------------------------------------------------------- the velocity suit
#
# Two textures a layer: the base is greyscale and takes the dye (red by default), the overlay is drawn undyed over it:
# white ceramic heat-shield plates and the charcoal aramid under-suit at the sides, elbows, hands and soles.

VEL_GREY = [rgb(0x4C4C4C), rgb(0x767676), rgb(0x9E9E9E), rgb(0xC6C6C6), rgb(0xE0E0E0), rgb(0xF6F6F6)]
VEL_CERAMIC = [rgb(0x5E6066), rgb(0x8E9096), rgb(0xBCBEC3), rgb(0xDDDEE1), rgb(0xEFEFF1), rgb(0xFFFFFF)]
VEL_WEAVE = [rgb(0x121316), rgb(0x1C1D21), rgb(0x282A30), rgb(0x383B43)]
VEL_LENS = [rgb(0x6E8494), rgb(0xA8C4D6), rgb(0xCEE2F0), rgb(0xF4FAFF)]
# The cowl's lenses on its front face (x, y, tone): each slants down towards the nose, brightest at its outer corner.
LENSES = [(1, 3, 3.0), (2, 3, 2.2), (2, 4, 1.6), (6, 3, 3.0), (5, 3, 2.2), (5, 4, 1.6)]


def dyed(px, rect, kind, rng, shift=0.0, folds=()):
    shaded(px, rect, kind, rng, VEL_GREY, shift, lit=.8, dark=1.2, noise=.05, folds=folds)


def ceramic(px, rect, kind, rng, shift=0.0):
    shaded(px, rect, kind, rng, VEL_CERAMIC, shift, lit=1.0, dark=1.6, noise=.05)


def weave(px, rect):
    """The charcoal under-suit: a fine diagonal twill, no noise."""
    x, y, w, h = rect
    for j in range(h):
        for i in range(w):
            k = (i + j) % 3
            px[y + j][x + i] = (VEL_WEAVE[3] if k == 0 and j % 2 == 0 else VEL_WEAVE[2] if k == 0 else VEL_WEAVE[1]) + [255]


def velocity_outer():
    """The cowl, the suit and the boots (velocity_suit_layer_1.png and its _overlay)."""
    check_layout("velocityOuter", VEL_OUTER)
    rng = random.Random(2207)
    base, over = canvas(AW, AH), canvas(AW, AH)

    # The cowl: the dyed weave, the mouth and chin left bare, slanted lenses in the overlay.
    head = faces(*V_HEAD)
    for kind, rect in head.items():
        dyed(base, rect, kind, rng, .1)
    x, y, w, h = head["front"]
    for j in range(5, 8):
        for i in range(1, 7):
            base[y + j][x + i] = list(T)
    for i, j, t in LENSES:
        over[y + j][x + i] = ramp(VEL_LENS, t) + [255]

    # The suit: dyed panels (lit chest and shoulder blades, a crease across the belly), the charcoal under-suit down
    # the sides and wrapping onto the front and back, and a charcoal collar.
    body = faces(*V_BODY)
    for kind, rect in body.items():
        dyed(base, rect, kind, rng, folds=(8,) if kind == "front" else (5,) if kind == "back" else ())
        if kind in ("right", "left"):
            weave(over, rect)
        elif kind in ("front", "back"):
            x, y, w, h = rect
            weave(over, (x, y, w, 1))
            weave(over, (x, y + 2, 1, 10))
            weave(over, (x + 7, y + 2, 1, 10))
    # Arms: dyed upper arms, charcoal at the elbow, down the inside and on the hands.
    arm = faces(*V_ARM)
    for kind, rect in arm.items():
        dyed(base, rect, kind, rng)
        if kind in ("left", "bottom"):
            weave(over, rect)
        elif kind != "top":
            weave(over, rows(rect, 5, 6))
            weave(over, rows(rect, 10, 11))
    # Boots: white ceramic from the cuff down, nothing above.
    leg = faces(*V_LEG)
    for kind, rect in leg.items():
        if kind == "bottom":
            weave(over, rect)
        elif kind != "top":
            ceramic(over, rows(rect, 7, 11), kind, rng)

    # Fins: ceramic, painted bright because the light darkens a model's sides; the leading edge charcoal.
    for kind, rect in faces(*VEL_OUTER["fin"]).items():
        if kind == "front":
            weave(over, rect)
        else:
            ceramic(over, rect, kind, rng, .9)
    each(over, VEL_OUTER["fin tip"], lambda kind, rect: ceramic(over, rect, kind, rng, 1.0))
    # The chest plate: the dye under it all, ceramic over it with the V cut through.
    each(base, VEL_OUTER["chest plate"], lambda kind, rect: dyed(base, rect, kind, rng))
    for kind, (x, y, w, h) in faces(*VEL_OUTER["chest plate"]).items():
        ceramic(over, (x, y, w, h), kind, rng, .1)
        if kind == "front":
            for j in range(h):
                for i in range(w):
                    if CHEVRONS[j][i] == "1":
                        over[y + j][x + i] = list(T)
    # The spine plate: ceramic, a grille of three heat vents across it (two read as a wall socket).
    each(over, VEL_OUTER["spine plate"], lambda kind, rect: ceramic(over, rect, kind, rng))
    x, y, w, h = faces(*VEL_OUTER["spine plate"])["back"]
    for j in (1, 3, 5):
        weave(over, (x + 1, y + j, 2, 1))
    # Shoulder caps and forearm guards: ceramic tiles, a seam across each cap.
    for kind, rect in faces(*VEL_OUTER["shoulder cap"]).items():
        ceramic(over, rect, kind, rng, .2)
        if kind == "top":
            shaded(over, rows(rect, 2, 2), kind, rng, VEL_CERAMIC, -1.4, noise=.03)
    each(over, VEL_OUTER["forearm guard"], lambda kind, rect: ceramic(over, rect, kind, rng))
    # The belt: ceramic, the suit's own colour showing at the buckle.
    each(base, VEL_OUTER["belt"], lambda kind, rect: dyed(base, rect, kind, rng, -.2))
    for kind, (x, y, w, h) in faces(*VEL_OUTER["belt"]).items():
        ceramic(over, (x, y, w, h), kind, rng)
        if kind == "front":
            for j in range(h):
                for i in (3, 4):
                    over[y + j][x + i] = list(T)
    # Boot cuffs and toe caps ceramic, soles charcoal.
    each(over, VEL_OUTER["boot cuff"], lambda kind, rect: ceramic(over, rect, kind, rng, .3))
    each(over, VEL_OUTER["toe cap"], lambda kind, rect: ceramic(over, rect, kind, rng, .1))
    each(over, VEL_OUTER["sole"], lambda kind, rect: shaded(over, rect, kind, rng, VEL_WEAVE, -1.3, lit=.6, dark=.4, noise=.04))
    png(tex / "models/armor/velocity_suit_layer_1.png", base)
    png(tex / "models/armor/velocity_suit_layer_1_overlay.png", over)


def velocity_inner():
    """The leggings (velocity_suit_layer_2.png and its _overlay): the dyed weave with a lit thigh and a crease at the
    knee, a charcoal stripe down the outside, a ceramic guard on each knee."""
    check_layout("velocityInner", VEL_INNER)
    rng = random.Random(2208)
    base, over = canvas(AW, AH), canvas(AW, AH)
    for kind, rect in faces(*V_BODY).items():
        if kind in ("top", "bottom"):
            dyed(base, rect, kind, rng)
        else:
            dyed(base, rows(rect, 7, 11), kind, rng)
            weave(over, rows(rect, 7, 7))
    leg = faces(*V_LEG)
    for kind, rect in leg.items():
        dyed(base, rect, kind, rng, folds=(7,) if kind not in ("top", "bottom") else ())
    x, y, w, h = leg["right"]
    weave(over, (x + 1, y, 2, h))
    each(over, VEL_INNER["knee guard"], lambda kind, rect: ceramic(over, rect, kind, rng, .2))
    png(tex / "models/armor/velocity_suit_layer_2.png", base)
    png(tex / "models/armor/velocity_suit_layer_2_overlay.png", over)


# ---------------------------------------------------------------- the ember body (64x64 player skin layout)

MUSCLE = (92, 20, 14)
BONE = (30, 8, 6)
CRACK = (255, 120, 30)

SKIN_HEAD = faces(0, 0, 8, 8, 8)
SKIN_BODY = faces(16, 16, 8, 12, 4)
SKIN_RARM = faces(40, 16, 4, 12, 4)
SKIN_LARM = faces(32, 48, 4, 12, 4)
SKIN_RLEG = faces(0, 16, 4, 12, 4)
SKIN_LLEG = faces(16, 48, 4, 12, 4)


def ember_body():
    rng = random.Random(42)
    body, glow = canvas(64, 64), canvas(64, 64)

    def flesh(x, y, w, h):
        k = 0.75 + 0.35 * rng.random()
        if (x * 3 + y * 5) % 7 == 0:
            k *= 0.7  # fibres
        return shade(MUSCLE, k)

    for f in (SKIN_HEAD, SKIN_BODY, SKIN_RARM, SKIN_LARM, SKIN_RLEG, SKIN_LLEG):
        for face in f.values():
            paint(body, face, flesh)
    bone = lambda: rgba(shade(BONE, 0.8 + 0.4 * rng.random()))
    # The skull: sockets, a nose, a row of teeth.
    skull = {(1, 2), (2, 2), (5, 2), (6, 2), (1, 3), (2, 3), (5, 3), (6, 3), (3, 4), (4, 4)} | {(x, 6) for x in range(1, 7)}
    paint(body, SKIN_HEAD["front"], lambda x, y, w, h: bone() if (x, y) in skull or (y == 7 and x % 2) else None)
    paint(body, SKIN_HEAD["top"], lambda x, y, w, h: bone() if x in (0, 7) or y in (0, 7) else None)
    # The ribcage: a breastbone and ribs, a pelvis below; the spine behind.
    paint(body, SKIN_BODY["front"], lambda x, y, w, h: bone() if x in (3, 4) and y <= 7
          or y in (1, 3, 5) and 1 <= x <= 6 or y >= 9 and (x <= 2 or x >= 5) else None)
    paint(body, SKIN_BODY["back"], lambda x, y, w, h: bone() if x in (3, 4) or y in (2, 4) and 1 <= x <= 6 else None)
    # A bone down every limb, with a knot at the elbow or knee.
    for f in (SKIN_RARM, SKIN_LARM, SKIN_RLEG, SKIN_LLEG):
        for name in ("front", "back", "right", "left"):
            paint(body, f[name], lambda x, y, w, h: bone() if x in (1, 2) and y != 0 or y in (5, 6) and 0 <= x <= 3 else None)
    png(tex / "entity/burn/ember_body.png", body)

    # Glowing cracks, wandering over every face.
    for f in (SKIN_HEAD, SKIN_BODY, SKIN_RARM, SKIN_LARM, SKIN_RLEG, SKIN_LLEG):
        for face in f.values():
            x0, y0, w, h = face
            for _ in range(max(1, w * h // 18)):
                x, y = rng.randrange(w), rng.randrange(h)
                for _ in range(rng.randint(2, 5)):
                    glow[y0 + y][x0 + x] = rgba(mix(CRACK, (255, 220, 140), rng.random() * 0.5))
                    x = max(0, min(w - 1, x + rng.choice((-1, 0, 1))))
                    y = max(0, min(h - 1, y + rng.choice((-1, 1))))
    # Ember light in the skull's eyes.
    for (x, y) in ((1, 2), (2, 3), (5, 2), (6, 3)):
        glow[SKIN_HEAD["front"][1] + y][SKIN_HEAD["front"][0] + x] = rgba(CRACK)
    png(tex / "entity/burn/ember_body_glow.png", glow)


if __name__ == "__main__":
    lead_ores()
    leaded_glass()
    fabricator()
    materials()
    suit_icons()
    radiation_outer()
    radiation_inner()
    velocity_outer()
    velocity_inner()
    ember_body()
    print("suit textures written")
