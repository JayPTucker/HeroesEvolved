"""Generate the textures and block models of what is made of 2.0's four ores besides blocks and armour (docs/new-ores.md): the four flasks,
the seven syringes, Dayglass arrows and rounds, the Nightglass Panel, the Ballast Hammer, the Launch Pad, and the doses' effect
icons. Palettes and drawing helpers are generate-ore-textures.py's, so a flask is the colour of the shard in it.

Run: py -3 tools/generate-ore-gear-textures.py [sheet.png]   (the sheet needs Pillow: every texture enlarged, for looking at)
Output is deterministic, so regenerating does not change committed files.
"""
import importlib.util
import json
import math
import pathlib
import random
import sys

here = pathlib.Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("ores", here / "generate-ore-textures.py")
ores = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ores)
canvas, put, lerp, outline, png, tex = ores.canvas, ores.put, ores.lerp, ores.outline, ores.png, ores.tex
POLARITE, NORTH, SOUTH, DAYGLASS, NIGHTGLASS, BALLAST = ores.POLARITE, ores.NORTH, ores.SOUTH, ores.DAYGLASS, ores.NIGHTGLASS, ores.BALLAST
models = tex.parent / "models"
MOD = "heroesevolved:"

GLASS = [(96, 132, 150), (150, 190, 206), (206, 230, 238), (244, 252, 255)]
CORK = [(92, 58, 32), (140, 94, 54), (188, 138, 86)]
BRONZE = [(84, 52, 24), (150, 100, 44), (212, 160, 78), (250, 216, 136)]
STEEL = [(44, 50, 62), (84, 92, 108), (134, 144, 160), (190, 200, 212), (238, 244, 250)]


def grid(rows, key):
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), [len(r) for r in rows]
    px = canvas()
    for y, row in enumerate(rows):
        for x, k in enumerate(row):
            if k != ".":
                put(px, x, y, key[k])
    return px


# ---------------------------------------------------------------- flasks: four shapes, so a hotbar of them is told apart at a glance

def dayglass_flask():
    """A round bulb with noon in it, and four rays the glass can't hold."""
    px = canvas()
    for y in range(4, 15):
        for x in range(2, 14):
            r = math.hypot(x - 7.5, y - 9.5)
            if r > 5.2:
                continue
            c = DAYGLASS[3] if r < 2 else lerp(DAYGLASS[3], DAYGLASS[1], min(1, (r - 2) / 2.6)) if r < 4.4 else lerp(GLASS[2], DAYGLASS[1], .6)
            if r > 3.6 and x + y > 20:
                c = lerp(c, DAYGLASS[0], .7)
            put(px, x, y, c)
    for x, y in ((4, 7), (5, 6), (4, 8)):
        put(px, x, y, (255, 255, 255))
    for x in range(6, 10):
        put(px, x, 3, GLASS[3 - (x > 7)])
        put(px, x, 1, CORK[2 - (x > 7)])
        put(px, x, 2, CORK[1 - (x > 8)])
    outline(px, (110, 62, 14))
    for x, y in ((2, 3), (13, 3), (1, 14), (14, 14)):
        put(px, x, y, DAYGLASS[2])
    return px


def nightglass_flask():
    """A tall drop of the dark with one star in it. Its stopper is bone white, or nobody would find it at night."""
    px = canvas()
    for y in range(4, 15):
        half = 1.5 if y < 6 else 1.5 + 3.5 * min(1, (y - 5) / 5) if y < 13 else 5.5 - (y - 12)
        for x in range(16):
            d = x - 7.5
            if abs(d) > half:
                continue
            rim = abs(d) > half - 1 or y == 14
            c = NIGHTGLASS[2] if rim and d < 0 else NIGHTGLASS[0] if rim else lerp(NIGHTGLASS[1], (10, 6, 26), min(1, (y - 4) / 8))
            put(px, x, y, c)
    for x, y, k in ((8, 10, 3), (7, 10, 2), (9, 10, 2), (8, 9, 2), (8, 11, 2), (6, 12, 2), (10, 12, 1), (6, 7, 2)):
        put(px, x, y, NIGHTGLASS[k])
    for x in range(6, 10):
        put(px, x, 3, GLASS[2 - (x > 7)])
        put(px, x, 1, (236, 228, 208) if x < 8 else (190, 180, 160))
        put(px, x, 2, (206, 196, 174) if x < 8 else (150, 140, 122))
    return outline(px, (12, 8, 30))


