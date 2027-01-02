# Containment Failure: every word of it

The Wither, the Ossuary and Claire's cage.

Taken from the code of commit `73bb94f4`, class by class, in the order the code holds it. Under each class is what it
was for; an *italic* line is the method or list the lines under it came from. `%s` and `…` stand for a name or a number
the game filled in. How the player met all this is in the player pages beside this folder.

## BreachSeedItem

A fragment remembers the way back into the cage.

## ChapterFourGeometry

VOLUME ONE, CHAPTER FOUR, "Fight or Flight", before the Wither that has Claire (docs/wither.md, "The title"): where its lens goes, and when (TitleMove).

The lettering lies on the Ossuary's floor west of the way in, between the pylon and the broken pillar: the open floor nearest them that is as wide as it is. The lens goes east over it and looks up, still high over the floor (over the broken pillar, which filled half the picture from any lower): to Claire first, close, shut in her cage under the crown (the user, December 22, 2026: "Make sure in the Wither cutscene it shows Claire trapped at the top in her cage"). Then it comes down behind their backs as the Wither drops out of its tear before them, and rests by the floor: them, the Wither over them, the card, and her over it all. The arrival itself waits for ARRIVES.

## ChapterFourScore

The music of Chapter Four's title (ChapterFourGeometry), in seconds from its first tick: "Under the Crown" (tools/music/under_the_crown.py). It is what Chapter Five's title has, the great tune from its beginning; the tune's third bar is Claire's own, and has her to itself as the lens comes up to her cage. Its last chord is the Wither's own key, and the Wither's score (client/sound/WitherMusic) comes in under it from ITS_OWN.

## ClaireCage

Claire in the Wither's fight (docs/time-travel-plan.md, "Claire in the Wither's fight"): from her call until a fight is won (story/claire/ClaireData.caged), every Wither fight in the Ossuary has her in a cage of bone bars bound with brass, hung on a chain from the vault's crown over the dais. A gold thread runs from her chest to a brass spool on the floor (ClaireSpool, a lock) and on to the Wither's star.
- It drinks when it is hurt. Of each blow, CLAIRE_DRINK_SHARE is owed; every CLAIRE_DRINK_EVERY ticks it mends what is owed out of her life (never past the top of its phase), and she cries out over her head (never in chat). Her life is a second bar under the Wither's; it falls by what it drank and refills as she heals. Drunk dry, she has nothing to give until she mends.
- Cut the thread (break the spool): it can't drink for CLAIRE_CUT ticks and reels.
- She can't be freed until it dies. Her cage and her body can't be harmed.
- Its death frees her (victory): the bars burst, she drifts down to the dais, the chains fall off, and her talk opens for everyone in the Ossuary, led by whoever dealt the killing blow.

The cage is drawn with vanilla block displays (never saved), she is a story actor, and the thread and spool are drawn by WitherArt from the Wither's synced state (claireState).

*cries*

- Get me down!

*cut*

- %s breaks the spool: Claire's thread is cut, and the Wither reels!

*talk*

- The cage bursts. Claire drifts down to the dais, and the chains fall off her one by one.
- Is it... is it dead? Actually dead?
- Take me home. Wherever that is now.

## ClaireSpool

The brass spool bolted to the Ossuary's floor north of the dais, that Claire's thread runs through on its way from her to the Wither's star (ClaireCage). It is a lock (SHIELD, which every power answers): a power's blows count by the table, an aimed answer takes a share at once, plain weapons do half, and a skull sent back breaks it outright. Broken, the thread is cut for CLAIRE_CUT ticks and the Wither reels. Drawn by WitherArt from the Wither's synced state; this entity is only its body.

## HungerHeart

A Hunger Heart: a crystal of the star's light floating in one of the three bone pylons. In the first phase the hearts feed the Star Ward over the Wither's ribs; from the second they sleep until a heavy move draws on one, and breaking a feeding heart turns the hunger back on the Wither. A heart is a lock target (BossLocks): plain weapons do half to it, a power's blows do it all, a key's hits more, an aimed key a share at once, and a skull sent back shatters it.

## Ossuary

The Ossuary coming apart. Each phase breaks the room, on a schedule the drawing shares (CHANNEL_RUN and the constants beside it): when the vessel breaks, the star's light runs down the floor's channels, the east and west arcs of the wall fall into the breach, and the middle rib, with nothing under its feet, cracks and comes down along the rim as new cover; at Critical Mass the channels fill with fire, the floor cracks open in ember, four more arcs go and the hide between the ribs is torn off and drunk by the star.

From then on the fight uses what broke: the Undertow drags the room toward a fallen arc (broken says which are open), and Vaultfall tears a bare rib out of the vault (tear) and leaves its scar (vaultLanded).

