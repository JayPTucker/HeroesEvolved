"""Generate the original Formula laboratory textures that are neither an item nor a machine (standard library only).

Run: python3 tools/generate-formula-textures.py
Deterministic output: the Drained, Radiation Sickness and Shanti Strain effect icons, and the cryochamber's frame, glass
and base. The vials and syringes are drawn by tools/generate-item-icons.py, the Centrifuge and Synthesis Station by
tools/generate-machines.py.
"""
import math
import pathlib
import struct
import zlib

root = pathlib.Path(__file__).resolve().parents[1]
textures = root / "src/main/resources/assets/heroesevolved/textures"

# Helixite's palette, shared with tools/generate-helixite-textures.py.
CRYSTAL = [(34, 92, 104), (52, 156, 160), (96, 222, 208), (184, 255, 240)]


def png(path, pixels):
    size = len(pixels)
    raw = b"".join(b"\x00" + bytes(channel for pixel in row for channel in pixel) for row in pixels)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))

CLEAR = (0, 0, 0, 0)
GLASS, GLASS_EDGE, STEEL, STEEL_DARK = (200, 230, 240, 150), (150, 190, 205, 255), (168, 176, 184, 255), (96, 104, 112, 255)
BLOOD, BLOOD_DARK = (180, 18, 32, 255), (110, 8, 20, 255)
SALINE, COMPOUND, FORMULA, FORMULA_GLOW = (170, 220, 235, 230), (110, 210, 190, 240), (255, 196, 64, 255), (255, 240, 170, 255)


def blank():
    return [[list(CLEAR) for _ in range(16)] for _ in range(16)]


def put(pixels, x, y, color):
    if 0 <= x < 16 and 0 <= y < 16:
        pixels[y][x] = list(color if len(color) == 4 else (*color, 255))


# The Shanti strain: a dark bruise with sick green flecks.
STRAIN, STRAIN_FLECK = (59, 33, 71, 255), (169, 196, 106, 255)


def shanti_icon():
    """The effect: a dark droplet with a green fleck, cracked through."""
    pixels = [[list(CLEAR) for _ in range(18)] for _ in range(18)]
    for y in range(18):
        for x in range(18):
            d = ((x - 8.5) ** 2 / 1.1 + (y - 10.5) ** 2) ** 0.5
            if d < 5.2 or (y < 10 and abs(x - 8.5) < (10 - y) * 0.5 and y > 2):
                pixels[y][x] = list((24, 14, 30, 255) if d > 4.3 and y > 6 else STRAIN)
    for x, y in ((7, 9), (8, 10), (8, 11), (9, 12), (10, 13)):
        pixels[y][x] = [20, 10, 24, 255]
    for x, y in ((10, 9), (6, 12)):
        pixels[y][x] = list(STRAIN_FLECK)
    return pixels


def drained():
    pixels = [[list(CLEAR) for _ in range(18)] for _ in range(18)]
    for y in range(18):
        for x in range(18):
            d = ((x - 8.5) ** 2 / 1.2 + (y - 10) ** 2) ** 0.5
            if d < 5 or (y < 10 and abs(x - 8.5) < (10 - y) * 0.45 and y > 3):
                pixels[y][x] = list(BLOOD_DARK if x < 8 else BLOOD)
    for x, y in ((10, 9), (11, 10)):
        pixels[y][x] = [255, 140, 150, 255]
    for y in range(6, 15):
        pixels[y][3] = [30, 30, 30, 200]
    return pixels


def radiation():
    """The radiation trefoil: three blades around a hub, black on a sickly yellow-green disc."""
    import math
    pixels = [[list(CLEAR) for _ in range(18)] for _ in range(18)]
    disc, edge, blade = [196, 232, 72, 255], [92, 140, 30, 255], [28, 30, 22, 255]
    for y in range(18):
        for x in range(18):
            dx, dy = x - 8.5, y - 8.5
            r = math.hypot(dx, dy)
            if r > 8.4: continue
            pixels[y][x] = list(edge if r > 7.4 else disc)
            angle = math.degrees(math.atan2(dy, dx)) % 360
            # Three 60-degree blades between radius 2.6 and 6.6, and a hub inside 1.6.
            in_blade = any(abs(((angle - centre + 180) % 360) - 180) < 30 for centre in (270, 30, 150))
            if r < 1.6 or (2.6 < r < 6.6 and in_blade):
                pixels[y][x] = list(blade)
    return pixels


blocks = textures / "block"
png(textures / "mob_effect/drained.png", drained())
png(textures / "mob_effect/radiation_sickness.png", radiation())
png(textures / "mob_effect/shanti_strain.png", shanti_icon())
print("PASS: wrote 3 effect textures")


# ----------------------------------------------------------------------
# Cryochamber: steel frame, frosted glass and a glowing base plate (its item is the pod itself: tools/generate-machines.py).
# ----------------------------------------------------------------------

def cryo_frame():
    pixels = blank()
    for y in range(16):
        for x in range(16):
            edge = x in (0, 15) or y in (0, 15)
            seam = y in (5, 10)
            shade = 70 if edge else 96 + ((x * 5 + y * 3) % 4) * 3 - (12 if seam else 0)
            put(pixels, x, y, (shade, shade + 6, shade + 14, 255))
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        put(pixels, x, y, (150, 160, 172, 255))
    for y in range(3, 13):
        put(pixels, 7, y, (60, 150, 170, 255)); put(pixels, 8, y, (90, 200, 215, 255))  # coolant line
    return pixels


def cryo_glass():
    pixels = blank()
    for y in range(16):
        for x in range(16):
            frost = (x * 7 + y * 11) % 13 == 0 or (x + y) % 9 == 0
            edge = x in (0, 15) or y in (0, 15)
            put(pixels, x, y, (180, 225, 240, 200) if edge else (215, 245, 255, 150) if frost else (150, 210, 235, 90))
    return pixels


def cryo_base():
    pixels = cryo_frame()
    for y in range(4, 12):
        for x in range(4, 12):
            put(pixels, x, y, CRYSTAL[3] if (x + y) % 4 == 0 else CRYSTAL[2])
    return pixels


png(blocks / "cryochamber_frame.png", cryo_frame())
png(blocks / "cryochamber_glass.png", cryo_glass())
png(blocks / "cryochamber_base.png", cryo_base())
print("PASS: wrote cryochamber frame, glass and base textures")
