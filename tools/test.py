#!/usr/bin/env python3
"""Run game tests by name and print a short verdict instead of a 9 MB log.

    py -3 tools/test.py DialogueGameTests                     a class (simple or full name, or its .java path)
    py -3 tools/test.py DialogueGameTests.aSceneThatTakesEveryoneEndsItQuietly    one test (Class.method or Class#method)
    py -3 tools/test.py aSceneThatTakesEveryoneEndsItQuietly  a test by method name (or its lowercase log name)
    py -3 tools/test.py story/dialogue village/overload       packages (slashes or dots), any mix of targets
    py -3 tools/test.py --changed                             the tests of what this branch and your unsaved work change
    py -3 tools/test.py --failed                              what failed last time
    py -3 tools/test.py --all                                 every test, on several servers at once
    py -3 tools/test.py --summary [path/to/latest.log]        summarise any game-test log (CI's, a focused script's)

    py -3 tools/test.py --stay DialogueGameTests              while you write something: the server stays up between runs and takes
                                                              your changes as it is, so a run takes seconds. Say --stay every time;
                                                              run once without it at the end. --stop closes that server (it closes
                                                              by itself after half an hour with nothing to do)

Every test source is compiled (incrementally, into the same classes the full suite uses), so helpers never have to be
listed; the tests are picked inside the game (src/gametest/.../harness/TestRunHarness). The servers run a copy of the compiled
classes, so you can edit and compile while they run. Gradle's output goes to build/test-run-world/gradle-output.txt and the
game's to build/test-run-world/logs/ (a second server's to build/test-run-world-2, and so on; --stay's to build/test-stay-world).

Required tests that fail in a run of many are re-run on their own once (--no-rerun to skip). One that then passes is
reported as "passed on its own", never hidden.

Options: --no-rerun, --timeout MINUTES (default 15, 40 with --all), --servers N (how many at once; --all picks a number for this
machine), --part 2/8 (only the second eighth: what each of GitHub's machines runs), --base BRANCH (what --changed compares with,
origin/main if not said), --list (with --changed: say what would run, and why), --times RESULTS... (rewrite the timings the parts are
dealt out by, from runs' test-results.txt), --join FOLDER --part 8 (the verdict of eight parts' results), and Gradle arguments after "--" (e.g. -- -Pmca).
Exit code: 0 all passed; 1 a required test failed; 3 required tests failed only in the big run and passed on their own;
2 the run itself broke (compile error, crash, dedicated-server check, timeout, nothing matched).
"""

import os
import re
import shutil
import subprocess
import sys
import time
from datetime import datetime
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gamekit

ROOT = gamekit.ROOT
TEST_SRC = ROOT / "src/gametest/java"
MAIN_SRC = ROOT / "src/main/java"
BASE_PACKAGE = "com.jayptucker.heroesevolved"
WORLD = ROOT / "build/test-run-world"
STAY_WORLD = ROOT / "build/test-stay-world"
SECONDS = ROOT / "src/gametest/resources/heroes-test-seconds.txt"
LAST_FAILED = WORLD / "last-failed.txt"
GRADLE_OUT = WORLD / "gradle-output.txt"
LATEST_LOG = WORLD / "logs/latest.log"
LAUNCH = WORLD / "launch.txt"
COMPILED = ROOT / "build/test-run-world/compiled.txt"
COMPILE = ["testServerLaunch", "--init-script", "tools/test.init.gradle"]
MODDEV = ROOT / "build/moddev"
RERUN_LIMIT = 10
ON_GITHUB = os.environ.get("GITHUB_ACTIONS") == "true"

EXIT_PASS, EXIT_FAIL, EXIT_BROKEN, EXIT_FLAKY = 0, 1, 2, 3


# ---------------------------------------------------------------- the test sources

class Index:
    """Every test class, package and @GameTest method in src/gametest/java."""

    def __init__(self):
        self.classes = {}      # FQN -> path
        self.simple = {}       # lower simple name -> [FQN]
        self.packages = set()  # dotted package names
        self.methods = {}      # lower method name -> [(FQN, method, line)]
        self.count = {}        # FQN -> number of @GameTest methods
        for path in TEST_SRC.rglob("*.java"):
            rel = path.relative_to(TEST_SRC).with_suffix("")
            fqn = ".".join(rel.parts)
            self.classes[fqn] = path
            self.simple.setdefault(path.stem.lower(), []).append(fqn)
            package = ".".join(rel.parts[:-1])
            if package.startswith(BASE_PACKAGE):
                package = package[len(BASE_PACKAGE) + 1:]
            while package:
                self.packages.add(package)
                package = package.rpartition(".")[0]
            self._methods(fqn, path)

    def _methods(self, fqn, path):
        lines = path.read_text(encoding="utf-8", errors="replace").splitlines()
        for i, line in enumerate(lines):
            if not re.search(r"@GameTest\b(?!Holder|Generator)", line):
                continue
            for j in range(i, min(i + 8, len(lines))):
                m = re.search(r"\bvoid\s+(\w+)\s*\(", lines[j])
                if m:
                    self.methods.setdefault(m.group(1).lower(), []).append((fqn, m.group(1), j + 1))
                    self.count[fqn] = self.count.get(fqn, 0) + 1
                    break

    def tests_in(self, predicate):
        return sum(n for fqn, n in self.count.items() if predicate(fqn))

    def method(self, name, owner=""):
        found = self.methods.get(name.lower(), [])
        for entry in found:
            if not owner or entry[0] == owner:
                return entry
        return found[0] if found else None

    def source(self, fqn):
        if fqn in self.classes:
            return self.classes[fqn]
        path = MAIN_SRC / (fqn.replace(".", "/") + ".java")
        return path if path.exists() else None


def rel(path):
    try:
        return Path(path).resolve().relative_to(ROOT).as_posix()
    except ValueError:
        return str(path)


