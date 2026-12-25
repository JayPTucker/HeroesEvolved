# Ultimates (the class abilities, called Supers in game)

Every class ability is an **Ultimate**: 60 of them, three per power (Offense, Defense, Support). Players know them
as **Supers** (December 2026). The player doc is [docs/classes.md](../classes.md). They replaced the old class casts
(`StyleCasts`, the `StyleRuntime` wards and zones, `ElementArt`/`MotionArt`/`MindArt`) in November 2026; the node and
action IDs were kept, only names and descriptions changed.

## The Super meter, key and ranks (December 2026)

The user asked for the class to decide the power's strongest move and for that move to be earned by playing the class,
not waited out. Classes are now free, the Super has its own key and a meter instead of stamina and a cooldown, and it
grows with the power.

- **The ladder: Core < skills < Signature < Super.** `tools/balance.py`'s `ladder()` fails the build if any skill or
  Signature out-damages the Offense Super's worth. Class nodes are written with energy, cooldown and cost 0; their
  damage is reviewed against `SUPER_WORTH` (Offense 88, Defense 74, Support 79: what the old stamina plus its wait were
  worth), so every Ultimate's numbers stayed as they were.
- **One meter, one place: `combat/SuperMeter`.** A float 0 to 100 in the `SUPER_METER` attachment (copied on death).
  `add` is refused with no class or while an Ultimate runs; `set` clamps and syncs. It fills from:
  - **Offense:** damage the player deals (`LivingDamageEvent.Post`, `DEALT_OFFENSE` a point; other roles `DEALT`).
  - **Defense:** blows taken or blocked (`LivingIncomingDamageEvent` at `LOWEST` with `receiveCanceled`, so a shield
    or a dodge still counts; `TAKEN_DEFENSE`, others `TAKEN`).
  - **Support:** healing a hurt friend (`healed`) and standing within `NEAR` of a friend a foe strikes (`guarded`).
  - **Everyone:** `TRICKLE` a second, from the server tick.
  - **Only foes pay.** `SuperMeter.foe` is the one question (not self, not an armour stand, not an ally unless
    sparring; a monster, a player, a boss, a gifted renegade or a mob hunting the player), and a foe pays at most its
    own max health in total (`PAID` in its persistent data), so a regenerating dummy can't be farmed.
- **A boss is never held, except Sylar** (December 24, 2026). `Run.hold` calls `OwnClock.pin` for him: he and his whole fight
  stop for `PIN` ticks, and not again for `PIN_AGAIN`. A Super that should have him longer calls `OwnClock.superHold` and
  lets go with `superLet`.
- **Cast with the Super key, never keys 1 to 8.** `ModKeyMappings.SUPER` (Y) sends `ActionInputPayload`
  with key `Loadout.SUPER` (9); `Loadout.onKey` returns `Loadout.superAction`. `Loadout.available`/`resolve` exclude
  class nodes, and `SkillCatalog.withoutSupersOnKeys` strips them from old saves' keys in
  `SkillTreeService.build`. `StyleSkills` gates the action with `SuperMeter.ready` (which explains the charge and how
  to fill it) and calls `SuperMeter.spend` only after `Ultimates.cast` succeeds, so a refused Offense keeps its meter.
- **Super Levels grow the Super without new numbers (1.2, December 2026).** The user found that nothing opened past
  Level 15 and wanted the Ultimate locked to 15 and levelled like other abilities. `SuperMeter.UNLOCK` is 15 (it was
  6). `SuperMeter.rank(player)` (the name kept from the old three ranks) is the **Super Level**, 0 to `TOP` (5):
  `rank(powerLevel, casts)` takes the highest level whose `LEVEL_POWER` (15, 16, 17, 18, 20) and `LEVEL_CASTS` (0, 3,
  8, 15, 25) are both met. Casts are that Ultimate's own uses (`SuperMeter.casts` reads `POWER_JOURNEY` by the chosen
  class node's id, which `AbilityUseService` already counts through `AbilityRanks.used`), so each class's Super
  levels separately and pre-1.2 casts count. Level 0: the meter doesn't fill, the HUD shows no gauge, `ready`
  explains when it opens, and the Build page shows the Super as ??? (the class and its perk are chosen at Level 1).
  `Ultimates.cast` stores the level on the `Run`; `Ultimates.acting(run, ...)` wraps `open` and every `beat`, so
  `Ultimates.boost()` (1, 1.1, 1.2, 1.3, 1.5) is known while the run deals damage or heals. `Ultimates.incoming`
  scales the acting run's blows by `boost` and a Defense caster's incoming blows by `SuperMeter.guard` (1, .95, .9,
  .85, .75); `StyleOps.heal` multiplies by `boost`; `SuperMeter.add` multiplies by `fill` (1 to 1.4); at `TOP`
  `spend` leaves `KEPT` (25). Radius and length never scale: each Ultimate's drawing is timed to its own constants. A
  new Ultimate gets its level for free if its damage goes through the run's helpers and its healing through
  `StyleOps.heal`. `SuperMeter.sync` announces a rise in chat (only for the same Ultimate, never on joining), and
  `AbilityRanks.used` no longer announces ability Rank II/III for a class node (it meant nothing to a Super).
