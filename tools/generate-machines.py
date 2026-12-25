"""Draws the machines as real things and not painted cubes (December 2026): the Centrifuge, the Synthesis Station, the Suit
Fabricator, the Ability Dampener, the Fallfinder (id `meteor_radar`) and the Sky Shield (id `meteor_deflector`), with the
cryochamber's item. Textures and models both.

    python3 tools/generate-machines.py

Writes textures/block/<machine>_*.png and models/block/<machine>.json with its working twin `<machine>_on.json`. The
blockstates name those two models, so nothing else changes.

How a machine is painted: one picture for each way of looking at it (front, side, back, top), drawn as a flat elevation 16
pixels wide. Every box of the model takes its face from the place it stands in that picture (`box`), so a panel that comes
forward still carries the paint drawn there. Whatever has a look of its own (a flask, a rotor, a flame) has its own small
picture and its own `uv`. What glows while the machine works is a separate box marked `lit`, full bright, and moves by
its texture's frames.

Each still fills its whole block to the touch: its shape in the world is a full cube, as it was, so pipes, cables, lamps
and the lab's walls meet it as before. The blocks are `noOcclusion`, because light and the block behind show through.
"""
import json
import math
import random
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/heroesevolved"
BLOCK, MODELS = ASSETS / "textures/block", ASSETS / "models/block"

# Ramps, dark to light: the item icons' own (tools/generate-item-icons.py), so a machine and what it makes are one matter.
STEEL = [(38, 42, 52), (74, 82, 96), (120, 130, 146), (160, 170, 184), (212, 220, 230)]
SLATE = [(20, 24, 32), (34, 41, 52), (50, 59, 72), (74, 86, 102), (118, 132, 150)]
COPPER = [(74, 34, 26), (122, 60, 42), (172, 92, 60), (206, 122, 82), (246, 180, 136)]
GOLD = [(72, 44, 14), (140, 92, 26), (202, 146, 44), (240, 196, 84), (255, 240, 176)]
TEAL = [(12, 44, 54), (28, 92, 100), (52, 158, 158), (104, 226, 210), (206, 255, 244)]
RED = [(64, 12, 20), (124, 22, 34), (190, 36, 48), (234, 82, 82), (255, 190, 176)]
CLOTH = [(110, 72, 16), (164, 114, 26), (212, 160, 38), (244, 200, 72), (255, 234, 142)]
MAT = [(14, 48, 42), (24, 74, 62), (36, 98, 80), (70, 140, 114)]
HUM = [(30, 44, 54), (74, 104, 116), (130, 172, 178), (191, 227, 220), (244, 252, 250)]
FIRE = [(150, 50, 16), (240, 120, 30), (255, 190, 70), (255, 246, 200)]
CLEAR = (0, 0, 0, 0)


class Paper:
    """A picture being painted. Boxes are given as (left, top, right, bottom), right and bottom not included."""

    def __init__(self, seed=0, size=16):
        self.img = Image.new("RGBA", (size, size), CLEAR)
        self.rng = random.Random(seed)
        self.size = size

    def put(self, x, y, c, a=255):
        if 0 <= x < self.size and 0 <= y < self.size:
            self.img.putpixel((x, y), (*c, a) if len(c) == 3 else c)

    def fill(self, box, c, a=255):
        for y in range(box[1], box[3]):
            for x in range(box[0], box[2]):
                self.put(x, y, c, a)

    def panel(self, box, ramp, base=2, rough=.16):
        """Sheet metal: a lit edge above and to the left, a shadowed one below and to the right, a little wear between."""
        l, t, r, b = box
        for y in range(t, b):
            for x in range(l, r):
                i = base - (self.rng.random() < rough)
                if y == t:
                    i = base + 2
                elif y == b - 1:
                    i = base - 2
                elif x == l:
                    i = base + 1
                elif x == r - 1:
                    i = base - 1
                self.put(x, y, ramp[max(0, min(len(ramp) - 1, i))])

    def sunk(self, box, c, ramp):
        """A window or slot let into a panel: dark above, a lit lip below."""
        l, t, r, b = box
        self.fill(box, c)
        for x in range(l - 1, r + 1):
            self.put(x, t - 1, ramp[0])
            self.put(x, b, ramp[4])
        for y in range(t, b):
            self.put(l - 1, y, ramp[0])
            self.put(r, y, ramp[3])

    def rivets(self, places, ramp):
        for x, y in places:
            self.put(x, y, ramp[4])
            self.put(x, y + 1, ramp[0])

    def save(self, name):
        self.img.save(BLOCK / f"{name}.png")


def film(name, frames, frametime, interpolate=False):
    """An animated texture: its frames stacked, and its .mcmeta."""
    size = frames[0].size
    out = Image.new("RGBA", (size, size * len(frames)))
    for i, f in enumerate(frames):
        out.paste(f.img, (0, i * size))
    out.save(BLOCK / f"{name}.png")
    meta = {"animation": {"frametime": frametime, **({"interpolate": True} if interpolate else {})}}
    (BLOCK / f"{name}.png.mcmeta").write_text(json.dumps(meta, indent=2) + "\n", encoding="utf-8", newline="\n")


def box(lo, hi, tex, uv=None, lit=False, skip=(), tilt=None):
    """One box. `tex` is one texture for every face, or one by face with "all" for the rest; `uv` gives every face its own
    piece of its texture (or one by face), else a face takes the piece it stands on in the elevation. `tilt` is (axis, angle,
    the point it turns about); the game only allows angles of 22.5 degrees, or twice that."""
    x0, y0, z0 = lo
    x1, y1, z1 = hi
    own = {"north": [16 - x1, 16 - y1, 16 - x0, 16 - y0], "south": [x0, 16 - y1, x1, 16 - y0], "west": [z0, 16 - y1, z1, 16 - y0],
           "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0], "up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0]}
    wall = {"north": z0 == 0, "south": z1 == 16, "west": x0 == 0, "east": x1 == 16, "up": y1 == 16, "down": y0 == 0}
    faces = {}
    for face, at in own.items():
        name = tex.get(face, tex.get("all")) if isinstance(tex, dict) else tex
        if face in skip or name is None:
            continue
        given = uv.get(face, uv.get("all")) if isinstance(uv, dict) else uv
        faces[face] = {"uv": given or at, "texture": "#" + name}
        if wall[face]:
            faces[face]["cullface"] = face
    out = {"from": list(lo), "to": list(hi), "faces": faces}
    if lit:
        out["neoforge_data"] = {"block_light": 15, "sky_light": 15, "ambient_occlusion": False}
        out["shade"] = False
    if tilt:
        axis, angle, origin = tilt
        out["rotation"] = {"axis": axis, "angle": angle, "origin": list(origin)}
        for f in faces.values():
            f.pop("cullface", None)
    return out


