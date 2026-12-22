"""Draws the Ship's Compass (item/ShipsCompassItem), Aurora's relic: a gimballed brass ship's compass, not a pocket one.

    py -3 tools/generate-ships-compass.py

Writes sixteen 16x16 frames (textures/item/ships_compass_NN.png, the needle turned clockwise from straight up), a model
for each, and models/item/ships_compass.json, which picks one by the "angle" property as vanilla's compass does
(client/DungeonClient says where it points). Our own design: a square walnut box with brass corners, the bowl hung in it
on a ring, an ivory card with the points marked, and the field's cold light under the glass.
"""
import json
import math
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/heroesevolved"
FRAMES = 16
CLEAR = (0, 0, 0, 0)
WOOD_D, WOOD, WOOD_L = (58, 34, 22, 255), (96, 58, 34, 255), (132, 84, 50, 255)
BRASS_D, BRASS, BRASS_L = (122, 86, 32, 255), (204, 158, 70, 255), (252, 222, 140, 255)
CARD, CARD_D, FIELD = (236, 226, 200, 255), (196, 186, 164, 255), (94, 214, 220, 255)
RED, RED_L, STEEL = (206, 46, 36, 255), (255, 120, 90, 255), (60, 68, 78, 255)


def frame(i):
    img = Image.new("RGBA", (16, 16), CLEAR)
    px = img.load()
    for y in range(1, 15):
        for x in range(1, 15):
            edge = x in (1, 14) or y in (1, 14)
            px[x, y] = (WOOD_L if y == 1 or x == 1 else WOOD_D) if edge else WOOD
    for cx, cy in ((1, 1), (14, 1), (1, 14), (14, 14)):
        dx, dy = (1 if cx == 1 else -1), (1 if cy == 1 else -1)
        px[cx, cy] = BRASS_L if cy == 1 else BRASS
        px[cx + dx, cy] = BRASS
        px[cx, cy + dy] = BRASS
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 7.5)
            if r < 5.9:
                lit = -(x - 7.5) - (y - 7.5)
                px[x, y] = BRASS_L if lit > 4 else BRASS_D if lit < -4 else BRASS
            if r < 4.8:
                px[x, y] = CARD if r < 3.9 else CARD_D
    for x, y in ((7, 3), (8, 3), (7, 12), (8, 12), (3, 7), (3, 8), (12, 7), (12, 8)):
        px[x, y] = FIELD
    a = i * math.tau / FRAMES
    dx, dy = round(math.sin(a), 6), round(-math.cos(a), 6)   # due west must not wobble a pixel
    for k in range(-14, 19):
        t = k / 4
        x, y = int(math.floor(7.5 + dx * t + .5)), int(math.floor(7.5 + dy * t + .5))
        px[x, y] = STEEL if t < -.4 else RED_L if t > 3.6 else RED
    px[7, 7] = BRASS_L
    px[8, 8] = BRASS_D
    px[8, 7] = px[7, 8] = BRASS
    return img


textures, models = ASSETS / "textures/item", ASSETS / "models/item"
overrides = []
for i in range(FRAMES):
    name = f"ships_compass_{i:02d}"
    frame(i).save(textures / f"{name}.png")
    (models / f"{name}.json").write_text(json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": f"heroesevolved:item/{name}"}}) + "\n", encoding="utf-8", newline="\n")
    overrides.append({"predicate": {"angle": 0.0 if i == 0 else (i - .5) / FRAMES}, "model": f"heroesevolved:item/{name}"})
overrides.append({"predicate": {"angle": (FRAMES - .5) / FRAMES}, "model": "heroesevolved:item/ships_compass_00"})
(models / "ships_compass.json").write_text(json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": "heroesevolved:item/ships_compass_00"}, "overrides": overrides}, indent=2) + "\n", encoding="utf-8", newline="\n")
print("drew", FRAMES, "frames of the Ship's Compass")
