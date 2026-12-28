#!/usr/bin/env python3
"""Gets a fresh machine ready, so the first test, preview or live game on it doesn't wait for downloads:

    py -3 tools/ready.py

Compiles the mod with its tests and previews, fetches Minecraft with its assets and libraries, and the Java that takes new code
into a running game. Nothing needs it: each tool fetches what it lacks. A cloud machine's setup script runs it once, before
anybody is waiting. It says what it could not get, and always ends well, since a setup script that fails stops the machine.
"""

import sys
import threading
import time

import gamekit
import live
import test as tests


def step(what, work):
    began = time.time()
    try:
        said = work()
    except (Exception, SystemExit) as why:
        said = f"no: {why}"
    print(f"{what}: {said} ({time.time() - began:.0f} s)", flush=True)


def compile_tests():
    tests.WORLD.mkdir(parents=True, exist_ok=True)
    return "ready" if tests.compile_tests([])[0] else f"no, see {tests.rel(tests.GRADLE_OUT)}"


def client():
    live.launch("client")
    return "ready"


def hot():
    java = gamekit.hot_java()
    gamekit.hot_jar()
    return "ready" if java else "no Java here takes everything, so new methods and fields need a new start"


def main():
    if len(sys.argv) > 1:
        sys.exit(__doc__)
    java = threading.Thread(target=step, args=("New code in a running game", hot))
    java.start()
    step("Tests", compile_tests)
    step("The game itself", client)
    java.join()


if __name__ == "__main__":
    main()
