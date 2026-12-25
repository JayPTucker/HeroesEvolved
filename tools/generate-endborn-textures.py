"""Paints the Endborn (entity/client/EndbornModel, dungeon/EndbornEntity): half enderman, half somebody.

    py -3 tools/generate-endborn-textures.py [--sheet <png>]

Reads where every box lies from EndbornModel.java itself, so the model and its paint can't drift apart, and stops if two
boxes of one body share a texel. Writes textures/entity/endborn/: four Striders and two Haulers (whose clothes they
are), the Navigator, Tomas in his baker's coat, the First, the End's Sealbound (endgame/SealboundEntity), and a glow for each body (the one violet eye, and the light in the seams where the halves join).

How it is painted: enderman hide is near black with a cold violet lift, never flat; a person's skin and clothes are
ordinary and worn. The two meet on a ragged line down the face, never a straight one. Every face of every box is lit by the way
it points, with a bright top row and a dark foot, so thin limbs read as round.
"""
import re
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
MODEL = ROOT / "src/main/java/com/jayptucker/heroesevolved/entity/client/EndbornModel.java"
OUT = ROOT / "src/main/resources/assets/heroesevolved/textures/entity/endborn"
SIZE = 128
TONE = {"up": 1.2, "front": 1.0, "back": .9, "left": .86, "right": .86, "down": .62}

HIDE, HIDE_LIFT = (20, 15, 27), (44, 34, 60)
SKINS = {"pale": (206, 166, 142), "tan": (172, 122, 90), "brown": (122, 82, 60), "olive": (188, 146, 112)}
SEAM, EYE, EYE_HOT = (120, 52, 190), (205, 110, 255), (250, 226, 255)


def hashed(*v):
    h = 2166136261
    for x in v:
        h = ((h ^ (int(x) & 0xFFFFFFFF)) * 16777619) & 0xFFFFFFFF
    h ^= h >> 15
    h = (h * 2246822519) & 0xFFFFFFFF
    return ((h ^ (h >> 13)) & 0xFFFF) / 65535


def shade(c, k):
    if c is None:
        return None
    return tuple(max(0, min(255, int(round(v * k)))) for v in c)


def mix(a, b, k):
    return tuple(int(round(x + (y - x) * k)) for x, y in zip(a, b))


NUM = r"\s*(-?[\d.]+)F?\s*"
BOX = re.compile(r'"((?:s|h|n)_\w+)",' + ",".join([NUM] * 9))


def boxes():
    """name -> (u, v, w, h, d), from the model's own lines."""
    found = {}
    for m in BOX.finditer(MODEL.read_text(encoding="utf-8")):
        u, v, _, _, _, w, h, d, _ = (float(x) for x in m.groups()[1:])
        found[m.group(1)] = tuple(int(x) for x in (u, v, w, h, d))
    assert len(found) > 30, "EndbornModel's box lines have changed shape"
    # The hands and the wheel are drawn by loops: named here, as the model lays them.
    found.update(s_hand=(20, 34, 1, 6, 1), n_hand=(20, 34, 1, 6, 1), h_hand=(94, 0, 2, 6, 1), n_spoke=(100, 16, 1, 12, 1), n_rim=(80, 22, 7, 2, 1))
    for body in "shn":
        used = {}
        for name, (u, v, w, h, d) in found.items():
            if name[0] != body:
                continue
            assert u + 2 * (w + d) <= SIZE and v + h + d <= SIZE, name
            for face, (x0, y0, fw, fh) in faces(found[name]).items():
                for y in range(y0, y0 + fh):
                    for x in range(x0, x0 + fw):
                        assert used.setdefault((x, y), name) == name, f"{name} and {used[(x, y)]} share a texel at {x},{y}"
    return found


