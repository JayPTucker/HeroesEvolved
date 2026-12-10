"""Draws the Haitian's Necklace (our own pixel design, from the user's reference photo, December 2026): an off-white
pendant curved like an S with two short crossbars, hung from a small silver ring on a brown suede cord.

Writes:
- textures/item/haitian_necklace.png (16x16 icon) and its item model;
- textures/entity/haitian_necklace_worn.png (16x16), drawn on the wearer's chest by client/NecklaceLayer: the cord
  comes down from both sides of the neck in a V to the ring, with the pendant under it."""
import json
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/heroesevolved"
ICON = ASSETS / "textures/item/haitian_necklace.png"
WORN = ASSETS / "textures/entity/haitian_necklace_worn.png"
MODEL = ASSETS / "models/item/haitian_necklace.json"

CORD_DARK, CORD, CORD_LIGHT = (86, 58, 38, 255), (122, 86, 58, 255), (156, 116, 82, 255)
RING_DARK, RING, RING_LIGHT = (118, 120, 128, 255), (176, 178, 186, 255), (226, 228, 234, 255)
BONE_DARK, BONE, BONE_LIGHT = (176, 166, 142, 255), (222, 214, 192, 255), (246, 242, 230, 255)


def cord(px, points, width=16):
    """A one-pixel suede cord through the points, lit on its upper edge."""
    for (x0, y0), (x1, y1) in zip(points, points[1:]):
        steps = int(max(abs(x1 - x0), abs(y1 - y0)) * 3) + 1
        for i in range(steps + 1):
            t = i / steps
            x, y = int(round(x0 + (x1 - x0) * t)), int(round(y0 + (y1 - y0) * t))
            if 0 <= x < width and 0 <= y < 16:
                px[x, y] = CORD
    # shade: a pixel with cord below it is the lit top, one with nothing below the dark underside
    for y in range(16):
        for x in range(width):
            if px[x, y] == CORD:
                below = px[x, y + 1] if y + 1 < 16 else (0, 0, 0, 0)
                above = px[x, y - 1] if y > 0 else (0, 0, 0, 0)
                if above[3] == 0 and below[3] != 0:
                    px[x, y] = CORD_LIGHT
                elif below[3] == 0 and (x + y) % 3 == 0:
                    px[x, y] = CORD_DARK


def ring(px, cx, top):
    """A small silver ring, 3 wide and 3 tall with an open middle."""
    for x, y, c in ((cx - 1, top, RING_LIGHT), (cx, top, RING_LIGHT), (cx + 1, top, RING),
                    (cx - 1, top + 1, RING), (cx + 1, top + 1, RING_DARK),
                    (cx - 1, top + 2, RING_DARK), (cx, top + 2, RING), (cx + 1, top + 2, RING_DARK)):
        px[x, y] = c


# The S, drawn by hand: it leans right under the ring, crosses back to the left, and ends curling under itself, with a
# short crossbar across each bend. L lit edge, B bone, D shadow.
S = [
    "...LB...",
    "....LB..",
    "....LBD.",
    "..LBBBBD",
    "....LBD.",
    "...LBD..",
    "..LBD...",
    ".LBBBBD.",
    "..LBD...",
]


def pendant(px, cx, top, rows=len(S)):
    """The S pendant, its stem under {@code cx}, its top row at {@code top}."""
    colours = {"L": BONE_LIGHT, "B": BONE, "D": BONE_DARK}
    for y, row in enumerate(S[:rows]):
        for x, ch in enumerate(row):
            if ch in colours and 0 <= top + y < 16:
                px[cx - 4 + x, top + y] = colours[ch]


def icon():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    # the cord in a loose loop over the top, as it lies when held up
    # the cord in a loop over the top, as it lies when held up: down both sides into the ring
    top = [(3 + 9 * t, 2 - 2 * (1 - (2 * t - 1) ** 2)) for t in [i / 12 for i in range(13)]]
    cord(px, [(7, 4), (5, 3)] + top + [(10, 3), (8, 4)])
    ring(px, 8, 4)
    pendant(px, 8, 7)
    return img


def worn():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    # down from both sides of the neck to the ring: the top row is the collar line
    cord(px, [(3, 0), (4, 2), (6, 3), (7, 4)])
    cord(px, [(12, 0), (11, 2), (9, 3), (8, 4)])
    ring(px, 8, 4)
    pendant(px, 8, 7)
    return img


def main():
    ICON.parent.mkdir(parents=True, exist_ok=True)
    WORN.parent.mkdir(parents=True, exist_ok=True)
    icon().save(ICON)
    worn().save(WORN)
    MODEL.write_text(json.dumps({"parent": "minecraft:item/generated",
                                 "textures": {"layer0": "heroesevolved:item/haitian_necklace"}}) + "\n", encoding="utf-8")
    print("wrote", ICON.relative_to(ROOT), WORN.relative_to(ROOT), "and", MODEL.relative_to(ROOT))


if __name__ == "__main__":
    main()
