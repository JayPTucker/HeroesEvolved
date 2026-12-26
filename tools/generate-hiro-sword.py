"""Draws Hiro Nakamura's sword (December 2026, from the user's reference photo of a black katana): our own katana, its
model and its texture together, from one list of parts.

The sword stands in model space with the grip low on +Y and the blade up +Y (so it points forward from a hanging
hand, and LastDayCinematic.sword puts Sylar's palm at the grip's middle: the grip runs from -0.4 to 6.4 sixteenths and
must stay there). x is the blade's thickness, z runs from the spine (-z) to the edge (+z); everything is centred on 8, 8.

What makes it read as a katana rather than a stick:
- the blade bows toward the spine (sori), stair-stepped over twenty segments, and narrows a little toward the tip;
- every segment is two boxes: the spine's flat and a thinner edge box, so the ridge line and the bevel show from any
  side, with a temper line (hamon) wandering along the edge box;
- the tip (kissaki) is four steps that recede from the edge to the point on the spine line;
- the guard (tsuba) is an octagon of six boxes with a raised rim, brass spacers either side and a brass collar on the
  blade;
- the grip is cross-wrapped: dark strips crossing in an X, pale ray-skin diamonds between them, and a gold brush mark of
  our own on both flat sides.

The texture is a 512 by 256 sheet at 16 texels per model unit, one padded region per face, packed by a shelf packer; each face's
painter gets the texel's place on the sword and paints by it, so the temper line and the wrap run on across segments.

The hilt (December 2026, 2.0 part one): what is left once Sylar's last cut bursts the blade off it (endgame/LastCut). The
blade broke just off the guard and its pieces went into whoever held it, so only the fittings are left, with a short
jagged stub of blade above the collar, painted the same way, its broken end raw steel. (The item keeps the id
hiro_sword_shards.)

Snapped (December 2026, endgame/TriesGeometry): how the sword ended up one of the other times they tried, broken off a third of
the way up the blade. No item: a model on the whole sword's own texture, which hiro_sword_shards shows with custom model data 1, and only
on the bodies that film makes (client/hole/TriesFilm).

The sheath (December 2026, from the user's second photo: black lacquer, two riveted leather collars, a wide strap with
punched holes and a silver roller buckle) is worn on the back by whoever carries the sword (client/SwordBackLayer). It is
built in the sword's own space along the same bowing centreline, its mouth just under the guard, so the sword drawn with the
same matrix is in it, and sliding the sword along +Y takes it out. It is not an item: only a model and its texture. The strap
is a flat texture the layer lays over the chest and shoulder.

Run: py -3 tools/generate-hiro-sword.py
Writes textures/item/hiro_sword.png and models/item/hiro_sword.json, the hilt's hiro_sword_shards.png and .json, hiro_sword_snapped.json, and the
sheath's hiro_sword_sheath.png and .json with textures/entity/hiro_sword_strap.png.
Deterministic: regenerating changes nothing.
"""
import json
import math
from dataclasses import dataclass, field
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/heroesevolved"
TEX = ASSETS / "textures/item/hiro_sword.png"
MODEL = ASSETS / "models/item/hiro_sword.json"
SHARDS_TEX = ASSETS / "textures/item/hiro_sword_shards.png"
SHARDS_MODEL = ASSETS / "models/item/hiro_sword_shards.json"
SNAPPED_MODEL = ASSETS / "models/item/hiro_sword_snapped.json"
SHEATH_TEX = ASSETS / "textures/item/hiro_sword_sheath.png"
SHEATH_MODEL = ASSETS / "models/item/hiro_sword_sheath.json"
STRAP_TEX = ASSETS / "textures/entity/hiro_sword_strap.png"

WIDTH, HEIGHT = 512, 256   # the sheet
PER = 16                   # texels per model unit
UVX, UVY = 16 / WIDTH, 16 / HEIGHT   # uv units per texel, each way
PAD = 2

# ---------------------------------------------------------------- geometry (sixteenths)
CX = CZ = 8.0
GRIP_Y0, GRIP_Y1 = -0.4, 6.4            # keep: the Last Day film holds the sword by this grip's middle
GRIP_T, GRIP_W = 1.1, 1.6               # thickness (x) and width (z): a katana's grip is an oval, wider than thick
KASHIRA_Y0 = -1.0
FUCHI_Y1 = 6.95
SEPPA = 0.1
TSUBA_Y0, TSUBA_Y1 = FUCHI_Y1 + SEPPA, FUCHI_Y1 + SEPPA + 0.45
TSUBA_R = 1.55                          # the octagon's inradius (edge to centre)
HABAKI_Y0, HABAKI_Y1 = TSUBA_Y1 + SEPPA, TSUBA_Y1 + SEPPA + 1.0
BLADE_Y0 = HABAKI_Y1
BODY_Y1 = 23.0                          # where the tip begins
TIP_Y1 = 25.6
SORI = 0.6                              # how far the tip bows toward the spine
BLADE_W0, BLADE_W1 = 1.0, 0.86          # width at the collar and at the tip's start
BLADE_T0, BLADE_T1 = 0.3, 0.3           # one thickness: a taper put each segment's flat on its own plane, and the steps showed as seams
EDGE_T, BEVEL = 0.14, 0.36              # the edge box: its thickness, and how much of the width is bevel
SEGMENTS = 20                           # small steps: six segments showed as notches along the spine, twelve still did close up