def faces(box):
    u, v, w, h, d = box
    return {"up": (u + d, v, w, d), "down": (u + d + w, v, w, d), "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
            "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


class Skin:
    def __init__(self, box):
        self.img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
        self.px = self.img.load()
        self.box = box

    def paint(self, name, fn, rim=True):
        """fn(face, x, y, w, h) -> colour, None for clear; lit by the face and its edges."""
        for face, (x0, y0, w, h) in faces(self.box[name]).items():
            for y in range(h):
                for x in range(w):
                    c = fn(face, x, y, w, h)
                    if c is None:
                        self.px[x0 + x, y0 + y] = (0, 0, 0, 0)
                        continue
                    k = TONE[face] * (.93 + .14 * hashed(x0 + x, y0 + y, 11))
                    if rim and face not in ("up", "down"):
                        if y == 0:
                            k *= 1.16
                        elif y == h - 1:
                            k *= .72
                        if w > 3 and x in (0, w - 1):
                            k *= .88
                    self.px[x0 + x, y0 + y] = shade(c, k) + (255,)

    def dot(self, name, face, x, y, c):
        x0, y0, w, h = faces(self.box[name])[face]
        if 0 <= x < w and 0 <= y < h:
            self.px[x0 + x, y0 + y] = tuple(c) + (255,)


def hide(seed):
    """Enderman hide: veins of violet lift through near black."""
    def at(face, x, y, w, h):
        n = hashed(seed, x + ord(face[0]) * 7, y)
        v = hashed(seed + 5, (x + ord(face[0])) // 2, y // 3)
        return mix(HIDE, HIDE_LIFT, .75 if v > .8 else .32 * n)
    return at


def cloth(base, seed, worn=.12, weave=None):
    def at(face, x, y, w, h):
        c = base
        if weave:
            c = weave(face, x, y, w, h) or base
        fold = .9 + .16 * hashed(seed, (x + ord(face[0]) * 3) // 2, y // 5)
        if hashed(seed + 9, x + ord(face[0]), y) < worn:
            fold *= .78
        return shade(c, fold)
    return at


def torn(over, under, seed, foot, ragged=3):
    """{over} down to a ragged hem {foot} rows above the end; {under} below it (None: clear)."""
    def at(face, x, y, w, h):
        if face == "up":
            return over(face, x, y, w, h)
        if face == "down":
            return under(face, x, y, w, h) if under else None
        cut = h - foot - int(hashed(seed, x + ord(face[0]) * 13) * ragged)
        if y >= cut:
            return under(face, x, y, w, h) if under else None
        return shade(over(face, x, y, w, h), .7 if y == cut - 1 else 1)
    return at


def split(human, end, seed, across=.5):
    """A head's box: {human} on its left (the texture's right, on the front), {end} on the other, on a ragged line."""
    def at(face, x, y, w, h):
        line = w * across + (hashed(seed, y // 1, 3) - .5) * 2.6
        mine = {"front": x >= line, "back": x < w - line, "left": True, "right": False, "up": x >= line, "down": x >= line}[face]
        return (human if mine else end)(face, x, y, w, h)
    return at


def flesh(tone, seed):
    def at(face, x, y, w, h):
        return mix(tone, shade(tone, .8), .6 * hashed(seed, x // 2 + ord(face[0]), y // 2))
    return at


def face_of(skin, head, jaw, tone, hair, seed, row=3):
    """The two eyes that don't match, a brow, a mouth that opens too far."""
    skin.paint(head, split(flesh(tone, seed), hide(seed), seed))
    skin.paint(jaw, split(flesh(shade(tone, .92), seed + 1), hide(seed + 1), seed + 1))
    # Theirs (on their left): white, iris, a tired lid. The other: a long violet slot.
    skin.dot(head, "front", 5, row, (236, 232, 226))
    skin.dot(head, "front", 6, row, (62, 92, 110))
    for x in (5, 6):
        skin.dot(head, "front", x, row - 1, shade(tone, .62))
        skin.dot(head, "front", x, row + 1, shade(tone, .74))
    for x in (0, 1, 2):
        skin.dot(head, "front", x, row, EYE)
    skin.dot(head, "front", 1, row, EYE_HOT)
    # Teeth on their side, along the edge where the jaw drops away.
    x0, y0, w, h = faces(skin.box[head])["down"]
    for x in range(w):
        for y in range(h):
            skin.px[x0 + x, y0 + y] = (26, 8, 20, 255)
    for x in range(4, 8):
        skin.dot(head, "front", x, 5, shade(tone, .66) if x % 2 else (212, 202, 186))
    x0, y0, w, h = faces(skin.box[jaw])["up"]
    for x in range(w):
        for y in range(h):
            skin.px[x0 + x, y0 + y] = (58, 14, 30, 255) if 0 < x < w - 1 else (30, 10, 22, 255)


def hair_on(skin, name, colour, seed, length):
    """What hair they have left: all of it on their side, tufts across the crown."""
    def at(face, x, y, w, h):
        mine = {"front": x >= 4, "back": x < 5, "left": True, "right": False, "up": x >= 3, "down": False}[face]
        if not mine and not (face == "up" and hashed(seed, x, y) < .3):
            return None
        if face == "front" and (y > 1 or y == 1 and hashed(seed, x) < .5):
            return None
        if face in ("left", "back") and y >= length + int(hashed(seed, x, 7) * 3):
            return None
        if face == "left" and x < 2 and y > 2 + (length > 8):
            return None
        return mix(colour, shade(colour, .62), hashed(seed + x, 1) * .8)
    skin.paint(name, at, rim=False)


def limb_hands(skin, name, tone=None):
    skin.paint(name, lambda f, x, y, w, h: (150, 140, 160) if y >= h - 1 else mix(HIDE, HIDE_LIFT, .3 + .4 * (y == 0)), rim=False)


# ------------------------------------------------------------------------------------------------ the Striders
def strider(box, seed, tone, hair, hair_length, coat, shirt, sleeve, trouser, details, hem=3):
    s = Skin(box)
    face_of(s, "s_head", "s_jaw", SKINS[tone], hair, seed)
    hair_on(s, "s_hair", hair, seed, hair_length)
    s.paint("s_torso", torn(shirt, hide(seed), seed + 2, 1, 2))
    s.paint("s_coat", torn(coat, None, seed + 3, hem, 4))
    # Its right sleeve is torn off high and its left runs to the elbow; below both, the arm is all enderman.
    s.paint("s_sleeve_r", torn(sleeve, hide(seed + 4), seed + 4, 6, 4))
    s.paint("s_sleeve_l", torn(sleeve, hide(seed + 5), seed + 5, 0, 3))
    s.paint("s_fore", hide(seed + 6))
    s.paint("s_fore_l", torn(flesh(SKINS[tone], seed), hide(seed + 7), seed + 7, 6, 4))
    limb_hands(s, "s_hand")
    s.paint("s_thigh_r", torn(trouser, hide(seed + 8), seed + 8, 1, 4))
    s.paint("s_thigh_l", trouser)
    s.paint("s_shin_r", hide(seed + 9))
    s.paint("s_shin_l", torn(trouser, hide(seed + 10), seed + 10, 4, 5))
    details(s)
    return s


def open_front(base, seed, gap, trim=None, back=None):
    """A coat worn open: clear down the middle of its front."""
    plain = cloth(base, seed)
    def at(face, x, y, w, h):
        if face == "front" and gap[0] <= x < gap[1]:
            return None
        if face == "up" and gap[0] <= x < gap[1] and y > 1:
            return None
        if trim and face == "front" and x in (gap[0] - 1, gap[1]):
            return trim
        if back and face == "back":
            c = back(x, y, w, h)
            if c:
                return c
        return plain(face, x, y, w, h)
    return at


def striders(box):
    silver, orange = (214, 220, 222), (222, 104, 34)
    def bands(face, x, y, w, h):
        return silver if face not in ("up", "down") and y in (5, 9) else None
    def docker(s):
        for y in (2, 3):
            s.dot("s_coat", "front", 6, y, (240, 240, 236))
    yield "strider_docker", strider(box, 21, "tan", (52, 38, 30), 4, cloth(orange, 1, weave=bands), cloth((42, 50, 66), 2), cloth((42, 50, 66), 3), cloth((48, 62, 92), 4), docker)

    teal, badge = (92, 158, 160), (240, 240, 236)
    def nurse(s):
        for y in range(1, 6):
            s.dot("s_coat", "front", 3 if y < 4 else 4, y, (62, 64, 120))
        for x in (3, 4, 5):
            for y in (6, 7):
                s.dot("s_coat", "front", x, y, badge)
        s.dot("s_coat", "front", 3, 6, (190, 60, 60))
    yield "strider_nurse", strider(box, 47, "brown", (28, 20, 20), 7, cloth(teal, 11), cloth(teal, 12), cloth(teal, 13), cloth(shade(teal, .9), 14), nurse)

    shirt, tie = (206, 206, 200), (122, 34, 44)
    def office(s):
        for y in range(0, 9):
            s.dot("s_coat", "front", 4, y, tie if y != 1 else shade(tie, 1.3))
        s.dot("s_coat", "front", 3, 0, tie)
        s.dot("s_coat", "front", 5, 0, tie)
        for y in (7, 8):
            s.dot("s_coat", "front", 1, y, shade(shirt, .76))
    yield "strider_office", strider(box, 83, "pale", (124, 84, 48), 3, cloth(shirt, 21, .2), cloth(shirt, 22), cloth(shirt, 23), cloth((74, 76, 86), 24), office)

    red, dark = (150, 44, 40), (52, 28, 34)
    def plaid(face, x, y, w, h):
        a, b = x % 3 == 0, y % 4 == 0
        return dark if a and b else mix(red, dark, .55) if a or b else None
    parka = open_front((72, 84, 56), 31, (3, 5), (120, 96, 58))
    yield "strider_hiker", strider(box, 129, "olive", (90, 86, 84), 5, parka, cloth(red, 32, weave=plaid), cloth((72, 84, 56), 33), cloth((112, 94, 66), 34), lambda s: None, hem=2)


def tomas(box):
    """The one in whom the person won: more of him is his own than of any other, and he is still dressed for work."""
    s, seed = Skin(box), 401
    white, flour, tone, hair = (226, 218, 200), (246, 242, 232), SKINS["tan"], (58, 40, 30)
    skin = flesh(tone, seed)
    face_of(s, "s_head", "s_jaw", tone, hair, seed)
    # His side of the face runs well past the middle of it; only the one eye and the edge round it are the other's.
    for y in range(6):
        for x in range(2 + (hashed(seed, y) > .5), 5):
            if not (y == 3 and x < 3):
                s.dot("s_head", "front", x, y, shade(skin("front", x, y, 8, 6), .9 if x < 4 else 1))
    s.dot("s_head", "front", 3, 3, shade(tone, .7))
    # Flour, where he wiped his cheek.
    for x, y in ((6, 5), (7, 4), (5, 5)):
        s.dot("s_head", "front", x, y, mix(tone, flour, .6))
    hair_on(s, "s_hair", hair, seed, 4)
    # A double-breasted baker's coat, cloth buttons in two rows, and a long apron tied over it.
    s.paint("s_torso", cloth(shade(white, .92), 402))
    coat = cloth(white, 403, .05)
    s.paint("s_coat", coat)
    for y in (2, 4, 6):
        for x in (2, 5):
            s.dot("s_coat", "front", x, y, (120, 100, 84))
    for x in range(8):
        s.dot("s_coat", "front", x, 8, shade(flour, .74))
        s.dot("s_coat", "back", x, 8, shade(flour, .74))
        for y in range(9, box["s_coat"][3]):
            s.dot("s_coat", "front", x, y, shade(flour, .94 + .08 * hashed(seed, x // 2, y)))
    # The collar, and a name stitched in it in red.
    for x in range(8):
        s.dot("s_coat", "front", x, 0, shade(white, 1.1))
        s.dot("s_coat", "back", x, 0, shade(white, 1.1))
    for x in (2, 3, 5):
        s.dot("s_coat", "back", x, 1, (168, 40, 44))
    # Both sleeves whole and turned up; his left hand and arm are his, dusted white. The right is all the other's.
    s.paint("s_sleeve_r", torn(cloth(white, 404, .05), hide(405), 405, 2, 2))
    s.paint("s_sleeve_l", cloth(white, 406, .05))
    s.paint("s_fore", torn(cloth(shade(white, .96), 407), hide(407), 407, 10, 2))
    dusted = lambda f, x, y, w, h: mix(skin(f, x, y, w, h), flour, max(0, (y - h * .45) / h) * 1.3 * (.6 + .4 * hashed(seed, x, y)))
    s.paint("s_fore_l", dusted)
    limb_hands(s, "s_hand")
    check = cloth((92, 98, 108), 408, weave=lambda f, x, y, w, h: (150, 154, 160) if (x + y) % 2 else None)
    s.paint("s_thigh_r", check)
    s.paint("s_thigh_l", check)
    s.paint("s_shin_r", torn(check, hide(409), 409, 5, 4))
    s.paint("s_shin_l", torn(check, cloth((60, 44, 34), 410), 410, 3, 1))
    return s


def cracked(seed, face, x, y):
    """How far open the First's hide is there, 0 to 1: short slanting splits, no two faces' alike."""
    k = ord(face[0]) * 3 + ord(face[-1])
    lean = x + (y if hashed(seed + k, y // 4) > .5 else -y)
    return hashed(seed + 3, k, lean // 2, y // 4)


def first(box):
    """The one who fell first. There is hardly a person left to see in it: hide that has cracked and healed and cracked again,
    both eyes the other's, one thin edge of an old face under the hair; and what is left of a good black coat, two rows of
    brass buttons and a collar, of a cut nobody has worn for a hundred years."""
    s, seed = Skin(box), 613
    tone, black, brass = (150, 128, 118), (38, 36, 46), (186, 148, 74)
    old = hide(seed)
    def scarred(face, x, y, w, h):
        c = old(face, x, y, w, h)
        crack = cracked(seed, face, x, y)
        return mix(c, SEAM, .5) if crack > .93 else mix(c, (76, 66, 92), .5) if crack > .84 else c
    s.paint("s_head", scarred)
    s.paint("s_jaw", scarred)
    # What there is left of the face: one cheek, grey, drawn tight; nothing of it reaches the eyes.
    for x, y, k in ((6, 4, .78), (7, 4, .88), (7, 3, .7), (7, 5, .8), (6, 5, .66)):
        s.dot("s_head", "front", x, y, shade(tone, k))
    for y in (3, 4, 5):
        s.dot("s_head", "left", 0, y, shade(tone, .7))
    for x0 in (0, 5):
        for x in range(3):
            s.dot("s_head", "front", x0 + x, 3, mix(EYE, HIDE, .1 if x == 1 else .35))
            s.dot("s_head", "front", x0 + x, 2, shade(HIDE, .7))
    # Long white hair, only at the back of it.
    def hair(face, x, y, w, h):
        if face == "front" or face == "down" or hashed(seed, x + ord(face[0]) * 5) > (.8 if face != "up" else .6):
            return None
        return shade((196, 192, 204), .6 + .5 * hashed(seed + 1, x, y // 3)) if y < h - int(3 * hashed(seed + 2, x)) else None
    s.paint("s_hair", hair, rim=False)
    s.paint("s_torso", scarred)
    coat = cloth(black, 614, .3)
    def worn(face, x, y, w, h):
        # Through in places, and open down the front on what is under it.
        if face == "front" and 3 <= x <= 4 and y > 1 or hashed(seed + 8, x // 2 + ord(face[0]), y // 2) > .9 - .02 * y:
            return None
        return coat(face, x, y, w, h)
    s.paint("s_coat", torn(worn, None, 615, 1, 6))
    for y in (2, 4, 6, 8):
        for x in (1, 6):
            if (x, y) != (6, 6):                                                                            # (one of them has gone)
                s.dot("s_coat", "front", x, y, shade(brass, 1.1 if y < 5 else .8))
    for x in range(8):
        for side in ("front", "back"):
            if side == "back" or x not in (3, 4):
                s.dot("s_coat", side, x, 0, (72, 66, 84))
    s.paint("s_sleeve_r", torn(coat, scarred, 616, 5, 5))
    s.paint("s_sleeve_l", torn(coat, scarred, 617, 1, 4))
    s.paint("s_fore", scarred)
    s.paint("s_fore_l", torn(coat, scarred, 618, 12, 3))
    limb_hands(s, "s_hand")
    s.paint("s_thigh_r", torn(cloth((46, 44, 52), 619, .3), scarred, 619, 2, 5))
    s.paint("s_thigh_l", torn(cloth((46, 44, 52), 620, .3), scarred, 620, 0, 3))
    s.paint("s_shin_r", scarred)
    s.paint("s_shin_l", torn(cloth((46, 44, 52), 621, .3), scarred, 621, 8, 5))
    return s


def first_glow(box):
    """Both its eyes, and light in every crack."""
    s, seed = Skin(box), 613
    for x0 in (0, 5):
        for x in range(3):
            s.dot("s_head", "front", x0 + x, 3, EYE_HOT if x == 1 else EYE)
    for name in ("s_head", "s_jaw", "s_torso", "s_fore", "s_shin_r"):
        for face, (_, _, w, h) in faces(box[name]).items():
            for y in range(h):
                for x in range(w):
                    if name == "s_head" and face == "front" and y in (2, 3) or cracked(seed, face, x, y) <= .93:
                        continue
                    s.dot(name, face, x, y, shade(SEAM, .5 + .4 * hashed(seed, x, y, 9)))
    return s


# ------------------------------------------------------------------------------------------------ the Sealbound
def obsidian(seed):
    """Volcanic glass in broad facets: blue-black, a bright edge where two meet, a violet split here and there."""
    def at(face, x, y, w, h):
        k = ord(face[0]) * 3 + ord(face[-1])
        facet = hashed(seed, k, (x + y // 2) // 3, (y - x // 2) // 4)
        edge = (x + y // 2) % 3 == 0 and hashed(seed + 2, k, x, y // 3) > .55
        c = mix((24, 20, 42), (58, 46, 98), facet * .8)
        return SEAM if split_in(seed, face, x, y) else mix(c, (128, 112, 178), .55) if edge else c
    return at


def split_in(seed, face, x, y):
    """Where the glass is cracked through and cries: slanting runs, few."""
    return cracked(seed, face, x, y) > .9


def chained(under, seed, lines):
    """Iron links over {under}: {lines} are (across at the top, columns per row), every other link seen edge on."""
    def at(face, x, y, w, h):
        if face in ("front", "back"):
            for start, lean in lines:
                on = start + lean * y
                if abs(x - on) < .75:
                    link = (y + int(start)) % 3
                    return (74, 76, 92) if link == 2 else (168, 172, 188) if link == 0 else (128, 132, 150)
        return under(face, x, y, w, h)
    return at


def bands_of(under, rows):
    """A chain wound round a limb at each of {rows}."""
    def at(face, x, y, w, h):
        if face not in ("up", "down") and y in rows:
            return (164, 168, 184) if (x + ord(face[0])) % 2 else (92, 96, 112)
        return under(face, x, y, w, h)
    return at


SEALBOUND = 733


def sealbound(box):
    """An enderman the Living Seal has grown over (endgame/SealboundEntity): nobody's clothes and nobody's face, glass where
    it was struck off a pillar and set on it, and the chains that hold it there."""
    s, seed = Skin(box), SEALBOUND
    raw, glass = hide(seed), obsidian(seed)
    s.paint("s_head", raw)
    s.paint("s_jaw", raw)
    for x0 in (0, 5):
        for x in range(3):
            s.dot("s_head", "front", x0 + x, 3, EYE_HOT if x == 1 else EYE)
            s.dot("s_head", "front", x0 + x, 2, shade(HIDE, .6))
    # A cap of glass, its foot broken: down over the back, one long splinter past its right eye.
    def cap(face, x, y, w, h):
        foot = {"front": 1 + (x in (0, 7)) + 3 * (x == 7), "back": 5, "left": 3 + (x > 4), "right": 3 + (x < 3), "up": 9, "down": 0}[face]
        return glass(face, x, y, w, h) if y < foot + (hashed(seed, x, ord(face[0])) > .6) else None
    s.paint("s_hair", cap, rim=False)
    s.paint("s_torso", raw)
    # Plates over the chest and the back, two chains crossed over them.
    def plate(face, x, y, w, h):
        foot = 9 + int(3 * hashed(seed + 1, x // 2, ord(face[0])))
        return glass(face, x, y, w, h) if face == "up" or face != "down" and y < foot else None
    s.paint("s_coat", chained(plate, seed, ((.5, .52), (6.5, -.52))))
    for name, foot in (("s_sleeve_r", 4), ("s_sleeve_l", 7)):
        s.paint(name, torn(glass, raw, seed + foot, foot, 3))
    s.paint("s_fore", bands_of(raw, (8, 10)))
    s.paint("s_fore_l", bands_of(raw, (3, 9, 11)))
    limb_hands(s, "s_hand")
    s.paint("s_thigh_r", raw)
    s.paint("s_thigh_l", torn(glass, raw, seed + 3, 6, 3))
    s.paint("s_shin_r", torn(raw, glass, seed + 4, 7, 3))
    s.paint("s_shin_l", bands_of(raw, (9, 11)))
    return s


def sealbound_glow(box):
    """Both eyes, and the light in the glass where it is split."""
    s, seed = Skin(box), SEALBOUND
    for x0 in (0, 5):
        for x in range(3):
            s.dot("s_head", "front", x0 + x, 3, EYE_HOT if x == 1 else EYE)
    painted = sealbound(box)
    for name in ("s_hair", "s_coat", "s_sleeve_r", "s_sleeve_l", "s_thigh_l", "s_shin_r"):
        for face, (x0, y0, w, h) in faces(box[name]).items():
            for y in range(h):
                for x in range(w):
                    r, g, b, a = painted.px[x0 + x, y0 + y]
                    if a and split_in(seed, face, x, y) and b > r * 1.25 and r > 60:
                        s.dot(name, face, x, y, shade(SEAM, .7 + .5 * hashed(seed, x, y, 9)))
    return s


# ------------------------------------------------------------------------------------------------ the Haulers
def hauler(box, seed, tone, hair, vest, shirt, trouser, cap, details):
    s = Skin(box)
    face_of(s, "h_head", "h_jaw", SKINS[tone], hair, seed)
    s.paint("h_cap", lambda f, x, y, w, h: None if f == "down" else cap(f, x, y, w, h) if y < 3 or f == "up" else None)
    # The hide has come through the shirt on its grown side.
    side = split(shirt, hide(seed), seed + 1, .42)
    s.paint("h_torso", lambda f, x, y, w, h: side(f, x, y, w, h))
    s.paint("h_vest", torn(vest, None, seed + 2, 1, 4))
    s.paint("h_belt", lambda f, x, y, w, h: None if f in ("up", "down") else (190, 160, 84) if f == "front" and x in (6, 7) else (56, 40, 30))
    s.paint("h_arm_r", torn(shirt, hide(seed + 3), seed + 3, 9, 3))
    s.paint("h_fore_r", hide(seed + 4))
    s.paint("h_sleeve_l", shirt)
    s.paint("h_fore_l", torn(flesh(SKINS[tone], seed), hide(seed + 5), seed + 5, 3, 4))
    limb_hands(s, "h_hand")
    s.paint("h_thigh_r", trouser)
    s.paint("h_thigh_l", trouser)
    s.paint("h_shin_r", torn(trouser, hide(seed + 6), seed + 6, 5, 4))
    boot = cloth((74, 54, 38), seed + 7)
    s.paint("h_shin_l", lambda f, x, y, w, h: boot(f, x, y, w, h) if y >= h - 6 and f != "up" else trouser(f, x, y, w, h))
    details(s)
    return s


def haulers(box):
    lime, silver = (176, 196, 48), (220, 224, 222)
    def bands(face, x, y, w, h):
        if face in ("up", "down"):
            return None
        return silver if y in (4, 8) or face in ("front", "back") and x in (2, w - 3) and y < 4 else None
    helmet = cloth((226, 186, 52), 41, .05)
    yield "hauler_stevedore", hauler(box, 211, "brown", (30, 24, 24), cloth(lime, 42, weave=bands), cloth((58, 66, 82), 43), cloth((52, 58, 70), 44), helmet, lambda s: None)
    leather = (112, 74, 44)
    def straps(face, x, y, w, h):
        return shade(leather, .6) if face in ("front", "back") and x in (3, w - 4) else None
    beanie = cloth((118, 40, 40), 51, weave=lambda f, x, y, w, h: (84, 28, 30) if x % 2 else None)
    yield "hauler_builder", hauler(box, 257, "pale", (140, 96, 58), cloth(leather, 52, weave=straps), cloth((150, 146, 132), 53), cloth((60, 74, 98), 54), beanie, lambda s: None)


# ------------------------------------------------------------------------------------------------ the Navigator
def navigator(box):
    s, seed = Skin(box), 307
    navy, gilt, brass, wood = (62, 80, 132), (238, 194, 92), (204, 160, 78), (128, 84, 50)
    tone = SKINS["olive"]
    face_of(s, "n_head", "n_jaw", tone, (0, 0, 0), seed)
    hair_on(s, "n_hair", (74, 50, 40), seed, 9)
    s.paint("n_torso", torn(cloth((214, 212, 204), 61), hide(seed), seed, 1, 2))
    coat = open_front(navy, 62, (3, 5), shade(navy, 1.5))
    s.paint("n_coat", coat)
    for y in (3, 6, 9):
        for x in (2, 5):
            s.dot("n_coat", "front", x, y, gilt)
    skirt = cloth(navy, 63)
    s.paint("n_skirt", torn(lambda f, x, y, w, h: None if f == "front" and x == 4 else skirt(f, x, y, w, h), None, 64, 1, 5))
    white, black = cloth((236, 236, 230), 65, .06), (34, 36, 50)
    def cap(face, x, y, w, h):
        if face == "down":
            return None
        if face == "up":
            return white(face, x, y, w, h)
        return white(face, x, y, w, h) if y == 0 else gilt if y == 2 and face == "front" else black
    s.paint("n_cap", cap)
    for x in (4,):
        s.dot("n_cap", "front", x, 1, (255, 226, 130))
        s.dot("n_cap", "front", x - 1, 1, gilt)
        s.dot("n_cap", "front", x + 1, 1, gilt)
    s.paint("n_peak", lambda f, x, y, w, h: black if f != "up" else (44, 44, 54))
    for side, other in (("r", 71), ("l", 72)):
        sleeve = cloth(navy, other)
        s.paint("n_sleeve_" + side, sleeve)
        # Four gold rings at the cuff: a second officer's, and the hide under it.
        cuff = lambda f, x, y, w, h, sl=sleeve: gilt if y in (3, 5) and f not in ("up", "down") else sl(f, x, y, w, h)
        s.paint("n_fore_" + side, torn(cuff, hide(other), other, 7, 3))
        s.paint("n_thigh_" + side, cloth((50, 58, 88), other + 4))
        s.paint("n_shin_" + side, cloth((40, 44, 62), other + 5) if side == "l" else torn(cloth((50, 58, 88), 80), hide(81), 82, 5, 4))
    limb_hands(s, "n_hand")
    s.paint("n_hub", lambda f, x, y, w, h: gilt if f == "front" and x == 1 and y == 1 else brass, rim=False)
    s.paint("n_spoke", lambda f, x, y, w, h: brass if y in (7,) else mix(wood, (142, 94, 54), .8 * (y > 8)), rim=False)
    s.paint("n_rim", lambda f, x, y, w, h: brass if x in (0, 6) else mix(wood, (134, 88, 50), hashed(5, x, y)), rim=False)
    return s


# ------------------------------------------------------------------------------------------------ what glows
def glow(box, body, extra=None):
    s = Skin(box)
    head, seed = body + "_head", {"s": 21, "h": 211, "n": 307}[body]
    for x in (0, 1, 2):
        s.dot(head, "front", x, 3, EYE)
    s.dot(head, "front", 1, 3, EYE_HOT)
    # The line down the face where the halves join, fainter; and the light behind the ribs through the torn cloth.
    for y in range(6):
        if y != 3:
            s.dot(head, "front", 3 + (hashed(seed, y) > .5), y, shade(SEAM, .35 + .3 * hashed(seed, y, 2)))
    if extra:
        extra(s)
    return s


def main():
    box = boxes()
    OUT.mkdir(parents=True, exist_ok=True)
    made = dict(list(striders(box)) + list(haulers(box)))
    made["navigator"] = navigator(box)
    made["tomas"] = tomas(box)
    made["first"], made["first_glow"] = first(box), first_glow(box)
    made["sealbound"], made["sealbound_glow"] = sealbound(box), sealbound_glow(box)

    def ribs(s):
        for x, y in ((1, 9), (2, 10), (2, 11), (1, 12), (3, 12)):
            s.dot("h_torso", "front", x, y, shade(SEAM, .7))
        for y in range(2, 11, 2):
            s.dot("h_fore_r", "front", 2 + (y // 2) % 2, y, shade(SEAM, .8))
    def wheel(s):
        s.dot("n_hub", "front", 1, 1, (255, 214, 110))
        for y in (3, 8):
            s.dot("n_fore_l", "front", 0, y + 3, shade(SEAM, .7))
    def ends(s):
        for y in (3, 6, 9):
            s.dot("s_fore", "front", y % 2, y, shade(SEAM, .55))
    made["strider_glow"], made["hauler_glow"], made["navigator_glow"] = glow(box, "s", ends), glow(box, "h", ribs), glow(box, "n", wheel)
    for name, skin in made.items():
        skin.img.save(OUT / f"{name}.png")
    print("painted", ", ".join(made))
    if "--sheet" in sys.argv:
        k = 3
        sheet = Image.new("RGB", (SIZE * k * 5, SIZE * k * ((len(made) + 4) // 5)), (96, 104, 112))
        for i, skin in enumerate(made.values()):
            im = skin.img.resize((SIZE * k, SIZE * k), Image.NEAREST)
            sheet.paste(im, (i % 5 * SIZE * k, i // 5 * SIZE * k), im)
        sheet.save(sys.argv[sys.argv.index("--sheet") + 1])


main()
