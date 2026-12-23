# The builds that fall with you

When the black hole takes everyone to the [new world](the-new-world.md), their builds are torn loose with them. You see
them adrift in space, and later yours comes down out of the sky and crashes near you, broken open. **At least half of it
survives.** Nobody keeps a finished base, and nobody's base is simply gone.

For now an **admin marks the builds**. Later the game will find them by itself, from your bed ([below](#later-the-game-finds-them-itself)).

## What players see

1. **In space.** Everyone's builds hang round you, each torn out with the ground under it, turning slowly, blocks
   drifting off them. **Yours is the first thing you see.** Up to 24 are there: yours, then everyone's, then the
   biggest. The rift drags them in after you.
2. **The crash.** A little over a minute after you are on your feet in the new world, a line in chat tells you to look
   up. Your build comes over your head, burning and shedding blocks, and about nine seconds later strikes the ground ahead
   of you. A ring on the ground fills as it falls: stay out of it.
3. **The wreck.** Once the dust clears (15 seconds) there is a crater with one big piece you can still recognise, smaller
   pieces and loose blocks strewn round it. It smokes for about seven minutes, and a line tells you which way it is and
   how far. It is yours to pick through or build on.

Your build in the old world is **not touched**. What falls is a copy.

- It comes down **120 to 260 blocks away**, on open land: never within 80 blocks of a player, on anything a player has
  built, or on a town or other structure.
- It comes **once**. If you have more than one, the next follows 45 seconds later or more.
- Leave before it comes and it waits for you.
- **A build whose owner stays in the old world** is still seen in space. It falls only if they come through.
- **A build shared by several players** falls once, for whichever of them is there first.
- **Everyone's builds** (a spawn town, a shared arena) are seen in space and **never fall**.

## What is left after the crash

| What | What happens to it |
| --- | --- |
| Blocks of a mod left out of the new world ([the config's](the-new-world.md) `excludedMods`; `alwaysKeep` wins), or no longer installed | Always destroyed |
| Chests, barrels, shulker boxes, furnaces, hoppers and whatever else keeps things in it (Create's vaults and toolboxes, drawers, cabinets and other mods' chests too) | **Every one comes through,** and **half of the stacks inside are ash**, picked at random over all of them together |
| Blocks that do something: machines, spawners, beacons, enchanting tables. Ender chests too: what is in them isn't in the build | Destroyed |
| Valuable blocks: ores, blocks of metal or gems, netherite and the like (tag `heroesevolved:fall_turns_to_ash`) | Always ash |
| Leaves, plants, water, fire | Burnt away |
| Signs, beds, banners, heads | **Always come through,** with their writing and patterns (up to 24 outside the big piece) |
| Everything else | As much of it as makes **about 60% of the whole build**: most in the big piece, the rest scattered. A few blocks at the broken edges are charred |

**How the half is counted.** Against every block you built, those that never come too, so a wall of leaves or a room of
machines is part of what is lost, and more of the rest comes to make up for it. With the charred blocks left out, at least
half still stands as you built it. Only a build that is mostly things that never come (leaves, machines, blocks of metal, a
mod left out of the new world) keeps less than half: then everything else in it comes. `builds save` tells an admin how much
that will be.

**What is in the chests:**

- A stack burns whole and leaves as much Ash in its slot. The share is the server's to set
  (`chestAshPercent`, [the-new-world.md](the-new-world.md)).
- A shulker box or bundle inside a chest comes through, and what is in it burns like the rest.
- Items of a mod left out of the new world are always ash, and so are old radios. They count toward the half.
- The story's one-of-a-kind things (Hiro's sword, the Haitian's necklace and the like) are never copied: the real one is
  still in the chest in the old world. **Carry those yourself.**
- A chest of loot nobody has opened comes down empty, and stays unopened in the old world.
- Chests that aren't in a piece lie about on their own. Nothing else lands on top of them.

It breaks in chunks and never in random holes. The big piece is what stood round the bed, or the thickest part of the
build without one. If the box holds several houses that don't touch, the next one comes too, beside it. A part that hung in
the air comes down to the ground. Broken edges are charred. At most about 3,000 blocks lie round the big piece: a bigger
build keeps more of itself in one piece instead.

What is left counts as built by a player, so towns leave it alone.

## For admins: marking the builds

Everything is under `/heroesevolved builds` (permission level 2), and the admin menu's World page (New world) has **Old builds, falling**.

1. `/heroesevolved builds mark`, then with an **empty hand** left-click one corner and right-click the opposite one. Only
   you see the box. Nothing is broken or opened while you mark.
2. `/heroesevolved builds save <name> <player>`. It says how big it is and how much of it would come through.
3. `/heroesevolved builds mark` again to stop.

| Command | What it does |
| --- | --- |
| `builds mark` | Marking on or off for you |
| `builds pos1`, `builds pos2` | The same two corners, at the block you look at (up to 64 blocks off), or the one you stand on |
| `builds save <name> [player]` | Copies the box and says whose it is. Works for offline players who have joined before. An existing name with no player keeps its owners |
| `builds save <name> everyone` | Nobody's in particular: seen in space, never falls |
| `builds share <name> <player>`, `builds unshare ...` | Adds or removes an owner |
| `builds list` | Every build: whose, how big, when it was last copied and why, whether it has come down |
| `builds show <name>` | Its box becomes your marked box, so you can move a corner and save it again |
| `builds tp <name>` | To where it stands |
| `builds refresh [name]` | Copies one or all of them again now |
| `builds remove <name>` | Forgets it and its copies (never what stands in the world) |
| `builds space [player]` | Shows them the space scene with the builds in it |
| `builds drop <name> [player]` | A test: brings it down near them now, in whatever world they are in. **It leaves a real crater and a real wreck**, and doesn't count as having come down |
| `builds again <name>` | One that has come down may come again |

- **The largest box is 64 blocks a side.** Mark a bigger base by its best part, or as several builds.
- **Take a few blocks of ground under the floor.** The ground hangs under the build in space, its underside rounded off,
  and never comes through as part of the wreck.
- **Every build is copied again whenever anyone goes to the End,** even one player, by portal or command. Nothing needs to
  be loaded or online. They are done one after another, so nobody feels it. If nothing is left of a build by then, its
  last copy stands.
- **Don't let two boxes overlap:** what is in both, chests too, would come down twice. `save` warns you.
- The copies are in the world's folder, `heroesevolved_builds/<name>.nbt`, with the one before it beside it as
  `<name>.before.nbt`.
- **Copy before changing the modpack.** If a mod is removed first, its blocks are already gone from the build.

**What a copy leaves out:** anything that isn't a block (item frames, paintings, armor stands, animals), and ships or
machines moving under Create: land them or take them apart first. Beds, chests, signs, banners and heads are copied, but
the game draws them separately, so they aren't seen on a build while it is in space or falling.

## Later: the game finds them itself

**Decided (December 22, 2026), not built yet:** after that the game records each player's build on its own: the one their
**bed** is in, from the record of blocks players have placed.

**Which record.** Vibe's block history can't do it: it forgets after three in-game days and keeps only the newest 64
changes in a chunk. But the mod already has a second record that never forgets, the one that stops villages building over
players' blocks (`village/PlayerBuilt`). It knows every block a player put down that still stands. It doesn't know which
player, and it doesn't need to: the bed says whose build it is.

**Proposed:**

- Start at the bed you wake in, and take every player-placed block joined to it, stepping over gaps of up to two blocks.
  Stop 32 blocks out each way, so a road or a rail line doesn't drag in the neighbours. Add three blocks of the ground
  underneath.
- **Found as you sleep,** at most once an in-game day; copied again with the rest when anyone goes to the End.
- **Two beds in one build** make one shared build.
- **An admin's mark always wins** over what the game found.
- Only in the old Overworld.

**What it will miss,** and why marking by hand comes first:

- Blocks placed before the record existed (it was added on November 21, 2026).
- A home dug into a mountain: its walls are natural stone nobody placed, so only the furniture counts.
- Blocks placed by a machine that doesn't act as a player. Create's Schematicannon may be one; to be tested.

The space scene is still 11 seconds. A longer one, so the builds have the sky to themselves for longer, was proposed and
isn't decided.
