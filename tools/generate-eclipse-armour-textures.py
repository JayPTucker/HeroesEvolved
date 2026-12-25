"""Generate the Eclipse armour's textures (Trello #247; made again December 25, 2026).

Run: py -3 tools/generate-eclipse-armour-textures.py [folder]   (with a folder: a look at it, dormant and charged)
Output is deterministic, so regenerating does not change committed files.

Totality: black plate is the moon, and light only comes from behind it. The boxes are read from the Java
(client/EclipseArmourModels, through tools/armour_boxes.py). Each worn texture has a twin, eclipse_seams_layer_N.png,
holding only what lights: the model draws it again full bright while the piece holds Corona. eclipse_core_layer_1.png is
the disc on the chest in white, drawn in the colour of the core that is in it.

Palette:
  plate     the moon's dark side, blue-black 05050A..8C94C4, a cold lit edge
  gilt      every edge that lights, dull while dormant 2A1C0E..D8B470
  cloth     under it all, near black with a trace of violet
  light     a white core and a gold edge, in the seams texture only
"""
import importlib.util
import math
import pathlib
import random
import sys

here = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(here))
import armour_boxes as boxes  # noqa: E402

spec = importlib.util.spec_from_file_location("suit_textures", here / "generate-suit-textures.py")
S = importlib.util.module_from_spec(spec)
spec.loader.exec_module(S)
MODELS = "client/EclipseArmourModels.java"
tex, rgb, icon, png, T = S.tex, S.rgb, S.icon, S.png, S.T
SIDES = ("front", "back", "right", "left")

PLATE = [rgb(0x05050A), rgb(0x0D0E18), rgb(0x191B2C), rgb(0x292C46), rgb(0x444A72), rgb(0x8C94C4)]
GILT = [rgb(0x2A1C0E), rgb(0x4E371A), rgb(0x785A2C), rgb(0xA07C40), rgb(0xBE9A56), rgb(0xD8B470)]
CLOTH = [rgb(0x060509), rgb(0x0C0A12), rgb(0x14111E), rgb(0x1E192C), rgb(0x2A243E), rgb(0x3A3254)]
EDGE, CORE = rgb(0xFFB848), rgb(0xFFF4D6)


class Sheet:
    """A worn texture and its lit twin."""

    def __init__(self, layer, seed):
        self.layer, self.rng = layer, random.Random(seed)
        self.px, self.glow, self.heart = (S.canvas(S.AW, S.AH) for _ in range(3))
        self.boxes = boxes.read(MODELS, "eclipseOuter" if layer == 1 else "eclipseInner")
        self.left = set(self.boxes)

    def faces(self, name):
        self.left.discard(name)
        b = self.boxes[name]
        return S.faces(b.u, b.v, b.w, b.h, b.d)

    def plate(self, rect, kind, shift=0.0, colours=PLATE, lit=1.1, dark=.8, noise=.07):
        S.shaded(self.px, rect, kind, self.rng, colours, shift, lit=lit, dark=dark, noise=noise)

    def all(self, name, shift=0.0, **kw):
        for kind, rect in self.faces(name).items():
            self.plate(rect, kind, shift, **kw)

    def base(self, part, colours=CLOTH, shift=0.0, keep=None, kinds=SIDES + ("top", "bottom")):
        for kind, rect in S.faces(*boxes.VANILLA[part]).items():
            if kind not in kinds or keep and kind in ("top", "bottom") and (kind == "top") != (keep[0] == 0):
                continue
            self.plate(S.rows(rect, *keep) if keep and kind in SIDES else rect, kind, shift, colours, lit=.5, dark=.5)

    def dot(self, rect, i, j, c):
        x, y, w, h = rect
        if 0 <= i < w and 0 <= j < h:
            self.px[y + j][x + i] = [*c[:3], 255]

    def gilt(self, rect, i, j, tone=3.0, light=.8):
        """A gilt pixel, and how bright it burns when charged (over .85 its middle goes white)."""
        x, y, w, h = rect
        if not (0 <= i < w and 0 <= j < h):
            return
        self.px[y + j][x + i] = S.ramp(GILT, tone + self.rng.uniform(-.15, .15)) + [255]
        c = CORE if light > .85 else EDGE
        self.glow[y + j][x + i] = [int(v * light) for v in c] + [255] if light > 0 else list(T)

    def cut(self, rect, i, j):
        x, y, w, h = rect
        if 0 <= i < w and 0 <= j < h:
            self.px[y + j][x + i] = list(T)
            self.glow[y + j][x + i] = list(T)

    def clear(self, rect):
        for j in range(rect[3]):
            for i in range(rect[2]):
                self.cut(rect, i, j)

    def save(self):
        if self.left:
            raise SystemExit(f"layer {self.layer}: no paint for {sorted(self.left)}")
        png(tex / f"models/armor/eclipse_layer_{self.layer}.png", self.px)
        png(tex / f"models/armor/eclipse_seams_layer_{self.layer}.png", self.glow)
        if self.layer == 1:
            png(tex / "models/armor/eclipse_core_layer_1.png", self.heart)


