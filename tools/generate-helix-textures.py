"""Generate the Helixite ladder's textures (Trello #248): the Block of Helixite, Eclipsed and Ringfire Helixite, Helixite Glass,
the Helixite Lamp and the Corona Cell (charged and spent). Standard library only. The coils and the Trace Scanner are drawn by
tools/generate-item-icons.py, the Fallfinder and the Sky Shield by tools/generate-machines.py.

Run: py -3 tools/generate-helix-textures.py
Output is deterministic, so regenerating does not change committed files.

One palette with the shard and the ores: Helixite teal with violet depth; the Eclipse's corona is white-gold over a
near-black crystal, like the eclipsed sun; a ring of fire's is that gold gone to flame. Light falls from the top left, as on vanilla blocks.
"""
import math
import pathlib
import random
import struct
import zlib

root = pathlib.Path(__file__).resolve().parents[1]
textures = root / "src/main/resources/assets/heroesevolved/textures"

TEAL = [(22, 58, 70), (34, 92, 104), (52, 156, 160), (96, 222, 208), (184, 255, 240)]
VIOLET = [(58, 40, 112), (90, 62, 162), (120, 84, 200), (168, 136, 236)]
CORONA = [(122, 74, 24), (243, 176, 74), (255, 216, 106), (255, 244, 214)]
FIRE = [(92, 22, 10), (196, 58, 16), (255, 128, 34), (255, 196, 84), (255, 244, 206)]
NIGHT = [(10, 14, 20), (18, 28, 36), (28, 44, 54), (40, 64, 74)]
COPPER = [(110, 52, 34), (156, 74, 50), (192, 107, 79), (231, 140, 98), (255, 190, 150)]
LEAD = [(42, 46, 56), (64, 70, 82), (92, 100, 114), (132, 140, 154), (176, 184, 196)]
IRON = [(40, 44, 50), (62, 68, 76), (92, 98, 106), (140, 146, 152)]


def png(path, frames):
    """Writes frames (each a 16x16 grid of RGBA lists) stacked top to bottom, as Minecraft animates them."""
    rows = [row for frame in frames for row in frame]
    raw = b"".join(b"\x00" + bytes(max(0, min(255, int(round(c)))) for pixel in row for c in pixel) for row in rows)

    def chunk(kind, payload):
        return struct.pack(">I", len(payload)) + kind + payload + struct.pack(">I", zlib.crc32(kind + payload) & 0xFFFFFFFF)

    header = struct.pack(">IIBBBBB", 16, 16 * len(frames), 8, 6, 0, 0, 0)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def animation(path, frametime, interpolate=True):
    path.write_text('{\n  "animation": {\n    "frametime": %d,\n    "interpolate": %s\n  }\n}\n'
                    % (frametime, "true" if interpolate else "false"), encoding="utf-8", newline="\n")


def blank(color=(0, 0, 0, 0)):
    return [[list(color) for _ in range(16)] for _ in range(16)]


def lerp(a, b, k):
    return tuple(a[i] + (b[i] - a[i]) * k for i in range(3))


def ramp(colors, k):
    """A colour k (0..1) of the way along a palette."""
    k = max(0.0, min(1.0, k)) * (len(colors) - 1)
    i = min(int(k), len(colors) - 2)
    return lerp(colors[i], colors[i + 1], k - i)


# ---------------------------------------------------------------- the blocks

def gem(x, y, seed_noise):
    """Shade of one pixel of a cut gem tile: four facets in a bevelled rim, each split on its diagonal into a lit half
    (toward the top left) and a deep half, with a bright ridge along the split. Returns 0 (deep) to 1 (lit), or None
    on the rim and seams."""
    if x in (0, 15) or y in (0, 15) or x == 8 or y == 8:
        return None
    fx = x - 1 if x < 8 else x - 9
    fy = y - 1 if y < 8 else y - 9
    along = fx + fy  # 0 at the facet's lit corner, 12 at its deep one
    across = fx - fy
    if abs(across) <= 0:
        k = 0.95  # the ridge
    elif across < 0:
        k = 0.78 - along / 20  # the lit half
    else:
        k = 0.45 - along / 26  # the deep half
    return max(0.0, min(1.0, k + seed_noise))


