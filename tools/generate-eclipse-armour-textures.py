"""Generate the Eclipse armour's textures (Trello #247; standard library only).

Run: py -3 tools/generate-eclipse-armour-textures.py
Output is deterministic, so regenerating does not change committed files.

The worn textures are 128x64, painted box by box with the suit generator's helpers (tools/generate-suit-textures.py):
every detail box of client/EclipseArmourModels is listed here too (OUTER, INNER), and the script stops if the two
disagree or two boxes share texture. Each worn texture has a twin, eclipse_seams_layer_N.png, holding only the seams:
the model draws it again full bright (RenderType.eyes) while the piece holds Corona, so the seams the base texture paints
dark light up white-gold.

Palette:
  Helix Plate   deep teal-black steel 071214..6FB4AA, lit top edge, shadowed foot
  under-layer   the netherite piece underneath, warm charcoal 140F11..6E6062
  seams         dark 0A1517 while dormant (a line, not a black band); lit 7A4E14..FFF4D6 in the seams texture (gold, a white core)
  emblem        the eclipsed sun: a near-black disc 06050A..262036 inside its corona ring (a seam)
  icons         the same, with a lit twin (_lit) for a charged piece
"""
import importlib.util
import pathlib
import random

root = pathlib.Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location("suit_textures", root / "tools/generate-suit-textures.py")
S = importlib.util.module_from_spec(spec)
spec.loader.exec_module(S)
S.SUITS_JAVA = root / "src/main/java/com/jayptucker/heroesevolved/client/EclipseArmourModels.java"
tex = S.tex
rgb, faces, rows, shaded, canvas, png, icon, each = S.rgb, S.faces, S.rows, S.shaded, S.canvas, S.png, S.icon, S.each
V_HEAD, V_BODY, V_ARM, V_LEG, AW, AH, T = S.V_HEAD, S.V_BODY, S.V_ARM, S.V_LEG, S.AW, S.AH, S.T

PLATE = [rgb(0x071214), rgb(0x0E2124), rgb(0x173236), rgb(0x22474A), rgb(0x356A68), rgb(0x6FB4AA)]
UNDER = [rgb(0x140F11), rgb(0x211A1C), rgb(0x2E2528), rgb(0x3C3134), rgb(0x4F4245), rgb(0x6E6062)]
DISC = [rgb(0x06050A), rgb(0x0C0A12), rgb(0x14111E), rgb(0x1C1828), rgb(0x262036), rgb(0x332B48)]
SEAM_DARK = rgb(0x0A1517)
GLOW_EDGE, GLOW_CORE = rgb(0xFFC85A), rgb(0xFFF4D6)

# Every detail box of EclipseArmourModels, per layer method: (u, v, width, height, depth).
OUTER = {
    "crest": (32, 0, 1, 1, 7),
    "visor": (32, 8, 8, 2, 1),
    "breastplate": (64, 0, 6, 6, 1),
    "emblem": (80, 0, 4, 4, 1),
    "backplate": (96, 0, 6, 7, 1),
    "pauldron": (64, 8, 4, 2, 4),
    "lame": (80, 8, 4, 1, 4),
    "vambrace": (96, 8, 4, 3, 4),
    "sabaton cuff": (64, 16, 4, 1, 4),
    "sole": (80, 16, 4, 1, 4),
    "toe cap": (96, 16, 4, 2, 1),
}
INNER = {
    "tasset": (32, 0, 4, 4, 4),
    "knee": (48, 0, 3, 3, 1),
}


class Sheet:
    """A worn texture and its seams twin."""

    def __init__(self, seed):
        self.px, self.glow, self.rng = canvas(AW, AH), canvas(AW, AH), random.Random(seed)

    def plate(self, rect, kind, shift=0.0, **kw):
        shaded(self.px, rect, kind, self.rng, PLATE, shift, lit=.6, dark=.55, noise=.06, **kw)

    def under(self, rect, kind, shift=0.0):
        shaded(self.px, rect, kind, self.rng, UNDER, shift - 1.3, lit=.4, dark=.5, noise=.1)

    def disc(self, rect, kind, shift=0.0):
        shaded(self.px, rect, kind, self.rng, DISC, shift - 1.0, lit=.3, dark=.3, noise=.05)

    def seam(self, x, y, core=False):
        self.px[y][x] = SEAM_DARK + [255]
        self.glow[y][x] = (GLOW_CORE if core else GLOW_EDGE) + [255]

    def seam_row(self, rect, row, core=False):
        x, y, w, h = rect
        for i in range(w):
            self.seam(x + i, y + row, core)

    def seam_col(self, rect, col, r0=0, r1=None, core=False):
        x, y, w, h = rect
        for j in range(r0, h if r1 is None else r1 + 1):
            self.seam(x + col, y + j, core)

    def clear(self, rect):
        x, y, w, h = rect
        for j in range(h):
            for i in range(w):
                self.px[y + j][x + i] = list(T)

    def save(self, name):
        png(tex / f"models/armor/eclipse_{name}.png", self.px)
        png(tex / f"models/armor/eclipse_seams_{name}.png", self.glow)


