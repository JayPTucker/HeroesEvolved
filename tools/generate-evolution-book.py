"""Draws the 16x16 item icon for Activating Evolution, Dr. Chandra Suresh's book (the player's guide):

- activating_evolution.png: an indigo cloth hardcover seen from the front, a darker spine with two gilt bands, the
  cream page block showing along the fore-edge and the foot, two gilt title rules, and a small double helix on the
  cover, one strand red and one pale gold, with its rungs.

Our own design (not a copy of any real cover). Uses only the standard library.  Run:  py -3 tools/generate-evolution-book.py
"""
import struct
import zlib
from pathlib import Path

ITEMS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/heroesevolved/textures/item"

CLEAR = (0, 0, 0, 0)
COVER, COVER_LIGHT, COVER_DARK, OUTLINE = (40, 54, 92, 255), (58, 76, 124, 255), (24, 32, 58, 255), (12, 16, 30, 255)
SPINE, SPINE_DARK = (22, 30, 54, 255), (14, 19, 36, 255)
GILT, GILT_DARK = (214, 176, 96, 255), (150, 114, 54, 255)
PAGE, PAGE_SHADE = (238, 228, 204, 255), (196, 182, 150, 255)
RED, RED_DARK, PALE = (196, 62, 48, 255), (128, 36, 30, 255), (232, 214, 160, 255)


class Icon:
    """A 16x16 RGBA canvas that writes itself as a PNG."""

    def __init__(self):
        self.px = [[CLEAR] * 16 for _ in range(16)]

    def __setitem__(self, xy, colour):
        x, y = xy
        if 0 <= x < 16 and 0 <= y < 16:
            self.px[y][x] = colour

    def save(self, path):
        raw = b"".join(bytes([0]) + bytes(c for p in row for c in p) for row in self.px)

        def chunk(tag, data):
            return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

        signature = bytes([137, 80, 78, 71, 13, 10, 26, 10])
        png = signature + chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0))
        png += chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b"")
        Path(path).write_bytes(png)


def book():
    px = Icon()
    # The page block behind the cover: the fore-edge on the right, the foot along the bottom, with page lines.
    for y in range(2, 15):
        px[13, y] = PAGE if y % 2 else PAGE_SHADE
        px[14, y] = OUTLINE if y > 2 else CLEAR
    for x in range(4, 14):
        px[x, 14] = PAGE if x % 2 else PAGE_SHADE
        px[x, 15] = OUTLINE
    px[14, 15] = CLEAR
    # The spine: darker cloth, two gilt bands.
    for y in range(1, 15):
        px[1, y] = OUTLINE
        px[2, y] = SPINE_DARK
        px[3, y] = SPINE
    for y in (3, 12):
        px[2, y], px[3, y] = GILT_DARK, GILT
    px[1, 0] = px[1, 15] = CLEAR
    # The cover: indigo cloth, lit along its top and left, darker toward the foot and fore-edge.
    for y in range(1, 14):
        for x in range(4, 13):
            colour = COVER
            if y == 1 or x == 4:
                colour = COVER_LIGHT
            elif y == 13 or x == 12:
                colour = COVER_DARK
            px[x, y] = colour
    for x in range(2, 14):
        px[x, 0] = OUTLINE
    px[13, 0] = px[13, 1] = OUTLINE
    # The title, two gilt rules.
    for x in range(6, 11):
        px[x, 3] = GILT
    for x in range(7, 10):
        px[x, 5] = GILT_DARK
    # The double helix: the red strand and the pale one cross twice, with a rung between them.
    for x, y, c in ((7, 7, RED), (9, 7, PALE), (8, 8, RED), (7, 9, PALE), (9, 9, RED), (8, 10, PALE),
                    (7, 11, RED), (9, 11, PALE)):
        px[x, y] = c
    px[8, 7] = px[8, 9] = px[8, 11] = RED_DARK
    return px


if __name__ == "__main__":
    ITEMS.mkdir(parents=True, exist_ok=True)
    book().save(ITEMS / "activating_evolution.png")
    print("wrote", ITEMS / "activating_evolution.png")
