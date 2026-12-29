# Dungeons, their relics and the Endborn: notes for agents

What the player sees: [relics-and-dungeons.md](../relics-and-dungeons.md) (the design of all ten; the freighter, the lighthouse and the tunnel are
built), [the-lighthouse.md](../the-lighthouse.md), [the-nine-fourteen.md](../the-nine-fourteen.md) and [relics.md](../relics.md). Start at [AGENTS.md](../../AGENTS.md). Code: `dungeon/`, `item/ShipsCompassItem`,
`client/DungeonClient`, `client/OverturnedView`, `client/NavigatorBossBar`, `client/effects/setpiece/FreighterArt`,
`entity/client/EndbornModel` and `EndbornRenderer`; the chart room is `landfalls/` and `client/landfalls/`.

The user's rules (December 21, 2026): a dungeon can't be broken into, its blocks are indestructible, people fight their
way through, and the fights are the Endborn's.

## Building the next one

1. **One subclass of `Dungeon` and one blueprint,** then a line in `Dungeons.ALL`. `Dungeon` asks for its rooms (boxes in
   the blueprint's own cells, each with the gate out of it), the fight each room wakes (`Fight`: tick, stop, describe),
   how good a place is (`judge`), where it stands there (`anchor`) and how the land is fitted round it (`ground`).
   `Freighter` is the one to copy; its numbers are in `FreighterGeometry`, which the fights, the art and the tests read.
2. **Draft the blueprint with a script** (`tools/draft-freighter.py`) and never edit the file. It is never turned, so a
   cell is always the same place from the corner (`Run.world`). A `_` cell is not the dungeon's: it isn't sealed.
3. **A keeper** extends the boss rules as `NavigatorEntity` does (caps, falloff, `BossGear`, `BossRematch`, party
   scaling, a death scene), goes in `c:bosses`, gets a painted bar (`BossBars`, `PaintedBossBar`) and lets its relic go
   through `Relics.mint`.
4. **A relic** is an item like `ShipsCompassItem` (a `RelicItem`, which puts itself on when used): a `Relics.Relic` value, something changed for its own
   power at that power's own class (`Lodes.capacity`, `Shards.income`), one small use for anyone, and a move on the relic key for whoever hasn't got
   its power. Never stamina (the user, December 28, 2026). All of it: "Relics on the body and on a key" below.
5. Whoever dies anywhere inside it keeps everything, with nothing to add ([missions.md](missions.md)).
6. `/heroesevolved dungeon` finds it by its name with no more work. The console's row wants its own buttons (`DungeonAdmin.STARTS`, one block of
   variants a dungeon) and a place in `AdminLayout`'s fights.

## How it holds

- **Sealing is two questions, asked where every change of a block goes.** `Sealed.refuses` in `Level.setBlock` and
  `destroyBlock` (`mixin/SealedLevelMixin`), and `Sealed.hard` in `getDestroySpeed` (`SealedHardnessMixin`, -1 like
  bedrock). So another mod's drill, a piston, water, fire or a new power needs no branch. The dungeon's own code changes
  its blocks inside `Sealed.working(() -> ...)`. Both sides know the areas (`SealedPayload`), so nothing flickers.
- **What may still change:** a block changing its own state (a door, a lever, a bulb), a power's temporary wall or ice in
  open air and its melting, and an Ability Dampener. `WorldMutationPolicy` answers `PROTECTED` for the rest.
- **A blast drops loot before it asks,** and a `BreakEvent` is posted before the change, so both are also stopped at
  their events (`Dungeons.blast`, `broken`), or a sealed chest would pour out its contents and stay.
