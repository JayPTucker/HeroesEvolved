"""The reactor room's ironwork at Noonday (registry/NoonIronworkBlock): the thick door that only shuts from the inside, and
the gauges beside it. Writes its textures, its models and its block states.

    py -3 tools/generate-noon-ironwork.py

The door is one picture three blocks wide and four high for each side, cut into twelve cells: parts 0 to 11, by column from
the edge that shuts (0) and by row from the floor. 0 carries the wheel, on the inside only. 12 is that cell without its wheel
and 13 the wheel by itself, for the film in which it turns. 14 and 15 are a gauge at rest and one past the red.
A model faces north: that is its outside. The iron is half a block thick and lies against the outside of its cell.
"""
import json
import math
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'src/main/resources/assets/heroesevolved'
BLOCK = ASSETS / 'textures/block'
MODELS = ASSETS / 'models/block/noon_ironwork'
STEEL = [(34, 37, 42), (48, 52, 58), (63, 68, 75), (79, 85, 92), (98, 104, 111), (124, 130, 136)]   # dark to light
ORANGE, BLACK = [(150, 68, 18), (196, 92, 26), (224, 118, 40)], (26, 26, 28)
RED = [(120, 24, 18), (168, 34, 24), (206, 52, 36)]
WHITE = [(178, 180, 176), (208, 210, 205), (232, 233, 228)]
W, H = 48, 64
WINDOW = (5, 7, 11, 13)                 # in its cell: from the west, up from the floor of it
WHEEL = (8.0, 15.0)                     # its middle, in part 0


def plate(seed, inside):
    """A whole side of the door, 48 by 64."""
    dice, px = random.Random(seed), {}
    for y in range(H):
        for x in range(W):
            worn = .5 + .5 * math.sin(x * .31 + seed) * math.sin(y * .19 + seed * 2)
            t = 2 + (dice.random() < .18) - (dice.random() < .2) + (worn > .82)
            px[x, y] = STEEL[max(0, min(5, t))]
    def line(x0, y0, x1, y1, c):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                px[x, y] = c
    # A frame round it, lit from above, and two bars across: three deep panels.
    for i, (hi, lo) in enumerate(((STEEL[5], STEEL[1]), (STEEL[4], STEEL[1]))):
        line(i, i, W - 1 - i, i, hi); line(i, i, i, H - 1 - i, hi)
        line(i, H - 1 - i, W - 1 - i, H - 1 - i, lo); line(W - 1 - i, i, W - 1 - i, H - 1 - i, lo)
    panels = ((4, 5, 43, 21), (4, 27, 43, 45), (4, 51, 43, 60))
    for x0, y0, x1, y1 in panels:
        line(x0, y0, x1, y0, STEEL[0]); line(x0, y0, x0, y1, STEEL[0])
        line(x0, y1, x1, y1, STEEL[4]); line(x1, y0, x1, y1, STEEL[4])
        for y in range(y0 + 1, y1):
            for x in range(x0 + 1, x1):
                if px[x, y] in STEEL:
                    px[x, y] = STEEL[max(0, STEEL.index(px[x, y]) - 1)]
    # Rivets down the frame and along the bars.
    for x, y in [(2, y) for y in range(6, 62, 8)] + [(45, y) for y in range(6, 62, 8)] + [(x, y) for x in range(8, 44, 8) for y in (24, 48)]:
        px[x, y], px[x, y + 1], px[x + 1, y] = STEEL[5], STEEL[0], STEEL[3]
    # Hazard stripes: along the foot outside, down the edge that shuts inside.
    for y in range(52, 60):
        for x in range(6, 42):
            on = (x + y) // 4 % 2
            px[x, y] = ORANGE[dice.randint(0, 2)] if on else BLACK
            if dice.random() < .07:
                px[x, y] = STEEL[2]
    if inside:
        # An arrow the way it goes.
        for i in range(9):
            for k in range(-1, 2):
                px[30 - i, 12 + k] = WHITE[dice.randint(0, 2)]
        for i in range(5):
            for k in range(-i, i + 1):
                px[19 + i, 12 + k] = WHITE[dice.randint(0, 2)]
    # Streaks where the wet has run off it.
    for _ in range(11):
        x, y = dice.randint(4, 43), dice.randint(6, 40)
        for i in range(dice.randint(3, 9)):
            if px[x, y + i] in STEEL:
                px[x, y + i] = (92, 66, 48) if i < 2 else (78, 62, 52)
    return px


