"""Launches a CurseForge modpack with our mod in it, the way the launcher does, and runs the client mods check there.

A moddev run (tools/client-mods-check.init.gradle) breaks big packs in ways players never see: it recompiles
Minecraft (renumbering the lambdas other mods' mixins target), passes log4j a Windows path some mods parse as a URI,
and makes Jade assert every plugin's translations. So a modpack is checked in production: the pack's own NeoForge
from the CurseForge install, its mods, configs and scripts, and our mod as a jar. Build the jar first:

    ./gradlew modpackCheckJar --init-script tools/modpack-check.init.gradle
    py -3 tools/find-mixin-clashes.py "<instance>/mods"
    py -3 tools/modpack-check.py "C:/Users/<you>/curseforge/minecraft/Instances/<pack>"

It copies the instance (never its saves) into build/modpack-check, adds our jar and any required mod the pack lacks
(Simple Voice Chat, Simple Radio, Lexiconfig), starts the game offline as "Player" with the check's flags (a normal
world, then every base action of every power at three zombies and an Eclipse; uitest/ClientModsCheck), and waits.
Photographs land in build/modpack-check/screenshots. It prints the check's result lines, our mixin warnings and any
exception that names our package, and exits 1 if the game crashed or the check reported a failure. Nothing is
downloaded: every library must already be in the CurseForge install, which it is once the pack has been played.

Options: --install <CurseForge minecraft/Install folder>, --game-dir <folder>, --xmx <size> (default 10G),
--no-drill (title, world, one power and the menus only), --ragdoll-time (a superflat world, a Space-Time player and only
the ragdoll-in-stopped-and-slowed-time steps: minutes, not a normal world's generation), --timeout <minutes> (default 45).

How smoothly the cutscenes play in the pack (cutscene/FilmPerf; every frame is written down, and tools/film-perf.py
puts two runs side by side): --films <ids, or "all"> (chapterthree*4 puts four in it), with --label <name> (its numbers
land in build/film-perf/<name>), --jar <file> (another build of the check jar, for a "before"), --shaders on|off (Iris, in
the copy only), --world-age <ticks> (default 26112551, a world played for a year), --stall <ms a tick>/<ms>/<every s>
(a server that can't keep up), --shots <ticks> (photographs to compare the look), --gl-errors (who makes each one),
--rain (other mods draw a good deal for it) and --no-recording (no Java recording, whose own
bookkeeping stops the game for about 100 ms every 10 seconds).

What the pack's mods can hold, freeze or catch a creature with, tried on husks and then on Sylar (uitest/SylarPackTraps):
--sylar-traps, with --part 0/2 and 1/2 for two games side by side (each its own --game-dir), --only and --skip (patterns of
ids) and --stages (touch,blocks,effects,items,spells,amulets,plain,sylar,others). --done <results.tsv> goes on with the blocks from a
run that stopped part-way. Its table is sylar-pack-traps/results.tsv
in the game folder.
"""
import argparse
import json
import os
import pathlib
import re
import shutil
import subprocess
import sys
import time
import tomllib
import zipfile

ROOT = pathlib.Path(__file__).resolve().parents[1]
BUILT = ROOT / "build/modpack-check-jar"
# Instance folders that are the player's, or the launcher's, not the pack's: never copied.
SKIP = {"saves", "logs", "crash-reports", "screenshots", "downloads", "simplebackups", "journeymap", "mods", "local",
        "backups", "minecraftinstance.json", "manifest.json", "modlist.html", "usercache.json", "usernamecache.json"}
# Mods we require that a pack may not ship, by mod id -> jar name prefix in build/modpack-check-jar/required.
REQUIRED = {"voicechat": "simple-voice-chat", "simpleradio": "simple-radio", "lexiconfig": "lexiconfig"}


def rules_allow(rules, features=()):
    """Mojang's library and argument rules for 64-bit Windows (or this OS), with the named features on."""
    if not rules:
        return True
    os_name = {"nt": "windows", "posix": "osx" if sys.platform == "darwin" else "linux"}[os.name]
    allowed = False
    for rule in rules:
        ok = True
        if "os" in rule:
            want = rule["os"]
            if "name" in want and want["name"] != os_name:
                ok = False
            # Mojang names only 32-bit "x86" in its rules; this runs 64-bit.
            if "arch" in want and want["arch"] not in ("x86_64", "amd64"):
                ok = False
        if "features" in rule:
            ok = ok and all(bool(v) == (k in features) for k, v in rule["features"].items())
        if ok:
            allowed = rule["action"] == "allow"
    return allowed


