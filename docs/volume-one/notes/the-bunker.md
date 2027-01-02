# The bunker and the surface ruins: notes for agents

Volume One's, moved here when it was taken out (January 2027). The classes it names are in commit `73bb94f4`; how to bring
them back is in [the overview](../README.md#bringing-something-back).

## Reusable patterns from the Sublevel 4 rebuild

- **A built bunker is never rebuilt, so a blueprint fix doesn't reach existing worlds.** Moving the orientation log's
  chest out of the stasis hall's aisle in `generate-bunker.py` left it in the way in the user's test world;
  `BunkerBuilder.clearAisle` (on the bunker's upkeep tick, beside `releaseClaire`) moves the old chest and its book to
  the new marker (`BunkerLayout.hallMarker`). Do the same for any scenery change players will meet in a built bunker.

- **The Records supply chest also holds *Activating Evolution*** (`EvolutionBooks.stock`, several copies and one per
  sleeper), and Claire's copy waits in the chest with her note (`EvolutionBooks.claire`); both on the upkeep tick, like
  the radios, so old bunkers get them ([guidance-and-admin.md](../../agents/guidance-and-admin.md), "The Guide is the book").
- **The Records supply chest also gets radios** (`BunkerRadios`, one tuned walkie-talkie for every two sleepers), added
  on waking rather than in `BunkerBuilder.finish`, which fills the past's twins too ([village-events.md](../../agents/village-events.md),
  "the living radio").

The bunker was rebuilt from scratch in November 2026 with a new layout (airlock, commons, stasis hall, records,
generator, infirmary, containment, maintenance, and the sealed Helix Ward with one private pod). What the player sees is in
[docs/the-past.md](../the-bunker.md#sublevel-4).

- **One geometry class, two designs.** `story/bunker/BunkerLayout` holds every room, pod, nameplate, receiver, survivor
  spot, the generator and Claire's chest, and `BunkerLayout.Scene` the Last Day's spots in the hall.
  `BunkerData.design` says which design a world's bunker was built with (`LEGACY`, the original rooms, for saves without
  the field), and everything that touches the present bunker asks `data.layout()`; the past is always `STASIS`. Old worlds'
  sleepers kept their pods because nothing hard-codes a coordinate any more. Add a spot to the layout, never to a caller.
- **Draw the past and the present from one script.** The rooms are drawn by `tools/generate-bunker.py`: the bunker as
  built, then a copy aged by 103 years, written as `stasis_<room>_past` and `stasis_<room>`. A block-by-block remap of one
  blueprint (`PastBunker.past`, the old way) can't move a prop, cut a hole or drop rubble, and an overlay of `_` cells
  escapes `BlueprintPlacementGameTests` (everything beside a keep cell is only a note). Two full blueprints are each
  validated and placed in full. Marker cells are protected from aging, and a game test checks both twins keep them.
- **Slice rooms by ownership.** The script draws every room into one grid in bunker coordinates; each cell belongs to the
  room that drew it last, and a room's blueprint holds only its own cells (`_` elsewhere), so shared walls never
  disagree and no marker is placed twice. The room boxes come out of the script (it prints the `Room` lines for
  `BunkerLayout`).
- **Every change the years made has a cause.** Copper oxidises by zone (most near the cave's water, least in the sealed,
  dry ward); cracks gather where the blast came through the ceiling and round the breach; moss thins with distance from
  the cave; the planter's azalea became the tree. Random noise on its own reads as noise.
- **Check the dark before the game does.** `py -3 tools/generate-bunker.py --light` propagates block light through the
  present and the past (slabs and closed trapdoors block it vertically, stairs and full blocks entirely) and lists every
  floor cell a monster could spawn on, by room. The in-game `BUNKER_DARK` only prints the first few cells of a long list.
  It found containment's cells, the ward's corner under the mezzanine and the floor under the far balcony.
- **Cobwebs hang three clear blocks up.** The first pass put webs in the ward's two-high escape vent and at head height on
  the mezzanine; `cobwebs()` now wants three air cells beneath.
- **The bunker stays 13 high.** The Last Day's stairwell is a fixed blueprint that meets the vault 18 below Odessa's
  street, so `LastDayData.origin()` is pinned there and the rooms must keep their roof under the street. Under Odessa the
  rock poured round the past bunker stops at the rooms' ceilings (`PastBunker.rock`): above them start the city's cellars
  and subway steps.
- **One sleeper apart.** `HelixWard.draw` picks from the Last Day's group when the light appears (never a lone player,
  never when `BunkerData.labOpen()` is false, which includes legacy bunkers); `seal` claims the ward (`claimLab`, pod index
  `LAB_POD`) and doses them (`HelixWard.dose`: a random rollable power, dormant). `BunkerService.begin` doses again if a
  crash skipped it, and sends the ward's own captions and music cue.
- **Logs go in chests, not on lecterns.** `BunkerBuilder.finish` puts a `@log:<id>` book in a chest's middle slot,
  `BunkerBuilder.log` reads it back from a chest or a lectern, and opening a chest with a story note in it counts as
  reading it (`StoryDiscoveryEvents`).
