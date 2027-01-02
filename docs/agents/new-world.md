# The new world: notes for agents

2.0's new world (December 21, 2026): what players see is [the-new-world.md](../the-new-world.md); what is still
planned is [2.0-plan.md](../2.0-plan.md), "Built so far in 2.0". Aerolite, the End's ore that falls with it, has its
own pages: the player's [aerolite.md](../aerolite.md) and the agents' [aerolite.md](aerolite.md) (its code is `aerolite/`).

## Where things are

| Piece | Class |
| --- | --- |
| The three levels | `data/heroesevolved/dimension/new_world.json`, `new_nether.json`, `new_end.json` (vanilla's dimension types and noise) |
| Keys, routing, respawn, the travel bar, sleep, its End's way out, newcomers, the ender chest line | `newworld/NewWorld` |
| Saved records (who crossed, how, the power and Mastery left, the ender chest's contents, the landing, the pieces of the End still to come down) | `newworld/NewWorldData` |
| Every number (landing spacing, fall height, shots, lines, pieces of the End) | `newworld/NewWorldGeometry` |
| Picking a landing: close round the first town (`round`), or in a world without one 1 to 2 km from the others (`pick`) | `newworld/LandingSpots` |
| **Where a world begins** (since January 2027 every new one starts here): marked as it is made, Volume One over in it unseen, everyone who joins falls | `newworld/Beginning` ([below](#where-a-world-begins)), the empty sky `dimension/sky.json` |
| The loading fall: on their back in the sky, seeing nothing clearly, while their game loads the land | `newworld/LoadingGeometry` (its clock, and when it may end), `client/newworld/LoadingFall`, `client/newworld/LoadingWord` (its picture `tools/generate-loading-word.py`), `LandBehindMixin` ([below](#the-loading-fall)) |
| The first town, its lab and the rooms under it, Peter's shop and barn, the way there | `town/FirstTown` and the classes in [its own section](#the-first-town) |
| The crossing itself (strip, stash, drop) | `newworld/Crossing` |
| Adrift in space, the sun struck, the rift | `endgame/hole/DriftGeometry` (every beat and place, shared with the server's timings), `client/hole/DriftFilm` (clock, look, sounds, light), `client/effects/setpiece/DriftArt` (stars, pieces of the End, the rift), `DriftSunArt` (the sun, the beam, the wound, Earth), `SpaceStage` (the stage itself), `client/hole/FloatingArms` (your two hands) |
| The landing picked and its land made while the films play | `newworld/LandingAhead` |
| Anybody else put somewhere nobody has been (the console's buttons and jumps, the freighter's ground) | `newworld/LandFirst` |
| The town's land made, kept and sent for the title's flight | `newworld/TitleLand` (on `story/prologue/FilmChunks`) |
| The fall, the strike, the lines, the pieces of the End | `newworld/Landfall`; client `client/newworld/LandfallClient` (camera, held still, letterbox), art `client/effects/setpiece/LandfallArt` |
| The volume's title after the strike (VOLUME TWO on the ground, over you in the crater, CHAPTER ONE over the first town at dusk) | `newworld/VolumeGeometry` (every time and place, shared), `client/newworld/VolumeTitle` (camera, lettering, the film's own sky), the pictures `tools/generate-volume-title.py`; a showing's crater `meteor/ShownCrater` |
| What the Endborn make of it, after the title: the runner and the First in the ship's throne room | `newworld/ThroneGeometry` (beats, places, lens, lines, shared), `client/newworld/ThroneFilm` (the reel, its Endborn, its sounds), `client/newworld/ThroneSet` (the room), `client/newworld/ThroneStage` (the room, its cast, its black and what is said in it: both scenes' stage), poses `RUNS_IN` and `ENTHRONED` in `EndbornModel`; tests `newworld/ThroneGameTests` ([below](#the-throne-room-scene)) |
| "Too late. One of them knows.": the First feels the first power that wakes | `nights/Felt` (when, for whom, once), `newworld/FeltGeometry` (beats, places, lens, lines, shared), `client/newworld/FeltFilm` (the reel), `newworld/FeltScore` (its music: nothing until every head comes round), pose `FEELS` ([below](#the-second-scene-there)) |
| What the fall burns (half their armor piece by piece, the rest worn down, any radio, and a share of their stacks where the server sets one) | `newworld/Burning` (heights in `NewWorldGeometry.BURN_AT`), art `client/effects/setpiece/BurnArt` (`Piece.LANDFALL_BURN`); kept in `NewWorldData.Crossed.burnt` for `NewWorldAdmin.undo`; config `newWorldBurnsArmor`, `newWorldArmorPercent`, `newWorldArmorLeft`, `newWorldAshPercent` (0), and for a fallen build's chests `newWorldChestAshPercent` (50) |
| Peter and Claire going in (before the players; nothing brings them out yet) | `endgame/Reckoning`, saved as `PeterData.crossed` and `ClaireData.crossed`; `PeterHome.comeBack` and `ClaireHome.comeBack` undo it |
| The hole letting go | `endgame/hole/BlackHole.ready/cross/crossReady`, `client/hole/HeldClient`, `network/CrossReadyPayload` |
| Pieces of the End | `Meteors.endChunk` (a `Meteor.Kind.END`, which falls straight and only speeds up: `MeteorGeometry.position`'s `end`), `Impact.Seat.END` and `Impact.endHeap`; drawn by `MeteorArt` in the End's tint (`Piece.END_CHUNK_IMPACT`) |
| The player's strike | `Meteors.landing` (`Impact.Seat.NONE`, sparing the player; `Piece.LANDFALL_IMPACT`) |
| The pieces of Hiro's blade in its bearer | `endgame/BladeWounds` (standing out of them, until they are up), `worldwalking/SteelHearts` (two hearts, for good), `client/hole/WoundLayer`, `client/SteelHeartsHud`, `tools/generate-steel-hearts.py` |
| The dirt and blood of the fall, for a day | `newworld/Grime` (who, since when, and how much is left), `network/GrimePayload`, `client/newworld/GrimeClient`, drawn by `render/GrimeLayer`, pictures `tools/generate-grime.py`; `grime-preview.init.gradle` |
| Mixins | `SteelHeartsMixin`, `ColorfulHeartsMaxMixin`, `ColorfulHeartsDrawMixin` (client: the bearer's health bar), `LaidFlatBoundsMixin` (client: a body lying flat drawn from as far as a standing one), `NewWorldSeedMixin` (salted seed, or the config file's), `NewWorldPortalFireMixin`, `NewWorldNetherPortalMixin`, `NewWorldEndPortalMixin`, `NewWorldStructuresMixin` (structure sets tagged `heroesevolved:left_out_of_new_world`, and those the config file leaves out), `NewWorldStructureMixin` (one structure of a set that keeps others), `NewWorldTerrainMixin`, `NewWorldFeaturesMixin`, `NewWorldLootMixin`, `MultiNoiseBiomeSourceAccessor`, `LandBelowMixin`, `LandBelowSodiumMixin`, `LandBelowIrisMixin` (client: the land drawn from the top of the fall), `LandBehindMixin` (client: and built while they look up at the sky) |
| The config file (`config/heroesevolved-new-world.toml`: terrain, seed, what generation leaves out) | `newworld/NewWorldSettings` (the file), `newworld/NewWorldGen` (every "does the new world keep this?" answer, the generator swap, spawns, loot, `newworld generation`) |
| Towns: what stands where; the search for a place; streets, lots, lamps, signs | `town/TownPlan` (pure, no blocks), `town/TownStructure`, `town/TownGround`; the buildings are `tools/generate-town-buildings.py` and `tools/generate-more-town-buildings.py` |
| Which of 1.0's events may start in which world | `events/WorldEvent` (the question, `on(level)`), `events/WorldEventSettings` (console rows, `/heroesevolved events`) |
| Volume Two's story: how far it is, who it waits for, what each player does next | `reborn/Reborn` ([reborn.md](reborn.md)) |
| Builds from the old world, of any size ([falling-builds.md](../falling-builds.md)) | `builds/`: `BuildMarking` (corners), `Builds` (saved list), `BuildCopy` (one copy, its blocks in `Cells`), `BuildReader` with `HeldChunks` (reads one a little each tick), `BuildKeeper` (files; copies all again when anyone enters the End), `Salvage` (what may come through), `Wreck` (pure: the pieces), `BuildFalls` (its stages, the strike), `BuildGround` (where, the claim on it, its shape), `SetDown` (the blocks, a little each tick), `BuildGeometry` (its way down, shared with the art), `BuildLook` (what is seen of it, at a grain), `BuildSpread` (where each hangs in space), `BuildSky` (sends them); client `client/effects/setpiece/BuildArt` and `BuildModel`, `client/BuildBoxClient`; tests `builds/BuildGameTests`, `LandingGroundGameTests` (cliffs, level ground, the town), `GreatBuildGameTests` (`-Dheroesevolved.build=512x200` in `_JAVA_OPTIONS` for another size), `builds/BuildsPreview` (`-Pland=cliff` for what holds one up on an edge), `-PcheckOnly=builds` |
| Bringing builds from another world's folder (the admin menu's Import old builds) | `builds/BuildImport` (the looking, the list, bringing), `builds/OldWorld` (reads a folder, never writes it), `builds/OldHomes` (homes nobody marked, from the beds) |
| Relay stations and Noonday (the Bureau of Meridian Survey), the countdown | `outpost/OutpostStructure`, `OutpostGround`, `MeridianGuard`, `Meridian`, `flare/FlareWatch`; the drawings, papers and art are `tools/generate-outposts.py`, `generate-outpost-papers.py`, `generate-outpost-art.py`, their guards' skins `generate-townspeople.py` ([below](#relay-stations-noonday-and-the-countdown)) |
| Guynorman, the masts, the Director, the push; the signs; towns at the end | `turning/`, `flare/FlareSky`, `PowerDip`, `FlareNews`, `town/LastDays`, `town/Observatory` ([below](#turning-the-flare-guynorman-the-masts-the-director-the-push)) |
| Admin | `newworld/NewWorldAdmin`, `NewWorldCommands`, the "newworld" row in `admin/AdminEvents` |
| Tests | `newworld/NewWorldGameTests`, `newworld/NewWorldGenGameTests` (the config file's rules), `endgame/hole/BlackHoleGameTests`; the real client's `endgame/HolePreview` and `endgame/DriftPreview` (space to coming round, two minutes), `cutscene-preview` with `-Pscenes=volume` (the title alone) or `throne` (the scene after it); the dedicated server's `-PcheckOnly=hole` |

## Where a world begins

The user, January 1, 2027: "for where players start, they technically will start from 2.0, falling out of the sky with the loading screen when they
start a new world, and everything happens from there". `newworld/Beginning` marks a world as it is made (`LevelEvent.CreateSpawnPosition`) and
never again, so a world from before stays as it was until an admin asks (`begin`, the menu's "It begins with the fall").

- **Skipping a story means settling its data, not hiding it.** Volume Two's story reads what Volume One left behind (Peter home, Claire freed, the
  hole, time cracked), so `over` writes the end state once, offstage and unpaid. A new thing in Volume Two that reads an old record needs a
  line there.
- **The first minute has nowhere to fall to.** Choosing the first town takes up to 90 s and each landing's ground has to be made. Whoever joins
  hangs in an empty dimension (`SKY`) whose look is the new world's, and `LoadingFall` goes on through the change of world. Nobody hangs longer
  than `LONGEST`.
- **Nothing of the old world is made for nobody:** no spawn chunks, no search for a spawn. Code that runs in the Overworld must not assume
  somebody will ever stand there.
- **Tests and previews switch it off** (`Beginning.byItself(false)`): they set their own stage. To see the real thing, the `beginning` preview.
- **Who carries Hiro's broken sword** in a world nobody had Space-Time in: whoever joins first; the admin menu moves it until it wakes.
- **Volume One's sleeping parts ask `story/VolumeOne.told()` before they begin by themselves,** and nowhere else, so a test or a console button
  still runs them. `-Dheroesevolved.volumeone=true` has a game of yours tell it again.

## Adrift in space

The user (December 21, 2026): "Their point of view will be space for a moment, they're in first person floating around,
then a rift breaks in space with a blinding light, pulling them in. They open their eyes, still in first person to hear
the wind and see the sunny sky"; then, of the sun: "they look over to the sun, and then it shows the beam of powers going
towards it and hitting the sun. But before they can react or anything, they get pulled into ... the rift", and "the sun
in the cinematic should look like the first phase of the solar flare and show the damage."

`HeldClient` starts `DriftFilm` when the island is gone; `EruptionPayload` starts it from the console (and then fades back
to where they stand). Everything is on `DriftGeometry`'s clock, and `NewWorldGameTests` checks that the look is on the
sun when the powers pass, strike and the rift opens, that the rift is behind them until then, and that they face it before
the white. The sun reads `FlareGeometry` and draws `FlareSkyRenderer.wave`, so the sky's flare and the film's are one
look; it is square unless `IrisLink.roundSun()`, and Earth with it (the user: "If the sun is square (no shaders) make the
earth square, too"; `DriftSunArt.block`, in 16 pixels a side). `Landfall` then gives them `NewWorldGeometry.EYES` ticks in their own
eyes, slower and from `EYES_DROP` higher, so the outside fall that follows is exactly what it was.

- **Space sells by what is near.** Stars alone read as a flat backdrop; your own hands, dust going past and blocks of End
  stone turning slowly gave it depth. Keep pieces off the sun's and Earth's lines (`DriftArt` skips those).
- **Hands for a spectator.** The hole holds you as a spectator, whom vanilla gives no hands: `FloatingArms` draws both
  with a hand's own lens, lit by the scene. Keep the shoulder end out of frame at every lens the scene uses.
- **A beam across the sky needs its head timed on the angle, not the distance.** Moving evenly along its line it seemed to
  arrive at once; `DriftGeometry.beam` is a sinh, so the head crosses the view evenly.
- **Damage must stay.** Rings of colour that fade read as a planet (Jupiter); a hole pressed into the mesh with a black
  rim, a white-hot heart, cracks and thrown blocks reads as a wound, and is still there when they are dragged off.
- **The sky's own colours are too pale up close on black.** The sun with `FlareSkyRenderer`'s exact edge colours came out
  peach; its film version is a shade deeper (`FLARE_CORE`, `FLARE_EDGE`).
- **Make the land before they arrive.** From 350 blocks up, land made on arrival came in under them in patches with the
  moon showing through. `LandingAhead` picks the spot as the hole takes them and holds its chunks through the film.
  Anything else that sends somebody across asks `LandingAhead.made(p)` each tick until it is true, and only then crosses them (the console's **Cross
  selected now**, `NewWorldAdmin.cross`, and `AdminJump`): choosing the town and making the ground in one tick stopped a server for 54 seconds, and
  timed out all four on it (the Chapter One check, December 2026).
- **Ask where a structure stands before land is being made, never while.** `level.getChunk(x, z, STRUCTURE_STARTS)` on the server thread goes to the
  back of the queue, behind every chunk a ticket is making: `Finder.nearest` asked for Noonday the tick after the first town was chosen, with
  twenty-one chunks square being made for the landings, and the server stood still for 36 seconds. So `FirstTown.chosen` asks for it first
  (`Noonday.look`) and keeps the answer. Anything new that ticks and wants a structure's place does the same, or asks a chunk that is there.
- **`hasChunk` doesn't mean the chunk is there.** It says yes from the tick a ticket holds it, long before it is made, and whoever then reads a block
  there stops the server until it is. To wait for land, ask `VillageTickets.there`. The crossing (`LandingAhead.made`, which the black hole waits for too),
  Peter's barn and the console's showings of the fall did it wrong.
- **Whoever ends a fall early puts its player on the ground** (`Landfall.endAll`, the console's **Cancel**). It dug the crater and let them go where they
  hung, 350 blocks up: they fell to their deaths, or were kicked for flying once `Airborne`'s five seconds were over.
- **A trip to land nobody has seen goes through `LandFirst`.** Every "Go to" button and jump of the console put people down first and let the server
  make the ground under them: 35 seconds for the freighter's 137 blocks and 48 for the town's street, and everyone on the server was timed out.
  `LandFirst.go(player, level, from, to, action)` does the action at once if the land is made, and otherwise answers that it will and does it once it
  is; a step that is asked again and again (`Stages`) returns `LandFirst.MAKING` until `LandFirst.made`. A film the console
  shows says where it is put on (`Rehearsal.where`), and `Cutscenes.play` waits for that. The freighter herself is only built once
  `made` says so, and has her land made from 220 blocks off. Previews with one player call the `...Now` versions, which stop and wait.
- **Whoever changes worlds stands on nothing** (`Crossing.changedWorld`). Minecraft keeps the place of the block somebody stood on
  (`mainSupportingBlockPos`) and asks the *new* world for it before they first move, which made land at the old world's coordinates, behind everything
  the landings were having made: a minute's stop, and four players timed out.
- **Vanilla draws nothing more than a render distance below the camera** (`SectionOcclusionGraph.getRelativeFrom`), so from
  the top there was only sky beneath: `LandBelowMixin` lifts that while falling. Sodium has its own graph with the same
  rule (`LandBelowSodiumMixin`, on `OcclusionCuller.isWithinRenderDistance`), and a shader pack hazes over whatever is
  farther than the view distance Iris reports (`LandBelowIrisMixin`, on `CameraUniforms.getRenderDistanceInBlocks`). Both
  apply only when that mod is there (`HeroesMixinPlugin.NEEDS`) and fall back to its own limit if it changes. Film it with
  `tools/shaders.init.gradle` as well as without: each of the three hid the land by itself.
- **Sunny is the time, the weather and each level's rain level.** A change of weather fades in over seconds and per level,
  so `NewWorld.sunny` sets the rain levels too, and only when nobody else is there to have their day changed.
- **And the Eclipse.** The next morning could be the Eclipse's own day, which is total soon after `SUNNY`: the first full
  run fell out of a black sky, powers handed out in mid-air. `EclipseService.clearSky` puts one due that day, or on its
  way over the sun, off to the next, powers and all. Anything that moves the clock for a scene must ask it too.
- **Test the way in that players take.** The console's Take showed the drift and Sylar's death didn't: `Inrush` still told
  the client "no film", from when the death's film started the eruption itself. Only the whole scene, filmed end to end
  (`tools/hole-preview.init.gradle`, the multiplayer `hole` step), found it. `BlackHoleGameTests` now reads what the
  client is told.
- **They hang in the sky while their game loads the new world** (seconds on a busy server). `Airborne` excuses anyone in
  `Landfall.falling`, or a dedicated server kicks them for flying, and `Landfall` counts `FALL_MOST` only from when they
  first move (`HANG_MOST`), or they strike the air they hang in.

## How the body falls

`render/FreefallPoseRenderer` (the user, December 21, 2026: "freefalling down in an animation, not just standing"): a
state-driven whole-body pose like Glacier Ride's skater, not a gesture. It turns the body about its middle in
`RenderPlayerEvent.Pre` (inside `PoseBracket`), and `PowerArmPoses.apply` sets the limbs and head from the same `Stance`
(with an `ambient` bit, `1 << 17`, so `BodyMotion` blends it in and out). Three shapes: the tumble out of the hole
(`TUMBLE` ticks, head over heels, windmilling), the spread (pitch 78°, arms out and up, legs apart and lifted, the head up,
the limbs shaking in the wind), the brace (from `BRACE_FROM` blocks over the ground: upright, feet first, forearms across
the face). Everyone who sees them sees it: `LandfallPayload` carries the player's id and goes to them and whoever tracks
them, and `LandfallClient.faller(id)` keeps each fall's start and aim. The shape itself (`shape`, `turn`, `limbs`) is for any body: `client/effects/setpiece/SkyRiftArt` has a story actor fall by it.

## The loading fall

The user (December 24, 2026): "how it looks when a player enters the 2.0 world, (after loading) how they are facing the sky,
falling, seeing their arms in front of them, then they twist around to see the ground… lets have that be the loading screen.
So they would, blink, open their eyes, but they'd be blurry, hearing the wind as they fell. THAT is the new loading screen.
What we have now is bad. Then when the loading is done, it'll be another blink with clear vision, and continue like normal."
What it replaced was a fall through marched clouds with a painted town in a gap ("really high quality clouds then a bad
preview of the city"): **don't bring either back.** `LandfallPayload.LOADING` starts it (plain `FALLING` with its switch off);
`LandfallClient` holds its own clock at 0 while `LoadingFall.on()`, then goes on from `LoadingGeometry.EYES_FROM`.

- **A loading screen that is the scene itself needs no join.** It is the real sky, sun, arms and air, drawn by the game (the
  level is there from the first packet; only its land isn't), with a blur, lids and a word laid over. Taking the blur off
  behind one blink is all the second blink does. A picture of its own has to be matched to every shader pack and hour.
- **One clock for everything that moves,** `LandfallClient.sway`, from the loading fall's first tick to the camera leaving
  their eyes: the look's swaying, the arms' shaking and the air going by. On the eyes' own count, which stands at 0 while it
  loads, the scraps of cloud hung still and nobody seemed to fall.
- **The game builds only the land in view, and they look at the sky.** `LandBehindMixin` gives `LevelRenderer.setupRender` a
  frustum straight down and 110 degrees wide until they roll over (`LoadingFall.down`). It wraps the call, not the method,
  because Sodium replaces the method. If another mod takes the call away nobody asks `down`, and then only the chunks
  themselves are waited for, not their drawing: otherwise everyone would lie there the full minute.
- **When it ends is one pure rule** (`LoadingGeometry.over`): never before `LEAST`, at `ENOUGH` of what `round(age)` asks for
  (less and less as time goes by), and always at `MOST`, which with the blink must stay under the server's own `HANG_MOST`
  or they drop unseen. `FirstTownGameTests.theLoadingFallAlwaysLetsGo` holds all of that.
- **A shut blink means one thing: the land is there.** On a long wait the lids droop (`HEAVY`) but never close.
- **The server's hang had never counted.** The throw reaches the client a tick before the hang does, so they slip a block and
  a half, past the one block `Landfall` allowed: whoever took over 30 seconds to load struck the air they hung in.
  `HANG_SLIP` is 4.
- **They leave their eyes as low as ever:** with less time in them after loading, they fall faster in it (`LoadingGeometry.FALL`).
- **The eclipse is the title's own** (`TitleEclipse.letter`); the letters are a picture with a gap for it. White letters are lost
  on a bright sky: they have a shadow, and stand where the lids' corner is dark.
- **To film it:** `drift-preview` with `-Pframes=1` photographs every tick from the rift's white to the camera leaving them, and
  `cutscene-preview -Pscenes=loading -Pframes=1` the scene alone (the server's ticks fall behind; those are the client's).

## The volume's title

The user (December 21 and 22, 2026): "once the player hits the ground after the black hole, it will be a camera that faces
down, looking at the player laying in the crater they caused. The camera would pan forward slowly, showing 2D flat text on
the ground"; then "the camera will pan to the crater AFTER the title card is shown", "It will pan past the crater, then
look to the sky, reading: CHAPTER ONE / REBORN", and "the chapter text should actually have the solar flared sun in the
background". On December 24: "once our chapter title is shown, instead of looking at the [solar flare], point it at the town.
Where we should see the lighthouse light that goes around from the lab". So it flies on to the first town; the sun is only what it
looks at where there is none by where they struck (`VolumeTitle.town` null: an older world's landings are up to two kilometres off). Everything after the strike waits `VolumeGeometry.TITLE` longer (`Fall.title`; 0 with its switch off).

- **It is the world, never a drawing of it.** The first try kept the landings a kilometre off and drew the far town from its own buildings,
  on likely hills with likely trees. The user, on its pictures: "those screenshots look a little worrying [to] me, are you generating a
  city that's somewhat animated? It would be better if everyone landed near the town where the quests are and the camera panned over to it
  properly". So everyone lands by the town (`LandingSpots.round`), the lens really flies there, and nothing is drawn but the lettering and the lamp's beam.
- **A film's far shot is made of land that is asked for** (`newworld/TitleLand`). A server sends a player what is round *them*, ten chunks
  if it is left as it comes, and the player lies in the crater. So the town is held loaded from before the fall
  (`VillageTickets.hold`), and while the title plays the middle of what they are sent (`FilmChunks.watch`, the Last Day's
  machinery) first stands between the two, then goes along with the lens, `AHEAD` ticks before it, by the same `VolumeGeometry.flown` the lens flies by. At
  twelve chunks or more the crater never leaves it, so nothing has to come back before they wake; on a shorter view it comes back in the dark while they are out cold.
  `NewWorldGameTests.theTownIsSeenAtDusk` walks that for views of 5 to 32 chunks. `first-town-preview -Ponly=fall -Pdistance=N` prints how many of the
  chunks in sight had come at each photograph: all of them, at six, ten and twelve.
- **The land being here isn't the land being drawn.** The game builds only what is in view, and the lens looks straight down until it rises: then the town came
  together house by house, the dome in two halves. So while the title goes to the town, the land is picked for a view of everything under the lens and before
  it (`VolumeTitle.ahead`, through the loading fall's `LandBehindMixin`; Sodium is given the same). Keep the eye where the lens is: Sodium searches outward from it. And
  the game builds only so far round the lens, nearest first, so the town still came last, as the lens got there: what is drawn is centred further on, toward the
  town (`VolumeTitle.drawn`, asked by `CameraSectionsMixin` and `LandBelowMixin`), and is built in the fifteen seconds spent over the ground. (Sodium builds quickly enough without.)
- **The lamp stays under the lettering** (`VolumeGeometry.pitch`): from close to (a short view distance) the dome stood behind CHAPTER ONE. The lettering is hung by
  where the lens looks at that moment and comes up only once it is over the town (`READ`); before that it lay across the first roofs. Come at from the dome's own side
  the dome was half under the picture, so the lamp has a lowest place too. Look at a run from each side of the town: where they land is chance.
- **The sun goes down as the lens turns** (`VolumeTitle.sun`): it is seen under the horizon too, from so high over so little land, and stood cut off in the corner.
- **Where it stops is asked of what the game draws** (`VolumeGeometry.rest`): a part of the render distance short of the town's middle, or its far side
  is in the mist. High enough to look down into the streets: from lower, the first roofs (the hotel's sign, from behind) hid the rest of the town.
- **It clears what it flies over** (`VolumeTitle.climb`), looked at again every tick, because the land under the end of the flight comes only after the title
  has begun: trees and hills on the way bend the flight up in the middle, what stands under its end lifts the end.
- **The hour runs from day to dusk as the lens rises** (`VolumeGeometry.hour`), because the lamp only burns by night and the lettering
  before it was made for day. Nearly all of the change in the light is between the hours 12,300 (`GOLD`) and 12,900: they take the whole of the lens's rise, or
  it is noon in one shot and night a second later (a shader pack goes from gold to dusk within a hundred of them). The lamp's turning is timed so that it looks straight at the lens at `FACES` (`VolumeTitle.lamp`).
- **Slower than feels right while building it.** At 17 seconds the user said: "Make the camera panning and the black-to-white
  transitions a bit slower. Feels rushed". It is 30 now (27 before the town), opening on bare ground ("start on the blank ground, then move up
  to the volume, then the crater, etc.") in one glide that never rests on the title ("It doesnt need to stop on the volume
  name, just keep panning by slow"): fades of 1.5 seconds with a breath of black, eased at both ends (`soft`), and the tilt
  on the pan's own `glide`, whose quickest moment is far slower than a smootherstep's of the same length.
- **Lettering that lies on real land is laid over the block tops and carried down each line of sight**
  (`client/effects/GroundLetters`, which the End's VOLUME ONE uses too; `VolumeGeometry.uv`): from squarely over it, it reads as if flat, whatever the land does, and before and after
  that it breaks over the steps, which is what makes it look painted there. A flat quad would cut into the first hill.
  Paint only what is in sight from there (`Sheet.seen`): a line of sight goes on through a step, so the hidden ground behind
  it was lettered too, and the camera coming up from the other side saw half of POWERLESS twice. Clip it fine, halving only
  along the hidden edge: at an eighth of a block a strip of white still showed under the step.
- **Grass and flowers cut holes in letters laid on the ground.** The mesh is drawn a little smaller and as much nearer the
  lens (`CLEAR`): the same picture from there, over anything two blocks tall.
- **Soft shadows need `getPositionTexShader`.** `getPositionTexColorShader` drops anything fainter than a tenth, and the
  haze behind the letters came out with a hard outline.
- **A sleeping player with no bed always lies with the head to the west,** whatever way they face:
  `getBedOrientation` says `UP`, which vanilla turns into no turn at all. Setting the body's yaw did nothing; turn the
  render (`VolumeTitle.turn`, with `PoseBracket`).
- **The film has its own sky** (`VolumeTitle.sky`): each frame the client's hour is set (with no town to look at, so that the sun stands half way up, east
  or west, whichever is nearer the way the camera is going), and the rain is held off; the server's own hour and weather are
  put back after. The way it faces is the most level, open, snowless ground within a third of a turn of the town, or that sun
  (white letters are lost on snow). The sun is whole over the whole film, from the
  eyes opening ([below](#the-day-the-sun-is-struck)). A
  cloud hole (`ClientCloudHoles.local`) keeps the clouds off the sun, and the sun's place comes from
  `FlareSkyRenderer.sunAt`, which knows a shader pack's tilted path.
- **A body lying flat is a fifth of a block to the game,** so it isn't drawn past 13 to 20 blocks (less with a short render
  distance), nor once its feet are out of view: whoever lay in the crater was gone from the shot, and from anyone watching
  across a field. `LaidFlatBoundsMixin` counts a body we laid flat as its whole length.
- **What the sky shows is one question,** `FlareClient.shown`: a flare that is on, or once the sun is struck `FlareGeometry.WAITING`, always, or nothing.
  WAITING is its light only: the storm and the heat still ask for a countdown. Its wound (`FlareClient.scarred`, `render/StruckSun`) is on it
  before the readings are found too, and its cracks spread as the countdown runs. The server says which with `FlarePayload.Sun`: `QUIET` (whole: not struck yet, or `TURNED`), `SIGNS`, `NEW`.
- **A showing digs a real crater and puts it back block for block** (`ShownCrater`), quietly: no drops, no neighbours told.

## The throne room scene

The user (December 24, 2026): "after the city is shown and the chapter title, it should fade to black and pan over to inside the ship with the Endborn, the camera opening at an Endborn running into the
throne room area of the leader ... (different camera angle) ... The camera would switch to the king". The lines are the user's, word for word (`ThroneGeometry.RUNNER_LINE`, `KING_LINE`). The leader is the
First. The First's line was changed on December 25, 2026, when the user said what mustn't be found out ("that they have powers and awaken them"): *"Find them. Every single one of them, before they find out what
they are."* **Find, not kill:** it is why nobody comes for the first nights. It is a hint, so nobody in the game explains it.

- **It is one player's own film, on their own clock,** so nobody waits for anybody. `LandfallClient` plays it when the title's last black is up (or the strike's, with the title off) and the server
  (`Landfall`) keeps them down for `Fall.throne` longer, exactly as it does for `Fall.title`. The length goes with the strike (`LandfallPayload.throne`), so a switch changed in between can't split the two.
  Skipping shortens it on both sides (`throneSkipped`, `FilmSkippedPayload`, `Landfall.skipped`). Leaving, dying or the console's stop end it through `LandfallClient.stop`.
- **The set is the ship's own drawing, put up on this client alone** (`ThroneSet`): the ship may be 850 blocks off and not built yet. It reads the blueprint's cells (`Blueprint.state`) and sets them as real client
  blocks over the crater, as high as the world goes, while the screen is black. Real blocks are lit, shaded and drawn by the game, shader packs included; the camera has the world drawn round it wherever
  it is (`CameraSectionsMixin`). Only cells that touch something see-through are set, a dark shell closes the cut ends, and `Blocks.LIGHT` cells (`LIGHTS`) are the film's lamps.
- **Chunks come and go under a client's own blocks.** The server sends the crater's chunks again after a view of somewhere else, and a chunk sent again has none of ours in it. `ThroneSet.stand` looks at one
  block of each chunk every tick and puts back what is gone; the picture stays black until all of it stands (`stands`).
- **The Endborn in it are real entities of this client's,** with ids below nothing, moved by the film's clock after the level has ticked: old place first, then the new one, or they jump. Their own tick turns
  the body after the head, so it is set each time. They speak through `DialogueScreen.receive`, with a `STAND_INS` entry so the box finds the face.
- **Both scenes stand on `ThroneStage`:** it puts the room up, keeps the cast (`add`, `put`), the black (`black`), and what is said and heard (`first`, `here`). A third scene there is a list of beats and a lens on it.
- **A run is drawn from how far it has come, not from time** (`runsIn` reads `ThroneGeometry.run`): the feet stay where they land, at any speed, and the steps are heard as they do.
- **Ask the blueprint what the lens and the actors go through.** The first runner began on the far side of the gantry's rail, in the air over the hold, and the photographs didn't show it. The test walks the lens
  and the runner through the drawing, tick by tick, and checks that each shot sees who it is of. It found it at once.
- **A dark figure needs something light behind it.** The First, in black on a black seat before a black wall, was two eyes. The wall behind the seat became a disc of pearlescent froglight, and the seat's horns and
  the First are cut out of it. It is the ship's wall, so the hall reads the same when they walk in.
- **Over a shoulder, the shoulder is most of the picture.** With the lens at the height of the head, the head and an arm hid the runner. A little above it, looking down past it, shows both.

### The second scene there

The user (December 25, 2026) said yes to it: when a power wakes, the Endborn feel it, *"Too late. One of them knows,"* and the first attack comes that night ([reborn.md](reborn.md#the-nights) has the night's order).

- **It plays over wherever they stand,** so nobody is moved: this player's own eyes go dark (`CLOSES`), the hall is put up in the black, and they come back at the end (`OPENS`). The server keeps the clock (`Felt`, `GirdersPayload.FELT`)
  and lets nothing hurt them.
- **One gesture carries it:** nobody moves for two and a half seconds, then every head comes round to the lens in the same tick, arms flung out by it. All but the First's, which looks up only to say the last of it. A head goes at most 70 degrees
  round, so everybody stands side-on to the lens, and nobody has to turn a body.
- **Whoever stands nearest the lens leaves the picture first.** The arms go wide with the turn, and at the edge of a narrow screen only a sleeve was left. `ThroneGameTests` asks for each of them at each tick, on a screen half again as wide as it is high.

## How they come round

The user (December 21, 2026): "on the ground with their eyes slowly blinking, vision blurry, trying to open. Similar
to how we've done in the past." It is the Last Day's and overexertion's daze, `client/DazeView`, started by
`DazeView.comeRound(DOWN, OUT_COLD)`: no screaming while out cold, no ringing, and the chat (the narrator's lines) stays
on screen over the eyelids. The server lays the body flat (`setForcedPose(SLEEPING)`, shown to everyone by
`motion/LaidFlat`) from the strike, so the film's crater shot already has them sprawled in it, and holds it flat until
`SAFE_AFTER` (`AFTER + DOWN`), which is also how long nothing hurts them. The client lays its own body flat for the film
(a client works out its own player's pose) and starts the daze as the film ends, on its own clock. Two ticks before, the
server turns them to face the first piece of the End, and that piece comes in from beyond it (`Meteors.endChunk` with an
azimuth, `Landfall.first`), so they get up facing it as it comes down (it starts only 18 to 31 degrees up, below a
view lying on your back). A quiet come-round looks up at 80 degrees, not the Last Day's 68: from a crater's floor, with
the eyes 0.2 blocks up, the Last Day's angle saw nothing but crater wall.

The hole preview photographs every beat: `19` and `19a` in their own eyes, `19b` from above the crater as anyone nearby
sees them (`DazeView.clearSight` turns off the lids, the blur and the steered lens for that one shot), `19c` on their
feet, `20` the first piece coming down over their shoulder, then `21` and `21a` at the piece's heap (the preview walks
them over to it, since it lands 140 to 420 blocks off, past what the client has loaded).

## The day the sun is struck

The user (December 24, 2026): "When we fall, we will see the sun normally. The whole premise is that the black hole took us back in time just a little bit
when we came out ... When Lily is giving us the tour ... we hear a very loud explosion. Everyone looks to the sky and sees the sun getting hit by that energy
wave from us as the players", and then "the earth shakes". (This takes back the struck sun over the fall, the title and the first day, which the same user had asked for on December 22.) The film
in space stays as it was.

| What | Where |
| --- | --- |
| Has it been struck? | `FlareWatch.struck(server)`: the story's (`Reborn.from(GIRDERS)`, or the scene past its blow), a flag of its own where there is no story, or a countdown. Everything that has a word or a light about the sun asks it: `FlareSky`, `FlareNews.Stage.QUIET`, the Navigator's book, and chests (`heroesevolved:sun_struck`, `flare/SunStruck`) |
| The blow: when, for whom, what is left | `flare/SunStrike` (server) and `SunStrikePayload`; every tick and length in `StrikeGeometry`, counted from the bang |
| How it looks | `render/StrikeSky` (the light going over, the dimming, the flash), `render/FlareSkyRenderer` and `StruckSun` with how far it is torn, `client/StrikeClient` (clock, sounds, shaking) |
| The scene it is part of | `reborn/Girders`, in the first town ([reborn.md](reborn.md)); its film finds its own hour with `client/FilmSky` |
| Its sounds | `sun.bang`, `sun.struck`, `sun.quake`: `tools/generate-sun-strike-audio.py` |
| The console | "Strike the sun", "Make the sun whole"; `/heroesevolved meridian sun strike\|whole` |

- **Nobody may know of it before it happens.** Anything new that anybody says, writes or hides in a chest about the sun goes under `struck`. A chest is filled as it is first opened, so
  a relay station found on the first day has only a quiet log in it. `TurningGameTests.nobodySaysMoreThanTheyKnow` and `OutpostGameTests` read every line both ways.
- **Nobody ever says that the light was the players'** (the user's answer). The Endborn saw it from space, came down years before it and have it on their chart; whose it was the Navigator doesn't know.
- **It is a line in the sky, not a thing in the world.** The light is as far off as the sun, so it is drawn in the sky pass, in heights along one straight line past the eye: nothing in the world is ever behind it, and
  no render distance or shader pack's fog cuts it off.
- **In the story it hasn't happened until the iron is down.** `Girders.struck` says so while the scene plays; broken off, `SunStrike.stop` gives everybody a whole sun back, and it starts over. `SunStrike.begin(..., byItself)`
  is only for worlds with no story, and the console.

## Relay stations, Noonday and the countdown

The user (December 21, 2026): lonely relay stations with findings of a solar flare and orders to keep it secret; a
government facility whose readings really start the countdown, seen by the finder's whole team, which is also when the
towns learn of it. The Bureau of Meridian Survey, its look and Noonday are Claude's picks, open to change. Player page:
[meridian.md](../meridian.md). Tests: `outpost/OutpostGameTests`, `flare/FlareWatchGameTests`. Photographs:
`outpost-preview.init.gradle` (the drawings), the same with `-Pwild` (real generated ones and the countdown).

- **Before the countdown nobody may say a flare is coming.** Townspeople, police, the radio and any NPC ask
  `FlareWatch.revealed(server)` before a line that does; only the Bureau's papers name it. Nothing starts it but
  `FlareWatch.found` (a player with *The Noonday Readings*, from `StoryDiscoveries.found`) and the console: no fallback.
- **It is calendar time** (`System.currentTimeMillis`), not game time: it runs with the server off. The client counts by
  its own clock from the milliseconds left, so the two computers' clocks need not agree. `SolarFlare` is the old world's
  flare on the world's clock; don't mix the two. Both feed one question, `flare/FlareSky.over(level)`: it is all that the
  storm, the heat, the land and the sky's drawing ask.
- **Nobody there may have heard of the old world,** the papers too: `OutpostGameTests` reads every page for the Company,
  Sylar, the Eclipse, Primatech and Odessa.
- **One structure type, driven by its JSON** (`templates`, `ground_layer`, `high_ground`, `uneven`): another lonely place
  is a drawing, a structure JSON and a line in the `outposts` set, no Java. They share one set so two never overlap, and its
  `exclusion_zone` keeps them clear of towns.
- **A drawing with floors below ground** has its ground layer partway up (`anchor`): the piece's `groundLevelDelta` is that
  layer plus one. A place that would go through the bottom of the world refuses, so the flat test world never has a
  Noonday.
- **Audit the drawing, not the photograph.** Noonday photographed well with a back door opening onto a buttress, dish arms
  a block short of the mast and a bowl whose rings touched only at their corners. `OutpostAudit` walks each one from its
  gate (doors, ladders, hatches) and found them all.
- **Test names are the bare method name.** A test called the same as another class's is dropped without a word, and the run
  still says PASSED: compare "picked" with the number of tests named.
- **Guards** (`MeridianGuard`) are not `CompanyAgentEntity`s, so nobody they beat is carried off. `Meridian` alone decides
  whom they are after.
- **The chunks next door go on digging after the building stands.** Their veins run through raw stone, andesite, granite,
  diorite, tuff and deepslate (nine holes in a courtyard), and their lava lakes through any wall. So the generator refuses
  raw stone, and `OutpostGround.tidy`, which every later chunk runs, puts back whatever is drawn underground.
- **Cut a tree's leaves with its trunk** (`OutpostGround.shed`). Leaves left to fall by themselves are plates hanging in the
  air for the first minutes, just when someone arrives. Nothing falls round a spectator, so a preview that waits for it
  needs its player in creative.
- **Straight banks round a lonely place are a step pyramid.** A town's streets hide its banks; `OutpostGround` eases the land
  in round the corners with a slope that wanders. A ground piece's box starts at the first air over the ground (`minY + 1`),
  or `beard_thin` raises its own flat table round it first.
- **A structure's first random number is spent already.** Its set draws the same one to choose between its structures, so the
  first choice made with it is lopsided (two tidy stations in three). Throw one away (`context.random().nextInt()`).
- **A search that asks the terrain is dear:** over a millisecond a column. `OutpostStructure` reads five (corners and
  middle) after its coarse look; with nine, a chest with a map took two seconds to open.
- **A map in a chest is found when the chest is opened,** on the server thread: keep its `search_radius` small (10 regions),
  because a search that finds nothing reads every region in it.

## Turning the flare: Guynorman, the masts, the Director, the push

**Since December 23, 2026 the Director is fought at the end of Volume Two's Chapter One** ([reborn.md](reborn.md#the-ending), `reborn/Yard`), before any mast is turned. `NoonFight.Why`
says which fight it is: `STORY` (the yard), `TURNING` (the ring, a world without the story) or `AGAIN` (with the Glass). Once he is beaten the ring goes straight to the push. Guynorman,
or what he has made of himself, may be the last fight here: likely, not settled.

The user (December 21, 2026): Guynorman alive, a scientist who helps and doesn't know everything; the Bureau's leader
is the last fight; two of the new power sets stop the flare together. The Director's name (Ambrose Pell), look and moves,
every line and every number are Claude's picks. Player page: [the-director.md](../the-director.md). Code: `turning/`
(`Neighbour` Guynorman and Theresa, `Masts` and `MastSocket`, `Turning` the ring and who is told, `NoonFight` the stages, `NoonMoves`,
`NoonGeometry` every place and number, `NoonMirror`, `TurningData` what is remembered), `flare/FlareSky`, `PowerDip` (things
faltering), `FlareNews` (what anyone says at each stage), `town/LastDays`. Tests: `turning/TurningGameTests`,
`town/TownPeople.lastDays`. Photographs: `noon-preview.init.gradle`. What the fight taught is in the bosses skill's
[built-bosses.md](../../.claude/skills/minecraft-bosses/references/built-bosses.md), "The Director at Noonday".

- **One table says what people know.** `FlareNews.stage` (QUIET, before the sun is struck; SIGNS, WEEKS, WEEK, DAYS, LAST_DAY, HIT, TURNED) is asked by the radio, the
  street, the shops, Guynorman and `LastDays`. `TurningGameTests.nobodySaysMoreThanTheyKnow` reads every line of every
  stage: no "flare" before the readings are found, and nothing of the old world ever.
- **Aurora and Sunborn are asked for by id,** never by class: the push must work in a world without
  either (any power fills a ring, theirs three times over).
- **A brownout is `GridDisruption.brownout`,** a field that stops machines, Create and redstone and gives them back as they
  were. The lamps only look low, on the screens of whoever is near: no block changes.
- **A mast wants Forge Energy, then powers** (the user, December 23, 2026: "RF first, a spot to plug in something, plus the
  powers"). `MastSocket` is the bottom block of the mast's riser and the place `Masts.foot` names, so the drawing, the story
  and the cable all mean the same block; `OutpostGameTests` looks for it there however the station is turned. `Masts.socket` puts
  one into a station built before there were any. It answers NeoForge's block energy capability and nothing else, so no tech
  mod is named; the crank and lightning go into the same battery, so no world can be stuck. **Only powers fill the coil:** the
  crank used to, and no longer does. What climbs the mast is drawn from the block entity's own update tag
  (`NoonArt.climb`): no packet of ours, and nothing to keep in step.
- **A lifelong flag is named by a constant** (`NoonFight.GLASS_FLAG`): `verify-skill-content.py` reads any
  `has(..., "text")` as a skill lookup, and fails on one no skill tree has.
- **The first night is drawn like any other** (`FlareGeometry.signs`): hashing night 0 gave exactly 0, so everyone's first
  aurora in the new world was the faintest there is. Hash `night + 1`, and look at day 0 in the photographs.
- **What a town loses at the end is noted, not guessed** (`LastDays`, saved): which houses are boarded and which shops are
  broken, so that afterwards exactly those are mended, by the town's own builders. It works a pane at a time, never within
  12 blocks of a player, never in a building anyone has built in, and never without `mobGriefing`.
  A building leaves the list only once it is seen to be mended: a town is wider than what is loaded round whoever comes home to it,
  and houses struck off all at once stayed boarded up for good. Anything done to a whole town goes by the same rule.
- **The new world only borrows the clock.** `setDayTime` on its level does nothing; set it on the server's `overworld()`.

## Towns

The user (December 21, 2026): no huge skyscraper cities, proper towns tied into village growth, a town hall that holds
the signs. December 28, 2026, on the board that stood in the middle of its lobby: "Instead of these up on the same
banner, have them up on the sides in the town hall", so they hang on its walls (`Projects.Board.walls`).
Player page: [the-new-world.md](../the-new-world.md#towns). Tests: `TownGameTests`, `village/TownVillage`.
Photographs: `town-preview.init.gradle`; a building by itself, on a street in a flat world, `town-buildings-preview.init.gradle`.

- **Plan first, in the town's own frame.** `TownPlan` decides every street, lot and building from heights alone and is
  turned at the end, so tests draw dozens of towns without a world. It is saved in the structure's `TownGround` piece
  (`TownStructure.planAt(level, pos)` reads it back), so the hall, the welcome signs and the empty lots are found from the
  plan, never by searching blocks.
- **One town is one structure:** every piece must stay within 8 chunks of its start, or chunks further off never see it.
  Main street runs 88 blocks each way at most, a side street 72.
- **Asking the real height of land is dear** (`getFirstFreeHeight`, about 1.5 ms a column; a town needs hundreds). A
  first version froze the server 1 to 2 seconds a search. `TownStructure` tries up to six spots on a **rough** height (the
  density function without jaggedness, about 0.05 ms, right on average but off by more than 5 blocks in one column of
  eleven), and asks for real heights only where the rough plan fits, twice at most. About 50 ms a try, 460 ms at worst.
  `/locate` tries many cells in a row and takes a second or so.
- **One bad column is not a cliff.** A cave's mouth or a lone crag inside the footprint used to refuse a good place:
  the plan leaves out the two highest and two lowest heights in the middle, and a street runs on over a single hole.
- **Towns generate in the step after trees** (`top_layer_modification`), so a town clears the trees standing where it
  goes. Snow comes later in the same step, so streets of slabs stay bare in snowy land; that is accepted.
- **The next chunk's trees grow into a finished town.** Chunks are decorated one after another, and a tree leans up to 6
  blocks out of its own. In a dark forest a trunk stood in main street and another floated over the diner. Each chunk's turn
  also cuts wild logs, leaves, vines and giant mushrooms 6 blocks past its edges (`TownGround.prune`), sparing the street
  trees and any log that is part of a building's own design.
- **Everything a town places must be safe on a worker thread** and stay in its chunk's reach: `CityCanvas` takes any
  `WorldGenLevel`, and `Blueprint`'s cache is a concurrent map because `prune` reads it from generation threads.
- **A set that belongs to the new world alone** goes in the tag `heroesevolved:only_in_new_world` (structure sets), the
  opposite of `left_out_of_new_world`; `NewWorldStructuresMixin` reads both.
- **Two generators draw the buildings.** `generate-town-buildings.py` has the kit and the first ones;
  `generate-more-town-buildings.py` (Jay, December 28, 2026: "add on to the builds you find in towns/cities", to a
  friend's guides, [create-schematics.md](create-schematics.md)) adds twelve with an outline each: bakery, fire station,
  library, school, clinic, park, windmill, railway halt, turret houses, thatched cottage, stacked flats. **Draw the next
  one there,** on its `Lot`: `front`, `flank` and `room` take rows of letters, `roof_z` and `roof_x` close the rake under a
  gable's overhang, `octagon`, `edge_of` and `cone` do round things, `pot_on` smokes a chimney. A new building needs a
  `Design` in a list of `TownPlan` (and in `designs()`, which the tests walk), a line in `Projects.townPlans` if a town may
  build it on a 15 by 17 lot, and for a new shop a `Trade`, its `goods` and a row in `KEEPERS` (`tools/blueprint.py`).
  Never a bell block: a town's people gather at the one on its green.
  Run `BlueprintPlacementGameTests` as well as `TownGameTests`: it finds a block its neighbours change (a note block on
  planks is `note_block[instrument=bass]`).
- **`Town.shapes` misses the corners of stairs that stand the right way up** (it asks for a state's defaults without the
  namespace), so the first buildings' hipped roofs are written with straight corners. `Lot.shapes` has it right.
- **What no two towns share is `TownPlan.CIVIC`:** three of the five go into the deck past the crossings, with any shop
  that found no room between them.
- **People come from the templates:** each building's blueprint marks its residents (`people(bp)` in
  `tools/blueprint.py`: `@villager`, `@keeper:<trade>`, `@officer`). Count them when adding a building: the first towns
  held 77 people and were too busy to run.
- **Check a town by walking it, not by looking.** `TownAudit` (test code) floods every placed town from main street and
  lists what it can't reach, rooms too dark, blocks that aren't as drawn, blocked or hollow streets, and cliffs or water
  left at the edges. It found 240 to 290 faults in towns that photographed well. `HEROES_TOWNS=6` walks six real ones.
  Run it after any change to a building, a street or the ground.
- **A town grows by lanes** (`TownPlan.grown`, `town/TownLanes`): when no lot is empty, a new street opens off an old one
  where the real heights allow, clear of every lot, building and player's block, and `Rebuild.street` lays it. The grown
  plan is saved per town and `TownStructure.planAt` answers with it, so everything that asks for lots sees the new ones.
  Nothing builds on a lane's lots until it is down (`Rebuild.laying`). About three real towns in four have room for one;
  the walk with `HEROES_TOWNS` prints it. A lane opens where `laneMouth` kept a gap when the town was drawn, so a change
  to where lots go must keep that gap.
- **No wild tree stands within `TownGround.TREES` of a street or lot.** Only two blocks round each were cleared once, so a
  tree between two lots was left as a slab of leaves a block thick. Leaves cut off further out get a block tick, so they
  fall as vanilla's do. The audit flags any tree left.
- **Five blocks between two level places are all level** (`TownGround.beside`): the middle one was left to the land, a ditch
  a block wide. The audit flags those too.
- **MCA swaps a placed town's people one a tick,** so a test that places a town and looks at once sees nobody: call
  `McaCompatGameTests.arrive` first. A test's own villager goes in through `Villagers.enter`, or the test hits a removed body.
- **`Growth.surface` looks through the air under branches.** It stopped at the first air under a log, so a bough over a
  field made it "not ground", and half the towns (and any village by an oak wood) found no room to build.
- **Anything a town builds outside its lots needs its ground kept in `TownPlan.free`.** The WELCOME signs stand just past
  main street's last lot, and nothing kept that ground, so where main street was short a side street's house reached it and
  the sign's post was built through its corner. It depends on how a town is drawn, so the walk test failed only now and
  then. `TownPlan.signs` keeps it now, for lanes laid later too, and `TownGameTests.plansFitTogetherOnAnyLand` draws sixty
  towns with a short main street to check.
- **Lots, buildings and turns:** a building fills its lot exactly, facing its street. Ask `TownPlan.turn(lot)` and
  `origin(lot)`; `Site.corner(size)` seats a building the town adds later on an empty lot.

### Its people: talk, shops, police

The user (December 21, 2026): citizens use the dialogue box "like Peter and Claire have", over villager trading and over
MCA; real shops with someone in them; police with TaCZ guns ("or is that too far"). Tests: `town/TownPeople` (in the
placed town), `TownLawGameTests`, `McaCompatGameTests`. Photographs: `town-preview.init.gradle`, the `p-*` shots.

- **`TownTalk` answers `EntityInteract` at LOW priority,** after everything else a player can do to someone (a favour, a
  syringe, a touch power) and before their own menu. One handler covers vanilla and MCA, because `McaLink.usedAt` posts
  that event first. A reply opens the villager's own menu by calling `interactAt`, then `interact`, on them directly: the
  entity's own methods post no event, so it can't loop. Something that must act on a townsperson from the hand goes in
  `TownTalk.meant`.
- **A menu opened by a reply opens in `onEnd`,** once the box has shut, or the close packet shuts the menu.
- **What someone says is a pick from their UUID and the day** (`Chat.pick`), never `level.random`: asking twice in a
  day gives the same answer. Nobody there may know of Sylar, the explosion, the Company or what an Eclipse gives.
- **A keeper is a tag, not saved data** (`Shops.TAG` + trade): MCA's swap copies tags, name, job and trades to a new
  body, and loses the UUID and persistent data. Their goods are the villager's own offers, so any way of trading shows
  them; the client's `MerchantMenu` also needs a real entity behind it. Ask `Shops.trade(villager)` before giving a
  villager other work (mayor, crews, moving away).
- **A villager with a trade must carry `Offers` in its template,** even empty (`people(bp)` writes them). Without them
  `Villager.addAdditionalSaveData` thinks trades up while the chunk is saved on a generation thread; a cartographer's
  treasure map then searches for a structure, asks the server thread for a chunk, and the game freezes for good. Game
  tests place towns on the server thread and never saw it; the photograph run did.
  `TownLawGameTests.nobodyThinksUpTheirTradesWhileTheWorldIsMade` guards it. When a preview hangs, read
  `jstack <pid>`: the worker inside `ServerChunkCache.getChunk` is the culprit.
  But Minecraft doesn't save empty offers, so the drawing's are gone by the time the chunk is first read back, and a post
  office's keeper made up a sea chart after all: 60 seconds' stop for four people on their way down. `Shops.joined` says it again
  for every keeper whose shelves were never filled.
- **Keepers are held at the counter by `WALK_TARGET`, set before the world ticks** (`ServerTickEvent.Pre`), so their
  brain's own idea of where to go never gets a step. It works on MCA's brains, too.
- **A post is filled only when the whole town's entities are loaded** (`Shops.vacant`), and a day after it was found
  empty. Otherwise a keeper in an unloaded chunk would be replaced, and then there would be two.
- **A town reaches out to its streets from the moment it is remembered** (`VillageMemory.rememberApart` measures it).
  With only the usual 64 blocks, shops at the ends of main street had no members to keep them.
- **Officers** (`PoliceOfficerEntity`) are mobs of ours, never villagers, so nothing trades with them or turns them.
  `Police` alone decides whom they go after (`protects`, `hostile`, `wanted`, `dangerous`). They get their guns on their
  first tick, since a new town's are created on a generation thread. A killing blow is heard twice, as harm and then as
  a death, so `Police.struck` counts the death as one more, not two (three in all brought the guns out at once). `Holstered` and `HolsterLayer` draw the gun on the
  hip for them and for the Company's agents.

## The first town

Volume Two, Chapter One, step 2 (December 22, 2026; the plan is `docs/volume-two-chapter-one.md`). Everyone lands round one
town that has everything the story needs. Player page: [the-new-world.md](../the-new-world.md#the-town-with-the-white-dome).
Tests: `FirstTownGameTests` (`HEROES_SEEDS=100` for more worlds). Photographs: `first-town-preview.init.gradle`.

| Piece | Class |
| --- | --- |
| Which town; when it is chosen; what is kept (`heroesevolved_first_town`: plan, barn, found, who has arrived) | `town/FirstTown` |
| What it must have, the lots it holds, the way out | `town/TownPlan`: `STORY`, `LAB`, `STORE`, `held(SITE)`, `stage`, `wayOut`, `edge()`, `complete()` |
| The lab: lamp, map table, cat, night light, every place in one class | `town/LabGeometry`; drawing `town/landmarks/lab` |
| The sealed rooms under it | `town/Downstairs`, drawing `town/below/lab`, `VeiledChunkMixin`, `VeiledUpdateMixin`, `VeiledEntityMixin`, `dungeon/Sealed.Area` |
| The kitchen wall whole, broken and patched | `town/LabWall`, drawings `lab_hole`, `lab_hole_patched` |
| What is kept for the story: nobody lives or works in the lab or the shop, the shop's lock, the yard behind the kitchen | `town/Kept` |
| Peter's barn, its wheat and the way to it | `town/Barn`, drawing `town/outside/barn` |
| The way there: the line, the tracker, who has arrived; the lamp's beam and the light between the boards; the cat | `town/TownAhead`, `TownAheadPayload`, `client/town/FirstTownClient`, `client/effects/setpiece/LampArt`, `town/LabCat` |
| Admin | `town/FirstTownAdmin` (the "First town" row and `/heroesevolved firsttown`) |

- **Chosen, not built.** A search on another thread asks the generator alone for places it would have tried a town anyway,
  and keeps the first whose plan is `complete()`. `FirstTown.pinned` hands that plan to `TownStructure` when the world comes
  to that chunk, so the town generates like any other. It runs while the players are in space (`LandingAhead`) and holds
  up the first fall 20 seconds at most (`await`), then hands over the best it has (a town with no field for the barn); if it
  has found nothing everyone lands by the old rule.
- **Older worlds have none, on purpose.** `FirstTown.wanted` is false once anyone has landed or Guynorman has a home:
  nobody's known town changes, landings go by the old rule, he lives where he did (or in the first observatory anyone
  comes near), and `plan`, `bell`, `sealed` are null and `marked` empty. **Every later step of the chapter must ask
  `FirstTown.plan(world) != null` first** and decide what an older world does.
- **A building's cellar is its own drawing, placed `Downstairs.DEEP` blocks lower** (`TownGround.Kind.BELOW`). It is dug
  after ore, geodes and caves, so it may use no block those replace, and `Downstairs.under` finds it from the plan.
- **Sealed means three things, each in one place:** `Sealed` (nothing changes a block of it, whoever asks),
  `Downstairs.keepOut` (whoever gets in by any power is put back where they stood), and the veil (chunks and block
  updates are sent to clients with rock where the rooms are, and the pictures on their walls aren't sent at all, so no
  map, x-ray or Jade sees them). A new power that
  moves people needs nothing: it is checked every tick. `FirstTown.found(world, true)` opens all three (Chapter Two).
- **The wall is the one part of the lab a later step changes.** `LabWall.set(world, HOLE | PATCHED | WHOLE)` re-places the
  stretch from the lab's own drawing first, so any state can follow any other; the rooms below stay sealed in all three.
  `LabWall.show(player, state)` changes it on one player's screen only (a showing); null puts back what is there.
- **The picture house goes up on the held lot once somebody is near** (`town/PictureHouse`), standing until the girders fall, then the
  drawing with the iron in the street. `PictureHouse.spot(world).at(x, y, z)` turns the drawing's cells into places in the world.
- **A bed or a workplace in a building kept empty is somebody's by nightfall.** Barrels, a grindstone and a composter are
  places of work to a villager: a smith had moved into Peter's shop within a minute. `Kept` takes every one of them in the lab
  and the shop, and makes whoever had one forget it. The shop's doors stay locked until `FirstTown.openShop(world, true)`,
  which the step that puts Peter in it must call.
- **Behind the kitchen wall is sky:** the plan puts no lot there, and `Kept.yard` fells the trees 40 blocks out, once.
- **The barn is separate** (`Barn.spot` returning null leaves it out): the user hadn't confirmed it. It is put up by its
  own step on finished land, on the first side past the last lamp that is dry, gentle and in sight of the dome. The field round it is
  worn down to a shallow dish, never steeper than one in three, and sown with wheat on any solid ground (it once kept
  whatever slope it found, and the barn stood in a trench). A world can still have none (24 of 24 tried had one), and whatever is filmed there must do without it
  (`FirstTown.barn` null). Trees between its door and the dome are felled for 110 blocks (`Spot.toward`).
- **The way out can be run without a jump:** the road's last row is a half step, and `Barn.way` goes on from the lamp, 18
  blocks straight and then for the barn (`Spot.bend`), felled, cleared of pumpkins and boulders (`LYING`: they count as
  ground to a heightmap, so a patch of them became a ring of steps), lone humps cut, banked where the land drops, a slab
  wherever it climbs. Each level of it is at least two blocks long (`Barn.highestNear`): with a rise on every block, each
  half step led straight onto the next one, a whole block up. Where there is no barn it ends at the lamp.
- **A lava pool can open in a town after it is laid.** Vanilla's lakes are dug before the town in their own chunk, but a
  pool reaches fifteen blocks into the chunks to the south and east, which may be finished already, and the ground's
  "leave a shore alone" rule took lava for water. `NewWorldGen.clearOfTowns` refuses any `LakeFeature` that could reach a
  town, the barn, its field or the way there (`TownStructure.lakeReaches`, asked from `NewWorldFeaturesMixin`), and
  `TownGround.column` fills in lava it still finds (another mod's). `TownAudit` flags any within nine blocks.
- **A share that must be kept is measured on what stands, not on the plan.** "A third comes" (`builds/Wreck`) was a third of what
  *could* come, capped at 11,000 blocks: real falls left 33% of a house, 23% of a keep and 16% of a house with a leaf roof. Now that at
  least half must survive (the user, December 23, 2026), `Wreck.coming` counts against every block built, no cap cuts the big
  piece, and `BuildGameTests.atLeastHalfOfEveryBuildStandsAfterTheFall` drops five builds for real and counts them where they lie. The
  big piece is grown outward from its heart; taking the nearest N blocks and keeping the joined ones lost whole houses out of a
  box with several.
- **A config default that changes needs a new key.** `ashPercent` became `packAshPercent` and `chestAshPercent`: every config
  file already written says 80 and would have kept it.
- **Nothing crashes on it:** `FirstTown.near` keeps old builds (`BuildFalls`) off the town, the barn and the way between, their whole
  wreck and `BuildGround.TOWN_BESIDE` more (it may lie at nobody's door), and `BuildGround.takes` off every player's home (`PlayerHomes`, 24). `CrashSite.near` keeps them off Chapter Two's
  crash, and that is never chosen where one lies.
- **Nothing is begun in the wheat:** the barn stands 150 to 250 blocks past the last lamp and is no part of the town's structure, so the sets'
  own distances (`exclusion_zone`, ten chunks) don't know of it, and a relay station could stand in the corner of the wheat (one of six barns measured). A structure of ours that
  generates by itself asks `FirstTown.barnMeets` of the ground it would take, as `OutpostStructure` and `TownStructure` do.
- **A lighthouse is seen past the edge of the drawn world** by drawing it nearer and as much smaller
  (`LampArt`, as `NoonArt` does), and wider the farther off it is, or it would be thinner than a dot. The street lamps are
  too (`TownGround.lamps`, sent in `TownAheadPayload`), each fading in where its own lantern is lost to sight: at the usual
  view distance the town itself is not drawn from the barn.
- **A soft light can't lie on a floor.** `Radiance`'s shapes fade out over half a block in front of whatever is behind them, so
  threads a finger over the boards were never seen. Lay light with `Radiance.lamp`, and draw what must hug a surface plain
  (`Canvas.ribbon` in the glow pass): `LampArt.boards`.

### Named markers for later steps

`FirstTown.marked(world, "name")` gives their places in the world. They are cells of the drawings
(`'<block> @name'`), so move them there, never in Java.

| Where | Markers |
| --- | --- |
| Lab, ground floor | `lily_waits` (outside the front door), `photograph` (by the map room's door), `table_middle`, `table_dish` (on the kitchen table), `table_guynorman` (his chair, back to the wall that is blown out), `table_player` x7, `table_peter` (by the door), `table_lily`, `beam_wall` (middle of that wall), `radios` (the scullery's bench) |
| Lab, upstairs | `guynorman_drawer`, `lily_room`, `lily_notebook` |
| Downstairs | `downstairs_foot` (of the ladder), `downstairs_papers`, `downstairs_chair`, `downstairs_dish` |
| Peter's shop | `shop_sign` x3 (blank), `shop_note` (on the door, for the note while it is shut), `shop_doorway`, `shop_bench` x3, `shop_counter` (his place behind it), `fallen_shelf`, `shop_player` x7, `shop_lily` (the back room) |
| Barn | `barn_arrive` x8, `barn_peter`, `barn_lamp`, `barn_chest`, `wheat_look_back` |

| Picture house | `girders_player` x7, `girders_lily` |

Not markers but asked of the plan: the lot kept for the building site is `plan.held(TownPlan.SITE)`, the room on the
street in front of it `plan.stage`, the last lamp and the way it leads out `plan.edge()`.

## Reusable patterns

- **What a film puts on a body doesn't belong to that film** (the user, December 22, 2026: "Make sure space-time users
  still have the sword shards and blood on them during the cutscenes"). The wounds of the last cut were the End film's
  own, read from its clock, so they were gone the moment the client left the End: a clean body in space, in the fall and
  under the title. A mark that outlives its scene is the server's, saved, and sent to everyone: `endgame/BladeWounds` is
  the one question (who has the pieces standing out of them, since when), `BladeWoundsPayload` tells each client, and
  `client/hole/WoundLayer` draws them on the body and (`hand`) on the first-person hands `FloatingArms` draws. A new
  scene between the last cut and their getting up adds itself to `BladeWounds.inThem`, or they fade 200 ticks into it.
- **A mark that wears off is one saved time and one sum** (the user, December 22, 2026: "a similar dust/debris on them for
  1 Minecraft day after they land"). `newworld/Grime` saves only the game time it began; `dirt`, `blood` and `dry` turn
  its age into what is drawn, on the client, so a day of fading costs one packet. Game time doesn't jump when a night is
  slept through (only the clock does), so `slept` moves every start back by the skipped part; that can be before zero, so
  the payload says on or off in a field of its own, never by a negative time. A console showing keeps its own unsaved map.
- **Lay a mark over a skin at equal depth** (`GrimeLayer.Laid`): draw the same model again, all of it, with
  `EQUAL_DEPTH_TEST` and colour only. It lands on whatever pixel the skin itself showed, so hair, hoods and jackets are
  marked and an empty hat layer isn't a plate. It needs the very same pose and model as the skin (a layer, or right after
  the arm in first person). In first person three places draw an arm: `ElectroChargeField.Hands` (vanilla's idle arm),
  `FirstPersonArmEvents` (gestures) and `KatanaClient.arm`; a mark on the skin goes in all three.
- **Paint a mark by where it is on the body, not by where it is in the picture** (`tools/generate-grime.py`). Every pixel
  is given its place in 3D and the noise is taken there, so a patch runs round an edge from one face to the next; noise in
  the flat picture was grey speckle with seams. Blood: a few pixels per cut; bigger ones read as paint, and one
  over the mouth as a beard.
- **A heart that is gone for good** (the same day: "permanently has shards of the sword in their health bar on the 10
  hearts. They'd spawn with 8, 2 lost"). `worldwalking/SteelHearts` is the class to copy: a transient modifier on maximum
  health, put back at login and respawn and looked over once a second, never saved (a world that drops the mod would keep
  eight hearts). Modifiers are synced with their ids, so the client needs no packet to know: `SteelHearts.in` answers on
  both sides. Whose it is stays one question, `Bearer`.
- **Draw in the game's health bar from inside it, not over it.** The bar shakes near death, waves under regeneration,
  flashes, and moves for absorption and other mods, so an overlay at a worked-out place slides off. `SteelHeartsMixin` asks
  the bar for the hearts that are gone (it reads max health once) and draws the steel right after that heart's own
  container. Colorful Hearts (in the user's pack) cancels the game's bar and draws its own: two more mixins, applied only
  with it (`HeroesMixinPlugin.NEEDS`), do the same there. It lays a second ten hearts over the first, so past ten the
  steel is drawn without the dead heart round it (`steel_shard_*`). Check both: `steel-hearts-preview`.
- **What a story scene takes from someone's pack** (the user, December 21, 2026: "their armor will burn off, all 80% of
  inventory will be ash instead of items including baubles"; since December 23, 2026 only the armor and any radio burn, and the
  share is a server's choice, 0 by default). `Burning` is the class to copy. It takes whole stacks, a
  share of them picked at random over the pack, the off hand and the baubles (`WornGear.take` / `give`) together, so the
  share is exact and no slot is safer than another. What may be taken is one question, `Inrush.tearable` (the story's
  one-of-a-kind things and vanishing gear say no). Every stack taken is written to the crossing's saved record **with
  its slot** before it is replaced, so an operator can undo it. It happens once: someone taken in again falls with all
  they have (`Crossed.again`), as their first crossing is the only one with anything of the old world's to take. What an open screen's cursor or crafting grid holds goes
  back to the pack first (`closeContainer`), or it is the one safe place.
- **Wearing an item down** (the user, December 22, 2026: two of four pieces burn, the others are left with very little
  durability or charge). `Burning.wear` is the one to copy: durability never below 1, our Eclipse armour's Corona, then the
  energy capability. Some mods refuse to let anyone draw on their items (AE2's); there it scales the item's own saved
  `...energy` component. Tried on Mekanism's MekaSuit and an AE2 tool. The pieces burned already are counted from the crossing's
  record, so leaving mid-fall and coming back doesn't burn more.
- **Something burning off a body reads by its edges.** Plates drawn as plain dark squares vanished against the fall's
  white tail. What reads: each plate keeps the armor's own colour, chars from its rim in, has one bright burning edge,
  and stays on the body for a third of the time before it lifts off; the body bare beneath is the last beat.
- **A test player isn't ticked,** so `getArmorValue()` stays 0 whatever it wears: look at the slots.
- **1.0's world events never start here by themselves** (the user, December 21, 2026). `WorldEvent.on(level)` is the one
  question, asked where an event rolls, never where an admin starts it. A new world event of the old kind adds a
  constant there and gets its config line, its console switch and its command for free. A new event of 2.0's own does not
  belong in it. `reachesNewWorld` is only for one that could truly run in a town; the others answer no there with no
  switch, so nobody can half-start the Company in a world whose code never heard of it.
- **"The Overworld only" is not enough for an event: look at who it tells and who it reaches.** The Eclipse checked its
  dimension for the sky and for silencing powers, but announced itself to everyone online and handed dormant powers to
  everyone online, so an old-world Eclipse gave an *old* power (the first of all, Space-Time) to a powerless player in the
  new world. Use the level's players, or a filter such as `EclipseService.witnesses`, never `getPlayerList()`, for an
  event with a place. (The new world has [an Eclipse of its own](new-powers.md#how-they-wake) since December 22, 2026:
  `WorldEvent.ECLIPSE` is on there, and means that one.) The same went for things that follow a player (`CompanyOps.Op.subjectGone`) and for HUD rings
  (`CompanyAttention.sync`), and `Salvage.landed` would have sent a Company team to a piece of the End.

- **One question for "does the new world keep this?"** (the user, December 21, 2026: a config file for the new world's
  terrain and the mods to keep out of it, since they will be removed later). `NewWorldGen.Rules.keeps(kind, ids...)`
  answers for biomes, features, structures, mobs and items: always-kept ids win, then single ids and whole mods are left
  out. Every hook asks it: a new place that makes things in the new world (a new structure kind, a spawner) asks it too,
  never its own copy. Tests build their own `Rules` and call the pure functions (`keepsFeature`, `keepsStructureSet`,
  `leftOut`, `refuses`, `filterLoot`, `generator` with ids) so they never change the shared file under other tests.
- **Swap a datapack dimension's generator from config at level creation.** `ServerLevel`'s constructor reads
  `LevelStem.generator()` once and hands it to the chunk source; `NewWorldTerrainMixin` wraps that call. Ask
  `NoiseBasedChunkGenerator.stable(key)` and `MultiNoiseBiomeSource.stable(key)` first, so the usual settings keep the
  data file's own generator instead of a copy. Biomes are left out by filtering the multi-noise parameter list
  (`MultiNoiseBiomeSourceAccessor`): the nearest remaining climate point takes over, so neighbours fill the gap.
- **Leave a feature out where decoration places it,** not in the biome: `ChunkGenerator.applyBiomeDecoration` seeds a
  random per feature, so skipping `PlacedFeature.placeWithBiomeCheck` moves nothing else. A placed feature is known by
  three ids (its own, its configured feature's, its feature type's); a mod is left out if any is its.
- **Spawns come two ways.** Natural spawning asks `LevelEvent.PotentialSpawns` (remove there, so others take the share);
  chunk generation's first animals read the biome's list directly and only ask `MobSpawnEvent.PositionCheck`, so refuse
  there too. Leave eggs, commands and breeding alone.

- **A terrain mod changes the old world too, unless `KeptLand` stops it** (the user, December 23, 2026, chose Terralith for
  the new world). Such a mod overrides `minecraft:overworld`'s noise settings and biome preset by name, and both worlds use
  those names. With `keepOldLand` on, `KeptLand` gives the names back to Minecraft's own land as the server starts
  (`VanillaRegistries.createLookup`) and hands the mod's versions to the new world. Four things it had to get right:
  - **Before anybody else's biomes go in.** Lithostitched adds other mods' biomes at `ServerAboutToStartEvent`, so ours runs at
    `HIGHEST`, and the old world keeps Regions Unexplored's.
  - **The biome source goes back by name** (`createFromPreset` of the registry's holder), or the save would hold a list.
  - **Biomes the mod wrote over grow Minecraft's own list again,** plus what other mods' biome modifiers changed: compare the
    biome's original info with its modified one, never take the modified one whole.
  - **The ground's noises are asked by name as well** (`RandomState.create`, `KeptLandNoiseMixin`).

  Prove a change to it with `tools/land-check.init.gradle`, which compares ten million blocks: 0.25% differ between two runs of
  the same game (leaves, vines), 0.26% with Terralith kept out, 21% with it let in.
- **"No villages" is asked of the structure, not of a list of sets.** Terralith's fortified villages aren't in
  `minecraft:village`, only on the cartographers' maps, and Repurposed Structures brings three sets of them: all would have
  stood in the new world. `NewWorldGen.village` asks every tag a village is known by. Ours are towns, and stay.
- **A landing spot is asked of the generator, so it knows only what a biome says of itself.** `heroesevolved:closed_ground`
  lists the woods, bushes and swamps where a title can't be read, a terrain mod's by name with `required: false`. The ground's
  own places are asked too (`LandingSpots.places`): a strike beside a relay station would take its mast with it. The first town's own houses,
  streets, barn and wheat are asked one by one (`FirstTown.near`), because everyone comes down close to them: `TOWN_CLEAR` for a landing,
  `DEBRIS_CLEAR` for a piece of the End. Whatever else is put near the landings must keep clear of the whole ring, for not everyone is down yet
  when it is placed (`Freighter.CLEAR_OF_TOWN`).
- **A datapack dimension is not in the game-test server.** `GameTestServer` bakes its levels from the `minecraft:flat`
  world preset alone, so every dimension of ours is also listed in the tests' own override,
  `src/gametest/resources/data/minecraft/worldgen/world_preset/flat.json`. Real worlds, new or old, get them from the
  datapack (`WorldDimensions.bake` merges the registry with `level.dat`). Add a new dimension to both.
- **A dimension of its own needs its own seed by hand.** `ChunkMap`'s noise and structure state and decoration all ask
  `ServerLevel.getSeed`, which every level answers with the world's seed; `NewWorldSeedMixin` salts it for the three new
  levels only (`NewWorld.seed`). The old world's seed stays untouched (a test checks). Biome edges are blurred by a seed
  of their own that `MinecraftServer.createLevels` hands every level, so the mixin gives those three a `BiomeManager` made
  from theirs: without it the server's spawns, snow and rain kept to edges a few blocks off from the ground's.
- **Leaving structures out of one dimension:** wrap `ChunkGenerator.createState` in `ChunkMap`'s constructor and pass a
  `HolderLookup.RegistryLookup.filterElements` of the structure sets (`NewWorldStructuresMixin`). A tag lists what is left
  out, so more can be added without code.
  That answers for whole sets only. One structure of a set that keeps others is refused where the set begins it
  (`ChunkGenerator.tryGenerateStructure`, `NewWorldStructureMixin`), and vanilla then tries the set's next one.
- **What someone left behind is on record once, so nothing may write over it.** `Crossing.cross` is asked for anyone the
  hole lets go of, crossed before or not (an admin can put them back in the End). A second crossing used to strip and
  stash again, replacing the only copy of their old ender chest, power and Mastery with what they had since; now
  `Crossing.again` drops them and leaves the record alone.
- **Something promised over the next half minute is saved until it has happened.** The pieces of the End come down 7 to 25
  seconds after the strike and lived only in memory, so leaving in between lost them. `NewWorldData.owe` keeps where each
  will land until it starts down (`came`), and `Landfall.stopping` owes again those still in the sky as the server stops.
- **Vanilla's portals know only the Overworld and the Nether.** `BaseFireBlock.inPortalDimension` decides where a
  portal lights; `NetherPortalBlock.getPortalDestination` picks the pair and calls its private `getExitPortal` (shadowed,
  with vanilla's scale and border clamp); `EndPortalBlock.getPortalDestination` hands credits only to `Level.END`. Each
  gets one small mixin that answers for the new levels and leaves vanilla's answer everywhere else.
- **A second End gets no Dragon fight by itself:** `ServerLevel` makes an `EndDragonFight` only for `Level.END`. Its
  way out is placed by hand (`NewWorld.podium`, an `EndPodiumFeature(true)` the first time anyone arrives).
- **Shared level data.** The new levels are derived levels: they share the Overworld's time and weather, so sleeping
  there sets the Overworld's day (`NewWorld.slept`).
- **Fake players ignore teleports.** NeoForge's `FakePlayerNetHandler.teleport` does nothing, so a fake player (a test's,
  another mod's) changes level but keeps its old position. Follow every teleport with `absMoveTo` when the level is
  right (`Crossing.drop`, as `EndBattle.place` does). In a test, move a fake player with `absMoveTo`, not `teleportTo`.
- **A fall's clock waits for the loading screen.** The client moves its own player, so nobody falls while
  `ReceivingLevelScreen` is up; a clock started by the server's word ran on behind it and the tumble out of the hole was
  over before the world was shown. `LandfallClient.tick` holds the fall's start while that screen is up.
- **A daze that hides the HUD hides the narrator too.** `DazeView` cancels every HUD layer, chat included, so the
  landing's lines (said while they lie there) would have faded before they could read them. A quiet come-round draws
  the eyelids in the chat layer's `Pre` event, just before the chat, instead of after everything (and in `Post` only if
  the chat layer was skipped). Draw anything that must show over a blackout under the chat, not over it.
- **A beat's own black must end when the next one takes over.** The landfall's black (film's end to the shut eyes) was
  drawn whenever the daze was not active, so it came back the moment they stood up and held until the landfall ended,
  blanking two photographs; it now ends for good once the daze has begun (`LandfallClient.cameRound`).
- **Test it with several players on a real server.** `-PcheckOnly=hole -PcheckPlayers=3` with two `-PcheckName`
  clients ([servers.md](servers.md)) runs the whole story for three players at once: everyone watches the cut, fights
  the inrush, is held, crosses on their own client's word, lands on their own and comes round. With
  three clients on one machine, one of them now and then lost the reason of the server's closing kick (a bare
  "Disconnected" though the server sent the verdict), so the server now says its verdict as a message first and the
  client trusts that (`MultiplayerCheckClient.doneWord`; added after the two three-player runs and not yet run itself). Gradle runs side by side in one project can also fail a client run
  after it passed by overwriting each other's problems report: read the check's own PASS/FAIL lines.
- **A crater's sphere ends in a one-block pit.** A voxel sphere's lowest layer is its single middle block, so every
  crater had a body-wide hole at the bottom of its bowl; whoever lay where it struck was in it, walled in and out of
  sight, and looked sunk to the knees when they stood. `Impact.plan` leaves that layer out.
- **A preview's camera and its photograph are not the same tick's work.** A shot whose camera moved only on even ticks
  was captured on an odd one, the first tick its condition held, with the old view. Turn the lens every tick and wait a
  few ticks after it first turns before taking the shot (`HolePreview.pieceCamAt`).
- **Point the view before the client begins its own beat.** `DazeView` reads the yaw it lies looking along once, at its
  start; the server's turn (`connection.teleport` with a yaw) is sent two ticks before the client's clock reaches it.
- **No magma under someone who struck the ground themselves.** A landing crater (`Impact` with a `spare`) scorches its
  floor but places no magma: the player lies dazed in it, and in the hole preview the magma burned them to death after
  the landing's protection ended.
- **Read the ground where you strike with its chunk loaded.** A fake player's chunk can unload under it, and
  `getHeight` on an unloaded chunk answers the bottom of the world; `Landfall.strike` loads the column first.
- **The client says when its film is over; the server keeps a fallback.** The crossing waits for
  `CrossReadyPayload` (sent once every film has ended) and the End being eaten, with `HoleGeometry.CROSS_AFTER` for a
  client that never says so, and at login for anyone held when they left. Never cross on the server's guess alone: the
  films would be cut.
- **A test asserting on "the last" of something shared fails in a batch.** `Landfall.lastStrike` is whichever fall
  began last on the server; other batches begin theirs at the same time. Assert on the player's own record.
- **Old powers are refused in one place:** `PlayerAbilityService.claim`, `assignShared` and `availableTo` ask
  `NewWorld.barred` (crossed, and the console hasn't allowed old powers). Every way of getting a power goes through them.

## Builds from the old world: what was learned

- **Another world is read as files, never opened as a level.** `OldWorld` reads the region files itself, off the server's thread, and only reads:
  the game's own reader tidies what it opens (a sector count, a lock), and that would be writing in somebody's old world. What it finds becomes
  an ordinary marked build (`Builds`), so everything after that is the one road every build takes (`BuildFalls`).
- **A house nobody marked is found from its bed** (`OldHomes`): `PlayerBuilt`'s record first, then anything that isn't land, plant or tree, for
  a house can be older than that record.
- **Whole blocks, drawn as the game draws a chunk:** `BuildModel` bakes any number of blocks into the chunk layers off-thread
  and draws them anywhere at any angle. That changes the shader, blending, culling and depth writes, so inside a set piece's
  pass put them back (`BuildArt.adrift`). Block entities (beds, chests, signs) aren't in those layers. For one small box, `OldLandView.model`
  (`MirageBody`).
- **Something falling must be looked at from where the player stands.** The first way down (a meteor's, from beyond the
  landing toward them) made a house 200 blocks off the size of a thumbnail in a ball of fire. It now starts behind its owner
  and passes about 60 blocks over them, off to one side. Glow and smoke start behind the model, never over it.
- **"The ground" in a forest can be a tree trunk:** `MOTION_BLOCKING_NO_LEAVES` counts logs. `BuildGround.surface` goes down
  through them, and through bamboo, cane, cactus, giant mushrooms (`stalk`) and the ice on water. Whatever has been set down
  already is ground too, though it is made of logs: say so (`surface(level, x, z, lies)`).
- **Nothing hangs in the air** (the user, December 27, 2026: "None of our builds need to be floating off the side of a cliff or
  anything"). It took all of these, and `LandingGroundGameTests` drops four builds on the edge of a 70-block cliff to keep them:
  - *Where.* Five heights said a house's ground was level, and the longer it looked the steeper it took, up to sixteen
    blocks. `BuildGround.rough` looks over all of it, the most level place seen wins, and the search goes further out rather than
    steeper. `hollow` reads the generator's whole column, for a terrain mod's islands in the sky are dry level land to a height
    alone. `lie` looks again at the real ground once it is loaded: the generator knows no ravine or pond.
  - *Under it.* `Wreck.bed` says how high the ground has to come in each column that rested on land where it was built, and on
    its way down round that; `BuildGround.hold` fills it from whatever is there, however deep, and any cave whose roof the floor
    took the place of. It used to be seven blocks, and only under the lowest floor: a house built on a slope had
    its upper half in the air on level land. A great one's (`Wreck.land`) stopped at fifty-six.
  - *A cellar's floor was its foot,* so the house stood on its cellar and everything wider hung round it. `Breaking.level`:
    what was dug into the land is dug in again.
  - *What comes loose.* The broken end sags and slides, a great one's parts sink by different amounts, and a small piece was a ball cut
    out of whatever was near: each left a block or two in mid-air. `Breaking.crumbs` lets fall whatever touches nothing that
    stands; `piece` takes only what hangs together; `SetDown.lay` finds a piece level ground a few steps off.
  - *What is taken from under it afterwards.* One fall in eight still left a block in mid-air. The strike's ring breaks windows for a second or two after
    the wreck starts to go in, and broke the wreck's own glass (`Impact.keeps` spares it now); and gravel over a cellar that was dug came down
    into it (`SetDown.firm`). Last of all `SetDown.rest` looks under every loose block again. `nothingIsTakenFromUnderWhatLiesThere`.
- **A great model stands level while its land is built under it,** so over a bay its underside hung 30 blocks above the water in
  plain sight. The strike's dust now hangs down to whatever was there (`BuildArt.under`, read once, when it strikes).
- **The dust of a great strike hangs for 300 ticks** (`MeteorGeometry.GREAT_DUST_TICKS`): photograph what is under it later,
  with the tick rate turned up while waiting.
- **A test that waits for the new world's ground needs a very long limit in ticks:** the test server runs thousands of
  ticks in the seconds a chunk takes to make.
- **What a block holds is burned in its saved data** (`Stores`), wherever in it a compound has an item's `id` and a `count`.
  That handles any mod's chest without a class of its own, and never counts a stack twice, as item handlers do (a drawer
  controller or a vault shows its neighbours' contents). Which blocks: `Container`s, and the tag
  `fall_brings_with_contents` for the rest (Every Compat's copies of Functional Storage's drawers by their name: no list could
  hold them all). `fall_turns_to_ash` wins over both: ender chests and our own machines are there. **A store that isn't in
  the tag is lost with everything in it**, without a word, so try a new mod's: `StoresGameTests` fills every store that is
  installed, breaks the hall and looks in each afterwards. What needed code of its own in `Stores`: a storage cell writes its
  count as `#`, a compacting drawer writes one lot three times, a barrel writes a picture of its front, and a QIO drive
  writes numbers only Mekanism can read (`QioDrives`). Refined Storage's disks only name a storage both worlds share.
- **A copied block's data can point at the block it was copied from.** Create's vaults save their controller's position, so a
  landed vault opened the old one's contents, unburnt. `Stores.read` makes each a single new block that finds its
  neighbours again, and takes a QIO array off its frequency. And **set every block down first, then load what is in them:** vaults join up as they are placed, and
  loading each at once took them apart, half joined.
- **A rule that keeps one thing must not throw another away.** "Nothing falls over a sign" also turned away a barrel that came down on one, with all that was
  in it: about one great fall in many, seen as "135 of 136 barrels" on GitHub. A store lands on top of whatever stays (`SetDown.keeps`).
- **Trying real mods without adding them to the build:** put their jars in the `mods` folder of a test run's game directory
  (a copy of `tools/test.init.gradle` with another folder and one more `srcDir` for a throwaway test). Jars inside jars load
  too. That is how the vault fault was found: Create, Farmer's Delight, Storage Drawers, Functional Storage, Iron Chests and
  Sophisticated Storage, about 80 s.
- **No size limit, because nothing holds a whole box or does a whole job in a tick.** `Cells` keeps only sections with blocks in
  them; reading, looking for ground, loading it, sending, setting down and lighting each have a budget of a few
  milliseconds a tick; breaking up, packing and drawing are off-thread. Small builds (`Shape.great()` is false: up to 64
  blocks each way) keep the look and the crater the user approved; only great ones follow the rules below.
- **Never wait on the main thread for a chunk's status.** Asking whether a town may stand near by (`getChunk(...,
  STRUCTURE_STARTS)`) stopped the server for a second. `newworld/Starts` (which `BuildGround.Claim` and `dungeon/Dungeons` ask) holds the chunks by a ticket of its own and
  asks again each tick; what must not be built there meanwhile asks `CLAIMED`.
- **A search that is refused must remember what refused it.** The best ground there is for a town is often a town's, or the freighter's, and `BuildGround.wide` takes
  the best it sees. That something stands there is known only once `Claim` has asked, so it chose the same ground again and again until its 200 tries were
  gone: by the first town, where everybody lands, 7 great builds in 20 found nowhere (December 2026). Nothing landed wrongly; it came late, and one the
  console dropped never came. Now `Fall.spoilt` keeps the ground of whatever `Claim.stand` found, the tries it took to find out are given back (`Fall.before`), what is
  known beforehand is said at once (`Dungeons.places`, `CrashSite.ground`), and a place that is taken is drawn again (`DRAWS`) instead of using up a look. The last only for great ones: tried
  for small ones, it took three times as long and found no more. `aBuildRemembersWhatStoodInItsWay`, `aGreatBuildFindsGroundByTheTown`.
  What was free when it began to look may be taken when it ends, seconds later (the lighthouse chooses its place as soon as somebody is in the world): `BuildFalls.refused` gives the
  tries back for that too, 8 times at most. `aBuildLooksOnWhenItsGroundIsTakenMeanwhile`.
- **A chunk sent while its light is still being worked out stays black on that client for good:** vanilla sends the rest
  only to the light engine there, which can't know what is missing. So after a great change, wait for
  `ThreadedLevelLightEngine.waitForPendingTasks` of every chunk changed, then send `ClientboundLightUpdatePacket` to
  whoever got one meanwhile (`BuildFalls.sent` and `light`).
- **Kept whole at one end, a town isn't a ruin but half a town.** The big piece used to be what is nearest its heart. A great
  one is torn by a score of smooth noise (`Wreck.Breaking.torn`): bites as wide as a house, and only a little more for
  height or distance from the heart. Noise alone isn't fair: a town is only a few bites wide, so one side kept 15% and
  another 90%, and height took a tall keep to the ground and left the low streets whole. `evenly` takes most of the
  difference between one 40-block part and the next out again. `GreatBuildGameTests` counts each ninth of it in twenty
  falls, always the same ones: about one fall in twenty leaves less than a fifth of some ninth, so never judge one.
- **The game's background threads are the ones that make the land.** Two long jobs on them (drawing a town up, looking for
  ground) on a machine with three, and a tick waited 5.5 s for a chunk. Long work goes to threads of its own
  (`BuildWork`), and few chunks are asked for ahead (`HeldChunks.AHEAD`), for whoever else needs one waits behind them.
- **A torn-out town needs its underside and its ground drawn.** Flat, it was a dark plate with square corners.
  `BuildLook.hung` makes up hanging rock under it for the sky; where it lands, its whole footprint comes as ground, in
  patches, or forest stands between the houses.
- **Ground somebody has built on only shows once it is loaded,** and the best ground near their owner is where the last build
  went. A town was refused four times over, for wrecks nobody had told the search about. It is told every wreck that lies
  there (`BuildFalls.wrecks`) and each place it was refused (`Fall.spoilt`). So is every landing, those not come down yet
  too (`LandingAhead.taken`), a great one keeps clear of the ring round the first town where everyone lands
  (`NewWorldGeometry.TOWN_MOST`), and a landing picked later keeps clear of the wrecks (`BuildFalls.near`). Anything else
  that takes up ground out there needs asking after both ways.
- **How far a square thing reaches is its corners, not half its side:** `Wreck.round` is the circle kept clear, `Wreck.side`
  the square of ground held.
- **Where things of very different size hang in a sky is worked out from how wide each looks, not how wide it is**
  (`BuildSpread`): each gets the distance its size needs, then the direction with the most room. `GreatBuildGameTests` measures
  the angles between them on made-up skies.
- **A small and a great one take different roads through the same class:** the check that broke small ones (no land in a
  `Wreck` that has none) only showed in `BuildGameTests`. Run both classes after any change here.
- **Measure lag without the camera:** saving a photograph costs its own frame, and `getFps()` after six in a second read 9.
  `BuildsPreview` times frames with those left out (20 to 25 ms at worst at the strike) and prints `BUILDS_LAG`.
