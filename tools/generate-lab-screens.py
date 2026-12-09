"""Generate the Centrifuge's and the Synthesis Station's screens (standard library only).

Run: py -3 tools/generate-lab-screens.py

Both machines run on RF and a Corona Cell (helix/MachinePower, December 2026): the slot that once took redstone or
glowstone takes the cell, and an RF gauge runs down the face's left edge.

Each machine has one 256 x 256 sheet: its screen (176 x 166, top left) and, in the room beside and below it, the moving
parts the screen lays over it. Nothing comes from vanilla's furnace or brewing stand (a tester saw the brewing stand's
blaze-powder outline round the slot that takes glowstone, December 2026): a steel frame, a dark instrument face, and
an outline in each empty slot of what goes there.

Where each part sits on the screen and in the sheet is written in client/screen/LabScreens.java too; the numbers below
are the same ones, named alike. Change them in both.
"""
import math
import pathlib
import struct
import zlib

root = pathlib.Path(__file__).resolve().parents[1]
out = root / "src/main/resources/assets/heroesevolved/textures/gui/container"

SIZE = 256
CLEAR = (0, 0, 0, 0)

# The frame round both machines.
OUTLINE = (24, 28, 34, 255)
PANEL, PANEL_LIGHT, PANEL_DARK = (196, 201, 207, 255), (242, 245, 248, 255), (112, 120, 130, 255)
RIVET, RIVET_DARK = (150, 158, 168, 255), (84, 92, 102, 255)
# The instrument face the machine's parts sit on.
FACE, FACE_GRID, FACE_SHADE, FACE_LIGHT = (50, 58, 68, 255), (57, 66, 77, 255), (26, 30, 36, 255), (226, 231, 236, 255)
# Slots: dark on the face, the usual light ones for the player's inventory.
SLOT, SLOT_SHADE, SLOT_LIGHT = (34, 40, 48, 255), (16, 19, 24, 255), (92, 102, 114, 255)
INV_SLOT, INV_SHADE, INV_LIGHT = (139, 145, 152, 255), (55, 59, 66, 255), (255, 255, 255, 255)
# Glass and steel parts.
STEEL, STEEL_LIGHT, STEEL_DARK = (150, 158, 168, 255), (196, 204, 212, 255), (90, 98, 108, 255)
GLASS_EDGE, WELL = (104, 118, 132, 255), (20, 24, 29, 255)
BLOOD, BLOOD_DARK, BLOOD_LIT = (176, 22, 34, 255), (108, 10, 20, 255), (255, 72, 60, 255)
CATALYST, CATALYST_LIGHT = (72, 196, 184, 255), (184, 255, 240, 255)
AMBER, AMBER_LIGHT, AMBER_DARK = (236, 168, 48, 255), (255, 232, 150, 255), (168, 96, 20, 255)
GLOW, GLOW_LIGHT = (232, 200, 70, 255), (255, 246, 180, 255)
# Empty-slot outlines, faint and tinted by what goes there.
GHOST_RED, GHOST_GOLD, GHOST_GLASS, GHOST_CRYSTAL = (98, 58, 64, 255), (98, 90, 56, 255), (66, 92, 104, 255), (70, 98, 96, 255)

# The face, the same on both screens.
FACE_X0, FACE_Y0, FACE_X1, FACE_Y1 = 7, 16, 169, 70
# The Centrifuge (slot positions are the menu's: CentrifugeMenu).
C_SAMPLE, C_CELL, C_OUTPUT = (26, 20), (26, 48), (134, 34)
C_ROTOR = (88, 42)                      # the rotor's centre
C_ROTOR_FRAME, C_ROTOR_FRAMES = 41, 8   # each frame is 41 x 41, a quarter turn in eight
C_LAMP, C_LAMP_SHEET = (45, 51), (176, 0)          # 11 x 11
C_WIRE, C_WIRE_SHEET, C_WIRE_SIZE = (44, 56), (176, 12), (30, 2)
C_PIPE, C_PIPE_SHEET, C_PIPE_SIZE = (110, 41), (176, 16), (18, 3)
# The Synthesis Station (SynthesisStationMenu).
S_CELL, S_INGREDIENT, S_VIALS = (20, 22), (80, 19), ((56, 50), (80, 50), (104, 50))
S_GAUGE, S_GAUGE_SHEET, S_GAUGE_SIZE = (19, 45), (176, 0), (18, 5)
S_COLUMN, S_COLUMN_SHEET, S_COLUMN_SIZE = (138, 20), (176, 8), (10, 46)
S_BUBBLE_SHEET = (188, 8)               # a 3 x 3 bubble, then a 2 x 2 one at (192, 8)
S_LIT, S_LIT_SHEET, S_LIT_SIZE = (62, 36), (176, 56), (76, 13)
# Both machines: the RF gauge down the face's left edge, filling from the bottom, and its fill in the sheet.
RF, RF_SHEET, RF_SIZE = (10, 19), (240, 80), (5, 48)
RF_LOW, RF_HIGH, RF_LIT = (150, 28, 22, 255), (255, 112, 52, 255), (255, 196, 150, 255)
GHOST_CORONA = (104, 92, 56, 255)


