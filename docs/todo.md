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

## Sylar in the End fights like a Souls-like boss, only stronger

Asked for on December 21, 2026, with the frozen city's rework: *"we will take note to do the same thing to him when he
fights in the end but he is stronger."* The frozen city is the pattern ([sylar.md](sylar.md), "The sword"; rules in
[agents/story-and-scenes.md](agents/story-and-scenes.md), "The second fight"; code `story/sylar/FrozenCityBlade`,
`FrozenCityFootwork`, `FrozenCityStance`, `story/actor/SwordMotion`). For the Inheritance
([the-living-seal.md](the-living-seal.md)), a proposal the user hasn't seen worked out:

- **Strings with a breath after each**, in a new weapon language: he has no sword there (the party does), so his cuts are
  the Dragon's: claws of violet light, a wing's edge, the tail. Same clock and marks, longer reach (the island is open),
  four and five cuts from phase two.
- **A guard to break**, on his own bar's strip, harder than the city's (start at 0.18 of his health against 0.14), worn by
  dodges through and turned blows, and by breaking a prism or overloading an altar: those become its big bites.
- **Footwork that never waits:** the same circling and greed, plus short flights: up out of reach, then down on you.
- **He travels now.** Stolen Second there lands where you *were* a moment ago as well as where you are (he learned it in
  the city), and once a phase he undoes his own last mistake: a guard nearly broken goes back a few seconds, with a
  mark that shows where he will stand when it does.
- **Stronger, not faster:** never under the reaction floors (9 ticks a cut, 12 an area). More cuts, later delays, shorter
  breaths, heavier blows.
- Move the shared parts out of `FrozenCity*` when it is built (one `SwordFight` both fights use), rather than copying them.
- `EndBattle` and `SylarEntity` are being changed by the ending with Peter and Claire: start after that lands.

## 2.0

Planned on December 20, 2026: Sylar revealed as the Dragon, the black hole into a new world, ten new power sets, and
stopping the flare there. All of it is in [2.0-plan.md](2.0-plan.md).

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
- **Still to do for 2.0,** the biggest first: new powers waking in danger (until then only an admin can give one; Worldwalking wakes by itself), the new
  world's own Eclipse, the other seven powers, the slower flare, the new End's Dragon, the other relics and
  ores, the fallen light, rifts, finding Claire and Peter, Faded items, and music for
  the Director's fight (the user writes the themes; `MUSIC HOOK` in `turning/NoonFight`).
- **Waiting for the user's word** ([2.0-plan.md](2.0-plan.md), "Open questions" 13 to 13b): whether Aurora and Sunborn must
  both be there to stop the flare, whether its steps ask for Levels, and the Bureau's and the Director's names.