def centre(y):
    """The blade's centreline at height y: it bows toward the spine as a katana does."""
    t = (y - BLADE_Y0) / (TIP_Y1 - BLADE_Y0)
    return CZ - SORI * t * t


def width(y):
    t = min(1.0, (y - BLADE_Y0) / (BODY_Y1 - BLADE_Y0))
    return BLADE_W0 + (BLADE_W1 - BLADE_W0) * t


def thickness(y):
    t = min(1.0, (y - BLADE_Y0) / (BODY_Y1 - BLADE_Y0))
    return BLADE_T0 + (BLADE_T1 - BLADE_T0) * t


# ---------------------------------------------------------------- colours
STEEL_DARK, STEEL, STEEL_LIGHT, STEEL_BRIGHT = (142, 148, 156), (178, 184, 192), (204, 209, 215), (226, 230, 234)
MUNE_DARK, MUNE = (92, 98, 106), (124, 130, 138)
HAMON, EDGE_WHITE = (230, 234, 236), (246, 247, 248)
IRON_DARK, IRON, IRON_LIGHT = (22, 22, 26), (40, 40, 46), (66, 66, 74)
GOLD_DARK, GOLD, GOLD_LIGHT = (146, 108, 38), (214, 176, 74), (244, 216, 124)
WRAP, WRAP_LIGHT, SEAM, KNOT = (18, 18, 22), (34, 34, 40), (52, 52, 60), (44, 44, 52)
SAME_DARK, SAME, SAME_LIGHT = (130, 123, 112), (164, 156, 144), (198, 190, 178)
OUTLINE = (10, 10, 12)


def lerp(a, b, k):
    k = max(0.0, min(1.0, k))
    return tuple(a[i] + (b[i] - a[i]) * k for i in range(3))


def add(c, d):
    return tuple(max(0, min(255, c[i] + d)) for i in range(3))


# ---------------------------------------------------------------- the parts
@dataclass
class Box:
    name: str
    lo: tuple
    hi: tuple
    faces: dict                      # face -> painter
    rotation: dict = None
    shade: bool = True
    seg: int = 0                     # which blade segment (for the brushed grain's phase)
    tip: float = 0.0                 # 0..1 along the tip
    first_tip: bool = False
    outer: int = 0                   # a guard corner: which local z side faces outward
    uv: dict = field(default_factory=dict)

    def extent(self, axis):
        return self.hi[axis] - self.lo[axis]


@dataclass
class Texel:
    """One texel of a face: where it is on the sword (absolute x, y, z and the face's own fractions)."""
    face: str
    x: float
    y: float
    z: float
    a: float      # across the face's u, 0..1
    b: float      # down the face's v, 0..1
    i: int
    j: int
    W: int
    H: int
    box: Box

    @property
    def fx(self): return (self.x - self.box.lo[0]) / max(self.box.extent(0), 1e-6)
    @property
    def fy(self): return (self.y - self.box.lo[1]) / max(self.box.extent(1), 1e-6)
    @property
    def fz(self): return (self.z - self.box.lo[2]) / max(self.box.extent(2), 1e-6)


def edge_lit(p, c, light, dark, rows=1):
    """A plate's look: its top-left texel rows lit, its bottom-right rows in shadow."""
    if p.j < rows or p.i < rows:
        return light
    if p.j >= p.H - rows or p.i >= p.W - rows:
        return dark
    return c


# blade -------------------------------------------------------------------
def grain(p):
    """Brushed steel: faint hairlines along the length that vary across the width only, the same on every segment so
    no seam shows between them."""
    t = p.fz
    return 4 * math.sin(t * 29) + 2.5 * math.sin(t * 71 + 2)


def flat(p):
    """The shinogi-ji, the flat between the spine and the ridge: darker by the spine, the ridge catching light."""
    t = p.fz
    c = lerp(STEEL_DARK, STEEL, t / 0.4)
    if t > 0.86:
        c = lerp(c, STEEL_BRIGHT, (t - 0.86) / 0.14)
    return add(c, grain(p))


def hamon_line(y):
    """Where the temper line sits across the bevel (0 ridge, 1 edge) at height y: it wanders."""
    return 0.42 + 0.15 * math.sin(y * 1.9 + 0.7) + 0.07 * math.sin(y * 4.7 + 2.1)


def bevel(p):
    """The bevel below the ridge: steel darkening into a misty temper line, then the hardened edge, near white."""
    t, b = p.fz, hamon_line(p.y)
    if t < b - 0.12:
        c = lerp(STEEL_DARK, STEEL, t / max(b - 0.12, 0.05))
    elif t < b + 0.06:
        c = lerp(STEEL, HAMON, (t - (b - 0.12)) / 0.18)
    else:
        c = lerp(HAMON, EDGE_WHITE, (t - b - 0.06) / max(1 - b - 0.06, 0.05))
    if t > 0.92:
        c = EDGE_WHITE
    return add(c, grain(p) * 0.5)


def mune(p):
    """The spine: dark steel, rounded (lighter along its middle)."""
    return lerp(MUNE_DARK, MUNE, 1 - abs(p.fx - 0.5) * 2)


def edge(p):
    return EDGE_WHITE


