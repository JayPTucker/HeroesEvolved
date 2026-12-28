"""The skins of Claire, Peter, Lily, Theresa, Guynorman and Sylar (entity/client: StoryActorRenderer, CompanionRenderer, SylarRenderer), 64 x 64.

    py -3 tools/generate-companion-skins.py                 writes the skins
    py -3 tools/generate-companion-skins.py --sheet out.png  also draws every skin from all round, to look at

The clothes, colours and hair follow the reference pictures the user picked, and the user approved this set (December 22,
2026). Every pixel is painted here, never shrunk or traced from a picture, and the badge on the uniform is our own.
  claire_bennet    the cheerleading uniform: white V-necked top, red sleeves, red skirt edged white and gold; long wavy hair
  claire_refuge    an open navy leather jacket, charcoal top, washed grey jeans, black canvas shoes; the hair straight
  claire_fallen    the same after the black hole and a wood: soot, a torn sleeve and knee, a hand that is bleeding
  claire_mended    the same washed and mended, the sleeve pushed up off what will scar; claire_asleep: her eyes shut
  peter_petrelli   a dark shirt rolled to the elbow, blue jeans, a silver watch; black hair either side of the face
  peter_worn       the same after the fight: soot and cuts, the face still clear
  peter_bandaged   the same, patched up: pale, torn where the sword went through, the bandage under it
  mending_clothes  Peter once he is home: blue scrubs over a white long-sleeved shirt
  peter_old        forty-one years on: grey, stubbled, the same shirt and jeans faded, a shop apron (approved December 22, 2026)
  lily             Guynorman's daughter: a long yellow scarf, a dark teal duffel coat, a bag with her notebook in it
  theresa          Lily's mother: dark curls going grey at one temple, a mustard cardigan she knitted, a cream top, jeans turned up, brown flats
  guynorman        Lily's father: a teal polo with a white-tipped collar, pressed khakis, white sneakers, a black watch; sandy hair, a smile.
                   His head is copied into tools/generate-guynorman.py, for who he turns into
  sylar            a plain black shirt worn loose, dark trousers; black hair combed back, heavy brows, stubble

How it is drawn: a colour is a ramp of six tones, dark to light, and everything painted is a *value* on it (0 to 1).
cloth() gives each pixel its value from the side of the body it is on and its height; folds, seams and trims move it.
So another version of someone is a new outfit function (or a pass over a finished one, as worn() is), not new pixels.
The women are on the slim-armed layout (arms three wide), the men on the wide one.
"""
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parent.parent / 'src/main/resources/assets/heroesevolved/textures/entity'



def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def mix(a, b, k):
    k = max(0.0, min(1.0, k))
    return tuple(a[i] + (b[i] - a[i]) * k for i in range(3))


class Ramp:
    """Six tones of one material, dark to light; the darks lean cool and the lights warm."""

    def __init__(self, *tones):
        self.tones = [rgb(t) for t in tones]

    def __call__(self, v):
        return self.tones[max(0, min(len(self.tones) - 1, round(v * (len(self.tones) - 1))))]


# Claire
C_SKIN = Ramp('b57a62', 'cf9478', 'e2ab8c', 'efbf9f', 'f6ceb0', 'fbdcc2')


BLONDE = Ramp('7d5627', 'a37a3c', 'c79c52', 'dfb96b', 'eed08a', 'f9e7b2')


# Peter
P_SKIN = Ramp('a06c52', 'ba8264', 'd09a79', 'e0ae8c', 'eabd9d', 'f3ceb0')


UMBER = Ramp('1f1410', '2f1f18', '412c21', '563b2b', '6f4e38', '8b664a')
SLATE = Ramp('1f2a36', '2a3947', '384a5b', '475c6f', '5a7085', '70879c')
CHAR = Ramp('1b1c20', '26272c', '32343a', '40424a', '50525b', '62656f')
BOOT = Ramp('241611', '352118', '492e21', '5f3e2d', '77513b', '91674c')
GAUZE = Ramp('9c9282', 'b8ae9c', 'd0c7b5', 'e2dbcb', 'eee9dc', 'f8f5ec')


# The night coat
W_SKIN = Ramp('8a6450', 'a67c65', 'c09680', 'd3ab94', 'dfbba5', 'ebccb8')


HEAD, BODY, RARM, LARM, RLEG, LLEG = 'head', 'body', 'rarm', 'larm', 'rleg', 'lleg'


class Skin:
    """A 64 x 64 player skin, painted by body part, layer (0 the body, 1 what stands off it), side and pixel."""

    def __init__(self, slim):
        self.slim = slim
        self.im = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
        a = 3 if slim else 4
        # part: ((x, y) of the inner box, (x, y) of the outer one), width, height, depth
        self.parts = {HEAD: ((0, 0), (32, 0), 8, 8, 8), BODY: ((16, 16), (16, 32), 8, 12, 4),
                      RARM: ((40, 16), (40, 32), a, 12, 4), LARM: ((32, 48), (48, 48), a, 12, 4),
                      RLEG: ((0, 16), (0, 32), 4, 12, 4), LLEG: ((16, 48), (0, 48), 4, 12, 4)}

    def rect(self, part, layer, side):
        """x, y, width, height of one side in the image."""
        *at, w, h, d = self.parts[part]
        x, y = at[layer]
        return {'top': (x + d, y, w, d), 'bottom': (x + d + w, y, w, d), 'right': (x, y + d, d, h),
                'front': (x + d, y + d, w, h), 'left': (x + d + w, y + d, d, h), 'back': (x + 2 * d + w, y + d, w, h)}[side]

    def put(self, part, layer, side, x, y, c):
        rx, ry, w, h = self.rect(part, layer, side)
        if 0 <= x < w and 0 <= y < h:
            self.im.putpixel((rx + x, ry + y), (0, 0, 0, 0) if c is None else tuple(max(0, min(255, round(v))) for v in c) + (255,))

    def get(self, part, layer, side, x, y):
        rx, ry, w, h = self.rect(part, layer, side)
        return self.im.getpixel((rx + x, ry + y))


# ---- sides of the body, so left and right are painted once

LIMBS = {'arm': (RARM, LARM), 'leg': (RLEG, LLEG)}


def limb(s, kind, which, layer, side, i, y, c):
    """
    A pixel of an arm or leg, mirrored: side is front, back, outer, inner, top or bottom; i counts from the outside in
    (front, back, top, bottom) or from the front back (outer, inner). which: 0 the right limb, 1 the left.
    """
    part = LIMBS[kind][which]
    w, d = s.parts[part][2], s.parts[part][4]
    if side in ('outer', 'inner'):
        real = 'right' if (side == 'outer') == (which == 0) else 'left'
        x = d - 1 - i if real == 'right' else i
    else:
        real = side
        flip = (side == 'back') == (which == 0) if side in ('front', 'back') else which == 1
        x = w - 1 - i if flip else i
    s.put(part, layer, real, x, y, c)


SIDE = {'front': 0.0, 'outer': -.05, 'back': -.07, 'inner': -.17, 'right': -.07, 'left': -.07, 'top': .13, 'bottom': -.3}


def cloth(side, i, y, w, h, base=.55, drop=.16):
    """The value of plain cloth: lit from above, turning away at the edges of the front and back."""
    v = base + SIDE[side] + drop * (.5 - y / max(1, h - 1))
    if side in ('front', 'back') and i in (0, w - 1):
        v -= .09
    return v


SIDES = ('front', 'back', 'outer', 'inner')


def cover(s, kind, layer, y0, y1, paint, sides=SIDES):
    """Paints rows y0..y1 of both limbs: paint(which, side, i, y, plain cloth's value, width) gives a colour or None."""
    for which in (0, 1):
        for side in sides:
            part = LIMBS[kind][which]
            w = s.parts[part][4] if side in ('outer', 'inner') else s.parts[part][2]
            for y in range(y0, y1 + 1):
                for i in range(w):
                    c = paint(which, side, i, y, cloth(side, i, y, w, 12), w)
                    if c is not None:
                        limb(s, kind, which, layer, side, i, y, c)


def caps(s, kind, layer, top, bottom):
    """The two ends of both limbs."""
    for which in (0, 1):
        w = s.parts[LIMBS[kind][which]][2]
        for i in range(w):
            for y in range(4):
                if top is not None:
                    limb(s, kind, which, layer, 'top', i, y, top(i, y))
                if bottom is not None:
                    limb(s, kind, which, layer, 'bottom', i, y, bottom(i, y))


def torso(s, layer, y0, y1, paint, sides=('front', 'back', 'right', 'left')):
    """Rows of the body: paint(side, x, y, value). On the sides x runs as in the image: right's last column meets the front."""
    for side in sides:
        w = 8 if side in ('front', 'back') else 4
        for y in range(y0, y1 + 1):
            for x in range(w):
                c = paint(side, x, y, cloth(side, x, y, w, 12))
                if c is not None:
                    s.put(BODY, layer, side, x, y, c)


def ends(s, layer, top, bottom):
    for x in range(8):
        for y in range(4):
            if top is not None:
                s.put(BODY, layer, 'top', x, y, top(x, y))
            if bottom is not None:
                s.put(BODY, layer, 'bottom', x, y, bottom(x, y))


# Where cloth bends: creases pressed at the elbow and the knee, gathered at the wrist and the ankle.
ELBOW = {('front', 1, 5): -.2, ('front', 2, 4): -.2, ('front', 0, 6): .16, ('outer', 1, 5): -.2, ('outer', 2, 6): -.2, ('outer', 0, 4): .16,
         ('outer', 2, 5): .14, ('back', 1, 5): .16, ('back', 0, 6): -.18, ('inner', 1, 4): -.16, ('inner', 0, 5): -.16, ('inner', 2, 8): -.14,
         ('front', 1, 8): -.16, ('front', 0, 9): -.14, ('outer', 3, 9): -.18, ('outer', 1, 8): .14, ('back', 1, 9): -.16, ('outer', 1, 1): .14,
         ('front', 1, 1): .14}


KNEE = {('front', 1, 5): .18, ('front', 2, 5): .18, ('front', 0, 6): -.18, ('front', 1, 6): -.18, ('front', 3, 4): -.18, ('front', 2, 2): -.16,
        ('front', 3, 1): -.18, ('outer', 1, 5): -.18, ('outer', 2, 6): -.18, ('outer', 1, 2): .14, ('back', 1, 5): -.2, ('back', 2, 6): -.2,
        ('back', 0, 5): .14, ('back', 1, 1): .14, ('back', 2, 1): .14, ('front', 1, 9): -.18, ('front', 2, 8): .14, ('outer', 2, 9): -.18,
        ('outer', 1, 8): .12, ('back', 2, 9): -.18, ('inner', 1, 6): -.14, ('inner', 2, 9): -.14}


def folds(table, which, side, i, y):
    """Creases for a pixel; the left limb's run a row lower, so the two don't match like a stencil."""
    return table.get((side, i, y - which), 0)


# ---- heads

def grid(s, layer, side, rows, key, part=HEAD, x0=0, y0=0):
    """Pixels drawn as letters: key gives each letter's colour; a dot leaves what is there."""
    for y, row in enumerate(rows):
        for x, letter in enumerate(row.replace(' ', '')):
            if letter != '.':
                s.put(part, layer, side, x0 + x, y0 + y, key[letter])


def strand(x, y, seed, sheen):
    """The value of hair: locks a pixel or two wide, broken along their length, and a band of light round the head."""
    lock = math.sin(x * 2.1 + seed) * .5 + math.sin(x * .9 + seed * 2.7 + y * .35) * .5
    v = .44 + .17 * lock - .02 * y
    if sheen is not None:
        off = abs(y - sheen - .6 * math.sin(x * 1.3 + seed))
        v += .3 * max(0, 1 - off / 1.3)
    return v


