"""The reactor room's ironwork at Noonday (registry/NoonIronworkBlock): the thick door that only shuts from the inside, and
the gauges beside it. Writes its textures, its models and its block states.

    py -3 tools/generate-noon-ironwork.py

The door is one picture three blocks wide and four high for each side, cut into twelve cells: parts 0 to 11, by column from
the edge that shuts (0) and by row from the floor. 12 is the button that shuts it, on the inside of the wall, and 13 the same
button pushed in. 14 and 15 are a gauge at rest and one past the red. 16 to 27 are the door's cells again as the blast left
them: bowed out of its frame, its middle column .414 of a block further out than its edges (reborn/TowerGeometry.BOWED), its
window black. 28 to 39 are the shut door once more with Sunborn's mark on its outside (reborn/TowerGeometry.MARK), which the
blast leaves on it as well.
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
HAZARD = [(214, 160, 34), (232, 182, 52)]
BENT = 16                               # the first of the door's cells as the blast left them
WHITE = [(178, 180, 176), (208, 210, 205), (232, 233, 228)]
W, H = 48, 64
WINDOW = (5, 7, 11, 13)                 # in its cell: from the west, up from the floor of it
MARKED = 28                             # and the first of them with Sunborn's mark on it, still straight
MARK = (13.6, 23.2)                     # the middle of it on the outside's own picture: over the window, and to one side
BOW = round(16 * math.tan(math.radians(22.5)), 3)      # how far out its middle column is pushed (a model turns by 22.5 or 45)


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


def button():
    """The button's parts in one 32 by 32 picture: its plate (12 by 14, upper left), its head (8 by 8), the iron it stands on, and the head's side."""
    im, dice = Image.new('RGBA', (32, 32)), random.Random(9)
    for y in range(14):                     # black and yellow round the edge, white inside, and which way it goes
        for x in range(12):
            edge = min(x, y, 11 - x, 13 - y)
            c = (HAZARD[dice.randint(0, 1)] if (x + y) // 2 % 2 else BLACK) if edge < 2 else STEEL[1] if edge == 2 else WHITE[dice.randint(0, 1)]
            im.putpixel((x, y), (*c, 255))
    for x, y in ((0, 0), (11, 0), (0, 13), (11, 13)):
        im.putpixel((x, y), (*STEEL[4], 255))
    for y in range(8):                      # lit from inside: brightest at its middle
        for x in range(8):
            r = math.hypot(x - 3.5, y - 3.5)
            c = (255, 108, 78) if r < 1.6 else (238, 58, 40) if r < 3.2 else (206, 38, 28)
            im.putpixel((16 + x, y), (*c, 255))
            im.putpixel((24 + x, y), (*((150, 26, 20) if r < 3.2 else RED[0]), 255))       # and with its lamp out
    for y in range(8, 16):
        for x in range(8):
            im.putpixel((16 + x, y), (*STEEL[2 + (dice.random() < .3)], 255))
            im.putpixel((24 + x, y), (*RED[0 if y > 11 else 1], 255))
    for y in range(32):
        for x in range(32):
            if im.getpixel((x, y))[3] == 0:
                im.putpixel((x, y), (*STEEL[2], 255))
    im.save(BLOCK / 'noon_button.png', optimize=True)


def scorched(px, seed):
    """A side of the door after it: what steel does when it has been white hot in the middle, and soot round that."""
    dice, out = random.Random(seed), {}
    for (x, y), c in px.items():
        r = math.hypot((x - 23.5) / 24, (y - 34) / 34) + (dice.random() - .5) * .16
        tint = (1.0, .86, .62) if r < .34 else (.86, .62, .66) if r < .5 else (.52, .58, .78) if r < .68 else (.5, .48, .47) if r < .95 else (.36, .35, .35)
        out[x, y] = tuple(max(0, min(255, round(v * k))) for v, k in zip(c, tint))
    return out


def marked(px, seed):
    """The outside with all the sun one of them had thrown at one place on it: the paint gone and the steel blued and pitted in the
    middle, soot blown out from it in streaks. Nothing is bent, and nothing is through."""
    dice, out = random.Random(seed), dict(px)
    rays = [(math.tau * (i + .75 * dice.random()) / 13, 12 + 13 * dice.random() ** 1.4, .07 + .08 * dice.random()) for i in range(13)]
    for (x, y), c in px.items():
        dx, dy = x + .5 - MARK[0], y + .5 - MARK[1]
        turn, rough = math.atan2(dy, dx), dice.random()
        r = math.hypot(dx, dy) * (1 + .16 * math.sin(turn * 3 + 1.1) + .1 * math.sin(turn * 7 + 2))      # torn, and not a circle
        streak = max([0] + [1 - (r - 5) / (far - 5) for at, far, wide in rays if r < far and abs((turn - at + math.pi) % math.tau - math.pi) < wide * (1.5 - .9 * r / far) + .4 / max(r, 1)])
        if r < 2.2 + rough * 1.2:                                   # bare, and pitted
            c = [(38, 36, 40), (82, 84, 90), (104, 107, 113)][0 if rough < .3 else 1 if rough < .75 else 2]
        elif r < 4.2 + rough:                                       # what heat leaves on steel: straw, purple, blue
            c = [(94, 72, 48), (68, 48, 60), (46, 54, 76)][min(2, int((r - 2.2) / .8))]
        elif r < 6.6 + rough * 1.8:
            k = .2 + .13 * rough
            c = tuple(round(v * k) for v in c)
        elif streak > 0 and rough < .5 + streak:
            k = .8 - .58 * min(1, streak * 1.4)
            c = tuple(round(v * k) for v in c)
        elif r < 11 and rough < .4:
            c = tuple(round(v * .62) for v in c)
        out[x, y] = tuple(c)
    return out


def glass():
    # Clear, but for the shine on it: tinted all over it would be a translucent block, and those hide every light drawn behind
    # them. What is behind this one is the whole of the last thing anybody sees of her.
    im = Image.new('RGBA', (16, 16))
    x0, y0, x1, y1 = WINDOW
    for x, y in ((x0, 0), (x0 + 1, 0), (x0, 1), (x1 - 1, 4), (x1 - 1, 5), (x1 - 2, 5)):
        im.putpixel((x, 16 - y1 + y), (206, 226, 224, 255))
    im.save(BLOCK / 'noon_door_glass.png', optimize=True)
    # The same burnt black from behind, and crazed all over: nobody sees through it again.
    im, dice = Image.new('RGBA', (16, 16)), random.Random(31)
    for y in range(16):
        for x in range(16):
            k = dice.randint(0, 10)
            im.putpixel((x, y), (26 + k, 22 + k, 20 + k, 255))
    for i in range(7):
        turn, x, y = math.tau * i / 7 + .3, 8.0, 7.0
        for _ in range(11):
            turn += (dice.random() - .5) * .9
            x, y = x + math.cos(turn) * .8, y + math.sin(turn) * .8
            if 0 <= x < 16 and 0 <= y < 16:
                im.putpixel((int(x), int(y)), (92, 74, 60, 255))
    im.save(BLOCK / 'noon_door_glass_burnt.png', optimize=True)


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


def bowed(elements, c):
    """The same pieces of column `c` with the middle of the door pushed out: the sides swing out on their outer edges, and carry it."""
    for e in elements:
        if c == 1:
            e['from'][2] = round(e['from'][2] - BOW, 3)
            e['to'][2] = round(e['to'][2] - BOW, 3)
        else:
            e['rotation'] = {'origin': [0 if c == 0 else 16, 8, 0], 'axis': 'y', 'angle': 22.5 if c == 0 else -22.5, 'rescale': True}
    return elements


def pushes(pressed):
    """The button on its plate, flat against the wall behind it: a head as wide as a hand, with eight sides."""
    red, lit = {'uv': [12, 4, 16, 8], 'texture': '#button'}, {'uv': [12, 0, 16, 4] if pressed else [8, 0, 12, 4], 'texture': '#button'}
    iron = {'uv': [8, 4, 12, 8], 'texture': '#button'}
    all_ = lambda face, side: {'south': face, **{k: side for k in ('east', 'west', 'up', 'down')}}
    out = [{'from': [2, 1, 0], 'to': [14, 15, 1.4], 'faces': all_({'uv': [0, 0, 6, 7], 'texture': '#button'}, iron)},
           {'from': [6.5, 15, 0], 'to': [9.5, 16, 1.2], 'faces': all_(iron, iron)}]       # what carries it up to the rail
    def eight(r, z0, z1, face, side):
        half = round(r * math.tan(math.radians(22.5)), 3)
        for w, h in ((r, half), (half, r)):
            for turn in (0, 45):
                e = {'from': [8 - w, 8 - h, z0], 'to': [8 + w, 8 + h, z1 + (.02 if turn else 0) + (.01 if w == r else 0)], 'faces': all_(face, side)}
                if turn:
                    e['rotation'] = {'origin': [8, 8, 0], 'axis': 'z', 'angle': 45}
                out.append(e)
    eight(4.4, 1.4, 2.6, iron, iron)
    eight(3.7, 2.6, 3.4 if pressed else 6.2, lit, red)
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
    gauge('noon_gauge.png', False); gauge('noon_gauge_red.png', True); glass(); button()
    struck = marked(outside, 17)
    frame(struck, (16 + 16 - x1, 16 + y0))
    sheet('noon_door_out_marked.png', struck, 3)
    sheet('noon_door_out_burnt.png', scorched(struck, 7), 3); sheet('noon_door_in_burnt.png', scorched(inside, 8), 4)
    door = {'out': 'heroesevolved:block/noon_door_out', 'in': 'heroesevolved:block/noon_door_in', 'glass': 'heroesevolved:block/noon_door_glass', 'particle': 'minecraft:block/anvil'}
    burnt = {**door, 'out': 'heroesevolved:block/noon_door_out_burnt', 'in': 'heroesevolved:block/noon_door_in_burnt', 'glass': 'heroesevolved:block/noon_door_glass_burnt'}
    struck = {**door, 'out': 'heroesevolved:block/noon_door_out_marked'}
    def cell(c, r):
        whole = [box(0, 0, 16, 16, c, r)]
        if r * 3 + c == 4:
            pane = {'uv': [x0, 16 - y1, x1, 16 - y0], 'texture': '#glass'}
            whole = [box(0, 0, x0, 16, c, r), box(x1, 0, 16, 16, c, r), box(x0, 0, x1, y0, c, r), box(x0, y1, x1, 16, c, r),
                     {'from': [x0, y0, 3], 'to': [x1, y1, 4.5], 'faces': {'north': pane, 'south': pane}}]
        return whole
    for r in range(4):
        for c in range(3):
            part = r * 3 + c
            model(str(part), cell(c, r), door, 'minecraft:cutout' if part == 4 else None)
            model(str(BENT + part), bowed(cell(c, r), c), burnt)
            model(str(MARKED + part), cell(c, r), struck, 'minecraft:cutout' if part == 4 else None)
    push = {'button': 'heroesevolved:block/noon_button', 'particle': 'minecraft:block/anvil'}
    model('12', pushes(False), push); model('13', pushes(True), push)
    for part, face in ((14, 'noon_gauge'), (15, 'noon_gauge_red')):
        body = {'parent': 'minecraft:block/orientable', 'textures': {'front': f'heroesevolved:block/{face}', 'side': 'minecraft:block/polished_deepslate', 'top': 'minecraft:block/polished_deepslate'}}
        (MODELS / f'{part}.json').write_text(json.dumps(body, indent=1) + '\n', encoding='utf-8', newline='\n')
    turn = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    variants = {}
    for f, y in turn.items():
        for part in range(MARKED + 12):
            variants[f'facing={f},part={part}'] = {'model': f'heroesevolved:block/noon_ironwork/{part}', **({'y': y} if y else {})}
    (ASSETS / 'blockstates/noon_ironwork.json').write_text(json.dumps({'variants': variants}, indent=1) + '\n', encoding='utf-8', newline='\n')
    print(f'{MARKED + 12} models, 10 textures')


if __name__ == '__main__':
    main()