def shape(s, name, mask, tones, edge=None):
    """A flat piece cut to a shape: '#' plate, a digit gilt that burns that many tenths, '.' nothing. Its thin sides go."""
    h, w = len(mask), len(mask[0])
    for kind, rect in s.faces(name).items():
        if kind not in ("front", "back"):
            s.clear(rect)
            continue
        for j in range(h):
            for i in range(w):
                ch = mask[j][i if kind == "front" else w - 1 - i]
                if ch == ".":
                    s.cut(rect, i, j)
                elif ch == "#":
                    s.dot(rect, i, j, S.ramp(PLATE, 2.6 - j * .15))
                else:
                    s.gilt(rect, i, j, tones, int(ch) / 9)


def corona():
    """The great ring: thin, with a ray at every eighth and shorter ones between, brightest on its inner edge."""
    out = []
    for j in range(18):
        row = ""
        for i in range(18):
            x, y = i - 8.5, j - 8.5
            r, a = math.hypot(x, y), math.atan2(y, x)
            ray = abs(math.cos(a * 4)) ** 14 * 1.7 + abs(math.sin(a * 4)) ** 24 * .7
            row += "9" if 5.7 <= r < 6.6 else "6" if 6.6 <= r < 7.2 else "4" if 7.2 <= r < 7.3 + ray else "."
        out.append(row)
    return out


