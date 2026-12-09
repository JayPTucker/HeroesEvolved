"""Generate the original 16x16 Formula laboratory textures (standard library only).

Run: python3 tools/generate-formula-textures.py
Deterministic output: items (the Shanti strain and its cure too), the Centrifuge and Synthesis Station faces, and the
Drained, Radiation Sickness and Shanti Strain effect icons.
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

def png_strip(path, frames, frametime):
    """An animated block texture: frames stacked top to bottom, and its .mcmeta (the machines' live animations)."""
    rows = [row for frame in frames for row in frame]
    raw = b"".join(b"\x00" + bytes(channel for pixel in row for channel in pixel) for row in rows)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 16, len(rows), 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
    with open(str(path) + ".mcmeta", "w", encoding="utf-8", newline="\n") as meta:
        meta.write('{\n  "animation": {\n    "frametime": %d\n  }\n}\n' % frametime)


CLEAR = (0, 0, 0, 0)
GLASS, GLASS_EDGE, STEEL, STEEL_DARK = (200, 230, 240, 150), (150, 190, 205, 255), (168, 176, 184, 255), (96, 104, 112, 255)
BLOOD, BLOOD_DARK = (180, 18, 32, 255), (110, 8, 20, 255)
SALINE, COMPOUND, FORMULA, FORMULA_GLOW = (170, 220, 235, 230), (110, 210, 190, 240), (255, 196, 64, 255), (255, 240, 170, 255)


def blank():
    return [[list(CLEAR) for _ in range(16)] for _ in range(16)]


def put(pixels, x, y, color):
    if 0 <= x < 16 and 0 <= y < 16:
        pixels[y][x] = list(color if len(color) == 4 else (*color, 255))


def syringe(fill=None):
    pixels = blank()
    # A diagonal barrel from lower left to upper right, plunger at the top, needle at the bottom.
    for i in range(8):
        x, y = 4 + i, 11 - i
        for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1)):
            edge = (dx, dy) in ((0, 0), (1, 1))
            put(pixels, x + dx, y + dy, GLASS_EDGE if edge else (fill if fill and i < 6 else GLASS))
    for i in range(3):
        put(pixels, 3 - i, 13 + i - 1, STEEL)
    put(pixels, 12, 3, STEEL_DARK); put(pixels, 13, 2, STEEL_DARK); put(pixels, 14, 1, STEEL); put(pixels, 12, 1, STEEL); put(pixels, 14, 3, STEEL)
    return pixels


def vial(liquid, glow=None):
    pixels = blank()
    for y in range(3, 15):
        for x in range(5, 11):
            edge = x in (5, 10) or y == 14
            if y < 5:
                put(pixels, x, y, (140, 100, 70, 255) if 6 <= x <= 9 else CLEAR)
            elif edge:
                put(pixels, x, y, GLASS_EDGE)
            elif y >= 7:
                put(pixels, x, y, glow if glow and (x + y) % 5 == 0 else liquid)
            else:
                put(pixels, x, y, GLASS)
    return pixels


# The Shanti strain: a dark bruise with sick green flecks, a black-wax stopper; its cure is clear pale green.
STRAIN, STRAIN_FLECK, CURE, CURE_GLOW = (59, 33, 71, 255), (169, 196, 106, 255), (176, 226, 170, 235), (232, 255, 220, 255)


def strain_vial():
    pixels = vial(STRAIN, STRAIN_FLECK)
    for y in range(3, 5):
        for x in range(6, 10):
            put(pixels, x, y, (24, 16, 28, 255))
    for x, y in ((7, 2), (8, 2)):
        put(pixels, x, y, (24, 16, 28, 255))
    # A drip down the glass.
    for x, y in ((10, 6), (10, 7)):
        put(pixels, x, y, STRAIN)
    return pixels


def cure_vial():
    pixels = vial(CURE, CURE_GLOW)
    # A white band across the glass with a green cross on it.
    for x in range(6, 10):
        put(pixels, x, 9, (236, 240, 236, 255))
        put(pixels, x, 11, (236, 240, 236, 255))
    for x, y in ((7, 10), (8, 10), (8, 9), (8, 11)):
        put(pixels, x, y, (70, 160, 80, 255))
    return pixels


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


def catalyst():
    pixels = vial(BLOOD)
    for x, y in ((7, 9), (8, 11), (7, 12), (8, 8)):
        put(pixels, x, y, CRYSTAL[2])
    return pixels


