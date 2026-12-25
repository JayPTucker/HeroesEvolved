# Sylar: the watcher, the duel and the Collection

Character sources: [Gabriel Gray](https://heroes.fandom.com/wiki/Gabriel_Gray),
[Intuitive Aptitude](https://heroes.fandom.com/wiki/Intuitive_Aptitude) and
[Telekinesis](https://heroes.fandom.com/wiki/Telekinesis). This adapts the series' antagonist: a watchmaker who sees how
things work, takes powers apart to learn them, and keeps what he takes. His hall, his cases, his lines, the fights and
every number here are our own.

**What he wants from you:** to see how your power works, and to keep it.

**Where you fight him for real: the End.** He is the finale of [The Living Seal](the-living-seal.md): he was the Ender
Dragon all along. He killed the real one long ago, on its island, and has worn its shape ever since; when it falls, it
laughs and changes back into him (nothing hints at it before). Before that he
never takes you anywhere you can't get your things back from. He watches you, now and then, and once he has seen enough
he wants one look at your power up close, on open ground, where nobody dies. His Collection is the re-fight, opened
once he has been beaten at the End.

**The one idea every attack speaks in: he sees how it works.** Every move is drawn first as a watchmaker's schematic in
brass: parts float apart and slide together, and the move lands as the last part seats. What you see is exactly when and
where it lands.

**No gun gets past his hand.** In every fight of his (the duel, his Collection, the frozen city, the End) Sylar stops
bullets, a Nullifier's and a Longshot's dampener rounds too, from any distance and however many come at once. Outside the
End he takes each one in a telekinetic grip just before it reaches him: it hangs for a little over half a second, then
flies back at whoever fired it (past 32 at once he knocks the rest out of the air). In the End he claws them aside, or
catches a handful and sends them all back ([the-living-seal.md](the-living-seal.md)). The first time he stops one of
yours in a fight you are told: *He stops every bullet. Use your power, or a blade.*

| When a bullet does reach him | |
| --- | --- |
| The duel, the frozen city | Never by an opening: not even with his guard broken |
| The Collection | While he reels, or lies beaten before Claire's gift draws him back up |
| The End | While he reels, is on his knees with his guard broken, is falling out of the air, or is laughing over a suit he drained |
| Any of them | Inside an Ability Dampener's **field** or the quiet round the Haitian's necklace, or while a **power** has silenced him (Power Absorption, Power Amplification's Burnout) |

A dampener round that lands in one of those openings still switches his gifts off for its 8 seconds, but never this: he
stops the next one, so rounds can't be chained. Losing his grip (a stagger, a field) lets go of the rounds he is holding,
and they carry on the way they were going. Powers, blades, arrows, thrown things and explosions all still hurt him.

## How you meet him: the prisoner and the list

For a hundred and three years the Company has kept him in Level 5, under the bunker. That is how he is still alive.

**He wakes.** The first time anyone's awakened power reaches Power Level 4 (`sylar.noticePowerLevel`), they hear it:
*Somewhere under your feet, something has started to tick.* A hatch is now set in the floor of Cell 3 in the bunker's
containment block, Gray's old cell. (A world with no Sublevel 4 bunker gets the hatch in the ground beside world spawn,
and its coordinates.) Everyone else whose power gets that far later hears the same, and goes on his list.

**Level 5.** Use the hatch to take the lift down. Level 5 is its own place (`heroesevolved:level_five`), built once from
the `level_five` blueprint: a long corridor of empty cells (bars missing where something got out, a cracked stasis pod,
a skull), and at the far end his cell, behind nine panes of glass in a blackstone frame. The lift's button takes you
back up to the hatch. Nothing down here can be broken or built on, except in creative.

**The prisoner.** He stands in his cell, polite and helpful, and nothing hurts him through the glass. Stand near it and
he talks, a line every seven seconds while you stay:

| Visit | What he says |
| --- | --- |
| First | Who he is (Gabriel Gray, who fixed watches), and **something true about your power**: a real tip from its own page, such as Quake's "crouch between quakes" or Vibe's free aborted breach. Every power has one; no power gets "nothing in you yet" |
| Later | A line of small talk, then the lever: two keys, the sign says, and the keys rusted away long ago |
| Second to fourth | **What he wants, said plainly**, one piece a visit: to be more than the ordinary man his mother wanted him to be; the hunger (when he understands how something works, he has to have it, and every gift up there is a movement he hasn't opened yet); and his name, taken from a watch face |
| Any | Each name crossed out since you last heard him, with its power, and what it means |

**The list.** On the wall by his cell, glowing, the Company's watch list of evolved persons:

| Down the left, then the right | How it is written |
| --- | --- |
| Nine old names (R. Calder ... T. Sprague, C. Bennet) | Crossed out in faded ink: their powers stand in his cases. Claire Bennet's and Ted Sprague's stand uncrossed in a world that kept them from him in the past |
| Three living names, in a careful hand | Gifted people in real villages nearby (a villager there takes the name, and a dormant gift, the first time someone comes near). Crossed out in fresh red ink as he takes them |
| The players he has listed | In yellow, at the bottom |
| Gabriel Gray | Crossed out last, once he is beaten |

The journal's Sylar page shows the same list, with each living name's power and roughly where their village is, and a
**Watched** section: how often you have seen him, caught him, been read by him, and how your duel went.

**His cell opens.** Three nights after he wakes (`sylar.daysInCell`), his glass breaks by itself, never while someone is
down there with him. Or let him out sooner: the release lever in the guard post opposite his cell is stiff with rust,
so pull it twice. His glass falls out of its frame, he thanks you, and folds away. Nobody is taken anywhere.

## Watched: the sightings

Out of his cell, he watches the people on his list. **Not often:** three to five Minecraft days apart for each player
(`sylar.minDaysBetweenSightings`, `maxDaysBetweenSightings`), one sighting at a time on the whole server, and only when
the moment is quiet: in the Overworld, awake, not fighting (ten calm seconds), not in a conversation, a scene, the
Last Day or the bunker. Nobody sees him before their power reaches Power Level 4.

Every sighting is **Spotted** or **Studied**:

- **Spotted.** Catch him at it and he says a word and folds away. Look straight at him long enough (about three
  quarters of a second from far off, a third of a second through a spyglass, half a second up close), walk up to him,
  touch him, strike him (it never hurts him), move him with telekinesis, hit him with a Dampener round, or read him with
  a mind power (a telepath's read, Read the Vibe). Each catch is counted, and it counts at the End. (A friend's face is
  caught differently: see below.)
- **Studied.** Let it run its course and he has learned how you fight: a look across the distance, a line, and later a
  page number, and **what he has learned about your power**. The first time, how it works as a watchmaker sees it
  (*Your fire doesn't start in your hands. It starts under the breastbone and runs down your arms like a fuse*); from
  then on, what he wants with it. Every power has its pair of lines, and so does having none yet. He keeps a page of
  your power for the End.

Nothing in a sighting can kill you, and nothing he moves stays moved.

| Act | Power Level | Kind | What happens |
| --- | --- | --- | --- |
| 1 | 4 | **The watcher** | A still figure 40 to 64 blocks off on open ground at dusk or night, a glint of brass at his eye. Halfway, he is suddenly nearer |
| 1 | 4 | **The animal** | An animal that suits the place (a wolf in the taiga, a fox in woods and snow, a rabbit in sand, else a cat or a sheep) follows you at a distance. Your own tamed wolves and cats growl or hiss at it. Stare it down from four blocks |
| 1 | 4 | **The calling card** | The last tool you wore out, mended, left on your bed (or in your pocket): "Mended. It was wearing badly on one side." With no worn tool, a pocket watch from Gray & Sons |
| 2 | 7 | **Whispers** | Whispers from Sylar, in the dialogue box with nobody in its frame, about what you have done since he last looked (what you killed, how far you walked, how long since you slept, where your bed is, your power and its level), then *Turn around.* He is ten blocks behind you |
| 2 | 7 | **A friend** | Someone allied to you (else anyone online) walks up to you from 24 to 36 blocks off, in their real skin, armour and held items, walking, crouching and swinging as a player does, and chats like them: asks for something you carry, wants to go mining, or just talks (below). Coming close gives nothing away |
| 2 | 7 | **The haunting** | Indoors or near your bed: a chest lid, a door, what's on the floor and what's in your hand move by themselves. Everything goes back when it ends |
| 3 | 10 | **Stopped time** | Everything stops; he walks up from fourteen blocks behind to five and studies you. A Space-Time holder isn't stopped and sees him coming |
| 3 | 10 | **The flyover** | At night he flies over and hovers eighteen blocks off, looking down |
| 3 | 10 | **The creeper** | He holds a creeper in a telekinetic grip, swelling and easing. Catch him and he sets it down, gently; kill it in his grip and that counts too. Left alone, it goes off on a telegraphed ring that breaks no blocks |
| 3 | 10 | **The Ultimatum** | He folds in a few steps away, names a village by its coordinates and what he did there, says how long you have, and folds away. A clock counts down (below) |

Afterwards, within three days and 96 blocks of where it happened, the first villager you stand near tells you about the
man in the dark coat who was asking after you, and which way he went.

## A friend, up close

He wears a friend's face (an ally first, else anyone online) and comes to you as they would. His chat is theirs: lower
case, quick, the odd typo and *waasssuppp*, and he calls you what a friend would, never your whole username: *888noah888*
is *noah*, *EgglessEggsalad* is *egg*, *Christopher_99* is *chris*, *TheRealJohn* is *john* (`story/sylar/Nicknames`).
He does one of three things:

| What he does | What happens |
| --- | --- |
| **Asks for something** | Something you carry: *hey do you have any spare gold??*, iron, a diamond, an emerald, coal, torches, arrows, or food. Throw it at his feet and he takes it and thanks you. **It is gone for good**, and handing it over counts as letting him study you. After you next sleep, a note in his careful hand is in your pocket: *Thank you for the gold ingots. You'd have given me more, if I'd asked.* He asks twice, then lets it go |
| **Goes mining with you** | Where there is stone round you (and mobs may grief): *can we go mine?* He mines as a player does: steps up to the stone, swings, the crack spreads, and it takes as long as a player with that pickaxe would take (the friend's own best pickaxe if they are online, else iron). **Only natural stone and ore**: never anything a player or a village built, never next to water or lava, never a chest. The holes stay, and he pockets what he digs. Behind a wall he names the ore he finds |
| **Just talks** | Small talk, the way that friend would type it |

Somewhere in it, once, he says one thing too carefully: a whole, punctuated sentence a friend would never type.

**How he is caught as a friend:** the real friend coming within 24 blocks of you, a blow, a read, a Dampener round, or
**saying his name in chat** (*sylar* or *gabriel*): *Say it again. I like how it sounds when you're scared.* Walking up
to him is not enough; he came to you.

**Over the radio.** If you carry a Simple Radio set tuned to a frequency (a radio, a receiver, a transceiver or a
walkie-talkie), his first words come over it: *📻 88.50 FM <friend> yo u there?* It is a real broadcast on that
frequency, so anyone nearby tuned to it hears it too, and in the friend's own voice if both the server and the friend
allowed it (see "The voice").

## The Ultimatum

From the third act, he may come right up to you (Trello #241). He names a village **160 to 1,100 blocks off** by its
coordinates (one on his list first, if any is in reach) and what he did there, then folds away. A bar counts down for
you and anyone who was with you, and for everyone in that village.

**The time is always enough to walk there:** the walk at 4.3 blocks a second, a third again for the ground, and 45
seconds more, at least a minute and a half and at most six minutes.

| What he says | What is there |
| --- | --- |
| *I left something ticking in the village at X, Z* | **His clockwork** (two in five): a brass drum on three feet, ticking, set down a few steps from the bell. It glows for anyone within 32 blocks. The village calls on the emergency band, and its flare is his brass |
| *I've put a collar of mine round the neck of their librarian* | **A hostage** (two in five): one of the village, pinned where they stand with the same works at their throat. The village calls on the band |
| Either | **Nothing** (one in five): **the lie**. He wanted you looking the other way. Nobody in that village calls for help |

**Stopping his clockwork** (or the collar):

| Answer | What it does |
| --- | --- |
| Hold use on it (or on whoever wears it) | Three seconds of it takes it apart; let go and it winds back. A gold arc closes round its dial as you work |
| Carry it (sneak and use) | It keeps ticking in your arms. If it goes off more than 20 blocks from the bell, the village is spared |
| Water | Dropped in water or soaked (Hydrokinesis), its works seize for good |
| A shock | Lightning, or any hit from an electrokinetic: stopped for good |
| An Ability Dampener | Switched off for good |
| Held still | Frozen solid, stopped in time, gripped telekinetically, shackled or pinned by Geokinesis, shut in a bubble, held by a shapeshifter's grab: it stops ticking while it lasts. Slowed time slows it |
| Fire or a blast | **Sets it off at once** |
| Any other blow | Jolts its hand five seconds forward |

In its last ten seconds it ticks faster, a red sector closes on its dial and a ring on the ground shows how far the
blast reaches (7 blocks) as the time runs out. A Sonic Resonance user hears it ticking from 48 blocks away; everyone
else from 16. A telepath who hears him say it knows at once whether it's true. The first time you hear of it, you are
told what your own power can do about it.

**How it ends:**

| Ending | What happens |
| --- | --- |
| Stopped in time | The village thanks whoever did it (Mastery, Hero of the Village, standing), and it counts as catching him |
| Clockwork goes off in the village | It **really breaks** a ragged ball of the village three blocks across (only where mobGriefing allows, never a block a player placed, never the bell or a chest), and hurts whoever stands within 7 blocks (a shield-maker's shield covers those it covers). The village rebuilds what broke over the next two days, and remembers |
| Clockwork goes off clear of the village | Nobody is hurt; it counts as saving them |
| Hostage, out of time | He comes back for them: a fold, and they are gone |
| The lie | You find out when you get within 48 blocks of the village (or when the clock runs out): *Nothing was ever ticking.* While you ran, another name on his list was crossed out |

Only one Ultimatum runs at a time on the whole server. It never starts with no village in reach. A server restart, or
switching him off, calls it off with nothing done to the village. Dying doesn't: the clock runs on, and you still see
it when you respawn.

**Each sighting costs a name.** At the next nightfall after a sighting, the first living name on the list nobody is
guarding is crossed out, and that villager is emptied: their gift is gone, their name turns grey, and they tell you a
man came to fix their clock. **Stand within 24 blocks of a listed villager when the night turns** and he passes them by
(you hear something tick in the dark and move away); he takes the next unguarded name instead. A night slept through
still counts.

## The duel on open ground

After eight sightings (`sylar.sightingsBeforeDuel`) and once your power reaches Power Level 12 (`sylar.duelPowerLevel`),
the next time he comes he wears a friend's face and asks you to follow him: *come with me, there's something you need to
see*. Follow him to open ground nearby (80 to 150 blocks away, else 40 to 80, flat, dry and not built on), or walk away.
Anyone within 16 blocks of you comes too.

He talks first, face to face, in the dialogue box (you land a few steps in front of him): how often you saw him, how
often you caught him, how many pages he read. Walking off ends the talk and starts the fight. Then a
**ring of light 24 blocks across** marks the ground. **Stay in it:** step out and a line from his hand reaches for you,
and he pulls you back. Anyone who walks into the ring joins.

He fights with **telekinesis** (his real moves, from the gifted mobs' telekinesis: every area hit is marked on the
ground first, and the mark never moves). At three quarters of his health he rises into the air, his moves get bigger,
and two copies of him appear: hit a copy and it pops; a mind reader sees which one is him.

| Rule | Value |
| --- | --- |
| His health | 200 for one fighter at the Power Level he duels at (12 unless the server changes it), sized to who came: each fighter counts by their power and Power Level, as for every boss (a little more or less for each Level above or below, half with no power), from 70% to three times |
| Caps | The same per-hit and per-second caps as in his hall; anything but a player does at most 3 a blow |
| He yields | At half his health: *Not yet. Not here.* He folds away |
| Time | Six minutes, then *Time's up*, everyone goes home, and he comes again in two days |

**Nobody dies.** A blow that would kill you knocks you down instead: you lie on your back in the dark three seconds while he looks,
then wake where he took you from, with everything you carried, weak and slow for a minute. Everyone down and he has
won: he comes back for another look in two days (`sylar.rematchDays`). A restart or a logout mid-duel sends you home too.

**Win it** and each fighter gets a Brass Movement, and the first time, **Sylar's Watch**. He stops watching you. A duel
win is not a Collection win: the Repair Ticket still waits for the End. The **first duel won in the world** also leaves
**Hiro Nakamura's sword** point down in the ground as he yields: there is only one, and it goes to the first of the fighters
([relics.md](relics.md)).

Someone wearing the Haitian's necklace is hidden from him: no sighting comes for them while it is on.

## Too fast

Once in each player's life, **after their Power Level first passes 6** (`sylar.drainToLevel`), Sylar comes to take it
back. Not at once: passing the Level sets a time **one to two and a half hours of active play** later
(`drainMinMinutes`, `drainMaxMinutes`; time away from the keys doesn't count), and from then on he waits until they are
**at home** (within 24 blocks of their bed or respawn point; anywhere, if they have none, or once he has waited another
hour of their play), **alone**, with nobody else within 64 blocks (`drainAloneBlocks`), and quiet (in the Overworld,
not fighting, not in a scene, conversation or Company visit, on their feet). So a player who reached 7 may well be 8 by
the time he finds them. If their power is taken or wiped before he comes (the Asylum's light, the Shanti strain, an
operator's reset), that time is forgotten, and a new one is set when they next pass the Level.

1. **A Company agent comes to the door.** He walks up from down the road, notebook in hand. If they're indoors he
   knocks (*three knocks at your door*), calls through it, and after the third round lets himself in. Outdoors, he walks
   straight up to them. Someone else turning up before they're face to face sends him away; he comes back another day.
2. **The agent talks**, face to face in the dialogue box, as Agent So-and-so: reports of someone round here getting very
   strong, very quickly; their name keeps coming up. *Have you noticed anything different about yourself lately?*
   Whatever they answer, he gives one line back ("Funny. That's what they all say.") while **his face comes apart**: the
   plates of a shapeshifter's change close over the agent, bristle, and fall away, and it's Sylar. The box goes on in
   his name.
3. **His hand comes up**, and they **rise off their feet by the throat**, a little over a block, held there with their
   eyes drawn to his. Red closes in at the edges of their sight, three brass gear rings turn round them, full of their
   power's colour, and a violet line runs from his hand. Nothing can hurt them while he holds them, and their powers
   won't answer.
4. **He talks**: *you're learning too fast*. He names their Power Level and **the others with powers**: who he has
   already slowed down, who has passed the Level and is next ("I'll find them alone, the way I found you"), and who
   isn't there yet ("When they climb this far, they'll get the same lesson"); just them if nobody else. He asks one
   question, and either answer gets its own reply.
5. ***This should slow you down.*** The grip tightens, the rings come apart from the feet up, a tooth at a time, and
   each tooth flies to his hand with a tail of their colour, where a small brass watch face assembles, a tick for every
   three. When the last one seats there is a gilt flash and **their Power Level drops to 6**. He lets go (they drift
   down slowly), they are winded for a little while (slowness and weakness), and he folds away, closing the door he
   opened.

**Seeing through him.** The agent drops the act early if they walk out of the box, strike at him, or read his mind (a
telepath's read or Read the Vibe shows someone else entirely under the agent's thoughts), or if someone else comes close
once the talk has begun.

**Nobody gets in his way.** Once the talk has begun, anyone else who comes within 10 blocks of the one he came for (or
6 of him) is **thrown back by telekinesis** and told to stay back, or *they'll be next*. **Everything aimed at him
goes back where it came from:** a blow or a power's hit lands on whoever threw it (though it never leaves a player under
one heart), shots turn round in the air and fly back at the shooter, and harmful effects (poison, slowness, a freeze)
land on whoever cast them. Keep at it (thrown back three times) and, if they're above Level 6 themselves, they really
are next: he is due for them at once.

Walking out of the box once his hand is up only skips to the drain. Going out (64 blocks from home before he reaches
them), logging out, dying or leaving the Overworld before it lands calls it off: nothing is taken, and he comes again a
little later. **What stays:** every skill learned, the class, the keys and the points (points follow the highest Level
ever reached), so the abilities and skills above Level 6 simply wait behind their padlocks until the player climbs
back, and the climb back pays no points twice.

**Once only.** He never drains the same player twice, however high they climb again. He comes whether he is still in
his cell or out of it (the list is crossed out every night either way), but not once he is beaten, the End is won, or
his story is switched off; and, as with the sightings, never to someone wearing the Haitian's necklace (he finds them
when they take it off). One player at a time across the server, and never while a sighting, the duel or his Collection
is under way.

## The voice

**To your face** (a sighting, the ultimatum, the prisoner behind the glass, the drain, his escape, the End's arrival
and his last words) he speaks in the **dialogue box**. A line said in passing like these is drawn over the HUD rather
than as a screen, so you keep moving and looking; it goes on and shuts by itself. A whisper from wherever he is comes
with nobody in the box's frame.

**Mid-fight** his words are background: in chat as *Sylar:* in red, one paced queue per player, at least eight seconds
apart. Warnings you must act on now go to the action bar. The one exception is **a friend's face**: wearing it, he
chats as that friend in chat, as a real player would (below).

**In a friend's voice** (Simple Voice Chat): while he wears a friend's face, he may say a few words in their real voice,
taken from the last minute of what they said, played to you alone, from where he stands, with a faint metallic ring a
careful ear can hear. **Both have to say yes:** the server (`sylar.voiceMimicry`, off by default) and the friend
(Effects settings, *Let Sylar copy my voice*, off until they turn it on). Nothing is saved: a minute of voice is kept
in memory only while both allow it, and dropped the moment either says no, the friend leaves, or the server stops.

**Over the radio** (Simple Radio): his first words as a friend come over your tuned radio set as a real broadcast on its
frequency, heard by anyone nearby tuned to it, and with the friend's voice under the same two yeses.

## The End remembers

At the finale of [The Living Seal](the-living-seal.md) he starts:

- **lower on health**: 3% for each time any fighter caught him watching (five at most) and 10% more if any of them won
  the duel, a quarter at most;
- **sure he knows the power he studied last**: the first blow it lands on him costs him half his guard;
- and he greets each of you with how many times he watched you, and how often you caught him.

When he is beaten at the End, the people he emptied get their gifts back, and his name is crossed off the list. **How he
dies:** the one who finishes him (shown as the Space-Time owner, whoever landed the last hit) runs him through with
Hiro's sword; he takes hold of the blade, it bursts off the hilt into them and cracks time for good
([relics.md](relics.md)), and he cracks. After his last words he opens a black hole over the island and is pulled into
it, and its inrush sweeps in everyone in the End with him. Inside it he explodes, and the players taken fall into a new world, their powers torn out ([the-new-world.md](the-new-world.md))
([the-living-seal.md](the-living-seal.md), "His death and the black hole"). **Gray & Sons opens:** from then on the
Repair Ticket takes anyone still in the world to his Collection for a re-fight.

## The Collection

The re-fight, once he has been beaten at the End: read a **Repair Ticket** (hold use for two seconds while the ticking
gets louder) and you and everyone within 16 blocks are folded into his hall. Before the End is won the ticket is
refused: *Gray & Sons is closed.* (A world from before the stalker, where someone had already beaten him here, keeps its
re-fights.) **One fight at a time** on a server.

A round hall in a pocket dimension (`heroesevolved:the_collection`), rebuilt from the `the_collection` blueprint before
every fight, so whatever the last fight tore up, froze or broke is whole again.

- **The floor is a dial plate** 43 blocks across: a brass boss and a white dial on the dais in the middle, brass hour
  marks, a chapter ring, and a dark oak walk round the edge.
- **Twelve display cases** stand at the hours, 16 blocks out: a blackstone plinth lit from below, brass posts, a glass
  bell, a brass cap. Nine hold a power, each floating under the glass in its own colour. Three (three, seven and eleven
  o'clock) are kept empty, for yours.
- **The walls** are deepslate with dark oak wainscot, blackstone pilasters on the half hours, and a lit brass-framed
  panel behind every case. **The dome** has twelve brass ribs, like a dial overhead.
- **The past is in the cases.** Claire Bennet's case (twelve o'clock) holds her gift and Ted Sprague's case (six o'clock)
  holds the light, unless a player kept him from Pod 14 on Night Three or from Ted's light on the avenue at 6:14: then
  that case stands dark. Those episodes were retired in December 2026; only worlds that played them have a dark case.

| Hour | Case | His move from it |
| --- | --- | --- |
| 12 | Regeneration (Claire's), if he reached Pod 14 | Claire's gift: he gets back up once |
| 1 | Electrokinesis | Arc Lattice |
| 2 | Cryokinesis | Icefall |
| 3, 7, 11 | empty | your power, if he takes it: Your Own |
| 4 | Pyrokinesis | The Second Hand |
| 5 | Quake | Fault Line |
| 6 | Radiation (Sprague's), if he saw the light | The Light at 6:14 |
| 8 | Sonic Resonance | Resonance |
| 9 | Superspeed | Blur |
| 10 | Space-Time | Every Hour |

## The rule of the room: break the case he draws from

Every move except his own telekinesis draws on one of his cases. While he winds it up, **a thread runs from that case to
his hand and its glass is edged in gilt**. That case is open:

- **Break its glass** (a punch does it) and the power backfires into him: a tenth of his health, through every cap, and
  he reels for three seconds. That power is gone for the rest of the fight. Take his collection apart and his move list
  shrinks.
- **A case he isn't drawing from is locked.** Break its glass and it is whole again at once: time doesn't touch his
  collection.
- **What he takes from you goes into an empty case,** and that case stays open. Break it and your power comes home.
- Telepaths who read his mind mid-fight hear which case he is reaching for.

## Moves

Every move is read before it lands: his pose, a brass schematic in the world, and a sound. While he winds a move up his
loupe glints at his right eye, he stands still and throws no punches. Every spot is fixed when the windup starts, so
moving beats it.

| Move | Phase | Telegraph | What it does | How to answer it |
| --- | --- | --- | --- | --- |
| **Hurl** (his own) | all | 1.2 s: he tears a slab out of the floor beside him and lifts it over his shoulder; a brass ring assembles where you stood | The slab lands: 8 damage within 2.5 blocks and you are thrown. It breaks up into a low mound of rubble (never on anyone), which is cover later | Leave the ring |
| **Reel In** (his own) | all | 0.6 s: a violet hook closes round you | Pulled down in front of him: 4 damage, slowed | Don't climb out of reach, keep far off, or hide from him for long |
| **Arc Lattice** (1 o'clock) | all | 1.2 s: brass lines assemble between pairs of cases, one through each of you (two lines, three from phase two) | Lightning along each line: 7 damage within 1.5 blocks, slowed | Step off the lines |
| **Icefall** (2 o'clock) | all | 1.4 s: a brass ring assembles under each of you | Ice bursts up: 6 damage, slowed and frozen. The floor stays blue ice (slick) for the fight | Leave the ring, and mind the ice after |
| **Fault Line** (5 o'clock) | all | 1.0 s: a crack assembles from his feet through you to the wall | The floor heaves along it: 7 damage and you are thrown up. The crack stays | Step sideways |
| **Resonance** (8 o'clock) | all | 1.0 s: brass arcs assemble round his feet | A low ring of sound rolls out to the wall: 6 damage and thrown back. It climbs the walls: anyone three or more blocks up is hit too | Jump it |
| **The Second Hand** (4 o'clock) | from phase two | 1.5 s: a brass hand assembles from the dais to the wall, a dashed arc shows which way it will turn | A hand of fire sweeps a quarter turn in two seconds: 6 damage and burning | Jump it, outrun it, or stand on the dais |
| **Blur** (9 o'clock) | from phase two | 1.2 s: three dashed lines assemble, each through one of you | He runs all three: 6 damage to anyone on a line | Step off the lines |
| **Appraisal** (his signature) | from phase two | 0.8 s: a ring under you, a lens over it | Still on the ring: you hang in the air for three seconds while a schematic of your power assembles round you. Then 6 damage, and **your power goes into an empty case** | Get off the ring. Held: sneak again and again, or have a friend land a charged hit on him |
| **Your Own** (a stolen case) | after Appraisal | 0.8 s: a line assembles from his hand toward you, in your power's colour | A bolt of your own power: 8 damage on the line. "Recognise it? Your power. My hands." | Step off the line; break the case |
| **Every Hour** (10 o'clock) | the Masterwork | 3 s: ten hours of the dial assemble in violet; **two opposite hours blaze gold** | Stopped time over the ten: 8 damage and held still for two seconds, and he takes the second it cost you (a mark lights behind his shoulders). He is spent after it | Stand in a gold hour |
| **The Light at 6:14** (6 o'clock) | the Masterwork | 3 s: he rises over the dais; brass rays assemble outward from him, stopping at the pillars, so the shadows show | Everyone he can see: 14 damage and burning. He is spent after it | Get behind a pillar (or a mound of his own rubble) |

Anyone who stands within three blocks of him is shoved back (5 damage). His moves aim at each fighter, so a party can't
hide behind one player.

**A world that kept him from the light.** If Sprague's case is dark, he still reaches for the light once in the last
phase: he rises, the rays start to assemble, and at seven tenths they come apart in his hands. Nothing lands, and he is
spent for six seconds. He doesn't try again.

## Three phases

| Phase | Health | Bar | What changes |
| --- | --- | --- | --- |
| **Viewing Hours** | 100–67% | purple, "Sylar · Viewing Hours · N cases" | He studies you: Hurl, Reel In, Arc Lattice, Icefall, Fault Line, Resonance. The first loop of his theme: a watch ticking, low strings, a music box |
| **Unlocked** | 67–33% | red | A shove throws everyone back. **The lights go out**; only the cases light the hall, and the hour marks glow red. **Echoes step out of his cases** (below). Adds the Second Hand, Blur, Appraisal and Your Own; he rests less between moves. The theme gains its drums, an ostinato and brass |
| **The Masterwork** | 33–0% | gold | He rises. **Four pillars rise from the floor** on the diagonals (their outlines warn you off their squares first). The great movement of a watch turns overhead. More echoes in a bigger party. Adds Every Hour and the Light. The theme doubles its pulse, and his motif moves to the brass and a choir |

Each phase change is a short transition (two seconds into Unlocked, three into the Masterwork) in which he can't be hurt,
marked by a stinger. The bar's name counts the cases still standing.

His bar is his own, painted like the Wither's from his idea: the works of a watch laid out flat, a brass movement plate
with rack teeth, a wheel seated at each end and a pocket watch over the middle between two smaller wheels, its hands
stopped at 6:14. Its hour marks and jewels burn violet, red, then gold with the phase, its second hand ticks, each new
phase seats with a white flash, and a pale trail shows the health just lost.

## Echoes

When his cases unlock, what is left of the people their powers were taken from steps out of them and fights for him:
**echoes**, gifted raiders each carrying one case's power (its moves, sigil and colour are a gifted mob's), named for
their hour ("Echo of Two O'Clock"). One answers the Unlocked phase, and one more for every two fighters past the
first; a bigger party meets more at the Masterwork. They never come from Claire's or Sprague's case, and never return
once gone.

**An echo's case stands open while it walks** (edged in gilt like the one he draws from). Break it and the echo fades
with it, and that power is gone from his collection for the fight, with no backfire, since he wasn't drawing on it.
So a case can be broken two ways: in a rush while he reaches for it (a backfire into him), or at your leisure while
its echo is out (and the echo goes too).

## Weak windows

- **Skill: break his concentration.** A charged hit while he winds a move up (a fully charged swing, a critical arrow,
  or any single hit of 8 or more) shatters the schematic: the move is gone and he reels for two and a half seconds,
  taking a quarter more from every hit. The same hit frees anyone he holds up in Appraisal.
- **Rhythm: he is spent.** After Every Hour or the Light he kneels for four seconds (six after a failed light) and takes
  half again from every hit.
- **Room: break the case.** The case he draws from backfires into him (above). Breaking the case that holds your power
  gives it back.
- **Power: switch him off.** An Ability Dampener's field leaves him only his hands: no case moves while he stands in it.
  A dampener round does the same for 8 seconds, but he stops every one except while he reels: make the opening
  first, then shoot.
- **Power combos hit him hard, not past his rules.** Two fighters whose powers fit can play a combo on him (see
  [power-combos.md](power-combos.md)). He is not held still for it: he keeps fighting, and the combo's blow goes
  through his caps like any other heavy hit. There are no finishing windows at his thresholds any more.

## What each power does to him

He is in the shared `c:bosses` tag, so every power's boss rules apply.

| Power | Against Sylar |
| --- | --- |
| Telepathy | Reading his mind mid-fight says which case he is reaching for. Drop It disarms him for a second |
| Empathic Mimicry | Copies one power in his collection (his telekinesis if nothing stands); Sylar's Mirror keeps all of them |
| Cryokinesis | Chills and slows, never freezes him solid |
| Geokinesis | Can't embed him |
| Carrying, Singularity, Rift Fall | He can't be lifted; he feels 15% of a pull; Rift Fall slams him where he stands |
| Power Amplification | Overcharge the Enemy stalls him for two seconds instead of sending his move wild |
| Power combos | A big hit through his caps; he isn't held still for it |
| Any area or block-breaking power | Breaks an open case as well as a fist does |
| Everything else | Works at full strength, under the caps below |

## Fight rules

| Rule | Value |
| --- | --- |
| Health | 320 for one fighter at Power Level 12 (the duel's), sized to who came with you: each fighter counts by their power and Power Level, as for every boss (a little more or less for each Level above or below, half with no power), from 70% to three times. His blows land up to a fifth softer on a weak party and a tenth harder on a strong one |
| Rematches | Each time someone in the hall has beaten him here before, a fifth more health and a tenth harder blows, up to five wins ([Bosses come back harder](progression.md#bosses-come-back-harder)) |
| Per-hit cap | No hit takes more than 6% of his health (at least 10). A backfire, Claire's case, `/kill` and the void are exempt; another mod's "true damage" is not |
| Per-second cap | After a first hit, no 20 ticks take more than 4% of his health |
| Gear from other mods | 30% of each of his blows goes through armour; Hurl, Every Hour and the Light at 6:14 also take 5% of your maximum health; his blows grow with your hearts (twice as hard at 40, at most 2.5 times); weapon blows that run far past his per-second cap tighten his caps on weapons, down to half, for the rest of the attempt (powers keep the full caps). Until December 18, 2026 his Collection blows met armour in full |
| Range falloff | Full damage from attackers within 24 blocks, nothing from past 36 (the hall is 43 across) |
| Other attackers | Anything but a player (a golem, lava, a fall, a trap) does at most 3 a blow |
| Immunities | Falls, drowning, suffocation, being stuck in a wall |
| Idle healing | 5% of his health a second once nothing has hurt him for ten seconds and he can see nobody |
| Leash | Thrown out of the hall, he steps back onto the dais |
| Time | Ten minutes (`sylar.fightMinutes`); then he closes up |

**Nobody dies in his hall.** A blow that would kill you knocks you out instead: you lie in the dark two seconds,
nothing touches you, then you wake where you stood when the ticket took you, with everything you carried, weak and slow
for a minute. (Anything that still kills you there, another mod's damage, knocks you out the same way, so no grave or
death-chest mod can catch your things in a place you can't reach.) A restart or a logout mid-fight sends you home to
where you stood.

## How it ends

| Outcome | What happens | A Repair Ticket |
| --- | --- | --- |
| **Beaten** | His death scene, then his prizes land where he fell; the hall closes seven seconds later and everyone goes home | Torn |
| **Everyone knocked out** | "Ready for collection. All of you." The hall closes | Kept: read it again when you're ready |
| **Time up** | "Closing time." The hall closes | Kept |

Everyone goes home to where they stood when the ticket took them.

He never runs from his own hall.

**Claire's gift.** If Claire's case is full when you land the killing blow, he goes down instead, and a thread from her
case starts mending him: break the case within five seconds and he stays down. Otherwise he gets up at a quarter of his
health, and her case is empty.

**His death.** Two to three seconds in which he kneels on the dais, everything he held streams out of him into the dark,
every case still standing shatters, the schematic that was always round him comes undone and falls, the lights come
back, and the music ends on his last chord. Then silence, and he falls.

## What can hold him

**Only a power can, and mostly a Super.** This is the same in every one of his fights: the duel, the frozen city, the
End and his Collection.

| What you try | What happens |
| --- | --- |
| **An item from another mod** (a jar, a net, a soul gem, a stasis chamber, a lead, a root, a boat) | It never takes. He sees everything as machinery, and a brass cage closes round him, comes apart in his hand, and he steps out of it to **somebody else**, and leaves whoever tried it alone for 8 seconds. Alone with him, he steps out well away from you |
| **Walling him in** with blocks, or digging him a hole | A second or two, then the same. Your blocks stay where you put them |
| **Blinding him** with another mod's item, or standing him in one of its fences or fluids | Blinded, he walks as well as ever. Where his feet can't set out, he steps out after a second or two |
| **Trying it again** | He throws you. A ring closes under your feet first (0.9 s): walk off it and nothing happens. He may do it the first time too, and always does the second. The throw itself does no damage; how you land is up to you |
| **Stopped time** (Freeze, a touch that takes a second, Between Seconds held on Sylar, a Stasis Seal) | It has him for **one second**. Then the clock round him cracks and he walks in your stopped time, straight at you. After that nothing of time's catches him for 8 seconds |
| **Slowed time** (Between Seconds, Slow Light, a speedster's perception) | The same: one second, then he moves at his own pace in it |
| **An Offense Super**, any power's | It **stops him where he stands for 2 seconds**, his whole fight with him. The next one only hurts him until 8 seconds after that |
| **A power's own walls** (ice, stone, a force field) | They hold until he breaks them or they end |
| **The Ability Dampener, a Nullifier round in an opening, the Haitian's necklace** | With his gifts quiet he is like anyone: stopped time holds him for as long as you can |

- Friends your stopped time holds can't step out of his marks, so he leaves them be: he goes for whoever is moving, and
  can't hurt anyone who is frozen.
- In the frozen city the stopped moment is his already, and nothing of time's holds him there at all but a Super.
- Poison, fire and anything else of another mod's that only hurts him still does, under his caps.
- He can't be picked up, renamed into nothing, sent to another dimension, or let out of a jar as a copy.

## Rewards

- **The first time you beat him here: Gray's Ledger**, the catalogue of his collection, **and Sylar's Watch** (its
  glass cracked, still ticking: use it to go back five seconds, to where you stood and how hurt you were; once a life),
  unless you already won it in the duel. The ledger
  reads differently in a world that kept Claire's pod shut or kept him from the light, and its last line, in newer
  ink, points onward.
- **Every win: a Brass Movement** for each fighter, the works of his watch.
- **Beaten again:** a one in ten chance, for each fighter, of **the record of his theme**: *Gray & Sons - The
  Collection*, a music disc that plays the whole fight (eight bars of each phase, the stingers at the turns, his last
  chord) in any jukebox.
- **A re-fight:** craft a **Repair Ticket** from paper, a Brass Movement and an ink sac (it opens once he is beaten at
  the End). A re-fight is the same hall, phases and rules, and gives no second watch or ledger.
- Every prize lands where he fell; whatever is still lying there when the hall closes goes to its owner's pocket.

## Music

His theme is original synthesis (`tools/generate-sylar-music.py`), modelled on the reference library's gameplay
score: its pieces come in Exploration, Combat and Stealth states of one tune at rising intensity, and the theme rises
the same way, measured against Score 04's states and the Combat states of Scores 06 and 08 (their tempo, key, loudness,
brightness, drum density and how they build). Three loops of the same 24 bars in D minor at 68 bpm, one per phase,
each in three eight-bar sections with a crash and a swell at the turns:

| Loop | Phase | What plays |
| --- | --- | --- |
| Viewing Hours | first | A watch's tick-tock, low strings on his own progression, a music-box motif, a far bell; distant drums and clockwork chimes come in and the loop builds, then falls back to its start |
| Unlocked | second | Taiko-style drums, toms, claps, hats and shaker, a spiccato string ostinato, clockwork anvils on the off-beats, brass swells and stabs |
| The Masterwork | third | All of it with the pulse doubled, his motif in the brass, a small choir, a high tremolo tightening toward the loop's end |

It plays as the game's music while you are in his hall (it follows your music slider). A stinger (a clock striking, a
drum, a brass rise and the choir) marks each phase change, and his death ends the music on a last chord (the watch's
last ticks, a bell, D minor settling to an open fifth), then silence.

## His lines in the hall

Warnings you must act on now go to the action bar: the ring under your feet, being held, your power in a case, the gold
hours, the light, Claire's case. He has a line for meeting you, for each power you might have, for each phase, the
backfire, a theft, Your Own, Claire's gift, his defeat, everyone knocked out and closing time.

## Configuration and commands

The common configuration's `sylar` section:

| Key | Default | What it does |
| --- | --- | --- |
| `enabled` | true | The whole story. Off, he does nothing at all, wherever his story stands: he doesn't wake or cross out names, a sighting or duel under way is called off (everyone home, nothing counts), his lever stays stiff, no Ticket opens the hall, and `next` moves nothing on. Turned back on, he picks up where he was |
| `noticePowerLevel` | 4 | The Power Level that wakes him and puts a player on his list; from then on they may see him |
| `duelPowerLevel` | 12 | The Power Level the duel waits for; the acts' levels are spread evenly between the two (4, 7, 10) |
| `sightingsBeforeDuel` | 8 | Sightings before the duel (three eighths act 1, then act 2 to six eighths, the rest act 3) |
| `minDaysBetweenSightings`, `maxDaysBetweenSightings` | 3, 5 | Minecraft days between two sightings of one player |
| `daysInCell` | 3 | Nights in his cell after he wakes, if nobody lets him out |
| `rematchDays` | 2 | Days after a lost or timed-out duel before he comes again |
| `voiceMimicry` | false | Let him speak in a friend's real voice (each friend must also agree on their own client) |
| `canStealPowers` | true | In a Collection re-fight, Appraisal puts your power in a case (off: it lifts you, but takes nothing) |
| `fightMinutes` | 10 | The Collection's time limit |
| `drainToLevel` | 6 | Too fast: the Power Level he takes players back down to, once, after they first pass it (0: never) |
| `drainMinMinutes`, `drainMaxMinutes` | 60, 150 | Minutes of active play after passing it before he comes (then he waits until they are home and alone) |
| `drainAloneBlocks` | 64 | He comes only when no other player is within this many blocks |

Each player's own client setting (Effects settings): *Let Sylar copy my voice*, off by default.

```
/heroesevolved sylar next <player>            move the story on a step: wake him for them, open his cell, or their next sighting now
/heroesevolved sylar sighting <player>        their next sighting now, whatever its day or their Power Level
/heroesevolved sylar sighting <player> <kind> that kind now (watcher, animal, card, whisper, friend, haunting, stopped,
                                              flyover, creeper, ultimatum; follow is the duel)
/heroesevolved sylar friend <player> [ask|mine|chat]  a friend's face now, asking for something, mining (if there is stone) or chatting
/heroesevolved sylar ultimatum <player> [clockwork|hostage|lie]   the Ultimatum now (its threat chosen, or rolled)
/heroesevolved sylar ultimatum expire         run its clock out now (the clockwork goes off, the hostage is taken, the lie is out)
/heroesevolved sylar ultimatum undo <player>  stop it as if that player took it apart
/heroesevolved sylar ultimatum calloff        call it off: nothing happens to the village, nothing counts
/heroesevolved sylar duel <player>            the duel now, near them
/heroesevolved sylar stalk status <player>    seen, caught, studied, the last page, the duel, and what comes next and when
/heroesevolved sylar stalk forget <player>    forget their sightings: they start again from the first
/heroesevolved sylar stalk calloff            call off the sighting or duel under way (everyone home, nothing counts)
/heroesevolved sylar drain status <player>    too fast: when he comes for them (or that he has, and from which Level)
/heroesevolved sylar drain now <player>       he comes for them now as an agent, alone or not (they must be above drainToLevel)
/heroesevolved sylar drain due <player>       make them due now; he still waits until they are home, alone and quiet
/heroesevolved sylar drain forget <player>    forget their drain: he may come again once they pass the Level
/heroesevolved sylar drain calloff            let go before the drain lands (nothing taken; he comes again later)
/heroesevolved sylar ticket <player>          a Repair Ticket in their pocket
/heroesevolved sylar fight <player>           open the Collection for them and everyone near them now (before the End too)
/heroesevolved sylar end                      close the Collection; everyone goes home
/heroesevolved sylar reset                    put him back to sleep and forget his list (a hatch already placed stays)
/heroesevolved sylar status                   the story, the fight, his wins, and which of the past's cases stand full
```

The [admin menu](admin-menu.md)'s Story page has, each on its own line, **Sylar: the stalker** (the selected player's record and what is running now; Next
sighting, Start duel, Forget record, and Call him off), **Sylar: the Ultimatum** (what is running and where; Clockwork,
Hostage, Lie, Run out the clock, Undo it, and Call off the Ultimatum), **Sylar's Collection** (Start fight, Give Repair
Ticket, Close the Collection), and **Sylar: too fast** (the selected player's drain record and what is running; Drain now, Due now,
Forget record, and Call him off).

**Old worlds.** A world saved before the stalker moves over once, on load: if his cell was open, everyone on his list
picks up three sightings in, a day later; if he had been beaten in his Collection before the End, he is out again,
the people he emptied keep their gifts, and whoever beat him counts as having won the duel.

## The second fight: the frozen city

When the owner of Space-Time takes everyone back to the last seconds of the Last Day with Hiro's sword
([the way back](time-travel-plan.md); the Guide, written before the explosion, says nothing of it), the sword goes into Peter, and
everything is held still. Then something in it moves. In a short film (hold Sneak to skip; it ends when everyone has) a clock
stands up behind Sylar and the stillness breaks off him like glass. He draws the sword back out of Peter, flicks the blood off
it (the drops stop in the air, and hang there), walks round to you and tells you what he thinks of it: *"Well. This is new."*
Then he fights everyone who came, while the owner of Space-Time holds the moment on one
knee. Peter lies in the road. His bar shows to every traveller. Music written for this
night plays from the moment everyone lands: one piece while you walk up to him, one that comes in as his sword comes up, and
one from the blow that beats him until everyone is home. Every power works
here (except slowing or stopping time), blows land, and the city's blocks can be broken and built from the street up
(by hand the whole trip, before the stab too; what breaks hangs frozen in the air); it is all put back when everyone
goes home. He can be beaten here only once a world.

He takes the fight with him through black smoke at each change: everyone on their feet steps out of the smoke round him
at the next place, the holder too unless they are down on one knee catching their breath. Everyone's powers work in
this fight (time can't be slowed or stopped: it already is). You can go anywhere in the city but north of the breach,
where Ted's blast hangs still: walk into its dust and it sets you alight and shoves you back out, so the fight runs the
other way, south down the avenue to Primatech Paper, where the evening began. The breach shows the hall but lets nobody
through, him included.

| Phase | Health | Bar | Where | What changes |
| --- | --- | --- | --- | --- |
| 1 | 100% to 67% | purple, *Sylar* | the breach and the crossroads south of it | the debris shell, rings of sound, and wreckage hanging over the street |
| 2 | 67% to 33% | red, *Sylar, for the holder* | down the avenue and over its rooftops | he goes for the holder: a brass line from his hand to them, leaps onto roofs, sheets of fire, dashes, throws through walls; near the holder the hold drains half again as fast |
| 3 | 33% to one hit | white, *Sylar, cornered* | Primatech Paper's forecourt, at the avenue's end | the shell and the wreckage again, the Light (or the fireball's breath), shorter rests and moves chained two at a time |

His bar is the same brass watch as in his Collection, burning violet, red, then white. The thin strip under it is **his
guard** (below).

### The sword

He fights with Hiro's sword first and his gifts second. Between moves he circles you with it up, one way and then the
other, now and then walks straight at you, gives ground if you crowd him, and runs if you run. **His cuts come in
strings, he can't be stopped in the middle of one, and he is open for about a second after the last.** Every cut marks
the road first, and the mark stays where it was drawn. He can only turn so far between two cuts: go past him or round him
and the rest of the string misses.

| String | When | Its cuts |
| --- | --- | --- |
| Hiro's Blade | close | one cut: 10 |
| Three Movements | close | a cut, a cut back, then an overhead he holds until you have already dodged: 8, 8, 13. Cornered, a fourth all the way round: 9 |
| Quick Hands | close | left, right, left: 7 each. From phase 2 he ends it running through you: 11 |
| The Drawn Cut | a few steps off | he folds over the sword, then is past you, down a 9-block lane: 11. Cornered, he turns and comes back |
| From Above | mid | he leaps and comes down where you stood: 14, and it throws you. Cornered, a cut all round as he lands |
| Full Circle | close, above all with two of you there | all round him: 9. From phase 2, twice, the second wider |
| Stolen Second | from phase 2 | he stops one second and leaves three cuts of steel hanging in the air across the road round you, the way [Hiro's sword](relics.md#hiros-sword) leaves them, a violet lane under each; they land one after another while he is already doing something else: 11 each |
| Out of Reach | crowded | a hop back, often with something behind it |

**From phase 2 he sometimes cuts his breath short** and starts another string at once: count to be sure before you commit.
**Eat or drink near him and he comes for you.** So does lifting a friend.

| Your answer | What it does |
| --- | --- |
| Step or dodge out of the mark | it misses. A fighting style's dodge *through* a cut also wears his guard |
| Raise a shield just before a cut lands (about half a second) | the blade is turned: no harm, and it wears his guard a good deal |
| Hold a shield up | takes a light cut; a heavy one (the overhead, the leap) knocks it aside |
| Hit him after a string | he stands over his sword and can't answer; every blow wears his guard half again as fast |
| **Break his guard** | he goes down on one knee for three and a half seconds, everything does half again, and the holder gets some of their bar back |

Every blow wears his guard, charged ones more. Leave him alone for a few seconds and it comes back. Each time it breaks
he learns, and the next takes a little more. A charged hit still breaks off a **gift** he is winding up (the moves below,
not the sword) and takes a good piece of his guard; after that he is braced against another for eight seconds.

**Every move is drawn on the ground in brass before it lands, and the mark fills exactly as it lands.** Step out of it.

| Move | When | The mark | What it does |
| --- | --- | --- | --- |
| Black Smoke | you hit him twice in a second, stand still, or lift a friend | smoke gathers behind you (0.8 s) | he steps out behind you, and a cut follows at once (0.5 s) |
| Torn from the Air | phases 1 and 3 | slabs fly in out of the air (1.5 s) | they circle him: he takes a quarter damage until it breaks; unbroken after 10 s, he throws them at everyone |
| Hurl | you're far | a ring at each fighter's feet (1.2 s) | a slab drops out of the air on each ring: 9 |
| Reel In | you're high up or very far | rings closing round you (0.6 s) | pulled down in front of him: 4, slowed |
| Arc Lattice | mid to far | a line through each fighter (1.2 s) | lightning down it: 7 |
| Icefall | anywhere | a ring at each fighter (1.4 s) | ice bursts up: 7, slowed |
| Fault Line | mid | a crack toward you (1 s) | the road heaves: 8, thrown up |
| Resonance | close to mid | rings at his feet (1 s) | a ring rolls out 12 blocks: 6 (jump it, or use your power just before it reaches you) |
| Reach for the Holder | phase 2 | a brass line from his hand to the holder, seating over 3 s | if it reaches, the holder's grip slips and a fifth of their bar is torn away |
| Up on the Roofs | phase 2 | he crouches (1 s), and comes apart into light | he goes up onto a roof as a bolt of lightning (on his legs, if his gifts are switched off) and fights from up there for up to 8 s |
| The Second Hand | close to mid | the hand's schematic, and the lane it will sweep marked in dashes along its inner, middle and outer edges (1.5 s) | a sheet of fire sweeps a half turn round him, 4 to 12 blocks out: 7, burning |
| Blur | mid to far | three dashes (1.2 s) | three dashes through fighters: 6 each |
| Through the Wall | mid | a ring where you stand and a line from it into the nearest building (1 s): step out of it sideways | thrown up to 19 blocks, through every wall in the way: 5, then 7 for the first wall and 3 for each one after. The front of the building comes down after you, fourteen blocks of it, and the floors behind. With no building near (from phase 2) he throws you down the road |
| The Light at 6:14 | phase 3 | light rising round him (3 s) | everyone who can see him at the end is burned: 16 and a twentieth of their health |
| The Fireball's Breath | phase 3, if he never took Ted's light | the frozen fireball brightens (3 s) | its glare comes down the avenue onto the forecourt: everyone there who can see the fireball is burned the same; any wall between you and it is cover |

Around 30% of every blow goes through armour, his blows land harder each phase and on a bigger pool of hearts (twice as
hard at 40, at most 2.5 times), and weapon blows that run far past his caps tighten them, down to half, for the rest of
the attempt.

**How to turn it round.** Plain weapons do 60%; powers are what hurt him.

| Window | What to do | What it pays |
| --- | --- | --- |
| Break his concentration | a charged hit while he winds up a gift (not the sword) | the move is gone, he flinches, and a third of his guard goes with it |
| Spent | after Torn from the Air, Through the Wall, the Reach and the Light | 2 s of hits doing half again |
| Break the shell | hit him (shield-breaking powers count far more), or aim such a power at him | he reels |
| Cut the line | hit him while he reaches, aim a power at him, put a building between him and the holder, or drag him over 40 blocks away | he reels |
| Bring him down off a roof | reach him (flight, jets, speed, Skywalk) or aim a power that brings fliers down | he falls and crashes |
| The hanging wreckage | lure him under it and bring it down: hit him under it with a power that can (a gilt glint shows on the slab if yours can), or aim at the slab | it shatters on him: a crash |
| Throw him into a wall | knock him hard into one | a crash |
| An Ability Dampener's field | get him inside it (its rounds he stops, like every bullet) | only the sword and his telekinesis while he is in it, and bullets reach him |
| Read Mind (Telepathy) | read him | the move he means next |

**A crash** puts him down for 2.75 s and takes a tenth of his health, past the caps. **Every stagger and crash gives the
holder back 8% of their bar,** with a chime: every opening the party makes buys time.

**Down on one knee.** Anyone but the holder who would die drops to one knee instead: they can't fight or use powers, and
nothing hurts them. Stand beside them and hold use on them for three seconds to lift them (a violet ring fills in gilt
round them, and he goes for whoever is lifting), or the holder's Trade Places pulls them clear at once. They stand with
a quarter of their health. A killing blow on the holder loses the hold instead. If everyone who fights stays down for
three seconds (a holder kneeling at the breach doesn't count, unless they are lifting someone), the moment lets
everyone go.

**He knows you.** He meets you with a line for your own power, punishes the same trick landed three times in ten
seconds, and warns, gloats and reels in chat; anything you must act on now goes to the action bar.

**Numbers.** 600 health for one fighter at Power Level 20, scaled by the party's strength (70% to three times); no hit
takes more than 6% of it, nor more than 4% in a second; full damage within 24 blocks, none past 36; anything but a
player chips at most 3; he heals once nobody has hurt him for 10 seconds and nobody is within 48 blocks, never past the
top of his phase.

| How it ends | What happens |
| --- | --- |
| Worn down to one hit | he goes down on one knee, the sword hanging in his hand, and **your own later self folds in shouting "NO!"**, fades out of a time that no longer leads to them, and shows him by coming that his power can travel. He laughs and folds away. A moment later he folds back in at the breach, crosses to the hall below and takes Claire out of Noah's arms, a second short film ([claire.md](claire.md), "Sylar takes her"); then everyone goes to Peter ([peter.md](peter.md)). What you do with Sylar himself comes later |
| Everyone down | *All of you, on your knees.* Everyone goes home |
| The hold is lost | the holder's body gives out, or a killing blow lands on them: time runs, the dust comes, everyone goes home |

Whatever he broke of the city is put back when everyone goes home.

## Elsewhere in the story

Sylar is still the actor in the story's scenes: the Last Day's fight with Peter. The avenue at 6:14 and Night Three,
where keeping him from the light or from Pod 14 changed his Collection as above, were retired in December 2026; worlds
that played them keep what they changed. He no longer turns up at the Last Signal's relay.

## Photographs and tests

`./gradlew runClient --init-script tools/sylar-unbound-preview.init.gradle` photographs what holds him and what doesn't,
in the duel with a second player: shut in a glass cage and stepping out of it, the ring and the throw, him walking in
stopped time, and a Super stopping him, into `build/sylar-unbound-preview/screenshots/`. `UnboundGameTests` and
`InheritanceUnboundGameTests` try each of another mod's ways to hold him (`src/gametest/java/othermod/Traps`).

`./gradlew runClient --init-script tools/level5-preview.init.gradle` photographs how you meet him: the hatch in Cell 3,
Level 5's corridor, the prisoner behind his glass and his talk, the watch list, the release lever, the glass falling
out, and his first sighting at dusk, into `build/level5-preview/screenshots/`.

`./gradlew runClient --init-script tools/sylar-stalk-preview.init.gradle` photographs every kind of sighting and the duel
from the side, with real players, then the friend asking for gold and mining, and the Ultimatum in a small village (his
claim, the clockwork and its bar, undoing it, the last seconds, the blast and a hostage's collar), into
`build/sylar-stalk-preview/screenshots/`.

`./gradlew runClient --init-script tools/sylar-preview.init.gradle` photographs the ticket, the hall, every telegraph
while it assembles and as it lands, each phase, the backfire, Appraisal, the pillars and the great movement, Every
Hour, the light, Claire's case, his death and the drop, into `build/sylar-preview/screenshots/`.

`py -3 tools/test.py FrozenCityGameTests WayBackWakeGameTests` runs the second fight's tests and his waking's: the stab turning him on the travellers, his
caps, the phases moving up the city and one hit left sending everyone to Peter, a friend kneeling and being lifted by a
held hand or Trade Places, everyone down, someone thrown through a building that is whole again after, and every opening (a stagger, the wreckage, the shell, the line) refunding
the holder, and the Reach wrenching the grip. `tools/way-back-preview.init.gradle` photographs it.

`py -3 tools/test.py SylarBulletGameTests` fires a real Nullifier, Longshot and rifles at him in the duel, from point
blank too, and puts more rounds in the air than he can hold there, and their rounds in his Collection and the frozen city.

`./gradlew runGameTestServer --init-script tools/sylar-gametest.init.gradle` runs `SylarCollectionGameTests`: the hall's
markers against its geometry; the ticket taking its holder and friends in and everyone home; a killing blow in the
hall knocking out and sending home with everything; the caps, falloff and non-player blows; the phases and what they do
to the hall; the backfire and the locked case; moves landing only when their schematic assembles, and moving beating
them; Appraisal and getting your power back; Every Hour's spared hours; the light and its cover; the failed light;
Claire's case, the death scene and the rewards; the echoes and their cases; what you drop coming back; and the story: waking at the right Power Level with the
hatch and the list, the nightly crossings and guarding, an emptied villager getting their gift back when he is
beaten, his cell opening after its nights (and not while switched off), Level 5's glass, list and prisoner, the stiff
lever letting him out and nobody taken, and the ticket waiting for the End. And `SylarStalkGameTests`: the ladder's
acts, Power Levels and days, the voice rules (both yeses, the clip, the ring), a sighting caught and one studied, one
at a time, the held creeper at their shoulder, the duel's knockdown and loss (home with everything, the rematch day), a won duel (his watch, no Collection
win, the End's head start, and no unbound burst as he yields), the off switch calling off a sighting and a duel, and old worlds moved onto the stalker.
And `SylarUltimatumGameTests`: the clock always leaving time to walk there; friends' names (never a whole username);
every line he can say written down, his study of every power included; a gift gone and his note when you wake; mining
only natural stone and ore; a tuned radio; his clockwork undone by hand, set off by fire in the village (breaking what
nobody built, hurting a villager, a rebuild noted), gone off clear of the bell, seized in water and stopped by a shock;
a hostage collared, taken, and freed; nobody to hold becoming his clockwork; the lie found out and a name owed; the
clock following the one he told through a death (the old body off the bar, the new one finding the lie out); the off
switch; and no village, no Ultimatum.