def outer():
    s = Sheet(1, 4801)
    # The helmet.
    s.base("head", PLATE, -.2)
    head = S.faces(*boxes.VANILLA["head"])
    s.plate(S.rows(head["front"], 3, 7), "front", -1.6, CLOTH, lit=0)
    for j in range(8):
        s.dot(head["top"], 3, j, PLATE[5 if j else 4])
        s.dot(head["top"], 4, j, PLATE[4])
    for i in range(1, 7):
        s.gilt(head["back"], i, 6, 2.4, .6 if 1 < i < 6 else .35)
    shape(s, "crescent", ("7.....7", "88...88", ".98.89.", "..999.."), 3.6)
    for kind, rect in s.faces("visor").items():
        s.plate(rect, kind, .5)
        if kind == "front":
            for i in range(1, 7):
                s.gilt(rect, i, 1, .6, 1 if 2 <= i <= 5 else .7)
    for kind, rect in s.faces("cheek").items():
        s.plate(rect, kind, .3)
        if kind == "front":
            s.dot(rect, 2, 3, CLOTH[1])
    for kind, rect in s.faces("sweep").items():
        s.plate(rect, kind, .4)
        if kind in ("right", "left", "top"):
            for i in range(rect[2]):
                along = i if kind == "left" else rect[2] - 1 - i
                if kind != "top":
                    s.gilt(rect, i, 1, 3.4 - along * .15, .8 - along * .07)
    # The chestplate.
    s.base("body")
    body = S.faces(*boxes.VANILLA["body"])
    for kind in ("front", "back"):
        s.plate(S.rows(body[kind], 0, 6), kind, -.7)
        s.plate(S.rows(body[kind], 8, 11), kind, -.9)
    for kind in ("right", "left"):
        s.plate(S.rows(body[kind], 2, 5), kind, -.9)
    for kind, rect in s.faces("breast").items():
        s.plate(rect, kind, .1)
        if kind == "front":
            for i in range(rect[2]):
                s.gilt(rect, i, 4, 2.6, .55)
            for i, j in ((0, 3), (7, 3), (0, 2), (7, 2)):
                s.gilt(rect, i, j, 2.4, .4)
    shape(s, "ring", (".6996.", "699996", "999999", "999999", "699996", ".6996."), 3.4)
    for kind, rect in s.faces("moon").items():
        for j in range(rect[3]):
            for i in range(rect[2]):
                r = math.hypot(i - 1.5, j - 1.5) if kind == "front" else 2
                s.dot(rect, i, j, S.ramp([(4, 4, 8), (10, 10, 18), (26, 28, 46), (60, 66, 104)], 1.2 + (.9 if i + j < 2 else 0) - (.5 if i + j > 4 else 0) if kind == "front" else 1.4))
                if kind == "front":
                    if i in (0, 3) and j in (0, 3):
                        s.cut(rect, i, j)
                        continue
                    k = 1 if r < 1 else .5
                    s.heart[rect[1] + j][rect[0] + i] = [int(255 * k)] * 3 + [255]
    for kind, rect in s.faces("fauld").items():
        s.plate(rect, kind, .1)
        if kind == "front":  # Two lames, each with its edge, drawn to a point in the middle.
            for i in range(6):
                near = min(i, 5 - i)
                s.gilt(rect, i, 1 if near == 2 else 0, 2.4, .35)
                s.gilt(rect, i, 3, 2.8, .3 + .15 * near)
    shape(s, "corona", corona(), 3.2)
    for kind, rect in s.faces("spine").items():
        s.plate(rect, kind, .2)
        if kind == "back":
            for j in range(1, 9, 2):
                s.gilt(rect, 1, j, 3, .6)
                s.gilt(rect, 2, j, 3, .6)
    s.all("mount", 0, colours=GILT)
    # The arms.
    s.base("arm")
    for kind, rect in s.faces("pauldron").items():
        s.plate(rect, kind, .3)
        if kind in SIDES:
            for i in range(rect[2]):
                s.dot(rect, i, 2, S.ramp(PLATE, 1.2))
    for kind, rect in s.faces("rim").items():
        s.plate(rect, kind, .3, GILT)
        if kind in SIDES:
            for i in range(rect[2]):
                s.gilt(rect, i, 0, 3.2, .75 if 0 < i < rect[2] - 1 else .5)
    for kind, rect in s.faces("vambrace").items():
        s.plate(rect, kind, 0)
        if kind in SIDES:
            for i in range(rect[2]):
                s.gilt(rect, i, 5, 2.6, .35)
    for kind, rect in s.faces("blade").items():
        if kind in ("right", "left"):
            mask = ("8..", "88.", ".88", ".88", "88.", "8..")  # Read from the back edge: a new moon, its back to the hand.
            for j in range(6):
                for i in range(3):
                    ch = mask[j][i if kind == "right" else 2 - i]
                    s.cut(rect, i, j) if ch == "." else s.dot(rect, i, j, PLATE[4]) if ch == "#" else s.gilt(rect, i, j, 3.6, int(ch) / 9)
        else:
            s.clear(rect)
            if kind in ("front", "back"):
                for j in ((0, 1, 2, 3, 4, 5) if kind == "front" else (2, 3)):
                    s.gilt(rect, 0, j, 3, .5)
    # The boots.
    s.base("leg", PLATE, -.7, keep=(7, 11))
    for kind, rect in s.faces("cuff").items():
        s.plate(rect, kind, .5)
        if kind in SIDES:
            for i in range(rect[2]):
                s.gilt(rect, i, 1, 2.6, .5)
    for kind, rect in s.faces("ridge").items():
        s.plate(rect, kind, .7)
        if kind == "front":
            for j in range(5):
                s.gilt(rect, 0, j, 3.6, .9 - j * .12)
                s.gilt(rect, 1, j, 3, .8 - j * .12)
    for kind, rect in s.faces("toe").items():
        s.plate(rect, kind, .3)
        if kind == "front":
            for i in range(4):
                s.gilt(rect, i, 1, 2.4, .25)
    s.save()


