"""Draws the machines' screens: the Suit Fabricator, the Centrifuge and the Synthesis Station (December 2026).

    python3 tools/generate-machine-screens.py [--sheet out.png]

Every machine's screen is the same console, so a player who has learned one has learned them all: a header with its name, the
machine's own work in a window under it, a strip that says what it is doing or what it still needs, the player's inventory, and
beside that the power bay, with the RF gauge, the Corona gauge and the slot for the Corona Cell. Only the casing and the window
are a machine's own, and they are painted in the colours its block is made of (tools/generate-machines.py's ramps): hazard
stripes and a green cutting mat, pale steel with a red band, copper and glass.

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

    def slot(self, x, y, face=SLATE[1], lip=SLATE[3], ghost=None, tint=None):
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


def console(s, window, casing, trim, header):
    """Everything but the window: the casing, header, strip, inventory and power bay."""
    strip, inv, height = layout(window)
    s.metal(0, 0, WIDTH, height, casing, 2)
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
    console(s, F_WINDOW, STEEL, GOLD, header)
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
C_INPUT, C_OUTPUT = (36, 47), (196, 47)
C_ROTOR, C_ROTOR_SIZE, C_FRAMES = (124, 55), 63, 6     # its middle; each frame turns 45 degrees / 6 further
C_ROTOR_SHEET = (256, 64)                              # four frames to a row
C_RING_SHEET, C_RING_SIZE = (256, 192), 75             # the ring of lamps round it, all lit
C_PIPE_Y, C_PIPES, C_PIPE_SHEET = 52, ((58, 87), (161, 188)), (256, 272)       # sample in, product out; 6 tall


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
    console(s, C_WINDOW, STEEL, RED, header)
    dark_glass(s, C_WINDOW, STEEL)
    for x0, x1 in C_PIPES:
        pipe(s, x0, x1, C_PIPE_Y, False)
    cx, cy = C_ROTOR

    def well(d, k):
        for r, c in ((37.5, STEEL[1]), (36.8, SLATE[1]), (32.4, INK)):
            d.ellipse(((37.5 - r) * k, (37.5 - r) * k, (37.5 + r) * k, (37.5 + r) * k), fill=(*c, 255))
    s.smooth(well, cx - 37, cy - 37, 75, 75)
    ring_lamps(s, cx - 37, cy - 37, False)
    s.slot(*C_INPUT, ghost=LUMP, tint=STEEL[1])
    s.edge(C_INPUT[0] - 3, C_INPUT[1] - 3, C_INPUT[0] + 19, C_INPUT[1] + 19, STEEL[3], STEEL[1])
    s.edge(C_INPUT[0] - 2, C_INPUT[1] - 2, C_INPUT[0] + 18, C_INPUT[1] + 18, STEEL[2], STEEL[0])
    s.tray(*C_OUTPUT, STEEL)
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
    console(s, S_WINDOW, COPPER, GOLD, header)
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


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    made = {"suit_fabricator": fabricator(), "centrifuge": centrifuge(), "synthesis_station": synthesis()}
    for name, sheet in made.items():
        sheet.img.save(OUT / f"{name}.png")
    if "--sheet" in sys.argv:
        big = Image.new("RGB", (512 * 2 + 10, 300 * 2 * 3), (60, 90, 60))
        for i, sheet in enumerate(made.values()):
            part = sheet.img.crop((0, 0, 512, 300)).resize((1024, 600), Image.NEAREST)
            big.paste(part, (0, i * 600), part)
        big.save(sys.argv[sys.argv.index("--sheet") + 1])


if __name__ == "__main__":
    main()