def resolve(targets, index):
    """Turns the command line's targets into filter lines. Returns (lines, descriptions, errors)."""
    lines, said, errors = [], [], []
    for raw in targets:
        target = raw.strip().replace("\\", "/")
        if target.endswith(".java"):
            target = target[:-5]
        for prefix in ("src/gametest/java/", "com/jayptucker/heroesevolved/"):
            if target.startswith(prefix):
                target = target[len(prefix):]
        dotted = target.replace("/", ".").replace("#", ".")
        if dotted.startswith(BASE_PACKAGE + "."):
            dotted = dotted[len(BASE_PACKAGE) + 1:]
        full = BASE_PACKAGE + "." + dotted

        if full in index.classes:                                   # story.dialogue.DialogueGameTests
            lines.append("class " + full)
            said.append(f"class {dotted} ({index.count.get(full, 0)} tests)")
            continue
        if dotted in index.packages:                                # story.dialogue
            n = index.tests_in(lambda f: f.startswith(full + "."))
            lines.append("package " + full)
            said.append(f"package {dotted} ({n} tests)")
            continue
        if dotted.lower() in index.simple:                          # DialogueGameTests
            for fqn in index.simple[dotted.lower()]:
                lines.append("class " + fqn)
                said.append(f"class {fqn[len(BASE_PACKAGE) + 1:]} ({index.count.get(fqn, 0)} tests)")
            continue
        head, _, tail = dotted.rpartition(".")
        if head:                                                    # Class.method or pkg.Class.method
            owners = [BASE_PACKAGE + "." + head] if BASE_PACKAGE + "." + head in index.classes \
                else index.simple.get(head.rpartition(".")[2].lower(), [])
            hit = next((m for m in index.methods.get(tail.lower(), []) if m[0] in owners), None)
            if hit:
                lines.append("test " + hit[1])
                said.append(f"test {hit[0].rpartition('.')[2]}.{hit[1]}")
                continue
            if owners:
                errors.append(f"{raw}: {owners[0].rpartition('.')[2]} has no @GameTest method '{tail}'"
                              + suggest(tail, [m[1] for ms in index.methods.values() for m in ms if m[0] in owners]))
                continue
        if dotted.lower() in index.methods:                         # aSceneThat... or ascenethat...
            hits = index.methods[dotted.lower()]
            lines.append("test " + hits[0][1])
            said.append("test " + ", ".join(f"{h[0].rpartition('.')[2]}.{h[1]}" for h in hits))
            continue
        if re.fullmatch(r"[a-z0-9_]+", target):                     # a generated test's name (UltimateGameTests)
            lines.append("test " + target)
            said.append(f"test {target} (not a method name: matched against generated tests)")
            continue
        names = list(index.simple) + sorted(index.packages) + list(index.methods)
        errors.append(f"{raw}: no test class, package or test of that name" + suggest(dotted, names))
    return lines, said, errors


def expected_tests(filter_lines, index):
    """The fewest tests these filter lines can mean, by the sources (generated ones aren't counted there)."""
    wanted = set()
    for line in filter_lines:
        kind, _, value = line.partition(" ")
        if kind == "class":
            wanted.add(value)
        elif kind == "package":
            wanted |= {fqn for fqn in index.count if fqn.startswith(value + ".")}
    return sum(index.count.get(fqn, 0) for fqn in wanted) or sum(1 for line in filter_lines if line.startswith("test "))


def suggest(word, names):
    import difflib
    close = difflib.get_close_matches(word.lower(), [n.lower() for n in names], n=3, cutoff=0.6)
    return f" (did you mean {', '.join(close)}?)" if close else ""


# ---------------------------------------------------------------- what a change touches

# Files of data whose tests don't name them.
DATA_TESTS = [("/blueprints/", ["BlueprintPlacementGameTests"]), ("power_balance.json", ["PowerBalanceGameTests"]),
              ("skill_trees.json", ["SkillTreeGameTests", "PowerBalanceGameTests"])]


def changed_files(base):
    """Everything this branch changed since it left {@code base}, committed or not."""
    def git(*command):
        said = subprocess.run(["git", *command], cwd=ROOT, capture_output=True, text=True, encoding="utf-8")
        return said.stdout.splitlines() if said.returncode == 0 else None
    fork = git("merge-base", base, "HEAD")
    if not fork:
        return None
    return sorted({f for f in (git("diff", "--name-only", fork[0]) or []) + (git("ls-files", "-o", "--exclude-standard") or []) if f})


def touched(files, index):
    """The test classes for these files: {FQN: why}, and the files nothing was found for.

    A test class is picked if it names a changed class. If none does: the tests of its package, or else those that name something
    that uses it. That is a good guess at what to run while working, not a proof that nothing else broke: the whole suite is.
    """
    texts = {fqn: path.read_text(encoding="utf-8", errors="replace") for fqn, path in index.classes.items()}
    names = {fqn: set(re.findall(r"\b[A-Z]\w+", text)) for fqn, text in texts.items()}
    tests = {fqn for fqn in index.classes if index.count.get(fqn) or "@GameTestGenerator" in texts[fqn]}
    picked, nothing, main = {}, [], None

    def naming(name, seen=()):
        """The tests that name a class, or name a helper of theirs that does."""
        found = {f for f in names if name in names[f]}
        helpers = {f.rpartition(".")[2] for f in found - tests} - set(seen) - {name}
        for helper in helpers:
            found |= naming(helper, (*seen, name, *helpers))
        return found & tests

    for file in files:
        stem = Path(file).stem
        if file.startswith("src/gametest/java/"):
            fqn = file[len("src/gametest/java/"):-5].replace("/", ".")
            for found in ({fqn} if fqn in tests else naming(stem)):
                picked[found] = f"{stem} changed"
        elif file.startswith("src/main/java/"):
            package = ".".join(Path(file).parts[3:-1])
            found, why = naming(stem), f"names {stem}"
            if not found:
                found, why = {f for f in tests if f.rpartition(".")[0] == package}, f"is in the package of {stem}"
            if not found:
                if main is None:
                    main = {f.stem: set(re.findall(r"\b[A-Z]\w+", f.read_text(encoding="utf-8", errors="replace"))) for f in MAIN_SRC.rglob("*.java")}
                users = [user for user in main if stem in main[user] and user != stem]
                found, why = {t for user in users for t in naming(user)} if len(users) <= 12 else set(), f"names something that uses {stem}"
            for fqn in found:
                picked.setdefault(fqn, why)
            if not found:
                nothing.append(file)
        elif file.startswith(("src/main/resources/data/", "src/gametest/resources/")):
            wanted = {name for part, names_ in DATA_TESTS if part in file for name in names_}
            found = {fqn for fqn in tests if fqn.rpartition(".")[2] in wanted or f'"{stem}"' in texts[fqn] or f"{stem}{Path(file).suffix}" in texts[fqn]}
            for fqn in found:
                picked.setdefault(fqn, f"reads {Path(file).name}")
            if not found:
                nothing.append(file)
    return picked, nothing


