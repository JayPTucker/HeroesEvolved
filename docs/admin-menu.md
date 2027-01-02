# The admin menu

Press the admin key (O by default), or run `/heroesevolved admin`. Permission level 2 is required. Every button is
checked again on the server and every change is logged. What a button did is written at the bottom; hover it to read
a long message. The menu refreshes every two seconds, and **Refresh** does it at once.

The pages:

| Page | What is on it |
| --- | --- |
| [Player](#player) | The selected player: power, Level, class and skills, healing and travel, the Formula and the strain, objectives |
| [Story](#story) | The whole story from first to last, cutscenes where they happen, and how far this world has got |
| [Fights](#fights) | Each boss, its phases and its moves |
| [World](#world) | What comes round by itself, [builds from an old world](#importing-old-builds), towns, and where this world begins |
| [Powers](#powers) | Who gets which new power, Supers, combos, and the tools for single powers |
| [Server](#server) | Which events may start by themselves, settings, checks, and **Stop everything** |
| [Commands](#commands) | Every command of the mod |

**The search box** at the top finds anything by name: a line of the story, a cutscene, a row, a button, or
a part of the Player page. Click an answer to go to it.

**The players** are on the left. Online players come first; players who are offline follow, marked **○** (with **+n**
when edits are waiting for them). Type part of a name or UUID into the box above the list to find someone; offline
players come from the world's saved player files. The selected player's name stays at the bottom, so it is clear who
receives a power, travels, or becomes the centre of an event.

**Volume One has a side of its own,** with the End, the way back, Peter and Claire's story and the eighteen old powers. It is
[put away](volume-one/README.md), so the menu doesn't show it ([what is on it](volume-one/admin-menu.md)).

**A red button asks first.** It is for what can't be undone, and the question says what will be lost. **A gold button stops
something** and is named for what it does ("Fill every hole", "Send everyone out"; "Cancel event" where that says it all). Esc
closes the question, then the search, then the menu.

The menu fits small windows and large GUI scales: the list, the page and the players scroll by themselves, with the
wheel or Page Up and Page Down.

## Story

One list, read downward. Each numbered line says where this world has got to:

| Mark | Meaning |
| --- | --- |
| **✓** | It has happened |
| **●** | You are here |
| **○** | Not yet |

Click a line to open it. In it are what happens there, the buttons of that part of the story, and **Go to here**.

- **▶ marks a cutscene,** on the line it belongs to. **Show** plays it for the selected player, wherever they are. (In a place
  of the new world nobody has been in, once the land there is made: up to a minute, and everyone plays on.) It is
  only a showing: nothing in it counts, nothing is lost or taken, and they are put back where they stood when it ends or
  is stopped. **On / Off** switches it for the whole server. Off, the story goes on without showing it, and what it tells
  still happens; **Show** still plays one that is off. The switches are together on the Server page too, with their reset.
- **The kitchen table** is a cutscene, "That's the only one that's coming" (Guynorman takes the steel out), and then a talk that is played live. The cutscene has its **Show**; the whole
  step has **Get past it**.
- **A part of the story that can run** has its start buttons and a gold one that stops it, and says what is happening in it now.
- **Go to here** takes you to that point of the story, to play on from there. See [below](#go-to-any-part-of-the-story).

### Go to any part of the story

**Go to here** works from anywhere to anywhere: from a brand new world to the last night of Chapter Two, and back. Under it, **Or start from** has the later parts of the same line: a boss's second and last
phase, his last cut, the films in between. At the end of Chapter One, for one: the iron door and its whole film, the same
film from the title and the breach in the sky, the note on Guynorman's door, and telling Peter.

It asks first, and the question lists what will happen to the players and what changes in the story. Then choose:

| Button | What it does |
| --- | --- |
| **Take (player) there** | The selected player is taken there and it begins |
| **Take everyone online** | The same, for everyone who is on. Test the new world this way, with four or more |
| **Only change the story** | The story's record is changed; nobody is moved and nothing starts |
| **Back** | Nothing |

The menu closes, a line above the hotbar says what is being done, and chat says when you are there, or how far it got and
why it went no further. Most take a few seconds. Finding the new
world's first town takes a minute or two, and so does having land made where nobody has been: everyone plays on meanwhile. **Stop going
there**, at the top of the Story page, stops it on the way.

Whoever is taken there:

- comes back first if they are dead, looking at the death screen: test a boss, die to it, and go again. Nobody is hurt on the way;
- is healed, fed and rested, in Survival, with every life back for the great fights and any armor that runs on power charged
  again. Whatever was running (a scene, a fight, an Eclipse) is called off first;
- is raised to the Power Level that part needs, if they are under it. They are never lowered;
- gets one of the new powers if they have none. A sleeping one wakes, without its scene;
- keeps what they carry. Set down in the new world this way there is no fall, so nothing burns; their old power, its
  Mastery and their ender chest stay behind as always. (**The crossing**'s own **Go to here** is the real fall.)

What it does to the story:

- Going back undoes what has happened since, crossings too: whoever is taken back gets the power, Mastery and ender chest
  they left behind.
- Going to the new world in a world whose old story isn't over puts that story at its end, with nobody shown or paid for it.
- In the new world the story stops waiting for whoever isn't online. If nobody has the powers a part takes, **Let anyone
  past without the team** is switched on, and stays on; the question says so before.
- Nobody is paid for a part that was passed over, or twice for one they have done.

### The new world's story

At the top is **who has to be there**: everyone who crossed together, with how the story stands with each of them, and
**Take off the list** or **Put back** beside each name, online or not. Under the names are **Stop waiting for whoever is
away** and **Let anyone past without the team**.

| # | Line | Cutscenes on it |
| --- | --- | --- |
| | **Getting there:** the fall to the new world | Adrift in space; The loading fall; The fall to the new world; Volume Two: "Powerless" |
| | **Chapter One, "Reborn":** the whole chapter | |
| 1 | The town and the lab | "That's the only one that's coming" (at the kitchen table) |
| 2 | Lily's tour and Peter's shop | "NO!"; Out of town |
| 3 | Laying low at the barn | |
| 4 | Everyone else's new power wakes | |
| 5 | Tomas's warning and the first night they come | |
| 6 | The call and the tracker | The tracker |
| 7 | The ship | |
| 8 | The Navigator | Behind the glass |
| 9 | The Director, at Noonday's gate | |
| 10 | Noonday's locked room | Under Noonday |
| 11 | The run | The door that shuts from the inside |
| | **Chapter Two, "Truth and Consequences"** | |
| 12 | Peter's lamp and the crash site | |
| 13 | Claire and Peter | The bell |
| 14 | Supper at Guynorman's | "Get out of my house!" |
| 15 | Three quiet nights | |
| 16 | Under his kitchen | |
| 17 | He comes to town | "Is she in?"; "She'll be home." |
| 18 | The lighthouse with no sea | It's morning |
| 19 | The nine come home | The nine of them; Hugh's tunnel |
| 20 | The three masts | |
| 21 | He comes for the light | "Come down, love."; "You're over there." |
| 22 | The last night | "Up you get. Home."; "Not that way"; "I had supper on" |
| 23 | Supper in the barn | What he held |
| 24 | Stopping the flare | |

A world whose players had landed before the first town was added has no Chapter One, and lines 1 to 11 stay ○ there. In such a world the Director is met on line 24.
What the buttons on those lines do. (One that takes somebody where nobody has been yet has the land there made first, up to a minute in a new
world: the answer says so, everyone plays on, and they go by themselves once it is there.)

| Row | What it does |
| --- | --- |
| **New world** | Who has crossed, who is falling, whether newcomers come down into it, and whether its End's way out is set down, and what its generation leaves out (`config/heroesevolved-new-world.toml`). **Cross selected now** (power torn out and kept on record, ender chest left behind, the fall; a held player leaves the hole this way; the land they come down on is made first, up to a minute in a brand new world, and they fall by themselves once it is there), **Bring End pieces down round selected** (three, with Aerolite), **Visit the new world (nothing taken)**, **Allow old powers for those who crossed** and **Bar old powers again** (testing), **Undo selected's crossing** (ender chest and power back, to the old world's spawn), **Selected carries the sword's shards** and **Nobody carries the shards** (who [Worldwalking](worldwalking.md) sleeps and wakes in: by itself, the player who had Space-Time; the row says whether it sleeps or is awake, and how long until the dawn it wakes at; it can't be moved out of someone it has woken in; two of their hearts are steel while they carry them. **Cross selected now** or the **Black hole** row gives them to someone with Space-Time when nobody carries them yet, and undoing that crossing takes them back), and **Dirt and blood on selected: on / off** (the fall's, which wears off in a day by itself); for the [door of Peter's shop](worldwalking.md#the-shop-door): **Selected knows the shop's door: yes / no**, **Hand selected the hilt** (every other one falls apart) and **Shut selected's door** (the row says whose stands, and for how long yet); **End every fall** makes every one still in the sky strike where it is. From chat: `/heroesevolved newworld status, cross [player], debris [player], visit [player], oldpowers allow\|bar, undo [player], bearer [player], nobearer, grime [player], knowsdoor [player], hilt [player], shutdoor [player], land, generation` ([the-new-world.md](the-new-world.md)). |
| **Volume Two: "Reborn" and "Truth and Consequences"** | How far the world's one story is ([the-new-world.md](the-new-world.md#what-to-do-next)): the beat, how long it has been there, who it waits for and who of them isn't in the town. **Next beat**, **Back a beat** and **Back to its start** move it for everyone (nobody is paid twice). **Stop waiting for selected** and **Wait for selected again** are for someone who stops playing, and **Stop waiting for whoever is away** does it for everyone offline. **Get past the kitchen table** and **On to the tour's next stop** go on as if a scene had been played (the second puts Lily there, with whoever is walking with her; in Peter's shop it ends his scene). **Give selected a radio of his** and **Give selected Lily's tracker** are for ones that were lost. **The girders fall, or are down at once**, **Run for the barn, or be there at once** and **They reach for the tracker, or it goes off** each start that scene where the players stand, or end it at once if it is playing. **Peter has been to the barn** goes on as if the first night had passed, and **Guynorman calls for help** starts the call on the radio without waiting for the fourth morning. **Tomas opens the ship, or it is open at once** sends him to it, or opens her if he is already on his way or isn't there. **On with the ship's cold room** goes on a step in her last hold: Lily taken, then the Navigator beaten for the story, then the three men out and what they know. **On past the Director, the locked room, or its film** goes on a step at Noonday: he is out of the way (nobody is given his Glass), then the way down opens, then its film is over. **On with the run and the iron door** goes on a step up the tower, or ends the film of the door. **Give selected the survey man's pass** is for one that was lost. In Chapter Two, **Peter's lamp is lit, or they are after the smoke**, **The Endborn at the crash site are beaten, or Claire is found** and **The bell over Peter's door, or its film is over** go on a step from there to the reunion. **He throws them out of supper, or it is over** plays how supper ends for whoever is in Guynorman's kitchen, or ends it at once; **The three nights are over** opens his door; **They have read what he left** ends what is under his kitchen; **He comes to town, or it strikes six** begins the night he goes from door to door, or rings the bell for them. **Sunborn is taken, or they are up; then the nine are counted in** puts whoever has Sunborn under the lighthouse, then brings them up through its floor, and on the morning after ends the film of the nine. **The page is read, the masts are turned, or he lets go** goes on a step from the shopping list to the end of the third mast; **Peter sends them, or the last night goes one step on** goes on through the last night, a part at a time; **Wear selected out for two days, or they are rested at once** is for whoever held the shield; **Supper in the barn is over** ends it, or goes on as if it had been. **Let anyone past without the team** lets a group on without a power nobody on the server has. **Switch the story off or on**: off, the town stays as it is. "Cancel all events" leaves it alone. From chat: `/heroesevolved reborn status`, `beat <beat>`, `next`, `back`, `restart`, `without <name>` and `waitfor <name>` (they needn't be online), `whoisaway`, `switch`, `table`, `stop`, `girders`, `barn`, `night`, `call`, `tracker`, `anyone`, `ship`, `coldroom`, `lamp`, `crash`, `bell`, `supper`, `quiet`, `below`, `visits`, `lighthouse`, `masts`, `last`, `mends`, `lead [player]` (what their Journal says) |
| **First town** | Where the town everyone lands round is, how many have reached it, whether what is under its lab is still hidden, and where the barn is. **Go to the town** and **Go to the barn** take the selected player there; **Open what is under the lab** lets the sealed rooms be seen, dug into and entered, and **Hide it again** seals them; **Break the kitchen wall**, **Patch the kitchen wall** and **Make the kitchen wall whole** show the three states the story uses; **Selected hasn't been there yet** makes their tracker lead there again; **Unlock the general store** opens the shop that is shut, and **Lock the general store** shuts it. A world whose players had already landed when the first town was added has none, and the row says so. From chat: `/heroesevolved firsttown status, go [player], barn [player], open, hide, break, patch, mend, forget [player], unlock, lock` ([the-new-world.md](the-new-world.md#the-town-with-the-white-dome)) |
| **New powers waking** | Who has or is sure of each of the main four, who is marked, and a line for everyone it concerns ([who gets which](#who-gets-which-new-power)). For the selected player, once they have crossed: **Put their power to sleep in them now** (the one set for them, or else drawn by [the usual rules](the-new-world.md#a-new-power)), **Wake what sleeps in them now** (its scene), **Forget: begin again for them** (what sleeps is taken back and they are given one afresh; a power already awake stays). From chat: `/heroesevolved newworld power status`, `power sleep <player> [power]`, `power wake\|forget [player]` |
| **Nights in the new world** | Who is out there, when they first came, and what tonight brings. **The Endborn come for selected's group**, **The same, as on the first night**, **Tomas comes to warn them**, **One watches selected from far off**, **A monster with an old power near selected**, **Give selected a piece of fallen light**, **Give selected the button**, and **The first visit is still to come, or is behind them** (still to come: the First's short scene plays again before it, if a new power has woken in anybody, and then Tomas comes). **Send them all away:** everything out there goes. From chat: `/heroesevolved nights`. |
| **Dungeons** | Where the freighter, the lighthouse and the tunnel are, whether each is built, which room is open, what is left to fight in it and who is inside. **Go to the freighter** puts the selected player at her door (choosing her place and building her first if need be), **Build it here** stands her where they are, **Win this room** opens the gate of the room its party is in, **Start it again** makes her whole from the first room, and **Unseal and forget it** leaves her blocks as ordinary ones. **Strider**, **Hauler** and **Gifted Strider** put an Endborn in front of the selected player. **See her chart** stands the selected player in front of the wall in the Navigator's chart room (winning each room still shut on the way) and **Give its book** hands them the book of everyone's landings. The [lighthouse](the-lighthouse.md) has the same five of its own (**Go to the lighthouse** and so on), and **Turn its next mirror** turns the one on the floor they have reached. The [tunnel](the-nine-fourteen.md) has the five as well (**Go to the tunnel** and so on). **Send everyone out** puts everyone inside out at the door. From chat: `/heroesevolved dungeon status, go, build, open, reset, remove <name>, sendout, landfalls [go, book]` and `/heroesevolved endborn spawn <strider, hauler> [power] [rarity]` ([relics-and-dungeons.md](relics-and-dungeons.md)) |
| **Relay stations and Noonday** | The new world's own flare countdown ([meridian.md](meridian.md)): whether it has begun, the real time left and how many players know. **Go to a relay station** and **Go to Noonday** take the selected player near the nearest one of the world they are in, **Find the readings** does for them and their team what finding the book does, **Hits in a day** and **Hits in a minute** move the day (and let it land in a world whose countdown would hold until the story moves on; the second asks first), **Guards stand down** makes every guard forget everyone, **Start the countdown** starts it from the full two and a half weeks. **Strike the sun** has the light come and strike it now, for everyone in the new world (it stays struck); **Make the sun whole** takes that back, unless the story is past it or a countdown runs. Both are also with Lily's tour (line 2 of the story). In a world with Volume Two's story, Find the readings starts no clock before the story has brought them all to the date in Noonday's locked room; moving the story back past there takes back the countdown it began. **Stop the countdown** does, and forgets who knew (it asks first); someone still carrying the readings starts it again. From chat: `/heroesevolved meridian status, sun strike\|whole, standdown, goto relay\|noonday, countdown status\|found [player]\|in <hours>\|clear` |
| **Turning the flare** | What is done of it ([the-director.md](the-director.md)): Guynorman's town and whether he has a plan, how many masts are turned, whether the Director has been beaten (in Volume Two's story, on line 9: he comes out by himself once those the quest needs stand in Noonday's yard), and in a fight its phase, his health, the mirrors, his guards and who is under the dome (or how full both rings are). **Go to Guynorman**, **He has a plan**, **Power the nearest mast** (it has its Forge Energy, and only wants powers), **Turn the nearest mast**, **Turn every mast**, **Start the fight** (takes the selected player to the ring by day and raises the dome, whatever has been done), **Next stage** (his next phase, then his end, then both rings full), **Start the push** (past the Director), **Stop the fight**. **Forget the masts and the plan** forgets all of it, the Director's defeat too (it asks first); the countdown is Relay stations and Noonday's. From chat: `/heroesevolved turning status\|goto\|plan\|power\|mast\|masts\|start\|push\|next\|cast <move>\|stop\|reset` |

Scene availability still matters: a player already in another scene or a full encounter can refuse entry. Cancellation uses each scene's normal return path.

## Player

The player card shows their current power and whether it is awake, Power Level, Mastery, stamina, dimension and position,
and their class, skills learned and skill points free. Under **Skill trees / live** each tree they have (the power
they hold first, then any other power's tree with skills in it) shows its class, the points earned and where they came
from (Level, training, story notes, less any taken), the points spent and free, and every skill learned.
The buttons under the player's name jump to each part of the page.

| Section | Controls |
| --- | --- |
| **Power** | Choose a power with the arrows: the ten new ones, and Volume One's too where [they are allowed](#who-gets-which-new-power). **Give awake** replaces their power already awakened; **Dormant** assigns it without a scene; **Remove** takes it away. One player has each power: if somebody has the one you chose, the page says who, and both grant buttons ask **Let both have it?** first ([two with the same power](#two-players-with-the-same-power)). Once a player is given a new power, the one they had before is free to be given to someone else (a power removed on its own stays theirs to be given back until then). |
| **Move their power** | Gives this player's power to somebody who is online, for example when this player has stopped playing ([below](#moving-a-power)). |
| **New world power** | Who gets which of the new world's powers, before they cross or until theirs has woken ([below](#who-gets-which-new-power)). |
| **Level** | Adjust Power Level by one or jump to 1, 10, 15 or 20 (and 30 for a power of the new world). Grant 100, 1,000 or 10,000 Mastery. **Fresh day** lets today's everyday Mastery count in full again (the daily limit starts over); the line under it says how much of today still counts in full. **Awaken** starts a dormant power's scene. **Reset progress** returns them to Level 1 with zero Mastery. |
| **Class and skills** | Choose **Offense**, **Defense** or **Support** (free, as on the Build page; switching needs ten seconds out of combat). **Reset loadout** puts ability keys 1 to 8 back to their defaults. **Reset ranks** puts every move of their power back to Rank I. |
| **Skill points / give & take** | **+2 training** gives two training points for the power they hold; only two training points ever count, so it gives nothing once they have them. **Give 1 back** returns a point you took (only taken points can come back). **Take 1 point** / **Take 5** remove skill points from their total (up to 100). Skills already learned are kept, so their free points can show below zero until they earn more; a reset refunds against the smaller total. There is no way to give points beyond what Levels, training and story notes earn. |
| **Reset skill tree** | A full respec. Pick the tree with the first button (each tree they have, then **All trees**), then **Class: keep** or **Class: clear**, then **Reset tree…**. A red line says what will happen (how many skills come off and how many points come back) and asks for **Confirm reset** or **Back**. Every learned skill is refunded, ability keys 1 to 8 go back to their defaults (no key keeps a skill they lost), and every point earned from Levels, training and story notes stays, ready to spend again. The class stays unless you chose **Class: clear**. It ignores the ten-second combat wait the Build page's Respec has. For an offline player it waits for their login. |
| **Who they've met** | For somebody with Empathic Mimicry, **WHO THEY'VE MET / LIVE** lists every power they've ever learned from somebody, with the ones they're carrying first. The first button picks a power; **Meet somebody** puts it in their memory, as if they'd met somebody with it, and **Forget** takes it out again, and out of what they carry. For an offline player they wait for their login. |
| **Health & items** | Refill stamina, restore health and food, teleport to the player or bring them to you, including across dimensions. |
| **Open inventory** | Shows what this player carries and wears, baubles too, and lets you take any of it ([below](#opening-a-players-inventory)). |
| **God mode** | Toggles complete protection from damage and death, including the void. Saved through relogs and respawns; gold outline and player-list name while enabled. |
| **Free stamina, Reset cooldowns** | Unlimited stamina for them, and their ability cooldowns cleared. |
| **Body** | How the Formula and the strain stand with them. **Reset Formula** clears their body's Formula history: no tolerance, no wait between doses, and their blood order starts again ([The Formula](formula.md)). **Shanti: infect / worsen / cure** gives them the Shanti strain, moves it on a stage (the last stage takes their power if the server allows it), or cures it with the cure's protection. ([The Shanti strain](formula.md#the-shanti-strain)). **Cancel awakening** stops theirs. |
| **Journal** | How many of the Journal's objectives they have done. The first button picks one (a tick marks those done); **Complete** marks it done as if they had earned it, and **Complete all** does every open one with a single toast. Its quest in the Heroes Evolved FTB Quests chapter ticks with it. The reward is not paid: it waits in their Journal (or the quest book) to be claimed, once. For an offline player it waits for their login. The same as `/heroesevolved objectives complete <player> <id\|all>`. Also **Replay tips**, **Give civilian journal** (a random recovered notebook), **Give tuned radio** (a walkie-talkie on 101.10 FM) and **Remove from team**. |
| **Objectives: rewards and the tracker** | **Claim waiting** pays every reward they have waiting, and **Hide tracker** and **Show tracker** are for the one on their screen. **Forget every objective** forgets all they have done and claimed, so they can earn it again (it asks first). |
| **Eclipse armour** | **Fill** and **Half** set every worn piece's Corona. **Totality on or off** is the wearer's own key. **Drain their armour** empties it. |
| **Crossing, and the sword's shards** | Cross them now, undo it, choose who carries the shards, and the dirt and blood on them (the **New world** row above). |

### Opening a player's inventory

Select a player who is online, go to **Health & items** and press **Open inventory**. Theirs is above and yours is below.

| Part | What is in it |
| --- | --- |
| Top row | Their helmet, chestplate, leggings and boots, then the off hand |
| Middle | Their pack and hotbar |
| **Baubles** | Every ring, necklace, belt and other slot that Curios or Accessories gives them, each with its picture; point at one for its name. Slots only for looks come last. More than 30 slots go on a second page. Without either mod this part isn't there |
| **Yours** | Your own inventory |

- **Shift-click** takes a thing straight into your pack. Everything else works as in a chest: half a stack, one at a time, or
  dragging. A cursed piece comes off too.
- **Putting something back** works the same way. A slot for baubles only takes what its mod lets them wear there.
- These are their real items, wherever they are, in any world. What you take is gone from them at once. Nobody tells them.
- If they have a chest or a backpack open when you take something that doesn't stack, theirs is closed first, so that nothing
  in it is doubled.
- The server's log says who took or gave what, how many, and whose it was.
- It closes by itself when they die or leave. A player who is offline can't be opened, and neither can you yourself.
- In Spectator you can look but not take.
- **Back** (or Esc) returns to the admin menu.
- A backpack worn in the Backpacked or Traveler's Backpack mod's own slot isn't shown. One in their pack, or in a Curios or
  Accessories slot, is.

From chat: `/heroesevolved player <name> open_inventory`.

### Moving a power

When somebody has stopped playing, or two players want to swap, select whoever has the power, pick who gets it with the arrows
under **Move their power**, and press the red button. It says what will happen and asks first.

- **Whoever has the power can be offline.** Whoever gets it has to be online. It happens at once, not at anyone's login.
- The power goes as it is: awake if it was awake, asleep if it still slept. Both players keep their own Power Level and Mastery.
- **Whoever gets it loses the power they had,** and it is free for somebody else.
- **Whoever it was taken from gets another,** drawn for them like anyone's, once they are on their feet. They are told in chat.
- **Worldwalking takes the shards of the blade with it.** If whoever gets some other power was carrying the shards, nobody
  carries them any more, and the menu says so: set Worldwalking for somebody.
- One of Volume One's powers can't go to anybody unless [they are allowed](#who-gets-which-new-power), and one of the new ones
  can't go to somebody who hasn't fallen yet. The menu says which it was.
- Nothing ever moves by itself. If Chapter One still waits for the player who left, take them off its list on the Story page.

From chat: `/heroesevolved power move <from> <to>`.

### Two players with the same power

One player has each power, unless an admin says otherwise. Choose a power somebody already has, press **Give awake** or
**Dormant**, and answer **Yes: both**. Any number of players can have the same one this way.

- It is as much theirs as the first player's: it stays through logins and restarts, and removing or moving one player's leaves
  the others'. While anyone still has it, it isn't given to anybody else by chance.
- For an offline player it waits for their login, marked **shared**.
- **The story works the same.** A quest that needs a power needs one player who has it, so either will do. True Blue
  takes the nearest hand held out. The shards of the blade stay with one player: a second Worldwalker has the whole power,
  without the shards or the steel in their hearts.

From chat: `/heroesevolved power share <players> <power>`, with `dormant` at the end for one that sleeps. `power give` and
`power replace` still refuse a power somebody has.

### Offline players

Select an offline player to see what their saved file holds: power, Level, Mastery, stamina, class and where they
logged out. A gold line says the figures are saved ones.

Edits to an offline player **wait for their login**. Their saved file is never written; when they next join, every
waiting edit runs in the order it was made, exactly as if they had been online, and operators who are online are told.
After they join, the Player page shows **Applied at their last login** with each edit's result.

- **Waiting for login** lists each edit and who made it. **Cancel** drops one; **Cancel all waiting** drops them all.
  A newer Level, class, God mode or free-stamina choice replaces an older one still waiting; Mastery grants
  and skill tree resets add up (each applies in turn). **Reset progress** drops waiting Level and Mastery changes before it.
- Anything that needs them in the world (travel, opening their inventory, incidents near them, raids, and stopping
  something that is only theirs) is greyed out while they are offline. **Remove from team** and [everything about new world powers](#who-gets-which-new-power) act at once.
- A click that arrives just after they join is applied live, never queued for a login that already happened.
- God mode, free stamina, cooldowns, attention, tips, journal and radio wait for the login too. God mode and free stamina
  wait as the state the button shows, so two clicks never cancel each other out.

## Fights

Each boss with its phases and its moves. The same buttons are on the story's lines where the fight happens.

| Fight | Controls |
| --- | --- |
| **The Navigator and the ship; The lighthouse and its keeper; The 9:14 and the Signalman; Endborn, one at a time** | The **Dungeons** row above (new world). |
| **The Director** | The **Turning the flare** row above, from the fight to the push (new world). |
| **Guynorman, changed** | **Start** puts him in front of the selected player, wherever they stand. His part, his health, which blades he has left and what he is doing; **Next part**; each of his moves; **Break a blade**, **Wedge** the open split, **Dark** (the shield over the mirror grew) and **Stop**. Same as `/heroesevolved guynorman`. |
| **The run up the tower** | Moves Chapter One's last fight on, once the players are there (new world). |
| **Boss rematches** | For the selected player: how often they have beaten the End and renegades, and what that does to the next fight (a fifth more health and a tenth harder blows a win, up to five). **Reset to defaults** forgets them all. **Cancel all events** leaves it alone. |

## World

What comes round by itself. Pick a row on the left, then use its buttons on the right. A row that is running or waiting is
marked, and its card says whether stopping it affects the selected village or the whole server.

| Row | What it does |
| --- | --- |
| **Eclipse** | [That world's own](the-new-world.md#the-eclipse-here): when the next is, or what is under way. **First contact**, **Totality** (gives a new power to everyone there without one), **Put the next one at noon tomorrow**, **Ring of fire** and **Make the next one a ring of fire**. **Cancel event** ends it and brings powers back. From chat: `/heroesevolved newworld eclipse start\|totality\|ring [next]\|stop\|tomorrow\|status` |
| **Old builds, falling** | Every build marked to come along: whose, how big, when it was last copied, whether it has come down ([falling-builds.md](falling-builds.md)). **Mark corners on / off (selected)** lets the selected admin's empty hand set a box's corners; saving it needs the command, `/heroesevolved builds save <name> <player>`. A box can be any size. **Copy every build now** (whole world; it also happens whenever anyone goes to the End). **Show selected the builds in space**. **Drop a build near selected (test)** leaves a real crater and a real wreck, and doesn't count as having come down. **Call off what is falling** does so for every build still in the sky (they come later); one that has struck is finished. |
| **Import old builds** | Reads an old world's folder and brings its builds here, to fall near whoever they belong to ([below](#importing-old-builds)). |
| **Pieces of the End** | Brings three down round the selected player, with Aerolite. |
| **Nights in the new world** | As on line 5 of the story, with every button. |
| **Town shops and police** | For the new world's [towns](the-new-world.md#towns). **Fill every post** (a keeper in each empty shop and an officer at each empty place at the station now, instead of the next day), **Lay a street** (the nearest town starts on its next lane, with lots to build on). Its status gives how many shops are kept and how many officers are on duty. **Forgive everyone:** nobody is wanted for hurting a townsperson, and every officer holsters their gun. |
| **The first town** | **Go to the town**, **Go to the barn**, and the general store unlocked or locked. |
| **Force fields** | What stands and whose it is, and how the story's two walls are ([force-field.md](force-field.md)). For the selected player: a generator and all its coils, a full level 5 one, or the nearest wall down as if the beam had broken it. For everyone: every player's wall down, every broken wall allowed up again, and **the ship's** and **Noonday's** wall torn or whole again (those two are on lines 7 and 9 of the story as well). From chat: `/heroesevolved fields status`, `give`, `full`, `down`, `alldown`, `mend`, `ship`, `noonday`. |
| **It begins with the fall** | For a world made before this update: from then on it begins as a new one does, and everyone who hasn't crossed falls into the new world, those online at once. Their old power and ender chest stay behind; what they carry comes with them. There is no way to take it back for everyone at once. A world made since begins so already. |
| **Look round, no crossing** | Takes the selected player to the new world with nothing taken from them. **Bring here**, on the Player page, fetches them again. |

**Holes in the clouds** tears the clouds over the selected player as a flight, a shot or a blast would ([cloud-holes.md](cloud-holes.md)), and **Fill every hole** closes
them. **Town population**, **Mayors and statues** and **Travellers on the road** work on the town nearest the selected player, or a road near them: settle
newcomers, send a migrant, found a town or forget one ([How many live there](village-growth.md#how-many-live-there)); appoint a mayor, thank a hero, raise a
statue ([lasting-consequences.md](lasting-consequences.md)); send a pedlar, a healer, a caravan, refugees or a wanderer ([Travellers](travellers.md)).
The same from chat: `/heroesevolved village population [settle\|migrate\|arrive\|turnback]`, `village found\|forget` and `/heroesevolved travel <kind>`.

### Importing old builds

Pick **Import old builds**. It lists the worlds it can read: in singleplayer every other world you have, on a server those whose folder
stands beside this world's.

1. **Look in "(the world)"** finds what an admin marked there, and every home somebody has a bed in. Its status names each with its
   owner and its size. The row is marked while there is something to bring.
2. **Bring all found**, or **Bring (one)**. It is read from the old world's files, which are never changed, and falls near its
   owner a minute or so after they are on their feet in the new world, or after you bring it if they already are.

Putting the folder in place, bringing something nobody marked, and changing whose a build is:
[falling-builds.md](falling-builds.md#for-admins-bringing-builds-from-an-old-world).

## Powers

### Who gets which new power

**Who gets which** is on the Powers page, and on the Player page. It decides which of [the new world's powers](the-new-world.md#a-new-power) the selected player gets, whether they are online or not, before
anyone has crossed or after. It acts at once and is saved with the world.

The line at the top says what is **set** for them, whether they are a **priority player**, what was **drawn** for them, and
whether it has **woken**.

| Button | What it does |
| --- | --- |
| A power (all ten) | Sets it for them, and lights up. It beats the marks, the usual order, and the rule about powers too close to the old one. One player has each: setting it for somebody else moves it, and the menu says whose it was. If it was already asleep in somebody, it leaves them and they are given another. |
| **Worldwalking** | The same, and the blade's shards go to that player. |
| **Priority** / **Unmark** | Marks them, up to four players. The main four (Worldwalking, Redshift, Aurora, Sunborn, in that order) are dealt to the marked before anyone else. Marked late, they are given one that still sleeps in somebody unmarked. |
| **Clear** | Nothing is set for them any more, and they aren't marked. A power already asleep in them stays. |
| **Clear all** | The same for every player. |

- **Whoever carries the sword's pieces counts as one of the four** without a mark, because Worldwalking is theirs. In a new world that is
  the first of you to join it. Mark four others and the menu says that one of them will miss out. Set Worldwalking for somebody else
  before it wakes and the pieces go to them.
- **Once a player's power has woken, it is theirs:** the menu refuses to change it here and says so. On the Player page you can
  [move it to somebody else](#moving-a-power), [let two players have it](#two-players-with-the-same-power) or remove it.
- Setting a power doesn't hurry it. Whoever crossed with a power has theirs a few seconds after they are on their feet, and
  whoever had none still waits for the Eclipse. **Put their power to sleep in them now** under **New powers waking** skips the wait.

From chat, with the name of anyone the server knows: `/heroesevolved newworld power set <player> <power>`,
`power mark|unmark|clear <player>`, `power clearall`, and `power status` for all of it in a list.

### Fighting and single powers

| Row | What it does |
| --- | --- |
| **Class Supers** | Cast the selected player's class Super (no stamina or wait; Offense still needs a foe in front of them), or ready it again. **Stop their Super** ends it, and held foes are let go. Also `/heroesevolved ultimate list`, `cast [player] [mechanic]`, `stop [player]` and `reset [player]`. |
| **True Blue** | Plays it for the selected player with the nearest partner whose power fits, clears its cooldown, or switches it off or on for them. **Stop their combo** breaks it ([power-combos.md](power-combos.md)). |
| **Time fields** | Every running field, whose it is and how slow. **Between Seconds** and **Freeze** run one round the selected player, power or not. **End their fields** ends theirs. |
| **The Other You** | **Split** tears a second body out of the selected player for a while. **Fold them back into one** ends it, handing over what it mined. |
| **Relics: found again** | World-wide, with or without a player selected: lets the Haitian's necklace, Hiro's sword, the Ship's Compass, the Lighthouse Lens and the Red Signal Lamp be found again in this world (for a relic deleted by a command); one already out stays out there. The Checks on the Server page say where each stands ([One of a kind](relics.md)). It asks first. |
| **Carried homes** | Heavyweight: Who has their own home up off the ground, how big it is and where it stood, and how many are in nobody's hands (a server stopped while one was up). **Put selected's home back** and **Put every home back**. Nothing is lost: it stands where it stood, with everything in it. |
| **Shade: covered lights** | How many shadows the selected [Shade](shade.md) has at home, whether they are in Turnabout, Shadowless or under the ground, and how many lights are covered, dusks made and players under the ground on the whole server. **Selected: shadows home, Turnabout ready** (every shadow sent out comes back and the meter is full), **Selected: Shadowless** (their shadow gets up and goes; it comes back by itself), **Selected: up out of the ground**. **Give every light back** opens every covered light, lifts every made dark and stands everyone up. Covered lights are never broken: each opens again by itself after 30 seconds. |
| **Overgrowth gardens** | How many plants stand, how many are ripe, who planted them, and who has gone wild or turned to wood. For the selected player: **Ripen** everything, **Fill** the bark, send them **Wild** at once, **Open** the wood they are shut in, and **Clear** their plants. **Clear every garden** does that for everybody's. The same from chat: `/heroesevolved garden`. |
| **Old things (Entropy)** | How many bodies, stretches of ground and holes in walls are old right now. **Fill selected's arms** gives an Entropy every streak back. **Age every foe within 10 blocks of selected** makes everything on them old at once. **Take the age off everything** does so on the whole server; a wall that has already fallen comes back within 20 seconds. |
| **Bodies out (Duplication)** | How many players have others of themselves out, how many bodies that is, how many Full Houses are open and how many are left at home. **Everyone of selected steps out** steps out as many more of the selected player as their hearts and Level allow. **Selected: Full House ready** fills it. **Everybody folded home**, for the whole server, folds in every body that is out; anyone left at home for good stays there. |
| **Lies (Mirage)** | How many lies are being told and how many buildings are hidden right now, and how many shimmers the selected [Mirage](mirage.md) has at home. **Shimmers home, Heatstroke ready** gives them all back and fills the meter, **Only Light** breaks their heat at once, and **Touch them** brings them back from it. **Take every lie back** ends every lie on the server and shows every hidden building again. No block is ever changed by any of them. |

**Volume One's powers** says whether anyone may be given one of the eighteen old ones. Nobody may, unless you press **Allow**: then they
are on the Player page's list of powers as well. It is for testing. **Bar** puts it back, and takes none away.

## Server

### Switching events on and off

**Events: new world** says which events may start by themselves. Each button switches one (**Travellers: off > on**), **Turn all off** does
them all at once, and **Reset to defaults** puts them back. Changes are saved to the config file at once.

- **On by default:** the Eclipse, the Endborn's nights and Fallen light.
- **Off by default:** Awakenings, Gifted raiders and Travellers ([what they are](the-new-world.md#what-can-be-switched-on)).
- A switched-off event's own row begins with **SWITCHED OFF**. Its start buttons still work.
- Switching one off starts nothing new. What is already under way runs on until its own row stops it.

`/heroesevolved events` lists every switch. `events new_world <event> on|off`, `events new_world all off` and
`events new_world defaults` change them. In the config file they are under `events.newWorld`.

### Settings, upkeep and stopping

| Row | What it does |
| --- | --- |
| **Cutscenes: on or off** | One button for each: on, or off. (Each one's own switch is beside it on the Story page.) Off, the story goes on without showing it: what it tells still happens (they still land, and come round straight after the strike). **Show** on the Story page still plays one that is off. Saved to the config file. **Reset to defaults**: all on. Cancel all events leaves it alone. Also `/heroesevolved cutscene [on\|off <scene>\|defaults]`. |
| **Mob scaling** | **Scaling: on > off**, and **Strength** one step down or up (0.25 to 2). Its status gives the numbers at Levels 10 and 20 and what a monster appearing near the selected player would get now. Saved to the config file; reaches mobs that appear afterwards ([Monsters keep pace](progression.md#monsters-keep-pace)). **Reset to defaults**: on, strength 1. Cancel all events leaves it alone. Also `/heroesevolved mobscaling [on\|off\|strength <0-2>\|defaults\|near <player>\|look]`. |
| **Time field settings** | How big fields of slowed time are and whom they catch, for the whole server. **Reset to defaults** puts them back. |
| **Checks** | The selected dimension, server tick and clocks, queued incidents, sieges, turning villagers, meteors, distress calls, the radio, coats and suits, and where each one-of-a-kind relic stands. |
| **Duplicate towns** | Villages that were made into two towns, and why one may still be waiting. **Merge now** makes each one town again; it asks first. |
| **Discord link** | **Update now** sends the player count to Discord again; **Reconnect** logs the bot in afresh after the token or its permissions are fixed. It reads **CONNECTED** or **NOT CONNECTED** and says what the bot's status and channel show, or what Discord refused ([Players online, in Discord](discord.md)). Empty `botToken` in `config/heroesevolved-discord.toml` to switch it off. Also `/heroesevolved discord [update\|reconnect]`. |
| **Stop everything** | **Cancel all events:** server-wide cleanup: world events, queued incidents, vanilla raids (including villages with nobody nearby), active stories and awakenings, and every player's running Super, combo, time field and other self. Everyone stays where they stand. It takes no progress away: objectives and Eclipse armour charge stay as they are, and so do the new world's masts, Guynorman's plan, the Director's defeat and the countdown; use each row's own button to reset those. It asks first. |

Cancellation does not reverse terrain damage, remove established guardians or surviving raiders, or disable future
automatic event scheduling. Village growth and expansion tools are managed separately.

## Commands

Every command of the mod that you may use, read from the running server, with a box to filter them. Click one to open it
in chat, replace its placeholders and send it. A command runs as you, where you stand; the selected player isn't its
target unless you name them. Every command has kept its old name.

## From chat

Everything on the Player page also works from chat, for online and offline players alike:

| Command | Does |
| --- | --- |
| `/heroesevolved player <name or UUID> <action> [input]` | Any player action of the menu, such as `set_level 10`, `add_mastery 1000`, `give_power phasing` (`give_power phasing shared` if somebody has it already), `give_dormant_power heroesevolved:cryokinesis`, `move_power <who gets it>`, `set_class defense`, `reset_skill_tree` (the power they hold), `reset_skill_tree pyrokinesis`, `reset_skill_tree all clear_class` (every tree and the class), `respec_skills` (the same as `reset_skill_tree`), `reset_loadout`, `add_training`, `reset_ranks`, `take_skill_points 3` (a negative number gives taken points back), `mimic_set_level superspeed 6`, `mimic_set_reset superspeed`, `mimic_set_reset_tree superspeed` (an empath's copied set), `toggle_god_mode on`, `toggle_unlimited_energy off`. Applied at once, or waiting for an offline player's login. |
| `/heroesevolved power move <from> <to>` | [Moves a power](#moving-a-power) from a player, online or not, to one who is online. |
| `/heroesevolved power share <players> <power> [dormant]` | Gives a power to players [whoever else has it](#two-players-with-the-same-power). |
| `/heroesevolved offline list [name]` | What is waiting, for everyone or one player, numbered. |
| `/heroesevolved offline cancel <name> [number or all]` | Drops one waiting edit, or all of them. |
| `/heroesevolved offline find <text>` | Online and offline players whose name or UUID contains the text, with when they were last saved. |

Any other `/heroesevolved` command that names a single player (`power give`, `power level`, `stamina unlimited`,
`ultimate super set` and so on) also accepts an offline player's name: the command waits and runs as typed, at the
permission level you typed it with, when they join. A command naming several players at once is refused while one of
them is offline. A name the server has never seen is refused, so a typo never queues anything.
