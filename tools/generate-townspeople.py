"""The skins of everyone who fills a scene, 64 x 64, drawn as the people in the story are (tools/generate-companion-skins.py, whose
brushes these are: read its notes first).

    py -3 tools/generate-townspeople.py                 writes the skins
    py -3 tools/generate-townspeople.py --sheet out.png  also draws them from before and behind, to look at

  civilian_00 to 47   the crowd (story/actor/CivilianEntity, CROWD): Odessa's people, the towns' and the lighthouse's
                      (reborn/CountedGeometry.LOOKS). TOWN below says who each is: change a word there and a jumper is another colour
  civilian_51 to 53   Ned, Arlo and Wendell, Noonday's survey men (reborn/ColdRoom)
  officer_0 to 5      a town's police (town/PoliceOfficerEntity)
  meridian_guard_0-3  Noonday's guards (outpost/MeridianGuard)
  director            the Director; his staff and his bar are tools/generate-director.py's
Looks 48 to 50, the Asylum's people, are tools/GenerateAsylumSkins.java's.

Someone's look number is saved in worlds and named in scenes, so a number keeps its person: the same clothes, hair and face, however
they are drawn. All are on the wide-armed layout, women too, because one renderer draws the whole crowd.
"""
import importlib.util
import math
import sys
from pathlib import Path

TOOLS = Path(__file__).resolve().parent


def load(name):
    spec = importlib.util.spec_from_file_location(name.replace('-', '_'), TOOLS / f'{name}.py')
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


paint = load('generate-companion-skins')
Skin, Ramp, rgb, mix = paint.Skin, paint.Ramp, paint.rgb, paint.mix
HEAD, BODY, RARM, LARM = paint.HEAD, paint.BODY, paint.RARM, paint.LARM
cover, caps, torso, ends, limb, folds, ELBOW, KNEE = paint.cover, paint.caps, paint.torso, paint.ends, paint.limb, paint.folds, paint.ELBOW, paint.KNEE
grid, strand, skull, hair_over, mirrored, curl = paint.grid, paint.strand, paint.skull, paint.hair_over, paint.mirrored, paint.curl
WHITE, CREAM, GOLD, SILVER, BAG, BOOT, CANVAS, UMBER, SIDE = (
    paint.WHITE, paint.CREAM, paint.GOLD, paint.SILVER, paint.BAG, paint.BOOT, paint.CANVAS, paint.UMBER, paint.SIDE)


# ------------------------------------------------------------------ what people are made of

def tones(*colours):
    made = Ramp()
    made.tones = [tuple(max(0, min(255, round(v))) for v in c) for c in colours]
    return made


def dyed(r, g, b):
    """Six tones of a cloth from its one colour: the shadows lean to blue, the lights to the sun. A pale cloth is mostly light already."""
    c, night, sun = (r, g, b), (22, 26, 54), (255, 248, 228)

    def dark(k):
        return mix(tuple(v * k for v in c), night, .16 * (1 - k))
    if min(c) > 165:
        return tones(dark(.52), dark(.68), dark(.83), dark(.92), c, mix(c, (255, 255, 255), .45))
    return tones(dark(.4), dark(.6), dark(.83), c, mix(c, sun, .11), mix(c, sun, .3))


def flesh(r, g, b):
    """Six tones of skin; the colour given is the lit cheek's. The shadows go red, less so on dark skin."""
    c = (r, g, b)
    deep = 1 if r > 160 else .6
    shades = [tuple(v * k * (1 - deep * (1 - k) * w) for v, w in zip(c, (0, .75, .9))) for k in (.72, .83, .91, .965)]
    return tones(*shades, c, mix(c, (255, 226, 190), .34 if r > 160 else .2))


SKIN = {'porcelain': flesh(246, 214, 190), 'fair': flesh(236, 196, 166), 'peach': flesh(222, 178, 142), 'olive': flesh(204, 156, 118),
        'tawny': flesh(176, 124, 88), 'brown': flesh(150, 100, 68), 'umber': flesh(116, 76, 52), 'ebony': flesh(88, 58, 40)}
HAIR = {'black': Ramp('0d0a0c', '161214', '211b1c', '2f2728', '443a3a', '625452'), 'dark': Ramp('1a100c', '291a13', '3a281c', '4d3626', '664a35', '876549'),
        'brown': Ramp('2a1a12', '3f281b', '563a27', '6d4a31', '886042', 'a97f5b'), 'light': Ramp('483019', '634526', '7f5b36', '967046', 'b08a5b', 'cda978'),
        'blonde': Ramp('80602c', 'a37f42', 'c39e5b', 'd9b672', 'ead091', 'f8e8b9'), 'red': Ramp('4a1b0d', '6d2a12', '8f3d1a', 'ae5528', 'cc7338', 'e79a5c'),
        'grey': Ramp('57534f', '6f6b66', '88847e', '9f9b94', 'b8b4ad', 'd5d1ca'), 'white': Ramp('8d8b8a', 'a9a7a4', 'c4c2bd', 'dad8d2', 'ebe9e4', 'faf9f5')}
EYES = {'brown': rgb('5a3a24'), 'dark': rgb('3a2418'), 'blue': rgb('46688c'), 'green': rgb('547446'), 'amber': rgb('7a5c32')}
CLOTH = {'red': dyed(196, 54, 50), 'blue': dyed(46, 78, 140), 'green': dyed(52, 118, 84), 'cream': dyed(226, 222, 210), 'yellow': dyed(232, 192, 70),
         'purple': dyed(120, 70, 130), 'charcoal': dyed(64, 64, 70), 'orange': dyed(220, 120, 60), 'sky': dyed(110, 160, 196), 'maroon': dyed(150, 40, 60),
         'olive': dyed(90, 110, 60), 'pink': dyed(240, 160, 170), 'tan': dyed(170, 150, 120), 'teal': dyed(40, 140, 150),
         'ink': dyed(50, 53, 68), 'taupe': dyed(114, 99, 82), 'wine': dyed(124, 40, 48), 'shirt': dyed(174, 199, 228), 'jean jacket': dyed(84, 112, 160)}
LEGS = {'denim': dyed(56, 80, 124), 'navy': dyed(38, 52, 86), 'khaki': dyed(188, 166, 122), 'black': dyed(44, 44, 50), 'grey': dyed(110, 110, 116),
        'brown': dyed(98, 75, 54), 'moss': dyed(70, 90, 70), 'washed': dyed(130, 150, 178)}
SHOES = {'white': WHITE, 'black': Ramp('08080a', '101013', '1a1a1e', '27272c', '3c3c43', '5d5d66'), 'brown': Ramp('2b190e', '422716', '5c3820', '774b2c', '93623d', 'b48357'),
         'grey': dyed(140, 141, 148), 'red': dyed(170, 54, 48), 'blue': dyed(60, 80, 140)}

# How cloth hangs on a body: three ways of it, each drawn the other way about for the next three people.
HANG = [
    {'front': {(1, 5): -.2, (2, 6): -.2, (3, 6): -.16, (2, 5): .14, (6, 3): -.18, (5, 4): -.18, (6, 4): .14, (6, 8): -.18, (5, 9): -.18, (5, 8): .14, (1, 9): -.16, (2, 9): -.16},
     'back': {(2, 4): -.18, (3, 5): -.18, (3, 4): .12, (5, 7): -.18, (4, 8): -.18, (5, 8): .14, (1, 9): -.16}, 'left': {(1, 5): -.18, (2, 6): -.18, (2, 5): .14, (1, 9): -.16}},
    {'front': {(6, 5): -.2, (5, 6): -.2, (4, 6): -.14, (5, 5): .14, (1, 3): -.16, (2, 4): -.16, (2, 3): .12, (2, 8): -.18, (3, 9): -.18, (3, 8): .14, (6, 9): -.16},
     'back': {(5, 4): -.18, (4, 5): -.18, (4, 4): .12, (1, 6): -.16, (2, 7): -.18, (2, 6): .14, (6, 9): -.18, (5, 9): -.14}, 'left': {(2, 4): -.18, (1, 5): -.18, (2, 8): -.16, (1, 4): .12}},
    {'front': {(3, 4): -.14, (2, 5): -.18, (1, 6): -.18, (2, 6): .14, (6, 6): -.18, (5, 7): -.18, (6, 7): .14, (4, 9): -.18, (3, 10): -.14, (1, 9): .12},
     'back': {(1, 4): -.16, (2, 5): -.16, (5, 5): -.18, (6, 6): -.16, (5, 6): .14, (3, 8): -.18, (2, 9): -.16, (3, 9): .12}, 'left': {(1, 7): -.18, (2, 8): -.18, (1, 8): .14, (2, 4): -.14}}]


class Person:
    """Someone to draw: a skin, a head of hair and a face, and the number that decides how their clothes hang."""

    def __init__(self, number, skin, hair, eyes=None, woman=False, old=False, face='', beard=None):
        self.number, self.skin, self.hair, self.eyes = number, skin, hair, eyes
        self.woman, self.old, self.face, self.beard = woman, old, face.split(), beard
        self.hang, self.flip = HANG[number % 3], number // 3 % 2 == 1

    def crease(self, side, x, y):
        table = self.hang['left' if side == 'right' else side]
        return table.get((7 - x if self.flip and side in ('front', 'back') else x, y), 0)


# ------------------------------------------------------------------ bodies, and what covers them

ARM = {('front', 1, 6): .14, ('outer', 1, 6): .12, ('outer', 2, 7): -.1, ('front', 2, 8): -.12, ('back', 1, 6): -.16, ('back', 2, 5): .12, ('inner', 1, 6): -.14,
       ('outer', 1, 8): -.1, ('outer', 1, 2): .12, ('front', 1, 2): .12, ('outer', 2, 4): -.1, ('front', 0, 4): -.1}
SHIN = {('front', 1, 5): .16, ('front', 2, 5): .12, ('front', 1, 6): -.12, ('front', 2, 6): -.16, ('back', 1, 7): .14, ('back', 2, 7): .12, ('back', 1, 5): -.14, ('back', 2, 5): -.14,
        ('front', 1, 8): .1, ('outer', 1, 7): .1, ('outer', 2, 9): -.1}
ROUND = {'front': 0, 'outer': 4, 'back': 8, 'inner': 12}           # where each side of a limb falls in a pattern that runs round it

# Creases in cloth that hangs straight: a pair at the knee and a pair where it meets the shoe, not a working pair's scatter.
PLAIN = {('front', 0, 5): -.2, ('front', 1, 5): -.2, ('front', 2, 8): -.2, ('front', 3, 8): -.2, ('outer', 2, 5): -.2, ('outer', 3, 5): -.2, ('outer', 0, 8): -.2,
         ('back', 1, 5): -.2, ('back', 2, 5): -.2, ('back', 2, 8): -.2, ('back', 1, 4): .14}


def bare_arms(s, p):
    cover(s, 'arm', 0, 0, 11, lambda w, sd, i, y, v, n: p.skin(v + .14 + ARM.get((sd, i, y), 0) - (.16 if y == 11 and i % 2 else 0)))
    caps(s, 'arm', 0, lambda i, y: p.skin(.8), lambda i, y: p.skin(.36))


def bare_legs(s, p, tights=False):
    tone = (lambda v: mix(p.skin(v), (38, 34, 40), .58)) if tights else p.skin
    cover(s, 'leg', 0, 0, 11, lambda w, sd, i, y, v, n: tone(v + .1 + SHIN.get((sd, i, y), 0)))
    caps(s, 'leg', 0, lambda i, y: tone(.4), None)
    return tone


def sleeves(s, p, c, to, pattern=lambda side, i, y: 0, lift=.06):
    cover(s, 'arm', 0, 0, to, lambda w, sd, i, y, v, n: c(v + lift + folds(ELBOW, w, sd, i, y + (1 if to < 6 else 0)) + pattern(sd, i, y)))
    caps(s, 'arm', 0, lambda i, y: c(.8), None)