- **Free classes.** `SkillTreeService.chooseStyle` charges nothing (an old save's points come back), keeps the
  ten-seconds-out-of-combat switch rule, never touches keys, and `respecialize` keeps the class.
- **A class comes first (December 2026).** Classes open when the power wakes (`balance.py` sets every class node's
  level to 1) and `SkillTreeService.purchase` refuses any skill until one is chosen. `SkillCatalog.classChosen` is the
  one question; the Build page asks it too (a skill's button reads CLASS FIRST). The perk works at once; only the
  Super waits for Level 15. Game tests that buy skills call `ClassTestSupport.chooseClass` first, which picks Support:
  its perk acts only on and near allies, so a lone test player's damage numbers don't move.
- **The client:** `SuperMeterPayload` (charge, role, action, rank, casts, running) is sent by `SuperMeter.sync` only when what
  the player would see changes; `network/ClientSuper` eases it. `gui/SuperGauge` draws the HUD gauge after the ability
  tiles (`AbilitySlotHudOverlay`) and the small eclipse in the Build page's class header
  (`PowersScreen.renderClassHeader`): the title's corona texture around a black square, the rim lit clockwise from the
  class's corner (Offense top right, Defense bottom right, Support bottom left), flaring in the role colour when full.

## How one is built

- **The engine is `combat/Ultimates`.** A class node's `mechanic` routes through `UltimateTable.build()` to an
  `Ultimate(kind, factory, reach)`. `StyleSkills` asks `Ultimates.canUse` and calls `Ultimates.cast`. A run is a
  `Ultimates.Run` (a `Signatures.Run` under the key `"ultimate"`), so it ticks on the server tick with its
  `ServerPlayer` kept and is cancelled on death, logout, a dimension change or dampening by the same code the
  signatures use.
- **One class per power holds all three** (`<Power>Ultimates`: `SpeedUltimates`, `PyroUltimates`, ...) next to the
  power's other code. Each run keeps its beats as public constants (`GRAB`, `IMPACT`, `TICKS`) and its geometry as
  static methods (`AroundTheWorld.height(t)`, `GrandDesign.part(i)`), which the power's own art class reads. The server
  and the drawing share their numbers.
- **Its art is in the power's own art class** (`<Power>Art`, cases in `PieceArt`), in that power's palette, on pieces
  named `<POWER>_ULT_*`. A piece longer than a second is re-sent once a second with the second in its seed (`-1`, or a
  top byte of `0xFF` for earth pieces, marks the end burst), and the tail fades with
  `Math.clamp((ticks - t) / 2 + .3, 0, 1)`, so a late joiner or a dropped packet catches up. Shared shapes are in
  `client/effects/setpiece/UltArt`.
- **Offense is a cinematic on a held foe.** `Ultimates.pick` takes the foe under the crosshair within the Ultimate's
  reach (else the nearest in a 40-degree cone, in clear sight); with none, the cast is refused and costs nothing. The
  foe is held: AI off, the `heroesevolved_ultimate_held` mark set (a mob loaded with the mark and no run holding it gets
  its mind back in `Ultimates.joined`), placed each tick with `place`/`lift`/`slam`, and let go with `release`. The
  caster is immune to the held foe and takes half from everyone else while it plays. Move the caster with
  `glide`/`still`/`hover`/`blink` (swept through `SpeedService`, so never into a wall) and hide bodies with
  `hide`/`hideFoe` (`BodyCopies`' `ULT_HIDE`).
- **The camera is keyframed.** `cam().key(tick, f, s, u, lookF, lookS, lookU)` in the run's frame (forward, right, up
  from where it began), `watch`/`follow` to track a body, `until(tick)` to hand back. `cinema(cam)` sends one
  `UltimateCameraPayload`; `client/UltimateCamera` eases between keys, keeps the eye out of blocks, draws the
  letterbox bars and holds the player's input; `TempestCamera` asks it after a combo and before a tornado. Defense and Support open
  with `heroShot(ticks, height)` and then play live. The client setting `ultimateCamera` turns it off. Scenes
  outside an Ultimate fly it with `Cam.of(origin, facing)` and `send(player, length)` (Superspeed's awakening,
  [awakenings.md](awakenings.md)); a path sent while another plays takes over with the bars kept shut.
- **Defense and Support act through hooks:** `incoming` (change or cancel a blow on anyone; check the victim is yours),
  `lethal` (the damage that should land instead of a killing blow), and `Deflecting` for shots that never fly as an
  entity: TaCZ rounds ask `Ultimates.deflect(body, bullet)` in `TaczLink`, and the run's `turn(shot)` answers it.
- **Every scripted camera asks `effects/CameraClearance` where it may stand** (Trello, November 2026: shots ended
  up inside walls). A single ray from the subject to the eye let a wall beside the line, a buried look point (a key
  aimed at the feet on a slope) or an eye pressed against a face fill the screen with stone. It lifts a buried look
  point up to three blocks, traces eight rays round the line as vanilla's third-person camera does, then steps the eye
  back until a small box round it is clear. Null means hand the frame to the ordinary view (`UltimateCamera` returns
  null to `TempestCamera`). A followed body that is gone becomes your own body instead of freezing the shot. The
  combo view and the Cyclone and Tempest views use it too; it is common code, so
  `CameraClearanceGameTests` checks it on the server.
- **Never place blocks.** Rock, ice, walls and cages are drawn; the server only hurts, moves and protects.
- **Sound:** a press of a class node makes no cue (`PowerSounds.press` returns null for a style node); the run's
  `cue()` plays the power's `HEAVY` as it opens (`cue(true)` for a stealthy one, Not Here).

## Numbers

- **No stamina, no cooldown, no points.** `normalize_skills` writes 0 to every class node's energy, cooldown, cost and
  design values; the meter is the price.
- **The damage review prices a full meter by role** (`SUPER_WORTH`: Offense 88, Defense 74, Support 79, the old
  stamina plus 0.2 a second of the old wait), and an Offense Ultimate's hold is its control (its length in seconds).
  That puts the held foe's damage at about 20 to 25 at Rank I, with a 4 to 9 splash on anyone near the finish (counted
  as two bystanders at 40%). Six were raised to reach it (Grand Design, Glacier Fall, Stratosphere, Everything at Once,
  Mindbreak, Ten Past Ten). Defense and Support are utility reviews; their retaliation and end bursts are conditional
  riders. Super Levels II to V multiply on top (above), outside the table.

## Checking one

- **Game tests:** `skills/ClassAbilityGameTests` (every power has Offense, Defense and Support Ultimates, free, with no
  stamina or cooldown, one class at a time, only on the Super key, old saves cleaned, the perks),
  `combat/SuperMeterGameTests` (the key waits on a full meter and empties it, each role's filling, the per-foe cap,
  ranks, clamping) and `combat/UltimateGameTests`, a `@GameTestGenerator` with one
  batch per Ultimate (their blasts reach the arena next door). Offense: takes the foe in front, holds it, lands 10 or
  more, gives the mind back, leaves the caster out of walls and near where they began. Defense: softens a 6-point blow,
  or survives a killing blow (`LETHAL`), or stops a shot (`SHOTS`), or loses a hunter (`LOST`). Support: leaves a hurt
  caster better off. Each is then stopped early with `Ultimates.stop` and checked clean.
- **Photographs:** `./gradlew runClient --init-script tools/ultimate-preview.init.gradle` (`-Ponly=sunfall,phase_blur`
  or a power's id) stages each one with a pillager, a vindicator and a tamed wolf, photographs it through its own
  camera and from the side, and prints `ULTIMATE PASS/FAIL` lines into `build/ultimate-preview/`.
- **Admin:** `/heroesevolved ultimate cast <player> <mechanic>` (leaves the meter alone), `stop <player>`, `reset
  <player>` (fills the meter) and `list`; `/heroesevolved super fill|empty [player]` and `super set <percent>
  [player]`, `super casts <count> [player]` (sets the chosen Super's casts, so its Super Level) (`UltimateCommands`);
  and the console's "Class Supers" row (cast, fill, empty; cancel stops; its status shows the Super Level and
  what the next needs).
- **Photographs:** the HUD gauge filling, flaring, full, at GUI scale 3 and cast with the real key:
  `tools/stamina-preview.init.gradle` (`super-gauge-*.png`). The Build page: `tools/skill-ui-preview.init.gradle`
  (`theme-<power>-build*.png`, `-full*`, `-noclass`, `-class`).

## Reusable patterns

- **An Offense Super with another target is another `Run`, chosen before the foe.** A meteor in sight takes the
  Super's meteor version (`meteor/MeteorStrikes.make`, a `MeteorStrike` run) in `Ultimates.cast`, and `canUse` accepts
  one with no foe near. Its blow lands on the tick a shared timeline gives (`MeteorGeometry.strike`), which the
  drawing (`MeteorStrikeArt`) reads too. A new Offense Super needs a row in `MeteorStrikes` or a reason in
  `theAnswersRunOnNumbersBothSidesRead` why it has none ([village-events.md](village-events.md), Starfall).
- **The first lap ring read as a thin white line.** Around the World's lap is drawn 58 blocks out; at that distance a
  ribbon needs to be wide and lit along its whole length, and the night tint must be strong enough to make it read.
  Draw far shapes at the size they will be seen at, and photograph them from the Ultimate's own camera.
- **A helper named like a base-class method calls the wrong one.** `KineticUltimates.held()` hid `Run.held()`; it is
  `caught()` now. Check `Run`'s helper names before naming your own.
- **A piece enum entry is an ordinal on the wire.** Adding or removing `Piece` entries changes the protocol: bump it in
  `ModPayloads`.
- **`heroShot` makes a run cinematic for its whole length,** so a Defense or Support run that opens with one already
  halves every blow on its caster (`Ultimates.incoming`). Don't halve again in the run's own `incoming`: Between
  Heartbeats' first draft did, and blows landed at a quarter.
- **A held foe is sent to clients every tick** (`Run.pin` sets `hasImpulse`; a mob's own interval is every third
  tick), and each client still draws it about three ticks behind. An Ultimate that throws a foe fast and moves the
  caster with it (Stratosphere, [powers/flight.md](powers/flight.md)) offsets the caster's path and its effects by
  that lag.
- **A long, fast glide needs steering, not just feed-forward.** `glide` sends a velocity and corrects an eighth of a
  block a tick; a skipped server tick loses a step for good, which is nothing on a 10-block dash and 15 blocks on a
  150-block climb. Copy `Stratosphere.steer`: measure the caster against the path a round trip back and take a third
  of the gap a tick.
- **A run can drive bodies of its own.** Between Heartbeats keeps three `ShapeDecoy` illusions and moves, aims and
  times them from `beat` (see [powers/superspeed.md](powers/superspeed.md)); its `tidy` removes them on any ending, and
  anything angry at one forgets it as it goes. A Defense whose promise is "they hunt something else" is listed in
  `UltimateGameTests.LOST`.
- **A test that checks an exact blow or heal must use the run's level (December 2026).** Test players are usually
  tier 5 (Power Level 15), Super Level I since 1.2 (it was Rank II: Between Heartbeats' "a 6-point blow lands as 3"
  took 2.7 once ranks came in). Multiply by `SuperMeter.guard(run.rank)` for blows on a Defense caster and
  `SuperMeter.boost(run.rank)` for the run's own damage and healing, so a test still holds if the fixture's level or
  casts change. A test of the Super below its unlock sets Power Level 14 (`SuperMeterGameTests`).
