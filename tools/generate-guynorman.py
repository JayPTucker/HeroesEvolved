"""Guynorman as he is on the last night (docs/guynorman.md): his sheets and the shape they are painted on.

Writes textures/entity/guynorman_changed.png (his body), guynorman_changed_light.png (what of it is lit from inside),
guynorman_changed_still.png (all of it in grey, for a blade that is lit and a fist in stopped time) and
models/guynorman_changed.json (every face of him by the bone it hangs on, in pixels from that bone). The bones themselves, how long
they are and how they reach are common code, guynorman/GuyRig: the server and the drawing have the same hand in the same place.

It is the same body as the moving sketches' (tools/effect-sketches/guynorman-model.js), pixel for pixel: the same numbers in the same
order. Change one, change both. Run: python3 tools/generate-guynorman.py
"""
import json
import math
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).resolve().parent.parent / 'src/main/resources/assets/heroesevolved'
SHEET = 1024


def hexed(h):
    return [(h >> 16) & 255, (h >> 8) & 255, h & 255]


SKIN, PALE, RAW, BRUISE, SCAR = map(hexed, (0xe0b592, 0xc4aaa0, 0x94535a, 0x61506e, 0xe9dcd6))
TEAL, KHAKI, STEEL, DARK, YELLOW = map(hexed, (0x2c9aa0, 0xb9a176, 0xc6ccd6, 0x707988, 0xf0bb35))
LEATHER, WOOD, VIOLET, WHITE = map(hexed, (0x5a3a22, 0x4a3020, 0xb58cff, 0xf2e6ff))


class Rolls:
    """The sketches' own dice, so that every blotch is where it was."""
    def __init__(self, seed):
        self.seed = seed

    def __call__(self):
        self.seed = self.seed * 16807 % 2147483647
        return self.seed / 2147483647


R = Rolls(77)


def mix(a, b, t):
    return [v + (w - v) * t for v, w in zip(a, b)]


def clamp(v, lo, hi):
    return max(lo, min(hi, v))


def whole(v):
    return math.floor(v + .5)


# ---- painting: every face of every box, into one sheet

base = bytearray(SHEET * SHEET * 4)
light = bytearray(SHEET * SHEET * 4)
shelf = {'x': 0, 'y': 0, 'h': 0}


def room(w, h):
    if shelf['x'] + w + 1 > SHEET:
        shelf['x'] = 0
        shelf['y'] += shelf['h'] + 1
        shelf['h'] = 0
    at = shelf['x'], shelf['y']
    shelf['x'] += w + 1
    shelf['h'] = max(shelf['h'], h)
    if shelf['y'] + h > SHEET:
        raise SystemExit('His sheet is full')
    return at


def put(img, x, y, c, m=1.0):
    i = (y * SHEET + x) * 4
    for k in range(3):
        img[i + k] = int(clamp(c[k] * m, 0, 255))
    img[i + 3] = 255


