"""Generate the textures of conjured armour (standard library only): Rime Mail (Cryokinesis), Bedrock Mail (Geokinesis)
and the crack overlay both wear as they take blows.

Run: py -3 tools/generate-conjured-armor-textures.py
Output is deterministic, so regenerating does not change committed files.

Every texture is 128x64, read by the models in client/conjure/ConjuredArmorLayer. Vanilla's 64x32 armour layout sits in
the top-left corner (head 0,0; body 16,16; arm 40,16; leg 0,16).

Rime Mail (redesigned 5 December 2026 from the user's reference pictures of armour mods) is painted box by box:
RIME_BOXES below repeats every box of ConjuredArmorLayer.rime with the same texture offset and size, so change both
together. Plates are pale ice with a lit top edge, a shadowed lower edge and facet glints; between them is dark
frost-blue chain mail, so each plate reads as a separate piece. The boots and the leggings' waist have their own copies
of the leg and body (rows 32-48), painted only where those pieces cover. conjured_rime_glow.png holds the eyes, the
diamond core and the belt's gem, drawn again at full brightness.

Bedrock Mail (redesigned the same day, the same way) is painted box by box from BEDROCK_BOXES, which repeats every box
of ConjuredArmorLayer.bedrock: bevelled slabs of warm cut stone over dark deepslate tiles, jade seams running through
them, a jade eye slit and gems. conjured_bedrock_glow.png lights the eyes, the gems and, dimmer, the seams. Each armour
has its own cracks (conjured_crack_* for Rime, conjured_bedrock_crack_* for Bedrock), cut to its own boxes.

Palettes (from the powers' own art):
  rime     ice ramp 15304F 245F8F 4C9BD0 8BCFEF C8EEFB F6FDFF (alpha 236-248), mail 0C1422 16243B 22385C 34588A,
           glow 2FC8F0 plus 1AA8D8 added by the glow pass
  bedrock  rock ramp 2A2420 4A403A 6E625A 938679 B9AB9B DDD2C2, deepslate 121317 1E2026 2C2F37 40444D,
           jade 12321C 1F5A31 2F8A4A 4FC46E 9BF0B0 E4FFE9, glow 22B050 (seams 127A30); opaque
  crack    Rime: dark lines (22,26,34) with pale lips; Bedrock: warm dark lines (26,20,17) with dim stone lips;
           transparent elsewhere; three stages each (crack_1..3, bedrock_crack_1..3), each adding to the last
"""
import pathlib
import random
import struct
import zlib

root = pathlib.Path(__file__).resolve().parents[1]
out = root / "src/main/resources/assets/heroesevolved/textures/models/armor"

W, H = 128, 64


def png(path, pixels):
    h, w = len(pixels), len(pixels[0])
    raw = b"".join(b"\x00" + bytes(max(0, min(255, int(c))) for px in row for c in px) for row in pixels)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def blank(w=W, h=H):
    return [[[0, 0, 0, 0] for _ in range(w)] for _ in range(h)]


def rgb(h):
    return [(h >> 16) & 255, (h >> 8) & 255, h & 255]


def mix(a, b, k):
    return [a[i] + (b[i] - a[i]) * k for i in range(3)]


KINDS = ("top", "bottom", "right", "front", "left", "back")


def faces(ox, oy, w, h, d):
    """The six faces of a box at texture offset (ox, oy), sized w x h x d, as (x, y, width, height) rectangles, in the
    order of KINDS."""
    return [(ox + d, oy, w, d), (ox + d + w, oy, w, d), (ox, oy + d, d, h), (ox + d, oy + d, w, h),
            (ox + d + w, oy + d, d, h), (ox + 2 * d + w, oy + d, w, h)]


# ---------------------------------------------------------------------------------------------------------------------
# Rime Mail
# ---------------------------------------------------------------------------------------------------------------------