def ballast_flask():
    """Squat, thick and bound in bronze: it looks like it would go through the floor."""
    return outline(grid([
        "................",
        "................",
        "......bbBB......",
        "......bBBD......",
        ".....wwggGG.....",
        "....wggggggG....",
        "..wwggggggggGG..",
        ".wggggggggggggG.",
        ".bbbbBBBBBBBDDD.",
        ".ssmmmmmmmmmdd0.",
        ".smmMmmmmMmmmd0.",
        ".smmmmmMmmmmdd0.",
        ".bbbbBBBBBBBDDD.",
        "..mmmmdddddd00..",
        "................",
        "................",
    ], {"b": BRONZE[3], "B": BRONZE[2], "D": BRONZE[1], "w": GLASS[3], "g": lerp(GLASS[1], BALLAST[2], .45), "G": GLASS[0],
        "s": BALLAST[3], "m": BALLAST[2], "M": BALLAST[3], "d": BALLAST[1], "0": BALLAST[0]}), (16, 26, 20))


def polarite_flask():
    """Two bulbs on one neck, one of each pole, pulling at each other through the glass."""
    px = canvas()
    for cx, pole in ((4.5, NORTH), (10.5, SOUTH)):
        for y in range(6, 15):
            for x in range(16):
                r = math.hypot(x - cx, y - 10.2)
                if r > 3.7:
                    continue
                c = pole[2] if x + y < cx + 8.6 else pole[1] if x + y < cx + 13 else pole[0]
                if r > 2.9:
                    c = lerp(c, GLASS[2 if x + y < cx + 10 else 0], .5)
                put(px, x, y, c)
        put(px, int(cx) - 1, 8, (255, 255, 255))
    # The neck, and iron filings standing between the two.
    for x in range(5, 11):
        put(px, x, 5, GLASS[2 if x < 8 else 1])
        put(px, x, 6, GLASS[1 if x < 8 else 0])
    for x in range(6, 10):
        put(px, x, 4, GLASS[3 if x < 8 else 1])
        put(px, x, 2, POLARITE[3 if x < 8 else 2])
        put(px, x, 3, POLARITE[2 if x < 8 else 1])
    for x, y in ((7, 9), (8, 9), (7, 11), (8, 11), (7, 13), (8, 13)):
        put(px, x, y, POLARITE[3 if y == 9 else 2])
    return outline(px, (24, 24, 36))


# ---------------------------------------------------------------- syringes

def syringe(liquid):
    """One shape for all of them (the Empty Syringe's), lying on the diagonal: along runs from the needle, bottom left, to the thumb rest;
    across is 0 on its axis and negative on the lit side. (As generate-item-icons.py draws the ones the Formula uses.)"""
    px = canvas()
    for y in range(16):
        for x in range(16):
            along, across = x - y + 15, x + y - 15
            c = None
            if 1 <= along <= 6:
                c = STEEL[4] if across == 0 else STEEL[2] if across == 1 else None
            elif 7 <= along <= 8:
                c = (STEEL[3], STEEL[2], STEEL[1])[across + 1] if abs(across) <= 1 else None
            elif 9 <= along <= 19 and abs(across) <= 2:
                c = GLASS[3] if across == -2 else GLASS[0] if across == 2 else liquid[across + 1] if along < 17 else STEEL[0] if along < 19 else STEEL[3 - across]
            elif 20 <= along <= 21 and abs(across) <= 3:
                c = STEEL[4] if across < 0 else STEEL[2]
            elif 21 < along < 27 and across in (0, 1):
                c = STEEL[3 - across]
            elif 27 <= along <= 28 and abs(across) <= 2:
                c = STEEL[4] if across < 0 else STEEL[2]
            if c:
                put(px, x, y, c)
    return outline(px, (34, 44, 60))


