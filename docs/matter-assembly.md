# Matter Assembly

> **An old-world power (1.0).** This is how it plays and looks today. It is not a model for 2.0's powers, whose bar is
> [animation-guide.md](animation-guide.md).

Matter Assembly is **the engineer**: it folds amber crystal out of thin air and builds things that work for you.
Its constructs are real blocks you can stand on, hide behind and bounce shots off, and they all come apart again
without leaving anything behind. It never takes a block from your inventory.

## How you move

You move like a builder judging weight and balance. To make something you squat to frame it with your hands, rise
with it as it goes up, then step one foot back with a hand out and tip your head to sight along it. Planting a pad
takes you right down onto your knees and up again as it locks; raising the turrets lifts you out of a squat with your
chin following them up; a flick turns your shoulder in after the flat hand; calling Matter home leans you out after
your hand and back upright. Striding on air, your weight eases from side to side. Your awakening has you squatting
lower and lower over a shape you can't yet hold, until you rise with it and check it.

## Matter

You carry **Matter**: amber crystal fragments orbiting your chest, two rings turning opposite ways. Everyone can see
how much you carry, and a **MATTER** ring under your ability keys counts it for you (it reads NO MATTER when you are
out).

- **Every cell of every construct costs one Matter.** Shards cost none (they are paid in stamina).
- **It comes home.** Take a construct apart (Shift + any of your keys), or let it run its time out, and its
  fragments lift off and arc back into your orbit. A cell someone else knocks out is lost.
- **It regrows** one fragment every half second, once you have stopped building for a moment and a half.
- **You carry 24** (32 from Power Level 15).
- **Short of Matter, a construct builds as far as it can** rather than being refused, and Shard Lance always works,
  so the kit never locks.

## Core kit

The table uses ability tiers 1–5: tier 1 opens at Power Level 1, tier 2 at 3, tier 3 at 6, tier 4 at 10 and tier 5 at 15.

| Tier | Action | Stamina / cooldown | What it does |
| --- | --- | --- | --- |
| 1 | **Panel** | 8 / 1.5 s | A pane of crystal three wide and two high where you aim: standing on the ground, against a wall, or five blocks out in mid-air. **Look steeply down** and it is a three-by-three floor at the level you stand on, two blocks ahead (over a drop, it is your next step); look nearly straight down and it goes right under your feet. Its blueprint is drawn first, then its cells land one a tick. Your Shards ricochet off it. You keep three; a fourth takes the oldest apart. Lasts 20 s. 1 Matter a cell. |
| 1 | **Shard Lance** | 12 / 1 s | A crystal Shard forms at your hand and flies up to 64 blocks. It **ricochets off your own constructs twice**, a quarter harder after every bounce, and hits a foe a Launch Pad threw **half again as hard**. Damage starts at 8 + 1.2 per tier. No Matter. |
| 2 | **Skywalk** | 20 / 6 s | For eight seconds, crystal catches every step you take on air: a three-wide plate forms under your feet. Walk out over gaps, jump to climb, crouch to drop through. Each plate crumbles a moment after you leave it and its Matter comes home, so a long walk costs only what is under you. |
| 3 | **Launch Pad** | 19 / 5.75 s | A crystal pad where you aim on the ground (or hanging in the air when there is no ground in reach). **Friends and you** are thrown along the way you faced and land without fall damage; **foes** are thrown straight up and are **airborne** for two seconds (a reticle turns round them): your Shards hit them half again as hard and your turrets shoot them first. You keep two. Lasts 20 s. 4 Matter, returned when it ends. |
| 5 | **Sentinel Engine** | 70 / 52 s | Three crystal turrets rise round you. For twenty seconds each finds the nearest enemy it can see within 32 blocks, **airborne ones first**, and shoots Shards at it that ricochet off your constructs like yours. 6 Matter. |