def skull(s, skin, ramp, side_hair, back_hair, seed):
    """
    The head under the hair: skin all round, the crown and the back in hair. side_hair: eight rows of eight for the
    left side as it is in the image (its first column meets the face), # hair, s shaved short, . skin.
    """
    for y in range(8):
        for x in range(8):
            s.put(HEAD, 0, 'front', x, y, skin(.72))
            s.put(HEAD, 0, 'bottom', x, y, skin(.3 if y > 1 else .4))
            # The crown: locks run from the crown's whorl forward and back, lit across the middle.
            s.put(HEAD, 0, 'top', x, y, ramp(strand(x, 0, seed, None) + .2 * max(0, 1 - abs(y - 4.4) / 2.2) - (.08 if y < 2 else 0)))
            b = back_hair[y][x]
            s.put(HEAD, 0, 'back', x, y, ramp(strand(x, y, seed + 1, 2)) if b == '#' else skin(.5))
            for side in ('left', 'right'):
                h = side_hair[y][x]
                at = x if side == 'left' else 7 - x
                c = ramp(strand(x, y, seed + 2, 2) - .06) if h == '#' else mix(ramp(.3), skin(.4), .42) if h == 's' else skin(.6 - .02 * y - (.1 if x > 4 else 0))
                s.put(HEAD, 0, side, at, y, c)
    # The ears: a lit rim and a dark fold.
    for side in ('left', 'right'):
        for x, y, v in ((3, 4, .78), (4, 4, .5), (3, 5, .62), (4, 5, .34)):
            if side_hair[y][x] != '#':
                s.put(HEAD, 0, side, x if side == 'left' else 7 - x, y, skin(v))


def hair_over(s, side, rows, ramp, seed, sheen=2, lift=.07):
    """Hair standing off the head on one side: # a lock, a dot nothing. Its lowest pixels are darker, so locks end."""
    rows = [r.replace(' ', '') for r in rows]
    for y, row in enumerate(rows):
        for x, letter in enumerate(row):
            if letter == '.':
                continue
            tip = y + 1 >= len(rows) or rows[y + 1][x] == '.'
            s.put(HEAD, 1, side, x, y, ramp(strand(x, y, seed, sheen) + lift - (.14 if tip and side != 'top' else 0)))


def mirrored(rows):
    return [r.replace(' ', '')[::-1] for r in rows]


# ------------------------------------------------------------------
# Claire
# ------------------------------------------------------------------

def claire_face(s, fringe):
    k = {'w': rgb('fbf6f0'), 'u': rgb('e3d5cf'), 'i': rgb('2f5b4c'), 'I': rgb('5f9a78'), 'b': BLONDE(.24), 'l': rgb('5a2c22'),
         's': C_SKIN(.72), 'S': C_SKIN(.92), 'k': C_SKIN(.5), 'n': C_SKIN(.56), 'c': rgb('eea791'), 'm': rgb('c4665c'), 'M': rgb('d98374'),
         'f': rgb('dc9f80')}
    grid(s, 0, 'front', [
        's s s S S s s s',
        's s S S S S s s',
        's s S S S S s s',
        'k b b s s b b k',
        'k w i s s i w k',
        'k u I S S I u k',
        's c f n n f c s',
        'k s s m M s s k'], k)
    # The fringe, painted on the brow and shaded under.
    for y, row in enumerate(fringe):
        for x, letter in enumerate(row.replace(' ', '')):
            if letter == '#':
                s.put(HEAD, 0, 'front', x, y, BLONDE(strand(x, y, 5, 1)))
            elif letter == '-':
                s.put(HEAD, 0, 'front', x, y, C_SKIN(.46))


CLAIRE_SIDE = ['########', '########', '########', '#.######', '...#####', '....####', '.....###', '......##']
CLAIRE_BACK = ['########'] * 7 + ['.######.']


def claire_head(s, fringe, front, side, back, under=CLAIRE_SIDE):
    skull(s, C_SKIN, BLONDE, under, CLAIRE_BACK, 3)
    claire_face(s, fringe)
    hair_over(s, 'top', ['########'] * 8, BLONDE, 3, None)
    for y in range(8):   # the parting, off to her left
        if y > 2:
            s.put(HEAD, 1, 'top', 5, y, BLONDE(.16))
            s.put(HEAD, 1, 'top', 4, y, BLONDE(.72))
    hair_over(s, 'front', front, BLONDE, 5, 1)
    hair_over(s, 'left', side, BLONDE, 8)
    hair_over(s, 'right', mirrored(side), BLONDE, 9)
    hair_over(s, 'back', back, BLONDE, 4)


def claire_hands(s, y0):
    cover(s, 'arm', 0, y0, 11, lambda w, side, i, y, v, n: C_SKIN(v + .14 - (.16 if y == 11 and i % 2 else 0)))
    caps(s, 'arm', 0, None, lambda i, y: C_SKIN(.4))


def peter_hands(s, y0):
    cover(s, 'arm', 0, y0, 11, lambda w, side, i, y, v, n: P_SKIN(v + .1 - (.16 if y == 11 and i % 2 else 0)))
    caps(s, 'arm', 0, None, lambda i, y: P_SKIN(.38))


def wrap(s, layer, y0, y1, only=None):
    """A bandage round his middle: rows of gauze, each lapping over the one below, a line of shade between."""
    def turn(side, x, y, v):
        if only is not None and not only(side, x, y):
            return None
        lean = (x + (0 if side in ('front', 'right') else 1)) // 4
        return GAUZE(v + .34 - (.36 if (y - y0 + lean) % 2 else 0))
    torso(s, layer, y0, y1, turn)


def pale(s, k=.16):
    """The colour gone out of his face and hands."""
    skin = {t for t in P_SKIN.tones}
    for y in range(64):
        for x in range(64):
            r, g, b, a = s.im.getpixel((x, y))
            if a and (r, g, b) in skin:
                s.im.putpixel((x, y), tuple(round(v) for v in mix((r, g, b), (226, 216, 214), k)) + (255,))


def worn(s):
    """
    After the fight: soot in smears along the way the cloth hangs, scuffed edges, small cuts. The eyes, the brows and the
    mouth are left alone, so he still reads as himself.
    """
    face = s.rect(HEAD, 0, 'front')
    keep = {(face[0] + x, face[1] + y) for x, y in ((1, 4), (2, 4), (5, 4), (6, 4), (1, 3), (2, 3), (5, 3), (6, 3), (3, 7), (4, 7), (3, 5))}
    soot = rgb('231c19')
    for y in range(64):
        for x in range(64):
            c = s.im.getpixel((x, y))
            if not c[3] or (x, y) in keep:
                continue
            smear = math.sin(x * .8 + y * .31 + 1.7) * .55 + math.sin(y * .52 - x * .23) * .45
            k = 0 if smear < -.15 else .16 if smear < .25 else .32 if smear < .6 else .46
            if face[0] <= x < face[0] + 8 and face[1] <= y < face[1] + 8:
                k *= .55                                # his face is wiped, not buried
            s.im.putpixel((x, y), tuple(round(v) for v in mix(c[:3], soot, k)) + (255,))
    for x, y in ((6, 2), (0, 5), (1, 6)):
        s.put(HEAD, 0, 'front', x, y, mix(P_SKIN(.5), soot, .5))   # a smudge at the temple and on the cheek
    dark, wet = rgb('6e1512'), rgb('9c2a20')
    # A cut over his left brow with a thread run down beside the eye, a split lip, a graze on the cheekbone.
    for x, y, c in ((6, 2, wet), (7, 3, dark), (7, 4, dark), (4, 7, wet), (1, 5, mix(P_SKIN(.4), dark, .6))):
        s.put(HEAD, 0, 'front', x, y, c)
    # Through the henley, and at a torn shoulder and knuckles.
    for x, y, c in ((3, 5, dark), (4, 5, wet), (4, 6, dark), (3, 6, wet), (4, 7, dark), (4, 8, dark), (3, 9, dark)):
        s.put(BODY, 0, 'front', x, y, c)
    for side, i, y, c in (('front', 1, 3, P_SKIN(.4)), ('front', 2, 3, wet), ('outer', 0, 3, SLATE(.4)), ('front', 1, 4, dark)):
        limb(s, 'arm', 1, 0, side, i, y, c)
    for i, y in ((0, 10), (2, 11)):
        limb(s, 'arm', 0, 0, 'front', i, y, dark)
    for i, y, c in ((1, 5, P_SKIN(.4)), (2, 5, dark), (1, 4, CHAR(.9)), (2, 6, CHAR(.95))):
        limb(s, 'leg', 0, 0, 'front', i, y, c)                       # a torn knee
    return s


WHITE = Ramp('9a9daa', 'b9bcc7', 'd3d6dc', 'e6e8ec', 'f3f4f6', 'fdfdfd')
RED = Ramp('4c0c10', '701318', '961a1f', 'b92428', 'd03834', 'e2584d')
GOLD = Ramp('74500f', 'a07217', 'c99423', 'e4b43a', 'f2cc5b', 'fbe496')
LEATHER = Ramp('0b0e15', '131822', '1c2330', '283242', '3b475a', '5b6a80')
RIB = Ramp('1d2024', '292d32', '383d43', '484e55', '5a6169', '6f777f')
WASHED = Ramp('2a2d32', '393d43', '4b5057', '5f656c', '757b83', '9096a0')
CANVAS = Ramp('0c0c0f', '151519', '1f1f24', '2b2b31', '3b3b42', '505058')
JET = Ramp('0b090b', '131012', '1d191b', '292427', '3d3639', '5a5154')
ESPRESSO = Ramp('110c0d', '1b1415', '271f20', '352b2b', '473b3a', '5e504d')
DENIM = Ramp('121b2c', '1b2840', '273758', '35496f', '4a628c', '6a85ac')
SILVER = Ramp('3b3f45', '686e76', '949aa2', 'b8bec5', 'd7dbdf', 'f4f6f7')
SCRUB = Ramp('0a1f38', '0f2f50', '15426a', '1d5886', '2c70a2', '4a8fc0')
BLACK = Ramp('060607', '0d0e10', '161719', '212326', '33363b', '50545b')
# Peter forty-one years on (Volume Two, Chapter One): the same tones, older
OLDER = {'P_SKIN': Ramp('946650', 'ae7c62', 'c69379', 'd6a78b', 'e2b99d', 'edcab2'),
         'JET': Ramp('4a4b51', '66686f', '83868d', 'a2a5ab', 'c1c4c9', 'dfe1e4'),          # his hair, grey
         'ESPRESSO': Ramp('231c1b', '332a28', '453a38', '584b48', '6d5f5b', '877772'),      # the dark shirt, washed thin
         'DENIM': Ramp('232d3b', '313e50', '435366', '56687d', '6d8096', '8a9bae')}
