#!/usr/bin/env python3
"""Pictures of Sylar's last cut, from the burst to his kneeling, without opening the game (about three seconds).

    py -3 tools/cut-stills.py                              the whole of it, three friends, Peter and Claire both there
    py -3 tools/cut-stills.py --friends 0 --cast NONE      alone, with neither of them (casts: NONE PETER CLAIRE BOTH)
    py -3 tools/cut-stills.py --at 186,212,276             only these ticks after his last hit
    py -3 tools/cut-stills.py --other-side                 the lens on the other side of them (the ground decides which)
    py -3 tools/cut-stills.py --grip                       the fists on the sword in him, from four sides, and how far off they are
    py -3 tools/cut-stills.py --pose END_RISE --at 0,8,16  one gesture from the side and from ahead, at these ages
    py -3 tools/cut-stills.py --actor BLOWN --at 0,3,13    an actor's pose (story/actor/ActorMotion) the same way
    py -3 tools/cut-stills.py --actor HIM --at 0,60,84,92  Sylar (RuptureMotion) on the victory's clock; HIM_ALONE without Peter;
                                                           --at=-810 is 190 on the cut's own clock (less 1000); HIM_DOWN
                                                           for him in the parting (PartingGeometry), ticks into it
    py -3 tools/cut-stills.py --parting --at 300,350,440   with whoever came back still there (the ending that is undone)
    py -3 tools/cut-stills.py --tries --at 773,804,1116    all the times they tried it, from the mark scratched before the lens, on
                                                           that film's own clock (TriesGeometry)

Bodies are posed by the mod's own code (endgame/LastCutMotion, client/CutPoses) and seen through the film's own lens
(client/hole/BurstLens), on a plain floor: judge poses and framing here, and effects, skins and ground in
reckoning-preview. The picture is build/cut-stills/stills.png. --fresh reads the classpath again after a dependency change.
"""
import argparse
import os
import subprocess
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "build/cut-stills"
CLASSPATH = OUT / "classpath.txt"
SKIN = "assets/minecraft/textures/entity/player/wide/steve.png"


def run(*command):
    done = subprocess.run([str(c) for c in command], cwd=ROOT, capture_output=True, text=True, encoding="utf-8", errors="replace")
    if done.returncode:
        sys.exit("\n".join((done.stdout + done.stderr).splitlines()[-40:]))
    return done.stdout


def main():
    ask = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ask.add_argument("--friends", type=int, default=3)
    ask.add_argument("--cast", default="BOTH", choices=["NONE", "PETER", "CLAIRE", "BOTH"])
    ask.add_argument("--at")
    ask.add_argument("--pose")
    ask.add_argument("--actor")
    ask.add_argument("--grip", action="store_true")
    ask.add_argument("--other-side", action="store_true")
    ask.add_argument("--parting", action="store_true")
    ask.add_argument("--tries", action="store_true")
    ask.add_argument("--fresh", action="store_true")
    a = ask.parse_args()
    OUT.mkdir(parents=True, exist_ok=True)
    gradle = [ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew"), "-q", "compileJava"]
    if a.fresh or not CLASSPATH.exists():
        gradle += ["--init-script", "tools/cut-stills/classpath.init.gradle", "cutStillsClasspath"]
    run(*gradle)
    java = Path(os.environ["JAVA_HOME"]) / "bin" if "JAVA_HOME" in os.environ else Path()
    run(java / "javac", f"@{CLASSPATH}", "-nowarn", "-proc:none", "-encoding", "UTF-8", "-d", OUT / "classes", ROOT / "tools/cut-stills/CutStills.java")
    skin = OUT / "steve.png"
    if not skin.exists():
        for jar in (ROOT / "build/moddev/artifacts").glob("*client-extra*.jar"):
            with zipfile.ZipFile(jar) as z:
                skin.write_bytes(z.read(SKIN))
    picture = OUT / "stills.png"
    if a.grip:
        print(run(java / "java", f"@{CLASSPATH}", "CutStills", skin, "stab", picture, a.at or "3,12,34,77"))
    elif a.tries:
        print(run(java / "java", f"@{CLASSPATH}", "CutStills", skin, "tries", picture, a.at or "758,766,773,782,804,830,846,856,885,900,908,930"))
    elif a.actor:
        run(java / "java", f"@{CLASSPATH}", "CutStills", skin, "actor", picture, a.actor, a.at or "0,2,4,6,8,10,13,16,20,25,30,40")
    elif a.pose:
        run(java / "java", f"@{CLASSPATH}", "CutStills", skin, "turn", picture, a.pose, a.at or "0,2,4,6,8,10,12,14,17,20,24,28")
    else:
        late = 118 if a.friends else 0
        ticks = [97, 104, 112, 120, 130, 140, 147, 150, 153, 158, 166] + ([174, 184, 200, 224, 240, 254, 264, 274, 284] if late else [])
        stays = 330 if a.parting else 0
        parted = [172 + late + p for p in (3, 20, 40, 48, 60, 90, 130, 150, 180, 220, 236, 250, 275, 300, 322)] if a.parting else []
        late += stays
        run(java / "java", *(["-Dparting=true"] if a.parting else []), f"@{CLASSPATH}", "CutStills", skin, "film", picture, a.friends, a.cast,
            a.at or ",".join(str(t) for t in ticks + parted + [t + late for t in (178, 188, 200, 214, 224, 232)]),
            "other" if a.other_side else "")
    print(picture)


main()
