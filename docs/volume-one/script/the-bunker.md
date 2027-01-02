# The bunker and the surface ruins: every word of it

Waking 103 years later, the bunker's rooms and books, Claire's journals and the caches in the ruins.

Taken from the code of commit `73bb94f4`, class by class, in the order the code holds it. Under each class is what it
was for; an *italic* line is the method or list the lines under it came from. `%s` and `…` stand for a name or a number
the game filled in. How the player met all this is in the player pages beside this folder.

## AlarmBeaconBlock

A rotating alarm beacon: a black base under a red dome, with a lamp and a mirror turning inside it that sweeps two beams of red light around the room (drawn by AlarmBeaconRenderer). It is a fixture: it hangs from a ceiling (facing=down) or stands on a bracket bolted to a wall, facing out from it. The stasis bunker's run on emergency power, so they keep turning after its alarm has stopped.

One a player puts up keeps watch (WATCH): dark until something dangerous comes near, then it turns, sounds, and powers redstone (AlarmBeaconBlockEntity). A right-click goes round its three settings: keeping watch, off, always on.

## AlarmBeaconBlockEntity

An alarm beacon's own eyes. The beams' angle comes from the world clock, so every viewer sees the same sweep without any syncing; and while it keeps watch (WATCH) it looks round it every second for what is worth waking somebody for (danger).

## BunkerBones

The skulls of those who never made it out, lying about the rooms of the bunker under spawn. Each room is strewn once, when all of it is loaded, in new bunkers and old (strewn); the bunkers of the past never are.

A skull lies against a wall or in a corner, where a body would have slumped: never in a doorway or a one-wide passage, in front of a pod, a door or anything that is used, or where one of the infirmary's survivors is laid.

## BunkerBuilder

Builds the Odessa stasis bunker once, under world spawn: Sublevel 4 as STASIS lays it out (the airlock behind the vault, the commons, the stasis hall with fourteen Cryochambers, records, the generator, the infirmary and containment, maintenance under the airlock, and the sealed Helix Ward with its one private pod), then the way out north of the airlock: the vault and the switchback stair up to a ruined lobby on the surface (BunkerStair). Coordinates are relative to the bunker floor directly below spawn, in front of the vault, with +Z running away from the stair.

Worlds built before the rebuild keep their bunker (LEGACY); the room constants below and upgrade are theirs.

## BunkerData

Where the stasis bunker was built, and which sleeper woke in which pod. Built once per world.

## BunkerLayout

