"""Draws the Director of the Bureau of Meridian Survey (docs/the-director.md): his skin, his boss bar and the Noon Glass, the
lens on a staff he carries and leaves behind. All original.

    py -3 tools/generate-director.py [--preview <folder>]

The Noon Glass stands along +Y in model space, its lens in the X-Y plane facing Z, the grip at 8, 8, 8. Boxes, packing and
painting come from tools/generate-hiro-sword.py; the skin's helpers and the Bureau's colours from generate-outpost-art.py;
the bar's canvas from bar_canvas.py. The numbers a held item's axes follow are in docs/agents/previews.md.
"""
import importlib.util
import json
import math
import sys
from pathlib import Path

from PIL import Image

TOOLS = Path(__file__).resolve().parent
ROOT = TOOLS.parent
ASSETS = ROOT / 'src/main/resources/assets/heroesevolved'
sys.path.insert(0, str(TOOLS))
from bar_canvas import CHANNEL, Canvas, mix, preview  # noqa: E402


def load(name):
    spec = importlib.util.spec_from_file_location(name.replace('-', '_'), TOOLS / f'{name}.py')
    module = importlib.util.module_from_spec(spec)
    sys.modules[spec.name] = module
    spec.loader.exec_module(module)
    return module


sword, art = load('generate-hiro-sword'), load('generate-outpost-art')
sword.WIDTH, sword.HEIGHT, sword.PER = 256, 256, 8
sword.UVX, sword.UVY = 16 / 256, 16 / 256
Box, lerp, add = sword.Box, sword.lerp, sword.add

WHITE, PALE, SKY = (255, 252, 240), (255, 236, 186), (196, 220, 232)
BRASS_DARK, BRASS, BRASS_LIGHT = (104, 76, 30), (176, 134, 58), (236, 206, 128)
SLATE_DARK, SLATE, SLATE_LIGHT = (30, 36, 44), (50, 60, 72), (84, 98, 112)
ORANGE, ORANGE_DARK = (242, 140, 40), (170, 82, 14)


# ------------------------------------------------------------------------------------------------ the Noon Glass
FOOT, GRIP0, GRIP1, NECK = -1.6, 5.2, 10.8, 22.4
HEAD, LENS, RIM = 26.4, 2.45, 3.2          # the lens's middle, its reach, and the ring's


def shaft(p):
    """Slate-lacquered ash, lit down one side."""
    return add(lerp(SLATE_LIGHT, SLATE_DARK, p.a * 1.1), 3 * math.sin(p.y * 9))


def brass(p):
    return sword.edge_lit(p, BRASS, BRASS_LIGHT, BRASS_DARK)


def grip(p):
    """Orange cord, wound."""
    k = (p.y * 2.4 + p.a * .8) % 1
    return lerp(ORANGE_DARK, ORANGE, 1 - abs(k - .4) * 1.6)


def lens(p):
    """The noon in it: white in the middle, gold to its edge, the meridian across it."""
    d = math.hypot(p.x - 8, p.y - HEAD) / LENS
    if abs(p.x - 8) < .13:
        return ORANGE
    return lerp(WHITE, lerp(PALE, ORANGE, .55), d ** 2.2)


def petal(p):
    """A leaf of mirror: sky in it, a bright edge."""
    c = lerp(SKY, WHITE, p.b)
    return lerp(c, (120, 146, 164), .7) if (p.i + p.j) % 7 == 0 else c


def every(painter):
    return {f: painter for f in ('north', 'south', 'east', 'west', 'up', 'down')}


def turned(box, angle):
    """About the lens's middle, in its own plane; vanilla allows 22.5 degree steps to 45."""
    box.rotation = {'origin': (8, HEAD, 8), 'axis': 'z', 'angle': angle}
    return box


