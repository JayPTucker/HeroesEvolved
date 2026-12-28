#!/usr/bin/env python3
"""Looks into a game that is running, and changes its code without starting it again.

    py -3 tools/live.py                                       the games that are up
    py -3 tools/live.py start server                          a development server on this machine (port 25565, offline, flat land)
    py -3 tools/live.py start Ann Ben                         a game for Ann and one for Ben, each in that server
    py -3 tools/live.py start client                          a game on its own, at the title screen
    py -3 tools/live.py swap                                  compiles, and puts what changed into every game that is up
    py -3 tools/live.py ask SuperMeter#FULL NewWorld#world    a static field's value, or what a static method returns
    py -3 tools/live.py run 'player.getHealth()'              runs a line of Java in the game and prints what it gives
    py -3 tools/live.py run --file try.java --in server       the same with a few lines ("return ..." prints something)
    py -3 tools/live.py look Ann                              a screenshot of what that game shows
    py -3 tools/live.py stuck                                 what a game that hangs is doing right now
    py -3 tools/live.py errors                                the exceptions in its log, each once
    py -3 tools/live.py stop [name]                           closes one, or all of them

It reaches every game started by this, by tools/test.py and by tools/preview.py, so a preview or a test that waits for something can be
asked what it sees. With several up, --in NAME says which (the name the first command shows).

run: on the server's own thread, or with --client on the client's. Ready to use there: server, level and player (the first one online), and
on the client mc, level and player. The code stands in the mod's root package, or beside a class you name, whose package-private members
it can then use: --beside Undercroft. Minecraft's common packages are imported.

swap takes new and changed methods, fields and lambdas, textures, models, shaders and sounds. It says so when a change needs a new start: a
mixin, an event listener, a static value worked out as a class loads. (With an ordinary Java only the insides of methods can change;
JetBrains' Java is used if IntelliJ is installed, or HEROES_JBR names one.)
"""

import argparse
import os
import re
import shutil
import subprocess
import sys
import time
from pathlib import Path

import gamekit
from gamekit import ROOT

LIVE = ROOT / "build/live"
PACKAGE = "com.jayptucker.heroesevolved"
PORT = 25565


# ---------------------------------------------------------------- which game

def name_of(game):
    return Path(game["folder"]).name


def chosen(name):
    """The games a command is for: the one named, or all that are up."""
    up = gamekit.games()
    if name:
        named = [g for g in up if name_of(g).lower() == name.lower()] or [g for g in up if name.lower() in name_of(g).lower()]
        if not named:
            sys.exit(f"No game called {name} is up." + (f" There is: {', '.join(map(name_of, up))}." if up else ""))
        return named
    if not up:
        sys.exit("No game is up. Start one with tools/live.py start, tools/test.py --stay or tools/preview.py --stay.")
    return up


def one(name):
    games = chosen(name)
    if len(games) > 1:
        sys.exit(f"Which one? --in {' | '.join(map(name_of, games))}")
    return games[0]


def tell(game, *command, wait=30):
    return gamekit.tell(game["pid"], Path(game["folder"]) / "asked", *command, wait=wait)


# ---------------------------------------------------------------- starting

def launch(kind):
    file = LIVE / f"{kind}.txt"
    arguments = ["gameLaunch", "--init-script", str(ROOT / "tools/launch.init.gradle"), f"-PlaunchFile={file}", f"-PlaunchRun={kind}"]
    ok, seconds = gamekit.compile_with(arguments, file.with_suffix(".gradle.txt"), file.with_suffix(".compiled"), ["tools/launch.init.gradle"], kind)
    if not ok:
        sys.exit("It didn't compile:\n" + "\n".join(errors_of(file.with_suffix(".gradle.txt"))))
    if seconds:
        print(f"Compiled in {seconds:.0f} s.")
    return gamekit.Launch(file), arguments


def errors_of(output):
    lines = output.read_text(encoding="utf-8", errors="replace").splitlines()
    return [line for line in lines if re.search(r"\.java:\d+: error|^\* What went wrong|^> ", line)][-25:] or lines[-25:]


