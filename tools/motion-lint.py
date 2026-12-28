#!/usr/bin/env python3
"""Pose mistakes found with arithmetic, before any photograph (the animation skill, "How a power gets its body", step 6).

    sh tools/motion-lint.sh [POWER | GESTURE...]      dump the numbers (about 2 minutes, no photographs), then check them
    py -3 tools/motion-lint.py [--csv FILE] [--power POWER] [GESTURE...] [--all]

The game writes every gesture's numbers at every quarter tick to build/motion-preview/lint/all.csv (uitest/MotionLint:
both hands, shoulders, head and torso in third person; how much of each first-person arm is on screen and where).
This script holds the rules, so a rule changes without running the game again. Each rule is a mistake that once cost a
reshoot:

  behind   a hand up behind the back: behind the torso's back plane and higher than its own shoulder (Cryokinesis's
           frost ring: with the body folded 62 degrees and turned 30, an arm thrown back rose into the air)
  ground   a hand below the planted feet, through the floor
  face     both hands raised in front of the face with the arms crossed (Telekinesis's awakening V)
  sliver   a first-person arm with only a sliver on screen, at the edge (Cryokinesis's awakening fling, Skyfall)
  fills    the first-person arms covering more than 45% of the screen (the shared hammer's raised fists)
  sideways a first-person arm lying out across the view while the body's own hand points ahead (2.0's beams, until the user
           found them "so broken looking": a roll had swung every one of them 56 degrees outward)
  loose    the cut-off shoulder end of a first-person arm in view, so it reads as a block floating in the air (Quake's palms)

A shape that is meant (a guard with crossed forearms) goes in tools/motion-lint-expected.txt with its reason:
    CRYO_GUARD face  forearms crossed in front of the face are the guard
Exit code 1 when anything not expected is found.
"""
import csv
import math
import os
import subprocess
import sys
from collections import defaultdict

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CSV = os.path.join(ROOT, "build/motion-preview/lint/all.csv")
EXPECTED = os.path.join(ROOT, "tools/motion-lint-expected.txt")

# Thresholds, in model pixels (a block is 16) and screen units (-1 to 1).
BEHIND_PX = 3.0      # past the back plane (the torso is 4 deep, so its back is 2 behind the joint line)
ABOVE_PX = 0.5       # higher than its own shoulder joint
GROUND_PX = 1.0      # below the lower planted foot
SLIVER = 0.15        # at most this share of the arm on screen...
GLIMPSE = 0.0        # ...any of it at all (a 1% speck held in a corner read wrong: the Electro awakening)...
EDGE = 0.85          # ...and all of it past this far toward an edge
FILLS = 0.55         # share of the screen both first-person arms cover together
SIDEWAYS = 40        # degrees outward from straight ahead...
AHEAD = 0.8          # ...while the third-person arm points this much ahead (the cosine)
LOOSE = 0.15         # share of the shoulder's cut end on screen, in a 16 by 9 window
LASTS = 2.0          # a first-person sliver or a covered view counts only if it lasts this many ticks (an arm passing
                     # an edge, or a punch thrown across the view, is gone before it reads)