def noon_glass():
    boxes = [Box('spike', (7.75, FOOT, 7.75), (8.25, FOOT + 1.2, 8.25), every(brass)),
             Box('ferrule', (7.4, FOOT + 1.2, 7.4), (8.6, FOOT + 2, 8.6), every(brass)),
             Box('shaft low', (7.55, FOOT + 2, 7.55), (8.45, GRIP0, 8.45), every(shaft)),
             Box('grip', (7.4, GRIP0, 7.4), (8.6, GRIP1, 8.6), every(grip)),
             Box('shaft high', (7.55, GRIP1, 7.55), (8.45, NECK - .9, 8.45), every(shaft)),
             Box('collar', (7.3, NECK - .9, 7.3), (8.7, NECK - .4, 8.7), every(brass)),
             Box('neck', (7.6, NECK - .4, 7.6), (8.4, HEAD - RIM + .3, 8.4), every(brass))]
    # The ring: eight sides of an octagon, four of them the other four turned 45 degrees.
    side = RIM * math.tan(math.pi / 8)
    for k, (lo, hi) in enumerate((((8 - side, HEAD - RIM), (8 + side, HEAD - RIM + .55)), ((8 - side, HEAD + RIM - .55), (8 + side, HEAD + RIM)),
                                  ((8 - RIM, HEAD - side), (8 - RIM + .55, HEAD + side)), ((8 + RIM - .55, HEAD - side), (8 + RIM, HEAD + side)))):
        for angle in (0, 45):
            boxes.append(turned(Box(f'ring {k} {angle}', (lo[0], lo[1], 7.5), (hi[0], hi[1], 8.5), every(brass)), angle))
    # The lens: two squares crossed make its round.
    half = LENS * .765
    for k, angle in enumerate((0, 45)):
        z = .22 - .03 * k
        lit = turned(Box(f'lens {angle}', (8 - half, HEAD - half, 8 - z), (8 + half, HEAD + half, 8 + z), {'north': lens, 'south': lens}, shade=False), angle)
        boxes.append(lit)
    # Eight leaves of mirror, folded out round it: long ones at the quarters, short between.
    for k, angle in ((0, 0), (1, 45)):
        reach, wide = (1.9, .8) if k == 0 else (1.2, .62)
        for name, lo, hi in (('up', (8 - wide, HEAD + RIM), (8 + wide, min(32, HEAD + RIM + reach))), ('left', (8 - RIM - reach, HEAD - wide), (8 - RIM, HEAD + wide)),
                             ('right', (8 + RIM, HEAD - wide), (8 + RIM + reach, HEAD + wide))) + (() if k == 0 else (('down', (8 - wide, HEAD - RIM - reach), (8 + wide, HEAD - RIM)),)):
            boxes.append(turned(Box(f'petal {name} {angle}', (lo[0], lo[1], 7.85), (hi[0], hi[1], 8.15), every(petal)), angle))
    return boxes


def write_glass(out):
    boxes = noon_glass()
    image = sword.paint(boxes, sword.pack(boxes))
    image.save(ASSETS / 'textures/item/noon_glass.png', optimize=True)
    made = sword.model(boxes, 'noon_glass', 'Heroes Evolved: the Noon Glass, the Bureau of Meridian Survey\'s lens on a staff, written by '
                                            'tools/generate-director.py with its texture. Staff along +Y, the lens facing Z, the grip at 8, 8, 8.')
    for element in made['elements']:
        if element['name'].startswith('lens'):
            element['neoforge_data'] = {'block_light': 15, 'sky_light': 15}
    # In the hand +Y points out of the fist and +Z up the arm: turned 50 degrees from one to the other, it stands upright
    # when the arm is lifted 40 (DirectorRenderer turns his wrist from there; a player's idle arm leaves it leaning a
    # little forward). In first person it stands up the right of the view, its lens just inside the top.
    made['display'] = {
        'thirdperson_righthand': {'rotation': [50, 0, 0], 'translation': [0, .5, 0], 'scale': [1.1, 1.1, 1.1]},
        'thirdperson_lefthand': {'rotation': [50, 0, 0], 'translation': [0, .5, 0], 'scale': [1.1, 1.1, 1.1]},
        'firstperson_righthand': {'rotation': [-8, -14, 6], 'translation': [.6, -.4, -.6], 'scale': [.56, .56, .56]},
        'firstperson_lefthand': {'rotation': [-8, 14, -6], 'translation': [.6, -.4, -.6], 'scale': [.56, .56, .56]},
        'gui': {'rotation': [0, 0, -45], 'translation': [-2.9, -2.9, 0], 'scale': [.6, .6, .6]},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [.5, .5, .5]},
        'fixed': {'rotation': [0, 180, 45], 'translation': [4, -4, 0], 'scale': [.85, .85, .85]},
        'head': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]},
    }
    (ASSETS / 'models/item/noon_glass.json').write_text(json.dumps(made, indent=2) + '\n', encoding='utf-8', newline='\n')
    print('wrote noon_glass:', len(boxes), 'boxes')


