# Built bosses: what they taught

Lessons from the bosses this mod has built: the Living Seal (the End Dragon), Containment Failure (the Wither), the
Director at Noonday (`turning/`, the new world's last fight) and
**Sylar's Collection** (`story/sylar/`), the fullest example to copy. Two older fights (the Watchmaker and a
lightning duel) were retired when the Collection replaced them; their code is in git history, and what they taught that
still holds is in the skill's rules or under "From the retired fights". What the player sees: [sylar.md](../../../../docs/sylar.md),
[wither.md](../../../../docs/wither.md), [the-living-seal.md](../../../../docs/the-living-seal.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../../AGENTS.md).

- **A boss that replaces a vanilla one still counts as the vanilla kill** (December 2026). Apothic World Tiers'
  Summit and Pinnacle (and vanilla's Monster Hunter and Free the End) wait for `minecraft:player_killed_entity` of
  type `minecraft:wither` or `minecraft:ender_dragon`. Our Wither is its own entity type, and the Seal starts the
  Dragon's death scene itself (an admin finish or a blow that is nobody's never reaches vanilla's `die`, which credits
  only the last blow anyway), so players were stuck on the tier. `combat/BossCredit.slain` fires the trigger for every
  fighter: with the real Dragon in `Encounter.dragonDown`, with an unspawned stand-in (`BossCredit.standIn`, which
  also counts the kill statistic) in `WitherArena.victory`. A boss that stands in for another mod's boss does the same.

## The Living Seal: reusable patterns

The native End Dragon as the Living Seal (`endgame/`: `SealFight` the body, moves, locks and windows; `SealGeometry`
every number the fight and the art share; `SealKnot` the lock target at each altar; `SealView` what the client needs;
`DragonPose` its body language; art in `client/effects/setpiece/SealArt`, bar in `client/SealBossBar`). Remade on
November 26, 2026 from the guidelines of the 25th (locks, five-beat moves, Souls-like numbers, strength scaling): the
hunt-and-land version before it had good marks but no locks, no poses, plain weapons that did as much as powers, and
numbers a sword could tank.

- **A flier is the "out of reach" lock.** `BossLocks.Lock.OUT_OF_REACH` (with `Role.BRING_DOWN`) joined the table for
  it: in the air it takes `AIR_TAKES` of `hitFactor` (a blade a quarter, a power half, a reach or hit-there key full or
  more); an aimed bring-down adds drag until it is pulled out of the sky. The native Dragon is made a
  `BossLocks.Lockable` by `EnderDragonLockMixin`, so `BossLocks.used` finds it like any lock target. **Drag must outlast
  the aim cooldown:** at first it faded in five seconds and a lone telekinetic's second pull (30 ticks later) never
  reached full; one player must be able to finish a lock alone (two strong uses or three good ones).
- **Every phase is built from three locks with the Wither's proven coverage** (`SealGeometry.locks`): the Seal's
  knots, Starfall's shards and reach; reach, the feeding knot and Riftbrand; The Unmaking, the open star and the
  feeding knot. `everyPowerHasAStrongAnswerInEveryPhase` checks the table. Picking the second phase's locks, the
  table showed which powers only had a strong key to the shield or the room (Mimicry, Vibe, Amplification, Telepathy):
  a phase without one of those needs a lock those powers answer.
- **Lock targets at the room's features, fed by the vanilla habit.** The knots float at the four grounding altars (low
  and reachable), and any standing tower crystal lets a broken one form again. Vanilla players' first instinct (break the
  crystals) is a job of its own ("The tower crystals", below), and no power is locked out of the knots by
  crystals it can't hit: they are creatures in `c:bosses`. From the second phase the knots sleep (blows ring off) and
  one feeds the Dragon's big moves; breaking it backfires.
- **Gate, don't just reduce.** While a knot stands it can't be brought below `SEAL_GATE`; a test that sets health
  below the gate directly sees every blow refused, so tests that need damage set `shattered` first.
- **Poses on the native model are three mixins.** Vanilla sets every part's angle just before drawing it, on every
  pass, so a pose is added at the same moment and never accumulates: `EnderDragonRendererPoseMixin` (pitch, roll,
  crouch at the first `translate` of `render`), `DragonModelPoseMixin` (head and jaw before `head.render`, ordinal 1;
  wings and legs before `wing.render` inside `renderSide`), `EnderDragonPoseMixin` (the neck through
  `getHeadPartYOffset`, read only by the renderer). `DragonPose` is common-side math from the synced view: an opening
  pose eased in over the first 60% of the windup and held, a strike snapped to over two ticks at the windup's end, held
  for `SealGeometry.hold`, eased back over eight. A feint trembles in its coil.
- **Stop the native wingbeat's clock, not only the wings.** `EnderDragon.flapTime` also bobs the whole body by nearly half a block, weaves
  the neck and tail and snaps the jaw, twice a second while it "sits", and none of our poses touched that: it danced on the spot through its
  own speech (the user, December 28, 2026). `DragonPose.calm` is 1 wherever it stands or a pose holds its wings: the clock runs at a tenth
  (`EnderDragonPoseMixin`), the bob and the jaw go (`DragonModelPoseMixin`), and no wing sounds play. Standing with no pose for its wings, it
  folds them (`REST`). `GhostDragon` and `Riftwing` set the clock themselves and are left alone.
- **Endermen leave for any scene on the island.** `CutsceneGuard.tick` asks who is watching one and has `clear` despawn them (what one carries is
  dropped); whatever it may not touch, or spawns between two looks, `UnseenClient.stray` leaves out of the picture, purple motes and all, while `TempestCamera.filming`.
  A new film in the End needs only its usual lines in those two questions. To check: `tools/plunge-preview.init.gradle -Pfilm=true -Pgreet=true -Pstrays=true`.
- **An eased pose counts each moment once.** `DragonPose.of` is asked a dozen times a frame, half of them for the start of the tick, and
  again for a shader pack's shadows. Each step back and forth inside a tick counted as time passing, so eases written for a second and a
  half were over in two frames. `passed` only ever moves on.
- **Ground marks fill over the server's own number.** The warning's seed carries the ticks its fill runs (windup plus
  the move's travel), so a feint's longer windup and every phase's faster one still fill exactly to the hit.
- **Marks follow the ground.** Sample `EndGeometry.waveHeight` for each point of a mark, on server and client. (How they look
  was redrawn on December 22, 2026: "Both End fights rebuilt" below.)
- **A part hit is a design choice.** Vanilla quarters every non-head part. `EndDragonBattleMixin.heroes$partHit` hands
  the part to `SealFight.hurt` (head `HEAD_TAKES`, other parts `BODY_TAKES`, the chest part is the open star in the
  last phase) before vanilla's own logic runs; ability hits on the whole entity count at face value.
- **The flier's body, as before:** vanilla steering only to circle the party; exact cubic `Leg`s for everything
  committed (line-up, dive, breath run, landing, lunge, charge, leap, climb, fall), so the native neck and tail trail
  from its position history. Committed legs survive a cancel; lanes turn until clear of the towers
  (`SealFight.clear`); a charge lane walks the real terrain (`SealFight.lane`); the ground timer pauses while a move
  plays out; every distance ring has an answer (bite and tail close, Seal Rush to 30 blocks, the harpoon for anyone
  high, Rift Leap when its wings are torn).
- **Shards fly straight so the mark is honest.** `EndBolt` overrides `getInertia` to 1 with no acceleration and is
  thrown at `(mark - from) / SHARD_FLIGHT`, landing as the ring fills. A returned shard must use a non-fire damage
  type: the Dragon is fire-immune, so `fireball` damage silently did nothing (`thrown` works).
- **Aimed answers in tests need entity-ticking chunks.** `BossLocks.used` searches the level's entity lists, which
  are empty in a freshly loaded chunk; `aimedBringDownsDragItOutOfTheSky` forces the island's middle and aims at
  tick 100 (the Wither's lock tests do the same).
- **Photograph a flier and its marks together.** A camera aimed at the player misses a Dragon 25 blocks up, and one
  behind the Dragon hides its pose. `EndgamePreview.sky()` sits low and back from the player looking past them at it;
  `profile()` frames its chest side-on from whichever side has a clear line (the altars' pillars stand close to where
  it lands). Settle the body (`face()`) a few ticks before a ground move: an instant turn banks the native model.
- **Admin controls from the start.** The End had no operator controls until this rebuild; `EndBattle.status` and
  `operatorStart` (wake, advance, break its locks, ground it, finish the Dragon) feed `AdminEvents`, and
  `adminConsoleStartsControlsAndCancelsTheEndFight` presses them.

- **Keep the native progression owner.** `endgame/EndBattle` controls the native multipart Dragon, redirects parent-body
  ability hits to its head path, captures death XP, and defers `EndDragonFight.setDragonKilled` until Inheritance ends.
  Freezing the native fight tick at a saved Sylar checkpoint prevents its missing-Dragon watchdog from respawning one.
  Release the original completion once; never imitate its egg, gateway or exit with block placement.
- **Effective health must survive the attribute ceiling.** `EndDamage` scales damage units when a party's pool exceeds
  vanilla's 1000-health limit. Preserve the fraction on join; otherwise a late fighter silently heals the boss.
- **Force-loaded does not mean entity-ticking yet.** `Encounter.discoverCrystals` polls the native spike bounding boxes
  during startup. A one-time constructor query missed crystals in waking chunks. Tests use explicit fixture references
  until those chunks are ticking; ordinary player builds' decorative crystals outside the pillars remain unrelated.
- **Snapshot only owned scenery.** `EndScenery` refuses occupied footprints and block entities, records before/after
  states durably, restores only matching after-states, and releases only its own force-load tickets. Regenerate both
  altar/refuge blueprints with `generate-end-arena.py`; the real preview checks lighting with `CityAudit`.
- **A floor wave needs a jumpable height and the actual floor.** A fixed y=64 wave floated over End slopes, and a
  1.8-block hit height exceeded a normal jump. `EndGeometry.waveHeight` follows the terrain on server and client;
  `WAVE_HEIGHT` is .8. `EndBattleGameTests.ordinaryJumpClearsTerrainFollowingPressureWave` checks both outcomes.
- **Airborne ultimates need reachable shelter,** and a sector put away from the main target's place, or a lone player who
  stands still escapes it without trying.
- **Separate the character's worldline from his earlier story.** `SylarEntity.inheritance` reuses the entity while keeping
  Collection state, Claire/Ted outcomes and earlier wins intact.
- **Make the body crack before hiding it.** `SylarRenderer` draws the glowing cracks on both the base and outer
  PlayerModel layers (cracks on the base alone were hidden by the coat); they glow until the black hole swallows him
  (`EndGeometry.SWALLOWED`).
- **Keep victory art and music on the encounter clock** (`EndClientState.age`), so a slowed fight doesn't pull them apart.
  A view comes every five ticks, a tick early or late, and the clock works that off over the next few ticks (`slip`) instead of
  taking it at once: his reveal and his death hopped with every packet. A leap of three ticks or more is still taken at once.
- **Unloaded is not defeated.** The encounter checks `getRemovalReason().shouldDestroy()` before treating a removed
  Inheritance actor as dead. Unloading abandons the attempt and retains its checkpoint, without rewards. The focused
  tests also complete native progression and use the crafted Worldline Sigil against the real four-crystal respawn.
- **End a boss's hazards when its scene begins.** `Encounter.clearHazards` discards bolts and waves at the fall, the
  change and victory; `EndMoves.hit` also refuses cinematic stages. Reflected `EndBolt` damage retains its player
  source and uses the existing `FlightSkillService.hostile` rule, so disabled PvP and allies remain protected.
- **Return beside a saved source portal.** The home saved on End entry can be inside its portal block. `returnHome`
  finds adjacent walkable ground when needed and sets portal cooldown, instead of immediately sending the player back.

### The redesign (December 18, 2026): a brood, three new moves, a body that bends

The user asked for a much harder Dragon that spews phantom-like minions spitting dragon breath. It was reworked inside
the existing fight (stages, knots, locks, the Sylar hand-off), not scrapped: health 1,100 (past vanilla's 1,000
attribute ceiling, so `EndDamage.units` spreads blows), caps 4% a hit and 2% a second, blows a fifth harder and a fifth
more each phase, feints every other cast in the last phase, and `BossLocks.Lock.BODIES` in every phase.

- **A minion drawn from shapes, like the Company's drone.** `endgame/Riftwing` (a `FlyingMob` with a `NoopRenderer`,
  a synced state byte and a client `WeakHashMap` set) is drawn whole by `RiftwingArt.drawLive`: no model, no texture,
  one palette with the Seal's. Its brood is one class (`SealBrood`) that spews, caps (`SealGeometry.broodCount`,
  `broodCap`: party size and `BossGear.proofCount` raise both), takes turns diving (`mayDive`), homes and mends.