def start(names, heap):
    for name in names:
        if any(name_of(g).lower() == name.lower() for g in gamekit.games()):
            print(f"{name} is up already.")
            continue
        folder = LIVE / name
        folder.mkdir(parents=True, exist_ok=True)
        server = name == "server"
        how, arguments = launch("server" if server else "client")
        java, jvm, env = gamekit.hot()
        if heap:
            jvm.append(f"-Xmx{heap}")
        program = []
        if server:
            (folder / "eula.txt").write_text("eula=true\n", encoding="utf-8")
            if not (folder / "server.properties").exists():
                (folder / "server.properties").write_text("\n".join([
                    "online-mode=false", "server-ip=127.0.0.1", f"server-port={PORT}", "level-type=minecraft\\:flat", "max-tick-time=-1",
                    "spawn-protection=0", "gamemode=creative", "enable-command-block=true", "motd=Heroes Evolved, live"]) + "\n", encoding="utf-8")
        else:
            env.update(gamekit.screen())
            if not (folder / "options.txt").exists():
                # Past the questions a first start asks, which would keep a player out of the server; and no pause while you type elsewhere.
                (folder / "options.txt").write_text("\n".join([
                    "version:3955", "onboardAccessibility:false", "skipMultiplayerWarning:true", "joinedFirstServer:true", "tutorialStep:none",
                    "pauseOnLostFocus:false"]) + "\n", encoding="utf-8")
            if name != "client":
                program = ["--username", name]
                if any(name_of(g) == "server" for g in gamekit.games()):
                    program += ["--quickPlayMultiplayer", f"localhost:{PORT}"]
        game = how.start(folder, how.copy(folder / "classes"), jvm=jvm, java=java, program=program, env=env, compiled_by=arguments)
        ready = "For help, type" if server else "Sound engine started"
        began, log = time.time(), folder / "game-output.txt"
        while ready not in log.read_text(encoding="utf-8", errors="replace"):
            if not gamekit.alive(game.pid):
                sys.exit(f"{name} stopped while it started:\n" + "\n".join(log.read_text(encoding="utf-8", errors="replace").splitlines()[-15:]) + f"\n{log}")
            if time.time() - began > 300:
                sys.exit(f"{name} isn't ready after five minutes: {log}")
            time.sleep(.5)
        print(f"{name} is up after {time.time() - began:.0f} s" + ("" if java else " (an ordinary Java: only the insides of methods can change)") + f". Log: {log.relative_to(ROOT)}")


# ---------------------------------------------------------------- changing code

RELOAD = "net.minecraft.client.Minecraft.getInstance().reloadResourcePacks(); return \"\";"


def swap(games):
    compiled, worst = {}, 0
    for game in games:
        arguments = tuple(game["compiled_by"])
        if arguments and arguments not in compiled:
            out = ROOT / "build/live/swap.gradle.txt"
            began = time.time()
            compiled[arguments] = gamekit.gradle(list(arguments), out) == 0
            if not compiled[arguments]:
                print("It didn't compile:\n" + "\n".join(errors_of(out)))
                return 2
            print(f"Compiled in {time.time() - began:.0f} s.")
        said = into(game)
        print(f"{name_of(game)}: {said}")
        worst = max(worst, int("start it again" in said))
    return worst


def into(game):
    """Puts what was compiled into one game. Returns what came of it, in words."""
    classes = assets = 0
    left = []
    for copy, source in game["copies"].items():
        if not Path(source).exists():
            continue
        changed, gone = gamekit.class_changes(source, copy)
        if Path(source).parent == gamekit.CLASSES:
            if not changed:
                continue
            said = tell(game, "swap", copy, source, *changed, wait=60)
            if not said.startswith("OK"):
                return "start it again, " + said.removeprefix("RESTART ")
            gamekit.copy_classes(source, copy, changed)
            classes += len(changed)
        elif changed or gone:
            gamekit.copy_classes(source, copy, changed, gone)
            assets += sum(f.startswith("assets/") for f in changed + gone)
            left += [f for f in changed + gone if not f.startswith("assets/")]
    parts = [f"{classes} classes changed"] if classes else []
    if assets:
        if "has no client" not in run(game, RELOAD, "client", None):
            parts.append(f"{assets} assets changed, it is loading them again")
    if left:
        parts.append(f"{left[0]} changed too" + (f" and {len(left) - 1} more" if len(left) > 1 else "") + ": /reload takes recipes, tags and loot; for anything else (blueprints, balance) start it again")
    return "; ".join(parts) or "nothing to change"