Where everything in a stasis bunker is, relative to its origin (the floor in front of the vault, under spawn). The one place code asks; nothing else writes these numbers down.
- STASIS: Sublevel 4 as rebuilt in November 2026, drawn by tools/generate-bunker.py (the rooms' corners below must match what it prints). Every room has a _past twin, as it was on the Last Day. It has the private pod in Sublevel 4-R, the Helix Ward.
- LEGACY: the bunker as worlds built before that have it. Its rooms stay as they were built, so its pods, receiver and lights stay where they were, and upgrade still brings its fixtures up to date.

A bunker remembers which it is (design). The bunkers of the past (the Last Day's under Primatech, the Last Day's) are always STASIS, built from the _past rooms.

## BunkerLayoutUpgrade

The layout 5 update for generated fixtures. Custom blocks, books and chest contents are left in place.

*hall*

- Stasis Wing: Orientation
- Dr. M. Suresh

*records*

- Lockdown Order 7
- Dr. M. Suresh
- A Note, Folded Small

*infirmary*

- Containment: G. Gray

## BunkerLogs

Operational records and written books placed in the stasis bunker.

*orientation*

- Stasis Wing: Orientation
- Dr. M. Suresh
- PRIMATECH RESEARCH / Odessa Site, Sublevel 4 /  / When your pod opens, wait for the main lights. Leave the stasis hall by its north door, into the commons.
- Records is through the commons' east door. Use the signal receiver on the north desk: it reports the coordinates of the surface relay.
- The supply chest in Records holds copies of my father's book, Activating Evolution. Take one. Whatever is waking in you, he saw it coming, and he wrote down how to live with it.
- The way up is north of the commons, through the airlock. For recovery, the infirmary is through the west door.

*lockdown*

- Lockdown Order 7
- 6:09 PM. Sprague is critical at Kirby Plaza. Petrelli is with him. We are out of time.
- Bring in everyone on the Odessa list we can reach. They carry the marker, whether they know it or not. Whoever won't come, dart them and carry them down.
- Seal them in the stasis wing. The generator will keep the pods for as long as it has to. They won't understand. They'll hate me for it.
- Claire goes in Pod 14. Whatever she says.
- Leave the receiver on the emergency frequency, so whoever answers from the surface can find their way down to us.

*claire note*

- For Whoever Wakes Next
- I woke up. The counter on my pod said sixty-one years. I guess I healed through the cold. Of course I did.
- I saw Sylar put a sword through Peter, through the breach, the second before it closed. Then a flash, strangers round him, and he was gone before the dust got there. I've seen it every night since.
- I saw Peter die. Through the breach, the second before it closed. Sylar, with a sword. I've seen it every night since.
- I wasn't the first one up. Guynorman's pod was already open. The man from the market, the one you carried in. He's been in the Helix Ward with Weir's notes. He took one of you in there.
- He thinks one of you can undo it. Go back and save his wife.
- Stop the light. He says the Formula makes people like us, and one of us could be the one.
- I don't know if he's right. I don't know if I want him to be. Everyone else is still asleep, and the panel says opening a pod early could kill you, so I didn't. I'm sorry.
- I'm leaving you my copy of Dr. Suresh's book, Activating Evolution. It's the only thing down here that explained what I am. It's in the chest with this.
- I'm going up to find out what's left. If you're reading this, you're awake. Find me. /  / Claire

*guynorman photo*

- [A photograph, soft at the corners from being carried. Guynorman and a woman with dark curly hair in a mustard cardigan, laughing at something past the camera, a flower stall behind them.]
- On the back, in pencil: /  / Theresa. Twelve years next month.
- If you're reading this, you were in the hall with me that day. I'm sorry for what I've done since, and what I'm going to do. I'm in the ward. I need one of you more than you know. /  / G.

*helixite*

- The donated sample in this lab is labeled with the donor's consent. Spin it in the centrifuge to isolate the catalyst. The lab's machines were left charged; when a Corona Cell runs dry, it needs Helixite that has drunk an eclipse.
- The synthesis station runs on its Corona Cell and RF too. Start with water bottles, then add bone meal, a Helixite shard, and the catalyst, one ingredient at a time.
- Draw the finished Formula up into an empty syringe (one in each hand) and inject it. A dose may be rejected. A successful dose awakens a dormant or unclaimed power.

*weir*

- Helix Ward: What I Did
- My pod opened on its own. The counter said fifty-two years. Everyone else still under the frost. Theresa is still up there. I keep telling myself that. Up there, under the stone, and I never got her out.
- There's a doctor's office down here. Weir. The Company was going to keep one of us apart, give them something, a Formula, to make them like the man who held the light back. They never got the chance.
- I read everything he left. Twice. The man who stopped time for us that day, the one who died for it, was made. Not born. Made, or woken. If it can be done once it can be done again.
- I took one of you out of the hall. I'm sorry. You were asleep and you'd have said no, and I can't take no. I carried you to the ward pod and I gave you the dose, and I sealed you back in to let it take.
- If it took, you can do what he did. More. Go back. Get to the avenue before 6:14. Get her out from under the stone. Undo all of it. I know how it sounds.
- If you came out of that pod: climb to the mezzanine. The vent comes out over the others. Claire's awake somewhere. Find her. She knows more than I do. /  / G.

*bennet on the ward*

- Not for the Files
- The Company wants one sleeper kept apart from the rest. Sublevel 4-R, the Helix Ward, behind the blast door off the east corridor. Weir's ward. One pod.
- Orders from above: pick one from the list by lot, give them the compound, seal them in the ward. A spare, they call it. Someone with a gift when they wake, whatever is up there.
- I have done worse things for this company. I don't have to like this one. Odessa is out of time, and so am I.
- If that blast door ever jams, the ward's vent comes out on the east catwalk of the stasis hall. Somebody should know.

*nullifier note*

- If One Wakes Wrong
- Company issue. They call it a Nullifier. One round switches a gift off for as long as it lasts. I signed this one out years ago and never signed it back in.
- Everyone in those pods carries the marker. Most of them will wake with something. One of them could wake up the way Ted did tonight, burning, and not know how to stop.
- If that happens, don't let anyone kill them. Use this, then talk to them until they can hear you. That's the whole job. It always was.
- The battery won't hold forever. Any Company dampener will charge it, and so will most things that hold a current. /  / N. Bennet

## BunkerNullifier

Noah Bennet's Nullifier: the Company gun he signed out and never signed back in, kept in case a sleeper woke up the way Ted Sprague did, with his note (If One Wakes Wrong). It lies in the floor safe under a hatch by his cot in the maintenance room below the airlock (the gun:nullifier marker drawn by tools/generate-bunker.py); a bunker built before the safe gets it in his strongbox down there, and one with no maintenance room in the airlock's security locker. Put down once per bunker, by the bunker's upkeep, so worlds built before it get it too. Claire knew it was there and left it for whoever needed it (her Day 2902).

Also brings the bunker's books up to date where their wording changed after the bunker was built (rewordLogs).

## BunkerPower

The stasis bunker's own lights. A new bunker is built on emergency power: its bulbs, lamps and lanterns dark, only the alarm beacons turning. Every sleeper's waking fails the main power again (cut). When the last sleeper is out of their pod the main breaker closes (start) and the lights come on as a wave from the generator outward, so the stasis hall lights up from its door to its far wall. A light is switched only where it still stands as the bunker built it, so nothing a player put there is touched. A bunker built before this was lit (powered is true).

## BunkerRadios

The walkie-talkies in the bunker, tuned to the emergency band (101.10 FM) so sleepers can hear the villages: one for every two players who have woken there (or been told where it is), one in singleplayer. They go in the supply chest in Records (the loot:records marker), added as more players come; a chest that is gone or full leaves the radio on the floor where it stood. What the player sees: docs/living-radio.md.

## BunkerService

The opening of the story: a new player wakes sealed in a Cryochamber in the Odessa stasis bunker as an alarm sounds, and is released to discover what happened to the world. Players who were already exploring before the bunker existed are told where it is instead.

*tick*

- Something has opened beneath the world's spawn: a sealed bunker, deep under X %s, Z %s. The way down starts in a ruin on the surface. Press %s to open your Journal and follow the lead.

*step*

- There's a sting in your arm that wasn't there when you went under. Something in your blood is waiting.

## BunkerStair

The way out of the stasis bunker in the present: the same way the Last Day's survivors came down, a hundred and three years on. Behind the records room's north wall the vault door stands stuck open, cracked and overgrown, and a switchback stair climbs from it into what is left of Primatech Paper (PrimatechRuin), coming up through the railed slot in its lobby floor.

Everything is relative to the bunker's origin (the records room's floor, under where the old ladder shaft was). The stairwell takes the rock north of the bunker: x -3..15, z -9..0. Two lanes run east and west, the south lane (z -3..-1) beside the vault and the north lane (z -7..-5) behind a solid divider; flights climb along x 3..12 and turn on landings at the west end (x -2..2) and the east end (x 13..14). The vault's frame is the stairwell's south wall (z 0).