SYRINGES = {
    "saline": [(222, 242, 250), (158, 208, 232), (104, 158, 196)],
    "healing": [(255, 176, 186), (240, 76, 104), (168, 32, 68)],
    "stamina": [(206, 252, 150), (128, 214, 62), (62, 142, 36)],
    "cooling": [(208, 250, 255), (92, 206, 232), (32, 124, 178)],
    "overcharge": [(255, 214, 255), (228, 96, 246), (140, 34, 186)],
    "practice": [(255, 240, 160), (238, 190, 40), (160, 112, 14)],
    "last_breath": [(255, 255, 255), (226, 222, 206), (152, 142, 120)],
}


# ---------------------------------------------------------------- the rest that is held

def arrow():
    """An arrow with a splinter of Dayglass for a head."""
    px = canvas()
    for i in range(3, 12):
        put(px, i, 15 - i, CORK[2])
        put(px, i, 16 - i, CORK[0])
    for x, y, k in ((1, 11, 3), (2, 11, 3), (1, 12, 2), (2, 12, 3), (3, 12, 2), (2, 13, 2), (3, 13, 3), (4, 13, 2), (3, 14, 1), (4, 14, 2)):
        put(px, x, y, STEEL[k + 1] if k < 4 else STEEL[4])
    for x, y, k in ((14, 1, 3), (13, 1, 3), (13, 2, 3), (14, 2, 2), (12, 2, 3), (12, 3, 2), (13, 3, 2), (11, 3, 2), (11, 4, 1), (12, 4, 1), (11, 2, 2), (13, 4, 1), (10, 4, 1), (12, 5, 0), (11, 5, 0)):
        put(px, x, y, DAYGLASS[k])
    return outline(px, (70, 42, 16))


def rounds():
    """A small steel box of cartridges, their tips lit."""
    px = canvas()
    for i, x in enumerate((3, 6, 9, 12)):
        for y in range(2, 9):
            for dx in (0, 1):
                c = DAYGLASS[3] if y < 4 else DAYGLASS[2 - dx] if y < 6 else BRONZE[3 - dx]
                if y == 2 and dx:
                    continue
                put(px, x - 1 + dx, y, c)
    for y in range(8, 15):
        for x in range(1, 15):
            e = x == 1 or y == 8
            put(px, x, y, STEEL[3] if e else STEEL[1] if x > 12 or y > 12 else STEEL[2])
    for x, y in ((7, 10), (8, 10), (6, 11), (7, 11), (8, 11), (9, 11), (7, 12), (8, 12)):
        put(px, x, y, DAYGLASS[2 if x < 8 else 1])
    return outline(px, (26, 30, 40))


def panel():
    """A sheet of night with a chest's lock showing through one corner of it."""
    px = canvas()
    for y in range(2, 14):
        for x in range(2, 14):
            e = min(x - 2, y - 2, 13 - x, 13 - y)
            sheen = max(0, 1 - abs(x + y - 11) / 2) * .8
            c = lerp(lerp(NIGHTGLASS[0], NIGHTGLASS[1], .4), NIGHTGLASS[2], sheen)
            if e == 0:
                c = NIGHTGLASS[2] if x == 2 or y == 2 else NIGHTGLASS[0]
            put(px, x, y, c)
    # Its far corner is already the wall: stones, where the chest was.
    stone = [(74, 74, 78), (112, 112, 116), (146, 146, 150)]
    for y in range(8, 14):
        for x in range(8, 14):
            if x + y < 19:
                continue
            put(px, x, y, stone[2] if (x + y) % 5 == 0 else stone[0] if y == 11 or (x == 11 and y > 11) or x == 13 or y == 13 else stone[1])
    for x, y in ((4, 11), (11, 4)):
        put(px, x, y, NIGHTGLASS[3])
    return outline(px, (14, 10, 34))


