"""Draws Lily's scarf as an item (reborn/LilyScarfItem), and its model.

    py -3 tools/generate-lily-scarf.py

Writes textures/item/lily_scarf.png and models/item/lily_scarf.json. The scarf she wears (tools/generate-companion-skins.py,
the same yellows), as it came off over her head: the loop of it still twice round, and both long ends with
their fringes, singed at the tips.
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
(ASSETS / "models/item/lily_scarf.json").write_text(json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": "heroesevolved:item/lily_scarf"}}, indent=2) + "\n", encoding="utf-8", newline="\n")