- **Order is kept by where people stand, not by the gates** (`Dungeons.watch`). Anyone found in a wall, past a shut gate,
  or in a room they didn't walk to is put back where they last rightly stood. That covers phasing, breaches, pearls,
  carrying and other mods' teleports at once. Something of ours that moves a body by itself asks `Dungeons.mayReach`
  first (the Endborn's fold does).
- **A room's life** (`Run`): asleep, awake once someone is three blocks past its door, won, and its gate draws up a row
  at a time. Empty for ten seconds, it starts again. Won rooms are kept a Minecraft day (`FORGETS`), and a cleared
  dungeon wakes after three (`WAKES_AGAIN`), whole again.
- **A room is held loaded while it is fought, and what unloads isn't beaten.** With everybody dead or gone home its chunks were let go
  before those ten seconds were up; whoever unloads with a chunk is removed, `standing()` counted that as beaten, and the next to walk in
  found the room won. So `Run` holds it with `VillageTickets` from waking to its end, and a fight whose foes are gone some other way says so
  (`Fight.lost`) and starts again: a new kind of room with a boss of its own answers `lost` for them. When the server stops every fight ends
  (`Dungeons.stopping`), its film too. Tests: `LighthouseGameTests.whoeverUnloadsWithAFloorIsNotBeaten`, `aKeeperWhoUnloadsIsNotBeaten`.
- **Two dungeons stand at once from Chapter Two on** (the freighter stays), and `Dungeons.tick` asks each about every player. What is kept by player
  (`GOOD`, where they last rightly stood) is only let go when they are away from all of them: the ship once forgot it every tick, so whoever climbed
  past the lighthouse's first room was put back at its door. A test or a replay of Chapter Two needs a world with the ship in it.
- **Its fights are fixed in time** (`time/FixedInTime`): a room's Endborn (`EndbornEntity.kept`) and the keeper are never
  rewound, nobody counts as gone while their death can still be undone, and `Run.end` settles the room, so no rewind
  reaches back across a win for its prizes.
- **Siting costs one look a tick.** `Dungeons.search` asks the world's generator about 40 places 450 to 850 blocks out, a
  tick each (about 26 ms), with no chunk made; it is built when someone comes within 150 blocks (37 to 51 ms)
  and all the land under it is made, which begins 220 blocks off (`newworld/LandFirst`).
- **The generator knows the land and not what stands on it.** A level place by the water is where towns, relay stations and Noondays are too:
  of 50 searches measured, 5 put the freighter on top of one, and a game test failed now and then on end stone in a town's street. So
  once all 40 are looked at, `newworld/Starts` asks the world what stands round the best of them (nobody waits for it), and the next best is
  tried if something does (`Dungeons.clear`). **Whoever else puts something down asks `Dungeons.near`:** her place is chosen long before she is
  built, and until then nothing in the land shows it (an old build could fall there). A structure is a square, so ask `Starts` for ground, never
  measure to the middle of where it starts: a town whose corner lay on the spot was missed that way, for great builds too. Tests: `SitingGameTests`, `BuildGameTests.noBuildComesDown...`.
  `Dungeons.clear` also keeps `PlayerHomes.FAR` (64) from any player's home ([village-events.md](village-events.md)), and `find` asks again just before one is built: if somebody has moved in, it goes somewhere else.

## The freighter

- **She lies by water if there is any, and looks as if she had been there for years** (the user, December 21, 2026).
  `Freighter.judge` wants her bow on dry land, lets her sides and stern into the shallows, and values water close by over
  flat ground. `anchor` settles her a block into a shore and four into dry land, never with her door under the sea.
  `silt` heaps sand (by water) or earth and grass (inland) up her sides.
- **Water is `LandingSpots.water`,** the surface standing above the ocean floor. Asking only for low ground took a cave
  mouth for a shore and gave her a beach in a dry savanna; one pond isn't a shore either, so it takes two wet places.
- **The turned hold** (`HoldTurn`, `Overturned`): turning is one gravity modifier (`hold_turned`, minus two of the
  total), which vanilla already sends to every client, so `Overturned.is` is the one question on both sides. The eye moves
  to the other end of the body through `EntityEvent.Size`; `OverturnedView` rolls the bodies and the camera over twelve
  ticks, and mirrors the mouse and the strafe keys to match. With Camera shake at 0 the view and keys stay as they are.
  A fall within the hold's own time never hurts (`HoldTurn.caught`).
- **Breakers are levers** read from the block each tick, so a hand, a fist (`Dungeons.struck`), an arrow or a power's pull
  all count.
- **A Dampener calms the room's machinery** (`Freighter.calmed`): the hold stops turning, the steam stops.
- **The compass that drags** (`Dungeons.pull`): until the Navigator is beaten, an ordinary compass in the new world points
  to her, unless it is tuned to a lodestone. The first time someone holds one there they are told.

- **The town's story runs through her** ([reborn.md](reborn.md#the-ship)): `Dungeons` asks `Ship.bars` where a player may stand, and
  `Freighter.AfterHold` holds the Navigator back (`waits`) while `ColdRoom.due`. With no story there is none of it.

## The lighthouse

`dungeon/Lighthouse` (its three floors and the lamp room), `LighthouseGeometry` (every number), `tools/draft-lighthouse.py` (its blueprint; the marks are listed at
its top), `MirrorEntity`, `reborn/Undercroft` (Sunborn's half and the story), `LighthouseBooks`, `client/.../LighthouseArt`. Its keeper is `keeper/`
(the bosses skill's `built-bosses.md`, "The lighthouse's keeper").

- **Rooms can be on top of each other.** A room wakes once somebody is three blocks past the west of its box (the freighter is walked from west to east), so up
  here each box begins out in the wall, and a room wakes as soon as anybody stands on its floor.
- **Anything a hand, a blow and a power should all be able to work is one `MirrorEntity`:** a creature with a `BossLocks` lock, so every power reaches it, and
  a `Turned` callback that says what a notch means (a mirror goes round, iron melts, the lamp is pushed). Copy it for the next lever that isn't a block.
- **Two halves, one run.** The cellar isn't a room of the dungeon: `Dungeon.bars` lets the story keep people out of it, and `Undercroft.tick` runs it for whoever is down there. What is burned through is a
  flag of the story's (`RebornData`), so it is still open after a restart; `built` puts the iron back.
- **Somebody the story has isn't always near it.** `Undercroft.clock` (every tick, from `NightCall`) takes them and puts them back however they left: dead, out of the world, or carried off. `tick` only runs
  while somebody is near the tower.
- **It isn't there until its night** (`Dungeon.stands`), and by the end of that night it has to be, whoever is near it (`wanted`). Its place is kept clear of the crater and the town (`free`).
- **The beam is drawn from the same numbers the cellar is lit by** (`Undercroft.strength`): each mirror is a step brighter and one plate further.

## The 9:14

`dungeon/Tunnel` (its three rooms), `TunnelGeometry` (every cell and tick), `tools/draft-nine-fourteen.py` (its blueprint; the marks are listed at its top), `TunnelBooks`; what it is full of is in `signal/`: the train's light going round
(`Passing`), the levers (`SignalLever`), and the Signalman (the bosses skill's `built-bosses.md`, "The Signalman"). The train is a mesh (`tools/generate-nine-fourteen.py`, `entity/client/TrainMesh`) hung by `TrainPayload`; its seven people are drawn on it
(`TrainRiders`). Art: `TunnelArt`, `SignalmanArt`, `TunnelRed`. The story is `reborn/RedLamp` and `reborn/NineFifteen` ([reborn.md](reborn.md#chapter-two-hughs-lamp)).

- **A moving thing bigger than a mob is a mesh told where to be, not blocks and not an entity.** One payload says how far on the train is and how long that takes; a held crash is that, with bricks round it, and costs the server nothing.
- **"Is it red here?" is asked in one place** (`Passing.red` on the line, `SignalFight.redAt` in the hall), and shots stop because `ProjectileTimeService` asks `SignalFight.holds` beside its other questions. Nothing copies a projectile.
- **A lever somebody has to hold is a creature** (`SignalLever`, as `MirrorEntity` is): a hand, a blow and every power reach it, it goes back by itself, and two people on it count twice.
- **A dungeon in a hill, where there may be no hill:** `Tunnel.judge` wants level ground for the cutting and likes the rest of it under as much land as there is; `ground` banks earth up to its walls and over its roof for what is missing.
- **Who may go in is the story's to say:** `Tunnel.bars`, `stands` and `wanted` only ask `RedLamp`; with no story they say nothing, and `Tunnel.beaten` leaves the lamp on the line.
- **Photographs:** `python3 tools/preview.py tunnel --stay -Pscenes='outside|line|train|hall|light|him|fight|parts|rescue|film|after'`; `hugh` by itself makes a world with the town in it.

## The throne room

- **A `Dungeon.Side` is a place off a room with nothing to fight in it.** Its hatch is shut and drawn up with the gate of the room it is `after`, and it counts as the room past that one, so `Dungeons.watch` puts back
  whoever gets in sooner with no more code. It is not in any room's box, so nobody standing in it wakes or keeps alive a fight. Two lines by its id say that it opened and what it is (`.open`, `.found`).
- **The hall is a film set too** ([new-world.md](new-world.md#the-throne-room-scene)): `newworld/ThroneGeometry` reads its cells. Move a pillar, the seat or the doors in `tools/draft-freighter.py` and `ThroneGameTests`
  says what the lens or the runner now goes through; photograph `cutscene-preview -Pscenes=throne` again. The doors and the chain across them are drawn shut: the film opens them (`DOORS`, `BAR`).
- **Photographs:** `freighter-preview` with `-Pscenes=throne`.

## The chart room

- **The wall is one block of fifteen parts** (`ChartBlock`, hung whole with `hang`); the middle one carries the `Chart`: a small record of who fell where,
  the places on the sheet and 160 by 96 squares of country. The server sends that and never a picture. `ChartPainter` paints it on the client, off the
  render thread, once for each chart that differs (`ChartPictures`), and `ChartRenderer` and `ChartScreen` show the same painting.
- **Nothing about it is saved that is saved already.** Who landed and where is `NewWorldData.crossed`. `LandfallData` keeps only what that lacks: each
  person's skin and power as last seen (they may be offline), who has been told, and the country, which costs asking the generator.
- **Where things are pinned is worked out, never listed** (`ChartLayout.pinned`): a ring round the sheet that makes everything smaller until no photograph
  lies over another, for nobody up to 24. A test tries every number of people. Something new to pin is a `Kind`.
- **The sheet is drawn only as wide as the landings, the town and the ship need** (`ChartLayout.frame`). Everybody comes down within a few hundred blocks of the
  town, so one far place in the frame makes a single knot of all their pins. What may be far is left out of it and shown by `ChartLayout.toward`: in its own
  place where that can be seen, else an arrow that way, short of the photographs.
- **The country is asked for, not looked at** (`LandSurvey`): the generator's biome at each square, no chunk made, 2 ms of a tick while somebody is near.
- **`furnish` puts the board and the book right when the ship is built or rebuilt; `attend` does once a second with somebody near.** So the book can be
  taken and is there again.
- **Her book says only what may be known by then** ([reborn.md](reborn.md)): a test holds it to a list of words. A page is 14 lines, and the test
  counts them with a sixteen-letter name.
- **They saw the sun struck before they fell, and came down years ahead of it** (the user, December 24, 2026: "the Endborn knew it was coming from seeing it in space as they have the chart in their ship. They just
  landed years prior"). So the `SUN` paper has the light going into the sun from the start, `LandfallBook.SEEN` says where they saw it from, and only its last sentence asks
  `FlareWatch.struck`. Whose light it was she doesn't know, and doesn't guess.

## The Endborn

- `EndbornEntity`: two kinds (`STRIDER`, `HAULER`), their acts (`Act`) and where each hand is at each age, shared with
  `EndbornModel`. They step through space only by `fold`, which shows a seam for its windup, asks `Dungeons.mayReach`,
  and refuses while they are wet. An arrow makes one fold away, then leaves it off balance.
- **They may carry a gift** (`GiftedMobs.mayCarry` says so) though they are neither villagers nor illagers: they are
  half people. `DungeonData.lost` picks the power: the old ones this world's players lost to the hole come first.
- **Their story:** they fell out of the same hole years before the players did, remember them, and want revenge for the
  End. Lines about them keep to that (`dungeon.heroesevolved.*`, and the ship's log in `tools/generate-freighter-loot.py`).

- **They come at night too** (`nights/`): see [reborn.md](reborn.md#the-nights). One out there is `nightly()`: it may only go for someone
  `Nights.open`, and goes away by itself once no visit knows it. `still()` only looks; `Kind.TOMAS` only talks; `harmless()` is either.
- **They hunt together** (`flanks`): with one of them that has a power on the same foe, each Strider takes a place at a side of its own (100° from
  that one's line, then 135°), waits there, and comes in as it casts or after `FLANK_WAITS`. Test: `GuardsGameTests.endbornComeRoundTheSides`.

## Relics on the body and on a key

What players see: [relics.md](../relics.md#worn-and-the-relic-key). The user, December 28, 2026: "Can they wear them and it be seen on their body?"; "to players who
don't have that power, maybe they can toggle the relic"; "Make sure the relics are all 3d"; the hilt "on the users back of their waist".

| What | Where |
| --- | --- |
| Which relic is on somebody | `RelicsWorn.on(player, item)`: in either hand, or put on. **The one question**, on both sides, for everything a relic does |
| Putting one on | `RelicItem` (its use) and `RelicsWorn.toggle`: `worn_by` in the stack's custom data, so it means nothing in another pack. One at a time; the hilt is outside that: `RelicsWorn.hilt` has it in the belt of whoever carries it |
| What everybody sees | `RelicsWornPayload` when it changes, `client/RelicLayer`. Each is its own item's model at a smaller scale; only the leather is a texture (`tools/generate-relic-straps.py`) |
| The key | `ModKeyMappings.RELIC` (I), `RelicMovePayload`, `relic/RelicMoves`: which one it is for, whose it is, how long it rests (`rests_until` on the stack, so handing it round gets nobody a second use) |
| The three moves | `ComeApart`, `FollowTheNeedle`, `OnceRound`, each a `RelicMoves.Use` (a `Casts.Cast`, so what quiets a power ends it), on `RelicGeometry`'s numbers |
| Their look | `client/RelicPoses` (arms), `relic/RelicMotion` (body), `setpiece/RelicArt`; the relic itself goes into the hands that use it (`RelicLayer`: `inPalm`, `overhead`, `firstPersonArm`) |
| Its ring and tip | `HudGauges.relic`, `Hint.RELIC`, both through `ClientRelicsWorn.forKey` |

**A new relic** is a `RelicItem`, a value of `RelicMoves.Move` with its `Use`, a bit of `RelicsWorn` and a place in `RelicLayer`, one thing changed for its own power, its tooltip's
two lines, its rows in relics.md, and a line of Peter's. Its model is boxes from a generator (`tools/relic_boxes.py`), and it is photographed worn, held, on the ground and in
use: `tools/relics-preview.init.gradle`.

What failed on the way:
- **What is held counts as on the body, so letting go of it flashed on the back.** The hilt was in the belt of a Worldwalker only, but the server also said "on" for anybody with it in
  a hand: their own screen drew it in the belt the moment another slot was picked, until the server's next look (5 ticks). What a screen is told (`RelicsWorn.seen`) may never
  turn on whether it is in the hand; the layer leaves out what is held by itself.
- **A thing worn on the body is seen from every side.** The hilt first hung at the hip and went through the thigh as they walked; the compass still does unless it is pushed out by as far as the
  thigh comes forward (`RelicLayer.compass`).
- **In first person a hand hides what it holds.** Drawn in the arm's own space, the compass showed its edge. `firstPersonArm` finds where the hand is and draws the relic in the view's
  space, nearer the eye than the knuckles and tipped to it.
- **A beam that starts over your own head is a white bar down your view.** Your own starts two blocks out and fades in.
- **Slowed for a photograph, arms and effects part.** Gestures run on real time and set pieces on the world's. A preview that slows the ticks gives
  `ClientArmPoseState.clock` the world's time too (`RelicsPreview.pace`).

## Generators

- `tools/draft-lighthouse.py`: the lighthouse. `tools/generate-keeper-bar.py`: its keeper's bar.

| Script | Writes |
| --- | --- |
| `tools/draft-freighter.py` | `blueprints/the_freighter.blueprint` |
| `tools/generate-freighter-loot.py` | her chests' loot tables, with the first mate's log |
| `tools/generate-endborn-textures.py` | the Strider, the Hauler and the Navigator, with their eyes |
| `tools/generate-ships-compass.py` | the compass's 16 needle frames and models |
| `tools/generate-navigator-bar.py` | her bar's frame and glow |

Tests: `dungeon/FreighterGameTests`, one batch each, because a dungeon stands once in a world, and `landfalls/LandfallGameTests`. Photographs:
`tools/freighter-preview.init.gradle` ([previews.md](previews.md)).

## Reusable patterns

- **A big picture in the world is painted at its own size, then mipmapped.** 256 pixels a block, drawn from a step away with plain sampling, made the
  threads and lettering crawl; `ChartPictures` uploads smaller copies too and samples smoothly.
- **A flat thing drawn as an entity is shaded by the way it faces.** The sheet came out a third darker than the room until its normal pointed up
  (`ChartRenderer`).
- **Protect ground where the change is made, not where it is asked for.** Listing every tool, blast and power would have
  missed the next one; two mixins at the level's own methods miss nothing.
- **Mirror a mirrored view all the way.** Rolling the camera alone left the mouse and strafe keys backwards, and a body
  standing upright on a ceiling read as floating. Camera, mouse, strafe, eye height and body turn together or not at all.
- **Ask both sides the same thing, and keep a map for each.** In single-player a client body and a server body share an id
  and are equal, so one shared map let each side undo the other's.
- **Small bricks of mixed colour read as camouflage.** The first hull and walls picked a block per cell. Whole plates (5
  by 3, lapped like brick) and flat bands (dark kick, wainscot, gray band, pale plate) with rust only here and there read
  as a ship.
- **A dark keeper in a dark room is a silhouette.** Lightening her texture twice did little; lamps in the deck where she
  stands did it. Light the boss's place, not only the room.
- **A boss's own blows can end a staged shot.** Her knockback threw the photographed player into the doorway, which is
  leaving the fight, so she was rightly taken away, and ten shots had nobody in them. Put the player back before each move.
- **A stand-in must be where the game would have put it.** A fake player isn't ticked, so a turned one stayed on the floor
  with its eyes at its feet; the Striders lost sight of it and never went up. Move it to the ceiling yourself.
