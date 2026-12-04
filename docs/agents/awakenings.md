# Awakenings and danger: notes for agents

How a power wakes in danger and saves the person in it (`intro/Danger`, `intro/SpeedRelay`, `intro/FlightRescue`, `intro/WardRelease`, `intro/PerilRelease`). A new power must add itself to `Danger` and `PerilRelease`. What the player sees: [power-intros.md](../power-intros.md), [eclipse.md](../eclipse.md).

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md).

## Reusable patterns from the rescue awakenings

Natural awakenings answer danger to the owner *or a nearby ally*, and every release saves that person, the
**ward** (`intro/Danger`, `intro/SpeedRelay`, `intro/FlightRescue`, `intro/WardRelease`). What the player sees is in
[docs/power-intros.md](../../docs/power-intros.md) and [docs/eclipse.md](../../docs/eclipse.md).

- **Who counts as an ally, and who is a threat.** `Danger.ally(owner, other)` (friendly players and own pets, via
  `StyleOps.isFriend`) and `Danger.threats(owner, ward, radius)` (monsters near the ward, anything targeting either,
  and whoever last hurt either). Use these for anything else that protects someone.
- **"Outside" is a heightmap check.** `Danger.openSky(entity)` compares the eye block with
  `MOTION_BLOCKING_NO_LEAVES`, so tree cover still counts as outside. Sky light would fail under leaves.
- **Damage to anyone can wake someone else's power.** `AwakeningService.interceptAllyDamage` runs on every
  `LivingDamageEvent.Pre` and caps the blow; `recordCombat` now tracks every living thing, pruned past 2048 entries.
- **Hand the ward through the unlock.** `awakenFromAdrenaline` puts the ward in `PENDING_WARD` around
  `awakenAssigned`, and `PowerIntroService.acquired` reads it with `pendingWard`, so no ability's `onAwaken` changed.
- **A release that moves people is a `Rescue`.** The session ticks it and waits for it to finish, and `cancel` calls
  `stop()` so a carry is always set down. Shield the ward with `shieldWard` while it runs.
- **A rescue can be "everywhere at once" instead of a journey.** Superspeed's awakening used to plan a cave route
  (a bounded breadth-first search, in git history as `SpeedRescue.search`) and carry the ward 96 blocks away, which
  players found dull (Trello, November 2026). `SpeedRelay` borrows the Support Ultimate's beat instead (hide the body,
  one gold arc out and back per visit every three ticks, `SpeedUltimates.RescueRun.spot` to set people down, a gust
  at the end) and adds a solo mode that cuts down weak threats. A rescue that leaves the ward where the danger is
  must say so with `Rescue.carries() == false`, or `PerilRelease` skips the blast and fall answers.
- **A borrowed beat borrows its camera too.** `SpeedRelay` copied the Rescue Run but not its `cinema(cam)`, so the
  awakening played in first person while the Ultimate it imitates is filmed from outside (Trello, December 2026).
  Any scene can now fly the Ultimate camera: `Ultimates.Cam.of(origin, facing)`, keys, then `send(player, length)`, and
  `Cam.end(player)` when the scene is cut short. Two paths in a row (`SpeedRelay.charge` while the power charges,
  `lapCam` from the release) share one frame (`Session.facing`, taken as the charge begins) and the second starts on
  the first's last key, so they join without a jump; `UltimateCamera` keeps the letterbox shut when a path takes over
  from one still playing. `PowerIntroService.cancel` sends the end. `RescueGameTests` catches the packets with a real
  `ServerPlayer` whose connection's `send` records them.
- **Powers are blocked during an intro.** `PowerRules.canAct` is false while `PowerIntroService.isActive`, so
  `FlightDynamicsService` forgets any burst. Intro movement sends `SkyburstMotionPayload` itself instead.
- **Each power wakes for the dangers it can answer.** `Danger.Peril` (FIGHT, BLAST, FALL, FIRE, DROWNING, LOW) and
  `Danger.answers(power, peril)` are the one table: every power answers a fight and a blast, only some a fall, lava or
  water, and only Space-Time "under two hearts for any reason". `Danger.of(source, victim)` classifies a blow for the
  damage intercepts; `Danger.hazard`, `fallDamage` (the vanilla landing worked out ahead) and `blastDamage` (vanilla's
  explosion formula with cover, armor and difficulty) find the danger before it lands. A new power adds itself to the
  sets in `Danger` and a case in `intro/PerilRelease`.
- **Hold the danger while the power charges.** `Danger.hold` runs every charge tick of a danger awakening: threats
  crawl, creeper fuses are capped short of going off (`mixin/CreeperSwellAccess`), TNT stops counting, shots slow and a
  fall hangs in mid-air. Without it a three-second charge lets the creeper go off first. Any power-up that takes time to
  arrive (a summon, a long cast) can borrow it.
- **A power can fight on its own.** `intro/Surge` drives a player's fighting style (`Style.strike`) or kit actions
  (`AbilityAction.activate` with a level-5 context) for a few seconds, facing each target in turn. Use it for anything
  that should act through a player (a berserk state, a possession).
- **Turning a player without moving them.** `connection.teleport(x, y, z, yaw, pitch, Set.of(X, Y, Z))` still takes
  the player's *absolute* position: the server moves them to `x, y, z` and only the packet is relative. Passing zeros
  (as the first surge did) teleports the player to the world's origin. Pass `getX(), getY(), getZ()`.
- **A synced state must be cleared after the change, not before.** `HydroService.forget` runs inside `onRevoked`,
  while the power is still theirs, so its sync still carried the water and the octopus arms stayed drawn on the next
  power. `HydroService.powerChanged` runs from `PlayerAbilityService.saveData` and `MimicryService.sync`, after the
  change; the client drops a bender whose state comes back empty.
- **Watching awakenings live:** `tools/awakening-preview.init.gradle` (`uitest/AwakeningPreview`, flag
  `heroes.preview.awakening`) plays every power's awakening and every danger in one run and closes itself.
  `-Ponly=cryokinesis,quake` keeps some; `-Psound` keeps the sound on (every other preview is silent).
- **Hold back one system's start for another.** Space-Time's danger awakening stops time (`intro/TimeAwakening`)
  before the vision: `TimeAwakening.arm` runs before the unlock so `PowerIntroService.acquired` and the ability's
  `onAwaken` see `claims(player)` and wait; `end` starts the vision. A logout during the stop leaves the vision to
  `TimeIntroService.login`, which already re-runs an unseen intro.
