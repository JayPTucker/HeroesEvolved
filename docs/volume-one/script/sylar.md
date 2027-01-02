# Sylar before the End: every word of it

His sightings, the offer to mend a watch, the drain, the duel for the sword and his Collection on Level Five.

Taken from the code of commit `73bb94f4`, class by class, in the order the code holds it. Under each class is what it
was for; an *italic* line is the method or list the lines under it came from. `%s` and `…` stand for a name or a number
the game filled in. How the player met all this is in the player pages beside this folder.

## ClockworkCharge

Sylar's clockwork (SylarUltimatum): a brass drum the size of a loaf, its face a clock whose hand closes on twelve, left somewhere in a village, or a collar of the same works round a villager's neck. It does nothing of its own: the Ultimatum keeps its schedule on the server and tells it what to show (fuse, undone, collar), and client/effects/setpiece/ChargeArt draws it from those (no renderer of its own).

It is a creature on purpose, so every power that holds a creature holds it (gifted/Mercy.held: frozen, stopped, gripped, shackled, bubbled), it can be carried (sneak and use), soaked and switched off. It can't be killed: blows go to struck, which decides what each does to the works. Never saved: a restart ends the Ultimatum.

## CollectionArena

The Collection: Sylar's hall in a pocket dimension (DIMENSION), rebuilt from the the_collection blueprint before every fight, so whatever the last fight tore up, froze or broke is whole again.

The story opens it the first time (SylarStory: the prisoner is out, and his hand is on your wrist), and a Repair Ticket (RepairTicketItem) every time after: open pulls its holder and everyone within PARTY blocks into the hall, remembers where each of them stood (in SylarData, so a restart still sends them back), and starts a fresh Sylar. When the fight ends, close sends everyone home, and any power he took comes back at once. One fight at a time, server-wide.

*knock out*

- Lie still. I'm only looking.

*refusal*

- Gray & Sons is closed. A note in the window: "Back once the last job is finished."

*operator refusal*

- The ticket is just paper now.
- Gray & Sons is with another customer. Try again when the ticking stops.

*open*

- The ticking, the fold, the dial underfoot. The cases have been mended. So has he.
- His hand closes on your wrist, and the world folds shut like a watch case. Glass cases stand in a ring round a great dial, and something glows in every one of them.
- The ticket ticks in your hand, louder and louder, and the world folds shut like a watch case. Glass cases stand in a ring round a great dial, and something glows in every one of them.
- Back for another fitting? I mended everything you broke. I always do.
- Welcome to Gray & Sons. Everything in here came apart under my hands, and went back together better. Let's see how you work.
- Nothing in you to take. Then why are you here? To watch? Watch closely.
- You open doors in the world. Show me where they go.
- Every face but your own. I wonder which one you'll die in.
- You build. I take apart. One of us is going to learn something.
- Water that answers. It even has a rhythm. Like a pulse.
- You fly. Do you even know why? I will.
- Cold, and so steady. You hold your breath when you use it. Did you know that?
- Lightning in your hands. I could feel it from across the field.
- We share a gift, you and I. Mine just isn't enough any more.
- You've been listening to my thoughts. Then you already know I won't stop.
- You heal. You can't die. Of all of them, that's the one I need.
- You move time like a watch hand. I fix watches.
- You're the one who glows. The one who burns. Hold still.
- You see sound. I can hear something in yours. Let me look closer.
- You're fast. But you always come back to the same places.
- Fire that listens to you. Show me how.
- Hiding doesn't work on me. I can hear your heart.
- The ground listens when you speak. I want to hear what it says to me.
- You take a little from everyone you meet. So do I. We're the same, you and me.
- You hold a whole planet's field in two hands. Let me hold it.
- All that light, and you only throw it at people. Give it here.
- That steel was meant for me. Let's have it back out of you.
- You run from everything. I'd run at it.
- All that weight, and you use it to carry people. Give it here.
- A thing that goes under doors and listens. Yes. I could use that.
- Everything I've ever taken, I had to keep wound. Yours winds itself. Give it here.
- I fix old things. Imagine what I could do if I could make them.
- So many of you, and not one to spare for me? Let me take the first. I'll find the works.

*end*

- Closing time. Come back when you've learned something.
- Ready for collection. All of you.

*defeated*

- Something rolls to your feet: his watch, its glass cracked, still ticking. And a ledger, in a watchmaker's hand.
- The movement in his watch lies where he fell. Brass, and still warm.

*ledger*

- GRAY & SONS / Repairs and Acquisitions /  / Items held for collection. Every one of them came apart under my hands, and every one went back together better.
- 1 o'clock. Current. A Company woman's. Fast and bright and impatient; it wanted out. /  / 2 o'clock. Cold. A boy in the lockdown. Slow, patient, very clean work.
- 4 o'clock. Fire. 5 o'clock. Pressure, the kind that moves floors. 8 o'clock. A voice that breaks glass. 9 o'clock. Speed. 10 o'clock. Time, which was the hardest to hold still.
- 12 o'clock. Claire Bennet, Pod 14, the third night. She never woke. It didn't matter.
- 12 o'clock. Reserved: Claire Bennet, Pod 14. / Not collected. Someone shut the pod and stood in front of it.
- 6 o'clock. Ted Sprague, 6:14 PM. I stood at the edge of the light and understood it. It took a hundred years to understand what I had understood.
- 6 o'clock. Reserved: Ted Sprague. / Not collected. Someone kept me from the light. I never saw how it worked.
- 3, 7 and 11 o'clock. Kept empty, for the ones who come to collect me. /  / The last line is in a different hand, newer ink: /  / "The watch is still ticking. So is the next one."

*tick knocked*

- You wake where he took you from, aching, with everything you carried.

*send home*

- The hall folds away behind you. You are back where you stood.

## FrozenCityBlade

Sylar with Hiro's sword (the user, December 21, 2026: "make it feel like a Souls-like boss"): strings of cuts he can't be stopped in the middle of, each cut read on the road and in his body before it lands, and a breath after the last one when he is open. How a string plays is the shared duel's (Duel); these are his sword's strings and how they are drawn. His body for each cut is story/actor/SwordMotion; the marks and cuts are SylarArt's.

*second cut*

- Three cuts hang in the air. Get out from between the violet lines!

## FrozenCityFight

Sylar's second fight, in the frozen city of the way back (docs/time-travel-plan.md, "The fight as designed for step 5"). It begins at the stab, when the film's Sylar hands over to the real one, and runs until everyone goes home. One fight at a time, as there is one trip. The way back's moment (time/wayback/WayBackPast) begins it, ticks it on the server tick with the travellers as they stand, and ends it.

Three places across the city (anchor), locks every power answers through the one table (BossLocks), the Collection's caps and windows, and his moves (FrozenCityMoves). A fighter who would die kneels instead (asked through Downed.downed) until a friend lifts them; a killing blow on the holder loses the hold, and with it the fight.

*begin*