def join(folder, parts, index):
    """The verdict of a suite several machines shared (GitHub's last job): every part there, and every test in one of them."""
    found = last_tries(Path(folder))
    whole = put_together(found)
    missing = {f"{i + 1}/{parts}" for i in range(parts)} - {r["part"] for r in found if r["done"]}
    lines, ok = [], True
    if missing:
        ok = False
        lines.append("No verdict from part " + ", ".join(sorted(missing)) + ": its machine broke before its tests were over.")
    if whole:
        ran, failed = len(whole["pass"]) + len(whole["fail"]), whole["fail"]
        if not missing and (ran != found[0]["whole"] or len({r["whole"] for r in found}) != 1):
            ok = False
            lines.append(f"{ran} tests ran, but the parts were dealt from {sorted({r['whole'] for r in found})}: some ran nowhere, or twice.")
        if len({r["deal"] for r in found}) != 1:
            ok = False
            lines.append("The machines didn't share the tests out alike, so some may have run nowhere: harness/TestShards has to give every one the same answer.")
        required = [f for f in failed if f["required"]]
        ok = ok and not required
        lines.append(f"{'PASSED' if ok else 'FAILED'}: {ran - len(failed)} of {ran} tests passed.")
        lines += [f"- {f['owner'].rpartition('.')[2]}.{f['name']}{'' if f['required'] else ' (optional)'}: {f['message'][:300]}" for f in failed]
        took = [sum(r["spent"].values()) for r in found]
        lines.append("Seconds of tests on each machine: " + ", ".join(f"{t:.0f}" for t in took) + ".")
        if max(took) > 1.6 * sum(took) / len(took) + 30:
            lines.append("The parts are uneven. The timings under this say what each batch took: put them in heroes-test-seconds.txt.")
    text = "\n".join(lines)
    print(text)
    # Where nobody can download the artifacts (a cloud machine), the log is the way to them.
    print("::group::What each batch took" if ON_GITHUB else "What each batch took:")
    print("".join(timings(found)[1]) + ("::endgroup::" if ON_GITHUB else ""))
    if os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as out:
            out.write(text + "\n")
    return EXIT_PASS if ok else EXIT_FAIL


def last_tries(folder):
    """Every part's results in `folder`, of its last try: a part run again on GitHub leaves its first try's file there too (results-6-try-1)."""
    parts = {}
    for path in folder.rglob("test-results*.txt"):
        again = re.fullmatch(r"(.+)-try-(\d+)", path.parent.name)
        part, tried = (again[1], int(again[2])) if again else (str(path), 1)
        if part not in parts or tried > parts[part][0]:
            parts[part] = tried, read_results(path)
    return [parts[part][1] for part in sorted(parts)]


def timings(found):
    """How many batches these results timed, and the lines of heroes-test-seconds.txt for the slower ones."""
    spent = {}
    for results in found:
        for batch, took in results["spent"].items():
            spent.setdefault(batch, []).append(took)
    slow = sorted(((sum(t) / len(t), b) for b, t in spent.items() if sum(t) / len(t) >= .5), key=lambda x: (-x[0], x[1]))
    return len(spent), [f"{took:.1f} {batch}\n" for took, batch in slow]


def rewrite_seconds(paths):
    """The timings the parts are dealt out by, from the SPENT lines of runs' results (GitHub's, as its machines are the ones that wait)."""
    count, lines = timings([read_results(Path(path)) for path in paths])
    with open(SECONDS, "w", encoding="utf-8", newline="\n") as out:
        out.write("# How long the slower test batches take on GitHub, in seconds, so harness/TestShards can deal the suite out evenly.\n"
                  "# Written by tools/test.py --times <results>, or copied from the last job of a GitHub run.\n")
        out.writelines(lines)
    print(f"{rel(SECONDS)}: {len(lines)} of {count} batches take half a second or more")


# ---------------------------------------------------------------- running

def compile_tests(extra):
    """Compiles the mod and the tests, and has Gradle write down how a test server is started. Returns (worked, seconds)."""
    return gamekit.compile_with([*COMPILE, *extra], GRADLE_OUT, COMPILED,
                                ["src/gametest", "tools/test.init.gradle", "tools/client-class-tracer.gradle", "tools/ClientClassTracer.java"],
                                "\n".join(extra) + "\n")


CLASS_FOLDERS = ("main", "rewindGameTest")


