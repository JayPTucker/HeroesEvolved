# Gifted mobs: guardians, renegades and champions

Powers aren't only for players. Any villager can carry one, any power at all, and so can the illagers who raid them
(pillagers, vindicators, evokers and illusioners). **Nothing else does:** no zombies, skeletons, witches, piglins or other mobs; powers belong to people,
until the Wither is first beaten (hard mode, below). A mob with a power uses it, for or against you. The strongest are mini-bosses
in the spirit of Apotheosis's bosses and Cataclysm's fights: named, graded, readable, and worth beating.

Code: `gifted/` (`GiftedMobs`, `GiftedMob`, `MobMoves`, `Renegades`, `GiftedRaids`, `Rarity`, `GiftNames`), village
events in `village/` (`VillageIncidents`, `VillageTickets`, `Villages`), art in `client/effects/setpiece/GiftArt` and
`VillageArt`. Tests: `GiftedMobGameTests` (`./gradlew runGameTestServer --init-script tools/gifted-gametest.init.gradle`
runs them with the village and radiation tests).

## Where they come from

| Who | How | Rarity |
| --- | --- | --- |
| A **villager or wandering trader** | 5% are born with a dormant gift (`eclipse.giftedVillagerChance`): any power, Empathic Mimicry included. A stray mote drifts off them now and then; an Empathic Mimic sees them glow and can copy it. | rolled when it wakes |
| A **gift waking** | Village incidents (every 20 minutes, 50%, in a village up to 640 blocks from a player) and the end of each Eclipse wake dormant gifts. See [the emergency band](emergency-band.md#where-they-happen). | Guardian: Uncommon or better. Renegade: Rare or better. |
| A **raid's champion** | Each wave's leader (the one with the banner) has a 30% chance (`villages.giftedRaidChampionChance`), more in later waves. **The last wave's leader always is.** | Rare or better from the second half; the last wave Epic or better |
| A **patrol leader** | 35% of pillager patrol leaders (`villages.giftedPatrolLeaderChance`): a named mini-boss crossing the land, perhaps past your home. | Rare or better |
| A **wild one** | 1% of illagers that spawn on their own, outside a raid or patrol (`villages.giftedWildChance`); vanilla rarely spawns them that way. | any |
| A **monster with fallen light** (the new world) | After dark, about one a night near each group of players: [the new world after dark](the-new-world.md#old-powers-in-monsters) | Mostly Uncommon and Rare; a mini-boss only from about Power Level 8 |
| A **touched monster** (hard mode) | Once the Wither has been beaten in the world, 5% of the Overworld's zombies, husks, drowned, zombie villagers, skeletons, strays, bogged and witches that spawn on their own (`villages.witherTouchedChance`; the `heroesevolved:wither_touchable` tag). The Wither's scattered light woke a power in them ([wither.md](volume-one/wither.md#its-death)). An Epic one calls its own kind to its side, not raiders. | 70% Uncommon, 25% Rare, 5% Epic |

## A gift wakes: guardian or renegade

When a villager's gift wakes, it goes one of two ways: three times in four a guardian, one time in four a renegade
(`villages.giftedEvilChance`, 0.25; renegades came twice as often until December 2026):

- **A guardian.** They stay a villager and defend their village with their power: they go for monsters, raiders and
  evil gifts near them, never people, villagers, golems or animals. Light spirals up them into a halo of pale gold, and
  nearby players are told who now guards the village. Their name shows when you look at them. Between fights they use
  their power for the village's work and ask for favours ([Gifted villagers at work](gifted-villagers.md)).
  **A guardian with Regeneration can't be killed by an ordinary blow,** just as a player with it can't: struck down,
  they fall onto their back, still and past hurting, chat says "Wren is down. Their body is already mending itself.",
  and everything that was after them walks away. When their body has mended (as long as a Regeneration player's at the
  Power Level their rarity is tuned for: Uncommon 2, Rare 3, Epic 4, Mythic 5) they get back up half healed, with a
  flash of green. `/kill`, the void, Sylar and a Drain still end them.
- **A renegade.** The gift goes to their head. Crimson cracks climb them, a ring of crimson closes in on them, and they
  turn into an **illager** carrying the same power: a vindicator for the hand-to-hand powers (Superspeed, Geokinesis,
  Regeneration, Geokinesis, Shapeshifting), an illusioner for the mind's (Telepathy, Invisibility, Space-Time, Mimicry,
  Vibe), a pillager for the rest. They keep a name ("Hollis the Ashen") and wear it overhead, glow for a minute, and
  wear a crown of crimson thorns. They carry no crossbow, axe or bow and cast no illager spells: a renegade fights only
  with its power, closing in until its moves can reach. Then they lay siege to their own village.
- A **radioactive** gift that wakes good can't be held by anyone good: that villager melts down
  ([the emergency band](emergency-band.md#a-villagers-meltdown)).
- A **storm's** gift (Pyrokinesis, Flight, Cryokinesis) that wakes good may wake too strong to hold (40%,
  `villages.overloadChance`): an overload, a wildfire, a supercell or a blizzard round them, until someone calms them.
  Calmed, they guard their village as above ([Overloads](volume-one/overloads.md)).

## A renegade's siege

The neighbours react from the first uncontrolled flash: they shout, scream and scatter. A villager with a roofed home
away from the danger runs there and stays inside. Anyone whose home is too close, destroyed or absent runs away from
the power instead. If the danger moves toward a hiding place, they leave it and escape again. Calm awakenings that
produce a guardian leave the village at peace.

- **The bell rings** and the village hides; it rings again every thirty seconds. Raiders near the bell glow.
- **A distress call** goes out to everyone with a radio within 768 blocks: a line in chat, a crimson flare over the
  village that can be seen from hundreds of blocks away, and the words on 101.10 FM. The village stays loaded until it is over.
- **Every 45 seconds it marks one of its village** (`villages.renegadeKillSeconds`). A ring of crimson thorns opens round
  the villager it chose, three thorns hang over their head, and a line of crimson dashes runs from the renegade to them.
  They glow, shout for help, and anyone near is told: "Hollis the Ashen has marked the smith! Get them away, or stand
  with them." The ring closes over **eight seconds**, with a clock round its first width filling as it does. Only when
  it has closed can the renegade's blow land on them; until then, and on everyone else of its village, its blows and
  powers don't land. Between marks it walks the streets and fights the golems and anyone who comes. Its boss bar says
  who it is hunting: `Hollis the Ashen  Rare Pyrokinesis  Village 7/9  Hunting the smith`.
- **Saving the marked.** The ring breaks (gold light, its thorns thrown off) and the villager is safe until the next mark
  if, when it closes:

  | Answer | Who can |
  | --- | --- |
  | You stand within 2.5 blocks of them ("stood in its way"; the renegade turns on you) | anyone |
  | They are more than 32 blocks from the renegade (lead them off, or carry them) | anyone; Flight's carry, Superspeed |
  | You are carrying them | Flight, Telekinesis, anyone who can lift |
  | They are inside a force field | Invisibility |
  | The renegade can't act: frozen, stopped, embedded, contained, carried, staggered, its power switched off, or held in any power's hold (a telekinetic's Grip, an Earth Gauntlet pinning it to a wall, a shapeshifter's grab, an Aurora's Ribbons, a taser's stun) | Cryokinesis, Space-Time, Geokinesis, Telekinesis, Shapeshifting, Electrokinesis, Aurora, a stun gun, an Ability Dampener, a heavy hit during its windup |

  Picked up or sheltered, they are saved at once. A ring left closed for thirty seconds without its blow landing opens
  again and it marks someone else.
- **Each renegade you end makes the next harder.** Every renegade you bring back or stop (and everyone fighting it
  beside you) counts as a win: the next renegade has a fifth more health and hits a tenth harder for each, up to five
  ([Bosses come back harder](progression.md#bosses-come-back-harder)).
- **Bringing them back.** A renegade was someone. At **30% health** it falters for four seconds ("Hollis the Ashen
  falters. Crouch beside them to reach the person inside, or end it."), and while it falters, is held (as above) or is
  spent after its signature, **crouching within 3 blocks of it reaches the person inside**: a gold bar fills over three
  seconds with one of you, and slips back while nobody reaches. A **telepath** reaches from 16 blocks away while they
  can see it, and a telepath, someone with **the same power** or an **Empathic Mimic** reaches twice as fast; more people
  help (the nearest counts in full, the rest half). When it fills, the crown of thorns shatters, gold climbs the body and
  in a flash they are a villager again, their gift good, guarding the village they besieged. The siege is over, the
  village is saved, and whoever reached them is thanked as for killing it. While they change back nothing can hurt them.
- **Each player is told what their own power can do.** The first time someone sees a renegade's siege or hears its
  call, chat tells them once what their power can do against it (to hold it, shelter its mark or reach the person
  inside), then what anyone can do.
- **Only players can really hurt it.** A golem, a wolf pack, a lava pit or a fall chips at most 3 health a blow, so the
  village's own golem can't end it before help comes. A player's blows, shots and pets land in full.
- **It stays near home.** With no one to fight it walks back to the bell, and out of a fight it heals. It never heals while it reels, or while someone is reaching the person inside.
- **The end, three ways.** Kill it, or bring them back, and whoever is left is saved: the village thanks whoever did it
  and everyone near (Mastery and Hero of the Village; see [How a call ends](emergency-band.md#how-a-call-ends)), and its
  flare bursts all clear. If nobody is left, the village has fallen and the renegade stays there, waiting. After fifteen
  minutes the calls stop either way.
- **Help from other villages.** If the call is still going after half a minute, up to two guardians of other villages
  within 256 blocks set out for it ("On the band: Wren, Elmwood's guardian, heard the call and is on the way to
  Ashford."). They walk while anyone watches, cover the road faster while nobody does (fliers and speedsters twice as
  fast), fight beside you when they arrive, and go home when it is over. See
  [Guardians answer calls](emergency-band.md#guardians-answer-calls).

The siege is saved on the renegade, so it carries on through a restart or an unloaded chunk.

Every renegade, besieging or not, leaves a trail of its power's marks behind it, which fade over a day. A telepath (or
anyone with Vibe, Mimicry or Space-Time Manipulation) notices it ("Vesna Stormcaller passed near here not long ago."),
and crouching by a mark tells anyone which way it went ("Vesna Stormcaller passed this way, heading east, about an hour ago.").
See [Power traces](volume-one/power-traces.md).

## Rarity

Like Apotheosis's bosses, every gifted mob is graded. Its name is in its rarity's colour, and the beads on its sigil
count its rarity.

| Rarity | Colour | Health | Damage | Casts | Moves | Also |
| --- | --- | --- | --- | --- | --- | --- |
| Uncommon | green | +20 | ×1.0 | normal | one | 30% knockback resistance |
| Rare | aqua | +40 | ×1.2 | 15% faster | two | 40% knockback resistance |
| Epic | purple | +80, +4 armor | ×1.4 | 25% faster | two, signature once unbound | boss bar, one follower |
| Mythic | gold | +130, +10 armor | ×1.7 | 35% faster | two and its signature | boss bar, two followers |

Damage also scales with difficulty (Easy ×0.75, Hard ×1.25). Gifted mobs move faster than their kind (15–30%) and never
despawn, except monsters the Wither's light touched (its hard mode), which despawn like their own kind.

**More players, more of it.** A hostile gifted mob (a renegade, a raid champion, a patrol leader, a wild one) gains half
its health again for each player past the first fighting it within 32 blocks, up to three times its health with five,
keeping its share of health as it grows, and never shrinking mid-fight. A while after the fight it is itself again.
Guardians don't grow: they fight for you.

**Stronger players, stronger mobs.** A wild gifted illager, a patrol leader and a raid champion also keep pace with the
Power Levels of the players near them when they appear, like every hostile mob
([Monsters keep pace](progression.md#monsters-keep-pace)): up to twice their health and half again their damage at
Level 20, on top of their rarity. Renegades (villagers whose gift turned) and followers don't.

## How they fight

Every power has two ordinary moves and a signature, cast from the mob the way the power looks on a player (the same
effects: Pyrokinesis's fire, Electrokinesis's forks):

| Power | Moves | Signature |
| --- | --- | --- |
| Telekinesis | throw, pin | storm (lifts everyone near, slams them down) |
| Electrokinesis | chain lightning (each one it strikes goes on its **line**), thunderstrike (marked; it closes the line) | dead short: a ring on the ground, then everyone on the line is struck at once, harder the more there are |
| Cryokinesis | ice lance (its blow stops in a block of ice beside you, turning to follow you; it keeps its line for half a second, then the ice breaks and it goes on), cold snap (its next hit from close by is caught the same way) | blizzard (blows left hanging all round you) |
| Pyrokinesis | fire stream (if you're burning it breathes your fire **in** instead, and you go dark), fire bolt | firestorm: a marked ring, and everyone it holds dark bursts with it |
| Induced Radioactivity | radiant heat, gamma lance | meltdown pulse (a long, loud charge: hit it to break it) |
| Superspeed | blitz (a flurry of blows), a thrown bolt | whirlwind |
| Space-Time | fold behind you (its hand takes your next second: you stand still for most of one), slow time | still moment (you stop; it walks round you with a touch from each side, and both land at once when time goes on) |
| Sonic Resonance | scream, burst | crescendo |
| Flight | dive, gale | skyburst (dashes through you) |
| Telepathy | dominate (monsters turn on you; a guardian turns monsters on each other), mind spike | mind crush |
| Invisibility | vanish and strike from behind, force push | force bubble (held, then crushed) |
| Geokinesis (earthbending) | rock throw (a stone torn from the ground), embed (sunk to the waist in the floor), ground pound, fault line (a crack runs at you) | pillar ambush (a marked pillar of rock rises under you) |
| Matter Assembly | crossfire (marked), shield | shard storm (marked) |
| Regeneration | reckless lunge, blood mend (heals it and its side) | sever; and a mini-boss **gets back up once** (not while its power is switched off) |
| Hydrokinesis | water whip (and two seconds later the water comes home, through whoever is in between), drench | geyser (marked) |
| Vibe | blast and blows on your **beat** (the third in time opens you: half as much again, and your power goes quiet for three seconds), breach step (through a door, out beside you) | rift fall: a marked ring, then the floor drops you out of a door in the sky |
| Shapeshifting | beast lunge, terrify | Apex Form (grows half again its size) |
| Empathic Mimicry | none of its own: it **copies the power of whoever it fights** (yours, or a guardian's) | |

**Out of a line, and off the beat.** A gifted electrokinetic's line is the blue thread from its hand to whoever it struck, and
nothing hurts until it closes. Get 13 blocks from the last one on it, put a wall between, or stagger whoever holds it. A gifted Vibe
finds your beat with its first blow; get clear of it and it has to start again. Both also **travel** their way: an electrokinetic
turns to lightning to reach somebody it can't walk to, and a Vibe opens two doors, so watch the far one.

**Dark and waiting.** A gifted pyrokinetic who breathes your fire in leaves you smouldering, red in the cracks, for two and a half
seconds, and then you burst. Water puts it out for good; so does making the pyrokinetic reel, or getting 16 blocks away.

**They read the fight.** Everything hostile with a power goes for the move that suits the moment: an area blow when two of you
stand together, a reaching one when you're in the air, and nothing that would do no good. It walks to where that move works from,
so a fire zombie keeps its distance and a regenerating one closes in. **While a power is ready it leaves its bow and its claws alone.** While
everything cools down it is a zombie or a skeleton again.

**And each has one answer to a blow** (renegades have their ward instead). It uses it when you hit it, then has to rest about eleven seconds
(less for the stronger ones), so a second blow gets through:

| Powers | What it does | How to beat it |
| --- | --- | --- |
| Cryokinesis, Geokinesis, Matter Assembly | A **wall** of ice, stone or plates stands up in front of it | Walk round it, or break it |
| Invisibility, Hydrokinesis, Induced Radioactivity, Shapeshifting | A **shell** closes all round it: a force field, water, light, scales | Break it. It holds about a quarter of the mob's health |
| Superspeed, Space-Time, Flight, Telepathy, Vibe | It **isn't there any more**: a step aside, a fold, a leap | Hit it again |
| Electrokinesis, Pyrokinesis, Sonic Resonance | It takes half the blow and winds up a **burst** that throws off everyone near | Step out of the ring, or break the windup |
| Telekinesis | It **catches** the blow, and throws it back | Step aside, or break the windup |
| Regeneration | Most of the wound **closes** again after two and a half seconds | Hit it once more before it does |

Breaking a wall or a shell makes it reel, wide open, for two seconds. It has no answer while it casts or reels, or with its power switched off.

**Every move can be read before it lands.** A ring fills at the mob's feet in its power's colour while it winds up
(full when the move lands), its hands glow where the move will leave them, an illager, a zombie or a skeleton raises its arms (both for a cast,
one aimed at you for a pointed move, both overhead for a slam), and each move has its own sound. Marked moves show where
they will land (a ring of fire, a telegraph bolt, a geyser's mark, a frequency ring): step out of it.

**Counterplay.**

- **Break the cast.** A heavy enough blow during a windup (6 damage for an Uncommon, 8 Rare, 10 Epic, 12 Mythic) breaks
  it and staggers the mob for a second and a half, taking a quarter more damage. You're told when you do it.
- **Punish the signature.** After its signature move a mob is spent for three seconds and takes half again as much
  damage; its sigil dims and cracks.
- **Dampen it.** An Ability Dampener's field or a Nullifier round switches a gifted mob's power off, as it does a
  player's: all of it at once. A windup breaks and it staggers, whoever it pins or holds is let go, a flurry of blows
  stops, a move still landing in steps lands no more, and a Regeneration gift stops healing. A renegade stands quiet
  until it wears off (8 seconds, as long as a player is held, even if it passes into its next phase meanwhile), so it is the moment to close in; its ward falls at once. A dampened evoker or
  illusioner can't cast its own spells either (fangs, vexes, mirror images, blindness).
- **Freeze it or stop its time.** It can't cast while frozen solid or held in stopped time.

**Unbound.** At half health an Epic or Mythic mob stops holding back: rings burst along the ground, a pillar of light
flares, its crown throws bolts, a raid horn sounds and everyone near is told it is unbound. It clears its effects (all but a dampener round), takes
less damage for three seconds, casts faster and hits harder, an Epic one gains its signature, and its followers (a
vindicator, then a pillager) answer the call.

## Fighting a renegade

A renegade (a turned villager) or one of the Company's taken people is a mini-boss with someone still inside. It
carries the whole of its gift: **twice the health** of a gifted mob of its rarity, and a fight in three phases.

| Phase | When | What changes |
| --- | --- | --- |
| I | from the start | its ordinary moves, **in turn** (the one it has gone longest without comes next), so you can learn them |
| II, unbound | at **65%** health | a shove clears the ground round it, a pillar of light, a raid horn; it gains its signature, casts faster and hits harder, raises a **ward**, and its moves come in **pairs** (a pin, then a throw; chain lightning, then a thunderstrike). After a pair it **slumps**, open, for over a second |
| III, breaking | when its falter at **30%** passes and nobody reached the person inside | a heartbeat, crimson flames, its bar turns red; its ward forms again at half, its moves come faster and its pairs closer |

**The ward** is a cage of turning rings in its power's colour, drawn only as far round as it has left, so a cracking
ward shows gaps. While it stands **nothing reaches the body**. It breaks fastest to powers: a plain sword or arrow does
half, a power's blow does it fully, and a power that answers shields (see [the bosses' locks](skill-trees.md)) does
more; an aimed power use from range (a lance, a beam, a thrown stone) knocks a quarter or more off at once. **A
Nullifier round tears it away outright.** Broken, it reels open for two and a half seconds and takes a quarter more
damage. The bar shows what is left: `UNBOUND  Ward 60%`.

**Its warnings.** Every move gives at least 8 ticks of warning, and one that hits all round it at least 12, with a
**crimson ring on the ground exactly as wide as the hit** that fills as it lands: step outside it. A move that lands on a
spot (a whirlwind, a drench, a pillar) marks that spot as it starts; moving beats it. Against weaker fighters its
windups run up to 15% longer.

**It can't be cheesed.**

- No single blow takes more than **7%** of its health (6 at least), and no second more than **12%**.
- Blows from **more than 24 blocks** away weaken, and from 40 do nothing.
- Its blows partly **pass armour** (30%).
- It never strays more than **56 blocks** from its bell (a taken asset: from where the Company set it down); past that
  it drops you and walks home. Left alone far from home for ten seconds, a renegade whose gift really teleports
  (Space-Time or Vibe) steps there through it; every other renegade has to walk, so one you wall in stays walled in.
  Nor does any other gift take it through walls in a fight: Invisibility's vanish walks round behind you unseen and
  Flight's dive flies down to you, and a wall stops both.
- Leave the fight and it heals, but **never back past the line of the phase it is in**, and its ward grows back.
- Stand on a pillar it can't reach for two seconds and it **drags you down** after a short grip (a line from its hand to
  you; break its sight to slip it). It is a reposition, not a blow: no fall damage.

**It fights with all it has (Trello #290).**

- **It uses every move.** It walks to wherever the move it wants next reaches, backing off if you are too close for it,
  instead of standing at the reach of its shortest move. In range and waiting, it circles you.
- **It never stands stuck.** If it makes no headway toward you for four seconds it jumps; if it still can't reach you
  (shut in, up where no path goes), it leaves you be for ten seconds and goes back to the town, so you have to come to it.
- **Nullified, it isn't helpless.** With its power off it draws a sword and comes at you; badly hurt (under 40%), or
  facing two players or more within 12 blocks, it runs instead. The sword goes when its power comes
  back, or when it falters.
- **It ruins the town.** Between its kills, when nobody is keeping it busy, it walks to the nearest house and tears a
  hole in it every eight seconds (an explosion of splinters and a villager crying "It's tearing the houses down!"). It
  never touches your own blocks, a bed, a door, a chest, a bell or anyone's workstation, and nothing under
  `mobGriefing false`. When the siege ends, unless the village fell, the villagers mend every hole. So one of you keeps
  it busy while another guards whoever it marks.

**Taking its head (the one finisher).** A renegade whose gift is **Regeneration** mends as it fights (a little every
second and a half, and a quarter of its health with Blood Mend), so wearing it down is a race; a Nullifier round stops the
mending while it lasts. Once it is worn down to **30%** (the line where it falters), its neck is open: a **crimson cut
line** glows round it, beating with its heart. Then a **full swing of a sword or an axe** (Hiro's sword counts) takes its
head:

| | |
| --- | --- |
| Who | a renegade or a taken asset with Regeneration (no other renegade, no other gifted mob) |
| When | at or under 30% of its health, while it isn't being brought back |
| With | any sword or axe, swung at full strength (vanilla's attack bar full; a hurried tap, a fist or a power doesn't) |
| What happens | the blade's arc sweeps across its neck, a flash and a ring open on the cut, its head flies off away from you and rolls, and its heartbeat stops |
| After | it is dead for good: no second life, no caps; you get its rewards as for any kill, and the blade takes one point of wear |

Every other blow fights it as before, and you can still crouch beside it to bring the person back instead.

**Party scaling.** It grows with the fighters within 32 blocks: each gifted fighter counts as one at the Power Level its
rarity is tuned for (Uncommon 2, Rare 5, Epic 9, Mythic 13), a little more above it, less below, half without a power.
Its health scales with the party's total (up to three times), its blows a little with the party's average, and it
never shrinks mid-fight.

## What you get

Like Apotheosis's bosses, a beaten gift always drops something worth having:

- **its own weapon,** named for it ("Hollis's Crossbow") in its rarity's colour and enchanted (level 10 for Uncommon up
  to 34 for Mythic), if it carried one (a renegade fights bare-handed, so it has none);
- **emeralds** (2 to 13 by rarity) and **experience** (30, 60, 140 or 300);
- **Mastery** for whoever struck the last blow (10, 20, 40 or 80), and a line in chat naming what they beat.

A renegade's fight is worth more, **whether you end it or bring the person back** (saving them is never the poorer
choice): **Helixite shards**, 2 for an Uncommon and 2 more a rarity, one more on Hard and one more if it reached its
breaking. **The first renegade of each power** you stop or save drops half as many again and a burst of experience (120),
and you're told so. A renegade made by an admin gives nothing extra.

Guardians are mourned, not looted.

## What you see

One picture for every gift: **a sigil over the head** in the power's colour (the same colour an Empathic Mimic feels).

- A guardian wears a **halo of pale gold**; an evil gift a **crown of crimson thorns**, tipped white-hot, with a dark
  band under it so it reads in daylight.
- **Beads** on the sigil count its rarity; a mini-boss has a second ring turning the other way.
- Winding up: **a ring fills at its feet** and its hands glow.
- Unbound: **flames climb it**, two strands, its power's colour and crimson.
- Spent: the sigil dims and cracks. Staggered: it wobbles, and an illager's arms hang loose.
- **Dampened** (a Nullifier round, a field): the crown **greys and stops turning**, its flames go out, an illager's arms
  hang and its head drops. Whoever fired is told: "Hollis the Ashen's power goes quiet."
- A renegade's **ward**: turning rings round its body, opening gaps as it cracks. **Breaking**: crimson flames. A
  renegade with Regeneration worn down: a dashed crimson **cut line** round its neck, pulsing with its heart.
- Its body: an illager gathers into a move over the first half of its windup, trembles harder as it nears landing,
  plants its feet, and snaps through the strike before settling.
- Hostile gifts glow for a minute when they appear, so you can find them. Patrol leaders, raid champions and gifts
  waking in a village also say so in chat to players within 140 blocks: "**Vesna Stormcaller** (Rare Electrokinesis)
  leads a patrol nearby." Wild and touched ones rise without a chat line; their glow and crown give them away.

## Admin commands

- `/heroesevolved gifted give <power> [rarity] [evil|good]`: the nearest mob within 8 blocks gets a power.
- `/heroesevolved gifted summon <power> [rarity] [pillager|vindicator|illusioner|evoker]`. Only villagers and illagers (and, in 2.0, the [Endborn](relics-and-dungeons.md)) can be given a power; `give` picks the nearest one.
- `/heroesevolved gifted cleanse`: the nearest gifted mob loses its power.
- `/heroesevolved gifted cast <move>`: the nearest gifted mob winds a move up at you.
- `/heroesevolved gifted renegade [status|phase|ward|wreck]`: the nearest renegade's phase, health, ward and party weight
  (and whether it is stuck, fighting with a sword, or how many blocks it has torn out); its next phase forced; its ward
  broken; or a hole torn in the nearest house now. The admin console's **Village awakenings** row shows the same status
  and has **Next phase**, **Break ward** and **Tear a house** buttons.
- `/heroesevolved gifted revive`: the nearest downed guardian within 32 blocks gets back up now.
- `/heroesevolved village turn|guardian|wake|incident|calm`: see [the emergency band](emergency-band.md#admin-commands).
