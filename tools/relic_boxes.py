"""Box models with their own texture, for the relics (the Ship's Compass, the Lighthouse Lens, the Haitian's necklace).

A model is a list of Box: two corners in vanilla's sixteenths, and a painter for each face that shows. A painter is asked once a texel
and gets a Spot (where on the model it is); it answers a colour, (r, g, b) or (r, g, b, a), or None for nothing there, so one flat
square can be a round card with a hole in it. `disc` makes something round out of such a square and sixteen flat sides, which is as
round as a model's turns of 22.5 degrees allow. `save` packs the faces on a sheet and writes the texture and the model; `picture`
draws a model as a slot or a hand shows it, to look at without starting the game.

Used by generate-ships-compass.py, generate-lighthouse-lens.py and generate-haitian-necklace.py.
"""
import json
import math
from dataclasses import dataclass, field
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/heroesevolved"
PAD = 1


@dataclass
class Box:
    name: str
    lo: tuple
    hi: tuple
    faces: dict                     # face -> painter
    turn: tuple = None              # (axis, degrees, origin): one of -45, -22.5, 22.5, 45
    glow: int = 0                   # 0 to 15: its own light
    uv: dict = field(default_factory=dict)


@dataclass
class Spot:
    face: str
    x: float
    y: float
    z: float
    a: float                        # along the face, 0 to 1, and down it
    b: float
    i: int
    j: int
    w: int
    h: int


def mix(a, b, k):
    k = max(0.0, min(1.0, k))
    return tuple(x + (y - x) * k for x, y in zip(a, b))


def tone(c, d):
    """A colour a little lighter or darker (its alpha as it was)."""
    return tuple(max(0, min(255, v + d)) for v in c[:3]) + tuple(c[3:])


def noise(i, j, k=0):
    n = math.sin(i * 12.9898 + j * 78.233 + k * 37.719) * 43758.5453
    return n - math.floor(n)


def size(box, face):
    w, h, d = (box.hi[k] - box.lo[k] for k in range(3))
    return (w, h) if face in ("north", "south") else (d, h) if face in ("east", "west") else (w, d)


def place(box, face, a, b):
    """Where a face's fractions a (along its picture) and b (down it) are, as vanilla lays a face out."""
    at = lambda axis, f: box.lo[axis] + f * (box.hi[axis] - box.lo[axis])
    if face == "west":
        return box.lo[0], at(1, 1 - b), at(2, a)
    if face == "east":
        return box.hi[0], at(1, 1 - b), at(2, 1 - a)
    if face == "north":
        return at(0, 1 - a), at(1, 1 - b), box.lo[2]
    if face == "south":
        return at(0, a), at(1, 1 - b), box.hi[2]
    if face == "up":
        return at(0, a), box.hi[1], at(2, b)
    return at(0, a), box.lo[1], at(2, 1 - b)


SIDES = ("north", "south", "east", "west")


def solid(name, lo, hi, painter, but=(), **more):
    """A box with one painter on every face, but for the faces nobody can see."""
    return Box(name, lo, hi, {f: painter for f in SIDES + ("up", "down") if f not in but}, **more)


STEPS = ((0, 0), (0, 22.5), (0, -22.5), (0, 45), (1, 0), (1, 22.5), (1, -22.5), (1, 45))


