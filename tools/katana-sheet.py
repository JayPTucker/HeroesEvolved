"""Lays KatanaPreview's strips out on sheets: one row a move, one column an age, one sheet a camera.

    py -3 tools/katana-sheet.py [SHOTS] [OUT]     (default build/katana-preview/screenshots, build/katana-preview/sheets)
"""
from pathlib import Path
import re
import sys

from PIL import Image, ImageDraw

shots = Path(sys.argv[1] if len(sys.argv) > 1 else "build/katana-preview/screenshots")
out = Path(sys.argv[2] if len(sys.argv) > 2 else "build/katana-preview/sheets")
out.mkdir(parents=True, exist_ok=True)
rows = {}
for f in sorted(shots.glob("*.png")):
    m = re.match(r"(\d\w+)-([abc]-\w+)-(\d\d\.\d\d)\.png", f.name)
    if m:
        rows.setdefault(m[2], {}).setdefault(m[1], []).append((float(m[3]), f))
for camera, moves in rows.items():
    eyes = camera.endswith("eyes")
    w, h = (240, 175) if eyes else (190, 230)
    sheet = Image.new("RGB", (w * max(len(v) for v in moves.values()), h * len(moves)))
    draw = ImageDraw.Draw(sheet)
    for r, (move, ages) in enumerate(sorted(moves.items())):
        for c, (age, f) in enumerate(ages):
            image = Image.open(f).convert("RGB")
            W, H = image.size
            if not eyes:
                side = H * w / h
                image = image.crop((int((W - side) / 2), 0, int((W + side) / 2), H))
            sheet.paste(image.resize((w, h), Image.LANCZOS), (c * w, r * h))
            draw.text((c * w + 4, r * h + 3), "%s %.2f" % (move[1:], age), fill=(255, 255, 0))
    sheet.save(out / (camera + ".png"))
    print("wrote", out / (camera + ".png"))
