# The Last Day: every word of it

The playable evening in Odessa, the blast, Peter's breach and the film.

Taken from the code of commit `73bb94f4`, class by class, in the order the code holds it. Under each class is what it
was for; an *italic* line is the method or list the lines under it came from. `%s` and `…` stand for a name or a number
the game filled in. How the player met all this is in the player pages beside this folder.

## FilmChunks

What a film's far shots need on every watcher's client. The Last Day's need the city round Ted: they stand in the stasis hall, about two hundred blocks south of ground zero, and a server sends a player only the chunks within their view distance of their own chunk: Ted knelt on bare haze, a lit window floating beside him. So while they're in the hall for the film, the centre of what each is sent (ChunkMap.updateChunkTracking, through FilmChunkFocusMixin) is moved from their own chunk toward ground zero, just far enough that it falls MARGIN chunks inside their view distance, and never so far that the hall round them drops out. The city is held loaded through the run, so there is always something to send. The new world's title flies from the crater to the first town the same way, over an Aim of its own (newworld/TitleLand). Server thread only.

## LastDayBreach

The server's side of the Last Day's ending (LastDayFinale has the timing and the places, shared with the drawing): Peter coming for Guynorman once the fight is over, the stone thrown off him on the drawing's tick, the breach he opens into the stasis hall and who crosses it, and the cinematic once the last of them is through: everyone held still for it, the shockwave through the breach throwing them against the walls, and the dark.

## LastDayCrumble

The city coming apart after Ted's wave (WAVE), round the players where anyone can see it:
- As the front passes, pieces of roof edges and facades are torn loose and fall to the street (real falling blocks with no will to land, landed as rubble by this class), and broken stone, slabs and gravel are thrown across the street.
- From then on the buildings keep shedding: every second or two a section of some facade near someone gives way with a crack and a roar of dust, and comes down.
- Smoke climbs from where the worst of it fell.

Every block is changed through LastDayDamage, so the next day finds the city whole; nothing is changed with neighbour updates, so nothing hanging off a wall drops with it. Primatech (the shelter and its doors), the people under the rubble and anyone standing anywhere are left clear.

## LastDayDamage

Everything the Last Day does to Odessa's street (the rubble on the sidewalks, the holes Sylar tears in the facades, every window the wave bursts), logged with what stood there before, and put back when the day ends so the next one (or the Time vision) finds the city whole. Changes are written without neighbour or shape updates, so a burst window leaves its frame as it was and nothing round it reacts.

The log lives in memory; what's saved is only the box it covers. A server that stops mid-day without ending it (a crash) has the box rebuilt from the city's own plan the next time a day starts (rebuild).

*near*

- changed within …:

## LastDayFamily

Guynorman, a neighbour from the Odessa Arms, and his wife Theresa: the Last Day's people to care about. What the player sees is in docs/the-last-day.md.
- The evening. He's inside the City Market at the end of an aisle by the checkout. The thread of light leads to the spot in front of him (stage); when someone gets there, everyone is brought to it, facing him, and they talk with him together in the dialogue box (group): how they've been, Theresa up the street, twelve years married. Once everyone has their groceries he starts telling them about the fireworks Theresa was promised.
- The rumble. The light comes as that line's dash is typed (cutOff): "What was that??", Theresa's out there, and he makes for the door; the wave comes as they step out (lookedAt).
- Under the slab. The wave brings the market's front down on him, his legs under stone nobody can lift. He calls them over, and begs them to find Theresa (pleaStage).
- Theresa. She's dead under the facade's stone up the avenue. Whoever finds her is told so; on the way back to him, Sylar may take one of them (LastDaySnatch). Back at the slab he asks if they found her.
- Freed. The stone won't move by hand; Peter comes once the fight is over and throws it off him with his power (free, timed by LastDayBreach). He can't walk: carried through Peter's breach into the bunker, he's laid in the stasis hall, and sealed in a pod with everyone else (seal). A hundred and three years later his pod stands open: he woke first, and took one of them into the Helix Ward.

Words said face to face go in the dialogue box; words called out are bubbles over his head. The actors move on the shared rig (story/actor/ActorMotion).

*replies*

- Doing great, thanks!
- Honestly? Not great.

*fireworks*

- Theresa's been on about the fireworks all week. Somebody told her there'd be fireworks over the plaza tonight, and now she won't stop—

*evening*

- Hey! Over here, neighbor!

*greet*

