"""Draws the Bureau of Meridian Survey's art: its emblem, the relay's trace and Noonday's plate of the sun, as paintings. All
original. Its guards are tools/generate-townspeople.py's.

    py -3 tools/generate-outpost-art.py

Paintings are 16 pixels a block, as the mod's others are; each also gets its painting_variant file.
"""
import json
import math
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
TEX = ROOT / 'src/main/resources/assets/heroesevolved/textures'
VARIANTS = ROOT / 'src/main/resources/data/heroesevolved/painting_variant'
ORANGE, DEEP, PAPER, INK, SLATE = (224, 97, 14), (150, 56, 8), (226, 219, 198), (40, 38, 42), (52, 55, 62)


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def grain(image, amount, seed):
    """A little unevenness, so flat areas don't read as plastic."""
    rng, px = random.Random(seed), image.load()
    for y in range(image.height):
        for x in range(image.width):
            r, g, b, a = px[x, y]
            if a:
                d = rng.randint(-amount, amount)
                px[x, y] = (max(0, min(255, r + d)), max(0, min(255, g + d)), max(0, min(255, b + d)), a)


def painting(name, w, h, image):
    image.save(TEX / 'painting' / f'{name}.png')
    (VARIANTS / f'{name}.json').write_text(json.dumps({'asset_id': f'heroesevolved:{name}', 'width': w, 'height': h}, indent=2) + '\n', encoding='utf-8', newline='\n')
    print('painted', name, image.size)


def curve(t):
    """The sun's output over the months, 0 to 1: a flat, uneasy line that starts to climb and does not stop."""
    return .1 + .035 * math.sin(t * 31) + .03 * math.sin(t * 57 + 1) + .85 * max(0, (t - .42) / .58) ** 2.7


def trace():
    """A strip-chart printout pinned to the wall: fine ruled paper, sprocket holes, a line that climbs off the top, the last peak ringed by hand."""
    w, h = 48, 32
    im = Image.new('RGBA', (w, h), PAPER + (255,))
    px = im.load()
    for x in range(w):
        for y in range(h):
            if x % 6 == 0 or y % 6 == 2:
                px[x, y] = mix(PAPER, (150, 176, 168), .45) + (255,)
            if y in (0, 1, h - 2, h - 1):
                px[x, y] = mix(PAPER, INK, .12) + (255,)
            if y in (1, h - 2) and x % 4 == 1:
                px[x, y] = INK + (255,)
    last = None
    for x in range(1, w - 1):
        y = round((h - 5) - curve(x / (w - 2)) * (h - 9))
        for yy in range(min(y, last if last is not None else y), max(y, last if last is not None else y) + 1):
            if 2 <= yy < h - 2:
                px[x, yy] = (DEEP if x < 30 else ORANGE) + (255,)
        last = y
    for a in range(0, 360, 12):           # ringed, twice, in a hurry
        for r, off in ((5.2, 0), (6, 1)):
            x, y = round(41 + off + r * math.cos(math.radians(a)) * .8), round(9 + r * math.sin(math.radians(a)))
            if 0 <= x < w and 2 <= y < h - 2:
                px[x, y] = INK + (255,)
    for i, c in enumerate('1101011'):      # a note in the margin, too small to read from here
        if c == '1':
            px[24 + i * 2, 5] = INK + (255,); px[25 + i * 2, 5 + i % 2] = INK + (255,)
    for x in (2, w - 3):                   # tape
        for y in (0, 1, 2, 3):
            px[x, y] = (190, 178, 120, 255); px[x - 1 if x > 5 else x + 1, y] = (196, 186, 132, 255)
    grain(im, 4, 7)
    painting('relay_trace', 3, 2, im)