def steel_end(p):
    return STEEL


def broken(p):
    """A broken end: raw, crystalline steel, bright grains on dark."""
    n = math.sin(p.i * 12.9898 + p.j * 78.233 + p.box.seg * 3.1) * 43758.5453
    n -= math.floor(n)
    return lerp(STEEL_DARK, STEEL_BRIGHT, n * n)


def tip_flat(p):
    """A tip step's flat side: the temper line turns up to the point (the boshi), the yokote across its foot."""
    t, k = p.fz, p.box.tip
    b = max(0.12, 0.36 - 0.28 * k)
    if t < b:
        c = lerp(STEEL_DARK, STEEL, t / b)
    else:
        c = lerp(HAMON, EDGE_WHITE, (t - b) / max(1 - b, 0.05))
    if p.box.first_tip and p.j >= p.H - 1:
        c = lerp(c, STEEL_DARK, 0.55)
    return c


# fittings ----------------------------------------------------------------
def iron(p):
    return edge_lit(p, IRON, IRON_LIGHT, IRON_DARK)


def kashira_end(p):
    """The pommel's end: iron with the wrap's knot crossing it."""
    d = min(abs(p.a - p.b), abs(p.a + p.b - 1))
    if d < 0.13:
        return WRAP_LIGHT if d < 0.06 else WRAP
    return edge_lit(p, IRON, IRON_LIGHT, IRON_DARK)


def fuchi(p):
    """The collar under the guard: iron with a brass line along its top."""
    if p.j < 2:
        return GOLD_LIGHT if p.j == 0 else GOLD
    return edge_lit(p, IRON, IRON_LIGHT, IRON_DARK)


def brass(p):
    return edge_lit(p, GOLD, GOLD_LIGHT, GOLD_DARK)


def habaki(p):
    """The blade collar: brass with the diagonal seam a habaki has."""
    if abs(p.b - (0.22 + 0.5 * p.a)) < 0.05:
        return GOLD_DARK
    return edge_lit(p, GOLD, GOLD_LIGHT, GOLD_DARK)


RIM = 0.16


def tsuba_top(p):
    """A guard box's top or bottom: iron, with the raised rim along the octagon's outside."""
    box = p.box
    if box.outer:
        on_rim = (p.fz > 1 - RIM / box.extent(2)) if box.outer > 0 else (p.fz < RIM / box.extent(2))
    elif box.extent(0) > box.extent(2):
        on_rim = abs(p.x - CX) > TSUBA_R - RIM
    else:
        on_rim = abs(p.z - CZ) > TSUBA_R - RIM
    return IRON_LIGHT if on_rim else IRON


def tsuba_side(p):
    if p.j == 0:
        return IRON_LIGHT
    return IRON if p.j < p.H - 1 else IRON_DARK


# grip --------------------------------------------------------------------
D = 14.0            # texels from a window's centre to the next knot's
WIN_W, WIN_H = 0.26, 0.45
GRIP_LEN = (GRIP_Y1 - GRIP_Y0) * PER


def wrap(p, windows):
    """The cross wrap: two families of strip edges crossing in an X, the strips rounded between them, and on the flat
    sides a column of pale ray-skin diamonds alternating with the knots."""
    W, u, v = p.W, p.a * p.W, p.fy * GRIP_LEN
    k = (WIN_H * D) / (WIN_W * W)
    fa = v - k * (u - W / 2)
    fb = v + k * (u - W / 2)
    ra, rb = fa % (2 * D), fb % (2 * D)
    # the window column down the middle
    j = round(v / (2 * D))
    dd = abs(u - W / 2) / (WIN_W * W) + abs(v - 2 * j * D) / (WIN_H * D)
    if windows and dd < 1:
        if dd > 0.78:
            return SAME_LIGHT if v > 2 * j * D else SAME_DARK
        ui, vi = int(u), int(v)
        if (ui + vi) % 3 == 0 and (ui * 7 + vi * 3) % 5 < 2:
            return SAME_DARK
        return SAME
    # the strips' edges
    lines = (WIN_H * D, 2 * D - WIN_H * D)
    da = min(abs(ra - l) for l in lines)
    db = min(abs(rb - l) for l in lines)
    if min(da, db) < 0.55 * math.sqrt(1 + k * k):
        return SEAM
    # the strips themselves, rounded
    def crest(r):
        if lines[0] <= r <= lines[1]:
            return math.sin(math.pi * (r - lines[0]) / (lines[1] - lines[0]))
        return 0.0
    c = lerp(WRAP, WRAP_LIGHT, max(crest(ra), crest(rb)))
    # the knot where the strips fold over each other, between windows
    jk = round((v - D) / (2 * D))
    dk = abs(u - W / 2) / (0.2 * W) + abs(v - (2 * jk + 1) * D) / (0.28 * D)
    if windows and dk < 1:
        return lerp(KNOT, WRAP_LIGHT, 1 - dk) if v > (2 * jk + 1) * D else KNOT
    return c


def wrap_flat(p):
    return wrap(p, True)


def wrap_side(p):
    return wrap(p, False)


