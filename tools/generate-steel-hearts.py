"""Draws the two hearts Hiro's blade took (December 22, 2026: "Make it to where the space-time user permanently has shards
of the sword in their health bar on the 10 hearts. They'd spawn with 8, 2 lost."): worldwalking/SteelHearts takes them,
client/SteelHeartsHud lays these over the bar's last two containers.

Two 9 by 9 sprites (steel_heart_0 and _1), drawn over the game's own empty heart so its outline (and its white flash when they are hurt) shows round
them: a dead, dark heart with a broken length of the blade standing in it. They are two pieces of one sword and lean the same
way: a length from its middle, snapped off above, and the point, with a splinter beside it. Steel is the katana's own (generate-hiro-sword.py): a dark flat, a pale edge. The same two pieces with nothing
round them (steel_shard_0 and _1) are for a bar that has living hearts there all the same (Colorful Hearts, past ten). Now and
then a glint runs up the steel, first one, then the other, so the bar isn't a row of still pictures.

Run: py -3 tools/generate-steel-hearts.py
Writes textures/gui/sprites/hud/steel_heart_*.png and steel_shard_*.png, with their .mcmeta. Deterministic.
"""
import json
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/heroesevolved/textures/gui/sprites/hud"

# The inside of the game's heart container, 9 by 9 ('#'): what is dead round the steel.
HEART = [
    ".........",
    "..##.##..",
    ".#######.",
    ".#######.",
    ".#######.",
    "..#####..",
    "...###...",
    "....#....",
    ".........",
]
# d the flat's dark steel, s its middle, e the pale edge, w the point, r fresh blood where it went in, b dried.
PIECES = [
    [
        "......e..",
        ".....dse.",
        ".....dse.",
        "....dse..",
        "....dse..",
        "...rdsr..",
        "...brr...",
        "....b....",
        ".........",
    ],
    [
        ".......w.",
        "......se.",
        "..s..dse.",
        "..se.de..",
        "..rsdse..",
        "...rder..",
        "....rb...",
        "....r....",
        ".........",
    ],
]
COLOURS = {
    "d": (74, 80, 92), "s": (142, 150, 164), "e": (222, 228, 236), "w": (244, 247, 251),
    "r": (150, 18, 22), "b": (92, 10, 16),
}
DEAD, DEEP = (52, 14, 20), (34, 9, 14)
GLINT = 5            # frames the light takes up the steel
REST = 130           # ticks between one glint and the next
LAG = 9              # the second heart's glint follows the first's


def frame(piece, light, dead):
    """One picture; {light}: the row the glint is on, or None; {dead}: with the dead heart round it."""
    img = Image.new("RGBA", (9, 9), (0, 0, 0, 0))
    for y in range(9):
        for x in range(9):
            if dead and HEART[y][x] == "#":
                img.putpixel((x, y), (*(DEAD if (x + y) % 3 else DEEP), 255))
            c = PIECES[piece][y][x]
            if c == ".":
                continue
            r, g, b = COLOURS[c]
            if light is not None and c in "dsew" and abs(y - light) <= 1:
                k = .85 if y == light else .4
                r, g, b = (round(v + (255 - v) * k) for v in (r, g, b))
            img.putpixel((x, y), (r, g, b, 255))
    return img


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for kind, piece in ((k, p) for k in ("heart", "shard") for p in range(2)):
        frames = [frame(piece, light, kind == "heart") for light in [None, *(6 - round(i * 6 / (GLINT - 1)) for i in range(GLINT))]]
        sheet = Image.new("RGBA", (9, 9 * len(frames)))
        for i, f in enumerate(frames):
            sheet.paste(f, (0, 9 * i))
        name = f"steel_{kind}_{piece}.png"
        sheet.save(OUT / name)
        before = REST // 2 + LAG * piece
        order = [{"index": 0, "time": before}, *range(1, GLINT + 1), {"index": 0, "time": REST - before}]
        (OUT / (name + ".mcmeta")).write_text(json.dumps({"animation": {"width": 9, "height": 9, "frametime": 1, "frames": order}}, indent=2) + "\n", newline="\n")


if __name__ == "__main__":
    main()
