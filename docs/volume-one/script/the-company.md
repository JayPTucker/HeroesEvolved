# The Company: every word of it

Agents, investigators, convoys, raids, camps, drones, cuffs and door knocks.

Taken from the code of commit `73bb94f4`, class by class, in the order the code holds it. Under each class is what it
was for; an *italic* line is the method or list the lines under it came from. `%s` and `…` stand for a name or a number
the game filled in. How the player met all this is in the player pages beside this folder.

## Breacher

A raid's breacher flushes out whoever hides. He opens doors on his way in; with mob griefing on, he smashes the glass between him and someone he can't see; and at anyone out of every agent's sight for BANG_HIDDEN (or sitting in one place as long), he winds up and lobs a Flashbang over their cover, if the arc is clear.

## Camp

Where the taken are held (December 2026). When the Company takes someone with a gift (Taken), it holds them for a day in a camp out in the wild, NEAREST to FURTHEST blocks from where they were taken, before they are moved and turned into one of its assets. The camp is the company_camp blueprint (CampLayout): a chain-link fence with floodlight masts on its corners and a gate on the south, three caged pens in the middle (they are held in the middle one), tents, a command post, drone pads, a watchtower and the vans that will move them; two guards walking a round of the pens, a Suppressor at the cell, and drones overhead (searchlights at night).
- Finding it: the band whispers where it is (to anyone with a radio, and anyone who saw them taken), the villages talk about the lights, and at night its floodlights sweep the sky (COMPANY_CAMP_LIGHTS).
- Getting them out: open the cell's gate (or break a bar), and they follow you; get them past the fence and they are free (FREE): they go home with their gift, their village's guardian.
- Unseen or not: a guard sees only what is in front of him (SIGHT, half as far crouching, closer at night outside the lights); a drone sees what its light finds. Seen inside the fence and the camp is alarmed: they fight, and the Company remembers who broke in. Get them out unseen and nobody files a thing.
- Too late: a day after it was pitched it packs up, every block back as it was, and they are still the Company's: they come again with a raid.

An operation of the place: its subject is null. Its blocks, and the ground it levels to stand on, are TemporaryBlocks, which put back what was there even across a restart; broken, they drop nothing. What the player sees: docs/company-notices.md, "Where the taken are held".

*recapture*

- You come to back in the cell, cuffed again. The bars are back as they were.

*captive seen*

- The prisoner's working the cuffs! Get in there!
- The prisoner's loose! Take them down!

*inject*

- There. You're fixed, or you will be. Your things are in the office locker. Go home.
- Your blood won't take it. Pity. Your things are in the office locker. Go.
- Something cold floods your arm. The cuffs fall away and the gate swings open. The locker code is %s.

*got out*

- escaped a Company camp
- You're out of the camp.
- You're out of the camp, but your gear is still in the field office locker. The camp won't wait forever.
- walked out of a Company camp. Good for them.

*use*

- A note on the desk: LOCKER %s. You won't forget it.
- Padlocked from the outside.

*open locker*

- The locker's empty.
- The locker's keypad blinks red. Four digits. Someone in this office will have written them down.
- Your gear, all of it, right where you left it.
- The locker opens: %s's gear spills out.
- %s opened the locker: your gear's on the office floor.

*hit*

- This bar won't move. One at the back might.
- The bar comes away with the one above it. You're out of the cell: keep low and get past the guards.
- The bar shifts in its socket... (%s/%s)

*announce*

- blocks
- of
- of you
- On the band, a distress call: "The Company's got …. They're holding them at a camp,
- . A doctor's with them. Somebody get them out."
- On the band, a whisper: "They didn't take … far. A camp,
- . Floodlights. They move them in the morning."
- Floodlights out
- . They've got one of the gifted out there.
- . The Company's holding someone out there.

*tick*

- The camp packs up and is gone.
- The camp packs up and is gone, and … with it. The Company still has them.

*hold*

- The camp's guards are down. Open the cell and get … out.

*alarm*

- broke into a Company camp
- Intruder! Lock it down!

*cell opened*

- You came for me? Get me out of here!
- The door! Somebody's here!

*freed*

- freed someone from a Company camp
- is free. They're going home to …, and their gift will guard it.
- Nobody saw a thing.
- is back! Walked out of a Company camp, they say.

*freed plain*

