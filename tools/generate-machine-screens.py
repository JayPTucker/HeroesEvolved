"""Draws the machines' screens (December 2026): the Suit Fabricator, the Centrifuge and the Synthesis Station, and the three that
stand and guard or listen, the Ability Dampener, the Fallfinder and the Sky Shield.

    python3 tools/generate-machine-screens.py [--sheet out.png]

Every machine's screen is the same console, so a player who has learned one has learned them all: a header with its name, the
machine's own work in a window under it, a strip that says what it is doing or what it still needs, the player's inventory, and
beside that the power bay, with the RF gauge, the Corona gauge and the slot for the Corona Cell. Only the casing and the window
are a machine's own, and they are painted in the colours its block is made of (tools/generate-machines.py's ramps): hazard
stripes and a green cutting mat, pale steel with a red band, copper and glass, the Company's slate, white enamel, gold.

Each writes textures/gui/container/<machine>.png, 512 x 512: the screen at the top left, and the parts the game lays over it
(gauges, lamps, the turning rotor, the press) from x 256. Where each part goes is in client/screen/MachineScreen and the
machine's own screen class, named as here. Change both together.
"""
import math
import random
import sys
from pathlib import Path

from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/heroesevolved/textures/gui/container"
SIZE = 512

# The blocks' own ramps, dark to light.
STEEL = [(38, 42, 52), (74, 82, 96), (120, 130, 146), (160, 170, 184), (212, 220, 230)]
SLATE = [(20, 24, 32), (34, 41, 52), (50, 59, 72), (74, 86, 102), (118, 132, 150)]
COPPER = [(74, 34, 26), (122, 60, 42), (172, 92, 60), (206, 122, 82), (246, 180, 136)]
GOLD = [(72, 44, 14), (140, 92, 26), (202, 146, 44), (240, 196, 84), (255, 240, 176)]
TEAL = [(12, 44, 54), (28, 92, 100), (52, 158, 158), (104, 226, 210), (206, 255, 244)]
RED = [(64, 12, 20), (124, 22, 34), (190, 36, 48), (234, 82, 82), (255, 190, 176)]
MAT = [(12, 36, 33), (17, 50, 44), (24, 66, 57), (44, 100, 84), (92, 160, 134)]
HUM = [(30, 44, 54), (74, 104, 116), (130, 172, 178), (191, 227, 220), (244, 252, 250)]
FACE = (45, 53, 66)                      # a slot's bed: light enough that a dark thing in it still shows
GLASS = [(16, 24, 32), (26, 38, 48), (58, 78, 92), (112, 146, 160), (196, 226, 232)]
INK = (10, 12, 17)

# ---------------------------------------------------------------- the console every machine shares (MachineScreen)
WIDTH = 248
WINDOW_X, WINDOW_Y, WINDOW_W = 7, 17, 234
INVENTORY_X = 9                          # the first slot's item; the rest follow every 18
BAY_X, BAY_W, BAY_H = 178, 63, 76        # the power bay, its top level with the inventory's
RF_X, CORONA_X, GAUGE_Y, GAUGE_W, GAUGE_H = 185, 200, 14, 9, 56     # y from the bay's top
CELL_X, CELL_Y = 217, 30                 # the cell slot's item
STRIP_H = 14
# In the sheet.
RF_LIT, CORONA_LIT = (256, 0), (268, 0)
LAMP = (280, 0)                          # three lamps, 7 x 7: idle, waiting, working


def layout(window):
    """(strip's top, inventory's top, whole height) for a window this tall."""
    strip = WINDOW_Y + window + 3
    inventory = strip + STRIP_H + 5
    return strip, inventory, inventory + 76 + 6


class Sheet:
    def __init__(self, seed):
        self.img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
        self.rng = random.Random(seed)

    def put(self, x, y, c, a=1.0):
        if not (0 <= x < SIZE and 0 <= y < SIZE) or a <= 0:
            return
        c = tuple(c[:3])
        old = self.img.getpixel((x, y))
        if a >= 1:
            self.img.putpixel((x, y), (*c, 255))
        elif old[3] == 0:
            self.img.putpixel((x, y), (*c, round(255 * a)))
        else:
            self.img.putpixel((x, y), (*(round(o + (n - o) * a) for o, n in zip(old, c)), max(old[3], round(255 * a))))

    def fill(self, x0, y0, x1, y1, c, a=1.0):
        for y in range(y0, y1):
            for x in range(x0, x1):
                self.put(x, y, c, a)

    def metal(self, x0, y0, x1, y1, ramp, base=2, rough=.10):
        """Brushed sheet metal: short streaks along it, a lit edge above and left, a shadowed one below and right."""
        for y in range(y0, y1):
            streak, tone = 0, 0.0
            for x in range(x0, x1):
                if streak <= 0:
                    streak, tone = self.rng.randint(4, 26), self.rng.uniform(-rough, rough)
                streak -= 1
                fall = .10 - .22 * (y - y0) / max(1, y1 - y0)      # a little lighter at the top
                self.put(x, y, tuple(max(0, min(255, round(v * (1 + tone * .5 + fall)))) for v in ramp[base]))
        self.edge(x0, y0, x1, y1, ramp[min(4, base + 2)], ramp[max(0, base - 1)])

    def edge(self, x0, y0, x1, y1, light, dark, a=1.0):
        self.fill(x0, y0, x1 - 1, y0 + 1, light, a)
        self.fill(x0, y0 + 1, x0 + 1, y1 - 1, light, a)
        self.fill(x0 + 1, y1 - 1, x1, y1, dark, a)
        self.fill(x1 - 1, y0 + 1, x1, y1 - 1, dark, a)

    def sunk(self, x0, y0, x1, y1, c, ramp):
        """Let into the metal: a shadow under its upper edge, a lit lip round its foot."""
        self.fill(x0, y0, x1, y1, c)
        self.fill(x0 - 1, y0 - 1, x1 + 1, y0, ramp[0])
        self.fill(x0 - 1, y0 - 1, x0, y1 + 1, ramp[0])
        self.fill(x0, y1, x1 + 1, y1 + 1, ramp[4], .8)
        self.fill(x1, y0, x1 + 1, y1 + 1, ramp[3], .8)

    def rivet(self, x, y, ramp):
        self.fill(x, y, x + 3, y + 3, ramp[1])
        self.fill(x, y, x + 2, y + 2, ramp[3])
        self.put(x, y, ramp[4])
        self.put(x + 2, y + 2, ramp[0])

    def slot(self, x, y, face=FACE, lip=SLATE[3], ghost=None, tint=None):
        """A slot whose item sits at x, y."""
        self.fill(x - 1, y - 1, x + 17, y + 17, face)
        self.fill(x - 1, y - 1, x + 17, y, INK)
        self.fill(x - 1, y - 1, x, y + 17, INK)
        self.fill(x, y + 16, x + 17, y + 17, lip)
        self.fill(x + 16, y, x + 17, y + 17, lip)
        self.fill(x, y, x + 16, y + 1, INK, .35)
        if ghost:
            for r, line in enumerate(ghost):
                for col, ch in enumerate(line):
                    if ch == "#":
                        self.put(x + col, y + r, tint, .75)

    def tray(self, x, y, ramp, pad=5):
        """The heavier frame round what comes out."""
        self.metal(x - pad, y - pad, x + 16 + pad, y + 16 + pad, ramp, 2, .06)
        self.fill(x - 2, y - 2, x + 18, y + 18, ramp[0])
        self.slot(x, y)

    def smooth(self, draw, x0, y0, w, h, scale=8):
        """Lays down something drawn at eight times the size, so a circle is round."""
        big = Image.new("RGBA", (w * scale, h * scale), (0, 0, 0, 0))
        draw(ImageDraw.Draw(big), scale)
        small = big.resize((w, h), Image.BOX)
        self.img.alpha_composite(small, (x0, y0))


