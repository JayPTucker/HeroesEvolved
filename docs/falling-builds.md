# The builds that fall with you (2.0 design)

**Not built yet.** This is the design for review. Part of [2.0-plan.md](2.0-plan.md), section 4.

When the black hole takes everyone to the new world, their builds are torn loose with them. You see them adrift in
space, and later yours comes down out of the sky and crashes near you, mostly destroyed. Nobody keeps a finished base,
and nobody's base is simply gone.

Each point is marked **Decided** (the user, December 22, 2026) or **Proposed** (Claude's default, for the user to
accept or change). Every number here is proposed.

## What players see

1. **In space.** Everyone's builds hang among the pieces of the End, turning slowly in the sun's light. (Decided)
2. **The rift.** It drags the builds in with you, and they start to break apart. (Proposed)
3. **The crash.** After you come round in your crater and the pieces of the End are down, your build comes last: burning,
   heard for a long way, its blocks scattered where it strikes. (Decided: it falls and scatters. Proposed: last)
4. **The wreck.** One big piece you can still recognise, in a crater, with smaller pieces and loose blocks round it. It
   is yours to pick through or build on. (Proposed)

The build in the old world is **not touched**. What falls is a copy. (Proposed)

## First: an admin marks the builds

**Decided:** to begin with, an admin marks each build with two corners, as WorldEdit does. No player has to do anything,
and builds of players who are offline or have stopped playing can be saved too.

**Proposed**, all under `/heroesevolved builds`, with a **Builds** row in the admin console:

| Command | What it does |
| --- | --- |
| `builds mark` | Turns marking on or off for you. While it is on, hit a block with an empty hand for corner 1 and use a block for corner 2 |
| `builds pos1`, `builds pos2` | The same two corners, at the block you look at (or your feet, in the open) |
| `builds save <name> <player> [more players]` | Copies what is in the box to a file in the world's folder and says whose it is. Works for offline players. Same name again: takes a fresh copy |
| `builds list` | Every saved build: whose, how big, when it was copied, whether it has fallen |
| `builds show <name>` | The box again, and how much of it would come through |
| `builds tp <name>` | To where it stands in the old world |
| `builds refresh [name]` | Fresh copies of one or all of them: do this just before the last fight |
| `builds remove <name>` | Forgets the copy |
| `builds space` | Shows only you the space scene with the builds in it |
| `builds drop <name>` | Brings it down near you now, in the new world, to test the crash |

- While you mark, the box is drawn round the build with its size, its number of blocks, and how many of them can't come
  through. Only you see it.
- **Largest:** 64 blocks a side. A bigger base is marked by its best part.
- **One build per player.** Several players can share one, and it falls once, near whichever of them comes down first.
- **The ground comes too.** Whatever is in the box is copied, so take a few blocks of earth under the floor. Its underside
  is rounded off, so it hangs in space as a torn-out piece of land and not as a cube.
- **Copy before changing the modpack.** A copy only holds what was there when it was taken. If a mod is removed first, its
  blocks are already gone from the build.

## Later: the game finds them itself

**Decided:** after that the game records each player's build on its own: the one their **bed** is in, from the record of
blocks players have placed.

**Which record.** Vibe's block history can't do it: it forgets after three in-game days and keeps only the newest 64
changes in a chunk. But the mod already has a second record that never forgets, the one that stops villages building over
players' blocks (`village/PlayerBuilt`). It knows every block a player put down that still stands. It doesn't know which
player, and it doesn't need to: the bed says whose build it is.

**Proposed:**

- Start at the bed you wake in, and take every player-placed block joined to it, stepping over gaps of up to two blocks.
  Stop 32 blocks out each way, so a road or a rail line doesn't drag in the neighbours. Add three blocks of the ground
  underneath.
- **Taken as you sleep,** at most once an in-game day, a slice at a time so nobody feels it. The copy is then ready when
  the hole takes you, wherever you are.
- **Two beds in one build** make one shared build.
- **An admin's mark always wins** over what the game found.
- Only in the old Overworld.

**What it will miss,** and why marking by hand comes first:

- Blocks placed before the record existed (it was added on November 21, 2026).
- A home dug into a mountain: its walls are natural stone nobody placed, so only the furniture counts.
- Blocks placed by a machine that doesn't act as a player. Create's Schematicannon may be one; to be tested.

## What is left after the crash

**Decided:** the build comes down mostly destroyed, its blocks scattered, and nothing from a mod the new world leaves out
survives.

