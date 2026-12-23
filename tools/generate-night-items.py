"""Draws the two things the new world's nights leave behind (nights/FallenLightItem, nights/DriftButtonItem).

    py -3 tools/generate-night-items.py

Writes textures/item/fallen_light.png (eight 16x16 frames, one above another, with its .mcmeta), textures/item/drift_button.png
and a model for each. Our own designs. Fallen light is a splinter, not a gem: a long broken sliver of clear glass with something
alive in it, whose colour drifts from one old power's to the next because it has forgotten whose it was, and two chips that
came off with it. The button is a sailor's coat button: brass gone dull, a rope rim, four holes, and navy thread still in them.
"""
import colorsys
import json
import math
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/heroesevolved"
textures, models = ASSETS / "textures/item", ASSETS / "models/item"
CLEAR = (0, 0, 0, 0)
FRAMES = 8

# --- fallen light: the sliver, row by row (top first): its left edge, its right edge
ROWS = {1: (10, 11), 2: (9, 12), 3: (8, 12), 4: (8, 11), 5: (7, 11), 6: (6, 11), 7: (6, 10), 8: (5, 10), 9: (5, 9), 10: (4, 9), 11: (4, 8), 12: (4, 7), 13: (4, 6), 14: (4, 5)}
CHIPS = ((12, 8), (13, 7), (13, 8), (12, 12), (11, 13))


def tint(h, s, v, a=255):
    r, g, b = colorsys.hsv_to_rgb(h % 1, max(0, min(1, s)), max(0, min(1, v)))
    return round(r * 255), round(g * 255), round(b * 255), a


def light(frame):
    img = Image.new("RGBA", (16, 16), CLEAR)
    px = img.load()
    turn = frame / FRAMES
    # The colour goes violet, blue, teal and back, never all the way round: a rainbow would read as a toy.
    def hue(y):
        return .64 + .13 * math.sin(math.tau * (turn + y / 21))
    for y, (x0, x1) in ROWS.items():
        for x in range(x0, x1 + 1):
            across = (x - x0) / max(1, x1 - x0)
            # A vein of white down the middle, that wanders.
            vein = abs(across - .5 - .22 * math.sin(math.tau * (turn + y / 9)))
            if x == x0:
                px[x, y] = tint(hue(y), .28, 1)
            elif x == x1:
                px[x, y] = tint(hue(y) + .05, .82, .5)
            elif vein < .17:
                px[x, y] = tint(hue(y), .08, 1)
            else:
                px[x, y] = tint(hue(y) + .03 * across, .62, .95 - .22 * across)
    for i, (x, y) in enumerate(CHIPS):
        px[x, y] = tint(hue(y + 5), .3 if i in (0, 4) else .68, 1 if i in (0, 4) else .72)
    return img


sheet = Image.new("RGBA", (16, 16 * FRAMES), CLEAR)
for f in range(FRAMES):
    sheet.paste(light(f), (0, 16 * f))
sheet.save(textures / "fallen_light.png")
(textures / "fallen_light.png.mcmeta").write_text(json.dumps({"animation": {"frametime": 5, "interpolate": True}}) + "\n", encoding="utf-8", newline="\n")

# --- the button
DD, D, M, L, LL = (58, 42, 22, 255), (104, 76, 36, 255), (158, 120, 58, 255), (204, 164, 88, 255), (244, 218, 150, 255)
HOLE, NAVY, NAVY_L = (30, 22, 14, 255), (34, 44, 82, 255), (66, 82, 132, 255)
button = Image.new("RGBA", (16, 16), CLEAR)
px = button.load()
for y in range(16):
    for x in range(16):
        r, lit = math.hypot(x - 7.5, y - 7.5), -(x - 7.5) - (y - 7.5)
        if r < 6.7:
            turn = math.atan2(y - 7.5, x - 7.5)
            if r > 5.3:
                # The rope round the rim.
                px[x, y] = DD if r > 6.1 and lit < -5 else (L if lit > 0 else M) if int(turn / math.tau * 16 + 16) % 2 else (M if lit > 0 else D)
            elif r > 4.4:
                px[x, y] = D if lit > 0 else L
            else:
                px[x, y] = L if lit > 3 else M if lit > -3.5 else D
px[4, 3] = px[3, 4] = LL
for x, y in ((6, 6), (9, 6), (6, 9), (9, 9)):
    px[x, y] = HOLE
# The thread crosses between them, and one end of it hangs where it was pulled off.
for x, y, c in ((7, 7, NAVY_L), (8, 8, NAVY), (8, 7, NAVY), (7, 8, NAVY), (6, 6, NAVY), (9, 9, NAVY), (10, 10, NAVY_L), (11, 11, NAVY), (11, 12, NAVY), (12, 13, NAVY_L), (12, 14, NAVY)):
    px[x, y] = c
button.save(textures / "drift_button.png")
for name in ("fallen_light", "drift_button"):
    (models / f"{name}.json").write_text(json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": f"heroesevolved:item/{name}"}}) + "\n", encoding="utf-8", newline="\n")
print("drew fallen light and the button")