def short_sleeves(s, p, c, to, band=-.1):
    """Cut wide, with a hem."""
    sleeves(s, p, c, to)
    cover(s, 'arm', 0, to + 1, to + 1, lambda w, sd, i, y, v, n: p.skin(v - .04))              # in the sleeve's shade
    cover(s, 'arm', 1, to - 1, to, lambda w, sd, i, y, v, n: c(v + (.12 if y == to - 1 else band)))


def body(s, p, c, y1=11, pattern=lambda side, x, y: 0, lift=.06):
    torso(s, 0, 0, y1, lambda sd, x, y, v: c(v + lift + p.crease(sd, x, y) + pattern(sd, x, y) - (.12 if sd == 'back' and y == 2 else 0)))
    ends(s, 0, lambda x, y: c(.76), lambda x, y: c(.1))


def neck(s, p, *rows):
    """A throat in an open collar: how far each row is open, and its shade."""
    for y, (x0, x1) in enumerate(rows):
        for x in range(x0, x1 + 1):
            s.put(BODY, 0, 'front', x, y, p.skin((.62 if x in (3, 4) else .42) - .06 * y + (.06 if x == 3 else 0)))


def hem(s, p, c, ribbed=False):
    """The bottom of something worn outside the trousers, standing off them."""
    if ribbed:
        torso(s, 1, 10, 11, lambda sd, x, y, v: c(v + (.16 if x % 2 else -.1) + (.06 if y == 10 else -.06)))
    else:
        torso(s, 1, 10, 11, lambda sd, x, y, v: None if y == 11 and (x * 3 + p.number + (sd == 'back')) % 7 == 0 else c(v + (.12 if y == 10 else -.1)))


def belt(s, p, leather, buckle=GOLD):
    torso(s, 0, 11, 11, lambda sd, x, y, v: buckle(.8) if sd == 'front' and x == 3 else buckle(.45) if sd == 'front' and x == 4 else leather(v + .02))


def rib_cuffs(s, c):
    cover(s, 'arm', 1, 8, 9, lambda w, sd, i, y, v, n: c(v + (.2 if i % 2 else -.06) - (.06 if y == 9 else 0)))


# ------------------------------------------------------------------ tops

def tee(colour, ring=False):
    def wear(s, p):
        c = CLOTH[colour]
        body(s, p, c)
        neck(s, p, (2, 5), (3, 4))
        for x, y, v in ((1, 0, .9), (6, 0, .85), (2, 1, .9), (5, 1, .85), (3, 2, .22), (4, 2, .28)):
            s.put(BODY, 0, 'front', x, y, c(v))
        if ring:
            for y, row in enumerate(['.##.', '#..#', '#..#', '.##.']):
                for x, letter in enumerate(row):
                    if letter == '#':
                        s.put(BODY, 0, 'front', 2 + x, 4 + y, WHITE(.95 - .12 * y))
        short_sleeves(s, p, c, 3)
        hem(s, p, c)
    return wear


def polo(colour, tucked=False):
    def wear(s, p):
        c = CLOTH[colour]
        body(s, p, c)
        neck(s, p, (2, 5), (3, 4), (3, 4))
        for y in (1, 2, 3, 4):
            s.put(BODY, 0, 'front', 5, y, c(.92 - .04 * y))
            s.put(BODY, 0, 'front', 2, y, c(.2))
        for x in (3, 4):
            s.put(BODY, 0, 'front', x, 3, c(.12))
            s.put(BODY, 0, 'front', x, 4, c(.3))
        s.put(BODY, 0, 'front', 5, 2, WHITE(.75))
        s.put(BODY, 0, 'front', 5, 4, WHITE(.75))
        for x, y, v in ((0, 0, .5), (1, 0, .7), (2, 0, .3), (5, 0, .3), (6, 0, .7), (7, 0, .5), (1, 1, .28), (2, 1, .16), (5, 1, .16), (6, 1, .28)):
            s.put(BODY, 1, 'front', x, y, c(v))                                             # a darker collar, lying down
        torso(s, 1, 0, 1, lambda sd, x, y, v: c(v - (.04 if y == 0 else .3)), ('back', 'left', 'right'))
        short_sleeves(s, p, c, 4, -.3)
        if tucked:
            belt(s, p, BAG)
            torso(s, 1, 9, 10, lambda sd, x, y, v: c(v + (.16 if y == 9 else -.12)) if y == 9 or (x + (sd == 'back')) % 5 else None)
        else:
            hem(s, p, c)
    return wear


def shirt(tie, leather=BAG):
    """A pale blue work shirt, buttoned up, and a tie."""
    def wear(s, p):
        c, t = CLOTH['shirt'], CLOTH[tie]
        body(s, p, c, lift=.12)
        for y in range(0, 11):
            for x in (3, 4):
                if y == 10 and x == 4:
                    continue
                stripe = -.16 if (x + y) % 3 == 0 and y > 1 else 0
                s.put(BODY, 0, 'front', x, y, t((.34 if y == 1 else .62 if y == 0 else .66 - .02 * y) + stripe - (.12 if x == 4 else 0)))
            if y > 1:
                s.put(BODY, 0, 'front', 5, y, c(.46))                                        # the tie's shadow
        s.put(BODY, 0, 'front', 4, 10, c(.46))
        for x in (5, 6):                                                                      # a breast pocket
            s.put(BODY, 0, 'front', x, 3, c(.95))
            s.put(BODY, 0, 'front', x, 4, c(.34))
        s.put(BODY, 0, 'front', 6, 5, c(.5))
        for x, y, v in ((0, 0, .7), (1, 0, .95), (2, 0, .8), (5, 0, .8), (6, 0, .95), (7, 0, .7), (1, 1, .6), (2, 1, 1), (5, 1, 1), (6, 1, .6), (2, 2, .7), (5, 2, .62)):
            s.put(BODY, 1, 'front', x, y, c(v))
        torso(s, 1, 0, 0, lambda sd, x, y, v: c(v + .2), ('back', 'left', 'right'))
        belt(s, p, leather, SILVER)
        torso(s, 1, 9, 10, lambda sd, x, y, v: None if sd == 'front' and x in (3, 4) or y == 10 and (x + p.number) % 3 == 0 else c(v + (.2 if y == 9 else -.04)))
        sleeves(s, p, c, 9, lift=.12)
        cover(s, 'arm', 1, 8, 9, lambda w, sd, i, y, v, n: SILVER(.5) if sd == 'outer' and i == 3 and y == 9 else c(v + (.3 if y == 8 else .14)))
    return wear


def hoodie(colour):
    def wear(s, p):
        c = CLOTH[colour]
        body(s, p, c)
        neck(s, p, (3, 4))
        for x, y, v in ((2, 0, .1), (5, 0, .1), (3, 1, .14), (4, 1, .18)):
            s.put(BODY, 0, 'front', x, y, c(v))
        # The hood: down on the shoulders, its mouth round the throat, the rest of it hanging behind.
        for x, y, v in ((0, 0, .7), (1, 0, .9), (6, 0, .9), (7, 0, .7), (0, 1, .5), (1, 1, .74), (2, 1, .9), (5, 1, .9), (6, 1, .74), (7, 1, .5), (2, 2, .3), (3, 2, .62), (4, 2, .62), (5, 2, .3)):
            s.put(BODY, 1, 'front', x, y, c(v))
        torso(s, 1, 0, 1, lambda sd, x, y, v: c(v + (.26 if y == 0 else 0)), ('left', 'right'))
        for y, row in enumerate(['########', '########', '.######.', '..####..']):
            for x, letter in enumerate(row):
                if letter == '#':
                    s.put(BODY, 1, 'back', x, y, c({0: .78, 1: .6, 2: .42, 3: .24}[y] + (.12 if x in (2, 5) else -.14 if x in (3, 4) and y in (1, 2) else 0)))
        for x, y1 in ((2, 5), (5, 4)):                                                        # the strings, never even
            for y in range(3, y1 + 1):
                s.put(BODY, 1, 'front', x, y, WHITE(.9 if y < y1 else .45))
        # The pocket, sewn on, its two mouths dark.
        for y, row in enumerate(['..####..', '.######.', '.######.', '.######.']):
            for x, letter in enumerate(row):
                if letter == '#':
                    s.put(BODY, 1, 'front', x, 6 + y, c(.2 if (x, y) in ((1, 1), (6, 1), (1, 2), (6, 2)) else .74 if y == 0 else .56 - .04 * y))
        hem(s, p, c, True)
        sleeves(s, p, c, 9)
        rib_cuffs(s, c)
    return wear


def sweater(colour, band=None):
    """Knitted, a band of pattern round the chest and the arms: in cream, or the wool's own lighter shade."""
    def wear(s, p):
        c = CLOTH[colour]
        b = CLOTH[band] if band else tones(*(mix(t, (255, 246, 228), .34) for t in c.tones))

        def stitch(x, y):
            return .05 if (x + y) % 2 else -.03

        def knit(sd, x, y, v):
            at = x + {'front': 0, 'left': 8, 'back': 12, 'right': 20}[sd]
            v += .04 + stitch(x, y)
            if y == 3:
                return b(v + .1) if at % 4 == 1 else c(v)
            if y == 4:
                return b(v + .16)
            if y == 5:
                return b(v + .1) if at % 4 != 3 else c(v)
            if y == 6:
                return c(v - .18)
            return c(v + p.crease(sd, x, y))
        torso(s, 0, 0, 11, knit)
        ends(s, 0, lambda x, y: c(.76), lambda x, y: c(.1))
        neck(s, p, (2, 5))
        for x, y, v in ((1, 0, .85), (6, 0, .8), (2, 1, .82), (3, 1, .5), (4, 1, .76), (5, 1, .48), (2, 0, .3), (5, 0, .3)):
            s.put(BODY, 1, 'front', x, y, c(v))                                               # a round neck, ribbed
        torso(s, 1, 0, 0, lambda sd, x, y, v: c(v + (.2 if x % 2 else 0)), ('back', 'left', 'right'))
        hem(s, p, c, True)

        def arm(w, sd, i, y, v, n):
            at = i + ROUND[sd]
            v += .06 + stitch(i, y)
            return b(v + .14) if y == 4 or y == 5 and at % 4 != 3 else c(v - .2) if y == 6 else c(v + folds(ELBOW, w, sd, i, y))
        cover(s, 'arm', 0, 0, 9, arm)
        caps(s, 'arm', 0, lambda i, y: c(.8), None)
        rib_cuffs(s, c)
    return wear


def open_front(s, p, c, gap, pattern=lambda side, x, y: 0, edge=.2, y1=11):
    """Something worn open over something else, standing off it: gap(y) is the first and last pixel left open."""
    def cloth(sd, x, y, v):
        if sd == 'front':
            x0, x1 = gap(y)
            if x0 <= x <= x1:
                return None
            if x in (x0 - 1, x1 + 1):
                return c(v + edge)
        return c(v + .06 + p.crease(sd, x, y) + pattern(sd, x, y))
    torso(s, 1, 0, y1, cloth)


