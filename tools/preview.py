#!/usr/bin/env python3
"""Photographs something in the real game: compiles, starts the preview, prints its verdict and the new pictures.

    py -3 tools/preview.py new-powers -Ppower=aurora -Pscenes=b0      tools/new-powers-preview.init.gradle, with its own options
    py -3 tools/preview.py new-powers -Ppower=aurora --stay           keeps the game: the next one skips its start
    py -3 tools/preview.py new-powers -Ppower=aurora --sheet          also lays every new picture on one sheet
    py -3 tools/preview.py awakening --with shaders                   a second init script after the preview's own
    py -3 tools/preview.py --list [words]                             the previews there are, and what each says it shows
    py -3 tools/preview.py --stop                                     closes the game that --stay left up

What each preview shows and its options are in docs/agents/previews.md and at the top of its script. The pictures land where they
always did (build/<name>-preview/screenshots), and so does the log.

--stay: the game doesn't close after the pictures. It leaves the world and waits, and the next preview (the same one or another) puts
what you changed into it (code, textures, models, shaders), sets every driver back and starts in a new world. It starts a new game by
itself, and says why, when a change can't go into a running one: a mixin, a blueprint or other data, an event listener, a value worked
out as a class loads. A game nobody asks anything of for 30 minutes closes. Use it while you work; take the pictures you show and the
last check from a run without it, since a game that has been through ten worlds isn't quite a new one.

Needs no screen on a cloud machine: it starts one of its own (Xvfb) and draws in software, 5 to 15 frames a second. Pictures late or
missing there? Slow the game down: -Dheroes.preview.tickrate=8.

Exit code: 0 the preview passed, 1 it reported a failure, 2 it broke (compile error, crash, closed, out of time).
"""

import argparse
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import time
from pathlib import Path

import gamekit
from gamekit import ROOT

TOOLS = ROOT / "tools"
LAUNCHES = ROOT / "build/previews"
STAY = ROOT / "build/preview-stay"
RESULT = "preview-result.txt"
EXIT_PASS, EXIT_FAIL, EXIT_BROKEN = 0, 1, 2
# What a game writes for itself; everything else new in the game's folder after a run is the preview's.
OWN = {"saves", "logs", "config", "classes", "mods", "resourcepacks", "shaderpacks", "crash-reports", "debug", "downloads", "local"}


# ---------------------------------------------------------------- which preview

def script(name):
    """The init script a name stands for: new-powers, new-powers-preview, or a path."""
    for candidate in (TOOLS / f"{name}-preview.init.gradle", TOOLS / f"{name}.init.gradle", TOOLS / name, Path(name)):
        if candidate.is_file():
            return candidate
    known = sorted(p.name.replace(".init.gradle", "").replace("-preview", "") for p in TOOLS.glob("*.init.gradle"))
    import difflib
    close = [k for k in known if name.lower() in k] or difflib.get_close_matches(name, known, 5, .4)
    sys.exit(f"No preview called {name}." + (f" Did you mean: {', '.join(close[:8])}?" if close else " See --list."))


def list_previews(words):
    for path in sorted(TOOLS.glob("*-preview.init.gradle")):
        text = path.read_text(encoding="utf-8", errors="replace")
        said = " ".join(line.lstrip("/ ").strip() for line in re.split(r"\n(?!//)", text, maxsplit=1)[0].splitlines())
        name = path.name.replace("-preview.init.gradle", "")
        if all(w.lower() in (name + " " + said).lower() for w in words):
            print(f"{name}: {said[:170]}")
    return EXIT_PASS


# ---------------------------------------------------------------- what it is started with

class Launch(gamekit.Launch):
    """A preview's own way to start the game."""

    def __init__(self, file, arguments):
        super().__init__(file)
        self.arguments = arguments
        vm, program = gamekit.argument_file(self.vm_file), gamekit.argument_file(self.program_file)
        self.options = dict(line[2:].split("=", 1) if "=" in line else (line[2:], "") for line in vm if line.startswith("-Dheroes."))
        self.size = {"width": "1280", "height": "800"}
        for name in self.size:
            if "--" + name in program:
                self.size[name] = program[program.index("--" + name) + 1]
        # What a game that is up already must have been started with to do for this preview too.
        rest = [line for line in vm if not line.startswith("-Dheroes.")] + [line for line in program if line not in self.size.values()]
        libraries = [c for c in self.classpath.split(os.pathsep) if not c.startswith(str(ROOT / "build"))]
        self.kind = hashlib.sha256("\n".join(rest + libraries + [str(len(self.folders))]).encode()).hexdigest()

    def drivers(self):
        """Which of the folders holds the previews' classes."""
        return next(i for i, f in enumerate(self.folders) if f.parent == gamekit.CLASSES and f.name != "main")


