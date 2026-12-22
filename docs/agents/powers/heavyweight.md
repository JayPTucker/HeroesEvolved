# Heavyweight: notes for agents

What you lift, you weigh (`heavyweight/`; art in `client/effects/setpiece/Heavyweight*`, `HouseView`; the loads themselves
are `entity/HeftEntity`). A tank and brawler who fights with whatever is on their shoulder. Built December 22, 2026, on the
kit Aurora set up. What the player sees: [heavyweight.md](../../heavyweight.md). What it shares:
[new-powers.md](../new-powers.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## Where things are

| Part | Class |
| --- | --- |
| Keys, damage, the synced flags, dents, slabs that land | `HeavyweightService` |
| What is on them: each thing's kind, weight, seat, and where it came from | `Load` (one `Held` for each), `HeftShape`, `HeftEntity` |
| What anything weighs | `Weighing` (tags `weighs_two`, `weighs_three`, `weighs_four`, `weighs_six` and `never_lifted` for entity types, `weighs_two`, `weighs_half` and `never_lifted` for blocks; armour, ground and places) |
| What a load does to whoever is under it: slower, steadier, the stance, tired | `Burden` |
| The gauge, One More and Buckled | `Weights` (a `Reserve`), `OneMore` |
| Ground, trees and walls coming up and going back | `Ground`; blocks set down for a while with their contents, `Stored` |
| The five core moves | `TakeHold`, `Hurl`, `ComeDown`, `Barge`, `GotIt` |
| Everything in the air, and what it does where it lands; the reactions | `Throws` |
| The other skills | `HeavyweightNodes`, `PullTheRug`, `IsThatAll`, `WholeHouse` with `HouseStore`; Arm Wrestle, Chalk Cloud (`ClapCloud`), `Handholds` |
| Supers | `HeavyweightUltimates` |
| Forearm, ribs, over; Slip Under; Over We Go | `GrapplerStyle` |
| Every reach and tick both sides read | `HeavyweightGeometry` |
| Body, arms, first-person view, chalk on the arms | `HeavyweightMotion`, `client/HeavyweightPoses`, `client/HeavyweightClient`, `client/ChalkArms`, `render/HeftPoses` (how a body lies when it is held) |
| Tree | `gui/SlateCompass` |

## The rule in code

- **One question: `Load.weight(p)`.** Every blow, shove, dent, wall and step asks it, and no move works a weight out for
  itself. One More doubles it there, so nothing else knows about One More.
- **A held creature rides a `HeftEntity`,** which rides nobody: it is put at its seat each tick by both sides from the same
  `HeavyweightGeometry.seat`. `Captives` keeps its mind still; it can still be hurt. A held player keeps their keys.
- **A boss never enters a `Load`.** `BossLocks.key` answers Take Hold on one with the slab from under it.
- **What may come up** is `Ground.comesUp`: never what a player placed (unless they sneak, and it is theirs to edit), never
  in a protected place. In a boss's arena or a story place the world is left alone and a copy comes up (`Ground.copied`).
  Holes go back through `TemporaryBlocks`.
- **The Whole House is written down before a block of it moves.** `HouseStore` (saved with the level) has every block, its
  contents and the bodies in it; only then is the old place cleared, and only when it stands again is it struck off. A
  record nobody holds goes back by itself once its ground is loaded. The admin row "Carried homes" does it at once.
- **Yours** is what players placed (`village/PlayerBuilt`) and joins the bed you wake in. Marked builds
  ([falling-builds.md](../../falling-builds.md)) live in `builds/`, which this branch was cut before: when both are in,
  let a marked build count as a home too, in `WholeHouse.find`.

## The look: five rules

1. **Slate presses, chalk plans, bruise gives way.** No other colours but the player's own and the world's.
2. **One slab for each weight,** solid and dark with a worn chalk edge, never glass. They stack up behind the blow and arrive
   one after another, so you can count what hit you.
3. **The ground is a dent, not a ring.** Tiles tip toward the middle, the rim lifts, bruise shows in the cracks.
4. **Chalk shows it first.** A rough stroke or a palm print is on the spot before the hand is.
5. **The hips move first and the load moves last.**

Never Quake's pressure rings, Geokinesis's floating stone, or a glow on the fists. **No blue anywhere:** a struck foe
flashes red, and red, white and blue is a flag (the user, December 22, 2026). The sketches it was built from are
`tools/effect-sketches/heavyweight.html` and `heavyweight-tree.html`; `heavyweight-plan.html` is the design as it was
approved, not what was built.

## How their body moves

`HeavyweightMotion` bends all 63 gestures. Four families: **Under** (hips down behind the hands, back flat, up through the
legs), **Carry** (still above, all the work in the feet, tipped away from the load), **Drive** (one shoulder in front, the
back foot behind it) and **Let go** (the whole body round, then a beat with nothing on it). Poses that depend on how much is
held are scored (`HeavyweightPoses.score`) and mixed by weight, not swapped.

## Reusable patterns

- **Read one weight everywhere, and double it in one place.** One More is a factor inside `Load.weight`, so every move
  has it and none asks about it.
- **Carrying several things needs a seat entity for each.** `CarryAnchorEntity` holds one body and switches it off. `HeftEntity`
  is one thing on one seat, still hurt by what hits it; both sides work its place out from the same geometry, so a
  passenger packet that comes late only starts it late. The client links rider and carrier itself (`links`).
- **Nothing ticks what rides a fake player.** The level ticks passengers through whoever carries them, and it doesn't know a
  game test's hero. Bodies lay on the floor while "held" until the fixture ticked them (`HeavyFixture.ticking`).
- **A client is never told who gets off its own player.** The server sends passenger changes to everyone who watches a
  body, and nobody watches themselves. So the carrier's own game links a load by itself (`links`) and must let go by
  itself too (`HeftEntity.free`, asked as soon as its mode is no longer a held one), or a block that has been thrown is
  still on the thrower's shoulder in their own view, and no test with a fake player can show it.
- **Riding what you threw is really riding it.** `Throws.Flight.ride` puts them on the load (or on `HeftEntity.behind`, an
  empty seat after a thrown body), so their own game carries them. A slab with people on it is `LEVEL` and never turns over;
  it also takes the thrower's own creatures, except one told to sit.
- **A NeoForge `FakePlayer` never rides anything** (`startRiding` is always false): a test of a ride needs
  `HeavyFixture.hero(h, level, true)`. And a push up from the server is not a jump to it, so the preview presses the jump
  key (`Scene.jump`).
- **Never let somebody ride what is still on their shoulder in another game's eyes.** Take-off and mounting go out in no fixed
  order, a client refuses a loop, and nobody tells it again: the slab flew off and left its rider standing, in their own
  view only. `HeavyweightNodes.go` starts a ride two ticks after the throw, and remembers a jump made a little early.
- **Where a ride ends, say so.** A rider's own game is a step or two behind what carried them, so `landRiders` puts them on
  the ground there (`StyleHits.blink`) and gives them no hop: a push up off the ground reads as a jump to the server, and
  it sends back a whole one.
- **Standing still isn't being stopped.** A real player's own game moves them, and its word takes a few ticks to come
  back. `Barge` counts still ticks (12 before the first step, 4 after); one still tick used to end it before it began.
- **A single block has the wrong green.** `renderSingleBlock` gives grass and leaves one fixed colour. `LooseBlock.draw`
  takes it from where the block is, and `Canvas.block` uses that for every power's set pieces.
- **Dust and chalk are never a clean ring.** `HeavyweightShapes.crown` comes up in patches with no line along the ground,
  `ring` is short pulls of chalk with gaps, and a mark closes with `ticks`, six strokes pointing in.
- **What is overhead, or a trunk on a shoulder, is moved for the carrier's own eyes** (`HeftRenderer`, `mine`): in its true
  place it covers most of the view.
- **Write a home down before moving a block of it,** clear it from the top down with its block entities taken out first (a chest
  that is broken spills), and set it with neighbour updates off, attached things last (`WholeHouse.take`, `put`).
- **A respawn point is moved by whoever moved the bed,** also for players who are away: `HouseStore.beds` keeps where each
  one went, and `WholeHouse.joined` follows it when they come back.
- **The slabs say how heavy a blow was,** one for each weight; the dent grows only 10% a weight (`HeavyweightGeometry.DENT`).
- **A sweep mustn't hold its foe.** `Ultimates` holds whoever an Offense Super was aimed at from its first tick; call
  `release()` first thing in `open`, as Iron Tide, Sunspear and The Big Swing do.
- **A test that needs an enemy player turns PvP on** (`NewHero.pvp`, put back by `clean`): with it off every other player is a
  friend, and a move that refuses friends passes for one that is broken.

## Defaults waiting for the user

Built as the design page suggested, where it asked:

- The rule itself (you weigh what you hold), chalk in place of strain cracks, and the plum.
- Buckled as One More's price, with friends able to share it.
- Other players: 2 seconds at the most, half a second less for each Jump, then ten seconds nobody can take them; a hard hit
  (6 or more) on the holder frees them.
- Walls: never a player's, and never for good in a town.
- The Whole House, kept. "Yours" is everything players placed that joins the bed you wake in; it can't be turned round; the
  ground trades places with it.
- Geokinesis's old player never draws this one (the draw isn't written yet, so it is only a rule for whoever writes it).
- All the names.

Chosen here: all damage, costs and cooldowns; blocks somebody placed only come up while sneaking, or if they hold things;
slower turning by mouse sensitivity, never by moving the view; Go With It by jumping as you throw; Handholds like a ladder
once you jump into a wall; Chalk Cloud needs sneaking, so a plain Hurl still shoves; Many Hands' friends right-click to
lift (sneak for a block) and swing to throw; Power Amplification's Overcharge gives two more places and its backlash
buckles; a dent raises a rim of real-looking ground and digs nothing; every line of text and all the sounds.

## Not done

- **The reactions with the sets being built beside it** wait for their classes: Redshift (an open road ends in a crater),
  Shade (what is held overhead throws a shadow it can use), Overgrowth (a grown tree torn up whole takes root where it
  lands), Entropy (a rotted wall goes at a push, a rotted block bursts), Mirage (two false throws beside the true one),
  Duplication (each of them that takes an end adds its strength). All of them belong in `Throws`, `Barge` or `Load.capacity`
  beside the three that are there: Aurora (magnetized iron homes in), Sunborn (a throw through a Sunspot lands white-hot) and
  Worldwalking (out of a seam twice as hard).
- The awakening is written (`HeavyweightService.awaken`) but nothing in play starts it until the crossing does.
