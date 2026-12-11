"""The Wither's Ossuary: a round blackstone floor walled in by a charnel ring of skull niches, under a vault of seven
giant fossil ribs on one spine with a torn hide stretched between them, as if the fight happens inside the ribcage of
something far bigger than the Wither. Regenerates its blueprints; no valuable ore. Every position the fight reads
(anchors, pillars, entrance, exit, walls, the arcs that fall and the rib that breaks) is WitherGeometry's.

It writes two files:

- ``wither_cage.blueprint``: the room as a fight begins. Cells the fight changes carry markers: ``wither:channel``
  (the glass over each channel), ``wither:bed`` (what burns under it), ``wither:node`` (the lamps on the channels),
  ``wither:skin`` (the hide between the ribs, shed in the last phase), ``wither:rib`` (the four ribs Vaultfall can
  pull down, with the lanterns hung from them) and ``wither:fissure`` (floor that cracks open
  with ember in the last phase).
- ``wither_rib_fallen.blueprint``: the piece of the middle rib that crashes down along the rim when the vessel breaks,
  placed east as drawn and west turned half round (wither/Ossuary).

    py -3 tools/generate-wither-arena.py
"""
from pathlib import Path
import bisect
import math, random
from blueprint_draft import StateGrid

ROOT = Path(__file__).resolve().parents[1]
rand = random.Random(4141)

# ---- WitherGeometry's numbers (a game test compares the markers with the Java) ----
RADIUS, WALL, WALL_HEIGHT = 29, 31, 10
FLOOR = 2                      # the floor's surface layer; fighters stand at y 3
TOP = FLOOR + WALL_HEIGHT      # the wall's top course: the ribs spring from here
ANCHORS = [(-20, 6, -12), (20, 6, -12), (0, 6, 23)]
PILLARS = [(-15, 6, 2, 12), (15, 6, 2, 11), (-9, -15, 1, 9), (9, -15, 1, 10), (-10, 17, 1, 8), (10, 17, 1, 9)]
EXIT_Z = -37
PEAK = FLOOR + 49              # the spine's underside at the vault's crown; usable flight to floor + 44
RIBS = (-24, -16, -8, 0, 8, 16, 24)
VAULT_RIBS = (-16, -8, 8, 16)  # the ribs Vaultfall pulls down (WitherGeometry.VAULT_RIBS): marked wither:rib
FALLEN_R, FALLEN_HALF = 26, 8  # the fallen rib lies along the rim on this circle, this far either side of the axis

W, H, D, AX, AZ = 85, 58, 90, 42, 43
g = StateGrid(W, H, D, fill='.')


def put(x, y, z, block):
    if not (-AX <= x < W - AX and 0 <= y < H and -AZ <= z < D - AZ): return
    g.put(x + AX, y, z + AZ, block if ':' in block.split(' ')[0].split('[')[0] else 'minecraft:' + block)


def get(x, y, z):
    if not (-AX <= x < W - AX and 0 <= y < H and -AZ <= z < D - AZ): return '.'
    return g.cells[y][z + AZ][x + AX]


def box(x0, y0, z0, x1, y1, z1, block):
    for x in range(min(x0, x1), max(x0, x1) + 1):
        for y in range(min(y0, y1), max(y0, y1) + 1):
            for z in range(min(z0, z1), max(z0, z1) + 1): put(x, y, z, block)


def brick(chance=.18):
    r = rand.random()
    return 'cracked_polished_blackstone_bricks' if r < chance else 'polished_blackstone_bricks'


def bone(axis='y'):
    return f'bone_block[axis={axis}]'


def noise(*k):
    """A steady 0..1 value for a cell: the same every run, whatever was drawn before it."""
    h = 2166136261
    for v in k:
        h = ((h ^ (int(v) & 0xFFFFFFFF)) * 16777619) & 0xFFFFFFFF
    h ^= h >> 15; h = (h * 2246822519) & 0xFFFFFFFF; h ^= h >> 13
    return (h & 0xFFFFFF) / 0xFFFFFF


# ---------------------------------------------------------------- foundation and floor
def spoke_of(angle, r, step=math.pi / 3):
    return min(abs(((angle + step / 2) % step) - step / 2) * r, 99)