def hammer():
    """A block of Ballast on a girder handle, both faces square: there is no clever end."""
    px = canvas()
    for i in range(1, 10):
        put(px, i, 15 - i, STEEL[3])
        put(px, i + 1, 15 - i, STEEL[1])
    for x, y in ((3, 12), (5, 10), (7, 8)):
        put(px, x, y, STEEL[0])
    # The head lies across the handle: along runs with it, across from face to face.
    for y in range(16):
        for x in range(16):
            along, across = (x + 15 - y) / 2, x - (15 - y)
            if not (7.6 <= along <= 11.8 and abs(across) <= 7):
                continue
            face = abs(across) >= 6
            k = 2 if along < 9 else 1 if along < 10.8 else 0
            c = BALLAST[min(3, k + (1 if face or across < -2 else 0))]
            if abs(across) == 4:
                c = BRONZE[min(3, k + 1)]
            put(px, x, y, c)
    return outline(px, (12, 20, 16))


def flying_arrow():
    """The arrow in the air, vanilla's 32 by 32 sheet: the shaft and its feathers (0, 0, 16 by 5), and the feathers from behind (0, 5)."""
    px = canvas(32, 32)
    for x in range(16):
        for y in range(5):
            c = None
            if y == 2:
                c = CORK[1] if x % 3 else CORK[2]
            if x < 5 and y in (0, 1, 3, 4) and x >= (2 - y if y < 2 else y - 2) - 1:
                c = STEEL[4] if y < 2 else STEEL[2]
            if x >= 12:
                reach = (15 - x) * .9 + .4
                if abs(y - 2) <= reach:
                    c = DAYGLASS[3 if y <= 2 else 2]
            if c:
                put(px, x, y, c)
    for x in range(5):
        for y in range(5, 10):
            if x == 2 or y == 7:
                put(px, x, y, STEEL[4] if (x, y) != (2, 7) else CORK[1])
    return px


# ---------------------------------------------------------------- effects, 18 by 18

def effect(name, rows, key, edge):
    px = canvas(18, 18)
    for y, row in enumerate(rows):
        assert len(row) == 18, (name, y, len(row))
        for x, k in enumerate(row):
            if k != ".":
                put(px, x, y, key[k])
    png(tex / f"mob_effect/{name}.png", outline(px, edge))


def effects():
    ice = SYRINGES["cooling"]
    effect("cooled", [
        "..................", "........aa........", "......a.aa.a......", ".......abba.......", "..a.....bb.....a..", "..aa....bb....aa..", "...ab...bb...ba...",
        "..aabbb.bb.bbbaa..", "......bbccbb......", "......bbccbb......", "..aabbb.bb.bbbaa..", "...ab...bb...ba...", "..aa....bb....aa..", "..a.....bb.....a..",
        ".......abba.......", "......a.aa.a......", "........aa........", ".................."], {"a": ice[0], "b": ice[1], "c": (255, 255, 255)}, (18, 62, 96))
    # A ring of fire's light (events/Ringlight): a small black moon, the ring, and flames standing off it.
    def ring(x, y):
        dx, dy = x - 8.5, y - 8.5
        r = math.hypot(dx, dy)
        flame = 5.2 + 2.6 * max(0, math.sin(math.atan2(dy, dx) * 6 + .5)) ** .8
        return "k" if r <= 2.3 else "w" if r <= 3.9 else "g" if r <= 4.8 else "o" if r <= 5.6 else "r" if r <= flame else "."
    effect("ringlit", ["".join(ring(x, y) for x in range(18)) for y in range(18)],
           {"r": (226, 74, 18), "o": (255, 140, 40), "g": (255, 200, 92), "w": (255, 246, 214), "k": (22, 12, 16)}, (66, 18, 8))
    lore = SYRINGES["practice"]
    effect("practised", [
        "..................", "........ac........", ".......abbc.......", "......abbbbc......", ".....abbbbbbc.....", "....abbbccbbbc....", "...abbbc..abbbc...",
        "...abbc....abbc...", "...abc.ac...abc...", ".......abbc.......", "......abbbbc......", ".....abbbbbbc.....", "....abbbccbbbc....", "...abbbc..abbbc...",
        "...abbc....abbc...", "...abc......abc...", "..................", ".................."], {"a": lore[0], "b": lore[1], "c": lore[2]}, (78, 52, 8))
    red = SYRINGES["healing"]
    effect("last_breath", [
        "..................", "..................", "...aaa......ccc...", "..aaaab....ccccc..", ".aaaabbb..ccccccc.", ".aaabbbb.ccccccdd.", ".aabbbbb..cccccdd.",
        ".abbbbbbb.ccccddd.", ".bbbbbbb.cccccddd.", "..bbbbb..cccdddd..", "...bbbbb..cdddd...", "....bbb..cdddd....", ".....bbb..ddd.....", "......b..ddd......",
        ".......b..d.......", "........d.........", "..................", ".................."], {"a": red[0], "b": red[1], "c": (214, 208, 190), "d": (150, 142, 122)}, (54, 14, 26))
    grey = [(206, 212, 224), (138, 147, 166), (84, 92, 112)]
    effect("winded", [
        "..................", "....aaaaaaaaaa....", "....bbbbbbbbbb....", ".....a......b.....", ".....aa....bb.....", "......acccbb......", ".......accb.......",
        "........cb........", "........c.........", ".......ab.........", "......a.cb........", ".....a..c.b.......", ".....a.cc..b......", ".....acccccb......",
        "....aaaaaaaaaa....", "....bbbbbbbbbb....", "..................", ".................."], {"a": grey[0], "b": grey[1], "c": grey[2]}, (34, 38, 52))


