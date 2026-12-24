"""Draws the word at the bottom right while the new world loads (client/newworld/LoadingWord): LOADING in the title screen's
lettering, with a gap where its O goes, which the game fills with the title's own eclipse (client/TitleEclipse).

    py -3 tools/generate-loading-word.py [font]

Writes loading.png in src/main/resources/assets/heroesevolved/textures/gui/title: the letters in the upper half, their soft
dark shadow in the lower half (drawn first, or white letters are lost on a bright sky). It prints the numbers LoadingWord
needs (WIDTH, CAP, O). The letters are Inter Regular, the title's own (free, under the SIL Open Font License:
https://rsms.me/inter/); only the picture is kept, never the font.
"""
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "src/main/resources/assets/heroesevolved/textures/gui/title/loading.png"
FONT = sys.argv[1] if len(sys.argv) > 1 else "/usr/share/fonts/opentype/inter/Inter-Regular.otf"
W, H = 1024, 192          # one half: the letters', then the shadow's
CAP = 72                  # how tall a capital is
GAP = 44                  # between one letter and the next
ECLIPSE = 80              # how wide the square in the O's place is
MARGIN = 60               # room round them for the shadow
K = 4                     # drawn this many times larger, then scaled down
INK = (240, 248, 255)     # the title's letters


def main():
    probe = ImageFont.truetype(FONT, 1000)
    x0, y0, x1, y1 = probe.getbbox("H")
    font = ImageFont.truetype(FONT, round(1000 * CAP * K / (y1 - y0)))
    letters = Image.new("L", (W * K, H * K), 0)
    draw = ImageDraw.Draw(letters)
    base = (H + CAP) / 2 * K
    x, middle = MARGIN * K, 0
    for letter in "LOADING":
        if letter == "O":
            middle = x / K + ECLIPSE / 2
            x += (ECLIPSE + GAP) * K
            continue
        left, _, right, _ = font.getbbox(letter, anchor="ls")
        draw.text((x - left, base), letter, font=font, fill=255, anchor="ls")
        x += right - left + GAP * K
    width = x / K - GAP + MARGIN
    if width > W:
        raise SystemExit(f"The word is {width:.0f} wide: no room for it in {W}")
    letters = letters.resize((W, H), Image.LANCZOS)
    dark = Image.new("L", (W, H), 0)
    dark.paste(letters)
    ImageDraw.Draw(dark).rectangle([middle - ECLIPSE / 2, (H - ECLIPSE) / 2, middle + ECLIPSE / 2, (H + ECLIPSE) / 2], fill=255)
    near = dark.filter(ImageFilter.MaxFilter(5)).filter(ImageFilter.GaussianBlur(5)).point(lambda v: min(255, int(v * .8)))
    wide = dark.filter(ImageFilter.MaxFilter(9)).filter(ImageFilter.GaussianBlur(20)).point(lambda v: min(255, int(v * 1.1)))
    shadow = ImageChops.screen(near, wide).point(lambda v: min(200, v))
    out = Image.new("RGBA", (W, H * 2), INK + (0,))
    out.paste(Image.merge("RGBA", [Image.new("L", (W, H), v) for v in INK] + [letters]), (0, 0))
    out.paste(Image.merge("RGBA", [Image.new("L", (W, H), v) for v in (6, 12, 22)] + [shadow]), (0, H))
    out.save(OUT)
    OUT.with_suffix(".png.mcmeta").write_text('{\n  "texture": { "blur": true }\n}\n', encoding="utf-8", newline="\n")
    print(f"WIDTH = {round(width)}, CAP = {CAP}, O = {round(middle)}, ECLIPSE = {ECLIPSE}, MARGIN = {MARGIN}")


main()
