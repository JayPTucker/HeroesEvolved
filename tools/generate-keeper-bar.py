"""The lighthouse keeper's boss bar (client/KeeperBossBar): his pole, laid down. The crook is at one end and its iron foot at the other, what is
left of him burns in a slot along it, and the lamp hangs over the middle, dark: the game lights it as far as it is turned toward you.

    py -3 tools/generate-keeper-bar.py [--preview <folder>]

The lamp's middle and size are the bar's in Java too.
"""
import math
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from bar_canvas import CHANNEL, Canvas, mix, preview  # noqa: E402

GUI = Path(__file__).resolve().parent.parent / 'src/main/resources/assets/heroesevolved/textures/gui'
OUT, COPPER, DARK, LIGHT, GREEN = (24, 18, 18), (166, 108, 66), (92, 56, 40), (222, 164, 104), (92, 146, 126)
IRON, IRON_DARK, IRON_LIGHT, SLOT = (96, 100, 108), (52, 54, 62), (156, 162, 170), (10, 10, 14)
GLASS, GLASS_DARK, GLASS_LIGHT = (132, 170, 168), (64, 92, 98), (214, 236, 230)
LAMP = (128, 14, 11, 13)  # its middle, half its width at the belly, half its height
RNG = random.Random(19)


def metal(k, x):
    """k: 0 at the top of the round of it, 1 at the foot; green where rain has stood."""
    tone = mix(LIGHT, COPPER, k * 2) if k < .5 else mix(COPPER, DARK, k * 2 - 1)
    old = max(0, math.sin(x * .19 + 1) * math.sin(x * .071)) + .25 * RNG.random()
    return mix(tone, GREEN, .7 * min(1, old * (0.4 + k)))


def pole():
    c, glow = Canvas(), Canvas()
    x0, y0, w, h = CHANNEL
    top, low = y0 - 4, y0 + h + 3
    for x in range(14, 243):
        swell = 1 if x in (18, 19, 20, 60, 61, 104, 105, 106, 150, 151, 152, 195, 196, 236, 237, 238) else 0
        for y in range(top - swell, low + swell + 1):
            k = (y - top) / (low - top)
            c.put(x, y, metal(max(0, min(1, k)), x) if not swell else mix(IRON_LIGHT, IRON_DARK, k))
    # The crook: up, over, and back down to a curl.
    for i in range(121):
        t = i / 120
        a = math.pi / 2 + t * math.pi * 1.55
        r = 9.5 - 3.5 * max(0, t - .55)
        px, py = 14 + math.cos(a) * r * .95, 24.2 + math.sin(a) * r
        half = 3.4 - 1.5 * t
        for d in range(-4, 5):
            if abs(d) <= half:
                c.put(px + math.cos(a) * d, py + math.sin(a) * d, metal(.5 - d / 8, int(30 + i / 3)))
    # Its foot, iron, worn round on stone.
    for x in range(243, 253):
        half = 7 - .055 * (x - 243) ** 2
        for y in range(top - 1, low + 2):
            d = y - (y0 + h / 2 - .5)
            if abs(d) <= half:
                c.put(x, y, mix(IRON_LIGHT, IRON_DARK, .5 + d / 14))
    c.rect(x0 - 1, y0 - 1, x0 + w, y0 + h, DARK)
    c.rect(x0, y0, x0 + w - 1, y0 + h - 1, SLOT)
    for x in range(x0 - 1, x0 + w + 1):
        near = math.exp(-((x - LAMP[0]) / 52) ** 2)
        glow.glow(x, y0 - 1, 40 + 120 * near)
        glow.glow(x, y0 - 2, 90 * near)
        glow.glow(x, y0 + h, 34)
    lamp(c, glow)
    c.outline(OUT)
    return c, glow


def lamp(c, glow):
    cx, cy, rx, ry = LAMP
    for y in range(cy - ry, cy + ry + 1):
        k = (y - cy) / ry
        half = rx * (1 - .36 * k * k)
        for x in range(int(math.ceil(cx - half)), int(cx + half) + 1):
            u = (x - cx) / half
            # Cut in rings, as such a glass is, and in staves between the wires.
            ring = .5 + .5 * math.cos((y - cy) * 1.9)
            tone = mix(mix(GLASS_DARK, GLASS, .9 - abs(u) * .8), GLASS_LIGHT, .34 * ring * (1 - abs(u)) + (.4 if u < -.35 and u > -.6 and k < .2 else 0))
            c.put(x, y, tone)
        for u in (-1, -.5, .5, 1):
            c.put(cx + u * half, y, mix(COPPER, DARK, .3 + .35 * abs(u)))
        glow.glow(cx - half, y, 66)
        glow.glow(cx + half, y, 66)
    for y, wide in ((cy - ry, 8), (cy - 5, 10.4), (cy + 5, 10.4), (cy + ry, 8)):
        for x in range(int(cx - wide), int(cx + wide) + 1):
            c.put(x, y, mix(LIGHT, DARK, .25 + abs(x - cx) / wide * .6))
    for x in range(cx - 3, cx + 4):
        c.put(x, cy - ry - 1, mix(LIGHT, COPPER, abs(x - cx) / 3))


if __name__ == '__main__':
    frame, glow = pole()
    for name, sheet in {'keeper_bar': frame, 'keeper_bar_glow': glow}.items():
        sheet.save(GUI / f'{name}.png')
        print('PASS:', GUI / f'{name}.png')
    if '--preview' in sys.argv:
        preview(frame, glow, (255, 214, 120), .62, Path(sys.argv[sys.argv.index('--preview') + 1]) / 'keeper-bar.png')