- **A brood grows with the party and with time** (the user, December 18, 2026: more of them "with time, as there will
  be several players fighting it"). Three levers, all in `SealGeometry`: a spew is one wing more per extra fighter and
  one more than the last spew (`broodCount(..., spews)`), spews come sooner each time (`broodCooldown(phase, spews)`),
  and between spews the Dragon sheds single wings from its wingtips (`SealBrood.tick`, `shedEvery(phase, fighters)`).
  Shedding starts only after the first spew and pauses while the boss is held, crashed or changing phase, so tests'
  held fights (`EndBattleGameTests.fight` holds it still) never grow a brood by surprise. A stagger by spawn order once
  let late wings of a big brood wait past their 20-second homing before their first dive: cap it (`STAGGER_MAX`).
- **Carry a real player on a seat, never by pushing or placing them each tick.** Talon Snatch first set the held
  player's velocity to "talons minus where they are" each tick: game tests passed (their players aren't ticked), but a
  real client overshot by twenty blocks. Teleporting them under the talons each tick then looked right in previews and
  tests, but the multiplayer check (`-PcheckOnly=dragon`) measured it from the carried player's own client: drawn up to
  12 blocks from the talons that client showed (the server places them under the server's Dragon; each client draws
  its Dragon a few ticks behind) and the camera stalling for frames, then jumping 6 blocks. Now the caught fighter rides
  Flight's carry seat (`CarryAnchorEntity` with the `TALONS` hold, `SealGeometry.SNATCH_HANG` under the Dragon), so
  every client places them under the Dragon it draws and `CarriedCameraMixin` follows it each frame. Three details:
  NeoForge's `FakePlayer` refuses to ride (keep a fallback carry, and test with `EndBattleGameTests.player(h, n, true)`);
  a rider's velocity is cleared every tick, so the throw lands the tick after the dismount (`SealFight.flung`); and
  vanilla saves and removes a logging-out player's mount if they ride it alone, so `EndEvents.logout` lets go first.
  A rider can crouch off the seat (vanilla's own hint says so): they drop free, from lower, and are never thrown. Not
  at once: vanilla's crouch dismount let anyone already crouching (bracing against Wing Gale) drop off the tick after
  the catch, never lifted, so for `SNATCH_GRIP` ticks `mixin/TalonGripMixin` answers `Player.wantsToStopRiding` with
  no (asking `EndBattle.gripped`). Only the crouch dismount asks that method, so teleports and deaths still unseat.
  Two more things the seat alone didn't fix, both found by measuring each frame's camera step on the carried client:
  the seat placed its rider in its own client tick, before the rider's tick saved where it had been, so the rider had
  no step to draw and the camera ran a tick ahead past `CarriedCameraMixin`'s two-block allowance (fixed in
  `CarryAnchorEntity.restoreClientLinks`); and vanilla sends the Dragon's position only every third tick, so a late
  packet stood the client's Dragon still for a tick, then leapt (`SealFight.place` marks `hasImpulse` so it is sent
  each tick it moves). After both, the camera moves every frame by 0.2 to 0.7 blocks with no still frames.
  Photograph any carry with a real client: a preview player must be hurtable for a catch to land (creative's
  `abilities.invulnerable` off; switching to survival got the preview sent home by the End's story gate).
- **A push that lasts goes through `ImpulsePayload`, even from a boss.** Wing Gale added its push to the held
  player's velocity each tick and marked it; the server's copy of a real player's velocity never decays, so the pushes
  piled up (a real client was blown 18 blocks, unable to walk against it). It now sends `ImpulsePayload.push` and adds
  each push to `SealFight.blown`, which its test reads, as the Wither's Undertow does with `dragged`.
- **A minion's attack keeps the boss's marks.** A Riftwing fixes its spot when it tips into the dive and spits
  `GLOB_FLIGHT` ticks before the ring fills, so the glob lands exactly as the mark does; the mark is bound to the wing
  and vanishes if it dies unspat. Its window (a stall over the pool) is low enough for blades.
- **A second projectile is a second entity type on the same class.** The glob is `EndBolt` registered again as
  `RIFT_GLOB`: the Starfall lock (send it back) works on it for free; `canHitEntity` lets an unreturned glob pass the
  Dragon, its knots and the brood.
- **A minion that flies home is a timer the party must beat.** After `HOME_AFTER` a living wing flies into the jaw and
  mends `MEND_SHARE`, never past `phaseTop`: kill speed matters, without letting the boss out-heal a slow party.
- **A minion's speed is measured against the fighter, not the boss** (the user, December 21, 2026: "way too fast and you
  cannot keep up with them"). It flew at 18 blocks a second and hung in reach for half a second, when a sprint is 5.6:
  no blade ever met one. Circle slower than a sprint, dive slow enough to follow, and hold the window in reach for a
  second or more (`SealGeometry`'s Riftwing numbers; `aFighterCanKeepUpWithARiftwing` measures it). The only speed tied to
  the boss is flying home, which must beat the Dragon's hunting circle.
- **Whatever heals a boss must be something you can break, and one question decides it** (the user, same day: "the dragon
  is healing when all the pylons are broken"). A brood wing, Riftbrand and the idle recovery each healed it on their own,
  crystals or not. All of it now asks `SealFight.mends`: a tower crystal must stand (until December 24, 2026 a knot had to as well). New healing asks it too.
- **A fight driven from the server tick keeps two clocks.** `EndEvents` ticks the encounter outside the Dragon's entity
  tick, so stopped time froze the picture and not the fight: unseen, it went on moving and hitting. `Encounter.clock` is the
  boss's own time (moves, cooldowns, marks), advancing only when `TemporalMobTime.advances(boss)`; `Encounter.now()` is the
  server's (damage-cap windows, idle time, the bar, broadcasts). Pools and running rings ask `Encounter.runs(at)`, the
  field where they lie, as their drawing does (`SetPieceClient.HAZARDS`), and the client's pose runs at
  `ClientMobTime.rate` (`EndClientState.tick`). A new timer picks one of the two on purpose. `SealTimeGameTests`.
- **A boss moved by the fight moves with `Entity.move`, never "the whole step or nothing".** The old Sylar asked
  `noCollision` for the full diagonal step, so any block between him and his quarry held him for good.
- **Story allies join by watching the fight, not from inside it.** `story/companion/EndArrival` polls
  `EndBattle.current()` and brings Peter and Claire in; the encounter only learns their weight (`companionsCame`, which raises
  health and never lowers it) and calls `lastMoment` as his last hit lands. Patterns: story-and-scenes.md, "Peter and Claire
  as companions".
- **Bend a vanilla body on the client by wrapping what it reads.** `DragonModelPoseMixin` wraps `getLatencyPos` inside
  `DragonModel.renderToBuffer` (`@WrapOperation`) and adds `DragonPose.bend`: a sway on the neck's samples (0 to 4) and a
  swing and curl on the tail's (12 to 23). Indices 5, 6, 10 and 11 are left alone, as the body's roll and the neck's and
  tail's roots read them; the server's hitboxes never move.
- **Schedule a move's last blow when it lands, not when the circle ends.** Breath Maelstrom adds its burst as a fixed
  `Burst` at land time, so cutting its flight short (a stagger, a crash) never makes its warning lie.
- **Tests must hold the boss's chunks.** Fake players load nothing, and an entity in an unloaded section is invisible to
  `getEntities`: the Dragon's parts vanished from the level, so returned globs flew through it and the breach test
  failed at random. `EndBattleGameTests.fight` force-loads the four chunks round the origin and leaves them held.

### Both End fights rebuilt (December 22, 2026)

The user asked for both to be redone "entirely", above all Sylar after the reveal. What the player sees is
[the-living-seal.md](../../../../docs/the-living-seal.md); where it differs from the sections above, that page and this section are
right. Kept: the stages, the knots and locks, the fall, the reveal, and everything from his last hit on.

| Part | Classes |
| --- | --- |
| The Dragon's fight and look | `endgame/SealFight`, `SealGeometry`; `entity/client/SealBody` (hide, plates, horns), `setpiece/SealArt` |
| Sylar's fight | `endgame/Inheritance` on the shared `combat/duel/Duel`; `InheritanceMoves`, `InheritanceGifts`, `InheritanceGeometry`, `InheritanceView` |
| Draining powered armor, his copies, the charge he takes at the reveal | `endgame/SuitDrain`, `InheritanceCopies`, `FreeEnergy`; `setpiece/FreeEnergyArt` |
| What a crowd meets | `endgame/Crowd` (every number that grows with it), `InheritanceCrowd` (One Finger, The Hunger), `SealShackles` |
| Sylar's look | `entity/client/Dragonskin` (claws, wings, tail), `GhostDragon`, `setpiece/InheritanceArt`, `DragonWing` |
| The sky | `client/effects/EndSky` |
| His reveal, as one cutscene | `endgame/Reveal` (the server's side, and `Words`, the last he says), `RevealGeometry` (beats, places, his walk), `RevealRehearsal` (the console's); `client/hole/RevealFilm`, `setpiece/RevealArt`, `Dragonskin.mask` |
| The Dragon's words before the fight | `EndBattle.GREETING`, `endgame/Greeting` ([power-interactions.md](../../../../docs/agents/power-interactions.md)) |

- **Whatever holds players in a speech must hold their friends too, and a gifted mob has two minds.** His reveal held every player and no mob
  could touch them (`CutsceneGuard`), and Peter and Claire went on hitting him all through it (the user, December 28, 2026). Clearing a
  companion's target isn't enough: their gift (`gifted/GiftedMob`) finds its own foe and casts by itself. Three places ask
  `EndBattle.revealing(companion)` or `speaking(entity)`: `CompanionEntity.hearOut`, `GiftedMob.tickInTime` (`listens`), `CutsceneGuard.hunt`.
- **The last thing he says belongs before the fight, not in it.** Three lines were said as his claws came out. `Reveal.Words` says them first,
  each with its whole time in the box, film or no film; `EndBattle.lastBeat` begins his fight when the last of them has been read.
- **One path, two clocks.** `RevealGeometry.him`, `falls` and `sees` say where he and the Dragon are at every tick. The server moves them by it for
  whoever watches nothing (`Reveal.tick`), and the film moves the bodies on its own screen by it (`RevealFilm.tick`), so nothing hops with the
  packets: left to the server's, the Dragon was still in the air when the ground broke. It also lets a line be **each player's own**: from `OWN` to
  `CENTURIES` every screen has him in front of whoever is watching it.
- **A crowd of one man costs no entities.** The forty of him are client bodies in no world (`RevealFilm.others`), posed and handed to the entity
  renderer in the film's `stage`. A film that hides whoever isn't in it (`Reel.hides`) hides these too, unless it knows them: the first run
  showed an empty island.
- **A thing in his hand is turned by the picture, not by the arm.** The mask went from his face to his palm in the palm's own frame, and its horns
  filled the lens. It now hangs from the palm's place only, with its face half to him and half to them (`Dragonskin.mask`).

- **Two fights in a row must feel nothing alike.** The Dragon is a huge animal you read from the ground; Sylar is a man an
  arm's length away. The Sylar he replaced hovered nine blocks off and cast flat shapes in a fixed order.
- **A humanoid boss is a `Duel`.** Strings of `Cut`s on one clock, a guard to break and feet that never stop come from the
  class he shares with the frozen city; a new one brings only its strings, its ground and its drawing.
- **One idea carries every phase.** He still wears the Dragon: its claws, then its wings, then all of it behind him, making
  his string again a beat later. Each phase adds a part of one body, not a new set of spells.
- **A blow marks the ground by breaking it** (`Radiance.rift`): the crack opens as the hit nears and cools after it. One
  piece draws the warning and the blow, so they can't drift apart. No rings or signs laid on the floor.
- **Trails leave what the player saw move.** `Dragonskin.trail` and `SealBody.point` keep where a claw, wing or jaw was drawn.
- **A caught shot is the same shot.** The Catch keeps the bullet, arrow or trident and sends it back, so every power that
  turns shots still turns it, and an arrow can be picked up again (`InheritanceGifts.strikes`, `lands`, `spent`). What
  he can't catch is the tag `sylar_cannot_catch`. A lane does its own damage, never the gun's.
- **Sylar stops every bullet in every fight, dampener rounds too** (the user's rule, December 23, 2026). His openings are the only
  way in: `SylarProjectiles.ready` (duel, Collection, frozen city) and `InheritanceGifts.open` (the End). A new fight or
  state of his answers one of those two; powers, blades, arrows and explosions stay the way to hurt him.
- **What he took from people is a gift; the Dragon is not.** A move's `gift` flag is what an Ability Dampener switches off.
- **Dying in the End costs a life and no belongings.** They wake at the refuge with everything; falling off the island is
  not a death (`EndBattle.rescue`).
- **A boss for four has to touch four.** Standing still, one of four players used to go three minutes without a scratch: the
  duel picks one opponent and everything follows from that. Measure it (hits per player per five seconds, everyone standing
  still) before and after. What fixed it: a string swings round part way to whoever has been left alone longest
  (`Inheritance.aim`), the hand that isn't fighting throws at the rest (`tickOtherHand`), the Dragon drops a loose shard on
  everyone it isn't biting (`SealFight.scatter`), and one-target gifts take everyone who fits (the Siphon).
- **A boss for six is a different fight, not a longer one** (the user, December 23, 2026: "we may have 6 people fighting him...
  the way back Sylar fight and wither fight was a piece of cake for all 6 of us"). Six people bring six times the damage, always
  have somebody free, and never stand where a mark went down. More health alone gives six people the same easy fight for
  longer. `Crowd.press` (0 at two fighters, 1 at six) drives everything that grows, in one class: health, the caps, his guard,
  rests, blows. What each fixed, measured with bots:
  - *Every slow move was broken off.* One charged blow stopped it, and one of six is always ready with one, so his best moves
    never happened. Now two thirds of them must land one in the same windup (`Crowd.together`), and blows that did no damage
    because a friend's landed first still count (`EndBattle.jolt`), or hitting him together would look like it did nothing.
  - *Everybody who kept moving was safe.* Marks fixed where a runner stood miss them. Leaps, dives, rocks and One Finger aim
    where they will be (`Inheritance.ahead`); the mark is still fixed at the windup, so changing direction beats it.
  - *Whoever stood at bow's length was forgotten.* A move that takes everyone at once (One Finger) and a hand that never rests.
  - *Nobody needed anybody.* Give a crowd something one player can't solve: a thief only friends can stop (The Hunger), a chain
    two must break together (the shackles).
- **Measure a fight before calling it hard.** A throwaway game test with six bots who circle, swing, shoot, dodge half of what
  comes, eat when low and run apart when chained gives, in a minute, how long he lasts, hearts lost per player per minute, deaths,
  the longest anybody went untouched, and which code landed each blow. Aim, for six in full Protection IV netherite: four to
  five minutes, about 15 hearts a player a minute, about one death each. Before this the same six lost 5 hearts a minute, never
  died, and won in 2:20. Check four and one as well: they must not be crushed by what was done for six.
- **Copies of a boss are small `Duel`s on his own figure** (`InheritanceCopies`): they borrow his strings and art at half
  damage, take one opponent each, and are entities with a flag (`SylarEntity.COPY`), so every "is this Sylar" question
  (bullets, tooltips, music, credit) must be asked of a copy too. Each outlives nothing: his guard breaking, a phase, a
  dampener and the end of the fight all take them (`hisCopiesNeverOutliveWhatHoldsThem`). The real one must be told apart
  at a glance: only he carries light.
- **A boss who is in several places by turns is several bodies on one clock.** He splits by flickering between the places his
  copies will stand in (`InheritanceGeometry.there(age, place, places)`, read by the server, the clocks on the ground and the
  renderer). The copies' bodies stand there from the start, flagged with their place (`SylarEntity.flickers`), and the client
  draws only the one he is in; teleporting one body instead smears it across the arena. Three things this needs: until the
  split lands every question about those bodies is about **him** (`EndBattle.sylarDuel`), a blow counts only where he is or was
  four ticks ago (`caught`, for lag; if every place counted, four players at arm's length would always stop it), and the client
  reads the age off one shared set piece, because each body's own synced data arrives a tick apart and showed two of him, or none.
- **A line said by all of them at once is one box with all their names** ("Sylar x3"), one swing begun on every body on the same
  tick, and each body's own laugh a little out of tune. Say it once a fight; the next splitting goes straight on.
- **Draining armor from any mod is one question:** `Burning.discharge` through Forge Energy, a share of what the piece can
  hold for each point of damage, then keep it empty for a while (`SuitDrain`). Without that hold, a MekaSuit or an energy
  cube in the bag fills it again before the next blow. Test with the real mods in the run (`-PpackMods`): they differ in
  how much they let out at once. Whoever he takes out of the air has their fall forgotten until they land.
- **A scene beat that applies only sometimes goes at the end, as its own small class** (`FreeEnergy`): it returns null when
  there's nothing to show, the last ordinary beat asks once, and the fight gets a number back (`worth`). The film before
  it keeps its times, and a wearer who logs out part way can't hold it up. Skipping it gives him nothing.
- **A boon the boss gets must have a way to be taken off him, and say so:** supercharged ends when his guard breaks, and
  that break is worth two seconds more. Hold the warning until the line that caused it has left the dialogue box, which
  covers the action bar.
- **Test players a move has to find must be in the level** (`addNewPlayer`): one that is only made is never found by shards,
  copies or anything that searches a box.
- **Tests:** he takes his next move by himself, and the island is shared: testing.md, "Clean up, or break every later test".

### The fall, the change and the black hole (2.0 part one, December 20, 2026)

The Dragon was Sylar all along: at zero health it falls (`EndBattle.FALL`), laughs, changes into him (`CHANGE`), then
his Inheritance runs as before; his death opens a black hole (`endgame/hole`). Player doc:
[the-living-seal.md](../../../../docs/the-living-seal.md). What it taught:

- **A twist must leave no trace before it lands.** No Guide line, painting, sound, colour or tell may hint at it, and
  text that names the twist has to be hidden too: the `false_victory` and `inheritance` advancements are `hidden`, the
  Inheritance Core's JEI page doesn't name Sylar, the hilt (`hiro_sword_shards`) is out of the creative tab and JEI.
  `EndBattleGameTests.nothingHintsAtSylarBeforeTheFall` checks the keys and the advancements. `tools/generate-end-assets.py`
  is stale against `en_us.json` (lines were edited there by hand); never rerun it without bringing its texts in step.
- **Replace a vanilla death by never reaching it.** `dragonDown` sets health 1 and a hovering phase on the lethal blow
  and credits every fighter at once (`BossCredit.slain`), so vanilla's `DYING` phase and its light show never start;
  `deferDragonCompletion` still catches a body ended outright (a kill command) and has Sylar stand where it was
  (`unmasked`, the change's shell already shedding).
- **One line of narration may go in the dialogue box, in italics,** through `Dialogue.Script.seen` (the NARRATION and
  PASSING flags): the laugh is that exception, on purpose; every other narration still goes to chat.
- **A scale-up of a power's effect is the power's own art with a size.** The change reuses Shapeshifting's shell
  (`ShapeArt`'s shell code takes a size and a yaw) through `EndChangeArt`, timed by `EndGeometry.shell`/`fold`, so the
  body folds on the same clock the server swaps the Dragon for Sylar (`SYLAR_AT`).
- **A spoken beat must wait for the line before it to be read.** Lines from one speaker append to their open box
  (`Speech`), each holding for its typing plus `Speech.LINGER`; the first preview showed his reveal (4 lines from tick
  150, 65 apart) running into his fight and his last words (4 lines, 70 apart) still typing after the hole had
  swallowed him. `REVEAL_AT`, `ARRIVAL_AT`, `CHANGE_TICKS`, `WORD_AT` and `WORDS_TICKS` are now spaced by each English
  line's time, and `EndBattleGameTests.hisLinesHaveTimeToBeRead` fails when a longer line needs its beats moved (then move `RevealGeometry`'s with them). The
  console's skips end his open box (`Encounter.hush`), or the skipped words play on over the next beat.
- **A death scene's beats live in one geometry class.** `EndGeometry` holds `STRIKE_LAND`, `WAVES`, `SPLITS`, `HOLE_OPEN`,
  `SWALLOWED`, `PAID`; `HoleGeometry` the hole's size, reach and pull. The server (`EndBattle`'s victory, `BlackHole`)
  and the art (`HoleArt`) read the same numbers.
- **Cracking time is one world flag, read where each power asks.** `time/TimeCrack.cracked` is asked by
  `WayBack.pullRefused`/`begin`, `TimeStopService.start` (shorter, and `TimeGeometry.lapsing` stutters) and
  `TimeSlowService`'s drain; the sword turns to shards wherever it is (packs, bags, ender chests, item entities,
  frames, a chest's first opening, an offline owner's login). Pass the fighters too (`crack(server, audience())`):
  test and fake players aren't in the player list.
- **Held players are spectators pinned at the hole, kept as the object.** `BlackHole` keeps the drawn and the held as
  `ServerPlayer` objects (forgotten at logout), so game-test players are held and released like real ones;
  `HoleData` records who, how and from where. Since December 21, 2026 the hold ends in the crossing: the client's word
  that its films are over (`CrossReadyPayload`), a fallback timer, or the next login (`BlackHole.cross`;
  docs/agents/new-world.md). Its one-time update (`BlackHole.update`,
  on `ServerStartedEvent`, `HoleData.updated`) clears a running flare and opens the hole in a world that won its End.
- **Prizes go straight into packs when the scene ends in a hole:** nobody is left standing to pick up an item entity,
  so `Encounter.prize` adds to the inventory and stashes the overflow (delivered at login by `EndEvents`). The native
  fight's Dragon egg too (`Encounter.takeEgg`): it lands on the exit portal, which the hole eats.
- **Eating a whole landscape: one walker, one schedule, sent once.** The hole eats every block within 192 of the End's
  heart (about a million on a real island). Three things made it cheap and exact: `EatFront` walks 16-block sections
  nearest first and sorts each section's blocks by distance only when the edge reaches it (no sphere enumeration per
  tick); the pace is a table of ticks per block of distance (`HoleGeometry.schedule`, from each section's non-air count
  via `PalettedContainer.count`, since `LevelChunkSection`'s count is private in 1.21.1), so the server removes a steady
  ~1,400 blocks a tick (`setBlock` with `UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE | UPDATE_SUPPRESS_DROPS`: no neighbour
  updates or drops) at about 1 ms a tick; and the table goes to each client once (`HoleEatPayload`), which walks the same
  `EatFront` 3 ticks ahead, reads each block before the server's change arrives, and flies a share of them
  (`HoleEatClient`, budget by particle setting) leaving at `HoleGeometry.leaves`, the server's own tick. A section
  whose chunk wasn't loaded, or anything placed after the edge passed (a traveller's platform), is swept up every second
  (`EatFront.stragglers`, shown with `END_HOLE_BIT`). The chunks stay loaded while it eats (`VillageTickets.hold`, 13
  chunks). Tests eat only a box high over the test End (`HoleEater.only`), never the island other End tests stand on,
  and the console's Eat asks twice. The console alone can bring the island back (`EndIsland`: the world's own generator,
  off the server's thread, laid only where there is air; then the pillars and crystals).
- **Players watch a long scene from a ring, not a cage.** While it eats, everyone it drew is sprung each tick toward a
  turning spot on a ring outside the disc (`HoleGeometry.orbit`, `BlackHole.draw`): velocity eased toward
  `(spot - them) * .14`, firmer as the draw grows; nothing hurts them (`BlackHole.drawing` in `harm`). They are hauled
  in only after the last block (`TAKE_AFTER`, `HAUL_TICKS`), and a latecomer's haul counts from their own arrival, or
  they'd be taken the tick they land.

### The last cut and the inrush (December 21, 2026)

The user asked for a proper cut scene of his death: whoever lands the last blow, the Space-Time user blinks in and runs
him through face to face (as he ran Peter through from behind), he grips the blade, it heats red and bursts off the
hilt into them, throwing them back; he cracks, says his last words, opens the hole, and its inrush tears things from
packs and sweeps everyone in while the film watches the island follow. Classes: `endgame/LastCut` (the server's beats),
`LastCutGeometry` (every tick and place), `LastCutPayload`, `client/hole/LastCutClient` and `LastCutFilm`,
`client/effects/setpiece/LastCutArt` (crossing, blade, heat, burst), `client/hole/WoundLayer` (shards and blood on the
body, `tools/GenerateCutWounds.java`; after the End, `endgame/BladeWounds` keeps them on through the fall), `endgame/hole/Inrush` (the torn items, `Piece.END_HOLE_ITEM`), motion in
`LastCutMotion` and `client/CutPoses`; since December 23 the shots from the burst to his kneeling in
`client/hole/BurstLens`. What it taught:

- **Add a beat to a scene by stopping its clock, not by moving every beat after it** (December 23, 2026: the other
  players run to the one the burst threw, get them up and look round at Peter and Claire). `LastCutGeometry.cut(t, tend)`
  is the cut's own clock: the film's until `TEND_AT`, still for the `tend` ticks the others take (`TEND`, or 0 with
  nobody else there), then running again. Everything of Sylar's, Peter's and Claire's reads it (`LastCutClient.beats` on
  the client); only the throw and the others are on the film's own `t`. Playing alone changes nothing. A new beat must
  say which clock it is on, and anything after the cut starts at `LastCutPayload.over()`, never `CUT_TICKS`.
- **Other players in a scene are moved by every client from the same places** (`LastCutGeometry.Run` in the payload:
  who, which place, from, to, when they arrive; `running` for where they are; `LastCutFilm.tend` to carry and turn them),
  as the throw is. The server only shows their gestures, plays their steps, and puts right whoever isn't there
  (`LastCut.tend`). Their places are tested for ground at the start: the two who kneel must be level with the wounded.
- **A throw reads by its order:** folded round the blow with the arms and legs left behind it, whipped open, over
  backward, chin tucked, shoulders down first, the legs slapped down after, then a slide. One function turns the whole
  body (`LastCutMotion.whole`), so the pose, the turn and the drop can't drift apart.
- **To show people turning to someone, put the lens where that someone stands** and let the faces come round to it, then
  cut to what they see. Shot from behind them it was three hats and two specks. And a face looked at from one side must
  not be turned to the other: the wounded one's head only turns 14 degrees to whoever is by them until they all look round.
- **A scene whose side the ground picks is two films: look at both.** `Reckoning.side` puts Peter and Claire on whichever
  side of him is more level, and the lens keeps to the other. The poses were drawn for one side only, and the first
  photographs were of the other: the one it threw lay skewed away from the lens, the back of their head to it in every
  close-up. `LastCutClient.mirrored` now turns their skew and their bend (not their hands: the hilt stays in the main
  one) toward the lens. Draw both with `--other-side`.
- **The blade and the hands on it share one place** (`LastCutGeometry.grip` and `fist`): `LastCutArt` draws the sword
  there and `BodyMotion` closes both fists on it (the animation skill, rule 6). Before, the sword stood at a fixed spot
  and the arms at fixed angles, and the back hand held nothing. The sword is also turned by a frame of its own (length
  along the blade, edge down), never `rotationTo`, whose roll changes with the way they face. And whoever it is in must
  not cover it: Sylar's claws hung over the steel and then reached onto the player's hands, so his arms are flung out
  and back, and only the one away from the lens (`LastCutClient.seenFromHisRight`) comes in, under the blade.
- **Judge shots before opening the game:** `py -3 tools/cut-stills.py` draws this scene's bodies (the mod's own poses)
  through `BurstLens` in about three seconds, for any number of friends and any of Peter and Claire
  ([previews.md](../../../../docs/agents/previews.md)).

- **A scene that protects its watchers must let them go however it ends.** They can't be hurt and have no powers or portals
  while `LastCut.watching` says so, and only the hole taking them ended it: the fight called off mid-scene left them so
  until they logged out. `EndBattle.cleanup` forgets the scene whenever the fight wasn't won.
- **A long death is saved as won from the last hit, not from the prizes.** The checkpoint stayed "Sylar, not beaten"
  until the hole had him, half a minute or more later, so closing the world meanwhile brought him back to be fought,
  with Hiro's sword already a hilt. `EndData.stage` says `VICTORY` from the last hit, and `EndBattle.resume` plays the
  rest (`dieAgain`): the cut again if the blade was whole, else straight to the hole, else only the prizes. Read the
  saved stage before making the `Encounter`, whose constructor writes its own. Test: `quittingWhileHeDiesKeepsTheWin`.
- **Who acts in a cut scene is one question with fallbacks, asked once at its start** (`LastCut.choose`): the
  Space-Time user holding Hiro's sword, else the Space-Time user with any sword, else whoever struck last with a sword,
  else the nearest with one, else nobody (then his own dying strike cracks time, as before). The chosen sword moves into
  their selected slot. Tests cover each branch (`LastCutGameTests`).
- **A death scene picks its own stage.** It used to play wherever he fell: on a pillar, a slope, the island's edge. Now
  he pulls everyone to the island's heart as the film fades in from black (`LastCut.heart` scores the ground round the
  exit portal for the whole scene, `gather` sets the watching down on `LastCutGeometry.gathered`'s marks, clear of the
  throw, the lens and Peter's and Claire's places). The teleport and its drawing share the film's first ticks, so nobody
  sees a body slide across the island.
- **Take flight off anyone a scene throws.** A thrown player whose Flight, Flame Flight, levitation or creative flying was
  still on hung in the air through the wounded pose, because a push is not a fall. `LastCut.letGo` ends all of it at the
  start, `down` keeps it ended every tick (and through the inrush), the client's takeoff guess is refused while the film
  plays, and `keep` puts the wounded one on level ground if a whole body's width of it isn't under them (`rests`),
  from the first shot they are out of. A preview of a scene like this should begin with the player flying.
- **A blade that must sit exactly in a wound is drawn, not held.** The held item's place depends on the arm pose; the
  art draws the sword itself at `LastCutGeometry.hilt`/`along` (the server places the stabber so the tip lands in him)
  and `FistsHandItemMixin` hides the held one while `LastCutClient.hides` says so. Its pose keeps both fists on the
  grip until the burst: a pose that hauled the hands back showed them off the drawn hilt.
- **The victory clock counts before the beat runs.** `EndBattle` increments `stageAge` at the top of its tick and then
  calls `cut.tick(stageAge + ...)`, so a test that loops "until the beat" must stop one tick short (`BLAST - 1`).
- **A cut scene's film owns the screen.** `DialogueScreen.hidePlayers` would have hidden the actors during his words;
  Jade's tooltip must stand down (`JadeClient`); the HUD and hands are cancelled; `HeldClient` waits to start the
  drift in space until `LastCutFilm` ends. A shot placed beside a body that a burst can throw must not be close to
  where it lands: the first photographs put the lens inside the thrown player.
- **A broken relic keeps its id.** The shattered sword is still `hiro_sword_shards` (loadouts, saves, `TimeCrack`'s
  sweep), now modelled as a hilt with a stub (`tools/generate-hiro-sword.py`, `shard_parts`) and named "Hilt of Hiro's
  Sword"; `TimeCrack.crack(server, there, quiet)` skips the shatter piece for the stabber, whose blade the art bursts.
- **A preview's fixed lens overrides every film.** `TempestCamera.fix` wins over the films, so a preview that fixed
  the camera for an earlier beat must clear it (`fix(null, null)`) before a film it photographs; and a film clock read
  each client tick can skip a value, so a preview acts on every beat between the last one seen and now.
- **Torn items are gone, and the relics are never torn.** `Inrush.tearable` skips Hiro's sword and hilt, the necklace,
  the Guide, the Inheritance Core, anchors, discs and the Dragon egg; the art flies the real item (`Canvas.item`) from
  the player's pack into the hole on `HoleGeometry.flying`, so the server's removal and the drawing agree.
- **A set piece needs both ends, and only the network says so.** `SetPiecePayload` writes `target` unchecked, so a
  piece sent with a null target encodes fine in single player and drops a real client with an `EncoderException` on a
  server (the dedicated-server check caught `Inrush.tear` called with no hole). A public helper that sends a piece
  returns early without one. And a check that gives Space-Time sets `TIME_INTRO_SEEN` first
  ([servers.md](../../../../docs/agents/servers.md)), or the city vision takes the player out of the End.
- **Whatever drags players drags them into what's on the ground.** The hole hangs over the island's heart, where the
  End's exit portal opens as he dies; the inrush's jolts pulled the dedicated-server check's player right onto it, and
  vanilla took them out (the credits, a new player object, no death logged: the old one just reads `isAlive` false and
  the hole dropped them). The jolts now stop `HoleGeometry.JOLT_NEAREST` (5) short of the spot under it, and
  `LastCut.travel` cancels any dimension change for someone still in the film. The integrated preview never showed it:
  its player was placed away from the heart.
- **A kneel needs knees.** His KNEEL (spent, down, and all through his last words) put a straight right leg out level
  in front, which read as a leg held up for no reason (the user, December 21, 2026). `SylarRenderer` now folds the shins
  with `entity/client/KneeLeg` (the story actors' knee, shared) and drops the whole body 4 pixels to put the back knee
  and the front foot on the ground, instead of sinking the torso into straight legs; CRACKING sinks into the same pose.
  Any mob that kneels on a player model takes the same leg.
- **A throw looks for room, not the first way that fits.** `LastCut.front` takes the least turn that gives a spot
  before him and the whole throw behind; failing that, the way with the most room (the exit portal's bedrock pillar
  stopped one throw at 1.6 blocks).

### Out of lives in the End, and everyone down (December 24, 2026)

The user: out of lives in the End fight means down on one knee catching their breath, said in chat in a colour of its own. Everyone
down against the Dragon: it throws them all off the End, home. Everyone down against Sylar: the same end as if he were beaten
("The ending that is undone", next). Player page: [the-living-seal.md](../../../../docs/the-living-seal.md), "Out of lives".

- **"Is this player down?" is asked of the lives, not of a flag** (`endgame/Spent.down`: in the fight's party, on its level, during the
  Dragon or Sylar, with no life left). So a life given back by the console, a rewind or the Dragon's fall (`secondWind`, `owed`) lifts
  them by itself, and somebody who logs out and in is still down. `Spent.tick` only makes the world agree with that answer: it puts
  them on their mark, sends the pose again every second, and gets them up.
- **Down is one more reason in the questions that already exist.** `Downed` (no moving, powers, guns or hands),
  `EndBattle.fighters()` (nobody aims at them, no shared move counts them), `LivingIncomingDamageEvent` and
  `LivingChangeTargetEvent` at HIGHEST. No boss move had to learn about it.
- **The fight turns on them once, from one place** (`EndBattle.tick` with `Spent.grace`): 50 ticks with nobody standing, 400 while
  somebody with a life left is at the refuge, never while someone is on their way back from a death.
- **The Dragon's outcome is a film that already existed, begun differently** (`CastOff`, `CastOffGeometry`,
  `client/hole/CastOffFilm`): its greeting run backwards on the same reel, `Plunge.stands` and `comes` for where it lands, its Gale for the
  blow.
- **The letterbox goes under the dialogue box.** `LastCutFilm.bars` drew at the usual priority and covered every word Sylar said. A film's
  bars are `EventPriority.HIGH`, as `MomentFilm`'s are (`tools/overlay-order.py` checks every one).
- **A camera under someone falling falls with them.** Hung still under the island, the lens saw specks and then nothing: two blocks a tick is
  fast. It hangs five blocks under them and goes down as they do, and the island going away is the movement.
- Check it: `tools/spent-preview.init.gradle` (`-Pspent=knee,castoff`), and `tools/ending-film.init.gradle -Pdown=true` for Sylar's; tests
  `endgame/SpentGameTests`. The console has **Out of lives, or back up** and **Everyone out of lives**.

### The ending that is undone, and somebody with Space-Time (December 25, 2026)

The user: at 1% of Sylar's health his end begins with everyone attacking him; he throws them all with telekinesis, the Space-Time user
furthest; "NO!  I will do EXACTLY what Ted Sprague did to that city 103 years ago!"; he goes off in slow motion and burns Peter, Claire
and the others to skeletons; the Space-Time user stops time at the last second, "No…", takes out Hiro's sword, goes back, stabs him from
behind, "FINISH IT!" to the one they were, and is gone (since that evening, not until the parting, below). The same whether they win or all go down. And: the Space-Time user is required
for the End battle, and if they crash or disconnect, an NPC with their look plays their part. Classes: `endgame/UndoneGeometry` (every beat
and place), `Undone` (the server), `UndoneMotion` (their bodies), `client/hole/UndoneFilm` (who is where, sounds, words' timing), `UndoneLens`
(the shots), `client/effects/setpiece/UndoneArt` (telekinesis, waves, the fire), `client/aged/BurntBodies` (flesh to bone), `TimeNeeded`,
`Understudy`. What it taught:

- **A film that undoes itself is one clock read twice.** Everything in it (bodies, fire, dust, the lens) is a function of
  `UndoneGeometry.scene(u)`: it runs, stands still, runs backwards and runs on again. Nothing is simulated, so the way back is exactly the way
  there, for free, and a paused, skipped or late-joined film is right at once. Anything with a state of its own (a particle, a cape, a
  walk cycle, `tickCount`) breaks it: `UndoneStillMixin` holds those.
- **A lead goes before the clock, not into it.** The film begins `LEAD` ticks before the last cut's 0, so `t` below 0 is all new and every
  beat, test and console skip from 0 on is as it was. The count for "how long is his death" is `before() + lead()`.
- **None of it is done to anybody.** The server puts every player on the mark they come down on, once, and leaves them there. Each client draws them
  elsewhere. Nobody can fall off, drown, be lagged out of place or stay thrown.
- **The server looks for the ground; the film only reads it.** Where each lands and stops (`Undone.furthest`, `roll`) is found by walking the
  island for a way with ground all along it, room for a body and for a lens beside it, and is in the payload. A fixed "sixty blocks out" ended in a
  tower or over the void.
- **Slow motion is a pace, not frames held back.** `moved(s)` slows everything after the blast at once, down over seven ticks; what the fire does
  is placed at beats (`WHEN`, `OUT`) so that it reaches each body at a chosen moment on any size of island (`less`).
- **Fire close up is not fire far off.** A billow big enough to read as a city's end from fifty blocks is a smooth pale wall at two. The front is made of
  billows a body's size before the lens and whoever it is coming for, with the big ones held behind it, and it keeps to the ground as the island
  falls away.
- **Down to the bone is three bodies in one place:** the skin burning away by a noise threshold, a char under it, and the vanilla skeleton in the same
  pose under that. Ash leaves along the front's way.
- **Armour burns by painting it again, not by a layer over it** (the user: "Have the heat of the explosion sear off part of the space-time users armor before
  they go back in time to stop it"). `client/aged/SearedArmor` takes the place of `HumanoidArmorLayer.renderModel` and `renderTrim` for the one who watches
  (`UndoneGeometry.SEARS` to `SEARED`) and for the one they come back as, who keeps it: each texture is painted with the holes cut out, its embers go over it
  full bright, and `AgeLayer` puts soot on the skin behind them. Holes are places on the **body** in blocks (`HOLES`, by `BodyMap`), so helmet, plate, trim
  and any mod's suit burn through at the same spots; glint follows by itself, since it only draws where the armour did. Vanilla's two arms
  (and legs) share one texture: `halves` draws the left ones apart, or both sleeves burn alike. Painted at twice a small texture's size, an ember edge reads
  as an edge; at its own size it was a chequerboard. Real items are never touched. Try others with `-Pworn=trim|leather|aerolite|radiation`.
  What another mod draws itself (the user: "Can we test with the Mekasuit from Mekanism for the seared armor?") has no texture to paint: `client/aged/BurntQuads` cuts the same
  holes out of its quads, for the one who watches and for everyone the fire takes; see [compat.md](../../../../docs/agents/compat.md), "Armour another mod draws itself".
- **Every other time they tried** (the user: "a timelapse almost in that exact area ... seeing another version of themselves, talking to another one of him ... Different
  variations of him would have different armor on, some skin burned, some of the armor burned, one with a sword broken ... 'Only one.. out of 2,473
  timelines...' then the camera would switch angles on them 'Shit.'"). `endgame/TriesGeometry` (beats, who is where and when, the fifteen looks), `TriesMotion` and
  `client/TriesPoses` (thirteen gestures), `client/hole/TriesFilm` (the bodies, sounds), `TriesLens`, `setpiece/TriesArt`, `client/aged/ScorchedSkin`. The one idea it
  all follows from: that stopped second is where every one of the timelines ends, so whoever they were in each is there too, and there is a mark in the ground for each.
  - **A timelapse is a lens that doesn't move.** One tripod for the whole of it, and only they change; it reads at once, and nothing has to be explained.
  - **A version of a player is a client-only `RemotePlayer`** (`UndoneFilm.Themself`) with their skin and other things in its slots: every layer (armour, trims, other
    mods' suits, the sword on the back) then draws itself. Fifty at once cost little because their burns are painted once for each look and shared (`UndoneFilm.look`),
    not once for each body.
  - **Quicker is quieter.** By the end they come and go every four ticks: each seam is dimmer and shorter the less time it has (`TriesArt.comings`), so it flickers in a
    small part of the picture and never flashes. Sounds the same: higher and softer, and only every other one.
  - **Say the number, then show it.** `TIMELINES` is in the line and in the ground, and a test reads both.
  - Blood and dust (the user: "like how we will have after the fall into the 2.0 world"; "when he gets done going through all the possible timelines"): `UndoneFilm.filthy`,
    asked by `LastDayGrimeLayer` (skin) and `SearedArmor` (what they wear, which the fall's own layer leaves clean). On the last of them and on who they come back as;
    not on the one that was said to, until the blade bursts and they come down in the dust, and then to the end.
    The fall's small cuts went brown and were lost in the light of the fire: wounds seen in gold light need whole runs of nearly opaque deep red, two pixels wide at
    their widest (`grime_cuts_worn`, in `tools/generate-grime.py`), and one of them down the middle of the face, where the camera looks.
  - **Twenty-one seconds more of it** (the user: "I also want to see mirages of the space time user, cuts of them talking between themselves, adding a tally mark to the ground, lines such as '395...
    didn't work' 'But if {player} kills Peter...' '... no that didn't work' 'THINK. THINK!' almost driving themselves, mad, visibly exhausted from how long they've been going at this"). The new cuts
    follow one of them (`COUNTING`, then `GONE_WHITE`: the same one, white-haired, two thousand marks later), because nobody can be seen to wear out who is only seen once. Hope is given to
    somebody else each time and taken by one who doesn't even look up from their marks: that is the exhaustion, not a slumped back.
  - **A mirage isn't a pale body, it is a bad pair of eyes:** the body twice over, thin, the two never quite together (`client/hole/TriesMirages`), further apart with every blow and as the eyes close.
    It is drawn after the fire (`AFTER_PARTICLES`, low priority), or it leaves a hole in the fire where it stands, and has no shadow. What gives them away is that they all begin to do
    what the real one does. The last of them is who they were before any of it: the one version nobody had seen.
  - **A body only a client has isn't on the ground until it is told** (`setOnGround(true)` in `UndoneFilm.Themself`), and with nothing under it `BodyRig.standing` leaves out its stance: for two days
    everyone who was meant to kneel in this film stood up straight, and only plain figures (`cut-stills.py --tries`) beside the game's own pictures showed it.
  - **A face with a fire behind it is black.** While the lens is close, the bodies are lit as if the ground gave the light back (`TriesFilm.firelit`, through `LampLitMixin`); from far off they stay dark against it.
  - **A spot a whole film stands on is chosen for it:** the End is all ledges, and a film looked at on flat ground had the scratched mark hanging over the edge of one the next time.
    `Undone.furthest` gives up as many as 18 blocks of the throw for flat ground four blocks round where they stop, and `TriesMarks` keeps every stroke on its own block beside a step.
  - **A hand on a thing that moves:** the point of the sword is on the stroke (`TriesMarks.counted`, `TriesGeometry.scored`), the hands follow it by half as much (`TriesFilm.held`), and the fists are put
    on the grip (`BodyMotion.hold`) while the body only leans. The mark is really the 395th in the list of them, moved to where there is room to kneel at it.
  - The music is written to these beats (`endgame/EndingScore`): move one and both have to move.
- **An NPC in a film is a `FakePlayer` in the level** (`Understudy`): the client draws it as any player, with the skin its profile carries, once
  `ClientboundPlayerInfoUpdatePacket` has gone out before the entity does. It is not in the player list, the party or `eligible`, never
  saved, and whatever should come to it goes to the player it stands in for (`Bearer.decide` with no stabber, `BlackHole.take`). Equipment sent before
  a client tracks it is lost, so it really holds what it is seen with. How they looked is kept with the fight (`EndData.look`) as it goes on, because
  a crash gives no notice.
- **Stopped time in a film is one short cue and then quiet** (the user: "just have it be the starting sound effect, not the music while time IS
  slowed. Then include the sound effect of them teleporting after"). `TIME_STOP` is 84 seconds of the user's own recording that only
  `TimeStopSound` can fade: played here it ran on over the rest of the ending. The cue is `TIME_SLOW_STOP`. `TIME_BLINK` is quiet (its loudest is 9 dB
  under `TIME_UNSLOW`'s) and swells for 7 ticks first: start it that much early, and play nothing loud over it. A
  film that plays its own sounds must forgive a hitch: with "a jump of over 6 ticks plays nothing", one slow frame lost the cue and left the
  fire roaring through stopped time.
- **A requirement is asked where a thing begins, never while it runs** (`TimeNeeded` in `EndBattle.tick` and `ensure`): asked every tick it would end
  the fight of whoever it was made for. It reads the ring's own switch (`PortalPact.time`), so there is one answer for both.
- Check it: `tools/ending-film.init.gradle` ([previews.md](../../../../docs/agents/previews.md)), tests `endgame/UndoneGameTests`. Its
  own switch and **Show** are on the console's Story page (**The ending that is undone**).

### "Stop time!", and nobody fights the hole alike (December 23, 2026)

The user: "Peter would shout to the space-time user after his powers are taken, saying to stop time as claire begins to fly
away, which may pan to the space-time user trying to stop it, then their powers get taken, then back to peter diving in,
then the space time user gets sucked in and everyone else"; and "one player holding onto the ground as the black hole
sucks them in, the space-time one hurt, trying to limp away, other players trying to maintain their ground". Classes:
`endgame/HaltGeometry` (the try's beats, read by the server, the body, the art and the film), `LastCut.holder` and `cues`
(who can stop time, and who is wounded), `Inrush` (`way`, `halt`, the holder first), `Reckoning.callOut`, `HaltArt` (the
clock), `LastCutFilm.shout`, `halted` and `swept`, poses `END_LIMP, END_CLING, END_DIG_IN, END_HALT` and the actor's `CALL`.
What it taught:
- **One timeline whoever is there.** The try has its place in the scene even with nobody who can stop time (he shouts to
  everyone, and the film shows the party): a scene whose length depended on a player's power would need every clock, test
  and rehearsal twice. Its length is a whole number of the hole's jolts, like everything in `ReckoningGeometry.pair`.
- **A failed power needs the moment it nearly works.** The edge of the stopped second starts out before the hole drags it back
  in. Without that the clock only appears and breaks, and nobody reads what was lost.
- **Somebody flying off through a long scene drifts, then goes.** `ReckoningGeometry.away` is her way by the clock: off
  fast, slowing to a crawl while there is still hope, and the last half in under a second.
- **A crowd has to be scattered before each of them can be filmed.** They had just got the wounded one up, hands on them, so
  every close shot had the lens inside somebody's head. The first pull throws them apart along the ring they stand on
  (`Inrush.scattered`, each on level ground of their own) while the film is on Peter and Claire.
- **The console can move a film's start to before the world began.** A young test world jumped to the hole had a negative
  start, which the client took for its "stop" (`LastCutClient.accept`): signal an ending with a field that can't be a time.
- **A player who stands still turns only their head.** The body follows no nearer than fifty degrees off, so somebody flat on
  the ground lay across the pull however the server had turned them. The film turns body and head together for every pose
  that has a direction (`LastCutFilm.fight`).
- **"Theirs first" has to hold with nobody else there.** With neither Peter nor Claire the players' own part starts at once,
  and everyone's power went before the try. The others' now waits for the clock to break (`Inrush.tick`): photograph the
  empty cast too (`-Pcast=none`).
- **The server turns a player in one tick; the film turns them over ten** (`LastCutFilm.halt`, with the same `turn` as the
  others running in).

### The tower crystals (December 24, 2026)

The user: "only two of the pillars are the harder ones out of the others and everyone has to disable the crystals. They
should heal the dragon a lot so we're forced to go break them." `SpireGeometry` (every number and shape, read by the art),
`SealSpires` (the rules), `SealboundEntity` (the guards), `client/effects/setpiece/SpireArt`, `Move.SWOOP` in `SealFight`,
the flat top's blueprint `end_spire_crown`. Player page: the-living-seal.md, "The crystals".

- **A side job has to cost more to ignore than to do.** Healing is a share of the boss's whole health, so it is worth the
  same to four players as to six. Measured with simulated players (four, netherite, half of all hits dodged) who deal about
  0.4% a second: all ten crystals left alone give 1%, and after ten minutes the Dragon had never left 100%; with them
  broken by the first minute the fight took 5 min 11 s (3 min 40 s before the rework), and six players 6 min 15 s. Mending never
  passes `phaseTop`, or a phase could be lost again, and never runs while nobody is standing or a phase turns.
- **One rule in the text, the exceptions in the place.** "Every crystal heals it" is all a player is told; the domes, the
  guards, the strand and the fuse say the rest where it happens, and the refusals (`struck`) name what is missing.
- **Splitting the party needs both halves protected from the other's fight.** `below()` is who the Dragon's own moves, its
  brood and its Shackles choose from; whoever is on a linked pillar has the guards and Spire Swoop. A new move that picks a
  target must pick from `below()` too.
- **A guard's health is counted in blows, not points.** Under a dampener some have a stone sword and some a modded one:
  `GUARD_MOST` and `GUARD_LEAST` hold every full blow between a fifth and a twelfth of it.
- **A field that a boss carries is a question, not a block.** `Dampening.dampened` asks `SealSpires.covers`, so every power's
  own refusal, message and HUD work under the dome with no pylon placed. Shots are met on their path (`meets`), and TaCZ's
  bullets, too fast for that, in `TaczLink`.
- **Anything overhead changes the ground.** `MOTION_BLOCKING` found the flat top where marks, landings and Undertow wanted the
  island under it: `EndGeometry.waveHeight` looks beneath a linked pillar's top. Check it for any roof added to an arena.
- **A way up must be found, and must not share its spot.** `SpireGeometry.liftWay` turns the updraft round the pillar until it
  is clear of the altars' own (in one world of the tests they overlapped, and an altar's carries you past the top), and it
  lifts clear of the rim's horns before it pushes in.

### Peter and Claire at his death (December 21, 2026)

The user: when Peter or Claire is there they tell Sylar what he did, then "we will first see Peter holding onto claire's
arm as she's in the air and she's the first to fly into the black hole, peter jumps in after her screaming 'NO!' then all
the other players go in". Then, the same day: "make sure it's visible of Claire's powers being sucked away and then Peter's as he
loses the strength to hold on ... the camera should zoom in on their arms, too. Different camera angles of the other
players then maybe a slow-mo scene of Peter losing grip of Claire ... particles of the end flowing into the black hole
around all of us as if it's creating wind". Classes: `endgame/Reckoning` (the server's beats: it takes the real companions out of the world
and puts story actors in their place), `ReckoningGeometry` (every line, tick and place, read by the film too),
`LastCutPayload.Company` (who came and where), `LastCutFilm.facing` and `pair` (the shots), `StoryActorEntity` poses
`DEFY, ACCUSE, BRACE, HOLD_ON, LOSING, HELD, CRY_OUT, CALL, LEAP`, `HoleWindArt` (the wind) and `TornPowerArt` with
`TornPowerLayer.light` (the powers, on players and actors alike). What it taught:

- **A scene that may have guests gets its own lengths, all 0 without them.** `LastCutPayload.words()`, `pair()` and
  `players()` are the old beats moved by the guests' time, so nothing else in the scene asks who is there.
- **Two bodies joined by the hands are solved from the hands, not the feet.** Place the clasp, hang the flyer's body
  middle off it along the pull, then measure the drawn palms in the preview (`RECKONING_PALMS`) and put the numbers in
  the geometry. Guessed ones were .29 blocks apart; measured ones hold through the slip.
- **A set piece bound to a body can hide the body.** The torn-out light ran down Claire at the end of Peter's arms and
  covered the one thing the shot was for. For a body lying along the pull the strands now leave its whole length and bow
  out round it (`TornPowerArt.strand`), thin and faint near the body.
- **Light made for a player ten blocks off is a white blob at three.** Additive gold on pale skin has nowhere to go but
  white. For the filmed actors most of the white is taken out of the body's colour, the strands' middles and beads are
  dimmer at the root, and the small bright glow on the chest is gone: the colour and the clothes both read.
- **Slow motion is the drawing's, never the server's tick rate** (that would slow everyone on the server). One curve,
  `ReckoningGeometry.lost(h)`, says how many ticks everything is held back; `moved(h)` is the time bodies go by. The
  server moves the actors by it, and the client takes it off every clock it draws from: `LastCutClient.lag` for the
  hole and the wind, `slowed(age)` for the actors' poses, `ClientArmPoseState` for the players'. Anything new in the
  film must do the same or it will run at full speed through it. (The blade's burst has its own curve,
  `LastCutGeometry.lost(t)`; `LastCutClient.lag` adds the two up.) The whole of Peter's and Claire's is 44 ticks, four of the hole's jolts,
  so nobody's fight against the pull is out of step with the server after it.
- **A real player's fall can't be slowed, so don't push them: carry them.** The burst used to throw the stabber with a
  motion packet. Slowed, their own game would still have dropped them at full speed. Now the throw is an arc in the
  geometry (`LastCutGeometry.thrown(front, land, t)`), `LastCutFilm.tick` sets the body on it every client tick (this tick's
  place and the next's, so frames between are smooth), their own client's movement packets tell the server, and the server
  only puts them right just after `LANDED` if they are anywhere else. Its gesture must go by the film's clock too
  (`LastCutClient.thrown`): on real time it fell up to nine ticks behind the arc when the game stuttered.
- **A flash made for six ticks is wrong for thirty.** Slowed, the burst's wide glow stood there long enough to show a
  straight edge where it met the ground. Keep the big one to a blink of slowed time, and what lingers smaller than its
  height off the ground. A static wide shot is also too far away for three seconds: the lens goes with the body.
- **A block's flight is wrong for a slow-motion let-go.** `HoleGeometry.sweep` hardly moves at first, so she hung at his
  fingertips; `ReckoningGeometry.wrenched` leaves at once and then speeds up.
- **Wind is dust that all goes one way.** Grains alone read as floating specks. The lines, the low sheets and a second,
  faster lot tearing past each body (`HoleWindArt.past`) make it a wind, and it needs a camera that shakes a little and
  the sound. Nothing may be drawn within a block or so of the lens (`clear`): one grain filled a quarter of the shot.
- **A shot of "a player" must pick its own side.** People stand in a row, so a fixed side view had someone's back in it;
  `LastCutFilm.clear` takes the spot whose line of sight passes farthest from everyone else. Preview it with stand-ins.
- **Actors stand on level ground with whoever they face.** `Reckoning.side` scores both sides and a turn of up to 45
  degrees by how uneven the marks are. One block down, over an edge the lens can't see, Peter looked buried to the waist.
- **The dialogue box covers the bottom third.** Aim shots with speech in them below the face (`LastCutFilm.over`), take the
  box down (`hush`) before a beat that happens at the feet, and leave the first look at a big moment empty of words.
- **A hand thrown out toward the lens hides the face behind it:** film a cry from the shoulder whose arm is down. The same
  for a grip: film it from the side of the arm that is held (her free arm hid their hands), and open on the full side view,
  because a body streaming away from the lens is foreshortened to a stub.
- **A body laid along a line already carries the look's pitch.** Vanilla adds the pitch to the head as well, so Claire's
  face turned to the ground instead of back to Peter; `StoryActorRenderer.stretched` takes it out for HELD and LEAP.

### Peter's hand on him, his wave and his way up (December 23, 2026)

The user: "once the sword explodes and the space-time player flies back, Peter would grab Sylar with his telekinesis and
then when Sylar says his final line, he will blast a wave of energy, knocking Claire and Peter back and that's when he
will rise into the sky and open the black hole". Classes: `endgame/GripGeometry` (every beat and place of it: the catch on
the cut's clock, the wave, the throw and the rise on the victory's), `Reckoning.after` and `LastCut.after` (the server),
`story/actor/RuptureMotion` (Sylar's whole body from the burst to the hole, one track instead of nine poses), actor poses
`SEIZE, GRASP, CLENCH, STRAIN, BLOWN`, `client/effects/setpiece/GripArt` (the hand, the gathering, the wave, the light
under him), shots in `BurstLens.caught` and `LastCutFilm.last`. Without Peter nobody lifts him: he kneels as he did, gets
up, and the wave and the rise are the same. (Since December 25 none of the wave and the rise is his doing: "It gets away from him", below.) What it taught:

- **Held up is a body, not a height.** Lifting him half a block with his old pose looked like standing on glass. What reads
  is the order: stopped dead with the arms and legs still going, the chest hauled up first with the head and feet left
  behind it, a swing, then a hang that is never still, with a struggle every few seconds that does nothing.
- **The one who holds has to be seen holding.** Every line Peter throws at him shuts the hand harder
  (`GripGeometry.wrung`), and one number moves Peter's fist, Sylar's body, his height and the drawn fingers together.
- **A hand from above with a disc for a palm is a halo.** `KineticArt.claw` over a villain's head made him a saint. For
  somebody held upright the far hand comes from the holder's side: fingers one over another round hips to shoulders, the
  face left clear (`GripArt.fist`).
- **What burns through a face can't be there while the face acts.** The brightest cracks covered half of it all through his
  last line. They now come with the wave (`SylarRenderer`).
- **Throw people toward the lens, and go back with them.** From the side the wave was a line on the ground with two small
  bodies in it. From behind the two of them, thrown back at the front's own speed, it is the picture of the scene.
- **A blast reaches people when its front does.** One function (`GripGeometry.reaches`) gives the tick for the throw, the
  players' flinch, the shake and the sound, whatever their distance.
- **A film skipped to its middle still has its first half's bookkeeping.** The film carried the others' places from where
  they would have run from, so after a console skip they looked at the wrong spot, heads one way and bodies another. When
  it isn't moving somebody, it now reads where they are (`LastCutFilm.tend`). `RECKONING_HEADS` in the preview measures
  every head and body against him at every line: add such a check to any scene with a crowd in it.
- **A head turned fifty degrees is a glance.** For someone watched for a minute the shoulders come round as well (`WATCHES`).
- **A hoop is still a ring, however ragged.** A lens of light at the wave was a soap bubble, and three versions of a ring round
  the closing hand all read as a circle drawn on the picture. Force that is squeezed or broken goes out as separate short
  strokes, no two alike (`GripArt.flung`, `shattered`). Hoops are for a front lying on the ground.
- **Lift somebody, and every shot made for him kneeling is wrong.** Over his shoulder he became a wall in front of whoever was
  talking, his own head cut off by the bars. Go through every shot of the talk again when a body's height changes, and give
  the number (`held`) to the shot, not a second set of shots.
- **The client never gets `MOTION_BLOCKING_NO_LEAVES`:** it reads as empty there, so `EndGeometry.waveHeight` quietly gave back
  the height it was asked with, and slabs, dust and chains sank into every step of the island. It asks for `MOTION_BLOCKING`
  on a client now. In art use `EndBattleArt.ground`, which also stays at the foot of a pillar instead of jumping to its top.
- **A client shows a pose about two ticks after the server sends it.** Where an effect leaves a hand, send the pose that much
  early (`SEIZE - WINDUP - 2`), or the light comes out of a hand still hanging at his side.

### Whoever came back answers for it, and it gets away from him (December 25, 2026)

The user, having seen the ending that is undone: "instead of the space-time user from the future stabbing Sylar THEN disappearing, he would
instead look to Peter ... 'W- what did you do?! You can't step on a butterfly…' ... 'I'm… so sorry for what is to come.  It was the only way'
Sylar would be staggered on the ground laughing as we watch the space-time user fade away"; and "when sylar blasts them back, it's out of his
control.  More cracks come from his body.  He would panic 'I- I'm not healing… why am I not healing?' ... 'Looks like no matter what happens,
I will ALWAYS haunt all of you' he cracks more, rising into the air, waves of energy coming from him til he implodes forming into a black
hole.  Claire would cover her mouth, 'HOLY-' but before she can finish the sentence, she's picked up off the ground". Classes:
`endgame/PartingGeometry` (beats and places), `client/hole/PartingFilm`, `BurstLens.parts`, `EndGeometry.WAVES` and `SPLITS`, `GripGeometry`
(the waves, the shoves, how he shrinks), `RuptureMotion`, `GripArt.aloft` and `implodes`, actor poses `AGHAST, BUFFETED, GASPS`,
`tools/generate-rupture.py`. December 27, 2026, the user: "Just change it to, 'I.. I'm so sorry...' and then they fade away out of the timeline
as they no longer exist": the rest of the old line is gone, and no beat after it moved (`HEARS`, `ANSWERS`, `SORRY`): the time is them failing to
answer. What it taught:

- **A new part goes in where the clock already stands still.** The parting is held time in the last cut's own clock, after the others have
  seen to the wounded one (`LastCutPayload.held`), so every beat after it, and every test and console skip, moved by itself.
- **The same shot can't be a face and a farewell.** Him laughing with them fading behind him hid them behind his own claws. It is two shots now: his laugh, and
  then, from where Peter stands, them going with him past them.
- **Losing control is what the body does last.** The splits come first, his eyes go to them after, and the hands after that. Thrown open on
  purpose, the same wave was a boast.
- **Cracks are thinner than a pixel of the skin.** At 64 by 64 the last pictures were white patches with no face left. At 128 (the model's UVs don't care) they
  are cracks, and he can still be seen being afraid. One picture for each of `SPLITS`, each the one before with more on it, so nothing ever heals.
- **A flash over a whole body hides what it is a flash of.** The violet that comes with every split is less than half of full, and gone in 12 ticks.
- **An implosion is seen from inside.** From far off he was a dot with rings round it. With the lens under him, everything he let go comes back in past it, and
  then the lens is thrown back as the hole opens. Nothing of the old white seam: he is what it opens from.
- **Shove people along the line the lens looks down and one is always behind the other.** The lens goes round with the two of them (`shoved`), to the side of their line.
- **What a pose hides comes back when the pose ends.** He is a thirtieth of his size as he goes in, by the frame his death's motion draws; that motion ended two ticks before the server took
  his body away, and he stood in the hole again, whole and unhurt. The renderer draws nothing of him from `HOLE_OPEN`. Look at the ticks on both sides of every hand-over between two ways of drawing a body.
- **The server and the film say the same about a head.** Peter's and Claire's eyes were lifted to him on every screen while the server went on sending "level", so whichever came last won. `Reckoning` sends the lifted
  eyes too, and keeps them on the hole until it has hold of them.
- **Cut someone's word off on the action.** Her hands, the word, and the cut to the side view four ticks into her being lifted, so the move carries over the cut;
  the box goes with her.

## Containment Failure: reusable patterns

The Wither (`wither/`: `RiftWitherEntity`, `WitherMoves`, `WitherGeometry`, `WitherArena`, `WitherEvents`; art in
`client/effects/setpiece/WitherArt` and `WitherFloorWave`; body in `entity/client/RiftWitherModel`; score in
`tools/generate-wither-music.py`). Rebuilt in November 2026 after the user called the first version "low quality and
nothing like Cataclysm": a scaled vanilla Wither in an empty 81-block disc with hairline effects and a muddy score.

- **A boss is a body first.** The rebuild's biggest win was a real creature: `RiftWitherModel` is a hierarchical model
  (yoke, stretching IK necks, hinged ribs, clawed arms, a tail with follow-through) whose bones end exactly at
  `WitherGeometry`'s anchors, posed by keyframe curves (`k(t, ...)`) on synced action age, and drawn with two emissive
  layers (eyes and star; fractures that brighten each phase). Scaling a vanilla model up never reads as a boss.
- **Give a large boss actual motion and a combat rhythm.** `WitherGeometry.chain` picks range-sensitive phase chains;
  `WitherMoves.tickMotion` moves the body over several ticks with collision substeps, fixed endpoints and a
  once-per-fighter hit set. A blocked descent must not damage the unreachable marked floor.
- **Make the room's counterplay visible in the warning.** Ribbreaker sweeps the real body along its lane when the windup
  starts (`WitherMoves.warn`); if stone is in the way the warning draws a burst glyph there, so baiting it into a pillar
  is something a player can plan. A hovering boss is snagged by any 1-high block, so the generator keeps rubble against
  pillar plinths and remains at the wall's foot, never loose on the fighting floor.
- **Real floor, no entities.** The rolling pulse lifts the actual floor blocks in a ring (`WitherFloorWave`, a
  `RenderLevelStageEvent` renderer reading the running `WITHER_PULSE` pieces), each by `WitherGeometry.lift`, the same
  height the server's hit uses, so "jump it" is honest. One-off chunks (slams, crashes, the death's ribs) are
  `QuakeDebrisEntity`, which never removes or places a block.
- **A body passing through a breach.** The breach's near-black fill is drawn after entities, so whatever is behind its
  plane is hidden from the front; the renderer also shrinks the body by how far its feet are behind the plane
  (`RiftWitherEntity.gateDepth`, synced gate position and yaw; `RiftWitherRenderer.size`). The same pair does the
  summoning-site swallow and the arrival out of a tear over the dais. The tunnel behind a breach recedes away from the
  camera, so it has depth from either side.
- **"Too easy" is a numbers problem first.** The first rebuild looked right and the user still called it too easy: 440
  health (25 s at the damage cap), 6 to 14 a hit, 11 attacks in 37 s, a 2.6 s slump after every chain. The harder pass
  (`WitherGeometry.castWindup`, `restScale`, `spentTicks`, `damage`) raised health to 720, roughly doubled damage with
  +15% a phase and Wither II, cut windups 14% and 26% in later phases, made every third bite, rake, slam and charge a
  feint that holds its coil (synced as `ACTION_WINDUP`, so the warning and the pose still fill exactly to the hit),
  added combos through the chain (`quickFollow`: tether into bite, a missed charge turning back), and reached 18 attacks
  in the same 37 s. Measure attacks a minute and damage a hit before and after, and test the feints and combos.
- **A boss bar built from the boss** (Bosses'Rise; the Wither's first, Sylar's and the Living Seal's on December 21,
  2026). `client/PaintedBossBar` is the one subscriber to `CustomizeGuiOverlayEvent.BossEventProgress`: it asks
  `combat/BossBars.of(name)` whose bar it is (by the name's translation key; common code, so `BossBarsGameTests` asks
  it too), cancels only those, and draws a generated frame, the channel filled in the phase colour with notches, a pale
  trail easing down after a hit, the glow map tinted the phase colour (pulsing), and the name centred above; a painted
  bar takes 60 pixels, so anything placed under the bars asks `PaintedBossBar.height` (`TimeHeldClient` assumed 19).
  Each boss is one `Style`: `WitherBossBar` (bone shaft, rib teeth, three skulls), `SealBossBar` (crystal blade, wings,
  the Seal on its chest, knot sockets lit from `EndClientState`, sparks riding the rings), `SylarBossBar` (a watch's
  works and a pocket watch with a ticking second hand; in the End the Seal's star in his case, its rings round it).
  Textures come from generators on `tools/bar_canvas.py` (`generate-seal-assets.py`, `generate-sylar-bar.py`; the
  Wither's own predates it); never paint a PNG by hand. What it took: **a bar named with a literal is invisible to
  the key lookup** (Sylar's two bars and the End's were built with literal names and renamed only on their first
  update), so every boss bar gets a translation key from construction. **A prefix can catch a bar that isn't
  the boss's**: `wither.heroesevolved.` also matched Claire's hostage bar under the Wither's and drew her a second bone
  bar with skulls; `BossBars` excludes it and the test keeps it vanilla. **An emblem has to read at 2 GUI pixels a
  line**: rings over a soft round void read as a spoked wheel (wrong for the Seal, which must never hint at Sylar's
  gears), so the Seal's rings sit on a dark scaled keel instead; light (Sylar's Inheritance rings) is drawn after the
  frame's outline pass, or every gap over the sky gets boxed in ink. Preview: `tools/boss-bar-preview.init.gradle`.
- **Minions a boss throws should land where the warning said.** Bone Brood flies each wither skeleton on the shared
  `WitherGeometry.spewArc` with its AI off and invulnerable, sets it down exactly on its mark, then turns its AI on
  (`WitherMoves.Spew`); the art draws the same arc. Every summoned body is tagged (`WitherMoves.BROOD`): drops and
  experience are cancelled, its own skulls pass it by, it crumbles after 30 s, and a cap per party plus a per-phase
  cooldown (`RiftWitherEntity.broodReady`, skipped in the chain when not ready) keep the floor from flooding.
- **A dragged actor needs its chunks.** The summoning-site Wither is pulled several blocks; force the 3x3 chunks round
  the breach while the encounter runs, and give the intro a watchdog on the arena clock so a stalled actor still
  leaves the breach usable (`WitherArena.tick`).
- **Fake players are not in the level's list.** The first detonation looped `level.players()` and missed every game-test
  fighter. Area effects that must reach the whole fight ask the boss's party too (`RiftWitherEntity.everyone`).
- **Time an encounter on its own clock.** `WitherArena.clock` advances once per `tick`, so the exit's opening, the
  knock-downs and the close can be stepped in a test by calling `tick`, which game time can't be.
- **Server reads don't wait for sync.** `exposed()` read synced state that only updates on the next tick, so a crash on a
  move's last tick looked unexposed; on the server it reads its own fields.
- **A death scene can end the fight with a set piece.** Thrash, ribs burst, rise and swell, drink the room in, detonate
  (`WitherMoves.deathTick`): `WitherArena.blast` knocks every unshielded player flat with the Last Day's `DazePayload`
  (blackout, ringing, blinking awake) and holds them down; a raised shield facing it or a `NuclearShields` power holds.
  The exit tears open where it died while they are still down, and the prizes are thrown out of it.
- **Test whether the counter can physically be used.** `anchorGlassHasRealReachableOpenFaces` casts an actual
  player-height block ray from all four sides of each pylon to its heart. It caught a brick under the cradle that
  blocked two of the four faces.
- **Powers answer locks through one table** (`combat/BossLocks`, November 25, 2026). The user's rule was that a boss is
  beaten with powers, not a sword. Each phase is built from locks (`WitherGeometry.locks`): the Star Ward and its
  skulls; the mending brood, the feeding hearts and the Hunger Mark; the discharge, the open star and the hearts. Every
  power has a key with a role, a strength and a channel: its **hits** count more against the lock's target
  (`hitFactor`: plain weapons half, a power's blows in full, a strong key 2.5x), an **aimed** use answers it
  (`BossLocks.used`, called from `AbilityUseService` after every successful use, finds the `Lockable` the player
  looks at), its **kit** already does it (anything that `setOwner`s a projectile returns a skull), or a use in the
  moment (**timed**: `usedWithin`) avoids the blow. The fight, the glints (only the local player's power's keys)
  and `everyPowerHasAStrongAnswerInEveryPhase` all read the table. The Guide listed each power's answers too, until
  the user made the book's boss chapters Isaac's paintings only (December 19, 2026): the glint is where a player learns them. That test caught two
  gaps at once: Hydrokinesis with nothing strong in phase one, and a Mark with only one role.
- **Lock targets are real entities, not blocks.** Glass in a pylon could be broken only by powers that break blocks.
  A `HungerHeart` is a `Monster` with no AI in `c:bosses` (so it can't be frozen, lifted or embedded), so every power
  that hits creatures hits it. It handles its own health (no invulnerability frames, a per-hit ceiling), tells
  the boss in `heartBroken`, and is drawn by the boss's aura (`NoopRenderer`) from a synced bit field (`HEARTS`).
- **Curses are real effects** (`ModItems.HUNGERING`, listed in `BossLocks.curses()`), so milk and every power that
  clears effects lift them as well as the aimed cleanse.
- **A gate makes a lock a lock.** Taking only a quarter of each blow is just a slower fight. The ward also refuses
  any blow that would take the Wither below seven tenths (`WARD_GATE`), like Helvar's health gates. Heals never lift
  it back into a beaten phase (`mend`, `phaseTop`).
- **Finding a fake player near a lock.** Game-test players and other mods' fake players are not in the level's
  entity lists. `BossLocks.Party` lets a boss hand over its own party (`RiftWitherEntity.everyone`), so a cleanse
  aimed at an ally finds them.
- **Lock tests wait for the pocket.** Entity queries in a freshly forced chunk return nothing for a few seconds,
  so an aimed answer or an ally search right after `enter` finds nobody. Those tests run at tick 100.
- **Stage aimed answers from the ground.** A preview that placed the player in mid-air saw them fall a block
  before the use, which turned their aim 13 degrees off a heart (the window is 11). Set the feet on the floor, then
  aim.
- **A solid crystal is dark at night.** `Canvas.shard` lights solids by the sun, so a heart drawn in the SOLID pass
  alone read as a grey lump under the Ossuary's night sky. Draw the same shard again in the GLOW pass as lit glass.
- **More ways to fight, faster** (November 25, 2026). The user wanted it faster and more creative, and noted that
  players arrive with strong gear from other mods. Four moves joined the bite, rake, beams, rain, pulse, hook, charge,
  slam, spires, brood and discharge: **Breach Step** (a gap closer: it falls into a tear and comes out of a second
  one past its focus, facing back; `RiftWitherEntity.step` sets `GATE`, so the renderer's existing shrink-behind-the-plane
  draws it coming through), **Tail Reap** (a low full circle answered by a jump; `atItsBack` makes a fighter hugging
  its back meet the tail first), **Bone Cage** (a hold that any power use breaks, `BossLocks.lastUse`; its three
  mouths follow) and **Starving Well** (a moving hazard that pulls and collapses). Chains are three or four moves, rests
  and slumps are shorter, side heads fire half again as often, and a far fighter is reached by a step, not a walk.
  `fasterPaceNeverCutsAWarningUnderItsFloor` checks that no phase, feint or Starving pushes any windup under its
  floor.
- **Gear-proofing is three rules.** Caps as fractions of its health (5% a blow, 2.5% a second) stop one-hit kills
  whatever the weapon; 30% of each of its blows is `heroesevolved:star_hunger` (in `bypasses_armor`), so armour can't
  zero it; heavy blows add 5% of the target's maximum health, so extra hearts can't either. A returned skull is a
  counter and skips the per-second budget, like a backfire.
- **Gear-proofing, part two: `combat/BossGear`** (December 18, 2026), shared by the Wither, the Seal and all three
  Sylar fights. Blows × `hearts(target)` (√(max health / 20), 1 to 2.5, players only). One `BossGear.Read` per attempt
  (`RiftWitherEntity.gear`, `EndDamage.gear`, `SylarEntity.gear`, `FrozenCityFight.Fight.gear`): call `plainBlow(clock,
  raw, budget)` with the blow before the caps and the listed per-second budget, then multiply both caps by `cap(source)`;
  measure against the listed budget, never the tightened one, or the read feeds itself. Give effects through
  `afflict(target, effect, clock, fallback)` and call `tick(clock)` each tick, so an item that refuses an effect, or strips
  it within two ticks, is answered by the fallback (Wither II → `WitherGeometry.WITHERED` star hunger; Riftbrand →
  `BRAND_REFUSED` seconds of drink); `proofCount` sizes the brood (`WitherGeometry.broodCount(phase, fighters, gear)`).
  Only `BossGear.unstoppable` skips a boss's rules; `BossLocks.plain` now counts any item with attack damage, any other
  mod's damage type and any other mod's projectile as a plain blow (modded swords used to count as a power's).
- **One bad id empties a whole tag.** `ends_bosses` first named `minecraft:fell_out_of_world` (the void's id is
  `out_of_world`); the loader dropped the tag, so not even `/kill` ended a boss. `trueDamageFromOtherModsIsCappedLikeAnyBlow`
  checks both members; read `Couldn't load tag` in the run log after adding one.
- **A moving hazard drawn by re-sent pieces doubles** if a piece lives longer than the gap between sends: the Starving
  Well showed two stars until it was re-sent every 2 ticks with a 3-tick life.
- **Holding a fake player needs `setPos` after `teleportTo`.** NeoForge's fake players ignore `teleportTo`, so the
  cage's hold falls back to setting the position.
- **Staging: never cancel and start on the same server tick.** The first cage and well photographs lost their
  warnings because the preview's reset sent `WITHER_CANCEL` on the tick the move started (`superseded` counts equal
  timestamps). Reset a few ticks earlier.
- **Scale to the party's strength, not its headcount.** `RiftWitherEntity.strengths` keeps each joiner at the strongest
  they have been (`strengthOf`: awakened power or not, Power Level), re-read every five seconds so a mid-fight level-up
  counts; health and hearts follow the sum and only rise (`rescale`), while its blows (`blowScale`), warnings
  (`windupScale`, never under the floors) and side-head rate follow the fighters present. A test caught that a small
  windup bonus rounds away on a short move: check it against a clearly weaker party.
- **Every move has a floor and an end pose.** `castWindup` never goes under `floor(move)` (8 ticks for the bite,
  10 for the hook, 12 with an area mark), however fast a later phase or Starving makes it. `hold(move)` is the end
  pose before the window opens.
- **Cancellation must invalidate queued work.** `WitherArena` captures a generation when it queues the formation actor
  and rejects stale actors in `swallowed`.
- **Replace the construction before the vanilla explosion.** `WitherEvents.formed` intercepts a newly made invulnerable
  native Wither in `EntityJoinLevelEvent`; a second construction refunds its ingredients.
- **Keep retreat useful without providing a firing nest.** A sheltered return alcove behind a baffle: `sheltered`
  excludes both outgoing damage and targeting there. Release only chunk tickets the encounter took.
- **A canceled warning must stay canceled.** `WITHER_CANCEL` outlives every Wither warning; cancel on an earlier server
  tick than starting the next pose (`superseded` includes equal timestamps).
- **A ray with no entity needs an empty collision context** (`CollisionContext.empty()`), and **a broad-phase box is not
  a circular impact** (`RiftSkull.onHit` measures from each hitbox to the impact).
- **Preview after the transfer settles,** and stage tears and bodies with a fixed `TempestCamera` shot per beat
  (`WitherPreview` for the story beats, `WitherReworkPreview` for every move and the live AI, `WitherLocksPreview`
  for the locks). For close-ups of a heart, place the camera straight down one of the cradle's open faces: from a
  diagonal, the corner talons hide it.
- **A room that comes apart is one class on the arena's clock** (December 2026, `wither/Ossuary`; branch
  `wither-revamp`). `WitherArena.phase(n)` hands the phase to `Ossuary.phase`, which queues every break as a task
  on the arena's own tick count (the wall's arcs, the rib, the hide's sheets, the channels, the fissures), so a game
  test steps the room with `WitherArena.tick` and a skipped phase still breaks what it would have. Nothing is
  remembered: the blueprint puts every cell back (air included) before the next attempt, so `reset` only clears lists.
- **What breaks is marked in the blueprint or computed from the geometry class, never hand-listed.** The hide is
  `@wither:skin`, the floor's cracks `@wither:fissure`, the channel's glass, bed and lamps `@wither:channel`, `:bed`,
  `:node`; the wall's arcs come from `WitherGeometry.BREACHES` and `inBreach`, with a pier left under every rib's foot
  (`pier`), so the vault never hangs in the air. A marker's cell keeps its block: add the marker to the state the
  generator already put there (`here + ' @wither:fissure'`).
- **Break the room only where the fight never reads it.** Everything the fight or a test reads stays: the flight
  volume, the pillars' feet, the anchors, the arch with the way in, the arc behind the south pylon. The fighting plane
  stays flat: channels are glass flush with the floor over a bed that changes (basalt, froglight, lava), fissures are
  magma in place of paving, a slam's scar swaps paving for fused stone and rubble at the same height. Telegraphs are
  drawn on a flat floor and a hovering body snags on anything that rises.
- **Magma and lava as light only.** `WitherEvents.hotFloor` cancels `HOT_FLOOR` damage in the cage, and the lava sits
  under glass with stone on every side. Say so in the doc and the fight (a chat line or the look of the cracks), or players avoid them.
- **A fallen wall needs three guards.** A player who walks off is caught by the arena's own bounds check and pays for
  it (`WitherArena.fell`: a share of health through the boss's own damage type, never lethal, then the way in), so the
  fall is no free dodge; the charge's lane stops at the rim (`WitherGeometry.offFloor` in the sweep) so the body
  never ends in the void; and whatever lands on the floor as new cover (`wither_rib_fallen`) is drawn falling first
  with its footprint on the floor, hurts nobody, and moves whoever stands there just inside it (`clearLanding`).
- **A custom sky is one small class.** `client/effects/WitherSky` registers `DimensionSpecialEffects` under the id the
  dimension type's `effects` names and draws in `renderSky` with vanilla's position-colour shader (dark dome first,
  then everything else additive). It reads the boss's synced phase from the level, eased, for its tint. A shader pack
  paints its own sky over it ([shaders.md](../../../../docs/agents/shaders.md)), so nothing may depend on it.
- **A curve that leaves the wall straight up must be walked by its own length.** The vault's ribs stepped evenly in x
  along a superellipse, so the first step rose seven blocks and every rib floated four blocks above the wall for a
  month, hidden by the dark. `rib_point` now walks the curve's arc length (a table, then `bisect`). A game test now
  looks for bone at each rib's foot. Check any generated arch where it meets what holds it.
- **Photograph a room's breaks from where nothing stands in the way.** The first shots of the wall falling were taken
  through a pillar, and one from inside a plinth. Before placing a camera, check the line from eye to target against
  the geometry class's pillars and anchors; `WitherRoomPreview` is the driver to copy for a room.
- **Then it fights with the room it broke** (December 2026, part 2: `Move.UNDERTOW`, `Move.VAULT`). A move that needs
  the room in some state asks one `...Ready()` on the entity (`undertowReady`: an arc of wall has fallen;
  `vaultReady`: the hide is shed, nothing is still falling, a marked rib stands within `VAULT_NEAR` of its focus) and
  the chain gives way when it is false (no rib, so it slams; no gap, so the chain's next move), like `broodReady`.
  New `Move` values go at the END of the enum: a warning's seed carries `ordinal()`.
- **A force that lasts is an impulse the client adds, never a velocity packet a tick.** The Undertow first set each
  player's delta with `hurtMarked` every tick: a standing fighter moved 3.3 blocks in three seconds and could neither
  walk against it nor jump, because every packet replaced their own steps. `network/ImpulsePayload.push` sends a small
  vector the client adds to its own motion; the same numbers then dragged a still fighter 9.2 blocks in the real
  client (`WitherRuinPreview` measures it with no keys held), and walking, jumping and flying all still work. On the
  ground a steady push of v a tick drifts about 2.2 v a tick; in the air nothing slows it (about 11 v), so the air
  gets its own share (`UNDERTOW_AIR`). The server keeps what it asked of each player (`RiftWitherEntity.dragged`) for
  tests, since a fake player never moves. Mobs have no client: add to their delta on the server.
- **A pull's shelter is one test the server and the drawing both ask.** `WitherGeometry.lee` is the real collision
  ray (stone within `UNDERTOW_LEE` between the feet and the gap, at the knee or the chest), and it takes a `Level`, so
  the art asks it of the client's own level and a wall a power raised counts with no extra code. `WitherArt.flow`
  samples it along forty rays to the gap every ten ticks; the streaks skip the pockets, and the points where open air
  meets a pocket are joined ray to ray into a thin outline. Drawn as a bright dash per ray, the same data read as
  litter on the floor; joined, it reads as "stand here".
- **Who a pull spares is the lock the discharge already has** (`BossLocks.key(p, Lock.UNBLOCKABLE)` in
  `WitherMoves.tideShare`): a brace takes a share, a dodge or a stop used within `UNDERTOW_GRACE` takes all of it, and
  the flash is the existing `WITHER_SPARED` piece. No new table and no second question.
- **A warning that crosses the whole room is outlined at full length on its first tick.** Vaultfall's band first
  filled from the rims as a faint wash: from the floor it could not be seen until half the windup was gone, and one
  pillar hid the rest. Both edges are now bright from rim to rim at once, and only the fill and the rungs tell the
  time (`WitherArt.vaultBand`). The hooked rib glows overhead with a thread from the claw, but the floor mark is the
  one a fighter reads.
- **What falls is drawn by the function that hits.** `WitherGeometry.vault(z, t)` is the rib's curve,
  `vaultFallen(age)` how far it has dropped and `vaultLands(z, x)` the tick each length strikes. `WitherMoves.tickFall`
  hits a fighter when the bone reaches their height and throws debris at each length's own tick, and
  `WitherArt.vaultfall` draws the same lengths. The real blocks leave when the windup ends (`Ossuary.tear`, by the
  `wither:rib` marker the generator writes) and the scar is placed when the last length lands
  (`Ossuary.vaultLanded`), so blocks never cover the drawing.
- **Dust is many small puffs, not a volume.** Soft clouds four blocks across at alpha .55 along the landing line drew
  as grey tents over the floor. The Wither's other clouds stay under 1.5 blocks and .45; the fix was small short
  puffs each side of the line.
- **A move that spends the room needs the room's status to say so.** `Ossuary.status()` counts the ribs pulled down
  beside the stumps, so the admin console's live line shows what cover is left, and `WitherRuinPreview` checks the
  fight against that line.

### Claire in the cage (December 18, 2026)

Once the way back is won, Claire hangs in a cage over the dais and the Wither drinks her life to heal ([claire.md](../../../../docs/claire.md)).

- **A hostage is a second bar and a lock, not a second boss.** `ClaireCage` is one helper the Wither ticks
  (`RiftWitherEntity.claire`): a `ServerBossEvent` for her life, a `StoryActorEntity` in the cage, and a
  `ClaireSpool` that is a `BossLocks.Lockable` on the existing `SHIELD` lock, so every power's answer already in the
  table breaks it. No new key table, and the hearts' rules (sheltered refusals, plain chip caps, returned skulls)
  apply as written.
- **Heal from what the blow took, not what was swung.** The drink first owed `amount` from `hurt`, before the boss's
  armour: it healed more than the blow cost (`WitherGameTests.claireHangs...`). It now owes the health actually lost.
  A drink is also capped by her life and by the top of the phase (`mend`).
- **Harder must stay fair.** Her fight gives fresh lives once (`ClaireData.refresh`, `BossLives.set`) and caps a
  rematch's tier (`CLAIRE_REMATCH_CAP`), since a re-fight with her in it is forced on players who won already.
- **Displays for a set piece that must not save.** The cage is `Display.BlockDisplay` parts built from NBT
  (`CagePart`, `shouldBeSaved` false, centred by translating `-turn * size / 2`), cleared by tag on reset
  (`ClaireCage.clearLeftovers`), so a crash never leaves a cage in the Ossuary.
- **Pack a hostage's state into one synced int.** `RiftWitherEntity.CLAIRE` carries held, cut, life (7 bits), drinks
  and the spool's health; the art reads it, and the multiplayer check's `story` step reads it on a real client.

### The chapter's title over Claire's fight (December 22, 2026)

The user: "for the wither fight to save Claire: Volume One, Chapter Four, Fight or Flight", and "Make sure in the Wither
cutscene it shows Claire trapped at the top in her cage". `wither/WitherTitle` decides who sees it and holds the boss,
`ChapterFourGeometry` has every place and time (both sides), `cutscene/ChapterTitles` plays it.

- **A title that opens a fight holds the boss's arrival, not the fight's start.** `RiftWitherEntity`'s arrival branch asks
  `WitherTitle.holds(this, t)`: at 0 until the film reaches the dais, so its landing happens *in* the film, and at its last
  tick until everyone has seen or skipped it, so it never speaks over the card. Everything after is the same fight.
- **People come through a breach one at a time.** It waits five seconds for whoever stands by the breach outside
  (`WitherTitle.WAIT`), lets late ones into the rest of it until the lens reaches Claire, and after that they are simply in the
  room. Nobody already fighting is ever taken out for a friend who hasn't seen it.
- **Something hung high needs two shots in the one move: close, then wide.** Claire's cage hangs 26 blocks over the dais, 47
  degrees up from where the party stands: too far to know her by, and cut off by the letterbox. On the way `TitleMove.focus`
  turns the lens squarely to her and narrows it to 15 degrees (at 24 she was a red dot), from as high as it can stand, so
  the cage's floor doesn't hide her. The last frame is by the floor with a 70-degree lens: their backs, the Wither, the card
  and her cage, all in it. `ChapterFourGameTests.clear` measures both.
- **Plan a lens over real blocks before filming it.** The first path went by a broken pillar that filled half the picture for
  three seconds. The blocks are on disk: a blueprint is text, and a preview's saved world has the rest (`region/*.mca`), so a
  forty-line ray caster in Python showed every shot of a path in seconds, and matched the photographs.
- **Measure the pace, don't guess it.** `TitleReads` (game tests) counts how long the lettering is wholly in the picture (three
  seconds at least; both titles have over four) and how fast the lens turns (never over 50 degrees a second: at 59 the turn
  up to Claire was a swing). It caught a path whose points were at different heights, which ran the lens off the words.

## Sylar's Collection: the classes

| Class | Job |
| --- | --- |
| `story/sylar/SylarEntity` | The boss and the story's actor in one: a fight after `begin(party, refight)`, an actor that scenes move by hand otherwise (`scenePose`, `actor(true)`, `foldAway`). The rules (caps, falloff, idle heal, leash, party scaling), the phases, the cases, Claire's gift and the death scene |
| `SylarMoves` | Every move as a `Move` record (windup, cooldown, the case it draws on, `start`, `pulse`, `land`, `cancel`), the moves still landing after their windup (the ring, the hand, the dashes, the reel, the slab in flight) and the Appraisal hold |
| `SylarGeometry` | Every position, reach and timing the server and the art share; each windup is its telegraph piece's length |
| `CollectionArena` | The pocket dimension: building it, the party in (`open(holder, story)`) and everyone home, the lights, the pillars, outcomes, prizes |
| `SylarStory` | How you meet him: waking at the configured Power Level, the watch list (old names, three gifted villagers named lazily, the listed players), the prisoner's paced talk, the stiff release lever, his cell opening on its own after `daysInCell`, and a name crossed out at nightfall for each sighting owed |
| `SylarStalk` | Once he is out: when each listed player is next watched (Power Level gate, days apart, quiet, one at a time server-wide), which kind of sighting by act, the record per player (`SylarData.Stalk`), the duel's turn, the End's head start, studied page and emptied pages, and moving old worlds on (`migrate`) |
| `SylarSightings` | The sightings themselves: one at a time, him as an actor who can't be hurt, every way to catch him (a long look, a blow, a touch, a telekinetic hold, a read, a Dampener round), and the two outcomes, spotted or studied |
| `SylarFriend`, `Nicknames` | The friend up close: walking to you, asking for an item you carry (taking it when thrown), mining natural stone and ore with a player's swing and break time, small talk; the casual name a friend types (`Nicknames.of`) |
| `SylarUltimatum`, `ClockworkCharge`, `client/effects/setpiece/ChargeArt` | The Ultimatum: a village named by coordinates, a clock that always leaves time to walk there, his clockwork or a collar on a hostage (or the lie), every answer to it, a real blast that the village rebuilds, a hostage taken |
| `radio/RadioVoice` | His words (and a friend's voice) over the frequency a listener's Simple Radio set is tuned to, as a real broadcast |
| `SylarDrain`, `SylarGrip`, `network/SylarGripPayload`, `client/SylarGripView` | "Too fast": once per player, after their Power Level first passes `sylar.drainToLevel`, a time in their active play, then the first moment they are home (or homeless, or an hour overdue), alone and quiet; he walks up as a Company agent (`wear` of `COMPANY_AGENT`, notebook in hand), knocks at the door (`Canvass.door`) or walks to them, talks as Agent So-and-so, drops the act in the morph plates mid-dialogue (`Dialogue.rename` to Sylar); anyone else close is thrown back (`SYLAR_SHOVE`, chat "you'll be next") and everything aimed at him is sent back (`struck`, `impact`, `effect`, `SYLAR_BACKFIRE`); then the lift by the throat, the talk (naming who he has drained, who is next, who isn't there yet), the drain back to the Level, the release. `SylarGrip` holds the shared timing and the held body's path; `SylarGripView` drives `DazeView` (held, eyes on him, choke) from it; `SylarArt.drain` draws the rings coming apart |
| `SylarDuel` | The duel on open ground: finding dry land near the player, the brass ring, the talk, his kit from `GiftedMobs.bestow` steered by `GiftedMob.direct`, knockdowns instead of deaths, the yield at half health, the rematch |
| `SylarMimicry`, `telepathy/MindVoice`, `network/VoiceConsentPayload` | A friend's real voice while he wears their face: opt-in twice (server switch and the speaker's own consent), the last minute kept in memory only, played to one listener with a metallic ring |
| `LevelFive` | Where he was kept: a pocket dimension built once from `level_five`, the hatch in Cell 3, the lift, the glass, the list's signs, the prisoner, protection |
| `SylarData` | Saved: the story's stage, the list and who has heard what, the hatch, visits, wins, each fighter's way home, what they dropped in the hall; and `holds(power)`, which asks the past's own records whether a story case is full |
| `SylarEvents`, `SylarCommands`, `SylarVoice`, `RepairTicketItem`, `SylarsWatchItem` | Hooks (charged swings, the story's clock, login/respawn safety), operator commands (`next` moves the story a step), the paced voice (and `sayNow` for scenes), the re-fight's way in, the first-kill reward |
| `client/effects/setpiece/SylarArt`, `client/sound/SylarMusic`, `entity/client/SylarRenderer` | The schematic telegraphs and the room, the phase loops, the poses |
| `tools/draft-the-collection.py`, `tools/draft-level-five.py`, `tools/generate-sylar-music.py`, `tools/generate-sylar-items.py` | The blueprints, the theme, the item icons |

## Reusable patterns from the Collection

- **Bring the boss with a mystery the player solves, not an item that arrives.** The first version left a ticket in
  the player's pocket at Power Level 8; the user didn't like meeting him that way. Then he was a prisoner who is
  helpful through his glass while the names on a list by his cell were crossed out one a night; that came too fast,
  too. Now the prisoner and his list stay, his cell opens on its own after some nights, and names are crossed out only
  as he watches people (one for each sighting, below), so the player works out who is doing it over weeks. It gives the
  foreshadowing days of play, reasons to travel (guarding a listed villager spares them a night), and the reveal its
  weight. Keep an item (the Repair Ticket) for re-fights only. The story's lessons are in
  [story-and-scenes.md](../../../../docs/agents/story-and-scenes.md) ("the prisoner and the list").

- **Make the room's machines the boss's move list.** Each case holds one power and powers one move; while a move winds up,
  its case is open and breaking it backfires. Players who learn the room take the boss apart, and the fight gets easier
  as they play well. A case he isn't drawing on mends at once (`pollCases` restores the glass), so nobody can strip the
  room in the first ten seconds. Poll the blocks each tick rather than listening for clicks or breaks: a fist, an
  explosion, a lever thrown by hand or a power's block-breaking all count the same.
- **Put what the boss takes from a player somewhere the party can reach.** Appraisal's stolen power goes into an empty
  case that stays open; breaking it gives the power back. A theft becomes a room objective, not a timer.
- **Let the story's outcomes show in the room.** Claire's and Sprague's cases are full or dark by asking
  `NightThreeData.podKept()` and `AvenueData.grayNeverSaw()` directly (`SylarData.holds`): one question, one place, no
  copy of the past to keep in step. A dark case changes the fight (no second life; a light that fails and leaves him
  spent) and the reward (the ledger's pages).
- **One telegraph primitive per shape, in one art language.** `SylarArt.assembleRing` and `assembleLine` (parts flung
  out and up, sliding in, ticks appearing at half built, a fill growing, a click of light as the last part seats) cover
  most moves; the rest are a hand, a wedge and rays built from the same parts. Every new move costs a few lines.
- **Put a carried number in the piece's seed, not its scale.** The client clamps scale to 0.05..64; a colour index, a
  progress-and-struggle pair or a 12-bit case mask rides in the seed (`SetPiecePayload.sendSeeded`).
- **Draw cover from the client's own world.** The light's rays are clipped against blocks on the client
  (`SylarArt.clipped`), so the shadows behind the pillars and the rubble are exactly where the server's
  `seenFrom` check spares people.
- **Thrown terrain with vanilla display entities.** Hurl lifts nine `Display.BlockDisplay`s (never saved) out of the
  floor and flies them on a fixed arc; landing turns them into rubble that becomes cover. Cancelling puts them back in
  the pit. Copy `SylarMoves.Chunk`.
- **The per-second cap must not undercut the per-hit cap.** With both as "remaining allowance", a 4% per-second cap
  made every hit 4%. The first hit in an empty window may take the per-hit cap; after it the window holds the total.
- **A charged hit frees a held player too.** The Appraisal hold isn't a windup, so `breakConcentration` is called when
  he is casting *or* holding someone.
- **Clear the target's hurt cooldown before a boss move lands** (`hurtFoe`): two of his moves landing a tick apart are
  two blows, not one swallowed by invulnerability frames.
- **Keep a hook that freezes the boss in place for tests and previews** (`still(true)`, `holdOff`): his moves still run
  when started, and nothing walks him off his mark between scenes.
- **Fill the boss bar at once.** A bar refreshed every ten ticks starts empty; `begin` adds the party immediately.
- **Hand back what fighters drop.** The hall is rebuilt every fight, so drops would be lost: `LivingDropsEvent` stashes
  them in saved data and they come back on respawn or login.
- **Music as the game's music.** `SelectMusicEvent` picks the phase's loop while the local player is in the hall
  (`SylarMusic`); a stinger plays on a phase change and the last chord on his death, then silence. The three loops share
  tempo, key and length (24 bars at 68 bpm), made by importing the story and Last Day generators' synthesis.
- **Followers from the gifted system, bound to the room.** Echoes are vindicators given a case's power with
  `GiftedMobs.bestow` (UNCOMMON, evil, tagged `FOLLOWER` and `ROLLED` so nothing re-rolls them), so their moves,
  telegraphs and sigils are the gifted mobs' own. Each is bound to its case: while it walks the case counts as open
  (`SylarEntity.open`), and breaking it fades the echo and takes the power, with no backfire. Count them by the party
  (`SylarEntity.echoes(phase, fighters)`), keep them on the floor and on a fighter (`tickEchoes`), and discard them with
  the boss (`remove`).
- **Sync what the room lets you break.** The `OPEN` mask (drawn on, stolen, or with an echo out) is synced so the art
  edges exactly the breakable cases in gilt; a player should never have to guess which glass will hold.
- **Power combos treat a boss as a big hit** (the phase-threshold finishers and `Takedowns.PhaseFinishable` were
  removed in December 2026). A boss in `heroesevolved:combo_unheld` keeps fighting while the combo plays round it and
  takes the blow through its own `hurt` caps; nothing in the boss needs to know about combos.
- **Test fixtures in the boss's package.** `SylarCollectionGameTests` reads package-private state (`safeHour`, the moves'
  weights) and runs with `py -3 tools/test.py story/sylar` (with `SylarStalkGameTests`), which compiles the root test
  helpers too.

## Reusable patterns from the stalker and the duel (December 2026)

The user found the first version (he came up behind you, snatched you into his hall and could kill you away from
your things) "silly": too fast, too often, and a death you couldn't walk back from. What replaced it:

- **A villain who watches before he fights.** Sightings start at Power Level 4 (`sylar.noticePowerLevel`), come days
  apart (`sylar.minDaysBetweenSightings` and `maxDaysBetweenSightings`), only to a quiet player (Overworld, 200
  calm ticks, not asleep, possessed, in a dialogue, the prologue or the bunker) and one at a time server-wide. They climb in acts gated by Power Level (4/7/10) so a new player
  meets the watcher and a strong one meets the stopped moment. The duel waits for both a count of sightings and Power
  Level 12. Pace by days and gates, never by chance per tick: a per-tick chance clumps.
- **Every sighting can be caught, by powers as well as eyes.** A long look (a spyglass shortens it), a blow, a touch,
  a telekinetic hold, a telepath's read (`ShapeshiftSuspicion.read`, the same question disguises answer) or a Dampener
  round all count. Caught or not, the sighting counts and a name is owed at nightfall, so the threat moves on either
  way; catching him buys something later (the End's head start), letting him study you costs something (his opening
  prism). A watcher that can't be answered is just a cutscene.
- **Nobody dies away from their things.** A blow that would kill in the hall or the duel is cut to leave one heart
  (`LivingDamageEvent.Pre` at LOWEST, `setNewDamage(health - 1)`), the player is knocked down (blind, slowed, ignored
  by `SylarEntity.counts`), and then sent home with everything and a minute of Weakness. A `LivingDeathEvent` at
  HIGHEST cancels any death that slips through, except a source that bypasses invulnerability (`/kill`, the void),
  which must still kill. Copy `CollectionArena.knockOut` and `SylarDuel`'s `down`. Down means flat: the server forces
  `Pose.SLEEPING` every tick while down and sends the Wither's `DazePayload` (its client lays the body down too), and
  every way out (getting up, the yield, closing time, a cancel, a server stop) stands them up again
  (`SylarDuel.standEveryoneUp`). Vanilla doesn't sync a forced pose, and other clients work a remote player's pose
  out again (or take it only from the server, which never sends a forced one), so onlookers saw the body standing.
  `motion/LaidFlat` fixes it for every caller at once: it watches each player's forced pose on their tick and tells
  those tracking them (`LaidFlatPayload`), and `client/LaidFlatClient` puts both the forced pose and the pose back each
  tick. Just force `Pose.SLEEPING` as before. A fake player has no player tick: whatever drives it calls
  `LaidFlat.check` (`SylarStalkPreview` does for Mara, and checks the onlooker sees her flat, then standing).
- **A line he speaks in a friend's name uses their display name** (`worn.getDisplayName()`), not a plain literal:
  hero teams are mirrored onto coloured scoreboard teams (`team/HeroTeams.COLORS`, cyan first), so an ally's name
  shows in their team colour, only the name, exactly as their real chat does. A blue whole line was wrong.
- **Find fighters through the party, not the player list.** The duel kept its downed and reeled players by UUID and
  looked them up with `getPlayerList().getPlayer`; a fake player (a preview's stand-in, another mod's) isn't in that
  list, so its knockdown dropped the tick after it began and it stood up in the ring. `SylarDuel.member` checks the
  party's own `ServerPlayer`s first.
- **A talk before the fight stands everyone within the dialogue box's reach.** `Dialogue` ends a talk once its viewer
  is more than 10 blocks from the speaker (in 3D); the duel first set the party 17 blocks from him, so the talk closed
  on the next tick and the fight began with nothing said. Then 7 blocks across still failed in the test, where he stood
  8 blocks higher: find the party's footing near his height, not the site's (`SylarDuel.FACE`). A test that checks
  `talking()` on the tick the duel begins can't see this: check a few ticks later (the duel test's first step).
- **Check a yield threshold on the landing blow, not only on tick.** Gifted mobs heal out of combat
  (`GiftedMob`, 1 health every 10 ticks after 200 calm ticks), so a test or a slow party that brought him to half and
  then waited watched him heal back over the line before the tick check ran. `SylarDuel.yields` runs right after a hit
  lands, on tick and in the test hook (`woundTo`).
- **Keep a borrowed gift directed until the body is gone.** The first yield called `direct(false)` as he rose: the
  next tick the Mythic gift, no longer directed and at half health, turned unbound (a burst, a dark sky, raiders
  answering its call) in the middle of "Not yet. Not here." `SylarDuel.win` leaves it directed; the yield test checks
  that nothing unbinds and no raider comes.
- **A join hook that turns strays away must know the real one first.** `SylarSightings.join` cancels any held
  creeper that isn't the running sighting's, so `creeper()` must set `s.creeper` *before* `addFreshEntity`; the other
  order turned every creeper sighting away the moment it began. The photographs caught it; a test now does.
- **The villain's powers are the gifted mobs' kits.** The duel bestows Telekinesis (MYTHIC) with `GiftedMobs.bestow`
  and picks each move itself with `GiftedMob.direct(true)` (Space-Time, Flight and Shapeshifting moves from
  `MobMoves`), so every telegraph, sigil and counter is the one players already learned from gifted mobs. No copy.
- **An operator's fight costs no ticket.** `CollectionArena.open(holder, true)` skips tearing the ticket and narrates
  "taken"; `operatorRefusal` asks only "can it open at all?", while a player's `refusal` adds the story's gate (the
  End won, or an old world's Collection win).
- **Another person's voice needs two yeses and no disk.** The server switch and the speaker's own client consent
  (`VoiceConsentPayload`, default no); the last minute of their encoded frames lives in `MindVoice`'s memory only and
  is dropped on logout, on a no, or with the switch. `SylarMimicry` publishes a snapshot once a second because the
  voice thread reads it. Played to one listener only, with a tell (a metallic ring).
- **Hooks for tests and previews:** `SylarDrain.begin(player, true)` brings the drain now (`dueNow`, `forget`,
  `cancel` too), `SylarStalk.show(player, kind)` starts a chosen sighting, `SylarSightings.hurry`
  ends one either way, `SylarDuel.skipTalk` and `woundTo(fraction)` jump the duel. The preview
  (`tools/sylar-stalk-preview.init.gradle`) uses a `FakePlayer` stand-in as the friend (`ContainmentPreview.standIn`).
- **An off switch stops every stage, not only the start.** `sylar.enabled` once stopped only his waking and the
  Tickets: an awake or released Sylar still crossed out names and came for listed players. Every stage now asks
  `SylarStory.enabled()` (nights, visits, a visit already on its way is called off, the lever, the operator's Next),
  and the admin status says he is switched off. A boss or event with a config switch asks one such question in every
  tick and trigger, and a test switches it off mid-story (`SylarCollectionGameTests`).
- **A disguise is caught by what it gets wrong, not by walking up to it** (Trello #241). The first friend waved from
  far off and walking up gave him away; the user wanted him to walk, chat, ask for items and mine "normally". Now he
  comes to you (`SylarFriend`), and is caught by the real friend coming near, a blow, a read, a Dampener round or
  saying his name in chat. He types as a friend would (lower case, `waasssuppp`, a typo) and never says a whole
  username (`Nicknames.of`: `888noah888` is `noah`, `EgglessEggsalad` is `egg`), with one line too carefully
  punctuated as the tell. Mining is a player's: the swing every few ticks, `destroyBlockProgress` each stage, the time
  a player with that pickaxe takes (`breakTicks`), standing at the face first (`footing`: the photographs caught him
  swinging from 4.5 blocks off, across the player), only `minable` blocks (natural stone or ore, no block entity, not
  `PlayerBuilt`, no fluid beside it), and only where mobs may grief. A body that slid instead of walking needed
  `aiStep`'s `updateSwingTime` and the crouch pose synced (`SylarEntity`).
- **What he wants, said in his own voice.** The wiki's Sylar is a watchmaker who must be special and takes what he
  understands. The prisoner says it on visits 2 to 4 (`prisoner.goal.*`), and every Studied sighting adds what he
  learned about that power (`SylarSightings.studyKey(power, studied)`: a first look as a watchmaker, then what he
  wants with it), with a pair of lines for every power and for none. A test checks every key exists.
- **An event that sends players across the map promises them the time.** The Ultimatum's clock is the straight-line
  walk at 4.3 blocks a second, a third again for ground, and 45 seconds, clamped to 1.5 to 6 minutes
  (`SylarUltimatum.deadline`); a test walks every distance from 160 to 1,100. Pick the village only within that reach
  (`NEAR` to `FAR`), and hold its chunks (`VillageTickets.hold`) from the moment it is named.
- **Speak the threat only once the place is real.** He names the village, then waits for it to tick (up to 30
  seconds) before saying what is there, so the claim can name a real villager by profession and the charge is set on
  real ground; if it never loads he says "another time" and the sighting ends with nothing counted.
- **Every answer to a ticking thing is one branch of one tick.** `SylarUltimatum.tick` asks, in order: dampened,
  wet (`isInWaterOrRain` or `HydroService.soaked`), held still (`Mercy.held`, minus carried: carrying it away is the
  point), slowed (`VillagerMeltdown.slowed` scales the pace). Blows go through `struck`: fire or a blast sets it off,
  lightning or an electrokinetic stops it, a source with no entity is ignored (a cactus is no answer), anything else
  takes five seconds off. It is a Mob only so it can take blows and be carried; it can't be killed
  (`hurt` returns false) and discards itself when it isn't the running one (`owns`), so a restart leaves nothing.
- **A failed save must cost something real and be put back.** The blast breaks blocks only through
  `EventHooks.canEntityGrief`, never `PlayerBuilt`, a block entity, a fluid or the bell; it notes the site with
  `Rebuild.note` first and `Rebuild.begin`s it after (or `drop`s an empty one), so the village rebuilds over two days.
  Gone off more than 20 blocks from the bell, it counts as saved.
- **Teach it like any village trouble:** `Trouble.SYLAR` on the emergency band (its brass flare, its call, its
  `PowerAnswers` rows and `anyone` line, each built from `SylarUltimatum`'s constants so the words can't drift), and
  the lie is the one with no call: that, and a telepath hearing it, is how it is found out.
- **A held `ServerPlayer` goes stale when they respawn.** Death and the End's return make a new `ServerPlayer` on the
  same connection. The Ultimatum held the told player's old body: the lie checked its frozen death spot, and the bar
  kept updating it after the new body's removal had cleared the bar on the client, which disconnects
  (`BossHealthOverlay` doesn't check). `SylarUltimatum.respawn` swaps the new body in on `PlayerRespawnEvent` and takes
  the old one off the bar first. Anything that holds a player across a death does the same.
- **A story beat that holds a player in the air (December 2026, "too fast").** The Last Day's snatch taught it: the
  client moves its own body along the path (`client/SylarGripView` sets `DazeView.held`/`heldAt` every tick from
  `SylarGrip.held`, the same function the server uses), and the server only puts the body back if it drifts more than a
  block off it (`teleportTo` with relative rotation, so the view never snaps), zeroes its motion and fall distance, and
  marks `Airborne.moved` each tick so the floating kick lets them be. Whatever else drives `DazeView` must clear only
  what it set: `LastDayArt` used to clear the grip fields every tick outside the Last Day, so it now remembers whether
  it was the one gripping. While held: no damage (`LivingIncomingDamageEvent`), no powers (`PowerRules` asks
  `SylarDrain.held`).
- **A one-time visit waits on the player's own play, then on a moment.** `SylarData.Drain.due` is in the Mastery
  ledger's active ticks, not game time, so a player away from the keys never brings him closer; once due, he tries
  every second for a moment that is right (`SylarDrain.ready`: quiet, on the ground, nobody within
  `drainAloneBlocks`, no conversation or Company visit; `placed`: at home, homeless or `OVERDUE`), and a moment that isn't sets a short `TRY_AT` instead of spending the visit. `done` is saved for
  good and `resetStory` leaves the drains alone: only an operator's Forget lets him come again. **A time counted in a
  ledger goes stale when the ledger is reset:** a power wipe (`PowerWipe`, an operator's reset) puts active ticks back
  to 0, and an old `due` made a player wait out all their earlier play again. `SylarDrain.stale` forgets it once
  they're back under the Level, or once it is further off than `drainMaxMinutes` could set. A talk that waits on
  the player gets a patience limit (`PATIENCE`, then `Dialogue.interrupt` to the ending) and the whole scene a hard
  limit (`LONGEST`), and walking out of the box only skips to the drain.
- **A disguised visit is a borrowed shape plus a scene that walks him (December 2026, "too fast").** He wears
  `ShapeshiftForm.of(COMPANY_AGENT)` (the Shapeshifting client draws the stand-in, with his own held notebook copied
  on), and the actor's own tick steps aside while `SylarDrain.actor()` is him, or `tickActor` stops his navigation
  every tick. Creatures used to change shape with no animation (`MorphClient` only made transitions for players); a
  creature's `wear(form, true)` now plays the same plates (`renderCreature` hides the body while they're shut and swaps
  shapes at `SWAP`). The box changes speaker mid-talk with `Dialogue.rename` (the name rides on every page; the portrait
  is the entity, so it shows whatever it looks like now). Anything that breaks the act early goes through one
  `dropAct(lead)`: it interrupts the talk if one is open, else starts one, and the unmask folds him close first if
  he's out of `Dialogue.REACH`. Walking up has stuck detection (no block of headway in `STUCK` ticks: step close,
  still disguised, within `TALK`: the grip's own `spot` is 4.5 to 8 blocks off, and talking from there failed its test
  whenever the walk stalled): gametest ground 18 blocks out was walled off and he walked for a minute.
- **Reflecting "everything" is three hooks.** Blows reach `SylarEntity.hurt` (sent back as thorns damage, capped to
  leave a player `SPARE` health), shots `ProjectileImpactEvent` (cancelled, turned round at the owner, re-owned by him
  so it can hit them and can't hit him again), harmful effects `MobEffectEvent.Applicable` (`DO_NOT_APPLY`, then given
  to the source or the shot's owner). Each draws `SYLAR_BACKFIRE` from where it met him to whoever sent it.
- **Lowering a Level is safe because points follow the highest one.** `SkillTreeData.Build.highestLevel` keeps the
  points earned, so a drop never strands spent points, and the climb back can't pay them twice. Learned nodes are
  never stripped; abilities above the new tier simply lock until it is reached again.
- **Move saved stories on once.** `SylarData.VERSION` and `SylarStalk.migrate`: a world whose cell was open starts its
  listed players at their third sighting; one where he was beaten keeps its winners' duel won and its gifts given back,
  and lets him out again unless the End is already won.

## Sylar's second fight, in the frozen city (December 2026)

A boss fought in a story scene's own world, not a pocket arena: the way back's frozen city (`story/sylar/
FrozenCityFight`, `FrozenCityMoves`, `FrozenCityGeometry`; player doc [sylar.md](../../../../docs/sylar.md), "The
second fight"; build notes in [time.md](../../../../docs/agents/powers/time.md), "Sylar's second fight").

- **A second fight for an existing boss is a mode on its entity and a fight class of its own.** `SylarEntity` gained a
  `FROZEN_CITY` flag: its own AI step returns early and `hurt` hands every blow to the fight class, which owns the bar,
  the caps, the locks and the moves. The hall's code was left alone; nothing branches on "which fight" except those two
  doors. Copy this for any re-use of a boss in a new place.
- **A fight in a story's world borrows the story's rules instead of an arena's.** No pocket dimension to rebuild: the
  places are three grounds in one geometry class (`ground`, `anchor`, `within`), a leash per phase steps him back
  through smoke, and every block his blows break is remembered and put back with the city's own rebuild when everyone
  goes home.
- **Bound a story world by its hazard, not a box.** The first build kept the party in a box and fought phases 2 and 3
  inside the held blast; the user wanted the whole city open and the blast off limits. The world's edge is now only the
  drawn city, and the blast's dust burns, shoves back and sets back anyone past its drawn edge (`WayBackDust`, edge from
  `WayBackMoment.dustEdge`, one number for server and drawing); the grounds sit outside it and the leash steps him out
  of it too. A boss's long-range move that fell on "ground zero" now names where its blow lands (`anchor(3)`) and counts
  sight, not distance.
- **Phases that move the fight move the party too.** At each change everyone on their feet is taken through smoke to a
  ring round him at the next ground (`FrozenCityGeometry.ring`), mid-transition, while nothing can hurt him; anyone who
  must stay (the holder) stays.
- **Down, not dead, needs three rules:** a grace before "everyone down" ends it (`ALL_DOWN_TICKS`), the one who could
  lift counting as up while lifting, and the boss going for whoever is lifting (a lift is a risk, not a free reset).
  Lifting by holding use arrives as repeated interact events: count the gaps between them and start over past a gap
  (`LIFT_GAP`).
- **A shared resource the boss can drain and the party can refund makes every opening matter to everyone.** Every
  stagger and crash refunds the holder's bar (`WayBackHold.refund`); his Reach wrenches a share of it away
  (`wrenched`); his nearness drains it faster (`pressure`). All four numbers live in `tools/balance.py`.
- **A lock on a thing in the world is a `Lockable` the aimed-power check can find.** The hanging wreckage answers
  `BossLocks.used` through `FrozenCityFight.lockables`; a glint is sent only to players whose power can answer it (one
  packet per viewer, `seed` 1 or 0), so the room tells each player what their own power can do.
- **He fights with a sword first since December 21, 2026** (the user: "feels like a Souls-like boss"). Strings of cuts he
  can't be stopped in, a breath after each, a guard everything wears, a shield and a dodge that answer him, footwork that
  never waits, greed punished with a tell: the rules and classes are in
  [story-and-scenes.md](../../../../docs/agents/story-and-scenes.md), "The second fight". The End's Sylar is to get the
  same, stronger ([todo.md](../../../../docs/todo.md)); start any new hand-to-hand boss from it.
- **A throw needs somewhere to throw people.** Through the Wall went straight away from him, which on an avenue is along
  the avenue, so nobody met a wall. `FrozenCityThrow.into` looks sixteen ways from the *victim* for the nearest building
  front with nothing before it, never back over his own head, and he wants the move more when there is one. The mark is a
  ring where they stand and a lane into the building, fixed when his hand comes up.
- **Destruction in steps, all through one door.** A body-wide ragged hole at each wall, loose blocks (`SylarMoves.Debris`)
  thrown out of it, a crater where they land, and the front over the hole crumbling from the bottom up over the next
  second, floors and all, its dust going up and its rubble lying in the road for a few seconds. The first build broke a
  tidy hole nine blocks high at most and photographed as nothing much; a gash nine wide, fourteen high and five deep reads
  as a building destroyed. Only a building's wall is a wall: a railing on the pavement once used up the "first wall", and
  the front never fell. `FrozenCityThrow.take` is the only thing that
  removes them: no neighbour updates, no drops, containers cleared first, the road never, and the patch remembered
  (`dent` merges overlapping ones) for `FractureCity.rebuild`. The test compares every block before and after.
- **Test the geometry the AI relies on, not only the rules.** The phase-two test checks that from where he presses
  toward the holder he is within the Reach and can see them; the breach's frame hides the holder from some spots two
  blocks away, which a plain "teleport beside them" test would have taken for a broken move.

## Nothing but a power holds Sylar: reusable patterns (December 24, 2026)

The user: "some items from other mods may trap Sylar - the only thing that can trap Sylar is our powers such as when a
super is used ... he can teleport out and get away from the player trying to use it to fight another one. He might launch
the player trying to use the item against him. Also note stopping time and slowing it won't work well." What the player
sees: [sylar.md](../../../../docs/sylar.md), "What can hold him". Code: `story/sylar/Meddling`, `story/sylar/Unbound`,
`time/OwnClock`; tests: `UnboundGameTests`, `InheritanceUnboundGameTests`.

- **Ask who is asking, not which item it is.** There are hundreds of capture items and no list of them stays true. They
  all end in the same few vanilla calls: `remove`, `startRiding`, `setLeashedTo`, `addEffect`, `setNoAi`,
  `changeDimension`, a cancelled `EntityTickEvent.Pre`, an attribute modifier. `SylarEntity` overrides each door and
  `Meddling.asker()` walks the stack (`StackWalker`) to the first frame that is neither the game nor a library: ours, the
  game's own, or another mod's. Only the last is refused. A new door is one override that asks `unbound.refuses(...)`.
  The walk costs microseconds and runs only at those doors, never per tick.
- **Two cheap nets under the doors.** The `c:capturing_not_supported` and `c:teleporting_not_supported` entity tags,
  which well-behaved mods read; and `EntityInteract` at `HIGHEST`, where another mod's item used on him never runs its
  code. An item's own code can do anything before it reaches a door (one test jar copied him first), so stop it there.
- **Then ask whether he can move, whatever stopped him** (`Unbound.watch`): his ticks missing for `MISSED`, his feet going
  nowhere for `NOWHERE` while his fight says he is between moves, or a flood fill from his feet finding no way
  `PEN` blocks out. This is what catches the mod nobody thought of. Give it our own holds first (`Meddling.held`, a
  Super, `TemporaryBlocks` walls, our own `setNoAi`, noted in `SylarEntity.quieted`), or he frees himself from us.
- **"His navigation is done" doesn't mean he wants to stand still.** It is also done when he has no way to go. In the
  user's pack he stood for good in another mod's fence (his path is one node long), in its fluid (no path at all, for he is
  neither on the ground nor in water) and blinded (Apothic Attributes hangs a cut in `FOLLOW_RANGE` on Blindness, so his
  pathfinder reaches nowhere). `Unbound.rooted` asks for a path to open ground he could walk to instead. Count hopping on
  the spot as standing (measure along the ground), and take cuts in follow range off him like any other (`Meddling.strip`).
- **A boss that is a list of fights needs one question about the fight he is in:** `Unbound.Ring` (who is fighting, is he
  between moves, may he stand here, where is the floor). The duel, the hall, the frozen city and the End each hand one
  to `SylarEntity.ring()`, and everything else is written once. Every target choice passes through `Unbound.prefers`.
- **The answer is a move like any other.** It plays only between moves (`Ring.idle`) unless his ticks are really gone,
  it is telegraphed, and its spot is fixed when the ring starts. It costs the trapper their place, never their health.
- **Time has him, for a second** (`OwnClock`): long enough to see him stop, so it reads as him stepping into it and not
  as the power being broken. `OwnClock.loose` is asked last in every "is this held" question, so it never runs for
  anybody else. A field remembers when it caught him; a refractory (`LOOSE`) keeps six travellers from taking turns.
- **What he can do in stopped time, others can't answer.** So he ignores and can't hurt players a friend's field holds
  (`OwnClock.spares`, `prefers`): a fight stays fair only if everybody hit could have moved.
- **A Super's hold stops his fight, not his picture.** Every fight's tick asks `OwnClock.superHeld` or
  `TemporalMobTime.advances` once at the top. `OwnClock.superHold` is the way for a Super to ask for longer.
- **A test for "another mod" has to stand outside our package.** `src/gametest/java/othermod/Traps` does: code in
  `com.jayptucker` counts as ours however it behaves.

## Lives, the last light and the Asylum: reusable patterns (December 2026, Trello #257)

Each player has three lives against the Wither, ever, and three in each attempt at the finale (`combat/BossLives`, a `Lost`
attachment copied on death). In the finale the third leaves them on one knee ("Out of lives in the End", below). Against the
Wither the third cancels the death, sets off the last light (`Piece.LAST_LIGHT`, `LastLightArt`: 15% of the
boss, a 30 s `Amplification.lastLight` for allies) and admits them to the Asylum (`asylum/Asylum`, its own dimension:
eight seeded trials in a wing drawn by `tools/draft-asylum.py`, home through the light with `PowerWipe.unmake`).
Player page: [the-asylum.md](../../../../docs/the-asylum.md).

- **Count lives at LOWEST priority, after the fights' own death handlers.** `BossLives.died` runs last and skips an
  already-cancelled death, so the End's HIGH anchor and the fights' drop stashing see an ordinary death until the third.
  Another LOWEST listener runs before or after it in an order nobody chose: one that must not see the last light as a
  death asks `BossLives.spares` (the rewind's death offer used to carry a player out of the Asylum back into the fight).
- **A rewound death gives its life back** (`BossLives.rewound`, called from the rewind's `restorePlayer` with the lives
  in its copy of the player). Something else that undoes a death should call it the same way, never set the count.
  The Asylum is entered at the next server tick (`Asylum.PENDING`), never inside the blow that felled them.
- **A cancelled death must be healed, and cancel only the deaths you mean.** `BossLives.died` once cancelled every death
  of anyone with a stay and left them at 0 health: the client showed the death screen, and its respawn (no
  keepInventory) left everything they carried behind. `Asylum.fell` now takes only the pending tick and a death inside
  the Asylum, sets health back to full and puts them at the start of their room; elsewhere a stay-holder dies normally.
- **Ask one question for "is this player fighting".** `BossLives.fight(p)`: in the Ossuary while the Wither is alive and
  not dying, or in the End's party in its arena. A death anywhere else costs no life.
- **Entities added to freshly forced chunks are not found at once.** `addFreshEntity` returned true but
  `getEntities` saw nobody for many ticks while the wing's chunks came up to entity-ticking. The greeting waits until
  Hiro is found (up to 10 s); the game test waits with `startSequence().thenWaitUntil` until all three people are found,
  not a fixed delay, which failed again once the wing grew longer.
- **A blueprint laid over itself keeps its containers.** Placing the same chest state leaves its block entity, so a
  reused wing's chest still held the last stay's stones (the test found five weights for two). Empty containers
  (`clearContent`) whenever a structure is rebuilt in place.
- **A puzzle's "lamps" are two blocks that differ at a glance, not redstone lamps.** Lit and unlit redstone lamps
  barely differed in the Asylum's bright room (the first photographs); the Lamps now swap shroomlight and polished
  blackstone, the same two blocks as the pattern they copy, and `Asylum.pull` sets them itself (levers on posts, the
  vanilla toggle cancelled). Read the state back from the blocks: it can't drift.
- **Puzzles from a seed, with a check for fairness.** `everySeedMakesFairPuzzles` walks 400 seeds: no bell twice
  running, every lamp pattern reachable and at least three pulls (five lamps flipped in threes can't make every pattern:
  pulling 0, 1, 3 and 4 changes nothing), the path crossing the floor stone by stone, and a way through every maze.
- **Hold the people's `ServerPlayer`, not a UUID** (`Asylum.HERE`, `PENDING`): game-test players are in no player list.
- **Two tests that reset the same saved data go in different batches.** Both walk-throughs built wing 0 side by side.
- **Rematches go through the boss's own health and hit helpers (December 2026).** `BossRematch` is applied where each
  fight already sizes itself: `RiftWitherEntity.rescale` and `blowScale`, `SealFight.rescale` and `blows()`,
  Inheritance Sylar's `damage.scale` and `EndMoves.hit` (stage SYLAR only: the Seal's moves go through `SealFight.hit`),
  `SylarEntity.begin` and `hurtFoe` (the Collection), and `RenegadeFight.party` and `blows()`. Each fight holds its tier
  for the attempt (only raised, like party health), and a renegade's falls back to 0 when its fight cools down. Wins are
  counted in `WitherArena.victory`, `EndBattle.startVictory`, `CollectionArena.defeated` and `RenegadeLoot.award`.
  Test: `combat/BossRematchGameTests`.
- **Only a power that teleports moves a mob through walls (December 2026).** Barry walled renegades in and they got out:
  every renegade's leash (`RenegadeFight.blinkHome`, ten seconds alone past `HOME`) teleported it home whatever its
  power, and boxing one in is exactly what makes it give up its foe (`RenegadeWits` stuck, then shunned) and start that
  clock. Invisibility's vanish and Flight's dive also `teleportTo`'d straight to the player. One question now,
  `MobMoves.teleports(power)` (Space-Time and Vibe): only those blink home (and not while nullified); the rest walk
  and, walled in, stay put and heal there. A move that relocates without that power is swept (`SpeedService.swept`, as
  blitz and skyburst already were) or needs a clear straight way (`MobMoves.clearTo`), and its strike lands only if it
  arrived. A new renegade or boss move that sets a position asks the same. Tests:
  `RenegadeFightGameTests.walledIn*`, `boxedInOnlyATeleportMoveGetsOut`.
- **Letting out means letting out someone who is in (December 2026).** `Asylum.release` always ran `home`: anyone with no
  stay was sent to their bed, healed and given every life back, and with `unmake` lost their power. The console's
  Cancel all events releases every online player, so it sent the whole server home (and moved the admin preview's
  player away from the towns it was about to merge); "home through the light" wiped a player who had never been in.
  It now returns false and does nothing unless they have a stay, are pending or stand in the Asylum, and only a stay is
  unmade. An admin "cancel" or "release" written for everyone must be a no-op for anyone it doesn't hold. Test:
  `AsylumGameTests.lettingOutSomeoneWhoIsNotThereLeavesThemBe`.
- **A boss that talks first holds the room, not the players' controls** (`wither/WitherSpeech`). Its lines go to chat on
  a fixed clock (`line(t)`), and a map of the last line each fighter heard sends a late joiner the current line at once,
  never the start. A wall (`Piece.WITHER_HOLD`, re-sent each second) pushes anyone inside back out, `hurt` returns false
  and no move starts; `skipArrival` skips the speech too, so tests and previews that skip the arrival never meet it.
- **An event seen everywhere is sent to each player alone** (`WitherTouch.show`: `PacketDistributor.sendToPlayer` with
  the origin where they stand). `SetPiecePayload.send` would show every nearby player everyone else's copy. Players in
  another dimension at the time are remembered (`AWAY`) and shown it when they come back to the Overworld.
- **A new world rule reads old saves sensibly.** `WitherData.load` without a `scattered` key counts any recorded winner
  as having scattered the light, so a world beaten before hard mode existed starts in it.

## Rewind and bosses: a fight is fixed in time (December 2026)

The user: "if a Space-time user dies during a boss fight, when they go back the boss disappears and such." Space-Time's
Rewind put back what entities save, and a fight's state lives in its own classes, so every boss broke differently. The
rule now is `time/FixedInTime` (agent notes: [time.md](../../../../docs/agents/powers/time.md), "Rewind and bosses").
What a new boss must do:

- **Hold the player by UUID, or take back the new body.** Respawning makes a new `ServerPlayer`. The Wither held the
  dead one in `MEMBERS` and its party, so nobody was fighting and `resetAttempt` discarded it twenty seconds after a
  death rewind. A fight that keeps `ServerPlayer` objects re-joins whoever a rewind lands in it
  (`FixedInTime.landed`, which calls `WitherArena.landed`), or re-joins anyone standing in it each tick (the End,
  the duel). Outcomes credit the live player (`WitherArena.members`, `Encounter.live`), not a stale body.
- **Don't decide anything while a death can still be undone.** An empty-room reset, an abandon, "everyone down" and
  idle healing all ask `FixedInTime.anyReturning(party ids)` first; a respawn handler keeps the way home while
  `FixedInTime.returning(id)`.
- **Settle every ending.** Call `FixedInTime.settle(level, centre, reach, name, fighters)` (or the whole-world form)
  where the fight is won, lost or called off, before prizes are handed out: a rewind can't then reach back across it
  and take the prizes out of packs, undo a put-back arena, or un-win the rematch tier.
- **A creature or prop whose state lives outside its NBT is fixed in time.** A boss (`c:bosses`) already is; a minion,
  a crystal, a knot or a scene actor that a fight tracks in a list must be answered by `FixedInTime.entity` (by class,
  tag or the fight's own world), or a rewind re-creates it as a stray. Give such a creature its own "am I still my
  fight's?" check anyway (`SealKnot` asks `fight.owns`, a `Riftwing` checks `SealBrood.wings`).
- **A fight's arena ground is fixed while it runs:** refuse `BreakEvent` in its world (the Ossuary, the hall) or add its
  region to `FixedInTime.ground` (the End's arena).
- Tests to copy: `WitherGameTests` and `EndBattleGameTests`, "Rewind". Let the cage's chunk load before recording
  (`runAfterDelay`): an entity in a section that isn't loaded yet isn't seen by the level, so a rewind never records it.

## The Navigator: a keeper in a sealed dungeon (December 21, 2026)

`dungeon/NavigatorEntity`, fought in the freighter's last hold ([dungeons.md](../../../../docs/agents/dungeons.md)). The
smallest full boss so far, and the one to copy for the other nine keepers: one entity, one geometry class shared with the
art, one fight object (`Freighter.AfterHold`) that owns her and takes her away when the room ends.

- **One idea names every move:** she steered by a compass, so each is one (a needle that stops on you, a rose with one
  safe point). A keeper takes hers from the relic.
- **The lock is things anyone can hit.** Four coils, broken by a fist or a power alike, are what every power opens; until
  one breaks, only 30% of a blow gets through.
- **A new mob that uses the player's space must ask the place first.** Her Drift and the Endborn's fold go through
  `Dungeons.mayReach`, or they would step out behind a shut gate.
- **Light where she stands,** or she is a silhouette with purple eyes in every photograph.

## The Director at Noonday: reusable patterns (December 2026)

The new world's last fight (`turning/`: `NoonFight` the stages and rules, `NoonMoves` his eight moves, `NoonGeometry` every
place and number, `NoonMirror` the locks, `DirectorEntity` the body; art in `client/effects/setpiece/NoonArt`, bar in
`client/DirectorBossBar`). A man with a lens on a staff in a real, generated courtyard: no arena is built for it. Player page:
[the-director.md](../../../../docs/the-director.md).

- **A fight in a place that was generated reads the drawing's own coordinates.** `NoonGeometry` holds points of
  Noonday's drawing, and `OutpostStructure.Site.point` turns them into the world whichever way the building faces.
  Nothing is measured from the ground up, and the preview's cameras use the same numbers.
- **The lock is also the cover.** His mirrors shield him, so they must be broken, and their shadows are the plainest way out
  of his biggest move, so each one broken is one hiding place fewer. Neither rule needs explaining twice: the
  warning ("get into a mirror's shadow") teaches the second.
- **A move that must be seen can be beaten by not looking.** The flash asks only for the player's head to be turned: cheap to
  build (`blinded` compares the look with the way to the glass) and unlike anything else he does.
- **A warning belongs to the move that drew it.** A lane stayed on the ground after a blow broke the move off, and
  players dodged nothing. `NoonArt.stands` asks each mark, every frame, whether he is still in its move; marks for a move
  that repeats (his last phase's second lane) have to be told so (`d.moving` again).
- **A boss that is a `Monster` is everybody's enemy.** His own guards shot him from the first second, because they shoot
  monsters near them. Give his people one question that spares him and what is his (`Meridian.own`), for their targets and for
  their bullets, and have the preview print every blow to a boss that isn't a player's: the photographs only showed him
  flashing red.
- **His people hold back while he fights alone** (`NoonFight.truce`, his first phase and everything outside the fight), so
  the first phase teaches him and the second adds them.
- **After the kill comes the thing it was for.** The push (two rings, any power, two powers far better at it) is the ending;
  if it is lost, the next try starts there and not at him.
- **One fight, told twice.** Volume Two's story put him in the way of the chapter's end (`NoonFight.Why.STORY`) and kept the fight for worlds without it. What differs is asked in one place each: `open` (no
  dome, mirrors lit from the tower), the words, and what a fall costs. **A boss who bars a story can't be lost to:** whoever goes down is carried out of the gate and walks back in, so nobody waits at a bed
  and nobody can come straight back while the rest are fighting (`breath`).
- **Test a fight by its own clock.** `NoonFight.step()`, `hold`, `castNow` and `next` let one test play eight moves, three
  phases, his death, the push and the finish in a single tick. Two traps: entities added to chunks forced in that
  same tick can't be found by a search of the level (wait 20 ticks), and nobody ticks a test's player, so `isCrouching()` needs
  `setPose`.

## Guynorman, changed: reusable patterns (December 2026)

Volume Two, Chapter Two's fight (`guynorman/`: `GuyFight` the parts and rules, `GuyMoves` his nine moves and what stands about, `GuyAct` every act with its length,
`GuyGeometry` every number, `GuyPiece` what can be struck by itself, `GuyAnswers` what one power can do and another can't, `GuyRig`/`GuyMotion` the body; art in
`client/effects/setpiece/GuyArt`, body in `entity/client/GuyRenderer`, bar in `client/GuynormanBossBar`). Player page: [guynorman.md](../../../../docs/guynorman.md). Sketches:
`tools/effect-sketches/guynorman.html`.

- **One rig for the server and the screen.** `GuyRig` places every bone from the pose; the server asks it where a lit blade is, the renderer draws from the same call, and the sketch's
  model has the same bones. So a blade is struck where it is seen, and the fist lands where the hand is. Give a boss with a reach this before anything else.
- **What stands about is data on his own entity** (`GuyThing`, one synced list): a hanging blow, a slab, a blade in the ground, a patch. Somebody who walks in late sees all of it, and
  nothing is an entity but what can be struck (`GuyPiece`, invisible, a creature so every power reaches it).
- **"It happens twice" is one field** (`again`) on the thing that lands, and every move uses it. The second landing goes past nobody's memory: the mark fills again while his hand closes.
- **An act is either his or done to him** (`GuyAct.his`), and everything he had up ends in one place when he is stopped (`GuyMoves.lets`). Each new weak window came free.
- **The table of locks first, then exceptions.** `BossLocks` alone gives every power an answer to his blades, the cold and the split. `GuyAnswers` holds the few things that are one
  power's own (a slowed split, a fist sent back, lies). Make the page's table from what the code does, never from the brief: half of the brief's rows had never been built.
- **Slow a thing on the server and hold its picture.** The slowed split only moves `began` on; the client's pose stops at its last open frame (`Math.min` in `GuyMotion`), so nothing jumps
  back and forth.
- **Asleep needs shut eyes.** A body that lies still with its eyes open reads as dead or as a bug. His lids are boxes of the head in `tools/generate-guynorman.py` (`lids`), drawn only while `GuyEntity.asleep`
  says so (`GuyMesh.draw`, `shut`). And lie him so that his face is to be seen: a film that looked at him asleep had four seconds of his elbow.
- **Who he was and who he is have one head.** His face in `tools/generate-guynorman.py` (`FACE`, `HEAD`) and in the sketches' `guynorman-model.js` is a copy of `guynorman.png`'s, hair and all.
  Draw his skin again and all three change, with the row his eyes are in: the lit eye and the lids are placed by it.
- **A blow in two halves** (one past armour) must ask between them whether its target is still in the fight. Somebody carried out by the first half was killed by the second.
- **`SetPieceClient` skips its pass while nothing is live:** art that reads an entity instead of a payload needs its own `live()` there, or it draws only when something else does.
- **A held player's view zoomed in** with their speed: whatever holds players with a speed modifier goes into `SpeedCameraEvents`.
- **Testing:** `steps` in `GuyFightGameTests` moves the fight's own clock (`ahead`) and lets him do only what the test asks. A test's player doesn't die by themselves (`FakePlayer.die` does
  nothing): post the death with `CommonHooks.onLivingDeath`.
- **Filming four players without four games** (`uitest/GuynormanFilm`): server players with no line to anywhere, moved by the script, and thrown by reading the speed a blow gave them.
- **The same boss, out for something else, is a head on the same fight** (`GuyErrand` going from door to door, `GuyKite` winding in a mast's light): it only answers "what next", what a blow does to its own
  count, and what becomes of whoever goes down. Everything he does with the arm, its answers and its drawing came with it. `GuyFight.visits` is all the fight knows: he can't be beaten then.
- **Teach the trick where it can't kill anybody.** At the third mast he fights with nothing but the blow that lands twice, and says so out loud, before the night it counts.
- **Judge how long he keeps a hold by both ways of breaking it.** A blow and a power at the mast's foot fill one count (`GuyKite.slips`), so a group with no fighter and a group with no power to spare both get him to let go.

## The lighthouse's keeper: reusable patterns (December 2026)

Volume Two, Chapter Two's dungeon boss (`keeper/`: `KeeperFight` everything he does, `KeeperAct` every act with its length and how open it leaves him, `KeeperGeometry` every number,
`KeeperLamp` the light, `KeeperRig`/`KeeperMotion` the body; art in `client/effects/setpiece/KeeperArt`, body in `client/KeeperRenderer` and `KeeperMesh`, bar in `client/KeeperBossBar`). Player page:
[the-lighthouse.md](../../../../docs/the-lighthouse.md). Sketches: `tools/effect-sketches/keeper.html`.

- **One rule, asked once.** He sees what his light touches, he can reach whatever it touches, he knows nothing else. `KeeperFight.looks` is the only place that asks who is lit, and every move begins from its answer. Ten powers got
  an answer of their own for nothing: late light (Redshift), no light (Shade), a lie or a copy in the light (`BossAnswers.lies`, `bodies`), light sent back (Worldwalking, Aurora).
- **A light that moves is one small record.** `KeeperLamp` is where it looked, how fast it turns, how wide, how bright, and since when; both sides work out where it is now from the level's clock. It is only sent when it
  changes, so the beam on the screen and the beam that strikes are the same one.
- **A miss is the reward.** Every blow lands where the light *had* them, so whatever puts the light in the wrong place leaves his arm in the boards and him open. No move needed a weak window of its own.
- **Take the boss's own weapon through the parts:** on its foot, in his arm, and out. Each part keeps the rule and moves the light, and the last one hands it to a player.
- **He isn't killed.** `BossGear.unstoppable` and the last blow both go to `falls`, and the film (`reborn/Morning`) takes him from there. The room is won when the film ends, so nobody walks through it.
- **A seat, a stair and a film:** the first cut of the ending sat him over the open stairwell, and stopped because the driver had him `staged`. Look for the nearest whole floor (`Morning`), and have a film clear whatever the
  preview set.
- **A boss lit from behind** by his own lamp is a black shape. `KeeperRenderer` gives him the light that falls on him from the lens, and a dark room a little of its own (`LightBlock`s at the glass) until he puts it out.
- **For previews:** `stage(true)` (he thinks of nothing by himself), `stands` (him, the lamp and its turn, at once), `cast` and `nextPart`. The tests use the same four.

## The Signalman: reusable patterns (December 2026)

Redshift's dungeon boss (`signal/`: `SignalFight` everything he does, `SignalAct` every act with its length and how open it leaves him, `SignalGeometry` every number, `Aspect` what his arm says, `HangingBlow`, `Steps` and `Passing` what hangs,
`Rescue` the end of it, `SignalRig`/`SignalMotion`/`SignalPose` the body; art in `client/effects/setpiece/SignalmanArt`, body in `entity/client/SignalmanRenderer` and `SignalMesh`, bar in `client/SignalmanBossBar`). Player page:
[the-nine-fourteen.md](../../../../docs/the-nine-fourteen.md). Sketches: `tools/effect-sketches/signalman.html`.

- **One rule for both sides.** On red nothing arrives and on clear all of it does: his blows, the train, and everything thrown at him. So the quiet half of the fight is when both get ready, and a player's best move is the boss's own rule. What hangs is
  one list a kind (`Hung`, `Steps`, `HangingBlow`), and `clears` lands them all.
- **What was saved up needs its own cap.** A second's worth of blows landing in one tick met the per-second cap, and filling the red was worth nothing. `SECOND_CAP * OWED` for what hung, for `LANDS_FOR` ticks, and the ordinary caps otherwise.
- **Give each blow away with one thing that is always in the same place.** His arm says red or clear and never lies, so whoever learns to look at one arm can read all of it. In the second part he has two arms, one a half of the hall.
- **A clock that isn't his.** In the last part each dip brings the train on, hard hits make it dip sooner, and leaving him alone steadies it. The race is against what he is holding, and it tells who he is before anybody says it.
- **An ending with nobody to hit** (`Rescue`): some hold, one runs, and each more pair of hands is five seconds more. Alone, or with nobody who has the power, it can still be done by anybody, slower. Nothing in it kills: when he slips, whoever is out stays out.
- **An all-down that puts the part back** is a film of a second (`caught`), not a death: the light goes through everybody and they are at the start of the part.
- **Cut his last words before the next part's first** (`Speech.cut`): "Leave it lit" was still in the box while seven people had to be carried out.
- **For previews and tests:** `stage`, `cast`, `nextPart`, `Rescue.left` and `Rescue.saves`.

## From the retired fights

The Watchmaker's and the lightning duel's lessons now live in the skill's own rules (the arena, moves and fight rules in
[SKILL.md](../SKILL.md)) and in [kit-design.md](../../../../docs/agents/kit-design.md). Two are written only here:

- **Read the swing record on every hit**, or one charged swing carries over to the next (`SylarEvents.SWINGS`, set
  before the swing resets the attack meter).
- **Foreshadowing in the world must put everything back**: change only block states you can restore, queue each
  restoration, and restore everything on server stop.
