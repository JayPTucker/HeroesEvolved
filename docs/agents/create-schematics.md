# Create schematics

How to make `.nbt` schematics that work when a player prints them, with Create's Schematicannon or in creative: buildings,
machines, and (in [create-vehicles.md](create-vehicles.md)) airships, planes, cars and trains. This is about builds for
players of the mod pack; structures the mod itself places are blueprints
([the building skill](../../.claude/skills/minecraft-building/SKILL.md)), whose rules for looks, depth, stairs and block
states apply here too.

Learned in December 2026 with Minecraft 1.21.1, NeoForge, Create 6.0.10, Create Aeronautics 1.3.3 (Sable 2.0.6), Crafts &
Additions 1.7.2, AE2 19.2.20, Mekanism 10.7.19, TaCZ 1.2.0 and Macaw's mods. Check again after a big update.

**How sure is each rule?** *Tested*: seen in a real test game. *Code*: read in the mod's code, not seen running. *Web*:
reported by others. Where nothing is said, it is tested.

## The loop

1. **Write the design as a script** that fills a map of position to block state and data, not by hand: cheap to change, and
   the script can check itself. Draw it before printing it.
2. **Check on paper**: every state is real, every kinetic part turns the right way below its stress limit, nothing floats,
   the moving parts are exactly the ones you meant.
3. **Print it in a test game with a real cannon**, then run it: put real items in and say what must come out. Compare every
   block with the file. A picture proves nothing about a machine.
4. **Print it in all four rotations.** Players rotate. Never mirror: it breaks arms, crafters and airships.
5. **Look at it** in game at eye height, from every side, with the doors open.
6. **Write a card** for the player: what to pour, fuel, click and link after printing, in order. Every machine needs one,
   because fluids, fuel and most settings do not print.

A test print from code: put down a `schematicannon` with a `creative_crate` beside it, put the schematic item (with its
file, owner, anchor and rotation components) into inventory slot 0, and start it. For the creative way, load a
`SchematicPrinter` and pass each block to `BlockHelper.placeSchematicBlock`. To compare, place the template into a
`SchematicLevel` and read both. A windowless game-test server with only Create and Sable runs this in about 1.5 GB. It has
no player near, so **nothing gets random ticks**: crops and dripstone stand still there.

## The file

A `.nbt` schematic is a gzipped vanilla structure template: `size`, `palette`, `blocks` (`pos`, `state`, `nbt`), `entities`,
`DataVersion` (3955 for 1.21.1). It goes in the `schematics` folder and is uploaded at a Schematic Table.

- **256 KB a file** on a dedicated server (`maxTotalSchematicSize`), 10 uploads a player. 36,000 blocks came to 109 KB.
- **Write no block data, or all of it.** A missing number reads as 0 and a missing choice as the first one. A motor whose
  data lacks `ScrollValue` stands still; one with no data at all takes its default.
- Positions inside block data (`Pos`, `Controller`, `Connections`) must be **int arrays**. As lists they are ignored.
- Leave out speeds, networks and sources: the game works them out.
- Save everything **at rest**: no `Running`, no `state=moving`, nothing powered, lit or waterlogged, no assembled contraption.
- Create drops half a bed, or half of any two-part block, while loading the file, and the cannon never hears of it.
- **A file from an older Minecraft** (tested with 1.20.1) loads with no upgrade step. Blocks, simple filters and link
  networks come through; List and Attribute Filters come out blank.

## What printing does

| | Schematicannon | Creative print |
| --- | --- | --- |
| Speed | about 2 blocks a second, 1 gunpowder per 400 blocks (code) | all at once |
| Air in the file | clears terrain only in "replace with empty" mode | never clears anything |
| `structure_void` | skipped (code) | **placed**, so leave it out (code) |
| Blocks with no item (water, lava, `powered_shaft`) | skipped | placed, but fluids are not worth relying on |
| Reach | anchor within 256 blocks, never within 2 blocks of itself | loaded chunks only |