def library_path(lib):
    artifact = lib.get("downloads", {}).get("artifact")
    if artifact and artifact.get("path"):
        return artifact["path"]
    group, name, version, *rest = lib["name"].split(":")
    classifier = "-" + rest[0] if rest else ""
    return f"{group.replace('.', '/')}/{name}/{version}/{name}-{version}{classifier}.jar"


def load_version(install, name):
    """The version JSON with its parents merged in, as the launcher reads it."""
    data = json.loads((install / "versions" / name / f"{name}.json").read_text(encoding="utf-8"))
    if "inheritsFrom" not in data:
        return data
    parent = load_version(install, data["inheritsFrom"])
    merged = dict(parent)
    # A null in the child (NeoForge 21.1.268 writes "assetIndex": null) keeps the parent's value, as the launcher does.
    merged.update({k: v for k, v in data.items() if k not in ("libraries", "arguments") and v is not None})
    # The child's libraries come first and win over the parent's copy of the same artifact.
    seen, libraries = set(), []
    for lib in data.get("libraries", []) + parent.get("libraries", []):
        group, artifact, *_ = lib["name"].split(":")
        key = (group, artifact, lib["name"].split(":")[3] if lib["name"].count(":") > 2 else "")
        if key not in seen:
            seen.add(key)
            libraries.append(lib)
    merged["libraries"] = libraries
    merged["arguments"] = {kind: parent.get("arguments", {}).get(kind, []) + data.get("arguments", {}).get(kind, [])
                           for kind in ("jvm", "game")}
    merged["jar_owner"] = data["inheritsFrom"] if not (install / "versions" / name / f"{name}.jar").is_file() else name
    return merged


def expand(args, values, features=()):
    out = []
    for arg in args:
        if isinstance(arg, dict):
            if not rules_allow(arg.get("rules"), features):
                continue
            value = arg["value"]
            items = value if isinstance(value, list) else [value]
        else:
            items = [arg]
        for item in items:
            out.append(re.sub(r"\$\{(\w+)\}", lambda m: values.get(m.group(1), m.group(0)), item))
    return out


def mod_ids(jar):
    try:
        with zipfile.ZipFile(jar) as z:
            if "META-INF/neoforge.mods.toml" not in z.namelist():
                return []
            data = tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode("utf-8", "replace"))
            return [m.get("modId") for m in data.get("mods", [])]
    except Exception:
        return []


def place(source, target):
    """Hard-links a jar when it can (same drive, never written), else copies it; skips one already there."""
    if target.exists() and target.stat().st_size == source.stat().st_size:
        return
    target.unlink(missing_ok=True)
    try:
        os.link(source, target)
    except OSError:
        shutil.copy2(source, target)


def sync(source, target):
    """Makes target a copy of source, copying only files that differ (a pack has tens of thousands of small ones)."""
    if source.is_file():
        stat = source.stat()
        if not (target.is_file() and target.stat().st_size == stat.st_size
                and int(target.stat().st_mtime) == int(stat.st_mtime)):
            shutil.copy2(source, target)
        return
    if target.is_file():
        target.unlink()
    target.mkdir(exist_ok=True)
    names = {child.name for child in source.iterdir()}
    for old in target.iterdir():
        if old.name not in names:
            shutil.rmtree(old) if old.is_dir() else old.unlink()
    for child in source.iterdir():
        sync(child, target / child.name)