- You again. Twice in one evening.
- Nothing in you I want. Then stand aside, and watch me take the rest.
- You can see what's behind a moment. So can I, now.
- Another face. It's still you underneath. I've seen it once already tonight.
- Build me a wall, then. I'll show you where it breaks.
- Water, in a city that isn't moving. Even the rain is waiting for me.
- Up there you think you're out of reach. Nothing is, here.
- Cold. Everything here is already still. You're redundant.
- Lightning in a frozen street. It's very loud. I like that.
- You reach for things. So do I. I just reach further.
- Read me, then. There's only one thought in here, and it's about you.
- Get up as many times as you like. I've seen how this night ends.
- I took that one years ago. It stops, it starts. He died before he could tell me what else it does.
- You glow like he did. I remember exactly how bright.
- Sound doesn't travel in a stopped moment. Except yours. Interesting.
- Run. There's nowhere to run to. The whole city is one second wide.
- Fire, frozen mid-flicker everywhere but in your hands. Show me.
- Hide, if you like. I can hear the only heartbeat on this street.
- The road listens to you. Ask it to save you.
- Copy me, then. You'll find there's a hunger in it you can't put down.
- Every car in this street is listening to you. Imagine them listening to me.
- A frozen city, and you're the only warm thing in it. I want that.
- There's a city behind every cut you make. I only want the knife.
- The light from this place still thinks I'm not here yet. I like that. Give it to me.
- You could pick this whole street up. I only want to know how.
- This whole city is holding still, and your shadow isn't. Give it to me.
- A whole city, and you could have it under leaves by morning. That is wasted on you.
- A whole city, stopped. And you, the one thing in it that still gets older.
- A crowd, in an empty city. I could take you apart all afternoon and never run out.
- » Powers hurt him; plain weapons barely do. A brass mark fills as his cut lands: step out of it, dodge through it, or raise a shield just before. After his last cut he is open. Anyone who drops to one knee: stand beside them and hold use to lift them.

*tick*

- All of you, on your knees. And the clock still stopped. Go home, then. I'll be here.

*update bar*

- Sylar, for the holder
- Sylar, cornered

*start transition*

- Enough of you. The one holding the clock: when that hand opens, all of this falls on you.
- Here, then. Where your evening started. Let's see how it ends.

*tick transition*

- He's coming for you. Hold the moment. Let the others keep him off you.
- He's going for the holder. Stay between them.

*remember*

- The same trick three times. I've learned it. Have you learned anything?

*break concentration*

- You break his concentration. He reels.

*beaten*

- Not like this. Not in a moment that isn't even moving...

*tick wrecks*

- The wreckage comes down on him!

*knock down*

- You drop to one knee. You can't fight like this. Someone has to lift you: stand beside you and hold use.
- %s is down on one knee! Stand beside them and hold use for three seconds to lift them.
- %s is down. One fewer.

*lift*

- %s pulls you to your feet.
- You pull %s to their feet.

*mind line*

- He means: Three Movements.
- He means: Quick Hands.
- He means: The Drawn Cut.
- He means: From Above.
- He means: Full Circle.
- He means: Stolen Second.
- He means: Out of Reach.
- He means: Hiro's Blade.
- He means: Black Smoke.
- He means: Torn from the Air.
- He means: Hurl.
- He means: Reel In.
- He means: Arc Lattice.
- He means: Icefall.
- He means: Fault Line.
- He means: Resonance.
- He means: Reach for the Holder.
- He means: Up on the Roofs.
- He means: The Second Hand.
- He means: Blur.
- He means: Through the Wall.
- He means: The Light at 6:14.
- He's watching you, taking apart how you move. He hasn't decided yet.

*next phase*

- Sylar's second fight isn't running (it starts at the stab).
- He is already in his last phase (or changing).
- Sylar goes to phase ….

*stagger now*

- Sylar's second fight isn't running (it starts at the stab).
- Sylar staggers (the holder's bar is refunded a little).

*break guard now*

- Sylar's second fight isn't running (it starts at the stab).
- Not now: his guard is already down, or he is changing phase or beaten.
- Sylar's guard breaks.

*pin now*

- Sylar's second fight isn't running (it starts at the stab).
- Sylar is down to one hit.

*knock down all*

- Sylar's second fight isn't running (it starts at the stab).
- Nobody to knock down (the holder never drops).
- fighter(s) on one knee.

*lift all*

- Sylar's second fight isn't running (it starts at the stab).
- Nobody is kneeling.

*cast now*

- Sylar's second fight isn't running (it starts at the stab).
- No move "…". Moves:
- Nobody to cast it at.
- Sylar winds up ….
- He couldn't (… needs something here it hasn't got).

*pause*

- Sylar's second fight isn't running (it starts at the stab).
- Sylar waits (he chooses nothing until resumed; cast still works).
- Sylar fights again.

## FrozenCityFootwork

What Sylar does between moves in the frozen city: he never stands and waits. He keeps his sword's reach and a little more between you, walks round you with it up, one way and then the other, now and then comes straight at you, gives ground when you crowd him, runs when you do, and goes for anyone who stops to eat, drink or lift a friend. It is Peter's circling (story/companion/CompanionEntity: a side to go round by, changed when a wall stops it) on the boss's side. The walking itself is the shared duel's (combat/duel/Duel.circle).

## FrozenCityGeometry

Sylar's second fight, in the frozen city of the way back (docs/time-travel-plan.md, "The fight as designed for step 5"): every place and number the fight (FrozenCityFight), his moves (FrozenCityMoves) and the drawing (SylarArt) share. The city is the Last Day's (time/intro/city): the avenue runs north and south at x 0 to 7, the City Market stands east of it with Peter's breach in front of it, and Primatech Paper closes it at the south end. North of the breach is Ted's blast, held still, whose dust burns anyone who walks in (WayBackDust), so the fight runs the other way: from the breach down the avenue and over its roofs to Primatech's forecourt.

## FrozenCityMoves

Sylar's moves in the frozen city (docs/time-travel-plan.md, "The fight as designed for step 5"). The idea is the Collection's, he sees how it works: every telegraph is his brass schematic assembling, exactly its windup long, and the move lands as the last part seats. In stopped time he takes the moment itself apart: what hangs still in the air is his to throw. Every spot is fixed when the windup starts, so moving beats it; area moves aim at every fighter.

The hall's own drawings (Hurl's ring, the lattice, the ice, the fault, the ring of sound, the hand of fire, Blur's dashes, the light) are reused where they fit; the street's own are the Blade's wedge, the smoke, the shell, the line to the holder, the throw's lane, the trembling wreckage and the lift (SylarArt). His sword's strings are FrozenCityBlade's, on the same Move.

*torn*

- Slabs of the city circle him. Break the shell!

*break shell*

- The shell breaks apart. He reels.

*reach*

- He's reaching for your hold on time! The others must cut the line.
- He reaches for the holder! Cut the line: hit him, or put a wall between them.
- There. Feel that? Your hold on the world is only a grip. Grips slip.

*cut line*

- The line snaps. He reels.

*bring down*

- He's brought down off the roof!

*throw*

- He has you! Get out of the ring before he throws you through that building.

*light*

- The frozen fireball brightens. Get behind a wall!
- He rises over the dais and starts to glow. Get behind a pillar!
- I never got his light. So I'll use what he left hanging in the sky.
- Ted's light. I kept it. I keep everything.

*tick leap*

- He's up on a roof. Reach him, or bring him down.

## FrozenCityStance

Sylar's guard in the frozen city (the strip under his bar): the second thing to wear down, as in a Souls-like. How it wears and mends is the shared duel's (combat/duel/Duel); here is what it is worth, and what happens when it goes: he is down on one knee, open to everything, and the holder gets some of their bar back. Each time he learns, and it takes a little more.

*break open*

- His guard breaks. Hit him with everything!
- You found the gap. There won't be one there again.

*draw turned*

- You waited for it. Good. Now wait for the next one.

## FrozenCityThrow

Through the Wall, in the frozen city (the user, December 21, 2026: "he throws people into buildings with telekinesis destroying them. It's ok to have destructive powers here"): his grip closes on where someone stands and a lane runs from it into the nearest building; still in it when it seats, they go down it, through every wall in the way, and the front of the building comes down after them. Its numbers are in FrozenCityGeometry.

