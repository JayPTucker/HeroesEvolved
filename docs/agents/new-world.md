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
| The fall, the strike, the lines, the pieces of the End | `newworld/Landfall`; client `client/newworld/LandfallClient` (camera, held still, letterbox), art `client/effects/setpiece/LandfallArt` |
| The hole letting go | `endgame/hole/BlackHole.ready/cross/crossReady`, `client/hole/HeldClient`, `network/CrossReadyPayload` |
| Pieces of the End | `Meteors.endChunk` (a `Meteor.Kind.END`), `Impact.Seat.END` and `Impact.endHeap`; drawn by `MeteorArt` in the End's tint (`Piece.END_CHUNK_IMPACT`) |
| The player's strike | `Meteors.landing` (`Impact.Seat.NONE`, sparing the player; `Piece.LANDFALL_IMPACT`) |
| Mixins | `NewWorldSeedMixin` (salted seed, or the config file's), `NewWorldPortalFireMixin`, `NewWorldNetherPortalMixin`, `NewWorldEndPortalMixin`, `NewWorldStructuresMixin` (structure sets tagged `heroesevolved:left_out_of_new_world`, and those the config file leaves out), `NewWorldTerrainMixin`, `NewWorldFeaturesMixin`, `NewWorldLootMixin`, `MultiNoiseBiomeSourceAccessor` |
| The config file (`config/heroesevolved-new-world.toml`: terrain, seed, what generation leaves out) | `newworld/NewWorldSettings` (the file), `newworld/NewWorldGen` (every "does the new world keep this?" answer, the generator swap, spawns, loot, `newworld generation`) |
| Towns: what stands where; the search for a place; streets, lots, lamps, signs | `town/TownPlan` (pure, no blocks), `town/TownStructure`, `town/TownGround`; the buildings are `tools/generate-town-buildings.py` |
| Relay stations and Noonday (the Bureau of Meridian Survey), the countdown | `outpost/OutpostStructure`, `OutpostGround`, `MeridianGuard`, `Meridian`, `flare/FlareWatch`; the drawings, papers and art are `tools/generate-outposts.py`, `generate-outpost-papers.py`, `generate-outpost-art.py` ([below](#relay-stations-noonday-and-the-countdown)) |
| Guynorman, the masts, the Director, the push; the signs; towns at the end | `turning/`, `flare/FlareSky`, `PowerDip`, `FlareNews`, `town/LastDays`, `town/Observatory` ([below](#turning-the-flare-guynorman-the-masts-the-director-the-push)) |
| Admin | `newworld/NewWorldAdmin`, `NewWorldCommands`, the "newworld" row in `admin/AdminEvents` |
| Tests | `newworld/NewWorldGameTests`, `newworld/NewWorldGenGameTests` (the config file's rules), `endgame/hole/BlackHoleGameTests`; the real client's `endgame/HolePreview`; the dedicated server's `-PcheckOnly=hole` |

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

The user (December 21, 2026): Guynorman alive, a scientist who helps and doesn't know everything; the Bureau's leader
is the last fight; two of the new power sets stop the flare together. The Director's name (Ambrose Pell), look and moves,
every line and every number are Claude's picks. Player page: [the-director.md](../the-director.md). Code: `turning/`
(`Neighbour` Guynorman and Theresa, `Masts`, `Turning` the ring and who is told, `NoonFight` the stages, `NoonMoves`,
`NoonGeometry` every place and number, `NoonMirror`, `TurningData` what is remembered), `flare/FlareSky`, `PowerDip` (things
faltering), `FlareNews` (what anyone says at each stage), `town/LastDays`. Tests: `turning/TurningGameTests`,
`town/TownPeople.lastDays`. Photographs: `noon-preview.init.gradle`. What the fight taught is in the bosses skill's
[built-bosses.md](../../.claude/skills/minecraft-bosses/references/built-bosses.md), "The Director at Noonday".

- **One table says what people know.** `FlareNews.stage` (SIGNS, WEEKS, WEEK, DAYS, LAST_DAY, HIT, TURNED) is asked by the radio, the
  street, the shops, Guynorman and `LastDays`. `TurningGameTests.nobodySaysMoreThanTheyKnow` reads every line of every
  stage: no "flare" before the readings are found, and nothing of the old world ever.
- **Aurora and Sunborn are asked for by id,** never by class: their code is on another branch, and the push must work in
  a world without either (any power fills a ring, theirs three times over).
- **A brownout is `GridDisruption.brownout`,** a field that stops machines, Create and redstone and gives them back as they
  were. The lamps only look low, on the screens of whoever is near: no block changes.
- **A lifelong flag is named by a constant** (`NoonFight.GLASS_FLAG`): `verify-skill-content.py` reads any
  `has(..., "text")` as a skill lookup, and fails on one no skill tree has.
- **The first night is drawn like any other** (`FlareGeometry.signs`): hashing night 0 gave exactly 0, so everyone's first
  aurora in the new world was the faintest there is. Hash `night + 1`, and look at day 0 in the photographs.
- **What a town loses at the end is noted, not guessed** (`LastDays`, saved): which houses are boarded and which shops are
  broken, so that afterwards exactly those are mended, by the town's own builders. It works a pane at a time, never within
  12 blocks of a player, never in a building anyone has built in, and never without `mobGriefing`.
- **The new world only borrows the clock.** `setDayTime` on its level does nothing; set it on the server's `overworld()`.

## Towns

The user (December 21, 2026): no huge skyscraper cities, proper towns tied into village growth, a town hall that holds
the signs. Player page: [the-new-world.md](../the-new-world.md#towns). Tests: `TownGameTests`, `village/TownVillage`.
Photographs: `town-preview.init.gradle`.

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
  day gives the same answer. Nobody there may know of Sylar, the explosion, the Company or the Eclipse.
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
- **Keepers are held at the counter by `WALK_TARGET`, set before the world ticks** (`ServerTickEvent.Pre`), so their
  brain's own idea of where to go never gets a step. It works on MCA's brains, too.
- **A post is filled only when the whole town's entities are loaded** (`Shops.vacant`), and a day after it was found
  empty. Otherwise a keeper in an unloaded chunk would be replaced, and then there would be two.
- **A town reaches out to its streets from the moment it is remembered** (`VillageMemory.rememberApart` measures it).
  With only the usual 64 blocks, shops at the ends of main street had no members to keep them.
- **Officers** (`PoliceOfficerEntity`) are mobs of ours, never villagers, so nothing trades with them or turns them.
  `Police` alone decides whom they go after (`protects`, `hostile`, `wanted`, `dangerous`). They get their guns on their
  first tick, since a new town's are created on a generation thread. `Holstered` and `HolsterLayer` draw the gun on the
  hip for them and for the Company's agents.

## Reusable patterns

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