def tidy(data):
    """A model as text, one line for each box: written out in full, the twelve of them come to seventeen thousand lines."""
    boxes = ",\n".join("    " + json.dumps(e) for e in data["elements"])
    rest = json.dumps({**data, "elements": "@"}, indent=2)
    return rest.replace('"elements": "@"', '"elements": [\n' + boxes + "\n  ]") + "\n"


def model(name, textures, elements, particle):
    used = sorted({f["texture"][1:] for e in elements for f in e["faces"].values()})
    data = {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",
            "textures": {"particle": f"heroesevolved:block/{particle}", **{k: f"heroesevolved:block/{textures.get(k, k)}" for k in used}}, "elements": elements}
    (MODELS / f"{name}.json").write_text(tidy(data), encoding="utf-8", newline="\n")


# ---------------------------------------------------------------- the Centrifuge

def centrifuge():
    """A steel bench centrifuge: a squat body with a readout on its front, an open bowl, a rotor with four tubes of blood
    in it, and a clear lid on a latch. Working, the rotor is a blur and the readout runs."""
    side = Paper(1)
    side.panel((0, 7, 16, 15), STEEL)
    side.fill((0, 15, 16, 16), SLATE[0])
    side.panel((0, 4, 16, 7), STEEL, 3, 0)
    side.fill((0, 11, 16, 12), RED[2])  # one red band right round it
    side.fill((0, 12, 16, 13), RED[1])
    side.rivets(((1, 8), (14, 8)), STEEL)
    side.save("centrifuge_side")

    back = Paper(2)
    back.img.paste(side.img)
    for y in (8, 10, 13):
        back.fill((4, y, 12, y + 1), SLATE[0])
        back.fill((4, y + 1, 12, y + 2), STEEL[4] if y != 10 else STEEL[3])
    back.save("centrifuge_back")

    def front(step=None):
        p = Paper(3)
        p.img.paste(side.img)
        p.panel((2, 8, 14, 14), SLATE, 3, 0)
        p.sunk((4, 10, 9, 12), (8, 20, 24), SLATE)
        for i, x in enumerate(range(4, 9)):  # the readout: a bar for the speed
            if step is None:
                if i == 0:
                    p.put(x, 11, TEAL[1])
            else:
                high = (i * 3 + step * 5) % 7 > 2
                p.put(x, 11, TEAL[3])
                p.put(x, 10, TEAL[4] if high else TEAL[1])
        p.put(11, 10, RED[3] if step is None else RED[1])
        p.put(12, 10, TEAL[1] if step is None else TEAL[4])
        p.put(11, 12, STEEL[4])
        p.put(12, 12, STEEL[2])
        return p

    front().save("centrifuge_front")
    film("centrifuge_front_on", [front(i) for i in range(6)], 3)

    # From above: the rim, the dark bowl, and the rotor's disc lying in it.
    top = Paper(4)
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            lit = x + y < 15
            c = STEEL[3] if max(abs(x - 7.5), abs(y - 7.5)) > 6 else SLATE[0] if d > 5.6 else SLATE[1]
            if x == 0 or y == 0:
                c = STEEL[4]
            elif x == 15 or y == 15:
                c = STEEL[1]
            elif 3.4 < d <= 4.7:
                c = STEEL[3] if lit else STEEL[2]
            elif d <= 3.4:
                c = STEEL[2] if lit else STEEL[1]
            top.put(x, y, c)
    top.save("centrifuge_top")

    # The lid: a steel hoop, clear in the middle but for two streaks of light.
    lid = Paper(5)
    for y in range(16):
        for x in range(16):
            e = min(x, y, 15 - x, 15 - y)
            if e == 1:
                lid.put(x, y, STEEL[4] if x == 1 or y == 1 else STEEL[2])
            elif e == 2 and (x in (2, 13)) and (y in (2, 13)):
                lid.put(x, y, STEEL[3])
    for x, y in ((4, 6), (5, 5), (6, 4), (5, 7), (6, 6), (7, 5), (9, 12), (10, 11), (11, 10)):
        lid.put(x, y, (232, 248, 255))
    lid.save("centrifuge_lid")

    parts = Paper(6)  # four 4 by 4 swatches: a tube of blood, the hub, the latch, dark
    parts.panel((0, 0, 4, 4), RED, 2, 0)
    parts.fill((0, 0, 4, 1), TEAL[3])
    parts.panel((4, 0, 8, 4), STEEL, 3, 0)
    parts.panel((8, 0, 12, 4), GOLD, 2, 0)
    parts.fill((12, 0, 16, 4), SLATE[0])
    parts.save("centrifuge_parts")

    # The rotor turning: arms smeared round a ring, a sixteenth of a turn a frame, so four frames come round to the start.
    frames = []
    for step in range(4):
        p = Paper(7)
        for y in range(16):
            for x in range(16):
                dx, dy = x - 7.5, y - 7.5
                d = math.hypot(dx, dy)
                if d > 5:
                    continue
                a = (math.atan2(dy, dx) / (math.pi / 2) - step / 4) % 1  # 0 on an arm, then falling behind it
                if d < 1.3:
                    c = STEEL[4]
                elif d < 2.4:
                    c = STEEL[3 if a < .5 else 2]
                else:
                    c = RED[4] if a < .12 else RED[3] if a < .34 else RED[2] if a < .62 else TEAL[2] if a < .8 else RED[1]
                p.put(x, y, c)
        frames.append(p)
    film("centrifuge_spin", frames, 1)

    tube, hub, latch = [0, 0, 4, 4], [4, 0, 8, 4], [8, 0, 12, 4]

    def build(on):
        f = "centrifuge_front_on" if on else "centrifuge_front"
        round_ = {"north": f, "south": "centrifuge_back", "west": "centrifuge_side", "east": "centrifuge_side", "up": "centrifuge_top", "down": "centrifuge_side"}
        rim = {"all": "centrifuge_side", "up": "centrifuge_top"}
        e = [
            box((1, 0, 1), (15, 1, 15), "centrifuge_side", skip=("up",)),
            box((0, 1, 1), (16, 9, 16), round_),
            box((2, 2, 0), (14, 8, 1), {**round_, "up": "centrifuge_front", "down": "centrifuge_front", "west": "centrifuge_front", "east": "centrifuge_front"},
                uv={"up": [2, 8, 14, 9], "down": [2, 13, 14, 14], "west": [2, 8, 3, 14], "east": [13, 8, 14, 14]}, skip=("south",)),
            box((1, 9, 1), (15, 12, 3), rim, skip=("down",)),
            box((1, 9, 13), (15, 12, 15), rim, skip=("down",)),
            box((1, 9, 3), (3, 12, 13), rim, skip=("down", "north", "south")),
            box((13, 9, 3), (15, 12, 13), rim, skip=("down", "north", "south")),
            # the lid, its latch and its hinge
            box((1, 12, 1), (15, 13, 15), {"up": "centrifuge_lid", "down": "centrifuge_lid", "all": "centrifuge_side"}, uv={"north": [1, 4, 15, 5], "south": [1, 4, 15, 5], "west": [1, 4, 15, 5], "east": [1, 4, 15, 5]}),
            box((6, 10, 0), (10, 13.5, 1), "centrifuge_parts", uv=latch),
            box((4, 11, 15), (12, 13.5, 16), "centrifuge_parts", uv=hub),
        ]
        if on:
            e.append(box((2, 11, 2), (14, 11, 14), {"up": "centrifuge_spin"}, lit=True))
            e.append(box((6.5, 9, 6.5), (9.5, 11.5, 9.5), "centrifuge_parts", uv=hub, skip=("down",)))
        else:
            e.append(box((6.5, 9, 6.5), (9.5, 11.5, 9.5), "centrifuge_parts", uv=hub, skip=("down",)))
            for x, z in ((7, 3.5), (7, 10.5), (3.5, 7), (10.5, 7)):
                e.append(box((x, 9, z), (x + 2, 11.5, z + 2), "centrifuge_parts", uv={"all": tube, "up": [0, 0, 4, 1]}, skip=("down",)))
        return e

    model("centrifuge", {}, build(False), "centrifuge_side")
    model("centrifuge_on", {}, build(True), "centrifuge_side")


