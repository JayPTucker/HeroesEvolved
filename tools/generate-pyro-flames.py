"""Bake Pyrokinesis's animated pixel flames (Trello #286): original art, drawn here from a heat field.

Every Pyro flame is drawn from these frames: the set pieces' sprite sheet (PyroArt.flame, its fireballs, walls, jets,
breath and fists) and the particle frames Pyro's older effects and fire-wielding gifted mobs spit. Two palettes, ember
and blue, each with two tongue shapes of eight frames that loop, plus a row of embers. The look: pixel-art tongues with
crisp colour bands, dark red at the rim, orange, gold, and a white-gold core, rising and breaking at the tip.

Run with Python and Pillow: py -3 tools/generate-pyro-flames.py [--check]
"""
import argparse
import io
import json
import math
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/heroesevolved"
SHEET = ASSETS / "textures/effects/pyro_flames.png"
PARTICLE_TEXTURES = ASSETS / "textures/particle"
PARTICLE_JSON = ASSETS / "particles"

W, H = 16, 24          # one tongue frame, in pixels
FRAMES = 8             # frames in a loop
SHAPES = 2             # tongue shapes per palette
EMBER = 8              # one ember cell
PUFF = 24              # one frame of smoke: a puff's whole life across a row, not a loop
SMOKE = ASSETS / "textures/effects/pyro_smoke.png"
SOOT = [(0x14, 0x10, 0x0E), (0x21, 0x1B, 0x18), (0x31, 0x29, 0x25), (0x45, 0x3B, 0x35)]
SMOULDER = [(0xC2, 0x3E, 0x12), (0x7E, 0x2A, 0x12), (0x4A, 0x20, 0x14)]

# rim, body, gold, core: the palettes PyroArt's Fire records name, with a white-hot core added.
PALETTES = {
    "ember": [(0xA3, 0x28, 0x13), (0xF7, 0x6A, 0x13), (0xFF, 0xBE, 0x42), (0xFF, 0xF4, 0xD0)],
    "blue": [(0x38, 0x40, 0x9E), (0x44, 0x7E, 0xF4), (0x74, 0xCC, 0xF3), (0xE8, 0xF9, 0xFF)],
}
BANDS = (.14, .34, .62, .92)  # heat at which each colour starts


def periodic_noise(seed, cells_x, cells_y):
    """Smooth value noise that wraps vertically with period 1, so a frame scrolled by a whole period is the same."""
    rnd = random.Random(seed)
    grid = [[rnd.random() for _ in range(cells_x + 1)] for _ in range(cells_y)]

    def at(x, y):
        # x in [0, 1], y in [0, 1) wrapping.
        gx, gy = x * cells_x, (y % 1.0) * cells_y
        x0, y0 = int(math.floor(gx)), int(math.floor(gy))
        fx, fy = gx - x0, gy - y0
        sx, sy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
        x0 = max(0, min(cells_x - 1, x0))
        a, b = grid[y0 % cells_y][x0], grid[y0 % cells_y][x0 + 1]
        c, d = grid[(y0 + 1) % cells_y][x0], grid[(y0 + 1) % cells_y][x0 + 1]
        return (a + (b - a) * sx) * (1 - sy) + (c + (d - c) * sx) * sy
    return at


def tongue(shape, frame, palette):
    image = Image.new("RGBA", (W, H))
    px = image.load()
    coarse = periodic_noise(101 + shape * 17, 4, 3)
    fine = periodic_noise(202 + shape * 31, 8, 6)
    loop = frame / FRAMES
    for y in range(H):
        up = (H - 1 - y) / (H - 1)          # 0 at the base, 1 at the top
        sway = (1.1 + .6 * shape) * math.sin(2 * math.pi * loop + up * (3.2 + shape) + shape * 1.3) * up ** 1.3
        centre = (W - 1) / 2 + sway
        # Widest a little above the base, pointed at the top.
        half = 7.6 * (1 - up ** (1.1 + .3 * shape)) * (.62 + .38 * math.sin(math.pi * min(1, up * 3.2 + .16)))
        # A rounded foot, so a single tongue doesn't end in a flat line.
        half *= math.sqrt(min(1.0, (up + .06) * 4.5))
        for x in range(W):
            across = abs(x - centre) / max(half, .01)
            shape_heat = max(0.0, 1 - across ** 1.6) * (1 - up ** 2.2 * .55)
            # The field rises through the flame: sample lower each frame, a whole period over the loop.
            v = up * .55 - loop
            n = .6 * coarse(x / (W - 1), v) + .4 * fine(x / (W - 1), v * 1.7)
            # Ragged: the field bites deep into the upper half, splitting the tip into licks.
            bite = (n - .38) * (.75 + 1.1 * up)
            # Cool spots bite into the flame; hot spots only brighten it, never light the air beside it.
            heat = shape_heat * (1.18 - .08 * up) - (bite if bite > 0 else bite * min(1.0, shape_heat * 2.5))
            # A small white heart low in the middle.
            heat += .22 * max(0.0, 1 - across * 2.2) * max(0.0, 1 - up * 2.6)
            band = sum(heat >= b for b in BANDS)
            if band:
                px[x, y] = (*palette[band - 1], 255)
    return image


