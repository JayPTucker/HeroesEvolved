# Story scenes, Odessa and the bunker: notes for agents

The Last Day prologue, story actors, the Odessa city build and the bunker rework. Read the building skill ([SKILL.md](../../.claude/skills/minecraft-building/SKILL.md)) before changing any scenery. What the player sees: [the-last-day.md](../volume-one/the-last-day.md), [the-past.md](../volume-one/the-bunker.md).

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md).

### The Space-Time vision, played (December 2026)

The user rebuilt the vision as two played acts ([time-manipulation-intro.md](../time-manipulation-intro.md)): the Last
Day's ending held still (grab Sylar's sword), then Ted's side minutes earlier (send Peter off, reach for Ted, his wave),
then the freeze, a rewind of everyone to the arrival and the beginning (Sylar's hand on Ted), Sylar's push, home.
`TimeIntroService` runs phases `SWORD, GRAB, TED, STOPPED, BEGINNING, PUSH`, with beats inside `TED`.

- **A held film is an act.** Act one draws the Last Day's film (`LastDayCinematic`) at a fixed tick: `IntroScene.still`
  and `stillAt(partial)` give the tick, `LastDayCinematic.drawn` draws at it. Only the drawing follows a still; the
  film's camera, bars, hush and hold on the player stay on its own clock (`c`), so walking round a frozen film works.
  The grab spins it back (`stillSpun`) toward `Finale.HOLD` while `VisionSpin` rolls the view.
- **Scene interactions use the Combo key.** `client/effects/intro/VisionReach` claims C before combos do
  (`ComboClient.tick`), outlines its target through `ComboClient.outlined` (Ted; Sylar, who is only drawn, goes
  into the outline buffer by hand) and draws its prompt in the combo prompt's slot. The prompt reads the same
  `VisionGeometry` reach the server checks in `TimeIntroService.reach`, so it never shows where the press is refused.
- **A world that swims with distance:** `DazeView.fuzzy` (0 to 1, set each tick) borrows the menu blur, and
  `DazeView.heat` burns the edges of sight orange. Any scene can set them.
- **One hurt through a protected scene.** Visitors take no damage except the `MELTDOWN` burn while
  `TimeIntroService.burning(player)`, floored at six health in the service, not the event.
- **Scripted one-offs fire when the clock passes them, not on the exact tick.** `VisionFight.tick` crashed Sylar and
  landed Peter only at `t == impactAt/landAt`, so a skip past them (`skipTo`, a preview, the admin's Next beat) left Peter
  in the sky forever and the act stuck. Use a done flag and `t >= at` (`crashed`, `down`).
- **Running back players too.** `CrowdRewind` records civilians, actors (with their pose) and players each tick into
  growable tracks and draws stand-ins on the vision's clock (`IntroScene.visionClock`): a player's ghost is a
  `RemotePlayer` with their profile and a copy of their gear (afterimages are the player), shown only while running back
  and once it has left where that player stands, with its name tag denied.
- **Test players are hard to hurt twice over.** NeoForge's `FakePlayer.isInvulnerableTo` returns true, and
  `ServerPlayer.spawnInvulnerableTime` (60) only counts down in `ServerPlayer.tick`, which game-test players never get.
  To test damage that should land, override `isInvulnerableTo` and zero the field by reflection (`TimeIntroGameTests.player`).
- **Act two's crowd leaves out anyone spawned too near Ted,** so tests compare against `TimeIntroService.crowdSize()`,
  not `VISION_CROWD`.

## The dialogue box: conversations face to face (December 2026)

The first version of Guynorman spoke in chat on a timer, with chat buttons for replies; the user found it "way too
fast" and asked for dialogue like Stardew Valley's. Now a face-to-face conversation is a `Dialogue.Script` the server
plays to one player, a page at a time, in `gui/screen/DialogueScreen`: a parchment box along the bottom, the line typed
out with a blip in the speaker's voice, their portrait and nameplate on the right, replies under a question.

- **Write a conversation as a script.** `new Dialogue.Script().say(line, onShow).ask(question, onShow, option(label,
  then -> then.say(...)), ...).shout(...).narrate(Component).then(action)`; `Dialogue.start(player, speaker, name,
  voice, script, others, onEnd)`. A reply's pages play before the rest; `onShow` is where a pose or a turn of the head
  goes; `onEnd` runs however it ended (finished, Escape, drifting apart, knocked flat), so put what must happen there
  (the Last Day's conversations do). One partner per conversation, and nothing of it goes to chat (except who left a group one); chat is hidden while the box is
  up (`DialogueScreen.hideChat`), or old lines peek out over its top edge.
- **A speaker who isn't built like a person frames its own face.** The portrait is a bust a little above half the
  speaker's height, or the head of a `HeadedModel`; the Wither, whose model is neither, showed the star in its ribs
  (Jay, December 2026). Its renderer implements `entity/client/FacePortrait`: `renderFace` draws the face into a frame one
  unit square, in a pose of its own (`RiftWitherModel.poseFace`), because the live pose turns its heads to the nearest
  player. A new creature that speaks in the box does the same.
- **The server and the box share the typing speed** (`DialogueTiming`, about 30 letters a second with a breath at each
  full stop). A beat can land as a line finishes typing: the fireworks line is a `hold` page (can't be clicked past) and
  the light is set for `DialogueTiming.ticks(FIREWORKS) - FLINCH` after it shows, so the floor shakes as its dash appears;
  then `Dialogue.interrupt` swaps in the alarm script mid-conversation.
- **Face to face goes in the box; called out goes in a bubble.** A box is a screen: the player stands still while it's
  open. Calls across the street are speech bubbles over the speaker. Nothing a character says goes to chat any more
  unless it is background ("No character speaks in chat", below). Don't open a box on
  someone who is running, carrying a stranger, or knocked down (`Dialogue` closes it itself when they're knocked flat,
  picked up or ten blocks apart).
- **Reading time is not lost time.** After the wave, `Run.grace` counts the ticks any member spends in a box (up to 90
  seconds) and the darts wait that much longer; `runTicks()` includes it, so tests that skip to the deadline still
  land on it.
- **Together, one player leads the conversation** (December 2026, the user: "That assigned player is the only one that
  can go through the dialogue ... If the leader of the dialogue exits ... it exits for everyone and they'd have to
  restart the interaction"). It extends the old "lead picks" rule; there is still one `Talk` per conversation, and its
  leader is `Talk.player`.
  - *Only the leader drives it.* `Dialogue.reply`, `advance` and `choose` refuse anyone else; `finish(player)` clicks
    through as whoever leads the talk `player` is in (tests and previews). The leader hands over with
    `Dialogue.handOff(leader, to)` (from the box: `DialogueLeadPayload`, by UUID). Who leads goes to every viewer in
    `DialogueGroupPayload` at the start, on a hand-off and when someone leaves; the box keeps it in a static keyed by talk
    id, so it must arrive **before** the first page (packets keep their order). A one-player talk never sends it, so a
    solo box is exactly as before.
  - *Leaving.* A non-leader leaving (`Dialogue.quit`, Escape, logout, death, drifting off, carried, knocked flat) is
    `leave`: their box shuts, the rest go on, and one grey italic chat line (`dialogue.heroesevolved.left`) goes to all
    of them. Chat is hidden behind the box, so the same line rides in the group payload as a notice drawn over the box
    for five seconds. The leader leaving is `abandon`: `end` for everyone (`onEnd` still runs), `Talk.abandoned()` is
    true, then `Talk.again`'s reset runs and one chat line says it's over (with "talk to them again" only if the reset
    returned true). Alone, leaving is the old quiet `end`. Where something hangs on a conversation having been heard, ask
    `Talk.broken()`: true for all of that and for anything that cut it short (a logout, a death, the speaker gone, another
    conversation taking its place), alone or not. Escape alone is not broken.
  - *Everyone at once is the scene, not a walk-out.* The tick gathers everyone who must leave before acting; if that is
    all of them (the wave knocks the group flat), it ends quietly, with no chat lines and not abandoned. Otherwise the
    others leave first and the leader last, so a leader who goes with them ends it for whoever is left.
  - *Make a conversation startable again with `again`, never by changing `onEnd`.* `onEnd` keeps its contract (runs
    however it ended); `talk.again(() -> {...})` runs after it and undoes what the start and `onEnd` set (Guynorman's
    hello clears `talked`, `asked`, `choice`, `greetedAt`; the plea clears `pleaded`/`begged`; asking after Theresa
    clears `told`/`mourned`, so Peter isn't sent for), and returns false once the story has moved on (`flinched`,
    `freed`). Conversations that start by standing near the speaker would snap straight back open under the group, so
    the reset also holds that off: Guynorman's `clickToTalk` (only a right-click restarts it; cleared at the light) with
    the evening's call-over waiting `RESUME` = 300 ticks; the vision's Peter and Ted wait `TimeIntroService.TALK_AGAIN`
    (60 ticks) and then talk to whoever comes up (Ted's reset also takes back the reach cue). A talk on the story's
    clock (the fireworks line, Peter's rescue talk, Sylar's) has no `again`: the scene goes on without it.
  - *A vote is the one page everyone answers* (December 2026; the user: buttons in the box, nothing in chat). It was
    built for Peter's vote, which is gone (he is always saved since December 23, 2026): no scene uses it now, and
    `DialogueGameTests` keeps it working. `Script.vote(text, onShow, ticks, option...)` makes a page (flag `DialoguePayload.VOTE`) that any viewer
    may click, and may click again to change their vote. Each vote goes to every viewer in `DialogueVotePayload`
    (counts, your own pick, ticks left, who has voted), which the box draws as a tick by your pick, counts on the
    right and a countdown in the footer. It settles once everyone left has voted, when its time runs out, or when a
    voter leaves and everyone remaining has voted: most votes win, a tie goes to the leader's pick if it is among the
    tied, else the first tied option (so make the first option the safe default). The winning option's pages play as
    an ordinary reply, led as before. `Talk.voting()`, `tally()` and `decided()` are for tests and the console.
  - *Replies wrap* (December 2026): a long reply (Peter's loophole line) ran under the portrait. Each reply now wraps
    to the text's width and its row grows (`DialogueScreen.optionTops` keeps the rows for hovering), so write replies
    as long as they need to be.
  - Tests: `story/dialogue/DialogueGameTests` (leader-only, hand-off, a non-leader leaving by Escape/death/logout,
    the leader leaving by Escape/logout/death, everyone taken at once, alone); `PrologueGameTests` walks out of
    Guynorman's hello and right-clicks him to start it over. Its players are `FakePlayer`s that keep their chat lines
    (override both `sendSystemMessage`s); check lines by translation key and argument, since the server's language has
    no mod strings. Photographs: `tools/dialogue-group-preview.init.gradle` (`uitest/DialogueGroupPreview`, two
    `FakePlayer` stand-ins beside the real player): the leader's line and question, the box after handing over, the
    leave notice, the chat line. The multiplayer check's dialogue is a group with a stand-in, so both payloads cross a
    real network.
- **A page carries at most `DialoguePayload.MAX_REPLIES` (8) replies, and `Script.ask` pages anything longer.**
  Talking to Claire at home dropped the connection (December 20, 2026): her menu had grown to nine replies, the
  payload's `ByteBufCodecs.list(8)` threw while encoding ("9 elements exceeded max size of: 8"), and only a real server
  encodes (single-player and game tests never do), so no test saw it. Now the cap is one constant that the payload,
  the vote tally and `Dialogue` share; `ask` with more replies shows as many as fit plus `Dialogue.MORE`, which asks
  the same question with the rest (a later page ends with `Dialogue.BACK`); a vote past the cap keeps the first and
  logs an error, since everyone answers it at once; and the payload itself cuts a longer list, so encoding can't fail.
  Paging is the safety net, not the design: group a long menu yourself (Claire's back and End questions sit under
  *Where do we go from here?*). `DialogueCapGameTests` walks every menu of Claire's and Peter's talks through the real
  codec (`Dialogue.explore` reaches each menu by its own path of replies; `Dialogue.showing` is the page as sent), and
  the multiplayer check's dialogue step sends both talks to a real client.
- **Tests and previews click through on the server.** `Dialogue.advance`, `choose` and `finish` work for game-test
  players, which have no screen; `DialogueScreen.press` and `pick` are the preview's buttons (the box shows in
  screenshots even with `hideGui`). A thenExecute that fails a guarded assertion ends the day (the guard's cleanup) and
  the next wait then reads a null family: make waits null-safe, or the crash hides the real failure.
- **Head angles in `ActorMotion` are degrees.** `Shape.head(nod, turn)` once stored its arguments as radians while every
  track wrote degrees: a nod of -4 turned the head round backwards and the user saw it at once. Write head angles in
  degrees, like `BodyPose`'s. A lying actor's head is held in line with its body (`StoryActorEntity.tick`): a look
  target twists the head of a body laid flat.
- **A portrait is drawn in 3D, and a face is drawn to be seen big.** A speaker standing upright gets a live bust; one
  kneeling, lying or held gets `DialogueScreen.head`: their model's own head and outer layer, turned toward the line and
  lit by its own two lights (`KEY`, `FILL`: the inventory's come from above and behind and leave a face turned to you
  dull grey), with no glow layer (Ted's light covered his eyes at that size). It once blew the 8-pixel face up flat, and Ted's (cap, hair and beard in one brown, a pale cap patch that read as a stripe) looked like a smear
  to the user (December 2026). The box shows a face at nine times a pixel, so an actor's face needs four tones that
  never touch (cap or hair, skin, beard, brows), whites to the eyes, and no noise; `GenerateStoryActorTextures.ted` is
  the one to copy. Check a face by composing the head's faces with the outer layer, upscaled, before photographing it.

## No character speaks in chat: `Speech` (December 19, 2026)

The user: "NO ONE, not a single NPC should be speaking in chat anymore. It's all dialogue boxes unless what they are
saying is supposed to be in the background (during a fight or something)." Every line a character says out loud goes
through `story/dialogue/Speech`:

| Call | Where it goes | For |
| --- | --- | --- |
| `Speech.say(listener, speaker, name, voice, line, shout[, reach])`, `StoryActorEntity.say` | the dialogue box, as a page said in passing (`Dialogue.Script.passing`, flag `DialoguePayload.PASSING`) | anything said to the players: a greeting, a knock, a warning, a scene's lines, a speech to a room (pass a longer reach) |
| `Speech.voice(listener, name, voice, line, shout)` | the same box with an empty frame (`Speech.NO_FACE`) | a voice with no body to show: a radio call, a whisper from someone unseen |
| `Speech.aside(name, line, listeners)`, `StoryActorEntity.aside` | chat, as `<Name> line` | background: a taunt or a cry mid-fight, a team's calls to each other, a crowd, words on the run |

Wrappers that pick for you: `SylarVoice.tell` (box) against `SylarVoice.say`/`sayNow` (his fight voice, chat, paced);
`CompanyOps.Op.speak` (bubble and box) against `Op.call` (bubble and chat); `Asylum.hint`, `LastSignalService.say`.

- **A line said in passing doesn't stop the player.** A conversation's box is a screen and holds them still; a passing
  page that opens a box of its own is drawn over the HUD instead (`DialogueScreen.passing`, drawn on
  `RenderGuiEvent.Post`, ticked on `ClientTickEvent.Post`), lifted above the hotbar, with no hints, no arrow and no
  turning of the view. Making every NPC line a screen would have frozen players mid-chase (agents calling out, a stalker's
  whispers every five seconds). A page for the box already open as a screen shows in that screen.
- **A line joins the box that is up.** If the listener is reading that speaker's box (same entity, frame and name), the
  line is appended (`Dialogue.append`) and comes up as soon as the one before has typed out and had a breath
  (`Speech.BREATH`), so a scene that spoke a line every two seconds keeps its pace; with nothing behind it, a line stays
  `Speech.LINGER` after typing, then the box shuts by itself. A passing page stays up for its time even if the speaker
  is discarded or the scene moves the player.
- **Someone else's line waits its turn; it never cuts a conversation off.** While another speaker's passing box is up,
  the line queues (`Speech.WAITING`, at most four) and opens when the box is free, with that speaker's other waiting
  lines joining it. A line that waits longer than `Speech.STALE`, one said to a player in a face-to-face conversation
  (`Dialogue.start` would end it), and one to a listener out of earshot (`Speech.EARSHOT`) go to chat, as overheard.
- **`Dialogue.of(p) != null` is now true for a few seconds after any NPC line.** Code that waits for a free player
  (Canvass's knock, Mayors, Asylum, the Last Day) just starts a little later; code that must not wait can check
  `Dialogue.Talk.passing()`.
- **Kept in chat on purpose:** Sylar wearing a friend's face (`SylarSightings.speakAs`, `SylarFriend`, its radio line)
  chats as that friend in chat, because the trick is that it reads as a real player's line (the user, December 19,
  2026: "if it was moved to a box it would give it away... since a player can't do that"); the band's small talk
  (`BandChatter`) is background radio. Narration quoting someone (the raid's radio, the salvage team) stays narration.
- **Speech bubbles are not chat** (`village/Shouts`, `time/intro/VisionCrowd`): words called out over a head stay bubbles.
  Narration (what the player notices, what happened) is not speech and stays in chat, one line per beat.
- **Pick `aside` on purpose at the call**, with the reason in a comment: a fight's lines (`SylarVoice` in a fight, a
  boss's taunts) are background; the same speaker addressing the player before or after the fight is not.

## After the way back: Claire, the Wither's cage and the solar flare (December 18, 2026)

The chapter from the way back's end to the flare, as the user settled it (the whole chain, their answers and the loose
ends: [time-travel-plan.md](../volume-one/way-back-plan.md), "The story to the flare"). Players: [claire.md](../claire.md) and
[solar-flare.md](../solar-flare.md).

**2.0 part one (December 20, 2026) changed its end.** Sylar's death no longer starts the flare: whoever lands the last
blow, the cut scene (`endgame/LastCut`, filmed by `client/hole/LastCutFilm`) has the Space-Time user blink in and run
him through face to face; he grips the blade, it heats red and bursts off the hilt into them, which cracks time
(`time/TimeCrack`); after his last words he opens a black hole (`endgame/hole/BlackHole`) whose inrush
(`endgame/hole/Inrush`) tears things from packs and sweeps everyone in the End inside, and the film watches the island
go in after them. Inside it they drift in space and see the sun struck (`HeldPayload`, `client/hole/DriftFilm`;
[new-world.md](new-world.md), "Adrift in space"); when that ends, `client/hole/HeldClient` tells the server (`CrossReadyPayload`) and the
player crosses into the new world ([new-world.md](new-world.md); December 21, 2026: the *To be Continued...* screen
is gone). `SolarFlare.tick` no longer
begins a flare by itself; its code waits for 2.0's new world, and the console still starts it for tests. Story text
that said he "fed the Dragon" now says he kept the light in its shape (Claire's lines stay: they are his cover story,
and his reveal pays them off). The Guide holds none of it. The beats, the held state and what it taught are in the
bosses skill ([built-bosses.md](../../.claude/skills/minecraft-bosses/references/built-bosses.md), "The fall, the change
and the black hole").

**Peter and Claire at his death (December 21, 2026).** Whichever of them is in the End faces him before his last words and
goes into the hole before the players (`endgame/Reckoning`, `ReckoningGeometry`; the bosses skill's
[built-bosses.md](../../.claude/skills/minecraft-bosses/references/built-bosses.md), "Peter and Claire at his death").
`PeterData.crossed` and `ClaireData.crossed` remember it: ask those before placing, homing or talking about either of them
(`PeterHome`/`ClaireHome` already do), and whatever finds them in 2.0 clears them with `comeBack`.

| Piece | Classes |
| --- | --- |
| Sylar's escape: the butterfly effect | `time/wayback/WayBackButterfly`, `ButterflyGeometry`, `client/effects/intro/ButterflyFilm` ("The butterfly effect" below) |
| Her call, one minute after a won trip | `story/claire/ClaireStory` (beats, static, the breach), `ClaireData` (her stage, saved) |
| The breach her radio breaks open | `story/claire/SignalCrack` (where, the crack during the call, the break), `SignalGeometry` (its timing and sizes, for server and drawing), `client/effects/setpiece/SignalArt`; `WitherData.signal` tells it from a built Wither's |
| Her cage and the drink | `wither/ClaireCage` (cage, actor, bar, drink, freed scene), `wither/ClaireSpool` (the SHIELD lock), `RiftWitherEntity.CLAIRE` (synced bits) |
| Her home | `story/claire/ClaireHome`, `ClaireTalks`, `CompanionEntity.Role.CLAIRE` |
| The flare | `flare/SolarFlare`, `FlareData`, `FlareGeometry`; `client/FlareClient`, `render/FlareSkyRenderer`, `gui/FlareHudOverlay`, `network/FlarePayload` |
| Its heat on the land and the living (December 19, 2026) | `flare/FlareLand` (grass, snow, parching, fires), `flare/HeatFatigue` (mobs lying down), `SolarFlare.around`/`world`/`spares`/`fire`; `client/FlareBoiling` (open water boiling); `village/Shouts.shelter` |
| His last words, and the sun struck | `endgame/EndBattle` (VICTORY's lead-in), `EndGeometry.WORDS_TICKS`, `WORD_AT`; `endgame/hole/DriftGeometry`, `client/hole/DriftFilm`, `client/effects/setpiece/DriftArt` and `DriftSunArt` ([new-world.md](new-world.md), "Adrift in space"); `network/EruptionPayload` plays it from the console. It replaced the five-shot eruption film on December 21, 2026 (the user: "the old cinematic ... is really low quality") |
| Console | the "claire" and "flare" rows in `AdminEvents`; `story/claire/ClaireCommands` (`/heroesevolved claire ...`, `flare ...`) |

- **A world that is already past a step is owed it once, checked once.** Claire's call is scheduled by
  `WayBack.home`; a world that won the way back before her story existed would never hear it. `ClaireData.checkedOld`
  is set on the server's first tick (`checkOld(stage == NONE && won)`), and only that first look can make a call
  `owed`. A check on every tick also fired in game-test worlds, where one test's won trip leaked a call into the next.
  The flare does the same with `FlareData.checkedOld` and `EndData.completed`. A console reset sets `checkedOld` too, so
  a reset never brings a call back.
- **Pick a place for something to appear by walking to it** (December 2026, Claire's breach). `SignalCrack.find` floods the
  cells a player could reach on foot from where they stand (doors open, steps up, drops they survive) and draws one at
  random, dry, under the sky, roomy and in sight if there is any. A random angle and a heightmap put it behind walls, on
  roofs and out at sea; this can't. It takes about 8 ms, once. The old six blocks straight ahead opened **on the far side of the wall** in a
  small room, since only the spot itself was checked: `inFront` stops at the first thing in the way.
- **Show what is on the other side of a hole with parallax, not a camera** (`SignalArt.Window`). A point some depth behind
  the hole is drawn on the hole's own face, where the line from the eye to it crosses, scaled by distance and faded near the edge.
  It shifts as the viewer moves, works from both sides, costs nothing and can't stick out of the back.
- **Glass needs a body.** Thin fills with bright outlines looked like wire frames against a day sky. What reads as glass is a
  fill at .35 to .65, lighter as the piece turns to the light, a thin edge, and one band of light that slides with the viewer's
  angle. Low `cloud` billows meant as hanging dust looked like glass domes on the grass, and were dropped.
- **A step's own start must clear itself in tests that cause it.** A won trip in `FrozenCityGameTests` or
  `WayBackGameTests` schedules a real call: their clean-ups call `ClaireStory.reset`, `WitherGameTests.clean` does too,
  and `EndBattleGameTests.clean` clears the flare. A call whose trip is undone (`WayBackData.won` false and not forced
  by the console) resets itself.
- **Wait for someone as a player, not a UUID.** Claire lands beside her leader once they are out of the Ossuary.
  Looking them up in the player list missed every game-test player (`ClaireHome.WAITING` keeps the `ServerPlayer`, the
  rule in AGENTS.md); `ClaireStory.PARTY` and `anchorNow` keep the call's listeners the same way.
- **A countdown in days runs on the world's day time, forward only, and only while someone is on.**
  `FlareData.advance(day, online)` adds `max(1, dayTime - lastDay)` each tick: sleeping skips ahead, `/time set`
  backwards costs one tick, and a world with the daylight cycle off still counts game ticks. Game time would ignore
  sleep; day time alone would run backwards. It always moves `lastDay`, so the time nobody was on is lost, not paid
  back in one jump when someone logs in. "Online" is `SolarFlare.everyone`: the player list plus the bodies tests step,
  since a test's players are never in the list.
- **Say "storm" before "fire".** Until its last day, the flare is a geomagnetic storm that builds (auroras, radio static
  through `RadioVoice.hiss`, in the old world only: reborn.md, "Nothing plays on a radio"; brownouts that stop and never drain: `GridDisruption.brownout`, a gentle field, coming
  closer together by `FlareGeometry.brownoutGap`). Its numbers live in `FlareGeometry` for the server, the sky and the
  HUD. The user's December 18 "Storm, no heat" was replaced on December 19 ("Its last day, building"): `heat` is 0
  before `CLOSE` (.75), then a tenth building as a square to 1 at the hit. The sun's whitening and the sky's bleach read
  the same number (`FlareClient.hit`), and only the swelling waits for the hit (`FlareClient.swell`, eased over its
  flash): a whitening eased over the flash dropped the already-hot sky back to gold for a second.
- **What gets worse after a held peak is a second clock, not a later stage.** The land keeps getting worse for
  `SWELTER_DAYS` after the hit while the flare itself holds at 1. `FlareData.after` counts the days after it the same
  way `elapsed` counts the countdown (world time, only with someone on, capped a day past the worst), and
  `FlareGeometry.swelter(progress, daysAfter)` is the one number the land, the boiling, the fatigue and the client read.
  The console sets it with `SolarFlare.after(server, days)`.
- **Keep a world effect's reach out of a per-player step.** `SolarFlare.step` is one player's body (the gauge, its
  burns, brownouts, static), and tests call it freely; `around(p)` (the real tick only) burns, scalds, shelters and
  lays down within 48 blocks, and touches the land. Batches overlap in one shared world, so a test that called the
  whole thing would light fires and burn mobs in the tests beside it. Tests call `SolarFlare.world(level, theirBox, ...)`
  and `FlareLand.column` on their own blocks, and put out any fire they light in the same tick.
- **Ambient weather is drawn by each client, not sent.** Open water boiling round every player, sent as server
  particles, would be one packet per bubble per player. The server sends only how far the land has gone (a float on
  `FlarePayload`) and scalds what is in the water; `client/FlareBoiling` looks at 48 columns round the camera each tick
  and draws bubbles, steam and the sound on open surfaces, as vanilla draws a bubble column.
- **Land changes from an event follow the world's rules, and post no break.** The flare's land changes need
  `mobGriefing` (as Starfall's craters and an overload's scorch do), its fires `doFireTick`; nothing under full sky light
  missing (`canSeeSky`, so roofs and tree crowns shade), in rain, past the border or where `hasChunkAt` is false. No
  player breaks these blocks, so nothing posts a `BreakEvent`. A tall plant goes with its lower half (`setBlockAndUpdate`
  runs its shape update).
- **Lay a mob down by flags kept on its body.** `HeatFatigue` copies `GuardianDown`: `NoAi` plus `Pose.SLEEPING`, its
  old `NoAi` saved in persistent data, re-laid every 5 ticks, picked up again on `EntityJoinLevelEvent`, stood up at
  night or on Clear. It leaves alone anything already `NoAi` (statues, stand-ins), in the air or water, ridden or
  carrying, carried, down as a guardian, or spared (`SolarFlare.spares`: bosses and lock targets, story actors,
  companions). Each mob's turn is fixed by its UUID (`share`), so "a third of them" is the same third every second.
- **A square sun is square in every part.** Without a shader pack (or under one whose sun is square,
  `IrisLink.roundSun()`), the flare's disc, glows, rays, prominences and bloom all take their outline from
  `FlareSkyRenderer.edge` (1 round; `1/max(|cos|,|sin|)` square, its 48-step fans landing on the corners so edges are
  straight), and the round corona sprites are left out for a second square glow.
- **The flare coming is an energy wave: not a ring, not a curling breaker, not flames.** What the user has turned down,
  in order: a shell growing evenly round the sun (a halo; they wanted "a powerful tidal wave coming toward you"),
  ends that curl over like a breaker ("I don't like how that flare looks on the edges"), and a wall of flame tongues
  ("Needs to be an energy wave... not flames..."). `FlareSkyRenderer.wave(Ink, size, seconds, strength, side)` is what
  stands: ten smooth sheets of light one behind another over a filled body, each a gradient hanging from a thin bright
  crest line, brightness running outward along every crest (`flow`), all of it thinning to a point at each end
  (`thin`). No sparks, no spray, no lumps, no tongues. `Ink` takes the corners, so the space scene draws the very same
  wave on its own sun (`DriftSunArt.wave`): change the look in one place. It grows with `FlareGeometry.front`. Its top
  must face the zenith, and the sun's frame turns over at noon (its local z is up in the morning and down in the
  afternoon), so it is drawn toward `-sin(timeOfDay * 2 pi)`, and round noon the two ways are crossfaded instead of
  flipping. What it took:
  - **Far wider than high** (`WAVE_WIDE`): at 1.9 times its size each way and a crest .9 of its size it stood over the
    sun like a hat or a bell. 2.7 times and a crest near .6 read as a front.
  - **The two sides must not mirror each other** (`own` in `sheet`): the same swells left and right read as wings.
  - **A crest nearly level, then sweeping down** (`keeps`): a crest that falls away evenly made a tent with a point.
  - **Fill it.** Sheets alone were hollow wires; the body behind them carries the colour.
  - **Lay it along great circles.** Points at a fixed angle above a line round the sun bow upward at the sides.
    `point(along, high, side)` puts each column on the great circle through the sun, so the foot is straight on screen;
    heights shrink by `cos(along)`, which narrows the ends by itself.
- **A thin warm colour over a blue sky goes mauve.** The front's body, first drawn as faint orange, photographed as a
  lilac haze: translucent orange blended over daylight blue mixes toward purple. The wave's colour lives where it is
  dense (its filled body and the light under each crest). A
  wide translucent warm layer over the day sky needs gold or white in it;
  save strong orange for thin, bright edges. Likewise `ParticleTypes.CLOUD` over water reads as snowflakes from a few
  blocks away; steam is `WHITE_SMOKE`, with `SPLASH` for a rolling surface.
- **Words before a death scene: a negative age, not a new stage.** Sylar's last words run as VICTORY with `stageAge`
  starting at `-EndGeometry.WORDS_TICKS`; the rupture (`EndBattle.rupture`) starts at 0. Every range check that already
  knew VICTORY (`active()`, `EndView.active`, the bar, who may be hurt) stayed right, and the rupture's own timings,
  art and tests needed no change but to wait `WORDS_TICKS` more. A new stage number would have meant finding every
  `stage<=VICTORY` and the client's copies. The payload already carried the age as a signed int.
- **A film that leaves the world is drawn over a cleared screen, with its own lens.** `setpiece/SpaceStage.stage` does
  it for any scene, at `AFTER_LEVEL`: it clears colour and depth (black space over whatever the world drew), loads the
  event's model-view (the camera's turn) and its own projection with a 6000-block far plane (the world's ends at the
  render distance, two chunks in a check), then restores both. The camera itself never leaves the player: the film gives
  `TempestCamera` a turn, and the stage is drawn with the `Canvas` origin at the stage's own eye, so nothing round the
  player unloads and their own chunks keep ticking.
- **Bodies in space** (from the retired eruption film's photographs; `SpaceStage.globe`, `noise`, `fbm`). A wide lens
  stretches spheres into ovals toward the frame's sides. A camera-facing glow on a body's face is cut off by its depth
  into a hard crescent: move it toward the lens by the body's radius. Patterns made of sines sampled per vertex alias
  into stripes on a sphere: use value noise no finer than the mesh can carry. A planet lit from behind, true to where the
  sun is, reads as a dark disc with a rim: light it from between the sun and the lens. A full-screen white held for more
  than a few frames reads as grey fog, and half-clear white over black space is a grey sheet from the first frame: tint a
  flash with the light's own colour.
- **A film's clock is the client's own ticks.** The fighters are sent home from the End mid-film; a new `ClientLevel`
  starts its game time at 0 until the server's time packet lands, so a clock read from the level jumped and blanked
  the film. `DriftFilm` counts its own ticks from the server's `into`.
- **Every other film runs on `client/FilmClock`,** never on the level's time (December 23, 2026: films were "laggy" in the
  tester's pack at 341 frames a second). Two things were wrong with `level.getGameTime() + partial - start`. In a world 26
  million ticks old that float only holds every second tick, so cameras moved ten times a second. And the server's time
  packet, once a second, sets the client's clock to wherever a busy server has got to, so a film hopped back and forth.
  `FilmClock.since(start, partial)` keeps the time in a double and works a correction off smoothly (`cutscene/SteadyClock`:
  never backwards, at most a little faster or slower), and `FilmClock.tick()` is the tick to note as a start. Test a film in
  an old world: a new test world hides the first fault entirely (`tools/modpack-check.py --films` starts at 26,112,551).
- **Someone watching a film can't be hurt, by an event, not invulnerability flags.** `SolarFlare.spared` cancels
  `LivingIncomingDamageEvent` for anyone in `WATCHING` (until a server tick, kept as the `ServerPlayer`'s UUID with an
  end time, pruned now and then), except damage that bypasses invulnerability (the void, `/kill`). A skip ends the film
  on the client only; the protection runs to the film's end.
- **A held stage is a stage, not an end.** At zero the flare holds at its peak (the user's answer): `heat(1)` from
  arrival on, with the arrival lines said once (`FlareData.arrivedSaid`) and the Journal's objective by check.
- **Hooks where music belongs.** The flare's announcement, Claire's freeing, his last words
  (`EndBattle.startVictory`) and the drift in space (`DriftFilm`) carry a `MUSIC HOOK` comment where the user's
  own cue goes; nothing is synthesized.
- **Tests:** `story/claire/ClaireStoryGameTests` (a won trip's call, its beats, crack and breach, where the breach may open, an open
  Wither fight taking her in instead, the receiver's recording, the Journal's leads, freeing and home, the console row,
  saved data and the old-world rule), `wither/WitherGameTests` (`claire...`: the cage, the drink and its share, the spool
  lock and cut, death freeing her and her landing), `flare/SolarFlareGameTests` (once a world, the day clock, counting only while
  someone is on, four days by default, no heat before its last day, then building, heat in the open and shade and a
  suit, catching fire past the gauge, undead, the days after the hit and the console's marks for them, the land column
  by column (grass, snow, parching, boiling, fires, a roof, mobGriefing off), fire twice as hot, boiling water scalding
  and no shelter, mobs lying down and getting up on Clear, bosses spared, brownouts without drain and closing in, the
  film for everyone and the fighters, its protection, late logins, replay, the console), `EndBattleGameTests` (his last words in order before the dying strike; the strike shatters the sword and
  cracks time, the hole opens and takes him, and no flare starts), `endgame/hole/BlackHoleGameTests`,
  `time/TimeCrackGameTests`, `WayBackTheftGameTests` (the butterfly effect, the theft), `PortalRitualGameTests` (the End
  waits for Claire). The multiplayer check's `story` step (`-PcheckOnly=story`, both runs) carries all of it over a
  real network and photographs each moment ([servers.md](servers.md)).
- **Game-test traps met here** (and in [testing.md](testing.md)): a new `ServerPlayer` is spawn-invulnerable until it
  ticks (zero `spawnInvulnerableTime`); `FakePlayer.teleportTo` goes through its dead connection and moves nothing (use
  `setPos`); `canSeeSky` reads sky light, which settles a tick or more after `setBlock`, so a roof needs a few ticks before
  it shades; a test that needs open sky needs `skyAccess = true`.
- **Whoever a talk begins with hears it from where they stand** (`Dialogue`'s `Talk.reach`: 10 blocks, or as far as they were at its start and
  4 more). It used to drop anyone past ten at once, and scenes kept inviting people from further: after the girders' film three players of four stood
  eleven blocks from Lily and never heard her (the Chapter One check, December 2026). Anyone lying flat is still out of it.
- **A talk after a fight gathers its listeners first,** so nobody has to listen across a hall. `Dialogue` ended a talk for anyone more than `REACH` (10 blocks)
  from the speaker, and ends it for anyone lying flat, so a talk opened while the killer stood across the Ossuary closed the same
  tick it opened (the multiplayer check caught it; the game test had stood its player six blocks off). `ClaireCage.talk`
  now waits while anyone is still flat from the death blast, then draws anyone past `GATHER` into a half ring in front
  of her (`ClaireCage.gather`, after Peter's `WayBackPeter`). Copy it for any scene that talks after a fight.
- **Granting Space-Time in a check starts its awakening vision,** so the player is not standing and Claire's call
  (which waits for a standing listener) never goes on air. The multiplayer check's `story` step grants no power.
- **Light laid on a day sky is blended over, not added.** Gold added to a blue sky comes out cyan, and a fixed warm tint
  mixed into a night sky turns it mud brown. `FlareSkyRenderer` lays the sun over the sky (`defaultBlendFunc`), keeps
  additive light for the auroras and the start's bloom only, and `FlareClient.sky` warms toward a colour scaled by the
  sky's own brightness (the fog too, so the horizon matches). A borrowed texture brings its own colours: the Eclipse's
  halo is a green and violet swirl, and tinted gold it read teal and olive, so the flare draws its own glow and rays
  (`FlareSkyRenderer.glow`, `rays`) from vertex colours.
- **A borrowed arrival must match its line.** Claire reused Peter's landing (`CompanionEntity.land`), which lays him flat
  after the time jump, under a chat line that says she *steps out of the dark, shading her eyes*. `land(ticks, false)`
  holds a companion still on their feet; check the photograph against the text.
- **Land a freed captive where the room's own pieces can't hide them.** The Wither's exit opens where it died
  (usually the dais) and faces the way in, so Claire, landing just south of the dais, stood behind it from every
  approach. `WitherGeometry.claireLanding` puts her three blocks in front of the exit wherever it opens, kept on the
  floor, and the gathered half ring stands north of her: the way out frames her instead of hiding her.
- **A cage hung overhead is seen from below.** Its floor is an open grate (`ClaireCage.build`): a solid plate hid all of
  Claire but the top of her head from everyone on the ground.

## What the world remembers of the way back (December 19, 2026)

The trip's outcomes ([peter.md](../peter.md), "What the world remembers"; the plan's old step 12). One question answers
them all: `PeterData.taken(server)` (the fate and savers `PeterHome.arrive` already kept), never a second flag. Since
December 23, 2026 he is always taken: "not taken" only means the way back hasn't been won yet.

| Piece | Classes |
| --- | --- |
| Its advancement | `advancement/time/peter_taken.json` (hidden), given to each of his savers as he lands (`WayBackPeter.award` from `PeterHome.down`) |
| The Last Day's film, taken | `LastDayFinale.Finale` (`takers`, `TAKEN` = `WayBackMoment.STAB_HELD`, `GONE`, `taker(i)`, `takersShown`; `sylar`, `peter`, `peterPose` and `peterShown` follow `taken()`), `LastDayFinale.takers(server)` read in `LastDayBreach.finale`; drawn by `LastDayCinematic.takers` (TRAVELER doubles, `StoryActorEntity.unnamed`) and `taken` (the trip's own `TIME_SNAP` fold and `TIME_RELEASE`, played on the client) |
| Claire's books | `BunkerLogs.claireNote(taken)` (from `BunkerBuilder.releaseClaire`), `ClaireJournals.TAKEN` and `pages(day, taken)` (from `ClaireLoot`) |
| Sylar at the End | `EndBattle.Encounter.peterLine`, after the Inheritance's first line; the Level 5 line moved here (his cell is open before any trip) |
| Console | the "peter" row's Remember taken (`PeterHome.remember`), `/heroesevolved peter remember taken` |
| Tests, photographs | `time/wayback/WayBackOutcomeGameTests`; `./gradlew runClient --init-script tools/prologue-preview.init.gradle -Ptaken` (shots `9xf2`, `9xf3`) |

- **A film's variant moves no beat; it changes who is in it.** The song sits on the film's beats from `RISES` on, so
  the taken film keeps every shot and tick: the strangers stand in only during the close shot that already frames
  Peter (`APPEARS` to 900), on the side away from its camera, for 1.2 s (at 0.7 s a shot taken in the middle of it had
  already missed them), and the later shots simply find the street empty. Its
  moment is the way back's own held frame (`Finale.TAKEN` is the number `WayBackMoment.STAB_HELD` reads), so the two
  stories meet at one tick.
- **Data that rides after an encoded record goes only where that record comes last.** `Finale.encode` is read at fixed
  offsets with more numbers after it (the vision's cue reads its still at index 7, the way back's its moment at 8), so
  the takers are not part of it: `encodeTakers` is appended only to the prologue's film cue (alone) and the light's
  (the finale last), and read back with `decodeTaken`. Adding them to `encode` would have shifted every later number.
- **Books written when found carry the world's memory for free.** Claire's days are made as a chest is opened
  (`ClaireLoot`) and her note when the bunker refills it, so a variant only needs the world's answer at that moment;
  copies already found stay as they were, which is what the plan asked for.
- **A story choice's advancement stays out of chat** (`"announce_to_chat": false`, like every other on the time tab).
  Hidden only hides it from its earner's screen; announced, it told the whole server which way the trip went before
  the others had made it.
- **A NeoForge `FakePlayer` earns no advancements** (`FakePlayerAdvancements.award` returns false). Test an award with
  a real `ServerPlayer` (`WayBackOutcomeGameTests.real`), as `EndBattleGameTests.player(h, n, true)` does for riding.

## The second fight: Sylar with a sword (December 21, 2026)

The user: *"improve this fight overall to where it feels like a Souls-like boss"*. What the player sees is in
[sylar.md](../volume-one/sylar.md), "The sword"; the fight it was built into is in [powers/time.md](powers/time.md), "Sylar's second
fight". Copy these for any boss that fights hand to hand.

| Piece | Class |
| --- | --- |
| The clock of a string, marks, footwork, greed, the guard, the shield and the dodge | `combat/duel/Duel` (shared with the End's Sylar), over a `Duelist` body |
| His own strings here | `story/sylar/FrozenCityBlade` |
| What only this fight does between moves, and with his guard | `story/sylar/FrozenCityFootwork`, `story/sylar/FrozenCityStance` |
| His body for each cut | `story/actor/SwordMotion` (drawn by `SylarRenderer`), synced as one swing and its length |
| Marks, slashes, the clash | `SylarArt` (`SYLAR_BLADE_MARK`, `SYLAR_THRUST*`, `SYLAR_SLAM_MARK`, `SYLAR_CLASH`), the strip in `client/SylarBossBar` |
| Every number | `FrozenCityGeometry` |

- **A string is a list of cuts on one clock, with a breath after the last.** Not one move after another: the choosing
  happens once, so the party can learn the string. Each cut aims again as its own windup starts and is fixed from then.
- **Rhythm is the difficulty, not speed.** Quick, quick, then one held long past where you'd guess. No windup is under 9
  ticks; the third cut of Three Movements takes 22 so that a dodge on the beat of the first two is early.
- **Limit how far he can turn between cuts** (80 degrees). It is what makes going *past* him the best dodge, and it costs
  one line.
- **Step him into the cut in its last ticks, never during the mark:** he lands where the mark says, and the mark is true.
- **A charged hit no longer stops everything.** It breaks a gift (the glint at his eye), never a string, and he is braced
  for 160 ticks after; before, a party could keep him in a permanent flinch.
- **A guard is a second bar that everything wears:** blows (more when charged, or in his breath), a dodge *through* a
  blow, a shield raised within 11 ticks of it. It holds 70 ticks after the last blow, then comes back, so it rewards
  staying in. A shield takes 5 ticks to come up, so the window is really 6. Each break costs 15% more than the last.
- **He never stands and waits.** Peter's circling (`CompanionEntity`) on the boss's side: his own movement set each tick,
  not a path, so he goes sideways and faces you. Leave a fast push alone (over 0.32), or he can't be thrown.
- **Greed is answered, with a tell and a limit:** eating or drinking near him makes him choose the lunge or the leap next,
  still marked, once in 120 ticks.
- **Test the marks against the harm.** `hisCutsLandWhereTheirMarksSaidAndHisGuardBreaks` stands one mortal fake player in
  each cut and one just outside. A NeoForge `FakePlayer` is invulnerable: override `isInvulnerableTo` and zero its spawn
  protection, or the test proves nothing.

## Sylar wakes: a film over the held moment, with its own actors (December 21, 2026)

Between the stab and his fight ([time-travel-plan.md](../volume-one/way-back-plan.md), "Sylar wakes"). `WayBackPast` begins
`WayBackWake` at `STABBED`; when it ends (or everyone has skipped it, or its switch is off) it begins `FrozenCityFight` at
`WakeGeometry.stands()`, where the film leaves him.

| Piece | Class |
| --- | --- |
| Beats, places, his walk, the blade's line, nine shots | `time/wayback/WakeGeometry` |
| The server's half: who stands where, his lines, the hand-over | `time/wayback/WayBackWake` |
| Camera and sounds; the clock everything else reads | `client/effects/intro/WakeFilm` |
| The two bodies and the sword | `client/effects/intro/WakeStage`, with one track each in `ActorMotion` (`WAKES`, `RELEASED`) |
| The clock, the breaking stillness, the blood | `client/effects/setpiece/WakeArt` |

- **When the film's people are the client's own stand-ins, keep them.** The held frame's Sylar and Peter are drawn by
  `LastDayCinematic.street`, not entities. Swapping in server actors for one film would pop; instead `street` hands the
  same two to `WakeStage` while `WakeFilm.awake()`.
- **One pose for a whole film, on the film's clock.** `WAKES` is a single `ActorMotion` track as long as the scene, with
  `poseSince = 0` and `tickCount` = the film's tick, so the body, the sword, the art and the sounds can't drift apart, and
  every beat in the track is named by its `WakeGeometry` constant.
- **A sword that must point somewhere is drawn from the palm along a line,** not held as an item: through Peter until
  `FREE`, then along `WakeGeometry.blade(t)` (keyed by angles from his facing). Whatever flies off it starts from where the
  palm was drawn on that tick (`WakeStage.palmAt`), so the blood leaves the blade.
- **Live art over a held frame was never drawn on its own.** `SetPieceClient.render` leaves early unless something says it
  is live, and a held frame wasn't on the list: the first photographs had no clock, no glass and no blood, and Peter's
  breach had lost its rim. `IntroScene.isStill()` is on it now. New live art needs its own line in that condition.
- **Check what a new starting place stands under.** He ended the film beneath a hanging slab, so the fight's first good hit
  dropped it on him: a crash for nothing. A test that had nothing to do with the film found it (his cuts never landed). The
  slab hangs south of the crossroads now, and `WayBackWakeGameTests` measures the distance.
- **A film's lens isn't the player.** The blur of standing near your own past self (`VisionReach.echo`) kept running, so
  every film over the moment was soft; it stops while `MomentFilm.playing()`.
- **End the last line a few ticks before the film.** A passing line outlives it otherwise, in the big box, over the fight.
- **A film before a fight that can be lost must be skippable by the party.** `Reel.skipped()` tells the server
  (`FilmSkippedPayload`), and it ends once everyone has.

## The butterfly effect (December 21, 2026)

Sylar has always had Space-Time and never knew it could travel; the holder's later self, come back to stop him, shows him
([time-travel-plan.md](../volume-one/way-back-plan.md), "The butterfly effect"). `FrozenCityFight` hands over at one hit left:
`WayBackButterfly` (the server's scene) → `WayBackTheft` → `WayBackPeter`.

- **A film's bars are drawn at HIGH priority, under the box of what is said** (`RenderGuiEvent.Post`: `MomentFilm.bars`,
  `LastCutFilm.bars`). `DialogueScreen.drawPassing` is at the ordinary one, and two handlers at the same priority run in whatever
  order the classes were found: at the black hole the lower bar covered every line but the name over it.
  **A dev run can't show it: the packed jar finds the classes in the opposite order.** The Dragon's greeting shipped with its bars over
  the box while every film of it looked right (December 28, 2026: only the name was left, and with ImmediatelyFast, which draws letters
  last, dark ink on the black bar). So nothing but the box may listen to `RenderGuiEvent.Post` at the ordinary priority: HIGH goes
  under it, LOW over it. `tools/overlay-order.py --check` fails otherwise, here and on GitHub. To see a scene in the jar's order, run its
  preview with `-Dheroes.preview.reversed=true` (`uitest/ReversedListeners`).
- **Films over the held moment share `client/effects/intro/MomentFilm`** (letterbox, camera through `TempestCamera`, Sneak
  to skip); `ButterflyFilm` and `TheftFilm` are a clock, a camera and sounds each. Beats and shots are in one geometry
  class the server reads too, so the server's lines and the client's cuts agree.
- **What a film takes off the screen is taken off in `MomentFilm`,** for all of them: the hand, the HUD and the names over people's heads. The names were once a list of films in
  `GirdersFilm`, the newer films were never put on it, and previews don't show it, because their people are stand-ins with no names. Four real games did.
- **Real players bring their light to a film.** A Sunborn's halo and an Aurora's curtains are drawn on whoever has the power, wherever the lens is: standing beside it for a close-up of
  somebody else, one of them blew the whole picture white. `ClientReserves.drawn` (what every `<Power>Body` walks) leaves out, while a film plays, whoever `MomentFilm.blinds` names:
  out of the picture, or right beside the lens and not what it looks at. A new body drawing walks `drawn`, not `of`; look at a new film with four real games before it is called done.
- **What a power does by itself waits for the scene to end.** A Worldwalker's heart skipped in the middle of a supper, and panes of broken time hung over a close-up.
  Anything that begins without a key (a skipped heartbeat, a power waking) asks `CutsceneGuard.watching(p)`, never a list of its own of the scenes it knows about.
- **Someone half here is the player, faded:** `StoryActorEntity.doubleOf` names whose skin and armour they wear,
  `StoryActorRenderer.later` draws them through `Likeness.faded` at `ButterflyGeometry.presence(t)`, plus two pale copies
  sliding apart as they go. Their hands are drawn empty: the sword stood across the hands they look down at.
- **Who is shouted at is the player,** stood over Sylar with the last blow raised: `ArmPose.TIME_EXECUTE`, a gesture of
  their own body begun at `STRIKES` so that it starts to fall (`TimeMotion.BLOW_FALLS`) on the tick the visitor folds in. It
  works with whatever they hold, or a bare hand. The holder must be on their feet for it: `WayBackHold.stand` lets them up
  for nothing until `moved()`, or the hold would kneel them again after a second of standing still.
- **The visitor is spawned when the scene begins, invisible, not on their beat:** an entity takes a moment to reach every
  client, and the shout must not wait for it.
- **A line said during a film gets the small box.** The passing dialogue box covered the whole middle of the first
  photographs. While `MomentFilm.playing()`, `DialogueScreen` draws only a name plate and the line along the bottom bar, no
  portrait (the speaker is on screen), and the skip hint moved to the top bar. End a passing talk when its speaker leaves
  (`Dialogue.end`), or their words stay up after them.
  The End's Sylar gets it too while he is being fought (`DialogueScreen`, `small`): what he does as he speaks is the point. It
  stands above the player's hearts however many rows they have, since they are drawn over it.
- **Keep a glow away from the lens.** `SYLAR_INSIGHT` filled the screen from 0.7 blocks off; it reads from three.

## Sylar takes Claire: the theft (December 19, 2026)

The user's story change: after his escape Sylar folds back into the held moment, crosses the breach and takes Claire
out of the hall, which changes the timeline ([time-travel-plan.md](../volume-one/way-back-plan.md), "The theft"; players:
[claire.md](../claire.md), "Sylar takes her").

| Piece | Classes |
| --- | --- |
| The beats, places and shots (shared) | `time/wayback/TheftGeometry` (`ARRIVE` ... `END`, `SHOTS`, `sylar(t)`, `camera(t)`), `LastDayFinale.Finale.thief()` |
| The server's scene | `time/wayback/WayBackTheft` (between `WayBackButterfly` and `WayBackPeter.begin`; ticked by `WayBackPast.tick`, ended by `WayBackPast.end`) |
| The film | `client/effects/intro/TheftFilm` (camera through `TempestCamera.shot`, letterbox, Sneak skip, its own UI sounds); `TimeIntroPayload.PAST_THEFT`, `PAST_TAKEN`; `IntroScene.claireGoneAt` |
| The timeline, one question | `ClaireStory.stolen(server)` (`ClaireData.stolenAt`, or her stage past NONE); `stealNow`, `bookNow` for the console |
| What fades | `story/claire/ClaireEchoes` (written books by `ClaireJournals.AUTHOR`, her inscribed guide) |
| The film of a stolen world | `Finale.stolen` (`claireShown`, `thiefShown`), appended after the takers in `encodeTakers`; `LastDayCinematic.hall` and `stolen` |
| Her look and lines | The cage's actor and a just-freed `CompanionEntity.Role.CLAIRE` wear `claire_bennet.png`, then `claire_refuge.png` once `changed()`. Claire's, Peter's, Lily's, Theresa's, Guynorman's and Sylar's skins come from `tools/generate-companion-skins.py` (`--sheet out.png` shows every side); the clothes, colours and hair follow the user's reference pictures, but every pixel is painted and the badge is ours; Claire is on the slim-armed model; `ClaireTalks` (`echoes`, `peter`), `WayBackPeter.talk` |
| Tests, photographs | `time/wayback/WayBackTheftGameTests`; the way back preview's shots `28a` to `28d` |

- **Someone new in a held film is a server actor; the film's own people stay the clients'.** Claire and Noah are drawn
  by each client (`LastDayCinematic.hall`), but the thief must be where every traveller sees him at the same tick, and
  through the breach: a `StoryActorEntity` the server moves with `glide` on `TheftGeometry`'s clock. The take tells the
  clients she is gone (`PAST_TAKEN`) on the tick he is discarded, so nothing draws her after he has gone.
- **A far stage's sounds are the film's own.** `level.playSound` reaches 16 blocks and the hall is about 90 from the
  street, so `TheftFilm` plays its beats as UI sounds; set pieces reach 128 blocks and are sent by the server.
- **A film timed on the level's clock lines up with a server scene.** `TheftFilm.t` is `IntroScene.now - startedAt`
  (the tick its payload came), as the server counts its beats from the same tick; `DriftFilm` counts its own client
  ticks because its players change level while it plays.
- **A changed past fades what was written in it, by its author.** One test (`ClaireEchoes.hers`: a written book signed
  "Claire", or her inscribed guide) covers every kind of her book, whatever made it. The progress lives on the stack
  (custom data: when it began, the stage applied), words go by where they start so a later stage is a superset of an
  earlier one, and they keep their width so the page reads like lifting ink. It looks at the inventory and an open
  chest's slots, not a lectern's (read in place; it fades once taken).
- **Tests share one world, and the theft is world-wide.** Every test that runs Sylar's escape resets Claire at its
  clean-up (`FrozenCityGameTests.cleanUp` calls `ClaireStory.reset`), so the next one plays the theft again; a test of
  the skip sets it with `stealNow` first.

## Peter and Claire as companions (December 18, 2026)

What they do, as settled: [time-travel-plan.md](../volume-one/way-back-plan.md), "Peter and Claire as companions". Players:
[peter.md](../peter.md), [claire.md](../claire.md). One entity serves both (`story/companion/CompanionEntity`, its
`Role`); each world keeps one of each (`PeterHome`/`PeterData`, `story/claire/ClaireHome`/`ClaireData`).

| Piece | Classes |
| --- | --- |
| Beds, sleep, guarding, being beaten | `CompanionEntity` (`claimBed`, `bedNear`, `tickHome`, `tickSleep`, `mendAtHome`, `downTicks`, `gotUp`) |
| Following through any change of world, never lost | `CompanionTravel` (`apart`: the one question of what keeps a follower from its leader; `mayFollow`, `STAYS_OUT`, `crossed`, `rejoin`, `flush`, `beside`, `watch`, `lost`, `twice`), `CompanionEntity` (`tickFollow`, `waitApart`, `keepsHome`, `toHome`, `moveWorlds`, `resume`) |
| Always in the End's fight | `EndArrival` (`tick` on `EndBattle.current()`, `due`, `spots`, `bring`, `greet`, `lastMoment`), `EndBattle.Encounter.companionsCame` |
| Fighting story-safe, Claire's touches | `CompanionFight` (`blow`, `leaves`, `keepClaim`, `mend`, `caught`); branches in `gifted/MobMoves` (`foe`, `allies`, `hurt`, `magic`), `GuardianDown` (Claire's `trulyKills`) |
| Peter's pick | `PeterPick` (`against`, `choose` with its five-second `HOLD`, `suits`, `move`, `mendee`/`mend`, `lockTarget`, `answer`, `peril`, `near`, `unseen`), called from `GiftedMob.copy` (every second), `GiftedMob.choose` (his blow), the gifted tick (`mend`, before the no-target idle) and `CompanionEntity` (`customServerAiStep`, `tickFollow`); `GiftedMob.imprint` calls `CompanionEntity.copying` (the synced name Jade reads); `BossLocks.hitFactor(CompanionEntity, Lock)` and `BossLocks.lockables`; `intro/PerilRelease.gentle` |
| Peter's footwork and cues | `PeterMoves` (`fight`: `dodging`, the band from the power's known moves, `flank` off the leader's line, `unstick`; `link`, the faint MIMIC_ATTUNE thread; `cast` and `GESTURES`, the players' own `ArmPose` per gifted move, sent for his entity id); `combat/Telegraphs` (where a hit on the players' side is about to land); `GiftedMob.breakOff` |
| In a boss's party | `combat/BossScaling` (`COMPANION`, `companions`, `companionWeight`), `CompanionEntity.fights`; read by `RiftWitherEntity`, `SealFight`, `EndBattle.sylarHealth`, `SylarDuel.begin`, `RenegadeFight.party` |
| Console | the "peter" and "claire" rows (bring here, send home as cancel, reset); their `status` says asleep, guarding, down and mending, held, or waiting at home for whom and why |

- **A bed is a villager's home point.** Taking it (`PoiManager.take` on `PoiTypes.HOME` at the bed's head) keeps
  villagers off it, and `bedNear` skips a bed with no free ticket and the other companion's bed. Release only what is
  taken (`exists` and `getFreeTickets() < 1` first: `release` throws on a missing point), on a new bed and a reset,
  never on a death: the bed is their spawn point, and `PeterHome.respawn`, `summon` and Claire's give the new body
  the old bed with `keepHome` (before December 18 a new body forgot it). A bed's point appears a tick after `setBlock`
  (it is added through `server.execute`): tests wait for it.
- **Asleep is `startSleeping` on a mob, plus two goal flags.** It marks the bed occupied and lays the body on it;
  `goalSelector.disableControlFlag(LOOK and MOVE)` stops the look-at-player goals turning a sleeper's head. Wake undoes
  both. A body discarded while asleep (`remove` with a destroying reason) first calls `stopSleeping`, or the bed stays
  marked occupied for ever. `GiftedMob` skips a sleeping companion: it wakes itself for a foe near home.
- **Cross worlds as vanilla does, but keep the new body yourself.** `Entity.teleportTo(ServerLevel, ...)` makes a new
  entity with the same id; looking it up with `getEntity(id)` afterwards fails wherever that chunk's creatures are still
  loading (anywhere nobody has been), because the body is in the world but hidden for a tick or two. The crossing then
  "lost" Peter in the Nether. `CompanionEntity.moveWorlds` does the same steps and returns the new body.
- **Two crossing together are given their own sides.** `CompanionTravel.beside` took the first open spot round the
  leader for each, so Peter and Claire stepped out inside each other (only the photographs showed it). Each now starts
  its search from its own side (`role().ordinal() * 4` of the eight spots).
- **An order is a promise: keep it, and act on what is true now** (December 21, 2026; the user: "Make sure Claire and
  Peter cannot get lost between dimensions if told to follow you"). A follower used to turn its order into "home" the
  first tick its leader wasn't in its world, and only one within 24 blocks in the last two seconds crossed: far behind,
  beaten, unloaded, or after the leader's death, a log-out or a story place, it was left at home for good and nobody was
  told. Now `FOLLOW` stays until another order, and `CompanionTravel.apart` says each tick whether anything keeps them
  apart (offline, dead, spectating, a story place, the black hole, Sylar's last scene). Something does: five seconds
  where they stand (`APART_HOME`), then at home as if told to (`keepsHome`, synced for Jade), and `toHome` keeps the
  order. Nothing does: `rejoin`, every second, from any distance. Add a new reason to `apart`, never a second check.
- **Cross at the end of the tick, from the event.** `PlayerChangedDimensionEvent` (and `PlayerRespawnEvent` with
  `isEndConquered` for the End's credits) queues the followers; `ServerTickEvent.Post` moves them, after every level
  ticked. It is only the fast way: `tickFollow` compares worlds itself, so a change of world with no event is caught too.
  `canUsePortal` is false: a follower never takes a portal on its own.
- **A respawned player is a new body.** The companion kept its leader as a `ServerPlayer`, and after a death that one is
  removed for good, so its leader looked gone for ever. `CompanionTravel.leader` asks the player list first, and the
  player last seen only for fake players. There is one copy of that question.
- **Step out onto something.** The arrival fell back to the leader's own position, so a leader in the air or over the
  void dropped the follower. `beside` returns null with nowhere safe (`SpaceTimeService.safe`, ground or water underfoot,
  nothing between them and the leader), and the follower waits and asks again.
- **The ground under a follower on its way is held.** `CompanionTravel.watch` holds the chunk (`VillageTickets`, key
  `companion:<role>`) of any follower that isn't beside its leader, loaded or not, until it is there or home; one waiting
  at home for a leader it can't be with is not held. **A held chunk is not enough:** a world with no player in it stops
  ticking its creatures after 300 ticks, tickets or not (only forced chunks count), so a follower whose leader left the
  Nether and stayed in the air for 15 seconds froze there for good. `CompanionTravel.hold` calls `resetEmptyTime` too. `EntityLeaveLevelEvent` with `UNLOADED_TO_CHUNK` saves the place.
- **A move between worlds can fail after the old body is gone.** `moveWorlds` removes the old body, as vanilla does, and
  then adds the new one; another mod cancelling `EntityJoinLevelEvent` left no Peter in any world, and nothing looked for
  him. It checks `isAddedToLevel()` and calls `lost`: a new body at home (`resume` keeps who they follow), as after ten
  seconds of holding a chunk without finding them. `lost` keeps the promise; a death (`PeterData.killed`) ends it. And a
  crash between two saves can leave the same id on disk in two worlds: `twice` turns the second away as it loads,
  and a body that was given up for lost and turns up after all goes by itself (`PeterHome.own`, `ClaireHome.own`).
- **What a sleeper is doing hides why he is there.** The console said only "asleep in his bed" for a follower waiting at
  home at night, and a test that polled for "waiting" passed or failed by luck. The status gives both.
- **A companion's blow is shaped in one place.** Every gifted hit goes through `MobMoves.hurt` or `magic`, so
  `CompanionFight.blow` there covers every move: nothing on players, a share on bosses and nothing below their last
  stretch (`MasteryService.boss` is the one boss question, now public), and `keepClaim` renews the player's
  `lastHurtByPlayer` before the blow so the kill, its Mastery and its drops stay theirs.
- **Ask "is it a lock target, and which one" through `BossLocks.lockables`.** Lock targets live in three places (real
  entities that are `Lockable`, renegades' fights and the frozen city's wrecks, which are not entities' own classes), and
  `BossLocks.used` already walked all three; Peter needed the same list, so it moved into one method both call. A lock
  target is part of its boss: `CompanionFight.boss` says yes to any `Lockable`, so the share and the 15% line hold on a
  Wither heart too.
- **A multiplier after the cap moves the line.** Lock targets multiply a blow by its key (`hitFactor`, up to 2.5×) in
  their own `hurt`, after `CompanionFight.blow` had capped it at the room above 15%: Peter's first test took a heart
  from 50 to 6. `blow(by, target, amount)` divides that room by his factor first, so a key makes his blows count for more
  and never past the line.
- **Answer a friend's danger with the awakenings' own questions, not a copy.** `PeterPick.peril` asks
  `Danger.hazard` at `AwakeningService.threshold` and `Danger.blastEndangers`, and `Danger.answers` says which power
  can; `PerilRelease.gentle` is the awakening's release without its blocks (no carpets, no quench), because a companion
  acts in a world players have built.
- **Peter's ally AI reads the fight through the same tables, scored, then held** (December 20, 2026; the user: "he
  should have pretty good AI and using the powers of the players around him"). `PeterPick.suits` counts a power's known
  blows (an Epic guardian knows each power's two ordinary moves) that reach the foe now, area ones against a crowd
  (`GiftGeometry.around`, `marked`, `laned`), reaching ones against a flier, and a hitting key to `OUT_OF_REACH`; a
  friend's power gets `FRIENDS` on top, so his own wins only when clearly better. A pick is held `HOLD` (5 s) unless a
  lock, a danger or a mend can't wait (`Why`), and a tie keeps the current one until `ROTATE` (15 s), then goes to the
  power used longest ago, so friends' powers take turns without flicker. Every bonus that only an aimed key earned (all
  `BRING_DOWN` keys are aimed) does nothing for him: he fights with hits.
- **He mends with Claire's healing as his own, tuned under the healers.** Regeneration is in `PeterPick.HIS` (the story
  already said he picked up her ability: docs/volume-one/way-back-plan.md, "Why he lives"). `mendee` is a friend under half (him
  under a third), every `MEND_EVERY` (15 s, over Blood Mend's 13), and a friend with Claire or a Regeneration player
  within `TENDED` is left to them above a third. The cast is Blood Mend aimed at the friend: its landing touches only
  `MobMoves.allies`, so it is safe out of a fight, and the hook sits before the gifted tick's no-target `idle`.
  `PeterMoves.tending` walks him to a hurt friend beyond Blood Mend's reach, in a fight and when only following. His own
  Regeneration answers no peril (`PeterPick.answer` skips it): `Danger` counts regeneration as an answer to fire,
  drowning and falls, so without the skip he could always answer them and "if no one near him has such a power, he
  can't" (and `CompanionGameTests`) broke. Friends come before the foe in `near`, so a friend with the foe's power is
  the one it's credited to.
- **Step out of marks through one registry.** No class knew where a hit was about to land, so `combat/Telegraphs` holds
  each area warning (a circle, a lane, or the move's own test) with the tick it lands, added where the spot is fixed:
  `GiftedMob.mark` (hostile gifts, sizes in `GiftGeometry.MARKED`/`LANED`) and `start` (bursts round the body),
  `SylarMoves.warn` (hurl, appraise, icefall, lattice, fault, blur), `WitherMoves.telegraph` and `combat/duel/Duel`
  (every blow of either Sylar). Sweeps, rings and safe-sector moves (the Wither's pulse, Sylar's hours, the nova, the Seal's own
  warnings in `SealFight`) are left out: a step doesn't answer them. Peter (`PeterMoves.dodging`) runs to
  `Telegraphs.refuge`, lets a windup go (`GiftedMob.breakOff`, half cooldown, no stagger) and then waits outside until
  the warning lands; without the wait, following his leader walked him back in. Tests that add warnings get their own
  batch: tests in one batch share a level and `Telegraphs.clear()`. A warning's `MARGIN` (.8) means he stops a little
  outside the drawn ring, as a player's body would; check a dodge the tick before the warning's own `lands()`, not at a
  fixed delay (the preview first checked 6 ticks early and failed one run in three).
- **Pose a story mob with the players' gestures by entity id.** `ArmPosePayload` and `ClientArmPoseState` are keyed by
  entity id and `PowerArmPoses.apply` runs on every `PlayerModel`, so `PacketDistributor.sendToPlayersTrackingEntity`
  with Peter's id gives him the players' real gesture for the power (`PeterMoves.GESTURES`, one per gifted move, a test
  keeps it complete). Before this he had no cast pose at all (only illagers get one, `IllagerCastPoseMixin`).
- **Following and the End's fight are two promises, and the fight wins while it runs.** `CompanionTravel` keeps a follower
  with its leader; `EndArrival` keeps both of them in the fight whatever they were told, and whoever it brings follows a
  fighter from then on. `EndArrival.atFight` is the one answer to who is on the island (`Reckoning` asks it for the
  ending's cast), and `comes` says no once the black hole has taken them (`crossed`): without that, a later fight would
  have brought them back out of it. The multiplayer check's hole step (`-PcheckOnly=hole`) plays both at once over a real
  connection; its beats wait for `ReckoningGeometry.talk` and `pair`, so a longer talk needs no change there.
- **Film at the GUI scale players have (Auto).** `ReckoningPreview` filmed at scale 2 in a 1600 by 1000 window, where the
  dialogue box is small; on Auto it covered Peter's hold on Claire. A film's lines use the slim box along the bottom bar
  (`DialogueScreen`, `film`): add a new film's `playing()` there.
- **They are in the End whatever they were told** (the user, December 21, 2026: "make sure peter and claire end up at the
  end fight with you regardless"). `EndArrival` watches `EndBattle.current()` from outside: `FIRST` (100) ticks with a
  fighter there, whoever `comes` (Peter taken, Claire freed) and isn't `here` steps in; `BACK` (300) after leaving the fight
  they return silently; `lastMoment`, called first thing in `startVictory`, puts anyone missing there for his death. Loaded,
  they `crossTo`; in an unloaded chunk or on the way back from a death nothing can be waited for, so `PeterHome.bring` /
  `ClaireHome.bring` place a new body with the old bed (the old one is turned away as a copy). Place a body straight on its
  mark: added beside the player and then moved, the client draws it sliding there. `spots` takes the island's own ground
  only (within `LEVEL` of the floor), so a leader on a tower or in the air still gets them.
- **A hole with no last scene still takes them** (December 2026). `Reckoning` takes them both at Sylar's death, but a world
  whose End was won before the hole existed only has the hole (`HoleData.old`), so its players crossed with Peter and
  Claire left at home for good. `BlackHole.take` calls `CompanionTravel.goAfter`: whichever of the two that player saved
  and is still here (`EndArrival.comes`) is marked `crossed` with them. Test: `PeterGameTests.whoTheySavedGoesIntoTheHoleAfterThem`.
- **A fold is `TIME_SPLIT` with nobody bound to it:** origin and target are where the two stand, and the bodies appear at
  `SecondSelf.SOLID`, the tick its drawing says. Claire alone uses the portal's own particles and sound, never time's.
  Their lines are `Speech.aside`, the one case the user asked to have in chat. `EndArrivalGameTests`,
  `tools/end-arrival-preview.init.gradle`.
- **Companions weigh in a boss's health, not its blows.** Each counts `BossScaling.COMPANION` (their third) in the
  boss's strengths map under their own id, merged with `Math::max` as fighters are, so it is never lowered; the average
  that scales blows and warnings stays players only.
- **Tests:** `story/companion/CompanionGameTests` (beds, sleep and guard, crossing to the Nether and back from any distance, a leader in the air, Claire beaten as they left, the void, a leader
  offline, dead or in a story place, another mod's refusal, a second body, an unload, down and mending, Claire's mend and catch, story-safe blows and the creeper, Peter's pick and answer, their party
  weight), `PeterAllyGameTests` (friends' powers and whose, the hold and turns, a crowd and a flier, mending and the
  healers beside, stepping out of a mark, keeping range and moving, the warnings themselves; a world keeps one Peter
  and a batch shares a world, so a test that waits for ticks gets its own batch or another test's summon replaces its
  Peter; a foe is tough, never invulnerable, since `MobMoves.foe` refuses invulnerable mobs), `WitherGameTests.peterGoesForTheHeartsAndCountsInTheParty` (a real fight: the heart first, her key, the
  line) and `PeterGameTests`. Photographs: `tools/peter-ally-preview.init.gradle` (Peter beside two stand-in players;
  [previews.md](previews.md)). Traps met: a
  `FakePlayer` can't `changeDimension` (no network channel): move it by hand and post the event (`travel`). The test
  server runs ticks as fast as it can, so async work (a chunk's creatures loading) is waited for by what happened
  (`areEntitiesLoaded`), never by a tick count. A failed sequence step is retried each tick: clean up only at the
  timeout.

## Reusable patterns from present-day Odessa
