"""The new world's town buildings: shops, houses, the town hall and the landmarks (docs/the-new-world.md, "Towns").

Every building is drawn facing north (its street is north of it, at z -1) on a lot of its own: layer 0 is the ground,
people stand on layer 1, and '_' keeps the lot's own grass. town/TownPlan lays them out along streets and turns them.
Blueprints go to blueprints/town/<group>/<name>.blueprint and are exported to structure/town/<group>/<name>.nbt, so the
two never drift. Groups: houses (counted as homes: village/Projects), shops, civic, landmarks, and two that are no lot of a
town: below (rooms under a building, on its own grid) and outside (Peter's barn, the picture house on its held lot).

    py -3 tools/generate-town-buildings.py             # every building
    py -3 tools/generate-town-buildings.py grocer      # those whose name starts so

Cells with markers: @villager (someone who lives there, exported as a villager), @keeper:<trade> (a shop's keeper, where they
stand to serve: town/Shops), @officer (a police officer's post: town/Police), @board (the cell the town hall's notice board is measured from:
its middle ground cell), @mayor (where the mayor stands), @loot:<table>, @sign:<id>, @painting:<variant>:<facing>,
@frame:<item>:<facing>. Any other name marks a place for a later scene (town/FirstTown.marked; docs/agents/new-world.md lists them).
No iron, gold, copper or quartz blocks: a town is not an ore deposit (story/bunker/RuinMaterials).
"""
import copy
import json
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import blueprint
from blueprint_draft import AIR, StateGrid, base

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / 'src/main/resources/data/heroesevolved'
OUT = {'north': (0, -1), 'south': (0, 1), 'west': (-1, 0), 'east': (1, 0)}
BACK = {'north': 'south', 'south': 'north', 'west': 'east', 'east': 'west'}
CW = {'north': 'east', 'east': 'south', 'south': 'west', 'west': 'north'}
CCW = {v: k for k, v in CW.items()}
FORBIDDEN = ('iron_block', 'gold_block', 'quartz', 'copper', 'diamond', 'emerald', 'lapis', '_ore', 'netherite')


def st(family, facing, top=False):
    return f'{family}_stairs[facing={facing}{",half=top" if top else ""}]'


def slab(family, top=False):
    return f'{family}_slab[type={"top" if top else "bottom"}]'


def trap(wood, facing, top=False, open_=True):
    return f'{wood}_trapdoor[facing={facing},half={"top" if top else "bottom"},open={"true" if open_ else "false"}]'


def noise(x, y, z, salt=0):
    n = ((x * 73856093) ^ (y * 19349663) ^ (z * 83492791) ^ (salt * 2654435761)) & 0xFFFFFFFF
    n = (((n >> 16) ^ n) * 0x45D9F3B) & 0xFFFFFFFF
    n = (((n >> 16) ^ n) * 0x45D9F3B) & 0xFFFFFFFF
    return ((n >> 16) ^ n) % 10000 / 10000


class Look:
    """A building's few materials, each with a job. Families name stairs and slabs ('stone_brick'); the rest are blocks."""

    def __init__(self, wall, base_, trim, trim_block, roof, wood, corner=None, accent='green_concrete', awning=('dark_prismarine', 'smooth_sandstone'),
                 patch=None, floor='spruce_planks', plaster='white_terracotta', bed='red'):
        self.wall, self.base, self.trim, self.trim_block, self.roof, self.wood = wall, base_, trim, trim_block, roof, wood
        self.corner, self.accent, self.awning, self.patch = corner or wall, accent, awning, patch
        self.floor, self.plaster, self.bed = floor, plaster, bed


LOOKS = {
    # masonry: wall, plinth, trim family, trim block, roof family, wood
    'red': Look('bricks', 'stone_bricks', 'stone_brick', 'stone_bricks', 'deepslate_tile', 'dark_oak', 'polished_granite',
                'green_terracotta', ('dark_prismarine', 'smooth_sandstone'), bed='green'),
    'brown': Look('polished_granite', 'stone_bricks', 'granite', 'granite', 'deepslate_tile', 'dark_oak', 'granite',
                  'black_concrete', ('red_nether_brick', 'smooth_sandstone'), patch='granite', bed='brown'),
    'tan': Look('smooth_sandstone', 'polished_granite', 'mud_brick', 'mud_bricks', 'mud_brick', 'spruce', 'cut_sandstone',
                'cyan_terracotta', ('prismarine_brick', 'smooth_sandstone'), bed='orange'),
    'grey': Look('tuff_bricks', 'polished_deepslate', 'polished_tuff', 'polished_tuff', 'deepslate_tile', 'spruce', 'polished_tuff',
                 'blue_terracotta', ('polished_blackstone_brick', 'smooth_sandstone'), bed='gray'),
    'white': Look('white_concrete', 'stone_bricks', 'andesite', 'polished_andesite', 'deepslate_tile', 'dark_oak', 'polished_diorite',
                  'red_concrete', ('red_nether_brick', 'smooth_sandstone'), patch='calcite', bed='blue'),
    'clay': Look('terracotta', 'mud_bricks', 'smooth_sandstone', 'smooth_sandstone', 'mud_brick', 'spruce', 'mud_bricks',
                 'brown_concrete', ('acacia', 'smooth_sandstone'), bed='yellow'),
    # timber houses: siding, footing, trim
    'clapboard': Look('white_concrete', 'cobblestone', 'spruce', 'spruce_planks', 'dark_oak', 'dark_oak', 'stripped_dark_oak_log',
                      patch='calcite', floor='oak_planks', bed='red'),
    'cream': Look('smooth_sandstone', 'cobblestone', 'dark_oak', 'dark_oak_planks', 'spruce', 'spruce', 'stripped_spruce_log', floor='oak_planks', bed='light_blue'),
    'blue': Look('light_blue_terracotta', 'stone_bricks', 'birch', 'birch_planks', 'deepslate_tile', 'birch', 'stripped_birch_log', floor='birch_planks', bed='white'),
    'barn': Look('mangrove_planks', 'cobblestone', 'birch', 'birch_planks', 'dark_oak', 'spruce', 'stripped_spruce_log', floor='coarse_dirt', bed='brown'),
    'pine': Look('spruce_planks', 'cobblestone', 'dark_oak', 'dark_oak_planks', 'dark_oak', 'dark_oak', 'stripped_dark_oak_log', floor='oak_planks', bed='green'),
}


