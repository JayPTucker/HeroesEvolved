"""What Guynorman left on the floors of his lab (docs/volume-two-chapter-two.md, "Downstairs"): his clocks taken to pieces, every wheel
and pin in rows, sorted by size, one clock to a block; dried blood; and broken plates and loose paper. Three blocks nobody can have
(town/RemainsBlock): their textures, models and blockstates.

    py -3 tools/generate-lab-remains.py            # needs Pillow

Writes under assets/heroesevolved: textures/block/clock_parts.png and blood_*.png, models/block/clock_parts_*.json and blood_*.json,
litter_*.json, blockstates/clock_parts.json, dried_blood.json and floor_litter.json.
"""
import json
import math
import pathlib
import random

from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[1] / 'src/main/resources/assets/heroesevolved'
# The parts' texture is a sheet of 4 x 4 swatches: what each is made of, by its corner.
SWATCH = {'brass': (0, 0), 'gold': (4, 0), 'steel': (8, 0), 'dark': (12, 0), 'face': (0, 4), 'ink': (4, 4), 'red': (8, 4), 'wood': (12, 4), 'china': (0, 8), 'glaze': (4, 8), 'paper': (8, 8), 'lines': (12, 8)}
COLORS = {'brass': (176, 134, 62), 'gold': (214, 176, 88), 'steel': (150, 154, 160), 'dark': (62, 58, 60), 'face': (232, 224, 200), 'ink': (40, 36, 40), 'red': (150, 52, 44), 'wood': (92, 62, 42),
          'china': (228, 226, 218), 'glaze': (86, 118, 158), 'paper': (226, 218, 194), 'lines': (196, 190, 170)}


def save(kind, name, what):
    path = ROOT / kind / f'{name}.json'
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(what, separators=(',', ':')) + '\n', encoding='utf-8', newline='\n')


def swatches():
    rng = random.Random(9)
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for name, (u, v) in SWATCH.items():
        for x in range(4):
            for y in range(4):
                k = 1 + rng.uniform(-.07, .07) + (.12 if x + y < 2 else -.1 if x + y > 4 else 0)
                im.putpixel((u + x, v + y), tuple(max(0, min(255, int(c * k))) for c in COLORS[name]) + (255,))
    im.save(ROOT / 'textures/block/clock_parts.png')


class Parts:
    """Boxes lying on the floor of one block, in its sixteenths."""

    def __init__(self):
        self.elements = []

    def box(self, cx, cz, w, d, h, what, y=0., turn=0):
        u, v = SWATCH[what]
        uv = [u + .5, v + .5, u + 3.5, v + 3.5]
        e = {'from': [round(cx - w / 2, 3), round(y, 3), round(cz - d / 2, 3)], 'to': [round(cx + w / 2, 3), round(y + h, 3), round(cz + d / 2, 3)],
             'faces': {f: {'uv': uv, 'texture': '#parts'} for f in ('north', 'south', 'west', 'east', 'up')}}
        if turn:
            e['rotation'] = {'origin': [round(cx, 3), 0, round(cz, 3)], 'axis': 'y', 'angle': turn}
        self.elements.append(e)

    def wheel(self, x, z, r, what, h=.32):
        """A toothed wheel: two squares, one turned; its hub stands up out of it, and there is a hole in that."""
        side = r * 1.62
        self.box(x, z, side, side, h, what); self.box(x, z, side, side, h * .92, what, 0, 45)
        self.box(x, z, r * .62, r * .62, h + .22, 'dark' if what == 'brass' else 'brass')

    def face(self, x, z, r, h=.4):
        for turn in (0, 45, 22.5, -22.5):
            self.box(x, z, r * 1.7, r * .92, h - .02 * abs(turn) / 45, 'face', 0, turn)
        self.box(x, z, r * .92, r * 1.7, h - .03, 'face')
        for i in range(8):                     # the hours
            a = i * math.pi / 4
            self.box(x + math.cos(a) * r * .68, z + math.sin(a) * r * .68, .34, .34, .06, 'ink', h - .02)


def clock(which):
    rng = random.Random(40 + which)
    p = Parts()
    # Each row begins with its largest at the west end. Nothing touches anything else.
    p.face(3.1, 3.2, 2.2); x = 6.8
    for r in (1.55, 1.3, 1.1):
        p.box(x, 3.2, .42, r * 2.6, .26, 'steel' if r > 1.2 else 'dark'); x += 1.25     # the hands, longest first
    for i in range(4):
        p.box(11.2 + i * 1.15, 3.2, .7 - i * .08, 2.6 - i * .5, .5 - i * .07, 'wood')
    x = 1.7
    for i, r in enumerate((1.5, 1.28, 1.08, .92, .76, .62, .5)):
        p.wheel(x, 7.4, r, 'brass' if (i + which) % 3 else 'gold'); x += r * 1.0 + (1.28, 1.08, .92, .76, .62, .5, 0)[i] + .62
    x = 1.4
    for i in range(6):                         # springs, wound flat
        r = .95 - i * .11
        p.box(x, 10.7, r * 1.5, r * 1.5, .3, 'steel'); p.box(x, 10.7, r * 1.5, r * 1.5, .28, 'steel', 0, 45); p.box(x, 10.7, r * .8, r * .8, .34, 'dark'); x += 2.35 - i * .14
    for i in range(9):                         # pins
        p.box(1.1 + i * 1.62, 12.9, .3, 1.5 - i * .12, .3, 'steel' if i % 4 else 'red')
    for i in range(11):                        # and the screws, down to ones you would lose in your eyebrows
        s = .6 - i * .038
        p.box(1 + i * 1.36, 14.9, s, s, s * .9, 'gold' if i % 2 else 'steel')
    for e in p.elements:                       # by hand, by lamplight: very nearly straight
        j = rng.uniform(-.05, .05)
        e['from'][2] = round(e['from'][2] + j, 3); e['to'][2] = round(e['to'][2] + j, 3)
        if 'rotation' in e:
            e['rotation']['origin'][2] = round(e['rotation']['origin'][2] + j, 3)
    return p.elements