def prepare(instance, game, extra):
    game.mkdir(parents=True, exist_ok=True)
    for item in instance.iterdir():
        if item.name in SKIP or item.name.endswith(".bak"):
            continue
        sync(item, game / item.name)
    mods = game / "mods"
    mods.mkdir(exist_ok=True)
    # The pack's own release of our mod stays out: with two copies of one mod id the game loads the pack's (a 1.3 jar
    # in the tester's pack, December 2026), and the check's code never ran. Only this folder's link goes.
    wanted = {jar.name: jar for jar in sorted((instance / "mods").glob("*.jar")) if "heroesevolved" not in mod_ids(jar)}
    wanted.update({jar.name: jar for jar in extra})
    for old in mods.glob("*.jar"):
        if old.name not in wanted:
            old.unlink()
    for name, jar in wanted.items():
        place(jar, mods / name)
    for leftover in ("preview-result.txt", "launch.log"):
        (game / leftover).unlink(missing_ok=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("instance", type=pathlib.Path)
    parser.add_argument("--install", type=pathlib.Path, default=pathlib.Path.home() / "curseforge/minecraft/Install")
    parser.add_argument("--game-dir", type=pathlib.Path, default=ROOT / "build/modpack-check")
    parser.add_argument("--xmx", default="10G")
    parser.add_argument("--no-drill", action="store_true")
    parser.add_argument("--ragdoll-time", action="store_true")
    parser.add_argument("--timeout", type=float, default=45)
    parser.add_argument("--films")
    parser.add_argument("--label", default="run")
    parser.add_argument("--jar", type=pathlib.Path, default=BUILT / "heroesevolved-check.jar")
    parser.add_argument("--shaders", choices=("on", "off"))
    parser.add_argument("--world-age", type=int, default=26112551)
    parser.add_argument("--stall", default="0/0/0")
    parser.add_argument("--shots", type=int, default=0)
    parser.add_argument("--gl-errors", action="store_true")
    parser.add_argument("--rain", action="store_true")
    parser.add_argument("--no-recording", action="store_true")
    parser.add_argument("--sylar-traps", action="store_true")
    parser.add_argument("--part", default="0/1")
    parser.add_argument("--only", default=".*")
    parser.add_argument("--skip", default="(?!)")
    parser.add_argument("--done", type=pathlib.Path)
    parser.add_argument("--stages")
    parser.add_argument("--builds", nargs="?", const="hut,stores,cells,all,town")
    parser.add_argument("--town", default="512x200")
    parser.add_argument("--weigh", choices=("sample", "count"))
    parser.add_argument("--space-only", action="store_true")
    parser.add_argument("--again", default="", help="a world an earlier --builds run left in the game folder's saves")
    parser.add_argument("--copy-again", action="store_true", help="with --again: the builds are copied again first")
    parser.add_argument("--record", type=pathlib.Path, help="a flight recording (.jfr): who uses the memory")
    parser.add_argument("--dump", type=pathlib.Path, help="write all of the game's memory to this file (as big as --xmx) if it runs out")
    parser.add_argument("--field", nargs="?", const="ways,items,spells,scrolls,amulets,shots,guns,bombs,machines,arm,beside,put,planes,quiet,speed,power,run,look")
    parser.add_argument("--wall", choices=("up", "none", "far"), default="up", help="with --field: the wall stands, or none does, or only one a hundred blocks off")
    parser.add_argument("--least", type=int, default=0)
    parser.add_argument("--perf", metavar="SAVE", help="what the pack weighs, and whose weight it is, in this world of the copy's saves (uitest/PackPerf)")
    parser.add_argument("--at", default="", help="with --perf: where to stand, x,y,z in the Overworld (else where the player last stood)")
    parser.add_argument("--heap", action="store_true", help="with --perf: all of the game's memory to files, too (5 GB each)")
    parser.add_argument("--set", action="append", default=[], metavar="FILE::PATTERN::NEW", help="a setting changed in the copy only: every match of a pattern in a file of the game folder")
    parser.add_argument("--jvm", action="append", default=[], metavar="FLAG", help="one more flag for Java, as --jvm=-XX:+UseSerialGC")
    parser.add_argument("--without", default="", help="mod files left out of the copy: a pattern, matched anywhere in the file name")
    args = parser.parse_args()

    ours = args.jar
    if not ours.is_file():
        sys.exit(f"No {ours}: run ./gradlew modpackCheckJar --init-script tools/modpack-check.init.gradle first")
    meta = json.loads((args.instance / "minecraftinstance.json").read_text(encoding="utf-8"))
    version = meta["baseModLoader"]["name"]
    install = args.install
    profile = load_version(install, version)

    present = {i for jar in (args.instance / "mods").glob("*.jar") for i in mod_ids(jar)}
    extra = [ours]
    for mod, prefix in REQUIRED.items():
        if mod in present:
            print(f"The pack already has {mod}")
            continue
        jars = sorted((BUILT / "required").glob(prefix + "*.jar"))
        if not jars:
            sys.exit(f"The pack lacks {mod} and build/modpack-check-jar/required has no {prefix} jar")
        print(f"The pack lacks {mod}: adding {jars[0].name}")
        extra.append(jars[0])

    libraries = install / "libraries"
    classpath, missing = [], []
    for lib in profile["libraries"]:
        if not rules_allow(lib.get("rules")):
            continue
        path = libraries / library_path(lib)
        (classpath if path.is_file() else missing).append(str(path))
    if missing:
        sys.exit("Libraries missing from the CurseForge install (play the pack once from CurseForge):\n  "
                 + "\n  ".join(missing))
    classpath.append(str(install / "versions" / profile["jar_owner"] / f"{profile['jar_owner']}.jar"))

    game = args.game_dir.resolve()
    print(f"Preparing {game} from {args.instance}")
    prepare(args.instance, game, extra)
    if args.shaders:
        # In the copy only: the player's own pack keeps its setting.
        iris = game / "config/iris.properties"
        text = re.sub(r"(?m)^enableShaders=.*$", f"enableShaders={'true' if args.shaders == 'on' else 'false'}", iris.read_text(encoding="utf-8"))
        iris.write_text(text, encoding="utf-8")
    if args.films:
        shutil.rmtree(game / "film-perf", ignore_errors=True)
        shutil.rmtree(game / "screenshots", ignore_errors=True)
    natives = game / "natives"
    natives.mkdir(exist_ok=True)
    values = {
        "natives_directory": str(natives), "launcher_name": "heroes-modpack-check", "launcher_version": "1",
        "classpath": os.pathsep.join(classpath), "classpath_separator": os.pathsep,
        "library_directory": str(libraries), "version_name": version, "game_directory": str(game),
        "assets_root": str(install / "assets"), "assets_index_name": profile["assetIndex"]["id"],
        "auth_player_name": "Player", "auth_uuid": "0d9b1b8a3c4f4e0e9a6b3f2c1d7e5a40", "auth_access_token": "0",
        "clientid": "", "auth_xuid": "", "user_type": "msa", "version_type": "release",
        "resolution_width": "1280", "resolution_height": "800",
    }
    java = install / "runtime" / profile.get("javaVersion", {}).get("component", "java-runtime-delta") / "windows-x64"
    java = next(java.glob("*/bin/java.exe"), None) if java.is_dir() else None
    if java is None:
        java = pathlib.Path(os.environ.get("JAVA_HOME", r"C:\Program Files\Java\jdk-21")) / "bin" / "java.exe"
    flags = {"heroes.preview.clientmods": "true", "heroes.check.world": "flat" if args.ragdoll_time else "normal",
             "heroes.check.everypower": "false" if args.no_drill or args.ragdoll_time else "true",
             "heroes.check.ragdolltime": "true" if args.ragdoll_time else "false",
             "heroes.check.mods": "heroesevolved,voicechat,simpleradio,lexiconfig,tacz"}
    if args.films:
        flags = {"heroes.preview.filmperf": "true", "heroes.check.films": "" if args.films == "all" else args.films,
                 "heroes.check.worldage": args.world_age, "heroes.check.stall": args.stall, "heroes.check.shots": args.shots,
                 "heroes.check.gldebug": "true" if args.gl_errors else "false", "heroes.check.rain": "true" if args.rain else "false",
                 "heroes.check.nojfr": "true" if args.no_recording else "false"}
    if args.sylar_traps:
        shutil.rmtree(game / "screenshots", ignore_errors=True)
        flags = {"heroes.preview.sylarpacktraps": "true", "heroes.check.part": args.part, "heroes.check.only": args.only, "heroes.check.skip": args.skip}
        if args.stages:
            flags["heroes.check.stages"] = args.stages
        if args.done:
            flags["heroes.check.done"] = args.done.resolve().as_posix()
    if args.builds:
        for old in ("screenshots", "builds-pack"):
            shutil.rmtree(game / old, ignore_errors=True)
        flags = {"heroes.preview.buildspack": "true", "heroes.check.builds": args.builds, "heroes.check.town": args.town, "heroes.check.weigh": str(bool(args.weigh)).lower(), "heroes.check.count": str(args.weigh == "count").lower(), "heroes.check.space-only": str(args.space_only).lower(), "heroes.check.again": args.again, "heroes.check.copy-again": str(args.copy_again).lower()}
    if args.field:
        for old in ("screenshots", "field-pack"):
            shutil.rmtree(game / old, ignore_errors=True)
        flags = {"heroes.preview.fieldpack": "true", "heroes.check.parts": args.field, "heroes.check.only": args.only, "heroes.check.skip": args.skip, "heroes.check.least": args.least, "heroes.check.wall": args.wall}
    if args.perf:
        for old in ("screenshots", "pack-perf"):
            shutil.rmtree(game / old, ignore_errors=True)
        flags = {"heroes.preview.packperf": "true", "heroes.check.save": args.perf, "heroes.check.heap": str(args.heap).lower(), "heroes.check.at": args.at}
    for change in args.set:
        name, pattern, new = change.split("::")
        text, n = re.subn(pattern, new, (game / name).read_text(encoding="utf-8"))
        (game / name).write_text(text, encoding="utf-8")
        print(f"Set in {name}: {n} x {new}")
    if args.without:
        for jar in sorted((game / "mods").glob("*.jar")):
            if re.search(args.without, jar.name, re.I):
                print(f"Left out: {jar.name}")
                jar.unlink()
    dump = ["-XX:+HeapDumpOnOutOfMemoryError", f"-XX:HeapDumpPath={args.dump}"] if args.dump else []
    if args.record:
        dump.append(f"-XX:StartFlightRecording=filename={args.record},settings=profile,dumponexit=true,maxsize=2g")
    dump += args.jvm
    if args.perf:
        dump += ["-XX:FlightRecorderOptions=stackdepth=256", "-XX:StartFlightRecording=settings=profile,maxsize=2g"]
    command = ([str(java), f"-Xmx{args.xmx}", f"-Xms{args.xmx}"] + dump
               + [f"-D{k}={v}" for k, v in flags.items()]
               + expand(profile["arguments"]["jvm"], values)
               + [profile["mainClass"]]
               + expand(profile["arguments"]["game"], values, features=("has_custom_resolution",)))
    print(f"Launching {version} with {len(classpath)} libraries and {len(list((game / 'mods').glob('*.jar')))} mods")
    started = time.time()
    with open(game / "launch.log", "w", encoding="utf-8", errors="replace") as log:
        process = subprocess.Popen(command, cwd=game, stdout=log, stderr=subprocess.STDOUT)
        try:
            process.wait(timeout=args.timeout * 60)
        except subprocess.TimeoutExpired:
            process.kill()
            print(f"Timed out after {args.timeout} minutes")
    print(f"The game ran {int(time.time() - started)} s and exited with {process.returncode}")

    if args.films:
        out = ROOT / "build/film-perf" / args.label
        shutil.rmtree(out, ignore_errors=True)
        for made in ("film-perf", "screenshots"):
            if (game / made).is_dir():
                shutil.copytree(game / made, out if made == "film-perf" else out / made, dirs_exist_ok=True)
        subprocess.run([sys.executable, str(ROOT / "tools/film-perf.py"), args.label])
    failed = False
    result = game / "preview-result.txt"
    if result.is_file():
        lines = result.read_text(encoding="utf-8").splitlines()
        for line in lines:
            if line != "PREVIEW_DONE":
                print(line)
        failed = any("FAIL" in line for line in lines)
    else:
        print("The check never finished: see launch.log, logs/latest.log and crash-reports")
        failed = True
    crashes = sorted((game / "crash-reports").glob("*.txt"), key=lambda p: p.stat().st_mtime)
    if crashes and crashes[-1].stat().st_mtime > started:
        print(f"Crash report: {crashes[-1]}")
        failed = True
    latest = game / "logs" / "latest.log"
    if latest.is_file():
        text = latest.read_text(encoding="utf-8", errors="replace").splitlines()
        ours_lines = [line for line in text if "heroesevolved.mixins.json" in line and ("WARN" in line or "ERROR" in line)]
        traces = [i for i, line in enumerate(text) if "at com.jayptucker.heroesevolved" in line]
        for line in ours_lines[:20]:
            print("MIXIN " + line)
        shown = set()
        for i in traces:
            start = i
            while start > 0 and text[start].lstrip().startswith(("at ", "...", "Caused by")) and i - start < 40:
                start -= 1
            if start not in shown:
                shown.add(start)
                print("EXCEPTION " + text[start].strip() + " / " + text[i].strip())
        print(f"{len(ours_lines)} mixin warning(s) of ours, {len(shown)} exception(s) through our code: see {latest}")
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()
