"""Generate the drawings pinned up in the first town (docs/agents/new-world.md, "The first town"), 32 pixels to a block:
Lily's coloured pencils on her bedroom walls, Peter's charcoal sketches of Claire in his barn, Guynorman's plans under
his lab, and the framed photograph of him and Theresa on his shelf (turning/Neighbour hangs that one, once he has been shown the other). Original art, all of it; the girl in Peter's sketches is a few plain lines and nobody's likeness.

    py -3 tools/generate-drawings.py            # needs Pillow
    py -3 tools/generate-drawings.py --sheet F  # also a contact sheet of them all in F

Writes assets/heroesevolved/textures/painting/<name>.png and data/heroesevolved/painting_variant/<name>.json. Blueprints hang
them with @painting:<name>:<facing>. They are not in the tag vanilla paintings are picked from, so nobody places one by hand.
"""
import json
import math
import pathlib
import random
import sys

from PIL import Image, ImageDraw, ImageFilter

ROOT = pathlib.Path(__file__).resolve().parents[1] / 'src/main/resources'
ART, DATA = ROOT / 'assets/heroesevolved/textures/painting', ROOT / 'data/heroesevolved/painting_variant'
PX, BIG = 32, 8      # pixels to a block, and how much larger it is drawn before it is made that small


class Page:
    """A sheet w x h blocks. Everything is drawn in blocks, y down."""

    def __init__(self, name, w, h, paper):
        self.w, self.h, self.s = w, h, PX * BIG
        self.rng = random.Random(name)
        self.paper = paper
        self.im = Image.new('RGB', (w * self.s, h * self.s), paper)
        self.d = ImageDraw.Draw(self.im)

    def p(self, pts):
        return [(x * self.s, y * self.s) for x, y in pts]

    def line(self, pts, color, width=.03, wobble=.008, passes=1):
        """A drawn line: a hand never goes over the same place twice."""
        for _ in range(passes):
            out = []
            for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
                n = max(2, int(math.hypot(x1 - x0, y1 - y0) / .06))
                for i in range(n):
                    t = i / n
                    out.append((x0 + (x1 - x0) * t + self.rng.gauss(0, wobble), y0 + (y1 - y0) * t + self.rng.gauss(0, wobble)))
            out.append(pts[-1])
            self.d.line(self.p(out), fill=color, width=max(1, int(width * self.s)), joint='curve')

    def curve(self, cx, cy, rx, ry, a0, a1, color, width=.03, passes=1, wobble=.004):
        n = 28
        self.line([(cx + math.cos(math.radians(a0 + (a1 - a0) * i / n)) * rx, cy + math.sin(math.radians(a0 + (a1 - a0) * i / n)) * ry) for i in range(n + 1)],
                  color, width, wobble, passes)

    def blob(self, cx, cy, rx, ry, color):
        self.d.ellipse([(cx - rx) * self.s, (cy - ry) * self.s, (cx + rx) * self.s, (cy + ry) * self.s], fill=color)

    def hatch(self, pts, color, gap=.05, width=.028, slant=.6):
        """Pencil shading inside the outline `pts`."""
        mask = Image.new('L', self.im.size, 0)
        ImageDraw.Draw(mask).polygon(self.p(pts), fill=255)
        over = self.im.copy()
        keep, self.im = self.im, over
        self.d = ImageDraw.Draw(over)
        t = -self.h
        while t < self.w + self.h:
            self.line([(t, 0), (t + self.h * slant, self.h)], color, width, .012)
            t += gap * (1 + self.rng.random() * .3)
        self.im = Image.composite(over, keep, mask)
        self.d = ImageDraw.Draw(self.im)

    def finish(self, edge, pin):
        """Down to size, with the paper's grain, a worn edge and what holds it up."""
        im = self.im.resize((self.w * PX, self.h * PX), Image.LANCZOS)
        px, W, H = im.load(), im.width, im.height
        for y in range(H):
            for x in range(W):
                g = self.rng.gauss(0, 3)
                near = min(x, y, W - 1 - x, H - 1 - y)
                k = .80 if near == 0 else .93 if near == 1 else 1
                px[x, y] = tuple(max(0, min(255, int(c * k + g))) for c in px[x, y])
        d = ImageDraw.Draw(im)
        if pin == 'tape':
            for x in (4, W - 9):
                d.rectangle([x, 0, x + 4, 2], fill=edge)
        elif pin == 'pin':
            d.rectangle([W // 2 - 1, 1, W // 2, 2], fill=edge)
        elif pin == 'frame':      # a wooden frame, lit from the top left, and the card inside it
            for i, c in enumerate(((58, 38, 26), (112, 76, 48), (88, 58, 37), (226, 216, 194))):
                d.rectangle([i, i, W - 1 - i, H - 1 - i], outline=c)
            d.line([(1, H - 2), (W - 2, H - 2), (W - 2, 1)], fill=(80, 52, 33))
        return im


INK, RED, GOLD, GREEN, BLUE, VIOLET, BROWN, GREY = (58, 52, 60), (196, 74, 62), (232, 182, 58), (74, 150, 92), (74, 116, 178), (126, 84, 168), (134, 92, 58), (128, 124, 128)
COAL, SOFT = (62, 56, 54), (128, 116, 106)


# ---------------------------------------------------------------------------------------------------- Lily's
def dome(g):
    g.hatch([(0, 0), (2, 0), (2, 1.25), (0, 1.25)], (104, 128, 176), .06, .03)
    for x, y in ((.3, .3), (1.7, .22), (.55, .62), (1.45, .5), (1.8, .75)):
        g.line([(x - .04, y), (x + .04, y)], GOLD, .025); g.line([(x, y - .04), (x, y + .04)], GOLD, .025)
    g.d.polygon(g.p([(1, .5), (2, .1), (2, .52)]), fill=(240, 214, 130))
    g.d.pieslice([.42 * g.s, .62 * g.s, 1.58 * g.s, 1.78 * g.s], 180, 360, fill=(244, 242, 234))
    g.curve(1, 1.2, .58, .58, 180, 360, INK, .035, 2)
    g.line([(.98, .64), (.98, 1.18)], INK, .03); g.line([(1.1, .64), (1.1, 1.18)], INK, .03)
    g.d.rectangle([.4 * g.s, 1.2 * g.s, 1.6 * g.s, 1.62 * g.s], fill=(178, 174, 172)); g.line([(.4, 1.2), (.4, 1.62), (1.6, 1.62), (1.6, 1.2), (.4, 1.2)], INK)
    g.blob(1, .56, .07, .07, GOLD); g.curve(1, .56, .07, .07, 0, 360, INK, .02)
    g.line([(.92, 1.62), (.92, 1.38), (1.08, 1.38), (1.08, 1.62)], BROWN, .04)
    g.line([(0, 1.68), (.6, 1.63), (1.4, 1.64), (2, 1.7)], GREEN, .07, passes=3)


def dad(g):
    g.line([(.3, 1.2), (.24, 1.8)], INK, .05); g.line([(.7, 1.2), (.76, 1.8)], INK, .05)
    g.hatch([(.26, .75), (.74, .75), (.8, 1.45), (.2, 1.45)], (214, 210, 200), .04); g.line([(.26, .75), (.2, 1.45), (.8, 1.45), (.74, .75)], INK)
    g.blob(.5, .5, .2, .24, (238, 206, 176)); g.curve(.5, .5, .2, .24, 0, 360, INK, .025)
    for a in range(-160, -10, 24):
        g.line([(.5 + math.cos(math.radians(a)) * .2, .48 + math.sin(math.radians(a)) * .22), (.5 + math.cos(math.radians(a)) * .33, .48 + math.sin(math.radians(a)) * .37)], GREY, .035)
    g.curve(.41, .5, .07, .07, 0, 360, INK, .025); g.curve(.59, .5, .07, .07, 0, 360, INK, .025); g.curve(.5, .58, .08, .06, 10, 170, RED, .025)
    g.line([(.74, .85), (.92, .6)], INK, .04); g.blob(.88, .42, .1, .1, (244, 240, 220)); g.curve(.88, .42, .1, .1, 0, 360, BROWN, .03)
    g.line([(.88, .42), (.88, .35)], INK, .02); g.line([(.88, .42), (.93, .45)], INK, .02)


def tall(g):
    g.hatch([(0, 0), (2, 0), (2, 2), (0, 2)], (188, 178, 206), .09, .025)
    for x, top in ((.5, .35), (1.05, .18), (1.55, .42)):
        g.line([(x, top + .2), (x, 1.2)], INK, .11, passes=2); g.line([(x - .03, 1.15), (x - .1, 1.85)], INK, .05); g.line([(x + .03, 1.15), (x + .1, 1.85)], INK, .05)
        g.line([(x - .05, top + .28), (x - .17, 1.25)], INK, .04); g.line([(x + .05, top + .28), (x + .17, 1.25)], INK, .04)
        g.d.rectangle([(x - .1) * g.s, top * g.s, (x + .1) * g.s, (top + .18) * g.s], fill=INK)
        g.line([(x - .07, top + .1), (x - .02, top + .1)], VIOLET, .035); g.line([(x + .02, top + .1), (x + .07, top + .1)], VIOLET, .035)
    g.line([(.1, 1.86), (1.9, 1.84)], GREEN, .06, passes=2)
    g.curve(1.82, .2, .07, .07, 180, 400, RED, .03); g.line([(1.85, .26), (1.82, .36)], RED, .03); g.blob(1.82, .43, .02, .02, RED)


def compasses(g):
    for x, y, r in ((.28, .3, .19), (.72, .32, .2), (.5, .73, .2)):
        g.blob(x, y, r, r, (246, 242, 226)); g.curve(x, y, r, r, 0, 360, BROWN, .035, 2)
        g.line([(x - .1, y + .08), (x + .11, y - .09)], RED, .04); g.blob(x, y, .02, .02, INK)


def lights(g):
    g.hatch([(0, 0), (2, 0), (2, .8), (0, .8)], (72, 84, 134), .05, .035)
    for k, c in ((0, (94, 196, 130)), (.12, (120, 214, 170)), (.24, (168, 128, 206))):
        g.line([(i / 8, .22 + k + math.sin(i * .8) * .09) for i in range(17)], c, .06, passes=2)
    for x, w, h in ((.1, .26, .2), (.42, .2, .3), (.7, .3, .16), (1.1, .22, .26), (1.4, .3, .18), (1.74, .2, .24)):
        g.d.rectangle([x * g.s, (.95 - h) * g.s, (x + w) * g.s, .95 * g.s], fill=(92, 72, 70)); g.line([(x - .03, .95 - h), (x + w / 2, .87 - h), (x + w + .03, .95 - h)], INK, .03)
        g.d.rectangle([(x + w / 2 - .03) * g.s, (1.0 - h) * g.s, (x + w / 2 + .03) * g.s, (1.06 - h) * g.s], fill=GOLD)


def cat(g):
    g.d.polygon(g.p([(.3, .85), (.32, .5), (.5, .4), (.66, .55), (.7, .85)]), fill=(208, 138, 74))
    g.hatch([(.3, .85), (.32, .5), (.5, .4), (.66, .55), (.7, .85)], BROWN, .09)
    g.blob(.42, .38, .15, .13, (214, 146, 82)); g.curve(.42, .38, .15, .13, 0, 360, INK, .02)
    g.d.polygon(g.p([(.3, .3), (.31, .14), (.41, .26)]), fill=(208, 138, 74)); g.d.polygon(g.p([(.45, .26), (.54, .14), (.55, .31)]), fill=(208, 138, 74))
    g.blob(.37, .41, .022, .03, INK); g.blob(.47, .41, .022, .03, INK)
    g.curve(.78, .72, .12, .16, 60, 260, (190, 120, 62), .05)
    for x in (.1, .3, .5, .7, .9):
        g.line([(x, .87), (x + .02, 1)], BROWN, .02)
    g.line([(0, .87), (1, .87)], BROWN, .035)
    g.line([(.2, .62), (.12, .8)], RED, .02); g.line([(.12, .8), (.17, .78)], RED, .02); g.line([(.12, .8), (.12, .74)], RED, .02)


def mill(g):
    g.line([(0, .8), (.6, .62), (1.2, .74), (2, .55)], GREEN, .05, passes=3); g.hatch([(0, .8), (.6, .62), (1.2, .74), (2, .55), (2, 1), (0, 1)], (126, 176, 96), .06)
    g.d.polygon(g.p([(.5, .68), (.56, .32), (.74, .32), (.8, .68)]), fill=(228, 220, 200)); g.line([(.5, .68), (.56, .32), (.74, .32), (.8, .68)], INK, .025); g.d.polygon(g.p([(.54, .33), (.65, .2), (.76, .33)]), fill=RED)
    for a in (20, 110, 200, 290):
        g.line([(.65, .34), (.65 + math.cos(math.radians(a)) * .27, .34 + math.sin(math.radians(a)) * .27)], BROWN, .035)
    g.curve(1.65, .28, .12, .12, 0, 360, GOLD, .05, 2)
    g.line([(.9, .82), (1.3, .86), (1.6, .74), (2, .72)], BROWN, .04)
    g.line([(1.3, .52), (1.44, .52), (1.4, .48)], BLUE, .025); g.line([(1.44, .52), (1.4, .56)], BLUE, .025)


def scarf(g):
    g.blob(.5, .42, .26, .3, BROWN); g.d.rectangle([.24 * g.s, .42 * g.s, .76 * g.s, .7 * g.s], fill=BROWN)
    g.blob(.5, .46, .18, .22, (240, 208, 180)); g.curve(.5, .46, .18, .22, 0, 360, INK, .02)
    g.blob(.43, .45, .02, .025, INK); g.blob(.57, .45, .02, .025, INK); g.curve(.5, .53, .07, .05, 15, 165, RED, .025)
    g.line([(.3, .7), (.5, .77), (.7, .7)], GOLD, .11, passes=2); g.line([(.62, .75), (.66, 1)], GOLD, .09, passes=2)


# ---------------------------------------------------------------------------------------------------- Peter's
def face(g, cx, cy, r, turn=0., shut=False, tail=1, look=0.):
    """A girl's face in a few lines: turn moves the features, tail is which side her hair is tied."""
    g.hatch([(cx - r * .95, cy - r * .2), (cx - r * .5, cy - r * 1.25), (cx + r * .5, cy - r * 1.25), (cx + r * .95, cy - r * .2), (cx + r * .6, cy - r * .55), (cx - r * .5, cy - r * .7)], SOFT, .045, .03)
    g.line([(cx - r * .72, cy - r * .3), (cx - r * .66, cy + r * .35), (cx - r * .1, cy + r * .98), (cx + r * .12, cy + r * .98), (cx + r * .66, cy + r * .35), (cx + r * .72, cy - r * .3)], COAL, .025, .005)
    g.curve(cx, cy - r * .3, r * .85, r * .95, 180, 360, COAL, .03, 2)
    g.line([(cx - r * .1, cy - r * 1.2), (cx - r * .55, cy - r * .55), (cx - r * .76, cy + r * .1)], COAL, .025); g.line([(cx - r * .05, cy - r * 1.2), (cx + r * .5, cy - r * .7), (cx + r * .78, cy + r * .1)], COAL, .025)
    for k in range(4):
        x = cx + tail * r * (.82 + k * .1)
        g.line([(cx + tail * r * .6, cy - r * .8), (x, cy - r * .3), (x - tail * r * .08, cy + r * (.9 + k * .08))], COAL if k % 2 else SOFT, .02)
    for s in (-1, 1):
        ex = cx + (s * .32 + turn) * r
        if shut:
            g.curve(ex, cy - r * .02, r * .15, r * .1, 10, 170, COAL, .025)
        else:
            g.curve(ex, cy + r * .02, r * .16, r * .11, 190, 350, COAL, .03); g.blob(ex + look * r, cy + r * .02, r * .075, r * .085, COAL)
        g.curve(ex, cy - r * .13, r * .19, r * .1, 200, 330, SOFT, .02)
    g.line([(cx + turn * r * 1.3, cy + r * .1), (cx + (turn * 1.3 + .07) * r, cy + r * .36), (cx + turn * r * 1.2, cy + r * .4)], SOFT, .02)
    g.curve(cx + turn * r * 1.2, cy + r * .58, r * .2, r * .08, 10, 170, COAL, .025)


def claire_smile(g): face(g, .47, .5, .33)
def claire_away(g): face(g, .52, .5, .33, .16, look=.03, tail=-1)
def claire_asleep(g): face(g, .47, .52, .33, -.05, True)
def claire_large(g):
    face(g, .95, .92, .68, .05)
    g.line([(.55, 1.95), (.75, 1.62), (.8, 1.5)], COAL, .03); g.line([(1.4, 1.95), (1.15, 1.62), (1.1, 1.5)], COAL, .03)
    g.hatch([(.3, 2), (.75, 1.65), (1.15, 1.65), (1.65, 2)], SOFT, .06)


def claire_back(g):
    """From behind, walking off."""
    g.blob(.5, .42, .17, .19, SOFT); g.hatch([(.33, .3), (.67, .3), (.62, .62), (.38, .62)], COAL, .04)
    for k in range(4):
        g.line([(.5, .36), (.47 + k * .03, .7), (.45 + k * .04, .98)], COAL, .025)
    g.line([(.4, .62), (.28, .75), (.24, 1.3)], COAL, .03); g.line([(.6, .62), (.72, .75), (.76, 1.3)], COAL, .03); g.line([(.28, .78), (.33, 1.3), (.67, 1.3), (.72, .78)], COAL, .03)
    g.line([(.4, 1.3), (.38, 1.8)], COAL, .05); g.line([(.6, 1.3), (.63, 1.8)], COAL, .05)
    for x in range(12):
        g.line([(x / 11, 1.95), (x / 11 + g.rng.uniform(-.04, .04), 1.62 + g.rng.random() * .12)], SOFT, .02)


def claire_hands(g):
    """Two hands, not quite reaching each other."""
    for s, x in ((1, 0), (-1, 2)):
        a = lambda u, v: (x + s * u, v)
        g.line([a(0, .38), a(.45, .42), a(.6, .36)], COAL, .03); g.line([a(0, .68), a(.42, .66), a(.58, .7)], COAL, .03)
        for k, (l, y) in enumerate(((.88, .38), (.94, .48), (.9, .57), (.8, .66))):
            g.line([a(.58, y - .02), a(l, y - (.03 if s > 0 else -.02))], COAL, .028); g.line([a(.58, y + .055), a(l, y + (.03 if s > 0 else .07))], SOFT, .02)
        g.line([a(.45, .42), a(.62, .22), a(.7, .24)], COAL, .03)
        g.hatch([a(0, .5), a(.5, .52), a(.5, .66), a(0, .68)], SOFT, .05)


def claire_eyes(g):
    for x in (.55, 1.4):
        g.curve(x, .55, .3, .2, 195, 345, COAL, .05, 2); g.curve(x, .48, .28, .18, 20, 160, SOFT, .03)
        g.blob(x, .5, .12, .13, SOFT); g.blob(x, .5, .06, .07, COAL); g.blob(x + .04, .45, .025, .025, g.paper)
        g.curve(x, .3, .34, .14, 200, 335, COAL, .04, 2)


# ---------------------------------------------------------------------------------------------------- Guynorman's
def masts(g):
    for x, k in ((.55, 0), (1.5, 1), (2.45, 2)):
        g.line([(x - .22, 1.6), (x, .35), (x + .22, 1.6)], INK, .03)
        for y in (.7, 1.0, 1.3):
            r = .22 * (y - .35) / 1.25
            g.line([(x - r, y), (x + r, y)], INK, .022); g.line([(x - r, y), (x + r * .7, y + .28)], GREY, .018)
        for r in (.14, .24):
            g.curve(x, .35, r, r, 200, 340, RED if k < 2 else GREEN, .025)
        g.curve(x, 1.62, .3, .05, 0, 360, INK, .02)
        for i in range(3):
            g.line([(x - .28, 1.76 + i * .06), (x + .28 - .12 * ((i + k) % 3), 1.76 + i * .06)], GREY, .018)
    g.line([(.7, .4), (1.35, .4)], BLUE, .02); g.line([(1.65, .4), (2.3, .4)], BLUE, .02)


def turning(g):
    g.blob(.32, .5, .2, .2, (240, 200, 90)); g.curve(.32, .5, .2, .2, 0, 360, RED, .03, 2); g.line([(.3, .34), (.35, .5), (.3, .66)], INK, .03)
    g.blob(1.5, 1.3, .24, .24, (170, 196, 206)); g.curve(1.5, 1.3, .24, .24, 0, 360, INK, .03)
    for k in range(3):
        g.line([(.52, .5 + k * .06), (.9, .68 + k * .07), (1.1, 1.0 + k * .02), (1.02, 1.4 + k * .06), (.9, 1.9)], RED, .025)
    for r in (.36, .46):
        g.curve(1.5, 1.3, r, r, 130, 300, GREEN, .025)
    g.line([(.9, 1.9), (.84, 1.78)], RED, .025); g.line([(.9, 1.9), (.98, 1.8)], RED, .025)
    for i in range(5):
        g.line([(1.2, .18 + i * .07), (1.85 - (i * 37 % 5) * .07, .18 + i * .07)], GREY, .018)


# Capitals as a hand scrawls them, in a box 1 wide and 1.5 high: each a list of strokes.
SCRAWL = {
    'A': [[(0, 1.5), (.5, 0), (1, 1.5)], [(.2, .95), (.85, .9)]], 'C': [[(.95, .25), (.6, 0), (.15, .25), (0, .8), (.2, 1.35), (.6, 1.5), (1, 1.25)]],
    'D': [[(.05, 0), (.05, 1.5), (.65, 1.35), (1, .8), (.7, .15), (0, 0)]], 'E': [[(.9, 0), (0, .05), (.05, 1.5), (.95, 1.45)], [(.05, .75), (.7, .7)]], 'G': [[(.95, .25), (.55, 0), (.1, .3), (0, .9), (.3, 1.5), (.9, 1.35), (.95, .85), (.55, .85)]],
    'H': [[(0, 0), (.05, 1.5)], [(.95, 0), (.9, 1.5)], [(.05, .8), (.92, .7)]], 'I': [[(.12, 0), (.1, 1.5)]], 'K': [[(.05, 0), (0, 1.5)], [(.95, 0), (.08, .85), (1, 1.5)]],
    'L': [[(.1, 0), (.05, 1.48), (.95, 1.4)]], 'M': [[(0, 1.5), (.1, 0), (.5, .9), (.9, 0), (1, 1.5)]], 'N': [[(0, 1.5), (.05, 0), (.9, 1.5), (.95, 0)]],
    'O': [[(.5, 0), (.1, .3), (0, .85), (.25, 1.4), (.65, 1.5), (1, 1), (.9, .35), (.5, 0)]], 'R': [[(.05, 1.5), (.05, 0), (.8, .1), (.85, .6), (.1, .8), (.95, 1.5)]],
    'S': [[(.95, .2), (.5, 0), (.08, .3), (.3, .7), (.85, .9), (.9, 1.3), (.45, 1.5), (0, 1.25)]], 'T': [[(0, .05), (1, 0)], [(.5, 0), (.5, 1.5)]],
    'W': [[(0, 0), (.25, 1.5), (.5, .6), (.75, 1.5), (1, 0)]], 'X': [[(0, 0), (.95, 1.5)], [(1, 0), (.05, 1.5)]], "'": [[(.4, -.05), (.3, .4)]],
}


def scrawl(g, text, x, y, size, color, width, gap=1.42, drop=0.):
    """`text` in big letters from (x, y), each a little off the line, and the line itself going down by `drop` a letter."""
    along = 0
    for i, letter in enumerate(text):
        dx, dy, big = g.rng.gauss(0, .05) * size, g.rng.gauss(0, .07) * size + drop * i, size * g.rng.uniform(.92, 1.1)
        for stroke in SCRAWL.get(letter, ()):
            g.line([(x + along * size * gap + dx + px * big, y + dy + py * big) for px, py in stroke], color, width, .006, 2)
        along += .55 if letter in " 'I" else 1


def shield(g):
    """What the two of them could do, worked out properly, in a tidy hand; and over the top of it all, much later, what he wants.
    He can't draw hands: there is a gap between theirs."""
    # The sun in the corner, and what comes off it.
    g.blob(.12, .3, .52, .52, (238, 206, 112)); g.curve(.12, .3, .52, .52, -90, 100, INK, .022, 2)
    for dy in (-.14, 0, .14):
        g.line([(.7, .5 + dy), (1.05, .66 + dy), (1.3, .74 + dy), (1.52, .92 + dy)], RED, .03)
    g.line([(1.42, .8), (1.54, .93), (1.36, .98)], RED, .03)
    # The world, with a sea in it, and what goes round it: half of it blue and half of it gold.
    g.blob(2.55, 1.62, .82, .82, (190, 208, 206)); g.curve(2.55, 1.62, .82, .82, 0, 360, INK, .028, 2)
    for pts in ([(2.02, 1.2), (2.3, 1.08), (2.52, 1.3), (2.36, 1.56), (2.12, 1.5), (2.02, 1.2)], [(2.62, 1.62), (2.96, 1.5), (3.1, 1.8), (2.84, 2.12), (2.66, 1.92), (2.62, 1.62)]):
        g.hatch(pts, GREEN, .05, .022); g.line(pts, GREY, .016)
    g.curve(2.55, 1.62, 1.1, 1.1, 92, 268, BLUE, .05, 2); g.curve(2.55, 1.62, 1.1, 1.1, -88, 88, GOLD, .05, 2)
    for a in range(100, 268, 24):
        x, y = 2.55 + math.cos(math.radians(a)), 1.62 + math.sin(math.radians(a))
        g.line([(x - .1 * math.cos(math.radians(a)), y - .1 * math.sin(math.radians(a))), (x + .16 * math.cos(math.radians(a)), y + .16 * math.sin(math.radians(a)))], GREY, .012)
    # The two of them on top of it, an arm each held up, and one each held out that doesn't get there.
    for x, way, color in ((2.12, 1, BLUE), (2.98, -1, GOLD)):
        g.curve(x, .5, .07, .08, 0, 360, INK, .024); g.line([(x, .58), (x, .84)], color, .045); g.line([(x - .07, 1.02), (x, .84), (x + .07, 1.02)], INK, .024)
        g.line([(x, .64), (x - way * .14, .42), (x - way * .1, .26)], INK, .024); g.line([(x, .64), (x + way * .24, .7)], INK, .024)
    # The sums, in rows down the side.
    for i in range(9):
        g.line([(.14, 1.12 + i * .13), (.14 + g.rng.uniform(.5, 1.02), 1.12 + i * .13)], GREY, .014, .02)
    for i in range(4):
        g.line([(3.5, .2 + i * .12), (3.5 + g.rng.uniform(.2, .4), .2 + i * .12)], GREY, .014, .02)
    g.line([(2.36, .12), (2.76, .13)], GREY, .014, .02)
    # And then this, with the side of a black crayon.
    black = (34, 24, 28)
    scrawl(g, "SIX O'CLOCK", .24, .9, .28, black, .075, 1.36, .012)
    scrawl(g, "THAT'S ALL I WANT", .2, 1.56, .17, black, .05, 1.5, -.004)
    scrawl(g, "SIX O'CLOCK", .46, 1.96, .24, black, .06, 1.42, .006)
    scrawl(g, 'AND HER COMING IN', .26, 2.5, .16, black, .05, 1.5, .006)


def figure(g, x, top, lean=0.):
    g.curve(x, top + .1, .08, .1, 0, 360, INK, .025); g.line([(x, top + .2), (x + lean, top + .5)], INK, .03)
    g.line([(x + lean, top + .5), (x + lean - .1, top + .8)], INK, .03); g.line([(x + lean, top + .5), (x + lean + .1, top + .8)], INK, .03)


def notes(g, x, y, n=3, w=.35):
    for i in range(n):
        g.line([(x, y + i * .055), (x + w * (1 - (i * 37 % 5) * .1), y + i * .055)], GREY, .016)


def subject_fire(g):
    figure(g, .42, .12); g.line([(.42, .36), (.68, .3)], INK, .03); g.line([(.42, .36), (.24, .5)], INK, .03)
    for c, r in ((RED, .1), (GOLD, .055)):
        g.d.polygon(g.p([(.74 - r, .32), (.74, .32 - r * 2.2), (.74 + r, .32), (.74, .32 + r)]), fill=c)
    notes(g, .58, .72)


def subject_flight(g):
    figure(g, .5, .08, .04); g.line([(.5, .32), (.28, .22)], INK, .03); g.line([(.5, .32), (.74, .22)], INK, .03)
    for x in (.36, .5, .64):
        g.line([(x, 1.35), (x, 1.05)], BLUE, .025); g.line([(x - .04, 1.12), (x, 1.05), (x + .04, 1.12)], BLUE, .025)
    g.line([(.15, 1.4), (.85, 1.4)], INK, .025); g.line([(.12, .95), (.12, 1.4)], GREY, .018); notes(g, .3, 1.6, 4, .45)


def subject_bolt(g):
    figure(g, .3, .12); g.line([(.3, .36), (.48, .34)], INK, .03); g.line([(.3, .36), (.14, .5)], INK, .03)
    g.line([(.5, .34), (.62, .26), (.66, .4), (.8, .3), (.92, .42)], BLUE, .035); notes(g, .52, .68)


def subject_blood(g):
    """A map of somebody: heart, lines, question marks."""
    figure(g, .5, .25); g.curve(.5, .72, .42, .6, 0, 360, GREY, .015); g.blob(.52, .58, .04, .045, RED)
    for a in (-150, -90, -30, 30, 150):
        g.line([(.52, .58), (.52 + math.cos(math.radians(a)) * .33, .58 + math.sin(math.radians(a)) * .42)], RED, .015)
    notes(g, .2, 1.5, 6, .6)


# ---------------------------------------------------------------------------------------------------- the photograph
def flowers(g):
    """The day by the flower stall: the two of them laughing at something past the camera. Faded, as it is thirty years old."""
    s = g.s
    g.d.rectangle([0, 0, s, s], fill=(196, 178, 142))
    g.d.rectangle([0, .10 * s, s, .24 * s], fill=(214, 200, 168))                          # the awning, striped
    for i in range(6):
        g.d.rectangle([(i * .18) * s, .10 * s, (i * .18 + .09) * s, .24 * s], fill=(164, 92, 74))
    for i in range(46):                                                                    # what is on the stall
        x, y = g.rng.uniform(.05, .95), g.rng.uniform(.30, .72)
        g.blob(x, y, .035, .035, g.rng.choice(((190, 84, 76), (222, 174, 84), (226, 206, 190), (150, 98, 140), (96, 118, 74), (110, 128, 82))))
    skin, dark = (222, 184, 150), (64, 46, 40)
    # Him: tall, grey at the sides already, spectacles, a brown jacket.
    g.d.polygon(g.p([(.12, 1), (.17, .70), (.30, .62), (.45, .62), (.55, .72), (.56, 1)]), fill=(116, 92, 70))
    g.d.polygon(g.p([(.32, .62), (.43, .62), (.38, .80)]), fill=(224, 214, 196))
    g.blob(.375, .44, .125, .17, (104, 88, 76)); g.blob(.38, .48, .105, .145, skin)
    # Her: dark curls, the mustard cardigan, her head against his shoulder.
    g.d.polygon(g.p([(.47, 1), (.50, .80), (.61, .72), (.76, .72), (.88, .82), (.91, 1)]), fill=(206, 154, 52))
    g.d.polygon(g.p([(.62, .72), (.74, .72), (.68, .92)]), fill=(232, 222, 206))
    for dx, dy, r in ((-.11, -.02, .08), (-.06, -.12, .085), (.04, -.13, .085), (.11, -.05, .085), (.12, .06, .075), (-.12, .08, .07), (.11, .14, .06), (-.11, .15, .055)):
        g.blob(.67 + dx, .55 + dy, r, r, dark)
    g.blob(.67, .57, .095, .125, skin)
    for x, y in ((.34, .46), (.42, .46), (.64, .56), (.71, .56)):                          # eyes screwed up, laughing
        g.d.arc([(x - .022) * s, (y - .02) * s, (x + .022) * s, (y + .025) * s], 180, 360, fill=dark, width=int(.018 * s))
    for x, y in ((.38, .545), (.675, .635)):
        g.d.chord([(x - .042) * s, (y - .035) * s, (x + .042) * s, (y + .035) * s], 0, 180, fill=(246, 240, 228), outline=(150, 84, 70), width=int(.01 * s))


PAPER, KRAFT, GRAPH = (240, 234, 218), (206, 186, 154), (226, 224, 206)
SHEETS = {
    # name: (wide, high, paper, what holds it up, how it is drawn, title, author)
    'lily_dome': (2, 2, PAPER, 'tape', dome, 'Home', 'Lily'), 'lily_dad': (1, 2, PAPER, 'tape', dad, 'Dad, Talking', 'Lily'),
    'lily_tall': (2, 2, PAPER, 'tape', tall, 'What Mr. Pell Says He Saw', 'Lily'), 'lily_compasses': (1, 1, PAPER, 'pin', compasses, 'All of Them', 'Lily'),
    'lily_lights': (2, 1, PAPER, 'tape', lights, 'Tuesday Night', 'Lily'), 'lily_cat': (1, 1, PAPER, 'pin', cat, 'Nothing There', 'Lily'),
    'lily_mill': (2, 1, PAPER, 'tape', mill, 'Past the Mill', 'Lily'), 'lily_scarf': (1, 1, PAPER, 'pin', scarf, 'Me', 'Lily'),
    'claire_smile': (1, 1, KRAFT, 'pin', claire_smile, 'Claire, First Year', 'Peter'), 'claire_away': (1, 1, KRAFT, 'pin', claire_away, 'Claire, Third Year', 'Peter'),
    'claire_asleep': (1, 1, KRAFT, 'pin', claire_asleep, 'Claire, Fourth Year', 'Peter'), 'claire_large': (2, 2, KRAFT, 'tape', claire_large, 'Claire, Ninth Year', 'Peter'),
    'claire_back': (1, 2, KRAFT, 'pin', claire_back, 'Claire, Walking', 'Peter'), 'claire_hands': (2, 1, KRAFT, 'tape', claire_hands, 'I Had Her by the Arm', 'Peter'),
    'claire_eyes': (2, 1, KRAFT, 'tape', claire_eyes, 'Before I Forget', 'Peter'),
    'guynorman_photograph': (1, 1, PAPER, 'frame', flowers, 'The Flower Stall', 'Guynorman'),
    'plan_masts': (3, 2, GRAPH, 'tape', masts, 'Three of Them', 'Guynorman'), 'plan_turning': (2, 2, GRAPH, 'tape', turning, 'How It Is Turned', 'Guynorman'),
    'plan_shield': (4, 3, GRAPH, 'tape', shield, 'The Two Who Can Stop It', 'Guynorman'),
    'subject_fire': (1, 1, GRAPH, 'pin', subject_fire, 'Subject, Burning', 'Guynorman'), 'subject_flight': (1, 2, GRAPH, 'pin', subject_flight, 'Subject, Off the Ground', 'Guynorman'),
    'subject_bolt': (1, 1, GRAPH, 'pin', subject_bolt, 'Subject, Lit', 'Guynorman'), 'subject_blood': (1, 2, GRAPH, 'pin', subject_blood, 'Where Is It Kept?', 'Guynorman'),
}
HOLD = {'frame': None, 'tape': (222, 210, 168), 'pin': (170, 58, 52)}


def main():
    made = []
    for name, (w, h, paper, pin, draw, title, author) in SHEETS.items():
        g = Page(name, w, h, paper)
        if paper == GRAPH:
            for i in range(1, w * 8):
                g.d.line(g.p([(i / 8, 0), (i / 8, h)]), fill=(206, 210, 200), width=6)
            for i in range(1, h * 8):
                g.d.line(g.p([(0, i / 8), (w, i / 8)]), fill=(206, 210, 200), width=6)
        draw(g)
        im = g.finish(HOLD[pin], pin)
        im.save(ART / f'{name}.png')
        (DATA / f'{name}.json').write_text(json.dumps({'asset_id': f'heroesevolved:{name}', 'width': w, 'height': h}, indent=2) + '\n', encoding='utf-8', newline='\n')
        made.append((name, im))
    # Their names and authors, in the language file beside the other paintings'.
    lang = ROOT / 'assets/heroesevolved/lang/en_us.json'
    text = lang.read_text(encoding='utf-8')
    words = json.loads(text)
    new = {f'painting.heroesevolved.{n}.{k}': v for n, s in SHEETS.items() for k, v in (('title', s[5]), ('author', s[6])) if words.get(f'painting.heroesevolved.{n}.{k}') != v}
    if new:
        for k, v in new.items():
            assert k not in words, f'{k} is in the language file with other words: change it there'
        end = text.rstrip().rstrip('}').rstrip()
        text = end + ',\n' + ',\n'.join(f'  {json.dumps(k)}: {json.dumps(v)}' for k, v in new.items()) + '\n}\n'
        json.loads(text)
        lang.write_text(text, encoding='utf-8', newline='\n')
    if '--sheet' in sys.argv:
        sheet = Image.new('RGB', (1100, 760), (90, 70, 52))
        x = y = 10
        row = 0
        for name, im in made:
            im = im.resize((im.width * 3, im.height * 3), Image.NEAREST)
            if x + im.width > 1090:
                x, y, row = 10, y + row + 10, 0
            sheet.paste(im, (x, y)); x += im.width + 10; row = max(row, im.height)
        sheet.save(sys.argv[sys.argv.index('--sheet') + 1])
    print(f'PASS: {len(made)} drawings')


if __name__ == '__main__':
    main()