## ClaireJournals

Claire Bennet's days up top. She woke in Pod 14 sixty-one years after the Last Day (her note, claireNote), went up, and kept a log the way her father taught her: lose the date, count the days. She left the pages in the ruins for whoever woke next, and stopped counting at Day 3892, about forty-two years before the players wake.

The days are found in order, each player their own: ClaireLoot puts the first day a player has not found into a ruin's chest when they open it (three at once in her refuge). Each is a story note (StoryDiscoveries). Her note to her father in the Bennet house ("Dad", in its loot table) is her third day. What she does not say: the ticking she hears some nights (Day 590) is Gray, who reached her pod on Night Three; she kept her gift, and he kept a copy of it (docs/sylar.md). Original lines.

*days*

- Dad says if you lose the date, count the days. So: Day 1. The counter on my pod said sixty-one years. I'm still sixteen. My hands look the same. Nothing else does.
- The vault door was shut. I pushed until something in it gave, and it won't close again. On the other side, on the stairs, were the people who didn't get in before it shut. I stepped around them. I'm sorry.
- Primatech is a shell with a tree growing in the lobby. Odessa is a forest with streets under it. I cut my hand on the way out. It closed before I got to the top. Of course it did.
- It's so quiet. No cars. No planes. Birds, though. So many birds.
- The receiver in Records was still picking up a signal, so I followed it to a relay station out past where the highway was. Two people in an annex under it, in pods like mine. Mara and Ivo. Awake. Barely.
- They've been sending that signal for sixty years. Waking up, sending, going back under. Ivo explained the power lines to me twice. I think he needed to explain something to somebody.
- I couldn't get them out. Everything's wired into the coolant and I'm not an engineer. I sat with them until they went under again. I told them I'd find help. I'm going up top to find some.
- There are people. A whole village down in the valley: fields, a bell, a blacksmith. They've never heard of Odessa or the Company. They trade in green stones.
- On Day 10 the sun went black at noon. Everybody just went inside and shut their shutters, like it was weather. An old woman told me it happens every twenty days. Since before her grandmother.
- She said that when the sun goes dark, sometimes someone in the village gets a gift. She said it the way you'd say someone caught a cold. I didn't tell her about me.
- Men in dark suits came through the village today. Clean suits. Polished shoes. A hundred years later and somebody is still ironing those suits.
- They asked the blacksmith if anyone had been feeling strange. They had a list. I watched from the hayloft and counted the names they read out. Four. None of them was me.
- So the Company's still out there. Somebody kept it going without Dad. I want to know who.
- There was a boy at the river. Teo. Seven. A wolf came out of the trees and I got between them. It got its teeth in my arm, all the way. Then it ran.
- Teo watched my arm close up. He didn't scream. He looked at me like I was magic. His mother looked at me like I was something else.
- I left that night, and left the knife I'd borrowed on their step. Note to self: when you heal, heal where nobody's looking.
- One year. I went back down to the pods. I sit with them sometimes. Fourteen nameplates. I know all the names now, the ones still asleep and the ones who aren't anymore.
- The ward pod is still sealed. I put my hand on the glass. Whoever you are in there: I'm sorry he chose you. I'd have said no too.
- Nobody's woken. The panel still says opening a pod early could kill you, so I wait. I'm good at waiting now. I've got time. Apparently I've got all of it.
- Every night I still see Peter, the second before the breach closes. That hasn't changed. Something else has.
- Some nights, after Peter, there's a watch ticking. Close. Right by my head, like somebody's leaning over me with their wrist by my ear. I wake up and there's nobody there.
- I think it's a memory, from the pod. I don't remember anything from the pod. I'd like to keep it that way.
- Some nights here the stars fall. Nobody can say which. I'd only ever seen it from far off. Last night one came down a mile from where I was sleeping, and I went to look.
- A crater, still smoking, and a lump of crystal at the bottom, the same blue-green as the samples in the lab under Primatech. Helixite. The sky is throwing the Formula at us.
- Two Company men got there before dawn with a cart. They dug it out and drove off and nobody stopped them. Next time I'm getting there first.
- A little girl in the market asked how old I was. I said sixteen. She said I was sixteen when her big sister was little, too. Her sister told her about me. The girl who doesn't get older.
- So I'm a story now. Three and a half years up here and I'm already a story. I should have seen that coming. Dad would have.
- Sixty-one years in the pod, nearly four up here, and I'm the same girl in the mirror. I keep doing the math like it'll come out different. It won't. I'm going to have to keep moving.
- The Company took a woman from the valley village. Her gift woke two dark suns ago: she could make wheat come up overnight. Everybody loved her for it. Somebody told.
- I followed their cart for three days. Their camp had floodlights and a fence and a man with a clipboard who never slept. I got her out on the third night. I took a bullet doing it. It came back out.
- She asked who I was. I said nobody. She said nobody walks through a fence like that. I said I'm very persistent. She laughed. First time anybody's laughed at one of my jokes in years.
- A Company man shot me today with something that wasn't a bullet. A little dart of light. Every time I started to heal he shot me again, and all that time I was just a girl in a ditch, bleeding like anybody.
- I have never been that scared. Not on the avenue, not in the pod. Then the gun ran dry, or he did, and he walked off. The cut closed. I sat in the ditch and shook until it got dark.
- I knew the gun. Dad kept one down below, in case one of the sleepers woke up wrong, the way Ted did. It's still down there. I left it. Somebody who wakes up wrong might need it to be there.
- Teo's mother died this winter. Teo is seventeen now and taller than me. He found me at the market and didn't say anything. He just held up his arm, where the wolf got mine, and smiled.
- Everyone I meet, I'm going to watch get old. I knew that. I didn't know it. There's a difference, and it's about ten years wide.
- I'm going to stop counting. The numbers were for Dad, so he'd know how long I waited. He isn't coming. If he were coming, he'd have come by now.
- I'll keep leaving these where people don't burn paper for warmth. If you slept down there and you're reading this: you aren't alone up here. I'm around. I always am. Find me. /  / Claire