def prepare(scripts, properties):
    """Compiles the mod and the preview. Returns (Launch, seconds) or (None, what went wrong)."""
    asked = [str(s) for s in scripts] + properties
    file = LAUNCHES / f"{scripts[0].name.replace('.init.gradle', '')}-{hashlib.sha256('|'.join(asked).encode()).hexdigest()[:10]}.txt"
    arguments = ["gameLaunch"]
    for s in [*scripts, TOOLS / "launch.init.gradle"]:
        arguments += ["--init-script", str(s)]
    arguments += properties + [f"-PlaunchFile={file}"]
    out = file.with_suffix(".gradle.txt")
    ok, seconds = gamekit.compile_with(arguments, out, file.with_suffix(".compiled"),
                                       ["src/uitest", "tools/launch.init.gradle", "tools/preview-result.gradle", *map(str, scripts)], "|".join(asked))
    if not ok:
        lines = out.read_text(encoding="utf-8", errors="replace").splitlines()
        errors = [line for line in lines if re.search(r"\.java:\d+: error|error:|^\* What went wrong|^> |Could not", line)]
        return None, "It didn't compile:\n" + "\n".join((errors or lines)[-25:]) + f"\nAll of it: {out}"
    return Launch(file, arguments), seconds


# ---------------------------------------------------------------- one run

def wait_for(folder, pid, minutes):
    """The result file's lines once the preview is over, or None if the game went or the time did."""
    result, end = folder / RESULT, time.time() + minutes * 60
    while time.time() < end:
        if result.exists():
            lines = result.read_text(encoding="utf-8").splitlines()
            if lines and (lines[-1] == "PREVIEW_DONE" or lines[0].startswith("RESTART")):
                return lines
        elif not gamekit.alive(pid):
            time.sleep(.5)
            if not result.exists():
                return None
        time.sleep(.1)
    return None


def run_once(launch, extra, minutes):
    """A game for this preview alone, from a copy of the classes, so they can be edited and compiled while it runs."""
    launch.folder.mkdir(parents=True, exist_ok=True)
    (launch.folder / RESULT).unlink(missing_ok=True)
    game = launch.start(launch.folder, launch.copy(launch.folder / "classes"), jvm=[f"-D{k}={v}" for k, v in extra.items()],
                        env=gamekit.screen(**launch.size), compiled_by=launch.arguments)
    try:
        lines = wait_for(launch.folder, game.pid, minutes)
        ended = game.poll()
        if lines:
            try:
                game.wait(20)
            except subprocess.TimeoutExpired:
                pass
    finally:
        gamekit.stop(game.pid) if game.poll() is None else None
    return lines, None if lines else ("ran out of time" if ended is None else f"ended with code {ended}")


# ---------------------------------------------------------------- the game that stays

def stay_state():
    try:
        state = json.loads((STAY / "stay.json").read_text(encoding="utf-8"))
    except (FileNotFoundError, ValueError):
        return None
    return state if gamekit.alive(state["pid"]) else None


def stop_stay():
    state = stay_state()
    if state:
        gamekit.stop(state["pid"])
    (STAY / "stay.json").unlink(missing_ok=True)
    return state is not None


def start_stay(launch, extra):
    stop_stay()
    for stale in (RESULT, "preview-request.txt", "options.txt"):
        (STAY / stale).unlink(missing_ok=True)
    for stale in ("saves", "classes", "config", "screenshots"):
        shutil.rmtree(STAY / stale, ignore_errors=True)
    copies = launch.copy(STAY / "classes")
    java, jvm, env = gamekit.hot()
    jvm[0] += f"=again={list(copies)[launch.drivers()]}"
    game = launch.start(STAY, copies, jvm=jvm + [f"-D{k}={v}" for k, v in extra.items()], java=java, compiled_by=launch.arguments,
                        env={**gamekit.screen(**launch.size), **env, "HEROES_PREVIEW_STAY": "1"})
    (STAY / "stay.json").write_text(json.dumps({"pid": game.pid, "kind": launch.kind}), encoding="utf-8")
    return game.pid