- freed someone from a Company camp
- is free.
- Nobody saw a thing.
- Thank you. Will you walk me to …? It's the nearest town,
- of here. I'll follow you.
- Thank you. I'll find my own way from here.

*died*

- didn't make it out. The Company packs up its camp.

*strike*

- Your gear turns up again: the Company didn't keep it.

*bar*

- Company camp
- Treatment in …:
- Company camp   …   Moves them in …:

## CampDoctor

What the Company doctor says through the bars to a captured player (Camp, capture/Capture). He is polite and certain: their gift is a sickness, and he is about to cure it. The replies change his next line, not what happens: at five minutes the injection goes in, unless they are out by then.

*talk*

- Awake. Good. Don't pull at the cuffs, you'll only open your wrists.
- I've read your file. All of it. What you can do, and what you've done with it.
- Do you know what you are?
- A person carrying something that should never have woken up. We're going to put it back to sleep.
- Let me out of here.
- Soon. Once you're well. Not one minute before.
- The quiet ones are always easier. Thank you.
- Those disgusting abilities of yours are a disease. A disease can be treated.
- You will be fixed soon.
- , give or take. Then you can go home and be ordinary.
- He taps a syringe against the bars. Something dark turns over inside it.
- Rest. I'll be back with this.

## CampLayout

The holding camp's numbers that the server and the drawing share (Camp, the company_camp blueprint drafted by tools/draft-company-camp.py, and the floodlights' night beams in CompanyArt.campLights). CampGameTests compares the blueprint's @lamp cells with lamps.

## Canvass

A knock at the door (the user, December 2026): now and then, by day, two Company agents walk up to a player's home, knock, and ask whether they've seen anyone doing anything odd. Anyone the Company has Noticed gets a visit, and so do their neighbours (anyone whose bed is within NEIGHBOURS of where it last saw someone it watches), with a power or without one, and anyone another player named at their own door.

Answered (walk out to them, or use the one who talks), it is a conversation in the dialogue box: give them a name (another player, who is visited next; or Claire Bennet or Sylar, who have been on their list for centuries and change nothing), say you saw nothing, say nothing at all, or tell them to leave. Saying nothing, or lying to a Company that already has a file on you, brings a search: they go through the chests in the house and take back Company property (contraband). Saying nothing when they have no reason to search, or telling them to leave, brings a threat: a Nullifier drawn and held on you. Each carries a Nullifier on his hip ({@code CompanyAgentEntity.carryNullifier}), fired first at anyone with a power in a fight. Killed, an agent drops it, and the one who talks drops his log (log).

What the player sees: docs/company-notices.md, "At your door".

*coming*

- Hello? Company. A word, if you've got a minute.

*knocking*

- Three knocks at your door. Open it and step out to them, or use the one who talks.
- Company. We'd like a word, if you've got a minute.
- We can wait.

*not in*

- Not in. Left a card.

*give up*

- Couldn't reach the door.

*ignored*

- Didn't answer. Let ourselves in.
- The door opens. They let themselves in.
- Didn't answer. Left a card.

*card*

- Sorry we missed you. We'll call again.
- - Agent
- Something slides under your door.

*script*

- Afternoon. Sorry to trouble you at home.
- He holds up a card: PRIMATECH PAPER, a name, and nothing else. His partner waits a few steps back, one hand near his hip.
- Someone along here gave us your name. I'm sure it's nothing.
- Agent …. We're asking everyone round here. Have you seen anyone doing anything... odd? Things people shouldn't be able to do?
- I might have a name for you.
- Go on. A name's all I need.
- Get off my property.

*choose*

- . Thank you. The Company appreciates your cooperation.
- Gave us ….
- That's what everyone says.
- Then you won't mind if we have a look round.
- Saw nothing, they say. Searched.
- Thank you for your time. If you do see something, we'll know.
- Nothing to say? That's an answer too.
- We'll have a look round, then.
- Said nothing. Searched.
- Folks with nothing to hide usually say so.
- We know where you sleep, …. Next time, we won't knock.
- Said nothing. Warned.
- Careful. We know where you sleep, …. Next time, we won't knock.
- And now we'll have that look round.
- Told us to leave. Warned, searched.
- Told us to leave. Warned.
- threatened at their door

*story*

