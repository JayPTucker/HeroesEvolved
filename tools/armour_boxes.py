"""Worn armour's boxes, read from the Java that builds them (client/ArmourBoxes' calls: one, twin, pair), so a texture
generator never repeats a list; and a quick look at the result with no game open.

    from armour_boxes import read, look
    boxes = read("client/ore/OreArmourModels.java", "polariteOuter")   # name -> Box, and stops if two share texture

    py -3 tools/armour_boxes.py client/ore/OreArmourModels.java polarite out.png    (needs Pillow and numpy)

The look draws <name>Outer and <name>Inner with their textures on a plain body from the front, the side, the back and a
quarter. It is for the rounds between two photographs: only the game shows the real light (the armor skill, "Photograph it").
"""
import collections
import math
import pathlib
import re
import sys

root = pathlib.Path(__file__).resolve().parents[1]
java = root / "src/main/java/com/jayptucker/heroesevolved"
armour = root / "src/main/resources/assets/heroesevolved/textures/models/armor"
AW, AH = 128, 64
VANILLA = {"head": (0, 0, 8, 8, 8), "body": (16, 16, 8, 12, 4), "arm": (40, 16, 4, 12, 4), "leg": (0, 16, 4, 12, 4)}
# Where each part hangs, and its own box in it (pixels, y down).
PIVOTS = {"head": (0, 0, 0), "body": (0, 0, 0), "right_arm": (-5, 2, 0), "left_arm": (5, 2, 0), "right_leg": (-1.9, 12, 0), "left_leg": (1.9, 12, 0)}
PARTS = {"head": (-4, -8, -4), "body": (-4, 0, -2), "right_arm": (-3, -2, -2), "left_arm": (-1, -2, -2), "right_leg": (-2, 0, -2), "left_leg": (-2, 0, -2)}

Box = collections.namedtuple("Box", "how part name u v x y z w h d gx gy gz pose")
CALL = re.compile(r'\b(one|twin|pair)\((\w+), "(\w+)", ([^;]*)\);')


def number(text):
    return float(text.strip().rstrip("F"))


def body_of(path, method):
    src = (java / path).read_text(encoding="utf-8")
    start = src.index(f" {method}(")
    return src[start:src.index("LayerDefinition.create", start)]


def read(path, method):
    """name -> Box for every detail in one layer method. Stops if two (the vanilla parts included) paint the same pixel."""
    out, used = {}, {}
    for how, part, name, rest in CALL.findall(body_of(path, method)):
        pose = (0,) * 6
        at = re.search(r",\s*at\(([^)]*)\)", rest)
        if at:
            pose = tuple(number(a) for a in at.group(1).split(","))
            rest = rest[:at.start()]
        n = [number(a) for a in rest.split(",")]
        n += [0] * (11 - len(n))
        out[name] = Box(how, part, name, int(n[0]), int(n[1]), *n[2:5], int(n[5]), int(n[6]), int(n[7]), *n[8:11], pose)
    for label, (u, v, w, h, d) in {**VANILLA, **{b.name: (b.u, b.v, b.w, b.h, b.d) for b in out.values()}}.items():
        for x, y, fw, fh in faces(u, v, w, h, d).values():
            for yy in range(y, y + fh):
                for xx in range(x, x + fw):
                    if not (0 <= xx < AW and 0 <= yy < AH):
                        raise SystemExit(f"{method}: {label} runs off the texture at {xx},{yy}")
                    other = used.setdefault((xx, yy), label)
                    if other != label:
                        raise SystemExit(f"{method}: {label} and {other} share texture at {xx},{yy}")
    return out


def faces(u, v, w, h, d):
    """As generate-suit-textures.faces: face -> (x, y, width, height)."""
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


def rect(box, face):
    return faces(box.u, box.v, box.w, box.h, box.d)[face]


def inflation(path, method):
    """head, body, arms and legs: how far the thin base stands off."""
    m = re.search(r"mesh\(([^)]*)\)", body_of(path, method))
    return [number(a) for a in m.group(1).split(",")]


