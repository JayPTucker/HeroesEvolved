# The new world: notes for agents

2.0's new world (December 21, 2026): what players see is [the-new-world.md](../the-new-world.md); what is still
planned is [2.0-plan.md](../2.0-plan.md), "Built so far in 2.0". Aerolite, the End's ore that falls with it, has its
own pages: the player's [aerolite.md](../aerolite.md) and the agents' [aerolite.md](aerolite.md) (its code is `aerolite/`).

## Where things are

| Piece | Class |
| --- | --- |
| The three levels | `data/heroesevolved/dimension/new_world.json`, `new_nether.json`, `new_end.json` (vanilla's dimension types and noise) |
| Keys, routing, respawn, the travel bar, sleep, its End's way out, newcomers, the ender chest line | `newworld/NewWorld` |
| Saved records (who crossed, how, the power and Mastery left, the ender chest's contents, the landing) | `newworld/NewWorldData` |
| Every number (landing spacing, fall height, shots, lines, pieces of the End) | `newworld/NewWorldGeometry` |
| Picking a landing (on land, 1 to 2 km from the others) | `newworld/LandingSpots` |
| The crossing itself (strip, stash, drop) | `newworld/Crossing` |
| Adrift in space, the sun struck, the rift | `endgame/hole/DriftGeometry` (every beat and place, shared with the server's timings), `client/hole/DriftFilm` (clock, look, sounds, light), `client/effects/setpiece/DriftArt` (stars, pieces of the End, the rift), `DriftSunArt` (the sun, the beam, the wound, Earth), `SpaceStage` (the stage itself), `client/hole/FloatingArms` (your two hands) |
| The landing picked and its land made while the films play | `newworld/LandingAhead` |
| The fall, the strike, the lines, the pieces of the End | `newworld/Landfall`; client `client/newworld/LandfallClient` (camera, held still, letterbox), art `client/effects/setpiece/LandfallArt` |
| What the fall burns (armor piece by piece, then the share of their stacks) | `newworld/Burning` (heights in `NewWorldGeometry.BURN_AT`), art `client/effects/setpiece/BurnArt` (`Piece.LANDFALL_BURN`); kept in `NewWorldData.Crossed.burnt` for `NewWorldAdmin.undo`; config `newWorldBurnsArmor`, `newWorldAshPercent` |
| Peter and Claire going in (before the players; nothing brings them out yet) | `endgame/Reckoning`, saved as `PeterData.crossed` and `ClaireData.crossed`; `PeterHome.comeBack` and `ClaireHome.comeBack` undo it |
| The hole letting go | `endgame/hole/BlackHole.ready/cross/crossReady`, `client/hole/HeldClient`, `network/CrossReadyPayload` |
| Pieces of the End | `Meteors.endChunk` (a `Meteor.Kind.END`), `Impact.Seat.END` and `Impact.endHeap`; drawn by `MeteorArt` in the End's tint (`Piece.END_CHUNK_IMPACT`) |
| The player's strike | `Meteors.landing` (`Impact.Seat.NONE`, sparing the player; `Piece.LANDFALL_IMPACT`) |
| Mixins | `NewWorldSeedMixin` (salted seed, or the config file's), `NewWorldPortalFireMixin`, `NewWorldNetherPortalMixin`, `NewWorldEndPortalMixin`, `NewWorldStructuresMixin` (structure sets tagged `heroesevolved:left_out_of_new_world`, and those the config file leaves out), `NewWorldTerrainMixin`, `NewWorldFeaturesMixin`, `NewWorldLootMixin`, `MultiNoiseBiomeSourceAccessor`, `LandBelowMixin`, `LandBelowSodiumMixin`, `LandBelowIrisMixin` (client: the land drawn from the top of the fall) |
| The config file (`config/heroesevolved-new-world.toml`: terrain, seed, what generation leaves out) | `newworld/NewWorldSettings` (the file), `newworld/NewWorldGen` (every "does the new world keep this?" answer, the generator swap, spawns, loot, `newworld generation`) |
| Admin | `newworld/NewWorldAdmin`, `NewWorldCommands`, the "newworld" row in `admin/AdminEvents` |
| Tests | `newworld/NewWorldGameTests`, `newworld/NewWorldGenGameTests` (the config file's rules), `endgame/hole/BlackHoleGameTests`; the real client's `endgame/HolePreview` and `endgame/DriftPreview` (space to the strike, a minute); the dedicated server's `-PcheckOnly=hole` |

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
them, and `LandfallClient.faller(id)` keeps each fall's start and aim.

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

## Reusable patterns

- **What a story scene takes from someone's pack** (the user, December 21, 2026: "their armor will burn off, all 80% of
  inventory will be ash instead of items including baubles"). `Burning` is the class to copy. It takes whole stacks, a
  share of them picked at random over the pack, the off hand and the baubles (`WornGear.take` / `give`) together, so the
  share is exact and no slot is safer than another. What may be taken is one question, `Inrush.tearable` (the story's
  one-of-a-kind things and vanishing gear say no). Every stack taken is written to the crossing's saved record **with
  its slot** before it is replaced, so an operator can undo it. What an open screen's cursor or crafting grid holds goes
  back to the pack first (`closeContainer`), or it is the one safe place.
- **Something burning off a body reads by its edges.** Plates drawn as plain dark squares vanished against the fall's
  white tail. What reads: each plate keeps the armor's own colour, chars from its rim in, has one bright burning edge,
  and stays on the body for a third of the time before it lifts off; the body bare beneath is the last beat.
- **A test player isn't ticked,** so `getArmorValue()` stays 0 whatever it wears: look at the slots.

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

- **A datapack dimension is not in the game-test server.** `GameTestServer` bakes its levels from the `minecraft:flat`
  world preset alone, so every dimension of ours is also listed in the tests' own override,
  `src/gametest/resources/data/minecraft/worldgen/world_preset/flat.json`. Real worlds, new or old, get them from the
  datapack (`WorldDimensions.bake` merges the registry with `level.dat`). Add a new dimension to both.
- **A dimension of its own needs its own seed by hand.** `ChunkMap`'s noise and structure state and decoration all ask
  `ServerLevel.getSeed`, which every level answers with the world's seed; `NewWorldSeedMixin` salts it for the three new
  levels only (`NewWorld.seed`). The old world's seed stays untouched (a test checks).
- **Leaving structures out of one dimension:** wrap `ChunkGenerator.createState` in `ChunkMap`'s constructor and pass a
  `HolderLookup.RegistryLookup.filterElements` of the structure sets (`NewWorldStructuresMixin`). A tag lists what is left
  out, so more can be added without code.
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
  the inrush, is held, crosses on their own client's word, lands alone a kilometre or more apart and comes round. With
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
