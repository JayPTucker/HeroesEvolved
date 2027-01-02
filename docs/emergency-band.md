# The emergency band and village emergencies

Villages in trouble call for help, and the calls carry hundreds of blocks. Six kinds of trouble call:

- **A meltdown:** a villager whose gift is Induced Radioactivity, and who can't hold it (below).
- **An overload:** a villager whose gift woke too strong to hold, at the centre of their own storm: a wildfire, a
  supercell or a blizzard (see [Overloads](volume-one/overloads.md)).
- **A renegade:** a villager whose gift turned them evil; they become an illager and lay siege to their own village (see
  [Gifted mobs](gifted-mobs.md)).
- **A raid:** raiders at the village, for as long as the raid lasts.
- **A great meteor:** on a starfall night, one coming down on the village in eighty seconds (see [Starfall](volume-one/starfall.md)).
  Its flare is Helixite teal.
- **The Company:** agents walking someone with a gift out of the village (see [The Company notices](volume-one/company-notices.md)).
  Its flare is steel blue, and the call says which way they went.

## Required mods

The radio comes from two mods, and Heroes Evolved needs both on the client and the server:

| Mod | Mod ID | Version | Why |
| --- | --- | --- | --- |
| [Simple Voice Chat](https://www.curseforge.com/minecraft/mc-mods/simple-voice-chat) | `voicechat` | 1.21.1-2.6.0 or later | carries the radio's sound |
| [Simple Voice Radio](https://www.curseforge.com/minecraft/mc-mods/simple-voice-radio) (Simple Radio) | `simpleradio` | 1.21.1-4.6.7 or later | radios, transceivers, frequencies |
| Lexiconfig | `lexiconfig` | 1.4.x | Simple Radio needs it |

In development, Gradle fetches all three: `runClient` and the test server run with them loaded.

## Hearing a call

**You need a radio.** Without one you never see a call: no line in chat, no reminders and no flare, however close you
are (you can still see and hear what is happening in front of you). The line each kind of trouble puts in chat as it
starts ("A villager has started to glow...", "... has turned on their own village!", a storm's or a great meteor's
warning) reaches only those with a radio too. How it goes on and how it ends ("It's breaking!", "The village is
saved...") reaches those with a radio and anyone within 48 blocks of it, who can see it for themselves.
Any Simple Radio radio, walkie-talkie, transceiver or receiver counts, tuned or not, carried anywhere on you; so does
standing within 8 blocks of a radio tuned to 101.10 FM.

**Any radio.** Everyone with a radio within 1,536 blocks (`villages.distressRange`) of a village that starts calling:

- hears the cry itself in the dialogue box, under the village's name (*📻 Ashford: Help! Hollis the Ashen has turned
  on us! 7 of 9 still alive.*); the box sits over the HUD, so you keep moving, and shuts by itself;
- gets a line in chat with where it is: `📻 Distress call from Ashford.  Send help to X 412, Z -96.  (north-east, 412
  blocks). Follow the flare, or tune a radio to 101.10 FM.`, and hears a bell toll faintly from that direction;
- sees a **flare** over the village: a tall column of light, wide enough to pick out from hundreds of blocks, with a
  flare shell climbing it every two seconds and bursting into a ring at the top. Its colour says what the trouble is:
  amber for a meltdown, crimson for a renegade, violet for a raid, Sylar's brass for his clockwork or a hostage he
  holds ([the Ultimatum](volume-one/sylar.md#the-ultimatum)). It stays visible however far off it is (past about
  320 blocks it is drawn nearer the camera and smaller in proportion, so it covers the same part of the sky and the far
  plane never clips it), and thins out once you are in the village (an overload's flare is ember orange for a wildfire,
  slate green for a supercell and ice blue for a blizzard);
- is reminded every thirty seconds, above the hotbar, which way and how far it is, and its coordinates.

Players who ride into range, or pick up a radio, after a call started are told then.

**Silencing a call.** The call's chat line ends with **[Silence]** (or type `/radio silence`). Click it and that call
stops reminding you and stops its subtitles for you; its flare stays over the village, so you can still go. Simple
Radio plays one mix of the band on every radio, so the SOS itself goes off the air once everyone hearing the band has
silenced it (at once, when you play alone). The villages' chatter carries on.

**A radio tuned to 101.10 FM.** Tune any Simple Radio radio or transceiver to **101.10 FM** and keep it on you or nearby. You
hear every call in the same world, however far:

- **On the radio:** soft static that drifts in and out, with a quiet SOS tone keyed through it three times as the call
  opens, then once about every minute.
- **As a subtitle** above the hotbar every three seconds: what the village is saying, plus which way it is, how far
  and its coordinates, for example `101.10 FM  Mayday! … 3:42  (north-east, 212 blocks · X 212, Z 40)`.

Between calls the villages talk on 101.10 too: news, weather, favours, small talk ([The living radio](living-radio.md)).
The bunker's Records chest holds tuned walkie-talkies, one for every two players who wake there.

The call goes out from the village's bell, through Simple Radio's own transmitters. If Simple Radio can't be reached (a
version it doesn't understand, say), radio listeners fall back to subtitles within 96 blocks; the chat line, reminders
and flare still reach anyone carrying a radio.

## Time to get there

A village in trouble is **kept loaded** while the trouble lasts, however far the nearest player is (a region ticket round
the bell, `village/VillageTickets`), so it is still in trouble when help arrives:

- a meltdown counts down **four minutes** (`eclipse.villagerMeltdownFuseTicks`, 4800 ticks);
- a renegade takes one of its village every **45 seconds** (`villages.renegadeKillSeconds`), so a village of ten lasts
  several minutes;
- a raid lasts as long as raids do.

**A call from far off waits longer.** When trouble starts further than 128 blocks from the nearest player, its clock
gets a second more for every six blocks beyond that, up to **four more minutes**: a meltdown's or an overload's fuse, a
renegade's first victim and a great meteor's fall. Someone 500 blocks away gets about a minute more, someone 1,200 away about three; someone already
there gets nothing extra. Countdowns show the longer time. A great meteor's call says, in the villagers'
words, "I see something in the sky! It's coming right for us! Please, send help!", then where.

## How a call ends

Every trouble ends one of three ways, and the village remembers which ([Lasting consequences](lasting-consequences.md)):
**saved** (it came through), **hit** (it came through, but not whole) or **fallen** (nobody was left).

**The sky says how.** The moment it is over, its flare ends in the outcome's colour for everyone who could see it:

- **All clear** (saved): the column turns green and three green-white shells go up one after another, each bursting
  into a wide ring.
- **Some lost** (hit): the column turns amber, and one shell goes up.
- **Fallen:** no shells. The column sinks into the village from the top and goes to ash, with smoke rising where it
  stood.

Then it fades, over about seven seconds. A call that runs out without an ending (the renegade's fifteen minutes of
calls, say) simply goes out. Whoever is there or has a radio also gets a line in chat saying how it went.

**The village's thanks** are the same for every kind of trouble. Whoever ended it (stopped the meltdown, killed the
renegade, calmed the storm, broke or pushed the meteor, freed the Company's prisoner, killed the most raiders) gets a
full share; everyone else who was there gets a share too:

| How it ended | Whoever ended it | Everyone else there |
| --- | --- | --- |
| Saved, and someone ended it | 120 Mastery, Hero of the Village II for 40 minutes | 60 Mastery, Hero of the Village I for 40 minutes |
| Saved on its own (everyone got out) | | 30 Mastery, Hero of the Village I for 20 minutes |
| Hit, but someone ended it | 60 Mastery, Hero of the Village I for 20 minutes | 30 Mastery, Hero of the Village I for 20 minutes |
| Hit, and nobody ended it | | 15 Mastery |
| Fallen | nothing | nothing |

Mastery goes only to players with an awakened power. A great meteor pays its Mastery by each striker's share of the rock
instead ([Starfall](volume-one/starfall.md)); its village still gives Hero of the Village.

**Raids are remembered too.** When a raid ends, its village remembers it like any other trouble: won, it was saved
(the chat line says how many were lost); lost, it was hit; with nobody left, it has fallen (and lies in ruins). Whoever
killed the most raiders ended it. A village remembers one raid a day: a raid farm's next raids only say how they
ended, and earn nothing more than vanilla's own Hero of the Village.

## Guardians answer calls

A guardian (a villager whose gift woke good, an overload calmed, a renegade brought back, a prisoner freed from the
Company, refugees walked in) doesn't only guard their own village. When a village calls for help against something a
guardian can fight (a renegade's siege or a Company raid) and the call is still going after **half a minute**, up to
**two guardians of other villages within 256 blocks** set out for it, nearest first:

- **The band says who is coming:** "On the band: Wren, Elmwood's guardian, heard the call and is on the way to
  Ashford." They shout as they go.
- **The road.** While anyone can see them they walk. While nobody does they cover the road at 5 blocks a second (a flier
  or a speedster twice that, never under 20 seconds in all) and come in from the edge of the village, 28 blocks out, on
  the side they came from.
- **There,** they say so ("Wren came to help.") and stay by the trouble, fighting whatever their gift answers.
- **When the call ends,** however it ends, they go home.

A village's own guardian is already there and doesn't count, and nobody answers a trouble their gift can't fight (a
meltdown, an overload, a meteor). So every guardian a player makes keeps paying back: the next village in trouble
nearby has help on the way.

## Where they happen

Not only beside a player. Village incidents ([`VillageIncidents`](../src/main/java/com/jayptucker/heroesevolved/village/VillageIncidents.java))
look for a village up to 1,280 blocks from a player (`villages.villageIncidentRange`), with the same search `/locate` uses,
from a point a few hundred blocks off in a random direction so it isn't always the nearest. A village that has never
been visited is generated and loaded for it, and it stays loaded from the moment the trouble begins, a villager's gift
turning included, so a siege, meltdown, storm or meteor happens just the same in a village no player is near.

- **Every 30 minutes** (`villages.villageIncidentMinutes`) there is a 50% chance (`villages.villageIncidentChance`) that
  a gifted villager somewhere wakes. One time in four they turn on their village (`villages.giftedEvilChance`). In multiplayer the roll is made for each
  group of players (players within 256 blocks of one another, or linked through others), so friends together share one
  and players far apart each get their own, as often as someone playing alone.
- **As each Eclipse leaves,** up to three dormant gifts in villages near each group of players wake, and one more
  somewhere farther off for each group.
- **One trouble at a time.** A village already calling for help (for anything: a meltdown, a siege, a raid, an overload,
  a meteor, the Company) gets nothing more until it is over: an incident due there is skipped, a dormant gift there
  stays asleep, and the Company waits.
- **The Eclipse's meltdown** (20%, `eclipse.villagerMeltdownChance`) happens in a village found the same way.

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
  countdown runs out. Getting close needs a suit (see [Meltdowns, friction and the suits](protective-suits.md)).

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
  ([How a call ends](#how-a-call-ends)).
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

## Admin commands

- `/heroesevolved eclipse meltdown [seconds]` wakes a meltdown in the nearest grown villager within 64 blocks.
- `/heroesevolved village incident [awakening|renegade|guardian|meltdown|overload|meteor]` starts an incident in a village up
  to 1,280 blocks away; it begins once the village has loaded.
- `/heroesevolved village overload [wildfire|supercell|blizzard]` overloads the nearest grown villager within 64 blocks
  ([Overloads](volume-one/overloads.md)).
- `/heroesevolved village turn|guardian|wake` wakes the nearest grown villager's gift evil, good, or by the usual roll.
- `/heroesevolved village calm` ends every renegade's siege (the renegades stay).
- `/heroesevolved village memory` and `village forget`: what the nearest village remembers, and making it forget
- `/heroesevolved village home` and `village market [end]`: a home of your own now, and opening or packing up a market
  ([Villages that grow](village-growth.md))
- `/heroesevolved village project board|fill|next|rebuild`: the nearest village's notice board now, everything its project
  needs, or its next project ([Villages that grow](village-growth.md))
  ([Lasting consequences](lasting-consequences.md)).
