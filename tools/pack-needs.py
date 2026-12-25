"""What would break if these mods left a pack: who requires each of them, and what the rest would then lack.

    py -3 tools/pack-needs.py "<instance>/mods" everycomp,moonlight,kubejs

Reads every jar's own list (META-INF/neoforge.mods.toml), those packed inside other jars too. Exits 1 if anything that
stays requires something that leaves. The type of a dependency is compared in small letters: Smarter Farmers writes
"REQUIRED", and a check that looked for "required" once said Moonlight could go, which stopped the game from loading.
"""
import argparse
import io
import pathlib
import sys
import tomllib
import zipfile


def read(jar, top, has, needs):
    try:
        listed = tomllib.loads(jar.read("META-INF/neoforge.mods.toml").decode("utf-8", "replace"))
    except KeyError:
        listed = {}
    except tomllib.TOMLDecodeError as broken:
        listed = {}
        print(f"Can't read the list of {top}: {broken}")
    ids = [mod.get("modId") for mod in listed.get("mods", [])]
    for mod in ids:
        has.setdefault(mod, set()).add(top)
    asks = listed.get("dependencies", {})
    for mod, wants in asks.items() if isinstance(asks, dict) else ():
        for want in wants if mod in ids else ():
            kind = str(want.get("type", "required" if want.get("mandatory", True) else "optional")).lower()
            if kind == "required":
                needs.setdefault(want["modId"], set()).add((mod, top))
    for name in jar.namelist():
        if name.endswith(".jar"):
            read(zipfile.ZipFile(io.BytesIO(jar.read(name))), top, has, needs)


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("mods", type=pathlib.Path)
    parser.add_argument("leaving", help="mod ids, with commas between them")
    args = parser.parse_args()
    has, needs = {}, {}
    for jar in sorted(args.mods.glob("*.jar")):
        read(zipfile.ZipFile(jar), jar.name, has, needs)
    leaving = [mod for mod in args.leaving.split(",") if mod]
    gone = {jar for mod in leaving for jar in has.get(mod, ())}
    for mod in leaving:
        who = sorted({by for by, _ in needs.get(mod, ())})
        print(f"{mod}: {', '.join(sorted(has.get(mod, ['not in this pack'])))}; required by {', '.join(who) or 'nothing'}")
    broken = False
    for mod, who in sorted(needs.items()):
        left = sorted({f"{by} ({jar})" for by, jar in who if jar not in gone})
        if left and has.get(mod) and has[mod] <= gone:
            broken = True
            print(f"STAYS WITHOUT {mod}: {', '.join(left)}")
    print("Something that stays would not start" if broken else "Nothing that stays requires any of them")
    sys.exit(1 if broken else 0)


if __name__ == "__main__":
    main()