BROW = Ramp('26262b', '35353b', '45464d', '5a5b62', '70727a', '8a8c94')
APRON = Ramp('6e6250', '887a64', 'a2937a', 'b9aa90', 'cdbfa6', 'e0d5c0')
# Lily, Guynorman's daughter: her mother's dark hair and warm skin, her father's green eyes
L_SKIN = Ramp('a56c50', 'bf8464', 'd49a78', 'e3af8c', 'edc09e', 'f5d2b4')
CHESTNUT = Ramp('241513', '35201b', '4a2d24', '62402f', '7f573d', 'a07450')
SCARF = Ramp('8a5a12', 'b57d1a', 'd99f26', 'f0bd3a', 'fad25a', 'ffe891')
DUFFEL = Ramp('10262c', '18353d', '224751', '2e5b66', '3d717c', '558c96')
CORD = Ramp('3a2620', '4f342b', '654438', '7b5546', '926957', 'aa8270')
SABLE = Ramp('140d0d', '221615', '33211e', '482f29', '644539', '86624f')
SILVERED = Ramp('3d3533', '57504d', '7a726d', '9b938d', 'bbb4ad', 'd9d4cd')
T_SKIN = Ramp('8f5c42', 'aa7354', 'c18a68', 'd29d7a', 'dfaf8c', 'ebc2a2')
MUSTARD = Ramp('5f4214', '80591a', 'a37423', 'c18e30', 'd6a746', 'e8c06a')
CREAM = Ramp('9d968a', 'b9b2a5', 'd2ccc0', 'e4dfd5', 'f0ece4', 'faf8f3')
BAG = Ramp('3a2114', '54311c', '6f4427', '8b5933', 'a67243', 'c08f5c')
# Guynorman, before: the colours of the clothes he still has on when he has changed (tools/generate-guynorman.py)
G_SKIN = Ramp('9c6b52', 'ba8769', 'd1a182', 'dfb294', 'e9c1a3', 'f4d5bc')
HAZEL = Ramp('4a3220', '634529', '7b5735', '916b45', 'aa8458', 'c6a274')
POLO = Ramp('0f474c', '17616a', '1e757c', '26868c', '3a9da1', '5bb8ba')
KHAKI = Ramp('77653f', '917c54', 'a78f64', 'bca67b', 'cebb92', 'e0d0ac')

SLACKS = Ramp('0a0a0c', '121316', '1b1c20', '26282d', '34373d', '484c54')


# ------------------------------------------------------------------ Claire

def claire_waves(s, locks, back, seed):
    """Her hair over the shoulders and down the back, on the body's outer layer."""
    for side, rows in (('front', locks), ('back', back)):
        for y, row in enumerate(rows):
            for x, letter in enumerate(row):
                if letter == '#':
                    tip = y + 1 >= len(rows) or rows[y + 1][x] != '#'
                    s.put(BODY, 1, side, x, y, BLONDE(strand(x, y, seed, 1.5) + .06 - (.16 if tip else 0)))
    for side in ('left', 'right'):
        for y in (0, 1):
            for x in range(4):
                s.put(BODY, 1, side, x, y, BLONDE(strand(x, y, seed + 1, 1) - .04 - (.14 if y == 1 else 0)))


def claire_uniform():
    s = Skin(True)
    # Long and wavy: parted off centre, a curl beside each cheek.
    claire_head(s, ['########', '##-..-##', '#-....-#', '#......#'],
                ['# # # # # # # #', '# # # . . # # #', '# # . . . . # #', '# . . . . . . #', '# . . . . . . #', '# . . . . . . #', '# . . . . . . #', '# . . . . . . #'],
                ['########', '########', '########', '########', '########', '########', '########', '########'],
                ['########'] * 8)
    claire_waves(s, ['##....##', '##....##', '##....##', '#.....##', '##....#.', '#.....##', '......#.'],
                 ['########', '########', '########', '########', '########', '.######.', '.##.###.', '..#..#..'], 3)

    def sweater(side, x, y, v):
        if side == 'front':
            dip = min(x, 7 - x)
            # A V neck, its edge a line of shade, skin inside it.
            if dip >= 2 and y < dip:
                return C_SKIN(v + .04 - .12 * (y == 0))
            if (x, y) in ((2, 2), (5, 2), (3, 3), (4, 3)):
                return WHITE(v - .12)
            v += {(1, 4): -.18, (6, 5): -.18, (5, 8): -.2, (6, 7): -.14, (4, 6): .1, (3, 8): -.14}.get((x, y), 0)
        elif side == 'back':
            v += {(2, 7): -.18, (5, 7): -.18, (3, 8): -.14, (4, 6): .1}.get((x, y), 0)
        return WHITE(v + .26)

    torso(s, 0, 0, 8, sweater)
    torso(s, 0, 9, 9, lambda side, x, y, v: WHITE(v + (.3 if x % 2 else .06)))       # the ribbed hem
    # The crest: a round gold badge with a star of the same gold on red. Ours, not the school's.
    for x, y, c in ((2, 5, mix(GOLD(.5), WHITE(.7), .55)), (3, 5, GOLD(.85)), (4, 5, mix(GOLD(.5), WHITE(.7), .55)), (2, 6, GOLD(.65)), (3, 6, RED(.6)), (4, 6, GOLD(.65)),
                    (2, 7, mix(GOLD(.3), WHITE(.6), .5)), (3, 7, GOLD(.45)), (4, 7, mix(GOLD(.3), WHITE(.6), .5))):
        s.put(BODY, 0, 'front', x, y, c)
    ends(s, 0, lambda x, y: WHITE(.8), lambda x, y: RED(.15))

    def skirt(x, y, v, side):
        # A plain red skirt: soft folds, not stripes.
        return RED(v + .1 + {0: -.1, 1: .1, 2: 0, 3: -.06}[x % 4])

    torso(s, 0, 10, 11, lambda side, x, y, v: skirt(x, y, v, side))
    torso(s, 1, 10, 11, lambda side, x, y, v: skirt(x, y, v, side))

    cover(s, 'arm', 0, 0, 9, lambda w, side, i, y, v, n: RED(v + .12 + folds(ELBOW, w, side, i, y) - (.24 if y == 9 and i % 2 else 0)))
    caps(s, 'arm', 0, lambda i, y: RED(.8), None)
    claire_hands(s, 10)
    cover(s, 'arm', 1, 9, 9, lambda w, side, i, y, v, n: RED(v + (.2 if i % 2 else -.04)))

    # Shorts under the skirt, bare legs, white socks and shoes.
    cover(s, 'leg', 0, 0, 4, lambda w, side, i, y, v, n: RED(v - .22))
    cover(s, 'leg', 0, 5, 8, lambda w, side, i, y, v, n: C_SKIN(v + .1 + {('front', 1, 6): .14, ('front', 2, 6): .1, ('front', 1, 7): -.12, ('back', 1, 6): -.14, ('back', 2, 6): -.14}.get((side, i, y), 0) - (.12 if y == 5 else 0)))
    caps(s, 'leg', 0, lambda i, y: RED(.2), None)

    def hem(w, side, i, y, v, n):
        """To the knee: white then gold along the hem, and up the slit on her left thigh."""
        if side == 'inner':
            return None
        if side == 'front' and w == 1 and y < 5:
            # The slit runs up from the hem beside the seam: gold, then white, then the skirt.
            if i == 2:
                return GOLD(v + .16) if y >= 1 else RED(v + .1)
            if i == 1:
                return WHITE(v + .3) if y >= 1 else RED(v + .1)
            if i == 3:
                return RED(v - .12)
        if y == 5:
            return GOLD(v + .16)
        if y == 4:
            return WHITE(v + .34)
        return skirt(i, y, v, side)

    cover(s, 'leg', 1, 0, 5, hem)

    def shoe(w, side, i, y, v, n):
        if y == 9:
            return WHITE(v + .34)
        if y == 11:
            return WHITE(v + .06)
        return RED(.62) if side == 'outer' and i in (1, 2) else SILVER(.62) if side == 'front' and i in (1, 2) else WHITE(v + .3)

    cover(s, 'leg', 0, 9, 11, shoe)
    caps(s, 'leg', 0, None, lambda i, y: WHITE(.3 if (i + y) % 2 else .1))
    cover(s, 'leg', 1, 9, 9, lambda w, side, i, y, v, n: WHITE(v + (.36 if i % 2 else .18)))
    return s


def claire_jacket():
    s = Skin(True)
    # Straight, parted in the middle, down to the chest.
    claire_head(s, ['########', '##-..-##', '#-....-#', '#......#'],
                ['# # # # # # # #', '# # # . . # # #', '# # . . . . # #', '# . . . . . . #', '# . . . . . . #', '# . . . . . . #', '# . . . . . . #', '# . . . . . . #'],
                ['########'] * 8, ['########'] * 8)

    def body(side, x, y, v):
        if side == 'front' and 2 <= x <= 5:
            if y == 0 or y == 1 and x in (3, 4):
                return C_SKIN(v + (.04 if x in (3, 4) else -.14))
            v += (.06 if x % 2 else -.06) - (.2 if x in (2, 5) else 0) + {(3, 7): -.14, (4, 8): -.14, (4, 5): .1}.get((x, y), 0)
            return RIB(v + .04)
        if side == 'back':
            v += {(3, 3): .3, (2, 3): .16, (2, 6): -.2, (5, 6): -.2, (1, 7): .22, (6, 8): .22, (4, 7): -.16}.get((x, y), 0)
            if y == 2:
                v -= .16
        elif side != 'front':
            v += {(1, 5): -.2, (2, 6): .24, (1, 7): -.16}.get((x, y), 0)
        return LEATHER(v)

    torso(s, 0, 0, 9, body)
    torso(s, 0, 10, 10, lambda side, x, y, v: RIB(v + (.12 if x % 2 else 0)))       # her top, below the jacket's hem
    torso(s, 0, 11, 11, lambda side, x, y, v: SILVER(.7) if side == 'front' and x == 3 else WASHED(v + .1 - (.2 if x % 3 == 0 else 0)))
    ends(s, 0, lambda x, y: LEATHER(.7), lambda x, y: WASHED(.15))
    # The jacket's fronts: a stand collar, the zip's teeth down each edge, a pocket, light caught along the folds, a ribbed hem.
    for y in range(10):
        for x in (0, 1, 6, 7):
            v = cloth('front', x, y, 8, 12)
            c = LEATHER(v + .06)
            if x in (1, 6):
                c = SILVER(.4 if y % 2 else .2)
            if (x, y) in ((0, 3), (7, 5), (7, 2)):
                c = LEATHER(1)
            if y == 6 and x in (0, 7):
                c = LEATHER(.02)
            if y == 9:
                c = LEATHER(.2 if x % 2 else .5)
            s.put(BODY, 1, 'front', x, y, c)
    torso(s, 1, 9, 9, lambda side, x, y, v: LEATHER(v + (.18 if x % 2 else -.16)), ('back', 'left', 'right'))
    claire_waves(s, ['##....##', '##....##', '##....##', '#......#', '#......#'],
                 ['########', '########', '########', '########', '########', '########', '.######.'], 8)

    SHINE = {('outer', 1, 2): .34, ('outer', 2, 3): .22, ('front', 1, 3): .26, ('outer', 1, 7): .3, ('front', 0, 7): .22, ('back', 1, 6): .26}

    def sleeve(w, side, i, y, v, n):
        return LEATHER(v + folds(ELBOW, w, side, i, y) * 1.2 + SHINE.get((side, i, y - w), 0))

    cover(s, 'arm', 0, 0, 9, sleeve)
    caps(s, 'arm', 0, lambda i, y: LEATHER(.8 if i == 1 else .62), None)
    claire_hands(s, 10)
    cover(s, 'arm', 1, 8, 9, lambda w, side, i, y, v, n: LEATHER(v + (.2 if i % 2 else -.14)))      # ribbed cuffs

    def jeans(w, side, i, y, v, n):
        v += folds(KNEE, w, side, i, y)
        if side == 'front' and i in (1, 2) and 1 <= y <= 5:
            v += .16                                     # washed pale down the thigh
        if side == 'outer' and i == 2:
            v -= .14
        if side == 'back' and y == 1 and i in (1, 2):
            v -= .24                                     # a pocket
        return WASHED(v)

    cover(s, 'leg', 0, 0, 9, jeans)
    caps(s, 'leg', 0, lambda i, y: WASHED(.4), None)
    cover(s, 'leg', 1, 8, 8, lambda w, side, i, y, v, n: WASHED(v + (.12 if i % 2 else -.06)))

    def shoe(w, side, i, y, v, n):
        if y == 11:
            return WHITE(v + .3)                         # the rubber sole, and the toe
        return WHITE(.6 if y == 10 else .8) if side == 'front' and i == 1 + (y + w) % 2 else CANVAS(v + .1)

    cover(s, 'leg', 0, 9, 11, shoe)
    caps(s, 'leg', 0, None, lambda i, y: WHITE(.35 if (i + y) % 2 else .15))
    return s


