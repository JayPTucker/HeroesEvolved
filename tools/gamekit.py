"""What the tools that start the game share: compile, copy what was compiled, the command that starts a game, and hot code.

Used by tools/test.py, tools/preview.py and tools/live.py; it does nothing by itself.

A game started from here runs a copy of the compiled classes (build/<folder>/classes), so code can be edited and compiled while
it runs. The agent in tools/hot puts changed classes into a running game. JetBrains' Java takes almost any change (hot_java
finds one, or fetches it on a cloud machine); with an ordinary Java only changes inside a method go in, and everything else
starts the game afresh.
"""

import glob
import os
import re
import shutil
import subprocess
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CLASSES = ROOT / "build/classes/java"
RESOURCES = ROOT / "build/resources"
HOT_JAR = ROOT / "build/hot/hot.jar"
WINDOWS = os.name == "nt"
ON_CLOUD = os.environ.get("CLAUDE_CODE_REMOTE") == "true"
# JetBrains' Java 21 as the Nix cache keeps it, for cloud machines (they can't reach JetBrains' own download).
NIX_JBR = "/nix/store/jdbdww5pi2gz9vm478h62n688b44q9ph-jetbrains-jdk-21.0.9-b1163.86"
ASM = "jdk.internal.org.objectweb.asm"


# ---------------------------------------------------------------- compiling

def gradle(arguments, output, timeout=None):
    """Runs Gradle in the checkout, its output in a file. Returns its exit code, or None if it was stopped for the time."""
    wrapper = ROOT / ("gradlew.bat" if WINDOWS else "gradlew")
    output.parent.mkdir(parents=True, exist_ok=True)
    with open(output, "w", encoding="utf-8", errors="replace") as out:
        process = subprocess.Popen([str(wrapper), *arguments, "--console=plain"], cwd=ROOT, stdout=out, stderr=subprocess.STDOUT)
        try:
            return process.wait(timeout=timeout)
        except subprocess.TimeoutExpired:
            process.kill()
            return None


def newest(*places):
    """The latest change to any file or folder in these (a deleted file shows as its folder's change)."""
    latest = 0
    for place in places:
        place = Path(place)
        if not place.exists():
            continue
        latest = max(latest, place.stat().st_mtime)
        if place.is_dir():
            for folder, _, files in os.walk(place):
                latest = max(latest, os.stat(folder).st_mtime)
                for name in files:
                    try:
                        latest = max(latest, os.stat(os.path.join(folder, name)).st_mtime)
                    except FileNotFoundError:
                        pass
    return latest


BUILD_FILES = ["build.gradle", "settings.gradle", "gradle.properties", "src/main"]


def compiled(stamp, sources, key):
    """Whether what {@code stamp} was written for is still what the sources say, so Gradle needn't run at all."""
    if not stamp.exists() or stamp.read_text(encoding="utf-8") != key:
        return False
    return newest(*[ROOT / s for s in BUILD_FILES + sources]) < stamp.stat().st_mtime


def compile_with(tasks, output, stamp, sources, key):
    """Gradle's incremental compile, unless nothing changed. Returns (worked, seconds)."""
    start = time.time()
    if compiled(stamp, sources, key):
        return True, 0.0
    stamp.unlink(missing_ok=True)
    began = time.time()
    if gradle(tasks, output) != 0:
        return False, time.time() - start
    stamp.parent.mkdir(parents=True, exist_ok=True)
    stamp.write_text(key, encoding="utf-8")
    os.utime(stamp, (began, began))   # something saved while it compiled is compiled next time
    return True, time.time() - start


# ---------------------------------------------------------------- the copy a game runs from

def class_changes(source, copy):
    """The class files that differ between a compiled folder and a game's copy of it: (changed or new, gone), as relative paths."""
    def listed(base):
        found = {}
        for folder, _, files in os.walk(base):
            for name in files:
                path = os.path.join(folder, name)
                st = os.stat(path)
                found[os.path.relpath(path, base).replace("\\", "/")] = (st.st_size, st.st_mtime_ns)
        return found
    new, old = listed(source), listed(copy)
    changed = []
    for name, seen in new.items():
        if old.get(name) == seen:
            continue
        if name in old and old[name][0] == seen[0] and (Path(source) / name).read_bytes() == (Path(copy) / name).read_bytes():
            shutil.copystat(Path(source) / name, Path(copy) / name)
            continue
        changed.append(name)
    return changed, [name for name in old if name not in new]


