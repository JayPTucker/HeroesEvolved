# Worldwalking: notes for agents

Hiro's blade, broken into its bearer: every cut opens on one real place, the old land, and whatever goes in one seam can
come out of another (`worldwalking/`; art in `client/effects/setpiece/Worldwalking*`, `OldLandView`, `OldWalkView`,
`OldSelfView`; the blade in the hand is `client/ShardBlade`). Utility and tricks with a duelist's blade. Built December
21, 2026, on the kit Aurora set up. What the player sees: [worldwalking.md](../../worldwalking.md). What it shares:
[new-powers.md](../new-powers.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## Where things are

| Part | Class |
| --- | --- |
| Keys, damage, what each press does, the synced flags | `WorldwalkingService` |
| The shards: which are home, out or cracked, Shatterpoint, broken | `Shards` (a `Reserve`), `Shatter` |
| Every seam: opening, shutting, what crosses, which one is looked at | `Seams`; on the client `client/ClientSeams` |
| The one place behind them all: which land, its offset, what is sent | `OldLand`; drawn by `OldLandView` |
| The five core moves | `DrawingCut`, `StepAside`, `Sheathe`, `Exile`, `BorrowedGround` |
| Walking in the old land | `Walk`, `OldGround`, `mixin/OldLandCollisionMixin`, `mixin/OldLandStepMixin`; drawn by `OldWalkView` |
| Where this power may put anybody down | `Footing`, the one place to ask |
| The skipped heartbeat | `Heartbeat`, `mixin/TemporalMobAnimationMixin` |
| The broken blade on Hiro's hilt (from Level 20) and its five keys | `BrokenBlade`, `Doors` (Worldcut, Crossroads), `Pick`, `Waymarks` |
| The door of Peter's shop, turned with the hilt: where it stands, who passes, what it costs | `ShopDoor` on `vibe/Doorway`; drawn by `WorldwalkingDoorArt` |
| The one hilt there is: handed back, the old one gone | `Hilt` |
| How they find out: Peter and the rattling handles | `reborn/HiltLesson` |
| What is saved: waymarks, places stood in, the Pocket, whether they know the shop's door and where they last opened it | `WalkerData` |
| Who carries the shards, when it goes to sleep in them, the dawn it wakes at | `Bearer` (kept in `newworld/NewWorldData` and `WalkerData`), asked by `endgame/LastCut.burst`, `newworld/Crossing` and `PowerOwnershipEvents.login` |
| How it wakes | `Waking`, run by `intro/PowerIntroService`; drawn by `WorldwalkingWakeArt` (`Piece.WW_WAKE`) |
| The other skills | `WorldwalkingNodes`, `ClosingSeams`, `OldSelf` with `OldPower`, `Pocket`, `Glimpse` (Someone Stayed) |
| Supers | `WorldwalkingUltimates` |
| Rising, falling, across; step aside; the counter | `ShardStyle` |
| Every reach and tick both sides read | `WorldwalkingGeometry` |

## How it wakes

The power goes to whoever had Space-Time and has to wake in them again in its own way (the user, December 22, 2026).

- **Whose.** `Bearer.decide` (the last cut): the stabber if they had Space-Time, else the world's owner of it, online or
  not, else anyone here who had it, else the old order by who held the sword. `Bearer.crossed` and `Bearer.login` let a
  Space-Time player claim them later from someone who never had it, unless the power is awake there (`woke`) or an
  admin chose (`WalkerData.chosen`). What an operator set beforehand (`newpower/Choices`) comes before all of it: whom they
  set Worldwalking for has the shards, and whoever they set another power for is passed over (`Bearer.heir`, `claims`,
  `comes`). `Bearer.hadTime` asks the crossing's record first, because the crossing takes the
  power away.
- **The steel hearts go with the shards.** `SteelHearts` belongs to the shards, not the power: there from the last cut,
  before it wakes, whatever is learned. Whoever moves the shards goes through `Bearer.move`, which settles both players'
  hearts (`Bearer.sent` for a console crossing with no last cut, `undone` for taking that back). See
  [new-world.md](../new-world.md), "Reusable patterns".
- **Asleep.** `Bearer.tick` gives it dormant at the first pair of beats after landfall, once (`Walker.given`, a day of
  `village/Days`), so an admin who takes it away isn't undone. Moved while they are offline, it is marked `TAKEN` and taken out
  at their next login. It is an ordinary dormant power from there: `AwakeningService` wakes it for danger.
- **Only a foe wakes it** (the user, December 22, 2026: a fall, lava or drowning "dont really make sense" for this scene).
  `Danger` lets it answer a fight and a blast only, for its owner only, and `Waking.can`, asked by `AwakeningService.answers`,
  wants somebody within 24 blocks for the shards and ground within three blocks below. `Danger.of` calls a blaze's
  fireball fire before it asks who threw it, so `interceptDamage` counts a foe's fire as that foe's blow for this power. It used to answer every danger, and
  needed a second cut to get people out of the lava or the fall it left them in. If a scene needs a special way out for
  some of its dangers, those dangers are the wrong ones for it.
- **The dawn.** `AwakeningService.heartStops` wakes it with no danger. `Bearer.dawn` is the first dawn at least 10,000
  ticks after it was given; `Bearer.still` keeps it from taking someone out of a chest, a bed, a boat or the water.
- **One set of ticks.** `WorldwalkingGeometry.WAKE_*`: the server's sounds, the freeze, the seam and the blows, the
  gesture's beats (`WorldwalkingMotion.waking`), the camera (`AwakeningCamera.home`) and the art all read them.
- **Before the first frame, `Waking.settle`** turns them to the most open way round them and puts their own client back where
  the server has them, held up (`PowerCombos.hover`). A shot framed on the server's position lost a falling player, whose
  screen had dropped them on for a tick or two, and a cut made facing a wall opened inside it. `Waking.stands` and `looks`
  bring the cut and the view nearer in a tight place; the piece's target carries that distance to the drawing.
- **They go to it and it shuts** (the user, December 22, 2026). `Waking.Scene` is what is left of the scene from the cut on.
  `PowerCombos.glide` walks them along `WorldwalkingGeometry.wakeGone` (and back off it, `wakeThrown`), so while it does,
  nothing else may set their velocity; `Waking.goes` is how far, over level ground only (`footing`). Held up by `hover`, a
  player's own game stops saying they are on the ground, so ask `Waking.grounded`, not `onGround()`. The glide sets how far
  vanilla swings their legs, so keep the last steps under a run (`wakeGone`'s 1.25): at 1.5 they did the splits at the rift.
- **The view goes where the stopped bodies aren't.** Whatever stopped behind them stays there for the whole reach, and the
  first shots of a fight were one zombie's back. `AwakeningCamera.home` is given every body within 8 blocks, scores both
  sides at four heights by what stands in the lens or across the sight line, and takes the clearest, the reaching hand's
  side first. Any scene that stops time and then films it needs the same.
- **The splinters are drawn without a packet of their own.** `WorldwalkingWakeArt.struck` aims at every running
  `WW_FROZEN` whose body `Waking.falls`, on `wakeStrikes(distance)`, the same function the server sounds them by. A piece
  for each hit would have pushed the scene's own `WW_WAKE` out of `SetPieceClient`, which keeps 96 and drops the oldest.
- **Who dies:** `Waking.falls` (monsters, the Company's, a wild beast with its blood up), within `WAKE_REACH`, by
  `Danger.fell` as the heart goes on. Bosses go through `Danger.strike`, so their caps hold.
- **What stops.** `Heartbeat.stop` freezes beasts, foes, shots, dropped things and fuses near them, 64 at most, until a
  tick; `Heartbeat.thaw` lets go early if the scene is cut short. Other players are only held, bosses only slowed.
- **Home.** `Crossing` hands the bed over before it is forgotten; `OldLand.home` holds its chunk from the first tick of the
  scene and lines the two grounds up so the bed stands about 2.6 blocks past the seam, seen from it. After that seam shuts the
  land is lined up again the ordinary way. `OldLandView` draws beds, chests, signs and other block entities as furniture.

## One land behind every seam

- **One offset for a bearer, one snapshot for all their seams.** Under half of the new land has dry ground at the same
  place in the old world, and the two grounds are 14 blocks apart at the median, so `OldLand` finds the nearest dry
  column once for an area, sets its ground level with the bearer's feet and keeps that offset. A snapshot is a
  `BreachSnapshot` (3 to 10 ms to take, 8 to 21 KB to send); a seam too far from it gets one of its own at the same offset.
- **Old chunks nobody has been in take 1.5 to 3.3 seconds to make.** They are asked for with a ticket, off the tick. Until
  they come the seam shows evening light, `OldLand.state` answers null, and a walk is refused with a line that says why.
- **Seams of the air have no side.** A hanging seam turns round its own long axis to face whoever looks, so it can be
  entered from anywhere; a flat one is entered from above. A shot is moved on the tick before it would cross.
- **Doors are seams too** (`Seams.door`), each looking on a land of its own numbered `-1 - seam.id`.
- **An exile never leaves this world.** The body stays where it went in, hidden and held, and only its drawing tumbles in the
  old land, so an unloading chunk or a crash can't lose it. Never move a mob to another level to "store" it.

## Never under the world

The user, December 22, 2026: "you have a chance to fall through the world entirely and into the void possibly". Their
old Overworld is a superflat four blocks thick, and a walk begun a few blocks downhill from where the two grounds were
lined up began *below its bedrock*. `Walk.room` asked only whether the spot was empty, and all that lies under a world is
empty. They fell the whole walk, through this world, and came out under it: 113 blocks down in a five second test.

- **Empty is not footing.** Whatever moves a body asks `Footing`: `good` (room, and something under it), `along` (a step
  may cross a gap but stops at the edge of the void), `near` and `back` (the nearest good place, else where they went in).
  Never use `SpeedService.safe` or `noCollision` alone to choose where somebody ends up.
- **A walk begins only over old ground** (`OldLand.under`, asked of the real old world, since a snapshot ends 30 blocks
  down). With none, the grounds are lined up again from where they stand (`OldLand.anew`), or it is refused if a seam is open.
- **A walk lets go** (`Walk.falls`) under the bottom of this world, or 4 blocks below the last place with old ground under
  it, and puts them back by that place, not where they have fallen to. The old End is all edges, and players dig.
- **Where they went in is kept on the player too** (`old_walk` in their persistent data), so a crash in the middle of a
  walk is repaired at login. `Walk.clear` puts everyone back before a stopping server saves them.
- **Ground straight below isn't enough either.** The real client was let go 14 blocks up with one corner over a ledge,
  drifted off it as it fell and died in the lava beside it. The further there is to fall, the wider the place has to be
  clear of lava, fire and the void (`Footing.roomy`). Magma, fires and cactus are no place to stand.
- **Fire outlasts a walk.** Damage is refused while they walk, but this world's lava still set their body alight, for 15
  seconds that began to hurt when the walk was over. `Walking.cool` holds the flames to what they went in with. Anything
  else this world can leave on a body (a status, a timer) needs the same: refusing the damage isn't enough.
- **While somebody walks, `level.noCollision(player, box)` and `SpeedService.safe` answer from the old land.** To ask
  about this world, leave the entity out (`Footing.stands(level, box)`), or stop the walk first.
- **A walker's steps don't go through the world's own block search** (`OldGround.collide`, from `OldLandStepMixin`).
  Lithium, which is in the user's modpack, skips every section that is all air *in this world*, and a walker over a
  ravine or in the End stands in one. It copies the game's rules for stopping and stepping up;
  `FootingGameTests.theOldLandIsWalkedLikeAnyGround` holds it to them. Sneaking at an edge still asks the world.
- **Not everything is kept from the void:** Exile may still throw a monster over it, and the power never makes anyone
  immune to it. Only players, and anyone this power carries, are put somewhere good.
- **Testing it:** `OldLand.lay` gives a test its own old land at any offset. A game test's player has no client, and it is
  the client that moves a body, so also run `tools/old-land-walk-check.init.gradle`: a real client walks downhill over a
  superflat old world, off an island of the End, in the Nether and through Save and Quit.

## The look: five rules

1. **No thin lines.** A shard is a wedge, a seam an eye-shaped opening with a bright rim, a crack a pane of broken glass.
2. **The plan, then the cut:** a soft silver glow where the seam will open, then a shard flies there and cuts it.
3. **Areas are telegraphed by seams on the ground.**
4. **What a cut strikes answers:** a silver flash, a pane on the struck face that falls away, a violet glint.
5. **One place behind every seam,** always in the evening light of the day they left.

## Never whole again

The user, December 25, 2026: "I don't think Hiro's sword should ever be whole again. Ruins the purpose of Worldwalking's
powers". The first build made it whole twice: in the awakening's film, and from Level 20 on the hilt. Both show its
pieces together and never joined now. Whatever comes later (the Seam, a relic, a film) keeps to this:

- **The gaps are what cut.** Between two pieces there is clear air and violet light, never steel, and never a bridge of
  light that fills the place of a missing piece: from a few blocks off that read as a whole blade too.
- **No two pieces line up.** Each stands a little askew (`ShardBlade.onHilt`, `WorldwalkingWakeArt.near`), with a broken
  slant at both ends. Pieces cut square and set straight look like one blade with lines on it, however wide the gaps.
- **A piece that arrives is stopped,** short of the one before, and thrown back. Nothing clicks into place.
- **A long cut is many cuts side by side,** one for each piece out (`WorldwalkingGreatArt.strokes`), never one sheet.
- Before the last cut, the sword in the old world is Hiro's and unbroken. An admin who sends the story back to before
  that cut gets it so again: it hasn't happened yet.

## The shop door

The user, December 25, 2026: Worldwalking uses their power on the hilt and "can open a rift to it at any point from any
dimension and no matter where they are in the world, as the shards in their body are connected to it. So, it'll essentially
summon the door anywhere actually. Once you open it, you should see the shop and the other side, just like a breach would
behave." It comes "very early on", taught by Peter, and the hilt stays in the pack for Level 20.

- **It is one door in two places, not a copy of a room.** `vibe/Doorway` stands it with a breach's own parts: the view
  (`BreachSnapshot`), the client's own walk through (`Passage`, `BreachWalkClient`), voices. What a door has that a breach
  hasn't: it is square (`BreachViewPayload.doorway`), and each side has one way in. Three mouths do it: the near end's front and
  back both lead in, the far end leads out from inside only, so whoever comes in off the shop's street finds the shop.
  Another door to a real place (a ship's hatch, a lift) is another `Doorway.Rules`, never another portal.
- **The far door's leaf is left out of the view,** and the art swings its own in the near frame. With it in, the shop's door was
  drawn twice, a hand apart. The window over it is left out too: its edge hung in the top of the opening as a pale strip.
- **A leaf that swings at the player needs the room to.** At 1.9 blocks it passed through their view; the door is tried at 2.3 first
  (`AHEAD`).
- **Nobody speaks as it opens.** Peter's "We're shut" came with the bell once, and the dialogue box hid the door swinging. It waits
  until somebody has stepped in (`Standing.through`).
- **Nothing stands before both ends are loaded.** `ShopDoor.Key` holds both with tickets from the first tick of the gesture and
  waits, up to `KEY_WAITS`, with the arm still out (`WW_KEY_HELD`). A gesture's length can't cover a cold chunk.
- **Whoever opens a gate across worlds is forgotten as they cross it.** `Casts.forget` runs on every change of dimension, so a door
  must not hang on anything it clears: `Standing` is kept by `ShopDoor` itself and asks only whether its owner is alive, here
  and still a Worldwalker.
- **The use key does two things by how long it is held.** `KEY_HOLD` ticks turn it; let go before that and it is the blade's. The item
  "is being used" for an hour, so the game never finishes it by itself.
- **A wall of force is asked about the place, not the crossing** (`Fields.bars`), because a body that comes by a door never
  meets the wall. Whoever went out by this door may come back by it (`Standing.left`).
- **One hilt.** Each carries which one it was (`Hilt`, a number in its custom data; none is the first). Handing out another raises
  the world's number, and every older one goes as soon as anything looks at it: a pack's tick, a chest opened, the ground.
- **The console's own:** the row "newworld", variants 9 to 11, and `/heroesevolved newworld knowsdoor|hilt|shutdoor [player]`.
- **Pictures:** `tools/first-town-preview.init.gradle -Ponly=shopdoor` plays the lesson in the real shop and then the door from a
  field, the shop, by night and in the Nether; `-Ponly=shopdoor,nolesson` is the door alone, and `film` with either photographs every tick, for a video. Tests: `ShopDoorGameTests` (a small shop
  of their own, through `ShopDoor.turn(player, front)`) and `HiltLessonGameTests`.

## The blade in the hand

It is held and turned exactly as Hiro's sword is (the user asked twice that it face the right way). `ShardBlade` draws in
the sword's own model space (up the blade is +Y, the cutting edge +Z) through the same hand, wrist and first-person
matrices as `SwordBackLayer` and `KatanaClient`, and the cuts are written as `sword/KatanaMotion` shapes. So a change to
the sword's hold changes both; never give the shards a hold of their own.

## How their body moves

`WorldwalkingMotion` bends all 49 gestures; arms in `client/WorldwalkingPoses`. Four families: **the blade** (hips,
shoulders, arm, edge, each cut running on into the next), **the open hand** (the empty hand turns something heavy that
isn't there while the blade waits), **in pieces** (thrown apart, drawn in, together again) and **the heart** (folded round the
steel, then thrown open by it).

## Reusable patterns

- **A second model of a player** is `client/SelfFigure`: their skin and gear on a model of ours that vanilla never poses.
  `BodyCopies` can only show what the player is doing now, so selves that act on their own need this.
- **A place seen through an opening** is `OldLandView`: the ground is built once into the game's own chunk layers and drawn
  through a stencil with its near plane along the opening. `RenderType.lightning()` writes depth; what is drawn in front of
  an opening needs a type that doesn't (`ShardBlade`).
- **Standing on ground that isn't there** is one RETURN inject on `getCollisionShape` that answers by the entity asking.
  It is called for every block any body meets, so `OldGround.any` is one field read until somebody walks.
- **A client forgets seams, lands and waymarks when it changes level.** Whatever the server remembers having sent must be
  forgotten with it and sent again (`Waymarks.unseen`).
- **What is saved by player outlives their power.** A waymark went on standing, for good, after the console had given the power to
  somebody else: only its bearer could pull it up. Whatever draws from `WalkerData` asks whether the power is still theirs first (`Waymarks.stand`).
- **Crack every shard and set the clock.** `crackAll` left the mending clock where it was, so one crack closed on the
  next tick and Held Together never left Shatterpoint ready. A state set all at once needs the times that go with it.
- **A block set down where it is being drawn goes black** for a tick: the light inside solid ground is 0.
  `SetPieceClient` now reads the light beside it.
- **Ground that only fills empty blocks needs to know when there are none.** Borrowed Ground's bridge lay inside level
  ground and showed nothing; over solid ground it comes up a step higher.
- **A thrown arc aims at the foe, not at the point behind them.** The boulder fell where the look ended, past whoever was
  in the way.
- **A block that comes up under someone catches them,** and lifting them clear is a teleport, which ends any throw. The
  ramp rose and its runner stood on it; its `Stand` now `yields`: a block waits until its caller has left the space.
- **Grass under a solid block turns to dirt** in the 20 seconds it stands there. `TemporaryBlocks` remembers the turf (`TURF`) and puts it back, for every power that stands blocks on it.
- **A drawn block hands over to the real one late, never early.** The chunk takes a tick or two to be drawn again, and
  far longer while the client is busy with new land: the wall had holes in it meanwhile, and four ticks more weren't
  enough. The drawing waits a hair inside the real block for as long as that block stands there, up to 16 ticks.
- **Choose a view, not only a footing.** Level ground at the bottom of a cliff gave windows onto a wall, and the edge of
  one gave windows onto bare sky. `OldLand.cliffs` looks 9 and 18 blocks out in eight directions and counts what stands
  higher or falls away; past `POOR` the search tries up to four places further out and takes the best. It waits for
  every chunk of the piece first (ground that hasn't come hides its cliffs) and wants headroom (height is measured
  through leaves).
- **What opens in an arc opens with the last one straight ahead,** or the look picks the middle one before anybody chose
  (`Pick`).
- **A trial that nobody counts is never finished.** `EvolutionTrials` had Worldwalking's row and nothing called `advance`;
  `WorldwalkingService.counted` does, once for each thing sent through, never for a held beam or The Long Drop.
- **An arm swept back from a folded body needs less back, not more.** The low cuts leaned 48° and threw the free arm 48°
  behind that, so the hand floated above the shoulder; `BACK_LOW` goes round and down instead. `motion-lint` found it.
- **Photograph the other direction too.** Every Worldwalking scene looks from the new world into the old. Aurora's and
  Sunborn's look from the old into the new, whose mountains showed the cliff-edge fault above. Those scenes now wait for
  the friend's land (`NewPowersPreview`, any seam's `land` that `OldLandView.ready` knows; a fake friend is no entity on
  the client, so never ask `level.players()`), and `WorldwalkingPreviewLink.searching` says how far a search got.
- **The admin row's "scope" line holds 128 characters** and a longer one breaks the whole console on a server
  (`AdminGameTests.catalogueAndFeedbackSurviveTheNetworkCodec` caught it).

## Defaults waiting for the user

Built as the design page suggested: a 5 second walk in the old land, friends never freeze, Old Self as a Signature that
stays behind the glass. Chosen here: all damage and costs; Old Self strikes every 18 ticks; Other Side takes up to 30 a
blow and gives back up to 12; Crossroads chooses what is looked at for 2 seconds, and mends; "today" is 24,000 ticks,
with places at least 72 blocks apart; the Pocket refuses shulker boxes and hands its things back if it is unlearned; thin
places mend twice as fast within 28 blocks of a landing or 7 of End stone and Aerolite; the flare widens seams by up to
half; with no Space-Time player in the world, the bearer is whoever made the last cut with the sword, else whoever
carried it, else whoever struck; the bearer hears the beats every 35 to 75 seconds before the power wakes; every line of
text and all the sounds. For the awakening: it answers every danger but only the bearer's own; the dawn after the first whole
night if none comes; the old bed seen through the first cut; 6.5 seconds; the splinters' reach of
24 blocks, through walls, and who they let be (people, police, golems, pets, quiet animals, players); 18 to a boss; "No. No,
wait!"; the music cut off with the rift; the Formula can't wake it; an admin's choice of bearer beats a Space-Time player's claim.

For the shop door: taught on the first visit with the power awake, at any Level; 15 seconds, ten ticks more a Level, 30 at most;
3 stamina a second; 3 seconds between two; the use key held, not a key of its own; monsters, villagers and shots don't pass;
it isn't opened within 10 blocks of the shop's own; a lost hilt is free; and Peter's lines.

## Not done

- "Clocks near the bearer lose a second an hour" is only told, not simulated.
- Duplication's reaction is in `Walk`: `start` takes them along (`Reactions.comes`) and `tick`
  puts the end off while another of them is out here (`Reactions.holds`). Mirage's is in `mirage/MirageReactions`.
- The Seam, the way back for good, waits for the later update.