CELL = ["................", ".....######.....", "....#......#....", "....########....", "....#......#....", "....#..##..#....",
        "....#.#..#.#....", "....#.#..#.#....", "....#.#..#.#....", "....#..##..#....", "....#......#....", "....########....",
        "....#......#....", ".....######.....", "................", "................"]
VIAL = ["................", "......####......", "......#..#......", "......#..#......", ".......##.......", "......#..#......",
        ".....#....#.....", "....#......#....", "....#......#....", "....########....", "....########....", "....########....",
        ".....######.....", "......####......", "................", "................"]
LUMP = ["................", "................", ".......###......", "......#...#.....", ".....#.....#....", "....#...#...#...",
        "...#...#.....#..", "...#..#......#..", "...#.........#..", "...#......#..#..", "....#....#..#...", ".....#......#...",
        "......######....", "................", "................", "................"]
BOOK = ["................", "................", "...##########...", "..#.........#...", "..#.........#...", "..#..#####..#...",
        "..#.........#...", "..#..#####..#...", "..#.........#...", "..#.........#...", "..###########...", "..#.........#...",
        "...##########...", "................", "................", "................"]
REAGENT = ["................", ".......#........", "......#.#.......", ".....#...#......", ".....#...#......", "....#..#..#.....",
           "....#..#..#.....", "...#...#...#....", "...#...#...#....", "....#..#..#.....", ".....#.#.#......", "......###.......",
           "................", "................", "................", "................"]
BOLT = ["...##", "..##.", ".##..", "#####", "..##.", ".##..", "##..."]
SUN = ["#..#..#", ".#...#.", "..###..", "#.###.#", "..###..", ".#...#.", "#..#..#"]


def glyph(s, x, y, rows, c, a=1.0):
    for r, line in enumerate(rows):
        for col, ch in enumerate(line):
            if ch == "#":
                s.put(x + col, y + r, c, a)


def gauge(s, x, y, ramp, lit):
    """A tall gauge of lit bars, two pixels each with a dark line between. Unlit on the screen; `lit` goes in the sheet."""
    for k in range(GAUGE_H):
        bar = k % 3 != 2
        t = 1 - k / GAUGE_H                                         # 1 at the top
        for i in range(GAUGE_W):
            if not bar:
                c = INK
            elif lit:
                lo, hi = ramp[2], ramp[3]
                c = tuple(round(a + (b - a) * t) for a, b in zip(lo, hi))
                if i == 1 or i == 2:
                    c = ramp[4]
                elif i == GAUGE_W - 1:
                    c = ramp[1]
            else:
                c = tuple(round(v * .55) for v in ramp[0]) if i else INK
            s.put(x + i, y + k, c)


