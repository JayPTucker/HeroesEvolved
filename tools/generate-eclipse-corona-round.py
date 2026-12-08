"""Generate the round Eclipse corona: the title corona's light for a round moon.

Run: python3 tools/generate-eclipse-corona-round.py
Writes textures/gui/title/corona_round.png (and its .mcmeta). The square corona.png was painted around the title's
square moon; under a shader pack that draws a round sun the Eclipse's moon is round (EclipseSkyRenderer, IrisLink.roundSun)
and the square's outline showed round the disc. This is the same light on the same scale for a disc: 512 pixels for
the title's 224 units, the moon's edge at 36 units (82 pixels), a thin cream edge, a pale teal glow falling away with
soft streamers, and its warm side baked along the moon's path (right and up: 0.8, 0.6), as the square's hot corner is.
The middle is left clear: the moon is drawn over it.
"""
import math
import pathlib
import struct
import zlib

root = pathlib.Path(__file__).resolve().parents[1]
out = root / "src/main/resources/assets/heroesevolved/textures/gui/title/corona_round.png"
SIZE = 512
EDGE = 36 * SIZE / 224          # the moon's edge, in pixels from the centre
GLOW = 2.9 * EDGE               # where the glow has all but gone
PATH = math.atan2(0.6, 0.8)     # the warm side, as an angle (texture up is +z)
TEAL = (214, 238, 244)
CREAM = (246, 236, 208)


def png(path, pixels):
    height, width = len(pixels), len(pixels[0])
    raw = b"".join(b"\x00" + bytes(channel for pixel in row for channel in pixel) for row in pixels)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def mix(a, b, t):
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))


def pixel(x, y):
    dx, dy = x + 0.5 - SIZE / 2, SIZE / 2 - (y + 0.5)
    d = math.hypot(dx, dy)
    if d < EDGE - 2:
        return (0, 0, 0, 0)
    angle = math.atan2(dy, dx)
    # Warmth toward the moon's path, broad and soft.
    warm = max(0.0, math.cos(angle - PATH)) ** 3
    # Streamers: a few slow lobes, so the glow isn't a plain ring.
    streak = 0.75 + 0.25 * (0.6 * math.cos(angle * 6 + 0.4) + 0.4 * math.cos(angle * 11 + 1.3))
    out_t = max(0.0, (d - EDGE) / (GLOW - EDGE))
    glow = (1 - min(1.0, out_t)) ** 2.2 * streak * (0.55 + 0.45 * warm)
    # The thin edge hugging the moon: cream on the warm side, pale elsewhere.
    edge = math.exp(-((d - EDGE) / 2.2) ** 2) * (0.55 + 0.45 * warm)
    alpha = min(1.0, glow * 0.62 + edge * 0.9)
    if d < EDGE:
        alpha *= max(0.0, (d - (EDGE - 2)) / 2)
    colour = mix(mix(TEAL, CREAM, warm * 0.7), CREAM, min(1.0, edge))
    return tuple(round(c) for c in colour) + (round(alpha * 255),)


png(out, [[pixel(x, y) for x in range(SIZE)] for y in range(SIZE)])
out.with_name(out.name + ".mcmeta").write_text('{\n  "texture": { "blur": true }\n}\n')
print("wrote", out.relative_to(root))
