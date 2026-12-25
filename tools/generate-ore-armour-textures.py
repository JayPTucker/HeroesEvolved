"""Generate the worn textures and the icons of the four ores' armour (docs/new-ores.md, client/ore/OreArmourModels).

Run: py -3 tools/generate-ore-armour-textures.py [folder]   (with a folder: a look at each set too, tools/armour_boxes.py)
Output is deterministic, so regenerating does not change committed files.

The boxes are read from the Java (tools/armour_boxes.py), so there is no list to keep here: a box this script has no
paint for stops it. Every box is painted face by face, tops lightest, with a lit top edge and a shadowed foot
(generate-suit-textures.shaded). Dayglass and Nightglass have a twin, <set>_glow_layer_N.png: what gives light, drawn again
at full bright.

  Polarite    graphite plate, a red pole on the right and a blue one on the left, copper windings
  Dayglass    brass round lit panes, over umber cloth
  Nightglass  black glass over black cloth, violet where an edge catches; its stars only in the glow
  Ballast     bronze-green slabs with bright rivets, over dark hide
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
MODELS = "client/ore/OreArmourModels.java"
tex, rgb, mix, T = S.tex, S.rgb, S.mix, S.T
SIDES = ("front", "back", "right", "left")

GRAPHITE = [rgb(0x0C0E14), rgb(0x1C2029), rgb(0x343A48), rgb(0x505A6E), rgb(0x7886A0), rgb(0xBCC8DC)]
CLOTH = [rgb(0x08090C), rgb(0x111319), rgb(0x1B1E27), rgb(0x282C38), rgb(0x3A4050), rgb(0x525A6E)]
RED = [rgb(0x3A0A0C), rgb(0x6E1416), rgb(0xA62420), rgb(0xD23C30), rgb(0xF06A54), rgb(0xFFB49C)]
BLUE = [rgb(0x0A1440), rgb(0x142878), rgb(0x2048B0), rgb(0x386CDC), rgb(0x6A9CF8), rgb(0xB4D4FF)]
COPPER = [rgb(0x2E1208), rgb(0x5E2A12), rgb(0x94481E), rgb(0xC46A30), rgb(0xE8985A), rgb(0xFFD0A0)]
BRASS = [rgb(0x3A2008), rgb(0x74480F), rgb(0xB07420), rgb(0xDC9C38), rgb(0xF6C860), rgb(0xFFF0B4)]
UMBER = [rgb(0x140C08), rgb(0x24170E), rgb(0x362416), rgb(0x4A3320), rgb(0x64482E), rgb(0x866444)]
PANE = [rgb(0x9A5010), rgb(0xD07C18), rgb(0xF4A82E), rgb(0xFFCC58), rgb(0xFFE694), rgb(0xFFF8DC)]
OBSIDIAN = [rgb(0x05040C), rgb(0x0C0A1C), rgb(0x161230), rgb(0x241C50), rgb(0x3E3290), rgb(0x8274E4)]
SHROUD = [rgb(0x030308), rgb(0x07070F), rgb(0x0D0C18), rgb(0x151426), rgb(0x201E38), rgb(0x322E54)]
BALLAST = [rgb(0x0A120E), rgb(0x18261F), rgb(0x293F34), rgb(0x40604F), rgb(0x648A74), rgb(0xA8CCB4)]
HIDE = [rgb(0x0E0A08), rgb(0x1A1310), rgb(0x271D18), rgb(0x362922), rgb(0x4A3A30), rgb(0x665244)]
RIVET = (196, 214, 190)


class Sheet:
    """A worn texture and what of it gives light."""

    def __init__(self, stem, layer, seed):
        self.name, self.layer = stem, layer
        self.px, self.glow, self.rng = S.canvas(S.AW, S.AH), S.canvas(S.AW, S.AH), random.Random(seed)
        self.boxes = boxes.read(MODELS, stem + ("Outer" if layer == 1 else "Inner"))
        self.left = set(self.boxes)

    def faces(self, name):
        """A detail's faces, and that it has been painted."""
        self.left.discard(name)
        b = self.boxes[name]
        return S.faces(b.u, b.v, b.w, b.h, b.d)

    def plate(self, rect, kind, colours, shift=0.0, lit=.8, dark=.9, noise=.1, **kw):
        S.shaded(self.px, rect, kind, self.rng, colours, shift, lit=lit, dark=dark, noise=noise, **kw)

    def all(self, name, colours, shift=0.0, **kw):
        for kind, rect in self.faces(name).items():
            self.plate(rect, kind, colours, shift, **kw)

    def base(self, part, colours, shift=0.0, keep=None, **kw):
        """A vanilla part, or some rows of its sides ({@code keep}: first and last)."""
        for kind, rect in S.faces(*boxes.VANILLA[part]).items():
            if keep and kind in SIDES:
                rect = S.rows(rect, *keep)
            elif keep and (kind == "top") != (keep[0] == 0):
                continue
            self.plate(rect, kind, colours, shift, **kw)

    def dot(self, rect, i, j, c, glow=None, a=255):
        x, y, w, h = rect
        if 0 <= i < w and 0 <= j < h:
            self.px[y + j][x + i] = [*c[:3], a]
            if glow:
                self.glow[y + j][x + i] = [*glow[:3], 255]

    def cut(self, rect, i, j):
        x, y, w, h = rect
        if 0 <= i < w and 0 <= j < h:
            self.px[y + j][x + i] = list(T)
            self.glow[y + j][x + i] = list(T)

    def save(self):
        if self.left:
            raise SystemExit(f"{self.name} layer {self.layer}: no paint for {sorted(self.left)}")
        S.png(tex / f"models/armor/{self.name}_layer_{self.layer}.png", self.px)
        if self.name in ("dayglass", "nightglass"):
            S.png(tex / f"models/armor/{self.name}_glow_layer_{self.layer}.png", self.glow)