def outer():
    """The helm, the cuirass and the sabatons (eclipse_layer_1.png and eclipse_seams_layer_1.png)."""
    S.check_layout("outer", OUTER)
    s = Sheet(4701)

    # The helm: one plate all round. The visor's slit runs on round the cheeks and stops halfway back (a ring right
    # round the head read as a stripe), and a nape guard's seam crosses the back low down. No seam on the face below the
    # visor: a dark mark there read as a mouth.
    head = faces(*V_HEAD)
    for kind, rect in head.items():
        s.plate(rect, kind, .1)
    x, y, w, h = head["right"]
    for i in range(4, 8):
        s.seam(x + i, y + 4)
    x, y, w, h = head["left"]
    for i in range(0, 4):
        s.seam(x + i, y + 4)
    s.seam_row(head["back"], 6)
    # The crest: a lit seam along its ridge, plate on its flanks.
    for kind, rect in faces(*OUTER["crest"]).items():
        if kind == "top":
            for j in range(rect[3]):
                s.seam(rect[0], rect[1] + j, core=j in (2, 3, 4))
        else:
            s.plate(rect, kind, .4)
    # The visor band: plate with one slit across its front (one opening, not two: two read as eyes).
    for kind, rect in faces(*OUTER["visor"]).items():
        s.plate(rect, kind, .3)
        if kind == "front":
            s.seam_row(rect, 1, core=False)
            x, y, w, h = rect
            for i in range(2, w - 2):
                s.seam(x + i, y + 1, core=True)
        elif kind in ("right", "left"):
            s.seam(rect[0], rect[1] + 1)

    # The cuirass: plate front and back, the netherite under-layer at the flanks only. Two seams run down the chest
    # either side of the breastplate and a waist seam rings the body, so the lines frame the emblem rather than
    # stripe the torso.
    body = faces(*V_BODY)
    for kind, rect in body.items():
        if kind in ("top", "bottom"):
            s.plate(rect, kind)
            continue
        if kind in ("right", "left"):
            s.under(rect, kind, .6)
            s.seam_row(rect, 8)
            continue
        s.plate(rows(rect, 0, 7), kind, -.15)
        s.seam_row(rect, 8)
        s.plate(rows(rect, 9, 11), kind, -.3)
        if kind == "front":
            s.seam_col(rect, 0, 1, 7)
            s.seam_col(rect, 7, 1, 7)
    # The breastplate: one plate, lit along its top, shadowed at its foot.
    each(s.px, OUTER["breastplate"], lambda kind, rect: s.plate(rect, kind, .2))
    # The emblem: the eclipsed sun, a black disc inside its corona ring (a seam that lights with the rest).
    for kind, rect in faces(*OUTER["emblem"]).items():
        if kind == "front":
            x, y, w, h = rect
            for j in range(h):
                for i in range(w):
                    corner = i in (0, w - 1) and j in (0, h - 1)
                    rim = i in (0, w - 1) or j in (0, h - 1)
                    if corner:
                        s.px[y + j][x + i] = list(T)
                    elif rim:
                        s.seam(x + i, y + j, core=True)
                    else:
                        s.disc((x + i, y + j, 1, 1), kind)
        else:
            s.disc(rect, kind, .4)
            if kind == "top":
                s.seam_row(rect, 0)
    # The backplate: three lames down the spine.
    for kind, rect in faces(*OUTER["backplate"]).items():
        s.plate(rect, kind, .1)
        if kind == "back":
            s.seam_row(rect, 3)
    # Arms: one plate from shoulder to wrist with the netherite showing only at the inner elbow, and two seams: the
    # pauldron's lower edge and the vambrace's top (the lame between is a lit step of plate, not a third dark ring).
    arm = faces(*V_ARM)
    for kind, rect in arm.items():
        if kind in ("top", "bottom"):
            s.plate(rect, kind)
            continue
        s.plate(rows(rect, 0, 11), kind)
        if kind == "back":
            s.under(rows(rect, 5, 6), kind, .6)
    for kind, rect in faces(*OUTER["pauldron"]).items():
        s.plate(rect, kind, .5)
        if kind not in ("top", "bottom"):
            s.seam_row(rect, rect[3] - 1)
    each(s.px, OUTER["lame"], lambda kind, rect: s.plate(rect, kind, .9))
    for kind, rect in faces(*OUTER["vambrace"]).items():
        s.plate(rect, kind, .2)
        if kind not in ("top", "bottom"):
            s.seam_row(rect, 0)
    # Sabatons: from the cuff down only (worn alone they stop at the shin), plate with a seam across the instep.
    leg = faces(*V_LEG)
    for kind, rect in leg.items():
        if kind == "top":
            continue
        if kind == "bottom":
            s.under(rect, kind)
            continue
        s.plate(rows(rect, 7, 11), kind)
        s.seam_row(rect, 9)
    for kind, rect in faces(*OUTER["sabaton cuff"]).items():
        s.plate(rect, kind, .6)
    each(s.px, OUTER["sole"], lambda kind, rect: s.under(rect, kind, -.2))
    for kind, rect in faces(*OUTER["toe cap"]).items():
        s.plate(rect, kind, .3)
        if kind == "top":
            s.seam_row(rect, 0)
    s.save("layer_1")