for x in range(-34, 35):
    for z in range(-34, 35):
        r = math.hypot(x, z)
        if r > 33.5: continue
        put(x, 0, z, 'polished_blackstone_bricks')
        put(x, 1, z, 'blackstone')
        angle = math.atan2(z, x)
        if r > RADIUS + .5:
            put(x, FLOOR, z, 'polished_blackstone_bricks')
            continue
        spoke = spoke_of(angle, r)
        # Worn hardest where it fights: cracks gather toward the dais.
        floor = brick(.34 if r < 10 else .2 if r < 20 else .1)
        # A sunburst of joints across the middle court, one under each pilaster of the wall.
        if 13.6 < r < 21.4 and spoke_of(angle, r, math.pi / 12) < .5 and spoke > 1.5: floor = 'polished_blackstone'
        # Two rings of paler stone and a paler walk under the wall, so the floor reads from above.
        if 12.4 < r < 13.6 or 21.4 < r < 22.6: floor = 'polished_deepslate'
        if r > 26.6: floor = 'cracked_deepslate_tiles' if noise(x, z, 5) < .22 else 'deepslate_tiles'
        if 4 < r < 5.2: floor = 'chiseled_polished_blackstone'
        if r <= 4: floor = 'polished_blackstone'
        if rand.random() < .025 and 6 < r < 26.6: floor = 'blackstone'
        # Six channels run from the dais to the wall under dark glass: empty now, burning in the later phases.
        if 5.2 < r < 27.5 and spoke < .55:
            floor = 'black_stained_glass @wither:channel'
            put(x, 1, z, 'polished_basalt[axis=y] @wither:bed')
        put(x, FLOOR, z, floor)

# The dais: a six-pointed star of basalt round the center, its points meeting the channels.
for x in range(-5, 6):
    for z in range(-5, 6):
        r = math.hypot(x, z)
        a = math.atan2(z, x)
        star = 2.2 + 1.6 * abs(math.cos(3 * a)) ** 4
        if r <= star: put(x, FLOOR, z, 'polished_basalt[axis=y]')
put(0, FLOOR, 0, 'chiseled_polished_blackstone')

# Lit nodes where the channels cross the inner ring and where they meet the wall; a stud between them on each ring.
for i in range(6):
    a = i * math.pi / 3
    for rr in (13, 27):
        put(round(math.cos(a) * rr), FLOOR, round(math.sin(a) * rr), 'sea_lantern @wither:node')
    for rr in (13, 22):
        b = a + math.pi / 6
        put(round(math.cos(b) * rr), FLOOR, round(math.sin(b) * rr), 'chiseled_deepslate')

# ---------------------------------------------------------------- the charnel wall
NICHES = 24
for x in range(-34, 35):
    for z in range(-34, 35):
        r = math.hypot(x, z)
        if not (RADIUS + .5 < r <= WALL + 1.5): continue
        put(x, FLOOR + 1, z, 'polished_blackstone_bricks')          # plinth course
        for y in range(FLOOR + 2, TOP):
            put(x, y, z, brick(.15))
        # A string course two thirds of the way up, on the inner face.
        if r <= RADIUS + 1.5: put(x, FLOOR + 7, z, 'chiseled_polished_blackstone')
        put(x, TOP, z, 'polished_blackstone')
        if r > WALL + .5: put(x, TOP + 1, z, 'polished_blackstone_brick_wall')
