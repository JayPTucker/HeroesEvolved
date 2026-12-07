"""Draws the 16x16 item icon for the Haitian's Necklace (our own design): a dark knotted cord hanging in a loose U, with
a small pendant of grey-green stone in a dull iron cap, a pale line cut across the stone. Writes
src/main/resources/assets/heroesevolved/textures/item/haitian_necklace.png and its item model."""
import json
import math
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "src/main/resources/assets/heroesevolved/textures/item/haitian_necklace.png"
MODEL = ROOT / "src/main/resources/assets/heroesevolved/models/item/haitian_necklace.json"

CORD, CORD_LIGHT, KNOT = (52, 38, 30, 255), (92, 70, 52, 255), (34, 24, 20, 255)
IRON, IRON_LIGHT = (70, 72, 76, 255), (132, 134, 138, 255)
STONE_DARK, STONE, STONE_LIGHT, CUT = (44, 62, 56, 255), (78, 104, 92, 255), (128, 156, 138, 255), (206, 214, 196, 255)

img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
px = img.load()

# The cord: a loose U from the two top corners down to the pendant's cap, one pixel wide, lit on its upper side.
for i in range(0, 40):
    t = i / 39
    x = 2 + 11 * t
    # a catenary-ish dip: deepest at the middle, meeting the cap at y = 9
    y = 1 + 8 * (1 - (2 * t - 1) ** 2)
    xi, yi = int(round(x)), int(round(y))
    if 0 <= xi < 16 and 0 <= yi < 16:
        px[xi, yi] = CORD
        if yi - 1 >= 0 and px[xi, yi - 1][3] == 0:
            px[xi, yi - 1] = CORD_LIGHT if 0.2 < t < 0.8 else CORD
# knots either side of the cap
for x, y in ((5, 8), (10, 8)):
    px[x, y] = KNOT

# The cap: three pixels of dull iron over the stone.
for x, y, c in ((7, 9, IRON_LIGHT), (8, 9, IRON), (6, 10, IRON), (7, 10, IRON_LIGHT), (8, 10, IRON), (9, 10, IRON)):
    px[x, y] = c

# The stone: a rounded drop, shaded from the top left, with a pale cut across it.
cx, cy = 7.5, 12.6
for y in range(11, 16):
    for x in range(5, 11):
        d = math.hypot((x - cx) / 1.25, (y - cy) / 1.45)
        if d <= 2.05:
            shade = (x - cx) + (y - cy)
            px[x, y] = STONE_LIGHT if shade < -1.2 else STONE_DARK if shade > 1.4 or d > 1.7 else STONE
for x, y in ((6, 12), (7, 13), (8, 13), (9, 12)):
    px[x, y] = CUT

OUT.parent.mkdir(parents=True, exist_ok=True)
img.save(OUT)
MODEL.write_text(json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": "heroesevolved:item/haitian_necklace"}}) + "\n",
                 encoding="utf-8")
print("wrote", OUT.relative_to(ROOT), "and", MODEL.relative_to(ROOT))
