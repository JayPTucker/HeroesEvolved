# Storms round a villager, Starfall, traces and the blackout: notes for agents

Volume One's, moved here when it was taken out (January 2027). The classes it names are in commit `73bb94f4`; how to bring
them back is in [the overview](../README.md#bringing-something-back).

## Reusable patterns from overloads (storms round a villager)

- **Operator cancellation includes starts that have not ticked yet.** Cancelling only active events let queued village
  incidents start afterwards, and `Starfall.force(false)` previously left a natural shower on. The admin console uses
  `admin/AdminEvents` for its server-owned catalogue and lifecycle dispatch: `VillageIncidents.cancel` releases queued
  tickets, storm/meltdown cancellation drains their resume queues, `Renegades.cancelAll` removes a turning villager's
  movement root, and `Starfall` suppresses the cancelled calendar night while allowing future nights. Add an event's
  start variants, scope, status and cancellation there together. `AdminGameTests` covers these paths; `AdminPreview`
  clicks real buttons and photographs normal and compact layouts.

A villager whose gift wakes too strong to hold, at the centre of their own storm (`village/overload/`: `Overloads` runs
them, a `Weather` per `Storm` says what each does, `OverloadGeometry` holds every number the server and the drawing
share; art in `client/effects/setpiece/OverloadArt`). Built November 2026. What the player sees: [overloads.md](../overloads.md).

- **A new storm is a style, not a system.** Add a `Storm` (append it: its order goes over the network), a `Weather`
  class, a `Trouble` and flare colour on the emergency band, and a branch in `OverloadArt`. The countdown, calm, the
  break, saving and the village's panic are the engine's. The meltdown predates it and stays its own class; both now
  share `village/Shouts` (bubbles over runners, `runFrom`), so a third village panic shouldn't copy either.
- **Anyone can win; powers make it easier.** The core answer is to reach them and stay (`Overloads.calm`: nearest
  counts in full, others half, a telepath at range, the same power or a mimic twice as fast), so a storm never waits on
  who is online. The Dampener is the item answer and costs the gift (`Dampening.dampened` on the villager).
- **A storm that is nobody's uses the shared tornado.** `TornadoWind.storm` takes no owner: a `spared` predicate and a
  hazard `DamageSource` (`HazardDamage.OVERLOAD`, no knockback), a calm eye inside a fraction of the wall, and a throw
  high in the wall so what it carries falls. It draws as `SpeedCyclonePayload.STORM`, whose radius is the ring times the
  storm's scale; the server and `SpeedArt` both size the funnel through `OverloadGeometry.wall`, so the drawing never
  lies about the wall. A mob that has no owner sends the payload with the villager as its entity.
- **Under a sky-sized set piece, hide the sky's clouds.** Vanilla clouds are drawn after `AFTER_PARTICLES`, and soft
  geometry writes no depth, so they showed through the supercell's deck as blocks of blue. `mixin/StormCloudsMixin`
  cancels `renderClouds` while a deck is near (`ClientOverloads.hidesClouds`).
- **"In the open" is the heightmap, not sky light.** `canSeeSky` reads the sky light, which lags the light engine; a
  test's fresh roof let the cold through. `Blizzard.exposed` compares the `MOTION_BLOCKING` height with the head.
- **Freeze with vanilla's own frozen state.** `setTicksFrozen` gives powder snow's overlay, slowing and damage, and
  `canFreeze` already spares leather wearers and the freeze-immune. Vanilla thaws two a tick out of powder snow, so add
  two plus the chill each tick after the entity has ticked. The HUD's COLD ring reads the synced frozen ticks.
- **Temporary blocks a storm keeps.** Snow and ice go through `TemporaryBlocks.place(..., null)` with a short life, and
  the storm refreshes what it placed every ten seconds, so it all melts a while after the storm stops however it ends.
  Lay snow in uneven drifts, not single blocks: scattered layers read as tiles.
- **Send a village indoors** by setting `HEARD_BELL_TIME` on its villagers (a raid bell's hide), again every ten
  seconds while it lasts.
- **A whiteout is a branch of `BlizzardFog`** (`whiteout`), sized as how far you can see, not added to the
  cryokinetic's own storms (other drawing reads those). A wildfire's smoke haze is `ClientOverloads.fog`.
- **Testing storms.** The test world's build limit is under y 440: blocks placed there are void air, so stage
  block-placing tests at y 300. A mob with no AI never moves however its velocity is set (no `travel`): give AI to
  anything the wind must push. Storms reach past a test's plot: one batch per test, `mobGriefing` off while blocks
  would land on other plots, and hold a far chunk loaded with `setChunkForced`. `Overloads.progress`, `calm` and `hurry`
  stage a storm anywhere in its life; `py -3 tools/test.py village/overload` runs only these.

## Reusable patterns from Starfall (the Helixite meteor shower)

On rare random nights, meteors fall (`meteor/`: `Starfall` schedules the night and the falling stars near
players, `Meteors` runs every meteor, its health and its break-up, `MeteorEntity` is its body in the sky,
`MeteorGeometry` holds every number the drawing shares; art in `client/effects/setpiece/MeteorArt`). Built November
2026; rebuilt December 2026 as rocks powers strike. What the player sees: [meteor-shower.md](../starfall.md).

- **A random night that stays the same night** (December 2026; the user: "random times on rare occasion, not before
  every eclipse"). `Starfall.chosen(seed, day)` rolls each day from the world's seed (SplitMix64, no saved schedule)
  against `meteors.nightChance` and refuses a day within `GAP` nights of another roll, so `active` can be asked every
  tick, after a restart or in a test, and gives the same answer; a roll made at dusk with `level.random` would have
  turned a night on or off when the server restarted mid-night. `nextNight` answers the admin status. Tests take a
  world's real nights from `nextNight(level.getSeed(), 0)` rather than a day number.
- **One path, read by both sides.** A meteor's place in the sky is `MeteorGeometry.position(start, land, fallen)`: the
  server's body and the client's drawn rock use it, and its warning ring fills by the same `fallen`. The client runs
  `fallen` forward itself between packets (`ClientMeteors`), so a five-tick sync is smooth.
- **A path with time in reach.** The first path (`start.lerp(land, u²)`) left a great meteor within 48 blocks of the
  ground for six seconds of its eighty: nothing could fight it. The path has two legs now: a long approach that slows
  into an entry point `ENTRY` of the way back from the ring, then a final descent that takes `1 - SPLIT` of the fall and
  speeds into the ground (about twenty seconds in a power's reach). A piece breaking off low (`DIRECT`) falls straight
  down instead, or it would hover. So does a piece of the End (`Meteor.Kind.END`, `position`'s `end`), from as high as it
  comes: on the two legs it stopped about 27 blocks up and drifted down for its last five seconds, and the user asked for
  it "not to slow down before it hits the ground". Test: `aPieceOfTheEndNeverSlowsOnItsWayDown`.
- **Crouch-and-stare was no fun** (Trello, December 2026: "flight can stop them by staring at them and holding a key").
  It was replaced by a body that takes blows, so every power's own moves answer it and nothing new needs teaching:
  - **The runner keeps the health; the body only takes blows.** `Meteor` holds health, path and who struck it;
    `MeteorEntity` (a no-AI `Mob`, `noSave`, `noPhysics`, never pushed) is placed on the path every tick and spawned
    only over entity-ticking ground (`isPositionEntityTicking`), discarded when it leaves it, so a meteor can cross
    unloaded sky. An orphan body discards itself. Its hitbox is `BODY` times the rock drawn, so a hit that looks like it
    struck, strikes, and it shrinks with the rock (`MASS`, synced).
  - **What a blow counts for is one function**, `MeteorEntity.factor`, built on the boss lock table (`BossLocks.hitFactor`
    for `OUT_OF_REACH`, `BossLocks.plain`): explosions 1, arrows `ARROW`, bullets `BULLET` (`PowerWeapons.isBullet`),
    plain weapons and ungifted players `PLAIN`, anything no player's 0. `hurt` never calls `super.hurt`, so vanilla's
    damage events, invulnerability frames and death never run; the Super meter is charged by hand
    (`SuperMeter.dealt`).
  - **Aimed powers come free from `BossLocks.Lockable`:** the body is a lock target, so any power whose
    `OUT_OF_REACH` key is aimed takes `MeteorGeometry.aimed` when used in line with it. Telepathy is turned away in
    `answered` (the user: support powers get everyone out instead).
  - **Boss rules apply:** a per-blow cap (`hitCap`) and a per-second cap (`secondCap`, never below the blow's), and a
    great one's health raised for the party near it as it starts (`BossScaling`). It is in `c:bosses`, so it is never
    frozen solid, lifted, embedded or finished; it never dies the vanilla way, so it pays no Mastery.
  - **Every hit answers** (`Piece.METEOR_HIT`: flash on the struck face, a ring on its plane, chips), cracks spread with
    `1 - mass`, and a great one sheds a falling star at each of `SHED`. Broken over `BURN_UP` a great one burns up;
    lower, it falls as `SHARDS` stars. Its blast, harm and crater on landing scale with `left(mass)`.
  - **Held is a question, not a gesture:** `TimeStopService.isStopped(body)`.
- **Tell players what their power does** (Trello, November 2026: nobody knew how to stop a meteor). `Meteors.how(player)`
  reads it from the lock table, so the lesson can't disagree with what the body takes; `teach` sends it the first time a
  great meteor's bar reaches a player (`Meteor.taught`), then what breaks it, then what anyone can do (carry
  villagers). Test: `aGreatMeteorTellsEachPlayerWhatTheyCanDo`.
- **The fall** is 80 s for a great one (`GREAT_FALL`, the `meteors.greatTicks` default) and 20 s for a falling star. An
  existing server's config keeps its old `greatTicks` until it is edited.
- **A great event reuses the village machinery.** `VillageIncidents.Kind.METEOR` finds and loads a far village, and the
  great meteor holds it (`VillageTickets`), calls on the band (`Trouble.METEOR`), panics it (`village/Shouts`) and tallies
  its dead, as meltdowns and overloads do.
- **Ask which world's sky.** `Meteors.all()` holds every world's, and another world has the same coordinates: match
  `m.level()` before a place, and ask `Starfall.active(level)`, not the server's, for anything that stands in one world. The
  Fallfinder (`MeteorRadar`) asked neither until December 2026, so one built in the new world would have sounded for the old one's stars
  (`HelixMachinesGameTests.aRadarHearsOnlyItsOwnWorldsSky`).
- **A great meteor lands anywhere** (December 2026, step 5; the user: "random landings", "no home protection").
  `Starfall.great(server, Target)` rolls a village (`VillageIncidents`), the sea (`Starfall.sea`: water `SEA_DEPTH` deep
  with water `SEA_WIDE` out on four sides, `Starfall.open`) or the open (`Starfall.wild`), falling back to the open.
  With no village its `bell` is null: every village-only branch (`teach`, `bar`, `words`, `tally`, `VillageMemory`) asks
  `m.bell != null`, and the call and the ticket use the landing spot. `Meteors.greatAt` drops one with no village;
  `Meteors.great(level, near)` still treats `near` as a bell when there is none (the admin's "here" and older tests rely
  on it). `wild` keeps a village it happens to hit (it passes the bell, landing where it rolled).
- **Water takes the blow.** `Meteors.wet` (water at or under the landing) is asked once by `Impact` (a field) and on its
  own by `MeteorArt` (the client's fluid at the set piece's origin), so no payload changed. Wet: no crater, no rubble, no
  lip, no scar, the meteorite seated on the bed (`floorUnder` down to `SEABED`) and the bed scorched to stone, never
  magma (its bubbles drag swimmers down). `MOTION_BLOCKING_NO_LEAVES` counts fluids, so a landing in water sits on the
  surface. **Ice over water is water** (`Meteors.wet(Level, BlockPos)` walks down `ICE_DEPTH` through ice and snow, and
  `MeteorArt` asks the same method): before December 2026 a frozen lake was dry land, so a crater was dug into it and
  rubble and the lip were left on the ice, floating once it thawed. A wet landing breaks the ice over water where it
  struck (`Impact.breakIce`), and thrown rubble and the lip skip any spot `wet` says yes to.
  The drawing: a lit surface of revolution for the crown and the jet (`MeteorArt.water`: Hydrokinesis's colours,
  normal blending), streaks for drops, rings and a disc of foam, steam through the dust column's code with a steam tint.
  What read wrong in the first photographs: grey steam looked like smoke (it is near-white and fainter than dust);
  dust-thick skirt puffs on the sea looked like floating rocks (wet, they are thin flat sheets that fade in seconds);
  spheres on the crown's fingers looked like lollipops (they are tapered ribbons curling over into drop streaks); a teal
  cone with a ball on top looked like a lighthouse beam, and a mouth open at its top showed a dark hole from below (the
  jet is paled toward foam with `water`'s `pale`, closed in a dome, sheathed in white puffs with `MeteorArt.mist`, and
  breaks into broad sheets of spray); a camera-facing glow under the surface was cut in two by the water seen from
  above (the sunken meteorite's light is a flat disc on the surface). Steam and spray use `mist`, never
  `Shades.smoke`, whose dark sides turn anything white grey. `MeteorSeaPreview` photographs all of it.
- **Stopping one must pay more than letting it land.** Before step 5 a great meteor broken high paid nothing, while one
  that landed left seven blocks of meteorite: the game rewarded standing back. Now its heart (`HEART_METEORITE` blocks,
  `HEART_SHARDS`) falls where it was coming down, and `Meteors.reward` pays everyone in `struckBy` by share
  (`MeteorGeometry.mastery`, a boss's 120 from a quarter of the rock up) through `MasteryService.awardWorldEvent`; half
  if it lands. Test: `stoppingOnePaysItsHeartAndMasteryToThoseWhoStruckIt`.
- **A night's shape is a rate.** `MeteorGeometry.intensity(progress)` (0.4 at dusk, 1.3 at midnight, averaging about 1)
  divides the mean interval, so the configured `meteorSeconds` (config key `secondsApart`, 180 since Trello #253) stays the night's average; a forced shower uses 1.
- **Draw far things nearer.** Past 300 blocks a meteor is drawn toward the camera, smaller in proportion (as distress
  flares are), and never smaller than a share of its distance, so it reads as a bright point however far.
- **A set piece reaches players near its origin or its target** (`SetPiecePayload`, 128 blocks plus its scale). A
  meteor cracked high in the sky was sent to nobody until its target was the ground below it.
- **Find a crater's floor by looking down from the impact,** never from the heightmap (`Meteors.floorUnder`): under a
  tree or a roof the heightmap's top is the overhang. Let the search reach the world's floor (`>= getMinBuildHeight`),
  and never replace an unbreakable block; set the meteorite on top of bedrock instead. A lip of rubble set on the ground
  round the rim makes a sphere carve read as an impact, not a dug pit.
- **Emissive blocks for things that must read at night:** `emissiveRendering` draws the block full bright; light level
  alone only lights its neighbours.
- **Shared scorching.** `hazard/Scorch.column` burns grass to dirt and plants away for anything that isn't a player's
  fire move (an overload's wildfire, a crater's rim).
- **Heard and felt, timed by each client** (December 2026, the user: heard from far away, the ground shaking like the
  grocery store's wave, harder nearer). The server sends one `MeteorBoomPayload` the moment a meteor lands, bursts or
  sheds a piece (`Meteors.boom`, to everyone within `MeteorGeometry.heard`), and `client/MeteorBooms` waits its own
  distance: the jolt at `feltAfter` (120 blocks a tick), the sound at `heardAfter` (17.15). Sending per player from the
  server with a delay would mean a scheduler per player and the wrong delay for anyone moving. The approach rumble needs
  no packet at all: `ClientMeteors` already knows every meteor within 512 blocks and works out `MeteorGeometry.rumble`
  and `rumbleLoud` each tick, shaking every 8 ticks for 12 (as `WaveApproach` does) and driving one `MeteorRumble`
  stream. Every number (ranges, delays, falloffs, durations) lives in `MeteorGeometry`, which the tests check.
  - **A far sound at the loudness you choose, from the right side:** a mono file played with `Attenuation.NONE`,
    placed 8 blocks from the camera toward the boom. Vanilla's linear attenuation over `16 × volume` blocks gives no
    control of the curve, and a stereo file is never panned.
  - **The near and far booms are separate recordings** (`tools/generate-meteor-booms.py`, real bass drums and timpani),
    not one pitched down; the far one is low-passed near 500 Hz with echoes of the blow.
  - **Keep the old vanilla explosion quiet.** `playSound` with volume 8 reaches 128 blocks at once, ahead of the
    delayed boom; the landing's explosion now reaches 48 blocks, where the delay is a tick or two.
  - **A fixed preview camera (`TempestCamera`) hides the shake in photographs:** check it with numbers
    (`ClientMeteors.rumble()`, `MeteorBooms.last()`, `lastJolt()`), as `MeteorPreview` does.
  - **The multiplayer check drops two meteors** (`uitest/MultiplayerMeteorCheck`, between its staging and its power
    drill): one lands 30 blocks off, one is broken overhead, so the body's synced data, `MeteorPayload` and both kinds
    of `MeteorBoomPayload` cross a real connection, which single-player never encodes.
- **A landing is a paced job on the ring's clock** (December 2026, the user: bigger explosions, especially the great
  one). `meteor/Impact` runs every landing: the crater dug top-down over `digTicks`, rubble thrown, then a ring that
  runs out to `MeteorGeometry.shock` breaking windows, felling trees and shoving people. The ring's radius is one
  function, `MeteorGeometry.front(great, left, ticks)` (`shock × left × √(t / shockTicks)`, so it sweeps about the same
  area each tick), read by the server's band and by `MeteorArt`'s drawn ring, so glass breaks as the light reaches it.
  Every distance and count is in `MeteorGeometry`'s landing section, which `aLandingRunsOnOneClockBiggerForAGreatOne`
  checks.
  - **Hold its ground yourself.** `Meteors.finish` releases the meteor's ticket at the landing, so `Impact` takes its
    own `VillageTickets` hold sized to the ring and lets it go when the work is done.
  - **A budget, not a loop.** Columns join a queue as the ring passes them, and each tick works at most 1500 block
    changes (`BUDGET`); `Impact.slowest()` records the worst tick (6.6 ms for a great landing in a forest hamlet). The
    sphere's carve shares `NuclearFallout.clear`'s flags: no neighbour updates inside, full updates at the edge and
    near fluid. Only 14 windows a tick break with a sound (`destroyBlock`); the rest go silently.
  - **Rubble is real falling blocks** (`FallingBlockEntity.fall`, `dropItem = false` so a landing never litters items),
    thrown on arcs worked out from vanilla's 0.04 gravity and 0.98 drag to land at a chosen reach. Count only the throws
    that happened (a block can't start inside the ground).
  - **What failed felling trees.** Find a tree by looking down its column past everything (a test arena's barrier lid,
    a roof, an overhang is the heightmap's top) to the first run of 3+ logs standing on `BlockTags.DIRT`, not
    `PlayerBuilt`, with grown (non-persistent) leaves round its top. A cottage's log corner post on cobble is no tree.
    A neighbour's fall can take the leaves round a top, so a top inside a felled tree's box (inflated by 2) counts as
    wild too. The crown search must not skip what the log search already looked at (it once found no crown at all).
    Last, **sweep loose leaves** (`Impact.loose`): grown leaves next to what fell that touch no log within the box
    inflated by 4 go too, or crowns cut off by a neighbour's fall, and boughs beyond the crown search's five steps,
    hang in the air until they decay. A group that touches a log, runs out of reach or is bigger than a crown stays.
  - **A drawn ring follows the ground under the trees.** The server sends the client only the heightmaps that count
    leaves (`MOTION_BLOCKING`, `WORLD_SURFACE`), so `MeteorArt.ground` starts from `MOTION_BLOCKING` and looks down past
    leaves, logs and the air under a crown itself. Laid on the heightmap, the ring and the dust climbed every crown they
    passed.
  - **Dust that reads as dust:** wide, flat and see-through. Round, thick puffs in a row along the ring read as a ring
    of boulders.
  - **Photographed in a deep world.** `uitest/MeteorImpactPreview` (`tools/meteor-impact-preview.init.gradle`) builds
    its own flat world 64 deep (`FlatLevelGeneratorSettings.getDefault(...).withBiomeAndLayers(...)` with
    `WorldDimensions.replaceOverworldGenerator`): a great crater goes 9 deep, through the default superflat's floor.
    It plants a forest from `TreeFeatures` (`OAK`, `BIRCH`, `FANCY_OAK`, placed through the configured feature
    registry), builds glass-windowed cottages, a greenhouse astride the ring's edge and one cottage past it, then
    checks windows, standing trunks, hanging leaves (grown leaves at distance 7), the crater's size and the slowest
    tick, and shoots 15 photographs.
- **Powers answer it their own way** (December 2026, the user: a fire user using their ultimate on it, a telekinetic
  holding it back or steering it). Every answer is a branch on something that already existed, and every number is in
  `MeteorGeometry`'s answers section (`theAnswersRunOnNumbersBothSidesRead` checks them):
  - **The fall runs on a pace, not a clock.** `Meteor.pace` (1 its own speed, 0 held) is set every tick from the hold
    questions (`TimeStopService.isStopped(body)`, a Super playing on it (`strikes`), `MeteorGrips.pace`), and
    `progress` carries the fraction into `elapsed`. `MeteorPayload` carries the pace and `ClientMeteors` runs
    `elapsed += pace`, so a slowed one is drawn where it is.
  - **The far hand is a held thing** (`MeteorGrips`): a map of `ServerPlayer` to meteor, ticked from the meteor's own
    tick, paid with `StaminaDrain` (the Grip's table drain times `gripCost`, never `tryConsume`), dropped by `holds()`
    (out of reach, can't act, power lost). Grip (`telekinesis/KineticMoves`) asks `MeteorGrips` first in `canUse`,
    `activate` (fling if holding) and `deactivate` (Shift lets go). Steering moves `land` toward the aim a step a tick,
    clamped to `steerMost` from `aimed` (where it was first going), and looks the ground up again only when the spot
    crosses a block. A great one steered 16+ blocks takes a ticket on its new spot (`landKey`), as a falling star
    always does.
  - **Marks on the rock are times, not flags:** `ringingUntil` and `hotUntil` (start them at -1000), set by
    `Meteors.answer` after a power's blow (`struck(..., power)`, which `MeteorEntity.hurt` passes as
    `BossLocks.gifted(by) && !BossLocks.plain(source)`); ringing multiplies the blow and both caps by `CRACKED`; cold on
    a hot rock calls `quench` (a `whole` blow of `thermal(max)`, half credited to the heater). They go to the client as
    bits in `MeteorPayload.marks`, drawn by `MeteorAnswerArt.live`.
  - **Bracing asks the lock table's clock:** `Meteors.bracer` is the nearest geokinetic inside the ring who can act and
    `BossLocks.usedWithin(p, BRACE_TICKS)`; `Impact` takes `braced` and scales harm, shove, fire and crater. It is
    decided in the meteor's last `BRACE_LEAD` (14) ticks and kept in `Meteor.bracedBy`, because the brace's plates take
    that long to lock: sent at the landing, they were laid under the impact's flash and dust and never seen.
  - **Shields cover the village through the nuclear shield's question.** `NuclearShields.cover(target, center, damage,
    reach)` braces a shield-maker who can brace and covers villagers and allies near one (`coverer`); `Impact.strike`
    calls it for every body in the blast and skips the push and fire for anyone `shielded`. Copy it for any blast a
    shield should answer.
  - **A Super's meteor version is a `Ultimates.Run`** (`MeteorStrike`), made by `MeteorStrikes.make` before
    `Ultimates.cast` picks a foe, from a table of the fourteen Offense mechanics (`MeteorStrikes.Style`: look, wind and
    strike poses, name). The rock hangs still from cast to blow (`strikes++`, let go three ticks after), and the blow
    lands at `MeteorGeometry.strike(approach, distance)`'s tick, the same timeline `MeteorStrikeArt` draws, so the kick
    meets the rock on screen. `Look`'s ordinal rides in the set piece's seed: append only.
  - **Photographed from the side with the caster in frame:** `uitest/MeteorAnswersPreview`
    (`tools/meteor-answers-preview.init.gradle`) holds, steers, rings, heats and quenches one great meteor, plays Rising
    Sun, Wrecking Hand and Ten Past Ten on it and Glacier Fall on a falling star (shots timed from
    `MeteorGeometry.strike`), braces a landing and covers two villagers, checking each scene's numbers. Its first run
    failed half its checks because `replaceWithAbility` started each power's awakening (no `canAct`, and Space-Time's
    carried the player to Odessa): grant as `TrailerPreview.grant` does, intro already seen. Stage each Super on a
    fresh rock, or the marks still on it (five-tone rings) cover the shot.
  - **A mark on the rock changes the rock, not just its light.** White-hot first drew an ember glow over the meteor's
    teal and white halo, and in daylight it read as a black rock in white light. Now `MeteorArt` swaps the trail and
    halo to fire tones and the crust to molten orange while `hot`; a look that is only an added glow washes out.
  - **A flat shape must face whoever has to read it.** The grip's far hand first pointed its fingers along the tether,
    so its palm lay in the holder's line of sight: edge-on and half inside the rock, it never showed, even with the halo
    dimmed. `MeteorAnswerArt.grips` now catches the rock like a ball, palm to the rock and fingers up and over it, the
    wrist outside the rock's box, so the holder sees the back of a whole hand. Check a `KineticArt.hand` (or any
    ribbon or plate) from the viewer who needs it before blaming its colour.
- **Testing.** The `rewind_empty` arena's stone floor is at `absolutePos` y 1 with air under it: stand things at y 2. A
  test can stage a meteor anywhere in its fall (`Meteors.hurry`, `fallen`), set its `health`, and strike it through
  `Meteors.struck` or its body's `hurt`.
  - **The arena has a barrier roof about five blocks up.** An aimed answer's sight line (`BossLocks.seen`) stops at it:
    stage the meteor higher (`fallen` 0.8) and stand the player level with it over the roof.
  - **Freeze ends a field whose owner is not in the player list on the next server tick**, and a game test's player
    isn't: start it, call `Meteors.tick(m)` in the same tick, and stop it.
  - **Pigs wander out of a 4-block blast:** give test animals `setNoAi(true)`.
  - **A body over far ground is slow to appear in the full suite.** A great meteor staged at `fallen` 0.8 is over
    chunks far from the plot; `withBody` holds them, but in the busy full suite they took more than 30 ticks to tick
    creatures (the Telekinesis grip test passed alone and failed there). `MeteorGameTests.AWAIT_BODY` waits 80, and
    every test that waits for a body has 60 ticks more timeout than it needs.
  - **A listener far away:** add the player near the test, then `setPos` it out to 1,000 blocks. A fake player isn't
    ticked, so the level never loads chunks round it (`aStrikeIsHeardFarAwayAndFeltHarderNearer`).
  - **`anAimedPowerBreaksAPieceOff` can fail once** with "It has a body in the sky over loaded ground" when its ground
    isn't entity-ticking yet (a chunk-readiness race, December 2026): re-run before blaming a change.
  - **A landing test needs ground and room:** `itsRingBreaksWindowsFellsTreesAndThrowsRubble` fills `cryo_rework_arena`
    three deep with stone (its floor is one layer) and lands in its middle, so the ring's trees, glass and watcher fit
    inside its 32 by 80 blocks; its barrier lid is why tree finding looks down past everything.
  Measure a star's landing across the ground only: it lands on the tallest thing in its column, which in the suite can be
  a neighbouring test's arena, so a 3D distance can miss stars on the ring and leave them falling after cleanup.

## Reusable patterns from power traces

Marks left where powers were used (`trace/Traces`, a per-level `SavedData`). Built November 2026. What the player sees:
[power-traces.md](../power-traces.md).

- **Fed from the same place as attention:** `AbilityUseService` calls `Traces.left` after `CompanyAttention.seen`; the
  stamina a move cost decides faint (15+) or strong (30+), so the balance table decides what leaves a mark. Hostile gifted
  mobs leave trails from `GiftedMob.tickInTime` (every 100 ticks, a mark every 6 blocks, with its heading).
- **Fresh, not piled:** a mark of the same owner and kind within 5 blocks is made fresh rather than added (trails are
  never merged: each mark has its own owner id). At most 600 a level; the oldest go first.
- **Fade by the calendar** (`village/Days`), with rain adding wear; a mark's strength is worked out when asked, so an
  unloaded mark has faded by the right amount when it loads.
- **Drawn per player** (`sendParticles(player, ...)`), so a reader sees more and further than anyone else; each mark gets
  its power's particle plus a lingering coloured dust mote. The power's own particles alone (static sparks) were too
  small and short-lived to see a trail from a few blocks off.
- **Read once:** crouch-reading and a reader's passing notice are remembered per player and mark (a trail per creature),
  or every tick would repeat it. Readers are asked through `FightingStyles.hasPower`.
- **Only Vibe senses them** (Trello, November 2026: "that should be left to just Vibe"). `Traces.reader` is Vibe alone;
  the tick neither draws nor reads for anyone else, and `read` returns at once for a non-reader. The Company's sweep and
  investigators still use the marks server-side. The `draw` / `describe` non-reader paths are kept only for tests and
  admin text.
- **Reading keys include the dimension and what can be learned.** Trace ids are local to a level: global deduplication
  without the dimension silenced unrelated marks after travelling. `Traces.read` scopes both kinds of feedback by
  dimension and lets a newly gained reading power reveal the owner of a mark already examined without it.
- **Fresh evidence uses fresh witnesses.** `Traces.leave` resets `seen` to the latest use's witnesses when freshening
  a mark; OR-ing the old flag let an earlier witnessed use hide every later unseen one. `Traces.sweepNow` also checks
  the initial strength: a brand-new faint mark is exactly 0.5 strong, which once passed the strong-evidence threshold.
  `PowerTraceGameTests` covers both cases and reading across dimensions or after gaining a reading power.
- **The Company sweep** runs once a calendar day over players' unseen strong marks near villages; an investigator asks
  `Traces.fresh` before a covering village can fool him.

## Reusable patterns from chained consequences and the blackout (December 2026)

What the player sees: [gifted-mobs.md](../../gifted-mobs.md) (the Mark, bringing them back), [emergency-band.md](../../emergency-band.md)
(meltdown answers, guardians answering calls), [company-notices.md](../company-notices.md) (the taken),
[travellers.md](../../travellers.md), [eclipse.md](../../eclipse.md) (the blackout).

- **Totality silences powers only in the Overworld** (`EclipseService.arePowersSuppressed`, December 2026, the
  user's choice): it once asked only the phase, so the End fight, the Nether and the past lost every power too. Every
  power asks that one question; never test `isTotality` alone for "is this power off".
- **A threat to someone is a telegraph with answers, not a timer.** The renegade's blow on its own village lands only
  after its Mark has closed (`Renegades.mayHurt`: `prey == villager && closed`), and `tickMark` checks each answer when
  the ring closes (a player within `GUARD_REACH`, `Mercy.held`, `ESCAPE` blocks off) or at once (carried, sheltered).
  The numbers live in `gifted/SiegeGeometry`, which `GiftArt.mark` also reads. A new "save the victim" mechanic adds a
  branch to `tickMark`, not a second timer.
- **"Held" is one question.** `Mercy.held(mob)` (dampened, frozen, stopped, contained, embedded, carried, staggered) is
  asked by both the Mark and the reach; ask it, don't re-list the powers.
- **Bringing someone back restores who they were.** `Renegades.convert` saves the villager's `VillagerData` under
  `Renegades.WAS`; `Mercy.swap` makes a villager there, restores it, `Villagers.enter`s it, gives the gift back good and
  `Renegades.guard`s their home. Anything that turns a person into a mob keeps `WAS` so this works (Company assets too).
- **One shared list in saved data is shared by every test running.** `Taken` is one `SavedData`; a test that calls
  `Taken.clear` deletes the people of every other test mid-run (the asset test failed "A day later the Company brings
  them"). Tests remove only their own (`Taken.forget(level, id)`) and look their own entry up by id. The same holds for
  any static registry (`CallAnswers.recruit` takes a predicate so a test recruits only its own guardians).
- **Tag after registering, or guard the join by `loadedFromDisk`.** `Taken.joined` cancelled any tagged asset not yet in
  `ASSETS`, and `bring` tags it before `addFreshEntity`, so every new asset was refused (null from `bring`). A join guard
  that throws out stale entities checks `event.loadedFromDisk()`; `Blackout.joined` does the same.
- **Bystanders in thanks are other tests' players.** `VillageMemory.record` raises Company attention for the hero and
  everyone in `present`. With a 48-block "present" and `there.getFirst()` as the fallback hero, the refugees' arrival
  thanked a neighbouring test's player (a pursuit test read 22 attention, not 10). Pick the fallback hero by distance
  and keep "present" to who was really there (`Refugees.arrive`: 24 blocks).
- **Help from elsewhere is one class.** `CallAnswers` recruits good `GUARDIAN` gifts of other villages for calls in
  `ANSWERED` (troubles a gift can fight) after `HEARD_TICKS`, walks them while seen (`GiftedWork.seen`), and moves them to
  the edge when their time on the road is up and the edge is entity-ticking. `GiftedWork.tick` skips anyone answering.
- **"Under a roof" is read from the blocks.** `Level.canSeeSky` reads sky light, which lags a block placed or broken (a
  roof put over a test player didn't count), and the `MOTION_BLOCKING` heightmap counts glass and the barrier roof every
  game test structure is encased in (every test player read as indoors). `Blackout.roofed` walks up from the eye to the
  `WORLD_SURFACE` height and asks `propagatesSkylightDown` of each block.
- **Totality is "dark" for anyone who asks.** `Blackout.sunGone` (no sun burn, `mixin/SunlessBurnMixin`) and
  `CompanyOps.dark` (raids) both ask `EclipseService.isTotality`; a raid remembers it came at totality (`Raid.byEclipse`)
  so it ends, with its own line, when the light comes back.
- **A world event that spawns monsters** telegraphs each one at a fixed spot (`Blackout.rise`, `BLACKOUT_RISE` for
  `RISE_TICKS`), counts what is out plus what is coming against a cap (`near`), skips Peaceful and `doMobSpawning`
  false, tags what it made, keeps the live ones in a set pruned each second, and unmakes them when it ends (undead
  ignite, the rest sink with a set piece). Test-side, `clearNear` removes only one test's cracks and creatures.
- **Admin rows:** Blackout (Send a wave, Ring the bells, Light returns, Cancel = `Blackout.callOff`, which stops this
  totality's waves until the light is back); gifts (Mark now = `Renegades.hurry`, Bring back = `Mercy.bringBack`; cancel
  also `CallAnswers.clear`); company (taken count, Bring the taken). Commands: `/heroesevolved eclipse blackout [stop]`,
  `/heroesevolved company taken [bring|release]`.

## From village-events.md (taken out of the live notes, January 2027)

- **An event the Eclipse rolls.** `VillagerMeltdown.eclipse(server)` watches `EclipseService.phase` change. On
  `DEPARTURE` it rolls a config chance and schedules the awakening for a random moment later. If no village is near
  a player, it retries every ten seconds, up to twelve times. Give every rare event an admin command too
  (`/heroesevolved eclipse meltdown [seconds]`).
- **A lesson must not promise what the server doesn't do.** The table test ties the words to the code: a line says
  "twice as fast" exactly when `Overloads.twice(player, storm)` is true, and the meltdown shield sentence is appended
  exactly when `NuclearShields.makesShields(power)`. Change the rule there and the words follow (or the test fails).
- **"Calms twice as fast" is one question: `Overloads.twice`** (telepath, the storm's own power, a Mimic, Pyrokinesis
  against a blizzard, Hydrokinesis against a wildfire). `calm()` reads it; never write a second list.
- **A countdown that can run at a fraction of the pace keeps an accumulator,** not a rounded step: `Overload.pace`
  adds `Overloads.pace(o)` each tick (soaked wildfire 0.5, slowed time `1 / interval`) and takes one off the fuse per
  whole point, as `Meltdown.pace` already did. Slowed time is asked once, through `VillagerMeltdown.slowed(entity)`
  (`1 / TimeSlowService.mobInterval`), by both countdowns: a countdown that runs on the server tick is not slowed by
  the entity-tick skipping Between Seconds does, so it must ask.
- **A trouble that isn't the village's own still goes through the band.** Sylar's Ultimatum (Trello #241) added
  `Trouble.SYLAR` (brass flare in `VillageArt.FLARE`, by ordinal, so append): `EmergencyBand.call` while his clockwork
  or collar ticks, `PowerAnswers` rows for every power and an `anyone` line from `SylarUltimatum`'s constants, and
  `VillageMemory.record` / `Rebuild` for the ending. Its notes are in the bosses skill's built-bosses.md.
- **Bunker radios are counted, not rolled.** `BunkerRadios.owed(players)` is one for every two (rounded up);
  `BunkerData.counted` (with `pods`) holds who has woken or been told, `BunkerData.radios` how many went in. `stock`
  runs on each waking and every second from the bunker tick, so radios owed while the chest wasn't loaded (or from worlds
  older than the radios) arrive later. The chest is found from the room blueprints' `loot:records` marker, never in
  `BunkerBuilder.finish` (which also fills the past's bunkers). A chest gone or full leaves the radio on the floor.
- **Make "just kill it" the wrong answer.** The meltdown villager cancels incoming damage (except
  `BYPASSES_INVULNERABILITY`, so `/kill` still works), and each hit takes ten seconds off the countdown. His death
  sets him off at once.
- **A rewind over his blast brings him back** (December 2026). The crater is real block changes, so Rewind and Overrun
  put it back, and the villagers it killed; he returns with his meltdown in his data, so it resumes from the fuse he had
  then. A rewind once crashed dedicated servers here (two quadratic steps over 160,000 blocks): see
  [powers/time.md](../../agents/powers/time.md), "A rewind must cost in proportion to what it puts back".
- **Powers that answer an NPC.** The event exposes the same small API as a radioactive player: `critical(entity)`,
  `hold(entity)` (the countdown skips a tick) and `defuse(entity, by)`.
  - `SpeedContainment` targets any `LivingEntity` and picks the player or villager version in three small
    helpers, so the containment run works on both without a second copy.
  - Freeze and time stop are read with `CryoService.isFrozen` / `TimeStopService.isStopped`.
  - Carrying uses the existing sneak + use carry, which works on any villager.
- **Countdown UI.** A `ServerBossEvent` shown to players near the event is the countdown (`Meltdown 0:42  Safe 3/9`);
  the radio carries the words. A world marker that must be found from afar (the safe point) is a re-sent set
  piece: a tall column of light plus a ground ring.

## From hazards-and-suits.md (taken out of the live notes, January 2027)

- **Village counts that don't shrink.** A meltdown's village is gathered again every two seconds (near the bell, a
  home/job/meeting memory near it, or in the blast's reach), never shrinks, is saved with him, and the end count treats
  an unloaded villager as alive unless the death hook saw them die. Check `brain.hasMemoryValue` before `getMemory`.
- **A safe point outside a village.** `VillagerMeltdown.safePoint` reads the village's POIs (`PoiTypeTags.VILLAGE`) for
  its extent, then searches rings outward from just past it for open natural ground clear of every building and of the
  blast. Use it for any "meet here" marker that must not land on a roof.

## From skills (taken out of the live notes, January 2027)

- **A gift that wakes too strong is a world event, not a mob.** A storm's gift (Pyrokinesis, Flight, Cryokinesis) waking
  good may overload instead of guarding (`Renegades.awaken` asks `Overloads.wake`; calmed, it ends in
  `Renegades.guard`): a wildfire, a supercell or a blizzard round the villager, answered by reaching them. Its patterns
  are in [village-events.md](../../agents/village-events.md) ("overloads").