for i in range(NICHES * 2):
    a = i * math.tau / (NICHES * 2)
    deg = math.degrees(a)
    if i % 2 == 0:
        # Pilaster: a basalt column standing proud of the wall, capped where the ribs will spring.
        for y in range(FLOOR + 1, TOP + 1):
            for rr in (RADIUS + .2, RADIUS + 1):
                put(round(math.cos(a) * rr), y, round(math.sin(a) * rr), 'polished_basalt[axis=y]' if y < TOP else 'chiseled_polished_blackstone')
    else:
        # A niche of the dead: a recess three high with bones heaped in it and a skull watching the floor.
        for y in range(FLOOR + 3, FLOOR + 6):
            for rr in (RADIUS + 1, RADIUS + 1.8):
                put(round(math.cos(a) * rr), y, round(math.sin(a) * rr), 'air')
        nx, nz = round(math.cos(a) * (RADIUS + 1.8)), round(math.sin(a) * (RADIUS + 1.8))
        put(nx, FLOOR + 2, nz, 'bone_block[axis=y]')
        fx, fz = round(math.cos(a) * (RADIUS + 1)), round(math.sin(a) * (RADIUS + 1))
        put(fx, FLOOR + 2, fz, 'polished_blackstone_brick_slab[type=top]')
        rot = round((deg + 90) / 22.5) % 16
        put(fx, FLOOR + 3, fz, f'skeleton_skull[rotation={rot}]' if i % 6 != 3 else f'wither_skeleton_skull[rotation={rot}]')
        put(nx, FLOOR + 3, nz, 'bone_block[axis=x]' if i % 4 == 1 else 'bone_block[axis=z]')
        if i % 4 == 1: put(nx, FLOOR + 4, nz, 'verdant_froglight[axis=y]')
        put(fx, FLOOR + 6, fz, 'chiseled_polished_blackstone')
        # A soul lantern in a slit over every niche: a crown of cold light round the top of the wall.
        put(fx, FLOOR + 8, fz, 'soul_lantern[hanging=false]')
        put(fx, FLOOR + 9, fz, 'air')

# ---------------------------------------------------------------- the way in: an arch through the wall to the return alcove
box(-3, FLOOR + 1, -34, 3, FLOOR + 6, -29, 'air')
box(-4, 0, -42, 4, FLOOR, -29, 'polished_blackstone_bricks')
for z in range(-42, -29):
    put(0, FLOOR, z, 'polished_blackstone')
box(-4, FLOOR + 1, -42, 4, FLOOR + 6, -42, 'polished_blackstone_bricks')
box(-4, FLOOR + 1, -42, -4, FLOOR + 6, -32, 'polished_blackstone_bricks')
box(4, FLOOR + 1, -42, 4, FLOOR + 6, -32, 'polished_blackstone_bricks')
box(-3, FLOOR + 1, -41, 3, FLOOR + 5, -32, 'air')
box(-4, FLOOR + 6, -42, 4, FLOOR + 7, -30, 'polished_blackstone')
box(-1, FLOOR + 1, -34, 1, FLOOR + 4, -34, 'polished_blackstone_bricks')     # the baffle: no sniping from the shelter
put(0, FLOOR + 5, -34, 'chiseled_polished_blackstone')
for x in (-3, 3):
    put(x, FLOOR + 5, -38, 'verdant_froglight[axis=y]')
# The arch's frame inside the Ossuary.
for y in range(FLOOR + 1, FLOOR + 8):
    for x in (-4, 4):
        put(x, y, -29, 'polished_basalt[axis=y]')
box(-4, FLOOR + 7, -29, 4, FLOOR + 7, -29, 'chiseled_polished_blackstone')
put(0, FLOOR + 1, -25, 'minecraft:air @spawn:fighter')

# A great fossil skull above the arch, staring down the Ossuary.
for x in range(-4, 5):
    for y in range(TOP, TOP + 7):
        for z in range(-35, -29):
            dx, dy, dz = x / 4.6, (y - TOP - 3) / 3.6, (z + 32) / 3.2
            if dx * dx + dy * dy + dz * dz <= 1: put(x, y, z, 'bone_block[axis=y]' if (x + y + z) % 4 else 'calcite')
for x in (-2, 2):
    box(x - 1 if x < 0 else x, TOP + 3, -30, x if x < 0 else x + 1, TOP + 4, -29, 'air')
    put(x, TOP + 3, -31, 'verdant_froglight[axis=y]')
for x in range(-3, 4, 2):
    put(x, TOP - 1, -29, 'calcite')          # teeth along the arch's lintel

# ---------------------------------------------------------------- the vault: seven ribs on a spine
def spine_height(z):
    k = min(1.0, abs(z) / 31.5)
    return TOP + (PEAK + 1 - TOP) * (1 - k ** 2.5) ** (1 / 2.5)


def rib_foot(z):
    """How far from the axis a rib at {@code z} stands on the wall (WitherGeometry.ribFoot)."""
    return math.sqrt(max(0, (WALL - .5) ** 2 - z * z))


_ARCS = {}


