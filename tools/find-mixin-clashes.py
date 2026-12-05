"""Finds the methods other mods @Overwrite that our mixins inject into.

Mixin refuses to inject into a method another mod's mixin has @Overwrite-n, at the same or a higher priority, and
that failure stops the game at launch whatever `require` says. Sodium overwriting LevelRenderer.setupRender and Sable
overwriting PlayerList.broadcast both did it to us in All the Mods 10 + Aeronautics (docs/agents/servers.md,
"Modpacks"). Run it on a pack's mods folder before launching the pack:

    py -3 tools/find-mixin-clashes.py "<instance>/mods"

It reads our mixins' targets, methods and priorities from src/main/java/.../mixin, then every mixin class in the folder's
jars (and the jars inside them) that carries @Overwrite, and prints each overwritten method one of ours also targets.
A clash is handled when our mixin's priority is higher than the overwriting one's (Mixin then lets it inject into the
new body, as TemporalSoundMixin does over Sable) or HeroesMixinPlugin leaves our mixin out when the overwriting mod is
installed (CameraSectionsMixin under Sodium); those print as OK. It needs javap from a JDK (JAVA_HOME, or
C:/Program Files/Java/jdk-21). Exit code 1 if a clash is left unhandled.
"""
import io
import os
import pathlib
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile

ROOT = pathlib.Path(__file__).resolve().parents[1]
MIXINS = ROOT / "src/main/java/com/jayptucker/heroesevolved/mixin"
OVERWRITE = b"Lorg/spongepowered/asm/mixin/Overwrite;"


def javap_path():
    for home in (os.environ.get("JAVA_HOME"), r"C:\Program Files\Java\jdk-21"):
        if home:
            exe = pathlib.Path(home) / "bin" / ("javap.exe" if os.name == "nt" else "javap")
            if exe.is_file():
                return str(exe)
    found = shutil.which("javap")
    if not found:
        sys.exit("javap not found: set JAVA_HOME to a JDK")
    return found


def left_out():
    """Mixin name -> mod ids whose presence makes HeroesMixinPlugin leave it out."""
    text = (MIXINS / "HeroesMixinPlugin.java").read_text(encoding="utf-8")
    return {name: re.findall(r'"([\w-]+)"', mods)
            for name, mods in re.findall(r'"(\w+)",\s*List\.of\(([^)]*)\)', text)}


def our_targets():
    """Internal class name -> {mixin name: methods it injects into}; and mixin name -> its priority."""
    ours, priorities = {}, {}
    for src in MIXINS.glob("*.java"):
        text = src.read_text(encoding="utf-8")
        declared = re.search(r"@Mixin\([^)]*priority\s*=\s*(\d+)", text)
        priorities[src.stem] = int(declared.group(1)) if declared else 1000
        targets = []
        m = re.search(r"@Mixin\(\s*(?:value\s*=\s*)?\{?\s*([\w.]+)\.class", text)
        if m:
            simple = m.group(1).split(".")[0]
            imp = re.search(r"import\s+([\w.]+\." + re.escape(simple) + r");", text)
            if imp:
                name = imp.group(1).replace(".", "/")
                if "." in m.group(1):
                    name += "$" + m.group(1).split(".", 1)[1].replace(".", "$")
                targets.append(name)
        for named in re.findall(r'targets\s*=\s*"([\w.$]+)"', text):
            targets.append(named.replace(".", "/"))
        methods = set(re.findall(r'method\s*=\s*\{?\s*"([\w<>$]+)', text))
        for target in targets:
            ours.setdefault(target, {}).setdefault(src.stem, set()).update(methods)
    return ours, priorities


def mixin_classes(folder):
    """Yields (where, bytes) for every class carrying @Overwrite in the folder's jars, nested jars included."""
    def walk(label, z):
        for info in z.infolist():
            if info.filename.endswith(".jar"):
                try:
                    with zipfile.ZipFile(io.BytesIO(z.read(info))) as inner:
                        yield from walk(label + "!" + info.filename, inner)
                except zipfile.BadZipFile:
                    pass
            elif info.filename.endswith(".class"):
                data = z.read(info)
                if OVERWRITE in data:
                    yield label + " :: " + info.filename[:-6], data

    for jar in sorted(pathlib.Path(folder).glob("*.jar")):
        try:
            with zipfile.ZipFile(jar) as z:
                yield from walk(jar.name, z)
        except zipfile.BadZipFile:
            pass


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    javap = javap_path()
    ours, priorities = our_targets()
    skipped = left_out()
    tmp = pathlib.Path(tempfile.mkdtemp())
    clashes = handled = 0
    for where, data in mixin_classes(sys.argv[1]):
        path = tmp / "Probe.class"
        path.write_bytes(data)
        out = subprocess.run([javap, "-v", "-p", str(path)], capture_output=True, text=True).stdout
        # The class the @Mixin annotation names: value=[class L...;] or targets=["..."].
        head = out.split("RuntimeInvisibleAnnotations:")[-1] if "RuntimeInvisibleAnnotations:" in out else ""
        named = set(re.findall(r"class L([\w/$]+);", head)) | {
            t.replace(".", "/") for t in re.findall(r'targets=\["?([\w.$]+)', head)}
        hit = named & set(ours)
        if not hit:
            continue
        theirs = re.search(r"priority=(\d+)", head)
        their_priority = int(theirs.group(1)) if theirs else 1000
        overwritten, current = set(), None
        for line in out.splitlines():
            sig = re.match(r"^  (?:[\w$<>\[\]., ?]+ )?([\w$<>]+)\(.*\);$", line)
            if sig:
                current = sig.group(1)
            if "org.spongepowered.asm.mixin.Overwrite" in line and current:
                overwritten.add(current)
        for target in sorted(hit):
            for mixin, methods in sorted(ours[target].items()):
                for method in sorted(overwritten & methods):
                    what = (f"{target.replace('/', '.')}.{method}: overwritten by {where} (priority {their_priority}),"
                            f" injected by our {mixin}")
                    if priorities[mixin] > their_priority:
                        handled += 1
                        print(f"OK    {what}, at priority {priorities[mixin]}")
                    elif mixin in skipped:
                        handled += 1
                        print(f"OK    {what}, which HeroesMixinPlugin leaves out when {' or '.join(skipped[mixin])} is installed")
                    else:
                        clashes += 1
                        print(f"CLASH {what}")
    shutil.rmtree(tmp, ignore_errors=True)
    print(f"{clashes} unhandled clash(es), {handled} handled" if clashes or handled
          else "No clashes: nothing in that folder overwrites a method we inject into.")
    sys.exit(1 if clashes else 0)


if __name__ == "__main__":
    main()