# ---------------------------------------------------------------- the Synthesis Station

def synthesis_station():
    """A chemist's bench: a copper cabinet under a slate worktop, three flasks over three burners (saline, compound and
    Formula, as they come), and the still behind that feeds them through one pipe. Working, the burners light and the
    flasks boil."""
    side = Paper(11)
    side.panel((0, 9, 16, 15), COPPER)
    side.fill((0, 15, 16, 16), SLATE[0])
    side.panel((0, 8, 16, 9), SLATE, 3, 0)
    side.fill((0, 8, 16, 9), SLATE[4])
    for x in (5, 10):  # its boards
        side.fill((x, 10, x + 1, 14), COPPER[1])
        side.fill((x + 1, 10, x + 2, 14), COPPER[3])
    side.save("synthesis_station_side")

    front = Paper(12)
    front.img.paste(side.img)
    front.panel((1, 10, 8, 15), COPPER, 3, .1)
    front.panel((8, 10, 15, 15), COPPER, 3, .1)
    for x in (6, 9):
        front.put(x, 11, GOLD[4])
        front.put(x, 12, GOLD[2])
    front.save("synthesis_station_front")

    top = Paper(13)
    top.panel((0, 0, 16, 16), SLATE, 2, .3)
    for y in range(16):  # a copper edge all round the slate
        for x in range(16):
            if min(x, y, 15 - x, 15 - y) == 0:
                top.put(x, y, COPPER[4] if x == 0 or y == 0 else COPPER[1])
    for x, y in ((2, 9), (3, 9), (6, 11), (13, 2)):  # spills
        top.put(x, y, TEAL[1])
    top.save("synthesis_station_top")

    still = Paper(14)  # the boiler: a lit shoulder down its left, two hoops of rivets
    for y in range(16):
        for x in range(16):
            t = x / 15
            i = 4 if .12 < t < .26 else 3 if t < .5 else 2 if t < .8 else 1
            if y in (0, 8):
                i = min(4, i + 1)
            if y in (7, 15):
                i = max(0, i - 2)
            if y in (3, 11) and x % 3 == 1:
                i = 4
            still.put(x, y, COPPER[i])
    still.save("synthesis_station_still")

    parts = Paper(15)
    parts.panel((0, 0, 4, 4), SLATE, 1, 0)  # a burner
    parts.panel((4, 0, 8, 4), COPPER, 3, 0)  # pipe
    parts.fill((8, 0, 12, 4), (236, 236, 226))  # the dial: white, a needle, a red mark
    for x, y in ((8, 0), (11, 0), (8, 3), (11, 3)):
        parts.put(x, y, GOLD[2])
    parts.put(9, 2, SLATE[0])
    parts.put(10, 1, SLATE[0])
    parts.put(11, 1, RED[2])
    parts.panel((12, 0, 16, 4), GOLD, 2, 0)
    for i, (ramp, at) in enumerate(((RED, 0), (TEAL, 4), (GOLD, 8))):  # the little bottles on the back shelf
        parts.panel((at, 4, at + 4, 8), ramp, 2, 0)
        parts.fill((at, 4, at + 4, 5), (222, 236, 242))
    parts.save("synthesis_station_parts")

    # Glass: a rim and one streak, clear between.
    glass = Paper(16)
    for y in range(8):
        for x in range(8):
            if x in (0, 7) or y in (0, 7):
                glass.put(x, y, (190, 222, 232) if x == 0 or y == 0 else (118, 160, 178))
    for x, y in ((2, 2), (2, 3), (2, 4), (3, 2), (5, 5)):
        glass.put(x, y, (250, 255, 255))
    glass.save("synthesis_station_glass")

    liquids = [[(96, 160, 206), (136, 200, 234), (200, 234, 250)], [TEAL[2], TEAL[3], TEAL[4]], [(214, 134, 28), (255, 190, 56), (255, 240, 170)]]

    def brew(step=None):
        """The three liquids side by side, each a 5 pixel swatch: still, or boiling with bubbles that climb."""
        p = Paper(17)
        for i, (deep, mid, light) in enumerate(liquids):
            for y in range(16):
                for x in range(5):
                    p.put(i * 5 + x, y, light if y == 0 else mid if y < 9 or x < 2 else deep)
            for n in range(4):
                if step is None:
                    continue
                y = 15 - (step * 2 + n * 5 + i * 3) % 16
                p.put(i * 5 + (n * 2 + i) % 5, y, (255, 255, 255))
        return p

    brew().save("synthesis_station_brew")
    film("synthesis_station_brew_on", [brew(i) for i in range(8)], 3)

    frames = []
    for step in range(6):
        p = Paper(20 + step)
        for y in range(16):
            for x in range(16):
                tongue = 7 + 5 * math.sin(x * 1.9 + step * math.pi / 3) + 2 * math.sin(x * .8 - step * math.pi * 2 / 3)
                if y > 15 - tongue:
                    h = (y - (15 - tongue)) / max(1, tongue)
                    p.put(x, y, FIRE[3] if h > .75 else FIRE[2] if h > .45 else FIRE[1])
        frames.append(p)
    film("synthesis_station_flame", frames, 2)

    burner, pipe, dial, brass = [0, 0, 4, 4], [4, 0, 8, 4], [8, 0, 12, 4], [12, 0, 16, 4]
    P, G = "synthesis_station_parts", "synthesis_station_glass"

    def build(on):
        round_ = {"north": "synthesis_station_front", "all": "synthesis_station_side", "up": "synthesis_station_top"}
        b = "synthesis_station_brew_on" if on else "synthesis_station_brew"
        e = [
            box((1, 0, 2), (15, 1, 15), "synthesis_station_side", skip=("up",)),
            box((0, 1, 1), (16, 7, 16), round_, skip=("up",)),
            box((0, 7, 0), (16, 8, 16), round_, uv={"north": [0, 8, 16, 9], "south": [0, 8, 16, 9], "west": [0, 8, 16, 9], "east": [0, 8, 16, 9]}),
            # the still, its dome, and the pipe over the flasks
            box((1, 8, 10), (6, 14, 15), "synthesis_station_still", uv={"all": [0, 0, 16, 16], "up": [2, 1, 14, 7]}, skip=("down",)),
            box((2, 14, 11), (5, 15.5, 14), "synthesis_station_still", uv={"all": [0, 0, 16, 7], "up": [2, 1, 10, 7]}, skip=("down",)),
            box((3.5, 14.5, 5), (4.5, 15.5, 11), P, uv=pipe),
            box((2.5, 14.5, 4), (13.5, 15.5, 5), P, uv=pipe),
            box((2.5, 14.25, 3.5), (3.5, 15.75, 5.5), P, uv=brass),
            box((7.5, 14.25, 3.5), (8.5, 15.75, 5.5), P, uv=brass),
            box((12.5, 14.25, 3.5), (13.5, 15.75, 5.5), P, uv=brass),
            # the shelf behind: a board with its dial, and three bottles before it
            box((7, 8, 14), (15, 14, 15), {"north": "synthesis_station_still", "all": "synthesis_station_still"}, uv=[0, 0, 16, 16], skip=("down",)),
            box((9, 10.5, 13.5), (12, 13.5, 14), {"north": P, "all": P}, uv={"north": dial, "all": brass}, skip=("south",)),
        ]
        for i, x in enumerate((7.5, 10, 12.5)):
            u = i * 4
            e.append(box((x, 8, 11), (x + 1.5, 10 + (i % 2) * .6, 12.5), P, uv=[u, 4, u + 4, 8], skip=("down",)))
        for i, x in enumerate((11, 6, 1)):  # as you stand at it: saline on the left, then compound, then Formula
            u = i * 5
            e.append(box((x + 1, 8, 3), (x + 3, 9, 6), P, uv=burner, skip=("down",)))
            if on:
                for z in (3.4, 5.6):
                    e.append(box((x + .5, 9, z), (x + 3.5, 10.6, z), {"north": "synthesis_station_flame", "south": "synthesis_station_flame"}, uv=[i * 5, 6, i * 5 + 5, 16], lit=True))
                e.append(box((x + 2, 9, 3), (x + 2, 10.6, 6), {"west": "synthesis_station_flame", "east": "synthesis_station_flame"}, uv=[i * 5, 6, i * 5 + 5, 16], lit=True))
            e.append(box((x + .25, 10.25, 2.75), (x + 3.75, 12, 6.25), b, uv={"all": [u, 0, u + 5, 8], "up": [u, 0, u + 5, 1], "down": [u, 12, u + 5, 16]}, lit=on))
            e.append(box((x, 10, 2.5), (x + 4, 13, 6.5), G, uv={"all": [0, 0, 8, 6], "up": [0, 0, 8, 8], "down": [0, 0, 8, 8]}))
            e.append(box((x + .75, 13, 3.25), (x + 3.25, 13.5, 5.75), G, uv=[1, 0, 6, 1], skip=("down",)))
            e.append(box((x + 1.25, 13.5, 3.75), (x + 2.75, 14.75, 5.25), G, uv=[0, 0, 4, 4], skip=("down", "up")))
        return e

    model("synthesis_station", {}, build(False), "synthesis_station_side")
    model("synthesis_station_on", {}, build(True), "synthesis_station_side")