Everything it breaks goes through take, which remembers the ground it stood on (Fight.dented), so the city is whole again when everyone goes home. The road itself is never broken.

## LevelFive

Primatech's Level 5, under the bunker's containment block, where the Company kept Gabriel Gray for a hundred and three years: a corridor of ruined cells, his own cell behind glass at the far end, the Company's watch list on the wall by it, the release lever in the guard post opposite, and the lift back up at the near end.

It lives in its own pocket dimension (DIMENSION), built once from the level_five blueprint (again after VERSION changes), with its chunks kept loaded. The way down is a hatch in the floor of Gray's old cell in containment (placeHatch); the way up is the lift's button. Nobody can break or build here except in creative. What happens here (his talk, the list, the lever, the reveal) is SylarStory's; this class is the place.

## Meddling

Other mods' items and Sylar (the user, December 24, 2026: "the only thing that can trap Sylar is our powers such as when a super is used"). Nothing here names a mod: it asks who is asking (asker), so a cage nobody has heard of yet is refused like the ones we tried. What he does about it is Unbound's.
- Taken away (caught in an item, sent to another place, thrown out of the world), made to ride, put on a lead, switched off or slowed: SylarEntity asks at the door, and only this mod's own code and the game's get in.
- Stopped by an event another mod cancels: given back (ticks). Used on him: it never runs (used).
- Walled in, or held some way nobody thought of: Unbound notices that he can't move, whatever did it.

## Nicknames

What a friend calls you: the short name people really use in chat, never the whole username (Trello #241: "888noah888" is "noah", "EgglessEggSalad" is "egg"). Sylar wearing a friend's face says it, so he sounds like them.

How: the decoration comes off the ends (digits, underscores, an "xX ... Xx"), the rest splits into words at underscores, dots, digits and capital letters, filler words go ("The", "Real", "Mr", "YT"), and the first word left is the name. A word of five letters or fewer is kept whole; a longer one is cut after its first syllable (the vowels, then all but the last consonant before the next vowel: Egg-less, Chris-topher, Tech-noblade, Jon-athan), taking another syllable while it is shorter than three letters (A-l → Alex).

## RepairTicketItem

A Repair Ticket from Gray &amp; Sons: "Ready for collection." The way into Sylar's Collection. Read it (hold use for two seconds while the ticking gets louder) and the world folds: you, and everyone within sixteen blocks, are standing in his hall. It is the re-fight only (Trello #243 asked whether it was left over: it isn't): it opens once he is beaten at the End (refusal), and is made from the Brass Movement his fights leave. The ticket comes back to your pocket if the fight is lost, and is torn when he falls.

*append hover text*

- "Ready for collection."
- A re-fight with Sylar in his Collection, once he is beaten at the End. Hold use to read it: everyone within 16 blocks comes with you.

*tear*

- The ticket tears along its perforation. Collected.

## SylarCommands

Operator commands: move the prisoner's story on a step, give a ticket, open the Collection for someone now, end a fight, start the story over, and see where it stands. /heroesevolved sylar next|ticket|fight , /heroesevolved sylar end|reset|status, and the Ultimatum: /heroesevolved sylar ultimatum [clockwork|hostage|lie], ultimatum expire|calloff, ultimatum undo .

*branch*

- A Repair Ticket is in …'s pocket.
- The clock runs out now.
- No Ultimatum is counting down.
- Nothing to undo (none counting down, or it was a lie).
- Called off the Ultimatum (…).
- Now: ….
- Forgot …'s sightings.
- Called off ….
- He has come for ….
- Forgot …'s drain; he may come again.
- He isn't draining anyone.
- The prisoner is asleep again, and his list is gone. (A hatch already placed stays.)
- Gray & Sons is open.
- The Collection couldn't be opened.
- Gray & Sons is closed.
- No fight is on.

## SylarData

What Sylar's story remembers, through restarts: how far the prisoner and the list have got (stage, the list's Entry entries, the hatch into Level 5), each player's visits to his cell, who has beaten him (and how often), where each fighter came from (so a restart mid-fight sends them back there) and what anyone dropped in the Collection (handed back when they respawn: he keeps nothing of yours).

## SylarDrain

"Too fast" (docs/sylar.md): once in each player's life, after their Power Level first passes sylar.drainToLevel (6), Sylar comes for them and drains them back down to that Level. What they learned stays learned (a build's points follow the highest Level reached), and the climb back pays no points twice.

He doesn't come at once. Passing the Level sets a time in the player's own active play (sylar.drainMinMinutes to drainMaxMinutes; the Mastery ledger's active ticks, so time away from the keys doesn't bring him closer), and from then on he waits for them to be at home (within AT_HOME of their bed; anywhere, if they have none or he has waited OVERDUE more) with nobody within sylar.drainAloneBlocks: they may well reach 8 first. One visit at a time across the server, never while a sighting, the duel, the Collection or a Company visit to them is running, and never once he is beaten.

The trick (the user, December 2026): he comes as a Company agent, in a borrowed body drawn by the Shapeshifting client (wear). He walks up to their door and knocks (indoors) or to them (outside), lets himself in after three rounds of knocks, and talks to them in the dialogue box as Agent So-and-so, notebook in hand: reports of someone growing strong very fast, their name. Their answer gets one line back while the agent's face comes apart in the shifting plates (REVEAL); the box goes on in Sylar's name, his hand comes up, and the rest is the grip. Walking out on the agent, striking him, a telepath reading him, or someone else turning up drops the act early.

Nobody gets in his way (the user): once the talk has begun, anyone else within INTERFERE of the one he came for (or CROWD of him) is thrown back by telekinesis and told in chat they'll be next; whatever they throw at him goes back at them, blows, shots and harmful effects alike (struck, impact, effect), though a blow never leaves a player under SPARE health. Kept at it MEANS_IT times, someone above the Level is next: due now.

The grip's timing and the held body's path are SylarGrip's, shared with the drawing: the client holds its own body on that path (client/SylarGripView), the server only corrects drift. He drains them when the talk reaches "This should slow you down", or when they walk out of it; the level drops as the last tooth of the drain reaches his hand (DRAIN).

*begin*

- He never drains anyone here (sylar.drainToLevel = 0).
- He is busy (…).
- has no power for him to drain.
- is Power Level …; he drains only above ….
- He only walks the Overworld.
- They aren't playing.
- No ground for him to stand on near ….
- He couldn't be made.
- He couldn't be placed.
- , to their door
- , to their home
- , by an operator

*tick*

- His grip loosens, and the man in the dark coat is gone. He wasn't finished with you.
- I can see you're not going to make this easy.

*knocking*

- Three knocks at your door.
- Company. A word, if you've got a minute.
- I know you're in there. I'll let myself in.
- The door opens. He lets himself in.

*agent script*

- Hello. Sorry to trouble you at home.
- Hello. Sorry to stop you. This won't take long.
- He holds up a card: PRIMATECH PAPER, a name, and nothing else. He has come alone.
- Agent …. We've had reports from round here. Someone getting very strong, very quickly.
- Your name keeps coming up, ….
- So I have to ask. Have you noticed anything... different about yourself lately?
- Funny. That's what they all say.
- Who gave you my name?
- Nobody had to. I've been keeping count myself.
- I think you should leave.
- I will. When we're finished.

*reveal*

- Shh. Don't fight it. It only gets tighter.

*talk ended*

- Leaving? We're not finished.

*held*

- . Power Level …. I've been keeping count.
- You're learning too fast. Faster than you can understand what you're holding.
- Do you know what happens to someone who grows faster than they understand?
- Why are you doing this?
- Because I've seen it. Someone took in more than they understood, and you saw what was left of the city. You were there.
- And because I'd rather what you have is still whole the day I come for it.

