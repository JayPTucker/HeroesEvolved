"""The Signalman's boss bar (client/SignalmanBossBar): his arm, straight out: red enamel with a cream band and a fishtail, on its iron pin. What is
left of him burns in a slot along it, and over the middle hang the two glasses of the lamp, dark: the game lights the one his arm has before it.

    python3 tools/generate-signalman-bar.py [--preview <folder>]

The glasses' middles and size are the bar's in Java too.
"""
import math
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from bar_canvas import CHANNEL, Canvas, mix, preview  # noqa: E402

GUI = Path(__file__).resolve().parent.parent / 'src/main/resources/assets/heroesevolved/textures/gui'
OUT, ENAMEL, ENAMEL_DARK, ENAMEL_LIGHT = (20, 14, 16), (188, 58, 40), (112, 28, 26), (232, 112, 84)
CREAM, CREAM_DARK, RUST = (236, 222, 188), (172, 152, 118), (112, 62, 36)
IRON, IRON_DARK, IRON_LIGHT, SLOT = (78, 84, 94), (38, 42, 50), (142, 150, 162), (10, 9, 13)
BRASS, BRASS_DARK, BRASS_LIGHT = (190, 146, 76), (112, 78, 40), (238, 204, 132)
RED_GLASS, TEAL_GLASS = (92, 26, 26), (22, 74, 74)
GLASSES, R = ((114, 13), (142, 13)), 9  # their middles, and half their width
RNG = random.Random(914)


def arm():
    c, glow = Canvas(), Canvas()
    x0, y0, w, h = CHANNEL
    top, low = y0 - 6, y0 + h + 4
    chips = [(RNG.randrange(30, 244), RNG.choice((top, top + 1, low - 1, low)), RNG.randrange(1, 4)) for _ in range(26)]
    for x in range(20, 251):
        # The end of it is cut like a fish's tail.
        bite = max(0, (x - 242)) * .95
        for y in range(top, low + 1):
            if abs(y - (top + low) / 2) < bite:
                continue
            k = (y - top) / (low - top)
            band = 212 <= x <= 223
            tone = (CREAM, CREAM_DARK) if band else (ENAMEL, ENAMEL_DARK)
            col = mix(CREAM if band else ENAMEL_LIGHT, tone[0], k * 4) if k < .25 else mix(tone[0], tone[1], (k - .25) / .75)
            c.put(x, y, mix(col, (0, 0, 0), .05 * RNG.random()))
    for cx, cy, r in chips:
        for x in range(cx - r, cx + r + 1):
            for y in range(cy - 1, cy + 2):
                if top <= y <= low and abs(x - cx) + 2 * abs(y - cy) <= r and x < 240:
                    c.put(x, y, mix(RUST, IRON_DARK, RNG.random() * .6))
    # Two flat irons along it hold the board, and a bolt every so often.
    for y in (top + 2, low - 2):
        for x in range(12, 208):
            c.put(x, y, mix(IRON_LIGHT, IRON, .5) if y < y0 else IRON_DARK)
    for x in range(34, 206, 24):
        for y in (top + 2, low - 2):
            c.put(x, y, BRASS_LIGHT)
            c.put(x + 1, y, BRASS_DARK)
    # The pin it turns on, and the casting round that.
    px, py = 13, (top + low) / 2
    for y in range(int(py) - 13, int(py) + 14):
        for x in range(1, 27):
            d = math.hypot(x - px, y - py)
            if d <= 11.4:
                k = .5 + (x - px + y - py) / 30
                col = mix(IRON_LIGHT, IRON_DARK, max(0, min(1, k))) if d > 6.2 else mix(BRASS_LIGHT, BRASS_DARK, max(0, min(1, .5 + (x - px + y - py) / 14)))
                if 5.6 < d < 6.9:
                    col = IRON_DARK
                c.put(x, y, OUT if d < 1.5 else col)
    c.rect(x0 - 1, y0 - 1, x0 + w, y0 + h, IRON_DARK)
    c.rect(x0, y0, x0 + w - 1, y0 + h - 1, SLOT)
    for x in range(x0 - 1, x0 + w + 1):
        near = math.exp(-((x - 128) / 46) ** 2)
        glow.glow(x, y0 - 1, 40 + 130 * near)
        glow.glow(x, y0 - 2, 90 * near)
        glow.glow(x, y0 + h, 34)
    glasses(c, glow, top)
    c.outline(OUT)
    return c, glow


def glasses(c, glow, top):
    """The frame the two of them hang in: up off the arm on a stalk, brass round each, and wire over the glass."""
    for y in range(20, top):
        for x in range(125, 132):
            c.put(x, y, mix(IRON_LIGHT, IRON_DARK, (x - 125) / 6))
    for x in range(GLASSES[0][0], GLASSES[1][0] + 1):
        for y in range(11, 16):
            c.put(x, y, mix(BRASS, BRASS_DARK, (y - 11) / 4))
    for (cx, cy), tint in zip(GLASSES, (RED_GLASS, TEAL_GLASS)):
        for y in range(cy - R - 3, cy + R + 4):
            for x in range(cx - R - 3, cx + R + 4):
                d = math.hypot(x - cx, y - cy)
                if d <= R + .4:
                    shine = max(0, 1 - math.hypot(x - cx + 3, y - cy + 4) / 4.5)
                    c.put(x, y, mix(mix(tint, (8, 8, 12), .5 * d / R), (232, 236, 236), .55 * shine))
                elif d <= R + 2.7:
                    k = .5 + (x - cx + y - cy) / (2.6 * R)
                    c.put(x, y, mix(BRASS_LIGHT, BRASS_DARK, max(0, min(1, k))))
                if R + .2 < d <= R + 1.2:
                    glow.glow(x, y, 58)


if __name__ == '__main__':
    frame, glow = arm()
    for name, sheet in {'signalman_bar': frame, 'signalman_bar_glow': glow}.items():
        sheet.save(GUI / f'{name}.png')
        print('PASS:', GUI / f'{name}.png')
    if '--preview' in sys.argv:
        preview(frame, glow, (255, 90, 60), .62, Path(sys.argv[sys.argv.index('--preview') + 1]) / 'signalman-bar.png')
