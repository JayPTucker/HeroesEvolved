"""Validate the skill catalog, menu translations and bundled voice assets (standard library only)."""
import json
import pathlib
import struct

root = pathlib.Path(__file__).resolve().parents[1]
resources = root / "src/main/resources"
assets = resources / "assets/heroesevolved"
trees = json.loads((resources / "data/heroesevolved/skill_trees.json").read_text(encoding="utf-8"))
lang = json.loads((assets / "lang/en_us.json").read_text(encoding="utf-8"))
sounds = json.loads((assets / "sounds.json").read_text(encoding="utf-8"))
expected = {"flight", "cryokinesis", "electrokinesis", "telekinesis", "telepathy",
            "regeneration", "time_manipulation", "radiation", "sonic_resonance", "superspeed", "pyrokinesis",
            "invisibility", "phasing", "empathic_mimicry", "matter_assembly", "vibe", "shapeshifting", "hydrokinesis",
            "power_amplification", "power_absorption", "aurora", "sunborn", "worldwalking", "redshift",
            "heavyweight",
            "shade",
            "overgrowth",
            "entropy",
            "duplication",
            "mirage"}
# The new world's powers (2.0): four branches, and five evolutions, each a pair of which a build learns one.
NEW = {"aurora", "sunborn", "worldwalking", "redshift",
       "heavyweight",
       "shade",
       "overgrowth", "entropy", "duplication", "mirage"}
# Old powers made again on the same kit (newpower/Remade): three branches, and evolutions too.
REMADE = {"electrokinesis", "vibe", "time_manipulation", "pyrokinesis", "hydrokinesis", "phasing", "cryokinesis", "flight", "radiation", "invisibility", "regeneration", "shapeshifting", "sonic_resonance", "superspeed", "telepathy", "matter_assembly", "telekinesis"}
assert {t["power"] for t in trees} == expected and len(trees) == len(expected)
nodes = 0
actives = 0
for tree in trees:
    assert len(tree["branches"]) == (4 if tree["power"] in NEW else 3)
    if tree["power"] in NEW | REMADE:
        forks = {node["id"]: node["rival"] for lane in tree["branches"] for node in lane if "rival" in node}
        assert len(forks) == 10 and all(forks.get(rival) == one for one, rival in forks.items()), tree["power"]
    for branch, lane in enumerate(tree["branches"]):
        assert 3 <= len([n for n in lane if not n.get("innate")]) <= 12
        for tier, node in enumerate(lane):
            nodes += 1
            assert node["name"] and node["description"]
            if node.get("active", tier == 1):
                actives += 1
                key = 'action.heroesevolved.' + node.get("id", f'{tree["power"]}_{branch}_{tier}')
                assert lang[key] == node["name"] and lang[key + ".desc"] == node["description"]
                # An innate dodge (Barrel Roll) may have no cooldown: only one under way blocks the next.
                shortest = 0 if node.get("innate") else 20
                assert 0 < node["energy"] <= 100 and shortest <= node["cooldown"] <= 1200, key
# Rank rewards (December 2026): a passive that only made one move bigger, earned by using that move to its Rank. It
# names an active tree node or a core move, keeps a name and description, and its id is no node's.
perks = 0
node_ids = {node.get("id", f'{tree["power"]}_{b}_{i}') for tree in trees for b, lane in enumerate(tree["branches"]) for i, node in enumerate(lane)}
for tree in trees:
    actives_here = {node.get("id", f'{tree["power"]}_{b}_{i}') for b, lane in enumerate(tree["branches"])
                    for i, node in enumerate(lane) if node.get("active", i == 1) and not node.get("innate")}
    for perk in tree.get("rank_perks", []):
        perks += 1
        assert perk["name"] and perk["description"] and perk["id"] not in node_ids, perk["id"]
        assert perk.get("rank", 3) in (2, 3), perk["id"]
        move = perk["move"]
        assert move in actives_here or move not in node_ids, f'{perk["id"]} rewards {move}, which is not an active'
        assert move in actives_here or f"action.heroesevolved.{move}" in lang, f'{perk["id"]} rewards {move}, which no move is'
for name in ("foretold", "revised"):
    assert len((assets / f"paintings/{name}.map").read_bytes()) == 16384
