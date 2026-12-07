"""Generate the hexagon frames used by the Abilities screen (standard library only).

Run: python3 tools/generate-hex-icons.py
Pointy-top hexagons, 26x30: open (white rim), learned (grey, tinted), locked (dim), power (gold), selected (white ring, tinted).
Also the padlock (16x16, gui/sprites/padlock.png) drawn in place of a locked ability's icon on the hex, the Loadout
and the HUD's keys: an ability is a mystery until the Level that unlocks it.
"""
import math
import pathlib
import struct
import zlib

OUT = pathlib.Path(__file__).resolve().parents[1] / "src/main/resources/assets/heroesevolved/textures/gui/sprites/hex"
W, H = 26, 30


def png(path, pixels):
    h, w = len(pixels), len(pixels[0])
    raw = b"".join(b"\x00" + bytes(c for p in row for c in p) for row in pixels)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def inside(x, y, shrink=0.0):
    """Pointy-top hexagon test centred in the canvas."""
    cx, cy = (W - 1) / 2, (H - 1) / 2
    r = H / 2 - 0.5 - shrink
    dx, dy = abs(x - cx), abs(y - cy)
    half_w = r * math.sqrt(3) / 2
    return dx <= half_w and dy <= r - dx / math.sqrt(3)


def hexagon(rim, fill, inner_rim=None, glow=None):
    pixels = [[(0, 0, 0, 0)] * W for _ in range(H)]
    for y in range(H):
        for x in range(W):
            if not inside(x, y):
                if glow and inside(x, y, -1.2):
                    pixels[y][x] = glow
                continue
            if not inside(x, y, 1.6):
                pixels[y][x] = rim
            elif inner_rim and not inside(x, y, 2.6):
                pixels[y][x] = inner_rim
            else:
                # gentle vertical gradient for depth
                t = y / H
                pixels[y][x] = tuple(int(c * (1.05 - 0.25 * t)) for c in fill[:3]) + (fill[3],)
    return pixels


png(OUT / "open.png", hexagon((222, 218, 210, 255), (52, 46, 44, 240), (24, 20, 20, 255)))
png(OUT / "locked.png", hexagon((96, 92, 90, 255), (34, 31, 30, 235), (18, 16, 16, 255)))
# learned and selected are neutral: the Skill Tree multiplies them by the power's own colour (MenuTheme.ink).
png(OUT / "learned.png", hexagon((255, 255, 255, 255), (150, 150, 150, 245), (66, 66, 66, 255)))
png(OUT / "power.png", hexagon((246, 214, 120, 255), (120, 88, 30, 245), (60, 40, 10, 255)))
png(OUT / "selected.png", hexagon((255, 255, 255, 255), (0, 0, 0, 0), None, (255, 255, 255, 150)))


def padlock(size=16, samples=4):
    """A padlock, 4x supersampled: a pale steel shackle and body in a dark outline, a dark keyhole."""
    outline, shackle, body, shade, hole = (14, 12, 12), (196, 200, 208), (226, 222, 212), (150, 144, 136), (24, 20, 20)

    def colour(x, y):
        # The shackle: a ring above the body, open at the bottom where the body covers it.
        cx, cy = 8.0, 6.6
        r = math.hypot(x - cx, y - cy)
        in_body = 2.2 <= x <= 13.8 and 6.8 <= y <= 15.0
        in_body_line = 1.4 <= x <= 14.6 and 6.0 <= y <= 15.8
        ring = 2.8 <= r <= 4.6 and y <= 7.6
        ring_line = 2.0 <= r <= 5.4 and y <= 7.6
        legs = (abs(x - 4.3) <= 0.9 or abs(x - 11.7) <= 0.9) and 6.6 <= y <= 8.0
        legs_line = (abs(x - 4.3) <= 1.7 or abs(x - 11.7) <= 1.7) and 6.6 <= y <= 8.0
        if in_body:
            keyhole = math.hypot(x - 8.0, y - 10.0) <= 1.35 or (abs(x - 8.0) <= 0.6 and 10.0 <= y <= 13.2)
            if keyhole:
                return hole
            return shade if y >= 13.4 or x >= 12.6 else body
        if ring or legs:
            return shackle
        if in_body_line or ring_line or legs_line:
            return outline
        return None

    pixels = []
    for py in range(size):
        row = []
        for px in range(size):
            acc, hits = [0, 0, 0], 0
            for sy in range(samples):
                for sx in range(samples):
                    c = colour(px + (sx + 0.5) / samples, py + (sy + 0.5) / samples)
                    if c:
                        hits += 1
                        acc = [a + b for a, b in zip(acc, c)]
            if hits == 0:
                row.append((0, 0, 0, 0))
            else:
                row.append(tuple(a // hits for a in acc) + (round(255 * hits / samples ** 2),))
        pixels.append(row)
    return pixels


png(OUT.parent / "padlock.png", padlock())
print("PASS: wrote hex frames: open, locked, learned, power, selected; and the padlock")
