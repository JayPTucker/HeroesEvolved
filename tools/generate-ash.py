"""Draws Ash (our own pixel design, December 2026): a low grey heap, pale on top and dark at its foot, with a few black
cinders in it and two still-warm embers. What a stack that burned on the way into the new world leaves (newworld/Burning).

Writes textures/item/ash.png (16x16) and its item model."""
import json
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/heroesevolved"
PALETTE = {
    "k": (38, 34, 33, 255), "d": (78, 73, 71, 255), "m": (118, 111, 107, 255), "l": (156, 148, 142, 255),
    "p": (196, 189, 181, 255), "w": (222, 216, 208, 255), "e": (232, 116, 44, 255), "h": (255, 190, 104, 255),
}
HEAP = [
    "................",
    "................",
    "................",
    "................",
    "..........l.....",
    ".......w........",
    "......wpp...d...",
    ".....wppll......",
    "....wpplkll.....",
    "...wpplllmmd....",
    "..wpkpllhmmmd...",
    "..pplllmemkmdd..",
    ".wpllelmmmmmddk.",
    ".pllkmmmmddmdkk.",
    "..dmmddkdddkkk..",
    "....kkkkkkkk....",
]


def main():
    image = Image.new("RGBA", (16, 16))
    for y, row in enumerate(HEAP):
        for x, key in enumerate(row):
            if key != ".":
                image.putpixel((x, y), PALETTE[key])
    image.save(ASSETS / "textures/item/ash.png")
    model = {"parent": "minecraft:item/generated", "textures": {"layer0": "heroesevolved:item/ash"}}
    (ASSETS / "models/item/ash.json").write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main()
