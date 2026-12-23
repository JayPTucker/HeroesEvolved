"""The Living Seal's own hide and the plates it is sealed in (entity/client/SealBody).

    py -3 tools/generate-seal-dragon.py

Writes, in textures/entity/:
  seal_dragon.png (256 x 256)       the End's Dragon repainted, on the game's own layout: overlapping scales, a pale belly,
                                    horn on its spines, veined wings torn at their edges
  seal_dragon_glow.png              the light in it, laid out alike: its eyes, its throat, and the cracks between its scales
  seal_dragon_open(_glow).png       the same in its last phase: the hide gone from between its ribs over its heart, and every
                                    crack wider and burning
  seal_plate.png (64 x 64)          the plates the altars hold it in, laid out for SealBody's pen:
                                    left half the face of a plate (u across, v from its front edge to its back), right half its sides
  seal_plate_glow.png               the light in their cut lines
"""
import math
import random
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parent.parent / 'src/main/resources/assets/heroesevolved/textures/entity'
rng = random.Random(1107)
SIZE = 256


def mix(a, b, k):
    k = max(0.0, min(1.0, k))
    return tuple(a[i] + (b[i] - a[i]) * k for i in range(3))


def noise2(seed):
    r = random.Random(seed)
    table = [[r.random() for _ in range(64)] for _ in range(64)]

    def at(x, y):
        x0, y0 = math.floor(x), math.floor(y)
        fx, fy = x - x0, y - y0
        fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
        g = lambda i, j: table[j % 64][i % 64]
        a = g(x0, y0) + (g(x0 + 1, y0) - g(x0, y0)) * fx
        b = g(x0, y0 + 1) + (g(x0 + 1, y0 + 1) - g(x0, y0 + 1)) * fx
        return a + (b - a) * fy
    return at


blot, fine = noise2(1), noise2(2)
hide = Image.new('RGBA', (SIZE, SIZE), (0, 0, 0, 0))
glow = Image.new('RGBA', (SIZE, SIZE), (0, 0, 0, 255))

DEEP, DARK, MID, LIGHT, SHEEN = (24, 15, 34), (50, 34, 66), (84, 60, 106), (126, 94, 150), (188, 158, 206)
BELLY, BELLY_DARK, HORN, HORN_DARK = (170, 150, 172), (104, 84, 116), (214, 200, 212), (112, 94, 122)
FAINT, WARM, HOT = (70, 14, 96), (216, 74, 255), (255, 214, 255)


def put(im, x, y, c, a=255):
    if 0 <= x < SIZE and 0 <= y < SIZE:
        im.putpixel((x, y), tuple(max(0, min(255, round(v))) for v in c) + (a,))


heat = {}


def lit(x, y, h):
    if 0 <= x < SIZE and 0 <= y < SIZE:
        heat[(x, y)] = max(h, heat.get((x, y), 0))
    c = mix((0, 0, 0), FAINT, h / 0.35) if h < 0.35 else mix(FAINT, WARM, (h - 0.35) / 0.35) if h < 0.7 else mix(WARM, HOT, (h - 0.7) / 0.3)
    old = glow.getpixel((x, y)) if 0 <= x < SIZE and 0 <= y < SIZE else (0, 0, 0, 0)
    if sum(c) > sum(old[:3]):
        put(glow, x, y, c)