def console(s, window, casing, header, base=2):
    """Everything but the window: the casing, header, strip, inventory and power bay."""
    strip, inv, height = layout(window)
    s.metal(0, 0, WIDTH, height, casing, base)
    # Rounded corners and a dark outline.
    for (cx, cy, dx, dy) in ((0, 0, 1, 1), (WIDTH - 1, 0, -1, 1), (0, height - 1, 1, -1), (WIDTH - 1, height - 1, -1, -1)):
        for i, j in ((0, 0), (1, 0), (0, 1)):
            s.img.putpixel((cx + i * dx, cy + j * dy), (0, 0, 0, 0))
        s.put(cx + dx, cy + dy, INK)
        s.put(cx + 2 * dx, cy + dy, casing[3 if dy > 0 else 1])
    s.fill(2, 0, WIDTH - 2, 1, INK)
    s.fill(2, height - 1, WIDTH - 2, height, INK)
    s.fill(0, 2, 1, height - 2, INK)
    s.fill(WIDTH - 1, 2, WIDTH, height - 2, INK)
    s.fill(2, 1, WIDTH - 2, 2, casing[4])
    s.fill(1, 2, 2, height - 2, casing[4], .7)
    s.fill(WIDTH - 2, 2, WIDTH - 1, height - 2, casing[1])
    s.fill(2, height - 2, WIDTH - 2, height - 1, casing[1])
    header(s)
    # The strip: a small dark display with a lamp's socket at its left end.
    s.sunk(8, strip + 1, WIDTH - 8, strip + STRIP_H - 1, SLATE[0], casing)
    for x in range(8, WIDTH - 8, 2):
        s.fill(x, strip + 1, x + 1, strip + STRIP_H - 1, INK, .35)
    s.fill(11, strip + 4, 18, strip + 11, INK)
    # The inventory, sunk as one tray.
    s.sunk(INVENTORY_X - 2, inv - 1, INVENTORY_X + 164, inv + 77, SLATE[0], casing)
    for row in range(4):
        for col in range(9):
            s.slot(INVENTORY_X + col * 18, inv + 1 + row * 18 + (3 if row == 3 else 0))
    # The power bay.
    s.sunk(BAY_X, inv - 1, BAY_X + BAY_W, inv + 77, SLATE[0], casing)
    for y in range(inv - 1, inv + 77, 4):
        s.fill(BAY_X, y, BAY_X + BAY_W, y + 1, SLATE[1], .5)
    glyph(s, RF_X + 2, inv + 3, BOLT, RED[3])
    glyph(s, CORONA_X + 1, inv + 3, SUN, GOLD[3])
    for x, ramp in ((RF_X, RED), (CORONA_X, GOLD)):
        s.fill(x - 2, inv + GAUGE_Y - 2, x + GAUGE_W + 2, inv + GAUGE_Y + GAUGE_H + 2, SLATE[3])
        s.edge(x - 2, inv + GAUGE_Y - 2, x + GAUGE_W + 2, inv + GAUGE_Y + GAUGE_H + 2, SLATE[4], SLATE[1])
        s.fill(x - 1, inv + GAUGE_Y - 1, x + GAUGE_W + 1, inv + GAUGE_Y + GAUGE_H + 1, INK)
        gauge(s, x, inv + GAUGE_Y, ramp, False)
    # The cell's cradle, wired to its gauge.
    cy = inv + CELL_Y
    s.fill(CORONA_X + GAUGE_W + 2, cy + 6, CELL_X - 3, cy + 8, GOLD[1])
    s.fill(CORONA_X + GAUGE_W + 2, cy + 6, CELL_X - 3, cy + 7, GOLD[2])
    s.metal(CELL_X - 4, cy - 8, CELL_X + 20, cy + 24, STEEL, 1, .05)
    s.fill(CELL_X + 1, cy - 6, CELL_X + 15, cy - 3, GOLD[1])
    s.fill(CELL_X + 1, cy - 6, CELL_X + 15, cy - 5, GOLD[3])
    s.fill(CELL_X + 1, cy + 19, CELL_X + 15, cy + 22, GOLD[1])
    s.fill(CELL_X + 1, cy + 19, CELL_X + 15, cy + 20, GOLD[3])
    s.slot(CELL_X, cy, ghost=CELL, tint=GOLD[2])
    # What the game lays over it.
    gauge(s, *RF_LIT, RED, True)
    gauge(s, *CORONA_LIT, GOLD, True)
    for i, ramp in enumerate((SLATE, GOLD, TEAL)):
        def lamp(d, k, ramp=ramp):
            d.ellipse((0, 0, 7 * k - 1, 7 * k - 1), fill=(*ramp[1], 255))
            d.ellipse((1 * k, 1 * k, 6 * k - 1, 6 * k - 1), fill=(*ramp[2 if i == 0 else 3], 255))
            d.ellipse((1.6 * k, 1.4 * k, 3.6 * k, 3.4 * k), fill=(*ramp[4], 255))
        s.smooth(lamp, LAMP[0] + i * 8, LAMP[1], 7, 7)
    return strip, inv, height


def name_plate(s, casing, to=150):
    """Where the machine's name goes, in every header."""
    s.sunk(8, 4, to, 15, SLATE[0], casing)


# ---------------------------------------------------------------- the Suit Fabricator (SuitFabricatorScreen)
F_WINDOW = 114
F_TABS_Y, F_TAB_W, F_TAB_H = 19, 22, 21          # the armour sets along the top of the mat
F_BAY = (11, 43, 67, 128)                        # where the armour stands
F_INPUTS, F_INPUTS_Y = 73, 102                   # six slots in a row
F_OUTPUT = (214, 102)
F_TAB = (256, 64)                                # tab, hover, chosen: 22 x 21 each
F_PIECE = (256, 88)                              # a piece's button: plain, hover, chosen: 20 x 20
F_PRESS_W, F_PRESS_H, F_PRESS = 54, 18, (256, 112)      # the PRESS button: dead, ready, hover, down (one under the other)
F_FILL = (324, 88)                               # the fill button: plain, hover: 18 x 18
F_HEAD_W, F_HEAD_H, F_HEAD = 26, 26, (314, 112)  # the press's head, laid over the output tray as it comes down
F_RAIL_X, F_RAIL_Y, F_RAIL_W, F_RAIL = 73, 123, 133, (256, 188)      # progress along the mat's foot, 3 tall


