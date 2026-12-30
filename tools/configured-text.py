#!/usr/bin/env python3
"""Find in-game text that types out a number a server can change.

    py -3 tools/configured-text.py            list every suspect phrase (an audit)
    py -3 tools/configured-text.py --check    fail if any is not filled from the server or allowed below

A server owner who sets time.fieldRadius to 32 must read 32 on the Between Seconds card, not the 128 typed into
en_us.json. So a text a player reads that names a configured number takes it as a translation argument, filled from
the values the server works out and sends (ConfiguredText.java, ConfiguredTextPayload). The same goes for a held
power's stamina a second, which the server's staminaCostScale multiplies.

How it finds them:
- Config. It reads every option in HeroesEvolvedConfig.java (its key and default) and turns each into the phrases a
  text would use for that default, from the option's name: a ...Radius, ...Range or ...Distance of 128 is
  "128 blocks"; ...Seconds or ...Ticks is "10 seconds" (or "ten seconds"; 60 is "a minute"); ...Minutes, ...Days,
  ...PowerLevel and ...Chance the same way. A phrase counts only where the text is about that option: its key or the
  sentence holding the number names one of the option's subject words (its section and the words of its name, e.g.
  "time", "field"; SUBJECTS adds more).
- Balance. Every action in power_balance.json with a drain (stamina a second) or a per-block cost: its number stated
  as "N stamina a second" (or "per block") in that action's own description.
It reads en_us.json and the skill tree descriptions in skill_trees.json.

It also checks ConfiguredText's table: every filled key exists and has as many placeholders as values (a Guide entry's
start at %15$s, after the 14 key names GuideScreen.text passes).

A flagged phrase that is not that option (another radius that happens to be 128 too) goes into ALLOWED with the reason.
Otherwise fill it: put %s (%15$s in a Guide entry) in the text, add a value("<config key>", ...) to ConfiguredText if
there is none, and list it under the key in its fill(...) lines.
"""

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CONFIG = ROOT / "src/main/java/com/jayptucker/heroesevolved/config/HeroesEvolvedConfig.java"
LANG = ROOT / "src/main/resources/assets/heroesevolved/lang/en_us.json"
TREES = ROOT / "src/main/resources/data/heroesevolved/skill_trees.json"
BALANCE = ROOT / "src/main/resources/data/heroesevolved/power_balance.json"
ARGS = ROOT / "src/main/java/com/jayptucker/heroesevolved/ability/ConfiguredText.java"
GUIDE_KEYS = 14  # GuideScreen.text's key names, %1$s..%14$s

# Extra words that show a text is about an option, beyond its section and the words of its name.
SUBJECTS = {
    "time.fieldRadius": ["slow", "stop", "still world", "between seconds"],
    "time.perceptionRadius": ["perception", "speedster"],
    "time.secondSelfSeconds": ["other you", "second you", "second_self"],
    "sylar.noticePowerLevel": ["watched", "sylar"],
    "eclipse.daysApart": ["eclipse"],
    "meteors.greatTicks": ["great", "meteor"],
    "formula.doseWaitDays": ["dose", "formula"],
    "shanti.immunityDays": ["shanti", "strain", "cure"],
    "mobs.levelScalingStrength": ["monster", "keeps pace"],
}

