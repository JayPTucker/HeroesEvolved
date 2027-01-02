#!/usr/bin/env python3
"""Run the quick checks at once, in parallel, with one line each (and the tail of any that fails).

    py -3 tools/checks.py            blueprints, skill content, balance, poses, configured numbers in text, what may
                                     draw over the dialogue box, clocks, buffers several things would share
    py -3 tools/checks.py --build    the same, plus ./gradlew build (what GitHub runs before the game tests)

Blueprint validation and the skill-content check are what GitHub runs. balance.py --check and pose-audit.py --check
are the checks AGENTS.md asks for after a cost or gesture change. balance.py reads the action costs the last game-test
run dumped (the full suite's or tools/test.py's): run the tests first if it says the dump is missing or stale.
Exit code: 0 if every check passed, 1 otherwise.
"""

import os
import subprocess
import sys
import time
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TAIL = 15


def checks(build):
    py = [sys.executable]
    blueprints = sorted(str(p.relative_to(ROOT)) for p in (ROOT / "src/main/resources/data/heroesevolved/blueprints").glob("*.blueprint"))
    found = [
        ("blueprints", py + ["tools/blueprint.py", "validate"] + blueprints),
        ("skill content", py + ["tools/verify-skill-content.py"]),
        ("balance", py + ["tools/balance.py", "--check"]),
        ("poses", py + ["tools/pose-audit.py", "--check"]),
        ("configured text", py + ["tools/configured-text.py", "--check"]),
        ("overlay order", py + ["tools/overlay-order.py", "--check"]),
        ("shared buffers", py + ["tools/shared-buffers.py", "--check"]),
        ("clocks", py + ["tools/clock-check.py", "--check"]),
    ]
    if build:
        wrapper = str(ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew"))
        found.append(("gradle build", [wrapper, "build", "--console=plain"]))
    return found


def run(name, command):
    start = time.time()
    env = dict(os.environ, PYTHONIOENCODING="utf-8")
    done = subprocess.run(command, cwd=ROOT, env=env, capture_output=True, text=True, encoding="utf-8", errors="replace")
    return name, done.returncode, time.time() - start, (done.stdout + done.stderr).strip().splitlines()


def main(argv):
    if "--help" in argv or "-h" in argv:
        print(__doc__)
        return 0
    todo = checks("--build" in argv)
    with ThreadPoolExecutor(max_workers=len(todo)) as pool:
        results = list(pool.map(lambda c: run(*c), todo))
    failed = 0
    for name, code, seconds, lines in results:
        print(f"{'PASS' if code == 0 else 'FAIL'}  {name}  ({seconds:.0f} s)")
        if code != 0:
            failed += 1
            for line in lines[-TAIL:]:
                print("      " + line[:300])
    print("All checks passed." if not failed else f"{failed} check(s) failed.")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