# ---------------------------------------------------------------- the look

def rotation(xr, yr, zr):
    import numpy as np
    x, y, z = (math.radians(a) for a in (xr, yr, zr))
    rx = np.array([[1, 0, 0], [0, math.cos(x), -math.sin(x)], [0, math.sin(x), math.cos(x)]])
    ry = np.array([[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]])
    rz = np.array([[math.cos(z), -math.sin(z), 0], [math.sin(z), math.cos(z), 0], [0, 0, 1]])
    return rz @ ry @ rx


def solids(path, stem, pieces=("head", "body", "arms", "legs", "boots")):
    """Every box to draw: (texture stem or colour, u, v, w, h, d, corner, inflation, part pivot, pose, mirrored)."""
    skin = {"head": (196, 150, 118), "body": (62, 92, 120), "right_arm": (196, 150, 118), "left_arm": (196, 150, 118), "right_leg": (56, 56, 70), "left_leg": (56, 56, 70)}
    out = []
    for part, corner in PARTS.items():
        w, h, d = (8, 8, 8) if part == "head" else (8, 12, 4) if part == "body" else (4, 12, 4)
        out.append((skin[part], 0, 0, w, h, d, corner, (0, 0, 0), PIVOTS[part], (0,) * 6, False))
    for layer, method, shown in ((2, stem + "Inner", {"legs": ("body", "right_leg", "left_leg")}),
                                 (1, stem + "Outer", {"head": ("head",), "body": ("body",), "arms": ("right_arm", "left_arm"), "boots": ("right_leg", "left_leg")})):
        parts = [p for piece, ps in shown.items() if piece in pieces for p in ps]
        base = dict(zip(("head", "body", "arm", "leg"), inflation(path, method)))
        for part in parts:
            kind = part.split("_")[-1]
            u, v, w, h, d = VANILLA[kind]
            out.append((layer, u, v, w, h, d, PARTS[part], (base[kind],) * 3, PIVOTS[part], (0,) * 6, part.startswith("left")))
        for b in read(path, method).values():
            names = {"head": ["head"], "body": ["body"], "rightArm": ["right_arm"], "leftArm": ["left_arm"], "rightLeg": ["right_leg"], "leftLeg": ["left_leg"]}
            limbs = [("right_" + "arm", False), ("left_" + "arm", True)] if b.part == "arms" else [("right_leg", False), ("left_leg", True)] if b.part == "legs" \
                else [(names[b.part][0], False)] + ([(names[b.part][0], True)] if b.how == "twin" else [])
            for part, mirrored in limbs:
                if part not in parts:
                    continue
                x, pose = b.x, b.pose
                if mirrored:
                    x, pose = -b.x - b.w, (-pose[0], pose[1], pose[2], pose[3], -pose[4], -pose[5])
                out.append((layer, b.u, b.v, b.w, b.h, b.d, (x, b.y, b.z), (b.gx, b.gy, b.gz), PIVOTS[part], pose, mirrored))
    return out


