#!/usr/bin/env python3
"""Finds the two ways a cutscene or an effect of ours can crash on what other mods (or an enchantment) put on a body.

    py -3 tools/shared-buffers.py --check     fails (exit 1) if there is any
    py -3 tools/shared-buffers.py             the same, and lists every place that draws a body

1. One VertexConsumer kept in a field and handed out for whatever isn't to be drawn. An enchanted thing is drawn into its glint's buffer
   and its own at once, and the game throws "Duplicate delegates" if they are the same object: everybody's game stopped as Sylar's blast
   burned somebody with an enchanted sword (December 29, 2026). Use `new Nowhere()` each time (client/effects/Nowhere).
2. A renderer called for a body of ours (a copy, a stand-in, somebody in a film) with nothing round it. Whatever other mods hang on a body is
   drawn with it. Use Careful.draw (client/effects/Careful), which leaves out what fails and puts the pose and the buffers right.
"""

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java"
# A consumer in a static field or an enum; one that only remembers what is written to it (BodyMap's, per call) isn't static.
KEPT = re.compile(r"\bstatic\s+(?:final\s+)?(?:[\w.]+\.)?(?:VertexConsumer|Nowhere)\s+\w+\s*=|\benum\s+\w+\s+implements\s+(?:[\w.]+\.)?VertexConsumer\b")
# `dispatcher.render(body, ...)`, `renderer.render(body, yaw, partial, ...)`, `getRenderer(body).render(...)`, `getEntityRenderDispatcher().render(...)`.
BODY = re.compile(r"(?:\b\w*[dD]ispatcher(?:\(\))?|\b(?:\w*[rR]enderer|getRenderer\(\w+(?:\(\))?\))|getRenderer\(\)\))\s*\.render\(")
# What those names also match: blocks' and items' own renderers.
OTHER = re.compile(r"getItemRenderer\(\)|getBlockRenderer\(\)|BlockEntity\w*\s*\.render\(|itemRenderer\s*\.render\(")
# Each of these has its own way of going on without what fails, or draws nothing of anybody else's.
KNOWN = {
    "client/effects/setpiece/OldLandView.java": "a block's own renderer, caught and left out from then on",
    "client/effects/setpiece/HouseView.java": "a block's own renderer, the game's own chests and beds only",
    "client/effects/setpiece/ShadeOutline.java": "an outline, caught by whoever asked for it (BROKEN)",
    "entity/client/RiftwingRenderer.java": "the game's Dragon, which wears nothing",
    "entity/client/GhostDragon.java": "the game's Dragon, which wears nothing",
}


def careful(text):
    """Where the brackets of each `Careful.draw(...)` begin and end."""
    for m in re.finditer(r"\bCareful\.draw\(", text):
        deep, at = 1, m.end()
        while deep and at < len(text):
            deep += {"(": 1, ")": -1}.get(text[at], 0)
            at += 1
        yield m.start(), at


def bodies():
    for path in sorted(JAVA.rglob("*.java")):
        text = path.read_text(encoding="utf-8")
        inside = list(careful(text))
        for m in BODY.finditer(text):
            line = " ".join(text[text.rfind("\n", 0, m.start()) + 1:text.find("\n", m.end())].split())
            if line.lstrip().startswith(("*", "//", "/*")) or OTHER.search(line) or "super.render(" in line:
                continue
            name = path.relative_to(JAVA / "com/jayptucker/heroesevolved").as_posix()
            yield name, text.count("\n", 0, m.start()) + 1, any(a < m.start() < b for a, b in inside), line


def main(argv):
    wrong = 0
    for path in sorted(JAVA.rglob("*.java")):
        text = path.read_text(encoding="utf-8")
        for m in KEPT.finditer(text):
            print(f"{path.relative_to(ROOT).as_posix()}:{text.count(chr(10), 0, m.start()) + 1}: one consumer shared by every kind of buffer. Return `new Nowhere()` each time")
            wrong += 1
    known = set()
    for name, line, careful, code in bodies():
        if name in KNOWN:
            known.add(name)
        elif not careful:
            print(f"src/main/java/com/jayptucker/heroesevolved/{name}:{line}: draws a body with nothing round it. Put it in Careful.draw: {code[:120]}")
            wrong += 1
        if "--check" not in argv:
            print(f"{'careful' if careful else KNOWN.get(name, 'NOT CAREFUL'):8.40} {name}:{line}")
    for name in sorted(set(KNOWN) - known):
        print(f"{name} draws no body now: take it off this script's list")
        wrong += 1
    return 1 if wrong else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
