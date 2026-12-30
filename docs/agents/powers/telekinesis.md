# Telekinesis: notes for agents

Two more hands (`telekinesis/`, `client/ClientFarHands`, and `client/effects/setpiece/FarHandShape`, `FarHandsArt`, `KineticArt`, `KineticUltArt`).
What the player sees: [telekinesis.md](../../telekinesis.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## The rework of December 29, 2026 (read this first)

The power was made again on 2.0's kit: one rule (**two more hands, and whatever one's holding, it can use**), five keys pressed six ways, a fighting
style, hidden techniques and a compass tree. The design and its reasons are [telekinesis-rework.md](../../telekinesis-rework.md). Action and node ids
were kept, so **Grip is `telekinesis_grip`, Shove `telekinesis_push`, Clap `telekinesis_disarm`, Catch `telekinesis_bullet_stop`, Juggle
`telekinesis_storm`**, Spike is still `telekinesis_iron_rain`, Long Arm `telekinesis_long_reach`, Still Air `telekinesis_bastion`, and the Ultimates
`implosion`, `debris_halo` and `gathering_hand`, in every table and config. It is still an **old world power** ([1.0-powers.md](../1.0-powers.md)):
`newpower/Remade` lists it, and it climbs to Level 20 with three branches (Collision, Fine Hands, Levitation).

