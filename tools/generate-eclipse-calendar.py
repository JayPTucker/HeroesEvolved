"""Draws the Eclipse Calendar's textures (Trello #294), our own design:

- block/eclipse_calendar.png: the hanging page seen from the front. A deep-red header band over warm paper, two dark
  binding rings at the top, a thin red rule under the header and a faint frame. The renderer (EclipseCalendarRenderer)
  prints the day, the cycle's grid, the Eclipse day and the countdown on the paper, so the page itself stays plain.
- block/eclipse_calendar_edge.png: the page's edges and back (paper with a darker card back).
- item/eclipse_calendar.png: the inventory icon, the same page with a black sun ringed in gold on it.

Uses only the standard library.  Run:  py -3 tools/generate-eclipse-calendar.py
"""
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/heroesevolved/textures"

CLEAR = (0, 0, 0, 0)
PAPER, PAPER_SHADE, PAPER_EDGE = (238, 230, 210, 255), (222, 211, 186, 255), (184, 170, 142, 255)
HEADER, HEADER_DARK, HEADER_LIGHT = (128, 30, 34, 255), (86, 18, 22, 255), (164, 52, 52, 255)
RING, RING_LIGHT = (46, 46, 52, 255), (118, 118, 126, 255)
RULE = (164, 60, 56, 255)
CARD, CARD_DARK = (150, 132, 104, 255), (118, 102, 78, 255)
SUN, CORONA, CORONA_DARK = (18, 16, 22, 255), (240, 196, 84, 255), (184, 134, 46, 255)


class Icon:
    """A 16x16 RGBA canvas that writes itself as a PNG."""

    def __init__(self, fill=CLEAR):
        self.px = [[fill] * 16 for _ in range(16)]

    def __setitem__(self, xy, colour):
        x, y = xy
        if 0 <= x < 16 and 0 <= y < 16:
            self.px[y][x] = colour

    def rect(self, x0, y0, x1, y1, colour):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self[x, y] = colour

    def save(self, path):
        raw = b"".join(bytes([0]) + bytes(c for p in row for c in p) for row in self.px)

        def chunk(tag, data):
            return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

        png = bytes([137, 80, 78, 71, 13, 10, 26, 10])
        png += chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0))
        png += chunk(b"IDAT", zlib.compress(raw, 9))
        png += chunk(b"IEND", b"")
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(png)


def page(icon):
    """The page in the model's 14x14 face (pixels 1..14): header, rings and paper."""
    icon.rect(1, 1, 14, 14, PAPER)
    # A soft shade down the right and along the foot, as paper curls a little off the wall.
    for i in range(1, 15):
        icon[14, i] = PAPER_SHADE
        icon[i, 14] = PAPER_SHADE
    icon.rect(1, 2, 14, 4, HEADER)
    icon.rect(1, 2, 14, 2, HEADER_LIGHT)
    icon.rect(1, 4, 14, 4, HEADER_DARK)
    icon.rect(2, 5, 13, 5, RULE)
    # Two binding rings through the header's top edge.
    for x in (4, 11):
        icon[x, 1] = RING
        icon[x, 2] = RING_LIGHT
        icon[x, 3] = RING


def edge():
    icon = Icon(CARD)
    for y in range(16):
        for x in range(16):
            if (x + y) % 5 == 0:
                icon[x, y] = CARD_DARK
    for i in range(16):
        icon[i, 0] = PAPER_EDGE
        icon[i, 15] = PAPER_EDGE
    return icon


def item():
    icon = Icon()
    page(icon)
    # A black sun ringed in gold in the middle of the page: the Eclipse day.
    for y in range(6, 14):
        for x in range(4, 12):
            d = (x - 7.5) ** 2 + (y - 9.5) ** 2
            if d <= 4.6:
                icon[x, y] = SUN
            elif d <= 9.2:
                icon[x, y] = CORONA if (x + y) % 3 else CORONA_DARK
    # A thin dark outline so the icon reads on any slot.
    for x in range(1, 15):
        icon[x, 15] = PAPER_EDGE
    return icon


def main():
    block = Icon()
    page(block)
    block.save(ROOT / "block/eclipse_calendar.png")
    edge().save(ROOT / "block/eclipse_calendar_edge.png")
    item().save(ROOT / "item/eclipse_calendar.png")
    print("wrote eclipse_calendar textures")


if __name__ == "__main__":
    main()