- Claire Bennet. She's been on our list since before your grandparents were born.
- ...If you'd seen him, you wouldn't be standing here to tell me.
- Something newer next time. Thank you for your time.
- Gave us …. Nothing new.

*give*

- named at a door
- Someone gave the Company your name.

*start search*

- They step past you into the house and start opening things.

*hurt by*

- hurt an agent at a door

*fight*

- Attacked us at the door.

*power used*

- Used a power in front of us.
- There it is. That's all we needed.
- Got that on camera. That's all we needed.

*drone down*

- ...That was Company property.

*down*

- killed an agent at a door
- Attacked us at the door.
- Neither of us came back.
- The men who came to your door won't be going back. The Company will notice that.

*report*

- Spoke to them.
- Found nothing.
- Took ….
- They went through your things, and took nothing.
- They went through your things. They took ….
- Company property found in their home

## CompanyAgentEntity

A Company agent: a man in a dark suit who stands a post, challenges strangers, and fires tranquilizer darts. Darts are aimed, not instant: a guard stops, raises the rifle, and a thin red line shows where it is pointed for most of a second before it fires. Break his line of sight, or be moving fast, and it misses.

In the present a guard is armed with TaCZ guns instead (armed() armed): a Glock he fires in pairs after the same red sight-line, and the Company taser he switches to when someone comes within seven blocks. Only the past's guards still carry the dart rifle, because nobody may be killed there.

The SUPPRESSOR carries no rifle. He keeps a SuppressorField: near him nobody's power answers, a player's or Gabriel Gray's. Up close he still hits like a man who has done this before.

An agent in the past is nonLethal() non-lethal: you can't kill anyone there, so a blow that would kill puts him on the floor, out cold, for the rest of the night instead. Agents fire on any Sylar tagged LOOSE_TAG: Gray out of his cell.

*knock out*

- The man in the gray suit goes down. The quiet around him lifts, and your power comes back.

*shout*

- Guard: Gray's out of his cell! Put him down!
- The man in the gray suit turns to face Gray.
- Agent: Company! Hands where I can see them!
- Guard: Stop right there! Nobody's supposed to be down here!
- The man in the gray suit doesn't say anything. He just watches you come.

## CompanyAttention

How closely the Company watches each player: an attention from 0 to 100, saved with the overworld. Big moves that villagers see raise it (seen, from every successful activation), and so does ending a village's trouble in front of everyone (deed, from VillageMemory.record); quiet days lower it. CompanyOps reads it to decide when the Company acts. What the player sees is in docs/company-notices.md.

*seen*

- an agent saw
- seen by

*deed*

- ended a village's trouble

*changed*

- Somewhere, someone has opened a file with your name on it. Quiet days close it again, and so does a village you saved covering for you.
- The same man in a dark suit has been at the edge of town three days running. You're being watched.
- The Company has stopped watching you. It's coming for you.
- The feeling of being watched has faded.

## CompanyCommands

/heroesevolved company attention [player] [value], company investigate|convoy|raid|knock [player], company raid wave, company salvage [hurry], company camp [hurry], company calm, and company capture ... (capture/CaptureCommands).

*company*

- recovery team(s) hurried to their next step.
- camp(s) will strike in ten seconds.
- Released … person(s) the Company took.
- Company operation(s) called off.

*taken*

- of
- The Company has taken …;
- with it now as one of its own.

*next wave for*

- No home raid round ….

*bring taken for*

- The Company has taken nobody.
- comes for … as one of the Company's own.
- Couldn't bring … here.

*salvage for*

- No room for a recovery team there.
- A Company recovery team is coming for
- the crater at
- the ground at

*camp for*

- The Company has taken nobody to hold (a convoy or a home raid takes someone).
- Everyone the Company took is already held in a camp.
- Couldn't pitch a camp there (not loaded, or no room).
- The Company pitched a holding camp for … at ….

*start*

- Company … started for ….

## CompanyDrone

The Company's eyes (December 2026, Trello #208): a small four-rotor drone in Company grey, with a red lamp on its nose and a searchlight under it. An operation flies it (orbit, sweep, track, recall) and asks it what it sees (sees): an investigator's drone circles the spot he came about, a convoy's flies over the road ahead, a raid's two sweep the ground round the house with their lights at night.