# (text key or skill node id, config key): why the number there is not that option. Each was read in full. A skill
# node id stands for its action.heroesevolved.<id>.desc too.
ALLOWED = {
    ("action.heroesevolved.radiation_hot_landing.desc", "flight.safeLandingSeconds"): "how long the slam's own ground stays hot, a constant (and safeLandingSeconds is unused)",
    ("radiation_hot_landing", "flight.safeLandingSeconds"): "the same ground",
    ("jei.heroesevolved.info.eclipse_cores", "sylar.fightMinutes"): "how long an Inheritance Core rests (ore/Inheritance.RESTS), a constant",
    ("jei.heroesevolved.info.eclipse_cores", "progression.mobKillWindowTicks"): "the same rest",
    ("guide.heroesevolved.growth.9", "time.fieldRadius"): "MobScaling.REACH, a constant: the players a monster counts",
    ("guide.heroesevolved.growth.9", "time.perceptionRadius"): "MobScaling.REACH, a constant",
    ("guide.heroesevolved.combat.5", "awakening.combatWindowSeconds"): "switching class out of combat, a constant",
    ("vibe_1_1", "awakening.combatWindowSeconds"): "a Breach window lasts its own ten seconds",
    ("sonic_vault", "flight.safeLandingSeconds"): "Sonic's own landing window (and safeLandingSeconds is unused)",
    ("hydro_rain_call", "time.stopLevel3DurationSeconds"): "the rain cloud's own twenty seconds ('stop burning')",
    ("ability.heroesevolved.regeneration.passive", "regeneration.healIntervalTicks"): "how long a wound takes to shut (RegenGeometry.CLOSES), a constant",
    ("action.heroesevolved.regeneration_blood_gift.desc", "regeneration.healIntervalTicks"): "how long they can't see (RegenGeometry.BLIND), a constant",
    ("action.heroesevolved.regeneration_second_wind.desc", "regeneration.healIntervalTicks"): "how long they're down that once (RegenGeometry.SECOND_WIND), a constant",
    ("regeneration_second_wind", "regeneration.healIntervalTicks"): "the same two seconds",
    ("action.heroesevolved.regeneration_1_1.desc", "regeneration.healIntervalTicks"): "how long they run for (RegenSkills), a constant",
    ("regeneration_1_1", "regeneration.healIntervalTicks"): "the same two seconds",
    ("heavyweight_used_to_it", "time.stopLevel3DurationSeconds"): "how long a load is carried before it stops slowing (HeavyweightNodes.USED), a constant",
    ("mirage_safe_as_houses", "flight.safeLandingSeconds"): "how long the house stands (MirageGeometry), a constant (and safeLandingSeconds is unused)",
}

WORDS = {1: "one", 2: "two", 3: "three", 4: "four", 5: "five", 6: "six", 7: "seven", 8: "eight", 9: "nine", 10: "ten",
         11: "eleven", 12: "twelve", 15: "fifteen", 20: "twenty", 30: "thirty", 40: "forty", 45: "forty-five",
         50: "fifty", 60: "sixty", 80: "eighty", 90: "ninety"}
# Words in an option's name that say nothing about what it is.
GENERIC = {"level", "levels", "tier", "one", "two", "three", "four", "five", "duration", "seconds", "second", "ticks",
           "minutes", "days", "radius", "range", "distance", "chance", "energy", "cost", "cooldown", "per", "power",
           "max", "min", "maximum", "minimum", "between", "before", "in", "the", "of", "every", "interval", "time",
           "base", "amount", "total", "limit", "count", "fifth", "abilities", "enabled", "progression", "energy",
           "damage", "heal"}


def number(expr):
    expr = expr.strip().rstrip("LDdFf").replace("_", "")
    if not re.fullmatch(r"[0-9.\s*+/()-]+", expr):
        return None
    try:
        return eval(expr, {"__builtins__": {}})  # arithmetic only, checked above
    except Exception:
        return None


def options():
    """(config key, default) for every numeric option, the key with its section: time.fieldRadius."""
    text = CONFIG.read_text(encoding="utf-8")
    found, section = [], []
    for token in re.finditer(r'builder\s*\.\s*push\(\s*"([^"]+)"\s*\)|builder\s*\.\s*pop\(\s*\)'
                             r'|\.defineInRange\(\s*"([^"]+)"\s*,\s*([^,]+),'
                             r'|\b(energy|cooldown)\(\s*builder\s*,\s*"([^"]+)"\s*,\s*([^)]+)\)', text):
        if token.group(1):
            section.append(token.group(1))
        elif token.group(0).replace(" ", "").startswith("builder.pop"):
            if section:
                section.pop()
        elif token.group(2):
            value = number(token.group(3))
            if value is not None:
                found.append((".".join(section + [token.group(2)]), value))
        elif token.group(4):
            value = number(token.group(6))
            if value is not None:
                suffix = "EnergyCost" if token.group(4) == "energy" else "CooldownTicks"
                found.append((".".join(section + [token.group(5) + suffix]), value))
    return found


