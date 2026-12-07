# The Company notices

Use a big power where people can see it and word gets around. The Company keeps a file on everyone with a gift, and
the more of yours that ordinary people see, the closer it watches you: first a man in a dark suit asks questions where
you were, then it takes someone with a gift from a village near you, and in the end it comes to your door at night with
a Suppressor. Every one of them sends up a drone to watch. Keep your power out of sight and it loses interest.

Code: `company/CompanyAttention` (the meter, what raises it, what lowers it), `company/CompanyOps` (when the Company acts,
and whom its agents stop), `company/Investigation`, `company/Convoy`, `company/Raid`, `company/CompanyDrone` and
`company/CompanyGeometry` (the drones; drawn by `client/effects/setpiece/CompanyArt`). Tests: `CompanyNoticeGameTests`,
`CompanyDroneGameTests`. Photographs: `tools/company-preview.init.gradle`, `tools/company-drone-preview.init.gradle`.

## Attention

Each player has a Company attention from 0 to 100, shown as a ring under the ability keys once it is 5 or more:

| Attention | The Company | The ring |
| --- | --- | --- |
| 0 to 24 | Has no file on you, or has forgotten it | grey, "COMPANY" |
| 25 to 49 | **Noticed**: sends someone to ask questions where you were seen | steel blue, "NOTICED" |
| 50 to 79 | **Watched**: takes a gifted villager from a village near you | amber, "WATCHED" |
| 80 to 100 | **Hunted**: raids your home at night with a Suppressor | red, "HUNTED" |

While an operation is under way the ring says so ("ASKING", "CONVOY", "RAID", or "CHASE" while agents hunt refugees you
met on the road: [Travellers](travellers.md)). Crossing into each band, and falling
back below Noticed, gets one line in chat.

### What raises it

| What | Attention |
| --- | --- |
| A move costing 30 stamina or more, seen by a villager | an eighth of what it cost (Critical Mass 15, Tempest 9, Sunfall 8), and more for each further villager who saw it, up to twice that |
| Ending a village's trouble (a meltdown, a renegade, an overload, a great meteor, a convoy), as the one who ended it | +12 |
| Being there when it ended | +5 |
| A Company agent seeing you use a power | +10 |
| An investigator getting away with what he learnt | +10 (+5 if his drone was shot down: he has no photographs) |
| Killing an investigator | +20 |
| Freeing a convoy's prisoner | +10 (on top of ending the village's trouble) |

What your powers leave behind near a village is found later, even where nobody saw it: see [Power traces](power-traces.md).

