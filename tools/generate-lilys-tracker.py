"""Draws Lily's tracker (reborn/TrackerItem): a round brass case like a pocket compass, with a needle that finds her bag.

    py -3 tools/generate-lilys-tracker.py

Writes sixteen 16x16 frames (textures/item/lilys_tracker_NN.png, the needle turned clockwise from straight up), a model for
each, and models/item/lilys_tracker.json, which picks one by the "angle" property as vanilla's compass does
(client/DungeonClient says where it points). Our own design, and nothing like the ship's compass beside it: a gardener's
soldering. Thin brass, a loop at the top with a bit of yellow ribbon in it (hers), a dark green dial he painted himself, one
small red lamp that is the beep, and no letters on it, because it doesn't know where north is.
"""
import json
import math
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/heroesevolved"
FRAMES = 16
CLEAR = (0, 0, 0, 0)
BRASS_DD, BRASS_D, BRASS, BRASS_L = (92, 60, 24, 255), (146, 100, 40, 255), (206, 156, 66, 255), (250, 220, 134, 255)
DIAL_D, DIAL, DIAL_L = (22, 44, 38, 255), (32, 64, 54, 255), (52, 92, 76, 255)
RIBBON, RIBBON_D = (246, 206, 62, 255), (198, 148, 30, 255)
NEEDLE, NEEDLE_L, TAIL = (244, 240, 224, 255), (255, 255, 255, 255), (132, 142, 140, 255)
LAMP, LAMP_L = (214, 48, 38, 255), (255, 142, 110, 255)
CX, CY = 7.5, 9.0


def frame(i):
    img = Image.new("RGBA", (16, 16), CLEAR)
    px = img.load()
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - CX, y - CY)
            lit = -(x - CX) - (y - CY)
            if r < 6.6:
                px[x, y] = BRASS_DD if r > 5.9 and lit < 2 else BRASS_L if lit > 5 else BRASS_D if lit < -4 else BRASS
            if r < 4.75:
                px[x, y] = DIAL_D if lit > 3.5 else DIAL_L if lit < -4 else DIAL
    # The loop, and her ribbon through it.
    for x, y, c in ((6, 1, BRASS_D), (7, 0, BRASS_L), (8, 0, BRASS), (9, 1, BRASS_D), (6, 2, BRASS), (9, 2, BRASS_D), (7, 2, BRASS_L), (8, 2, BRASS),
                    (10, 1, RIBBON), (11, 1, RIBBON), (12, 2, RIBBON_D), (12, 3, RIBBON), (13, 4, RIBBON_D), (10, 2, RIBBON_D)):
        px[x, y] = c
    # Four plain studs where a compass has its letters.
    for x, y in ((7, 5), (8, 13), (4, 9), (11, 9)):
        px[x, y] = BRASS_D
    a = i * math.tau / FRAMES
    dx, dy = round(math.sin(a), 6), round(-math.cos(a), 6)
    for k in range(-11, 17):
        t = k / 4
        x, y = int(math.floor(CX + dx * t + .5)), int(math.floor(CY + dy * t + .5))
        px[x, y] = TAIL if t < -.4 else NEEDLE_L if t > 3.1 else NEEDLE
    px[int(CX + .5), int(CY)] = BRASS_L
    # The lamp that is the beep, let into the rim.
    px[3, 13] = LAMP
    px[3, 12] = LAMP_L
    return img


textures, models = ASSETS / "textures/item", ASSETS / "models/item"
overrides = []
for i in range(FRAMES):
    name = f"lilys_tracker_{i:02d}"
    frame(i).save(textures / f"{name}.png")
    (models / f"{name}.json").write_text(json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": f"heroesevolved:item/{name}"}}) + "\n", encoding="utf-8", newline="\n")
    overrides.append({"predicate": {"angle": 0.0 if i == 0 else (i - .5) / FRAMES}, "model": f"heroesevolved:item/{name}"})
overrides.append({"predicate": {"angle": (FRAMES - .5) / FRAMES}, "model": "heroesevolved:item/lilys_tracker_00"})
(models / "lilys_tracker.json").write_text(json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": "heroesevolved:item/lilys_tracker_00"}, "overrides": overrides}, indent=2) + "\n", encoding="utf-8", newline="\n")
print("drew", FRAMES, "frames of Lily's tracker")