def start_server(world, classes, filter_lines, part=None, heap=None, stay=False):
    """A game-test server in a world folder of its own, running the classes copied to {@code classes}."""
    world.mkdir(parents=True, exist_ok=True)
    # A fresh world and the mod's default config every run, as on GitHub: a value left over from an old local run (a forward speed
    # of 15 once made every Skyburst test fail here and nowhere else) must not decide what passes.
    shutil.rmtree(world / "world", ignore_errors=True)
    for stale in ("config/heroesevolved-common.toml", "test-results.txt", "logs/latest.log", "test-request.txt", "client-class-loads.txt"):
        (world / stale).unlink(missing_ok=True)
    write_filter(world, filter_lines)
    java, classpath = LAUNCH.read_text(encoding="utf-8").splitlines()[:2]
    for name in CLASS_FOLDERS:
        classpath = classpath.replace(str(gamekit.CLASSES / name), str(classes / name))
    folders = [f for name in CLASS_FOLDERS for f in (classes / name, gamekit.RESOURCES / name)]
    tracer = ROOT / "build/client-class-tracer/client-class-tracer.jar"
    jvm = [f"-javaagent:{tracer}={world / 'client-class-loads.txt'}"]
    if heap:
        jvm.append(f"-Xmx{heap}M")
    home = Path(java).parent.parent
    env = {"HEROES_TEST_SHARD": part or ""}
    if stay:
        env["HEROES_TEST_STAY"] = "1"
        better, more, _ = gamekit.hot()
        home = better or home
        jvm += more
    return gamekit.start_game(MODDEV / "gameTestServerRunVmArgs.txt", MODDEV / "gameTestServerRunProgramArgs.txt", world, classpath, folders,
                              jvm=jvm, java=home, env=env, output=world / "game-output.txt", compiled_by=COMPILE,
                              copies={classes / name: gamekit.CLASSES / name for name in CLASS_FOLDERS})


def write_filter(world, filter_lines):
    where = world / "test-filter.txt"
    if filter_lines is None:
        where.unlink(missing_ok=True)
    else:
        where.write_text("\n".join(filter_lines) + "\n", encoding="utf-8")


def claim_worlds(count):
    """World folders nobody else's run is using: build/test-run-world, then -2, -3 and so on."""
    taken, k = [], 1
    while len(taken) < count:
        world = WORLD if k == 1 else WORLD.with_name(f"{WORLD.name}-{k}")
        k += 1
        claim = world / "in-use.txt"
        try:
            pid = int(claim.read_text(encoding="utf-8"))
        except (FileNotFoundError, ValueError):
            pid = None
        if pid and pid != os.getpid() and running(pid):
            continue
        world.mkdir(parents=True, exist_ok=True)
        claim.write_text(str(os.getpid()), encoding="utf-8")
        taken.append(world)
    return taken


def running(pid):
    """Whether another test.py is still there (gamekit.alive asks the same of a game)."""
    if os.name == "nt":
        import ctypes
        handle = ctypes.windll.kernel32.OpenProcess(0x1000, False, pid)
        if not handle:
            return False
        code = ctypes.c_ulong()
        ctypes.windll.kernel32.GetExitCodeProcess(handle, ctypes.byref(code))
        ctypes.windll.kernel32.CloseHandle(handle)
        return code.value == 259
    return gamekit.alive(pid)


class Run:
    """What came of one run: its results put together, the logs, and why it broke if it did."""

    def __init__(self):
        self.results, self.logs, self.seconds, self.compiling, self.timed_out, self.broke = None, [], 0.0, 0.0, False, False
        self.client_classes, self.parts = [], []


def run(filter_lines, extra, timeout_minutes, servers=1, part=None):
    """Compiles, then runs the picked tests on that many servers at once."""
    done, start = Run(), time.time()
    worked, done.compiling = compile_tests(extra)
    if not worked:
        done.broke = True
        return done
    worlds = claim_worlds(servers)
    try:
        classes = worlds[0] / "classes"
        for name in CLASS_FOLDERS:
            gamekit.copy_classes(gamekit.CLASSES / name, classes / name)
        heap = None if servers == 1 else min(4096, int((memory_mb() - 3000) / servers))
        games = [start_server(world, classes, filter_lines, part or (f"{i + 1}/{servers}" if servers > 1 else None), heap)
                 for i, world in enumerate(worlds)]
        end = start + timeout_minutes * 60
        while any(g.poll() is None for g in games) and time.time() < end:
            time.sleep(.2)
            # A picked run's verdict is in once its last test is: closing the server properly takes 2 to 20 s more, for a world
            # that is thrown away. The whole suite's servers do close, so that something breaks if closing does.
            for game, world in zip(games, worlds) if filter_lines is not None else ():
                if game.poll() is None and (read_results(world / "test-results.txt") or {}).get("done"):
                    time.sleep(.3)
                    gamekit.stop(game.pid)
                    game.wait()
        for game in games:
            if game.poll() is None:
                done.timed_out = True
                gamekit.stop(game.pid)
        done.seconds = time.time() - start
        done.logs = [keep_log(world) for world in worlds]
        for world in worlds:
            if (world / "test-results.txt").exists() and filter_lines is None:
                shutil.copyfile(world / "test-results.txt", world / "test-results-main.txt")
        done.parts = [read_results(world / "test-results.txt") for world in worlds]
        done.client_classes = [c for world in worlds for c in client_classes(world / "client-class-loads.txt")]
        done.broke = done.timed_out or any(r is None or not r["done"] for r in done.parts)
        done.results = put_together(done.parts)
    finally:
        for world in worlds:
            (world / "in-use.txt").unlink(missing_ok=True)
    return done


def memory_mb():
    """The memory this machine has free, as near as it says."""
    try:
        if os.name == "nt":
            import ctypes

            class Status(ctypes.Structure):
                _fields_ = [("length", ctypes.c_ulong), ("load", ctypes.c_ulong)] + [(n, ctypes.c_ulonglong) for n in "abcdefg"]
            status = Status(length=ctypes.sizeof(Status))
            ctypes.windll.kernel32.GlobalMemoryStatusEx(ctypes.byref(status))
            return status.b // 2 ** 20
        for line in open("/proc/meminfo"):
            if line.startswith("MemAvailable"):
                return int(line.split()[1]) // 1024
    except OSError:
        pass
    return 8000