def frame(px, at):
    """A heavy collar round the window's hole, whose lower left corner is `at` on the side's own picture (y from its foot)."""
    x0, y0 = at[0], H - at[1] - 6
    for y in range(y0 - 2, y0 + 8):
        for x in range(x0 - 2, x0 + 8):
            if x0 <= x < x0 + 6 and y0 <= y < y0 + 6:
                continue
            outer = x in (x0 - 2, x0 + 7) or y in (y0 - 2, y0 + 7)
            px[x, y] = STEEL[4 if (x < x0 or y < y0) == outer else 1]
    for x, y in ((x0 - 2, y0 - 2), (x0 + 7, y0 - 2), (x0 - 2, y0 + 7), (x0 + 7, y0 + 7)):
        px[x, y] = STEEL[5]


def sheet(name, px, seed):
    """A side in a 64 by 64 picture, with bare edge iron down its right."""
    dice, im = random.Random(seed), Image.new('RGBA', (64, 64))
    for y in range(64):
        for x in range(64):
            im.putpixel((x, y), (*(px[x, y] if x < W else STEEL[max(0, min(5, 3 + (dice.random() < .2) - (dice.random() < .25) - (y % 16 == 15)))]), 255))
    im.save(BLOCK / name, optimize=True)


def gauge(name, red):
    im, dice = Image.new('RGBA', (16, 16)), random.Random(5)
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 7.5)
            c = STEEL[2 + (dice.random() < .2)] if r > 7.3 else STEEL[5 if x + y < 14 else 1] if r > 6 else WHITE[2 if y < 9 else 1]
            if 3.9 < r <= 5.4:                      # the scale: from lower left, over the top, to the red at lower right
                turn = math.degrees(math.atan2(7.5 - y, x - 7.5)) % 360
                if turn < 40 or turn > 318:
                    c = RED[1]
                elif turn < 225 and int(turn / 22) % 2 == 0:
                    c = STEEL[1]
            im.putpixel((x, y), (*c, 255))
    turn = math.radians(-34 if red else 208)
    for i in range(0, 9):
        r = i * .55
        im.putpixel((round(7.5 + math.cos(turn) * r), round(7.5 - math.sin(turn) * r)), (*(RED[0] if red else BLACK), 255))
    im.putpixel((7, 7), (*BLACK, 255)); im.putpixel((8, 8), (*STEEL[1], 255))
    im.save(BLOCK / name, optimize=True)


def glass():
    im = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            shine = (x + y) % 9 in (0, 1)
            im.putpixel((x, y), (206, 226, 224, 96) if shine else (150, 186, 190, 58))
    im.save(BLOCK / 'noon_door_glass.png', optimize=True)


# ------------------------------------------------------------------ models

def box(x0, y0, x1, y1, c, r, z0=0, z1=8, only=None):
    """A piece of cell (c, r) of the leaf, with the whole side's picture on its two faces and bare iron on its edges."""
    def uv(left, low, right, high, col):        # pixels of the cell, as somebody facing it sees them
        return [round((col * 16 + left) / 4, 3), round(((3 - r) * 16 + 16 - high) / 4, 3), round((col * 16 + right) / 4, 3), round(((3 - r) * 16 + 16 - low) / 4, 3)]
    edge = lambda a, b: [12, 0, 12 + (z1 - z0) / 4, max(.25, (b - a) / 4)]
    faces = {
        'north': {'uv': uv(16 - x1, y0, 16 - x0, y1, 2 - c), 'texture': '#out'},
        'south': {'uv': uv(x0, y0, x1, y1, c), 'texture': '#in'},
        'west': {'uv': edge(y0, y1), 'texture': '#in'}, 'east': {'uv': edge(y0, y1), 'texture': '#in'},
        'up': {'uv': edge(x0, x1), 'texture': '#in', 'rotation': 90}, 'down': {'uv': edge(x0, x1), 'texture': '#in', 'rotation': 90},
    }
    return {'from': [x0, y0, z0], 'to': [x1, y1, z1], 'faces': {k: v for k, v in faces.items() if only is None or k in only}}