# ---------------------------------------------------------------- the Suit Fabricator

def suit_fabricator():
    """A sewing bench for armour: two banks of drawers with a pedal between, a cutting mat with a coat half cut out on it, a
    bolt of hazard cloth at the back, and a press on a gantry over it all. Working, the press is down and its plate red hot."""
    side = Paper(31)
    side.panel((0, 8, 16, 15), STEEL, 1)
    side.fill((0, 15, 16, 16), SLATE[0])
    side.fill((0, 7, 16, 8), STEEL[3])
    side.panel((3, 0, 7, 7), SLATE, 3, 0)  # the gantry's post, where it stands seen from either side
    side.sunk((4, 10, 12, 13), SLATE[0], STEEL)
    for x in range(4, 12, 2):
        side.fill((x, 10, x + 1, 13), STEEL[1])
    side.save("suit_fabricator_side")

    front = Paper(32)
    front.fill((0, 7, 16, 8), STEEL[4])
    for l in (0, 10):
        for t in (8, 11):
            front.panel((l, t, l + 6, t + (3 if t == 8 else 4)), STEEL, 2, .1)
            front.fill((l + 2, t + 1, l + 4, t + 2), GOLD[3])
    front.fill((6, 8, 10, 15), SLATE[0])
    front.fill((0, 15, 16, 16), SLATE[0])
    for y in range(3):  # the gantry's beam, striped
        for x in range(16):
            front.put(x, y, (246, 196, 40) if (x + y) % 6 < 3 else SLATE[0])
    front.panel((1, 3, 3, 7), SLATE, 3, 0)
    front.panel((13, 3, 15, 7), SLATE, 3, 0)
    front.save("suit_fabricator_front")

    top = Paper(33)
    for y in range(16):
        for x in range(16):
            c = MAT[2] if (x % 4 and y % 4) else MAT[3]
            if min(x, y, 15 - x, 15 - y) == 0:
                c = STEEL[4] if x == 0 or y == 0 else STEEL[1]
            elif min(x, y, 15 - x, 15 - y) == 1:
                c = MAT[1]
            top.put(x, y, c)
    top.save("suit_fabricator_top")

    cloth = Paper(34)  # the coat's back, cut and chalked, 8 by 8; then the bolt it came off
    coat = ["##....##", "########", "########", "#.####.#", "..####..", "..####..", "..####..", "..####.."]
    for y, row in enumerate(coat):
        for x, k in enumerate(row):
            if k == "#":
                edge = x == 0 or y == 0 or row[x - 1] == "." or coat[y - 1][x] == "."
                cloth.put(x, y, CLOTH[4] if edge else CLOTH[3])
    for y in (1, 3, 5, 7):
        cloth.put(3, y, SLATE[1])  # its seam, tacked
        cloth.put(4, y, CLOTH[1])
    for y in range(8):
        for x in range(16):
            cloth.put(x, 8 + y, CLOTH[[4, 3, 3, 2, 3, 2, 1, 0][y]] if x % 5 else CLOTH[[3, 2, 2, 1, 2, 1, 0, 0][y]])
    for y in range(8):  # the bolt's end: cloth wound round a card tube
        for x in range(8):
            d = max(abs(x - 3.5), abs(y - 3.5))
            cloth.put(8 + x, y, CLOTH[4] if d > 3 else CLOTH[1] if d > 2 else CLOTH[3] if d > 1 else SLATE[0])
    cloth.save("suit_fabricator_cloth")

    parts = Paper(35)
    parts.panel((0, 0, 8, 4), STEEL, 3, 0)  # the press head
    parts.panel((8, 0, 12, 4), SLATE, 2, 0)
    parts.panel((12, 0, 16, 4), STEEL, 2, 0)
    parts.panel((0, 4, 8, 8), STEEL, 2, .4)  # a sheet of lead
    parts.fill((8, 4, 16, 6), RED[2])  # a pincushion, its pins
    parts.fill((8, 6, 16, 8), RED[1])
    for x in (9, 11, 14):
        parts.put(x, 4, STEEL[4])
    parts.save("suit_fabricator_parts")

    frames = []
    for step in range(6):
        p = Paper(36)
        for y in range(16):
            for x in range(16):
                k = .5 + .5 * math.sin(x * .7 + step * math.pi / 3)
                p.put(x, y, FIRE[3] if k > .82 else FIRE[2] if k > .4 else FIRE[1])
        frames.append(p)
    film("suit_fabricator_heat", frames, 3)

    P, C = "suit_fabricator_parts", "suit_fabricator_cloth"

    def build(on):
        s = {"north": "suit_fabricator_front", "all": "suit_fabricator_side", "up": "suit_fabricator_top"}
        inner = {**s, "east": "suit_fabricator_front", "west": "suit_fabricator_front"}
        e = [
            box((0, 1, 1), (6, 8, 15), {**s, "east": P, "south": "suit_fabricator_side"}, uv={"east": [12, 0, 16, 4]}, skip=("up",)),
            box((10, 1, 1), (16, 8, 15), {**s, "west": P, "south": "suit_fabricator_side"}, uv={"west": [12, 0, 16, 4]}, skip=("up",)),
            box((1, 0, 2), (15, 1, 14), "suit_fabricator_side", skip=("up",)),
            box((6, 1, 12), (10, 8, 14), {"north": P, "south": P}, uv=[8, 0, 12, 4]),
            box((6.5, 1, 3), (9.5, 1.75, 8), P, uv=[0, 0, 8, 4], skip=("down",)),  # the pedal
            box((0, 8, 0), (16, 9, 16), s, uv={"north": [0, 7, 16, 8], "south": [0, 7, 16, 8], "west": [0, 7, 16, 8], "east": [0, 7, 16, 8]}),
            # the gantry
            box((1, 9, 9), (3, 13, 13), s, skip=("down", "up")),
            box((13, 9, 9), (15, 13, 13), s, skip=("down", "up")),
            box((0, 13, 9), (16, 16, 13), {"north": "suit_fabricator_front", "south": "suit_fabricator_front", "all": P}, uv={"up": [0, 0, 8, 4], "down": [8, 0, 12, 4], "west": [8, 0, 12, 4], "east": [8, 0, 12, 4]}),
            # what lies on the mat: the coat, a sheet of lead, the pins, the bolt
            box((5, 9, 1), (13, 9.35, 9), {"up": C}, uv=[8, 8, 0, 0]),
            box((1, 9, 2), (4, 9.6, 7), P, uv={"all": [0, 4, 8, 5], "up": [0, 4, 8, 8]}, skip=("down",)),
            box((13.5, 9, 2), (15, 10, 3.5), P, uv=[8, 4, 16, 8], skip=("down",)),
            box((2, 9, 13), (14, 12, 16), C, uv={"all": [0, 8, 16, 16], "west": [8, 0, 16, 8], "east": [8, 0, 16, 8]}, skip=("down",)),
        ]
        y = 9.6 if on else 11
        e.append(box((5, y + .4 if on else y, 9.25), (11, y + 1.6, 12.75), P, uv={"all": [0, 0, 8, 4], "up": [0, 0, 8, 4]}))
        e.append(box((7, y + 1.6, 10), (9, 13, 12), P, uv=[12, 0, 16, 4], skip=("down", "up")))
        if on:
            e.append(box((5, y, 9.25), (11, y + .4, 12.75), "suit_fabricator_heat", uv={"all": [0, 0, 16, 2], "up": [0, 0, 16, 10], "down": [0, 0, 16, 10]}, lit=True))
        return e

    model("suit_fabricator", {}, build(False), "suit_fabricator_side")
    model("suit_fabricator_on", {}, build(True), "suit_fabricator_side")


