# Flight: notes for agents

Skyburst, Tempest, Skyhook, the innate Barrel Roll and five purchasable active skills (`flight/`, art in `client/effects/setpiece/FlightArt`). Many patterns here (dashes faster than 3.9 blocks a tick, swept moves, the shared tornado, phase flags, carrying) are used by other powers. What the player sees: [flight.md](../../flight.md), [carrying.md](../../carrying.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## How her body moves (December 2026, on the shared rig)

- **Since December 3, 2026 every move she makes is her own gesture.** The eight call sites that borrowed shared poses
  became four kinds of move: `FLIGHT_LAND` (Dive Bomb's impact and Skyburst's ground blast: hips take the drop, one
  hand slapped to the ground, then up), `FLIGHT_CALL` (Thermal, Sanctuary, Microburst: a hand on the spot, the other
  raised and brought down on `FlightMotion.CALLED`, which is Microburst's slam), `FLIGHT_LIFT` (Stratosphere's grab,
  Skyhook's spin, Airlift). Stratosphere's punch is
  `FLIGHT_UPPERCUT`, timed to land a tick after it is shown (its launch and its first blow in the sky); its swat in
  the sky is `FLIGHT_CAST`, its crouch before the leap and its landing `FLIGHT_LAND`, its turn over `FLIGHT_ROLL`.
  Her awakening is `FLIGHT_AWAKEN`: crouched to spring with a
  hand on the ground, launched on `FlightMotion.AWAKENED` (the intro's charge), after which the rescue flight's own
  pose takes over.

- **`FlightPoseRenderer` already lays the body along the flight path and banks it;** `flight/FlightMotion` bends it
  inside that, at the waist and neck only, because in the air the legs are the flight's (the rig drops the hips and
  feet off the ground by itself). Skyburst's coil curls tight round the gathering wind, a burst or dive streamlines
  (chest leading, head up), the barrel roll tucks through its middle, a clap opens the chest and curls in as the hands
  meet, and a cast swings the shoulder through with the arm.
- **The first-person clap was backwards:** its hands turned outward as they closed, so the fists moved apart. They now
  start wide and meet in the middle (`first-person-aim.py` caught it).

## Reusable patterns from the Flight rework

Flight's November 2026 rework (Skyburst, Tempest, Skyhook and the six optional skills) solved problems other
abilities will meet. Reuse these instead of starting again. What the player sees is described in
[docs/flight.md](../../../docs/flight.md) and [docs/carrying.md](../../../docs/carrying.md).

### Moving a player fast

- **Server-driven dashes faster than 3.9 blocks a tick need their own motion packet.** Vanilla's
  `ClientboundSetEntityMotionPacket` clamps each component to about 3.9 blocks a tick.
  - Skyburst peaks at 10 blocks a tick, so it sends `network/SkyburstMotionPayload` (full-precision doubles)
    to the dashing player every tick.
  - Cruise uses the same payload whenever any axis passes `FlightService.MOTION_PACKET_LIMIT` (3.85), so a server
    that raises `flightCruiseSpeed` is never clamped by the vanilla packet (`setPlayerVelocity`).
  - The dash itself is a `Skyburst(direction, peak, ticks)` record in `FlightDynamicsService`, applied each
    tick by `applySkyburst`. Speed eases from the peak to an exit speed (`peak + (exit − peak) · age²`), so it
    hands back into cruise without a jolt.
- **Every fast move is swept.** Pass each tick's displacement through `SpeedService.swept(entity, displacement,
  clearance)`. It checks the whole body's path in quarter-block steps.
  - The optional `clearance` predicate adds checks of its own: Skyburst passes
    `EntityCarryService.canTravelTo`, so an overhead load must fit too.
  - If the swept move comes back near zero, the dash has hit something: end it there (`applySkyburst` returns
    false and zeroes the push).
- **A held move's cooldown counts from the end of what it does.** Skyburst's cooldown started at the press
  (`AbilityUseService` starts every cooldown there) and was shorter than a full hold and the thrust together, so a
  flier pressed again mid-dash and chained dash into dash with no wait at all (Trello, December 2026). Now
  `FlightDynamicsService` reads the press's cooldown back on the first charging tick (`noteWait`, before a long hold
  can let it lapse), stretches it over the whole dash on release (`holdWait`, so the key is refused and shows cooling
  down while it flies), and restarts it wherever the dash really ends (`recharge`: run out, stopped by a wall or the
  ground, taken over, or flight ended). It never lengthens what is left, so a reward that readies it (Downburst) or
  Borrowed Hours still counts. Copy this for any charge-and-release move whose effect outlasts its cooldown.
- **Predict a takeoff the client asked for.** A flight session ends when the player touches down once it has been
  airborne (`FlightService`, `hasBeenAirborne`), and vanilla turns `flying` off on the ground too. The double tap is
  sent mid-jump, so over a slow connection (120 ms each way, a hosted world through a relay) the player had landed
  before the server's answer came back: the server saw them airborne, then grounded, and ended the flight it had just
  started, and the double tap never took off (Trello, December 2026). `ClientKeyEvents.predictTakeoff` sets
  `flying` on the client at the second tap and stops the fall, so the player hangs where the server will start the
  flight; `holdTakeoff` waits ten ticks plus twice the connection's latency for `ClientFlightVisualState` to say the
  flight started, and lets go if it didn't (no stamina, a dampener). The hold stops at three seconds: a dedicated
  server without `allow-flight` kicks a player who floats 80 ticks without permission. Any move that must start in the air and is asked
  for by a key should hold the player up the same way, not trust the round trip.
- **Fast orbits follow an ideal point.** Tempest's flyer circles at the configured turn rate (never over 3.6 blocks
  a tick). Aiming straight at a
  target from the position the client reported a tick ago oscillates and flings the player off.
  - Instead, an ideal point runs round the circle. The velocity is that point's step forward plus a gentle
    correction toward it (×0.3, capped at 1.2 blocks), and the result is swept.
  - While the flyer is still far above or below the orbit height, a separate approach phase moves them
    vertically first (`ascent × 0.35`, clamped to −3…1.4), also swept.
- **Steering that tightens as you turn.** Cruise lerps velocity toward the look direction with a factor that
  grows when you aim away from your current path (`0.20 + 0.16 × (1 − alignment)`). It turns crisply without
  snapping. Letting go of Forward cuts velocity to 45% at once, a brake toward hover.
- **Keep state through a maneuver.** `startFlightSession(player, ticks, preserveCruise)` keeps the wheel speed
  and flight state when a maneuver restarts the session, so the player resumes cruising at their speed.
  Maneuvers check each other's flags (`isCharging`, `isBursting`, `isDiving`, `isRolling`, `isChanneling`) so
  one never overwrites another.
- **Client-owned nudges stay on the client.** When something should shift a player without interrupting their
  own momentum (the speedster's ledge drop in `client/SpeedLedge`), do it on their client. A server teleport
  or a vanilla motion packet replaces the client's velocity outright.

### Barrel Roll is an innate node

- **An innate node** (`"innate": true` in `skill_trees.json`, `SkillCatalog.Node.innate`) is a tree node every holder of
  the power has for free, fired by its own input. `flight_1_1` keeps its id, row, cost, cooldown and balance entry, so
  the tree stays eighteen nodes with six actions, and Vector Control's parent still exists.
  - `SkillTreeService.has` answers true for it. `purchase`, `Loadout.available` and `Loadout.resolve` refuse it, so it
    can't be bought, bound or cast from a forged cast-by-name packet. A child's parent check goes through
    `SkillCatalog.satisfied`, which looks past an innate parent to the node above it (Vector Control still needs Ram Air).
  - **Old saves heal in `SkillTreeService.build`** through `SkillCatalog.withoutInnate`: the purchase comes off (refunding
    its points), and keys go back to their default or empty if that default moved (`Loadout.without`).
  - `balance.py` sets an innate node's unlock level to 1. It is still `active` there, so its cost stays in the table.
- **The input** is `client/FlightRollClient`, on the shared `client/KeyChord`: the Movement key
  (`ModKeyMappings.MOVEMENT`, Left Alt) held with `keyLeft`, `keyRight` or `keyDown`, so rebinding works, and it sends
  only `FlightRollPayload(side)`. Double and triple taps (until December 2026) went off while players strafed. While
  the ROLL ring shows (`status() != null`), `FightingStyleClient` stands down so one chord never rolls and dodges.
- **`FlightSkillService.requestRoll` decides.** It pays through `AbilityUseService.activateInnate`, so stamina, cooldown,
  ranks, sounds and suppression match any other action. It checks `canUse` and the cooldown first and returns quietly,
  because a press while steering is common and a "still recovering" message on it would be a nag.
- **The HUD ring.** An innate node has no key tile, so `LoadoutPayload.innate` carries its live cost and cooldown
  (`PlayerPowerSyncService.innate`), and `FlightRollClient.gauges` adds a ROLL ring. `status()` checks in the server's
  order so OK means Movement + a direction would roll. Any later innate node gets the payload entry for free.
- **A borrower rolls too** (the user's report, December 2026: an empath's roll did nothing). Three places each asked only
  the owner: the client's `airborne` (owns Flight), `FlightSkillService.eligible`, and `activateInnate`, which looked for
  the node under the *assigned* power. Now `MimicryService.hasInnate` answers for an empath's or absorber's channeled
  power, `MimicryService.innate` wraps the action like an Echo, and `PlayerPowerSyncService.innate` sends it. **The client
  gate is simply "was I sent the entry",** so the server alone decides. `activateInnate` also releases the action at
  once: no key is held, and a borrowed press left down refuses the next one. `eligible` had refused every learned Flight
  skill of a copied set as well.
- The roll needs a live flight session. The old key-bound version started one if you were merely airborne; on a movement
  key that would turn a jump plus a strafe into a takeoff.

- **Dodges are cheap and uncapped** (Trello, November 2026). Barrel Roll costs 4 with no cooldown (`SKILL_FIXED`
  in `balance.py`, which prices nodes outside the skill bands). Only a roll under way blocks the next one. Its twin
  the backflip is the same innate action with `side` 0 (`FlightRollPayload(0)` from Movement + Back on
  `KeyChord`), so cost, evasion and refusals are shared. `tickRoll` loops it back and over (`forward·−.9 + up·.9·cos`),
  ending at the start height. The pose turns the frame's pitch −360° (the telemetry's `FLIP` bit) instead of rolling
  about the body.
- **Flying costs the table's drain** (`FlightService.drainPerSecond`). Forward flight pays `flight_toggle`'s drain
  from `power_balance.json` (4/s); hovering a share set by the two config values. It was 9/4 straight from config,
  which recovery couldn't keep up with. A Level 1 flyer now has the first cruise speed (`FlightSpeedControl`), and
  the low steps were raised.
- **The sound barrier is a crossing, not a state, and the server alone decides it.** `SoundBarrier.check` runs on
  each tick's real displacement (the `Rushed` record that also blows out fire). Past `BARRIER` (2.3) it booms once,
  sends the `FLIGHT_BARRIER` set piece and shatters glass through `Elements.shatterGlass` (the shared "a shock
  shatters glass" helper: tags, nearest first, `canEdit` only at the real break). The client draws only that piece;
  it never decides a boom of its own.
  - **Scrolling at the top boomed over and over** (December 2026, the user's report), for two reasons. A one-tick
    dip under the old 1.5 re-arm line (the wheel stepping 3 → 2 → 3, or the flyer's packets bunching into 0/6/0
    ticks) re-armed it, and `triggerFlightBoostSonicBoom` blew a second, separate explosion each time cruise
    restarted. The fix is hysteresis: the speed is a `WINDOW` (3-tick) average, it re-arms only after `REARM_TICKS`
    (20) ticks in a row under `REARM` (1.0, below the slowest cruise), and booms are at least `COOLDOWN` (100) ticks
    apart. A crossing inside the cooldown is spent quietly, so it doesn't boom the moment the cooldown ends. The cruise
    explosion is gone (it hurt foes; the documented boom hurts no one).
  - Skyburst's release `claim`s the crossing (its own boom), so the cruise it hands into is already past it.
  - A barrel roll (and the second after it) and any running Ultimate count as already past it, so they never boom: a
    roll flies at up to 2.7 blocks a tick and set off a boom every time (December 2026), and Stratosphere plays its own
    booms where it means them.
  - `FlightSkillGameTests.scrollingTheSpeedAtTheTopBreaksTheBarrierOnce` replays the abuse (spins past the top, ±1
    every tick, down to a hover and back, bunched packets) and asserts exactly one boom. In a game test, call
    `FlightService.tick` from `h.runAfterDelay` once per tick: the barrier is checked only when the last rushed tick
    was the previous game tick. In a preview, a player teleported up from the ground still reports `onGround()` until its next
    move, and `FlightService.changeSpeed` refuses the wheel on the ground: call `setOnGround(false)` after the teleport
    (`FlightSpeedPreview.fly`); the flight the toggle starts there also counts as landed.
- **Stratosphere takes the fight above the clouds and back down** (December 2026, from the user's reference video
  of a fighting game's super move: punch, launch, chase into the sky, blows up there, a drive back into the ground).
  It replaced November's launch-and-wait, where the flyer stayed below; this is the user's later call.
  `FlightUltimates.Stratosphere.foe(t, height, base, facing)` is the foe's path by tick (knocked back, lifted, thrown
  to `apex`, a hang, two throws by the blows in the sky, carried as the flyer turns over, driven down faster and
  faster), read by the server (`place`) and by `FlightArt.sky`, so every boom bursts where the foe is. The flyer's
  path (`flyer(t)`) is the server's alone; the art reads the flyer's drawn body. Height: above the clouds from the
  surface (`ABOVE_CLOUDS` 214, clamped to `SKY` 48 to `MAX_HEIGHT` 150), `SKY` outside the Overworld, and only what
  fits under a roof. `UltimateGameTests.stratosphereTakesTheFightIntoTheSkyAndBackDown` checks the heights, the
  chase and the landing.
  - **The flyer is drawn in full flight for the fast stretches** (dash, climb, chases, dive) by a `flown` flag the run
    syncs (`FlightVisualSyncService` asks `Stratosphere.flown()`), and upright for the blows, so the gestures read.
  - **Turn the flyer mid-run with a rotation-only teleport** (`look`: the position flags relative, zero deltas).
    `PowerCombos.face` sends an absolute teleport, which snaps a fast-moving client back to the server's last position.
  - **A thrown foe is drawn behind the server.** A mob's position went out every third tick and each client eases
    toward it, so at 8 blocks a tick the body was drawn tens of blocks behind. `Ultimates.Run.pin` now sets
    `hasImpulse` so a held foe is sent every tick, and the remaining lag (`Stratosphere.LAG`, 3 ticks, measured with
    `-Ptrace`) is allowed for: the flyer rides the dive that far behind the foe's path (less half a tick, which its
    own client runs behind what it is sent), and the crater, its sound and damage come at `IMPACT` (`SLAM + LAG`).
    The dive is filmed riding down above the flyer and cut to the ground only for its last three ticks: watched from
    the ground the whole way, both bodies were specks against the sky.
  - **A long glide loses the steps its client never gets.** The client moves by the velocity it is sent; when the
    server hitched (two ticks at once as the climb began), only the last payload counted and the flyer climbed 15
    blocks short of the foe for the rest of the fight. `PowerCombos.glide`'s own correction (an eighth of a block a tick)
    can't win that back at climbing speed, so `Stratosphere.steer` takes back a third of the gap each tick (at most 4
    blocks), measured against where the path was a round trip ago (`connection.latency()`), so ping alone is never
    read as falling behind. It runs on a few ticks past the landing (`SETTLED`) before `still()` and letting go.
  - Gaps between glides need a `still()`, or the last glide's velocity keeps drifting the flyer under `hover`.

### Choosing targets

- **One friend/foe rule for a whole power.** `FlightSkillService.isFriend(player, target)` covers yourself,
  allies and your own tamed pets. `hostile(player, target)` is everything else that is alive, not a spectator,
  not being carried, not a temporal echo, and a player only where PvP is allowed. Skyhook, Tempest, Meteor
  Drop and the skills all use these two, so a rule changes in one place.
- **Respect cover.** `TornadoWind.exposed(owner, center, target)` raycasts from the effect to the target.
  Tempest's wind (`TornadoWind.blowTempest`) only grabs targets that are hostile and exposed.
- **Give a warning before the pull, and earn the storm.** A Tempest that stood up the moment it was cast, before
  the flyer had made a single lap, read as unearned. Now the flyer gathers for a second, then laps a tight circle
  (`orbitRadius`: at most `TEMPEST_TIGHT_ORBIT` 4.5, never inside the funnel's wall at its height) for
  `TEMPEST_FORM_TICKS` (three seconds, about three and a half laps) before `form` stands the funnel. Until then it pulls
  nothing, is not steered and its five seconds have not begun, and the payload's `tornadoAge` stays -1 while
  `forming` counts the laps. A lap whose swept move comes up short (anything in the way) calls `breakUp`: the
  Tempest ends with an action-bar line saying why. Use the same shape for anything a player builds up by moving:
  time it on the server, send the progress, and let an obstacle undo it.

- **One pressure wave for every landing.** `flight/PressureWave.blast` is Meteor Drop's landing and a Skyburst
  driven into the ground (Trello, November 2026). It decides who is hit (`hostile`, in the flyer's sight), throws them
  out and up, draws `FLIGHT_IMPACT` on the struck face and throws chips of that block. A new flyer's impact calls
  it; it should not copy it.
  - Skyburst's blast fires in `applySkyburst`'s stop branch (the swept move came back empty). It needs three things:
    the dash heading down (`direction.y < -.2`), going at least `GROUND_BLAST_MIN_SPEED`, and ground under the feet
    (the box moved down 0.3 collides). So walls and ceilings never set it off.
  - Meteor Drop is kept stronger by its numbers: `DiveBombService.impactRadius/impactDamage` against
    `FlightDynamicsService.groundBlastRadius/groundBlastDamage`. The test
    `aSkyburstIntoTheGroundBlastsFoesBackButMeteorDropHitsHarder` checks the weakest drop against the fastest dash.
  - The dash's blast hurts with `explosion(player, player)`, not `playerAttack`, so it never counts as a punch for
    another power's passive ([regeneration.md](regeneration.md)).
  - It is not priced in `balance.py` because it ends the dash. Meteor Drop's `dmg` went to 8 with its buff.

- **Skyhook lifts a foe on a schedule both sides share** (Trello, November 2026: "take mobs very high, fast, spin,
  throw them a random way; the height should kill most mobs"). `flight/SkyhookLift` holds the climb and the spin;
  its numbers live in `FlightVisualGeometry` (`SKYHOOK_LIFT_HEIGHT`, `SKYHOOK_SPIN_TICKS`, `SKYHOOK_DIRECTIONS`,
  `skyhookSpin`), which `FlightPoseRenderer` reads too.
  - The climb is swept like a dash (`canTravelTo` clears an overhead load). It spins early under a ceiling.
  - The server rolls one of 64 throw directions when the spin starts and sends it in the telemetry: the
    `SKYHOOK_SPIN` flag, with the index in the six bits above it. `skyhookSpin` turns the frame's yaw two whole turns
    and on round to that direction, easing in, so the load (which `EntityCarryPoseRenderer` draws through the same
    frame) is on the throw side on the tick the server lets go.
  - Afterwards the spin unwinds to the facing (`animation.spin` eases to 0) rather than snapping.
  - Mobs are moved to that side before they fly; players are left at the seat, since a teleport would cancel the
    motion packet they were just sent.
  - **Ask "is it a foe?" before the catch.** `hostile` is false for anything being carried, so asked after
    `pickUp` it made every Skyhook a friendly carry.
  - The fall credits the flyer (`setLastHurtByPlayer`), so the kill gives experience.
  - The lift yields to any other maneuver (it checks their flags each tick, keeping the load in the arms), and
    `FlightDynamicsService.endBurst` stops a running dash, keeping Momentum, when the lift starts.
  - A test that waits for a thrown mob to land must force-load the chunks round it: the throw carries about 20
    blocks, and outside the test's chunks the mob stops ticking in mid-air
    (`skyhookCarriesAFoeHighSpinsAndThrowsItToItsDeath`).

### The shared tornado

- **One storm for two powers.** Tempest stands the Superspeed tornado on the ground.
  - `speed/TornadoShape` holds the funnel's shape (`radius(h, height, ring)`, `height(age)`, `lift(age)`).
  - `speed/TornadoWind` holds the physics: `blow(...)` for a speedster and `blowTempest(...)` for Flight.
  - The client learns about it from `SpeedCyclonePayload`, whose style (`SPEED` or `FLIGHT`) picks the look.
- **Variants change the look, not the shape.** `SpeedArt` draws both. A Flight storm uses Flight's own
  condensation colours (`TEMPEST_CLOUD`, `TEMPEST_WIND`), has no lightning, and adds `FlightArt.tempest(...)`
  on top. Use this for any vortex, whirlpool, sandstorm or gravity well: add a style, not a second tornado.
- **Grounded effects cast from the air.** Tempest touches down ahead of you however high you fly.
  - `FlightService.ground(level, at, up, down)` finds the first open cell above a solid block or water. On
    cast it searches all the way down to the world's floor; each tick after that it re-finds the ground within
    a few blocks while you steer it with your look.
  - It is public: wingtip vortices (`CruiseStrikes`) stand on it too.

### Drawing it

- **A forming storm shows its plan.** `FlightArt.forming` draws the funnel's full outline (`plan`) from the first
  lap and lights it ring by ring from the bottom with the server's forming progress, so the player watches the laps
  build it (the Matter Assembly bar: plan, then build). `FlightArt.formed` runs a seam round the foot and fades the
  plan as the real funnel rises inside it. Strands spiral from the flyer down to the ground with their top end on
  the flyer, a strand a lap.
- **One art class, one shape language.** Every Flight set piece is drawn by
  `client/effects/setpiece/FlightArt`. `PieceArt` sends all twelve Flight pieces (`FLIGHT_RELEASE`,
  `FLIGHT_SKYBURST`, `FLIGHT_IMPACT`, `FLIGHT_RESCUE`, `FLIGHT_SHELTER`, `FLIGHT_CURRENT`,
  `FLIGHT_THERMAL_MARK`, `FLIGHT_THERMAL_RISE`, `FLIGHT_INTERCEPT`, `TEMPEST_DRILL`, `GALE_WALL`,
  `FORMATION_FLIGHT`) to one `FlightArt.draw`.
  - They share three primitives: `arc` (a translucent sheet with a turning lip), `crest` (a broken, tapered
    ribbon that ripples along its length) and `spiral`.
  - The palette is condensation, not neon: `SHADOW 535A5A`, `VAPOR D2D4CE`, `CONDENSATION DCDDD5`,
    `CORE F6F4EC`. A new power that wants a coherent look should copy this structure: one art class, a few
    shared primitives, one palette.
- **Stagger the fronts.** Skyburst draws up to three pressure fronts, each 2.5 ticks behind the last. Each opens
  on an ease-out cubic (`1 − (1 − p)³`), so it snaps open then settles, and drifts backward into the wake.
- **Effects that follow a state draw live.** `FlightArt.live()` and `drawLive(c)`, hooked into
  `SetPieceClient`, draw the wind round every flyer who is charging, gathering a Vacuum Clap or diving, with no
  packet per frame. Copy this for anything that lasts as long as a state does.
- **Scale with the particle setting.** `FlightArt.minimal()` / `detail()` read the player's particle option:
  Minimal keeps one front and drops the spirals; All adds mist crests and finer ribbons.
- **Stop fast movers vanishing at the frame edge.** `mixin/FlightRenderBoundsMixin` widens culling for a
  dashing or cruising player (and their cargo) along the last tick's travel. Without it, a 10-blocks-a-tick dash leaves
  the model culled before its drawn position catches up.
- **Face where you're going, not where you're looking.** `FlightVisualGeometry.travel(player)` gives a real
  travel vector for anyone: the velocity on the server and on the flyer's own client, and for anyone else the
  position change since last tick. The pose renderer, vapor trails, banking, the flying arms, Flame Flight
  (`PyroFlightGeometry`) and Hydrokinesis's ride all use it.
- **Another player's `getDeltaMovement()` is stale; never draw from it.** A client holds another player's
  velocity only as the server last broadcast it, which happens on an impulse (a jump, a knockback), while
  `setPlayerVelocity` sends a flight's velocity to the flyer alone. Every real takeoff starts with a jump (the
  double tap), so watchers kept `(0, 0.42, 0)` for the whole flight, and `travel()`, which used to trust any
  velocity over a small threshold, pitched the body straight up: in a hosted world each player saw the other fly
  upright with the head thrown back (Trello, December 2026). Single-player never shows another flyer, and the
  first hosted-world check started its flights mid-air from the server, with no jump, so neither caught it.
  `FlightVisualGeometry.ownsMotion(player)` (the server, or `isLocalPlayer()`) says whose velocity is real; ask it
  before any drawing reads a velocity, for any power. The hosted-world check now flies by the keys.

### Bodies and state

- **Animate from phase flags, not timers sent each tick.** `FlightVisualStatePayload` carries bit flags
  (`TAKEOFF`, `BURST`, `DIVE_RELEASED`, `VACUUM`, `WIDE_VACUUM`, and others). When an animated flag changes,
  `ClientFlightVisualState` stamps the game time, and `phaseAge(id, now, partial)` tells any animation how far
  into its phase it is. One small sync per change drives smooth poses and effects on every client.
- **Give each maneuver its own pose,** in third and first person: `FLIGHT_COIL` (hands draw in while
  charging), `FLIGHT_BRACE` (arms forward for thrust or a plunge), `FLIGHT_ROLL` (tuck through a roll),
  `FLIGHT_CLAP` (hands sweep together) and `FLIGHT_CAST` (one arm sweeps out).
  - Each eases with `smooth(age / n)` or a sine over its length. `FirstPersonArmGeometry.flight(...)` mirrors
    them in first person.
  - Ambient poses read state too: a hover holds the arms apart with a gentle sway and staggered feet; a fast
    flight leads with a fist; banking adds the heading error and locks at −32° while circling a Tempest.
- **Carrying survives packet order.** `CarryAnchorEntity` syncs both endpoint IDs (`CARRIER_ID`, `CARGO_ID`).
  The client re-links the passenger chain once both entities exist, because the passenger packet can arrive
  before either entity has spawned. Seats come from `anchor.seatPosition(carrier)`; fast moves check them with
  `EntityCarryService.canTravelTo`.
  A carried player's own camera is moved each frame to the seat worked out from the carrier's interpolated
  position and facing (`mixin/CarriedCameraMixin`); placed from the passenger's once-a-tick position, it jolted.
  The seat has a fourth hold, `TALONS`, that `CarryGeometry.hold` never picks: the End Dragon's Talon Snatch binds it
  (`CarryAnchorEntity.bind(carrier, held, hold)`) to hang a player under itself, and a `TALONS` seat lives on with any
  living carrier, not only a player. That carry is the Dragon's, not `EntityCarryService`'s (`SealFight.seat`).
  On the client the seat places its rider only on the tick it re-links them (`restoreClientLinks`): placed in the
  seat's own tick every tick, the rider moved before its tick saved where it had been, had no step to draw, and the
  carried camera ran a tick ahead, which the mixin's two-block allowance hid at a flier's pace but not the Dragon's.
- **Carry the load through the same body frame.** Skipping `FlightPoseRenderer` while carrying left the flyer upright
  at every speed. `FlightPoseRenderer.frame` now supplies one cached, eased `BodyPose` per render time to the flyer,
  `EntityCarryPoseRenderer` and `CarriedCameraMixin`. Apply its pitch and bank about the flyer's pivot to the load as
  well as the flyer; do not overwrite the flight body's yaw with the upright carry yaw. Camera offsets rotate the eyes
  before subtracting eye height, so a carried player's view stays with the drawn head. First-person carriers keep the
  low cargo frame. `tools/flight-carry-preview.init.gradle` photographs villagers and pigs accelerating and turning.
- **Claim animal clicks before other mods.** Pickup ran at NORMAL priority, so a mod that takes sneak-clicks on
  animals (Carry On, at HIGH) cancelled them first and nothing could be lifted. `EntityCarryEvents.claimsAnimal` now
  runs at HIGHEST on both `EntityInteract` and `EntityInteractSpecific` (a client whose `interactAt` answered never
  sends the plain use), for an empty hand on an `Animal`, `WaterAnimal` or `AmbientCreature` only. The second packet
  of the same click finds the animal already held and is swallowed. It defers to our own earlier claims (the Last
  Day's city, `TemporalSharing.active`, a missing arm); people and held items keep the NORMAL handler, which our
  scenes and items (prologue, syringes, favours) still pre-empt. Test: `anotherModTakingAnimalClicksCannotStopYouPickingThemUp`.
- **Size is not weight.** `CarryGeometry.liftable` rejects iron golems before checking hold dimensions, including
  Skyhook's larger hold. Keep weight exceptions here so normal pickup and Flight use the same rule.

### Sound and feel

- **A sound with its own range.** `ModSounds.SKYBURST_BOOM` is a fixed-range event (192 blocks), and its
  `attenuation_distance` in `sounds.json` matches. Keep the two equal.
- **Feel it as well as see it.** `CameraShakePayload.sendAround(level, at, 64, strength, ticks)` gives a
  tremor that weakens with distance. Skyburst and impacts scale it with charge and Momentum.
- **The camera for watching a big effect** (`TempestCamera` + `mixin/TornadoCameraMixin`) pulls back for the
  whole of your own run: 2.4 ring radii back and 1.15 up for any speedster ring (vacuum and containment too),
  growing with the funnel's height to 26 back and 12 up for their tornado; 34 back and 15 up for Tempest. Every
  spot is raycast in front of walls. It glides out from wherever your camera was and back home afterwards on a
  critically damped follow (velocity keeps half of itself, gains `(1 - sqrt keep)^2` of the gap), which eases in
  and out without overshooting; a plain lerp started with a jolt, and the old tornado-only camera cut. Into first
  person it stops 2.5 blocks behind the head and cuts the last step, so the view never passes through the skull.
  It moves only the camera at the end of `Camera.setup`. **Never use `Minecraft.setCameraEntity(otherEntity)`**:
  it stops the local player moving and reporting their position. Vanilla centres the drawn sections on the player, so
  while one of our shots holds the view, `mixin/CameraSectionsMixin` centres them on the camera
  (`TempestCamera.placed()`); a shot far from the player otherwise shows no world at all.
- **Speed tuning lives in one place.** `FlightSpeedControl.cruise(step, max)` maps Flight's wheel steps to cruise
  speed (1.1, 1.6, 2.5, 3.2 at the default 2). `speed(step, max)` is the old curve, kept for Flame Flight's jets
  (`PyroFlightService`), which are not meant to change with Flight. Skyburst's numbers are constants at the top of
  `FlightDynamicsService`.
- **A velocity eased toward a target from `getDeltaMovement()` loses vanilla's air friction every tick.** A real
  player's server tick (`doTick`, once per movement packet) takes 9% off across and 40% off up and down in
  creative-style flight. Cruise eased a fifth of the way back each tick, so it settled at `.2·target / (1 − .8·.91)`,
  three quarters of the number: the old top "3" really flew at 2.2, so cruise never broke the 2.3 barrier at all,
  except on packet-bunching spikes. Game tests never showed it, because test players are not ticked by the level.
  `FlightService.withoutFriction` eases on from the velocity it set last tick when the difference is exactly that
  friction (0 to 3 packets' worth); any other change (a knock, a wall, another power's slow) is kept. Flame Flight's
  jets had the same loss and use the same helper (and `heldToLoadedWorld`): [pyrokinesis.md](pyrokinesis.md).
  `theTopCruiseIsFasterButNeverOutrunsTheWorld` applies the friction by hand each tick. Measure real speeds in a
  preview (`FlightSpeedPreview` logs them), never only in a game test.
- **Faster flight must not ask more chunks of the server.** `FlightService.cruiseSpeed` holds cruise to
  `FlightSpeedControl.OUTRUN` (2.2, the old top as really flown) unless the chunk `lookahead` blocks ahead (a second of travel, inside
  the view distance less two chunks) is loaded (`hasChunkAt`, which only asks, never loads). So the new top speed
  costs nothing where the world is ready, and a flyer at the edge of it loads chunks no faster than before.

- **Ease both ends of Tempest's entry.** Zeroing velocity in `startCyclone` defeated gradual windup deceleration.
  Keep incoming velocity, damp it during gathering, then ease angular speed (from a quarter, over 40 ticks of the
  forming laps) and blend swept orbit motion.
- **Contrails are one ribbon per boot, sampled where the boots are drawn.** The old trail was particles spawned on
  the client tick at the look-relative boot spot, so it broke into puffs at speed and pulled off the body in turns
  (the user's report, December 2026). `client/effects/setpiece/FlightContrails` samples each boot from
  `FlightPoseRenderer.frame(player, partial)` once per rendered frame (in `FlightArt.drawLive`'s SOFT pass), keeps a
  point every half tick or 1.25 blocks, and draws a Catmull-Rom-smoothed camera-facing ribbon: a SHADOW halo, VAPOR
  that widens and fades over `LIFE` (34) ticks, a CORE in GLOW near the boot, and cloud billows off the older half
  (fewer on Decreased, none on Minimal). A jump of over `CUT` (48) blocks in one sample (a teleport) cuts the
  strand instead of drawing a line across the world. `FlightVaporClient` now only clears this state on level unload.
- **The water's answer to a low pass is `client/effects/setpiece/SurfaceWake`,** all on the client (December 2026, the user:
  "like a jet flying across the water"). It copies `FlightContrails`' shape: sampled once a frame in the SOFT pass,
  never on the tick. A speedster running on water uses it too ([superspeed.md](superspeed.md)), so it draws from
  `SetPieceClient`, not from `FlightArt`. What to reuse:
  - **A sample is a point of the surface with a throw, not a drawing.** Each column of the walls is one sample at its own
    age under one ballistic (`lift * age - G * age² / 2`), so the wake climbs, hangs and falls as it trails back, at any
    frame rate, with nothing simulated. Height goes by the *square* of `lift`, so a lift that is linear in speed
    already grows steeply; `power`, `lift`, `height` and `reach` are the only numbers to tune.
  - `under` finds the surface (water, lava, sand, snow) and stops at the first solid block. Fluid tops come from
    `FluidState.getHeight`, not the block's top, or the foam floats.
  - A new kind of surface or a jump in height cuts the strand, as a teleport does.
  - `front` adds the ring on the water to `FLIGHT_BARRIER` and `FLIGHT_SKYBURST` where they are drawn, so no new payload.
  - Water is matter: drawn lit in SOFT (Hydrokinesis's palette, mostly foam), nothing in GLOW. Everything fades near the
    camera (`clear`), because a third-person view rides inside the wake.
  - **What the first photographs got wrong:** a glint in GLOW over five layers of sheet read as neon; smooth sheets read
    as glass until tongues of foam (`jets`) and uneven columns tore them; mist and sand drawn with `c.cloud` were grey
    stones (thin haze has no faces to light: use `c.glow` in the SOFT pass, a soft disc, lifted by its radius); a ring of
    spray whose foot stayed behind its lip lay down like a dish.
  - **A slow frame must not break or facet it.** The wake carries on if they skimmed last frame *or* within `REJOIN`
    ticks (either rule alone cut it), and a gap is filled with samples interpolated along the path. A strand's ends taper (`ends`).
  - **A dive's crown looks for the surface from `player.position()`,** not the drawn (interpolated) position: that is still
    over the water in the first frame `isInWater()` is true, so the search found none and most fast dives had no splash.
  - The loop is `client/sound/SkimSound`, one per flyer, driven by `SurfaceWake.loudness`.
  - Photographs and checks: `tools/flight-water-preview.init.gradle`.
- **Past the barrier, the art follows the server's piece.** `Piece.FLIGHT_BARRIER` is bound to the flyer: origin
  where it broke, target origin plus direction, scale the speed. `FlightArt.barrier` draws a vapor cone flash and three
  fronts opening on the plane across the path (an ease-out cubic): Flight's `arc` crest over a soft ring with a thin
  bright edge, and a condensation sheet in the first. Flat rings alone photographed as thin wires, crests alone
  vanished against a bright sky, and `cloud` puffs on the rim looked like grey gems. While the flyer stays past `BARRIER`,
  `drawLive` adds a vapor cone on the shoulders and heat-shimmer streaks along the body, and, for the local player in
  first person, wind lines round the camera. Photograph all of it with `tools/flight-speed-preview.init.gradle`.

### Fighting at speed (cruise strikes)

December 2026: the user found Flight had little to fight with and picked four ideas (not the fifth, a slipstream for
allies). `flight/CruiseStrikes` holds all four and their numbers, which `FlightArt` reads for the warnings.

- **Strikes that come from flying itself hook into the flight tick, not a key.** The boom's shockwave runs from
  `SoundBarrier.boom` (`CruiseStrikes.shockwave`). The ram and the vortices run from `FlightService.tick`'s `Rushed`
  branch (`travel(player, from, to, cruising)`, the real travel the server saw), with `cruising` false during a
  Skyburst, a roll, Meteor Drop, a charge, a channel, Tempest or the takeoff, which have hits of their own. The dive
  strike runs from `applyForwardFlightMovement` (`diveInto`, before the velocity is set; it now returns whether the
  flight ended).
- **A client moves itself a tick ahead, so the server may only see the touchdown.** `diveInto` records every steep
  dive cruise sets; the landing branch of `tick` calls `landed(player)`, which strikes if one was set in the last 3
  ticks. Without it a real player's dive just ended the flight, while game tests (whose players never move on their
  own) struck every time.
- **Passive strikes ask two questions.** `FlightSkillService.hostile` alone takes any living thing that is not an
  ally, so a fast pass over a village would have bowled over its villagers and cows. `CruiseStrikes.foe` adds
  `combat/SuperMeter.foe` (a monster, a villain, a mob that turned on you, a player you may fight).
  `PressureWave.blast` takes a filter for this.
- **A turn is a swing one way, never a jolt.** The first vortex test averaged the angle from the first heading to the
  last; in the preview a single step a real client sent backwards right after a ram read as 60 degrees a tick and stood
  a vortex on a dead-straight flight. `CruiseStrikes.turning` sums the signed swing between each pair of headings,
  refuses any over `WAKE_JOLT` (45 degrees) and any weave (swings both ways). The preview logs a `VORTEX` line with the
  flyer's yaw and velocity for each one, which is how it was found.
- **A steep dive never rams.** A ram costs 45% of the speed, so one a tick before landing set the flyer down two
  blocks past its mark, at a shallower angle, and the strike reached a husk it should have missed. `travel` skips the
  ram while `diving(player.getDeltaMovement())`; the landing strikes that foe anyway.
- **Read speed averaged over three ticks.** Packets bunch (a tick of no travel, then twice as much), as for the barrier,
  so the ram's threshold and damage and the vortex's threshold read `Flyer.window`; a tick of no travel never rams.
- **Wingtip vortices are a style of the shared tornado.** `SpeedCyclonePayload.WAKE` (`sendWake`: `free`, its tornado
  age its age, a key below every entity id because the client's views are keyed by the payload's int, and no
  `CloudHoles.storm`); `SpeedArt.tornado` draws it `v.radius / WAKE_RING` times the shape's size in Tempest's colours,
  with fewer, smaller clouds, thinner streaks and no lid, glow or debris, plus `FlightArt.vortex` (the reach ring while
  it forms, then arcs curling in). The server blows it with `TornadoWind.storm` at `WAKE_SCALE`, damage 0, sparing
  non-living things, bosses, non-foes, those it has thrown and those out of sight. `storm` holds a caught body until
  it is high in the wall, which a seven-block funnel took seconds to reach, so `blow` throws anyone held
  `WAKE_HOLD` ticks itself: a vortex trips, it does not hold. Vortices tick on `ServerTickEvent.Post` and keep their
  `ServerPlayer`; `forget` (logout, death, dimension) and `clear` (server stopping) end them.
- **Warnings read the same numbers.** A `BARRIER_READY` telemetry bit (31; the payload's `VAR_INT` carries the sign
  bit) from `SoundBarrier.ready` lets `FlightArt.barrierCollar` draw only when a boom would really happen. The dive's
  mark ray-casts the travel up to 48 blocks and draws `diveRadius(speed, Momentum)` on the face it will hit, fading
  in from 2 s out; it skips walls (a dive into a wall slides).
- **Aim a drawing along the server's velocity, not the local player's.** Between the server's motion packets the
  client takes vanilla's flying friction off its own velocity (0.6 up and down, 0.91 across), and on a tick no packet
  came it coasts on that, sometimes two ticks running. Logged: a dive steered at 55 degrees stepped 54, 54, 42, 30,
  54 and flew about 50 overall; the velocity read 42 and put the first dive mark four or five blocks past the
  landing, and a mean of three steps swung the ring two blocks either way. `FlightArt.flown` takes the longest of
  the last three steps, which is the server's velocity, and `diveInto` sets the flyer down along it, so the ring holds
  still and settles onto the spot as the dive closes. (`FlightVisualGeometry.travel` still returns the velocity for
  the local player; it is fine for a direction to stream air along, not to aim with.) The same coasting makes a real
  dive land a few blocks past the line of the look: stage previews round where it really lands.
- **Tests:** `flight/CruiseStrikeGameTests` (one per strike, each with a cow that must be left alone; the dive test
  also checks the ceiling against `DiveBombService.impactRadius(1, 0)`).

## Three actives in place of three passives (December 2026)

Safe Harbor, Vector Control and Rising Pressure are the Rank III rewards of Wind Sanctuary, Skyburst (`flight_launch`)
and Thermal Lance (the recipe is [kit-design.md](../kit-design.md), "More actives"); nothing in their code changed, since
`SkillTreeService.has` answers their ids from `RankPerks`. Their slots hold three new actives, routed through
`FlightSkillService.canUse`/`activate(player, id, tier)`/`cancel`, with Cutback's free presses in the action's
`followUp`. Each is its own class whose public numbers `FlightArt` reads; each keeps its `ServerPlayer`, ticks on the
server tick, is dropped by `FlightSkillService.forget` and cleared on `ServerStoppingEvent`:

- **`flight/Windbreak`** (Sky Guard): a sheet wrapped round your front at `RADIUS`, `SPAN` radians either side of the
  facing fixed at the press, following you for `TICKS`. Shots inside `ahead(...)` heading in are turned at their
  shooter (owner set to you); `LivingIncomingDamageEvent` cancels a front blow on you or a covered friend (`covers`) and
  throws the striker with `Signatures.fling`, and catches a shot the tick missed. Pose `FLIGHT_BRACE`.
- **`flight/Cutback`** (Jetstream): a pass is flown, not blinked: velocity set each tick along a line fixed at the pass's
  start (`SPEED` 2.6, under the vanilla motion packet's 3.9), swept by `SpeedService.swept`, with
  `FlightDynamicsService.beginBurst` so cruise doesn't steer you; `endBurst` at the end, then a rotation-only teleport
  turns you to face the foe (copied from Stratosphere's `look`). The cut lands on the tick the line reaches the foe, if
  it is still within `REACH` of the line. `passing` joins `FlightSkillService.freeToManeuver`. Tests fly a pass by
  calling `Cutback.tick` and `p.move(MoverType.SELF, p.getDeltaMovement())`, as a client would move a real player.
- **`flight/WindShear`** (Stormbreaker): the way is fixed at the press; the crescent leaves `WindShear.hand` (the shared
  `BodyAnchors` shoulder, so the server's hand follows the `FLIGHT_CAST` sweep) at `RELEASE`, and the server cuts the
  segment the drawing's `front` covers that tick. `FLIGHT_SHEAR` is sent twice (seed 0 the plan at the press, seed 1 the
  flight at the release), so the crescent leaves from where the hand is then even for a flyer moving fast.

`FLIGHT_STRUCK` is the one hit answer all three send (a flash, a ring across the way the thing went, chips). Wind Shear
and Cutback's cuts are `playerAttack`, so PvP and teams apply; Microburst now hangs from Wind Shear.
