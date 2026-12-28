# Designing a new power: the plan and its sketches

How each of 2.0's ten power sets is designed before any Java is written. The user reviews a page they can watch and
read, then says what to build. Redshift (December 22, 2026) is the most complete example: copy its shape, not its look.

Read first: [docs/agents/new-powers.md](../../docs/agents/new-powers.md), sections "The ten" to "Shared by all ten" in
[docs/2.0-plan.md](../../docs/2.0-plan.md), [docs/redshift.md](../../docs/redshift.md) and
[docs/worldwalking.md](../../docs/worldwalking.md) in full, and "Drawing it" in
[docs/agents/kit-design.md](../../docs/agents/kit-design.md).

## What a finished design is

| File | What it is |
| --- | --- |
| `docs/<power>.md` | The design, in the same sections as `docs/redshift.md`, ending in "Open for the user" and "For agents (when building)" |
| `<power>.js` | 14 to 18 moving scenes, on `kit.js` |
| `<power>.html` | The page that plays them (copy `redshift.html`, change the words and colours) |
| `<power>-tree.html` | The skill tree as a compass in the power's own art, working: hover, learn, Level slider. It writes no names: `tree-words.js` places them all, so none overlap (copy the `words.draw` call in `redshift-tree.html` and say how big your nodes, branches and middle are) |
| `<power>.plan.json` | What the written plan needs besides its words (see `plan-page.py`) |
| `<power>-plan.html` | Made by `py -3 tools/effect-sketches/plan-page.py <power>`; never edited by hand |

## The bar

- **One rule the whole power is made of,** which a player can say in one sentence, that makes them play differently from
  every other power (Redshift: your light runs late; Worldwalking: one place behind every seam). Find it first. Moves
  that don't come from it are filler: cut them. The user: "We just want to stay away from low-quality powers."
- **The structure is fixed:** five core moves (Levels 1, 1, 3, 6, 10) of six presses each (tap, hold, in the air,
  sprinting, sneaking, right after a dodge); five pairs of evolutions; four branches, the fourth from Level 20; two
  Signatures (Levels 10 and 25); three Supers; seven hidden techniques; a resource on the body, never a bar; an
  Overcharge with a real price; a body that grows at Levels 1, 10, 20 and 30; a fighting style with a dodge and a
  counter; a way of getting around that is its own; 33 points against a tree of about 50.
- **It must not repeat what the mod has.** Search `docs/` and `docs/agents/powers/` for every idea, not just its name.
  Redshift's first rule turned out to be a move Superspeed already has. When something is close, say in "What makes it
  its own power" how it differs, or change it.
- **Names must be free:** `py -3 tools/effect-sketches/names.py "Name|Name|Name"`. Plain words, no made-up compounds.
- **It works in any fight:** alone, with friends, against a boss (a boss is slowed or shown, never held), in the dark
  and by day, indoors, and against players. Say what beats it.
- **Write as the user reads:** short sentences and everyday words. Every number is a suggestion.

## How it should look

- **Three colours that always mean the same thing,** and no others but the player's own. Look at the three together
  before drawing anything: Redshift's first red, white and blue looked like a flag. Taken: teal, green and violet
  curtains (Aurora); white-gold sun (Sunborn); blade silver and cracked violet (Worldwalking); teal, ember red and hot
  magenta smears (Redshift); slate, chalk and plum (Heavyweight); ink, midnight blue and cream (Shade); citron, coral
  and cream (Duplication); leaf green, bark and quince pink (Overgrowth); sand, rose and lilac (Mirage); verdigris, rust
  and ash (Entropy); and the old powers' looks in `docs/`.
- **Shapes, not particles,** and shapes nobody else has. No thin lines and no bolts. Everything leaves the visible hand.
- **Show the plan, then the build, then the answer:** what is about to happen, the thing itself, and what it does to
  whoever it hits.
- **Copies, echoes and afterimages of a player are the player:** real skin, armour and held items, never figures of light.
- **Overlapping glow turns white.** Two bright additive shapes on one spot wash out whatever their colours. Keep one
  bright and the other deep, and lower the alpha of anything drawn many times over.
- **Glow vanishes on a noon sky.** Give each shape a deeper body in the soft pass, and look at every scene by day and
  by night.
- **A glow near the ground is cut by it in a hard line.** Lay a second, flat piece on the ground, or keep it higher.

## Writing scenes

`<power>.js` sets `window.SKETCHES = { power, scenes, fit }`. A scene:

```js
{ id, name, kind, length, night, cam: { target, yaw, pitch, dist },   // or camFor(opt)
  options: [{ key, label, values: [[value, 'Label'], ...], start }],  // read as this.opt.key
  about, beats: [[tick, 'What happens'], ...], build: ['a note for whoever builds it', ...],
  stage(c, opt) {}, follow(t, opt) {}, view(t, opt) {}, slow(t, opt) {}, draw(c, t) {} }
```

- `draw` runs three times a frame: ask `c.solid()`, `c.soft()` or `c.glow()`. Time is in ticks, and everything is worked
  out from `t`, with no memory between frames (the timeline can be dragged).