def copy_classes(source, copy, changed=None, gone=()):
    if changed is None:
        changed, gone = class_changes(source, copy)
    for name in changed:
        to = Path(copy) / name
        to.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(Path(source) / name, to)
    for name in gone:
        (Path(copy) / name).unlink(missing_ok=True)


# ---------------------------------------------------------------- starting a game

def java_of(home):
    return Path(home) / "bin" / ("java.exe" if WINDOWS else "java")


def takes_everything(java):
    """Whether this is a Java 21 that can take new methods, fields and lambdas into a running game."""
    try:
        said = subprocess.run([str(java), "-XX:+AllowEnhancedClassRedefinition", "-version"], capture_output=True, text=True, timeout=30)
    except (OSError, subprocess.TimeoutExpired):
        return False
    return said.returncode == 0 and re.search(r'version "21\.', said.stderr + said.stdout) is not None


def hot_java():
    """JetBrains' Java 21 if this machine has one (HEROES_JBR, an IntelliJ's own, or the Nix cache's on a cloud machine), else None."""
    note = ROOT / "build/hot/java.txt"
    if note.exists():
        found = note.read_text(encoding="utf-8").strip()
        if found and java_of(found).exists():
            return found
        if not found and time.time() - note.stat().st_mtime < 24 * 3600:
            return None
    homes = [os.environ.get("HEROES_JBR")]
    if ON_CLOUD and shutil.which("nix-store") and not Path(NIX_JBR).exists():
        subprocess.run(["nix-store", "--realise", NIX_JBR], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=240)
    homes += [NIX_JBR, NIX_JBR + "/lib/openjdk"]
    if WINDOWS:
        for base in (r"C:\Program Files\JetBrains\*\jbr", os.path.expandvars(r"%LOCALAPPDATA%\Programs\IntelliJ IDEA*\jbr"),
                     os.path.expandvars(r"%USERPROFILE%\.jdks\jbr*21*")):
            homes += sorted(glob.glob(base), reverse=True)
    else:
        homes += sorted(glob.glob("/Applications/IntelliJ IDEA*.app/Contents/jbr/Contents/Home")
                        + glob.glob(os.path.expanduser("~/Library/Java/JavaVirtualMachines/jbr*21*/Contents/Home")))
    chosen = next((h for h in homes if h and java_of(h).exists() and takes_everything(java_of(h))), "")
    note.parent.mkdir(parents=True, exist_ok=True)
    note.write_text(chosen, encoding="utf-8")
    return chosen or None


def hot_jar():
    """The agent in tools/hot, compiled if it changed."""
    source = ROOT / "tools/hot/Hot.java"
    if HOT_JAR.exists() and HOT_JAR.stat().st_mtime > source.stat().st_mtime:
        return HOT_JAR
    classes = HOT_JAR.parent / "classes"
    shutil.rmtree(classes, ignore_errors=True)
    classes.mkdir(parents=True)
    manifest = HOT_JAR.parent / "manifest.txt"
    manifest.write_text("Main-Class: Hot\nPremain-Class: Hot\nAgent-Class: Hot\nCan-Redefine-Classes: true\nCan-Retransform-Classes: true\n"
                        f"Add-Exports: java.base/{ASM} java.base/{ASM}.tree java.base/{ASM}.util\n", encoding="utf-8")
    tools = Path(java_home()) / "bin"
    exports = [x for p in ("", ".tree", ".util") for x in ("--add-exports", f"java.base/{ASM}{p}=ALL-UNNAMED")]
    subprocess.run([str(tools / "javac"), "-nowarn", "-d", str(classes), *exports, str(source)], check=True, capture_output=True, text=True)
    subprocess.run([str(tools / "jar"), "cfm", str(HOT_JAR), str(manifest), "-C", str(classes), "."], check=True, capture_output=True)
    return HOT_JAR


