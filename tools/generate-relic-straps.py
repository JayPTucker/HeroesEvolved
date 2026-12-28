"""Draws the leather the new world's relics are worn on (client/RelicLayer): a belt for what hangs at the hip, a strap for the chest, a
cord, and the belt's brass buckle.

    py -3 tools/generate-relic-straps.py

Writes textures/entity/relic_straps.png, 128x32, 8 texels to a pixel of the body: the stitched band in rows 0 to 11, the cord in rows 12 to
16, plain leather in rows 18 to 29 from x 24, and the buckle, 14x12, at 0, 18.
"""
from PIL import Image

from relic_boxes import ASSETS, mix, noise, tone

W, H, BAND = 128, 32, 12
DARK, LEATHER, LIGHT, THREAD, HOLE = (58, 36, 24), (104, 68, 42), (142, 98, 62), (206, 176, 124), (30, 18, 12)
BRASS_D, BRASS, BRASS_L = (128, 88, 34), (206, 156, 70), (250, 220, 142)


def hide(i, j, rows, stitched):
    edge = min(j, rows - 1 - j)
    c = LIGHT if j == 0 else DARK if j == rows - 1 else mix(LEATHER, LIGHT, .25 * (1 - j / rows))
    c = tone(c, 12 * (noise(i, j) - .5) + 5 * (noise(i // 5, j // 3, 4) - .5))
    if stitched and edge == 2 and i % 5 < 3:
        c = THREAD if i % 5 < 2 else DARK
    if stitched and i > 80 and (i % 8 - 3.5) ** 2 + (j - (rows - 1) / 2) ** 2 < 2:
        c = HOLE
    return c


def main():
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    px = img.load()
    put = lambda x, y, c: px.__setitem__((x, y), (*[int(round(v)) for v in c], 255))
    for i in range(W):
        for j in range(BAND):
            put(i, j, hide(i, j, BAND, True))
        for j in range(5):                                          # the cord, twisted
            put(i, 12 + j, tone(mix(LIGHT, DARK, abs(j - 1.5) / 3.5), 26 * (((i + j * 2) % 6) / 6 - .5)))
    for i in range(24, W):
        for j in range(BAND):
            put(i, 18 + j, hide(i, j, BAND, False))
    for i in range(14):
        for j in range(BAND):
            rim = min(i, j, 13 - i, 11 - j)
            if rim == 0 and i in (0, 13) and j in (0, 11):
                continue
            if rim < 3:
                put(i, 18 + j, BRASS_L if i == 0 or j == 0 else BRASS_D if i == 13 or j == 11 or rim == 2 else BRASS)
            elif 5 <= j <= 6:
                put(i, 18 + j, BRASS_L if j == 5 else BRASS_D)
    img.save(ASSETS / "textures/entity/relic_straps.png")
    print("wrote the relics' straps")


main()
