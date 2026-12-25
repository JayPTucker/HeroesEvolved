"""Ore overlays: the ore's own pixels on a see-through 16x16 tile, drawn over Minecraft's stone or deepslate.

Imported by the generators that make ores (generate-helixite-textures.py, generate-suit-textures.py). The block model
(models/block/<ore>.json) puts the overlay as a second cube over the vanilla texture by reference, so an ore always
matches the stone round it, under any resource pack, and no vanilla pixel is copied (Trello #246: "not blending well
with stone/deepslate and the ore textures are basic").

How a lump is drawn, the way ores read in game: each lump is a small mask; its pixels lit from the top left (the light
tone where the edge above or to the left is open), shadowed bottom right, a glint or two, and a dark crevice along its
lower and right edges so it sits *in* the rock rather than on it. Crevices must be opaque (block cutout has no
half-transparency), so each host gives its own crevice grey.
"""
import random

T = [0, 0, 0, 0]

# Lump masks ('#' is ore). Small and irregular, like ore in rock; no two in a tile need be the same.
SHAPES = {
    "blob": [".##", "###", "##."],
    "wide": [".##.", "####", ".##."],
    "slant": ["..#", ".##", "##."],
    "cross": [".#.", "###", ".#."],
    "chunk": ["##.", "###", ".##"],
    "pair": ["##", "##"],
    "bar": ["###", "##."],
    "dot": ["#"],
    "tick": ["#", "#"],
}

# The crevice round a lump, per host (vanilla stone runs about 105 to 145, deepslate about 45 to 90).
CREVICE = {"stone": (88, 88, 90), "deepslate": (34, 34, 40), "sand": (186, 170, 122), "netherrack": (66, 24, 24)}


def overlay(lumps, palette, host, seed, accent=None, accent_chance=0.0):
    """
    A 16x16 RGBA tile. {@code lumps}: (x, y, shape) for each lump's top-left corner. {@code palette}: four tones,
    darkest first (shadow, body, lit, glint). {@code accent}: an occasional colour inside a lump (Helixite's violet).
    """
    rng = random.Random(seed)
    px = [[list(T) for _ in range(16)] for _ in range(16)]
    crevice = [*CREVICE[host], 255]
    for x0, y0, shape in lumps:
        mask = SHAPES[shape]
        h, w = len(mask), len(mask[0])

        def inside(dx, dy):
            return 0 <= dy < h and 0 <= dx < w and mask[dy][dx] == "#"

        # The crevice first, so the lump's own pixels cover any overlap.
        for dy in range(-1, h + 1):
            for dx in range(-1, w + 1):
                if inside(dx, dy):
                    continue
                if inside(dx - 1, dy) or inside(dx, dy - 1) or inside(dx - 1, dy - 1):
                    x, y = x0 + dx, y0 + dy
                    if 0 <= x < 16 and 0 <= y < 16 and px[y][x][3] == 0:
                        px[y][x] = list(crevice)
        lit = []
        for dy in range(h):
            for dx in range(w):
                if not inside(dx, dy):
                    continue
                x, y = x0 + dx, y0 + dy
                if not (0 <= x < 16 and 0 <= y < 16):
                    continue
                top_left = not inside(dx, dy - 1) or not inside(dx - 1, dy)
                bottom_right = not inside(dx, dy + 1) or not inside(dx + 1, dy)
                tone = 2 if top_left and not bottom_right else 0 if bottom_right and not top_left else 1
                colour = palette[tone]
                if accent is not None and tone == 1 and rng.random() < accent_chance:
                    colour = accent
                px[y][x] = [*colour, 255]
                if tone == 2:
                    lit.append((x, y))
        # One glint per lump bigger than a dot, on a lit pixel.
        if lit and len(lit) > 1:
            x, y = lit[rng.randrange(len(lit))]
            px[y][x] = [*palette[3], 255]
        elif lit:
            x, y = lit[0]
            px[y][x] = [*palette[3], 255]
    return px
