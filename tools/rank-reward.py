"""Turn one tree passive into a rank reward and put a new active in its slot (December 2026).

The user asked for more actives to choose from and for passives that only make one move bigger to come from using that
move. This does the data half of that for one branch, the same way every time:

  * the passive leaves its branch and goes into the tree's "rank_perks", keeping its id (so every has(player, id) in the
    power's code still asks for it and RankPerks answers from the move's Rank), its name, description and icon;
  * the new active takes the passive's place in the branch (so every other node keeps its row, level and positional id),
    as an explicit "active": true node costing 2 points;
  * whatever required the passive (the branch's capstone) now requires the new active;
  * the new active's name and description go into en_us.json under action.heroesevolved.<id>.

Usage:
  python3 tools/rank-reward.py <spec.json>

where spec.json is a list of entries:
  [{"power": "time_manipulation", "perk": "time_manipulation_wider_seal", "move": "time_manipulation_stasis_seal",
    "rank": 3, "active": {"id": "...", "name": "...", "description": "...", "mechanic": "...", "energy": 22,
    "cooldown": 300, "icon": "minecraft:clock"}, "perk_description": "optional new wording"}]

"move" defaults to the passive's "requires", or the node above it. Run tools/balance.py afterwards: it prices the new
actives into their band and checks the unlock order. Running a spec twice is refused (the perk is already gone).
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TREES = ROOT / "src/main/resources/data/heroesevolved/skill_trees.json"
LANG = ROOT / "src/main/resources/assets/heroesevolved/lang/en_us.json"


def insert_after(lang, anchor, power, entries):
    """The language map with {@code entries} after {@code anchor}, or after the power's last action entry."""
    keys = list(lang)
    if anchor not in lang:
        own = [k for k in keys if k.startswith(f"action.heroesevolved.{power}")]
        anchor = own[-1] if own else keys[-1]
    out = {}
    for key in keys:
        out[key] = lang[key]
        if key == anchor:
            out.update(entries)
    return out


def main(spec_path):
    spec = json.loads(Path(spec_path).read_text(encoding="utf-8"))
    trees = json.loads(TREES.read_text(encoding="utf-8"))
    lang = json.loads(LANG.read_text(encoding="utf-8"))
    by_power = {t["power"]: t for t in trees}
    names = {n["name"].lower() for t in trees for lane in t["branches"] for n in lane}
    names |= {n["name"].lower() for t in trees for n in t.get("styles", [])}
    names |= {p["name"].lower() for t in trees for p in t.get("rank_perks", [])}
    names |= {v.lower() for k, v in lang.items() if k.startswith("action.heroesevolved.") and not k.endswith(".desc")}
    for entry in spec:
        power = entry["power"]
        tree = by_power[power]
        found = None
        for b, lane in enumerate(tree["branches"]):
            for row, node in enumerate(lane):
                if node.get("id", f"{power}_{b}_{row}") == entry["perk"]:
                    found = (b, row, node)
        if found is None:
            raise SystemExit(f"{power}: no passive {entry['perk']} in the tree (already moved?)")
        b, row, node = found
        if node.get("active", row == 1) or node.get("capstone") or node.get("signature"):
            raise SystemExit(f"{entry['perk']} is not a plain passive")
        lane = tree["branches"][b]
        above = lane[row - 1].get("id", f"{power}_{b}_{row - 1}") if row > 0 else ""
        requires = node.get("requires", above)
        move = entry.get("move", requires)
        new = dict(entry["active"])
        if new["name"].lower() in names:
            raise SystemExit(f"The name {new['name']} is already used: pick another")
        names.add(new["name"].lower())
        if f"action.heroesevolved.{new['id']}" in lang:
            raise SystemExit(f"The id {new['id']} is already used")
        perk = {"id": entry["perk"], "move": move, "rank": entry.get("rank", 3), "name": node["name"],
                "description": entry.get("perk_description", node["description"])}
        if "icon" in node:
            perk["icon"] = node["icon"]
        tree.setdefault("rank_perks", []).append(perk)
        active = {"id": new["id"], "name": new["name"], "description": new["description"], "active": True, "cost": 2,
                  "mechanic": new["mechanic"], "energy": new["energy"], "cooldown": new["cooldown"]}
        if requires:
            active["requires"] = requires
        # The slot's own unlock level, so the game loads the tree before balance.py next runs (balance.py writes the
        # same values by row; without them the loader's default can put this node above a later-opening one).
        for key in ("level", "power_level"):
            if key in node:
                active[key] = node[key]
        # No "role": on a tree node it marks a class Super, which balance.py prices by its meter. The menu works an
        # active's role out from its description (HeroScreen.roleOf).
        if "icon" in new:
            active["icon"] = new["icon"]
        lane[row] = active
        # Whatever needed the passive now needs the new active; a node after it that leaned on "the node above" keeps
        # doing so, and the node above is now the new active.
        for other_b, other_lane in enumerate(tree["branches"]):
            for other in other_lane:
                if other.get("requires") == entry["perk"]:
                    other["requires"] = new["id"]
        # Beside the move it was made from (not at the end of the file), so two powers changed on two branches merge.
        lang = insert_after(lang, f"action.heroesevolved.{move}.desc", power, {
            f"action.heroesevolved.{new['id']}": new["name"],
            f"action.heroesevolved.{new['id']}.desc": new["description"]})
        print(f"{power}: {node['name']} -> rank reward of {move}; {new['name']} ({new['id']}) in its place")
    TREES.write_text(json.dumps(trees, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    LANG.write_text(json.dumps(lang, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    main(sys.argv[1])