# ---------------------------------------------------------------- questions

def full_name(name):
    """The class a short name stands for (Outer$Inner works)."""
    if name.startswith("com.") or name.startswith("net."):
        return name
    outer, _, inner = name.partition("$")
    found = sorted(p for src in ("main", "gametest", "uitest") for p in (ROOT / "src" / src / "java").rglob(outer.replace(".", "/") + ".java"))
    if not found:
        sys.exit(f"No class called {name} in the mod.")
    if len(found) > 1:
        print("Several are called that; taking the first: " + ", ".join(str(p.relative_to(ROOT)) for p in found))
    path = found[0]
    while path.parent.name != "java":
        path = path.parent
    return ".".join(found[0].relative_to(path.parent).with_suffix("").parts) + ("$" + inner if inner else "")


def ask(game, questions, side):
    whole = []
    for question in questions:
        if "#" not in question:
            sys.exit(f"Ask as Class#fieldOrMethod, not {question}.")
        owner, _, member = question.partition("#")
        whole.append(full_name(owner) + "#" + member)
    return tell(game, "ask", side, *whole)


IMPORTS = """import java.util.*; import java.util.stream.*; import net.minecraft.core.*; import net.minecraft.core.registries.*; import net.minecraft.network.chat.*;
import net.minecraft.resources.*; import net.minecraft.server.*; import net.minecraft.server.level.*; import net.minecraft.world.*; import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.*; import net.minecraft.world.item.*; import net.minecraft.world.level.*; import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*; import net.minecraft.world.phys.*;"""
SERVER_SIDE = """MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        ServerPlayer player = server.getPlayerList().getPlayers().stream().findFirst().orElse(null);
        ServerLevel level = player == null ? server.overworld() : player.serverLevel();"""
CLIENT_SIDE = """var mc = net.minecraft.client.Minecraft.getInstance(); var player = mc.player; var level = mc.level;"""


def run(game, code, side, beside):
    """Compiles a few lines of Java and runs them on the game's own thread. Returns what they return."""
    beside = full_name(beside) if beside else PACKAGE + ".HeroesEvolved"
    package, name = beside.rpartition(".")[0], f"Live{int(time.time() * 1000)}"
    folder = Path(game["folder"]) / "asked" / name
    source = folder / (name + ".java")
    source.parent.mkdir(parents=True)
    code = code.strip()
    if ";" not in code:
        tries = [f"return {code};", code + "; return null;"]     # (a call that gives nothing back can't be returned)
    else:
        code = code if code.endswith((";", "}")) else code + ";"
        tries = [code, code + "\nreturn null;"] if re.search(r"\breturn\b", code) else [code + "\nreturn null;"]
    libraries = Path(re.search(r"-DlegacyClassPath\.file=(.*)", Path(game["vm_file"]).read_text(encoding="utf-8"))[1])
    classpath = os.pathsep.join([game["classpath"], *libraries.read_text(encoding="utf-8").splitlines()])
    arguments = folder / "javac.txt"
    arguments.write_text("-nowarn\n-proc:none\n-g\n-cp\n\"" + classpath.replace("\\", "\\\\") + "\"\n", encoding="utf-8")
    first = None
    for body in tries:
        head = f"package {package};\n{IMPORTS}\nfinal class {name} {{\n    static Object run() throws Exception {{\n        {CLIENT_SIDE if side == 'client' else SERVER_SIDE}\n"
        source.write_text(head + body + "\n    }\n}\n", encoding="utf-8")
        made = subprocess.run([str(Path(gamekit.java_home()) / "bin" / "javac"), f"@{arguments}", "-d", str(folder), str(source)], capture_output=True, text=True)
        if made.returncode == 0:
            return tell(game, "run", side, folder, f"{package}.{name}", beside)
        said = "\n".join(line for line in made.stderr.splitlines() if not re.match(r"Note:|\d+ error|Picked up", line))
        said = re.sub(re.escape(str(source)) + r":(\d+)", lambda m: f"line {int(m[1]) - head.count(chr(10))}", said)
        first = first or said
    return "It doesn't compile.\n" + first