# ---------------------------------------------------------------- the Ability Dampener

def ability_dampener():
    """The Company's pylon: a slate cage round a pillar of dull glass, three collars drawn in round it and a dish on top.
    Working, the pillar hums and pale rings close in on it, as they do in its field (DampenerArt): in, and out."""
    side = Paper(41)
    side.panel((0, 14, 16, 16), SLATE, 2)
    side.panel((1, 13, 15, 14), SLATE, 3, 0)
    for l in (1, 12):  # the posts, louvred
        side.panel((l, 3, l + 3, 13), SLATE, 3, 0)
        for y in range(5, 12, 2):
            side.put(l + 1, y, SLATE[0])
    side.panel((0, 1, 16, 3), SLATE, 3, .1)
    side.fill((0, 1, 16, 2), SLATE[4])
    side.fill((6, 2, 10, 3), HUM[2])  # its one mark
    side.fill((0, 0, 16, 1), SLATE[1])
    side.save("ability_dampener_side")

    bottom = Paper(42)
    bottom.panel((0, 0, 16, 16), SLATE, 1)
    bottom.rivets(((2, 2), (13, 2), (2, 12), (13, 12)), SLATE)
    bottom.save("ability_dampener_bottom")

    def top(step=None, frames=8):
        p = Paper(43)
        p.panel((0, 0, 16, 16), SLATE, 2, .2)
        p.rivets(((1, 1), (14, 1), (1, 13), (14, 13)), SLATE)
        for y in range(16):
            for x in range(16):
                d = math.hypot(x - 7.5, y - 7.5)
                if d < 6.4:
                    c = SLATE[0] if d > 5.6 else SLATE[1]
                    if step is None:
                        c = SLATE[3] if 3.5 < d < 4.5 else SLATE[2] if d < 1.8 else c
                    else:  # rings that shrink
                        at = 6 - (step / frames * 3 + 0) % 3
                        near = min(abs(d - at), abs(d - at + 3), abs(d - at - 3))
                        c = HUM[4] if d < 1.2 else HUM[3] if near < .5 else HUM[1] if near < 1.1 else c
                    p.put(x, y, c)
        return p

    top().save("ability_dampener_top")
    film("ability_dampener_top_on", [top(i) for i in range(8)], 3)

    def pillar(step=None, frames=8):
        p = Paper(44)
        for y in range(16):
            for x in range(16):
                shade = 3 if x in (2, 3) else 1 if x > 12 else 2
                if step is None:
                    p.put(x, y, SLATE[shade - 1] if y % 4 else SLATE[0])
                else:  # light drawn from both ends to the middle, where it goes out
                    run = (abs(y - 7.5) + step) % 8
                    p.put(x, y, HUM[4] if run < 2 else HUM[3] if run < 5 else HUM[2])
        return p

    pillar().save("ability_dampener_core")
    film("ability_dampener_core_on", [pillar(i) for i in range(8)], 2)

    collar = Paper(45)
    collar.panel((0, 0, 16, 4), STEEL, 2, .1)
    collar.panel((0, 4, 16, 8), SLATE, 2, .1)
    collar.save("ability_dampener_collar")

    S, C = "ability_dampener_side", "ability_dampener_collar"

    def build(on):
        t = "ability_dampener_top_on" if on else "ability_dampener_top"
        core = "ability_dampener_core_on" if on else "ability_dampener_core"
        e = [
            box((0, 0, 0), (16, 2, 16), {"all": S, "up": "ability_dampener_bottom", "down": "ability_dampener_bottom"}),
            box((1, 2, 1), (15, 3, 15), {"all": S, "up": "ability_dampener_bottom"}, skip=("down",)),
            box((5, 3, 5), (11, 13, 11), core, uv=[0, 0, 16, 16], lit=on, skip=("up", "down")),
            box((0, 13, 0), (16, 15, 16), {"all": S, "up": "ability_dampener_bottom", "down": "ability_dampener_bottom"}),
            box((2, 15, 2), (14, 16, 14), {"all": S, "up": t}, uv={"north": [2, 1, 14, 2], "south": [2, 1, 14, 2], "west": [2, 1, 14, 2], "east": [2, 1, 14, 2]}, skip=("down",), lit=False),
        ]
        for x in (1, 12):
            for z in (1, 12):
                e.append(box((x, 3, z), (x + 3, 13, z + 3), S, skip=("up", "down")))
        for y, near in ((4, 3), (7.5, 4), (11, 3)):  # the collars: the middle one drawn in closest
            lo, hi = near, 16 - near
            strip = {"all": [0, 0, 16, 4], "up": [0, 0, 16, 4], "down": [0, 4, 16, 8]}
            e.append(box((lo, y, lo), (hi, y + 1, lo + 1), C, uv=strip))
            e.append(box((lo, y, hi - 1), (hi, y + 1, hi), C, uv=strip))
            e.append(box((lo, y, lo + 1), (lo + 1, y + 1, hi - 1), C, uv=strip, skip=("north", "south")))
            e.append(box((hi - 1, y, lo + 1), (hi, y + 1, hi - 1), C, uv=strip, skip=("north", "south")))
        return e

    model("ability_dampener", {}, build(False), "ability_dampener_side")
    model("ability_dampener_on", {}, build(True), "ability_dampener_side")