def blazer(jacket, under):
    def wear(s, p):
        c, u = CLOTH[jacket], CLOTH[under]
        body(s, p, u, lift=.1)
        neck(s, p, (3, 4), (3, 3))
        for y in range(2, 7):
            s.put(BODY, 0, 'front', 3, y, u(.86))                                             # the shirt's front, and its buttons
            s.put(BODY, 0, 'front', 4, y, u(.4) if y % 2 else SILVER(.8))
        gap = {0: (2, 5), 1: (2, 5), 2: (2, 5), 3: (2, 5), 4: (3, 4), 5: (3, 4), 6: (3, 3)}
        open_front(s, p, c, lambda y: gap.get(y, (9, 9)), edge=.1)
        for x, y, v in ((1, 0, .72), (6, 0, .72), (1, 1, .84), (6, 1, .84), (0, 1, .2), (7, 1, .2), (1, 2, .3), (6, 2, .3), (1, 3, .8), (6, 3, .8), (2, 4, .84), (5, 4, .84), (2, 5, .8), (5, 5, .8),
                        (1, 4, .26), (6, 4, .26), (1, 5, .3), (6, 5, .3), (2, 6, .28), (4, 6, .8)):
            s.put(BODY, 1, 'front', x, y, c(v))                                               # lapels, notched
        for y in range(7, 12):
            s.put(BODY, 1, 'front', 4, y, c(.2))                                              # where it laps over
        for y in (7, 9):
            s.put(BODY, 1, 'front', 3, y, GOLD(.5))
        for x in (0, 1, 6, 7):                                                                # the pockets' flaps
            s.put(BODY, 1, 'front', x, 8, c(.74))
            s.put(BODY, 1, 'front', x, 9, c(.14))
        for y in range(2, 12):
            s.put(BODY, 1, 'back', 3 if y < 8 else 4, y, c(.26))                              # the seam, and the vent
        for x in range(8):
            s.put(BODY, 1, 'back', x, 0, c(.84))
        for x, y in ((1, 0), (2, 0), (5, 0), (6, 0)):
            s.put(BODY, 0, 'front', x, y, u(.95))
        cover(s, 'leg', 1, 0, 1, lambda w, sd, i, y, v, n: None if sd == 'inner' or sd == 'back' and i == 3 else c(v + (.02 if y == 0 else -.14)))
        sleeves(s, p, c, 8)
        cover(s, 'arm', 0, 9, 9, lambda w, sd, i, y, v, n: u(v + .3))                          # shirt cuffs
        cover(s, 'arm', 1, 7, 8, lambda w, sd, i, y, v, n: GOLD(.5) if sd == 'outer' and i == 3 and y == 8 else c(v + (.1 if y == 7 else -.1)))
    return wear


def cardigan(colour, under):
    def wear(s, p):
        c, u = CLOTH[colour], CLOTH[under]
        body(s, p, u, lift=.16 if under == 'cream' else -.06)
        neck(s, p, (2, 5), (3, 4))

        def knit(sd, x, y):
            return (.14 if x % 2 else -.1) if y >= 10 else (.12 if y % 2 else -.1) if x in (1, 6) else .04 if (x + y) % 2 else -.02
        open_front(s, p, c, lambda y: (2, 5) if y < 3 else (3, 4), knit)
        for y in range(12):                                                                    # the band down each edge, and wooden buttons
            for x in ((1, 6) if y < 3 else (2, 5)):
                s.put(BODY, 1, 'front', x, y, c(.8 if y % 2 else .64))
        for y in (4, 6, 8):
            s.put(BODY, 1, 'front', 5, y, rgb('6b4226'))
        for x in (0, 1, 6, 7):                                                                 # patch pockets
            s.put(BODY, 1, 'front', x, 7, c(.84))
            s.put(BODY, 1, 'front', x, 8, c(.3))
        sleeves(s, p, c, 9, lambda sd, i, y: .12 if sd == 'outer' and i in (1, 2) and y % 3 else 0)
        rib_cuffs(s, c)
    return wear


def flannel(colour, under):
    def wear(s, p):
        c, u = CLOTH[colour], CLOTH[under]
        body(s, p, u)
        neck(s, p, (2, 5), (3, 4))
        s.put(BODY, 0, 'front', 2, 1, u(.8))
        s.put(BODY, 0, 'front', 5, 1, u(.8))

        def check(at, y):
            across, down = at % 4 == 0, y % 4 == 1
            return -.5 if across and down else -.24 if across or down else .14 if at % 4 == 2 and y % 4 == 3 else .02

        around = {'front': 0, 'left': 8, 'back': 12, 'right': 20}
        open_front(s, p, c, lambda y: (2, 5), lambda sd, x, y: check(around[sd] + x, y) - p.crease(sd, x, y), edge=.04)
        for x, y, v in ((0, 0, .6), (1, 0, .9), (6, 0, .9), (7, 0, .6), (0, 1, .4), (1, 1, .8), (6, 1, .8), (7, 1, .4), (1, 2, .5), (6, 2, .5)):
            s.put(BODY, 1, 'front', x, y, c(v))
        for y in range(3, 12, 2):
            s.put(BODY, 1, 'front', 6, y, CREAM(.6))
        cover(s, 'arm', 0, 0, 9, lambda w, sd, i, y, v, n: c(v + .06 + check(ROUND[sd] + i, y)))
        caps(s, 'arm', 0, lambda i, y: c(.8), None)
        cover(s, 'arm', 1, 8, 9, lambda w, sd, i, y, v, n: c(v + (.2 if y == 8 else -.1)))
    return wear


def jacket(under):
    """A denim jacket, open."""
    def wear(s, p):
        c, u = CLOTH['jean jacket'], CLOTH[under]
        body(s, p, u)
        neck(s, p, (2, 5), (3, 4))
        s.put(BODY, 0, 'front', 2, 1, u(.8))
        s.put(BODY, 0, 'front', 5, 1, u(.8))

        def sewn(sd, x, y):
            if y == 3:
                return .22 if x % 2 else .1                                                    # the yoke's stitching
            if y == 4:
                return -.14
            return -.18 if sd in ('front', 'back') and x in (1, 6) and 5 <= y <= 9 else 0
        open_front(s, p, c, lambda y: (2, 5) if y < 9 else (3, 4), sewn, edge=.22)
        for x in (0, 7):                                                                       # pocket flaps, a copper button on each
            s.put(BODY, 1, 'front', x, 4, c(.8))
            s.put(BODY, 1, 'front', x, 5, c(.24))
        for x in (1, 6):
            s.put(BODY, 1, 'front', x, 4, BAG(.95))
        torso(s, 1, 10, 11, lambda sd, x, y, v: None if sd == 'front' and x in (3, 4) else c(v + (.2 if y == 10 else -.08)))
        for x, y, v in ((0, 0, .8), (1, 0, .95), (6, 0, .95), (7, 0, .8), (0, 1, .36), (1, 1, .86), (6, 1, .86), (7, 1, .36)):
            s.put(BODY, 1, 'front', x, y, c(v))
        torso(s, 1, 0, 1, lambda sd, x, y, v: c(v + (.28 if y == 0 else -.1)), ('back', 'left', 'right'))
        s.put(BODY, 1, 'front', 5 if p.flip else 6, 8, BAG(.95))
        sleeves(s, p, c, 9, lambda sd, i, y: .12 if sd == 'outer' and i == 2 and y % 2 else 0)
        cover(s, 'arm', 1, 8, 9, lambda w, sd, i, y, v, n: BAG(.95) if sd == 'outer' and i == 3 and y == 9 else c(v + (.26 if y == 8 else .04)))
    return wear


def tank(colour):
    def wear(s, p):
        c = CLOTH[colour]
        body(s, p, c)
        for x in range(8):
            for y in range(4):
                s.put(BODY, 0, 'top', x, y, c(.8) if x in (1, 2, 5, 6) else p.skin(.82))
            for y in range(2):
                for sd in ('front', 'back'):
                    if x not in (1, 2, 5, 6):
                        s.put(BODY, 0, sd, x, y, p.skin((.76 if x in (0, 7) else .62) - .08 * y))
        for sd in ('left', 'right'):
            for x in range(4):
                for y in range(3 if x in (1, 2) else 2):
                    s.put(BODY, 0, sd, x, y, p.skin(.56 - .08 * y))
        for x, y, v in ((3, 2, .5), (4, 2, .44)):
            s.put(BODY, 0, 'front', x, y, p.skin(v))
        for x, y, v in ((2, 1, .9), (5, 1, .86), (2, 2, .92), (5, 2, .88), (3, 3, .9), (4, 3, .86)):
            s.put(BODY, 0, 'front', x, y, c(v))                                                # the neck's binding
        for x in (3, 4):
            s.put(BODY, 0, 'back', x, 2, c(.88))
        hem(s, p, c)
    return wear


