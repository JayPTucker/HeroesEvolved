"""The 9:14 (docs/the-nine-fourteen.md): the engine and the carriage, their one sheet and the shape it is painted on.

Writes textures/entity/nine_fourteen.png and models/nine_fourteen.json (every face by the part it belongs to, in sixteenths of a block from
the middle of the vehicle at the top of the rails: x is the way it goes, y up, z its right). It lays the rails too. Parts ending in _lit are drawn at full
brightness. entity/client/TrainMesh puts them where TunnelGeometry.CARS says. Run: python3 tools/generate-nine-fourteen.py [--look out.png]
"""
import json
import math
import sys
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).resolve().parent.parent / 'src/main/resources/assets/heroesevolved'
SHEET = 1024


def hexed(h):
    return ((h >> 16) & 255, (h >> 8) & 255, h & 255)


def ramp(*hs):
    return [hexed(h) for h in hs]


STUFF = {
    'green': ramp(0x14291f, 0x1c3a2b, 0x254b37, 0x306046, 0x43795b),
    'cream': ramp(0x8f7f5e, 0xb3a27b, 0xcfc097, 0xe2d6b0, 0xf2e9cb),
    'iron': ramp(0x15171b, 0x202329, 0x2c3037, 0x3b4048, 0x545a64),
    'black': ramp(0x0c0d0f, 0x131418, 0x1b1d21, 0x26292e, 0x3a3e45),
    'steel': ramp(0x4c525b, 0x6a717b, 0x878f99, 0xa6aeb7, 0xcfd5da),
    'brass': ramp(0x5a3d18, 0x86602a, 0xb58a45, 0xd9b265, 0xfbe6a4),
    'red': ramp(0x4e1410, 0x74201a, 0x9c2e22, 0xc4412d, 0xe0664a),
    'wood': ramp(0x2f1d12, 0x44301d, 0x5c422a, 0x755739, 0x93714c),
    'seat': ramp(0x3d1216, 0x571a1f, 0x742529, 0x903438, 0xad4d4e),
    'roof': ramp(0x34363a, 0x43464b, 0x53575c, 0x656a70, 0x7c8288),
    'rust': ramp(0x2a1912, 0x3d241a, 0x523023, 0x6a402c, 0x86563a),
    'coal': ramp(0x08080a, 0x101114, 0x191b1f, 0x25282d, 0x3a3e46),
}
WARM = hexed(0xffdc98)


class Rolls:
    def __init__(self, seed):
        self.seed = seed

    def __call__(self):
        self.seed = self.seed * 16807 % 2147483647
        return self.seed / 2147483647


R = Rolls(914)
sheet = Image.new('RGBA', (SHEET, SHEET))
px = sheet.load()
shelf = {'x': 0, 'y': 0, 'h': 0}
parts = {}


def room(w, h):
    if shelf['x'] + w + 1 > SHEET:
        shelf['x'], shelf['y'], shelf['h'] = 0, shelf['y'] + shelf['h'] + 1, 0
    at = shelf['x'], shelf['y']
    shelf['x'] += w + 1
    shelf['h'] = max(shelf['h'], h)
    if shelf['y'] + h > SHEET:
        raise SystemExit('the sheet is full')
    return at


def tone(stuff, k):
    r = STUFF[stuff]
    return r[max(0, min(len(r) - 1, int(k * len(r))))]


GLYPH = {'9': ('111', '101', '111', '001', '111'), '1': ('010', '110', '010', '010', '111'), '4': ('101', '101', '111', '001', '001')}


