# The living radio

101.10 FM is not only for emergencies. Between calls for help, the villages talk on it: about the weather, prices,
lost animals, their gifted neighbours' work, favours they need, renegades seen on the road, the man in the dark suit
asking questions, and what you did for them. Carry a radio tuned to 101.10 and the world tells you what is going on in
it.

Code: `radio/BandChatter` (who speaks, what they say, how it sounds), `story/bunker/BunkerRadios` (the radios in the
bunker). Tests: `LivingRadioGameTests`.

## Radios in the bunker

The bunker's supply chest in Records (the one with bread and torches, by the signal receiver) holds walkie-talkies
already tuned to 101.10 FM: **one for every two players who wake in the bunker**, and one in singleplayer.

| Players who have woken | Radios |
| --- | --- |
| 1 or 2 | 1 |
| 3 or 4 | 2 |
| 5 or 6 | 3 |

A radio is added when the first sleeper wakes, and another each time a third, fifth, seventh... player does, so a server
that grows gets more. Players told where the bunker is instead of waking in it count too. If the chest has been broken
or is full, the radio is left on the floor where the chest stood. Without Simple Radio installed there are no radios.

## Hearing the villages

Anyone holding a radio tuned to 101.10 FM (or standing within 8 blocks of a radio block tuned to it) hears the
villages within 768 blocks (`villages.distressRange`) talk, about every fifteen minutes (anywhere from eleven to
nineteen):

- a line in chat: `📻 101.10 FM  Ashford: Storm's coming in from the west. Get the sheep in.  (X 412, Z -96)`. Every
  line ends with the coordinates of the place it is about: the village speaking, or where the thing it saw happened
  (another village's trouble, a renegade, a camp's floodlights, a dig);
- and on the radio itself, a burst of static and a distant voice saying it (a murmur, never words), kept well under
  the loudness of a distress call, so a call for help always stands out.

A server sets how often with `villages.radioChatterEveryMinutes` in the common config (15 by default; 0 keeps the
villages quiet between calls, which still come through).

Nobody without a radio hears the chatter, or sees a distress call ([Emergency band](emergency-band.md)). While
one is on the air, the other villages talk about it ("Anyone near Ashford? They need help over there!").

## What they talk about

The newest news first: something that happened in the last few days is more likely than small talk.

| Topic | For example |
| --- | --- |
| What happened to them | "Ashford here. Still sweeping up after the wildfire. Thanks again, Alex." |
| A village that fell | "Still nothing from Thornstead. Not since the renegade." |
| Renegades about | "Someone saw Hollis the Ashen by the river, north of Wilbrook. Keep away from him." |
| The Company | "A man in a suit was asking questions here this morning. Polite. Too polite." / "They took Ashford's smith. Nobody's saying where." / "Lights and gunfire out at Alex's place last night." |
| Gifted neighbours at work | "Hollis kept the forge going all night again." / "Courier's left Ashford for Wilbrook with the post." |
| Favours | "Hollis at Ashford is asking for eight coal. Pays in emeralds." (while the favour is open) |
| The weather and the sky | rain, thunder, nightfall, a starfall night, an Eclipse under way |
| Travellers and the road | "A caravan's on the road to Ashford." / "The caravan to Ashford never arrived. Renegades, they say." / "Ashford took in a family off the road. Nobody's saying who from." ([Travellers](travellers.md)) |
| Marks nobody explained | "Scorch marks out past Ashford again. Nobody saw who." ([Power traces](volume-one/power-traces.md)) |
| How the village is doing | "Ashford is gathering for a library. The list's up on the board by the bell." / "Ashford's a proper town now. Who'd have thought it." / "Market day in Ashford tomorrow. Bring your emeralds." / "Ashford needs help mending what was broken. The list's up on the board by the bell." / "Ashford's building a house for Alex. Someone's settling down." / "Ashford has rebuilt a home by the east road, bigger than it was." / "Ashford's got a new house up by the east road. Welcome the Hallorans." / "Times are hard in Thornstead." ([Villages that grow](village-growth.md)) |
| Who lives where | "Ashford has beds standing empty. Anyone on the road looking for a home, come by." / "Nobody's living in Thornstead these days. Good houses, going empty." / "Somebody ought to move into Thornstead." / "Somebody's living in Thornstead again. Lights in the windows for the first time since the renegade." / "A farmer is off down the road from Ashford to Wilbrook. They say Wilbrook could use the hands." / "Wilbrook has a new neighbour: Hale, off the road." ([How many live there](village-growth.md#how-many-live-there)) |
| Small talk | prices, lost animals, gossip, the harvest |

A village only talks about what it would know: its own news, its neighbours' within the radio's reach, and things that
happened where it could hear. Villages talk whether or not they are loaded (their news and history are saved), but they
only mention their gifted neighbours and favours while the village itself is loaded.