def wheel():
    """An eight-sided ring on a hub, out from the inside of the door."""
    cx, cy = WHEEL
    R, half = 5.6, 2.4
    iron = {'uv': [12, 0, 13, 1.25], 'texture': '#in'}
    faces = {k: iron for k in ('north', 'south', 'east', 'west', 'up', 'down')}
    out = [{'from': [cx - 1.5, cy - 1.5, 8], 'to': [cx + 1.5, cy + 1.5, 12.5], 'faces': faces}]
    for a, b in ((5.4, .6), (.6, 5.4)):
        out.append({'from': [cx - a, cy - b, 11], 'to': [cx + a, cy + b, 12], 'faces': faces})
    for turn in (0, 45):
        for dx, dy in ((0, 1), (0, -1), (1, 0), (-1, 0)):
            w, h = (half, .7) if dx == 0 else (.7, half)
            e = {'from': [cx + dx * R - w, cy + dy * R - h, 10.8], 'to': [cx + dx * R + w, cy + dy * R + h, 12.2], 'faces': faces}
            if turn:
                e['rotation'] = {'origin': [cx, cy, 8], 'axis': 'z', 'angle': 45}
            out.append(e)
    return out


def model(name, elements, textures, render=None, ao=True):
    body = {'parent': 'block/block', 'textures': textures}
    if render:
        body['render_type'] = render
    if not ao:
        body['ambientocclusion'] = False
    if elements:
        body['elements'] = elements
    (MODELS / f'{name}.json').write_text(json.dumps(body, indent=1) + '\n', encoding='utf-8', newline='\n')


def main():
    MODELS.mkdir(parents=True, exist_ok=True)
    x0, y0, x1, y1 = WINDOW
    outside, inside = plate(11, False), plate(23, True)
    frame(outside, (16 + 16 - x1, 16 + y0)); frame(inside, (16 + x0, 16 + y0))
    sheet('noon_door_out.png', outside, 3); sheet('noon_door_in.png', inside, 4)
    gauge('noon_gauge.png', False); gauge('noon_gauge_red.png', True); glass()
    door = {'out': 'heroesevolved:block/noon_door_out', 'in': 'heroesevolved:block/noon_door_in', 'glass': 'heroesevolved:block/noon_door_glass', 'particle': 'minecraft:block/anvil'}
    for r in range(4):
        for c in range(3):
            part = r * 3 + c
            whole = [box(0, 0, 16, 16, c, r)]
            if part == 4:
                pane = {'uv': [x0, 16 - y1, x1, 16 - y0], 'texture': '#glass'}
                whole = [box(0, 0, x0, 16, c, r), box(x1, 0, 16, 16, c, r), box(x0, 0, x1, y0, c, r), box(x0, y1, x1, 16, c, r),
                         {'from': [x0, y0, 3], 'to': [x1, y1, 4.5], 'faces': {'north': pane, 'south': pane}}]
            if part == 0:
                model('12', whole, door)
                model('13', wheel(), door)
                whole = whole + wheel()
            model(str(part), whole, door, 'minecraft:translucent' if part == 4 else None)
    for part, face in ((14, 'noon_gauge'), (15, 'noon_gauge_red')):
        body = {'parent': 'minecraft:block/orientable', 'textures': {'front': f'heroesevolved:block/{face}', 'side': 'minecraft:block/polished_deepslate', 'top': 'minecraft:block/polished_deepslate'}}
        (MODELS / f'{part}.json').write_text(json.dumps(body, indent=1) + '\n', encoding='utf-8', newline='\n')
    turn = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    variants = {}
    for f, y in turn.items():
        for part in range(16):
            variants[f'facing={f},part={part}'] = {'model': f'heroesevolved:block/noon_ironwork/{part}', **({'y': y} if y else {})}
    (ASSETS / 'blockstates/noon_ironwork.json').write_text(json.dumps({'variants': variants}, indent=1) + '\n', encoding='utf-8', newline='\n')
    print('16 models, 5 textures')


if __name__ == '__main__':
    main()