- **Order:** x, then z, then y, from the bottom. Arms, gantry carriages and anything that pops off (torches, levers, links)
  come later, glue last.
- **No neighbour updates run.** Every pane, fence, wall, pipe, belt, funnel `shape`, chain drive `part`, stair corner and
  `powered` must already be right in the file.
- `extended` and `waterlogged` are forced to false, crops go back to age 0, cauldrons are emptied.
- **Several cannons can share a build**: same schematic, same place, each with "skip missing" on and different materials in
  its chests (web).
- The cannon can't place potted plants.
- The checklist asks for white hot-air envelopes and white sails; the cannon colours them.
- Gather everything before pressing play: a cannon that waits for an item can get stuck when the world reloads (web).
- The player's game slowly fills its memory while a cannon works ([#10907](https://github.com/Creators-of-Create/Create/issues/10907),
  web). Rejoin now and then during a big print.

### What each block keeps

| Kept | Lost |
| --- | --- |
| scroll values (speeds, modes), filters, redstone link pairs | everything inside chests, barrels, tanks, burners, engines |
| arm targets, belts, tracks and curves, chain drives | chain conveyor links, frogport addresses and targets |
| factory gauge item, amount, address | factory gauge recipe links, input amounts, crafting mode |
| sequenced gearshift programs, linked typewriter keys | station and floor names, train schedules, clipboard text |
| signs, copycat materials | **every setting of a mod that isn't Create or an add-on** |

- A **frogport** also prints as "send only". Break it and place it again. Anything built on frogports needs its chains and
  addresses set by hand.
