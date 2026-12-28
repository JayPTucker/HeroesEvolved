"""Is he singing the same thing again? Every line the man sings, in every piece, by its shape: how far each note is from the one before.

    py -3 -I tools/music/calls.py                       # every piece, then the shapes that come back
    py -3 -I tools/music/calls.py under_the_crown       # one piece against all the others: fails if two of its own have one shape

The user, of the first All the Way Down: "I love the vocals, but be sure we're not being repetitive with it. It doesn't need to seem like it's the same thing over and over" (December 27, 2026). It had four
calls and all four were a step up and the same step back down; so were most of the calls in most of the others. Within a piece no two may have the same shape (up, down or level, and whether it is
a step or a leap: the key and the first note don't matter, since nobody hears those), and a new piece should not begin with the shape its neighbours have.
"""
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
SEMITONES = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}


def number(note):
    return SEMITONES[note[0]] + {"#": 1, "b": -1}.get(note[1:-1], 0) + 12 * int(note[-1])


def shape(line):
    """"up", "down", "UP", "DOWN": a step (up to three half steps) or a leap, for each note after the first."""
    said = []
    for a, b in zip(line, line[1:]):
        by = number(b) - number(a)
        said.append(("up" if by > 0 else "down" if by else "same") if abs(by) <= 3 else "UP" if by > 0 else "DOWN")
    return " ".join(said) or "one note"


def lines(path):
    """The lines a piece's CALLS (and its SWELLS) have, read from its text: nothing is played."""
    text, out = open(path, encoding="utf-8").read(), []
    for name in ("CALLS", "SWELLS"):
        start = re.search(r"(?m)^%s = \[" % name, text)
        if not start:
            continue
        depth, k = 0, start.end() - 1
        while True:
            depth += (text[k] in "[(") - (text[k] in ")]")
            k += 1
            if not depth:
                break
        body = text[start.end():k - 1]
        found = re.findall(r"\[(\s*\(\"[A-G][#b]?\d\"[^\]]*)\]", body) if name == "CALLS" else re.findall(r"(\"[A-G][#b]?\d\")", body)
        out += [re.findall(r"\"([A-G][#b]?\d)\"", q) for q in found]
    return out


def main():
    pieces = {}
    for name in sorted(os.listdir(HERE)):
        if name.endswith(".py") and name != "calls.py":
            sung = lines(os.path.join(HERE, name))
            if sung:
                pieces[name[:-3]] = sung
    only, failed = sys.argv[1:], 0
    for name in only or pieces:
        seen = {}
        for line in pieces[name]:
            said = shape(line)
            others = sorted({other for other, sung in pieces.items() if other != name and any(shape(q) == said for q in sung)})
            twice = " <-- again" if said in seen else ""
            failed += bool(twice)
            seen[said] = 1
            print("%-22s %-18s %-22s in %d other pieces%s" % (name, " ".join(line), said, len(others), twice))
    if not only:
        count = {}
        for sung in pieces.values():
            for line in sung:
                count[shape(line)] = count.get(shape(line), 0) + 1
        print("\n" + "\n".join("%3d  %s" % (n, said) for said, n in sorted(count.items(), key=lambda q: -q[1])))
    return 1 if only and failed else 0


if __name__ == "__main__":
    sys.exit(main())