def canvas():
    return [[CLEAR] * SIZE for _ in range(SIZE)]


def put(img, x, y, c):
    if 0 <= x < SIZE and 0 <= y < SIZE:
        img[y][x] = c


def blend(img, x, y, c, a):
    """Lay colour c over the pixel at coverage a (0..1)."""
    if a <= 0 or not (0 <= x < SIZE and 0 <= y < SIZE):
        return
    r, g, b, under = img[y][x]
    if under == 0:
        img[y][x] = (c[0], c[1], c[2], round(255 * a))
        return
    img[y][x] = (round(r + (c[0] - r) * a), round(g + (c[1] - g) * a), round(b + (c[2] - b) * a), max(under, round(255 * a)))


def rect(img, x0, y0, x1, y1, c):
    for y in range(y0, y1):
        for x in range(x0, x1):
            put(img, x, y, c)


def bevel(img, x0, y0, x1, y1, fill, light, dark):
    rect(img, x0, y0, x1, y1, fill)
    rect(img, x0, y0, x1 - 1, y0 + 1, light)
    rect(img, x0, y0, x0 + 1, y1 - 1, light)
    rect(img, x0 + 1, y1 - 1, x1, y1, dark)
    rect(img, x1 - 1, y0 + 1, x1, y1, dark)


def frame(img):
    """The panel: rounded black outline, steel fill with a bevel, rivets at the corners."""
    w, h = 176, 166
    rect(img, 0, 0, w, h, PANEL)
    rect(img, 3, 1, w - 3, 2, OUTLINE)
    rect(img, 3, h - 2, w - 3, h - 1, OUTLINE)
    rect(img, 1, 3, 2, h - 3, OUTLINE)
    rect(img, w - 2, 3, w - 1, h - 3, OUTLINE)
    for (x, y) in ((2, 2), (w - 3, 2), (2, h - 3), (w - 3, h - 3)):
        put(img, x, y, OUTLINE)
    for y in range(0, h):
        for x in range(0, w):
            if x < 1 or y < 1 or x > w - 2 or y > h - 2 or (x < 2 and y < 3) or (y < 2 and x < 3) \
                    or (x > w - 3 and y < 3) or (y < 2 and x > w - 4) or (x < 2 and y > h - 4) or (y > h - 3 and x < 3) \
                    or (x > w - 3 and y > h - 4) or (y > h - 3 and x > w - 4):
                put(img, x, y, CLEAR)
    rect(img, 2, 3, 3, h - 3, PANEL_LIGHT)
    rect(img, 3, 2, w - 3, 3, PANEL_LIGHT)
    rect(img, w - 3, 3, w - 2, h - 3, PANEL_DARK)
    rect(img, 3, h - 3, w - 3, h - 2, PANEL_DARK)
    for (x, y) in ((5, 5), (w - 7, 5), (5, h - 7), (w - 7, h - 7)):
        rect(img, x, y, x + 2, y + 2, RIVET)
        put(img, x + 1, y + 1, RIVET_DARK)


def face(img, accent):
    """The dark instrument face: sunk into the panel, a faint grid, a line of the machine's colour along its top."""
    x0, y0, x1, y1 = FACE_X0, FACE_Y0, FACE_X1, FACE_Y1
    rect(img, x0, y0, x1, y1, FACE)
    for y in range(y0 + 1, y1 - 1):
        for x in range(x0 + 1, x1 - 1):
            if (x - x0) % 8 == 0 or (y - y0) % 8 == 0:
                put(img, x, y, FACE_GRID)
    rect(img, x0, y0, x1, y0 + 1, FACE_SHADE)
    rect(img, x0, y0, x0 + 1, y1, FACE_SHADE)
    rect(img, x0 + 1, y1 - 1, x1, y1, FACE_LIGHT)
    rect(img, x1 - 1, y0 + 1, x1, y1, FACE_LIGHT)
    rect(img, x0 + 1, y0 + 1, x1 - 1, y0 + 2, accent)


