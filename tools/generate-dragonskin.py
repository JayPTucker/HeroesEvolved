"""What Sylar wears of the Dragon in the End (entity/client/Dragonskin): its hide, its bone and the skin of its wings.

    py -3 tools/generate-dragonskin.py

Writes textures/entity/dragonskin.png (64 x 64) and dragonskin_glow.png, the light in its cracks, laid out alike:
  left half, top     hide: small overlapping scales, near black with a violet sheen (repeats both ways)
  right half, top    bone: dark at the root (v 0) to pale at the tip
  bottom half        the wing's skin: v from the bone it hangs from to its torn edge; veins run down it
"""
import math
import random
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parent.parent / 'src/main/resources/assets/heroesevolved/textures/entity'
rng = random.Random(77)


def mix(a, b, k):
    k = max(0.0, min(1.0, k))
    return tuple(a[i] + (b[i] - a[i]) * k for i in range(3))


def put(im, x, y, c, a=255):
    im.putpixel((x, y), tuple(max(0, min(255, round(v))) for v in c) + (a,))


hide, glow = Image.new('RGBA', (64, 64)), Image.new('RGBA', (64, 64), (0, 0, 0, 255))

# ---- hide: rows of scales four wide and four deep, each row shifted half a scale
DARK, MID, SHEEN = (16, 12, 24), (38, 30, 56), (92, 78, 128)
tone = [[rng.random() for _ in range(8)] for _ in range(8)]
for y in range(32):
    for x in range(32):
        row = y // 4
        sx, sy = (x + (2 if row % 2 else 0)) % 32, y % 4
        cx, col = sx % 4, sx // 4
        t = tone[row % 8][col % 8]
        c = mix(DARK, MID, 0.35 + 0.5 * t - 0.16 * sy)
        # A rounded scale: lit along its top, its point hanging over the one below.
        if sy == 0 and cx in (1, 2) and t > 0.45:
            c = mix(c, SHEEN, 0.9 * (t - 0.3))
        if cx == 0 and sy != 1 or sy == 3 and cx != 2:
            c = mix(c, (7, 5, 12), 0.7)
        put(hide, x, y, c)

# Its cracks: a few long jagged ones that meet, wrapping both ways, white at the heart and violet beside it.
HOT, WARM, FAINT = (238, 220, 255), (178, 110, 255), (74, 34, 128)
heat = [[0.0] * 32 for _ in range(32)]


def crack(x, y, way, length, width):
    for step in range(length):
        # It wanders, but keeps going the way it set out; it is thin, and swells here and there.
        angle = way + rng.uniform(-0.9, 0.9)
        now = width * (0.72 + 0.28 * math.sin(step * 0.55 + way * 5))
        x += math.cos(angle)
        y += math.sin(angle)
        for dy in range(-2, 3):
            for dx in range(-2, 3):
                d = math.hypot(dx, dy)
                heat[int(y + dy) % 32][int(x + dx) % 32] = max(heat[int(y + dy) % 32][int(x + dx) % 32], now - 0.72 * d)
        if length > 20 and rng.random() < 0.12:
            crack(x, y, way + rng.choice((-1, 1)) * rng.uniform(0.7, 1.3), length // 3, width * 0.8)


crack(6, 0, math.pi / 2, 34, 1.0)
crack(20, 6, math.pi / 2 + 0.25, 30, 0.85)
crack(0, 22, 0.15, 26, 0.75)
for y in range(32):
    for x in range(32):
        h = heat[y][x]
        c = mix((0, 0, 0), FAINT, h / 0.35) if h < 0.35 else mix(FAINT, WARM, (h - 0.35) / 0.35) if h < 0.7 else mix(WARM, HOT, (h - 0.7) / 0.3)
        put(glow, x, y, c)

# ---- bone: long grain, ringed near the root, pale at the point
ROOT, HORN, PALE = (44, 34, 58), (126, 110, 138), (232, 224, 232)
grain = [rng.uniform(-0.12, 0.12) for _ in range(32)]
for y in range(32):
    k = y / 31
    for x in range(32):
        c = mix(ROOT, HORN, k * 1.9) if k < 0.53 else mix(HORN, PALE, (k - 0.53) / 0.4)
        c = mix(c, (20, 14, 30) if grain[x] < 0 else (250, 246, 252), abs(grain[x]))
        if k < 0.6 and y % 5 == 0:
            c = mix(c, (14, 10, 22), 0.5)
        put(hide, 32 + x, y, c)
        put(glow, 32 + x, y, mix(FAINT, (0, 0, 0), k * 4))

# ---- the wing's skin
SKIN, THIN = (30, 20, 44), (84, 50, 104)
veins = [(8 + 16 * i + rng.uniform(-2, 2), rng.uniform(-0.10, 0.10), rng.uniform(0, 6)) for i in range(4)]
for y in range(32):
    k = y / 31
    for x in range(64):
        c = mix(SKIN, THIN, 0.15 + 0.6 * k + 0.18 * math.sin(x * 0.7 + y * 0.3) * math.sin(y * 0.41 + x * 0.13))
        v = 0.0
        for at, lean, wave in veins:
            d = abs(x - (at + lean * y + 1.5 * math.sin(y * 0.35 + wave)))
            v = max(v, 1.0 - d / 1.3)
            # Each forks twice on its way down.
            for fork, side in ((9, 1), (17, -1)):
                if y > fork:
                    d = abs(x - (at + lean * y + 1.5 * math.sin(y * 0.35 + wave) + side * (y - fork) * 0.42))
                    v = max(v, 0.75 - d / 1.2)
        v = max(0.0, v)
        c = mix(c, (12, 7, 20), v * 0.75)
        put(hide, x, 32 + y, c)
        g = v * (0.95 - 0.55 * k)
        put(glow, x, 32 + y, mix((0, 0, 0), WARM if g > 0.55 else FAINT, g))
# Torn along its edge, and holed.
for x in range(64):
    deep = 1.2 + 1.6 * abs(math.sin(x * 0.61)) + rng.random() * 1.4
    for y in range(int(deep)):
        hide.putpixel((x, 63 - y), (0, 0, 0, 0))
        glow.putpixel((x, 63 - y), (0, 0, 0, 255))
for hx, hy, r in ((12, 52, 1.6), (30, 47, 1.2), (46, 54, 1.9), (57, 45, 1.1)):
    for y in range(32, 64):
        for x in range(64):
            if math.hypot(x - hx, (y - hy) * 0.7) < r:
                hide.putpixel((x, y), (0, 0, 0, 0))
                glow.putpixel((x, y), (0, 0, 0, 255))

hide.save(OUT / 'dragonskin.png', optimize=True)
glow.save(OUT / 'dragonskin_glow.png', optimize=True)
print('dragonskin.png, dragonskin_glow.png')