def look(game):
    """A picture of the game as it is now, HUD and open screen included."""
    name = time.strftime("look-%H%M%S.png")
    said = run(game, f"net.minecraft.client.Screenshot.grab(mc.gameDirectory, \"{name}\", mc.getMainRenderTarget(), c -> {{ }}); return \"\";", "client", None)
    picture = Path(game["folder"]) / "screenshots" / name
    for _ in range(50):
        if picture.exists() and picture.stat().st_size:
            return str(picture.relative_to(ROOT))
        time.sleep(.1)
    return said or "It took no picture."


def stuck(game):
    """What the game's own threads are at, twice, half a second apart: the same place both times is where it hangs."""
    jcmd = Path(gamekit.java_home()) / "bin" / ("jcmd.exe" if gamekit.WINDOWS else "jcmd")
    seen = []
    for _ in range(2):
        dump = subprocess.run([str(jcmd), str(game["pid"]), "Thread.print"], capture_output=True, text=True).stdout
        seen.append({m[1]: m[2].strip("\n").splitlines()[:28] for m in re.finditer(r'^"(Server thread|Render thread)"[^\n]*\n(.*?)\n\n', dump, re.M | re.S)})
        time.sleep(.5)
    for thread, lines in seen[0].items():
        same = lines[1:6] == seen[1].get(thread, [])[1:6]
        print(f"{thread}, {'at the same place half a second later' if same else 'moving'}:")
        print("\n".join(lines))
    if not seen[0]:
        print("Its threads didn't answer: the whole game is stopped.")


def errors(game):
    """Every exception in the log once, how often it came, and the first lines of ours in it."""
    log = Path(game["folder"]) / "game-output.txt"
    found = {}
    lines = log.read_text(encoding="utf-8", errors="replace").splitlines()
    for i, line in enumerate(lines):
        if re.match(r"^(Caused by: )?[\w.$]+(Exception|Error)\b", line) and i + 1 < len(lines) and re.match(r"\s+at ", lines[i + 1]):
            trace = [t for t in lines[i + 1:i + 60] if re.match(r"\s+at ", t)]
            ours = [t.strip() for t in trace if "com.jayptucker" in t][:3] or [trace[0].strip()]
            key = line[:300] + "\n    " + "\n    ".join(ours)
            found.setdefault(key, [0, i + 1])[0] += 1
    for key, (times, at) in found.items():
        print(f"{times}x, first on line {at}: {key}")
    print(f"{len(found)} different exceptions in {log}")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("command", nargs="?", choices=["list", "start", "swap", "ask", "run", "look", "stuck", "errors", "stop"], default="list")
    parser.add_argument("what", nargs="*")
    parser.add_argument("--in", dest="game", help="which game, by the name the list shows")
    parser.add_argument("--client", action="store_true", help="on the client's side (ask, run)")
    parser.add_argument("--beside", help="run: the class whose package the code stands in")
    parser.add_argument("--file", help="run: the code, from a file")
    parser.add_argument("--heap", help="start: the most memory each may use, such as 2G")
    args = parser.parse_args()
    side = "client" if args.client else "server"
    if args.command == "list":
        for game in gamekit.games():
            print(f"{name_of(game)}  (process {game['pid']}, {Path(game['folder']).relative_to(ROOT)})")
        if not gamekit.games():
            print("No game is up.")
    elif args.command == "start":
        start(args.what or ["client"], args.heap)
    elif args.command == "swap":
        return swap(chosen(args.game or (args.what[0] if args.what else None)))
    elif args.command == "ask":
        print(ask(one(args.game), args.what, side))
    elif args.command == "run":
        code = Path(args.file).read_text(encoding="utf-8") if args.file else " ".join(args.what) or sys.stdin.read()
        print(run(one(args.game), code, side, args.beside))
    elif args.command == "look":
        print(look(one(args.game or (args.what[0] if args.what else None))))
    elif args.command == "stuck":
        stuck(one(args.game or (args.what[0] if args.what else None)))
    elif args.command == "errors":
        errors(one(args.game or (args.what[0] if args.what else None)))
    elif args.command == "stop":
        for game in chosen(args.game or (args.what[0] if args.what else None)):
            gamekit.stop(game["pid"])
            print(f"Closed {name_of(game)}.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