def paint(w, h, stuff, look, o):
    """One face, w by h, lit as its side is ({look}: 0 dark to 1 bright). o: line (a coach line this far in), rivets, planks, digits, disc, spokes, holes."""
    W, H = max(1, round(w)), max(1, round(h))
    X, Y = room(W, H)
    for y in range(H):
        for x in range(W):
            n = R()
            k = look + (n - .5) * .14 + .1 * (1 - y / max(1, H - 1)) - .05
            s = stuff
            if stuff in ('green', 'cream', 'red', 'black', 'iron', 'roof') and n > .985:
                k -= .2                                       # a hundred years of small knocks
            if o.get('grain'):
                k += .12 * math.sin(y * 2.1 + math.sin(x * .21 + y) * 1.4) * .6
            if o.get('planks') and (x if o['planks'] > 0 else y) % abs(o['planks']) == 0:
                k -= .28
            if o.get('edge') and (x in (0, W - 1) or y in (0, H - 1)):
                k += .16 if y == 0 or x == 0 else -.16
            if o.get('line'):
                i = o['line']
                if (x in (i, W - 1 - i) and i <= y <= H - 1 - i) or (y in (i, H - 1 - i) and i <= x <= W - 1 - i):
                    s, k = 'brass', .55 + .2 * (n - .5)
            if o.get('rivets') and y in (1, H - 2) and x % o['rivets'] == 2:
                k += .3
            if o.get('soot'):
                k -= o['soot'] * (1 - y / H)
            if o.get('buttons') and y % 6 == 3 and x % 6 == 3:
                k -= .25
            a = 255
            cx, cy = x - (W - 1) / 2, y - (H - 1) / 2
            r = math.hypot(cx, cy)
            if o.get('disc') and r > W / 2:
                a = 0
            if o.get('spokes'):
                if r > W / 2:
                    a = 0
                elif r > W / 2 - 1.6:
                    s, k = 'steel', .5 + .2 * (n - .5)
                elif r > W / 2 - 3.6:
                    s, k = stuff, look + .1
                elif r < 2.4 + W / 14:
                    s, k = 'steel' if r < 1.4 else stuff, look + .15
                else:
                    turn = (math.degrees(math.atan2(cy, cx)) % (360 / o['spokes'])) * r * math.pi / 180
                    if turn < 1.5:
                        k = look
                    elif o.get('weight') and cy > W * .16 and abs(cx) < W * .26:
                        k = look - .1
                    else:
                        a = 0
            c = tone(s, max(0, min(.999, k)))
            if o.get('digits'):
                text = o['digits']
                q = o.get('size', 1)
                dx, dy = (x - (W - (len(text) * 4 - 1) * q) // 2) // q, (y - (H - 5 * q) // 2) // q
                if 0 <= dy < 5 and dx >= 0 and dx // 4 < len(text) and dx % 4 < 3 and GLYPH[text[dx // 4]][dy][dx % 4] == '1':
                    c = tone('brass', .75)
            if o.get('hole'):                                  # panes cut clean out of it: x0, y0, x1, y1
                for x0, y0, x1, y1 in o['hole']:
                    if x0 <= x < x1 and y0 <= y < y1:
                        a = 0
                    elif x0 - 1 <= x < x1 + 1 and y0 - 1 <= y < y1 + 1:
                        c = tone(o.get('rim', 'brass'), .5 + .2 * (n - .5))
            if o.get('glow'):
                c = tuple(int(v * (.82 + .18 * n)) for v in o['glow'])
            if a:
                px[X + x, Y + y] = (*c, 255)
    return X, Y, W, H


def quad(part, v, n, stuff, look, o):
    """v: its corners, top left first, as seen from the way it looks, then clockwise."""
    w = math.dist(v[0], v[1]) or math.dist(v[3], v[2])
    h = math.dist(v[0], v[3]) or math.dist(v[1], v[2])
    X, Y, W, H = paint(w, h, stuff, look, o)
    uv = ((X, Y), (X + W, Y), (X + W, Y + H), (X, Y + H))
    parts.setdefault(part, []).append({'n': [round(q, 3) for q in n], 'v': [[*(round(q, 3) for q in p), *t] for p, t in zip(v, uv)]})


SIDES = {'front': ((1, 0, 0), .55), 'back': ((-1, 0, 0), .4), 'top': ((0, 1, 0), .74), 'under': ((0, -1, 0), .14), 'right': ((0, 0, 1), .5), 'left': ((0, 0, -1), .5)}


def box(part, x0, x1, y0, y1, z0, z1, stuff, only=None, but=(), **o):
    """A box; {only} or all {but} some of its sides. A dict in o under a side's name is for that side alone."""
    v = {
        'front': ((x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)), 'back': ((x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)),
        'top': ((x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)), 'under': ((x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)),
        'right': ((x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)), 'left': ((x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)),
    }
    for side, (n, look) in SIDES.items():
        if side in but or only and side not in only:
            continue
        mine = {k: q for k, q in o.items() if k not in SIDES}
        mine.update(o.get(side, {}))
        quad(part, v[side], n, mine.pop('stuff', stuff), mine.pop('look', look), mine)


def tube(part, x0, x1, cy, cz, r, stuff, n=12, up=False, caps=True, r1=None, **o):
    """A drum along the way it goes, or standing up ({up}: then x0, x1 are heights and cy its x)."""
    r1 = r if r1 is None else r1
    for i in range(n):
        a, b = (i - .5) * 2 * math.pi / n, (i + .5) * 2 * math.pi / n
        m = (a + b) / 2
        if up:
            p = lambda y, q, e: (cy + math.cos(q) * e, y, cz + math.sin(q) * e)
            v = (p(x1, a, r1), p(x1, b, r1), p(x0, b, r), p(x0, a, r))
            quad(part, v, (math.cos(m), 0, math.sin(m)), stuff, .5 + .2 * math.cos(m), o)
        else:
            p = lambda x, q, e: (x, cy + math.cos(q) * e, cz + math.sin(q) * e)
            v = (p(x0, a, r), p(x1, a, r1), p(x1, b, r1), p(x0, b, r))
            quad(part, v, (0, math.cos(m), math.sin(m)), stuff, .44 + .34 * math.cos(m), o)
    if caps and up:
        quad(part, ((cy - r1, x1, cz - r1), (cy + r1, x1, cz - r1), (cy + r1, x1, cz + r1), (cy - r1, x1, cz + r1)), (0, 1, 0), stuff, .7, {'disc': 1})
    elif caps:
        for x, s, e in ((x1, 1, r1), (x0, -1, r)):
            quad(part, ((x, cy + e, cz + s * e), (x, cy + e, cz - s * e), (x, cy - e, cz - s * e), (x, cy - e, cz + s * e)), (s, 0, 0), stuff, .5 if s > 0 else .34, {'disc': 1, **o})


def wheel(part, x, r, spokes, stuff='red'):
    for s in (-1, 1):
        z = s * 14.5
        for q, look in ((z + s * 1.5, .5), (z - s * 1.5, .3)):
            quad(part, ((x - s * r, 2 * r, q), (x + s * r, 2 * r, q), (x + s * r, 0, q), (x - s * r, 0, q)), (0, 0, s if q == z + s * 1.5 else -s), stuff, look, {'spokes': spokes, 'weight': r > 9})
        n = 16                                                 # the tread, so it isn't paper from the front
        for i in range(n):
            a, b = i * 2 * math.pi / n, (i + 1) * 2 * math.pi / n
            p = lambda q, e: (x + math.cos(q) * r, r + math.sin(q) * r, z + e)
            quad(part, (p(a, -1.5), p(b, -1.5), p(b, 1.5), p(a, 1.5)), (math.cos((a + b) / 2), math.sin((a + b) / 2), 0), 'steel', .36, {})
    box(part, x - 1, x + 1, r - 1, r + 1, -13, 13, 'iron', but=('left', 'right'))


# ---------------------------------------------------------------- the engine: number 914, a tank engine off a branch line
E = 'engine'
box(E, -62, 60, 15, 21, -18, 18, 'iron', but=('top',), rivets=5)
box(E, -62, 60, 21, 23, -22, 22, 'black', edge=1)                               # the footplate
for z in (-22, 22):
    box(E, -62, 60, 19, 21, *sorted((z, z - math.copysign(1.4, z))), 'red')     # and its valance
for x in (-30, -2):
    wheel(E, x, 13, 14)
for x in (28, 46):
    wheel(E, x, 7.5, 9)
box(E, 22, 52, 9, 12, -11, 11, 'iron')
for s in (-1, 1):
    box(E, -33, 1, 11.4, 14.2, s * 17 - 1, s * 17 + 1, 'steel', edge=1)         # what joins the wheels
    box(E, -2, 34, 12.4, 14.6, s * 18.6 - .8, s * 18.6 + .8, 'steel', edge=1)
    box(E, 32, 50, 11, 20, s * 16.5 - 4, s * 16.5 + 4, 'green', edge=1, line=2)  # a cylinder
    box(E, 50, 51.5, 11.5, 19.5, s * 16.5 - 3.5, s * 16.5 + 3.5, 'steel', only=('front', 'top', 'under', 'left', 'right'))
    # the splashers over the big wheels
    for x in (-30, -2):
        box(E, x - 13.5, x + 13.5, 23, 28, s * 14 - 2.5, s * 14 + 2.5, 'green', but=('under',), edge=1)
        box(E, x - 9.5, x + 9.5, 28, 30.4, s * 14 - 2.5, s * 14 + 2.5, 'green', but=('under',), edge=1)
    # side tanks
    box(E, -20, 24, 23, 43, s * 17.5 - 4.4, s * 17.5 + 4.4, 'green', but=('under',), line=3, rivets=6)
    box(E, -6, 9, 29, 38, *sorted((s * 21.95, s * 22.7)), 'brass', only=('right',) if s > 0 else ('left',), digits='914', edge=1)
tube(E, -20, 44, 37, 0, 14.5, 'green', rivets=0)
for x in (-14, 6, 26, 42):
    tube(E, x, x + 1.6, 37, 0, 14.9, 'brass', caps=False)
tube(E, 44, 58, 37, 0, 15.4, 'black', rivets=4)
box(E, 44, 58, 21, 28, -11, 11, 'black')
quad(E, ((59, 50, 12.5), (59, 50, -12.5), (59, 25, -12.5), (59, 25, 12.5)), (1, 0, 0), 'black', .62, {'disc': 1, 'edge': 1})
tube(E, 58, 59, 37.5, 0, 12.5, 'steel', n=16, caps=False)
box(E, 59, 60.4, 36.4, 38.6, -9, 9, 'steel', edge=1)                            # the strap and the handle
box(E, 60, 61.6, 34, 41, -.9, .9, 'steel')
tube(E, 50, 66, 51, 0, 4.2, 'black', n=10, up=True, r1=5, caps=False)            # the chimney
tube(E, 66, 68.4, 51, 0, 5.8, 'brass', n=10, up=True)
quad(E, ((47.5, 68.6, -3.5), (54.5, 68.6, -3.5), (54.5, 68.6, 3.5), (47.5, 68.6, 3.5)), (0, 1, 0), 'coal', .1, {'disc': 1})
tube(E, 50, 58, 16, 0, 5.4, 'brass', n=12, up=True, r1=5)                        # the dome
tube(E, 58, 61, 16, 0, 5, 'brass', n=12, up=True, r1=2.4)
for z in (-2.4, 2.4):
    tube(E, 51, 57, -8, z, 1.5, 'brass', n=8, up=True)
box(E, 59.2, 60, 53.8, 55, -2, 2, 'iron'), box(E, 57, 62, 55, 63, -3.4, 3.4, 'black', but=('front',), edge=1)
box('engine_lit', 57.2, 62.1, 55.8, 62.2, -2.7, 2.7, 'brass', only=('front',), glow=WARM)
for z in (-15, 15):                                                             # two lamps on the beam
    box(E, 59, 63, 24, 31, z - 2.6, z + 2.6, 'black', but=('front', 'under'), edge=1)
    box('engine_lit', 59, 63.1, 25, 30, z - 2, z + 2, 'brass', only=('front',), glow=WARM)
box(E, 60, 62, 14, 24, -21.5, 21.5, 'red', edge=1, front={'digits': '914', 'size': 1, 'line': 0})
for z in (-13.5, 13.5):
    tube(E, 62, 66, 18.6, z, 2, 'iron', n=8, caps=False), tube(E, 66, 67.4, 18.6, z, 4.2, 'steel', n=10)
box(E, 62, 66, 17, 19, -1, 1, 'steel')
# the cab
box(E, -52, -20, 23, 45, -21.8, -19.8, 'green', edge=1, left={'line': 3, 'rivets': 6}), box(E, -52, -20, 23, 45, 19.8, 21.8, 'green', edge=1, right={'line': 3, 'rivets': 6})
for s in (-1, 1):
    for x in (-52, -23):
        box(E, x, x + 3, 45, 63, s * 20.8 - 1, s * 20.8 + 1, 'green', edge=1)
box(E, -21, -19, 45, 65, -20, 20, 'green', front={'hole': ((5, 4, 13, 12), (27, 4, 35, 12))}, back={'hole': ((5, 4, 13, 12), (27, 4, 35, 12))})
box(E, -52, -20, 22.8, 23.6, -20, 20, 'wood', only=('top',), planks=5)
box(E, -26, -21, 23, 45, -11, 11, 'black', but=('front',), back={'rivets': 5}), box('engine_lit', -26.2, -26, 27, 33, -4, 4, 'red', only=('back',), glow=hexed(0xff8a3c))
for y, z in ((37, -6), (37, 0), (39, 6), (34, 7)):
    box(E, -27.4, -26, y, y + 3, z - 1.5, z + 1.5, 'brass')
box(E, -56, -16, 65, 66.6, -23, 23, 'roof', edge=1), box(E, -56, -16, 66.6, 68, -17, 17, 'roof', edge=1)
box(E, -62, -52, 23, 48, -21.8, 21.8, 'green', edge=1, left={'line': 2}, right={'line': 2}, back={'line': 4, 'rivets': 6}, but=('top', 'under'))
for i in range(26):
    x, z = -61 + R() * 8, -20 + R() * 40
    box(E, x, x + 3 + R() * 2, 45, 48.5 + R() * 3, z - 2, z + 2, 'coal', but=('under',))
box(E, -64, -62, 14, 24, -21.5, 21.5, 'red', edge=1)

# ---------------------------------------------------------------- a carriage: five compartments, crimson seats, and a lamp in every one
C = 'carriage'
HALF, BAYS = 73, 5
bay = 2 * HALF / BAYS
box(C, -HALF, HALF, 13, 18, -20, 20, 'iron', rivets=6, but=('top',)), box(C, -HALF - 1, HALF + 1, 17.4, 19, -23, 23, 'wood', edge=1)
for x in (-56, -36, 36, 56):
    wheel(C, x, 7.5, 9, 'iron')
for x in (-46, 46):
    box(C, x - 14, x + 14, 8, 12, -17.4, 17.4, 'iron', rivets=5)
holes = []
for i in range(BAYS):
    x0 = round(i * bay)
    holes += [(x0 + 3, 21 - 17, x0 + 9, 21 - 3), (x0 + 11, 4, x0 + 19, 18), (x0 + 21, 4, x0 + 27, 18)]
for s in (-1, 1):
    out, in_ = ('right', 'left') if s > 0 else ('left', 'right')
    z = sorted((s * 21, s * 22.4))
    box(C, -HALF, HALF, 19, 38, *z, 'green', only=(out,), edge=1, planks=round(bay), line=0)
    box(C, -HALF, HALF, 19, 38, *z, 'wood', only=(in_,), planks=4)
    box(C, -HALF, HALF, 38, 39.4, *sorted((s * 21, s * 22.9)), 'brass', edge=1)
    box(C, -HALF, HALF, 39.4, 61.4, *z, 'cream', only=(out,), edge=1, hole=holes, soot=.1)
    box(C, -HALF, HALF, 39.4, 61.4, *z, 'wood', only=(in_,), hole=holes, rim='wood')
    for i in range(BAYS):                                                       # doors: a line round each, a handle, a step
        x = -HALF + i * bay
        box(C, x + 9.6, x + 10.6, 19, 61, *sorted((s * 22.4, s * 22.9)), 'green', but=('top', 'under')), box(C, x + 19.4, x + 20.4, 19, 61, *sorted((s * 22.4, s * 22.9)), 'green', but=('top', 'under'))
        box(C, x + 17, x + 18.6, 35, 36.6, *sorted((s * 22.4, s * 23.6)), 'brass')
        box(C, x + 13, x + 17, 26, 32, *sorted((s * 22.4, s * 22.7)), 'brass', only=(out,), edge=1)
    box(C, -HALF + 4, HALF - 4, 9, 10.4, *sorted((s * 19, s * 24)), 'wood', planks=9)
for x in (-HALF, HALF):
    box(C, *sorted((x, x - math.copysign(1.6, x))), 19, 62, -21.4, 21.4, 'green', edge=1, planks=6, front={'line': 3}, back={'line': 3})
    for z in (-13.5, 13.5):
        d = math.copysign(1, x)
        tube(C, *sorted((x, x + d * 3)), 16, z, 2, 'iron', n=8, caps=False), tube(C, *sorted((x + d * 3, x + d * 4.2)), 16, z, 3.8, 'steel', n=10)
box(C, -HALF, HALF, 18.6, 19.4, -21, 21, 'wood', only=('top',), planks=-5)
for i in range(BAYS + 1):                                                       # the walls between them, and a bench against each
    x = max(-HALF + 1.6, min(HALF - 1.6, -HALF + i * bay))
    if 0 < i < BAYS:
        box(C, x - .8, x + .8, 19, 50, -21, 21, 'wood', but=('under', 'left', 'right'), planks=5, edge=1)
    for d in (-1, 1):
        if i == 0 and d < 0 or i == BAYS and d > 0:
            continue
        a, b = sorted((x + d * .8, x + d * 8))
        box(C, a, b, 24, 28, -20, 20, 'seat', buttons=1, but=('left', 'right')), box(C, a, b, 19, 24, -20, 20, 'wood', only=('front', 'back'))
        a, b = sorted((x + d * .8, x + d * 2.8))
        box(C, a, b, 28, 44, -20, 20, 'seat', buttons=1, but=('left', 'right', 'under'))
        a, b = sorted((x + d * .8, x + d * 7))
        box(C, a, b, 52, 52.8, -20, 20, 'brass', planks=3, but=('left', 'right'))
box(C, -HALF, HALF, 61, 61.6, -21, 21, 'cream', only=('under',), look=.4)
for y, w in ((61.4, 24), (63, 20.5), (64.4, 14)):
    box(C, -HALF - 1.6, HALF + 1.6, y, y + 1.6, -w, w, 'roof', edge=1, but=() if y < 62 else ('under',))
for i in range(BAYS):
    x = -HALF + (i + .5) * bay
    box(C, x - 1.4, x + 1.4, 66, 69, -1.4, 1.4, 'black', but=('under',)), box(C, x - 2.4, x + 2.4, 59.6, 61, -2.4, 2.4, 'brass', but=('top',))
    box('carriage_lit', x - 1.8, x + 1.8, 56.8, 59.6, -1.8, 1.8, 'brass', but=('top',), glow=WARM)

# ---------------------------------------------------------------- eight blocks of one rail, bolted down at every sleeper
box('rail', -64, 64, .9, 2.4, -.8, .8, 'steel', but=('under', 'front', 'back'), top={'look': .8}, left={'stuff': 'rust'}, right={'stuff': 'rust'})
box('rail', -64, 64, 0, .9, -1.7, 1.7, 'rust', but=('under', 'front', 'back'))
for x in range(-56, 64, 32):
    box('rail', x - 2, x + 2, 0, 1.6, -3.4, 3.4, 'iron', but=('under',), edge=1)

(ASSETS / 'textures/entity').mkdir(parents=True, exist_ok=True)
sheet.save(ASSETS / 'textures/entity/nine_fourteen.png')
(ASSETS / 'models/nine_fourteen.json').write_text(json.dumps({'sheet': SHEET, 'bones': parts}, separators=(',', ':')) + '\n', encoding='utf-8')
print({k: len(v) for k, v in parts.items()}, 'sheet used to', shelf['y'] + shelf['h'], 'of', SHEET)


def look(out):
    """A plain look at both, for whoever is changing them."""
    W, H = 1500, 1000
    im, deep = Image.new('RGB', (W, H), (30, 32, 38)), [[-1e9] * W for _ in range(H)]
    im_px = im.load()
    for part, oy, turn in (('engine', 380, .62), ('carriage', 860, .62)):
        cy, sy, cp, sp = math.cos(turn), math.sin(turn), math.cos(.38), math.sin(.38)
        for name in (part, part + '_lit'):
            for f in parts[name]:
                pts = []
                for x, y, z, u, v in f['v']:
                    a, b = x * cy - z * sy, x * sy + z * cy
                    pts.append((W / 2 + a * 7.4, oy - (y * cp - b * sp) * 7.4, b * cp + y * sp, u, v))
                n = max(1, int(max(math.dist(pts[0][:2], pts[1][:2]), math.dist(pts[3][:2], pts[2][:2]))) + 1)
                m = max(1, int(max(math.dist(pts[0][:2], pts[3][:2]), math.dist(pts[1][:2], pts[2][:2]))) + 1)
                nx, ny, nz = f['n']
                sh = .62 + .38 * max(0, (nx * .3 + ny * .8 + nz * .5)) if not name.endswith('_lit') else 1
                for i in range(n + 1):
                    s = i / n
                    top = [p + (q - p) * s for p, q in zip(pts[0], pts[1])]
                    bot = [p + (q - p) * s for p, q in zip(pts[3], pts[2])]
                    for j in range(m + 1):
                        t = j / m
                        X, Y, D, u, v = (p + (q - p) * t for p, q in zip(top, bot))
                        X, Y = int(X), int(Y)
                        if 0 <= X < W and 0 <= Y < H and D > deep[Y][X]:
                            c = px[min(SHEET - 1, max(0, int(min(u, max(a[3] for a in pts) - .01)))), min(SHEET - 1, max(0, int(min(v, max(a[4] for a in pts) - .01))))]
                            if c[3]:
                                deep[Y][X] = D
                                im_px[X, Y] = tuple(int(q * sh) for q in c[:3])
    im.save(out)


if '--look' in sys.argv:
    look(sys.argv[sys.argv.index('--look') + 1])