# ---------------------------------------------------------------- the Launch Pad

def pad():
    """The deck from above, pointing up the picture: a red rail and a blue one, coils under a grating between them, and three chevrons that light in turn."""
    def deck(step):
        rng = random.Random(7)
        px = canvas()
        for y in range(16):
            for x in range(16):
                c = lerp(POLARITE[0], POLARITE[1], .35 + .3 * rng.random())
                if y % 4 == 3:
                    c = POLARITE[0]
                if x in (0, 15) or y in (0, 15):
                    c = POLARITE[2] if x == 0 or y == 0 else POLARITE[0]
                put(px, x, y, c)
        for i, foot in enumerate((13, 9, 5)):
            lit = step is not None and step % 3 == i
            for d in range(4):
                for x in (7 - d, 8 + d):
                    for h in (0, 1):
                        c = DAYGLASS[3 if lit else 1] if step is not None else STEEL[2]
                        put(px, x, foot - 3 + d + h, c if h == 0 else lerp(c, (0, 0, 0), .35))
        return px
    frames = []
    for s in range(3):
        frames += deck(s)
    png(tex / "block/launch_pad.png", frames)
    (tex / "block/launch_pad.png.mcmeta").write_text('{\n  "animation": {\n    "frametime": 4\n  }\n}\n', encoding="utf-8", newline="\n")
    png(tex / "block/launch_pad_off.png", deck(None))
    # The rails: the left half of the picture is the red pole's, the right half the blue's; and the deck's edge below them.
    px = canvas()
    for y in range(16):
        for x in range(16):
            pole = NORTH if x < 8 else SOUTH
            i = x % 8
            c = pole[2] if i == 0 else pole[1] if i < 5 else pole[0]
            if y % 4 == 0:
                c = BRONZE[3 - min(2, i // 2)]
            put(px, x, y, c)
    png(tex / "block/launch_pad_rails.png", px)
    px = canvas()
    for y in range(16):
        for x in range(16):
            put(px, x, y, POLARITE[2] if y % 4 == 0 else POLARITE[0] if y % 4 == 3 or x % 8 == 7 else POLARITE[1])
    png(tex / "block/launch_pad_side.png", px)

    def face(texture, uv, cull=None):
        f = {"uv": uv, "texture": texture}
        if cull:
            f["cullface"] = cull
        return f

    for name, top in (("launch_pad", "launch_pad"), ("launch_pad_off", "launch_pad_off")):
        elements = [{"from": [0, 0, 0], "to": [16, 1.5, 16], "faces": {
            "up": face("#top", [0, 0, 16, 16]), "down": face("#side", [0, 0, 16, 16], "down"),
            **{d: face("#side", [0, 0, 16, 1.5], d) for d in ("north", "south", "west", "east")}}}]
        for x0, u in ((1, 0), (13, 8)):
            elements.append({"from": [x0, 1.5, 0], "to": [x0 + 2, 3, 16], "faces": {
                "up": face("#rails", [u, 0, u + 8, 16]), "north": face("#rails", [u, 1, u + 8, 3], "north"), "south": face("#rails", [u, 1, u + 8, 3], "south"),
                "west": {**face("#rails", [u, 0, u + 2, 16]), "rotation": 90}, "east": {**face("#rails", [u + 4, 0, u + 6, 16]), "rotation": 90}}})
        # The coils the rails are wound from, one at each end.
        for z in (2, 11):
            elements.append({"from": [.5, 1.2, z], "to": [3.5, 3.4, z + 3], "faces": {d: face("#coil", [2, 4, 6, 7]) for d in ("up", "north", "south", "west", "east")}})
            elements.append({"from": [12.5, 1.2, z], "to": [15.5, 3.4, z + 3], "faces": {d: face("#coil", [10, 4, 14, 7]) for d in ("up", "north", "south", "west", "east")}})
        if name == "launch_pad":
            glow = {"from": [4, 1.5, 0], "to": [12, 1.52, 16], "shade": False, "neoforge_data": {"block_light": 12, "sky_light": 12}, "faces": {"up": face("#top", [4, 0, 12, 16])}}
            elements.append(glow)
        model = {"parent": "minecraft:block/block", "textures": {"particle": MOD + "block/launch_pad_side", "top": MOD + "block/" + top, "side": MOD + "block/launch_pad_side",
                                                                 "rails": MOD + "block/launch_pad_rails", "coil": MOD + "block/launch_pad_coil"}, "elements": elements}
        (models / f"block/{name}.json").write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8", newline="\n")
    # Copper wound round each rail, red showing one side of it and blue the other.
    px = canvas()
    for y in range(16):
        for x in range(16):
            c = BRONZE[3 if (x + y) % 3 == 0 else 2 if (x + y) % 3 == 1 else 0]
            put(px, x, y, c)
    png(tex / "block/launch_pad_coil.png", px)


def main():
    for name, draw in (("dayglass_flask", dayglass_flask), ("nightglass_flask", nightglass_flask), ("ballast_flask", ballast_flask), ("polarite_flask", polarite_flask),
                       ("dayglass_arrow", arrow), ("dayglass_rounds", rounds), ("nightglass_panel", panel), ("ballast_hammer", hammer)):
        png(tex / f"item/{name}.png", draw())
    for name, liquid in SYRINGES.items():
        png(tex / f"item/{name}_syringe.png", syringe(liquid))
    png(tex / "entity/projectiles/dayglass_arrow.png", flying_arrow())
    effects()
    pad()
    if len(sys.argv) > 1:
        from PIL import Image, ImageDraw
        cols, size = 8, 176
        out = Image.new("RGB", (cols * size, -(-len(ores.sheet) // cols) * (size + 16)), (120, 120, 124))
        draw = ImageDraw.Draw(out)
        for i, (name, p) in enumerate(ores.sheet):
            p = p[:len(p[0])]
            im = Image.new("RGBA", (len(p[0]), len(p)))
            im.putdata([tuple(max(0, min(255, int(round(c)))) for c in q) for row in p for q in row])
            im = im.resize((160, 160), Image.NEAREST)
            x, y = i % cols * size + 8, i // cols * (size + 16) + 4
            out.paste(im, (x, y), im)
            draw.text((x, y + 162), name, fill=(255, 255, 255))
        out.save(sys.argv[1])


if __name__ == "__main__":
    main()