def show(n):
    return str(int(n)) if float(n).is_integer() else f"{n:g}"


def counted(n, units):
    out = []
    names = [show(n)] + ([WORDS[int(n)]] if float(n).is_integer() and int(n) in WORDS else [])
    for name in names:
        for unit in units:
            out.append(rf"(?<![\w.]){re.escape(name)}[ -]{unit}")
    return out


def phrases(key, value):
    """Regular expressions a text would use to state this option's default."""
    name = key.rsplit(".", 1)[-1]
    if value <= 0:
        return []
    if re.search(r"(Radius|Range|Distance)$", name):
        return counted(value, [r"blocks?\b"])
    if name.endswith(("CooldownTicks", "EnergyCost", "DrainPerSecond")):
        return []  # an action's own cost and cooldown: the card's header shows them live
    seconds = value / 20 if name.endswith("Ticks") else value if name.endswith("Seconds") else None
    if seconds is not None:
        out = counted(seconds, [r"seconds?\b"]) if seconds >= 2 else []
        if seconds == 60:
            out.append(r"\b(a|one) minute\b")
        if seconds >= 60 and seconds % 60 == 0:
            out += counted(seconds / 60, [r"minutes?\b"])
        return out
    if name.endswith("Minutes"):
        out = counted(value, [r"minutes?\b"])
        if value % 60 == 0:
            out += counted(value / 60, [r"hours?\b"])
        return out
    if name.endswith("Days"):
        return counted(value, [r"days?\b", r"Minecraft days?\b"]) if value != 1 else [r"\b(a|one) day\b"]
    if name.endswith("PowerLevel"):
        return [rf"\bLevel {show(value)}\b"]
    if name.endswith("Chance") and value < 1:
        pct = show(round(value * 100, 4))
        return [rf"\b{pct}\s?%", rf"\b{pct} percent"]
    if name.endswith("Price"):
        return counted(value, [r"emeralds?\b"])
    return []


def subjects(key):
    """The words of the option's own name (its section too when the name has none), and SUBJECTS."""
    section, name = key.rsplit(".", 1) if "." in key else ("", key)
    words = {w.lower() for w in re.findall(r"[A-Z]?[a-z]+", name) if w.lower() not in GENERIC and len(w) > 2}
    if not words and section:
        words = {w.lower() for w in re.findall(r"[A-Z]?[a-z]+", section) if w.lower() not in GENERIC}
    return sorted(words | {s.lower() for s in SUBJECTS.get(key, [])})


def lang():
    return json.loads(LANG.read_text(encoding="utf-8"))


def nodes():
    """Skill node id -> description, the ids worked out as SkillCatalog does."""
    out = {}
    for tree in json.loads(TREES.read_text(encoding="utf-8")):
        for b, lane in enumerate(tree["branches"]):
            for row, node in enumerate(lane):
                out[node.get("id", f"{tree['power']}_{b}_{row}")] = node["description"]
        for node in tree.get("styles", []):
            out[node["id"]] = node["description"]
        # A move's Rank reward keeps its old node id; SkillCatalog.Perk.description() fills it the same way.
        for perk in tree.get("rank_perks", []):
            out[perk["id"]] = perk["description"]
    return out


def texts():
    yield from lang().items()
    yield from nodes().items()


def table():
    """ConfiguredText's fills: text key -> [value names], and value constant -> name."""
    src = ARGS.read_text(encoding="utf-8")
    values = {m.group(1): m.group(2) for m in re.finditer(r'\b([A-Z][A-Z0-9_]*)\s*=\s*value\(\s*"([^"]+)"', src)}
    fills = {}
    for m in re.finditer(r'fill\(\s*"([^"]+)"((?:\s*,\s*[A-Z][A-Z0-9_]*)*)\s*\)', src):
        fills[m.group(1)] = [values.get(v.strip(), v.strip()) for v in m.group(2).split(",") if v.strip()]
    return fills


def allowed(text_key, config_key):
    m = re.fullmatch(r"action\.heroesevolved\.(.+)\.desc", text_key)
    return (text_key, config_key) in ALLOWED or (m is not None and (m.group(1), config_key) in ALLOWED)