# the mark ----------------------------------------------------------------
def mark_strokes(W):
    """Our own brush mark, in texels (u toward the edge, v up the grip): a tall stroke that hooks toward the edge at
    the top, a short bar across its upper third, a flick and a dot at its foot."""
    c = W / 2
    return [
        ([(c, 37), (c - 0.8, 70)], 2.4),
        ([(c - 0.8, 70), (c + 1.6, 71.6), (c + 4.0, 70.6), (c + 5.0, 68.2), (c + 4.4, 65.6)], 2.2),
        ([(c - 4.2, 55.5), (c + 4.2, 57.2)], 2.0),
        ([(c, 37), (c + 3.6, 33.6)], 2.2),
        ([(c - 3.6, 34.2), (c - 3.6, 34.2)], 3.2),
    ]


def seg_dist(px, py, ax, ay, bx, by):
    dx, dy = bx - ax, by - ay
    l2 = dx * dx + dy * dy
    t = 0 if l2 == 0 else max(0.0, min(1.0, ((px - ax) * dx + (py - ay) * dy) / l2))
    qx, qy = ax + t * dx, ay + t * dy
    return math.hypot(px - qx, py - qy)


def mark_mask(W, H, mirrored):
    strokes = mark_strokes(W)
    mask = [[False] * W for _ in range(H)]
    for j in range(H):
        for i in range(W):
            u = (W - 1 - i if mirrored else i) + 0.5
            v = (H - 1 - j) * (GRIP_LEN / H) + 0.5
            for points, width_ in strokes:
                if any(seg_dist(u, v, *a, *b) < width_ / 2 for a, b in zip(points, points[1:] or points)):
                    mask[j][i] = True
                    break
    return mask


def paint_mark(px, x0, y0, W, H, mirrored):
    mask = mark_mask(W, H, mirrored)
    inside = lambda i, j: 0 <= i < W and 0 <= j < H and mask[j][i]
    for j in range(H):
        for i in range(W):
            if mask[j][i]:
                lit = not inside(i - 1, j) or not inside(i, j - 1)
                shadow = not inside(i + 1, j) or not inside(i, j + 1)
                c = GOLD_LIGHT if lit and not shadow else GOLD_DARK if shadow and not lit else GOLD
                px[x0 + i, y0 + j] = (*[int(v) for v in c], 255)
            elif any(inside(i + di, j + dj) for di in (-1, 0, 1) for dj in (-1, 0, 1)):
                px[x0 + i, y0 + j] = (*OUTLINE, 255)


# ---------------------------------------------------------------- the list of parts
def parts():
    boxes = []
    g = GRIP_T / 2, GRIP_W / 2
    boxes.append(Box("pommel cap", (CX - g[0] - 0.05, KASHIRA_Y0, CZ - g[1] - 0.05), (CX + g[0] + 0.05, GRIP_Y0, CZ + g[1] + 0.05),
                     {"north": iron, "south": iron, "east": iron, "west": iron, "down": kashira_end}))
    boxes.append(Box("grip", (CX - g[0], GRIP_Y0, CZ - g[1]), (CX + g[0], GRIP_Y1, CZ + g[1]),
                     {"north": wrap_side, "south": wrap_side, "east": wrap_flat, "west": wrap_flat}))
    boxes.append(Box("collar", (CX - g[0] - 0.05, GRIP_Y1, CZ - g[1] - 0.05), (CX + g[0] + 0.05, FUCHI_Y1, CZ + g[1] + 0.05),
                     {"north": fuchi, "south": fuchi, "east": fuchi, "west": fuchi}))
    s = g[0] + 0.12, g[1] + 0.12
    boxes.append(Box("spacer under the guard", (CX - s[0], FUCHI_Y1, CZ - s[1]), (CX + s[0], TSUBA_Y0, CZ + s[1]),
                     {"north": brass, "south": brass, "east": brass, "west": brass}))
    # the guard: an octagon of inradius TSUBA_R, from a plus of two boxes and four boxes turned 45 degrees over its corners
    r, h = TSUBA_R, TSUBA_R * (math.sqrt(2) - 1)
    boxes.append(Box("guard, across", (CX - r, TSUBA_Y0, CZ - h), (CX + r, TSUBA_Y1, CZ + h),
                     {"up": tsuba_top, "down": tsuba_top, "east": tsuba_side, "west": tsuba_side}))
    boxes.append(Box("guard, along", (CX - h, TSUBA_Y0, CZ - r), (CX + h, TSUBA_Y1, CZ + r),
                     {"up": tsuba_top, "down": tsuba_top, "north": tsuba_side, "south": tsuba_side}))
    corner_w = 0.66
    edge_len = math.hypot(r - h, r - h) + 0.04  # the diagonal edge, between (r, h) and (h, r)
    for sx in (-1, 1):
        for sz in (-1, 1):
            d = r - corner_w / 2
            cx, cz = CX + sx * d / math.sqrt(2), CZ + sz * d / math.sqrt(2)
            outer = sz
            faces = {"up": tsuba_top, "down": tsuba_top, "south" if outer > 0 else "north": tsuba_side}
            boxes.append(Box("guard, corner %s%s" % ("+" if sx > 0 else "-", "+" if sz > 0 else "-"),
                             (cx - edge_len / 2, TSUBA_Y0, cz - corner_w / 2), (cx + edge_len / 2, TSUBA_Y1, cz + corner_w / 2), faces,
                             rotation={"origin": [cx, TSUBA_Y0, cz], "axis": "y", "angle": 45 if sx * sz > 0 else -45}, outer=outer))
    boxes.append(Box("spacer over the guard", (CX - s[0], TSUBA_Y1, CZ - s[1]), (CX + s[0], HABAKI_Y0, CZ + s[1]),
                     {"north": brass, "south": brass, "east": brass, "west": brass}))
    hb = 0.3, 0.68
    boxes.append(Box("blade collar", (CX - hb[0], HABAKI_Y0, CZ - hb[1]), (CX + hb[0], HABAKI_Y1, CZ + hb[1]),
                     {"north": brass, "south": brass, "east": habaki, "west": habaki, "up": brass}))
    boxes.extend(blade(0, SEGMENTS))
    boxes.extend(tip())
    return boxes