# ---------------------------------------------------------------- the Fallfinder

def fallfinder():
    """A tracking dish on a console: it leans back at the sky, and every side of the console has its scope, since the block
    faces no way in particular. Working, the scopes sweep and the horn at the dish's middle burns."""
    def side(step=None, frames=16):
        p = Paper(51)
        p.panel((0, 9, 16, 15), STEEL, 1)
        p.fill((0, 15, 16, 16), SLATE[0])
        p.panel((0, 8, 16, 9), STEEL, 3, 0)
        p.fill((0, 8, 16, 9), STEEL[4])
        p.rivets(((1, 10), (14, 10)), STEEL)
        for y in range(8, 16):  # the scope, let into the panel
            for x in range(4, 12):
                dx, dy = x - 7.5, y - 11.5
                d = math.hypot(dx, dy)
                if d > 3.6:
                    continue
                c = GOLD[3 if dx + dy < 0 else 1] if d > 2.9 else TEAL[0] if d > 1 else TEAL[1]
                if step is not None and d <= 2.9:
                    behind = (step / frames - math.atan2(dy, dx) / (2 * math.pi)) % 1
                    c = TEAL[4] if behind < .08 else TEAL[3] if behind < .2 else TEAL[2] if behind < .4 else c
                    if (x, y) == (9, 10) and .1 < behind < .7:
                        c = FIRE[3]
                p.put(x, y, c)
        for x in (13, 14):
            p.put(x, 13, RED[1] if step is None else TEAL[3])
        p.put(1, 13, GOLD[3])
        p.put(2, 13, GOLD[1])
        return p

    side().save("meteor_radar_side")
    film("meteor_radar_side_on", [side(i) for i in range(16)], 2)

    top = Paper(52)
    top.panel((0, 0, 16, 16), STEEL, 2)
    for r, c in ((5, SLATE[1]), (4, SLATE[0]), (3, STEEL[2])):  # the ring the mast turns in
        for y in range(16):
            for x in range(16):
                if math.hypot(x - 7.5, y - 7.5) < r:
                    top.put(x, y, c)
    top.rivets(((2, 2), (13, 2), (2, 12), (13, 12)), STEEL)
    top.save("meteor_radar_bottom")

    dish = Paper(53)  # white enamel in square steps down to the middle, four ribs across them
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            d = max(abs(dx), abs(dy))
            near = dy > 0 if abs(dy) >= abs(dx) else dx > 0  # each step's far wall catches the light
            c = STEEL[4] if d > 4 else (STEEL[4] if near else STEEL[3]) if d > 3 else (STEEL[3] if near else STEEL[2]) if d > 2 else TEAL[2 if near else 1]
            if abs(abs(dx) - abs(dy)) < .5 and d > 2:
                c = STEEL[2]
            dish.put(x, y, c)
    dish.save("meteor_radar_top")

    parts = Paper(54)
    parts.panel((0, 0, 8, 4), STEEL, 3, 0)  # the dish's lip
    parts.panel((8, 0, 12, 4), SLATE, 2, 0)  # the mast
    parts.panel((12, 0, 16, 4), GOLD, 2, 0)
    parts.panel((0, 4, 4, 8), TEAL, 1, 0)  # the horn, cold and then burning
    parts.fill((4, 4, 8, 8), FIRE[3])
    parts.fill((5, 5, 7, 7), (255, 255, 255))
    parts.save("meteor_radar_parts")

    lip, mast, gold, cold, hot = [0, 0, 8, 4], [8, 0, 12, 4], [12, 0, 16, 4], [0, 4, 4, 8], [4, 4, 8, 8]
    P, lean = "meteor_radar_parts", ("x", -22.5, (8, 11, 8))

    def build(on):
        s = {"all": "meteor_radar_side_on" if on else "meteor_radar_side", "up": "meteor_radar_bottom", "down": "meteor_radar_bottom"}
        plain = {"all": [0, 8, 3, 9]}
        e = [
            box((1, 0, 1), (15, 1, 15), "meteor_radar_side", skip=("up",)),
            box((0, 1, 0), (16, 7, 16), s, uv=None),
            box((1, 7, 1), (15, 8, 15), {"all": "meteor_radar_side", "up": "meteor_radar_bottom"}, uv={**plain, "up": [1, 1, 15, 15]}, skip=("down",)),
            box((6, 8, 6), (10, 9.5, 10), P, uv=mast, skip=("down",)),
            box((7, 9.5, 7), (9, 11, 9), P, uv=mast, skip=("down",)),
            box((5, 9.5, 7), (6, 11.5, 9), P, uv=gold),  # the yoke
            box((10, 9.5, 7), (11, 11.5, 9), P, uv=gold),
            # the dish, leaning
            box((4, 10.5, 4), (12, 11.25, 12), P, uv=lip, tilt=lean),
            box((2, 11.25, 2), (14, 12, 14), {"up": "meteor_radar_top", "all": P}, uv={"up": [2, 2, 14, 14], "all": lip}, tilt=lean),
            box((2, 12, 2), (14, 13, 3), P, uv=lip, skip=("down",), tilt=lean),
            box((2, 12, 13), (14, 13, 14), P, uv=lip, skip=("down",), tilt=lean),
            box((2, 12, 3), (3, 13, 13), P, uv=lip, skip=("down", "north", "south"), tilt=lean),
            box((13, 12, 3), (14, 13, 13), P, uv=lip, skip=("down", "north", "south"), tilt=lean),
            box((7.5, 12, 7.5), (8.5, 14, 8.5), P, uv=mast, skip=("down",), tilt=lean),
            box((7, 14, 7), (9, 15.5, 9), P, uv=hot if on else cold, lit=on, tilt=lean),
        ]
        return e

    model("meteor_radar", {}, build(False), "meteor_radar_bottom")
    model("meteor_radar_on", {}, build(True), "meteor_radar_bottom")


