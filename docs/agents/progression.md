# Mastery and Power Levels: notes for agents

What the player sees is in [docs/progression.md](../progression.md). This file is how it is built and what has gone
wrong.

## How it is built

- **One ledger, saved with the player.** `progression/PlayerProgressionData` holds Mastery and every anti-farm limit:
  active ticks, the practice allowance left this minute, whether an exploration reward is ready, the regions explored
  and the kills per encounter (a 256-block region and a mob type). It survives death, logout and restarts, so a farm
  can't reset a limit by relogging. Only timestamps and fractions (`MasteryService`'s maps) are per session.
- **Four sources, each bounded.** Active play: 12 a minute of observed active ticks, never wall-clock time. Practice:
  hits and stamina spent share 6 a minute, refilled only by an active minute. Exploration: 30 for a new 128-block
  region, at most one every three active minutes (`MasteryService.EXPLORE_EVERY_MINUTES`; it was one, and a straight
  flight paid 30 a minute, Trello #245). Kills: 3 per 10 maximum health, full for the first six of a type in an
  encounter region, half for the next six, then nothing; bosses at least 120 and four times the toughness reward.
- **World events pay for their own work.** `MasteryService.awardWorldEvent(player, amount)` (only for an awakened power,
  and it counts as activity) is how an event rewards what a player did in it: a great meteor pays everyone who struck it
  by their share of the rock (`MeteorGeometry.mastery`: a boss's 120 from a quarter up, half if it lands anyway), a
  falling star struck down 6. A new event pays through it, with its numbers in its geometry class.
- **One question: does this creature pay?** `MasteryService.rewardable` decides for hits, kills and the gifted reward
  callback. Spawners, trial spawners, eggs, dispensers, commands, breeding, reinforcements and followers pay nothing;
  summoned mobs pay only if they are bosses. Add a branch there, never a second check in a caller.
- **Max stamina comes from levels.** `PlayerEnergyService.getMaximumEnergy` is `baseEnergy + (level - 1) *
  energyPerPowerLevel` (100 to 176), times two factors that live with their own systems: the Shanti strain
  (`ShantiService.maximum`, shrinks it) and charged Eclipse armour (`EclipseArmour.stamina`, up to a quarter more,
  only with the chestplate charged), plus a flat 100 for Hiro's sword in its Space-Time owner's hand
  (`HiroSwordItem.stamina`, outside the factors so it is always 100). An item or skill that raises it adds a factor or
  a flat part in that one method. **Whatever compares shares of the bar must notice the bar changing length:** drawing
  the sword made the same stamina a smaller share, and the way back's grip slipped with nothing spent
  (`WayBackHold.Hold.max`). The stamina
  payload already resends when the maximum changes, so a factor that changes mid-fight needs no sync of its own.

## Reusable patterns

- **Rank rewards are asked like nodes (December 2026).** A passive that only made one move bigger is that move's Rank III
  reward (`"rank_perks"` in `skill_trees.json`, `SkillCatalog.Perk`). It keeps its id, so `SkillTreeService.has` answers
  it through `skills/RankPerks.earned` (the move held and its uses at the Rank) and no power's code changed. Don't add a
  second question for it. The recipe for moving a passive and adding the active that replaces it is in
  [1.0-powers.md](1.0-powers.md), "More actives".
- **One badge for a move's Rank (Trello #270, December 2026).** `gui/RankBadge` draws Ranks I to III as serifed
  strokes on a dark tab (bronze, silver, gold: a numeral font at half scale was unreadable on a 20-pixel icon) and the
  one-pixel line toward the next Rank. The HUD's key tiles (`AbilitySlotHudOverlay.drawTile`, top-left of the icon),
  the Loadout list and key slots and the Build page's learned hexes and card (`PowersScreen`) all call it with the
  `rank` and `uses` the loadout payload already carries, so no new sync. A new place that shows a move draws this
  badge too. Photographed by `uitest/RankBadgePreview` (`tools/rank-preview.init.gradle`) at GUI scales 2 to 4.
- **Moving is not playing.** A water loop, a minecart track or a piston pusher moves a body without anyone at the
  keyboard, and an autoclicker breaks cobblestone at one look forever. Movement and `MasteryService.activity`
  (building, interacting) count only when the view has also turned at least 2 degrees since the last counted activity
  (`ActiveTimeTracker.looked`). Game tests that walk a fake player with `setPos` must turn it too (`setYRot`), as
  `MasteryBalanceGameTests.activePlayAndNewRegionsBothRewardProgress` does.
- **A reward flag on the mob, not the player.** `KILL_REWARDED` in the mob's persistent data stops the death event and
  `GiftedMobs.reward` paying twice; `HIT_REWARDED` caps hit practice at the mob's maximum health, so healing a captive
  can't make fresh damage.
- **Tests:** `skills/MasteryBalanceGameTests` (ledger round trip, local kill limits across a relog, spawn provenance and
  boss rewards, air casting, water loops and autoclickers, active time and exploration).
- **Scarcer skill points without taking any away (December 2026).** Levels (28), training (6) and story notes (8)
  gave 42 points against a 33 to 36-point tree, so a player could buy everything, and the user found points far too
  easy. A first cut (3 every four levels, training 4, notes 4: 25) was still too many. Now `PowerLevels.points` is 3,
  then 2 every three levels, plus `PowerLevels.EVOLVED_POINTS` for Evolving (1, then 2 since 1.2: 17),
  `SkillTreeData.Build.MAX_TRAINING` 2 (one discovery) and `PowerJourney.MAX_STORY_POINTS` 3: 22 at most, two thirds of
  a 33-point tree. Keep 3 at awakening: a first try
  with 2 meant a new player couldn't take a passive and its active (1 + 2) until Level 3, which
  `SkillTreeGameTests` expects at Level 2. Old saves need no migration: `earned()` counts at
  most `MAX_TRAINING` (the codec still reads 6), notes past the cap count nothing, and learned nodes are kept because nothing
  checks spent against earned (`SkillCatalog.available` stays at 0 until earned passes spent).
  `ProgressionReworkGameTests` checks the cap against real trees, so a new expensive tree can't slip past it.
- **A point every level, and for bosses (Trello #234, December 2026).** With 2 every three levels, two levels in three
  gave nothing; the user wanted at least one each, and a point for beating a boss from any mod we work with. Now
  `PowerLevels.points` is 3 at awakening, then one a level (23 Evolved), and `progression/BossVictories` gives one for the
  first defeat of each kind of boss, up to `PowerJourney.MAX_BOSS_POINTS` (4; the kinds are saved in `PowerJourney.bosses`
  and counted with story notes by `SkillTreeService.storyPoints`, so the Build page and the server agree with no new
  sync). The most anyone earns is 32, under every tree (33 to 36); the test now checks every power's tree, not four.
  `BossVictories.kind` is the one question: `#heroesevolved:skill_point_bosses` (every mod's `#c:bosses`, the Warden,
  optional entries for mods that don't tag), less `#heroesevolved:no_skill_point` (our boss-tagged parts and events:
  meteor, Seal Knot, Hunger Heart). **Apotheosis invaders are vanilla mob types**, so no tag can find them: they carry
  `apoth.boss` and `apoth.boss.rarity` (`apotheosis:common` to `apotheosis:mythic`, read from its jar) in persistent
  data, and only the top rarity counts, as does a Mythic gifted mob. Credit goes to everyone who hurt the boss (UUIDs
  kept on the boss in persistent data, so a chunk unload keeps them) plus the killer; spawn eggs and commands never pay.
  Mimicry sets are still half their owner's points (`MimicSets.points`), so they reach their cap of 7 at Set Level 12.
- **Unlocks past Level 15 without moving the tiers (1.2, December 2026).** Every tree opened by tier, and tier 5 is
  Level 15, so all 20 trees stopped there and the climb to 20 earned nothing; the user wanted things locked to 18 and
  20. Tiers stay what damage formulas and an action's own unlock read (`node.level()`); a node that opens later says
  so with `"power_level"` in `skill_trees.json`, written by `balance.py` (`CAPSTONE_POWER_LEVEL` 18, only where it
  differs from the tier's start), and `SkillCatalog.Node.opensAt()` / `opens(powerLevel)` is the one question for
  buying it (`SkillTreeService.purchase`), every lock and label on the Build page, the Loadout entry's Level, and the
  practice discount (`AbilityRanks.levelDiscount` counts from `opensAt`). Using a learned node still asks its tier, so a
  capstone learned at 15 before 1.2 keeps working; only buying waits. Evolving lifts the capstone limit to two
  (`SkillCatalog.capstones(powerLevel)`, asked by the purchase and the Build page) and gives `EVOLVED_POINTS` 2 so two
  whole branches (10 or 11 points each) fit in 22. The Super's own climb from 15 to 20 is in
  [ultimates.md](ultimates.md). Test players are tier 5 (Level 15): a test that buys a capstone sets
  `setPowerLevel(p, 18)` first. Tests: `UnwrittenGameTests.namedPrerequisitesCapstonesAndRespecializationAreEnforced`,
  `SuperMeterGameTests.theSuperWaitsForFifteenAndItsCastsRaiseItsLevel`.
- **A skill never opens before its move (1.3, December 2026).** The user found nodes learnable at Level 1 that did
  nothing until a core move opened at 3, 6 or 10 (Counterweight needs Ride the Lightning, Live Fault needs Fault Line,
  Through the Seam needs Breach), and three that changed a skill on another path, so they could be bought without it
  (Winchline under Overcharge changed Arc Lattice; Callus under Adrenal Rush changed Adaptation; Uproot under Earth
  Surf changed Tunnel). The cause was rows: a branch's opening passive is row 1 (Level 1) whatever it improves.
  `tools/balance.py`'s `unlock_order` now reads every description for the names of the power's core moves, coats,
  Supers and nodes (plus `ALIASES` for words like "possessed" or "Reckless", and `GATES` for things with no key: the
  style finisher at 3, an empath's second set at 6). A named move is needed unless `USES` says `~id` (named, not
  needed) or `a|b` (any one); a node above it is free, one under it opens together with it, and one on another path is
  an error: move the node under it, as those three were (ids kept; only `requires` and the lane order changed).
  The node then opens at the latest of its row, its parent and what it needs, written as `"power_level"`, and
  everything under it follows. Every such node must be listed in `OPENS_LATE` with its reason, so a description that
  starts naming a later move fails the check instead of quietly moving a branch; the generated
  `docs/stamina-balance.md` lists them. Raising a node never changes its tier (damage, its action) or its id.
  `SkillCatalog` also refuses a tree where a node opens before its parent. A copied set's tree uses the same
  `opensAt` against its Set Level (`MimicSets`), so the order holds there too. Supers open at 15 and are checked
  the same way. The first pass left eight branches opening late (Electro's Storm Geometry at 10), so the user had
  their openers redesigned to hook onto an early move as well (ids kept, only text and code): Counterweight answers
  Shift + Chain Lightning, Still Point comes with Between Seconds (refilled at most once every 10 s, or a 10-stamina
  press would make long folds free), Live Fault splits a second Shockwave, Reckless Abandon follows Rapid Mending,
  Light Heart also halves the Echo copy tax, Sure Footing quickens you on your own sculpted ice, Shared Burden needs
  only a friend within 8 blocks, and Sympathetic Strings works through Resonant Guard's shell. Every branch now opens
  by Level 3 (`UnlockOrderGameTests` checks it in game, and that a 1.2 build keeps every skill it learned: learned
  nodes are never stripped, and using one asks its tier, never `opensAt`). A new opening passive should improve
  something the power has at Level 1, or 3 at most; when it improves a later move, give it an early hook as well.
- **Slowing levels without taking any away (December 2026).** The user found levelling too fast and wants the climb to last.
  Each level now needs three times the original Mastery (tiers 2 to 5 at 2,400 / 7,200 / 14,400 / 24,000;
  tries at half again, twice and two and a half times were still too quick: Trello #245 asked for "a smidge" more), and what each source pays is unchanged, so
  the many tests that check a source's exact amount still hold. Three parts, all needed:
  - **Rename the config keys** (now `masteryNeededForTierTwo`, `masteryMoreEachTier`; before them `masteryToTierTwo`,
    `masteryAddedEachTier`, then `tierTwoMastery` and `tierMasteryIncrease`, and before those `masteryForTierTwo`,
    `masteryIncreaseEachTier`): a changed default never reaches an existing `heroesevolved-common.toml` (the tester's
    pack still had 800), only a new key does. The step to twice changed only the defaults, so files written at half
    again kept 1,200; don't skip this.
  - **Move old saves, don't scale them.** A level is worked out from Mastery every time (`PowerLevels.levelFor`), so a
    steeper curve alone would demote everyone and strand spent skill points. `PlayerProgressionData` saves a `curve`
    version (absent = 1); a save from an older curve goes through `PowerLevels.fromCurve(curve, mastery)` as it loads,
    which finds its level and share on that curve (`OLD_CURVES`: 1 is the original, 2 is twice it) and puts it at the
    same level and share on whatever the server's curve is now. A plain multiplier would be wrong on a server with its
    own curve. `CURVE` is 5 now (curve 3 was two and a half times, 4 three times).
  - **Bump `CURVE` and keep the old tiers** the next time the curve changes, so saves from every older curve still move.
  - **Move an empath's copied sets too.** `MimicSets` keeps each set's Mastery on a half curve and was not moved the
    first times, so every set dropped levels. Its saved data now carries `curve` (absent = 3) and `MimicSets.fromCurve`
    moves each set the same way, through the half curve.
  Test: `MasteryBalanceGameTests.levelsClimbSteeplyAndOldSavesKeepTheirPlace` and `aDaysEverydayMasteryCountsInFullThenHalf`.
- **Even three times was too fast (December 2026): a back-loaded curve and a daily limit.** The user asked for "even
  harder" and for more factors. Tripling everything had kept the early levels slow too, so the curve now grows its
  step (base 3,000, +5,000 a stage: L3 3,000, L6 11,000, L10 24,000, L15 42,000, L20 69,000): the first levels come
  about as fast as before, the later ones much slower. The extra factor is **a daily allowance** that only bites
  marathon sessions: `MasteryService.everyday` lets the first `progression.fullMasteryEachDay` (2,000) of a day's
  *everyday* Mastery count in full, then `percentPastDailyMastery` (50) of the rest (the fractions kept in a remainder
  map so 1-point awards still add up). Everyday is active time, exploring, practice, rescues and ordinary kills
  (`awardEveryday`); milestones (bosses, `awardWorldEvent`, `grantMastery`: story notes, village troubles, meteors) go
  straight to `awardMastery` and never count against it. The day is the server's calendar day (`MasteryService.today`,
  a `LongSupplier` tests replace), saved in the ledger (`PlayerProgressionData.day`/`today`), so a relog never resets
  it. One grey chat line when the limit is reached (never an action-bar nag); the hero menu's bar turns slate and says
  "tired" (`LoadoutPayload.fullLeftToday`, -1 when there is no limit). Admin: **Fresh day** (`FRESH_DAY`,
  `MasteryService.freshDay`) and a "Today:" line (`AdminStatePayload.PlayerEntry.today`). The story's answer to the
  same problem is Sylar's one-time drain back to Level 6 ("too fast", `story/sylar/SylarDrain`; the bosses skill's
  built-bosses notes). Dropping a Level is safe because a build's points follow `highestLevel`, never the current one.
- **Anything a body can do for hours without playing pays on a slow clock.** Exploration paid 30 for a new region
  once per active minute, so a straight flight or boat ride out-earned real play two and a half times over, for as
  long as anyone kept going. It now waits three active minutes (`MasteryService.exploring`, a flag in the ledger's
  `active(ticks, interval, exploring)`); active time, practice and kills already had their own caps.
- **Monsters keep pace with Power Levels (1.2, December 2026, Trello #229).** What the player sees is in
  [progression.md](../progression.md#monsters-keep-pace). `combat/MobScaling` is the one rule and holds every number
  (beside `BossScaling`, which bosses use; ordinary mobs never read it):
  - **Average, not highest.** The card asked for it: a Level 10 and a Level 5 meet something in between, a Level 10
    with a powerless friend meets far less. `levelOf` is the Power Level with an awakened power (`BossLocks.gifted`),
    else 0; `party` is everyone within 128 blocks (the despawn distance), or the nearest within 512 for mobs made with
    the land. Real players only (`level.players()`), so the suite's `FakePlayer`s never scale anything by accident; tests
    pass players to `apply(mob, players)` instead.
  - **Decided once, as it first joins** (`EntityJoinLevelEvent`, the same moment `GiftedMobs.join` rolls), saved on the
    mob (`heroesevolved_level_scale`: level, health, damage) with a permanent `heroesevolved:level_health` modifier
    (`ADD_MULTIPLIED_TOTAL`, so a gifted mob's rarity health grows too). NeoForge saves `getSpawnType()`, so the spawn
    reason is known at join; `GameTestHelper.spawn` never calls `finalizeSpawn`, so its mobs have none and never scale.
  - **Damage at the hit, not as an attribute.** `ATTACK_DAMAGE` misses arrows, fireballs and fangs, so
    `LivingIncomingDamageEvent` multiplies anything whose `source.getEntity()` has a saved scale, except explosions
    (a creeper at Level 20 would one-shot armoured players).
  - **Health that isn't progress.** Kill Mastery reads `MobScaling.unscaledMaxHealth` (else a Level 20's kills would
    pay double and undo the slower climb), and `Danger.lethal` measures a toughened mob against `LETHAL` times its health
    scale, so an awakening still cuts down an ordinary mob that kept pace with a strong friend. Anything else that
    reads a mob's max health as "how tough is its kind" should ask the same.
  - **Which mobs** is `MobScaling.eligible`: `Enemy`, not `Signatures.boss` (c:bosses, the Warden), not our namespace
    or our dimensions (the new world's three aside: it is a world to live in), not `#heroesevolved:no_level_scaling`, and only natural, worldgen, structure, patrol, spawner,
    trial spawner, reinforcement, jockey or a raid's `EVENT`. Blackout waves spawn with `EVENT` outside a raid and keep
    their numbers (totality silences powers, so a Power Level means nothing then); conversions (renegades, who scale by
    `BossScaling` in `RenegadeFight`, as do `Taken` assets) and commands never scale. A summon takes its summoner's
    scale (`inherit`: vanilla summons that are `TraceableEntity` in `join`, a gifted mob's followers where they are made).
  - **Our own open-world fighters opt in where they are made** (Barry's check, December 2026): `eligible` leaves out
    our namespace and `EVENT`, so the Company's agents (`CompanyOps.Op.spawn`, every operation) and a caravan's
    ambushers (`Caravan.ambush`) were never scaled. They call `MobScaling.keepPace(mob)` before `addFreshEntity`; the
    join hook then sees them decided. Not drones (they watch, never fight), not story agents (the Last Day, the past).
  - **A spawner's mob can have no spawn reason.** `BaseSpawner` and `TrialSpawner` call `finalizeSpawn` only for an
    entry that is just an id, so a modded dungeon's spawner with any more NBT made mobs `eligible` turned away. NeoForge
    still posts `FinalizeSpawnEvent` with the spawner, so `MobScaling.spawner` marks them (`FROM_SPAWNER`) and
    `MobScaling.spawnType(mob)` is the one question for how a mob appeared; `MasteryService.rewardable` asks it too, so
    such a spawner's mobs pay no Mastery (they did, a farm hole, until December 2026).
    Boss-scaled instead: the Wither, the Seal and Inheritance Sylar, the duel and Collection Sylar, Frozen City Sylar,
    renegades and `Taken` assets (`RenegadeFight`), great meteors; their minions (the brood, the echoes) grow in number.
    Kept as they are on purpose: the Last Day and the past (story), our dimensions (Ossuary, Collection, Asylum; never the new world, its Nether or its End), Blackout
    waves, drones, falling stars (two hits of any power), commands and eggs, other mods' bosses and the Warden. A new
    spawn path answers the same question: a monster near players keeps pace, a boss uses `BossScaling`, and anything
    else says why it doesn't.
  - **Settings** (`mobs.levelScaling`, `mobs.levelScalingStrength`) are a second settings row in the console
    (`AdminEvents.MOB_SCALING`, `MobScalingSettings`, the Time field settings pattern) and `/heroesevolved mobscaling`.
    Rename a key if its default changes (see "Slowing levels" above). Jade shows the scale through
    `JadeProviders.Toughened`, a server-data provider, since the scale lives in persistent data the client never gets.
  - Tests: `combat/MobScalingGameTests` (`ourOwnFightersKeepPaceToo`, its own batch because a Level 20 stands in the
    level: `party` reads `level.players()`, so a player added there scales every mob other tests spawn that tick).
- **Boss fights count who, not how many (Barry's check, December 2026).** Collection Sylar (`SylarEntity.begin`), the
  stalker's duel (`SylarDuel.begin`, which also turns off the gifted mobs' headcount bonus for `Gift.Origin.COLLECTOR`)
  and Inheritance Sylar (`EndBattle.Encounter.sylarHealth`) sized health by headcount alone, so a powerless friend added
  half again and Power Levels did nothing, against the user's boss rule. All three now sum `BossScaling.strength` per
  fighter (Sylar's baseline is `SylarDuel.baseline()`, the duel's Power Level; the End's the Seal's) and use
  `healthScale`; the Collection's blows also take `blowScale`. A new boss never writes `1 + 0.5 * (count - 1)`.
