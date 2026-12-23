"""Draws Noonday's survey pass (reborn/SurveyPassItem), and its model.

    py -3 tools/generate-survey-pass.py

Writes textures/item/survey_pass.png and models/item/survey_pass.json. Our own design: a stiff cream card gone soft at one corner,
the sun arrays' brass sun at the top of it over a row of mirrors, a line where a name was typed, a red "good until" stamp nobody
ever renews, and an orange lanyard through the slot, as bright as the bands the men wear so they can find each other.
"""
import json
import math
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/heroesevolved"
CLEAR = (0, 0, 0, 0)
CARD, CARD_L, CARD_D, EDGE = (232, 222, 196, 255), (248, 242, 222, 255), (204, 190, 156, 255), (120, 100, 72, 255)
BRASS, BRASS_L, BRASS_D = (222, 172, 62, 255), (252, 222, 128, 255), (164, 114, 34, 255)
GLASS, GLASS_L = (112, 160, 178, 255), (190, 224, 232, 255)
INK, STAMP = (88, 78, 70, 255), (190, 54, 44, 255)
CORD, CORD_D = (240, 144, 48, 255), (184, 92, 24, 255)

img = Image.new("RGBA", (16, 16), CLEAR)
px = img.load()
# The card, x 3..12, y 4..15.
for y in range(4, 16):
    for x in range(3, 13):
        rim = x in (3, 12) or y in (4, 15)
        px[x, y] = EDGE if rim else CARD_L if x == 4 or y == 5 else CARD_D if x == 11 or y == 14 else CARD
px[3, 4] = px[12, 4] = px[3, 15] = CLEAR
# The corner that has been in a pocket for years.
px[12, 15] = px[11, 15] = px[12, 14] = CLEAR
px[11, 14] = EDGE
# The slot, and the lanyard through it, looped over.
px[7, 5] = px[8, 5] = EDGE
for x, y, c in ((7, 4, CORD), (8, 4, CORD_D), (6, 3, CORD), (9, 3, CORD_D), (5, 2, CORD), (10, 2, CORD_D), (5, 1, CORD), (10, 1, CORD), (6, 0, CORD_D), (7, 0, CORD),
                (8, 0, CORD), (9, 0, CORD_D)):
    px[x, y] = c
# The sun.
for y in range(6, 11):
    for x in range(5, 11):
        r = math.hypot(x - 7.5, y - 8)
        if r < 1.7:
            px[x, y] = BRASS_L if (x, y) in ((7, 7), (7, 8)) else BRASS
        elif r < 2.6 and (x + y) % 2 == 0:
            px[x, y] = BRASS_D
# The mirrors under it.
for x in range(5, 11):
    px[x, 11] = GLASS_L if x % 2 else GLASS
# A name, and the stamp across the end of it.
for x in (5, 6, 7, 9):
    px[x, 13] = INK
px[10, 12] = px[10, 13] = STAMP
img.save(ASSETS / "textures/item/survey_pass.png")
(ASSETS / "models/item/survey_pass.json").write_text(json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": "heroesevolved:item/survey_pass"}}, indent=2) + "\n", encoding="utf-8", newline="\n")