def stripes(s, x0, y0, x1, y1, step=6):
    """Hazard stripes with a painted, scuffed edge."""
    for y in range(y0, y1):
        for x in range(x0, x1):
            yellow = ((x + (y - y0)) // step) % 2 == 0
            c = GOLD[3] if yellow else SLATE[0]
            if s.rng.random() < .06:
                c = GOLD[2] if yellow else SLATE[1]
            s.put(x, y, c)
    s.fill(x0, y0, x1, y0 + 1, GOLD[4], .35)
    s.fill(x0, y1 - 1, x1, y1, INK, .45)


def fabricator():
    s = Sheet(11)

    def header(s):
        stripes(s, 3, 3, WIDTH - 3, 15)
        s.metal(4, 3, 156, 16, STEEL, 1, .05)
        name_plate(s, STEEL, 152)
    console(s, F_WINDOW, STEEL, header)
    # The cutting mat, ruled like one.
    x0, y0, x1, y1 = WINDOW_X, WINDOW_Y, WINDOW_X + WINDOW_W, WINDOW_Y + F_WINDOW
    s.sunk(x0 + 1, y0 + 1, x1 - 1, y1 - 1, MAT[1], STEEL)
    for y in range(y0 + 1, y1 - 1):
        for x in range(x0 + 1, x1 - 1):
            gx, gy = (x - x0 - 1) % 10, (y - y0 - 1) % 10
            if gx == 0 or gy == 0:
                s.put(x, y, MAT[2])
            elif s.rng.random() < .05:
                s.put(x, y, MAT[0])
    # A darker shelf behind the tabs.
    s.fill(x0 + 1, y0 + 1, x1 - 1, F_TABS_Y + F_TAB_H, SLATE[0], .82)
    s.fill(x0 + 1, F_TABS_Y + F_TAB_H, x1 - 1, F_TABS_Y + F_TAB_H + 1, MAT[4], .8)
    # Ruler ticks along the mat's foot.
    for x in range(F_INPUTS, x1 - 6, 2):
        long = (x - F_INPUTS) % 10 == 0
        s.fill(x, y1 - (5 if long else 3), x + 1, y1 - 2, MAT[4], .7 if long else .4)
    # Where the armour stands: a dark bay with a lit floor plate.
    bx0, by0, bx1, by1 = F_BAY
    s.sunk(bx0, by0, bx1, by1, SLATE[0], MAT)
    for y in range(by0, by1):
        k = (y - by0) / (by1 - by0)
        s.fill(bx0, y, bx1, y + 1, SLATE[2], .75 * max(0, k - .25))
    for x in range(bx0 + 4, bx1, 8):
        s.fill(x, by0, x + 1, by1 - 12, SLATE[3], .22)

    def plate(d, k):
        d.ellipse((4 * k, 0, 52 * k, 14 * k), fill=(*SLATE[1], 255))
        d.ellipse((5 * k, .6 * k, 51 * k, 12 * k), fill=(*SLATE[3], 255))
        d.ellipse((8 * k, 1.8 * k, 48 * k, 10.6 * k), fill=(*SLATE[2], 255))
    s.smooth(plate, bx0, by1 - 16, 56, 14)
    # Materials, and the tray the piece comes out on, with the press's two rails above it.
    for i in range(6):
        s.slot(F_INPUTS + i * 18, F_INPUTS_Y, MAT[0], MAT[3])
    ox, oy = F_OUTPUT
    s.tray(ox, oy, STEEL)
    # The rail the work runs along.
    s.fill(F_RAIL_X - 1, F_RAIL_Y - 1, F_RAIL_X + F_RAIL_W + 1, F_RAIL_Y + 4, INK)
    s.fill(F_RAIL_X, F_RAIL_Y, F_RAIL_X + F_RAIL_W, F_RAIL_Y + 3, MAT[0])

    # Parts.
    for i, (ramp, lift) in enumerate(((SLATE, 1), (SLATE, 2), (MAT, 3))):
        x, y = F_TAB[0] + i * (F_TAB_W + 1), F_TAB[1]
        s.metal(x, y, x + F_TAB_W, y + F_TAB_H, ramp, lift if i < 2 else 1, .05)
        s.fill(x, y, x + 1, y + 1, INK)
        s.img.putpixel((x, y), (0, 0, 0, 0))
        s.img.putpixel((x + F_TAB_W - 1, y), (0, 0, 0, 0))
        if i == 2:
            s.fill(x + 1, y, x + F_TAB_W - 1, y + 1, MAT[4])
            s.fill(x + 1, y + F_TAB_H - 1, x + F_TAB_W - 1, y + F_TAB_H, MAT[1])
        else:
            s.fill(x, y + F_TAB_H - 1, x + F_TAB_W, y + F_TAB_H, INK)
    for i, (ramp, base) in enumerate(((SLATE, 2), (SLATE, 3), (GOLD, 1))):
        x, y = F_PIECE[0] + i * 21, F_PIECE[1]
        s.metal(x, y, x + 20, y + 20, ramp, base, .05)
        s.fill(x + 2, y + 2, x + 18, y + 18, SLATE[0] if i < 2 else SLATE[1], .55 if i < 2 else .7)
        if i == 2:
            s.edge(x, y, x + 20, y + 20, GOLD[4], GOLD[2])
            s.edge(x + 1, y + 1, x + 19, y + 19, GOLD[3], GOLD[1])
    for i, look in enumerate(("dead", "ready", "hover", "down")):
        x, y = F_PRESS[0], F_PRESS[1] + i * (F_PRESS_H + 1)
        ramp, base = {"dead": (SLATE, 2), "ready": (GOLD, 2), "hover": (GOLD, 3), "down": (GOLD, 1)}[look]
        s.metal(x, y, x + F_PRESS_W, y + F_PRESS_H, ramp, base, .04)
        s.edge(x, y, x + F_PRESS_W, y + F_PRESS_H, INK, INK)
        s.edge(x + 1, y + 1, x + F_PRESS_W - 1, y + F_PRESS_H - 1, ramp[4] if look != "down" else ramp[0], ramp[max(0, base - 1)])
        for (px, py) in ((3, 3), (F_PRESS_W - 5, 3), (3, F_PRESS_H - 5), (F_PRESS_W - 5, F_PRESS_H - 5)):
            s.fill(x + px, y + py, x + px + 2, y + py + 2, ramp[1])
            s.put(x + px, y + py, ramp[4])
    arrow = [".......##.......", "......####......", ".....######.....", "....########....", "......####......", "......####......",
             "......####......", "......####......", "................", "..##........##..", "..##........##..", "..############..", "..############.."]
    for i in range(2):
        x, y = F_FILL[0] + i * 19, F_FILL[1]
        s.metal(x, y, x + 18, y + 18, SLATE, 2 + i, .05)
        glyph(s, x + 1, y + 2, arrow, TEAL[3] if i == 0 else TEAL[4])
    # The press's head: a hazard-striped block with a steel die under it.
    x, y = F_HEAD
    s.fill(x + 5, y, x + 9, y + 10, STEEL[3])
    s.fill(x + 17, y, x + 21, y + 10, STEEL[3])
    s.fill(x + 8, y, x + 9, y + 10, STEEL[1])
    s.fill(x + 20, y, x + 21, y + 10, STEEL[1])
    stripes(s, x, y + 6, x + F_HEAD_W, y + 18, 5)
    s.edge(x, y + 6, x + F_HEAD_W, y + 18, GOLD[4], INK)
    s.metal(x + 2, y + 18, x + F_HEAD_W - 2, y + F_HEAD_H, STEEL, 3, .05)
    x, y = F_RAIL
    for i in range(F_RAIL_W):
        s.put(x + i, y, TEAL[4])
        s.put(x + i, y + 1, TEAL[3])
        s.put(x + i, y + 2, TEAL[2])
    return s


# ---------------------------------------------------------------- the Centrifuge (LabScreens.CentrifugeScreen)
C_WINDOW = 76
C_INPUT, C_BOOK, C_OUTPUT = (36, 33), (36, 61), (187, 38)      # a book's place under what goes in; four places for what comes out
C_ROTOR, C_ROTOR_SIZE, C_FRAMES = (124, 55), 63, 6     # its middle; each frame turns 45 degrees / 6 further
C_ROTOR_SHEET = (256, 64)                              # four frames to a row
C_RING_SHEET, C_RING_SIZE = (256, 192), 75             # the ring of lamps round it, all lit
C_PIPE_Y, C_PIPES, C_PIPE_SHEET = 52, ((62, 88), (160, 181)), (256, 272)       # in, and out; 6 tall


def ring_lamps(s, x0, y0, lit):
    """Thirty lamps round the rotor: they come on one by one, from the top, as a job goes on."""
    def draw(d, k):
        c = C_RING_SIZE * k / 2
        for i in range(30):
            a = math.radians(i * 12 + 6 - 90)
            px, py, r = c + math.cos(a) * 34.6 * k, c + math.sin(a) * 34.6 * k, 1.55 * k
            d.ellipse((px - r, py - r, px + r, py + r), fill=(*(TEAL[3] if lit else (24, 44, 52)), 255))
            if lit:
                d.ellipse((px - r * .55, py - r * .55, px + r * .55, py + r * .55), fill=(*TEAL[4], 255))
    s.smooth(draw, x0, y0, C_RING_SIZE, C_RING_SIZE)


def rotor(s, x0, y0, turn, blur):
    """Looking down on it: a steel dish, eight buckets, a hub. `blur` smears it along its turn."""
    size = C_ROTOR_SIZE
    layers = []
    steps = 9 if blur else 1
    for n in range(steps):
        t = turn + (n / steps * 26 if blur else 0)
        big = Image.new("RGBA", (size * 8, size * 8), (0, 0, 0, 0))
        d, k = ImageDraw.Draw(big), 8
        c = size * k / 2

        def at(r, deg):
            a = math.radians(deg)
            return c + math.cos(a) * r * k, c + math.sin(a) * r * k
        d.ellipse((c - 31 * k, c - 31 * k, c + 31 * k, c + 31 * k), fill=(*STEEL[0], 255))
        d.ellipse((c - 30 * k, c - 30 * k, c + 30 * k, c + 30 * k), fill=(*STEEL[2], 255))
        d.ellipse((c - 28 * k, c - 28 * k, c + 28 * k, c + 28 * k), fill=(*SLATE[1], 255))
        d.ellipse((c - 26 * k, c - 26 * k, c + 26 * k, c + 26 * k), fill=(*SLATE[2], 255))
        for i in range(8):
            a = t + i * 45
            d.line((*at(8, a), *at(24, a)), fill=(*STEEL[1], 255), width=8 * k)
            d.line((*at(8, a), *at(24, a)), fill=(*STEEL[3], 255), width=6 * k)
            hue = RED if i % 2 == 0 else TEAL
            d.line((*at(13, a), *at(23, a)), fill=(*hue[1], 255), width=4 * k)
            d.line((*at(16, a), *at(23, a)), fill=(*hue[3 if i % 2 else 2], 255), width=3 * k)
            d.line((*at(14, a - 3), *at(22, a - 2)), fill=(*hue[4], 255), width=round(.8 * k))
        d.ellipse((c - 9 * k, c - 9 * k, c + 9 * k, c + 9 * k), fill=(*STEEL[1], 255))
        d.ellipse((c - 8 * k, c - 8 * k, c + 8 * k, c + 8 * k), fill=(*STEEL[3], 255))
        d.ellipse((c - 5 * k, c - 5 * k, c + 5 * k, c + 5 * k), fill=(*GOLD[2], 255))
        d.ellipse((c - 4 * k, c - 4 * k, c + 4 * k, c + 4 * k), fill=(*GOLD[3], 255))
        d.line((*at(3.4, t + 20), *at(3.4, t + 200)), fill=(*GOLD[1], 255), width=round(1.6 * k))
        layers.append(big.resize((size, size), Image.BOX))
    out = layers[0]
    for n, l in enumerate(layers[1:], 2):
        out = Image.blend(out, l, 1 / n)
    # Light from the top left, that doesn't turn with it.
    px = out.load()
    for y in range(size):
        for x in range(size):
            r, g, b, a = px[x, y]
            if a:
                k = 1 + .22 * (1 - (x + y) / size)
                px[x, y] = (*(min(255, round(v * k)) for v in (r, g, b)), a)
    s.img.alpha_composite(out, (x0, y0))


def pipe(s, x0, x1, y, lit):
    """A glass pipe between flanges, six tall. Lit, the bright stuff in it."""
    if lit:
        s.fill(x0, y + 1, x1, y + 5, TEAL[2])
        s.fill(x0, y + 1, x1, y + 2, TEAL[4])
        s.fill(x0, y + 2, x1, y + 4, TEAL[3])
        return
    s.fill(x0, y - 1, x1, y + 7, GLASS[3])
    s.fill(x0, y, x1, y + 6, GLASS[1])
    s.fill(x0, y, x1, y + 1, GLASS[0])
    for x in (x0, x1 - 3):
        s.metal(x, y - 3, x + 3, y + 9, STEEL, 2, .03)


def dark_glass(s, window, casing):
    x0, y0, x1, y1 = WINDOW_X, WINDOW_Y, WINDOW_X + WINDOW_W, WINDOW_Y + window
    s.sunk(x0 + 1, y0 + 1, x1 - 1, y1 - 1, GLASS[0], casing)
    for y in range(y0 + 1, y1 - 1):
        for x in range(x0 + 1, x1 - 1):
            if (x - x0 - 1) % 9 == 0 or (y - y0 - 1) % 9 == 0:
                s.put(x, y, GLASS[1], .8)
    for y in range(y0 + 1, y1 - 1):                              # a slanted reflection
        for x in range(x0 + 1, x1 - 1):
            band = (x + y) - (x1 - 58)
            if 0 < band < 16 or 20 < band < 26:
                s.put(x, y, GLASS[4], .045)


def centrifuge():
    s = Sheet(23)

    def header(s):
        s.fill(3, 8, WIDTH - 3, 12, RED[2])
        s.fill(3, 8, WIDTH - 3, 9, RED[3])
        s.fill(3, 11, WIDTH - 3, 12, RED[1])
        s.metal(4, 3, 156, 16, STEEL, 3, .04)
        name_plate(s, STEEL, 152)
        for x in (218, 228):
            s.rivet(x, 4, STEEL)
    console(s, C_WINDOW, STEEL, header)
    dark_glass(s, C_WINDOW, STEEL)
    for x0, x1 in C_PIPES:
        pipe(s, x0, x1, C_PIPE_Y, False)
    cx, cy = C_ROTOR

    def well(d, k):
        for r, c in ((37.5, STEEL[1]), (36.8, SLATE[1]), (32.4, INK)):
            d.ellipse(((37.5 - r) * k, (37.5 - r) * k, (37.5 + r) * k, (37.5 + r) * k), fill=(*c, 255))
    s.smooth(well, cx - 37, cy - 37, 75, 75)
    ring_lamps(s, cx - 37, cy - 37, False)
    # Two hatches into one manifold.
    s.metal(56, C_INPUT[1] + 2, 62, C_BOOK[1] + 14, STEEL, 2, .03)
    for (x, y), ghost in ((C_INPUT, LUMP), (C_BOOK, BOOK)):
        s.slot(x, y, ghost=ghost, tint=STEEL[1])
        s.edge(x - 3, y - 3, x + 19, y + 19, STEEL[3], STEEL[1])
        s.edge(x - 2, y - 2, x + 18, y + 18, STEEL[2], STEEL[0])
    ox, oy = C_OUTPUT
    s.metal(ox - 6, oy - 6, ox + 40, oy + 40, STEEL, 2, .06)
    s.fill(ox - 2, oy - 2, ox + 36, oy + 36, STEEL[0])
    for i in range(4):
        s.slot(ox + i % 2 * 18, oy + i // 2 * 18)
    # Parts: the rotor at rest, then turning; the lamps lit; what runs in the pipes.
    rotor(s, C_ROTOR_SHEET[0], C_ROTOR_SHEET[1], 0, False)
    for f in range(C_FRAMES):
        i = f + 1
        rotor(s, C_ROTOR_SHEET[0] + i % 4 * 64, C_ROTOR_SHEET[1] + i // 4 * 64, f * 45 / C_FRAMES, True)
    ring_lamps(s, *C_RING_SHEET, True)
    pipe(s, C_PIPE_SHEET[0], C_PIPE_SHEET[0] + 32, C_PIPE_SHEET[1], True)
    return s


# ---------------------------------------------------------------- the Synthesis Station (LabScreens.SynthesisStationScreen)
S_WINDOW = 84
S_REAGENT, S_VIALS = (101, 24), ((65, 76), (101, 76), (137, 76))
S_COLUMN, S_COLUMN_SIZE, S_COLUMN_SHEET = (196, 25), (16, 68), (256, 64)      # the glass column's bore and its filling
S_BUBBLES = (276, 64)                       # a 4 x 4 bubble, then a 3 x 3
S_COIL, S_COIL_SHEET, S_COIL_SIZE = (20, 24), (256, 136), (28, 70)            # the helix coil, glowing
S_LIT, S_LIT_SHEET, S_LIT_SIZE = (48, 43), (290, 64), (150, 31)               # the pipes with something running in them


def station_pipes(s, ox, oy, lit):
    """The copper pipes from the reagent down to the three vials, and across to the coil and the column. Drawn at the
    screen's own places less (ox, oy)."""
    def run(x0, y0, x1, y1):
        flat = x1 - x0 > y1 - y0
        if lit:
            if flat:
                s.fill(x0 - ox, y0 - oy + 1, x1 - ox, y1 - oy - 1, TEAL[3])
                s.fill(x0 - ox, y0 - oy + 1, x1 - ox, y0 - oy + 2, TEAL[4])
            else:
                s.fill(x0 - ox + 1, y0 - oy, x1 - ox - 1, y1 - oy, TEAL[3])
                s.fill(x0 - ox + 1, y0 - oy, x0 - ox + 2, y1 - oy, TEAL[4])
            return
        for i, c in enumerate((COPPER[1], COPPER[4], COPPER[3], COPPER[1])):
            if flat:
                s.fill(x0, y0 + i, x1, y0 + i + 1, c)
            else:
                s.fill(x0 + i, y0, x0 + i + 1, y1, c)
    mid = S_VIALS[1][0] + 6
    run(mid, 43, mid + 4, 58)
    run(48, 56, 196, 60)
    for (x, y) in S_VIALS:
        run(x + 6, 59, x + 10, y - 2)
    if not lit:
        for x in (S_VIALS[0][0] + 5, S_VIALS[1][0] + 5, S_VIALS[2][0] + 5):
            s.metal(x, 55, x + 6, 61, COPPER, 2, .03)


def coil(s, x0, y0, lit):
    """A Helix Coil standing in the machine: copper turns round a crystal."""
    w, h = S_COIL_SIZE
    core = TEAL
    for y in range(6, h - 6):
        for x in range(10, 18):
            c = core[3] if lit and 11 < x < 16 else core[2] if lit else core[1] if 11 < x < 15 else core[0]
            if lit and 12 < x < 15:
                c = core[4]
            s.put(x0 + x, y0 + y, c)
    for n in range(9):
        y = y0 + 8 + n * 6
        for x in range(3, 25):
            lean = (x - 3) // 6
            for t, c in enumerate((COPPER[4], COPPER[3], COPPER[1])):
                s.put(x0 + x, y + t + 3 - lean, c)
    s.metal(x0, y0, x0 + w, y0 + 6, COPPER, 2, .05)
    s.metal(x0, y0 + h - 6, x0 + w, y0 + h, COPPER, 2, .05)


def synthesis():
    s = Sheet(37)

    def header(s):
        s.metal(4, 3, 156, 16, COPPER, 1, .05)
        name_plate(s, COPPER, 152)
        for x in range(166, 236, 12):
            s.rivet(x, 7, COPPER)
    console(s, S_WINDOW, COPPER, header)
    dark_glass(s, S_WINDOW, COPPER)
    coil(s, *S_COIL, False)
    station_pipes(s, 0, 0, False)
    s.slot(*S_REAGENT, ghost=REAGENT, tint=STEEL[1])
    s.edge(S_REAGENT[0] - 2, S_REAGENT[1] - 2, S_REAGENT[0] + 18, S_REAGENT[1] + 18, COPPER[3], COPPER[1])
    for v in S_VIALS:
        s.slot(*v, ghost=VIAL, tint=STEEL[1])
        s.edge(v[0] - 2, v[1] - 2, v[0] + 18, v[1] + 18, COPPER[3], COPPER[1])
    # The column: glass between two copper caps.
    cx, cy = S_COLUMN
    cw, ch = S_COLUMN_SIZE
    s.fill(cx - 2, cy, cx + cw + 2, cy + ch, GLASS[2])
    s.fill(cx - 2, cy, cx - 1, cy + ch, GLASS[4])
    s.fill(cx, cy, cx + cw, cy + ch, INK)
    s.fill(cx, cy, cx + cw, cy + ch, GLASS[1], .7)
    for y in range(cy + 8, cy + ch, 10):
        s.fill(cx + cw - 5, y, cx + cw, y + 1, GLASS[3], .8)
    s.metal(cx - 5, cy - 5, cx + cw + 5, cy, COPPER, 2, .05)
    s.metal(cx - 5, cy + ch, cx + cw + 5, cy + ch + 5, COPPER, 2, .05)
    # Parts.
    px, py = S_COLUMN_SHEET
    for y in range(ch):
        for x in range(cw):
            t = y / ch
            c = tuple(round(a + (b - a) * t) for a, b in zip(TEAL[3], TEAL[2]))
            if x == 0 or x == cw - 1:
                c = TEAL[1]
            elif x in (2, 3):
                c = TEAL[4]
            s.put(px + x, py + y, c)
    bx, by = S_BUBBLES
    for (ox, size) in ((0, 4), (5, 3)):
        def bubble(d, k, size=size):
            d.ellipse((0, 0, size * k - 1, size * k - 1), fill=(*TEAL[4], 230))
            d.ellipse((k, k, (size - 1) * k - 1, (size - 1) * k - 1), fill=(*TEAL[3], 255))
        s.smooth(bubble, bx + ox, by, size, size)
    coil(s, *S_COIL_SHEET, True)
    station_pipes(s, S_LIT[0] - S_LIT_SHEET[0], S_LIT[1] - S_LIT_SHEET[1], True)
    return s


# ---------------------------------------------------------------- the three that stand guard (FieldScreens)
G_WINDOW = 90
G_PICTURE = (11, 20, 111, 104)              # a scope, a dome, a field: what it watches over
G_MIDDLE, G_SCOPE = (61, 62), 40            # the round ones' middle and radius
G_UPGRADES, G_UPGRADES_Y = 119, 86          # three Range Upgrades side by side
G_BUTTON_W, G_BUTTON_H, G_BUTTON = 54, 18, (256, 64)      # off, off and pointed at, on, on and pointed at: 19 apart
G_STEP = (316, 64)                          # less, more: 18 x 18; pointed at, the row under
G_SWEEP = (256, 144)                        # the Fallfinder's beam, 81 x 81, turned round the middle
G_BLIPS = (316, 104)                        # five kinds of thing it hears, 5 x 5 each, 6 apart
G_DOMES = (256, 144)                        # the Sky Shield's dome, lit, for each count of upgrades: 100 x 84, two to a row
G_RINGS = (256, 144)                        # the Dampener's rings, lit, one a radius, 81 x 81, three to a row

UPGRADE = ["................", "................", ".......##.......", "......####......", ".....######.....", "........##......",
           ".......##.......", "....########....", "...#........#...", "...#..####..#...", "...#..####..#...", "...#........#...",
           "....########....", "................", "................", "................"]


def field_window(s, casing):
    """The dark glass, the picture's well, three sockets for Range Upgrades."""
    dark_glass(s, G_WINDOW, casing)
    x0, y0, x1, y1 = G_PICTURE
    s.sunk(x0, y0, x1, y1, INK, casing)
    for i in range(3):
        s.slot(G_UPGRADES + i * 18, G_UPGRADES_Y, ghost=UPGRADE, tint=STEEL[1])


def buttons(s, off, on):
    for i, (ramp, base) in enumerate(((off, 2), (off, 3), (on, 2), (on, 3))):
        x, y = G_BUTTON[0], G_BUTTON[1] + i * (G_BUTTON_H + 1)
        s.metal(x, y, x + G_BUTTON_W, y + G_BUTTON_H, ramp, base, .04)
        s.edge(x, y, x + G_BUTTON_W, y + G_BUTTON_H, INK, INK)
        s.edge(x + 1, y + 1, x + G_BUTTON_W - 1, y + G_BUTTON_H - 1, ramp[4], ramp[base - 1])
        s.fill(x + 4, y + 6, x + 7, y + 12, INK)
        s.fill(x + 4, y + 7, x + 7, y + 11, TEAL[4] if i > 1 else SLATE[0])
    for i in range(2):
        for k in range(2):
            x, y = G_STEP[0] + i * 19, G_STEP[1] + k * 19
            s.metal(x, y, x + 18, y + 18, SLATE, 2 + k, .05)
            s.fill(x + 4, y + 8, x + 14, y + 10, HUM[3 + k])
            if i:
                s.fill(x + 8, y + 4, x + 10, y + 14, HUM[3 + k])


def ring(s, x0, y0, size, r, wide, c, a=1.0):
    """A round line in a square of `size`."""
    def draw(d, k):
        m = size * k / 2
        d.ellipse((m - r * k, m - r * k, m + r * k, m + r * k), outline=(*c, round(255 * a)), width=max(1, round(wide * k)))
    s.smooth(draw, x0, y0, size, size)


def disc(s, x0, y0, size, r, c, a=1.0):
    def draw(d, k):
        m = size * k / 2
        d.ellipse((m - r * k, m - r * k, m + r * k, m + r * k), fill=(*c, round(255 * a)))
    s.smooth(draw, x0, y0, size, size)


def fallfinder():
    s = Sheet(51)

    def header(s):
        s.metal(4, 3, 156, 16, STEEL, 2, .04)
        name_plate(s, STEEL, 152)
        for i, c in enumerate((GOLD, TEAL, GOLD, TEAL, GOLD)):
            s.fill(170 + i * 13, 6, 179 + i * 13, 13, INK)
            s.fill(171 + i * 13, 7, 178 + i * 13, 12, c[2])
            s.fill(171 + i * 13, 7, 178 + i * 13, 8, c[3])
    console(s, G_WINDOW, STEEL, header, 3)
    field_window(s, STEEL)
    mx, my = G_MIDDLE
    x0, y0, size = mx - 40, my - 40, 81
    for x in range(G_PICTURE[0], G_PICTURE[2]):
        for y in range(G_PICTURE[1], G_PICTURE[3]):
            if (x + y) % 2:
                s.put(x, y, SLATE[0], .7)
    disc(s, x0 - 1, y0 - 1, size + 2, 41, GOLD[1])
    disc(s, x0 - 1, y0 - 1, size + 2, 40, GOLD[3])
    disc(s, x0, y0, size, 39, TEAL[0])
    disc(s, x0, y0, size, 38, (9, 32, 40))
    for r in (13, 26):
        ring(s, x0, y0, size, r, .7, TEAL[1], .9)
    for i in range(-37, 38):
        s.put(mx + i, my, TEAL[1], .7)
        s.put(mx, my + i, TEAL[1], .7)
    disc(s, mx - 2, my - 2, 5, 2, TEAL[3])
    glyph(s, mx - 2, y0 + 4, ["#...#", "##..#", "#.#.#", "#..##", "#...#"], TEAL[4])
    buttons(s, SLATE, TEAL)
    # The beam: brightest along its leading edge, fading behind it.
    for y in range(size):
        for x in range(size):
            dx, dy = x - 40, y - 40
            d = math.hypot(dx, dy)
            if d > 37.5 or d < 1.5:
                continue
            behind = (-math.atan2(dy, dx) / (2 * math.pi)) % 1
            if behind < .28:
                s.put(G_SWEEP[0] + x, G_SWEEP[1] + y, TEAL[4] if behind < .008 else TEAL[3], .85 if behind < .008 else .5 * (1 - behind / .28) ** 1.6)
    # What it hears: walking light, light lying, a build coming down, the ship, a meteor.
    shapes = (["..#..", ".###.", "#####", ".###.", "..#.."], [".....", ".###.", ".###.", ".###.", "....."],
              ["#####", "#...#", "#...#", "#...#", "#####"], ["..#..", "..#..", "#####", ".###.", "....."], ["#...#", ".###.", ".###.", ".###.", "#...#"])
    for i, (shape, c) in enumerate(zip(shapes, ((255, 246, 200), GOLD[3], HUM[3], TEAL[4], (255, 150, 70)))):
        glyph(s, G_BLIPS[0] + i * 6, G_BLIPS[1], shape, c)
    return s


def dome(s, x0, y0, reach, c, a, fill=None):
    """The shield seen from the side: half a round of `reach` standing on the ground, in the picture's 100 x 84."""
    def draw(d, k):
        cx, foot = 50 * k, 70 * k
        box = (cx - reach * k, foot - reach * k, cx + reach * k, foot + reach * k)
        if fill:
            d.pieslice(box, 180, 360, fill=(*fill, 46))
        d.arc(box, 180, 360, fill=(*c, round(255 * a)), width=round(1.3 * k))
    s.smooth(draw, x0, y0, 100, 84)


D_REACH = (22, 32, 42, 49)                  # how wide each looks


def sky_shield():
    s = Sheet(61)

    def header(s):
        s.metal(4, 3, 156, 16, GOLD, 1, .05)
        name_plate(s, GOLD, 152)
        for i in range(4):
            s.metal(172 + i * 17, 4, 182 + i * 17, 15, COPPER, 2, .05)
    console(s, G_WINDOW, GOLD, header, 1)
    field_window(s, GOLD)
    x0, y0, x1, y1 = G_PICTURE
    for y in range(y0, y0 + 70):               # a dusk sky down to the ground
        t = (y - y0) / 70
        for x in range(x0, x1):
            s.put(x, y, tuple(round(a + (b - a) * t * t) for a, b in zip((12, 18, 30), (62, 72, 84))))
    for _ in range(26):
        s.put(s.rng.randrange(x0, x1), s.rng.randrange(y0, y0 + 40), HUM[3], s.rng.uniform(.3, .9))
    for i, reach in enumerate(D_REACH):
        dome(s, x0, y0, reach, SLATE[4], .5)
    ground = 0
    for x in range(x0, x1):
        ground = max(-1, min(1, ground + s.rng.choice((-1, 0, 0, 1)))) if abs(x - 61) > 8 else 0
        s.fill(x, y0 + 70 + ground, x + 1, y1, SLATE[1])
        s.fill(x, y0 + 70 + ground, x + 1, y0 + 71 + ground, SLATE[3])
    s.metal(57, y0 + 65, 66, y0 + 70, GOLD, 2, 0)   # the shield itself, small, with its lens
    s.fill(59, y0 + 63, 64, y0 + 65, TEAL[3])
    s.fill(60, y0 + 62, 63, y0 + 63, TEAL[4])
    buttons(s, SLATE, GOLD)
    for i, reach in enumerate(D_REACH):
        dome(s, G_DOMES[0] + i % 2 * 100, G_DOMES[1] + i // 2 * 84, reach, GOLD[4], 1, GOLD[3])
    return s


R_RINGS = (6, 11, 16, 21, 27, 33, 39)       # each radius's ring, near to far: 4, 8, 12, 16, and an upgrade's 24, 32, 48


def dampener():
    s = Sheet(41)

    def header(s):
        s.metal(4, 3, 156, 16, SLATE, 3, .05)
        name_plate(s, SLATE, 152)
        for i in range(8):
            s.fill(168 + i * 8, 5, 172 + i * 8, 14, INK)
            s.fill(168 + i * 8, 5, 172 + i * 8, 6, SLATE[0])
        s.fill(234, 7, 238, 11, HUM[2])
    console(s, G_WINDOW, SLATE, header)
    field_window(s, SLATE)
    mx, my = G_MIDDLE
    x0, y0, size = mx - 40, my - 40, 81
    for y in range(G_PICTURE[1], G_PICTURE[3]):     # flagstones, seen from above
        for x in range(G_PICTURE[0], G_PICTURE[2]):
            joint = (y - my) % 10 == 0 or (x - mx + (5 if (y - my) // 10 % 2 else 0)) % 10 == 0
            s.put(x, y, SLATE[0] if joint else SLATE[1], 1 if joint else .8 + s.rng.uniform(-.12, .12))
    for i, r in enumerate(R_RINGS):
        ring(s, x0, y0, size, r, .8, SLATE[3 if i < 4 else 2], .9)
    s.metal(mx - 3, my - 3, mx + 4, my + 4, SLATE, 3, 0)
    s.fill(mx - 1, my - 1, mx + 2, my + 2, HUM[3])
    buttons(s, SLATE, HUM[:3] + [HUM[2], HUM[4]])
    for i, r in enumerate(R_RINGS):
        x, y = G_RINGS[0] + i % 3 * 82, G_RINGS[1] + i // 3 * 82
        disc(s, x, y, size, r, HUM[2], .22)
        ring(s, x, y, size, r, 1.5, HUM[4])
    return s


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    made = {"suit_fabricator": fabricator(), "centrifuge": centrifuge(), "synthesis_station": synthesis(),
            "ability_dampener": dampener(), "fallfinder": fallfinder(), "sky_shield": sky_shield()}
    for name, sheet in made.items():
        sheet.img.save(OUT / f"{name}.png")
    if "--sheet" in sys.argv:
        big = Image.new("RGB", (512 * 2 + 10, 400 * 2 * len(made)), (60, 90, 60))
        for i, sheet in enumerate(made.values()):
            part = sheet.img.crop((0, 0, 512, 400)).resize((1024, 800), Image.NEAREST)
            big.paste(part, (0, i * 800), part)
        big.save(sys.argv[sys.argv.index("--sheet") + 1])


if __name__ == "__main__":
    main()