# ------------------------------------------------------------------ Peter

def peter_face(s, swept):
    side = ['########', '########', '########', '########', '.#######', '...#####', '....####', '......##']
    skull(s, P_SKIN, JET, side, ['########'] * 7 + ['.######.'], 7)
    stub = mix(P_SKIN(.6), JET(.6), .1)
    k = {'w': rgb('f3efe8'), 'i': rgb('4a3520'), 'b': JET(.3), 's': P_SKIN(.7), 'S': P_SKIN(.88), 'k': P_SKIN(.46), 'n': P_SKIN(.5),
         'N': P_SKIN(.95), 't': stub, 'm': rgb('a9614f'), 'M': rgb('b87361')}
    grid(s, 0, 'front', [
        's s s s s s s s',
        's s S S S S s s',
        's s S S S S s s',
        's b b s s b b s',
        'k w i s s i w k',
        's s s N n s s s',
        's s s n n s s s',
        't t s m M s t t'], k)
    # Hair on the brow: parted just off the middle and falling to either side, or swept across.
    fringe = ['########', '###--###', '#-....-#', '#......#'] if not swept else ['########', '#####--#', '#--....#', '#......#']
    for y, row in enumerate(fringe):
        for x, letter in enumerate(row):
            if letter == '#':
                s.put(HEAD, 0, 'front', x, y, JET(strand(x, y, 4, 1)))
            elif letter == '-':
                s.put(HEAD, 0, 'front', x, y, P_SKIN(.48))
    hair_over(s, 'top', ['########'] * 8, JET, 7, None)
    for y in range(1, 8):                                # the parting, light on the locks either side
        part = 4 if not swept else 5
        s.put(HEAD, 1, 'top', part, y, JET(0))
        s.put(HEAD, 1, 'top', part - 1, y, JET(.85 if y % 3 else .6))
        s.put(HEAD, 1, 'top', part - 3, y, JET(.75 if y % 2 else .5))
    front = ['########', '###..###', '##....##', '#......#', '#......#', '#.......'] if not swept else ['########', '######.#', '###....#', '#......#', '#......#']
    hair_over(s, 'front', front, JET, 4, 1, .1)
    lock = ['########', '########', '########', '########', '########', '##.#####', '....####', '.....###']
    hair_over(s, 'left', lock, JET, 6, 2)
    hair_over(s, 'right', mirrored(lock), JET, 8, 2)
    hair_over(s, 'back', ['########'] * 7 + ['.##.###.'], JET, 2, 2)


def peter_shoes(s, ramp, sole, lace):
    def shoe(w, side, i, y, v, n):
        if y == 11:
            return sole(v - .1)
        return lace if side == 'front' and i in (1, 2) else ramp(v + .1)
    cover(s, 'leg', 0, 10, 11, shoe)
    caps(s, 'leg', 0, None, lambda i, y: sole(.3 if (i + y) % 2 else .1))


def peter_shirt():
    s = Skin(False)
    peter_face(s, False)

    def body(side, x, y, v):
        if side == 'front':
            v += {(1, 4): .2, (2, 5): -.2, (6, 6): -.2, (5, 7): .18, (1, 8): -.2, (2, 9): .18, (6, 9): -.16, (5, 3): .14, (6, 3): -.24, (7, 3): -.2}.get((x, y), 0)
        elif side == 'back':
            v += {(2, 4): -.18, (5, 4): -.18, (3, 7): -.2, (4, 8): -.2, (5, 7): .18, (2, 8): .18, (3, 5): .12}.get((x, y), 0)
            if y == 2:
                v -= .16                                 # the yoke
        else:
            v += {(1, 6): -.18, (2, 7): .16, (1, 9): -.16}.get((x, y), 0)
        return ESPRESSO(v + .04)

    torso(s, 0, 0, 10, body)
    # The placket: a pressed edge and small pale buttons; open at the throat.
    for y in range(2, 11):
        s.put(BODY, 0, 'front', 4, y, ESPRESSO(.86 - y * .03))
        s.put(BODY, 0, 'front', 3, y, ESPRESSO(.12))
    for y in (3, 5, 7, 9):
        s.put(BODY, 0, 'front', 4, y, SILVER(.28))
    for x, y, v in ((3, 0, .6), (4, 0, .55), (2, 0, .42), (5, 0, .42), (3, 1, .5), (4, 1, .56)):
        s.put(BODY, 0, 'front', x, y, P_SKIN(v))
    torso(s, 0, 11, 11, lambda side, x, y, v: SILVER(.8) if side == 'front' and x in (3, 4) else CANVAS(v))
    ends(s, 0, lambda x, y: ESPRESSO(.7), lambda x, y: DENIM(.15))
    # The collar stands off his neck.
    for x, y, v in ((1, 0, .95), (2, 0, .8), (5, 0, .8), (6, 0, .95), (2, 1, .95), (5, 1, .95), (0, 0, .7), (7, 0, .7)):
        s.put(BODY, 1, 'front', x, y, ESPRESSO(v))
    torso(s, 1, 0, 0, lambda side, x, y, v: ESPRESSO(v + .22), ('back', 'left', 'right'))

    cover(s, 'arm', 0, 0, 5, lambda w, side, i, y, v, n: ESPRESSO(v + .04 + folds(ELBOW, w, side, i, y)))
    caps(s, 'arm', 0, lambda i, y: ESPRESSO(.76), None)
    peter_hands(s, 6)
    # Sleeves rolled to the elbow, one turn over the other.
    cover(s, 'arm', 1, 4, 6, lambda w, side, i, y, v, n: ESPRESSO(v + (.3 if y == 4 else .02 if y == 5 else .24)))
    # The watch on his left wrist.
    cover(s, 'arm', 0, 9, 9, lambda w, side, i, y, v, n: (rgb('23303f') if side == 'outer' and i in (1, 2) else SILVER(.8 if i % 2 else .55)) if w == 1 else None)
    cover(s, 'arm', 1, 9, 9, lambda w, side, i, y, v, n: (rgb('2c3c50') if i in (1, 2) else SILVER(.95)) if w == 1 and side == 'outer' else None)

    peter_jeans(s, DENIM)
    peter_shoes(s, BOOT, UMBER, BOOT(.95))
    return s


def peter_jeans(s, ramp):
    def jeans(w, side, i, y, v, n):
        v += folds(KNEE, w, side, i, y)
        if side == 'front' and i in (1, 2) and 1 <= y <= 5:
            v += .14
        if side == 'outer' and i == 1:
            v -= .12
        if side == 'back' and y == 1 and i in (1, 2):
            v -= .22
        return ramp(v)
    cover(s, 'leg', 0, 0, 9, jeans)
    caps(s, 'leg', 0, lambda i, y: ramp(.4), None)
    cover(s, 'leg', 1, 9, 9, lambda w, side, i, y, v, n: ramp(v + (.14 if i % 2 else -.04)))


def peter_scrubs():
    s = Skin(False)
    peter_face(s, True)

    def body(side, x, y, v):
        if side == 'front':
            dip = min(x, 7 - x)
            if dip >= 2 and y < dip:
                if y == 0 and dip == 3:
                    return P_SKIN(v)
                return WHITE(v + .28 - (.2 if dip == 2 else 0))            # the shirt in the V
            if (x, y) in ((2, 2), (5, 2), (3, 3), (4, 3)):
                return SCRUB(v + .34)                                      # the V's stitched edge
            v += {(1, 5): -.18, (2, 6): .16, (3, 7): -.18, (4, 8): .16, (1, 9): -.16, (3, 9): -.18}.get((x, y), 0)
            if x in (5, 6) and y in (5, 6, 7):                             # a chest pocket, a pen in it
                v += .26 if y == 5 else .04
            if (x, y) in ((5, 8), (6, 8)):
                v -= .24
        elif side == 'back':
            v += {(3, 3): -.14, (4, 3): -.14, (2, 6): -.18, (5, 7): -.18, (3, 8): .16, (1, 7): .16}.get((x, y), 0)
        else:
            v += {(1, 6): -.18, (2, 7): .14}.get((x, y), 0)
            if y == 11 and x in (1, 2):
                v -= .3                                                    # the side vent
        return SCRUB(v + .04)

    torso(s, 0, 0, 11, body)
    s.put(BODY, 0, 'front', 6, 4, SILVER(.9))
    ends(s, 0, lambda x, y: SCRUB(.7), lambda x, y: SCRUB(.1))
    torso(s, 1, 10, 11, lambda side, x, y, v: SCRUB(v + (.06 if y == 10 else -.2)))    # worn loose, over the trousers
    torso(s, 1, 0, 0, lambda side, x, y, v: SCRUB(v + .24), ('back', 'left', 'right'))

    cover(s, 'arm', 0, 0, 3, lambda w, side, i, y, v, n: SCRUB(v + .04 + folds(ELBOW, w, side, i, y)))
    caps(s, 'arm', 0, lambda i, y: SCRUB(.76), None)
    # The white sleeves come out from under the short blue ones, bunched along the forearm.
    BUNCH = {('front', 1, 6): -.24, ('front', 2, 7): -.2, ('front', 0, 8): -.2, ('outer', 1, 6): -.24, ('outer', 2, 7): -.24, ('outer', 0, 8): -.2, ('outer', 3, 5): -.16, ('back', 1, 7): -.22, ('back', 2, 5): -.2, ('inner', 1, 6): -.14, ('front', 3, 5): -.16}
    cover(s, 'arm', 0, 4, 9, lambda w, side, i, y, v, n: WHITE(v + .28 + BUNCH.get((side, i, y - w), 0)))
    peter_hands(s, 10)
    cover(s, 'arm', 1, 0, 4, lambda w, side, i, y, v, n: SCRUB(v + .06 + folds(ELBOW, w, side, i, y) + (.24 if y == 4 else 0)) if y >= 3 else None)
    cover(s, 'arm', 1, 8, 8, lambda w, side, i, y, v, n: WHITE(v + (.36 if i % 2 else .16)))
    # A black watch, over the cuff.
    cover(s, 'arm', 1, 9, 9, lambda w, side, i, y, v, n: (SILVER(.7) if side == 'outer' and i in (1, 2) else CANVAS(.3 if i % 2 else .1)) if w == 1 else None)

    cover(s, 'leg', 0, 0, 9, lambda w, side, i, y, v, n: SCRUB(v - .04 + folds(KNEE, w, side, i, y)))
    caps(s, 'leg', 0, lambda i, y: SCRUB(.4), None)
    cover(s, 'leg', 1, 9, 9, lambda w, side, i, y, v, n: SCRUB(v + (.1 if i % 2 else -.08)))
    peter_shoes(s, WHITE, SILVER, SILVER(.5))
    return s


def peter_after():
    s = worn(peter_shirt())
    dark, wet = rgb('6e1512'), rgb('9c2a20')
    # The base's torn sleeve and knee were drawn for a jacket and dark trousers.
    for side, i, y, c in (('front', 1, 3, P_SKIN(.45)), ('front', 2, 3, wet), ('outer', 0, 3, ESPRESSO(.1)), ('front', 1, 4, dark)):
        limb(s, 'arm', 1, 0, side, i, y, c)
    for i, y, c in ((1, 4, DENIM(.9)), (2, 6, DENIM(.95))):
        limb(s, 'leg', 0, 0, 'front', i, y, c)
    for y in (1, 2, 3, 4):                                # the thread of blood stays off his eye
        s.put(HEAD, 1, 'front', 7, y, s.get(HEAD, 1, 'front', 7, y)[:3]) if s.get(HEAD, 1, 'front', 7, y)[3] else None
    return s