def look(path, stem, file, glow=1.0, pieces=("head", "body", "arms", "legs", "boots"), name=None, scale=15, glows=None):
    import numpy as np
    from PIL import Image
    name = name or stem
    tex = {}
    for layer in (1, 2):
        base = np.asarray(Image.open(armour / f"{name}_layer_{layer}.png").convert("RGBA")).astype(float)
        lit = armour / f"{glows or name + '_glow'}_layer_{layer}.png"
        tex[layer] = (base, np.asarray(Image.open(lit).convert("RGBA")).astype(float) if lit.exists() else None)
    boxes, views = solids(path, stem, pieces), []
    light = np.array([-.35, -.8, -.5]) / np.linalg.norm([-.35, -.8, -.5])
    for yaw, pitch in ((0, 6), (90, 4), (180, 8), (-35, 14)):
        view = rotation(pitch, 0, 0) @ rotation(0, yaw, 0)
        W, H = 26 * scale, 40 * scale
        depth, image = np.full((H, W), 1e9), np.zeros((H, W, 3)) + (112, 128, 146)
        for t, u0, v0, w, h, d, corner, grow, pivot, pose, mirrored in boxes:
            lo = np.array(corner, float) - grow
            hi = np.array(corner, float) + (w, h, d) + np.array(grow)
            turn, moved = rotation(*pose[3:]), np.array(pose[:3], float)
            sides = {
                "top": ((0, 0, 1), (1, 0, 0), (0, 0, -1), (0, -1, 0)), "bottom": ((0, 1, 1), (1, 0, 0), (0, 0, -1), (0, 1, 0)),
                "right": ((0, 0, 1), (0, 0, -1), (0, 1, 0), (-1, 0, 0)), "left": ((1, 0, 0), (0, 0, 1), (0, 1, 0), (1, 0, 0)),
                "front": ((0, 0, 0), (1, 0, 0), (0, 1, 0), (0, 0, -1)), "back": ((1, 0, 1), (-1, 0, 0), (0, 1, 0), (0, 0, 1))}
            for face, (start, su, sv, normal) in sides.items():
                size = hi - lo
                o, a, b, n = lo + np.array(start) * size, np.array(su) * size, np.array(sv) * size, np.array(normal, float)
                if mirrored:  # the box turned over left to right, texture and all
                    o, a, n = o * 1.0, a * 1.0, n * 1.0
                    o[0], a[0], n[0] = lo[0] + hi[0] - o[0], -a[0], -n[0]
                    b = b * 1.0
                    b[0] = -b[0]
                o, a, b, n = view @ (turn @ o + moved + pivot), view @ (turn @ a), view @ (turn @ b), view @ (turn @ n)
                m = np.array([[a[0], b[0]], [a[1], b[1]]]) * scale
                det = np.linalg.det(m)
                if abs(det) < 1e-6:
                    continue
                at = np.array([W / 2 + o[0] * scale, 11 * scale + o[1] * scale])
                pts = np.array([at, at + m[:, 0], at + m[:, 1], at + m[:, 0] + m[:, 1]])
                x0, y0 = np.maximum(np.floor(pts.min(0)).astype(int), 0)
                x1, y1 = np.minimum(np.ceil(pts.max(0)).astype(int) + 1, (W, H))
                if x0 >= x1 or y0 >= y1:
                    continue
                gx, gy = np.meshgrid(np.arange(x0, x1) + .5, np.arange(y0, y1) + .5)
                inv = np.linalg.inv(m)
                s = inv[0, 0] * (gx - at[0]) + inv[0, 1] * (gy - at[1])
                q = inv[1, 0] * (gx - at[0]) + inv[1, 1] * (gy - at[1])
                inside = (s >= 0) & (s < 1) & (q >= 0) & (q < 1)
                z = o[2] + s * a[2] + q * b[2]
                shade = .52 + .5 * max(0, float(n @ light)) if n[2] < 0 else .5
                if isinstance(t, tuple):
                    colour, alpha, add = np.zeros(gx.shape + (3,)) + t, np.ones(gx.shape), 0
                else:
                    fx, fy, fw, fh = faces(u0, v0, w, h, d)[face]
                    tx, ty = np.clip((fx + s * fw).astype(int), 0, AW - 1), np.clip((fy + q * fh).astype(int), 0, AH - 1)
                    texel = tex[t][0][ty, tx]
                    colour, alpha = texel[..., :3], texel[..., 3] / 255
                    add = tex[t][1][ty, tx] if tex[t][1] is not None else None
                    add = 0 if add is None else add[..., :3] * (add[..., 3:] / 255) * glow
                inside &= (alpha > .1) & (z < depth[y0:y1, x0:x1] - 1e-4)
                depth[y0:y1, x0:x1][inside] = z[inside]
                image[y0:y1, x0:x1][inside] = np.clip(colour * shade * 1.12 + add, 0, 255)[inside]
        views.append(image)
    Image.fromarray(np.concatenate(views, 1).astype("uint8")).save(file)


if __name__ == "__main__":
    look(sys.argv[1], sys.argv[2], sys.argv[3])