A few blows bring it down: anything counts fully, and a power that brings fliers out of the sky (OUT_OF_REACH) counts more, or, aimed at it (BossLocks.Lockable), takes it out of the sky at once. It has no mind for a telepath to find. It is never saved (an operation launches its own) and is drawn by client/effects/setpiece/CompanyArt, never by a renderer; CompanyGeometry holds the numbers both read.

## CompanyGeometry

The Company's numbers that its operations and their drawing share (December 2026): its drones' flight, sight and searchlights, where each operation flies them, how long a light must hold someone to mark them. The server (CompanyDrone, Investigation, Convoy, Raid) and the art (client/effects/setpiece/CompanyArt) both read these, so the pool of light a player sees is exactly the ground the drone sees.

## CompanyOps

When the Company acts on what it knows (CompanyAttention), and the operations under way: an Investigation after a big move is seen in a village (Noticed), a Convoy that takes a gifted villager (Watched), a Raid on a player's home at night (Hunted). One at a time for each player, with a rest between.

Operations aren't saved. Their agents and prisoners carry AGENT_TAG and PRISONER_TAG; one that loads again later (a chunk, a restart) and isn't part of a live operation is turned away (an agent) or let go (a prisoner). This class also answers whom an agent on an errand stops (stops), the question CompanyAgentEntity.wouldStop asks.

*sleep*

- You can't sleep with men in suits outside.
- As you lie down, you hear it: someone outside, moving quietly.

## CompanyRecords

What the Company writes down about the world, saved with the overworld: the doors its agents knocked on and what each player said (Canvass), the names players gave it, and everyone it ever took (add). A canvassing agent carries it as his log (log), a written book that falls when he is killed: who gave whom away is written there and nowhere else. Kept short (the newest KEEP of each), and meant to be read by more than this one day (the user, December 2026: "we can use this more in the future").

*log*

- PRIMATECH PAPER / Field canvass log. / Internal. Not for distribution. /  / Kept by
- . / Day …. /  / Ask at the door. Note who talks, who doesn't, and who they name.
- Day …:
- (nobody this quarter)
- STILL AT LARGE /  / BENNET, Claire. / On the list since Odessa. Does not age, does not stay down. Do not attempt alone. /  / GRAY, Gabriel ("SYLAR"). / Escaped Level 5. Do not engage. Report and withdraw.
- Day …: ….
- Day …: … gave us ….
- (nobody has talked yet)

## Convoy

The Company takes someone with a gift: three armed agents and a Suppressor walk a villager out of their village at a walk, the prisoner beside the Suppressor, whose quiet keeps their gift asleep. The village calls for help on the emergency band. Ambush it and free them (every agent down), or it walks LENGTH blocks out and they are gone.

The convoy moves as one point along a straight line away from its subject, at PACE; each member walks to their place round it, and the point waits for the Suppressor and the prisoner. Its agents stop nobody until it is alarmed: someone too close, a power used near it, or one of them hurt.

*start*

- They've taken
- ! Men in dark suits are walking them out of … to the …!
- Let go of me!

*name*

- one of …'s people

*tick*

- My gift... I can feel it again!

*watch*

- Drone's got eyes on someone. Stay sharp.
- Company business. Keep walking.

*alert*

- Contact! Protect the package!

*backup*

- Backup's here. Keep them off the package!

*hurt*

- They never saw you coming.

*drone down*

- Lost the drone. Keep moving, eyes open.

*free*

- Thank you! I thought I'd never see … again.
- freed the Company's prisoner
- is free, and walks home to … with their gift awake.

*taken*

- The convoy is gone, and … with it. … won't forget.

*lost*

- didn't live through it.

## Cover

Where an agent can get down out of someone's sight and still come up to shoot at them. Only geometry over the blocks, so the tactics (RaidTactics), the tests and a preview ask the same thing.

A spot is a block he can stand in whose crouched chest the threat's eyes can't see. If his standing eyes can (a fence, a wall, a block and a slab: about chest high), he comes up where he is to shoot (low); if not (a wall taller than he is), he steps to a neighbouring block that can see out (peek). A spot that hides his crouched head too is better than one that hides only his chest (a one-block wall).

## FieldTech

