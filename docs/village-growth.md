# Villages that grow

A village does well or badly by what happens to it, and it shows. One that is saved, kept safe, guarded and helped
grows: it posts what it wants to build on a notice board by its bell, and once players bring the materials, new houses,
farms and workshops go up in its own style and newcomers arrive. As it grows it goes from a hamlet to a village to a
town, rebuilds its homes bigger, and puts up two-storey town houses. Villages and towns hold a market once a week and
will build you a home of your own. You can watch its people at work: carrying what they've gathered to the board,
building, and mending whatever gets broken. A village never touches what you build. A thriving one becomes a haven. One that is hit and left alone
declines: people leave and the place looks tired.

Code: `village/Growth` (how a village is doing, and what that does to it), `village/Projects` (the notice board and what
it asks for, tiers and rebuilding homes), `village/Styles` (the town houses in each kind's colours),
`village/Homes` (a home of your own), `village/Markets` (market days), `village/PlayerBuilt` (what players put down),
`village/Workers` (gathering and building crews), `village/Repairs` (mending what was broken),
`village/Paths` (paving connections to completed homes), `village/Villages` (what is a village, and how far it reaches),
`town/` (the new world's towns). Tests:
`VillageGrowthGameTests`, `VillageProjectGameTests`, `VillageUpgradeGameTests`, `VillageLifeGameTests`,
`VillageWorkGameTests`, `PopulationGameTests`, `TownGameTests`.

## Only the world makes villages

Villages and towns are only ever generated with the world. **A bell you put down doesn't start one,** and neither does
moving people into your home, however many live there: a home stays a home. It gets no name, no notice board, no
newcomers and no trouble of its own. Placing a bell away from any village says so in chat. A bell you put down inside a
village is simply one of that village's bells.

The same goes for Minecraft Comes Alive, whose people used to found a village wherever they lived
([its page](minecraft-comes-alive.md)). A home that already became a village in an older world stays one until an admin
forgets it (below).

## How far a village reaches

A village reaches at least 64 blocks from its bell, and further as it grows: out to its last house, and to the beds and
work of its people, wherever you have built on to it, with 16 blocks to spare and up to 160 in all. It is measured again
each time it counts its people, and never shrinks. Everyone within it counts, moves in, is protected, mended and
called for, and where two towns meet, each keeps its own people.

## How a village is doing

Each village keeps a score from what it remembers ([Lasting consequences](lasting-consequences.md)) and what it has now:

| | Counts |
| --- | --- |
| Saved from something (each, in the last 10 days) | +3 |
| A guardian living there (each) | +2 |
| A favour done for one of its people (each, in the last 10 days) | +1 |
| A family of refugees it took in (each) | +2 |
| Every 2 days with no trouble (up to +5) | +1 |
| Hit by something it lived through (each, in the last 10 days) | -4 |
| One of its people taken by the Company (each, in the last 10 days) | -3 |

| Score | The village | What it does |
| --- | --- | --- |
| 8 or more | **Thriving** | Gathers half of what its projects need itself, so its board asks for less. With a guardian, it is a **haven**: refugees head for it first |
| 0 to 7 | **Steady** | Gathers a quarter of what its projects need itself |
| Below 0 | **Struggling** | Gathers nothing itself: its board asks for everything. Every 2 days it looks more worn (a few windows broken, cobwebs, moss), and every 3 days someone leaves, down to 3 people |

## The notice board

(In [the new world's towns](the-new-world.md#towns) the same signs hang on the walls of the town hall's lobby instead:
the project, its materials and the chest on the left as you come in; Population, Neighbours and the build schedule on
the right. Those towns build along their streets: on their empty lots first, and then on the lots of a new lane they
lay when those are full.)

Every village puts up a notice board near its bell, facing it: two posts with lanterns, six signs, a sign on each post
and a chest at its foot (named "For Ashford's builders"). A village is remembered, and gets its board, as soon as a player comes near it. The board
says what the village is gathering for and how far along it is:

| Sign | Says |
| --- | --- |
| Top left | The village's name, the project ("A new house"), its tier ("- Village -", when the project's name fits on one line), and how much is in ("40% gathered", "Starts at dawn", "Building: 45%", "Finished!") |
| The other five | Each material and how much: "Planks" / "64 / 114", or "Done (114)" once it's all in |
| Left post | **Population**: how many live there ("14 people", "Nobody lives here", "Fallen"), its beds and how many are free ("16 beds, 2 free"), and what it needs ("Room for 2 more", "Needs more homes", "Bring people here", "1 on the way") |
| Right post | **Neighbours**: the three nearest towns within the radio's reach, how many live in each and which way ("Wilbrook 9 NE", "Ashby empty W", "Thornstead fallen S") |

Boards put up before the post signs existed get them the next time the village mends its board.

Walk round the board for its **build schedule**: six more signs on the reverse face show the current build and its
status, the village's paths, any project set aside for repairs, homes people have ordered, and the village's next
planned building. (In a town hall it is on the wall opposite the material list.) Each future build says **Queued**,
**Planned**, or **On hold**. The next design is saved: it becomes the next project after repairs and ordered homes. If
the queue fills the signs, the last sign also counts the remaining orders. Both faces accept clicks to ask for a home.

Work statuses distinguish gathering, finding room, waiting for dawn, clearing an old building, building, waiting for
a crew, pausing at night or during trouble, and finishing. The material list stays on the chest side.

The first time you come within 10 blocks of a board during a project, you're told what it's for: "Ashford's notice board:
the village is gathering for a new house. Leave what it needs in the chest below the signs." The signs are waxed, so
nobody can write over them. A board that's broken is mended once a day, wherever nothing else stands in the way.

**One village, one board.** Some villages have more than one bell: two in a large meeting place, or one in a modded
tower such as a priest's house. They are all the same village, with one name and one board. Worlds from before 1.2
could give such a village two towns with two boards side by side. When you come near, the two are put back together.
The larger town keeps its name, tier, projects and homes. The other town's history, the players it owes, its orders and
its project carry over, and what was gathered for that project still counts. Its heroes' statues keep standing (now the
larger town's), and thanks its mayor still owed you are the larger town's mayor's to give. Its board comes down; anything left in
its chest moves to the remaining board's chest. Blocks a player put on the old board are left in place. Players
nearby are told: "Bramton was always part of Redwick: its notice board has come down, and everything given to it counts
for Redwick."

### Filling the chest

Put materials in the chest and close it. The village takes what it still needs, leaves anything else in the chest, the
signs count it at once, and you're told: "Ashford's builders take 64 planks and 1 bed. Still needed: 50 planks, 23
terracotta and 2 torches." The chest's own village gets it, even if another bell is nearer. Extend it into a double chest
if you like: either half counts, and so do hoppers (the village checks every ten seconds).

| Material | What counts |
| --- | --- |
| Planks | any planks; a log or stripped log counts as 4 |
| Cobblestone | cobblestone, stone, stone bricks, smooth stone, bricks, deepslate, andesite, diorite, granite |
| Sandstone | any sandstone |
| Terracotta | any terracotta, dyed or not |
| Glass panes | panes; a glass block counts as 3 |
| Wool, Beds, Iron ingots | any wool, any bed, iron ingots (a block of iron counts as 9) |
| Torches | torches or lanterns |
| Hay bales | hay bales; wheat counts as a ninth |

Giving to a project makes the village think better of you; when the building is finished, everyone who gave is thanked
and it thinks better of them again.

### Hamlet, village, town

How big a place is decides what it builds. Its size is its beds plus twice what it has built (or rebuilt) itself:

| Size | Tier | It can build |
| --- | --- | --- |
| under 5 | **Hamlet** | small houses, farms, animal pens |
| 5 to 19 | **Village** | also bigger houses, stables and every workshop (butcher, smiths, armourer, fletcher, shepherd, fisher, tannery, mapmaker, mason), and **rebuilding a small home bigger** |
| 20 or more | **Town** | also big houses, large farms, libraries and temples, **town houses** (two storeys), and **rebuilding a home with a second storey** |

Most ordinary villages start as villages; a new one, or one that lost most of its people, starts as a hamlet. When a
place grows into the next tier, everyone near hears it ("Ashford has grown into a town.") and the radio talks about it.

### The village gathers too

You don't have to bring everything. Each day, in daylight, a village gathers a share of what its project still needs
itself, and one of its people carries it to the board's chest (you'll see them walking over with a log or a stack of
cobblestone in their arms); when they get there the signs count it. How much depends on how it is doing and how many
people it has:

| The village | A day's share (with five or more people) |
| --- | --- |
| Thriving | a fifth of what's still needed |
| Steady | an eighth |
| Struggling | a twentieth |

With fewer people it gathers less. Days nobody was about catch up when someone comes back, up to three. So a village
builds on its own in time; what you bring makes it happen sooner.

### Projects

A project is one of the village's own buildings for its kind (plains, desert, savanna, snowy or taiga), and it asks for
what that building is made of, less what the village gathers itself (see the moods above). Soil, plants, crops, snow and
ice it finds itself. No material is asked for more than 160 of.

| Project | How often |
| --- | --- |
| A new house | its first project is always a home; after that, the most likely |
| A bigger home (rebuilding a small house), a two-storey home (rebuilding a small or medium house as a town house) | often, once its tier allows |
| A town house | sometimes, in a town |
| A bigger house, a big house | sometimes |
| A farm, a large farm, an animal pen, a stable | sometimes |
| A library, a temple, a butcher's shop, a toolsmith's, a weaponsmith's, an armourer's, a fletcher's, a shepherd's, a fisher's cottage, a tannery, a mapmaker's, a mason's yard | now and then |

### Rebuilding a home

A village picks one of its own homes still standing (the houses it was founded with, or ones it built), nearest the bell
first, and offers to rebuild it bigger, but only if the bigger house fits there. Rebuilding asks for what the new house
needs, less half of what the old one gives back. When the work starts, the old house comes down from the top (anything
left in its chests is set on the ground), and the new one goes up where it stood. It faces the street the same way, its
front on the old front line, centred, or shifted a block or two if that's where it fits. A rebuilt home that gains beds
gains newcomers. If something has been built in the way by the time everything's in, the village builds the new house on
open ground instead, so nothing anyone gave is wasted.

### Town houses

Two designs of our own, both two storeys with stairs inside, two beds upstairs, a kitchen and table downstairs, and
lanterns:

| | |
| --- | --- |
| The timber house | front gable to the street, a stone ground floor, a jettied upper floor in a log frame with plaster between the beams, flowers on the window sills |
| The brick house | side gable, a brick ground floor, a plank upper floor in a log frame, flowering window boxes, a slate roof and a smoking chimney |

Each is built in its village's colours: oak in the plains, spruce in the taiga and the snow (with stone bricks for
cobblestone), acacia on the savanna (with orange plaster), birch and sandstone in the desert.

