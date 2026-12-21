"""The Living Seal's artwork that ships as files: the Riftbrand effect icon (a violet seal-sigil, three orbit rings
round a white fracture) and its boss bar (client/SealBossBar): a crystal blade under the Dragon's spread wings, shards
of Starfall hanging under it, and the Seal over the middle, three orbit rings round a star in a hole of void, with a
socket on the wings for each of the four knots. Everything else the fight shows is drawn in code (SealArt). No external
artwork and no image library: the PNGs are written with zlib alone, so it runs on any Python 3.

The bar must never hint at anyone but the Dragon: violet, void, crystal and bone only.

Run with: python3 tools/generate-seal-assets.py   (py -3 on Windows)
"""
from pathlib import Path
import math, struct, sys, zlib
sys.path.insert(0, str(Path(__file__).resolve().parent))
from bar_canvas import Canvas, CHANNEL, mix

ROOT = Path(__file__).resolve().parents[1]
assets = ROOT / 'src/main/resources/assets/heroesevolved'


def png(path, w, h, pixels):
    """pixels: list of rows of (r, g, b, a)."""
    raw = b''.join(b'\x00' + bytes(c for px in row for c in px) for row in pixels)
    def chunk(kind, data):
        return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data) & 0xffffffff)
    data = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 6, 0, 0, 0)) \
        + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b'')
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(data)


SEAL = (167, 138, 242)
FRACTURE = (240, 242, 220)
VOID = (27, 16, 48)

def riftbrand():
    n = 18
    img = [[(0, 0, 0, 0) for _ in range(n)] for _ in range(n)]
    def put(x, y, col, a):
        if 0 <= x < n and 0 <= y < n:
            r, g, b, old = img[y][x]
            if a > old:
                img[y][x] = (*col, a)
    c = (n - 1) / 2
    # A dark disc behind it, so it reads on any background.
    for y in range(n):
        for x in range(n):
            d = math.hypot(x - c, y - c)
            if d < 8.2:
                put(x, y, VOID, int(200 * min(1, (8.2 - d) / 1.5)))
    # Three orbit rings, tilted.
    for ring, (rx, ry, tilt) in enumerate([(7.2, 3.2, .5), (6.4, 3.6, -.6), (5.0, 5.0, 0)]):
        for k in range(200):
            a = k / 200 * math.tau
            px, py = math.cos(a) * rx, math.sin(a) * ry
            qx = px * math.cos(tilt) - py * math.sin(tilt)
            qy = px * math.sin(tilt) + py * math.cos(tilt)
            put(round(c + qx), round(c + qy), SEAL, 255 if ring < 2 else 190)
    # A white fracture through the middle.
    for (x0, y0, x1, y1) in [(5, 4, 9, 9), (9, 9, 8, 13), (9, 9, 13, 11)]:
        steps = 20
        for i in range(steps + 1):
            t = i / steps
            put(round(x0 + (x1 - x0) * t), round(y0 + (y1 - y0) * t), FRACTURE, 255)
    put(9, 9, FRACTURE, 255); put(8, 9, FRACTURE, 255); put(9, 8, FRACTURE, 255)
    png(assets / 'textures/mob_effect/riftbrand.png', n, n, img)