def covered(fills, text_key, config_key):
    return any(name == config_key or name.startswith(config_key + ".") for name in fills.get(text_key, ()))


def sentence(text, start, end):
    left = max(text.rfind(". ", 0, start), text.rfind("! ", 0, start), text.rfind("? ", 0, start))
    right = min([i for i in (text.find(". ", end), text.find("! ", end), text.find("? ", end)) if i >= 0] or [len(text)])
    return text[left + 1:right + 1]


def config_problems(fills):
    found = []
    all_texts = list(texts())
    for key, value in options():
        words = subjects(key)
        for pattern in phrases(key, value):
            rx = re.compile(pattern, re.I)
            for text_key, text in all_texts:
                for m in rx.finditer(text):
                    if allowed(text_key, key) or covered(fills, text_key, key):
                        continue
                    haystack = (text_key.replace("_", " ") + " " + sentence(text, m.start(), m.end())).lower()
                    if not any(re.search(r"\b" + re.escape(w), haystack) for w in words):
                        continue
                    found.append((key, text_key, m.group(0), sentence(text, m.start(), m.end()).strip()[:220]))
    return found


def balance_problems(fills):
    found = []
    texts_by_key = dict(texts())
    for entry in json.loads(BALANCE.read_text(encoding="utf-8")):
        action = entry["action"]
        for field, unit in (("drain", r"(a|per|every) second"), ("per_block", r"(for )?(a|per|every) block")):
            if not entry.get(field):
                continue
            rx = re.compile(rf"\b{re.escape(show(entry[field]))} (extra )?stamina {unit}", re.I)
            for text_key in (f"action.heroesevolved.{action}.desc", action):
                text = texts_by_key.get(text_key)
                if text is None or allowed(text_key, f"balance.{action}") or covered(fills, text_key, f"balance.{action}"):
                    continue
                for m in rx.finditer(text):
                    found.append((f"balance.{action}.{field}", text_key, m.group(0), sentence(text, m.start(), m.end()).strip()[:220]))
    return found


def table_problems(fills):
    found = []
    language, tree_nodes = lang(), nodes()
    for key, values in fills.items():
        text = language.get(key, tree_nodes.get(key))
        if text is None:
            found.append(f"{key}: ConfiguredText fills it, but there is no such text key or skill node")
            continue
        guide = key.startswith("guide.heroesevolved.")
        placeholders = re.findall(r"%(?:(\d+)\$)?s", text)
        if guide:
            wanted = {str(GUIDE_KEYS + i + 1) for i in range(len(values))}
            have = {p for p in placeholders if p and int(p) > GUIDE_KEYS}
            if have != wanted:
                found.append(f"{key}: a Guide entry with {len(values)} configured value(s) needs exactly "
                             f"{', '.join('%' + w + '$s' for w in sorted(wanted, key=int))}; it has {sorted(have, key=int)}")
        else:
            numbered = [p for p in placeholders if p]
            count = len(placeholders) if not numbered else len(set(numbered))
            if count != len(values):
                found.append(f"{key}: {len(values)} configured value(s) but {count} placeholder(s) in the text")
    return found


def main(argv):
    check = "--check" in argv
    fills = table()
    problems = config_problems(fills) + balance_problems(fills)
    seen, unique = set(), []
    for p in problems:
        if (p[0], p[1], p[2].lower()) not in seen:
            seen.add((p[0], p[1], p[2].lower()))
            unique.append(p)
    for key, text_key, phrase, context in unique:
        print(f"{key}  <-  {text_key}: \"{phrase}\"   ({context})")
    broken = table_problems(fills)
    for line in broken:
        print(line)
    if unique:
        print(f"\n{len(unique)} text(s) type out a number the server can change. Fill it from the server"
              " (ConfiguredText's fill lines), or, if the number is something else, add it to ALLOWED in"
              " tools/configured-text.py with the reason.")
    if check:
        if not unique and not broken:
            print(f"No text types out a configured number ({sum(len(v) for v in fills.values())} filled in {len(fills)} texts).")
        return 1 if unique or broken else 0
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
