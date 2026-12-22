"""Is a name for a new move free? Looks in the mod's own words and in the new powers' design pages.

    py -3 tools/effect-sketches/names.py "Flyby|Dead Stop|Bow Shock"
"""
import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent.parent
PAGES = ['aurora', 'sunborn', 'worldwalking', 'redshift', 'heavyweight', 'shade', 'duplication', 'overgrowth', 'mirage', 'entropy']
words = json.loads((ROOT / 'src/main/resources/assets/heroesevolved/lang/en_us.json').read_text(encoding='utf-8'))
pages = {p: (ROOT / 'docs' / f'{p}.md').read_text(encoding='utf-8') for p in PAGES if (ROOT / 'docs' / f'{p}.md').exists()}
taken = 0
for name in (n.strip() for n in sys.argv[1].split('|')):
    used = [k for k, v in words.items() if isinstance(v, str) and v.strip().lower() == name.lower()][:3]
    used += [f'docs/{p}.md' for p, text in pages.items() if re.search(r'\*\*[^*\n]*(?<!\w)' + re.escape(name) + r'(?!\w)[^*\n]*\*\*', text, re.I)]
    if used:
        taken += 1
        print(f'{name}: {", ".join(used)}')
print(f'{taken} taken' if taken else 'all free', f'({len(words)} entries, {len(pages)} design pages)')