# ------------------------------------------------------------------------------------------------ his skin
def skin():
    """A long slate greatcoat lined in orange, high collar, white gloves; white hair swept back; round smoked lenses; no hat."""
    im = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    px = im.load()
    box, rect = art.box, art.rect
    face, hair, hair_dark = (206, 168, 142), (226, 226, 222), (178, 180, 180)
    coat, dark, light, black = (44, 52, 62), (28, 33, 40), (66, 76, 88), (18, 18, 22)
    glove = (226, 224, 214)
    box(px, 0, 0, 8, 8, 8, face)
    rect(px, 8, 0, 15, 7, hair)
    for x0 in (0, 16):
        rect(px, x0, 8, x0 + 7, 11, hair)
    rect(px, 24, 8, 31, 13, hair)
    for x in range(8, 16):                                      # combed straight back
        for y in range(0, 8):
            if (x * 3 + y // 3) % 4 == 0:
                px[x, y] = hair_dark + (255,)
    for x in range(24, 32):
        for y in range(8, 14):
            if (x + y // 4) % 3 == 0:
                px[x, y] = hair_dark + (255,)
    rect(px, 5, 10, 7, 15, face); rect(px, 16, 10, 18, 15, face)
    px[7, 11] = px[16, 11] = hair_dark + (255,)
    rect(px, 8, 8, 15, 8, hair)
    px[8, 9] = px[15, 9] = hair + (255,)
    for ex in (9, 13):                                          # brows, then the lenses, on the skin and again standing off it
        px[ex, 10] = px[ex + 1, 10] = hair_dark + (255,)
        px[ex, 12] = px[ex + 1, 12] = (24, 22, 26, 255)
    px[11, 13] = px[12, 13] = art.mix(face, (90, 50, 40), .3) + (255,)
    px[10, 13] = px[13, 13] = art.mix(face, (90, 50, 40), .16) + (255,)
    rect(px, 10, 15, 13, 15, art.mix(face, (110, 56, 48), .5))
    px[9, 14] = px[14, 14] = art.mix(face, (90, 50, 40), .22) + (255,)
    rect(px, 8, 7, 15, 7, hair)
    # The lenses, on the outer layer: two dark rounds with a spark of the sun in each, a wire between and to the ears.
    for ex in (41, 45):
        rect(px, ex, 11, ex + 1, 12, (22, 20, 24))
        px[ex, 11] = ORANGE + (255,)
    px[43, 11] = px[44, 11] = BRASS + (255,)
    for x in (*range(34, 40), *range(48, 54)):
        px[x, 11] = BRASS_DARK + (255,)
    # The coat: shoulders, a high collar, an orange lining showing down the open front, a dark waistcoat and a white stock.
    box(px, 16, 16, 8, 4, 12, coat)
    rect(px, 22, 20, 25, 31, black)
    rect(px, 23, 20, 24, 21, (236, 234, 226))
    for y in range(20, 32):
        px[21, y] = px[26, y] = ORANGE + (255,)
        px[20, y] = px[27, y] = light + (255,)
    for y in (23, 26, 29):
        px[23, y] = BRASS_LIGHT + (255,)
    rect(px, 16, 30, 20, 30, dark); rect(px, 27, 30, 39, 30, dark)
    for x, y in ((34, 22), (35, 21), (36, 21), (37, 22), (37, 23), (37, 24), (36, 25), (35, 25), (34, 24), (34, 23)):
        px[x, y] = ORANGE + (255,)
    for y in range(20, 27):
        px[36 if y % 2 else 35, y] = (236, 236, 230, 255)
    for ax, ay in ((40, 16), (32, 48)):
        box(px, ax, ay, 4, 4, 12, coat)
        rect(px, ax, ay + 12, ax + 15, ay + 12, ORANGE)         # turned-back cuffs
        rect(px, ax, ay + 13, ax + 15, ay + 15, glove)
        rect(px, ax + 8, ay, ax + 11, ay + 3, glove)
        rect(px, ax + 4, ay + 4, ax + 7, ay + 4, light)
    for lx, ly in ((0, 16), (16, 48)):                          # the coat to the shin, its lining at the opening, black boots
        box(px, lx, ly, 4, 4, 12, coat)
        rect(px, lx, ly + 12, lx + 15, ly + 15, black)
        rect(px, lx, ly + 11, lx + 15, ly + 11, ORANGE_DARK)
        rect(px, lx + 8, ly, lx + 11, ly + 3, black)
        inner = lx + 4 if (lx, ly) == (0, 16) else lx + 7       # each leg's front, on the side nearest the other
        inner = lx + 7 if (lx, ly) == (0, 16) else lx + 4
        for y in range(ly + 4, ly + 11):
            px[inner, y] = ORANGE + (255,)
    # The outer layer: the collar up to the jaw behind and at the sides, and the coat's skirt standing off the legs.
    for lx, ly in ((0, 32), (0, 48)):
        rect(px, lx, ly + 4, lx + 15, ly + 10, coat)
        for x in range(lx, lx + 16):
            if x % 4 == 0:
                rect(px, x, ly + 5, x, ly + 10, dark)
        gap = lx + 7 if ly == 32 else lx + 4
        for y in range(ly + 4, ly + 11):
            px[gap, y] = (0, 0, 0, 0)
    rect(px, 16, 36, 19, 37, coat); rect(px, 28, 36, 39, 37, coat); rect(px, 20, 36, 21, 37, coat); rect(px, 26, 36, 27, 37, coat)
    art.grain(im, 3, 211)
    im.save(ASSETS / 'textures/entity/director.png')
    print('drew the Director')
    return im


# ------------------------------------------------------------------------------------------------ his bar
def bar():
    """A slate rule with the hours cut into it, shut on both sides by a shutter; over it the sun, half risen, cut by the noon line."""
    c, glow = Canvas(), Canvas()
    out = (12, 14, 18)
    rows = {26: out, 27: SLATE_LIGHT, 28: SLATE, 38: SLATE, 39: SLATE_DARK, 40: out}
    for x in range(16, 241):
        for y in range(26, 41):
            c.put(x, y, rows.get(y, mix(SLATE, SLATE_DARK, (y - 29) / 8)))
    x0, y0, w, h = CHANNEL
    c.rect(x0 - 1, y0 - 1, x0 + w, y0 + h, out)
    c.rect(x0, y0, x0 + w - 1, y0 + h - 1, (10, 9, 8))
    # A ruler's marks along its lower edge, long at each tenth, in brass.
    for i in range(41):
        x = x0 + round((w - 1) * i / 40)
        for y in range(41, 45 if i % 4 == 0 else 43):
            c.put(x, y, BRASS_LIGHT if i % 4 == 0 else BRASS)
    # The shutters: three slats folded at each end.
    for side in (-1, 1):
        edge = 16 if side < 0 else 240
        for k in range(3):
            for y in range(22 + k * 2, 45 - k * 2):
                for d in range(3):
                    c.put(edge + side * (k * 4 + d), y, (SLATE_LIGHT, SLATE, SLATE_DARK)[d])
            glow.glow(edge + side * (k * 4), 33, 150)
    # The sun: a brass limb in degrees, orange inside, its rays shut to spokes, the line through it to the rule.
    cx, cy, r = 128, 26, 15
    for y in range(cy - r - 3, cy):
        for x in range(cx - r - 3, cx + r + 4):
            d, a = math.hypot(x - cx, y - cy), math.atan2(cy - y, x - cx)
            if d <= r - 4.5:
                k = d / (r - 4.5)
                c.put(x, y, mix((255, 246, 214), ORANGE, k ** 1.4))
                glow.glow(x, y, 230 - 120 * k)
            elif r - 2.6 < d <= r:
                c.put(x, y, mix(BRASS_DARK, BRASS_LIGHT, .5 + .5 * math.sin(a * 2)))
            elif r < d <= r + 2 and abs((math.degrees(a) / 15) % 1 - .5) > .36:
                c.put(x, y, BRASS_LIGHT)
            elif r - 4.5 < d <= r - 2.6:
                c.put(x, y, out)
    for y in range(4, 26):
        c.put(cx, y, (255, 252, 240))
        glow.glow(cx, y, 255)
    c.outline(out)
    for name, made in (('director_bar', c), ('director_bar_glow', glow)):
        made.save(ASSETS / 'textures/gui' / f'{name}.png')
    print('painted his bar')
    return c, glow


if __name__ == '__main__':
    write_glass(None)
    drawn = skin()
    frame, glow = bar()
    if '--preview' in sys.argv:
        folder = Path(sys.argv[sys.argv.index('--preview') + 1])
        preview(frame, glow, (255, 190, 84), .62, folder / 'director-bar.png')
        drawn.resize((512, 512), Image.NEAREST).save(folder / 'director-skin.png')
