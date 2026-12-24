#!/usr/bin/env python3
"""Finds clocks that stop working in an old world: a level's time (a long) with part of a tick (a float) added to it.

    py -3 tools/clock-check.py --check

In Java that sum is a float, and a float can hold parts of a tick only while the number is small. In a world 26 million ticks
old (a real one, December 2026) it moves two ticks at a time, so whatever is drawn by it moves ten times a second at any frame
rate: every cutscene's camera, every set piece. New test worlds never show it. Write one of these instead:

    getGameTime() - start + partial              the age of something: the longs are subtracted first
    getGameTime() % 24000 + partial              a wave or a shimmer that may start over
    getGameTime() + (double) partial             an absolute time, kept in a double
    FilmClock.since(start, partial)              anything a film is timed by (client/FilmClock)
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
#: A whole time, straight from the clock, plus something called partial (or the delta tracker's own call).
SUM = re.compile(r"(?:getGameTime|getDayTime)\(\)\s*\+\s*(?!\(double\))[\w.()]*?[pP]artial")
#: The same through a local: long now = ...getGameTime(); then now + partial, with nothing taken off it.
LOCAL = re.compile(r"\blong\s+(\w+)\s*=\s*[^;%-]*get(?:Game|Day)Time\(\)\s*;")


def found(path):
    text = path.read_text(encoding="utf-8")
    code = re.sub(r"//[^\n]*|/\*.*?\*/", lambda m: re.sub(r"[^\n]", " ", m[0]), text, flags=re.S)
    hits = [m.start() for m in SUM.finditer(code)]
    for name in LOCAL.finditer(code):
        # Only as far as the method it is in: the next line that closes at four spaces.
        end = code.find("\n    }", name.end())
        body = code[name.end():end if end > 0 else len(code)]
        for m in re.finditer(rf"(?<![\w.%-] )(?<![\w.%-])\b{name[1]}\s*\+\s*(?!\(double\))[\w.()]*?[pP]artial", body):
            hits.append(name.end() + m.start())
    return [(code.count("\n", 0, at) + 1, text.splitlines()[code.count("\n", 0, at)].strip()) for at in sorted(set(hits))]


def main():
    bad = 0
    for path in sorted((ROOT / "src/main/java").rglob("*.java")):
        for line, text in found(path):
            bad += 1
            print(f"{path.relative_to(ROOT).as_posix()}:{line}: {text[:180]}")
    print(f"{bad} clock(s) that stop working in an old world; see the top of tools/clock-check.py" if bad else "Every clock works in an old world")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
