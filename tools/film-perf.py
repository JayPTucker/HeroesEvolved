"""How smoothly the cutscenes played: the frames cutscene/FilmPerf wrote down, a line for each film, and runs side by side.

    py -3 tools/film-perf.py <label> [<label> ...]      (folders in build/film-perf, written by tools/modpack-check.py --films)
    py -3 tools/film-perf.py <label> --stacks           (what the render thread was busy with, from the recordings)

fps: frames a second. 1% low: the frame rate of the slowest hundredth. stalls: frames over 50 ms (the longest in brackets).
cpu, gpu: the middle frame's ms on each. work: the render thread's own processor time for a frame, on average, which other programs
running at the same time change little (compare this when the computer was not idle). moves: how many times a second the camera really changed place while it was moving
(the number the eye sees: 150 frames a second that hold ten camera places look like ten). back: how often the world's own
clock went backwards, and jumps: how often the camera leapt over eight times as far as in the frames round it, or back the way it came.
"""
import csv
import pathlib
import statistics
import subprocess
import sys
from collections import Counter

ROOT = pathlib.Path(__file__).resolve().parents[1]
RUNS = ROOT / "build/film-perf"


def frames(path):
    with open(path, encoding="utf-8") as f:
        return [{k: float(v) for k, v in row.items()} for row in csv.DictReader(f)]


def turn(a, b):
    d = abs(a - b) % 360
    return min(d, 360 - d)


def step(a, b):
    """How far the camera went between two frames: blocks, and degrees as if thirty of them were a block."""
    return ((b["x"] - a["x"]) ** 2 + (b["y"] - a["y"]) ** 2 + (b["z"] - a["z"]) ** 2) ** .5 \
        + (turn(a["yaw"], b["yaw"]) + turn(a["pitch"], b["pitch"]) + turn(a["up"], b["up"])) / 30


def summary(path):
    f = frames(path)[2:]
    if len(f) < 10:
        return None
    times = sorted(x["frame"] for x in f)
    span = sum(times) / 1000
    worst = times[-max(1, len(times) // 100):]
    moves, back, jumps = [], 0, 0
    window, start = [], f[0]["ms"]
    for a, b in zip(f, f[1:]):
        if b["world"] < a["world"] - 1e-3:
            back += 1
        window.append(step(a, b))
        if b["ms"] - start >= 500:
            moved = [s for s in window if s > 1e-5]
            # Only while it goes somewhere: a shot that stands still moves no times a second, and rightly.
            if sum(window) > .02:
                moves.append(len(moved) / (b["ms"] - start) * 1000)
            window, start = [], b["ms"]
    for a, b, c, d in zip(f, f[1:], f[2:], f[3:]):
        at = [(q["x"], q["y"], q["z"]) for q in (a, b, c, d)]
        v = [tuple(n - m for m, n in zip(p, q)) for p, q in zip(at, at[1:])]
        size = [sum(k * k for k in s) ** .5 for s in v]
        if size[1] > .02 and size[1] < 3 and (size[1] > 8 * max(size[0], size[2], .002)
                                              or sum(m * n for m, n in zip(v[0], v[1])) < 0 and size[0] > .005):
            jumps += 1
    return {
        "seconds": span, "fps": len(f) / span, "low": 1000 / statistics.mean(worst), "stalls": sum(t > 50 for t in times),
        "longest": times[-1], "cpu": statistics.median(x["cpu"] for x in f), "gpu": statistics.median(x["gpu"] for x in f),
        "work": (f[-1]["work"] - f[0]["work"]) / (len(f) - 1) if "work" in f[0] else 0,
        "moves": statistics.median(moves) if moves else 0, "back": back, "jumps": jumps,
    }


def table(labels):
    films = []
    for label in labels:
        for p in sorted((RUNS / label).glob("*.csv"), key=lambda p: p.stat().st_mtime):
            if p.stem not in films:
                films.append(p.stem)
    wide = max([len(l) for l in labels] + [5])
    print(f"{'film':16} {'run':{wide}} {'s':>5} {'fps':>6} {'1% low':>7} {'stalls':>14} {'cpu':>6} {'gpu':>6} {'work':>6} {'moves':>6} {'back':>5} {'jumps':>5}")
    for film in films:
        for label in labels:
            path = RUNS / label / f"{film}.csv"
            s = summary(path) if path.is_file() else None
            if s:
                stalls = f"{s['stalls']} ({s['longest']:.0f} ms)"
                print(f"{film:16} {label:{wide}} {s['seconds']:5.0f} {s['fps']:6.0f} {s['low']:7.0f} {stalls:>14} {s['cpu']:6.2f} {s['gpu']:6.2f} {s['work']:6.2f} "
                      f"{s['moves']:6.0f} {s['back']:5} {s['jumps']:5}")


def stacks(label):
    """The render thread's samples in each recording: the busiest methods of ours, and the busiest of anyone's."""
    for path in sorted((RUNS / label).glob("*.jfr")):
        text = subprocess.run(["jfr", "print", "--events", "jdk.ExecutionSample", "--stack-depth", "64", str(path)],
                              capture_output=True, text=True, encoding="utf-8", errors="replace").stdout
        ours, leaf, total = Counter(), Counter(), 0
        for event in text.split("jdk.ExecutionSample {")[1:]:
            if 'sampledThread = "Render thread"' not in event:
                continue
            stack = [l.strip().split(" line:")[0] for l in event.split("stackTrace = [", 1)[-1].splitlines() if " line:" in l]
            if not stack:
                continue
            total += 1
            leaf[stack[0]] += 1
            for name in {s for s in stack if "jayptucker" in s}:
                ours[name.replace("com.jayptucker.heroesevolved.", "")] += 1
        print(f"== {path.stem}: {total} samples of the render thread")
        for title, counter in (("through ours", ours), ("at the top", leaf)):
            for name, n in counter.most_common(14):
                print(f"   {title:12} {n / max(1, total) * 100:5.1f}%  {name[:150]}")


if __name__ == "__main__":
    names = [a for a in sys.argv[1:] if not a.startswith("--")] or sorted(p.name for p in RUNS.iterdir() if p.is_dir())
    if "--stacks" in sys.argv:
        for name in names:
            stacks(name)
    else:
        table(names)
