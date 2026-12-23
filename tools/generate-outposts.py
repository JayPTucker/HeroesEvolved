"""The Bureau of Meridian Survey's places in the new world: its relay stations and Noonday, the facility they report to
(docs/meridian.md; the generation is outpost/OutpostStructure).

    py -3 tools/generate-outposts.py             # everything
    py -3 tools/generate-outposts.py relay       # those whose name starts so

Each is drafted here, written to blueprints/outpost/<name>.blueprint and exported to structure/outpost/<name>.nbt, so the
two never drift. Change this script, never those files. Everything is drawn facing north. The Bureau's look: pale walls
(60), dark deepslate frames and roofs (30), signal orange (never over 10).

Markers: @loot:<table> (what is in them: tools/generate-outpost-papers.py), @sign:<id>, @painting:<variant>:<facing>,
@guard (a Bureau guard's post, exported as one).
No iron, gold or copper blocks: like a town, an outpost is not an ore deposit. Quartz only as stairs and slabs, and copper
only cut or as grates, which cannot be turned back.

Noonday's tower has a second drawing, `noonday_tower_after`: its head once the reactor has gone up in it and the room has held
(docs/volume-two-chapter-one.md, "The ending"), laid over the whole one by reborn/NoonTower, which also lays `noonday_tower`,
the head as `noonday` has it, over a Noonday that was built before there was a reactor room in it. Both are only the cells they
change, in a box whose north-west bottom corner is cell HEAD_AT of `noonday`.
"""
import importlib.util
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import blueprint
from blueprint_draft import AIR, base, painting_anchor

_spec = importlib.util.spec_from_file_location('town_buildings', HERE / 'generate-town-buildings.py')
towns = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(towns)
OUT, BACK, CW, CCW, DATA = towns.OUT, towns.BACK, towns.CW, towns.CCW, towns.DATA
st, slab, trap, noise = towns.st, towns.slab, towns.trap, towns.noise

FORBIDDEN = ('iron_block', 'gold_block', 'quartz_block', 'quartz_bricks', 'copper', 'diamond', 'emerald', 'lapis', '_ore', 'netherite')
SPENT = ('copper_grate', 'cut_copper')      # copper that can't be had back out of it


def worth(c):
    b = base(c)
    return any(f in b for f in FORBIDDEN) and not any(s in b for s in SPENT)


BULB = 'verdant_froglight'                 # a machine's lamp
WHITE, PALE, GREY, DARK, TILE, ORANGE = 'white_concrete', 'light_gray_concrete', 'gray_concrete', 'polished_deepslate', 'deepslate_tiles', 'orange_concrete'
BARS, PANE, POST = 'iron_bars', 'black_stained_glass_pane', 'polished_deepslate_wall'

towns.LOOKS['meridian'] = towns.Look(WHITE, DARK, 'polished_deepslate', DARK, 'deepslate_tile', 'dark_oak', GREY,
                                     ORANGE, patch='calcite', floor='smooth_stone', plaster=PALE, bed='gray')

# How bright each light is, for the dark-floor check.
LIGHTS = {'lantern': 15, 'soul_lantern': 10, 'sea_lantern': 15, 'shroomlight': 15, 'ochre_froglight': 15, 'pearlescent_froglight': 15,
          'end_rod': 14, 'redstone_torch': 7, 'redstone_wall_torch': 7, 'torch': 14, 'wall_torch': 14, 'glowstone': 15, 'light': 15}


def emits(state):
    b = base(state)
    if b == 'light':
        return int(state.split('level=')[1].split(',')[0].split(']')[0]) if 'level=' in state else 15
    if b.endswith('candle'):
        return 3 * int(state.split('candles=')[1][0]) if 'lit=true' in state and 'candles=' in state else 3 if 'lit=true' in state else 0
    return LIGHTS.get(b, 0)


def _guards(bp, old=blueprint.people):
    """The towns' people, and a Bureau guard for each @guard cell."""
    found = old(bp)
    for x, y, z, ch in bp.cells():
        if bp.markers.get(ch) == 'guard':
            found.append({'blockPos': ('list', 3, [x, y, z]), 'pos': ('list', 6, [x + .5, float(y), z + .5]),
                          'nbt': {'id': 'heroesevolved:meridian_guard'}})
    return found


blueprint.people = _guards


