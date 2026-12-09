"""Eclipse Glasses: textures and item model (December 2026).

Run: py -3 tools/generate-eclipse-glasses.py
Writes item/eclipse_glasses.png (the icon), item/eclipse_glasses_frame.png (pale card with a gold edge) and
item/eclipse_glasses_lens.png (black solar film with an amber glint), and models/item/eclipse_glasses.json, which wears
the same face-hugging shape as Bennet's horn-rimmed glasses (their model is read and its textures swapped), so the pair
sits on the face from the head slot.
"""
import json
import pathlib
import struct
import zlib

root = pathlib.Path(__file__).resolve().parents[1]
assets = root / "src/main/resources/assets/heroesevolved"

CARD, CARD_DARK, GOLD, GOLD_DARK = (238, 230, 210), (196, 186, 160), (255, 216, 106), (200, 150, 60)
FILM, FILM_EDGE, GLINT = (14, 12, 18), (36, 30, 40), (243, 176, 74)


def png(path, pixels):
    h, w = len(pixels), len(pixels[0])
    raw = b"".join(b"\x00" + bytes(c for px in row for c in px) for row in pixels)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def rgba(c, a=255):
    return [c[0], c[1], c[2], a]


def canvas(w, h):
    return [[[0, 0, 0, 0] for _ in range(w)] for _ in range(h)]


def frame():
    px = canvas(16, 16)
    for y in range(16):
        for x in range(16):
            px[y][x] = rgba(GOLD if y in (0, 15) else (CARD_DARK if (x + y) % 7 == 0 else CARD))
    return px


def lens():
    px = canvas(16, 16)
    for y in range(16):
        for x in range(16):
            edge = x in (0, 15) or y in (0, 15)
            px[y][x] = rgba(FILM_EDGE if edge else FILM, 236)
    for k in range(3):
        px[3 + k][4 + k] = rgba(GLINT, 200)
    return px


def icon():
    """Two round black lenses in a pale card frame with gold rims, arms folded back."""
    px = canvas(16, 16)
    for y in range(16):
        for x in range(16):
            for cx in (4.5, 11.5):
                d = ((x - cx) ** 2 + (y - 8) ** 2) ** 0.5
                if d < 2.6:
                    px[y][x] = rgba(FILM)
                elif d < 3.6:
                    px[y][x] = rgba(GOLD if y < 8 else GOLD_DARK)
    for x in (7, 8):
        px[7][x] = rgba(CARD)
        px[8][x] = rgba(CARD_DARK)
    for x in range(0, 2):
        px[6][x] = rgba(CARD)
    for x in range(14, 16):
        px[6][x] = rgba(CARD)
    px[7][3] = rgba(GLINT)
    px[7][10] = rgba(GLINT)
    return px


png(assets / "textures/item/eclipse_glasses.png", icon())
png(assets / "textures/item/eclipse_glasses_frame.png", frame())
png(assets / "textures/item/eclipse_glasses_lens.png", lens())

model = json.loads((assets / "models/item/horn_rimmed_glasses.json").read_text(encoding="utf-8"))
model["base"]["textures"] = {"frame": "heroesevolved:item/eclipse_glasses_frame",
                             "lens": "heroesevolved:item/eclipse_glasses_lens",
                             "particle": "heroesevolved:item/eclipse_glasses_frame"}
for view in model["perspectives"].values():
    if "textures" in view:
        view["textures"] = {"layer0": "heroesevolved:item/eclipse_glasses"}
(assets / "models/item/eclipse_glasses.json").write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8", newline="\n")
print("PASS: wrote eclipse glasses textures and model")
