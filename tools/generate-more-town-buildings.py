"""More buildings for the new world's towns (docs/the-new-world.md, "Towns"), in the same drawing kit as
generate-town-buildings.py and by the same rules: drawn facing north on a lot of their own, layer 0 the ground, '_' the lot's
own grass, markers for who lives and works there, nothing worth mining.

    py -3 tools/generate-more-town-buildings.py             # every building here
    py -3 tools/generate-more-town-buildings.py bakery      # those whose name starts so

The first buildings are boxes with a parapet, or houses under one roof. These were asked for so that a street has more than
that to look at (Jay, December 28, 2026), so each has an outline of its own that can be told from the far end of the street:
a jettied gable, a hose tower, a dome, a school's cupola, a corner turret, a mill's sails, an engine in steam. They keep to
docs/agents/create-schematics.md and the building skill: the shape first, three depths to a wall, a roof darker than the walls
with its overhang closed underneath, floor at both ends of every stair, every pane joined on both sides, and a way to every room.

A town has one bell, on its green, and its people meet there: never put a bell block in a building.
"""
import importlib.util
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import blueprint
from blueprint_draft import AIR

_spec = importlib.util.spec_from_file_location('town_buildings', HERE / 'generate-town-buildings.py')
towns = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(towns)
OUT, BACK, CW, CCW = towns.OUT, towns.BACK, towns.CW, towns.CCW
st, slab, trap, noise, Look = towns.st, towns.slab, towns.trap, towns.noise, towns.Look

towns.LOOKS.update({
    # wall, plinth, trim family, trim block, roof family, wood
    'timbered': Look('white_terracotta', 'stone_bricks', 'dark_oak', 'dark_oak_planks', 'red_nether_brick', 'dark_oak', 'stone_bricks', bed='orange'),
    'fire': Look('bricks', 'stone_bricks', 'stone_brick', 'stone_bricks', 'deepslate_tile', 'dark_oak', 'stone_bricks', 'red_concrete', bed='red'),
    'lime': Look('smooth_sandstone', 'polished_andesite', 'sandstone', 'cut_sandstone', 'dark_prismarine', 'dark_oak', 'cut_sandstone', patch='sandstone', bed='green'),
    'rose': Look('cherry_planks', 'stone_bricks', 'birch', 'birch_planks', 'deepslate_tile', 'dark_oak', 'white_concrete', 'pink_terracotta', floor='birch_planks', plaster='white_terracotta', bed='pink'),
    'sage': Look('cyan_terracotta', 'stone_bricks', 'birch', 'birch_planks', 'mud_brick', 'spruce', 'white_concrete', 'light_gray_concrete', floor='spruce_planks', plaster='white_terracotta', bed='cyan'),
})


ROOF_BLOCK = {'mud_brick': 'mud_bricks', 'cobbled_deepslate': 'cobbled_deepslate', 'deepslate_tile': 'deepslate_tiles', 'red_nether_brick': 'red_nether_bricks', 'warped': 'warped_planks', 'dark_oak': 'dark_oak_planks', 'spruce': 'spruce_planks',
              'mangrove': 'mangrove_planks', 'polished_blackstone_brick': 'polished_blackstone_bricks', 'stone_brick': 'stone_bricks'}


def log(wood, axis='y', bare=True):
    return f'{"stripped_" if bare else ""}{wood}_log[axis={axis}]'


class Lot(towns.Town):
    """Town's kit, and walls and rooms drawn as they look: rows of letters, each a block (`key`) or a function of its cell."""

    def write(self, path, name, signs=None, notes=()):
        super().write(path, name, signs=signs, notes=[notes[0].replace('generate-town-buildings', 'generate-more-town-buildings'), *notes[1:]])

    def shapes(self):
        """Each stair's corner, as the game would draw it. (Town's own asks without the namespace, so it misses the corners of
        stairs that stand the right way up.)"""
        def at(x, y, z):
            c = self.get(x, y, z).split(' @')[0] if 0 <= x < self.w and 0 <= y < self.h and 0 <= z < self.d else '.'
            return 'minecraft:air' if c in AIR else c if ':' in c else 'minecraft:' + c
        for y in range(self.h):
            for z in range(self.d):
                for x in range(self.w):
                    c = self.get(x, y, z)
                    if '_stairs[' in c and ' @' not in c and 'shape=' not in c:
                        shape = blueprint.stair_shape(at, x, y, z, blueprint.full_props(at(x, y, z)))
                        if shape and shape != 'straight':
                            self.put(x, y, z, c[:-1] + f',shape={shape}]')

    def _put(self, x, y, z, what):
        self.put(x, y, z, what(x, y, z) if callable(what) else what)

    def front(self, z, y0, rows, key, x0=0):
        """A wall along x: rows from the top down, the last at y0. Letters run west to east, so it reads mirrored from the street."""
        for r, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch != ' ':
                    self._put(x0 + i, y0 + len(rows) - 1 - r, z, key[ch])

    def flank(self, x, y0, rows, key, z0=0):
        """A wall along z: rows from the top down, letters north to south."""
        for r, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch != ' ':
                    self._put(x, y0 + len(rows) - 1 - r, z0 + i, key[ch])

    def room(self, y, rows, key, x0=0, z0=0):
        """One layer of a room: rows north to south, letters west to east; ' ' leaves what is there."""
        for r, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch != ' ':
                    self._put(x0 + i, y, z0 + r, key[ch])

    def check(self, x0, z0, x1, z1, y, a, b):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                self.put(x, y, z, a if (x + z) % 2 else b)

    def roof_z(self, x0, x1, z0, z1, y, wall0, wall1, wall=None, roof=None, inside=True):
        """A gable whose ridge runs north to south, with the rake of each overhang closed by upside-down stairs."""
        r, n = roof or self.look.roof, (x1 - x0) // 2
        for i in range(n + 1):
            a, b = x0 + i, x1 - i
            for z in range(z0, z1 + 1):
                if a < b:
                    self.put(a, y + i, z, st(r, 'east')); self.put(b, y + i, z, st(r, 'west'))
                elif a == b:
                    self.put(a, y + i, z, slab(r))
                if not wall0 <= z <= wall1 and a + 1 < b - 1:
                    self.put(a + 1, y + i, z, st(r, 'west', True)); self.put(b - 1, y + i, z, st(r, 'east', True))
                elif not wall0 <= z <= wall1 and a + 1 == b - 1:
                    self.put(a + 1, y + i, z, slab(r, True))
            for x in range(a + 1, b):
                self.wall(x, y + i, wall0, wall); self.wall(x, y + i, wall1, wall)
                if inside:
                    for z in range(wall0 + 1, wall1):
                        self.put(x, y + i, z, '.')
        if (x1 - x0) % 2:
            for z in range(z0, z1 + 1):
                self.put(x0 + n, y + n + 1, z, slab(r)); self.put(x1 - n, y + n + 1, z, slab(r))
        return y + n

    def roof_x(self, x0, x1, z0, z1, y, wall0, wall1, wall=None, roof=None, inside=True):
        """As roof_z, its ridge west to east."""
        r, n = roof or self.look.roof, (z1 - z0) // 2
        for i in range(n + 1):
            a, b = z0 + i, z1 - i
            for x in range(x0, x1 + 1):
                if a < b:
                    self.put(x, y + i, a, st(r, 'south')); self.put(x, y + i, b, st(r, 'north'))
                elif a == b:
                    self.put(x, y + i, a, slab(r))
                if not wall0 <= x <= wall1 and a + 1 < b - 1:
                    self.put(x, y + i, a + 1, st(r, 'north', True)); self.put(x, y + i, b - 1, st(r, 'south', True))
                elif not wall0 <= x <= wall1 and a + 1 == b - 1:
                    self.put(x, y + i, a + 1, slab(r, True))
            for z in range(a + 1, b):
                self.wall(wall0, y + i, z, wall); self.wall(wall1, y + i, z, wall)
                if inside:
                    for x in range(wall0 + 1, wall1):
                        self.put(x, y + i, z, '.')
        if (z1 - z0) % 2:
            for x in range(x0, x1 + 1):
                self.put(x, y + n + 1, z0 + n, slab(r)); self.put(x, y + n + 1, z1 - n, slab(r))
        return y + n

    def hip2(self, x0, z0, x1, z1, y, roof):
        """A small solid hip roof over what is there already, its overhang left as it is; returns the row above it."""
        i = 0
        while x0 + i < x1 - i and z0 + i < z1 - i:
            self.ring(x0 + i, z0 + i, x1 - i, z1 - i, y + i, lambda f, x, z: st(roof, BACK[f]))
            for x in range(x0 + i + 1, x1 - i):
                for z in range(z0 + i + 1, z1 - i):
                    if self.get(x, y + i, z) in AIR:
                        self.put(x, y + i, z, ROOF_BLOCK.get(roof, roof))
            i += 1
        return y + i

    def pot_on(self, x, y, z, wood='spruce'):
        """A smoking chimney's top: a fire with boards round it, so only its smoke shows."""
        self.put(x, y, z, 'campfire[lit=true]')
        for f, (dx, dz) in OUT.items():
            if 0 <= x + dx < self.w and 0 <= z + dz < self.d and self.get(x + dx, y, z + dz) in AIR:
                self.put(x + dx, y, z + dz, trap(wood, f))

    def ring(self, x0, z0, x1, z1, y, what):
        """`what` round a rectangle's edge: a block, or a function of the way that edge faces out and whether it is a corner."""
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    f = 'north' if z == z0 else 'south' if z == z1 else 'west' if x == x0 else 'east'
                    self.put(x, y, z, what(f, x, z) if callable(what) else what)


# ============================================================================================================== shops
def bakery(g):
    """A half-timbered bakery: a stone ground floor, the floor over it leaning out above the street, a steep gable, and an
    oven at the back whose chimney smokes all day. 11 x 14."""
    l, P, L, X = g.look, 'white_terracotta', log('dark_oak'), log('dark_oak', 'x')

    def stone(x, y, z):
        n = noise(x, y, z, 3)
        return 'cracked_stone_bricks' if n < .1 else 'andesite' if n < .28 else 'stone_bricks'
    key = {'S': stone, 'P': P, 'L': L, 'X': X, 'G': 'glass_pane', 'B': 'dark_oak_planks', '.': '.'}
    g.box(0, 0, 0, 10, 0, 1, 'polished_andesite'); g.box(0, 0, 2, 10, 0, 12, l.base); g.box(0, 0, 13, 10, 0, 13, 'gravel')
    for y in range(1, 5):
        for x in range(11):
            for z in range(2, 13):
                g._put(x, y, z, stone if x in (0, 10) or z in (2, 12) else '.')
    g.check(1, 3, 9, 7, 0, 'terracotta', 'smooth_sandstone'); g.floor(1, 8, 9, 11, 0)
    g.front(2, 1, ['SBBBBBLBLBS',
                   'SGGGGGLGLGS',
                   'SGGGGGL.LGS',
                   'SBBBBBL.LBS'], key)
    g.door(7, 1, 2, 'south')
    # Over the street: a row of brackets, the beam they carry, and the floor above a block further out than the shop.
    for x in range(11):
        g.put(x, 4, 1, 'dark_oak_planks' if x in (6, 8) else st('dark_oak', 'south', True))
    for x in range(1, 6):
        g.put(x, 4, 0, st('red_nether_brick' if x % 2 else 'smooth_sandstone', 'south'))
    g.lamp(6, 3, 1); g.lamp(8, 3, 1)
    for y in (6, 7, 8):
        for x in range(11):
            for z in range(1, 13):
                g.put(x, y, z, '.' if 0 < x < 10 and 1 < z < 12 else L if x in (0, 10) and z in (1, 5, 9, 12) else P)
    g.floor(1, 2, 9, 11, 5)
    for y in (5, 9):
        for z in range(1, 13):
            g.put(0, y, z, log('dark_oak', 'z')); g.put(10, y, z, log('dark_oak', 'z'))
    g.front(1, 5, ['LPGGPLPGGPL',
                   'LPGGPLPGGPL',
                   'LPPPPLPPPPL',
                   'XXXXXXXXXXX'], key)
    g.front(12, 5, ['LPPPPLGGPPL',
                    'LPPPPLGGPPL',
                    'LPPPPLPPPPL',
                    'XXXXXXXXXXX'], key)
    for x in (2, 3, 7, 8):                      # window boxes
        g.put(x, 5, 0, slab('dark_oak', True)); g.put(x, 6, 0, ('flowering_azalea' if x % 2 else 'azalea') + '_leaves[persistent=true]')
    g.roof_z(0, 10, 0, 13, 9, 1, 12, P)
    g.floor(1, 2, 9, 11, 9)
    for z in (1, 12):
        g.front(z, 9, ['    L    ',
                       '   LPL   ',
                       '  PLGLP  ',
                       ' PPLGLPP ',
                       'XXXXXXXXX'], key, 1)
    # The shop: bread in the window, a table by it, the counter across, the oven behind the wall.
    g.flight(1, 10, 0, 5, south=False, fill='spruce_planks')
    for x in range(1, 6):
        g.put(x, 1, 3, slab('spruce', True))
        g.put(x, 2, 3, ('cake', 'candle[candles=3,lit=true]', 'cake', 'potted_red_tulip', 'cake')[x - 1])
    g.table(2, 1, 5); g.chair(3, 1, 5, 'east'); g.put(1, 1, 5, 'barrel[facing=east]'); g.put(9, 1, 3, 'barrel[facing=up]'); g.pot(9, 2, 3, 'oxeye_daisy')
    for x in range(4, 10):
        g.put(x, 1, 6, 'spruce_planks' if x % 2 else 'smooth_sandstone')
    g.put(5, 2, 6, 'cake'); g.put(8, 2, 6, 'cake'); g.pot(9, 2, 6, 'dandelion')
    for x in range(2, 10):
        g.box(x, 1, 8, x, 4, 8, P)
    g.door(4, 1, 8, 'south')
    for x in (6, 7, 8, 9):
        g.put(x, 3, 7, trap('spruce', 'north', True, False))
    g.keeper(6, 1, 7, 'bakery')
    g.box(8, 1, 9, 9, 4, 11, 'bricks'); g.put(8, 1, 10, 'smoker[facing=west,lit=true]'); g.put(8, 2, 10, 'smoker[facing=west,lit=true]')
    g.put(8, 3, 10, st('brick', 'east', True)); g.put(6, 1, 9, 'crafting_table'); g.put(5, 1, 9, 'spruce_planks'); g.put(5, 2, 9, 'candle[candles=2,lit=true]')
    g.put(6, 1, 11, 'white_wool'); g.put(7, 1, 11, 'white_wool'); g.put(7, 2, 11, 'white_wool'); g.loot(5, 1, 11, 'north', 'town_shop')
    g.door(3, 1, 12, 'north')
    g.lamp(3, 4, 4); g.lamp(7, 4, 4); g.lamp(6, 4, 10); g.lamp(3, 4, 7)
    # Upstairs: the room over the street, a bedroom behind, the stairs shut off along the west wall.
    for z in range(6, 12):
        g.box(2, 6, z, 2, 8, z, P)
    for x in range(3, 10):
        g.box(x, 6, 6, x, 8, 6, P)
    g.door(4, 6, 6, 'south')
    g.kitchen(6, 9, 6, 5); g.table(5, 6, 3); g.chair(4, 6, 3, 'west'); g.chair(6, 6, 3, 'east')
    g.put(9, 6, 2, 'bookshelf'); g.put(9, 7, 2, 'bookshelf'); g.put(1, 6, 2, 'barrel[facing=up]'); g.pot(1, 7, 2, 'fern')
    g.bed(6, 6, 10, 'south'); g.bed(7, 6, 10, 'south'); g.put(5, 6, 11, 'barrel[facing=up]'); g.put(5, 7, 11, 'candle[lit=true]')
    g.box(5, 6, 8, 7, 6, 8, 'orange_carpet'); g.box(9, 6, 9, 9, 8, 10, 'bricks'); g.loot(9, 6, 7, 'west')
    g.lamp(3, 8, 4); g.lamp(7, 8, 8); g.lamp(1, 8, 5)
    g.hatch(4, 6, 9, 11, 'north'); g.lamp(5, 13, 4); g.lamp(5, 13, 9)
    g.boxroom([(3, 4), (3, 5), (7, 4), (7, 7), (3, 8)], 10); g.box(5, 10, 5, 5, 10, 8, 'orange_carpet')
    g.box(9, 10, 9, 9, 16, 10, 'bricks'); g.pot_on(9, 17, 10); g.put(9, 17, 9, 'flower_pot')
    g.put(0, 1, 13, 'barrel[facing=up]'); g.put(1, 1, 13, 'white_wool'); g.put(9, 1, 13, log('spruce', 'x', False)); g.put(10, 1, 13, log('spruce', 'x', False)); g.put(10, 2, 13, log('spruce', 'x', False))
    g.sign(5, 5, 0, 'north', 'name', 'THE LONG LOAF|BAKERY')
    return g