def slot(img, pos, ghost=None, tint=None):
    """A dark slot on the face; its item sits at pos (the menu's slot position)."""
    x, y = pos
    rect(img, x - 1, y - 1, x + 17, y + 17, SLOT)
    rect(img, x - 1, y - 1, x + 16, y, SLOT_SHADE)
    rect(img, x - 1, y - 1, x, y + 16, SLOT_SHADE)
    rect(img, x, y + 16, x + 17, y + 17, SLOT_LIGHT)
    rect(img, x + 16, y, x + 17, y + 17, SLOT_LIGHT)
    if ghost:
        for row, line in enumerate(ghost):
            for col, ch in enumerate(line):
                if ch == "#":
                    put(img, x + col, y + row, tint)


def big_slot(img, pos):
    """The output's wide frame, round a slot at pos."""
    x, y = pos
    rect(img, x - 5, y - 5, x + 21, y + 21, STEEL_DARK)
    rect(img, x - 5, y - 5, x + 20, y - 4, STEEL_LIGHT)
    rect(img, x - 5, y - 5, x - 4, y + 20, STEEL_LIGHT)
    rect(img, x - 4, y - 4, x + 20, y + 20, STEEL)
    slot(img, pos)


def inventory(img):
    for row in range(3):
        for col in range(9):
            inv_slot(img, 8 + col * 18, 84 + row * 18)
    for col in range(9):
        inv_slot(img, 8 + col * 18, 142)


def inv_slot(img, x, y):
    rect(img, x - 1, y - 1, x + 17, y + 17, INV_SLOT)
    rect(img, x - 1, y - 1, x + 16, y, INV_SHADE)
    rect(img, x - 1, y - 1, x, y + 16, INV_SHADE)
    rect(img, x, y + 16, x + 17, y + 17, INV_LIGHT)
    rect(img, x + 16, y, x + 17, y + 17, INV_LIGHT)


def tube(img, x0, y0, x1, y1):
    """A glass tube: an edge and a dark bore."""
    rect(img, x0, y0, x1, y1, GLASS_EDGE)
    rect(img, x0 + 1, y0 + 1, x1 - 1, y1 - 1, WELL)


def disc(img, cx, cy, r, c, inner=0.0):
    """A filled ring (or disc) with soft edges, by 4 x 4 samples a pixel."""
    for y in range(int(cy - r - 2), int(cy + r + 3)):
        for x in range(int(cx - r - 2), int(cx + r + 3)):
            hits = 0
            for sy in range(4):
                for sx in range(4):
                    d = math.hypot(x + (sx + .5) / 4 - cx, y + (sy + .5) / 4 - cy)
                    hits += inner <= d <= r
            blend(img, x, y, c, hits / 16)


# The outlines in empty slots, our own drawings.
CELL = [
    "................",
    ".....######.....",
    "....#......#....",
    "....########....",
    "....#......#....",
    "....#..##..#....",
    "....#.#..#.#....",
    "....#.#..#.#....",
    "....#.#..#.#....",
    "....#..##..#....",
    "....#......#....",
    "....########....",
    "....#......#....",
    ".....######.....",
    "................",
    "................",
]
SAMPLE = [
    "................",
    ".....######.....",
    "......#..#......",
    "......#..#......",
    "......#..#......",
    "......#..#......",
    "......#..#......",
    "......####......",
    "......####......",
    "......####......",
    "......####......",
    "......####......",
    "......####......",
    ".......##.......",
    "................",
    "................",
]
VIAL = [
    "................",
    "......####......",
    "......#..#......",
    ".......##.......",
    ".......##.......",
    "......#..#......",
    ".....#....#.....",
    "....#......#....",
    "....#......#....",
    "....########....",
    "....########....",
    "....########....",
    "....########....",
    ".....######.....",
    "......####......",
    "................",
]
REAGENT = [
    "................",
    ".......#........",
    "......#.#.......",
    ".....#...#......",
    ".....#...#......",
    "....#..#..#.....",
    "....#..#..#.....",
    "...#...#...#....",
    "...#...#...#....",
    "....#..#..#.....",
    "....#..#..#.....",
    ".....#.#.#......",
    "......#.#.......",
    ".......#........",
    "................",
    "................",
]