def servers_for_all():
    """How many servers this machine can run at once: each needs a core to itself, some of another, and about 3 GB."""
    return max(1, min(6, int(((os.cpu_count() or 2)) * .75), int((memory_mb() - 3000) / 3000)))


# ---------------------------------------------------------------- the server that stays up

def stay_pid():
    try:
        pid = int((STAY_WORLD / "server.pid").read_text(encoding="utf-8"))
    except (FileNotFoundError, ValueError):
        return None
    return pid if gamekit.alive(pid) else None


def stop_stay():
    pid = stay_pid()
    if pid:
        gamekit.stop(pid)
    (STAY_WORLD / "server.pid").unlink(missing_ok=True)
    return pid


def run_stay(filter_lines, extra, timeout_minutes):
    """Like run, on the server that stays up: with what changed put into it if it can be, on a new one if not. Returns (Run, said)."""
    done, start = Run(), time.time()
    worked, done.compiling = compile_tests(extra)
    if not worked:
        done.broke = True
        return done, ""
    classes, results, mark = STAY_WORLD / "classes", STAY_WORLD / "test-results.txt", STAY_WORLD / "started-with.txt"
    # What the running game can never be given: other resources, other mods or build files.
    kind = "\n".join(extra) + f"\n{LAUNCH.read_text(encoding='utf-8')}"
    said, end = "", start + timeout_minutes * 60
    pid = stay_pid()
    if pid and (not mark.exists() or mark.read_text(encoding="utf-8") != kind):
        said = "a new server: it was started another way"
    elif pid and gamekit.newest(*[gamekit.RESOURCES / n for n in CLASS_FOLDERS]) > mark.stat().st_mtime:
        said = "a new server: a data or asset file changed"
    elif pid:
        lines, count = ["run"], 0
        for name in CLASS_FOLDERS:
            changed, _ = gamekit.class_changes(gamekit.CLASSES / name, classes / name)
            count += len(changed)
            lines += [str(classes / name), str(gamekit.CLASSES / name), str(len(changed)), *changed]
        results.unlink(missing_ok=True)
        write_filter(STAY_WORLD, filter_lines)
        request = STAY_WORLD / "test-request.txt"
        request.with_suffix(".part").write_text("\n".join(lines) + "\n", encoding="utf-8")
        os.replace(request.with_suffix(".part"), request)
        done.results = wait_for_stay(pid, results, end)
        if done.results and done.results["restart"]:
            said = "a new server: " + done.results["restart"]
        elif done.results and done.results["done"]:
            said = "the server was up already" + (f" and took {count} changed classes" if count else "")
        elif time.time() < end:
            said = "a new server: the old one stopped"
    if not pid or said.startswith("a new server"):
        stop_stay()
        for name in CLASS_FOLDERS:
            gamekit.copy_classes(gamekit.CLASSES / name, classes / name)
        game = start_server(STAY_WORLD, classes, filter_lines, stay=True)
        (STAY_WORLD / "server.pid").write_text(str(game.pid), encoding="utf-8")
        mark.write_text(kind, encoding="utf-8")
        said = said or "a new server"
        done.results = wait_for_stay(game.pid, results, end)
    done.seconds = time.time() - start
    done.logs = [STAY_WORLD / "logs/latest.log"]
    done.timed_out = time.time() >= end
    done.broke = done.results is None or not done.results["done"]
    done.client_classes = client_classes(STAY_WORLD / "client-class-loads.txt")
    if done.timed_out:
        stop_stay()
    return done, said


def wait_for_stay(pid, results, end):
    while time.time() < end:
        found = read_results(results)
        if found and (found["done"] or found["restart"]):
            return found
        if not gamekit.alive(pid):
            return read_results(results)
        time.sleep(.1)
    return read_results(results)


# ---------------------------------------------------------------- results

def read_results(path):
    if not path.exists():
        return None
    r = {"run": None, "picked": None, "of": None, "pass": [], "fail": [], "done": False, "hung": False, "filter_error": None,
         "restart": None, "asleep": [], "spent": {}, "part": None, "whole": None, "deal": None}
    for line in path.read_text(encoding="utf-8", errors="replace").splitlines():
        parts = line.split("\t")
        kind = parts[0]
        if kind == "RUN":
            r["run"] = int(parts[1])
        elif kind == "FILTER":
            r["picked"], r["of"] = int(parts[1]), int(parts[2])
        elif kind == "FILTER_ERROR":
            r["filter_error"] = parts[1] if len(parts) > 1 else "?"
        elif kind == "PASS":
            r["pass"].append(dict(name=parts[1], required=parts[2] == "required", owner=parts[3] if len(parts) > 3 else ""))
        elif kind == "FAIL":
            parts += [""] * (6 - len(parts))
            r["fail"].append(dict(name=parts[1], required=parts[2] == "required", owner=parts[3], where=parts[4], message=parts[5]))
        elif kind == "SHARD":
            r["part"], r["whole"], r["deal"] = parts[1], int(parts[3]), parts[4]
        elif kind == "SPENT":
            r["spent"][parts[1]] = int(parts[2]) / 1000
        elif kind == "ASLEEP":
            r["asleep"].append((parts[1], parts[2]))
        elif kind == "RESTART":
            r["restart"] = parts[1]
        elif kind == "DONE":
            r["done"] = True
        elif kind == "HUNG_SHUTDOWN":
            r["hung"] = True
    return r


def put_together(parts):
    """One set of results out of several servers'."""
    parts = [p for p in parts if p]
    if not parts:
        return None
    whole = dict(parts[0])
    for p in parts[1:]:
        whole["run"] = (whole["run"] or 0) + (p["run"] or 0)
        whole["pass"], whole["fail"] = whole["pass"] + p["pass"], whole["fail"] + p["fail"]
        whole["asleep"] = whole["asleep"] + p["asleep"]
        whole["spent"] = {**whole["spent"], **p["spent"]}
        whole["done"], whole["hung"] = whole["done"] and p["done"], whole["hung"] or p["hung"]
        whole["filter_error"] = whole["filter_error"] or p["filter_error"]
    return whole