*taken*

- Every night I still see Peter, the second before the breach closes. The sword goes in. Then a flash of violet, people round him who weren't there a heartbeat before, and nobody at all.
- He was gone before the dust reached him. Strangers took him. I've been looking ever since. That hasn't changed. Something else has.
- Some nights, after Peter, there's a watch ticking. Close. Right by my head, like somebody's leaning over me with their wrist by my ear. I wake up and there's nobody there.
- I think it's a memory, from the pod. I don't remember anything from the pod. I'd like to keep it that way.
- Teo's mother died this winter. Teo is seventeen now and taller than me. He found me at the market and didn't say anything. He just held up his arm, where the wolf got mine, and smiled.
- Everyone I meet, I'm going to watch get old. I knew that. I didn't know it. There's a difference, and it's about ten years wide.
- I'm going to stop counting. The numbers were for Dad, so he'd know how long I waited. He isn't coming. If he were coming, he'd have come by now.
- Peter, if whoever took you brought you here, to after, and you're the one reading this: I looked for you. I never stopped.
- I'll keep leaving these where people don't burn paper for warmth. If you slept down there and you're reading this: you aren't alone up here. I'm around. I always am. Find me. /  / Claire

*book*

- Claire's log, in her own hand

## ClaireLoot

Puts Claire's next days (ClaireJournals) into a ruin's chest the first time it is opened. The amounts are in data/heroesevolved/loot_modifiers/claire_journals.json, keyed by loot table: the whole part is how many are always there, the fraction the chance of one more (her refuge 3, the Bennet house 1, an ordinary ruin 0.6). Which days depends on who opens it: the first ones that player has not found.

