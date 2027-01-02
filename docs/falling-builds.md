# The builds that fall with you

What you built in an old world can come with you into the [new one](the-new-world.md). You see it adrift in space as you
fall, and later it comes down out of the sky and crashes near you, broken open. **At least half of it
survives.** Nobody keeps a finished base, and nobody's base is simply gone.

**A build can be any size,** a hut or a whole walled town ([how big](#how-big)).

**A new world begins with nothing in it from the old one.** An admin brings builds over from the admin menu: see
[Bringing builds from an old world](#for-admins-bringing-builds-from-an-old-world).

## What players see

1. **In space.** Everyone's builds hang round you, each torn out with the ground under it, turning slowly, blocks
   drifting off them. **Yours is the first thing you see.** Up to 24 are there: yours, then everyone's, then the
   biggest. Each has the room its own size needs: a hut hangs close by, a town far off behind it, and none of them touch
   or hide another. The rift drags them in after you.
2. **The crash.** A little over a minute after you are on your feet in the new world, a line in chat tells you to look
   up. Your build comes over your head, burning and shedding blocks, and about nine seconds later strikes the ground ahead
   of you. A ring on the ground fills as it falls: stay out of it. A great one (over 64 blocks wide or tall) comes down
   whole, on a slab of the rock it stood on, over rather longer, and its ring is as wide as it is.
3. **The wreck.** Once the dust clears (15 seconds) there is a crater with one big piece you can still recognise, smaller
   pieces and loose blocks strewn round it. It smokes for about seven minutes, and a line tells you which way it is and
   how far. It is yours to pick through or build on. A great one leaves no crater: it is driven into the ground where it
   lands and stands there as a ruin, with streets, lawns and yards under what is left of it.

Your old world is **not touched**. What falls is a copy.

- It comes down **120 to 260 blocks away**, on open land: never within 80 blocks of a player, on anything a player has
  built, or on a town or other structure. In steep country it may go further to find level ground, a few hundred blocks more.
- **Never on the first town.** The whole wreck, down to its last loose block, lies at least 24 blocks clear of the town's
  houses, its streets and Peter's barn. It keeps off the place where the light of Chapter Two comes down as well.
- **Never at anybody's door.** It keeps 24 blocks clear of wherever a player [lives](village-growth.md#nothing-is-built-at-your-door).
- **Never floating.** It picks level ground: no cliff's edge, no ravine, no island in the sky. The ground is then filled up
  under all of it that stood on land before, however deep, with a slope of earth down from there. A house built on a hillside
  gets its hillside back under its upper rooms, a cellar goes into the ground, and a cave right under the floor is filled. What
  comes loose as it breaks falls onto whatever is under it.
- **A great one comes down further off,** so that nobody is under any part of it: a
  town 144 blocks wide at least 160 blocks away, one 512 wide at least 420, and more if there is no good ground nearer. It
  keeps its whole width clear of every player, the first town and the ring round it where everyone lands, Noonday, the relay
  masts, the Halcyon Drift, the lighthouse and every other build that falls.
- **If there is no open ground for it round you,** it stays up and looks again 45 seconds later, round wherever you are then.
- **Whoever comes to the new world later** doesn't land on a build that has already come down there.
- It comes **once**. If you have more than one, the next follows 45 seconds later or more.
- Leave before it comes and it waits for you.
- **Brought over while its owner is already in the new world,** it comes down a minute or so later, wherever they are then.
- **A build shared by several players** falls once, for whichever of them is there first.
- **Everyone's builds** (a spawn town, a shared arena) are seen in space and **never fall**.

## What is left after the crash

| What | What happens to it |
| --- | --- |
| Blocks of a mod left out of the new world ([the config's](the-new-world.md) `excludedMods`; `alwaysKeep` wins), or no longer installed | Always destroyed |
| Chests, barrels, shulker boxes, furnaces, hoppers and whatever else keeps things in it (Create's vaults and toolboxes, drawers, cabinets, fridges, bins, shipping containers, gun racks, storage drives and other mods' chests too) | **Every one comes through,** and **half of the stacks inside are ash**, picked at random over all of them together |
| Blocks that do something: machines, spawners, beacons, enchanting tables. Ender chests too: what is in them isn't in the build | Destroyed |
| Valuable blocks: ores, blocks of metal or gems, netherite and the like (tag `heroesevolved:fall_turns_to_ash`) | Always ash |
| Leaves, plants, water, fire | Burnt away |
| Signs, beds, banners, heads | **Always come through,** with their writing and patterns (up to 24 outside the big piece, and up to 400 of a great build) |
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
- A drawer that shows one thing in several sizes (blocks, ingots, nuggets) is one stack: all of it comes or all of it burns.
- **Storage networks:** the drives come, their cables and controllers don't, so take the cells and disks out by hand.
  - An **AE2** cell always comes, and half of the kinds of item in it are ash.
  - A **QIO** drive always comes too, and half of the kinds in it are gone. Its drive array is on no frequency any more.
  - A **Refined Storage** disk is one stack: it burns whole, or comes with everything on it. It is the same storage as the old
    one, so what you take out in the new world is gone from the old one too.
- Gem cases and enchantment libraries (Apotheosis) keep all they had: those aren't stacks.
- A store stands even where it couldn't be placed (a freezer with something on top).
- Items of a mod left out of the new world are always ash, and so are old radios. They count toward the half.
- The story's one-of-a-kind things (Hiro's sword, the Haitian's necklace and the like) are never copied: the real one is
  still in the chest in the old world. **Carry those yourself.**
- A chest of loot nobody has opened comes down empty, and stays unopened in the old world.
- Chests that aren't in a piece lie about on their own. Nothing else lands on top of them.

It breaks in chunks and never in random holes. The big piece is what stood round the bed, or the thickest part of the
build without one. If the box holds several houses that don't touch, the next one comes too, beside it. A part that hung in
the air comes down to the ground. Each smaller piece lies on the most level spot near where it was thrown. Broken edges are charred. At most about 3,000 blocks lie round the big piece: a bigger
build keeps more of itself in one piece instead.

**A great build is torn all over instead of at one end.** Bites as wide as a house are gone out of every part of it, about as
much out of one as out of another, so something of every street still stands, and most of what was torn off lies near where it stood. At most about 12,000 blocks
lie loose. The ground it stood on comes with it, partly burnt, and the new world's land is raised or dug to meet it, sloping up or down
to it over 32 blocks all round.

What is left counts as built by a player, so towns leave it alone.

## For admins: bringing builds from an old world

On the admin menu's **World** page, pick **Import old builds**. It reads another world's folder while this one runs. That
world is never changed, and nobody has to start it.

1. **Put the old world where it can be found.** In singleplayer there is nothing to do: every world in your list of worlds is
   offered. On a server, put the old world's folder beside the new one's, in the server's own folder. If it can't go there,
   `heroesevolved/old-worlds` in the game's folder does too.
2. **Look in "Old world".** It finds two kinds of build:
   - **every build an admin marked there** ([below](#for-admins-marking-the-builds)), with its name and its owners;
   - **every home somebody has a bed in,** marked or not. It follows what was built out from the bed, over gaps of two blocks,
     up to 64 blocks each way, and takes three blocks of the ground under it. Two beds in one home make one shared build. It is
     named for whoever sleeps there, `jo_home`.
3. **Bring all that was found,** or press one of them. Each is then one of this world's builds, and falls once, near whoever it
   belongs to: a minute or so after they are on their feet in the new world, or after you bring it if they already are.

| Command | What it does |
| --- | --- |
| `builds import` | The old worlds there are, what was found and what was brought |
| `builds import <world>` | Looks through one |
| `builds import <world> all` | Brings everything that was found in it |
| `builds import <world> bring <name> [player]` | Brings one. Name a player to make it theirs: that is how you change whose it is |
| `builds import <world> box <dimension> <from> <to> <name> [player]` | Brings whatever stands between two corners there, if it was neither marked nor lived in. The corners are the ones F3 shows in the old world |
| `builds share <name> <player>` | Gives one that was brought another owner. A build with no owner never falls |

- **Half of what is in its chests is ash,** as for any build that falls ([What is left](#what-is-left-after-the-crash)).
- **Keep the old world's mods in the pack until you have brought its builds,** or their blocks come as nothing.
- **Storage that keeps its things in the world and not in the block comes empty:** Refined Storage disks and Mekanism's QIO. Take
  what you want out of them, into chests, before you copy the old world.
- With nothing but `data/heroesevolved_builds.dat` and the `heroesevolved_builds` folder of an old world, its marked builds
  can still be brought, as they were when they were last copied.

## For admins: marking the builds

Marking is done in the old world, before its folder is copied. It is only needed for what nobody sleeps in, or for a base you
want cut to an exact box.

Everything is under `/heroesevolved builds` (permission level 2), and the admin menu's World page (New world) has **Old builds, falling**.

1. `/heroesevolved builds mark`, then with an **empty hand** left-click one corner and right-click the opposite one. Only
   you see the box. Nothing is broken or opened while you mark. The corners can be as far apart as you like: go from one to
   the other, or stand at each and use `pos1` and `pos2`.
2. `/heroesevolved builds save <name> <player>`. It says how big it is and how much of it would come through. A great one is
   copied over the next seconds, wherever you go, and you are told when it is saved.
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
| `builds drop <name> [player]` | A test: brings it down near them now, in whatever world they are in. **It leaves a real crater and a real wreck**, and doesn't count as having come down. It looks for ground only once: if there is none, they are told so and nothing falls |
| `builds again <name>` | One that has come down may come again |

- **There is no largest box.** Mark the whole base ([how big](#how-big)).
- **Take a few blocks of ground under the floor.** The ground hangs under the build in space, its underside rounded off,
  and never comes through as part of the wreck.
- **Every build is copied again whenever anyone goes to the End** of the world it stands in, even one player. Nothing needs to
  be loaded or online. They are done one after another, a little each tick, so nobody feels it. If nothing is left of a
  build by then, its last copy stands.
- **Don't let two boxes overlap:** what is in both, chests too, would come down twice. `save` warns you.
- The copies are in the world's folder, `heroesevolved_builds/<name>.nbt`, with the one before it beside it as
  `<name>.before.nbt`.
- **Copy before changing the modpack.** If a mod is removed first, its blocks are already gone from the build.

**What a copy leaves out:** anything that isn't a block (item frames, paintings, armor stands, animals), and ships or
machines moving under Create: land them or take them apart first. Beds, chests, signs, banners and heads are copied, but
the game draws them separately, so they aren't seen on a build while it is in space or falling.

### How big

There is no limit to set, and nothing is cut off. Everything about a build is done a little at a time, so the server goes on
running meanwhile, and only the blocks in it take up room, not the air in its box. What a bigger one costs is time and
memory. The biggest tried, on a test server with four processor cores:

| | A town 144 by 144, 110 tall | A town 512 by 512, 217 tall |
| --- | --- | --- |
| Blocks | 123,024 | 1,874,159 |
| Copied in | 1 s | 8 to 19 s |
| Sent to each player, for space and for the fall | 45 KB each | 76 KB and 181 KB |
| Finding and making the ground for it in the new world | 16 to 20 s | 65 to 75 s |
| Setting the wreck down after it strikes, and lighting it | 2 to 3 s | 18 to 26 s |
| Longest any one tick was held up by it | 0.04 s | 0.16 s |
| Memory in use at the most, the whole server's | 0.8 GB | 1.7 GB |
| Still stands | 60%, with every chest and sign | 60%, with all 3,451 chests and all 1,104 signs |

- **It comes only when its ground is ready,** so a very big one can keep its owner waiting a minute or two longer.
- **The new world's land is what takes longest,** and a server with players spread about already makes a lot of it. Give it
  about 2 GB of memory more than it needs without them.
- In space and as it falls, a build several hundred blocks wide is drawn in cubes of two or three blocks. What lands is
  always the real blocks.
- Something the size of a whole world (over two thousand million blocks in the box) can't be marked.