def helixite_block():
    rng = random.Random(7)
    px = blank((0, 0, 0, 255))
    palette = [TEAL[0], TEAL[1], TEAL[2], TEAL[3], TEAL[4]]
    for y in range(16):
        for x in range(16):
            k = gem(x, y, rng.uniform(-0.05, 0.05))
            if k is None:
                c = TEAL[3] if (x == 0 or y == 0) else TEAL[2] if (x == 8 or y == 8) and not (x == 15 or y == 15) else TEAL[0]
                if (x == 8 or y == 8) and x not in (0, 15) and y not in (0, 15):
                    c = TEAL[0] if (x == 8 and y > 8) or (y == 8 and x > 8) else TEAL[1]
            else:
                c = ramp(palette, k)
            px[y][x] = [*c, 255]
    # violet deep in each facet's dark half, and a white glint at each lit corner
    for ox in (1, 9):
        for oy in (1, 9):
            px[oy + 5][ox + 6][:3] = VIOLET[2]
            px[oy + 6][ox + 5][:3] = VIOLET[1]
            px[oy + 6][ox + 6][:3] = VIOLET[0]
            px[oy][ox][:3] = TEAL[4]
            px[oy][ox + 1][:3] = (230, 255, 250)
    return px


def eclipsed(frame, frames):
    # The covered sun on every face: a black disc with a white-gold ring of corona and rays fanning out across
    # near-black crystal to a burning rim. The corona breathes slowly; the rays turn a little.
    breath = 0.5 + 0.5 * math.sin(2 * math.pi * frame / frames)
    turn = 2 * math.pi * frame / frames / 8
    rng = random.Random(11)
    px = blank((0, 0, 0, 255))
    cx = cy = 7.5
    for y in range(16):
        for x in range(16):
            dx, dy = x - cx, y - cy
            r = math.hypot(dx, dy)
            a = math.atan2(dy, dx) + turn
            base = ramp(NIGHT, 0.55 - r / 18 + rng.uniform(-0.04, 0.04))
            if r < 3.6:
                c = lerp(NIGHT[0], (4, 6, 10), 0.5)  # the moon's disc
                if r > 2.9:
                    c = lerp(c, CORONA[1], 0.25)
            elif r < 4.9:
                c = lerp(CORONA[2], CORONA[3], 0.4 + 0.6 * breath)  # the ring
            else:
                ray = max(0.0, math.cos(a * 6)) ** 3 * max(0.0, 1 - (r - 4.9) / 4.2)
                c = lerp(base, CORONA[2], ray * (0.55 + 0.35 * breath))
            if x in (0, 15) or y in (0, 15):
                c = lerp(CORONA[1], CORONA[3] if (x == 0 or y == 0) else CORONA[0], 0.5 + 0.3 * breath)
            px[y][x] = [*c, 255]
    for x, y in ((0, 0), (15, 15), (0, 15), (15, 0)):
        px[y][x][:3] = VIOLET[2]
    return px


def ringfire(frame, frames):
    # The ring of fire on every face: a small black moon, a whole ring of white-hot sun round it, and flames standing off the
    # ring that lick and turn. The crystal behind has gone to embers, and its rim to flame.
    t = 2 * math.pi * frame / frames
    rng = random.Random(29)
    px = blank((0, 0, 0, 255))
    cx = cy = 7.5
    for y in range(16):
        for x in range(16):
            dx, dy = x - cx, y - cy
            r = math.hypot(dx, dy)
            a = math.atan2(dy, dx)
            grain = rng.uniform(-0.05, 0.05)
            # How far each flame stands off the ring there: five that turn one way over three that turn the other.
            tall = 1.0 + 1.5 * max(0.0, math.sin(a * 5 + t)) + 1.1 * max(0.0, math.sin(a * 3 - t + 1.1))
            if r < 3.0:
                c = lerp((6, 5, 8), FIRE[0], 0.55 if r > 2.4 else 0.0)
            elif r < 4.6:
                c = lerp(FIRE[4], FIRE[3], max(0.0, min(1.0, (r - 3.4) / 1.6 + 0.25 * math.sin(a * 4 + t))))
            elif r < 4.6 + tall:
                c = ramp(FIRE[1:4][::-1], (r - 4.6) / tall)
            else:
                c = lerp((22, 10, 12), FIRE[0], max(0.0, 0.62 - (r - 5) / 9 + grain))
            if x in (0, 15) or y in (0, 15):
                k = 0.5 + 0.5 * math.sin((x + y) * 0.7 - t)
                c = lerp(FIRE[2], FIRE[3] if (x == 0 or y == 0) else FIRE[1], 0.35 + 0.5 * k)
            px[y][x] = [*c, 255]
    for x, y in ((0, 0), (15, 15), (0, 15), (15, 0)):
        px[y][x][:3] = CORONA[3]
    return px