*ending*

- This should slow you down.
- There. Level …. Everything you learned is still in there; you'll find it again on the way back up. Slowly, this time.

*others*

- said the same thing you're about to say. I slowed them down anyway.
- all said the same thing you're about to say. I slowed them down anyway.
- next. I'll find them alone, the way I found you.
- And …... not yet. When they climb this far, they'll get the same lesson.
- Nobody else has climbed this far. Just you. You should be proud. Briefly.

*names*

- and the others
- and

*drained*

- There. Level %s. Everything you learned is still in there; you'll find it again on the way back up. Slowly, this time.
- Your Power Level fell from %1$s to %2$s. What you learned stays learned and your points are still yours; everything above Level %2$s waits until you climb back.

*meddle*

- That was a mistake.
- Hm. Company. We'll have to skip the rest of the questions.
- Stay back, %s. This doesn't concern you yet. Keep interfering and you'll be next.
- Again, %s? Keep this up and you'll be next. I'll make sure of it.
- %s. You're next. You've made sure of that yourself.

*answer*

- That was a mistake.

*read*

- Under the agent's thoughts there's someone else entirely. Someone counting.
- Ah. You can hear me thinking. That's a shame.

*due now*

- isn't above Power Level ….
- is due now; he comes when they are next home, alone and quiet.

## SylarDuel

The duel on open ground (docs/sylar.md, "The duel"). After enough sightings, Sylar takes a player (and whoever stands with them) to flat, dry land nearby, draws a brass ring round it, talks, and fights them with what he has taken: real moves of Telekinesis, Space-Time, Flight and Shapeshifting from the gifted mobs' own kits (gifted/MobMoves), which he picks one at a time (direct). Every one of them is telegraphed as it is for any gifted mob.

Nobody dies here, and nobody leaves anything behind. A blow that would kill a fighter knocks them down instead: three seconds in the dark while he reads them, and then they are back where he took them from, weakened for a minute, with everything they carried. When the last of them goes down the duel is lost; he comes for a rematch some days later. Take half his health and he stops ("Not yet. Not here."), flies up and folds away: the duel is won, he stops watching the winners, and waits for them at the End.

One duel at a time, server-wide. Never saved: a restart sends everyone home (SylarEvents.login).

*talk*

- Again, then. You've rested. So have I.
- Here. Open ground, no walls, nobody to call. Just us.
- You never saw me. I saw you.
- You saw me
- . You caught me at it
- The rest of the time I was reading you.
- You never let me finish a page. I respect that.
- I'm not taking it today. I want to see what it does when it's frightened.
- The ring is mine. Step out of it and I'll bring you back in.

*open*

- A ring of light on the ground. Stay inside it: he pulls back anyone who leaves.

*phase two*

- Enough watching. Show me the rest.

*reveal*

- Only one of them has a mind behind its eyes. That one.

*server tick*

- The ring of light fades and he is gone. You are home, and nothing was lost.

*join*

- Another one. Good. I learn faster with two.

*reel*

- The ring pulls you back! Turn before you reach the edge.

*knockdown*

- Lie still. I'm only looking.

*tick down*

- You wake where he took you from, aching, with everything you carried.

*win*

- Not yet. Not here. I'll see you at the end of all this.
- He folds away. In your pocket: a brass movement, and his pocket watch, still ticking.
- He folds away. A brass movement is in your pocket.
- won from Sylar by
- Where he stood, a black katana is left point down in the ground. Hiro's sword. It's yours now.

*lost*

- He put you down and walked away. He will come back for another look.

*closing*

- Time's up. We'll pick this up another day.

## SylarEntity

Gabriel Gray, who calls himself Sylar. One entity plays him everywhere: a story actor that scenes move by hand (the Last Day, the prisoner in Level 5 and the man behind you, see actor(boolean)), and, once begin is called in the Collection, the boss.

The fight. He keeps the powers he has taken in glass cases round his hall, and every move but his own telekinesis draws on one of them: while he winds a move up, a thread runs from its case to his hand, and that case's glass can be broken. Break it and the power backfires into him and is gone for the fight. What he takes from you goes into an empty case, and breaking that case gives it back. Every telegraph is a brass schematic that assembles as the move arrives (SylarMoves); the numbers are SylarGeometry's.

Three phases (Viewing Hours, Unlocked at two thirds, the Masterwork at one third), the default boss rules (a per-hit and per-second cap, falloff for distant attackers, healing when nobody can reach him, health scaled to the party) and a death scene before the drop. Whether he reached Pod 14 on Night Three or saw the light at 6:14 decides whether his Regeneration and Radiation cases are full (holds).

*stopped*

- He stops every bullet. Use your power, or a blade.

*mind line*

- an empty case
- He is reaching for the case at
- o'clock: …. Break the glass before he closes his hand.
- He is taking your friend apart in his head, piece by piece. Hit him hard enough and he loses his place.
- Every move he makes comes out of a glass case. He keeps looking at them, the way a man checks his watch.

*shatter*

- The case shatters. Your power is yours again.
- The glass at twelve o'clock gives. Whatever was keeping him alive drains out into the dark.

*backfire*

- The case breaks under his hand. His own power turns on him!
- Careful. That was one of a kind.

*update bar name*

- Sylar · Viewing Hours · %s cases
- Sylar · Unlocked · %s cases
- Sylar · The Masterwork · %s cases
- Sylar · Closing Time

*tick phase*

- Enough looking. Let me show you what's in the cases.
- Every piece at once. This is what I've been building.
- The lights go out. The cases unlock. Break the one he reaches for.
- Pillars rise from the floor. Remember where they are.

*break concentration*

- You break his concentration. He reels.

*go down*

- He's down, and the case at twelve is mending him. Break it!
- He falls, and lies still. The case at twelve o'clock glows, and his wounds begin to close.

*tick downed*

- I took that from someone who couldn't die.

*start dying*

- The watch... stops...

*summon echoes*

- Echo of … O'Clock
- Echoes step out of his cases. Break a case and its echo goes with it.

## SylarEvents

Sylar's hooks into the game: full-strength swings (which break his concentration), the story's clock (the prisoner and the list, SylarStory), and keeping the Collection safe to leave (going home after a restart or a logout, getting back what you dropped in his hall when you respawn).

*unstash*

- What you dropped in his hall is back in your pockets. He keeps nothing of yours.

## SylarFriend

Sylar in a friend's face (Trello #241): he walks up like they would, says hi like they would ("waasssuppp", a crouch, two), calls you what they call you (Nicknames: "egg", never "EgglessEggSalad"), and then does one of the things friends do:
- Ask for something you carry ("hey, do u have any spare gold??"). Throw it to him and he takes it: you trusted him, so he has studied you, and a note thanking you turns up in your pocket the next time you wake.
- Mine beside you ("can we go mine?") with a real pickaxe, a real crack in the stone and real holes left behind: natural stone and ore only, never anything a player built, and only where mobs may grief. He finds ore too easily: he names what is behind a wall before anyone could see it.
- Chat: small talk.

His tell is the one line he writes like himself: capitals, full stops, a sentence a friend would never type. If you carry a radio, his first words come over it (and in their real voice, if both the server and the friend allowed it).

Up close he is no longer caught just for being near (a friend comes near): the real friend coming within FRIEND_REAL, a blow, a read, a Dampener round or saying his name in chat give him away.

*tick*

- You've grown stronger since I last looked. Your hands give it away.
- I always wondered how it feels, using it. You'll have to show me properly.
- Funny. You hold your breath before you use it. I never noticed that before.