# ============================================================================================================== civic
def fire_station(g):
    """The fire station: two arched bays, the engine standing ready in one of them, a pole down from the bunks, and a tower
    to hang wet hose in with a red lamp at its head. 19 x 16."""
    l, T, S = g.look, 'stone_bricks', 'stone_brick'
    x0, x1, z0, z1, up, roof_y = 1, 17, 1, 14, 6, 10
    g.box(0, 0, 0, 18, 0, 0, 'smooth_stone'); g.box(x0, 0, z0, x1, 0, z1, 'smooth_stone')
    g.shell(x0, z0, x1, z1, 1, roof_y - 1)
    g.ring(x0, z0, x1, z1, 1, T); g.ring(x0, z0, x1, z1, up, l.accent); g.floor(x0 + 1, z0 + 1, x1 - 1, z1 - 1, up)
    for a in (6, 12):                           # the bays
        for x in range(a, a + 5):
            for y in range(1, 6):
                g.put(x, y, z0, '.')
            g.put(x, 0, 0, 'gray_concrete' if a < x < a + 4 else 'yellow_concrete'); g.put(x, 0, 1, 'gray_concrete' if a < x < a + 4 else 'yellow_concrete')
        g.put(a, 5, z0, st(S, 'west', True)); g.put(a + 4, 5, z0, st(S, 'east', True))
        for x in range(a, a + 5):
            g.put(x, up, z0 - 1, slab(S, True))
    for x in (11, 17):
        g.box(x, 1, z0, x, 5, z0, T); g.put(x, 4, z0 - 1, 'lantern[hanging=true]'); g.put(x, 5, z0 - 1, st(S, 'south', True)); g.put(x, up, z0 - 1, slab(S, True))
        g.put(x, 4, z0 - 1, '_'); g.put(x, 5, z0 - 1, '_')
    # One bay's doors are shut; the other's are rolled up.
    for x in range(6, 11):
        for y in range(1, 6):
            g.put(x, y, 2, 'glass_pane' if y == 3 and x in (7, 9) else 'red_concrete' if x % 2 else 'red_terracotta')
        g.put(x + 6, 5, 2, 'red_concrete')
    # Upstairs windows, each three wide under one hood.
    for a in (7, 13):
        g.window([(a, z0), (a + 1, z0), (a + 2, z0)], up + 1, lintel=True)
    for z in (5, 9, 12):
        g.window([(x1, z)], up + 1, side='east', sill=True); g.window([(x1, z)], 3, h=2, side='east', sill=True)
    for z in (8, 11):
        g.window([(x0, z)], 2, side='west', sill=True); g.window([(x0, z)], up + 1, side='west', sill=True)
    for x in (3, 7, 11, 15):
        g.window([(x, z1)], up + 1, side='south', sill=True)
    g.flat_roof(x0, z0, x1, z1, roof_y)
    for i, half in enumerate((3, 1)):           # a stepped front between the tower and the corner
        for x in range(11 - half, 12 + half):
            g.wall(x, roof_y + 2 + i, z0); g.put(x, roof_y + 3 + i, z0, slab(S))
    # The tower: a shaft over the roof where wet hose hangs, louvred at its head.
    a, b, c, d, t = 1, 5, 1, 5, 18
    for y in range(1, t + 1):
        for x in range(a, b + 1):
            for z in range(c, d + 1):
                edge = (x in (a, b)) + (z in (c, d))
                g.put(x, y, z, T if edge == 2 else '.' if not edge else 'bricks')
    for y in (1, up, roof_y, t - 4, t):
        g.ring(a, c, b, d, y, T)
    for y in (0, up, roof_y):
        g.floor(a + 1, c + 1, b - 1, d - 1, y, 'smooth_stone' if y == 0 else 'spruce_planks')
    g.window([(3, c)], up + 1, lintel=True); g.window([(a, 3)], up + 1, side='west'); g.window([(a, 3)], 3, side='west')
    for y in (up + 1, roof_y + 1):
        g.window([(3, c)], y + (y > up + 1), h=2, lintel=True)
    for f, (dx, dz) in OUT.items():
        for k in (2, 3, 4):
            x, z = (k, c if f == 'north' else d) if dz else (a if f == 'west' else b, k)
            g.put(x, t - 3, z, 'stone_brick_wall'); g.put(x, t - 2, z, '.')
            g.put(x, t - 1, z, '.' if k == 3 else st(S, (('west', 'east') if dz else ('north', 'south'))[k == 4], True))
    g.box(a + 1, t, c + 1, b - 1, t, d - 1, 'spruce_planks')
    g.ring(a - 1, c - 1, b + 1, d + 1, t, lambda f, x, z: st(S, BACK[f], True))
    top = g.hip(a - 1, c - 1, b + 1, d + 1, t + 1, 'spruce_planks')
    g.put(3, top, 3, 'deepslate_tiles'); g.put(3, top + 1, 3, 'dark_oak_fence'); g.lamp(3, t - 1, 3, 1)
    for x, z, n in ((2, 2, 4), (4, 2, 5), (4, 4, 3)):
        g.box(x, t - n, z, x, t - 1, z, 'chain')
        g.box(x, t - n - 2, z, x, t - n - 1, z, 'brown_wool')
    g.door(b, roof_y + 1, 3, 'east')
    # The way in beside the bays, and the watch room behind the tower.
    g.door(3, 1, c, 'south'); g.put(3, 3, c, T); g.put(3, 4, 0, st(S, 'south')); g.put(3, 4, c, T)
    g.door(b, 1, 3, 'east'); g.door(3, 1, d, 'south'); g.door(b, up + 1, 3, 'east'); g.door(3, up + 1, d, 'south')
    g.hatch(2, 1, up, 4, 'east'); g.hatch(2, up + 1, roof_y, 4, 'east')
    for z in range(6, 14):
        g.box(5, 1, z, 5, 5, z, l.plaster)
    g.door(5, 1, 9, 'east')
    g.put(4, 1, 2, 'barrel[facing=up]'); g.put(4, 2, 2, 'barrel[facing=west]')
    g.put(2, 1, 8, 'dark_oak_planks'); g.put(2, 1, 9, 'dark_oak_planks'); g.put(2, 2, 8, 'note_block'); g.put(2, 2, 9, 'candle[candles=2,lit=true]'); g.chair(3, 1, 9, 'east', 'dark_oak')
    g.put(2, 1, 13, 'cartography_table'); g.put(3, 1, 13, 'barrel[facing=north]'); g.put(3, 2, 13, 'barrel[facing=north]'); g.loot(4, 1, 13, 'north', 'town_shop')
    g.put(2, 1, 11, 'bookshelf'); g.put(2, 2, 11, 'bookshelf')
    engine(g, 13, 1, 3)
    # The empty bay: a bench along the wall, coats and helmets over it, a hose laid out to dry.
    for z in (4, 5, 6, 7):
        g.put(6, 1, z, st('spruce', 'west')); g.put(6, 3, z, f'{("red", "yellow")[z % 2]}_wall_banner[facing=east]')
    g.put(6, 1, 11, 'barrel[facing=up]'); g.put(6, 1, 12, 'barrel[facing=up]'); g.put(6, 2, 12, 'barrel[facing=east]')
    for z in range(4, 9):
        g.put(8, 1, z, 'brown_carpet')
    g.put(9, 1, 8, 'brown_carpet'); g.put(16, 1, 12, 'water_cauldron[level=3]'); g.put(16, 1, 13, 'crafting_table')
    # The pole, a way down in a hurry onto a bale of hay.
    g.box(11, 1, 6, 11, 9, 6, 'chain'); g.put(10, up, 6, '.'); g.put(10, 1, 6, 'hay_block')
    for x, z in ((10, 5), (11, 5), (12, 6), (11, 7), (10, 7)):
        g.put(x, up + 1, z, 'dark_oak_fence')
    g.put(9, up + 1, 6, 'dark_oak_fence_gate[facing=west]')
    # Stairs along the back wall; bunks, a long table and a stove upstairs.
    g.flight_x(8, 13, 0, up, fill='dark_oak_planks')
    for x in range(8, 13):
        g.put(x, up + 1, 12, 'dark_oak_fence')
    g.door(15, 1, z1, 'north')
    for x, c1 in ((7, 'red'), (9, 'red'), (13, 'red'), (15, 'red')):
        g.bed(x, up + 1, 3, 'north', c1); g.put(x + 1, up + 1, 2, 'barrel[facing=up]')
    g.put(12, up + 1, 3, 'bookshelf')
    for x in (14, 15):
        g.put(x, up + 1, 9, 'dark_oak_planks'); g.chair(x, up + 1, 8, 'north', 'dark_oak'); g.chair(x, up + 1, 10, 'south', 'dark_oak')
    g.put(14, up + 2, 9, 'candle[candles=3,lit=true]')
    g.put(16, up + 1, 12, 'furnace[facing=west]'); g.put(16, up + 1, 13, 'smooth_stone'); g.put(15, up + 1, 13, 'cauldron')
    g.put(2, up + 1, 9, 'dark_oak_planks'); g.put(3, up + 1, 9, 'dark_oak_planks'); g.chair(2, up + 1, 10, 'south', 'dark_oak'); g.pot(3, up + 2, 9, 'fern')
    g.box(2, up + 1, 13, 4, up + 2, 13, 'bookshelf')
    for x, z in ((8, 4), (14, 12), (8, 10), (12, 9)):
        g.lamp(x, 5, z)
    g.lamp(3, 5, 9); g.lamp(3, 5, 3); g.lamp(3, 9, 3); g.lamp(8, 9, 8); g.lamp(14, 9, 6); g.lamp(3, 9, 9); g.lamp(14, 9, 12); g.lamp(9, 5, 7)
    g.roof_kit(13, 8, roof_y + 1, 'fan'); g.roof_kit(7, 9, roof_y + 1, 'skylight')
    g.sign(8, up, 0, 'north', 'name', 'FIRE STATION|COMPANY NO. 2')
    for x in range(1, 18):
        g.put(x, 0, 15, 'gravel')
    g.person(9, 1, 10); g.person(8, up + 1, 9)
    return g