def disc(name, at, r, lo, hi, axis="y", front=None, back=None, side=None, hole=0, inner=None, glow=0):
    """Something round about {@code axis} ("y": lying, "z": standing), sixteen-sided, r to the middle of a side. {@code at}: its middle on the
    other two axes. {@code front} paints the face on the high end, {@code back} the low one, {@code side} the rim; {@code hole}: the
    radius of an opening through it, its wall painted by {@code inner}."""
    boxes, (u, v) = [], at
    third = 1 if axis == "y" else 2
    point = lambda a, b, c: (a, c, b) if axis == "y" else (a, b, c)
    half = math.tan(math.pi / 16)

    def outside(p, radius):
        dx, dy = p.x - u, (p.z if axis == "y" else p.y) - v
        angle = math.atan2(dy, dx)
        return math.hypot(dx, dy) * math.cos((angle + math.pi / 16) % (math.pi / 8) - math.pi / 16) > radius

    def cut(painter):
        return lambda p: None if outside(p, r) or hole and not outside(p, hole) else painter(p)

    ends = ("up", "down") if axis == "y" else ("south", "north")
    faces = {f: cut(q) for f, q in zip(ends, (front, back)) if q}
    if faces:
        boxes.append(Box(name, point(u - r, v - r, lo), point(u + r, v + r, hi), faces, glow=glow))
    along = (("west", "east"), ("north", "south") if axis == "y" else ("down", "up"))
    origin = point(u, v, (lo + hi) / 2)
    for painter, radius, inward in ((side, r, False), (inner, hole, True)):
        if not painter or not radius:
            continue
        for long, angle in STEPS:
            turn = (axis, angle, origin) if angle else None
            h = radius * half
            for which in ((0, 1),) if not inward else ((0,), (1,)):
                a, b = (-radius, radius) if not inward else (-radius - .05, -radius) if which == (0,) else (radius, radius + .05)
                lows, highs = ((u + a, v - h), (u + b, v + h)) if long == 0 else ((u - h, v + a), (u + h, v + b))
                shown = {along[long][1 - k if inward else k]: painter for k in which}
                boxes.append(Box("%s, %s %d %g" % (name, "wall" if inward else "side", long, angle), point(*lows, lo), point(*highs, hi), shown, turn=turn, glow=glow))
    return boxes


# ---------------------------------------------------------------- the sheet

def paint(boxes, per):
    """Every face on one square sheet; the boxes learn where theirs are."""
    items = []
    for box in boxes:
        for face, painter in box.faces.items():
            w, h = size(box, face)
            items.append((max(1, math.ceil(h * per - 1e-6)), max(1, math.ceil(w * per - 1e-6)), box, face, painter))
    items.sort(key=lambda it: (-it[0], -it[1]))
    side = 64
    while True:
        spots, x, y, row = [], 0, 0, 0
        for h, w, *_ in items:
            if x + w + 2 * PAD > side:
                x, y, row = 0, y + row, 0
            spots.append((x + PAD, y + PAD))
            x, row = x + w + 2 * PAD, max(row, h + 2 * PAD)
        if y + row <= side:
            break
        side *= 2
    img = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    px = img.load()
    for (H, W, box, face, painter), (x0, y0) in zip(items, spots):
        w, h = size(box, face)
        for j in range(H):
            for i in range(W):
                a, b = min(1.0, (i + .5) / (w * per)), min(1.0, (j + .5) / (h * per))
                c = painter(Spot(face, *place(box, face, a, b), a, b, i, j, W, H))
                if c is None:
                    continue
                c = tuple(int(round(v)) for v in c)
                c = c if len(c) == 4 else c + (255,)
                for jj in range(-PAD if j == 0 else 0, PAD + 1 if j == H - 1 else 1):        # its own edge again round it, so nothing beside it bleeds in
                    for ii in range(-PAD if i == 0 else 0, PAD + 1 if i == W - 1 else 1):
                        px[x0 + i + ii, y0 + j + jj] = c
        k = 16 / side
        box.uv[face] = [x0 * k, y0 * k, (x0 + w * per) * k, (y0 + h * per) * k]
    return img


def model(boxes, texture, display=None, credit="", clear=False):
    r = lambda v: round(v + 0.0, 4)
    elements = []
    for box in boxes:
        e = {"name": box.name, "from": [r(v) for v in box.lo], "to": [r(v) for v in box.hi]}
        if box.turn:
            axis, angle, origin = box.turn
            e["rotation"] = {"origin": [r(v) for v in origin], "axis": axis, "angle": angle}
        if box.glow:
            e["shade"] = False
            e["neoforge_data"] = {"block_light": box.glow, "sky_light": box.glow}
        e["faces"] = {f: {"uv": [r(v) for v in box.uv[f]], "texture": "#s"} for f in box.faces}
        elements.append(e)
    out = {"credit": credit, "parent": "minecraft:block/block", "textures": {"s": "heroesevolved:item/" + texture, "particle": "heroesevolved:item/" + texture}}
    if clear:
        out["render_type"] = "minecraft:translucent"
    out["elements"] = elements
    if display:
        out["display"] = {k: {n: list(v) for n, v in zip(("rotation", "translation", "scale"), (t[0], t[1], (t[2],) * 3))} for k, t in display.items()}
    return out


