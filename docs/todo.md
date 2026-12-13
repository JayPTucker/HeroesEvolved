# To do

Things decided but not built yet. Take a line off when it's done.

## More actives per power (branch `worktree-more-actives`, December 2026)

Every power but Empathic Mimicry gets 15 moves: three passives become Rank III rewards and three new tree actives take
their slots. The recipe is in [kit-design.md](agents/kit-design.md), "More actives: rank rewards and new tree actives".
Done, merged and tested on the branch (17 of 19): Space-Time, Cryokinesis, Flight, Quake, Electrokinesis, Telekinesis,
Telepathy, Sonic Resonance, Regeneration, Induced Radioactivity, Pyrokinesis, Superspeed, Invisibility, Geokinesis,
Vibe, Matter Assembly, Shapeshifting. Each has `tools/rank-rewards/<power>.json` and a `<power>/...ActivesGameTests`.

- **Hydrokinesis:** not built. A builder got as far as its docs before it was stopped; its unfinished, untested work
  may still be in `.claude/worktrees/agent-a6894ba1be69d6335` (uncommitted, made on top of the Space-Time pilot only).
- **Power Amplification:** not built. Same state, in `.claude/worktrees/agent-ad47e4c088ad7afc8`.
- **Power Absorption:** not built. Its builder had only started reading (`.claude/worktrees/agent-a6e2d930a3d3b7ec4`).
  Check first that its tree has passives that fit the recipe.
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
  Harmonist and Telekinesis capstones now require the new actives but their text doesn't mention them; new `Piece`
  entries were inserted mid-enum, so consider bumping the network version in `VersionMismatch`; the effect geometry
  check (`tools/verify-effect-geometry.ps1`) is Windows-only and hasn't been run on the new pieces.