def face(w, h, kind, o):
    """One face, w by h pixels of flesh, teal, khaki, steel, yellow, leather, wood, shoe or a colour."""
    W, H = max(1, whole(w)), max(1, whole(h))
    X, Y = room(W, H)
    blobs = []
    i = 0
    while i < max(2, W * H / 70):
        blobs.append((R() * W, R() * H, 1.5 + R() * 3.5, R()))
        i += 1
    for y in range(H):
        for x in range(W):
            n = (R() - .5) * .13
            if kind == 'flesh':
                k = PALE
                for b in blobs:
                    if math.hypot(x - b[0], (y - b[1]) * .8) < b[2]:
                        k = mix(k, RAW if b[3] < .45 else BRUISE if b[3] < .7 else SKIN, .55)
                if math.fmod(y + whole(math.sin(x * .6 + o.get('s', 0)) * 1.6), 7) == 0:
                    k = mix(k, SCAR, .55)
                if o.get('dark'):
                    k = mix(k, BRUISE, o['dark'] * (y / H))
            elif kind == 'skin':
                k = SKIN
            elif kind == 'teal':
                k = TEAL
                if o.get('torn') and y > H - 2 - ((x * 7 + 3 * (o.get('s') or 1)) % 5) - int(R() * 2):
                    k = None
                for b in blobs:
                    if o.get('holes') and b[3] < o['holes'] and math.hypot(x - b[0], y - b[1]) < b[2] * .8:
                        k = None
            elif kind == 'khaki':
                k = KHAKI
                if o.get('torn') and y > H - 1 - ((x * 5 + 2) % 4):
                    k = None
            elif kind == 'steel':
                k = mix(STEEL, DARK, (x / W if o.get('v') else y / H) * .75)
                edge = (W if o.get('v') else H) * .35 + math.sin((y if o.get('v') else x) * .7) * 1.1
                if abs((x if o.get('v') else y) - edge) < .8:
                    k = [245, 248, 252]
            elif kind == 'yellow':
                k = mix(YELLOW, hexed(0xb57f14), .5 if (x + y) % 4 == 0 else 0)
            elif kind == 'leather':
                k = mix(LEATHER, [20, 10, 5], .5 if y in (0, H - 1) else 0)
            elif kind == 'wood':
                k = mix(WOOD, [20, 12, 8], .35 if y % 3 == 0 else 0)
            elif kind == 'shoe':
                k = [214, 212, 204]
            else:
                k = hexed(kind)
            if k is None:
                k = mix(PALE, RAW, .25 + R() * .3)
            put(base, X + x, Y + y, k, 1 + n - (y / H) * .1)
            if o.get('core'):
                put(light, X + x, Y + y, mix(hexed(kind), WHITE, .7 if R() < .18 else 0), .75 + R() * .3)
    for _ in range(o.get('cracks', 0)):
        x, y = R() * W, R() * H * .2
        dx = R() - .5
        s = 0
        while s < H * 1.1:
            px, py = int(x), int(y)
            if 0 <= px < W and 0 <= py < H:
                col = WHITE if R() < .2 else VIOLET
                put(base, X + px, Y + py, col)
                put(light, X + px, Y + py, col)
                if px + 1 < W:
                    put(base, X + px + 1, Y + py, hexed(0x4a2f52))
            y += 1 if R() < .75 else 0
            x += dx + (R() - .5) * 1.5
            s += 1
    return X, Y, W, H


# His own head, off his own skin (textures/entity/guynorman.png, with his hair over it): thirty-two by sixteen pixels, and what
# colour each is. When tools/generate-companion-skins.py draws his face again, copy it here and in the sketches.
FACE = [hexed(int(c, 16)) for c in (
    "000000,916b45,7b5735,d1a182,4a3220,c6a274,aa8458,634529,f4d5bc,dfb294,e9c1a3,9f7655,f7f3ec,4f7038,e6b198,d8ab8"
    "e,d2a789,cca284,a5604f,f1e8dd,cc9e7f,c99b7d,c5997b,c19678,be9476,ba9174").split(',')]
HEAD = (
    "00000000111212213333333300000000000000001145262133333333000000000000000011452221333333330000000000000000214626213333333300000000"
    "00000000214522213333333300000000000000002245162133333333000000000000000022461222333333330000000000000000724516223333333300000000"
    "12112161516115661121611111662211611616521122211111166616166611616221161113888822111111116111112222212219a77aa77a9172122212112222"
    "27727b993cdaadc399b727772221722722779333aea83aea33397722772277222bb33fghhaijjiahhgf33bb23222277333klmnoppphaahppponmlk3333333333")
SIDES = ((16, 8), (0, 8), (8, 0), (16, 0), (8, 8), (24, 8))     # +x (his left), -x, top, bottom, front, back