A village never posts the same kind twice running. Once everything is in, its builders start in the morning: they pick
open ground 20 to 48 blocks from the bell (level if they can find it; on a slope of up to three blocks they dig into
the high side and lay a foundation of cobblestone, or sandstone in the desert, on the low side) and put the building up
over two days of daylight, the way they rebuild
after a meteor ([Rebuilding](lasting-consequences.md#rebuilding)). If there's no room yet, the board says "Finding room"
and it keeps looking. When it's done, a newcomer moves in for each bed (up to two), the radio says so ("Ashford's got a
new house up by the east road. Welcome the Hallorans."), and the next morning the board posts the next project. A village
builds (or rebuilds) up to 16 things in all.

A building never goes where anything was built, on water, or on ground more than three blocks out of level. Trees,
bushes, flowers and other wild growth don't stop it: the builders cut them down first. If a village's own design still
finds no room after a day, it builds one of its small houses instead, so the board never stays on "Finding room".
Boards and buildings only appear where `mobGriefing` allows.

### Watching them build

When an entrance's bottom stair would be buried level with the street, the builders lift the house one block and
support its floor. The tread stays visible and usable from the path. An entrance already above the street keeps its
height; its approach gets the steps it needs. Rebuilding a home follows the same rule.

Up to three of the village's people crew each building site through the day. They walk to the block going down next,
look at it and hold it in their arms, and it goes down beside them with a puff of dust; now and then one of them calls
out ("Hand me those planks!", "Mind your head!"). A site with nobody left in its village to build it waits, and nobody
works while the village is in trouble.

### Paths to new homes

Once a new or rebuilt home is finished, its villagers automatically pave a connection from its front door to the
square by the bell, keeping existing village paving along the way. This includes homes built for players and homes
completed before paths were added. Paving needs no extra donation: a crew carries shovels and works during daylight, through the same construction
system as the houses. The board's schedule reports **Paving**, **Starts at dawn**, **Awaiting crew**, **Paused: night**,
**Paused: trouble**, or **Connected**.

Paths follow gentle steps in the land and go round water, farmland, buildings and players' blocks. Soil becomes dirt
path; other natural ground gets gravel, or sandstone in a desert village. Existing doorstep blocks and paving stay.
The crew clears grass and flowers from its route. If there is no safe connection, the board says **Finding a route**
and the village tries again later. Raised cottages get a supported approach step where their own entrance stairs stop
short of the ground. Anything a player puts in the way after work is planned also stays, and the village
looks for another route. Paving pauses when `mobGriefing` is off, nobody is left to work, or its chunks are unloaded;
its progress survives reloading the world.

## Mending what was broken

A village knows its buildings as they were built: its own houses, its meeting point, wells and lamps, and what it built
since. Whatever goes missing from one later (an explosion, a fire, a storm, a power, a renegade's attack), it asks for
help putting back, on its notice board: a project called **Mending the damage**, listing what the broken parts were
made of (less the village's own share, as for any project). It looks itself over every thirty seconds or so, and at
once after an explosion nearby; it waits for any fire to go out first.

- **The board is the village's to use for it.** A project it was gathering for is set aside, with everything already
  given, and comes straight back to the board, as it was, when the mending is done. If it's in the middle of building
  something, the repairs wait until that's up. More damage while it's still asking is added to the same list.
- **Fill it like any project.** Put the materials in the chest and the signs count them; its people also gather their
  own share each day and carry it to the board, so it gets there without you, just more slowly.
- **Then they rebuild,** a crew on each broken building, the same way they build: the dust, the shouts, two days at most.
  It puts back what's missing when the work starts, even if more was broken after it asked. Everyone who gave is
  thanked.

- **Only while anyone is left.** A village with nobody left (one that fell) mends nothing.
- **Three or more blocks gone from a building** before it bothers (eight if it is struggling: a struggling village's
  broken windows stay broken).
- **What was missing when the village was first known is how it was,** not damage.
- **Never your work:** blocks you put down stay, a gap you broke by hand (a window you knocked out, a wall you opened)
  stays open, and your own home is yours to mend.

The radio says so when it asks ("Ashford needs help mending what was broken. The list's up on the board by the bell."),
and everyone near hears when it's done.


## What you build is yours

Every block a player puts down is remembered, and no village ever builds over it, wears it, tears it down or tidies it
away. That covers new buildings and their sites, rebuilt homes (a home you've put anything in or on is never rebuilt),
its notice board and market stalls, broken windows and cobwebs when it struggles, scars healing, a fallen village's
ruin, memorials, and its guardians at work (a farmer guardian never harvests your crops). A building simply goes round
your blocks, or somewhere else. Take a block away and that spot is open ground again.

### Nothing is built at your door

Where you live, everything this mod builds keeps its distance too, in the old world and the new:

| What | How far from your home it keeps |
| --- | --- |
| A village's or a town's new houses, its rebuilt ones and a town's new streets | 24 blocks |
| [Builds that fall](falling-builds.md) from the old world | 24 blocks |
| Whole places: the Company's [holding camps](volume-one/company-notices.md), the [freighter and the lighthouse](relics-and-dungeons.md), where the light of Chapter Two comes down | 64 blocks, or 24 where there is nowhere else for a camp or the light |
| What has to stand by a village's bell: its notice board, market stalls, statues and memorial stones | 6 blocks |
| A path to a new house | 3 blocks from your walls, where there is any way round |

**What counts as your home:**

- Walls you put up (20 blocks or more) with a bed in them, or a door and somewhere to keep things: a chest, a barrel, a furnace, a crafting table.
- Outside a village, anything else you've built of 200 blocks or more, such as a tower or a farm building.
- The bed or respawn anchor you wake at.
- A build marked to fall with you into the new world.
- In the old world, a house from before this mod could tell who built what: a bed, or a furnace with a chest near it, that no village and no ruin came with.

A torch, a fence or a bed in the open isn't a home. Live in the middle of a village and it grows round you, up to 24 blocks further out than it
would have. A village that has nowhere left to put its notice board but your doorstep still puts it there, because it can't run without one.

A home a village built for you is the exception: it stays one of the village's houses, so its neighbours still go up beside it, never in it.

**The Company's bunker and Odessa's ruins** belong at the world's spawn. In a world that was lived in before the mod came to it, they
go round you: the bunker is dug under the nearest place where nobody lives, and whichever of the ruined city's blocks has a home in it, or within
24 blocks, is left as it was. What was built there already stays. The first town, Noonday and the relay stations are there before anybody
lands, so nobody can have built in their way. Meteors aren't built by anyone: they still fall where they fall.

## A home of your own

Click any sign on a village's or town's notice board. If the place owes you (you saved it, or did enough for it), it
offers to build you a home as thanks; anywhere else it offers to sell you one. Click again within ten seconds to say yes.

| Place | Your home | Price |
| --- | --- | --- |
| Hamlet | none to spare yet | |
| Village | one of its small houses | 24 emeralds, or free if it owes you |
| Town | a town house (two storeys) | 40 emeralds, or free if it owes you |

It goes on the board ("A home for Alex") after whatever the village is building now, needs nothing gathered, and goes up
over two days like any project. When it's done:

- Every block of it is yours: the village never wears, rebuilds or touches it.
- No villager can claim its beds, and nobody else moves in.
- Its bed is where you wake from now on (if you were away when it was finished, you're told when you're next online).

One home per player in each village. Your home counts as home for anything that comes looking for you there
([The Company notices](volume-one/company-notices.md)).

## Market days

Once a week (each place keeps its own day), from morning until evening, a village or town holds a market by its bell
while a player is about: two stalls in a village, four in a town. The evening before, the radio says so, and you're told
when you come near ("It's market day in Ashford: four stalls are up by the bell."). Each stall has fence posts, a barrel
counter with a lantern, a striped canopy, and a trader behind it:

| Stall | Canopy | Sells | Buys |
| --- | --- | --- | --- |
| The Builder's Merchant (always there) | orange | logs of the village's wood, cobblestone (sandstone in the desert), glass panes, terracotta, beds, torches, iron: what notice boards ask for | |
| The Grocer | lime | bread, cooked beef, golden carrots, pumpkin pie, cake, honey | wheat, carrots, potatoes |
| The Curio Dealer | purple | two enchanted books, a name tag, a saddle, ender pearls, a golden apple, a spyglass | |
| The Pedlar | red | a Helixite shard, a tuned radio, taser cartridges and Dampener rounds (with TaCZ) | a Helixite meteorite |

Prices follow how the place is doing: 15% cheaper where it thrives, 30% dearer where it struggles; it pays a fifth more
for your goods where it thrives and a quarter less where it struggles. A friend of the place (standing 3 or more) gets
15% off on top. Stalls go only on open, level ground, never on or over anything a player put down, and come down when
the market packs up for the evening, when nobody has been near for two minutes, or in a hurry if trouble comes.

## How many live there

A town counts its people and its beds while it is loaded (the board's Population sign, the radio and the admin console
say them). Anyone passing through isn't counted: travellers, the Company's prisoners, anyone in a scene, sleepers in
pods. Everyone living there when a town is first counted is its own.

**People move in.** Anyone from elsewhere who stays well inside a town for half a minute moves in (within 48 blocks of a
small one's bell, further out in one that has grown):

- a villager you bring by boat or cart, or lead in;
- **at once:** a villager you carry (sneak and use) and set down inside a town (within its bounds round the bell), and
  someone you freed from a Company camp who asked you to walk them to a town, the moment they are inside one;
- a [wanderer](travellers.md#a-wanderer) you ask along, the moment you walk them into a town, or one bound for a town
  with room when they get there;
- refugees and a fugitive you bring safe, as soon as they arrive.

"From elsewhere" means someone of another town, or someone whose bed (or work) was more than 128 blocks away. They give
up the bed, job and meeting place they had, and take a free bed here if there is one ("A farmer has moved into Ashford
from Wilbrook."; with none free they stay anyway and wait for one). Whoever brought them, within 24 blocks, is
thanked a little: it counts as a kindness to the town. The radio hears of it.

**A town lives again.** A fallen town, or one whose last count found nobody, comes back the moment someone moves in:
"Thornstead lives again. Hale has made a home among the ruins. Others may follow, if it has beds for them." It stops
being fallen, starts growing again (its notice board and projects come back, new homes among them), and the radio
says somebody's living there again. Bring people to an empty town and it fills back up.

**Towns help each other.** Once a day, a town with someone living in it, a free bed and nobody already on the way has
an even chance that a busier town near it (within 512 blocks, loaded, not in trouble, with 7 or more people and at
least 3 more than it) sends someone down the road to help it grow. Each town gives and takes at most once every two
days. They choose someone grown, without a gift and without a job if they can; never someone a player named, someone
being carried, or someone a player is within 32 blocks of: nobody leaves while you watch. The radio says who is on the
way. They walk at about a block a second (never less than two minutes), off the world; when they get there, and the
town is loaded and not in trouble, they come up the road from the side they set out from, walk in and move in: "A
farmer has come from Ashford to help Wilbrook grow." They are themselves still: name, job, trades and look (with
Minecraft Comes Alive, the same person).

## Struggling

A struggling village shows it: a few panes gone from its windows, cobwebs in doorways, moss on its stone (only where
`mobGriefing` allows), and its people leaving one by one (out of sight, never someone with a gift, and never below
three). The radio says so: "Times are hard in Thornstead." Help it (save it from its next trouble, do its people's
favours, give it a guardian) and it recovers: its score climbs, and it stops declining once it is steady.

## Admin

- `/heroesevolved village memory` shows a village's score, mood and project.
- `/heroesevolved village towns` lists villages that were made into two towns (and why one may still be waiting);
  `village towns merge` puts every ready one back together now. The admin menu's **Duplicate towns** row (Server)
  shows the same list and has a **Merge now** button. Growth also does this by itself once both bells are loaded.
- `/heroesevolved village project board` puts up the nearest village's board now; `project fill` brings everything its
  project needs; `project next` posts a new project; `project rebuild` posts rebuilding one of its homes bigger (a village
  or town with a home that has room).
- `/heroesevolved village home` has the nearest village build you a home, free.
- `/heroesevolved village market` opens the nearest village's market now (any day); `village market end` packs it up.
- `/heroesevolved village population` shows the nearest town's people, beds, newcomers and anyone on the road to it;
  `population settle` moves in everyone from elsewhere near its bell now; `population migrate` sets someone from the
  busiest town near it on the road to it, due at once; `population arrive` brings everyone on the road into their town
  wherever it is loaded; `population turnback` sends everyone on the road back to the town they left. The admin
  console's **Town population** row (Events) has the same status and buttons, and its cancel turns everyone back.
- `/heroesevolved village found` makes a village of the nearest bell, even a player's own; `village forget` makes a home
  again of one that was never generated (a generated village can't be forgotten). The same row has both as buttons.
- Every one of these works in the new world too, on the towns of whichever world you stand in.
