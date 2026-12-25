"""Draws the item icons redrawn to 2.0's look (December 2026): vials, syringes, plates, metals, coils, both protective
suits, the relics, two records and the four kinds of ammunition.

    python3 tools/generate-item-icons.py [--sheet out.png]

One look for all of them, the one Aerolite and the Field Coil set: a dark outline in the item's own hue, four or five tones
from a light at the top left, one glint, and a shape no other item has, so each reads at a glance in a full chest.
`--sheet` also writes them all enlarged on the inventory's grey, to look at.

Every picture is a grid of characters, one per pixel ('.' is clear), and a key of colours for them. The few that turn or
lie on the diagonal (syringes, scanner, cuffs, skein, records) are worked out from their shape instead. It writes pictures
only: names, models and recipes are elsewhere.
"""
import math
import sys
from pathlib import Path

from PIL import Image

ITEMS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/heroesevolved/textures/item"
DRAWN = {}

# Ramps, dark to light.
GLASS = {"o": (34, 52, 70), "G": (104, 146, 166), "g": (170, 208, 220), "w": (244, 253, 255)}
STEEL = [(38, 42, 52), (74, 82, 96), (120, 130, 146), (172, 182, 196), (228, 234, 242)]
LEAD = [(30, 32, 48), (62, 68, 92), (96, 106, 134), (140, 152, 180), (190, 202, 224)]
COPPER = [(74, 34, 26), (128, 62, 42), (184, 98, 62), (228, 142, 96), (255, 200, 158)]
GOLD = [(72, 44, 14), (140, 92, 26), (202, 146, 44), (240, 196, 84), (255, 240, 176)]
TEAL = [(12, 44, 54), (28, 92, 100), (52, 158, 158), (104, 226, 210), (206, 255, 244)]
VIOLET = [(34, 20, 62), (70, 44, 128), (118, 80, 196), (170, 132, 240), (232, 214, 255)]
SLATE = [(20, 24, 32), (36, 44, 56), (56, 66, 80), (84, 96, 112), (128, 142, 158)]


def art(name, rows, key):
    """A picture from its grid. Every row is checked, so a slip in one shows here and not in game."""
    assert len(rows) == 16, (name, "rows", len(rows))
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        assert len(row) == 16, (name, "row", y, len(row), row)
        for x, k in enumerate(row):
            if k != ".":
                c = key[k]
                img.putpixel((x, y), (*c, 255) if len(c) == 3 else c)
    DRAWN[name] = img
    return img