def rotor_frame(img, ox, oy, angle):
    """The centrifuge's rotor turned by angle: a hub, four arms and four sample buckets with blood in their ends."""
    size, c = C_ROTOR_FRAME, (C_ROTOR_FRAME - 1) / 2
    cos, sin = math.cos(angle), math.sin(angle)
    for y in range(size):
        for x in range(size):
            cover = {}
            for sy in range(4):
                for sx in range(4):
                    px, py = x + (sx + .5) / 4 - c - .5, y + (sy + .5) / 4 - c - .5
                    u, v = px * cos + py * sin, -px * sin + py * cos
                    hit = None
                    for (a, b) in ((u, v), (-u, -v), (v, -u), (-v, u)):
                        if 10.5 <= a <= 17 and abs(b) <= 3:
                            hit = BLOOD if a >= 13.5 and abs(b) <= 2 else STEEL_LIGHT if abs(b) > 2 else GLASS_EDGE
                            break
                        if 0 <= a <= 11 and abs(b) <= 1.3:
                            hit = STEEL
                    if math.hypot(u, v) <= 4.5:
                        hit = STEEL_LIGHT if math.hypot(u, v) > 2 else STEEL_DARK
                    if hit:
                        cover[hit] = cover.get(hit, 0) + 1
            if cover:
                colour = max(cover, key=cover.get)
                blend(img, ox + x, oy + y, colour, sum(cover.values()) / 16)


