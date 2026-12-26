# Starfall: the Helixite meteor shower

Now and then, on a night nobody can know ahead of time, the sky fills with falling stars. Most burn up overhead. Some come down near you, each
marked on the ground well before it lands, and leave a crater with a lump of **Helixite meteorite** in it: the
sky-fallen form of the crystal the Formula lab and the Ability Dampener are built from. Now and then a great one comes down
near someone, on a village, in the open or into the sea, and players have eighty seconds to break it up in the sky, hold
it back or get everyone out. Every meteor is a rock in the sky that powers can strike, and stopping one pays better than
letting it land.

Nobody can sleep while stars are falling ("the sky's too bright to sleep"): a night slept through would skip the
shower, for one player alone or for a whole server. Players within 96 blocks of one another share their falling stars,
so a group sees as many as someone alone; players far apart each get their own. The great meteor is one a night for the
whole server (on 25% of starfall nights), near a random player.

Code: `meteor/` (`Starfall` schedules the night, `Meteors` runs every meteor, `Impact` runs a landing,
`MeteorGeometry` holds the numbers the drawing shares), art in `client/effects/setpiece/MeteorArt`. Tests:
`MeteorGameTests` (`./gradlew runGameTestServer --init-script tools/structure-gametest.init.gradle -PtestPackages=meteor`).
Photographs: `tools/meteor-preview.init.gradle` (a great meteor's fall), `tools/meteor-impact-preview.init.gradle` (a
great landing in a forest hamlet, into `build/meteor-impact-preview/screenshots/`) and
`tools/meteor-sea-preview.init.gradle` (a great meteor and a falling star coming down into the sea, into
`build/meteor-sea-preview/screenshots/`).

## When

