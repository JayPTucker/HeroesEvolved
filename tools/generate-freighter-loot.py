"""The Halcyon Drift's chests (dungeon/Freighter.furnish) and what an Endborn leaves (docs/relics-and-dungeons.md).

    py -3 tools/generate-freighter-loot.py

freighter_log: the first mate's log, in the torn bow where people walk in; it tells what each room will ask, as someone
who lived through it would. freighter_mess: the crew's galley. freighter_ore: her cargo, behind the last gate.
Pages stay under 236 characters so none runs off the bottom of the book (as tools/generate-ruin-loot.py).
"""
import json
from pathlib import Path

TABLES = Path(__file__).resolve().parents[1] / 'src/main/resources/data/heroesevolved/loot_table'

LOG = [
    "Day 1. Ten thousand tons of ore and a flat sea. Our navigator has the wheel, so we'll be in port by Friday. She has never once been late.",
    "Day 3. Lights came down the sky all night. One went through the bridge roof and into the ship's compass. No fire. No hole in the deck under it, either.",
    "Day 4. The navigator won't leave the compass. She says it is the only thing aboard still telling the truth. Every other compass turns to face it now.",
    "Day 5. The number one hold turned over. The hold, not the ship. The plates hum and light runs up the walls first. If you see it, look up and mind where you'll land. It doesn't hurt.",
    "The forward gate draws its power from three breakers in that hold. Two are up under the ceiling now. Whoever goes for them should wait and ride it up.",
    "Day 6. We're aground. Tall ones have come aboard. One wears a baker's coat with a name in the collar. I threw the fire bucket over it, and wet, it couldn't step away.",
    "They talk, a little. They fell out of a black hole years back. It ate their home, they say, and they know who tore it open. Those people are still falling. The tall ones mean to be here when they land.",
    "Day 7. Steam is loose in the engine room. The deck shows you where, if you look down. The navigator has wound four coils to feed the compass. Nothing touches her while they're lit.",
    "When her needle stops, one part of the deck goes gold. Stand there. I did. The others didn't look down in time.",
    "She doesn't know me. If you have come this far in, take it out of her hands. She'd want to be let go of the wheel.",
]


def item(name, weight=1, lo=1, hi=1):
    entry = {'type': 'minecraft:item', 'name': name, 'weight': weight}
    if hi > 1:
        entry['functions'] = [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': lo, 'max': hi}}]
    return entry


def pool(rolls, *entries):
    return {'rolls': rolls if isinstance(rolls, int) else {'type': 'minecraft:uniform', 'min': rolls[0], 'max': rolls[1]}, 'entries': list(entries)}


def write(name, kind, *pools):
    path = TABLES / f'{name}.json'
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps({'type': f'minecraft:{kind}', 'pools': list(pools)}, indent=2, ensure_ascii=False) + '\n', encoding='utf-8', newline='\n')


for page in LOG:
    assert len(page) <= 236, page[:40]
book = item('minecraft:written_book')
book['functions'] = [
    {'function': 'minecraft:set_book_cover', 'title': 'Log of the Halcyon Drift', 'author': 'the first mate', 'generation': 0},
    {'function': 'minecraft:set_written_book_pages', 'pages': LOG, 'mode': 'replace_all'}]
write('chests/freighter_log', 'chest', pool(1, book), pool(1, item('minecraft:water_bucket')),
      pool((2, 4), item('minecraft:bread', 4, 2, 5), item('minecraft:torch', 3, 4, 10), item('minecraft:arrow', 3, 6, 16), item('minecraft:cooked_cod', 3, 2, 4)))
write('chests/freighter_mess', 'chest',
      pool((4, 6), item('minecraft:cooked_cod', 5, 2, 6), item('minecraft:baked_potato', 5, 2, 6), item('minecraft:cooked_beef', 4, 2, 5),
           item('minecraft:golden_carrot', 2, 2, 4), item('minecraft:arrow', 3, 8, 20), item('minecraft:water_bucket', 2)),
      pool(1, item('minecraft:golden_apple', 2), item('minecraft:experience_bottle', 3, 2, 5)))
write('chests/freighter_ore', 'chest',
      pool((5, 8), item('minecraft:raw_iron', 6, 8, 20), item('minecraft:raw_copper', 6, 10, 24), item('minecraft:raw_gold', 4, 4, 12),
           item('minecraft:redstone', 4, 8, 20), item('minecraft:lapis_lazuli', 3, 6, 14), item('minecraft:coal', 3, 8, 20)),
      pool((2, 3), item('minecraft:diamond', 4, 2, 5), item('minecraft:emerald', 3, 3, 8), item('minecraft:ancient_debris', 1), item('heroesevolved:helixite_shard', 2, 1, 3)))
killed = {'condition': 'minecraft:killed_by_player'}
write('entities/endborn', 'entity',
      {**pool(1, item('minecraft:ender_pearl')), 'conditions': [killed, {'condition': 'minecraft:random_chance', 'chance': .5}]},
      {**pool((0, 2), item('minecraft:iron_nugget', 2, 1, 4), item('minecraft:copper_ingot', 2, 1, 2), item('minecraft:string', 1, 1, 2)), 'conditions': [killed]})
print('wrote the freighter chests and what an Endborn leaves')