- Well, look who it is! …! I thought that was you.
- Haven't seen you around the Arms all week. Theresa was starting to think you'd moved out on us.
- So how've you been? Doing all right?
- Good! Good. Somebody around here ought to be.
- Me, I'm just glad to be out of the house for once.
- Tell me about it. Feels like the whole city's been holding its breath all afternoon.
- Dogs barking at nothing. Not a bird anywhere. You notice that?
- Yeah? ...Well, hey.
- Whatever it is, it'll keep till tomorrow. It always does. That's what Theresa says, anyway.
- Theresa and I took the day off. A whole day, just the two of us, if you can believe it.
- She's just up the street. Spotted a flower stall and that was the end of that.
- Twelve years next month. Twelve! Where does it go?
- Tell Theresa I said hi.
- Ha! I will. She'll want to know when you're coming over for dinner. You still owe us one.
- Sounds like a perfect day.
- It has been. It really has. Haven't had one like it in a long time.
- Anyway, I'm on milk duty. Go on, grab your things. I'll catch you at the counter.

*fireworks*

- Oranges! Good call. Theresa won't eat anything else this week.
- Oh, hey, before I forget. You doing anything tonight?

*tick*

- What was that??
- That came from up the street. Theresa's out there.

*alarm*

- Whoa— WHOA! What was that??
- That came from up the street. Did you feel that? The whole floor...
- Theresa... Theresa's out there. She's right up there.
- I have to go get her!

*head out*

- I have to go get her.

*tried*

- It won't move. Not by hand.
- It's no use. Not by hand. I already tried.

*pleas*

- Hey... hey! Over here! I'm stuck!
- Help! Over here! By the market!
- Why are you still here? Find her! Please!

*plead*

- Don't— don't try to lift it. You can't. I already tried.
- I can't feel my legs. It's okay. It doesn't matter. Listen to me.
- Theresa was up the avenue, toward the plaza. Right where that light was.
- Find her. Please. Find my wife.
- I'll find her.
- Thank you. Thank you...
- Dark curly hair, a mustard cardigan. She'll be so scared.
- Tell her I'm okay. Tell her I'm coming.
- I'm not leaving you here.
- You have to! Nobody's moving this. Not by hand.
- If you want to help me, find Theresa. Tell her I'm okay. Tell her I'm coming.

*mourn*

- You're back. Did you... did you find her?
- Is she okay? Tell me she's okay.
- I'm so sorry. She's gone.
- No. No, no, no...
- She was just... she was just getting flowers.
- I should have been with her. I should have gone with her.
- Let's get you out of here first.
- ...She's gone. Isn't she.
- I can see it on your face. Oh, God. Theresa...

*seek*

- Theresa isn't breathing. The stone came down on her before anyone could reach her.
- Guynorman is still under the stone by the market. Somebody has to tell him.

*lift*

- No room to lift them here: step clear of the rubble.

*carried*

- My legs... Okay. Okay. Go.

## LastDayFight

Peter Petrelli and Sylar on the Last Day, as one script the server and every client read, timed in ticks from the light appearing. It begins after Ted's first wave (WAVE) has thrown everyone flat: Peter streaks in over the city from the south as people come to, Sylar meets him over Kirby Plaza, and they make three passes there. Then Sylar grips Peter from across the sky and hurls him down the avenue, through the air over the people searching the street, into a building's face (HURLED, the crash). The fight comes down to the City Market: Peter's lightning; Sylar tears two chunks out of the facades and throws them, Peter dodges both and each smashes into the building across the street, bringing stone and glass down on the sidewalk (on whoever is standing there, LastDayRescue); Peter hammers Sylar down into the avenue (SMASH), leaving a crater in the road (CRATER); Sylar lifts himself out of it and throws Peter back; Peter tackles him and hurls him up the avenue into the dark tower by the plaza, then flies back and dives into the light beside Ted.

The client draws all of it from this class (client/effects/intro/LastDayArt), so it reads from the far end of the avenue as well as from under it; the server does what it does to the street on the same ticks. Every blow has its wind-up as a pose of its own a few ticks before it lands (Pose.WIND, story/actor/ActorMotion).

## LastDayFinale

The Last Day's ending, as numbers the server and every client share: Peter freeing Guynorman and opening the breach (Rescue), and the cinematic once the last of them is through it (Finale). Timed in ticks from each one's start (light ticks, as LastDayFight is). What the player sees is in docs/the-last-day.md.

