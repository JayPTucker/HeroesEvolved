# To do

Things decided but not built yet. Take a line off when it's done.

## More actives per power (December 2026)

Every power but Empathic Mimicry gets 15 moves: three passives become Rank III rewards and three new tree actives take
their slots. The recipe is in [kit-design.md](agents/kit-design.md), "More actives: rank rewards and new tree actives".
Done and tested (17 of 19): Space-Time, Cryokinesis, Flight, Quake, Electrokinesis, Telekinesis,
Telepathy, Sonic Resonance, Regeneration, Induced Radioactivity, Pyrokinesis, Superspeed, Invisibility, Geokinesis,
Vibe, Matter Assembly, Shapeshifting. Each has `tools/rank-rewards/<power>.json` and a `<power>/...ActivesGameTests`.

- **Hydrokinesis, Power Amplification and Power Absorption:** not built; start each from the recipe. (Unfinished
  attempts at the first two were discarded with their worktrees.) For Power Absorption, check first that its tree has
  passives that fit the recipe.
- **Tighten the tree test:** once every power is done, `SkillTreeGameTests` should require exactly three rank rewards
  (and 9 tree actives) for every power except Empathic Mimicry; today it allows up to three.
- **Run the whole suite** (`python3 tools/test.py --all`). Only each power's own package, the new tests and the rank
  and tree tests have run.
- **Photograph every new move** (`./gradlew runClient --init-script tools/new-actives-preview.init.gradle`, which reads
  `tools/rank-rewards/*.json`; `-Ppowers=` picks some), look at every shot from the side and in first person, and fix
  what reads wrong. None of the new drawings has been seen in game. Points to look at: Landslip's bowl (drawn on flat
  ground), Frost Wheel's last segment before the catch, Wingbeat's wings, Circuit Breaker's rails in first person.
- **Regenerate the ability icon atlas** with `tools/generate-ability-icons.py` (needs Pillow, which needs the user's
  go-ahead to install). Every new move has its design in `tools/ability-icon-designs.json`.
- **Check in a real client or on a server** what tests can't: Cutback's per-tick motion, Opposites Attract pulling a
  player in PvP, whether Blue Jet's held dive lets a player sink, Hand over Hand's cling.
- **Ask the user:** should Daydream (Telepathy) ignore sunlight and fire, so a zombie burning in daylight stays asleep?
- **Smaller loose ends:** Shake Loose only numbs Company agents (they re-arm their own gun each tick; fixing it means
  `company/CompanyAgentEntity`); Blindfold is untested on brain-driven mobs (piglins, wardens); the Resonant Breaker,
  Harmonist and Telekinesis capstones now require the new actives but their text doesn't mention them; the effect geometry
  check (`tools/verify-effect-geometry.ps1`) is Windows-only and hasn't been run on the new pieces.

## Time travel

- Time travel as a story event (the trip, the hold, the second Sylar fight, Peter's scene, Sylar's escape, Claire's
  call, her cage with the Wither, her home, Sylar's last words, the eruption film and the solar flare are built; the
  pin, the vote, the kill loop and the cost are dropped; Peter and Claire as companions and the way back's outcomes are
  built): the music for Claire's call, her freeing, his last words, the eruption film and the flare (marked
  `MUSIC HOOK`), a way to stop or soften the flare (the user: "we'll plan for this"), and what follows once it hits. What is decided and
  what is still open: [time-travel-plan.md](time-travel-plan.md).
- The later trips, which open once the End is won (time-travel-plan.md, "Later trips"): violet seams in present-day
  Odessa; the avenue at 6:10 (reach Theresa before the stone falls; saved, she is found asleep in a pod that held),
  refitted to the reworked Last Day; Night Three; the future-self warning from the other side.