def dress(colour):
    """A summer dress: small dots, a belt, a skirt that stands out."""
    def wear(s, p):
        c = CLOTH[colour]

        def dots(at, y):
            return .5 if y % 3 == 1 and (at + y // 3 % 2 * 2) % 4 == 0 else 0
        around = {'front': 1, 'left': 9, 'back': 13, 'right': 21}
        body(s, p, c, pattern=lambda sd, x, y: dots(around[sd] + x, y) - p.crease(sd, x, y) * .5)
        neck(s, p, (2, 5), (3, 4))
        for x, y in ((1, 0), (6, 0), (2, 1), (5, 1), (3, 2), (4, 2)):
            s.put(BODY, 0, 'front', x, y, c(1))
        torso(s, 1, 8, 8, lambda sd, x, y, v: c(.86) if sd == 'front' and x in (3, 4) else c(v - .34))
        torso(s, 1, 9, 11, lambda sd, x, y, v: c(v + .08 + (-.14 if x in (2, 5) else 0) + dots(around[sd] + x, y)))
        short_sleeves(s, p, c, 2, -.14)

        def skirt_(w, sd, i, y, v, n):
            return c(v + .1 + (-.14 if i == 2 else 0) + dots(i + ROUND[sd], y + 1) - (.16 if y == 5 else 0))
        cover(s, 'leg', 0, 0, 4, lambda w, sd, i, y, v, n: c(v - .14))
        cover(s, 'leg', 1, 0, 5, lambda w, sd, i, y, v, n: None if sd == 'inner' else skirt_(w, sd, i, y, v, n))
        caps(s, 'leg', 0, lambda i, y: c(.4), None)
    return wear


# ------------------------------------------------------------------ below the belt

def shoes(s, colour, tone=None):
    """Lace-ups in leather, plimsolls in canvas, and with a skirt a flat shoe cut low over the foot (tone: what is under it)."""
    c = SHOES[colour]
    leather = colour in ('black', 'brown')

    def shoe(w, sd, i, y, v, n):
        if tone and not colour == 'white':
            return tone(.62 + SIDE[sd]) if y == 10 and (sd == 'front' and i in (1, 2) or sd in ('inner', 'outer') and i in (1, 2)) else c(v + (.2 if y == 10 else .08))
        if leather:
            return c(.12) if y == 11 and sd != 'front' else c(v + .1 + (.3 if sd == 'front' and i in (1, 2) and y == 11 else -.16 if sd == 'front' and i in (1, 2) else 0))
        if colour == 'white':
            if y == 11:
                return SILVER(.62 if sd == 'front' else .5)
            return SILVER(.45) if sd == 'front' and i in (1, 2) and (i + w) % 2 else c(v + .3)
        if sd == 'front' and i in (1, 2):                          # a white toe and a lace; the rest is its colour
            return WHITE(.8 if i == 1 else .6) if y == 11 else WHITE(.95) if (i + w) % 2 else c(.4)
        return c(v + (.16 if y == 10 else -.1))
    cover(s, 'leg', 0, 10, 11, shoe)
    caps(s, 'leg', 0, None, lambda i, y: UMBER(.3 if (i + y) % 2 else .1) if leather else SILVER(.3 if (i + y) % 2 else .5))


def trousers(colour):
    c = LEGS[colour]

    def wear(s, p, shoe):
        jeans, cords, cargo = colour in ('denim', 'washed', 'navy'), colour == 'brown', colour == 'moss'

        def cloth(w, sd, i, y, v, n):
            v += .06 + folds(KNEE if jeans else PLAIN, w, sd, i, y)
            if jeans:
                v += (.16 if sd == 'outer' and i == 2 and y % 2 else 0) + (.14 if sd == 'front' and i in (1, 2) and 3 <= y <= 6 else 0)
            elif cords:
                v += .09 if i % 2 else -.07
            elif cargo:
                v += (.18 if y == 4 else -.2 if y == 5 else .08 if y in (6, 7) else 0) if sd == 'outer' and i in (1, 2) else 0
            else:
                v += .16 if sd == 'front' and i == 1 else -.06 if sd == 'front' and i == 2 else 0     # pressed
            if sd == 'outer' and i == 1 and y < 3:
                v -= .16                                                                               # a pocket
            if sd == 'back' and y == 1 and i in (1, 2):
                v -= .22
            return c(v)
        cover(s, 'leg', 0, 0, 9, cloth)
        caps(s, 'leg', 0, lambda i, y: c(.4), None)
        cover(s, 'leg', 1, 9, 9, lambda w, sd, i, y, v, n: c(v + ((.34 if i % 2 else .24) if jeans else .12 if i % 2 else -.04)))
        shoes(s, shoe)
    return wear


def shorts(colour):
    c = LEGS[colour]

    def wear(s, p, shoe):
        bare_legs(s, p)
        cover(s, 'leg', 0, 0, 4, lambda w, sd, i, y, v, n: c(v + .06 + folds(KNEE, w, sd, i, y + 1) - (.16 if sd == 'outer' and i == 1 and y < 3 else 0)))
        caps(s, 'leg', 0, lambda i, y: c(.4), None)
        cover(s, 'leg', 0, 5, 5, lambda w, sd, i, y, v, n: p.skin(v - .04))
        cover(s, 'leg', 1, 3, 4, lambda w, sd, i, y, v, n: c(v + (.14 if y == 3 else -.12)))
        shoes(s, shoe)
    return wear


def skirt(colour, tights=False):
    c = LEGS[colour]

    def wear(s, p, shoe):
        tone = bare_legs(s, p, tights)
        cover(s, 'leg', 0, 0, 4, lambda w, sd, i, y, v, n: c(v - .14))
        caps(s, 'leg', 0, lambda i, y: c(.4), None)

        def cloth(w, sd, i, y, v, n):
            if sd == 'inner':
                return None
            return c(v + .08 + (.12 if (i + w) % 2 else -.12) + (.16 if y == 4 else -.14 if y == 5 else 0))
        cover(s, 'leg', 1, 0, 5, cloth)
        shoes(s, shoe, tone)
    return wear


def bare(tights=False):
    """Under a dress."""
    def wear(s, p, shoe):
        shoes(s, shoe, bare_legs(s, p, tights))
    return wear


# ------------------------------------------------------------------ faces

def lips(p):
    return mix(p.skin(.6), (176, 70, 76), .55) if p.woman else mix(p.skin(.5), (150, 74, 66), .42)


def face(s, p):
    """
    Brows on row 3, eyes on row 4, as everyone's in the story are. p.face is a few words out of: brows thick, thin, raised or
    stern; eyes wide (two rows of them); a broad or a long nose; a smile, a grin, or a small mouth.
    """
    has = p.face.__contains__
    sk, h, mouth = p.skin, p.hair, lips(p)
    dark = p.number >= 0 and sk.tones[4][0] < 160
    k = {'w': mix((247, 243, 237), sk(.7), .1 if dark else .03), 'u': mix((225, 214, 206), sk(.6), .25), 'i': p.eyes, 'I': mix(p.eyes, (214, 196, 150), .34),
         'b': mix(h(.24), sk(.4), .3 if p.woman or has('thin') else .08), 'B': mix(h(.3), sk(.5), .5), 's': sk(.7), 'S': sk(.92), 'k': sk(.46), 'n': sk(.44), 'N': sk(1),
         'c': mix(sk(.7), (222, 104, 92), .16 if dark else .2), 'l': mix(sk(.3), (40, 24, 24), .4) if p.woman else sk(.5), 'm': mix(mouth, (70, 24, 24), .2), 'M': mix(mouth, (255, 214, 200), .16),
         't': (240, 232, 222), 'j': sk(.54), 'e': sk(.58)}
    brow = ('b b b s s b b b' if has('thick') else 'B b b s s b b B' if has('stern') else 's B b s s b B s' if has('raised') else 's b b s s b b s')
    if p.woman:
        brow = 'k B b s s b B k' if has('raised') else 'k b b s s b b k'
    rows = ['s s s s s s s s', 's s s S S S s s', 's B s S S s B s' if has('raised') and not p.woman else 's s s S S s s s', brow, 'l w i s s i w l']
    nose = {True: 's c n N N n c s', False: 's c s N n s c s'}[has('broad')]
    if has('wide'):
        rows += ['k u I S S I u k', 's c n N N n c s' if has('broad') else 's c s n n s c s',
                 'j s m t t m s j' if has('grin') else 'j s m M M m s j' if has('smile') else 'j s s m M s s j']
    else:
        talk = ('s n m t t m n s' if has('grin') else 's m M M M M m s' if has('smile') and p.woman else 's s m M M m s s' if not has('small') else 's s s m M s s s')
        rows += [nose, talk, 'j s s e e s s j' if not has('smile') else 'j s n e e n s j']
    if has('long'):
        rows[4] = 'l w i S s i w l'
    if p.old:
        rows[5] = 'k k ' + rows[5][4:12] + 'k k'
        rows[6] = 's n ' + rows[6][4:12] + 'n s'
    grid(s, 0, 'front', rows, k)
    if p.old:                                                      # lines across the brow
        for x in (2, 3, 4):
            s.put(HEAD, 0, 'front', x + p.flip, 2, sk(.52))
    if p.beard:
        beard(s, p, p.beard)


def beard(s, p, kind):
    h, sk = p.hair, p.skin
    if kind == 'moustache':
        for x in (2, 3, 4, 5):
            s.put(HEAD, 0, 'front', x, 6, h(.24))
            s.put(HEAD, 1, 'front', x, 6, h(.44 if x in (3, 4) else .26))
        for x in (3, 4):
            s.put(HEAD, 0, 'front', x, 7, mix(lips(p), sk(.4), .2))
        return
    if kind == 'stubble':
        full, soft = mix(sk(.6), h(.4), .32), mix(sk(.6), h(.4), .16)
        for x, y, c in ((0, 6, full), (7, 6, full), (0, 7, full), (1, 7, full), (2, 7, soft), (5, 7, soft), (6, 7, full), (7, 7, full), (1, 6, soft), (6, 6, soft), (3, 7, full), (4, 7, full)):
            s.put(HEAD, 0, 'front', x, y, c)
        for sd in ('left', 'right'):
            for x in range(6):
                s.put(HEAD, 0, sd, x if sd == 'left' else 7 - x, 7, mix(full, sk(.5), x * .16))
                if x < 3:
                    s.put(HEAD, 0, sd, x if sd == 'left' else 7 - x, 6, mix(soft, sk(.55), x * .3))
        return
    # A full one: up to the ears, round the mouth, and standing off the chin.
    rows = ['#......#', '########', '###..###']
    for y, row in enumerate(rows):
        for x, letter in enumerate(row):
            if letter == '#':
                s.put(HEAD, 0, 'front', x, 5 + y, h(strand(x, y, 4, None) - .06))
    for x in (3, 4):
        s.put(HEAD, 0, 'front', x, 7, lips(p))
    hair_over(s, 'front', ['........'] * 5 + ['#......#', '#.####.#', '###..###'], h, 4, 6, .04)
    side = ['........'] * 4 + ['##......', '###.....', '#####...', '######..']
    for sd, rows in (('left', side), ('right', mirrored(side))):
        for y, row in enumerate(rows):
            for x, letter in enumerate(row):
                if letter == '#':
                    s.put(HEAD, 0, sd, x, y, h(strand(x, y, 6, None) - .1))
        hair_over(s, sd, rows, h, 6, 6, .02)
    for x in range(8):
        for y in range(3, 8):
            s.put(HEAD, 0, 'bottom', x, y, h(.2 + .06 * (y - 3)))


# ------------------------------------------------------------------ hair

def fringe(s, p, rows, seed):
    """What of it lies on the brow: # hair, - its shade on the skin."""
    for y, row in enumerate(rows):
        for x, letter in enumerate(row):
            if letter == '#':
                s.put(HEAD, 0, 'front', x, y, p.hair(strand(x, y, seed, 1)))
            elif letter == '-':
                s.put(HEAD, 0, 'front', x, y, p.skin(.48))


def turned(p, rows):
    return mirrored(rows) if p.flip else rows


def crown(s, p, seed, part=None, lift=.08):
    """The top of it, and a parting: how many pixels from the right."""
    hair_over(s, 'top', ['########'] * 8, p.hair, seed, None, lift)
    if part is not None:
        for y in range(1, 8):
            s.put(HEAD, 1, 'top', part, y, p.hair(.06))
            s.put(HEAD, 1, 'top', part + (-1 if p.flip else 1), y, p.hair(.76 if y % 3 else .6))


CROP = ['########', '########', '########', '.#######', '..s#####', '....####', '.....ss#', '........']


def cropped(s, p, over, under, part=None, nape=5):
    """A man's cut: over is what stands off the brow, under what lies on it."""
    seed = p.number + 3
    skull(s, p.skin, p.hair, CROP, ['########'] * 6 + ['s######s', '..ssss..'], seed)
    face(s, p)
    fringe(s, p, turned(p, under), seed)
    crown(s, p, seed, part)
    hair_over(s, 'front', turned(p, over), p.hair, seed, 0, .1)
    side = ['########', '########', '.#######', '..######', '....####']
    hair_over(s, 'left', side, p.hair, seed + 3, 1)
    hair_over(s, 'right', mirrored(side), p.hair, seed + 5, 1)
    hair_over(s, 'back', ['########'] * nape + ['.######.'], p.hair, seed - 1, 1)


def short(s, p):
    if p.woman:                                                    # cut close to the neck and brushed forward on one side
        seed = p.number + 2
        side = ['########', '########', '########', '#.######', '..######', '....####', '.....###', '........']
        skull(s, p.skin, p.hair, side, ['########'] * 6 + ['.######.', '..####..'], seed)
        face(s, p)
        fringe(s, p, turned(p, ['########', '#####--#', '##--...#']), seed)
        crown(s, p, seed, 5 if not p.flip else 2)
        hair_over(s, 'front', turned(p, ['########', '######.#', '##.....#', '#......#']), p.hair, seed, 1, .08)
        loose = ['########', '########', '########', '#.######', '..######', '...#####']
        hair_over(s, 'left', loose, p.hair, seed + 2, 1)
        hair_over(s, 'right', mirrored(loose), p.hair, seed + 4, 1)
        hair_over(s, 'back', ['########'] * 6 + ['.######.'], p.hair, seed + 1, 1)
        return
    over, under = [(['########', '##.##..#', '#.......'], ['########', '########', '--.--..-']),       # rumpled
                   (['########', '#......#'], ['########', '--------']),                             # brushed up off the brow
                   (['########', '########', '..#.#...'], ['########', '########', '--------'])][p.number // 2 % 3]     # forward, in a straight line
    cropped(s, p, over, under)


def parted(s, p):
    cropped(s, p, ['########', '#..#####', '#....###', '.......#'], ['########', '#..#####', '#..--###', '......--'], 5 if p.flip else 2)


def buzz(s, p):
    """Clipped: no height to it at all, only the colour on the skin."""
    side = ['ssssssss', 'ssssssss', '.sssssss', '..ssssss', '...sssss', '....ssss', '........', '........']
    skull(s, p.skin, p.hair, side, ['ssssssss'] * 5 + ['.ssssss.', '........', '........'], p.number)
    face(s, p)

    def clipped(x, y, k):
        return mix(p.hair(.5 + .1 * ((x * 5 + y * 3) % 4 - 1.5)), p.skin(.6), k)
    for x in range(8):
        for y in range(8):
            s.put(HEAD, 0, 'top', x, y, clipped(x, y, .22 - .1 * (2 <= x <= 5 and 2 <= y <= 5)))
        s.put(HEAD, 0, 'front', x, 0, clipped(x, 0, .3))
        if x in (0, 7):
            s.put(HEAD, 0, 'front', x, 1, clipped(x, 1, .4))
        for y in range(6):
            if y < 5 or 0 < x < 7:
                s.put(HEAD, 0, 'back', x, y, clipped(x, y, .26 + .05 * y))
            for sd in ('left', 'right'):
                if side[y][x] == 's':
                    s.put(HEAD, 0, sd, x if sd == 'left' else 7 - x, y, clipped(x, y, .28 + .06 * y))


def balding(s, p):
    side = ['.....###', '..######', '.#######', '.#######', '..s#####', '....####', '.....ss#', '........']
    skull(s, p.skin, p.hair, side, ['.######.'] + ['########'] * 5 + ['s######s', '..ssss..'], p.number)
    face(s, p)
    for x in range(8):
        for y in range(8):
            shine = 1 if (x, y) in ((3, 4), (4, 4), (3, 5), (2, 4)) else .8 if 1 <= x <= 6 and y > 1 else .6
            s.put(HEAD, 0, 'top', x, y, p.hair(.5) if y == 0 and x % 3 else mix(p.skin(shine), p.hair(.7), .3) if y == 1 else p.skin(shine))
    tuft = ['......##', '...#####', '..######', '..######', '...#####', '....####']
    hair_over(s, 'left', tuft, p.hair, p.number + 1, 2)
    hair_over(s, 'right', mirrored(tuft), p.hair, p.number + 2, 2)
    hair_over(s, 'back', ['..####..'] + ['########'] * 5 + ['.######.'], p.hair, p.number, 2)


def curls(s, side, rows, ramp, seed):
    """Curls standing off the head."""
    rows = [r.replace(' ', '') for r in rows]
    for y, row in enumerate(rows):
        for x, letter in enumerate(row):
            if letter == '#':
                under = y + 1 >= len(rows) or rows[y + 1][x] == '.'
                s.put(HEAD, 1, side, x, y, ramp(curl(x, y, seed) - (.14 if under and side != 'top' else 0)))


def curly(s, p):
    seed, h = p.number % 5, p.hair
    down = p.woman
    side = ['########'] * 5 + ['.#######'] * 3 if down else ['########', '########', '########', '.#######', '..######', '....####', '.....###', '........']
    skull(s, p.skin, h, side, ['########'] * 8 if down else ['########'] * 7 + ['..####..'], seed + 1)
    face(s, p)
    for y, row in enumerate(turned(p, ['########', '##-##-##', '#-....-#', '#......#'] if down else ['########', '#-##-#-#', '-......-'])):
        for x, letter in enumerate(row):
            if letter != '.':
                s.put(HEAD, 0, 'front', x, y, h(curl(x, y, seed) - .08) if letter == '#' else p.skin(.46))
    curls(s, 'top', ['########'] * 8, h, seed)
    if down:
        curls(s, 'front', turned(p, ['########', '####.###', '##....##', '#......#', '#......#', '#......#', '#......#', '.......#']), h, seed)
        falls = ['########'] * 7 + ['#######.']
        curls(s, 'back', ['########'] * 8, h, seed + 2)
    else:
        curls(s, 'front', turned(p, ['########', '#.##.###', '#......#']), h, seed)
        falls = ['########', '########', '########', '.#######', '..######', '...####.']
        curls(s, 'back', ['########'] * 6 + ['.######.'], h, seed + 2)
    curls(s, 'left', falls, h, seed + 1)
    curls(s, 'right', mirrored(falls), h, seed + 3)
    if down:                                                       # on her shoulders
        for x, y, v in ((0, 0, .6), (1, 0, .4), (0, 1, .3), (6, 0, .3), (7, 0, .7), (7, 1, .4)):
            s.put(BODY, 1, 'front', x, y, h(v))
        for x in range(8):
            for y in range(3 if 1 <= x <= 6 else 2):
                s.put(BODY, 1, 'back', x, y, h(curl(x, y, seed + 1) - (.14 if y == 2 else 0)))


def long(s, p):
    """Down past the shoulders: parted in the middle, swept from one side, or in waves."""
    seed, h, way = p.number + 1, p.hair, p.number // 2 % 3
    side = ['########'] * 4 + ['#.######', '..######', '..######', '...#####']
    skull(s, p.skin, h, side, ['########'] * 8, seed)
    face(s, p)
    fringe(s, p, turned(p, [['########', '##-..-##', '#-....-#', '#......#'], ['########', '#######-', '##--..-#', '#......#'], ['########', '###--###', '#-....-#', '#......#']][way]), seed)
    crown(s, p, seed, [3, 5 if not p.flip else 2, 4][way], .07)
    over = [['###.####', '##....##', '#......#', '#......#', '#......#', '#......#', '#......#', '#......#'],
            ['########', '#####.##', '##.....#', '#......#', '#......#', '#.......', '#.......', '........'],
            ['########', '###..###', '##....##', '#......#', '#......#', '#......#', '#......#', '#......#']][way]
    loose = [['########'] * 8, ['########'] * 5 + ['.#######'] * 3, ['########'] * 8][way]
    lay = curls if way == 2 else lambda s_, sd, rows, ramp, n: hair_over(s_, sd, rows, ramp, n, 2)
    hair_over(s, 'front', turned(p, over), h, seed, 1)
    lay(s, 'left', loose, h, seed + 2)
    lay(s, 'right', mirrored(loose), h, seed + 4)
    lay(s, 'back', ['########'] * 8, h, seed + 1)
    for side_ in ('left', 'right'):                                # the crown is smooth even where the rest waves
        for x in range(8):
            for y in range(3):
                s.put(HEAD, 1, side_, x, y, h(strand(x, y, seed + 2, 2) + .07))
    ends_ = [5, 4, 6, 5, 6, 4, 5, 4]
    for x in range(8):
        for y in range(ends_[(x + seed) % 8]):
            s.put(BODY, 1, 'back', x, y, h((curl(x, y, seed + 1) if way == 2 else strand(x, y + 6, seed + 1, None) + .1) - (.16 if y + 1 == ends_[(x + seed) % 8] else 0)))
    for x, y1 in ((0, 3), (1, 1), (6, 1), (7, 2)):
        for y in range(y1):
            s.put(BODY, 1, 'front', x, y, h(.62 - .16 * y + (.1 if x in (0, 7) else -.12)))
    torso(s, 1, 0, 1, lambda sd, x, y, v: h(strand(x, y, seed, None) + .06), ('left', 'right'))


BACK = ['########', '########', '########', '#.######', '..######', '....####', '......##', '........']


def drawn_back(s, p):
    """Pulled off the face and tied: the ears and the line of the jaw show."""
    seed, h = p.number + 1, p.hair
    skull(s, p.skin, h, BACK, ['########'] * 6 + ['.######.', '...##...'], seed)
    face(s, p)
    fringe(s, p, turned(p, ['########', '##-..--#', '#......-']), seed)
    for x in range(8):                                             # combed back over the crown, a band of light across it
        for y in range(8):
            s.put(HEAD, 1, 'top', x, y, h(.4 + .24 * math.sin(x * 2.4 + seed) + .22 * max(0, 1 - abs(y - 4.5) / 1.8)))
    hair_over(s, 'front', turned(p, ['########', '#......#', '#.......', '#.......']), h, seed, 0, .1)
    pulled = ['########', '########', '.#######', '...#####']
    for sd in ('left', 'right'):
        for y, row in enumerate(pulled if sd == 'left' else mirrored(pulled)):
            for x, letter in enumerate(row):
                if letter == '#':
                    s.put(HEAD, 1, sd, x, y, h(.5 + .2 * math.sin(y * 2.6 + seed) + (.12 if x in (3, 4) else 0)))
    hair_over(s, 'back', ['########'] * 3 + ['.######.', '..####..'], h, seed + 1, 1)


def ponytail(s, p, tie=(176, 60, 66)):
    drawn_back(s, p)
    h = p.hair
    for x in (3, 4):
        s.put(HEAD, 1, 'back', x, 2, mix(tie, (255, 255, 255), .1 if x == 3 else 0))
    for y, row in enumerate(['..####..', '..####..', '.#####..', '..####..', '..####..']):
        for x, letter in enumerate(row):
            if letter == '#':
                s.put(HEAD, 1, 'back', x, 3 + y, h({1: .3, 2: .5, 3: .86, 4: .62, 5: .24}[x] - .03 * y))
    for x, y1 in ((2, 2), (3, 4), (4, 3), (5, 1)):
        for y in range(y1):
            s.put(BODY, 1, 'back', x, y, h({2: .42, 3: .74, 4: .5, 5: .24}[x] - (.2 if y + 1 == y1 else 0)))


def bun(s, p):
    drawn_back(s, p)
    for y, row in enumerate(['..acb...', '.cdeca..', '.bcdcb..', '..abb...']):
        for x, letter in enumerate(row):
            if letter != '.':
                s.put(HEAD, 1, 'back', x + (1 if x > 0 else 0), 3 + y, p.hair({'a': .16, 'b': .34, 'c': .56, 'd': .76, 'e': .98}[letter]))


def cap(s, p, colour):
    """A baseball cap over it: six panels, a button, and the bill's shade on the brow."""
    c = CLOTH[colour]
    for x in range(8):
        for y in range(8):
            s.put(HEAD, 1, 'top', x, y, c(1) if (x, y) in ((3, 3), (4, 3)) else c(.3) if x == y or x == 7 - y else c(.74 if y > 3 else .6))
        for sd in ('front', 'back', 'left', 'right'):
            for y in range(8):
                s.put(HEAD, 1, sd, x, y, None)
            for y in range(2 if sd == 'front' else 3):
                s.put(HEAD, 1, sd, x, y, c((.64 if sd == 'front' else .5) - .06 * y - (.18 if x in (0, 7) else 0) + (.2 if y == 2 and sd != 'front' else 0)))
        s.put(HEAD, 1, 'front', x, 1, c(.42 if x in (3, 4) else .5))
        s.put(HEAD, 1, 'front', x, 2, c(.96 if 0 < x < 7 else .74))      # the bill, seen edge on: lit along the top
        s.put(HEAD, 1, 'front', x, 3, c(.2) if 0 < x < 7 else None)
        s.put(HEAD, 0, 'front', x, 2, p.skin(.3))
    for y in range(8):
        s.put(HEAD, 0, 'front', y, 3, mix(s.get(HEAD, 0, 'front', y, 3)[:3], (30, 20, 20), .3))
    for x in (3, 4):
        s.put(HEAD, 1, 'back', x, 2, p.hair(.4))


# ------------------------------------------------------------------ the town

STYLES = {'short': short, 'parted': parted, 'buzz': buzz, 'balding': balding, 'curly': curly, 'long': long, 'ponytail': ponytail, 'bun': bun}
TOWN = {}


def who(number, skin, hair, style, eyes, top, bottom, shoe, look='', beard=None, on=None):
    """Odd numbers are women. look: see face(). on: a cap's colour."""
    def draw():
        p = Person(number, SKIN[skin], HAIR[hair], EYES[eyes], number % 2 == 1, number % 7 == 3, look, beard)
        s = Skin(False)
        bare_arms(s, p)
        bottom(s, p, shoe)
        top(s, p)
        STYLES[style](s, p)
        if on:
            cap(s, p, on)
        return s
    TOWN[number] = draw


# number, skin, hair, how it is worn, eyes, top, bottom, shoes, face
who( 0, 'peach', 'brown', 'parted', 'amber', hoodie('blue'), shorts('denim'), 'black', 'thick')
who( 1, 'olive', 'black', 'short', 'amber', shirt('teal'), trousers('khaki'), 'brown', 'wide smile')
who( 2, 'umber', 'black', 'parted', 'dark', shirt('green'), trousers('khaki'), 'black', 'thick broad', beard='full')
who( 3, 'porcelain', 'white', 'short', 'dark', dress('sky'), bare(), 'black', 'smile')
who( 4, 'porcelain', 'light', 'parted', 'blue', polo('orange'), trousers('moss'), 'black', 'stern broad')
who( 5, 'peach', 'red', 'curly', 'blue', shirt('orange'), trousers('brown'), 'black', 'wide raised')
who( 6, 'tawny', 'brown', 'buzz', 'blue', flannel('tan', 'charcoal'), shorts('brown'), 'blue', 'broad', beard='moustache')
who( 7, 'ebony', 'dark', 'long', 'brown', dress('tan'), bare(), 'red', 'broad wide smile')
who( 8, 'ebony', 'dark', 'short', 'amber', blazer('taupe', 'cream'), trousers('washed'), 'black', 'broad raised smile')
who( 9, 'peach', 'blonde', 'long', 'brown', tank('charcoal'), skirt('washed'), 'white', 'wide small')
who(10, 'tawny', 'white', 'short', 'blue', polo('red'), trousers('khaki'), 'brown', 'smile', beard='full')
who(11, 'olive', 'light', 'short', 'brown', sweater('maroon'), trousers('brown'), 'red', 'broad wide smile')
who(12, 'brown', 'black', 'curly', 'amber', sweater('green', 'cream'), shorts('brown'), 'white', 'broad wide grin')
who(13, 'porcelain', 'brown', 'long', 'green', cardigan('blue', 'cream'), trousers('grey'), 'white', 'raised')
who(14, 'peach', 'blonde', 'short', 'brown', blazer('ink', 'sky'), trousers('navy'), 'brown', 'thick long', beard='moustache')
who(15, 'tawny', 'blonde', 'curly', 'blue', shirt('purple'), trousers('black'), 'black', 'wide')
who(16, 'tawny', 'red', 'buzz', 'amber', sweater('purple', 'cream'), trousers('denim'), 'red', 'stern', beard='stubble')
who(17, 'ebony', 'white', 'long', 'brown', tank('sky'), skirt('black', True), 'grey', 'broad smile')
who(18, 'fair', 'dark', 'short', 'blue', tee('pink', 'ring'), trousers('brown'), 'white', 'thin smile')
who(19, 'fair', 'dark', 'long', 'brown', tee('orange'), skirt('navy', True), 'grey', 'raised')
who(20, 'olive', 'light', 'buzz', 'brown', shirt('yellow'), trousers('moss'), 'black', 'broad wide', beard='stubble')
who(21, 'brown', 'black', 'ponytail', 'brown', tank('cream'), trousers('washed'), 'red', 'wide smile')
who(22, 'porcelain', 'light', 'short', 'blue', sweater('olive', 'cream'), trousers('grey'), 'grey', 'thin', beard='moustache')
who(23, 'peach', 'brown', 'long', 'dark', jacket('teal'), trousers('moss'), 'blue', 'thin')
who(24, 'peach', 'grey', 'balding', 'dark', sweater('sky'), trousers('washed'), 'black', 'raised', beard='moustache')
who(25, 'tawny', 'light', 'curly', 'blue', blazer('taupe', 'tan'), trousers('navy'), 'black', 'wide raised')
who(26, 'porcelain', 'blonde', 'buzz', 'amber', sweater('charcoal'), trousers('black'), 'brown', 'thick small', on='green')
who(27, 'peach', 'black', 'ponytail', 'brown', hoodie('pink'), skirt('moss', True), 'brown', 'smile')
who(28, 'tawny', 'light', 'buzz', 'dark', sweater('olive', 'cream'), trousers('grey'), 'brown', 'broad smile')
who(29, 'umber', 'black', 'long', 'dark', shirt('red'), trousers('moss'), 'brown', 'wide broad smile')
who(30, 'fair', 'red', 'short', 'green', tee('purple', 'ring'), shorts('navy'), 'white', 'thick', beard='full')
who(31, 'olive', 'grey', 'ponytail', 'dark', dress('pink'), bare(True), 'red', 'smile raised')
who(32, 'umber', 'dark', 'buzz', 'green', tee('blue'), trousers('denim'), 'white', 'broad small', on='red')
who(33, 'umber', 'black', 'short', 'dark', shirt('olive'), trousers('khaki'), 'brown', 'broad wide')
who(34, 'umber', 'dark', 'curly', 'blue', polo('sky'), trousers('brown'), 'grey', 'broad raised', beard='moustache')
who(35, 'porcelain', 'dark', 'long', 'green', blazer('wine', 'sky'), shorts('black'), 'brown', 'small')
who(36, 'peach', 'light', 'buzz', 'green', tee('teal'), trousers('denim'), 'grey', 'raised wide')
who(37, 'brown', 'black', 'ponytail', 'amber', jacket('charcoal'), skirt('black', True), 'white', 'wide broad')
who(38, 'ebony', 'white', 'short', 'green', shirt('red'), trousers('moss'), 'brown', 'broad stern', beard='stubble')
who(39, 'fair', 'brown', 'curly', 'dark', hoodie('teal'), shorts('navy'), 'blue', 'grin')
who(40, 'olive', 'dark', 'parted', 'blue', sweater('teal', 'cream'), trousers('grey'), 'brown', 'thick', beard='full')
who(41, 'fair', 'brown', 'long', 'green', cardigan('olive', 'olive'), trousers('denim'), 'grey', 'wide smile')
who(42, 'olive', 'dark', 'short', 'dark', jacket('purple'), trousers('black'), 'white', 'stern', beard='full')
who(43, 'umber', 'black', 'curly', 'amber', tank('green'), trousers('washed'), 'red', 'wide broad grin')
who(44, 'ebony', 'dark', 'buzz', 'green', hoodie('sky'), shorts('navy'), 'grey', 'broad smile')
who(45, 'peach', 'grey', 'long', 'green', sweater('teal', 'cream'), trousers('washed'), 'red', 'small')
who(46, 'tawny', 'dark', 'parted', 'amber', hoodie('purple'), trousers('navy'), 'black', 'thin long', on='pink')
who(47, 'ebony', 'dark', 'long', 'amber', tank('yellow'), trousers('brown'), 'red', 'wide raised')


# ------------------------------------------------------------------ uniforms

UNIFORM, UNIFORM_LEGS = dyed(42, 57, 100), dyed(32, 39, 62)
INKY = Ramp('08080a', '101014', '19191e', '26262c', '3d3d46', '666672')              # black leather and black cloth
FIELD, FIELD_LEGS, GLOVE = dyed(72, 77, 87), dyed(48, 50, 58), Ramp('0a0a0d', '121216', '1a1a1f', '25252b', '34343b', '4a4a53')
ORANGE, BRASS = dyed(228, 104, 22), dyed(222, 176, 72)
DUCK = [dyed(186, 164, 124), dyed(172, 156, 124), dyed(160, 142, 108)]                # their canvas jackets, each worn paler than the next
RIME = (214, 236, 244)


def collar(s, c, low=.6):
    """A shirt's or a coat's collar, lying on the shoulders."""
    for x, y, v in ((0, 0, .6), (1, 0, .86), (2, 0, .76), (5, 0, .76), (6, 0, .86), (7, 0, .6), (1, 1, low), (2, 1, .9), (5, 1, .9), (6, 1, low)):
        s.put(BODY, 1, 'front', x, y, c(v))
    torso(s, 1, 0, 0, lambda sd, x, y, v: c(v + .2), ('back', 'left', 'right'))


def peaked(s, p, crown_, band, peak, badge):
    """A peaked cap: a stiff crown, a band, a badge that stands on both, a polished peak and its shade. badge: rows of colours from the top."""
    for x in range(8):
        for y in range(8):
            edge = x in (0, 7) or y in (0, 7)
            s.put(HEAD, 1, 'top', x, y, crown_(.86 if y == 7 else .4 if edge else .62 - .05 * abs(x - 3.5) + (.06 if (x + y) % 3 == 0 else 0)))
        for sd in ('front', 'back', 'left', 'right'):
            keep = {(x, y): s.get(HEAD, 1, sd, x, y) for y in range(3, 8)}
            for y in range(8):
                s.put(HEAD, 1, sd, x, y, None)
            if p.long and sd != 'front':
                for (x_, y_), c in keep.items():
                    if c[3]:
                        s.put(HEAD, 1, sd, x_, y_, c[:3])
            s.put(HEAD, 1, sd, x, 0, crown_((.74 if sd == 'front' else .56) - (.16 if x in (0, 7) else 0)))
            s.put(HEAD, 1, sd, x, 1, band((.6 if sd == 'front' else .46) + (.12 if x % 3 == 1 else 0)))
        s.put(HEAD, 1, 'front', x, 2, peak(.95 if x in (2, 3) else .66 if 0 < x < 7 else .4))
        s.put(HEAD, 1, 'front', x, 3, peak(.12) if 0 < x < 7 else None)
        s.put(HEAD, 0, 'front', x, 2, p.skin(.25))
        s.put(HEAD, 0, 'front', x, 3, mix(s.get(HEAD, 0, 'front', x, 3)[:3], (24, 18, 22), .35))
    for y, row in enumerate(badge):
        for x, c in zip((3, 4), row):
            s.put(HEAD, 1, 'front', x, y, c)


def officer(number, skin, hair, style, eyes, look='', beard=None):
    """A town's police: a navy shirt and black tie, the badge, a radio on the shoulder, the belt with everything on it."""
    p = Person(60 + number, SKIN[skin], HAIR[hair], EYES[eyes], number % 2 == 1, number == 4, look, beard)
    p.long = p.woman
    s, c = Skin(False), UNIFORM
    bare_arms(s, p)
    cover(s, 'leg', 0, 0, 9, lambda w, sd, i, y, v, n: c(.95 if y % 4 else .8) if sd == 'outer' and i == 1 else UNIFORM_LEGS(v + .06 + folds(PLAIN, w, sd, i, y) + (.16 if sd == 'front' and i == 1 else 0)))
    caps(s, 'leg', 0, lambda i, y: UNIFORM_LEGS(.4), None)
    cover(s, 'leg', 1, 9, 9, lambda w, sd, i, y, v, n: UNIFORM_LEGS(v + (.14 if i % 2 else 0)))
    shoes(s, 'black')
    body(s, p, c)
    neck(s, p, (3, 4))
    for y in range(0, 9):                                          # the tie, a gold bar across it
        s.put(BODY, 0, 'front', 3, y, INKY(.72 if y == 0 else .56))
        s.put(BODY, 0, 'front', 4, y, INKY(.5 if y == 0 else .3))
        if y > 1:
            s.put(BODY, 0, 'front', 5, y, c(.3))
    s.put(BODY, 0, 'front', 3, 5, GOLD(.8))
    s.put(BODY, 0, 'front', 4, 5, GOLD(.5))
    for x0 in (1, 5):                                              # two pockets with buttoned flaps
        for x in (x0, x0 + 1):
            s.put(BODY, 1, 'front', x, 4, c(.84))
            s.put(BODY, 0, 'front', x, 5, c(.14))
            s.put(BODY, 0, 'front', x, 7, c(.3))
    collar(s, c)
    s.put(BODY, 1, 'front', 1, 3, SILVER(.9))                      # his or her name
    s.put(BODY, 1, 'front', 2, 3, SILVER(.62))
    for x, y, v in ((5, 2, .7), (6, 2, .95), (5, 3, .5), (6, 3, .72)):
        s.put(BODY, 1, 'front', x, y, GOLD(v))
    for x, y, v in ((0, 1, .7), (0, 2, .4), (0, 3, .56)):          # the radio, and its cord down to the belt
        s.put(BODY, 1, 'front', x, y, INKY(v))
    s.put(BODY, 1, 'right', 3, 1, INKY(.5))
    s.put(BODY, 1, 'right', 3, 2, INKY(.8))
    for y in range(4, 9):
        s.put(BODY, 1, 'front', 0, y, INKY(.75 if y % 2 else .25))
    torso(s, 1, 9, 10, lambda sd, x, y, v: INKY(v + (.14 if y == 9 else -.08)))
    for x, v in ((3, .95), (4, .6)):
        s.put(BODY, 1, 'front', x, 9, GOLD(v))
        s.put(BODY, 1, 'front', x, 10, GOLD(v - .25))
    for sd, x0 in (('front', 1), ('front', 6), ('left', 1), ('right', 1), ('back', 1), ('back', 5)):
        for x in (x0, x0 + 1):                                     # what hangs on it
            for y, v in ((9, .92), (10, .6), (11, .3)):
                if 0 <= x < 8:
                    s.put(BODY, 1, sd, x, y, INKY(v - (.2 if x == x0 + 1 else 0)))
    sleeves(s, p, c, 9)
    cover(s, 'arm', 1, 8, 9, lambda w, sd, i, y, v, n: GOLD(.7) if sd == 'outer' and i == 3 and y == 9 else c(v + (.18 if y == 8 else 0)))
    for w in (0, 1):                                               # a patch on each shoulder, and a tab along the top
        for i, y, v in ((1, 2, .9), (2, 2, .7), (1, 3, .66), (2, 3, .4)):
            limb(s, 'arm', w, 1, 'outer', i, y, GOLD(v))
        for i in range(4):
            limb(s, 'arm', w, 0, 'top', i, 1, c(.95))
            limb(s, 'arm', w, 0, 'top', i, 2, c(.3))
    STYLES[style](s, p)
    peaked(s, p, c, INKY, INKY, [(GOLD(.75), GOLD(.95)), (GOLD(.95), GOLD(.5))])
    if p.woman:
        for x, y1 in ((3, 2), (4, 1)) if style == 'ponytail' else ():
            s.put(BODY, 1, 'back', x, y1, p.hair(.4))
    return s


def seal(s, layer):
    """The Bureau's on the back: a ring, and the meridian through it."""
    for y, row in enumerate(['...w....', '..#w#...', '.#.wx#..', '.#.wx#..', '..#w#...', '...w....']):
        for x, letter in enumerate(row):
            if letter == '#':
                s.put(BODY, layer, 'back', x + 1, 2 + y, ORANGE(.8 - .06 * y))
            elif letter == 'w':
                s.put(BODY, layer, 'back', x + 1, 2 + y, WHITE(.8 - .08 * y))


def guard(number, skin, hair, down, look=''):
    """Noonday's: a slate field coat to the thigh, two rows of buttons, the orange band on the left arm, gloves, high boots, a peaked cap."""
    p = Person(70 + number, SKIN[skin] if isinstance(skin, str) else flesh(*skin), HAIR[hair], rgb('5a677c'), False, False, look)
    p.long = down
    s, c = Skin(False), FIELD
    cover(s, 'leg', 0, 0, 6, lambda w, sd, i, y, v, n: FIELD_LEGS(v + .06 + folds(KNEE, w, sd, i, y) * .7))
    caps(s, 'leg', 0, lambda i, y: FIELD_LEGS(.4), None)

    def boot(w, sd, i, y, v, n):
        if y == 11:
            return GLOVE(.12)
        return GLOVE(v + .1 + (.34 if sd == 'front' and i == 1 and y in (8, 9) else .2 if y == 7 else 0) + (-.2 if y == 10 and sd == 'front' else 0) + (.16 if sd == 'outer' and i == 1 and y == 8 else 0))
    cover(s, 'leg', 0, 7, 11, boot)
    cover(s, 'leg', 1, 7, 7, lambda w, sd, i, y, v, n: GLOVE(v + (.26 if i % 2 else .1)))
    caps(s, 'leg', 0, None, lambda i, y: GLOVE(.3 if (i + y) % 2 else .1))
    body(s, p, c)
    neck(s, p, (3, 4))
    for x, v in ((3, .8), (4, .6)):                                # a white stock
        s.put(BODY, 0, 'front', x, 0, WHITE(v))
        s.put(BODY, 0, 'front', x, 1, WHITE(v - .3))
    for y in range(2, 12):                                         # it laps to the left, and buttons twice
        s.put(BODY, 0, 'front', 4, y, c(.16))
        s.put(BODY, 0, 'front', 5, y, c(.82 if y % 4 else .66))
    for y in (2, 4, 6):
        s.put(BODY, 1, 'front', 2, y, SILVER(.62))
        s.put(BODY, 1, 'front', 5, y, SILVER(.5))
    collar(s, c, .3)
    s.put(BODY, 1, 'front', 6, 2, ORANGE(.8))                      # a slip of ribbon over the heart
    s.put(BODY, 1, 'front', 6, 3, WHITE(.8))
    torso(s, 1, 7, 8, lambda sd, x, y, v: INKY(v + (.16 if y == 7 else -.12)))
    for x, v in ((3, .7), (4, .5)):
        s.put(BODY, 1, 'front', x, 7, SILVER(v))
        s.put(BODY, 1, 'front', x, 8, SILVER(v - .3))
    torso(s, 1, 9, 11, lambda sd, x, y, v: None if sd == 'front' and x == 4 else c(v + (.3 if y == 9 and sd == 'front' and x in (1, 2, 5, 6) else -.26 if y == 10 and sd == 'front' and x in (1, 2, 5, 6) else .04)))
    cover(s, 'leg', 1, 0, 3, lambda w, sd, i, y, v, n: None if sd == 'inner' or sd == 'front' and i == 3 and y > 1 else c(v + (-.2 if y == 3 else .12 if y == 2 else .04) + (-.12 if i == 2 else 0)))
    seal(s, 0)
    sleeves(s, p, c, 8)
    cover(s, 'arm', 0, 9, 11, lambda w, sd, i, y, v, n: GLOVE(v + .1 + (.2 if y == 9 else -.16 if y == 11 and i % 2 else 0)))
    caps(s, 'arm', 0, None, lambda i, y: GLOVE(.25))
    cover(s, 'arm', 1, 8, 8, lambda w, sd, i, y, v, n: c(v - .14))
    cover(s, 'arm', 1, 1, 4, lambda w, sd, i, y, v, n: None if w == 0 else ORANGE(v + (.16 if y == 1 else -.24 if y == 4 else .04)))
    for i, y, v in ((1, 2, .95), (2, 2, .75), (1, 3, .8), (2, 3, .6)):
        limb(s, 'arm', 1, 1, 'outer', i, y, WHITE(v))
    for w in (0, 1):
        for i in range(4):
            limb(s, 'arm', w, 0, 'top', i, 1, c(.95))
            limb(s, 'arm', w, 0, 'top', i, 2, c(.25))
    (long if down else short)(s, p)
    if down:                                                       # tucked into the collar
        for x in range(8):
            for y in range(1, 7):
                s.put(BODY, 1, 'back', x, y, None)
            for y in range(3):
                if x in (0, 7):
                    s.put(BODY, 1, 'front', x, y, c(.5) if y == 0 else None)
        for sd in ('left', 'right'):
            for x in range(4):
                s.put(BODY, 1, sd, x, 1, None)
    peaked(s, p, dyed(44, 48, 56), ORANGE, INKY, [(ORANGE(.95), ORANGE(.7)), (WHITE(.95), WHITE(.75))])
    return s


def surveyor(which):
    """Ned with his beard, Arlo who is young, Wendell who isn't: out of the glass, and the frost not off them yet (reborn/ColdRoom)."""
    p = [Person(80, SKIN['porcelain'], HAIR['red'], EYES['dark'], False, False, 'thick broad', 'full'),
         Person(84, SKIN['umber'], HAIR['black'], EYES['brown'], False, False, 'thin raised'),
         Person(88, SKIN['olive'], HAIR['grey'], EYES['blue'], False, True, 'long', 'moustache')][which]
    c, s = DUCK[which], Skin(False)
    cloth, under = [dyed(80, 71, 62), dyed(56, 66, 90), dyed(70, 77, 64)][which], [dyed(132, 46, 42), CLOTH['cream'], dyed(66, 91, 114)][which]
    bare_arms(s, p)
    cover(s, 'leg', 0, 0, 8, lambda w, sd, i, y, v, n: cloth(v + .06 + folds(KNEE, w, sd, i, y) + (.18 if sd == 'front' and y == 4 and i in (1, 2) else 0)))
    caps(s, 'leg', 0, lambda i, y: cloth(.4), None)
    heavy = SHOES['brown']
    cover(s, 'leg', 0, 9, 11, lambda w, sd, i, y, v, n: UMBER(.12) if y == 11 else CREAM(.5) if sd == 'front' and i in (1, 2) and (i + y) % 2 else heavy(v + (.3 if y == 9 else .08)))
    caps(s, 'leg', 0, None, lambda i, y: UMBER(.3 if (i + y) % 2 else .1))
    cover(s, 'leg', 1, 8, 9, lambda w, sd, i, y, v, n: cloth(v + (.16 if y == 8 else -.1)) if y == 8 or i % 2 else None)
    body(s, p, c)
    neck(s, p, (3, 4))
    for x, y, v in ((2, 0, .4), (5, 0, .4), (3, 1, .74), (4, 1, .5), (3, 2, .4), (4, 2, .3)):
        s.put(BODY, 0, 'front', x, y, under(v))
    for y in range(3, 11):                                         # a flap down the front, horn buttons on it
        s.put(BODY, 0, 'front', 4, y, c(.22))
        s.put(BODY, 0, 'front', 3, y, UMBER(.4) if y % 2 else c(.78))
    collar(s, c, .4)
    for x0 in (0, 5):                                              # square pockets, sewn on
        for x in range(x0, x0 + 3):
            for y in (7, 8, 9):
                s.put(BODY, 1, 'front', x, y, c({7: .9, 8: .3, 9: .56}[y] - (.1 if x == x0 + 2 else 0)))
    hem(s, p, c)
    for x in range(8):                                             # the band: across the back, and round each arm
        s.put(BODY, 1, 'back', x, 3, ORANGE(.86 if x % 3 else .7))
        s.put(BODY, 1, 'back', x, 4, ORANGE(.4))
    for i in range(8):                                             # the strap a lamp hung from
        s.put(BODY, 1, 'front', i, i if i < 7 else 6, BAG(.4 if i % 3 else .75))
        if i not in (3, 4):
            s.put(BODY, 1, 'back', 7 - i, i, BAG(.3 if i % 3 else .6))
    for x, y, v in ((6, 2, .62), (5, 3, .5), (6, 3, .98), (7, 3, .5), (6, 4, .4)):
        s.put(BODY, 1, 'front', x, y, BRASS(v))                    # Noonday's sun, over the heart
    sleeves(s, p, c, 9)
    cover(s, 'arm', 1, 4, 5, lambda w, sd, i, y, v, n: ORANGE(v + (.24 if y == 4 else -.14)))
    cover(s, 'arm', 1, 8, 9, lambda w, sd, i, y, v, n: c(v + (.2 if y == 8 else -.06)))
    (short, buzz, balding)[which](s, p)
    if which == 0:                                                 # a great deal of beard
        for y, row in enumerate(['.######.', '.######.', '..####..', '...##...']):
            for x, letter in enumerate(row):
                if letter == '#':
                    s.put(BODY, 1, 'front', x, y, p.hair(strand(x, y + 7, 4, None) + .06 - (.2 if y == 3 or x in (1, 6) and y == 1 else 0)))
        hair_over(s, 'front', ['........'] * 5 + ['##....##', '########', '###..###'], p.hair, 4, 6, .06)
    # The frost: thick where it lies, on the crown, the shoulders and the brows, and thinner down.
    for sd in ('top', 'front', 'back', 'left', 'right'):
        for x in range(8):
            for y in range(8 if sd == 'top' else 2):
                for layer in (0, 1):
                    c0 = s.get(HEAD, layer, sd, x, y)
                    k = .62 if (x * 5 + y * 3 + which) % 7 == 0 else .4 if (x * 3 + y * 7 + which) % 5 == 0 and y < 5 else 0
                    if c0[3] and k and not (sd == 'front' and layer == 0 and y == 1):
                        s.put(HEAD, layer, sd, x, y, mix(c0[:3], RIME, k))
    for w in (0, 1):
        for i in range(4):
            for y in range(4):
                if (i + y * 3 + w + which) % 3 != 0:
                    limb(s, 'arm', w, 0, 'top', i, y, mix(c(.8), RIME, .72 if (i + y) % 2 else .45))
            for sd in ('front', 'outer', 'back'):
                for y in range(2):
                    if (i * 2 + y * 5 + w + which) % 3 == 0:
                        limb(s, 'arm', w, 0, sd, i, y, mix(c(.6), RIME, .55 - .2 * y))
    for x in (1, 6):
        s.put(HEAD, 0, 'front', x, 3, mix(s.get(HEAD, 0, 'front', x, 3)[:3], RIME, .5))
    for x, y in ((0, 0), (1, 0), (6, 0), (7, 0), (0, 1), (7, 2)):
        for layer in (0, 1):
            c0 = s.get(BODY, layer, 'front', x, y)
            if c0[3]:
                s.put(BODY, layer, 'front', x, y, mix(c0[:3], RIME, .5))
    return s


# ------------------------------------------------------------------ the Director

GREATCOAT = Ramp('12161c', '1b2129', '262e38', '323c48', '455261', '61707f')
SMOKE = Ramp('07070a', '0d0d11', '15151a', '202027', '34343d', '565661')


def director():
    """
    A long slate greatcoat lined in orange, its collar up; a black waistcoat with brass buttons and a white stock; white gloves.
    White hair combed straight back, round smoked glasses with the sun in them, no hat. An old man, and a hard one.
    """
    p = Person(90, flesh(214, 178, 152), HAIR['white'], None, False, True)
    s, c, sk, h = Skin(False), GREATCOAT, p.skin, p.hair
    side = ['..######', '.#######', '.#######', '.#######', '..######', '...#####', '....####', '......##']
    skull(s, sk, h, side, ['########'] * 7 + ['.######.'], 4)
    mouth = mix(sk(.4), (120, 60, 54), .45)
    k = {'s': sk(.7), 'S': sk(.92), 'k': sk(.4), 'n': sk(.5), 'N': sk(1), 'e': sk(.6), 'b': mix(h(.5), sk(.4), .15), 'B': h(.8), 'm': mouth, 'l': mix(mouth, sk(.7), .35), 'o': SMOKE(.3), 'O': SMOKE(.5)}
    grid(s, 0, 'front', [
        'k s s S S s s k',
        's s S S S S s s',
        's n s e e s n s',
        's B b n n b B s',
        'k o o s s o o k',
        'n o o N e o o n',
        'k e n N n n e k',
        'k k l m m l k k'], k)
    # Combed straight back from a high brow: long streaks, a band of light over the crown.
    for x in range(8):
        for y in range(8):
            v = .56 + .22 * math.sin(x * 2.4 + 1) + .24 * max(0, 1 - abs(y - 4.5) / 1.8)
            s.put(HEAD, 1, 'top', x, y, h(v - (.2 if y == 7 and x % 3 == 1 else 0)))
    for x in range(8):
        s.put(HEAD, 0, 'front', x, 0, h(.42 + .24 * math.sin(x * 2.4 + 1)))
        s.put(HEAD, 1, 'front', x, 0, h(.7 + .22 * math.sin(x * 2.4 + 1)))
    s.put(HEAD, 0, 'front', 0, 1, h(.5))
    s.put(HEAD, 0, 'front', 7, 1, h(.42))
    swept = ['.#######', '########', '.#######', '..######', '...#####', '...#####', '....####', '.....###']
    for sd in ('left', 'right'):
        for y, row in enumerate(swept if sd == 'left' else mirrored(swept)):
            for x, letter in enumerate(row):
                if letter == '#':
                    s.put(HEAD, 1, sd, x, y, h(.52 + .24 * math.sin(y * 2.5 + 1 + x * .5) + (.12 if y < 2 else 0)))
    hair_over(s, 'back', ['########'] * 8, h, 6, 2)
    # The glasses stand off his face: two rounds of smoked glass, the sun caught in the top of each, brass between and back to the ears.
    for x0 in (1, 5):
        for x, y, v in ((0, 4, .55), (1, 4, .3), (0, 5, .2), (1, 5, .4)):
            s.put(HEAD, 1, 'front', x0 + x, y, SMOKE(v))
        s.put(HEAD, 1, 'front', x0, 4, ORANGE(1))
    for x, v in ((0, .3), (3, .66), (4, .46), (7, .3)):
        s.put(HEAD, 1, 'front', x, 4, BRASS(v))
    for sd in ('left', 'right'):
        for x in range(4):
            s.put(HEAD, 1, sd, x if sd == 'left' else 7 - x, 4, BRASS(.62 - .1 * x))

    # Under the coat: a waistcoat, its chain, a stock with a pin in it.
    torso(s, 0, 0, 11, lambda sd, x, y, v: INKY(v + .08 + (.14 if x == 2 else 0)) if sd == 'front' and 2 <= x <= 5 else c(v + p.crease(sd, x, y) * .8))
    ends(s, 0, lambda x, y: c(.8), lambda x, y: INKY(.1))
    for x, y, v in ((2, 0, .6), (3, 0, .95), (4, 0, .8), (5, 0, .5), (3, 1, .8), (4, 1, .62), (3, 2, .5)):
        s.put(BODY, 0, 'front', x, y, WHITE(v))
    s.put(BODY, 0, 'front', 3, 1, ORANGE(.95))
    for y in (3, 5, 7, 9):
        s.put(BODY, 0, 'front', 3, y, BRASS(.95 if y < 8 else .7))
    for x, y, v in ((4, 7, .8), (5, 8, .6)):
        s.put(BODY, 0, 'front', x, y, BRASS(v))

    def coat(sd, x, y, v):
        if sd == 'front':
            if 2 <= x <= 5:
                return None
            if x in (1, 6):                                       # the facings, turned back to show the lining
                return ORANGE(.84 - .035 * y + (.1 if y in (2, 3) else 0))
            return c(v + .2 - (.3 if y == 9 else -.12 if y == 8 else 0))
        v += p.crease(sd, x, y) * .8
        if sd == 'back' and x in (3, 4) and y > 7:
            v -= .22
        return c(v + .06 - (.24 if y == 8 else 0))
    torso(s, 1, 2, 11, coat)
    # The collar stands to his jaw, orange inside it.
    for x, y, v in ((0, 0, .8), (1, 0, .95), (6, 0, .95), (7, 0, .8), (0, 1, .5), (7, 1, .5)):
        s.put(BODY, 1, 'front', x, y, c(v))
    for x, v in ((1, .9), (6, .74)):
        s.put(BODY, 1, 'front', x, 1, ORANGE(v))
    torso(s, 1, 0, 1, lambda sd, x, y, v: c(v + (.34 if y == 0 else .04)), ('back', 'left', 'right'))
    seal(s, 1)

    sleeves(s, p, c, 8)
    cover(s, 'arm', 1, 7, 8, lambda w, sd, i, y, v, n: BRASS(.9) if sd == 'outer' and i == 2 and y == 8 else ORANGE(v + (.24 if y == 7 else -.06)))      # cuffs turned back
    cover(s, 'arm', 0, 9, 11, lambda w, sd, i, y, v, n: WHITE(v + (.24 if y == 9 else .16) - (.2 if y == 11 and i % 2 else 0) - (.16 if sd == 'back' and i in (1, 2) and y == 10 else 0)))
    caps(s, 'arm', 0, None, lambda i, y: WHITE(.4))
    for w in (0, 1):
        for i in range(4):
            limb(s, 'arm', w, 0, 'top', i, 1, BRASS(.7 if i % 2 else .45))

    # To the shin: it opens as he walks, and the lining shows.
    cover(s, 'leg', 0, 0, 7, lambda w, sd, i, y, v, n: SMOKE(v + .2 + folds(KNEE, w, sd, i, y) * .6))
    caps(s, 'leg', 0, lambda i, y: SMOKE(.4), None)

    def boot(w, sd, i, y, v, n):
        return SMOKE(.05) if y == 11 else SMOKE(v + .1 + (.4 if sd == 'front' and i == 1 and y in (8, 9) else 0))
    cover(s, 'leg', 0, 8, 11, boot)
    caps(s, 'leg', 0, None, lambda i, y: SMOKE(.3 if (i + y) % 2 else .1))

    def skirts(w, sd, i, y, v, n):
        if sd == 'inner':
            return ORANGE(.4 - .02 * y) if i == 0 and y < 8 else None
        if sd == 'front' and i == 3:
            return ORANGE(.8 - .05 * y)
        if sd == 'back' and i == 3:
            return c(.1)
        if y == 8:
            return ORANGE(.3) if i % 2 else c(.2)
        return c(v + .06 + (-.2 if i == 2 and y > 1 else .08 if i == 1 else 0) + (.1 if y == 7 else 0))
    cover(s, 'leg', 1, 0, 8, skirts)
    return s


def nell():
    """Hugh's daughter, seven, in the dress she had on for going to meet him (dungeon/TunnelGeometry.ABOARD)."""
    p, s = Person(85, SKIN['fair'], HAIR['brown'], EYES['green'], True, False, 'wide grin'), Skin(False)
    bare_arms(s, p)
    bare(True)(s, p, 'red')
    dress('yellow')(s, p)
    STYLES['ponytail'](s, p)
    return s


PEOPLE = {
    **{f'civilian/civilian_{number:02d}': draw for number, draw in TOWN.items()},
    **{f'civilian/civilian_{51 + which}': lambda which=which: surveyor(which) for which in range(3)},
    'civilian/civilian_54': nell,
    'officer/officer_0': lambda: officer(0, 'fair', 'brown', 'short', 'dark', 'thick'),
    'officer/officer_1': lambda: officer(1, 'tawny', 'black', 'bun', 'green', 'wide broad'),
    'officer/officer_2': lambda: officer(2, 'umber', 'black', 'buzz', 'brown', 'broad', 'moustache'),
    'officer/officer_3': lambda: officer(3, 'porcelain', 'blonde', 'ponytail', 'dark', 'smile'),
    'officer/officer_4': lambda: officer(4, 'olive', 'grey', 'short', 'dark', 'thick', 'moustache'),
    'officer/officer_5': lambda: officer(5, 'ebony', 'dark', 'bun', 'blue', 'wide broad smile'),
    'meridian_guard_0': lambda: guard(0, (198, 158, 130), 'dark', False, 'stern'),
    'meridian_guard_1': lambda: guard(1, (122, 82, 58), 'black', False, 'thick broad'),
    'meridian_guard_2': lambda: guard(2, (224, 184, 156), 'light', True, 'thin small'),
    'meridian_guard_3': lambda: guard(3, (168, 124, 92), 'black', True, 'broad'),
    'director': director,
}


if __name__ == '__main__':
    made = {name: draw() for name, draw in PEOPLE.items()}
    for name, s in made.items():
        s.im.save(paint.OUT / f'{name}.png', optimize=True)
    print(len(made), 'skins')
    if '--sheet' in sys.argv:
        path = sys.argv[sys.argv.index('--sheet') + 1]
        paint.sheet([(name, s.im, s.slim) for name, s in made.items()], path)
        print(path)
