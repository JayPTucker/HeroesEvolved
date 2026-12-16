#!/usr/bin/env python3
"""Run game tests by name and print a short verdict instead of a 9 MB log.

    py -3 tools/test.py DialogueGameTests                     a class (simple or full name, or its .java path)
    py -3 tools/test.py DialogueGameTests.aSceneThatTakesEveryoneEndsItQuietly    one test (Class.method or Class#method)
    py -3 tools/test.py aSceneThatTakesEveryoneEndsItQuietly  a test by method name (or its lowercase log name)
    py -3 tools/test.py story/dialogue village/overload       packages (slashes or dots), any mix of targets
    py -3 tools/test.py --failed                              what failed last time
    py -3 tools/test.py --all                                 every test (what CI runs, in its own world folder)
    py -3 tools/test.py --summary [path/to/latest.log]        summarise any game-test log (CI's, a focused script's)

Every test source is compiled (incrementally, into the same classes the full suite uses), so helpers never have to be
listed; the tests are picked inside the game (src/gametest/.../harness/TestRunHarness). Gradle's own output goes to
build/test-run-world/gradle-output.txt and the game's to build/test-run-world/logs/.

Required tests that fail in a run of many are re-run on their own once (--no-rerun to skip). One that then passes is
reported as "passed on its own", never hidden.

Options: --no-rerun, --timeout MINUTES (default 15, 40 with --all), and Gradle arguments after "--" (e.g. -- -Pmca).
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

ROOT = Path(__file__).resolve().parent.parent
TEST_SRC = ROOT / "src/gametest/java"
MAIN_SRC = ROOT / "src/main/java"
BASE_PACKAGE = "com.jayptucker.heroesevolved"
WORLD = ROOT / "build/test-run-world"
FILTER = WORLD / "test-filter.txt"
RESULTS = WORLD / "test-results.txt"
LAST_FAILED = WORLD / "last-failed.txt"
GRADLE_OUT = WORLD / "gradle-output.txt"
LATEST_LOG = WORLD / "logs/latest.log"
RERUN_LIMIT = 10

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


def suggest(word, names):
    import difflib
    close = difflib.get_close_matches(word.lower(), [n.lower() for n in names], n=3, cutoff=0.6)
    return f" (did you mean {', '.join(close)}?)" if close else ""


# ---------------------------------------------------------------- running

def gradle_command(extra):
    wrapper = ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew")
    return [str(wrapper), "runGameTestServer", "--init-script", "tools/test.init.gradle", "--console=plain"] + extra


def kill_leftover_server():
    """Stops this checkout's game-test server if a timeout left it running (never the shared Gradle daemon)."""
    if os.name != "nt":
        subprocess.run(["pkill", "-f", f"{ROOT}/build/classes/java/rewindGameTest"], check=False)
        return
    pattern = str(ROOT / "build" / "classes" / "java" / "rewindGameTest")
    script = ("Get-CimInstance Win32_Process -Filter \"Name='java.exe'\" | Where-Object { $_.CommandLine -like '*"
              + pattern.replace("'", "''") + "*' -and $_.CommandLine -notlike '*GradleDaemon*' } | "
              "ForEach-Object { Stop-Process -Id $_.ProcessId -Force }")
    subprocess.run(["powershell", "-NoProfile", "-Command", script], check=False)


def run(filter_lines, extra, timeout_minutes):
    """One Gradle run. Returns (seconds, timed_out, gradle_exit)."""
    WORLD.mkdir(parents=True, exist_ok=True)
    for stale in (RESULTS, LATEST_LOG):
        if stale.exists():
            stale.unlink()
    if filter_lines is None:
        if FILTER.exists():
            FILTER.unlink()
    else:
        FILTER.write_text("\n".join(filter_lines) + "\n", encoding="utf-8")
    start = time.time()
    with open(GRADLE_OUT, "w", encoding="utf-8", errors="replace") as out:
        process = subprocess.Popen(gradle_command(extra), cwd=ROOT, stdout=out, stderr=subprocess.STDOUT)
        try:
            code = process.wait(timeout=timeout_minutes * 60)
            timed_out = False
        except subprocess.TimeoutExpired:
            process.kill()
            kill_leftover_server()
            code, timed_out = -1, True
    return time.time() - start, timed_out, code


def read_results():
    if not RESULTS.exists():
        return None
    r = {"run": None, "picked": None, "of": None, "pass": [], "fail": [], "done": False, "hung": False, "filter_error": None}
    for line in RESULTS.read_text(encoding="utf-8", errors="replace").splitlines():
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
        elif kind == "DONE":
            r["done"] = True
        elif kind == "HUNG_SHUTDOWN":
            r["hung"] = True
    return r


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


def phases(log, total):
    """'gradle 9 s, start 14 s, tests 2 s, stop 3 s' from the log's own timestamps."""
    if not log.exists():
        return ""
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
    if not (first and started and finished and last):
        return ""
    game = (last - first).total_seconds()
    bits = [f"Gradle {max(0, total - game):.0f} s", f"server start {(started - first).total_seconds():.0f} s",
            f"tests {(finished - started).total_seconds():.0f} s", f"stop {(last - finished).total_seconds():.0f} s"]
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


