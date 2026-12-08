"""Generate the original 16x16 Helixite ore overlays, meteorite and shard textures (standard library only).

Run: python tools/generate-helixite-textures.py
Output is deterministic, so regenerating does not change committed files.
"""
import pathlib
import random
import struct
import zlib

root = pathlib.Path(__file__).resolve().parents[1]
textures = root / "src/main/resources/assets/heroesevolved/textures"

# Helixite: a teal crystal with violet depth, matching the Formula's glow.
CRYSTAL = [(34, 92, 104), (52, 156, 160), (96, 222, 208), (184, 255, 240)]
VIOLET = (120, 84, 200)


def png(path, pixels):
    raw = b"".join(b"\x00" + bytes(channel for pixel in row for channel in pixel) for row in pixels)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    header = struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header)
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def shard():
    pixels = [[[0, 0, 0, 0] for _ in range(16)] for _ in range(16)]
    # A long faceted shard from the lower left to the upper right, with a violet core.
    for i in range(11):
        x, y = 3 + i, 13 - i
        width = 1 if i in (0, 10) else 2 if i in (1, 9) else 3
        for w in range(-width // 2, width - width // 2):
            px, py = x + w, y + w
            if 0 <= px < 16 and 0 <= py < 16:
                edge = w == -width // 2
                core = w == 0 and 3 <= i <= 7
                color = CRYSTAL[3] if edge else VIOLET if core else CRYSTAL[2 if i > 5 else 1]
                pixels[py][px] = [*color, 255]
    for x, y in ((3, 13), (2, 14)):
        pixels[y][x] = [*CRYSTAL[0], 255]
    pixels[3][13] = [255, 255, 255, 255]
    return pixels


# The ores are overlays drawn over vanilla stone and deepslate by their block models (tools/ore_overlay.py), so they
# blend with the rock round them (Trello #246). Teal lumps lit from the top left, a violet heart in some.
from ore_overlay import overlay

ORE = [CRYSTAL[0], CRYSTAL[1], CRYSTAL[2], CRYSTAL[3]]
png(textures / "block/helixite_ore_overlay.png", overlay(
    [(1, 1, "slant"), (9, 2, "blob"), (5, 7, "chunk"), (12, 9, "tick"), (1, 11, "bar"), (9, 12, "cross"), (6, 2, "dot")],
    ORE, "stone", 5, VIOLET, 0.3))
png(textures / "block/deepslate_helixite_ore_overlay.png", overlay(
    [(2, 2, "blob"), (10, 1, "slant"), (7, 6, "wide"), (1, 9, "chunk"), (11, 11, "blob"), (6, 13, "tick"), (13, 6, "dot")],
    ORE, "deepslate", 17, VIOLET, 0.3))
for old in ("helixite_ore.png", "deepslate_helixite_ore.png"):
    (textures / "block" / old).unlink(missing_ok=True)

def meteorite():
    # Helixite fallen from the sky: a fused black crust, glassy where it melted, split by glowing teal veins with a
    # little violet deep in them. Its veins wander across the tile edges so neighbouring blocks read as one lump.
    rng = random.Random(41)
    pixels = []
    for y in range(16):
        row = []
        for x in range(16):
            shade = 34 + rng.randint(-8, 8)
            if (x * 3 + y * 5) % 11 == 0:
                shade += 10  # glassy glints in the crust
            row.append([shade, shade - 2, shade + 2, 255])
        pixels.append(row)
    veins = [[(0, 5), (3, 6), (6, 8), (9, 7), (12, 9), (15, 10)],
             [(4, 0), (5, 3), (7, 5), (6, 8)],
             [(9, 15), (10, 12), (12, 9)],
             [(1, 15), (2, 12), (4, 11), (6, 8)]]
    for vein in veins:
        for (x0, y0), (x1, y1) in zip(vein, vein[1:]):
            steps = max(abs(x1 - x0), abs(y1 - y0))
            for i in range(steps + 1):
                x = x0 + round((x1 - x0) * i / max(1, steps))
                y = y0 + round((y1 - y0) * i / max(1, steps))
                pixels[y][x] = [*CRYSTAL[2], 255]
                for dx, dy in ((1, 0), (0, 1)):
                    px, py = x + dx, y + dy
                    if px < 16 and py < 16 and pixels[py][px][0] < 80:
                        pixels[py][px] = [*CRYSTAL[1], 255]
    for x, y in ((6, 8), (12, 9), (4, 11)):
        pixels[y][x] = [*CRYSTAL[3], 255]
    for x, y in ((7, 5), (10, 12)):
        pixels[y][x] = [*VIOLET, 255]
    return pixels


png(textures / "item/helixite_shard.png", shard())
png(textures / "block/helixite_meteorite.png", meteorite())
print("PASS: wrote the helixite ore overlays, helixite_meteorite and helixite_shard textures")