def claire_fallen():
    """Her own clothes, a second after the hole let go of her: soot, two tears, a cut that would have been gone by now."""
    s = claire_jacket()
    soot, dark, wet, dried = rgb('2a2422'), rgb('6e1512'), rgb('a02c22'), rgb('54140f')

    def smudge(part, layer, side, x, y, k):
        c = s.get(part, layer, side, x, y)
        if c[3]:
            s.put(part, layer, side, x, y, mix(c[:3], soot, k))

    # Her face: soot over one cheek and the bridge of the nose, a graze at the hairline and a thread of blood from it.
    for x, y, k in ((1, 5, .34), (2, 6, .42), (1, 6, .5), (3, 5, .2), (6, 6, .26), (5, 7, .3), (0, 7, .4), (2, 3, .16)):
        smudge(HEAD, 0, 'front', x, y, k)
    for x, y, c in ((6, 1, dark), (7, 2, wet), (6, 2, C_SKIN(.2)), (7, 3, dark), (7, 5, wet), (7, 6, dried)):
        s.put(HEAD, 0, 'front', x, y, c)
        if s.get(HEAD, 1, 'front', x, y)[3]:
            s.put(HEAD, 1, 'front', x, y, None)
    # Ash all through the ends of her hair.
    for side, w in (('front', 8), ('back', 8), ('left', 8), ('right', 8)):
        for x in range(w):
            for y in (5, 6, 7):
                if (x * 7 + y * 5 + len(side)) % 4 == 0:
                    smudge(HEAD, 1, side, x, y, .3)
    for side in ('front', 'back', 'left', 'right'):
        for x in range(8 if side in ('front', 'back') else 4):
            for y in range(12):
                k = ((x * 13 + y * 7 + len(side) * 5) % 11) / 11
                if k > .66:
                    for layer in (0, 1):
                        smudge(BODY, layer, side, x, y, .28 + .3 * k)
    # The right sleeve is torn open at the forearm and dark with it down to the cuff; it runs out over the back of her hand
    # and between the fingers.
    for side, i, y, c in (('front', 1, 5, C_SKIN(.6)), ('front', 1, 6, wet), ('front', 0, 6, C_SKIN(.5)), ('front', 0, 7, dark), ('front', 1, 7, dark), ('front', 2, 5, LEATHER(0)),
                          ('front', 2, 7, dried), ('outer', 0, 6, C_SKIN(.45)), ('outer', 0, 7, dark), ('outer', 1, 7, dried), ('outer', 1, 6, LEATHER(0)), ('inner', 0, 7, dried)):
        limb(s, 'arm', 0, 0, side, i, y, c)
    for side, i, y in (('front', 0, 8), ('front', 1, 8), ('front', 1, 9), ('front', 2, 9), ('outer', 0, 8), ('outer', 0, 9), ('outer', 2, 9), ('inner', 0, 9)):
        limb(s, 'arm', 0, 1, side, i, y, dried if (i + y) % 2 else mix(dried, soot, .35))
    for side, i, y, c in (('front', 0, 10, wet), ('front', 1, 10, dark), ('front', 1, 11, wet), ('outer', 0, 10, dark), ('outer', 0, 11, wet), ('outer', 2, 10, wet), ('back', 1, 10, dark),
                          ('inner', 0, 10, wet), ('inner', 1, 11, dark)):
        limb(s, 'arm', 0, 0, side, i, y, c)
    for y, k in ((3, .5), (4, .35), (8, .4)):
        for i in range(3):
            limb_at = (i * 3 + y) % 2
            if limb_at:
                limb(s, 'arm', 1, 0, 'front', i, y, mix(LEATHER(.4), soot, k))
    # One knee through the jeans, grazed; both legs burnt black at the hem.
    for i, y, c in ((1, 5, C_SKIN(.5)), (2, 5, wet), (1, 6, dark), (2, 6, C_SKIN(.42)), (0, 5, WASHED(.95)), (3, 6, WASHED(.9))):
        limb(s, 'leg', 1, 0, 'front', i, y, c)
    for which in (0, 1):
        for side in ('front', 'outer', 'back', 'inner'):
            for i in range(4):
                for y in (7, 8, 9):
                    if (i * 3 + y * 5 + which) % 3 < y - 6:
                        limb(s, 'leg', which, 0, side, i, y, mix(WASHED(.3), soot, .55 + .1 * (y - 7)))
    return s


def claire_mended(asleep=False):
    """The night Peter took the bandage off: her face clean, the torn sleeve pushed up over the elbow, and under it the first scar she has had."""
    s = claire_jacket()
    cover(s, 'arm', 0, 5, 11, lambda w, side, i, y, v, n: C_SKIN(v + .1) if w == 0 else None)
    cover(s, 'arm', 1, 4, 5, lambda w, side, i, y, v, n: LEATHER(v + (.3 if y == 4 else .02)) if w == 0 else None)
    for side, wide in (('front', 3), ('back', 3), ('outer', 4), ('inner', 4)):
        for i in range(wide):
            for y in range(6, 12):
                limb(s, 'arm', 0, 1, side, i, y, None)
    scar, pale = rgb('c46f66'), rgb('d99a88')
    for side, i, y, c in (('front', 0, 6, scar), ('front', 0, 7, scar), ('front', 1, 8, scar), ('front', 1, 9, pale), ('outer', 0, 6, pale)):
        limb(s, 'arm', 0, 0, side, i, y, c)
    if asleep:
        lid, lash = C_SKIN(.56), rgb('7d5a3a')
        for x in (1, 2, 5, 6):
            s.put(HEAD, 0, 'front', x, 4, lid)
            s.put(HEAD, 0, 'front', x, 5, lash)
    return s


def peter_patched():
    s = peter_shirt()
    pale(s)
    hole = {(2, 6), (3, 5), (4, 5), (5, 6), (2, 7), (3, 6), (4, 6), (5, 7), (3, 7), (4, 7), (2, 8), (3, 8), (4, 8), (5, 8), (3, 9), (4, 9)}
    wrap(s, 0, 5, 9, lambda side, x, y: (x, y) in hole if side == 'front' else side == 'back' and x in (3, 4) and y in (6, 7, 8))
    for x, y in ((2, 5), (5, 5), (2, 9), (5, 9)):
        s.put(BODY, 0, 'front', x, y, ESPRESSO(0))
    for x, y in ((3, 5), (4, 9), (2, 7), (5, 7)):
        s.put(BODY, 0, 'back', x, y, ESPRESSO(0))
    s.put(BODY, 0, 'front', 4, 7, rgb('a8574b')); s.put(BODY, 0, 'front', 3, 7, rgb('c99a8a')); s.put(BODY, 0, 'back', 4, 7, rgb('b0675a'))
    return s


