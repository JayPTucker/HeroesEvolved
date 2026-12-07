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
  region, at most one per active minute. Kills: 3 per 10 maximum health, full for the first six of a type in an
  encounter region, half for the next six, then nothing; bosses at least 120 and four times the toughness reward.
- **World events pay for their own work.** `MasteryService.awardWorldEvent(player, amount)` (only for an awakened power,
  and it counts as activity) is how an event rewards what a player did in it: a great meteor pays everyone who struck it
  by their share of the rock (`MeteorGeometry.mastery`: a boss's 120 from a quarter up, half if it lands anyway), a
  falling star struck down 6. A new event pays through it, with its numbers in its geometry class.
- **One question: does this creature pay?** `MasteryService.rewardable` decides for hits, kills and the gifted reward
  callback. Spawners, trial spawners, eggs, dispensers, commands, breeding, reinforcements and followers pay nothing;
  summoned mobs pay only if they are bosses. Add a branch there, never a second check in a caller.
- **Max stamina comes from levels.** `PlayerEnergyService.getMaximumEnergy` is `baseEnergy + (level - 1) *
  energyPerPowerLevel` (100 to 176). It is the only source today; an item or skill that raises it belongs in that one
  method.

## Reusable patterns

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
- **Slowing levels without taking any away (December 2026).** The user found levelling too fast and wants the climb to last.
  Each level now needs two and a half times the original Mastery (tiers 2 to 5 at 2,000 / 6,000 / 12,000 / 20,000;
  tries at half again, then twice, were still too quick), and what each source pays is unchanged, so
  the many tests that check a source's exact amount still hold. Three parts, all needed:
  - **Rename the config keys** (now `tierTwoMastery`, `tierMasteryIncrease`; before them `masteryForTierTwo`,
    `masteryIncreaseEachTier`): a changed default never reaches an existing `heroesevolved-common.toml` (the tester's
    pack still had 800), only a new key does. The step to twice changed only the defaults, so files written at half
    again kept 1,200; don't skip this.
  - **Move old saves, don't scale them.** A level is worked out from Mastery every time (`PowerLevels.levelFor`), so a
    steeper curve alone would demote everyone and strand spent skill points. `PlayerProgressionData` saves a `curve`
    version (absent = 1); a save from an older curve goes through `PowerLevels.fromCurve(curve, mastery)` as it loads,
    which finds its level and share on that curve (`OLD_CURVES`: 1 is the original, 2 is twice it) and puts it at the
    same level and share on whatever the server's curve is now. A plain multiplier would be wrong on a server with its
    own curve. `CURVE` is 3 now.
  - **Bump `CURVE` and keep the old tiers** the next time the curve changes, so saves from every older curve still move.
  Test: `MasteryBalanceGameTests.levelsNeedTwoAndAHalfTimesTheMasteryAndOldSavesKeepTheirPlace`.