def library(g):
    """The public library: steps up to a porch of four columns, tall windows between piers, one great room to the roof with a
    gallery round it, and a glass lantern on top that lights it all. 17 x 17."""
    A, C, K, D, W = 'smooth_sandstone', 'cut_sandstone', 'bone_block[axis=y]', 'dark_prismarine', 'dark_oak'
    P = 'polished_andesite'
    g.box(0, 0, 0, 16, 0, 16, P); g.box(1, 1, 4, 15, 1, 15, P); g.box(3, 1, 2, 13, 1, 3, 'smooth_stone')
    for x in range(3, 14):
        g.put(x, 1, 1, st(P, 'south'))
    for x in (2, 14):                            # a low wall each side of the steps, a lamp on it
        g.box(x, 1, 1, x, 1, 3, P); g.put(x, 2, 1, 'lantern')
    for x in (0, 1, 15, 16):
        for z in (1, 2, 3):
            g.put(x, 0, z, 'grass_block'); g.put(x, 1, z, ('flowering_azalea' if z == 2 else 'azalea') + '_leaves[persistent=true]')
    for y in range(2, 11):
        for x in range(1, 16):
            for z in range(4, 16):
                edge = (x in (1, 15)) + (z in (4, 15))
                g.put(x, y, z, C if edge == 2 or y in (2, 10) and edge else A if edge else '.')
    for x, f in ((0, 'west'), (16, 'east')):     # piers, with the tall windows between them
        for z in (4, 9, 14):
            g.put(x, 1, z, P); g.put(x, 2, z, 'chiseled_sandstone'); g.box(x, 3, z, x, 8, z, C); g.put(x, 9, z, st('sandstone', BACK[f], True))
        for z0 in (6, 11):
            for z in (z0, z0 + 1):
                for y in (3, 4, 5, 7, 8):
                    g.put(abs(x - 1), y, z, 'glass_pane')
                g.put(abs(x - 1), 6, z, D); g.put(x, 2, z, slab('sandstone', True)); g.put(x, 9, z, slab('sandstone'))
    for x in (2, 14):
        for y in (3, 4, 5, 7, 8):
            g.put(x, y, 4, 'glass_pane')
        g.put(x, 6, 4, D)
    for x0 in (3, 12):
        for x in (x0, x0 + 1):
            for y in (3, 4, 7, 8):
                g.put(x, y, 15, 'glass_pane')
            g.put(x, 6, 15, D); g.put(x, 2, 16, slab('sandstone', True)); g.put(x, 9, 16, slab('sandstone'))
    for x in (2, 6, 10, 14):                     # the back has its piers too, and a blind window where the shelves stand
        g.put(x, 1, 16, P); g.put(x, 2, 16, 'chiseled_sandstone'); g.box(x, 3, 16, x, 8, 16, C); g.put(x, 9, 16, st('sandstone', 'north', True))
    for x in (7, 8, 9):
        g.box(x, 3, 15, x, 8, 15, D if x == 8 else 'chiseled_sandstone'); g.put(x, 2, 16, slab('sandstone', True)); g.put(x, 9, 16, slab('sandstone'))
    # The porch.
    for x in (3, 6, 10, 13):
        for z in (2, 4):
            g.put(x, 2, z, 'chiseled_sandstone'); g.box(x, 3, z, x, 5, z, K)
    g.box(3, 6, 2, 13, 6, 3, C); g.box(4, 6, 3, 12, 6, 3, 'dark_oak_planks')
    g.box(8, 2, 4, 8, 5, 4, C)
    g.door(7, 2, 4, 'south', W); g.door(9, 2, 4, 'south', W, 'right')
    for x in (7, 9):
        g.put(x, 4, 4, 'glass_pane'); g.put(x, 5, 4, C)
    g.lamp(5, 5, 3); g.lamp(11, 5, 3)
    g.roof_z(2, 14, 1, 3, 7, 2, 2, A)
    # A hip roof, cut off below its peak for the lantern; the porch's gable runs back into it.
    for i in range(4):
        g.ring(i, 4 + i, 16 - i, 16 - i, 10 + i, lambda f, x, z: st(D, BACK[f]))
        for x in range(i + 1, 16 - i):
            for z in range(5 + i, 16 - i):
                if i or 1 < x < 15 and z < 15:
                    g.put(x, 10 + i, z, W + '_planks' if i and x in (i + 1, 15 - i) and z in (5 + i, 15 - i) else '.')
    for i in range(3, 7):
        a, b, y = 2 + i, 14 - i, 7 + i
        for z in range(4, 4 + y - 10):
            g.put(a, y, z, st(D, 'east') if a < b else slab(D))
            if a < b:
                g.put(b, y, z, st(D, 'west'))
            g.box(a + 1, y, z, b - 1, y, z, A) if a < b else None
    for z in range(8, 13):
        g.put(4, 14, z, st(D, 'east')); g.put(12, 14, z, st(D, 'west'))
    g.ring(5, 8, 11, 12, 14, C); g.box(6, 14, 9, 10, 16, 11, '.')
    for y in (15, 16):
        g.ring(5, 8, 11, 12, y, lambda f, x, z: C if x in (5, 11) and z in (8, 12) or x == 8 else 'glass_pane')
    g.ring(4, 7, 12, 13, 17, lambda f, x, z: st(D, BACK[f])); g.box(5, 17, 8, 11, 17, 12, C)
    g.ring(5, 8, 11, 12, 18, lambda f, x, z: st(D, BACK[f])); g.box(6, 18, 9, 10, 18, 11, D)
    g.ring(6, 9, 10, 11, 19, lambda f, x, z: st(D, BACK[f])); g.box(7, 19, 10, 9, 19, 10, D); g.put(8, 20, 10, 'end_rod[facing=up]')
    # Inside: the gallery on three sides, one flight up to it, books on every wall that has no window.
    for x in range(2, 15):
        for z in range(5, 15):
            wood = x < 5 or x > 11 or z > 11
            g.put(x, 1, z, W + '_planks' if wood else P if (x + z) % 2 else A)
            if wood:
                g.put(x, 6, z, W + '_planks')
    for z in range(5, 12):
        g.put(4, 7, z, W + '_fence'); g.put(12, 7, z, W + '_fence')
    for x in range(4, 13):
        g.put(x, 7, 12, W + '_fence')
    for x in (4, 12):
        for z in (5, 8, 12):
            g.box(x, 2, z, x, 5, z, log(W))
    for x in (7, 9):
        g.box(x, 2, 12, x, 5, 12, log(W))
    g.flight(5, 7, 1, 5, wood=W, fill='bookshelf'); g.put(5, 7, 12, '.')
    for y in (2, 3, 4, 7, 8):
        for x in (2, 14):
            for z in (5, 8, 9, 10, 13, 14):
                g.put(x, y, z, 'bookshelf')
        for x in range(3, 14):
            if x not in (3, 4, 12, 13):
                g.put(x, y, 14, 'bookshelf')
    for x in (2, 14):
        for z in (6, 7, 11, 12):
            seat = st(W, 'west' if x == 2 else 'east')
            g.put(x, 2, z, seat if z in (6, 12) else 'barrel[facing=up]'); g.put(x, 7, z, seat if z in (7, 11) else 'barrel[facing=up]')
    for x in (3, 4, 12, 13):
        g.put(x, 2, 14, 'barrel[facing=north]')
    # The desk by the door, a long table under the lantern, a map laid out at the back.
    for x, z in ((9, 7), (10, 7), (11, 7), (11, 6)):
        g.put(x, 2, z, W + '_planks')
    g.put(9, 3, 7, 'candle[candles=2,lit=true]'); g.put(11, 3, 6, 'potted_fern')
    for x in (7, 8, 9):
        g.put(x, 2, 10, W + '_planks'); g.chair(x, 2, 9, 'north', W); g.chair(x, 2, 11, 'south', W)
    g.put(7, 3, 10, 'candle[candles=3,lit=true]'); g.put(9, 3, 10, 'candle[candles=3,lit=true]')
    g.box(6, 2, 5, 9, 2, 6, 'green_carpet')
    g.put(8, 2, 13, 'cartography_table'); g.put(10, 2, 13, 'lectern[facing=north]'); g.loot(12, 7, 14, 'north', 'town_shop'); g.put(13, 7, 14, 'barrel[facing=north]')
    for x, z in ((3, 7), (3, 11), (13, 7), (13, 11), (8, 13), (5, 13), (11, 13)):
        g.lamp(x, 5, z)
    for x, z in ((3, 7), (3, 11), (13, 7), (13, 11)):
        g.lamp(x, 12, z, 3)
    g.lamp(5, 12, 13, 3); g.lamp(11, 12, 13, 3); g.lamp(7, 16, 10, 5); g.lamp(9, 16, 10, 5)
    g.sign(8, 6, 1, 'north', 'name', 'PUBLIC|LIBRARY')
    g.person(10, 2, 6); g.person(9, 2, 5)
    return g