- **Chain conveyors** drop their links because the wheel at the other end isn't there yet
  ([#10869](https://github.com/Creators-of-Create/Create/issues/10869)). Don't rely on them for power.
- **A lone 1x1x1 vault holds nothing after printing.** Use two or more blocks.
- A **redstone link** printed beside something already powered doesn't send until its first change. Give every alarm a test
  lever.
- A packager run by a lever can print looking powered while it is off. Flip the lever off and on once.
- **Restocking gauge networks:** give each file a new network id (`Freq`), or every print of it joins one network (code).

### Printing in creative

- It skips air, so it **never digs**. For rooms under ground, fill them with `minecraft:light[level=n]`: it pushes the dirt
  out, lights the room, has no collision and stops monsters. Tested with 4,890 of them.
- **Light blocks and barriers can't be replaced by a second print** (their hardness is -1). One put down in the wrong place
  leaves invisible blocks behind. Printing again in the same place only puts back what is missing, which repairs a battlefield (code).
- **Beds:** the head is laid a second time, one block further on. The block there survives only if it prints later, so point
  heads **east or south** in the file. East is right as drawn and turned a quarter clockwise; the other two rotations lose
  the block behind the head, so make it something cheap.
- **Two-part furniture from other mods:** some lay their own second half (Refurbished Furniture's bath). Put only the first
  half in the file, or there are two, clipped into each other. Others (Another Furniture's curtains) need both.
- Everything is placed in one tick, so a machine with live power should assemble itself whole (code). With the cannon it starts
  half built (below).

## Rotation and stress

Signs, for a machine drawn in the file. Get these right on paper; the game breaks a part that is turned two ways.

- Small cog to small cog, side by side: reversed. **Small to large is diagonal only** (one across, one up): half or double
  speed, reversed. Large cogs mesh only across different axes.
- A **gearbox**'s `axis` is the one **without** shafts. An encased cog has a shaft only where `top_shaft` or `bottom_shaft` says.
- **By cog only:** pump, mixer, arm, crafter, display board. **By shaft:** press, deployer, saw, fan, drill.
- A speed controller needs the large cog directly above it, on the other horizontal axis. It turns the same way in the world
  however the file was rotated, so a craft that has one needs a second file for the other two rotations.
- A mixer needs 30 RPM or more. **Past 256 RPM parts break**, so watch cogs that double.
- **Belts:** along x, negative carries east and positive west. Along z, positive carries south and negative north. Every
  segment needs `Controller`, `Length`, `Index`, `IsController`, `Casing`. 20 blocks at most.
- `part` isn't recomputed. Chain drives: `start` is the most negative block, `end` the most positive. Gantry shafts: `start` is
  the back one, opposite their `facing`.

These tables are from the code and the default configs:

| Stress, SU per RPM | |
| --- | --- |
| 8 | press, each crushing wheel |
| 4 | mixer, millstone, saw, drill, deployer, pump, pistons, bearings, pulleys |
| 2 | crafter, arm, fan, ejector |
| 0 | shafts, cogs, belts, gearboxes, clutches, gantry shafts |

| Source | Gives |
| --- | --- |
| Water wheel, large water wheel | 256 SU at 8 RPM, 512 SU at 4 RPM |
| Windmill | 512 SU per 8 sails (8 at least), 1 RPM each, up to 8,192 |
| Steam engine | 16,384 SU at 64 RPM each |
| Electric motor (Crafts & Additions) | 64 SU per RPM. 64 RPM costs 120 FE/t, 256 RPM costs 480. Motor plus alternator loses 25% |

**Steam:** each level wants 4 tank blocks, 10 mB/t of water and one lit burner, and runs one engine, up to 18. Write a plain
`create:shaft` two blocks out from the tank, on any side or on top. Burners print smouldering and need fuel by hand.

## Moving and processing items

- Press, spout and deployer: two blocks above the belt or depot. Mixer: two above the basin.
- **A basin only empties into something that takes items like a belt** (belt, chute, funnel, depot, basin), never a chest or
  barrel. Leave exactly one side for it.
- A belt running into a barrel just stops. Put a belt funnel on its last segment, `facing` away from the barrel,
  `shape=retracted`. A block funnel in the file doesn't turn into a belt funnel by itself.
- Saws need a filter, or another mod's cutting recipe wins.
- **Arms** reach 5 and can't use a chest or vault directly: deposit through a funnel, take from a depot or belt. They check
  their targets once, on their first tick, and forget bad ones for good (code).
- Crushing wheels: two apart, and **leave the middle block out**. With their axis along z, west negative and east positive.
- Fans: the water or lava stands in the stream between fan and items, held in by signs or blocks. The player pours it.
- Crafter grids work in every rotation. Linked crafters only if fed through the one nobody points at.
- Deployers with an empty hand hold every item under them (code). Print them, then give them their item.
- **Every output needs somewhere to go.** Most "it broke" is a full buffer (web).
- Keep a build inside one chunk where you can. Half-loaded factories lose shafts and items (web).

## Machines that move

- **Blocks don't stick to each other.** Two neighbours move together only if **one single glue box holds both their
  centres**. Boxes that merely touch do nothing. Never let a box include the floor, the frame or a gantry's shaft.
- **Put a clutch with a lever between the power and anything that assembles itself**, or the cannon starts it half built.
  Never write `QueueAssembly` for the cannon: a windmill started with 21 of its 32 sails.
- **Signs:** a piston facing east, up or north goes out on negative; a pulley goes down on positive; a gantry goes toward its
  shaft's `facing` on negative. Print with power turning in the rest direction and flip a gearshift to move.
- **Rope pulleys, hose pulleys and gantries run backwards in two of the four rotations.** Power along x is right unturned and
  clockwise; along z, unturned and counterclockwise. Say so on the card or make two files.
- Bearings turn through terrain; pistons, gantries and pulleys stop at it (code).
- **A door or hatch that swings:** bearing, gearbox and a valve handle with `ScrollValue=90` (or -90) turns exactly a quarter
  with no power; sneak-click turns it back. The hinge row stays still, so make the leaf one longer than the hole. Where it
  stops it replaces blocks, so swing it into free space.
- **Elevators:** one redstone contact on the cab, one facing it at each floor, all in one column. The player right-clicks the
  pulley once with an empty hand while it turns.
- Unload a moving farm through a pair of portable storage interfaces, one block apart.
- 2,048 blocks a contraption, 64 piston poles (code).

**Super glue in the file** is an entity. For blocks (x0,y0,z0) to (x1,y1,z1), with sizes w, h, d:
`pos` = (x0 + w/2, **y0**, z0 + d/2), `blockPos` its floor, and
`nbt` = `{id:"create:super_glue", Pos:<pos>, From:[-w/2, 0.0, -d/2], To:[w/2, h, d/2]}` in doubles. Write glue before any other
entity, and put Super Glue in the cannon's chest: the checklist may not ask for it.

## Create beside other mods

| Mod | After printing | Do this |
| --- | --- | --- |
| Mekanism machines | **every side is set to None**, so nothing goes in or out | leave them out; end the Create part at a barrel or vault in the wall |
| Mekanism cables and pipes | shapes join by themselves, "pull" is lost (code) | a universal cable touching a Crafts & Additions motor runs it |
| AE2 full blocks | print with no patterns, cells or settings | an interface takes items straight from a chute; a provider pushes into the barrel that feeds the line, results go back into an interface (code) |
| AE2 cables, terminals, buses | **delete themselves** (code) | never save them; mark the spot |
| Copycats+ | fine for accents and slopes | **no Copycat Boards**: placing the schematic can crash the client ([#454](https://github.com/copycats-plus/copycats/issues/454), web) |
| Refined Storage, Functional Storage, Flux Networks | settings and links are lost (code) | hand over through a barrel or vault |

So: **build the Create part, end it at barrels or vaults that show on the outside, and list the rest for the player.**

## Houses with the pack's building mods

What makes a house work when someone walks through it is in the building skill's
[techniques.md](../../.claude/skills/minecraft-building/references/techniques.md), "A build has to work for someone walking
through it". These are the mods' own rules:

- **Macaw's roofs** come in seven shapes a material. `roof` climbs 1 per block; `steep_roof` with `upper_steep_roof` on it
  climbs 2; `upper_lower_roof` then `lower_roof`, going uphill, climb half. `top_roof` is the ridge. `facing` is uphill, and
  corners follow stairs' rules inside each family.
- **`attic_roof` is the roof window, and its `facing` is uphill turned a quarter clockwise**: a slope rising north takes `east`.
- **A gable's overhang is stepped underneath and reads as gaps from the ground.** Close each step with upside-down roof pieces
  (`half=top`, facing away from the ridge) in the roof's own material, with a post at the peak and plain wall behind.
- Where two roofs meet, give each column to the higher one, and close the gap under the steep pieces.
- A good Tudor front: a gable climbing 2 per block against a main roof climbing 1, both ending in one course of plain `roof`
  as a kicked eave. Dawn of Time has the half-timber panels (`weathered_oak_timber_frame` and its `_corner`, `_crossed`,
  `_squared`), plaster (`white_wattle_and_daub`) and leaded `lattice_glass_pane`.
- **Macaw's sliding doors** (`stable`, `stable_head`, `japanese`, `japanese2`, `jail`) look wrong when open. The others swing.
- **Furniture with its front to the south:** `facing=south` for Another Furniture, Interiors, Farmer's Delight, Dawn of Time
  and Macaw's chairs; `north` for Refurbished Furniture and Macaw's counters, sinks and wall cabinets; `east` for Macaw's
  bookshelves, wardrobes and drawers.
- Create's **Framed Glass** joins into one clear sheet with no lines. Vanilla glass and panes show theirs.
- A ladder needs a full block behind it (not a Gothic window) and two free blocks above its top.
- A warning light that can be seen from the ground: red stained glass with a redstone lamp right behind each pane.
- Check that every block has a recipe: some building mods hold blocks nobody can make.

## Not tested

Steam vents, cannons and radar as working weapons, train signals, two trains on one line, and printing on a live server,
whose limits may differ. Some numbers come from the default configs.