A raid's field tech sets down an Ability Dampener pylon near anyone with a power. He kneels with it for PYLON_KNEEL, the place fixed when he starts, while a ring the size of its field fills on the ground round it; then it stands, and its field spins up on its own. Hit while he kneels, he stops and tries again later. The pylon is the raid's (RaidPylons): taken away when the raid ends, broken by anyone's bullets or arrows, and spent when it breaks.

*start*

- Setting the pylon!
- A field tech kneels to set a Dampener pylon: hit him and he stops. Standing, it quiets powers in its ring; break it by hand, with explosions, or with four bullets or arrows.

*set*

- A pylon stands up out of the grass, humming. Inside its ring, powers will go quiet: break it.

## Flashbang

A breacher's flashbang: a grey canister lobbed along a fixed arc to where its target stood when he wound up (moving beats it), that lands, hisses, and draws a white ring of its reach on the ground that closes as the fuse burns (bangRing). Then it goes off: anyone inside the ring who can see it is blinded and slowed, longer if they were looking at it. It hurts nobody.

*bang*

- A white bang, and the world rings.

## Investigation

The first thing the Company does about someone it has noticed: a man in a dark suit walks into the village where a big move was seen, lets a drone up to circle the spot (CompanyDrone), questions three of the villagers who were there (question and answer over their heads), makes notes at the spot and walks away. What he leaves with depends on the player: his notes (only what he was told, if his drone was shot down), nothing (a village that owes them covers for them; a telepath takes the afternoon out of his head; someone lifted his notebook where he couldn't see), or nothing ever again (killed). His notebook is the Company's file on them (file): whoever takes it can read it.

*question*

- Did you see who did this?
- Anyone round here with... unusual talents?
- Take your time. What did you see?

*cover*

- Never saw a thing, mister.
- Nothing happened here.
- Must've been the weather.

*start*

- A man in a dark suit is walking into …, toward where you were seen.

*tick*

- He opens a case and lets something go: a drone climbs over the roofs and circles where you were seen.
- Afternoon. Quite a mess. You wouldn't know anything about it?

*answer*

- It was …! …!
- Everyone saw. ….
- Ask …. They live up the way.

*seen*

- They did things nobody should do
- Fire, out of their hands
- Ice, out of nowhere
- Lightning from their fingers
- They flew right over the roofs
- Too fast to see
- They glowed like the sun
- The water moved for them
- Things flew about on their own
- A sound that broke every window
- They were here, then they were there
- The earth stood up for them

*notes*

- ...Where's my notebook?

*wipe*

- You take the afternoon out of the agent's head. He looks round as if he has forgotten why he came.

*power used*

- There you are.
- Got you on camera. That'll do.

*drone down*

- The drone over … drops out of the sky in a shower of sparks.
- ...That was Company property.

*lift*

- I'll keep that, thank you.
- an investigator caught you reaching for his notes
- And I know your face now.
- You lift the notebook out of his hand. He hasn't noticed. Yet.

*file*

- PRIMATECH PAPER / Internal. Not for distribution. /  / SUBJECT: … / STATUS: … / OPENED: day … /  / Seen at …, near …, ….
- WHAT WAS SEEN / …. /  / Witnesses questioned: ….
- / Photographs: taken from the air.
- / Photographs: none (drone lost).
- / (none yet)
- Bring the subject in. At night, at home. Suppressor goes in first.
- Escalate. Remove the gifted from villages near the subject before the subject finds them first.
- Keep watching. If it goes on, we start with the gifted around them, and then we come for them.
- ASSESSMENT / Gift confirmed. Used in front of witnesses. /  / RECOMMEND / … /  / - Agent
- Company File:

*down*

- killed an investigator
- The man who came asking about you won't be going back. The Company will notice that.

*resolve*

- The man in the dark suit leaves … patting his empty pockets. Somebody has the Company's file on you.
- The man in the dark suit leaves … with an empty notebook, and no idea why he came.
- 's people told the man in the dark suit nothing. He leaves with an empty notebook.
- an investigator read the traces
- The villagers said nothing. The ground said plenty. The man in the dark suit leaves … with his notes.
- an investigator filed what he was told
- The man in the dark suit leaves … with what the villagers told him, and no photographs.
- an investigator filed his notes
- The man in the dark suit closes his notebook and leaves …. He has what he came for.
- A man in a suit came asking about …. He's gone now. Didn't say where.

## Pursuit

The Company's hunt for refugees on the road (travel/Refugees): two agents come up behind the family and take them one at a time. They go for anyone within GUARDING of the family; anyone within CAUGHT_WITH when one is taken was caught with them. Put both agents down and the family goes on. What the player sees: docs/travellers.md.

*start*

- Two men in dark suits are coming up the road behind them.

*take*

- caught with refugees
- The agent looks straight at you as he takes them. He'll remember your face.

*beaten*

- fought the Company for refugees
- The agents are down. … can go on.

*reached*

- They've reached the village. Fall back.

## Raid

The Company comes for someone it hunts: at night, at home. Thirty seconds of warning (a radio in the dark); for the last fifteen, two drones sweep the ground round the house with searchlights (CompanyDrone). Then it comes in RAID_WAVES waves, each from a new side DISTANCE blocks out, with a quiet of RAID_LULL between them and a raid bar for everyone at home (WAVES): riflemen first; then a Nullifier gunner and a field tech who sets down Dampener pylons (FieldTech); then a breacher who flushes out whoever hides (Breacher); last the Suppressor, whose quiet goes with him, and whatever is left. One more rifleman a wave for each other player there. They fight as a squad (Squad, RaidTactics): from cover, half moving while the rest keep shooting, one going round the side. Anyone a searchlight holds is marked: they glow, every agent turns on them, and if it was before the agents came, they come at once. It ends when the last wave is down, the subject goes down, the sun comes up, or the subject leaves; whatever pylons stand go with it.

*start*

- Out in the dark, a radio crackles. A calm voice: "All teams, the house is lit. Suppressor goes in first."

*next wave*

- The first wave comes now.
- The raid is already ….
- Wave … comes now.
- This is the last wave; cancel calls it off.
- Sent wave … home; wave … comes now.

*spawn wave*

- One more of them than you'd expect, his gun glowing faintly blue: the Company has put a crater's Helixite to use.
- Walking behind them is someone the Company took: …, from
- . Their gift is awake, and their eyes are empty.

*tell*

- Out of the dark, three men in suits with rifles, spreading out as they come.
- A radio: "Second team, go. Tech, get a pylon up." More of them, from another side.
- A radio: "Breach team moving. Flush them out." They come from another side.
- A radio, calm as ever: "All teams. Suppressor's going in." The last of them, and the man in grey.

*show bar*

- Company Raid · Wave
- of

*coming*

- The last of that team goes down. Out in the dark, a radio: "Team down. Send the next."
- They check you're down, then pull back into the dark.
- The sun comes back round the moon. The agents pull back from the light and are gone.
- Dawn comes up grey. The agents pull back into the trees and are gone.
- Out in the dark, someone says "Not tonight." The agents fade back the way they came.

*launch drones*

- Two lights lift over the trees and start to sweep the ground round the house.

*mark*

- A searchlight finds you. Out in the dark, a radio: "Eyes on one. Moving."

*drone down*

- The last searchlight goes out, spinning down into the dark.
- One of the searchlights goes out, spinning down into the dark.

*beaten*

- The last of them goes down. Out in the dark, an engine starts and drives away.
- Gunfire out at
- 's place last night. They say the men in suits came off worst.

*withdraw*

- Lights and gunfire out at
- 's place last night. Nobody's saying what it was.

## RaidPylons

The pylons a raid's field techs set down (FieldTech). They are the raid's, not the world's: taken away when it ends (and by the pylon itself if it finds no live raid owns it, after a restart), broken by PYLON_HITS of a player's bullets or arrows, and spent when they break any way at all, so what drops is an empty pylon.

## RaidTactics

How a raid's agent moves while he fights (his gun goal asks it every tick whether he may shoot now). With cover near: run to it (only while fewer than half his squad are running, so the rest keep shooting), crouch behind it, come up or step out, fire, and get down again; after a few peeks, move up to cover nearer. Hit while he's out, he gets straight back down; walked round, so his cover no longer hides him, he finds another. With none: skeleton-style, he strafes side to side as he shoots, backing off from anyone who comes close.

## Salvage

The salvage race (December 2026): a great meteor that comes down in the wild, on dry ground, draws a Company recovery team. A minute after it lands (DELAY) three agents and two drones come over the rise, walk to the crater and dig its Helixite out (DIG_TICKS, a bar for everyone near). Then one of them carries it away in his arms while the others cover him.
- Get there first: whatever Helixite is gone when they arrive, they can't take. They search, and go for anyone they see carrying it.
- Fight them off: put every agent down and the crater is yours.
- Ambush the carrier on his way out: he drops what he carries.
- Let them go: the Company has the meteorite, and its next raid is one agent stronger (salvaged).

With nobody within WATCH when they come, they take it unseen. An operation of the place, not of a player: its subject is null. What the player sees: docs/company-notices.md, "The salvage race".

*leak*

- On the emergency band, a calm voice that shouldn't be there: "Recovery team to the impact site. On the ground in fifty seconds." Then static.
- Something came down out past the hills, and now there are men in suits heading for it.

*start*

- Three men in dark suits come over the rise toward the crater, drones ahead of them. A Company recovery team.

*to*

- This is it. Get it out of the ground, quickly.
- Somebody got here first. Find them.

*dig*

- Got it. We're leaving.
- The agent lifts the meteorite out of the crater in both arms. They're taking it.

*search*

- walked off with the Company's meteorite
- That rock is Company property. Put it down.
- It's gone. Pack it up.
- The recovery team gives up and goes back the way it came, empty-handed.

*leave*

- The recovery team is gone, and the meteorite with it. The Company will put it to use.
- That rock that came down? The Company has it now. Nobody stopped them.

*beaten*

- fought off a Company recovery team
- The recovery team is down. The crater is yours.

*carrier*

- The meteorite rolls out of the agent's arms, and the rest of them fall back without it.

*down*

- The meteorite rolls out of the agent's arms, and the rest of them fall back without it.

*bar*

- on their way
- carrying it off
- Company salvage  …   Agents …/

## Squad

A raid's agents fighting as one: the cover each has claimed (no two in the same spot), who may run for new cover now (half of them at most; the rest stay down and keep shooting, so someone always covers the man moving), which one goes round the side, and how long the one they're after has been out of everyone's sight or sitting still (a breacher's flashbang answers both).

