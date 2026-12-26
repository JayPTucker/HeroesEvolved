"""
Dirt and blood worn by a body on the player's 64 by 64 skin layout (render/LastDayGrimeLayer): on Odessa's people once
the Last Day's wave has gone over them, and on whoever falls into the new world for a day after they land.

    py -3 tools/generate-grime.py              writes textures/entity/grime_*.png
    py -3 tools/generate-grime.py --look DIR   and lays each on two skins, front and back, to look at (--worn: with that one more)

Two dirts, each in two patterns (grime_<dirt>_0 and _1) and painted by where a pixel sits on the body and not by where it sits on the sheet, so a patch goes on round
a corner and from the shirt to the sleeve: "concrete" (the city's pale dust) and "earth" (the crater's soil, with soot).
It lies on what faces up, cakes the feet, marks the knees, elbows and hands, and is thick down the back, which they lay
on; the eyes stay clear. Four sets of cuts, drawn by hand below, so people standing together are rarely marked alike, and one
more laid over them (grime_cuts_worn) on whoever has been through the end of the world 2,473 times. The
skin's outer layer (hat, jacket, sleeves, trouser legs) gets the same marks as the body under it.
"""
import math, pathlib, sys
from PIL import Image

OUT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/heroesevolved/textures/entity"

# part: (corner in body pixels x, y, z), (width, height, depth), the skin's sheet, its outer layer's sheet
PARTS = {
    "head": ((-4, -8, -4), (8, 8, 8), (0, 0), (32, 0)),
    "body": ((-4, 0, -2), (8, 12, 4), (16, 16), (16, 32)),
    "right_arm": ((-8, 0, -2), (4, 12, 4), (40, 16), (40, 32)),
    "left_arm": ((4, 0, -2), (4, 12, 4), (32, 48), (48, 48)),
    "right_leg": ((-4, 12, -2), (4, 12, 4), (0, 16), (0, 32)),
    "left_leg": ((0, 12, -2), (4, 12, 4), (16, 48), (0, 48)),
}


def faces(size):
    """face: where it starts on the part's sheet, and its size."""
    w, h, d = size
    return {"top": (d, 0, w, d), "bottom": (d + w, 0, w, d), "right": (0, d, d, h), "front": (d, d, w, h),
            "left": (d + w, d, d, h), "back": (2 * d + w, d, w, h)}


def place(corner, size, face, i, j):
    """The middle of a face's pixel on the body: x to their left, y down, z behind them."""
    (x, y, z), (w, h, d) = corner, size
    return {"top": (x + i + .5, y, z + d - j - .5), "bottom": (x + i + .5, y + h, z + d - j - .5),
            "right": (x, y + j + .5, z + d - i - .5), "front": (x + i + .5, y + j + .5, z),
            "left": (x + w, y + j + .5, z + i + .5), "back": (x + w - i - .5, y + j + .5, z + d)}[face]


def lattice(x, y, z, seed):
    n = (x * 374761393 + y * 668265263 + z * 2147483647 + seed * 1274126177) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535


def noise(p, scale, seed):
    q = [c / scale for c in p]
    b = [math.floor(c) for c in q]
    f = [(c - k) ** 2 * (3 - 2 * (c - k)) for c, k in zip(q, b)]
    out = 0
    for n in range(8):
        o = (n & 1, n >> 1 & 1, n >> 2 & 1)
        out += lattice(b[0] + o[0], b[1] + o[1], b[2] + o[2], seed) * math.prod(f[a] if o[a] else 1 - f[a] for a in range(3))
    return out


def smooth(a, b, v):
    t = min(1, max(0, (v - a) / (b - a)))
    return t * t * (3 - 2 * t)


def mix(a, b, t):
    return tuple(round(p + (q - p) * t) for p, q in zip(a, b))


def lies(part, face, i, j, p):
    """How much dirt a place takes, 0 to 1, before it breaks up into patches."""
    x, y, z = p
    if part == "head":
        if face == "top":
            return .74
        if face == "bottom":
            return .35
        if face == "front":
            # Clear round the eyes and mouth; smeared over the brow and down one cheek.
            if j in (3, 4):
                return .2 if 1 <= i <= 6 else .44
            return .58 if j <= 1 else .36 + (.28 if i <= 2 else 0)
        return .42 + .24 * smooth(-3, -8, y) + (.24 if face == "back" else 0)
    if part == "body":
        if face == "top":
            return .85
        return (.68 if face == "back" else .42) + .34 * smooth(3, 0, y) + .14 * smooth(9, 12, y)
    if part.endswith("arm"):
        if face == "top":
            return .85
        elbow = .3 * math.exp(-((y - 5.5) / 1.4) ** 2) if face == "back" else 0
        return .34 + .4 * smooth(3, 0, y) + .3 * smooth(6.5, 11, y) + elbow + (.12 if face == "back" else 0)
    # A scuff on each knee, not a strip across it: round, off the middle, one worse than the other.
    side, worse = (-1.4, .5) if part == "right_leg" else (2.6, .3)
    knee = worse * math.exp(-((y - 17.4 + side * .4) / 1.5) ** 2 - ((x - side) / 1.3) ** 2) if face == "front" else 0
    return .32 + knee + (.26 if face == "back" else 0) + .75 * smooth(18.5, 23, y)