def _arc(z):
    """The vault's curve at {@code z} as points evenly spread by angle, with the length walked to each."""
    if z not in _ARCS:
        x0, hz = rib_foot(z), spine_height(z)
        points = []
        for i in range(601):
            t = i / 600 * math.pi / 2
            points.append((x0 * math.cos(t) ** (2 / 2.3), TOP + (hz - TOP) * math.sin(t) ** (2 / 2.3)))
        walked = [0.0]
        for a, b in zip(points, points[1:]):
            walked.append(walked[-1] + math.hypot(b[0] - a[0], b[1] - a[1]))
        _ARCS[z] = (points, walked)
    return _ARCS[z]


def rib_point(z, u):
    """
    A point on the vault at {@code z}: u is how far along the curve, 0 at the wall's top, 1 at the spine. Returns
    (distance from the axis, height). It walks the curve's own length: the curve leaves the wall straight up, and
    stepping evenly in x left the first four blocks above the wall empty, so every rib floated.
    """
    points, walked = _arc(z)
    target = max(0.0, min(1.0, u)) * walked[-1]
    i = bisect.bisect_left(walked, target)
    if i <= 0: return points[0]
    a, b = walked[i - 1], walked[i]
    k = (target - a) / (b - a) if b > a else 0.0
    return (points[i - 1][0] + (points[i][0] - points[i - 1][0]) * k, points[i - 1][1] + (points[i][1] - points[i - 1][1]) * k)


def stamp(cx, cy, cz, radius, block, along='y'):
    r = int(math.ceil(radius))
    for x in range(-r, r + 1):
        for y in range(-r, r + 1):
            if x * x + y * y > radius * radius: continue
            px, py = round(cx + x), round(cy + y)
            if math.hypot(px, cz) > WALL + 1.5 and py < TOP + 2: continue
            put(px, py, cz, block)


lamps = []
for zi, z in enumerate(RIBS):
    for side in (-1, 1):
        steps = 180
        hung = 0
        for s in range(steps + 1):
            u = s / steps
            x, y = rib_point(z, u)
            px = side * x
            thick = 1.55 - .45 * u
            pulled = ' @wither:rib' if z in VAULT_RIBS else ''
            for dz in (-1, 0, 1):
                stamp(px, y, z + dz, thick if dz == 0 else thick - .55, (bone('y' if u < .55 else 'x') if (s + dz) % 9 else 'calcite') + pulled)
            # Lanterns hang from the rib's underside, where it has come in .71 and .41 of the way from the wall.
            if hung < 2 and x <= rib_foot(z) * (.714, .414)[hung]:
                lamps.append((round(px), round(y - 2.2), z)); hung += 1
# The spine: vertebrae with dorsal spikes along the crown, unbroken where it falls steeply to the wall.
for z in range(-31, 32):
    hy = spine_height(z)
    low = min(round(hy), round(spine_height(z - 1 if z > 0 else z + 1)))
    for dx in (-1, 0, 1):
        for y in range(low, round(hy) + 2):
            put(dx, y, z, bone('z' if y >= round(hy) else 'y'))
    if z % 4 == 0:
        box(-2, round(hy) - 1, z, 2, round(hy) + 2, z, 'calcite')
        for dy in range(3, 6):
            put(0, round(hy) + dy, z, bone('y'))

# The hide between the ribs: a dark skin on the vault's own curve, two blocks thick so it never shows a pinhole, with
# thin ribs of cartilage between the great ones and tears the breach shows through. Everything marked wither:skin is
# shed in the last phase; the cartilage stays.
TEARS = [  # z, side, how far along the arc (0 wall, 1 spine), radius in blocks
    (-12, -1, .76, 4.6), (4, 1, .84, 5.2), (20, -1, .70, 3.6), (-20, 1, .72, 3.8), (12, 1, .50, 3.4),
    (-4, -1, .93, 4.2), (13, -1, .90, 3.2), (-27, 1, .79, 2.6), (-14, 1, .94, 2.8), (26, 1, .81, 2.4),
    (-18, -1, .38, 3.2), (-6, 1, .30, 2.8),
]


def arc_length(z):
    return _arc(z)[1][-1]


