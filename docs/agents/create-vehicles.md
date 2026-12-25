# Create vehicles: airships, planes, cars and trains

How to design craft for Create Aeronautics (with Simulated, Offroad and Sable) and Create's trains, as schematics a player
prints. Read [create-schematics.md](create-schematics.md) first: the file format, what printing loses, and how sure each kind
of rule is. The formulas here were read in the mods' code; the ones marked *tested* were compared with flights in a test game.

## The rules that matter most

1. **A printed ship is ordinary blocks.** It becomes a body when a player holds use on the physics assembler. Order for the
   card: print on flat open ground, fuel, assemble, start each propeller bearing, then burners, then engines.
2. **Glue all of it with one honey-glue box** (`simulated:honey_glue`, same format as super glue). It must not reach into the
   ground or a dock, or it takes them along. Propeller hubs of several blocks need `create:super_glue`; honey glue does
   nothing for a bearing.
3. **Lift sits straight above the balance point**, within a third of a block sideways. Trim with heavy blocks.
4. **Leave one empty block round every propeller, sail and hub**, against everything but its own bearing (edges count,
   corners don't). When a propeller first turns, the game checks again what is attached, and at some places in the world it
   drops a block that touches the blades. One ship lost a piece of balloon at 1 place in 28, so **a single test flight
   doesn't show it**.
5. **Never put Mekanism or AE2 on a ship**: open reports of crashes for everyone nearby
   ([Sable #814](https://github.com/ryanhcode/sable/issues/814), [#462](https://github.com/ryanhcode/sable/issues/462), web).
6. Test flight at sea level: a flat test world lies far below it, where the air carries half as much again. **Hold forward for
   13 seconds or more**: ships that pass 7 seconds still nose up later.

## Weight and lift

| Weight | Blocks |
| --- | --- |
| 0 | anything without collision: torches, levers, buttons, signs, redstone links |
| 0.25 | sails, envelopes, wool, panes, wooden slabs, stairs, fences and doors, trapdoors, lanterns, chains, iron bars |
| 0.5 | planks, logs, stone stairs and slabs, chests, barrels, shafts, cogs, belts, seats, funnels |
| 1 | everything else: bricks, glass, concrete, casings, tanks, vaults, bearings, engines |
| 2 | stone, cobblestone, deepslate, andesite, tuff, blackstone, obsidian |
| 4 | storage blocks (iron, brass, lapis, coal), anvil, flywheel |

- **Hot air:** 1.5 weight for each block of air at y 63. It falls with height: pressure = exp(-0.004 x (y - 63)). Aim for lift of
  1.3 times the weight or more. The ship settles where the two are equal, so the burner's lever sets the height (within a
  block of the sum, *tested*).
- A **balloon** is an upside-down cup of `aeronautics` envelope or wool, and nothing else holds air. Diagonal gaps don't leak.
  The burner looks straight up, and **the first block above it must be envelope**: a beam or deck in that column kills it.
  Struts inside take away their own volume. 500 blocks of air a burner, and a burner with no redstone signal is off.
- **Levitite** carries 10 for each block at any height, but only cancels weight: the ship needs a screw to climb. It also
  grips: 17 of push for each block of it just to get going. It needs End stone, so it is a late material.
- Air trapped in a hull doesn't float it on water; only the blocks count.

## Propellers and wings

| Propeller | Push | Top speed of the air | Stress per RPM |
| --- | --- | --- | --- |
| Small (wooden, andesite) | 1.0 x RPM | 0.1 x RPM | 4 |
| Bearing with S sails | 0.2 x S^1.5 x RPM | 0.05 x sqrt(S) x RPM | 2 x S |

- One big propeller beats many small ones: push for the same stress grows with the size.
- **Push direction ignores `facing`:** it is minus the signed RPM along east, up or south. `reversed`, or a bearing's
  `ScrollValue` 1, flips it. Two mirrored propellers with opposite spin and opposite settings push the same way without rolling
  the ship.
- **Height of the push matters.** On a balloon ship put propellers level with the balloon, where the wind pulls: on the deck
  they tipped one ship 30 degrees, on outriggers 3 (*tested*). On a plane, run the shaft at the height of the balance point.
- **Lift off first, engines second.** With the keel on the ground the bow catches, 13 to 15 degrees every time (*tested*).
- **Wing sails** (`create:<colour>_sail`) lift 0.475 x speed toward their `facing`. Gravity is 11 a weight, so a plane leaves
  the ground at 23.2 x weight / wing sails. Use 1.3 or more wing sails for each weight, with the middle of the lift 0.2 to 0.4
  blocks ahead of the balance point.
- `simulated` **symmetric sails** are fins and rudders: no lift, strong grip sideways. They never join `create` sails, so use
  them beside a propeller. A wing sail that touches a blade is torn off with everything behind it.
- Upright tail fins steady a ship; flat ones drag its stern down (*tested*, 15 degrees).
- **Big sails of envelope or wool catch the wind** and lift the nose for as long as forward is held. Put the screws between
  the levitite's middle and the drag's middle.
- Steering without a rudder: a clutch on each engine, hold one side back to turn that way (*tested*).
- **Controls:** a `linked_typewriter` keeps its keys and links through printing. `directional_gearshift` with a link on each
  side is ahead, astern and nothing. A rudder is a gearshift, a slow speed controller, a `torsion_spring` and a mechanical
  bearing set to "only when anchor destroyed", so it can't come apart at zero.
- To land and take apart: nearly level (4 degrees), nearly still, close to the ground (code).
- **Check on foot both ways:** onto the ship and off it. A rail that lets people aboard can still be too high to leave by.
- 128,000 blocks a ship at most.

## Cars

- `offroad:wheel_mount[facing]`: the wheel sits in the cell at `facing`, the shaft goes in behind. **The tyre survives
  printing**: it is `CurrentStack` in the block's data. Leave room for its radius (0.75 to 2 blocks).
- 16 stress per RPM for each wheel. Suspension (`ScrollValue`, 10 by default) should be at least the weight each wheel carries.
- Steering is a redstone signal on either side of the mount, up to 30 degrees; a signal from above brakes.
- Wheels on one straight axle push the same way, left and right.

## Trains

- **Straight tracks, curves and stations print.** A curve lives only in the data of both end tracks (`Connections`), written
  from each end's own point of view, with positions as int arrays. A 90 degree curve needs at least 8 blocks both ways.
  Diagonal track doesn't print reliably ([Create #10909](https://github.com/Creators-of-Create/Create/issues/10909), web).
- **Print the train as blocks on the track**, bogeys one above it, the first on the track right after the station's. Up to two
  bogeys a carriage, at least 3 apart; each carriage glued by itself, with an empty block between carriages.
- `controls` face the way the train is **assembled**, which is the opposite of the way it leaves, and the driver's seat is on the
  block they face: a train that leaves north has `controls[facing=south]` with the seat one block south.
- The player opens the station and assembles it. Names and schedules are set by hand.
- Fuel goes in **barrels**: Create refuses vaults for that (code).

## Looks

Function first, then just enough blocks to read as the real thing. These cost several drafts each.

**Everything**
- Draw the top view first as rows of text, then the side. Check it from below and from the platform: that is what players see.
- Two colours and one accent; the accent only on tips, edges and bands. A fourth colour made every draft worse. Dark at the
  bottom.
- Copycat slopes (`copycat_slope`, `copycat_slope_layer`, `copycat_vertical_slope`) round a hull; stairs look like a box with
  chipped edges.
- Hide shafts in the skin with envelope-encased shafts. No bare bearing or brown casing in view.

**Planes**
- A jet is as long as it is wide, or up to 1.4 times. A propeller plane is wider than long, 1.15 to 1.55 times.
- Body one block wide, three at the cockpit. Three all along is a flying brick.
- Jet: 4 to 6 blocks of nose ahead of the canopy, black tip, intakes set back beside the body. Fins 3 or 4 high, leaning back.
- Wings step one block out per row. Clip the tips; never a straight plank. Leave gaps between canard, wing and tail.
- Propeller 5 wide with two engines, 7 wide with one.

**Ships**
- A balloon 2.5 to 4 times as long as it is wide, blunt nose, longer taper aft, a coloured rib every 4 to 6 blocks. Hulls from
  ovals, not boxes.
- Top slabs for a deck, but a lantern can't hang from one: put a full block over each lamp.
- Sails of glass panes catch no wind and look like loose scraps from the side.

**Trains**
- 5 wide is true to scale. 7 high for steam, 5 for a bullet train. Only the length gets cut: shorten the plain middle, keep the
  nose, stack and cab full size.
- Steam: the boiler is the main thing you see. Stack in the front fifth and highest, then domes, then the cab level with the
  domes. Brass bands at the ends of the barrel only. Keep the big wheels in the open.
- Bullet: the nose is the train, half the end car and never under 4 blocks. One slope all along, one unbroken band of dark
  glass, one thin line of colour, lamps at the front corners, a skirt cut under so the car floats.