The fight also leaves scars that stay until the room is rebuilt: a pillar the charge hits is broken to a stump, a slam shatters the paving under it, and a beam's end glows and cools to dark stone.

Everything runs on the arena's own clock (tick), so a test can step it, and nothing here is remembered past reset: the blueprint puts the whole room back before the next attempt.

## RiftSkull

A real deflectable Wither skull, with a controlled impact instead of a terrain-destroying vanilla explosion. Sent back by a fighter (Wind Arms, Bullet Catch, a force field, a quake's push, a punch: anything that makes it theirs) it is a counter: it shatters a Hunger Heart outright and hits the Wither past its ward (RETURNED_SHARE).

## RiftWitherEntity

The cage is an actor at the summoning site and a three-phase boss inside its breach. It hovers low over the Ossuary's floor, turns with weight, and fights in chains: a few linked moves fitted to where its focus stands, then a slump with its chest open. Heavy hits during windups break its stance; a charge into stone stuns it.

Each phase is built from locks that powers open (BossLocks, locks): the Star Ward fed by three Hunger Hearts, and its skulls to send back; the brood that carries bone back to mend it, the hearts that feed its heavy moves and backfire when broken, and the Hunger Mark; the discharge, the exposed star, and the hearts again.

*bar*

- The Wither — The Hungry Cage

*break ward*

- The ward shatters off its ribs and throws it down. It is open to you.

*phase changed*

- The Wither — The Broken Vessel
- The Wither — Critical Mass
- The vessel breaks. Its brood will carry bone back to mend it, and its hearts wake whenever it draws on them.
- Its star burns open. Strike the star itself, and when the cage opens, get out of its sight.

*begin death*

- The Wither — Its Star Is Collapsing

## WitherArena

A persistent breach where the Wither was built, an Ossuary rebuilt for each attempt, a way out torn open where it dies, and a safe way home for every participant.

*fight*

- No Wither breach. Open one near the selected player or use the ordinary skull construction.
- The exit stands where it died;
- The exit is tearing open;
- fighter(s) still inside. The Ossuary closes in … s.
- Breach ready. Anyone may enter; the fight scales to who does.
- The Wither is forming and being dragged into its breach.
- Phase …; … / … health; … fighter(s).
- Scaled for a party worth %.2f (health x%.2f, its blows x%.2f, warnings x%.2f).
- Star Ward up: … / 3 hearts feed it (gate at …%).
- Ward broken.
- Hearts: … / 3 unspent
- , heart … feeding
- marked.
- brood.
- Death scene: the star detonates.
- Arriving through the tear.
- Pursuing / recovering.
- ; cracked stance … / ….
- Cancellation returns every fighter and clears the source breach.

*operator start*

- Forming a Wither breach near the selected player.
- A Wither breach is already open, or this dimension cannot host its source.
- Entered the Wither fight.
- Entry refused: wait for the breach to open and leave any current attempt.
- Advanced the live Wither to phase ….
- The Wither's star is collapsing: death scene, detonation and exit.
- The Star Ward shatters: the Wither is thrown down, and its hearts stay dark this phase.
- No live Wither with its ward standing.
- The Wither isn't speaking.
- The Wither stops talking: its wall comes down and the fight starts.
- Its light is gathered back: no new monster rises with a power (hard mode off). Those already touched keep theirs.
- Its light is scattered over the Overworld (hard mode on): monsters spawning on their own may rise with a power.
- No live Wither to defeat.
- No live Wither can advance to another phase.

*greet*

- Claire's fight is a new fight: your lives in it are whole again.
- It comes warded. Break the three hearts in the pylons to bring its ward down, and send its skulls back; your power sees what it can answer. The breach behind you leads home.
- It comes warded, and without a power your answers are the slow ones: break the three hearts in the pylons with a blade, punch its skulls back, hide behind stone from its discharge. It eases a little for you. The breach behind you leads home.

*blast*

- Your shield takes the blast. You slide back, still standing.
- The star goes off like a wall of light. You are on your back before you hear it.

*get up*

- You come to. Where it died, the air has torn open: the way out.

*victory*

- Three heads. One cage. /  / The star was never a heart. It was something the bones were keeping in.
- The twelve eyes of the stronghold are another cage. Eyes alone cannot open it. /  / Two touching frames. Two offerings from gifts beyond Power Level 15. A frame remembers long enough for one traveler to make both.

*fell*

- You fall off the floor and into the breach. The dark takes a bite of you and sets you down at the way in.

## WitherData

A durable entrance and everyone's way home; a restart resets the fight, never a player's belongings.

## WitherEvents

*formed*

- The skulls will not take here, inside the cage.
- The skulls will not take. A Wither breach is already open at %s (%s): only one can be open at a time. Finish or abandon that fight first (an operator can cancel it in the admin console).
- The skulls will not take: this world has no room for a Wither breach.

## WitherGeometry

The Ossuary, the creature's body, its breaches and every attack's shape, in one place: the server's hits, the renderer's rest pose and the telegraphs all read these numbers, so a warning is exactly what lands.

Body points are written in model pixels (as RiftWitherModel builds them): x to the model's side, up from the ground, and forward (the model's -z). point turns them into the world for any yaw and scale.

