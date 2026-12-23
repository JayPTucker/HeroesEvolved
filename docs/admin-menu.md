# The admin console

Press the admin key (O by default), or run `/heroesevolved admin`. Permission level 2 is required. Every button is
checked again on the server and every change is logged. The result stays at the bottom of the console; hover it to read
a long message. State refreshes every two seconds, and **Refresh** updates it immediately.

Choose a player on the left. Online players come first; players who are offline follow, marked **○** (with **+n**
when edits are waiting for them). Type part of a name or UUID into the box above the list to find someone; offline
players come from the world's saved player files. Their name stays in the footer so it is clear who receives a power,
travels, or becomes the centre of an event. Scroll the player list independently from the page. The console fits smaller windows
and larger GUI scales: scroll the main page, or use Page Up / Page Down, to reach its remaining controls.

## Players

The player card shows their current power and whether it is awake, Power Level, Mastery, stamina, dimension and position,
and their class, skills learned and skill points free. Under **Skill trees / live** each tree they have (the power
they hold first, then any other power's tree with skills in it) shows its class, the points earned and where they came
from (Level, training, story notes, less any taken), the points spent and free, and every skill learned.

| Section | Controls |
| --- | --- |
| Power assignment | Choose a power with the arrows. **Give awake** replaces their power already awakened; **Dormant** assigns it without a scene; **Remove** takes it away. Both grant options respect unique ownership, and once a player is given a new power, the one they had before is free to be given to someone else (a power removed on its own stays theirs to be given back until then). |
| New world power (2.0) | Who gets which of the new world's powers, before they cross or until theirs has woken: [below](#who-gets-which-new-power). |
| Progression | Adjust Power Level by one or jump to 1, 10, 15 or 20 (and 30 for a power of the new world). Grant 100, 1,000 or 10,000 Mastery. **Fresh day** lets today's everyday Mastery count in full again (the daily limit starts over); the line under it says how much of today still counts in full. **Awaken** starts a dormant power's scene. **Reset progress** returns them to Level 1 with zero Mastery. |
| Class and skills | Choose **Offense**, **Defense** or **Support** (free, as on the Build page; switching needs ten seconds out of combat). **Reset loadout** puts ability keys 1 to 8 back to their defaults. **Reset ranks** puts every move of their power back to Rank I. |
| Skill points / give & take | **+2 training** gives two training points for the power they hold; only two training points ever count, so it gives nothing once they have them. **Give 1 back** returns a point you took (only taken points can come back). **Take 1 point** / **Take 5** remove skill points from their total (up to 100). Skills already learned are kept, so their free points can show below zero until they earn more; a reset refunds against the smaller total. There is no way to give points beyond what Levels, training and story notes earn. |
| Reset skill tree | A full respec. Pick the tree with the first button (each tree they have, then **All trees**), then **Class: keep** or **Class: clear**, then **Reset tree…**. A red line says what will happen (how many skills come off and how many points come back) and asks for **Confirm reset** or **Back**. Every learned skill is refunded, ability keys 1 to 8 go back to their defaults (no key keeps a skill they lost), and every point earned from Levels, training and story notes stays, ready to spend again. The class stays unless you chose **Class: clear**. It ignores the ten-second combat wait the Build page's Respec has. For an offline player it waits for their login. |
| Mimicry sets | For an Empathic Mimic, **MIMICRY SETS / LIVE** lists every power they have copied (carried first): its Set Level (never past their own Power Level), Mastery and what the next Set Level needs, skill points spent of its total, and its class. The first button picks a set; **Set Lv -1** and **Set Lv +1** move it a Set Level, **Reset tree** refunds its skills and class (its Set Level stays), and **Reset set** takes it back to Set Level 1 with an empty tree and no class. For an offline player they wait for their login. |
| Objectives / quests | How many of the Journal's objectives they have done. The first button picks one (a tick marks those done); **Complete** marks it done as if they had earned it, and **Complete all** does every open one with a single toast. Its quest in the Heroes Evolved FTB Quests chapter ticks with it. The reward is not paid: it waits in their Journal (or the quest book) to be claimed, once. For an offline player it waits for their login. The same as `/heroesevolved objectives complete <player> <id\|all>`. |
| Recovery and travel | Refill stamina, restore health and food, teleport to the player or bring them to you, including across dimensions. |

### Who gets which new power

**New world power (2.0)** is on the Players page, and on the Story page under **New powers waking (2.0)**. It decides which
of [the new world's powers](the-new-world.md#a-new-power) the selected player gets, whether they are online or not, before
anyone has crossed or after. It acts at once and is saved with the world.

The line at the top says what is **set** for them, whether they are a **priority player**, what was **drawn** for them, and
whether it has **woken**.

| Button | What it does |
| --- | --- |
| A power (all eight) | Sets it for them, and lights up. It beats the marks, the usual order, and the rule about powers too close to the old one. One player has each: setting it for somebody else moves it, and the console says whose it was. If it was already asleep in somebody, it leaves them and they are given another. |
| **Worldwalking** | The same, and the blade's shards go to that player, whoever had Space-Time and whoever makes the last cut. |
| **Priority** / **Unmark** | Marks them, up to four players. The main four (Worldwalking, Redshift, Aurora, Sunborn) are dealt to the marked before anyone else. Marked late, they are given one that still sleeps in somebody unmarked. |
| **Clear** | Nothing is set for them any more, and they aren't marked. A power already asleep in them stays. |
| **Clear all** | The same for every player. |

- **Whoever had Space-Time counts as one of the four** without a mark, because Worldwalking is theirs. Mark four others and
  the console says that one of them will miss out. Set another power for the Space-Time player and the shards go to whoever
  strikes the last blow, or to whomever you set Worldwalking for.
- **Once a player's power has woken, it is theirs:** the console refuses to change it and says so. Remove the power on this
  page first if you mean to.
- Setting a power doesn't hurry it. Whoever crossed with a power has theirs a few seconds after they are on their feet, and
  whoever had none still waits for the Eclipse. **Put their power to sleep in them now** on the Story page skips the wait.

From chat, with the name of anyone the server knows: `/heroesevolved newworld power set <player> <power>`,
`power mark|unmark|clear <player>`, `power clearall`, and `power status` for all of it in a list.

### Offline players

Select an offline player to see what their saved file holds: power, Level, Mastery, stamina, class and where they
logged out. A gold line says the figures are saved ones.

Edits to an offline player **wait for their login**. Their saved file is never written; when they next join, every
waiting edit runs in the order it was made, exactly as if they had been online, and operators who are online are told.
After they join, the Players page shows **Applied at their last login** with each edit's result.

- **Waiting for login** lists each edit and who made it. **Cancel** drops one; **Cancel all waiting** drops them all.
  A newer Level, class, attention, God mode or free-stamina choice replaces an older one still waiting; Mastery grants
  and skill tree resets add up (each applies in turn). **Reset progress** drops waiting Level and Mastery changes before it.
- Anything that needs them in the world (travel, meltdowns and incidents near them, Sylar fights, raids) is greyed
  out while they are offline. **Remove from team** and [everything about new world powers](#who-gets-which-new-power) act at once.
- A click that arrives just after they join is applied live, never queued for a login that already happened.

## Events

Pick an event on the left, then use its controls on the right. An asterisk and **ACTIVE / QUEUED** identify a running
event or a queued start. The card gives its current status and states whether cancellation affects the selected village
or the whole server. Scroll the event list to find more entries on a small screen; scroll the details to reach controls.

| Event | Manual start options | Cancel |
| --- | --- | --- |
| Eclipse | First contact or immediate totality | Ends the server's Eclipse and restores powers. |
| Blackout (totality) | Send a wave (cracks open near the selected player, totality or not), Ring the bells, or Light returns (the dark's things burn or sink and every power surges back) | Calls off this totality's waves and unmakes everything the blackout brought; the Eclipse runs on. |
| Villager meltdown | 60 seconds, 20 seconds, or find a village using the configured incident range | Ends all live meltdowns and queued meltdown starts; clears the delayed Eclipse meltdown. |
| Village awakenings | Random gift, hostile renegade or friendly awakening; **Mark now** closes the nearest renegade's Mark on a villager; **Bring back** reaches the nearest renegade or Company asset for the selected player | Stops all sieges, in-progress turns and queued awakenings, and sends guardians answering other villages' calls home. Existing guardians and surviving hostile mobs remain. |
| Overload storms | Wildfire, Supercell or Blizzard in a nearby villager; **Find village** queues a random storm farther away | Ends all overloads and queued overload starts without declaring a victory or failure. |
| Starfall shower | Start the shower in the Overworld, whatever the time | Stops the shower, live meteors and queued great meteors. A naturally scheduled shower stays off for the rest of that night; future nights still work. |
| Falling meteors | Falling star nearby, great meteor at the selected player's location, or find a village for a great meteor | Cancels all falling and queued meteors. To stop further scheduled stars too, cancel the Starfall shower. |
| Class Ultimates | Cast the selected player's class Ultimate (no stamina or wait; Offense still needs a foe in front of them), or ready it again | Stops the selected player's Ultimate, or every Ultimate playing when no player is selected; held foes are let go. Also `/heroesevolved ultimate list`, `cast [player] [mechanic]`, `stop [player]` and `reset [player]`. |
| Village raid | Starts at a loaded village bell within 64 blocks of the selected player | Stops the raid at their position or nearby bell. Surviving raiders remain. |
| Company operations | Investigator, prisoner convoy, home raid, or **Bring the taken** (the first person the Company took comes for the selected player as one of its own) | Recalls all operations, releases prisoners and clears queued investigations. Attention, the taken and future automatic scheduling remain (`/heroesevolved company taken release` frees the taken). |
| Travellers on the road | A pedlar, healer, caravan, refugees, a fugitive or a wanderer on a road near the selected player, headed for a village near them ([Travellers](travellers.md)) | Sends every party on its way and calls off their pursuits. Also `/heroesevolved travel <kind>` and `travel clear`. |
| Town population | **Settle newcomers** (everyone from elsewhere near the nearest town's bell moves in now), **Send a migrant** (someone from the busiest town near it sets out for it, due at once), **Arrive now** (everyone on the road comes into their town wherever it is loaded), **Found a town** (makes one of the nearest bell, even a player's own), **Forget this town** (makes a home again of one that was never generated). It works on the towns of whichever world the selected player is in. Its status gives the nearest town's people, beds, newcomers and who is on the way ([How many live there](village-growth.md#how-many-live-there)) | Turns everyone on the road back to the town they left. Also `/heroesevolved village population [settle\|migrate\|arrive\|turnback]` and `/heroesevolved village found\|forget`. |
| Town shops, police and streets | For the new world's [towns](the-new-world.md#towns). **Fill every post** (a keeper in each empty shop and an officer at each empty place at the station now, instead of the next day), **Lay a street** (the nearest town starts on its next lane, with lots to build on). Its status gives how many shops are kept and how many officers are on duty | Forgives everyone who hurt a townsperson, and every officer holsters their gun. |
| Discord link (a tool row) | **Update now** sends the player count to Discord again; **Reconnect** logs the bot in afresh after the token or its permissions are fixed. It reads **CONNECTED** or **NOT CONNECTED** and says what the bot's status and channel show, or what Discord refused ([Players online, in Discord](discord.md)) | Nothing to cancel: empty `botToken` in `config/heroesevolved-discord.toml` to switch it off. Also `/heroesevolved discord [update\|reconnect]`. |
| Boss rematches (a settings row) | For the selected player: how often they have beaten the Wither, the End, Sylar in his Collection and renegades, and what that does to the next fight (a fifth more health and a tenth harder blows a win, up to five). **Wither +1**, **End +1**, **Sylar +1** and **Renegades +1** count one more win; **Reset to defaults** forgets them all. **Cancel all events** leaves it alone. |
| Cutscenes | **Play** any of the story's twelve for the selected player, wherever they are: The Last Day's ending, Sylar steps into the stopped second, The butterfly effect, Claire taken, Sylar's death, Adrift in space, The fall to the new world, Volume Two: "Powerless" (the title after the strike, by itself), Dragged into the End portal, The Dragon speaks (with Volume One: "Unsealed"), Volume One: "103 Years Ago..." (Chapter Three, over the way back) and Volume One: "Fight or Flight" (Chapter Four, over Claire's fight), or **The whole ending** (his death, space and the fall with its title, one after another). It is only a showing: nothing in it counts, nothing is saved, and they come back to where they stood with everything they had. Its status says what is on and how far in. It says why when it can't: they are dead, in another scene, or Odessa or the Ossuary is in use | Stops it and brings them back; with nobody selected, stops everyone's. Also `/heroesevolved cutscene [list\|play <scene> [player]\|stop [player]\|stopall]`. The chapters' titles are shown once to each player: `/heroesevolved cutscene again [player]` lets them come up for real again. |
| Cutscenes: on or off (a settings row) | One button for each of the twelve: on, or off. Off, the story goes on without showing it: what it tells still happens (Sylar still turns on everyone at the stab, the hole still opens, Claire is still taken, they still land, and come round straight after the strike, the moment and the Wither's fight begin at once). **Play** above still shows one that is off. Saved to the config file | **Reset to defaults**: all on. Cancel all events leaves it alone. Also `/heroesevolved cutscene [on\|off <scene>\|defaults]`. |
| Mob scaling (a settings row) | **Scaling: on > off**, and **Strength** one step down or up (0.25 to 2). Its status gives the numbers at Levels 10 and 20 and what a monster appearing near the selected player would get now. Saved to the config file; reaches mobs that appear afterwards ([Monsters keep pace](progression.md#monsters-keep-pace)) | **Reset to defaults**: on, strength 1. Cancel all events leaves it alone. Also `/heroesevolved mobscaling [on\|off\|strength <0-2>\|defaults\|near <player>\|look]`. |

### Switching the old world's events off

The first two rows, **Events: old world** and **Events: new world**, say which of 1.0's events may start by themselves in
each world. Each button switches one (**The Company: on > off**), **Turn all off** does the whole world at once, and
**Reset to defaults** puts them back: all on in the old world, and in the new one only its Eclipse. Changes are saved to the config
file at once.

- **Old world:** Eclipse, Blackout, Meltdowns, Awakenings and storms, Starfall, The Company, Gifted raiders,
  Wither-touched, Travellers, Isaac's paintings and Sylar.
- **New world:** only its own Eclipse (on by default), Awakenings and storms, Gifted raiders and Travellers have a switch.
  The rest never happen there
  ([The new world](the-new-world.md#what-stays-in-the-old-world)).
- A switched-off event's own row begins with **SWITCHED OFF**. Its start buttons still work, except Sylar's: his switch
  stops him altogether.
- Switching one off starts nothing new. What is already under way runs on until its own row cancels it.

`/heroesevolved events` lists every switch. `events old_world <event> on|off`, `events new_world <event> on|off`,
`events old_world all off` and `events old_world defaults` change them. In the config file they are under
`events.oldWorld` and `events.newWorld`; Starfall, the Company and Sylar keep their older lines (`meteors.showers`,
`company.notices`, `sylar.enabled`).

Nearby meltdown and overload starts need an eligible grown villager within 64 blocks. Village incident searches prefer
a loaded bell nearby, then search within the configured incident range (640 blocks by default). Queued incidents begin
when the village and its villagers are loaded; cancelling them releases their loading tickets before they can start.
Company convoys need a suitable loaded village and prisoner. Refused starts explain why in the footer.

## Story

| Scene | Controls |
| --- | --- |
| Sylar's Collection | Start a fight for the selected player and nearby companions; cancel sends every fighter home. **Advance story** moves the prisoner/list story one step. **Give Repair Ticket** gives the rematch item. |
| Sylar: too fast | The selected player's drain record (when he comes for them, or the Level he took them from) and what is running. **Drain now** sends him to them at once as a Company agent, alone or not (they must be above `sylar.drainToLevel`); **Due now** makes them due, and he still waits until they are home and alone; **Forget record** lets him come again. Cancel lets go before anything is taken ([sylar.md](sylar.md#too-fast)). |
| The Last Day | Enrol the selected player, or cancel their participation and wake them in the bunker. **Jump all to pods** skips the shared day to everyone being sealed in their cryopods, then plays the blast and waking. It also works while the city is being prepared. |
| The way back (time travel) | **Start trip** takes the selected player into the past as if they held Hiro's sword and pressed Freeze: it skips the sword, the quiet moment, the first-time rule and the need for Space-Time, but the city must be free. Their allies (or two players at random) are warned and may crouch to stay. **Vibe vision** shows the selected player the Vibe owner's vision of the trip now, whether or not they have Vibe and even if they have seen it. **Reset** lets the world go back as if for the first time and lets the selected player see the vision again. **Next beat** moves the frozen moment on one step (the earlier visit appears, reaches for the sword, is thrown back, then the stab). After the stab the Space-Time owner holds the moment: **Slip the grip** slips it once (the city lurches and the frozen dust comes a block nearer), and **Lose the hold** makes it give out (time runs, the dust comes down the avenue, and everyone is home two seconds later). From the stab Sylar fights everyone ([sylar.md](sylar.md), "The second fight"): **Sylar: next phase** takes him to the next place, **Sylar: stagger** makes him reel (and refunds the holder a little), **Sylar: break his guard** puts him on one knee as if the party had worn his guard down, **Sylar: one hit left** pins him (he kneels, the holder's later self folds in and fades, a film of about 17 seconds, he folds away and comes back for Claire in the hall below and takes her, a film of about ten seconds, and then Peter's scene begins), **Knock fighters down** drops everyone but the holder to one knee, and **Lift everyone** stands them up; with no fight they say so. Cancel takes everyone in the past home and ends a vision of it. The status says who is warned, gathering or in the past (and the moment's beat, and once it is held, who holds it, kneeling or standing, how much of their bar is left and how many slips, and Sylar's phase, health and what he is doing), how many trips the world has made and who owns Space-Time. The same controls are `/heroesevolved wayback start\|vision\|reset [player]`, `next`, `slip`, `lose`, `sylar phase\|stagger\|guard\|pin\|knockdown\|lift`, `sylar cast <move>` (makes him wind up any of his moves now, at the nearest fighter), `sylar pause\|resume` (he stands and chooses nothing; casts from the console still play), `cancel` and `status`. `finish` marks the way back won without playing it ([end-portal.md](end-portal.md): the End still waits for Claire); `reset` closes it again. |
| Peter (brought home) | **Bring Peter here** puts Peter beside the selected player, following them (or makes him, if nobody took him); he keeps his bed. **Reset Peter** forgets him, as if nobody had ever gone back, and frees his bed for villagers. **Remember: taken** and **Remember: left** set what the world remembers of the way back without a trip (the Last Day's film, Claire's note and log, Sylar's line at the End): taken by the selected player with no Peter placed, or left. Cancel sends him home. The status gives where he is, who leads him and what he is doing (following, waiting, at home, guarding home, asleep in his bed, down and mending, held in an unloaded chunk while he catches up, or waiting at home for a leader he can't be with, and why) ([peter.md](peter.md)). Also `/heroesevolved peter status\|here\|home\|reset` and `/heroesevolved peter remember taken\|left`. |
| Claire (her call, her cage, home) | **Call now** starts Claire's broken radio call beside the selected player (its breach opens beside them when it ends). **Cage her** puts her in the Wither's cage with no breach of her own (build a Wither to reach her). **Free her** frees her as if the Wither died, landing beside the selected player. **Bring Claire here** puts a freed Claire beside them. **Reset Claire** is as if Sylar never took her. Cancel sends a freed Claire home. The status gives her stage, her call's time, her breach and, in a fight, her life and drinks; once she is home, what she is doing (following, waiting, at home, guarding home, asleep in her bed, down and mending, held in an unloaded chunk while she catches up with her leader, or waiting at home for one she can't be with, and why) and when she can catch a friend's death again. **Reset Claire** also frees her bed for villagers ([claire.md](claire.md)). **Sylar took her** changes the timeline as if the way back's theft had been seen: from then on her books fade wherever they are held. **Hand me one of her books** gives the selected player the first day of her log, to watch it fade (or keep, before the theft). The status says when Sylar took her out of the Last Day. Also `/heroesevolved claire status\|call\|cage\|free\|here\|home\|reset\|stolen\|book`. |
| Solar flare | **Start the countdown** (everyone online sees the sun struck first, adrift in space), **Jump to the last hours**, **Hit now**, **Replay the eruption** (the sun struck, for the selected player only), **Clear the flare**, **Jump to its last day** (its heat just reaching the ground), **A day after it hit** and **Its worst (3 days on)** (the land as it is by then: boiling water, mobs lying down); cancel clears it too (no flare in the world; the sun struck stops for anyone it is playing for; every sky and gauge goes back and every mob lying down gets up; what it did to the land stays). The status gives its stage, how far along, how long is left, whether it is counting (it counts only while someone is online), its heat, the days since it hit, how far the land has gone, whether open water boils, how many mobs lie down, and the film if it plays. **Cancel all events** leaves it alone: it is the story ([solar-flare.md](solar-flare.md)). It never starts by itself in this world any more (Sylar's death opens the black hole instead, and the flare belongs to 2.0's new world); these controls stay for testing. Also `/heroesevolved flare status\|start\|last\|hit\|clear` and `flare eruption [player]`. |
| Black hole (2.0 part one; listed among the events, beside the End fight) | Who the hole holds and since when, and whether time is cracked. **Release selected** and **Release everyone** send people home with everything they had (someone offline goes at their next login). **Take selected in** sends them adrift in space now, then into the new world (not for someone who has already crossed: undo that first, so what they left behind isn't lost). **Open over the island** (a hole that eats nothing), **Reset the hole** (everyone let go, Peter and Claire home again if it took them, the hole closed and its eating stopped; what it ate stays gone), **Mend time** and **Crack time** (shatters every carried Hiro's sword), and **Eat the End (can't be undone)**: pressed twice within 10 s, the open hole eats the End as Sylar's death makes it, everyone there held round it until nothing is left. The status line says how far it has eaten. The End fight's own entry jumps to each beat: **Skip to the change**, **Skip to Sylar's fight**, **Finish Sylar** (his death's film starts: the last cut), **Skip the last cut and his words** (and what Peter and Claire say to him, if they are there; everything they would
have done is done: the blade has burst and time is cracked), **Skip to the hole**. **Bring Peter and Claire** has them step into the running End fight now, as if for the first time (`/heroesevolved end allies now`; `/heroesevolved end allies` says where each is). From chat: `/heroesevolved hole status, release <name>, releaseall, open, reset, mend, crack, eat, take [player]` and `/heroesevolved end beat fall, change, sylar, finish, strike, hole`. |
| Builds from the old world (2.0; beside the new world) | Every build marked to come along: whose, how big, when it was last copied, whether it has come down ([falling-builds.md](falling-builds.md)). **Mark corners on / off (selected)** lets the selected admin's empty hand set a box's corners; saving it needs the command, `/heroesevolved builds save <name> <player>`. **Copy every build now** (whole world; it also happens whenever anyone goes to the End). **Show selected the builds in space**. **Drop a build near selected (test)** leaves a real crater and a real wreck, and doesn't count as having come down. Cancel calls off every build still in the sky (they come later); one that has struck is finished. |
| New world (2.0; beside the black hole) | Who has crossed, who is falling, whether newcomers come down into it, and whether its End's way out is set down, and what its generation leaves out (`config/heroesevolved-new-world.toml`). **Cross selected now** (power torn out and kept on record, ender chest left behind, the fall; a held player leaves the hole this way), **Bring End pieces down round selected** (three, with Aerolite), **Visit the new world (nothing taken)**, **Allow old powers for those who crossed** and **Bar old powers again** (testing), **Undo selected's crossing** (ender chest and power back, to the old world's spawn), **Selected carries the sword's shards** and **Nobody carries the shards** (who [Worldwalking](worldwalking.md) sleeps and wakes in: by itself, the player who had Space-Time; the row says whether it sleeps or is awake, and how long until the dawn it wakes at; it can't be moved out of someone it has woken in; two of their hearts are steel while they carry them. **Cross selected now** or the console's black hole gives them to someone with Space-Time when nobody carries them yet, and undoing that crossing takes them back), and **Dirt and blood on selected: on / off** (the fall's, which wears off in a day by itself); cancel makes every fall still in the sky strike where it is. From chat: `/heroesevolved newworld status, cross [player], debris [player], visit [player], oldpowers allow\|bar, undo [player], bearer [player], nobearer, grime [player], land, generation` ([the-new-world.md](the-new-world.md)). |
| Eclipse: new world (2.0) | [That world's own](the-new-world.md#the-eclipse-here): when the next is, or what is under way. **First contact**, **Totality** (gives a new power to everyone there without one) and **Put the next one at noon tomorrow**; cancel ends it and brings powers back. From chat: `/heroesevolved newworld eclipse start\|totality\|stop\|tomorrow\|status` |
| New powers waking (2.0) | Who has or is sure of each of the main four, who is marked, and a line for everyone it concerns ([who gets which](#who-gets-which-new-power)). For the selected player, once they have crossed: **Put their power to sleep in them now** (the one set for them, or else drawn by [the usual rules](the-new-world.md#a-new-power)), **Wake what sleeps in them now** (its scene), **Forget: begin again for them** (what sleeps is taken back and they are given one afresh; a power already awake stays). From chat: `/heroesevolved newworld power status`, `power sleep <player> [power]`, `power wake\|forget [player]` |
| Relay stations and Noonday (2.0; at the end of the list) | The new world's own flare countdown ([meridian.md](meridian.md)): whether it has begun, the real time left and how many players know. **Go to a relay station** and **Go to Noonday** take the selected player near the nearest one of the world they are in, **Find the readings** does for them and their team what finding the book does, **Hits in a day** and **Hits in a minute** move the day, **Guards stand down** makes every guard forget everyone. Cancel stops the countdown and forgets who knew; someone still carrying the readings starts it again. From chat: `/heroesevolved meridian status, standdown, goto relay\|noonday, countdown status\|found [player]\|in <hours>\|clear` |
| Turning the flare (2.0; below the row above) | What is done of it ([the-director.md](the-director.md)): Guynorman's town and whether he has a plan, how many masts are turned, whether the Director has been beaten, and in a fight its phase, his health, the mirrors, his guards and who is under the dome (or how full both rings are). **Go to Guynorman**, **He has a plan**, **Turn the nearest mast**, **Turn every mast**, **Start the fight** (takes the selected player to the ring by day and raises the dome, whatever has been done), **Next stage** (his next phase, then his end, then both rings full), **Start the push** (past the Director), **Stop the fight**. Cancel forgets all of it; the countdown is the row above's. From chat: `/heroesevolved turning status\|goto\|plan\|mast\|masts\|start\|push\|next\|cast <move>\|stop\|reset` |
| Dungeons (2.0; the new world) | Where the freighter is, whether she is built, which room is open, what is left to fight in it and who is inside. **Go to the freighter** puts the selected player at her door (choosing her place and building her first if need be), **Build it here** stands her where they are, **Win this room** opens the gate of the room its party is in, **Start it again** makes her whole from the first room, and **Unseal and forget it** leaves her blocks as ordinary ones. **Strider**, **Hauler** and **Gifted Strider** put an Endborn in front of the selected player. Cancel puts everyone inside out at the door. From chat: `/heroesevolved dungeon status, go, build, open, reset, remove <name>, sendout` and `/heroesevolved endborn spawn <strider, hauler> [power] [rarity]` ([relics-and-dungeons.md](relics-and-dungeons.md)) |
| Carried homes (Heavyweight) | Who has their own home up off the ground, how big it is and where it stood, and how many are in nobody's hands (a server stopped while one was up). **Put selected's home back** and **Put every home back**; cancel does the same for everyone. Nothing is lost: it stands where it stood, with everything in it. |
| Shade: covered lights (2.0) | How many shadows the selected [Shade](shade.md) has at home, whether they are in Turnabout, Shadowless or under the ground, and how many lights are covered, dusks made and players under the ground on the whole server. **Selected: shadows home, Turnabout ready** (every shadow sent out comes back and the meter is full), **Selected: Shadowless** (their shadow gets up and goes; it comes back by itself), **Selected: up out of the ground**; cancel opens every covered light, lifts every made dark and stands everyone up. Covered lights are never broken: each opens again by itself after 30 seconds. |
| Overgrowth gardens | How many plants stand, how many are ripe, who planted them, and who has gone wild or turned to wood. For the selected player: **Ripen** everything, **Fill** the bark, send them **Wild** at once, **Open** the wood they are shut in, and **Clear** their plants; cancel clears every garden. The same from chat: `/heroesevolved garden`. |
| Old things (Entropy) | How many bodies, stretches of ground and holes in walls are old right now. **Fill selected's arms** gives an Entropy every streak back. **Age every foe within 10 blocks of selected** makes everything on them old at once. Cancel takes the age off everything on the server; a wall that has already fallen comes back within 20 seconds. |
| Odessa vision | **Replay vision** plays the awakening vision for the selected player without changing their power. It waits for the city to be available. **Next beat** moves a running vision on one step (grabs the sword, skips the fight to Peter, closes the open conversation, burns the reach, or lets Sylar push), and the entry's status shows the act and beat it is on. Cancel returns all vision viewers and stops queued visions and gathers. |

Scene availability still matters: a player already in another scene, a full encounter, a city still preparing, or a
disabled Sylar fight can refuse entry. Cancellation uses each scene's normal return path.

The retired Hourglass Annex, Avenue at 6:14 and Night Three episodes have no rows any more: nothing can start them. A
player whose save still puts them inside one is brought home by their saved return ticket (or to world spawn) when they
log in.

## Debug

Live diagnostics show the selected dimension, server tick and clocks, queued incidents, active storms, meltdowns,
sieges, turning villagers, meteors, Company operations, distress calls, radio connection, story status and where each one-of-a-kind relic stands.

| Tool | Result |
| --- | --- |
| God mode | Toggles complete protection from damage and death, including the void. Saved through relogs and respawns; gold outline and player-list name while enabled. |
| Free stamina | Toggles unlimited stamina for the selected player. |
| Reset cooldowns | Clears their ability cooldowns. |
| Cancel awakening | Cancels their awakening; time visions have separate controls under Story. |
| Give tuned radio | Gives a walkie-talkie on 101.10 FM. |
| Reset Formula | Clears their body's Formula history: no tolerance, no wait between doses, and their blood order starts again. Their Story line shows the history ([The Formula](formula.md)). |
| Shanti: infect / worsen / cure | Gives them the Shanti strain, moves it on a stage (the last stage takes their power if the server allows it), or cures it with the cure's protection. Their Story line shows the stage ([The Shanti strain](formula.md#the-shanti-strain)). |
| Relics: found again | World-wide, with or without a player selected: lets the Haitian's necklace, Hiro's sword and the Ship's Compass be found again in this world (for a relic deleted by a command); one already out stays out there. The diagnostics line says where each stands ([One of a kind](relics.md)). |
| Give back taken power | Power Absorption: on an absorber, the power they hold goes back to whoever it came from (a creature's fades); on a victim, theirs comes back even if whoever holds it is offline. Their Story line says who holds what ([Power Absorption](power-absorption.md)). |
| Company attention | Clear, Noticed, Watched or Hunted presets for the selected player. Cancel current operations separately under Events. |
| God mode, free stamina, cooldowns, attention, tips, journal, radio | Wait for an offline player's login like the Players page's edits. God mode and free stamina wait as the state the button shows, so two clicks never cancel each other out. |
| Cancel all events | Server-wide cleanup: world events, queued incidents, Company operations, vanilla raids (including villages with nobody nearby), active stories and awakenings. It moves only players who were inside a story (the Asylum, the Collection, a vision); everyone else stays where they stand. It takes no progress away: objectives, Eclipse armour charge and whether the End was won stay as they are (a running End fight stops at its checkpoint); use each row's own button to reset those. |

Cancellation does not reverse terrain damage, remove established guardians or surviving raiders, or disable future
automatic event scheduling. Village growth and expansion tools are managed separately.

## From chat

Everything on the Players page also works from chat, for online and offline players alike:

| Command | Does |
| --- | --- |
| `/heroesevolved player <name or UUID> <action> [input]` | Any player action of the console, such as `set_level 10`, `add_mastery 1000`, `give_power quake`, `give_dormant_power heroesevolved:cryokinesis`, `set_class defense`, `reset_skill_tree` (the power they hold), `reset_skill_tree pyrokinesis`, `reset_skill_tree all clear_class` (every tree and the class), `respec_skills` (the same as `reset_skill_tree`), `reset_loadout`, `add_training`, `reset_ranks`, `take_skill_points 3` (a negative number gives taken points back), `mimic_set_level superspeed 6`, `mimic_set_reset superspeed`, `mimic_set_reset_tree superspeed` (an empath's copied set), `toggle_god_mode on`, `toggle_unlimited_energy off`, `set_attention 50`. Applied at once, or waiting for an offline player's login. |
| `/heroesevolved offline list [name]` | What is waiting, for everyone or one player, numbered. |
| `/heroesevolved offline cancel <name> [number or all]` | Drops one waiting edit, or all of them. |
| `/heroesevolved offline find <text>` | Online and offline players whose name or UUID contains the text, with when they were last saved. |

Any other `/heroesevolved` command that names a single player (`power give`, `power level`, `stamina unlimited`,
`ultimate super set` and so on) also accepts an offline player's name: the command waits and runs as typed, at the
permission level you typed it with, when they join. A command naming several players at once is refused while one of
them is offline. A name the server has never seen is refused, so a typo never queues anything.