def dirt(seed, pale, mid, dark, soot, scorched):
    sheet = Image.new("RGBA", (64, 64))
    for name, (corner, size, skin, outer) in PARTS.items():
        for face, (u, v, w, h) in faces(size).items():
            for j in range(h):
                for i in range(w):
                    p = place(corner, size, face, i, j)
                    patch = .62 * noise(p, 3.4, seed) + .38 * noise(p, 1.6, seed + 1)
                    grit = lattice(*(math.floor(c * 2) for c in p), seed + 2)
                    much = lies(name, face, i, j, p) + (patch - .5) * 1.15 + (grit - .5) * .2
                    a = smooth(.3, .86, much)
                    if a < .06:
                        continue
                    # Thick is what fell on them, dry and pale; what they lay in and walked through is dark.
                    low = smooth(19, 23.5, p[1])
                    tone = mix(mid, pale, smooth(.55, 1.05, much) * (1 - low))
                    tone = mix(tone, dark, max(.85 * low, .75 * smooth(.62, .3, patch)))
                    burnt = scorched * smooth(.6, .78, noise(p, 4.2, seed + 3)) * (0 if face == "front" and name == "head" and 2 <= j <= 5 else 1)
                    tone = mix(tone, soot, .85 * burnt)
                    a = max(a, .8 * burnt)
                    tone = tuple(max(0, min(255, c + round((grit - .5) * 22))) for c in tone)
                    for s in (skin, outer):
                        sheet.putpixel((s[0] + u + i, s[1] + v + j), tone + (round(232 * a),))
    return sheet


# Blood: # an open cut, o blood round it, | a run down from it, : soaked in, or where a run ends, / a scratch, B wet and thick.
INK = {"#": (74, 5, 9, 245), "o": (140, 16, 19, 205), "|": (118, 11, 15, 190), ":": (104, 14, 16, 104), "/": (140, 32, 28, 165),
       "B": (132, 4, 9, 240)}
CUTS = [
    {   # Over the eye, and down the side of the face; the ribs; the forearm; a knee.
        "head front": ["", "     :o", "     :#", "", "       |", "       |", "       :"],
        "head left": ["", "", "o", "|", ":"],
        "body front": ["", "", "", "", "", "  /:", " :#o", "  o:", "  |", "  :"],
        "right_arm front": ["", "", "", "", "", " :", " #o", "  |", "  |", "  :"],
        "right_arm right": ["", "", "", "", "", "", "  /", " /", "", "", "", "  :"],
        "left_leg front": ["", "", "", "", " :o", " o#", "  |", "  :"],
        "body back": ["", "", "", "     /", "    /", "   / /", "    /"],
    },
    {   # The nose and the lip; the shoulder; the knuckles; a shin.
        "head front": ["", "", "", "", "", "    |", "    o:", "    :"],
        "body front": ["", ":o", "o#:", " |:", " |", " :"],
        "body right": ["", "", "  :", "  o", "  :"],
        "right_arm front": ["", "  :", "  o", "  |", "  :", "", "", "", "", "  /", " /o", " :#"],
        "left_arm front": ["", "", "", "", "", "", "", "", "", "", " o:", " #"],
        "left_arm left": ["", "", "", "", "", "", "", "", "", "", " :", " o:"],
        "right_leg front": ["", "", "", "", "", "", "  /", " /:", " #o", "  |", "  :"],
    },
    {   # Scratched across the cheek; the belly; an elbow; a thigh.
        "head front": ["", "", "", "", "", "/ /", " / o", "   :"],
        "head right": ["", "", "", "", "      /", "     /", "", ""],
        "body front": ["", "", "", "", "", "", "", "    :o", "    o#:", "     |", "     :"],
        "left_arm back": ["", "", "", "", "", " :o", " o#", "  |", "  |", "  :"],
        "left_arm left": ["", "", "", "", "", "", "  :", "  |", "  :"],
        "right_leg front": ["", "", " /:", " #o", " |:", " :"],
        "body back": ["", "", "  :o", "   #:", "   |", "   :"],
    },
    {   # Out of the hair, down between the eyes; the collarbone; the wrist; the other knee.
        "head top": ["", "", "", "", "", "  :o", "  o#:", "   o"],
        "head front": ["   |:", "   |", "   |", "   :", "", "", "", ""],
        "body front": ["", "", "    /:", "    :#o", "      |", "      :"],
        "left_arm front": ["", "", "", "", "", "", "", "", " /:", " o#", "  |", "  :"],
        "right_arm right": ["", "", "", " /", "/ /", " /", "", "", "", ""],
        "right_leg front": ["", "", "", "", "", " o:", " :#", "  |", "  :"],
        "left_leg left": ["", "", "", "", "", "", "", "  /", " /", " :", ""],
    },
]
# (Thick enough to be red still in a fire's light: out of the hair, past the eye and off the chin; the nose and a split lip; the ear;
# both hands; the ribs; a knee.)
WORN = {
    "head top": ["", "", "", "", "", "", "    :o", "    B#"],
    "head front": ["    BB", "    #B", "    B", "    B:", "    B", "o   B", ": :B|", "   oB"],
    "head left": ["", "", ":", "o", "B:", "B", "|", ":"],
    "head right": ["", "", "    :", "    o", "    B", "    :"],
    "body front": ["", " :", " Bo", " B", " |", "", "    o:", "   :B#", "    BB", "     B", "     |", "     :"],
    "body back": ["", "", " :o", "  B#", "   |", "   :"],
    "right_arm front": ["", "", "", "", "", "", "", "", " :", "o B", "BoB:", "oB#o"],
    "right_arm right": ["", "", "", "", "", "", "", "", "", "  o", " :B", "oB"],
    "left_arm front": ["", "", "", "", " :o", "  #o", "  B", "  |", "  :", " o", ":B o", "B#oB"],
    "left_arm left": ["", "", "", "", "", ":", "", "", "", "", "o:", "Bo"],
    "left_leg front": ["", "", "", "", " :o", " B#:", "  B", "  B", "  |", "  :"],
    "right_leg front": ["", "", "", " o:", " B", " |", " :"],
}