def torn(z, side, u, length):
    """0 inside a tear, 1 on its ragged edge, 2 on whole hide."""
    best = 2
    for (tz, ts, tu, tr) in TEARS:
        if ts != side: continue
        dz, du = z - tz, (u - tu) * length
        d = math.hypot(dz, du)
        ragged = tr * (.72 + .5 * noise(round(math.degrees(math.atan2(du, dz)) / 14), tz, 9))
        if d < ragged: return 0
        if d < ragged + 1.4: best = 1
    return best


def hide(x, y, z):
    # Patches a few blocks across, not salt and pepper: a hide has blotches.
    n = .7 * noise(x // 4, y // 3, z // 4, 3) + .3 * noise(x, y, z, 3)
    return ('smooth_basalt' if n < .58 else 'blackstone' if n < .8 else 'cobbled_deepslate') + ' @wither:skin'


for z in range(-30, 31):
    if rib_foot(z) < 2: continue
    length = arc_length(z)
    cartilage = z % 8 == 4
    steps = int(length * 3)
    for side in (-1, 1):
        for s in range(steps + 1):
            u = s / steps
            x, y = rib_point(z, u)
            px, py = round(side * x), round(y)
            state = torn(z, side, u, length)
            # One more cell outward, away from the room: out past the wall low down, up over the crown high up.
            ox, oy = (px + side, py) if u < .5 else (px, py + 1)
            for (cx, cy, outer) in ((px, py, False), (ox, oy, True)):
                if get(cx, cy, z) != '.': continue
                if math.hypot(cx, z) > WALL + 1.5 and cy < TOP + 2: continue
                if cartilage and not outer:
                    put(cx, cy, z, bone('y' if u < .55 else 'x'))
                elif state == 0: continue
                elif state == 1 and noise(cx, cy, z, 11) < .55: put(cx, cy, z, 'crying_obsidian @wither:skin')
                else: put(cx, cy, z, hide(cx, cy, z))

# Soul lanterns hanging from the knuckles on chains. A rib that can be pulled down takes its lanterns with it.
for (x, y, z) in lamps:
    if y <= FLOOR + 6: continue
    pulled = ' @wither:rib' if z in VAULT_RIBS else ''
    for dy in range(0, 3):
        if get(x, y - dy, z) == '.': put(x, y - dy, z, 'chain[axis=y]' + pulled)
    put(x, y - 3, z, 'soul_lantern[hanging=true]' + pulled)
    put(x, y + 1, z, 'bone_block[axis=y]' + pulled)

# ---------------------------------------------------------------- broken pillars: cover, and what its charge breaks on
for (px, pz, half, height) in PILLARS:
    box(px - half - 1, FLOOR + 1, pz - half - 1, px + half + 1, FLOOR + 1, pz + half + 1, 'chiseled_polished_blackstone')
    tallest = None
    for x in range(px - half, px + half + 1):
        for z in range(pz - half, pz + half + 1):
            edge = x in (px - half, px + half) or z in (pz - half, pz + half)
            top = FLOOR + height - (rand.randint(0, 3) if edge else rand.randint(0, 1))
            for y in range(FLOOR + 2, top + 1):
                put(x, y, z, 'polished_basalt[axis=y]' if (x == px - half or x == px + half) and (z == pz - half or z == pz + half) else brick(.3))
            if tallest is None or top > tallest[1]: tallest = ((x, z), top)
    (tx, tz), ty = tallest
    if half >= 2:
        put(tx, ty + 1, tz, 'soul_campfire[lit=true,facing=north,signal_fire=false]')
    # Fallen pieces heaped against its plinth (never loose on the open floor, where they would snag the Wither).
    for k in range(3 + half):
        a = rand.random() * math.tau
        fx, fz = round(px + math.cos(a) * (half + 2)), round(pz + math.sin(a) * (half + 2))
        if math.hypot(fx, fz) < RADIUS - 2 and get(fx, FLOOR + 1, fz) == '.':
            put(fx, FLOOR + 1, fz, 'polished_blackstone_brick_slab[type=bottom]' if k % 2 else 'cracked_polished_blackstone_bricks')

# ---------------------------------------------------------------- the three anchors, each cradled in bone
for i, (x, y, z) in enumerate(ANCHORS):
    box(x - 2, FLOOR + 1, z - 2, x + 2, FLOOR + 1, z + 2, 'polished_blackstone')       # the approach plate
    box(x - 1, FLOOR + 2, z - 1, x + 1, FLOOR + 2, z + 1, 'chiseled_polished_blackstone')
    put(x, FLOOR + 3, z, 'sea_lantern')
    # The cradle: an open cell two blocks tall where a Hunger Heart floats (wither/HungerHeart), roofed, open on all
    # four sides so it can be struck, aimed at or hit with a returned skull from any direction.
    put(x, y, z, f'minecraft:air @anchor:{i}')
    box(x - 1, y + 2, z, x + 1, y + 2, z, 'chiseled_polished_blackstone')
    # Bone talons at the corners, curling over the heart without closing its open faces.
    for sx in (-1, 1):
        for sz in (-1, 1):
            for yy in range(FLOOR + 2, y + 3):
                put(x + 2 * sx, yy, z + 2 * sz, bone('y'))
            put(x + 2 * sx, y + 3, z + sz, bone('z'))
            put(x + sx, y + 4, z + sz, 'calcite')
    put(x, y + 4, z, bone('y'))

# Scattered remains on the floor near the wall: no clutter in the fighting space.
for k in range(26):
    a = rand.random() * math.tau
    r = RADIUS - .6 - rand.random() * 1.2
    bx, bz = round(math.cos(a) * r), round(math.sin(a) * r)
    if abs(bx) <= 5 and bz < -20: continue
    if get(bx, FLOOR + 1, bz) != '.': continue
    put(bx, FLOOR + 1, bz, 'bone_block[axis=x]' if k % 3 == 0 else 'skeleton_skull[rotation=%d]' % rand.randint(0, 15) if k % 3 == 1 else 'polished_blackstone_brick_slab[type=bottom]')

# Drifts of the dead heaped against the wall in every third bay: bone two high, a skull on top, a cold torch beside.
drift = random.Random(909)
for i in range(1, NICHES * 2, 6):
    a = i * math.tau / (NICHES * 2)
    if abs(math.cos(a) * RADIUS) <= 7 and math.sin(a) < -.8: continue          # never across the way in
    for k in range(7):
        t = a + (drift.random() - .5) * .16
        r = RADIUS - .1 - drift.random() * 1.3
        bx, bz = round(math.cos(t) * r), round(math.sin(t) * r)
        if get(bx, FLOOR + 1, bz) != '.': continue
        put(bx, FLOOR + 1, bz, 'calcite' if k % 4 == 3 else bone('xz'[k % 2]))
        if r > RADIUS - .9 and k % 2 == 0 and get(bx, FLOOR + 2, bz) == '.':
            put(bx, FLOOR + 2, bz, bone('y'))
            if k == 0 and get(bx, FLOOR + 3, bz) == '.': put(bx, FLOOR + 3, bz, 'skeleton_skull[rotation=%d]' % drift.randint(0, 15))

# Where the floor cracks open in the last phase: a jagged fissure between each pair of channels, from the dais nearly
# to the wall, with a spur or two. The cells keep their stone until then.
crack = random.Random(77)
fissures = set()
for k in range(6):
    base = math.pi / 6 + k * math.pi / 3
    wander, r = 0.0, 6.4
    spurs = sorted(crack.sample(range(9, 23), 2))
    while r < 25.6:
        wander = max(-.14, min(.14, wander + (crack.random() - .5) * .07))
        fissures.add((round(math.cos(base + wander) * r), round(math.sin(base + wander) * r)))
        if spurs and r >= spurs[0]:
            spurs.pop(0)
            turn = (.5 if crack.random() < .5 else -.5) + (crack.random() - .5) * .2
            sx, sz = math.cos(base + wander) * r, math.sin(base + wander) * r
            for step in range(1, 4 + crack.randint(0, 3)):
                sa = base + wander + turn
                fissures.add((round(sx + math.cos(sa) * step * .8), round(sz + math.sin(sa) * step * .8)))
        r += .5
PAVING = ('minecraft:polished_blackstone_bricks', 'minecraft:cracked_polished_blackstone_bricks', 'minecraft:polished_blackstone',
          'minecraft:blackstone', 'minecraft:polished_deepslate')
cracked = 0
for (x, z) in sorted(fissures):
    here = get(x, FLOOR, z)
    if here in PAVING and get(x, FLOOR + 1, z) == '.':
        put(x, FLOOR, z, here + ' @wither:fissure'); cracked += 1

# Fill light a few blocks over the floor (invisible, no collision), so the floor reads without lamps standing in the
# fight; the vault's lanterns and the channel nodes carry the look.
for x in range(-24, 25, 8):
    for z in range(-24, 25, 8):
        if math.hypot(x, z) < 27 and get(x, FLOOR + 5, z) == '.': put(x, FLOOR + 5, z, 'light[level=12]')

put(0, FLOOR + 1, 0, 'minecraft:air @spawn:wither')

g.write(ROOT / 'src/main/resources/data/heroesevolved/blueprints/wither_cage.blueprint',
        name='wither_cage', anchor=(AX, 0, AZ),
        notes=['Generated by tools/generate-wither-arena.py: change the script, never this file. Floor at y=2, fighters at y=3.',
               'The Ossuary: floor radius 29, charnel wall to 31 and 10 high, seven fossil ribs on a spine with a torn hide between them; the crown is 49 above the floor.',
               'WitherGeometry: anchors (-20,6,-12), (20,6,-12), (0,6,23); entrance (0,3,-25); return breach (0,~5,-37) in the alcove.',
               'Markers the fight changes: wither:channel, wither:bed, wither:node, wither:skin, wither:rib, wither:fissure (wither/Ossuary).'])
skin = sum(1 for layer in g.cells for row in layer for cell in row if cell.endswith('@wither:skin'))
ribs = sum(1 for layer in g.cells for row in layer for cell in row if cell.endswith('@wither:rib'))
print(f'wrote wither_cage.blueprint: {skin} cells of hide, {cracked} fissure cells, {ribs} cells of rib that can be pulled down')

# ---------------------------------------------------------------- the fallen rib
# The middle rib's lower length, lying along the rim where it came down when the wall under it fell: a curved bone
# three blocks through, broken at both ends, with splinters against its inner side. Drawn for the east side; the anchor
# is the cell at (FALLEN_R, 0, 0), so it is placed at WitherGeometry.ORIGIN + (26, 0, 0), and half round for the west.
FX0, FX1 = FALLEN_R - 4, FALLEN_R + 2
f = StateGrid(FX1 - FX0 + 1, FLOOR + 5, FALLEN_HALF * 2 + 3, fill='_')


def fput(x, y, z, block):
    if FX0 <= x <= FX1 and 0 <= y < FLOOR + 5 and abs(z) <= FALLEN_HALF + 1:
        f.put(x - FX0, y, z + FALLEN_HALF + 1, 'minecraft:' + block)


for z in range(-FALLEN_HALF, FALLEN_HALF + 1):
    cx = math.sqrt(FALLEN_R ** 2 - z * z)
    k = abs(z) / FALLEN_HALF
    rho = 1.55 - .5 * k * k
    for dx in range(-2, 3):
        for dy in range(0, 4):
            px = round(cx) + dx
            if (px - cx) ** 2 + (dy + .5 - rho) ** 2 > rho * rho + .25: continue
            # The break at each end is ragged: marrow shows, and the top course is gone.
            if abs(z) == FALLEN_HALF and (dy > 0 and noise(px, dy, z, 21) < .6): continue
            fput(px, FLOOR + 1 + dy, z, 'calcite' if abs(z) >= FALLEN_HALF - 1 and dx == 0 or z % 5 == 0 and abs(dx) == 1 else 'bone_block[axis=z]')
# Splinters against its inner side (touching it, so nothing loose snags the Wither).
for (z, block) in ((-6, 'bone_block[axis=x]'), (-1, 'calcite'), (4, 'bone_block[axis=x]')):
    fput(round(math.sqrt(FALLEN_R ** 2 - z * z)) - 2, FLOOR + 1, z, block)
f.write(ROOT / 'src/main/resources/data/heroesevolved/blueprints/wither_rib_fallen.blueprint',
        name='wither_rib_fallen', anchor=(FALLEN_R - FX0, 0, FALLEN_HALF + 1),
        notes=['Generated by tools/generate-wither-arena.py: change the script, never this file.',
               'The piece of the middle rib that falls along the rim in the second phase; placed at ORIGIN + (26, 0, 0) and, half round, at ORIGIN + (-26, 0, 0).'])
print('wrote wither_rib_fallen.blueprint')