def ask_stay(state, launch, extra):
    """Sends the next preview to the game that is up. Returns None, or why it needs a new game."""
    if state["kind"] != launch.kind:
        return "this preview starts the game another way"
    request, reload = [], False
    for i, folder in enumerate(launch.folders):
        mine = STAY / "classes" / str(i)
        changed, gone = gamekit.class_changes(folder, mine) if folder.exists() else ([], [])
        if folder.parent.parent == gamekit.CLASSES.parent:
            request += [str(mine), str(folder), str(len(changed)), *changed]
            continue
        other = [f for f in changed + gone if not f.startswith("assets/")]
        if other:
            return f"{other[0]} changed" + (f", and {len(other) - 1} more that aren't assets" if len(other) > 1 else "")
        if changed or gone:
            gamekit.copy_classes(folder, mine, changed, gone)
            reload = True
    options = {**launch.options, **extra}
    request += ["options", f"stay.width={launch.size['width']}", f"stay.height={launch.size['height']}", f"stay.reload={str(reload).lower()}"]
    request += [f"{k}={v}" for k, v in options.items()]
    (STAY / RESULT).unlink(missing_ok=True)
    part = STAY / "preview-request.part"
    part.write_text("\n".join(request) + "\n", encoding="utf-8")
    part.replace(STAY / "preview-request.txt")
    return None


def run_stay(launch, extra, minutes):
    state, why = stay_state(), None
    if state:
        why = ask_stay(state, launch, extra)
        if why is None:
            lines = wait_for(STAY, state["pid"], minutes)
            if lines and lines[0].startswith("RESTART"):
                why = lines[0][len("RESTART "):]
            elif lines is None and not gamekit.alive(state["pid"]):
                return None, "the game that was up ended", None
            else:
                return lines, None if lines else "ran out of time", "in the game that was up"
    began = "started a game" + (f", because {why}" if why else "")
    pid = start_stay(launch, extra)
    lines = wait_for(STAY, pid, minutes)
    if lines is None:
        why = "ran out of time" if gamekit.alive(pid) else "ended"
        stop_stay()
        return None, why, began
    return lines, None, began


def bring_home(launch, since):
    """What the preview wrote in the game that stays, copied to the folder it writes in when it runs alone."""
    for path in STAY.iterdir():
        if not path.is_dir() or path.name in OWN:
            continue
        for file in path.rglob("*"):
            if file.is_file() and file.stat().st_mtime >= since - 1:
                to = launch.folder / file.relative_to(STAY)
                to.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(file, to)


# ---------------------------------------------------------------- what came of it

def pictures(folder, since):
    found = [p for p in (folder / "screenshots").rglob("*.png") if p.stat().st_mtime >= since - 1]
    return sorted(found, key=lambda p: (p.stat().st_mtime, p.name))