STEP = (BODY_Y1 - BLADE_Y0) / SEGMENTS


def blade(first, last, top=None, prefix=""):
    """Blade segments first..last-1: each a flat spine box and a thinner edge box, placed on the bowing centreline.
    {@code top} (optional) cuts the last segment's flat and edge short at those heights, a jagged break."""
    boxes = []
    for i in range(first, last):
        ya, yb = BLADE_Y0 + i * STEP, BLADE_Y0 + (i + 1) * STEP
        ym = (ya + yb) / 2
        c, w, t = centre(ym), width(ym), thickness(ym)
        fy, ey = yb, yb
        if top and i == last - 1:
            fy, ey = ya + top[0] * STEP, ya + top[1] * STEP
        # No "down" face on the first segment: it sits on the collar's top and could never be seen.
        boxes.append(Box(prefix + "blade %d, flat" % (i + 1), (CX - t / 2, ya, c - w / 2), (CX + t / 2, fy, c + w / 2 - BEVEL),
                         {"north": mune, "east": flat, "west": flat}, shade=False, seg=i))
        boxes.append(Box(prefix + "blade %d, edge" % (i + 1), (CX - EDGE_T / 2, ya, c + w / 2 - BEVEL), (CX + EDGE_T / 2, ey, c + w / 2),
                         {"south": edge, "east": bevel, "west": bevel}, shade=False, seg=i))
    return boxes


def tip(prefix=""):
    """The tip: four steps back from the edge to the point, on the spine line."""
    boxes = []
    lengths = (0.8, 0.7, 0.6, 0.5)
    widths = (0.7, 0.5, 0.31, 0.14)
    thick = (0.26, 0.23, 0.2, 0.16)
    y = BODY_Y1
    for i, (ln, wd, th) in enumerate(zip(lengths, widths, thick)):
        ym = y + ln / 2
        spine = centre(ym) - width(BODY_Y1) / 2
        faces = {"north": mune, "south": edge, "east": tip_flat, "west": tip_flat}
        if i == len(lengths) - 1:
            faces["up"] = edge
        boxes.append(Box(prefix + "tip %d" % (i + 1), (CX - th / 2, y, spine), (CX + th / 2, y + ln, spine + wd), faces,
                         shade=False, tip=i / (len(lengths) - 1), first_tip=i == 0))
        y += ln
    return boxes


def shard_parts():
    """The hilt: the fittings and a stub of blade broken off jagged just above the collar, a segment and a half, the
    spine's flat standing higher than the edge. The rest of the blade is gone (in whoever held it)."""
    boxes = [b for b in parts() if not b.name.startswith(("blade ", "tip "))]
    stump = blade(0, 2, top=(0.55, 0.12))
    for b in stump[-2:]:
        b.faces["up"] = broken
    boxes.extend(stump)
    return boxes


SNAPS_AT = 7                         # the last blade segment there is any of


def snapped_parts(boxes):
    """The whole sword ({@code boxes}, packed and so with its texture's places) broken off in the middle of a segment: the flat a
    long splinter over the edge, and the bright steel of the break the spine's own."""
    out, was = [], {b.name: b for b in boxes}
    for b in boxes:
        if b.name.startswith("tip ") or b.name.startswith("blade ") and b.name != "blade collar" and int(b.name.split()[1].strip(",")) > SNAPS_AT:
            continue
        if b.name.startswith("blade %d," % SNAPS_AT):
            left = .95 if b.name.endswith("flat") else .25
            lo, hi, uv = b.lo, (b.hi[0], b.lo[1] + left * (b.hi[1] - b.lo[1]), b.hi[2]), {}
            for face, (u0, v0, u1, v1) in b.uv.items():
                uv[face] = (u0, v1 - left * (v1 - v0), u1, v1)
            u0, v0, u1, v1 = was["blade %d, flat" % SNAPS_AT].uv["north"]
            uv["up"] = (u0, v0, u1, v0 + .25 * (v1 - v0))
            b = Box(b.name, lo, hi, dict(b.faces, up=broken), shade=False, seg=b.seg)
            b.uv = uv
        out.append(b)
    return out


