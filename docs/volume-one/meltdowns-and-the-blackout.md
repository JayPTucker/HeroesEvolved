# Meltdowns and the blackout

Two things the old world did to villages, taken out in January 2027. They are kept here as they played. The storms of other
gifts are in [overloads.md](overloads.md); how they were built is in [notes/village-emergencies.md](notes/village-emergencies.md),
and every line in them in [script/village-emergencies.md](script/village-emergencies.md).

## A villager's meltdown

**How it starts.** As each Eclipse leaves (the Departure phase), roll once: there is a 20% chance that, 20 to 80 seconds
after the sun comes back, a grown villager in a village within reach of a player starts to glow. A villager whose gift is
Induced Radioactivity and wakes good melts down the same way: nobody good can hold it.

**What everyone sees.**

- **The villager:** a light under his skin that swells and quickens as it builds, cracks of white light over him,
  rings of heat drawing in, and in the last seconds a pillar of light. He can't move.
- **His neighbours:** they panic the way Odessa's crowd did in the vision of the past. Every villager within 20 blocks
  of him sprints away, and anyone asleep wakes up. The same recorded screams ride the runners, and every second or so
  one of them shouts in a red bubble over their head, starting with "It's happening again!" and then lines like
  "The prophecy was true!!", "Not again! Not again!" or "Make for the green light!". They run out of his reach, not to
  the safe point: getting them there is the players' job.
- **The countdown:** a bar for everyone within about 110 blocks: `Meltdown 3:42  Safe 3/9`. It turns red for the last
  ten seconds, and the ground shakes.
- **The call for help:** on 101.10 FM from the bell, in chat for everyone with a radio within 1,536 blocks, and an amber
  flare they can see.
