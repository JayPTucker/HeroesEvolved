# Superspeed: notes for agents

The wake and what's in it (`speed/`, `TowArt`, `ClientWakes`). Containment runs are in [power-interactions.md](../power-interactions.md), Blur Boxing in [fighting-styles.md](../fighting-styles.md), Perception and slowed time in [time.md](time.md). What the player sees: [superspeed.md](../../superspeed.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## The rework of December 29, 2026 (read this first)

The power was made again on 2.0's kit: one rule (**whatever you run past comes with you; stop, and it goes on past you**), five keys pressed
six ways, a new fighting style, hidden techniques and a compass tree. The design and its reasons are
[superspeed-rework.md](../../superspeed-rework.md). Action and node ids were kept (`speed_snatch` is Full Stop now, and `speed_lightspeed` Wind Arms;
names are in `en_us.json`). It is still an **old world power** ([1.0-powers.md](../1.0-powers.md)): `newpower/Remade` lists it, and it climbs to Level 20 with
three branches (Momentum Fighter, Courier, Perception). The run itself, the wheel's settings, water, walls, stairs, friction, Overrun,
Perception, the tornado and containment stayed. Momentum as a bar, the lightning, and the afterimages behind an ordinary run are gone
(copies of a player are still drawn for Mirages and the Ultimates).