def peter_old():
    """The approved Peter himself, painted in older colours and then aged on top: whatever his skin is, this one matches it."""
    was = {name: globals()[name] for name in OLDER}
    globals().update(OLDER)
    try:
        s = peter_shirt()
    finally:
        globals().update(was)
    skin, grey = OLDER['P_SKIN'], OLDER['JET']

    # His face: the brows still dark, a line across the forehead, tired eyes, folds beside the nose, two days' stubble.
    stub, soft = mix(skin(.6), grey(.6), .45), mix(skin(.6), grey(.6), .22)
    k = {'b': BROW(.2), 'B': BROW(.55), 'l': skin(.55), 'p': skin(.46), 'f': skin(.44), 't': stub, 'T': soft, 'm': rgb('a0675a')}
    grid(s, 0, 'front', [
        '. . . . . . . .',
        '. . . . . . . .',
        '. . l l l l . .',
        '. b b . . b B .',
        '. . . . . . . .',
        '. p p . . p p .',
        'T T f . . f T T',
        't t T m m T t t'], k)
    for side in ('left', 'right'):
        for x in range(3):
            s.put(HEAD, 0, side, x if side == 'left' else 7 - x, 7, mix(stub, skin(.6), x * .25))
    # White coming in along the parting and at the temples.
    for y in range(1, 8):
        s.put(HEAD, 1, 'top', 4, y, grey(.2))
        s.put(HEAD, 1, 'top', 3, y, grey(.8 if y % 3 else .6))
        s.put(HEAD, 1, 'top', 1, y, grey(.6 if y % 2 else .4))
    for x, y in ((3, 7), (2, 6), (5, 6)):
        s.put(HEAD, 1, 'top', x, y, grey(1))
    for x, y in ((0, 2), (7, 2)):
        s.put(HEAD, 1, 'front', x, y, grey(.75))

    # The shop apron stands off him: a bib on two straps, tied behind, a pocket with a pencil in it.
    crease = {(2, 5): -.16, (5, 6): -.16, (3, 9): .14, (6, 8): -.14, (1, 9): -.14}

    def bib(side, x, y, v):
        if side == 'front':
            if y < 3:
                return APRON(v + .1) if x in (1, 6) else None
            if y < 6 and x in (0, 7):
                return None
            edge = y == 3 or x in (0, 7) or y < 6 and x in (1, 6)
            return APRON(v + crease.get((x, y), 0) + (.18 if edge else 0))
        if side == 'back':
            strap = y < 7 and x in (1 + y // 2 if y < 6 else 4, 6 - y // 2)
            return APRON(v + .06) if y == 7 or strap else APRON(.2) if x in (3, 4) and y in (8, 9) else None
        return APRON(v) if y == 7 or y > 7 and x == (3 if side == 'right' else 0) else None

    torso(s, 1, 1, 11, bib)
    for x in (2, 3, 4, 5):
        s.put(BODY, 1, 'front', x, 8, APRON(.95))
        s.put(BODY, 1, 'front', x, 10, APRON(.12))
    s.put(BODY, 1, 'front', 5, 7, rgb('e0b23c'))
    s.put(BODY, 1, 'front', 5, 6, rgb('d98c7a'))

    def skirt(w, side, i, y, v, n):                      # down over the thighs
        if side == 'front':
            return APRON(v - (.16 if y == 5 else 0) + (.14 if i == 0 else 0) + (-.14 if (i, y) in ((2, 2), (1, 4)) else 0))
        return APRON(v) if side == 'outer' and i == 0 else None

    cover(s, 'leg', 1, 0, 5, skirt)
    return s


def peter_home():
    s = peter_scrubs()
    pale(s, .06)
    return s


# ------------------------------------------------------------------ Lily

def lily(scarf=True):
    """About nineteen: known anywhere by a long yellow scarf, and a bag on her shoulder with her notebook in it."""
    s = Skin(True)
    side = ['########', '########', '########', '########', '#.######', '..######', '..######', '...#####']
    skull(s, L_SKIN, CHESTNUT, side, ['########'] * 8, 6)
    k = {'w': rgb('fbf6f0'), 'u': rgb('e6d8d0'), 'i': rgb('3a6b34'), 'I': rgb('6ea04f'), 'b': CHESTNUT(.3), 's': L_SKIN(.72), 'S': L_SKIN(.92),
         'k': L_SKIN(.5), 'n': L_SKIN(.54), 'c': rgb('e79c80'), 'f': rgb('c98a68'), 'm': rgb('b85c52'), 'M': rgb('cf776a')}
    grid(s, 0, 'front', [
        's s S S S S s s',
        's S S S S S S s',
        's s S S S S s s',
        'k b b s s b b k',
        'k w i s s i w k',
        'k u I S S I u k',
        's c f n n f c s',
        'k s s m M s s k'], k)
    # A fringe swept across from the parting on her right.
    for y, row in enumerate(['########', '#######.', '##--..-#', '#......#']):
        for x, letter in enumerate(row):
            if letter == '#':
                s.put(HEAD, 0, 'front', x, y, CHESTNUT(strand(x, y, 2, 1)))
            elif letter == '-':
                s.put(HEAD, 0, 'front', x, y, L_SKIN(.46))
    hair_over(s, 'top', ['########'] * 8, CHESTNUT, 6, None)
    for y in range(3, 8):
        s.put(HEAD, 1, 'top', 2, y, CHESTNUT(.08))
        s.put(HEAD, 1, 'top', 3, y, CHESTNUT(.8))
    hair_over(s, 'front', ['########', '#####.##', '##.....#', '#......#', '#.......', '........', '........', '........'], CHESTNUT, 2, 1)
    loose = ['########', '########', '########', '########', '########', '.#######', '.#######', '..######']
    hair_over(s, 'left', loose, CHESTNUT, 5)
    hair_over(s, 'right', mirrored(loose), CHESTNUT, 7)
    hair_over(s, 'back', ['########'] * 8, CHESTNUT, 4)
    # A pencil behind her left ear.
    for x, c in ((1, rgb('3a3230')), (2, rgb('e0a63c')), (3, rgb('e8b64c')), (4, rgb('e0a63c')), (5, rgb('d98c7a'))):
        s.put(HEAD, 1, 'left', x, 3, c)

    # A duffel coat, its wooden toggles on loops of cord.
    def coat(side, x, y, v):
        if side == 'front':
            v += {(1, 5): -.18, (6, 6): -.18, (2, 8): .14, (5, 9): -.14, (1, 9): .12}.get((x, y), 0)
            if x == 4:
                v -= .26                                     # where it laps over
        elif side == 'back':
            v += {(2, 6): -.16, (5, 7): -.16, (3, 9): .14, (4, 4): .1}.get((x, y), 0)
        return DUFFEL(v + .06)

    torso(s, 0, 0, 11, coat)
    ends(s, 0, lambda x, y: DUFFEL(.7), lambda x, y: DUFFEL(.1))
    for y in (4, 7, 10):
        s.put(BODY, 0, 'front', 3, y, rgb('cdb78f'))
        s.put(BODY, 0, 'front', 4, y, rgb('8a5a34'))
        s.put(BODY, 0, 'front', 5, y, rgb('cdb78f'))
    # The strap, from her right shoulder to the bag on her left hip, front and back.
    for x, y in ((1, 2), (2, 3), (3, 4), (4, 5), (5, 6), (6, 7)):
        s.put(BODY, 1, 'front', x, y, BAG(.66 - .04 * x))
        s.put(BODY, 1, 'back', 7 - x, y, BAG(.5 - .04 * x))
    # The bag stands off her hip, its flap lighter, and the top of her notebook out of it.
    def bag(side, x, y, v):
        on = side == 'left' or side == 'front' and x >= 6 or side == 'back' and x <= 1
        if not on or y < 7:
            return None
        if y == 7:
            return rgb('f1e7cf') if side == 'left' and x in (1, 2) else rgb('d8c9a6') if side == 'left' and x == 3 else None
        flap = y in (8, 9)
        if side == 'left' and x in (1, 2) and y == 10:
            return GOLD(.6)
        return BAG(v + (.26 if flap else .02) - (.14 if y == 9 else 0))

    torso(s, 1, 7, 11, bag)

    cover(s, 'arm', 0, 0, 9, lambda w, side, i, y, v, n: DUFFEL(v + .08 + folds(ELBOW, w, side, i, y)))
    caps(s, 'arm', 0, lambda i, y: DUFFEL(.8), None)
    cover(s, 'arm', 0, 10, 11, lambda w, side, i, y, v, n: L_SKIN(v + .14 - (.16 if y == 11 and i % 2 else 0)))
    caps(s, 'arm', 0, None, lambda i, y: L_SKIN(.4))
    cover(s, 'arm', 1, 8, 9, lambda w, side, i, y, v, n: DUFFEL(v + (.26 if y == 8 else -.02)))        # the cuffs turned back

    # The coat's skirts over corduroys tucked into boots.
    cover(s, 'leg', 0, 0, 7, lambda w, side, i, y, v, n: CORD(v + (.1 if i % 2 else -.08) + folds(KNEE, w, side, i, y)))
    caps(s, 'leg', 0, lambda i, y: CORD(.4), None)
    cover(s, 'leg', 1, 0, 2, lambda w, side, i, y, v, n: None if side == 'inner' else DUFFEL(v + .04 - (.18 if y == 2 else 0)))

    def boot(w, side, i, y, v, n):
        if y == 11:
            return UMBER(.1)
        return rgb('d8c9a6') if side == 'front' and i in (1, 2) and (i + y) % 2 else BOOT(v + (.3 if y == 8 else .1))
    cover(s, 'leg', 0, 8, 11, boot)
    caps(s, 'leg', 0, None, lambda i, y: UMBER(.3 if (i + y) % 2 else .1))
    cover(s, 'leg', 1, 8, 8, lambda w, side, i, y, v, n: SCARF(v + (.1 if i % 2 else -.16)))            # thick socks over the tops

    if not scarf:
        # Her collar, stood up a little, and her neck in it.
        def collar(side, x, y, v):
            if y > 1 or side == 'front' and 2 <= x <= 5:
                return None
            return DUFFEL(v + (.3 if y == 0 else .08))
        torso(s, 1, 0, 1, collar)
        for x, y in ((3, 0), (4, 0)):
            s.put(BODY, 0, 'front', x, y, L_SKIN(.5 - .1 * (x == 4)))
        return s
    # The scarf goes on last, over everything: twice round, one long end down her front, a shorter one behind.
    def wound(side, x, y, v):
        dip = side == 'front' and 2 <= x <= 5
        if y == 2 and not dip:
            return None
        lean = (x + y * 2) % 4
        return SCARF(v + .16 + (.12 if lean == 0 else -.2 if lean == 2 else 0) - (.16 if y == 2 or y == 1 and not dip else 0))
    torso(s, 1, 0, 2, wound)
    def end(side, x0, y0, y1):
        for y in range(y0, y1 + 1):
            for x in (x0, x0 + 1):
                knot = (y + x) % 3
                s.put(BODY, 1, side, x, y, SCARF(.68 - .02 * y + (.1 if x == x0 else -.12) + (.08 if knot == 0 else 0)))
    end('front', 1, 3, 11)
    end('back', 5, 3, 7)
    for x in (5, 6):
        s.put(BODY, 1, 'back', x, 8, SCARF(.15 if x == 5 else .3))
    for i, side_y in ((2, range(0, 4)), (1, range(0, 4))):                                               # on down her right thigh
        for y in side_y:
            limb(s, 'leg', 0, 1, 'front', i, y, SCARF(.1 if y == 3 and i == 1 else .28 if y == 3 else .52 - .03 * y + (.1 if i == 1 else -.08)))
    return s


# ------------------------------------------------------------------ Sylar

CURLS = ['aabbcabb', 'bccdabbc', 'cddbbccd', 'bbaabcdb', 'abbcdbaa', 'bccdbabb', 'cdbbabcc', 'dbabbcdd']


def curl(x, y, seed):
    """The value of a head of curls: each a light turn over a darker one, three pixels or so, and no two in a line."""
    v = {'a': .78, 'b': .58, 'c': .4, 'd': .2}[CURLS[(y + seed * 3) % 8][(x + seed * 5) % 8]]
    return v + .06 * math.sin(x * .8 + seed) - .02 * y


def curls_over(s, side, rows, seed, grey=()):
    """Curls standing off the head: # hair, a dot nothing. {@code grey}: the pixels of it that have gone."""
    rows = [r.replace(' ', '') for r in rows]
    for y, row in enumerate(rows):
        for x, letter in enumerate(row):
            if letter == '#':
                under = y + 1 >= len(rows) or rows[y + 1][x] == '.'
                s.put(HEAD, 1, side, x, y, mix(SABLE(.7), SILVERED(.3 + curl(x, y, seed) * .7), .62) if (x, y) in grey else SABLE(curl(x, y, seed) - (.14 if under and side != 'top' else 0)))


def theresa():
    """Lily's mother: her daughter's skin and the darker hair that Lily's came of, all curls, going grey at one temple; a mustard cardigan she knitted."""
    s = Skin(True)
    side = ['########', '########', '########', '########', '########', '.#######', '.#######', '.#######']
    skull(s, T_SKIN, SABLE, side, ['########'] * 8, 2)
    k = {'w': rgb('f7f0e8'), 'u': rgb('dccfc4'), 'i': rgb('3b2416'), 'I': rgb('7a4d2c'), 'b': mix(SABLE(.35), T_SKIN(.4), .3), 's': T_SKIN(.7), 'S': T_SKIN(.9),
         'k': T_SKIN(.48), 'n': T_SKIN(.52), 'l': T_SKIN(.58), 'c': rgb('d38a6c'), 'm': rgb('9f4a44'), 'M': rgb('b85f55')}
    grid(s, 0, 'front', [
        's s S S S S s s',
        's S S S S S S s',
        's s S S S S s s',
        'k b b s s b b k',
        'k w i s s i w k',
        'l u I S S I u l',
        's c l n n l c s',
        'k s s m M s s k'], k)
    for y, row in enumerate(['########', '##-##-##', '#-....-#', '#......#']):
        for x, letter in enumerate(row):
            if letter == '#':
                s.put(HEAD, 0, 'front', x, y, SABLE(curl(x, y, 1) - .08))
            elif letter == '-':
                s.put(HEAD, 0, 'front', x, y, T_SKIN(.44))
    curls_over(s, 'top', ['########'] * 8, 1, {(1, 7), (2, 6)})
    curls_over(s, 'front', ['########', '####.###', '##....##', '#......#', '#......#', '#......#', '#......#', '.......#'], 1, {(1, 0), (0, 1)})
    falls = ['########', '########', '########', '########', '########', '########', '########', '#######.']
    curls_over(s, 'left', falls, 0)
    curls_over(s, 'right', mirrored(falls), 2, {(7, 2), (6, 3), (5, 3), (4, 4)})
    curls_over(s, 'back', ['########'] * 8, 2)

    # A cream top with a round neck, a little gold on a chain; and the cardigan over it, open.
    def blouse(side, x, y, v):
        return CREAM(v + .22 + ({(3, 5): -.14, (4, 8): -.14, (3, 9): .1, (2, 7): -.12, (5, 6): -.12}.get((x, y), 0) if side == 'front' else 0))
    torso(s, 0, 0, 11, blouse)
    ends(s, 0, lambda x, y: MUSTARD(.72), lambda x, y: DENIM(.2))
    for x, y, v in ((2, 0, .62), (3, 0, .7), (4, 0, .72), (5, 0, .6), (3, 1, .74), (4, 1, .7)):
        s.put(BODY, 0, 'front', x, y, T_SKIN(v))
    s.put(BODY, 0, 'front', 2, 0, GOLD(.5))
    s.put(BODY, 0, 'front', 5, 0, GOLD(.4))
    s.put(BODY, 0, 'front', 3, 2, GOLD(.85))

    def knit(side, x, y, v):
        # Cables down it, and a rib at the hem.
        if y >= 10:
            return v + (.14 if x % 2 else -.12)
        cable = {'front': (1, 6), 'back': (2, 5)}.get(side, (1,))
        if x in cable:
            return v + (.18 if y % 3 else -.16)
        if x - 1 in cable or x + 1 in cable:
            return v - .06
        return v + (.05 if (x + y) % 2 else 0)

    def open_(side, x, y, v):
        if side == 'front':
            gap = (2, 5) if y < 3 else (3, 4)
            if gap[0] <= x <= gap[1]:
                return None
            if x in (gap[0] - 1, gap[1] + 1):
                return MUSTARD(v + (.24 if y % 2 else .1))                       # the band down each edge, its stitches
        return MUSTARD(knit(side, x, y, v))
    torso(s, 1, 0, 11, open_)
    for y in (4, 6, 8):
        s.put(BODY, 1, 'front', 5, y, rgb('6b4226'))                              # wooden buttons
    # Her curls come down on her shoulders, before and behind.
    for x, y, v in ((0, 0, .5), (1, 0, .72), (0, 1, .3), (6, 0, .46), (7, 0, .7), (7, 1, .34)):
        s.put(BODY, 1, 'front', x, y, SABLE(v))
    for x in range(8):
        for y in range(3 if 1 <= x <= 6 else 2):
            s.put(BODY, 1, 'back', x, y, SABLE(curl(x, y, 2) - (.14 if y == 2 else 0)))

    cover(s, 'arm', 0, 0, 9, lambda w, sd, i, y, v, n: MUSTARD(v + folds(ELBOW, w, sd, i, y) * .9 + (.14 if sd == 'outer' and i in (1, 2) and y % 3 else 0)))
    caps(s, 'arm', 0, lambda i, y: MUSTARD(.8), None)
    cover(s, 'arm', 0, 10, 11, lambda w, sd, i, y, v, n: T_SKIN(v + .14 - (.16 if y == 11 and i % 2 else 0)))
    caps(s, 'arm', 0, None, lambda i, y: T_SKIN(.4))
    cover(s, 'arm', 1, 8, 9, lambda w, sd, i, y, v, n: MUSTARD(v + (.22 if i % 2 else -.02) - (.08 if y == 9 else 0)))      # ribbed, and turned back once
    s.put(LARM, 0, 'front', 0, 11, GOLD(.6))                                      # her ring

    def jeans(w, sd, i, y, v, n):
        seam = .16 if sd == 'outer' and i == 2 and y % 2 else 0
        return DENIM(v + .08 + folds(KNEE, w, sd, i, y) + seam + (.14 if sd == 'front' and i in (1, 2) and 3 <= y <= 6 else 0))
    cover(s, 'leg', 0, 0, 9, jeans)
    caps(s, 'leg', 0, lambda i, y: DENIM(.4), None)
    cover(s, 'leg', 1, 9, 9, lambda w, sd, i, y, v, n: DENIM(v + (.36 if i % 2 else .26)))                                     # the hems turned up
    cover(s, 'leg', 0, 10, 10, lambda w, sd, i, y, v, n: T_SKIN(.62 + SIDE[sd]) if sd != 'back' else BOOT(.6))
    cover(s, 'leg', 0, 11, 11, lambda w, sd, i, y, v, n: BOOT(.62 if sd == 'front' and i in (1, 2) else .44))
    caps(s, 'leg', 0, None, lambda i, y: UMBER(.3 if (i + y) % 2 else .1))
    return s


# ------------------------------------------------------------------ Guynorman

def guynorman():
    """
    Lily's father, and the family's neighbourly half: a teal polo with a white-tipped collar, pressed khakis, white sneakers, and a
    smile that has gone into the corners of his eyes. The eyes are the green ones she has, and the hair wants combing.
    """
    s = Skin(False)
    side = ['########', '########', '########', '.#######', '..s#####', '....####', '.....ss#', '........']
    skull(s, G_SKIN, HAZEL, side, ['########'] * 6 + ['s######s', '..ssss..'], 5)
    stub, soft = mix(G_SKIN(.6), HAZEL(.2), .3), mix(G_SKIN(.6), HAZEL(.2), .15)
    k = {'w': rgb('f7f3ec'), 'i': rgb('4f7038'), 'b': HAZEL(.2), 'B': HAZEL(.4), 's': G_SKIN(.7), 'S': G_SKIN(.92), 'k': G_SKIN(.42), 'n': G_SKIN(.45),
         'N': G_SKIN(1), 'c': rgb('e6b198'), 't': stub, 'T': soft, 'm': rgb('a5604f'), 'M': rgb('f1e8dd')}
    grid(s, 0, 'front', [
        's s S S S S s s',
        's s S S S S s s',
        's s S S S S s s',
        's b b s s b b s',
        'k w i s s i w k',
        's c s N n s c s',
        'T s m M M m s T',
        't t T s s T t t'], k)
    for sd in ('left', 'right'):                          # a day's stubble back along the jaw
        for x in range(6):
            s.put(HEAD, 0, sd, x if sd == 'left' else 7 - x, 7, mix(stub, G_SKIN(.5), x * .16))
            if x < 3:
                s.put(HEAD, 0, sd, x if sd == 'left' else 7 - x, 6, mix(soft, G_SKIN(.55), x * .3))
    # Short, and pushed over to his left with a hand: a lick of it has come back down.
    for y, row in enumerate(['########', '###-----', '#-......']):
        for x, letter in enumerate(row):
            if letter == '#':
                s.put(HEAD, 0, 'front', x, y, HAZEL(strand(x, y, 3, 1)))
            elif letter == '-':
                s.put(HEAD, 0, 'front', x, y, G_SKIN(.5))
    hair_over(s, 'top', ['########'] * 8, HAZEL, 5, None, .1)
    for y in range(1, 8):                                 # the parting, on his right
        s.put(HEAD, 1, 'top', 2, y, HAZEL(.06))
        s.put(HEAD, 1, 'top', 3, y, HAZEL(.92 if y % 3 else .7))
        s.put(HEAD, 1, 'top', 5, y, HAZEL(.76 if y % 2 else .5))
    hair_over(s, 'front', ['########', '#.######', '......##'], HAZEL, 3, 0, .1)
    crop = ['########', '########', '.#######', '..######', '....####']
    hair_over(s, 'left', crop, HAZEL, 6, 1)
    hair_over(s, 'right', mirrored(crop), HAZEL, 8, 1)
    hair_over(s, 'back', ['########'] * 5 + ['.######.'], HAZEL, 2, 1)

    def polo(sd, x, y, v):
        if sd == 'front':
            v += {(1, 3): .16, (2, 5): -.18, (6, 4): -.18, (5, 6): .16, (1, 7): -.18, (2, 8): .16, (6, 8): -.18, (5, 9): .14, (3, 9): -.18, (4, 7): -.12}.get((x, y), 0)
        elif sd == 'back':
            v += {(2, 4): -.18, (5, 4): -.18, (3, 7): -.18, (5, 8): .16, (2, 8): .16, (4, 5): .14, (6, 9): -.16}.get((x, y), 0)
            if y == 2:
                v -= .14                                  # the seam across his shoulders
        else:
            v += {(1, 5): -.18, (2, 6): .16, (1, 9): -.16}.get((x, y), 0)
        return POLO(v + .06)

    torso(s, 0, 0, 10, polo)
    # The placket: open at the neck, a pressed edge down one side, and the two buttons he never does up.
    for x, y, v in ((2, 0, .4), (3, 0, .62), (4, 0, .55), (5, 0, .4), (3, 1, .52), (4, 1, .62), (3, 2, .46), (4, 2, .5)):
        s.put(BODY, 0, 'front', x, y, G_SKIN(v))
    for y in (1, 2, 3, 4):
        s.put(BODY, 0, 'front', 5, y, POLO(.95 - .04 * y))
        s.put(BODY, 0, 'front', 2, y, POLO(.2))
    for x in (3, 4):
        s.put(BODY, 0, 'front', x, 3, POLO(.12))
        s.put(BODY, 0, 'front', x, 4, POLO(.3))
    for y in (2, 4):
        s.put(BODY, 0, 'front', 5, y, WHITE(.8))
    # The polo is tucked in, and pulls out over the belt.
    torso(s, 0, 11, 11, lambda sd, x, y, v: GOLD(.8) if sd == 'front' and x == 3 else GOLD(.45) if sd == 'front' and x == 4 else KHAKI(.35) if x in (1, 6) else BAG(v + .02))
    ends(s, 0, lambda x, y: POLO(.76), lambda x, y: KHAKI(.15))
    torso(s, 1, 9, 10, lambda sd, x, y, v: POLO(v + (.18 if y == 9 else -.12)) if (x + y + (sd == 'back')) % 5 or y == 9 else None)
    # The collar lies down on his shoulders, white along its edge.
    for x, y, c in ((0, 0, POLO(.7)), (1, 0, POLO(.95)), (2, 0, POLO(.8)), (5, 0, POLO(.8)), (6, 0, POLO(.95)), (7, 0, POLO(.7)),
                    (1, 1, WHITE(.8)), (2, 1, WHITE(.95)), (5, 1, WHITE(.95)), (6, 1, WHITE(.8))):
        s.put(BODY, 1, 'front', x, y, c)
    torso(s, 1, 0, 1, lambda sd, x, y, v: POLO(v + .22) if y == 0 else WHITE(v + .1), ('back', 'left', 'right'))

    cover(s, 'arm', 0, 0, 4, lambda w, sd, i, y, v, n: POLO(v + .06 + folds(ELBOW, w, sd, i, y + 1)))
    caps(s, 'arm', 0, lambda i, y: POLO(.8), None)
    # His forearms: a line of muscle, a lit elbow, hair on them you'd only see in the sun.
    ARM = {('front', 1, 6): .14, ('outer', 1, 6): .12, ('outer', 2, 7): -.1, ('front', 2, 8): -.12, ('back', 1, 6): -.16, ('back', 2, 5): .12, ('inner', 1, 6): -.14, ('outer', 1, 8): -.1}
    cover(s, 'arm', 0, 5, 11, lambda w, sd, i, y, v, n: G_SKIN(v + .12 + ARM.get((sd, i, y), 0) - (.16 if y == 5 or y == 11 and i % 2 else 0)))
    caps(s, 'arm', 0, None, lambda i, y: G_SKIN(.36))
    # The sleeves are cut wide, and have a band.
    cover(s, 'arm', 1, 2, 4, lambda w, sd, i, y, v, n: POLO(v + (.02 if y == 2 else .14 if y == 3 else -.1) + folds(ELBOW, w, sd, i, y + 1) * .6))
    # The watch on his left wrist: a black strap and a steel face.
    cover(s, 'arm', 0, 9, 9, lambda w, sd, i, y, v, n: CANVAS(.5 if i % 2 else .25) if w == 1 else None)
    cover(s, 'arm', 1, 9, 9, lambda w, sd, i, y, v, n: (SILVER(.95) if i == 1 else SILVER(.6)) if w == 1 and sd == 'outer' and i in (1, 2) else CANVAS(.45) if w == 1 else None)

    def khakis(w, sd, i, y, v, n):
        v += folds(KNEE, w, sd, i, y) * (.55 if y < 8 else .9)
        if sd == 'front' and i == 1:
            v += .16                                      # pressed: a crease down the front of each
        if sd == 'front' and i == 2:
            v -= .06
        if sd == 'outer' and i == 1:
            v -= .16 if y < 3 else .1                     # the pocket, and the seam under it
        if sd == 'back' and y == 1 and i in (1, 2):
            v -= .24
        return KHAKI(v + .06)
    cover(s, 'leg', 0, 0, 9, khakis)
    caps(s, 'leg', 0, lambda i, y: KHAKI(.4), None)
    cover(s, 'leg', 1, 9, 9, lambda w, sd, i, y, v, n: KHAKI(v + (.2 if i % 2 else 0)))

    def sneaker(w, sd, i, y, v, n):
        if y == 11:
            return SILVER(.62 if sd == 'front' else .5)
        if sd == 'front' and i in (1, 2):
            return SILVER(.45) if (i + w) % 2 else WHITE(1)
        return POLO(.5) if sd == 'outer' and i in (1, 2) else WHITE(v + .3)
    cover(s, 'leg', 0, 10, 11, sneaker)
    caps(s, 'leg', 0, None, lambda i, y: SILVER(.3 if (i + y) % 2 else .5))
    return s


def slick(x, y, seed):
    """Hair combed straight back: long streaks from the brow to the crown."""
    return .36 + .26 * math.sin(x * 2.4 + seed) + .1 * math.sin(y * .8 + x)


def sylar():
    s = Skin(False)
    side = ['########', '########', '########', '.#######', '..######', '....####', '.....sss', '........']
    skull(s, W_SKIN, JET, side, ['########'] * 6 + ['.######.', '........'], 11)
    stub, soft = mix(W_SKIN(.55), JET(.5), .36), mix(W_SKIN(.6), JET(.5), .2)
    brow = JET(.12)
    k = {'w': rgb('ece7e0'), 'i': rgb('2f1d12'), 'b': brow, 'B': mix(W_SKIN(.6), brow, .55), 's': W_SKIN(.7), 'S': W_SKIN(.8), 'k': W_SKIN(.42), 'n': W_SKIN(.48),
         'N': W_SKIN(.95), 't': stub, 'T': soft, 'm': rgb('93594d'), 'M': rgb('a5695b')}
    grid(s, 0, 'front', [
        's s s s s s s s',
        's s S S S S s s',
        's B s s s s B s',
        'B b b k k b b B',
        'k w i s s i w k',
        's s k N n k s s',
        'T T s n n s T T',
        't t T m M T t t'], k)
    # The hairline: back off the brow, a slight peak in the middle, short at the temples.
    for x in range(8):
        s.put(HEAD, 0, 'front', x, 0, JET(slick(x, 0, 2) - .06))
    for x, y in ((0, 1), (7, 1), (0, 2), (7, 2)):
        s.put(HEAD, 0, 'front', x, y, JET(.22))
    for x in (3, 4):
        s.put(HEAD, 0, 'front', x, 1, W_SKIN(.62))
    for sd in ('left', 'right'):                          # stubble back along the jaw, sideburns in front of the ear
        for x in range(6):
            for y, k2 in ((7, .06), (6, .45)):
                if y == 7 or x < 4:
                    s.put(HEAD, 0, sd, x if sd == 'left' else 7 - x, y, mix(stub, W_SKIN(.5), min(1, k2 + x * .09)))
    # Combed back and shining: streaks run front to back over the top, then down the back.
    for y in range(8):
        for x in range(8):
            s.put(HEAD, 1, 'top', x, y, JET(slick(x, y, 2) + (.24 if y in (5, 6) else 0)))
    for x in range(8):
        s.put(HEAD, 1, 'front', x, 0, JET(slick(x, 0, 2) + .22))
    for x in (0, 7):
        s.put(HEAD, 1, 'front', x, 1, JET(.3))
    for sd in ('left', 'right'):
        for y, row in enumerate(['########', '########', '..######', '....####']):
            for x, letter in enumerate(row):
                if letter == '#':
                    s.put(HEAD, 1, sd, x if sd == 'left' else 7 - x, y, JET(.3 + .3 * math.sin(y * 2.3 + x * .5) + (.12 if y == 0 else 0)))
    for y in range(5):
        for x in range(8):
            if y < 4 or x % 3:
                s.put(HEAD, 1, 'back', x, y, JET(slick(x, y, 2) - y * .03))

    def body(sd, x, y, v):
        if sd == 'front':
            v += {(1, 3): .24, (2, 4): -.2, (6, 5): -.2, (5, 6): .24, (1, 7): -.2, (2, 8): .22, (6, 8): -.18, (5, 9): .2, (6, 3): .16, (0, 6): .16}.get((x, y), 0)
        elif sd == 'back':
            v += {(2, 4): .2, (3, 5): -.18, (5, 4): -.18, (3, 8): .2, (4, 7): -.18, (5, 9): .2, (2, 7): -.18}.get((x, y), 0)
            if y == 2:
                v -= .16
        else:
            v += {(1, 5): .2, (2, 6): -.18, (1, 8): -.18, (2, 9): .18}.get((x, y), 0)
        return BLACK(v)

    torso(s, 0, 0, 11, body)
    # A plain black shirt worn loose: the placket's pressed edge, small buttons, open at the throat.
    for y in range(2, 12):
        s.put(BODY, 0, 'front', 3, y, BLACK(.2))
        s.put(BODY, 0, 'front', 4, y, BLACK(.74 - .02 * y))
    for y in (3, 5, 7, 9):
        s.put(BODY, 0, 'front', 4, y, SILVER(.2))
    for x, y, v in ((3, 0, .62), (4, 0, .55), (2, 0, .4), (5, 0, .4), (3, 1, .52), (4, 1, .58)):
        s.put(BODY, 0, 'front', x, y, W_SKIN(v))
    ends(s, 0, lambda x, y: BLACK(.7), lambda x, y: SLACKS(.1))
    # The collar: two points, standing a little off his neck.
    for x, y, v in ((0, 0, .6), (1, 0, .95), (2, 0, .75), (5, 0, .75), (6, 0, .95), (7, 0, .6), (1, 1, .7), (2, 1, 1), (5, 1, 1), (6, 1, .7)):
        s.put(BODY, 1, 'front', x, y, BLACK(v))
    torso(s, 1, 0, 0, lambda sd, x, y, v: BLACK(v + .3), ('back', 'left', 'right'))
    torso(s, 1, 10, 11, lambda sd, x, y, v: BLACK(v + (.04 if y == 10 else .2)) if not (sd == 'front' and x == 3) else BLACK(.2))

    cover(s, 'arm', 0, 0, 9, lambda w, sd, i, y, v, n: BLACK(v + folds(ELBOW, w, sd, i, y) * 1.25))
    caps(s, 'arm', 0, lambda i, y: BLACK(.78), None)
    cover(s, 'arm', 0, 10, 11, lambda w, sd, i, y, v, n: W_SKIN(v + .1 - (.16 if y == 11 and i % 2 else 0)))
    caps(s, 'arm', 0, None, lambda i, y: W_SKIN(.38))
    cover(s, 'arm', 1, 8, 9, lambda w, sd, i, y, v, n: SILVER(.45) if sd == 'outer' and i == 3 and y == 9 else BLACK(v + (.28 if y == 8 else .1)))

    cover(s, 'leg', 0, 0, 9, lambda w, sd, i, y, v, n: SLACKS(v + folds(KNEE, w, sd, i, y) + (.14 if sd == 'front' and i == 1 else 0)))
    caps(s, 'leg', 0, lambda i, y: SLACKS(.4), None)
    cover(s, 'leg', 0, 10, 11, lambda w, sd, i, y, v, n: BLACK(0) if y == 11 else BLACK(.95 if sd == 'front' and i == 1 else .4))
    caps(s, 'leg', 0, None, lambda i, y: BLACK(.3 if (i + y) % 2 else .1))
    cover(s, 'leg', 1, 9, 9, lambda w, sd, i, y, v, n: SLACKS(v + (.12 if i % 2 else -.04)))
    return s


SKINS = {'claire_bennet': claire_uniform, 'claire_refuge': claire_jacket, 'claire_fallen': claire_fallen, 'claire_mended': claire_mended, 'claire_asleep': lambda: claire_mended(True), 'peter_petrelli': peter_shirt, 'peter_worn': peter_after,
         'peter_bandaged': peter_patched, 'mending_clothes': peter_home, 'peter_old': peter_old, 'lily': lily, 'lily_bare': lambda: lily(False), 'theresa': theresa, 'guynorman': guynorman, 'sylar': sylar}


# ------------------------------------------------------------------
# The sheet: every skin as the game's model shows it, from all round
# ------------------------------------------------------------------

def view(im, slim, yaw, pitch=12, scale=9, stride=0, size=(200, 330), centre=16.0):
    """One picture of a skin on the player's model (straight on, no perspective), its outer layer standing off."""
    s = Skin(slim)
    a = 3 if slim else 4
    # part: centre of its box, joint it swings from, swing
    place = {HEAD: ((0, 28, 0), None, 0), BODY: ((0, 18, 0), None, 0), RARM: ((-(4 + a / 2), 18, 0), 22, stride), LARM: ((4 + a / 2, 18, 0), 22, -stride),
             RLEG: ((-2, 6, 0), 12, -stride), LLEG: ((2, 6, 0), 12, stride)}
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    quads = []
    for part, (at, joint, swing) in place.items():
        w, h, d = s.parts[part][2:]
        cs, ss = math.cos(math.radians(swing)), math.sin(math.radians(swing))

        def world(p):
            x, y, z = p[0] + at[0], p[1] + at[1], p[2]
            if joint is not None:
                y, z = joint + (y - joint) * cs - z * ss, (y - joint) * ss + z * cs
            x, z = x * cy + z * sy, -x * sy + z * cy
            y, z = (y - centre) * cp - z * sp, (y - centre) * sp + z * cp
            return x, y, z

        for layer in (0, 1):
            grow = (.5 if part == HEAD else .25) if layer else 0
            W, H, D = w / 2 + grow, h / 2 + grow, d / 2 + grow
            # origin, along x of the image, along y of the image, facing (z toward the viewer is the front)
            sides = {'front': ((-W, H, D), (2 * W, 0, 0), (0, -2 * H, 0), (0, 0, 1)), 'back': ((W, H, -D), (-2 * W, 0, 0), (0, -2 * H, 0), (0, 0, -1)),
                     'right': ((-W, H, -D), (0, 0, 2 * D), (0, -2 * H, 0), (-1, 0, 0)), 'left': ((W, H, D), (0, 0, -2 * D), (0, -2 * H, 0), (1, 0, 0)),
                     'top': ((-W, H, -D), (2 * W, 0, 0), (0, 0, 2 * D), (0, 1, 0)), 'bottom': ((-W, -H, -D), (2 * W, 0, 0), (0, 0, 2 * D), (0, -1, 0))}
            for side, (o, u, v, n) in sides.items():
                rx, ry, rw, rh = s.rect(part, layer, side)
                zero = world((0, 0, 0))
                facing = world(n)[2] - zero[2]
                if facing <= 0 and not layer:
                    continue
                light = {'top': 1.06, 'bottom': .62, 'front': 1.0, 'back': 1.0}.get(side, .84) * (1 if facing > 0 else .7)
                for j in range(rh):
                    for i in range(rw):
                        c = im.getpixel((rx + i, ry + j))
                        if not c[3]:
                            continue
                        corners = [world(tuple(o[k] + u[k] * (i + p) / rw + v[k] * (j + q) / rh for k in range(3))) for p, q in ((0, 0), (1, 0), (1, 1), (0, 1))]
                        quads.append((sum(q[2] for q in corners) / 4, corners, tuple(min(255, round(ch * light)) for ch in c[:3])))
    quads.sort(key=lambda q: q[0])
    out = Image.new('RGBA', size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(out)
    for _, corners, c in quads:
        draw.polygon([(size[0] / 2 + x * scale, size[1] / 2 - y * scale) for x, y, _ in corners], fill=c + (255,), outline=c + (255,))
    return out


def sheet(skins, path):
    """A row for each (name, picture, slim arms): front, three quarters, side, back, walking, and the face close to."""
    cell, high = 190, 330
    looks = [dict(yaw=0, pitch=0), dict(yaw=-32), dict(yaw=90, pitch=0), dict(yaw=-90, pitch=0), dict(yaw=180, pitch=0), dict(yaw=148), dict(yaw=-28, stride=28)]
    out = Image.new('RGBA', (cell * len(looks) + 330, high * len(skins)), (116, 128, 142, 255))
    pen = ImageDraw.Draw(out)
    for row, (name, im, slim) in enumerate(skins):
        if row % 2:
            pen.rectangle((0, row * high, out.width, (row + 1) * high), fill=(126, 138, 152, 255))
        for col, look in enumerate(looks):
            out.alpha_composite(view(im, slim, scale=8.6, size=(cell, high), **look), (col * cell, row * high))
        out.alpha_composite(view(im, slim, -18, 6, 25, 0, (330, high), 27), (cell * len(looks), row * high))
        pen.text((8, row * high + 6), name, fill=(255, 255, 255, 255))
    out.convert('RGB').save(path)


if __name__ == '__main__':
    made = {name: draw() for name, draw in SKINS.items()}
    for name, s in made.items():
        s.im.save(OUT / f'{name}.png', optimize=True)
    print(', '.join(f'{name}.png' for name in made))
    if '--sheet' in sys.argv:
        path = sys.argv[sys.argv.index('--sheet') + 1]
        sheet([(name, s.im, s.slim) for name, s in made.items()], path)
        print(path)