for event, definition in sounds.items():
    subtitle = definition.get("subtitle")
    if subtitle:
        assert subtitle in lang, f"Missing subtitle: {subtitle}"
    for sound in definition["sounds"]:
        name = sound if isinstance(sound, str) else sound["name"]
        if name.startswith("heroesevolved:"):
            path = assets / "sounds" / (name.split(":", 1)[1] + ".ogg")
            assert path.is_file(), f"Missing recording for {event}: {path}"
for name in ("sonic_cry", "sonic_burst", "sonic_scream"):
    data = (assets / f"sounds/ability/{name}.ogg").read_bytes()
    header = data.index(b"\x01vorbis")
    channels = data[header + 11]
    sample_rate = struct.unpack_from("<I", data, header + 12)[0]
    cursor = 0
    last_sample = 0
    while cursor < len(data):
        assert data[cursor:cursor + 4] == b"OggS", f"Invalid Ogg page in {name}"
        granule = struct.unpack_from("<Q", data, cursor + 6)[0]
        if granule != 0xFFFFFFFFFFFFFFFF:
            last_sample = max(last_sample, granule)
        count = data[cursor + 26]
        cursor += 27 + count + sum(data[cursor + 27:cursor + 27 + count])
    assert channels == 1 and sample_rate == 48000, "Positional voices must be mono"
    duration = last_sample / sample_rate
    if name == "sonic_scream":
        assert 5.5 <= duration <= 6.5, "The held cry must be one continuous sound covering the five-second channel"
    else:
        assert 0.5 <= duration <= 2.5
    print(f"PASS: {name}: mono Vorbis, {duration:.2f}s, {len(data):,} bytes")
credits = (assets / "sounds/ability/sonic_credits.txt").read_text(encoding="utf-8")
assert "No recordings" in credits and "generate-sonic-audio.py" in credits, "Sonic sounds must be the original synthesized set"

# Every skill lookup in the code must name a node that exists, or buying that node silently does nothing.
import re
ids = {node.get("id", f'{tree["power"]}_{b}_{i}') for tree in trees for b, lane in enumerate(tree["branches"]) for i, node in enumerate(lane)}
# A rank reward is asked for with has() as a node is (RankPerks answers it from the move's Rank).
ids |= {perk["id"] for tree in trees for perk in tree.get("rank_perks", [])}
source = pathlib.Path(__file__).resolve().parents[1] / "src/main/java"
lookups = 0
for java in source.rglob("*.java"):
    text = java.read_text(encoding="utf-8")
    # These services' local has() helpers add a prefix; direct full ids remain valid too.
    prefix = {"telekinesis": "telekinesis_", "assembly": "matter_assembly_", "aurora": "aurora_", "sunborn": "sunborn_", "worldwalking": "worldwalking_",
              "redshift": "redshift_",
              "heavyweight": "heavyweight_",
              "shade": "shade_",
              "overgrowth": "overgrowth_",
              "entropy": "entropy_",
              "duplication": "duplication_",
              "mirage": "mirage_", "electro": "electrokinesis_",
              "pyro": "pyrokinesis_", "vibe": "vibe_",
              "time": "time_manipulation_"}.get(java.parent.name, "")
    for match in re.finditer(r'\bhas\(\s*[\w.()]+\s*,\s*"([a-z0-9_]+)"\s*\)', text):
        key = match.group(1)
        full = key if key.startswith(prefix) else prefix + key
        line = text[:match.start()].count("\n") + 1
        assert full in ids, f"{java.relative_to(source)}:{line} checks skill '{key}', which no skill tree defines"
        lookups += 1

# Minecraft rejects a resource path with anything outside [a-z0-9/._-] and logs an error on every launch: three sound
# folders' CREDITS.txt did (December 2026). Everything under assets/ and data/ must be a valid path.
valid = re.compile(r"[a-z0-9/._-]+")
bad = [str(path.relative_to(resources)) for kind in ("assets", "data") for namespace in (resources / kind).iterdir()
       for path in namespace.rglob("*") if path.is_file() and not valid.fullmatch(path.relative_to(namespace).as_posix())]
assert not bad, f"Resource paths Minecraft rejects (use lowercase letters, digits, / . _ -): {bad}"
print(f"PASS: {nodes} skill nodes, {actives} optional actions, {perks} rank rewards, {lookups} skill lookups, all custom sound files/subtitles and voice provenance; every resource path is valid.")