VANILLA_CLIENT = ("net/minecraft/client/", "com/mojang/blaze3d/", "com/mojang/realmsclient/")
# NeoForge's own DedicatedServer patch advertises the server on the LAN with this class, and ships it in every server install.
SHIPPED_ON_SERVERS = {"net/minecraft/client/server/LanServerPinger"}


def client_classes(log):
    """The client-only classes a run loaded (tools/client-class-tracer.gradle has the same rule for the runs Gradle starts)."""
    if not log.exists():
        return []
    bad = []
    for entry in re.split(r"(?m)^(?=LOAD )", log.read_text(encoding="utf-8", errors="replace")):
        if not entry.startswith("LOAD "):
            continue
        name = entry[5:].split("\n", 1)[0].strip()
        if "com.jayptucker." in entry or (name.startswith(VANILLA_CLIENT) and name not in SHIPPED_ON_SERVERS):
            bad.append("\n".join(l for l in entry.splitlines() if "ClientClassTracer" not in l and "java.instrument/" not in l))
    return bad


# ---------------------------------------------------------------- reading logs

STAMP = re.compile(r"^\[(\d\d)([A-Za-z]{3})(\d{4}) (\d\d):(\d\d):(\d\d)\.(\d{3})\]")


def stamp(line):
    m = STAMP.match(line)
    if not m:
        return None
    try:
        return datetime.strptime(" ".join(m.groups()[:6]) + f".{m.group(7)}", "%d %b %Y %H %M %S.%f")
    except ValueError:
        return None


def phases(done):
    """'compile 4 s, server start 14 s, tests 2 s, stop 3 s': the slowest server's, from its log's own timestamps."""
    bits = [f"compile {done.compiling:.0f} s"] if done.compiling >= .5 else []
    slowest = None
    for log in done.logs:
        if not log.exists():
            continue
        first = started = finished = last = None
        with open(log, encoding="utf-8", errors="replace") as f:
            for line in f:
                t = stamp(line)
                if not t:
                    continue
                first = first or t
                last = t
                if started is None and "tests are now running" in line:
                    started = t
                if "required tests passed" in line or "required tests failed" in line:
                    finished = t
        if first and started and finished and last:
            took = [(t2 - t1).total_seconds() for t1, t2 in ((first, started), (started, finished), (finished, last))]
            if slowest is None or sum(took) > sum(slowest):
                slowest = took
    if slowest:
        bits += [f"server start {slowest[0]:.0f} s", f"tests {slowest[1]:.0f} s", f"stop {slowest[2]:.0f} s"]
    return ", ".join(bits)


def grep(path, pattern, after=0, limit=10, width=300):
    if not path.exists():
        return []
    rx = re.compile(pattern)
    lines = path.read_text(encoding="utf-8", errors="replace").splitlines()
    out = []
    for i, line in enumerate(lines):
        if rx.search(line):
            out.extend(l[:width] for l in lines[i:i + 1 + after])
            if len(out) >= limit:
                break
    return out[:limit]


def our_frames(log, limit=24):
    """The mod's own lines of the first crash's stack in this log, each once: the first dozen lines are often only the game's."""
    frames, inside = [], False
    with open(log, encoding="utf-8", errors="replace") as lines:
        for line in lines:
            if not inside:
                inside = "Minecraft Crash Report" in line
                continue
            if "A detailed walkthrough" in line:
                break
            frame = re.search(r"heroesevolved@[^/]*/com\.jayptucker\.heroesevolved\.([\w.$]+)\(([\w$]+\.java:\d+)\)", line)
            if frame and f"{frame[1]} ({frame[2]})" not in frames:
                frames.append(f"{frame[1]} ({frame[2]})")
                if len(frames) == limit:
                    break
    return frames


def what_broke(done, minutes):
    """Why there is no verdict: compile errors, a crash, or Gradle's own failure."""
    print("BROKEN: the run gave no verdict." if not done.timed_out else f"BROKEN: timed out after {minutes:g} min (server stopped).")
    if not done.logs:
        compile_errors = grep(GRADLE_OUT, r"\.java:\d+: error:", after=1, limit=20)
        if compile_errors:
            print("Compile errors:")
        seen = set()
        for error, code in zip(compile_errors[0::2], compile_errors[1::2] + [""]):
            path, _, rest = error.strip().partition(".java:")
            shown = f"{rel(path + '.java')}:{rest}" if rest else error.strip()
            if shown not in seen:   # Gradle prints each error twice: in the task's output and in its failure summary
                seen.add(shown)
                print(f"  {shown}\n      {code.strip()}")
        if not compile_errors:
            for line in grep(GRADLE_OUT, r"What went wrong", after=6, limit=8):
                print("  " + line)
            print(f"Gradle output: {rel(GRADLE_OUT)}")
        return
    for log, part in zip(done.logs, done.parts or [done.results]):
        if part and part["done"]:
            continue
        crash = grep(log, r"Exception in server tick loop|Game test server crashed|Failed to start|Crash report saved", after=12, limit=26) \
            or grep(log.parent.parent / "game-output.txt", r"Exception in thread|Error occurred|Could not|FATAL", after=8, limit=16)
        for line in crash:
            print("  " + line)
        ours = our_frames(log)
        if ours:
            print("  Our own code in it, each line once (a stack that overflowed is these going round):")
            for line in ours:
                print("    " + line)
        if part and part["run"] is not None:
            print(f"  {len(part['pass']) + len(part['fail'])} of its {part['run']} tests had finished"
                  + (f", {len(part['fail'])} of them failed" if part["fail"] else "") + ". The last batch it began: "
                  + (grep(log, r"Running test batch", limit=10 ** 6, width=200) or ["none"])[-1].partition("Running test batch ")[2])
        print(f"  Game log: {rel(log)}   Its console: {rel(log.parent.parent / 'game-output.txt')}")