*rescue*

- I'm going to get this debris off him!
- Once I do, jump through the portal I open, and bring him with you, if you want to live!

## LastDayGuide

The Last Day's clairvoyance: a thread of light that shows each player the way to where they should go next. For each goal the day sets (the lobby, the market's checkout and the avenue out front, someone trapped, Primatech's stair, the vault, the stasis hall) it floods a walking-distance map out from the goal through the box the way lies in, over every cell a person can stand in (two blocks of room above something to stand on, a step up or down at a time, through doors), once; then each player's route is a walk downhill on it from where they stand, sent as its corners (LastDayGuidePayload). A map is kept until the street changes under it (forget).

## LastDayRescue

The people on the sidewalks by the City Market when Peter and Sylar's fight comes down the avenue: one for every two players. They stand staring at the light until the chunks Sylar throws smash into the facades above them and bring the stone down (pinnedAt): then they're on the ground under it, calling for help.
- Dig them out. Their legs are buried in gravel, more of it heaped on top and against them: it breaks by hand in under a second (and drops nothing in the city), and what's heaped above slides down to fill the hole, as gravel does. When the last of it is off their legs they're free, but they can't stand.
- Carry them. Sneak and right-click them, or the ground beside them (lift): they're stood up into the ordinary two-arm carry, no clear sight of a body lying among the stones needed. Take them through Peter's breach (or down Primatech's stair). Set down, they lie where they are until someone picks them up again.
- Saved. Through the breach, or down past the turn of the stair, they're safe; in the stasis hall they're laid by the wall.

Whoever is still out when the last player is through (and the cinematic begins) is lost. The stone is logged in LastDayDamage and goes when the day ends.

*names*

- Marisol, a cashier
- Gus, a welder
- June, a nurse
- Ray, a night clerk
- Nell, a retired teacher

*cries*

- Help! Somebody, please!
- I can't move my legs!
- Is anyone there? Help me!
- Please... it's on my chest...
- Don't leave me here!

*tick*

- I'm out... I can't stand. Please, don't leave me here.

*pin*

- over

## LastDayShelter

Odessa's people taking shelter under Primatech on the Last Day. The crowd runs for Primatech when the sirens go (time/intro/VisionCrowd); at the head of the stair in Primatech's lobby each runner is handed here and goes on down, the way the players go (the thread of light's own maps, route): the stair, the vault, the corridor, and into the stasis hall, where they stand along the walls out of the aisle with everyone else.
- Shut out. The players come in through Peter's breach now, so the vault stays open all day; it shuts only when the day is jumped straight to the pods. Then whoever is still on the stair side stays there, pounding on the steel.
- The pods. When the players blink into their pods, the people in the hall are sealed in the hall pods nobody has a claim on (PodSleepers), whoever the players carried down first; a pod left over gets someone who came down before them. A hundred and three years later those pods still hold them.

Everyone here is the scene's (PrologueService.TAG) and goes when the day ends.

## LastDaySnatch

The server's side of Sylar's snatch on the Last Day (Snatch has the timing and the geometry, shared with the drawing). After the wave, once someone is on their way back from Theresa to Guynorman with their hands free, and after a random moment more, at a point in the fight where it can be held (holdable), Sylar breaks off and comes for them: lifts them by the throat and says "You...". The box offers two answers; the moment they answer (or after REPLY_WAIT without one) he begins his reply, and Peter hits him before he can finish. Once a day.

*replies*

- Who— who are you??
- I... don't know what you're talking about...

*answers*

- You don't remember me. Not yet. But I remember yo—
- Don't. I know exactly what you are. I've watched you—

## LastDayWave

Ted's big wave (WAVE), on the server: as its front (front) passes, about half the glass it reaches bursts, pane by pane, so every window is left jagged (round the players, where anyone can see it; logged in LastDayDamage and put back when the day ends), and the shards lie on the ground below (flat glass block displays, no collision, gone with the day); everyone it reaches is thrown flat on their back for DAZE ticks, ears ringing (DazePayload), and held there. Odessa's people go down with them. Anyone already below ground feels it through the rock.

## PrologueCommands

/lastday ready: anyone in the Last Day's lobby says they are ready to go out (the chat button runs it). /lastday go: once the ready ones have waited long enough, go out without whoever hasn't readied. /heroesevolved prologue replay|skip , /heroesevolved prologue snatch (Sylar comes for them now) and /heroesevolved prologue jump [ticks]: for admins and previews.

*replay*

- Replaying the Last Day for … player(s).

*skip*

- Woke … player(s) in the bunker.

*snatch*

- Sylar comes for ….

*jump*

- The Last Day:

## PrologueService

The Last Day: how every new player's story begins.
- Apartment. You wake in your apartment in the Odessa Arms, a block from Primatech Paper, on the Last Day. Everyone meets in the lobby downstairs; the street doors open when all of you are there (or a minute after the last of you woke).
- Evening. The doors open. Odessa is having an ordinary evening; its people talk about their day. You're sent for groceries at the City Market, up the avenue: the thread of light leads in at its door to the checkout counter, then back out front. Twenty seconds after the last of you has been to the counter, the light appears (or when the evening's time is up). Wooden doors open and shut by hand all day (useDoor).
- The light. Far up the avenue, a man begins to glow, and the wave throws everyone down. Guynorman is pinned under the market's front; Theresa is dead up the avenue; Sylar may take someone on the way back; Peter and Sylar fight over the city (LastDayFight, LastDaySnatch).
- The breach. Once the fight is over, Peter throws the stone off Guynorman and tears a breach open into the stasis hall under Primatech (LastDayBreach). Carry him and whoever else is trapped through it. When time is up the breach takes whoever is still out.
- The cinematic. Once the last of you is through, about a minute: Ted goes off, Peter holds the blast in slowed time, Sylar runs him through, time comes back and the blast bursts through the closing breach; the view goes to your own eyes as it comes down the hall at you, throws you into the wall behind and knocks you out (LastDayFinale, drawn by client/effects/intro/LastDayCinematic).
- The pods. Out cold, you're sealed in your own pod without ever seeing it: the dark holds over a few bars of music, then 103 years later...

Then the bunker under spawn wakes you, in the pod with the same number (handOff). One of a group may be drawn for the sealed Helix Ward instead (HelixWard): carried to its private pod and dosed.

*ready*

- Come down to the lobby first: everyone meets there.
- Wait for your friends: %s still getting ready.

*lift*

- No room to lift them here: step clear of the rubble.
- %s is still buried: dig the gravel off them first.

*ready prompt*

- Head out when everyone who woke with you is ready
- You're in the lobby. Click %s or type ready in chat to head out.
- You're in the lobby. When you're ready to head out, click %s or type ready in chat.

*vote prompt*

- [Go without them]
- Open the doors now: whoever is still upstairs can follow when they come down
- Still waiting on %s. Go on without them? %s

*use block*

- Not yet: the doors open when everyone is ready. Still waiting on %s.

*refuses*

- this server has no Odessa
- Odessa is still being built
- Odessa is in use by another scene

*apartment*

- You've left the lobby, so you're not ready any more.

*pods*

- 103 years later...

*hold waiting*

- The guards turn you back into the hall.
- Hold on! I've got him!
- Pick him up! Carry him!
- Through there! GO!
- The barbs bite. Every muscle locks, and the floor comes up fast.
- Someone else's Last Day is still playing. Yours begins when it ends.
- Odessa is being built. Your Last Day begins in a moment.
- Best experienced with Music volume turned up
- The story is told with music. Headphones recommended.
- Music volume: %s%% (Options → Music & Sounds)
- Your Music volume is off: turn it up in Options → Music & Sounds
- Your Master volume is off: turn it up in Options → Music & Sounds

*plate*

- & … more

## PrologueTimeline

The numbers the server and every client share for the Last Day, so the light Ted gives off, his shock waves, the flashes on screen and the moment you're knocked flat always agree. Ticks are counted from the moment the light appears; run is how long the survivors have to reach the safe house (the config's run time, never shorter than minRun).
- The light, while everyone is still in the City Market with their neighbour: a rumble through the floor, screams far off, and small shock waves rolling off Ted (PULSES).
- WAVE: the big one, as they step out to look (the day jumps to it then: LOOK). Each player hears it coming and is made to look at it just before it reaches them (client/effects/intro/WaveApproach). It races down the avenue (front), half the glass it passes bursts, and it knocks everyone flat for DAZE ticks, ears ringing: out cold for BLACKOUT of them.
- SIRENS: the city's sirens, the vault open, the agents calling people in. Peter and Sylar's fight comes down the avenue over the people searching it (LastDayFight). The light grows and surges until the run is up, but nobody sees it go.

