"""Draws the volume's title, which lies on the ground by your crater as you land in the new world, and the chapter's, which
hangs before the flaring sun after it (client/newworld/VolumeTitle; newworld/VolumeGeometry); and the first volume's and the
End's chapter's, as the Dragon comes (client/hole/ChapterTitle; endportal/ChapterGeometry), and the way back's and Claire's
fight's (client/effects/ChapterFilm; ChapterThreeGeometry, ChapterFourGeometry), and the second volume's second, in the sky over
Noonday (client/reborn/DoorFilm), and its third's, on black as Peter's supper ends (client/reborn/MendFilm): white capitals with a soft shadow,
transparent round them.

    py -3 tools/generate-volume-title.py [name ...]

Writes volume_one.png, volume_two.png and the chapters' (chapter_one.png to chapter_five.png, and the_catalyst.png) (or those named) in src/main/resources/assets/heroesevolved/textures/effect. Their size in blocks is VolumeGeometry's
WIDTH and HEIGHT, which must keep the pictures' shape (2048 by 768). The letters are Copperplate Gothic Bold, which ships
with Windows (C:/Windows/Fonts/COPRGTB.TTF): only the picture is kept, never the font. Its small letters are small capitals,
so the name is typed the way the user's reference has it: a full capital and small ones after.
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "src/main/resources/assets/heroesevolved/textures/effect"
FONT = "C:/Windows/Fonts/COPRGTB.TTF"
W, H = 2048, 768
K = 2  # drawn this many times larger, then scaled down
# Each line: its text, font size and middle. A volume's or chapter's name always stands in quotation marks (the user,
# December 24, 2026), here and wherever else the game says it.
TITLES = {
    "volume_two": [("VOLUME TWO", 246, 250), ("\"Powerless\"", 200, 540)],
    "chapter_one": [("CHAPTER ONE", 224, 250), ("\"Reborn\"", 200, 540)],
    "volume_one": [("VOLUME ONE", 246, 250), ("\"Evolved\"", 200, 540)],
    "chapter_three": [("CHAPTER THREE", 200, 256), ("\"103 Years Ago...\"", 176, 540)],
    "chapter_four": [("CHAPTER FOUR", 200, 256), ("\"Fight or Flight\"", 176, 540)],
    "chapter_five": [("CHAPTER FIVE", 224, 250), ("\"Unsealed\"", 200, 540)],
    "chapter_two": [("CHAPTER TWO", 224, 250), ("\"Truth and Consequences\"", 120, 540)],
    # Volume Two's third (the first volume's has the plain name).
    "the_catalyst": [("CHAPTER THREE", 200, 256), ("\"The Catalyst\"", 176, 540)],
}
SHADOW = (9, 11, 9, 0.8)  # how far right and down, how soft, how dark
# A wide dark haze behind the letters that hang before the sun or the Dragon, and those that lie on pale end stone: how soft
# and how dark, gone by the picture's edge.
HAZE = {"chapter_one": (46, 0.55), "volume_one": (40, 0.5), "chapter_five": (46, 0.55),
        "chapter_three": (46, 0.6), "chapter_four": (46, 0.55), "chapter_two": (46, 0.6)}
MARGIN = 70


def draw_title(name, lines):
    letters = Image.new("L", (W * K, H * K), 0)
    draw = ImageDraw.Draw(letters)
    for text, size, middle in lines:
        font = ImageFont.truetype(FONT, size * K)
        x0, y0, x1, y1 = draw.textbbox((0, 0), text, font=font)
        width = (x1 - x0) / K
        if width > W - 90:
            raise SystemExit(f"{text!r} is {width:.0f} wide: no room left for its shadow in {W}")
        draw.text((W * K / 2 - (x0 + x1) / 2, middle * K - (y0 + y1) / 2), text, font=font, fill=255)
        print(f"{text}: {width:.0f} by {(y1 - y0) / K:.0f}")
    letters = letters.resize((W, H), Image.LANCZOS)
    right, down, soft, dark = SHADOW
    shadow = Image.new("L", (W, H), 0)
    shadow.paste(letters, (right, down))
    shadow = shadow.filter(ImageFilter.MaxFilter(5)).filter(ImageFilter.GaussianBlur(soft)).point(lambda v: min(255, int(v * dark * 1.25)))
    if name in HAZE:
        wide, deep = HAZE[name]
        haze = letters.filter(ImageFilter.MaxFilter(31)).filter(ImageFilter.GaussianBlur(wide))
        fade = lambda d: min(1.0, max(0.0, (d - 2) / MARGIN)) ** 1.5
        across, down_ = [fade(min(x, W - 1 - x)) for x in range(W)], [fade(min(y, H - 1 - y)) for y in range(H)]
        h, s = haze.load(), shadow.load()
        for y in range(H):
            for x in range(W):
                s[x, y] = max(s[x, y], int(h[x, y] * deep * across[x] * down_[y]))
    out = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    a, s = letters.load(), shadow.load()
    p = out.load()
    for y in range(H):
        for x in range(W):
            t, u = a[x, y] / 255, s[x, y] / 255
            alpha = t + u * (1 - t)
            if alpha > 0:
                # White over its own black shadow.
                v = round(255 * t / alpha)
                p[x, y] = (v, v, v, round(255 * alpha))
    # Nothing may touch the edge: the picture is clamped, and an edge pixel would run on over the ground.
    for x in range(W):
        if p[x, 0][3] or p[x, H - 1][3]:
            raise SystemExit("something touches the top or bottom edge")
    for y in range(H):
        if p[0, y][3] or p[W - 1, y][3]:
            raise SystemExit("something touches a side")
    file = OUT / f"{name}.png"
    OUT.mkdir(parents=True, exist_ok=True)
    out.save(file, optimize=True)
    # Smooth, and held at its edges.
    file.with_suffix(".png.mcmeta").write_text('{\n  "texture": {\n    "blur": true,\n    "clamp": true\n  }\n}\n', encoding="utf-8", newline="\n")
    print(f"wrote {file.relative_to(ROOT)} ({file.stat().st_size // 1024} KB)")


def main():
    for name in sys.argv[1:] or TITLES:
        draw_title(name, TITLES[name])


if __name__ == "__main__":
    main()