## SuppressorField

The quiet around a Suppressor: within RADIUS blocks of one who is awake, no power answers, a player's or Gray's. It reaches through walls, as the Eclipse does. Only server-side Suppressors that are standing and awake are counted.

## Taken

The people the Company took (December 2026): a convoy's prisoner it walked away with, a refugee its agents caught on the road. They aren't gone. A day or more later, the next raid the Company sends brings one of them along as an "asset": an illager with their name and their gift woken and turned, fighting beside the agents. Beat the raid and they stand lost with nobody giving them orders (DAZED_TICKS); bring them down or hold them still and crouch beside them, and they come back to themselves (Mercy) and walk home to the village they were taken from, its guardian. Kill them and they are gone for good. Whoever is left when the raid ends goes with it, and comes again.

*beaten*

- stands there, lost, with nobody left to give orders. Crouch beside them before they wander off into the dark.

*died*

- was from …, once. The Company won't use them again.

*brought back*

- brought back one of the Company's own

## Tranquilizer

The Company's tranquilizer darts. Each dart deepens one dose (slower with each), and a third dose within its ten seconds puts a person under. Nobody dies of a dart: you black out where you stand for a few seconds. A sedated Gabriel Gray is how the Company kept him below.

*dart*

- A dart in your arm. Your legs feel heavy.
- Another dart. One more and you're going under.

