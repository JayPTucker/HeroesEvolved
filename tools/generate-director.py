"""Draws the Director of the Bureau of Meridian Survey (docs/the-director.md): his boss bar and the Noon Glass, the lens on a
staff he carries and leaves behind. His skin is tools/generate-townspeople.py's. All original.

    py -3 tools/generate-director.py [--preview <folder>]

The Noon Glass stands along +Y in model space, its lens in the X-Y plane facing Z, the grip at 8, 8, 8. Boxes, packing and
painting come from tools/generate-hiro-sword.py; the bar's canvas from bar_canvas.py. The numbers a held item's axes follow are in docs/agents/previews.md.
"""
import importlib.util
import json
import math
import sys
from pathlib import Path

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


sword = load('generate-hiro-sword')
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
    frame, glow = bar()
    if '--preview' in sys.argv:
        folder = Path(sys.argv[sys.argv.index('--preview') + 1])
        preview(frame, glow, (255, 190, 84), .62, folder / 'director-bar.png')