def school(g):
    """The schoolhouse: two classrooms under one long roof, a gabled porch between them, a turret on the ridge, and a
    playground behind. 21 x 21."""
    W, R, Q, F = 'mangrove_planks', 'cobbled_deepslate', 'white_concrete', 'polished_andesite'
    high = lambda z: 6 + min(z - 2, 13 - z)      # the long roof's height over a row
    g.box(0, 0, 0, 20, 0, 20, 'grass_block'); g.box(1, 0, 3, 19, 0, 12, F); g.box(8, 0, 1, 12, 0, 2, F); g.box(9, 0, 0, 11, 0, 0, F)
    for y in range(1, 6):
        for x in range(1, 20):
            for z in range(3, 13):
                edge = (x in (1, 19)) + (z in (3, 12))
                g.put(x, y, z, 'stone_bricks' if y == 1 and edge else Q if edge == 2 or y == 5 and edge else W if edge else '.')
    g.roof_x(0, 20, 2, 13, 6, 1, 19, W, R)
    for x in (2, 5, 14, 17):
        for d in (0, 1):
            for y in (2, 3, 4):
                g.put(x + d, y, 3, 'glass_pane'); g.put(x + d, y, 12, 'glass_pane')
            g.put(x + d, 1, 2, ('azalea' if d else 'flowering_azalea') + '_leaves[persistent=true]')
    for x in (1, 19):
        for z in (5, 6, 9, 10):
            for y in (2, 3, 4):
                g.put(x, y, z, 'glass_pane')
        for z in (7, 8):
            g.put(x, 8, z, 'glass_pane'); g.put(x, 9, z, 'glass_pane'); g.put(x, 7, z, Q); g.put(x, 10, z, Q)
    # The porch: a gable of its own, running back until the long roof covers it.
    for y in range(1, 6):
        for x in range(8, 13):
            for z in (1, 2):
                g.put(x, y, z, 'stone_bricks' if y == 1 and x in (8, 12) else Q if x in (8, 12) and z == 1 or y == 5 else W if x in (8, 12) or z == 1 else '.')
    g.box(9, 1, 3, 11, 4, 3, '.'); g.put(9, 4, 3, st('birch', 'west', True)); g.put(11, 4, 3, st('birch', 'east', True))
    for i in range(5):
        a, b, y = 6 + i, 14 - i, 6 + i
        for z in range(0, 2 + i):
            g.put(a, y, z, st(R, 'east') if a < b else slab(R))
            if a < b:
                g.put(b, y, z, st(R, 'west'))
            for x in range(a + 1, b):
                g.put(x, y, z, W if z else '.' if a + 2 < x < b - 2 or b - a > 4 and a + 1 < x < b - 1 else slab(R, True) if b - a == 2 else st(R, 'west' if x == a + 1 else 'east', True))
    g.put(10, 7, 1, 'glass_pane'); g.put(9, 7, 1, 'glass_pane'); g.put(11, 7, 1, 'glass_pane'); g.put(10, 8, 1, Q); g.put(10, 6, 1, Q); g.put(9, 6, 1, Q); g.put(11, 6, 1, Q)
    g.door(10, 1, 1, 'south'); g.put(10, 3, 1, Q)
    for x in (9, 11):
        g.put(x, 2, 1, 'glass_pane'); g.put(x, 3, 1, Q)
    g.lamp(10, 4, 2); g.put(8, 1, 0, 'azalea_leaves[persistent=true]'); g.put(12, 1, 0, 'azalea_leaves[persistent=true]')
    g.sign(10, 4, 0, 'north', 'name', 'TOWN SCHOOL')
    # The turret on the ridge.
    g.box(9, 11, 6, 11, 12, 9, W); g.box(9, 13, 6, 11, 13, 9, Q)
    for x in (9, 11):
        for z in (6, 9):
            g.box(x, 14, z, x, 15, z, Q)
    for x, z in ((10, 6), (10, 9), (9, 7), (9, 8), (11, 7), (11, 8)):
        g.put(x, 14, z, 'birch_fence'); g.put(x, 15, z, '.')
    g.box(10, 14, 7, 10, 15, 8, '.'); g.box(9, 16, 6, 11, 16, 9, Q); g.lamp(10, 15, 7); g.lamp(10, 15, 8)
    top = g.hip2(8, 5, 12, 10, 16, R); g.put(10, top, 7, slab(R)); g.put(10, top, 8, slab(R))
    # Inside: a hall with pegs and benches, the big ones' room west, the little ones' east.
    g.floor(2, 4, 18, 11, 0)
    for x in (8, 12):
        for z in range(4, 12):
            g.box(x, 1, z, x, high(z) - 1, z, 'white_terracotta')
        g.box(x, 1, 3, x, 5, 3, W)
        g.door(x, 1, 10, 'east' if x == 12 else 'west')
    for x in (5, 10, 15):
        g.box(x, 6, 3, x, 6, 12, log('dark_oak', 'z')); g.lamp(x, 5, 6); g.lamp(x, 5, 9)
    for x, t in ((8, 7), (12, 13)):              # blackboards in the inner walls
        for z in (5, 6, 7, 8):
            g.put(x, 2, z, 'black_concrete'); g.put(x, 3, z, 'black_concrete')
    for z in (5, 7, 9):
        for x in (3, 5):
            g.put(x, 1, z, slab('spruce', True)); g.chair(x - 1, 1, z, 'west')
    g.put(7, 1, 6, 'spruce_planks'); g.put(7, 2, 6, 'potted_red_tulip'); g.put(7, 1, 4, 'bookshelf'); g.put(7, 2, 4, 'bookshelf'); g.put(6, 1, 4, 'bookshelf')
    g.loot(2, 1, 11, 'east', 'town_shop'); g.put(4, 1, 11, 'cartography_table')
    for x, z, c in ((15, 6, 'yellow'), (16, 6, 'red'), (15, 7, 'light_blue'), (16, 7, 'lime'), (15, 8, 'red'), (16, 8, 'yellow')):
        g.put(x, 1, z, c + '_carpet')
    for x, z in ((14, 4), (17, 9)):
        g.put(x, 1, z, slab('birch', True))
    g.chair(17, 1, 10, 'south', 'birch'); g.chair(18, 1, 9, 'east', 'birch'); g.chair(15, 1, 4, 'east', 'birch')
    g.put(18, 1, 4, 'red_wool'); g.put(17, 1, 4, 'light_blue_wool'); g.put(18, 2, 4, 'yellow_wool'); g.put(18, 1, 6, 'bookshelf'); g.put(18, 1, 7, 'bookshelf'); g.put(18, 2, 7, 'potted_dandelion')
    g.put(13, 1, 4, 'spruce_planks'); g.put(13, 2, 4, 'candle[lit=true]'); g.put(14, 1, 11, 'barrel[facing=up]')
    for z in (5, 6, 7):
        g.chair(9, 1, z, 'west'); g.chair(11, 1, z, 'east')
    g.door(10, 1, 12, 'north')
    # The playground: swings, a slide, a sandpit, hopscotch, and a tree to sit under.
    for x in range(21):
        for z in range(13, 21):
            if x in (0, 20) and z > 13 or z == 20:
                g.put(x, 1, z, 'birch_fence')
    for x in (0, 20):
        g.put(x, 1, 13, 'birch_fence_gate[facing=north]')
    for i, z in enumerate(range(13, 20)):
        for x in ((10,), (9, 11), (10,), (9, 11), (10,), (9, 11), (10,))[i]:
            g.put(x, 0, z, ('yellow', 'light_blue', 'red', 'lime')[(i + x // 11) % 4] + '_concrete')
    for x in (2, 6):
        g.box(x, 1, 16, x, 3, 16, log('spruce'))
    for x in range(2, 7):
        g.put(x, 4, 16, log('spruce', 'x'))
    for x in (3, 5):
        g.box(x, 2, 16, x, 3, 16, 'chain'); g.put(x, 1, 16, slab('mangrove', True))
    g.box(3, 0, 15, 5, 0, 17, 'coarse_dirt')
    g.put(13, 1, 18, log('spruce')); g.put(13, 2, 18, 'yellow_concrete'); g.put(12, 1, 18, 'ladder[facing=west]'); g.put(12, 2, 18, 'ladder[facing=west]')
    for z in (17, 19):
        g.box(13, 1, z, 13, 4, z, 'spruce_fence')
    g.put(13, 5, 18, slab('mangrove')); g.put(13, 5, 17, slab('mangrove')); g.put(13, 5, 19, slab('mangrove'))
    g.put(14, 2, 18, st('warped', 'west')); g.put(14, 1, 18, 'warped_planks'); g.put(15, 1, 18, st('warped', 'west'))
    for x in range(15, 20):
        for z in range(14, 17):
            g.put(x, 0, z, 'sand' if 15 < x < 19 and z == 15 or x in (16, 17, 18) and z in (14, 15) else 'stripped_spruce_wood')
    g.put(17, 1, 14, 'sandstone_wall'); g.put(18, 1, 14, slab('sandstone'))
    g.tree(3, 18, 4); g.chair(5, 1, 19, 'south', 'birch'); g.chair(6, 1, 19, 'south', 'birch'); g.chair(7, 1, 19, 'south', 'birch')
    g.person(7, 1, 8); g.person(13, 1, 7)
    return g


def clinic(g):
    """The clinic: a glass front set back under the floor above, a white stair tower with a green cross on it, the doctor's
    flat upstairs and a garden on its roof. 15 x 14."""
    Q, Y, T = 'white_concrete', 'light_gray_concrete', 'cyan_terracotta'
    g.box(0, 0, 0, 14, 0, 13, 'smooth_stone')
    for y in range(1, 5):                        # the ground floor
        for x in range(0, 11):
            for z in range(3, 13):
                g.put(x, y, z, Q if x == 0 or z in (3, 12) else '.')
    for x in range(1, 10):
        for y in (1, 2, 3, 4):
            g.put(x, y, 3, 'glass_pane' if y < 4 and x not in (4, 7) else T if y == 4 else Y)
    g.box(5, 1, 3, 6, 3, 3, 'glass_pane'); g.door(5, 1, 3, 'south', 'birch', 'right'); g.door(6, 1, 3, 'south', 'birch')
    for y in range(6, 9):                        # the floor above, two blocks further out
        for x in range(0, 11):
            for z in range(1, 13):
                g.put(x, y, z, Q if x == 0 or z in (1, 12) else '.')
    g.box(0, 5, 1, 10, 5, 12, Y); g.box(1, 5, 2, 9, 5, 11, 'birch_planks')
    for y in (7, 8):
        for x in range(1, 9):
            g.put(x, y, 1, 'glass_pane' if x not in (3, 6) else T)
        for z in (3, 4, 7, 8):
            g.put(0, y, z, 'glass_pane')
        for x in (2, 3, 6, 7):
            g.put(x, y, 12, 'glass_pane')
    for z in (5, 6, 9, 10):
        for y in (2, 3):
            g.put(0, y, z, 'glass_pane')
    for x in (2, 3, 6, 7):
        g.put(x, 3, 12, 'glass_pane'); g.put(x, 2, 12, 'glass_pane')
    g.box(0, 9, 1, 10, 9, 12, Y); g.ring(0, 1, 10, 12, 10, 'glass_pane'); g.box(1, 9, 2, 9, 9, 11, 'smooth_stone')
    for x in (0, 9):
        g.box(x, 1, 1, x, 4, 1, 'polished_diorite')
    for x in (3, 7):
        g.put(x, 4, 2, 'lantern[hanging=true]')
    # The stair tower.
    for y in range(1, 14):
        for x in range(10, 15):
            for z in range(3, 12):
                g.put(x, y, z, Q if x in (10, 14) or z in (3, 11) else '.')
    g.box(10, 13, 3, 14, 13, 11, Y); g.box(11, 13, 4, 13, 13, 10, Q)
    for x in range(10, 15):
        for z in (3, 11):
            g.put(x, 14, z, slab('smooth_stone'))
    for z in range(3, 12):
        g.put(10, 14, z, slab('smooth_stone')); g.put(14, 14, z, slab('smooth_stone'))
    for x, y in ((12, 11), (12, 10), (12, 9), (11, 10), (13, 10)):
        g.put(x, y, 3, 'lime_concrete')
    for y in range(1, 7):
        g.put(12, y, 3, 'glass_pane' if y > 1 else Q)
    for x in (11, 13):
        for y in range(1, 7):
            g.put(x, y, 3, T)
    g.box(12, 2, 11, 12, 11, 11, T)              # a strip of windows up the back
    for y in (3, 7, 8, 11):
        g.put(12, y, 11, 'glass_pane')
    g.box(14, 2, 6, 14, 3, 7, 'glass_pane'); g.box(14, 7, 6, 14, 8, 7, 'glass_pane'); g.box(14, 11, 6, 14, 11, 7, 'glass_pane')
    g.box(11, 0, 4, 13, 0, 10, 'smooth_stone'); g.box(11, 5, 4, 13, 5, 10, 'birch_planks'); g.box(11, 9, 4, 13, 9, 10, 'birch_planks')
    g.flight(11, 5, 0, 5, wood='birch', fill=Q); g.flight(13, 9, 5, 4, south=False, wood='birch', fill=Q)
    for z in (4, 5, 6, 7, 8):
        g.put(12, 6, z, 'birch_fence')
    for z in range(6, 11):
        g.put(12, 10, z, 'birch_fence')
    g.door(10, 1, 4, 'west', 'birch'); g.door(10, 6, 10, 'west', 'birch'); g.door(10, 10, 4, 'west', 'birch')
    g.lamp(12, 4, 9); g.lamp(12, 8, 10); g.lamp(12, 12, 5); g.lamp(12, 12, 9)
    # Waiting room, and the ward behind it.
    g.check(1, 4, 9, 11, 0, 'smooth_stone', 'light_gray_concrete')
    for x in range(1, 10):
        g.box(x, 1, 8, x, 4, 8, Q)
    g.door(6, 1, 8, 'south', 'birch')
    for x in (7, 8, 9):
        g.put(x, 1, 6, 'birch_planks' if x != 8 else 'smooth_stone')
    g.put(7, 2, 6, 'potted_fern'); g.put(9, 2, 6, 'candle[candles=2,lit=true]')
    for z in (4, 5, 6):
        g.chair(1, 1, z, 'west', 'birch')
    g.put(1, 1, 7, 'moss_block'); g.put(1, 2, 7, 'azalea'); g.chair(3, 1, 7, 'south', 'birch'); g.chair(4, 1, 7, 'south', 'birch')
    for x, c in ((1, 'light_blue'), (3, 'light_blue')):
        g.bed(x, 1, 10, 'south', c); g.put(x + 1, 1, 11, 'barrel[facing=up]')
    g.put(2, 2, 11, 'potted_white_tulip'); g.put(5, 1, 11, 'white_wool'); g.put(5, 2, 11, 'white_wool')
    g.put(7, 1, 11, 'smooth_stone'); g.put(8, 1, 11, 'water_cauldron[level=3]'); g.put(9, 1, 11, 'smooth_stone'); g.put(7, 2, 11, 'brewing_stand'); g.put(9, 1, 10, 'barrel[facing=west]'); g.loot(9, 1, 9, 'west', 'town_shop')
    g.put(9, 3, 9, trap('birch', 'west', True, False)); g.put(9, 3, 10, trap('birch', 'west', True, False))
    for x, z in ((3, 5), (7, 5), (3, 10), (7, 10)):
        g.lamp(x, 4, z)
    # The doctor's flat, and the garden over it.
    g.kitchen(1, 4, 6, 11); g.table(2, 6, 7, 'birch'); g.chair(1, 6, 7, 'west', 'birch'); g.chair(3, 6, 7, 'east', 'birch')
    for z in range(2, 7):
        g.box(5, 6, z, 5, 8, z, Q)
    for x in range(6, 10):
        g.box(x, 6, 6, x, 8, 6, Q)
    g.door(7, 6, 6, 'north', 'birch')
    g.bed(8, 6, 3, 'north', 'white'); g.bed(9, 6, 3, 'north', 'white'); g.put(7, 6, 2, 'barrel[facing=up]'); g.put(7, 7, 2, 'candle[lit=true]'); g.box(9, 6, 5, 9, 7, 5, 'bookshelf'); g.loot(6, 6, 2, 'south')
    g.box(1, 6, 3, 3, 6, 5, 'light_blue_carpet'); g.chair(1, 6, 2, 'north', 'birch'); g.chair(2, 6, 2, 'north', 'birch'); g.chair(3, 6, 2, 'north', 'birch'); g.put(4, 6, 2, 'bookshelf'); g.put(4, 7, 2, 'potted_oxeye_daisy')
    g.lamp(2, 8, 5); g.lamp(7, 8, 9); g.lamp(8, 8, 4); g.lamp(3, 8, 9)
    for x, z in ((1, 11), (2, 11), (3, 11), (1, 10), (5, 11), (6, 11), (7, 11)):
        g.put(x, 9, z, 'moss_block'); g.put(x, 10, z, ('azalea', 'flowering_azalea', 'fern')[(x + z) % 3])
    g.box(1, 10, 2, 1, 10, 3, 'moss_block'); g.put(1, 11, 2, 'flowering_azalea'); g.put(1, 11, 3, 'azalea')
    g.table(5, 10, 6, 'birch'); g.chair(4, 10, 6, 'west', 'birch'); g.chair(6, 10, 6, 'east', 'birch')
    g.sign(5, 5, 0, 'north', 'name', 'TOWN CLINIC|ALL WELCOME', 'black')
    for x in range(11, 15):
        g.put(x, 0, 1, 'grass_block'); g.put(x, 1, 1, 'azalea_leaves[persistent=true]'); g.put(x, 0, 2, 'grass_block')
        g.put(x, 1, 2, 'flowering_azalea_leaves[persistent=true]' if x % 2 else 'azalea_leaves[persistent=true]')
    for x in range(11, 15):
        g.put(x, 0, 12, 'grass_block'); g.put(x, 0, 13, 'grass_block')
    g.person(8, 1, 7); g.person(4, 1, 5)
    return g


def octagon(cx, cz, r):
    """The cells of an octagon r blocks from its middle to a side."""
    return {(x, z) for x in range(cx - r, cx + r + 1) for z in range(cz - r, cz + r + 1) if abs(x - cx) + abs(z - cz) <= round(r * 1.45)}


def edge_of(cells):
    return {(x, z) for x, z in cells if any((x + dx, z + dz) not in cells for dx, dz in OUT.values())}


def outward(x, z, cx, cz):
    """Which way a cell of a round thing faces."""
    dx, dz = x - cx, z - cz
    return ('east' if dx > 0 else 'west') if abs(dx) > abs(dz) else ('south' if dz > 0 else 'north')


def cone(g, cx, cz, r, y, roof, inner='.', steep=1):
    """A pointed eight-sided roof: a ring of stairs a course, each a block further in, every `steep` rows."""
    for i in range(r):
        cells = octagon(cx, cz, r - i)
        for k in range(steep):
            for x, z in cells:
                g.put(x, y + i * steep + k, z, inner)
            for x, z in edge_of(cells):
                g.put(x, y + i * steep + k, z, st(roof, BACK[outward(x, z, cx, cz)]) if k == steep - 1 else ROOF_BLOCK.get(roof, roof))
    g.put(cx, y + r * steep, cz, ROOF_BLOCK.get(roof, roof))
    return y + r * steep


def park(g):
    """The park: an eight-sided bandstand, a pond with a bridge over it, an old tree, and paths that go somewhere. 17 x 17."""
    G, E, V = 'grass_block', 'stone_bricks', 'packed_mud'
    g.box(0, 0, 0, 16, 0, 16, G)
    cx, cz = 5, 10
    for x in range(17):
        for z in range(17):
            if x in (0, 16) or z in (0, 16):
                g.put(x, 1, z, 'spruce_fence' if x in (0, 16) or z == 16 else '_')
    for x in range(17):                         # a low wall on the street, open in the middle
        if not 7 <= x <= 9:
            g.put(x, 1, 0, 'stone_brick_wall' if x not in (0, 6, 10, 16) else 'chiseled_stone_bricks')
    for x in (6, 10):
        g.put(x, 2, 0, 'lantern')
    path = {(x, z) for x in (7, 8, 9) for z in range(0, 5)} | {(x, z) for x in range(4, 10) for z in (4, 5)}
    path |= octagon(cx, cz, 5) - octagon(cx, cz, 4) | {(x, z) for x in range(9, 16) for z in (4, 5)} | {(x, z) for x in (10, 11) for z in range(9, 11)}
    path = {(x, z) for x, z in path if 0 < x < 16 and z < 16}
    for x, z in path:
        g.put(x, 0, z, 'gravel' if noise(x, 0, z, 5) < .25 else V)
    # The bandstand.
    deck = octagon(cx, cz, 3)
    for x, z in deck:
        g.put(x, 0, z, 'stone_bricks'); g.put(x, 1, z, 'spruce_planks' if (x + z) % 2 else 'birch_planks')
    rim = edge_of(deck)
    for x, z in rim:
        corner = abs(x - cx) == 3 and abs(z - cz) == 1 or abs(z - cz) == 3 and abs(x - cx) == 1
        g.put(x, 2, z, 'birch_fence')
        if corner:
            g.box(x, 2, z, x, 4, z, 'birch_fence')
        g.put(x, 5, z, 'warped_planks')
    for x in (4, 5, 6):                         # the way up, towards the gate
        g.put(x, 1, cz - 4, st('stone_brick', 'south')); g.put(x, 0, cz - 4, 'stone_bricks')
    g.put(5, 2, cz - 3, '.')
    for x, z in deck - rim:
        g.put(x, 5, z, 'birch_planks')
    for x, z in octagon(cx, cz, 4) - deck:
        g.put(x, 5, z, st('warped', BACK[outward(x, z, cx, cz)]))
    top = cone(g, cx, cz, 3, 6, 'warped', 'warped_planks')
    g.put(cx, top + 1, cz, 'end_rod[facing=up]'); g.lamp(cx, 4, cz)
    g.put(cx, 2, cz + 2, 'note_block'); g.chair(cx - 1, 2, cz + 1, 'south', 'birch'); g.chair(cx + 1, 2, cz + 1, 'south', 'birch')
    # The pond, stone at its edge, a bridge across its neck.
    pond = {(x, z) for x in range(11, 16) for z in range(6, 15)
            if ((x - 13.4) / 2.6) ** 2 + ((z - 7.6) / 2.2) ** 2 <= 1 or ((x - 13) / 2.4) ** 2 + ((z - 12) / 2.8) ** 2 <= 1 or 12 <= x <= 14 and 8 <= z <= 11}
    for x, z in pond:
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                n = (x + dx, z + dz)
                if n not in pond and 0 < n[0] < 16 and 0 < n[1] < 16 and n not in path:
                    g.put(n[0], 0, n[1], 'mossy_cobblestone' if noise(n[0], 1, n[1], 4) < .4 else 'cobblestone' if noise(n[0], 2, n[1], 4) < .5 else G)
    for x, z in pond:
        g.put(x, 0, z, 'water')
    for x, z in ((13, 6), (12, 13), (14, 12)):
        g.put(x, 1, z, 'lily_pad')
    for z in (9, 10):
        g.put(11, 0, z, V); g.put(11, 1, z, st('spruce', 'east'))
        for x in (12, 13, 14):
            g.put(x, 1, z, 'spruce_planks')
        g.put(15, 1, z, st('spruce', 'west')); g.put(15, 0, z, V)
    for x in (12, 13, 14):
        for z in (8, 11):
            g.put(x, 1, z, slab('spruce', True)); g.put(x, 2, z, 'spruce_fence')
    # A tree with a seat to look at the water from, lamps on the paths, beds of flowers.
    g.tree(13, 2, 5)
    for x, z, f in ((2, 3, 'north'), (3, 3, 'north'), (14, 6, 'north'), (10, 13, 'west'), (10, 12, 'west')):
        if (x, z) not in pond:
            g.chair(x, 1, z, f)
    for x, z in ((10, 6), (6, 3), (10, 14), (15, 3)):
        g.put(x, 1, z, 'stone_brick_wall'); g.put(x, 2, z, 'spruce_fence'); g.put(x, 3, z, 'spruce_fence'); g.put(x, 4, z, 'lantern')
    flowers = ('red_tulip', 'oxeye_daisy', 'cornflower', 'allium', 'dandelion', 'orange_tulip')
    for x in range(1, 16):
        for z in (1, 2, 15):
            if (x, z) not in path and g.get(x, 1, z) in AIR and (x, z) not in pond and g.get(x, 0, z) == G:
                n = noise(x, 3, z, 9)
                if n < .55 and z != 2 or n < .2:
                    g.put(x, 1, z, flowers[int(n * 977) % 6])
    for x, z in ((1, 6), (1, 14), (2, 15), (9, 15), (15, 15), (1, 5)):
        g.put(x, 1, z, ('azalea' if (x + z) % 2 else 'flowering_azalea') + '_leaves[persistent=true]')
    return g


def windmill(g):
    """A mill at the end of a street: a brick foot, a gallery round it, a boarded tower that narrows as it climbs, and four
    sails facing down the street. The miller lives inside. 17 x 17."""
    cx, cz, hub = 8, 9, 19
    stone = lambda x, y, z: 'mossy_stone_bricks' if noise(x, y, z, 3) < .12 else 'cobblestone' if noise(x, y, z, 7) < .16 else 'stone_bricks'
    board, dark, roof = 'white_terracotta', 'spruce_planks', 'dark_oak'
    g.box(0, 0, 0, 16, 0, 16, 'grass_block')
    for x, z in ((7, z) for z in range(0, 5)):
        for d in range(3):
            g.put(x + d, 0, z, 'gravel' if noise(x + d, 0, z, 5) < .3 else 'packed_mud')
    for y in range(0, 17):
        r = 5 if y <= 6 else 4 if y <= 12 else 3
        cells = octagon(cx, cz, r)
        rim = edge_of(cells)
        for x, z in cells:
            wall = stone(x, y, z) if y <= 5 else dark if y in (6, 12, 16) else 'stripped_spruce_log[axis=y]' if (abs(x - cx), abs(z - cz)) in ((r, round(r * 1.45) - r), (round(r * 1.45) - r, r)) else board
            g.put(x, y, z, (wall if (x, z) in rim else dark) if y in (0, 6, 12) else wall if (x, z) in rim else '.')
    # The gallery, on brackets.
    out, body = octagon(cx, cz, 7), octagon(cx, cz, 5)
    for x, z in out - body:
        g.put(x, 6, z, slab('spruce', True))
        near = any((x + dx, z + dz) in body for dx, dz in OUT.values())
        if near and (x + z) % 2 == 0:
            g.put(x, 5, z, st('spruce', BACK[outward(x, z, cx, cz)], True))
    for x, z in edge_of(out):
        g.put(x, 7, z, 'spruce_fence')
    # Doors: the street, and both ends of the gallery.
    g.door(8, 1, cz - 5, 'south'); g.put(8, 3, cz - 5, 'chiseled_stone_bricks')
    g.door(cx - 4, 7, cz, 'east'); g.door(cx, 7, cz - 4, 'south')
    for x, y, z in ((cx - 5, 2, cz), (cx - 5, 3, cz), (cx + 5, 2, cz), (cx + 5, 3, cz), (cx + 4, 9, cz + 1), (cx + 4, 8, cz + 1), (cx, 8, cz + 4), (cx, 9, cz + 4), (cx - 3, 14, cz), (cx + 3, 14, cz)):
        g.put(x, y, z, 'glass_pane')
    # The cap, its ridge along the shaft.
    for x in range(4, 13):
        for z in range(cz - 4, cz + 5):
            g.put(x, 16, z, dark if 4 < x < 12 and cz - 4 < z < cz + 4 else st(roof, BACK[outward(x, z, cx, cz)], True))
    g.roof_z(4, 12, cz - 5, cz + 4, 17, cz - 3, cz + 3, dark, roof, inside=False)
    for y in range(17, 22):
        for x in range(4, 13):
            for z in range(cz - 2, cz + 3):
                if g.get(x, y, z) in AIR and abs(x - cx) < 21 - y:
                    g.put(x, y, z, dark)
    # The sails: a cross of spars, cloth and lattice on the side each one turns towards.
    g.put(cx, hub, cz - 4, log('dark_oak', 'z')); g.put(cx, hub, cz - 5, log('dark_oak', 'z')); g.put(cx, hub, cz - 6, log('dark_oak', 'z', False)); z = cz - 6
    for f, (dx, dy, sx, sy) in {'up': (0, 1, 1, 0), 'right': (1, 0, 0, -1), 'down': (0, -1, -1, 0), 'left': (-1, 0, 0, 1)}.items():
        for k in range(1, 9):
            x, y = cx + dx * k, hub + dy * k
            g.put(x, y, z, log('spruce', 'y' if dy else 'x'))
            if k > 1:
                for w in (1, 2):
                    g.put(x + sx * w, y + sy * w, z, 'white_wool' if w == 1 and k < 8 else 'spruce_fence')
    # Inside: grain below, the miller's room, the stones at the top.
    for y in range(1, 6):
        g.put(8, y, cz + 4, log('spruce'))
    g.hatch(8, 1, 6, cz + 3, 'north')
    for y in range(7, 12):
        g.put(cx + 3, y, cz, log('spruce'))
    g.hatch(cx + 2, 7, 12, cz, 'west')
    for x, z in ((4, 8), (4, 9), (4, 10), (5, 7), (5, 11), (6, 12), (12, 9), (12, 10), (11, 11), (10, 12)):
        g.put(x, 1, z, ('hay_block', 'barrel[facing=up]', 'white_wool')[(x * 3 + z) % 3])
    g.put(4, 2, 9, 'white_wool'); g.put(12, 2, 10, 'barrel[facing=up]'); g.put(12, 1, 8, 'composter[level=7]'); g.put(11, 1, 7, 'barrel[facing=up]'); g.loot(6, 1, 6, 'south', 'town_shop')
    g.lamp(7, 5, 8); g.lamp(10, 5, 10); g.lamp(7, 11, 8); g.lamp(9, 11, 11); g.lamp(8, 15, 8)
    g.bed(6, 7, 11, 'west'); g.put(5, 7, 10, 'barrel[facing=up]')
    g.kitchen(8, 9, 7, cz + 3); g.table(10, 7, 7); g.put(6, 7, 7, 'bookshelf')
    for dx, dz in ((-1, -1), (0, -1), (-1, 0), (0, 0)):
        g.put(8 + dx, 13, 10 + dz, slab('smooth_stone') if dz or dx else 'smooth_stone')
    g.put(8, 14, 10, 'grindstone[face=floor,facing=north]')
    g.put(9, 13, 7, 'white_wool'); g.put(6, 13, 9, 'barrel[facing=up]')
    # Its yard: a cart of sacks, hay, sunflowers by the wall.
    for x, z in ((1, 14), (2, 15), (15, 14), (14, 15), (1, 2), (15, 2), (2, 1), (14, 1)):
        g.put(x, 1, z, 'azalea_leaves[persistent=true]' if (x + z) % 2 else 'flowering_azalea_leaves[persistent=true]')
    for x, z in ((14, 3), (15, 4), (15, 3)):
        g.put(x, 1, z, 'hay_block')
    for x, z in ((1, 4), (2, 3), (1, 13), (3, 15)):
        g.put(x, 1, z, 'sunflower[half=lower]'); g.put(x, 2, z, 'sunflower[half=upper]')
    g.person(7, 7, 9)
    return g


def depot(g):
    """The railway halt: a steam engine and its tender standing in the street's end, a platform under a canopy, a small brick
    station behind it and a water tower to fill the tender from. 21 x 21."""
    ST, PB, DP, R, K = 'dark_prismarine', 'polished_blackstone', 'polished_deepslate', 'red_concrete', 'black_concrete'
    g.box(0, 0, 0, 20, 0, 20, 'grass_block'); g.box(0, 0, 0, 17, 0, 6, 'gravel')
    for x in range(0, 18):                      # the line: sleepers, two rails let into the ballast, a buffer stop
        for z in range(1, 6):
            if x % 2 == 0:
                g.put(x, 0, z, 'spruce_planks')
        g.put(x, 0, 2, DP); g.put(x, 0, 4, DP)
    for z in (2, 4):
        g.put(17, 1, z, log('dark_oak')); g.put(17, 2, z, R)
    g.put(17, 2, 3, R); g.put(17, 1, 3, 'dark_oak_fence')
    g.box(18, 0, 0, 20, 0, 9, 'packed_mud')
    loco(g, 0, 1)
    # The platform, one step up, and the canopy over it.
    g.box(0, 0, 6, 17, 0, 9, 'stone_bricks'); g.box(0, 1, 6, 17, 1, 9, 'smooth_stone'); g.put(12, 2, 6, st('spruce', 'north'))
    for x in range(0, 18):
        g.put(x, 1, 6, 'yellow_terracotta' if x % 2 else 'smooth_sandstone')
    for z in (6, 7, 8, 9):
        g.put(18, 1, z, st('stone_brick', 'west'))
    for x in (1, 5, 9, 13, 16):
        g.box(x, 2, 8, x, 5, 8, 'dark_oak_fence'); g.put(x, 2, 8, 'polished_blackstone_wall')
        for d in (-1, 1):
            if 0 <= x + d <= 17:
                g.put(x + d, 5, 8, trap('dark_oak', 'east' if d > 0 else 'west', True, False))
    for x in range(0, 18):
        g.put(x, 6, 7, st('birch', 'south')); g.put(x, 6, 8, 'dark_oak_planks'); g.put(x, 6, 9, 'dark_oak_planks')
        g.put(x, 7, 8, slab('spruce')); g.put(x, 7, 9, slab('spruce'))
    for x in (3, 7, 11, 15):
        g.lamp(x, 5, 8)
    for x in (3, 4, 14, 15):
        g.chair(x, 2, 9, 'south', 'dark_oak')
    g.put(7, 2, 9, 'barrel[facing=up]'); g.put(6, 2, 9, 'barrel[facing=east]'); g.put(6, 3, 9, 'white_wool'); g.put(12, 2, 9, 'spruce_planks')
    # The station: brick under a hipped roof, a clock gable over the platform door.
    x0, x1, z0, z1, B, T = 1, 15, 10, 18, 'bricks', 'smooth_sandstone'
    g.box(x0, 0, z0, x1, 0, z1, 'stone_bricks'); g.box(x0, 1, z0, x1, 1, z1, 'stone_bricks')
    for y in range(2, 7):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                edge = (x in (x0, x1)) + (z in (z0, z1))
                g.put(x, y, z, T if edge == 2 or edge and y == 6 else 'stone_bricks' if edge and y == 2 else B if edge else '.')
    g.floor(x0 + 1, z0 + 1, x1 - 1, z1 - 1, 1, 'spruce_planks')
    for x in (3, 4, 12, 13):
        for y in (3, 4):
            g.put(x, y, z0, 'glass_pane'); g.put(x, y, z1, 'glass_pane')
        g.put(x, 5, z0, T)
    for x in (x0, x1):
        for z in (13, 14, 15):
            for y in (3, 4):
                g.put(x, y, z, 'glass_pane')
    g.door(8, 2, z0, 'south', 'dark_oak'); g.put(7, 2, z0, T); g.put(9, 2, z0, T); g.put(7, 3, z0, 'glass_pane'); g.put(9, 3, z0, 'glass_pane'); g.put(7, 4, z0, T); g.put(8, 4, z0, T); g.put(9, 4, z0, T)
    top = g.hip2(x0 - 1, z0, x1 + 1, z1 + 1, 7, 'spruce')
    for x in range(x0 + 5, x1 - 4):
        g.put(x, top, 14, slab('spruce'))
    for i in range(4):                           # the clock gable
        for x in range(5 + i, 12 - i):
            for z in (10, 11, 12):
                g.put(x, 7 + i, z, B if z == 10 else 'spruce_planks')
        for z in range(9, 13 + i):
            g.put(4 + i, 7 + i, z, st('spruce', 'east')); g.put(12 - i, 7 + i, z, st('spruce', 'west'))
    for z in range(9, 14):                       # as far as the ridge it runs into
        g.put(8, 11, z, slab('spruce'))
    for x, y in ((7, 8), (8, 9), (9, 8), (8, 7), (8, 8), (7, 9), (9, 9)):
        g.put(x, y, 10, T if (x, y) != (8, 8) else 'white_concrete')
    g.put(8, 8, 9, 'air @frame:clock:north')
    g.box(13, 7, 16, 13, 12, 16, B); g.pot_on(13, 13, 16)
    # Inside: the waiting room, the ticket window, the stationmaster's room.
    for z in range(11, 18):
        g.box(10, 2, z, 10, 5, z, B)
    g.box(10, 3, 12, 10, 3, 13, '.'); g.put(10, 4, 12, 'iron_bars'); g.put(10, 4, 13, 'iron_bars'); g.put(10, 3, 12, 'iron_bars'); g.put(10, 3, 13, 'iron_bars'); g.put(10, 2, 12, B); g.put(10, 2, 13, B)
    g.door(10, 2, 16, 'east', 'dark_oak')
    for x in (3, 4, 5, 6):
        g.chair(x, 2, 14, 'south', 'dark_oak')
    for z in (12, 13):
        g.chair(2, 2, z, 'west', 'dark_oak')
    g.put(2, 2, 16, 'furnace[facing=east,lit=true]'); g.put(2, 2, 17, 'barrel[facing=up]'); g.put(5, 2, 17, 'cartography_table'); g.put(6, 2, 17, 'bookshelf'); g.put(6, 3, 17, 'potted_fern'); g.put(9, 2, 17, 'barrel[facing=up]')
    g.put(11, 2, 12, 'dark_oak_planks'); g.put(11, 2, 13, 'dark_oak_planks'); g.put(11, 3, 13, 'candle[candles=2,lit=true]'); g.chair(12, 2, 13, 'east', 'dark_oak'); g.loot(11, 2, 11, 'south', 'town_shop'); g.put(12, 2, 11, 'bookshelf')
    g.bed(14, 2, 12, 'north', 'red'); g.put(13, 2, 11, 'barrel[facing=up]')
    g.put(13, 2, 17, 'smoker[facing=north,lit=true]'); g.put(14, 2, 17, 'cauldron'); g.put(12, 2, 17, 'barrel[facing=up]'); g.put(14, 2, 15, 'dark_oak_fence'); g.put(14, 3, 15, 'dark_oak_pressure_plate')
    g.lamp(5, 6, 13); g.lamp(8, 6, 15); g.lamp(12, 6, 14); g.lamp(5, 6, 16)
    g.sign(8, 5, 9, 'north', 'name', 'STATION|TRAINS WHEN WE|FIND THE TRACK')
    # The water tower, standing over the way in from the street.
    wx, wz = 18, 12
    for x in (wx - 1, wx + 1):
        for z in (wz - 1, wz + 1):
            g.box(x, 1, z, x, 6, z, log('spruce')); g.put(x, 0, z, 'stone_bricks')
    for x, z in ((wx, wz - 1), (wx, wz + 1), (wx - 1, wz), (wx + 1, wz)):
        g.put(x, 4, z, 'spruce_fence'); g.put(x, 6, z, log('spruce', 'x' if z != wz else 'z'))
    tank = octagon(wx, wz, 2)
    for y in range(7, 12):
        for x, z in tank:
            g.put(x, y, z, 'dark_oak_planks' if y in (8, 11) and (x, z) in edge_of(tank) else 'spruce_planks')
    for x, z in tank:
        if (abs(x - wx), abs(z - wz)) in ((2, 0), (0, 2)):
            for y in range(7, 12):
                g.put(x, y, z, log('spruce', 'y'))
    cone(g, wx, wz, 2, 12, 'polished_blackstone_brick', 'polished_blackstone_bricks')
    # Round the back: a hedge, a bench, trunks waiting for a cart.
    for x in range(1, 16, 2):
        g.put(x, 1, 20, ('azalea' if x % 4 == 1 else 'flowering_azalea') + '_leaves[persistent=true]')
    for x, z in ((18, 17), (19, 17), (19, 18)):
        g.put(x, 1, z, 'barrel[facing=up]' if z == 17 else 'white_wool')
    for x, z in ((20, 15), (20, 19), (17, 20)):
        g.put(x, 1, z, 'azalea_leaves[persistent=true]')
    g.person(8, 2, 12); g.person(12, 2, 14)
    return g


def loco(g, x, z):
    """An engine and tender five wide, broadside on, its nose to the west: the boiler is the main thing, the stack in front
    the highest, two domes behind it, the cab no higher than they are."""
    G, S, B, R, Y = 'dark_prismarine', 'polished_blackstone', 'black_concrete', 'red_concrete', 'yellow_terracotta'
    P = 'polished_blackstone_brick'
    c = z + 2
    def wheel(cx, big=True):
        """One on each side, standing at the rails' level: three across with its corners rounded off, or two."""
        for side in (z, z + 4):
            if not big:
                for dx, f in ((0, 'east'), (1, 'west')):
                    g.put(cx + dx, 1, side, st('blackstone', f, True)); g.put(cx + dx, 2, side, st('blackstone', f))
                continue
            for dx in (-1, 0, 1):
                for y in (1, 2, 3):
                    g.put(cx + dx, y, side, R if not dx and y == 2 else B if not dx or y == 2 else st('blackstone', 'east' if dx < 0 else 'west', y == 1))
    for xx in range(x + 1, x + 13):             # the frame between the wheels
        g.box(xx, 2, z + 1, xx, 3, z + 3, S)
    wheel(x + 5); wheel(x + 9); wheel(x + 2, False)
    # Buffer beam and cowcatcher.
    g.box(x + 1, 3, z, x + 1, 3, z + 4, R)
    for zz in range(z + 1, z + 4):
        g.put(x, 1, zz, st('blackstone', 'east')); g.put(x + 1, 1, zz, 'blackstone'); g.put(x + 1, 2, zz, 'blackstone')
    # The boiler: eight-sided, dark at the smokebox, a band at each end of the barrel.
    for xx in range(x + 2, x + 11):
        fam, full = (P, 'polished_blackstone_bricks') if xx < x + 5 else ('dark_prismarine', G)
        for y in (4, 5, 6):
            for zz in range(z + 1, z + 4):
                side = 'south' if zz == z + 1 else 'north'
                g.put(xx, y, zz, full if y == 5 or zz == c else st(fam, side, y == 4))
    g.put(x + 2, 5, c, S); g.put(x + 1, 5, c, 'polished_blackstone_button[face=wall,facing=west]'); g.put(x + 2, 7, c, 'lantern')
    for zz in range(z + 1, z + 4):
        for xx in (x + 5, x + 10):
            if zz != c:
                g.put(xx, 5, zz, Y)
        g.put(x + 5, 6, c, Y); g.put(x + 10, 6, c, Y)
    for xx in range(x + 3, x + 11):             # running boards over the wheels
        for zz in (z, z + 4):
            g.put(xx, 4, zz, trap('dark_oak', 'north' if zz == z else 'south', False, False))
    # Stack, sand dome, steam dome.
    g.put(x + 3, 7, c, 'polished_blackstone_wall'); g.put(x + 3, 8, c, 'polished_blackstone_wall'); g.put(x + 3, 9, c, 'campfire[lit=true]')
    for f, (dx, dz) in OUT.items():
        g.put(x + 3 + dx, 9, c + dz, trap('dark_oak', f))
    g.put(x + 6, 7, c, G); g.put(x + 6, 8, c, slab('dark_prismarine')); g.put(x + 8, 7, c, Y); g.put(x + 8, 8, c, slab('smooth_sandstone'))
    # The cab: floor, sides with a window in each, a roof out over them, the fire door, a way up from the platform.
    a, b = x + 11, x + 12
    for xx in (a, b):
        g.box(xx, 3, z, xx, 3, z + 4, 'dark_oak_planks'); g.box(xx, 2, z, xx, 2, z + 4, S)
        for zz in (z, z + 4):
            g.put(xx, 4, zz, G); g.put(xx, 5, zz, '.'); g.put(xx, 6, zz, G)
        for zz in range(z + 1, z + 4):
            g.box(xx, 4, zz, xx, 6, zz, '.')
    for zz in range(z, z + 5):
        for xx in range(a - 1, b + 2):
            g.put(xx, 7, zz, slab(P) if zz in (z, z + 4) else P + 's')
        if zz not in (z, z + 4):
            g.put(a - 1, 5, zz, G); g.put(a - 1, 6, zz, G)
    for zz in (z, z + 4):
        g.put(a - 1, 4, zz, G); g.put(a - 1, 5, zz, G); g.put(a - 1, 6, zz, G)
    g.put(a - 1, 4, c, 'furnace[facing=east,lit=true]')
    g.put(b, 4, z + 4, '.'); g.put(b, 6, z + 4, G); g.put(b, 3, z + 4, 'dark_oak_planks')
    g.put(a, 6, c, '.'); g.lamp(b, 6, c)
    # The tender: on four small wheels, coal heaped behind the cab.
    for xx in (x + 13,):
        g.box(xx, 3, z + 1, xx, 3, z + 3, 'dark_oak_planks'); g.box(xx, 2, z + 2, xx, 2, z + 2, S)
    for xx in range(x + 14, x + 17):
        g.box(xx, 2, z + 1, xx, 2, z + 3, S); g.box(xx, 3, z, xx, 3, z + 4, S)
        for zz in range(z, z + 5):
            for y in (4, 5):
                g.put(xx, y, zz, G if zz in (z, z + 4) or xx == x + 16 else 'black_concrete_powder')
            g.put(xx, 6, zz, slab('dark_prismarine') if zz in (z, z + 4) or xx == x + 16 else 'black_concrete_powder' if xx == x + 14 and zz == c else '.')
    for xx in (x + 14, x + 15, x + 16):
        for zz in (z, z + 4):
            g.put(xx, 5, zz, Y if xx == x + 15 else G)
    wheel(x + 13, False); wheel(x + 15, False)


# ============================================================================================================= houses
def turret_house(g):
    """A painted lady: an eight-sided turret on the corner under a pointed roof, a steep gable beside it, a porch round the
    front with posts and a rail, all of it a step above the garden. 13 x 16."""
    l, Q, R = g.look, 'white_concrete', g.look.roof
    x0, x1, z0, z1, up, eaves = 3, 11, 5, 14, 6, 10
    g.box(0, 0, 0, 12, 0, 15, 'grass_block')
    g.box(x0, 0, z0, x1, 1, z1, l.base)
    for y in range(2, eaves + 1):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                edge = (x in (x0, x1)) + (z in (z0, z1))
                g.put(x, y, z, Q if edge == 2 or edge and y == up else '.')
                if edge == 1 and y != up:
                    g.wall(x, y, z)
    g.roof_z(x0 - 1, x1 + 1, z0 - 1, z1 + 1, eaves, z0, z1, l.accent)
    # The turret, two storeys and a half, its windows all the way round.
    cx, cz = 3, 5
    round_ = octagon(cx, cz, 2)
    for y in range(0, 14):
        for x, z in round_:
            rim = (x, z) in edge_of(round_)
            what = l.base if y < 2 else Q if y in (up, eaves, 13) and rim else l.wall if rim else '.'
            if not rim and y in (1, up, 13):
                what = l.floor
            g.put(x, y, z, what)
    for y in (3, 4, 8, 9, 11, 12):
        for x, z, f in ((cx, cz - 2, 'north'), (cx - 2, cz, 'west')):
            g.put(x, y, z, 'glass_pane')
    g.put(cx, 11, cz + 2, '.'); g.put(cx, 12, cz + 2, l.wall); g.put(cx + 2, 11, cz, l.wall); g.put(cx + 2, 12, cz, l.wall)
    for x, z in octagon(cx, cz, 3) - round_:
        if x >= 0 and z >= 0:
            g.put(x, 13, z, st('birch', BACK[outward(x, z, cx, cz)], True))
    top = cone(g, cx, cz, 3, 14, R, ROOF_BLOCK.get(R, R), steep=1)
    g.put(cx, top + 1, cz, ROOF_BLOCK.get(R, R)); g.put(cx, top + 2, cz, 'end_rod[facing=up]')
    # Turret and house are one room on each floor.
    for y in list(range(2, 6)) + list(range(7, 10)):
        for x, z in ((4, 6), (4, 5), (3, 6), (5, 6), (4, 7)):
            g.put(x, y, z, '.')
        g.put(5, y, 5, Q)
        g.put(3, y, 7, Q)
    for x, z in ((4, 6), (4, 5), (3, 6), (3, 5), (2, 5), (3, 4), (4, 4), (2, 4), (2, 6)):
        if (x, z) in round_ - edge_of(round_):
            g.put(x, 1, z, l.floor); g.put(x, up, z, l.floor)
    # The porch: along the front, round to the side of the turret.
    for x in range(6, 13):
        for z in (2, 3, 4):
            g.put(x, 0, z, l.base); g.put(x, 1, z, 'birch_planks')
    for x in range(6, 13):
        g.put(x, 6, 2, st(R, 'south')); g.put(x, 6, 3, slab(R)); g.put(x, 6, 4, slab(R)); g.box(x, 5, 2, x, 5, 4, 'birch_planks')
    for z in (2, 3, 4):
        g.put(12, 5, z, 'birch_planks'); g.put(12, 6, z, slab(R))
    for x, z in ((6, 2), (10, 2), (12, 2), (12, 4)):
        g.box(x, 2, z, x, 4, z, 'birch_fence')
    for x, z in ((11, 2), (12, 3)):
        g.put(x, 2, z, 'birch_fence')
    g.put(7, 1, 1, st('stone_brick', 'south')); g.put(8, 1, 1, st('stone_brick', 'south')); g.put(9, 1, 1, st('stone_brick', 'south'))
    for x in (7, 8, 9):
        g.put(x, 0, 1, 'stone_bricks'); g.put(x, 0, 0, 'stone_bricks')
    g.door(8, 2, z0, 'south', 'dark_oak'); g.put(8, 4, z0, 'glass_pane'); g.put(7, 3, z0, 'glass_pane'); g.put(9, 3, z0, 'glass_pane')
    g.lamp(8, 4, 3); g.chair(11, 2, 4, 'south', 'birch'); g.chair(10, 2, 4, 'south', 'birch')
    # Windows of the house.
    for x in (7, 8, 9):
        g.put(x, 8, z0, 'glass_pane'); g.put(x, 9, z0, 'glass_pane')
        g.put(x, 7, z0 - 1, 'azalea_leaves[persistent=true]')
    g.put(7, 12, z0, 'glass_pane'); g.put(7, 13, z0, 'glass_pane'); g.put(6, 12, z0, Q); g.put(8, 12, z0, Q); g.put(6, 13, z0, Q); g.put(8, 13, z0, Q); g.put(7, 14, z0, Q)
    for z in (8, 11):
        for y in (3, 4, 8, 9):
            g.put(x0, y, z, 'glass_pane')
            g.put(x0 - 1, y, z - 1, trap(l.wood, 'west', y % 5 == 4)); g.put(x0 - 1, y, z + 1, trap(l.wood, 'west', y % 5 == 4))
    for y in (8, 9):
        for x in (5, 6):
            g.put(x, y, z1, 'glass_pane')
    for x in (4, 5, 8):
        g.put(x, 3, z1, 'glass_pane'); g.put(x, 4, z1, 'glass_pane')
    g.put(7, 12, z1, 'glass_pane'); g.put(7, 13, z1, 'glass_pane')
    for y in (3, 4, 8, 9):
        g.put(x1, y, 7, 'glass_pane')
        g.put(x1 + 1, y, 6, trap(l.wood, 'east', y % 5 == 4)); g.put(x1 + 1, y, 8, trap(l.wood, 'east', y % 5 == 4))
    for y in range(0, 17):
        g.put(12, y, 11, 'bricks'); g.put(12, y, 12, 'bricks') if y < 7 else None
    g.put(12, 7, 12, st('brick', 'north')); g.pot_on(12, 17, 11)
    # Downstairs: the parlour in the turret, kitchen behind, stairs up the east wall.
    g.floor(x0 + 1, z0 + 1, x1 - 1, z1 - 1, 1); g.floor(x0 + 1, z0 + 1, x1 - 1, z1 - 1, up)
    g.flight(10, 12, 1, 5, south=False, wood=l.wood, fill=l.plaster)
    for z in range(8, 13):
        g.put(9, up + 1, z, f'{l.wood}_fence')
    for x in (4, 5, 7, 8, 9):
        g.box(x, 2, 10, x, 5, 10, l.plaster)
    g.put(6, 4, 10, l.plaster); g.put(6, 5, 10, l.plaster)
    g.box(4, 2, 7, 6, 2, 8, f'{l.bed}_carpet'); g.chair(4, 2, 9, 'south'); g.chair(5, 2, 9, 'south'); g.put(3, 2, 4, 'barrel[facing=up]'); g.pot(3, 3, 4, 'fern'); g.chair(2, 2, 5, 'west'); g.put(9, 2, 6, 'bookshelf'); g.put(10, 2, 6, 'bookshelf'); g.put(10, 3, 6, 'candle[candles=2,lit=true]')
    g.kitchen(4, 7, 2, z1 - 1); g.table(5, 2, 11); g.chair(4, 2, 11, 'west'); g.chair(6, 2, 11, 'east'); g.door(9, 2, z1, 'north'); g.put(10, 1, z1, l.base)
    g.put(9, 1, 15, st('stone_brick', 'north')); g.put(9, 0, 15, 'stone_bricks')
    # Upstairs: a bedroom at the front with the turret for a window seat, a small one behind, a ladder to the attic.
    for x in range(4, 9):
        g.box(x, 7, 10, x, 9, 10, l.plaster)
    g.door(8, 7, 10, 'south')
    g.box(8, 7, 11, 8, 9, 13, l.plaster); g.put(8, 7, 11, '.'); g.put(8, 8, 11, '.')
    g.bed(4, 7, 8, 'south'); g.bed(5, 7, 8, 'south'); g.put(6, 7, 9, 'barrel[facing=up]'); g.put(6, 8, 9, 'candle[lit=true]'); g.box(5, 7, 6, 7, 7, 7, f'{l.bed}_carpet'); g.chair(2, 7, 5, 'west'); g.chair(3, 7, 4, 'north'); g.loot(9, 7, 6, 'west')
    g.bed(4, 7, 12, 'south', 'light_blue'); g.put(5, 7, 13, 'bookshelf'); g.put(7, 7, 13, 'barrel[facing=up]'); g.put(7, 8, 13, 'potted_oxeye_daisy')
    g.floor(x0 + 1, z0 + 1, x1 - 1, z1 - 1, eaves); g.hatch(7, 7, eaves, 9, 'north'); g.box(9, 7, 13, 10, 9, 13, l.plaster)
    g.boxroom([(5, 8), (5, 11), (9, 10), (9, 8), (5, 12)], eaves + 1)
    g.box(4, 10, 6, 4, 10, 6, l.floor); g.box(2, 10, 4, 4, 10, 6, l.floor)
    for x, z in round_ - edge_of(round_):
        g.put(x, 10, z, ROOF_BLOCK.get(R, R)); g.put(x, 11, z, l.wall); g.put(x, 12, z, l.wall)
    g.put(cx, 11, cz + 2, l.wall)
    g.lamp(6, 5, 8); g.lamp(3, 5, 5); g.lamp(6, 5, 12); g.lamp(6, 9, 8); g.lamp(3, 9, 5); g.lamp(6, 9, 12); g.lamp(9, 9, 7); g.lamp(7, 14, 9)
    # The garden.
    for x, z in ((0, 1), (1, 1), (2, 1), (5, 1), (0, 9), (0, 12), (1, 13), (12, 9), (12, 14)):
        g.put(x, 1, z, ('azalea' if (x + z) % 2 else 'flowering_azalea') + '_leaves[persistent=true]')
    for x in range(0, 13):
        if not 7 <= x <= 9:
            g.put(x, 1, 0, 'birch_fence')
    g.person(6, 2, 7); g.person(5, 7, 11)
    return g


def cottage(g):
    """A thatched cottage: a gable leaning out over the garden path, a long low roof behind it, and a great stone chimney at
    the end of the house. 13 x 14."""
    l, P, R = g.look, 'white_terracotta', 'bamboo_mosaic'
    L, X, Z = log('spruce'), log('spruce', 'x'), log('spruce', 'z')
    def stone(x, y, z):
        n = noise(x, y, z, 6)
        return 'mossy_cobblestone' if n < .16 else 'cobblestone' if n < .5 else 'stone_bricks' if n < .62 else 'andesite'
    g.box(0, 0, 0, 12, 0, 13, 'grass_block')
    # The house: stone below, a room in the roof.
    for y in range(0, 5):
        for x in range(1, 11):
            for z in range(5, 13):
                edge = x in (1, 10) or z in (5, 12)
                g._put(x, y, z, stone if edge else '.' if y else 'spruce_planks')
    for x in range(1, 11):
        for z in range(5, 13):
            g.put(x, 5, z, 'spruce_planks')
    g.roof_x(0, 11, 4, 13, 5, 1, 10, P, R)
    for x in (1, 10):
        for z in (6, 11):
            g.put(x, 6, z, L)
        g.put(x, 7, 8, 'glass_pane'); g.put(x, 7, 9, 'glass_pane'); g.put(x, 7, 7, L); g.put(x, 7, 10, L)
    for x in range(2, 10):
        for z in range(5, 13):
            g.put(x, 5, z, 'spruce_planks')
    # The wing: two storeys, the upper one a block further out on brackets.
    for y in range(0, 5):
        for x in range(1, 6):
            for z in range(2, 6):
                edge = x in (1, 5) or z == 2
                g._put(x, y, z, stone if edge else '.' if y else 'spruce_planks')
    for y in range(5, 9):
        for x in range(1, 6):
            for z in range(1, 9):
                if x in (1, 5) and (z < 6 or y > z - 0) or z == 1:
                    g.put(x, y, z, X if y == 5 and z == 1 else Z if y == 5 else L if z in (1, 4) and x in (1, 5) else P)
                elif z < 9 and 1 < x < 5:
                    g.put(x, y, z, 'spruce_planks' if y == 5 else '.')
    for x in range(1, 6):
        g.put(x, 4, 1, st('spruce', 'south', True) if x in (1, 3, 5) else 'spruce_planks')
    for i in range(4):                           # its roof runs back until the long one covers it
        a, b, y = 0 + i, 6 - i, 8 + i
        for z in range(0, 9):
            if y > 5 + min(z - 4, 13 - z) or z < 4:
                g.put(a, y, z, st(R, 'east') if a < b else slab(R))
                if a < b:
                    g.put(b, y, z, st(R, 'west'))
                for x in range(a + 1, b):
                    g.put(x, y, z, P if z == 1 else '.' if z else slab(R, True) if b - a == 2 else st(R, 'west' if x == a + 1 else 'east', True) if x in (a + 1, b - 1) else '.')
    for x in range(1, 6):
        g.put(x, 8, 1, X)
    g.put(3, 9, 1, 'glass_pane'); g.put(2, 9, 1, L); g.put(4, 9, 1, L); g.put(3, 10, 1, L)
    for y in (6, 7):
        g.put(2, y, 1, 'glass_pane'); g.put(3, y, 1, 'glass_pane'); g.put(4, y, 1, 'glass_pane')
    for x in (2, 3, 4):
        g.put(x, 5, 0, slab('spruce', True)); g.put(x, 6, 0, ('flowering_azalea' if x != 3 else 'azalea') + '_leaves[persistent=true]')
        g.put(x, 2, 2, 'glass_pane'); g.put(x, 3, 2, 'glass_pane')
    # The way in, under a little roof of its own.
    g.door(7, 1, 5, 'south')
    for x in (6, 7, 8):
        g.put(x, 4, 3, st(R, 'south')); g.put(x, 4, 4, 'spruce_planks')
    g.box(6, 1, 3, 6, 3, 3, 'spruce_fence'); g.box(8, 1, 3, 8, 3, 3, 'spruce_fence'); g.lamp(7, 3, 4)
    for z in range(0, 5):
        g.put(7, 0, z, 'mossy_cobblestone' if z % 2 else 'cobblestone')
    g.put(9, 2, 5, 'glass_pane'); g.put(9, 3, 5, 'glass_pane'); g.put(9, 1, 4, 'flowering_azalea_leaves[persistent=true]')
    for z in (7, 10):
        g.put(1, 2, z, 'glass_pane'); g.put(1, 3, z, 'glass_pane')
    for x in (2, 3, 9):
        g.put(x, 2, 12, 'glass_pane'); g.put(x, 3, 12, 'glass_pane')
    # The chimney, wide at its foot.
    for y in range(0, 14):
        for z in (7, 8, 9, 10):
            if y < 5 or z in (8, 9):
                g._put(11, y, z, stone)
        if y < 3:
            for z in (8, 9):
                g._put(12, y, z, stone)
    g.put(11, 5, 7, st('cobblestone', 'south')); g.put(11, 5, 10, st('cobblestone', 'north')); g.put(12, 3, 8, st('cobblestone', 'west')); g.put(12, 3, 9, st('cobblestone', 'west'))
    g.put(11, 14, 8, 'campfire[lit=true]'); g.put(11, 14, 9, 'cobblestone_wall')
    for f, (dx, dz) in OUT.items():
        if (dx, dz) != (0, 1):
            g.put(11 + dx, 14, 8 + dz, trap('spruce', f))
    # One room below round the hearth, the kitchen in the wing; stairs along the back.
    g.put(10, 1, 8, 'furnace[facing=west,lit=true]'); g.put(10, 1, 9, 'smoker[facing=west,lit=true]')
    g.flight_x(8, 10, 0, 5, east=False, fill='spruce_planks'); g.put(4, 8, 10, st(R, 'north'))
    for x in range(4, 9):                        # firewood and jars behind them
        g.put(x, 1, 11, 'barrel[facing=up]' if x % 2 else log('spruce', 'x', False)); g.put(x, 2, 11, log('spruce', 'x', False) if x > 5 else '.')
    g.box(7, 1, 8, 8, 1, 9, 'red_carpet'); g.chair(8, 1, 7, 'north'); g.chair(7, 1, 7, 'north')
    g.kitchen(2, 4, 1, 3, side='north'); g.table(3, 1, 7); g.chair(2, 1, 7, 'west'); g.chair(4, 1, 7, 'east'); g.put(2, 1, 9, 'bookshelf'); g.put(2, 2, 9, 'potted_red_tulip'); g.put(2, 1, 10, 'barrel[facing=up]')
    # Upstairs: the big bed in the wing, a child's under the eaves.
    g.bed(3, 6, 3, 'north', 'red'); g.bed(4, 6, 3, 'north', 'red'); g.put(2, 6, 2, 'barrel[facing=up]'); g.put(2, 7, 2, 'candle[lit=true]'); g.loot(2, 6, 4, 'east')
    g.bed(8, 6, 8, 'east', 'yellow'); g.put(9, 6, 9, 'bookshelf'); g.box(6, 6, 7, 7, 6, 8, 'orange_carpet')
    for x in range(4, 9):
        g.put(x, 6, 9, 'spruce_fence')
    g.lamp(6, 4, 9); g.lamp(3, 4, 5); g.lamp(3, 10, 4); g.lamp(6, 8, 8)
    # The garden.
    for x, z, f in ((9, 1, 'red_tulip'), (10, 1, 'oxeye_daisy'), (11, 1, 'cornflower'), (9, 2, 'allium'), (11, 2, 'orange_tulip'), (10, 3, 'dandelion'), (11, 4, 'cornflower'), (0, 6, 'oxeye_daisy'), (0, 9, 'red_tulip')):
        g.put(x, 1, z, f)
    for x in range(13):
        if x != 7 and x > 5 or x < 1:
            g.put(x, 1, 0, 'spruce_fence')
    for z in (1, 2, 3, 4, 5):
        g.put(12, 1, z, 'spruce_fence')
    g.put(12, 1, 12, 'azalea_leaves[persistent=true]'); g.put(12, 1, 11, log('spruce', 'z', False)); g.put(11, 1, 12, 'barrel[facing=up]')
    g.person(5, 1, 8)
    return g


def stacks(g):
    """Five homes piled up: a brick block of three floors, a boarded one of two against it with a terrace on top, a pale
    studio under a slanting roof above them, a stair up the outside, an awning, and what people keep on roofs. 17 x 16."""
    BR, T, W = 'bricks', 'stone_bricks', 'white_terracotta'
    g.box(0, 0, 0, 16, 0, 15, 'smooth_stone')
    # The brick block.
    x0, x1, z0, z1 = 0, 9, 2, 13
    for y in range(1, 16):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                edge = (x in (x0, x1)) + (z in (z0, z1))
                g.put(x, y, z, T if edge and y in (1, 5, 10, 15) else 'polished_granite' if edge == 2 else BR if edge else '.')
    for y in (0, 5, 10, 15):
        g.floor(x0 + 1, z0 + 1, x1 - 1, z1 - 1, y, 'spruce_planks' if y < 15 else 'gray_concrete')
    g.ring(x0, z0, x1, z1, 16, BR); g.ring(x0, z0, x1, z1, 17, slab('stone_brick'))
    # The boarded one, with a rail round its roof.
    a0, a1, c0, c1 = 10, 16, 4, 12
    for y in range(1, 11):
        for x in range(a0, a1 + 1):
            for z in range(c0, c1 + 1):
                edge = (x == a1) + (z in (c0, c1))
                g.put(x, y, z, log('dark_oak') if edge == 2 else T if edge and y == 1 else 'dark_oak_planks' if edge and y == 5 or y == 10 else 'cyan_terracotta' if edge else '.')
    for y in (0, 5):
        g.floor(a0, c0 + 1, a1 - 1, c1 - 1, y, 'spruce_planks')
    for x in range(a0, a1 + 1):
        g.put(x, 11, c0, 'dark_oak_fence'); g.put(x, 11, c1, 'dark_oak_fence')
    for z in range(c0, c1 + 1):
        g.put(a1, 11, z, 'dark_oak_fence')
    # The studio, set back on the brick block, high at the front and low at the back.
    s0, s1, t0, t1 = 2, 9, 5, 13
    for z in range(t0 - 1, t1 + 2):
        n = max(0, z - t0 + 1) // 2              # half blocks down from the front edge
        top, half = 20 - n // 2, n % 2
        for x in range(s0 - 1, s1 + 2):
            g.put(x, top, z, slab('spruce') if half else 'spruce_planks')
        if t0 <= z <= t1:
            for y in range(16, top):
                for x in range(s0, s1 + 1):
                    g.put(x, y, z, W if x in (s0, s1) or z in (t0, t1) else '.')
            g.put(s0, 16, z, 'dark_oak_planks'); g.put(s1, 16, z, 'dark_oak_planks')
    for x in range(s0, s1 + 1):
        g.put(x, 16, t0, 'dark_oak_planks'); g.put(x, 16, t1, 'dark_oak_planks')
    for x in (3, 4, 7, 8):
        g.put(x, 17, t0, 'glass_pane'); g.put(x, 18, t0, 'glass_pane')
    g.door(5, 16, t0, 'south', 'dark_oak')
    for z in (8, 9, 11):
        g.put(s0, 17, z, 'glass_pane')
    g.put(4, 17, t1, 'glass_pane'); g.put(5, 17, t1, 'glass_pane')
    # Windows: the street under an awning, boxes of flowers above, the sides and the back.
    for x in (2, 3, 4):
        g.put(x, 2, z0, 'glass_pane'); g.put(x, 3, z0, 'glass_pane')
        for y in (7, 12):
            g.put(x, y, z0, 'glass_pane'); g.put(x, y + 1, z0, 'glass_pane')
            g.put(x, y - 1, z0 - 1, slab('stone_brick', True)); g.put(x, y, z0 - 1, ('flowering_azalea' if x % 2 else 'azalea') + '_leaves[persistent=true]')
    for x in range(1, 6):
        g.put(x, 4, z0 - 1, st('red_nether_brick' if x % 2 else 'smooth_sandstone', 'south'))
    for y in (12, 13):
        g.put(7, y, z0, 'glass_pane'); g.put(8, y, z0, 'glass_pane')
    for y in (2, 7, 12):
        for z in (5, 10):
            g.put(x0, y, z, 'glass_pane'); g.put(x0, y + 1, z, 'glass_pane')
        for x in (2, 3):
            g.put(x, y, z1, 'glass_pane'); g.put(x, y + 1, z1, 'glass_pane')
    for y in (2, 3, 7, 8):
        for z in (6, 7, 9, 10):
            g.put(a1, y, z, 'glass_pane')
        g.put(13, y, c1, 'glass_pane'); g.put(14, y, c1, 'glass_pane')
    g.put(14, 7, c0, 'glass_pane'); g.put(14, 8, c0, 'glass_pane'); g.put(13, 7, c0, 'glass_pane'); g.put(13, 8, c0, 'glass_pane')
    # The stair up the outside, and the balcony it comes to over the door below.
    g.flight_x(16, 3, 0, 5, east=False, wood='spruce', under=True)
    g.box(12, 1, 3, 13, 1, 3, 'barrel[facing=up]')
    g.box(10, 5, 2, 11, 5, 3, 'spruce_planks'); g.put(10, 6, 2, 'dark_oak_fence'); g.put(11, 6, 2, 'dark_oak_fence'); g.box(11, 1, 2, 11, 4, 2, 'dark_oak_fence'); g.lamp(10, 4, 3)
    g.door(11, 1, c0, 'south', 'spruce'); g.door(11, 6, c0, 'south', 'spruce')
    # The hall of the brick block and its stairs, up and back and up again to the studio.
    g.door(8, 1, z0, 'south', 'dark_oak'); g.put(8, 3, z0, 'glass_pane'); g.put(8, 4, z0 - 1, slab('stone_brick', True)); g.put(7, 4, z0 - 1, slab('stone_brick', True)); g.put(9, 4, z0 - 1, slab('stone_brick', True))
    for y in (0, 5, 10):
        for z in range(z0 + 1, z1):
            g.box(6, y + 1, z, 6, y + 4, z, W)
    g.box(7, 6, 3, 8, 9, 3, BR); g.box(7, 11, 9, 8, 14, 9, W)
    g.flight(8, 4, 0, 5, wood='spruce', fill='spruce_planks'); g.flight(7, 8, 5, 5, south=False, wood='spruce', fill='spruce_planks'); g.flight(8, 4, 10, 5, wood='spruce', fill='spruce_planks')
    g.door(6, 1, 10, 'west', 'spruce'); g.door(6, 6, 10, 'west', 'spruce'); g.door(6, 11, 3, 'west', 'spruce'); g.door(6, 11, 11, 'east', 'spruce'); g.door(7, 1, z1, 'north', 'dark_oak'); g.door(9, 11, 11, 'east', 'spruce')
    g.put(8, 1, 12, 'barrel[facing=up]'); g.put(8, 1, 11, 'barrel[facing=west]')
    g.lamp(7, 4, 3); g.lamp(7, 4, 11); g.lamp(8, 9, 11); g.lamp(7, 14, 3)
    # Five homes: kitchen by the back wall, bed by the front, each its own colour.
    for y, c in ((0, 'red'), (5, 'green'), (10, 'blue')):
        g.kitchen(1, 4, y + 1, z1 - 1); g.table(2, y + 1, 9); g.chair(1, y + 1, 9, 'west'); g.chair(3, y + 1, 9, 'east')
        for x in (1, 2, 3):
            g.box(x, y + 1, 7, x, y + 4, 7, W)
        g.bed(1, y + 1, 4, 'north', c); g.put(2, y + 1, 3, 'barrel[facing=up]'); g.put(2, y + 2, 3, 'candle[lit=true]'); g.box(2, y + 1, 5, 4, y + 1, 5, c + '_carpet'); g.put(5, y + 1, 5, 'bookshelf'); g.put(5, y + 2, 5, 'potted_fern' if y else 'potted_red_tulip')
        g.lamp(3, y + 4, 5); g.lamp(3, y + 4, 10)
    g.loot(4, 6, 3, 'south')
    g.put(8, 11, 12, 'bookshelf'); g.put(7, 11, 12, 'barrel[facing=up]'); g.put(7, 12, 12, 'candle[lit=true]'); g.lamp(8, 14, 11)
    for y, c in ((0, 'orange'), (5, 'cyan')):
        g.bed(14, y + 1, 6, 'north', c); g.put(15, y + 1, 5, 'barrel[facing=up]'); g.put(15, y + 2, 5, 'candle[lit=true]'); g.box(12, y + 1, 6, 13, y + 1, 7, c + '_carpet')
        g.kitchen(10, 13, y + 1, c1 - 1); g.table(14, y + 1, 9); g.chair(14, y + 1, 10, 'south'); g.chair(14, y + 1, 8, 'north'); g.put(10, y + 1, 8, 'bookshelf'); g.put(10, y + 2, 8, 'potted_dandelion')
        g.lamp(12, y + 4, 9); g.lamp(12, y + 4, 6)
    g.bed(3, 16, 11, 'south', 'white'); g.put(4, 16, 12, 'barrel[facing=up]')
    g.put(5, 16, 9, 'crafting_table'); g.put(6, 16, 12, 'cartography_table'); g.put(3, 16, 7, 'barrel[facing=up]'); g.put(3, 16, 8, st('spruce', 'west')); g.box(5, 16, 7, 6, 16, 8, 'white_carpet'); g.put(8, 16, 12, 'furnace[facing=north]'); g.put(7, 16, 12, 'smooth_stone')
    g.lamp(5, 18, 9)
    # Roofs: a chimney, washing and chairs on the terrace, boxes of green by the studio's door.
    g.box(10, 11, 12, 10, 20, 12, BR); g.pot_on(10, 21, 12)
    for x in (11, 15):
        g.box(x, 11, 7, x, 13, 7, 'spruce_fence')
    for x, c in ((12, 'white'), (13, 'light_blue'), (14, 'red')):
        g.put(x, 13, 7, 'spruce_fence'); g.put(x, 12, 7, c + '_wool')
    g.chair(12, 11, 11, 'south'); g.chair(13, 11, 11, 'south'); g.put(15, 11, 11, 'composter'); g.put(15, 11, 10, 'moss_block'); g.put(15, 12, 10, 'azalea')
    g.put(14, 11, 11, 'lantern')
    for x in (1, 2):
        g.put(x, 16, 3, 'moss_block'); g.put(x, 17, 3, ('azalea', 'flowering_azalea')[x % 2])
    g.chair(4, 16, 3, 'north'); g.put(3, 16, 3, 'spruce_fence'); g.put(3, 17, 3, 'spruce_pressure_plate'); g.put(1, 16, 8, 'barrel[facing=up]'); g.put(1, 16, 9, 'water_cauldron[level=3]'); g.put(7, 16, 3, 'lantern')
    g.put(0, 1, 14, 'barrel[facing=up]'); g.put(1, 1, 14, 'barrel[facing=up]'); g.put(1, 2, 14, 'barrel[facing=east]')
    for x in (12, 13, 14, 15, 16):
        g.put(x, 0, 14, 'grass_block'); g.put(x, 1, 14, ('azalea' if x % 2 else 'flowering_azalea') + '_leaves[persistent=true]')
    g.person(4, 1, 9); g.person(12, 6, 8); g.person(5, 16, 11)
    return g


def engine(g, x, y, z):
    """A fire engine three wide and eight long, nose to the north: cab, pump, ladder on its back."""
    R, W = 'red_concrete', 'black_concrete'
    g.box(x, y, z, x + 2, y, z + 7, 'polished_deepslate')
    for dz in (1, 6):
        for dx in (0, 2):
            g.put(x + dx, y, z + dz, W)
    for dx in range(3):
        g.put(x + dx, y, z, 'light_gray_concrete'); g.put(x + dx, y + 1, z, R)
        g.put(x + dx, y + 2, z, 'black_stained_glass')
        g.put(x + dx, y + 1, z + 1, R); g.put(x + dx, y + 2, z + 1, 'black_stained_glass' if dx != 1 else R); g.put(x + dx, y + 1, z + 2, R); g.put(x + dx, y + 2, z + 2, R)
        for dz in range(3, 8):
            g.put(x + dx, y + 1, z + dz, 'light_gray_concrete' if dz == 3 else R)
    g.put(x, y + 3, z + 1, slab('red_nether_brick')); g.put(x + 2, y + 3, z + 1, slab('red_nether_brick')); g.put(x + 1, y + 3, z + 1, 'lantern')
    for dz in range(3, 8):
        g.put(x + 1, y + 2, z + dz, 'rail[shape=north_south]')
        for dx in (0, 2):
            g.put(x + dx, y + 2, z + dz, slab('red_nether_brick') if dz < 7 else 'brown_wool')
    for dx in range(3):                          # the board the crew ride on
        g.put(x + dx, y, z + 8, 'polished_deepslate')


# ================================================================================================================ all
def B(builder, look, w, h, d, *a):
    return lambda: builder(Lot(w, h, d, look), *a)


BUILDINGS = {
    'shops': {
        'bakery': (B(bakery, 'timbered', 11, 19, 14), 'A half-timbered bakery with a flat over it.'),
    },
    'civic': {
        'library': (B(library, 'lime', 17, 21, 17), 'The public library, a glass lantern over its reading room.'),
        'school': (B(school, 'fire', 21, 21, 21), 'The schoolhouse and its playground.'),
        'clinic': (B(clinic, 'clay', 15, 16, 14), 'The clinic, the doctor living over it.'),
        'park': (B(park, 'lime', 17, 11, 17), 'The park: a bandstand and a pond.'),
        'fire_station': (B(fire_station, 'fire', 19, 26, 16), 'The fire station, an engine in its bay.'),
    },
    'houses': {
        'turret_house_rose': (B(turret_house, 'rose', 13, 22, 16), 'A house with a corner turret, rose.'),
        'turret_house_sage': (B(turret_house, 'sage', 13, 22, 16), 'A house with a corner turret, grey-green.'),
        'stacks': (B(stacks, 'red', 17, 24, 16), 'Five homes piled up, brick, boards and plaster.'),
        'cottage_thatch': (B(cottage, 'cream', 13, 16, 14), 'A thatched cottage.'),
    },
    'landmarks': {
        'depot': (B(depot, 'fire', 21, 17, 21), 'The railway halt, an engine standing at it.'),
        'windmill': (B(windmill, 'timbered', 17, 28, 17), 'The windmill, the miller living in it.'),
    },
}


def main(only):
    paths = []
    for group, members in BUILDINGS.items():
        for name, (build, notes) in members.items():
            if not only or any(name.startswith(o) for o in only):
                paths.append(build().finish(group, name, notes))
    sys.exit(0 if blueprint.validate([str(p) for p in paths]) else 1)


if __name__ == '__main__':
    main(sys.argv[1:])
