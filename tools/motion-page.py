#!/usr/bin/env python3
"""A power's old and new motion strips on one page, ready to publish as an artifact (the animation skill's fast path).

    py -3 tools/motion-page.py SPEC.json OUT_DIR

SPEC.json (paths are labels under build/motion-preview/screenshots, as tools/motion-strips.sh writes them):

    {
      "title": "Sonic Motion Strips",
      "search": "two to four plain sentences on what the page shows (optional: the page's claude:search tag)",
      "lede": "All 18 of Emma's gestures ... (one paragraph: how this power moves now)",
      "before": "sonic-before", "after": "sonic-after",      (each also has LABEL-first for first person)
      "moves": [["sonic_cry", "Canary Cry", "G, tapped. What the move looks like now."], ...],
      "before_names": {"regen_haymaker": "style_haymaker", "regen_awaken": "arms_wide"},   (renamed moves; optional)
      "extra": {"label": "sonic-long", "title": "The held moves, over 60 ticks", "lede": "...", "caption": "held 60 ticks",
                "moves": [["sonic_gather", "Crescendo, building"], ...]}          (optional)
    }

Writes OUT_DIR/index.html and OUT_DIR/files.json, the `files` map to publish with it (every path checked to exist).
"""
import json
import os
import sys
from html import escape

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SHOTS = "build/motion-preview/screenshots/"