def glass():
    # Clear glass with Helixite dust in it: a faint teal tint, a crystal frame lit top-left, two glints and a violet pip
    # at each corner.
    px = blank((96, 222, 208, 48))
    for i in range(16):
        px[0][i] = [*TEAL[4], 210]
        px[i][0] = [*TEAL[4], 210]
        px[15][i] = [*TEAL[2], 200]
        px[i][15] = [*TEAL[2], 200]
    for x, y in ((0, 0), (15, 0), (0, 15), (15, 15)):
        px[y][x] = [*VIOLET[2], 255]
    for i in range(4):
        px[3 + i][4 + i] = [*TEAL[4], 120]
        px[4 + i][4 + i] = [*TEAL[3], 70]
    for i in range(3):
        px[10 + i][9 + i] = [*TEAL[4], 110]
    return px


def lamp(frame, frames):
    # Four crystal panes in a gunmetal cage, their light slowly breathing: brightest at each pane's heart.
    breath = 0.5 + 0.5 * math.sin(2 * math.pi * frame / frames)
    px = blank((0, 0, 0, 255))
    for y in range(16):
        for x in range(16):
            if x in (0, 15) or y in (0, 15):
                c = IRON[2] if (x == 0 or y == 0) else IRON[0]
            elif x in (7, 8) or y in (7, 8):
                c = IRON[3] if (x == 7 or y == 7) else IRON[1]
            else:
                cx = 3.5 if x < 7 else 11.5
                cy = 3.5 if y < 7 else 11.5
                d = math.hypot(x - cx, y - cy) / 3.6
                k = max(0.0, 1 - d) * (0.75 + 0.25 * breath) + 0.18
                c = ramp([TEAL[2], TEAL[3], TEAL[4], (236, 255, 250)], k)
                if (x + y) % 5 == 0 and d > 0.6:
                    c = lerp(c, VIOLET[3], 0.35)
            px[y][x] = [*c, 255]
    for x, y in ((0, 0), (15, 0), (0, 15), (15, 15)):
        px[y][x] = [*IRON[3], 255]
    return px


# ---------------------------------------------------------------- the items

def cell(charged):
    # A capsule: lead caps top and bottom, a band of copper at each, a leaded-glass body with the corona sealed in
    # (a white-gold core and a halo round it), or, spent, an ash-dark core.
    px = blank()
    for y in range(1, 15):
        for x in range(4, 12):
            edge = x in (4, 11)
            if y in (1, 2) or y in (13, 14):
                k = 0.9 if x <= 6 else 0.6 if x <= 9 else 0.3
                if y in (1, 14) and edge:
                    continue
                px[y][x] = [*ramp(LEAD, k - (0.25 if y in (2, 14) else 0)), 255]
            elif y in (3, 12):
                px[y][x] = [*ramp(COPPER, 0.85 if x <= 6 else 0.55 if x <= 9 else 0.25), 255]
            else:
                glass_tint = (214, 170, 90)
                if edge:
                    px[y][x] = [*lerp(glass_tint, (255, 236, 190), 0.6 if x == 4 else 0.1), 230]
                    continue
                cx, cy = 7.5, 7.5
                d = math.hypot((x - cx) * 1.25, (y - cy) * 0.75) / 3.2
                if charged:
                    k = max(0.0, 1 - d)
                    c = ramp([CORONA[0], CORONA[1], CORONA[2], CORONA[3]], 0.15 + 0.85 * k)
                    px[y][x] = [*c, 255]
                else:
                    k = max(0.0, 1 - d)
                    c = ramp([NIGHT[0], NIGHT[1], (58, 52, 48)], 0.2 + 0.6 * k)
                    px[y][x] = [*c, 255]
    # the glass's lit streak down its left side
    for y in range(5, 11):
        px[y][5] = [*lerp(px[y][5][:3], (255, 255, 240), 0.45 if charged else 0.25), 255]
    return px


png(textures / "block/helixite_block.png", [helixite_block()])
ECLIPSED_FRAMES = 12
png(textures / "block/eclipsed_helixite.png", [eclipsed(f, ECLIPSED_FRAMES) for f in range(ECLIPSED_FRAMES)])
animation(textures / "block/eclipsed_helixite.png.mcmeta", 5)
png(textures / "block/ringfire_helixite.png", [ringfire(f, ECLIPSED_FRAMES) for f in range(ECLIPSED_FRAMES)])
animation(textures / "block/ringfire_helixite.png.mcmeta", 3)
png(textures / "block/helixite_glass.png", [glass()])
LAMP_FRAMES = 16
png(textures / "block/helixite_lamp.png", [lamp(f, LAMP_FRAMES) for f in range(LAMP_FRAMES)])
animation(textures / "block/helixite_lamp.png.mcmeta", 4)
png(textures / "item/corona_cell.png", [cell(True)])
png(textures / "item/corona_cell_spent.png", [cell(False)])

print("PASS: wrote the Helixite block, eclipsed and ringfire blocks, glass, lamp and Corona Cell textures")
