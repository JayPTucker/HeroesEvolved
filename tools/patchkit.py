"""Exact, all-or-nothing edits across many Java files: what every body-motion rework is made of.

Write a short script with the Write tool (never a shell heredoc: on this machine one turns "\\n" into real newlines)
that imports this, makes its edits, and ends with save():

    import sys; sys.path.insert(0, r"C:/HeroesEvolved/tools")
    from patchkit import edit, cut, rename, save
    edit("ability/ArmPose.java", ("    KINETIC_CLENCH\\n}", "    KINETIC_CLENCH,\\n    REGEN_AWAKEN\\n}"))
    rename(["ability/ArmPose.java", "regeneration/RegenStyle.java"], "STYLE_TACKLE", "REGEN_TACKLE")
    cut("render/FightingStylePoseRenderer.java", "            case STYLE_TACKLE -> {", "            case STYLE_BRACE ->")
    save()

Paths are under src/main/java/com/jayptucker/heroesevolved/ unless they start with src/, tools/, docs/ or .claude/.
Every `old` must occur exactly once (anchor on a method signature or a comment, not on a line that repeats, such as
`float side = ...`); a miss stops the script with what it looked for, and **nothing is written unless every edit
matched**. Line endings (CRLF or LF) are kept as each file had them.
"""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java/com/jayptucker/heroesevolved"
_FILES = {}


def _path(path):
    return ROOT / path if str(path).startswith(("src/", "tools/", "docs/", ".claude/", "AGENTS")) else JAVA / path


def _key(path):
    # One buffer per file however its path is spelled ("ability/ArmPose.java" or "src/main/java/.../ArmPose.java"):
    # two spellings once made two buffers, and the later save wrote over the earlier one's edits (Geokinesis's rename).
    return str(_path(path).resolve())


def text(path):
    """The file as it will be saved, with "\\n" line endings."""
    path = _key(path)
    if path not in _FILES:
        raw = Path(path).read_bytes().decode("utf-8")
        _FILES[path] = [raw.replace("\r\n", "\n"), "\r\n" in raw]
    return _FILES[path][0]


def edit(path, *pairs):
    """Replaces each (old, new); every old must occur exactly once at the moment it is replaced."""
    t = text(path)
    for old, new in pairs:
        n = t.count(old)
        if n != 1:
            raise SystemExit(f"NOTHING WRITTEN: {path}: found {n} times (wanted once):\n{old}")
        t = t.replace(old, new)
    _FILES[_key(path)][0] = t


def cut(path, start, end):
    """Removes from `start` (which must occur once) up to, not including, the next `end`."""
    t = text(path)
    if t.count(start) != 1:
        raise SystemExit(f"NOTHING WRITTEN: {path}: start found {t.count(start)} times:\n{start}")
    a = t.index(start)
    b = t.find(end, a + len(start))
    if b < 0:
        raise SystemExit(f"NOTHING WRITTEN: {path}: no end after the start:\n{end}")
    _FILES[_key(path)][0] = t[:a] + t[b:]


def rename(paths, old, new):
    """Renames a whole word (a gesture, a constant) in every one of these files; each must contain it."""
    for path in paths:
        t = text(path)
        if not re.search(rf"\b{old}\b", t):
            raise SystemExit(f"NOTHING WRITTEN: {path} never names {old}")
        _FILES[_key(path)][0] = re.sub(rf"\b{old}\b", new, t)


def save():
    for path, (t, crlf) in _FILES.items():
        Path(path).write_bytes((t.replace("\n", "\r\n") if crlf else t).encode("utf-8"))
    print(f"edited {len(_FILES)} files: " + ", ".join(sorted(Path(p).name for p in _FILES)))
