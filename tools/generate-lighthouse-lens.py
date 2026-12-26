"""Draws the Lighthouse Lens (item/LighthouseLensItem), Sunborn's relic: the bullseye out of the middle of the keeper's lamp.

    py -3 tools/generate-lighthouse-lens.py [--sheet out.png]

Writes four 16x16 pictures (textures/item/lighthouse_lens_N.png, from no daylight in it to full), a model for each, and
models/item/lighthouse_lens.json, which picks one by the "light" property (client/DungeonClient). Our own design: rings of thick
glass, each stepped down from the one inside it, in a brass hoop with the two lugs it hung by; the same brass, glass and warm white
as the lens in his lamp room (client/effects/setpiece/KeeperArt).
"""
import json
import math
import sys
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/heroesevolved"
LEVELS = 4
EDGE, BRASS_D, BRASS, BRASS_L = (64, 40, 18), (128, 88, 34), (206, 156, 70), (250, 220, 142)
GLASS_D, GLASS, GLASS_L, GLINT = (48, 98, 104), (92, 156, 156), (164, 214, 206), (238, 255, 250)
GOLD, WARM, LIGHT = (232, 156, 52), (255, 214, 128), (255, 250, 226)


def mix(a, b, k):
    return tuple(round(x + (y - x) * k) for x, y in zip(a, b))


def frame(level):
    k = level / (LEVELS - 1)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()

    def put(x, y, c):
        px[x, y] = (*c, 255)

    # the lugs it hung by, over and under
    for y0, y1, y2 in ((0, 1, 2), (15, 14, 13)):
        for x in range(6, 10):
            put(x, y0, EDGE)
        put(5, y1, EDGE), put(10, y1, EDGE)
        put(6, y1, BRASS_L), put(7, y1, BRASS), put(8, y1, BRASS), put(9, y1, BRASS_D)
        put(5, y2, EDGE), put(10, y2, EDGE)
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            r, lit = math.hypot(dx, dy), -(dx + dy)
            if r >= 7.0:
                continue
            if r > 6.3:
                put(x, y, EDGE)
            elif r > 5.1:
                put(x, y, BRASS_L if lit > 5 else BRASS_D if lit < -4 else BRASS)
            elif r > 3.9:      # the outer step of the glass: in the shade on the side the light comes from, as a step down is
                put(x, y, mix(GLASS_D if lit > 0 else GLASS, GOLD, .75 * k))
            elif r > 2.4:      # the middle one
                put(x, y, mix(GLASS_L if lit > 2 else GLASS if lit > -3 else GLASS_D, WARM, .85 * k))
            else:              # and the eye of it
                put(x, y, mix(GLASS_L if lit > -1 else GLASS, LIGHT, .2 + .8 * k))
    put(6, 6, GLINT)
    put(4, 5, mix(GLASS_L, GLINT, .6))
    if k == 1:                 # full: it throws a little of it off the brass
        for x, y in ((2, 7), (13, 8), (7, 2), (8, 13)):
            put(x, y, LIGHT)
    return img


def main():
    textures, models = ASSETS / "textures/item", ASSETS / "models/item"
    if "--sheet" in sys.argv:
        sheet = Image.new("RGBA", (LEVELS * 180, 180), (139, 139, 139, 255))
        for i in range(LEVELS):
            big = frame(i).resize((160, 160), Image.NEAREST)
            sheet.paste(big, (i * 180 + 4, 10), big)
            sheet.paste(frame(i), (i * 180 + 164, 10), frame(i))
        sheet.save(sys.argv[sys.argv.index("--sheet") + 1])
        return
    overrides = []
    for i in range(LEVELS):
        name = f"lighthouse_lens_{i}"
        frame(i).save(textures / f"{name}.png")
        (models / f"{name}.json").write_text(json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": f"heroesevolved:item/{name}"}}) + "\n", encoding="utf-8", newline="\n")
        if i:
            overrides.append({"predicate": {"heroesevolved:light": round(i / (LEVELS - 1) - .01 if i == LEVELS - 1 else i / LEVELS, 3)}, "model": f"heroesevolved:item/{name}"})
    (models / "lighthouse_lens.json").write_text(json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": "heroesevolved:item/lighthouse_lens_0"}, "overrides": overrides}, indent=2) + "\n", encoding="utf-8", newline="\n")
    print("drew", LEVELS, "pictures of the Lighthouse Lens")


main()