| What | Where |
| --- | --- |
| **The rule:** who's in it, where each hangs, what it weighs, when it finds its feet | `speed/Wake` (one to a runner), along `speed/Trail` (the way they came) |
| Every number: how wide and long, where the nth thing hangs, how far a stop throws | `speed/WakeGeometry`, read by the drawing too |
| **The stop:** all of it goes on, and what it meets | `speed/Stops` (`Flung` is one thing on its way) |
| What a runner has: sparks, and Can't Stop | `speed/Sparks` (a `Reserve`: what's left is what isn't carrying anything) |
| The five moves by press | `SpeedMoves.press` to `Runs` (Accelerate), `Blitzes`, `Stops` (Full Stop), `Arms` (Wind Arms), `Laps` (Cyclone; the ring, the tornado and the vacuum are still `SpeedKit`'s) |
| The tree, hidden techniques, two friends | `SpeedSkills`, `SpeedActives`, `SpeedHidden`, `SpeedPartners` (Tow Launch with Flight, Bow Wave with Hydrokinesis) |
| The style, the Ultimates | `SpeedStyle`, `SpeedUltimates` |
| What a client knows | `WakePayload` to `client/ClientWakes`, which places what's in it for itself between ticks |
| Drawing | `setpiece/TowArt` (the wake, the stop, the wind), `setpiece/SpeedArt` (the Ultimates, the awakening, the cyclone's ring), `SpeedEffects` (old effect kinds other systems still send, as pieces of the wake) |
| The body | `SpeedMotion` (waist, hips, head), `client/SpeedPoses` (arms), `client/SpeedRunPose` (the run itself) |
| Tree page, admin | `gui/SpeedCompass`, `SpeedAdmin` (row "Wakes") |
| Pictures | `tools/new-powers-preview.init.gradle -Ppower=superspeed`, scenes in `uitest/SpeedScenes` |
| Tests | `SpeedReworkGameTests`, `SpeedRunGameTests`, `SpeedKitGameTests`, `CycloneSpeedGameTests`, `SpeedActivesGameTests`, `WallRunGameTests` |

- **What's in the wake is placed, never pushed.** A foe given a velocity of two blocks a tick fell out of the wake at full pace and stood
  still in the air: the ground a runner gets to has only just loaded, and a mob on it isn't ticked for the first moment, so nothing
  moves it. `Wake.pull` works out where each hangs on the trail, looks along the way there for walls, and sets the position. Anything
  that has to keep up with a runner needs the same (`flatOutTheyreStillThere`).
- **A client places them too.** Sent positions arrive every third tick or so. `ClientWakes` keeps its own trail from where it sees the
  runner, and moves what's in it every tick; it snaps only past 8 blocks out. The server's word still wins once they're let go.
- **A gap in the trail is a jump, not a run.** Over 26 blocks in one tick (a teleport, a rescue) the trail starts again; 9 to 26 is a
  burst (`Wake.burst`), and the way there counts as a part of it. Both sides use the same two numbers.
- **What stands between your camera and you isn't drawn** (`ClientWakes.inTheWay`, in third person from behind, and only for the runner).
  It cancels `RenderLivingEvent.Pre` at the highest priority, before `render/PoseBracket` opens anything.
- **What's let go goes round you.** Everything behind a runner flies forward through where they're standing, and in first person that's
  through your face. `Stops.Flung.round` sends it by on either side and back onto its line.
- **A stop isn't a stutter.** Moves arrive unevenly, so a tick with no step while the sprint's still held isn't one. A stop is: no
  step and no sprint, or a wall. `SpeedRunGameTests.aSuddenStopThrowsAGust...` holds both halves of that.
- **One thing at a time picks them up.** `Wake.AGAIN` says when something let go of may be taken again (2 seconds), for every runner at
  once, so two of them can't pass a player back and forth.
- **Pace, not velocity.** Every blow asks `Wake.pace`: how fast they've just been, fading. A Blitz or a swerve counts for as fast as it looks.
- **The wake is drawn from the ground up:** grass over, bits of whatever's underfoot, a shade under each strand, and only then light. As
  gold ribbons in the air it was a trail like any other. Strands are smoothed twice (`relax`), or a corner shows every tick it was
  sampled at.
- **Tests:** `NewHero` can't run, so `Wake.of(p)` and then moving the body a step a tick is a run. A `FakePlayer`'s `teleportTo` leaves
  its position alone; also call `setPos`.

### How their body moves

Somebody who has never once been able to stand still. Four families: the lean (the whole of them goes forward before the feet do anything,
further than they could stand), the stride (long and low, the hands like blades, and the head never moves), the swing (over on the inside
of a corner, a hand near the floor, looking back at what's coming round) and the stop (side on, a knee down, one hand dragging, already
looking at where it's going). They lean from the feet and never fold at the waist. There's no wind-up to anything: the first shape is the
move, and what follows is them catching up with it.

- **Wall running's lean is the whole model's,** in `FightingStylePoseRenderer` (`WALL_LEAN`, about the waist). That
  swings the feet into the wall, so the model is also moved back from it (`wallBack`, `WALL_GAP`) along the wall's yaw
  (`wallYaw`), not the body's. `FightingStylePoseRenderer.turn(player)` is the turn the body was last drawn with; anything that draws a
  copy of a leaning body needs it (`SpeedAfterimages`). First person never tips.

## Running: patterns that stayed (November and December 2026)

- **A big step height is not a fast climb.** Vanilla's `Entity.collide` tries the step heights it finds in ascending
  order and takes the first that gets the body further, so any walker climbs one tread a tick: a speedster at two
  blocks a tick went up stairs at exactly half a block a tick (a block on full-block steps), colliding with every riser
  (Trello, December 2026). `mixin/SpeedStairsMixin` (common, so prediction and the server's move check agree) asks
  `SpeedMovement.shortOnStairs` (a runner's move that stepped up and still had ground to cover) and has
  `SpeedMovement.climb` collide the rest again from where each tread left the box, up to `MAX_TREADS`. A pass that
  climbs nothing (a wall, or the top) ends it. The server needs nothing more: its check of the move goes up first and
  then across, so it already accepts the climb. Measure it with `tools/speed-stairs-preview.init.gradle`, which logs
  every tick on both sides at four paces; `SpeedKitGameTests.aRunnerClimbsStairsAtTheirRunningPace` checks it.

- **Wall running is the client's move, checked by the server (December 2026).** It replaced the old "level 4 wall assist"
  (thirty ticks of upward push from the server, with no speed gate and no pose); the client owns the player's
  movement, so a climb steered from the server would fight it. `speed/WallRun` holds every rule and number (the pace gate `MIN_PACE`, height by pace `reach`, what is a
  wall `wall`, the climb's steering `steer`) and is read by both sides. `client/SpeedWallRun` measures the real pace
  over the last `PACE_TICKS` client ticks (vanilla drops sprint on a horizontal collision and the stop has already
  zeroed the speed, so look back), starts on `horizontalCollision`, and sets the next tick's velocity after every move;
  `SpeedWallRunPayload` tells the server, which checks the start against its own record of the run
  (`Runner.wallPace`, which also caps the claimed pace) and a wall beside its own copy of the body (`WallRun.beside`,
  looser than the client's `touching` because the server's copy can be a move behind; without it a modified client could
  claim climbs in open air and chain vault resumes to hold Momentum standing still), and broadcasts the gestures and effects. The server's move check already accepts a body
  pressed into a wall going up, so nothing else is needed. While `Runner.wall` is set the runner counts as running
  (sprint is gone on the wall), Momentum holds, the stop gust stays quiet, and a climb never ended is
  forgotten after `WallRun.longest(pace)` (a lost packet). In the air input acceleration is tiny, so `steer` sets the
  velocity outright each tick, with a small press into the wall so `touching` stays true; a vault resets the fall
  distance and the client turns sprint back on, or the run ends at the lip.
- **Running on water hangs on the sprint flag, so keep the sprint, not the shape (Trello #214, December 2026).**
  `SpeedMovement.waterSurface` (via `SpeedWaterCollisionMixin`) gives water a top only for a sprinter, on both sides.
  Vanilla's `LocalPlayer.aiStep` drops the sprint the moment Forward is let go, so a skid dodge (A, S or D alone), a
  strafe or a sprint punch dropped the runner in. `SpeedWaterSprintMixin` (client, `aiStep`) and `SpeedWaterAttackMixin`
  (`Player.attack`, both sides) veto only `setSprinting(false)` while `SpeedMovement.keepsWaterRun` holds: on the
  surface right now (`onWaterRun`) and still steering or gliding faster than `WATER_GLIDE`. The server sees the same
  sprint through vanilla's sprint command, so its collision check agrees; don't widen `waterSurface` itself to non-sprinters
  (the server can't see the keys). The surface catches only feet arriving from above, so a swimmer never got back on:
  `client/SpeedSurfacing` lifts a sprint-swimmer heading up (or head out) onto `SpeedMovement.surfacing` (the water's
  top within `SURFACING_DEPTH`, open above, room to stand) with a small bound, as `SpeedLedge` drops one: the client owns
  its movement and the lift is under the server's move limits. `WATER_RUN` now marks only eligibility (Level 3 with
  Accelerate on), not "running this tick", so a paddling swimmer has it before their sprint reaches the server.
  `SpeedWaterFoodGameTests` checks both; `tools/speed-water-preview.init.gradle` drives the real keys in a real client.
  `keepsWaterRun` needs `onGround`, so any push a runner gets on the water must press down a little: a level one drops
  them in ([fighting-styles.md](../fighting-styles.md), "A push along the ground").
- **The wake a water run leaves is `client/effects/setpiece/SurfaceWake`** (December 2026), the same class as the spray
  behind a low flyer ([flight.md](flight.md)): a runner is a second style of its samples (`Sample.run`, `runWake`), not a
  second system. What differs and why:
  - Pace is the step just taken (`getX() - xo`), not `getDeltaMovement`: once a frame is drawn, the ground's drag has
    nearly halved a runner's velocity. (`FlightVisualGeometry.travel` is right for flyers only.)
  - The tail is **two sheets standing almost shut**: one flat sheet up the middle vanished from behind. Their feet are
    whiter than a flyer's, since sheets lying over each other added up to a cyan stripe from above.
  - The runner's own third-person camera hangs a few blocks off their heels, just where the tail stands, so their own
    wake fades much sooner near it (`room`).
  - `plough` replaces the dust, grit and scorched skid marks of `SpeedArt.gust` where it is drawn over water
    (`SurfaceWake.wet`). Any new ground effect of a speedster should ask `wet` too: they run on water.
  - Photographs and checks: `tools/speed-water-preview.init.gradle`. Its runner wears the velocity suit, because without
    it a run at the top pace burns them and every burn checks their stride, which looked like a fault in the wake.
- **Speedsters don't pass through blocks** (removed December 5, 2026, at the user's request): every wall is run up, and Blitz needs a
  clear path (`SpeedService.swept`). If it ever comes back, the client and the server must ask one shared question in `WallRun` before
  a climb or a pass (they once disagreed on which happened), and the server should cross square to the face (`Passage.through`). The
  game tests stand the runner against a wall in doubles: the test world lies over a million blocks out, where
  `wall.getX() - getBbWidth() / 2` (int minus float) rounds to an eighth of a block and puts the body inside the wall. Photographs:
  `tools/speed-wallrun-preview.init.gradle`, a real client up real walls.
- **The whole model can move as well as turn.** `BodyMotion.whole` blends five channels across gesture changes
  (twist, pitch, roll, drop and `back`, a shift in blocks along the axis yaw), so a pose that must keep a foot or hand
  on a surface while the body pivots (the wall run) can slide the model away from it and still blend in and out.

- **Copies of a player.** `SpeedAfterimages` snapshots the real skin, limb pose and gear (`Likeness.gear`: armour, held items, conjured
  armour) and leaves it fading for 18 ticks; `Likeness.draw` puts the gear on the ghost in the same tint, before its skin, so the
  gear's depth hides the skin it covers. The user's rule is that every copy of a player wears and holds what they did. Use
  `along(from, to, n)` for a burst, `ring(center, r, n, phase)` for a lap, and `at(near, position, yaw)` for one placed anywhere.
  The runner must be within three blocks of `near`/`to`. An ordinary run leaves none now.
- **Held states pulse.** The Mirage re-sends its effect every five ticks while it lasts; each pulse places a few copies by the game
  time (not the random source), so every viewer sees the same crowd.
- **A cast that the player fights through gets an effect, not a pose.** Perception once held a pose for two seconds, which left the
  hands useless right when shots needed catching (Trello, November 2026).
- **Perception is held on stamina, like Between Seconds.** It was a fixed six seconds (ten with Long Perception, now its Rank III reward), too
  short for a speedster sharing their pace with friends (Trello, December 2026). `startPerception` now opens a field
  that outlasts any bar and starts a `StaminaDrain` under the node's id (`PERCEPTION_ID`, `perceptionDrain`: 3 a
  second, 2 with Long Perception, recovery held); `stopPerception` ends it with its closing sound, `endPerception`
  quietly. A held skill technique ends on the key pressed again or Shift and the key through
  `ExpansionSkills.running`/`end`, which `SkillCatalog`'s default builder wires into `deactivateOnPress`/`deactivate`:
  give the next held technique a branch there, not its own key handling. Skill nodes have no row in
  `power_balance.json` (the table's rows must be core actions), so the start price is `SKILL_FIXED` in `balance.py`
  and the per-second numbers are constants beside the code (as Levitate's are). The action bar says what it costs and
  how long the bar lasts, or only how to end it with unlimited stamina ("-0 stamina/s, 0s left" read as about to stop).
  Tests: `PerceptionHeldGameTests` (through `AbilityUseService`, so the real key path).
- **Bursts teleport, swept.** `SpeedService.move` teleports along a `swept` path; build any new dash on it, and call `Wake.burst` so
  the way there pulls things in as a run would.

- **Deflecting shots and clearing the air (Wind Arms).** `SpeedWindArms.catchShot(level, shot, from, to)` turns any
  projectile whose step this tick crosses the funnels, sampled every 0.4 blocks so a TaCZ bullet that crosses the whole
  funnel in one tick is still caught. It is asked from three places, like the Vibe guard: `events/SpeedWindEvents`
  (before each projectile's tick, and on impact) and `TaczLink`'s `EntityHurtByGunEvent.Pre`. Turned shots take the
  speedster as owner, so they are never caught twice; a trident keeps its thrower (loyalty) and is remembered instead.
  - An `AreaEffectCloud` never sends its own position (its tracker interval is effectively never): move it with
    `setPos` and broadcast a `ClientboundTeleportEntityPacket`.
  - Particles exist only on clients, so each client blows them itself: `client/effects/WindArmsAir` walks the particle
    engine (`mixin/ParticleEngineAccess`, `mixin/ParticleWindAccess`) for every player in the `WIND_ARMS` pose, using the
    same `SpeedWindArms.inFunnel` test as the server. This is how to make any power move smoke, spores or dust.

- **A visible runner must be hittable there.** Cyclone formerly drew a puppet on the rim while leaving the body
  at the eye. `CycloneGeometry` now supplies its eased opening and laps to the server; the player is swept round
  that path, and `SpeedCyclone` draws on that same path (see below). A blocked lap ends safely. A runner carried round
  the ring in first person sees nothing useful, so `TempestCamera` pulls the view back for every run, not only once
  a tornado has risen ([flight.md](flight.md), "Sound and feel"). Tornado windup is 190 ticks;
  tap duration stays 60, and the longer windup does not add eight seconds of ring damage. Test inflow with horizontal
  distance: measuring 3D distance counted the funnel's successful lift as failed pulling (`SpeedRunGameTests`).
- **Wind puts fire out, in one place.** `ability/service/Elements.blowOut(owner, level, box, limit)` removes fire
  blocks (break event only at a real fire, like Cryo's `snuffFire`); `rush(player, from, to)` is a body moving faster
  than `RUSH` (0.4 a tick) through fire, called by `SpeedService.tickRunner` and `FlightService.tick` (which keeps
  last tick's position in `RUSHED`); `groundRing` is the box under a ring, used by the Cyclone every five ticks and by
  `TornadoWind.blow` (so a speed tornado, Flight's Tempest and Hydro's Maelstrom all do it). `SpeedKit.lap` blows out
  fire on the path before treating it as a wall (Trello, November 2026). Tests: `CycloneSpeedGameTests`
  (`rushingThroughFireBlowsItOut`, `aCycloneBlowsOutFireInItsRing`).
- **Laps follow the ground, and both sides find it the same way.** The ring used to run level at the eye's height,
  so a single block on the path was a wall and ended it (Trello, December 2026). `CycloneGeometry.floor(level, x, z,
  base)` asks only blocks for the floor nearest the ring's height within `STEP` (2) up or down, `base` over a deeper
  hole and NaN at a wall. `SpeedKit.lap` walks each tick's arc in half-block steps on it (a climb of more than
  `STEP` between steps, fire or lava ends the run), and `SpeedCyclone.View.runner` sets the drawn runner, ghosts and
  trail on the same floor (cached on a quarter-block grid per ring). Tests: `CycloneSpeedGameTests`
  (`theLapsRunOverStepsOfOneOrTwoBlocks`, `aWallTallerThanTwoBlocksStillEndsTheLaps`).
- **A speed you set must be a speed you see.** The Cyclone's scroll setting once changed only the wind's drag and
  heat: the laps ran at a fixed 0.42 radians a tick at every setting, so scrolling up looked like nothing.
  `CycloneGeometry.lapSpeed(setting)` now runs 0.26 to 0.9 (setting 3 keeps the old pace), and the run is a
  `CycloneGeometry.Laps` schedule (from-age, angle, current and target lap speed, changing at `ACCEL`), so a change
  carries on from where the runner is instead of jumping. `SpeedKit` re-plans it with `toward(...)` on every
  scroll and sends it at once in `SpeedCyclonePayload.laps`; the client integrates the same schedule and fades the
  small difference its latency makes over six ticks (`SpeedCyclone.laps`). Keep the run's clock separate from any
  timer you reset: a tornado falling back into a vacuum resets `start`, but the laps keep `born`.
- **Draw a teleported body on its schedule, not where the client has it.** The server carries the runner with
  `teleportTo` every tick, and the client's `handleMovePlayer` sets `xo = x` on an absolute teleport, so the local
  player's body jumps a whole stride a tick with no smoothing (and other players see it every second tick through
  tracking). `SpeedCyclone` hides the body and draws the stand-in at `View.runner(age)` every frame; the afterimages
  are the same schedule `GHOST_TICKS` apart in the past, so they reach further round the faster it runs.
- **Scale the whole effect by one pace number.** `View.pace(age)` (0 at the slowest setting, 1 at the fastest, from
  the eased lap speed) drives everything in the ring's drawing: how long the strands are (as `omega / LAP_SPEED`), the wall of air,
  the bow of it pressed up ahead, the scorched track past 0.62, the lean
  (`SpeedCyclone.lean(angle, pace)`), the leg cycle and the ghost count. Because it reads the eased speed, the
  effects build up and die down with the runner, not with the key. A one-off on a change (a boom ring on a step up,
  a skid on a step down) is stamped when the new schedule arrives (`surgeAt`, `brakeAt`) and placed where the runner
  was then, so it hangs in the air behind them.
- **Scripted movement is not a run for friction.** Once the body really laps the ring, `SpeedFriction` measured the
  laps (a fixed 2.7 blocks a tick at every setting, over `FRICTION_PACE`) and burned even a vacuum in under two
  seconds. While a Cyclone holds the runner, heat comes from `SpeedFriction.cycloneHeat(setting, fastest)` instead
  (none at the vacuum or below the top two settings) and the smoothed pace is zeroed so the laps don't linger after.
  Any other move that carries the body on a set path (a combo's glide, a rescue) should do the same.
- **A suffocation must outrun vanilla's refill, and the undead don't breathe.** The vacuum never seemed to choke
  anything (Trello, December 2026). It took 10 air a tick, but vanilla gives back 4 a tick out of water, so a full
  breath lasted 2.7 s and a tapped three-second ring hit at most once; and it skipped anything that
  `canBreatheUnderwater()`, which in 1.21 is the whole `#undead` tag (zombies, skeletons, husks, drowned) through
  `can_breathe_under_water`. `SpeedKit.suffocate` now takes `VACUUM_AIR` (20) a tick, so breath is gone in a second,
  and counts ticks held without air per creature (`Cyclone.airless`, cleared when it leaves the ring): a creature
  that doesn't breathe is torn at after the same `VACUUM_GASP` ticks. Choking is `DamageTypes.DROWN` credited to the
  runner (it ignores armour, throws nobody back, isn't a punch for `SpeedEvents`, and reads "drowned whilst trying
  to escape"), and each choke sends `SPEED_GASP` bound to the creature (`CycloneArt.gasp`: wisps from its mouth to
  the eye). Test: `aTappedVacuumChokesTheLivingAndTheUndeadAlike` (a husk, which neither breathes nor burns in
  daylight, so its harm can only be the vacuum's). Any other "no air" effect should check undead the same way
  (`TornadoWind.choke` still skips them; the tornado's own wind hurts them).
- **Targetable mirages reuse `ShapeDecoy`.** `AdvancedTechniques.Mirage` keeps the owner and three speedster decoys,
  whose `runMirage` moves through swept, terrain-aware steps. They reuse the player's profile and Jade disguise
  question. `ShapeshiftTricks.burst` branches before shapeshifter confusion or damage: a struck speed copy only bursts.

### Between Heartbeats: illusions that fight (November 2026)

The Defense Ultimate was "every blow finds an afterimage" drawn as gold figures of light; the user wanted afterimages
of the actual player and copies that fight. It is now: vibrate (to `SPLIT`), three illusions tear loose, they fight
every enemy within 32 blocks for twelve seconds, and run home at `HOME` (`speed/SpeedUltimates.BetweenHeartbeats`).

- **Copies are `ShapeDecoy`s in a third mode, driven by the run.** `setupIllusion(player, ticks, lane, struck)` makes a
  speedster copy whose movement comes from the Ultimate's run each server tick (`runToward`: swept, a block up where it
  must, settling down slopes), not from the decoy's own tick. A blow asks the run's `struck` predicate (step aside,
  break on the third) instead of bursting. Don't write a second "copy of the player" entity: the decoy already has the
  profile, Jade's disguise answer and the renderer.
- **A copy is the player: dress it.** Spawn data carries the maker's entity id (`ownerId`); `ShapeDecoyRenderer.sync`
  copies their armour and held items onto the stand-in (only when they differ) and copies the swing
  (`swinging`, `swingTime`, `attackAnim`), which reaches clients through `swing(hand, true)`'s animate packet; the decoy's
  client tick calls `updateSwingTime`. Mirage copies get the same, for free.
- **Your copies are yours, like pets.** `ShapeDecoy` is an `OwnableEntity` (`getOwner` keeps the maker's body, for
  game-test and fake players that are in no player list), so `StyleOps.isFoe`, `ExpansionSkills.hostile` and every
  other "spare your own pets" check spare them too; `StyleOps.friends` leaves them out (shells, not friends to heal).
- **Fight enemies, not everything.** `isFoe` is true for cows and villagers. An illusion only fights an `Enemy`, a mob
  hunting the speedster or a friend, or whoever struck or was struck by the speedster in the last ten seconds.
- **Anger without stealing the kill.** The blow is `hit` (the speedster's, so loot and XP are theirs), then
  `mark.setLastHurtByMob(illusion)` so `HurtByTargetGoal` turns on the illusion and not the speedster, then
  `setTarget` plus the brain's `ATTACK_TARGET` (as Many Faces does).
- **Time a copy by the run's clock, never the decoy's `tickCount`.** The first dodge window read the decoy's
  `tickCount`, which did not advance in the game-test world, so every second blow was ignored.
- **Afterimages of a copy are the copy.** `client/effects/SpeedIllusions` keeps each speedster copy's stand-in pose
  current, strings real afterimages along every stride faster than 0.8 blocks a tick (`SpeedAfterimages.trail`), and
  makes illusions (and the speedster before the split) vibrate: two faint copies a hand's width to either side,
  flipping side every tick (`SpeedAfterimages.blur`, three ticks' life). Nothing in the kit draws a stand-in that isn't the player.
- **`ShapeDecoy`'s tracker interval is 2** (it was 5, which made a copy running two blocks a tick jump ten at a time).

## Three actives in place of three passives (December 2026)

Three tree actives, each its own class in `speed/`, routed by `speed/SpeedActives`. Long Perception is the Rank III reward of Perception
(the recipe is [1.0-powers.md](../1.0-powers.md), "More actives"). `SpeedService.forget` and `interrupt` call `SpeedActives.forget`.

- **`speed/SpecialDelivery`** (Courier): a swept dash to just behind the foe, then both bodies are swept forward with
  the same offset in quarter-block steps (Slipstream Rescue's carry, but for a foe) before either moves. The foe's next
  step colliding with blocks (`level.noCollision`, not `safe`, so lava or an unloaded chunk ends the run without a
  slam) is the wall. The runner moves with `SpeedService.move`; the foe with `SpecialDelivery.place` (teleport, a
  `ClientboundTeleportEntityPacket` for mobs, `SnapBodyPayload`), so no motion payload is needed. A boss, a rider, a
  mount or a body held in stopped time is not carried and takes only the drop's blow. Drawing: `Piece.SPEED_DELIVERY`.
- **`speed/DelayedReaction`** (Momentum Fighter): the speedster never moves (the path to beside the foe is checked
  with `swept`, then only a `SPEED_ZIP` there and back is drawn). Strikes are counted per foe in a run that lands on the
  server tick, `LAND` ticks after the first or `SETTLE` after the third; one hit per foe of `damage × marks`, each
  re-checked with `ExpansionSkills.hostile` at the landing. A follow-up press with nothing in aim is swallowed (with an
  action-bar note), so it neither casts anew nor lands the run early. A new cast lands a waiting run first.
  Drawing: `SPEED_TAG` (one per strike, bound to the foe) and `SPEED_TAG_LAND`, which supersedes the marks.
- **`speed/CloseCall`** (Perception): one watch per speedster over a friend (`ExpansionSkills.friendly`, never an armor
  stand) or themselves, for `TICKS`. The save is a `LivingIncomingDamageEvent` handler at **LOW** priority, so a
  shield that already cancelled the blow (a force field, stopped time storing it) doesn't spend the watch. A blow needs
  an entity behind it or to be a blast; a hit inside the hurt cooldown is ignored too (`LivingIncomingDamageEvent` fires
  before vanilla's i-frame check, so without that the watch would be spent on a blow that would have missed anyway).
  The ward is moved to whichever side leaves the threat farther (`getSourcePosition`), or back. Drawing: `SPEED_WATCH`
  re-sent each second (the newer replaces the older through `SetPieceClient.superseded`; only the first sending fades
  in, so the re-sends don't flicker) and `SPEED_CLOSE_CALL`.

Reusable lessons:

- **Air is torn, never a hoop.** `TowArt.torn(c, at, axis, r, width, colour, alpha, seed)` takes nearly the same arguments as `Canvas.ring` and draws
  crescents that taper at both ends and lean on along the way it was going. Every strike and landing of Superspeed's uses it, and Flight's
  blow and landing. Keep `ring` for a dial (Close Call) or a mark that shows a reach.
- **Reaches written on a card use `Targeting.livingEntityInRange`.** `livingEntityInSight` doubles its base range
  (`AbilityRanges.ranged`), so a card that says "up to 12 blocks" must not use it with 12.
- **A shorter-than-eye target needs a look down in tests.** A cow (1.4 tall) is under a level gaze from 1.62: tests
  aiming at one set a pitch of 15.
- **A passive the cast doesn't renew needs its own check of the dampener.** Close Call's save happens long after the
  cast that `AbilityUseService` checked, so it asks `Dampening.dampened(owner)` itself.
- **Moving a rank reward's text out of the tree loses its configured values.** `configured-text.py` reads only branch
  and style nodes, so a `fill("<perk id>", ...)` in `ConfiguredText` fails the checks once the perk is in `rank_perks`.
  Long Perception's wording dropped its two numbers ("a third less stamina a second") and its fill went.
- Tests: `SpeedActivesGameTests` (the wall slam uses the arena's barrier, ten blocks ahead; the boss is a no-AI
  Warden). `PerceptionHeldGameTests` earns Long Perception by setting Perception's uses to `AbilityRanks.RANK_THREE`.
