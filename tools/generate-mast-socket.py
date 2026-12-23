"""The socket at the foot of a relay station's mast (turning/MastSocket): its textures, models and block states.

    py -3 tools/generate-mast-socket.py

A plate of the mast's own dark iron with an orange edge, a round three-pin socket in it, and beside that a gauge of eight
steps. What is lit of the gauge is a thin piece of its own, a hair out from the plate, that shines in the dark: amber for the
Forge Energy in it, green once the mast is turned.
"""
import json
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'src/main/resources/assets/heroesevolved'
BLOCK, MODELS = ASSETS / 'textures/block', ASSETS / 'models/block/mast_socket'
STEEL = [(34, 37, 42), (48, 52, 58), (63, 68, 75), (79, 85, 92), (98, 104, 111), (124, 130, 136)]   # dark to light
ORANGE, INK, COPPER = [(150, 68, 18), (196, 92, 26), (224, 118, 40)], (20, 21, 24), [(150, 84, 48), (214, 138, 88)]
AMBER, GREEN = [(255, 176, 58), (255, 214, 120)], [(70, 214, 136), (160, 250, 200)]
GAUGE = (12, 4, 2, 8)                   # from the left, from the top, wide, high: a pixel a step
HOLE = ('..####..', '.######.', '########', '########', '########', '########', '.######.', '..####..')     # the socket, from (2, 4)


def side():
    dice, im = random.Random(9), Image.new('RGBA', (16, 16))
    gx, gy, gw, gh = GAUGE
    for y in range(16):
        for x in range(16):
            edge = min(x, y, 15 - x, 15 - y)
            c = STEEL[2 + (dice.random() < .12)]
            if edge == 0:
                c = ORANGE[2 if x == 0 or y == 0 else 0] if (x in (0, 15)) != (y in (0, 15)) else STEEL[1]      # its corners are bare
                if dice.random() < .1:
                    c = STEEL[2]
            elif edge == 1:
                c = STEEL[4 if x == 1 or y == 1 else 1]
            hx, hy = x - 2, y - 4
            at = lambda i, k: 0 <= i < 8 and 0 <= k < 8 and HOLE[k][i] == '#'
            if at(hx, hy):                                                                                       # its collar, lit from above, round a dark hole
                rim = not all(at(hx + i, hy + k) for i, k in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                c = STEEL[5 if hx + hy < 6 else 4 if hx + hy < 8 else 1] if rim else INK
            if gx - 1 <= x <= gx + gw and gy - 1 <= y <= gy + gh:
                c = STEEL[0] if x < gx or y < gy else STEEL[4] if x == gx + gw or y == gy + gh else INK           # the gauge's window
            im.putpixel((x, y), (*c, 255))
    for x, y, w in ((5, 6, 2), (5, 7, 2), (4, 9, 1), (7, 9, 1), (3, 9, 1), (8, 9, 1)):                            # its three slots: one over, two under
        for i in range(w):
            im.putpixel((x + i, y), (*COPPER[0 if y == 7 or x in (3, 8) else 1], 255))
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):                                                            # bolts
        im.putpixel((x, y), (*STEEL[5], 255))
    im.save(BLOCK / 'mast_socket.png', optimize=True)


def lit(name, tones):
    """The gauge's own picture: a column of steps, brighter down one side."""
    im = Image.new('RGBA', (16, 16), (*tones[0], 255))
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), (*tones[1 if x % 2 == 0 else 0], 255))
    im.save(BLOCK / f'{name}.png', optimize=True)


def gauge(steps, texture):
    gx, gy, gw, gh = GAUGE
    low, top, out = 16 - gy - gh, 16 - gy - gh + steps, .03
    face = {'uv': [0, 0, gw, steps], 'texture': '#lit'}
    shine = {'neoforge_data': {'block_light': 15, 'sky_light': 15, 'ambient_occlusion': False}, 'shade': False}
    a, b = gx, gx + gw                  # as somebody facing the side sees it, from the left
    return {'textures': {'lit': texture, 'particle': 'minecraft:block/polished_deepslate'}, 'elements': [
        {'from': [a, low, 16], 'to': [b, top, 16 + out], 'faces': {'south': face}, **shine},
        {'from': [16 - b, low, -out], 'to': [16 - a, top, 0], 'faces': {'north': face}, **shine},
        {'from': [-out, low, a], 'to': [0, top, b], 'faces': {'west': face}, **shine},
        {'from': [16, low, 16 - b], 'to': [16 + out, top, 16 - a], 'faces': {'east': face}, **shine}]}


def write(path, body):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(body, indent=1) + '\n', encoding='utf-8', newline='\n')


def main():
    side(); lit('mast_socket_amber', AMBER); lit('mast_socket_green', GREEN)
    write(MODELS / 'plate.json', {'parent': 'minecraft:block/cube_column', 'textures': {'side': 'heroesevolved:block/mast_socket', 'end': 'minecraft:block/polished_deepslate'}})
    parts = [{'apply': {'model': 'heroesevolved:block/mast_socket/plate'}}]
    for steps in range(1, 9):
        write(MODELS / f'gauge_{steps}.json', gauge(steps, 'heroesevolved:block/mast_socket_amber'))
        parts.append({'when': {'gauge': str(steps), 'turned': 'false'}, 'apply': {'model': f'heroesevolved:block/mast_socket/gauge_{steps}'}})
    write(MODELS / 'turned.json', gauge(8, 'heroesevolved:block/mast_socket_green'))
    parts.append({'when': {'turned': 'true'}, 'apply': {'model': 'heroesevolved:block/mast_socket/turned'}})
    write(ASSETS / 'blockstates/mast_socket.json', {'multipart': parts})
    print('10 models, 3 textures')


if __name__ == '__main__':
    main()