def plate():
    """A photograph of the sun through Noonday's glass, two metres across: the disc, its darker edge, and the wound in it."""
    s = 48
    im = Image.new('RGBA', (s, s), (18, 17, 20, 255))
    px, rng = im.load(), random.Random(12)
    c, r = 23.5, 19
    for x in range(s):
        for y in range(s):
            d = math.hypot(x - c, y - c)
            if d <= r:
                limb = math.sqrt(max(0, 1 - (d / r) ** 2))
                spot = .5 + .5 * math.sin(x * .9 + 2 * math.sin(y * .5)) * math.sin(y * 1.1)
                px[x, y] = mix((196, 66, 10), (255, 214, 118), min(1, .25 + .7 * limb + .08 * spot)) + (255,)
            elif d <= r + 2:
                px[x, y] = mix((18, 17, 20), ORANGE, (r + 2 - d) / 2 * .5) + (255,)
    # The wound, as it hangs in the sky (render/StruckSun): a corner blown clean out, the crust round the hole charred and
    # broken with the fire showing between its plates, a white-hot heart, cracks forking on across the face, pieces adrift.
    hx, hy, reach = c - .55 * r, c - .52 * r, .60 * r
    seeds = [(hx + rng.uniform(-1.5, 1.5) * reach, hy + rng.uniform(-1.5, 1.5) * reach) for _ in range(34)]
    for x in range(s):
        for y in range(s):
            d = math.hypot(x - hx, y - hy) / reach
            if d > 1.5 or math.hypot(x - c, y - c) > r + 1:
                continue
            near = sorted(math.hypot(x - a, y - b) for a, b in seeds)
            seam = near[1] - near[0]                        # nought between two plates
            char = min(1, max(0, (1.45 - d) / .5))
            fire = mix((255, 236, 176), (224, 84, 14), min(1, d / 1.2))
            if d < .34 or (d < .62 and near[0] > 2.6):
                px[x, y] = mix((255, 253, 240), (255, 196, 92), min(1, d / .5)) + (255,)
            elif seam < 1.1:
                px[x, y] = mix(px[x, y][:3], fire, min(1, char * 1.4)) + (255,)
            else:
                px[x, y] = mix(px[x, y][:3], (46, 18, 14) if d < 1.05 else (112, 38, 12), char) + (255,)
            # Blown away past the edge: the dark behind it.
            if (hx - x) + (hy - y) > reach * .72 and near[0] > 1.5:
                px[x, y] = (18, 17, 20, 255)
    cracks = [(turn * math.tau, hx + math.cos(turn * math.tau) * reach, hy + math.sin(turn * math.tau) * reach, length)
              for turn, length in ((.99, 13), (.07, 16), (.145, 20), (.22, 14))]
    while cracks:
        way, x, y, length = cracks.pop()
        a = way
        for i in range(length):
            a += rng.uniform(-.75, .75) + (way - a) * .35
            x += math.cos(a); y += math.sin(a)
            if math.hypot(x - c, y - c) >= r - 1:
                break
            px[round(x), round(y)] = mix((255, 250, 226), (150, 46, 10), i / length) + (255,)
            if length > 9 and i == length // 2:
                cracks.append((way + rng.choice((-.8, .8)), x, y, length // 2))
    for x, y, big in ((8, 8, 2), (4, 12, 1), (12, 4, 1), (5, 5, 1), (15, 6, 1), (7, 14, 1)):
        for k in range(big * big):
            px[x + k % big, y + k // big] = ((255, 188, 88) if k == big * big - 1 else (96, 36, 14)) + (255,)
    for x in range(4, 44):                 # the plate's frame, and the ticks of its scale
        for y in (1, s - 2):
            px[x, y] = (210, 204, 190, 255) if x % 4 == 0 else (60, 58, 62, 255)
    for i in (0, s - 1):
        for k in range(s):
            px[i, k] = px[k, i] = (70, 68, 74, 255)
    grain(im, 3, 3)
    painting('noonday_plate', 3, 3, im)


def emblem_at(px, cx, cy, r, ring, line, thick=None):
    """The sun cut by the meridian: a ring, and an upright line through it that runs a little past."""
    thick = thick or max(1, r * .28)
    for x in range(int(cx - r - 2), int(cx + r + 3)):
        for y in range(int(cy - r * 1.4 - 1), int(cy + r * 1.4 + 2)):
            d = math.hypot(x - cx, y - cy)
            half = max(.5, r * .1)
            if abs(x - cx) <= half and abs(y - cy) <= r * 1.35:
                px[x, y] = line + (255,)
            elif abs(x - cx) <= half + max(1, r * .1) and abs(y - cy) <= r * 1.35:
                pass
            elif r - thick <= d <= r:
                px[x, y] = ring + (255,)


def seal():
    """The Bureau's seal for its lobby: the emblem on slate, a pale border, a row of illegible lettering under it."""
    s = 48
    im = Image.new('RGBA', (s, s), SLATE + (255,))
    px = im.load()
    for i in range(s):
        for k in (0, s - 1):
            px[i, k] = px[k, i] = (30, 32, 36, 255)
        for k in (2, s - 3):
            if 2 <= i <= s - 3:
                px[i, k] = px[k, i] = (190, 192, 190, 255)
    emblem_at(px, 23.5, 21.5, 13, ORANGE, (236, 236, 230))
    grain(im, 2, 5)
    painting('meridian_seal', 3, 3, im)


if __name__ == '__main__':
    trace()
    plate()
    seal()