def inner():
    """The greaves (eclipse_layer_2.png and eclipse_seams_layer_2.png): a belt of plate over the hips, mail behind the
    knee, a greave down each shin with a seam under the knee, a tasset round each thigh and a plate on each knee."""
    S.check_layout("inner", INNER)
    s = Sheet(4702)
    body = faces(*V_BODY)
    for kind, rect in body.items():
        if kind in ("top", "bottom"):
            s.under(rect, kind)
            continue
        s.under(rows(rect, 8, 11), kind)
        s.plate(rows(rect, 8, 10), kind, .1)
    # The legs: plate down the front and sides, the netherite behind the knee; the only seam is the tasset's hem.
    leg = faces(*V_LEG)
    for kind, rect in leg.items():
        if kind == "top":
            s.under(rect, kind)
            continue
        if kind == "bottom":
            s.plate(rect, kind)
            continue
        s.plate(rect, kind, -.1)
        if kind == "back":
            s.under(rows(rect, 4, 7), kind, .6)
    for kind, rect in faces(*INNER["tasset"]).items():
        s.plate(rect, kind, .3)
        if kind not in ("top", "bottom"):
            s.seam_row(rect, 3)
    # The knee plate: plain and a step lighter (a lit dot on each knee read as a pair of eyes).
    each(s.px, INNER["knee"], lambda kind, rect: s.plate(rect, kind, .6))
    s.save("layer_2")


# ---------------------------------------------------------------- item icons (16x16 masks)

HELM = [
    "................",
    "................",
    ".......ss.......",
    ".....pppppp.....",
    "....pppppppp....",
    "...pppppppppp...",
    "...pppppppppp...",
    "...ssssssssss...",
    "...pppppppppp...",
    "...pppp..pppp...",
    "...ppp....ppp...",
    "...ppp....ppp...",
    "....pp....pp....",
    "................",
    "................",
    "................",
]
CUIRASS = [
    "................",
    "..pppp....pppp..",
    ".pppppuuuupppppp",
    ".pppuuppppuuppp.",
    ".ppupppsspppupp.",
    ".pp.ppskksp.pp..",
    ".pp.ppskksp.pp..",
    ".pp.pppsspp.pp..",
    ".ss.pppppppp.ss.",
    ".pp.uuuuuuuu.pp.",
    "....pppppppp....",
    "....ssssssss....",
    "....pppppppp....",
    "................",
    "................",
    "................",
]
GREAVES = [
    "................",
    "...pppppppppp...",
    "...ssssssssss...",
    "...uuuuuuuuuu...",
    "...pppp..pppp...",
    "...pppp..pppp...",
    "...ssss..ssss...",
    "...uuuu..uuuu...",
    "...upsp..psp u..",
    "...pppp..pppp...",
    "...ssss..ssss...",
    "...pppp..pppp...",
    "...pppp..pppp...",
    "...pppp..pppp...",
    "................",
    "................",
]
SABATONS = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "..pppp....pppp..",
    "..pppp....pppp..",
    "..pppp....pppp..",
    "..ssss....ssss..",
    "..pppp....pppp..",
    ".ppppp...ppppp..",
    ".ssppp...ssppp..",
    ".uuuuu...uuuuu..",
    "................",
    "................",
    "................",
]
PLATE_ICON = [
    "................",
    "................",
    "...lllllllllll..",
    "..lpppppppppppd.",
    "..lprppppppprpd.",
    "..lpppppppppppd.",
    "..lppppggpppppd.",
    "..lpppgppgppppd.",
    "..lpppgppgppppd.",
    "..lppppggpppppd.",
    "..lpppppppppppd.",
    "..lprppppppprpd.",
    "..lpppppppppppd.",
    "...ddddddddddd..",
    "................",
    "................",
]

ICON_DORMANT = {"p": (40, 92, 92), "u": (52, 42, 46), "s": (22, 18, 22), "k": (10, 8, 16)}
ICON_LIT = {**ICON_DORMANT, "s": (255, 214, 104)}


def icons():
    for name, mask in (("eclipse_helm", HELM), ("eclipse_cuirass", CUIRASS), ("eclipse_greaves", GREAVES),
                       ("eclipse_sabatons", SABATONS)):
        mask = [row.replace(" ", ".") for row in mask]
        png(tex / f"item/{name}.png", icon(mask, ICON_DORMANT))
        png(tex / f"item/{name}_lit.png", icon(mask, ICON_LIT))
    png(tex / "item/helix_plate.png", icon(PLATE_ICON, {"p": (52, 112, 110), "l": (96, 170, 160), "d": (22, 52, 54),
                                                        "r": (132, 140, 152), "g": (110, 200, 190)}))


if __name__ == "__main__":
    outer()
    inner()
    icons()
    print("eclipse armour textures written")
