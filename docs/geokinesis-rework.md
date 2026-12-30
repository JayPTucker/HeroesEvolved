# Geokinesis: the rework (the design)

**Built, December 2026.** What a player gets is on [Geokinesis's own page](geokinesis.md); this one says why.

The design of [Geokinesis](geokinesis.md) as it is now, one of the old world's powers ([1.0-powers.md](1.0-powers.md)), made the way
2.0's powers are, with the ground half of Quake folded in. Its moving sketches are `tools/effect-sketches/geokinesis-rework.html`.

## The idea: stone up, hole down

Before, rock came from nowhere. You threw forty boulders, and the grass was as neat afterwards as it had been.

Now **every stone you lift leaves a hole, exactly its own shape, and the hole is yours too.** Pull a boulder out of the ground to
throw, and there's a boulder-sized pit in front of you. The foe running at you hasn't seen it yet. Then put the stone back, or
just stamp, and **the hole shuts on whatever is in it.**

- **What it is for:** owning the floor. You win by deciding where people can walk.
- **Palette:** three colours that always mean the same thing. **Earth** is stone that's up: whatever this ground is made of.
  **Pit** is the hole it left, and it's the darkest thing in the picture. **Jade** is a thin line, only where a hole is about to
  open or shut.
- **Its shapes** are blocks. It moves in whole pieces with straight edges, and each piece fits the hole it came from.
- **Element:** weight. Nothing here floats for long. It goes up because you heaved, and it wants to come down.
- **Never** a brown cloud, and never rubble that came from nowhere. Every piece in the air has a gap in the ground.

## Up, and down

This is the rule the whole power is made of.

- **Up.** Lift, and the ground really opens. A stone leaves a pit one block deep. A wall leaves a trench. A pillar leaves a shaft.
- **In.** A foe who steps in is stuck to the waist for 3 seconds. It can still hit what's next to it, but it can't go anywhere,
  and everything that hits it lands half as hard again. Once out, it can't be caught by another for 3 seconds.
- **Down.** Stamp, and the ground closes: 4 damage plus half your Level to whoever's inside, and it spits them out. Each hole shuts
  once.
- **You can have three holes open** at Level 1, five at 10 and seven at 20. Open one more, and the oldest shuts by itself.
- **It all heals.** A hole shuts by itself after 20 seconds, block for block, and nothing in it is lost.
- **Your friends don't fall in.** A step of earth comes up under their foot, just in time. It doesn't for you. Look where you're
  going.
- **It's fair to walk near.** A jade line runs round the edge for half a second before the ground opens, and again before it
  shuts. A pit is the darkest thing on the floor. You can jump it.
- **A boss** is too big for a hole. It stumbles, once every 10 seconds, and it takes what it takes.

## How it plays: lift, let them come, shut

1. **Lift.** You've got a stone, and there's a hole between you and them. That's two things out of one press.
2. **Hit them with the first thing** so that they walk into the second. A shove, a wall on one side, or standing where you'll be
   run at.
3. **Shut it.** One stamp shuts the nearest. Hold, and they all shut, one after another, and you can run a whole line of foes
   into the ground.
4. **The choice** is which holes to keep. Each open one is a plate on your arm and a trap on the floor. Shut them all and you've
   got neither.

What beats you: anything that flies, any floor that isn't earth, and your own holes.

## Broken Ground (the overcharge)

Open every hole you're allowed. Then press Rock Strike and Earth Stamp together.

- **For 8 seconds the ground comes apart.** Everything within 16 blocks splits into slabs, and you raise or drop any one of them
  with a look. Up is a wall, a step, or a foe in the air. Down is a pit.
- **The price:** the ground stops listening. Every slab drops level at once, and your own feet are in it. You can't move for 2
  seconds, and one more for each you stayed past 8.
- **Somebody can bring you back.** A friend who digs a block out from beside your feet frees you there and then. It has to be with
  a shovel.

## A body that grows

| Level | How Geokinesis looks |
| --- | --- |
| 1 | Three plates of stone up each forearm, from the knuckles. One lights at its edge for each hole that's open |
| 10 | Five, to the elbow. When you stand still, stone creeps over your boots |
| 20 | Seven, to the shoulder. The ground settles a little wherever you stop, and gravel rolls toward you |

They're made of whatever ground you're on: sandstone in a desert, slate in a cave.

## The five core moves

All five keep their names. Each move changes with how you press it, and **each one is a pair: what goes up, and what's left.**

| Level | Move | Tap | Hold | In the air | Sprinting | Sneaking | Right after a dodge |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | **Rock Strike** | You lift a stone and punch it. There's a pit where it came from | It grows to a boulder, and so does the pit | You drag it up after you, and kick it down | You scoop it on the run, and leave a trench behind you for whoever's following | You lift it from under them. They drop into the hole | It comes up between you, and their next blow lands on that |
| 1 | **Earth Stamp** | The nearest hole shuts on whoever's in it | They all shut, one after another, nearest first | You land, and the ground dents, 4 blocks wide | Each footfall kicks up a stone ahead of you | You put it back gently. The ground's whole, and so are they | The ground under their feet drops half a block, and they swing over your head |
| 3 | **Pillar** | A column punches up where you look, 3 blocks, next to the shaft it came from | It goes on rising, with you on it, up to 8 | It comes up and meets your feet | Steps rise under your stride | A wall 5 wide, and the trench it came from, on their side | A column comes up under the one who missed |
| 6 | **Earth Shackle** | The hole closes to their knees, and holds for 4 seconds | It takes them down to the chin | You go under yourself, and tunnel | You surf the ground, and it parts for you | Listen. For as long as you stand still, footsteps show through walls | It takes hold of the leg that kicked you |
| 10 | **Rising Mountain** | A disc of ground tears free, with everyone on it, and slams back into its own hole | It stays up while you hold it | You come down with it, on top | A crack runs ahead of you, 16 blocks, opening | It turns over. What was on top is now underneath | It rises under the attacker only |

- **No earth underfoot?** Rock Strike still throws a pebble at a bit more than half, as now. Everything else needs ground where it
  acts, and says so.
- **What it's made of** still matters, as now: sand blinds, gravel bursts, deepslate hits harder and flies slower, mud holds longer.

## Movement and fighting: Tiger and Crane

It was the best fighting style of the old powers, and it stays: Tiger Claw, Gauntlet Claw, Twin Slab, Horse Stomp. Its body motion
is held to 2.0's standard, and it gains the rule: **the slab leaves its hole.**

- **Three strikes:** a **claw** that tears stone up into the fist; a **gauntlet**, the whole forearm behind it; and then both palms
  drive a **slab** out of the ground into them. Now there's a slab-shaped trench between you, and they've been knocked back to the
  far side of it. Let them come.
- **The dodge is Earth Slide,** as now. The ground carries you, and you don't lift a foot.
- **The counter is Neutral Jing,** as now: a pillar answers the attacker. What's new is that they come down into its shaft.
- **Planted.** This is what Root becomes. Stand on earth for 2 seconds, and stone closes over your boots. You hit a quarter harder
  and nothing shoves you, until you leave the ground. There's no ring to watch. You can see it on your feet.
- **At rest** you're low, feet wide, one fist at the hip. Nothing moves but your breathing.

**How the body moves,** in four families:

| Family | What the body does |
| --- | --- |
| **The heave** | Down first, hips below the knees. Then the back does it, not the arms, and the head comes up last |
| **The drive** | The back heel turns, then the hip, then the shoulder. The fist travels about a foot |
| **The stamp** | One knee up to the chest, and held there. Then all your weight, flat-footed. The arms go down with it |
| **The wait** | Both palms low and open, elbows heavy. You're listening with your feet |

## Getting around

Outside the tree, for everyone with Geokinesis.

- **Down one, up another (Level 1).** Drop into one of your holes, look at another, and you come up out of it. It takes a second,
  and nobody can follow.
- **Tunnel (Level 6),** as now, for as long as you've breath. You surface wherever you like, and it leaves a hole.
- **Earth Surf (Level 6),** as now: side-on, on a wave of ground that climbs a block at a time.

## Move evolutions

Five times, you pick one of two versions of a core move, for good until a respec.

| Level | Move | Evolution A | Evolution B |
| --- | --- | --- | --- |
| 10 | Rock Strike | **Homesick:** when it's hit someone, the stone goes back to its hole, through whoever's in between, and shuts it | **Rolling Stone:** it doesn't stop. It rolls on for 16 blocks, until it drops into a hole |
| 10 | Earth Stamp | **Aftershock:** a hole that shuts on someone knocks down everyone within 3 blocks of it | **Entombed:** whoever it shuts on stays under for 3 seconds, then comes up like a cork |
| 10 | Rising Mountain | **Landslide:** you tip it, and they all slide off the way you're looking | **Pancake:** you flip it like one. It lands upside down, with them under it |
| 14 | Pillar | **Domino:** kick it, and it falls the way you're looking, 5 blocks of it | **Jack-in-the-Box:** it goes back down and waits. The next one to stand there goes up with it |
| 14 | Earth Shackle | **Set in Stone:** nobody can struggle free, and each hit holds them a second longer, up to 4 | **Chain Gang:** it takes the two nearest as well, and what hits one hurts them all by a third |

## The skill tree: three branches

All three open from Level 1. Capstones open at 18, and Evolving at 20 holds a second. Every node is an interaction, not a stat
bonus. Skills marked "now" are ones Geokinesis has today, fitted to the rule. "Quake" marks what comes over from there. Any earlier
skill in the same branch opens the next.

### Boulder (what goes up)

| Level | Node | Kind | What it does |
| --- | --- | --- | --- |
| 1 | **Stacked Stones** | Passive | Now: you lift three thin discs instead of one stone, and each press throws one. The hole's as deep as you've thrown |
| 3 | **Know Your Stone** | Passive | Now: each kind of ground hits its own way |
| 6 | **Earth Gauntlet** | Active | Now, on the rule: a glove of stone grabs one foe and drags them back to you, across every hole on the way |
| 10 | **Homesick / Rolling Stone** | Evolution | See above |
| 10 | **Avalanche** | Active | Now, on the rule: five boulders, one after another, out of the ground in front of you. The five holes join up |
| 14 | **Domino / Jack-in-the-Box** | Evolution | See above |
| 14 | **Swallow** | Active | A hand of stone catches the next thing shot or thrown at you, and takes it under. Press again, and it comes out of any hole you look at |
| 18 | **Metalbending** | Capstone | Now: metal counts as earth. Iron doors open, armour drags its wearer down, and a hole you open under someone in iron is twice as deep |

### Mountain (what holds)

| Level | Node | Kind | What it does |
| --- | --- | --- | --- |
| 1 | **Sei Ping Ma** | Passive | Now: you're Planted in 1 second, not 2, and one jump doesn't lose it |
| 3 | **Stone Skin** | Active | Now, on the rule: plates of ground climb onto you, one for each open hole. They take the weight of what hits you. Press again, and it all goes back out |
| 6 | **Pile Driver** | Passive | Now, on the rule: while you're Planted, your third blow drives them in to the knee. That's a hole, and it counts |
| 10 | **Aftershock / Entombed** | Evolution | See above |
| 10 | **Mountain Armor** | Signature | See "Signatures" |
| 10 | **Higher Ground** | Passive | A friend standing on stone you raised is Planted too |
| 14 | **Set in Stone / Chain Gang** | Evolution | See above |
| 14 | **Foxhole** | Active | A hole opens under a friend, with a lid. For 4 seconds nothing can touch them, and they come up with 3 hearts more |
| 18 | **Wait and Listen** | Capstone | Now: stand still for a second and a half, and the next blow never lands. A pillar answers it |

### Fault (what's left behind)

| Level | Node | Kind | What it does |
| --- | --- | --- | --- |
| 1 | **Loose Edges** | Passive | The edge crumbles. A foe who stands beside a hole for a second goes in |
| 3 | **Seismic Sense** | Passive | Now: stand still, and footsteps show through walls. You feel it when one's about to step in a hole |
| 6 | **Fault Line** | Active | Quake: punch the ground, and a crack runs 14 blocks, throwing up everyone on it. It turns toward your holes, and joins them into one trench |
| 10 | **Landslide / Pancake** | Evolution | See above |
| 10 | **Epicenter** | Signature | Quake: see "Signatures" |
| 10 | **Burrowing Fang** | Active | Now, on the rule: up to three fangs of rock go under the ground after three foes. They start from your holes, not from you |
| 14 | **Wrong Hole** | Passive | A foe who falls into one hole comes up out of another, thrown, if you've two or more open. You choose which by looking |
| 18 | **Earthquake** | Capstone | Quake: for 6 seconds the ground rolls in waves, and each wave makes every hole within 16 blocks a block wider. Then they all shut |

## Signatures

You have one or the other. You can change your mind at a respec.

- **Mountain Armor (Level 10, Mountain).** You have this one now, and it stays: you wear the mountain for 8 seconds, and then it
  blasts off. **What's new:** it has to come from somewhere. It comes up out of the ground all round you, so you're standing on an
  island with a moat, and the blast knocks them into it.
- **Epicenter (Level 10, Fault).** This was Quake's. Both fists go into the ground, and eight faults run out to a ring 10 blocks
  wide. A second later every wedge between them tips up, and everyone on it goes with it. **What's new:** the wedges don't come
  down level. They leave a star of eight trenches, and it counts as one hole.

## Classes and Supers

The three it has now, played on the rule.

| Class | Super | What it does |
| --- | --- | --- |
| Offense | **Earth's Embrace** | The ground takes them to the waist, two walls clap shut on them, a pillar throws them up, and you punt a boulder into them as they fall. Where they land the ground opens, and shuts on them |
| Defense | **Stone Fortress** | For 12 seconds four slabs turn round you and take what's shot at you, and the four slots they came from are open round your feet. When it ends the slabs go home, hard |
| Support | **Mountain Hall** | For 12 seconds a dome of rock stands over everyone within 5 blocks, and there's a ditch all round it. Inside, you mend. Outside, they fall in the ditch |

## Hidden techniques

Found by experimenting, not bought. Found once, they're yours for good.

| Technique | How it's found | What it does |
| --- | --- | --- |
| **Cork** | Throw a boulder into a hole with someone in it | It's a stopper. They're in there until you pull it out, or for 6 seconds |
| **Batter Up** | Raise a pillar under your own stone while it's in the air | It goes twice as far, and hits half as hard again |
| **Strike** | Roll a boulder through five foes who are standing close together | They all go over, and the stone comes back to you |
| **Time Capsule** | Drop something into a hole, and shut it gently | It's in the ground there, and nobody else can dig it up. Open a hole in the same place, and there it is. One stack at a time |
| **Soft Landing** | Fall into your own hole from more than 8 blocks up | The ground gives, and throws you back up two-thirds of the way. No harm done |
| **Stepping Stones** | Sprint at water with Pillar | Stones come up from the bottom, one for each stride |
| **Sandwich** | Two people with Geokinesis raise walls facing each other | The walls meet in the middle |

## With other powers

Eruption, its combo with Pyrokinesis, stays. So do Quake's three: Drop Hammer and Earthfall are Geokinesis's now, and Jawbreaker is
for two Geokinetics. Two are new:

- **With Pyrokinesis: Fire Pit.** Fire in a hole can't go out until you shut it. When you do, it's shut in with no air. Open it
  again, and it bursts.
- **With Hydrokinesis: Mud.** Their water in your hole. Whoever's in it stays twice as long, and comes out half as fast.

## The world feeds it

| Stronger | Weaker |
| --- | --- |
| Earth, sand and stone: any natural ground | Wood, wool, glass and metal floors: only pebbles, until Metalbending |
| Doorways, bridges and corridors: one hole's enough | Wide open plains: they'll walk round |
| Mud and clay: they stay a second longer | Water over the ground: no holes, though pillars still come up |
| The Nether: what comes up is hot, and sets fire to what it hits | Anything that flies |

## What makes it its own power

| Not... | Because |
| --- | --- |
| **The Geokinesis there is now** | There, rock appears. Here it's taken, and the place it was taken from is half the power |
| **Quake** | That shook things. This takes the floor away. What was good in Quake was the ground, and the ground's here |
| **Vibe's rework** | That's about what things do when they shake. This doesn't shake anything it doesn't then move |
| **Heavyweight** | That changes what a thing weighs. This only ever moves ground |
| **Hydrokinesis's rework** | There's only one of that, and it comes when it's called. There can be seven of these, and they wait |

## What stays, what changes, what goes

| | |
| --- | --- |
| **Stays as it is** | Tiger and Crane. The feel of the rock: real blocks, made of the ground you're on. Tunnel, Earth Surf, Seismic Sense, Wait and Listen, Metalbending. Stone Edge and Bedrock Mail. The awakening |
| **Changes** | Everything you lift leaves its hole. The five core moves get six presses each. Earth Stamp shuts holes. Root is Planted, and you see it on your boots. The skills marked "now" are fitted to the rule |
| **Comes from Quake** | Fault Line, Epicenter, the great Earthquake, and its three combos |
| **Goes into something else** | Quicksand, Landslip, Rockfall and Grasp from Below are all holes and stones, so they come with the rule. Tunnel and Earth Surf are off the tree, for everyone. Shaking bullets to dust goes to Sonic Resonance |
| **Goes** | From Quake: Strain, Resonate, Quake Blast, Pressure Palm, the shell and the braces, Shake Loose and Surgical Fracture. Vibe does shaking better, and nothing else here needs it |
| **For whoever has it now** | They keep the power, their Level and their keys, and get every skill point back. Whoever has Quake becomes a Geokinetic at the same Level, with the same number of points |

## What was settled

You told me to do what fits the mod and is fair, so I've chosen instead of asking. Any of these can still be changed.

1. **On protected land the hole is drawn, not dug.** It still holds a foe, but no block moves. Refusing the move there would switch
   the power off in every claimed town.
2. **Your friends can't fall in, and you can.** A power that drops its own team in pits doesn't get invited back.
3. **Three seconds in, then three seconds safe.** Without that, two holes would hold somebody for ever.
4. **A foe in a hole can still hit you.** You've stopped its feet, not its arms, so you still have to stand somewhere sensible.
5. **Root has no ring any more.** It was a second bar to watch. Now it's stone on your boots or it isn't.
6. **Epicenter is a second signature, not an extra one.** Two at once would be the strongest pair in the game.
7. **Earthquake is a capstone, not a core move.** It's the biggest thing either power does, so it comes last and costs the most.

## For agents (when building)

- An old-world power: Level 20, three branches. Read [powers/geokinesis.md](agents/powers/geokinesis.md),
  [new-powers.md](agents/new-powers.md) and [fighting-styles.md](agents/fighting-styles.md)
  first. Move it onto `newpower/` as Vibe was (`newpower/Remade`). Keep the power's id (`phasing`), the five actions' ids and the id
  of every skill marked "now".
- **A hole is one object on the server** (`phasing/Pits`): owner, cells, depth, material, when it opened, and what's in it.
  `Pits.open(player, cells, depth)`, `Pits.shut(pit, how)`, `Pits.nearest(player)`. Every move that lifts gives its cells to it.
- **Digging is `TemporaryBlocks` with air,** the same store the pillars use, so a crash, a chunk that unloads or an owner who logs
  off puts it back. Never dig a block that has a block entity, holds one up, is a village's or a story place's, or fails
  `WorldMutationPolicy.mayBuild`. Then it's a drawn hole: the same object with no cells.
- **Sand and gravel above** a hole would fall in. Lift only a top block, and hold neighbours' updates while it's open.
- **Being held is ours, not the pit's.** The foe is moved to the hole's floor and held by the shackle's own code, so a drawn hole and
  a dug one hold the same. Bosses go through `DensityService.immovable`.
- Shutting moves bodies up and out first, then puts the blocks back (`Earthworks.crumble` has the order). Nobody is ever left inside
  a block.
- Quake's players change over once, at login. Its gifted mobs, its place in old fights and `Danger.answers` need Geokinesis in its
  stead. Grep `quake` before calling it done.
- Quake's combos move with their own ids. `PowerCombos` lists the pair.