class Outpost(towns.Town):
    """A grid with the Bureau's look, its ground at layer `ground` (people stand one above)."""

    # Noonday uses more block states than the shared pool has letters: the Cyrillic alphabet, less the letters that look like ours.
    POOL = towns.Town.POOL + 'ЂЄЉЊЋЏђєљњћџѢѣѦѧѪѫѮѯѰѱѲѳѴѵҐґҒғҖҗҘҙҚқҢңҮүҰұҲҳҶҷӘәӨө'

    def __init__(self, w, h, d, ground=0):
        super().__init__(w, h, d, 'meridian')
        self.ground = ground

    def solid(self, x, y, z):
        return super().solid(x, y, z) and not base(self.get(x, y, z)).endswith(('_bars', 'chain', 'rod', 'light', 'torch', 'lantern', 'lever', 'button', 'bookshelf_'))\
            or not self.empty(x, y, z) and base(self.get(x, y, z)) in ('shroomlight', 'ochre_froglight', 'sea_lantern', 'pearlescent_froglight')

    def bars(self, x, y, z):
        self.put(x, y, z, BARS)

    def connect(self):
        """Iron bars join as panes do; the shared helper knows panes, fences and walls."""
        super().connect()
        for y in range(self.h):
            for z in range(self.d):
                for x in range(self.w):
                    if self.get(x, y, z) != BARS:
                        continue
                    props = []
                    for d, (dx, dz) in OUT.items():
                        inside = 0 <= x + dx < self.w and 0 <= z + dz < self.d
                        nb = base(self.get(x + dx, y, z + dz)) if inside else 'air'
                        props.append(f'{d}={"true" if self.solid(x + dx, y, z + dz) or nb == BARS or nb.endswith(("pane", "_wall")) else "false"}')
                    self.put(x, y, z, f'{BARS}[{",".join(sorted(props))}]')

    def disc(self, cx, y, cz, r, mat, only=None):
        for x in range(math.floor(cx - r), math.ceil(cx + r) + 1):
            for z in range(math.floor(cz - r), math.ceil(cz + r) + 1):
                if math.hypot(x - cx, z - cz) <= r and (only is None or only(x, z)):
                    self.put(x, y, z, mat)

    def dish(self, x, y, z, facing, r=3.4):
        """A dish on edge, facing out: each ring stands a block further forward than the one inside it, so it is a bowl from
        any side, and its feed stands at the end of a rod. (x, y, z) is the middle of the back."""
        dx, dz = OUT[facing]
        ax, az = (0, 1) if dx else (1, 0)
        n = math.ceil(r)
        for a in range(-n, n + 1):
            for b in range(-n, n + 1):
                q = math.hypot(a, b)
                if q > r:
                    continue
                k = 0 if q <= r * .45 else 1 if q <= r * .8 else 2      # how far forward this ring stands
                self.put(x + ax * a + dx * k, y + b, z + az * a + dz * k, WHITE)
                if k and any(math.hypot(a + i, b + j) <= r * (.45 if k == 1 else .8) for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    self.put(x + ax * a + dx * (k - 1), y + b, z + az * a + dz * (k - 1), PALE)   # what joins it to the ring inside
        self.put(x + dx, y, z + dz, f'end_rod[facing={facing}]')
        if r > 3:
            self.put(x + 2 * dx, y, z + 2 * dz, f'end_rod[facing={facing}]')

    def monitors(self, cells, y):
        """Dark screens along a desk's back edge: panes, which join into one bank."""
        for x, z in cells:
            self.put(x, y, z, PANE)

    # ------------------------------------------------------------------------------------------------ finish
    def finish(self, name, notes, dark_ok=(), part=False):
        """`part`: laid over another one by the game, so it is joined up already, has no light of its own and needs no NBT."""
        if not part:
            self.shapes()
            self.connect()
        for layer in self.cells:
            for row in layer:
                for c in row:
                    assert not worth(c), f'{name}: {c} is worth mining'
        if not part:
            self.dark(name, dark_ok)
        path = DATA / 'blueprints/outpost' / f'{name}.blueprint'
        path.parent.mkdir(parents=True, exist_ok=True)
        self.write(path, name, anchor=(0, self.ground, 0), signs=self.signs,
                   notes=['Generated by tools/generate-outposts.py; edit the generator, which also exports the NBT.', notes])
        bp, errors = blueprint.parse(path)
        assert not errors, errors
        # The next chunk's veins of dirt, gravel and ore run into these after the building stands.
        raw = [s for s in map(str, bp.palette.values()) if s.replace('minecraft:', '').split('[')[0].split(' ')[0] in ('stone', 'granite', 'diorite', 'andesite', 'tuff', 'deepslate')]
        if raw: sys.exit(f'{name}: veins would grow through {raw}: use worked stone')
        if not part:
            blueprint.to_nbt(bp, DATA / 'structure/outpost' / f'{name}.nbt')
        return path

    def dark(self, name, dark_ok):
        """Names indoor floor with no light on it at all, where monsters would appear (light spreads as the game's does,
        a level a block, stopped by whole blocks)."""
        light, todo = {}, []
        for y in range(self.h):
            for z in range(self.d):
                for x in range(self.w):
                    e = emits(self.get(x, y, z))
                    if e:
                        light[(x, y, z)] = e
                        todo.append((x, y, z))
        clear = lambda x, y, z: 0 <= x < self.w and 0 <= y < self.h and 0 <= z < self.d and not (self.solid(x, y, z) and 'glass' not in self.get(x, y, z) and self.get(x, y, z) != '_')
        while todo:
            nxt = []
            for x, y, z in todo:
                v = light[(x, y, z)] - 1
                if v <= 0:
                    continue
                for dx, dy, dz in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
                    n = (x + dx, y + dy, z + dz)
                    if clear(*n) and light.get(n, 0) < v:
                        light[n] = v
                        nxt.append(n)
            todo = nxt
        found = []
        for y in range(1, self.h - 1):
            for z in range(self.d):
                for x in range(self.w):
                    if self.get(x, y, z) == '.' and self.get(x, y + 1, z) == '.' and self.solid(x, y - 1, z) and light.get((x, y, z), 0) == 0:
                        roofed = any(self.solid(x, yy, z) for yy in range(y + 2, self.h))
                        if roofed and not any(a <= x <= b and c <= y <= d and e <= z <= f for a, c, e, b, d, f in dark_ok):
                            found.append((x, y, z))
        if found:
            print(f'{name}: {len(found)} dark floor cells: {found[:14]}')


# ============================================================================================================== the relay
def relay(g, left=False):
    """A lonely mast on high ground: an operator's hut, a lattice mast with dishes, a generator, a chain-link fence.
    `left`: its operator went, or was taken, in a hurry. 21 x 21."""
    mx, mz = 14, 11                      # the mast's middle
    hx0, hz0, hx1, hz1 = 3, 7, 10, 13    # the hut's walls
    # ---- ground: a gravel yard worn in round the door and the mast, grass left at the edges
    walk = {(5, z) for z in range(0, 7)} | {(4, z) for z in range(0, 7)} | {(x, 5) for x in range(4, 15)} | {(x, 6) for x in range(4, 15)}
    walk |= {(x, z) for x in range(11, 18) for z in range(8, 15)} | {(x, z) for x in range(3, 9) for z in range(14, 18)}
    for x, z in walk:
        g.put(x, 0, z, 'gravel' if noise(x // 2, 0, z // 2, 3) < .6 else 'coarse_dirt')
    for x in range(1, 20):
        for z in range(1, 20):
            if (x, z) not in walk and any((x + a, z + b) in walk for a, b in OUT.values()) and noise(x, 0, z, 4) < .35:
                g.put(x, 0, z, 'coarse_dirt')
    # ---- the fence: posts every four, mesh between, a gate the width of the path
    edge = [(x, z) for x in range(21) for z in range(21) if x in (0, 20) or z in (0, 20)]
    for x, z in edge:
        if z == 0 and x in (4, 5):
            continue
        post = (x % 4 == 0 and z in (0, 20)) or (z % 4 == 0 and x in (0, 20)) or (z == 0 and x in (3, 6))
        fallen = left and ((x == 20 and 6 <= z <= 10) or (z == 20 and 13 <= x <= 15))
        if post:
            g.put(x, 0, z, DARK); g.put(x, 1, z, POST)
            g.put(x, 2, z, POST)
            if z == 0 and x in (3, 6):
                g.put(x, 1, z, DARK); g.put(x, 2, z, DARK); g.put(x, 3, z, ORANGE)
        elif not fallen:
            g.bars(x, 1, z); g.bars(x, 2, z)
        elif noise(x, 1, z) < .5:
            g.bars(x, 1, z)
    if left:                              # a length of it flat in the grass
        for x, z in ((19, 7), (19, 8), (19, 9)):
            g.put(x, 1, z, 'iron_trapdoor[facing=east,half=bottom,open=false]')
    g.sign(3, 2, 1, 'south', 'gate_in', 'CLOSE AND LOCK|BEHIND YOU', 'black', 'birch', False)
    # ---- the hut: a pale box in a dark frame, its roof out over the walls, an orange band under the eaves
    g.box(hx0, 0, hz0, hx1, 0, hz1, DARK)
    g.floor(hx0 + 1, hz0 + 1, hx1 - 1, hz1 - 1, 0, 'smooth_stone')
    g.shell(hx0, hz0, hx1, hz1, 1, 4)
    for x, z in ((hx0, hz0), (hx1, hz0), (hx0, hz1), (hx1, hz1)):
        g.box(x, 1, z, x, 4, z, DARK)
    for x in range(hx0 + 1, hx1):
        for z in (hz0, hz1):
            g.put(x, 4, z, ORANGE if z == hz0 else WHITE); g.put(x, 1, z, PALE)
    for z in range(hz0 + 1, hz1):
        for x in (hx0, hx1):
            g.put(x, 4, z, WHITE); g.put(x, 1, z, PALE)
    g.box(hx0, 5, hz0, hx1, 5, hz1, TILE)
    for x in range(hx0 - 1, hx1 + 2):
        g.put(x, 5, hz0 - 1, st('deepslate_tile', 'south', True)); g.put(x, 5, hz1 + 1, st('deepslate_tile', 'north', True))
    for z in range(hz0, hz1 + 1):
        g.put(hx0 - 1, 5, z, st('deepslate_tile', 'east', True)); g.put(hx1 + 1, 5, z, st('deepslate_tile', 'west', True))
    g.box(hx0, 6, hz0, hx1, 6, hz1, slab('deepslate_tile'))
    g.door(5, 1, hz0, 'south', 'dark_oak')
    if left:                              # left standing open
        for y in (1, 2):
            g.put(5, y, hz0, g.get(5, y, hz0)[:-1] + ',open=true]')
    g.put(5, 3, hz0, DARK); g.put(5, 0, hz0 - 1, DARK)
    g.window([(7, hz0), (8, hz0)], 2)
    g.window([(hx1, 9), (hx1, 10), (hx1, 11)], 2, side='east', sill=False)
    g.window([(hx0, 10)], 2, side='west')
    # on the roof: the hut's own small dish, a vent, the cable's gland
    g.put(5, 7, 9, slab('smooth_stone')); g.put(5, 6, 9, PALE)
    g.put(8, 6, 11, DARK); g.put(8, 7, 11, 'lightning_rod[facing=up]')
    g.put(4, 6, 12, DARK); g.put(4, 7, 12, POST); g.put(4, 8, 12, 'flower_pot')
    # ---- inside: the console bank along the mast's side, the chart roll, a cot, a stove
    x1 = hx1 - 1
    for z in range(8, 13):
        g.put(x1, 1, z, 'smooth_stone' if z in (9, 11) else GREY)
    g.monitors([(x1, 9), (x1, 10)], 2)
    g.put(x1, 2, 11, 'note_block[instrument=basedrum]')
    for z, what in ((9, 'lever[face=wall,facing=west]'), (10, 'stone_button[face=wall,facing=west]'), (11, 'lever[face=wall,facing=west]')):
        g.put(x1 - 1, 1, z, what) if (x1 - 1, z) != (8, 10) and (x1 - 1, z) != (8, 11) else None
    g.put(x1, 1, 12, 'loom[facing=west]'); g.put(x1, 2, 12, 'blast_furnace[facing=west]')
    g.put(x1 - 1, 1, 10, st('dark_oak', 'west')) if not left else g.put(x1 - 2, 1, 8, st('dark_oak', 'north', True))
    paper = [(8, 12), (7, 12), (7, 11), (6, 11)] + ([(6, 10), (5, 10), (5, 11), (8, 11), (7, 9)] if left else [])
    for x, z in paper:                    # the chart it printed, run out across the floor
        g.put(x, 1, z, 'white_carpet')
    g.put(6, 0, 11, 'barrel[facing=up] @loot:relay_hidden')
    g.put(4, 1, 12, 'chest[facing=north] @loot:' + ('relay_findings_left' if left else 'relay_findings'))
    g.sign(4, 3, 12, 'north', 'order', 'SAY NOTHING.|ALL FINDINGS|TO NOONDAY.', 'black', 'birch', False)
    g.bed(4, 1, 10, 'north', 'gray') if not left else g.bed(4, 1, 10, 'north', 'orange')
    g.put(4, 1, 8, 'smoker[facing=east]')
    g.put(6, 1, 12, 'barrel[facing=north] @loot:relay_stores') if not left else g.put(6, 1, 12, 'cauldron')
    g.put(4, 3, 10, trap('dark_oak', 'east', True, False)); g.put(4, 3, 9, trap('dark_oak', 'east', True, False))
    x, y, z = painting_anchor('north', (9 - 1, 12), 2, 3, 2)
    g.put(x, y, z, 'air @painting:relay_trace:north')
    if not left:
        g.lamp(6, 4, 10)
        g.put(x1, 2, 8, 'candle[candles=3,lit=true]')
    else:
        g.put(6, 4, 10, 'chain')
        g.put(7, 1, 8, 'candle[candles=1,lit=true]')
    # ---- the mast: legs in orange and white, spread to a deck, then closed in to a pole with a light on it
    band = lambda y: ORANGE if (y // 4) % 2 else WHITE
    for dx in (-2, 2):
        for dz in (-2, 2):
            g.box(mx + dx, 0, mz + dz, mx + dx, 1, mz + dz, DARK)
            for y in range(2, 14):
                g.put(mx + dx, y, mz + dz, band(y))
    for y in (5, 9):                       # its girts, a bay of mesh over each
        for k in (-1, 0, 1):
            for x, z in ((mx + k, mz - 2), (mx + k, mz + 2), (mx - 2, mz + k), (mx + 2, mz + k)):
                g.put(x, y, z, 'andesite_wall')
                g.bars(x, y + 1, z)
                if k:
                    g.bars(x, y + 2, z)
    g.box(mx, 0, mz, mx, 28, mz, DARK)     # the riser that carries the cables, and the ladder up it
    for y in range(1, 29):
        g.put(mx, y, mz - 1, 'ladder[facing=north]')
    g.put(mx, 1, mz, 'heroesevolved:mast_socket')      # where it is plugged in (turning/MastSocket): three sides of it are open
    for x in range(mx - 3, mx + 4):        # the deck
        for z in range(mz - 3, mz + 4):
            rim = abs(x - mx) == 3 or abs(z - mz) == 3
            if (x, z) == (mx, mz - 1) or (x, z) == (mx, mz):
                continue
            if abs(x - mx) == 3 and abs(z - mz) == 3:
                continue
            g.put(x, 13, z, slab('smooth_stone', True) if rim else 'smooth_stone')
            if rim and not (left and x == mx + 3 and z in (mz, mz + 1)):
                g.bars(x, 14, z)
    for dx in (-2, 2):                     # under it, a bracket off each leg
        for dz in (-2, 2):
            g.put(mx + dx, 13, mz + dz, 'smooth_stone')
            g.put(mx + dx + (1 if dx > 0 else -1), 12, mz + dz, st('polished_deepslate', 'west' if dx > 0 else 'east', True))
    for x, z in ((mx - 2, mz - 2), (mx + 2, mz - 2)):
        g.bars(x, 14, z)
    for y in range(14, 28):                # the upper mast, three wide
        for dx in (-1, 1):
            for dz in (-1, 1):
                g.put(mx + dx, y, mz + dz, band(y))
        if y % 4 == 1:
            for x, z in ((mx - 1, mz), (mx + 1, mz), (mx, mz + 1)):
                g.put(x, y, z, 'andesite_wall')
        elif y % 4 in (2, 3):
            for x, z in ((mx - 1, mz), (mx + 1, mz), (mx, mz + 1)):
                g.bars(x, y, z)
    for x in range(mx - 1, mx + 2):
        for z in range(mz - 1, mz + 2):
            if (x, z) != (mx, mz - 1):
                g.put(x, 28, z, DARK if (x, z) == (mx, mz) else slab('polished_deepslate', True))
    for y in range(29, 34):
        g.put(mx, y, mz, band(y))
    g.put(mx, 34, mz, 'shroomlight' if not left else 'black_concrete')
    g.put(mx, 35, mz, DARK); g.put(mx, 36, mz, 'lightning_rod[facing=up]'); g.put(mx, 37, mz, 'lightning_rod[facing=up]')
    # its dishes, each on an arm: west at the towns, east past them, a small one south
    g.box(mx - 2, 20, mz, mx - 1, 20, mz, DARK); g.dish(mx - 3, 20, mz, 'west')
    g.box(mx + 1, 24, mz, mx + 2, 24, mz, DARK); g.dish(mx + 3, 24, mz, 'east', 2.4 if not left else 1.5)
    g.put(mx, 17, mz + 2, DARK); g.dish(mx, 17, mz + 3, 'south', 1.5)
    # on the deck: someone comes up here to look
    g.put(mx + 2, 14, mz + 2, 'barrel[facing=up] @loot:relay_deck'); g.put(mx - 2, 14, mz + 2, st('dark_oak', 'south'))
    g.put(mx - 2, 14, mz - 2, 'lantern[hanging=false]') if not left else None
    # ---- the cable tray, hut to mast
    g.put(hx1, 6, mz, DARK); g.box(hx1 + 1, 6, mz, mx - 3, 6, mz, 'chain[axis=x]'); g.put(mx - 2, 6, mz, DARK)
    # ---- the generator, its drums and its exhaust, on a slab behind the hut
    g.box(3, 0, 15, 8, 0, 18, 'smooth_stone')
    g.box(4, 1, 16, 6, 2, 17, GREY); g.put(7, 1, 16, 'blast_furnace[facing=east]'); g.put(7, 1, 17, 'blast_furnace[facing=east]')
    for x in (4, 5, 6):
        g.put(x, 3, 16, slab('polished_deepslate')); g.put(x, 3, 17, slab('polished_deepslate'))
        g.put(x, 1, 18, trap('spruce', 'south', False, True)); g.put(x, 1, 15, trap('spruce', 'north', False, True))
    g.put(4, 3, 17, DARK); g.put(4, 4, 17, POST); g.put(4, 5, 17, 'polished_blackstone_wall')
    for z in (15, 16, 17):
        g.put(10, 0, z, 'smooth_stone'); g.put(10, 1, z, 'orange_terracotta' if z != 16 or not left else '.')
        if z != 16 or not left:
            g.put(10, 2, z, 'polished_blackstone_pressure_plate')
    if not left:
        g.put(8, 1, 15, 'lantern[hanging=false]')
    # ---- at the gate, and by the door
    g.put(6, 1, 1, POST); g.put(6, 2, 1, POST); g.put(6, 3, 1, 'lantern[hanging=false]') if not left else None
    g.sign(7, 3, 6, 'north', 'name', 'MERIDIAN|SURVEY|RELAY STATION', 'orange')
    g.sign(6, 2, 6, 'north', 'door', 'AUTOMATIC|STATION|NO ENTRY', 'black', 'birch', False)
    if left:                               # what a season does to it
        for x, z in ((2, 9), (2, 12), (11, 13), (6, 14), (12, 15), (16, 14), (1, 5), (18, 12), (17, 17)):
            if g.get(x, 1, z) in AIR:
                g.put(x, 0, z, 'grass_block'); g.put(x, 1, z, 'short_grass' if (x + z) % 3 else 'fern')
        for z in (8, 9, 12):
            g.put(hx0 - 1, 4, z, 'vine[east=true]'); g.put(hx0 - 1, 3, z, 'vine[east=true]')
        g.put(hx0 - 1, 2, 8, 'vine[east=true]')
        # The fire out back where the papers went.
        g.put(13, 0, 17, 'coarse_dirt'); g.put(13, 1, 17, 'campfire[lit=false]'); g.put(14, 1, 17, 'white_carpet'); g.put(14, 0, 17, 'coarse_dirt')
    return g


# ================================================================================================================ Noonday
def curve(t):
    """The sun's output as Noonday's wall draws it, 0 to 1 (as the relay's trace: tools/generate-outpost-art.py)."""
    return .1 + .035 * math.sin(t * 31) + .03 * math.sin(t * 57 + 1) + .85 * max(0, (t - .42) / .58) ** 2.7


def truck(g, x, y, z, load):
    """A Bureau truck, nose north, 3 x 7: a cab, a bed, an orange stripe, and what it carries."""
    g.box(x, y, z + 1, x + 2, y, z + 6, GREY)
    for zz in (z + 1, z + 5):
        for xx in (x, x + 2):
            g.put(xx, y, zz, 'black_concrete')
    g.box(x, y, z, x + 2, y, z, DARK); g.put(x + 1, y, z, slab('polished_deepslate', True))
    g.box(x, y + 1, z + 1, x + 2, y + 1, z + 2, GREY)
    for xx in range(x, x + 3):
        g.put(xx, y + 1, z + 1, PANE.replace('_pane', '')); g.put(xx, y + 2, z + 1, slab('polished_deepslate')); g.put(xx, y + 2, z + 2, slab('polished_deepslate'))
    if load == 'crate':
        g.box(x, y + 1, z + 4, x + 2, y + 2, z + 6, 'orange_wool'); g.box(x, y + 3, z + 4, x + 2, y + 3, z + 6, 'orange_carpet'); g.put(x + 1, y + 1, z + 6, 'spruce_planks')
    else:
        for zz in range(z + 3, z + 7):
            g.put(x, y + 1, zz, trap('dark_oak', 'east', False, True)); g.put(x + 2, y + 1, zz, trap('dark_oak', 'west', False, True))
        g.put(x + 1, y + 1, z + 4, 'barrel[facing=up]'); g.put(x + 1, y + 1, z + 5, 'spruce_planks')


def mast(g, x, y, z, h):
    """A floodlight mast for the yard."""
    g.put(x, y - 1, z, DARK); g.put(x, y, z, DARK)
    for yy in range(y + 1, y + h):
        g.put(x, yy, z, POST)
    g.put(x, y + h, z, 'sea_lantern'); g.put(x, y + h + 1, z, slab('polished_deepslate'))
    for f, (dx, dz) in OUT.items():
        g.put(x + dx, y + h, z + dz, trap('dark_oak', f, True, False))


def noonday(g):
    """Noonday, where every relay's findings go: a solar telescope. A mirror on a tower throws the sun down a slanted shaft
    into a hall sixteen blocks under its yard, where its image, and the wound in it, lie on a table beside the readings.
    41 x 62; the light's middle is at height z - 16 all the way down."""
    G, cx = g.ground, 20
    Y = G + 1                                    # where people stand in the yard
    lit = lambda z: z - 16
    # ------------------------------------------------------------------------------------------ the hall's shell
    g.box(5, 0, 2, 35, 13, 26, PALE)
    g.box(6, 1, 3, 34, 11, 25, '.')
    g.box(5, 12, 2, 35, 13, 26, TILE)
    g.box(6, 0, 3, 34, 0, 25, 'polished_andesite')
    for x in range(6, 35):
        for z in range(3, 26):
            if 17 <= x <= 23:
                g.put(x, 0, z, 'smooth_stone' if (x + z) % 2 else DARK)
            elif x in (16, 24) or z in (4, 12) and (x < 16 or x > 24):
                g.put(x, 0, z, TILE)
    for y in range(3, 12):                       # white above a pale dado, a dark rail between
        for z in range(2, 27):
            for x in (5, 35):
                g.wall(x, y, z)
        for x in range(5, 36):
            g.wall(x, y, 2); g.wall(x, y, 26)
    for z in range(3, 26):
        g.put(5, 6, z, DARK); g.put(35, 6, z, DARK)
    for z in (5, 9, 13, 17, 21):                 # ribs: a pier under the gallery, a dark strip over it, a beam across
        for x, out in ((6, 'west'), (34, 'east')):
            g.box(x, 1, z, x, 5, z, DARK)
            wall = 5 if x == 6 else 35
            g.box(wall, 7, z, wall, 11, z, DARK)
            g.put(x, 10, z, st('polished_deepslate', out, True))
        g.box(6, 11, z, 34, 11, z, DARK)
        for x in (12, 28):
            g.put(x, 11, z, TILE)
    for z in (7, 11, 15, 19, 23):                # lights let into it, over the gallery and the desks
        for x in (7, 15, 25, 33):
            g.put(x, 12, z, 'sea_lantern')
    # the light boxes, hung on chains between the beams
    for z in (7, 11, 15):
        for x in (11, 20, 29):
            if x == 20 and z == 15:
                continue
            for k in (-1, 1):
                g.put(x + k, 11, z, 'chain'); g.put(x + k, 10, z, 'chain')
            g.box(x - 1, 9, z, x + 1, 9, z, GREY); g.put(x, 9, z, 'sea_lantern')
            for k in (-1, 0, 1):
                g.put(x + k, 9, z - 1, trap('dark_oak', 'north', False, True)); g.put(x + k, 9, z + 1, trap('dark_oak', 'south', False, True))
    for x in (11, 29):
        g.put(x, 11, 19, 'chain'); g.put(x, 10, 19, 'chain'); g.put(x, 9, 19, 'sea_lantern')
    # ------------------------------------------------------------------------------------------ the gallery round three sides
    deck = {(x, z) for z in range(3, 26) for x in (6, 7, 8, 32, 33, 34)} | {(x, z) for x in range(6, 35) for z in (23, 24, 25)}
    for x, z in deck:
        rim = x in (8, 32) and z <= 23 or z == 23 and 8 <= x <= 32
        g.put(x, 6, z, DARK if rim else 'smooth_stone')
        if rim and not (24 <= x <= 26 or 14 <= x <= 16) and x not in (19, 20, 21):
            g.bars(x, 7, z)
    for z in (7, 15, 23):
        for x in (7, 33):
            g.lamp(x, 5, z)
    for x in (10, 15, 25, 30):
        g.lamp(x, 5, 24)
    for x in (18, 22):
        g.box(x, 1, 23, x, 5, 23, DARK)          # the piers that carry it either side of the light
    # two flights down from it, either side of the light
    for x0 in (14, 24):
        for x in range(x0, x0 + 3):
            for i in range(6):
                g.put(x, 6 - i, 22 - i, st('polished_andesite', 'south'))
                for y in range(1, 6 - i):
                    g.put(x, y, 22 - i, PALE)
    for x in (13, 17, 23, 27):                   # their strings and rails
        for i in range(6):
            g.box(x, 1, 22 - i, x, 6 - i, 22 - i, DARK); g.bars(x, 7 - i, 22 - i)
    # ------------------------------------------------------------------------------------------ the wall that shows the sun's output
    g.box(8, 3, 3, 32, 10, 3, TILE)
    g.box(9, 4, 3, 31, 9, 3, 'black_concrete')
    for x in range(9, 32):
        for y in range(4, 10):
            if (x - 9) % 4 == 0 or y == 4:
                g.put(x, y, 3, GREY)
    last = None
    for x in range(9, 30):
        y = 4 + round(5 * min(1, curve((x - 9) / 20)))
        for yy in range(min(y, last or y), max(y, last or y) + 1):
            g.put(x, yy, 3, 'shroomlight')
        last = y
    g.box(30, 4, 3, 30, 9, 3, 'red_concrete')    # the day it arrives
    g.sign(12, 3, 4, 'south', 'output', 'SOLAR OUTPUT|LAST 90 DAYS', 'orange')
    g.sign(30, 3, 4, 'south', 'hits', 'ARRIVAL', 'red')
    for x in range(8, 33, 6):
        g.box(x, 1, 3, x, 2, 3, DARK)
    # ------------------------------------------------------------------------------------------ desks in two rows, facing it
    for z in (7, 11):
        for x0 in (10, 25):
            for x in range(x0, x0 + 6):
                g.put(x, 1, z, 'smooth_stone' if (x - x0) % 5 else DARK)
                g.put(x, 2, z, PANE if (x - x0) % 5 else '.')
            for x in (x0 + 1, x0 + 3, x0 + 4):
                g.chair(x, 1, z + 1, 'south', 'polished_blackstone')
            g.put(x0, 2, z, 'redstone_torch'); g.put(x0 + 5, 2, z, 'candle[candles=2,lit=true]')
    for z in (7, 11, 15, 19):                    # racks of machines under the gallery
        for x, f in ((6, 'east'), (34, 'west')):
            for y in (1, 2, 3):
                g.put(x, y, z, BULB if y == 2 else 'black_concrete')
                for k in (-1, 1):
                    g.put(x, y, z + k, f'blast_furnace[facing={f}]')
            for k in (-1, 0, 1):
                g.put(x, 4, z + k, DARK)
    # ------------------------------------------------------------------------------------------ the shaft the light comes down
    for z in range(26, 51):
        c = lit(z)
        for x in range(18, 23):
            for y in range(c - 2, c + 4):
                inner = 19 <= x <= 21 and c - 1 <= y <= c + 2
                g.put(x, y, z, '.' if inner else WHITE)
        if z % 3 == 0:                           # it glows from within
            g.put(20, c - 2, z, 'ochre_froglight')
    # ------------------------------------------------------------------------------------------ the stair beside it, from the ground floor to the gallery
    for z in range(26, 36):
        s = z - 19
        for x in range(23, 28):
            for y in range(s - 1, s + 6):
                if x in (23, 27) or y in (s - 1, s + 5):
                    if y <= G:
                        g.put(x, y, z, PALE if y != s + 2 else DARK)
                elif y > s:
                    g.put(x, y, z, '.')
        for x in (24, 25, 26):
            g.put(x, s, z, st('polished_andesite', 'south'))
        if 27 <= z <= 34:                        # slits onto the light as you go down
            for x in (22, 23):
                g.put(x, s + 3, z, 'yellow_stained_glass')
        if z in (28, 32):
            g.put(26, s + 5, z, 'sea_lantern')
    # ------------------------------------------------------------------------------------------ three rooms behind the hall, under the building
    g.box(5, 0, 27, 35, 6, 38, PALE)
    for x0, x1, mat in ((6, 14, 'dark_oak_planks'), (16, 24, TILE), (26, 34, 'polished_andesite')):
        g.box(x0, 1, 27, x1, 5, 37, '.')
        g.box(x0, 0, 27, x1, 0, 37, mat)
        for x in (x0, x1):
            for z in range(27, 38):
                g.put(x - 1 if x == x0 else x + 1, 5, z, DARK)
    # The director's room, west.
    for y in range(1, 6):
        for x in range(5, 16):
            g.put(x, y, 38, 'dark_oak_planks' if y < 5 else DARK)
        for z in range(27, 38):
            g.put(5, y, z, 'dark_oak_planks' if y < 5 else DARK); g.put(15, y, z, 'dark_oak_planks' if y < 5 else DARK)
    g.door(10, 1, 26, 'south', 'dark_oak')
    g.box(8, 1, 30, 13, 1, 35, 'gray_carpet')
    for x in (10, 11, 12):
        g.put(x, 1, 33, 'dark_oak_planks')
    g.chair(11, 1, 34, 'south', 'dark_oak'); g.put(10, 2, 33, 'candle[candles=3,lit=true]'); g.put(12, 2, 33, 'potted_dead_bush')
    x, y, z = painting_anchor('north', (12, 37), 2, 3, 3)
    g.put(x, y, z, 'air @painting:noonday_plate:north')
    g.box(6, 1, 28, 6, 3, 33, 'bookshelf'); g.put(6, 2, 30, 'chiseled_bookshelf[facing=east]'); g.put(6, 4, 28, slab('dark_oak'))
    g.put(14, 1, 29, 'cartography_table'); g.put(14, 1, 30, 'barrel[facing=west]'); g.put(14, 1, 31, 'dark_oak_planks'); g.put(14, 2, 31, 'lantern[hanging=false]')
    g.put(14, 1, 36, 'chest[facing=west] @loot:noonday_director')
    g.lamp(10, 5, 30); g.lamp(11, 5, 35)
    # his wardrobe, and the way out behind the coats
    g.box(7, 1, 36, 7, 3, 37, 'dark_oak_planks'); g.box(9, 1, 36, 9, 3, 37, 'dark_oak_planks'); g.box(7, 3, 36, 9, 3, 37, 'dark_oak_planks')
    g.door(8, 1, 36, 'south', 'dark_oak'); g.put(8, 1, 37, '.'); g.put(8, 2, 37, '.')
    g.put(8, 1, 38, trap('dark_oak', 'south', False, True)); g.put(8, 2, 38, trap('dark_oak', 'south', True, True))
    g.box(7, 0, 39, 9, 4, 49, 'stone_bricks'); g.box(8, 1, 39, 8, 3, 48, '.')
    for z in (41, 45):
        g.put(8, 3, z, 'lantern[hanging=true]')
    g.box(7, 4, 47, 9, G - 1, 49, 'stone_bricks')
    for y in range(1, G + 1):                    # up into the west tank, which has never held a drop of fuel
        g.put(8, y, 48, 'ladder[facing=north]')
    # The recovery store, in the middle: what they found where the meteors came down.
    g.box(19, 1, 26, 21, 3, 26, '.'); g.put(18, 1, 26, DARK); g.put(22, 1, 26, DARK); g.box(18, 1, 26, 18, 4, 26, DARK); g.box(22, 1, 26, 22, 4, 26, DARK); g.box(19, 4, 26, 21, 4, 26, DARK)
    for x in range(18, 23):                      # a cast of a crater's floor, and the prints that walk out of it
        for z in range(31, 36):
            if abs(x - 20) + abs(z - 33) <= 3:
                g.put(x, 0, z, 'coarse_dirt' if (x + z) % 3 else 'mud')
    g.put(20, 0, 33, 'packed_mud'); g.put(19, 0, 33, 'packed_mud')
    for k, (x, z) in enumerate(((20, 32), (19, 31), (20, 30), (19, 29), (20, 28))):
        g.put(x, 1, z, f'dark_oak_button[face=floor,facing={"north" if k % 2 else "south"}]')
    cases = ((16, 17, 18, 'east', ((28, 'CRATER 1|NO STONE.|BURNT GLASS', 'black_stained_glass'), (31, 'CRATER 2|NO STONE.|ONE BOOT', 'brown_wool'), (34, 'CRATER 3|NO STONE.|A CAMPFIRE', 'cracked_deepslate_tiles'))),
             (24, 23, 22, 'west', ((28, 'CRATER 5|NO STONE.|A SLEEVE', 'light_blue_wool'), (31, 'CRATER 6|NO STONE.|STILL WARM', 'magma_block'), (34, 'CRATER 7|NOT FOUND YET', 'air'))))
    for back, front, out, f, items in cases:     # what was in each of the others, behind glass
        for z, text, what in items:
            g.put(back, 1, z, DARK); g.put(back, 2, z, what); g.put(front, 1, z, 'smooth_stone'); g.put(front, 2, z, 'glass')
            g.put(back, 3, z, slab('polished_deepslate')); g.put(front, 3, z, slab('polished_deepslate'))
            g.sign(out, 1, z, f, f'case{back}_{z}', text, 'white', 'dark_oak', False)
    g.sign(20, 2, 37, 'north', 'crater4', 'CRATER 4|NO STONE.|FOOTPRINTS,|WALKING OUT.', 'orange')
    g.put(17, 1, 37, 'barrel[facing=north] @loot:noonday_recovery'); g.put(23, 1, 37, 'barrel[facing=up]')
    g.lamp(20, 5, 29); g.lamp(20, 5, 35)
    # The rooms made ready, east.
    g.door(27, 1, 26, 'south', 'dark_oak')
    for z in (30, 34):
        g.box(30, 1, z, 34, 5, z, PALE)
    for z0 in (27, 31, 35):
        for z in range(z0, z0 + 3):
            g.box(29, 1, z, 29, 5, z, BARS if z == z0 + 1 else DARK)
        g.door(29, 1, z0 + 1, 'east', 'iron')
        g.put(28, 2, z0, 'stone_button[face=wall,facing=west]'); g.put(30, 2, z0, 'stone_button[face=wall,facing=east]')
        g.bed(33, 1, z0, 'east', 'gray')
        g.put(34, 1, z0 + 2, 'cauldron'); g.put(33, 1, z0 + 2, 'orange_carpet')
        g.lamp(32, 5, z0 + 1)
    for z in (30, 34):
        g.box(29, 1, z, 29, 5, z, DARK)
    g.put(26, 1, 36, 'dark_oak_planks'); g.put(26, 1, 37, 'dark_oak_planks'); g.put(26, 2, 37, 'candle[candles=3,lit=true]'); g.chair(27, 1, 36, 'east', 'dark_oak')
    g.put(26, 1, 30, 'barrel[facing=east]'); g.put(26, 2, 30, 'barrel[facing=east]'); g.put(26, 1, 31, 'barrel[facing=east] @loot:noonday_stores')
    g.sign(26, 3, 34, 'east', 'holding', 'HOLDING|0 OF 3|KEEP READY', 'orange')
    g.lamp(27, 5, 28); g.lamp(27, 5, 34)
    # ------------------------------------------------------------------------------------------ the yard
    def paved(x, z):
        return 17 <= x <= 23 and z <= 24 or math.hypot(x - 20, z - 12) <= 8.5 or 4 <= x <= 12 and 5 <= z <= 22 or 28 <= x <= 36 and 5 <= z <= 22 \
            or 24 <= z <= 43 and 4 <= x <= 36 or 43 <= z <= 59 and (3 <= x <= 13 or 27 <= x <= 37) or 44 <= z <= 60 and 13 <= x <= 27
    for x in range(1, 40):
        for z in range(1, 61):
            if paved(x, z):
                q = noise(x // 3, 0, z // 3, 9)
                g.put(x, G, z, 'polished_andesite' if q < .55 else 'gravel' if q < .8 else 'cobblestone')
            elif any(paved(x + a, z + b) for a, b in OUT.values()) and noise(x, 0, z, 2) < .5:
                g.put(x, G, z, 'coarse_dirt')
    for x in range(17, 24):
        for z in range(0, 24):
            g.put(x, G, z, GREY)
    for x in range(10, 31):                      # their mark on the pad, seen from the air
        for z in range(2, 23):
            d = math.hypot(x - 20, z - 12)
            if d <= 8.5:
                g.put(x, G, z, ORANGE if 5.6 <= d <= 7.3 and abs(x - 20) > 1 else GREY)
            if x == 20 and 3 <= z <= 21:
                g.put(x, G, z, WHITE)
    # ---- the fence: a kerb, mesh, posts; a gatehouse with its boom up
    for x in range(0, 41):
        for z in range(0, 62):
            if not (x in (0, 40) or z in (0, 61)) or z == 0 and 17 <= x <= 23:
                continue
            post = x % 5 == 0 and z in (0, 61) or z % 5 == 0 and x in (0, 40) or (x, z) == (40, 61) or (x, z) == (0, 61)
            g.put(x, G, z, DARK)
            if post:
                g.box(x, Y, z, x, Y + 2, z, DARK); g.put(x, Y + 3, z, slab('polished_deepslate'))
            else:
                g.put(x, Y, z, PALE); g.bars(x, Y + 1, z); g.bars(x, Y + 2, z)
    for x in (15, 16, 24, 25):
        g.box(x, Y, 0, x, Y + 4, 1, DARK); g.put(x, Y + 5, 0, slab('deepslate_tile')); g.put(x, Y + 5, 1, slab('deepslate_tile'))
        g.put(x, Y + 3, 0, ORANGE)
    for y in range(Y, Y + 7):                    # the boom, raised
        g.put(17, y, 1, DARK if y == Y else (ORANGE if (y - Y) % 2 else WHITE))
    g.sign(15, Y + 2, 2, 'south', 'gate_out', 'BE SEEN|BY NOBODY', 'black', 'birch', False)
    # the booth
    g.shell(25, 2, 29, 6, Y, Y + 3, mat=WHITE); g.box(25, G, 2, 29, G, 6, 'smooth_stone'); g.box(24, Y + 4, 1, 30, Y + 4, 7, slab('deepslate_tile'))
    for x, z in ((25, 2), (29, 2), (25, 6), (29, 6)):
        g.box(x, Y, z, x, Y + 3, z, DARK)
    g.window([(25, 3)], Y + 1, h=2, side='west', sill=False); g.window([(26, 2), (27, 2), (28, 2)], Y + 1, h=2, sill=False); g.window([(29, 4)], Y + 1, side='east', sill=False)
    g.door(25, Y, 5, 'east', 'dark_oak'); g.put(26, Y, 3, 'dark_oak_planks'); g.put(27, Y, 3, 'dark_oak_planks'); g.put(27, Y + 1, 3, 'lantern[hanging=false]'); g.chair(26, Y, 4, 'south', 'dark_oak')
    g.put(28, Y, 5, 'barrel[facing=west]')
    g.sign(24, Y + 2, 3, 'west', 'booth', 'ALL VISITORS|REPORT HERE', 'black', 'birch', False)
    # ---- what stands in it: trucks, crates under tarpaulin, floodlights
    truck(g, 5, Y, 7, 'crate'); truck(g, 5, Y, 15, 'bed')
    truck(g, 33, Y, 9, 'crate')
    g.box(33, Y, 18, 35, Y + 1, 20, 'spruce_planks'); g.box(33, Y + 2, 18, 34, Y + 2, 19, 'spruce_planks'); g.put(35, Y + 2, 20, 'barrel[facing=up]'); g.put(32, Y, 19, 'orange_wool'); g.put(32, Y + 1, 19, 'orange_carpet')
    for x, z in ((2, 3), (38, 3), (2, 23), (38, 23), (2, 42), (38, 42), (14, 59), (26, 59)):
        mast(g, x, Y, z, 7)
    # ------------------------------------------------------------------------------------------ the building the shaft comes up through
    x0, x1, z0, z1, top = 7, 33, 25, 41, Y + 5
    g.box(x0, G, z0, x1, G, z1, 'smooth_stone')
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            if (x + z) % 2 == 0 and z <= 30:
                g.put(x, G, z, 'polished_andesite')
    g.shell(x0, z0, x1, z1, Y, top - 1)
    for x in range(x0, x1 + 1):                  # a dark course at the foot, a band under the roof
        for z in range(z0, z1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                g.put(x, Y, z, DARK); g.put(x, top - 1, z, PALE)
    g.box(x0, top, z0, x1, top, z1, GREY)
    for x in range(x0 - 1, x1 + 2):
        for z in range(z0 - 1, z1 + 2):
            if x in (x0 - 1, x1 + 1) or z in (z0 - 1, z1 + 1):
                g.put(x, top, z, TILE); g.put(x, top + 1, z, slab('deepslate_tile'))
    for x in (7, 11, 29, 33):                    # piers down the front and back
        for z in (z0 - 1, z1 + 1):
            g.box(x, Y, z, x, top - 1, z, DARK)
    for z in (25, 29, 33, 37, 41):
        for x in (x0 - 1, x1 + 1):
            g.box(x, Y, z, x, top - 1, z, DARK)
    for bay in ((8, 9, 10), (30, 31, 32)):
        g.window([(x, z0) for x in bay], Y + 2, h=1, sill=False, pane=PANE)
    for z in (27, 31, 35, 39):
        g.window([(x0, z)], Y + 2, h=1, side='west', sill=False, pane=PANE); g.window([(x1, z)], Y + 2, h=1, side='east', sill=False, pane=PANE)
    # the slab at the front that carries their mark: the line of it runs down between the two doors
    g.box(14, Y, 24, 26, Y + 10, 25, TILE)
    for x, y in ((13, Y + 7), (27, Y + 7)):
        g.box(x, Y, 24, x, Y + 7, 25, DARK)
    g.box(14, Y + 11, 24, 26, Y + 11, 25, slab('deepslate_tile')); g.put(13, Y + 8, 24, slab('deepslate_tile')); g.put(13, Y + 8, 25, slab('deepslate_tile')); g.put(27, Y + 8, 24, slab('deepslate_tile')); g.put(27, Y + 8, 25, slab('deepslate_tile'))
    for x in range(15, 26):
        for y in range(Y + 2, Y + 11):
            d = math.hypot(x - 20, y - (Y + 6))
            if 3.2 <= d <= 4.5 and x != 20:
                g.put(x, y, 23, ORANGE)
    g.box(20, Y, 23, 20, Y + 10, 24, WHITE)
    for x in (18, 19, 21, 22):                   # a deep doorway either side of the line
        if x in (19, 21):
            g.box(x, Y, 24, x, Y + 2, 25, '.')
    g.door(19, Y, 25, 'south', 'dark_oak', 'left'); g.door(21, Y, 25, 'south', 'dark_oak', 'right')
    g.put(19, Y + 2, 25, PANE); g.put(21, Y + 2, 25, PANE); g.box(20, Y, 25, 20, Y + 2, 25, WHITE)
    for x in (16, 24):
        g.put(x, G, 23, 'ochre_froglight')
    g.sign(17, Y + 1, 23, 'north', 'name', 'BUREAU OF|MERIDIAN|SURVEY', 'orange'); g.sign(23, Y + 1, 23, 'north', 'name2', 'NOONDAY|OBSERVATORY|NO ENTRY', 'white')
    # ---- the front hall
    for x in range(11, 16):
        g.put(x, Y, 28, 'dark_oak_planks' if x not in (11, 15) else DARK); g.put(x, Y + 1, 28, slab('polished_deepslate') if x not in (12,) else 'lantern[hanging=false]')
    g.chair(13, Y, 29, 'south', 'dark_oak')
    for x in (29, 30, 31):
        g.chair(x, Y, 26, 'north', 'dark_oak')
    g.put(32, Y, 26, 'potted_fern')
    for x in range(x0 + 1, 17):                  # the ready room's wall, west
        g.box(x, Y, 31, x, top - 1, 31, PALE)
    g.door(10, Y, 31, 'south', 'dark_oak'); g.put(*painting_anchor('north', (15, 30), Y + 1, 3, 3), 'air @painting:meridian_seal:north')
    for x in range(24, x1):                      # the checkpoint's, east
        g.box(x, Y, 30, x, top - 1, 30, PALE)
    g.window([(24, 30), (25, 30), (26, 30)], Y + 1, h=2, sill=False, pane=BARS)
    g.door(29, Y, 30, 'south', 'dark_oak'); g.sign(28, Y + 2, 29, 'north', 'below', "BELOW:|DIRECTOR'S|LIST ONLY", 'orange')
    for z in range(31, 36):
        g.box(27, Y, z, 27, top - 1, z, PALE)
    # the hole the stair goes down, and the landing at its head
    for z in range(31, 36):
        for x in (24, 25, 26):
            if z < 35:
                g.put(x, G, z, '.')
            for y in range(Y, top):
                g.put(x, y, z, '.')
    # ---- the ready room: bunks, a rack of lockers, a table and a card game
    for z in (33, 36, 39):
        g.bed(9, Y, z, 'west', 'gray')
    for z in (34, 37):
        g.put(8, Y, z, 'barrel[facing=up]')
    for z in (33, 34, 35, 36):
        g.box(16, Y, z, 16, Y + 1, z, 'barrel[facing=west]')
    g.put(16, Y, 34, 'barrel[facing=west] @loot:noonday_lockers')
    g.table(13, Y, 38, 'dark_oak'); g.chair(12, Y, 38, 'west', 'dark_oak'); g.chair(14, Y, 38, 'east', 'dark_oak'); g.chair(13, Y, 39, 'south', 'dark_oak')
    g.door(11, Y, z1, 'south', 'dark_oak'); g.box(11, Y, z1 + 1, 11, Y + 4, z1 + 1, '.')   # no buttress in the way of it
    for x, z in ((20, 27), (25, 36)):
        g.lamp(x, top - 1, z)
    for x, z in ((10, 28), (15, 28), (25, 28), (30, 28), (10, 34), (14, 34), (10, 38), (14, 38), (30, 34), (30, 38), (26, 38)):
        g.put(x, top, z, 'sea_lantern'); g.put(x, top + 1, z, slab('smooth_stone'))
    # ---- on its roof
    g.roof_kit(9, 28, top + 1, 'fan'); g.roof_kit(9, 36, top + 1, 'fan'); g.roof_kit(29, 37, top + 1, 'skylight')
    g.box(30, top + 1, 29, 30, top + 2, 29, DARK)
    g.put(30, top + 3, 29, 'lightning_rod[facing=up]')
    # ------------------------------------------------------------------------------------------ the shaft above the ground
    for z in range(29, 51):
        c = lit(z)
        for x in range(17, 24):
            for y in range(G, c + 5):
                shell = x in (18, 22) or y in (c - 2, c + 3)
                if y == c + 4:                   # its roof, a stair a block
                    if y >= Y:
                        g.put(x, y, z, st('deepslate_tile', 'south'))
                elif c - 2 <= y <= c + 3:
                    if 18 <= x <= 22:
                        g.wall(x, y, z) if shell else g.put(x, y, z, '.')
                    elif z % 5 == 0 or z <= 41 and y < top:   # a frame round it every five, and its flanks indoors
                        g.put(x, y, z, DARK if z % 5 == 0 else PALE)
                elif y == c - 3 and z > 41:      # its underside
                    g.put(x, y, z, DARK if z % 5 == 0 else st('smooth_quartz', 'north', True) if 18 <= x <= 22 else '_')
                elif y < c - 2 and z <= 41 and y >= Y:   # where it still stands on the building's floor
                    g.put(x, y, z, PALE if x in (17, 23) else GREY)
        if z % 3 == 0:
            g.put(20, c - 2, z, 'ochre_froglight')
    for z in range(29, 34):                      # in the front hall its lid is glass: the light comes up through the floor
        c = lit(z)
        for x in (19, 20, 21):
            g.put(x, c + 3, z, 'yellow_stained_glass')
            if c + 4 >= Y:
                g.put(x, c + 4, z, '.')
    for x, f in ((17, 'east'), (23, 'west')):    # the legs that carry it
        for z in (45, 46):
            g.box(x, Y, z, x, lit(z) - 4, z, WHITE); g.put(x, Y, z, DARK); g.put(x, lit(z) - 3, z, DARK); g.put(x, G, z, DARK)
            g.put(x - 1 if x == 17 else x + 1, Y, z, st('polished_deepslate', f))
    g.box(18, Y + 5, 45, 22, Y + 5, 46, DARK)
    tower(g, lit)
    back_yard(g)
    # ------------------------------------------------------------------------------------------ the table, and the light on it
    for x in range(16, 25):
        for z in range(14, 23):
            d = math.hypot(x - cx, z - 18)
            if d <= 2.4:
                g.put(x, 1, z, 'ochre_froglight')
            elif d <= 3.3:
                g.put(x, 1, z, slab('polished_deepslate', True))
            elif d <= 4.2:
                g.put(x, 0, z, DARK)
    for x, z in ((18, 17), (19, 17), (19, 18), (20, 18), (21, 19)):   # the wound, as it lies on the glass
        g.put(x, 1, z, 'black_concrete')
    g.put(20, 1, 18, 'ochre_froglight')
    for x in range(18, 23):                      # the desk at its head, and what the whole place is for
        g.put(x, 1, 14, DARK)
    g.put(20, 1, 14, 'chest[facing=north] @loot:noonday_readings')
    g.sign(19, 1, 13, 'north', 'readings', 'THE READINGS|DIRECTOR ONLY', 'orange'); g.put(18, 2, 14, 'candle[candles=3,lit=true]'); g.put(22, 2, 14, 'redstone_torch')
    for z in range(18, 54):
        for y in (lit(z), lit(z) + 1):
            g.put(cx, y, z, 'yellow_stained_glass')
    g.box(cx, 38, 54, cx, 47, 54, 'yellow_stained_glass')
    # ------------------------------------------------------------------------------------------ who guards it
    for x, y, z in ((18, Y, 3), (22, Y, 3), (27, Y, 5), (14, Y, 27), (30, Y, 32), (20, 1, 10), (12, 1, 15), (28, 1, 15), (31, 7, 24), (22, 27, 55)):
        g.put(x, y, z, 'air @guard')
    return g


def tower(g, lit):
    """The tower: a stair up two walls to the room under the light, a balcony round it, a ladder from there to the mirror."""
    G, Y = g.ground, g.ground + 1
    a, b, n, s = 16, 24, 50, 58                  # its walls: west, east, north, south
    room, roof = 26, 31                          # the room's floor, and its ceiling
    crown = 44
    g.box(a, G, n, b, G, s, 'smooth_stone')
    for y in range(Y, roof + 1):
        for x in range(a, b + 1):
            for z in range(n, s + 1):
                edge = (x in (a, b)) + (z in (n, s))
                if edge == 2:
                    g.put(x, y, z, PALE)
                elif edge:
                    slit = (x == 20 or z == 54) and y >= Y + 3 and y not in (room, room - 1, roof)
                    g.put(x, y, z, 'black_stained_glass' if slit else TILE if y == room else WHITE)
                    if g.get(x, y, z) == WHITE:
                        g.wall(x, y, z)
                else:
                    g.put(x, y, z, 'smooth_stone' if y == room else TILE if y == roof else '.')
    # a battered foot, and ribs up the corners that carry the balcony
    for x in range(a - 1, b + 2):
        for z in range(n - 1, s + 2):
            if x in (a - 1, b + 1) or z in (n - 1, s + 1):
                g.put(x, G, z, DARK)
                if x == 20 and z == n - 1:
                    continue
                g.box(x, Y, z, x, Y + 2, z, DARK)
                g.put(x, Y + 3, z, st('polished_deepslate', 'east' if x == a - 1 else 'west' if x == b + 1 else 'south' if z == n - 1 else 'north'))
    for x, z, f in ((a, n - 1, 'south'), (b, n - 1, 'south'), (a, s + 1, 'north'), (b, s + 1, 'north'), (a - 1, n, 'east'), (a - 1, s, 'east'), (b + 1, n, 'west'), (b + 1, s, 'west')):
        g.box(x, Y + 3, z, x, room - 2, z, PALE); g.put(x, room - 1, z, DARK)
    g.door(20, Y, n, 'south', 'dark_oak'); g.put(20, Y + 2, n, DARK); g.put(20, Y + 2, n - 1, DARK); g.box(20, Y, n - 1, 20, Y + 1, n - 1, '.')
    # the stair: north up the west wall, a landing, then east along the north wall over the door
    y = Y
    for x, z, f in [(17, z, 'north') for z in range(56, 51, -1)] + [(17, 51, None)] + [(x, 51, 'east') for x in range(18, 23)]:
        if f is None:
            g.put(x, y - 1, z, 'polished_andesite')
        else:
            g.put(x, y, z, st('polished_andesite', f))
            if y > Y:
                g.put(x, y - 1, z, st('polished_andesite', BACK[f], True))
            y += 1
        for k in range(y, y + 3):
            if k != room or f == 'east' and x < 22:
                g.put(x, k, z, '.')
    for x in (19, 20, 21):                       # the well it comes up through, railed
        g.put(x, room, 51, '.') if base(g.get(x, room, 51)) == 'smooth_stone' else None
        g.bars(x, room + 1, 52)
    g.bars(18, room + 1, 51); g.bars(18, room + 1, 52)
    # below: the riser, the machines that turn the mirror
    g.box(20, Y, 54, 20, room - 1, 54, DARK)
    for x, z, f in ((19, 54, 'west'), (21, 54, 'east'), (20, 55, 'south')):
        g.put(x, Y, z, f'blast_furnace[facing={f}]'); g.put(x, Y + 1, z, BULB)
    g.lamp(22, room - 1, 55, 3); g.lamp(18, room - 1, 56, 2)
    g.put(22, Y, 57, 'barrel[facing=up]'); g.put(21, Y, 57, 'barrel[facing=north]')
    # the room: an eyepiece on the light's housing, a desk by the window, the watch keeper's things
    g.box(20, roof - 1, 54, 20, roof - 1, 54, DARK); g.put(20, roof - 2, 54, 'lightning_rod[facing=down]')
    g.put(17, room + 1, 56, 'dark_oak_planks'); g.put(17, room + 1, 57, 'dark_oak_planks'); g.put(17, room + 2, 57, 'candle[candles=2,lit=true]'); g.chair(18, room + 1, 56, 'east', 'dark_oak')
    g.put(23, room + 1, 57, 'barrel[facing=up] @loot:noonday_tower'); g.put(23, room + 1, 56, 'cartography_table')
    for x, z in ((18, 53), (22, 53), (22, 57)):
        g.lamp(x, roof - 1, z)
    # the balcony, out of its south door, and the ladder from it to the mirror
    for x in range(a - 2, b + 3):
        for z in range(n - 2, s + 3):
            if a <= x <= b and n <= z <= s:
                continue
            rim = x in (a - 2, b + 2) or z in (n - 2, s + 2)
            g.put(x, room, z, DARK if rim else 'smooth_stone')
            for k in (1, 2, 3):
                if g.get(x, room + k, z) == '_':
                    g.put(x, room + k, z, '.')
            if rim:
                g.bars(x, room + 1, z)
    g.door(20, room + 1, s, 'south', 'dark_oak'); g.put(20, room + 3, s, DARK)
    # at the foot of the stairs, where nobody going up can miss it
    g.box(18, Y + 1, s, 22, Y + 3, s, 'red_concrete')
    for x, sid, text in ((19, 'reactor1', 'REACTOR|THIS DOOR'), (20, 'reactor2', 'SHUTS FROM|THE INSIDE|ONLY'), (21, 'reactor3', 'COUNT YOUR|PEOPLE|OUT')):
        g.sign(x, Y + 2, s - 1, 'north', sid, text, 'white', 'dark_oak')
    head(g, lit)


HEAD_AT = (8, 18, 47)                        # where the box the story lays over it starts, and how big it is
HEAD_BOX = (21, 34, 15)


def head(g, lit):
    """The tower's head, wider than its shaft: the reactor room under the mirror, its iron door, the balcony before that and
    the outside stair up to it; and the crown on top. The mirror's light falls through the reactor on its way down."""
    a, b, n, s = 13, 27, 49, 59                  # its walls
    room, floor, crown = 26, 32, 44              # the balcony below; this room's floor; the platform on its roof
    x0, x1, zdoor = 8, 12, (53, 54, 55)          # the balcony west of it, and its doorway
    shaft = lambda x, y, z: z == n and 17 <= x <= 23 and lit(z) - 3 <= y <= lit(z) + 3
    steel = lambda part: f'heroesevolved:noon_ironwork[facing=west,part={part}]'
    # ---- its shell
    for y in range(floor, crown):
        for x in range(a, b + 1):
            for z in range(n, s + 1):
                if shaft(x, y, z):
                    continue
                edge = (x in (a, b)) + (z in (n, s))
                rib = x in (17, 23) if z in (n, s) else z in (52, 56)
                if edge == 2 or edge and rib:
                    g.put(x, y, z, DARK)
                elif y == floor:
                    g.put(x, y, z, ORANGE if edge else TILE if (x + z) % 2 and (x < 18 or x > 22) else 'smooth_stone')
                elif y == crown - 1:
                    g.put(x, y, z, DARK if edge else TILE)
                elif edge and y in (39, 40):
                    g.put(x, y, z, 'gray_stained_glass')
                elif edge:
                    g.wall(x, y, z, PALE if y in (38, 41) else None)
                else:
                    g.put(x, y, z, '.')
    # what carries it out past the shaft: struts under every rib
    for z in (50, 54, 58):
        for out, xs in (('east', (13, 14, 15)), ('west', (27, 26, 25))):
            for i, x in enumerate(xs):
                g.put(x, floor - 1, z, DARK if i else st('polished_deepslate', out, True))
            g.put(xs[2], floor - 2, z, st('polished_deepslate', out, True))
    for x in (17, 23):
        g.put(x, floor - 1, s, st('polished_deepslate', 'north', True))
    # ---- the reactor: a cage of copper and glass round the light, on a foot of black iron
    for y in range(floor + 1, crown):
        for x in range(18, 23):
            for z in range(52, 57):
                dx, dz = abs(x - 20), abs(z - 54)
                if y <= 35:
                    if max(dx, dz) <= 1:
                        g.put(x, y, z, 'waxed_cut_copper' if y == 35 else TILE if dx and dz else GREY)
                elif y <= 40:
                    if dx == 2 and dz == 2:
                        continue
                    ring = max(dx, dz) == 2
                    if ring:
                        g.put(x, y, z, 'waxed_cut_copper' if y in (36, 40) else 'waxed_copper_grate' if dx == 1 or dz == 1 else 'orange_stained_glass')
                    elif y == 36:
                        g.put(x, y, z, 'waxed_cut_copper')
                    elif dx == 0 and dz == 0 and y in (37, 38):
                        g.put(x, y, z, 'ochre_froglight')
                    else:
                        g.put(x, y, z, 'waxed_cut_copper' if y == 40 and dx and dz else '.')
                elif max(dx, dz) <= 1:
                    g.put(x, y, z, 'waxed_copper_grate' if dx and dz else 'glass' if dx or dz else '.')
    # and out of it again, down through the wall to the shaft
    for z in (50, 51, 52):
        c = lit(z)
        for x in range(18, 23):
            for y in range(floor + 1, c + 4):
                if y >= 36 and z == 52:
                    continue
                side = x in (18, 22)
                g.put(x, y, z, '.' if not side and c - 1 <= y <= c + 2 else 'orange_stained_glass' if y == c + 3 and not side else DARK if side else GREY)
    # ---- the door, open: it slides along the inside of the wall
    for z in zdoor:
        g.put(a, floor, z, DARK)
        for y in range(floor + 1, floor + 5):
            g.put(a, y, z, '.')
        g.put(a, floor + 5, z, ORANGE)
    for z in (52, 56):
        g.box(a, floor + 1, z, a, floor + 5, z, DARK)
    for z in range(50, 56):
        g.put(a + 1, floor, z, DARK)             # its track, and the rail it hangs from
        g.put(a + 1, floor + 5, z, DARK)
    for c in range(3):
        for r in range(4):
            g.put(a + 1, floor + 1 + r, 52 - c, steel(r * 3 + c))
    # ---- and the button that shuts it, which is nowhere near it: at the back of the room, past the gauges, on this side only
    g.put(24, floor + 2, s - 1, 'heroesevolved:noon_ironwork[facing=south,part=12]')
    g.sign(24, floor + 3, s - 1, 'north', 'only', 'REACTOR DOOR|SHUTS FROM|HERE ONLY', 'red', 'dark_oak')
    # ---- the gauges, and the desk under them
    for x in range(18, 23):
        for y in (floor + 2, floor + 3):
            g.put(x, y, s, 'heroesevolved:noon_ironwork[facing=north,part=14]')
        g.put(x, floor + 1, s - 1, slab('polished_deepslate', True) if x != 20 else 'cartography_table')
    g.chair(20, floor + 1, s - 2, 'south', 'dark_oak')
    for x, z in ((25, 51), (25, 53)):            # what runs it, along the far wall (and nothing in the way of the button)
        g.box(x, floor + 1, z, x, floor + 3, z, GREY); g.put(x, floor + 4, z, slab('polished_deepslate')); g.put(x - 1, floor + 1, z, f'blast_furnace[facing=west]')
        g.put(x - 1, floor + 2, z, 'lightning_rod[facing=up]')
    g.put(26, floor + 2, 54, trap('dark_oak', 'west', True, False)); g.put(26, floor + 3, 54, trap('dark_oak', 'west', True, False))
    for x, z in ((15, 51), (15, 57), (24, 54), (20, 57)):
        g.put(x, crown - 1, z, 'sea_lantern')
    for x, z in ((16, 51), (16, 57), (24, 52), (24, 56)):
        g.lamp(x, crown - 2, z, 2)
    # ---- the balcony before it, on arms from the tower, and the stair up to it from the one below
    for x in range(x0, x1 + 1):
        for z in range(48, 62):
            rim = x == x0 or z in (48, 61)
            g.put(x, floor, z, DARK if rim else TILE if x == x1 and z in zdoor else 'smooth_stone')
            for k in (1, 2, 3):
                g.put(x, floor + k, z, '.')
            if rim:
                g.bars(x, floor + 1, z)
    for z in (50, 54, 58):
        for i, x in enumerate(range(x0 + 1, a + 1)):
            g.put(x, floor - 1, z, DARK if x > x0 + 1 else st('polished_deepslate', 'east', True))
            if x > x0 + 2:
                g.put(x, floor - 2, z, DARK if x > x0 + 3 else st('polished_deepslate', 'east', True))
            if x > x0 + 3:
                g.put(x, floor - 3, z, DARK if x > x0 + 4 else st('polished_deepslate', 'east', True))
    # (After the air over the balcony, or it is gone again.)
    g.sign(a - 1, floor + 3, 56, 'west', 'shuts', 'NO BUTTON|ON THIS SIDE|SHUTS FROM|INSIDE ONLY', 'red', 'dark_oak')
    for z in (50, 58):
        g.box(a, floor - 5, z, a, floor - 3, z, DARK)
    for x in range(a, 17):                       # its south arm, round to the head of the stair
        for z in (60, 61):
            g.put(x, floor, z, DARK if z == 61 else 'smooth_stone')
            for k in (1, 2, 3):
                g.put(x, floor + k, z, '.')
        g.bars(x, floor + 1, 61)
        if x in (13, 16):
            g.put(x, floor - 1, 60, st('polished_deepslate', 'north', True))
    for i in range(6):                           # the stair: two wide, west up the south wall
        x, y = 22 - i, room + 1 + i
        for z in (60, 61):
            g.put(x, y, z, st('polished_andesite', 'west'))
            if i:
                g.put(x, y - 1, z, st('polished_andesite', 'east', True))
            for k in range(y + 1, y + 4):
                g.put(x, k, z, '.')
    for i in range(6):
        g.put(22 - i, room + i, 61, DARK if i == 0 else st('polished_andesite', 'east', True))
    for x, z in ((x0 + 1, 49), (x0 + 1, 60), (16, 61)):
        g.put(x, floor + 1, z, 'polished_deepslate_wall'); g.put(x, floor + 2, z, 'lantern[hanging=false]')
    # ---- the ladder from it to the crown, and what was the old one's way up
    for y in range(room + 1, floor):
        if base(g.get(18, y, 59)) == 'ladder':
            g.put(18, y, 59, '.')
    # ---- the crown: a platform, a yoke, and the mirror tipped to the north so that it shines at whoever comes up the road
    c0, c1, d0, d1 = a - 1, b + 1, n - 1, s + 1
    way = (c0, 50)                               # the ladder's place in it
    for x in range(c0, c1 + 1):
        for z in range(d0, d1 + 1):
            rim = x in (c0, c1) or z in (d0, d1)
            g.put(x, crown, z, DARK if rim else 'smooth_stone')
            for k in (1, 2):
                g.put(x, crown + k, z, '.')
            if rim:
                g.bars(x, crown + 1, z)
                g.put(x, crown - 1, z, st('polished_deepslate', 'east' if x == c0 else 'west' if x == c1 else 'south' if z == d0 else 'north', True))
    for y in range(floor + 1, crown + 1):
        g.put(way[0], y, way[1], 'ladder[facing=west]')
    g.put(way[0], crown + 1, way[1], '.')
    for x in (16, 24):
        g.box(x, crown + 1, 54, x, crown + 5, 54, DARK); g.put(x, crown + 6, 54, slab('polished_deepslate'))
        g.put(x, crown + 1, 53, st('polished_deepslate', 'south')); g.put(x, crown + 1, 55, st('polished_deepslate', 'north'))
    m = crown + 5
    for x in range(16, 25):
        for y in range(m - 4, m + 5):
            for z in range(49, 60):
                p = (x - 20, y - m, z - 54)
                along = (p[1] - p[2]) * .7071    # the mirror faces up and north
                r = math.sqrt(max(0, p[0] ** 2 + p[1] ** 2 + p[2] ** 2 - along ** 2))
                if x not in (16, 24) and r <= 3.7 and g.get(x, y, z) in AIR:
                    if -.2 <= along <= .6:
                        g.put(x, y, z, 'light_blue_stained_glass' if r <= 2.8 else ORANGE)
                    elif -1.1 <= along < -.2:
                        g.put(x, y, z, TILE)
    for x, z in ((a, n), (b, n), (a, s), (b, s)):
        g.put(x, crown + 1, z, 'redstone_torch')
    g.put(23, crown + 1, 57, 'chest[facing=north] @loot:noonday_mirror')
    g.put(17, crown + 1, 57, 'lantern[hanging=false]')
    for x in (19, 20, 21):                       # where the light goes in
        for z in (53, 54, 55):
            g.put(x, crown, z, 'glass')
            g.put(x, crown - 1, z, 'waxed_copper_grate' if x != 20 and z != 54 else '.')


def burnt(g):
    """The tower once the reactor has gone up inside it. The room held, and so did its door, which is bowed out of its frame:
    everything in there is slag and soot, its glass is black, and cracks run out of its corners and down the tower."""
    floor, room = 32, 26
    walls = (WHITE, PALE, 'calcite')
    # ---- inside: the cage has run down over its own foot, and what stood round it is charred
    for y in range(floor, 44):
        for x in range(13, 28):
            for z in range(49, 60):
                c, inside = base(g.get(x, y, z)), 13 < x < 27 and 49 < z < 59
                if 'stained_glass' in c or c == 'glass':
                    g.put(x, y, z, 'black_stained_glass' if not inside or noise(x, y, z, 7) < .3 else '.')
                elif not inside:
                    continue
                elif c in ('smooth_stone', TILE) and y in (floor, 43):
                    r = math.hypot(x - 20, z - 54) + (noise(x, 0, z, 3) - .5) * 2.4
                    g.put(x, y, z, 'blackstone' if r < 3.6 else 'cobbled_deepslate' if r < 5.4 else 'cracked_deepslate_tiles')
                elif c == 'ochre_froglight':
                    g.put(x, y, z, '.')
                elif 'copper' in c:
                    g.put(x, y, z, 'blackstone' if y <= 36 else 'waxed_oxidized_copper_grate' if noise(x, y, z, 11) < .42 else '.')
                elif c in (GREY, DARK):
                    g.put(x, y, z, 'blackstone' if noise(x, y, z, 12) < .5 else 'cobbled_deepslate')
                elif c not in ('.', '_', 'noon_ironwork', 'cryochamber'):
                    g.put(x, y, z, '.')         # the desk, the chair, whatever was on the walls
    for x in range(18, 23):
        for y in (floor + 2, floor + 3):         # every needle where it stuck
            g.put(x, y, 59, 'heroesevolved:noon_ironwork[facing=north,part=15]')
    g.put(24, floor + 2, 58, '.')
    # ---- the door, shut, and bowed out
    for c in range(3):
        for r in range(4):
            g.put(14, floor + 1 + r, 52 - c, '.')
            g.put(14, floor + 1 + r, 55 - c, f'heroesevolved:noon_ironwork[facing=west,part={16 + r * 3 + c}]')
    # ---- what got out round it: soot up the wall over the door and across the balcony before it
    for z in range(50, 59):
        for y in range(floor + 1, 44):
            near = math.hypot((z - 54) * .9, (y - 37.5) * .6)
            if base(g.get(13, y, z)) in walls and near + (noise(13, y, z, 21) - .5) * 1.8 < 3.1:
                g.put(13, y, z, GREY)
    for x in range(8, 13):
        for z in range(50, 60):
            if base(g.get(x, floor, z)) == 'smooth_stone' and math.hypot((x - 13) * .7, (z - 54) * .8) + (noise(x, 1, z, 22) - .5) * 1.7 < 2.7:
                g.put(x, floor, z, 'cobbled_deepslate' if noise(x, 2, z, 23) < .6 else GREY)
    # ---- the cracks: each starts at a corner of the room and wanders down one face of the tower
    def crack(face, u, y, down, lean, seed):
        for i in range(down):
            for du in ((0,) if noise(u, y, seed, 31) > .34 else (0, 1 if lean >= 0 else -1)):
                x, z = {'w': (13 if y >= floor else 16, u + du), 'e': (27 if y >= floor else 24, u + du), 'n': (u + du, 49 if y >= floor else 50), 's': (u + du, 59 if y >= floor else 58)}[face]
                if base(g.get(x, y, z)) in walls:
                    g.put(x, y, z, GREY if noise(x, y, z, 33) < .72 else 'cobbled_deepslate')
            step = noise(u, y, seed, 37)
            u += (1 if lean >= 0 else -1) if step < abs(lean) else 0
            y -= 1
    for args in (('w', 53, 32, 11, .3, 1), ('w', 56, 43, 10, .25, 2), ('w', 51, 38, 9, -.2, 3), ('w', 56, 31, 12, -.34, 4),
                 ('s', 17, 43, 9, .3, 5), ('s', 18, 31, 13, .28, 6), ('s', 23, 38, 8, -.3, 7), ('s', 22, 30, 10, -.25, 8),
                 ('n', 18, 43, 8, -.3, 9), ('n', 22, 31, 12, -.3, 10), ('n', 24, 41, 9, .2, 11),
                 ('e', 52, 43, 11, .3, 12), ('e', 55, 31, 13, -.3, 13), ('e', 57, 39, 8, -.2, 14)):
        crack(*args)


def of_tower(after):
    """One of the drawings the story lays over the tower: only the cells that are its own, or that the blast changes (NoonTower)."""
    g, scarred = noonday(Outpost(41, 54, 62, 16)), noonday(Outpost(41, 54, 62, 16))
    burnt(scarred)
    ox, oy, oz = HEAD_AT
    # (Both drawings have all of these, or putting the one back would leave the other's cracks.)
    marks = {(x, y, z) for y in range(oy, oy + HEAD_BOX[1]) for x in range(ox, ox + HEAD_BOX[0]) for z in range(oz, oz + HEAD_BOX[2]) if g.get(x, y, z) != scarred.get(x, y, z)}
    g = scarred if after else g
    g.shapes(); g.connect()
    out = Outpost(*HEAD_BOX)
    for y in range(HEAD_BOX[1]):
        for x in range(HEAD_BOX[0]):
            for z in range(HEAD_BOX[2]):
                X, Y, Z = x + ox, y + oy, z + oz
                c = g.get(X, Y, Z)
                board = Y <= 20 and 18 <= X <= 22 and Z in (57, 58)
                mine = Y >= 32 and X <= 28 and Z >= 48 or X <= 13 and Y >= 27 or Z >= 60 and Y >= 26 and X <= 22 or Y in (30, 31) and (X in (14, 15) or 25 <= X <= 27 or Z == 59) or X == 18 and Z == 59 and Y >= 27
                if board or (X, Y, Z) in marks or mine and '@loot' not in c and 'yellow_stained_glass' not in c:
                    out.put(x, y, z, c)
    out.signs = {k: v for k, v in g.signs.items() if any(f'@sign:{k}' in out.get(x, y, z) for y in range(HEAD_BOX[1]) for x in range(HEAD_BOX[0]) for z in range(HEAD_BOX[2]))}
    return out


def back_yard(g):
    """Behind the building: two fuel tanks, transformers, a dish that looks straight up."""
    G, Y = g.ground, g.ground + 1
    for cz, hollow in ((48, True), (56, False)):
        for x in range(4, 13):
            for z in range(cz - 4, cz + 5):
                d = math.hypot(x - 8, z - cz)
                if d <= 3.7:
                    g.put(x, G, z, DARK if d > 2.6 else 'smooth_stone')
                if d <= 3.3:
                    for y in range(Y, Y + 6):
                        g.put(x, y, z, '.' if hollow and d <= 2.4 else ORANGE if y == Y + 4 else PALE)
                    g.put(x, Y + 6, z, 'smooth_stone' if d <= 2.4 else slab('smooth_stone'))
                if d <= 1.5:
                    g.put(x, Y + 7, z, slab('smooth_stone'))
    g.put(8, G, 48, 'ladder[facing=north]'); g.put(8, Y + 5, 48, 'lantern[hanging=true]')
    g.put(5, Y, 48, trap('dark_oak', 'east', False, True)); g.put(5, Y + 1, 48, trap('dark_oak', 'east', True, True))   # its hatch, on the fence's side
    g.sign(12, Y + 2, 48, 'east', 'tank1', 'FUEL 1|DANGER', 'black', 'birch', False); g.sign(12, Y + 2, 56, 'east', 'tank2', 'FUEL 2|DANGER', 'black', 'birch', False)
    g.box(9, Y + 1, 52, 9, Y + 1, 52, DARK); g.put(9, Y, 52, DARK)
    # transformers, each with its bushings, and the line to the building
    for z in (44, 47):
        g.box(29, G, z, 34, G, z + 1, 'smooth_stone')
        g.box(30, Y, z, 33, Y + 1, z + 1, GREY)
        for x in (30, 32):
            g.put(x, Y + 2, z, DARK); g.put(x, Y + 3, z, 'lightning_rod[facing=up]')
        for x in (31, 33):
            g.put(x, Y + 2, z, slab('polished_deepslate'))
        for x in (29, 34):
            g.put(x, Y, z, trap('dark_oak', 'west' if x == 29 else 'east', False, True)); g.put(x, Y, z + 1, trap('dark_oak', 'west' if x == 29 else 'east', False, True))
    g.sign(31, Y + 1, 43, 'north', 'volts', 'NO SPARKS|NO WATER', 'black', 'birch', False)
    # the dish: a shallow bowl on a turning post, its feed held over the middle
    dx, dz = 32, 54
    for x in range(30, 35):
        for z in range(52, 57):
            if math.hypot(x - dx, z - dz) <= 2.3:
                g.put(x, G, z, DARK); g.put(x, Y, z, 'smooth_stone' if math.hypot(x - dx, z - dz) <= 1.5 else slab('smooth_stone'))
    g.box(dx, Y + 1, dz, dx, Y + 3, dz, DARK)
    level = lambda r: Y + 4 + round(r * r / 11)
    for x in range(dx - 6, dx + 7):
        for z in range(dz - 6, dz + 7):
            r = math.hypot(x - dx, z - dz)
            if r <= 5.4 and 26 < x < 39 and z < 60:
                y = level(r)
                g.put(x, y, z, WHITE if r < 4.7 else PALE)
                low = min(level(math.hypot(x + i - dx, z + j - dz)) for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                for yy in range(low, y):         # each step stands on the ring inside it
                    g.put(x, yy, z, PALE)
    for y in range(Y + 5, Y + 9):
        g.put(dx, y, dz, 'end_rod[facing=up]')
    g.put(dx, Y + 9, dz, ORANGE)


BUILDINGS = {
    'relay_station': (lambda: relay(Outpost(21, 38, 21)), 'A relay station, manned: the operator is out and everything is running.', {}),
    'relay_station_left': (lambda: relay(Outpost(21, 38, 21), True), 'A relay station its operator left in a hurry.', {'dark_ok': [(0, 0, 0, 20, 40, 20)]}),
    'noonday': (lambda: noonday(Outpost(41, 54, 62, 16)), 'Noonday: the solar telescope every relay reports to, and the hall under it.', {}),
    'noonday_tower': (lambda: of_tower(False), "Noonday's tower from its balcony up, with the reactor room: only the cells that are new.", {'part': True}),
    'noonday_tower_after': (lambda: of_tower(True), "The same after Volume Two's first chapter: burnt out and cracked, its door shut and bowed out.", {'part': True}),
}


def main(only):
    paths = []
    for name, (build, notes, more) in BUILDINGS.items():
        if not only or any(name.startswith(o) for o in only):
            paths.append(build().finish(name, notes, **more))
    sys.exit(0 if blueprint.validate([str(p) for p in paths]) else 1)


if __name__ == '__main__':
    main(sys.argv[1:])
