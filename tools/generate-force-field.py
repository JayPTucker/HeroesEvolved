"""Draws the Force Field Generator (forcefield/ForceFieldGeneratorBlock) and its Field Coil.

    python3 tools/generate-force-field.py

Writes its textures (textures/block/force_field_*.png), the parts of its model (models/block/force_field/*.json), the
blockstate that puts them together, its item's model and the Field Coil's icon. Our own design: a square slate foot, a neck
wound with one copper coil for each level, and a tuning fork of pale aerolite standing in it with a glass bead held between
its prongs. The bead and the seams of the foot are lit while its wall stands.
"""
import json
import random
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/heroesevolved"
BLOCK, MODELS = ASSETS / "textures/block", ASSETS / "models/block/force_field"
SLATE = [(24, 28, 36), (34, 40, 50), (46, 54, 66), (62, 72, 86), (86, 98, 112)]
COPPER = [(92, 44, 30), (142, 70, 44), (190, 100, 62), (226, 138, 92), (246, 184, 140)]
PALE = [(84, 76, 140), (128, 122, 178), (172, 170, 214), (210, 210, 238), (240, 242, 252)]
TEAL = [(16, 62, 62), (34, 118, 112), (78, 196, 180), (150, 240, 222), (232, 255, 248)]
random.seed(7)


def image(size=16):
    return Image.new("RGBA", (size, size), (0, 0, 0, 0))


def put(img, x, y, c):
    img.putpixel((x, y), (*c, 255))


def casing(top):
    """A slate panel: lit upper edge, dark lower one, a rivet in each corner."""
    img = image()
    for y in range(16):
        for x in range(16):
            c = SLATE[2] if random.random() > .18 else SLATE[1]
            if x == 0 or y == 0:
                c = SLATE[4]
            if x == 15 or y == 15:
                c = SLATE[0]
            if (x in (1, 14) and 0 < y < 15) or (y in (1, 14) and 0 < x < 15):
                c = SLATE[3] if y == 1 or x == 1 else SLATE[1]
            put(img, x, y, c)
    for x in (2, 13):
        for y in (2, 13):
            put(img, x, y, SLATE[4])
    if top:
        # The well the neck stands in.
        for y in range(3, 13):
            for x in range(3, 13):
                put(img, x, y, SLATE[0] if x in (3, 12) or y in (3, 12) else SLATE[1])
    return img


def foot():
    """The foot's sides: five rows of slate, wide at the bottom, a louvre in the middle."""
    img = casing(False)
    for y in range(11, 16):
        for x in range(16):
            row = y - 11
            c = [SLATE[4], SLATE[2], SLATE[2], SLATE[1], SLATE[0]][row]
            if x in (0, 15):
                c = SLATE[1] if row else SLATE[3]
            if row in (1, 2) and 3 <= x <= 12:
                c = SLATE[0] if x % 2 else SLATE[1]
            put(img, x, y, c)
    return img


def seam(lit):
    """The thin line of light let into the foot."""
    img = image()
    for y in range(16):
        for x in range(16):
            put(img, x, y, TEAL[3 if (x + y) % 5 else 4] if lit else TEAL[0 if (x + y) % 5 else 1])
    return img


