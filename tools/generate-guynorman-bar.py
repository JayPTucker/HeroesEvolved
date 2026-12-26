"""Guynorman's boss bar (client/GuynormanBossBar): his arm, laid down. The hand is at one end, the elbow at the other, and what is left
of him burns in the split between them. The five blades stand out of it, on a sheet of their own, so that one he has lost is only a stump.

    py -3 tools/generate-guynorman-bar.py [--preview <folder>]

The numbers of the blades (where each stands, how tall, its colour) are the bar's in Java too.
"""
import math
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from bar_canvas import CHANNEL, Canvas, mix, preview  # noqa: E402

GUI = Path(__file__).resolve().parent.parent / 'src/main/resources/assets/heroesevolved/textures/gui'
OUT, FLESH, FLESH_DARK, FLESH_LIGHT = (20, 13, 24), (134, 104, 118), (78, 56, 74), (176, 146, 152)
WOUND, INSIDE, STEEL, STEEL_DARK, STEEL_LIGHT = (92, 44, 74), (16, 8, 24), (124, 132, 148), (66, 72, 88), (196, 204, 216)
# x at the arm, how far it leans, how tall, its light
BLADES = ((58, -9, 24, (176, 114, 255)), (92, 5, 19, (255, 179, 71)), (126, -4, 23, (127, 212, 255)), (160, 7, 20, (216, 251, 255)), (194, 10, 22, (255, 90, 110)))
RNG = random.Random(41)


def edge(x, side):
    """The arm's outline: thick at the wrist and the elbow, knotted between."""
    k = (x - 16) / 224
    swell = 4.2 * math.exp(-((k - .1) / .1) ** 2) + 5 * math.exp(-((k - .93) / .1) ** 2) + 1.7 * math.sin(k * 21 + side * 1.3) + .9 * math.sin(k * 53 + side)
    end = max(0, (x - 231) / 14) ** 2 * 11          # the elbow, rounded off
    return (24.5 - swell * .8 + end) if side < 0 else (41.5 + swell * .55 - end)


def arm():
    c, glow = Canvas(), Canvas()
    knots = [(RNG.uniform(18, 240), RNG.uniform(20, 45), RNG.uniform(3, 8), RNG.uniform(-1, 1)) for _ in range(46)]
    for x in range(14, 246):
        top, low = edge(x, -1), edge(x, 1)
        for y in range(int(math.ceil(top)), int(low) + 1):
            k = (y - top) / max(1, low - top)
            tone = .72 - .75 * k + sum(.2 * s * math.exp(-((x - a) ** 2 + (1.7 * (y - b)) ** 2) / r ** 2) for a, b, r, s in knots) + RNG.uniform(-.05, .05)
            tone = round(tone * 6) / 6
            c.put(x, y, mix(FLESH_DARK, FLESH, tone * 1.6) if tone < .6 else mix(FLESH, FLESH_LIGHT, (tone - .6) * 2.2))
    # Four fingers and what is left of a thumb, shut on nothing.
    for i, (y, long) in enumerate(((21, 11), (27, 14), (33, 14), (39, 11))):
        for x in range(16 - long, 19):
            k = (17 - x) / long
            half = 3.1 - 1.1 * k ** 2
            for d in range(-3, 4):
                if abs(d) <= half:
                    dip = 1.8 * k ** 2 * (1 if i < 2 else -.6)
                    c.put(x, y + d + dip, mix(FLESH_DARK, FLESH_LIGHT, .62 - .16 * d - .2 * (x % 7 == 3)))
        c.put(16 - long, y + 1.8 * (1 if i < 2 else -.6), OUT)
    for x in range(20, 34):
        for d in range(-2, 3):
            c.put(x, 45 - (x - 20) * .18 + d, mix(FLESH_DARK, FLESH, .7 - .2 * d))
    # The split: torn lips, wet inside, and its light on them.
    x0, y0, w, h = CHANNEL
    for x in range(x0 - 7, x0 + w + 7):
        ends = min(1, (x - x0 + 8) / 8, (x0 + w + 7 - x) / 8)
        up, down = y0 - 1 - ends * (1.6 + 1.3 * RNG.random()), y0 + h + ends * (1.1 + 1.3 * RNG.random())
        if x < x0 or x >= x0 + w:
            up, down = y0 + h / 2 - ends * 4, y0 + h / 2 + ends * 4 - 1
        for y in range(int(round(up)), int(round(down)) + 1):
            rim = y <= round(up) or y >= round(down)
            c.put(x, y, WOUND if rim else INSIDE)
            glow.glow(x, y, 60 if rim else 0)
        for d in (1, 2):
            glow.glow(x, round(up) - d, 74 - 28 * d)
            glow.glow(x, round(down) + d, 74 - 28 * d)
    c.rect(x0, y0, x0 + w - 1, y0 + h - 1, INSIDE)
    # Cracks out of it, lit from inside.
    for i in range(15):
        x, y, up = x0 + 6 + i * 14 + RNG.uniform(-4, 4), 0, i % 2 == 0
        y = y0 - 3 if up else y0 + h + 2
        for step in range(RNG.randint(4, 8)):
            if not c.opaque(round(x), round(y)):
                break
            c.put(x, y, mix((214, 170, 255), WOUND, step / 9))
            glow.glow(x, y, 230 - 22 * step)
            x, y = x + RNG.choice((-1, 0, 1, 1)), y + (-1 if up else 1)
    # Where the blades go in.
    for x, _, _, _ in BLADES:
        for d in range(-3, 4):
            c.put(x + d, round(edge(x + d, -1)) + 1, WOUND)
            c.put(x + d, round(edge(x + d, -1)), STEEL_DARK if abs(d) < 3 else WOUND)
    c.outline(OUT)
    return c, glow


def blades(lit):
    """All five, in their places; lit: only the light in their edges."""
    c = Canvas()
    for x, lean, tall, col in BLADES:
        foot = edge(x, -1) + 1
        for i in range(tall * 2 + 1):
            k = i / (tall * 2)
            half, mid, y = 2.9 * (1 - k) ** .6, x + lean * k + .6 * math.sin(k * 5 + x), foot - tall * k
            for d in range(-3, 4):
                if abs(d) > half:
                    continue
                right = d >= half - 1
                if lit:
                    if right or k > .9:
                        c.glow(mid + d, y, 255)
                    else:
                        c.glow(mid + d, y, 70)
                else:
                    c.put(mid + d, y, mix(col, STEEL_LIGHT, .35) if right else STEEL_LIGHT if d <= 1 - half else mix(STEEL, STEEL_DARK, .5 + .5 * math.sin(i * .9 + x) if i % 5 == 0 else .15))
    if not lit:
        c.outline(OUT)
    return c


if __name__ == '__main__':
    frame, glow = arm()
    made = {'guynorman_bar': frame, 'guynorman_bar_glow': glow, 'guynorman_bar_blades': blades(False), 'guynorman_bar_blades_lit': blades(True)}
    for name, sheet in made.items():
        sheet.save(GUI / f'{name}.png')
        print('PASS:', GUI / f'{name}.png')
    if '--preview' in sys.argv:
        for y in range(frame.h):
            for x in range(frame.w):
                if made['guynorman_bar_blades'].opaque(x, y) and not frame.opaque(x, y):
                    frame.put(x, y, made['guynorman_bar_blades'].get(x, y))
        preview(frame, glow, (176, 114, 255), .62, Path(sys.argv[sys.argv.index('--preview') + 1]) / 'guynorman-bar.png')
