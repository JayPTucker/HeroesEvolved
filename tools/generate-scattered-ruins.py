"""The overworld's scattered ruins: Odessa's outskirts a hundred and three years on.

Every ruin is a building of the Last Day's city, in the outskirts' own materials (time/intro/city/Outskirts: ranch
houses, a filling station, a diner, a chapel, walk-ups), after a century of weather the way OdessaDecay ages the city:
roofs fallen in, rear corners standing, low blast-facing walls, floors half gone to grass, trees through the rooms.
Three are story ruins: the Bennet house, Isaac Mendez's loft and the refuge Claire kept for a few of her years up top.

    py -3 tools/generate-scattered-ruins.py           # writes every blueprints/ruins_<kind>.blueprint and exports its NBT

The jigsaw templates (structure/ruins/<kind>.nbt) come from the blueprints through blueprint.py to-nbt; this script runs
it, so the two never drift. Template y 0 is the surface: the ancient_ruins processor never replaces soil or stone, so
y 0 only fills dips. Paving, floorboards and rubble therefore lie on the ground at y 1, as bottom slabs.
"""
import json
import subprocess
import sys
from collections import deque
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from blueprint_draft import StateGrid, painting_anchor

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / 'src/main/resources/data/heroesevolved'
BLUEPRINTS = DATA / 'blueprints'
TEMPLATES = DATA / 'structure/ruins'

# Each ruin's loot table. Keep these ids: IsaacLoot and ClaireJournals key their chances on them, and the
# worldgen JSON (structure, template_pool) is named after the kind.
KINDS = {
    'burnt_house': 'ruins_house', 'collapsed_house': 'ruins_house', 'ranch_house': 'ruins_house',
    'gas_station': 'ruins_gas_station', 'diner': 'ruins_diner', 'chapel': 'ruins_chapel',
    'apartments': 'ruins_apartments',
    'bennet_house': 'bennet_house', 'isaac_studio': 'isaac_studio', 'claire_refuge': 'claire_refuge',
}

# Which placement set each ruin belongs to, and its weight there. Ordinary ruins share one set (one candidate region
# every 48 chunks, as the user set in November 2026); the story ruins another, twice as sparse. A set picks one of its
# structures per region by weight, so adding kinds adds variety, not density.
SETS = {
    'ruins': ({'burnt_house': 3, 'collapsed_house': 3, 'ranch_house': 3, 'gas_station': 2, 'diner': 2, 'chapel': 2,
               'apartments': 2}, 48, 20, 20261028),
    'story_ruins': ({'bennet_house': 1, 'isaac_studio': 1, 'claire_refuge': 1}, 96, 40, 20261029),
}

AIR = ('.', '_')
# Things that must stand on something: dropped when what held them fell.
FLOORED = ('carpet', 'fern', 'flower_pot', 'potted_', 'candle', '_bed', 'pressure_plate', 'campfire', 'short_grass',
           'poppy', 'dandelion', 'sweet_berry_bush', 'rose_bush', 'peony', 'lilac', 'cornflower', 'azure_bluet',
           '_door', 'rail', 'oxeye_daisy')
# Not a full face: fences, panes and walls do not join to these.
PARTIAL = ('slab', 'stairs', 'carpet', 'vine', 'fern', 'door', 'trapdoor', 'button', 'sign', '_bed', 'candle', 'pot',
           'campfire', 'chest', 'leaves', 'grass', 'bush', 'poppy', 'dandelion', 'ladder', 'pressure_plate', 'rail',
           'daisy', 'cornflower', 'bluet', 'peony', 'lilac', 'smoker', 'furnace')

# A century of weather, as OdessaDecay ages the city: broad patches, never single speckles.
AGED = {
    'white_concrete': [('calcite', .3), ('light_gray_concrete', .25)],
    'light_gray_concrete': [('andesite', .2)],
    'white_terracotta': [('light_gray_terracotta', .25)],
    'yellow_terracotta': [('terracotta', .35)],
    'red_concrete': [('red_terracotta', .55)],
    'stone_bricks': [('mossy_stone_bricks', .3), ('cracked_stone_bricks', .25)],
    'cobblestone': [('mossy_cobblestone', .45)],
    'smooth_sandstone': [('sandstone', .3)],
    'deepslate_tiles': [('cracked_deepslate_tiles', .35)],
    'polished_blackstone_bricks': [('cracked_polished_blackstone_bricks', .4)],
    'bricks': [('bricks', 1)],
}


def noise(x, y, z, salt=0):
    n = (x * 73856093) ^ (y * 19349663) ^ (z * 83492791) ^ (salt * 2654435761)
    n &= 0xFFFFFFFF
    n = (((n >> 16) ^ n) * 0x45D9F3B) & 0xFFFFFFFF
    n = (((n >> 16) ^ n) * 0x45D9F3B) & 0xFFFFFFFF
    return ((n >> 16) ^ n) % 10000 / 10000


def base(state):
    return state.split(' @')[0].split('[')[0]


def perimeter(x0, z0, x1, z1):
    for x in range(x0, x1 + 1):
        yield x, z0
        yield x, z1
    for z in range(z0 + 1, z1):
        yield x0, z
        yield x1, z