# ---------------------------------------------------------------- Polarite

def polarite():
    s = Sheet("polarite", 1, 5101)
    s.base("head", GRAPHITE, -.2)
    front = S.faces(*boxes.VANILLA["head"])["front"]
    s.plate(S.rows(front, 3, 7), "front", CLOTH, .2)
    s.all("cap", GRAPHITE, .5)
    for kind, rect in s.faces("cap").items():
        if kind in ("top", "front", "back"):  # The two poles meet along the crown.
            for j in range(rect[3]):
                for i in (0, 5) if kind != "back" else (5, 0):
                    s.dot(rect, i, j, (RED if (i == 0) != (kind == "back") else BLUE)[3 if kind == "top" else 2])
    s.all("visor", GRAPHITE, .8)
    for kind, rect in s.faces("visor").items():
        if kind == "front":
            for i in range(1, 7):
                s.dot(rect, i, 1, (6, 7, 10))
    s.all("jaw", GRAPHITE, .1)
    for name, pole in (("north_ear", RED), ("south_ear", BLUE)):
        for kind, rect in s.faces(name).items():
            s.plate(rect, kind, pole)
            if kind in ("right", "left"):
                for i, j in ((0, 0), (4, 0), (0, 4), (4, 4)):
                    s.cut(rect, i, j)
                for i, j in ((2, 2), (1, 2), (3, 2), (2, 1), (2, 3)):
                    s.dot(rect, i, j, GRAPHITE[4 if (i, j) == (2, 2) else 2])
            else:
                for i, j in ((0, 0), (0, 4)) if kind in ("front", "back") else ((0, 0), (0, 4)):
                    s.dot(rect, i, j, pole[0])
    s.base("body", CLOTH, .3)
    for kind in ("front", "back"):
        rect = S.faces(*boxes.VANILLA["body"])[kind]
        s.plate(S.rows(rect, 0, 7), kind, GRAPHITE, -.5)
        s.plate(S.rows(rect, 9, 11), kind, GRAPHITE, -.7)
    s.all("breast", GRAPHITE, .1)
    for kind, rect in s.faces("bar").items():
        w = rect[2]
        for part, colours in ((range(0, w // 2), RED), (range(w // 2, w), BLUE)):
            if kind in ("right", "left"):
                colours = RED if kind == "right" else BLUE
            if kind == "back":
                colours = BLUE if colours is RED else RED
            if len(part):
                s.plate((rect[0] + part[0], rect[1], len(part), rect[3]), kind, colours, .2)
        if kind in ("right", "left"):
            s.plate(rect, kind, RED if kind == "right" else BLUE, .3)
        if kind == "front":  # Steel caps, and N and S struck in them the way a school magnet has them: a notch, not a letter.
            for j in range(3):
                s.dot(rect, 0, j, GRAPHITE[5 - j])
                s.dot(rect, 7, j, GRAPHITE[4 - j])
            s.dot(rect, 3, 1, RED[1])
            s.dot(rect, 4, 1, BLUE[1])
    for kind, rect in s.faces("coil").items():
        s.plate(rect, kind, COPPER)
        if kind in SIDES:
            for j in range(rect[3]):
                for i in range(rect[2]):
                    k = 4.3 if j % 2 == 0 else 1.2
                    s.dot(rect, i, j, S.ramp(COPPER, k - (.8 if i in (0, rect[2] - 1) and rect[2] > 2 else 0) + s.rng.uniform(-.2, .2)))
    s.all("coil_top", RED, .3)
    s.all("coil_foot", BLUE, .3)
    s.base("arm", CLOTH, .3)
    for kind in SIDES:
        s.plate(S.rows(S.faces(*boxes.VANILLA["arm"])[kind], 9, 11), kind, GRAPHITE, -.2)
    for name, pole in (("north_shoulder", RED), ("south_shoulder", BLUE)):
        for kind, rect in s.faces(name).items():
            s.plate(rect, kind, GRAPHITE, .4)
            if kind in SIDES:  # The pole's own face: its lower half.
                s.plate(S.rows(rect, 2, 3), kind, pole, .2, lit=1)
            outside = kind == ("right" if pole is RED else "left")
            if outside or kind == "top":
                s.dot(rect, 1, 0 if outside else 1, GRAPHITE[5])
                s.dot(rect, rect[2] - 2, 0 if outside else 1, GRAPHITE[5])
    for kind, rect in s.faces("winding").items():
        s.plate(rect, kind, COPPER, -.4)
        if kind in SIDES:
            for j in range(4):
                for i in range(rect[2]):
                    s.dot(rect, i, j, S.ramp(COPPER, (4.2 if j % 2 == 0 else 1.1) + s.rng.uniform(-.2, .2)))
    s.base("leg", GRAPHITE, -.4, keep=(7, 11))
    s.all("shin", GRAPHITE, .5)
    s.all("north_sole", RED, .1)
    s.all("south_sole", BLUE, .1)
    s.save()

    s = Sheet("polarite", 2, 5102)
    s.base("body", CLOTH, .2, keep=(8, 11))
    s.base("leg", CLOTH, .2)
    for kind in ("front", "right", "left"):
        s.plate(S.rows(S.faces(*boxes.VANILLA["leg"])[kind], 5, 11), kind, GRAPHITE, -.5)
    for kind, rect in s.faces("buckle").items():
        s.plate(rect, kind, GRAPHITE, .6)
        if kind == "front":
            for j in range(2):
                s.dot(rect, 1, j, RED[4 - j])
                s.dot(rect, 2, j, BLUE[4 - j])
    for kind, rect in s.faces("tasset").items():
        s.plate(rect, kind, GRAPHITE, .1)
        if kind in SIDES:
            for i in range(rect[2]):
                s.dot(rect, i, 3, COPPER[4 if i % 2 else 3])
    s.all("knee", GRAPHITE, .9)
    s.save()


# ---------------------------------------------------------------- Dayglass

def pane(s, rect, kind, framed=True, shift=0.0, strength=.55):
    """Lit glass in a brass frame: brightest along one ray across it."""
    x0, y0, w, h = rect
    for j in range(h):
        for i in range(w):
            edge = framed and (i in (0, w - 1) and w > 2 or j in (0, h - 1) and h > 2)
            if edge:
                s.dot(rect, i, j, S.ramp(BRASS, S.TONE[kind] + (.9 if j == 0 else -.4 if j == h - 1 else .2)))
                continue
            # One ray slanting across a pane; a sliver is only brighter toward its top.
            ray = max(0, 1 - abs((i - j) - (w - h) / 2) / 1.4) if w > 3 else 1 - (j + .5) / h * .8
            c = S.ramp(PANE, 1.9 + shift + 2.4 * ray + s.rng.uniform(-.2, .2))
            s.dot(rect, i, j, c, [v * strength * (.7 + .3 * ray) for v in c])


def dayglass():
    s = Sheet("dayglass", 1, 5201)
    s.base("head", BRASS, -.9)
    front = S.faces(*boxes.VANILLA["head"])["front"]
    s.plate(S.rows(front, 5, 7), "front", UMBER, .3)
    back = S.faces(*boxes.VANILLA["head"])["back"]
    s.plate(S.rows(back, 5, 7), "back", UMBER, .3)
    s.all("band", BRASS, .5)
    for kind, rect in s.faces("visor").items():
        pane(s, rect, kind, framed=kind == "front")
    for name in ("ray", "ray_near", "ray_far"):
        for kind, rect in s.faces(name).items():
            pane(s, rect, kind, framed=False, shift=.8, strength=.7)
    s.base("body", UMBER, .4)
    for kind in ("front", "back"):
        rect = S.faces(*boxes.VANILLA["body"])[kind]
        s.plate(S.rows(rect, 8, 11), kind, BRASS, -1.1)
    for kind, rect in s.faces("breast").items():
        s.plate(rect, kind, BRASS, -.3)
        if kind == "front":  # Rays struck in the plate, from the sun outward.
            for i, j in ((0, 0), (1, 1), (7, 0), (6, 1), (0, 3), (1, 3), (7, 3), (6, 3), (0, 5), (1, 5), (7, 5), (6, 5)):
                s.dot(rect, i, j, BRASS[5 if j < 4 else 4])
    for kind, rect in s.faces("sun").items():
        for j in range(rect[3]):
            for i in range(rect[2]):
                r = math.hypot(i - 1.5, j - 1.5) if kind == "front" else 1.6
                c = S.ramp(PANE, 5 - r * 1.1)
                s.dot(rect, i, j, c, [v * .75 for v in c])
                if kind == "front" and i in (0, 3) and j in (0, 3):
                    s.dot(rect, i, j, BRASS[4])
                    s.glow[rect[1] + j][rect[0] + i] = list(T)
    for kind, rect in s.faces("hub").items():
        s.plate(rect, kind, BRASS, .4)
        if kind == "back":
            for i, j in ((1, 1), (2, 1), (1, 2), (2, 2)):
                s.dot(rect, i, j, PANE[5], [v * .7 for v in PANE[4]])
    for name in ("fan", "fan_near", "fan_far"):
        for kind, rect in s.faces(name).items():
            x0, y0, w, h = rect
            for j in range(h):
                for i in range(w):
                    c = S.ramp(PANE, 1.2 + 3.4 * (1 - j / max(1, h - 1)) + (.5 if i == 0 else 0) if h > 1 else 4)
                    s.dot(rect, i, j, c, [v * (.25 + .5 * (1 - j / max(1, h - 1))) for v in c])
            if kind in ("front", "back"):  # Cut to a point.
                s.cut(rect, 1 if kind == "front" else 0, 0)
                for j in (h - 2, h - 1):
                    for i in range(w):
                        s.dot(rect, i, j, BRASS[3 if i == 0 else 2])
                        s.glow[y0 + j][x0 + i] = list(T)
            elif kind == "top":
                s.cut(rect, 1, 0)
    s.base("arm", UMBER, .4)
    s.all("shoulder", BRASS, .3)
    for kind, rect in s.faces("shoulder_glass").items():
        pane(s, rect, kind, framed=kind in ("right", "left"))
    for kind, rect in s.faces("bracer").items():
        s.plate(rect, kind, BRASS, -.1)
        if kind in ("right", "front", "back"):
            for i in range(1, 3):
                for j in (1, 2):
                    c = PANE[4 if j == 1 else 3]
                    s.dot(rect, i, j, c, [v * .5 for v in c])
    s.base("leg", BRASS, -.8, keep=(7, 11))
    s.all("cuff", BRASS, .5)
    for kind, rect in s.faces("shin_glass").items():
        pane(s, rect, kind, framed=False, shift=.4)
    s.all("sole", UMBER, .8)
    s.save()

    s = Sheet("dayglass", 2, 5202)
    s.base("body", UMBER, .4, keep=(8, 11))
    s.base("leg", UMBER, .4)
    for kind in ("front", "right", "left"):
        s.plate(S.rows(S.faces(*boxes.VANILLA["leg"])[kind], 6, 11), kind, BRASS, -1)
    for name in ("buckle", "knee"):
        for kind, rect in s.faces(name).items():
            pane(s, rect, kind, framed=False, shift=.9)
    for kind, rect in s.faces("tasset").items():
        s.plate(rect, kind, BRASS, -.2)
        if kind in SIDES:
            for i in range(rect[2]):  # A row of small panes along the hem.
                if i % 4 in (1, 2):
                    s.dot(rect, i, 3, PANE[4], [v * .45 for v in PANE[4]])
    s.save()


# ---------------------------------------------------------------- Nightglass

def stars(s, rect, n, dim=1.0):
    """A few of the night's, only in the glow, most of them faint."""
    x0, y0, w, h = rect
    for _ in range(n):
        i, j, k = s.rng.randrange(w), s.rng.randrange(max(1, h - 2)), s.rng.choice((.14, .2, .26, .6)) * dim
        if s.px[y0 + j][x0 + i][3]:
            s.glow[y0 + j][x0 + i] = [int(196 * k), int(190 * k), int(255 * k), 255]


def nightglass():
    s = Sheet("nightglass", 1, 5301)
    s.base("head", SHROUD, .3)
    head = S.faces(*boxes.VANILLA["head"])
    s.plate(S.rows(head["front"], 2, 7), "front", SHROUD, -2.6, lit=0, dark=0, noise=.05)
    s.all("brim", OBSIDIAN, .2)
    s.all("brim_side", OBSIDIAN, -.1)
    s.all("peak", SHROUD, .7)
    for kind in ("back", "top", "right", "left"):
        stars(s, head[kind], 3)
    s.all("peak_tip", SHROUD, 1)
    stars(s, s.faces("peak")["top"], 4)
    s.base("body", SHROUD, .2)
    body = S.faces(*boxes.VANILLA["body"])
    s.plate(S.rows(body["front"], 3, 8), "front", OBSIDIAN, -.8)
    for kind in ("front", "back"):
        stars(s, body[kind], 3, .8)
    for kind, rect in s.faces("mantle").items():
        s.plate(rect, kind, OBSIDIAN, 0)
        if kind in SIDES:  # Torn along its hem.
            for i in range(rect[2]):
                if (i * 5 + (3 if kind in ("front", "back") else 1)) % 4 < 2:
                    s.cut(rect, i, 3)
                else:
                    s.dot(rect, i, 3, OBSIDIAN[4])
            stars(s, rect, 2)
        elif kind == "bottom":
            for j in range(rect[3]):
                for i in range(rect[2]):
                    s.cut(rect, i, j)
    star = ("..#..", "..#..", "##*##", "..#..", "..#..")
    for kind, rect in s.faces("star").items():
        for j in range(rect[3]):
            for i in range(rect[2]):
                ch = star[j][i] if kind == "front" else "."
                if ch == ".":
                    s.cut(rect, i, j)
                    continue
                far = abs(i - 2) + abs(j - 2)
                c = S.ramp([(84, 66, 190), (150, 136, 240), (220, 214, 255), (255, 255, 255)], 3 - far)
                s.dot(rect, i, j, c, [v * (1 - far * .22) for v in c])
    for name, points in (("tail", (12, 11, 12)), ("tail_side", (8, 9, 7))):
        for kind, rect in s.faces(name).items():
            s.plate(rect, kind, OBSIDIAN, -.1 if name == "tail" else -.5)
            if kind in ("front", "back"):
                for i, last in enumerate(points if kind == "front" else reversed(points)):
                    for j in range(last, rect[3]):
                        s.cut(rect, i, j)
                    s.dot(rect, i, last - 1, OBSIDIAN[5])
                for j in range(1, rect[3] - 3):
                    s.dot(rect, 1, j, S.ramp(OBSIDIAN, 2.6 if j % 5 else 4.4))
                stars(s, rect, 4)
            elif kind in ("right", "left"):
                for j in range((points[0] if kind == "right" else points[2]), rect[3]):
                    s.cut(rect, 0, j)
            elif kind == "bottom":
                for i in range(rect[2]):
                    s.cut(rect, i, 0)
    s.base("arm", SHROUD, .3)
    for kind, rect in s.faces("shoulder").items():
        s.plate(rect, kind, OBSIDIAN, .2)
        if kind in SIDES:
            for i in range(rect[2]):
                if i % 2 == (kind in ("front", "back")):
                    s.cut(rect, i, 4)
            stars(s, rect, 2)
        elif kind == "bottom":
            for j in range(rect[3]):
                for i in range(rect[2]):
                    s.cut(rect, i, j)
    s.all("wrap", OBSIDIAN, .1)
    for kind, rect in s.faces("blade").items():
        s.plate(rect, kind, OBSIDIAN, 1.2)
        if kind in ("right", "left"):  # A splinter: its point at the top, its edge behind.
            front = 1 if kind == "right" else 0
            s.cut(rect, front, 0)
            s.cut(rect, front, 1)
            s.dot(rect, 1 - front, 0, OBSIDIAN[5])
            s.dot(rect, front, 5, OBSIDIAN[2])
        elif kind == "front":
            s.cut(rect, 0, 0)
            s.cut(rect, 0, 1)
        elif kind == "top":
            s.cut(rect, 0, 1)
    s.base("leg", SHROUD, .3, keep=(7, 11))
    s.all("cuff", OBSIDIAN, .2)
    s.all("toe", OBSIDIAN, .8)
    s.save()

    s = Sheet("nightglass", 2, 5302)
    s.base("body", SHROUD, .3, keep=(8, 11))
    s.base("leg", SHROUD, .3)
    s.all("sash", OBSIDIAN, 0)
    for kind, rect in s.faces("skirt").items():
        s.plate(rect, kind, SHROUD, .9)
        if kind in SIDES:
            ends = (8, 6, 7, 5) if kind in ("front", "back") else (6, 7, 5, 8)
            for i, last in enumerate(ends):
                for j in range(last, 8):
                    s.cut(rect, i, j)
                s.dot(rect, i, last - 1, OBSIDIAN[4])
            stars(s, rect, 2)
        elif kind == "bottom":
            for j in range(rect[3]):
                for i in range(rect[2]):
                    s.cut(rect, i, j)
    s.save()


# ---------------------------------------------------------------- Ballast

def rivets(s, rect, at):
    for i, j in at:
        i, j = i % rect[2], j % rect[3]
        s.dot(rect, i, j, RIVET)


def ballast():
    s = Sheet("ballast", 1, 5401)
    s.base("head", BALLAST, -.6)
    for kind, rect in s.faces("slab").items():
        s.plate(rect, kind, BALLAST, .4)
        if kind in SIDES:
            rivets(s, rect, ((0, 0), (-1, 0)))
        if kind == "top":  # A lifting eye's plate in the middle, hatched.
            for j in range(2, 6):
                for i in range(2, 6):
                    s.dot(rect, i, j, BALLAST[1 if (i + j) % 2 else 2])
    for kind, rect in s.faces("grille").items():
        s.plate(rect, kind, BALLAST, .2)
        if kind == "front":
            for j in (1, 2, 3):
                for i in range(1, 6):
                    s.dot(rect, i, j, (5, 8, 6) if i % 2 else BALLAST[4 - (j == 3)])
    s.base("body", HIDE, .3)
    s.plate(S.rows(S.faces(*boxes.VANILLA["body"])["front"], 9, 11), "front", BALLAST, -.8)
    for kind, rect in s.faces("collar").items():
        s.plate(rect, kind, BALLAST, .6)
        if kind in SIDES:
            rivets(s, rect, [(i, 0) for i in range(1, rect[2], 3)])
    for kind, rect in s.faces("breast").items():
        s.plate(rect, kind, BALLAST, 0)
        if kind == "front":
            rivets(s, rect, ((0, 1), (-1, 1), (0, 5), (-1, 5)))
    shape = (".##.", ".##.", "####", "####", "####")
    for kind, rect in s.faces("weight").items():
        s.plate(rect, kind, BALLAST, 1.9, noise=.03)
        if kind in ("front", "back"):
            for j in range(5):
                for i in range(4):
                    if shape[j][i] == ".":
                        s.cut(rect, i, j)
            s.dot(rect, 1, 0, BALLAST[5])
            s.dot(rect, 2, 0, BALLAST[5])
        elif kind in ("right", "left"):
            s.cut(rect, 0, 0)
            s.cut(rect, 0, 1)
        elif kind == "top":
            s.cut(rect, 0, 0)
            s.cut(rect, 3, 0)
    for kind, rect in s.faces("pack").items():
        s.plate(rect, kind, BALLAST, -.1)
        if kind in SIDES:  # Four ingots, strapped.
            for j in range(0, 8, 2):
                for i in range(rect[2]):
                    s.dot(rect, i, j, S.ramp(BALLAST, S.TONE[kind] + 1 + s.rng.uniform(-.15, .15)))
                    s.dot(rect, i, j + 1, S.ramp(BALLAST, S.TONE[kind] - 1.2 + s.rng.uniform(-.15, .15)))
            if kind == "back":
                for j in range(8):
                    for i in (1, 4):
                        s.dot(rect, i, j, HIDE[4 if j % 2 == 0 else 3])
    s.base("arm", HIDE, .3)
    for kind, rect in s.faces("shoulder").items():
        s.plate(rect, kind, BALLAST, .1)
        if kind in SIDES:
            for i in range(rect[2]):
                s.dot(rect, i, 3, S.ramp(BALLAST, .4))
            rivets(s, rect, ((1, 1), (-2, 1)))
    for kind, rect in s.faces("gauntlet").items():
        s.plate(rect, kind, BALLAST, 0)
        if kind in SIDES:
            for i in range(rect[2]):
                s.dot(rect, i, 1, S.ramp(BALLAST, .6))
            rivets(s, rect, ((0, 3), (-1, 3)))
    s.base("leg", HIDE, .3, keep=(6, 11))
    for kind, rect in s.faces("boot").items():
        s.plate(rect, kind, BALLAST, -.1)
        if kind == "front":
            rivets(s, rect, ((0, 1), (-1, 1)))
    s.all("sole", BALLAST, -.9)
    s.save()

    s = Sheet("ballast", 2, 5402)
    s.base("body", HIDE, .3, keep=(8, 11))
    s.base("leg", HIDE, .3)
    for kind, rect in s.faces("belt").items():
        s.plate(rect, kind, HIDE, 1)
        if kind in ("front", "back"):
            for i in (3, 4):
                for j in range(2):
                    s.dot(rect, i, j, BALLAST[5 - j])
    for name in ("tasset", "tasset_side", "knee"):
        for kind, rect in s.faces(name).items():
            s.plate(rect, kind, BALLAST, .1)
            if kind in ("front", "right") and rect[2] > 2 and rect[3] > 2:
                rivets(s, rect, ((0, 0), (-1, 0)))
    s.save()


# ---------------------------------------------------------------- icons

HELMET = {
    "polarite": ["................", "................", "....pppppppp....", "...pppppppppp...", "...pppppppppp...", "..rppppppppppb..", ".rrppppppppppbb.", ".rrpssssssssPbb.",
                 ".rrpppppppppPbb.", "..rpp......ppb..", "...pp......pp...", "...pppppppppp...", "....pppppppp....", "................", "................", "................"],
    "dayglass": [".......g........", "....g..g..g.....", "....g..g..g..g..", ".g..g..g..g..g..", "..pppppppppppp..", "..pppppppppppp..", "...uuuuuuuuuu...", "...ggggggggGg...",
                 "...gGgggggggg...", "...pggggggggp...", "...pp......pp...", "...pp......pp...", "....p......p....", "................", "................", "................"],
    "nightglass": ["................", ".......pppp.....", ".....pppppppp...", "....pppppppppp..", "...ppppppppppp..", "...pppppppppppp.", "..ppuuuuuuuuppp.", "..puuuuuuuuuupp.",
                   "..puuuuuuuuuupp.", "..puuuuuuuuuupp.", "..puuuuuuuuuup..", "..ppuuuuuuuupp..", "...pp......pp...", "...p........p...", "................", "................"],
    "ballast": ["................", ".pppppppppppppp.", ".prpppppppppprp.", ".pppppppppppppp.", "...uuuuuuuuuu...", "...pppppppppp...", "...ppskskskpp...", "...ppskskskpp...",
                "...ppskskskpp...", "...ppskskskpp...", "...pppppppppp...", "..pppppppppppp..", "..prpppppppprp..", "..pppppppppppp..", "................", "................"],
}
CHEST = {
    "polarite": ["................", ".rrrr......bbbb.", "rrrrpp....ppbbbb", "rrrrpppuupppbbbb", "pppppppppppppppp", "ppp.pppppppp.ppp", ".c..srrrbbbs..c.", ".c..srrrbbbs..c.",
                 ".c..srrrbbbs..c.", ".p..pppppppp..p.", "....uuuuuuuu....", "....pppppppp....", "....pppppppp....", "................", "................", "................"],
    "dayglass": ["g.....g..g.....g", ".g....g..g....g.", "..ppp.gppg.ppp..", ".pppppppppppppp.", ".pgppppggppppgp.", ".pg.ppgGGgpp.gp.", ".pg.pgGGGGgp.gp.", ".pg.pgGGGGgp.gp.",
                 ".pp.ppgGGgpp.pp.", ".pp.uppggppu.pp.", "....uuuuuuuu....", "....uuuuuuuu....", "....pppppppp....", "................", "................", "................"],
    "nightglass": ["................", "..ppp......ppp..", ".ppppppuupppppp.", ".pppppppppppppp.", ".pppppppppppppp.", ".pp.p.pggp.p.pp.", ".uu..upggpu..uu.", ".uu..ggGGgg..uu.",
                   ".pp..ggGGgg..pp.", ".pp..upggpu..pp.", ".p...upggpu...p.", ".....uuuuuu.....", ".....p.pp.p.....", "......p..p......", "................", "................"],
    "ballast": ["....pppppppp....", "ppppprpppprppppp", "prpppppppppppprp", "pppppppppppppppp", "pppppppGGppppppp", "ssssprpGGprpssss", ".uu.ppGGGGpp.uu.", ".uu.pGGGGGGp.uu.",
                ".pp.pGGGGGGp.pp.", ".pp.pGGGGGGp.pp.", ".rp.prpppprp.pr.", ".pp.uuuuuuuu.pp.", "....pppppppp....", "....pppppppp....", "................", "................"],
}
LEGS_ICON = {
    "polarite": ["................", "...ppprrbbppp...", "...ppprrbbppp...", "...pppppppppp...", "..ppppp..ppppp..", "..ccccc..ccccc..", "..ppppp..ppppp..", "...uuu....uuu...",
                 "...ppp....ppp...", "...ppp....ppp...", "...ppp....ppp...", "...ppp....ppp...", "...uuu....uuu...", "................", "................", "................"],
    "dayglass": ["................", "...ppppggpppp...", "...ppppggpppp...", "...uuuuuuuuuu...", "..ppppp..ppppp..", "..pgpgp..pgpgp..", "..ppppp..ppppp..", "...uuu....uuu...",
                 "...ugu....ugu...", "...ppp....ppp...", "...ppp....ppp...", "...ppp....ppp...", "...ppp....ppp...", "................", "................", "................"],
    "nightglass": ["................", "...pppppppppp...", "...pppppppppp...", "..uuuuuuuuuuuu..", "..uuuuu..uuuuu..", "..uuuuu..uuuuu..", "..upupu..upupu..", "..p.pup..pup.p..",
                   "...uuu....uuu...", "...uuu....uuu...", "...uuu....uuu...", "...uuu....uuu...", "...uuu....uuu...", "................", "................", "................"],
    "ballast": ["................", "..uuuuppppuuuu..", "..uuuuppppuuuu..", "..pppppuuppppp..", ".rppppr..rppppr.", ".pppppp..pppppp.", ".pppppp..pppppp.", ".pppppp..pppppp.",
                "...uuu....uuu...", "..ppppp..ppppp..", "..ppppp..ppppp..", "...uuu....uuu...", "...uuu....uuu...", "................", "................", "................"],
}
BOOT = {
    "polarite": ["................", "................", "................", "................", "...ppp....ppp...", "...ppp....ppp...", "...pppp..pppp...", "...pppp..pppp...",
                 "...pppp..pppp...", "..ppppp..ppppp..", ".pppppp..pppppp.", ".rrrrrr..bbbbbb.", ".rrrrrr..bbbbbb.", "................", "................", "................"],
    "dayglass": ["................", "................", "................", "................", "..ppppp..ppppp..", "..ppppp..ppppp..", "...pgp....pgp...", "...pGp....pGp...",
                 "...pgp....pgp...", "..ppgp....pgpp..", ".ppppp....ppppp.", ".uuuuu....uuuuu.", "................", "................", "................", "................"],
    "nightglass": ["................", "................", "................", "................", "..ppppp..ppppp..", "..ppppp..ppppp..", "...uuu....uuu...", "...uuu....uuu...",
                   "...uuu....uuu...", "..uuuu....uuuu..", ".ppuuu....uuupp.", "pppuuu....uuuppp", "................", "................", "................", "................"],
    "ballast": ["................", "................", "................", "..ppppp..ppppp..", "..rpppr..rpppr..", "..ppppp..ppppp..", "..ppppp..ppppp..", "..uuuuu..uuuuu..",
                "..ppppp..ppppp..", ".pppppp..pppppp.", ".pppppp..pppppp.", "sssssss..sssssss", "sssssss..sssssss", "................", "................", "................"],
}
INK = {
    "polarite": {"p": GRAPHITE[3], "P": GRAPHITE[3], "u": CLOTH[3], "s": GRAPHITE[5], "r": RED[3], "b": BLUE[3], "c": COPPER[3], "k": CLOTH[0]},
    "dayglass": {"p": BRASS[3], "u": UMBER[3], "g": PANE[3], "G": PANE[5], "s": BRASS[1], "k": UMBER[0]},
    "nightglass": {"p": OBSIDIAN[3], "u": SHROUD[3], "g": (150, 136, 240), "G": (255, 255, 255), "s": OBSIDIAN[5], "k": SHROUD[0]},
    "ballast": {"p": BALLAST[3], "G": BALLAST[5], "u": HIDE[3], "s": BALLAST[1], "k": BALLAST[0], "r": RIVET},
}


def icons():
    for name in INK:
        for piece, masks in (("helmet", HELMET), ("chestplate", CHEST), ("leggings", LEGS_ICON), ("boots", BOOT)):
            mask = [(row + "." * 16)[:16] for row in masks[name]]
            S.png(tex / f"item/{name}_{piece}.png", S.icon(mask, INK[name]))


if __name__ == "__main__":
    polarite()
    dayglass()
    nightglass()
    ballast()
    icons()
    if len(sys.argv) > 1:
        for one in ("polarite", "dayglass", "nightglass", "ballast"):
            boxes.look(MODELS, one, pathlib.Path(sys.argv[1]) / f"{one}.png", glow=.8 if one == "dayglass" else 1)
    print("ore armour textures written")