ICE = [rgb(0x15304F), rgb(0x245F8F), rgb(0x4C9BD0), rgb(0x8BCFEF), rgb(0xC8EEFB), rgb(0xF6FDFF)]
MAIL = [rgb(0x0C1422), rgb(0x16243B), rgb(0x22385C), rgb(0x34588A)]
GLOW = rgb(0x2FC8F0)  # the eyes and core; the glow pass adds GLOW_ADD on top, so they come out bright cyan, not white
GLOW_ADD = rgb(0x1AA8D8)
# How lit each face of a plate is: light falls from above, so tops are brightest and undersides darkest.
TONE = {"top": 4.0, "front": 3.1, "right": 2.6, "left": 2.6, "back": 2.8, "bottom": 1.2}


def ice(t):
    t = max(0.0, min(len(ICE) - 1.0, t))
    i = min(int(t), len(ICE) - 2)
    return mix(ICE[i], ICE[i + 1], t - i)


def plate(px, rect, kind, rng, shift=0.0, grad=0.0, alpha=236):
    """An ice plate on one face: a near-white top edge, a deep-blue lower edge, a lit left and a dark right side, and one
    short shine running down from the top-left. grad brightens the top of the face against its foot (horns and shards
    catch light at the tip). The bevel is strong on purpose: at Minecraft's scale a soft one reads as one flat colour."""
    fx, fy, fw, fh = rect
    for j in range(fh):
        for i in range(fw):
            t = TONE[kind] + shift
            if fh > 1 and j == 0:
                t += 1.4
            if fh > 1 and j == fh - 1:
                t -= 2.0
            if fw > 2 and i == 0:
                t += .6
            if fw > 2 and i == fw - 1:
                t -= 1.0
            if grad and fh > 1:
                t += grad * (.5 - j / (fh - 1))
            if fw >= 4 and fh >= 3 and i - j == 1 and 0 < j <= 2:
                t += 1.0
            t += rng.uniform(-.12, .12)
            px[fy + j][fx + i] = ice(t) + [alpha + (12 if kind == "top" else 0)]


