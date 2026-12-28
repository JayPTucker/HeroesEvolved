# Story scenes, Odessa and the bunker: notes for agents

The Last Day prologue, story actors, the Odessa city build and the bunker rework. Read the building skill ([SKILL.md](../../.claude/skills/minecraft-building/SKILL.md)) before changing any scenery. What the player sees: [the-last-day.md](../the-last-day.md), [the-past.md](../the-past.md).

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md).

## Reusable patterns from the future-self warning (scrapped December 19, 2026)

The warning (a random omen, then the Space-Time owner's double reaching through a tear a day later) was scrapped: it
sat outside the story's chain, its advice could not be acted on, and its flat breach looked poor. Its
code is in git before that date (`story/future/`). Its quiet-moment check lives on as `story/QuietMoment.now`, which
the way back's pull and its Vibe vision wait for. Its lessons still hold for any scene:

- **Persist the appointment, not the actor.** Save who it is for and when it is due (both the calendar and game
  clocks, so sleeping moves it on); never save the actor. Reconnecting or restarting before the payoff replays the
  scene; the payoff, completion or an explicit cancel consumes it, and a global cancel must consume offline players'
  appointments too.
- **A start condition is not a keep-going condition.** The warning ended whenever its quiet-moment check failed (on
  the ground, unhurt, dry), and its retry started it again from the top a second later, so a player who jumped heard
  their double's words over and over (Barry, December 2026). A running scene asks a looser question (still there,
  still in the dimension, not taken by another scene), and "already said" is saved the moment the player gets the
  payoff, not at the end.
- **A flat tear needs a withdrawal cutoff.** A double moving behind a flat membrane stayed visible to side-on viewers
  after it had gone through: hide it a few ticks before the tear shuts, and end any beams inside the opening. Put a
  preview camera between the observer and the opening: from behind their head, their own body hides the double.

## Reusable patterns from the Last Day (the playable prologue)

Every new player now lives the evening Odessa ended before waking in the bunker (`story/prologue/PrologueService`,
the light's timing in `PrologueTimeline`, Noah, Claire, Peter and Ted in `story/actor/StoryActorEntity`, the
apartments in `time/intro/city/Apartments`). The Space-Time vision reuses the actors to show Peter and Ted. What the
player sees is in [docs/the-last-day.md](../../docs/the-last-day.md).

- **One entity for every scripted character.** `StoryActorEntity` is an unsaved, invulnerable `PathfinderMob` with
  no goals. A synced `Role` picks the skin (`StoryActorRenderer`, Ted adds a glow layer) and a synced `Pose` picks
  the arms. The script drives it with `walkTo`, `face`, `place` and `say` (chat as `<Name>` plus a speech bubble).
  Spawn with a scene tag and remove by it. Add a role for the next character, and a skin in `tools/generate-companion-skins.py`, which draws people the player
  looks in the face (the crowd, the police, Noonday's people and the Director are drawn the same way by `tools/generate-townspeople.py`; only Noah's and Ted's, from `tools/GenerateStoryActorTextures.java`, are still flat); don't write another entity.
- **Sylar is his own entity, actor and boss in one.** A scene that moves a `SylarEntity` that isn't fighting (no goals,
  no bar; the retired avenue at 6:14 and Night Three did) poses him with `scenePose(SylarEntity.Pose)` (the old `SylarPowers.Pose` is
  gone) and walk him with his navigation. `actor(true)` makes him a still, unhurtable actor who watches the nearest
  player (the prisoner in Level 5, the man behind you), `foldAway()` removes him with his fold, and `begin` ends both.
  The Last Day's sky fight draws him as a `StoryActorEntity` instead. He no longer visits the relay. What his boss
  fight is and how the past changes it: [sylar.md](../sylar.md) and the bosses skill's
  [built-bosses.md](../../.claude/skills/minecraft-bosses/references/built-bosses.md). His fight reads the past's own
  records (`AvenueData.grayNeverSaw`, `NightThreeData.podKept`); never copy an outcome into his data. Those two
  episodes are retired (December 2026) but their records still count, so keep both data classes.
- **Retiring a story episode keeps its save and a way home.** When the Hourglass Annex, the avenue at 6:14 and Night
  Three went, their services, tests, previews and admin rows went with them, but `AvenueData`, `NightThreeData` and
  `FacilityData` stay (outcomes other systems read, discoveries, leftover return tickets), both episode dimensions stay
  registered (a save left inside loads there, not at the same coordinates in the Overworld), and
  `story/RetiredEpisodes` spends the tickets on login and respawn. Their `TimeIntroPayload` stage numbers are never
  reused. Copy this when the next episode is retired.