def head_face(i):
    X, Y = room(8, 8)
    u, v = SIDES[i]
    for y in range(8):
        for x in range(8):
            put(base, X + x, Y + y, FACE[int(HEAD[(v + y) * 32 + u + x], 36)])

    def lit(x, y, c):
        put(base, X + x, Y + y, c)
        put(light, X + x, Y + y, c)
    # The light has got into the side of his face.
    if i == 4:
        for a, b in ((0, 0), (0, 1), (1, 2), (0, 3), (0, 5), (1, 6), (0, 7), (1, 7)):
            lit(a, b, VIOLET)
        lit(1, 4, WHITE)
        lit(2, 4, WHITE)
    if i == 1:
        for a, b in ((7, 1), (6, 2), (7, 3), (5, 4), (6, 5), (4, 6), (5, 7)):
            lit(a, b, VIOLET)
    return X, Y, 8, 8


def lid_face(i):
    """His eyes when they are shut: skin, and the lashes along the bottom of it."""
    X, Y = room(2, 2)
    for x in range(2):
        put(base, X + x, Y, FACE[10 if i == 4 else 3])
        put(base, X + x, Y + 1, FACE[7])
    return X, Y, 2, 2


# ---- his bones, each with its boxes

MESH = {}


def mm(a, b):
    return [sum(a[r * 3 + k] * b[k * 3 + c] for k in range(3)) for r in range(3) for c in range(3)]


def mv(m, v):
    return [sum(m[r * 3 + k] * v[k] for k in range(3)) for r in range(3)]


def euler(r=(0, 0, 0)):
    (cx, sx), (cy, sy), (cz, sz) = ((math.cos(a), math.sin(a)) for a in r)
    return mm(mm([1, 0, 0, 0, cx, -sx, 0, sx, cx], [cy, 0, sy, 0, 1, 0, -sy, 0, cy]), [cz, -sz, 0, sz, cz, 0, 0, 0, 1])


AXES = ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))
# Which way across a face its picture runs, and which way is up it.
ACROSS = (((0, 0, -1), (0, 1, 0)), ((0, 0, 1), (0, 1, 0)), ((1, 0, 0), (0, 0, -1)), ((1, 0, 0), (0, 0, 1)), ((1, 0, 0), (0, 1, 0)), ((-1, 0, 0), (0, 1, 0)))


def box(bone, w, h, d, x, y, z, kind, **o):
    """A box of w, h and d pixels round (x, y, z) of a bone; r turns it, and the rest is for its faces."""
    faces, turn, half = MESH.setdefault(bone, []), euler(o.get('r', (0, 0, 0))), (w / 2, h / 2, d / 2)
    for i in range(6):
        across, up = (d, h) if i < 2 else (w, d) if i < 4 else (w, h)
        if kind == 'head':
            X, Y, W, H = head_face(i)
        elif kind == 'lid':
            X, Y, W, H = lid_face(i)
        else:
            X, Y, W, H = face(across, up, kind, {**o, 'torn': 0, 'cracks': 1 if o.get('cracks', 0) > 1 else 0} if i in (2, 3) else o)
        n, (u, v) = AXES[i], ACROSS[i]
        normal = mv(turn, n)
        corners = []
        for su, sv, cu, cv in ((-1, 1, 0, 0), (1, 1, 1, 0), (1, -1, 1, 1), (-1, -1, 0, 1)):
            p = mv(turn, [half[k] * (n[k] + u[k] * su + v[k] * sv) for k in range(3)])
            corners.append([round(x + p[0], 3), round(y + p[1], 3), round(z + p[2], 3), X + cu * W, Y + cv * H])
        faces.append({'n': [round(c, 4) for c in normal], 'v': corners})


# Where each ability's blade stands out of the forearm (GuyRig.BLADES): how long, how wide, and where.
BLADES = {'time': (32, 7), 'cold': (26, 6), 'volt': (23, 5), 'lift': (19, 5), 'heal': (27, 6)}


def spike(bone, h, w, x, y, z, r):
    turn = euler(r)
    a, b = mv(turn, [0, h / 2, 0]), mv(turn, [-w * .18, h * 1.1, 0])
    box(bone, w, h, 1.6, x + a[0], y + a[1], z + a[2], 'steel', v=1, r=r)
    box(bone, w * .62, h * .24, 1.6, x + b[0], y + b[1], z + b[2], 'steel', v=1, r=r)


