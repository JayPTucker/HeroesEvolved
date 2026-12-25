"""Makes <power>-plan.html from docs/<power>.md: the design as a page to read beside the sketches.

Run it after changing the design page:  py -3 tools/effect-sketches/plan-page.py redshift
It reads <power>.plan.json for what the page needs besides the words: the opening lines, the sketch that plays at the
top, the colours, the section links (nav: [short name, heading's id]) and which sketch shows which heading or move
(sketch: {heading or move: scene id}). It starts at the heading named by "start" and leaves out "For agents", which is
about building it. A design that is no longer waiting for the user says so with "state" and "ask", and one that belongs on
the old powers' page names its own "list" of links (old-powers.js).
"""
import html
import json
import pathlib
import re
import sys

HERE = pathlib.Path(__file__).resolve().parent
ID = sys.argv[1]
DOC = HERE.parent.parent / 'docs' / f'{ID}.md'
PLAN = json.loads((HERE / f'{ID}.plan.json').read_text(encoding='utf-8'))
SKETCH, NAV = PLAN['sketch'], PLAN['nav']
ASK = PLAN.get('ask', ['open-for-the-user', 'Go to the questions for you'])

TITLES = {'Open for the user': 'Questions for you', 'Chosen for the user': 'Chosen for you'}


def slug(text):
    return re.sub(r'[^a-z0-9]+', '-', text.lower()).strip('-')


def inline(text):
    text = html.escape(text, quote=False)
    text = re.sub(r'\[([^\]]+)\]\((https?://[^)]+)\)', r'<a href="\2">\1</a>', text)
    text = re.sub(r'\[([^\]]+)\]\([^)]+\)', r'\1', text)
    text = re.sub(r'`([^`]+)`', r'<code>\1</code>', text)
    text = re.sub(r'\*\*(.+?)\*\*', r'<b>\1</b>', text)
    return re.sub(r'(?<!\*)\*([^*]+)\*(?!\*)', r'<i>\1</i>', text)


def watch(name):
    return f' <a class="watch" href="{ID}.html#{SKETCH[name]}">Watch it</a>' if name in SKETCH else ''


def cells(line):
    return [c.strip() for c in line.strip().strip('|').split('|')]


def table(rows):
    head, body = cells(rows[0]), [cells(r) for r in rows[2:]]
    if len(head) > 5:
        # the core moves: one block a move, one cell a press
        out = []
        for row in body:
            name = row[1].strip('*')
            presses = ''.join(f'<div><dt>{inline(h)}</dt><dd>{inline(c)}</dd></div>' for h, c in zip(head[2:], row[2:]))
            out.append(f'<section class="move"><h3>{name} <small>Level {row[0]}</small>{watch(name)}</h3><dl>{presses}</dl></section>')
        return '\n'.join(out)
    th = ''.join(f'<th>{inline(h)}</th>' for h in head)
    tr = '\n'.join('<tr>' + ''.join(f'<td>{inline(c)}</td>' for c in row) + '</tr>' for row in body)
    return f'<table class="stack"><thead><tr>{th}</tr></thead><tbody>\n{tr}\n</tbody></table>'


def convert(text):
    lines, out, i, first = text.split('\n'), [], 0, True
    special = re.compile(r'(#{1,3} |\||- |\d+\. )')
    while i < len(lines):
        line = lines[i]
        if not line.strip():
            i += 1
        elif line.startswith('## ') or line.startswith('### '):
            level, name = (2, line[3:]) if line.startswith('## ') else (3, line[4:])
            if level == 2:
                out.append(('' if first else '</section>\n') + f'<section class="part" id="{slug(name)}">')
                first = False
            out.append(f'<h{level}>{inline(TITLES.get(name, name))}{watch(name)}</h{level}>')
            i += 1
        elif line.startswith('|'):
            j = i
            while j < len(lines) and lines[j].startswith('|'):
                j += 1
            out.append(table(lines[i:j]))
            i = j
        elif re.match(r'(- |\d+\. )', line):
            tag, items = ('ul' if line.startswith('- ') else 'ol'), []
            while i < len(lines) and (re.match(r'(- |\d+\. )', lines[i]) or lines[i].startswith('  ')):
                if lines[i].startswith('  '):
                    items[-1] += ' ' + lines[i].strip()
                else:
                    items.append(re.sub(r'^(- |\d+\. )', '', lines[i]))
                i += 1
            out.append(f'<{tag}>' + ''.join(f'<li>{inline(x)}</li>' for x in items) + f'</{tag}>')
        else:
            para = [line]
            i += 1
            while i < len(lines) and lines[i].strip() and not special.match(lines[i]):
                para.append(lines[i])
                i += 1
            out.append('<p>' + inline(' '.join(para)) + '</p>')
    return '\n'.join(out) + '\n</section>'


def main():
    text = DOC.read_text(encoding='utf-8').replace('\r\n', '\n')
    body = text[text.index(PLAN['start']):text.index('## For agents')]
    page = (HERE / 'plan-page.template.html').read_text(encoding='utf-8')
    nav = ''.join(f'<a href="#{to}">{name}</a>' for name, to in NAV)
    made = convert(body)
    for name, to in NAV:
        assert f'id="{to}"' in made, f'the design page has no heading for {name} (#{to})'
    fill = {'NAME': PLAN['name'], 'ID': ID, 'SEARCH': html.escape(PLAN['search']), 'SCENE': html.escape(PLAN['scene']),
            'HERO': inline(PLAN['hero']), 'LEAD': inline(PLAN['lead']), 'PLAY': json.dumps(PLAN['play']),
            'COLOURS': ';'.join(f'--{k}:{v}' for k, v in PLAN['colours'].items()), 'NAV': nav, 'BODY': made,
            'STATE': inline(PLAN.get('state', "Nothing is built: every name, number and line is a suggestion until you've looked at it.")),
            'ASK': f'<a href="#{ASK[0]}">{ASK[1]}</a>', 'LIST': PLAN.get('list', 'powers.js')}
    for key, value in fill.items():
        page = page.replace(f'@@{key}@@', value)
    assert '@@' not in page, 'the template has a placeholder nothing fills'
    unused = [name for name in SKETCH if f'#{SKETCH[name]}"' not in made]
    assert not unused, f'no heading or move is called {unused}'
    (HERE / f'{ID}-plan.html').write_text(page, encoding='utf-8', newline='\n')
    print(f'{ID}-plan.html', len(page), 'characters')


main()
