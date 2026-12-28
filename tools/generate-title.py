"""Paints what the 2.0 title screen is made of (client/TitleMenu, client/TitleSky, shaders/core/heroes_title).

    py -3 tools/generate-title.py [--sheet <file.png>]

Its Earth is a world of blocks the shape of a block, in two pictures of five faces side by side (the bottom is never seen),
one pixel a block:
  earth_land.png       what colour the block on top of each column is
  earth_form.png       red: how many blocks high the column stands (times 16); green: how bright its lamps are at night;
                       blue: how readily a cloud gathers over it
and the shadow under the name:
  wordmark_shadow.png  the letters of wordmark.png, spread and dark, for white letters to be read on an aurora

The land is worked out from where each column is on the cube, so it runs on over the edges without a seam. The order of
the faces and which way each lies has to match `column` in the shader. The same seed always paints the same world.
"""
import argparse
import pathlib

import numpy as np
from PIL import Image, ImageChops, ImageFilter

ROOT = pathlib.Path(__file__).resolve().parents[1]
OUT = ROOT / "src/main/resources/assets/heroesevolved/textures/gui/title"
SIZE = 128
SEED = 20
HIGHEST = 9

rng = np.random.default_rng(SEED)
LATTICE = rng.random((64, 64, 64))


def noise(p):
    """Smooth noise from 0 to 1 at points p (..., 3)."""
    base = np.floor(p).astype(int)
    f = p - base
    f = f * f * f * (f * (f * 6 - 15) + 10)
    total = 0
    for i in range(8):
        corner = [(i >> k) & 1 for k in range(3)]
        weight = 1
        for k in range(3):
            weight = weight * (f[..., k] if corner[k] else 1 - f[..., k])
        at = (base + corner) % 64
        total = total + weight * LATTICE[at[..., 0], at[..., 1], at[..., 2]]
    return total


def layers(p, count=5, gain=0.5):
    total, strength, whole = 0, 1.0, 0
    for i in range(count):
        total = total + strength * noise(p * 2 ** i + 17.3 * i)
        whole += strength
        strength *= gain
    return total / whole


def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def faces():
    """Where the middle of each column is on the cube, its half width 1: top, then the sides at +z, +x, -z, -x."""
    c = (np.arange(SIZE) + 0.5) / SIZE * 2 - 1
    u, v = np.meshgrid(c, c)            # u along a row, v down the picture
    one = np.ones_like(u)
    return [np.stack(face, -1) for face in (
        (u, one, v), (u, -v, one), (one, -v, u), (u, -v, -one), (-one, -v, u))]


def mix(a, b, k):
    return a + (b - a) * k[..., None]


def rgb(value):
    return np.array([value >> 16 & 255, value >> 8 & 255, value & 255], float)