*start script*

- hey, do u have any spare gold??
- %s u got any iron? need like 3
- can i have a diamond pls ill pay u back
- got any emeralds? need one for a villager trade
- u got coal? im out of torches lol
- can i get some torches its so dark where im building
- need arrows, u have any?
- got any food?? im starving

*mine*

- theres %s right behind this one trust me

## SylarGeometry

Every position, reach and timing of Sylar's fight in the Collection, read by the server (where things land) and by SylarArt (where they are drawn), so a telegraph assembles exactly as its move lands and a case glows exactly where its glass stands.

The Collection is a round hall in a pocket dimension, rebuilt from the the_collection blueprint before every fight. Its floor is a dial plate FLOOR_R blocks in radius round ORIGIN; twelve glass cases stand at the hours on a ring CASE_R out; in the last phase four pillars rise on the diagonals. Angles are a clock's: twelve toward -z (north), the hours clockwise seen from above, so three o'clock is +x.

The blueprint's @case:N, @cover:N, @spawn:* markers are drafted to these numbers (tools/draft-the-collection.py), and a game test compares them.

## SylarGrip

The timing and the path of "too fast" (SylarDrain): Sylar folds in, lifts the player by the throat, talks, drains them and lets go. One place for the numbers, read by the server (where the body is held, when the drop lands) and by the drawing (client/SylarGripView: the held view and the choke; SylarArt's drain), so the body the player sees rises along the very path the server holds it on, and the drain lands as its last piece seats.

## SylarMimicry

Sylar speaking in a friend's real voice while he wears their face (docs/sylar.md, "Voices"). It is opt-in twice: the server's sylar.voiceMimicry, and the consent of the person whose voice it is (their own client setting, sent by VoiceConsentPayload). Without both, nothing of anyone's voice is kept.

What is kept: the last minute of words a consenting player said, as the voice chat's own encoded frames, in memory only (MindVoice). Nothing is written to disk or the world, and it is dropped when they log out, take their consent back, the switch goes off, or the server stops. A clip is played to one listener only, from where his disguise stands, with a faint metallic ring (ring): the tell.

No voice chat types here: MindVoice is the one class that touches Simple Voice Chat. This class answers "may this voice be kept or used?" (one question, one place) and is read from the voice thread, so it publishes a snapshot once a second.

## SylarMoves

Sylar's moves in the Collection. One idea runs through all of them: he sees how it works. Every telegraph is a brass schematic (a ring, a line, a hand, a wedge) whose parts float apart and slide together, and the move lands as the last part seats. The windup is exactly the schematic's piece length, so what you see is what you get, and every spot is fixed when the windup starts, so moving beats it.

His own telekinesis is always his: Hurl, Reel In, Appraisal and the shove. Every other move draws on one of his cases (hour); while it winds up, that case is open, and breaking its glass backfires the move into him.

*appraise*

- A ring under your feet: get off it!

*grab*

- He has you! Sneak again and again, or have someone hit him hard!
- He has %s in the air. Hit him hard, now, or they lose their power to a case.

*tick hold*

- You tear free of his grip.

*take*

- Your power is in one of his cases. Break the glass to take it back.
- There. Under glass, where I can look at it. You can have it back if you can reach it.

*hours*

- Time is stopping. Stand in a gold hour!

*light*

- He rises over the dais and starts to glow. Get behind a pillar!
- He reaches for Sprague's light and it comes apart in his hands. He never saw how it worked.

*yours*

- Recognise it? Your power. My hands.

## SylarProjectiles

No gun gets past his hand (the user, December 23, 2026: "Make sure in all of sylar's fights he can block bullets even nullifier rounds"). In every fight of his a bullet stops in the air in front of him, hangs there a moment, and the same round goes back at whoever fired it: a Nullifier's and a Longshot's too, from any distance, however many come at once (past MAX_HELD he knocks them out of the air). A round that reaches him while he reels in his Collection still switches his gifts off, but never this. The End has its own rules for what is shot at him (endgame/InheritanceGifts).

## SylarSightings

The sightings themselves (SylarStalk decides when and which). One runs at a time, for one player. Sylar stands somewhere as an actor who cannot be hurt, watching them, his watch ticking (heard only close), a glint of brass at his eye (drawn by SylarArt.drawLive); and every sighting can be caught:
- by looking straight at him for long enough (from far off, a spyglass shortens it; not in the third act);
- by striking him, touching him, moving him (a telekinetic hold), reading him (a telepath or Read the Vibe, ShapeshiftSuspicion.read) or a Dampener round;
- and some by what they are: the real friend standing near you, walking right up to him.

Caught, he says a word and folds away (SPOTTED); left alone until the end, he has studied you (STUDIED). Nothing in a sighting can kill you: the held creeper's blast breaks no blocks and is telegraphed, and nothing else hurts at all.

*spot*

- Sharp. Most people never look up.
- Animals don't stare like that. You noticed. Good.
- You found it. I hoped you would.
- You turned around. Most people don't.
- Not your friend. You knew the moment I opened my mouth.
- There you are. I was starting to think you'd never look.
- You saw me between the seconds. Interesting.
- Eyes on the sky. Smart.
- Quick hands. Keep them.
- Fine. Not today, then.
- Time doesn't stop for you, does it. I'll remember that.
- Say it again. I like how it sounds when you're scared.
- Not yet, then. Another day, another village.

*study*

- You never looked up.
- You walked right past me. Twice.
- I fixed it for you.
- Don't bother turning around. I'm already gone.
- You'd have told me anything. Remember that.
- You blamed the wind.
- I stood right next to you. You never knew.
- From up here you're very easy to read.
- Next time I won't hold it.
- Another time.
- Generous. You'd have given me more, if I'd asked.
- That's page %s of you. I'm nearly finished.

*study key*

- There's nothing in you yet. But it's there, in all of you, waiting to wake. I can hear it ticking.
- I'll come back when it wakes. I'm very patient.
- Your fire doesn't start in your hands. It starts under the breastbone and runs down your arms like a fuse. I watched it twice to be sure.
- I already know where I'd hold a flame like yours. I only need to see the last piece move.
- You don't make cold. You take the heat out and put it somewhere else. I think I know where.
- Ice is only patience. I have plenty of that. Soon I'll have the rest.
- You store it in the muscle like a capacitor, and the arc follows what you mean, not where you point. Elegant.
- I've held lightning before. I'd like to hold yours.
- You don't push water. You persuade it. Every drop near you leans your way before you move.
- Water keeps the shape it's given. So will you, when I'm done.
- We share this one. Yours reaches further than it needs to. You're afraid of what's close.
- Two hands on the same lever. One of us will have to let go.
- You hear the noise under the words, then choose which part to answer. You're kinder than you need to be.
- I wonder what you'd hear in me. Nothing you'd want to keep.
- Your body keeps a perfect copy of itself and puts the pieces back in order. It's the finest clockwork I've ever seen.
- Imagine never stopping. I have. Often.
- You don't fly. You fall upward and correct, again and again, faster than you notice.
- From up there you can see everyone. I'd like that view.
- Your clock runs fast. Not your legs: all of you. You even eat like it.
- You'll always arrive first. I'll always be waiting when you do.
- You hold the second hand still and step between the ticks. I build clocks. I know exactly where you're standing.
- A man who can stop time never runs out of it. I'd like never to run out.
- Everything has a note it breaks at. You find it by listening, then sing it back.
- I've always wanted to hear what breaks.
- You don't vanish. The light walks round you, and your fields are the same trick turned outward.
- Unseen is my favourite way to be. You'd make it easier.
- You feel the weight of stone through your feet and borrow it. Every throw is the ground answering you.
- The ground listens to you. I'd like it to listen to me.
- You learn a gift by standing next to it. We're not so different. You're only politer about it.
- You collect too. Imagine what we'd have together. Then imagine I have it alone.
- Your body forgets itself on purpose and remembers someone else. I've worn a few faces. Yours is very good.
- I'd wear your face to your own door, and they'd let me in.
- You see where the world will tear before it does and slip through the seam. You read it the way I read a movement.
- The future has seams. I'd like to pick at them.
- You're a reactor that learned to walk, and you keep it under your skin by will alone. That's discipline.
- I'd like to know what you're holding back. Then I'd like to stop holding it back.
- You take a thing apart in your head before your hands touch it, then put it back as something else. That's my trade.
- A builder. I'll build something out of you.
- Every nail in this street leans toward you. You don't even hear it.
- There is iron in my blood too. You've thought about that. So have I.
- You keep the sun in your veins. I can see how it's wound.
- It has to run out sometime. I can wait for the evening.
- Every time you cut, there's less of the blade left in your hand.
- I keep looking at you, and you've already left.
- And your heart stops, just for a moment. I can work with a moment.
- So I'll stop looking at you. I'll look at where you'll have to stop.
- You're only as strong as what you're holding. So I wait until you put it down.
- Two seconds. That's how long you're light. I've counted.
- You always look at the ground first. So now I look at the ground.
- All I need is one lamp, held close. You can't reach through that.
- You plant, and then you wait. I only have to not wait with you.
- It all has to come out of the ground first. I will be watching the ground.
- A watch runs down. That's all you do. You only do it faster.
- You have to touch me for it to work. I don't have to touch you.
- One works the hands. All the others only follow. Give me a minute.
- I used to line watches up on the bench. They never all struck at once, either.
- It's a lens. Warm air and a gullible eye. I could have built you out of a hot road.
- I mend watches. You think I can't tell when a face is lying to me?

*read*

- That isn't who it looks like. Behind the face, a watch is ticking.

*card*

- Pocket watch, Gray & Sons
- Mended. It was wearing badly on one side. - G.
- Still warm. The back is engraved: "Ready for collection."
- Something is in your pocket that wasn't there before. It's ticking.

*whispers*

- %s kills since I last looked. Mostly %s.
- You've walked %s blocks. Always in such a hurry.
- %s days without sleep. It shows in your hands.
- You've died %s times. You keep coming back. So do I.
- Nice bed, at %s, %s. I didn't touch anything.
- %s, at Power Level %s. Coming along.

*creeper tick*

- Watch. This is what you look like to me.

*ultimatum*

- Hm. Another time.

*follow*

- %s come with me, theres something u need to see
- its just over here. trust me

## SylarStalk

He watches (docs/sylar.md, "Watched"). Once his cell is open, Sylar shows himself to each listed player now and then, days apart, and only when they are quiet (in the Overworld, not fighting, not in a scene, not asleep, not in the bunker), one player at a time across the server. Each sighting is a moment, never a fight (SylarSightings): catch him at it (spotted) and he folds away with a word; let it run its course and he has learned something (studied). Either way the sighting counts, and a name on his list is owed: one is crossed out at the next nightfall.

The sightings climb in three acts, each asking a higher Power Level (gate): Watched (far off, in a borrowed animal, a calling card), Contact (whispers, a friend's face, a haunting) and Pressure (a stopped moment, a flyover, a held creeper). After sylar.sightingsBeforeDuel of them, at sylar.duelPowerLevel, a friend's face leads them out to open ground and he fights them there (SylarDuel). Beaten there, he stops watching them and waits at the End; the End's finale remembers what he saw (headStart).

All of it is saved per player in SylarData.Stalk. Worlds saved before he stalked are moved on once (migrate).

*tick*

- The ring of light fades. Whatever he wanted, it can wait. You are home.

*witnesses*

- A man in a dark coat was asking after you. Polite. Didn't buy anything. He went %s.
- Someone wanted to know how you use your hands. Odd question. He left heading %s.
- A watchmaker came through, said he had something of yours to mend. Went off %s.
- north
- east
- south
- west

*arrival*

- I came to look at you %s times. You caught me at it %s. Let's see if it was worth it.

*woke*

- A folded note is tucked into your pocket. You didn't put it there.

*thanks*

- A Folded Note
- Thank you for the %s.
- You'd have handed me anything. People always do, for a friend.

*next*

- Sylar is switched off (sylar.enabled = false); nothing moves on.
- He isn't out of his cell yet.
- A sighting is already under way (…).
- The duel is under way.
- He is busy (…).
- Nothing could start for … here (no open ground or line of sight nearby?).
- Started for …: ….

*show*

- Sylar is switched off (sylar.enabled = false).
- He is busy (…).
- He only walks the Overworld.
- Started … for ….
- Couldn't start the Ultimatum for … (no village … to … blocks away, or no ground in sight there?).
- Couldn't start … near … (no ground in sight there?).

*duel*

- Sylar is switched off (sylar.enabled = false).
- He is busy (…).
- The duel has started near ….
- No open ground for the duel near ….

*cancel*

- The ring of light fades and he is gone. You are home, and nothing was lost.

## SylarStory

How you meet Sylar: the prisoner, and the list. (What follows, the watching and the duel, is SylarStalk.)

He wakes. When anyone's power is first worth his notice (an awakened power at sylar.noticePowerLevel), something under the bunker starts to tick: a hatch is set in the floor of Gray's old cell in containment (placeHatch), and below it is Level 5, where the Company has kept him for a hundred and three years. He is behind glass, polite, and helpful: he tells each visitor something true about their power, and asks them, in time, to pull the release lever.

The list. On the wall by his cell, the Company's watch list of evolved persons: nine old names crossed out in faded ink (whose powers stand in his cases), then LIVING new ones in a careful hand (gifted villagers in real villages, found when someone comes near), then the name of every player whose power is worth his notice. The prisoner knows the names. Nobody told him.

He leaves. His cell opens when a visitor leaves Level 5 having heard him out, when sylar.daysInCell nights have passed, or when someone pulls the release lever (twice: it is stiff), and he thanks them and folds away. Out, he watches the players on his list (SylarStalk); after each sighting one living name is crossed out at the next nightfall and its villager emptied of their gift, unless someone stands guard nearby. When the End is won the people he emptied get their gifts back; from then on a Repair Ticket brings the Collection's fight back.

Server-wide: one prisoner, one list. Its state is SylarData's; the place is LevelFive.

*enlist*

- Somewhere under your feet, something has started to tick.
- In the bunker's containment block, the floor of Cell 3, Gray's old cell, has a hatch in it that was never there before.
- Near the world's spawn, at %s %s %s, there is a hatch in the ground that was never there before.
- Far below the bunker, glass breaks. Somewhere close, a watch is ticking.

*cross*

- Near %s, something ticks in the dark, stops, and moves away. Not tonight.
- Somewhere in the night, a clock stops ticking.

*out*

- Far below the bunker, glass breaks. Somewhere close, a watch is ticking.

*beaten*

- The ring of light fades and he is gone. You are home, and nothing was lost.
- Somewhere, the people he emptied wake up with something back.

*meet*

- %s sits very still. "A man came to fix our clock last night," they say. "Such careful hands. I can't feel it any more. The thing I could do."
- %s. Their name is on the list under the bunker. They don't know they have %s in them yet.

*descended*

- The lift sinks a long way and opens on a corridor of empty cells. At the far end, behind glass, someone is standing very still.
- The lift sinks, and opens on the corridor. At the far end, behind the glass, he is waiting.
- The lift opens. At the far end of the corridor his cell's glass is gone, and the cell is empty.
- Level 5 is quiet. His cell stands empty, and nothing ticks.

*talk*

- A visitor. The first in a hundred and three years. Forgive me for not getting up; the glass is very particular about where I stand.
- Gabriel Gray. I fixed watches, once. I still do, in a way: I look at how a thing works until I understand it. Let me look at you.
- Nothing in you yet. It's there, though, in all of you. I can hear it ticking.
- What you freeze finishes what it was doing when the ice breaks. Catch his blow, turn it round, and give it back. And if somebody near you is about to melt down, hold your Ice Blast on them for twelve seconds: the blast never comes.
- Every stone you lift leaves a hole. Get him into it, then stamp. It shuts on him.
- You throw your lightning at one of them at a time. Join them up first. Then put your hand on the floor, and let it find all of them at once.
- Some of the villagers up there carry something they don't know about. Stand with one a while, and you'll have it too. And watch him when he moves. Whatever he throws at you, you've seen it done now.
- The speed you bank in the air is thrown away the moment you land. Change your mind mid-move with Shift and you keep it.
- Water answers fire. Whip a pyrokinetic and every fire they're holding is out. Soak anyone, and lightning finds them half again as hard.
- When you start to melt down, finish someone weak. It vents what you carry and the warning stands down. An emergency exit, made of someone else.
- Put a foe in a bubble, then push the bubble. It rolls, knocks down everyone in its path, and breaks on the first wall with them inside.
- Crouch, and breathe in. The fire leaves them and comes to you, and they stand there black, waiting for somebody to open a door. I admire that.
- When you go down, you needn't lie there healing. After five seconds, hold Sneak for three and you wake in your bed, whole, nothing lost.
- A borrowed face won't fool something already fighting you. Break its line of sight for two seconds first, then change.
- One note's only a nudge to him. Leave two, a little way apart, and look for the bright line where they cross. That's where you want him standing.
- You can take back more than a mistake. Keep Rewrite the Moment ready, and even dying is only fifteen seconds you can undo.
- You can't drag him, he's too heavy. Drag everything else. Run a loop round the room, come straight at him, and stop.
- You can't empty his head. You can copy it, and then you know what he'll do next. Give it to somebody who's after you, and they'll be after him.
- You strike whenever you feel like it. Don't. There's a ring closing on each of them. Wait for it to land, strike then, three times over, and they come apart.
- We share this one. He holds with his, and that's all he does with them. Yours can use what they've got. Put a sword in one and a shield in the other, and keep something for the end of it.
- Don't build a wall. He'll have it down. Put two things together and stand on the other side of it. He has to break the machine or walk through it, and either way he isn't looking at you.
- Your Lodes come home through whatever stands between. Mind where you stand when you throw them.
- You fill in the sun and spend in the dark. Fight me at noon, if you ever get the choice.
- There is a sword in you, in pieces. I know that sword. I'd count them, if I were you.
- You're late everywhere you go. Where you were is as dangerous as where you are. Think about where you stop.
- The floor complains when you come in. It didn't use to. I'd stand somewhere stronger, if I were you.
- Two shadows and one lamp. Which one do you think is listening to me?
- You have soil under your nails, and something is moving in it. Leave me one. I have time to watch it grow.
- Everything I own ends up in a drawer, ticking. You'd have it dust by the morning. Keep your hands where I can see them.
- I keep looking for the one that matters. You keep handing me another. It's very rude.
- Everybody sees what they're afraid of. I always did. Show me a wolf and I'll look for its shadow.
- Back again. Most people only visit once. I'm told I make them uneasy.
- You came back. You want to know how I knew. I'll tell you everything, in time. Time is the one thing I have.
- Stay as long as you like. There's nothing in here but me and the pod. I've counted every rivet. Twice.
- Do you know what it is to be ordinary? To be told you could be anything, and then find out you're a man who fixes watches? I fixed that.
- They call it a hunger. It's simpler than that. When I understand how something works, I have to have it. Every gift up there is a movement I haven't opened yet.
- My name was on a watch face, once. I took it, because the son my mother wanted didn't exist. Sylar does.
- %s. %s, wasn't it? Such a small, bright thing. They won't miss it, you know. They never knew they had it.
- Another name. He was in his cell all night. Wasn't he?
- He knows the name. Nobody down here told him, and the glass hasn't a mark on it.
- You sat up with one of them last night. Kind. It won't last; nobody can watch every door.
- Have you read to the bottom of the list? I wrote your name there myself. It's next.
- There's a lever behind you. Two keys, the sign says. The keys rusted away before your grandparents were born. You'd only need to pull it.
- Still haven't pulled it? It doesn't matter. I'll see you soon, either way.

*read*

- A Company watch list of evolved persons. The old names are crossed out in faded ink. The last few were added lately, in a careful hand.
- At the bottom, in the same careful hand: your name.
- and
- Crossed out since you last read it, in ink that is still wet: %s.

*lever*

- The lever is already down. His cell stands open.
- The lever is stiff with a hundred years of rust. It gives a little. Pull it again to open his cell.

*release*

- The lever drops. His glass slides out of its frame and shatters across the floor.
- Thank you. A hundred and three years, and you're the one who finally listened. Now. Let me show you how you work.
- Far below the bunker, a cell stands open.

*journal*

- a village near …,
- w|You have seen him
- , and caught him looking
- w|He watched you work
- without being seen.
- w|You stood him off on open ground. "Not yet. Not here."
- w|He put you down on open ground
- , and sent you home.

*next*

- Sylar is switched off (sylar.enabled = false in the common config); nothing moves on.
- He is awake. The hatch is at
- ; … is on his list.
- His cell stands open; he is out and watching. Use it again for …'s next sighting.
- He is gone (the End is won). A Repair Ticket brings the Collection's fight back.

## SylarUltimatum

The Ultimatum (Trello #241, December 2026: "He might even teleport to you speaking about a village at certain coordinates to distract you, saying he did something, such as planting a bomb somewhere or threatening a villager. You'll then get a timer to go and save them that will give you enough time to reach the village."). A third-act sighting (ULTIMATUM): he folds in a few steps away, names a village and what he did there, says how long you have, and folds away. Then a bar counts down, long enough to get there at a walk and some to spare.
- The clockwork (BOMB): a ClockworkCharge somewhere near the bell, ticking. Hold use on it for three seconds to take it apart, carry it out of the village, soak it, shock it, switch it off, or hold it still with a power. If it goes off in the village it really breaks the village round it (only where mobGriefing allows, never what a player built) and hurts whoever stands near; the village rebuilds over two days.
- The hostage (HOSTAGE): one of the village pinned where they stand with the same works round their neck. Undo it, or he takes them.
- The lie (LIE): nothing is there. He wanted you looking the other way, and a name comes off his list while you run. A telepath hears whether he is lying as he says it; nobody on the band calls for help.

One runs at a time (he is one man). The server keeps the clock: the charge only shows it (fuse), and its last ring on the ground (ChargeArt) reads LAST and REACH from here.

*named*

- Don't run. I'm not here for you today.
- Stand still a moment. I've come to give you something to do.
- You'll want to hear this. Somebody else certainly would.
- There's a village at %s. Somewhere in it, a little clockwork of mine is counting down.
- I left something ticking in the village at %s. Small. Brass. Very precise.
- There's a village at %s. I've put a collar of mine round the neck of %s. It counts.
- At %s, %s is standing very still, because I asked them to. There's a clock at their throat.
- You have %s. I timed the walk myself, so don't dawdle.
- %s. That's enough, if you don't stop to think.
- Go on. Show me how fast you are.
- I'll be watching the clock. And you.
- Hitting me won't slow it down. Go.
- half a minute
- a minute
- a minute and a half
- %s minutes
- %s and a half minutes
- their %s
- one of their villagers
- our %s
- one of us
- Someone
- His mind shows you the place as he says it, and the clock in it. He means it.
- Behind his words his mind is somewhere else entirely. Nothing is waiting there: he wants you looking the other way.
- Sylar's clockwork  %s  %s
- %s, held  %s  %s
- Undoing %s%%
- Something's ticking somewhere in the village and we can't find it! A man in a dark coat said you'd come. Hurry! %s
- He's done something to %s! They can't move, and there's a clock at their throat! %s
- Its second hand jumps forward. Blows only bring it sooner.
- Heat reaches the clockwork's works.
- Thank you. Thank you. I couldn't move.
- %s took his clockwork apart with %s to spare.
- %s switched his clockwork off with %s to spare.
- His clockwork's works seized in the wet, with %2$s to spare.
- %s stopped his clockwork with one shock, with %s to spare.
- His clockwork has stopped, with %2$s to spare.
- %s is free: %s undid his collar with %s to spare.
- His clockwork went off clear of %s. Nobody there was hurt.
- His clockwork went off in %s.
- He came back for %s. They are gone from %s.
- Nothing in %s was ever ticking. Nobody there has seen him.
- Somewhere else, while you ran, a name on his list was crossed out.
- Faster than I measured. I'll measure again.
- You took it apart. Did you look at how it was made, at least?
- Good. I wanted to see what you'd do with a deadline.
- Carried it out. Practical. I wouldn't have thought of that.
- Out of the village, and off it went. You're learning how things work.
- You were late. They'll remember who they waited for.
- It kept perfect time. You didn't.
- Time's up. They're with me now.
- I did tell you how long you had.
- You came all that way. I didn't.
- Thank you for the time. I put it to good use.

*rush*

- Hitting me won't slow it down. Go.

*bar*

- %s, held  %s  %s
- Sylar's clockwork  %s  %s
- Undoing %s%%

*call words*

- He's done something to %s! They can't move, and there's a clock at their throat! %s
- Something's ticking somewhere in the village and we can't find it! A man in a dark coat said you'd come. Hurry! %s

*struck*

- Heat reaches the clockwork's works.
- Its second hand jumps forward. Blows only bring it sooner.

*saved*

- Thank you. Thank you. I couldn't move.
- %s is free: %s undid his collar with %s to spare.

*taken*

- He came back for %s. They are gone from %s.

*lie*

- Nothing in %s was ever ticking. Nobody there has seen him.
- Somewhere else, while you ran, a name on his list was crossed out.

## SylarVoice

Sylar's voice. What he says to a player's face (tell) goes in the dialogue box (story/dialogue/Speech: no character speaks in chat). What he says mid-fight (say, sayNow) is background and stays in chat, paced with the narration about him through a short per-player queue that delivers at most one line every eight seconds, so a fight never becomes a wall of text. Warnings the player must act on right now (the hold, the pin, the escape) skip the queue.

## SylarsWatchItem

Sylar's Watch, what he leaves behind when he falls. Once a life it takes you back five seconds: where you stood and how hurt you were. While you carry it, it keeps the last five seconds of you (every other tick); using it sends you back along that path the way Rewrite the Moment does, then it won't wind again until you have died.

*rewind*

- The watch won't wind again until you've died.
- Carry it a moment longer: it hasn't anything to give back yet.
- The hands spin back. Five seconds undone.

*append hover text*

- Use: go back five seconds, to where you stood and how hurt you were.
- Once a life. It winds again only after you die.

## Unbound

Nothing but a power holds him (the user, December 24, 2026): "Other mods, if he is stuck and cannot move, he can quite literally control space and time - he can teleport out and get away from the player trying to use it to fight another one. He might launch the player trying to use the item against him."

Each Sylar has one of these. Meddling refuses what another mod tries on him at the door and says so here (attempt); and every tick it asks whether he can move at all (watch), whatever stopped him: his own ticks missing, his feet going nowhere, or every way out walled up. Either way, as soon as he is between moves (idle), the brass he sees everything as closes round him and comes apart (SYLAR_UNBOUND), he steps out of the second he was in and into the next beside somebody else, and leaves whoever did it alone for a while (prefers). Half the time, and always the second time, they are thrown: a ring under their feet first (FLING ticks to get off it).

Ours still hold him: a Super (OwnClock), a power's walls (TemporaryBlocks), ice, a dampener.

*step out*

- Nothing like that can hold him. Only a power can: use a Super.
- You brought a cage. For me.
- I saw how it worked before you'd finished pointing it.
- I live between one second and the next. What did you think a box would do?
- Somebody else's toy. You have a gift, and you brought me somebody else's toy.

## UnboundAdmin

What holds Sylar (Unbound, OwnClock) in the admin console: how each one fighting now stands, and each answer of his by itself.

*starts*

- Step out (as if this player trapped him)
- Throw this player
- Stop him as a Super does

*start*

- He isn't fighting anyone in …'s world.
- He stepped out, and leaves … alone for … seconds if there is anyone else to fight.
- There is nowhere clear for him to step out to.
- The ring is closing under …: off it in time, nothing happens to them.
- is too far from him, or watching.
- He stands still for … seconds.
- A Super stopped him a moment ago: the next can't for … seconds after it.

*let go*

- Nothing holds him, he is leaving nobody alone, and stopped time can catch him again.

## Lines kept in the language file

*sylar narrate behind*

- Behind you, a watch is ticking.

*sylar say behind*

- You worked it out. Most of them never do. They just hear the ticking, and then they don't hear anything at all.

*sylar warn clock*

- He steps into your time! It had him for a second. A Super holds him longer.

*sylar say clock stopped*

- You stopped the clock. And now it's just you and me in here.

*sylar say clock slowed*

- Slower? Fine. I'll walk at your pace.

*sylar friend radio*

- yo %s u there?
- %s where r u
- hey %s u on? come here a sec

*sylar friend greet*

- waasssuppp
- yo %s
- heyyy %s
- sup %s
- %s!! there u are
- hiii

*sylar friend nag*

- pls
- just throw it lol
- %s?? pleaseee

*sylar friend nevermind*

- ok nvm lol
- its fine ill find some
- wow ok

*sylar friend thanks*

- ty!!
- thx %s ur the best
- omg tysm

*sylar friend thanks wrong*

- lol thats not what i asked for but ok ty
- uh. thanks i guess

*sylar friend mine*

- can we go mine?
- wanna go mining? ill help
- %s lets go mining

*sylar friend mining*

- this pick is so slow lol
- u found any diamonds yet
- careful theres lava down here somewhere
- lol
- wait i think i hear a zombie

*sylar friend chat*

- what r u working on
- nice
- this world is so big lol
- have u been to the village up north
- brb
- lol
- %s ur so much stronger than last time

*sylar friend bye*

- gtg, cya %s
- ok i gotta go, later %s
- brb dinner

*sylar city wake new*

- Well. This is new.

*sylar city wake stopped*

- I stop the clock. Nobody stops it on me.

*sylar city wake two*

- And there are two of you. One in there, watching him die. One out here. Now, how did you do that?

*sylar city wake holding*

- Somebody is holding all of this still. Let's see what happens when they can't.

*sylar city butterfly piece*

- Oh... there it is. The piece I was missing.

*sylar city butterfly idiot*

- Ha ha ha... Oh, the butterfly effect... you idiot.