class Ruin(StateGrid):
    def __init__(self, kind, h=14):
        super().__init__(21, h, 21)
        self.kind = kind
        self.salt = sum(map(ord, kind))
        self.signs = {}

    def n(self, x, y, z, s=0):
        return noise(x, y, z, self.salt * 31 + s)

    def empty(self, x, y, z):
        return not (0 <= x < self.w and 0 <= y < self.h and 0 <= z < self.d) or self.get(x, y, z) in AIR

    def aged(self, state, x, y, z):
        b = base(state)
        r = self.n(x // 2, y // 3, z // 2, 9)
        acc = 0
        for alt, p in AGED.get(b, []):
            acc += p
            if r < acc:
                return alt + state[len(b):]
        return state

    # ---------------------------------------------------------------------------------------------------- ground
    def lot(self, x0, z0, x1, z1, floor='coarse_dirt'):
        """The old footprint fills any dip with its own floor; round it, the yard is walked bare in ragged patches."""
        for x in range(self.w):
            for z in range(self.d):
                if x0 <= x <= x1 and z0 <= z <= z1:
                    self.put(x, 0, z, floor if self.n(x, 0, z, 1) > .25 else 'moss_block')
                elif self.n(x // 2, 0, z // 2, 2) < .22 and 1 <= x < 20 and 1 <= z < 20:
                    self.put(x, 0, z, 'coarse_dirt' if self.n(x, 0, z, 3) < .7 else 'rooted_dirt')

    def paving(self, cells, mats, keep=.7, s=4):
        """Broken paving lying on the ground: bottom slabs, gaps where the grass came through."""
        for x, z in cells:
            if self.empty(x, 1, z) and self.n(x, 1, z, s) < keep:
                self.put(x, 1, z, mats[int(self.n(x, 2, z, s + 1) * len(mats))])

    def floorboards(self, x0, z0, x1, z1, mat='spruce_slab[type=bottom]', keep=.6, s=6):
        self.paving([(x, z) for x in range(x0, x1 + 1) for z in range(z0, z1 + 1)], [mat], keep, s)

    def clear(self, x0, y0, z0, x1, y1, z1):
        self.box(x0, y0, z0, x1, y1, z1, '.')

    # ----------------------------------------------------------------------------------------------------- walls
    def column(self, x, z, top, mat, bands=None, footing='mossy_stone_bricks', moss=.45):
        self.put(x, 0, z, footing)
        for y in range(1, top + 1):
            m = (bands or {}).get(y, mat)
            self.put(x, y, z, self.aged(m, x, y, z))
        if top >= 1 and self.n(x, top, z, 3) < moss:
            self.put(x, top + 1, z, 'moss_carpet')

    def walls(self, x0, z0, x1, z1, height, mat, bands=None, corner=None):
        """height(x, z) gives each column's top: a broken silhouette, never a level line."""
        for x, z in perimeter(x0, z0, x1, z1):
            top = height(x, z)
            if top <= 0:
                self.put(x, 0, z, 'mossy_stone_bricks')
                continue
            m = corner if corner and x in (x0, x1) and z in (z0, z1) else mat
            self.column(x, z, top, m, bands)

    def ragged(self, x, z, top, drop=1, s=7):
        """A wall top that steps down a block here and there, in runs, not speckles."""
        return top - (drop if self.n(x // 2, 0, z // 2, s) < .35 else 0)

    def opening(self, x0, y0, z0, x1, y1, z1, panes=0.0, pane='glass_pane'):
        """Cuts a door or window through what still stands; a few panes survive where the frame holds them."""
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    if self.empty(x, y, z):
                        continue
                    self.put(x, y, z, pane if panes and self.n(x, y, z, 11) < panes else '.')

    # ------------------------------------------------------------------------------------------------ roofs etc.
    def gable_x(self, x0, x1, z0, z1, eave, stair, cap, keep=lambda x, z: True, end=None, ends=()):
        """A gable roof whose ridge runs along x: slopes face north and south, the ends are triangles of `end`."""
        mid = (z0 + z1) / 2
        for z in range(z0, z1 + 1):
            rise = int(min(z - z0, z1 - z))
            y = eave + rise
            for x in range(x0, x1 + 1):
                if not keep(x, z) or y >= self.h:
                    continue
                if abs(z - mid) < .6:
                    self.put(x, y, z, cap)
                else:
                    self.put(x, y, z, f'{stair}[facing={"south" if z < mid else "north"}]')
        if end:
            for x in ends:
                for z in range(z0 + 1, z1):
                    rise = int(min(z - z0, z1 - z))
                    for y in range(eave, eave + rise):
                        if keep(x, z):
                            self.put(x, y, z, self.aged(end, x, y, z))

    def heap(self, x0, z0, x1, z1, mats, peak=2, cap=None, s=13):
        """Fallen roof and masonry: a low mound, highest in the middle, its top in slabs."""
        cx, cz = (x0 + x1) / 2, (z0 + z1) / 2
        rx, rz = max(.5, (x1 - x0) / 2 + .5), max(.5, (z1 - z0) / 2 + .5)
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                d = ((x - cx) / rx) ** 2 + ((z - cz) / rz) ** 2
                if d > 1:
                    continue
                top = max(1, round(peak * (1 - d) + self.n(x, 0, z, s) * .9 - .2))
                for y in range(1, top + 1):
                    if self.empty(x, y, z):
                        self.put(x, y, z, mats[int(self.n(x, y, z, s + 1) * len(mats))])
                if cap and self.empty(x, top + 1, z) and self.n(x, top, z, s + 2) < .55:
                    self.put(x, top + 1, z, cap)

    def tree(self, x, z, height=7, wood='oak', radius=2.7, ground='rooted_dirt'):
        """A tree a century old, rooted where the floor gave way."""
        self.put(x, 0, z, ground)
        for y in range(1, height + 1):
            self.put(x, y, z, f'{wood}_log')
        crown = height - 1
        r = int(radius) + 1
        for dx in range(-r, r + 1):
            for dz in range(-r, r + 1):
                for dy in range(-2, 3):
                    y = crown + dy
                    if dx * dx + dz * dz + (dy * 1.3) ** 2 > radius * radius:
                        continue
                    if self.n(x + dx, y, z + dz, 17) < .12 and dx * dx + dz * dz > 2:
                        continue
                    if self.empty(x + dx, y, z + dz) and 0 < y < self.h:
                        self.put(x + dx, y, z + dz, f'{wood}_leaves[persistent=true]')

    def vines(self, chance=.35, s=19):
        """Vines hang down the outer faces of standing walls, from the top, never from nothing."""
        faces = {'north': (0, -1), 'south': (0, 1), 'east': (1, 0), 'west': (-1, 0)}
        opposite = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}
        for x in range(self.w):
            for z in range(self.d):
                for face, (dx, dz) in faces.items():
                    if self.n(x, 0, z, s + len(face)) >= chance:
                        continue
                    top = None
                    for y in range(self.h - 1, 1, -1):
                        if self.solid(x, y, z):
                            top = y
                            break
                    if top is None or top < 3:
                        continue
                    for y in range(top, max(1, top - 1 - int(self.n(x, 1, z, s) * 4)), -1):
                        vx, vz = x + dx, z + dz
                        if not self.solid(x, y, z) or not self.empty(vx, y, vz) or not (0 <= vx < self.w and 0 <= vz < self.d):
                            break
                        self.put(vx, y, vz, f'vine[{opposite[face]}=true]')

    def solid(self, x, y, z):
        if self.empty(x, y, z):
            return False
        b = base(self.get(x, y, z))
        return not any(p in b for p in PARTIAL) and not b.endswith(('_fence', '_wall', 'pane'))

    def sign(self, x, y, z, facing, sid, text, color='black'):
        self.put(x, y, z, f'oak_wall_sign[facing={facing}] @sign:{sid}')
        self.signs[sid] = (text, color, False)

    def bed(self, x, y, z, facing, color, floor='spruce_planks'):
        """A bed whose foot is at (x, y, z) and head one step toward `facing`, on a floor that holds both."""
        dx, dz = {'north': (0, -1), 'south': (0, 1), 'east': (1, 0), 'west': (-1, 0)}[facing]
        for part, (bx, bz) in (('foot', (x, z)), ('head', (x + dx, z + dz))):
            self.put(bx, y, bz, f'{color}_bed[facing={facing},part={part}]')
            if y > 1 and self.empty(bx, y - 1, bz):
                self.put(bx, y - 1, bz, floor)

    def chest(self, x, y, z, facing, table, floor='spruce_planks'):
        """The loot chest: nothing solid over its lid, and something under it."""
        self.put(x, y, z, f'chest[facing={facing}] @loot:{table}')
        if not self.empty(x, y + 1, z) and base(self.get(x, y + 1, z)) not in ('moss_carpet',):
            self.put(x, y + 1, z, '.')
        if y > 1 and self.empty(x, y - 1, z):
            self.put(x, y - 1, z, floor)

    # --------------------------------------------------------------------------------------------------- finish
    def settle(self):
        """Keeps only what is held up through the ground (no hovering rubble), then what stands on something."""
        held, todo = set(), deque()
        for x in range(self.w):
            for z in range(self.d):
                if self.get(x, 0, z) not in AIR:
                    held.add((x, 0, z)); todo.append((x, 0, z))
                if self.get(x, 0, z) == '_' and self.get(x, 1, z) not in AIR:
                    held.add((x, 1, z)); todo.append((x, 1, z))
        while todo:
            x, y, z = todo.popleft()
            for dx, dy, dz in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
                q = (x + dx, y + dy, z + dz)
                if q not in held and not self.empty(*q):
                    held.add(q); todo.append(q)
        for y in range(1, self.h):
            for z in range(self.d):
                for x in range(self.w):
                    if not self.empty(x, y, z) and (x, y, z) not in held:
                        self.put(x, y, z, '.')
        changed = True
        while changed:
            changed = False
            for y in range(1, self.h):
                for z in range(self.d):
                    for x in range(self.w):
                        c = self.get(x, y, z)
                        if c in AIR:
                            continue
                        b = base(c)
                        if any(f in b for f in FLOORED) and self.empty(x, y - 1, z) and 'upper' not in c and 'head' not in c:
                            self.put(x, y, z, '.'); changed = True
                        elif b == 'vine' and not self.vine_held(x, y, z, c):
                            self.put(x, y, z, '.'); changed = True
                        elif 'moss_carpet' == b and not self.solid(x, y - 1, z) and self.get(x, y - 1, z) in AIR:
                            self.put(x, y, z, '.'); changed = True

    def vine_held(self, x, y, z, c):
        side = c.split('[')[1].split('=')[0]
        dx, dz = {'north': (0, -1), 'south': (0, 1), 'east': (1, 0), 'west': (-1, 0)}[side]
        return self.solid(x + dx, y, z + dz)

    def connect(self):
        """Fences, panes and walls join what is beside them, as they would if placed by hand."""
        dirs = {'north': (0, -1), 'south': (0, 1), 'east': (1, 0), 'west': (-1, 0)}
        for y in range(self.h):
            for z in range(self.d):
                for x in range(self.w):
                    c = self.get(x, y, z)
                    if c in AIR or ' @' in c:
                        continue
                    b = base(c)
                    kind = 'fence' if b.endswith('_fence') else 'pane' if b.endswith('pane') else 'wall' if b.endswith('_wall') else None
                    if not kind:
                        continue
                    props = []
                    for d, (dx, dz) in dirs.items():
                        nb = self.get(x + dx, y, z + dz) if 0 <= x + dx < self.w and 0 <= z + dz < self.d else '.'
                        nbb = base(nb)
                        join = self.solid(x + dx, y, z + dz) or (kind == 'fence' and nbb.endswith('_fence')) \
                            or (kind != 'fence' and (nbb.endswith('pane') or nbb.endswith('_wall')))
                        if kind == 'wall':
                            props.append(f'{d}={"low" if join else "none"}')
                        else:
                            props.append(f'{d}={"true" if join else "false"}')
                    if kind == 'wall':
                        props.append('up=true')
                    self.put(x, y, z, f'{b}[{",".join(sorted(props))}]')

    def finish(self, notes):
        self.settle()
        self.connect()
        name = 'ruins_' + self.kind
        chests = sum(1 for layer in self.cells for row in layer for c in row if '@loot:' in c)
        assert chests == 1, f'{name} must keep exactly one loot chest, has {chests}'
        path = BLUEPRINTS / f'{name}.blueprint'
        self.write(path, name, signs=self.signs,
                   notes=['Generated by tools/generate-scattered-ruins.py; edit the generator, which also exports the NBT.'] + notes)
        return path


# ======================================================================================================== houses
HOUSE_PALETTES = {
    # wall, roof stair, ridge, trim: the Outskirts' HOUSES rows
    'ranch_house': ('white_terracotta', 'dark_oak_stairs', 'dark_oak_slab[type=bottom]', 'stripped_dark_oak_log'),
    'burnt_house': ('bricks', 'deepslate_tile_stairs', 'deepslate_tile_slab[type=bottom]', 'smooth_stone'),
}


def ranch(g, burnt=False):
    """An Odessa ranch house, nine by thirteen: front door to the road, living room west, kitchen and bedroom east."""
    wall, stair, ridge, trim = HOUSE_PALETTES[g.kind]
    X0, X1, Z0, Z1 = 4, 16, 7, 15
    g.lot(X0, Z0, X1, Z1)
    g.clear(X0 + 1, 1, Z0 + 1, X1 - 1, 9, Z1 - 1)

    def height(x, z):
        if burnt:
            # The fire burned the east end to its footings; the cool west end kept its walls to the eaves.
            if x >= 12:
                return 1 + int(g.n(x, 0, z, 21) * 2)
            return g.ragged(x, z, 4 if x <= 7 or z == Z1 else 3)
        if x == X1:
            return 1 + int(g.n(x, 0, z, 21) * 2)          # the east wall went with the roof
        if z == Z0 and x >= 12:
            return 2 + int(g.n(x, 0, z, 22) * 2)
        return g.ragged(x, z, 4)

    bands = {4: 'white_concrete'} if not burnt else {}
    g.walls(X0, Z0, X1, Z1, height, wall, bands, corner=trim)
    # Door and windows; the panes that are left sit in what frames them.
    g.opening(9, 1, Z0, 10, 3, Z0)
    for x0 in (5, 13):
        g.opening(x0, 2, Z0, x0 + 1, 3, Z0, panes=0 if burnt else .3)
        g.opening(x0, 2, Z1, x0 + 1, 3, Z1, panes=0 if burnt else .25)
    g.opening(X0, 2, 10, X0, 3, 12, panes=0 if burnt else .3)
    # The front step and the walk to the road; the road itself is a broken strip of asphalt.
    g.put(9, 1, Z0 - 1, 'stone_brick_slab[type=bottom]')
    g.put(10, 1, Z0 - 1, 'mossy_stone_brick_slab[type=bottom]')
    g.paving([(x, z) for x in (9, 10) for z in range(3, Z0 - 1)], ['stone_brick_slab[type=bottom]', 'mossy_stone_brick_slab[type=bottom]'], .6)
    g.paving([(x, z) for x in range(0, 21) for z in (1, 2)], ['blackstone_slab[type=bottom]', 'polished_blackstone_slab[type=bottom]', 'andesite_slab[type=bottom]'], .55)
    # Interior: a partition between the living room and the kitchen and bedroom, a doorway through it.
    for z in range(Z0 + 1, Z1):
        top = 3 if z not in (11, 12) else 0
        if burnt and z > 10:
            top = min(top, 1)
        for y in range(1, top + 1):
            g.put(10, y, z, g.aged(wall, 10, y, z))
    for x in range(11, X1):
        if g.n(x, 0, 11, 23) < .7 and x != 13:
            for y in range(1, 3 if not burnt else 2):
                g.put(x, y, 11, g.aged(wall, x, y, 11))
    if not burnt:
        g.floorboards(X0 + 1, Z0 + 1, X1 - 1, Z1 - 1, 'spruce_slab[type=bottom]', .55)
    else:   # what is left of the floor: charred boards among the ash (and the boards float if the sea takes it)
        g.paving([(x, z) for x in range(X0 + 1, X1) for z in range(Z0 + 1, Z1)],
                 ['dark_oak_slab[type=bottom]', 'blackstone_slab[type=bottom]', 'dark_oak_slab[type=bottom]'], .45, 6)

    if not burnt:
        # The west third of the roof still stands; the middle sagged into the rooms and the east end is gone.
        g.gable_x(X0 - 1, 9, Z0 - 1, Z1 + 1, 4, stair, ridge, keep=lambda x, z: x <= 7 or g.n(x, 5, z, 24) < .45, end=wall, ends=(X0,))
        for x in (9, 12):   # two bare rafters still trace the roof's line
            for z in range(Z0, Z1 + 1):
                y = 5 + int(min(z - Z0, Z1 - z))
                if g.n(x, y, z, 25) < .75 and y < 9:
                    g.put(x, y, z, f'{stair}[facing={"south" if z < 11 else "north"}]')
        g.heap(11, 8, 15, 10, ['dark_oak_planks', 'dark_oak_stairs[facing=north]', 'cobblestone', 'dark_oak_slab[type=bottom]'], 2,
               cap='dark_oak_slab[type=bottom]')
        # Living room: a sofa against the partition, a rug gone to moss, a low table, the set on its stand.
        for z in (12, 13):
            g.put(9, 1, z, 'spruce_stairs[facing=east]')
        g.put(9, 1, 14, 'dark_oak_slab[type=top]')
        for x, z in ((6, 12), (7, 12), (6, 13), (7, 13), (7, 11)):
            g.put(x, 1, z, 'brown_carpet' if g.n(x, 1, z, 26) < .5 else 'moss_carpet')
        g.put(5, 1, 14, 'dark_oak_slab[type=top]')
        g.put(5, 2, 14, 'black_carpet')
        # Bedroom: the bed, a dresser, and the chest at the foot of the bed.
        g.bed(14, 1, 13, 'south', 'light_blue')
        g.put(12, 1, 14, 'spruce_planks')
        g.chest(14, 1, 12, 'north', KINDS[g.kind])
        # Kitchen: a counter under the window, the fridge on its side.
        for x in (11, 12):
            g.put(x, 1, 8, 'smooth_stone_slab[type=top]')
        g.put(14, 1, 9, 'white_concrete'); g.put(15, 1, 9, 'white_concrete')
        g.tree(13, 9, 8, radius=3.2)
        # The driveway down the east side, the car still in it, rusted to its frame.
        g.paving([(x, z) for x in (18, 19) for z in range(3, 15)], ['andesite_slab[type=bottom]', 'stone_slab[type=bottom]'], .5)
        car(g, 18, 8, rust=True)
        # The yard: a picket line half fallen, the mailbox post, a tree grown huge by the back fence.
        for x in range(2, 9):
            if g.n(x, 1, 3, 27) < .6:
                g.put(x, 1, 3, 'birch_fence')
        g.put(12, 1, 3, 'spruce_fence'); g.put(12, 2, 3, 'dark_oak_trapdoor[facing=south,half=bottom,open=false]')
        g.tree(3, 17, 9, radius=3.4)
    else:
        # Burnt: no roof at all, the studs of the west wall standing black, the kitchen floor scorched to the stone.
        for z in (8, 11, 14):
            g.box(X0, 1, z, X0, 4, z, 'dark_oak_log')
        g.box(X0, 4, 8, X0, 4, 14, 'dark_oak_log[axis=z]')
        for x in (7, 10):
            for z in (Z0, Z1):
                if g.get(x, 3, z) not in AIR:
                    g.put(x, 4, z, 'dark_oak_log')
        g.paving([(x, z) for x in range(11, 16) for z in range(8, 15)], ['blackstone_slab[type=bottom]', 'polished_blackstone_slab[type=bottom]', 'black_carpet'], .55)
        g.heap(12, 8, 15, 10, ['blackstone', 'mud_bricks', 'bricks', 'polished_blackstone_bricks'], 2, cap='blackstone_slab[type=bottom]')
        # What the fire left: a bedframe, the hearth, a chair, the chest that was under the bed.
        g.bed(6, 1, 13, 'south', 'black')
        g.box(5, 1, 8, 7, 2, 8, 'cobblestone')
        g.put(6, 1, 8, 'campfire[lit=false,facing=south]')
        g.box(6, 3, 8, 6, 7, 8, 'mossy_cobblestone')
        g.put(6, 8, 8, 'cobblestone_wall')
        g.put(8, 1, 10, 'spruce_stairs[facing=west]')
        g.chest(8, 1, 14, 'west', KINDS[g.kind])
        g.tree(13, 12, 7, radius=2.8)
        g.paving([(x, z) for x in range(0, 21) for z in (1, 2)], ['blackstone_slab[type=bottom]', 'andesite_slab[type=bottom]'], .5)
        car(g, 18, 9, rust=False)
    g.vines()
    return g.finish(['A burnt ranch house: the west wall\'s studs, the scorched kitchen, a tree where the fire started.' if burnt else
                     'An Odessa ranch house: the west roof standing, the rest fallen in, the car in the drive.'])


def car(g, x, z, rust=True):
    """A car reduced to its frame, nose to the road: no metal blocks, nothing worth taking."""
    body = 'brown_terracotta' if rust else 'polished_blackstone'
    for dz in range(4):
        for dx in range(2):
            g.put(x + dx, 1, z + dz, body if dz in (0, 3) else ('red_terracotta' if rust else 'blackstone'))
    g.put(x, 2, z + 1, 'polished_blackstone_slab[type=bottom]'); g.put(x + 1, 2, z + 1, 'polished_blackstone_slab[type=bottom]')
    g.put(x, 2, z + 2, 'polished_blackstone_slab[type=bottom]')
    if rust:
        g.put(x + 1, 2, z + 2, 'moss_carpet')


def collapsed_house(g):
    """A two-storey brick house whose upper floor gave way at the east end and slid into the rooms below."""
    X0, X1, Z0, Z1 = 4, 15, 5, 14
    g.lot(X0, Z0, X1, Z1)
    g.clear(X0 + 1, 1, Z0 + 1, X1 - 1, 12, Z1 - 1)

    def height(x, z):
        if x == X0:
            return g.ragged(x, z, 8)
        if x == X1:
            return 2 + int(g.n(x, 0, z, 31) * 3)
        if z == Z1:
            return g.ragged(x, z, 8) if x <= 11 else 3 + int(g.n(x, 0, z, 32) * 2)
        return g.ragged(x, z, 8) if x <= 8 else 3 + int(g.n(x, 0, z, 33) * 3)

    g.walls(X0, Z0, X1, Z1, height, 'bricks', {5: 'smooth_sandstone'}, corner='stone_bricks')
    # The west gable still rises over the wall.
    for z in range(Z0 + 1, Z1):
        rise = min(z - Z0, Z1 - z, 3)
        for y in range(9, 9 + rise):
            if g.get(X0, 8, z) not in AIR:
                g.put(X0, y, z, g.aged('bricks', X0, y, z))
    g.opening(8, 1, Z0, 9, 3, Z0)
    for z in (7, 11):
        g.opening(X0, 2, z, X0, 3, z + 1, .3)
        g.opening(X0, 6, z, X0, 7, z + 1, .35)
    for x in (6, 10):
        g.opening(x, 6, Z0, x + 1, 7, Z0, .3)
        g.opening(x, 2, Z1, x + 1, 3, Z1, .2)
        g.opening(x, 6, Z1, x + 1, 7, Z1, .25)
    g.floorboards(X0 + 1, Z0 + 1, X1 - 1, Z1 - 1, 'spruce_slab[type=bottom]', .45)
    # The upper floor: whole over the west rooms, then it breaks and slants down to the ground in the east.
    for x in range(X0 + 1, 10):
        for z in range(Z0 + 1, Z1):
            if g.n(x, 5, z, 34) < .9:
                g.put(x, 5, z, 'spruce_planks')
    for z in range(Z0 + 1, Z1):
        for i, x in enumerate(range(10, 14)):
            y = 4 - i
            if g.n(x, y, z, 35) < .85 and y >= 1:
                g.put(x, y, z, 'spruce_slab[type=top]' if i % 2 == 0 else 'spruce_stairs[facing=west]')
                for yy in range(1, y):
                    g.put(x, yy, z, 'mossy_cobblestone' if g.n(x, yy, z, 36) < .5 else 'cobblestone')
    g.heap(12, 7, 14, 13, ['bricks', 'cobblestone', 'spruce_planks'], 1, cap='brick_slab[type=bottom]')
    # The fireplace on the west wall, its chimney standing clear of the roofline.
    g.box(X0 + 1, 1, 9, X0 + 1, 2, 10, 'cobblestone')
    g.put(X0 + 1, 1, 9, 'campfire[lit=false,facing=east]')
    g.box(X0 - 1, 0, 9, X0 - 1, 11, 10, 'mossy_cobblestone')
    g.put(X0 - 1, 12, 9, 'cobblestone_wall'); g.put(X0 - 1, 12, 10, 'cobblestone_wall')
    # Upstairs: a bedroom on what floor is left, a dresser, a window, the chest by the bed.
    g.bed(6, 6, 12, 'south', 'red')
    g.put(8, 6, 13, 'spruce_planks'); g.put(8, 7, 13, 'flower_pot')
    g.chest(5, 6, 7, 'south', KINDS[g.kind])
    g.put(7, 6, 7, 'white_carpet'); g.put(7, 6, 8, 'moss_carpet')
    # Downstairs: a table and chairs knocked about, a rug.
    g.put(7, 1, 8, 'dark_oak_slab[type=top]'); g.put(6, 1, 8, 'spruce_stairs[facing=west]'); g.put(8, 1, 9, 'spruce_stairs[facing=north]')
    g.tree(13, 17, 9, radius=3.4)
    g.tree(17, 8, 6, 'birch', 2.4)
    g.paving([(x, z) for x in range(0, 21) for z in (1, 2)], ['blackstone_slab[type=bottom]', 'andesite_slab[type=bottom]'], .5)
    g.vines()
    return g.finish(['A two-storey brick house: the upper floor slants down into the east rooms; the chimney and west gable stand.'])


# ===================================================================================================== businesses
def gas_station(g):
    """The filling station on the road into town: its canopy half down over the pumps, the store behind, the price sign."""
    g.lot(3, 2, 17, 19)
    # The forecourt, cracked: concrete slabs with the grass through it.
    g.paving([(x, z) for x in range(2, 19) for z in range(1, 12)], ['smooth_stone_slab[type=bottom]', 'andesite_slab[type=bottom]', 'stone_slab[type=bottom]'], .6)
    # The canopy: four posts, a white deck with a red band. The south-east post went and the deck folded to the ground.
    posts = [(5, 3), (15, 3), (5, 9), (15, 9)]
    for i, (x, z) in enumerate(posts):
        top = 5 if i != 3 else 2
        for y in range(1, top + 1):
            g.put(x, y, z, g.aged('white_concrete', x, y, z))
    for x in range(4, 17):
        for z in range(2, 11):
            edge = x in (4, 16) or z in (2, 10)
            if x > 11 and z >= 6:
                # The folded corner: the deck steps down to the ground where its post went.
                g.put(x, max(1, 6 - (x - 11)), z, 'red_terracotta' if edge else 'smooth_stone_slab[type=top]')
            elif edge or g.n(x, 6, z, 41) >= .12:
                g.put(x, 6, z, g.aged('red_concrete', x, 6, z) if edge else 'smooth_stone_slab[type=top]')
    # Two islands, two pumps each; one pump lies on its side.
    for x0 in (7, 12):
        for z in range(5, 8):
            g.put(x0, 1, z, 'polished_andesite_slab[type=bottom]'); g.put(x0 + 1, 1, z, 'polished_andesite_slab[type=bottom]')
    for x, z in ((7, 5), (8, 7), (12, 5)):
        g.put(x, 1, z, g.aged('white_concrete', x, 1, z)); g.put(x, 2, z, g.aged('red_concrete', x, 2, z))
    g.put(13, 1, 7, 'light_gray_concrete'); g.put(14, 1, 7, 'red_terracotta')   # one pump knocked flat
    # The store: a white box with a red band, the glass front gone, the roof fallen in at the back.
    X0, X1, Z0, Z1 = 5, 15, 13, 19
    g.clear(X0 + 1, 1, Z0 + 1, X1 - 1, 6, Z1 - 1)

    def height(x, z):
        if z == Z1 and x >= 11:
            return 2 + int(g.n(x, 0, z, 42) * 2)
        if x == X1:
            return g.ragged(x, z, 4) - (1 if z > 16 else 0)
        return g.ragged(x, z, 4)

    g.walls(X0, Z0, X1, Z1, height, 'white_concrete', {4: 'red_concrete'})
    g.opening(7, 1, Z0, 13, 3, Z0, .15)
    g.opening(10, 1, Z0, 10, 3, Z0)
    g.opening(X1, 2, 15, X1, 3, 16, .2)
    for x in range(X0 + 1, X1):
        for z in range(Z0 + 1, Z1):
            if x <= 10 and g.n(x, 5, z, 43) < .8:
                g.put(x, 5, z, 'smooth_stone_slab[type=bottom]')
    g.heap(11, 16, 14, 18, ['white_concrete', 'smooth_stone', 'cobblestone'], 2, cap='smooth_stone_slab[type=bottom]')
    g.floorboards(X0 + 1, Z0 + 1, X1 - 1, Z1 - 1, 'polished_andesite_slab[type=bottom]', .55)
    # Shelves in rows, the counter by the door, the cooler on the west wall, the chest in the back room.
    for z in (15, 17):
        for x in (7, 8):
            g.put(x, 1, z, 'spruce_planks'); g.put(x, 2, z, 'spruce_slab[type=bottom]')
    g.put(12, 1, 14, 'spruce_planks'); g.put(13, 1, 14, 'spruce_planks'); g.put(12, 2, 14, 'black_carpet')
    for z in range(14, 18):
        g.put(X0 + 1, 1, z, 'cyan_terracotta'); g.put(X0 + 1, 2, z, 'light_blue_stained_glass')
    g.chest(9, 1, 18, 'north', KINDS[g.kind])
    # The price sign on its pole by the road.
    for y in range(1, 8):
        g.put(19, y, 3, 'andesite_wall')
    for x in (18, 19, 20):
        g.put(x, 8, 3, g.aged('white_concrete', x, 8, 3)); g.put(x, 9, 3, g.aged('red_concrete', x, 9, 3))
    g.sign(19, 8, 2, 'north', 'fuel', 'ODESSA | FUEL & | GROCERY | ', 'red')
    # Pallets behind the store, left for a delivery that never came.
    for x, z in ((1, 16), (2, 16), (1, 17), (2, 17), (2, 18), (3, 18), (1, 19)):
        g.put(x, 1, z, 'spruce_slab[type=bottom]')
    g.put(3, 1, 17, 'spruce_planks'); g.put(3, 2, 17, 'spruce_slab[type=bottom]')
    g.tree(17, 15, 7, radius=3)
    g.tree(2, 12, 6, 'birch', 2.4)
    g.vines(.25)
    return g.finish(['The filling station on the road into Odessa: canopy folded down over the pumps, store behind, price sign by the road.'])


def diner(g):
    """A long, low diner: a band of windows over a red stripe, booths along the glass, the counter and its stools."""
    X0, X1, Z0, Z1 = 3, 17, 6, 13
    g.lot(X0, Z0, X1, Z1)
    g.clear(X0 + 1, 1, Z0 + 1, X1 - 1, 7, Z1 - 1)
    g.paving([(x, z) for x in range(1, 20) for z in range(1, 5)], ['smooth_stone_slab[type=bottom]', 'blackstone_slab[type=bottom]', 'andesite_slab[type=bottom]'], .55)

    def height(x, z):
        if x >= 14:
            return 2 + int(g.n(x, 0, z, 51) * 2)          # the kitchen end came down
        return 5

    g.walls(X0, Z0, X1, Z1, height, 'light_gray_concrete', {1: 'white_concrete', 4: 'red_concrete', 5: 'white_concrete'}, corner='white_concrete')
    for z in (Z0, Z1):
        g.opening(X0 + 1, 2, z, 13, 3, z, .18)
    g.opening(X0, 2, 8, X0, 3, 11, .2)
    g.opening(12, 1, Z0, 13, 3, Z0)
    # The flat roof over the dining room; the rest is in the kitchen.
    for x in range(X0, 13):
        for z in range(Z0, Z1 + 1):
            if g.n(x, 6, z, 52) < .82 or x in (X0,) or z in (Z0, Z1):
                g.put(x, 6, z, 'smooth_stone_slab[type=bottom]')
    g.heap(14, 7, 16, 12, ['white_concrete', 'smooth_stone', 'light_gray_concrete'], 2, cap='smooth_stone_slab[type=bottom]')
    # The sign on the roof: two posts and a board.
    for x in (6, 10):
        g.put(x, 7, 9, 'andesite_wall'); g.put(x, 8, 9, 'andesite_wall')
    for x in range(5, 12):
        g.put(x, 9, 9, g.aged('red_concrete', x, 9, 9))
    g.sign(8, 9, 8, 'north', 'diner', 'SUNRISE | DINER | OPEN 24 | HOURS', 'white')
    # Checkered floor, half of it gone to grass.
    for x in range(X0 + 1, X1):
        for z in range(Z0 + 1, Z1):
            if g.empty(x, 1, z) and g.n(x, 1, z, 53) < .65:
                g.put(x, 1, z, 'polished_diorite_slab[type=bottom]' if (x + z) % 2 else 'polished_blackstone_slab[type=bottom]')
    # The counter along the north wall, stools before it.
    for x in range(5, 12):
        g.put(x, 1, 8, 'smooth_stone_slab[type=top]')
    for x in (5, 7, 9, 11):
        if g.n(x, 1, 9, 54) < .8:
            g.put(x, 1, 9, 'dark_oak_fence'); g.put(x, 2, 9, 'red_carpet')
    # Booths along the south windows: bench, table, bench.
    for x in (4, 8):
        g.put(x, 1, 12, 'dark_oak_stairs[facing=west]')
        g.put(x + 1, 1, 12, 'dark_oak_slab[type=top]')
        g.put(x + 2, 1, 12, 'dark_oak_stairs[facing=east]')
    # The kitchen: a griddle and the chest by the back door.
    g.put(14, 1, 8, 'smoker[facing=south,lit=false]')
    g.put(14, 1, 9, 'smooth_stone')
    g.chest(12, 1, 11, 'west', KINDS[g.kind])
    # The back porch's boards, scattered over the yard behind the dining room.
    g.paving([(x, z) for x in range(4, 13) for z in range(14, 17)], ['oak_slab[type=bottom]', 'spruce_slab[type=bottom]'], .5, 55)
    g.tree(15, 9, 8, radius=3.1)
    g.tree(19, 17, 7, 'birch', 2.5)
    g.vines(.3)
    return g.finish(['A roadside diner: booths along the broken windows, counter and stools, the kitchen end fallen in, its sign on the roof.'])


def chapel(g):
    """A white chapel: its steeple lies across the yard, its pews face what is left of the altar, a graveyard beside it."""
    X0, X1, Z0, Z1 = 5, 13, 4, 17
    g.lot(X0, Z0, X1, Z1)
    g.clear(X0 + 1, 1, Z0 + 1, X1 - 1, 11, Z1 - 1)

    def height(x, z):
        if z == Z0:
            return g.ragged(x, z, 6 + min(x - X0, X1 - x))
        if x == X0:
            return 2 + int(g.n(x, 0, z, 61) * 3) if z < 12 else 6
        if z == Z1:
            return 6 + min(x - X0, X1 - x)
        return g.ragged(x, z, 6) if z < 12 else 6

    g.walls(X0, Z0, X1, Z1, height, 'smooth_sandstone', {1: 'stone_bricks'}, corner='stone_bricks')
    # The doors, arched; tall windows down the sides with some coloured glass left in them.
    g.opening(8, 1, Z0, 10, 4, Z0)
    g.put(8, 4, Z0, 'smooth_sandstone_stairs[facing=east,half=top]'); g.put(10, 4, Z0, 'smooth_sandstone_stairs[facing=west,half=top]')
    for z in (7, 11, 14):
        for x, pane in ((X0, 'yellow_stained_glass_pane'), (X1, 'light_blue_stained_glass_pane')):
            g.opening(x, 2, z, x, 4, z, .4, pane)
    g.opening(9, 3, Z1, 9, 6, Z1, .5, 'red_stained_glass_pane')
    # The roof survives over the altar end only.
    for z in range(13, Z1 + 2):
        for x in range(X0 - 1, X1 + 2):
            y = 6 + min(x - (X0 - 1), (X1 + 1) - x)
            if g.n(x, y, z, 62) < .8 and y < g.h:
                g.put(x, y, z, 'deepslate_tile_slab[type=bottom]' if x == 9 else f'deepslate_tile_stairs[facing={"east" if x < 9 else "west"}]')
    # The steeple came down across the yard, its spire at the end.
    for i in range(7):
        x, z = 14 + i, 3 - i // 3
        if 0 <= z and x < 21:
            g.put(x, 1, z, g.aged('white_concrete', x, 1, z) if i % 3 else 'dark_oak_planks')
            if i < 5:
                g.put(x, 2, z, 'deepslate_tile_slab[type=bottom]' if i % 2 else 'smooth_sandstone_slab[type=bottom]')
    g.put(20, 1, 1, 'deepslate_tile_stairs[facing=west]')
    # Pews in two rows facing the altar, some thrown over.
    g.floorboards(X0 + 1, Z0 + 1, X1 - 1, Z1 - 1, 'spruce_slab[type=bottom]', .4)
    for z in (7, 9, 11, 13):
        for x in (6, 7, 8, 10, 11, 12):
            if g.n(x, 1, z, 63) < .78:
                g.put(x, 1, z, 'spruce_stairs[facing=north]')
    g.box(8, 1, 16, 10, 1, 16, 'smooth_sandstone_slab[type=top]')
    g.put(8, 2, 16, 'candle[candles=3,lit=false]'); g.put(10, 2, 16, 'candle[candles=2,lit=false]')
    g.chest(11, 1, 16, 'west', KINDS[g.kind])
    # The graveyard: rows of stones, a few leaning on the low wall.
    for x in (16, 18):
        for z in (8, 10, 12, 14):
            if g.n(x, 1, z, 64) < .8:
                g.put(x, 1, z, 'mossy_stone_brick_wall' if g.n(x, 2, z, 65) < .5 else 'stone_brick_wall')
                g.put(x, 0, z + 1, 'coarse_dirt')
    for z in range(6, 17):
        if g.n(20, 1, z, 66) < .7:
            g.put(20, 1, z, 'mossy_cobblestone_wall')
    g.tree(7, 10, 8, radius=3.0)
    g.tree(17, 18, 7, 'birch', 2.6)
    g.vines(.3)
    return g.finish(['Odessa\'s chapel: the steeple lies across the yard, pews face the altar under the last of the roof, graves beside.'])


def apartments(g):
    """A three-storey walk-up whose street front fell away: every floor open to the air like a doll's house."""
    X0, X1, Z0, Z1 = 3, 17, 6, 14
    g.lot(X0, Z0, X1, Z1)
    g.clear(X0 + 1, 1, Z0 + 1, X1 - 1, g.h - 1, Z1 - 1)

    def height(x, z):
        if z == Z0:
            return 14 if x <= 4 else 1 + int(g.n(x, 0, z, 71) * 2)
        if x == X1:
            return 9 + int(g.n(x, 0, z, 72) * 2) if z >= 10 else 4 + int(g.n(x, 0, z, 73) * 3)
        if x == X0:
            return 14 if z >= 8 else 11
        return g.ragged(x, z, 14) if x <= 11 else g.ragged(x, z, 10)

    g.walls(X0, Z0, X1, Z1, height, 'bricks', {5: 'stone_bricks', 10: 'stone_bricks', 14: 'stone_bricks'}, corner='stone_bricks')
    g.heap(5, 4, 16, 7, ['bricks', 'cobblestone', 'stone_bricks', 'bricks'], 2, cap='brick_slab[type=bottom]')
    for x in (6, 9, 13):
        g.opening(x, 2, Z1, x + 1, 3, Z1, .25)
        g.opening(x, 7, Z1, x + 1, 8, Z1, .25)
        g.opening(x, 12, Z1, x + 1, 13, Z1, .25)
    for z in (9, 12):
        g.opening(X0, 7, z, X0, 8, z, .3)
        g.opening(X0, 12, z, X0, 13, z, .3)
    # Floors: the second whole but for its east end, the third over the west half only.
    for x in range(X0 + 1, X1):
        for z in range(Z0 + 1, Z1):
            if x <= 13 and g.n(x, 5, z, 74) < .92 and not (4 <= x <= 5 and 8 <= z <= 12):
                g.put(x, 5, z, 'spruce_planks')
            if x <= 9 and g.n(x, 10, z, 75) < .88 and not (4 <= x <= 5 and 8 <= z <= 12):
                g.put(x, 10, z, 'spruce_planks')
    # The stair up the west end, flight after flight.
    # Up the west side to the landing, then back up the east side: each flight five steps, one floor.
    for i in range(5):
        g.put(4, 1 + i, 12 - i, 'stone_brick_stairs[facing=north]')
        for y in range(1, 1 + i):
            g.put(4, y, 12 - i, 'stone_bricks')
        g.put(5, 6 + i, 8 + i, 'stone_brick_stairs[facing=south]')
        for y in range(1, 6 + i):
            g.put(5, y, 8 + i, 'stone_bricks')
    g.put(4, 5, 7, 'spruce_planks'); g.put(5, 5, 7, 'spruce_planks')
    # A wall between the two flats on each floor, rooms furnished as they were left.
    for y0 in (1, 6, 11):
        for z in range(Z0 + 1, Z1):
            if z not in (8, 9) and g.n(10, y0, z, 76) < .85:
                for y in range(y0, y0 + 3):
                    if y0 == 11 or g.get(10, y0 - 1, z) not in AIR or y0 == 1:
                        g.put(10, y, z, g.aged('white_terracotta', 10, y, z))
    g.floorboards(X0 + 1, Z0 + 1, X1 - 1, Z1 - 1, 'spruce_slab[type=bottom]', .45)
    g.bed(8, 6, 13, 'east', 'yellow')
    g.chest(7, 6, 12, 'west', KINDS[g.kind])
    g.put(12, 6, 13, 'dark_oak_slab[type=top]'); g.put(12, 6, 12, 'spruce_stairs[facing=south]')
    g.bed(7, 11, 13, 'east', 'green')
    g.put(7, 11, 8, 'flower_pot'); g.put(8, 11, 8, 'brown_carpet')
    g.put(13, 1, 13, 'spruce_planks'); g.put(14, 1, 13, 'smooth_stone_slab[type=top]'); g.put(15, 1, 12, 'white_concrete')
    # The rear balconies, rails half gone.
    for y in (6, 11):
        for x in range(7, 13):
            g.put(x, y - 1, Z1 + 1, 'stone_brick_slab[type=top]')
            if g.n(x, y, Z1 + 2, 77) < .6:
                g.put(x, y, Z1 + 1, 'dark_oak_fence')
    g.tree(15, 9, 9, radius=3.3)
    g.paving([(x, z) for x in range(0, 21) for z in (1, 2)], ['blackstone_slab[type=bottom]', 'andesite_slab[type=bottom]'], .5)
    g.vines(.3)
    return g.finish(['A brick walk-up: the street front fell away, leaving three floors open like a doll\'s house; the stair still climbs.'])


# ===================================================================================================== story ruins
def bennet_house(g):
    """The Bennets' two-storey house. The fire took the garage wing, where an oak a century old stands now. Claire's
    room upstairs kept its walls and its stair; her note to her mother is still in the chest at the foot of her bed."""
    X0, X1, Z0, Z1 = 3, 13, 5, 13
    g.lot(X0, Z0, 19, Z1)
    g.clear(X0 + 1, 1, Z0 + 1, X1 - 1, 12, Z1 - 1)

    def height(x, z):
        if x == X0 or z == Z1 and x <= 9:
            return g.ragged(x, z, 9)
        if z == Z0:
            return g.ragged(x, z, 9) if x <= 7 else 4 + int(g.n(x, 0, z, 81) * 2)
        if x == X1:
            return 3 + int(g.n(x, 0, z, 82) * 3)
        return 5 + int(g.n(x, 0, z, 83) * 2)

    g.walls(X0, Z0, X1, Z1, height, 'white_terracotta', {1: 'stone_bricks', 5: 'white_concrete'}, corner='stripped_dark_oak_log')
    g.opening(10, 1, Z0, 11, 3, Z0)
    g.opening(5, 7, Z0, 6, 8, Z0, .4)
    g.opening(X0, 7, 9, X0, 8, 11, .45)
    g.opening(X0, 2, 9, X0, 3, 10, .3)
    for x in (5, 10):
        g.opening(x, 2, Z1, x + 1, 3, Z1, .3)
    g.opening(6, 7, Z1, 7, 8, Z1, .4)
    # The roof over Claire's end, the west; the rest burned through.
    g.gable_x(X0 - 1, 8, Z0 - 1, Z1 + 1, 9, 'dark_oak_stairs', 'dark_oak_slab[type=bottom]', keep=lambda x, z: x <= 6 or g.n(x, 9, z, 84) < .4)
    for z in range(Z0 + 1, Z1):
        rise = int(min(z - (Z0 - 1), (Z1 + 1) - z))
        for y in range(10, 9 + rise):
            g.put(X0, y, z, g.aged('white_terracotta', X0, y, z))
    # The stair up from the hall along the front wall (five steps, a floor), the landing, and the upper floor.
    for i in range(5):
        for z in (6, 7):
            g.put(4 + i, 1 + i, z, 'dark_oak_stairs[facing=east]')
            for y in range(1, 1 + i):
                g.put(4 + i, y, z, 'stone_bricks')
    for x in range(X0 + 1, X1):
        for z in range(Z0 + 1, Z1):
            if x <= 8 and z <= 7:
                continue
            if x <= 10 or g.n(x, 5, z, 85) < .5:
                g.put(x, 5, z, 'spruce_planks')
    # Claire's room, west over the living room: a wall to the stairwell, a wall and a door to the landing side.
    for x in range(4, 9):
        for y in range(6, 9):
            g.put(x, y, 8, g.aged('white_terracotta', x, y, 8))
    for z in range(9, Z1):
        for y in range(6, 9):
            if z not in (10,) or y == 8:
                g.put(9, y, z, g.aged('white_terracotta', 9, y, z))
    g.bed(4, 6, 11, 'south', 'pink')
    g.chest(4, 6, 10, 'east', KINDS[g.kind])
    g.put(7, 6, 12, 'spruce_slab[type=top]'); g.put(7, 6, 11, 'spruce_stairs[facing=north]'); g.put(8, 6, 12, 'flower_pot')
    for x, z in ((5, 10), (6, 10), (5, 11), (6, 11), (6, 9), (7, 10)):
        g.put(x, 6, z, 'pink_carpet' if g.n(x, 6, z, 86) < .55 else 'moss_carpet')
    # Downstairs: the kitchen table, the couch, the family photographs long gone from the wall.
    g.floorboards(X0 + 1, Z0 + 1, X1 - 1, Z1 - 1, 'spruce_slab[type=bottom]', .55)
    g.put(10, 1, 10, 'dark_oak_slab[type=top]'); g.put(11, 1, 10, 'dark_oak_slab[type=top]')
    g.put(10, 1, 11, 'spruce_stairs[facing=south]'); g.put(11, 1, 9, 'spruce_stairs[facing=north]')
    g.put(12, 1, 6, 'smooth_stone_slab[type=top]'); g.put(12, 1, 7, 'smooth_stone_slab[type=top]')
    for z in (10, 11):
        g.put(4, 1, z, 'spruce_stairs[facing=west]')
    # The garage wing, burnt to its footings, the car still in it; the oak where the fire was.
    for x, z in perimeter(14, 5, 19, 12):
        top = int(g.n(x, 0, z, 87) * 3)
        g.put(x, 0, z, 'mossy_stone_bricks')
        for y in range(1, top + 1):
            g.put(x, y, z, 'mud_bricks' if g.n(x, y, z, 88) < .5 else 'blackstone')
    car(g, 15, 1, rust=False)
    g.tree(17, 9, 9, radius=3.6)
    # A white picket line along the road, mostly down.
    for x in range(1, 13):
        if g.n(x, 1, 2, 89) < .55:
            g.put(x, 1, 2, 'birch_fence')
    g.paving([(x, z) for x in (7, 8) for z in range(2, 5)], ['stone_brick_slab[type=bottom]', 'mossy_stone_brick_slab[type=bottom]'], .7)
    g.vines(.3)
    return g.finish(['The Bennet house: Claire\'s upstairs room with its stair and her chest; the garage wing burnt out, an old oak there now.'])


def isaac_studio(g):
    """Isaac Mendez's loft: two of his paintings still on walls that stood, the chest by his ladder. (Unchanged layout:
    the painting anchors and their backing walls are what Foretold and the tests read.)"""
    x1, z1 = 17, 16
    for x in range(2, 19):
        for z in range(2, 19):
            if 3 <= x <= x1 and 3 <= z <= z1:
                g.put(x, 0, z, 'spruce_planks' if (x + z) % 7 else 'moss_block')
            elif (x - 10) ** 2 + (z - 10) ** 2 < 75 and (x * 13 + z * 7) % 5 < 2:
                g.put(x, 0, z, 'coarse_dirt')
    g.box(4, 1, 4, x1 - 1, 10, z1 - 1, '.')
    for x in range(3, x1 + 1):
        for z in range(3, z1 + 1):
            if x not in (3, x1) and z not in (3, z1):
                continue
            height = 7 + (z // 3) % 3 if x in (3, x1) else 4 + (x // 3) % 4
            g.put(x, 0, z, 'mossy_stone_bricks')
            for y in range(1, height + 1):
                wall = 'bricks'
                if y == 1:
                    wall = 'mossy_stone_bricks'
                elif y % 4 == 1:
                    wall = 'smooth_sandstone'
                g.put(x, y, z, wall)
            g.put(x, height + 1, z, 'moss_carpet')
    g.box(8, 1, 3, 10, 3, 3, '.')
    for x in range(7, 12):
        g.put(x, 0, 2, 'mossy_cobblestone')
    for x in (7, 11):
        g.box(x, 1, 2, x, 3, 2, 'dark_oak_fence')
    g.box(7, 4, 2, 11, 4, 3, 'dark_oak_slab[type=bottom]')
    for x in (5, 12):
        g.box(x, 2, z1, x + 1, 3, z1, '.')
    for z in (4, 9, 14):
        g.box(2, 0, z, 2, 4, z, 'mossy_stone_bricks')
        g.put(2, 5, z, 'stone_brick_slab[type=bottom]')
    for x in range(12, x1 + 1):
        for z in range(3, 7):
            if x in (3, x1) or z == 3:
                g.box(x, 2 + (x + z) % 2, z, x, 10, z, '.')
    for x in range(12, x1):
        for z in range(7, z1):
            height = 1 + (x + z) // 4 % 2
            g.box(x, 1, z, x, height, z, 'mossy_cobblestone' if z % 3 else 'cracked_stone_bricks')
            g.put(x, height + 1, z, 'deepslate_tile_slab[type=bottom]')
    g.box(5, 1, 5, 6, 1, 5, 'dark_oak_slab[type=top]')
    g.put(5, 1, 6, 'spruce_stairs[facing=south]')
    for face, left in [('east', (4, 12)), ('west', (16, 7))]:
        variant = 'explosion' if face == 'east' else 'eclipse'
        width, height = (6, 4) if variant == 'explosion' else (3, 2)
        g.put(*painting_anchor(face, left, 2, width, height), f'air @painting:{variant}:{face}')
    g.box(5, 1, 4, 9, 1, 4, 'dark_oak_slab[type=top]')
    for x in (5, 7, 9):
        g.put(x, 2, 4, 'flower_pot')
    g.box(5, 1, 15, 10, 1, 15, 'dark_oak_planks')
    g.put(8, 2, 15, 'white_carpet')
    g.box(4, 7, 5, 7, 7, 13, 'spruce_planks')
    for z in (5, 13):
        g.box(7, 1, z, 7, 6, z, 'stripped_spruce_log')
    g.box(4, 1, 14, 4, 7, 14, 'ladder[facing=east]')
    g.tree(14, 13, 6, radius=2.6)
    g.chest(6, 1, 14, 'south', KINDS[g.kind])
    for z in (7, 12):
        for y in range(4, 0, -1):
            if g.get(3, y, z) in ('bricks', 'smooth_sandstone', 'mossy_stone_bricks'):
                g.put(2, y, z, 'vine[east=true]')
    for x in (4, 6, 12):
        for y in range(5, 0, -1):
            if g.get(x, y, 3) in ('bricks', 'smooth_sandstone', 'mossy_stone_bricks'):
                g.put(x, y, 2, 'vine[south=true]')
    for x, z in ((6, 10), (8, 13), (11, 5)):
        if g.get(x, 1, z) == '.':
            g.put(x, 0, z, 'moss_block'); g.put(x, 1, z, 'fern')
    return g.finish(['Isaac Mendez\'s loft: both paintings on walls that stood, his ladder, the chest beneath it.'])


def claire_refuge(g):
    """An old stone farmhouse on the edge of things, roofless but for one room. Claire mended that room and lived in it
    for a few of her years up top: new boards in the gaps, a lean roof, a door that shuts, a cot, a garden gone wild,
    and a sign for whoever comes after her. Her journals are in the chest by the cot."""
    X0, X1, Z0, Z1 = 4, 16, 5, 14
    g.lot(X0, Z0, X1, Z1)
    g.clear(X0 + 1, 1, Z0 + 1, X1 - 1, 8, Z1 - 1)

    def height(x, z):
        if x <= 10 and z <= 10:
            return 4 if (x in (X0, 10) or z in (Z0, 10)) else 0
        if x == X1:
            return 1 + int(g.n(x, 0, z, 91) * 2)
        return 1 + int(g.n(x, 0, z, 92) * 3)

    g.walls(X0, Z0, X1, Z1, height, 'cobblestone', {1: 'stone_bricks'}, corner='stone_bricks')
    # The room she mended: the west and north walls are the old stone, the rest her boards, posts at the corners.
    for x in range(X0, 11):
        g.column(x, 10, 4, 'cobblestone' if x == X0 else 'spruce_planks', moss=0)
    for z in range(Z0, 11):
        g.column(10, z, 4, 'spruce_planks', moss=0)
    for x, z in ((10, Z0), (10, 10), (X0, 10)):
        g.column(x, z, 4, 'stripped_spruce_log', moss=0)
    for x in range(X0 + 1, 10):
        for z in range(Z0 + 1, 10):
            g.box(x, 1, z, x, 4, z, '.')
    # Her lean roof, sloping from the north wall down to the south.
    for x in range(X0, 11):
        for z in range(Z0, 11):
            y = 5 if z <= 7 else 4 if z <= 9 else 4
            g.put(x, 5, z, 'spruce_slab[type=bottom]' if z > 7 else 'spruce_planks')
    g.opening(10, 1, 8, 10, 2, 8)
    g.put(10, 1, 8, 'spruce_door[facing=east,half=lower,hinge=left,open=false]')
    g.put(10, 2, 8, 'spruce_door[facing=east,half=upper,hinge=left,open=false]')
    g.opening(X0, 2, 7, X0, 3, 7, .9)
    g.opening(7, 2, 10, 7, 3, 10, .9)
    g.floorboards(X0 + 1, Z0 + 1, 9, 9, 'spruce_slab[type=bottom]', .95, 93)
    # Inside: the hearth in the old chimney, her cot, a table with a candle and a pot of flowers, the chest.
    g.box(X0 - 1, 0, 6, X0 - 1, 7, 6, 'mossy_cobblestone')
    g.put(X0, 1, 6, 'campfire[lit=false,facing=east]')        # the hearth, in the old wall, its flue behind
    g.put(X0, 2, 6, 'mossy_cobblestone')
    g.bed(8, 1, 7, 'north', 'white')
    g.chest(9, 1, 6, 'west', KINDS[g.kind])
    g.put(6, 1, 9, 'spruce_slab[type=top]'); g.put(7, 1, 9, 'spruce_slab[type=top]')
    g.put(6, 2, 9, 'candle[candles=1,lit=false]'); g.put(7, 2, 9, 'potted_poppy')
    g.put(5, 1, 9, 'spruce_stairs[facing=west]')
    g.put(6, 1, 7, 'red_carpet'); g.put(6, 1, 8, 'white_carpet')
    # Outside: the garden she kept, gone wild; a woodpile; the sign by the door.
    for x in range(12, 16):
        for z in range(11, 14):
            g.put(x, 0, z, 'coarse_dirt')
            g.put(x, 1, z, ['sweet_berry_bush[age=3]', 'poppy', 'oxeye_daisy', 'cornflower'][int(g.n(x, 1, z, 94) * 4)])
    for x in range(11, 17):
        if g.n(x, 1, 10, 95) < .7:
            g.put(x, 1, 10, 'spruce_fence')
    g.box(12, 1, 6, 14, 1, 7, 'stripped_spruce_log[axis=x]')
    g.box(12, 2, 6, 13, 2, 7, 'stripped_spruce_log[axis=x]')
    g.sign(11, 2, 9, 'east', 'welcome', 'IF YOU SLEPT | DOWN THERE: | TAKE WHAT | YOU NEED. C', 'black')
    g.tree(14, 17, 8, radius=3.2)
    g.tree(1, 13, 7, 'birch', 2.5)
    g.vines(.25)
    return g.finish(['Claire\'s refuge: a roofless farmhouse with one room she mended (boards, a lean roof, a door, a cot) and her garden.'])


BUILDERS = {
    'burnt_house': lambda g: ranch(g, burnt=True), 'ranch_house': ranch, 'collapsed_house': collapsed_house,
    'gas_station': gas_station, 'diner': diner, 'chapel': chapel, 'apartments': apartments,
    'bennet_house': bennet_house, 'isaac_studio': isaac_studio, 'claire_refuge': claire_refuge,
}
HEIGHTS = {'apartments': 17, 'bennet_house': 16}


def dump(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2) + chr(10), encoding='utf-8', newline='\n')


def worldgen(kind):
    """The jigsaw structure and its one-piece pool: on the seabed or the surface, never carving native terrain."""
    dump(DATA / f'worldgen/structure/ruins_{kind}.json', {
        'type': 'minecraft:jigsaw', 'biomes': '#heroesevolved:has_ruins', 'step': 'surface_structures',
        'spawn_overrides': {}, 'terrain_adaptation': 'beard_thin', 'start_pool': f'heroesevolved:ruins/{kind}', 'size': 1,
        'start_height': {'absolute': -1}, 'project_start_to_heightmap': 'OCEAN_FLOOR_WG', 'max_distance_from_center': 80,
        'use_expansion_hack': False})
    dump(DATA / f'worldgen/template_pool/ruins/{kind}.json', {
        'fallback': 'minecraft:empty', 'elements': [{'weight': 1, 'element': {
            'element_type': 'minecraft:single_pool_element', 'location': f'heroesevolved:ruins/{kind}',
            'projection': 'rigid', 'processors': 'heroesevolved:ancient_ruins'}}]})


def structure_sets():
    for name, (members, spacing, separation, salt) in SETS.items():
        dump(DATA / f'worldgen/structure_set/{name}.json', {
            'structures': [{'structure': f'heroesevolved:ruins_{kind}', 'weight': w} for kind, w in members.items()],
            'placement': {'type': 'minecraft:random_spread', 'spacing': spacing, 'separation': separation, 'salt': salt}})


def main(kinds):
    assert sorted(k for members, *_ in SETS.values() for k in members) == sorted(KINDS), 'every ruin in exactly one set'
    TEMPLATES.mkdir(parents=True, exist_ok=True)
    for kind in kinds:
        path = BUILDERS[kind](Ruin(kind, HEIGHTS.get(kind, 14)))
        subprocess.run([sys.executable, str(ROOT / 'tools/blueprint.py'), 'to-nbt', str(path), '--out', str(TEMPLATES / f'{kind}.nbt')], check=True)
        worldgen(kind)
        print('wrote', path.name, f'structure/ruins/{kind}.nbt and its worldgen')
    structure_sets()


if __name__ == '__main__':
    main(sys.argv[1:] or list(KINDS))
