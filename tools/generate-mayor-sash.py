"""Bakes the mayor's sash (Trello #273): textures/entity/mayor_sash.png, 64 x 8.

The band runs along u (0..48): a crimson weave with gold edging. The medallion pinned at the shoulder is u 48..56.
`--check` fails if the file on disk differs from what this script makes.
"""
import argparse
import io
import sys
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/heroesevolved/textures/entity/mayor_sash.png"

CRIMSON = [(118, 18, 30), (146, 26, 38), (172, 36, 46)]
GOLD = [(122, 86, 18), (196, 150, 40), (246, 210, 96), (255, 244, 190)]


def make():
    img = Image.new("RGBA", (64, 8), (0, 0, 0, 0))
    px = img.load()
    for u in range(48):
        for v in range(8):
            if v in (0, 7):
                c = GOLD[1] if (u + v) % 4 else GOLD[2]
            elif v in (1, 6):
                c = GOLD[0]
            else:
                # A diagonal twill: three shades walking down the band.
                c = CRIMSON[(u + v) % 3 if (u // 2 + v) % 5 else 0]
            px[u, v] = c + (255,)
    # The medallion: a gold disc with a raised star and a dark rim.
    for x in range(8):
        for y in range(8):
            dx, dy = x - 3.5, y - 3.5
            d = (dx * dx + dy * dy) ** .5
            if d > 3.9:
                continue
            if d > 3.1:
                c = GOLD[0]
            elif abs(dx) < .6 or abs(dy) < .6 or abs(abs(dx) - abs(dy)) < .7:
                c = GOLD[3] if d < 1.6 else GOLD[2]
            else:
                c = GOLD[1]
            px[48 + x, y] = c + (255,)
    return img


def encode(img):
    buf = io.BytesIO()
    img.save(buf, "PNG", optimize=False)
    return buf.getvalue()


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    data = encode(make())
    if args.check:
        if not OUT.exists() or OUT.read_bytes() != data:
            print(f"{OUT} is stale: run tools/generate-mayor-sash.py")
            sys.exit(1)
        print("Verified the mayor's sash")
        return
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_bytes(data)
    print(f"Wrote {OUT}")


if __name__ == "__main__":
    main()