## CryoChamberBlock

A two-block stasis pod: a metal back and base, glass sides, and a glass front that opens. Use an open pod to step in and seal it (it also becomes your respawn point); sneak to step out. With RF and a Corona Cell (use the cell on it) it makes whoever is in it whole in seconds (CryoChamberBlockEntity). Sneak-use as a Cryokinetic to supercharge it. The bunker's sleepers wake inside these.

*use item on*

- Corona Cell seated: enough for %s healings. %s RF stored.

## CryoChamberBlockEntity

What makes a Cryochamber a healing pod: a battery any mod's cable fills and one Corona Cell, seated by using it on the pod. With both, whoever steps in hurt is whole in HEALS_IN ticks (treat, run by CryoChamberService for its sleeper). Without, the pod heals as slowly as it always has. It stands in the lower half. It isn't MachinePower.Stocked: the pods the bunkers are built with have long since run down.

## CryoChamberService

Stasis inside a Cryochamber. A sealed sleeper takes no ordinary damage, does not hunger, slowly heals, and cannot attack or use powers. Sneaking steps out, unless the bunker's revival protocol still holds the pod shut. A supercharged pod heals faster and purges effects; one with RF and a Corona Cell heals everything in five seconds (treat).

*use*

- The pod is wrecked. Whoever slept here is long gone.
- The seal holds. Whoever is inside has been dead a long time.
- Someone is already sleeping in this pod.
- The pod seals. Your respawn point is set here. Sneak to step out.

*notice claire*

- Pod 14 stands open, its frost clawed through from the inside. Someone left a note beside it.

*notice guynorman*

- Pod %s stands open, its door pushed out from the inside long ago. The plate says GUYNORMAN. Tucked into the frame: a photograph.

*exit*

- The revival protocol is still running. The door won't open yet.

*charge*

- You flood the pod with cold. It will heal faster for five minutes.

*tick*

- Healed. Sneak to step out.

## EvolutionBooks

Where copies of Activating Evolution, the player's guide (guidance/EvolutionBookItem), are found in the bunker: several in the Records supply chest, one for each sleeper and never fewer than SEVERAL, topped up as more players wake (the radios' rule, BunkerRadios); and Claire's own copy, left once beside Pod 14 with her note. A player who woke before the book existed is handed a copy once when they next log in (veteran). What the player sees: docs/player-guidance.md and docs/the-past.md.

## HelixWard

Sublevel 4-R, the Helix Ward: the one sleeper the Company kept apart from the others. On the Last Day a group of new players is sealed in together; if the ward has never had its sleeper, one of the group is drawn by lot, dosed, and sealed in its private pod instead of the hall. A player who lives the day alone is never chosen, and once someone has slept there nobody else ever does. They wake there 103 years later behind a jammed blast door, carrying a random power that sleeps until danger wakes it.

## OdessaCaches

Ordinary scavenging and eight small, unfinished lives. These are vanilla books and keepsakes, not quest items.