# ---- its boss bar (client/SealBossBar) ----
# 256 x 48, the channel at x 24..232, y 30..36 like every painted bar. Numbers SealBossBar shares: the emblem's centre,
# its three rings (for the sparks that orbit them), the four knot sockets and the phase marks at each third.
EMBLEM = (128, 14)
RINGS = [(17, 5, .5), (17, 5, -.5), (26, 3.5, 0)]
SOCKETS = [(100, 17), (70, 15), (156, 17), (186, 15)]
THIRDS = [CHANNEL[0] + CHANNEL[2] * i // 3 for i in (1, 2)]

OUTLINE = (14, 8, 26)
RECESS = (10, 6, 18)
CRYSTAL = [(222, 212, 252), (170, 150, 232), (128, 106, 206), (98, 78, 176), (76, 58, 146), (58, 42, 112), (40, 28, 80)]
MEMBRANE, MEMBRANE_LIT = (46, 31, 76), (76, 56, 118)
BONE, BONE_LIT, BONE_DARK = (124, 108, 156), (184, 172, 214), (74, 62, 100)
VOID_CORE, VOID_RIM = (8, 4, 18), (52, 36, 92)


def seal_bar():
    frame, glow = Canvas(), Canvas()
    cx0, cy0, cw, ch = CHANNEL

    # The wings: a dragon's spread wings, wrist high, four fingers fanning down to rest on the blade.
    def wing(side):
        def X(x): return x if side < 0 else 256 - x
        shoulder, wrist, tip = (110, 13), (86, 6), (28, 22)
        fingers = [(50, 25), (70, 25), (92, 25)]
        root = (118, 26)
        lead = frame.curve(wrist, (52, 7), tip, 30)
        edge = [tip]
        for a, b in zip([tip] + fingers, fingers + [root]):
            edge += frame.curve(a, ((a[0] + b[0]) / 2, min(a[1], b[1]) - 5), b, 16)[1:]
        outline = [shoulder, wrist] + lead[1:] + edge[1:]
        pts = [(X(x), y) for x, y in outline]
        def membrane(x, y):
            u = (x if side < 0 else 256 - x)
            # Lit toward the leading edge, darker toward the trailing scallops.
            lead_y = 6 + (22 - 6) * max(0, min(1, (86 - u) / 58)) if u < 86 else 6 + (u - 86) * 7 / 24
            frame.put(x, y, mix(MEMBRANE_LIT, MEMBRANE, (y - lead_y) / 10))
        frame.polygon(pts, membrane)
        # The trailing edge: a dark seam along each scallop.
        frame.polyline([(X(x), y) for x, y in edge], lambda x, y, t: frame.put(x, y, OUTLINE))
        # Finger bones from the wrist to each scallop's point, then the arm and the leading finger.
        for f in fingers:
            frame.line(X(wrist[0]), wrist[1], X(f[0]), f[1], lambda x, y, t: frame.put(x, y, mix(BONE, BONE_DARK, t)))
        frame.polyline([(X(x), y) for x, y in lead], lambda x, y, t: frame.put(x, y, BONE_LIT))
        frame.polyline([(X(x), y + 1) for x, y in lead], lambda x, y, t: frame.put(x, y, BONE) if frame.get(x, y)[:3] != BONE_LIT else None)
        frame.line(X(shoulder[0]), shoulder[1], X(wrist[0]), wrist[1], lambda x, y, t: (frame.put(x, y, BONE_LIT), frame.put(x, y + 1, BONE)))
        # The wrist knuckle and its small hooked claw.
        frame.rect(min(X(85), X(87)), 5, max(X(85), X(87)), 7, BONE_LIT)
        frame.put(X(86), 6, (226, 218, 246))
        for (x, y) in ((86, 4), (85, 3), (84, 2), (83, 2)):
            frame.put(X(x), y, BONE_LIT if y > 2 else BONE)
    wing(-1)
    wing(1)

    # The blade: a long crystal under the wings, faceted and pointed at both ends.
    def blade_row(y, x):
        """The crystal's shade at row y (26..40)."""
        if y in (26, 40): return OUTLINE
        k = (y - 27) / 12
        c = CRYSTAL[min(len(CRYSTAL) - 1, int(k * len(CRYSTAL)))]
        # Facets: a lighter slant every 11 pixels.
        if (x + (y - 27)) % 11 == 0: c = mix(c, (236, 230, 255), .35)
        return c
    for x in range(20, 237):
        for y in range(26, 41):
            frame.put(x, y, blade_row(y, x))
    for i in range(16):
        h = 7 * (i + 1) / 16
        for side, x in ((-1, 4 + i), (1, 252 - i)):
            for y in range(int(round(33 - h)), int(round(33 + h)) + 1):
                edge = abs(y - 33) >= h - .6
                upper = y < 33
                c = OUTLINE if edge else (mix(CRYSTAL[1], CRYSTAL[3], abs(y - 33) / 7) if upper else mix(CRYSTAL[4], CRYSTAL[6], abs(y - 33) / 7))
                if y == 33 and not edge: c = CRYSTAL[0]
                frame.put(x, y, c)
    # The channel, recessed into the blade.
    frame.rect(cx0 - 1, cy0 - 1, cx0 + cw, cy0 + ch, OUTLINE)
    frame.rect(cx0, cy0, cx0 + cw - 1, cy0 + ch - 1, RECESS)
    # Fracture-white marks at each third, where its phases turn.
    for x in THIRDS:
        for y in (27, 28, 38, 39):
            frame.put(x, y, (240, 242, 220))

    # Shards of Starfall hanging under the blade, longest toward the middle.
    for i, x in enumerate(range(30, 227, 11)):
        if abs(x - 128) < 8: continue
        n = 3 + (i * 7) % 3 + (1 if abs(x - 128) < 60 else 0)
        for k in range(n):
            w = 1 if k < n - 2 else 0
            for dx in range(-w, w + 1):
                frame.put(x + dx, 41 + k, CRYSTAL[1] if dx < 0 else CRYSTAL[3] if dx > 0 else CRYSTAL[2] if k < n - 1 else (236, 230, 255))

    # The Seal over the middle, where it is in the fight: three orbit rings round a star on the Dragon's chest, a keel of
    # dark scales between the wings (nothing round and spoked, so it never reads as a wheel or a dial).
    ex, ey = EMBLEM
    chest = [(128, 0), (139, 4), (147, 12), (146, 21), (137, 27), (128, 29), (119, 27), (110, 21), (109, 12), (117, 4)]
    def scales(x, y):
        band = y // 3
        lit = (x + (band % 2) * 2) % 4 in (1, 2) and y % 3 == 0
        shade = mix((44, 30, 72), (22, 14, 38), abs(x - 128) / 19 + max(0, y - 14) / 30)
        frame.put(x, y, mix(shade, (84, 66, 128), .55) if lit else shade)
    frame.polygon(chest, scales)
    frame.polyline(chest + chest[:1], lambda x, y, t: frame.put(x, y, OUTLINE))
    for front in (False, True):
        for (rx, ry, tilt) in RINGS:
            for (x, y, a) in frame.ellipse(ex, ey, rx, ry, tilt):
                if (math.sin(a) > 0) != front: continue
                frame.put(x, y, (232, 224, 255) if front else (104, 84, 168))
                glow.glow(x, y, 255 if front else 80)
        if not front:
            # The star, a four-pointed spark taller than wide, sits between the rings' back and front halves.
            for dx in range(-6, 7):
                for dy in range(-8, 9):
                    body = abs(dx) / 2.5 + abs(dy) / 2.5 <= 1
                    ray = (abs(dx) <= (1 if abs(dy) <= 3 else 0) and abs(dy) <= 8) or (abs(dy) <= (1 if abs(dx) <= 2 else 0) and abs(dx) <= 6)
                    if ray or body:
                        d = max(abs(dx) / 6, abs(dy) / 8)
                        frame.put(ex + dx, ey + dy, (255, 255, 255) if body else mix((246, 240, 255), (184, 166, 240), d))
                        glow.glow(ex + dx, ey + dy, 255 if body else 255 - 120 * d)

    # A socket for each knot on the wings: SealBossBar lights the ones still standing.
    for (sx, sy) in SOCKETS:
        for dy in range(-3, 4):
            for dx in range(-3, 4):
                d = abs(dx) + abs(dy)
                if d <= 3:
                    frame.put(sx + dx, sy + dy, OUTLINE if d == 3 else BONE if d == 2 else RECESS)

    frame.outline(OUTLINE)
    frame.save(assets / 'textures/gui/seal_bar.png')
    glow.save(assets / 'textures/gui/seal_bar_glow.png')
    return frame, glow


riftbrand()
bar = seal_bar()
print('wrote textures/mob_effect/riftbrand.png, textures/gui/seal_bar.png and seal_bar_glow.png')
if '--preview' in sys.argv:
    from bar_canvas import preview
    out = Path(sys.argv[sys.argv.index('--preview') + 1])
    for name, colour in (('violet', (167, 138, 242)), ('blue', (127, 176, 255)), ('ember', (255, 90, 110)), ('white', (240, 242, 220))):
        preview(*bar, colour, .62, out / f'seal-{name}.png')