**Shift plus any of your keys** takes all your constructs and pads apart and calls their Matter home (a Felled Span
still standing, a Round Trip disc in the air and Breakaway's plates too). Drawbridge's
second cast retracts that crossing. Ordinary mining and explosions can break constructs but give no items (and
that Matter is lost).

### Combinations worth knowing

- **Trick shots.** A Panel at an angle turns a Shard round a corner, and every bounce adds damage. Bank Shot makes it
  four bounces and +35% each.
- **Juggle.** Launch Pad a foe, then hit it in the air: half again from every Shard, and your Sentinels switch to it.
  Round Trip's disc cuts a thrown foe half again too, on both passes.
- **Wall and bridge.** Felled Span on a crowd strikes them all, and the wall it leaves lies as a crossing for ten seconds.
- **Jump pads.** A pad hanging in the air catches you as you fall and throws you on. Chain it with Skywalk and Panel
  floors to cross what no one else can.
- **Kaleidoscope** (Ballistics) closes mirrors round a foe and holds it still while they close; a Shard that strikes
  the mirrors is caught, rattles round inside three times and lands on the foe twice as hard.

## Look and sound

Everything is one idea: **crystal folded out of thin air**, in amber.

| Move | What you see |
| --- | --- |
| Matter | Fragments in two tilted rings round the chest, turning opposite ways; the ring thins and grows one fragment at a time. |
| Panel | Both hands frame the shape. A thin blueprint of every cell appears; fragments arc from your hand into it; each cell snaps solid with a bright seam as it lands; a sheen sweeps across the finished pane. The cells are clear amber glass with a bright rim. |
| Shard Lance | A flick of the hand; a crystal turning end over end with an amber tail. Every ricochet flashes on the face it hit, sprays chips and spreads a ring; the Shard grows brighter with each bounce. |
| Launch Pad | Both palms pressed down, then flicked up. Fragments rain into a plate; two rings lock and chevrons run out along the throw. A throw bursts a ring and a column of light; a thrown foe wears a turning reticle. |
| Skywalk | Arms out for balance; the air firms into a ring under your feet, and each plate's cells flash as they hold. |
| Taking apart | An open hand drawn back to the chest; the fragments lift off and arc home into the orbit, each with a small glint. |
| Sentinel Engine | Both arms swept up; three pillars, each crowned by a turning crystal head with a searching beam. |

Sounds are amethyst and glass, pitched up: a crystalline snap for each Panel, a resonant ring and a whip for a
Shard, rising pings for each ricochet, a wind-charge burst for a throw, and chimes as Matter comes home.

## Choices in the skill tree

The three branches each have six nodes: nine optional actives and three mutually exclusive capstones, using the
normal server-validated purchase and loadout system. Explicit IDs and mechanics are in the shared
[skill catalog](../src/main/resources/data/heroesevolved/skill_trees.json).

**Rank rewards.** Buttressed Corners, Recall Angle and Clean Exit are no longer on the tree (December 2026): each only
made one move bigger, so that move earns it by use, at **Rank III** (75 uses), and points can't buy it. Their places hold
three new actives: Felled Span, Round Trip and Breakaway. A save that had bought one gets its point back. The move's card
says what its Rank III brings, and chat tells you when it comes.

| Rank reward (Rank III) | Earned by | What it does |
| --- | --- | --- |
| **Buttressed Corners** | Panel | Standing Panels gain a wing folded back at each end, covering your flanks and giving your Shards a second angle to ricochet from. |
| **Recall Angle** | Shard Lance | After a ricochet, a Shard (any of yours: Scattershot's and your turrets' too) turns toward a visible enemy near where it bounced. Your Panels become a firing angle round corners. |
| **Clean Exit** | Folded Shelter | Shelters have a broad rear exit so your team can leave together; their front and roof stay closed. |

The new actives, each in the slot its reward left:

| Skill | Branch | Kind | What it does |
| --- | --- | --- | --- |
| **Felled Span** | Architecture | Active (24 stamina, 10 s) | A crystal wall three wide and up to four high folds together where you aim, up to 16 blocks away; aimed at an enemy, it stands just in front of them. Its blueprint comes first, then its cells fly from your hand, bottom row first. The strip it will fall on **glows on the ground from the moment you cast** (a little over a second's warning, faster as it nears), then it topples away from you like a felled tree. Everything on that strip takes **4 + level** damage and is knocked along the fall (a boss keeps its footing). The fallen wall lies there as a **bridge for ten seconds**. A Matter a cell: short of Matter, the wall is as tall as you can pay for, and a cell something still stands in flies home instead. One wall at a time. |
| **Round Trip** | Ballistics | Active (23 stamina, 7 s) | Throw a **spinning crystal disc** carrying 2 Matter. It cuts every enemy along your aim for up to 16 blocks (a wall turns it early, with a flash on the face), then flies home to your hand through anything in its way, cutting again: **3 + half a point per level** a pass, each enemy once a way, half again on a foe a Launch Pad threw. **Press again** (free) to call it home at once. Catch it and its Matter rejoins your orbit; if it is out too long it comes home as Matter anyway. |
| **Breakaway** | Refuge | Active (23 stamina, 15 s) | Fold **four crystal plates** onto the friend you aim at (a teammate, or a player outside your team who crouches), or onto yourself, for twelve seconds: chest, right, back and left, flying from your hand and snapping on one by one. A blow or shot from anyone else breaks the plate facing it best: **they take half**, and the plate bursts at whoever struck, if within 6 blocks, for **2 + half a point per level**, throwing them back (never a boss). Plates still on when it ends fly home as Matter. A Matter a plate. |

**Architecture:** Load-Bearing absorbs falls onto your constructs. Switchback folds a narrow staircase through
a right angle; the bend follows which side of the nearest compass direction you aim. Felled Span topples a crystal
wall onto the strip ahead and leaves it as a bridge. Drawbridge projects a narrow twenty-block crossing and can retract it. Snap Rails adds guard
posts along Switchback and Drawbridge. Living Blueprint rebuilds a broken Sentinel Engine turret cell every
half-second while you stay near.

**Ballistics:** Bank Shot raises your ricochets from two to four, at +35% a bounce instead of +25%. Scattershot fans
five individually colliding Shards. Round Trip throws a disc that cuts out and back and comes home to your hand.
**Kaleidoscope** (it kept Faultline's place) snaps a ring of crystal mirrors, two high and open to the sky, round
the foe you aim at for seven seconds. The foe is pulled to the middle and held still until the last mirror lands
(half a second), so it can't walk out before the ring closes; bosses are never held. Your own Shards that strike the
mirrors, from outside or in, are caught: they rattle round the inner faces three times (a ring of light on each) and
then strike the foe for the bounces, twice as hard with Bank Shot. A Shard that ricocheted on the way in keeps those
bounces, up to eight in all. It rings anything up to a block wide and two and a half tall; aiming at nothing, or at
something bigger, says so and costs nothing. Unstable Lattice throws up to
six cells as Shards when you take constructs apart (that Matter is spent, not returned). Splinter Storm divides a
direct Shard hit into up to two fragments aimed at different visible enemies; fragments never divide again.

**Refuge:** Secret Threshold lets an empty hand open a two-block doorway in your matter, respecting build
permissions. Folded Shelter raises a snug, roofed three-by-three hut round you with a doorway behind (at Rank III,
Clean Exit opens the whole back wall for the team). Breakaway plates a friend, or you, against four blows. Rescue Cradle builds a three-by-three floor two blocks below you or an
aimed ally; a non-team player must crouch to consent. Pressure Valve ejects a melee attacker when you are beside
your matter, once per two seconds. Second Foundation can turn a fatal hit into a one-health escape once per
minute by raising an emergency shelter round you; it needs space for at least four cells. It checks damage
after armor and potion reductions and accounts for absorption, so a survivable armored blow does not waste the
rescue. It is not immunity to later hits.

### Signature: Ballista

Under Ballistics, after Round Trip. Spend **6 Matter** to fold a **crystal ballista** together on a
spot up to 12 blocks away (or just ahead of you): its blueprint is drawn in seams of light first, then its nine parts
fly from your hand along arcs and **snap in one by one**, and it only starts shooting once the drawing has finished it.
For **six seconds** it turns on the nearest foe within 18 blocks and looses **a bolt every second, 2 + tier/2** each,
landing when the drawn bolt reaches the foe. When it is done, or when you **press again**, it comes apart and **its Matter
flies home** into your orbit.

## Power combos

From Power Level 3, you and a friend whose power fits yours can strike as one: when a foe within 8 blocks of
you both glows gold, one of you presses **C** on it and the other presses **C** within 8 seconds. Each combo
costs you both 20 stamina and a minute's wait. Shift + C switches combos off and on. The rules every combo
shares are in [power-combos.md](power-combos.md).

| Combo | With | What happens |
|---|---|---|
| **Railgun** | Electrokinesis | You build a pair of rails toward the foe with a slug in the breech; the electrokinetic charges them and the slug fires through the foe and up to four more behind it. |
| **Drop Hammer** | Geokinesis | You build a drop hammer over the foe, posts, beam and ram; the geokinetic's stamp climbs the posts and shakes the ram loose onto it. |

## Matter and world safety

Matter is folded out of thin air, never taken from the player: no inventory block is read or taken, so nothing in
the inventory can be lost or duplicated by the power. The construct is a dedicated `heroesevolved:assembled_matter`
block with no loot table, no BlockItem, no block entity and an immovable piston reaction. Silk Touch,
explosions, cleanup and dismantling do not create resource outputs, so constructs cannot be cashed out into
materials.

Only strict air is eligible. No original block or fluid is converted, and the power cannot destroy a container
as a side effect. Occupied cells are skipped. Build-height, world-border, loaded-chunk, player build rights,
native interaction checks, claim break hooks and placement hooks apply to every cell, including repairs, Skywalk
plates and cells built later by a job. Jobs stop when authorization or PowerRules changes; borrowed casts use
the narrow Mimicry authorization gate. Enemy attacks honor teams, PvP, owned pets, creative/spectator players,
intangibility and intervening cover.

Every cell is recorded as a durable, per-dimension lease containing its coordinate, owner and expiry. Cleanup
removes only a still-matching construct state; later player edits are preserved. Unloaded chunks are never
force-loaded. Expired or cancelled unloaded leases retire from the capacity budget; their orphan blocks clean
themselves when their chunks load. A palette-filtered load check reschedules validation even if an interrupted
save lost the block's scheduled tick. Blocks also validate their lease every ten ticks, so a rewind-restored
construct without provenance deletes itself. A valid lease retains its original expiry through a rewind.

## Performance and lifecycle

Construction begins with at most four cells. Normal jobs place at most 24 cells each per server tick and share a global budget of 96; there are at most 32 jobs and two per owner. Every job has a finite coordinate list. The per-dimension lease cap is 2,048 cells, with 256 per owner, and expiry inspects at most 96 entries per dimension per tick. Owner counts are indexed, and repeated mining/rebuilding does not grow the inspection queue.

There are at most 128 active Shards globally and twelve launch Shards per owner. They move 2.8 blocks per tick, render a small effect every other tick and end at 64 blocks. Secondary fragments and sentinel volleys have hard caps. Sentinel Engine anchors its turrets to the original cast location. Logout, death, dimension changes, power removal and respecialization cancel runtime jobs and remove the owner's loaded geometry; unloaded geometry becomes orphaned and cleans itself on chunk load. Shutdown clears runtime objects. All sounds are vanilla events, preserving the mod's imported audio.

The awakening is a brief amber construction bloom and a visible-enemy repulsion burst. It creates no free blocks. The Evolved trial counts forty successful hits with Shards, Round Trip or Felled Span.

## Verification

`MatterAssemblyGameTests` (24 tests) exercises building from an empty inventory (stamina, cooldown and Matter
only), an inventory left untouched, a Panel landing cell by cell with real collision, no loot and its Matter coming
home (a mined cell's is lost), building as far as Matter allows and Matter regrowing, a fourth Panel taking the
oldest apart, Shards ricocheting off your own Panel a quarter harder, a Launch Pad throwing a friend along (no fall
damage) and a foe up (airborne), Kaleidoscope's open mirror ring holding a foe in the middle while it closes and catching a Shard fired
at it from the side, Skywalk catching a step on air, Sentinel Engine's
turrets, cancelled claim placement, build restrictions and containers, lease expiry and rewind orphans, later player
edits, Switchback and Drawbridge, Shard cover and allies, losing authorization mid-build, PvP, and Second Foundation.

`./gradlew runClient --init-script tools/assembly-preview.init.gradle` photographs the whole kit into
`build/assembly-preview/screenshots/` (28 shots: the orbit, a Panel from blueprint to sheen and in first person, a
floor over a drop, a ricochet into a pillager, a Launch Pad laid, held and throwing a foe and the caster,
Kaleidoscope closing round a pillager and a Shard thrown at it caught, rattling and striking, Sentinel Engine, Skywalk, Matter flying home, and minimal particles).

Admins: `/heroesevolved matter status|fill|set <amount>|clear [targets]` reports or sets an assembler's Matter and
takes their constructs apart.