# ---- blood: long dry, nearly black where it was deep
def blood(kind):
    rng = random.Random(kind)
    big, im = 8, Image.new('RGBA', (16, 16), (0, 0, 0, 0))

    def deep(x, z):
        """How much of it is at (x, z), 0 to 1."""
        wob = .9 * math.sin(x * .9 + z * .4) + .7 * math.sin(z * 1.3 - x * .5)
        if kind == 'pool':
            return 1 - math.hypot(x - 8, z - 8) / (7.4 + wob * .55)
        if kind == 'edge':                     # a pool's near side: all of the block at z 16
            return (z - 5.2 - wob * 1.1) / 7
        if kind == 'smear':                    # dragged the length of the block, in streaks, by something as wide as a door
            return .62 - abs(x - 8) / 10 + .34 * math.sin(x * 2.4) + .1 * math.sin(z * .7 + x) - .16
        return max(.7 - math.hypot(x - a, z - b) / r for a, b, r in DROPS)
    DROPS = [(rng.uniform(2, 14), rng.uniform(2, 14), rng.uniform(1.2, 3.4)) for _ in range(9)]
    for x in range(16):
        for z in range(16):
            d = deep(x + .5, z + .5)
            if d <= .04 + rng.uniform(0, .05):
                continue
            k = min(1, d * 1.5)
            c = [int(a + (b - a) * k) for a, b in zip((104, 24, 20), (52, 10, 12))]
            im.putpixel((x, z), tuple(max(0, v + rng.randint(-5, 5)) for v in c) + (255,))
    im.save(ROOT / f'textures/block/blood_{kind}.png')


# ---- broken plates, and paper
def litter(kind, which):
    rng = random.Random(f'{kind}{which}')
    p = Parts()
    turns = (-45, -22.5, 0, 22.5, 45)
    if kind == 'china':
        for i in range(11):
            x, z, s = rng.uniform(1.5, 14.5), rng.uniform(1.5, 14.5), rng.uniform(.8, 2.4)
            t = rng.choice(turns)
            p.box(x, z, s, s * rng.uniform(.4, .8), .3 + i * .01, 'china', 0, t)
            if i % 2:
                p.box(x, z, s * .9, .26, .36 + i * .01, 'glaze', 0, t)
        if which == 0:                         # half a plate, that landed the right way up
            for t in (0, 22.5, -22.5, 45):
                p.box(9.4, 6.2, 4.6, 2, .42 + abs(t) / 900, 'china', 0, t)
            p.box(9.4, 6.2, 2.2, 2.2, .52, 'glaze', 0, 45)
    else:
        for i in range(5 + which):
            x, z, t = rng.uniform(3, 13), rng.uniform(3, 13), rng.choice(turns)
            p.box(x, z, 3.6, 4.8, .06 + i * .07, 'paper', 0, t)
            p.box(x, z, 2.6, 3.4, .075 + i * .07, 'lines', 0, t)
    return p.elements


def main():
    (ROOT / 'textures/block').mkdir(parents=True, exist_ok=True)
    swatches()
    shapes = ('a', 'b', 'c')
    for i, name in enumerate(shapes):
        save('models/block', f'clock_parts_{name}', {'textures': {'parts': 'heroesevolved:block/clock_parts', 'particle': 'heroesevolved:block/clock_parts'}, 'elements': clock(i)})
    turns = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    save('blockstates', 'clock_parts', {'variants': {f'facing={f},shape={i}': {'model': f'heroesevolved:block/clock_parts_{n}', **({'y': y} if y else {})}
                                                     for f, y in turns.items() for i, n in enumerate(shapes + ('a',))}})
    heaps = ('china', 0), ('china', 1), ('paper', 0), ('paper', 1)
    for kind, i in heaps:
        save('models/block', f'litter_{kind}_{i}', {'textures': {'parts': 'heroesevolved:block/clock_parts', 'particle': 'heroesevolved:block/clock_parts'}, 'elements': litter(kind, i)})
    save('blockstates', 'floor_litter', {'variants': {f'facing={f},shape={n}': {'model': f'heroesevolved:block/litter_{k}_{i}', **({'y': y} if y else {})}
                                                      for f, y in turns.items() for n, (k, i) in enumerate(heaps)}})
    kinds = ('pool', 'edge', 'smear', 'drops')
    for k in kinds:
        blood(k)
        save('models/block', f'blood_{k}', {'render_type': 'minecraft:cutout', 'textures': {'blood': f'heroesevolved:block/blood_{k}', 'particle': f'heroesevolved:block/blood_{k}'},
                                            'elements': [{'from': [0, .16, 0], 'to': [16, .16, 16], 'shade': False, 'faces': {'up': {'uv': [0, 0, 16, 16], 'texture': '#blood'}}}]})
    save('blockstates', 'dried_blood', {'variants': {f'facing={f},shape={i}': {'model': f'heroesevolved:block/blood_{k}', **({'y': y} if y else {})}
                                                     for f, y in turns.items() for i, k in enumerate(kinds)}})
    print('PASS: clock parts, blood and litter')


if __name__ == '__main__':
    main()