def show_failure(f, index):
    owner = f.get("owner", "")
    entry = index.method(f["name"], owner)
    title = f"{entry[0][len(BASE_PACKAGE) + 1:]}.{entry[1]}" if entry else (owner + "." if owner else "") + f["name"]
    print(f"  FAIL {title}" + ("" if f["required"] else "  (optional)"))
    places = []
    for spot in f.get("where", "").split():
        fqn, _, line = spot.rpartition(":")
        path = index.source(fqn)
        places.append(f"{rel(path)}:{line}" if path else spot)
    if not places and entry:
        places.append(f"{rel(index.classes[entry[0]])}:{entry[2]} (declared)")
    if places:
        print("       at " + "  <-  ".join(places))
    if f.get("message"):
        print("       " + f["message"][:600])


def summarise_log(log, index):
    """For any game-test latest.log: counts, each failure with its declaration, crashes."""
    if not log.exists():
        print(f"No log at {log}")
        return EXIT_BROKEN
    text = log.read_text(encoding="utf-8", errors="replace").splitlines()
    running = next((l for l in text if "tests are now running" in l), None)
    verdict = next((l for l in reversed(text) if "required tests passed" in l or "required tests failed" in l), None)
    failures = []
    for line in text:
        m = re.search(r"LogTestReporter/\]: (\(optional\) )?(\S+) failed at [^!.]*[!.] ?(.*)$", line)
        if m:
            failures.append(dict(name=m.group(2), required=not m.group(1), owner="", where="", message=m.group(3)))
    print(f"Log: {rel(log)}")
    if running:
        print("  " + re.sub(r"^.*?\]: ", "", running)[:200])
    for f in failures:
        show_failure(f, index)
    crash = [l for l in grep(log, r"Exception in server tick loop|Game test server crashed", after=12, limit=13)]
    for line in crash:
        print("  " + line)
    if verdict:
        print("  " + re.sub(r"^.*?\]: ", "", verdict))
    else:
        print("  No verdict line: the server crashed, hung or was stopped before every test reported.")
    if not verdict or crash:
        return EXIT_BROKEN
    return EXIT_FAIL if any(f["required"] for f in failures) else EXIT_PASS


def keep_log(world, name="run-main.log"):
    log = world / "logs/latest.log"
    if log.exists():
        shutil.copyfile(log, world / "logs" / name)
        return world / "logs" / name
    return log


# ---------------------------------------------------------------- main

VALUED = {"--timeout", "--servers", "--part", "--base"}
FLAGS = {"--join", "--all", "--failed", "--changed", "--list", "--summary", "--stay", "--stop", "--times", "--no-rerun", "--help"}


def options(argv):
    """({flag: value or True}, targets)"""
    flags, targets, i = {}, [], 0
    while i < len(argv):
        name, _, value = argv[i].partition("=")
        if name in VALUED:
            if not value:
                i += 1
                value = argv[i] if i < len(argv) else ""
            flags[name] = value
        elif name in FLAGS:
            flags[name] = True
        elif name.startswith("--"):
            sys.exit(f"No such option: {argv[i]} (py -3 tools/test.py --help)")
        else:
            targets.append(argv[i])
        i += 1
    return flags, targets