def machine_face(base, accent, front=None, lit=False, frame=0):
    pixels = blank()
    for y in range(16):
        for x in range(16):
            border = x in (0, 15) or y in (0, 15)
            rivet = (x, y) in ((1, 1), (14, 1), (1, 14), (14, 14))
            shade = base[0] - 18 if border else base[0] + ((x * 7 + y * 3) % 5) - 2
            put(pixels, x, y, STEEL_DARK if rivet else (shade, base[1] - (18 if border else 0), base[2] - (18 if border else 0), 255))
    if front == "centrifuge":
        # A round porthole with a blood-red rotor, glowing teal while spinning: lit, the rotor's four arms turn a
        # thirty-second of a turn a frame and the core breathes, so a running centrifuge is seen to spin.
        glow = 0.5 + 0.5 * math.cos(frame / 8 * 2 * math.pi)
        for y in range(16):
            for x in range(16):
                d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
                if d < 5.5:
                    put(pixels, x, y, (CRYSTAL[3] if d < 1.4 + glow else CRYSTAL[1]) if lit else (40, 46, 52))
                elif d < 6.5:
                    put(pixels, x, y, STEEL)
        if not lit:
            for x, y in ((7, 4), (8, 4), (11, 7), (11, 8), (7, 11), (8, 11), (4, 7), (4, 8)):
                put(pixels, x, y, BLOOD)
        else:
            for arm in range(4):
                a = (arm / 4 + frame / 32) * 2 * math.pi
                for r in (2.6, 3.4, 4.2):
                    put(pixels, round(7.5 + r * math.cos(a)), round(7.5 + r * math.sin(a)), FORMULA_GLOW if r > 3 else FORMULA)
                # a faint trail behind each arm
                t = a - 0.45
                put(pixels, round(7.5 + 3.8 * math.cos(t)), round(7.5 + 3.8 * math.sin(t)), CRYSTAL[2])
    elif front == "station":
        # A glass cabinet with three flasks and a burner strip.
        for y in range(3, 12):
            for x in range(2, 14):
                put(pixels, x, y, (60, 70, 76, 255) if x in (2, 13) or y in (3, 11) else (30, 40, 46, 255))
        for i, liquid in enumerate((SALINE, COMPOUND, FORMULA)):
            for y in range(6, 11):
                put(pixels, 4 + i * 3, y, liquid); put(pixels, 5 + i * 3, y, liquid)
            if lit:
                # Bubbles rising through each flask, three frames apart from its neighbour's, and a wisp above it.
                rise = (frame + i * 3) % 8
                if rise < 5:
                    put(pixels, 4 + i * 3 + (rise + i) % 2, 10 - rise, (255, 255, 255, 220))
                if rise in (5, 6):
                    put(pixels, 4 + i * 3 + (i % 2), 5 - (rise - 5), (220, 236, 240, 150))
        for x in range(3, 13):
            flame = (x * 5 + frame * 3) % 7
            put(pixels, x, 13, (FORMULA_GLOW if flame < 4 else FORMULA) if lit else (90, 60, 30, 255))
            if lit and flame == 0:
                put(pixels, x, 12, (255, 170, 60, 255))
    elif front == "top":
        for y in range(4, 12):
            for x in range(4, 12):
                put(pixels, x, y, accent if (x + y) % 3 else CRYSTAL[2])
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


items = textures / "item"
png(items / "empty_syringe.png", syringe())
png(items / "regenerative_blood_sample.png", syringe(BLOOD))
png(items / "formula_syringe.png", syringe(FORMULA))
png(items / "isolated_catalyst.png", catalyst())
png(items / "buffered_saline.png", vial(SALINE))
png(items / "unstable_compound.png", vial(COMPOUND, CRYSTAL[3]))
png(items / "formula_vial.png", vial(FORMULA, FORMULA_GLOW))
png(items / "shanti_strain.png", strain_vial())
png(items / "shanti_cure.png", cure_vial())

blocks = textures / "block"
steel, copper = (150, 158, 166), (184, 110, 78)
png(blocks / "centrifuge_side.png", machine_face(steel, steel))
png(blocks / "centrifuge_top.png", machine_face(steel, (120, 128, 136, 255), "top"))
png(blocks / "centrifuge_front.png", machine_face(steel, steel, "centrifuge"))
png_strip(blocks / "centrifuge_front_on.png", [machine_face(steel, steel, "centrifuge", True, f) for f in range(8)], 2)
png(blocks / "synthesis_station_side.png", machine_face(copper, copper))
png(blocks / "synthesis_station_top.png", machine_face(copper, (150, 86, 60, 255), "top"))
png(blocks / "synthesis_station_front.png", machine_face(copper, copper, "station"))
png_strip(blocks / "synthesis_station_front_on.png", [machine_face(copper, copper, "station", True, f) for f in range(8)], 3)

png(textures / "mob_effect/drained.png", drained())
png(textures / "mob_effect/radiation_sickness.png", radiation())
png(textures / "mob_effect/shanti_strain.png", shanti_icon())
print("PASS: wrote 8 item, 8 block and 3 effect textures")


# ----------------------------------------------------------------------
# Cryochamber: steel frame, frosted glass, a glowing base plate and an item icon.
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


def cryo_item():
    pixels = blank()
    for y in range(1, 15):
        for x in range(4, 12):
            edge = x in (4, 11) or y in (1, 14)
            put(pixels, x, y, (90, 98, 110, 255) if edge else (150, 210, 235, 255) if y < 12 else CRYSTAL[2])
    for y in range(4, 11):
        put(pixels, 7, y, (60, 70, 90, 255)); put(pixels, 8, y, (60, 70, 90, 255))  # the sleeper's silhouette
    put(pixels, 7, 3, (60, 70, 90, 255)); put(pixels, 8, 3, (60, 70, 90, 255))
    return pixels


png(blocks / "cryochamber_frame.png", cryo_frame())
png(blocks / "cryochamber_glass.png", cryo_glass())
png(blocks / "cryochamber_base.png", cryo_base())
png(items / "cryochamber.png", cryo_item())
print("PASS: wrote cryochamber frame, glass, base and item textures")