*go under*

- The third dart. The floor tilts up to meet you, and the lights go out.

## Capture

The Company taking a player (December 2026). A player Downed by an agent is walked up to and cuffed (Cuffs, the Company's own pair); a hood goes on and they black out on the road, and wake in the cell of a holding camp pitched 96 to 160 blocks off (captured), their gear locked in the field office.
- Word goes out on the emergency band to anyone with a radio: a friend can come for them.
- Alone, they can get out: struggle free where no guard sees, work the loose bar at the back of the cell out, slip past the guards, and find the locker's code in the office.
- Seen struggling or out of the cell, the guards are called; downed again, they wake back in the cell.
- Held five minutes, the doctor injects the Shanti strain and lets them go.

The gear (inventory, armour, off hand, baubles in Curios or Accessories slots, a Traveler's Backpack, backpacks equipped with Backpacked) is kept in the player's persisted data, so it survives a death or a logout, and it comes back from the locker, or by itself once no camp holds them.

*hood*

- A hood goes over your head. Hands lift you. The engine's hum, then nothing...

*arrived*

- You come to in a cell. Your pockets are empty, your armour's gone. Through the bars: floodlights, guards, a cabin with FIELD OFFICE on the door.

*dropped*

- The truck stops. Voices argue, a door slams, and they leave you by the road, still cuffed.

*broke free*

- Hands free. Now the cell: one of the bars at the back felt loose.

*login*

- Your gear turns up again: the Company didn't keep it.

*respawn*

- Your gear turns up again: the Company didn't keep it.

## CaptureCommands

/heroesevolved company capture down|cuff|camp|treat|release [player] and company capture status [player]: the downed state, the cuffs and a captured player's camp, by hand. Shared with the operator menu (AdminEvents).

*down for*

- is in creative or spectator: only survival players go down.
- is already down.
- is down for … s
- ; an agent is coming to cuff them.
- ; no agent near to cuff them.

*cuff for*

- is already cuffed.
- is cuffed (an ordinary pair: a friend unlocks it, or they struggle free).

*camp for*

- is already held in a camp.
- Couldn't pitch a camp there (not loaded, or no room).
- is held in a camp at …; treatment in … s.

*treat for*

- isn't held in a camp.
- has had the treatment already.
- The doctor is on his way to … with the syringe.

*release for*

- Your gear turns up again: the Company didn't keep it.
- is free: up, uncuffed, any camp holding them packed up and their gear back.
- wasn't captured.

*release all*

- Freed … captured, cuffed or downed player(s).

## CaptureItems

What capture is done with: the Dampener Cuffs (Cuffs).

## Cuffs

Dampener Cuffs on a player (December 2026). A cuffed player can walk, run, crouch and jump, but their hands are bound behind them: no hitting, mining, placing, using, opening, picking up or firing a gun (Jamming.jammed), and their power is off (Dampening.dampened). The cuffs stay on until a friend unlocks them (crouch and use an empty hand on them) or the wearer struggles free.

Struggling. The wearer is shown one arrow key at a time and presses it. Each right key counts once every PRESS_GAP ticks and moves them STEP of the way out (PRESSES presses, so at best about PRESSES × PRESS_GAP / 20 = 20 seconds and about a minute at a careless pace); a wrong key costs a step back. Struggling is plain to anyone near: the body thrashes, the chain rattles, sparks jump from the cuffs. Being hit stops it: a quarter of the progress is lost and the wearer can't struggle for HIT_PAUSE ticks.

The state lives in the player's persistent data, so it survives logging out; who's cuffed is mirrored to every client that can see them (CuffsPayload).

*cuff*

- Dampener Cuffs snap shut on your wrists. Your power goes quiet. Press the arrow keys shown to struggle, where nobody's watching.

*release*

- The lock gives with a spit of sparks. Your hands are free.
- The cuffs come off.

## DampenerCuffsItem

Dampener Cuffs. Used on a player who can't stop you (downed, asleep, already dampened) or who lets you (crouching): their hands are bound and their power is off until someone unlocks them or they struggle free (Cuffs).

*interact living entity*

- They're already cuffed.
- They'd fight you off. Cuff someone downed, asleep, dampened, or crouching to let you.
- You cuff %s.

*append hover text*

- Use on a player who can't stop you (downed, asleep, dampened) or who crouches to let you: hands bound behind the back, power off.
- Crouch and use an empty hand on them to unlock. They can struggle free with the arrow keys, but anyone near sees it.

## Downed

Downed (December 2026, the user's choice: "Company blows only"). A blow from a Company agent (or its drone) that would kill a player instead drops them: HEALTH health, crawling, no hands and no power, for BLEED ticks.
- A friend crouching with an empty hand helps them up (revive).
- An agent who reaches them first cuffs them, and the Company takes them to a holding camp (Capture).
- If nobody comes, they bleed out: an ordinary death.

Any other blow that lands while they are down is taken as it comes (a second lethal blow kills). Only while the Company is about at all (enabled), and never in creative.

*down*

- You're down. The Company will want you breathing. A friend can still get you up.
- %s is down! Crouch and use an empty hand on them to get them up before the Company does.

*revive*

- %s has nothing left to stand on. Finish it for them.
- %s hauls you to your feet.
- You get %s back on their feet.