- The kit's names are at the end of `kit.js`; its figures (`hero`, `friend`, `zombie`, `skeleton` and so on) pose like
  the mod's. Read a scene near yours in `redshift.js` or `worldwalking.js` before writing a helper.
- `slow` turns part of the ground, and every solid thing on it, ember red (Redshift's Slow Light; see `frame` in `kit.js`).
  Draw a body on `K.own(c)` to keep it in its own colours there.
- `fit` is the window shape scenes were framed for (width over height). Set it if they run sideways, or they are cut off
  in a narrow window.
- **Bodies matter as much as effects.** Every move is posed: wind-up, weight, the hit, the recovery. Foes answer.

## One set, one session

Several sets are designed at once in this same folder. **Write only your own files** (the six above). Don't edit
`kit.js`, `tree-words.js`, `app.js`, `sheet.html`, the template, `plan-page.py`, `names.py`, another power's files or `docs/2.0-plan.md`,
and don't commit. A helper the kit lacks goes in your own `<power>.js`. If something shared really must change, say so in
your last message instead. The one shared file you touch is `powers.js`: add your one line, at the end, once all your
pages are ready.

## Checking

- To look at the pages, add a server for this folder to `.claude/launch.json` (`py -3 -m http.server <port> --bind
  127.0.0.1 --directory <this folder>`, a port of your own), start it with `preview_start`, and take it out when done.
- `sheet.html?p=<power>&r=scene|options|night|ticks;...` shows up to four scenes at four ticks each. Look at **every**
  scene and every option, by day and by night, and fix what reads wrong. `sheet.html` always loads fresh files; the
  pages don't, so `fetch(file, { cache: 'reload' })` them after an edit.
- Then the real pages at 1440 wide, 1100 and 390: no errors, nothing cut off, no sideways scroll. On a tree,
  `TreeWords.last.clean` in the console is false if any word had to lie over something.
- `node --check <power>.js`.

## Scenes with two powers in them

`reactions.html` shows what the five newest powers do to each other. `reactions.js` draws each one with its own page's
helpers: the last lines of `redshift.js`, `heavyweight.js`, `shade.js`, `overgrowth.js` and `entropy.js` put them in
`K.parts.<power>`, and the page loads those five files first (`sheet.html?p=reactions` does too). So a change to one of
those helpers changes this page as well: look at both. Give each player a skin of their own, and keep a Heavyweight's
steps to about 0.72 blocks (`trudge`), or the legs can't reach.

## A boss

`guynorman.html` is a fight and not a power: [docs/guynorman.md](../../docs/guynorman.md) is its brief. `guynorman-model.js` is his body, painted a pixel a unit and hung on bones,
with the hand and the feet put where a scene says and the joints worked out from that; his real model takes its bones from there. It adds a pass of its own to the kit's
(`K.Renderer.prototype.drawCanvas`) and changes nothing in `kit.js`. It is a page of its own (https://claude.ai/artifact/BoW4Xn43k4LUhPZvLpcmoP): `index.html` there is this
`guynorman.html`, with `kit.js`, `guynorman-model.js`, `guynorman.js` and `app.js` beside it.

## Putting it on the page

The user's private page is https://claude.ai/artifact/DsYMVKw6RNZJQpf71d7xtK (slug
`683c2caf-0382-498a-b78b-3b80affc3f0c`). Call `get_artifact` for its live version, then `publish_files` with your four
served files (`<power>.js`, `<power>.html`, `<power>-tree.html`, `<power>-plan.html`) and `powers.js`, in the default
mode, with no title. If the version has moved, another set was added first: read the version again, make sure
`powers.js` still has everyone's lines, and retry. Never send another power's files or the shared ones.

## The old world's powers

A rework of an old power ([docs/1.0-powers.md](../../docs/1.0-powers.md)) is designed the same way, but it isn't part of 2.0 and
goes on a page of its own: `old-powers.html` is that page's front (`index.html` once it's up), its links are in `old-powers.js`,
and its plan's `<power>.plan.json` says so with `"list": "old-powers.js"`. Its tree has three branches and stops at Level 20.

`keeper.html` is the lighthouse with no sea and its keeper. `keeper-model.js` is the lamp room, his body, his lamp and its light: `beam` and `halo` stop at whatever stands in them, so
every shadow on the floor is a real one, and `seen` is the same question the fight will ask. A post between the camera and the middle is cut off low (`pillars`). Its last scene moves its own
camera (`view`), cut like the film it is. The page also loads `guynorman-model.js` and `guynorman.js`, for their helpers (`GUY`).

`signalman.html` is the train that never arrived ([docs/the-nine-fourteen.md](../../docs/the-nine-fourteen.md)): the Red Signal Lamp's tunnel and its boss. `signalman-model.js` is the tunnel, the
train three ways (`stopped` in the middle of its crash, `real`, and `ghost`, the light of it), and him, whose lamp colours itself by where his arm is (`shows`). The whole hall turns red through
the kit's `slow`, and anything drawn with an alpha under 1 keeps its own colour. An arm that points at the camera can't be read, so he is turned (`FACE`) and the cameras stand over the players' shoulders.