**Seen** means a villager who is awake, within 32 blocks and has a clear line to you. Nothing counts if you are hidden
(Invisibility's cloak, or invisible), and nothing counts outside the overworld. Small moves (anything under 30 stamina),
held powers, flying and fighting-style blows never count: it is the big moves people talk about.

### What lowers it

- **Quiet days.** After a whole day in which nobody saw anything, it falls by 10 a day. Days are calendar days: a night
  slept through counts as the night it was.
- **A village that covers for you.** An investigator who asks questions in a village you have saved (one that thanks you
  as its hero) is told nothing: -8.
- **The Haitian's necklace.** Whoever wears it slips the Company's notice: their attention doesn't rise and no new
  operation is sent after them ([relics.md](relics.md)).
- **A mind wiped.** A telepath with a thread on the investigator (Focus 30 or more) takes the afternoon out of his head:
  he leaves with nothing, -10.
- **His notebook lifted.** Take the investigator's notebook without his seeing (below) and he leaves with empty
  pockets: -10.
- **The Company getting what it wanted.** A convoy that gets away: -15. Beating a raid sets it to 35; a raid you don't
  survive, to 50; one that runs until dawn, to 60.

## The investigator (Noticed)

A minute after a big move is seen in a village (or the next morning, if it is night), a man in a dark suit walks into
the village from its edge and makes for the spot where it happened. He has his gun on his hip and a notebook in his
hand. He questions three of the villagers who were there, one at a time (you see what he asks and what they answer over
their heads), makes notes at the spot, and walks away.

- He stops nobody and fights only if he is attacked (then he draws, as any agent does).
- One investigator to a village at a time: two players noticed in the same village don't bring two. He waits while the
  village has trouble of its own.
- If you are near, he speaks to you once: "Afternoon. Quite a mess. You wouldn't know anything about it?"
- **What he takes away depends on you.** He leaves with his notes (+10), with nothing if the village covers for you or a
  telepath wipes him, or not at all if you kill him (+20; agents who don't come back are noticed).
- If he sees you use a power while he's there, he has seen enough: +10, and he leaves at once. **His drone counts as
  his eyes:** a power used where it can see you ("Got you on camera. That'll do.") is the same as one he saw, and the
  drone stays on you as he goes.
- **His drone.** As he comes into the village he lets a drone go; it climbs over the roofs and circles 9 blocks above the
  spot where you were seen, photographing it. Shoot it down and he says "...That was Company property.": he leaves with
  only what the villagers told him (+5, not +10), and his file says "Photographs: none (drone lost)."
- **His notebook.** Use him (right-click) from behind him, or while he is stunned, held in stopped time or can't see
  you (Invisibility's cloak), and you lift his notebook: it is the Company's file on you, a written book in his hand
  ("Company File: <name>", by Agent <surname>): who you are, what was seen and where, what each villager told him, and
  what the Company means to do next. He goes on without noticing until he reaches for it to write; then he leaves
  patting his empty pockets (-10). To his face he keeps it ("I'll keep that, thank you."), and if you are the one he
  came for, he knows your face now: +10, and he leaves. Kill him instead and his notebook falls with him.

## The convoy (Watched)

On a morning when you are within 160 blocks of a village, the Company takes one of its people: a villager whose gift has
woken (a guardian), or one with a dormant gift, or (if there is neither) one whose gift nobody knew about but the Company
did. Three armed agents and a Suppressor walk them out of the village at a walk, the prisoner beside the Suppressor,
whose quiet keeps the prisoner's gift asleep. The village calls for help on the emergency band (101.10 FM, a
steel-blue flare) and says which way they went. The convoy walks slowly (about a block a second), so there is time to
get there: 160 blocks takes it nearly three minutes.

- **Approach with care.** Within 14 blocks the lead agent warns you once: "Company business. Keep walking." Come within
  6 blocks of the prisoner or an agent, use a power within 20 blocks, or hurt one of them, and all four turn on you.
- **Bring friends, meet more agents.** For each player past the first fighting it, the convoy calls one more agent up
  the road ("Backup's here."), up to six in all.
- **The Suppressor is the key.** Within 9 blocks of him no power answers, yours or the prisoner's. Pick him off from
  outside his quiet (a gun, a bow, a long-range power from 10 blocks or more), and the rest of the fight is yours.
- **Freed** when every agent is down: the prisoner thanks you, walks home as their village's guardian (a gift of Induced
  Radioactivity stays asleep: nobody good can hold it), and the village remembers it and thanks you as for any trouble
  it was saved from (Mastery and Hero of the Village; [How a call ends](emergency-band.md#how-a-call-ends)). The agents' gear is left at the prisoner's feet: taser cartridges, Dampener rounds and emeralds.
- **Gone** if the convoy walks its 160 blocks out: the prisoner is taken, and the village remembers that too. It walks
  the whole way whether or not anyone is near, so a player coming from far off has the full three minutes.
- If nobody is left to fight (everyone who alarmed it is dead, gone or 32 blocks off for ten seconds), the agents gather
  up and walk on.
- **Its drone.** The lead agent lets a drone go as they set out; it circles 14 blocks out and 11 up over the march. If
  it sees anyone coming ("Drone's got eyes on someone. Stay sharp."), it stays on them. The warning and the fight still
  come as above.
- **Catch it unawares.** Hit an agent before the convoy knows you are there (no warning given, and its drone has not
  seen you: come in from cover, under it while it looks the other way, after shooting it down, or unseen) and that agent
  is stunned for two and a half seconds: "They never saw you coming." The fight starts all the same.

### The taken come back

Nobody the Company takes is gone for good. A convoy that walks out with its prisoner, or a refugee the agents catch,
joins **the taken** (up to six at a time, oldest first). From the day after, **the next raid brings one of them**: they
walk in behind the agents, glowing, a crown of thorns on them and their gift turned on you (Rare or better, the same
power, the same name). The agents say so: "They brought someone. Wren of Elmwood, wearing the Company's crown."

- **Beat the raid** and they stand lost with nobody giving orders (ten seconds, dazed).
- **Reach them** as you would a renegade ([Bringing them back](gifted-mobs.md#a-renegades-siege)): crouch beside them
  while they are lost, held or faltering (a telepath from 16 blocks; a telepath, the same power or a Mimic twice as
  fast). They come back to themselves, go home to the village they were taken from as its guardian, and you are thanked
  as for a village saved (+10 attention: the Company notices).
- **Leave them** and they walk off with the agents, to come again with another raid.
- **Kill them** and they are gone for good: "Wren of Elmwood is gone. The Company won't be bringing them again."

## Where the taken are held

Someone the Company takes (a convoy's prisoner, a refugee or a fugitive caught, a fugitive handed over) is held for a day
in a **holding camp** out in the wild, 96 to 160 blocks from where they were taken, on fairly level dry ground, about ten
seconds after. Up to two camps stand at once.

- **The camp:** a Company field site 27 blocks square behind a fence of iron bars on dark posts, with a 5-wide gate on
  the south between two warning signs and a floodlight mast on each corner. Inside, on gravel roads: three barred pens
  under a dark roof (the prisoner is in the middle one, its gate on the south side), two white canvas tents (the guards'
  and processing), the field office (a grey prefab with a radio mast and a generator), two drone pads, a watchtower by
  the gate and two black vans. The ground is levelled under it and eased into the land round it. Every block is put
  back as it was when it packs up, even across a restart, and none of it drops anything if you break it.
- **Its people:** two guards walking the corners, a Suppressor beside the cell (no power answers within 9 blocks of him,
  the prisoner's included), and two drones: circling by day, sweeping with their searchlights at night.
- **Finding it:** whoever saw them taken, and anyone with a radio, hears where it is (a whisper on the band: "They didn't
  take Wren far. A camp, 130 blocks north-east of Elmwood (120 blocks east of you). Floodlights."), villages talk about it on the band, and at night four beams
  sweep the sky above it.
- **Unseen:** a guard sees only what is in front of him (70 degrees either side of where he looks), 20 blocks by day or
  under the floodlights, 10 out in the dark, and half as far if you crouch; walls hide you. A drone sees what its light
  finds. Seen inside (within 16 blocks of the middle), the camp is **alarmed**: every agent comes for you, and the Company
  remembers who broke in (+10 attention).
- **Getting them out:** open the cell's gate (or break a bar) and they follow you. Get them 6 blocks past the fence and
  they are free: they walk home to their village as its guardian, and the village thanks you as for any trouble it was
  saved from. Out unseen, nobody files a thing ("Nobody saw a thing.").
- **Too late:** a day after it was pitched the camp packs up and the prisoner goes with it: still the Company's, they come
  again with a raid ([The taken come back](#the-taken-come-back)).
- A prisoner who dies in the camp is gone for good, and the camp packs up. A camp an operator calls off leaves its
  prisoner one of the taken.

## The salvage race

A great meteor that comes down in the wild on dry ground (not in a village and not in the sea) draws a **Company recovery
team** a minute after it lands: three agents and two drones come over the rise from about 40 blocks off, and a bar shows
everyone near how the dig is going.

1. **Coming** (up to 25 seconds) and **digging** (45 seconds): one agent digs the Helixite out of the crater (meteorite
   within 6 blocks and 10 deep, and pieces on the ground near it) while the others stand round it. Anyone within 10
   blocks of the crater is in their way, and they fight.
2. **Searching:** if the meteorite was already gone when they got there, they search for thirty seconds and go for anyone
   within 24 blocks they see carrying Helixite.
3. **Leaving:** the digger carries the haul away in his arms while the others cover him; he doesn't fight. Put him down
   and he drops everything he carried. 45 seconds later he is gone.

Ten seconds after they arrive, the band gives it away: "Something came down out past the hills, and now there are men
in suits heading for it."

| Outcome | |
| --- | --- |
| You took it first | They find nothing; whoever they see carrying it is chased |
| Every agent down | The crater, and anything they dug, is yours (+8 attention for each fighter) |
| The carrier ambushed | He drops the haul |
| They got away | The Company has the meteorite: its next home raid brings one more agent, his gun glowing with Helixite (it can stock two) |

With nobody within 160 blocks when they arrive, they take it unseen. Walking off with the rock under their eyes is +6
attention.

## The raid (Hunted)

The first night you spend within 64 blocks of where you sleep (your bed or respawn point; where you stand, if you have
none), the Company comes. **An Eclipse's totality counts as night**: with every power silent, they can come at noon
([The blackout](eclipse.md#the-blackout)). Thirty seconds before, a radio crackles somewhere out in the dark, and a calm voice says: "All teams,
the house is lit. Suppressor goes in first." Then a Suppressor and three armed agents (one more for each other player
there, up to five)
come out of the dark 36 blocks away and close in. The Suppressor makes for you; his quiet goes with him.

| How it ends | Attention |
| --- | --- |
| Every agent down: "Out in the dark, an engine starts and drives away." The Suppressor's Dampener Gun is left behind | set to 35 |
| You go down: they check you're out, and pull back into the dark | set to 50 |
| Dawn (or the sun back, after a raid that came at totality): they pull back | set to 60 |
| You leave (more than 160 blocks from home): they call it off for tonight | unchanged |

**Searchlights.** Fifteen seconds before they come (or as they come, if it starts at once), two drones lift over the
trees from the side the team comes from and sweep their searchlights over the ground round the house, 12 blocks up, in
loops that never run the same way twice. At night a drone sees only what its light's pool finds (3.2 blocks round, and
anyone within 5 blocks of it): keep out of the pools, or under a roof. Held in a pool for just over half a second, or
using a power where a drone can see you, and you are **marked**: the pool runs red and stays on you, you glow for ten
seconds, a radio says "Eyes on one. Moving.", every agent turns on you, and if they hadn't come yet, they come now. A
light that loses you for two and a half seconds goes back to sweeping. Shoot the drones down and the dark is yours
again ("The last searchlight goes out, spinning down into the dark.").

**Lying down brings it.** A Hunted player who goes to bed (when the raid is due) doesn't sleep: "As you lie down, you hear
it: someone outside, moving quietly," and the raid begins, so sleeping through the night never skips it. Nobody sleeps
while a raid is on nearby.

**A shared home has one raid.** Friends whose homes are within 96 blocks of each other share their raid: only one comes
at a time, every player there fights it, and beating it (or holding out to dawn) leaves everyone there who was Hunted at
the same attention as the one it came for.

## Drones

Every operation sends up drones (`company/CompanyDrone`): a flat grey quadcopter with four spinning rotors, a lens under
its nose and a red lamp that blinks once a second, and holds steady once it has someone. You hear it before you see
it: a high hum out to 40 blocks.

| | |
| --- | --- |
| **What it sees** | By day, anyone within 28 blocks in a clear line from it. At night (a raid), only what its searchlight's pool finds and anyone right under it. Never anyone hidden (Invisibility's cloak, invisible), creative or spectating, or under a roof. |
| **Health** | 10. It flies out of reach, 6 or more blocks over the roofs. |
| **Bringing it down** | Every blow, shot and arrow that reaches it counts in full (it is fragile, not armoured). Aimed powers tear it down: a strong one takes it down at once, a good one takes 60% of its health. Telepathy alone has nothing to grip it with. |
| **Shot down** | Its rotors stop and it tumbles out of the sky trailing smoke and sparks, then breaks up where it lands: iron nuggets, redstone and sometimes a copper ingot. |
| **When the operation ends** | Its drones fly off and are gone in four seconds. Drones are never saved. |

## Rules

- One operation at a time for each player, and at least a day between one and the next (half a day after an
  investigation).
- An operation is not saved: one under way when the server stops is called off, and its agents are gone when the world
  loads. The attention itself is saved.
- **However far away you are, an operation plays out.** It keeps its place loaded while it runs: the investigator's
  village, the convoy's village and the road under it as it walks, the raid's home. One that would begin somewhere not
  loaded waits a few seconds while it loads, then begins. If an agent or a prisoner is lost with an unloaded chunk all the
  same, the operation is called off with no outcome: nobody is freed, taken or rewarded.
- Agents on an errand are ordinary Company agents ([company-agents.md](company-agents.md)): present-day guards carry a
  Glock and a taser, and the Suppressor's field reaches 9 blocks through walls. Out on an errand they keep track of
  whoever they are after from 32 blocks.
- A Suppressor's quiet switches off gifted mobs' powers too, not only players': a guardian or a renegade near one has
  only its hands.
- Creative and spectating players are never noticed.

## Admin

- `/heroesevolved company attention [player]` says a player's attention, band and what the Company is doing about it.
- `/heroesevolved company attention <player> <value>` sets it.
- `/heroesevolved company investigate|convoy|raid [player]` starts that operation now, near that player.
- `/heroesevolved company salvage` brings a recovery team now: to the crater of a team on its way within 256 blocks (no
  wait), or else to the ground ten blocks in front of you. `company salvage hurry` moves every team to its next step.
- `/heroesevolved company camp` pitches a holding camp twenty blocks in front of you for the first person the Company
  took who isn't held yet. `company camp hurry` makes every camp strike in ten seconds.
- `/heroesevolved company calm` calls every operation off, camps and recovery teams included; their drones fly home.
- The admin console's Company row shows how many operations are running and how many drones are up, and has
  **Salvage team** and **Holding camp** buttons doing the same as the commands.

Config (`company` in the common config): `notices` turns it all off; `attentionScale` multiplies every gain.
