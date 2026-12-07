"""Draws the icon on the black card shown while Odessa loads (client/effects/intro/MusicCard): a pair of
headphones with a music note between the cups, white on transparent, so the card can tint and fade it.

    py -3 tools/generate-music-card.py

Writes src/main/resources/assets/heroesevolved/textures/gui/music_card.png (128 x 128). Drawn four times larger
and scaled down, so its curves are smooth.
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

SIZE = 128
K = 4  # supersampling
OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/heroesevolved/textures/gui/music_card.png"


def s(v):
    return int(round(v * K))


def main():
    big = SIZE * K
    shape = Image.new("L", (big, big), 0)
    d = ImageDraw.Draw(shape)
    white = 255

    # The headband: a thick arc over the top, open at the bottom.
    cx, cy, r, band = 64, 66, 44, 7
    d.arc([s(cx - r), s(cy - r), s(cx + r), s(cy + r)], start=180, end=360, fill=white, width=s(band))
    # Its two short drops to the cups.
    d.rectangle([s(cx - r), s(cy - 1), s(cx - r + band), s(cy + 10)], fill=white)
    d.rectangle([s(cx + r - band), s(cy - 1), s(cx + r), s(cy + 10)], fill=white)

    # The ear cups: rounded pads, a little wider than the band.
    for side in (-1, 1):
        x0 = cx - r - 5 if side < 0 else cx + r - 11
        d.rounded_rectangle([s(x0), s(cy + 2), s(x0 + 16), s(cy + 40)], radius=s(6), fill=white)
        # The inner pad, a step toward the middle.
        px0 = x0 + 14 if side < 0 else x0 - 4
        d.rounded_rectangle([s(px0), s(cy + 7), s(px0 + 6), s(cy + 35)], radius=s(3), fill=white)

    # The music note between the cups: two heads joined by a beam (a pair of quavers).
    hx1, hx2, hy1, hy2 = 52, 74, 92, 87
    for hx, hy in ((hx1, hy1), (hx2, hy2)):
        d.ellipse([s(hx - 7), s(hy - 5), s(hx + 7), s(hy + 5)], fill=white)
    stem = 3.2
    d.rectangle([s(hx1 + 7 - stem), s(hy1 - 30), s(hx1 + 7), s(hy1)], fill=white)
    d.rectangle([s(hx2 + 7 - stem), s(hy2 - 30), s(hx2 + 7), s(hy2)], fill=white)
    d.polygon([(s(hx1 + 7 - stem), s(hy1 - 30)), (s(hx2 + 7), s(hy2 - 30)),
               (s(hx2 + 7), s(hy2 - 23)), (s(hx1 + 7 - stem), s(hy1 - 23))], fill=white)

    shape = shape.resize((SIZE, SIZE), Image.LANCZOS)
    # A faint glow round it, so it reads as lit on the black.
    glow = shape.filter(ImageFilter.GaussianBlur(4)).point(lambda v: int(v * 0.35))
    combined = Image.new("L", (SIZE, SIZE))
    combined.paste(glow)
    combined = Image.composite(shape, combined, shape)
    out = Image.new("RGBA", (SIZE, SIZE), (255, 255, 255, 0))
    out.putalpha(combined)
    OUT.parent.mkdir(parents=True, exist_ok=True)
    out.save(OUT)
    print("wrote", OUT)


if __name__ == "__main__":
    main()