| What | Where |
| --- | --- |
| **The rule:** what's in a hand, and what it can do with it | `FarHands` (everybody's hands: `free`, `give`, `take`, `borrow`), `FarHand` (one of them: what it holds, what it's `Doing`), `Uses.of` (what's it good for), `Wields` (does it) |
| The five moves by press | `KineticMoves.press` to `FarHands`, `Flung` (whatever's been let go of), `Claps`, `Caught`, `Juggling` |
| The tree and its actives | `KineticSkills`; a tool beside you: `BusyHands` |
| How many hands, and Eight Hands | `Fingers` (its `Reserve`), and `Fingers.spent` for the two seconds with none |
| Getting about, none of it on the tree | `KineticTravel` (Hand over Hand, Levitate, Sit Down, Soft Landing's catch) |
| Hidden techniques, two friends | `KineticHidden`, `KineticPartners` (Snowball with Cryokinesis, Hammer Throw with Flight) |
| The style, the Ultimates | `PocketStyle`, `KineticUltimates` |
| What a client knows | `FarHandsPayload` to `client/ClientFarHands` |
| Drawing | `FarHandShape` (one hand, and nothing else draws one), `FarHandsArt` (the two by their shoulders and what's in them), `KineticArt` (what a hand does once), `KineticUltArt` |
| The body | `KineticMotion` (waist, hips, head), `client/KineticPoses` (arms) |
| Awakening and rescues | `KineticMoves.holds` and `shoves`, called from `intro/`; the drawing is `KINETIC_WAKE` |
| Tree page, admin | `gui/KineticCompass`, `KineticAdmin` (row "Far hands"), `KineticCommands` |
| Pictures | `tools/new-powers-preview.init.gradle -Ppower=telekinesis`, scenes in `uitest/TelekinesisScenes` |
| Tests | `KineticKeysGameTests` (every press), `KineticHandsGameTests` (what's in them: swords, bows, buckets, people), `KineticSkillsGameTests` (the tree), `TelekinesisRidersGameTests` |

- **A held item is the real stack, and nobody else has it.** It isn't copied, it wears out, and while it's out it's written on its owner (`FarHands.KEPT`),
  so a crash can't have it. Every way out (logging off, losing the power, dying, another dimension) goes through `TelekinesisService.stopAll`, which puts
  it back in their pockets. Anything new that empties a hand must end in `FarHands`, never in a drop of its own.
- **Nobody ever says which hand.** Grip finds a free one, Shove throws the last thing taken, attack and use go to whichever hand has something that
  does that (`KineticMoves.uses`). A move that needs hands for a moment `borrow`s them, and is refused if they're full.
- **What a thing's for is one question:** `Uses.of(stack)`. A new kind of tool is a new answer there and a case in `Wields`, and then Shove, the style,
  Anything's a Hammer and the drawing all know it. What it doesn't know, it can still throw.
- **The pair has to exist before it's asked about.** `FarHands.of(p)` is empty until `pair(p)` has run, and a key pressed on the first tick somebody had
  the power said both hands were full. `KineticMoves.press` pairs them first.
- **Everything that's been let go of is a `Flung`:** a body, an item, a cart, a lit TNT. Bowling, On a String and Carom are three lines in it. An impact zeroes
  `invulnerableTime` first, or a slam right after a swing loses its damage.
- **A body in a hand is chased, not placed.** It goes to `KineticGeometry`'s holding spot at up to 2.2 blocks a tick through `SpeedService.swept`, the last
  four speeds are kept, and that's what a swing hits with and a throw adds.
- **Throws aim at whoever's under the crosshair,** not along it (`TelekinesisService.aimAt`): something held off to one side and thrown along the look goes
  past everybody close.
- **A blow lands when the palm gets there.** `KineticGeometry.shoveArrival(distance, reach)` counts each target down, and its inverse `shoveTravel` places the
  drawn palm. Flick has the same pair (`flickTravel`). Copy it for any wave whose hits should follow it.
- **Grip holds a meteor too.** `KineticMoves` asks `meteor/MeteorGrips` first ([village-events.md](../village-events.md), Starfall). Anything else in the sky
  it should take belongs there.
- **Two real people have to be asked about.** A friend is asked by crouching (`KineticMoves.friend`), and a tame animal by being theirs.

### Drawing it

- **One shape.** `FarHandShape.draw` with a `Pose` (where, which way the palm faces, which way the fingers point, how shut, how big), and `track` between
  several of them on a clock. The two by the shoulders, a clap, eight of them in a fan, the Ultimates and the awakening are all that one call. If a
  drawing needs anything that isn't a hand, it's one of the four helpers in `KineticArt`: `ripple`, `dent`, `streaks`, `grit`.
- **Where a hand is, is worked out on the client,** from the same numbers as the server's. The payload says what it's holding and what it began to do, and
  when; it's sent when that changes, and never for where.
- **What a hand holds hangs well out to the side in your own view.** At the third-person spot a sword filled a third of the screen.
- **A bow in a hand is turned like a tool,** along the same diagonal, with its string back toward its owner; drawn flat, it lay on its side.
- **A borrowed hand isn't by the shoulder.** `FarHand.Doing` says it's away, and the piece that borrowed it draws it. During the awakening neither is
  (`KineticArt.WOKEN`).
- **The old effect kinds speak the new language.** Gifted mobs still send `TK_*`; `client/effects/TelekinesisEffects` starts the matching `KINETIC_*` piece.

### How their body moves

Somebody whose hands don't have to go anywhere, because two others do. They stand on one leg and turn a wrist. Four families: **the reach** (one arm out,
quite loose, and the fingers do exactly what the far ones do), **the weight** (if it's heavy, it's heavy for them too: the knees bend, and they sit back
against it), **the let go** (the fingers open, and they've already looked away) and **the pocket** (both hands put away, and they point with the chin; that's
how they fight, and in your own view there are no hands at all). They never push at anything as if it might push back, and they never hurry.

- **Everybody else throws themselves at things,** so the test of a gesture here is whether it would look like too little from anybody else.
- **In first person the far hands do the acting** and the near ones stay low. Both at once was four hands in the way.

## Patterns that stayed

- **Only real things move.** Creatures, items, shots, lit TNT, carts, boats, falling blocks. It never makes anything (Matter Assembly), never raises a wall
  (Invisibility) and never tears up the ground (Geokinesis).
- **It leaves handprints.** `FarHandShape.print` presses a hand into whatever it lands on, and `KineticArt.dent` (every push, slap and landing) and
  `prints` (all the way round: Eight Hands, the awakening) use it. They took the place of three thin rings. Only a warning is still a ring,
  because it has to show exactly how far it reaches (`lands`). A print fades when the camera's nearly in it.
- **Levitate** is a creative-flight attribute with a slow speed, a `StaminaDrain` and a height cap over the ground.
- **Hand over Hand** moves the player with `TelekinesisService.setVelocity`, a motion packet a tick with gravity made up in it, well under 3.9 blocks. Toward a
  top face the way it steers rises over the lip, or their feet run into the side of the block. Hanging there sends no motion every tick.
- **Skyfall** is one curve (`KineticGeometry.skyfallLift`), and its ring fills on `skyfallWarning`.

## Tests and photographs

- The test area is twelve blocks across: a foe further out stands in ground that doesn't tick.
- Fake players don't move, can't be fought by other players and aren't found by a look. Use `new NewHero(h, power, level, true, …)` for a friend, a player
  who's grabbed, or a fall.
- **On a slow machine a short piece can be missing from a photograph.** The client's clock is put right every twenty ticks, and a client that's behind jumps
  right over a piece of 18. Press seven ticks later and it's there (`f06-sweep`).
- What one scene had hold of is still held in the next: `KineticPreviewLink.fresh` empties them.

## Admin

`/heroesevolved telekinesis status|release [targets]` (`KineticCommands`), and the console's "Far hands" row (`KineticAdmin`).
