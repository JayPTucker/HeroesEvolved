"""How far Sylar has split as he dies (docs/the-living-seal.md, "His death"): textures/entity/sylar_rupture_0..9.png and _light.png.

Each picture is the one before it with more on it. The light opens at his heart, where the sword went in, and runs from there: over his
ribs and round his back, down his arms and his legs, and up his neck to his face last of all. A crack is a thread of violet as it opens;
two pictures later it is white, and three after that it gapes. They are twice as fine as his skin (128 by 128): at its own size a crack was as
wide as his mouth, and by the last of them there was no face left to be afraid. 0 and 1 are the burst and his last words (his face his own
still); then one for each of EndGeometry.SPLITS. _light is all of him, for the glow that comes with every split. They are drawn as light (added to
what is under them), so what isn't cracked is black, with nothing in it.

    python3 tools/generate-rupture.py
"""
import random
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/heroesevolved/textures/entity'
STAGES = 10
FINE = 2
# Every part of him as the band round it (its sides unrolled: right, front, left, back): where that is on the skin, its size, the same on the layer over
# it, and where the light comes into it (across, down) from which picture on, with how far it gets for each picture more, how many threads leave each, and which way they run (1 down, -1 up).
TORSO, HEAD = (16, 20, 24, 12), (0, 8, 32, 8)
PARTS = [
    (TORSO, (16, 36), [((8, 4), -2.2), ((9, 5), -1), ((20, 5), 2)], 3.4, 7, 0),
    ((40, 20, 16, 12), (40, 36), [((13, 0), .4), ((5, 0), 1.2), ((9, 0), 3)], 2, 2, 1),   # his right arm
    ((32, 52, 16, 12), (48, 52), [((3, 0), .2), ((7, 0), 1.6), ((13, 0), 2.6)], 2, 2, 1),  # his left
    ((0, 20, 16, 12), (0, 36), [((6, 0), 1), ((13, 0), 2.6)], 2, 2, 1),
    ((16, 52, 16, 12), (0, 52), [((5, 0), 1.7), ((14, 0), 3)], 2, 2, 1),
    (HEAD, (32, 8), [((10, 7), 2.2), ((14, 7), 3.4), ((24, 7), 2.8)], 1.6, 3, -1),
]


def cracks(wide, high, sources, speed, branches, runs, rnd):
    """When each spot of the band splits, as a picture number: jagged threads that wander outward and fork, never a filled patch."""
    when = {}

    def near(x, y, own):
        return sum(((x + dx) % wide, y + dy) in when and ((x + dx) % wide, y + dy) not in own for dx in (-1, 0, 1) for dy in (-1, 0, 1))

    def thread(x, y, dx, dy, at, reach):
        own = {(x, y)}
        when.setdefault((x, y), at)
        turn = 0
        for step in range(reach):
            if turn <= 0:
                # A crack runs straight for a little, and then jags.
                bend = rnd.choice((-1, 1))
                if dx and dy:
                    dx, dy = (dx, 0) if rnd.random() < (.25 if runs else .5) else (0, dy)
                elif dx:
                    dy = runs if runs and rnd.random() < .9 else bend
                else:
                    dx = bend
                turn = rnd.choice((1, 2, 3, 4))
            turn -= 1
            nx, ny = (x + dx) % wide, y + dy
            if not 0 <= ny < high:
                return
            if (nx, ny) in when and (nx, ny) not in own or near(nx, ny, own) > 1:
                return
            x, y = nx, ny
            at += 1 / (speed * FINE)
            when.setdefault((x, y), at)
            own.add((x, y))
            if step > 1 and rnd.random() < .2:
                queue.append((x, y, *rnd.choice([(dy or 1, -dx or 1), (-dy or -1, dx or 1), (dx, dy or rnd.choice((-1, 1)))]), at + .5, rnd.randint(3, 8) * FINE))

    for (sx, sy), start in sources:
        queue = []
        ways = [(1, 1), (-1, 1), (1, -1), (-1, -1), (1, 0), (-1, 0), (0, 1), (0, -1), (1, 1)]
        ways = [w for w in ways if 0 <= sy + w[1] < high and (not runs or w[1] == runs)]
        rnd.shuffle(ways)
        for i, (dx, dy) in enumerate(ways[:branches]):
            thread(sx, sy, dx, dy, start + .45 * i, rnd.randint(9, 17) * FINE)
        while queue:
            x, y, dx, dy, at, reach = queue.pop(rnd.randrange(len(queue)))
            thread(x, y, dx, dy, at, reach)
    return when


def shade(age):
    """What a crack is drawn as once it has been open for {age} pictures."""
    if age < 0: return None
    if age < .8: return 150, 84, 236
    if age < 1.8: return 204, 160, 255
    return 255, 246, 255


def main():
    rnd = random.Random(2473)
    bands = [(tuple(FINE * n for n in at), tuple(FINE * n for n in over), cracks(FINE * at[2], FINE * at[3], [((FINE * x, FINE * y), when) for (x, y), when in sources], speed, branches, runs, rnd))
             for at, over, sources, speed, branches, runs in PARTS]
    for stage in range(STAGES):
        im = Image.new('RGBA', (64 * FINE, 64 * FINE))
        px = im.load()
        for (u, v, wide, high), over, when in bands:
            drawn = {}
            for (x, y), at in when.items():
                age = stage - at
                if shade(age): drawn[x, y] = shade(age)
                # It gapes: the edges of it go too.
                if age >= 3.2:
                    for dx, dy, late in ((1, 0, 0), (0, 1, 1.4), (-1, 0, 3)):
                        if age >= 3.2 + late and 0 <= y + dy < high: drawn.setdefault(((x + dx) % wide, y + dy), (150, 84, 236) if age < 5 + late else (204, 160, 255))
            for (x, y), c in drawn.items():
                for ou, ov in ((u, v), over): px[(ou + x), ov + y] = c + (255,)
        im.save(OUT / f'sylar_rupture_{stage}.png')
    skin = Image.open(OUT / 'sylar.png').convert('RGBA')
    light = Image.new('RGBA', (64, 64))
    light.paste((255, 255, 255, 255), mask=skin.getchannel('A').point(lambda a: 255 if a > 25 else 0))
    light.save(OUT / 'sylar_rupture_light.png')
    print(f'{STAGES} pictures of him splitting, and the light')


if __name__ == '__main__':
    main()