def rf_gauge(img):
    """The RF gauge, empty on the face, and its fill (red at the foot to orange at the top) in the sheet."""
    x, y = RF
    w, h = RF_SIZE
    tube(img, x - 1, y - 1, x + w + 1, y + h + 1)
    for k in range(1, 4):
        put(img, x + w, y + k * h // 4, STEEL_LIGHT)
    sx, sy = RF_SHEET
    for py in range(h):
        t = 1 - py / (h - 1)
        base = tuple(round(RF_LOW[i] + (RF_HIGH[i] - RF_LOW[i]) * (1 - t)) for i in range(3)) + (255,)
        for px in range(w):
            put(img, sx + px, sy + py, RF_LIT if px == 1 else base)


def centrifuge():
    img = canvas()
    frame(img)
    face(img, BLOOD)
    inventory(img)
    rf_gauge(img)
    # The rotor's housing: a steel ring round a dark well (the rotor is laid over it).
    cx, cy = C_ROTOR
    disc(img, cx + .5, cy + .5, 20.5, STEEL_DARK)
    disc(img, cx + .5, cy + .5, 19.5, STEEL, inner=17.5)
    disc(img, cx + .5, cy + .5, 17.5, WELL)
    # The sample line in, the cell's wire in, the pipe out.
    tube(img, 43, 26, 72, 31)
    rect(img, 44, 27, 71, 30, BLOOD_DARK)
    rect(img, C_WIRE[0], C_WIRE[1], C_WIRE[0] + C_WIRE_SIZE[0], C_WIRE[1] + C_WIRE_SIZE[1], BLOOD_DARK)
    tube(img, 108, 40, 129, 45)
    slot(img, C_SAMPLE, SAMPLE, GHOST_RED)
    slot(img, C_CELL, CELL, GHOST_CORONA)
    big_slot(img, C_OUTPUT)
    # The charge lamp, dark: a socket and a dim red glass.
    lx, ly = C_LAMP
    disc(img, lx + 5.5, ly + 5.5, 5, STEEL_DARK)
    disc(img, lx + 5.5, ly + 5.5, 3.5, (70, 20, 24, 255))
    # The moving parts.
    lamp = (C_LAMP_SHEET[0], C_LAMP_SHEET[1])
    disc(img, lamp[0] + 5.5, lamp[1] + 5.5, 3.5, BLOOD_LIT)
    disc(img, lamp[0] + 5.5, lamp[1] + 5.5, 1.6, (255, 200, 180, 255))
    rect(img, C_WIRE_SHEET[0], C_WIRE_SHEET[1], C_WIRE_SHEET[0] + C_WIRE_SIZE[0], C_WIRE_SHEET[1] + C_WIRE_SIZE[1], BLOOD_LIT)
    px, py = C_PIPE_SHEET
    rect(img, px, py, px + C_PIPE_SIZE[0], py + C_PIPE_SIZE[1], CATALYST)
    rect(img, px, py, px + C_PIPE_SIZE[0], py + 1, CATALYST_LIGHT)
    for i in range(C_ROTOR_FRAMES):
        ox, oy = (i % 6) * C_ROTOR_FRAME, 166 + (i // 6) * C_ROTOR_FRAME
        rotor_frame(img, ox, oy, i * (math.pi / 2) / C_ROTOR_FRAMES)
    return img


def synthesis_station():
    img = canvas()
    frame(img)
    face(img, AMBER)
    inventory(img)
    rf_gauge(img)
    # Pipes: a funnel under the reagent, a manifold out to the three vials and on to the reaction column.
    ix, iy = S_INGREDIENT
    for row in range(5):
        rect(img, ix + 2 + row, iy + 17 + row, ix + 14 - row, iy + 18 + row, GLASS_EDGE)
        rect(img, ix + 3 + row, iy + 17 + row, ix + 13 - row, iy + 18 + row, WELL)
    tube(img, 61, 41, 137, 46)
    for vx, vy in S_VIALS:
        tube(img, vx + 6, 45, vx + 11, vy)
        rect(img, vx + 7, 45, vx + 10, 46, WELL)
    rect(img, ix + 7, 41, ix + 10, 42, WELL)
    # The reaction column: a steel cage round a tall glass.
    cx, cy = S_COLUMN
    w, h = S_COLUMN_SIZE
    bevel(img, cx - 3, cy - 3, cx + w + 3, cy + h + 3, STEEL, STEEL_LIGHT, STEEL_DARK)
    tube(img, cx - 1, cy - 1, cx + w + 1, cy + h + 1)
    for k in range(1, 6):
        put(img, cx + w, cy + h - k * h // 6, STEEL_LIGHT)
        put(img, cx + w - 1, cy + h - k * h // 6, STEEL_LIGHT)
    # The cell's gauge, empty.
    gx, gy = S_GAUGE
    gw, gh = S_GAUGE_SIZE
    tube(img, gx - 1, gy - 1, gx + gw + 1, gy + gh + 1)
    slot(img, S_CELL, CELL, GHOST_CORONA)
    slot(img, S_INGREDIENT, REAGENT, GHOST_CRYSTAL)
    for vial in S_VIALS:
        slot(img, vial, VIAL, GHOST_GLASS)
    # The moving parts: the gauge's glow, the column's liquid, two bubbles and the pipes lit with what flows in them.
    sx, sy = S_GAUGE_SHEET
    rect(img, sx, sy, sx + gw, sy + gh, GLOW)
    rect(img, sx, sy, sx + gw, sy + 1, GLOW_LIGHT)
    sx, sy = S_COLUMN_SHEET
    for y in range(h):
        for x in range(w):
            t = y / (h - 1)
            base = tuple(round(AMBER_LIGHT[i] + (AMBER_DARK[i] - AMBER_LIGHT[i]) * t) for i in range(3)) + (255,)
            put(img, sx + x, sy + y, AMBER_LIGHT if x in (1, 2) else base)
    bx, by = S_BUBBLE_SHEET
    for (x, y) in ((1, 0), (0, 1), (2, 1), (1, 2)):
        put(img, bx + x, by + y, AMBER_LIGHT)
    rect(img, bx + 4, by, bx + 6, by + 2, AMBER_LIGHT)
    lx, ly = S_LIT_SHEET
    ox, oy = S_LIT
    # The same bores as above, filled, shifted into the sheet.
    for row in range(5):
        rect(img, lx + ix + 3 + row - ox, ly + iy + 17 + row - oy, lx + ix + 13 - row - ox, ly + iy + 18 + row - oy, AMBER)
    rect(img, lx + ix + 7 - ox, ly + 41 - oy, lx + ix + 10 - ox, ly + 42 - oy, AMBER)
    rect(img, lx + 62 - ox, ly + 42 - oy, lx + 136 - ox, ly + 45 - oy, AMBER)
    rect(img, lx + 62 - ox, ly + 42 - oy, lx + 136 - ox, ly + 43 - oy, AMBER_LIGHT)
    for vx, vy in S_VIALS:
        rect(img, lx + vx + 7 - ox, ly + 45 - oy, lx + vx + 10 - ox, ly + vy - oy, AMBER)
    return img


def png(path, img):
    raw = b"".join(b"\x00" + bytes(ch for px in row for ch in px) for row in img)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", SIZE, SIZE, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


png(out / "centrifuge.png", centrifuge())
png(out / "synthesis_station.png", synthesis_station())
print("wrote", out / "centrifuge.png", "and", out / "synthesis_station.png")