def write(path, data):
    """A box to a line, or a model of a hundred is eight thousand of them."""
    lines = ['"%s": %s' % (k, "[\n  " + ",\n  ".join(json.dumps(e) for e in v) + "\n ]" if isinstance(v, list) else json.dumps(v)) for k, v in data.items()]
    path.write_text("{\n " + ",\n ".join(lines) + "\n}\n", encoding="utf-8", newline="\n")


# ---------------------------------------------------------------- a look at it

def turned(axis, degrees):
    c, s = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))
    return np.array({"x": [[1, 0, 0], [0, c, -s], [0, s, c]], "y": [[c, 0, s], [0, 1, 0], [-s, 0, c]], "z": [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[axis])


def picture(boxes, sheet, view=((30, 45, 0), (0, 0, 0), 1), pixels=320, back=(110, 110, 116)):
    """The model as {@code view}, one line of its display, turns it, seen from +z with the light vanilla's slots have, near enough."""
    tex = np.asarray(sheet).astype(np.float32)
    side = tex.shape[0]
    out = np.zeros((pixels, pixels, 3), np.float32) + back
    deep = np.full((pixels, pixels), -1e9, np.float32)
    (rx, ry, rz), move, scale = view
    m = turned("x", rx) @ turned("y", ry) @ turned("z", rz) * scale
    lights = [np.array(v) / np.linalg.norm(v) for v in ((-.4, .8, .75), (.5, .5, .6))]
    k = pixels / 18
    flat = []
    for box in boxes:
        spin, origin = (turned(box.turn[0], box.turn[1]), np.array(box.turn[2])) if box.turn else (np.eye(3), np.zeros(3))
        for face in box.faces:
            p = [m @ (spin @ (np.array(place(box, face, a, b)) - origin) + origin - 8) + np.array(move) for a, b in ((0, 0), (1, 0), (0, 1))]
            along, down = p[1] - p[0], p[2] - p[0]
            normal = np.cross(down, along)
            if normal[2] <= 1e-6:
                continue
            flat.append((p[0], along, down, normal / np.linalg.norm(normal), box, face))
    flat.sort(key=lambda f: (f[0] + (f[1] + f[2]) / 2)[2])
    for p0, along, down, normal, box, face in flat:
        lit = 1 if box.glow else min(1, .4 + .6 * sum(max(0, normal @ v) for v in lights))
        corners = [p0, p0 + along, p0 + down, p0 + along + down]
        xs, ys = [pixels / 2 + c[0] * k for c in corners], [pixels / 2 - c[1] * k for c in corners]
        x0, x1, y0, y1 = max(0, int(min(xs))), min(pixels, int(max(xs)) + 2), max(0, int(min(ys))), min(pixels, int(max(ys)) + 2)
        if x0 >= x1 or y0 >= y1:
            continue
        gx, gy = np.meshgrid((np.arange(x0, x1) + .5 - pixels / 2) / k - p0[0], -(np.arange(y0, y1) + .5 - pixels / 2) / k - p0[1])
        det = along[0] * down[1] - along[1] * down[0]
        if abs(det) < 1e-9:
            continue
        a, b = (gx * down[1] - gy * down[0]) / det, (gy * along[0] - gx * along[1]) / det
        z = p0[2] + a * along[2] + b * down[2]
        u0, v0, u1, v1 = (v * side / 16 for v in box.uv[face])
        tx, ty = np.clip((u0 + a * (u1 - u0)).astype(int), 0, side - 1), np.clip((v0 + b * (v1 - v0)).astype(int), 0, side - 1)
        t = tex[ty, tx]
        near = deep[y0:y1, x0:x1]
        show = (a >= 0) & (a < 1) & (b >= 0) & (b < 1) & (t[..., 3] > 25) & (z > near)
        alpha = np.where(show, t[..., 3] / 255, 0)[..., None]
        out[y0:y1, x0:x1] = out[y0:y1, x0:x1] * (1 - alpha) + t[..., :3] * lit * alpha
        near[show] = z[show]
    return Image.fromarray(np.clip(out, 0, 255).astype(np.uint8))


def sheet_of(shots, across=4):
    """Several pictures on one."""
    w, h = shots[0].size
    rows = math.ceil(len(shots) / across)
    out = Image.new("RGB", (w * min(across, len(shots)), h * rows))
    for i, s in enumerate(shots):
        out.paste(s, (i % across * w, i // across * h))
    return out