def sheet(shots, to, across=4, width=480):
    """Every picture small on one, with its name, so that a run can be looked at in one go."""
    try:
        from PIL import Image, ImageDraw
    except ImportError:
        return None
    rows = []
    for i in range(0, len(shots), across):
        row = []
        for shot in shots[i:i + across]:
            image = Image.open(shot).convert("RGB")
            row.append((shot.stem, image.resize((width, max(1, image.height * width // image.width)))))
        rows.append(row)
    whole = Image.new("RGB", (width * min(across, len(shots)), sum(max(p.height for _, p in row) + 18 for row in rows)), (18, 18, 20))
    draw, y = ImageDraw.Draw(whole), 0
    for row in rows:
        for x, (name, image) in enumerate(row):
            draw.text((x * width + 4, y + 3), name, fill=(230, 230, 230))
            whole.paste(image, (x * width, y + 18))
        y += max(p.height for _, p in row) + 18
    whole.save(to, quality=88)
    return to


def what_broke(folder):
    """The part of a broken run worth reading: a new crash report's top, else the last errors in the log."""
    crashes = sorted((folder / "crash-reports").glob("*.txt"), key=lambda p: p.stat().st_mtime) if (folder / "crash-reports").exists() else []
    if crashes and time.time() - crashes[-1].stat().st_mtime < 120:
        lines = crashes[-1].read_text(encoding="utf-8", errors="replace").splitlines()
        start = next((i for i, line in enumerate(lines) if line.startswith("Description:")), 0)
        return "\n".join(lines[start:start + 16] + [str(crashes[-1])])
    log = folder / "game-output.txt"
    lines = log.read_text(encoding="utf-8", errors="replace").splitlines() if log.exists() else []
    bad = [i for i, line in enumerate(lines) if re.search(r"/(ERROR|FATAL)\]|Exception|Error:|^#", line)]
    chosen = lines[bad[-1]:bad[-1] + 14] if bad else lines[-14:]
    return "\n".join([line[:240] for line in chosen] + [str(log)])


def main():
    # -Pkey=value and -Dkey=value stay as they are typed for Gradle.
    ours = [a for a in sys.argv[1:] if not re.match(r"-[PD]\w", a)]
    properties = [a for a in sys.argv[1:] if a.startswith("-P")]
    extra = dict((a[2:].split("=", 1) + ["true"])[:2] for a in sys.argv[1:] if re.match(r"-D\w", a))
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("name", nargs="*", help="the preview: tools/<name>-preview.init.gradle, without the ending")
    parser.add_argument("--with", dest="also", action="append", default=[], help="another init script to give after it, such as shaders")
    parser.add_argument("--stay", action="store_true", help="keep the game up for the next preview")
    parser.add_argument("--stop", action="store_true", help="close the game that --stay left up")
    parser.add_argument("--sheet", action="store_true", help="lay the new pictures on one sheet as well")
    parser.add_argument("--list", action="store_true", help="list the previews (with these words)")
    parser.add_argument("--timeout", type=float, default=30, help="minutes before it is given up (30)")
    args = parser.parse_args(ours)
    if args.list:
        return list_previews(args.name)
    if args.stop:
        print("Closed the game." if stop_stay() else "No game was up.")
        return EXIT_PASS
    if len(args.name) != 1:
        parser.error("name one preview (see --list)")
    scripts = [script(args.name[0]), *[script(a) for a in args.also]]
    acts = [s.name for s in scripts if "doFirst" in s.read_text(encoding="utf-8")]
    start = time.time()

    launch, said = prepare(scripts, properties)
    if launch is None:
        print(said)
        return EXIT_BROKEN
    compiled = time.time()
    began = None
    if acts:
        # These put files in place as Gradle's own task starts (mods, a pack, a config), so that task has to start it.
        if args.stay:
            print(f"Not kept up: {acts[0]} puts files in place just before the game starts, so each run needs a new one.")
        out = launch.folder / "game-output.txt"
        (launch.folder / RESULT).unlink(missing_ok=True)
        arguments = ["runClient"] + [x for s in scripts for x in ("--init-script", str(s))] + properties
        os.environ.update(gamekit.screen(**launch.size))
        if extra:
            os.environ["_JAVA_OPTIONS"] = " ".join([os.environ.get("_JAVA_OPTIONS", ""), *[f"-D{k}={v}" for k, v in extra.items()]])
        gamekit.gradle(arguments, out, timeout=args.timeout * 60)
        folder = Path(re.sub(r"\n.*", "", (re.search(r"Photographs are in (.*)", out.read_text(encoding="utf-8", errors="replace")) or [0, str(launch.folder / "x")])[1])).parent
        lines = (folder / RESULT).read_text(encoding="utf-8").splitlines() if (folder / RESULT).exists() else None
        why = None if lines else "stopped"
        launch.folder = folder
    elif args.stay:
        lines, why, began = run_stay(launch, extra, args.timeout)
        if lines:
            bring_home(launch, compiled)
    else:
        lines, why = run_once(launch, extra, args.timeout)

    took = f"compiling {compiled - start:.0f} s, game {time.time() - compiled:.0f} s" + (f" ({began})" if began else "")
    if lines is None:
        print(f"BROKE: the preview {why} before it was done. {took}.")
        print(what_broke(STAY if args.stay and not acts else launch.folder))
        return EXIT_BROKEN
    failures = [line for line in lines if "FAIL" in line]
    for line in lines:
        if line != "PREVIEW_DONE":
            print(line)
    shots = pictures(launch.folder, compiled)
    print(f"{'FAILED' if failures else 'PASSED'}: {len(shots)} pictures in {(launch.folder / 'screenshots').relative_to(ROOT)}. {took}.")
    for shot in shots[:60]:
        print("  " + str(shot.relative_to(launch.folder / "screenshots")))
    if len(shots) > 60:
        print(f"  ... and {len(shots) - 60} more")
    if args.sheet and shots:
        made = sheet(shots, launch.folder / "sheet.jpg")
        print(f"Sheet: {made.relative_to(ROOT)}" if made else "No sheet: this Python has no Pillow (pip install pillow).")
    return EXIT_FAIL if failures else EXIT_PASS


if __name__ == "__main__":
    sys.exit(main())