# ---------------------------------------------------------------- the sheath
SHEATH_Y0, SHEATH_Y1 = 7.62, 26.7       # its mouth, against the guard, and its foot, a finger past the point
SHEATH_SEGMENTS = 14
# An oval from two boxes a segment, crossed: (half thickness, half width) of each.
SHEATH_WIDE, SHEATH_THICK = (0.48, 0.98), (0.68, 0.72)
COLLARS = ((9.4, 11.2), (15.0, 16.8))   # the two leather collars the strap is sewn to
LACQUER_DARK, LACQUER, LACQUER_LIGHT, GLINT = (9, 9, 12), (19, 19, 25), (52, 54, 66), (132, 138, 156)
HORN, HORN_LIGHT = (28, 25, 24), (62, 56, 52)
LEATHER_DARK, LEATHER, LEATHER_LIGHT = (20, 18, 18), (38, 35, 34), (66, 61, 58)
SILVER_DARK, SILVER, SILVER_LIGHT = (104, 108, 116), (170, 175, 184), (228, 232, 238)


def around(p):
    """Where a texel sits round the sheath, 0 at its spine to 1 at its edge side."""
    return (p.z - (centre(p.y) - SHEATH_WIDE[1])) / (2 * SHEATH_WIDE[1])


def lacquer(p):
    """Polished black: a long soft light down the upper part of each flat with a thin bright glint in it."""
    if p.face in ("north", "south"):
        t = abs(p.fx - 0.5) * 2
        return lerp(LACQUER_LIGHT if p.face == "north" else LACQUER, LACQUER_DARK, t)
    t = around(p)
    c = lerp(LACQUER_DARK, LACQUER, 1 - abs(t - 0.45) * 1.6)
    band = max(0.0, 1 - abs(t - 0.32) / 0.13)
    c = lerp(c, LACQUER_LIGHT, band)
    if abs(t - 0.30) < 0.022:
        c = lerp(c, GLINT, 0.55 + 0.25 * math.sin(p.y * 0.8))
    return c


def horn(p):
    return edge_lit(p, HORN, HORN_LIGHT, LACQUER_DARK)


def mouth(p):
    """Looking into it: the slot the blade goes down, dark inside a horn rim."""
    if abs(p.x - CX) < 0.26 and abs(p.z - CZ) < 0.72:
        return (4, 4, 5)
    return HORN_LIGHT if abs(p.x - CX) < 0.36 and abs(p.z - CZ) < 0.82 else HORN


def leather(p):
    """A collar: worn leather, a stitched line along both rims, two rivets on each flat."""
    n = math.sin(p.i * 12.9898 + p.j * 78.233) * 43758.5453
    n -= math.floor(n)
    c = add(edge_lit(p, LEATHER, LEATHER_LIGHT, LEATHER_DARK), (n - 0.5) * 7)
    if p.j in (3, p.H - 4) and p.i % 4 < 2:
        c = (92, 86, 80)
    if p.face in ("east", "west"):
        for at in (0.27, 0.73):
            d = math.hypot((p.a - at) * p.W, p.j - (p.H - 1) / 2)
            if d < 2.1:
                c = SILVER_LIGHT if d < 1 else SILVER
            elif d < 3.1:
                c = LEATHER_DARK
    return c


def sheath_parts():
    boxes = []
    sides = ("north", "south", "east", "west")

    def ring(name, ya, yb, grow, painter, ends=(), about=None):
        c = centre((ya + yb) / 2) if about is None else about
        for part, (t, w) in (("wide", SHEATH_WIDE), ("thick", SHEATH_THICK)):
            faces = {f: painter for f in sides}
            faces.update({f: q for f, q in ends})
            boxes.append(Box("%s, %s" % (name, part), (CX - t - grow, ya, c - w - grow), (CX + t + grow, yb, c + w + grow), faces))

    ring("mouth", SHEATH_Y0, SHEATH_Y0 + 0.75, 0.07, horn, (("down", mouth), ("up", horn)))
    step = (SHEATH_Y1 - 0.8 - SHEATH_Y0 - 0.7) / SHEATH_SEGMENTS
    for i in range(SHEATH_SEGMENTS):
        ya = SHEATH_Y0 + 0.7 + i * step
        ring("sheath %d" % (i + 1), ya, ya + step, 0, lacquer)
    for i, (ya, yb) in enumerate(COLLARS):
        ring("leather collar %d" % (i + 1), ya, yb, 0.17, leather, (("down", leather), ("up", leather)))
    ring("foot", SHEATH_Y1 - 0.85, SHEATH_Y1, 0.05, horn, (("down", horn), ("up", horn)))
    return boxes


STRAP_W, STRAP_H, STRAP_BAND = 128, 64, 20      # 8 texels a pixel of the body: the band is 2.5 px wide


