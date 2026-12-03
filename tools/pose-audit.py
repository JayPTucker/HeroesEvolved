#!/usr/bin/env python3
"""How much of the body each power gesture moves, read from the code.

    py -3 tools/pose-audit.py              a summary per power, weakest first
    py -3 tools/pose-audit.py FIRE ELECTRO every gesture whose name starts with one of these
    py -3 tools/pose-audit.py --all        every gesture
    py -3 tools/pose-audit.py --check      fail on a gesture nothing shows, or one with no pose or first-person hands
    py -3 tools/pose-audit.py --names SPEED_ WIND_   just their names, comma-separated (for -Pgestures=)

A gesture is an ArmPose. For each one this reads:
  shown   how many places in the game send it (0 is dead code: remove it everywhere)
  arms    it has a third-person pose
  legs    that pose sets the legs
  body    FightingStylePoseRenderer (or Flight's or Glacier Ride's own) turns, leans or drops the whole body
  bends   Gestures.body gives it a body of its own: the waist, hips, head and feet
  held    Gestures.HELD lists it, so it keeps its age when it is sent again
  first   it has its own first-person hands (the plain shared poses use the general one)

It reads source text, not the running game: it says which parts a gesture moves, not whether it looks good.
Photographs decide that (.claude/skills/minecraft-animation/SKILL.md).
"""
import re
import sys
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java/com/jayptucker/heroesevolved"
ENUM = JAVA / "ability/ArmPose.java"
GESTURES = JAVA / "motion/Gestures.java"
BODY = JAVA / "render/FightingStylePoseRenderer.java"
FIRST = JAVA / "client/FirstPersonArmGeometry.java"
POSERS = [JAVA / "client" / name for name in
          ("PowerArmPoses.java", "AmpPoses.java", "KineticPoses.java", "RadiationPoses.java")]
# Files that only read or draw a gesture: naming one there does not show it to anybody.
READERS = {ENUM, GESTURES, BODY, FIRST, *POSERS, JAVA / "events/FirstPersonArmEvents.java",
           JAVA / "client/HandMotion.java", JAVA / "network/ArmPosePayload.java"}
READER_DIRS = (JAVA / "client/effects",)
# Plain shared poses: FirstPersonArmGeometry's general hold is meant for them.
PLAIN = {"ONE_HAND", "TWO_HANDS", "TWO_HANDS_STRAIN", "ARMS_RAISED", "ARMS_WIDE", "TEMPLE", "GROUND", "SINK"}
LEGS = re.compile(r"\bset\((?:lead|rear|model\.(?:right|left)Leg|outLeg|bentLeg|rightHanded \? model\.(?:right|left)Leg)"
                  r"|\bstance\(")


def code(path):
    """A Java file without its comments (a gesture named only in a comment is not used)."""
    text = path.read_text(encoding="utf-8")
    return re.sub(r"//[^\n]*", "", re.sub(r"/\*.*?\*/", "", text, flags=re.S))


def gestures():
    body = re.search(r"enum ArmPose\s*\{(.*)\}", code(ENUM), re.S).group(1)
    return re.findall(r"\b[A-Z][A-Z0-9_]+\b", body)


def cases(text, names):
    """Each `case A, B -> body` as ([names], body), keeping only labels that are gestures."""
    for label in re.finditer(r"\bcase\s+([A-Z][A-Z0-9_,\s]*?)\s*->\s*", text):
        found = [n for n in re.findall(r"[A-Z][A-Z0-9_]+", label.group(1)) if n in names]
        if found:
            yield found, text[label.end():case_end(text, label.end())]


def case_end(text, at):
    """Where a case's body ends: its closing brace, or its semicolon if it has no braces."""
    if text[at] != "{":
        return text.index(";", at) + 1
    depth = 0
    for i in range(at, len(text)):
        depth += (text[i] == "{") - (text[i] == "}")
        if depth == 0:
            return i + 1
    return len(text)