def ember(frame, palette):
    """A spark: a hot pixel with a glowing cross that winks as the loop runs."""
    image = Image.new("RGBA", (EMBER, EMBER))
    px = image.load()
    c = EMBER // 2 - 1
    bright = frame % 4
    if bright < 3:
        px[c, c] = (*palette[3], 255)
        px[c + 1, c] = (*palette[2], 255)
        px[c, c + 1] = (*palette[2], 255)
        px[c + 1, c + 1] = (*palette[2 if bright == 0 else 1], 255)
    if bright == 0:
        for dx, dy in ((-1, 0), (2, 1), (1, -1), (0, 2)):
            px[c + dx, c + dy] = (*palette[1], 255)
    if bright == 3:
        px[c, c] = (*palette[2], 255)
        px[c + 1, c + 1] = (*palette[0], 255)
    return image


def puff(shape, frame):
    """Soot, torn: a round puff of black smoke that is eaten into holes as it goes, the first of them still red at the edge."""
    image = Image.new("RGBA", (PUFF, PUFF))
    px = image.load()
    coarse, fine = periodic_noise(311 + shape * 13, 4, 4), periodic_noise(419 + shape * 29, 9, 9)
    age = frame / (FRAMES - 1)
    middle, turn = (PUFF - 1) / 2, age * .5
    lobes = [(random.Random(shape * 7 + i).uniform(-.42, .42), random.Random(shape * 11 + i + 50).uniform(-.42, .42)) for i in range(5)]
    for y in range(PUFF):
        for x in range(PUFF):
            u, v = (x - middle) / middle, (y - middle) / middle
            # Several round heads run together, so the outline is a cloud's and not a ball's.
            body = max(1 - math.hypot(u - a, v - b) / (.52 + .07 * age) for a, b in lobes)
            n = .55 * coarse((u + 1) / 2, (v + 1) / 2 + turn) + .45 * fine((u + 1) / 2, (v + 1) / 2 + turn)
            left = body * 1.5 + .22 - max(0, n - .62 + .55 * age) * 2.6 - age * .3
            if left <= 0 or body <= 0:
                continue
            # Lit from above, a little; darkest underneath.
            light = .45 * n + .5 * body - .32 * v
            tone = SOOT[min(3, max(0, int(light * 4.2)))]
            if frame < 3 and left < .16 and body > .18:
                tone = SMOULDER[frame]
            px[x, y] = (*tone, 255)
    return image


def png(image):
    out = io.BytesIO()
    image.save(out, format="PNG", optimize=True)
    return out.getvalue()


def build():
    """Every file this generator owns, path -> bytes."""
    files = {}
    sheet = Image.new("RGBA", (FRAMES * W, 128))
    names = list(PALETTES)
    for p, name in enumerate(names):
        palette = PALETTES[name]
        for shape in range(SHAPES):
            for frame in range(FRAMES):
                picture = tongue(shape, frame, palette)
                sheet.paste(picture, (frame * W, (p * SHAPES + shape) * H))
                if shape == 0:
                    # A particle is a square card: the tongue stands centred in a 24 by 24 frame.
                    square = Image.new("RGBA", (H, H))
                    square.paste(picture, ((H - W) // 2, 0))
                    suffix = "" if name == "ember" else "_blue"
                    files[PARTICLE_TEXTURES / f"pyro_flame{suffix}_{frame}.png"] = png(square)
        for frame in range(FRAMES):
            sheet.paste(ember(frame, palette), (frame * EMBER, len(names) * SHAPES * H + p * EMBER))
    files[SHEET] = png(sheet)
    smoke = Image.new("RGBA", (FRAMES * PUFF, SHAPES * PUFF))
    for shape in range(SHAPES):
        for frame in range(FRAMES):
            smoke.paste(puff(shape, frame), (frame * PUFF, shape * PUFF))
    files[SMOKE] = png(smoke)
    for name in names:
        suffix = "" if name == "ember" else "_blue"
        textures = [f"heroesevolved:pyro_flame{suffix}_{f}" for f in range(FRAMES)]
        files[PARTICLE_JSON / f"pyro_flame{suffix}.json"] = (json.dumps({"textures": textures}, indent=2) + "\n").encode()
    return files


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="verify the checked-in files")
    options = parser.parse_args()
    files = build()
    stale = []
    for path, data in files.items():
        if options.check:
            if not path.exists():
                stale.append(path)
            elif path.suffix == ".png":
                with Image.open(path) as have, Image.open(io.BytesIO(data)) as want:
                    if have.convert("RGBA").tobytes() != want.convert("RGBA").tobytes():
                        stale.append(path)
            elif path.read_bytes() != data:
                stale.append(path)
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(data)
    if stale:
        raise SystemExit("Pyro flames need regeneration: " + ", ".join(str(p.relative_to(ROOT)) for p in stale))
    print(f"{'Verified' if options.check else 'Wrote'} {len(files)} Pyro flame files")


if __name__ == "__main__":
    main()
