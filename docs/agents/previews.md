# Previews and photographs: notes for agents

A preview is a real game client that stages scenes, takes screenshots and quits. It is the only way to see what an
effect, pose, build or HUD really looks like, so **photograph every visual change and look at every shot** before
calling it done (the quality bar is 2.0's: [animation-guide.md](../animation-guide.md)). Show the user the shots: they judge
the look.

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md).

## Running one

- **`py -3 tools/preview.py <name> [its own -P options]`** runs `tools/<name>-preview.init.gradle` and prints its checks, the verdict and the
  new pictures:

  | Command | Does |
  | --- | --- |
  | `py -3 tools/preview.py new-powers -Ppower=aurora -Pscenes=b01` | one run, in a game of its own |
  | `py -3 tools/preview.py new-powers -Ppower=aurora -Pscenes=b01 --stay` | the same in a game that stays up: **use this while you work on a look** |
  | `py -3 tools/preview.py new-powers -Ppower=aurora --sheet` | also lays every new picture on one, `sheet.jpg`, so a run is looked at in one go |
  | `py -3 tools/preview.py awakening --with shaders` | with another init script after the preview's own |
  | `py -3 tools/preview.py plunge --with shaders -Dheroes.preview.reversed=true` | the mod's listeners called in the packed jar's order, not the development folder's: for anything drawn over the screen ([story-and-scenes.md](story-and-scenes.md)) |
  | `py -3 tools/preview.py --list sylar` | the previews there are, with these words |
  | `py -3 tools/preview.py --stop` | closes the game that `--stay` left up |

  - **`--stay`** saves the minute that starting the game takes. Measured in a cloud container: one scene of a power, 62 s in a new game, 20 s
    in one that is up, 39 s when a texture changed too (the game loads all its pictures again). The next preview may be another one, with
    other options. What you changed is put into the game first: code, textures, models, shaders, sounds. It starts a new game by itself, and
    says why, for a mixin, an event listener, a static value of the mod's, or anything under `data/` (blueprints, balance).
  - **Take the pictures you show from a run without `--stay`.** A game that has been through ten worlds isn't quite a new one.
  - **How a driver starts over:** the agent in `tools/hot/Hot.java` puts back every static field of `src/uitest` as it was when the class was
    loaded, and `uitest/PreviewStay` leaves the world, restores the options and shows the title screen, where every driver begins. So a
    driver keeps its state in its own static fields, and ends with `PreviewQuiet.quit()`; what it changes in the mod's own statics or the game's it
    puts back itself.
  - Edit and compile while a preview runs: its game runs a copy of the classes. A preview whose script puts files in place just before the
    start (a shader pack, another mod's jar) goes through Gradle as before, and can't stay up.
  - On a cloud machine it brings its own screen (Xvfb) and draws in software, 5 to 15 frames a second. Pictures late or missing:
    `-Dheroes.preview.tickrate=8`.
  - Gradle alone still works: `./gradlew runClient --init-script tools/<name>-preview.init.gradle`.
- **The new world's powers** (`tools/new-powers-preview.init.gradle -Ppower=aurora`, or `sunborn`, `worldwalking`, `redshift`, `heavyweight`, `shade`, `overgrowth`, `entropy`, `duplication`, `mirage`, the reworked `time_manipulation`, or `together` for the reactions from `redshift` to `mirage`; `uitest/NewPowersPreview`): every
  move of one power, from the side, at noon and at night, and in first person, with foes that can really be thrown;
  `"-Pscenes=(b03|c0).*"` picks scenes, `-Psize=1600x860` is the window (a wide one shows more of the first-person arms), `-Ptag=name` gives a run its own folder so two runs of one power can go side by side (start the second once the first game is up: they share a generated argument file), scene `z01-crowd` reports what six fighters casting at once cost the processor and the graphics card (run it alone), and the run fails if any press is refused. Two powers can be shot at once, with a shader pack too. The game
  window still hears the real keyboard: a stray Alt while a scene held W fired a dodge into two flight shots. Shoot a
  scene again before looking for the bug. **`-Pflashes` measures every frame** and prints `PREVIEW_FLASH <scene> tick <n>` for
  one unlike both its neighbours: photographs are a few frames of hundreds, so a view that flashes slips between them.
  Add `-Pagain=12` to run each scene twelve times when a fault comes only now and then. A foe there has no goals, so
  push it (`Scene.each`); `getNavigation().moveTo` does nothing.
- **Electrokinesis and Vibe** (`-Ppower=electrokinesis` or `vibe`, scenes in `uitest/RemadeScenes`) use the same driver: `a` to `e` the
  five moves by press, `f` and on the skills and getting about, `m0x` what Peter, raiders and gifted mobs do with them.
  `TICKRATE`-style slowing (`-Dheroes.preview.tickrate=8`) gives a frame a tick in a container. Old shots stay in the folder: check
  a file's date before calling a frame wrong. Vibe's `walk-` scenes run `uitest/BreachWalkMeter`, which prints how far
  the eye, the look and the pace jump on the frame somebody goes through a door.
- **Sylar's leap as lightning** in the Wayback fight: the way-back preview with `-PwayBackOnly=roof`, two minutes instead of the
  whole fight.
- **The compass tree** (`tools/compass-tree-preview.init.gradle`): a new power's Build page empty, half learned and full.
  **`-Pevery`** photographs the Build page of all 28 powers, old and new (`-Ppower=a,b` for some), at 1920x1080 with GUI
  scales 2, 3 and 4 and at 1280x720 with 3, and prints `TREE_PAGE PASS` or `FAIL` for each: it fails if any name overlaps
  something or is cut short. Run it after renaming a skill, changing a tree's shape or touching `CompassTree`,
  `CompassLabels` or `PowersScreen`. All 28 take about three minutes in a cloud container.
- **Electrokinesis's Charge** (`tools/charge-preview.init.gradle`, `uitest/ChargeAuraPreview`, flag
  `heroes.preview.charge`, `-Ptag=<name>` for before/after sets): the field and arcs from the side, the front and two
  poses, first person and cupped palms at 20, 55 and 100 Charge with husks present, at dusk, then the HUD meter empty,
  filling, charged, full, spent and refused (in the ring row at the top left). Add the shaders script for the pack's look.
- **Matter Assembly** (`tools/assembly-preview.init.gradle`, `uitest/AssemblyPreview`, flag `heroes.preview.assembly`):
  25 shots of the whole kit from side cameras, with checks. It paid for four lessons that apply to any preview:
  `TempestCamera.fix` for a side view (third-person back hides whatever the player aims at behind the head); a
  **Peaceful** world deletes the zombies and pillagers a shot needs (use EASY, mob spawning off); `hideGui` also hides
  the first-person hands (cancel `RenderGuiEvent.Pre` instead); zombies burn at noon (use a husk), and the first frames
  after loading can show an unrendered sky.
- **The End's two fights, a move at a time (December 22, 2026):** `tools/seal-preview.init.gradle` (the Dragon: every move, a
  knot breaking, the linked pillars (`spires`, `spire_dome`, `spire_guards`, `spire_swoop`, `spire_fuse` and the rest, in the
  order they have to go), each phase's body, the small Dragons, the fall and the change; `-PsealOnly=sweep,undertow`) and
  `tools/inheritance-preview.init.gradle` (Sylar: every move with real opponents, both changes, his endings;
  `-PinheritOnly=talons,flay`). Each stages one move, holds the boss off between shots (`e.holdOff`) and photographs it from
  the side at the ticks its geometry class gives, so a changed windup moves its photographs with it. A party of four in
  charged suits: `-PsealOnly=loose,shackles`, and `-PinheritOnly=copies,mock,hand,finger,hunger,hunger_eyes,free,free_near,grounded`
  (`InheritancePreview.friends`: three `FakePlayer`s in the level, their armor given an energy store for the run). A shot that
  drains them must refill them and clear `SuitDrain` first, or the next shot's armor is still being held empty.
  `-PinheritOnly=reveal -Pterralith=<a folder with Mekanism's jar>` plays every line of his reveal and then drains three real
  MekaSuits, and reports what each piece held before and after.
- **Endgame:** `tools/endgame-preview.init.gradle` photographs the native End island, both temporary ruins and the whole
  encounter in order, into Sylar's death.
  Its driver is `endgame/EndgamePreview`; photos are in `build/endgame-preview/screenshots/`. Both ruin lighting audits
  must be clean. The final death photos show the actual emissive PlayerModel, the white flash and the ability wave.
  `tools/dragon-preview.init.gradle` runs the same driver for the Dragon alone (about 1,600 ticks, photos in
  `build/dragon-preview/screenshots/`): the Living Seal and its rings, a knot close-up, every move's opening pose and
  strike (Starfall, Riftdive, Severing Breath, Descent, Bite, Tail Sweep, Wing Buffet, Seal Rush, Scorch, Roar, Rift Leap,
  The Unmaking), the Seal shattering, the boss bar (the one shot with the HUD on), a feeding knot, a bring-down, Riftbrand
  and each phase. `sky()` frames a flying Dragon from low behind the player so the marks and the body share the shot;
  `profile()` frames its chest side-on from whichever side has a clear view (the altars' pillars stand close to where it
  lands), so its poses read.

