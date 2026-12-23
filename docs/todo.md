# To do

Things decided but not built yet. Take a line off when it's done.

## Music

The way back has its music since December 21, 2026 (the user's three tracks: landing, the fight, and from the last blow
through the butterfly effect, the theft and Peter). The rest of the time-travel story is built and waits for its own. The user writes it; each spot is marked `MUSIC HOOK` in
the code: Claire's call, her freeing, Sylar's last words, the drift in space and the flare, and from
2.0 part one the Dragon's laugh and change, Sylar's reveal, the last cut (the blade going in, the blade bursting), the
black hole opening, an old world's hole tearing open and the hole beginning to eat the End, and from 2.0 the fall into
the new world and the strike (`client/sound/EndBattleMusic`, `endgame/EndBattle`, `endgame/LastCut`,
`endgame/hole/BlackHole`, `endgame/hole/HoleEater`, `newworld/Landfall`). What was decided and built:
[time-travel-plan.md](time-travel-plan.md), [the-living-seal.md](the-living-seal.md).

## 2.0

Planned on December 20, 2026: Sylar revealed as the Dragon, the black hole into a new world, ten new power sets, and
stopping the flare there. All of it is in [2.0-plan.md](2.0-plan.md).

### Do next: what waking the new powers left

Waking the new powers went to `main` on December 22, 2026 ([the-new-world.md](the-new-world.md#a-new-power),
[agents/new-powers.md](agents/new-powers.md), "How they wake"). In this order:

1. **Aurora always goes out before Sunborn.** Today chance picks between them (`newpower/Draw`, `NewPowers.FIRST`). With a
   Space-Time player: two people get Worldwalking and Redshift, three get those and Aurora, four get all four. Without one,
   three get Redshift, Aurora and Sunborn. Who gets which stays random unless they are set or marked. Chapter One needs it:
   Aurora shields everyone at its end (the user). The order in small groups is a default the user hasn't confirmed.
   Change the draw, its tests (`SleepersGameTests`, `ChoicesGameTests`), the note in `Draw`,
   [admin-menu.md](admin-menu.md#who-gets-which-new-power) and [the-new-world.md](the-new-world.md#a-new-power).
2. **Take a woken 2.0 power from someone who can't play any more and give it to somebody else, in the admin menu** (the user,
   December 22, 2026). It can't be done today, by reading the code: **Remove power** on an offline player waits for their
   login, which never comes, and until then **Give awake** refuses everybody else, because the saved file still holds it
   (`AdminService.givePower`, `PowerOwnershipSavedData.holds`). It has to act at once, and they must not have the power back
   if they do return. Worldwalking also carries the blade's shards (`worldwalking/Bearer`), so try that one too. Keep the
   control plain and beside the others: the whole admin menu is to be reorganised for 1.0 and 2.0 afterwards.
3. **A clean full test run on `main`.** The final merge passed the 1,368 tests of this work, not the whole suite. Four tests
   have failed in full runs and passed in smaller ones: `aGiftOverloadsIntoItsStorm`,
   `aPartyNobodyIsNearMovesOnAndLeftoversAreTurnedAway`, `takenPeterComesHomeFollowingTheSpaceTimeOwner` and
   `atTheStabTheOwnerKneelsAndHoldsAndEveryShareOfTheBarSlipsTheGrip` (the stab did so on `main` before this work too). The
   likeliest cause of the first two is another test's player left standing in the test world: the overload's countdown was
   longer by the walk of somebody 200 to 350 blocks away (`EmergencyBand.grace`). To find who, log every `ServerPlayer`
   joining and leaving a level through one full run. Also check that the End fight's own fix holds
   (`InheritanceGameTests`).
4. **Redshift's, Aurora's and Sunborn's own wakings** come with Chapter One's story. Until then all three wake in danger or at
   dawn, the plain way (the user scrapped the scenes built for them). To hold one back for the story, ask in
   `AwakeningService.answers` and at the top of `Sleepers.wake`.
5. **Small ones:** two books of the old world still say the stars fall the night before an Eclipse, which stopped being true
   (`story/bunker/ClaireJournals`, `loot_table/chests/ruin_tales.json`); [the-new-world.md](the-new-world.md) has two
   sections called "Towns"; a blood sample that survives the fall can still be brewed into a Formula that does nothing there.

**For the user to say:** may someone who joins just after an Eclipse wait up to ten days for a power
([2.0-plan.md](2.0-plan.md), "Open questions" 5)? And are the four waking scenes (Heavyweight, Shade, Overgrowth, Entropy)
right? Their details are Claude's.

### Where 2.0 stands

- **Part one is built** (December 20, 2026; the last cut and the inrush December 21): the Dragon's fall and Sylar's
  reveal, the last cut (the Space-Time user runs him through, the blade bursts off the hilt into them, time cracks),
  the inrush that tears things from packs and sweeps everyone in, the black hole and the held players, no flare in the
  old world, and the admin controls ([the-living-seal.md](the-living-seal.md)). The
  version is 1.7. Still to do for it: the user's edits to Sylar's draft lines (`endgame.heroesevolved.reveal.*`,
  `last_words.*`, `hole.line`; then run `EndBattleGameTests.hisLinesHaveTimeToBeRead`, which says when a longer line
  needs its beat in `EndGeometry` moved), its music, and its CHANGELOG entry.
- **2.0 has begun** (December 21, 2026): the hole leads into the new world (no *To be Continued...* screen), with its
  own Nether and End, the crossing (powers stripped, ender chest left behind), the fall and strike, new players falling
  in, pieces of the End and Aerolite ([the-new-world.md](the-new-world.md), [aerolite.md](aerolite.md)). Since then:
  towns, Aurora, Sunborn and Worldwalking, the builds that fall with players ([falling-builds.md](falling-builds.md)), the
  freighter and its relic ([relics-and-dungeons.md](relics-and-dungeons.md)), and the flare's story, from its
  first signs to the push that turns it ([meridian.md](meridian.md), [the-director.md](the-director.md)).
  What is built and what is left: [2.0-plan.md](2.0-plan.md), "Built so far in 2.0".
  New powers wake there in danger, at the first dawn, or by that world's own Eclipse (December 22, 2026).
- **Still to do for 2.0,** the biggest first: the last two powers (Mirage and Duplication), the slower flare, the new End's Dragon, the other relics and
  ores, the fallen light, rifts, finding Claire and Peter, Faded items, and music for
  the Director's fight (the user writes the themes; `MUSIC HOOK` in `turning/NoonFight`).
- **Volume Two, Chapter One** is planned in [volume-two-chapter-one.md](volume-two-chapter-one.md) (December 22, 2026). Its
  story is decided and its first steps are being built.
- **For the user to decide later** (their word, December 22, 2026): which other mods stay out of the new world (Mekanism,
  Powah, Hostile Neural Networks and the rest), and which new biome mod gives it its whole new look. The biome mod has to be
  in before the group explores the new world.
- **Waiting for the user's word** ([2.0-plan.md](2.0-plan.md), "Open questions" 13 to 13b): whether Aurora and Sunborn must
  both be there to stop the flare, whether its steps ask for Levels, and the Bureau's and the Director's names.