- **A scene that hands off to the real game.** The prologue ends by calling `BunkerService.handOff`, which runs the
  normal wake-up in the pod the player was sealed in. The prologue pod index *is* `BunkerData.pod(uuid, …)`, so the
  number matches 103 years later. Pod 14 (Claire's) is excluded everywhere.
- **Two scenes, one city.** The prologue and the Space-Time vision share `time_fracture`. `TimeIntroService` only
  starts its next scene while `PrologueService.running()` is false, and `TimeGather` skips players waiting for a
  prologue. The city's protections (no damage, powers, edits or items) check `isMember` and `isWaiting` as well as
  the vision's visitors.
- **Ready-up without a screen.** A clickable chat line runs `/lastday ready` in the lobby (see the rework below for the
  rules). Late arrivals wait on a held black tint until the run ends.
- **A card that outlives the dimension change.** Joining the Last Day (`PrologueService.join`) first sends
  `PROLOGUE_MUSIC_CARD`, so the client's `client/effects/intro/MusicCard` (headphones icon from
  `tools/generate-music-card.py`, "turn the music up", the live Music/Master volume) is up before the teleport. It is
  timed on `Util.getMillis`, not ticks (no level ticks while loading), and drawn twice: on `RenderGuiEvent.Post` (after
  every layer, so F1 can't hide it, where a `registerAboveAll` layer would vanish) and on `ScreenEvent.Render.Post` for
  `ReceivingLevelScreen`, so "Loading terrain" never shows between. Previews run muted, so `MusicCard.shownVolumes`
  lets `uitest/MusicCardPreview` show an ordinary volume.
- **Something drawn over the whole HUD needs the nearest depth, not the depth test off.** The first card flickered (the
  user saw it blink on and off): each HUD layer draws `Z_SEPARATION` nearer with the depth test on, so a card at depth 0
  in `RenderGuiEvent.Post` lost to the waiting room's black tint in some frames, and `RenderSystem.disableDepthTest()`
  does nothing because `GuiGraphics`' render types turn it back on. Translate to `ClientHooks.getGuiFarPlane() - 11000`
  (less a little), the nearest depth the GUI's projection shows, and reset the shader colour first.
  `MusicCardPreview` samples every third frame of the hold and fails if the card is missing from any.
- **Tension without the payoff.** The light grows on one shared curve (`PrologueTimeline`) read by the server (white
  flashes and tremors on each surge) and the client (the glow's size), but it never detonates on screen. Save the
  real blast for the vision.
- **Stragglers are carried, not killed.** At the deadline an agent darts anyone outside (`Tranquilizer` trail and
  go-under blur), and they skip to their pod. Nobody holds the group up.
- **The bunker as it was.** `story/bunker/PastBunker.rooms(level, origin)` builds the stasis bunker from the
  `stasis_*_past` blueprints: new copper, every light on, nothing grown in. The prologue uses it.
  Build its rock once below anything the city rebuilds, and reset only its rooms, pods and doors each run.
- **A way in for a crowd under a deadline is a stair, not a ladder.** The safe house is reached by a 3-wide switchback
  (blueprint `lastday_stairwell`); the city draws only its top step and a railed slot in the lobby floor
  (`Landmarks.safeHouse`), so a city rebuild never touches the part underground. A game test walks the route cell by
  cell (`PrologueGameTests.walkable`).
- **A door that shuts behind a group mustn't shut anyone out.** The vault (`PrologueService.vault`, block swaps with a
  grindstone for its wheel) closes only once every sheltered member is past it, or after ten seconds; anyone still on
  the stair side is moved through first. "Safe" starts at the turn of the stair, and anyone who climbs back up is put
  back at the foot.
- **One pod that looks different.** Pod 14's clawed glass is a `cracked` block state on the Cryochamber with four
  `_cracked` models that inherit the normal ones and swap only the glass texture. Use this for any one-off variant of a
  modelled block; don't copy the models.
- **Check where the cast stands, in a test.** Guards and actors are spawned at hand-written offsets inside rooms built
  from blueprints; two of them once stood inside a desk and a lectern. `PrologueGameTests.standing` asserts every
  scene entity is clear of blocks and on a floor once the scene is set. Do the same for any scripted scene.
- **On the Last Day, chat is only bold guiding lines** (December 2026, the user: "There are way too many. The only ones
  we should have are guiding storyline ones in bold"). `TimeIntroCaption.hint` writes the instruction (bold `» `, gold)
  once when it changes; the server's own guiding lines (the ready button, *wait for your friends*, a vote) go through
  `PrologueService.guide` so they look the same. Nobody speaks in chat on the Last Day: called-out lines are speech
  bubbles (`effects/SpeechBubble`), small refusals (*too heavy*, *dig them out first*, *no room*, *come downstairs to say
  it*) go to the action bar (`displayClientMessage(..., true)`), and "X is ready", the groceries line, the wave's lines,
  the shut-out cries and the saved/left-behind tallies are gone. Elsewhere (the Avenue, the bunker's waking) story text
  still goes to chat, one line per beat; don't add on-screen captions to a scene. Hide corner labels while a black hold tint is up
  (`ClientScreenTintState.blackedOut`). **The one exception is a conversation face to face** (December 2026, the user
  asked for it, "like Stardew Valley"): it goes in the dialogue box (`story/dialogue/Dialogue`, below) and nowhere
  else. The user then asked for the chat copies and "all the excessive messages" gone: a boxed character's call across
  the street is a speech bubble (`LastDayFamily.say`), and lifting, freeing or saving someone sends no chat line (the
  `»` instruction already changes).
- **Pace before the payoff.** The evening crowd runs in `VisionCrowd.calm()` (a conversation every thirteen seconds, pauses
  between lines); the light gets fifteen quiet seconds of staring (`PrologueTimeline.SIRENS`) before the sirens, the
  agents' calls and the objective; the surges sit at fractions of the run, so they quicken toward the end.
- **Props on a face are items, not skin pixels.** Glasses painted into an 8-pixel face read as a mask. Noah's are an
  item (`HornRimmedGlassesItem`, `Equipable` in the head slot) whose 3D model the head item layer draws on the face; the
  model is sized for that layer (a full block worn on the head is 1.25 times the head, so the head spans 1.6 to 14.4 in
  model units and the face is the north side), and `neoforge:separate_transforms` gives it a flat icon elsewhere.
  `StoryActorEntity.role` puts the pair on Noah. Use the same for hats, masks or headsets.
- **A blast felt underground.** `PrologueService.quake` collects the hall's lights when the blow lands, kills them,
  flickers them back (a third stay dark) and drops `FallingBlockEntity` rubble down the aisle, all undone by the next
  run's room rebuild. `PrologueGameTests` checks rubble and dark lights after the blast.
- **One path, two ways of seeing it.** The sky fight (`time/intro/SkyFight`) is pure maths: positions and moves at any
  tick for a `Script` (start, pass length, passes). The vision moves real actors along it (`VisionFight`, with the powers'
  own pieces: `FLIGHT_SKYBURST`, `STORY_BOLT`, `STORY_GRIP` (drawn by `StoryArt`), `FLIGHT_IMPACT`, `TIME_SNAP`); the Last Day's own fight
  (`LastDayFight`, see the rework below) uses its plaza passes and draws everything on each client from the light's start,
  because a dedicated server only sends entities within its view distance and the plaza is 130 blocks from the market.
- **Probe the city before choreographing over it.** The towers' real faces and heights decided the fight's centre, its
  reach, and where the throw lands; `PrologueGameTests.theSkyFightHasRoomAndAWallToHit` walks every tick of the path for
  open air and checks the raycast finds the wall the far view draws. A real crater is put back with
  `FractureCity.rebuild` when the fireball covers it.
- **Flying actors.** `StoryActorEntity.glide(at, look)` sets position and facing each tick (no gravity, no physics), and
  `StoryActorRenderer.setupRotations` lays a `FLY` actor along its line of flight (as an elytra flyer) or spins a
  `TUMBLE` one. `shouldRenderAtSqrDistance` is raised so actors read from across the city; their update interval is 1.
- **A player's double in a scene.** `Role.TRAVELER` with `StoryActorEntity.doubleOf(uuid, name)` syncs whose double it is;
  `StoryActorRenderer` draws that player's own skin as this client knows it (on the slim model if their arms are slim)
  and shows their name over the head, and the actor speaks in chat under that name. (The vision's old twist, the
  traveller's double taking Peter, used it; the December 2026 rebuild retired the twist.)
- **Vanilla does the frost and the title.** The pods' creeping frost is `setTicksFrozen` (the powder-snow overlay,
  kept below the damage threshold), and *103 years later...* is a vanilla title packet over a held black tint
  (`ScreenTintPayload.Style.HOLD`). No new overlay was needed.
- **Recovery from a crash.** A player sealed in their pod gets the `SLEPT` tag; logging in with it skips straight to
  the wake-up. Anyone who logged out earlier starts the day over.
- **Returning a group together.** The vision's `together(...)` lands everyone in a ring of open standing spots round
  the traveler's return point, falling back to each player's own ticket if the traveler's is gone. Reuse it for any
  scene that should end with the party side by side.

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

## Reusable patterns from the prisoner and the list (how you meet Sylar)

`story/sylar/SylarStory` runs it, `story/sylar/LevelFive` is the place, `SylarData` keeps the state (its stage, the
list's `Entry`s, the hatch, visits); what the player sees is in [sylar.md](../sylar.md). Since December 2026 the cell
opens on its own after `sylar.daysInCell` and nobody is snatched: he stalks the listed players (`SylarStalk`), and once
he is out a name is crossed out at nightfall only for each sighting owed (`SylarData.owed`). The stalker's lessons are in the
bosses skill's [built-bosses.md](../../.claude/skills/minecraft-bosses/references/built-bosses.md), "the stalker and
the duel".

- **A story told over nights counts nights, not ticks.** `SylarStory.nightOf(clock)` is `floorDiv(clock - 13000,
  24000)`: it turns over at dusk, so a night slept through still advances it, and the story compares it with the last
  night it handled (`SylarData.lastNight`). `clock` is the day time, or game time when the daylight cycle is off.
  Admin steps and tests set `lastNight` themselves (tests freeze it at 1,000,000 so no real dusk interferes).
- **Name people lazily.** The list's villages are found once (`VillageIncidents.find`), but their villagers aren't
  loaded then: the first time a player comes within 48 blocks, a villager there takes the name and a dormant gift
  (`SylarStory.assign`, preferring one who already has a gift). Whatever happened to the name meanwhile (crossed out,
  given back) is applied then, and again by `EntityJoinLevelEvent` whenever that villager loads later. Keep the state
  on the entry, never only on the entity.
- **A protector counts at the moment it matters.** A player within 24 blocks of a listed villager when the night turns
  spares them that night (`SylarStory.cross` takes the next unguarded name), and hears something pass. A creative or
  spectating player doesn't count (`SylarEntity.counts`).
- **A held actor, not a searched one.** The prisoner is spawned into a freshly loaded, force-loaded chunk, which hides
  its entities from `getEntitiesOfClass` for a few seconds; the first test failed and every Level 5 tick would have
  spawned another. `LevelFive.prisoner` keeps him in a field and searches only as a fallback (discarding extras).
- **A conversation paces itself.** `SylarVoice`'s queue keeps three lines and drops narration when full, so a scene
  with more to say keeps its own list (`SylarStory.Talk`: one line every seven seconds while the player stays near the
  glass) and sends with `SylarVoice.sayNow` / `narrateNow`, which also hold back the queue's next line.
- **Story text on a wall.** Sign text is a `Component`, so `STRIKETHROUGH` and colours work per line
  (`LevelFive.signs` from `SylarStory.listLines`); in a dark room give it glowing text, or it can't be read.
  Waxed weathered copper bulbs give only light 8; exposed ones give 12.
- **A place built once, kept whole.** Level 5 is a pocket dimension built the first time anyone goes down, again when
  `LevelFive.VERSION` passes `SylarData.levelFiveBuilt`; `refresh` then sets the glass, lever, list and prisoner from the
  story's stage. It can't be broken or built on outside creative (`BreakEvent`, `EntityPlaceEvent`, and
  `ExplosionEvent.Detonate` cleared), nor can the hatch above. Its blueprint is drafted by `tools/draft-level-five.py`.
- **A fight that sends you home sends you where you were taken.** A story fight started in Level 5 ends in Level 5, so
  "he comes when you step out of the lift" must not fire again on the way back: `SylarStory` remembers who he has come
  for this visit (`CAME`), cleared only by taking the lift down again.
- **Tests keep the story's blocks to themselves.** Set `SylarData.hatch` to the test's own floor before waking him, or
  the hatch lands in whatever bunker the shared test world has built.

## Reusable patterns from the Last Day rework (ready-up, the fight, the rescue, the wave)

The Last Day was reworked in November 2026: an explicit ready-up in the lobby, a thread of light to every goal, holstered
agents, music in two stems, Peter and Sylar's fight brought down the avenue to the market, the people its rubble pins,
and Ted's wave knocking everyone flat. What the player sees is in [docs/the-last-day.md](../the-last-day.md).

- **A scripted fight is one class of maths, drawn on the client.** `story/prologue/LastDayFight` gives Peter's and
  Sylar's positions, poses and beats at any tick since the light; `client/effects/intro/LastDayArt` draws them as
  client-only `StoryActorEntity` stand-ins (never added to the level, rendered through the entity dispatcher with their
  real skins and poses) and plays each beat's set pieces locally (`SetPieceClient.play`) with the sound delayed by
  distance; the server does only what touches the world (the torn facades, the rubble, the wave) on the same ticks. Real
  actors can't be seen from the far end of the avenue on a server with a short view distance; stand-ins can.
- **Long flights go by the open air.** The first entrance flew straight from the outskirts to the plaza, through a tower;
  the test that walks every tick of the path for open air (`theSkyFightHasRoomAndAWallToHit`) caught it. Route any long
  flight over the avenue (the road is open to the sky its whole length) and into a checked region (`along` with the
  `PLAZA_GATE` waypoints).
- **Find the walls when the scene starts, then share them.** The chunks Sylar throws come from and land on facades found
  by raycast when the light appears (`LastDayFight.find`, with a fallback guess the test checks), and the four points
  ride to every client in the light's cue, so a client never raycasts a wall the server has already broken.
- **A cue that carries its own age.** The light's cue sends how far into the light the day already is, and every jump
  (`skipTo`) re-sends it: a client's whole drawing runs from that start, so previews and tests that jump stay in step.
  Beats on the server fire on `>=` with a done flag, never `==`, or a jump skips them.
- **Everything the day breaks is logged and put back.** `LastDayDamage.set` remembers each block's first state (rubble,
  facade holes, every burst window) and `restore` puts them back when the day ends; only the box is saved, and a day that
  never ended (a crash) has that box rebuilt from the city's plan next time. Writes skip neighbour and shape updates, so
  a burst pane leaves its neighbours' frames as they were.
- **Rubble that reads as diggable.** The first pile was infested stone (soft, no tool needed) and the user didn't think to
  dig it: it looked like stone. It's gravel now, burying the legs with more heaped on top and against the building side,
  so what's above slides into the hole and the dig takes a few goes. Nothing broken in the city drops anything
  (`BlockDropsEvent`, and stray gravel and flint items are turned away). Gravel falls, so nothing is ever put above the
  body's own cell, only beside and over the legs; the road side stays open to reach them. The city still cancels every
  break except `PrologueService.mayBreak` positions.
- **Someone lying down is hard to lift.** A body in the sleeping pose is a 0.2-block box at floor level: the crosshair
  rarely finds it, the carry's line-of-sight check from the eyes runs into the rubble beside it, and its height makes the
  carry hold it against the chest like a cat. Lifting is `PrologueService.lift`: sneak and right-click them or the
  ground within 2.5 blocks, they're stood up first (so the hold is the two-arm one), and `EntityCarryService.pickUpBeside`
  skips the sight check. The city's interact rule runs at `HIGH` priority, so the ordinary carry never grabs them flat.
- **A city that comes apart, then comes back.** `LastDayCrumble` tears roof edges and exposed facade blocks loose as the
  wave passes (within 64 blocks of a player), strews slabs and gravel on the street, and keeps a facade section falling
  near someone every second or two. Each piece is a `FallingBlockEntity` made from its saved form (`DropItem` and
  `CancelDrop` set, so it neither writes the world where it starts, as the vanilla factory does with neighbour updates
  that would drop torches and signs unlogged, nor places itself where it lands); the class lands it as logged rubble.
  Primatech, the trapped and anyone standing are kept clear, and the thread's maps are redrawn every two seconds while the
  street changes, not every tick.
- **The street's level is not the road's.** Odessa's road surface is at `STREET_Y - 1` and its sidewalks are bottom slabs
  at `STREET_Y`. The first crumble put street rubble at `STREET_Y + 1`, over air or a slab's half-height top, and almost
  none of it landed (28 pieces out of thousands of tries), and pieces that came down on a sidewalk were refused for the
  same reason. `LastDayCrumble.strew` now puts rubble at `STREET_Y` and lets it take a sidewalk slab's place (logged, so
  the slab comes back). Before placing anything on the street, read `Streets.ground` for what is really there.
- **Leave remains.** The user didn't want every window gone: the wave bursts about half the glass, chosen per block by a
  hash (`LastDayWave.BURSTS`), so frames keep jagged pieces; near players a few shards lie on the ground below each
  burst pane, as flat `BlockDisplay` glass (no collision, scene-tagged, gone with the day). Use a display for any
  decoration a scene leaves lying about that mustn't be a block.
- **Dust in the air is fog.** After the wave passes the camera, `BlastRenderer.atmosphere` pulls the city's fog in to about
  50 blocks and tints it the colour of dust, thinning over half a minute but never clearing; the wave's front throws
  tumbling grit boxes (`LastDayArt.flung`).
- **The thread of light is a flooded distance map.** `LastDayGuide` floods walking distance out from each goal through
  its box once (about 12 ms for the streets), caches it until the street changes, and sends each player the corners of
  the walk downhill from where they stand; one new map per tick at most. The client smooths the corners (keeping climbs
  crisp) and draws a three-layer ribbon with pulses running toward the goal (`GuideArt`).
- **Instructions the server decides.** The client can't tell who is trapped or freed, so the line (dig, lift, carry, go)
  is a cue the server sends when a member's own situation changes (`Member.hint`).
- **One knocked-down view.** `client/DazeView` (flat on your back, blinking awake, the head wandering) is shared by the
  radiation awakening and the wave; the wave adds ringing ears (`lastday_ringing` on the master channel) and muffles
  every other sound by scaling `SoundEngine.calculateVolume` (`mixin/SoundEngineDuckMixin`), re-applied to playing sounds
  through `updateSourceVolume` while it changes. Never let the duck reach zero: a channel whose volume is set to zero stops.
- **Wait for the effective config, not the default.** A test world keeps its old config file, so `prologueRunSeconds`
  read 120 after the default became 150 and a test's jump to "the end of the run" landed short. Tests and previews read
  the day's own numbers (`PrologueService.runTicks()`), and a run never drops below what its script needs
  (`PrologueTimeline.run`).
- **Doors work by hand, through the day's log.** The city cancels every right-click on a block, so no door would open;
  the user wanted to walk into the market and work doors themselves. `TimeIntroEvents.rightBlock` now hands wooden doors
  and fence gates to `PrologueService.useDoor`, which flips both halves of a door itself through `LastDayDamage` (it writes
  without neighbour updates, so one half never follows the other) and plays the door's own sound; the client answers
  SUCCESS for the same blocks (`openableByHand`) so the hand swings. The Arms' street doors stay with `useBlock` (shut until
  everyone is ready). `LastDayGuide.height` counts a shut wooden door as open, so the thread never routes round one.
- **A checkpoint is a place, not a radius in the road.** The errand's checkpoint is `Market.checkout()`, on the shop floor
  in front of the counter (`Market.arrived` is inside the shop and within four blocks of it); the thread then leads back
  out to `Market.beacon()`, the avenue in front, where the fight, the rubble and the wave are staged.
- **The evening's thread ends in front of Guynorman, not at the counter,** until he has talked with them
  (`LastDayFamily.stage()`, down his aisle; standing there counts as reaching the checkout). Anything that looks for the
  thread at the counter looks the wrong way: the prologue preview's checkout shot did, and showed no thread. The way is
  re-sent every ten ticks at most (`PrologueService.evening`), so photograph it as [previews.md](previews.md) says
  ("Wait for state, not ticks").
- **A slow scene reads; a fast one is skipped.** Noah's scene was a line every two or three seconds and the user found it
  rushed. Its beats were named constants (`NOAH_PLEA` ... `NOAH_ORDER`), about a hundred ticks apart, and
  tests and previews skipped by name, so retiming the scene never broke them. (That bunker scene, its stun guns and
  their `Tase` records were removed on December 3, 2026, with the Last Day's new ending; the lessons stand.)
- **Someone who shoots you walks up first.** The stun guns (a plain item with a box model, so it read as a taser and
  not a TaCZ gun) were fired through a `Tase` record: each shooter walked to an arm's length
  (`TASE_REACH`), following their target, raised it (`Pose.AIM` on an actor, `CompanyAgentEntity.aiming` on a guard),
  held it for `TASE_AIM`, and fired; one target at a time per shooter. Alone, Noah did it; with a group he ordered the
  guards in the bunker to. The hall was closed while it happened: anyone outside it was put back at the gathering
  point. The test checked how far the farthest shot was taken from.
- **A mob's walk goes with the square of its speed.** `MoveControl` sets both the mob's speed and its forward input to
  `modifier * MOVEMENT_SPEED`, and the two multiply, so an actor told to walk at 0.5 covers about a block a second: Noah
  fired from eight blocks off before `STRIDE` (0.95) gave him a normal pace. Time a walk in a test before writing a
  scene around it. A walk also ends a block or so short of its target (the path's accuracy), and a walk shorter than
  that never starts, so "close enough" needs that slack: Noah aimed to stop 2.6 short, ended 4.4 off, and stood there
  until the give-up timer. Now he aims 2.0 short and anything within 3.5 counts; the debug log says how far he was.
- **A ready-up nobody can be stuck in.** Ready counts only in the lobby (leaving it takes it back), typing *ready* counts
  (`ServerChatEvent`, the message still goes through), and nothing moves on a timer; after `prologueReadySeconds` the
  ready ones are offered `/lastday go`.
- **An actor is drawn a player's size, and stands on a pod's floor.** A mob renderer draws the player model two blocks
  tall; the player renderer scales it by 15/16. `StoryActorRenderer.scale` does the same now, after Claire's head came
  out through the lid of Pod 14 (a pod is under 1.9 blocks inside: a 2-pixel base plate and a 2-pixel lid). Someone
  sealed in a pod is placed at `Vec3.atBottomCenterOf(base)`, feet in the base plate, with gravity off, not at
  `CryoChamberBlock.standing` (that is for players, who see it from inside). Arms held straight out go through the
  glass; `Pose.SEALED` keeps the palms on it at waist height. `CivilianRenderer` draws Odessa's people at the same
  15/16, so they fit a pod as a player does.
- **A dimension change stops every sound.** `Minecraft.setLevel` calls `soundManager.stop()`, so "103 years later"
  was cut off 5 seconds into its 9.5 when the waking teleported the player to the overworld. Music that has to finish
  plays before the teleport: the pods phase now waits for it (`PrologueService.PODS_WAKE` is `PODS_YEARS` plus the cue's
  length) under a black hold that lasts until then.
- **A crowd hands people on; it doesn't delete them.** `VisionCrowd.shelter(door, stair, below)` gives each runner who
  reaches the head of Primatech's stair to `LastDayShelter.take`, and the crowd lets go of them (`Person.below`). The
  shelter leads them down the way players go, on the thread of light's own maps (`LastDayGuide.route` with the same
  `vaultGoal` and `hallGoal`, so nothing is flooded twice), walking each one (`CivilianEntity.walk`) to the first corner
  at least three blocks ahead (pathfinding plans only about forty blocks, so never the far end). `odessasPeopleWalkDownIntoTheHall`
  checks one walks from the stair head into the hall.
- **A beat that needs people guarantees them.** The vault shutting "too soon" only works with someone outside, so
  `LastDayShelter.shut` makes sure at least `SHUT_OUT` are: whoever is still on the stair side, plus people put on the
  landing behind the shut door (nobody can see them get there). They are heard, not seen: fists on the steel in bursts
  (`ZOMBIE_ATTACK_IRON_DOOR` at the vault door, so it fades as you go down the corridor). Their cries through the door
  were chat and went with the rest of the Last Day's chat.
- **Odessa's people are `story/actor/CivilianEntity`, never villagers** (December 2026: "We don't want villagers").
  A `PathfinderMob` drawn by `CivilianRenderer` on the player model in one of 48 skins (`tools/generate-townspeople.py`:
  one line of its table each, `who(24, 'peach', 'grey', 'balding', …, sweater('sky'), trousers('washed'), 'black')`; `--sheet out.png` shows them all round; change the generator, never the PNGs. **A look's number is saved in worlds and named in scenes, so a number keeps its person**: the clothes, hair and face it has). It has no brain:
  scenes call `walk(to, speed, close)`, `stopWalking`, `look(...)` and `child(true)` (SCALE 0.62), where villagers had
  `WALK_TARGET`/`LOOK_TARGET` memories. It is invulnerable, silent, saved, opens doors, and counts as a person for the
  arms carry (`CarryGeometry.biped`; the rubble test caught it held like a pig). Make one with
  `CivilianEntity.create(level, look)`; a named person keeps a fixed look matched to their name and age
  (`LastDayRescue.LOOK`), a crowd member a random one. The crowd's talk is `VisionCrowd.TALK`,
  drawn at random without repeats: mostly an ordinary evening, some hints, and nobody names Ted.
- **Bodies in pods are civilians with no AI, kept in step with the claims.** `PodSleepers` is the one place for them, in
  the past and the present: `NoAI` (so they don't fall, wander or get pushed), invulnerable, silent, scaled, tagged, and
  never traded with (`PlayerInteractEvent.EntityInteract` cancelled). In the present, about half the hall pods with no
  claim in `BunkerData.pods` keep a body (`PodSleepers.keeps`, picked per wall from the bunker's origin, so it is stable in
  a world and differs between worlds); the rest are wrecked. Any pod that gets a claim is emptied and made whole
  (`PodSleepers.present`, every second, and `clear` when a waking begins). It acts only where
  `ServerLevel.areEntitiesLoaded` holds for the pod's chunk: a chunk's blocks load before its entities, and a body checked
  for too early would be put in twice. The same nameplate name per pod (`PodSleepers.name`) on the Last Day and in the present.
- **A pod heals through its lower half.** `CryoChamberBlockEntity` (battery, cell, `treat`) sits in the lower half only; the energy
  capability answers on both, and `CryoChamberBlock.pod` finds it from either. It isn't `MachinePower.Stocked`, so the bunker's
  and the freighter's pods come without power and heal slowly, as they always did.
- **A pod's condition is one block state.** `CryoChamberBlock.CONDITION` is `sound`, `frosted`, `shattered` or `sprung`.
  `tools/GenerateCryoPodAssets.java` writes its textures, models and the block state file; a variant key leaves out the
  properties that don't change the drawing. A wrecked pod has no door in its shape and refuses use.
- **Frost on a body needs no sync.** Tags don't reach the client, but `isNoAi` does and so does the block it stands in:
  `render/PodFrostLayer.civilians` draws on a no-AI civilian in a frosted pod, so the Last Day's sleepers stay clean.
  Draw an overlay on the body's own parts only (`LastDayGrimeLayer.inner` hides the hat, jacket, sleeves and trouser
  layers while it draws): the outer layer is mostly empty, and frost on it is a floating shell. (The dust itself now goes
  over both layers at equal depth instead: new-world.md, "Lay a mark over a skin".) The old villager
  layer stays for worlds saved before civilians, until `PodSleepers.present` swaps their villagers.
- **Skulls are laid per room, once.** `BunkerBones.strew` runs when a room's whole box is loaded and records it in
  `BunkerData.strewn`, so old worlds get them too and a skull someone moved never comes back. A skull goes only against a
  wall, never on or beside a pod, door or block entity, and never in a one-wide gap or bend: it is wider than the space a
  player has left to pass it, and a low ceiling stops them stepping over it.
- **Something noticed is noticed on approach.** Claire's note waited for a right-click on Pod 14 that nobody thought to
  give. `CryoChamberService.noticeClaire` runs from the bunker's tick every five ticks for players within three blocks;
  the right-click is an ordinary pod again.
- **Turning a player's head for them.** The client sets the player's own rotation in `RenderFrameEvent.Pre` (which fires
  after the mouse has turned the player that frame) and zeroes the mouse with `CalculatePlayerTurnEvent`
  (`setMouseSensitivity(-1 / 3.0)` makes the turn factor zero). Per tick is not enough: a `LocalPlayer`'s yaw isn't
  interpolated between ticks, so it steps. `WaveApproach` turns the head to the wave for its last 30 ticks from where
  `PrologueTimeline.hits` says it reaches this player, which is the server's own knock-down test, so the two agree.
- **Out cold, then the blinks.** `DazeView` takes a `blackout` (the wave's is `PrologueTimeline.BLACKOUT`, 60 ticks of
  `DAZE`'s 160): eyes shut but for two flutters, and `age()` held at 0 so the radiation awakening's tuned blinks play
  over what is left. What is heard while out cold must be on the master channel (`PanicSounds.dazed`), or
  `SoundEngineDuckMixin` muffles it with everything else.
- **Tests that read lights must load them first.** `BunkerPower.cut` only reaches loaded fixtures (in play the bunker is
  round the sleeper), and `getBlockState` on an unloaded chunk loads it from disk as an earlier test left it.
  `aNewBunkerWakesDarkAndThePowerComesBack` failed with a lamp lit on the far wall right after the bunker test let go
  of that chunk; it now forces every light's chunk and waits for them before cutting the power.

## Reusable patterns from Guynorman's family and the fight after the wave (December 2026)

The user asked for a character to get attached to (a neighbour, his wife and, at first, a daughter, cut in the ending's
rework), a busier city, better screams, and a fiercer fight. `story/prologue/LastDayFamily` runs the family; what the player sees is in
[docs/the-last-day.md](../the-last-day.md).

- **A wave "when you step out" is a jump of the clock, not a moving constant.** `PrologueTimeline.WAVE` stays a literal
  (the latest it comes); when a member leaves the market after `OUT_FROM`, `PrologueService.jump` moves the light's clock
  to `lookedAt()` and re-sends the cue, as previews' jumps do. Everything keyed to the light (fight, sirens, surges, the
  client's drawing, the dust) follows by itself. The crowd's timing is re-based on the jumped clock too.
- **The fight is timed from the wave.** `LastDayFight.FROM = WAVE + 190`, so Peter's boom is what people hear as they come
  to; `PrologueTimeline.minRun` covers `LAND`. Every blow's wind-up is its own pose `WIND_UP` ticks before the beat, so
  the strike still lands on the script's tick.
- **Story actors move on the rig.** `story/actor/ActorMotion` gives each `Pose` a whole-body frame (limbs, head, a
  `BodyPose`, a drop and a lay-back) over its age; `StoryActorRenderer` blends from the last pose and bends the waist
  with `BodyMotion.bend`. The age comes from `StoryActorEntity.onSyncedDataUpdated` on the client, so the fight's
  stand-ins must set `tickCount` before `pose(...)` (LastDayArt.place does). Lying actors use vanilla's `SLEEPING`
  entity pose; the frame's lay-back is only for stand-ins (the crater).
- **Stone nobody can move is separate from stone anybody can.** `LastDayRescue.rubble` is the only breakable set; the
  family's slab and Theresa's stone live in `LastDayFamily.heavy`, and `TimeIntroEvents.breaking` calls
  `PrologueService.refused` so trying it gets an answer. The crumble and the fight's crater never touch round them
  (`spared`, `LastDayRescue.keep`).
- **Dust on everyone without a packet.** `IntroScene.lastDayDust` is the server's own knock-down sum
  (`PrologueTimeline.hits`), and `render/LastDayGrimeLayer` draws it on civilians and the family; blood is picked from the
  entity's id, and so is which of the four sets of cuts. The pictures are `tools/generate-grime.py`'s (a villager's are
  still `GenerateStoryActorTextures`'s), shared with whoever falls into the new world.
- **One voice per runner.** Screams cut from a crowd recording were hollow, and a runner used several people's voices.
  `tools/prepare-screams.py` cuts clean single-performer CC0 recordings into `audio/panic/<voice>_<n>.ogg` (Ogg, not
  WAV: a tenth of the size), and `PanicSounds` gives each runner one voice by their id.
- **A pod for a named character.** `LastDayFamily.seal` picks Guynorman's pod beside his carrier's before
  `LastDayShelter.seal`, which skips it.
- **Somewhere a body can be seen.** Odessa's sidewalks are bottom slabs (stand people at the slab's top,
  `LastDayFamily.onFloor`, or the cast check finds them floating) and lined with street trees: the first spot for
  Guynorman put a birch trunk between him and the road. `lyingRun` also wants the curb beside him and the cell past his
  head open. A speech bubble rides its speaker, and nothing with a passenger can be carried: hush it before a lift.
- **The thread of light ends beside someone, not on them** (`LastDayFamily.beside`): its glow on the ground washed out
  whoever lay under it.
- **The past leaves a mark on the present through `BunkerData`.** The first Last Day that seals Guynorman records his
  pod (`BunkerData.guynorman`, saved; an old save's `lily` key is read into it); `BunkerData.pod` never gives it to a
  new sleeper, later Last Days put him back in it, `PodSleepers.present` keeps it sprung and empty under his plate, and
  `CryoChamberService.noticeGuynorman` hands over his photograph (`BunkerLogs.guynormanPhoto`) on approach, as Claire's
  note works. Any present-day test that walks the hall's pods must skip `data.guynorman` (`BunkerAndPowersGameTests`).

## Sylar's snatch: holding a scripted fight (December 2026)

The user asked for Sylar to grab a player running for Lily (since cut for Guynorman) ("You...", like he knows them), choke them in the air, let
them answer, and have Peter interrupt before he can reply, mid-fight. `story/prologue/LastDaySnatch` (server) and
`LastDayFight.Snatch` (timing and paths, shared with `LastDayArt`).

- **Hold a script's clock instead of writing around it.** The fight is a pure function of one tick. The snatch keeps a
  second clock: `Snatch.fight(t)` is the light's tick, held at the snatch's start until `AFTER` ticks past Peter's hit.
  Everything in the script (positions, beats, the chunks, the rubble on people, the crater, the agents drawing) reads
  the fight's clock (`PrologueService.fight`, `LastDayArt.fight`); only Ted's waves, the sirens and the run's deadline
  stay on the light's. Sounds scheduled by beats still land on the light's clock (`Snatch.light` maps back). Tests and
  previews that skip to a fight tick go through `PrologueService.atFight`; preview steps on the fight's clock are
  `ProloguePreview.onFight`.
- **Only hold where nothing is in flight** (`LastDayFight.holdable`): a chunk or a hurled Peter would hang in the air.
  The snatch starts and ends at the fight's own positions, so the interlude joins it seamlessly.
- **A length nobody knows yet goes in the cue.** Peter's hit waits for the player's answer, so the server re-sends the
  snatch (`TimeIntroPayload.PROLOGUE_SNATCH`) when it's known; until then the client holds. The light's cue carries it
  too, for late joiners.
- **Let the server pick the spot from the world** (`Snatch.findHold`): the avenue has hanging lamps and trees over the
  road; a fixed offset put Peter's path through one. The server checks Sylar's body, the sky over him (he's knocked
  straight up), the line to the throat and the air the player is lifted into, and sends the point.
- **A speaker who exists only in the drawing** can still have the box: `Dialogue.start(player, anchor, portrait, ...)`
  with a negative portrait id, which the client resolves through `DialogueScreen.STAND_INS` (`LastDayArt` registers the
  drawn Sylar). The anchor (the player themself) keeps the distance rule happy.
- **Holding a real player in the air** is their own client moving them along the shared path, with the server only
  correcting drift. A `teleportTo` every tick (as `SylarMoves.place` does for mobs) made the held view shake (Trello
  #223): an absolute teleport sets the client's old position to the new one, so the camera has no in-between frames,
  and it carried the server's stale copy of the player's turn, snapping the view back against the client's own. Now
  `LastDayArt` sets `DazeView.heldAt` to `Snatch.held(t + 1)` and the input event sets the body's velocity to reach it
  (moved, so interpolated); `LastDaySnatch.hold` does `absMoveTo` on the server and teleports only past `DRIFT`, with
  `RelativeMovement.ROTATION` so the turn is never touched. The eyes drawn toward him are eased every frame
  (`DazeView.turn`, a `RenderFrameEvent`), never set once a tick: a local player's view reads `yRot` raw, without
  interpolation. The dialogue box's own turn to the speaker (`DialogueScreen.face`) had the same once-a-tick step in
  every conversation, and fought the grip's pull aiming at a slightly different point; it is now eased from `render`
  with the frame's time and stands aside while `DazeView` holds the eyes. `Airborne.moved` keeps the floating kick away and `DazeView.held` blocks their input. The choke is
  client-side from the shared timing: `DazeView.strangled` (blur and a dark red vignette), a heartbeat.
  `ProloguePreview` measures the held view frame by frame (`PROLOGUE_HELD_TURN`: no turn reversing, no jolt in turn
  speed, no frame standing still); judge steps by speed (step over frame time), since a photograph's save makes a long
  frame. `DazeView.clearSight` turns it off for a preview photographing it from the street.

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

## The Last Day's ending: the breach and the film (December 2026)

Peter's breach into the stasis hall and the minute-long film once the last of them is through it. The timing and places
are `story/prologue/LastDayFinale` (`Rescue`, `Finale`), shared by `LastDayBreach` on the server and
`client/effects/intro/LastDayCinematic` on the client. What the player sees is in [the-last-day.md](../the-last-day.md).

- **A film on the client, from one shared clock.** The server only starts it (`Finale.start`, cued like the light),
  holds everyone still, and throws them at the end; every camera, pose and burn is a pure function of `c` in `Finale`,
  so each client plays the same film (only the ending's burst bends to each player's own place in the hall). The camera is `TempestCamera`'s shot hook (`LastDayCinematic.shot`), never
  `setCameraEntity`; the HUD layers, Jade's tooltip (`JadeClient.seen` returns null) and toasts are cancelled while it
  plays; the player's own movement input is zeroed. **Nobody talks over it:** `PrologueService.silenced(uuid)` (a
  volatile snapshot published each server tick, for the `CINEMATIC` and `PODS` phases, because Simple Voice Chat asks
  from its own thread) cuts the microphone in `MindVoice`'s priority-1000 handler beside `TemporalVoiceState.frozen`,
  so Simple Radio, proximity, groups and the telepathy routes all miss it; `TimeIntroEvents` drops chat and the
  speaking commands (`msg`, `tell`, `w`, `me`, `say`, `teammsg`, `tm`); and the client won't open the chat box while
  `LastDayCinematic.silent` (from the PROLOGUE_FINALE cue to PROLOGUE_END). That cancels
  `ScreenTintOverlay` too, so **screen tints sent during the film never show** (the slowed-time cast, the blow's red
  edges, the eyes closing; the server's black only appears once the film ends). Letting that one layer through (by
  its name in `hud`) made every tinted frame lose its letterbox bars and still draw no tint, so it was put back:
  anything the film must draw over the picture goes in `LastDayCinematic.bars` (`RenderGuiEvent.Post`), as Ted's
  white flash does.
- **Client-only stand-ins for anyone the film moves.** Peter, Sylar, Claire, Noah and the street's people are
  `StoryActorEntity`/`CivilianEntity` objects the client makes and places each frame (set `tickCount` before `pose`); the
  hall's real Claire and Noah are hidden with `RenderLivingEvent.Pre` (`hideCast`), copies drawn through the breach
  included. People coming apart are their model's parts (`ModelPart.render` with a charring tint and fading alpha),
  each carried off on the wind, with ash and embers on the canvas.
- **Time the blast on what the eye sees, not its radius.** The 3D blast's billows and dust run about 8 blocks ahead of
  `IntroBlast.front` (the face's small billows 7.5 to 9.5, the dust rolling along the ground 6 to 10; work it out from
  `BlastRenderer`'s offsets plus each billow's radius, not from the wall's face alone), so burns timed on the radius
  started well inside the dust. A first guess of 6 still let the runner vanish two blocks before he caught and swallowed
  cameras parked 4.5 out. `Finale.edge` is the visible edge
  (every anchor: reached a little into each shot, gone `BURN` blocks later, held `HELD_SHORT` short of Peter), and
  `front` is drawn `LEAD` behind it. Street cameras are pushed back ahead of the edge (`Finale.clear`, `CLEAR` blocks),
  and `BlastRenderer.atmosphere` thins its dust-ahead fog while the film plays. Check a retime with arithmetic first
  (who is reached and gone in which shot, how far each camera is pushed) before any photograph.
- **Shots before the hold run the blast at its own speed.** Ted's shot (`Finale.TED` to `ABOVE`, `tedShot`) and the
  city from above (`ABOVE` to `HOLD`, `aerial`) return their cameras directly, not through `clear`: Ted's is meant to
  be swallowed by the fireball (the cut is under a white flash drawn in `bars` from `DETONATE`), and the aerial is
  over the crater north of ground zero (Odessa's tallest towers, south of it, pass 150). **Its height is each client's
  render distance less 24** (100 to 260, `LastDayCinematic.shot`): chunk sections further below the camera than the
  render distance are not drawn at all, so at 260 with 12 chunks the towers floated over nothing. Its fog is pushed past
  the ground (`IntroDirector.fog` lifts the render-distance cap for it); cylinder fog doesn't help, as it still counts
  the drop. Ted's close shot holds his day halo low
  (`tedLight`, flooding in over the last `FLOOD` ticks) or it whites out the frame. Between `DETONATE` and `HOLD`, `edge` follows `IntroBlast.front` eased off over `RUSH` blocks so it races out
  and still lands exactly on the hold. Ted's light in the film is `LastDayCinematic.tedLight` (it feeds
  `BlastRenderer.glowStrength`, so the fog whitens with him), and the aerial thins the city's haze
  (`LastDayCinematic.aerial` in `BlastRenderer.atmosphere`). **Keep everything from `RISES` on where it is:** the song
  (`story_peter`) is the user's, and its swells sit against those beats; new shots up front were paid for by shortening
  the kneel and street shots (the user allowed it). Ted's shot grew from 2.5 to 6 seconds (December 2026) out of the
  hold, the runner and the pair; the shop window's parent and child were cut (the user: "so bad") for the hall shot.
- **Ted's last seconds are beats in `Finale`, shared by camera, body and light.** `TED_RISE`, `TED_TALL`, `TED_FOLD`,
  `TED_CROUCHED` and `TED_OPEN` (= `DETONATE - TED - 4`) drive `ActorMotion`'s `SURGE` pose (kneeling, pushed up,
  arched tall and staggering, folded into a crouch, thrown open); `TED_CLOSE` and `TED_LOW` are `tedShot`'s cuts
  (high overhead turning, close on his head with heat streaming sideways away from the lens, low overhead turning
  faster), and `Finale.surge(c)` peaks white at each cut in `bars`, so the cut hides in the flash. `Finale.tedChest(c)`
  is where his light sits on his body as he rises and folds. The road round him burns in `LastDayCinematic.roadBurns`
  (a scorch disc in the soft pass and a ring of `PyroArt.emberFlame` tongues, the shared flame shape). Staging was taken
  from a scene the user linked; nothing in it is copied.
- **A shot far from the watchers needs its chunks sent and drawn: two fixes, both needed.** Watchers stand in the hall
  about 200 blocks from ground zero, so Ted knelt on bare haze. First, the client drew **0 sections** there even once every
  block was on it: vanilla's `LevelRenderer.setupRender` centres its grid of drawn sections on the *player*, not the
  camera, so `mixin/CameraSectionsMixin` centres it on the camera whenever one of our shots holds the view
  (`TempestCamera.placed()`). Prove which half is missing before fixing (the preview printed the server's tracking
  view, the client's `hasChunk`, the block states on both sides and `getSectionStatistics()`). Second, `story/prologue/FilmChunks` (with `mixin/FilmChunkFocusMixin`, a
  `@ModifyExpressionValue` on `ChunkMap.updateChunkTracking`'s `chunkPosition()`, and the `ChunkMapAccess` invoker)
  moves the centre of what each watcher is sent toward ground zero until it is `MARGIN` chunks inside their view
  distance, never so far that their own chunk drops out. `PrologueService.filmWatchers` says who (in the hall during
  the light, anyone in the city during the film); `end()` releases them. The city is already force-loaded through the
  run. Copy it for any scripted shot far from where the players stand.
- **The hall shot is a POV down the aisle** (`HALL` to `HALL_END`, `hallEye`, pushed `HALL_PUSH` blocks): someone at the
  back watching everyone else watch through the breach, slowed. The hall has its own slowed-time scene
  (`hallSlowCenter`, `HALL_SLOW_REACH`) beside Peter's, and the film's Claire and Noah pose on `hallClock(f, c)`, the
  film's clock integrated at the slowed rate from `HOLD`, so they move at the same crawl as the dust. Real players'
  bodies are held still by the server, so they don't need slowing.
- **A scene's slowed time is Space-Time's, not its own.** The user wanted Peter's slowed time to look like Between
  Seconds. `ClientTimeFlow.scene(key, center, radius, interval)` is a client-only field the scene renews every tick (it
  lapses in 3; several keys can live at once, `sceneRate(x, y, z)` gives the slowest at a place), and everything that reads the client's time flow treats it as a real one: `SlowTimeEffects` lifts the
  ground at its centre once per key and hangs dust round the camera (and drops it all when it lapses), particles crawl,
  and `ClientMobTime` skips ticks of creatures inside a scene (and interpolates their partial ticks). Add the
  `TIME_SLOW_PULSE` effect every ten ticks (`AbilityEffectRenderer.play`, the amber ring at Between Seconds' 50 blocks
  and the clock under the caster) and its amber `ScreenTintPayload` while the camera is inside, cancelled with a zero
  duration on a cut away, or the cast lingers over a shot outside the field. Copy `LastDayCinematic.slowTime`.
- **Runners keep to the middle of a road, and nobody's run ends behind a planter.** After the first wave a civilian
  stood stuck for good in a nook between a planter and a building: the run's target was their own x along the sidewalk
  (plus a jitter), which can sit inside a planter or a front, so the pathfinder stopped them at the nearest spot.
  `VisionCrowd.lane(x, i)` sends every street leg down the nearest north-south road's middle, and `unstick` frees a
  runner who hasn't moved a block and a half in `STUCK` ticks (sideways to that road, then a hop onto it at `STUCK_HOP`),
  never while they queue at Primatech's door or stair.
- **Actors have knees.** A vanilla player model's legs are single blocks, so a one-knee kneel read as a lunge from every
  side. `ActorMotion` frames carry `knees(right, left)` (radians the shin folds back) and `StoryActorRenderer` draws a
  folded leg as `entity/client/KneeLeg` (shared with `SylarRenderer`): thigh and shin cut from the skin's own leg (the shin's sides from the lower rows, its sole from the
  leg's sole, a hair narrower so the thigh wins where they overlap), trousers too, only while it folds. For a kneel with
  thigh and shin of 6 px, the back knee down at `b` from vertical puts the hips `6 cos b + 2` px up; the front thigh is
  then `acos((hips - 6) / 6)` forward with its shin folded back the same amount (upright); the drop is the rest of 12 px at
  0.9375/16 of a block each.
- **A scene's breach uses Vibe's view system, on its own clock.** `LastDayBreach.views` sends both mouths'
  `BreachViewPayload`s (negative ids, `LastDayFinale.STREET_VIEW`/`HALL_VIEW`, so they never meet a viber's) with a
  `BreachSnapshot` of the other side, and `BreachActorsPayload`s of who stands there, as `VibeBreaches` does; it ends
  them at `SHUT` and in `PrologueService.end`. On the client `BreachViewClient.script(id, opening, farSide)` makes the
  view open and shut with the scene (`Rescue.open`, then `Finale.open`) instead of its own 6 ticks, and lets the scene
  draw what the server can't send through the opening: its client-only stand-ins, and the blast (a dust wall and smoke
  across the avenue at the edge, then the opening filled and whitening as it shuts). `VibeArt.scriptedBreach` leaves
  the iris's middle clear once the view is there (`BreachViewClient.showing`). The mouths are Vibe's own size
  (`VibeGeometry.PORTAL_WIDTH/HEIGHT`); a bigger scripted ellipse would not match the view's window. Peter tears it
  open with Vibe's own channel blast (`VibeArt.scriptedBlast`, the same drawing a viber's Breach channel uses) from
  his palm (`LastDayArt.peterPalm`) to the mouth while it opens.
- **Shots through a breach hide what is behind it.** A camera looking through a mouth sees the far side, not the street
  behind the mouth: frame the action beside the mouth, or film it through the other mouth (Sylar lifting Peter is shot
  from the hall, past Claire).
- **One knee, no knees.** The rig's legs are straight, so a kneel is the front thigh forward with its foot on the ground
  and the back leg swept back to the knee, with the hips dropped to match (`ActorMotion.KNEE_FRONT/KNEE_BACK/KNEE_DROP`):
  the drop is in blocks, the leg 0.70 long from a pivot 0.70 up. The old kneel (front thigh level, back leg straight
  down into the road) read as sitting on nothing.
- **Stand-ins walk only if you walk them.** A client-made entity is never ticked, so its `walkAnimation` never moves and
  a stand-in slid along the road on still legs; the user read it as "floating". `LastDayCinematic.stride(entity,
  covered, amount, partial)` sets the walk cycle for the frame from the distance covered (about 4 cycle units a block,
  feet together at 0), with two `setSpeed`/`update` calls so `position(partial)` comes out exact; `grounded` drops the
  feet onto the collision top below, so kerbs don't leave them hanging. A whole-body frame that also swings the legs
  (`ActorMotion.STAGGER` once did) fights the walk: leave the legs to it.
- **A held item can't run anyone through.** Vanilla draws a held sword square to the forearm (`ItemInHandLayer`'s
  turns put the blade along the arm's local −z), so no arm pose put Hiro's sword through Peter. `StoryActorRenderer`
  records each actor's palm and belly relative to its feet (a layer reads `translateToHand` and
  `body.translateAndRotate` against the pose captured as `render` began; `StoryActorRenderer.palm/belly`, after
  `BodyMotion.bend`), and the film hides the held item from the drive on and draws the sword itself
  (`LastDayCinematic.sword`, `ItemDisplayContext.NONE`) from the palm to the belly and `THROUGH` past it. Peter is then
  placed on the blade (belly at the blade's point minus `THROUGH`), not the blade on Peter. The drive starts
  `Finale.DRIVE` ticks before `THRUST`, shared by `ActorMotion.STAB`, so the server's tick and the art's agree.
- **An ending in the player's own eyes.** At `Finale.POV` the client switches to first person (`LastDayCinematic.tick`)
  and aims the head at the hall's mouth in `ComputeCameraAngles` at HIGH priority (before `CameraShakeEvents` adds its
  shake). The burst (`Finale.burst(c, reach)`) is shared: out of the mouth along the hall in the third-person shot,
  then bending to each player's own eyes (`burstAxis`) and reaching them exactly at `THROWN`, when the server throws
  them (`LastDayBreach.intoTheWall`, a fan of rays for the nearest wall behind them). The blow is played when the
  client really meets the wall (`horizontalCollision`, or 16 ticks at most), not on a timer; going under is blinks of
  black `HOLD` tint, the menu blur borrowed as `DazeView` does, and the head slumping in the same camera hook. Clouds
  about to cover the lens fade (`lens`), or the wall of fire slices through the near plane. Where they stand decides
  whether it reads: players arrive 1.8 blocks from the mouth, inside the burst's first 4.5, and the first-person shots
  were flat orange. `LastDayBreach.watching` moves everyone back off the aisle, turned to the breach, as the film starts.
- **A body lying with no bed pivots at its feet.** The SLEEPING pose without a bed puts the feet at the entity's
  position and the head about 1.5 blocks along (-cos yaw, sin yaw) (`LastDayFamily.headward`): legs in the feet's own
  cell, chest in the next, head in the one after. Stone placed "south of the head" landed beside the body, and the
  user saw floating blocks beside people meant to be pinned. Pin the **feet's cell**, turn the body on purpose
  (`LastDayFamily.LYING_SOUTH`, `LastDayRescue.LYING_YAW`), and never rest a block on a bottom slab or on air.
- **Sidewalks are bottom slabs,** so a body lies at y + 0.5 and the cell above holds a block half a block clear of it.
  Rubble on someone takes the paving slab's own cell (`LastDayFamily.heavy`, `LastDayRescue.place`/`paving`), and
  Guynorman's stone puts the paving back when Peter lifts it (`under`).
- **Knocked out means lying down, and staying put until waking.** The film's knockout lays everyone on the floor at
  `LastDayBreach.KNOCKED_DOWN` (forced SLEEPING pose, still) so the view sinks as they slide down the wall, and the pods
  no longer move them into a pod while out (`CryoChamberService.enter` was dropped from `seal`): the user saw the pod
  before "103 years later". `LastDayWave` lets a player up only once (`up`), or it would undo the later knockout.
- **Whoever lays a body down stands it up, on every way out.** A tester lay on the ground after leaving the cryopod
  until they relogged (Discord, December 2026). The server's forced SLEEPING pose and `LaidFlat`'s copy on other
  clients must both clear: the bunker stands the sleeper up when the pod opens (`BunkerService`, at `RELEASE`) and on
  stepping out (`LaidFlat.getUp`, which leaves a real sleeper or a downed body alone); `LaidFlat` forgets a body that
  respawns, logs out or changes world, telling every client (a respawned player keeps their entity id, so a stale
  client entry laid the new body flat); `LaidFlatClient` drops an entity that leaves the level; the Last Day's client
  knockout pose (`LastDayCinematic.lying`) only applies inside the city; and `DazeView` never restores SLEEPING. Test:
  `PrologueGameTests.skipToCryopodSealsEveryoneAndPlaysOn` (a pod sleeper is standing 110 ticks on).
- **One blackout from the wall to the pod, held by the client.** The user saw the knockout blur, then the game's
  screen pop back (standing, hotbar visible), then the teleport, then the view at once. Three causes: the film hides
  every HUD layer, the screen tints included, so its eye-closing tints never showed; its clock stopping at `LENGTH`
  gave the camera, hand and HUD back before the server's black arrived; and `ScreenTintOverlay` sits below the hotbar.
  `LastDayCinematic` now keeps one state from the blow (`out`) to the waking: `darkness` (the blinks, `eyesShut`, then
  black) and `blur` drawn in `swim` under every layer, all layers hidden but `TITLE` (and `CHAT` once coming to), no
  hand. `IntroDirector`'s PROLOGUE_END calls `wake`, which now starts `comeTo`: still black until the new world is in
  place (not the city, no screen open, chunk loaded, `SETTLE` ticks and `hasRenderedAllSections`, at most `WAIT`), then
  the eyes open over `OPEN` and the blur clears over `CLEAR`. A logout calls `reset`. `BunkerService.handOff` marks the
  player (`FROM_LAST_DAY`) so the waking skips its own blindness and black, which fought the unblur.
- **A forced pose isn't synced to its own player.** `setForcedPose(SLEEPING)` on the server lays the body down for
  everyone else, but the player's own client keeps them standing, so the first fix left them upright against the wall.
  Set it on their own client too, every tick, as `DazeView` does for the wave: `LastDayCinematic.lying` from three ticks
  after the blow until `wake` (from `IntroDirector.clear`, on waking).
- **Scripted flyers wear Flight's wake** through `FlightArt.scriptedWake(c, center, velocity, time)`, the same collar
  and folds a flying player gets; Peter's rescue flight uses it, with a `FLIGHT_SKYBURST` on takeoff.
- **Peter talks face to face, in the dialogue box, not chat** (the user's correction): at `Rescue.TALK` each player
  gets their own box (`LastDayBreach.talk`; he exists only in the drawing, so each player anchors their own talk and his
  face is the client stand-in `Rescue.PORTRAIT`, as Sylar's is), and he looks at each client's camera
  (`Rescue.listener`). The pages are `Script.timed`: clickable, but they move on by themselves. Lines live in code
  (`Rescue.LINES`), like every other box, not in the language file.
- **A scripted beat with a talk in it gives each part its own time, and nothing happens behind the box** (December
  2026; the user: "too fast paced", "feels broken"). The rescue once crossed 130 blocks in 2.2 s, opened the box four
  ticks before Peter arrived, shut line two as it finished typing, and lifted the stone, landed and opened the breach
  while the box still held the view; and `told` is set as Guynorman's mourning talk *begins*, so Peter was sent for at
  once and his box cut that talk off. Now: Peter is sent for on `LastDayFamily.mourned` (the talk's `onEnd`); he flies
  `FLY` = 80 and settles before `TALK`; each line's hold is `DialogueTiming.ticks(line)` plus a reading margin
  (`FIRST`, `SECOND`, derived, so editing a line can't make it unreadable); the stone moves only after `TALKED` (the box
  shut), strains (`STRAIN`) and rises slowly to `RISEN`. Copy the rule for any talk on a fixed clock: derive the holds
  from the typing, and start the action after the box closes.
- **Moving a shared clock on when everyone has read on.** If every Peter talk is `over()` before `TALKED`,
  `LastDayBreach.tick` rebases the rescue (`Rescue.startingAt(t - TALKED)`) and sets `moved`; `PrologueService.breach`
  re-sends `PROLOGUE_RESCUE` to every client. It's invisible because he hangs still over the stone until then (same
  place, same pose). Do this only across a stretch where nothing drawn changes, and check that client one-shot cues
  keyed to `start` don't replay (`LastDayArt.rescue` skips cues more than 20 ticks late).
- **Playing the Last Day together: what a group audit found** (December 2026, the user: "check for bugs with multiple
  players ... and someone joining in the middle"). Copy these checks for any multiplayer story beat:
  - *A late-join window must count to when the phase really ends.* `open` counted 40 s to the evening's timer, but the
    light usually comes earlier, at `lightAt` (Guynorman's story cut off), so someone could wake in their flat seconds
    before it. It counts to `min(evening, lightAt)` and shuts once `LastDayFamily.telling`. Test: `lateJoinersGetAnEvening`.
  - *A group talk that brings stragglers to the speaker needs a reach.* `talkWith` teleported every member above the
    street, anywhere in the city: a friend still in the Arms (85 blocks off) was pulled into the market, and after the
    wave the "did you find her?" talk pulled people off someone they were digging out. Evening talks and the plea reach
    `GATHER` (40, the market and its street); asking after Theresa reaches `CALL_REACH` (14).
  - *Don't read state you clear on the same path.* Guynorman's pod was meant to go beside his carrier's, but
    `family.carrier` is nulled in `lay`, so it always went beside the first member's; `broughtBy` keeps it.
  - *A one-of-a-group draw must survive its winner leaving.* If the Helix Ward's drawn player logs out, the pods phase
    draws again from those left.
  - *Anything put up for a member comes down when they leave:* the apartment name plate is redrawn on logout.
  - Checked and fine: carries end cleanly when the carrier leaves (`EntityCarryService.valid`); a snatch target leaving
    lets Peter come; Peter's talk and Guynorman's end for a viewer who logs out (`Dialogue.loggedOut`); rejoining in the
    city sends you home and into the queue (`TimeIntroService.login`, then `BunkerService` → `PrologueService.join`);
    a member sealed before logging out wakes in the bunker next login (`SLEPT`).
- **The dialogue box turns the view smoothly** (`DialogueScreen.face`, 0.3 a tick, about half a second): its old snap on
  the first three ticks, plus a server `teleportTo` with a rotation, swung the whole view when Peter spoke from behind.

## After the way back: Claire, the Wither's cage and the solar flare (December 18, 2026)

The chapter from the way back's end to the flare, as the user settled it (the whole chain, their answers and the loose
ends: [time-travel-plan.md](../time-travel-plan.md), "The story to the flare"). Players: [claire.md](../claire.md) and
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
[sylar.md](../sylar.md), "The sword"; the fight it was built into is in [powers/time.md](powers/time.md), "Sylar's second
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

Between the stab and his fight ([time-travel-plan.md](../time-travel-plan.md), "Sylar wakes"). `WayBackPast` begins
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
([time-travel-plan.md](../time-travel-plan.md), "The butterfly effect"). `FrozenCityFight` hands over at one hit left:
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
out of the hall, which changes the timeline ([time-travel-plan.md](../time-travel-plan.md), "The theft"; players:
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

What they do, as settled: [time-travel-plan.md](../time-travel-plan.md), "Peter and Claire as companions". Players:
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
  already said he picked up her ability: docs/time-travel-plan.md, "Why he lives"). `mendee` is a friend under half (him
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

## Reusable patterns from the Odessa rebuild

Odessa (`time/intro/city/`) was redrawn in November 2026 so nothing floats or dead-ends, and gained outskirts so the city
no longer ends in fog over grey concrete. What the player sees is in [docs/the-last-day.md](../../docs/the-last-day.md).

- **Audit a build, don't eyeball it.** `CityAudit.run` walks a box and reports floating blocks (anything not joined face
  to face to the ground), blocks whose `canSurvive` fails (plants on concrete, wall signs on nothing, ladders on walls),
  lone glass panes, and doors that open into a wall or onto a drop. The city preview prints `CITY_AUDIT`, the bunker
  preview `BUNKER_AUDIT`, and `CityAuditGameTests` fails on any fault. Iron bars may stand alone on purpose (poles).
- **Draw from the wall out.** `Building.Face` addresses a cell by face, position along it and depth (0 the wall plane,
  1 the glass, negative over the sidewalk). Awnings, cornices, canopies, stoops and fire escapes all hang from depth 0,
  and only on faces with a street in front, so nothing reaches into the building next door.
- **A window is held at both ends.** Panes sit a block back between piers two blocks deep; a pane beside a door or a
  corner goes in the wall plane instead, where the corner holds it. A room three blocks deep with a partition behind it
  shows through a lit window, not a hollow shell.
- **Build what players see first.** `FractureCity` builds the city's chunks before the outskirts (`ready()` vs
  `complete()`) and saves how far it got, so the Last Day never waits on the prairie.
- **Paving clears what grew there.** Scrub is scattered by the ground pass; any feature that repaves calls
  `Outskirts.floor`, which clears the block above, or grass is left standing on a parking lot.
- **Dark floor, and a city without monsters.** `CityAudit.run(..., true)` also finds dark floor where monsters would
  spawn; run it after the light settles and only over the build (caves round it are dark too). The vision dimension
  spawns monsters at light level 0, so `CityMonsters` cancels every natural monster spawn there: every sealed dark room
  and the space behind each building's rooms would otherwise breed zombies during the Last Day.

## Reusable patterns from the Sublevel 4 rebuild

- **A built bunker is never rebuilt, so a blueprint fix doesn't reach existing worlds.** Moving the orientation log's
  chest out of the stasis hall's aisle in `generate-bunker.py` left it in the way in the user's test world;
  `BunkerBuilder.clearAisle` (on the bunker's upkeep tick, beside `releaseClaire`) moves the old chest and its book to
  the new marker (`BunkerLayout.hallMarker`). Do the same for any scenery change players will meet in a built bunker.

- **The Records supply chest also holds *Activating Evolution*** (`EvolutionBooks.stock`, several copies and one per
  sleeper), and Claire's copy waits in the chest with her note (`EvolutionBooks.claire`); both on the upkeep tick, like
  the radios, so old bunkers get them ([guidance-and-admin.md](guidance-and-admin.md), "The Guide is the book").
- **The Records supply chest also gets radios** (`BunkerRadios`, one tuned walkie-talkie for every two sleepers), added
  on waking rather than in `BunkerBuilder.finish`, which fills the past's twins too ([village-events.md](village-events.md),
  "the living radio").

The bunker was rebuilt from scratch in November 2026 with a new layout (airlock, commons, stasis hall, records,
generator, infirmary, containment, maintenance, and the sealed Helix Ward with one private pod). What the player sees is in
[docs/the-past.md](../the-past.md#sublevel-4).

- **One geometry class, two designs.** `story/bunker/BunkerLayout` holds every room, pod, nameplate, receiver, survivor
  spot, the generator and Claire's chest, and `BunkerLayout.Scene` the Last Day's spots in the hall.
  `BunkerData.design` says which design a world's bunker was built with (`LEGACY`, the original rooms, for saves without
  the field), and everything that touches the present bunker asks `data.layout()`; the past is always `STASIS`. Old worlds'
  sleepers kept their pods because nothing hard-codes a coordinate any more. Add a spot to the layout, never to a caller.
- **Draw the past and the present from one script.** The rooms are drawn by `tools/generate-bunker.py`: the bunker as
  built, then a copy aged by 103 years, written as `stasis_<room>_past` and `stasis_<room>`. A block-by-block remap of one
  blueprint (`PastBunker.past`, the old way) can't move a prop, cut a hole or drop rubble, and an overlay of `_` cells
  escapes `BlueprintPlacementGameTests` (everything beside a keep cell is only a note). Two full blueprints are each
  validated and placed in full. Marker cells are protected from aging, and a game test checks both twins keep them.
- **Slice rooms by ownership.** The script draws every room into one grid in bunker coordinates; each cell belongs to the
  room that drew it last, and a room's blueprint holds only its own cells (`_` elsewhere), so shared walls never
  disagree and no marker is placed twice. The room boxes come out of the script (it prints the `Room` lines for
  `BunkerLayout`).
- **Every change the years made has a cause.** Copper oxidises by zone (most near the cave's water, least in the sealed,
  dry ward); cracks gather where the blast came through the ceiling and round the breach; moss thins with distance from
  the cave; the planter's azalea became the tree. Random noise on its own reads as noise.
- **Check the dark before the game does.** `py -3 tools/generate-bunker.py --light` propagates block light through the
  present and the past (slabs and closed trapdoors block it vertically, stairs and full blocks entirely) and lists every
  floor cell a monster could spawn on, by room. The in-game `BUNKER_DARK` only prints the first few cells of a long list.
  It found containment's cells, the ward's corner under the mezzanine and the floor under the far balcony.
- **Cobwebs hang three clear blocks up.** The first pass put webs in the ward's two-high escape vent and at head height on
  the mezzanine; `cobwebs()` now wants three air cells beneath.
- **The bunker stays 13 high.** The Last Day's stairwell is a fixed blueprint that meets the vault 18 below Odessa's
  street, so `LastDayData.origin()` is pinned there and the rooms must keep their roof under the street. Under Odessa the
  rock poured round the past bunker stops at the rooms' ceilings (`PastBunker.rock`): above them start the city's cellars
  and subway steps.
- **One sleeper apart.** `HelixWard.draw` picks from the Last Day's group when the light appears (never a lone player,
  never when `BunkerData.labOpen()` is false, which includes legacy bunkers); `seal` claims the ward (`claimLab`, pod index
  `LAB_POD`) and doses them (`HelixWard.dose`: a random rollable power, dormant). `BunkerService.begin` doses again if a
  crash skipped it, and sends the ward's own captions and music cue.
- **Logs go in chests, not on lecterns.** `BunkerBuilder.finish` puts a `@log:<id>` book in a chest's middle slot,
  `BunkerBuilder.log` reads it back from a chest or a lectern, and opening a chest with a story note in it counts as
  reading it (`StoryDiscoveryEvents`).
- **A new block needs fresh facts.** `tools/blueprint.py validate` and its support rules read `tools/block-facts.json.gz`;
  after adding or removing a block, run `py -3 tools/test.py BlockStateFactsGameTests` and copy `build/block-facts.json.gz`
  over it.
- **Long edit scripts go in files.** On this machine a long heredoc passed to the shell failed with `ENAMETOOLONG` and
  another with a quoting error; write the script with the file tool and run it.

## Reusable patterns from Primatech's ruin (the surface over the bunker)

`story/bunker/PrimatechRuin` is what a new world has at spawn: Odessa's Primatech Paper, collapsed. What the player sees is in
[the-past.md](../the-past.md#the-first-five-minutes).

- **A ruin of a building is that building's plan, brought down.** `Landmarks.primatechPlan` draws the real Primatech on a
  `CityCanvas.plan` canvas, which remembers every block and writes nothing; the ruin moves it over the stair and collapses it.
  A change to Primatech reaches the ruin by itself. A hand-drawn "lobby" only ever looked like the entrance to something.
- **Cut a building by a height per column, then drop what no longer holds.** `standing(u, v)` gives the skyline, whole bays
  lose a storey so the top is broken and not a slope, and `holdUp` floods from the floor and removes whatever came loose.
- **Take the partitions out.** `Building` closes off the middle of each floor with a solid ring. In a cut-away that ring reads
  as a stepped grey cone inside the wings. The ruin keeps the outer walls and floors and adds columns.
- **Keep what names it.** The doors, the sign and the ends of the canopy are protected from the collapse. The canopy's middle
  is gone on purpose: whole, it hides the sign from anyone standing on the forecourt.
- **The world's spawn is inside the build.** A respawn lands on top of whatever stands within ten blocks of spawn, so the middle
  stays low and the tall wings stand outside that radius. `PrimatechRuinGameTests` checks this and walks the way out.
- **The heightmap counts trees as ground.** Grading from `MOTION_BLOCKING_NO_LEAVES` left every trunk in the ring as a stump
  with grass on top. `BunkerStair.land` walks down past logs, leaves and plants to the real ground, and `looseLeaves` removes
  any piece of a tree that no longer reaches a trunk on the ground, branches included.

## Reusable patterns from present-day Odessa

### Scattered ruins

- The ten `ruins_*` blueprints come from `tools/generate-scattered-ruins.py` (December 2026: burnt, collapsed and ranch
  houses, filling station, diner, chapel, apartments in the `ruins` set; the Bennet house, Isaac's studio and Claire's
  refuge in `story_ruins`). Each is a 21-block plot built and aged like Odessa's outskirts, with **exactly one chest**
  (`finish` asserts it) holding the kind's loot table. Keep existing loot table IDs and painting markers; the script
  regenerates every NBT export and worldgen file. `tools/ruins-preview.init.gradle` photographs each from outside,
  above, its entrance and its chest (`-Ponly=a,b` for some). A set picks one structure per region by weight, so new
  kinds add variety, not density.
- **Building on protected ground.** The processor never replaces soil or stone, so template y=0 only fills dips:
  floors and paving are bottom slabs at y=1. `Ruin.chest` and `Ruin.bed` put a floor under themselves and `chest`
  clears the block above (a heap once buried one); `settle` drops anything left unsupported. **The story chest is
  never protected away:** with vanilla's `protected_blocks` a ruin on a slope, a riverbed or a tree trunk lost its
  chest (and its books) in three of ten preview sites, so `RuinsTerrainProcessor` always places a cell with a
  `LootTable` and clears the cell above it (water under the sea).
  `ScatteredRuinsGameTests.aHillNeverSwallowsTheStoryChest` buries every ruin to check. Every ruin needs some wooden
  slabs where `RuinWater.looseBoard` picks them (the first diner and gas station had none, so nothing floated when
  flooded).
- **How rare they are** is in `worldgen/structure_set/ruins.json` and `story_ruins.json`. When a blueprint changes, keep
  its loot and painting markers.
- **Books in ruins are written by `tools/generate-ruin-loot.py`** (each kind's own tales plus the shared `ruin_tales`
  and `survivor_journals` pools; pages at most 236 characters, titles 32). Every signed one is a `StoryDiscoveries`
  note (`RUIN_TALES`). **Claire's days are per reader:** `story/bunker/ClaireLoot` is a global loot modifier
  (`loot_modifiers/claire_journals.json`, amounts per table: whole part always, fraction a chance) that adds
  `ClaireJournals.next(player, n)`, the first days the opener has neither found nor carries, so every player reads
  Day 1 to Day 3892 in order. `RuinStoryGameTests` checks the order, the pages, and that every tale can drop.
- Ordinary ruins use 48-chunk placement regions (separation 20), story houses 96 (separation 40), keeping the old salts.
  These are candidate regions, not guaranteed distances or a promise of one ruin per region: biome checks still apply.
- Their jigsaw pools use `ancient_ruins`: `RuinsTerrainProcessor` (vanilla's protected blocks, except the loot chest)
  followed by `RuinsWaterProcessor`. The terrain tag keeps soil, stone, tree trunks and leaves; air cells must not
  carve hills flat. **Water must not be protected** or it prevents the ruin from being placed underwater. Keep
  construction in ordinary masonry and timber rather than turning sparse discoveries into metal, quartz or gem
  quarries.
- **Anchor in the seabed, not the water surface.** Every scattered ruin projects onto `OCEAN_FLOOR_WG`;
  `OdessaRuins.ground` likewise ignores water. `RuinWater.flooded` leaves rooms flooded, waterlogs compatible blocks
  and removes terrestrial foliage. The processor raises barrels (including inventory or lazy loot NBT) and selected
  loose wooden slabs to the first air cell above their water column. Append salvage after air cells, respect the
  current generation chunk's full-height clipping box, and never break through ice or a roof. Ordinary loot chests stay
  below. Odessa chooses each cache's floating position before filling it, records the raised journal position and skips
  the cupboard pedestal over water; `RuinWater.driftwood` supplies nearby boards. Nothing ticks or replenishes salvage.
  `ScatteredRuinsGameTests` checks deep water, per-chunk placement, journals, lazy loot and an actual flooded city district.
  Use `tools/ruins-preview.init.gradle -Pocean` for natural seabed and surface photographs.

### Shared city patterns

- **A city plan can be read without building it.** `CityCanvas.plan` must skip both `clearColumn` and `finish`, not
  just `set`: the first attempt at reusing `CityDraw` could clear the source world's columns. `OdessaRuins` and
  `OdessaDecay` reuse the original blocks and signs with `PrimatechRuin.DX/DZ`, keeping the avenue and every landmark
  in the same horizontal place as the Last Day. `OdessaRuinsGameTests.planningTheCityNeverTouchesTheWorld` guards this.
- **Let hills bury ruins; do not grade a whole city.** A common floor made a rectangular plateau with grass steps
  round it. `OdessaRuins.Terrain` snapshots each block before placement, picks a footing from the lower quartile of
  the lot, and keeps every original soil block and rooted tree. Only exposed downhill foundations are filled; road
  fragments follow the real surface and fade at the edges. Test an actual hill and trunk, not just a flat fixture.
- **A fixed place may be somebody's by now** (the user, December 27, 2026: nothing of ours is built in or by a player's home). The bunker and Odessa belong
  at the world's spawn, and this mod is added to worlds that have been lived in. `BunkerBuilder.under` looks for the nearest place whose lobby lies clear of every
  [home](village-events.md) when the bunker is first built, and `OdessaRuins` leaves out each of its blocks with one in or beside it (`spared`, saved: it isn't built, or
  finished later). The stair's grading keeps off players' blocks (`BunkerStair.Builder.set`). Both load the land they ask about: a house from before the mod is known only by what stands in it.
  `OdessaRuinsGameTests.aBlockSomebodyLivesInIsLeftAsItWas`.
- **Ruins must not be ore deposits.** `RuinMaterials.safe` is shared by the city, Primatech's ruin and its surface
  stair rails. It substitutes masonry or timber for metals, gems, quartz, storage blocks and valuable machinery,
  preserving stair, slab and door properties. Both city and Primatech tests scan the finished blocks for violations;
  supplies and personal keepsakes belong in the modest caches instead.
- **Settle across batches after all neighbours exist.** `OdessaRuins` builds nearest-first, saves both its construction
  and seam-cleanup cursors, and never redraws a finished block. A restart also keeps journal positions and emptied
  inventories. Clear both halves of displaced tall plants; settle hanging vines top-down as well as floor props
  bottom-up. Disconnected small branches and rubble fall away, while connected terrain and rooted trees stay.
- **Photograph terrain at each district's height.** `tools/odessa-ruins-preview.init.gradle` includes hills, the edge,
  street views, actual cache contents and both book formats, and checks every page with the real font. Audit the
  districts from their own footings: a single box down to a far valley reports untouched caves under the high lots.
  `CityAudit` must check whether **any** cell of a component touches the audit edge, not just its first cell: a canopy
  or beam can be rooted just outside the box. The regression also checks a truly detached internal block still fails.

## Reusable patterns from the bunker rework (the original rooms)

These are about the original rooms (`BunkerLayout.LEGACY`), which worlds built before the rebuild still have.

The stasis bunker (`story/bunker/`) was reworked in November 2026: the lab and infirmary grew, the plain rooms gained
structure, and the way out became the Last Day's own vault and stair, a hundred years on. What the player sees is in
[docs/the-past.md](../../docs/the-past.md).

- **The way out is drawn in code.** `BunkerStair` builds the vault, the switchback and (through `PrimatechRuin`) the ruined building at spawn, because
  its depth depends on the terrain (about 31 blocks on a normal world). Two lanes (the south one beside the vault, the
  north one behind a divider) climb along x 3..12 and turn on landings at both ends; the number and length of flights
  are worked out from the depth, so the last step is always the lobby's floor. The top flight stays open to the sky as
  a railed slot, as Primatech's lobby has it. A world too shallow for it (`BunkerStair.fits`, under 12) keeps the ladder.
- **One look, two times.** The vault, the hazard stripe, the rails and the SUBLEVEL 4 sign copy the Last Day's
  (`lastday_stairwell`, `PrologueService.vault`, `Landmarks.safeHouse`), so a player who lived the Last Day recognises
  the door they came through. The present's version is stuck open off its hinge, cracked, and grown over.
- **Vines need a face or a vine above.** A vine hung across a doorway is held by the vine above it, back to one on the
  lintel; one placed against air, glass or iron bars can't stay. Lichen, cave vines and hanging roots need the block
  above or behind them too. The audit finds the ones that don't.
- **Build into free rock, keep the pins.** The lab grew east and up and the infirmary west, keeping every cell that code,
  tests and `BunkerLayoutUpgrade` read (chests, lecterns, cots, survivor spots, lights). Moving the anchor with the
  growth keeps old cells at their world positions. Bunkers are built once, so all of this reaches new worlds only;
  existing worlds keep their rooms, ladder and hatch.
- **Audit the bunker too.** The bunker preview prints `BUNKER_AUDIT` for the rooms, the stairwell and the lobby. It
  photographs the vault, the stairwell, the slot and the lobby (`bunker-18` to `bunker-21`).

- **The guide starts in the player's reachable cell.** Choosing a cheaper goal-distance cell across a wall sent
  the thread through unrelated doors. `LastDayGuide.nearest` uses the actual cell first, then visible nearby cells;
  its weighted distance map penalizes doors and stores legal parent steps rather than guessing a downhill neighbour.
  `GuideRouteGameTests` checks street preference without losing necessary doors. `IntroDirector` guards the final
  blast cue once per prologue; `LastDayWave` and `LastDayCrumble` must not add shelter or masonry explosion booms.
