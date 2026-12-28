"""The keeper of the lighthouse with no sea (docs/relics-and-dungeons.md): his sheet and the shape it is painted on.

Writes textures/entity/lighthouse_keeper.png and models/lighthouse_keeper.json (every face of him by the bone it hangs on, in pixels from
that bone). The bones themselves, how long they are and how they reach are common code, keeper/KeeperRig: the server and the drawing have
the same hand in the same place. A bone hangs down its own -y, he looks along +z, and his left is +x; only the pole goes up from the
hand that holds it.

What he is, in the order it is seen: a yellow sou'wester with a brass lamp on its band, a navy watch coat gone at the hem, an
Endborn's hide wherever that ends, and a man's eye that has not opened in years. Run: python3 tools/generate-keeper.py [--sheet out.png]
"""
import json
import math
import sys
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).resolve().parent.parent / 'src/main/resources/assets/heroesevolved'
SHEET = 512


def hexed(h):
    return [(h >> 16) & 255, (h >> 8) & 255, h & 255]


# Each stuff, from its shadow to where the light catches it.
COAT = [hexed(h) for h in (0x141d30, 0x1b273e, 0x24334a, 0x30425e, 0x47597a)]
OIL = [hexed(h) for h in (0x4e3d18, 0x6f5721, 0x94762f, 0xb79544, 0xe0c26c)]
HIDE = [hexed(h) for h in (0x100d18, 0x181422, 0x211b2e, 0x2e263f, 0x443a5a)]
BRASS = [hexed(h) for h in (0x5a3d18, 0x86602a, 0xb58a45, 0xd9b265, 0xfbe6a4)]
LEATHER = [hexed(h) for h in (0x1c1210, 0x2c1c16, 0x40291d, 0x573826, 0x74502f)]
HAIR = [hexed(h) for h in (0x6d6a70, 0x8b888c, 0xa9a7a8, 0xc7c5c2, 0xe6e3dc)]
SALT, VIOLET, MAN = hexed(0x8d9aa8), hexed(0x6b46a0), hexed(0xa87f6c)
STUFF = {'cloth': COAT, 'oil': OIL, 'hide': HIDE, 'brass': BRASS, 'leather': LEATHER, 'hair': HAIR}
# What somebody else made of the same boxes is painted with (tools/generate-signalman.py): (x, y, w, h, side, how light, a roll, options) to a colour, or to nothing.
MORE = {}


class Rolls:
    def __init__(self, seed):
        self.seed = seed

    def __call__(self):
        self.seed = self.seed * 16807 % 2147483647
        return self.seed / 2147483647


R = Rolls(1899)
sheet = bytearray(SHEET * SHEET * 4)
shelf = {'x': 0, 'y': 0, 'h': 0}


def mix(a, b, t):
    return [v + (w - v) * t for v, w in zip(a, b)]


def whole(v):
    return math.floor(v + .5)


def room(w, h):
    if shelf['x'] + w + 1 > SHEET:
        shelf['x'], shelf['y'], shelf['h'] = 0, shelf['y'] + shelf['h'] + 1, 0
    at = shelf['x'], shelf['y']
    shelf['x'] += w + 1
    shelf['h'] = max(shelf['h'], h)
    if shelf['y'] + h > SHEET:
        raise SystemExit('His sheet is full')
    return at


def tone(ramp, k):
    """Whole steps of a ramp, as everything else of the mod's is painted: {k} from 0 to 1."""
    return ramp[max(0, min(len(ramp) - 1, int(k * len(ramp))))]