*journals*

- The Spare Key
- Day 1. /  / The stair at the Arms is still standing. I keep hearing someone coming down it. Every time I look, it is plaster falling.
- Day 3. /  / I went back to Primatech. The green doors were open upstairs. The steel one below would not move. I left my name where they might see it.
- Day 6. /  / A grocer left tins behind the last shelf at the City Market. I took two. My spare key is here for Tomas. He always loses his. /  / Day 8. I cannot manage the stairs today.
- Nikhil Shah, City Market. /  / Day 2: Six tins. Two bottles. Gave the little girl my coat. The front came down before the big light; I keep thinking I ought to have heard it sooner.
- Day 5: Four tins. One bottle. Leave the rear shelf alone; that is for whoever comes after us. Someone has made beds between the church pews, east across the avenue.
- Day 9: I can see the market sign from my bed. I used to hate taking it down in the rain. /  / Day 11: If the rain starts, put the pot under the
- Names in the Aisle
- Day 1. /  / We laid eleven people in the church aisle. I used the altar cloth for bandages. Nobody objected. I wish someone had been here to object.
- Day 4. /  / Seven now. I am writing their names in the city hall ledger. They should have more than a number. A council clerk hid the ledger behind the rear desk.
- Day 10. /  / One blanket occupied. Mine. I put the clean cloth beneath the altar. If someone comes in, let them find something useful.
- City of Odessa. Temporary register. /  / Day 2. I wrote SURVIVORS at the top. There are nineteen names. I left room for more.
- Day 7. Nobody has added a name since Tuesday. I no longer know if it is Tuesday. Ruth brings me the names from the church; I write them on a different page.
- Day 13. I took the word temporary off the cover. /  / Day 16. Please tell my sister I stayed at the desk. Her name is
- Day 1. /  / I kept the State Building keys because I was still on shift. There is no top to the building now. I don't know when my shift ends.
- Day 4. /  / The service cupboard has wire and spare metal. Take them. The lifts are gone; don't try the shafts. The smaller tower across the avenue has fallen toward us.
- Day 9. /  / The lobby clock is the only thing I have not wound. I am sitting where I can see the door. If the morning man comes, tell him I waited.
- Before the Pour
- Day 2, construction site. /  / We never finished the next floor. It is on top of the last one now. I found my lunch tin under the mixer. I was saving the peach for later.
- Day 5. /  / I tied a bright rag on the fence so the rescue trucks could see us. The road to Primatech is south and then west. There are no trucks.
- Day 8. /  / I ate the peach. I put the tools in the barrel by the footing. Tomorrow I will try to
- The Red Sculpture
- Day 1. Kirby Plaza. /  / The sculpture is still red under the dust. I remember being annoyed when they put it up. Now it is the only thing I recognise.
- Day 3. /  / There was a man in the light. Someone flew down to him. I cannot make anybody believe this, but I saw it. I keep trying to draw where they stood.
- Day 6. /  / I have moved into the broken planter. It stops the wind. I left my compass in the tin. The needle still points somewhere. That seems unfair.
- Water for Tomorrow
- Day 3, the Commons. /  / We dug beside the dry fountain. The ground underneath was damp. I promised there would be water if we kept digging.
- Day 7. /  / I have the bottles ready. The others went quiet last night. The grass has begun to show through the ash. I wish I could be glad about it.
- Day 12. /  / To whoever finds the bottles: boil it first. Promise me you will. I think I can hear rain, but I cannot

*book*

- / … /  / Recovered from Odessa. / The last entry was never finished.

*keepsake*

- The Spare Key
- The Red Sculpture
- Water for Tomorrow
- June's empty bottle
- A folded scrap
- Recovered from Odessa, after the Last Day.

## OdessaDecay

Brings down the actual Last Day city, in its own coordinates, before it is moved over the present bunker.

## OdessaRuins

Odessa's original footprints, swallowed by the overworld's hills and woods. A saved cursor builds it only once.

## PastBunker

The stasis bunker as it was before the hundred and three years: Sublevel 4 (STASIS) from its _past rooms, at any origin, with nothing broken in yet. No cave, no moss, no cobwebs, no bones, no blood on the floor, new copper, every light on. The Last Day builds one under Primatech Paper in Odessa, where the prologue's survivors run for shelter.

## PodSleepers

