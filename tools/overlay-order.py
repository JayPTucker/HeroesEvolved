#!/usr/bin/env python3
"""Finds what draws over the HUD at the same event priority as the dialogue box.

    py -3 tools/overlay-order.py --check     fails (exit 1) if there is any
    py -3 tools/overlay-order.py             lists everything that draws over the HUD, in the order it is drawn

Listeners at one priority are called in the order their classes are found. A development game finds them in the order of its folders, a
packed jar in the reverse order of what is in it, so which is drawn on top changes between the two: in the jar the Dragon's film laid
its black bars over what the Dragon said, and no preview showed it (December 28, 2026). So for RenderGuiEvent.Post:

    HIGHEST, HIGH    under the box: a film's bars and fades
    NORMAL           the box alone (gui/screen/DialogueScreen.drawPassing)
    LOW, LOWEST      over the box: shut eyes, and what shuts everything out
"""

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java"
BOX = "DialogueScreen.drawPassing"
ORDER = ["HIGHEST", "HIGH", "NORMAL", "LOW", "LOWEST"]
LISTENER = re.compile(r"@(?:[\w.]+\.)?SubscribeEvent\b\s*(\([^)]*\))?(?:\s*@[\w.]+(?:\([^)]*\))?)*\s*"
                      r"(?:public\s+|private\s+|protected\s+)?static\s+void\s+(\w+)\s*\(\s*(?:final\s+)?(?:[\w]+\.)*RenderGuiEvent\.Post\s+\w+\s*\)")


def listeners():
    for path in sorted(JAVA.rglob("*.java")):
        text = path.read_text(encoding="utf-8")
        if "RenderGuiEvent.Post" not in text:
            continue
        found = list(LISTENER.finditer(text))
        # A listener written some other way would slip through unseen.
        if len(found) != len(re.findall(r"RenderGuiEvent\.Post\s+\w+\s*\)", text)):
            sys.exit(f"{path.relative_to(ROOT)}: a RenderGuiEvent.Post listener this script can't read")
        for m in found:
            priority = re.search(r"EventPriority\.(\w+)", m.group(1) or "")
            yield priority.group(1) if priority else "NORMAL", f"{path.stem}.{m.group(2)}", f"{path.relative_to(ROOT).as_posix()}:{text.count(chr(10), 0, m.start(2)) + 1}"


def main(argv):
    found = sorted(listeners(), key=lambda f: ORDER.index(f[0]))
    if "--check" not in argv:
        for priority, name, where in found:
            print(f"{priority:8} {name:32} {where}")
        return 0
    if BOX not in [name for _, name, _ in found]:
        print(f"{BOX} is gone: say in this script what draws the dialogue box now")
        return 1
    wrong = [f for f in found if (f[0] == "NORMAL") != (f[1] == BOX)]
    for priority, name, where in wrong:
        print(f"{where}: {name} draws at {priority}. Give it HIGH to be under the dialogue box, LOW to be over it (only the box is NORMAL)")
    return 1 if wrong else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