def rot(xr, yr, zr):
    """ModelPart's rotationZYX(z, y, x) as a 3x3 matrix (rows)."""
    cx, sx, cy, sy, cz, sz = math.cos(xr), math.sin(xr), math.cos(yr), math.sin(yr), math.cos(zr), math.sin(zr)
    rx = [[1, 0, 0], [0, cx, -sx], [0, sx, cx]]
    ry = [[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]
    rz = [[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]
    mul = lambda a, b: [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
    return mul(mul(rz, ry), rx)


def local(m, v):
    """v in the frame of rotation m (its transpose applied)."""
    return [sum(m[k][i] * v[k] for k in range(3)) for i in range(3)]


def rows(path):
    with open(path, newline="", encoding="utf-8") as f:
        for r in csv.DictReader(f):
            yield {k: (v if k == "pose" else float(v)) for k, v in r.items()}


def check(r):
    found = []
    body = rot(r["bxr"], r["byr"], r["bzr"])
    pivot = (r["bx"], r["by"], r["bz"])
    for side in "rl":
        h = (r[side + "hx"], r[side + "hy"], r[side + "hz"])
        s = (r[side + "sx"], r[side + "sy"], r[side + "sz"])
        back = local(body, [h[i] - pivot[i] for i in range(3)])[2]
        if back > 2 + BEHIND_PX and h[1] < s[1] - ABOVE_PX:
            found.append(("behind", f"{'right' if side == 'r' else 'left'} hand {back - 2:.1f} px behind the back, "
                                    f"{s[1] - h[1]:.1f} px above its shoulder"))
        if r["planted"] and h[1] > r["ground"] + GROUND_PX:
            found.append(("ground", f"{'right' if side == 'r' else 'left'} hand {h[1] - r['ground']:.1f} px under the feet"))
    up = r["rhy"] < r["rsy"] and r["lhy"] < r["lsy"]
    front = r["rhz"] < r["hz"] - 1 and r["lhz"] < r["hz"] - 1
    if up and front and r["rhx"] > r["lhx"] + 1:
        found.append(("face", f"hands crossed {r['rhx'] - r['lhx']:.1f} px in front of the face"))
    for side, name in (("fr", "right"), ("fl", "left")):
        vis = r[side + "_vis"]
        if vis <= 0:
            continue
        box = (r[side + "_minx"], r[side + "_maxx"], r[side + "_miny"], r[side + "_maxy"])
        edge = min(abs(box[0]), abs(box[1])) > EDGE or min(abs(box[2]), abs(box[3])) > EDGE
        if GLIMPSE < vis < SLIVER and edge:
            found.append(("sliver", f"first person: {vis:.0%} of the {name} arm at the edge"))
        dx, dz = r.get(side + "_dx", 0) * (1 if side == "fr" else -1), r.get(side + "_dz", 0)
        s = side[1]
        third = [r[s + "h" + a] - r[s + "s" + a] for a in "xyz"]
        ahead = -third[2] / (math.sqrt(sum(v * v for v in third)) or 1)
        out = math.degrees(math.atan2(dx, -dz)) if math.hypot(dx, dz) > .6 and vis > .1 else 0
        if SIDEWAYS < out < 120 and ahead > AHEAD:
            found.append(("sideways", f"first person: the {name} arm points {out:.0f} degrees out across the view"))
        if r.get(side + "_cap", 0) > LOOSE:
            found.append(("loose", f"first person: the cut end of the {name} arm shows"))
    if r.get("cover", 0) > FILLS:
        found.append(("fills", f"first person: the arms cover {r['cover']:.0%} of the view"))
    return found


def expected():
    out = {}
    if os.path.exists(EXPECTED):
        for line in open(EXPECTED, encoding="utf-8"):
            line = line.strip()
            if line and not line.startswith("#"):
                parts = line.split(None, 2)
                out[(parts[0], parts[1])] = parts[2] if len(parts) > 2 else ""
    return out


def power_gestures(power):
    out = subprocess.run([sys.executable, os.path.join(ROOT, "tools/pose-audit.py"), "--strip-list", power],
                         capture_output=True, text=True, env={**os.environ, "PYTHONIOENCODING": "utf-8"}).stdout
    return set(out.split())


def runs(found):
    """Split (age, text) hits into runs of consecutive quarter ticks."""
    out = []
    for hit in sorted(found):
        if out and hit[0] - out[-1][-1][0] <= .26:
            out[-1].append(hit)
        else:
            out.append([hit])
    return out


def lasting(rule, found):
    """First-person rules keep only the runs that last; the others keep every hit."""
    if rule not in ("sliver", "fills", "sideways", "loose"):
        return found
    return [hit for run in runs(found) if run[-1][0] - run[0][0] >= LASTS for hit in run]


def ranges(ages):
    """Ages in quarter ticks as short ranges: 0-1.5, 60.5."""
    out, start, last = [], None, None
    for a in sorted(ages):
        if start is None:
            start = last = a
        elif a - last <= .26:
            last = a
        else:
            out.append(f"{start:g}" if start == last else f"{start:g}-{last:g}")
            start = last = a
    if start is not None:
        out.append(f"{start:g}" if start == last else f"{start:g}-{last:g}")
    return ", ".join(out)


def main(argv):
    path, only, show_all = CSV, set(), False
    i = 0
    while i < len(argv):
        if argv[i] == "--csv":
            path = argv[i + 1]; i += 2
        elif argv[i] == "--power":
            only |= power_gestures(argv[i + 1]); i += 2
        elif argv[i] == "--all":
            show_all = True; i += 1
        elif argv[i] in ("-h", "--help"):
            print(__doc__); return 0
        else:
            only.add(argv[i]); i += 1
    if not os.path.exists(path):
        print(f"no numbers at {path}: run sh tools/motion-lint.sh first")
        return 2
    hits = defaultdict(lambda: defaultdict(list))   # pose -> rule -> [(age, text)]
    poses = set()
    for r in rows(path):
        if only and r["pose"] not in only:
            continue
        poses.add(r["pose"])
        for rule, text in check(r):
            hits[r["pose"]][rule].append((r["age"], text))
    for pose in list(hits):
        for rule in list(hits[pose]):
            hits[pose][rule] = lasting(rule, hits[pose][rule])
            if not hits[pose][rule]:
                del hits[pose][rule]
        if not hits[pose]:
            del hits[pose]
    known = expected()
    bad = 0
    for pose in sorted(hits):
        for rule, found in sorted(hits[pose].items()):
            meant = (pose, rule) in known
            if meant and not show_all:
                continue
            worst = found[len(found) // 2][1]
            tag = "expected" if meant else "CHECK"
            print(f"{tag:8} {pose:22} {rule:8} at ticks {ranges(a for a, _ in found)}: {worst}")
            bad += 0 if meant else 1
    stale = [k for k in known if k[0] in poses and k[1] not in hits.get(k[0], {})]
    for pose, rule in stale:
        print(f"stale    {pose:22} {rule:8} is in motion-lint-expected.txt but no longer found: remove it")
    print(f"{len(poses)} gestures checked: {bad} to look at" + (f", {len(stale)} stale expectations" if stale else ""))
    return 1 if bad or stale else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