def what_broke(timed_out, minutes):
    """Why there is no verdict: compile errors, the dedicated-server check, a crash, or Gradle's own failure."""
    print("BROKEN: the run gave no verdict." if not timed_out else f"BROKEN: timed out after {minutes} min (server stopped).")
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
        return
    tracer = grep(GRADLE_OUT, r"A real dedicated server would crash", after=25, limit=26)
    if tracer:
        for line in tracer:
            print("  " + line)
        return
    crash = grep(LATEST_LOG, r"Exception in server tick loop|Game test server crashed|Failed to start|Crash report saved",
                 after=12, limit=26)
    for line in crash:
        print("  " + line)
    if not crash:
        for line in grep(GRADLE_OUT, r"What went wrong", after=6, limit=8):
            print("  " + line)
    print(f"Gradle output: {rel(GRADLE_OUT)}   Game log: {rel(LATEST_LOG)}")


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


def keep_log(name):
    if LATEST_LOG.exists():
        shutil.copyfile(LATEST_LOG, WORLD / "logs" / name)
        return WORLD / "logs" / name
    return LATEST_LOG


# ---------------------------------------------------------------- main

def main(argv):
    extra = []
    if "--" in argv:
        cut = argv.index("--")
        argv, extra = argv[:cut], argv[cut + 1:]
    flags = {a for a in argv if a.startswith("--")}
    args = [a for a in argv if not a.startswith("--")]
    if not argv or "--help" in flags or "-h" in args:
        print(__doc__)
        return EXIT_PASS
    timeout = 40 if "--all" in flags else 15
    if "--timeout" in flags:
        i = argv.index("--timeout")
        timeout = float(argv[i + 1])
        args.remove(argv[i + 1])
    index = Index()

    if "--summary" in flags:
        return summarise_log(Path(args[0]) if args else LATEST_LOG, index)

    if "--all" in flags:
        filter_lines, said = None, ["every test"]
    elif "--failed" in flags:
        if not LAST_FAILED.exists() or not LAST_FAILED.read_text(encoding="utf-8").strip():
            print("Nothing failed last time (no build/test-run-world/last-failed.txt).")
            return EXIT_PASS
        filter_lines = LAST_FAILED.read_text(encoding="utf-8").split()
        filter_lines = ["test " + n for n in filter_lines]
        said = [f"the {len(filter_lines)} test(s) that failed last time"]
    else:
        filter_lines, said, errors = resolve(args, index)
        if errors:
            for e in errors:
                print("No such target: " + e)
            return EXIT_BROKEN
    print("Running " + "; ".join(said) + f"  (Gradle output: {rel(GRADLE_OUT)})", flush=True)

    seconds, timed_out, _ = run(filter_lines, extra, timeout)
    results = read_results()
    if timed_out or results is None or not results["done"]:
        what_broke(timed_out, timeout)
        return EXIT_BROKEN
    log = keep_log("run-main.log")
    print(summary_line(results, seconds, log))
    if results["filter_error"]:
        print("  The test filter failed, so every test ran: " + results["filter_error"])
    if results["run"] == 0:
        print("  No test matched. Generated tests match by their lowercase name; see the log's 'Running test batch' lines.")
        return EXIT_BROKEN

    failed = results["fail"]
    for f in failed:
        show_failure(f, index)
    LAST_FAILED.write_text("\n".join(f["name"] for f in failed) + ("\n" if failed else ""), encoding="utf-8")
    tracer = grep(GRADLE_OUT, r"A real dedicated server would crash", after=25, limit=26)
    for line in tracer:
        print("  " + line)
    if results["hung"]:
        print(f"  (The server hung while stopping and was ended after its {20} s grace; the verdict above is complete.)")
    print(f"  Log: {rel(log)}")

    required = [f for f in failed if f["required"]]
    if tracer:
        return EXIT_BROKEN
    if not required:
        return EXIT_PASS
    # A results file without its RUN line (seen December 2026) counts what it reported instead of crashing here.
    ran = results["run"] if results["run"] is not None else len(results["pass"]) + len(results["fail"])
    if "--no-rerun" in flags or len(required) > RERUN_LIMIT or len(required) >= ran:
        if len(required) > RERUN_LIMIT:
            print(f"  Not re-running {len(required)} failures (more than {RERUN_LIMIT}): py -3 tools/test.py --failed")
        return EXIT_FAIL

    print(f"Re-running the {len(required)} failed required test(s) on their own...", flush=True)
    seconds2, timed_out2, _ = run(["test " + f["name"] for f in required], extra, timeout)
    again = read_results()
    if timed_out2 or again is None or not again["done"]:
        what_broke(timed_out2, timeout)
        return EXIT_FAIL
    log2 = keep_log("run-rerun.log")
    still = {f["name"] for f in again["fail"]}
    passed_alone = [f for f in required if f["name"] not in still]
    for f in required:
        verdict = "fails on its own too" if f["name"] in still else "PASSED on its own (failed only in the big run)"
        print(f"  {f['name']}: {verdict}")
    print(f"  Re-run took {seconds2:.0f} s. Log: {rel(log2)}")
    if len(passed_alone) == len(required):
        print("All failures passed on their own: likely order or load flakes (docs/agents/testing.md, 'Before you blame"
              " your change'). Not proof: check the message names nothing your change touched.")
        return EXIT_FLAKY
    return EXIT_FAIL


def summary_line(results, seconds, log):
    passed_req = sum(1 for p in results["pass"] if p["required"])
    failed_req = sum(1 for f in results["fail"] if f["required"])
    failed_opt = sum(1 for f in results["fail"] if not f["required"])
    total_req = passed_req + failed_req
    picked = f" (picked {results['picked']} of {results['of']})" if results["picked"] is not None else ""
    head = (f"PASSED all {total_req} required tests" if failed_req == 0
            else f"FAILED {failed_req} of {total_req} required tests")
    if failed_opt:
        head += f", {failed_opt} optional failed"
    timing = phases(log, seconds)
    return f"{head}{picked} in {seconds:.0f} s" + (f" [{timing}]" if timing else "")


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