- **Starfall night** comes at random, rarely, from dusk to dawn; at dusk everyone in the Overworld is told "Stars are
  falling tonight." Each night has the same small chance (`meteors.nightChance`, 0.07), and two starfalls never come
  within five nights of each other, so one comes about every twenty nights (half the gaps are 16 nights or fewer, a
  few run past fifty). It has nothing to do with the Eclipse: until December 2026 it was the night before every
  Eclipse, and the user asked for random times on rare occasions instead. The nights are rolled from the world's seed,
  so the same ones come after a restart (and operators can read the next one in the admin console's status).
  `meteors.showers` turns it off.
- **The sky:** falling stars cross the sky all night, everywhere in the Overworld, all running out of the same point in
  the sky as a real shower's do. Most are quick teal-white streaks. About one in twelve is a fireball: slower and brighter,
  with a violet tail, a glowing train that hangs where it passed, and a burst that throws off three pieces.
- **Falling stars near you:** about once every three minutes on average (`meteors.secondsApart`, 180; it was 90 until
  December 2026, when Helixite was too easy to come by), one comes down somewhere
  between 24 and 96 blocks from each player, on whatever is there: ground, a roof, a lake or the sea. The night has a
  shape: few at dusk (about one every seven and a half minutes), most around midnight (about one every 140 seconds),
  thinning toward dawn, about as many over the night as an even shower. A shower started by hand falls evenly.
- **A great one:** on one starfall night in four (`meteors.greatChance`, 25%), between two and a half and five minutes
  after dusk, a great meteor comes down near a random player, wherever the roll puts it (December 2026: "random
  landings", "no home protection"):

| Where | How often | Where it is found |
| --- | --- | --- |
| On a village | Half the time | The bell of a village up to 640 blocks from a player |
| Into the sea | One time in five | Open water 64 to 160 blocks from a player: at least 3 deep, with water 10 blocks out every way |
| In the open | The rest | Dry ground 64 to 160 blocks from a player |

  A village or a sea with none in reach falls back to the open. Nothing is spared: fields, forests, and any house a
  player built there are dug out like everything else.

## A falling star

- **You see it coming.** It appears high in the sky far off and comes down at a slant, burning teal and white, faster as
  it nears. Where it will land, a ring on the ground fills for the **twenty seconds** it takes to fall, the size of its
  blast. A whistle rises in the last seconds.
- **It can be struck down.** Two blows from a power break a falling star in the sky (see "Stopping it"): it bursts and
  its Helixite Shards rain down where it would have landed.
- **It lands:** a flash, a dome of light, and a shock ring that runs out along the ground (see "The landing" below).
  Anything within 6 blocks is hurt (worst at the middle), thrown and set alight; the ring shoves anyone out to 16 blocks.
- **What it leaves:** a crater about 7 blocks across with a block of **Helixite meteorite** at the bottom, glowing teal,
  its floor scorched to blackstone and basalt with a little magma, a lip of thrown-out rubble round its rim and the grass
  there burnt. Where `mobGriefing` is off it leaves no crater, breaks no windows and fells no trees; it drops its
  Helixite Shards on the ground instead.
- **Into water** it splashes down instead: a crown of water thrown up round where it struck and falling back, a jet
  climbing out of the middle, spray rolling out under the ring, rings of foam running over the surface and a column of
  steam. It digs no crater and throws no rubble; its meteorite sinks to the bottom (the bed is scorched to stone, never
  magma, so swimmers aren't dragged down), and the water boils over it while it is hot.
  A frozen lake counts as water: the ice breaks where it strikes and it sinks the same way. Rubble from a landing on
  dry ground never comes down on water or on the ice over it, so nothing is left floating when the ice thaws.

## Heard and felt

A strike is heard a long way off and felt harder the nearer you are.

- **As it comes down,** the ground round where it will land rumbles and shakes, building over its last seconds: a
  falling star's last 5 seconds within 72 blocks, a great meteor's last 25 seconds within 280 blocks. It is one steady
  sway that grows, strongest right where it will land and in the last moments.
- **When it lands** the ground jolts first, through the rock, then the boom arrives, late by the distance (sound
  crosses about 17 blocks a tick: three seconds a kilometre off). Close by it is a sharp blow and the camera shakes
  hard for a few seconds; far off it is a low boom rolling across the sky.
- **How far:**

| | Heard up to | Ground shakes up to | Shake at the middle |
| --- | --- | --- | --- |
| Falling star | 400 blocks | 110 blocks | strong, about a second |
| Great meteor | 1,400 blocks | 640 blocks | violent, three and a half seconds |

- **Broken in the sky,** a meteor bursts with a boom heard as far as a landing, a little softer, and its air blast
  rattles the camera; a piece breaking off a great one booms too, softer still. Neither shakes the ground.
- A meteor that lost rock in the sky lands with a softer boom and a smaller jolt. The shakes follow the camera-shake
  comfort setting.

## Helixite meteorite

| Block | Mined with | Drops |
| --- | --- | --- |
| Helixite Meteorite | an iron pickaxe or better | 2 to 4 Helixite Shards (Fortune adds more); Silk Touch keeps the block |

It glows teal and gives light (9), so craters are easy to find at night. Where a crater reaches bedrock, the
meteorite sits on it. A falling star leaves one block; a great meteor leaves a
heap of seven. In water it lies on the bed, up to 64 blocks down. A great meteor broken in the sky drops its **heart**
where it was coming down: 4 blocks of meteorite and 6 shards.

## A great meteor

- **The warning:** a distress call on 101.10 FM, a line in chat for everyone with a radio within 768 blocks, and a teal flare over the
  village (or over where it will land) that they can see. A bar for everyone within 200 blocks: `Great meteor 1:12   Rock 100%   Village 8/8`
  (`In the open` or `Into the sea` where nobody lives); the bar itself is the rock left. It takes **eighty seconds** to fall
  (`meteors.greatTicks`), growing from a point to a burning rock with a long trail, and the ring on the village fills
  as it comes: **20 blocks** of blast.
- **The village runs:** villagers inside the ring flee it, shout and glow, so players can find and carry them out.
- **Where nobody lives** the call says so ("Something huge is coming down out here in the open! Stay clear!", or "in the
  water! Get off the shore!"), and chat tells those near to stay clear of its 64-block ring. Into the sea it digs no
  crater: its crown of water is as wide as the crater would have been and its jet climbs about twice as high, then
  steam; its meteorite lies on the bottom. Afterwards those near are told where it came down and what it left.
- **If it lands on them:** everything within 30 blocks is hurt, badly at the middle, a crater about 29 blocks across
  and 9 deep is torn out of the village (where `mobGriefing` allows), and a heap of meteorite is left in it. Its ring
  runs out 64 blocks (see "The landing"). Players are told how many of the village lived. What was broken off it in the
  sky makes all of this smaller: with nothing left but a sliver, the blast, the ring, the harm and the crater are a
  little under half.

## The landing

A landing is one blast that runs outward on one clock: the ring you see on the ground is where the blast has reached,
and what it reaches happens as it gets there.

| | Falling star | Great meteor |
| --- | --- | --- |
| Hurt, thrown and set alight | within 6 blocks | within 30 blocks |
| Crater | about 7 across, 2 deep | about 29 across, 9 deep |
| The ring runs out | 16 blocks in half a second | 64 blocks in 1.3 seconds |
| Trees felled | out to 11 blocks | out to 45 blocks |
| Rubble thrown | 8 blocks, out to 7 | 64 blocks, out to 35, and they hurt |
| Dust column | 9 blocks high, 5 seconds | 44 blocks high, 15 seconds |

- **The ring shoves.** Past the blast, the ring throws anyone it passes back and a little up, hardest just outside the
  blast and gently at its edge. It doesn't hurt them.
- **Windows break.** Every pane and glass block inside the blast shatters; past it, fewer the further out (nearly all
  at the blast's edge, about a third at the ring's). Past the ring, glass is safe. A village puts its windows back as it
  rebuilds.
- **Trees fall away from it.** The trees nearest the crater are gone. Inside the blast a tree burns: its stump stands
  and its bare trunk lies on the ground, pointing away from the strike. Past the blast it is knocked flat, stump left,
  trunk laid outward and its crown at the far end. Only trees that grew there fall: a log house, a post or anything a
  player put down stands.
- **Rubble rains round it.** Blocks from the ground under it are thrown out in arcs and land round the crater; they
  never drop as items.
- **Dust.** A soft brown column of dust rises over the crater and spreads at the top, and a skirt of it rolls out along the
  ground and settles.

## Stopping it

Every meteor, great or small, is **a rock in the sky with a body you can hit** (December 2026; it used to be crouching
while you looked at it). Blows, beams, bolts and explosions that reach it break pieces off it: it cracks with white-hot
seams, shrinks, and each blow flashes on the face it struck and throws chips of crust. Its bar shows the rock left.

**You're told what you can do.** The first time a great meteor's bar reaches you, chat tells you what your own power
does to it (for example, `Your power hits it hard: strike it in the sky before it lands.`), what breaks it, and that
anyone can carry the villagers out. (The Guide, written before the explosion, says nothing of Starfall.)

| What strikes it | How much counts |
| --- | --- |
| A power's blow, beam or bolt | All of it; two and a half times for powers that reach what is out of reach (Pyrokinesis, Electrokinesis, Hydrokinesis, Superspeed, Flight, Sonic Resonance, Induced Radioactivity, Matter Assembly), one and three quarter times for Shapeshifting and Vibe |
| A power aimed at it (any move of 8 stamina or more used while it is in your sights, within 128 blocks) | A piece at once: 8% of a great meteor (Telekinesis, Cryokinesis, Geokinesis, Invisibility) or 5% (Quake, Space-Time); half a falling star, or a third. Once every one and a half seconds each. A telepath's aim finds no mind in a rock |
| An explosion | All of it, whoever set it off |
| A sword, an axe, or anyone without a power | A quarter |
| A bullet (not an explosive round) | A tenth |
| An arrow | Almost nothing (a fiftieth) |

- **No blow takes more than 8%** of a great meteor, and no more than 15% comes off it in any second, whoever strikes: a
  great one takes about seven seconds of everything a party has, and it is in reach for about twenty, low over the
  village in the last part of its fall. A falling star takes 16 (two blows of a power).
- **A great one is raised for whoever is near** as it starts: 400 for one fighter at Power Level 3, more for stronger
  fighters and for parties (up to three times), as a boss is.
- **It sheds as it breaks.** Each quarter broken off a great meteor (at 75%, 50% and 25% left) falls as a falling star
  of its own, onto ground round the ring: strike those down too, or clear the ground they ring.
- **Broken in the sky.** A great meteor broken 30 blocks or more above its ring burns up and is gone. Broken lower, it
  falls as four falling stars round its ring. Either way the village is spared the great one and remembers who broke
  it (whoever took the most off it), and its **heart** falls where it was coming down: 4 blocks of meteorite and 6
  shards, about what its crater would have held.
- **What stopping it pays.** Everyone who struck a great meteor earns Mastery by their share of the rock: 120 (a boss's
  reward) for a quarter of it or more, less for less, at least 1. If it lands anyway they earn half. A falling star
  struck down rains its 3 shards where it was going and teaches whoever broke it 6 Mastery. Only players with an
  awakened power earn it. Its village then thanks everyone there with Hero of the Village, by how it came through, as
  for any trouble ([How a call ends](emergency-band.md#how-a-call-ends)); a great meteor broken in the sky counts as the
  village saved by whoever broke it.
- **Striking it fills your Super**, as striking a boss does, so an Offense fighter can bring their Super to it.
- **Anyone** can carry the village out of the ring (sneak + use). Telepathy, Regeneration, Superspeed, Vibe and the
  rest get people out; that is their answer.

### Machines that watch the sky

Both run on RF and a charged Corona Cell ([helixite.md](helixite.md)).

- **Fallfinder** (called the Meteor Radar until 2.0). While stars are falling it sweeps 160 blocks round it (its dish turns). The moment a meteor sets
  out it sounds a siren and tells everyone within 96 blocks where it will land and how long it has; it gives a full
  redstone signal while one is inbound (wire it to doors, lamps or a bell). It hears tonight's great meteor a minute
  before it appears, before anyone knows where. It calls each meteor out once, even if you walk away and come back
  while it falls, and its Corona pays for ten minutes of sweeping however often its chunk unloads.
- **Sky Shield** (called the Meteor Deflector until 2.0). A falling star that would land within 48 blocks is shot with a beam of Eclipse light as it
  comes within 112 blocks, while still high enough to burn up: it bursts in the sky, and nothing lands (no crater, no
  meteorite). A great meteor coming down within 96 blocks is shot every 3 seconds it is in reach and the shield can
  pay; each shot is one blow, capped like any other, so a shield helps a party but never stops a great one alone.
  A star shot costs 12,000 RF and 4 Corona, a great shot 40,000 RF and 10 Corona. Each Range Upgrade adds 16 blocks to
  what it guards, and it shows its dome when you use it with an empty hand.

What both do in the new world, where no meteor falls, is on [new-ores.md](new-ores.md).

### What each power can do about it

Beyond breaking pieces off it, many powers have an answer of their own (December 2026). The first time a great meteor's
bar reaches you, chat tells you yours.

| Power | What it does |
| --- | --- |
| **Telekinesis** | **Grip** it (in your sights, up to 128 blocks off; an empath channeling Telekinesis can too) and your far hand holds it back: a great meteor falls at 40% of its pace for one hand on it, 16% for two; a falling star hangs still. While you hold it, where it lands slides toward where you aim (2 blocks a second for a great one, 5 for a falling star), never more than 48 blocks (32) from where it was going. **Grip again** flings the landing 8 blocks (16) on toward your aim and lets go; **Shift + Grip** lets go. Holding costs stamina every second (6 for a whole great meteor, down to 2.4 as it is broken; 3 for a falling star), and the hand slips when your bar runs dry, you can't use your power, or it gets more than 160 blocks away. A hand of force catches it from your side, palm to the rock and fingers curled over it, tethered back to your own hand, so everyone sees who is holding it. |
| **Sonic Resonance** | Your power's blows set it **ringing** for four seconds (rings of sound shake round it). While it rings, everyone's blows take half as much again, and the caps rise with them. |
| **Pyrokinesis** + **Cryokinesis** | A firebender's power leaves it **white-hot** for five seconds (the black rock turns molten orange and its trail burns gold instead of teal). A cryokinetic's power reaching it then **shatters** 12% of a great meteor off at once (a falling star outright), past every cap, in a flash of frost, with steam jetting out of its cracks. Both are thanked for it. |
| **Quake** | **Brace the ground:** use your power inside its ring in the second and a half before it lands. In its last moments stone plates lock along the ground from you to the landing and ring it, and it lands on them: its harm and shove are halved, fire burns out sooner, and the crater is 70% as big. |
| **Shield powers** (Invisibility, Telekinesis, Matter Assembly, Cryokinesis, Sonic Resonance) | From Power Level 10, when its blast reaches you your shield goes up (half the harm, a quarter from Power Level 15, never enough to kill) and **covers every villager and ally within 6 blocks** of you the same way. Whoever a shield holds is neither thrown nor set alight. |
| **Space-Time Manipulation** | Stopped time round its body (Freeze, a stopped moment) **holds it** where it is: the time left stops running, and blows still land. |

### Supers on a meteor

With a meteor in your sights within 64 blocks, an **Offense Super** (Y) plays a version made for it instead of taking a
foe. The meteor hangs still while it plays; the blow takes **35% of a great meteor** (42% at rank II, 49% at rank III),
past every cap, so it sheds pieces as it passes each quarter, or breaks a falling star outright. Pyrokinesis's leaves it
white-hot and Sonic Resonance's sets it ringing, as their blows do.

| Super | On a meteor |
| --- | --- |
| Rising Sun (Pyrokinesis) | Jets up over it, flips, and axe-kicks it, then drops home |
| Stratosphere (Flight) | Drills up through it on a spiral of wind |
| Apex Predator (Shapeshifting) | Leaps to it and tears it open |
| Thunderhead (Electrokinesis) | A bolt from the hand splits it |
| Glacier Fall (Cryokinesis) | A lance of ice drives into it |
| Riptide Barrel (Hydrokinesis) | A spear of water bursts it in steam |
| Final Movement (Sonic Resonance) | Rings of sound shake it apart |
| Point of No Return (Induced Radioactivity) | A beam burns through it |
| Grand Design (Matter Assembly) | A shell is built in the air and fired into it |
| Crush Box (Invisibility) | A lance of force splits it |
| Earth's Embrace (Geokinesis) | A spear of stone is hurled into it |
| Heartquake (Quake) | The ground is torn up and thrown at it |
| Wrecking Hand (Telekinesis) | Two great hands close on it and crush it |
| Ten Past Ten (Space-Time) | A clock face closes round it, and a thousand years pass for it in a moment |

Superspeed, Telepathy, Vibe, Regeneration, Empathic Mimicry and Power Amplification have no meteor version: their
Supers are for the people under it.

Where any meteor will land stays loaded until it has landed, so one you walk away from still leaves its crater and
meteorite to come back to. Craters heal over the next days, and a village a great meteor hit rebuilds
([Lasting consequences](lasting-consequences.md)).

## Admin commands

- `/heroesevolved meteor drop`: a falling star comes down where you are looking (or near you), with the usual
  twenty seconds' warning.
- `/heroesevolved meteor great`: a great meteor comes down on the nearest village bell within 64 blocks (or where you
  stand), with eighty seconds' warning.
- `/heroesevolved meteor great village|wild|sea`: a great meteor as a starfall night sends one, near a random player:
  on a village, in the open or into the sea (falling back to the open when there's none in reach). The admin console's
  *Falling meteors* row has *Great in the wild* and *Great at sea* near the chosen player.
- `/heroesevolved meteor break`: breaks the meteor nearest you in the sky, as if struck down (high, a great one burns
  up; low, its pieces fall). The admin console's *Falling meteors* row has the same as *Break nearest*.
- `/heroesevolved meteor shower on|off`: starts or stops a starfall night now. `meteor status` says whether stars are
  falling and how long until the night's great meteor, if it has one.
- `/heroesevolved village incident meteor`: a great meteor on a village up to 640 blocks away.
- `/heroesevolved meteor clear`: every meteor in the sky burns up harmlessly.

Meteors aren't saved: a falling star or a great meteor in the sky when the server stops is gone when it starts again.