| What | What happens to it |
| --- | --- |
| Blocks of a mod left out of the new world ([the config's](the-new-world.md) `excludedMods`; `alwaysKeep` wins) | Always destroyed |
| Blocks of a mod no longer installed | Always destroyed |
| Anything with something inside it: chests, barrels, drawers, machines | Destroyed, contents and all. Nothing stored ever comes through |
| Valuable blocks: ores, blocks of metal or gems, netherite, beacons and the like (a tag servers can change) | Always ash, or players would want a vault marked and not a house |
| Signs, beds, banners, heads | **Always come through,** in the big piece, with their writing and patterns |
| Everything else | About a third of it: a quarter in the big piece, the rest scattered |

- **It breaks in chunks, never in random holes.** The big piece is what stood round the bed (or the thickest part of the
  build, without one), broken off along a rough edge and split into two or three slabs that have each dropped a block or
  two. Six to ten smaller pieces, two to four blocks across, lie round the crater with loose blocks between them.
- At most 8,000 blocks in the big piece and 3,000 round it, however large the build was.
- Broken edges are charred and smoking for a while. Nothing goes on burning.
- **Where:** 150 to 400 blocks from its owner, on open land. Never in or near a town, on something a player has built
  in the new world, by a dungeon or relay station, or near where anyone stands or landed.
- What is left counts as built by a player, so towns leave it alone.

Ships and machines moving under Create or Create Aeronautics aren't standing blocks and probably won't be copied. Take
them apart, or land them, before marking. To be tested.

## In space

**Proposed:**

- The drift is 11 seconds today and turns to the sun after two and a half. With builds saved it is about **8 seconds
  longer**, all before that turn, so the builds have the sky to themselves. With none saved it stays as it is.
- **Yours passes closest.** The rest hang farther out, each turning its own way, none in front of the sun or Earth.
- Every saved build is there, even one whose owner isn't. It falls only when its owner comes through.
- Someone who comes later, through a rift, sees them too, and brings their own down with them.

## Building it

Order: marking and the copies, then the wreck and the crash, then space, then the automatic record. The first can be used
on the current server as soon as it exists, whatever happens to the rest.

**Wait for two unfinished pieces of work to be merged first:** the landing and volume title (`newworld/`, `meteor/`,
uncommitted in the main folder) and the towns and flare (worktree `towns-build`). Marking and copying touch neither.

| Part | Start from |
| --- | --- |
| The copy | Vanilla's `StructureTemplate` (any size, and a block whose mod is gone loads as air). Keep block entity data only for signs, banners, beds and heads |
| Drawing one | `client/effects/setpiece/OldLandView`, which builds copied ground once into the game's own chunk layers. It takes a `BreachSnapshot`, a ball at most 61 blocks across, so this needs a box of its own |
| Space | `endgame/hole/DriftGeometry` (the clock both sides read; `HoleGeometry.CROSS_AFTER` follows its length) and `DriftArt.pieces` |
| The fall | `newworld/Landfall` (what is still owed to someone and comes when they are next on), `Meteors.endChunk`, `Impact.endHeap`, `LandingSpots` |
| What survives | `NewWorldGen.rules().keeps(...)`: the same question the new world's land and loot ask |
| The record | `village/PlayerBuilt` |

Things that will go wrong if nobody thinks of them:

- **Beds, signs, banners and chests aren't in the chunk layers.** The game draws them separately, so they would be missing
  in space and in the falling pieces unless they are drawn as well. Many mods' machines are the same.
- **A big build is a big packet.** Leave out blocks nobody can see (all six sides covered), send it in parts, and send it
  while the hole holds people, before the film.
- **Shader packs:** textured blocks drawn in the space scene have to be photographed with a pack on too
  ([agents/shaders.md](agents/shaders.md)).
- **The server places the wreck as the drawing lands,** a slice a tick, on ground made beforehand.
- Tests: a build with a chest, a sign, a left-out mod's block and a diamond block comes through with only the sign; an
  offline player's build; two owners and one wreck; no wreck near a town; the drift's length with and without builds.

## Questions for the user

1. Should a build whose owner **stays in the old world** be seen in space? *Proposed: yes, and it falls only if they come.*
2. Builds that belong to **everyone** (a spawn town, a shared arena): one wreck near the first person to land, or none?
   *Proposed: one.*
3. Is **a third** the right amount to survive, or should it be less?