- **A new block needs fresh facts.** `tools/blueprint.py validate` and its support rules read `tools/block-facts.json.gz`;
  after adding or removing a block, run `py -3 tools/test.py BlockStateFactsGameTests` and copy `build/block-facts.json.gz`
  over it.
- **Long edit scripts go in files.** On this machine a long heredoc passed to the shell failed with `ENAMETOOLONG` and
  another with a quoting error; write the script with the file tool and run it.

## Reusable patterns from Primatech's ruin (the surface over the bunker)

`story/bunker/PrimatechRuin` is what a new world has at spawn: Odessa's Primatech Paper, collapsed. What the player sees is in
[the-past.md](../the-bunker.md#the-first-five-minutes).

- **A ruin of a building is that building's plan, brought down.** `Landmarks.primatechPlan` draws the real Primatech on a
  `CityCanvas.plan` canvas, which remembers every block and writes nothing; the ruin moves it over the stair and collapses it.
  A change to Primatech reaches the ruin by itself. A hand-drawn "lobby" only ever looked like the entrance to something.
- **Cut a building by a height per column, then drop what no longer holds.** `standing(u, v)` gives the skyline, whole bays
  lose a storey so the top is broken and not a slope, and `holdUp` floods from the floor and removes whatever came loose.
- **Take the partitions out.** `Building` closes off the middle of each floor with a solid ring. In a cut-away that ring reads
  as a stepped grey cone inside the wings. The ruin keeps the outer walls and floors and adds columns.
- **Keep what names it.** The doors, the sign and the ends of the canopy are protected from the collapse. The canopy's middle
  is gone on purpose: whole, it hides the sign from anyone standing on the forecourt.
- **The world's spawn is inside the build.** A respawn lands on top of whatever stands within ten blocks of spawn, so the middle
  stays low and the tall wings stand outside that radius. `PrimatechRuinGameTests` checks this and walks the way out.
- **The heightmap counts trees as ground.** Grading from `MOTION_BLOCKING_NO_LEAVES` left every trunk in the ring as a stump
  with grass on top. `BunkerStair.land` walks down past logs, leaves and plants to the real ground, and `looseLeaves` removes
  any piece of a tree that no longer reaches a trunk on the ground, branches included.

### Scattered ruins

- The ten `ruins_*` blueprints come from `tools/generate-scattered-ruins.py` (December 2026: burnt, collapsed and ranch
  houses, filling station, diner, chapel, apartments in the `ruins` set; the Bennet house, Isaac's studio and Claire's
  refuge in `story_ruins`). Each is a 21-block plot built and aged like Odessa's outskirts, with **exactly one chest**
  (`finish` asserts it) holding the kind's loot table. Keep existing loot table IDs and painting markers; the script
  regenerates every NBT export and worldgen file. `tools/ruins-preview.init.gradle` photographs each from outside,
  above, its entrance and its chest (`-Ponly=a,b` for some). A set picks one structure per region by weight, so new
  kinds add variety, not density.
- **Building on protected ground.** The processor never replaces soil or stone, so template y=0 only fills dips:
  floors and paving are bottom slabs at y=1. `Ruin.chest` and `Ruin.bed` put a floor under themselves and `chest`
  clears the block above (a heap once buried one); `settle` drops anything left unsupported. **The story chest is
  never protected away:** with vanilla's `protected_blocks` a ruin on a slope, a riverbed or a tree trunk lost its
  chest (and its books) in three of ten preview sites, so `RuinsTerrainProcessor` always places a cell with a
  `LootTable` and clears the cell above it (water under the sea).
  `ScatteredRuinsGameTests.aHillNeverSwallowsTheStoryChest` buries every ruin to check. Every ruin needs some wooden
  slabs where `RuinWater.looseBoard` picks them (the first diner and gas station had none, so nothing floated when
  flooded).
- **How rare they are** is in `worldgen/structure_set/ruins.json` and `story_ruins.json`. When a blueprint changes, keep
  its loot and painting markers.
- **Books in ruins are written by `tools/generate-ruin-loot.py`** (each kind's own tales plus the shared `ruin_tales`
  and `survivor_journals` pools; pages at most 236 characters, titles 32). Every signed one is a `StoryDiscoveries`
  note (`RUIN_TALES`). **Claire's days are per reader:** `story/bunker/ClaireLoot` is a global loot modifier
  (`loot_modifiers/claire_journals.json`, amounts per table: whole part always, fraction a chance) that adds
  `ClaireJournals.next(player, n)`, the first days the opener has neither found nor carries, so every player reads
  Day 1 to Day 3892 in order. `RuinStoryGameTests` checks the order, the pages, and that every tale can drop.
- Ordinary ruins use 48-chunk placement regions (separation 20), story houses 96 (separation 40), keeping the old salts.
  These are candidate regions, not guaranteed distances or a promise of one ruin per region: biome checks still apply.
- Their jigsaw pools use `ancient_ruins`: `RuinsTerrainProcessor` (vanilla's protected blocks, except the loot chest)
  followed by `RuinsWaterProcessor`. The terrain tag keeps soil, stone, tree trunks and leaves; air cells must not
  carve hills flat. **Water must not be protected** or it prevents the ruin from being placed underwater. Keep
  construction in ordinary masonry and timber rather than turning sparse discoveries into metal, quartz or gem
  quarries.
- **Anchor in the seabed, not the water surface.** Every scattered ruin projects onto `OCEAN_FLOOR_WG`;
  `OdessaRuins.ground` likewise ignores water. `RuinWater.flooded` leaves rooms flooded, waterlogs compatible blocks
  and removes terrestrial foliage. The processor raises barrels (including inventory or lazy loot NBT) and selected
  loose wooden slabs to the first air cell above their water column. Append salvage after air cells, respect the
  current generation chunk's full-height clipping box, and never break through ice or a roof. Ordinary loot chests stay
  below. Odessa chooses each cache's floating position before filling it, records the raised journal position and skips
  the cupboard pedestal over water; `RuinWater.driftwood` supplies nearby boards. Nothing ticks or replenishes salvage.
  `ScatteredRuinsGameTests` checks deep water, per-chunk placement, journals, lazy loot and an actual flooded city district.
  Use `tools/ruins-preview.init.gradle -Pocean` for natural seabed and surface photographs.

## Reusable patterns from the bunker rework (the original rooms)

These are about the original rooms (`BunkerLayout.LEGACY`), which worlds built before the rebuild still have.

The stasis bunker (`story/bunker/`) was reworked in November 2026: the lab and infirmary grew, the plain rooms gained
structure, and the way out became the Last Day's own vault and stair, a hundred years on. What the player sees is in
[docs/the-past.md](../the-bunker.md).

- **The way out is drawn in code.** `BunkerStair` builds the vault, the switchback and (through `PrimatechRuin`) the ruined building at spawn, because
  its depth depends on the terrain (about 31 blocks on a normal world). Two lanes (the south one beside the vault, the
  north one behind a divider) climb along x 3..12 and turn on landings at both ends; the number and length of flights
  are worked out from the depth, so the last step is always the lobby's floor. The top flight stays open to the sky as
  a railed slot, as Primatech's lobby has it. A world too shallow for it (`BunkerStair.fits`, under 12) keeps the ladder.
- **One look, two times.** The vault, the hazard stripe, the rails and the SUBLEVEL 4 sign copy the Last Day's
  (`lastday_stairwell`, `PrologueService.vault`, `Landmarks.safeHouse`), so a player who lived the Last Day recognises
  the door they came through. The present's version is stuck open off its hinge, cracked, and grown over.
- **Vines need a face or a vine above.** A vine hung across a doorway is held by the vine above it, back to one on the
  lintel; one placed against air, glass or iron bars can't stay. Lichen, cave vines and hanging roots need the block
  above or behind them too. The audit finds the ones that don't.
- **Build into free rock, keep the pins.** The lab grew east and up and the infirmary west, keeping every cell that code,
  tests and `BunkerLayoutUpgrade` read (chests, lecterns, cots, survivor spots, lights). Moving the anchor with the
  growth keeps old cells at their world positions. Bunkers are built once, so all of this reaches new worlds only;
  existing worlds keep their rooms, ladder and hatch.
- **Audit the bunker too.** The bunker preview prints `BUNKER_AUDIT` for the rooms, the stairwell and the lobby. It
  photographs the vault, the stairwell, the slot and the lobby (`bunker-18` to `bunker-21`).

- **The guide starts in the player's reachable cell.** Choosing a cheaper goal-distance cell across a wall sent
  the thread through unrelated doors. `LastDayGuide.nearest` uses the actual cell first, then visible nearby cells;
  its weighted distance map penalizes doors and stores legal parent steps rather than guessing a downhill neighbour.
  `GuideRouteGameTests` checks street preference without losing necessary doors. `IntroDirector` guards the final
  blast cue once per prologue; `LastDayWave` and `LastDayCrumble` must not add shelter or masonry explosion booms.

## From weapons-and-dampener.md (taken out of the live notes, January 2027)

- **A gun placed in a structure that may already exist.** Noah's Nullifier (`story/bunker/BunkerNullifier`) is put
  down by the bunker's 20-tick upkeep, once per bunker (`BunkerData.nullifier`), into the first container among its
  markers (`gun:nullifier`, the floor safe drawn by `tools/generate-bunker.py`; then `log:bennet4r`; then
  `loot:security`), so bunkers built before the safe get it too. `Nullifier.charged(rounds)` makes a gun with part of a
  battery. It waits while a marker's chunk is unloaded, but **skip cells outside the build height first**: a deep room
  left out of a shallow world has its markers below the floor, where `isLoaded` is always false, and the first version
  waited forever. `RuinStoryGameTests.noahsNullifierWaitsInTheBunkerOnce` checks it.
