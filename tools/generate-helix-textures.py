"""Generate the Helixite ladder's textures (Trello #248): the Block of Helixite, Eclipsed Helixite, Helixite Glass,
the Helixite Lamp, the Helix Coil, the Overcharged Coil and the Corona Cell (charged and spent). Standard library only.

Run: py -3 tools/generate-helix-textures.py
Output is deterministic, so regenerating does not change committed files.

One palette with the shard and the ores: Helixite teal with violet depth; the Eclipse's corona is white-gold over a
near-black crystal, like the eclipsed sun. Light falls from the top left, as on vanilla blocks.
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
NIGHT = [(10, 14, 20), (18, 28, 36), (28, 44, 54), (40, 64, 74)]
COPPER = [(110, 52, 34), (156, 74, 50), (192, 107, 79), (231, 140, 98), (255, 190, 150)]
GOLD = [(120, 84, 14), (176, 132, 28), (226, 186, 52), (255, 232, 110), (255, 250, 210)]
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

def coil(wire, core, glow_core=False):
    # A spool standing upright: the crystal rod's point showing at the top, tight turns of wire round its middle (each
    # turn lit on its left, shadowed on its right, a dark line between turns), and an iron foot.
    px = blank()
    for y in range(1, 4):  # the rod's point
        half = (y - 1) // 1
        for x in range(7 - min(half, 1), 9 + min(half, 1)):
            k = 0.95 if x <= 7 else 0.6
            px[y][x] = [*ramp(core, k if not glow_core else 1.0), 255]
    for y in range(4, 12):  # the windings
        turn = (y - 4) % 2
        for x in range(4, 12):
            k = 1 - (x - 4) / 8
            k = 0.25 + 0.7 * k if turn == 0 else 0.12 + 0.5 * k
            px[y][x] = [*ramp(wire, k), 255]
        px[y][3] = [*wire[0], 255] if turn == 1 else [0, 0, 0, 0]
        px[y][12] = [*wire[0], 255] if turn == 1 else [0, 0, 0, 0]
    for x in range(5, 11):  # a glimpse of the core through the top turn
        px[4][x] = [*ramp(core, 0.9 - (x - 5) / 8), 255]
    for y in (12, 13):  # the iron foot
        for x in range(3, 13):
            k = 0.9 - (x - 3) / 12 - (0.3 if y == 13 else 0)
            px[y][x] = [*ramp(IRON, k), 255]
    if glow_core:
        for x, y in ((7, 1), (8, 2), (7, 2)):
            px[y][x] = [*CORONA[3], 255]
        for x, y in ((5, 1), (10, 1), (3, 3), (12, 2)):
            px[y][x] = [*CORONA[2], 220]
    else:
        px[2][7] = [*TEAL[4], 255]
        px[3][8] = [*VIOLET[2], 255]
    return px


def scanner():
    # A Company-grey wand held upright: an iron grip at the foot, a lead body with a teal readout, and a Helixite
    # tuning fork at the top whose tines carry a white-gold spark.
    px = blank()
    for y in range(10, 15):  # the grip, wrapped
        for x in range(6, 10):
            k = 0.75 - (x - 6) / 6 - (0.2 if y % 2 else 0)
            px[y][x] = [*ramp(IRON, k), 255]
    for y in range(5, 10):  # the body
        for x in range(5, 11):
            k = 0.95 - (x - 5) / 7
            px[y][x] = [*ramp(LEAD, k), 255]
    for y in (6, 7, 8):  # the readout
        for x in (6, 7, 8, 9):
            px[y][x] = [*TEAL[3 if (x + y) % 3 else 4], 255]
    px[7][8] = [*CORONA[3], 255]
    for y in range(1, 5):  # the fork's two tines
        for x in (5, 10):
            px[y][x] = [*ramp(TEAL, 0.9 if x == 5 else 0.55), 255]
    for x in range(5, 11):
        px[4][x] = [*ramp(TEAL, 0.8 - (x - 5) / 10), 255]
    px[1][5] = [*CORONA[3], 255]
    px[0][10] = [*CORONA[2], 200]
    px[2][7] = [*CORONA[2], 160]
    px[3][8] = [*CORONA[1], 120]
    return px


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
png(textures / "block/helixite_glass.png", [glass()])
LAMP_FRAMES = 16
png(textures / "block/helixite_lamp.png", [lamp(f, LAMP_FRAMES) for f in range(LAMP_FRAMES)])
animation(textures / "block/helixite_lamp.png.mcmeta", 4)
png(textures / "item/helix_coil.png", [coil(COPPER, TEAL)])
png(textures / "item/overcharged_coil.png", [coil(GOLD, [CORONA[1], CORONA[2], CORONA[3]], glow_core=True)])
png(textures / "item/corona_cell.png", [cell(True)])
png(textures / "item/corona_cell_spent.png", [cell(False)])
png(textures / "item/trace_scanner.png", [scanner()])
# ---------------------------------------------------------------- the meteor machines (Trello #250)

def plate(seed):
    """A riveted Company-grey steel plate with a dark frame, light from the top left."""
    rng = random.Random(seed)
    px = blank()
    for y in range(16):
        for x in range(16):
            if x in (0, 15) or y in (0, 15):
                px[y][x] = [*IRON[0], 255]
            else:
                k = 0.55 + 0.15 * (1 - (x + y) / 30) + rng.uniform(-0.04, 0.04)
                px[y][x] = [*ramp(LEAD, k), 255]
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        px[y][x] = [*LEAD[4], 255]
    return px


def radar_top(frame=None, frames=16):
    """The dish from above: rings round a feed horn; working, a teal sweep turns with a fading wake and blips."""
    px = plate(11)
    for y in range(1, 15):
        for x in range(1, 15):
            d = math.hypot(x - 7.5, y - 7.5)
            if d < 6.6:
                base = ramp(NIGHT, 0.35 + 0.25 * (1 - d / 6.6))
                if abs(d - 4.4) < 0.45 or abs(d - 2.3) < 0.45:
                    base = ramp(TEAL, 0.25) if frame is None else ramp(TEAL, 0.45)
                px[y][x] = [*base, 255]
            elif d < 7.4:
                px[y][x] = [*ramp(LEAD, 0.85 - 0.4 * (y / 15)), 255]
    if frame is not None:
        sweep = frame / frames * 2 * math.pi
        for y in range(1, 15):
            for x in range(1, 15):
                d = math.hypot(x - 7.5, y - 7.5)
                if d >= 6.6 or d < 0.8:
                    continue
                a = (math.atan2(y - 7.5, x - 7.5) - sweep) % (2 * math.pi)
                behind = (2 * math.pi - a) if a > math.pi else None
                if a < 0.35 or a > 2 * math.pi - 0.15:
                    px[y][x] = [*TEAL[4], 255]
                elif behind is not None and behind < 1.6:
                    k = 1 - behind / 1.6
                    px[y][x] = [*lerp(px[y][x][:3], TEAL[3], 0.7 * k), 255]
        for bx, by, at in ((4, 4, 0.2), (11, 9, 0.55), (6, 12, 0.8)):
            age = (frame / frames - at) % 1
            if age < 0.35:
                px[by][bx] = [*lerp(CORONA[3], CORONA[1], age / 0.35), 255]
    px[7][7] = px[8][8] = [*CORONA[2], 255]
    return px


def radar_side(lit=None):
    """A grille with a warning lamp at the top; working, the lamp blinks red and the grille glows teal."""
    px = plate(12)
    for y in range(5, 13):
        for x in range(3, 13):
            if y % 2 == 1:
                px[y][x] = [*IRON[0], 255]
            elif lit:
                px[y][x] = [*ramp(TEAL, 0.25 + 0.1 * ((x + y) % 3 == 0)), 255]
    for x in (6, 7, 8, 9):
        for y in (2, 3):
            on = lit == 2
            px[y][x] = [255, 70, 50, 255] if on else ([120, 30, 26, 255] if lit else [70, 30, 30, 255])
    if lit == 2:
        px[2][7] = [255, 200, 170, 255]
    return px


def deflector_top(frame=None, frames=12):
    """A Helixite lens in a gold collar; armed, it breathes white-gold with a turning glint."""
    px = plate(13)
    glow = 0 if frame is None else 0.5 + 0.5 * math.sin(frame / frames * 2 * math.pi)
    for y in range(1, 15):
        for x in range(1, 15):
            d = math.hypot(x - 7.5, y - 7.5)
            if d < 5.2:
                if frame is None:
                    c = ramp(TEAL, 0.15 + 0.35 * (1 - d / 5.2) + (0.15 if x + y < 13 else 0))
                else:
                    c = ramp([TEAL[3], CORONA[2], CORONA[3]], min(1, 0.3 + 0.6 * (1 - d / 5.2) + 0.3 * glow))
                px[y][x] = [*c, 255]
            elif d < 6.6:
                px[y][x] = [*ramp(GOLD, 0.85 - 0.5 * (y / 15)), 255]
    if frame is not None:
        a = frame / frames * 2 * math.pi
        for r in (2.0, 3.0, 4.0):
            x, y = round(7.5 + r * math.cos(a)), round(7.5 + r * math.sin(a))
            px[y][x] = [255, 255, 245, 255]
    return px


def deflector_side(frame=None, frames=12):
    """The Overcharged Coil behind a slot window, between lightning-rod copper rails; armed, light climbs the coil."""
    px = plate(14)
    for y in range(2, 14):
        for x in (2, 13):
            px[y][x] = [*ramp(COPPER, 0.8 if x == 2 else 0.4), 255]
    for y in range(3, 13):
        for x in range(5, 11):
            turn = (y - 3) % 2
            k = 0.3 + 0.5 * (1 - (x - 5) / 6) if turn == 0 else 0.15 + 0.3 * (1 - (x - 5) / 6)
            c = ramp(GOLD, k)
            if frame is not None:
                pulse = 12 - (frame / frames) * 10
                near = abs(y - pulse)
                if near < 2:
                    c = lerp(c, CORONA[3], 0.8 - 0.35 * near)
            px[y][x] = [*c, 255]
    return px


def bottom():
    px = plate(15)
    for y in range(5, 11):
        for x in range(5, 11):
            if (x + y) % 2 == 0:
                px[y][x] = [*IRON[1], 255]
    return px


png(textures / "block/meteor_radar_top.png", [radar_top()])
png(textures / "block/meteor_radar_top_on.png", [radar_top(f, 16) for f in range(16)])
animation(textures / "block/meteor_radar_top_on.png.mcmeta", 2, interpolate=False)
png(textures / "block/meteor_radar_side.png", [radar_side()])
png(textures / "block/meteor_radar_side_on.png", [radar_side(2), radar_side(1)])
animation(textures / "block/meteor_radar_side_on.png.mcmeta", 10, interpolate=False)
png(textures / "block/meteor_radar_bottom.png", [bottom()])
png(textures / "block/meteor_deflector_top.png", [deflector_top()])
png(textures / "block/meteor_deflector_top_on.png", [deflector_top(f, 12) for f in range(12)])
animation(textures / "block/meteor_deflector_top_on.png.mcmeta", 3)
png(textures / "block/meteor_deflector_side.png", [deflector_side()])
png(textures / "block/meteor_deflector_side_on.png", [deflector_side(f, 12) for f in range(12)])
animation(textures / "block/meteor_deflector_side_on.png.mcmeta", 2, interpolate=False)
png(textures / "block/meteor_deflector_bottom.png", [bottom()])

print("PASS: wrote the Helixite block, eclipsed block, glass, lamp, coils and Corona Cell textures")