def main(argv):
    extra = []
    if "--" in argv:
        cut = argv.index("--")
        argv, extra = argv[:cut], argv[cut + 1:]
    if not argv or "-h" in argv:
        print(__doc__)
        return EXIT_PASS
    flags, args = options(argv)
    if "--help" in flags:
        print(__doc__)
        return EXIT_PASS
    timeout = float(flags.get("--timeout", 40 if "--all" in flags else 15))
    index = Index()

    if "--summary" in flags:
        return summarise_log(Path(args[0]) if args else LATEST_LOG, index)
    if "--times" in flags:
        rewrite_seconds(args)
        return EXIT_PASS
    if "--join" in flags:
        return join(args[0], int(flags["--part"]), index)
    if "--stop" in flags:
        print("The test server is closed." if stop_stay() else "No test server was up.")
        return EXIT_PASS

    servers = int(flags.get("--servers", 1))
    if "--all" in flags:
        filter_lines, said = None, ["every test" + (f", part {flags['--part']}" if "--part" in flags else "")]
        if "--servers" not in flags and "--part" not in flags:
            servers = servers_for_all()
    elif "--failed" in flags:
        if not LAST_FAILED.exists() or not LAST_FAILED.read_text(encoding="utf-8").strip():
            print("Nothing failed last time (no build/test-run-world/last-failed.txt).")
            return EXIT_PASS
        filter_lines = LAST_FAILED.read_text(encoding="utf-8").split()
        filter_lines = ["test " + n for n in filter_lines]
        said = [f"the {len(filter_lines)} test(s) that failed last time"]
    elif "--changed" in flags:
        base = flags.get("--base", "origin/main")
        files = changed_files(base)
        if files is None:
            print(f"Git knows no {base} to compare with (git fetch origin main, or --base).")
            return EXIT_BROKEN
        picked, nothing = touched(files, index)
        count = sum(index.count.get(f, 0) for f in picked)
        for file in nothing:
            print(f"No test found for {file}")
        if "--list" in flags or not picked:
            for fqn in sorted(picked):
                print(f"  {fqn[len(BASE_PACKAGE) + 1:]} ({index.count.get(fqn, 0)}): {picked[fqn]}")
            print(f"{len(files)} changed files touch {len(picked)} test classes ({count} tests).")
            return EXIT_PASS
        filter_lines = ["class " + fqn for fqn in sorted(picked)]
        said = [f"{len(picked)} test classes ({count} tests) that this branch's changes touch"]
        if "--servers" not in flags and count > 400:
            servers = servers_for_all()
    else:
        filter_lines, said, errors = resolve(args, index)
        if errors:
            for e in errors:
                print("No such target: " + e)
            return EXIT_BROKEN
    print("Running " + "; ".join(said) + (f" on {servers} servers" if servers > 1 else "") + f"  (Gradle output: {rel(GRADLE_OUT)})", flush=True)

    how = ""
    if "--stay" in flags:
        done, how = run_stay(filter_lines, extra, timeout)
    else:
        done = run(filter_lines, extra, timeout, servers, flags.get("--part"))
    results = done.results
    if done.broke:
        what_broke(done, timeout)
        if results:
            for f in results["fail"]:
                show_failure(f, index)
        return EXIT_BROKEN
    print(summary_line(done) + (f"\n  ({how})" if how else ""))
    if results["filter_error"]:
        print("  The test filter failed, so every test ran: " + results["filter_error"])
    if results["run"] == 0:
        print("  No test matched. Generated tests match by their lowercase name; see the log's 'Running test batch' lines.")
        return EXIT_BROKEN

    expected = 0 if "--all" in flags else expected_tests(filter_lines, index)
    if results["run"] < expected:
        print(f"  Only {results['run']} of the {expected} tests asked for were found in the game: do not believe this verdict.")
        return EXIT_BROKEN

    failed = results["fail"]
    for f in failed:
        show_failure(f, index)
        for where, who in results["asleep"]:
            if re.search(rf"\.{re.escape(f['name'].rpartition('.')[2])}:", where, re.IGNORECASE):
                print(f"       Its {who} was put on land that wasn't awake, where nothing finds it: LoadedGround.hold first ({where})")
        on_github("error", "Game test " + f["name"], f.get("message", ""))
    LAST_FAILED.parent.mkdir(parents=True, exist_ok=True)
    LAST_FAILED.write_text("\n".join(f["name"] for f in failed) + ("\n" if failed else ""), encoding="utf-8")
    if done.client_classes:
        print(f"  A real dedicated server would crash: this run loaded {len(done.client_classes)} client-only class(es). Keep client code behind"
              " Dist.CLIENT subscribers, client packages and payload handlers (docs/agents/servers.md):")
        for entry in done.client_classes:
            print("  " + "\n  ".join(entry.splitlines()[:25]))
            on_github("error", "Client class on a server", entry.splitlines()[0])
    if results["hung"]:
        print(f"  (A server hung while stopping and was ended after its {20} s grace; the verdict above is complete.)")
    if len(results["pass"]) + len(failed) > 400:
        slow = sorted(results["spent"].items(), key=lambda x: -x[1])[:5]
        print("  Slowest batches: " + ", ".join(f"{batch} {took:.0f} s" for batch, took in slow))
    print("  Log: " + ", ".join(rel(log) for log in done.logs))

    required = [f for f in failed if f["required"]]
    if done.client_classes:
        return EXIT_BROKEN
    if not required:
        return EXIT_PASS
    if "--stay" in flags:
        if "already" in how:
            print("  This server has run tests before, and what they left can fail one: run it without --stay before you believe a failure that puzzles you.")
        return EXIT_FAIL
    # A results file without its RUN line (seen December 2026) counts what it reported instead of crashing here.
    ran = results["run"] if results["run"] is not None else len(results["pass"]) + len(results["fail"])
    if "--no-rerun" in flags or len(required) > RERUN_LIMIT or len(required) >= ran:
        if len(required) > RERUN_LIMIT:
            print(f"  Not re-running {len(required)} failures (more than {RERUN_LIMIT}): py -3 tools/test.py --failed")
        return EXIT_FAIL

    print(f"Re-running the {len(required)} failed required test(s) on their own...", flush=True)
    kept = [log.rename(log.with_name("run-failed.log")) for log in done.logs]
    again = run(["test " + f["name"] for f in required], extra, timeout)
    if again.broke:
        what_broke(again, timeout)
        return EXIT_FAIL
    still = {f["name"] for f in again.results["fail"]}
    passed_alone = [f for f in required if f["name"] not in still]
    for f in required:
        verdict = "fails on its own too" if f["name"] in still else "PASSED on its own (failed only in the big run)"
        print(f"  {f['name']}: {verdict}")
    print(f"  Re-run took {again.seconds:.0f} s. Log: {rel(again.logs[0])}; the first run's: {', '.join(rel(k) for k in kept)}")
    if len(passed_alone) == len(required):
        print("All failures passed on their own: likely order or load flakes (docs/agents/testing.md, 'Before you blame"
              " your change'). Not proof: check the message names nothing your change touched.")
        on_github("warning", "Passed on their own", ", ".join(f["name"] for f in passed_alone))
        return EXIT_FLAKY
    return EXIT_FAIL


def on_github(kind, title, message):
    """Shows on GitHub's page of the run, so a failure can be read without its logs."""
    if ON_GITHUB:
        line = " ".join(message.split())[:900].replace("%", "%25")
        print(f"::{kind} title={title}::{line}")


def summary_line(done):
    results = done.results
    passed_req = sum(1 for p in results["pass"] if p["required"])
    failed_req = sum(1 for f in results["fail"] if f["required"])
    failed_opt = sum(1 for f in results["fail"] if not f["required"])
    total_req = passed_req + failed_req
    picked = f" (picked {results['picked']} of {results['of']})" if results["picked"] is not None else ""
    head = (f"PASSED all {total_req} required tests" if failed_req == 0
            else f"FAILED {failed_req} of {total_req} required tests")
    if failed_opt:
        head += f", {failed_opt} optional failed"
    timing = phases(done)
    return f"{head}{picked} in {done.seconds:.0f} s" + (f" [{timing}]" if timing else "")


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
