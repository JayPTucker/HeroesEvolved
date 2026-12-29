#!/usr/bin/env python3
"""Where a first-person arm lands on screen, before photographing it.

    py -3 tools/first-person-aim.py SPREAD HEIGHT DEPTH PITCH YAW [ROLL]
    py -3 tools/first-person-aim.py --file poses.txt      one pose a line: name spread height depth pitch yaw [roll]

The numbers are the ones FirstPersonArmGeometry.skills (and most of its helpers) take for the main arm on the right:
translate(spread, height, depth), then yaw, pitch and roll (FirstHand.roll) in that order. The arm runs 0.625 blocks from the shoulder
to the fist, and the hand view is 70 degrees high whatever the player's FOV, in a 1100 by 800 window.

Prints the shoulder and the fist in screen units (-1 to 1 at the edges, y up, OFF when outside), how far the arm points
sideways from straight ahead, and LOOSE when the arm's cut-off shoulder end would show (the game then tips the arm about
its fist until it doesn't: FirstPersonArmGeometry.rooted). Punches and blasts want the fist in view and the arm within
about 20 degrees of straight ahead (the animation skill's rig.md, "First-person hands").
"""
import math
import sys

TAN = math.tan(math.radians(35))
ASPECT = 1100 / 800
REACH = 0.625


def arm(spread, height, depth, pitch, yaw, roll=0.0):
    p, a = math.radians(pitch), math.radians(yaw)
    # As much of the roll as the arm stands up in the view leans it; the rest turns the hand about its own length.
    r = math.radians(roll * math.cos(p) ** 2)
    d = (-math.sin(r), math.cos(r), 0.0)
    d = (d[0], d[1] * math.cos(p) - d[2] * math.sin(p), d[1] * math.sin(p) + d[2] * math.cos(p))
    d = (d[0] * math.cos(a) + d[2] * math.sin(a), d[1], -d[0] * math.sin(a) + d[2] * math.cos(a))
    shoulder = (spread, height, depth)
    fist = tuple(shoulder[i] + REACH * d[i] for i in range(3))
    return shoulder, fist, d


def screen(p):
    x, y, z = p
    if z >= -1e-3:
        return "behind the camera"
    sx, sy = x / -z / (TAN * ASPECT), y / -z / TAN
    return f"({sx:+.2f}, {sy:+.2f}){'' if abs(sx) <= 1 and abs(sy) <= 1 else ' OFF'}"


def show(name, *values):
    shoulder, fist, d = arm(*values)
    sideways = math.degrees(math.atan2(d[0], -d[2]))
    # The top edge of the shoulder's end: 2 pixels back along the arm and 2 above its middle.
    end = [shoulder[i] - d[i] * 2 / 16 for i in range(3)]
    loose = end[2] < -.05 and end[1] + 2 / 16 * abs(d[2]) > end[2] * TAN
    print(f"{name:24s} shoulder {screen(shoulder):20s} fist {screen(fist):20s} sideways {sideways:+4.0f} deg{'  LOOSE' if loose else ''}")


def main(args):
    if args[:1] == ["--file"]:
        for line in open(args[1], encoding="utf-8"):
            parts = line.split()
            if parts and not parts[0].startswith("#"):
                show(parts[0], *(float(v) for v in parts[1:]))
    elif len(args) in (5, 6):
        show("pose", *(float(v) for v in args))
    else:
        print(__doc__)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
