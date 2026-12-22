"""The Navigator's boss bar (client/NavigatorBossBar): a length of the freighter's hull with her compass over it.

- navigator_bar.png: a dark riveted hull plate, rust running from its rivets and a red boot-stripe along its foot, a coil of
  copper wound on an iron core at each end, and over the middle a ship's compass in its brass ring: an ivory card with
  its eight points. The needle is drawn in code.
- navigator_bar_glow.png: what the game tints with the phase's colour: the coils' cores, the card's points and a seam
  along the plate.

The channel is at x 24..232, y 30..36 like every painted bar (tools/bar_canvas.py). Standard library only.

    py -3 tools/generate-navigator-bar.py [--preview <folder>]
"""
import math
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from bar_canvas import Canvas, CHANNEL, mix, preview

GUI = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/heroesevolved/textures/gui'
OUT = (12, 14, 18)
STEEL_D, STEEL, STEEL_L, STEEL_H = (34, 40, 48), (58, 66, 76), (88, 98, 108), (140, 150, 158)
RUST_D, RUST = (92, 48, 30), (142, 78, 44)
STRIPE, STRIPE_D = (128, 40, 34), (86, 26, 24)
COPPER_D, COPPER, COPPER_L = (98, 50, 30), (176, 98, 58), (238, 168, 116)
BRASS_D, BRASS, BRASS_L = (108, 78, 30), (196, 154, 68), (255, 226, 148)
CARD, CARD_D, INK = (238, 228, 202), (190, 178, 154), (70, 60, 52)
RECESS = (8, 11, 14)
# Numbers NavigatorBossBar shares.
MIDDLE, BOWL, CARD_R = (128, 15), 12.4, 9.4


def plate(c, glow, rand):
    for x in range(18, 239):
        for y in range(26, 41):
            k = (y - 26) / 14
            col = mix(STEEL_L, STEEL_D, k)
            if (x - 18) % 37 == 0:
                col = mix(col, OUT, .55)
            elif (x - 18) % 37 == 1:
                col = mix(col, STEEL_H, .4)
            if y == 27:
                col = STEEL_H
            if y in (39, 40):
                col = STRIPE if y == 39 else STRIPE_D
            c.put(x, y, col)
    # Torn ends: she broke somewhere forward and aft of this.
    for x in (18, 238):
        for y in range(26, 41):
            if rand.random() < .5:
                c.put(x, y, (0, 0, 0, 0))
    for x in range(26, 234, 12):
        if 110 <= x <= 146:
            continue
        for y in (28, 38):
            c.put(x, y, STEEL_H)
            c.put(x + 1, y, OUT)
        # Rust runs down from a rivet, over the stripe.
        if rand.random() < .6:
            for i in range(rand.randint(1, 3)):
                c.put(x, 38 + i, RUST if i < 2 else RUST_D)
    cx, cy, cw, ch = CHANNEL
    c.rect(cx - 1, cy - 1, cx + cw, cy + ch, OUT)
    c.rect(cx, cy, cx + cw - 1, cy + ch - 1, RECESS)
    for x in range(30, 228):
        if rand.random() < .8 and not 108 <= x <= 148:
            glow.glow(x, 26, 60 + 60 * math.sin(x * .21))


def coil(c, glow, cx):
    """Six windings of copper on an iron core, standing up past the plate."""
    for y in range(18, 45):
        for x in range(cx - 3, cx + 4):
            c.put(x, y, mix(STEEL_H, STEEL_D, (x - cx + 3) / 6))
    for y in (17, 45):
        for x in range(cx - 6, cx + 7):
            c.put(x, y, mix(STEEL_L, OUT, abs(x - cx) / 9))
            c.put(x, y + (1 if y == 17 else -1), mix(STEEL, OUT, abs(x - cx) / 9))
    for i in range(6):
        y0 = 21 + i * 4
        for x in range(cx - 8, cx + 9):
            k = (x - cx) / 8
            edge = 1 - abs(k)
            for d in range(3):
                y = y0 + d + (0 if x < cx else -1 if x > cx + 3 else 0)
                col = mix(COPPER_L, COPPER, abs(k + .35) * 1.4) if d == 0 else mix(COPPER, COPPER_D, .3 + abs(k) * .7) if d == 1 else COPPER_D
                if edge > .02:
                    c.put(x, y, col)
        for x in range(cx - 3, cx + 4):
            c.put(x, y0 + 3, (20, 40, 46))
            glow.glow(x, y0 + 3, 255 if abs(x - cx) < 2 else 150)


def compass(c, glow):
    cx, cy = MIDDLE
    # The bracket it hangs in.
    for x in range(cx - 16, cx + 17):
        for y in range(24, 28):
            c.put(x, y, mix(BRASS_L, BRASS_D, (y - 24) / 3 * .6 + abs(x - cx) / 40))
    for y in range(int(cy - BOWL) - 1, int(cy + BOWL) + 2):
        for x in range(int(cx - BOWL) - 1, int(cx + BOWL) + 2):
            r = math.hypot(x - cx, y - cy)
            if r > BOWL:
                continue
            lit = max(0, min(1, .5 - .5 * ((x - cx) * .7 + (y - cy) * .7) / BOWL))
            if r > CARD_R:
                c.put(x, y, mix(BRASS_D, BRASS_L, lit) if r > CARD_R + 1 else mix(OUT, BRASS_D, lit))
            else:
                c.put(x, y, mix(CARD, CARD_D, r / CARD_R * .8))
    for i in range(16):
        a = i * math.tau / 16
        for r in ((8.6, 7.6, 6.6) if i % 4 == 0 else (8.6, 7.6) if i % 2 == 0 else (8.6,)):
            x, y = cx + math.sin(a) * r, cy - math.cos(a) * r
            c.put(x, y, INK)
            if i % 2 == 0:
                glow.glow(x, y, 255 if i % 4 == 0 else 170)
    for d in range(1, 5):
        for sx, sy in ((1, 1), (-1, 1), (1, -1), (-1, -1)):
            if d < 3:
                c.put(cx + sx * d, cy + sy * d, CARD_D)
    for x, y in ((cx - 13, cy), (cx + 13, cy)):
        c.put(x, y, BRASS_L)


def bar():
    c, glow, rand = Canvas(), Canvas(), random.Random(77)
    plate(c, glow, rand)
    for cx in (12, 244):
        coil(c, glow, cx)
    compass(c, glow)
    c.outline(OUT)
    return c, glow


frame, light = bar()
frame.save(GUI / 'navigator_bar.png')
light.save(GUI / 'navigator_bar_glow.png')
print('wrote textures/gui/navigator_bar.png and its glow map')
if '--preview' in sys.argv:
    out = Path(sys.argv[sys.argv.index('--preview') + 1])
    for name, colour in (('teal', (79, 221, 228)), ('violet', (192, 123, 255))):
        preview(frame, light, colour, .62, out / f'navigator-{name}.png')