def java_home():
    if os.environ.get("JAVA_HOME"):
        return os.environ["JAVA_HOME"]
    java = shutil.which("java")
    return str(Path(java).resolve().parent.parent) if java else ""


def argument_file(path):
    """The lines of one of ModDevGradle's argument files, without its comments."""
    return [line for line in Path(path).read_text(encoding="utf-8").splitlines() if line.strip() and not line.startswith("#")]


def start_game(kind, folder, classpath, mod_folders, jvm=(), program=(), java=None, env=None, output=None, drop=()):
    """Starts a game as Gradle's run task would, in {@code folder}, without Gradle.

    kind: ModDevGradle's name for the run (gameTestServer, client, server), whose argument files Gradle has written.
    mod_folders: the class and resource folders that are the mod. classpath: Gradle's own for the run, as a string.
    """
    folder = Path(folder)
    folder.mkdir(parents=True, exist_ok=True)
    vm = [line for line in argument_file(ROOT / f"build/moddev/{kind}RunVmArgs.txt") if not line.startswith(tuple(drop) + ("-javaagent",))]
    arguments = folder / "vm-args.txt"
    arguments.write_text("\n".join(vm + list(jvm)) + "\n", encoding="utf-8")
    runner = java_of(java or java_home())
    command = [str(runner), "-Dfml.modFolders=" + os.pathsep.join("heroesevolved%%" + str(f) for f in mod_folders), f"@{arguments}",
               "-Dfile.encoding=UTF-8", "-Duser.country=US", "-Duser.language=en", "-cp", classpath, "net.neoforged.devlaunch.Main",
               f"@{ROOT / f'build/moddev/{kind}RunProgramArgs.txt'}", *program]
    out = open(output, "w", encoding="utf-8", errors="replace") if output else subprocess.DEVNULL
    apart = {"creationflags": subprocess.CREATE_NEW_PROCESS_GROUP} if WINDOWS else {"start_new_session": True}
    return subprocess.Popen(command, cwd=folder, env={**os.environ, **(env or {})}, stdin=subprocess.DEVNULL, stdout=out,
                            stderr=subprocess.STDOUT, **apart)


def alive(pid):
    if pid is None:
        return False
    if WINDOWS:
        said = subprocess.run(["tasklist", "/FI", f"PID eq {pid}", "/NH"], capture_output=True, text=True).stdout
        return str(pid) in said and "java" in said.lower()
    try:
        with open(f"/proc/{pid}/stat") as f:
            return f.read().rsplit(")", 1)[1].split()[0] != "Z"
    except FileNotFoundError:
        if Path("/proc/self").exists():
            return False
    except OSError:
        return False
    try:
        os.kill(pid, 0)
        return True
    except OSError:
        return False


def stop(pid):
    if not alive(pid):
        return
    if WINDOWS:
        subprocess.run(["taskkill", "/F", "/PID", str(pid)], capture_output=True)
    else:
        os.kill(pid, 9)


def tell(pid, folder, *command, wait=30):
    """Asks the agent in a running game (see tools/hot/Hot.java) and returns what it answers."""
    folder = Path(folder)
    folder.mkdir(parents=True, exist_ok=True)
    answer, request = folder / "answer.txt", folder / "request.txt"
    answer.unlink(missing_ok=True)
    request.write_text("\n".join([str(answer), *map(str, command)]) + "\n", encoding="utf-8")
    env = {k: v for k, v in os.environ.items() if k not in ("JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS")}
    said = subprocess.run([str(java_of(java_home())), "--add-modules", "jdk.attach", "-jar", str(hot_jar()), str(pid), str(request)],
                          capture_output=True, text=True, env=env)
    end = time.time() + wait
    while time.time() < end and said.returncode == 0:
        if answer.exists():
            return answer.read_text(encoding="utf-8").rstrip()
        time.sleep(.05)
    return "The game didn't answer. " + (said.stderr or "").strip()[-600:]