## WitherMoves

Every move's fixed telegraph and what lands, the hazards that outlive a windup (rolling floor, held beams, bone spires), the fall out of the arrival tear, the phase roar and the death detonation. Positions are fixed when a windup starts and read back from the entity's own fields, never re-aimed.

## WitherSpeech

What the Wither says before it fights (Trello #257): once it has landed and roared, it hangs over the dais and speaks, a line every GAP ticks in chat, while a wall of mint light round the dais (WITHER_HOLD) keeps everyone back. It can't be hurt and doesn't attack until it has finished. Anyone who comes in partway hears the line it is on at once and the rest with everyone else: the speech goes on from where it was, never from the start.

*key*

- Look up. The watchmaker brought me a gift. She mends, and mends, and mends. I have never been so full.
- Every wound you give me, she pays for. Every wound she pays for, she heals. I could do this forever. So could she.
- Little sparks. You built me a body out of grave dirt and bone, and now you stand there waiting to see what you made.
- Look closer. I am a cage, and in the cage is a star that is nothing but hunger. Every one of you smells of supper.
- Someone always builds a room to keep me in. This one is made of bones. The rooms never hold.
- Your gifts woke in the same light I feed on. I can hear it humming in your blood from here.
- Break me if you can. What burns in me does not die with me. It goes out, into your fields and your dark places, into everything that walks.
- So come, then. Let us find out which of us the light loves more.

## WitherTitle

VOLUME ONE, CHAPTER FOUR, "Fight or Flight" (docs/wither.md, "The title"): the chapter's title over a Wither fight with Claire in it, before it begins. ChapterTitles plays it on ChapterFourGeometry's clock; this says when, for whom, and what the fight does meanwhile.
- It begins as the first of them comes in, before the Wither has: its arrival waits for the film, which brings it in, and its speech for the end of it. So nobody is ever taken out of a fight for it.
- Friends come through one by one. While someone who hasn't seen it stands by the breach outside, those inside are given WAIT ticks for them; one who comes later still joins it where it is until HER. After that they come into the fight, and see it at their next.
- Whoever has seen it stands in the room meanwhile, and nothing in it can hurt them: the Wither isn't there yet.
- With nobody left to show it to, the Wither comes at once.

*refuses*

- this server has no Ossuary
- someone else is being shown it
- a Wither fight is on in the Ossuary

## WitherTouch

Hard mode (Trello #257): when the Wither is beaten for the first time in a world, the star that bursts in it does not stay in the Ossuary. Its light falls on the Overworld (WITHER_SCATTER, seen by everyone there, and by the fighters when they come home), and from then on a monster of the Overworld that spawns on its own (the kinds in the MAY_BE_TOUCHED tag: zombies, skeletons and their kin, witches) sometimes rises with a power in it (witherTouchedChance). It is a gifted mob like any other (bestow, origin TOUCHED); it is the one exception to "powers belong to people" (mayCarry).

*scatter*

- Far off, a seam of mint light opens across the sky, and the light comes down: on the fields, the woods, the caves, everywhere something walks in the dark.

*home*

- The sky over home is still full of falling light. What burned in the Wither has come down here, into the things that walk at night.

## Lines kept in the language file

*contained*

- Containment Restored

*phase name*

- Threefold Hunger
- The Broken Vessel
- Critical Mass

*spent*

- %1$s is out of lives, and down on one knee. Still standing: %2$s.

*spent last*

- %1$s is out of lives, and down on one knee. Nobody is left standing.

*spent you*

- You are out of lives. Nothing can hurt you here, and nobody can lift you. If the others bring the Dragon down, you stand up again. If nobody is left standing, it throws you all out.

*spent you sylar*

- You are out of lives. Nothing can hurt you here, and nobody can lift you. The others fight on for you.

*spent up*

- %s gets back up, with one life left.

*spent up you*

- It is down, and you find you can stand. One life, for whatever comes next.

*spent help*

- %s has nothing left to stand on. Finish it for them.

*spent hud*

- Out of lives

*spent hud dragon*

- Get your breath back. If the others bring it down, you stand up again.

*spent hud sylar*

- Get your breath back. The others fight on for you.