- **Wither:** `tools/wither-preview.init.gradle` photographs the story: the native construction knitting together, the
  seam splitting behind it and tearing open, the Wither dragged backwards through, the standing breach, the arrival out
  of a tear over the Ossuary's dais (first person), the Ossuary from above, the entrance and the wall, the death scene,
  the detonation (the camera's player holds a shield power so the blast can be seen, then is knocked flat by
  `WitherArena.blast`), blackout, blinking awake under the vault, the exit where it died, and the home breach slamming
  shut. Driver: `uitest/WitherPreview`; photos: `build/wither-preview/screenshots/`. It runs `CityAudit` over the cage
  (its dark-floor count is wall tops and the foundation rim: the cage's void biome spawns nothing).
  `tools/wither-rework-preview.init.gradle` photographs every move's warning and landing (a charge staged into a
  pillar), all three phases, 37 seconds of unpaused pursuit with real movement input, the Wither Guide and clicks on
  the actual admin start/entry/phase/cancel controls. Driver: `wither/WitherReworkPreview`; photos:
  `build/wither-rework-preview/screenshots/`. `tools/wither-locks-preview.init.gradle` photographs its locks as a
  empath and then a pyrokinetic sees them: the ward and its hearts with the glint, an aimed sever, a heart
  shattering and re-forming, the ward breaking, a feeding heart, the brood carrying bone back, the Hunger Mark, the
  open star, the discharge's last moment and a dodge out of it, the Guide's Wither chapter (Isaac's paintings only since December 19, 2026; the shot is still named `18-guide-your-power`) and the admin status. It
  reports PASS or FAIL for the override, the ward, the mending and the dodge. Driver: `wither/WitherLocksPreview`;
  photos: `build/wither-locks-preview/screenshots/`. `tools/wither-moves-preview.init.gradle` photographs its four
  newer moves warned, struck and ended (Breach Step, Tail Reap, the Bone Cage broken by a power, a Starving Well
  drifting and collapsing) and reports PASS or FAIL for each. Driver: `wither/WitherMovesPreview`; photos:
  `build/wither-moves-preview/screenshots/`. `tools/wither-touch-preview.init.gradle` photographs it speaking behind its wall
  before the fight (chat shown), the wall coming down, and hard mode: its light falling over the Overworld at night and a
  zombie that rose with a power, with the admin status. Driver: `wither/WitherTouchPreview`; photos:
  `build/wither-touch-preview/screenshots/`. `tools/wither-room-preview.init.gradle` photographs the room itself: whole
  (the closed vault, the hide's tears and the breach sky through them, the floor's relief), the vessel breaking a frame
  at a time (the wall's arcs falling, the middle rib coming down), Critical Mass (the hide shed, the floor's cracks),
  and the scars a slam, a crashed charge and a beam leave. It reports PASS or FAIL for the room having broken. Driver:
  `wither/WitherRoomPreview`; photos: `build/wither-room-preview/screenshots/`.
  `tools/wither-ruin-preview.init.gradle` photographs the two moves that use the broken room: Undertow from above and
  at eye height (the gap lighting, the tide, the pockets of still air outlined behind stone) and Vaultfall twice, from
  above and from the floor, a frame for each stage of the fall, then the scar and the stumps. It reports PASS or FAIL
  for the gap and the rib it picked, for a fighter with no keys held being dragged 5 to 14 blocks, for the hide being
  shed, and for the ribs and stumps in the admin status. Driver: `wither/WitherRuinPreview`; photos:
  `build/wither-ruin-preview/screenshots/`. Lives and the Asylum: `tools/asylum-preview.init.gradle` (driver
  `uitest/AsylumPreview`, 29 photos: the heads under the ability tiles, a last light among Husks, every trial with its
  answer, Hiro's greeting and farewell, home); photos: `build/asylum-preview/screenshots/`.
  The book's Gifts and the Journal's Objectives (Trello #295): `tools/objectives-preview.init.gradle` (driver
  `uitest/ObjectivesPreview`, 13 photos: both tabs, a power's chapter and its catalogue, scale 3, the toast, the tracker,
  the Objectives page before and after Claim, a picked Track, the admin row, and FTB Quests' book on our chapter when
  run with `-PftbQuests=<a mods folder holding FTB Quests, FTB Library, FTB Teams and Architectury>`); photos:
  `build/objectives-preview/screenshots/`.

- `./gradlew runClient --init-script tools/<name>-preview.init.gradle [-P<option>]`. Each script loads its driver from
  `src/uitest/java/com/jayptucker/heroesevolved/uitest/` (never shipped in the jar), sets its own
  `heroes.preview.<flag>` system property, and runs the client in its own folder under `build/`, so it never touches a
  real world. Screenshots land in `build/<folder>/screenshots/`.
- `JAVA_HOME` must be a Java 21 JDK (it already is on this Windows machine).
- **End every driver with `PreviewQuiet.quit()`,** never `Minecraft.stop()`, which saves every chunk Odessa and the
  bunker touched and leaves the window black for minutes. `quit()` prints `PREVIEW_DONE`, writes `preview-result.txt`
  and halts the game without saving its throwaway world.
- **Pass or fail honestly.** On Windows the halt leaves a failing exit code, so a script without the result check ends in
  BUILD FAILED even when every photo was written: look for `PREVIEW_DONE` in its log. **Every new preview script applies
  `tools/preview-result.gradle`** (the amp and combo previews do), which reads `preview-result.txt` instead; see
  "Previews that pass or fail honestly" below.
- **On a Mac:** if the run fails with "Failed to locate a primary monitor", the display is asleep:
  `caffeinate -u -d -t 600` wakes it. There is no `py` launcher: `tools/motion-lint.sh` and `tools/motion-strips.sh`
  call `py -3` and stop with exit 127 after the game part has run. Run their checker yourself with `python3`
  (`python3 tools/motion-lint.py TIME_KNEEL TIME_KNELT`: gesture names as separate arguments, not one comma list), and
  the strips' two `./gradlew runClient --init-script tools/motion-preview.init.gradle -Pgestures=A,B -Plabel=L` runs
  (the second with `-Plook=first -Plabel=L-first`) directly.

## Staging a scene

- **A preview player never enters the Last Day now (November 2026).** `PreviewQuiet.joined` marks every preview's new
  player as having slept through it at login, so the bunker wakes them in the overworld instead (only
  `heroes.preview.prologue` keeps the prologue). About forty drivers never skipped it, and those that teleport within
  `p.serverLevel()` put the player at y=-60 under the prologue city (the Invisibility preview did). A player below the
  world fails the run (`PreviewQuiet.fell`). Teleport into `server.overworld()` explicitly all the same.
- **Stage in the overworld, 50 or more blocks from spawn.** A new preview player starts in the Last Day's city, which is
  another dimension, and near spawn the bunker's walls trap the player. Call `PrologueService.skip` and then
  `CryoChamberService.release`, teleport into `server.overworld()` explicitly, force-load the staging chunks, and keep
  every scene inside that one small area. `HydroPreview.stage` and `reset` are the pattern to copy: a few force-loaded
  chunks about 150 blocks out, nine spots 12 apart, and per scene a reset that forgets the power's state, clears
  cooldowns and effects, refills stamina, discards the last actors and fixes the time of day.
- **Log the dimension and the block underfoot** before trusting any shot (`HYDRO_PREVIEW staged in ... on ...`). A
  preview that skipped this photographed void.
- **Clear effects before the first shot.** A player just released from the bunker has darkness for a few seconds.
- **Grant powers the normal way, then sync.** Call `PlayerPowerSyncService.sync` after granting a power, or the HUD doesn't
  know it has one. Handing a power over with `setData` skips the power-change path (see the preview gotcha below).
- **Press the real key to photograph a move** (`AbilityUseService.activateAssignedAction`), not its service method. What
  runs after a move (its generic gesture, sound and cost) is skipped otherwise: the radiation photographs showed new
  gestures that every player saw replaced. `RadiationPreview.press` also checks that the key really cast.
- **A second player in a scene is a fake one** (`uitest/Mates`), and four things about it have to be done by hand. Send
  `ClientboundPlayerInfoUpdatePacket.createPlayerInitializing` before it is added, or no client ever draws it. Override
  `canHarmPlayer`, or it is nobody's enemy. Nothing ticks it, so it can't be the one who carries or runs: that is the real
  player, and a road it "ran" is laid by hand (`RedshiftPreviewLink.ran`). And its gauges are never made or synced
  (`Reserve.pool`, then `sync`), so whatever a client reads off them is missing. Each of these looked like a fault in the
  reaction being photographed.
- **Lay painted wear on blocks a few ticks after the blocks** (`EntropyPreviewLink.patch` at tick -8). Sent together, the
  paint reached the client first and stayed up after its wall had fallen.
- **Play in survival** for anything that hits a mob (see "Photographing skills" below), and give actors no AI and a lot
  of health. Actors with no AI ignore shoves, so check knockback in game tests, not previews.
- **Creative flight stops** when a reset stands the player on the ground: start it again after every teleport into the
  air (`GiftedPreview.hover`), or the shots are taken from the ground.
- **A frame per stage of something fast: slow the game, and capture by the effect's own age.** A full-size capture
  stalls the client about a third of a second, six ticks at full speed, so a twelve-tick fall photographed tick by
  tick gave one frame, at age 5.9. `WitherRuinPreview.falls` slows the server from the driver
  (`tickRateManager().setTickRate(4)`, back to 20 afterwards) and takes each frame from the render hook when the
  running set piece's own age passes the next target (`SetPieceClient.running(piece)`, `age(partial)`), logging the
  age it got. Set the slow rate before the last ordinary capture ahead of the sequence: a capture at full speed
  eats the first six ticks.
- **Hide chat** (`options.chatVisibility().set(ChatVisiblity.HIDDEN)`), and hide corner labels while a black hold tint
  is up. Leave the GUI on when the effect being photographed is drawn over the HUD (Vibe's vision washes).

- **On Peaceful the game takes away every monster,** the story's too, before the shutter opens. `NoonStage` sets Normal for the run and puts Peaceful back after it, so that nobody
  is killed between shots.

## Cameras

- `TempestCamera.fix(at, lookAt)` holds a still camera; `fix(null, null)` clears it. Keep the game in a third-person mode
  so the player's body is drawn.
- **Clear a fixed camera before the player changes world** (`CompanionPreview`, case 440). The world's drawn sections
  follow a fixed camera (`CameraSectionsMixin`), so one left at the overworld spot centres the Nether's drawing there,
  the player's own section is never built, and the loading screen waits until its 30-second give-up. Fixed tick numbers
  then race the loading screen: time shots in a new world from the tick it is first drawn (`mc.screen == null` and the
  new dimension), not from the teleport.
- **Queue a fixed camera behind the scene's reset on the server thread** (`HydroPreview.side`): the reset clears the
  camera, and with any server lag a clear sent in the same tick, or a few ticks later, lands after the fix.
- **A front camera sits on the far side of anyone in front of the player**, and inside a standing mob: move the player
  clear first, or use a child villager (`setBaby(true)`) to see over them. A back camera hides whatever the player
  aims at behind their body: use first person or put the target close.
- **Time shots to what the client has.** A cast reaches the client two or three ticks later (see "Photographing
  skills"). For a change that plays over time, shoot by its progress, not by tick (`ShapeshiftPreview.watch`).
- **A step due before its neighbour's shot frames that shot.** `ProloguePreview` shoots three ticks after a step, and
  any step due sooner runs first, so the shot shows what that step set up. The Last Day's "thread behind" shot showed a
  guard's holster this way (the next camera moved two ticks on). Don't cure it by holding every step until its shot is
  taken: a dozen of that preview's shots are framed by the step after them (`8jj-into-the-hall` is taken once the next
  step has carried the player through the breach), and a global hold re-framed them all. Hold only the shot that needs it
  (thread shots do), and take a waiting shot at once if the day's phase moves on, since its phase age starts again.
- **Wait for state, not ticks, when the server re-sends it on a cadence.** The thread of light's way comes every half
  second, so a shot three ticks after a teleport drew the way from where the player had been, off to one side. A thread
  shot waits for a way that starts where the player stands, turns them to look down it, and fails the run if none comes
  (`ProloguePreview.threadShot`).
- To photograph what only one viewer sees (a foe's private piece), have the driver send that piece to the local player.
- **People lying or sitting at street level** (the Last Day's family) took five passes to photograph. Stand the player
  well away and behind the camera (beside the target they fill the frame, or the camera ends up inside their head); pick
  the angle by raycasting a ring round the target for a clear line, as street trees and lamp posts block most fixed
  angles (`ProloguePreview.view`); and hide the HUD for those shots on the client thread when the shot is scheduled
  (`ProloguePreview.BARE`), because the chat box covers the lower third of the frame.
- **A spectator left in front of a fixed camera cuts a hole in the picture.** Its own head is drawn as a nearly clear box before block entities are, so
  the chart room's wall and book vanished behind it. Stand the player behind the scenery (`FreighterPreview.landfalls`).

## Looking into a running game

`py -3 tools/live.py` reaches every game that it, `tools/test.py` or `tools/preview.py` started. Use it before you add a log line and start again:

| Command | Does |
| --- | --- |
| `py -3 tools/live.py start server`, then `start Ann Ben` | a development server on this machine, and a real game for each player, already in it |
| `py -3 tools/live.py swap` | compiles, and puts what changed into every game that is up (about 8 s); says so when a change needs a new start |
| `py -3 tools/live.py run 'player.getHealth()'` | runs Java on the server's thread and prints what it returns; `server`, `level` and `player` are there. `--client` for the client's side (`mc`), `--beside Undercroft` to reach that package's own members, `--file` for more than a line |
| `py -3 tools/live.py ask SuperMeter#FULL` | a static field, or what a static method returns |
| `py -3 tools/live.py look Ann` | a screenshot of what that game shows now |
| `py -3 tools/live.py stuck` | what the game's own threads are at, twice: the same place both times is where it hangs |
| `py -3 tools/live.py errors` | every exception in its log, once each, with our own lines |
| `py -3 tools/live.py stop` | closes them |

- **`--in <name>`** picks one when several are up; the first column of `py -3 tools/live.py` is the name.
- **A test or preview that waits for something** can be asked what it sees while it waits: run it with `--stay`, or simply while it runs.
- **What `run` changes stays changed** for the rest of that game: don't take a verdict from it afterwards.
- For the four-player quests in a cloud container there is room for a server and about four games, and nothing beside them (`--heap 2G`).

## Where a held item's axes point

Three preview runs of Hiro's sword went on guessing its `display` transforms (the blade hung upside down, then
pointed at the floor) before the frames were read out of vanilla. They are fixed; compute from them:

- **A `display` rotation turns about Z first, then Y, then X** (`ItemTransform.apply` uses JOML's `rotationXYZ`), all
  about the item's own axes before the turn. A roll meant for the screen goes into depth if a Y turn follows it. The
  translation is in sixteenths along the frame's axes and is applied before the rotation; the model's (8, 8, 8) is the
  frame's origin.
- **Third person** (`ItemInHandLayer`: `translateToHand`, X -90, Y 180, then 1/16 right, 2/16 forward, 10/16 down
  the arm): +X is the player's right, **+Y points forward out of the fist** (perpendicular to the arm), **+Z runs up
  the arm toward the shoulder**, so -Z is the fingertips. Vanilla's swords lie along +Y: forward from a hanging arm,
  straight up from an arm held out. `HiroSwordPreview.logArm` prints the arm's angles at a shot (an item lifts the idle
  arm 18 degrees: `HumanoidModel.poseRightArm`).
- **First person** is the camera's frame: +X right, +Y up, -Z away from the eye, with the hand's origin 0.56 right,
  0.52 down and 0.72 forward. Vanilla's `handheld` sword, `[0, -90, 25]`, is a flat sprite turned to face the eye.
- **GUI and item frame**: +X right, +Y up on screen, +Z toward the viewer; a frame draws its item at half size, so
  `fixed` needs about twice the `gui` scale to fill it corner to corner.

## One driver, one flag

- **Every driver needs its own `heroes.preview.*` flag.** Two drivers on one flag (`heroes.preview.styles` and
  `heroes.preview.time` were both reused once) start two worlds, fight over the camera and photograph the dark.
- **Print results; never throw** from a server task (see "Photographing skills"). Checks print a `PASS`/`FAIL` line, as
  the fighting preview's `INPUT ... PASS/FAIL` does, and report failures with `PreviewQuiet.report` so the run fails.

<!-- from speedster containment -->
- **Previews with two players.** A preview needs a second player for this: a `FakePlayer` added to the player list,
  announced with `ClientboundPlayerInfoUpdatePacket.createPlayerInitializing`, and given an `EmbeddedChannel` as its
  connection's channel. **Without the channel the server crashes** the first time it syncs the time to every player
  (see `uitest/ContainmentPreview`). Game tests that hurt a `FakePlayer` must also zero its
  `spawnInvulnerableTime`, or it ignores damage for its first three seconds. **A `FakePlayer` ignores `teleportTo`**
  (its connection's `teleport` does nothing): move it with `moveTo`, and set it down by hand after anything that
  folds a party somewhere (`uitest/SylarStalkPreview.stand`). **It never ticks either, so nobody is told when what it
  holds changes:** Hiro's sword was in shards on the server and still whole in the stand-in's hand on screen (the user:
  *"Hiro's sword doesn't break like it should"*). Give it a `tick` that sends `ClientboundSetEquipmentPacket` for the
  slots that changed (`uitest/AdminPreview.friend`), and check what the client's own copy of it holds, not only the server's.
- **Granting a power plays its awakening.** Granting Pyrokinesis in a preview rang the ground with fire that burned
  through every later shot, and Quake carved a crater under the player. Add the power to
  `ModDataAttachments.POWER_INTRO_HISTORY` before granting it (as `EveryPowerDrill` and `SylarStalkPreview` do).
<!-- from Empathic Mimicry -->
- **Preview gotchas.** A camera behind the player can't see a thread that runs straight ahead (the body hides it):
  stage sources off to the side.
<!-- from the Odessa rebuild -->
- **Previews open maximized and start with F1 on (December 2026, the user's ask).** `PreviewQuiet.frame` maximizes the
  window (never fullscreen; the init script's `--width/--height` is only the size before that) and sets `hideGui` at
  the first client tick. `KEEP_SIZE` keeps the trailer (1920 by 1080) and the motion sheet (1100 by 800 cells) at their
  size; `KEEP_HUD` lists previews whose subject is the HUD, chat, a title or Jade, or that shoot first person (F1 also
  hides the hand). A new driver that shoots first person or the HUD sets `hideGui = false` for that shot, or joins
  `KEEP_HUD`. Auto GUI scale follows the bigger window (4 on a 1080p screen), so set `guiScale` for a shot that needs one.
- **Previews are silent.** `uitest/PreviewQuiet` mutes the game whenever a `heroes.preview.*` flag is on; the Last Day's
  sirens and the bunker's alarms otherwise play on the machine running the photos. A preview player is also enrolled in
  the Last Day, which keeps them inside its streets: `TimeCityPreview` calls `PrologueService.skip` before each jump.
  (The awakening preview's `-Psound` is the one exception that keeps the sound on.)
- **Preview gotcha.** Handing a power over with `setData` skips the normal power-change path, so the last power's
  drawn state stays. Hydrokinesis's water ring stayed round the waist in every later shot until
  the old finisher preview called `HydroService.powerChanged` (`ComboPreview.stage` does the same).

<!-- from Power Amplification's branch -->
## Previews that pass or fail honestly

A preview closes the game with `Runtime.halt`, which on Windows leaves a failing exit code, so every finished preview used
to end in BUILD FAILED and real failures looked the same as success. `tools/preview-result.gradle` fixes that for any
preview whose init script applies it (`apply from: rootProject.file('tools/preview-result.gradle')` inside
`afterEvaluate`; the amp and combo previews do):

- `PreviewQuiet.quit` writes `preview-result.txt` in the game directory before the halt (the log loses its last lines to
  the halt), and the Gradle check ignores the exit code and reads that file instead. No file means the game stopped
  early (a crash, or the window closed by hand); a line with FAIL in it, written with `PreviewQuiet.report`, fails the
  run and is printed.
- Report, don't throw: wrap each server step in a guard that reports the throw (`AmpPreview.guarded`), so one broken
  scene is named and the rest still run, and end with one result line (`AMP_PREVIEW_RESULT PASS: 34 scenes, 76/76
  photos`).
- The configuration cache is on (`gradle.properties`), so a run task can't be given a custom output stream to read the
  game's output; files and providers read at execution time are fine.
- Start the first scene a few seconds after the Last Day's black hold lifts, or its photos come out dark.

**Every preview script applies it now (November 2026).** A review found only seven previews could fail; the rest (Pyro
and Electro among them) passed whatever happened. All 103 scripts apply `preview-result.gradle`, and
`PreviewQuiet.quit` audits every run before writing the result:

- a **crash report** written during the run (`crash-reports/`, newer than the run) is a FAIL, so a driver step that
  threw on the integrated server fails honestly even if the driver later reaches `quit`;
- **no photographs** written during the run is a FAIL;
- **blank photographs** (sampled on a grid, every pixel within a few steps of the same brightness: the dark, the void,
  an unloaded sky) are listed, and more than a third of the run's photos blank is a FAIL (one deliberate blackout
  shot passes).

Write checks with `PreviewQuiet.check(prefix, ok, what)` and guard scene steps with `PreviewQuiet.guard(scene, step)`;
**a check printed with `System.out` never fails the run** (the kit previews' `*_KIT_FAIL` lines did exactly that until
they were routed through `report`). A script that compiles only its driver (`java.include(...)`) must also include
`uitest/PreviewQuiet.java`, or it does not compile.

**The integrated server runs behind the client's script.** A driver counts client ticks, but the preview's server
can fall several ticks behind them (heavy scenes, world loading), so a shot taken "eight ticks after the jump" caught
the Glacier Ride leap still on the ground, and a climb held for fifteen client ticks rose a single block. Take shots of
moving things when the client sees the event (`CryoPreview.rideShots`: the frame the pillager's `hurtTime` starts,
`CryoRideClient.leapAge`, the first frame the rider is 0.8 blocks off the field), with a give-up limit that fails
loudly, and keep numeric checks loose enough for a slow server (rise at least half a block, not three). A held power
must be held in the driver too (key down, then key up for the release), or the preview tests a tap the player never
makes.

## Filming the trailer

A trailer ([storyboard](../trailer/storyboard.md)) is filmed in the game and cut in Blender, never generated. **How
to add and cut a shot is the trailer skill** ([SKILL.md](../../.claude/skills/minecraft-trailer/SKILL.md)); this section
keeps why it works the way it does. In short:

1. **Film:** `./gradlew runClient --init-script tools/trailer-preview.init.gradle -Pshots=<names>` (driver
   `trailer/TrailerPreview`, catalog `trailer/Shots`, flag `heroes.preview.trailer`). Frames land in
   `build/trailer-preview/film/<shot>/` with a `shot.txt` (frame count, captures, markers); one still a second goes to
   `screenshots/` for the audit. `tools/trailer/contact.py` tiles chosen raw frames of many shots into one sheet.
2. **Cut:** `"C:/Program Files/Blender Foundation/Blender 5.0/blender.exe" -b --factory-startup -P tools/trailer/cut.py
   -- tools/trailer/teaser.json` grades the frames, lays out cards, shots and the title from the edit file, writes
   the cue sheet, generates the score (`tools/trailer/score.py`) and renders the MP4.
3. **Look at it:** `tools/trailer/stills.py` saves chosen frames of the MP4 as half-size PNGs. Look at the card, the
   shot and the title, not only the graded frames.

What it paid to learn:

- **A long take: put both threads on the film's clock.** Everything in the game reads `Util.timeSource`, the server's tick loop
  too. `uitest/FilmRoll` sets it to a clock of its own and moves it on one frame when the picture is taken *and* the server
  has done every tick due by then. Three minutes at 30 a second came out with no tick skipped or repeated on a machine that
  draws four frames a second, with no tick rate to guess. Two things first: let the server off its backlog
  (`nextTickTimeNanos`), or it races through the opening, and hand `ClientArmPoseState.clock` the same time. And let the clock run on inside a server tick: it unloads land
  "while it has time", and with the clock stopped the film hung there for good. Any driver can
  film with it (`endgame/ArrivalFilm`, `endgame/EndingFilm`, and `town/FirstTownPreview`'s `girdersfilm`): `level`, `clock`, `roll`, `mark`, `frame`, `cut`.
  Every driver is loaded in every run, so call `frame` only in your own: two did, every picture was taken twice, and a film of 30 a second
  showed 15. Compare a few neighbouring frames (`cmp`) before you encode.
- **Film slowed, blend to 24 fps.** `FilmRecorder` captures every rendered frame while the game runs at 1.5 ticks a
  second, stamps it with `FilmCamera.now()` (client ticks plus the partial tick) and averages the captures inside each
  video frame's half-frame shutter, which gives motion blur and lets slow motion (a playback speed per shot tick) still
  blend several captures a frame. The recorder fails the run when more than a quarter of its frames only repeat the
  last one. The log prints `TRAILER_REPEAT` with the clock jump that caused each.
- **One tick rate for the whole shot.** Changing it mid-shot (to follow the playback speed) reached the client later
  than the server, and the two clocks drifted.
- **Write raw frames.** PNG encoding was slow enough that the writer pool fell behind and the render thread encoded
  frames itself, stalling, so the clock jumped and frames repeated (52 of 252). The recorder writes raw RGB
  (`00001.rgb`, top row first, size in `shot.txt`) and `cut.py` reads it with `np.fromfile`. That's 6 MB a frame, so
  a whole trailer is about 15 GB under `build/`.
- **Forgive the server's backlog before rolling.** After loading a new place the integrated server was 28 seconds behind
  its own tick schedule. At a slow rate vanilla makes that up in a burst (it forgives a backlog only past about 15
  seconds, and at most once a minute or so): 45 server ticks in the first 10 client ones, husks racing. The driver sets
  `MinecraftServer.nextTickTimeNanos` to now by reflection (`TrailerPreview.resync`, this driver only), then rolls once
  the server ticks one for one with the client and is under a second behind (`TRAILER_STEADY`). `TRAILER_CLOCK` lines
  log both clocks and the backlog.
- **A shot's moves run on the server's ticks** (`TrailerPreview.serverTick`, counted from the roll). With the clocks in
  lockstep every marker lands on its planned frame. Markers, shakes and widenings go back to the client through a
  queue. Every strike and dodge is a `PreviewQuiet.check`, so a refused one (`PyroCombat.strike` returning 0 for too
  soon, -1 for can't fight) fails the run.
- **Follow the subject, two speeds.** A camera circling a fixed point lost the fighter after a jet step and a flip.
  `FilmCamera.play(move, target, rate, near)` carries the move with the fighter: the aim keeps up quickly, vertically
  too (a lagging aim lost the flip off the top of the frame), the camera body trails (an operator panning before they
  walk) and never comes within `near` blocks. A fighter faces their foes, so to see a face the arc must end on the
  foes' side. The camera keeps 0.9 blocks over the ground under it and rises until it can see the subject's feet (a
  follow drifted down a terrace and filmed the fighter's legs hidden behind its edge). `FilmCamera.widen` opens the
  view for a big move: at 38 degrees only about 1.8 blocks of height fit inside the letterbox.
- **Every clock is the film clock.** The camera move and the recorder's shutter count client ticks, so slow motion slows
  the camera like a high-speed camera. The mod's art runs on game time, so it slows too; only sounds use real time (and
  previews are silent).
- **A moving camera is `TempestCamera.fix` every frame** (`FilmCamera`, from `RenderFrameEvent.Pre`), with the field of
  view and roll set through `ViewportEvent`. No shipped code changes.
- **Scout real land; a flat world is no trailer.** `Scout` asks the world generator for heights and biomes
  (`getBaseHeight`, `getNoiseBiome`) without generating chunks, **in parallel and off the server thread** (each height
  is a whole noise column, a millisecond or more; a serial scan of 22,000 places outlived its two-minute limit). The
  first scan only covered 1,200 blocks of a mostly-sea seed, found nothing, and filmed the fighter underwater, where
  `PyroCombat.canFight` refuses every strike (`-1`). The driver now fails a stage in water. It clears trees off the
  stage, thins the grass on the fighting floor with a ragged edge (`Scout.thinGrass`), and keeps the scout's pick per
  seed in `build/trailer-preview/scout-<seed>.txt` so a retake skips the 45-second scan (delete it to scout again).
- **Reuse a preview's staging, not its camera.** The signature shots (`trailer/SignatureShot`) keep
  `SignaturesPreview`'s places, foes and beats unchanged in the shot frame (`Stage.at`: the fighter facing +Z, turned
  to face the sunset). Its cameras are wide stills at a field of view of 80, so a moving arc at 50 to 58 needs its own
  spot: the Ballista's side view lost the fighter, and Mountain Armor's foes stood between the camera and the fighter
  and filled half the frame. Over the shoulder down the line of action, and foes on the far side of the camera's line,
  fixed both. Look at a contact sheet of every shot before cutting.
- **Every shot starts clean** (`TrailerPreview.reset`): `Stage.clear` (actors, projectiles, drops), `Signatures.forget`
  and the other powers' `forget`, cooldowns, effects and fire cleared, the power granted with
  `HydroService.powerChanged` (or the last power's drawing stays), any running Ultimate stopped, and the shot's time of
  day. Eight shots filmed in one eleven-minute run, eleven in twenty-five minutes, all in lockstep.
- **Let an Ultimate direct.** The seven powers without a signature are filmed by their Offense Ultimate
  (`trailer/UltimateShot`), and an Ultimate already flies a keyed camera made for it (`client/UltimateCamera`), which
  gave better frames than any arc would: the shot plays no move of its own (`TempestCamera.fix` would win over it). The
  Ultimate's letterbox bars are a tenth of the screen and the grade's are 12.8%, so they never show, nor does a label
  drawn in the top corner (Hour Hand's "PRESENT"). A shot at dusk needs `"look": {"exposure": 1.1 to 1.2}` in the edit.
- **Story shots stage their own places at normal speed** (`trailer/StoryShots`, one class per place, each staged as
  that place's preview stages it). `Shot.stage` goes there, `ready` says when it is built or open, `settle` is the
  least wait, `leave` cleans up after the cut, and `impossible` skips a shot whose place cannot exist. The runner stages
  at 20 ticks a second (Odessa's ruins build and the Last Day runs by the tick; at 1.5 they would take minutes) and
  slows only once the place is ready and drawn. Their cameras are fixed `dolly` moves with no follow, because the
  ground lift reads the surface heightmap and inside the bunker or Level 5 threw the camera through the ceiling.
- **What each place needed** (every one cost a take):
  - *The trailer world needs structures on* (`WorldOptions(seed, true, false)`): with them off there was no village to
    find. The village is `findNearestMapStructure(StructureTags.VILLAGE, ...)` plus a search for its bell, kept per
    seed in `village-<seed>.txt`.
  - *The bunker's power comes back only when the waking player leaves their pod*, which a trailer's player never does:
    `BunkerPower.start`, and about eight seconds for the wave of lights. On emergency power the hall filmed black.
  - *A convoy reads only once it has marched* (about ten seconds after `Convoy.start`). Filmed at once it was one
    agent among houses.
  - *The End films in Creative*, as its preview does: the Unmaking killed a survival fighter, and the death screen
    (a screen, which `hideGui` does not hide) covered the next shot. The Unmaking is the last phase's finale: cast in
    phase one it barely showed (`TrailerEnd.finale`). The encounter's parts are package-private, so the helper lives
    in `src/uitest/.../endgame/TrailerEnd`, as `EndgamePreview` does.
  - *The Last Day* is `PrologueService.join`, then `skipTo(server, "evening" | "light", 0)` and readiness gated on
    `PrologueService.age()` (the clash is at `LastDayFight.CLASH`, 574 ticks into the light). Anything filmed
    elsewhere afterwards first leaves it with `skip` and `CryoChamberService.release`.
  - *An awakening* needs what the awakening preview has: Normal difficulty, no Resistance, a hurt fighter and the
    creeper close, or the blast is not a danger and nothing wakes. Once its release has played, the stand-in is made
    invulnerable until the next scene heals it (an idle player was beaten to death by the husks a Quake left standing,
    and a death now fails the run), and every photograph clears chat and toasts first, or the story lines cover half
    the frame; a shot with any screen open fails (Telepathy's surge once left its menu over every later scene). The
    ally's wolf sits: a tamed wolf 14 blocks from its owner teleports to them at once, and every ally scene once
    had the wolf beside the owner and its attackers off the frame. Moments after the view has come home (a shell's
    burst, a shield's) are shot from beside the ally with `TempestCamera.fix`, then the view is put back.
  - *No bare TaCZ rounds:* a bullet made without a gun has no start point, and `EntityKineticBullet.getDamage` crashed
    the server when one hit after Freeze ended. *Mob griefing is off* in the trailer world, so fireballs, creepers
    and the Wither leave the next shot's ground alone.
- **Husks that walk in but never hit:** AI on (so knockback works), every goal removed, `setAggressive(true)` for raised
  arms, steered each tick with `getNavigation().moveTo`. An invulnerable player is never targeted
  (`Player.canBeSeenAsEnemy`), and a hit would flash the hero red, so the hero only has Resistance.
- **The fighter turns like a mouse would:** the client sets the local player's yaw a little each tick
  (`TrailerPreview.aim`), so the body turns smoothly; a server teleport snaps it.
- **Blender 5.0.1 crashes when a script adds a strip modifier** (`StripModifiers.new` →
  `relations_invalidate_cache`), so the grade (split tone, S-curve, glow, soft shoulder, vignette that spares light
  sources, grain, 2.39:1 bars) is numpy in `cut.py`. The 5.0 API is `sequence_editor.strips` (not `sequences`),
  `new_effect(..., length=)` and `image_settings.media_type = "VIDEO"`. Only 5.0 is installed (the 4.2 folder has
  no executable).

## Photographing skills (`tools/skill-anim-preview.init.gradle`)

`uitest/SkillAnimationsPreview` casts every Electrokinesis and Superspeed skill in a flat world and saves front, back
and first-person shots to `build/skill-anim-preview/screenshots/`. Lessons from writing it:

- **Play in survival.** A creative player's hits ignore a mob's invulnerability, so the targets die after a cast or two.
- **Report, don't throw.** An `AssertionError` inside a server task crashes the integrated server and ends the run.
- **Shoot two or three ticks after the cast,** not one: the pose and the piece haven't reached the client yet.
- **Log the pose the client applies** (`ClientArmPoseState.get` in `BodyMotion.after`) when a pose looks wrong: that
  is how a generic pose replacing a move's own gesture was found (it happened again to radiation:
  [powers/radiation.md](powers/radiation.md)).

## Body motion as strips (`tools/motion-preview.init.gradle`)

`uitest/MotionPreview` photographs a gesture at exact ages and joins the photographs into one strip per move: the top
row from the side, the bottom row from three-quarters in front. Strips go in `build/motion-preview/screenshots/`, or in
`screenshots/<label>/` with `-Plabel=`. It never waits for a live move: it steps its own clock a quarter of a tick a frame
(`ClientArmPoseState.clock`), so the same age is the same picture in every run. Every run also prints `MOTION` lines:

- **How far the hands and feet jump** as each of the gestures starts and ends, with blending and without it. Without
  it is the pass with an age of 0, vanilla's first-person hand, which never blends.
- **`vanilla`:** with no gesture, every part is exactly where vanilla puts it, even just after a strongly bent gesture.
- **`copies`:** afterimages posed from the same player never change its blending, and a bent pose never leaks from one
  to the next.
- **First-person hands:** once blended in, they are exactly where `FirstPersonArmGeometry` puts them.
- **`rig`** (`-Pset=rig`): the anchors follow the drawn shoulders, and planted feet stay on the ground. The crosses on
  the photographs are red at the main shoulder, blue at the other and yellow at the main hand.

Lessons:

- **Check that a measurement can fail.** The first one compared the frames on either side of a gesture's start and said
  0.01 px. A blend starts with all of the difference, so it would have said that however fast the next frame moved. It
  now takes the biggest move on any frame, and the unblended numbers are checked against the old code's.
- **Say what was measured.** "Anchors 0.0000 from the shoulder" really meant that they *followed* it; they were up to
  0.19 blocks from it all along. The report now gives both.
- **A flyer's real speed is how far the client moves each tick, logged tick by tick.** A three-tick average in
  `PyroPreview` said the afterburner flew 90% of its speed when it flew 99.7%: the thrust was still easing up, and the
  screenshot just before stalled the client, which then caught up on ticks with no new motion from the server (each
  one 0.91 of the last, vanilla's own friction). Log every tick's distance (`PYRO_CLIENT_REAL_SPEED ... each tick:`)
  and judge the settled peak; the server's `getDeltaMovement()` only says what was asked.
- **Start the clock only once photographs can be taken,** or every age is missed and the run never ends.
- **Dress the player on the client alone,** then wait 30 ticks: crouching and a new item in the hand need real ticks. A
  signed-out player has no cape, so `PlayerInfo.skinLookup` is swapped by reflection for a skin that has one.
- **Use the texture made for the arms you ask for.** Every default skin comes slim and wide; the preview once put the
  slim texture on wide arms, which left a blank column down each arm: holes in first-person fists, and black stripes
  when drawn solid. It now swaps `/slim/` and `/wide/` in the texture's path. Real players never have the mismatch.
- **Helpers, so a power's rework needs no scripts of its own:** `sh tools/motion-strips.sh LABEL PREFIX...` shoots a
  power's gestures standing and in first person in one call (`py -3 tools/pose-audit.py --strip-list <power>` lists
  everything a power shows, borrowed poses and awakening included); `sh tools/motion-befores.sh` shoots every
  unfinished power's "before" strips in one background run; `sh tools/motion-lint.sh [POWER]` checks every gesture
  with numbers and no photographs (`-Pset=lint`: `uitest/MotionLint` writes hands, shoulders, torso and first-person
  screen coverage at every quarter tick to `lint/all.csv`, and `tools/motion-lint.py` holds the rules, with meant
  shapes in `tools/motion-lint-expected.txt`; a numbers-only run calls `PreviewQuiet.numbersOnly()` so the audit does
  not fail it for taking no photographs); `tools\motion-sheets.ps1 -Label LABEL` lays the strips four to a sheet at
  half size under their names (`-Scale 1 -Only a,b` for full size), so a whole power is a few pictures; `java tools/strip-frames.java STRIP OUT
  11 2 4 6` cuts frames out of a strip at full size; `py -3 tools/first-person-aim.py` says where a first-person arm
  lands on screen; `py -3 tools/motion-page.py SPEC.json OUT` builds the old-and-new page and its `files` map for
  publishing (`before_names` maps a renamed move to the name it was photographed under); `tools/patchkit.py` makes a
  rework's edits across many files all or nothing; and `py -3 tools/pose-audit.py --done <power>` says whether a power
  is finished. The animation skill's "How a power gets its body" uses them in order.
- **`-Ptrace=GESTURE`** prints every frame's jump as a gesture starts and ends, with the limb that moved. Read the
  "bigger with blending" line as (unblended start > blended start, unblended end > blended end) before chasing it.
- **Keep the window's shape in first-person cells.** They were squashed to 400 by 232 from a 1100 by 800 window, which
  flattened every arm's angle; they are 400 by 290 now.
- **Vanilla's first-person hand rises on real ticks,** which a stepped clock outruns: call `itemInHandRenderer.tick()` once
  for each tick of the clock (it also gets its normal ticks, so its speed in the strip is only roughly right).

## A film's shots without the game (`tools/cut-stills.py`)

`py -3 tools/cut-stills.py` draws Sylar's last cut, from the burst to his kneeling, in about three seconds: the bodies
bent by the mod's own code (`LastCutMotion`, `CutPoses`, `BodyMotion`), at the places of `LastCutGeometry`, through the
film's own lens (`client/hole/BurstLens`), on a checked floor. `--friends 0` to `6`, `--cast NONE|PETER|CLAIRE|BOTH`,
`--other-side` (the lens on the other side: always look at both), `--at 186,212` for single ticks, and `--pose END_RISE
--at 0,8,16` for one gesture from the side. `--grip` draws the hands on the sword in him from four sides and prints how
many pixels the fists are off it. `--actor SEIZE --at 0,4,8` draws a story actor's pose (`ActorMotion`) from two sides, and
`--actor HIM` or `HIM_ALONE` Sylar's own frames (`RuptureMotion`, with Peter there or not) on the victory's clock, `HIM_DOWN` on the parting's
(`PartingGeometry`; `--parting` puts whoever came back into the shots, whose times `--at` then counts with it in); for the
cut's clock use a big negative, with an equals sign (`--at=-810` is 190). The picture is `build/cut-stills/stills.png`.

- It finds hidden faces, backs of heads, bodies through each other and people standing in the shot, which is most of what
  a first photograph shows wrong. It has no effects, skins, held items, ground or gesture blending: photograph those.
- It works because the shots are **places in, a lens out, nothing of the running game in between** (`BurstLens.shot(stage,
  body, t)`). Write a new film's shots that way and `tools/cut-stills/CutStills.java` can be pointed at it: only `frame`
  knows this scene.

## Every preview script

All are `tools/<script>`, run with `./gradlew runClient --init-script tools/<script>`. Options are `-P` properties.

| Script | What it photographs | Options |
| --- | --- | --- |
| `shaders.init.gradle` | given after any preview's script: the same preview under Iris, Sodium and a shader pack, into `build/<preview>-shaders` for before-and-after pairs, ticking 4 times a second so slow frames still land on their ticks ([shaders.md](shaders.md)) | `-PshaderPack=<zip or folder>` (never committed), `-PshadersOff`, `-PshaderTickRate=<n>` |
| `mods.init.gradle` | given after any preview's script (`--with mods "-Pmods=<jars or folders of jars, ; between them>"`): the same preview beside other mods, into `build/<preview>-mods` |
| `motion-preview.init.gradle` | any gesture as a strip of frames ("Body motion as strips" above) | `-Pgestures=A,B`, `-Pset=moves,rig,first`, `-Plabel=before` |
| **Powers** | | |
| `amp-preview.init.gradle` | Power Amplification: Supercharge, Overcharges, the tree, the HUD ring | `-Ponly=boost` (the twenty boosted powers) |
| `awakening-preview.init.gradle` | every power's awakening and every danger, live; with `-Pphotos`, every awakening photographed on its own beats (charge, release, then each power's moments: rocks, shell, crater, breach, wave, chain, an empath's copy), checking the view is outside the owner. Heavyweight, Shade, Overgrowth, Entropy and Mirage are strips, a frame every four ticks: a fight, an archer, a creeper, a pet in danger, a ravager (Heavyweight) and the dawn with nobody there | `-Ponly=cryokinesis,quake`, `-Pdanger=fight,dawn`, `-Pevery=2`, `-Ptag=<name>`, `-Psound`, `-Pphotos` |
| `cryo-preview.init.gradle`, `cryo-skills-preview.init.gradle` | Cryokinesis ice, skating, the six skills; the reworked Glacier Ride from the side (push-off, tuck, gauge, a ram, the leap and its landing, the launch: `cryo-21` to `cryo-29`) | `-PcryoFrom=1185` skips to the Glacier Ride scenes (about a minute) |
| `terrain-frost-preview.init.gradle` | Ice Blast freezing stone, obsidian, water and lava | |
| `earth-preview.init.gradle` | Geokinesis's earthbending: Earth Stamp's warning, jolt and slabs (`00` to `00c`) and the body after it, every key, Tiger and Crane, the tree, the classes, Rock Clap, first person, the Root ring | |
| `lightning-preview.init.gradle` | Electrokinesis's lightning style. Its moves are in `new-powers-preview.init.gradle -Ppower=electrokinesis` (below "Running one") | |
| `skill-anim-preview.init.gradle` | Electrokinesis and Superspeed skills | |
| `flight-preview.init.gradle`, `rework-preview.init.gradle` | Flight maneuvers; Tempest, a standing tornado, Matter Assembly | |
| `flight-speed-preview.init.gradle` | Flight at speed from the side: the barrier breaking (`boom-1` to `boom-10`), the top cruise with its contrails and vapor cone, the wheel spammed at the top, a banked turn, first-person wind lines, a Skyburst release, a slow cruise under the barrier and dusk | `FLIGHT_SPEED_PREVIEW ... PASS/FAIL`: one boom through the scroll spam and the Skyburst, the top cruise really flown faster than 2.7 (the old top flew 2.2), none at the slow cruise; `speed` lines log the real speed, step and how far ahead the world has loaded |
| `flight-strike-preview.init.gradle` | Flight's cruise strikes past husks rooted in place (movement speed 0, so each shot shows who was in reach) from fixed side cameras (`uitest/FlightStrikePreview`): the collar of a boom to come and the shockwave throwing husks aside, a ram through a line of them, a steep dive's mark on the ground and its strike, and a hard low turn's wingtip vortices drawing husks in | `FLIGHT_STRIKE_PREVIEW ... PASS/FAIL`: one boom, the collar before it, husks staggered and unhurt; at least two of three rammed and no vortex on the straight; the dive ends the flight and hurts the ring of husks but not the far one; two or three vortices standing, a husk drawn in |
| `flight-carry-preview.init.gradle` | Villagers and pigs carried through hover, acceleration, horizontal cruise, turns, first person, Skyburst and braking | Checks horizontal cruise and retained carry links; 16 photographs |
| `hydro-preview.init.gradle` | Hydrokinesis: kit, waterbending, tree, classes, a carried water bucket poured into the reservoir when a move runs short (`71` to `75`, side and first person), a water bottle poured (`76`), and the waist water at 100, 40 and 8 (`77` to `79`, fading as it empties) | The pour logs `HYDRO_PREVIEW pour PASS` when the move drew at full strength and the bucket in hand is left empty, and `bottle PASS` when a bottle gave 15 and was left a glass bottle |
| `invisibility-preview.init.gradle` | Fade and the force fields, the diagonal Force Bridge as stairs and level, each from both sides (`force-19-*`), a Lens Shield worn by blows and shattered (`force-20-*`), a shelter taking TNT, worn by more and shattered (`force-21-*`) | `FORCE_GUARD ... PASS` lines: the lens worn and shattered, the shelter taking TNT whole, worn and shattered |
| `mimicry-preview.init.gradle` | attunement, touch, switching, the memory wheel, then each of the empath's own skills from the side (Borrowed Strike also in first person) | prints `MIMIC_SKILL PASS/FAIL` |
| `mimicry-sets-preview.init.gradle` | an empath's copied sets (`MimicSets`): the Build page arrows, a copied Pyrokinesis at Set Level 1 and 15 on the Build and Loadout pages, the wheel's Level 10 pick and Level 15 recall | prints `SETS PASS/FAIL` |
| `pyro-preview.init.gradle`, `firebending-preview.init.gradle` | Pyrokinesis and Flame Flight; every firebending move; the pixel-flame particles (`pyro-24`) | `PYRO_CLIENT_REAL_SPEED`: the afterburner's real top, from the client's distance each tick, at least 95% of what the jets ask; `PYRO_CLIENT_PIXEL_FLAMES`: Pyro's particle effects spit `PyroFlameParticle`s |
| `quake-preview.init.gradle`, `quake-kit-preview.init.gradle` | Quake effects; every move, follow-up, skill and style | |
| `radiation-preview.init.gradle`, `radiation-tree-preview.init.gradle`, `radiation-intro-preview.init.gradle` | radiation effects, the tree, the first awakening | |
| `regeneration-preview.init.gradle`, `regen-kit-preview.init.gradle` | Regeneration effects; every move, skill and style | |
| `shapeshift-preview.init.gradle` | every Shapeshifting phase | |
| `morph-variants-preview.init.gradle` | Shapeshifting keeps a creature's coat: a chestnut wolf and a calico cat beside their copies, then sitting on Sneak, and a ground-level shot of the sitting wolf (checks the form's look, the stand-in's coat and the sit) | |
| `block-morph-preview.init.gradle` | Shapeshifting's block forms: studying a block, walking as one, settling into a wall's gap, a field and a log pile, waking, first person, the wheel (checks it settles and snaps) | |
| `sonic-preview.init.gradle`, `sonic-kit-preview.init.gradle` | Sonic effects; every move, skill and style | |
| `speed-preview.init.gradle`, `speedrun-preview.init.gradle`, `windarms-preview.init.gradle`, `afterimage-preview.init.gradle` | Superspeed effects; Cyclone, tornado, stop, Overrun; Wind Arms; afterimages | `-Pstop` (speedrun) |
| `speed-stairs-preview.init.gradle` | A speedster sprinting up stairs and full-block steps at four paces, every tick logged on both sides (`STAIRS_C`, `STAIRS_S`), checked to reach the top without sinking or dropping a step, photographed from the side | |
| `speed-water-preview.init.gradle` | A Level 3 speedster on water for real (`uitest/SpeedWaterPreview`, Trello #214): run onto a pool, a skid dodge left with only A held (checked to stay on the surface), then nothing held (checked to sink); and from the pool's bottom, swimming up with Forward, Sprint and Jump (checked to climb out within 2 s, stay up and run on). Every tick logged on both sides (`WATER_C`, `WATER_S`); photographed from the side (`water-dodge-a/b`, `water-climb-a/b`). Then fifteen dodges, left, right and back, at every phase of the client's tick, none of which may fall in (`WATER_SKID`, `skid-left/right/back`; `-Ppart=skids` runs only these, `-Ppart=wakes` only the wakes). Then the wake a run leaves, in the velocity suit: the lowest pace and the top one from the side, the runner's own view, behind, ahead (after a hop), a hard turn, first person, and stopping dead (`wake-1` to `wake-8`); checked for size by pace, no cuts, footfalls, and a crown on running in and on landing (`WATER_WAKE`) | |
| `speed-wallrun-preview.init.gradle` | A speedster running up walls for real (`uitest/SpeedWallRunPreview`): over a six-block wall (side, behind, first person), backflipping off a wall too tall to top (three-quarter and side), and a run too slow to climb; every tick logged on both sides (`WALLRUN_C`, `WALLRUN_S`), checked that the climb starts (or doesn't), tops the wall or kicks off it, and the server agrees and never pulls the body back; photographed on the climb's own moments (`wallrun-<run>-a-climb`, `-b-over`/`-b-kick`, `-c-landed`/`-c-round`) | |
| `cyclone-camera-preview.init.gradle` | The pulled-back view for a Cyclone ring at settings 1, 3 and 6 (and side views of the fastest laps, a skid and the slowest), the boom ring of a speed-up, the tornado's wider view, coming home to first person; then a Tempest's laps forming its funnel (the plan lighting ring by ring), forming, its finale, and a second Tempest breaking up against a wall; last, a vacuum held round a pillager and a husk from the side, close, their breath torn into the eye as they choke (`20-` to `23-vacuum-*`). Reports FAIL if the view is not pulled back for a plain ring, a funnel forms in under 50 ticks of laps, the view does not come home, or the vacuum doesn't choke both (as drowning). End a speedster's anchored tornado (`SpeedService.forget`) before switching the same player to Flight: one client view per entity, so a Tempest would inherit the tornado's risen state | 32 shots in `build/cyclone-camera-preview/screenshots/` |
| `telepathy-preview.init.gradle`, `telepathy-kit-preview.init.gradle` | Telepathy effects; every pose and piece. The first also drives Puppet live: windup, the glide in, the HUD, a walk checked for no server corrections and no frame jumps, a strike, the views behind and in front, the glide home, and a creeper swelling only while Attack is held | |
| `time-preview.init.gradle`, `time-intro-preview.init.gradle` | fields, rewinds and what they hold; the awakening. Space-Time's own moves are in `new-powers-preview` (`-Ppower=time_manipulation`) | |
| `way-back-preview.init.gradle` | the way back (time travel): (`-PwayBackOnly=second` photographs only the Stolen Second, `-PwayBackOnly=sword` only Sylar's sword, his guard and the butterfly effect: 42 shots in under two minutes; `-PwayBackOnly=throw` only him throwing Claire through two buildings) Freeze with Hiro's sword, the warning seam and one ally crouching to stay, the fold, Odessa held still from the corner where the party lands, the party behind them and the breach up the cross street, powers resting, the party walking up to the breach, the frozen moment (the earlier visit appearing, walking up, reaching for the sword, the touch, the stab, held after it), the hold (the owner kneeling, from the side; the dust held, the grip slipping, the dust nearer after five slips), Sylar's second fight with him paused and each move cast from the console (`/heroesevolved wayback sylar pause` and `cast`): Sylar turned with Peter in the road, Hiro's Blade's wedge, Icefall's rings at each fighter, the hanging wreckage, Torn from the Air and the debris shell, black smoke taking the fight down the avenue, the avenue from south of him with the breach and the blast up it, the Reach for the holder from beside them and cut, the Second Hand from behind the holder, the Light at Primatech from up the avenue, and a friend on one knee being lifted, a friend set alight in the held dust, the breach turning the owner back, the hall seen through the breach from the street, touching your past self, the hold home, the console row, the Vibe vision of the trip (its figures before Sylar, from the side and over his shoulder), and a second trip whose hold is lost (time running and the dust over the breach, then from inside it, home with the loss line), and a third trip that pins Sylar: the butterfly effect, then his theft of Claire (the film's own
| `way-back-dig-preview.init.gradle` | digging in the way back with a real client: a block broken by hand before the stab and in Sylar's fight (the server's block each time), and the first break's debris from the side as it bursts, hanging at 20 ticks and still hanging at 80, with a count that every chip still hangs, unmoved | |
four shots, letterboxed: `28a` at the breach, `28b` in the hall, `28c` his hand, `28d` Noah holding nobody), then Peter
in the road and his talk. Checks each step and fails a step that waits over 40 s, naming where everyone is. The fight's cameras stand on the party's side of Sylar (`clearView` takes the first spot with a clear line): cameras set on his far side stood in walls or the held dust. The fake friends are set on the ground (nothing ticks them), or the rig plants no kneel on their feet, and they are moved with `moveTo` (their `teleportTo` is dropped by the fake network handler). Since Sylar presses on the holder from the south, the holder's back is to the breach and the held dust: a camera "behind the holder" went black, so the reach and the Second Hand are shot from beside or above them. A fake friend set alight shows no flames (the flag that draws them is set by the body's own tick): `setSharedFlagOnFire` by hand | |
| `slowtime-preview.init.gradle`, `veil-preview.init.gradle` | bent time (and Perception held past its old six seconds, its action-bar line unlimited and paid, `15-`/`16-perception-*`); the veil as another player sees it, the note while time holds you (stopped, slowed, gone) and the caster's knock unheard while stopped | `-PtimeSpeeds` (Trello #271 only): H at Level 15 starts Slowest, the real wheel (`MouseHandler.onScroll` by reflection, so `ClientTimeSpeed` sees what a player's would) moves to Slower and Slow and back with the hotbar left alone, Shift + H freezes with the touching villager, the wheel turns the hotbar again once time runs, and Trade Places swaps a husk 12 blocks off (`s1`..`s4`, `t1`..`t4`; `TIME_SPEEDS PASS/FAIL`). It clears the chat and toasts every tick, which otherwise cover the action bar |
| `slowbalance-preview.init.gradle` | slowed time holding everything at one rate: a guest's clock building, from the side and close, a caught FakePlayer's real TaCZ rounds crawling, the clock violet in Freeze and gone after, then this client's own player caught in a FakePlayer traveller's field, sprinting 140 ticks against a free 20 (client and server agree) | |
| `areafield-preview.init.gradle` | time fields kept to an area (`uitest/AreaFieldPreview`, flag `heroes.preview.areafield`, a normal world): Between Seconds from above with its edge over the land, the edge from inside and outside, a 24-block Freeze watched from outside then walked into, Perception's gold edge, a blast held in Freeze and another spreading in Between Seconds (each on fresh ground, seen from the north with a wall behind and two husks beside it, since zombies burn in daylight and read as struck; checks it is held, then going, the near husk struck and the far one not), and rain at a Freeze's edge on the nearest land where it rains (the stage is savanna, which has none), where two frames six ticks apart are compared to check rain inside hangs while rain outside falls (a stopped edge must not sway, or its wall beside the camera moves the inside band); it waits until the ring's land is loaded |
| `temporal-preview.init.gradle`, `temporal-interaction-preview.init.gradle` | shared Perception; frozen bullets and catches | `-Pmobtime` |
| `rewind-travel-preview.init.gradle`, `death-rewind-preview.init.gradle` | rewinding through two worlds; rewinding a death | |
| `vibe-preview.init.gradle`, `vibe-vision-preview.init.gradle` | every Vibe move and the view through a breach; visions and holograms; the Breach marker and the way back (Where You Fell) | `-Pbreaches`; `-Pkit[=blast,blastfp,breach,guard,prism,rift]` (a frame a tick of each named cast, from the side, `kit-<name>-NN.png`); `-Pclose` (vision preview: PASS or FAIL for each way a vision closes, that its blur goes too); `-Pwayback` (vision preview: only the marker and the way back); `-Pangles` (vision preview: only breaches straight up, slanted, under a ceiling and in a one-wide corridor); `-Pcramped` (vision preview: only a vision from a walled-in nook, its last line, a refused hold and the breach turning to the open side into a cave beside the friend); `-Pvillage` (vision preview: only a vision of a gift about to wake, in a real generated village; it waits out the bunker's wake-up, about two minutes) |
| `construct-preview.init.gradle`, `signature-preview.init.gradle` | particle constructs; signature abilities at night | `-PconstructWeaveOnly` |
| **Combat** | | |
| `cryoart-preview.init.gradle` | Cryokinesis in one palette: Ice Blast, the frost effects sampler, Prison and its shatter, Whiteout, a Sculpt wall, the skater's jab, Absolute Zero | prints `CRYO_ART PASS/FAIL` |
| `regenart-preview.init.gradle` | Regeneration in one palette: Regrowth's veins at three levels, Mending, Blood Gift and a Bond, Second Life, revive, a reckless punch and an ejected bullet, Last One Standing and its release | prints `REGEN_ART PASS/FAIL` |
| `absorption-preview.init.gradle` | Power Absorption from the side with real foes (`uitest/AbsorptionPreview`): the draw and the power arriving, Heart Grip, Unleash and Cast Off (each holding a power taken from a gifted pillager), Siphon, Stolen Breath, Nullify on a gifted foe, the Signature Heartstrings (strings out, a bead home, the second-press tear) and the Offense Ultimate Hollow Out, each shot at the ticks `AbsorbGeometry`, `AbsorbMotion` and `Heartstrings` name | `-Ponly=heartstrings,draw`; prints `ABSORB_PREVIEW PASS/FAIL` |
| `sigset-preview.init.gradle` | The twelve signatures run by `expansion/Signatures`, each staged with foes and shot from the side at its own class's ticks: Epicenter, Microburst, Puppeteer, Fission Star, Standing Wave, Lightning Round, Bastion, Mountain Armor, Chorus, Ballista, Leviathan, Overdrive (and their second presses) | prints `SIG_SET PASS/FAIL` |
| `telekinesis-preview.init.gradle` | Telekinesis, the far hand: Shove, Grip (held, swung, thrown), Bullet Catch (and first person), Disarm and fling, the Storm, Pin, Juggle and Spike, Skyfall, Levitate, Round Up, a swat, minimal | prints `KINETIC PASS/FAIL` |
| `fighting-preview.init.gradle` | every shared fighting style | `-Ponly=telekinesis,quake`, `-Pinput` (presses the real keys and prints `INPUT_RESULT`), `-Pheld=minecraft:torch` with `-Pinput` (fights the first `-Ponly` power with that item in hand: hidden while the fists are up, back after; third and first person) |
| `flight-water-preview.init.gradle` | Flight low over water: the slowest and top cruise (side, behind, ahead, above), the barrier's front on the water, too high for any, a hard turn, a hover, a dive in, a Skyburst, first person, dusk, then lava and sand; last an empath's copied Flight rolling on the real keys | `FLIGHT_WATER_PREVIEW ... PASS/FAIL`: faster is bigger, a Skyburst biggest, none from 13 blocks up, every wake unbroken, a crown on every dive, the empath's ring ready and all three rolls |
| `flight-roll-preview.init.gradle` | Flight's Barrel Roll on the real strafe keys: both directions, near misses, chat, the ground, a rebound key, its card in the tree, and its HUD ring ready, recharging and low | Prints `ROLL_INPUT` lines and fails on any wrong case |
| `item-looks-preview.init.gradle` | every item of ours in one grid; the six machines at rest and working, by day, from behind, at night and close; four things in the hand; both protective suits on stands (`uitest/ItemLooksPreview`). Everything is found by id, so it runs in a worktree of an older commit for a before and after | prints `ITEM_LOOKS PASS/FAIL` |
| `ultimate-preview.init.gradle` | every class Ultimate, staged with two foes and a tamed wolf, through its own camera and from the side; Between Heartbeats also from the side at the vibration, the split, an illusion struck and stepping aside, and the run home | `-Ponly=sunfall,phase_blur` or a power's id; prints `ULTIMATE PASS/FAIL` |
| `combo-preview.init.gradle` | two players: the glow, the window and every combo's beats, from the side | `-Ponly=comet` or `-Ponly=ice_age,stormgate` |
| `projectile-preview.init.gradle` | projectile ranges | |
| `weapons-preview.init.gradle`, `dampener-preview.init.gradle` | the TaCZ guns and EMP grenade; the Ability Dampener and Nullifier, ending with a Nullifier round cooling a villager in a meltdown (`dampener-13` to `15`; it checks he cooled) | |
| `necklace-preview.init.gradle` | the Haitian's necklace worn on the chest (bare and over a chestplate), held, and the top-left keys greyed while it quiets the wearer, then live again (Trello #274; it checks both) | |
| `freighter-preview.init.gradle` | The *Halcyon Drift* where she really lies in the new world (`dungeon/FreighterPreview`): outside by day and night, every room, each Endborn and what it does, the hold turning over (from outside, in first person, over the shoulder), the steam, every move of the Navigator, her coils, bar and end, the Ship's Compass, and her again inland, sunk in the ground ([dungeons.md](dungeons.md)) | `"-Pscenes=(hold\|nav)"` of outside, rooms, endborn, hold, engine, nav, compass, inland, landfalls (the chart room, its wall close to and every page of its book, with made-up people: `landfalls/LandfallStage`); `-Pgame=<folder>` runs two side by side, each in its own `build/<folder>/` |
| `relics-preview.init.gradle` | The relics (`uitest/RelicsPreview`; `-Ponly=held,worn,close,mark,hud,night,lens,needle,apart`): in the hand, on the ground, in the pack, worn front, side and back, walking and over armour; the mark on the sword, the hilt and the necklace; the key's ring, tip and tooltips; and each one's move, near, far and through your own eyes |
| `sword-preview.init.gradle` | Hiro's sword (`uitest/HiroSwordPreview`): hanging from the hand, seen from the side; thrust on a straight arm (an `ArmPose` shown with `ArmPosePayload.show`), from both sides; from the front; first person with the hotbar; the open inventory; dropped on the ground; in an item frame straight on and from an angle; close in the hand. Checks the model baked with its quads on our own texture (`SWORD PASS/FAIL`) | An item frame on a dark wall, photographed from 1.35 blocks, is the cleanest look at an item model |
| `katana-preview.init.gradle` | Hiro's sword worn, drawn, swung and sheathed (`uitest/KatanaPreview`): the sheath over a shirt, a chestplate, an elytra and the radiation coat, and left-handed; every move stepped through exact ages from two sides and in first person, the cuts chained; then played with the attack and number keys (`-Ponly=worn,third,first,live`). Checks which move each click gives, that the server passes them on, and that the blow still lands (`KATANA PASS/FAIL`) | `py -3 tools/katana-sheet.py` lays each camera's strips on one sheet, a row a move. `motion-preview` can't photograph these: it holds no sword |
| `ore-preview.init.gradle` | Helixite and lead ores, stone and deepslate, set in a superflat wall among vanilla iron, coal and diamond ores (`uitest/OrePreview`): face on, at an angle, close, at night, and held with the hotbar showing | prints `ORE_PREVIEW_RESULT PASS/FAIL` |
| `frozen-effects-preview.init.gradle` | A jolt and a frost blast cast by someone else, hanging in the air when time stops and going on when it runs; a jolt crawling in slowed time; an area stop holding a jolt inside it but not one outside (Trello #292) | Compares each piece's own clock at the stop and 1.5 s later, against the field's rate in slowed time, and inside against outside; five photographs from the side |
| `freeze-gun-preview.init.gradle` | The Freeze Gun model and continuous blast: first person, side/front, freeze, release, terrain, night, Minimal particles and JEI workbench recipe | Holds TaCZ's real trigger in survival; checks charge use and release; eleven photographs |
| **Bosses, mobs and events** | | |
| `sylar-preview.init.gradle` | Sylar's Collection: the ticket, the hall, every telegraph assembling and landing, each phase, the backfire, Appraisal, the light, Claire's case, his death | |
| `sylar-unbound-preview.init.gradle` | What holds Sylar and what doesn't, in the duel with a second player: shut in a glass cage, the brass round him coming apart, him beside the other player; the ring and the throw; stopped time cracking off him and him walking in it; a Super stopping him; and stepping out seen in first person | Driver `uitest/SylarUnboundPreview`. The cage shots wait for him to step out by himself (`Unbound.outs`), so it also proves he does. Photos in `build/sylar-unbound-preview/screenshots/` |
| `sylar-stalk-preview.init.gradle` | Sylar the stalker: every kind of sighting (watcher, animal, calling card, whispers, a friend's face, the haunting, stopped time, the flyover, the held creeper) and the duel (talk, ring, a telegraphed move, phase two's copies, a knockdown, the yield), from the side, with a `FakePlayer` friend in iron; then the friend up close (asking for gold and taking it, mining a stone hill) and the Ultimatum in a small built village (his claim, the clockwork and its bar, undoing it, the last seconds' ring from above, the blast and crater, a hostage's collar) | `SylarStalk.show(player, kind)` starts a chosen sighting; turn the player away from him first, or a long look catches him before the shot. `SylarSightings.friendWill("mine")` picks the friend's script; `SylarUltimatum.forceSite(bell)` names a village in a flat world (no structures); `windTo(ticks)` jumps the clock. Keep scenery away from where a set piece lands: a hut 9 blocks from the bell hid the clockwork and swallowed the camera |
| `level5-preview.init.gradle` | How you meet Sylar: the hatch in Cell 3, Level 5's corridor, the prisoner behind glass and his talk in chat, the watch list, the release lever, the glass falling out, the cell open and him out watching, the Collection | A fixed camera only draws the player in third person: set `THIRD_PERSON_BACK` before `TempestCamera.fix` when the player should be in shot |
| `boss-bar-preview.init.gradle` | The painted boss bars (`uitest/BossBarPreview`, `client/PaintedBossBar`): the Wither's beside Sylar's and the Seal's, Sylar's Collection, frozen city and Inheritance in each phase, the Living Seal in each phase with its knots and as it falls, by night and day, a hit's trail, a phase seating, and the bars that stay vanilla (a gifted mob's, Claire's under the Wither's), at GUI scales 2 and 3 (`s2-*`, `s3-*`). The server sends the fights' real names; it checks each is painted or vanilla as it should be | |
| `gifted-preview.init.gradle` | gifted mobs, sigils, poses, a turn, flares, a crater | |
| `behead-preview.init.gradle` | the one finisher (`uitest/BeheadPreview`): a worn-down Mythic renegade with Regeneration, its neck's cut line from the side and close, then the beheading a frame per piece age (server at 4 ticks a second) from the side at noon and from behind the swinger at dusk | `BEHEAD_PREVIEW ... PASS/FAIL`: the neck open, the beheading kills, every frame taken |
| `remote-events-preview.init.gradle` | Village events where no player is: in a normal world, a renegade, a meltdown, an overload and a great meteor each started in a village 400 blocks from the player (never loaded for the first), checked to start, keep going 15 seconds later and reach the player's radio; then beside a village with no radio, nothing about a renegade or a meltdown in chat until a radio is picked up | Prints a `REMOTE_EVENTS` line per check and every chat line it got (`REMOTE_EVENTS_CHAT`). Shots `remote-1` to `4` look toward the far village (the flare and the chat call), `5` and `6` beside a village with no radio, `7` once a radio is picked up |
| `real-village-preview.init.gradle` | The village systems on real generated villages, one of each kind in a normal world (seed in `RealVillagePreview.SEED`): board, tier, the village's own houses read from its pieces, one rebuilt bigger before and after, a market, a town house in the kind's colours, someone carrying a share to the board, a house blown up, its crew mending it, mended | Prints a `REAL_VILLAGE` line per village (homes, standings, checks) and fails on any loose pane, unsettled stair or half door it built. Flies to each village with `findNearestMapStructure` and waits for its chunks and bell (a step queue, not fixed ticks: far terrain takes its own time). The blueprint preview stages at spawn by the bunker; use this one to see village buildings in place |
| `population-preview.init.gradle` | Who lives in a town (Trello #236): the notice board with its Population and Neighbours post signs, close on each, and a wanderer's dialogue box (hello, the questions, a story of the old days, the news with where it happened) | `uitest/PopulationPreview`, flag `heroes.preview.population`. Far neighbours are never loaded, so it gives them counts with `Settlers.State.countedForPreview`. Prints the two signs' lines and `POPULATION_PREVIEW_RESULT` |
| `roads-preview.init.gradle` | Power traces, travellers and growing villages: marks of fire, frost and static and a reader's reading, a renegade's trail, a pedlar, a travelling healer, a caravan and its ambush, refugees with the Company behind them and settling, a village's notice board fresh, after a delivery (with its chat line) and finished, a house going up and finished, a home rebuilt bigger and then as a town house, a new town house, the grown village from above, market day from above and one stall up close, asking the board for a home (its chat) and the home, a struggling village's broken window and cobweb | Marks are drawn per player within 24 blocks (48 for a reader): keep the preview player near them. Frame an ambush from behind the caravan toward the renegades, a pursuit side-on to the family and the agents, a new house from outside at eye height, the board from 4 blocks in front of its middle at eye height (closer cuts off its posts), a rebuilt house with `houseCamera`, which tries angles round its front until no other house blocks the view (`clearView`; the first try sat inside a neighbour's wall; give a close target a small `near`, or anything within six blocks passes), and find a cobweb to show wear |
| `life-preview.init.gradle` | The living radio and gifted villagers at work: the radios in the bunker's Records chest (the chest opened with `openMenu`, standing on it), the smith lighting the forge and the forge lit, the waterer, the ice house, the golem keeper, the harvester, the lookout's shout, the courier over the roofs, the post runner, a favour asked and done, and three lines of chatter with a radio in hand | Hold each guardian with `GiftedWork.pause` until its scene, stand it within reach of its work, and shoot about a dozen ticks after `GiftedWork.now`. Frame a moving guardian (the post runner) from its position at the moment of the shot |
| `camp-preview.init.gradle` | A Company holding camp on rolling ground with trees: from the air and overhead, down the road to the gate, the pens with the Suppressor and the prisoner, the tents, the field office, the eased edge from the side, then the floodlights at night; it strikes the camp and fails unless every block is back (`uitest/CampPreview`, photos in `build/camp-preview/screenshots/`) | |
| `canvass-preview.init.gradle` | A Company door knock: two agents walking up the path, the knock, the dialogue box (greeting, calling card, the question and its answers, the names on offer), the threat with a Nullifier drawn, a second visit's search at an open chest, their drops when killed, four pages of the Canvass Log (`uitest/CanvassPreview`, 13 photos in `build/canvass-preview/screenshots/`) | A step queue (`then(what, wait, ready, act)`) waits for each beat (the box typed out, the chest's lid open) instead of fixed ticks. The box covers the lower half: aim the camera below the speakers so they stand in the upper half. Never add a `FakePlayer` to the server's player list (it has no channel and the game closes); a single player's name list is Claire, Sylar and "...Forget it." Checks the client sees the partner's hand empty |
| `raid-preview.init.gradle` | The combat raid at a farmhouse: wave one in cover behind hay and a low wall, a rifleman up to shoot, the raid bar, the quiet between waves, a field tech kneeling with the pylon's ring filling and then its field, a breacher's flashbang closing its ring and going off, the last wave with the Suppressor, the pylon gone when the raid ends (`uitest/RaidPreview`, 10 photos in `build/raid-preview/screenshots/`) | Wait on what the fight does (`placing()`, the pylon block, `Flashbang.gone()`) rather than fixed ticks, and guard every later step against a beat that never came, or one miss throws in every step after it. The field tech kneels only within `PYLON_REACH`, so he must fight from closer cover than the riflemen (`RaidTactics.open`); a tech holding a rifleman's distance never set a pylon in 45 s. Don't switch branches while it runs |
| `company-preview.init.gradle` | The Company notices: an investigator walking in, asking and hearing the answer, making notes; the attention ring at Noticed, Watched and Hunted; a convoy setting out, marching, its flare from afar, freed; a raid at dusk (the warning, the team coming, the Suppressor close, beaten) | Shoot the investigator's beats when they happen (watch `Investigation.asking()` and the bubbles) rather than at fixed ticks; frame the pair side-on from away from the bell. Push the player's `nextOp` far ahead so the Company never starts its own operation mid-preview |
| `consequence-preview.init.gradle` | Lasting consequences: a saved village's golden statue, its plaque and a greeting, a fallen village's ruin and its stone for the lost, a crater on the day it fell and healed at days three and five, a burn blooming, a village rebuilding (broken, most of the way, done) | Age a scar with `Scars.age` and run `Scars.heal`; push a rebuild with `Rebuild.hurryTo`. A greeting shows only with the HUD on and the camera back far enough to see over the villager's head |
| `mayor-preview.init.gradle` | The village mayor and golden statues (Trello #269, #273): the sash front and back, the villager sending the hero to the glowing mayor (chat on), the thanks in the dialogue box, the unveiling (cloth on, lifting, gone), the statue from the side and its plaque, every power's statue in a row (three shots of seven) and one by one (`mayor-13-pose-*` to `mayor-33-pose-*`). With `-Pmca` the town is MCA's people (shots in `build/mayor-preview-mca/`) | `MAYOR_PREVIEW PASS` lines and `MAYOR_PREVIEW_RESULT PASS: 33 photos` |
| `village-answers-preview.init.gradle` | Answering village troubles: a renegade's Mark opening and closing, a player standing with the marked, a renegade brought back, a meltdown cooled by water and eased by a telepath, and the blackout at totality (the ground cracking, things climbing out, the light's return and the surge) (`uitest/VillageAnswersPreview`, flag `heroes.preview.villageanswers`) | |
| `wild-events-preview.init.gradle` | Events in the wild: a Company holding camp by day, its cell and its floodlights at night; a salvage team coming to a crater, digging and carrying the meteorite off; a fugitive asking what to do with the agents behind them; two of Isaac's canvases on a wall (`uitest/WildEventsPreview`, flag `heroes.preview.wild`) | |
| `cloud-holes-preview.init.gradle` | Holes in the clouds: the clouds whole, a flyer going through and its tunnel (from below and above), a shot at the sky, a blast from straight under it, a nuke's ring from below and above, a tornado's eye, each just torn and widened, then the admin clear | `-PcreateSky` for Create: Sky's clouds (into `build/cloud-holes-preview-createsky/`, its cover raised to an overcast deck by a written `config/createsky-client.toml`, with a check that its cloud march was patched). Both runs also shoot a sonic boom's ringed hole just under the clouds and an angled flight (a steep climb up through the clouds and a dive back down), checking that its tunnel pieces slant. The flyer is the client's own player steered in `ClientTickEvent.Pre` (`setDeltaMovement` toward the next point), so its tunnel comes from the same tracking every flyer uses. Check that the blast's overhead hole sits dead centre: that proves the hole is cut where it was torn |
| `cloud-order-preview.init.gradle` | What is nearer against the clouds: a meteor under the clouds' base and up inside them, a Chain Lightning bolt under the base and inside the clouds, at dusk (glows read against dark cloud; at noon a white bolt vanished into white cloud) | `-PcreateSky` (Create: Sky, overcast), `-Pfabulous` (its own folder), and `--init-script tools/shaders.init.gradle` after it for a pack (`-PshaderPack=<folder>` takes the player's Complementary + Euphoria copy; `-PshadersOff` is Sodium and Iris with no pack, the play pack's own setting). The caster hangs in the air by setting the client player's position each tick: a flying flag alone let it fall 40 blocks before the cast. Also checks `EffectDepth`'s cut |
| `meteor-preview.init.gradle` | Starfall: the night's streaks, a falling star coming down onto its ring and landing, its crater, the ring by day, a great meteor on a village (early, late, a telekinetic pushing it aside, its landing and crater), a falling star cracked apart | Aim a fixed camera at a meteor from its own `start()` and `sky()`: its side of the sky is random. A set piece reaches only players near its origin or target, so one high in the sky needs a target on the ground |
| `overload-preview.init.gradle` | Overloads, each grown out of its own little village: the wildfire (early, wide, the column of fire, someone calming them, the break's warning, the Firestorm), the supercell (its funnel, from the ground, its deck, Touchdown's warning and run), the blizzard (outside, inside with the COLD ring, seen by a telepath, the Deep Freeze) | Stage each storm 200 blocks from the last and hold its chunks: a storm reaches 50 blocks. Set progress and calm with `Overloads.progress` / `calm`, and the break with `hurry` |
| `meltdown-preview.init.gradle`, `containment-preview.init.gradle`, `live-run-preview.init.gradle` | a villager meltdown; a speedster containing a blast | |
| `eclipse-preview.init.gradle` | the Eclipse: the bite, the crescent, the beads, the last bead and its ring, the corona, the moon's own face, the light coming back; the same from the ground, looking west and east along the horizon; a far wall that hides half of it; an evening Eclipse with no second moon, and the night moon in all eight phases (it checks both) | `-Ponly=<part of a name>` picks shots. `--init-script tools/shaders.init.gradle -PshaderPack=<zip>` for a pack, at noon and with half as many shots |
| `new-eclipse-preview.init.gradle` | the new world's own Eclipse over its struck sun, every stage; again with the flare half way and nearly here; the land under totality; and the server's own, checking the old world's sky is left alone | It strikes the sun itself (it is whole until Lily's tour). `-Ponly`. A picture lags what it shows by a frame, so a shot taken right after a jump in time can show the stage before |
| `eclipse-film.init.gradle` | (`-Pring=true`: a ring of fire, 46 s) An Eclipse from a village in 45 s, for a video (`uitest/EclipseFilm`): the first bite, the crescent, the last light, the shadow coming, the sunset all round, totality, the light's return, day again, the moon going | Every frame goes to `build/eclipse-film/film/<n>.jpg` (`build/eclipse-film-shaders/` with `tools/shaders.init.gradle`), and `marks.txt` says where each shot begins. `-Pnew=true` for the struck sun, `-Ponly=<shot>`, `-Pfps=1 -Psize=854x480` for a quick look, `-Pseed`, `-Pdistance` (render distance), `-Pup` and `-Pback` for where the camera stands |
| **Story and places** | | |
| `cutscene-preview.init.gradle` | Every cutscene as **Show** on the admin menu's Story page plays it (cutscene/CutscenePreview): Play, photographs every 60 ticks of it (`<n>-<scene>-<tick>`), then home | `-Pscenes=lastday,wake,butterfly,theft,death,space,loading,fall,volume,throne,felt,chapterthree,chapterfour` picks some, `*4` after a chapter puts three friends beside you, (the same one twice for two landings) (all takes about five minutes: run one or two at a time), `-Pstop=<ticks>` presses Stop that far in, `-Pevery`, `-Pfrom` and `-Pto` choose the photographs, `-Pframes=1` adds every tick of the film by this client's own clock (`frames/<scene>/`, for a strip or a clip), `-Psize=1280x800` a smaller window. Fails unless this client really drew each film, they are back where they stood with their pack untouched, and nothing of it is in the world's saves. Photos in `build/cutscene-preview/screenshots/` |
| `chapter-title-preview.init.gradle` | The first volume's chapter titles as a player meets them (cutscene/ChapterTitlePreview): into Claire's fight through a real breach and out the other side of its title, then a real trip into the stopped second with its title skipped on Sneak halfway | `-Pevery` (60). Checks that each counts as seen, that the Wither speaks after it and the moment runs. The console's showings of the same two are `cutscene-preview`'s, which is the one for strips (`-Pevery=12`). Photos in `build/chapter-title-preview/screenshots/` |
| `builds-preview.init.gradle` | Builds from the old world (builds/BuildsPreview), two runs of about 90 s that can go side by side: `-Pscene=space` marks a town house's box and shows nineteen builds adrift, from a hut to a town 205 wide; `-Pscene=fall` (`-Ptown=shops/hotel` for another building, `-Ptown=great` for a walled town 144 blocks wide, about 4 minutes, `-Ptag=2` for a folder of its own) brings one down in the new world as its owner sees it, the strike, then the wreck from near, above and afar, one of its chests and what is left inside. Start the second run once the first has a log |
| `arrival-film.init.gradle` | The whole arrival in one go, as a player sees it (endgame/ArrivalFilm): Sylar's last line, the black hole, the island going in, space, the loading fall, the fall, the volume's title over the first town, the throne room, coming round, and nine seconds on their feet. Nothing is staged after the first jump. About three minutes of film | Every frame goes to `build/arrival-film/film/<n>.jpg`, `-Pfps=30` of them a second, and `marks.txt` says at which frame each scene began (`ffmpeg -framerate 30 -i film/%05d.jpg`). `-Psize=640x360 -Pevery=3 -Psettle=0` is a quick look. `-Plive=true -Psound=true -Pwave=<file>` plays it at the game's own speed instead, for a recording of its sound (OpenAL Soft's `wave` driver, `ALSOFT_CONF`; `uitest/MusicLog` closes voice chat's speaker, which would write its silence over the file), marks how much of the file there was at each scene, and prints where the ending's music should be and is twice a second (`uitest/MusicLog`). `-Pwhole=true` begins at the blow that brings Sylar down, with three others beside them (`-Pfriends=`): the whole ending as one film, 6 min 32 s of it (about an hour and a half at 1280x720 and 30 a second on four cores, nine minutes live). Each run prints a `TRACK` line a tick (the frame, the bytes of sound, where the music should be, the scene and its tick): with `-Pmusic=false` on the live run, those lay its sound and the recording itself under the frames, so no stutter is heard |
| `drift-preview.init.gradle` | From the hole into the new world in the player's own eyes (endgame/DriftPreview), sent in by the console at midnight in the rain, about a minute and a half: adrift in space, the turn to the sun, the powers passing and striking it, its wound and the energy wave, the rift, the pull and the white (22 photographs, `1-drift-<tick>`), the loading fall (12, `1b-loading-<tick>`), the blink onto a clear sky and the roll over to the land (7, `2-eyes-<tick>`), then the fall from outside to the strike, the volume's title (14, `4b-title-<tick>`), and coming round under a whole sun (4, `4c-awake-<tick>`, and `4d-the-sun-after`) | `-Pframes=1` adds every tick from the white to the camera leaving their eyes (`frames/`), `-Psize=1280x800` a smaller window. Driver `uitest/../endgame/DriftPreview`. Fails unless every beat was seen, the sky became a sunny morning, the camera leaves them as high as the fall always began, they land alive, and the blade's pieces are in them on every tick until they come round (`DRIFT_WOUNDED`) and gone after (`DRIFT_HEALED`), leaving eight hearts (`DRIFT_HEARTS`). Four photographs are blank on purpose (white, or shut eyes). Add `tools/shaders.init.gradle` with `-PshaderTickRate=10` for the round sun. Photos in `build/drift-preview/screenshots/` |
| `grime-preview.init.gradle` | The fall's dirt and blood on players (newworld/GrimePreview) in a flat world: four of them clean, then just landed with each set of cuts (front, back, close, from above), through their day, in armor; your own hand, and you; under a minute once loaded | |
| `old-land-walk-check.init.gradle` | not a photograph run but a check: a real client walks in the old land (worldwalking/OldLandWalkCheck) over a superflat old world: downhill, off an island of the End, in the Nether, and through Save and Quit; fails if anybody ends up under the world, in its ground, over the void or hurt | `-Phills=`, `-Pends=`, `-Pnethers=` (how many of each), `-Pstays` (no Save and Quit), `-PclientMods=<lithium jar>` (run it with Lithium too after touching `OldGround`). In `build/old-land-walk-check/preview-result.txt` |
| `steel-hearts-preview.init.gradle` | The bearer's health bar (worldwalking/SteelHeartsPreview): eight hearts and two of steel, hurt, near death, with absorption, with more hearts on top, after a death, and ten again; about a minute and a half | `-PclientMods=<colorfulhearts jar>` runs it beside Colorful Hearts, which draws the bar itself (photographs then in `build/steel-hearts-preview-mods/screenshots/`): run both after touching the bar. Else in `build/steel-hearts-preview/screenshots/` |
| `seal-time-preview.init.gradle` | The End fight in bent time, in a real client (endgame/SealTimePreview): the Dragon mid-windup in stopped time twice, 60 ticks apart (the shots must match), let go, slowed; a Riftwing hanging in reach after its spit; the player on an obsidian tower | Measures what the client draws (the Dragon's place and its pose's clock) against the server's fight, how near a stalled Riftwing hangs, and folds near the lip of every tower the End made, a little over and under it. About 875 ticks |
| `end-arrival-preview.init.gradle` | Peter and Claire stepping into the End's fight (endgame/EndArrivalPreview): the seam, the tear and the step out through the player's own eyes with the chat up, again from the side, then Claire alone from the portal, with no Peter in the world | Both start in the Overworld, one told to wait and one sent home. Checks who the client sees beside the player and the chat lines. About 490 ticks |
| `signal-breach-preview.init.gradle` | Claire's breach (story/claire/SignalPreview): the crack during her call from the side and through the player's own eyes with the HUD up, its clock's hand stepping, the pane whitening, bursting, stopped dead and drawn back, then standing open by day and by night from six sides, and mending as the fight ends | First checks where it would open: in a field, from inside a house, in a sealed room, in the air, on an islet, with a causeway, and beside a friend. Then that it is the Wither's way in where the crack was, how far off, and that walking in leads to the Ossuary. It turns the tick rate down between shots. About two minutes. Photos in `build/signal-breach-preview/screenshots/` |
| `hole-preview.init.gradle` (`-Ponly=stab`: only the hands on the blade in Sylar, up close from four sides, and closes at the burst; `-Ponly=hole`: closes once the black hole has them; `-Pblade=minecraft:diamond_sword`: with another sword) | 2.0 part one in a real client (endgame/HolePreview): the Dragon's fall, the italic laugh in the dialogue box, the change (shell, folding, Sylar standing, the rings closing), his reveal line, the last cut (the player given Space-Time and Hiro's sword: the blink in, the blade through him from the side and past the stabber's shoulder, red, white-hot, the burst throwing them back, his cracks, the wounded player on one knee and the shards close), his last words, the black hole opening and pulling him in, the inrush (things torn from the pack, the player dragged back, swept off their feet), the island going in from inside the hole (nothing left), then adrift in space (six shots), the fall into the new world (their own eyes, out of the sky, the strike, coming round), a piece of the End coming down after them and the Aerolite it leaves; it logs `HOLE_PACE` (the server's tick time and how far it has eaten) every 5 s | Fails unless the change ends in his fight, the last cut's beats all show (`HOLE_CUT`, `HOLE_SWORD`, `HOLE_CRACK`, `HOLE_WOUND`), the hilt is in the hand and time is cracked, the inrush tears items loose (`HOLE_TORN`) and sweeps the player in (`HOLE_INSIDE`, held before the island is eaten), a sweep of the island's columns finds nothing left (`HOLE_EATEN`; `HOLE_PACE` logs the server's tick time), the player is still held, all six film shots were reached, the hole lets them go into the new world with their power gone (`HOLE_CROSSED`), they live through the strike (`HOLE_LANDED`, `HOLE_ALIVE`) with the blade's pieces still in them (`HOLE_STILL_WOUNDED`) and eight hearts left (`HOLE_HEARTS`), pieces of the End come (`HOLE_PIECES`) and the first leaves Aerolite ore in End stone (`HOLE_AEROLITE`). Needs a lit display on the Mac. Photos in `build/hole-preview/screenshots/` |
| `spent-preview.init.gradle` (`-Pspent=knee,castoff`, or one of them; `-Pfriends=5`) | Out of lives in the End fight (endgame/SpentPreview), with five stand-ins: down on one knee from four sides and through the player's own eyes (chat, the line under the boss's bar), and the Dragon throwing everyone off the island and the first moments home. (Everyone down before Sylar is `ending-film`'s, `-Pdown=true`) | Photos `knee-*`, `off-*` in `build/spent-preview/screenshots/`. Fails unless they come home to the Overworld with the sword they carried and every life. About a minute for each |
| `reveal-film.init.gradle` | Sylar's reveal out of a real End fight, from the Dragon's last hit to the first tick of his (`endgame/RevealShoot`, `FilmRoll`): you, `-Pfriends=3` stand-ins, Peter and Claire (`-Pcast=none` without). `-Pat=20,110,300-500/20` takes those ticks of the film (`r00110.jpg`), `-Pfrom= -Pto=` every frame. `-Pcharged=true`: in charged suits, for what he does about them. `-Pskip=400`: skipped then. `-Pask=<file>`: it stays open and plays it again for the ticks written there, until `quit`. A whole run is about 70 s at `-Pfps=10 -Psize=640x360`. In `build/reveal-film/film/` | Without `-Pask` it ends by itself |
| `ending-film.init.gradle` | How Sylar ends, from the blow that brings him down (endgame/EndingFilm): everyone on him, thrown, his shout, the blast, the stop, every other time they tried, the way back, the stab from behind, then the last cut and on for as long as you like. The server and the client step together, one frame at a time, so a slow machine still gets every frame | `-Pat=20,60,150` takes stills at those ticks (`u`, counted from the blow; the last cut begins at 1664) and hurries between them: about three minutes for a hundred. `-Pfrom=0 -Pto=1930 -Pfps=30` films every frame. `-Psize=960x540`; `-Pfriends=3` others beside you, `-Pcast=both` or `none` (Peter and Claire), `-Pdown=true` begins it with everyone out of lives, `-Pseen=friend` watches it as somebody without Space-Time, `-Pgone=before` or a tick has the one with Space-Time drop out of the fight or the film (Understudy), `-Pworn=trim`, `leather` or how a suit's ids begin (`aerolite`, `radiation`; `mekasuit`, with `-Pterralith=<a folder with Mekanism's jar>`) dresses whoever stops time, and one of the others, in it instead of iron, for the fire to burn. `-Plive=true -Psound=true -Pwave=<file>` plays it at the game's own speed for its sound (`-Pmusic=false` leaves the music out, to lay a new recording under it). Frames in `build/ending-film/film/u<tick>.jpg` |
| `reckoning-preview.init.gradle` (`-Pcast=both`, `peter`, `claire` or `none` (neither came), or several with commas; the first three without it; `-Pfrom=hole` goes straight to the black hole, about a minute for one cast; `-Pfrom=last` films only his last line, the wave and his way up (`10c-last-*`, by the victory's clock), and `RECKONING_HEADS` says whose head or body isn't turned to him; `-Pfrom=burst` films only the blade's burst in slow motion, the one it throws, and the two stand-ins running to them (`burst-*`, `tend-*`, `then-*`), about a minute; `-Pholder=friend` gives Space-Time to a stand-in, not to the one who runs him through, so the film shows somebody else go first) | Peter and Claire in Sylar's death (endgame/Reckoning): walking up to him, every line said to his face by the film's own lens, his last words with them watching, their run, Peter holding on to Claire in the air, her power torn out and then his, their arms, the three looks at the players (two stand-ins, Hana and Matt, stand with you), the slow motion every four ticks (`strip-*`), his shout and the whip round to whoever can stop time (`12s-*`), their clock and their power going (`12t-*`), her flight in, "NO!", his run and leap after her, then the players; two shots from the side (`x`) for the bodies | Driver `uitest/ReckoningPreview`. The fight ends in mid-air by a tower with the player flying, the worst place for it. Fails unless he dies by the island's middle (`RECKONING_HEART`), the wounded player is on the ground and not flying (`RECKONING_GROUNDED`), the film knows who came (`RECKONING_CAST`), his drawn palm is within .35 of where it should be on her drawn arm, standing and on his knee (`RECKONING_GRIP`; `RECKONING_PALMS` prints both hands, for `ReckoningGeometry.CLASP_*`, `KNEE_*` and `REACHED`), each body is lit while its power is torn out and dark after (`RECKONING_LIT`), the slow motion holds back four whole jolts (`RECKONING_SLOW`), the hole is tearing the power out of whoever tries to stop time (`RECKONING_HALT`), he is still on the ground as she flies in (`RECKONING_ORDER`) and they are in the hole with the player not yet (`RECKONING_IN`). Turns the tick rate up between photographs, so one cast takes about a minute. A second film in one run must wait for a new payload (`cut.start()`): the last film's is still there. Photos in `build/reckoning-preview/screenshots/` |
| `flare-preview.init.gradle` | The solar flare through every phase in a flat world (flare/SolarFlare): its sun and the wave coming from the storm's start to its last hours (square without a pack), the hit's flash and the swollen sun, then a pond, grass, a tree, a wooden hut and animals a day after the hit (grass dead, dirt parching, fires on the crown and roof, the pond boiling, some animals lying down), at its worst, and the herd lying close up | Driver `uitest/FlarePreview`. `-PskyOnly` takes only the sky shots, about a minute, and skips those checks: use it for the sun and the wave. Fails unless the grass is dead and the ground parched at its worst, every animal lies down, and the client knows the water boils. Add `--init-script tools/shaders.init.gradle` for the round sun under Complementary Unbound; then the sky shots face the sun wherever the pack's tilted path puts it (`FlarePreview.look`), as from the side the level wave reads tilted. Photos in `build/flare-preview/screenshots/` (`build/flare-preview-shaders/screenshots/` with the pack) |
| `sun-preview.init.gradle` | The new world's struck sun, as you see it and close up: waking (and a moment later, to see it move), low over the land, half way, its last day, its last hours, the hit | Driver `uitest/SunPreview`, about three minutes on a slow machine. `-Psun=02,10` takes only the shots with those in their names. Add `--init-script tools/shaders.init.gradle` for the round one. It sets the client's own hour and flare, so it shows the drawing, not the countdown. Photos in `build/sun-preview/screenshots/` |
| `skins-preview.init.gradle` | Every skin `tools/generate-companion-skins.py` draws, on the real models in a flat world by day: the row from the front and the back, the faces close to, Guynorman's family and old Peter, Peter and Claire in the dialogue box, and walking (about a minute). `-Pcrowd`: everyone `tools/generate-townspeople.py` draws instead, the forty-eight on four shelves, then the uniforms and the survey men (the Director leaves without his fight: `noon-preview`, `-Pparts=moves`) | Driver `uitest/SkinsPreview`. It waits for three frames after the lens moves: counted in ticks, a slow computer photographed the place before. Photos in `build/skins-preview/screenshots/` |
| `companion-preview.init.gradle` | Peter and Claire as companions (story/companion) in a flat world, from the side: both asleep in their own beds at night, awake and going for a monster 13 blocks from home, crossing into the Nether beside the player, Claire's blood thread mending the player, her catch of a killing blow, Peter catching the player's thirty-block fall (`PeterPick`), Peter beaten and mending asleep in his bed, and the Guide's page on them | Driver `uitest/CompanionPreview`. Fails if they aren't both asleep at night, don't wake to guard, don't cross, Claire never mends or catches, Peter doesn't catch the fall, or Peter isn't in his bed while down. Photos in `build/companion-preview/screenshots/` |
| `follow-preview.init.gradle` | Peter and Claire told to follow a real player through every change of worlds (story/companion/CompanionTravel), in a flat world: into the Nether from 200 blocks ahead of them, a death there and the respawn at home, a place they never enter (the retired Night Three) and out of it into the End, the End's credits, and Save and Quit in the Nether and the same world loaded again | Driver `uitest/FollowPreview`, a list of steps each with what must be true after it. Fails unless both are beside the player after every step, still following, and waiting at home while the player is dead or where they can't go. It is also the example of a preview that dies, watches credits or reopens its world, which a game test's fake player can't. Photos in `build/follow-preview/screenshots/` |
| `peter-ally-preview.init.gradle` | Peter as an ally among players (story/companion/PeterPick, PeterMoves), from the side with two stand-in players beside you (Ana with Pyrokinesis, Ben with Quake, on your team): taking Ben's Quake against a crowd of four husks, its ground pound with a Quake player's own gesture, the faint thread and Ben's ring seen side on, from above off to the side of you, Jade's "Using Ben's Quake" mid-fight (first person beside him), going to Ana hurt and her blood thread, and stepping out of a renegade vindicator's marked firestorm before it lands (`uitest/PeterAllyPreview`, 10 photos in `build/peter-ally-preview/screenshots/`) | `PETER_ALLY_PREVIEW_RESULT PASS/FAIL`. The stand-ins are `FakePlayer`s in the player list with an `EmbeddedChannel` (as `ContainmentPreview`); foes are tough (1000 health), never invulnerable: an invulnerable mob is nobody's foe (`MobMoves.foe`). Husks, not zombies, in daylight (burning zombies read as someone's fire), and a renegade must be an illager or villager (`GiftedMobs.mayCarry`; a gift bestowed on a zombie does nothing). Frame on where Peter is now (`clientPeter`): he moves every leg, and a fixed camera caught him behind the crowd |
| `plunge-preview.init.gradle` | What an open End portal does to everyone in the room (endportal/PlungePreview): dragged in, falling, thrown out over the island, the Dragon speaking, the fight beginning, with three stand-ins. `-Palone=true` for one player, `-Paside=true` to see the pull from across the room, `-Pfilm=true -Pgreet=true -Pstrays=true` a film of the Dragon's greeting with endermen let loose round it (none may be seen) (`end-portal` switches the pull off: it is about the offerings) |
| `end-portal-preview.init.gradle` | Dormant frame, three players refused and four with no Space-Time refused (chat up), four offerings on four sides, first-person palms, stamina drain, opening membrane and iris; then three remembered offerings at night and the last one opening it | Uses real local ability-key holds and three visible server-side friends. Reports the Level 15, three-player and no-Space-Time refusals, four opening it together, three waiting, and the last one opening it. Nineteen photographs in `build/end-portal-preview/screenshots/` |
| `prologue-preview.init.gradle`, `time-city-preview.init.gradle` | the Last Day beat by beat (`-Ptaken`: as a world where the way back took Peter remembers it, the strangers at `9xf2`, their going at `9xf3`); Odessa (prints `CITY_AUDIT`) | |
| `music-card-preview.init.gradle` | the black "turn the music up" card while Odessa loads, on a real first join: Master-off warning, a set volume, scale 3, Music off, over "Loading terrain" if caught, clearing, the apartment | prints `MUSIC_CARD ... PASS/FAIL` (card up before the move into the city) |
| `bunker-preview.init.gradle` | the bunker tour (prints `BUNKER_AUDIT`, `BUNKER_DARK`) | |
| `guynorman-preview.init.gradle` | Guynorman, changed, in a yard of his own, each move from its sketch's own camera (`uitest/GuynormanPreview`): `-Pparts=him,three,slam,sweep,yard,rods,cold,still,shove,hurl,haul,split,wedge,break,dark,down,eyes`, `-Ptime=18000` for night, `-Pfilm` for every tick as a frame |
| `guynorman-film.init.gradle` | The same fight as four players fight it, in the yard of a real Noonday, in one go (`uitest/GuynormanFilm`, `FilmRoll`): `-Ponly=comes,twice,back,sweep,yard,rods,split,bigger,still,blade,down`, `-Pfps`, `-Psize`; its sound with `-Plive=true -Psound=true -Pwave=<file>` |
| `director-film.init.gradle` | The Director's fight as four players fight it, all three phases long enough for the music of each, in the yard of a real Noonday (`uitest/turning/DirectorFilm`, `FilmRoll`): `-Ponly=out,sweep,line,noon,flash,rings,mirror,hurl,two,lines,again,shade,three,wick,cross,staff,thrice,last,down`; the rest as `guynorman-film` |
| `tunnel-preview.init.gradle` | The 9:14's tunnel, the train as it hangs, the Signalman's moves, the seven carried out, "Nine-fifteen" and Hugh by the bell (`dungeon/TunnelPreview`): `-Pscenes='outside\|line\|train\|hall\|light\|him\|fight\|parts\|bar\|rescue\|film\|after\|hugh'` |
| `signal-film.init.gradle` | The Signalman's fight as four players fight it, the rescue and "Nine-fifteen" in one go (`signal/SignalFilm`, `FilmRoll`): `-Ponly=train,him,red,taps,neck,points,arms,halves,cracks,holds,nell,lets,film`; the rest as `guynorman-film`. 5 pictures a second at 640x360 (3.5 minutes) are enough to judge every shot. **A driver that holds the camera (`TempestCamera.fix`) lets go of it while a `MomentFilm` plays,** or the cutscene is filmed from where the driver stood; and it looks at where the cutscene opens before it rolls, because land nobody has looked at isn't built |
| `mast-film.init.gradle` | The third mast from its light going up to him walking off after it, both films and the fight between, in a real new world with the story at Kite (`uitest/reborn/MastFilm`, `FilmRoll`): `-Ponly=comes,again,winds,pulls,sweep,last,goes`; `-Ponly=nights` is the flare's sky by day, dusk and midnight with 24, 18, 12 and 6 hours left; the rest as `guynorman-film` |
| `last-film.init.gradle` | The last night at Noonday: its three films and the two halves between them, with six stand-ins, in a real new world (`uitest/reborn/NightsFilm`, `FilmRoll`): `-Ponly=pulls,yard,ribbon,grows,climbs,light,holds`; the rest as `guynorman-film`. The film folder isn't emptied: frames past the last one written are the run's before. A bench too: `-Pshots=706,760-900/10` takes a picture of each of those ticks of the third film (from 660 on; `h00706.jpg`), `p140` of the first, `c60` of the second, and with `-Pask=<file>` stays open for more, as `mend-film` does. The dialogue box in those pictures is not in step. With a shader pack give `-PshaderTickRate=20` as well: at the pack's own 4 ticks a second a bench needs 90 s a picture. A sound run (`-Plive=true -Psound=true`) of one scene alone starts late: `holds` was 0.5 s behind its picture throughout, so line up a loud moment |
| `lighthouse-preview.init.gradle` | The lighthouse with no sea (`uitest/dungeon/LighthousePreview`): its floors, its mirrors, the light in the cellar, the keeper's lamp room; `-Ponly=<part of a scene's name>` |
| `steel-film.init.gradle` | Guynorman takes the steel out at his kitchen table (`uitest/reborn/SteelPreview`), on a flat world with his house on it: a bench as `mend-film` (`-Pshots=40,200-300/20`, `-Pask=<file>`), `-Pround=1` for a player alone, `-Pturn=0..3` for the way his house stands. With its first picture it fails if anybody's head, body or hands jump between two cuts (`SteelJumps`). `-Pwhole=true`: all of it as the story plays it, with the first lines of the talk after it, and its sound as the others |
| `mend-film.init.gradle` | Supper in Peter's barn and the page (`uitest/reborn/MendPreview`): a bench that takes a picture of any tick of the film, `-Pshots=b40,b200-300/20,s900` (barn and shop), and with `-Pask=<file>` stays open and takes whatever ticks are written to that file, until it says `quit`. About five seconds a picture once it runs. `-Pwhole=true`: all of it in one go in the real town, played by the story (`uitest/reborn/SupperFilm`, `FilmRoll`), with its sound as the others |
| `keeper-film.init.gradle` | Its keeper's fight and how he ends, in one go (`uitest/keeper/KeeperFilm`, `FilmRoll`): `-Ponly=him,reach,post,round,face,home,takes,burn,pull,out,blind,morning`, `-Pfps`, `-Psize`. Four stand-ins, moved by the script |
| `noon-preview.init.gradle` | The Director at a real, generated Noonday and everything round him: `-Pparts=dome,moves,phases,end,push,item,masts` (his fight, by drawing coordinates, whichever way the building is turned) and `-Pparts=neighbour,mast,town,signs,landing` (Guynorman, a mast cranked, a town's last days, the signs, the land after the hit) | `-Ptag=-<x>` gives a run a game folder of its own, so two can run side by side; `-Pseed`. It prints `NOON he is hurt` for any blow to the Director that isn't the player's |
| `outpost-preview.init.gradle` | The new world's relay stations and Noonday: each drawing's shots from `tools/outpost-shots.txt` (`<template> <shot> <eye> <look> [night]`, in the drawing's own coordinates: add a line, not code), placed in a flat world with sixty blocks of ground | `-Ponly=<template>`, `-Pshots=<file>`; about a minute and a half. With `-Pwild [-Pseed=<n>]` (`uitest/OutpostWildPreview`, shots in `build/outpost-wild-preview/`): three of each as really generated, compared with their drawings block by block (`WILD` lines), a station's map in the hand, Noonday's guards, and the countdown when found, as a line and in its last day. The two have their own game folders, so they can run side by side |
| `first-town-preview.init.gradle` | A real crossing into a real new world (town/FirstTownPreview): the loading fall (`a-loading-<tick>`), the volume's title up to the town at dusk (`a-title-<tick>`; `-Ponly=fall` alone takes about four minutes), the fall and what they are told with the HUD on (`a-fall-*`), then the first town (`b-`), the lab room by room and its wall broken and patched (`c-`), the rooms under it (`d-`), Peter's shop (`e-`), the barn (`f-`) and the lamp by night from near and far (`g-`) | `-Ponly=fall,town,lab,below,store,barn,night` picks some, `-Pframes=280` photographs every tick of the title from there on, for a clip, `-Psize=1280x720` a smaller window, `-Ponly=story` takes the tracker, the Journal and the console row instead (`h-`), `-Ponly=people` plays the first day through (Lily, the kitchen table, her tour walked stop by stop, Peter, his shop and bench: `i-people-*`, and each leg of the walk is timed), `-Ponly=girders` the sun struck, "NO!" and the run out of town (`j-`, `k-`), `-Ponly=girdersfilm` the same in one go as frames and marks in `film/`, with `arrival-film`'s switches, `-Ponly=beam` the barn's night, his call and the tracker (`l-`, `m-`), `-Ponly=nights` a visit, a watcher, fallen light and Tomas (`n-`), `-Ponly=shopdoor` Peter's lesson about the hilt and the shop's door from a field, the shop, by night and in the Nether (`d-lesson-`, `d-door-`; `,nolesson` the door alone, `,film` every tick), `-Ponly=guards` every way a gifted creature guards itself (`p-`, `q-`; stand the lens clear of the creature's own crown), `-Ponly=counted` the nine from under the lighthouse counted in, in one go (`,nobody`: with nobody who was the tenth); `-Pseed=`, `-Pdistance=<chunks>` |
| `town-buildings-preview.init.gradle` | A town's buildings side by side along one street in a flat world (`<building>-<view>.png`): across the street at eye height, both corners, the back, from above, its rooms, at night, then the street (`uitest/TownBuildingsPreview`; a new building's rooms go in its `ROOMS`) | `-Pbuildings=shops/bakery,civic/library` (the twelve later ones without it), `-Pviews=front,east,west,back,above,room,night,street,whole`. About 20 seconds a building with `--stay` |
| `town-preview.init.gradle` | The new world's towns in real terrain (`town-<n>-*.png`): from the air and above, main street both ways, a side street, the landmark, the hall's lobby and the signs on its walls (`-Ponly=lobby` takes only those), a house, a new house on an empty lot, the welcome sign; then the first town's people (`town-p-*.png`, staged by `town/TownScenes`): six counters, a talk, the way to a shop, the trading screen, an officer standing and shooting; and each town's next lane, if its land has room (`-c-lane`). Prints how long each search took, the biome and the people (`TOWN ...`), then `TOWNS_RESULT` | `-Ptowns=<n>`, `-Pseed=<n>` (77 gives a forest and a dark forest). About two and a half minutes for two |
| `odessa-ruins-preview.init.gradle` | Present-day Odessa around a new bunker in normal terrain: skyline, hills, buried rooms, woodland edges, streets, cache contents, signed and unfinished journals | Checks block supports at each district's footing and all journal pages with the actual font; 15 photographs. `-Ponly=04-odessa-arms,07-church` selects tour shots; the three inventory/book shots always run |
| `blueprint-preview.init.gradle` | one blueprint, from four corners, the top and inside | `-Pblueprint=<name>`, `-Pcut=<layer>` |
| `ruins-preview.init.gradle`, `signal-site-preview.init.gradle` | the story ruins; the Last Signal site | Ruins: `-Pocean` places all four on separate natural seabed sites and photographs flooded rooms and surface salvage; the fixture's barrel carries a real civilian journal |
| `trello-fixes-preview.init.gradle` | Frozen poses, Morph cooldown, held Glacier Ride, moving Speed Mirage copies, Cyclone hitbox, Tempest entry and boot trails, overexertion, Sylar catching/returning TaCZ rounds and the guide's street detour | Real key holds and release checks; 22 photographs in `build/trello-fixes-preview/screenshots/` |
| `overexertion-preview.init.gradle` | Over-exertion (`uitest/OverexertionPreview`): Between Seconds held past an empty bar (the nosebleed close up and in profile, the red edge at full health, at seven and at two and a half), the body giving out (the daze from inside, the body on the ground) and Flight past empty | Checks the strain, the collapse at one heart and Flight staying up; 8 photographs in `build/overexertion-preview/screenshots/` |
| **Interface and gear** | | |
| `title-preview.init.gradle` | The title screen (`uitest/TitlePreview`, no world): twelve moments of its intro, then its menu in seven window shapes and GUI scales, and hours on, then every other menu over its own part of the Earth (`place-*`). More: [title-screen.md](title-screen.md) | `-Ponly=menu`, `-Ponly=place`, `-Pfilm=14 -Psize=1920x1080 -Pfps=30` (frames in `film/`), `-Ptour=true -Pfilm=33` (through all the menus), `-Pfine=1` how fine the Earth is, `-Pinto=<folder>` |
| `stamina-preview.init.gradle`, `gauge-preview.init.gradle` | the stamina bar; the Super gauge after the ability keys (`super-gauge-*.png`: Super Level III filling, flare, full, scale 3, cast with the real key, then Super Level V's five marks); the HUD ring gauges | prints `STAMINA_PREVIEW ... PASS/FAIL` |
| `mimic-gauge-preview.init.gradle` | The top-left rings for an empath, through the real server (`uitest/MimicGaugePreview`): Electrokinesis carried (Charge), two and three resource powers carried, Electrokinesis let go, an electrokinetic's own Charge | Checks each shot's rings (`AbilitySlotHudOverlay.gauges`) and that no label overlaps (`HudGauges.layout`); 5 photographs in `build/mimic-gauge-preview/screenshots/`. Its first run had no HUD at all: `options.hideGui` was on (other drivers share the `uitest` source set and set it), so a HUD preview sets `hideGui = false` before each shot and prints it |
| `conjure-preview.init.gradle` | Coats on held tools (Frost, Flame, Charged, Stone Edge) in third and first person, a coated blow, Rime and Bedrock Mail forming, cracked, shattered, beside a real helmet and over real leggings, Rime and Bedrock Mail close all round, Frost Edge close on four tools, Flame, Charged and Stone Edge close on three each and in first person ([conjuring.md](conjuring.md)) | 57 photographs in `build/conjure-preview/screenshots/`, with checks; prints `CONJURE STATUS` (each armour piece's wear) after the hits |
| `skill-ui-preview.init.gradle`, `inventory-preview.init.gradle`, `admin-preview.init.gradle` | the Loadout and Build pages and the hero menu in ten powers' colours (`theme-*.png`; `*3` at GUI scale 3, `noclass`, `full`); with `-Plevels` only the climb from Power Level 14 to 20 (`levels-<level>-<page>.png`: a capstone locked to 18, the class card's Super Level, two capstones once Evolved, the Super's Loadout entry); the inventory button; the admin menu ([guidance-and-admin.md](guidance-and-admin.md), "Photographing the admin menu": `-Ponly=pages,compact,story,tools,offline,moves,powers,items`) | |
| `rank-preview.init.gradle` | Rank badges (Trello #270): a Level 19 Pyrokinetic at Ranks I, II and III (and part way) on the HUD keys at GUI scale 2, 3 and 4, the Loadout list and key slots, and Build's learned hexes and card | `RANK_PREVIEW PASS/FAIL` checks a move used 75 times reaches the client as Rank III; 7 photographs in `build/rank-preview/screenshots/`; driver `uitest/RankBadgePreview` |
| `calendar-preview.init.gradle` | The Eclipse Calendar (Trello #294) on a spruce pillar: mid-cycle at noon and at night (its moon), Eclipse day at dawn, during the Eclipse, two faces from an angle, and close up with the item in the hotbar | `CALENDAR_PREVIEW PASS/FAIL` on 6 photographs in `build/calendar-preview/screenshots/`; it ends the story first (`EclipseService.storyEnded`) so every shot shares one anchor; driver `uitest/CalendarPreview` |
| `dampener-range-preview.init.gradle` | Range Upgrades in a Dampener (Trello #226): three fitted by a real use (action bar and Jade), the field from high up at 16 and at 48 blocks with wool posts at 16, 24, 32 and 48, inside its new edge, and Jade close up | `RANGE_PREVIEW PASS/FAIL` on 6 photographs in `build/dampener-range-preview/screenshots/` and the camera player 44 blocks out being dampened; the camera flies (`abilities.flying`) or a high shot falls to the ground; driver `uitest/DampenerRangePreview` |
| `field-preview.init.gradle` | Force fields (`forcefield/FieldPreview`, a real new world): a generator's wall shutting, by day, by night and from inside, all five levels, True Blue going through it tick by tick, its page, and the walls round the ship and Noonday | `-Pparts=shut,look,levels,beam,page,ship,noonday`; `-Ptag=<name>` gives a run its own folder, so two can go side by side. `ship` and `noonday` cross for real first: the story is off till somebody has. Add `tools/shaders.init.gradle` for the baked tiles |
| `locked-preview.init.gradle` | Locked abilities as a mystery: a real Level 1 Pyrokinetic away from spawn (HUD keys, Loadout, a locked row clicked, a key chip clicked with it selected, Build, a locked skill, a root before a class, a class), then Level 10 with a class and Level 19 | `LOCKED_PREVIEW PASS/FAIL` checks the clicked key is unchanged; 14 photographs in `build/locked-preview/screenshots/`; driver `uitest/LockedAbilitiesPreview` |
| `keyclash-preview.init.gradle` | The Key clash pop-up: asking, freeing the key, choosing a new key, keeping both, whichever default key another mod here also uses, the Settings switch | Presses real keys through `KeyboardHandler.keyPress` and checks each result; driver `uitest/KeyClashPreview` |
| `guidance-preview.init.gradle` | Every chapter of the book (*Activating Evolution*) at two GUI scales (top and end page; *The Last Light* joined and *Being watched* left on December 19, 2026), the Gear chapter page by page at scale 3 (it is short since the later world left the book, so the walk is a page or two), Claire's copy, a turn into the next chapter, each field note, rebound/unbound controls and every civilian journal page | `-Plive` checks real login sync, hint receipts, the book's Tips button, the copies in the bunker, using Claire's copy, and the inventory button and Powers key before and after awakening; see [guidance-and-admin.md](guidance-and-admin.md) |
| `compat-preview.init.gradle` | JEI and Jade with our content; checks what Jade targets and that our keys and JEI's are never live together ([compat.md](compat.md)) | `-PnoJei -PnoJade` (the same scenes without them) |
| `mca-preview.init.gradle` | Minecraft Comes Alive: a story villager (vanilla) beside MCA's humans the mod brought in, a child and a gifted one; checks on the client what each really is ([mca.md](mca.md)) | needs `-Pmca` |
| `mca-effects-preview.init.gradle` | Our effects on MCA's humans, each beside the same effect on a vanilla villager: frozen, a Vibe echo, stunned, gripped, carried, stopped time, supercharged, irradiated, a shapeshifter in both forms, a gift turning one renegade, a meltdown (last: it sets the floor alight) ([mca.md](mca.md)) | needs `-Pmca`; `MCA_EFFECTS PASS/FAIL` lines |
| `client-mods-check.init.gradle` | the mod next to client mods you supply as jars (written for Essential, used for FancyMenu too): title screen, a power in use from the front, first person, the pause menu, the Powers screen ([servers.md](servers.md)) | `-PclientMods=a.jar;b.jar -PcheckMods=essential`; `-PclientConfigs=<folders>` copies config folders in (a modpack's FancyMenu layout); nothing is downloaded |
| `modpack-check.init.gradle` with `tools/modpack-check.py` | not a moddev run: a CurseForge modpack launched in production with our mod as a jar (`ClientModsCheck` in a normal world, then every power and an Eclipse); photographs in `build/modpack-check/screenshots` ([servers.md](servers.md), "Modpacks") | `--no-drill`, `--ragdoll-time` (superflat, a Space-Time player, only ragdolls in stopped and slowed time), `--xmx`, `--game-dir`, `--install`; nothing is downloaded. `--films <ids or all>` plays cutscenes instead and writes down every frame ([servers.md](servers.md), "How smoothly a film plays"); `--perf <save>` measures the pack itself, `--field` tries it all on a force field, `--builds <list>` brings its blocks down as wrecks in the new world (`--again`, `--copy-again`: after a restart). `--without <pattern>`, `--set <file::pattern::new>` and `--jvm=<flag>` change the copy only |
| `hosted-world-check.init.gradle` | not a preview but two clients: a host that publishes its survival world as Essential does and a guest that joins it; each photographs the other flying (started by the server, and by the keys) and gesturing, and samples the other's flight pose every tick ([servers.md](servers.md)) | `-Prole=host`, then `-Prole=guest`; `-Plag=120` on the guest delays its connection |
| `multiplayer-check.init.gradle` | not a preview but two runs: `runServer` (a dedicated server that fires every power at the player who joins) and `runClient` (a client that joins it); photographs the client ([servers.md](servers.md)) | `-PcheckPort=N`; `-PcheckOnly=breach` on the server run for the Vibe breach alone; `-PcheckPlayers=N` (server) with `-PcheckName=<name>` (each extra client) for more players; start the server first |
| `new-ores-preview.init.gradle` | The four ores and what is made of them (`uitest/NewOresPreview`): ores at noon, midnight and in a sealed dark room, the four sets, the Daylight Lamp and One-Way Glass, the Sky Shield's dome growing with its upgrades, Launch Pads (measures how far one and four throw), the four flasks by day and night, a hidden chest, every icon; Eclipse armour's Totality (`-Ponly=totality`); a ring of fire (`-Ponly=ring`): its calendar page, Helixite soaking, its light closing on somebody, bare eyes on the sun this screen draws (add `tools/shaders.init.gradle` to check a pack's), and the armour's own | `NEW_ORES_RESULT PASS/FAIL`; `-Ponly=wall,sets,lamp,shield,pads,flasks,cache,icons` |
| `machines-preview.init.gradle` | Every machine's screen empty, waiting, working and done, the tooltips, JEI's pages for them (it presses the **+** and checks the piece is picked and laid out), the healing pod with somebody hurt in it, and Jade on all seven (`uitest/MachinesPreview`). One list of scenes, each given its own ticks: copy that for any set of screens. The pointer is set in `MouseHandler` itself, because moving the window's cursor tells the game nothing | `MACHINES_RESULT PASS/FAIL`; `-Ponly=pod` for the pod and Jade alone; 45 photographs in about 2 minutes |
| `suit-preview.init.gradle`, `body-preview.init.gradle`, `carry-preview.init.gradle` | protective suits and burnt skin (kept across a change of world, forgotten with a departed body, growing back whole); copies in the suit with a sword (`-PsuitsOnly`: speed afterimages, time ghosts, Arc Step's facade, a temporal echo, Vibe echoes of the player and an armoured zombie; the Eclipse armour dormant and charged, on stands, its totality threads, a cell, a soaked hit, its HUD ring and its Fabricator row); severed limbs and the downed body; carrying | |
| **Trailer** | | |
| `trailer-preview.init.gradle` | Films the trailer's shots (`trailer/Shots`: every power, by firebending, twelve signatures and seven Offense Ultimates, and the story in its own places, `trailer/StoryShots`) as 24 fps frames with motion blur in a normal world at 1920x1080 (see "Filming the trailer" and the trailer skill) | `-Pshots=epicenter,ballista`, `-Pseed`, `-Prate` (ticks a second while filming, 1.5) |