Odessa's people in the stasis pods. On the Last Day, those who made it down under Primatech are sealed in the pods nobody else was given (story/prologue/LastDayShelter). A hundred and three years later, in the bunker under spawn, about half of the hall's pods no sleeper has woken in still hold them (keeps): frosted over, head bowed, under a red nameplate, deceased, cause unknown. The other half failed, and stand wrecked and empty.

A sleeper is one of Odessa's people (CivilianEntity, never a villager) with no will (no AI, so it never moves, falls or is pushed), never hurt, silent, and tagged so it is found again and never spoken to. No event counts, picks or moves one (inStasis). The present's bodies are kept in step with who has a pod (present): a new sleeper's pod is emptied and made whole, and a villager an older world sealed in one is swapped for a person.

## PrimatechRuin

What is left of Primatech Paper, a hundred and three years after the Last Day. It is the building Odessa draws (primatechPlan), put down over the bunker exactly where it stood over the vault, then brought down: the light came along the avenue and hit the front doors, so the middle of the block fell in on itself and left two broken wings, the west one the taller, with the front sheared off lower than the back so the floors show like a cut-away. The lobby's doors, canopy and name still stand between them, and the way from the stair out through those doors is kept clear.

The middle stays low on purpose: the world's spawn is at the origin and a respawn lands on the top of whatever is within ten blocks of it, so nobody should wake on a thirty-block wall.

## RuinMaterials

Surface ruins are scenery and modest caches, never thousands of blocks of recoverable metal, gems or machinery.

## LastSignalService

A rescue in a world-generated relay station. Its controls retain their state when the site unloads.

*console*

- Mara and Ivo are already safe. The extraction stairs lead outside.

*receive*

- Main power is coming back. Use the receiver when its indicator lights.
- Relay station clear. Mara and Ivo are in the infirmary.
- The receiver cannot get a bearing on a relay station in this world.
- RELAY STATION: Two pods occupied. Life support failing. Requesting extraction.
- Clipped behind the receiver: a canvas signed I. Mendez. Two sleepers behind glass, a relay glowing hot.
- Relay coordinates: X …, Z
- . The Journal recorded the signal. Make for the surface.

*relay*

- The annex is open. Follow the yellow markings downstairs.
- Annex unlocked. Go downstairs and use the main isolator.

*isolate*

- Use the relay upstairs first.
- The failed circuit is isolated.
- Fault isolated. Open the coolant valve across the gallery.

*cool*

- Life support is stable.
- Isolate the failed circuit before opening the valve.
- Life support stable. Talk to Mara and Ivo, then stay close and lead them up the extraction stairs.

*power*

- I'm with you. Lead me up the extraction stairs.

*testimony*

- I kept sending the signal. I thought we were the last two people awake.
- Bennet's men pulled us off the street too. He said it was for our own good. A hundred and three years...
- The line kept both sites on backup power. We can finally shut it down.
- The girl from Pod 14 came by the annex once, years ago. She sat with us a while, then she went up top.
- The Company sealed the relay station the night Odessa burned. It left us enough power to sleep, and a radio to call for help.
- When the coolant failed, someone answered. We walked out of the annex and made it back to Sublevel 4.
- For whoever wakes next: there are people waiting for you in the infirmary. Come say hello. /  / Mara and Ivo

*extract*

- /2 sleepers at extraction. Bring Mara and Ivo to this platform.
- We'll meet you in the bunker infirmary. The stairs lead outside.
- We made it. The stairs lead outside.

*guide*

- Both sleepers are safe. Use the extraction console.
- reached extraction. Bring the other sleeper up.

## RetiredEpisodes

The Hourglass Annex, the Avenue at 6:14 and Night Three were retired, and nothing can start them now. What they changed stays in the save: grayNeverSaw() and podKept() still decide which powers Sylar may take, and their books are still valid finds. This class only brings home anyone whose save still puts them inside one of them, by the return ticket saved before they crossed (or to world spawn), on login and respawn. Their two dimensions stay registered so such a save loads there, instead of at the same coordinates in the Overworld.

## AvenueData

What the retired Avenue at 6:14 left in the save: each player's best evening (the past's records read it), the way home of anyone still on it (spent by RetiredEpisodes), and the one change that reaches the whole world: Gray never saw the light, so Sylar never took Radiation (SylarData). What was saved stays saved.

## SignalSite

Resolves blueprint markers against the actual world-generated piece, including its rotation.

## StoryLead

The Journal's current objective, read from the same server state as the relay controls.

*next*