# ---------------------------------------------------------------- the Sky Shield

def sky_shield():
    """An emitter that looks up: an Overcharged Coil standing open between four posts, a domed Helixite lens over it in a gold
    collar, and four prongs that lean in to hold it. Working, light climbs the coil and the lens breathes white-gold."""
    side = Paper(61)
    side.panel((0, 13, 16, 16), SLATE, 2)
    side.fill((0, 13, 16, 14), SLATE[4])
    side.fill((5, 14, 11, 15), GOLD[2])
    side.fill((5, 14, 10, 15), GOLD[3])
    for l in (0, 12):
        side.panel((l, 8, l + 4, 13), STEEL, 2, 0)
        side.fill((l + 1, 9, l + 3, 12), COPPER[2])  # each post carries a copper rail
        side.fill((l + 1, 9, l + 2, 12), COPPER[4])
    side.panel((0, 6, 16, 8), GOLD, 2, 0)
    side.fill((0, 6, 16, 7), GOLD[4])
    side.save("meteor_deflector_side")

    base = Paper(62)
    base.panel((0, 0, 16, 16), SLATE, 2, .25)
    base.rivets(((2, 2), (13, 2), (2, 12), (13, 12)), SLATE)
    base.save("meteor_deflector_bottom")

    collar = Paper(63)
    for y in range(16):
        for x in range(16):
            e = min(x, y, 15 - x, 15 - y)
            c = GOLD[4 if x == e or y == e else 1] if e in (0, 2) else GOLD[3 if x + y < 16 else 2]
            collar.put(x, y, SLATE[0] if e > 2 else c)
    collar.save("meteor_deflector_collar")

    def coil(step=None, frames=10):
        p = Paper(64)
        for y in range(16):
            for x in range(16):
                t = x / 15
                i = (4 if .1 < t < .3 else 3 if t < .55 else 2 if t < .85 else 1) if y % 3 else 0
                c = GOLD[i]
                if step is not None:
                    near = abs(y - (17 - step / frames * 20))
                    if near < 3:
                        c = FIRE[3] if near < 1.6 else GOLD[4]
                    elif i == 0:
                        c = FIRE[1]
                p.put(x, y, c)
        return p

    coil().save("meteor_deflector_coil")
    film("meteor_deflector_coil_on", [coil(i) for i in range(10)], 2)

    def lens(step=None, frames=12):
        """Cut like the shard: a bright ridge from the lit corner, light to one side of it and deep to the other."""
        p = Paper(65)
        breath = 0 if step is None else .5 + .5 * math.sin(step / frames * 2 * math.pi)
        for y in range(16):
            for x in range(16):
                e = min(x, y, 15 - x, 15 - y)
                i = 4 if e == 0 and (x == 0 or y == 0) else 1 if e == 0 else 4 if x == y and x < 9 else 3 if x + y < 15 else 2
                c = TEAL[i]
                if step is not None:
                    warm = [FIRE[2], FIRE[2], (255, 224, 140), FIRE[3], (255, 255, 246)][i]
                    c = tuple(round(a + (b - a) * (.35 + .65 * breath)) for a, b in zip([FIRE[2], TEAL[3], (238, 236, 190), (255, 238, 184), (255, 255, 246)][i], warm))
                p.put(x, y, c)
        return p

    lens().save("meteor_deflector_top")
    film("meteor_deflector_top_on", [lens(i) for i in range(12)], 3, True)

    S = "meteor_deflector_side"

    def build(on):
        c, g = ("meteor_deflector_coil_on", "meteor_deflector_top_on") if on else ("meteor_deflector_coil", "meteor_deflector_top")
        e = [
            box((0, 0, 0), (16, 3, 16), {"all": S, "up": "meteor_deflector_bottom", "down": "meteor_deflector_bottom"}),
            box((4.5, 3, 4.5), (11.5, 8, 11.5), c, uv=[0, 0, 16, 12], lit=on, skip=("up", "down")),
            box((0, 8, 0), (16, 10, 16), {"all": S, "up": "meteor_deflector_collar", "down": "meteor_deflector_bottom"}),
            # the lens, in three steps
            box((3, 10, 3), (13, 12, 13), g, uv={"all": [0, 0, 16, 4], "up": [0, 0, 16, 16]}, lit=on, skip=("down",)),
            box((4.5, 12, 4.5), (11.5, 13.5, 11.5), g, uv={"all": [0, 0, 16, 4], "up": [0, 0, 16, 16]}, lit=on, skip=("down",)),
            box((6, 13.5, 6), (10, 14.5, 10), g, uv={"all": [0, 0, 16, 4], "up": [0, 0, 16, 16]}, lit=on, skip=("down",)),
        ]
        for x in (0, 12):
            for z in (0, 12):
                e.append(box((x, 3, z), (x + 4, 8, z + 4), S, skip=("up", "down")))
        for x in (0.5, 13.5):  # the prongs: up, then in
            for z in (0.5, 13.5):
                inx, inz = (1 if x < 8 else -1), (1 if z < 8 else -1)
                e.append(box((x, 10, z), (x + 2, 14, z + 2), S, uv=[0, 13, 4, 16], skip=("down",)))
                lo = (x + (0 if inx > 0 else -1.5), 14, z + (0 if inz > 0 else -1.5))
                e.append(box(lo, (lo[0] + 3.5, 15, lo[2] + 3.5), S, uv={"all": [0, 13, 4, 14], "up": [1, 13, 5, 14]}))
                tip = (x + (2 if inx > 0 else -1), 15, z + (2 if inz > 0 else -1))
                e.append(box(tip, (tip[0] + 1, 16, tip[2] + 1), S, uv=[6, 6, 8, 8], skip=("down",)))
        return e

    model("meteor_deflector", {}, build(False), "meteor_deflector_side")
    model("meteor_deflector_on", {}, build(True), "meteor_deflector_side")


