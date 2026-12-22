# The new world's powers: notes for agents

The ten power sets of 2.0 ([2.0-plan.md](../2.0-plan.md), section 5) share one kit, built once with Aurora as its first
user and Sunborn and Worldwalking after it (December 2026). Building the next means one subclass or one class of each
thing below, never a second system. The powers' own notes: [aurora.md](powers/aurora.md), [sunborn.md](powers/sunborn.md),
[worldwalking.md](powers/worldwalking.md), [redshift.md](powers/redshift.md), [heavyweight.md](powers/heavyweight.md),
[shade.md](powers/shade.md), [overgrowth.md](powers/overgrowth.md), [entropy.md](powers/entropy.md).

**Designing** one (the plan, its moving sketches and its tree, which the user reviews before any Java) has its own guide:
[tools/effect-sketches/README.md](../../tools/effect-sketches/README.md).

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md).

## What sets them apart

- `newpower/NewPowers` is the list, and the answer to "is this one of them" (`is`), its Level (`level`), how far the
  body has grown (`growth`: 0 to 3 at Levels 1, 10, 20, 30) and how much its moves have (`grown`).
- **They climb to Level 30** (`PowerLevels.NEW_MAX`, `PowerLevels.top(power)`); the old twenty stop at 20. A point a
  level past 20 makes 33 in all, against about 54 for the whole tree. The stage from 25 is **Ascendant**.
- **They can't be rolled** (`ModAbilities.IN_DEVELOPMENT`) until the crossing's awakening hands them out. Only the admin
  console and `/heroesevolved` give them. Take a power out of that set when its awakening is built, unless it belongs to
  one player: **Worldwalking stays in it for good**, because it only ever goes to the bearer
  ([worldwalking.md](powers/worldwalking.md), "How it wakes"), who is given it dormant with `reclaimForAdmin`.
- The Guide's Gifts pages leave them out: its writer never knew the new world.

## The shared kit (`newpower/`)

| Class | What it is |
| --- | --- |
| `Press` | "One key, many moves." `Press.of` reads the body at the press: dodge, sneak, air, sprint or tap. Holding can't be known at the press, so a move starts its plan at once and asks `Press.held` at `Press.HOLD` ticks |
| `Casts` | Everything running is a `Casts.Cast`, told its age each tick, so the server acts on the tick the drawing shows. It ends with the power, the caster or the level |
| `Reserve` | The resource on the body, its glow, and the Overcharge ("surge"): free moves, then growing harm after `safeTicks`, then spent. One subclass per power (`Lodes`, `Daylight`, `Shards`, `Bark`). Drawn by `client/ClientReserves`, whose rings sit at the top left |
| `Captives` | Bodies tied, hung, held or dazzled. Never `setNoAi`: they are told to stay each tick, and a blow they try to land is refused. A boss is only slowed |
| `Shots` | Shots meeting a field: found, and turned along its face |
| `Soaring` | Getting around on a double tap of Jump: Field Surf and Sunflight are two `Kind`s of one ride |
| `Techniques` | Hidden techniques, found by doing and kept with the power's move counts |

Evolutions are a pair of nodes with `rival` naming each other; learning one locks the other until a respec. A node with
`power_level` opens at that exact Level instead of at its tier's.

## The tree screen

`gui/CompassTree` draws a new power's tree as a compass instead of columns of hexes (the user chose it, December 21, 2026).
It only lays out and draws; what a click does and what the card says stay in `PowersScreen`. **A new power adds a
`Theme`** and, if its art is a new kind, a branch, node, middle and pointer beside the two there. Which skill opens which
follows the sketch: any earlier node in the branch is enough (`requires` is empty), except where a node builds on
another. Locked skills stay unnamed, as in every tree. Photograph it with `tools/compass-tree-preview.init.gradle`.

## Reusable patterns

- **A drawing must end with its cast.** Pools, prisms and curtains are drawn as one long piece, so one that ended early
  (a second cast, a switched-off power) stood on in the next scene. Register it with `Cast.stands(piece, at, life)`:
  `stop()` then sends `Piece.CAST_OVER` and `SetPieceClient` fades the matching piece.
- **Bright light needs a faded edge as much as dim light.** Every hard cut found in the photographs was the brightest
  part of a shape: the ends of a boosted sheet, a hoop lit along its whole length, a falling sunbeam's sawn-off tip, a
  glow sliced by the ground. Fade the boost with the shape (`Look.open`, `.tail`, `.foot`), light a hoop only at its hem,
  bring a falling column down to a point, and give a glow near the ground its floor (`Canvas.glow(…, floor)`,
  `SunbornShapes.dome`).
- **One big cone reads as a solid.** Its outline shows whatever its transparency. From the side draw a soft band that
  widens, and only when looking along it draw nested cones (`SunbornArt.flash`).
- **Additive light vanishes on a noon sky.** Both powers draw a deeper body in the soft pass, scaled by daylight, under
  the light. Check every effect at noon and at night.
- **Your own ornaments stay out of your own eyes.** Lodes, prisms and halos that looked right in third person filled the
  view in first person: lower and widen them, shrink them near the camera, or draw them at a quarter strength.
- **Test and photograph with foes that can move.** A foe with no AI ignores velocity, so throws and pulls look broken;
  give it AI and remove its goals.
- **A foe that forgets is not a foe that stops.** A blinded or bound mob picked its target again on the next tick;
  `Captives.hunt` refuses the new target while it is held.
- **The server's copy of a real player trails a glide.** `PowerCombos.glide` moves the client; the server's body follows a
  tick or two behind. Whatever is chained after a glide starts from where the path ended (`redshift/Pass.here`), never from
  `p.position()`, or the body is jerked back. A fake player is moved at once, so no game test shows it: photograph it.
- **Read what the server can already see.** Banking sends no packet; the server sees a body going along beside a wall
  (`redshift/Bank.seen`).
- **A summoned fake player is not a friend.** `Casts.friends` finds players in the world, so a test needs a real one
  (`NewHero(…, real = true, …)`) on the same team.

## Checking

- `py -3 tools/test.py newpower aurora sunborn worldwalking redshift heavyweight shade overgrowth entropy` (a few minutes). `NewPowerSweepGameTests` presses every move of every
  new power in every way there is and fails on any error, so a new power is covered as soon as it is on the list.
- `./gradlew runClient --init-script tools/new-powers-preview.init.gradle -Ppower=aurora` photographs every move;
  `"-Pscenes=(b03|c0).*"` picks scenes. Two powers can be shot at once: each has its own game folder.