- Look for a Company relay ruin in the Overworld. The receiver in the bunker's records room can give you a bearing once main power returns.
- Look for a Company relay ruin in the Overworld. Follow the yellow markings to the relay console.
- Two occupied pods are calling from an old Company site. Find the relay ruins in the Overworld.
- Find the relay console in the ruins. Bring it online to open the way to the stasis annex.
- Use the isolator to cut the failing feed to the stasis relay.
- Use the coolant control to stabilize life support and open the pods.
- Mara and Ivo reached the platform. Use the extraction console to finish the rescue.
- Talk to Mara and Ivo and lead them to extraction. Watch the service route for Gray.
- Mara and Ivo are safe. Follow the stairs out of the relay station.
- Mara and Ivo made it out. Speak to them in the bunker for their account of the rescue.
- Mara and Ivo made it out. The rescue is complete.

*powerless*

- The moon is crossing this world's sun. Be here, in the new world, when it covers it: whatever sleeps in the blood here answers the dark.
- Nothing sleeps in you, and what the old world woke in people doesn't work here. This world's sun goes dark too.
- Wait for its Eclipse.
- Its next Eclipse is today: be in the new world at noon.
- Its next Eclipse is tomorrow at noon: be in the new world when it comes.
- Its next Eclipse is in … days, at noon: be in the new world when it comes.

*later*

- Sylar is dead, and what took him is still open in the End. Whoever goes near it goes through, to wherever the others went, and nobody has come back. Step through the End portal when you're ready to leave this world.
- Claire told you how the End opens. Find the stronghold (throw an eye of ender and follow it) and fill its frame with twelve eyes; …. The Dragon waits, fed on Eclipse light.
- Claire is caged over the Wither's dais, and it drinks her life to heal. Go through the breach her signal tore open at … … … and contain it: she can't be freed until it dies. Cut her thread at the brass spool to stop the drinking.
- Claire is caged over the Wither's dais, and it drinks her life to heal. Build a Wither (three wither skeleton skulls on soul sand) and follow it through its breach: she can't be freed until it dies. Cut her thread at the brass spool to stop the drinking.
- You're home from the night Peter fell, and Sylar left it on your Space-Time holder's own power. Keep a radio close: something is about to come through.
- Sylar still stands in the frozen night where Peter fell. Whoever holds Space-Time can hold Hiro's sword and Freeze to go back and finish it.
- Hiro's sword can take whoever holds Space-Time back to the night Peter fell: they hold the sword and Freeze, and anyone near can go with them.

## NightThreeData

What the retired Night Three left in the save: each player's record of it, the way home of anyone still inside (spent by com.jayptucker.heroesevolved.story.RetiredEpisodes), and the one change that reaches the whole world: Pod 14 stayed shut, so Sylar never took Claire's regeneration (SylarData).

## Lines kept in the language file

*retired precognition awake*

- The future you saw has closed. A different power has woken in you: %s. Your Power Level is unchanged, and its skill tree is ready to spend.

*retired precognition dormant*

- The power sleeping in you has changed. A different one lies dormant now.

*retired technopathy successor awake*

- Machines still answer you, but through current now: your power has become %s. Remote Hand, Kill Switch and Jump Start are in its skill tree. Your Power Level is unchanged, and the tree is ready to spend.

*retired technopathy successor dormant*

- The power sleeping in you has changed. %s lies dormant now.

*retired technopathy awake*

- Technopathy is gone from this world, and Electrokinesis already has its owner. A different power has woken in you: %s. Your Power Level is unchanged, and its skill tree is ready to spend.

*retired technopathy dormant*

- The power sleeping in you has changed. A different one lies dormant now.

*retired quake successor awake*

- The ground you shook and the ground you stand on were always one gift: your power has become %s. Your Power Level is unchanged, and every point is back to spend.

*retired quake successor dormant*

- The power sleeping in you has changed. %s lies dormant now.

*retired power absorption successor awake*

- What you tore out of people you can do beside them now, and leave it theirs: your power has become %s. Your Power Level is unchanged, and every point is back to spend.

*retired power absorption successor dormant*

- The power sleeping in you has changed. %s lies dormant now.

*retired power amplification awake*

- Power Amplification is gone from this world. A different power has woken in you: %s. Your Power Level is unchanged, and every point is back to spend.

*retired power amplification dormant*

- The power sleeping in you has changed. A different one lies dormant now.

*retired none*

- The power you carried is gone from this world, and no unclaimed powers remain.
