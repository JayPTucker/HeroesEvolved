"""The steel girder's two 16x16 textures (registry/GirderBlock), standard library only: red primer over dark steel.

Run: py -3 tools/generate-girder.py
girder.png is a length of beam from the side (rows 0-2 the top flange's edge, 3-12 the web, 13-15 the bottom flange's
edge); girder_flange.png is a flange from above, riveted down its middle. Both join end to end along the beam.
"""
import random
import struct
import zlib
from pathlib import Path

OUT = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/heroesevolved/textures/block'
PRIMER = [(86, 36, 28), (108, 46, 34), (128, 57, 41), (150, 72, 51)]   # dark to light
STEEL = [(58, 60, 66), (84, 87, 94)]


def png(path, px):
    raw = b''.join(b'\x00' + bytes(c for p in row for c in (*p, 255)) for row in px)
    chunk = lambda k, d: struct.pack('>I', len(d)) + k + d + struct.pack('>I', zlib.crc32(k + d) & 0xFFFFFFFF)
    path.write_bytes(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', 16, 16, 8, 6, 0, 0, 0)) + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))


def grain(tone, seed):
    """Primer brushed on along the beam: short strokes a tone apart."""
    dice, px = random.Random(seed), [[None] * 16 for _ in range(16)]
    for y in range(16):
        x = 0
        while x < 16:
            run, t = dice.randint(2, 5), max(0, min(3, tone(y) + (dice.random() < .22) - (dice.random() < .22)))
            for i in range(x, min(16, x + run)):
                px[y][i] = PRIMER[t]
            x += run
    return px


def side():
    px = grain(lambda y: {0: 3, 1: 2, 2: 1, 3: 0, 12: 1, 13: 3, 14: 2, 15: 1}.get(y, 1), 7)
    for x in range(16):
        px[3][x] = PRIMER[0]                    # in the top flange's shadow
    for x in (3, 11):                            # rivets through the web
        for y in (5, 10):
            px[y][x], px[y + 1][x], px[y][x + 1] = PRIMER[3], PRIMER[0], PRIMER[2]
    for x, y in ((6, 8), (7, 8), (8, 9), (14, 14), (15, 14), (0, 1), (1, 1)):   # knocked back to the steel
        px[y][x] = STEEL[(x + y) % 2]
    return px


def flange():
    px = grain(lambda y: 2, 21)
    # Model columns 2 to 13 are the flange: its edges are lit and shaded, a rivet every four along each side of the web.
    for y in range(16):
        px[y][2], px[y][13] = PRIMER[3], PRIMER[1]
    for y in (1, 5, 9, 13):
        for x in (4, 11):
            px[y][x], px[y + 1][x], px[y][x + 1] = PRIMER[3], PRIMER[0], PRIMER[1]
    for x, y in ((7, 3), (8, 3), (7, 4), (9, 11), (9, 12)):
        px[y][x] = STEEL[(x + y) % 2]
    return px


png(OUT / 'girder.png', side())
png(OUT / 'girder_flange.png', flange())