def audit():
    names = gestures()
    known = set(names)
    info = {n: dict(shown=0, arms=False, legs=False, body=False, bends=False, held=False, first=n in PLAIN) for n in names}

    for path in JAVA.rglob("*.java"):
        if path in READERS or any(folder in path.parents for folder in READER_DIRS):
            continue
        for name in re.findall(r"\bArmPose\.([A-Z][A-Z0-9_]+)\b", code(path)):
            if name in known:
                info[name]["shown"] += 1

    for path in POSERS:
        text = code(path)
        for found, body in cases(text, known):
            if body.startswith("true"):
                continue  # an owns(...) list, not a pose
            # A one-line hand-off to another method names its legs as arguments without posing them.
            handoff = not body.startswith("{") and not body.startswith("set(")
            for name in found:
                info[name]["arms"] = True
                if not handoff and LEGS.search(body):
                    info[name]["legs"] = True
    # These two set the legs for every gesture they draw, outside their own cases.
    for name in names:
        if name.startswith(("EARTH_", "SPEED_SKID_")):
            info[name]["legs"] = True
    if "PORTAL_CHANNEL" in info:  # drawn by an if, not a case: both palms and a braced stance
        info["PORTAL_CHANNEL"].update(arms=True, legs=True)

    for found, _ in cases(code(BODY), known):
        for name in found:
            info[name]["body"] = True
    # Flight and Glacier Ride pose the body and legs from their own state, in renderers of their own.
    for name in names:
        if name.startswith("FLIGHT_") or name == "CRYO_SURF":
            info[name].update(legs=True, body=True)
    text = code(GESTURES)
    held = re.search(r"\bHELD\s*=\s*EnumSet\.of\((.*?)\);", text, re.S)
    if not held:
        sys.exit(f"{GESTURES.name} no longer has HELD = EnumSet.of(...): update this script")
    for name in re.findall(r"ArmPose\.([A-Z][A-Z0-9_]+)\b", held.group(1)):
        if name in info:
            info[name]["held"] = True
    for found, _ in cases(text, known):
        for name in found:
            info[name]["bends"] = True
    # First person: its own case in the geometry class, or in a class that owns the gesture.
    for path in (FIRST, *POSERS[1:]):
        text = code(path)
        for name in re.findall(r"\b[A-Z][A-Z0-9_]+\b", text):
            if name in info:
                info[name]["first"] = True
    return names, info


def arms_alone(gesture):
    return not gesture["legs"] and not gesture["body"] and not gesture["bends"]


def tick(value):
    return "yes" if value else "-"


def table(names, info):
    print(f"{'gesture':24}{'shown':>6}  {'arms':5}{'legs':5}{'body':5}{'bends':6}{'held':5}{'first':5}")
    for n in names:
        i = info[n]
        print(f"{n:24}{i['shown']:>6}  {tick(i['arms']):5}{tick(i['legs']):5}{tick(i['body']):5}"
              f"{tick(i['bends']):6}{tick(i['held']):5}{tick(i['first']):5}")


def summary(names, info):
    groups = defaultdict(list)
    for n in names:
        groups["(plain)" if n in PLAIN or n == "PORTAL_CHANNEL" else n.split("_")[0]].append(n)
    rows = []
    for group, members in groups.items():
        live = [n for n in members if info[n]["shown"]]
        arms_only = [n for n in live if arms_alone(info[n])]
        rows.append((len(arms_only) / max(1, len(live)), len(arms_only), group, len(live), len(members) - len(live),
                     sum(info[n]["legs"] for n in live), sum(info[n]["body"] for n in live),
                     sum(info[n]["bends"] for n in live)))
    print(f"{'group':10}{'live':>6}{'arms only':>11}{'legs':>6}{'body':>6}{'bends':>7}{'dead':>6}")
    for share, only, group, live, dead, legs, body, bends in sorted(rows, reverse=True):
        print(f"{group:10}{live:>6}{only:>6} {share:>4.0%}{legs:>6}{body:>6}{bends:>7}{dead:>6}")
    live = [n for n in names if info[n]["shown"]]
    only = [n for n in live if arms_alone(info[n])]
    print(f"\n{len(names)} gestures, {len(live)} shown in play. {len(only)} of those ({len(only) / len(live):.0%}) move "
          f"only the arms: no legs and no turn of the body.")
    bends = sum(info[n]["bends"] for n in live)
    print(f"{bends} bend at the waist or move the hips, head or feet (Gestures.body)." if bends else
          "None bends at the waist or moves the hips, head or feet yet (Gestures.body is empty).")


def problems(names, info):
    for n in names:
        if not info[n]["shown"]:
            yield f"{n} is never shown: remove it from ArmPose and every class that draws it"
        if not info[n]["arms"]:
            yield f"{n} has no third-person pose"
        if not info[n]["first"]:
            yield f"{n} has no first-person hands (it falls back to the general hold)"


def main():
    args = sys.argv[1:]
    names, info = audit()
    if "--check" in args:
        found = list(problems(names, info))
        print("\n".join(found) if found else f"PASS: all {len(names)} gestures are shown, posed and have hands")
        return 1 if found else 0
    if "--names" in args:
        prefixes = tuple(a for a in args if a != "--names")
        print(",".join(n for n in names if n.startswith(prefixes)))
        return 0
    if "--all" in args:
        table(names, info)
    elif args:
        table([n for n in names if n.startswith(tuple(args))], info)
    else:
        summary(names, info)
        dead = [n for n in names if not info[n]["shown"]]
        if dead:
            print("\nNever shown: " + ", ".join(dead))
    return 0


if __name__ == "__main__":
    sys.exit(main())
