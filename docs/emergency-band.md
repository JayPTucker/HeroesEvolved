# The emergency band and village emergencies

Villages and towns in trouble call for help, and the calls carry hundreds of blocks. Two kinds of trouble call:

- **A renegade:** a villager whose gift turned them evil; they become an illager and lay siege to their own village (see
  [Gifted mobs](gifted-mobs.md)). In the new world this is off until an admin [switches it on](admin-menu.md#switching-events-on-and-off).
- **A raid:** raiders at the village, for as long as the raid lasts.

[Volume One](volume-one/README.md) had four more (meltdowns, overload storms, great meteors and the Company). They are out of the mod.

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
starts ("... has turned on their own village!") reaches only those with a radio too. How it goes on and how it ends ("The village is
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
  crimson for a renegade, violet for a raid. It stays visible however far off it is (past about
  320 blocks it is drawn nearer the camera and smaller in proportion, so it covers the same part of the sky and the far
  plane never clips it), and thins out once you are in the village;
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

The call goes out from the village's bell, through Simple Radio's own transmitters. If Simple Radio can't be reached (a
version it doesn't understand, say), radio listeners fall back to subtitles within 96 blocks; the chat line, reminders
and flare still reach anyone carrying a radio.

## Time to get there

A village in trouble is **kept loaded** while the trouble lasts, however far the nearest player is (a region ticket round
the bell, `village/VillageTickets`), so it is still in trouble when help arrives:

- a renegade takes one of its village every **45 seconds** (`villages.renegadeKillSeconds`), so a village of ten lasts
  several minutes;
- a raid lasts as long as raids do.

**A call from far off waits longer.** When a renegade turns further than 128 blocks from the nearest player, their first victim
gets a second more for every six blocks beyond that, up to **four more minutes**. Someone 500 blocks away gets about a minute more,
someone 1,200 away about three; someone already there gets nothing extra.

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

**The village's thanks** are the same for every kind of trouble. Whoever ended it (killed the renegade, or the most raiders) gets a full share; everyone else who was there gets a share too:

| How it ended | Whoever ended it | Everyone else there |
| --- | --- | --- |
| Saved, and someone ended it | 120 Mastery, Hero of the Village II for 40 minutes | 60 Mastery, Hero of the Village I for 40 minutes |
| Saved on its own (everyone got out) | | 30 Mastery, Hero of the Village I for 20 minutes |
| Hit, but someone ended it | 60 Mastery, Hero of the Village I for 20 minutes | 30 Mastery, Hero of the Village I for 20 minutes |
| Hit, and nobody ended it | | 15 Mastery |
| Fallen | nothing | nothing |

Mastery goes only to players with an awakened power.

**Raids are remembered too.** When a raid ends, its village remembers it like any other trouble: won, it was saved
(the chat line says how many were lost); lost, it was hit; with nobody left, it has fallen (and lies in ruins). Whoever
killed the most raiders ended it. A village remembers one raid a day: a raid farm's next raids only say how they
ended, and earn nothing more than vanilla's own Hero of the Village.

## Guardians answer calls

A guardian (a villager whose gift woke good, a renegade brought back, refugees walked in) doesn't only guard their own
village. When a village calls for help against a renegade's siege and the call is still going after **half a minute**, up to
**two guardians of other villages within 256 blocks** set out for it, nearest first:

- **The band says who is coming:** "On the band: Wren, Elmwood's guardian, heard the call and is on the way to
  Ashford." They shout as they go.
- **The road.** While anyone can see them they walk. While nobody does they cover the road at 5 blocks a second (a flier
  or a speedster twice that, never under 20 seconds in all) and come in from the edge of the village, 28 blocks out, on
  the side they came from.
- **There,** they say so ("Wren came to help.") and stay by the trouble, fighting whatever their gift answers.
- **When the call ends,** however it ends, they go home.

A village's own guardian is already there and doesn't count. So every guardian a player makes keeps paying back: the next village in trouble
nearby has help on the way.

## Where they happen

With **Awakenings** switched on, not only beside a player. Village incidents ([`VillageIncidents`](../src/main/java/com/jayptucker/heroesevolved/village/VillageIncidents.java))
look for a village up to 1,280 blocks from a player (`villages.villageIncidentRange`), with the same search `/locate` uses,
from a point a few hundred blocks off in a random direction so it isn't always the nearest. A village that has never
been visited is generated and loaded for it, and it stays loaded from the moment the trouble begins, a villager's gift
turning included, so a siege happens just the same in a village no player is near.

- **Every 30 minutes** (`villages.villageIncidentMinutes`) there is a 50% chance (`villages.villageIncidentChance`) that
  a gifted villager somewhere wakes. One time in four they turn on their village (`villages.giftedEvilChance`). In multiplayer the roll is made for each
  group of players (players within 256 blocks of one another, or linked through others), so friends together share one
  and players far apart each get their own, as often as someone playing alone.
- **One trouble at a time.** A village already calling for help gets nothing more until it is over: an incident due there is
  skipped, and a dormant gift there stays asleep.

## Admin commands

- `/heroesevolved village incident [awakening|renegade|guardian]` starts an incident in a village up
  to 1,280 blocks away; it begins once the village has loaded.
- `/heroesevolved village turn|guardian|wake` wakes the nearest grown villager's gift evil, good, or by the usual roll.
- `/heroesevolved village calm` ends every renegade's siege (the renegades stay).
- `/heroesevolved village memory` and `village forget`: what the nearest village remembers, and making it forget
  ([Lasting consequences](lasting-consequences.md)).
- `/heroesevolved village home` and `village market [end]`: a home of your own now, and opening or packing up a market
  ([Villages that grow](village-growth.md))
- `/heroesevolved village project board|fill|next|rebuild`: the nearest village's notice board now, everything its project
  needs, or its next project ([Villages that grow](village-growth.md)).