def coil(lit):
    """Wound copper: two strands to a coil, their upper sides catching the light."""
    img = image()
    for y in range(16):
        for x in range(16):
            shade = 3 if y % 2 == 0 else 1
            if x < 2 or x > 13:
                shade -= 1
            elif 6 <= x <= 8 and y % 2 == 0:
                shade += 1
            c = COPPER[max(0, min(4, shade))]
            if lit and y % 2 == 1:
                c = tuple((a + b) // 2 for a, b in zip(c, TEAL[1]))
            put(img, x, y, c)
    return img


def prong():
    img = image()
    for y in range(16):
        for x in range(16):
            c = PALE[2]
            if x % 4 == 0:
                c = PALE[4]
            elif x % 4 == 3:
                c = PALE[1]
            elif (x * 7 + y * 3) % 11 == 0:
                c = PALE[3]
            if y % 16 == 15:
                c = PALE[0]
            put(img, x, y, c)
    return img


def bead(lit):
    img = image()
    for y in range(16):
        for x in range(16):
            u, v = x % 4, y % 4
            i = 4 if (u, v) == (1, 1) else 3 if u + v < 4 else 2
            put(img, x, y, TEAL[i] if lit else TEAL[max(0, i - 2)])
    return img


def icon():
    """The Field Coil: a short bobbin of copper with a bead of helixite glass in its bore."""
    rows = [
        "................",
        "....dddddd......",
        "...dSSSSSSd.....",
        "..dSsttttsSd....",
        "..dStTWTtsSd....",
        "..dSsttttsSd....",
        "...dSSSSSSdd....",
        "...oCchccoo.....",
        "...ohCccocO.....",
        "...oCchccoo.....",
        "...ohCccocO.....",
        "...oCchccoo.....",
        "..dssssssssd....",
        "..dSssssssSd....",
        "...dddddddd.....",
        "................",
    ]
    key = {"d": SLATE[0], "S": SLATE[4], "s": SLATE[2], "t": TEAL[2], "T": TEAL[3], "W": TEAL[4], "C": COPPER[3], "c": COPPER[2], "h": COPPER[4], "o": COPPER[1], "O": COPPER[0]}
    img = image()
    for y, row in enumerate(rows):
        for x, k in enumerate(row):
            if k in key:
                put(img, x + 1, y, key[k])
    return img


def box(lo, hi, tex, uv=None, lit=False, skip=()):
    """One box of the model. `uv` gives a face its own piece of the texture; else it is taken from where the face is."""
    faces = {}
    x0, y0, z0 = lo
    x1, y1, z1 = hi
    own = {"north": [16 - x1, 16 - y1, 16 - x0, 16 - y0], "south": [x0, 16 - y1, x1, 16 - y0], "west": [z0, 16 - y1, z1, 16 - y0], "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0],
           "up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0]}
    for face, at in own.items():
        if face in skip:
            continue
        name = tex.get(face, tex.get("all")) if isinstance(tex, dict) else tex
        faces[face] = {"uv": uv or at, "texture": "#" + name}
        if face == "down" and y0 == 0:
            faces[face]["cullface"] = "down"
    out = {"from": list(lo), "to": list(hi), "faces": faces}
    if lit:
        out["neoforge_data"] = {"block_light": 15, "sky_light": 15, "ambient_occlusion": False}
        out["shade"] = False
    return out


def model(elements, on=False):
    t = "heroesevolved:block/force_field_"
    glow = "_on" if on else ""
    return {"parent": "minecraft:block/block", "render_type": "minecraft:solid", "textures": {
        "particle": t + "casing", "casing": t + "casing", "top": t + "top", "foot": t + "foot", "coil": t + "coil" + glow, "prong": t + "prong", "bead": t + "bead" + glow, "seam": t + "seam" + glow},
        "elements": elements}


def body(on):
    """Foot, neck, fork and bead."""
    return [
        box((0, 0, 0), (16, 3, 16), {"up": "top", "all": "foot", "down": "casing"}),
        box((1, 3, 1), (15, 4, 15), {"all": "seam"}, lit=on, skip=("down", "up")),
        box((1, 4, 1), (15, 5, 15), {"up": "top", "all": "casing"}, skip=("down",)),
        box((6, 5, 6), (10, 11, 10), {"all": "casing"}, skip=("down",)),
        # The fork: a yoke, then two prongs.
        box((3.5, 10.5, 6.5), (12.5, 12, 9.5), {"all": "prong"}),
        box((3.5, 12, 6.5), (5.5, 16, 9.5), {"all": "prong"}, skip=("down",)),
        box((10.5, 12, 6.5), (12.5, 16, 9.5), {"all": "prong"}, skip=("down",)),
        box((6.75, 12.75, 6.75), (9.25, 15.25, 9.25), {"all": "bead"}, uv=[0, 0, 4, 4], lit=on),
    ]


def ring(n):
    """Coil `n` (1 to 5) round the neck."""
    y = 5 + (n - 1) * 1.1
    return [box((4, y, 4), (12, y + .8, 12), {"all": "coil"}, uv=[1, 2, 15, 4])]


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8", newline="\n")


for name, img in {"casing": casing(False), "top": casing(True), "foot": foot(), "seam": seam(False), "seam_on": seam(True), "coil": coil(False), "coil_on": coil(True), "prong": prong(), "bead": bead(False), "bead_on": bead(True)}.items():
    img.save(BLOCK / f"force_field_{name}.png")
icon().save(ASSETS / "textures/item/field_coil.png")

parts = []
for on in (False, True):
    glow = "_on" if on else ""
    write(MODELS / f"body{glow}.json", model(body(on), on))
    parts.append({"when": {"active": str(on).lower()}, "apply": {"model": f"heroesevolved:block/force_field/body{glow}"}})
    for n in range(1, 6):
        write(MODELS / f"coil_{n}{glow}.json", model(ring(n), on))
        levels = "|".join(str(i) for i in range(n, 6))
        parts.append({"when": {"active": str(on).lower(), "level": levels}, "apply": {"model": f"heroesevolved:block/force_field/coil_{n}{glow}"}})
write(ASSETS / "blockstates/force_field_generator.json", {"multipart": parts})

# In the hand it wears as many coils as it has levels (client/DampenerTooltips gives the item its "level").
for n in range(1, 6):
    elements = body(False)
    for i in range(1, n + 1):
        elements += ring(i)
    write(MODELS / f"item_{n}.json", model(elements))
write(ASSETS / "models/item/force_field_generator.json", {"parent": "heroesevolved:block/force_field/item_1", "overrides": [
    {"predicate": {"heroesevolved:field_level": n / 10}, "model": f"heroesevolved:block/force_field/item_{n}"} for n in range(2, 6)]})
write(ASSETS / "models/item/field_coil.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "heroesevolved:item/field_coil"}})
