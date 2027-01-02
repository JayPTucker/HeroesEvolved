# Gifted mobs and village incidents

The world's mini-boss layer as built (`gifted/`, `village/VillageIncidents`). What the player sees: [gifted-mobs.md](../../../../docs/gifted-mobs.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../../AGENTS.md).

## Reusable patterns from gifted mobs and village incidents

- **An exception to "powers belong to people" is a mark on the mob, not a wider type check** (Trello #257, hard mode).
  `WitherTouch.roll` runs first in `GiftedMobs.join` (natural Overworld spawns of the `wither_touchable` tag, once the
  world's `WitherData.scattered`), sets `GiftedMobs.TOUCHED` and then `bestow`s with origin `TOUCHED`; `mayCarry` accepts
  a mob with that mark, so the gift survives every reload while a gift on any unmarked zombie is still taken away. An
  Epic touched monster calls its own kind (`GiftedMob.follower`), not raiders. Test: `WitherTouchGameTests`.

Only villagers and illagers can carry a power (`GiftedMobs.mayCarry`; `bestow` refuses anything else and a gift saved on
any other mob is taken away when it loads), with one exception: after the Wither's first defeat (hard mode,
`wither/WitherTouch`) an Overworld monster marked `GiftedMobs.TOUCHED` may; they use it (`gifted/`), a quarter of villagers whose gift wakes (`giftedEvilChance`, half until Trello #293)
turn evil and besiege their village (`Renegades`), raids get champions (`GiftedRaids`), and village events can happen
hundreds of blocks from a player (`village/VillageIncidents`). Built in November 2026. What the player sees is in
[docs/gifted-mobs.md](../../../../docs/gifted-mobs.md) and [docs/emergency-band.md](../../../../docs/emergency-band.md).

- **State on the entity, a runtime object while loaded.** `Gift` (power, rarity, side, name, origin, home) is saved in
  the mob's persistent data; `GiftedMobs` keeps a `GiftedMob` for every loaded one (made in `EntityJoinLevelEvent`,
  dropped in `EntityLeaveLevelEvent`) and ticks it from the server tick, only where `isPositionEntityTicking`. A renegade's
  siege (`Renegades.Terror`) is saved beside it and resumed on the next tick after it loads, as the meltdown is.
- **Roll once per mob, by context.** `GiftedMobs.join` marks every mob `ROLLED` and decides by what it is: a raider with
  a current raid (its wave leader, `Raid.joinRaid` sets the raid before the entity is added), a `PatrollingMonster` leader
  with spawn type `PATROL`, an illager with spawn type `NATURAL` (NeoForge's `Mob.getSpawnType()`). Villagers roll a
  dormant gift instead (`GiftedVillagers`). Do heavy work (messages, set pieces) on the next tick (`FRESH`).
- **Turning one mob into another.** `villager.convertTo(type, false)` keeps position, name, no-AI and persistence but not
  persistent data, so write the gift after; fire `EventHooks.onLivingConvert`; call `finalizeSpawn(..., CONVERSION, ...)`
  for the new mob's gear; `setCanJoinRaid(false)` so a raid doesn't recruit a renegade.
- **A renegade fights only with its gift** (Trello, November 2026). Players saw pillager renegades firing crossbows.
  - `Renegades.disarm` empties both hands and removes the goals that fight with anything else (`Renegades.weaponGoal`:
    any `MeleeAttackGoal`, the crossbow and bow goals, and goals declared in `SpellcasterIllager` or `Illusioner`).
  - A mob's goals are rebuilt every time it loads, so `GiftedMobs.join` disarms a saved renegade again.
  - With no vanilla attack goal left to walk it, `GiftedMob.close` paths it toward its foe until it is in sight and
    within `reach()` (the shortest `maxRange` of its moves, less 2, at least 4), then stops and watches.
  - Ordinary raiders (an unbound mob's followers, raid champions) keep their weapons.
  - Test: `anEvilGiftTurnsAVillagerIntoAnIllagerWhoKeepsIt`, which also reloads a copy.
- **Pacing a threat so players can arrive.** A renegade's blows on its own village are cancelled
  (`LivingIncomingDamageEvent`) except when its turn comes (`Renegades.mayHurt`, every 45 s), and its powers check the
  same rule through `MobMoves.foe`. Pace by permission, not by slowing the AI.
- **Keep a far village loaded.** `village/VillageTickets.hold(level, bell, key)` adds a region ticket (a custom
  `TicketType`, not saved) that keeps everything within five chunks of the bell entity-ticking; release it when the event
  ends. Meltdowns, sieges and raids all hold one. A restart drops it; the event resumes when a player goes there.
- **Find a village anywhere.** `VillageIncidents.find` uses `ServerLevel.findNearestMapStructure(StructureTags.VILLAGE,
  ...)` from a point a few hundred blocks off in a random direction (so it isn't always the nearest). It returns the
  village's start at y 0: once the chunk is loaded, stand it on the ground (`getHeightmapPos`) before searching for POIs,
  which are found by 3D distance. Then wait a couple of seconds for entities (`Pending.readyAt`). It returns null in a
  world without structures (the game-test world), so tests start events directly.
- **One village question.** `village/Villages` finds the bell and who belongs (near the bell, or a home, job or meeting
  place there). The meltdown predates it and has its own copy; use `Villages` for anything new.
- **A flare that never clips.** A set piece is skipped past 224 blocks, and the far plane is four render distances off,
  so `VillageArt.flares` is drawn live, and past 320 blocks it is drawn nearer the camera and smaller in the same
  proportion: it covers the same part of the sky. Use this for any marker that must be seen from very far.
- **A whole-crater carve in one tick.** `NuclearFallout.carve(level, center, radius, player)` clears the inside of a
  sphere with `UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE` (no neighbour updates: nothing inside is left) and the rim, and
  anything next to a fluid, with `UPDATE_ALL`. Measured in solid stone: radius 24 is ~30,000 blocks in 21 ms; radius 48
  (`CRATER_RADIUS`, an ordinary blast's crater, twice its damage reach) is ~235,000 blocks in 136 ms. Use it for any big
  instant hole; past radius 48, spread it over ticks.
- **Swap a body under cover.** A villager turning (`Renegades.turn`) stays a villager for `TURN_TICKS` (21) while the
  cracks climb, and `convertTo` runs under the flash `GiftArt.turn` draws at that tick. Converting on frame one showed the
  cracks climbing a pillager. Tests wait `TURN_TICKS` and find the renegade with `Renegades.turnedFrom(villagerId)`.
- **Colour that must read at noon gets a normal-blended body.** Additive crimson washed out to pink against the sky (the
  crown, the flare). Draw the coloured body in the SOFT pass and keep GLOW for rims, beads and tips; keep white cores thin.
- **Photographs:** `tools/gifted-preview.init.gradle` (`uitest/GiftedPreview`, flag `heroes.preview.gifted`) shoots the
  sigils, the three cast poses, unbound, a turn, the flare from 300 and 600 blocks, and a meltdown crater in solid stone
  (it logs the carve time) into `build/gifted-preview/screenshots/`. Creative flight stops when a reset stands the player
  on the ground: start it again after every teleport into the air (`hover`), or the shots are taken from the ground.
- **Arm poses for vanilla models.** `mixin/IllagerCastPoseMixin` adds poses at the tail of `IllagerModel.setupAnim` from
  a client mirror (`client/ClientGifted`, fed by `GiftedMobPayload` on change and `StartTracking`). Uncross the arms
  (`arms.visible = false`) before posing them.
- **Tests.** `GiftedMobGameTests` (run them with the village, radiation and mimicry tests:
  `py -3 tools/test.py gifted village radiation mimicry`). `GiftedMob.land(move, target)` runs a
  move from telegraph to landing at once; `Renegades.hurry` brings a renegade's next turn forward. A raid can be built in
  a test (`new Raid(id, level, center)`, `setLeader`, `joinRaid`). Mark test mobs `ROLLED` and give test villagers a null
  gift, or the rolls make the test random. Kill a mini-boss in a test with a player's blow: anything else is capped.
- **A gift that wakes too strong is a world event, not a mob.** A storm's gift (Pyrokinesis, Flight, Cryokinesis) waking
  good may overload instead of guarding (`Renegades.awaken` asks `Overloads.wake`; calmed, it ends in
  `Renegades.guard`): a wildfire, a supercell or a blizzard round the villager, answered by reaching them. Its patterns
  are in [village-events.md](../../../../docs/agents/village-events.md) ("overloads").
- **Hostile gifts scale with the party.** `GiftedMob.party` adds half their health per extra player fighting within 32
  blocks (up to three times), transient, keeping the health share, rising only mid-fight; guardians don't scale.
- **Guardians work between fights.** `GiftedMob.idle` hands a good gifted villager to `village/GiftedWork` (each
  power's village job) and `village/Favours`; patterns in [village-events.md](../../../../docs/agents/village-events.md)
  ("gifted villagers at work").
- **A Suppressor silences gifted mobs.** `Dampening.dampened` asks `SuppressorField`, so a gifted mob within 9 blocks of
  an awake Suppressor has only its hands, the way a convoy keeps its prisoner quiet
  ([company-notices.md](../../../../docs/volume-one/company-notices.md)).
- **A siege is a Mark, and a renegade can be reached (December 2026).** Its blow on its own village lands only once its
  Mark has closed on the one it chose (`Renegades.tickMark`, `SiegeGeometry`, `GiftArt.mark`), and players answer
  the Mark in several ways (stand with them, lead them off, carry, shelter, hold the renegade). At 30% health it falters
  (`GiftedMob.falter`), and crouching beside it while it falters, is held or is spent fills a reach bar that brings the
  person back (`gifted/Mercy`; telepaths, the same power and Mimics reach faster). Company assets (`Gift.Origin.ASSET`,
  `company/Taken`) use the same reach. Patterns: [village-events.md](../../../../docs/agents/village-events.md)
  ("chained consequences and the blackout").
- **A target you set is not kept: the illager's own goals take it back.** A pillager's
  `NearestAttackableTargetGoal<AbstractVillager>` can start on any tick and pick the nearest villager, so the guard a
  siege save turned the renegade on was replaced by the villager beside them a tick later. CI failed six commits in a
  row on `standingbesidethemsavesthem`, which passed alone 40 times and failed about one full run in four. The fix is
  a `LivingChangeTargetEvent` check (`Renegades.retarget`, from `GiftedMobs.target`): once a renegade is on a player,
  only its marked villager may take their place. Hold any target your code chooses the same way.
- **A window a player earned must not heal shut.** Gifted mobs heal 1 every 10 ticks once out of combat, and a renegade
  set low by nobody's blow (a test, a hazard) counts as out of combat: it healed past Mercy's 30% line a minute into the
  reach and the reach slipped away under the crouching player (CI failed `afalteringrenegadeisbroughtback` on it).
  `GiftedMob.passives` now heals nothing while it is staggered or anyone is reaching it (`Mercy.reach > 0`). Any new
  window keyed to health needs the same guard.

## The renegade fight (December 2026, 1.2)

A renegade (`Origin.RENEGADE`) or a taken asset (`Origin.ASSET`), the gifts `Mercy.reachable` says have a person
inside, fights as a mini-boss: `gifted/RenegadeFight`, one per `GiftedMob` (`g.fight`, null for every other gift), with
every number in `RenegadeGeometry` and the move shapes the server and `GiftArt` share in `GiftGeometry`. Player page:
[gifted-mobs.md](../../../../docs/gifted-mobs.md), "Fighting a renegade". Tests: `RenegadeFightGameTests`.

- **Phases ride the systems already there.** Phase II at 65% calls `GiftedMob.unbind` (burst, horn, followers,
  signature) for any rarity and raises the ward; phase III starts when `Mercy`'s falter ends unreached (`Mercy.faltered`,
  not staggered, reach 0). The phase is saved on the mob (`_renegade_phase`) so an unload doesn't reset it. The old
  "unbound at half" rule is skipped for a fight (`fight == null &&` in `tickInTime`).
- **The ward is a `BossLocks.Lock.SHIELD` on a vanilla illager.** An illager can't implement `Lockable`, so
  `RenegadeFight` does and `BossLocks.used` asks `RenegadeFight.lockables` beside the `instanceof Lockable` scan;
  `Lockable.body()` (default `this`) names the entity for sight and the aim cooldown. Hits go through
  `BossLocks.hitFactor`; a dampener breaks it in the fight's tick, so every dampening source answers it.
- **Caps live in the fight's `incoming`,** after `GiftedMobs.incoming`'s multipliers and non-player cap: falloff by the
  attacker's distance, then the ward (a blow it takes is cancelled, so `LivingDamageEvent.Post` never fires for it),
  then the per-blow cap and the per-second ring (`EndDamage`'s pattern, slots cleared by tick).
- **Party scaling is `combat/BossScaling`, not `GiftedMob.party`** (which only counted players): a renegade's baseline
  level comes from its rarity (`RenegadeGeometry.baseline`). Blows scale by `blowScale` through `strength()`, windups
  by `windupScale` through `GiftedMob.windupOf`, which also applies the floors (8 ticks, 12 for an area move) and leaves
  `GiftGeometry.FIXED` moves alone (their marks are drawn on a fixed clock: `Piece.GIFT_LANDING_MARK`).
- **Rotation, not dice:** `GiftedMob.rotation` picks the move longest unused; `GiftGeometry.FOLLOW` pairs moves in
  phase II and up, and the pair ends in a slump (`spent(SLUMP)`), which also opens `Mercy`'s reach.
- **Every move that lands on a spot fixes it at windup start** with `g.mark(...)` and draws it (`MobMoves.landingMark`).
  `pillar_ambush` once read `g.mark()` without setting it (it fell on whatever an earlier move left there).
- **Leash to the right place:** an asset is tied to where the Company set it down (`_renegade_anchor`), not its home
  village. A test that moves a mob far from the test's chunks stops it ticking (`isPositionEntityTicking`): move its
  anchor far instead.
- **Loot that never rewards killing over saving:** `RenegadeLoot.award` runs from both `GiftedMobs.reward` and
  `Mercy.bringBack`. Firsts per power are kept in the player's persisted tag.
- **A phase change that clears effects keeps a dampener round** (December 2026, "Nullifier doesn't last as long on
  NPCs"). The fight still ticks while dampened, so crossing 65% under a round called `unbind`, whose
  `removeAllEffects` washed the round out at once; NPCs also had their own 10 s against a player's 8 s. Now one
  `DampenerGeometry.ROUND_TICKS`, `unbind` puts the round back, and Regeneration's second life asks `Dampening.dampened`
  first. Any new clear of a gifted mob's effects keeps `ModItems.DAMPENED`. Test:
  `RenegadeFightGameTests.aNullifierRoundOutlastsItsPhaseChange`.
- **The one finisher is a hook, not an engine** (`gifted/Beheading`, December 2026). The sixty solo finishers and their
  `Takedowns` engine were removed for combos (Trello #266); a renegade with Regeneration got the only one back as about
  sixty lines: `AttackEntityEvent` at LOW priority (so Cuffs and others cancel first), gated on `Beheading.open` (fight,
  power, `BEHEAD_HEALTH`, not returning), `Beheading.blade` (sword/axe tags or classes, so Hiro's untagged katana counts)
  and vanilla's attack strength; it cancels the swing and kills with `GENERIC_KILL` *credited to the player*
  (`new DamageSource(holder, player)`), which passes the caps, the chip rule and the second life (all skip
  `BYPASSES_INVULNERABILITY`) with no new flag, while loot, Mastery and the siege's end still see a player's kill.
  **Kill with a finite amount** (`Beheading.KILL`), never `Float.MAX_VALUE`: a faltering mob takes 1.25x
  (`GiftedMobs.incoming`), the blow became infinite, the absorption step's infinity minus infinity left health NaN, and
  the mob stood there neither alive nor dead (the preview caught it; the test now staggers it first).
  The open state rides `GiftedMob.OPEN` (a spare bit of the existing flags short, so no payload change) for `GiftArt`'s
  neck line; the neck is `RenegadeGeometry.neck`, read by the server's piece and the drawing. FakePlayers never
  recharge a swing: tests subclass `FakePlayer` and set `attackStrengthTicker`
  (`RenegadeFightGameTests.aRegenRenegadeLosesItsHeadToABladeAndStaysDead`).
- **Throwing a mob's real head** (`client/effects/setpiece/Beheadings`): in `RenderLivingEvent.Pre` a body with the
  piece bound hides `HeadedModel.getHead()` (restored in `Post`) and keeps that part and the renderer's texture; the
  AFTER_ENTITIES stage draws the part alone (`storePose`, zero pos and rotation, `loadPose` after) on a fresh
  `PoseStack` with `scale(-1, -1, 1)` and a lift of half a head, after the body itself is gone at death tick 20. Its path
  is a pure function of the piece (`Beheadings.head`), which `GiftArt` also reads for the blood trail behind it.

## How a renegade moves (Trello #290, December 2026)

`gifted/RenegadeWits`, one per renegade or asset (`g.wits`, beside `g.fight`), and since December 23 one per hostile gifted mob ([below](#how-everyone-else-with-a-power-fights-december-23-2026)). Tests: `RenegadeWitsGameTests`.

- **Stand where the next move reaches, not at the shortest reach.** `GiftedMob.close` stopped at the shortest
  `maxRange` of all its moves less 2, so a move with a larger `minRange` was never in range and the rotation used the
  same one or two. `wits.position` asks `wanted()` (the rotation's pick among moves off cooldown, ignoring distance)
  and walks into that move's `band` (`minRange + 1` to `maxRange - 1.5`), backing off with `DefaultRandomPos.getPosAway`
  when too close and strafing round the foe when in it (`MoveControl.strafe`, flipped on a bump; `RaidTactics` does the
  same for agents).
- **Headway, not position, decides stuck.** Progress is closing 0.75 blocks or moving 1.5 since the last check, or
  standing in band with sight. `STUCK_TICKS` without it: jump; twice that, or no path that ends within 2 blocks
  (`createPath(target, 0)`), and the foe is shunned for `SHUN_TICKS`, filtered in `GiftedMob.target()` both from the
  mob's own target and the scan (a pillager's goals set the player back as target every few ticks).
- **Nullified is a branch of the dampened return**, not a second tick: `wits.nullified(target())` with a sword
  (drop chance 0, removed by `restored()`, by `GiftedMob.falter` and by `Renegades.disarm` on reload; `nullified` is not
  called while it reels, so without the falter it kept the sword whenever `Mercy` ticked first) and `doHurtTarget` every `SWING`, or a
  run (`RUN_HEALTH`, `CROWD_SIZE`). Villagers it swings at still go through `Renegades.mayHurt`.
- **Wrecking is paced like killing.** `Renegades.wreck` runs in the siege's second tick only between marks
  (`t.prey == null`), every `WRECK_EVERY`, at most `WRECK_MOST` blocks, and not while a player it can reach is its
  target. It tears round the outside block nearest it of a house found by its bed's POI (`PoiTypes.HOME`) and keeps
  every block it took; `finish` hands them to `Rebuild.mend` lowest first unless the village `fell`. `wreckable` keeps
  out ground, block entities, beds, doors, double plants, POI blocks and `PlayerBuilt` blocks; `mobGriefing` gates
  all of it. The list lives on the `Terror` only: a siege that unloads forgets what it tore (the houses' own repairs,
  `village/Repairs`, still notice the holes).

## How everyone else with a power fights (December 23, 2026)

Until then only renegades had wits: a powered zombie rolled dice between whatever was in range and walked straight at you in
between. Tests: `GuardsGameTests`. Photographs: `tools/first-town-preview.init.gradle -Ponly=guards`.

- **`FightRead` is the one question "which move now".** `area` against a crowd, `reaching` against a flier, the rest by weight, never the
  same one twice running if there is another, and never a useless one (`useful`: nothing to mend, nobody to supercharge). Peter
  (`PeterPick`) asks it too. A new move whose shape isn't clear from its numbers is named in `area` or `reaching`.
- **`RenegadeWits` is for every hostile gifted mob** but companions, villagers and Sylar. One without a `RenegadeFight` keeps its own habits, so its own
  goals must wait while the power has its body: `RenegadeWits.Holding` is a goal at priority -1 with `MOVE` and `LOOK` that runs while `GiftedMob.holding()`. A mob that
  moves outside goals (the Endborn's `customServerAiStep`) asks `holding()` itself.
- **Backed against a drop, a mob that only backs off stands still.** `DefaultRandomPos.getPosAway` finds nothing there, and vanilla's strafe then walks it into its foe
  (it checks the wrong block, then falls back to "forward"). `round` picks the nearest spot past the foe, and `ground` checks a step before strafing it.
- **`Guards` is one answer to a blow for each old power,** asked in `GiftedMobs.incoming` before the damage lands; `GuardGeometry` has its kinds and
  numbers, which `GuardArt` reads. A power added to the old twenty needs a row there (`GuardsGameTests.everyOldPowerAnswersABlow` fails without). Every answer has a way through:
  walls are walked round, shells break into a reel, steps and bursts rest, wounds close late. BURST and CATCH are ordinary moves started with
  `g.start`, so their ring, windup and breaking come free.
- **Arms that cast on vanilla bodies** are `client/GiftedArms`, applied right after the model poses itself (`GiftedArmsMixin`, in
  `LivingEntityRenderer.render`), so armour and held items follow. Illagers use the same shapes through their own model's mixin, because their folded arms are a separate part.

## The Endborn carry gifts too (2.0, December 21, 2026)

`GiftedMobs.mayCarry` also takes an `EndbornEntity`: they are half people, and what the hole tore out went into them. The
powers they turn up with are the ones this world's players lost (`DungeonData.lost`). Their notes:
[dungeons.md](../../../../docs/agents/dungeons.md).

## Guardians who go down (Trello #291, December 2026)

- **A guardian with Regeneration is downed, not killed** (`gifted/GuardianDown`), the way `BodyService` downs a
  Regeneration player: `GiftedMobs.died` asks `goDown` first and cancels the death. The state is a tag on the mob
  (`HeroesGuardianDown`: when, and its old NoAI and invulnerable flags), so an unload keeps it, and a list of loaded
  downed mobs is ticked every five ticks (re-added by `EntityJoinLevelEvent`). `trulyKills` mirrors the player's rule
  (bypasses invulnerability, `/kill`, Sylar, a Drain). While down `GiftedMob.tick` returns early and
  `Villagers.isActor` must not mistake its NoAI for an actor. Admin: `/heroesevolved gifted revive`. Test:
  `RenegadeWitsGameTests.aRegenerationGuardianGoesDownAndGetsBackUp`.