# ---------------------------------------------------------------- the cryochamber in the hand

def cryochamber_item():
    """The pod itself, both halves, small enough for a slot. Its block models are tools/GenerateCryoPodAssets.java's and are
    only read here, so run this after that."""
    lower, upper = (json.loads((MODELS / f"cryochamber_{half}_closed.json").read_text(encoding="utf-8")) for half in ("lower", "upper"))
    raised = []
    for e in upper["elements"]:
        e = {**e, "from": [e["from"][0], e["from"][1] + 16, e["from"][2]], "to": [e["to"][0], e["to"][1] + 16, e["to"][2]]}
        raised.append(e)
    assert lower["textures"] == upper["textures"], "the two halves should share their textures"
    look = {"gui": ([30, 225, 0], [0, -2.6, 0], .41), "ground": ([0, 0, 0], [0, 2, 0], .22), "fixed": ([0, 180, 0], [0, -4, 0], .5),
            "thirdperson_righthand": ([75, 45, 0], [0, 1, 1], .28), "firstperson_righthand": ([0, 45, 0], [0, -1, 0], .3), "firstperson_lefthand": ([0, 225, 0], [0, -1, 0], .3)}
    data = {"parent": "minecraft:block/block", "render_type": lower["render_type"], "textures": lower["textures"], "elements": lower["elements"] + raised,
            "display": {k: {"rotation": r, "translation": t, "scale": [s, s, s]} for k, (r, t, s) in look.items()}}
    (ASSETS / "models/item/cryochamber.json").write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8", newline="\n")
    (ASSETS / "textures/item/cryochamber.png").unlink(missing_ok=True)


if __name__ == "__main__":
    # The painted cubes' own files, which nothing uses any more.
    for old in ("suit_fabricator_bottom.png", "suit_fabricator_front_on.png", "suit_fabricator_front_on.png.mcmeta", "synthesis_station_front_on.png",
                "synthesis_station_front_on.png.mcmeta", "ability_dampener_side_on.png", "ability_dampener_side_on.png.mcmeta",
                "meteor_radar_top_on.png", "meteor_radar_top_on.png.mcmeta", "meteor_deflector_side_on.png", "meteor_deflector_side_on.png.mcmeta"):
        (BLOCK / old).unlink(missing_ok=True)
    centrifuge()
    synthesis_station()
    suit_fabricator()
    ability_dampener()
    fallfinder()
    sky_shield()
    cryochamber_item()
    print("wrote six machines and the cryochamber's item")