def strap():
    """The strap's sheet: the front's band (holes punched along its lower half) on top, a plain band under it, and the roller
    buckle below both, on clear."""
    img = Image.new("RGBA", (STRAP_W, STRAP_H), (0, 0, 0, 0))
    px = img.load()
    for row in (0, 1):
        for j in range(STRAP_BAND):
            for i in range(STRAP_W):
                n = math.sin(i * 12.9898 + (j + row * 40) * 78.233) * 43758.5453
                n -= math.floor(n)
                c = LEATHER_LIGHT if j == 0 else LEATHER_DARK if j == STRAP_BAND - 1 else LEATHER
                c = add(c, (n - 0.5) * 7 + 2 * math.sin(i * 0.21 + j))
                if j in (3, STRAP_BAND - 4) and i % 4 < 2:
                    c = (92, 86, 80)
                if row == 0 and 60 <= i < 123:                         # whole holes only
                    d = math.hypot((i - 60) % 9 - 4, j - (STRAP_BAND - 1) / 2)
                    if d < 1.7:
                        c = (5, 5, 6)
                    elif d < 2.7:
                        c = SILVER_DARK if j < STRAP_BAND / 2 else SILVER
                px[i, row * STRAP_BAND + j] = (*[int(round(v)) for v in c], 255)
    # the buckle: a rounded frame, its roller on the near side, the pin across
    x0, y0, W, H = 0, 40, 20, 24
    for j in range(H):
        for i in range(W):
            rim = min(i, j, W - 1 - i, H - 1 - j)
            corner = (i in (0, W - 1)) and (j in (0, H - 1))
            c = None
            if rim < 3 and not corner:
                c = SILVER_LIGHT if i == 0 or j == 0 else SILVER_DARK if i == W - 1 or j == H - 1 else SILVER
            if i >= W - 6 and 2 <= j < H - 2:                      # the roller
                k = (i - (W - 6)) / 5
                c = lerp(SILVER_LIGHT, SILVER_DARK, abs(k - 0.35) * 1.5)
            if abs(j - (H - 1) / 2) < 1.6 and i < W - 1:           # the pin
                c = SILVER_LIGHT if j < H / 2 else SILVER_DARK
            if c:
                px[x0 + i, y0 + j] = (*[int(round(v)) for v in c], 255)
    return img


# ---------------------------------------------------------------- packing and painting
def face_size(box, face):
    if face in ("north", "south"):
        return box.extent(0), box.extent(1)
    if face in ("east", "west"):
        return box.extent(2), box.extent(1)
    return box.extent(0), box.extent(2)


def place(box, face, a, b):
    """The sword's x, y, z at fractions a (along u) and b (along v) of a face, by vanilla's face orientation."""
    lo, hi = box.lo, box.hi
    at = lambda axis, f: lo[axis] + f * (hi[axis] - lo[axis])
    if face == "west":
        return lo[0], at(1, 1 - b), at(2, a)
    if face == "east":
        return hi[0], at(1, 1 - b), at(2, 1 - a)
    if face == "north":
        return at(0, 1 - a), at(1, 1 - b), lo[2]
    if face == "south":
        return at(0, a), at(1, 1 - b), hi[2]
    if face == "up":
        return at(0, a), hi[1], at(2, b)
    return at(0, a), lo[1], at(2, 1 - b)


def pack(boxes):
    """Shelf-packs every face's padded region; returns (image, regions by (box, face))."""
    items = []
    for box in boxes:
        for face in box.faces:
            w, h = face_size(box, face)
            W, H = max(1, math.ceil(w * PER - 1e-6)), max(1, math.ceil(h * PER - 1e-6))
            items.append((H + 2 * PAD, W + 2 * PAD, box, face, W, H))
    items.sort(key=lambda it: (-it[0], -it[1]))
    regions, x, y, row_h = {}, 0, 0, 0
    for rh, rw, box, face, W, H in items:
        if x + rw > WIDTH:
            x, y, row_h = 0, y + row_h, 0
        if y + rh > HEIGHT:
            raise SystemExit("the sheet is full: make it bigger")
        regions[(box.name, face)] = (x + PAD, y + PAD, W, H)
        x += rw
        row_h = max(row_h, rh)
    return regions


def paint(boxes, regions):
    img = Image.new("RGBA", (WIDTH, HEIGHT), (0, 0, 0, 0))
    px = img.load()
    for box in boxes:
        for face, painter in box.faces.items():
            x0, y0, W, H = regions[(box.name, face)]
            w, h = face_size(box, face)
            for j in range(-PAD, H + PAD):
                for i in range(-PAD, W + PAD):
                    ii, jj = max(0, min(W - 1, i)), max(0, min(H - 1, j))
                    a = min(1.0, (ii + 0.5) / (w * PER))
                    b = min(1.0, (jj + 0.5) / (h * PER))
                    x, y, z = place(box, face, a, b)
                    c = painter(Texel(face, x, y, z, a, b, ii, jj, W, H, box))
                    px[x0 + i, y0 + j] = (*[int(round(v)) for v in c], 255)
            if box.name == "grip" and face in ("east", "west"):
                paint_mark(px, x0, y0, W, H, mirrored=face == "east")
            box.uv[face] = [x0 * UVX, y0 * UVY, (x0 + w * PER) * UVX, (y0 + h * PER) * UVY]
    return img


def r3(v):
    return round(v + 0.0, 3)