class Town(StateGrid):
    # The lab needs more letters than any other building: Cyrillic ones that look like no Latin letter (generate-outposts has more).
    POOL = StateGrid.POOL + 'БГДЖЗИЙЛПУФЦЧШЩЪЫЬЭЮЯбвгджзийклмнптфцчшщъыьэюя'

    def __init__(self, w, h, d, look):
        super().__init__(w, h, d)
        self.look = LOOKS[look]
        self.signs = {}

    # ------------------------------------------------------------------------------------------------ the shell
    def wall(self, x, y, z, mat=None):
        l = self.look
        mat = mat or l.wall
        if mat == l.wall and l.patch and noise(x // 2, y // 2, z // 2, 5) < .22:
            mat = l.patch
        self.put(x, y, z, mat)

    def shell(self, x0, z0, x1, z1, y0, y1, corner=True, mat=None):
        """Four walls from y0 to y1 and air inside them."""
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                for z in range(z0, z1 + 1):
                    edge = (x in (x0, x1)) + (z in (z0, z1))
                    if not edge:
                        self.put(x, y, z, '.')
                    elif edge == 2 and corner:
                        self.put(x, y, z, self.look.corner)
                    else:
                        self.wall(x, y, z, mat)

    def floor(self, x0, z0, x1, z1, y, mat=None):
        self.box(x0, y, z0, x1, y, z1, mat or self.look.floor)

    def window(self, cells, y, h=2, side='north', sill=True, lintel=False, shutters=None, pane='glass_pane'):
        """Panes in the wall plane at `cells` [(x, z)], a sill outside under them, shutters or a lintel over."""
        dx, dz = OUT[side]
        for x, z in cells:
            for yy in range(y, y + h):
                self.put(x, yy, z, pane)
            if sill and self.outside(x + dx, y - 1, z + dz):
                self.put(x + dx, y - 1, z + dz, st(self.look.trim, BACK[side], True))
            if lintel and self.outside(x + dx, y + h, z + dz):
                self.put(x + dx, y + h, z + dz, slab(self.look.trim))
        if shutters:
            along = (1, 0) if side in ('north', 'south') else (0, 1)
            for (x, z), s in ((min(cells), -1), (max(cells), 1)):
                for yy in range(y, y + h):
                    sx, sz = x + along[0] * s + dx, z + along[1] * s + dz
                    if self.outside(sx, yy, sz):
                        self.put(sx, yy, sz, trap(shutters, side))

    def outside(self, x, y, z):
        return 0 <= x < self.w and 0 <= y < self.h and 0 <= z < self.d and self.get(x, y, z) in AIR

    def door(self, x, y, z, facing, wood=None, hinge='left'):
        for half, yy in (('lower', y), ('upper', y + 1)):
            self.put(x, yy, z, f'{wood or self.look.wood}_door[facing={facing},half={half},hinge={hinge}]')

    def flight(self, x, z, y, rise, south=True, wood=None, fill=None):
        """`rise` steps from floor y up to floor y + rise, clearing headroom over each; `fill` closes the space under them.
        A flight with neither a wall beside it nor `fill` hangs in the air: see flight_x's `under`."""
        facing, step = ('south', 1) if south else ('north', -1)
        for i in range(rise):
            zz = z + step * i
            for yy in range(y + 2 + i, y + 5 + i):
                self.put(x, yy, zz, '.')
            self.put(x, y + 1 + i, zz, st(wood or self.look.wood, facing))
            if fill:
                for yy in range(y + 1, y + 1 + i):
                    self.put(x, yy, zz, fill)

    def flight_x(self, x, z, y, rise, east=True, wood=None, fill=None, under=False):
        """As `flight`, along x. `under` gives a flight that stands free of any wall a closed underside, one stair thick
        (only where the flight below it is five or more down, or heads would meet it)."""
        facing, step = ('east', 1) if east else ('west', -1)
        for i in range(rise):
            xx = x + step * i
            for yy in range(y + 2 + i, y + 5 + i):
                self.put(xx, yy, z, '.')
            self.put(xx, y + 1 + i, z, st(wood or self.look.wood, facing))
            if under and i:
                self.put(xx, y + i, z, st(wood or self.look.wood, BACK[facing], True))
            if fill:
                for yy in range(y + 1, y + 1 + i):
                    self.put(xx, yy, z, fill)

    # ------------------------------------------------------------------------------------------------ roofs
    def gable_z(self, x0, x1, z0, z1, y, wall0=None, wall1=None):
        """A roof whose ridge runs north to south over columns x0..x1; wall0 and wall1 are the gable walls' rows."""
        r, n = self.look.roof, (x1 - x0) // 2
        for i in range(n + 1):
            a, b = x0 + i, x1 - i
            for z in range(z0, z1 + 1):
                if a < b:
                    self.put(a, y + i, z, st(r, 'east')); self.put(b, y + i, z, st(r, 'west'))
                elif a == b:
                    self.put(a, y + i, z, slab(r))
            for wz in (wall0, wall1):
                if wz is not None:
                    for x in range(a + 1, b):
                        self.wall(x, y + i, wz)
            for z in range(z0 + 1, z1):
                if z not in (wall0, wall1) and (wall0 is None or wall0 < z < wall1):
                    for x in range(a + 1, b):
                        self.put(x, y + i, z, '.')
        if (x1 - x0) % 2:   # an even width: a ridge cap two wide
            for z in range(z0, z1 + 1):
                self.put(x0 + n, y + n + 1, z, slab(r)); self.put(x1 - n, y + n + 1, z, slab(r))

    def gable_x(self, x0, x1, z0, z1, y, wall0=None, wall1=None):
        r, n = self.look.roof, (z1 - z0) // 2
        for i in range(n + 1):
            a, b = z0 + i, z1 - i
            for x in range(x0, x1 + 1):
                if a < b:
                    self.put(x, y + i, a, st(r, 'south')); self.put(x, y + i, b, st(r, 'north'))
                elif a == b:
                    self.put(x, y + i, a, slab(r))
            for wx in (wall0, wall1):
                if wx is not None:
                    for z in range(a + 1, b):
                        self.wall(wx, y + i, z)
            for x in range(x0 + 1, x1):
                if wall0 is None or wall0 < x < wall1:
                    for z in range(a + 1, b):
                        self.put(x, y + i, z, '.')
        if (z1 - z0) % 2:
            for x in range(x0, x1 + 1):
                self.put(x, y + n + 1, z0 + n, slab(r)); self.put(x, y + n + 1, z1 - n, slab(r))

    def hip(self, x0, z0, x1, z1, y, fill=None):
        """A hip roof over the rectangle, one course a block; closed flat at the top. Under each corner a rafter carries
        the next course. `fill` makes it solid: a roof space nobody can get into is dark, and monsters appear in it."""
        r, i = self.look.roof, 0
        while x0 + i < x1 - i and z0 + i < z1 - i:
            a, b, c, d = x0 + i, x1 - i, z0 + i, z1 - i
            for x in range(a, b + 1):
                self.put(x, y + i, c, st(r, 'south')); self.put(x, y + i, d, st(r, 'north'))
            for z in range(c + 1, d):
                self.put(a, y + i, z, st(r, 'east')); self.put(b, y + i, z, st(r, 'west'))
            for x in range(a + 1, b):
                for z in range(c + 1, d):
                    if fill or x in (a + 1, b - 1) and z in (c + 1, d - 1):
                        self.put(x, y + i, z, fill or f'{self.look.wood}_planks')
            i += 1
        for x in range(x0 + i, x1 - i + 1):
            for z in range(z0 + i, z1 - i + 1):
                self.put(x, y + i, z, slab(r))
        return y + i

    def flat_roof(self, x0, z0, x1, z1, y, front=True):
        """A flat roof: deck, parapet with a cap, and a cornice over the street one block out (row z0 - 1)."""
        l = self.look
        self.box(x0, y, z0, x1, y, z1, 'gray_concrete')
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    self.wall(x, y, z)
                    self.wall(x, y + 1, z)
                    self.put(x, y + 2, z, slab(l.trim))
        if front:
            for x in range(x0, x1 + 1):
                self.put(x, y, z0 - 1, st(l.trim, 'south', True))
                self.put(x, y + 1, z0 - 1, slab(l.trim))

    def hut(self, x, z0, z1, y, door_z, side=1):
        """The stair's hut on a flat roof at y: walls round column x from z0 to z1, a door out to the roof."""
        for zz in range(z0 - 1, z1 + 2):
            for xx in (x - 1, x, x + 1):
                inside = xx == x and z0 <= zz <= z1
                for yy in range(y + 1, y + 4):
                    if not inside:
                        self.wall(xx, yy, zz)
                    elif self.get(xx, yy, zz) in ('_',):
                        self.put(xx, yy, zz, '.')
                self.put(xx, y + 4, zz, slab(self.look.roof))
        self.door(x + side, y + 1, door_z, 'east' if side > 0 else 'west')

    def roof_kit(self, x, z, y, kind):
        """What stands on flat roofs: a fan unit, a water butt, a skylight, chairs, planters."""
        if kind == 'fan':
            self.box(x, y, z, x + 1, y, z + 1, 'light_gray_concrete')
            for dx in (0, 1):
                for dz in (0, 1):
                    self.put(x + dx, y + 1, z + dz, 'spruce_trapdoor[facing=north,half=bottom,open=false]')
        elif kind == 'butt':
            for dx, dz in ((0, 0), (2, 0), (0, 2), (2, 2)):
                self.put(x + dx, y, z + dz, 'spruce_fence')
            for yy in (y + 1, y + 2):
                for dx in range(3):
                    for dz in range(3):
                        if (dx, dz) != (1, 1):
                            self.put(x + dx, yy, z + dz, 'stripped_spruce_log' if (dx + dz) % 2 else 'spruce_planks')
                        else:
                            self.put(x + dx, yy, z + dz, 'spruce_planks')
            for dx in range(3):
                for dz in range(3):
                    self.put(x + dx, y + 3, z + dz, slab('dark_oak'))
        elif kind == 'garden':
            for dx in range(3):
                self.put(x + dx, y, z, 'composter' if dx == 1 else 'moss_block')
                if dx != 1:
                    self.put(x + dx, y + 1, z, ('azalea', 'flowering_azalea')[dx // 2])
            self.put(x, y, z + 2, st('spruce', 'south')); self.put(x + 2, y, z + 2, st('spruce', 'south'))
        elif kind == 'skylight':
            self.box(x, y, z, x + 2, y, z + 1, 'smooth_stone')
            self.box(x, y + 1, z, x + 2, y + 1, z + 1, slab('smooth_stone'))
        elif kind == 'chimney':
            self.box(x, y, z, x, y + 1, z, 'bricks')
            self.put(x, y + 2, z, 'flower_pot')

    def chimney(self, x, z, y0, y1):
        self.box(x, y0, z, x, y1, z, 'bricks')
        self.put(x, y1 + 1, z, 'brick_wall')

    # ------------------------------------------------------------------------------------------------ props and furniture
    def lamp(self, x, y, z, drop=0):
        for i in range(drop):
            self.put(x, y - i, z, 'chain')
        self.put(x, y - drop, z, 'lantern[hanging=true]')

    def bed(self, x, y, z, facing, color=None):
        dx, dz = OUT[facing]
        c = color or self.look.bed
        self.put(x, y, z, f'{c}_bed[facing={facing},part=foot]')
        self.put(x + dx, y, z + dz, f'{c}_bed[facing={facing},part=head]')

    def table(self, x, y, z, wood='spruce'):
        self.put(x, y, z, f'{wood}_fence'); self.put(x, y + 1, z, f'{wood}_pressure_plate')

    def chair(self, x, y, z, back, wood='spruce'):
        self.put(x, y, z, st(wood, back))

    def counter(self, cells, y, top='smooth_stone', front='barrel[facing=up]'):
        for i, (x, z) in enumerate(cells):
            self.put(x, y, z, top if i % 2 else front)

    def pot(self, x, y, z, plant='fern'):
        self.put(x, y, z, f'potted_{plant}')

    def person(self, x, y, z):
        self.put(x, y, z, 'air @villager')

    def keeper(self, x, y, z, trade):
        """Where whoever keeps this shop stands to serve (town/Shops): behind the counter, facing the door's side."""
        self.put(x, y, z, f'air @keeper:{trade}')

    def hatch(self, x, y0, y1, z, facing, wood=None):
        """A ladder on the wall behind it from y0 up to a trapdoor in the floor above, at y1."""
        for y in range(y0, y1):
            self.put(x, y, z, f'ladder[facing={facing}]')
        self.put(x, y1, z, trap(wood or self.look.wood, facing, True, False))

    def boxroom(self, cells, y):
        """What a family keeps in its attic, one piece to a cell."""
        for (x, z), what in zip(cells, ('barrel[facing=up]', 'barrel[facing=east]', 'bookshelf', 'decorated_pot[facing=south]', 'crafting_table', 'white_wool')):
            self.put(x, y, z, what)

    def knit(self):
        """Joins up a thin curved shape whose blocks only touch at edges: a block of the same goes between."""
        solid = lambda c: c not in AIR and base(c) != 'air'
        near = [(1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)]
        inside = lambda x, y, z: 0 <= x < self.w and 0 <= y < self.h and 0 <= z < self.d
        while True:
            held, todo = set(), [(x, 0, z) for x in range(self.w) for z in range(self.d)]
            held.update(todo)
            while todo:
                x, y, z = todo.pop()
                for dx, dy, dz in near:
                    n = (x + dx, y + dy, z + dz)
                    if n not in held and inside(*n) and solid(self.get(*n)):
                        held.add(n); todo.append(n)
            loose = [(x, y, z) for y in range(1, self.h) for z in range(self.d) for x in range(self.w)
                     if (x, y, z) not in held and solid(self.get(x, y, z))]
            joins = [(x + a, y + b, z + c, self.get(x, y, z)) for x, y, z in loose for a, b, c in near
                     if inside(x + a, y + b, z + c) and any((x + a + d, y + b + e, z + c + f) in held for d, e, f in near)]
            if not joins:
                return
            x, y, z, what = joins[0]
            self.put(x, y, z, what)

    def loot(self, x, y, z, facing, table='town_home'):
        self.put(x, y, z, f'chest[facing={facing}] @loot:{table}')

    def sign(self, x, y, z, facing, sid, text, color='white', wood='dark_oak', glow=True):
        self.put(x, y, z, f'{wood}_wall_sign[facing={facing}] @sign:{sid}')
        self.signs[sid] = (text, color, glow)

    def kitchen(self, x0, x1, y, z, side='south'):
        """A run of kitchen along the wall on `side`, seen from inside: stove, sink, cupboards, shelves over."""
        f = BACK[side]
        for i, x in enumerate(range(x0, x1 + 1)):
            self.put(x, y, z, ('barrel[facing=up]', f'furnace[facing={f}]', 'cauldron', 'smooth_stone')[i % 4])
            if i % 4 in (0, 3):
                self.put(x, y + 2, z, trap(self.look.wood, f, True, False))

    def yard(self, cells, mat='stone_bricks'):
        for x, z in cells:
            self.put(x, 0, z, mat)

    def bush(self, x, z, kind='azalea', y=1):
        self.put(x, y, z, f'{kind}_leaves[persistent=true]' if kind in ('oak', 'spruce', 'birch', 'azalea', 'dark_oak', 'flowering_azalea') else kind)

    def tree(self, x, z, height=5, wood='oak', leaf=None):
        for yy in range(1, height + 1):
            self.put(x, yy, z, f'{wood}_log')
        for yy in range(height - 2, height + 2):
            r = {height - 2: 2.3, height - 1: 2.5, height: 1.8, height + 1: 1.1}[yy]
            for dx in range(-2, 3):
                for dz in range(-2, 3):
                    if dx * dx + dz * dz <= r * r and self.outside(x + dx, yy, z + dz):
                        self.put(x + dx, yy, z + dz, f'{leaf or wood}_leaves[persistent=true]')

    # ------------------------------------------------------------------------------------------------ finish
    def shapes(self):
        """Writes each stair the corner the game would give it (templates are placed as written)."""
        def at(x, y, z):
            if not (0 <= x < self.w and 0 <= y < self.h and 0 <= z < self.d):
                return 'air'
            c = self.get(x, y, z).split(' @')[0]
            return 'air' if c in AIR else c
        for y in range(self.h):
            for z in range(self.d):
                for x in range(self.w):
                    c = self.get(x, y, z)
                    if '_stairs[' in c and ' @' not in c and 'shape=' not in c:
                        shape = blueprint.stair_shape(at, x, y, z, blueprint.full_props(c))
                        if shape and shape != 'straight':
                            self.put(x, y, z, c[:-1] + f',shape={shape}]')

    def finish(self, group, name, notes):
        self.shapes()
        self.connect()
        for layer in self.cells:
            for row in layer:
                for c in row:
                    assert not any(f in base(c) for f in FORBIDDEN), f'{name}: {c} is worth mining'
        path = DATA / 'blueprints/town' / group / f'{name}.blueprint'
        path.parent.mkdir(parents=True, exist_ok=True)
        self.write(path, name, signs=self.signs, notes=['Generated by tools/generate-town-buildings.py; edit the generator, which also exports the NBT.', notes])
        out = DATA / 'structure/town' / group / f'{name}.nbt'
        bp, errors = blueprint.parse(path)
        assert not errors, errors
        blueprint.to_nbt(bp, out)
        return path


# ============================================================================================================== shops
def stock(g, trade, x0, x1, z0, z1):
    """What a shop sells, on its ground floor between x0..x1 and z0..z1: shelves west, an island where there is room, and
    the counter east with its keeper behind it, whose job block closes the far end. The wide post office has two islands."""
    cx, isle = (x0 + x1) // 2, x0 + 2 if x1 - x0 >= 6 else None
    west = range(z0 + 1, z1 + 1)
    counter = [(x1 - 1, z) for z in range(z0 + 3, z1)]
    g.keeper(x1, 1, z1 - 2, trade)
    if trade == 'grocer':
        for i, z in enumerate(west):
            g.put(x0, 1, z, ('barrel[facing=east]', 'hay_block', 'pumpkin', 'melon', 'barrel[facing=east]')[i % 5])
            g.put(x0, 3, z, trap('spruce', 'east', True, False))
            if i % 2 == 0:
                g.put(x0, 2, z, 'barrel[facing=east]' if i % 4 else 'potted_brown_mushroom')
        g.counter(counter, 1)
        g.put(x1 - 1, 2, z0 + 3, 'cake'); g.put(x1, 3, z1, 'barrel[facing=west]'); g.put(x1, 1, z1, 'composter[level=6]')
        for z, what in ((z0 + 3, 'melon'), (z0 + 4, 'composter[level=7]'), (z0 + 5, 'pumpkin')):
            g.put(isle, 1, z, what)
        g.put(isle, 2, z0 + 3, 'potted_red_tulip')
        g.put(cx, 1, z1, 'hay_block'); g.put(cx - 1, 1, z1, 'barrel[facing=up]'); g.put(cx - 1, 2, z1, 'pumpkin')
    elif trade == 'books':
        for z in west:
            g.box(x0, 1, z, x0, 3, z, 'bookshelf')
        g.box(x0 + 1, 1, z1, x1 - 2, 3, z1, 'bookshelf'); g.put(x1 - 2, 1, z1, 'dark_oak_stairs[facing=south]'); g.put(x1 - 2, 2, z1, '.'); g.put(x1 - 2, 3, z1, '.'); g.lamp(x1 - 2, 4, z1)
        g.box(x1, 1, z0 + 1, x1, 3, z0 + 1, 'bookshelf')
        g.counter(counter, 1, 'spruce_planks', 'spruce_planks')
        g.put(x1 - 1, 1, z0 + 3, 'lectern[facing=west]'); g.put(x1 - 1, 2, z1 - 1, 'candle[candles=2,lit=true]')
        g.box(x1, 1, z1, x1, 3, z1, 'bookshelf')
        g.box(cx - 1, 1, z0 + 3, cx, 1, z0 + 5, 'green_carpet')
        g.chair(cx - 1, 1, z1 - 1, 'south')
    elif trade == 'hardware':
        for i, z in enumerate(west):
            g.put(x0, 1, z, ('barrel[facing=east]', 'crafting_table', 'barrel[facing=east]', 'smooth_stone')[i % 4])
            g.put(x0, 2, z, 'barrel[facing=east]' if i % 2 else 'ladder[facing=east]')
            g.put(x0, 3, z, 'tripwire_hook[facing=east]' if i % 2 else 'ladder[facing=east]')
        g.counter(counter, 1, 'spruce_planks')
        g.put(x1, 1, z1, 'smithing_table'); g.put(x1 - 1, 2, z0 + 3, 'lantern[hanging=false]')
        for z, what in ((z0 + 3, 'stonecutter[facing=east]'), (z0 + 4, 'grindstone[face=floor,facing=north]'), (z0 + 5, 'oak_log[axis=x]')):
            g.put(isle, 1, z, what)
        g.put(cx, 1, z1, 'oak_log[axis=x]'); g.put(cx - 1, 1, z1, 'spruce_log[axis=x]'); g.put(cx - 1, 2, z1, 'birch_log[axis=x]')
    elif trade == 'pharmacy':
        jars = ('glass', 'flower_pot', 'light_blue_stained_glass', 'potted_allium', 'lime_stained_glass', 'flower_pot', 'potted_azure_bluet')
        for i, z in enumerate(west):
            g.put(x0, 1, z, 'smooth_stone'); g.put(x0, 2, z, jars[i % len(jars)])
            g.put(x0, 3, z, trap('birch', 'east', True, False))
        g.counter(counter, 1, 'white_concrete', 'white_concrete')
        g.put(x1 - 1, 2, z1 - 1, 'brewing_stand'); g.put(x1, 1, z1, 'smooth_stone'); g.put(x1, 2, z1, 'brewing_stand')
        g.pot(x1 - 1, 2, z0 + 3, 'azure_bluet')
        g.put(cx - 1, 1, z1, 'birch_planks'); g.put(cx - 1, 2, z1, 'white_candle[candles=3]'); g.put(cx, 1, z1, 'cauldron')
        g.box(cx - 1, 1, z0 + 3, cx, 1, z0 + 5, 'light_gray_carpet')
    elif trade == 'butcher':
        for i, z in enumerate(west):
            g.put(x0, 1, z, 'smooth_stone')
            g.put(x0, 3, z, 'tripwire_hook[facing=east]')
            if i % 2:
                g.put(x0, 2, z, 'red_candle[candles=2]')
        g.counter(counter, 1, 'white_concrete', 'smooth_stone')
        g.put(x1, 1, z1, 'smoker[facing=north]'); g.put(x1, 1, z0 + 2, '.')
        g.put(cx, 1, z1, 'barrel[facing=up]'); g.put(cx - 1, 1, z1, 'barrel[facing=up]'); g.put(cx - 1, 2, z1, 'barrel[facing=north]')
        g.box(cx - 1, 1, z0 + 3, cx, 1, z0 + 5, 'red_carpet')
    elif trade == 'tailor':
        low, high = ('red', 'blue', 'yellow', 'white', 'purple', 'cyan', 'gray'), ('orange', 'light_blue', 'green', 'pink', 'magenta', 'lime', 'brown')
        for i, z in enumerate(west):
            g.put(x0, 1, z, low[i % 7] + '_wool'); g.put(x0, 2, z, high[i % 7] + '_wool')
        g.counter(counter, 1, 'birch_planks', 'birch_planks')
        g.put(x1, 1, z1, 'loom[facing=north]'); g.put(x1 - 1, 2, z0 + 3, 'white_carpet'); g.put(x1 - 1, 2, z1 - 1, 'candle[lit=true]')
        g.box(cx - 1, 1, z0 + 3, cx, 1, z0 + 5, 'white_carpet')
        for x, c in ((x0 + 1, 'red'), (cx, 'light_blue')):      # coats hung along the back wall, over the bolts
            g.put(x, 1, z1, 'birch_planks'); g.put(x, 3, z1, f'{c}_wall_banner[facing=north]')
    elif trade == 'post':
        for i, z in enumerate(west):
            g.box(x0, 1, z, x0, 3, z, 'barrel[facing=east]')
        g.counter(counter, 1, 'dark_oak_planks', 'dark_oak_planks')
        for z in (z0 + 3, z0 + 4):                       # the grille, open where the clerk serves
            g.put(x1 - 1, 2, z, 'glass_pane')
        g.put(x1, 1, z1, 'cartography_table')
        for x in (isle, isle + 3):                               # writing desks, a chair to each
            g.put(x, 1, z0 + 4, 'dark_oak_planks'); g.put(x, 1, z0 + 5, 'dark_oak_planks'); g.put(x, 2, z0 + 4, 'candle[candles=2,lit=true]')
            g.chair(x + 1, 1, z0 + 4, 'east', 'dark_oak')
        g.put(cx, 1, z1, 'barrel[facing=up]'); g.put(cx - 1, 1, z1, 'barrel[facing=up]'); g.put(cx - 1, 2, z1, 'barrel[facing=up]')


def shop(g, trade, uppers, title, sub, top='cornice', roof=('fan', 'garden'), people=1):
    """A main-street building: a shop with a recessed door, a street door to the stairs, a flat on each floor above and
    the flat roof its stairs come out on. Rows: 0 awning and cornice, 1 the front wall, d - 1 the back wall."""
    l, w, d = g.look, g.w, g.d
    back, part = d - 1, d - 4
    roof_y = 5 + 4 * uppers
    # Ground: a strip of paving at the street, floorboards inside.
    g.box(0, 0, 0, w - 1, 0, 0, 'polished_andesite')
    g.shell(0, 1, w - 1, back, 0, 4)
    g.box(0, 0, 1, w - 1, 0, back, l.base)
    g.floor(1, 2, w - 2, back - 1, 0)
    for x in range(w):                         # a plinth course
        for z in (1, back):
            g.put(x, 1, z, l.base)
    # The front: stair door at x 1, a pier, then the shop with its door in the middle.
    x0, x1 = 3, w - 2
    cx = (x0 + x1) // 2
    for x in (0, 2, w - 1):
        g.box(x, 1, 1, x, 4, 1, l.corner)
    for x in range(x0, x1 + 1):
        g.put(x, 1, 1, f'{l.wood}_planks'); g.box(x, 2, 1, x, 3, 1, 'glass_pane'); g.put(x, 4, 1, f'{l.wood}_planks')
    for y in (1, 2, 3):
        g.put(cx, y, 1, '.')
    g.put(cx, 0, 1, 'polished_andesite')
    for x in (cx - 1, cx + 1):
        g.put(x, 1, 2, f'{l.wood}_planks'); g.box(x, 2, 2, x, 3, 2, 'glass_pane')
    g.door(cx, 1, 2, 'south'); g.put(cx, 3, 2, f'{l.wood}_planks'); g.box(cx - 1, 4, 2, cx + 1, 4, 2, f'{l.wood}_planks')
    g.door(1, 1, 1, 'south'); g.put(1, 3, 1, l.corner); g.put(1, 4, 1, l.corner)
    # Partitions: the stair hall, the back room.
    for z in range(2, 10):
        g.box(2, 1, z, 2, 4, z, l.plaster)
    g.box(1, 1, 9, 2, 4, 9, l.plaster)
    for x in range(1, w - 1):
        g.box(x, 1, part, x, 4, part, l.plaster)
    g.door(w - 3, 1, part, 'south'); g.door(w - 3, 1, back, 'south', hinge='right')
    stock(g, trade, x0, x1, 2, part - 1)
    for x in (cx - 1, cx + 1):                 # the cheeks of the recess stand where shelves might
        g.put(x, 1, 2, f'{l.wood}_planks')
    g.put(1, 1, back - 1, 'barrel[facing=up]'); g.put(2, 1, back - 1, 'barrel[facing=up]'); g.put(1, 2, back - 1, 'barrel[facing=east]')
    g.loot(4, 1, back - 1, 'north', 'town_shop')
    # Awning, sign band and its sign.
    for x in range(x0, x1 + 1):
        g.put(x, 4, 0, st(l.awning[(x - x0) % 2], 'south'))
    g.lamp(x0, 3, 0) if w < 10 else (g.lamp(x0, 3, 0), g.lamp(x1, 3, 0))
    # The floors above.
    for n in range(uppers):
        y = 5 + 4 * n
        g.shell(0, 1, w - 1, back, y, y + 3)
        g.floor(1, 2, w - 2, back - 1, y)
        if n == 0:
            g.box(0, 5, 1, w - 1, 5, 1, l.accent)
        else:
            g.box(0, y, 1, w - 1, y, 1, l.trim_block)
            for x in range(w):
                g.put(x, y, 0, slab(l.trim, True))
        bays = {11: [(2, 3), (5,), (7, 8)], 9: [(2, 3), (5, 6)], 13: [(2, 3), (6,), (9, 10)]}[w]
        for bay in bays:
            g.window([(x, 1) for x in bay], y + 2, sill=True, lintel=n == uppers - 1)
        for bay in bays:
            g.window([(x, back) for x in bay], y + 2, side='south', sill=False)
        g.window([(w - 1, 5)], y + 2, side='east', sill=False); g.window([(w - 1, back - 2)], y + 2, side='east', sill=False)
        g.window([(0, 5)], y + 2, side='west', sill=False); g.window([(0, back - 2)], y + 2, side='west', sill=False)
        # A bedroom behind, a living room with a kitchen in front.
        for x in range(2, w - 1):
            g.box(x, y + 1, part, x, y + 3, part, l.plaster)
        g.box(1, y + 1, part, 1, y + 3, part, l.plaster)
        g.door(3, y + 1, part, 'south')
        g.bed(w - 3, y + 1, back - 2, 'south')
        g.bed(w - 5, y + 1, back - 2, 'south', 'white')
        g.put(w - 4, y + 1, back - 1, 'barrel[facing=up]'); g.put(w - 4, y + 2, back - 1, 'candle[lit=true]')
        g.kitchen(w - 5, w - 2, y + 1, part - 1)
        g.box(w - 5, y + 1, 3, w - 3, y + 1, 4, f'{l.bed}_carpet')
        g.chair(w - 4, y + 1, 5, 'south'); g.chair(w - 3, y + 1, 5, 'south')
        g.put(w - 2, y + 1, 2, 'bookshelf'); g.pot(w - 2, y + 2, 2, 'oxeye_daisy')
        if n % 2 == 0:
            g.loot(4, y + 1, 2, 'south')
    g.flat_roof(0, 1, w - 1, back, roof_y)
    # Stairs, one flight over another along the west wall, up to the hut on the roof.
    g.flight(1, 3, 0, 5, fill='spruce_planks')
    g.box(1, 1, 8, 1, 4, 8, 'spruce_planks')   # nor is there a dark cupboard behind them
    for n in range(uppers):
        g.flight(1, 3, 5 + 4 * n, 4)
        y = 5 + 4 * n
        for z in range(3, 8):                  # a rail beside the well, but where people step off and on
            if z not in (7,) and g.get(2, y + 1, z) == '.':
                g.put(2, y + 1, z, f'{l.wood}_fence') if 4 <= z <= 6 else None
    g.hut(1, 2, 7, roof_y, 7)
    g.lamp(1, 4, 2); g.put(1, roof_y + 3, 7, '.')
    for y in [4] + [5 + 4 * n + 3 for n in range(uppers)]:
        g.lamp(cx + 1, y, 5)
        g.lamp(5, y, part + 1)
    for n in range(min(uppers, people - 1)):
        g.person(5, 6 + 4 * n, 6)
    # The top of the front: a plain cornice, a stepped gable or a raised centre with the year.
    mid = w // 2
    if top == 'step':
        for i, half in enumerate((3, 1)):
            for x in range(mid - half, mid + half + 1):
                g.wall(x, roof_y + 2 + i, 1)
                g.put(x, roof_y + 3 + i, 1, slab(l.trim))
    elif top == 'crest':
        for x in range(mid - 2, mid + 3):
            g.put(x, roof_y + 2, 1, l.trim_block)
            g.put(x, roof_y + 3, 1, slab(l.trim))
        g.put(mid, roof_y + 3, 1, l.trim_block); g.put(mid, roof_y + 4, 1, slab(l.trim))
    spots = [(4, 9), (w - 4, 3), (w - 4, 9)]
    for kind, (x, z) in zip(roof, spots):
        g.roof_kit(min(x, w - 4), z, roof_y + 1, kind)
    g.sign(cx, 5, 0, 'north', 'name', f'{title}|{sub}' if sub else title)
    return g


# ============================================================================================================= houses
def porch_house(g, kids=True):
    """A two-storey timber house, its gable to the street, a deep front porch, a yard behind. 11 x 16."""
    l = g.look
    x0, x1, z0, z1 = 1, 9, 4, 12
    g.box(x0, 0, 2, x1, 0, z1, l.base)
    g.box(x0, 0, 2, x1, 0, 3, 'spruce_planks')
    g.shell(x0, z0, x1, z1, 1, 8)
    g.floor(x0 + 1, z0 + 1, x1 - 1, z1 - 1, 0)
    for x in range(x0, x1 + 1):
        g.put(x, 4, z0, l.trim_block); g.put(x, 4, z1, l.trim_block)
    for z in range(z0, z1 + 1):
        g.put(x0, 4, z, l.trim_block); g.put(x1, 4, z, l.trim_block)
    g.floor(x0 + 1, z0 + 1, x1 - 1, z1 - 1, 4)
    # The porch: posts, rail, a sloping roof, a chair and a light.
    for x in (1, 3, 7, 9):
        g.box(x, 1, 2, x, 3, 2, f'stripped_{l.wood}_log' if x in (1, 9) else f'{l.wood}_fence')
    for x in (2, 8):
        g.put(x, 1, 2, f'{l.wood}_fence')
    for x in range(0, 11):
        g.put(x, 4, 2, st(l.roof, 'south')); g.put(x, 4, 3, f'{l.wood}_planks'); g.put(x, 5, 3, slab(l.roof))
    g.put(1, 1, 3, f'{l.wood}_fence'); g.put(9, 1, 3, f'{l.wood}_fence')
    g.chair(8, 1, 3, 'south'); g.pot(2, 1, 3, 'fern'); g.lamp(4, 3, 3)
    g.yard([(5, 0), (5, 1)], 'stone_bricks'); g.put(4, 1, 1, 'azalea_leaves[persistent=true]'); g.put(6, 1, 1, 'azalea_leaves[persistent=true]')
    g.put(2, 1, 1, 'rose_bush[half=lower]') ; g.put(2, 2, 1, 'rose_bush[half=upper]')
    g.put(2, 0, 1, 'grass_block'); g.put(8, 0, 1, 'grass_block'); g.put(8, 1, 1, 'peony[half=lower]'); g.put(8, 2, 1, 'peony[half=upper]')
    # Doors and windows.
    g.door(5, 1, z0, 'south'); g.door(7, 1, z1, 'north')
    g.window([(3, z0)], 2, sill=False); g.window([(7, z0)], 2, sill=False)
    for x in (3, 7):
        g.window([(x, z0)], 6, shutters=l.wood)
        g.window([(x, z1)], 6, side='south', shutters=l.wood)
    g.window([(4, z1)], 2, side='south')
    for z in (6, 10):
        g.window([(x1, z)], 2, side='east', shutters=l.wood); g.window([(x1, z)], 6, side='east', shutters=l.wood)
    g.window([(x0, 10)], 2, side='west', shutters=l.wood); g.window([(x0, 10)], 6, side='west', shutters=l.wood)
    # Downstairs: a living room at the front, the kitchen behind, stairs along the west wall.
    g.flight(2, 6, 0, 4, fill='spruce_planks')
    g.box(6, 1, 6, 7, 1, 7, f'{l.bed}_carpet'); g.chair(8, 1, 6, 'east'); g.chair(8, 1, 7, 'east')
    g.put(8, 1, 5, 'bookshelf'); g.pot(8, 2, 5, 'dandelion')
    g.kitchen(3, 5, 1, z1 - 1); g.put(6, 1, z1 - 1, '.')
    g.table(5, 1, 9); g.chair(4, 1, 9, 'west'); g.chair(6, 1, 9, 'east')
    g.lamp(5, 3, 7); g.lamp(8, 3, 10)
    # Upstairs: a landing, the big bedroom at the front, a small one behind.
    for x in range(4, x1):
        g.box(x, 5, 8, x, 7, 8, l.plaster)
    g.door(4, 5, 8, 'south')
    g.bed(7, 5, 6, 'north'); g.bed(6, 5, 6, 'north'); g.put(8, 5, 5, 'barrel[facing=up]'); g.put(8, 6, 5, 'candle[lit=true]')
    g.box(4, 5, 6, 4, 5, 7, f'{l.bed}_carpet')
    if kids:
        g.bed(7, 5, 10, 'south', 'light_blue')
    g.loot(5, 5, 11, 'north'); g.put(8, 5, 11, 'bookshelf')
    g.lamp(6, 7, 7); g.lamp(5, 7, 10)
    # The roof: a gable to the street with a round-topped attic window.
    g.gable_z(0, 10, 3, 13, 8, z0, z1)
    g.floor(x0 + 1, z0 + 1, x1 - 1, z1 - 1, 8, f'{l.wood}_planks')
    g.window([(5, z0)], 10, h=2, sill=True)
    g.window([(5, z1)], 10, h=1, side='south', sill=False)
    g.hatch(4, 5, 8, z1 - 1, 'north'); g.lamp(5, 12, 8)
    g.boxroom([(3, 5), (3, 6), (7, 5), (7, 8), (3, 9)], 9); g.box(5, 9, 6, 5, 9, 8, f'{l.bed}_carpet')
    # The yard behind: a fence, a tree or a line of washing.
    for x in range(0, 11):
        g.put(x, 1, 15, 'oak_fence')
    for z in (13, 14):
        g.put(0, 1, z, 'oak_fence'); g.put(10, 1, z, 'oak_fence')
    g.person(6, 1, 7)
    return g


def bungalow(g):
    """A low brick bungalow under a wide roof, its porch cut into one corner. 13 x 14."""
    l = g.look
    x0, x1, z0, z1 = 1, 11, 3, 11
    g.shell(x0, z0, x1, z1, 0, 4)
    g.box(x0, 0, z0, x1, 0, z1, l.base)
    g.floor(x0 + 1, z0 + 1, x1 - 1, z1 - 1, 0)
    # The porch corner, north-east: three columns wide, three deep.
    g.box(8, 1, z0, x1, 4, z0 + 2, '.'); g.box(8, 0, z0, x1, 0, z0 + 2, 'polished_andesite')
    for z in range(z0, z0 + 4):
        g.wall(7, 1, z); g.wall(7, 2, z); g.wall(7, 3, z); g.wall(7, 4, z)
    for x in range(7, x1 + 1):
        for y in range(1, 5):
            g.wall(x, y, z0 + 3)
    g.box(x1, 1, z0, x1, 1, z0, l.base); g.box(x1, 2, z0, x1, 4, z0, f'stripped_{l.wood}_log')
    g.box(8, 4, z0, x1 - 1, 4, z0, f'{l.wood}_planks'); g.box(x1, 4, z0 + 1, x1, 4, z0 + 2, f'{l.wood}_planks')
    g.put(x1, 1, z0 + 1, f'{l.wood}_fence'); g.put(x1, 1, z0 + 2, f'{l.wood}_fence')
    g.door(7, 1, z0 + 1, 'west'); g.window([(9, z0 + 3)], 2, sill=False); g.chair(10, 1, z0 + 2, 'south')
    g.yard([(9, 0), (9, 1), (9, 2)], 'stone_bricks')
    # Windows: a wide one to the street, one a room elsewhere.
    g.window([(3, z0), (4, z0), (5, z0)], 2, lintel=False)
    g.put(3, 1, z0 - 1, 'flowering_azalea_leaves[persistent=true]'); g.put(4, 1, z0 - 1, 'azalea_leaves[persistent=true]'); g.put(5, 1, z0 - 1, 'flowering_azalea_leaves[persistent=true]')
    g.window([(x0, 5)], 2, side='west', shutters=l.wood); g.window([(x0, 9)], 2, side='west', shutters=l.wood)
    g.window([(x1, 9)], 2, side='east', shutters=l.wood)
    g.window([(3, z1), (4, z1)], 2, side='south'); g.window([(9, z1)], 2, side='south')
    g.door(6, 1, z1, 'north')
    # Rooms: living room west, kitchen and table in the middle, bedroom east.
    for z in range(z0 + 4, z1):
        g.box(8, 1, z, 8, 4, z, l.plaster)
    g.door(8, 1, z1 - 3, 'east')
    g.bed(10, 1, 9, 'south'); g.bed(9, 1, 9, 'south'); g.put(10, 1, 7, 'barrel[facing=up]'); g.put(10, 2, 7, 'candle[lit=true]')
    g.box(3, 1, 5, 5, 1, 6, f'{l.bed}_carpet'); g.chair(2, 1, 5, 'west'); g.chair(2, 1, 6, 'west'); g.put(2, 1, 4, 'bookshelf')
    g.kitchen(2, 5, 1, z1 - 1); g.table(4, 1, 8); g.chair(3, 1, 8, 'west'); g.chair(5, 1, 8, 'east')
    g.loot(9, 1, 7, 'south')
    # Ceiling, lamps, and a hipped roof over the lot.
    g.box(x0 + 1, 4, z0 + 1, 6, 4, z1 - 1, f'{l.wood}_planks'); g.box(7, 4, z0 + 4, x1 - 1, 4, z1 - 1, f'{l.wood}_planks')
    g.lamp(4, 3, 7); g.lamp(9, 3, 8)
    top = g.hip(0, z0 - 1, 12, z1 + 1, 5)
    for x in range(8, x1):
        for z in range(z0 + 1, z0 + 3):
            g.put(x, 4, z, f'{l.wood}_planks')
    g.lamp(9, 3, z0 + 1)
    g.hatch(7, 1, 4, z1 - 1, 'west'); g.lamp(6, 9, 7)
    g.boxroom([(3, 6), (3, 7), (9, 6), (9, 8), (4, 5)], 5); g.box(5, 5, 7, 7, 5, 8, f'{l.bed}_carpet')
    g.chimney(3, 9, 5, 9)
    for x in range(0, 13):
        g.put(x, 1, 13, 'oak_fence')
    g.person(5, 1, 7)
    return g


def rowhouse(g, bay=True):
    """A brownstone: a stoop up to the door, three storeys on seven blocks of street, a cornice. 7 x 14."""
    l = g.look
    z0, z1, roof_y = 2, 12, 13
    g.box(0, 0, z0, 6, 0, z1, l.base)
    g.shell(0, z0, 6, z1, 1, 12, corner=False)
    for x in range(7):
        g.put(x, 1, z0, l.base); g.put(x, 1, z1, l.base)
    for y in (1, 5, 9):
        g.floor(1, z0 + 1, 5, z1 - 1, y)
        if y > 1:
            for x in range(7):
                g.put(x, y, z0, l.trim_block); g.put(x, y, z0 - 1, slab(l.trim, True))
    # The stoop at x 5: two steps and a landing, iron rail, a lantern by the door.
    g.put(5, 1, 1, l.base); g.put(5, 1, 0, st(l.trim, 'south')); g.put(5, 0, 0, l.base); g.put(5, 0, 1, l.base)
    g.put(6, 1, 1, l.base); g.put(6, 2, 1, 'iron_bars'); g.put(4, 1, 1, l.base); g.put(4, 2, 1, 'iron_bars')
    g.put(6, 1, 0, f'{l.trim}_wall' if l.trim in ('stone_brick', 'granite', 'mud_brick', 'andesite') else 'andesite_wall')
    g.door(5, 2, z0, 'south'); g.put(5, 4, z0, l.trim_block); g.put(5, 4, 1, slab(l.trim))
    g.put(0, 0, 1, 'grass_block'); g.put(1, 0, 1, 'grass_block'); g.put(2, 0, 1, 'grass_block'); g.put(3, 0, 1, 'grass_block')
    for x, k in ((0, 'azalea'), (1, 'flowering_azalea'), (2, 'azalea'), (3, 'azalea')):
        g.bush(x, 1, k)
    # Windows: two a floor; the middle floor's in a shallow bay with a sill and a hood.
    for y in (3, 7, 11):
        cells = [(1, z0), (2, z0)] if y == 3 else [(1, z0), (2, z0)]
        g.window(cells, y, lintel=y != 3)
        if y != 3:
            g.window([(4, z0)], y, lintel=True)
        g.window([(2, z1)], y, side='south', sill=False); g.window([(4, z1)], y, side='south', sill=False)
    g.flat_roof(0, z0, 6, z1, roof_y)
    g.put(0, roof_y - 1, z0 - 1, st(l.trim, 'south', True)); g.put(6, roof_y - 1, z0 - 1, st(l.trim, 'south', True))
    # Stairs along the east wall, from the back toward the street, up through every floor to the roof.
    for y in (1, 5, 9):
        g.flight(5, 9, y, 4, south=False, fill='spruce_planks' if y == 1 else None)
    # The hut over them.
    for z in range(4, 11):
        for x in (4, 5, 6):
            edge = x != 5 or z in (4, 10)
            for y in range(roof_y + 1, roof_y + 4):
                if edge:
                    g.wall(x, y, z)
                elif g.get(x, y, z) == '_':
                    g.put(x, y, z, '.')
            g.put(x, roof_y + 4, z, slab(l.roof))
    g.door(4, roof_y + 1, 5, 'west')
    # Floors: kitchen and table; sitting room; two bedrooms.
    g.kitchen(1, 3, 2, z1 - 1); g.table(2, 2, 8); g.chair(1, 2, 8, 'west'); g.chair(3, 2, 8, 'east')
    g.box(2, 2, 4, 3, 2, 5, f'{l.bed}_carpet'); g.put(1, 2, 4, 'bookshelf'); g.chair(1, 2, 5, 'west')
    g.put(1, 6, z1 - 1, 'bookshelf'); g.put(2, 6, z1 - 1, 'bookshelf'); g.chair(1, 6, 5, 'west'); g.chair(1, 6, 6, 'west')
    g.box(2, 6, 5, 3, 6, 6, f'{l.bed}_carpet'); g.loot(3, 6, z1 - 1, 'north')
    for x in (1, 2, 3):
        g.box(x, 10, 7, x, 12, 7, l.plaster)
    g.bed(1, 10, 4, 'north'); g.bed(2, 10, 4, 'north'); g.bed(1, 10, 10, 'south', 'light_blue')
    g.put(3, 10, 3, 'barrel[facing=up]'); g.put(3, 11, 3, 'candle[lit=true]')
    for y in (4, 8, 12):
        g.lamp(3, y, 6); g.lamp(3, y, 9)
    g.roof_kit(1, 8, roof_y + 1, 'garden')
    for x in range(7):
        g.put(x, 1, 13, 'spruce_fence')
    g.person(3, 2, 6)
    return g


def foursquare(g):
    """A big square family house: brick below, siding above, a porch across the front, a hipped roof. 13 x 16."""
    l = g.look
    x0, x1, z0, z1 = 1, 11, 4, 13
    g.box(x0, 0, 2, x1, 0, z1, l.base); g.box(x0, 0, 2, x1, 0, 3, 'polished_andesite')
    g.shell(x0, z0, x1, z1, 1, 8)
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                g.put(x, 1, z, l.base); g.put(x, 4, z, l.trim_block)
                for y in (5, 6, 7, 8):
                    corner = x in (x0, x1) and z in (z0, z1)
                    g.put(x, y, z, f'stripped_{l.wood}_log' if corner else 'white_terracotta')
    for y in (0, 4):
        g.floor(x0 + 1, z0 + 1, x1 - 1, z1 - 1, y)
    # Porch.
    for x in (1, 4, 8, 11):
        g.put(x, 1, 2, l.base); g.box(x, 2, 2, x, 3, 2, f'{l.wood}_fence')
    for x in (2, 3, 9, 10):
        g.put(x, 1, 2, f'{l.trim}_wall' if l.trim in ('stone_brick', 'granite', 'mud_brick', 'andesite') else 'stone_brick_wall')
    for x in range(0, 13):
        g.put(x, 4, 2, st(l.roof, 'south')); g.put(x, 4, 3, f'{l.wood}_planks'); g.put(x, 5, 3, slab(l.roof))
    g.chair(3, 1, 3, 'south'); g.chair(2, 1, 3, 'south'); g.pot(10, 1, 3, 'azalea_bush'); g.lamp(5, 3, 3); g.lamp(8, 3, 3)
    g.yard([(6, 0), (6, 1)], 'stone_bricks')
    for x in (2, 3, 9, 10):
        g.bush(x, 1, 'flowering_azalea' if x % 2 else 'azalea')
    g.door(6, 1, z0, 'south'); g.door(9, 1, z1, 'north')
    for x in (3, 9):
        g.window([(x, z0), (x + (1 if x == 3 else -1), z0)], 2, sill=False)
        g.window([(x, z0)], 6, shutters=l.wood); g.window([(x, z1)], 6, side='south', shutters=l.wood)
    g.window([(6, z0)], 6); g.window([(4, z1), (5, z1)], 2, side='south')
    for z in (7, 11):
        for y in (2, 6):
            g.window([(x1, z)], y, side='east', shutters=l.wood)
            if z == 11 or y == 6:
                g.window([(x0, z)], y, side='west', shutters=l.wood)
    # Ground floor: hall with the stairs, living room, dining, kitchen.
    g.flight(2, 6, 0, 4, fill='spruce_planks')
    for x in range(5, x1):
        g.box(x, 1, 9, x, 3, 9, l.plaster)
    for x in (7, 8):
        g.box(x, 1, 9, x, 2, 9, '.')
    g.box(7, 1, 6, 9, 1, 7, f'{l.bed}_carpet'); g.chair(10, 1, 6, 'east'); g.chair(10, 1, 7, 'east'); g.chair(8, 1, 8, 'south')
    g.put(10, 1, 5, 'bookshelf'); g.put(10, 2, 5, 'bookshelf'); g.put(10, 1, 8, 'jukebox')
    g.kitchen(2, 6, 1, z1 - 1); g.table(6, 1, 10); g.chair(5, 1, 10, 'west'); g.chair(7, 1, 10, 'east')
    g.lamp(7, 3, 7); g.lamp(8, 3, 11); g.lamp(4, 3, 11)
    # Upstairs: three bedrooms off a landing.
    for z in range(z0 + 1, z1):
        g.box(6, 5, z, 6, 7, z, l.plaster)
    for x in range(7, x1):
        g.box(x, 5, 9, x, 7, 9, l.plaster)
    g.door(6, 5, 7, 'east'); g.door(6, 5, 11, 'east'); g.window([(6, z0)], 6)
    g.bed(9, 5, 6, 'north'); g.bed(8, 5, 6, 'north'); g.put(10, 5, 5, 'barrel[facing=up]'); g.put(10, 6, 5, 'candle[lit=true]')
    g.bed(9, 5, 11, 'south', 'light_blue')
    g.loot(10, 5, 12, 'west'); g.bed(4, 5, 11, 'south', 'white'); g.put(2, 5, 12, 'bookshelf'); g.put(5, 5, 12, 'crafting_table')
    g.lamp(8, 7, 7); g.lamp(8, 7, 11); g.lamp(4, 7, 9)
    g.floor(x0 + 1, z0 + 1, x1 - 1, z1 - 1, 8, f'{l.wood}_planks')
    g.hip(0, z0 - 1, 12, z1 + 1, 9)
    g.hatch(5, 5, 8, 9, 'west'); g.lamp(6, 13, 8)
    g.boxroom([(3, 6), (3, 7), (9, 6), (8, 11), (9, 11), (3, 11)], 9); g.box(5, 9, 7, 7, 9, 8, f'{l.bed}_carpet')
    g.chimney(10, 8, 9, 14)
    for x in range(13):
        g.put(x, 1, 15, 'oak_fence')
    g.person(8, 1, 7); g.person(4, 5, 7)
    return g


def walkup(g):
    """Brick flats, three floors, two flats to a floor off one stair, a stepped front. 15 x 14."""
    l = g.look
    z0, z1, roof_y = 1, 12, 13
    g.box(0, 0, 0, 14, 0, 0, 'polished_andesite')
    g.box(0, 0, z0, 14, 0, z1, l.base)
    g.shell(0, z0, 14, z1, 1, 12)
    for x in range(15):
        g.put(x, 1, z0, l.base); g.put(x, 1, z1, l.base)
    for y in (0, 4 + 1, 9):
        g.floor(1, z0 + 1, 13, z1 - 1, y)
        if y:
            for x in range(15):
                g.put(x, y, z0, l.trim_block); g.put(x, y, 0, slab(l.trim, True))
    # The way in: a deep brick arch, a lantern each side.
    g.door(7, 1, z0, 'south'); g.put(7, 3, z0, 'glass_pane'); g.put(6, 4, z0, l.trim_block); g.put(7, 4, z0, l.trim_block); g.put(8, 4, z0, l.trim_block)
    for x in (6, 8):
        g.box(x, 1, z0, x, 3, z0, l.corner)
    for x in (6, 7, 8):
        g.put(x, 4, 0, st(l.trim, 'south'))
    for y in (2, 7, 11):
        for bay in ((2, 3), (11, 12)):
            g.window([(x, z0) for x in bay], y, lintel=y == 11)
            g.window([(x, z1) for x in bay], y, side='south', sill=False)
        for x in ((5, 9) if y > 2 else ()):
            g.window([(x, z0)], y, lintel=y == 11)
        for z in (4, 9):
            g.window([(0, z)], y, side='west', sill=False); g.window([(14, z)], y, side='east', sill=False)
        if y > 2:
            g.window([(7, z0)], y, lintel=y == 11)
    g.flat_roof(0, z0, 14, z1, roof_y)
    for x in range(5, 10):
        g.wall(x, roof_y + 2, z0); g.put(x, roof_y + 3, z0, slab(l.trim))
    g.put(7, roof_y + 3, z0, l.trim_block); g.put(7, roof_y + 4, z0, slab(l.trim))
    # The stair hall runs through the middle, x 6..8, its flights one over another.
    for y0, y1 in ((1, 4), (6, 8), (10, 12)):
        for z in range(z0 + 1, z1):
            for x in (5, 9):
                g.box(x, y0, z, x, y1, z, l.plaster)
    g.flight(6, 4, 0, 5, fill='spruce_planks')
    g.flight(6, 4, 5, 4); g.flight(6, 4, 9, 4)
    for z in range(3, 11):
        for x in (5, 6, 7):
            inside = x == 6 and 4 <= z <= 9
            for y in range(roof_y + 1, roof_y + 4):
                if not inside:
                    g.wall(x, y, z)
                elif g.get(x, y, z) == '_':
                    g.put(x, y, z, '.')
            g.put(x, roof_y + 4, z, slab(l.roof))
    g.door(7, roof_y + 1, 9, 'east')
    # Two flats a floor: kitchen at the back wall, a bed, a table by the window.
    for n, y in enumerate((1, 6, 10)):
        for side in (0, 1):
            ax, bx = (1, 4) if side == 0 else (10, 13)
            outer, inner = (ax, bx) if side == 0 else (bx, ax)
            wall = 5 if side == 0 else 9
            g.door(wall, y, 10 if n == 0 else 10, 'west' if side == 0 else 'east')
            g.put(outer, y, z1 - 1, 'barrel[facing=up]'); g.put(outer, y, z1 - 2, f'furnace[facing={"east" if side == 0 else "west"}]')
            g.put(outer, y, z1 - 3, 'cauldron')
            g.bed(outer, y, 3, 'north', ('red', 'blue', 'green', 'yellow', 'cyan', 'orange')[n * 2 + side])
            g.put(inner, y, 2, 'bookshelf'); g.pot(inner, y + 1, 2, ('fern', 'poppy', 'cornflower')[n])
            g.table(outer, y, 6); g.chair(outer, y, 5, 'north') if n else g.chair(outer, y, 7, 'south')
            g.box(min(outer, inner) + 1, y, 7, min(outer, inner) + 2, y, 8, ('red', 'blue', 'green')[n] + '_carpet')
            g.lamp(outer + (1 if side == 0 else -1), y + (3 if n == 0 else 2), 6)
            if n < 2 and side == n:
                g.person(outer + (2 if side == 0 else -2), y, 6)
        g.lamp(7, y + (3 if n == 0 else 2), 3); g.lamp(7, y + (3 if n == 0 else 2), 10)
    g.loot(4, 6, 11, 'north'); g.loot(10, 10, 11, 'north')
    g.roof_kit(10, 4, roof_y + 1, 'butt'); g.roof_kit(1, 9, roof_y + 1, 'fan')
    g.sign(8, 2, 0, 'north', 'name', 'THE|LINDEN|FLATS 1 - 6')
    for x in (2, 3, 11, 12):
        g.put(x, 0, 0, 'grass_block'); g.bush(x, 0, 'azalea' if x % 2 else 'flowering_azalea')
    for x in range(15):
        g.put(x, 1, 13, 'spruce_fence')
    return g


def hotel(g):
    """The tallest thing on main street: a lobby with a dining room, three floors of rooms, a lit sign on the roof. 17 x 17."""
    l = g.look
    z0, z1, uppers = 1, 15, 3
    roof_y = 5 + 4 * uppers
    g.box(0, 0, 0, 16, 0, 0, 'polished_andesite'); g.box(0, 0, z0, 16, 0, z1, l.base)
    g.shell(0, z0, 16, z1, 1, roof_y - 1)
    g.floor(1, z0 + 1, 15, z1 - 1, 0, 'polished_diorite')
    for x in range(1, 16):
        for z in range(z0 + 1, z1):
            if (x + z) % 2:
                g.put(x, 0, z, 'polished_deepslate')
    for x in range(17):
        g.put(x, 1, z0, l.base); g.put(x, 1, z1, l.base); g.put(x, 5, z0, l.accent)
    # The front: double doors under a canopy on posts, tall lobby windows.
    g.door(8, 1, z0, 'south', hinge='left'); g.put(8, 3, z0, 'glass_pane')
    for x in (7, 9):
        g.box(x, 1, z0, x, 4, z0, l.corner)
    for bay in ((2, 3, 4), (12, 13, 14)):
        g.window([(x, z0) for x in bay], 2, h=3)
    for x in range(6, 11):
        g.put(x, 4, 0, st(l.awning[x % 2], 'south'))
    g.lamp(6, 3, 0); g.lamp(10, 3, 0)
    for n in range(uppers):
        y = 5 + 4 * n
        g.floor(1, z0 + 1, 15, z1 - 1, y)
        for x in range(17):
            if n:
                g.put(x, y, z0, l.trim_block)
            g.put(x, y, 0, slab(l.trim, True))
        for bay in ((2, 3), (5,), (8,), (11,), (13, 14)):
            g.window([(x, z0) for x in bay], y + 2, lintel=n == uppers - 1)
        for bay in ((3,), (6,), (10,), (13,)):
            g.window([(x, z1) for x in bay], y + 2, side='south', sill=False)
        for z in (4, 12):
            g.window([(0, z)], y + 2, side='west', sill=False); g.window([(16, z)], y + 2, side='east', sill=False)
        # A corridor across the middle (z 7..9); two rooms to the street, two to the yard; the stairs west.
        for x in range(1, 16):
            g.box(x, y + 1, 6, x, y + 3, 6, l.plaster); g.box(x, y + 1, 10, x, y + 3, 10, l.plaster)
        for z in list(range(2, 6)) + list(range(11, 15)):
            g.box(8, y + 1, z, 8, y + 3, z, l.plaster)
        g.wall(8, y + 2, z0); g.wall(8, y + 3, z0)
        for k, (dx, dz, bx, bz, face) in enumerate(((7, 6, 2, 3, 'north'), (11, 6, 14, 3, 'north'), (5, 10, 2, 13, 'south'), (11, 10, 14, 13, 'south'))):
            g.door(dx, y + 1, dz, 'north' if dz == 6 else 'south')
            c = ('red', 'blue', 'green', 'purple')[(k + n) % 4]
            g.bed(bx, y + 1, bz, face, c)
            g.put(bx + (1 if bx < 8 else -1), y + 1, bz + (-1 if face == 'north' else 1), 'barrel[facing=up]')
            g.put(bx + (1 if bx < 8 else -1), y + 2, bz + (-1 if face == 'north' else 1), 'candle[lit=true]')
            g.put(bx + (3 if bx < 8 else -3), y + 1, bz, f'{c}_carpet'); g.put(bx + (4 if bx < 8 else -4), y + 1, bz, f'{c}_carpet')
            g.lamp(bx + (3 if bx < 8 else -3), y + 3, bz + (1 if face == 'north' else -1))
        g.box(8, y + 1, 7, 15, y + 1, 9, '.')
        for x in range(8, 16):
            g.put(x, y + 1, 8, 'red_carpet')
        g.lamp(10, y + 3, 8); g.lamp(14, y + 3, 8)
    g.flat_roof(0, z0, 16, z1, roof_y)
    # The lobby: a desk facing the door, chairs, a dining room east, a kitchen behind.
    for z in range(z0 + 1, z1):
        g.box(11, 1, z, 11, 4, z, l.plaster) if z not in (4, 5) else g.box(11, 4, z, 11, 4, z, l.plaster)
    for x in range(1, 16):
        g.box(x, 1, 11, x, 4, 11, l.plaster)
    g.door(9, 1, 11, 'south'); g.door(13, 1, 11, 'south'); g.door(9, 1, z1, 'north')
    g.counter([(x, 9) for x in range(6, 10)], 1, f'{l.wood}_planks', f'{l.wood}_planks'); g.put(7, 2, 9, 'potted_fern')
    g.box(7, 1, 3, 9, 1, 7, 'red_carpet')
    g.chair(2, 1, 3, 'west'); g.chair(2, 1, 4, 'west'); g.table(3, 1, 2) ; g.put(5, 1, 2, 'bookshelf'); g.put(5, 2, 2, 'bookshelf')
    for z in (3, 7):
        g.table(13, 1, z); g.chair(12, 1, z, 'west'); g.chair(14, 1, z, 'east')
    g.kitchen(2, 6, 1, z1 - 1); g.kitchen(12, 15, 1, z1 - 1); g.put(15, 1, 12, 'smoker[facing=west]')
    g.loot(1, 1, 12, 'east', 'town_shop')
    g.lamp(8, 4, 4); g.lamp(3, 4, 5); g.lamp(13, 4, 5); g.lamp(8, 4, 13); g.lamp(13, 4, 13); g.lamp(4, 4, 13)
    # Stairs west of the corridor: east to west against the corridor's wall, one over another, a rail on the open side.
    g.flight_x(6, 7, 0, 5, east=False, fill='polished_deepslate')
    for n in range(uppers):
        g.flight_x(6, 7, 5 + 4 * n, 4, east=False)
    for n in range(uppers + 1):
        for x in range(3, 7):
            g.put(x, 6 + 4 * n, 8, f'{l.wood}_fence')
    for z in (6, 7, 8, 9, 10):
        for x in range(0, 9):
            inside = 1 <= x <= 7 and z in (7, 8, 9)
            for y in range(roof_y + 1, roof_y + 4):
                if not inside:
                    g.wall(x, y, z)
                elif g.get(x, y, z) in ('_',):
                    g.put(x, y, z, '.')
            g.put(x, roof_y + 4, z, slab(l.roof))
    g.door(8, roof_y + 1, 7, 'east')
    # Its name in lit letters on the roof, standing on a rail: read from the north, so the first letter is the west one's
    # mirror image, at the east end.
    letters = (('101', '101', '111', '101', '101'), ('111', '101', '101', '101', '111'), ('111', '010', '010', '010', '010'),
               ('11', '10', '11', '10', '11'), ('10', '10', '10', '10', '11'))
    x = 16
    for glyph in letters:
        for col in range(len(glyph[0])):
            for r in range(5):
                if glyph[r][col] == '1':
                    g.put(x, roof_y + 7 - r, 3, 'ochre_froglight')
            x -= 1
        x -= 1
    for x in range(17):
        g.put(x, roof_y + 2, 3, 'dark_oak_log[axis=x]')
    for x in (2, 6, 10, 14):
        g.put(x, roof_y + 1, 3, 'polished_blackstone_wall'); g.box(x, roof_y + 1, 4, x, roof_y + 4, 4, 'dark_oak_fence')
    g.sign(8, 5, 0, 'north', 'name', 'THE GRAND|HOTEL')
    g.roof_kit(11, 11, roof_y + 1, 'butt'); g.roof_kit(12, 7, roof_y + 1, 'fan')
    g.keeper(8, 1, 10, 'hotel'); g.person(4, 1, 4)
    return g


# ============================================================================================================= civic
def town_hall(g):
    """The town hall: a columned front under a pediment, a clock tower, and the town's notice board on the side walls of its lobby.
    Offices either side, the council chamber upstairs, stairs on to the roof terrace and the clock room. 23 x 21."""
    l = g.look
    x0, x1, z0, z1, up, roof_y = 1, 21, 3, 18, 6, 11
    g.box(0, 0, 0, 22, 0, 2, 'polished_andesite')
    g.box(x0, 0, z0, x1, 0, z1, l.base)
    g.shell(x0, z0, x1, z1, 1, roof_y - 1)
    for x in range(x0, x1 + 1):
        for z in (z0, z1):
            g.put(x, 1, z, l.base); g.put(x, up, z, l.trim_block)
    for z in range(z0, z1 + 1):
        for x in (x0, x1):
            g.put(x, 1, z, l.base); g.put(x, up, z, l.trim_block)
    for x in (4, 18):                          # pilasters
        g.box(x, 1, z0 - 1, x, roof_y - 1, z0 - 1, l.trim_block)
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            g.put(x, 0, z, 'polished_diorite' if (x + z) % 2 else 'polished_andesite')
    g.floor(x0 + 1, z0 + 1, x1 - 1, z1 - 1, up)
    # The portico: four columns, an entablature with the town's words, a pediment.
    for x in (6, 9, 13, 16):
        g.put(x, 1, 1, l.trim_block); g.box(x, 2, 1, x, 4, 1, 'polished_diorite'); g.put(x, 5, 1, l.trim_block)
    for z in (0, 1, 2):
        g.box(5, 6, z, 17, 6, z, l.trim_block if z == 1 else 'white_concrete')
    for x in range(5, 18):
        g.put(x, 6, 0, slab(l.trim, True))
    for i in range(7):
        for z in (0, 1, 2):
            if 5 + i < 17 - i:
                g.put(5 + i, 7 + i, z, st(l.roof, 'east')); g.put(17 - i, 7 + i, z, st(l.roof, 'west'))
            else:
                g.put(5 + i, 7 + i, z, slab(l.roof))
        for x in range(6 + i, 17 - i):
            g.put(x, 7 + i, 1, 'white_concrete'); g.put(x, 7 + i, 2, 'white_concrete')
    g.put(11, 9, 1, l.accent); g.put(10, 9, 1, l.trim_block); g.put(12, 9, 1, l.trim_block); g.put(11, 10, 1, l.trim_block); g.put(11, 8, 1, l.trim_block)
    g.lamp(11, 5, 1); g.lamp(8, 5, 1) if g.get(8, 6, 1) else None
    # Doors: a pair in the middle bay, a light over them; tall windows.
    g.door(11, 1, z0, 'south', hinge='right'); g.door(10, 1, z0, 'south', hinge='right'); g.door(11, 1, z0, 'south', hinge='left')
    g.door(10, 1, z0, 'south', hinge='right'); g.put(12, 1, z0, l.trim_block); g.box(12, 2, z0, 12, 3, z0, l.trim_block); g.box(9, 1, z0, 9, 3, z0, l.trim_block)
    g.put(10, 3, z0, 'glass_pane'); g.put(11, 3, z0, 'glass_pane'); g.box(9, 4, z0, 12, 4, z0, l.trim_block)
    for x in (2, 7, 14, 20):
        cells = [(x, z0)] if x in (2, 20) else [(x, z0)]
        g.window(cells, 2, h=3)
    g.window([(15, z0)], 2, h=3)
    for x in (2, 3, 19, 20):
        g.window([(x, z0)], 8)
    for z in (6, 9, 12, 15):
        for side, x in (('west', x0), ('east', x1)):
            g.window([(x, z)], 2, h=3, side=side, sill=False); g.window([(x, z)], 8, side=side, sill=False)
    for x in (4, 18):
        g.window([(x, z1), (x + 1 if x == 4 else x - 1, z1)], 2, side='south'); g.window([(x, z1)], 8, side='south')
    # Ground floor. The lobby, x 7..15, runs from the doors to the stairs. The board's signs go up on its side walls at z 8..12, two and three up,
    # and its chest at x 15, z 11 (village/Projects.Board): keep them clear.
    for z in range(z0 + 1, z1):
        for x in (6, 16):
            g.box(x, 1, z, x, up - 1, z, l.plaster)
    g.box(9, 1, 4, 12, 1, 6, 'red_carpet')
    g.put(11, 1, 9, 'air @board')
    for x, z in ((7, 4), (15, 4), (7, 13), (15, 13)):
        g.pot(x, 1, z, 'azalea_bush')
    for x in (7, 15):
        g.chair(x, 1, 8, 'west' if x == 7 else 'east'); g.chair(x, 1, 9, 'west' if x == 7 else 'east'); g.chair(x, 1, 10, 'west' if x == 7 else 'east')
    for x, z in ((8, 6), (14, 6), (8, 12), (14, 12)):
        g.lamp(x, 5, z, drop=1)
    # Records, west: shelves, a desk, a map table. The mayor's office, east.
    g.door(6, 1, 7, 'west'); g.door(16, 1, 7, 'east')
    for z in (4, 5, 10, 11, 12):
        g.box(2, 1, z, 2, 3, z, 'bookshelf') if z not in (6, 9, 12) else None
    g.put(5, 1, 4, 'cartography_table'); g.counter([(4, 10), (4, 11), (4, 12)], 1, 'dark_oak_planks', 'dark_oak_planks'); g.chair(3, 1, 11, 'west', 'dark_oak')
    g.put(5, 1, 13, 'barrel[facing=up]'); g.put(5, 2, 13, 'barrel[facing=north]'); g.loot(2, 1, 14, 'east', 'town_shop')
    g.box(18, 1, 8, 20, 1, 12, 'green_carpet')
    for z in (9, 10, 11):
        g.put(18, 1, z, 'dark_oak_planks')
    g.pot(18, 2, 9, 'red_tulip'); g.put(18, 2, 11, 'candle[candles=2,lit=true]')
    g.put(19, 1, 10, 'air @mayor'); g.chair(20, 1, 10, 'east', 'dark_oak')
    g.chair(17, 1, 5, 'west'); g.chair(17, 1, 4, 'west')
    for z in (13, 14):
        g.box(20, 1, z, 20, 3, z, 'bookshelf')
    g.put(17, 1, 14, 'lectern[facing=north]')
    g.lamp(4, 5, 8); g.lamp(18, 5, 8); g.lamp(4, 5, 13); g.lamp(18, 5, 13)
    # Behind the lobby: the stairs, west to east, one flight over the other.
    g.flight_x(8, 16, 0, up, fill='dark_oak_planks')
    g.flight_x(8, 16, up, roof_y - up, under=True)
    # Upstairs: the council chamber, a table in a ring of chairs, benches for whoever comes to listen.
    for z in range(z0 + 1, 14):
        for x in (6, 16):
            g.box(x, up + 1, z, x, roof_y - 1, z, l.plaster)
    for x in range(x0 + 1, x1):
        g.box(x, up + 1, 14, x, roof_y - 1, 14, l.plaster)
    g.door(11, up + 1, 14, 'north'); g.door(4, up + 1, 14, 'north'); g.door(18, up + 1, 14, 'north')
    for x in range(8, 15):
        g.put(x, up + 1, 5, 'dark_oak_planks'); g.chair(x, up + 1, 4, 'north', 'dark_oak')
    g.put(11, up + 2, 5, 'candle[candles=3,lit=true]'); g.pot(9, up + 2, 5, 'white_tulip')
    for z in (8, 10, 12):
        for x in (8, 9, 13, 14):
            g.chair(x, up + 1, z, 'south')
    g.box(10, up + 1, 7, 12, up + 1, 13, 'red_carpet')
    for x, z in ((8, 7), (14, 7), (11, 11)):
        g.lamp(x, roof_y - 1, z)
    for x, side in ((3, 0), (19, 1)):          # two small offices
        g.put(x, up + 1, 5, 'dark_oak_planks'); g.put(x + (1 if side == 0 else -1), up + 1, 5, 'dark_oak_planks'); g.chair(x, up + 1, 4, 'north', 'dark_oak')
        g.box(x - 1 + side, up + 1, 13, x + side, up + 3, 13, 'bookshelf'); g.lamp(x, roof_y - 1, 8); g.pot(x, up + 2, 5, 'blue_orchid')
    g.lamp(16, roof_y - 1, 16); g.lamp(4, roof_y - 1, 16); g.lamp(17, 5, 16)
    # The roof terrace behind a balustrade, with the stair's hut.
    g.flat_roof(x0, z0, x1, z1, roof_y, front=False)
    for x in range(x0, x1 + 1):
        if not 5 <= x <= 17:
            g.put(x, roof_y, z0 - 1, st(l.trim, 'south', True)); g.put(x, roof_y + 1, z0 - 1, slab(l.trim))
    for x in range(7, 15):
        for z in (15, 16, 17):
            inside = 8 <= x <= 13 and z == 16
            for y in range(roof_y + 1, roof_y + 4):
                if not inside:
                    g.wall(x, y, z)
                elif g.get(x, y, z) == '_':
                    g.put(x, y, z, '.')
            g.put(x, roof_y + 4, z, slab(l.roof))
    g.flight_x(8, 16, up, roof_y - up, under=True)
    g.put(8, roof_y, 16, 'gray_concrete')
    g.door(13, roof_y + 1, 15, 'north')
    # The clock tower: up from the roof over the doors, a face on every side, a steep cap.
    a, b, c, d = 8, 14, 3, 9
    for y in range(roof_y + 1, 22):
        for x in range(a, b + 1):
            for z in range(c, d + 1):
                edge = (x in (a, b)) + (z in (c, d))
                if edge == 2:
                    g.put(x, y, z, l.corner)
                elif edge:
                    g.wall(x, y, z)
                else:
                    g.put(x, y, z, '.')
    for y in (roof_y + 1, 15, 21):
        for x in range(a, b + 1):
            for z in range(c, d + 1):
                if x in (a, b) or z in (c, d):
                    g.put(x, y, z, l.trim_block)
    g.floor(a + 1, c + 1, b - 1, d - 1, 15)
    face = ('.WWW.', 'WWBWW', 'WWBBW', 'WWWWW', '.WWW.')
    for r, row in enumerate(face):
        for k, ch in enumerate(row):
            if ch == '.':
                continue
            block = 'black_concrete' if ch == 'B' else 'white_concrete'
            y = 20 - r
            g.put(a + 1 + k, y, c, block); g.put(b - 1 - k, y, d, block)
            g.put(a, y, d - 1 - k, block); g.put(b, y, c + 1 + k, block)
    for y in range(roof_y + 1, 17):
        g.put(9, y, 6, 'ladder[facing=east]')
    g.door(11, roof_y + 1, d, 'north')
    g.lamp(11, 20, 6); g.box(a + 1, 21, c + 1, b - 1, 21, d - 1, f'{l.wood}_planks'); g.lamp(11, 14, 6)
    g.put(12, 16, 7, 'barrel[facing=up]'); g.put(12, 16, 5, 'grindstone[face=floor,facing=east]')
    for x in range(a - 1, b + 2):
        for z in range(c - 1, d + 2):
            if x in (a - 1, b + 1) or z in (c - 1, d + 1):
                f = 'south' if z == c - 1 else 'north' if z == d + 1 else 'east' if x == a - 1 else 'west'
                if g.get(x, 21, z) in AIR:
                    g.put(x, 21, z, st(l.trim, f, True))
    top = g.hip(a - 1, c - 1, b + 1, d + 1, 22, f'{l.wood}_planks')
    g.put(11, top, 6, f'{l.roof}s' if l.roof in ('deepslate_tile',) else l.trim_block); g.put(11, top + 1, 6, 'dark_oak_fence'); g.put(11, top + 2, 6, 'dark_oak_fence')
    for x in (0, 22):
        g.put(x, 0, 2, 'grass_block'); g.bush(x, 2, 'azalea')
    for x in (2, 3, 19, 20):
        g.put(x, 0, 2, 'grass_block'); g.bush(x, 2, 'flowering_azalea' if x % 2 else 'azalea')
    g.person(4, 1, 8)
    return g


def church(g):
    """A white church: a steeple over the door, pews, coloured glass lit from behind, a graveyard gate. 13 x 23."""
    l = g.look
    x0, x1, z0, z1 = 2, 10, 5, 21
    g.box(x0, 0, z0, x1, 0, z1, l.base)
    g.shell(x0, z0, x1, z1, 1, 6)
    g.floor(x0 + 1, z0 + 1, x1 - 1, z1 - 1, 0)
    for x in range(x0, x1 + 1):
        g.put(x, 1, z0, l.base); g.put(x, 1, z1, l.base)
    for z in range(z0, z1 + 1):
        g.put(x0, 1, z, l.base); g.put(x1, 1, z, l.base)
    for z in (7, 10, 13, 16):
        for x, side in ((x0, 'west'), (x1, 'east')):
            for y, c in ((2, 'light_blue'), (3, 'yellow'), (4, 'light_blue')):
                g.put(x, y, z, f'{c}_stained_glass_pane')
            sx = x + OUT[side][0]
            g.put(sx, 1, z, st(l.trim, BACK[side], True)); g.put(sx, 5, z, slab(l.trim))
    g.gable_z(x0 - 1, x1 + 1, z0 - 1, z1 + 1, 6, z0, z1)
    # Side walls meet the eaves; the rose window over the altar.
    for y, c in ((5, 'red'), (6, 'yellow'), (7, 'red')):
        g.put(6, y, z1, f'{c}_stained_glass_pane')
    g.put(5, 6, z1, 'orange_stained_glass_pane'); g.put(7, 6, z1, 'orange_stained_glass_pane')
    # The steeple: a square tower over the porch, a louvred stage, a tall spire.
    a, b, c, d = 4, 8, 1, 5
    for y in range(1, 13):
        for x in range(a, b + 1):
            for z in range(c, d + 1):
                edge = (x in (a, b)) + (z in (c, d))
                if edge == 2:
                    g.put(x, y, z, l.corner)
                elif edge:
                    g.wall(x, y, z)
                else:
                    g.put(x, y, z, '.')
    g.box(a, 0, c, b, 0, d, l.base); g.floor(a + 1, c + 1, b - 1, d - 1, 0)
    g.door(6, 1, c, 'south'); g.put(6, 3, c, 'yellow_stained_glass_pane')
    g.box(6, 1, d, 6, 3, d, '.')
    g.window([(6, c)], 6); g.floor(a + 1, c + 1, b - 1, d - 1, 5); g.floor(a + 1, c + 1, b - 1, d - 1, 9)
    for y in (9, 13):
        for x in range(a - 1, b + 2):
            for z in range(c - 1, d + 2):
                if (x in (a - 1, b + 1) or z in (c - 1, d + 1)) and 0 <= z:
                    f = 'south' if z == c - 1 else 'north' if z == d + 1 else 'east' if x == a - 1 else 'west'
                    if g.outside(x, y, z) and y == 13 or y == 9 and z == c - 1:
                        g.put(x, y, z, st(l.trim, f, True))
    for y in (10, 11):
        for k in (5, 6, 7):
            g.put(k, y, c, trap(l.wood, 'north')); g.put(k, y, d, trap(l.wood, 'south'))
            g.put(a, y, k - 3, trap(l.wood, 'west')); g.put(b, y, k - 3, trap(l.wood, 'east'))
    g.box(a, 13, c, b, 13, d, l.trim_block)
    top = g.hip(a, c, b, d, 14, f'{l.wood}_planks')
    for i, y in enumerate(range(16, 20)):      # the spire: a tapering stack
        g.put(6, y, 3, f'{l.roof}s' if l.roof == 'deepslate_tile' else f'{l.roof}_planks')
        if i < 2:
            for f, (dx, dz) in OUT.items():
                g.put(6 + dx, y, 3 + dz, st(l.roof, BACK[f]))
    g.put(6, 20, 3, 'dark_oak_fence'); g.put(6, 21, 3, 'dark_oak_fence')
    g.lamp(6, 4, 3); g.lamp(6, 8, 3); g.lamp(6, 12, 3)
    g.hatch(5, 1, 9, 4, 'east')                # up the tower: a ringers' room, then the louvred stage
    g.put(7, 6, 4, 'barrel[facing=up]'); g.chair(7, 6, 2, 'east')
    # Inside: pews either side of a carpet, an altar on a step.
    for z in (7, 9, 11, 13, 15):
        for x in (3, 4, 8, 9):
            g.chair(x, 1, z, 'south')
    for z in range(5, 18):
        g.put(6, 1, z, 'red_carpet')
    g.box(5, 1, 19, 7, 1, 19, 'polished_diorite'); g.put(6, 2, 19, 'brewing_stand'); g.put(5, 2, 19, 'candle[candles=3,lit=true]'); g.put(7, 2, 19, 'candle[candles=3,lit=true]')
    g.pot(3, 1, 20, 'white_tulip'); g.pot(9, 1, 20, 'white_tulip'); g.put(9, 1, 18, 'lectern[facing=north]')
    for z in (8, 12, 16):                      # tie beams, lanterns hung from them
        for x in range(x0, x1 + 1):
            g.put(x, 6, z, f'{l.wood}_log[axis=x]')
        g.lamp(6, 5, z)
    g.yard([(6, 0), (5, 0), (7, 0)], 'stone_bricks')
    for x, z in ((0, 9), (0, 12), (0, 15), (12, 10), (12, 14)):
        g.put(x, 1, z, 'stone_brick_wall'); g.put(x, 2, z, slab('stone_brick')) if z % 2 else None
    g.bush(3, 3); g.bush(9, 3, 'flowering_azalea')
    g.person(6, 1, 17)
    return g


def diner(g):
    """A long low diner: a band of glass, a red stripe, booths, a counter with stools, a sign on the roof. 17 x 11."""
    x0, x1, z0, z1 = 0, 16, 2, 9
    g.box(0, 0, 0, 16, 0, 1, 'gray_concrete')
    for x in (2, 6, 10, 14):
        g.put(x, 0, 0, 'white_concrete'); g.put(x, 0, 1, 'white_concrete')
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            edge = x in (x0, x1) or z in (z0, z1)
            corner = x in (x0, x1) and z in (z0, z1)
            g.put(x, 0, z, 'smooth_stone' if edge else 'white_concrete' if (x + z) % 2 else 'black_concrete')
            for y in range(1, 5):
                if not edge:
                    g.put(x, y, z, '.')
                elif corner or y == 1:
                    g.put(x, y, z, 'light_gray_concrete')
                elif y == 4:
                    g.put(x, y, z, 'red_concrete')
                else:
                    g.put(x, y, z, 'glass_pane' if z != z1 else 'light_gray_concrete')
            g.put(x, 5, z, 'light_gray_concrete')
    for x in (4, 12):
        g.box(x, 2, z0, x, 3, z0, 'light_gray_concrete')
    for x in range(x0, x1 + 1):                # a thin roof edge over the front
        g.put(x, 5, z0 - 1, slab('smooth_stone', True))
    for x in (7, 9):
        g.box(x, 1, z0, x, 3, z0, 'light_gray_concrete')
    g.door(8, 1, z0, 'south', 'birch'); g.put(8, 3, z0, 'glass_pane'); g.door(14, 1, z1, 'north', 'spruce')
    # Booths along the glass, stools and the counter, the grill behind it.
    for x in (2, 5, 11, 14):
        g.chair(x - 1, 1, 3, 'west', 'mangrove'); g.put(x, 1, 3, 'birch_fence'); g.put(x, 2, 3, 'birch_pressure_plate'); g.chair(x + 1, 1, 3, 'east', 'mangrove')
    for x in range(3, 13):
        g.put(x, 1, 6, 'white_concrete' if x % 3 else 'red_concrete')
        if x % 2:
            g.put(x, 1, 5, 'red_nether_brick_wall')
    g.put(4, 2, 6, 'cake'); g.pot(9, 2, 6, 'red_tulip')
    for x, b in ((3, 'smoker[facing=north]'), (4, 'smoker[facing=north]'), (5, 'cauldron'), (6, 'barrel[facing=up]'), (7, 'smooth_stone'), (8, 'smooth_stone'), (9, 'furnace[facing=north]'), (10, 'barrel[facing=north]')):
        g.put(x, 1, 8, b)
    g.put(7, 2, 8, 'flower_pot'); g.put(12, 1, 8, 'jukebox')
    g.loot(1, 1, 8, 'east', 'town_shop')
    for x in (3, 8, 13):
        g.put(x, 5, 4, 'pearlescent_froglight'); g.lamp(x, 4, 7)
    # The sign over the door.
    for x in range(5, 12):
        g.put(x, 6, 3, 'red_concrete'); g.put(x, 7, 3, 'white_concrete' if 5 < x < 11 else 'red_concrete'); g.put(x, 8, 3, 'red_concrete')
    for x in (6, 10):
        g.put(x, 6, 4, st('stone_brick', 'north'))
    for i, t in enumerate(('EAT', "DOT'S DINER", 'PIE')):
        g.sign(6 + 2 * i, 7, 2, 'north', f'roof{i}', t, 'red')
    g.roof_kit(13, 6, 6, 'fan')
    for x in range(0, 17):
        if x % 3 == 0:
            g.put(x, 0, 10, 'grass_block'); g.bush(x, 10, 'azalea')
    g.keeper(8, 1, 7, 'diner')
    return g


def garage(g):
    """A filling station and repair shop: a canopy over two pumps, an office, a bay with a lift, a price sign. 19 x 17."""
    g.box(0, 0, 0, 18, 0, 15, 'gray_concrete')
    for x in range(0, 19):
        for z in range(0, 16):
            if noise(x // 2, 0, z // 2, 3) < .1:
                g.put(x, 0, z, 'cyan_terracotta')
    # The canopy.
    for x, z in ((3, 2), (13, 2), (3, 6), (13, 6)):
        g.box(x, 1, z, x, 4, z, 'white_concrete')
    for x in range(1, 16):
        for z in range(1, 8):
            edge = x in (1, 15) or z in (1, 7)
            g.put(x, 5, z, 'red_concrete' if edge else 'white_concrete')
            if not edge and x in (5, 11) and z == 4:
                g.put(x, 5, z, 'pearlescent_froglight')
    for x in range(4, 13):
        g.put(x, 1, 4, slab('smooth_stone'))
    for x in (6, 10):
        g.put(x, 1, 4, 'white_concrete'); g.put(x, 2, 4, 'red_concrete'); g.put(x, 3, 4, slab('smooth_stone'))
        g.put(x + 1, 2, 4, 'tripwire_hook[facing=east]')
    # Office west, repair bay east.
    z0, z1 = 9, 15
    g.shell(1, z0, 17, z1, 1, 5, corner=False, mat='white_concrete')
    for x in range(1, 18):
        for z in range(z0, z1 + 1):
            g.put(x, 0, z, 'smooth_stone'); g.put(x, 6, z, 'gray_concrete')
            if x in (1, 17) or z in (z0, z1):
                g.put(x, 5, z, 'red_concrete'); g.put(x, 7, z, slab('smooth_stone')); g.put(x, 1, z, 'light_gray_concrete')
    for z in range(z0 + 1, z1):
        g.box(8, 1, z, 8, 5, z, 'white_terracotta')
    g.door(8, 1, 13, 'east', 'spruce')
    g.window([(2, z0), (3, z0)], 2, sill=False); g.window([(6, z0)], 2, sill=False); g.door(4, 1, z0, 'south', 'spruce'); g.put(4, 3, z0, 'glass_pane')
    for x in range(10, 16):                    # the bay's door, rolled up under its lintel
        g.box(x, 1, z0, x, 3, z0, '.'); g.put(x, 4, z0, 'light_gray_concrete'); g.put(x, 3, z0 + 1, '.')
    g.window([(1, 12)], 2, side='west', sill=False); g.window([(17, 12)], 2, side='east', sill=False)
    for i, z in enumerate((11, 12, 13)):
        g.put(2, 1, z, 'barrel[facing=east]'); g.put(2, 2, z, 'barrel[facing=east]' if i % 2 else 'flower_pot')
    g.counter([(5, 12), (6, 12), (7, 12)], 1, 'white_concrete', 'red_concrete'); g.put(6, 2, 12, 'potted_cactus')
    g.loot(3, 1, 14, 'north', 'town_shop')
    # A car up on the lift, a bench with tools.
    for x, z in ((11, 11), (11, 13), (14, 11), (14, 13)):
        g.put(x, 1, z, 'polished_blackstone_wall')
    for x in range(10, 15):
        for z in (11, 12, 13):
            g.put(x, 2, z, 'light_blue_concrete')
            if 11 <= x <= 13:
                g.put(x, 3, z, 'gray_stained_glass'); g.put(x, 4, z, 'light_blue_carpet')
            else:
                g.put(x, 3, z, 'light_blue_carpet')
    g.put(16, 1, 10, 'blast_furnace[facing=west]'); g.put(16, 1, 11, 'crafting_table')
    g.put(16, 1, 13, 'grindstone[face=floor,facing=west]'); g.put(16, 1, 14, 'barrel[facing=up]'); g.put(9, 1, 14, 'barrel[facing=up]'); g.put(9, 2, 14, 'barrel[facing=east]')
    g.lamp(4, 5, 12); g.lamp(15, 5, 10); g.lamp(9, 5, 12)
    g.sign(13, 4, z0 - 1, 'north', 'bay', 'REPAIRS')
    # The price sign at the corner of the lot.
    g.box(17, 1, 1, 17, 6, 1, 'polished_blackstone_wall'); g.box(16, 7, 1, 18, 9, 1, 'white_concrete'); g.box(16, 10, 1, 18, 10, 1, 'red_concrete')
    g.sign(17, 8, 0, 'north', 'price', "GUS'S|GARAGE", 'red'); g.sign(17, 8, 2, 'south', 'price2', "GUS'S|GARAGE", 'red')
    g.roof_kit(12, 12, 7, 'fan')
    for x in range(1, 18):
        g.put(x, 0, 16, 'coarse_dirt')
    g.put(3, 1, 16, 'barrel[facing=up]'); g.put(4, 1, 16, 'barrel[facing=up]')
    g.keeper(6, 1, 13, 'garage'); g.person(15, 1, 12)
    return g


def police(g):
    """The police station: a front desk under blue lamps, two cells, lockers, the squad room and the captain's office up
    the stairs. 15 x 14."""
    l = g.look
    z0, z1, up, roof_y = 1, 13, 5, 9
    g.box(0, 0, 0, 14, 0, 0, 'polished_andesite')
    g.box(0, 0, z0, 14, 0, z1, l.base)
    g.shell(0, z0, 14, z1, 1, roof_y - 1)
    for x in range(15):
        for z in (z0, z1):
            g.put(x, 1, z, l.base); g.put(x, up, z, l.accent if z == z0 else l.trim_block)
        g.put(x, up, 0, slab(l.trim, True))
    for x in range(1, 14):
        for z in range(z0 + 1, z1):
            g.put(x, 0, z, 'polished_andesite' if (x + z) % 2 else 'smooth_stone')
    g.floor(1, z0 + 1, 13, z1 - 1, up)
    # The way in: a deep stone frame, a blue lamp either side, two steps of paving.
    g.door(7, 1, z0, 'south', 'dark_oak'); g.put(7, 3, z0, 'glass_pane'); g.put(7, 4, z0, l.trim_block)
    for x in (6, 8):
        g.box(x, 1, z0, x, 4, z0, l.trim_block); g.put(x, 4, 0, st(l.trim, 'south')); g.put(x, 3, 0, 'soul_lantern[hanging=true]')
    g.put(7, 4, 0, st(l.trim, 'south'))
    for bay in ((2, 3), (4,)):
        g.window([(x, z0) for x in bay], 2)
    for bay in ((2, 3), (5,), (9,), (11, 12)):
        g.window([(x, z0) for x in bay], up + 2, lintel=True)
        g.window([(x, z1) for x in bay], up + 2, side='south', sill=False)
    g.window([(11, z0), (12, z0)], 3, h=1, sill=False, pane='iron_bars'); g.window([(4, z1), (5, z1)], 2, side='south', sill=False)
    for z in (4, 10):
        g.window([(14, z)], up + 2, side='east', sill=False); g.window([(14, z)], 3, h=1, side='east', sill=False, pane='iron_bars')
    g.window([(0, 4)], 2, side='west', sill=False); g.window([(0, 4)], up + 2, side='west', sill=False)
    # The front room, west: a bench, the desk with whoever is on duty behind it. Lockers and a table behind the wall.
    for x in range(1, 10):
        g.box(x, 1, 7, x, 4, 7, l.plaster)
    g.door(7, 1, 7, 'south'); g.door(7, 1, z1, 'north')
    for z in (2, 3, 4):
        g.chair(1, 1, z, 'west', 'dark_oak')
    for x in range(3, 7):
        g.put(x, 1, 5, 'dark_oak_planks')
    g.put(3, 2, 5, 'candle[candles=2,lit=true]'); g.pot(6, 2, 5, 'fern'); g.put(2, 1, 6, 'bookshelf'); g.put(2, 2, 6, 'bookshelf'); g.put(8, 1, 6, 'barrel[facing=up]')
    g.put(4, 1, 6, 'air @officer')
    for x in (3, 4, 5):
        g.box(x, 1, z1 - 1, x, 2, z1 - 1, 'barrel[facing=north]') if x == 3 else g.put(x, 1, z1 - 1, 'barrel[facing=north]')
    g.table(5, 1, 9, 'dark_oak'); g.chair(4, 1, 9, 'west', 'dark_oak'); g.chair(6, 1, 9, 'east', 'dark_oak'); g.put(9, 1, 8, 'furnace[facing=south]')
    # Two cells, east: bars, a door in a stone pier with its button outside, a bunk and a bucket.
    for z in range(z0 + 1, z1):
        g.box(10, 1, z, 10, 4, z, 'iron_bars' if z in (2, 6, 8, 12) else l.trim_block)
    for x in range(11, 14):
        g.box(x, 1, 7, x, 4, 7, l.trim_block)
    for z in (4, 10):
        g.door(10, 1, z, 'west', 'iron'); g.put(9, 2, z + 1, 'stone_button[face=wall,facing=west]'); g.put(11, 2, z + 1, 'stone_button[face=wall,facing=east]')
        g.bed(13, 1, z + (1 if z == 10 else -1), 'south' if z == 10 else 'north', 'gray'); g.put(11, 1, 2 if z == 4 else 12, 'cauldron')
        g.lamp(12, 4, z)
    g.lamp(3, 4, 3); g.lamp(8, 4, 3); g.lamp(5, 4, 10); g.lamp(8, 4, 10)
    # Stairs up the west wall, from the back.
    g.flight(1, 11, 0, up, south=False, fill='spruce_planks')
    for z in (8, 9, 10):
        g.put(2, up + 1, z, f'{l.wood}_fence')
    # Upstairs: desks for the officers, and the captain's room behind a partition.
    for z in range(z0 + 1, z1):
        g.box(9, up + 1, z, 9, roof_y - 1, z, l.plaster)
    g.door(9, up + 1, 7, 'east')
    for x, z in ((4, 4), (4, 10)):
        g.put(x, up + 1, z, 'dark_oak_planks'); g.put(x + 1, up + 1, z, 'dark_oak_planks'); g.chair(x, up + 1, z + 1, 'south', 'dark_oak')
        g.put(x + 1, up + 2, z, 'candle[lit=true]')
    for z in (2, 3, 11, 12):
        g.box(8, up + 1, z, 8, up + 2, z, 'bookshelf')
    g.put(2, up + 1, 12, 'cartography_table'); g.put(3, up + 1, 12, 'barrel[facing=up]')
    g.box(11, up + 1, 6, 12, up + 1, 8, 'blue_carpet')
    for x in (11, 12):
        g.put(x, up + 1, 4, 'dark_oak_planks')
    g.chair(12, up + 1, 3, 'north', 'dark_oak'); g.put(11, up + 2, 4, 'lantern[hanging=false]'); g.pot(12, up + 2, 4, 'cornflower')
    g.box(13, up + 1, 11, 13, up + 3, 12, 'bookshelf'); g.put(10, up + 1, 12, 'barrel[facing=up]')
    g.lamp(4, roof_y - 1, 7); g.lamp(11, roof_y - 1, 7); g.lamp(6, roof_y - 1, 11)
    g.put(6, up + 1, 7, 'air @officer')
    g.flat_roof(0, z0, 14, z1, roof_y)
    for x in range(5, 10):
        g.wall(x, roof_y + 2, z0); g.put(x, roof_y + 3, z0, slab(l.trim))
    g.roof_kit(10, 8, roof_y + 1, 'fan')
    g.sign(7, up, 0, 'north', 'name', 'POLICE', 'white')
    return g


def green(g):
    """The town green, between main street and the hall: crossing paths, trees, benches, and the town bell on its plinth
    in the middle, where people meet. 23 x 15."""
    g.box(0, 0, 0, 22, 0, 14, 'grass_block')
    for z in range(0, 15):
        for x in (10, 11, 12):
            g.put(x, 0, z, 'stone_bricks' if x == 11 else 'polished_andesite')
    for x in range(0, 23):
        g.put(x, 0, 7, 'polished_andesite')
    for x in range(8, 15):
        for z in range(4, 11):
            if (x - 11) ** 2 + (z - 7) ** 2 <= 13:
                g.put(x, 0, z, 'stone_bricks' if (x + z) % 2 else 'polished_andesite')
    # The bell, hung in a small open frame that anyone can walk up to.
    for x in (10, 12):
        g.put(x, 1, 7, 'stone_brick_wall'); g.put(x, 2, 7, 'dark_oak_fence'); g.put(x, 3, 7, 'dark_oak_fence')
    for x in range(9, 14):
        g.put(x, 4, 7, 'dark_oak_planks' if 10 <= x <= 12 else st('dark_oak', 'east' if x == 9 else 'west'))
    g.put(11, 5, 7, slab('dark_oak')); g.put(11, 3, 7, 'bell[attachment=ceiling,facing=north]')
    g.put(11, 1, 7, slab('stone_brick'))
    for x, z, w in ((4, 3, 'oak'), (18, 3, 'birch'), (4, 11, 'birch'), (18, 11, 'oak')):
        g.tree(x, z, 5, w)
    for x, z, back in ((8, 4, 'north'), (14, 4, 'north'), (8, 10, 'south'), (14, 10, 'south')):
        g.chair(x, 1, z, back)
    for x, z in ((7, 7), (15, 7)):             # lamps on posts
        g.put(x, 0, z, 'polished_andesite')
    for x, z in ((8, 6), (14, 8)):
        g.put(x, 1, z, 'polished_blackstone_wall'); g.put(x, 2, z, 'dark_oak_fence'); g.put(x, 3, z, 'dark_oak_fence'); g.put(x, 4, z, 'lantern')
    for x in range(0, 23):                     # a low hedge toward the street, open at the path
        if not 9 <= x <= 13 and x not in (0, 22):
            g.bush(x, 0, 'azalea' if x % 3 else 'flowering_azalea')
    for x, z, f in ((2, 5, 'poppy'), (6, 2, 'dandelion'), (16, 2, 'cornflower'), (20, 5, 'poppy'), (2, 9, 'oxeye_daisy'), (6, 12, 'cornflower'), (16, 12, 'dandelion'), (20, 9, 'oxeye_daisy')):
        g.put(x, 1, z, f)
    g.person(9, 1, 8)
    return g


def garden(g):
    """A market garden on a town lot: beds of vegetables, a greenhouse lean-to, a scarecrow, a shed. 13 x 13."""
    g.box(0, 0, 0, 12, 0, 12, 'grass_block')
    for z0 in (2, 6):
        for x in range(1, 12):
            for z in range(z0, z0 + 3):
                if z == z0 + 1 and x == 6:
                    g.put(x, 0, z, 'water')
                else:
                    g.put(x, 0, z, 'farmland[moisture=7]')
                    crop = ('wheat', 'carrots', 'potatoes', 'beetroots')[(x > 6) + 2 * (z0 > 2)]
                    age = 3 if crop == 'beetroots' else 7 - (x % 3)
                    g.put(x, 1, z, f'{crop}[age={age}]')
    for x in range(1, 12):
        g.put(x, 0, 5, 'dirt_path'); g.put(x, 0, 1, 'dirt_path')
    g.put(6, 0, 0, 'dirt_path')
    g.put(6, 0, 5, 'coarse_dirt')   # a path under the scarecrow's post would turn back to dirt
    for x in range(0, 13):
        if x != 6:
            g.put(x, 1, 0, 'oak_fence')
    g.put(6, 1, 0, 'oak_fence_gate[facing=south]')
    for z in range(1, 9):
        g.put(0, 1, z, 'oak_fence'); g.put(12, 1, z, 'oak_fence')
    # The shed and its glass lean-to.
    g.box(0, 0, 9, 12, 0, 12, 'coarse_dirt'); g.box(1, 0, 9, 5, 0, 12, 'spruce_planks')
    for x in range(1, 6):
        for z in range(9, 13):
            for y in (1, 2, 3):
                g.put(x, y, z, 'spruce_planks' if x in (1, 5) or z in (9, 12) else '.')
    g.door(3, 1, 9, 'south', 'spruce'); g.put(4, 2, 12, 'glass_pane'); g.put(2, 2, 12, 'glass_pane')
    for i, z in enumerate((8, 9, 10, 11, 12)):
        for x in range(0, 7):
            g.put(x, 4 + (i // 2 if i < 4 else 1), z, slab('dark_oak', i % 2 == 1)) if i < 4 else g.put(x, 5, z, slab('dark_oak', True))
    for x in range(1, 6):
        if g.get(x, 4, 10) in AIR:
            g.put(x, 4, 10, '.')
        for z in (10, 11, 12):
            if x in (1, 5) or z == 12:
                g.put(x, 4, z, 'spruce_planks')
            else:
                g.put(x, 4, z, '.')
    g.put(2, 1, 11, 'barrel[facing=up]'); g.put(4, 1, 11, 'crafting_table'); g.put(4, 2, 11, 'lantern')
    for x in range(8, 12):
        for z in range(9, 13):
            for y in (1, 2):
                if x in (8, 11) or z in (9, 12):
                    g.put(x, y, z, 'glass')
                else:
                    g.put(x, y, z, '.')
            g.put(x, 3, z, 'glass')
    for y in (1, 2):
        g.put(9, y, 9, '.')
    for x, z in ((9, 11), (10, 11), (10, 10)):
        g.put(x, 0, z, 'moss_block'); g.put(x, 1, z, 'azalea' if x == 9 else 'sweet_berry_bush[age=3]')
    g.put(7, 1, 10, 'composter'); g.put(7, 1, 12, 'hay_block')
    # Someone's old coat on a pole, to keep the crows off.
    g.put(6, 1, 5, 'oak_fence'); g.put(6, 2, 5, 'brown_wool'); g.put(6, 3, 5, 'carved_pumpkin[facing=north]')
    g.person(4, 1, 5)
    return g


# ========================================================================================================= landmarks
def observatory(g):
    """A white dome on a round stone drum, its slit open and the telescope looking out; a map room under it. 21 x 21."""
    l = g.look
    c = 10
    import math
    for x in range(21):
        for z in range(21):
            r = math.hypot(x - c, z - c)
            if r <= 9.4:
                g.put(x, 0, z, l.base if r > 8.4 else 'smooth_stone' if (x + z) % 2 else 'polished_deepslate')
            for y in range(1, 8):
                if 7.5 < r <= 8.5:
                    g.put(x, y, z, l.base if y == 1 else l.trim_block if y in (4, 7) else l.wall)
                elif r <= 7.5:
                    g.put(x, y, z, '.')
            if 8.5 < r <= 9.4:
                g.put(x, 7, z, slab(l.trim, True)); g.put(x, 0, z, 'polished_andesite')
            if r <= 7.5:
                g.put(x, 4, z, 'spruce_planks')
    # A gallery: the upper floor is open in the middle, round the telescope's pier.
    for x in range(21):
        for z in range(21):
            r = math.hypot(x - c, z - c)
            if r <= 3.4:
                g.put(x, 4, z, '.')
            elif 3.4 < r <= 4.3:
                g.put(x, 5, z, 'spruce_fence')
    # The dome, white, with a slit to the north and over the top.
    for y in range(8, 17):
        for x in range(21):
            for z in range(21):
                r = math.sqrt((x - c) ** 2 + (z - c) ** 2 + (y - 7.5) ** 2)
                if 7.6 <= r <= 8.55:
                    slit = abs(x - c) <= 1 and z <= c + 1
                    g.put(x, y, z, '.' if slit else 'white_concrete' if noise(x // 2, y // 2, z // 2, 8) > .2 else 'calcite')
                elif r < 7.6:
                    g.put(x, y, z, '.')
    for y in range(8, 17):                     # ribs along the slit
        for x in (8, 12):
            for z in range(21):
                if g.get(x, y, z) in ('white_concrete', 'calcite') and z <= c + 1:
                    g.put(x, y, z, 'light_gray_concrete')
    # The telescope: a pier, a cradle, a long barrel tilted up through the slit.
    g.box(9, 1, 9, 11, 1, 11, 'polished_deepslate'); g.box(10, 2, 10, 10, 6, 10, 'polished_deepslate')
    for x in (9, 11):
        g.box(x, 6, 10, x, 8, 10, 'polished_blackstone_wall')
    for i in range(8):
        y, z = 7 + i * 3 // 4, 12 - i
        g.put(10, y, z, 'black_concrete' if i not in (0, 7) else 'light_gray_concrete')
        g.put(10, y + 1, z, 'gray_concrete' if i < 6 else 'light_gray_concrete')
    # Door, windows, stairs round the wall.
    g.box(9, 1, 1, 11, 4, 2, l.trim_block); g.door(10, 1, 1, 'south'); g.box(10, 1, 2, 10, 2, 2, '.'); g.put(10, 3, 1, 'glass_pane')
    g.box(10, 0, 0, 10, 0, 2, 'polished_andesite')
    for x, z, side in ((2, 10, 'west'), (18, 10, 'east'), (10, 18, 'south')):
        for y in (2, 3, 5, 6):
            g.put(x, y, z, 'glass_pane')
    g.flight(5, 8, 0, 4, fill='spruce_planks')
    for z in range(8, 12):
        g.put(5, 4, z, '.' if z < 11 else st(l.wood, 'south'))
    # Below: the map room. Above: desks at the rail.
    g.put(14, 1, 6, 'cartography_table'); g.put(15, 1, 7, 'lectern[facing=west]')
    for x, z in ((14, 15), (13, 16), (7, 16), (6, 15)):
        g.box(x, 1, z, x, 3, z, 'bookshelf')
    g.table(14, 1, 10); g.chair(15, 1, 10, 'east'); g.box(12, 1, 13, 13, 1, 14, 'blue_carpet')
    g.put(15, 5, 12, 'dark_oak_planks'); g.put(15, 5, 13, 'dark_oak_planks'); g.put(15, 6, 12, 'candle[candles=2,lit=true]'); g.chair(16, 5, 12, 'east')
    g.put(6, 5, 14, 'bookshelf'); g.bed(14, 5, 15, 'west', 'blue')
    g.loot(15, 1, 14, 'west', 'town_shop')
    for x, z in ((6, 6), (14, 12), (10, 15), (6, 16), (14, 16)):
        g.lamp(x, 3, z)
    for x, z in ((4, 7), (16, 7), (8, 16)):
        g.put(x, 5, z, 'lantern')
    g.sign(9, 3, 0, 'north', 'name', 'OBSERVATORY'); g.put(9, 2, 0, '_')
    g.person(12, 1, 7)
    return g


def water_tower(g):
    """The town's water tower: a banded wooden tank on braced legs with a walk round it, up a ladder; the light on its cap
    is seen from outside town. 15 x 15."""
    import math
    c, a, b = 7, 3, 11
    for x in (a, b):
        for z in (a, b):
            g.put(x, 0, z, 'stone_bricks'); g.put(x, 1, z, 'stone_bricks'); g.box(x, 2, z, x, 10, z, 'stripped_spruce_log')
    for y in (5, 10):
        for i in range(a + 1, b):
            for k in (a, b):
                g.put(i, y, k, 'spruce_log[axis=x]'); g.put(k, y, i, 'spruce_log[axis=z]')
    for low in (1, 6):                         # braces: each rises from both legs to the beam over it
        for k, h in ((4, 1), (4, 2), (5, 2), (5, 3), (6, 3), (7, 3), (8, 3), (9, 3), (9, 2), (10, 2), (10, 1)):
            for at in (a, b):
                g.put(k, low + h, at, 'spruce_fence'); g.put(at, low + h, k, 'spruce_fence')
    deck = {(x, z) for x in range(15) for z in range(15) if math.hypot(x - c, z - c) <= 7.2}
    for x, z in deck:
        r = math.hypot(x - c, z - c)
        g.put(x, 11, z, 'spruce_planks')
        if any((x + dx, z + dz) not in deck for dx, dz in OUT.values()):
            g.put(x, 12, z, 'spruce_fence')
        for y in range(12, 18):
            if 3.6 < r <= 4.6:
                g.put(x, y, z, 'polished_blackstone' if y in (12, 17) else 'spruce_planks' if (x + z) % 3 else 'stripped_spruce_log')
            elif r <= 3.6:
                g.put(x, y, z, 'water' if y < 17 else 'spruce_planks')
        for i, rr in enumerate((5.2, 4.0, 2.8, 1.5)):
            if r <= rr:
                g.put(x, 18 + i, z, 'dark_oak_planks' if r <= rr - 1.2 else slab('dark_oak'))
    g.put(c, 22, c, 'dark_oak_fence'); g.put(c, 23, c, 'lantern')
    g.box(c, 1, c, c, 10, c, 'polished_blackstone_wall'); g.put(c, 0, c, 'stone_bricks')
    for y in range(1, 12):                     # the ladder up a front leg, to a gap in the rail
        g.put(a, y, a - 1, 'ladder[facing=north]')
    g.put(a, 12, a - 1, '.')
    for x, z in ((c, 1), (c, 13), (1, c), (13, c)):
        g.put(x, 13, z, 'lantern') if g.get(x, 12, z).endswith('fence') else None
    g.sign(c, 14, 2, 'north', 'name', 'TOWN|WATER', 'black', 'birch', False)
    return g


def radio_telescope(g):
    """A radio telescope: a white dish on a turning mount, tipped at the sky, its control hut humming. 19 x 19."""
    import math
    cx, cz = 9, 11
    g.box(5, 0, 7, 13, 0, 15, 'smooth_stone')
    for x in range(6, 13):
        for z in range(8, 15):
            r = math.hypot(x - cx, z - cz)
            if r <= 3.4:
                g.box(x, 1, z, x, 2, z, 'light_gray_concrete' if r > 2.4 else 'polished_deepslate')
                g.put(x, 3, z, slab('smooth_stone'))
    for x in (7, 11):
        g.box(x, 3, cz, x, 8, cz, 'light_gray_concrete'); g.put(x, 3, cz - 1, st('stone_brick', 'south')); g.put(x, 3, cz + 1, st('stone_brick', 'north'))
    g.box(8, 8, cz, 10, 8, cz, 'polished_deepslate')
    # The dish: a shallow bowl whose axis leans north and up.
    ax, ay, az = 0.0, .82, -.57
    bx, by, bz = 9, 9.2, 11.4
    for x in range(19):
        for y in range(6, 24):
            for z in range(19):
                px, py, pz = x - bx, y - by, z - bz
                h = px * ax + py * ay + pz * az
                r = math.sqrt(max(0, px * px + py * py + pz * pz - h * h))
                depth = r * r / 15.0
                if r <= 8.3 and depth - .1 <= h <= depth + 1.0:
                    g.put(x, y, z, 'white_concrete' if r < 7.4 else 'light_gray_concrete')
    # The feed: a slim mast at the focus, held by nothing but itself.
    for i in range(1, 7):
        x, y, z = 9, round(by + ay * i), round(bz + az * i)
        if g.get(x, y, z) in AIR:
            g.put(x, y, z, 'light_gray_concrete' if i < 6 else 'red_concrete')
    g.knit()
    for x in (8, 9, 10):                       # steps up to the mount
        g.put(x, 1, 6, st('stone_brick', 'south')); g.put(x, 0, 6, 'smooth_stone'); g.put(x, 1, 7, 'smooth_stone'); g.put(x, 2, 7, st('stone_brick', 'south'))
    # The control hut.
    g.shell(13, 1, 18, 5, 1, 3, corner=False, mat='white_concrete'); g.box(13, 0, 1, 18, 0, 5, 'smooth_stone')
    g.box(13, 4, 1, 18, 4, 5, slab('smooth_stone')); g.door(14, 1, 1, 'south', 'spruce'); g.window([(16, 1)], 2, h=1, sill=False); g.window([(18, 3)], 2, h=1, side='east', sill=False)
    g.put(17, 1, 4, 'lectern[facing=north]'); g.put(16, 1, 4, 'note_block[instrument=basedrum]'); g.put(15, 1, 4, 'barrel[facing=up]'); g.put(15, 2, 4, 'lantern')
    g.sign(15, 2, 0, 'north', 'name', 'DO NOT|TRANSMIT')
    g.yard([(14, 0)], 'stone_bricks')
    for x in range(0, 19):
        if x not in (13, 14, 15, 16, 17, 18):
            g.put(x, 1, 0, 'oak_fence')
    for z in range(1, 19):
        g.put(0, 1, z, 'oak_fence')
        if z > 5:
            g.put(18, 1, z, 'oak_fence')
    for x in range(1, 18):
        g.put(x, 1, 18, 'oak_fence')
    g.put(9, 1, 0, 'oak_fence_gate[facing=south]'); g.yard([(9, z) for z in range(0, 6)], 'stone_bricks')
    g.person(15, 1, 3)
    return g


# ============================================================================================================== the first town's own
def mark(g, x, y, z, name, what='air'):
    """A place for a later scene. `what` stands there now."""
    g.put(x, y, z, f'{what} @{name}')


def home_of(look):
    """The house behind the dome is plastered, over the same stone: grey brick made its rooms cells."""
    l = copy.copy(look)
    l.wall = l.plaster
    return l


def lab(g):
    """Guynorman's lab: the observatory to the block (town/LabGeometry, turning/Neighbour), a lamp on its dome, and behind it the
    two floors he and Lily live in. Nothing here says there is anything under it. 21 x 33.

    The kitchen is wide enough for nine round its table and a camera. From the middle of the table a line runs south over
    his chair to the wall at x 5 to 9, y 2 to 4, with nothing on it, in it or behind it but sky: a later step blows it out
    (lab_hole, lab_hole_patched)."""
    l = g.look
    observatory(g)
    g.put(12, 1, 7, '.'); g.put(14, 5, 15, 'spruce_planks'); g.put(13, 5, 15, 'spruce_planks'); g.put(14, 6, 15, 'candle[candles=3,lit=true]')
    # The lamp that sweeps the sky, on the back of the dome behind the slit (LabGeometry.LAMP).
    g.put(10, 16, 13, 'polished_deepslate'); g.put(10, 17, 13, 'sea_lantern')
    for x, z in ((9, 13), (11, 13), (10, 12), (10, 14)):
        g.put(x, 16, z, slab('deepslate_tile')); g.put(x, 17, z, 'light_gray_stained_glass_pane'); g.put(x, 18, z, slab('deepslate_tile'))
    g.put(10, 18, 13, 'deepslate_tiles')
    # The map room has floorboards by the table (LabGeometry.BOARDS), a shelf by the door, and seven of his nine clocks.
    g.box(13, 0, 5, 15, 0, 7, 'spruce_planks')
    g.put(12, 1, 3, 'spruce_planks'); mark(g, 12, 2, 3, 'photograph')
    for x, y in ((8, 3), (9, 3), (11, 3), (12, 3), (8, 2), (9, 2), (12, 2)):
        mark(g, x, y, 17, 'frame:clock:north')
    # His maps, on the straight stretches of the wall and rolled up in jars; shelves in the corners by the door.
    for z in (8, 9, 11, 12):
        mark(g, 17, 2, z, 'frame:map:west'); mark(g, 17, 3, z, 'frame:map:west')
    for z in (8, 9, 11, 12):
        mark(g, 3, 2, z, 'frame:map:east')
    for x, z in ((5, 5), (6, 4)):
        g.box(x, 1, z, x, 2, z, 'bookshelf')
    for x, z in ((4, 6), (16, 6), (16, 13)):
        g.put(x, 1, z, 'decorated_pot[facing=south]')
    g.box(4, 1, 13, 4, 1, 14, slab('spruce', True)); g.put(4, 2, 13, 'candle[candles=3,lit=true]'); g.chair(5, 1, 13, 'east')
    g.put(17, 1, 8, 'barrel[facing=up]'); g.put(17, 1, 12, 'barrel[facing=up]')
    g.lamp(15, 3, 9); g.lamp(6, 3, 13)
    # The ninth is a sundial.
    g.put(17, 0, 3, 'polished_andesite'); g.put(17, 1, 3, 'polished_tuff_wall'); g.put(17, 2, 3, 'daylight_detector')
    mark(g, 13, 1, 0, 'lily_waits')

    # ---- the house: walls, floors, roof
    x0, z0, x1, z1 = 1, 19, 19, 31
    g.look = l = home_of(l)
    g.shell(x0, z0, x1, z1, 0, 8)
    g.box(x0, 0, z0, x1, 0, z1, l.base); g.floor(2, 20, 18, 30, 0, 'oak_planks'); g.floor(2, 20, 18, 30, 5)
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                g.put(x, 1, z, l.base); g.put(x, 5, z, l.trim_block)
    for i in range(3):                         # a low roof, so the dome stands over it
        g.box(i, 9 + i, z0 + i, 20 - i, 9 + i, 32 - i, 'spruce_planks')
        for x in range(i, 21 - i):
            g.put(x, 9 + i, z0 + i, st(l.roof, 'south')); g.put(x, 9 + i, 32 - i, st(l.roof, 'north'))
        for z in range(z0 + i + 1, 32 - i):
            g.put(i, 9 + i, z, st(l.roof, 'east')); g.put(20 - i, 9 + i, z, st(l.roof, 'west'))
    g.box(3, 12, z0 + 3, 17, 12, 29, slab(l.roof)); g.box(4, 12, 23, 4, 14, 23, 'bricks'); g.put(4, 15, 23, 'brick_wall')
    # Through from the map room, and from the gallery over it.
    g.door(10, 1, 18, 'south'); g.put(10, 3, 18, l.trim_block); g.box(10, 1, 19, 10, 2, 19, '.'); g.put(10, 0, 18, l.base)
    g.put(10, 5, 17, st(l.wood, 'south')); g.put(10, 5, 18, l.trim_block); g.door(10, 6, 18, 'south'); g.box(10, 6, 19, 10, 8, 19, '.')

    # ---- the kitchen
    g.box(14, 1, 20, 14, 4, 30, l.plaster); g.door(14, 1, 22, 'east')
    g.kitchen(2, 7, 1, 20, 'north')
    g.window([(3, 19), (4, 19)], 2, side='north', sill=False)
    for pair in ((23, 24), (27, 28)):
        g.window([(1, z) for z in pair], 2, side='west')
    g.window([(2, 31), (3, 31)], 2, side='south', sill=False); g.window([(11, 31), (12, 31)], 2, side='south', sill=False)
    for z in (24, 25):
        g.put(5, 1, z, st('spruce', 'west', True)); g.put(9, 1, z, st('spruce', 'east', True)); g.box(6, 1, z, 8, 1, z, slab('spruce', True))
    g.put(5, 2, 24, 'candle[candles=3,lit=true]'); g.put(9, 2, 25, 'potted_oxeye_daisy'); g.put(6, 2, 25, 'flower_pot')
    mark(g, 7, 2, 24, 'table_middle'); mark(g, 8, 2, 24, 'table_dish')
    mark(g, 7, 1, 26, 'table_guynorman', st('spruce', 'south'))
    stand = ((5, 23), (7, 23), (9, 23), (4, 24), (4, 25), (10, 24), (10, 25))
    for x in range(3, 12):                     # a worn rug under it all
        for z in range(22, 28):
            rug = 'brown_carpet' if x in (3, 11) or z in (22, 27) else 'orange_carpet' if noise(x, 1, z, 9) < .3 else 'red_carpet'
            if (x, z) in stand:
                mark(g, x, 1, z, 'table_player', rug)
            elif not (5 <= x <= 9 and z in (24, 25)) and (x, z) != (7, 26):
                g.put(x, 1, z, rug)
    mark(g, 12, 1, 21, 'table_peter'); mark(g, 12, 1, 24, 'table_lily'); mark(g, 7, 3, 30, 'beam_wall')
    for z, what in ((25, 'potted_azure_bluet'), (26, 'potted_fern')):
        g.put(2, 3, z, trap('spruce', 'east', True, False)); g.put(2, 4, z, what)
    g.put(8, 1, 20, 'barrel[facing=south]'); g.put(8, 2, 20, 'potted_red_tulip'); g.put(2, 2, 20, 'decorated_pot[facing=south]'); g.put(5, 2, 20, 'candle[candles=2,lit=true]')
    mark(g, 13, 3, 26, 'frame:clock:west')
    g.put(13, 1, 28, 'barrel[facing=west]'); g.put(13, 1, 29, 'spruce_planks'); g.put(13, 2, 29, 'potted_fern'); g.put(13, 1, 30, 'barrel[facing=up]'); g.put(13, 2, 28, 'bookshelf')
    g.chair(2, 1, 30, 'west', 'dark_oak'); g.put(2, 1, 26, 'spruce_planks'); g.put(2, 2, 26, 'candle[candles=2,lit=true]')
    for x, z in ((4, 22), (11, 22), (4, 28), (11, 28)):
        g.lamp(x, 4, z)

    # ---- the scullery, where he mends radios, and the back door
    g.door(19, 1, 28, 'west'); g.window([(19, 23), (19, 24)], 2, side='east')
    g.loot(18, 1, 21, 'west', 'town_home'); g.put(18, 1, 20, 'barrel[facing=up]'); g.put(18, 2, 20, 'barrel[facing=west]'); g.put(17, 1, 20, 'hay_block')
    for x in (15, 16, 17):
        g.put(x, 1, 30, 'smooth_stone')
    g.put(15, 2, 30, 'note_block[instrument=basedrum]'); mark(g, 16, 2, 30, 'radios'); g.put(17, 2, 30, 'repeater[facing=south]'); g.chair(16, 1, 29, 'north')
    g.put(15, 1, 26, 'barrel[facing=east]'); g.put(15, 2, 26, 'lantern'); g.lamp(16, 4, 21); g.lamp(17, 4, 27)

    # ---- upstairs: a passage, his room, hers
    g.box(2, 6, 22, 18, 8, 22, l.plaster); g.box(9, 6, 23, 9, 8, 30, l.plaster)
    g.door(7, 6, 22, 'south'); g.door(12, 6, 22, 'south')
    g.window([(3, 19), (4, 19)], 7, side='north', sill=False); g.window([(16, 19), (17, 19)], 7, side='north', sill=False)
    g.box(2, 6, 20, 2, 7, 21, 'bookshelf'); g.box(18, 6, 20, 18, 7, 21, 'bookshelf'); g.lamp(5, 8, 20); g.lamp(15, 8, 20)
    # His: the bed he forgets to sleep in, and a desk with a drawer.
    g.bed(3, 6, 29, 'west', 'blue'); g.put(2, 6, 28, 'barrel[facing=up]'); g.put(2, 7, 28, 'candle[lit=true]')
    g.window([(1, 25), (1, 26)], 7, side='west'); g.window([(5, 31), (6, 31)], 7, side='south')
    g.box(5, 6, 30, 6, 6, 30, slab('dark_oak', True)); mark(g, 7, 6, 30, 'guynorman_drawer', 'barrel[facing=north]'); g.put(7, 7, 30, 'candle[candles=2,lit=true]'); g.chair(6, 6, 29, 'north', 'dark_oak')
    g.box(8, 6, 25, 8, 7, 27, 'bookshelf'); g.box(4, 6, 25, 6, 6, 27, 'gray_carpet'); g.put(2, 6, 23, 'barrel[facing=east]'); g.put(2, 7, 23, 'barrel[facing=east]'); g.lamp(5, 8, 26)
    # Lily's: her drawings on every wall.
    g.bed(17, 6, 29, 'east', 'yellow'); g.put(18, 6, 28, 'barrel[facing=up]'); g.put(18, 7, 30, '.')
    g.window([(13, 31), (14, 31)], 7, side='south'); g.window([(19, 26), (19, 27)], 7, side='east')
    g.box(13, 6, 30, 14, 6, 30, slab('birch', True)); mark(g, 14, 7, 30, 'lily_notebook'); g.put(13, 7, 30, 'candle[candles=2,lit=true]'); g.chair(13, 6, 29, 'north', 'birch')
    for x, y, z, what in ((14, 7, 23, 'lily_dome:south'), (17, 7, 23, 'lily_compasses:south'), (10, 7, 23, 'lily_scarf:south'),
                          (17, 7, 30, 'lily_tall:north'), (11, 7, 30, 'lily_dad:north'), (18, 7, 24, 'lily_lights:west'), (18, 7, 28, 'lily_cat:west'),
                          (10, 7, 27, 'lily_mill:east')):
        mark(g, x, y, z, 'painting:' + what)
    g.box(13, 6, 25, 15, 6, 27, 'yellow_carpet'); g.put(10, 6, 30, 'bookshelf'); g.put(10, 6, 29, 'white_wool'); g.lamp(12, 8, 25); g.lamp(16, 8, 28)
    g.put(14, 6, 26, 'yellow_carpet @lily_room')
    return g


def lab_hole(g, patched=False):
    """The kitchen's back wall once something has gone through it: cells x 4 to 10, y 1 to 5, z 30 to 32 of `lab`
    (town/LabWall puts it there, and puts the wall back). Patched, a tarpaulin hangs over the outside of it."""
    l = home_of(g.look)
    at = lambda x, y, z, what: g.put(x - 4, y - 1, z - 30, what)
    gone = {(6, 2), (7, 2), (8, 2), (5, 3), (6, 3), (7, 3), (8, 3), (9, 3), (6, 4), (7, 4), (8, 4)}
    for x in range(4, 11):
        for y in range(1, 6):
            at(x, y, 31, l.base if y == 1 else l.trim_block if y == 5 else '.' if (x, y) in gone else l.wall)
    # Broken edges, burnt where it was hottest.
    at(5, 2, 31, st('dark_oak', 'west')); at(9, 2, 31, st('dark_oak', 'east')); at(5, 4, 31, st('dark_oak', 'west', True)); at(9, 4, 31, st('dark_oak', 'east', True))
    at(7, 1, 31, 'blackstone'); at(6, 1, 31, 'cobbled_deepslate'); at(4, 3, 31, 'blackstone'); at(10, 3, 31, 'cobbled_deepslate'); at(7, 5, 31, 'blackstone')
    if not patched:
        at(6, 1, 32, slab('tuff_brick')); at(8, 1, 32, st('tuff_brick', 'east')); at(9, 1, 32, slab('cobbled_deepslate')); at(8, 1, 30, slab('tuff_brick')); at(5, 1, 30, slab('cobbled_deepslate'))
    else:
        for x in range(4, 11):
            for y in range(2, 6):
                at(x, y, 32, 'spruce_planks' if y == 5 else 'green_wool' if (x + y) % 5 else 'green_terracotta')
        for x in (4, 7, 10):
            at(x, 1, 32, 'spruce_fence')
    return g


def lab_below(g):
    """What is under the lab, on its own grid (town/Downstairs): layer 0 is nine blocks under the lab's ground. Two lit rooms, and a
    ladder up a shaft to a trapdoor under the map table's boards. It is sealed until Chapter Two: no block here may be one
    that ore, a geode or a cave replaces. 21 x 33 x 9."""
    brick = lambda x, y, z: 'cracked_deepslate_bricks' if noise(x, y, z, 21) < .12 else 'deepslate_bricks'
    for za, zb in ((3, 18), (18, 30)):
        for x in range(2, 19):
            for z in range(za, zb + 1):
                for y in range(6):
                    edge = x in (2, 18) or z in (za, zb)
                    if y == 0:
                        g.put(x, y, z, 'polished_deepslate' if (x + z) % 2 else 'deepslate_tiles')
                    elif y == 5:
                        g.put(x, y, z, 'deepslate_tiles')
                    elif edge:
                        g.put(x, y, z, 'polished_deepslate' if y == 4 or x in (2, 18) and z in (3, 18, 30) else brick(x, y, z))
                    else:
                        g.put(x, y, z, '.')
    # The way up.
    for y in (6, 7, 8):
        for x in (13, 14, 15):
            for z in (5, 6, 7):
                if (x, z) != (14, 6):
                    g.put(x, y, z, brick(x, y, z))
    g.box(15, 1, 6, 15, 4, 6, 'polished_deepslate')
    for y in range(1, 8):
        g.put(14, y, 6, 'ladder[facing=west]')
    g.put(14, 8, 6, 'spruce_trapdoor[facing=west,half=top,open=false]')
    mark(g, 13, 1, 6, 'downstairs_foot')
    # The first room: the masts and how to turn what comes; everyone he has watched, and what they can do; files, a desk.
    mark(g, 3, 2, 8, 'painting:plan_masts:east'); mark(g, 3, 2, 14, 'painting:plan_turning:east')
    for z in range(6, 11):
        g.put(3, 1, z, slab('dark_oak', True))
    for x, y, what in ((4, 3, 'subject_fire'), (4, 2, 'subject_bolt'), (6, 2, 'subject_flight'), (7, 3, 'subject_bolt'), (12, 2, 'subject_blood'), (13, 3, 'subject_fire'),
                       (14, 2, 'subject_flight'), (15, 3, 'subject_bolt'), (16, 2, 'subject_blood')):
        mark(g, x, y, 17, f'painting:{what}:north')
    for z in range(9, 16):
        g.box(17, 1, z, 17, 3, z, 'barrel[facing=west]' if z % 3 else 'bookshelf')
    for x in range(8, 12):
        g.put(x, 1, 10, slab('dark_oak', True))
    g.put(8, 2, 10, 'lantern'); g.put(9, 2, 10, 'white_carpet'); g.put(11, 2, 10, 'candle[candles=3,lit=true]'); g.chair(10, 1, 11, 'south', 'dark_oak')
    mark(g, 10, 2, 10, 'downstairs_papers')
    g.box(8, 1, 13, 12, 1, 15, 'gray_carpet')
    for x, z in ((5, 6), (10, 5), (5, 12), (10, 8), (10, 14), (15, 11), (5, 16), (15, 16)):
        g.lamp(x, 4, z)
    g.door(10, 1, 18, 'south')
    # The second: a chair with straps under a light, a small table by it with an empty dish, jars.
    g.box(8, 0, 22, 12, 0, 26, 'smooth_stone')
    mark(g, 10, 1, 24, 'downstairs_chair', st('dark_oak', 'south'))
    g.box(10, 1, 25, 10, 2, 25, 'stripped_dark_oak_log'); g.put(9, 2, 25, 'tripwire_hook[facing=west]'); g.put(11, 2, 25, 'tripwire_hook[facing=east]')
    g.put(9, 1, 24, trap('dark_oak', 'west')); g.put(11, 1, 24, trap('dark_oak', 'east'))
    g.put(13, 1, 24, slab('dark_oak', True)); mark(g, 13, 2, 24, 'downstairs_dish', 'flower_pot')
    for z in range(20, 29):
        g.put(3, 1, z, 'smooth_stone'); g.put(3, 3, z, trap('dark_oak', 'east', True, False))
        g.put(3, 2, z, ('glass', 'light_blue_stained_glass', 'flower_pot', 'lime_stained_glass', 'white_candle[candles=2]')[z % 5])
    for x in (13, 14, 15, 16):
        g.put(x, 1, 29, 'barrel[facing=north]'); g.put(x, 2, 29, 'barrel[facing=north]' if x % 2 else 'decorated_pot[facing=north]')
    g.loot(17, 1, 20, 'west', 'town_shop')
    mark(g, 6, 2, 29, 'painting:subject_blood:north'); mark(g, 17, 2, 25, 'painting:subject_flight:west')
    for x, z in ((10, 24), (5, 21), (15, 21), (5, 27), (15, 27)):
        g.lamp(x, 4, z)
    return g


def general_store(g):
    """The general store: PETRELLI & BENNET if Peter is in this world (a later step writes the sign and the note on the door).
    Forty-one years of an old man keeping things. Its door is at its east end, so the lot kept past it is the next thing on
    the street; the bench by it has nothing over it but sky. 15 x 16."""
    l, W, back = g.look, 14, 15
    g.box(0, 0, 0, W, 0, 1, 'dark_oak_planks')
    g.shell(0, 2, W, back, 0, 8)
    g.box(0, 0, 2, W, 0, back, l.base); g.floor(1, 3, 13, 14, 0); g.floor(1, 3, 13, 14, 5)
    for x in range(0, W + 1):
        for z in (2, back):
            g.put(x, 1, z, l.base); g.put(x, 5, z, l.trim_block)
    # ---- the front
    for x in range(1, 14):
        g.put(x, 4, 2, l.trim_block)
    for x in (1, 2, 3, 4, 5, 6, 8, 9, 10):
        g.box(x, 2, 2, x, 3, 2, 'glass_pane')
    g.box(7, 1, 2, 7, 4, 2, l.corner); g.box(11, 1, 2, 11, 4, 2, l.corner); g.box(13, 1, 2, 13, 4, 2, l.corner)
    g.door(12, 1, 2, 'south'); g.put(12, 3, 2, 'glass_pane'); g.put(12, 0, 2, 'dark_oak_planks')
    for x in range(0, 5):
        g.put(x, 4, 1, st(('red_nether_brick', 'smooth_sandstone')[x % 2], 'south'))
    for x in (5, 6, 7):
        mark(g, x, 4, 1, 'shop_sign', 'dark_oak_wall_sign[facing=north]')
    mark(g, 11, 2, 1, 'shop_note'); mark(g, 12, 1, 1, 'shop_doorway')
    for x in (8, 9, 10):
        mark(g, x, 1, 1, 'shop_bench', st('spruce', 'south'))
    g.put(1, 1, 1, 'barrel[facing=up]'); g.put(2, 1, 1, 'pumpkin'); g.put(0, 1, 1, 'composter[level=6]'); g.put(4, 1, 1, 'hay_block'); g.put(13, 3, 1, 'lantern[hanging=true]'); g.put(13, 4, 1, slab('dark_oak'))
    # ---- the shop floor: his counter west, shelves on every wall, room for everyone to stand
    g.box(1, 1, 9, 13, 4, 9, l.plaster); g.door(7, 1, 9, 'south')
    goods = ('barrel[facing=east]', 'bookshelf', 'barrel[facing=east]', 'red_wool', 'barrel[facing=east]', 'decorated_pot[facing=east]')
    for i, z in enumerate(range(3, 9)):
        g.put(1, 1, z, goods[i]); g.put(1, 2, z, trap('spruce', 'east', True, False)); g.put(1, 3, z, ('lantern', 'potted_fern', 'flower_pot', 'candle[candles=3]', 'glass', 'potted_cactus')[i])
    for x, what in ((2, 'barrel[facing=north]'), (3, 'crafting_table'), (4, 'barrel[facing=north]')):
        g.put(x, 1, 8, what); g.put(x, 3, 8, trap('spruce', 'north', True, False))
    g.put(2, 2, 8, 'white_wool'); g.put(4, 2, 8, 'lantern')
    for z in (4, 5, 6, 7):
        g.put(5, 1, z, 'spruce_planks' if z % 2 else 'dark_oak_planks')
    g.put(5, 2, 4, 'cake'); g.put(5, 2, 7, 'candle[candles=2,lit=true]')
    mark(g, 4, 1, 6, 'shop_counter')
    for x in range(2, 7):                      # the window
        g.put(x, 1, 3, ('hay_block', 'pumpkin', 'blue_wool', 'barrel[facing=up]', 'melon')[x - 2])
    g.put(4, 2, 3, 'potted_red_tulip')
    for x, a, b in ((9, 'barrel[facing=north]', 'barrel[facing=north]'), (10, 'hay_block', 'potted_dead_bush'), (11, 'barrel[facing=north]', 'orange_wool'), (12, 'oak_log[axis=x]', 'spruce_log[axis=x]'), (13, 'barrel[facing=west]', 'barrel[facing=west]')):
        g.put(x, 1, 8, a); g.put(x, 2, 8, b)
    g.put(9, 3, 8, 'lantern'); g.put(13, 3, 8, 'decorated_pot[facing=west]'); g.put(11, 3, 8, trap('spruce', 'north', True, False))
    for x, what in ((5, 'decorated_pot[facing=north]'), (6, 'potted_brown_mushroom'), (8, 'decorated_pot[facing=north]'), (10, 'glass'), (12, 'white_wool')):
        g.put(x, 3, 8, trap('spruce', 'north', True, False)); g.put(x, 4, 8, what)
    g.put(8, 1, 8, 'barrel[facing=up]'); g.put(8, 2, 8, 'potted_cornflower')
    mark(g, 6, 2, 8, 'frame:spyglass:north'); mark(g, 1, 4, 5, 'frame:clock:east')
    g.put(11, 1, 5, 'barrel[facing=up]'); g.put(11, 2, 5, 'decorated_pot[facing=west]'); g.put(11, 1, 6, 'hay_block'); g.put(11, 2, 6, 'potted_allium')   # in the middle of the floor
    for z, a, b in ((7, 'yellow_wool', 'light_gray_wool'), (6, 'barrel[facing=west]', 'ladder[facing=west]'), (5, 'smooth_stone', 'grindstone[face=floor,facing=west]')):
        g.put(13, 1, z, a); g.put(13, 2, z, b)
    # The things that fell, apart from the rest, by the window at the door.
    for x in (8, 9, 10):
        g.put(x, 1, 3, slab('dark_oak', True))
    g.put(8, 2, 3, 'chipped_anvil[facing=west]'); mark(g, 9, 2, 3, 'fallen_shelf'); g.put(10, 2, 3, 'purpur_slab[type=bottom]')
    mark(g, 7, 3, 3, 'frame:compass:south'); mark(g, 7, 2, 3, 'frame:music_disc_13:south'); mark(g, 11, 3, 3, 'frame:bell:south')
    for x, z in ((7, 4), (7, 5), (7, 6), (7, 7), (9, 5), (9, 6), (9, 7)):
        mark(g, x, 1, z, 'shop_player')
    for x, z in ((3, 5), (9, 6), (12, 4)):
        g.lamp(x, 4, z)
    # ---- the back room, and the stairs
    g.flight_x(8, 14, 0, 5, fill='spruce_planks')
    g.door(2, 1, back, 'south', hinge='right')
    g.box(12, 1, 10, 13, 2, 11, 'barrel[facing=west]'); g.put(12, 3, 10, 'hay_block'); g.put(11, 1, 10, 'white_wool'); g.put(10, 1, 10, 'barrel[facing=up]'); g.put(10, 2, 10, 'lantern')
    g.loot(1, 1, 10, 'east', 'town_shop'); g.put(1, 1, 11, 'barrel[facing=east]'); g.put(1, 2, 11, 'barrel[facing=up]'); g.put(1, 1, 12, 'bookshelf'); g.put(1, 2, 12, 'bookshelf')
    g.table(5, 1, 13); g.chair(4, 1, 13, 'west'); g.chair(6, 1, 13, 'east'); g.box(3, 1, 11, 6, 1, 12, 'red_carpet')
    g.put(4, 1, 12, 'red_carpet @shop_lily'); g.window([(5, back), (6, back)], 2, side='south', sill=False)
    g.lamp(4, 4, 12); g.lamp(9, 4, 11)
    # ---- upstairs: his sitting room over the street, his bedroom behind
    g.gable_z(0, W, 2, back, 9, 2, back)
    for i in range(7):                         # inside walls, up to the rafters
        for x in range(1 + i, 14 - i):
            g.put(x, 9 + i, 9, l.plaster)
        g.box(7, 9 + i, 10, 7, 9 + i, 14, l.plaster)
    g.box(1, 6, 9, 13, 8, 9, l.plaster); g.door(10, 6, 9, 'north'); g.box(7, 6, 10, 7, 8, 14, l.plaster); g.door(7, 6, 11, 'west')
    for x in range(8, 12):
        g.put(x, 6, 13, 'spruce_fence')
    for z in (5, 12):
        for x in range(1, 14):
            if x != 7 or z == 5:
                g.put(x, 9, z, 'stripped_spruce_log[axis=x]')
    for x, z in ((4, 5), (10, 5), (4, 12), (10, 12)):
        g.lamp(x, 8, z)
    g.window([(3, 2), (4, 2)], 7, shutters='dark_oak'); g.window([(10, 2), (11, 2)], 7, shutters='dark_oak'); g.window([(7, 2)], 11, h=2, sill=False)
    g.window([(3, back), (4, back)], 7, side='south', sill=False); g.window([(11, back)], 7, side='south', sill=False)
    g.kitchen(2, 5, 6, 8); g.table(4, 6, 4); g.chair(3, 6, 4, 'west'); g.chair(5, 6, 4, 'east')
    g.chair(12, 6, 4, 'east', 'dark_oak'); g.put(12, 6, 3, 'barrel[facing=up]'); g.put(12, 7, 3, 'candle[lit=true]'); g.box(9, 6, 4, 11, 6, 6, 'red_carpet'); g.box(13, 6, 6, 13, 7, 8, 'bookshelf')
    mark(g, 8, 7, 8, 'painting:claire_smile:north'); mark(g, 12, 7, 8, 'painting:claire_hands:north')
    g.bed(2, 6, 13, 'south', 'green'); g.put(1, 6, 14, 'barrel[facing=up]'); g.put(1, 7, 14, 'candle[candles=2,lit=true]'); mark(g, 1, 7, 11, 'painting:claire_asleep:east')
    g.put(6, 6, 14, 'barrel[facing=north]'); g.put(6, 7, 14, 'barrel[facing=north]'); g.box(3, 6, 11, 5, 6, 12, 'brown_carpet')
    return g


def barn(g):
    """Peter's barn, out in the wheat (town/Barn puts it up; it is no lot of the town). Its long west wall is nine years of
    drawings of Claire. Rows 0 to 2 are the ground outside its doors. 15 x 22."""
    l = g.look
    g.shell(1, 4, 13, 20, 0, 5)
    g.box(1, 0, 4, 13, 0, 20, l.base)
    for x in range(2, 13):
        for z in range(5, 20):
            g.put(x, 0, z, 'spruce_planks' if z >= 12 else 'coarse_dirt' if noise(x, 0, z, 3) < .6 else 'dirt_path' if noise(x, 0, z, 4) < .3 else 'rooted_dirt')
    for x in range(1, 14):
        for z in range(4, 21):
            if x in (1, 13) or z in (4, 20):
                g.put(x, 1, z, l.base)
    g.gable_z(0, 14, 3, 21, 5, 4, 20)
    for z in (4, 8, 12, 16, 20):               # posts and tie beams
        g.box(1, 1, z, 1, 5, z, l.corner); g.box(13, 1, z, 13, 5, z, l.corner)
        if z in (8, 16):
            for x in range(2, 13):
                g.put(x, 6, z, 'stripped_spruce_log[axis=x]')
    # The doors, framed in white, and the loft's hatch over them.
    g.box(6, 1, 4, 9, 3, 4, l.trim_block); g.door(7, 1, 4, 'south', hinge='right'); g.door(8, 1, 4, 'south')
    for x in (5, 10):
        for y in (1, 2):
            g.put(x, y, 3, trap('birch', 'north'))
    g.box(6, 6, 4, 8, 8, 4, l.trim_block); g.put(7, 7, 4, trap('spruce', 'north', False, True)); g.put(7, 6, 4, trap('spruce', 'north', False, True))
    for z in (6, 10):
        g.window([(13, z)], 2, h=2, side='east', sill=False)
    g.window([(7, 20)], 7, h=2, side='south', sill=False)
    # The loft, a ladder up to it, and beds for eight.
    g.box(2, 4, 12, 12, 4, 19, 'spruce_planks')
    for x in range(2, 13):
        g.put(x, 5, 12, 'spruce_fence')
    g.hatch(12, 1, 4, 14, 'west')
    for i, x in enumerate((4, 6, 8, 10)):
        g.bed(x, 1, 18, 'south', ('brown', 'red', 'gray', 'green')[i]); g.bed(x, 5, 18, 'south', ('green', 'gray', 'brown', 'red')[i])
        g.put(x + 1, 1, 19, 'barrel[facing=up]' if i % 2 else 'hay_block'); g.put(x + 1, 5, 19, 'hay_block' if i % 2 else 'barrel[facing=up]')
    g.put(3, 5, 14, 'hay_block'); g.put(4, 5, 14, 'hay_block'); g.put(3, 6, 14, 'hay_block'); g.put(3, 5, 15, 'hay_block')
    # Below: a table and a place for a lamp, a chest, hay, and the drawings.
    for x in (9, 10):
        g.put(x, 1, 8, slab('spruce', True))
    mark(g, 9, 2, 8, 'barn_lamp'); g.chair(8, 1, 8, 'west'); g.chair(11, 1, 8, 'east'); g.chair(10, 1, 9, 'south'); g.chair(9, 1, 7, 'north')
    mark(g, 12, 1, 6, 'barn_chest', 'chest[facing=west]')
    g.box(12, 1, 10, 12, 2, 11, 'hay_block'); g.put(11, 1, 11, 'hay_block'); g.put(12, 1, 12, 'cauldron')
    for y, z, what in ((3, 5, 'claire_smile'), (2, 6, 'claire_away'), (2, 9, 'claire_large'), (3, 11, 'claire_asleep'), (2, 11, 'claire_smile'), (2, 13, 'claire_back'),
                       (3, 15, 'claire_hands'), (2, 15, 'claire_eyes'), (3, 17, 'claire_away'), (2, 17, 'claire_asleep'), (2, 18, 'claire_back')):
        mark(g, 2, y, z, f'painting:{what}:east')
    for x, y, z in ((6, 5, 8), (4, 3, 13), (9, 3, 15), (4, 5, 16), (10, 5, 16)):
        g.lamp(x, y, z)
    for x, z in ((3, 1), (5, 1), (7, 0), (9, 1), (11, 1), (5, 2), (7, 2), (9, 2)):
        mark(g, x, 1, z, 'barn_arrive')
    mark(g, 7, 1, 6, 'barn_peter')
    return g


def picture_house(g, fallen=False):
    """The picture house next to the general store, a year from finished (town/PictureHouse puts it up on its lot, once, and
    swaps the fallen state in). Its front four rows are a footpath under scaffolding, open to the sky in the middle where a
    hoist lifts the steel: a load of girders hangs over it there until the story drops it (reborn/GirdersGeometry has the same
    cells: change both). Fallen, the load lies on the broken paving behind barriers. Nothing here reaches past the lot. 17 x 17."""
    l = g.look
    rod = lambda axis: f'heroesevolved:girder[axis={axis}]'
    # ---- the ground: the footpath, then what will be the foyer and the hall
    for x in range(17):
        for z in range(17):
            g.put(x, 0, z, ('polished_andesite' if (x + z) % 2 else 'smooth_stone') if z < 4 else 'stone_bricks' if z == 4 else
                  'smooth_stone' if 1 <= x <= 15 and 5 <= z <= 8 and noise(x, 0, z, 2) < .8 else 'gravel' if noise(x, 0, z, 3) < .35 else 'coarse_dirt')
    # ---- walls as far as they have got: up to the sills on the right, to the parapet on the left
    def height(x, z):
        if z == 5:
            return (9, 9, 9, 8, 0, 0, 0, 0, 0, 0, 0, 7, 6, 6, 5)[x - 1]
        if x == 1:
            return 9 - (z - 5) // 3
        if x == 15:
            return 5 - (z - 5) // 4
        return 9
    for x in range(1, 16):
        for z in range(5, 17):
            if x not in (1, 15) and z not in (5, 16):
                continue
            for y in range(1, height(x, z) + 1):
                g.wall(x, y, z, l.base if y == 1 else 'mud_bricks' if z == 16 and noise(x, y, z, 6) < .1 else l.wall)
    # The front's stone: pilasters either side of the way in, a course over the shop line.
    for x in (4, 12):
        g.box(x, 1, 5, x, 8 if x == 4 else 6, 5, l.trim_block)
    for x in range(1, 4):
        g.put(x, 5, 5, l.trim_block)
    for x in (2, 14):                          # poster cases with nothing in them yet
        for y in (2, 3):
            g.put(x, y, 5, 'black_concrete'); g.put(x, y, 4, 'glass_pane')
    # ---- the steel: posts, a ring at the first floor, half of one at the roof
    for x, z, top in ((4, 6, 12), (12, 6, 12), (4, 11, 12), (12, 11, 8), (4, 15, 12), (12, 15, 12)):
        g.box(x, 1, z, x, top, z, rod('y'))
    for x in range(5, 12):
        for y, z in ((7, 6), (12, 6), (7, 11), (7, 15), (12, 15)):
            g.put(x, y, z, rod('x'))
    for z in range(7, 15):
        if z != 11:
            g.put(4, 7, z, rod('z')); g.put(4, 12, z, rod('z'))
            if z < 11:
                g.put(12, 7, z, rod('z'))
    for z in (13, 14):
        g.put(12, 12, z, rod('z'))
    # The canopy's frame over the way in, and planks laid across the steel to work from.
    for x in range(5, 12):
        g.put(x, 5, 5, rod('x'))
    for x in range(5, 8):
        for z in range(7, 11):
            g.put(x, 8, z, slab('spruce'))
    g.put(5, 8, 11, slab('spruce')); g.box(2, 8, 6, 3, 8, 8, slab('spruce'))
    # The screen is up already: the first thing they built.
    g.box(4, 3, 16, 12, 8, 16, 'black_concrete'); g.box(5, 4, 16, 11, 7, 16, 'white_concrete')
    # ---- the hoist: two girders out over the path from the roof steel, a wheel between their ends
    for z in range(1, 6):
        g.put(8, 13, z, rod('z'))
    for z in range(6, 12):
        g.put(8, 13, z, rod('z'))
    g.put(8, 12, 11, rod('y')); g.box(8, 8, 11, 8, 11, 11, rod('y'))
    g.put(8, 12, 2, 'grindstone[face=ceiling,facing=east]')
    g.put(8, 14, 9, 'barrel[facing=up]'); g.put(8, 14, 10, 'barrel[facing=up]')     # what holds its tail down
    if not fallen:
        g.put(8, 11, 2, 'chain[axis=y]')
        for x in range(5, 12):
            for z in (1, 2):
                for y in (9, 10):
                    g.put(x, y, z, rod('x'))
    # ---- scaffolding over the path: two bays, and the middle open under the hoist
    for x0, x1 in ((0, 3), (13, 16)):
        for x in (x0, x1):
            for z in (0, 4):
                for y in range(1, 12 if x0 == 0 else 8):
                    if g.outside(x, y, z) or y > 1:
                        g.put(x, y, z, 'spruce_fence')
        for deck in ((4, 8) if x0 == 0 else (4,)):
            for x in range(x0, x1 + 1):
                for z in range(0, 5):
                    g.put(x, deck, z, 'spruce_planks' if (x in (x0, x1) and z in (0, 4)) else slab('spruce', True))
                if x not in (x0, x1):
                    g.put(x, deck + 1, 0, 'spruce_fence')
    g.box(2, 5, 4, 2, 7, 4, '.')
    for y in range(5, 8):                      # a ladder between its decks, on the wall
        g.put(1, y, 4, 'ladder[facing=north]')
    g.put(1, 8, 4, 'spruce_trapdoor[facing=south,half=top,open=false]')
    g.put(1, 5, 1, 'barrel[facing=up]'); g.put(2, 9, 2, 'cauldron'); g.put(1, 9, 1, 'bricks'); g.put(1, 9, 2, slab('brick')); g.put(14, 5, 2, 'bricks'); g.put(15, 5, 2, 'brick_slab[type=bottom]')
    for x in (1, 15):
        g.put(x, 4, 2, 'spruce_planks'); g.lamp(x, 3, 2)
    # ---- what they work with
    g.box(2, 1, 8, 3, 1, 9, 'bricks'); g.put(2, 2, 8, 'bricks'); g.put(3, 2, 9, slab('brick')); g.put(2, 2, 9, slab('brick'))
    g.box(13, 1, 8, 14, 1, 9, 'white_concrete_powder'); g.put(14, 2, 9, 'white_concrete_powder'); g.put(13, 1, 10, 'cauldron'); g.put(14, 1, 11, 'barrel[facing=up]')
    g.put(2, 1, 11, 'spruce_planks'); g.put(2, 1, 12, 'spruce_planks'); g.put(2, 2, 11, slab('spruce')); g.put(2, 1, 13, 'crafting_table')
    for i, x in enumerate((6, 7, 9, 10)):      # the seats have come, and stand about in their paper
        g.put(x, 1, 12 + i % 2, st('dark_oak', 'south'))
    for x in range(5, 11):
        g.put(x, 1, 9, rod('x'))
    for x in range(6, 11):
        g.put(x, 1, 8, rod('x'))
    if fallen:
        # Where it came down: the paving stove in, the load across it, one end up on the kerb of the hole.
        for x in range(4, 13):
            for z in range(0, 4):
                r = abs(x - 8) / 4.6 + abs(z - 1.5) / 3.2
                if r < 1.05:
                    g.put(x, 0, z, 'coarse_dirt' if r < .55 else 'cracked_stone_bricks' if noise(x, 0, z, 8) < .5 else 'cobblestone')
        for x in range(5, 12):
            g.put(x, 1, 1, rod('x'))
        for x in range(6, 12):
            g.put(x, 1, 3, rod('x'))
        for x in range(4, 9):
            g.put(x, 2, 1, rod('x'))
        g.put(12, 1, 2, slab('cobblestone')); g.put(4, 1, 3, slab('cobblestone')); g.put(8, 1, 0, slab('stone_brick')); g.put(8, 1, 2, 'chain[axis=x]'); g.put(9, 1, 2, 'chain[axis=x]')
        for x in (3, 13):                      # closed off
            for z in (1, 2, 3):
                g.put(x, 1, z, 'birch_fence')
            g.put(x, 2, 2, 'lantern')
    else:
        # Everyone's places for it (reborn/Girders): Lily under the load, where she is carried to, and those she is talking to.
        mark(g, 8, 1, 2, 'girders_lily'); mark(g, 13, 1, 2, 'girders_safe')
        for x, z in ((3, 2), (3, 3), (2, 1), (3, 1), (2, 3), (1, 2), (1, 3)):
            mark(g, x, 1, z, 'girders_player')
    mark(g, 14, 1, 3, 'girders_peter')
    return g


class Changes(Town):
    """Only what is different in a building since it was drawn: '_' for the rest (town/LabWreck puts it over the building, and the
    building back). Its stairs and panes were joined up in the whole of it, so not again."""

    def __init__(self, w, h, d, before, after):
        super().__init__(w, h, d, 'grey')
        for whole in (before, after):
            whole.shapes(); whole.connect()
        for y in range(h):
            for z in range(d):
                for x in range(w):
                    if before.get(x, y, z) != after.get(x, y, z):
                        self.put(x, y, z, after.get(x, y, z))

    def shapes(self): pass
    def connect(self): pass


def remains(kind, shape, facing='north'):
    return f'heroesevolved:{kind}[facing={facing},shape={shape}]'


def china(which, facing='north'): return remains('floor_litter', which, facing)
def papers(which, facing='north'): return remains('floor_litter', 2 + which, facing)


def lab_wrecked():
    """The ground floor of the lab once he has thrown everybody out (reborn/Supper) and been left alone in it: the map room and the
    kitchen. Upstairs he has touched nothing, and at the table one place is still laid. A frame marked @emptied has lost what was in it."""
    before, g = lab(Town(21, 20, 33, 'grey')), lab(Town(21, 20, 33, 'grey'))
    # ---- the map room: the table is off the hatch, the boards are up, and the ladder goes down
    for x, z in ((15, 7), (13, 10), (5, 13), (16, 6), (4, 6)):
        g.put(x, 1, z, '.')
    g.put(14, 1, 6, '.'); g.put(14, 0, 6, 'ladder[facing=west]'); g.put(13, 0, 7, slab('spruce')); g.put(15, 0, 5, slab('spruce'))
    g.put(12, 1, 8, trap('spruce', 'east', False, False)); g.put(11, 1, 5, trap('spruce', 'north', False, False)); g.put(16, 1, 8, trap('spruce', 'west', False, True))
    g.put(11, 1, 7, 'cartography_table'); g.put(13, 2, 10, '.'); g.put(14, 1, 10, st('spruce', 'north', True)); g.put(12, 1, 11, trap('spruce', 'south', False, False))
    for x, z in ((5, 5), (6, 4)):
        g.put(x, 2, z, '.')
    g.put(5, 1, 5, 'chiseled_bookshelf[facing=south,slot_1_occupied=true,slot_4_occupied=true]'); g.put(7, 1, 5, papers(0)); g.put(6, 1, 6, papers(1, 'east'))
    g.put(5, 1, 15, '.'); g.put(5, 2, 15, '.') if g.get(5, 2, 15) == 'bookshelf' else None
    g.put(4, 2, 13, '.'); g.put(6, 1, 12, st('spruce', 'west', True)); g.put(6, 1, 14, papers(1)); g.put(5, 1, 11, papers(0, 'west')); g.put(13, 1, 3, papers(0, 'south'))
    g.put(8, 1, 14, papers(1, 'south')); g.put(12, 1, 14, papers(0, 'east')); g.put(15, 1, 12, papers(1, 'west'))
    for x, y in ((8, 3), (9, 3), (11, 3), (12, 3), (8, 2), (9, 2), (12, 2)):
        mark(g, x, y, 17, 'emptied')
    for x, y, z in ((17, 2, 8), (17, 3, 9), (17, 2, 11), (17, 3, 12), (3, 2, 9), (3, 2, 11)):
        mark(g, x, y, z, 'emptied')

    # ---- the kitchen: the table, but for the end where she sits
    for x in (5, 6, 7):
        for z in (24, 25):
            g.put(x, 1, z, '.'); g.put(x, 2, z, '.')
    mark(g, 7, 2, 24, 'table_middle'); g.put(7, 1, 26, '.')
    g.put(8, 1, 24, st('spruce', 'west', True)); g.put(8, 1, 25, st('spruce', 'west', True))
    mark(g, 9, 2, 24, 'table_laid'); g.put(9, 2, 25, 'potted_oxeye_daisy')
    g.put(10, 1, 24, st('spruce', 'east'))     # and her chair at it (reborn/Supper has it there while he waits)
    g.put(5, 1, 25, st('spruce', 'north')); g.put(6, 1, 25, china(0)); g.put(6, 1, 24, china(1, 'east')); g.put(5, 1, 24, china(1)); g.put(7, 1, 26, china(0, 'south')); g.put(7, 1, 24, china(1, 'west'))
    g.put(11, 1, 29, st('spruce', 'east', True)); g.put(4, 1, 29, china(0, 'east')); g.put(12, 1, 29, china(1)); g.put(8, 1, 21, china(0, 'west')); g.put(6, 1, 21, china(1, 'south'))
    g.put(2, 2, 20, '.'); g.put(5, 2, 20, '.'); g.put(8, 2, 20, '.'); g.put(2, 2, 26, '.')
    g.put(2, 3, 25, trap('spruce', 'east', True, True)); g.put(2, 4, 25, '.'); g.put(2, 4, 26, '.')
    g.put(13, 1, 28, 'barrel[facing=west,open=true]'); g.put(13, 2, 28, 'chiseled_bookshelf[facing=west,slot_0_occupied=true]'); g.put(13, 2, 29, '.')
    mark(g, 13, 3, 26, 'emptied')
    return Changes(21, 5, 33, before, g)


def lab_below_wrecked():
    """Downstairs, as they find it (reborn/Underneath). He put it into his own arm in the chair in the second room, and what got up out
    of the chair was too big for the door and the ladder: it went out through the end wall, and the earth came down behind it.
    A picture marked @torn is gone from its wall."""
    before, g = lab_below(Town(21, 9, 33, 'grey')), lab_below(Town(21, 9, 33, 'grey'))
    dim = 'light[level=3]'                    # just light enough that nothing comes to live there
    g.put(14, 8, 6, 'spruce_trapdoor[facing=west,half=top,open=true]')
    # ---- the first room: his papers, his pictures of them, and on the floor under the one lamp his nine clocks, in rows
    for x, z in ((5, 6), (10, 5), (5, 12), (10, 8), (5, 16), (15, 16)):
        g.put(x, 4, z, dim)
    for x, y in ((4, 2), (7, 3), (13, 3), (16, 2)):
        mark(g, x, y, 17, 'torn')
    for i, (x, z) in enumerate((x, z) for z in (13, 14, 15) for x in (9, 10, 11)):
        g.put(x, 1, z, remains('clock_parts', i % 3) + (' @downstairs_clocks' if i == 4 else ''))
    g.put(8, 2, 10, '.'); g.put(9, 2, 10, '.'); g.put(11, 2, 10, '.'); g.put(11, 1, 10, '.'); g.put(10, 1, 11, '.'); g.put(7, 1, 11, 'lantern')
    g.put(12, 1, 11, st('dark_oak', 'west', True)); g.put(12, 1, 10, trap('dark_oak', 'east', False, False)); g.put(11, 1, 9, papers(0)); g.put(8, 1, 8, papers(1, 'east')); g.put(6, 1, 9, papers(1))
    for z, y in ((10, 3), (11, 3), (13, 3), (13, 2)):
        g.put(17, y, z, '.')
    g.put(16, 1, 12, 'barrel[facing=up]'); g.put(16, 1, 13, papers(0, 'west')); g.put(15, 1, 14, papers(1, 'south')); g.put(5, 1, 14, papers(0, 'east')); g.put(4, 1, 6, papers(1, 'west'))
    # The door is off, and lies where it fell.
    g.put(10, 1, 18, '.'); g.put(10, 2, 18, '.')
    g.put(10, 1, 17, trap('spruce', 'south', False, False)); g.put(11, 1, 17, china(1))
    g.put(9, 3, 18, 'cracked_deepslate_bricks'); g.put(11, 1, 18, 'cracked_deepslate_bricks'); g.put(10, 3, 18, st('deepslate_brick', 'east', True))

    # ---- the second: the chair, with its straps burst; the small table by it, with the dish, and what was in the glass
    for x, z in ((5, 21), (15, 21), (5, 27)):
        g.put(x, 4, z, dim)
    g.put(10, 2, 25, '.'); g.put(9, 2, 25, '.'); g.put(11, 2, 25, '.'); g.put(11, 1, 24, '.')
    g.put(9, 1, 26, trap('dark_oak', 'north', False, False)); g.put(12, 1, 26, trap('dark_oak', 'west', False, False))
    g.put(13, 1, 25, slab('dark_oak', True)); mark(g, 13, 2, 25, 'downstairs_glass', 'brewing_stand[has_bottle_0=true,has_bottle_1=false,has_bottle_2=false]')
    g.put(10, 1, 23, remains('dried_blood', 0)); g.put(11, 1, 24, remains('dried_blood', 3)); g.put(9, 1, 22, remains('dried_blood', 3, 'east')); g.put(12, 1, 23, remains('dried_blood', 3, 'south'))
    g.put(10, 1, 26, remains('dried_blood', 1, 'north'))
    for z in (27, 28, 29):
        g.put(10, 1, z, remains('dried_blood', 2, 'north' if z % 2 else 'south'))
    g.put(11, 1, 28, remains('dried_blood', 3, 'west')); g.put(9, 1, 28, remains('dried_blood', 3))
    # The jars, swept off their shelves by something as long as the room is wide.
    for z in range(23, 28):
        g.put(3, 2, z, '.'); g.put(3, 3, z, '.')
        g.put(4, 1, z, china(z % 2, ('north', 'east', 'south')[z % 3]))
    g.put(3, 1, 25, '.'); g.put(3, 1, 26, slab('smooth_stone')); g.put(3, 1, 25, china(0))
    mark(g, 17, 2, 25, 'torn'); mark(g, 6, 2, 29, 'torn')
    mark(g, 17, 2, 23, 'painting:plan_shield:west')
    # The end wall: gone from the floor to over a man's head and a half, and the broken bricks are all on the far side of it.
    hole = {(x, y) for y, (a, b) in {1: (7, 13), 2: (7, 13), 3: (7, 12), 4: (8, 12)}.items() for x in range(a, b + 1)}
    for x, y in ((13, 1), (13, 2), (14, 1), (14, 2)):
        g.put(x, y, 29, '.')
    g.put(14, 1, 28, 'barrel[facing=up]'); g.put(12, 1, 28, china(1, 'south'))
    for x in range(6, 15):
        for y in range(0, 7):
            for z in (30, 31, 32):
                if z == 30 and (x, y) not in hole:
                    if (x - 1, y) in hole or (x + 1, y) in hole or (x, y - 1) in hole:
                        g.put(x, y, z, 'cracked_deepslate_bricks' if noise(x, y, z, 4) < .6 else 'cobbled_deepslate')
                    continue
                inside = (x, y) in hole and (z == 30 or z == 31 and 8 <= x <= 12 and y <= 3)
                g.put(x, y, z, '.' if inside else 'rooted_dirt' if noise(x, y, z, 6) < .3 else 'cobbled_deepslate' if noise(x, y, z, 8) < .25 else 'coarse_dirt')
    for x, y, z, what in ((7, 1, 30, slab('deepslate_brick')), (13, 1, 30, st('deepslate_brick', 'east')), (13, 2, 30, st('deepslate_brick', 'east', True)), (7, 3, 30, st('deepslate_brick', 'west', True)),
                          (8, 4, 30, st('deepslate_brick', 'west', True)), (12, 4, 30, st('deepslate_brick', 'east', True)), (8, 1, 31, 'coarse_dirt'), (12, 1, 31, 'coarse_dirt'), (12, 2, 31, slab('cobbled_deepslate')),
                          (9, 1, 31, slab('deepslate_brick')), (11, 1, 31, st('deepslate_brick', 'north')), (8, 2, 31, slab('deepslate_brick')), (10, 1, 31, slab('cobbled_deepslate')),
                          (9, 3, 31, 'hanging_roots'), (11, 3, 31, 'hanging_roots'), (10, 1, 30, remains('dried_blood', 2)), (12, 1, 30, slab('cobbled_deepslate'))):
        g.put(x, y, z, what)
    mark(g, 10, 2, 30, 'downstairs_hole')
    return Changes(21, 9, 33, before, g)


# =============================================================================================================== all
def S(trade, uppers, title, sub, look, w, d=14, **kw):
    return lambda: shop(Town(w, 5 + 4 * uppers + 7, d, look), trade, uppers, title, sub, **kw)


def H(builder, look, w, h, d, *a):
    return lambda: builder(Town(w, h, d, look), *a)


BUILDINGS = {
    'shops': {
        'grocer': (S('grocer', 1, "PELL'S", 'GROCERY', 'red', 11, top='step', roof=('fan', 'garden')), 'A corner grocery with a flat over it.'),
        'books': (S('books', 1, 'THE SPINE', 'BOOKS', 'tan', 9, top='crest', roof=('skylight', 'garden')), 'A bookshop with a flat over it.'),
        'hardware': (S('hardware', 2, 'DUNN & SONS', 'HARDWARE', 'brown', 11, top='crest', roof=('fan', 'butt')), 'Hardware, two flats over it.'),
        'pharmacy': (S('pharmacy', 2, 'CORNER', 'PHARMACY', 'white', 9, top='step', roof=('fan', 'garden')), 'A pharmacy, two flats over it.'),
        'butcher': (S('butcher', 1, "OKAFOR'S", 'BUTCHER', 'clay', 9, top='cornice', roof=('garden', 'fan')), "A butcher's with a flat over it."),
        'tailor': (S('tailor', 2, 'FINE THREAD', 'TAILOR', 'grey', 9, top='crest', roof=('fan', 'skylight')), "A tailor's, two flats over it."),
        'post_office': (S('post', 1, 'POST OFFICE', '', 'red', 13, top='crest', roof=('fan', 'skylight')), 'The post office, a flat over it.'),
        'hotel': (H(hotel, 'red', 17, 26, 17), 'The hotel: the tallest thing on main street.'),
        'diner': (H(diner, 'white', 17, 10, 11), 'The diner.'),
        'garage': (H(garage, 'white', 19, 12, 17), 'The filling station and repair shop.'),
        'general_store': (H(general_store, 'pine', 15, 18, 16), "The first town's general store, Peter's if he is in this world. Its sign is blank until then."),
    },
    'houses': {
        'porch_house_white': (H(porch_house, 'clapboard', 11, 16, 16), 'A white timber house with a porch.'),
        'porch_house_cream': (H(porch_house, 'cream', 11, 16, 16, False), 'A cream house with a porch.'),
        'porch_house_blue': (H(porch_house, 'blue', 11, 16, 16), 'A blue house with a porch.'),
        'bungalow_brick': (H(bungalow, 'red', 13, 12, 14), 'A brick bungalow.'),
        'bungalow_clay': (H(bungalow, 'clay', 13, 12, 14), 'A clay bungalow.'),
        'bungalow_pine': (H(bungalow, 'pine', 13, 12, 14), 'A pine bungalow.'),
        'rowhouse_brown': (H(rowhouse, 'brown', 7, 19, 14), 'A brownstone.'),
        'rowhouse_red': (H(rowhouse, 'red', 7, 19, 14), 'A brick row house.'),
        'rowhouse_grey': (H(rowhouse, 'grey', 7, 19, 14), 'A grey stone row house.'),
        'foursquare_brick': (H(foursquare, 'red', 13, 17, 16), 'A big square family house, brick below.'),
        'foursquare_tan': (H(foursquare, 'tan', 13, 17, 16), 'A big square family house, sandstone below.'),
        'walkup_red': (H(walkup, 'red', 15, 19, 14), 'Brick flats.'),
        'walkup_tan': (H(walkup, 'tan', 15, 19, 14), 'Sandstone flats.'),
    },
    'civic': {
        'town_hall': (H(town_hall, 'red', 23, 31, 19), 'The town hall. The notice board stands at @board (village/Projects.hall).'),
        'green': (H(green, 'red', 23, 8, 15), "The green in front of the hall, with the town's bell."),
        'church': (H(church, 'clapboard', 13, 23, 23), 'The church.'),
        'police_station': (H(police, 'grey', 15, 14, 14), 'The police station. Officers start at @officer (town/Police).'),
        'garden': (H(garden, 'pine', 13, 7, 13), 'A market garden.'),
    },
    'landmarks': {
        'observatory': (H(observatory, 'grey', 21, 18, 21), 'The observatory.'),
        'water_tower': (H(water_tower, 'pine', 15, 25, 15), 'The water tower.'),
        'radio_telescope': (H(radio_telescope, 'white', 19, 25, 19), 'The radio telescope.'),
        'lab': (H(lab, 'grey', 21, 20, 33), "Guynorman's lab: the observatory, with the house behind it. Only the first town has it."),
        'lab_hole': (H(lab_hole, 'grey', 7, 5, 3), "A stretch of the lab's kitchen wall, blown out (town/LabWall)."),
        'lab_hole_patched': (H(lab_hole, 'grey', 7, 5, 3, True), "The same with a tarpaulin over it (town/LabWall)."),
        'lab_wrecked': (lab_wrecked, "What is different on the lab's ground floor in Chapter Two, on its own grid (town/LabWreck); all the rest is kept."),
    },
    'below': {
        'lab': (H(lab_below, 'grey', 21, 9, 33), "The rooms under Guynorman's lab, on the lab's own grid (town/Downstairs)."),
        'lab_wrecked': (lab_below_wrecked, "What is different in them once Guynorman has gone (town/LabWreck); all the rest is kept."),
    },
    'outside': {
        'barn': (H(barn, 'barn', 15, 14, 22), "Peter's barn (town/Barn)."),
        'picture_house': (H(picture_house, 'tan', 17, 16, 17), "The picture house going up next to the general store, a load of steel over its footpath (town/PictureHouse)."),
        'picture_house_fallen': (H(picture_house, 'tan', 17, 16, 17, True), "The same once the load has come down (town/PictureHouse)."),
    },
}


# What people keep: (item, weight, least, most). A house has a home's things; a shop has its stock and the day's takings.
LOOT = {
    'town_home': ((3, 6), (('bread', 10, 1, 3), ('apple', 8, 1, 3), ('baked_potato', 6, 1, 3), ('candle', 6, 1, 3), ('string', 5, 1, 3), ('paper', 6, 1, 4),
                           ('book', 4, 1, 2), ('leather', 4, 1, 2), ('white_wool', 4, 1, 3), ('coal', 6, 1, 4), ('iron_nugget', 5, 2, 7), ('emerald', 2, 1, 1),
                           ('clock', 1, 1, 1), ('name_tag', 1, 1, 1))),
    'town_shop': ((4, 7), (('paper', 8, 2, 6), ('iron_ingot', 5, 1, 3), ('emerald', 5, 1, 3), ('coal', 6, 2, 6), ('redstone', 4, 2, 5), ('glass_bottle', 5, 1, 4),
                           ('cooked_beef', 5, 1, 3), ('sugar', 5, 1, 4), ('lantern', 3, 1, 2), ('bucket', 2, 1, 1), ('shears', 2, 1, 1), ('compass', 1, 1, 1),
                           ('spyglass', 1, 1, 1))),
}


def loot():
    for name, (rolls, items) in LOOT.items():
        table = {'type': 'minecraft:chest', 'pools': [{'rolls': {'type': 'minecraft:uniform', 'min': rolls[0], 'max': rolls[1]}, 'entries': [
            {'type': 'minecraft:item', 'name': f'minecraft:{item}', 'weight': weight, 'functions': [
                {'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': lo, 'max': hi}}]} for item, weight, lo, hi in items]}]}
        if name == 'town_home':
            # An unfinished journal somebody kept from before the fall (tools/generate-survivor-journals.py).
            table['pools'].append({'name': 'heroesevolved:survivor_journals', 'rolls': 1, 'conditions': [{'condition': 'minecraft:random_chance', 'chance': 0.12}],
                                   'entries': [{'type': 'minecraft:loot_table', 'value': 'heroesevolved:chests/survivor_journals'}]})
        (DATA / 'loot_table/chests' / f'{name}.json').write_text(json.dumps(table, indent=2) + '\n', encoding='utf-8', newline='\n')


def main(only):
    loot()
    paths = []
    for group, members in BUILDINGS.items():
        for name, (build, notes) in members.items():
            if not only or any(name.startswith(o) for o in only):
                paths.append(build().finish(group, name, notes))
    sys.exit(0 if blueprint.validate([str(p) for p in paths]) else 1)


if __name__ == '__main__':
    main(sys.argv[1:])
