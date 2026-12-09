"""Dampener Cuffs: icon and item model (December 2026).

Run: py -3 tools/generate-capture-textures.py
Writes item/dampener_cuffs.png (two dark steel bracelets joined by a short chain, a Helix Coil lock between them that
glows teal) and models/item/dampener_cuffs.json.
"""
import json
import math
import pathlib
import struct
import zlib

root = pathlib.Path(__file__).resolve().parents[1]
assets = root / "src/main/resources/assets/heroesevolved"

STEEL, STEEL_DARK, STEEL_LIGHT = (92, 98, 108), (52, 56, 64), (168, 176, 188)
CHAIN, CHAIN_DARK = (120, 124, 132), (70, 72, 80)
TEAL, TEAL_BRIGHT = (52, 170, 176), (150, 240, 236)


def png(path, pixels):
    h, w = len(pixels), len(pixels[0])
    raw = b"".join(b"\x00" + bytes(c for px in row for c in px) for row in pixels)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def rgba(c, a=255):
    return [c[0], c[1], c[2], a]


def icon():
    px = [[[0, 0, 0, 0] for _ in range(16)] for _ in range(16)]
    # Two bracelets, lower left and upper right, each a thick ring lit from the top left.
    for cx, cy in ((4.5, 10.5), (11.5, 4.5)):
        for y in range(16):
            for x in range(16):
                dx, dy = x - cx, y - cy
                d = math.hypot(dx, dy)
                if 1.9 <= d < 3.4:
                    light = -(dx + dy) / max(d, 0.01)
                    px[y][x] = rgba(STEEL_LIGHT if light > 0.9 else STEEL if light > -0.5 else STEEL_DARK)
    # The chain between them: alternating links on the diagonal.
    for i, (x, y) in enumerate(((7, 8), (8, 8), (8, 7), (7, 7))):
        px[y][x] = rgba(CHAIN if i in (0, 2) else CHAIN_DARK)
    # The lock on the near bracelet: a Helix Coil window, teal with a bright core.
    for x, y in ((6, 11), (7, 11), (6, 12), (7, 12)):
        px[y][x] = rgba(STEEL_DARK)
    px[11][6] = rgba(TEAL)
    px[12][7] = rgba(TEAL)
    px[11][7] = rgba(TEAL_BRIGHT)
    # And on the far one.
    for x, y in ((8, 3), (9, 3), (8, 4), (9, 4)):
        px[y][x] = rgba(STEEL_DARK)
    px[3][9] = rgba(TEAL_BRIGHT)
    px[4][8] = rgba(TEAL)
    return px


png(assets / "textures/item/dampener_cuffs.png", icon())
model = {"parent": "minecraft:item/generated", "textures": {"layer0": "heroesevolved:item/dampener_cuffs"}}
(assets / "models/item/dampener_cuffs.json").write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8", newline="\n")
print("PASS: wrote dampener cuffs icon and model")