def mail(px, rect, rng):
    """Dark frost-blue chain mail: rings in a staggered one-pixel weave, a few catching the light."""
    fx, fy, fw, fh = rect
    for j in range(fh):
        for i in range(fw):
            c = MAIL[2] if (i + j) % 2 == 0 else MAIL[1]
            if j % 2 == 1 and (i + j // 2) % 2 == 0:
                c = MAIL[0]
            if rng.random() < .04:
                c = MAIL[3]
            px[fy + j][fx + i] = c + [255]


def box(px, u, v, w, h, d, paint):
    for kind, rect in zip(KINDS, faces(u, v, w, h, d)):
        paint(kind, rect)


def band(px, u, v, w, h, d, r0, r1, rng, shift=0.0):
    """An ice plate wrapped round a body part's four sides, from row r0 to r1 of the part."""
    for kind, (fx, fy, fw, fh) in zip(KINDS, faces(u, v, w, h, d)):
        if kind in ("top", "bottom"):
            continue
        plate(px, (fx, fy + r0, fw, r1 - r0 + 1), kind, rng, shift)


# Every 3D detail of ConjuredArmorLayer.rime: (texture u, v, width, height, depth, tone shift, top-to-foot gradient).
# Boxes that share a texture (the left side's mirrored details, the two belly lames, the core and the buckle) are
# listed once.
RIME_BOXES = {
    "pauldron": (32, 0, 5, 2, 6, .3, 0),
    "pauldron lame": (32, 8, 1, 3, 5, 0, 0),
    "bracer": (44, 8, 4, 4, 4, 0, 0),
    "bracer ridge": (60, 8, 1, 4, 1, .6, 0),
    "horn, shoulder crystal": (54, 0, 2, 5, 2, .3, 1.0),
    "horn tip": (56, 16, 1, 4, 1, .4, .8),
    "small crystal": (88, 13, 1, 3, 1, .4, .8),
    "backplate": (104, 0, 7, 7, 1, .1, 0),
    "knee": (56, 27, 3, 3, 1, .3, 0),
    "brow": (64, 0, 8, 1, 1, .3, 0),
    "jaw": (64, 2, 7, 3, 1, 0, 0),
    "breastplate": (64, 6, 7, 5, 1, .2, 0),
    "belly lames": (64, 12, 8, 1, 4, -.2, 0),
    "belt": (64, 17, 8, 2, 4, -1.3, 0),
    "tasset": (64, 23, 5, 4, 1, 0, 0),
    "boot cuff": (88, 0, 4, 1, 4, .2, 0),
    "sole": (88, 5, 4, 1, 4, -1.5, 0),
    "toe cap": (88, 10, 4, 2, 1, .1, 0),
}
CORE = (56, 24, 2, 2, 1)  # the diamond on the chest and the gem on the belt
HELM, CHEST, ARM, LEGGING = (0, 0, 8, 8, 8), (16, 16, 8, 12, 4), (40, 16, 4, 12, 4), (0, 16, 4, 12, 4)
BOOT, WAIST = (0, 32, 4, 12, 4), (16, 32, 8, 12, 4)
# The helm's visor, on its front face (8 x 8 from 8,8): one dark slit on row 3, right under the brow box (row 2), with
# an eye glowing in it either side of the nose, the outer pixel of each dimmer so the eyes slant. The jaw guard covers
# rows 4-7. (A two-row visor with the eyes on its lower row read as cartoon eyes with pupils.)
EYES = [(9, 11, .55), (10, 11, 1), (13, 11, 1), (14, 11, .55)]


def rime():
    rng = random.Random(4417)
    px = blank()

    # The helm: ice all round, a ridge down the crown, a visor, a neck guard of lames behind, a seam at the cheeks.
    box(px, *HELM, lambda kind, rect: plate(px, rect, kind, rng, .2))
    for y in range(0, 8):
        for x in (11, 12):
            px[y][x] = ice(4.6) + [248]
    for x in range(9, 15):
        px[11][x] = MAIL[0] + [255]
    for x, y, k in EYES:
        px[y][x] = mix(MAIL[0], GLOW, k) + [255]
    for x in range(24, 32):
        for y in (12, 14):
            px[y][x] = ice(1.2) + [240]
    for x in list(range(0, 8)) + list(range(16, 24)):
        px[13][x] = ice(1.4) + [240]

    # The cuirass on the body: mail, a plate over the chest and a longer backplate with a lit spine, the sides left as
    # mail so the plates stand apart from it; the belly below is mail between the 3D lames.
    u, v, w, h, d = CHEST
    box(px, *CHEST, lambda kind, rect: mail(px, rect, rng))
    plate(px, faces(*CHEST)[0], "top", rng)
    for kind, (fx, fy, fw, fh) in zip(KINDS, faces(*CHEST)):
        if kind == "front":
            plate(px, (fx, fy, fw, 6), kind, rng, -.3)
        elif kind == "back":
            plate(px, (fx, fy, fw, 8), kind, rng)
            for y in range(fy + 1, fy + 7):
                for x in (fx + 3, fx + 4):
                    px[y][x] = ice(4.2) + [242]

    # Arms: mail at the elbow between a shoulder plate, a forearm plate and a darker gauntlet.
    box(px, *ARM, lambda kind, rect: mail(px, rect, rng))
    plate(px, faces(*ARM)[0], "top", rng)
    plate(px, faces(*ARM)[1], "bottom", rng, -.6)
    band(px, *ARM, 0, 3, rng)
    band(px, *ARM, 6, 9, rng)
    band(px, *ARM, 10, 11, rng, -.6)

    # Leggings: a thigh plate and a knee plate over mail; the shins are mail under the boots.
    box(px, *LEGGING, lambda kind, rect: mail(px, rect, rng))
    band(px, *LEGGING, 0, 3, rng)
    band(px, *LEGGING, 5, 7, rng, .2)

    # The leggings' waist: only the belt's rows, so it never shows under the cuirass's edge.
    for kind, (fx, fy, fw, fh) in zip(KINDS, faces(*WAIST)):
        if kind == "top":
            continue
        if kind == "bottom":
            mail(px, (fx, fy, fw, fh), rng)
        else:
            mail(px, (fx, fy + 8, fw, 4), rng)

    # Boots: ice from the cuff down, a dark sole underneath; nothing above, so boots worn alone stop at the shin.
    band(px, *BOOT, 7, 11, rng)
    plate(px, faces(*BOOT)[1], "bottom", rng, -1.5)

    for name, (u, v, w, h, d, shift, grad) in RIME_BOXES.items():
        box(px, u, v, w, h, d, lambda kind, rect: plate(px, rect, kind, rng, shift, grad))
    # The backplate's lit spine, like the body's, down the middle of its back face (7 x 7 from 113,1).
    for y in range(2, 7):
        px[y][116] = ice(4.4) + [244]
    # The jaw guard's grille: three slits on its front (7 x 3 from 65,3), dark blue, not black (black read as teeth).
    # Two slits read as nostrils.
    for x in (66, 68, 70):
        for y in (4, 5):
            px[y][x] = MAIL[1] + [255]
    # The core: glowing ice, opaque, its front brightest.
    for kind, (fx, fy, fw, fh) in zip(KINDS, faces(*CORE)):
        for y in range(fy, fy + fh):
            for x in range(fx, fx + fw):
                px[y][x] = (mix(GLOW, ICE[5], .35) if kind == "front" else GLOW) + [255]
    return px


def rime_glow():
    """Black everywhere (the glow pass adds light) but the eyes and every face of the core."""
    px = [[[0, 0, 0, 255] for _ in range(W)] for _ in range(H)]
    for x, y, k in EYES:
        px[y][x] = mix([0, 0, 0], GLOW_ADD, k) + [255]
    for kind, (fx, fy, fw, fh) in zip(KINDS, faces(*CORE)):
        for y in range(fy, fy + fh):
            for x in range(fx, fx + fw):
                px[y][x] = (GLOW_ADD if kind == "front" else mix(GLOW_ADD, [0, 0, 0], .4)) + [255]
    return px


# ---------------------------------------------------------------------------------------------------------------------
# Bedrock Mail
# ---------------------------------------------------------------------------------------------------------------------

# Rime's cracks still cover these: the vanilla boxes and the free areas cut into small tiles (the first Bedrock Mail's
# detail tiles). Kept so Rime Mail's cracks stay as they were.
BOXES = [faces(*HELM), faces(*CHEST), faces(*ARM), faces(*LEGGING)]
DETAIL_TILES = [(x, y, 4, 4) for x in range(32, 64, 4) for y in range(0, 16, 4)] + [(x, y, 4, 4) for x in range(56, 64, 4) for y in range(16, 32, 4)]
STONE_RECTS = [f for b in BOXES for f in b] + DETAIL_TILES

# Bedrock Mail (redesigned 5 December 2026, the way Rime Mail was): warm cut stone over dark deepslate, the plates
# bevelled so each reads as a separate slab, with jade seams of the earthbender's power running through them; a heavy,
# blocky silhouette of a crested helm with a brow, a faceplate and cheek guards, boulder pauldrons, gauntlets and
# massive boots.
ROCK = [rgb(0x2A2420), rgb(0x4A403A), rgb(0x6E625A), rgb(0x938679), rgb(0xB9AB9B), rgb(0xDDD2C2)]
SLATE = [rgb(0x121317), rgb(0x1E2026), rgb(0x2C2F37), rgb(0x40444D)]
JADE = [rgb(0x12321C), rgb(0x1F5A31), rgb(0x2F8A4A), rgb(0x4FC46E), rgb(0x9BF0B0), rgb(0xE4FFE9)]
JADE_ADD = rgb(0x22B050)  # what the glow pass adds on the eyes and the gems
SEAM_ADD = rgb(0x0A4A1E)  # and, dimmer, on the seams

# Every 3D detail of ConjuredArmorLayer.bedrock: (texture u, v, width, height, depth, tone shift, top-to-foot gradient,
# roughness). Mirrored left-side boxes share their texture and are listed once.
BEDROCK_BOXES = {
    "pauldron": (64, 0, 6, 3, 6, .2, 0, 1),
    "gauntlet": (88, 0, 4, 6, 4, 0, 0, 1),
    "belt": (104, 0, 8, 2, 4, -1.0, 0, 1),
    "brow": (104, 6, 9, 2, 1, .3, 0, 1),
    "backplate": (64, 9, 7, 8, 1, .1, 0, 1),
    "crest": (80, 10, 2, 2, 4, .3, 0, 1),
    "faceplate": (98, 10, 8, 5, 1, 0, 0, .8),
    "cheek guard": (116, 9, 1, 4, 5, 0, 0, 1),
    "chest slab": (64, 18, 7, 6, 1, .2, 0, 1),
    "sole": (80, 19, 4, 2, 4, -1.4, 0, 1),
    "boot cuff": (96, 19, 4, 1, 4, .2, 0, 1),
    "fauld": (112, 19, 6, 3, 1, 0, 0, 1),
    "pauldron lame": (112, 23, 1, 3, 5, 0, 0, 1),
    "tasset": (64, 25, 5, 4, 1, 0, 0, 1),
    "toe cap": (76, 25, 5, 2, 1, .1, 0, 1),
    "knee": (88, 25, 4, 3, 1, .3, 0, 1),
    "knuckles": (98, 24, 4, 2, 1, .2, 0, 1),
    "boulder": (32, 0, 3, 2, 3, -.2, .6, 1.6),
    "gauntlet ridge": (32, 5, 1, 4, 2, .4, 0, 1),
    "boulder top": (44, 0, 2, 2, 2, 0, .6, 1.6),
    "crest base": (38, 5, 4, 1, 6, .1, 0, 1),
}
GEM = (56, 16, 2, 2, 1)  # the jade on the chest and on the belt


def rock(t):
    t = max(0.0, min(len(ROCK) - 1.0, t))
    i = min(int(t), len(ROCK) - 2)
    return mix(ROCK[i], ROCK[i + 1], t - i)


def slab(px, rect, kind, rng, shift=0.0, grad=0.0, rough=1.0):
    """A cut stone slab on one face: Rime's bevel (lit top and left edges, shadowed foot and right) over rough rock,
    pitted, with a few pale flecks. Slightly darker than the ice, so the jade reads against it."""
    fx, fy, fw, fh = rect
    for j in range(fh):
        for i in range(fw):
            t = TONE[kind] - .2 + shift
            if fh > 1 and j == 0:
                t += 1.1
            if fh > 1 and j == fh - 1:
                t -= 1.6
            if fw > 2 and i == 0:
                t += .5
            if fw > 2 and i == fw - 1:
                t -= .9
            if grad and fh > 1:
                t += grad * (.5 - j / (fh - 1))
            t += rng.uniform(-.25, .25) * rough
            r = rng.random() if fw * fh > 12 else 1  # pits on a small plate read as eyes
            if r < .07 * rough:
                t -= .8  # a pit
            elif r < .11 * rough:
                t += .5  # a fleck
            px[fy + j][fx + i] = rock(t) + [255]


def slate(px, rect, rng):
    """Dark deepslate between the slabs: small tiles in staggered rows with black joints, each tile's top-left corner
    catching the light (the stone answer to Rime's mail)."""
    fx, fy, fw, fh = rect
    for j in range(fh):
        for i in range(fw):
            off = (j // 3) % 2
            if j % 3 == 2 or (i + off) % 3 == 2:
                c = SLATE[0]
            elif (i + off) % 3 == 0 and j % 3 == 0:
                c = SLATE[3]
            else:
                c = SLATE[2] if rng.random() > .3 else SLATE[1]
            px[fy + j][fx + i] = c + [255]


def stone_band(px, u, v, w, h, d, r0, r1, rng, shift=0.0):
    """A slab wrapped round a body part's four sides, from row r0 to r1 of the part."""
    for kind, (fx, fy, fw, fh) in zip(KINDS, faces(u, v, w, h, d)):
        if kind in ("top", "bottom"):
            continue
        slab(px, (fx, fy + r0, fw, r1 - r0 + 1), kind, rng, shift)


def joint(px, x0, x1, y):
    """A dark joint across a face, from x0 to x1 on row y: the slab is two cut pieces."""
    for x in range(x0, x1 + 1):
        px[y][x] = mix(ROCK[0], SLATE[0], .5) + [255]


def walk(rng, w, h, x, y, down=True, turn=.35):
    """A seam's pixels across a w x h face from (x, y), always four-connected (a sideways step adds the pixel beside,
    never a diagonal), down the face or, with down False, across it."""
    pts = []
    while 0 <= x < w and 0 <= y < h:
        pts.append((x, y))
        if rng.random() < turn:
            if down:
                nx = x + rng.choice((-1, 1))
                if 0 <= nx < w:
                    x = nx
                    pts.append((x, y))
            else:
                ny = y + rng.choice((-1, 1))
                if 0 <= ny < h:
                    y = ny
                    pts.append((x, y))
        if down:
            y += 1
        else:
            x += 1
    return pts


def seam(px, glow, fx, fy, pts):
    """Jade running through the stone at the given points of the face at (fx, fy); the glow pass lights it."""
    for x, y in pts:
        px[fy + y][fx + x] = JADE[2] + [255]
        glow[fy + y][fx + x] = SEAM_ADD + [255]


def bedrock():
    """Bedrock Mail's texture and its glow (black but the eyes, the gems and the seams)."""
    rng = random.Random(9031)
    px = blank()
    glow = [[[0, 0, 0, 255] for _ in range(W)] for _ in range(H)]

    # The helm: stone all round, a joint across each side and two round the back, a seam down each side and the back.
    box(px, *HELM, lambda kind, rect: slab(px, rect, kind, rng, .1))
    right, left, back = faces(*HELM)[2], faces(*HELM)[4], faces(*HELM)[5]
    for fx, fy, fw, fh in (right, left):
        joint(px, fx, fx + fw - 1, fy + 4)
    joint(px, back[0], back[0] + 7, back[1] + 3)
    joint(px, back[0], back[0] + 7, back[1] + 6)
    seam(px, glow, right[0], right[1], walk(rng, 8, 4, 5, 0))
    seam(px, glow, left[0], left[1], walk(rng, 8, 4, 2, 0))
    seam(px, glow, back[0], back[1], walk(rng, 8, 3, 4, 0))

    # The body: deepslate, a slab over the chest (the 3D one lies on it) and a longer one down the back.
    box(px, *CHEST, lambda kind, rect: slate(px, rect, rng))
    slab(px, faces(*CHEST)[0], "top", rng)
    for kind, (fx, fy, fw, fh) in zip(KINDS, faces(*CHEST)):
        if kind == "front":
            slab(px, (fx, fy, fw, 7), kind, rng, -.3)
        elif kind == "back":
            slab(px, (fx, fy, fw, 9), kind, rng)
            joint(px, fx, fx + fw - 1, fy + 4)

    # Arms: deepslate between a shoulder slab and the fist; the gauntlet covers the forearm.
    box(px, *ARM, lambda kind, rect: slate(px, rect, rng))
    slab(px, faces(*ARM)[0], "top", rng)
    slab(px, faces(*ARM)[1], "bottom", rng, -.8)
    stone_band(px, *ARM, 0, 3, rng)
    stone_band(px, *ARM, 10, 11, rng, -.5)

    # Leggings: a thigh slab and a knee slab over deepslate.
    box(px, *LEGGING, lambda kind, rect: slate(px, rect, rng))
    stone_band(px, *LEGGING, 0, 2, rng)
    stone_band(px, *LEGGING, 5, 7, rng, .2)

    # The leggings' waist: only the belt's rows, like Rime's.
    for kind, (fx, fy, fw, fh) in zip(KINDS, faces(*WAIST)):
        if kind == "top":
            continue
        slate(px, (fx, fy, fw, fh) if kind == "bottom" else (fx, fy + 8, fw, 4), rng)

    # Boots: stone from the cuff down, heavier than Rime's, and a dark sole; nothing above the shin.
    stone_band(px, *BOOT, 6, 11, rng)
    joint(px, faces(*BOOT)[3][0], faces(*BOOT)[3][0] + 3, faces(*BOOT)[3][1] + 9)
    slab(px, faces(*BOOT)[1], "bottom", rng, -1.5)

    for name, (u, v, w, h, d, shift, grad, rough) in BEDROCK_BOXES.items():
        box(px, u, v, w, h, d, lambda kind, rect: slab(px, rect, kind, rng, shift, grad, rough))

    def face(name, kind):
        u, v, w, h, d = BEDROCK_BOXES[name][:5]
        return faces(u, v, w, h, d)[KINDS.index(kind)]

    # The faceplate (8 x 5): a dark eye slit on its top row under the brow, an eye glowing either side of the nose,
    # and a lit ridge down the middle.
    fx, fy, fw, fh = face("faceplate", "front")
    for x in range(fw):
        px[fy][fx + x] = SLATE[0] + [255]
    for x, k in ((1, .7), (2, 1), (5, 1), (6, .7)):
        px[fy][fx + x] = mix(JADE[1], JADE[4], k) + [255]
        glow[fy][fx + x] = mix([0, 0, 0], JADE_ADD, k) + [255]
    for y in range(1, fh):
        for x in (3, 4):
            px[fy + y][fx + x] = rock(4.3 - .3 * y) + [255]
    # The brow's underside throws a shadow on the slit.
    fx, fy, fw, fh = face("brow", "bottom")
    for x in range(fw):
        px[fy][fx + x] = ROCK[0] + [255]

    # Seams, few and thin (more read as green paint): from the gem across the chest slab, down the backplate, across
    # each pauldron and down the front of each gauntlet and boot.
    fx, fy, fw, fh = face("chest slab", "front")
    seam(px, glow, fx, fy, [(3, 4), (3, 5), (4, 1), (4, 0), (2, 3), (1, 3), (1, 4)])
    fx, fy, fw, fh = face("backplate", "back")
    seam(px, glow, fx, fy, walk(rng, fw, fh, 3, 0))
    joint(px, fx, fx + fw - 1, fy + 5)
    fx, fy, fw, fh = face("pauldron", "top")
    seam(px, glow, fx, fy, walk(rng, fw, fh, 0, 2, down=False))
    fx, fy, fw, fh = face("gauntlet", "front")
    seam(px, glow, fx, fy, walk(rng, fw, 4, 2, 0))
    joint(px, fx, fx + fw - 1, fy + 4)
    fx, fy, fw, fh = faces(*BOOT)[3]
    seam(px, glow, fx, fy, walk(rng, fw, 10, 1, 7))

    # The gems: jade, opaque, the front brightest.
    for kind, (fx, fy, fw, fh) in zip(KINDS, faces(*GEM)):
        for y in range(fy, fy + fh):
            for x in range(fx, fx + fw):
                px[y][x] = (JADE[4] if kind == "front" else JADE[3]) + [255]
                glow[y][x] = (JADE_ADD if kind == "front" else mix(JADE_ADD, [0, 0, 0], .4)) + [255]
    return px, glow


# ---------------------------------------------------------------------------------------------------------------------
# Cracks
# ---------------------------------------------------------------------------------------------------------------------

RIME_CRACKS = STONE_RECTS + faces(*BOOT) + faces(*WAIST) + [f for (u, v, w, h, d, _, _) in RIME_BOXES.values() for f in faces(u, v, w, h, d)]
BEDROCK_CRACKS = [f for b in BOXES for f in b] + faces(*BOOT) + faces(*WAIST) + [f for (u, v, w, h, d, *_) in BEDROCK_BOXES.values() for f in faces(u, v, w, h, d)]


# Rime's cracks: near-black lines with a pale lip. Stone's: a warm dark line with a lip of pale stone, dimmer (white lips
# on stone read as a black-and-white checker).
ICE_CRACK = ([22, 26, 34, 245], [236, 244, 250, 170])
STONE_CRACK = ([26, 20, 17, 240], [196, 184, 168, 110])


def crack(stage, armour_px, rects, colours=ICE_CRACK):
    """Cracks that grow with wear: stage 1 is one short crack a face, 2 runs it across and branches it, 3 adds a second
    crack across the face. Each stage keeps the one before, so swapping textures only ever adds lines."""
    line, lip = colours
    rng = random.Random(2203)
    px = blank()

    def mark(x, y, fx, fy, fw, fh):
        if not (fx <= x < fx + fw and fy <= y < fy + fh):
            return False
        px[y][x] = list(line)
        # A pale lip on the lit side, so the crack reads as cut into the plate on ice and on stone alike.
        for dx, dy in ((1, 0), (0, -1)):
            nx, ny = x + dx, y + dy
            if fx <= nx < fx + fw and fy <= ny < fy + fh and px[ny][nx][3] == 0:
                px[ny][nx] = list(lip)
        return True

    def run(x, y, steps, fx, fy, fw, fh, down=True):
        for _ in range(steps):
            if not mark(x, y, fx, fy, fw, fh):
                return x, y
            y += 1 if down else 0
            x += rng.choice((-1, 0, 0, 1)) if down else 1
            if not down:
                y += rng.choice((-1, 0, 0, 1))
        return x, y

    for fx, fy, fw, fh in rects:
        if fw < 3 or fh < 3:
            continue
        x0, y0 = fx + rng.randrange(fw), fy
        branch_at = rng.randrange(1, max(2, fh))
        x1, y1 = fx, fy + rng.randrange(fh)
        # Stage 1: the first crack, part way down.
        reach = max(2, fh // 2) if stage == 1 else fh + fw // 2
        x, y = x0, y0
        for i in range(reach):
            if not mark(x, y, fx, fy, fw, fh):
                break
            if stage >= 2 and i == branch_at:
                run(x + 1, y, max(2, fw // 2), fx, fy, fw, fh, down=False)
            y += 1
            x += rng.choice((-1, 0, 0, 1))
        if stage >= 3:
            run(x1, y1, fw, fx, fy, fw, fh, down=False)
    # The boots' and the waist's own boxes are bare above what they cover: no crack may hang there in the air.
    for y in range(32, 48):
        for x in range(0, 40):
            if armour_px[y][x][3] == 0:
                px[y][x] = [0, 0, 0, 0]
    return px


def main():
    rime_px = rime()
    png(out / "conjured_rime.png", rime_px)
    png(out / "conjured_rime_glow.png", rime_glow())
    bedrock_px, bedrock_glow = bedrock()
    png(out / "conjured_bedrock.png", bedrock_px)
    png(out / "conjured_bedrock_glow.png", bedrock_glow)
    for stage in (1, 2, 3):
        png(out / f"conjured_crack_{stage}.png", crack(stage, rime_px, RIME_CRACKS))
        png(out / f"conjured_bedrock_crack_{stage}.png", crack(stage, bedrock_px, BEDROCK_CRACKS, STONE_CRACK))


if __name__ == "__main__":
    main()
