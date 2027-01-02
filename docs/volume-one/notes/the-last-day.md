# The Last Day, its film and its city: notes for agents

Volume One's, moved here when it was taken out (January 2027). The classes it names are in commit `73bb94f4`; how to bring
them back is in [the overview](../README.md#bringing-something-back).

## Reusable patterns from the Last Day (the playable prologue)

Every new player now lives the evening Odessa ended before waking in the bunker (`story/prologue/PrologueService`,
the light's timing in `PrologueTimeline`, Noah, Claire, Peter and Ted in `story/actor/StoryActorEntity`, the
apartments in `time/intro/city/Apartments`). The Space-Time vision reuses the actors to show Peter and Ted. What the
player sees is in [docs/the-last-day.md](../the-last-day.md).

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
  [built-bosses.md](../../../.claude/skills/minecraft-bosses/references/built-bosses.md). His fight reads the past's own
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
  re-sent every ten ticks at most (`PrologueService.evening`), so photograph it as [previews.md](../../agents/previews.md) says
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

## Reusable patterns from the Odessa rebuild

Odessa (`time/intro/city/`) was redrawn in November 2026 so nothing floats or dead-ends, and gained outskirts so the city
no longer ends in fog over grey concrete. What the player sees is in [docs/the-last-day.md](../the-last-day.md).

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
  [home](../../agents/village-events.md) when the bunker is first built, and `OdessaRuins` leaves out each of its blocks with one in or beside it (`spared`, saved: it isn't built, or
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

## Reusable patterns from the Last Day's music

The Last Day's music is the user's own two tracks (below, and "The user's own tracks"); its synthesized stems
(`lastday_evening`, `lastday_run`, `client/sound/LastDayMusic`) were deleted on December 3, 2026. What's left of
`tools/generate-lastday-music.py` makes the crash of every window bursting (`lastday_shatter`) and the ringing in your
ears after it (`lastday_ringing`), played by `client/DazeView`.

- **Stems that join at any moment are started together** (a lesson from the deleted stems): two loops on one chord
  chart start in the same tick, the second silent (`canStartSilent`, or a zero-volume sound never starts), and only its
  volume moves when it should come in. Starting the second stem later lands it anywhere in the bar.
- **Reverb with filters, not Python loops.** `fast_reverb` is the story cues' Schroeder room built from `lfilter` combs and
  allpasses.
- **Muffling the world without touching settings.** See `DazeView` in [story-and-scenes.md](../../agents/story-and-scenes.md): the
  ringing plays on the master channel, which the duck leaves alone, and so do the wave's rumble (`WaveRumble`) and the
  screams heard while out cold (`PanicSounds.dazed`).
- **Distortion from our own recordings, made live.** `PanicSounds.Dazed` reads the same CC0 crowd and scream clips as the
  panic, slowed to about two thirds with a wandering rate, low-passed at a drifting 600 to 900 Hz, through a big reverb,
  swelling with a 70 bpm double-thump pulse. `WaveRumble` is pure synthesis: a sub-bass sine rising from 32 to 48 Hz,
  low-passed noise for the ground, band-passed noise for the roar, and sparse rattles, all building to the moment of
  impact. Nothing from the reference library is in either.
- **Screams are single performers, never a crowd filtered down.** The first panic voices were cut from one crowd
  recording with a harmonic mask; the user heard them as poor quality, and a runner switched voices between screams.
  Since December 2026 `tools/prepare-screams.py` cuts clean CC0 Freesound recordings, one performer each (fetched once
  with the user's permission into `build/scream-sources/`, never committed): a loudness gate with hysteresis finds the
  utterances, anything under 20 dB over the recording's own floor or clipped is dropped (four of eighteen sources
  were), and the rest are high-passed, levelled to -17 dBFS RMS and written as Ogg Vorbis (`audio/panic/<voice>_<n>.ogg`,
  `audio/cry/` for Lily, who was cut in December 2026; nothing plays those now). `PanicSounds` groups them by voice and gives each runner one; the crowd bed also lets a whole
  scream carry from far off. Credits: `audio/panic/credits.txt`.
- **The user's own tracks (m4a) become Ogg without ffmpeg or Blender** (neither is on this machine):
  `powershell -ExecutionPolicy Bypass -File tools/m4a-to-wav.ps1 IN.m4a OUT.wav` (Windows' MediaTranscoder; copy the
  file out of OneDrive first, or it fails with "Unknown"), then `PYTHONPATH=build/audio-tools py -3 tools/wav-to-ogg.py
  OUT.wav OUT.ogg`. libsndfile's Vorbis encoder overflows its stack (0xC00000FD) on one big write, so the script writes
  in 4096-frame blocks. Their music is never remixed, only peak-limited. The Last Day film's song is
  `story/story_peter.ogg`, played by `client/sound/FinaleMusic` (fades in over 3 s, out over 2 s, on the music channel,
  keeping vanilla's music away). Over Ted's shot the user's `ted-explodes.m4a` (`story/story_ted.ogg`, 11.7 s,
  `--normalize --peak 0.9`, about -12 dBFS) plays as `FinaleMusic.TedTrack`: in over 2 s from `Finale.TED`, out over
  2.25 s from `Finale.DETONATE` (`tedLevel`, from the film's clock `LastDayCinematic.clock()`), at most `TED_PEAK` (0.7),
  with the song dipped only to `DUCK` (0.55) under it, so the two blend (the first cut, at full volume with the song
  down to a quarter over 1 s fades, was "a bit" loud and didn't blend). It arrived with an even level all through (no climax to line up), so it follows the shot. **Never `SoundManager.play` from inside a
  tickable sound's `tick()`:** the engine is walking its list of ticking sounds and the new one joins it mid-walk
  (ConcurrentModificationException in `SoundEngine.tickNonPaused`, a game crash). Queue it with `mc.tell` (`FinaleMusic.cueTed`). It was turned up with `--normalize` (one gain to a 0.95 peak, +6.6 dB) because it
  arrived peaking at 0.45. While the film plays, every other sound stops (`IntroDirector`, PROLOGUE_FINALE) and stays
  out (`LastDayCinematic.hush`, a `PlaySoundEvent` filter that lets through only the song and the film's own `ui`
  sounds): the user wanted no screaming and a silent explosion under the song. The film's start stops every sound
  category except MUSIC (`SoundManager.stop(null, source)`), so music already playing can fade instead of being cut.
- **The user's tracks by place** (December 3, 2026; all made with `wav-to-ogg.py --normalize --peak 0.9`, which
  reads FLAC as well as WAV): `story_leaving` (leaving-apartment.flac) from the street doors opening on "I'm ready"
  until the wave, and `story_after_blast` after it, both `client/sound/StoryTrack` (one class for a looped story track:
  fade in and out, 0.8 underground, once a day); `story_peter` for the film (`FinaleMusic`); `story_exploring`
  (exploring-bunker.flac) for the present-day waking, played by `BunkerMusic` in place of the synthesized
  `story_wake_music` (its file and generator are left, unused).  At the head of the stair (`BunkerService.atStairHead`: the last
  three steps and up, over the ruin's lot, known only where the bunker lies its full `BunkerBuilder.DEPTH` down) the
  server sends `BUNKER_TOP` once (`SURFACED`); `BunkerMusic.surface()` fades the exploring loop out over 5 s while
  `story_exit` (exit-the-bunker.m4a, December 6, 2026; 5 min 24 s, -23 dBFS) fades in over 2 s and plays once, not
  looped. Walking out of the ruin (`BUNKER_EXIT`, with *What happened...?*) runs the same crossfade if the stair head
  didn't, and never restarts it; the exploring music won't restart over it while the player is up there. Both FLACs arrived quiet (-24 and -26 dBFS), so even at
  full peak they sit near -21 and -20 dBFS: if they're too quiet in game, only a limiter can take them further.
- **After the wave, the user's second track** (`after-explosion-1.m4a` → `story/story_after_blast.ogg`, made with
  `wav-to-ogg.py --normalize --peak 0.9`, about -14 dBFS: a first cut at -19, "a smidge" under the film's -17 as asked,
  was "really quiet" in game, so a track's dBFS against another's is no guide to how loud it feels over the game;
  a ceiling of 0.95 overshoots to 1.03 after Vorbis encoding, so 0.9)
  is `client/sound/StoryTrack.AFTER_BLAST`: started once at `WAVE + DAZE` (on your feet) by `IntroDirector`, taking over
  looped, dipped to 0.8 underground, faded out over 3 s for the film, Noah's scene or the pods.
- **Slowed time's three sounds are the user's own** (December 7, 2026: `sfx_ablty_timeslow_strt/loop/stop_01.wav`
  from `OneDrive\Desktop\Music-HeroesEvolved`, their own folder, not the reference library) as
  `ability/time_slow_start`, `time_slow_loop` (9.94 s, joins without a seam as delivered: the step across the join
  was under the 99th-percentile step inside it) and `time_slow_end`, each through `wav-to-ogg.py --peak 0.9` and
  nothing else. `client/sound/TimeSlowLoop` plays them on each client from `ClientTimeFlow.slowed(player)` (a field
  slower than 1 and not stopped reaches the player, or they hold it), so one rule covers Between Seconds, Perception,
  the holder, those caught and server-wide reach: start once as it turns true, the loop eased in over 2 s under it and
  looped (`looping`, not streamed), and as it turns false the loop out over 0.75 s under the end. The server's old
  slowed-time cues (`TIME_SLOW_STOP` at start and end, Perception's beacon and warden sounds) were removed so nothing
  doubles; stopped time keeps `TIME_SLOW_STOP` and its own loop.
- **A dimension change stops every sound** (`Minecraft.setLevel` calls `soundManager.stop()`). A cue that must finish
  plays before a teleport across dimensions, not across it.
- **The Company raid's track** (December 7, 2026: the user's `agents-raid.flac`, 81.6 s, arrived at -20.8 dBFS with a
  0.66 peak) is `sounds/music/company_raid.ogg` (`COMPANY_RAID_MUSIC`), made with `wav-to-ogg.py --normalize --peak 0.9
  --loop` (about -17 dBFS, 80.8 s). It ended with 0.8 s of ring-out after the music stops, which looped as-is drops out
  for that long every turn; `--loop` finds where the music stops (the last 20 ms window within `LOOP_DROP`, 9 dB, of the
  track's median level), ends the file there and adds the tail onto the start, the way a loop rendered here folds its
  tail (nothing else changes). Check a loop by playing it twice end to end: the level across the join stayed at about
  -20 dB and the step across it was smaller than a typical sample step. `client/sound/RaidMusic` plays it looped on the
  music channel (in over 2 s, out over 3 s, vanilla's music held off with `SelectMusicEvent`) while `ClientCompany.op()`
  is RAID, which the server says to the raided and to anyone within `Raid.REACH` of their home (`CompanyOps.kind`,
  `Raid.around`); coming back while it fades brings it up where it is rather than from the top.

- **The way back's three tracks** (December 21, 2026: the user's `sylar-wayback-intro`, `-fight` and `-fight-end` FLACs) are
  `sounds/music/sylar_wayback_{intro,fight,end}.ogg`, made with `wav-to-ogg.py --normalize --peak 0.9 --loop` like the
  raid's. `client/sound/WayBackMusic` asks one question each tick, `wanted()`: INTRO from landing in the frozen city, FIGHT
  from the stab (`IntroScene.fightAt`), END from the blow that beats him until everyone is home (the butterfly effect, the
  theft and Peter's scene). Each fades over the one before it; a lost hold fades whatever plays. His Collection's theme
  (`SylarMusic`) now plays only in his hall.
- **The End's two fights play the user's own tracks** (December 22, 2026). The Dragon has `end-dragon-fight.flac` as
  `sounds/music/end_dragon_fight.ogg`; Sylar has the way back's `sylar_wayback_fight`. `client/sound/EndBattleMusic` loops one for
  the whole of each fight and fades between them; the synthesized arrangements for each phase no longer play. Still
  synthesized, each until the user gives a cue: the chord as the Dragon falls (`end_false_victory`) and the record. `MUSIC HOOK` in
  the code marks where a cue is wanted; the reveal has none. From Sylar's last hit to the crater it is ours ("The whole ending" above);
  `end_last_light` only plays when his death has no film.

## From previews.md (taken out of the live notes, January 2027)

- **A step due before its neighbour's shot frames that shot.** `ProloguePreview` shoots three ticks after a step, and
  any step due sooner runs first, so the shot shows what that step set up. The Last Day's "thread behind" shot showed a
  guard's holster this way (the next camera moved two ticks on). Don't cure it by holding every step until its shot is
  taken: a dozen of that preview's shots are framed by the step after them (`8jj-into-the-hall` is taken once the next
  step has carried the player through the breach), and a global hold re-framed them all. Hold only the shot that needs it
  (thread shots do), and take a waiting shot at once if the day's phase moves on, since its phase age starts again.

## From story-and-scenes.md (taken out of the live notes, January 2027)

### What the world remembers of the way back (December 19, 2026)

The trip's outcomes ([peter.md](../../peter.md), "What the world remembers"; the plan's old step 12). One question answers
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

## From audio.md (taken out of the live notes, January 2027)

The Last Day's pods and the bunker's waking have four short music cues (`tools/generate-story-cues.py`, `ModSounds.STORY_*`,
played once by `IntroDirector.cue` on the music channel when a `TimeIntroPayload` stage arrives): `story_sealed`
(PROLOGUE_POD), `story_years` (PROLOGUE_YEARS, with the *103 years later* title), `story_ward` (PROLOGUE_WARD, sealed in the Helix Ward), and the waking's `story_wake_music`, a seamless 128-beat loop that `client/sound/BunkerMusic` fades in once the
player is out of the pod and the alarm is over (BUNKER_MUSIC) and fades away when `BunkerService.music` sees them leave
the bunker (BUNKER_EXIT, with the *What happened...?* advancement). The wake music is designed to the shape of the reference track the user picked (`Individual Layers and Alternate Encodings`,
Music_03: D minor, about 92 bpm, roots D-F-D-C, a hush at 35 to 55 s and its peak near 60 s) with our own chords and motif, and two swells inside it follow the user's Score 01 stingers: a rise to the peak at 1.5 to 2.5 s,
sung by a synthesized choir (`sung`: additive voices shaped by vowel formants, ~5.5 Hz vibrato) round C5 to E5, where
the references' voices sit (round vowels, most energy near 300 Hz).
