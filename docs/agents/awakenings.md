# Awakenings and danger: notes for agents

How a power wakes in danger and saves the person in it (`intro/Danger`, `intro/SpeedRelay`, `intro/FlightRescue`, `intro/WardRelease`, `intro/PerilRelease`, `intro/AwakeningCamera`, `intro/Crater`). A new power must add itself to `Danger` and `PerilRelease`. What the player sees: [power-intros.md](../power-intros.md), [eclipse.md](../eclipse.md).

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
  `-Ponly=cryokinesis,phasing` keeps some, `-Pdanger=fight,blast` some dangers; `-Psound` keeps the sound on (every other preview is silent).
- **Every awakening flies the Ultimate camera, from one class** (December 2026: "similar to a super; 3rd person").
  `intro/AwakeningCamera` has the shots: `charge` (over the shoulder, round to the side, low in front), then a release
  that starts on the charge's last key in the same frame (`Session.frame`, `Session.facing`, taken as the charge
  begins): `wide` (out until the power's `PowerIntroService.reach` is in view), `ward` (owner and ally both in frame) or
  `follow` (a breach) or `launch` (Flight: the climb leaves at `FlightRescue.PEAK`, 8.5 blocks a tick, so the shot
  holds on the crater from the side for `LAUNCH_WATCH` ticks, looking just above it, then whip-tilts into `follow`;
  following at once, or watching the flyer from the ground, showed only sky and a speck), plus `blast` (Radiation's far
  shot). A new power gets a `reach` entry, or a case in `PowerIntroService.camera` if its release moves its owner.
  **A scene that saves and restores the camera type must end the Ultimate camera first:** Radiation's recovery
  (`DazeView`) saved THIRD_PERSON from the blast shot and restored it afterwards, so `releaseRadiation` calls
  `Ultimates.Cam.end` before the blackout. A rescue that ends early (`FlightRescue.finish`) ends its camera itself.
- **One kill line, one place.** `Danger.LETHAL` (30, absorption counted; never a player or a `Signatures.boss`) and
  `Danger.strike(owner, threat, source, damage)` (kills under the line, else the blow; true if it died). Superspeed's
  lap, Hydrokinesis's wave, Electrokinesis's chain all use it; a new "cuts down the weak" release
  must too, not a number of its own (Superspeed's 50 was the old second copy).
- **Who a power may wake for, and what it needs, are answered in `AwakeningService.answers`.** Solo-only powers
  (`Danger.SOLO_ONLY`: Radiation, Shapeshifting, Worldwalking, Redshift, Shade, Entropy, Duplication, Mirage) never answer an ally; Flight needs `Danger.openSky`, Hydrokinesis
  `Danger.nearWater` (in water or rain, or water within 48 blocks: a cached heightmap scan plus a small box below,
  `Danger.forgetWater` clears the cache), and Worldwalking `Waking.can` (a foe near for its shards, and ground). A grant far from what it needs waits in `PowerIntroService.waiting`, and
  `AwakeningService.hint` says why in the action bar. Add a new requirement in those three places.
  A power with a scene of its own says both itself (`AwakeningScene.can`, `needs`: Overgrowth's ground).
- **A power can stage its own waking** (`intro/AwakeningScene`, December 22, 2026; Heavyweight, Shade, Overgrowth, Entropy, Duplication and Mirage do). The session,
  shield, second wind, camera and music stay `PowerIntroService`'s; the scene has each tick. Prefer it to another branch in
  that class's switches: [new-powers.md](new-powers.md), "How they wake".
- **An awakening is one long drawing, not a flicker sent every four ticks** (`intro/Wakes`, December 2026). Telepathy, Regeneration,
  Sonic Resonance, Invisibility and Shapeshifting still woke in thin gold and violet rings long after their powers had stopped using any,
  because their `Spec` sent an old `Kind` every four ticks and each could only start again. Now `Wakes.gather` sends one piece on the first tick
  (`MIND_WAKING`, `REGEN_WAKING`, `NOTE_WAKING`, `FORCE_WAKING`, `SHIFT_WAKING`: as long as the wind-up, bound to whoever is waking), so it can
  build: everything in it starts at `life * pow(i / n, .6)`, which is slow and then faster and faster. A friend it's for gets the same piece at
  scale .6 with the owner in `target`, and draws the power's own line between them instead of the gold `PROPHECY_THREAD`. `Wakes.goes` sends
  what it goes as, from both. The release is watched from `PowerIntroService.reach` away, so what was right beside a body is a speck there:
  ThoughtArt grows its pictures with the camera's distance (up to 2.4 times).
- **Somebody is always standing where the camera wants to be.** An awakening in a fight has attackers all round it: the
  first photographs were an armoured back, or the inside of a zombie. Three things answer it, and a new scene's shots
  get all three by using them: `AwakeningCamera.seen(who, shot)` asks for the shot from both sides and keeps the one
  with fewer bodies in it (`Ultimates.Cam.hidden`; the powers without a scene ask the same through `AwakeningCamera.side`), and the answer is `Who.side()`, which every sideways number in
  `charging` and `releasing` is multiplied by; a path from `Cam.of` leaves out whoever has the lens inside them or
  all but (`UltimateCamera.lens`; an Ultimate's own path doesn't, its foe is framed on purpose); and the one who
  attacks stands straight ahead of the owner, so a shot from the front starts 2 blocks or more to the side.
- **Look at what covers the person.** Heavyweight's slabs land on the middle of a dent, which is where they were
  standing (`HeavyweightService.dent(..., bare)` leaves them out); a sword hid the hand that Overgrowth's shoot grows
  on (`ClientFists.BARE`: gestures drawn with empty hands); a hand meant to be before the face was at the knee,
  because the body bows and takes the arm down with it (add the bow to the arm's angle); and the shared `wide` shot,
  made for a blast, showed a ring four blocks wide as a wreath on a lawn.
- **Give the eyes back level.** A scene that turns the owner's look (Shade's, up through the hole) turns it back before
  the view is theirs again (`ShadeWakes.gaze`), or they come out of it staring at the sky.
- **Film a falling owner from where they really are.** The client goes on falling for a tick or two after the server
  stops them, so a shot framed on `player.position()` shows them sunk out of it. Pin them first (`Waking.settle`:
  `PowerCombos.face` sends the position, `PowerCombos.hover` holds it).
- **An awakening that isn't a danger's** (at a dawn): `AwakeningService.wakes`, and for Worldwalking `heartStops`, which wakes the power
  with no peril and gives the same grace as a danger's. Its scene hangs off the same session as every other: a `Spec`,
  then `Waking.begin`, `charge`, `release`, `after` and `cancel` from `PowerIntroService`'s own switches. The shared charge
  (music, tint, quickening heartbeat, shaking ground) is skipped for it in `begin`, `beginActs` and `seize`, because its
  scene is silence.
- **An empath's awakening restarts the session as another power** (`PowerIntroService.copy`, at the charge's peak):
  `MimicryService.awakeningCopy` picks the nearest usable imprint (or the one `feel` stored while dormant), and the
  session's `acts`, `spec` and `voice` switch, `copied` is set and `age` goes back to 0, so the copied charge, release,
  camera and captions all play unchanged. Space-Time hands over to `TimeAwakening.begin`. `session.power` stays the
  empath's own (the history, the surge check); a copy never surges. `copyable` applies the same limits as the real
  power. Anything new that reads the session's power must ask whether it means `power` (who woke) or `acts` (what plays).
- **An awakening locks its owner's powers until its release has played** (`PowerRules.canAct` is false while
  `PowerIntroService.isActive`). Anything the release gives that a power's own tick ends when `canAct` fails must be
  let through for that session: Invisibility's solo Fade was dropped on the next tick by `InvisibilityService.tick`, so
  the owner it was meant to hide stood in plain sight (the preview's player was beaten to death standing still).
  `InvisibilityService.locked` keeps a timed Fade through the awakening; copy it for any other held release.
- **A release's blow lands before its fade.** A player attack from someone faded gives them away
  (`InvisibilityService.attack`) and makes zombies turn on them, so Invisibility's burst is thrown first, then the
  Fade, then every threat's target and `lastHurtByMob` are cleared. Test: `theFadesBurstDoesNotGiveItAway`.
- **A surge fights whatever is in its owner's hand** (`FightingStyles.handsFree`): a new player wakes holding
  Guynorman's photo, and a fighting power's surge once did nothing with it there. Test: `aSurgeFightsWhateverIsInHand`.
- **A surge uses its owner's moves with nobody at the controls,** so no move it throws may open a screen. Telepathy's
  old Plant a Suggestion opened a menu mid-fight, and it stayed over every later scene of the preview (its surge now takes and
  gives, which ask nothing). A new kit move that asks the player anything needs a way in that doesn't: test
  `aTelepathsSurgeOpensNoMenu`; the preview fails a shot taken with any screen open.
- **Ally effects that outlast the session ride `PowerCombos.later`.** Geokinesis's shell bursts at
  `EarthGeometry.SHELL_TICKS`, Electrokinesis's chain leaps every `WardRelease.CHAIN_STEP`, Hydrokinesis's geysers fire
  at `GEYSER_DELAY` and Vibe's breach drops at `VibeBreaches.AWAKEN_DROP`, each check the ward is still alive and here.
  Invisibility's shield is a `ForceFieldService` shelter with `burst` set, so the bubble's own expiry throws. A test
  of a paced release waits for its beat (`runAfterDelay(AWAKEN_DROP + 2, ...)`): Vibe's kit tests once asserted the
  ward had moved the moment `awaken` returned and failed when the breach began waiting for its drop
  (`theAwakeningBreachesAWardToItsOwner`).
- **The ground an awakening breaks is a `Crater`.** `Crater.takeoff` (Flight's bowl, drops) has the
  budgeted, permission-checked breaking; add a shape, not a class.
- **Drawn rocks follow the server's beat.** Geokinesis's solo rocks fly on `EarthGeometry.awakenRock` and the server
  throws at `AWAKEN_THROW`; the body's drive (`GeoMotion.THROWN`) and both arm poses read the same constant.
- **Hold back one system's start for another.** Space-Time's danger awakening stops time (`intro/TimeAwakening`)
  before the vision: `TimeAwakening.arm` runs before the unlock so `PowerIntroService.acquired` and the ability's
  `onAwaken` see `claims(player)` and wait; `end` starts the vision. A logout during the stop leaves the vision to
  `TimeIntroService.login`, which already re-runs an unseen intro.