def cuts(marks):
    sheet = Image.new("RGBA", (64, 64))
    for where, rows in marks.items():
        name, face = where.split(" ")
        _, size, skin, outer = PARTS[name]
        u, v, w, h = faces(size)[face]
        for j, row in enumerate(rows):
            for i, c in enumerate(row):
                if c == " ":
                    continue
                assert i < w and j < h, f"{where}: {row!r} is off the face"
                for s in (skin, outer):
                    sheet.putpixel((s[0] + u + i, s[1] + v + j), INK[c])
    return sheet


def look(where, sheets, skins):
    """Each dirt with each set of cuts on some skins, front, right side and back, side by side."""
    def figure(skin, layers, face):
        flat = Image.new("RGBA", (18, 34))
        for name, (corner, size, inner, outer) in PARTS.items():
            u, v, w, h = faces(size)[face]
            x = {"front": corner[0], "back": -corner[0] - size[0], "left": corner[2]}[face] + 9
            if face == "left" and name in ("right_arm", "right_leg"):
                continue
            for s in (inner, outer):
                box = (s[0] + u, s[1] + v, s[0] + u + w, s[1] + v + h)
                cloth = skin.crop(box)
                for layer in layers:
                    mark = layer.crop(box)
                    mark.putalpha(Image.composite(mark.getchannel("A"), Image.new("L", mark.size), cloth.getchannel("A").point(lambda a: 255 if a > 25 else 0)))
                    cloth.alpha_composite(mark)
                flat.alpha_composite(cloth, (x, corner[1] + 9))
        return flat
    views = [(s, d, c, f) for s in skins for d in ("earth", "concrete") for c in range(4) for f in ("front", "left", "back")]
    big, across = 9, 12
    page = Image.new("RGB", (across * 18 * big, math.ceil(len(views) / across) * 34 * big), (128, 158, 178))
    for n, (s, d, c, f) in enumerate(views):
        shot = figure(s, [sheets[f"grime_{d}_{c % 2}"], sheets[f"grime_cuts_{c}"]] + ([sheets["grime_cuts_worn"]] if "--worn" in sys.argv else []), f).resize((18 * big, 34 * big), 0)
        page.paste(shot, (n % across * 18 * big, n // across * 34 * big), shot)
    page.save(where)


if __name__ == "__main__":
    sheets = {
        **{f"grime_concrete_{n}": dirt(seed, (186, 180, 168), (140, 134, 124), (92, 86, 78), (48, 44, 42), .35) for n, seed in enumerate((41, 67))},
        **{f"grime_earth_{n}": dirt(seed, (164, 146, 118), (112, 90, 66), (66, 50, 36), (32, 28, 27), .8) for n, seed in enumerate((17, 29))},
        **{f"grime_cuts_{n}": cuts(c) for n, c in enumerate(CUTS)},
        "grime_cuts_worn": cuts(WORN),
    }
    for name, sheet in sheets.items():
        sheet.save(OUT / f"{name}.png")
        print("Wrote", name)
    if "--look" in sys.argv:
        skins = [Image.open(OUT / n).convert("RGBA") for n in ("guynorman.png", "claire_bennet.png")]
        look(pathlib.Path(sys.argv[sys.argv.index("--look") + 1]) / "grime.png", sheets, skins)