- **The safe point:** a green column of light with a ring on the ground, well outside the village and the radiation:
  the nearest open, dry, natural ground (not a roof or a treetop) that has no bed, job site or bell within 24 blocks,
  is at least 40 blocks from the bell, and is at least 76 blocks from him (three times the blast's reach), tried first
  on the side away from him.
- **Who is still in danger:** every villager of his village who isn't at the safe point yet glows, so players can find
  the ones hiding in houses or wandering off. A villager stops glowing when they reach safety.
- **What pours off him:** shock waves, a lethal near-field and the ground decaying round him, all growing as the
  countdown runs out. Getting close needs a suit (see [Meltdowns, friction and the suits](../protective-suits.md)).

**Getting everyone out.** Anyone can pick up a villager (sneak + use) and carry them. A villager set down at the safe
point counts as safe, with a chime, and stays put there until it is over.

**Who counts as his village.** Every villager within 64 blocks of the bell when it starts, every villager whose home,
job site or meeting place is within 64 blocks of the bell (even one wandering far off), and anyone who comes within the
blast's reach of him while it lasts. The village is gathered again every two seconds, so villagers who wander in, or
are born, count too; nobody is ever taken off the count. It is saved with him, so an unloaded chunk or a restart keeps
it. If he is carried within the blast's reach of the safe point, nobody there counts as safe until he is moved away
again, and players are warned.

**Stopping him.**

| How | What it does |
| --- | --- |
| A speedster's containment run (the Cyclone key near him) | Holds the heat in. Ten seconds held, building to a climax, and he is cool, as for a radioactive player. **Needs the whole velocity suit:** without it the speedster burns up on the ring for three and a half seconds, then burns away, and he still goes off. |
| A radioactive player crouching within 3 blocks | Draws his heat into themselves. Eight seconds of it and he is cool, but they take on 64 Core, enough to run them Hot. They are immune to his heat, and his waves don't throw them. |
| Holding Ice Blast on him (Cryokinesis) | Holds the countdown while the stream stays on him, and never hurts him. Twelve seconds of unbroken contact and he is cool, as for a radioactive player; looking away starts the twelve seconds again. Near the end his near-field reaches as far as Ice Blast, so a cryokinetic needs a suit. |
| Freezing him solid (Cryokinesis) or stopping his time (Space-Time) | Pauses the countdown for as long as it lasts. |
| Slowing time round him (Space-Time's Between Seconds) | His countdown runs on the field's slowed beat, as everything else in it does (a third of the pace or less), for as long as the field lasts. |
| Water on him: standing him in water, or soaking him (Hydrokinesis) | Cools him: his countdown runs at **half speed** while he is wet, and steam boils off him in white puffs ("The water is cooling him."). Anyone can do it with a bucket and a hole. |
| A telepath within 16 blocks who can see him (Telepathy) | Eases his mind: his countdown runs at **half speed**, with violet rings breathing round his head, and the telepath is told how long is left. With water as well, a quarter speed. |
| Shelter (Invisibility's force field) or a carrier who can take it (Regeneration) | Gets him or his neighbours out without a suit. |
| A shield (Invisibility, Telekinesis, Matter Assembly, Cryokinesis or Sonic Resonance, from Power Level 10) | Doesn't stop him, but when he goes off your shield holds the blast off you **and off every villager within 6 blocks of you**: half of it gets through (a quarter from Power Level 15), never enough to kill, and the fallout can't reach them for ten seconds. Stand among the ones you couldn't get out. |
| Carrying him well away from the village | He still goes off, but where he is, not among his neighbours. Whoever carries him needs a suit, or Regeneration. |
| Dampening him (a Nullifier round, an Ability Dampener's field, or a Company Suppressor's quiet) | Switches his gift off, and the heat goes out of him at once. Whoever fired the round gets the credit. The round is no blow: it takes nothing off the countdown. |

**Each player is told what their own power can do.** The first time someone sees the meltdown or hears its call on
the radio, chat tells them once what their power can do for him (in aqua: "Hydrokinesis: soak him or stand him in
water...") and then what anyone can do (in gray: carry his neighbours to the green light, or water). A power with
nothing of its own for a meltdown is told so, and what anyone can do. Overloads and renegades teach the same way.

**Hurting him makes it worse.** Blows don't hurt him: each takes ten seconds off the countdown, at most once a second. Cold from a cryokinetic is not a blow and takes nothing off.
If he dies anyway (by `/kill`, for instance), he goes off at once.

**The end.**

- **Stopped:** he is an ordinary villager again, and the village thanks whoever stopped him and everyone near
  ([How a call ends](../emergency-band.md#how-a-call-ends)).
- **He goes off:** a nuclear blast where he stands, exactly the size of a radioactive player's Critical Mass (radius 24,
  not the awakening's 48): the flash and white-out, the boom heard far off, the ground shaking for 300 blocks, the
  mushroom cloud, and far-off players see the sky flash. **The crater is carved in one go**, the moment the shock wave
  reaches its edge, not layer by layer, and it is **twice the blast's reach: radius 48**, about 235,000 blocks of solid
  ground (measured at 136 ms, one tick). The safe point, 76 blocks off, stays outside it. He burns away in it. It breaks blocks only if `mobGriefing` is on. Players are
  told how many of his village got out (anyone of his village not seen dying, including those carried off into chunks
  that have since unloaded). If all of them did, the village was saved on its own; if not, it was hit.
- **Rewound:** a time traveller's Rewind (or a speedster's Overrun) that reaches back past the blast puts the whole
  crater back in under a second, and everyone it killed with it, him included: he is glowing again, with the countdown
  he had then. A second chance to stop him. What the village remembers of the blast stays, as Mastery and cooldowns do.

A meltdown is stored in the villager's own data, so it carries on through a server restart or an unloaded chunk. After
a restart its village isn't held loaded again until a player goes there, and its call resumes then.

## The blackout

Totality is the one fight a hero has without their power. Powers go silent only in the Overworld, under the black
sun: in the Nether, the End (its fight included), the past and other places away from the sun they keep working. While
the sun is gone:

- **The bells ring** in every village within 128 blocks of a player, and its people go inside; someone by each bell
  shouts "The sun's gone! Everyone inside!", and chat says: "Bells are ringing. Something is moving out in the dark: get
  under a roof, or stand together." The bells ring again before each wave.
- **Things climb out of the ground.** Ten seconds after the sun goes, and every thirty seconds after that, the ground
  cracks open 14 to 24 blocks from everyone **out under the sky**: a pool of ink spreads, slate shards lever up round its
  rim and violet light runs down the cracks for **two seconds**, then a zombie, husk, skeleton, spider or (now and then) a
  creeper pulls itself out and comes for them. Anyone with a roof over their head is left alone.

  | Difficulty | Each wave, for each player outside |
  | --- | --- |
  | Peaceful | nothing |
  | Easy | 1, one more every third wave |
  | Normal | 2, one more every third wave |
  | Hard | 3, one more every third wave |

  Never more than 8 within 48 blocks of anyone at once (counting cracks still opening), so friends who stand together
  share those 8 between them instead of each drawing their own. None while `doMobSpawning` is off.
- **Nothing undead burns.** With no sun, zombies and skeletons walk at noon, the dark's and the world's alike.
- **The Company comes in the dark.** A Hunted player near home can be raided at totality as at night, when their power
  is silent too. That raid ends when the light comes back ("The sun comes back round the moon. The agents pull back from
  the light and are gone.").
- **When the light comes back** (Departure, or the Eclipse stopped), the dead the dark brought catch fire and the rest sink
  back into the ground they came from. **Every power returns at once:** a diamond of light flares at the chest of
  everyone who has one, a ring of light runs out along the ground from them, and their stamina bar is full.

## How the Eclipse set a meltdown off

Rarely, an Eclipse also wakes a power in a villager. As it leaves, there is a 20% chance
(`villagerMeltdownChance`) that a villager near a player starts to glow 20 to 80 seconds after the sun returns. A
minute later he goes off like a radioactive player's Critical Mass, unless players stop him or get his village out.
His village calls for help on 101.10 FM. See [The emergency band](../emergency-band.md).