def shape(name, colour_at, outline):
    """A picture worked out pixel by pixel, then drawn round with its outline."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    filled = {}
    for y in range(16):
        for x in range(16):
            c = colour_at(x, y)
            if c is not None:
                filled[x, y] = c
    for (x, y), c in filled.items():
        img.putpixel((x, y), (*c, 255))
        for nx, ny in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)):
            if (nx, ny) not in filled and 0 <= nx < 16 and 0 <= ny < 16:
                img.putpixel((nx, ny), (*outline, 255))
    DRAWN[name] = img
    return img


def bare(img, inside):
    """The picture without the outline `shape` drew round it: for one that draws its own rim."""
    out = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            if inside(x, y):
                out.putpixel((x, y), img.getpixel((x, y)))
    return out


def ramp(letters, colours):
    return dict(zip(letters, colours))


# ---------------------------------------------------------------- the laboratory

def vials():
    label = {"L": (246, 246, 240), "l": (200, 204, 206)}
    art("buffered_saline", [
        "................",
        ".....oooooo.....",
        ".....oBBbdo.....",
        ".....oBbddo.....",
        "......oggo......",
        "....oowggGoo....",
        "...owggggggGo...",
        "...owssssssSo...",
        "...oLLLLLLLlo...",
        "...oLLLcLLLlo...",
        "...oLLcccLLlo...",
        "...oLLcccLLlo...",
        "...oLLLLLLLlo...",
        "...owssssSSSo...",
        "....oooooooo....",
        "................",
    ], {**GLASS, **label, "B": (120, 176, 240), "b": (66, 122, 206), "d": (38, 76, 150), "s": (150, 210, 238), "S": (96, 160, 204), "c": (66, 132, 214)})
    art("isolated_catalyst", [
        ".......oo.......",
        "......owgo......",
        "......owGo......",
        "......owGo......",
        ".....oooooo.....",
        ".....oFfedo.....",
        "....oooooooo....",
        "...owrrrrrRRo...",
        "..owrrTrrrrRDo..",
        "..owrTtqrrRRDo..",
        "..orrrtqrTRRDo..",
        "..orrrrrTtqRDo..",
        "..oRrrrrrqRDDo..",
        "...oRrrrRRDDo...",
        "....oooooooo....",
        "................",
    ], {**GLASS, "o": (48, 14, 28), "F": STEEL[4], "f": STEEL[3], "e": STEEL[2], "d": STEEL[1],
        "r": (222, 44, 58), "R": (168, 22, 44), "D": (112, 12, 34), "T": TEAL[4], "t": TEAL[3], "q": TEAL[2]})
    art("unstable_compound", [
        ".........T......",
        "......T.....t...",
        ".....oooooo.....",
        ".....owwgGo.....",
        "......owGo......",
        "......owGo......",
        "......owGo......",
        ".....owggGo.....",
        "....owTtTtqo....",
        "....ottttTqo....",
        "...owtTttttqo...",
        "..owtttttTtqqo..",
        "..otttTtttqqdo..",
        "..oqtttttqqddo..",
        "...oooooooooo...",
        "................",
    ], {**GLASS, "o": TEAL[0], "T": TEAL[4], "t": TEAL[3], "q": TEAL[2], "d": TEAL[1]})
    art("formula_vial", [
        ".....oooooo.....",
        ".....oFfedo.....",
        ".....oFeedo.....",
        "....oooooooo....",
        "....oHaaaaBo....",
        "....oHaaaaBo....",
        "....oaHaaBDo....",
        "....oaaHBaDo....",
        "....oaaBHaDo....",
        "....oaBaaHDo....",
        "....oBaaaaHo....",
        "....oBaaaDHo....",
        "....oooooooo....",
        "....oFfeeddo....",
        ".....oooooo.....",
        "................",
    ], {**GLASS, "o": (70, 38, 14), "F": STEEL[4], "f": STEEL[3], "e": STEEL[2], "d": STEEL[1],
        "a": (244, 160, 32), "H": (255, 255, 236), "B": (255, 226, 120), "D": (206, 118, 22)})
    # The strain and its cure: one jar, so a player who has seen the one knows the other.
    art("shanti_strain", [
        "................",
        "......oooo......",
        ".....oKkkoo.....",
        ".....oKkkoo.....",
        "....ooKkkooo....",
        "...owgKkgggGo...",
        "..owvvokvvvvVo..",
        "..owvvvovvevVo..",
        "..ovvevvvvvVVo..",
        "..ovvvEvvvvVDo..",
        "..oVvvvvvEeVDo..",
        "..oVVevvvvVVDo..",
        "...oVVVvVVDDo...",
        "....oooooooo....",
        "................",
        "................",
    ], {**GLASS, "o": (20, 12, 28), "K": (92, 80, 104), "k": (48, 38, 58), "v": (104, 58, 128), "V": (72, 36, 96), "D": (48, 22, 68),
        "e": (150, 190, 70), "E": (214, 246, 122)})
    art("shanti_cure", [
        "................",
        "......oooo......",
        ".....oFfedo.....",
        ".....oFfedo.....",
        "....oooooooo....",
        "...owggggggGo...",
        "..owaaaaaaaAAo..",
        "..oLLLLccLLLlo..",
        "..oLLLccccLLlo..",
        "..oLLLccccLLlo..",
        "..oLLLLccLLLlo..",
        "..oaaaaaaaAAAo..",
        "...oAaaaAAAAo...",
        "....oooooooo....",
        "................",
        "................",
    ], {**GLASS, **label, "o": (22, 58, 42), "F": STEEL[4], "f": STEEL[3], "e": STEEL[2], "d": STEEL[1],
        "a": (164, 232, 164), "A": (104, 188, 122), "c": (44, 158, 82)})


def syringe(name, liquid):
    """Along runs from the needle (bottom left, 0) to the thumb rest (top right, 30); across is 0 on the axis and negative on
    the lit side. Loaded, the plunger is drawn back; empty, it is pushed most of the way home."""
    seal, rest = (17, 27) if liquid else (12, 25)

    def at(x, y):
        along, across = x - y + 15, x + y - 15
        if along <= 6:
            return (STEEL[4] if across == 0 else STEEL[2] if across == 1 else None) if along >= 1 else None
        if along <= 8:
            return (STEEL[3], STEEL[2], STEEL[1])[across + 1] if abs(across) <= 1 else None
        if along <= 19 and abs(across) <= 2:
            if across == -2:
                return GLASS["w"]
            if across == 2:
                return GLASS["G"]
            if along < seal:
                return liquid[across + 1] if liquid else (206, 230, 238) if across < 1 else GLASS["g"]
            return SLATE[1] if along < seal + 2 else STEEL[3 - across]
        if along in (20, 21) and abs(across) <= 3:
            return STEEL[4] if across < 0 else STEEL[2]
        if 21 < along < rest and across in (0, 1):
            return STEEL[3 - across]
        if along in (rest, rest + 1) and abs(across) <= 2:
            return STEEL[4] if across < 0 else STEEL[2]
        return None

    shape(name, at, (34, 44, 60))


def syringes():
    syringe("empty_syringe", None)
    syringe("regenerative_blood_sample", [(240, 84, 92), (204, 28, 48), (134, 12, 36)])
    syringe("formula_syringe", [(255, 238, 160), (255, 190, 56), (208, 124, 24)])


# ---------------------------------------------------------------- materials

def materials():
    plate = [
        "................",
        "....oooooooo....",
        "...oWWWWLLLlo...",
        "..oWWLLLLxLllo..",
        ".oWWLLLLxxLllmo.",
        ".oWLLLLxxLlllmo.",
        ".oWLLLxxLllllmo.",
        ".oWLLxxLllllmmo.",
        ".oWLxxLllllmmmo.",
        ".oLLxLllllmxmmo.",
        ".oLLLllllmxmmdo.",
        ".oLlllllmmmmddo.",
        "..ommmmmmmmddo..",
        "..oeeeeeeeeeEo..",
        "...oooooooooo...",
        "................",
    ]
    # Fired: glazed white, a long glint across it, on a dark backing. Unfired: the same plate in raw clay, thumbed and matte.
    art("ceramic_plate", [r.replace("x", "W") for r in plate], {"o": (44, 42, 58), "W": (255, 255, 255), "L": (232, 232, 228), "l": (212, 214, 216),
        "m": (186, 192, 200), "d": (150, 156, 172), "e": (84, 86, 104), "E": (58, 60, 78)})
    clay = [list(r.replace("x", "m").replace("W", "l")) for r in plate]
    for x, y, k in ((5, 5, "t"), (6, 5, "t"), (5, 6, "t"), (10, 9, "t"), (11, 9, "t"), (10, 10, "t"), (8, 4, "c"), (8, 5, "c"), (9, 6, "c"), (5, 9, "L"), (6, 6, "W"), (11, 10, "W")):
        clay[y][x] = k
    art("unfired_ceramic_plate", ["".join(r) for r in clay], {"o": (62, 42, 38), "W": (222, 200, 176), "L": (204, 178, 152), "l": (192, 164, 138),
        "m": (166, 136, 114), "d": (138, 108, 92), "e": (120, 90, 78), "E": (96, 70, 62), "t": (148, 118, 98), "c": (112, 84, 74)})

    art("respirator_filter", [
        "................",
        "....oooooooo....",
        "..ooFFfffffeoo..",
        ".oFfhfhfhfhffeo.",
        ".oFhfhfhfhfhfeo.",
        ".oFfhfhfhfhffeo.",
        ".oooffffffeeooo.",
        ".oLkkoooooookKo.",
        ".oLkkkkkkkkkKKo.",
        ".oYyyyyyyyyynno.",
        ".oYyyyyyyyyynno.",
        ".oLkkkkkkkkkKKo.",
        "..ookkkkkkKKoo..",
        "....oooooooo....",
        ".....oFfeeo.....",
        ".....oooooo.....",
    ], {"o": (18, 20, 28), "F": STEEL[4], "f": STEEL[3], "e": STEEL[2], "h": SLATE[1], "L": SLATE[4], "k": SLATE[2], "K": SLATE[1],
        "Y": (255, 226, 112), "y": (238, 184, 44), "n": (186, 126, 26)})

    art("helix_plate", [
        "................",
        "................",
        ".........ooooo..",
        "......oooWWWTTo.",
        "...oooWWWttttqo.",
        ".ooWWWtttHtttqo.",
        "oWWttttHHHttqqo.",
        "oWttttHHtHHtqdo.",
        "oTtHttHttHHtqdo.",
        "oTtHHHttttttqdo.",
        "oTttHttttqqqqdo.",
        "oqqqqqqqqqddddo.",
        "oddddddddddooo..",
        ".oddddddooo.....",
        "..oooooo........",
        "................",
    ], {"o": (8, 26, 34), "W": (190, 244, 232), "T": (124, 200, 190), "t": (70, 142, 140), "q": (42, 100, 104), "d": (22, 62, 70), "H": (190, 255, 240)})

    coil = [
        ".......oo.......",
        "......oWTo......",
        ".....oWTtqo.....",
        ".....oTtqvo.....",
        "...oooooooooo...",
        "...oFffeeeddo...",
        "...oooooooooo...",
        "..oHHccccccbBo..",
        "...oWTttttqvo...",
        "..oHHccccccbBo..",
        "...oWTttttqvo...",
        "..oHHccccccbBo..",
        "...oooooooooo...",
        "...oFffeeeddo...",
        "...oooooooooo...",
        "................",
    ]
    iron = {"F": STEEL[4], "f": STEEL[3], "e": STEEL[2], "d": STEEL[1]}
    art("helix_coil", coil, {**iron, "o": (26, 22, 36), "W": TEAL[4], "T": TEAL[4], "t": TEAL[3], "q": TEAL[2], "v": VIOLET[2],
        "H": COPPER[4], "c": COPPER[3], "b": COPPER[2], "B": COPPER[1]})
    hot = [list(r) for r in coil]
    for x, y in ((3, 1), (12, 0), (1, 3), (14, 4), (14, 13), (1, 12)):
        hot[y][x] = "s"
    for x, y in ((4, 2), (11, 1), (13, 3)):
        hot[y][x] = "S"
    art("overcharged_coil", ["".join(r) for r in hot], {**iron, "o": (58, 30, 12), "W": (255, 255, 250), "T": (255, 252, 226), "t": (255, 236, 160), "q": (255, 204, 96),
        "v": (244, 160, 60), "H": GOLD[3], "c": GOLD[2], "b": GOLD[1], "B": (104, 64, 18), "s": (255, 236, 160), "S": (255, 255, 246)})

    art("lead_ingot", [
        "................",
        "................",
        "................",
        "................",
        "......ooooooo...",
        "....ooWWLLLLLo..",
        "..ooWWLLsLLLllo.",
        ".oWWLLLsLLLllmo.",
        ".oLLLLLLllllmdo.",
        ".ollllllllmmddo.",
        ".ommmmmmmmdddo..",
        ".ommmmmdddddo...",
        "..odddddoooo....",
        "...ooooo........",
        "................",
        "................",
    ], {"o": LEAD[0], "W": (222, 230, 246), "L": LEAD[4], "l": LEAD[3], "m": LEAD[2], "d": LEAD[1], "s": LEAD[2]})

    # Galena breaks into cubes, so raw lead is three of them grown together.
    cube = ["...LL...", ".LLWLLL.", "LLLLLLLL", "mlLLLLLd", "mmmlLddd", "mmmmdddd", "mmmmdddd", ".mmmddd.", "...md..."]
    tones = {"W": (238, 244, 255), "L": LEAD[4], "l": LEAD[3], "m": LEAD[2], "d": LEAD[1]}
    lump = {}
    for ox, oy in ((5, 1), (1, 5), (7, 6)):
        for y, row in enumerate(cube):
            for x, k in enumerate(row):
                if k != ".":
                    near = x in (0, 7) or y == 8 or (y == 7 and x in (1, 6))
                    lump[ox + x, oy + y] = LEAD[0] if near and (ox, oy) != (5, 1) and k in "md" and y > 6 else tones[k]
        for x in range(8):  # a crevice where one cube grows out of the next
            top = next(y for y in range(9) if cube[y][x] != ".")
            if (ox + x, oy + top - 1) in lump:
                lump[ox + x, oy + top - 1] = LEAD[1]
    shape("raw_lead", lambda x, y: lump.get((x, y)), LEAD[0])

    # Aramid: a skein of yellow yarn, pinched in the middle by its paper band.
    turn = math.radians(-38)
    yarn = [(108, 62, 16), (176, 112, 24), (222, 160, 40), (248, 204, 84), (255, 240, 170)]

    def skein(x, y):
        dx, dy = x - 7.5, y - 7.5
        u, v = dx * math.cos(turn) + dy * math.sin(turn), -dx * math.sin(turn) + dy * math.cos(turn)
        if abs(u) >= 7.4:
            return None
        half = 4.1 * (1 - (abs(u) / 7.4) ** 2.6) ** .5 * (1 - .24 * math.exp(-(u / 1.7) ** 2))
        if abs(v) > half:
            return None
        if abs(u) < 1.25:
            return (72, 78, 96) if v < -1.2 else (48, 52, 68) if v < 1.6 else (32, 34, 48)
        strand = (v * 1.15 + u * .55) % 2
        light = 3.2 - 1.9 * (v + half) / (2 * half) * 1.25 + (.9 if strand < 1 else -.5)
        return yarn[max(0, min(4, round(light)))]

    shape("aramid_fiber", skein, (70, 38, 14))


# ---------------------------------------------------------------- what is worn

def suits():
    rad = {"o": (40, 26, 10), "Y": (255, 232, 118), "y": (240, 192, 50), "n": (196, 142, 30), "N": (150, 100, 24),
           "L": (92, 94, 108), "k": (52, 52, 64), "K": (32, 32, 42), "t": (232, 238, 246), "T": (156, 164, 180), "g": (190, 198, 212), "G": (112, 120, 138),
           "v": (232, 138, 40), "V": (255, 196, 92), "w": (255, 246, 208), "a": (170, 78, 22)}
    art("radiation_hood", [
        "....oooooooo....",
        "...oYYyyyyyno...",
        "..oYYyyyyyynno..",
        "..oYyyyyyyynno..",
        "..oLkkkkkkkkKo..",
        "..okVwwVvvvaKo..",
        "..okVwVvvvaaKo..",
        "..okVvvvvaaaKo..",
        "..onLkkkkkkKNo..",
        ".ooookkggkkoooo.",
        "ogGoLkgGGgkKogGo",
        "ogGookgGGgkoogGo",
        ".oo.ooLkkKoo.oo.",
        "....oyoooono....",
        ".....oooooo.....",
        "................",
    ], rad)
    art("radiation_coat", [
        "...ooo....ooo...",
        ".ooYYyoooonyyoo.",
        "oYYykyyyyyykyyno",
        "oYyyykyyyykyynno",
        "oYyyyykyykyyynno",
        "oyynoyykkyynoyno",
        "otToYyygGyynotTo",
        "okKoYykkkkynokKo",
        "okKoykyyyyknokKo",
        ".oo.okkggkKo.oo.",
        "....oyyyynno....",
        "....oYyyynno....",
        "....oYyyynNo....",
        "....oyynnnNo....",
        "....oooooooo....",
        "................",
    ], rad)
    art("radiation_trousers", [
        "................",
        "..oooooooooooo..",
        "..oLkkkgGkkkKo..",
        "..oYYyyyyyynno..",
        "..oYyyyyyyynno..",
        "..oYyyynnyynno..",
        "..oYynooooynNo..",
        "..oYyno..oynNo..",
        "..oLkKo..oLkKo..",
        "..okKKo..okKKo..",
        "..oYyno..oynNo..",
        "..oYyno..oynNo..",
        "..otTTo..otTTo..",
        "..okKKo..okKKo..",
        "..ooooo..ooooo..",
        "................",
    ], rad)
    art("radiation_boots", [
        "................",
        "................",
        "................",
        "..ooooo..ooooo..",
        "..otTTo..otTTo..",
        "..oLkKo..oLkKo..",
        "..oLkKo..oLkKo..",
        "..oLkKo..oLkKo..",
        "..oLkKo..oLkKo..",
        ".ooLkKo..oLkKoo.",
        "oLLkkKo..oLkkkKo",
        "oLkkkKo..oLkkkKo",
        "oYyyyno..oYyyyno",
        "okokoko..okokoko",
        ".ooooo....ooooo.",
        "................",
    ], rad)

    # The velocity suit is two pictures: 1 to 5 is the dye's own layer in grey, everything else the undyed one over it.
    dye = ramp("12345", [(112, 112, 112), (150, 150, 150), (190, 190, 190), (222, 222, 222), (250, 250, 250)])
    trim = {"o": (24, 22, 34), "W": (255, 255, 255), "w": (226, 230, 240), "x": (172, 180, 198), "X": (120, 128, 150),
            "c": (62, 64, 80), "C": (40, 42, 54), "e": (150, 232, 255), "E": (236, 253, 255)}
    looks = {
        "velocity_cowl": [
            "................",
            ".....oooooo.....",
            "...oo544433oo...",
            ".ooo44443333ooo.",
            ".oWo44433332oxo.",
            ".oWwo433332owXo.",
            ".oWwo433332oxXo.",
            "..oweEe43eEeXo..",
            "..oo4eeo2eeooo..",
            "...o44332222o...",
            "...o43oooo22o...",
            "...o43o..o22o...",
            "...o33o..o22o...",
            "....oo....oo....",
            "................",
            "................",
        ],
        "velocity_suit": [
            "...ooo....ooo...",
            ".ooWWwoooowwxoo.",
            "oWWwwxo43owwxxXo",
            "owwxo4WWwx3oxxXo",
            "o44oW4WWwx3xo32o",
            "o43oWW4Ww3xxo32o",
            "o43oWWw43wxxo32o",
            "occoWWwwxxxXocCo",
            "occooWwwxxXoocCo",
            ".oooo443332oooo.",
            "...oc443332Co...",
            "...oWWwwwxxXo...",
            "...oc443332Co...",
            "...oc433322Co...",
            "...oooooooooo...",
            "................",
        ],
        "velocity_leggings": [
            "................",
            "..oooooooooooo..",
            "..oWWwxexwxxXo..",
            "..o5444433332o..",
            "..o5444333322o..",
            "..oc443oo332Co..",
            "..oc43o..o32Co..",
            "..oWwxo..oWxXo..",
            "..owwxo..owxXo..",
            "..oxxXo..oxxXo..",
            "..oc43o..o32Co..",
            "..oc43o..o32Co..",
            "..oc43o..o32Co..",
            "..oc43o..o32Co..",
            "..ooooo..ooooo..",
            "................",
        ],
        "velocity_boots": [
            "................",
            "................",
            "................",
            "..ooooo..ooooo..",
            "..oWWxo..oWxXo..",
            "..o543o..o432o..",
            "..o543o..o432o..",
            "..oWwxo..oWxXo..",
            "..o543o..o432o..",
            ".oo543o..o432oo.",
            "oWWwwxo..oWwwxXo",
            "oWwwxxo..owwxxXo",
            "oeeeeeo..oeeeeeo",
            "ocCcCco..ocCcCco",
            ".ooooo....ooooo.",
            "................",
        ],
    }
    for name, rows in looks.items():
        art(name, ["".join(k if k in dye else "." for k in r) for r in rows], dye)
        art(name + "_overlay", ["".join(k if k in trim else "." for k in r) for r in rows], trim)


# ---------------------------------------------------------------- tools

def tools():
    def ring(cx, cy, x, y):
        d = math.hypot(x - cx, y - cy)
        if not 1.9 <= d < 3.75:
            return None
        light = -((x - cx) + (y - cy)) / d
        return STEEL[4] if light > 1.05 else STEEL[3] if light > .2 else STEEL[2] if light > -.8 else STEEL[1]

    locks = {(6, 8): TEAL[4], (6, 9): TEAL[3], (7, 9): TEAL[2], (9, 6): TEAL[3], (9, 7): TEAL[2], (8, 6): TEAL[4]}
    chain = {(7, 7): STEEL[4], (8, 8): STEEL[2]}

    def cuffs(x, y):
        return locks.get((x, y)) or chain.get((x, y)) or ring(4.5, 10.5, x, y) or ring(10.5, 4.5, x, y)

    shape("dampener_cuffs", cuffs, (24, 28, 40))

    art("dampener_range_upgrade", [
        "................",
        "..oooooooooo....",
        "..oSSSSSSSsoo...",
        "..oSssssssssoo..",
        "..oSsKttttKsdo..",
        "..oSKtKKKKtKdo..",
        "..oStKKTTKKtdo..",
        "..oStKTWTqKtdo..",
        "..oStKTTqqKtdo..",
        "..oStKKqqKKtdo..",
        "..oSKtKKKKtKdo..",
        "..osdKttttKddo..",
        "..oooooooooooo..",
        "...oHcoHcoHco...",
        "...oCboCboCbo...",
        "....oo.oo.oo....",
    ], {"o": SLATE[0], "S": SLATE[4], "s": SLATE[3], "d": SLATE[2], "K": (14, 28, 36), "t": TEAL[2], "T": TEAL[3], "W": (240, 255, 252), "q": TEAL[2],
        "H": COPPER[4], "c": COPPER[3], "C": COPPER[2], "b": COPPER[1]})

    def scanner(x, y):
        along, across = x - y + 15, x + y - 15
        if 2 <= along <= 9 and abs(across) <= 1:  # the grip, wrapped
            return SLATE[(4 if across < 0 else 3 if across == 0 else 2) - (2 if (along // 2) % 2 else 0)]
        if 10 <= along <= 18 and abs(across) <= 3:  # the body and its readout
            if 12 <= along <= 16 and abs(across) <= 1:
                return (255, 246, 214) if (along, across) == (14, 0) else TEAL[4 if across < 0 else 3]
            return LEAD[4 if across <= -2 else 2 if across >= 2 else 3]
        if 19 <= along <= 20 and abs(across) <= 4:
            return TEAL[2]
        if 21 <= along <= 26 and across in (-4, -3, 3, 4):  # the tuning fork
            return TEAL[4] if across in (-4, 3) else TEAL[2]
        if (along, across) in ((24, 0), (25, 1), (25, -1), (26, 0), (25, 0)):
            return (255, 252, 226) if along == 25 else GOLD[3]
        return None

    shape("trace_scanner", scanner, (16, 28, 40))

    art("emp_grenade", [
        ".....oooo.......",
        "....oFfedoooo...",
        "....oFfedo..Fo..",
        "...oooooooo.Fo..",
        "..oLLkkkkKKofo..",
        "..oLkkkkkkKKo...",
        "..oHcbHcbHcbo...",
        "..oCbCCbCCbCo...",
        "..oBBWWBBBqqo...",
        "..oBWWBBBqqqo...",
        "..oHcbHcbHcbo...",
        "..oCbCCbCCbCo...",
        "..oLkkkkkkKKo...",
        "..oLkkkkkKKKo...",
        "...ooooooooo....",
        "................",
    ], {"o": (14, 16, 26), "F": STEEL[4], "f": STEEL[3], "e": STEEL[2], "d": STEEL[1], "L": SLATE[4], "k": SLATE[2], "K": SLATE[1],
        "H": COPPER[4], "c": COPPER[3], "b": COPPER[2], "C": COPPER[1], "B": (92, 172, 255), "W": (232, 248, 255), "q": (44, 104, 214)})


# ---------------------------------------------------------------- relics and records

def relics():
    art("breach_seed", [
        ".......oo.......",
        "......oPpo......",
        ".....oPptpo.....",
        "....oPppWtdo....",
        "...oPpptWqddo...",
        "...oPpqWtddDo...",
        "..oPpptWqdddDo..",
        "..oPppqWWtddDo..",
        "..opppdqtWtdDo..",
        "..oppdddtWqdDo..",
        "...opddqWtdDo...",
        "...opddtWqdDo...",
        "....odddWtDo....",
        ".....oodtoo.....",
        "......oqto......",
        ".......oo.......",
    ], {"o": (16, 10, 30), "P": (156, 128, 200), "p": (98, 72, 148), "d": (60, 40, 100), "D": (38, 24, 70), "W": (246, 255, 252), "t": TEAL[3], "q": TEAL[2]})
    art("anchor_of_return", [
        "......oooo......",
        ".....oHGGgo.....",
        ".....oGoogo.....",
        ".....oGggbo.....",
        "......oGgo......",
        "...ooooGgoooo...",
        "...oHGGGggggo...",
        "...ooooGgoooo...",
        ".oo...oGgo...oo.",
        "oWTo..oGgo..oTto",
        "oTtoo.oGgo.ootqo",
        "oTttoooGgoootqqo",
        ".oTtttTGgtttqqo.",
        "..ooTttttqqqoo..",
        "....oooooooo....",
        "................",
    ], {"o": (30, 26, 52), "H": GOLD[4], "G": GOLD[3], "g": GOLD[2], "b": GOLD[1], "W": (244, 255, 255), "T": (176, 238, 255), "t": (112, 200, 240), "q": (70, 138, 206)})
    art("fractured_star", [
        ".......oo.......",
        "......oWWo......",
        "......oWwo......",
        ".....oWWwmo.....",
        ".....oWwkmo.....",
        "..oooWWktkmooo..",
        ".oWWWWktTkwwmmo.",
        "oWWWwwktTTkwmmmo",
        ".owwwwwkTTtkmmo.",
        "..ooowkktTkmoo..",
        ".....owmktko....",
        ".....owwmko.oo..",
        "......owmo.owmo.",
        "......owmo.ommo.",
        ".......oo...oo..",
        "................",
    ], {"o": (30, 44, 62), "W": (255, 255, 255), "w": (206, 240, 236), "m": (138, 190, 200), "k": (26, 34, 52), "t": TEAL[2], "T": (150, 255, 232)})

    # A crystal too tall for the gold that holds it.
    art("inheritance_core", [
        ".......oo.......",
        "......oHho......",
        ".....oHhvvo.....",
        "...ooHhhvvdoo...",
        "..oYoHhWvvdogo..",
        "..oYoHWWvvdogo..",
        ".oYYoHhWvvdoggo.",
        ".oYgoHhhvvdoggo.",
        ".oYgohhvvddogbo.",
        ".oggohhvvddobbo.",
        "..ogohvvvddobo..",
        "..oggovvddobbo..",
        "...oggovdobbo...",
        "....oogdDboo....",
        "......oDDo......",
        ".......oo.......",
    ], {"o": (30, 14, 46), "H": (232, 214, 255), "h": VIOLET[3], "v": VIOLET[2], "d": (88, 54, 164), "D": VIOLET[1], "W": (255, 252, 255),
        "Y": GOLD[4], "g": GOLD[3], "b": GOLD[1]})

    # The Worldline Sigil: a line of light that comes up, meets its moment and goes two ways, in a frame of gold.
    line = {(7, 12): 2, (7, 11): 3, (7, 10): 3, (6, 6): 4, (5, 5): 4, (5, 4): 3}
    other = {(8, 12): 1, (8, 11): 2, (8, 10): 2, (9, 6): 3, (10, 5): 3, (10, 4): 2}
    moment = {(7, 7): (255, 255, 240), (8, 7): (255, 246, 206), (7, 8): (255, 236, 170), (8, 8): (246, 208, 110), (7, 9): VIOLET[4], (8, 9): VIOLET[3]}

    def sigil(x, y):
        dx, dy = x - 7.5, y - 7.5
        d = max(abs(dx) + abs(dy) * .55, abs(dy) + abs(dx) * .55)
        if d > 6.7:
            return None
        if (x, y) in moment:
            return moment[x, y]
        if d > 5.2:
            if (x, y) in ((7, 1), (8, 1)):
                return TEAL[4 if x == 7 else 3]
            return GOLD[4 if dx + dy < -5 else 3 if dx + dy < 0 else 2 if dx + dy < 5 else 1]
        if (x, y) in line:
            return VIOLET[line[x, y]]
        if (x, y) in other:
            return TEAL[other[x, y] + 1]
        return (20, 16, 44) if d > 3.6 else (34, 26, 66)

    shape("worldline_sigil", sigil, (44, 26, 22))

    def record(name, vinyl, sheen, label, mark):
        def at(x, y):
            dx, dy = x - 7.5, y - 7.5
            d = math.hypot(dx, dy)
            if d > 7.2:
                return None
            if (x, y) in mark:
                return mark[x, y]
            if max(math.hypot(dx - 1, dy), math.hypot(dx + 1, dy), math.hypot(dx, dy - 1), math.hypot(dx, dy + 1)) > 7.2:
                return (12, 12, 20)
            if d < 2.9:
                return label[0] if dx + dy < -1 else label[1] if dx + dy < 2 else label[2]
            if d < 3.4:
                return (16, 16, 24)
            shine = abs(dx - dy) < 2.1  # light lies across a record's grooves in two wedges
            return (sheen if shine else vinyl)[int(d * 2) % 2]

        shape(name, at, (12, 12, 20))
        DRAWN[name] = bare(DRAWN[name], lambda x, y: math.hypot(x - 7.5, y - 7.5) <= 7.2)

    hole = {(7, 7): (18, 18, 28), (8, 8): (18, 18, 28), (7, 8): (18, 18, 28), (8, 7): (18, 18, 28)}
    record("music_disc_containment", [(30, 40, 48), (42, 54, 64)], [(70, 92, 102), (108, 138, 146)], [(206, 255, 244), (104, 226, 210), (52, 158, 158)],
           {**hole, (6, 5): (18, 60, 70), (9, 5): (18, 60, 70), (6, 10): (18, 60, 70), (9, 10): (18, 60, 70)})
    record("music_disc_inheritance", [(40, 30, 62), (54, 42, 80)], [(96, 78, 132), (140, 118, 184)], [(236, 218, 255), (178, 142, 236), (118, 80, 196)],
           {**hole, (5, 9): GOLD[3], (6, 9): GOLD[4], (9, 6): GOLD[3], (10, 6): GOLD[4], (6, 8): GOLD[3], (9, 7): GOLD[3]})


# ---------------------------------------------------------------- ammunition (32 by 32, what TaCZ shows in a slot)

def turned(name, parts, marks, outline):
    """Something turned on a lathe, standing up: `parts` are (top, bottom, half its width, its ramp), lit down the left. Then
    `marks`, single pixels laid over it."""
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    for top, bottom, half, tones in parts:
        for y in range(top, bottom):
            for x in range(16 - half, 16 + half):
                t = (x - (16 - half) + .5) / (2 * half)
                i = 2 if t < .1 else 4 if t < .28 else 3 if t < .5 else 2 if t < .78 else 1
                if y == top and i < 4:
                    i += 1
                if y == bottom - 1 and i > 0:
                    i -= 1
                img.putpixel((x, y), (*tones[i], 255))
    for (x, y), c in marks.items():
        img.putpixel((x, y), (*c, 255))
    filled = {(x, y) for y in range(32) for x in range(32) if img.getpixel((x, y))[3]}
    for x, y in filled:
        for at in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)):
            if at not in filled and 0 <= at[0] < 32 and 0 <= at[1] < 32:
                img.putpixel(at, (*outline, 255))
    AMMO[name] = img


AMMO = {}


def ammunition():
    ice = [(24, 78, 118), (48, 134, 184), (84, 190, 228), (150, 228, 248), (240, 254, 255)]
    rime = [(96, 150, 176), (150, 200, 218), (198, 232, 242), (228, 246, 252), (255, 255, 255)]
    fuel = [(96, 34, 12), (158, 62, 18), (222, 104, 28), (248, 148, 54), (255, 214, 140)]
    tar = [(14, 14, 20), (28, 30, 38), (46, 48, 60), (70, 74, 90), (122, 128, 146)]
    amber = [(96, 60, 12), (160, 108, 20), (224, 168, 34), (250, 208, 74), (255, 242, 172)]
    hum = [(74, 104, 116), (118, 156, 164), (160, 200, 200), (201, 234, 228), (250, 255, 254)]

    # A pressure flask, furred with frost and hung with ice.
    marks = {}
    for x, depth in ((9, 3), (10, 1), (12, 4), (13, 2), (15, 3), (17, 1), (18, 4), (20, 2), (22, 3)):
        for y in range(depth):
            marks[x, 14 + y] = rime[4 if x < 16 else 2]
    for x, y in ((13, 21), (14, 20), (15, 19), (16, 20), (17, 21), (15, 21), (15, 22), (15, 23), (14, 22), (16, 22), (13, 21), (15, 20)):
        marks[x, y] = (255, 255, 255)
    turned("cryo_cell", [(2, 4, 4, STEEL), (4, 7, 2, STEEL), (7, 9, 5, STEEL), (9, 14, 8, rime), (14, 26, 8, ice), (26, 29, 7, SLATE)], marks, (12, 34, 56))

    # A fuel bottle, a flame on its side.
    marks = {}
    for y, row in enumerate(("...f....", "...ff...", "..fff.f.", "..fFfff.", ".ffFFff.", ".fFWWFf.", ".fFWWFf.", "..fFFf..")):
        for x, k in enumerate(row):
            if k != ".":
                marks[12 + x, 14 + y] = {"f": (120, 30, 12), "F": (255, 206, 80), "W": (255, 252, 226)}[k]
    turned("fuel_cell", [(2, 5, 3, tar), (5, 7, 5, STEEL), (7, 9, 7, fuel), (9, 12, 9, fuel), (12, 13, 9, tar), (13, 24, 9, fuel), (24, 25, 9, tar), (25, 28, 9, fuel), (28, 30, 8, tar)], marks, (44, 16, 8))

    # A stun cartridge: two barbs, and what jumps between them.
    marks = {}
    for x in (11, 20):
        for y in range(3, 10):
            marks[x, y] = STEEL[4]
            marks[x + 1, y] = STEEL[2]
        marks[x, 2] = (255, 255, 255)
    for x, y in ((13, 5), (14, 4), (15, 6), (16, 5), (17, 7), (18, 5), (19, 6), (14, 5), (17, 6)):
        marks[x, y] = (190, 236, 255) if (x + y) % 2 else (110, 190, 255)
    for x in range(8, 24):
        marks[x, 17] = tar[1]
        marks[x, 23] = tar[1]
    for i, y in enumerate((18, 19, 20, 21, 22)):
        marks[(17, 16, 17, 15, 14)[i], y] = tar[0]
        marks[(16, 15, 16, 14, 13)[i], y] = tar[0]
    marks[14, 20] = marks[13, 20] = tar[0]
    turned("taser_cartridge", [(10, 13, 7, tar), (13, 27, 8, amber), (27, 30, 8, tar)], marks, (30, 20, 10))

    # A Nullifier's round: slate brass, a shoulder, and a tip of the pale glass no power gets through.
    marks = {(x, 12): hum[4] if x < 16 else hum[2] for x in range(12, 20)}
    turned("dampener_round", [(2, 4, 1, hum), (4, 6, 2, hum), (6, 9, 3, hum), (9, 12, 4, hum), (12, 13, 4, hum), (13, 15, 4, STEEL), (15, 17, 5, SLATE), (17, 26, 6, SLATE), (26, 27, 5, SLATE), (27, 30, 6, STEEL)],
           marks, (14, 20, 28))


def sheet(path, scale=8, columns=9):
    """All of them enlarged. The two halves of a velocity piece are shown together, in the suit's own red."""
    names = [n for n in DRAWN if not n.endswith("_overlay")] + list(AMMO)
    cell = 16 * scale + 16
    out = Image.new("RGB", (columns * cell, -(-len(names) // columns) * cell), (139, 139, 139))
    for i, name in enumerate(names):
        img = DRAWN.get(name) or AMMO[name]
        if name + "_overlay" in DRAWN:
            img = Image.merge("RGBA", [band.point(lambda v, k=k: v * k // 255) for band, k in zip(img.split(), (200, 44, 48, 255))])
            img.alpha_composite(DRAWN[name + "_overlay"])
        big = img.resize((16 * scale, 16 * scale), Image.NEAREST)
        out.paste(big, (i % columns * cell + 8, i // columns * cell + 8), big)
    out.save(path)


if __name__ == "__main__":
    vials()
    syringes()
    materials()
    suits()
    tools()
    relics()
    ammunition()
    for name, img in DRAWN.items():
        img.save(ITEMS / f"{name}.png")
    for name, img in AMMO.items():
        img.save(ITEMS.parent / f"ammo/slot/{name}.png")
    if "--sheet" in sys.argv:
        sheet(sys.argv[sys.argv.index("--sheet") + 1])
    print(f"wrote {len(DRAWN)} item icons and {len(AMMO)} of ammunition")