def main(spec_path, out):
    spec = json.load(open(spec_path, encoding="utf-8"))
    head = open(os.path.join(ROOT, "tools/motion-page-head.html"), encoding="utf-8").read()
    files = {}
    # A move that was renamed (a shared pose given the power's prefix, an awakening that had a plain pose) was
    # photographed "before" under its old name: "before_names": {"regen_haymaker": "style_haymaker"}.
    old_names = spec.get("before_names", {})
    for move in spec["moves"]:
        name = move[0] + ".png"
        old = old_names.get(move[0], move[0]) + ".png"
        for key, label, source in (("before", spec["before"], old), ("after", spec["after"], name),
                                   ("first-old", spec["before"] + "-first", old), ("first-new", spec["after"] + "-first", name)):
            files[f"{key}/{name}"] = SHOTS + label + "/" + source
    extra = spec.get("extra")
    if extra:
        for move in extra["moves"]:
            files[f"extra/{move[0]}.png"] = SHOTS + extra["label"] + "/" + move[0] + ".png"
    missing = [p for p in files.values() if not os.path.exists(os.path.join(ROOT, p))]
    if missing:
        print("missing strips:\n  " + "\n  ".join(missing))
        return 1
    prefix = os.path.commonprefix([m[0] for m in spec["moves"]])
    prefix = prefix[:prefix.rfind("_") + 1] if "_" in prefix else ""
    key = spec["title"].lower().replace(" ", "-")
    extra_html = ""
    if extra:
        extra_html = f"""
  <section aria-labelledby="extra-h">
    <h2 id="extra-h">{escape(extra["title"])}</h2>
    <p class="lede">{escape(extra.get("lede", ""))}</p>
    <div id="extra"></div>
  </section>
"""
    body = f"""
<div class="wrap">
  <header>
    <h1>{escape(spec["title"])}</h1>
    <p class="lede">{escape(spec["lede"])} In third person the top row is from the side and the bottom row from
    three-quarters in front; in first person the top row has an empty hand and the bottom row a sword.</p>
    <div class="legend" aria-label="When each frame is taken">
      <span><b>Frames, in ticks (1/20 s):</b></span>
      <span>−1</span><span>0.25</span><span>1</span><span>2</span><span>3</span><span>5</span><span>8</span><span>13.75</span><span>15</span><span>17</span><span>20</span>
      <span>· each move is shown for 14 ticks, then eases back</span>
    </div>
  </header>

  <div class="controls" role="group" aria-label="Which strips to show">
    <span>Show</span>
    <div class="seg">
      <button type="button" id="view-both" data-view="both" aria-pressed="true">Old and new</button>
      <button type="button" id="view-after" data-view="after" aria-pressed="false">New only</button>
      <button type="button" id="view-before" data-view="before" aria-pressed="false">Old only</button>
    </div>
  </div>

  <nav class="jump" id="jump" aria-label="Jump to a move"></nav>

  <section id="moves" aria-label="Every move, old and new"></section>
{extra_html}
  <div class="note">
    <h3>Not covered by these photos</h3>
    <p class="lede">Two real players watching each other, Essential emotes or the Fresh Animations add-on alongside these moves, a parrot on the shoulder, and morphs or stand-in bodies doing them.</p>
  </div>
</div>

<script>
const MOVES = {json.dumps(spec["moves"], ensure_ascii=False)};
const EXTRA = {json.dumps(extra["moves"] if extra else [], ensure_ascii=False)};
const PREFIX = {json.dumps(prefix)};
function strip(cls, label, src, alt, h = src.startsWith("first") ? 580 : 860) {{
  return `<figure class="${{cls}}"><figcaption>${{label}}</figcaption><div class="strip"><img loading="lazy" src="${{src}}" alt="${{alt}}" width="4400" height="${{h}}"></div></figure>`;
}}
const short = id => id.startsWith(PREFIX) ? id.slice(PREFIX.length) : id;
document.getElementById("moves").innerHTML = MOVES.map(([id, name, what]) => `
  <article class="move" id="${{short(id)}}">
    <div class="head"><h2>${{name}}</h2><code>${{id.toUpperCase()}}</code></div>
    <p class="what">${{what}}</p>
    ${{strip("old", "Old", `before/${{id}}.png`, `${{name}}, old gesture`)}}
    ${{strip("new", "New", `after/${{id}}.png`, `${{name}}, new gesture`)}}
    ${{strip("old", "Old, first person", `first-old/${{id}}.png`, `${{name}}, old first-person hands`)}}
    ${{strip("new", "New, first person", `first-new/${{id}}.png`, `${{name}}, new first-person hands`)}}
  </article>`).join("");
document.getElementById("jump").innerHTML = MOVES.map(([id, name]) => `<a href="#${{short(id)}}">${{name}}</a>`).join("");
const extra = document.getElementById("extra");
if (extra) extra.innerHTML = EXTRA.map(([id, name]) => `
  <article class="move"><div class="head"><h3>${{name}}</h3><code>${{id.toUpperCase()}}</code></div>
  ${{strip("ref", {json.dumps(extra["caption"] if extra else "")}, `extra/${{id}}.png`, `${{name}}`)}}</article>`).join("");
const buttons = document.querySelectorAll(".seg button");
function show(view) {{
  document.body.dataset.view = view;
  buttons.forEach(b => b.setAttribute("aria-pressed", String(b.dataset.view === view)));
  try {{ localStorage.setItem({json.dumps(key)}, view); }} catch (e) {{}}
}}
buttons.forEach(b => b.addEventListener("click", () => show(b.dataset.view)));
let saved = null;
try {{ saved = localStorage.getItem({json.dumps(key)}); }} catch (e) {{}}
show(saved === "after" || saved === "before" ? saved : "both");
</script>
"""
    os.makedirs(out, exist_ok=True)
    search = spec.get("search", spec["title"] + ": a power's gestures from the Heroes Evolved Minecraft mod as motion strips, "
                      "old above new, standing and first person. Scroll the moves and compare the old and new body motion.")
    open(os.path.join(out, "index.html"), "w", encoding="utf-8").write(
        head.replace("{{TITLE}}", escape(spec["title"])).replace("{{SEARCH}}", escape(search)) + body)
    json.dump(files, open(os.path.join(out, "files.json"), "w", encoding="utf-8"))
    # What to pass as the artifact's `files`, absolute paths and all: publish it as it is.
    publish = [{"as": "index.html", "path": os.path.abspath(os.path.join(out, "index.html"))}]
    publish += [{"as": key, "path": os.path.abspath(os.path.join(ROOT, path))} for key, path in files.items()]
    json.dump(publish, open(os.path.join(out, "publish.json"), "w", encoding="utf-8"))
    print(f"{os.path.join(out, "index.html")}: {len(spec["moves"])} moves, {len(files)} strips; publish.json is the files list to publish")
    return 0


if __name__ == "__main__":
    if len(sys.argv) != 3:
        print(__doc__)
        sys.exit(2)
    sys.exit(main(sys.argv[1], sys.argv[2]))