def model(boxes, texture="hiro_sword", credit=None):
    elements = []
    for box in boxes:
        el = {"name": box.name, "from": [r3(v) for v in box.lo], "to": [r3(v) for v in box.hi]}
        if box.rotation:
            el["rotation"] = {"origin": [r3(v) for v in box.rotation["origin"]], "axis": box.rotation["axis"],
                              "angle": box.rotation["angle"]}
        if not box.shade:
            el["shade"] = False
        el["faces"] = {face: {"uv": [r3(v) for v in box.uv[face]], "texture": "#s"} for face in box.faces}
        elements.append(el)
    return {
        "credit": credit or "Heroes Evolved: Hiro Nakamura's sword, our own katana, written by tools/generate-hiro-sword.py with its "
                  "texture. Grip low on +Y, blade up +Y, so it points forward from a hanging hand; the grip's middle is "
                  "where the Last Day's film puts Sylar's palm. The gold mark on the grip is our own.",
        "parent": "minecraft:block/block",
        "textures": {"s": "heroesevolved:item/" + texture, "particle": "heroesevolved:item/" + texture},
        "elements": elements,
        "display": {
            # The hand's frame (ItemInHandLayer: translateToHand, X -90, Y 180, then 1/16 right, 2/16 forward, 10/16
            # down the arm): +X is the player's right, +Y points forward out of the fist, +Z runs up the arm toward
            # the shoulder. A display rotation turns about Z first, then Y, then X. So the blade lies along +Y like
            # vanilla's swords, turned 180 about Y so the edge faces the fingertips (down at the side), and tipped 10
            # degrees toward the shoulder: with the idle arm's 16.5-degree lift the blade rises about 30 degrees at the
            # side (22 put it across the face). The guard sits just in front of the fist and the long grip runs back
            # through the hand, its pommel out behind.
            "thirdperson_righthand": {"rotation": [10, 180, 0], "translation": [0, 0.95, 1.1], "scale": [0.9, 0.9, 0.9]},
            "thirdperson_lefthand": {"rotation": [10, 180, 0], "translation": [0, 0.95, 1.1], "scale": [0.9, 0.9, 0.9]},
            # vanilla turns a display's z roll first and its y turn after, so a roll meant for the screen went into
            # depth and the sword stood foreshortened; these angles are the X, Y, Z split of "flat side to the viewer,
            # blade up and across" (first person: up and 30 degrees left, leaning 15 degrees away).
            "firstperson_righthand": {"rotation": [90, -60, 105], "translation": [0.2, 2.4, 1.13], "scale": [0.58, 0.58, 0.58]},
            # (vanilla mirrors a left hand's y and z itself, so the same numbers go in both)
            "firstperson_lefthand": {"rotation": [90, -60, 105], "translation": [0.2, 2.4, 1.13], "scale": [0.58, 0.58, 0.58]},
            # corner to corner in a slot: the sword's middle (y 12.3) is 4.3 units up the blade, moved back to the centre
            "gui": {"rotation": [90, 45, -90], "translation": [-2.5, -2.5, 0], "scale": [0.82, 0.82, 0.82]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
            # an item frame draws its item at half size: this fills the frame corner to corner
            "fixed": {"rotation": [90, 45, -90], "translation": [-3.3, -3.3, 0], "scale": [1.1, 1.1, 1.1]},
        },
    }


def main():
    boxes = parts()
    regions = pack(boxes)
    img = paint(boxes, regions)
    TEX.parent.mkdir(parents=True, exist_ok=True)
    img.save(TEX, optimize=True)
    MODEL.write_text(json.dumps(model(boxes), indent=2) + "\n", encoding="utf-8", newline="\n")
    quads = sum(len(b.faces) for b in boxes)
    print("wrote %s and %s: %d boxes, %d faces" % (TEX.relative_to(ROOT), MODEL.relative_to(ROOT), len(boxes), quads))
    broken_off = snapped_parts(boxes)
    SNAPPED_MODEL.write_text(json.dumps(model(broken_off, credit="Heroes Evolved: Hiro Nakamura's sword as it ended up one of the other times (endgame/TriesGeometry), "
        "broken off a third of the way up, written by tools/generate-hiro-sword.py on the whole sword's texture."), indent=2) + "\n", encoding="utf-8", newline="\n")
    print("wrote %s: %d boxes" % (SNAPPED_MODEL.relative_to(ROOT), len(broken_off)))
    shards = shard_parts()
    img = paint(shards, pack(shards))
    img.save(SHARDS_TEX, optimize=True)
    hilt = model(shards, "hiro_sword_shards",
        "Heroes Evolved: Hiro Nakamura's sword after Sylar's last cut, written by tools/generate-hiro-sword.py with its "
        "texture from the sword's own parts: the hilt, the blade broken off just above the collar.")
    hilt["overrides"] = [{"predicate": {"custom_model_data": 1}, "model": "heroesevolved:item/hiro_sword_snapped"}]
    SHARDS_MODEL.write_text(json.dumps(hilt, indent=2) + "\n", encoding="utf-8", newline="\n")
    print("wrote %s and %s: %d boxes" % (SHARDS_TEX.relative_to(ROOT), SHARDS_MODEL.relative_to(ROOT), len(shards)))
    sheath = sheath_parts()
    img = paint(sheath, pack(sheath))
    img.save(SHEATH_TEX, optimize=True)
    worn = model(sheath, "hiro_sword_sheath",
        "Heroes Evolved: the sheath of Hiro Nakamura's sword, worn on the back (client/SwordBackLayer), written by "
        "tools/generate-hiro-sword.py with its texture in the sword's own space, so one matrix draws both.")
    del worn["display"]                  # never an item: the layer places it
    SHEATH_MODEL.write_text(json.dumps(worn, indent=2) + "\n", encoding="utf-8", newline="\n")
    strap().save(STRAP_TEX, optimize=True)
    print("wrote %s, %s and %s: %d boxes" % (SHEATH_TEX.relative_to(ROOT), SHEATH_MODEL.relative_to(ROOT), STRAP_TEX.relative_to(ROOT), len(sheath)))


if __name__ == "__main__":
    main()
