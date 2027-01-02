"""What the loot generators share: entries, pools and written books for a chest's table.

Used by tools/generate-outpost-papers.py. Pages stay under 236 characters, so none runs off the bottom of the book.
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
TABLES = ROOT / 'src/main/resources/data/heroesevolved/loot_table/chests'
PAGE = 236


def item(name, weight=1, lo=1, hi=1, extra=()):
    functions = list(extra)
    if hi > 1:
        functions.insert(0, {'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': lo, 'max': hi}})
    entry = {'type': 'minecraft:item', 'name': name, 'weight': weight}
    if functions:
        entry['functions'] = functions
    return entry


def book(title, author, *pages, weight=1):
    for page in pages:
        assert len(page) <= PAGE, f'{title}: a page of {len(page)} characters runs off the page: {page[:40]}...'
    assert len(title) <= 32, title
    return item('minecraft:written_book', weight, extra=[
        {'function': 'minecraft:set_book_cover', 'title': title, 'author': author, 'generation': 3},
        {'function': 'minecraft:set_written_book_pages', 'pages': list(pages), 'mode': 'replace_all'}])


def named(name, label, lore=None, weight=1):
    extra = [{'function': 'minecraft:set_name', 'name': label}]
    if lore:
        extra.append({'function': 'minecraft:set_lore', 'lore': [{'text': lore, 'italic': True, 'color': 'gray'}], 'mode': 'replace_all'})
    return item(name, weight, extra=extra)


def pool(entries, rolls=1, chance=None, lo=None, hi=None, name=None):
    p = {}
    if name:
        p['name'] = name
    p['rolls'] = {'type': 'minecraft:uniform', 'min': lo, 'max': hi} if lo is not None else rolls
    if chance is not None:
        p['conditions'] = [{'condition': 'minecraft:random_chance', 'chance': chance}]
    p['entries'] = entries
    return p


def write(name, pools):
    path = TABLES / f'{name}.json'
    path.write_text(json.dumps({'type': 'minecraft:chest', 'pools': pools}, indent=2) + '\n', encoding='utf-8', newline='\n')
    print('wrote', path.relative_to(ROOT))