def scales(u, v, w, h, wide, deep, tone, along='y', seed=0):
    """Rows of overlapping scales, each lit along its front edge, its point over the one behind. tone(x, y) 0 dark to 1 light."""
    r = random.Random(seed * 977 + u * 31 + v)
    each = {}
    for y in range(h):
        for x in range(w):
            a, b = (x, y) if along == 'y' else (y, x)
            row, cy = b // deep, b % deep
            # The scale before it hangs its rounded point over the front of this one.
            over = a + (wide // 2 if (row - 1) % 2 else 0)
            before = 1 - ((over % wide - (wide - 1) / 2) / (wide / 2)) ** 2
            hang = 0.6 + deep * 0.62 * before
            if cy < hang:
                row, col, cx, cy, tip = row - 1, over // wide, over % wide, cy + deep, hang - cy
            else:
                own = a + (wide // 2 if row % 2 else 0)
                col, cx, tip = own // wide, own % wide, 9
            t = each.setdefault((row, col), r.random())
            k = tone(x / max(1, w - 1), y / max(1, h - 1)) + 0.34 * (t - 0.5) + 0.26 * (blot((u + x) * 0.11, (v + y) * 0.11) - 0.5)
            c = mix(DARK, MID, k * 1.6) if k < 0.62 else mix(MID, LIGHT, (k - 0.62) / 0.38)
            middle = abs(cx - (wide - 1) / 2) / (wide / 2)
            if tip <= 1:
                # Its lit edge, brightest at the point.
                c = mix(c, SHEEN, (0.18 + 0.55 * max(0.0, k - 0.1)) * (0.6 + 0.7 * t) * (1 - 0.7 * middle))
            elif tip == 9 and cy < hang + 1:
                # The shadow it throws on the next.
                c = mix(c, DEEP, 0.72)
            elif cy > deep and middle < 0.35:
                c = mix(c, LIGHT, 0.22)
            put(hide, u + x, v + y, c)


def belly(u, v, w, h, bands, along='y'):
    """Broad pale plates across its underside, darker where one slides under the next."""
    for y in range(h):
        for x in range(w):
            a, b = (x, y) if along == 'y' else (y, x)
            side = abs(a / max(1, (w if along == 'y' else h) - 1) - 0.5) * 2
            k = (b % bands) / bands
            c = mix(BELLY, BELLY_DARK, 0.15 + 0.75 * k * k + 0.35 * side * side + 0.3 * (fine((u + x) * 0.3, (v + y) * 0.3) - 0.5))
            if b % bands == bands - 1:
                c = mix(c, DEEP, 0.8)
            put(hide, u + x, v + y, c)


def horn(u, v, w, h, up=True):
    for y in range(h):
        k = y / max(1, h - 1)
        k = 1 - k if up else k
        for x in range(w):
            c = mix(HORN_DARK, HORN, k * 1.1 + 0.2 * (fine((u + x) * 0.9, (v + y) * 0.2) - 0.5))
            if y % 3 == 0 and k < 0.6:
                c = mix(c, DARK, 0.35)
            put(hide, u + x, v + y, c)


def box(u, v, w, h, d):
    """The faces of one of the model's boxes: name -> (u, v, width, height)."""
    return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h),
            'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h)}


def limb(faces, wide, deep, top=0.62, low=0.28):
    for name in ('right', 'front', 'left', 'back'):
        scales(*faces[name], wide, deep, lambda x, y: top + (low - top) * y)
    scales(*faces['top'], wide, deep, lambda x, y: top)
    belly(*faces['bottom'], 4)


# ---- the wings' skin first: anything drawn later over a shared corner wins
def membrane(u, v, tip):
    ribs = [0.0, 0.34, 0.68, 1.0] if tip else [0.12, 0.55, 1.0]
    for y in range(56):
        k = y / 55
        for x in range(56):
            s = x / 55
            vein = 0.0
            for r in ribs:
                at = r + (0.10 if tip else -0.05) * k * (0.5 - r)
                vein = max(vein, 1 - abs(s - at) * 56 / (2.0 - 1.1 * k))
            # Finer ones run off the ribs and fork.
            web = abs(math.sin((s * 9 + 1.6 * blot(x * 0.09 + u, y * 0.09)) * 2.2 + k * 5.5))
            small = max(0.0, 1 - web * 7) * (0.35 + 0.65 * k)
            c = mix((58, 26, 72), (142, 70, 150), 0.10 + 0.75 * k + 0.45 * (blot(x * 0.13 + 9, y * 0.13 + v) - 0.5))
            c = mix(c, (206, 128, 196), 0.25 * k * (0.5 + 0.5 * math.sin(s * math.pi * 3)))
            c = mix(c, (30, 14, 42), max(0.0, vein) * 0.9)
            c = mix(c, (40, 16, 54), small * 0.55)
            # Torn: its edge hangs in tatters between the ribs, and there are holes with ragged rims.
            sag = min(abs(s - r) for r in ribs)
            edge = 55 - 15 * min(1, sag * 6.5) * (0.65 + 0.5 * blot(x * 0.45 + 3, u + 1.5)) - 2.5 * fine(x * 0.9, 7.7)
            hole = min((math.hypot((x - hx) / rx, (y - hy) / ry) for hx, hy, rx, ry in HOLES[tip]))
            out = y > edge or hole + 0.35 * (fine(x * 0.7, y * 0.7) - 0.5) < 1 and vein < 0.4
            rim = not out and (y > edge - 1.6 or hole < 1.45)
            if rim:
                c = mix(c, (228, 160, 214), 0.45)
            for face in (0, 56):
                put(hide, u + face + x, v + y, c, 0 if out else 255)
                if not out:
                    lit(u + face + x, v + y, max(0.62 * max(0.0, vein) * (1 - 0.6 * k), small * 0.34, 0.30 if rim else 0))


HOLES = {False: [(17, 34, 3.2, 5.0), (41, 24, 2.2, 3.4), (33, 45, 3.8, 3.0)], True: [(12, 26, 2.4, 4.4), (27, 38, 3.4, 4.6), (45, 22, 2.8, 3.6), (48, 41, 2.2, 3.0)]}
membrane(0, 88, False)
membrane(0, 144, True)

# ---- the body: darkest along its flanks, a ridge of light down its back, its belly pale
body = box(0, 0, 24, 24, 64)
scales(*body['top'], 6, 5, lambda x, y: 0.86 - 1.0 * abs(x - 0.5) + 0.1 * math.sin(y * 9), seed=1)
for name in ('right', 'left'):
    # Along these the body runs across: v is up and down it. The lowest quarter is belly.
    u, v, w, h = body[name]
    scales(u, v, w, 18, 5, 6, lambda x, y: 0.66 - 0.42 * y, along='x', seed=2)
    belly(u, v + 18, w, 6, 8, along='x')
belly(*body['bottom'], 8)
scales(*body['front'], 4, 4, lambda x, y: 0.6 - 0.3 * y, seed=3)
scales(*body['back'], 4, 4, lambda x, y: 0.5 - 0.3 * y, seed=4)



def about(face, sideways=False):
    """Turns a face end for end, where its texture runs the other way along the body from the rest."""
    u, v, w, h = face
    part = hide.crop((u, v, u + w, v + h)).transpose(Image.Transpose.FLIP_LEFT_RIGHT if sideways else Image.Transpose.FLIP_TOP_BOTTOM)
    hide.paste(part, (u, v))


about(body['top'])
about(body['bottom'])
about(body['right'], True)

# ---- limbs, neck and tail
limb(box(0, 0, 16, 32, 16), 4, 4)
limb(box(196, 0, 12, 32, 12), 4, 4, 0.5, 0.3)
limb(box(112, 104, 8, 24, 8), 4, 4)
limb(box(226, 138, 6, 24, 6), 3, 3, 0.5, 0.3)
neck = box(192, 104, 10, 10, 10)
scales(*neck['top'], 5, 5, lambda x, y: 0.88 - 0.9 * abs(x - 0.5), seed=5)
for name in ('right', 'left'):
    u, v, w, h = neck[name]
    scales(u, v, w, 7, 5, 5, lambda x, y: 0.62 - 0.3 * y, along='x', seed=6)
    belly(u, v + 7, w, 3, 5, along='x')
belly(*neck['bottom'], 5)
about(neck['top'])
about(neck['right'], True)
for name in ('front', 'back'):
    scales(*neck[name], 4, 4, lambda x, y: 0.35)
for u, v, w, h, d in ((112, 0, 18, 6, 24), (144, 104, 8, 4, 16)):
    foot = box(u, v, w, h, d)
    scales(*foot['top'], 4, 4, lambda x, y: 0.35 + 0.4 * y, seed=7)
    for name in ('right', 'left', 'back', 'front'):
        scales(*foot[name], 4, 3, lambda x, y: 0.5 - 0.2 * y, seed=8)
    belly(*foot['bottom'], 6)
    # Its claws: three pale points at the front of each foot.
    fu, fv, fw, fh = foot['front']
    tu, tv, tw, td = foot['top']
    for i in range(3):
        cx = round((i + 0.5) * fw / 3)
        for dx in range(-1, 2 if fw > 10 else 1):
            for y in range(fh):
                put(hide, fu + cx + dx, fv + y, mix(HORN, HORN_DARK, y / fh * 0.8))
            for y in range(td // 5):
                put(hide, tu + cx + dx, tv + td - 1 - y, mix(HORN, HORN_DARK, y / (td / 5)))

# ---- wing bones: horn at the wrists, scales between
for u, v, w, t in ((112, 88, 56, 8), (112, 136, 56, 4)):
    bone = box(u, v, w, t, t)
    for name in ('top', 'front', 'back', 'bottom'):
        fu, fv, fw, fh = bone[name]
        scales(fu, fv, fw, fh, 4, 5 if t == 8 else 4, lambda x, y: 0.72 - 0.35 * y, along='x', seed=9)
        for x in list(range(0, 5)) + list(range(fw - 5, fw)):
            for y in range(fh):
                put(hide, fu + x, fv + y, mix(HORN_DARK, HORN, 0.35 + 0.5 * fine((fu + x) * 0.6, (fv + y) * 0.6)))
    for name in ('right', 'left'):
        horn(*bone[name])

# ---- the head: a heavy brow, a pale muzzle's edge, teeth, and light in its mouth
skull = box(112, 30, 16, 16, 16)
scales(*skull['top'], 4, 4, lambda x, y: 0.95 - 0.8 * abs(x - 0.5), seed=10)
about(skull['top'])
scales(*skull['bottom'], 4, 4, lambda x, y: 0.3)
scales(*skull['back'], 4, 4, lambda x, y: 0.4)
for name in ('right', 'left'):
    scales(*skull[name], 4, 4, lambda x, y: 0.62 - 0.35 * y, seed=11)
scales(*skull['front'], 4, 4, lambda x, y: 0.55 - 0.3 * y, seed=12)
muzzle = box(176, 44, 12, 5, 16)
scales(*muzzle['top'], 4, 4, lambda x, y: 0.75 - 0.6 * abs(x - 0.5), seed=13)
jaw = box(176, 65, 12, 4, 16)
belly(*jaw['bottom'], 5)
for part, teeth_low in ((muzzle, True), (jaw, False)):
    for name in ('right', 'front', 'left', 'back'):
        u, v, w, h = part[name]
        scales(u, v, w, h, 4, 4, lambda x, y: 0.5, seed=14)
        if name == 'back':
            continue
        # Teeth along the edge the two meet at.
        for x in range(w):
            if x % 3 != 1:
                y = v + h - 1 if teeth_low else v
                put(hide, u + x, y, HORN if x % 3 == 0 else mix(HORN, HORN_DARK, 0.6))
                if teeth_low and x % 3 == 0 and h > 4:
                    put(hide, u + x, y - 1, mix(HORN, HORN_DARK, 0.3))
# Inside its mouth: flesh going to fire at the throat.
for face, back_first in ((muzzle['bottom'], False), (jaw['top'], False)):
    u, v, w, h = face
    for y in range(h):
        for x in range(w):
            k = 1 - y / (h - 1)
            put(hide, u + x, v + y, mix((92, 26, 74), (44, 10, 48), k))
            lit(u + x, v + y, 0.25 + 0.75 * k * k - 0.3 * abs(x / (w - 1) - 0.5))
# Its eyes, under the brow, on the head's front and round its corners.
fu, fv, fw, fh = skull['front']
for side in (0, 1):
    for x in range(5):
        for y in range(3):
            if (x, y) in ((0, 0), (4, 2)):
                continue
            px = fu + (1 + x if side == 0 else fw - 2 - x)
            put(hide, px, fv + 5 + y, (236, 120, 255))
            lit(px, fv + 5 + y, 1.0 if 1 <= x <= 3 and y == 1 else 0.8)
        put(hide, fu + (1 + x if side == 0 else fw - 2 - x), fv + 4, DEEP)
for name, near in (('right', 15), ('left', 0)):
    u, v, w, h = skull[name]
    for i in range(3):
        x = near - i if near else i
        put(hide, u + x, v + 6, (236, 120, 255))
        lit(u + x, v + 6, 0.9 - 0.2 * i)

# ---- every spine and nostril is horn
for u, v, w, h, d in ((0, 0, 2, 4, 6), (48, 0, 2, 4, 6), (220, 53, 2, 6, 12)):
    for name, face in box(u, v, w, h, d).items():
        horn(*face, up=name != 'top')
for face in box(112, 0, 2, 2, 4).values():
    u, v, w, h = face
    for y in range(h):
        for x in range(w):
            put(hide, u + x, v + y, DEEP)
            lit(u + x, v + y, 0.4)

# ---- the light between its scales: jagged cracks that keep to one face
def crack(face, x, y, way, length, width, seed):
    r = random.Random(seed)
    u, v, w, h = face
    for step in range(length):
        angle = way + r.uniform(-0.95, 0.95)
        now = width * (0.65 + 0.35 * math.sin(step * 0.5 + way * 4))
        x += math.cos(angle)
        y += math.sin(angle)
        if not (0 <= x < w and 0 <= y < h):
            return
        for dy in range(-2, 3):
            for dx in range(-2, 3):
                px, py = int(x + dx), int(y + dy)
                if 0 <= px < w and 0 <= py < h:
                    heat = now - 0.62 * math.hypot(dx, dy)
                    if heat > 0:
                        lit(u + px, v + py, heat)
                        if heat > 0.5:
                            put(hide, u + px, v + py, mix(hide.getpixel((u + px, v + py))[:3], (18, 8, 28), 0.7))
        if length > 14 and r.random() < 0.14:
            crack(face, x, y, way + r.choice((-1, 1)) * r.uniform(0.7, 1.3), length // 3, width * 0.8, r.random())


top, right, left, under = body['top'], body['right'], body['left'], body['bottom']
for i in range(5):
    crack(top, 12 + (-3 if i % 2 else 3), 4 + i * 13, math.pi / 2 + (0.5 if i % 2 else -0.5), 17, 0.95, 40 + i)
for n, face in enumerate((right, left)):
    for i in range(6):
        crack(face, 5 + i * 11, 1 + (i % 3) * 3, math.pi / 2 + (0.6 if (i + n) % 2 else -0.6), 20, 0.95, 60 + i + n * 10)
# Its chest: they all meet where its heart is, at the front of its underside and its breast.
for i in range(9):
    a = i * 2 * math.pi / 9
    crack(under, 12, 51, a, 20, 1.15, 90 + i)
    crack(body['front'], 12, 15, a, 16, 1.15, 110 + i)
for face in (under, body['front']):
    cx, cy = (12, 51) if face is under else (12, 15)
    for y in range(face[3]):
        for x in range(face[2]):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if d < 5.5:
                lit(face[0] + x, face[1] + y, 1.0 - 0.13 * d)
for name in ('top', 'right', 'left'):
    crack(neck[name], 4, 0, math.pi / 2, 12, 0.8, 130 + len(name))
for faces, n in ((box(0, 0, 16, 32, 16), 2), (box(196, 0, 12, 32, 12), 2), (box(112, 104, 8, 24, 8), 1), (box(226, 138, 6, 24, 6), 1)):
    for j, name in enumerate(('right', 'front', 'left', 'back')):
        for i in range(n):
            f = faces[name]
            crack(f, f[2] * (0.3 + 0.4 * i), 1 + 6 * i, math.pi / 2, f[3], 0.8, 150 + j * 7 + i + f[0])
crack(skull['top'], 5, 2, math.pi / 2 - 0.2, 14, 0.8, 200)
crack(skull['top'], 11, 5, math.pi / 2 + 0.3, 12, 0.7, 201)

hide.save(OUT / 'seal_dragon.png', optimize=True)
glow.save(OUT / 'seal_dragon_glow.png', optimize=True)

# =========================================================== opened
# Its last plates were over its heart, and there is no hide left there: its ribs stand bare and what burns behind them shows
# between. (A box's side faces meet its front at the last column of the right one and the first of the left; its underside at
# the last row.)
opened, burning = hide.copy(), Image.new('RGBA', (SIZE, SIZE), (0, 0, 0, 255))
EMBER, FLAME, WHITE_HOT = (118, 24, 6), (255, 104, 34), (255, 236, 186)


def burn(x, y, h):
    c = mix((0, 0, 0), EMBER, h / 0.3) if h < 0.3 else mix(EMBER, FLAME, (h - 0.3) / 0.35) if h < 0.65 else mix(FLAME, WHITE_HOT, (h - 0.65) / 0.35)
    if sum(c) > sum(burning.getpixel((x, y))[:3]):
        put(burning, x, y, c)


boxes = [f for b in (body, neck, skull, muzzle, jaw, box(0, 0, 16, 32, 16), box(196, 0, 12, 32, 12), box(112, 104, 8, 24, 8), box(226, 138, 6, 24, 6)) for f in b.values()]
for (x, y), h in heat.items():
    burn(x, y, min(1, h * 1.15))
    if h < 0.6:
        continue
    # The cracks have opened: each burns a pixel wider, on its own face.
    for u, v, w, d in boxes:
        if u <= x < u + w and v <= y < v + d:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                if u <= x + dx < u + w and v <= y + dy < v + d:
                    burn(x + dx, y + dy, h * 0.62)
            break


def ribs(face, ahead, down, wide, deep):
    """Gaps between bare ribs. ahead(x, y) is how far back from its breast a pixel is, down(x, y) 0 to 1 along a rib."""
    u, v, w, h = face
    for y in range(h):
        for x in range(w):
            a, k = ahead(x, y), down(x, y)
            if not 0 <= k <= 1 or a > deep + 3:
                continue
            # They lean back as they go down, and close toward both ends.
            at = a - 3.2 - 3.0 * k
            n = round(at / 7)
            if n < 0 or n * 7 + 3 > deep:
                continue
            off, half = abs(at - n * 7), 2.45 * math.sqrt(max(0, 1 - (2 * k - 1) ** 2)) * (1 - 0.10 * n)
            if off < half - 0.45:
                put(opened, u + x, v + y, (0, 0, 0), 0)
                put(burning, u + x, v + y, (0, 0, 0))
            elif off < half + 0.7 and half > 0.6:
                burn(u + x, v + y, 0.95)
            elif off < 3.6:
                bone = mix(HORN, HORN_DARK, 0.15 + 0.5 * abs(2 * k - 1) + 0.3 * (fine((u + x) * 0.5, (v + y) * 0.5) - 0.5))
                put(opened, u + x, v + y, bone)
                put(burning, u + x, v + y, (0, 0, 0))
                burn(u + x, v + y, 0.16)


ribs(right, lambda x, y: 63 - x, lambda x, y: (y - 3) / 19, 4, 32)
ribs(left, lambda x, y: x, lambda x, y: (y - 3) / 19, 4, 32)
for half in (0, 1):
    ribs(under, lambda x, y: 63 - y, lambda x, y, s=half: (x - 1) / 9 if s == 0 else (22 - x) / 9, 4, 32)
opened.save(OUT / 'seal_dragon_open.png', optimize=True)
burning.save(OUT / 'seal_dragon_open_glow.png', optimize=True)

# =========================================================== the plates
plate, cut = Image.new('RGBA', (64, 64)), Image.new('RGBA', (64, 64), (0, 0, 0, 255))
SHADE, STEEL, PALE, WHITE = (70, 62, 96), (138, 130, 166), (190, 184, 212), (240, 236, 250)


def on(im, x, y, c):
    im.putpixel((x, y), tuple(max(0, min(255, round(v))) for v in c) + (255,))


for y in range(64):
    for x in range(64):
        g = fine(x * 0.35, y * 0.09) * 0.6 + blot(x * 0.2 + 5, y * 0.2 + 5) * 0.4
        if x < 32:
            k = 0.55 + 0.35 * g - 0.30 * (y / 63)
            c = mix(STEEL, PALE, k)
            # A bright rim, then a groove inside it.
            rim = min(x, 31 - x, y, 63 - y)
            if rim == 0:
                c = WHITE
            elif rim == 1:
                c = mix(PALE, WHITE, 0.4)
            elif rim == 3:
                c = mix(SHADE, DEEP, 0.4)
            # Worn: nicks along its edge, long scratches.
            if rim < 3 and blot(x * 0.8 + 2, y * 0.8) > 0.74:
                c = mix(c, SHADE, 0.7)
            if fine(x * 1.3 + y * 0.25, 3.3) > 0.86:
                c = mix(c, WHITE, 0.35)
        else:
            c = mix(SHADE, STEEL, 0.25 + 0.6 * g + (0.5 if y % 16 < 2 else 0))
            rim = 9
        on(plate, x, y, c)
        if x < 32 and rim == 3:
            on(cut, x, y, mix(FAINT, WARM, 0.55))


def line(points, width=0.9):
    """A cut line in the plate's face, with light in it."""
    for (x0, y0), (x1, y1) in zip(points, points[1:]):
        n = int(max(abs(x1 - x0), abs(y1 - y0)) * 3) + 1
        for i in range(n + 1):
            cx, cy = x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n
            for dy in range(-2, 3):
                for dx in range(-2, 3):
                    px, py = int(round(cx + dx)), int(round(cy + dy))
                    if not (4 <= px < 28 and 4 <= py < 60):
                        continue
                    d = math.hypot(px - cx, py - cy)
                    if d < width:
                        on(plate, px, py, mix(SHADE, DEEP, 0.75))
                        on(cut, px, py, mix(WARM, HOT, 0.75 * (1 - d / width)))
                    elif d < width + 1.1 and sum(cut.getpixel((px, py))[:3]) < 60:
                        on(cut, px, py, mix((0, 0, 0), FAINT, 0.9))


# What is cut in it: grooves that run down it and turn in at its point, one inside the other, as if it had been beaten out in
# layers; and one crack that isn't part of the work.
line([(7, 6), (7, 40), (15.5, 56), (24, 40), (24, 6)])
line([(11.5, 6), (11.5, 30), (15.5, 38), (19.5, 30), (19.5, 6)], 0.75)
line([(27, 12), (22, 17), (23, 22), (17, 27), (18, 33)], 0.7)
plate.save(OUT / 'seal_plate.png', optimize=True)
cut.save(OUT / 'seal_plate_glow.png', optimize=True)
print('seal_dragon.png, seal_dragon_glow.png, seal_dragon_open.png, seal_dragon_open_glow.png, seal_plate.png, seal_plate_glow.png')