def build():
    box('thighL', 10, 14, 10, 0, -6, 0, 'khaki')
    box('shinL', 9, 14, 9, 0, -6, 0, 'khaki', torn=1)
    box('footL', 8, 3, 13, 0, 0, 2, 'shoe')
    box('thighR', 12, 15, 12, 0, -6, 0, 'khaki', torn=1)
    box('shinR', 11, 15, 11, 0, -6.5, 0, 'flesh', cracks=1)
    box('footR', 13, 4, 17, -1, 0, 3, 'flesh')
    box('hips', 24, 10, 15, 0, -5, -1, 'khaki')
    box('hips', 25, 2.5, 16, 0, -0.5, -1, 'leather')
    box('waist', 25, 18, 17, 0, 8, 0, 'teal', holes=.12, s=2)
    box('chest', 37, 22, 23, -2, 10, 0, 'teal', holes=.3, s=3, cracks=1)
    box('chest', 38, 3, 24, -2, 3, 0, 'leather')
    box('chest', 4, 5, 2, 8, 3, 12.4, 'steel')
    # What has come up out of his shoulder.
    for w, h, d, x, y, z, r, cracks in (
            (24, 16, 26, -13, 21, -1, (0.05, 0, 0.12), 2),
            (19, 11, 20, -15, 30, -3, (0.08, 0.12, 0.2), 2),
            (11, 6, 12, -18, 35, -5, (0.12, 0.3, 0.26), 1),
            (6, 5, 7, -11, 36, -6, (0.2, 0.5, 0.1), 0),
            (7, 6, 7, -24, 33, 2, (0.3, 0.2, 0.5), 0),
            (5, 5, 5, -14, 36, 3, (0.5, 0.3, 0.3), 0),
            (12, 10, 15, -1, 24, -4, (0, 0.15, -0.12), 0),
            (9, 7, 9, -6, 31, 4, (0.3, 0.3, 0.1), 0),
            (8, 8, 8, -24, 27, 7, (0.2, 0.5, 0.4), 0)):
        box('chest', w, h, d, x, y, z, 'flesh', cracks=cracks, r=r)
    box('chest', 15, 6, 17, 11, 20.5, -1, 'teal', torn=1, r=(0, 0, -.16))
    box('chest', 16, 9, 2, -8, 18, 12, 'teal', torn=1, holes=.3, r=(0, 0, .1))
    box('chest', 13, 8, 12, 6, 19, 8, 'flesh')
    # The kitchen chair he got up out of, still on his back.
    for x in (-7, 0, 7):
        box('chair', 4, 30, 2, x, 0, 0, 'wood')
    box('chair', 20, 3, 3, 0, 12, 0, 'wood')
    box('chair', 20, 3, 3, 0, -6, 0, 'wood')
    box('head', 10.8, 10.8, 10.8, 0, 4, 3, 'head')
    # The arm he had: a sleeve, his watch, and her scarf round the hand.
    box('armL', 6, 8, 6, 0, -3, 0, 'teal', torn=1)
    box('armL', 5, 9, 5, 0, -9, 0, 'skin')
    box('handL', 5, 12, 5, 0, -5, 0, 'skin')
    box('handL', 5.6, 1.6, 5.6, 0, -6.2, 0, 0x15181c)
    box('handL', 3, 1.8, .6, 0, -6.2, 3, 0xe8e6da)
    box('handL', 6.4, 4.6, 6.4, 0, -10.6, 0, 'yellow')
    box('handL', 6.8, 1.6, 6.8, 0, -8, 0, 'yellow', r=(.1, .2, .15))
    box('scarf', 4, 15, 1, 0, -7, 1, 'yellow')
    box('scarfEnd', 4, 9, 1, 0, -4, 0, 'yellow')
    # The arm he gave himself, at the size it is in the second part: two halves of a forearm round what is in it.
    box('upper', 20, 20, 20, -3, 0, 0, 'flesh', cracks=2, r=(.1, .2, .2))
    box('upper', 16, 26, 16, -2, -14, 0, 'flesh', cracks=2, s=4)
    box('upper', 10, 10, 9, -10, -10, -4, 'flesh', r=(.4, .3, .5))
    box('fore', 19, 17, 19, 0, 0, 0, 'flesh', cracks=2, r=(.3, .4, 0))
    box('fore', 19, 30, 7, -.5, -16, -7, 'flesh')
    box('fore', 7, 8, 7, 12, -6, 7, 'flesh', r=(.2, .3, .3))
    box('fore', 6, 9, 7, -12, -24, 8, 'flesh', r=(-.1, .3, -.2))
    box('fore', 23, 9, 23, -1, -32, 1, 'flesh', cracks=2, s=5, dark=.5, r=(0, .12, 0))
    box('core', 11, 30, 13, -.5, -16.5, 2, 0x8a4cff, core=1)
    box('jawR', 8, 34, 20, 0, -17, 1, 'flesh', cracks=1, s=9)
    box('jawL', 9, 33, 21, 0, -16.5, 1, 'flesh', cracks=1, s=6)
    # Splinters of it, that hold nothing.
    for h, w, x, y, z, r in ((11, 4, -2, -27, 8, (1.45, 0, 0.2)), (20, 5, -6, -5, 4, (0.4, 0.1, 0.62)), (17, 4, -11, -30, -3, (-0.2, 0.4, 1.5)), (15, 4, 9, -20, 8, (0.8, 0, -0.8))):
        spike('fore', h, w, x, y, z, r)
    for k, (h, w) in BLADES.items():
        box(k, w, h, 1.6, 0, h / 2, 0, 'steel', v=1)
        box(k, w * .62, h * .24, 1.6, -w * .18, h * 1.1, 0, 'steel', v=1)
        box(k + 'Stump', w, 4, 1.6, 0, 2, 0, 'steel', v=1)
    # Healing that doesn't know when to stop: fingers where there should be none.
    for i in range(9):
        r = ((R() - .5) * .8, 0, 1.1 + R() * .7)
        p = mv(euler(r), [0, -3, 0])
        box('fore', 2.6, 6.5, 2.6, 10.6 + p[0], -9 - i * 2.6 + p[1], -6 + (i * 5) % 13 + p[2], 'flesh', r=r)
    box('hand', 25, 12, 22, 0, -3, 0, 'flesh', cracks=3, dark=.6)
    # (One finger, hung three times.)
    box('finger', 7, 13, 7, 0, -5, 0, 'flesh', cracks=1)
    box('tip', 6.4, 11, 6.4, 0, -4, 0, 'flesh', dark=.7)
    box('tip', 3.6, 5, 3, 0, -10.5, 1, 'steel', v=1)
    box('thumb', 7, 13, 7, 0, -5, 0, 'flesh')
    box('thumb', 3.6, 5, 3, 0, -13, 0, 'steel', v=1)
    # (On his head, and only while he is asleep: a pixel of his own face is 1.35 of these.)
    for x in (-2.7, 2.7):
        box('lids', 2.75, 1.4, .3, x, 3.325, 8.4, 'lid')


def still():
    """All of him in grey: what is drawn over it in one colour keeps its cracks and scratches."""
    out = bytearray(len(base))
    for i in range(0, len(base), 4):
        if base[i + 3]:
            out[i:i + 3] = [round(min(1, .35 + .9 * sum(base[i:i + 3]) / 3 / 255) * 255)] * 3
            out[i + 3] = 255
    return out


def main():
    build()
    for name, img in (('guynorman_changed', base), ('guynorman_changed_light', light), ('guynorman_changed_still', still())):
        path = ASSETS / f'textures/entity/{name}.png'
        Image.frombytes('RGBA', (SHEET, SHEET), bytes(img)).save(path)
        print('PASS:', path)
    path = ASSETS / 'models/guynorman_changed.json'
    path.write_text(json.dumps({'sheet': SHEET, 'bones': MESH}, separators=(',', ':')) + '\n', encoding='utf-8', newline='\n')
    print('PASS:', path, sum(len(f) for f in MESH.values()), 'faces')


if __name__ == '__main__':
    main()