def inner():
    s = Sheet(2, 4802)
    s.base("body", keep=(8, 11))
    s.base("leg")
    leg = S.faces(*boxes.VANILLA["leg"])
    for kind in ("front", "right", "left"):
        s.plate(S.rows(leg[kind], 5, 11), kind, -.8)
    s.all("belt", 0)
    for kind in SIDES:
        rect = s.faces("belt")[kind]
        for i in range(rect[2]):
            s.gilt(rect, i, 0, 2.2, .25)
    for kind, rect in s.faces("clasp").items():
        s.plate(rect, kind, .4, GILT)
        if kind == "front":
            for i, j in ((0, 0), (1, 0), (0, 1), (1, 1)):
                s.gilt(rect, i, j, 4 - i - j, .9)
    for kind, rect in s.faces("tasset").items():
        s.plate(rect, kind, .1)
        if kind in SIDES:  # An edge that dips toward the outside, like a shadow's across the ground.
            for i in range(rect[2]):
                dip = {"front": (4, 4, 3, 3), "back": (3, 3, 4, 4), "right": (4,) * 4, "left": (3,) * 4}[kind][i]
                s.gilt(rect, i, dip, 3, .6)
                for j in range(dip + 1, 5):
                    s.cut(rect, i, j)
        elif kind == "bottom":
            s.clear(rect)
    for kind, rect in s.faces("tail").items():
        s.plate(rect, kind, .5, CLOTH)
        if kind in ("front", "back"):
            for i, last in enumerate((7, 8, 9, 8) if kind == "back" else (8, 9, 8, 7)):
                for j in range(last, 9):
                    s.cut(rect, i, j)
                s.gilt(rect, i, last - 1, 2.6, .4)
            for i, j in ((1, 2), (2, 5), (0, 4), (3, 1)):
                s.dot(rect, i, j, CLOTH[5])
        elif kind in ("right", "left"):
            for j in (7, 8):
                s.cut(rect, 0, j)
        elif kind == "bottom":
            s.clear(rect)
    shape(s, "knee", ("8.8", "888", ".8."), 3.4)
    s.save()


# ---------------------------------------------------------------- item icons (16x16 masks)

HELM = [
    "................",
    "....s......s....",
    "....ss....ss....",
    "...ppss..sspp...",
    "..pppssssssppp..",
    "..ppppsssspppp..",
    "..pppppppppppp..",
    "..spppppppppps..",
    "..pssssssssssp..",
    "..ppppkkkkpppp..",
    "..ppppkkkkpppp..",
    "..pppukkkkuppp..",
    "...ppu....upp...",
    "................",
    "................",
    "................",
]
CUIRASS = [
    ".....s....s.....",
    ".pp.s......s.pp.",
    "pppps.uuuu.spppp",
    "ppppppuuuupppppp",
    "ssssppssssppssss",
    ".uu.psskkssp.uu.",
    ".uu.pskkkksp.uu.",
    ".pp.pskkkksp.pp.",
    ".pp.psskkssp.pp.",
    "spp.ppssssppspps",
    ".pp..uuuuuu..pp.",
    ".ss..ssppss..ss.",
    ".....pssssp.....",
    "......pppp......",
    "................",
    "................",
]
GREAVES = [
    "................",
    "...ppppsspppp...",
    "...ssssssssss...",
    "..pppppuuppppp..",
    "..ppppp..ppppp..",
    "..sspppuupppss..",
    "..pssss..ssssp..",
    "...uuu....uuu...",
    "...sus....sus...",
    "...sss....sss...",
    "...psp....psp...",
    "...ppp....ppp...",
    "...ppp....ppp...",
    "................",
    "................",
    "................",
]
SABATONS = [
    "................",
    "................",
    "................",
    "................",
    "..ppppp..ppppp..",
    "..sssss..sssss..",
    "...psp....psp...",
    "...psp....psp...",
    "...psp....psp...",
    "..ppsp....pspp..",
    ".ppppp....ppppp.",
    "ppppss....sspppp",
    ".uuuuu....uuuuu.",
    "................",
    "................",
    "................",
]

ICON_DORMANT = {"p": (62, 68, 108), "u": (30, 26, 44), "s": (132, 100, 52), "k": (9, 9, 16)}
ICON_LIT = {**ICON_DORMANT, "s": (255, 214, 104)}


def icons():
    for name, mask in (("eclipse_helm", HELM), ("eclipse_cuirass", CUIRASS), ("eclipse_greaves", GREAVES),
                       ("eclipse_sabatons", SABATONS)):
        mask = [row.replace(" ", ".") for row in mask]
        png(tex / f"item/{name}.png", icon(mask, ICON_DORMANT))
        png(tex / f"item/{name}_lit.png", icon(mask, ICON_LIT))


if __name__ == "__main__":
    outer()
    inner()
    icons()
    if len(sys.argv) > 1:
        boxes.look(MODELS, "eclipse", pathlib.Path(sys.argv[1]) / "eclipse-dormant.png", glow=0)
        boxes.look(MODELS, "eclipse", pathlib.Path(sys.argv[1]) / "eclipse-charged.png", glow=1, glows="eclipse_seams")
    print("eclipse armour textures written")