def paint(p, index):
    sheer = np.random.default_rng(SEED * 100 + index)
    grain = sheer.random((SIZE, SIZE))
    warp = np.stack([layers(p * 1.7 + 40 + k * 9, 3) for k in range(3)], -1) - 0.5
    q = p + warp * 0.55
    ground = layers(q * 1.55 + 5.2, 6, 0.52)
    # A continent under each of the edges the camera sees most, open sea between them.
    ground = ground + 0.05 * (noise(p * 0.9 + 3.1) - 0.5) * 2
    ridge = 1 - np.abs(2 * layers(q * 2.6 + 21.7, 4) - 1)
    wet = layers(q * 2.2 + 61.0, 4)
    shore = 0.505
    land = ground > shore
    inland = smooth(shore, shore + 0.12, ground)

    # Cold at the top, warm toward the waist.
    y = p[..., 1]
    top = np.maximum(np.abs(p[..., 0]), np.abs(p[..., 2]))
    cold = np.where(y > 0.999, 1.25 - 0.55 * top, 0.70 * smooth(0.1, 1.0, y) - 0.12 * smooth(0.2, -0.8, y))
    cold = cold + (layers(p * 3.1 + 80, 3) - 0.5) * 0.34

    mountain = smooth(0.74, 0.96, ridge) * smooth(0.15, 0.7, inland)
    height = np.where(land, 1 + 1.6 * inland + 6.2 * mountain, 0)
    height = np.round(height + (grain - 0.5) * 0.5 * land * inland)

    deep = smooth(shore - 0.02, shore - 0.16, ground)
    colour = mix(np.broadcast_to(rgb(0x2F7FC2), p.shape), rgb(0x123A86), deep)
    ice = (~land) & (cold + (grain - 0.5) * 0.08 > 0.93)
    colour[ice] = rgb(0xCFE6F5)
    height[ice] = 1

    grass = mix(np.broadcast_to(rgb(0x6FAE3E), p.shape), rgb(0xA9B24C), smooth(0.55, 0.38, wet))
    kinds = [
        (np.ones_like(land), grass),
        (wet > 0.53, np.broadcast_to(rgb(0x3E7F2E), p.shape)),
        ((cold < 0.16) & (wet < 0.52), np.broadcast_to(rgb(0xDCC98A), p.shape)),
        ((cold < 0.12) & (wet < 0.43), np.broadcast_to(rgb(0xBF6B34), p.shape)),
        ((cold < 0.2) & (wet > 0.56), np.broadcast_to(rgb(0x2C7A22), p.shape)),
        ((cold > 0.5) & (wet > 0.45), np.broadcast_to(rgb(0x3B6B4B), p.shape)),
        (mountain > 0.42, np.broadcast_to(rgb(0x85878A), p.shape)),
        (cold + (grain - 0.5) * 0.14 > 0.74, np.broadcast_to(rgb(0xF2F7FA), p.shape)),
        ((mountain > 0.72) & (cold > 0.1), np.broadcast_to(rgb(0xF2F7FA), p.shape)),
        ((inland < 0.10) & (cold < 0.7), np.broadcast_to(rgb(0xE6D9A2), p.shape)),
    ]
    for where, what in kinds:
        colour = np.where((land & where)[..., None], what, colour)
    # Trees: single dark blocks standing one higher.
    woods = land & (mountain < 0.4) & (cold < 0.86) & (((wet > 0.53) | ((cold > 0.5) & (wet > 0.45))) & (grain > 0.52) | (wet > 0.42) & (grain > 0.93)) & (inland > 0.12)
    colour[woods] = np.where((cold[woods] > 0.5)[:, None], rgb(0x24503A), rgb(0x2C6424))
    height[woods] += 1
    shade = 1 + (sheer.random((SIZE, SIZE)) - 0.5) * np.where(land, 0.17, 0.07)
    colour = np.clip(colour * shade[..., None], 0, 255)
    height = np.clip(height, 0, HIGHEST)

    # Towns: on low ground near water, their lamps thinning out from the middle.
    lamps = np.zeros((SIZE, SIZE))
    settled = land & (mountain < 0.2) & (cold < 0.8) & (inland < 0.75)
    ys, xs = np.nonzero(settled)
    towns = []
    for pick in sheer.permutation(len(xs)):
        x, z = xs[pick], ys[pick]
        if all((x - a) ** 2 + (z - b) ** 2 > 90 for a, b in towns):
            towns.append((x, z))
        if len(towns) == 30:
            break
    gx, gz = np.meshgrid(np.arange(SIZE), np.arange(SIZE))
    for x, z in towns:
        reach = 1.2 + 3.0 * sheer.random() ** 2.5
        far = np.hypot(gx - x, gz - z) / reach
        lit = (sheer.random((SIZE, SIZE)) < 0.8 * np.exp(-far * far * 0.9)) & land
        lamps = np.maximum(lamps, lit * (0.35 + 0.65 * sheer.random((SIZE, SIZE))) * np.exp(-far * 0.35))
    # Roads, a lamp here and there, to the nearest town.
    for i, (x, z) in enumerate(towns):
        near = min((t for j, t in enumerate(towns) if j != i), key=lambda t: (t[0] - x) ** 2 + (t[1] - z) ** 2, default=None)
        if near is None or np.hypot(near[0] - x, near[1] - z) > 26:
            continue
        for k in np.linspace(0, 1, 40):
            a, b = int(round(x + (near[0] - x) * k)), int(round(z + (near[1] - z) * k))
            if land[b, a] and sheer.random() < 0.4:
                lamps[b, a] = max(lamps[b, a], 0.22)
    lamps[woods] *= 0.3

    # Clouds gather in squares of four blocks, as the game's do.
    coarse = p.reshape(SIZE // 4, 4, SIZE // 4, 4, 3).mean((1, 3))
    gather = 0.62 * layers(coarse * 2.1 + 120, 2) + 0.38 * layers(coarse * 7.3 + 57, 2)
    gather = smooth(0.34, 0.68, gather)
    cloud = gather.repeat(4, 0).repeat(4, 1)
    return colour, height, lamps, cloud


def shadow():
    """Each letter's own square (and the second word's strip) apart, so nothing of one shows in the next."""
    letters = Image.open(OUT / "wordmark.png").convert("RGBA").getchannel("A")
    out = Image.new("L", letters.size, 0)
    for box in [(i * 256, 0, i * 256 + 256, 256) for i in range(5)] + [(0, 256, 768, 384)]:
        part = letters.crop(box)
        near = part.filter(ImageFilter.MaxFilter(5)).filter(ImageFilter.GaussianBlur(5)).point(lambda v: min(255, int(v * 0.75)))
        wide = part.filter(ImageFilter.MaxFilter(9)).filter(ImageFilter.GaussianBlur(17)).point(lambda v: min(255, int(v * 1.3)))
        out.paste(ImageChops.screen(near, wide).point(lambda v: min(215, v)), box)
    dark = Image.merge("RGBA", [Image.new("L", letters.size, v) for v in (2, 7, 14)] + [out])
    dark.save(OUT / "wordmark_shadow.png")
    (OUT / "wordmark_shadow.png.mcmeta").write_text('{\n  "texture": { "blur": true }\n}\n', encoding="utf-8", newline="\n")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--sheet", help="also write both pictures large, one above the other, to look at")
    args = parser.parse_args()
    land = np.zeros((SIZE, SIZE * 5, 3), np.uint8)
    form = np.zeros((SIZE, SIZE * 5, 3), np.uint8)
    for i, p in enumerate(faces()):
        colour, height, lamps, cloud = paint(p, i)
        at = slice(i * SIZE, (i + 1) * SIZE)
        land[:, at] = colour
        form[:, at, 0] = height * 16
        form[:, at, 1] = np.clip(lamps * 255, 0, 255)
        form[:, at, 2] = np.clip(cloud * 255, 0, 255)
    Image.fromarray(land).save(OUT / "earth_land.png")
    Image.fromarray(form).save(OUT / "earth_form.png")
    shadow()
    if args.sheet:
        both = np.concatenate([land, form])
        Image.fromarray(both).resize((SIZE * 15, SIZE * 6), Image.NEAREST).save(args.sheet)


if __name__ == "__main__":
    main()