def face(w, h, side, kind, o):
    """One face, w by h pixels, on the {side} of its box (0 left, 1 right, 2 top, 3 bottom, 4 front, 5 back)."""
    W, H = max(1, whole(w)), max(1, whole(h))
    X, Y = room(W, H)
    # Light comes from over his left shoulder; what looks down has none.
    fall = {0: .52, 1: .38, 2: .74, 3: .12, 4: .5, 5: .36}[side]
    spots = [(R() * W, R() * H, 1 + R() * 2.6, R()) for _ in range(max(1, W * H // 60))]
    for y in range(H):
        for x in range(W):
            n, down = R(), y / max(1, H - 1)
            k = fall + (.12 - .24 * down if side not in (2, 3) else 0) + (n - .5) * .16
            c = None
            if kind == 'cloth':
                # A heavy weave: every other thread is a step up, and the seams are dark.
                k += .05 if (x + y) % 2 else -.03
                if o.get('seam') and x in (0, W - 1):
                    k -= .18
                if o.get('fold') and (x * 2 + y // 3) % o['fold'] == 0:
                    k -= .16
                c = tone(COAT, k)
                # The sea has dried on it, higher in some places than others.
                if o.get('salt') and y > H * (1 - o['salt']) + 1.6 * math.sin(x * .9 + spots[0][0]) and n < .45:
                    c = mix(c, SALT, .4)
                if o.get('torn') and y > H - 2 - (x * 7 + whole(spots[0][1])) % o['torn'] - int(n * 2):
                    c = None if y > H - 1 - (x * 5 + whole(spots[0][0])) % o['torn'] else mix(c, COAT[0], .6)
                    if c is None:
                        continue
            elif kind == 'oil':
                k += .13 * math.sin((x + y * .5) * .8 + spots[0][0]) + (.1 if side == 2 else 0)
                c = tone(OIL, k)
                for sx, sy, r, s in spots:
                    if s > .72 and math.hypot(x - sx, y - sy) < r * .6:
                        c = OIL[0] if s > .86 else tone(OIL, k + .3)
                if o.get('edge') and side not in (2, 3) and y == H - 1:
                    c = OIL[0]
            elif kind == 'hide':
                for sx, sy, r, s in spots:
                    if math.hypot(x - sx, (y - sy) * .6) < r:
                        k += .13 if s > .5 else -.12
                c = tone(HIDE, k)
                if n > .985:
                    c = VIOLET
            elif kind == 'brass':
                k += .22 if (y if o.get('ring') else x) == 0 else -.2 if (y if o.get('ring') else x) == (H if o.get('ring') else W) - 1 else 0
                c = tone(BRASS, k)
                if o.get('rings') and y % 16 < 2 and side not in (2, 3):
                    c = BRASS[0] if y % 16 else BRASS[4]
                if n > .93:
                    c = mix(c, hexed(0x4f8f7c), .5)     # where it has gone green
            elif kind == 'leather':
                c = tone(LEATHER, k + (.1 if y == 0 else 0))
            elif kind == 'hair':
                c = tone(HAIR, k + (.14 if (x + y // 4) % 3 == 0 else -.06))
                if o.get('torn') and y > H - 1 - (x * 5 + 1) % 3:
                    continue
            elif kind == 'eye':
                # Grey, and it was kind.
                mid = math.hypot(x - W / 2 + .5, y - H / 2 + .5)
                c = [16, 18, 26] if mid < .6 else hexed(0x8fb4c4) if mid < 1.5 else [236, 232, 222]
            elif kind == 'lid':
                c = mix(MAN, HIDE[2], .25 + .3 * down) if y < H - 1 else mix(MAN, HIDE[0], .7)
            elif kind in MORE:
                c = MORE[kind](x, y, W, H, side, k, n, o)
                if c is None:
                    continue
            else:
                c = hexed(kind)
            i = ((Y + y) * SHEET + X + x) * 4
            sheet[i:i + 4] = bytes([max(0, min(255, int(v))) for v in c] + [255])
    return X, Y, W, H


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
        X, Y, W, H = face(across, up, i, kind, {**o, 'torn': 0, 'salt': 0} if i in (2, 3) else o)
        n, (u, v) = AXES[i], ACROSS[i]
        normal, corners = mv(turn, n), []
        for su, sv, cu, cv in ((-1, 1, 0, 0), (1, 1, 1, 0), (1, -1, 1, 1), (-1, -1, 0, 1)):
            p = mv(turn, [half[k] * (n[k] + u[k] * su + v[k] * sv) for k in range(3)])
            corners.append([round(x + p[0], 3), round(y + p[1], 3), round(z + p[2], 3), X + cu * W, Y + cv * H])
        faces.append({'n': [round(c, 4) for c in normal], 'v': corners})


def build():
    # The coat, from his hips (0) up to his collar (22): narrow at the waist, and a short cape over the shoulders against the spray.
    box('coat', 13, 9, 8, 0, 2, 0, 'cloth', fold=9, seam=1)
    box('coat', 13.4, 7, 8.2, 0, 9.5, 0, 'cloth', fold=11, seam=1)
    box('coat', 15, 7, 8.6, 0, 15.5, 0, 'cloth', fold=11, seam=1)
    box('coat', 14, 1.8, 9, 0, 4.4, 0, 'leather')
    box('coat', 3.2, 3, 1, 0, 4.4, 4.7, 'brass')
    box('coat', 19, 5.5, 10, 0, 18, -.2, 'cloth', fold=7, torn=3, salt=.5)
    box('coat', 12.4, 5.5, 2, 0, 22, 3.4, 'cloth', r=(-.3, 0, 0))
    box('coat', 13, 7, 2, 0, 22.6, -3.8, 'cloth', r=(.16, 0, 0))
    for side in (-1, 1):
        box('coat', 2, 6, 7, side * 6, 22, -.4, 'cloth', r=(0, 0, side * -.14))
        for i in range(4):
            box('coat', 1.7, 1.7, .9, side * 2.4, 1.4 + i * 3.9 + (1.6 if i > 0 else 0), 4.5, 'brass')
    # What hangs at his belt: the keys of a place that isn't there, and the whistle for the fog.
    box('coat', .7, 4, .7, -5.2, 1.6, 4.4, 'brass')
    box('coat', 2.4, 2.4, .6, -5.2, -1, 4.5, 'brass')
    box('coat', .8, 3.4, .5, -5.9, -3.2, 4.6, 'brass', r=(0, 0, -.2))
    box('coat', .8, 3, .5, -4.6, -3, 4.6, 'brass', r=(0, 0, .16))
    box('tail', 5.6, 16.5, 1.3, 0, -7.6, 0, 'cloth', torn=5, salt=.45, fold=6)
    box('thigh', 4, 15.4, 4, 0, -7.2, 0, 'hide')
    box('shin', 3.4, 9, 3.4, 0, -4.4, 0, 'hide')
    # Sea boots, cut down the front to get into.
    box('shin', 5, 7.4, 5, 0, -11.8, 0, 'leather')
    box('shin', 5.6, 1.4, 5.6, 0, -8.4, 0, 'oil')
    box('boot', 5, 3.2, 8.4, 0, 1.6, .6, 'leather')
    box('boot', 5.4, .9, 8.9, 0, .4, .6, 'cloth')
    box('upper', 5.6, 8, 5.6, 0, -3, 0, 'cloth', fold=7)
    box('upper', 5, 9.4, 5, 0, -11, 0, 'cloth', fold=7, seam=1)
    box('fore', 5.4, 9.6, 5.4, 0, -4, 0, 'cloth', fold=7, seam=1)
    box('fore', 6.6, 3.4, 6.6, 0, -8.6, 0, 'cloth', torn=3, salt=.6)
    box('fore', 6.9, 1, 6.9, 0, -7.2, 0, 'brass', ring=1)
    box('fore', 2.8, 8, 2.8, 0, -13, 0, 'hide')
    box('hand', 4.2, 5.2, 2.4, 0, -2.3, 0, 'hide')
    box('hand', 1.3, 4.6, 1.3, 2.6, -3.2, .8, 'hide', r=(-.3, 0, .5))
    for i, long in enumerate((6, 7.2, 7, 5.6)):
        x = -1.65 + i * 1.1
        box('fingers', .95, long * .6, .95, x, -long * .28, 0, 'hide')
        box('fingers', .8, long * .5, .8, x, -long * .74, .55, 'hide', r=(-.28, 0, 0))
    box('neck', 3.8, 9, 3.8, 0, 3.6, 0, 'hide')
    box('head', 8, 10, 8.6, 0, 3.4, .7, 'hide')
    box('head', 6.4, 4.6, 6, 0, -.6, 3, 'hide')
    box('head', 1.4, 2.6, 1.8, 0, 1.6, 5.6, 'hide')
    # The other one never had a lid: it is a seam. And under them a mouth he doesn't use.
    box('head', 3.4, .6, .4, 2, 3.2, 5.05, 0x7a4fb8)
    box('head', 3.6, 1, .5, 2, 4.2, 5.05, 'hide')
    box('head', 4, .5, .4, 0, -.7, 6, 0x0b0810)
    # What is left of his whiskers.
    box('head', 6.8, 3, 1.6, 0, -2.6, 5.2, 'hair', torn=1, r=(.16, 0, 0))
    for side in (-1, 1):
        box('head', 1.3, 5.6, 3.6, side * 3.9, .2, 2, 'hair', torn=1, r=(0, 0, side * .06))
    box('eye', 3, 2.2, .3, 0, 0, 0, 'eye')
    box('lid', 3.4, 2.7, .6, 0, -1.2, .1, 'lid')
    box('lid', 3.6, .8, .8, 0, .3, .2, 'hair')
    # The sou'wester: a crown in two steps, turned up in front and long behind, and the lamp on its band.
    box('hat', 9.8, 3.4, 9.8, 0, 2, .5, 'oil', edge=1)
    box('hat', 7.4, 2.6, 7.4, 0, 4.8, .3, 'oil')
    box('hat', 3, 1.2, 3, 0, 6.6, .3, 'oil')
    box('hat', 10.2, 1.2, 10.2, 0, 1, .5, 'leather')
    box('hat', 12.6, 1.1, 8, 0, -.5, -5, 'oil', edge=1, r=(-.3, 0, 0))
    box('hat', 11.4, 1.1, 4.6, 0, .7, 6.4, 'oil', edge=1, r=(-.24, 0, 0))
    for side in (-1, 1):
        box('hat', 3, 1.1, 10, side * 5.9, .2, .6, 'oil', edge=1, r=(0, 0, side * -.22))
        box('hat', .8, 7, .8, side * 4.6, -2.8, 2, 'leather', r=(.24, 0, side * .1))
    box('hat', 2.4, 2.8, .9, 0, 2.2, 5.8, 'brass')
    box('hat', 1.2, 1.4, .5, 0, 2.2, 6.3, 0xfff0cc)
    # The pole he feels his way with: brass, four blocks of it, and the hook they used to light the lamp with.
    box('pole', 1.8, 65.6, 1.8, 0, 32.8, 0, 'brass', rings=1)
    for y in (12, 17):
        box('pole', 2.6, 1.2, 2.6, 0, y, 0, 'leather')
    box('pole', 2.6, 1.6, 2.6, 0, 64, 0, 'brass', ring=1)
    was = (65.6, 0)
    for i in range(1, 8):
        q = i / 7 * math.pi * 1.25
        now = (65.6 + math.sin(q) * 8, (1 - math.cos(q)) * 6.7)
        dy, dz = now[0] - was[0], now[1] - was[1]
        wide = 2.3 * (1.2 - i * .1)
        box('pole', wide, math.hypot(dy, dz) + .7, wide, 0, (was[0] + now[0]) / 2, (was[1] + now[1]) / 2, 'brass', r=(math.atan2(dz, dy), 0, 0))
        was = now


def save(name):
    img = Image.frombytes('RGBA', (SHEET, SHEET), bytes(sheet))
    path = ASSETS / f'textures/entity/{name}.png'
    img.save(path)
    print('PASS:', path, 'rows used:', shelf['y'] + shelf['h'])
    if '--sheet' in sys.argv:
        img.crop((0, 0, SHEET, shelf['y'] + shelf['h'])).resize((SHEET * 3, (shelf['y'] + shelf['h']) * 3), Image.NEAREST).save(sys.argv[sys.argv.index('--sheet') + 1])
    path = ASSETS / f'models/{name}.json'
    path.write_text(json.dumps({'sheet': SHEET, 'bones': MESH}, separators=(',', ':')) + '\n', encoding='utf-8', newline='\n')
    print('PASS:', path, sum(len(f) for f in MESH.values()), 'faces')


if __name__ == '__main__':
    build()
    save('lighthouse_keeper')
