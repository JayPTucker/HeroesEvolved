#!/usr/bin/env python3
"""How much of the body each power gesture moves, read from the code.

    py -3 tools/pose-audit.py              a summary per power, weakest first
    py -3 tools/pose-audit.py FIRE ELECTRO every gesture whose name starts with one of these
    py -3 tools/pose-audit.py --all        every gesture
    py -3 tools/pose-audit.py --check      fail on a gesture nothing shows, or one with no pose or first-person hands
    py -3 tools/pose-audit.py --names SPEED_ WIND_   just their names, comma-separated (for -Pgestures=)
    py -3 tools/pose-audit.py --powers [phasing]       what is left to rework: every gesture each power shows, from its
                                                     own code, its techniques, its awakening and the old pose table,
                                                     split into on the rig, whole body only and arms only, with the
                                                     ones it shares and any counter that shows no gesture at all
    py -3 tools/pose-audit.py --strip-list regen     the same gestures as names, for tools/motion-strips.sh
    py -3 tools/pose-audit.py --done regen           exit 0 only when the power is finished (the skill's last check)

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
          ("PowerArmPoses.java", "AmpPoses.java", "KineticPoses.java", "RadiationPoses.java", "ForcePoses.java", "RegenPoses.java", "ShapePoses.java", "SonicPoses.java", "SpeedPoses.java", "ConjurePoses.java",
           "AbsorbPoses.java", "CutPoses.java", "UndonePoses.java", "TriesPoses.java", "AuroraPoses.java", "SunbornPoses.java", "WorldwalkingPoses.java",
           "RedshiftPoses.java",
           "HeavyweightPoses.java",
           "ShadePoses.java",
           "OvergrowthPoses.java",
           "EntropyPoses.java",
           "DuplicationPoses.java",
           "MiragePoses.java",
           "ElectroPoses.java", "PyroPoses.java", "HydroPoses.java", "CryoPoses.java", "FlightPoses.java", "VibePoses.java", "TimePoses.java",
           "RebornPoses.java",
           "TrueBluePoses.java", "RelicPoses.java")]
# Files that only read or draw a gesture: naming one there does not show it to anybody.
READERS = {ENUM, GESTURES, BODY, FIRST, *POSERS, JAVA / "events/FirstPersonArmEvents.java",
           JAVA / "client/HandMotion.java", JAVA / "network/ArmPosePayload.java"}
READER_DIRS = (JAVA / "client/effects",)
# Plain shared poses: FirstPersonArmGeometry's general hold is meant for them.
PLAIN = {"TWO_HANDS"}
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

    # Shared arms borrowed by a power's own gesture (`case FORCE_JAB -> fighting(model, ArmPose.STYLE_JAB, ...)`) are
    # shown whenever that gesture is, even if nothing sends the shared one itself any more.
    for path in POSERS:
        for found, body in cases(code(path), known):
            if body.startswith("fighting(") and any(info[n]["shown"] for n in found):
                for name in re.findall(r"\bArmPose\.([A-Z][A-Z0-9_]+)\b", body):
                    if name in known and name not in found:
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

    for name in names:  # Hiro's sword: every move from one shape function (sword/KatanaMotion, client/KatanaClient)
        if name.startswith("KATANA_"):
            info[name].update(arms=True, legs=True, first=True)
    # A Worldwalker's sword moves: the same shapes, for the names in WorldwalkingMotion.sword.
    blade = re.search(r"boolean sword\(ArmPose \w+\)\s*\{(.*?)\n    \}", code(JAVA / "worldwalking/WorldwalkingMotion.java"), re.S)
    for name in re.findall(r"\bWW_[A-Z_]+\b", blade.group(1)) if blade else ():
        if name in info:
            info[name].update(arms=True, legs=True, first=True)

    # Heavyweight's, Mirage's, Flight's, Induced Radioactivity's, Invisibility's, Regeneration's, Shapeshifting's, Sonic Resonance's and Superspeed's are scores: poses on a timeline, each begun with score(GESTURE, ...).
    for poser in ("HeavyweightPoses.java", "MiragePoses.java", "FlightPoses.java", "RadiationPoses.java", "ForcePoses.java", "RegenPoses.java", "ShapePoses.java", "SonicPoses.java", "SpeedPoses.java"):
        for name in re.findall(r"(?:\bscore\(|\bother\(SHIFT_[A-Z]+, |\bSCORES\.put\(|pose == )((?:HEAVY|MIRAGE|FLIGHT|RAD|FORCE|OPTICAL|REGEN|SHIFT|SONIC|SPEED)_[A-Z_]+)", code(JAVA / "client" / poser)):
            info[name].update(arms=True, legs=True)

    # Chapter One's three at the tracker are one reach, with the other hand, or with both: told apart by ifs, not cases.
    for name in names:
        if name.startswith("RB_TOUCH"):
            info[name].update(arms=True)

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


# A power's id (as skill_trees.json and PowerIntroService name it), its name, and its packages.
POWERS = {
    "sonic_resonance": ("Sonic Resonance", ["sonic"]),
    "superspeed": ("Superspeed", ["speed"]), "flight": ("Flight", ["flight"]),
    "regeneration": ("Regeneration", ["regeneration"]), "telekinesis": ("Telekinesis", ["telekinesis"]),
    "vibe": ("Vibe", ["vibe"]), "telepathy": ("Telepathy", ["telepathy"]),
    "space_time_manipulation": ("Space-Time", ["time"]), "shapeshifting": ("Shapeshifting", ["shapeshift"]),
    "power_amplification": ("Power Amplification", ["amplify"]), "empathic_mimicry": ("Empathic Mimicry", ["mimicry"]),
    "radiation": ("Induced Radioactivity", ["radiation"]), "matter_assembly": ("Matter Assembly", ["assembly"]),
    "invisibility": ("Invisibility", ["invisibility"]), "phasing": ("Geokinesis", ["phasing"]),
    "cryokinesis": ("Cryokinesis", ["cryo"]), "electrokinesis": ("Electrokinesis", ["electro"]),
    "pyrokinesis": ("Pyrokinesis", ["pyro"]), "hydrokinesis": ("Hydrokinesis", ["hydro"]),
    "aurora": ("Aurora", ["aurora"]), "sunborn": ("Sunborn", ["sunborn"]),
    "worldwalking": ("Worldwalking", ["worldwalking"]), "redshift": ("Redshift", ["redshift"]),
    "heavyweight": ("Heavyweight", ["heavyweight"]),
    "shade": ("Shade", ["shade"]),
    "overgrowth": ("Overgrowth", ["overgrowth"]),
    "entropy": ("Entropy", ["entropy"]),
    "duplication": ("Duplication", ["duplication"]),
    "mirage": ("Mirage", ["mirage"]),
}
# The old table of poses for actions that send none (effects/ArmPoseActions), by the start of the action's id.
ACTION_PREFIXES = {"time_": "space_time_manipulation", "temporal_": "space_time_manipulation", "telepathy_": "telepathy"}


def kind(gesture):
    return "rig" if gesture["bends"] else "whole" if gesture["legs"] or gesture["body"] else "arms"


# Left whole-body on purpose (the animation skill says why): they already read well where they are.
WHOLE_BY_DESIGN = {"SPEED_SKID_BACK", "SPEED_SKID_LEFT", "SPEED_SKID_RIGHT", "SPEED_SKID_STOP"}


def powers(names, info, only=None, mode="report"):
    """Prints each power's gestures by how much of the body they move, weakest power first."""
    import json
    known = set(names)
    used = defaultdict(lambda: defaultdict(set))  # power -> gesture -> where it comes from
    for power, (_, packages) in POWERS.items():
        for package in packages:
            for path in (JAVA / package).rglob("*.java"):
                if not path.name.endswith("Motion.java"):
                    for g in re.findall(r"ArmPose\.([A-Z][A-Z0-9_]+)\b", code(path)):
                        if g in known:
                            used[power][g].add("own")
    # Techniques: each `case "mechanic"` in ExpansionSkills belongs to the tree that lists that mechanic.
    owner = {}
    for tree in json.loads((ROOT / "src/main/resources/data/heroesevolved/skill_trees.json").read_text(encoding="utf-8")):
        for branch in tree.get("branches", []):
            for node in branch:
                for key in ("mechanic", "id"):
                    if node.get(key):
                        owner[node[key]] = tree["power"]
    for techniques in ("ExpansionSkills.java", "AdvancedTechniques.java"):
        expansion = code(JAVA / "expansion" / techniques)
        for label in re.finditer(r'case ((?:"[a-z0-9_]+"(?:,\s*)?)+)\s*->\s*', expansion):
            body = expansion[label.end():case_end(expansion, label.end())]
            for power in {owner.get(m) for m in re.findall(r'"([a-z0-9_]+)"', label.group(1))} - {None}:
                for g in re.findall(r"ArmPose\.([A-Z][A-Z0-9_]+)\b", body):
                    if g in known:
                        used[power][g].add("technique")
    # Class skills: each `case "power" ->` in SkillActionService (Electrokinesis's Arc Lance was missed without this).
    skills = code(JAVA / "skills/SkillActionService.java")
    for label in re.finditer(r'case "([a-z_]+)"\s*->\s*', skills):
        if label.group(1) in POWERS:
            for g in re.findall(r"ArmPose\.([A-Z][A-Z0-9_]+)\b", skills[label.end():case_end(skills, label.end())]):
                if g in known:
                    used[label.group(1)][g].add("class skill")
    for power, g in re.findall(r'Map\.entry\("([a-z_]+)", new Spec\([^;]*?ArmPose\.([A-Z_]+)',
                               code(JAVA / "intro/PowerIntroService.java")):
        used[power][g].add("awakening")
    for action, g in re.findall(r'Map\.entry\("([a-z_]+)", new Pose\(ArmPose\.([A-Z_]+)', code(JAVA / "effects/ArmPoseActions.java")):
        for prefix, power in ACTION_PREFIXES.items():
            if action.startswith(prefix):
                used[power][g].add("old pose table")
    sharers = defaultdict(set)
    for power, gestures in used.items():
        for g in gestures:
            sharers[g].add(power)
    rows = []
    for power, (name, packages) in POWERS.items():
        if only and only.lower() not in (power, name.lower(), *packages):
            continue
        gs = sorted(used[power])
        # A fighting style's counter (Rebound, Too Slow) easily ends up showing no gesture at all.
        silent = []
        for package in packages:
            for path in (JAVA / package).glob("*.java"):
                text = code(path)
                at = text.find("void onCounter(")
                if at >= 0:
                    body = text[text.index("{", at):case_end(text, text.index("{", at))]
                    if "ArmPose" not in body and "pose(" not in body:
                        silent.append(path.name)
        rows.append((sum(kind(info[g]) == "rig" for g in gs) / max(1, len(gs)), name, power, gs, silent))
    if mode == "strip-list":
        # Everything to photograph before a rework: the power's gestures, the shared poses it shows, its awakening.
        print(" ".join(g for _, _, _, gs, _ in rows for g in gs))
        return 0
    if mode == "done":
        left = []
        for _, name, power, gs, silent in rows:
            left += [f"{g} is {'arms only' if kind(info[g]) == 'arms' else 'whole body only'}"
                     for g in gs if kind(info[g]) != "rig" and g not in WHOLE_BY_DESIGN]
            left += [f"its counter (onCounter in {s}) shows no gesture" for s in silent]
            print(f"{name}: " + ("DONE, every gesture it shows is on the rig" if not left else "NOT DONE\n  " + "\n  ".join(left)))
        return 1 if left else 0
    for _, name, power, gs, silent in sorted(rows):
        count = {k: sum(kind(info[g]) == k for g in gs) for k in ("rig", "whole", "arms")}
        print(f"\n{name}: {len(gs)} gestures, {count['rig']} on the rig, {count['whole']} whole body only, {count['arms']} arms only")
        for k, label in (("arms", "arms only"), ("whole", "whole body only")):
            group = [g for g in gs if kind(info[g]) == k]
            if group:
                print(f"  {label}: " + ", ".join(
                    g + ("*" if len(sharers[g]) > 1 else "")
                    + (" (" + ", ".join(sorted(used[power][g] - {"own"})) + ")" if used[power][g] - {"own"} else "")
                    for g in group))
        shared = [g for g in gs if len(sharers[g]) > 1]
        if shared:
            print("  * shared with: " + "; ".join(
                f"{g} ({', '.join(POWERS[o][0] for o in sorted(sharers[g]) if o != power)})" for g in shared))
        for name_ in silent:
            print(f"  its counter (onCounter in {name_}) shows no gesture")
    if not only:
        print("\nRig = bends on the shared rig (done). Whole body only = FightingStylePoseRenderer or the power's own renderer tips"
              "\nthe model as one block. Arms only = nothing below the shoulders moves. A power is finished when nothing it shows"
              "\nis arms only, nothing is shared with a power that moves differently, and its counter shows a gesture.")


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
    for flag, mode in (("--strip-list", "strip-list"), ("--done", "done")):
        if flag in args:
            rest = [a for a in args if a != flag]
            if not rest:
                print(f"usage: py -3 tools/pose-audit.py {flag} POWER")
                return 2
            return powers(names, info, rest[0], mode)
    if "--powers" in args:
        rest = [a for a in args if a != "--powers"]
        powers(names, info, rest[0] if rest else None)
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
