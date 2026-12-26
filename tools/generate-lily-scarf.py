"""Draws Lily's scarf as an item (reborn/LilyScarfItem), and its model.

    py -3 tools/generate-lily-scarf.py

Writes textures/item/lily_scarf.png, textures/item/lily_scarf_cloth.png and models/item/lily_scarf.json. The scarf she wears (tools/generate-companion-skins.py,
the same yellows), as it came off over her head: the loop of it still twice round, and both long ends with
their fringes, singed at the tips. In somebody's hand it is cloth: wound once round the hand, and both ends hanging off it.
"""
import json
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/heroesevolved"
# The skin's own ramp, dark to light.
WOOL = [tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) + (255,) for c in ("8a5a12", "b57d1a", "d99f26", "f0bd3a", "fad25a", "ffe891")]
SINGED = (92, 58, 30, 255)
# '.' nothing, 0 to 5 the ramp, 's' singed.
ROWS = [
    "................",
    "....23443210....",
    "..1345555443210.",
    ".13543211123431.",
    ".2442......1342.",
    ".23431100113431.",
    "..1344433444320.",
    "...01345543210..",
    "....135443321...",
    "....2453.13431..",
    "...13442..2443..",
    "...2453...13431.",
    "...2443....2442.",
    "..13431....1343.",
    "..2442.....0s2s.",
    "..s1s0..........",
]
img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
for y, row in enumerate(ROWS):
    for x, c in enumerate(row):
        if c != ".":
            k = SINGED if c == "s" else WOOL[int(c)]
            # Ribs: every other thread a little darker.
            if c != "s" and (x + y) % 3 == 0:
                k = tuple(int(v * .93) for v in k[:3]) + (255,)
            img.putpixel((x, y), k)
img.save(ASSETS / "textures/item/lily_scarf.png")

# The cloth it is made of in a hand: ribs across it, and the last rows its fringe, singed.
cloth = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
for y in range(16):
    for x in range(16):
        if y < 13:
            k = WOOL[(4, 3, 3, 2)[y % 4] if x not in (0, 7, 8, 15) else (3, 2, 2, 1)[y % 4]]
        elif x % 2 == 0:
            k = WOOL[1] if y == 13 else SINGED
        else:
            continue
        cloth.putpixel((x, y), k)
cloth.save(ASSETS / "textures/item/lily_scarf_cloth.png")


def box(a, b, turned=None, strip=(0, 16)):
    """A box of cloth. strip: which columns of the cloth it is cut from, its length running down them from the hand out."""
    long = min(16, abs(b[2] - a[2]))
    out = {"from": a, "to": b, "faces": {}}
    if turned:
        out["rotation"] = {"origin": [8, 8, 8], "axis": "x", "angle": turned}
    thin = [strip[0], 0, strip[0] + 1, long]
    for side in ("up", "down"):
        # (The far end of it is the fringe's end of the cloth.)
        out["faces"][side] = {"texture": "#cloth", "uv": [strip[0], 16, strip[1], 16 - long] if side == "down" else [strip[0], 16 - long, strip[1], 16], "rotation": 0 if side == "down" else 180}
    for side in ("east", "west"):
        out["faces"][side] = {"texture": "#cloth", "uv": thin, "rotation": 90}
    for side in ("north", "south"):
        out["faces"][side] = {"texture": "#cloth", "uv": [strip[0], 0, strip[1], 1]}
    return out


def wound(a, b):
    """The turn of it round the hand."""
    return {"from": a, "to": b, "faces": {side: {"texture": "#cloth", "uv": [0, 0, 12, 7]} for side in ("up", "down", "north", "south", "east", "west")}}


# In a hand, z runs back up the arm and y is the way the back of the hand looks. The ends hang half way between the two that
# are down for an arm at somebody's side and for one held out.
flat = {"parent": "minecraft:item/generated", "textures": {"layer0": "heroesevolved:item/lily_scarf"}}
held = {
    "render_type": "minecraft:cutout",
    "textures": {"cloth": "heroesevolved:item/lily_scarf_cloth", "particle": "heroesevolved:item/lily_scarf_cloth"},
    "elements": [
        wound([5.3, 3.4, 8.2], [10.7, 8.7, 11.6]),
        box([5.5, 7.4, -4.5], [8.0, 8.3, 9], -45, (0, 7)),
        box([8.3, 6.6, -1.5], [10.6, 7.5, 9], -45, (8, 15)),
    ],
}
model = {"loader": "neoforge:separate_transforms", "base": flat, "perspectives": {"thirdperson_righthand": held, "thirdperson_lefthand": held}}
(ASSETS / "models/item/lily_scarf.json").write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8", newline="\n")
