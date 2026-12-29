# Village events, radio and meltdowns: notes for agents

Distress calls over Simple Radio, the villager meltdown and keeping far villages loaded (`radio/`, `village/`, `VillageArt`). Gifted mobs, renegades and raids are in the bosses skill: [gifted-mobs.md](../../.claude/skills/minecraft-bosses/references/gifted-mobs.md). What the player sees: [emergency-band.md](../emergency-band.md).

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md).

**People in stasis pods are never part of a village event.** A village can stand right over the bunker, and a box search
finds the bodies 32 blocks down. `Villages.belongs` already refuses them, so `Villages.members` is safe. Any new search
with `getEntitiesOfClass(Villager.class, ...)` that counts, picks, moves, names or wakes someone must also ask
`Villagers.inStasis`.

## Reusable patterns from village distress calls (radio and meltdowns)

Villages call for help over Simple Radio, and the first event that calls is a villager's meltdown (`radio/`,
`village/VillagerMeltdown`, art in `client/effects/setpiece/VillageArt`). What the player sees is in
[docs/emergency-band.md](../../docs/emergency-band.md). Use these patterns for the next village event (a raid, a boss).

- **Required mods, fetched by Gradle.** Simple Voice Chat comes from `maven.maxhenkel.de` (its API is `compileOnly`).
  Simple Radio and Lexiconfig come from the Modrinth maven (`maven.modrinth:<slug>:<version id>`), all `localRuntime`.
  Pin Modrinth jars by **version ID** (`L8SiUelt`), not version number: a number shared between loaders resolves
  to the Fabric jar. `neoforge.mods.toml` lists `voicechat` and `simpleradio` as required on both sides.
- **Calls carry hundreds of blocks, and their villages stay loaded.** (Updated with the gifted mobs: see [gifted-mobs.md](../../.claude/skills/minecraft-bosses/references/gifted-mobs.md).) A call tells
  everyone with a radio within `distressRange` (1,536; 768 until Trello #289) when it starts, reminds them every thirty seconds, and lights a
  flare (`DistressPayload` → `client/ClientDistress` → `VillageArt.flares`) coloured by its `EmergencyBand.Trouble`.
  Whatever starts a call should also hold its village with `VillageTickets.hold(level, bell, key)` and release it when
  it ends, or a call from 500 blocks away is over (or frozen) before anyone arrives.
  - **Only players with a radio see a call** (Trello, November 2026). `EmergencyBand.inRange` is the one gate for the
    chat line, reminders and flare (and so the client's distress hint, which reads `ClientDistress.any()`).
  - Having a radio is `EmergencyBand.hasRadio`: on the band (`onTheBand`: holding a tuned radio, or within 8 blocks of
    a tuned radio block) or `RadioLink.carriesRadio`.
  - `carriesRadio` checks the inventory by item id (`simpleradio:` radio, receiver, transceiver, walkie_talkie,
    spuddie_talkie), not Simple Radio's classes, so it still answers if the radio mod breaks.
  - Test: `aDistressCallCarriesHundredsOfBlocksToThoseWithARadio`.
  - **Every line an event puts in chat or over the hotbar asks the radio too** (Trello, December 2026). Gating the call
    was not enough: each event also sent its own start line ("A villager has started to glow", "... has turned on their
    own village!", a storm's `told`, the great meteor's) to its `watchers`, everyone within 112 to 200 blocks, so players
    with no radio still read about the trouble in chat. A start line goes to `EmergencyBand.withRadio(watchers)`;
    everything after it (progress over the hotbar, how it ended, the meteor's `teach`) to
    `EmergencyBand.sawOrHeard(watchers, where...)`: a radio, or within `SIGHT` (48) of any place it is happening, so
    whoever is there fighting it still hears how it went. Rewards (Hero of the Village, Mastery, memory) still go to
    every watcher, through `VillageMemory.record` (below). A new event's lines go through the same two. Test: `aVillagesTroubleIsOnlyNewsInChatOnARadio`.
- **One class touches the other mod.** Simple Radio has no published API, so only `radio/RadioLink` imports it.
  - A call is a `Transmitter` on a frequency, added with `frequencies().getOrCreate("101.10", FREQUENCY)`; it takes
    48 kHz mono `short[]` audio through `push`.
  - Every call is wrapped in try/catch and sets a `broken` flag. If the mod changes, calls fall back to subtitles
    for players within 96 blocks, and nothing crashes.
  - **A transmitter needs a frequencing type.** `Frequency.addTransmitter` leaves it null, and Simple Radio's own send
    then throws on `getTransmissionPower`. Until December 2026 that switched the whole link off at the first call, so
    no distress call ever reached a real radio. `RadioLink.typed` gives it `SimpleRadioFrequencing.TRANSMITTER` when it
    is opened and checks again before each `push`.
  - **A handset can crash the game by itself.** Simple Radio's `TransceiverItem.begin` and `end` use
    `frequencies().get(...)` without a null check. A radio new in the hand, or just retuned, has its id on the player's
    game one tick before that game knows the frequency, and a right click or a release in that tick closed the game
    (seen in the pack, December 2026). `RadioHands` asks `RadioLink.known` to make the frequency first, on either side.
    Test: `aHandsetUsedBeforeItsFrequencyIsKnownDoesNothingWorse`.
- **A call is one line.** `EmergencyBand.call(level, at, trouble, words, ticks)` puts a call on 101.10 FM and returns
  a `Call`. Use `call.say(words)` to update it (a countdown) and `EmergencyBand.end(call)` to stop it. A new kind of
  trouble is a new `Trouble` (append it) and a colour in `VillageArt.FLARE`.
  - The audio is synthesised each tick: low-passed static that drifts, plus a keyed SOS tone.
  - Listeners get a subtitle every 60 ticks with the bearing and distance to the call.
  - Don't ship sound files for calls: there is no OGG encoder here (see the intro audio notes).
- **State lives on the entity.** A meltdown saves its countdown, bell and safe point in the villager's
  `getPersistentData()` every ten ticks. `EntityJoinLevelEvent` queues the villager, and the next server tick
  resumes the meltdown; don't do the work inside the join event, while the chunk is still loading. An unloaded
  villager pauses: the call and the bar stop, and they resume when he loads again.
- **An event the Eclipse rolls.** `VillagerMeltdown.eclipse(server)` watches `EclipseService.phase` change. On
  `DEPARTURE` it rolls a config chance and schedules the awakening for a random moment later. If no village is near
  a player, it retries every ten seconds, up to twelve times. Give every rare event an admin command too
  (`/heroesevolved eclipse meltdown [seconds]`).
- **There are two suns** (`data/EclipseSky`: `OLD`, `NEW`), each with its own saved timeline, calendar and moon. The new
  world's gives new powers and silences them there, and nothing else: the blackout, the meltdowns, the Company and the
  raids ask the old one. A call that names no sky means the old world's. `EclipseSky.over(level)` is the sun you can see
  from there (none in a Nether or End); `EclipseSky.of(level)` the calendar a level goes by.
- **A ring of fire is a phase of its own** (`Phase.RING`, `EclipseTimeline.ring`), not a flag on totality: everything that waits for the dark (silenced
  powers, the blackout, raids, no sunburn) asks for `TOTALITY`, and so leaves a ring alone with no change. What happens at the height of either (powers handed out,
  Helixite, the armour) asks `phase.middle()`; what hurts to look at asks `phase.burns()`. Phases are saved by number, so `RING` stands last. Which one is a ring is counted, not worked out from the
  day (`EclipseSavedData.nextIsRing`, `counted`), so a calendar that moves loses none; only the calendar's own Eclipses count, never an admin's. The wall calendar says it from the
  first day of the cycle. What it gives is `events/Ringlight`, a mob effect (`ModItems.RINGLIT`) that `amplify/Amplification` reads for costs. A game test's players aren't ticked, so their effects never run out: check
  how long is left instead. Tests: `RingEclipseGameTests`.
- **Whether somebody looks at the sun is asked of the sun they see.** A shader pack may tilt the sun's path (Complementary: 40 degrees), which only the client knows
  (`IrisLink.sunPathRotation`), so `client/SunLeanClient` tells the server the tilt and `helix/EclipseGlasses.sun` turns the server's sun the same way. The server clamps it, and it only
  ever decides whether that player's own eyes burn. It then casts a ray at the sun: "open sky overhead" is not "can see the sun".
- **The calendar has an anchor; ask it, never do the arithmetic.** The first walk out of the bunker
  (`BunkerService.music`, beside "What happened...?") calls `EclipseService.storyEnded`, which anchors the world's
  first Eclipse on the noon after that player's first night (`EclipseSavedData.anchorDay`, once, and only while
  `neverEclipsed`). Everything that schedules by Eclipse (the moon, admin status) asks
  `EclipseCalendar.isEclipseDay` / `nextEclipseDay` / `firstEclipseDay`; a test that assumes day 9 must clear the
  anchor (`setAnchorDay(UNANCHORED)`) and restore it. The days between are `eclipse.daysApart` (20; `intervalDays`, 10, until
  December 25, 2026: a default changed under the same name does nothing for a config file already written, so the setting was
  renamed), and the count a world was last run by is saved with the anchor: when it changes, `EclipseService.keepNext` anchors the
  calendar on the Eclipse everyone is already waiting for. The anchor rides in `EclipseStatePayload` so the client's moon
  matches, and a test that walks a player out of the bunker puts the saved anchor back in the same tick
  (`BunkerAndPowersGameTests.theWakingMusicPlaysUntilTheyLeaveTheBunker`), or every calendar suite after it shifts.
- **A day jumped over is not a day lived (Trello #288).** The calendar reads `getDayTime`, which `/time add` moves; an
  Eclipse only begins on a tick whose day time falls inside its window, so a jump past noon skipped it and its powers
  for a whole cycle. `EclipseService.tick` remembers last tick's day time and calls `catchUp(data, from, to)` on a jump of more
  than `JUMP` (a minute): any Eclipse day whose totality lay between the two and never ran re-anchors the calendar on
  the next noon. A sleep is a jump too, but never past noon, so it never moves anything. Test:
  `EclipseGameTests.skippingTimePastAnEclipseBringsItAtTheNextNoon`.
- **A calendar on the wall asks the server (Trello #294).** The client knows the interval and anchor but not whether
  today's Eclipse has run, so `events/EclipseCalendarBlockEntity` stores `EclipseService.daysToNext`'s answer as the
  next Eclipse's day, checks it every half second, and sends it with the block entity only when it changes;
  `client/block/EclipseCalendarRenderer` prints the page from that and the client's day clock, and Jade's
  `JadeProviders.Calendar` reads the same. Its comparator level is kept apart (`lastSignal`), because it climbs as days
  pass with nothing else changing. Drawn in "page units" (112 across) with `RenderType.textBackground` quads and sign-
  style text, turned by `-facing.toYRot()` so the page's front is +Z. Textures: `tools/generate-eclipse-calendar.py`.
  Tests: `EclipseGameTests.theCalendarHangsOnlyOnAWall`, `theCalendarCountsDownWithTheServer`.
- **A chosen player's advancement gives nothing away.** "Feels different…" (`something_feels_different`) is a hidden
  task with no chat announcement and a neutral icon: a challenge frame, `announce_to_chat` or a clock icon told the
  whole server who had been chosen, and for what. Keep any advancement awarded while a power is dormant the same way.
- **Countdown UI.** A `ServerBossEvent` shown to players near the event is the countdown (`Meltdown 0:42  Safe 3/9`);
  the radio carries the words. A world marker that must be found from afar (the safe point) is a re-sent set
  piece: a tall column of light plus a ground ring.
- **Powers that answer an NPC.** The event exposes the same small API as a radioactive player: `critical(entity)`,
  `hold(entity)` (the countdown skips a tick) and `defuse(entity, by)`.
  - `SpeedContainment` targets any `LivingEntity` and picks the player or villager version in three small
    helpers, so the containment run works on both without a second copy.
  - Freeze and time stop are read with `CryoService.isFrozen` / `TimeStopService.isStopped`.
  - Carrying uses the existing sneak + use carry, which works on any villager.
- **A blast from something that isn't a player.** `NuclearFallout.begin(LivingEntity, …)` accepts any owner.
  - With no player, terrain follows `mobGriefing`, like a creeper.
  - It skips `BreakEvent` and `mayInteract`, which need a player.
  - It sends the shockwave with `AbilityEffects.send` instead of `at(player)`.
- **A crowd running from something looks like Odessa's.** Copy `time/intro/VisionCrowd` for any crowd that flees
  (the meltdown's `VillagerMeltdown.flee` does).
  - **Running:** every five ticks, set the brain's `WALK_TARGET` to a point out of reach at speed 0.95, and erase
    `LOOK_TARGET`. Don't call `getNavigation()` directly: the brain overwrites it.
  - **Shouting:** `effects/SpeechBubble.show(...)` puts bold red words in a text display that rides the speaker.
    Have one runner near a player shout every 26 ticks, and keep each bubble up 50 ticks.
  - **Screaming:** the recorded voices on the client (`PanicSounds`) ride the runners: `PanicSounds.village(mc,
    center)` plays them without the city's crowd sound underneath. `client/sound/VillagePanic` finds the center from
    the active set piece with `SetPieceClient.where(piece)`.
  - **Bubbles left behind:** a bubble rides its speaker, so an unloaded chunk saves it with them. Record each one's
    UUID before it is added (`show`'s `beforeAdd`), and turn away any bubble-tagged display that loads without one.
- **Make "just kill it" the wrong answer.** The meltdown villager cancels incoming damage (except
  `BYPASSES_INVULNERABILITY`, so `/kill` still works), and each hit takes ten seconds off the countdown. His death
  sets him off at once.
- **A rewind over his blast brings him back** (December 2026). The crater is real block changes, so Rewind and Overrun
  put it back, and the villagers it killed; he returns with his meltdown in his data, so it resumes from the fuse he had
  then. A rewind once crashed dedicated servers here (two quadratic steps over 160,000 blocks): see
  [powers/time.md](powers/time.md), "A rewind must cost in proportion to what it puts back".
- **Time fields start at a safe sentinel.** `now - Long.MIN_VALUE` overflows to a negative number, so a "last hit"
  check of `now - hitAt < 20` with `hitAt = Long.MIN_VALUE` is always true. Start such fields at `-1000`.

## Reusable patterns from overloads (storms round a villager)

- **Operator cancellation includes starts that have not ticked yet.** Cancelling only active events let queued village
  incidents start afterwards, and `Starfall.force(false)` previously left a natural shower on. The admin console uses
  `admin/AdminEvents` for its server-owned catalogue and lifecycle dispatch: `VillageIncidents.cancel` releases queued
  tickets, storm/meltdown cancellation drains their resume queues, `Renegades.cancelAll` removes a turning villager's
  movement root, and `Starfall` suppresses the cancelled calendar night while allowing future nights. Add an event's
  start variants, scope, status and cancellation there together. `AdminGameTests` covers these paths; `AdminPreview`
  clicks real buttons and photographs normal and compact layouts.

A villager whose gift wakes too strong to hold, at the centre of their own storm (`village/overload/`: `Overloads` runs
them, a `Weather` per `Storm` says what each does, `OverloadGeometry` holds every number the server and the drawing
share; art in `client/effects/setpiece/OverloadArt`). Built November 2026. What the player sees: [overloads.md](../overloads.md).

- **A new storm is a style, not a system.** Add a `Storm` (append it: its order goes over the network), a `Weather`
  class, a `Trouble` and flare colour on the emergency band, and a branch in `OverloadArt`. The countdown, calm, the
  break, saving and the village's panic are the engine's. The meltdown predates it and stays its own class; both now
  share `village/Shouts` (bubbles over runners, `runFrom`), so a third village panic shouldn't copy either.
- **Anyone can win; powers make it easier.** The core answer is to reach them and stay (`Overloads.calm`: nearest
  counts in full, others half, a telepath at range, the same power or a mimic twice as fast), so a storm never waits on
  who is online. The Dampener is the item answer and costs the gift (`Dampening.dampened` on the villager).
- **A storm that is nobody's uses the shared tornado.** `TornadoWind.storm` takes no owner: a `spared` predicate and a
  hazard `DamageSource` (`HazardDamage.OVERLOAD`, no knockback), a calm eye inside a fraction of the wall, and a throw
  high in the wall so what it carries falls. It draws as `SpeedCyclonePayload.STORM`, whose radius is the ring times the
  storm's scale; the server and `SpeedArt` both size the funnel through `OverloadGeometry.wall`, so the drawing never
  lies about the wall. A mob that has no owner sends the payload with the villager as its entity.
- **Under a sky-sized set piece, hide the sky's clouds.** Vanilla clouds are drawn after `AFTER_PARTICLES`, and soft
  geometry writes no depth, so they showed through the supercell's deck as blocks of blue. `mixin/StormCloudsMixin`
  cancels `renderClouds` while a deck is near (`ClientOverloads.hidesClouds`).
- **"In the open" is the heightmap, not sky light.** `canSeeSky` reads the sky light, which lags the light engine; a
  test's fresh roof let the cold through. `Blizzard.exposed` compares the `MOTION_BLOCKING` height with the head.
- **Freeze with vanilla's own frozen state.** `setTicksFrozen` gives powder snow's overlay, slowing and damage, and
  `canFreeze` already spares leather wearers and the freeze-immune. Vanilla thaws two a tick out of powder snow, so add
  two plus the chill each tick after the entity has ticked. The HUD's COLD ring reads the synced frozen ticks.
- **Temporary blocks a storm keeps.** Snow and ice go through `TemporaryBlocks.place(..., null)` with a short life, and
  the storm refreshes what it placed every ten seconds, so it all melts a while after the storm stops however it ends.
  Lay snow in uneven drifts, not single blocks: scattered layers read as tiles.
- **Send a village indoors** by setting `HEARD_BELL_TIME` on its villagers (a raid bell's hide), again every ten
  seconds while it lasts.
- **A whiteout is a branch of `BlizzardFog`** (`whiteout`), sized as how far you can see, not added to the
  cryokinetic's own storms (other drawing reads those). A wildfire's smoke haze is `ClientOverloads.fog`.
- **Testing storms.** The test world's build limit is under y 440: blocks placed there are void air, so stage
  block-placing tests at y 300. A mob with no AI never moves however its velocity is set (no `travel`): give AI to
  anything the wind must push. Storms reach past a test's plot: one batch per test, `mobGriefing` off while blocks
  would land on other plots, and hold a far chunk loaded with `setChunkForced`. `Overloads.progress`, `calm` and `hurry`
  stage a storm anywhere in its life; `py -3 tools/test.py village/overload` runs only these.

## Reusable patterns from Starfall (the Helixite meteor shower)

On rare random nights, meteors fall (`meteor/`: `Starfall` schedules the night and the falling stars near
players, `Meteors` runs every meteor, its health and its break-up, `MeteorEntity` is its body in the sky,
`MeteorGeometry` holds every number the drawing shares; art in `client/effects/setpiece/MeteorArt`). Built November
2026; rebuilt December 2026 as rocks powers strike. What the player sees: [meteor-shower.md](../meteor-shower.md).

- **A random night that stays the same night** (December 2026; the user: "random times on rare occasion, not before
  every eclipse"). `Starfall.chosen(seed, day)` rolls each day from the world's seed (SplitMix64, no saved schedule)
  against `meteors.nightChance` and refuses a day within `GAP` nights of another roll, so `active` can be asked every
  tick, after a restart or in a test, and gives the same answer; a roll made at dusk with `level.random` would have
  turned a night on or off when the server restarted mid-night. `nextNight` answers the admin status. Tests take a
  world's real nights from `nextNight(level.getSeed(), 0)` rather than a day number.
- **One path, read by both sides.** A meteor's place in the sky is `MeteorGeometry.position(start, land, fallen)`: the
  server's body and the client's drawn rock use it, and its warning ring fills by the same `fallen`. The client runs
  `fallen` forward itself between packets (`ClientMeteors`), so a five-tick sync is smooth.
- **A path with time in reach.** The first path (`start.lerp(land, u²)`) left a great meteor within 48 blocks of the
  ground for six seconds of its eighty: nothing could fight it. The path has two legs now: a long approach that slows
  into an entry point `ENTRY` of the way back from the ring, then a final descent that takes `1 - SPLIT` of the fall and
  speeds into the ground (about twenty seconds in a power's reach). A piece breaking off low (`DIRECT`) falls straight
  down instead, or it would hover. So does a piece of the End (`Meteor.Kind.END`, `position`'s `end`), from as high as it
  comes: on the two legs it stopped about 27 blocks up and drifted down for its last five seconds, and the user asked for
  it "not to slow down before it hits the ground". Test: `aPieceOfTheEndNeverSlowsOnItsWayDown`.
- **Crouch-and-stare was no fun** (Trello, December 2026: "flight can stop them by staring at them and holding a key").
  It was replaced by a body that takes blows, so every power's own moves answer it and nothing new needs teaching:
  - **The runner keeps the health; the body only takes blows.** `Meteor` holds health, path and who struck it;
    `MeteorEntity` (a no-AI `Mob`, `noSave`, `noPhysics`, never pushed) is placed on the path every tick and spawned
    only over entity-ticking ground (`isPositionEntityTicking`), discarded when it leaves it, so a meteor can cross
    unloaded sky. An orphan body discards itself. Its hitbox is `BODY` times the rock drawn, so a hit that looks like it
    struck, strikes, and it shrinks with the rock (`MASS`, synced).
  - **What a blow counts for is one function**, `MeteorEntity.factor`, built on the boss lock table (`BossLocks.hitFactor`
    for `OUT_OF_REACH`, `BossLocks.plain`): explosions 1, arrows `ARROW`, bullets `BULLET` (`PowerWeapons.isBullet`),
    plain weapons and ungifted players `PLAIN`, anything no player's 0. `hurt` never calls `super.hurt`, so vanilla's
    damage events, invulnerability frames and death never run; the Super meter is charged by hand
    (`SuperMeter.dealt`).
  - **Aimed powers come free from `BossLocks.Lockable`:** the body is a lock target, so any power whose
    `OUT_OF_REACH` key is aimed takes `MeteorGeometry.aimed` when used in line with it. Telepathy is turned away in
    `answered` (the user: support powers get everyone out instead).
  - **Boss rules apply:** a per-blow cap (`hitCap`) and a per-second cap (`secondCap`, never below the blow's), and a
    great one's health raised for the party near it as it starts (`BossScaling`). It is in `c:bosses`, so it is never
    frozen solid, lifted, embedded or finished; it never dies the vanilla way, so it pays no Mastery.
  - **Every hit answers** (`Piece.METEOR_HIT`: flash on the struck face, a ring on its plane, chips), cracks spread with
    `1 - mass`, and a great one sheds a falling star at each of `SHED`. Broken over `BURN_UP` a great one burns up;
    lower, it falls as `SHARDS` stars. Its blast, harm and crater on landing scale with `left(mass)`.
  - **Held is a question, not a gesture:** `TimeStopService.isStopped(body)`.
- **Tell players what their power does** (Trello, November 2026: nobody knew how to stop a meteor). `Meteors.how(player)`
  reads it from the lock table, so the lesson can't disagree with what the body takes; `teach` sends it the first time a
  great meteor's bar reaches a player (`Meteor.taught`), then what breaks it, then what anyone can do (carry
  villagers). Test: `aGreatMeteorTellsEachPlayerWhatTheyCanDo`.
- **The fall** is 80 s for a great one (`GREAT_FALL`, the `meteors.greatTicks` default) and 20 s for a falling star. An
  existing server's config keeps its old `greatTicks` until it is edited.
- **A great event reuses the village machinery.** `VillageIncidents.Kind.METEOR` finds and loads a far village, and the
  great meteor holds it (`VillageTickets`), calls on the band (`Trouble.METEOR`), panics it (`village/Shouts`) and tallies
  its dead, as meltdowns and overloads do.
- **Ask which world's sky.** `Meteors.all()` holds every world's, and another world has the same coordinates: match
  `m.level()` before a place, and ask `Starfall.active(level)`, not the server's, for anything that stands in one world. The
  Fallfinder (`MeteorRadar`) asked neither until December 2026, so one built in the new world would have sounded for the old one's stars
  (`HelixMachinesGameTests.aRadarHearsOnlyItsOwnWorldsSky`).
- **A great meteor lands anywhere** (December 2026, step 5; the user: "random landings", "no home protection").
  `Starfall.great(server, Target)` rolls a village (`VillageIncidents`), the sea (`Starfall.sea`: water `SEA_DEPTH` deep
  with water `SEA_WIDE` out on four sides, `Starfall.open`) or the open (`Starfall.wild`), falling back to the open.
  With no village its `bell` is null: every village-only branch (`teach`, `bar`, `words`, `tally`, `VillageMemory`) asks
  `m.bell != null`, and the call and the ticket use the landing spot. `Meteors.greatAt` drops one with no village;
  `Meteors.great(level, near)` still treats `near` as a bell when there is none (the admin's "here" and older tests rely
  on it). `wild` keeps a village it happens to hit (it passes the bell, landing where it rolled).
- **Water takes the blow.** `Meteors.wet` (water at or under the landing) is asked once by `Impact` (a field) and on its
  own by `MeteorArt` (the client's fluid at the set piece's origin), so no payload changed. Wet: no crater, no rubble, no
  lip, no scar, the meteorite seated on the bed (`floorUnder` down to `SEABED`) and the bed scorched to stone, never
  magma (its bubbles drag swimmers down). `MOTION_BLOCKING_NO_LEAVES` counts fluids, so a landing in water sits on the
  surface. **Ice over water is water** (`Meteors.wet(Level, BlockPos)` walks down `ICE_DEPTH` through ice and snow, and
  `MeteorArt` asks the same method): before December 2026 a frozen lake was dry land, so a crater was dug into it and
  rubble and the lip were left on the ice, floating once it thawed. A wet landing breaks the ice over water where it
  struck (`Impact.breakIce`), and thrown rubble and the lip skip any spot `wet` says yes to.
  The drawing: a lit surface of revolution for the crown and the jet (`MeteorArt.water`: Hydrokinesis's colours,
  normal blending), streaks for drops, rings and a disc of foam, steam through the dust column's code with a steam tint.
  What read wrong in the first photographs: grey steam looked like smoke (it is near-white and fainter than dust);
  dust-thick skirt puffs on the sea looked like floating rocks (wet, they are thin flat sheets that fade in seconds);
  spheres on the crown's fingers looked like lollipops (they are tapered ribbons curling over into drop streaks); a teal
  cone with a ball on top looked like a lighthouse beam, and a mouth open at its top showed a dark hole from below (the
  jet is paled toward foam with `water`'s `pale`, closed in a dome, sheathed in white puffs with `MeteorArt.mist`, and
  breaks into broad sheets of spray); a camera-facing glow under the surface was cut in two by the water seen from
  above (the sunken meteorite's light is a flat disc on the surface). Steam and spray use `mist`, never
  `Shades.smoke`, whose dark sides turn anything white grey. `MeteorSeaPreview` photographs all of it.
- **Stopping one must pay more than letting it land.** Before step 5 a great meteor broken high paid nothing, while one
  that landed left seven blocks of meteorite: the game rewarded standing back. Now its heart (`HEART_METEORITE` blocks,
  `HEART_SHARDS`) falls where it was coming down, and `Meteors.reward` pays everyone in `struckBy` by share
  (`MeteorGeometry.mastery`, a boss's 120 from a quarter of the rock up) through `MasteryService.awardWorldEvent`; half
  if it lands. Test: `stoppingOnePaysItsHeartAndMasteryToThoseWhoStruckIt`.
- **A night's shape is a rate.** `MeteorGeometry.intensity(progress)` (0.4 at dusk, 1.3 at midnight, averaging about 1)
  divides the mean interval, so the configured `meteorSeconds` (config key `secondsApart`, 180 since Trello #253) stays the night's average; a forced shower uses 1.
- **Draw far things nearer.** Past 300 blocks a meteor is drawn toward the camera, smaller in proportion (as distress
  flares are), and never smaller than a share of its distance, so it reads as a bright point however far.
- **A set piece reaches players near its origin or its target** (`SetPiecePayload`, 128 blocks plus its scale). A
  meteor cracked high in the sky was sent to nobody until its target was the ground below it.
- **Find a crater's floor by looking down from the impact,** never from the heightmap (`Meteors.floorUnder`): under a
  tree or a roof the heightmap's top is the overhang. Let the search reach the world's floor (`>= getMinBuildHeight`),
  and never replace an unbreakable block; set the meteorite on top of bedrock instead. A lip of rubble set on the ground
  round the rim makes a sphere carve read as an impact, not a dug pit.
- **Emissive blocks for things that must read at night:** `emissiveRendering` draws the block full bright; light level
  alone only lights its neighbours.
- **Shared scorching.** `hazard/Scorch.column` burns grass to dirt and plants away for anything that isn't a player's
  fire move (an overload's wildfire, a crater's rim).
- **Heard and felt, timed by each client** (December 2026, the user: heard from far away, the ground shaking like the
  grocery store's wave, harder nearer). The server sends one `MeteorBoomPayload` the moment a meteor lands, bursts or
  sheds a piece (`Meteors.boom`, to everyone within `MeteorGeometry.heard`), and `client/MeteorBooms` waits its own
  distance: the jolt at `feltAfter` (120 blocks a tick), the sound at `heardAfter` (17.15). Sending per player from the
  server with a delay would mean a scheduler per player and the wrong delay for anyone moving. The approach rumble needs
  no packet at all: `ClientMeteors` already knows every meteor within 512 blocks and works out `MeteorGeometry.rumble`
  and `rumbleLoud` each tick, shaking every 8 ticks for 12 (as `WaveApproach` does) and driving one `MeteorRumble`
  stream. Every number (ranges, delays, falloffs, durations) lives in `MeteorGeometry`, which the tests check.
  - **A far sound at the loudness you choose, from the right side:** a mono file played with `Attenuation.NONE`,
    placed 8 blocks from the camera toward the boom. Vanilla's linear attenuation over `16 × volume` blocks gives no
    control of the curve, and a stereo file is never panned.
  - **The near and far booms are separate recordings** (`tools/generate-meteor-booms.py`, real bass drums and timpani),
    not one pitched down; the far one is low-passed near 500 Hz with echoes of the blow.
  - **Keep the old vanilla explosion quiet.** `playSound` with volume 8 reaches 128 blocks at once, ahead of the
    delayed boom; the landing's explosion now reaches 48 blocks, where the delay is a tick or two.
  - **A fixed preview camera (`TempestCamera`) hides the shake in photographs:** check it with numbers
    (`ClientMeteors.rumble()`, `MeteorBooms.last()`, `lastJolt()`), as `MeteorPreview` does.
  - **The multiplayer check drops two meteors** (`uitest/MultiplayerMeteorCheck`, between its staging and its power
    drill): one lands 30 blocks off, one is broken overhead, so the body's synced data, `MeteorPayload` and both kinds
    of `MeteorBoomPayload` cross a real connection, which single-player never encodes.
- **A landing is a paced job on the ring's clock** (December 2026, the user: bigger explosions, especially the great
  one). `meteor/Impact` runs every landing: the crater dug top-down over `digTicks`, rubble thrown, then a ring that
  runs out to `MeteorGeometry.shock` breaking windows, felling trees and shoving people. The ring's radius is one
  function, `MeteorGeometry.front(great, left, ticks)` (`shock × left × √(t / shockTicks)`, so it sweeps about the same
  area each tick), read by the server's band and by `MeteorArt`'s drawn ring, so glass breaks as the light reaches it.
  Every distance and count is in `MeteorGeometry`'s landing section, which `aLandingRunsOnOneClockBiggerForAGreatOne`
  checks.
  - **Hold its ground yourself.** `Meteors.finish` releases the meteor's ticket at the landing, so `Impact` takes its
    own `VillageTickets` hold sized to the ring and lets it go when the work is done.
  - **A budget, not a loop.** Columns join a queue as the ring passes them, and each tick works at most 1500 block
    changes (`BUDGET`); `Impact.slowest()` records the worst tick (6.6 ms for a great landing in a forest hamlet). The
    sphere's carve shares `NuclearFallout.clear`'s flags: no neighbour updates inside, full updates at the edge and
    near fluid. Only 14 windows a tick break with a sound (`destroyBlock`); the rest go silently.
  - **Rubble is real falling blocks** (`FallingBlockEntity.fall`, `dropItem = false` so a landing never litters items),
    thrown on arcs worked out from vanilla's 0.04 gravity and 0.98 drag to land at a chosen reach. Count only the throws
    that happened (a block can't start inside the ground).
  - **What failed felling trees.** Find a tree by looking down its column past everything (a test arena's barrier lid,
    a roof, an overhang is the heightmap's top) to the first run of 3+ logs standing on `BlockTags.DIRT`, not
    `PlayerBuilt`, with grown (non-persistent) leaves round its top. A cottage's log corner post on cobble is no tree.
    A neighbour's fall can take the leaves round a top, so a top inside a felled tree's box (inflated by 2) counts as
    wild too. The crown search must not skip what the log search already looked at (it once found no crown at all).
    Last, **sweep loose leaves** (`Impact.loose`): grown leaves next to what fell that touch no log within the box
    inflated by 4 go too, or crowns cut off by a neighbour's fall, and boughs beyond the crown search's five steps,
    hang in the air until they decay. A group that touches a log, runs out of reach or is bigger than a crown stays.
  - **A drawn ring follows the ground under the trees.** The server sends the client only the heightmaps that count
    leaves (`MOTION_BLOCKING`, `WORLD_SURFACE`), so `MeteorArt.ground` starts from `MOTION_BLOCKING` and looks down past
    leaves, logs and the air under a crown itself. Laid on the heightmap, the ring and the dust climbed every crown they
    passed.
  - **Dust that reads as dust:** wide, flat and see-through. Round, thick puffs in a row along the ring read as a ring
    of boulders.
  - **Photographed in a deep world.** `uitest/MeteorImpactPreview` (`tools/meteor-impact-preview.init.gradle`) builds
    its own flat world 64 deep (`FlatLevelGeneratorSettings.getDefault(...).withBiomeAndLayers(...)` with
    `WorldDimensions.replaceOverworldGenerator`): a great crater goes 9 deep, through the default superflat's floor.
    It plants a forest from `TreeFeatures` (`OAK`, `BIRCH`, `FANCY_OAK`, placed through the configured feature
    registry), builds glass-windowed cottages, a greenhouse astride the ring's edge and one cottage past it, then
    checks windows, standing trunks, hanging leaves (grown leaves at distance 7), the crater's size and the slowest
    tick, and shoots 15 photographs.
- **Powers answer it their own way** (December 2026, the user: a fire user using their ultimate on it, a telekinetic
  holding it back or steering it). Every answer is a branch on something that already existed, and every number is in
  `MeteorGeometry`'s answers section (`theAnswersRunOnNumbersBothSidesRead` checks them):
  - **The fall runs on a pace, not a clock.** `Meteor.pace` (1 its own speed, 0 held) is set every tick from the hold
    questions (`TimeStopService.isStopped(body)`, a Super playing on it (`strikes`), `MeteorGrips.pace`), and
    `progress` carries the fraction into `elapsed`. `MeteorPayload` carries the pace and `ClientMeteors` runs
    `elapsed += pace`, so a slowed one is drawn where it is.
  - **The far hand is a held thing** (`MeteorGrips`): a map of `ServerPlayer` to meteor, ticked from the meteor's own
    tick, paid with `StaminaDrain` (the Grip's table drain times `gripCost`, never `tryConsume`), dropped by `holds()`
    (out of reach, can't act, power lost). Grip (`telekinesis/KineticMoves`) asks `MeteorGrips` first in `canUse`,
    `activate` (fling if holding) and `deactivate` (Shift lets go). Steering moves `land` toward the aim a step a tick,
    clamped to `steerMost` from `aimed` (where it was first going), and looks the ground up again only when the spot
    crosses a block. A great one steered 16+ blocks takes a ticket on its new spot (`landKey`), as a falling star
    always does.
  - **Marks on the rock are times, not flags:** `ringingUntil` and `hotUntil` (start them at -1000), set by
    `Meteors.answer` after a power's blow (`struck(..., power)`, which `MeteorEntity.hurt` passes as
    `BossLocks.gifted(by) && !BossLocks.plain(source)`); ringing multiplies the blow and both caps by `CRACKED`; cold on
    a hot rock calls `quench` (a `whole` blow of `thermal(max)`, half credited to the heater). They go to the client as
    bits in `MeteorPayload.marks`, drawn by `MeteorAnswerArt.live`.
  - **Bracing asks the lock table's clock:** `Meteors.bracer` is the nearest geokinetic inside the ring who can act and
    `BossLocks.usedWithin(p, BRACE_TICKS)`; `Impact` takes `braced` and scales harm, shove, fire and crater. It is
    decided in the meteor's last `BRACE_LEAD` (14) ticks and kept in `Meteor.bracedBy`, because the brace's plates take
    that long to lock: sent at the landing, they were laid under the impact's flash and dust and never seen.
  - **Shields cover the village through the nuclear shield's question.** `NuclearShields.cover(target, center, damage,
    reach)` braces a shield-maker who can brace and covers villagers and allies near one (`coverer`); `Impact.strike`
    calls it for every body in the blast and skips the push and fire for anyone `shielded`. Copy it for any blast a
    shield should answer.
  - **A Super's meteor version is a `Ultimates.Run`** (`MeteorStrike`), made by `MeteorStrikes.make` before
    `Ultimates.cast` picks a foe, from a table of the fourteen Offense mechanics (`MeteorStrikes.Style`: look, wind and
    strike poses, name). The rock hangs still from cast to blow (`strikes++`, let go three ticks after), and the blow
    lands at `MeteorGeometry.strike(approach, distance)`'s tick, the same timeline `MeteorStrikeArt` draws, so the kick
    meets the rock on screen. `Look`'s ordinal rides in the set piece's seed: append only.
  - **Photographed from the side with the caster in frame:** `uitest/MeteorAnswersPreview`
    (`tools/meteor-answers-preview.init.gradle`) holds, steers, rings, heats and quenches one great meteor, plays Rising
    Sun, Wrecking Hand and Ten Past Ten on it and Glacier Fall on a falling star (shots timed from
    `MeteorGeometry.strike`), braces a landing and covers two villagers, checking each scene's numbers. Its first run
    failed half its checks because `replaceWithAbility` started each power's awakening (no `canAct`, and Space-Time's
    carried the player to Odessa): grant as `TrailerPreview.grant` does, intro already seen. Stage each Super on a
    fresh rock, or the marks still on it (five-tone rings) cover the shot.
  - **A mark on the rock changes the rock, not just its light.** White-hot first drew an ember glow over the meteor's
    teal and white halo, and in daylight it read as a black rock in white light. Now `MeteorArt` swaps the trail and
    halo to fire tones and the crust to molten orange while `hot`; a look that is only an added glow washes out.
  - **A flat shape must face whoever has to read it.** The grip's far hand first pointed its fingers along the tether,
    so its palm lay in the holder's line of sight: edge-on and half inside the rock, it never showed, even with the halo
    dimmed. `MeteorAnswerArt.grips` now catches the rock like a ball, palm to the rock and fingers up and over it, the
    wrist outside the rock's box, so the holder sees the back of a whole hand. Check a `KineticArt.hand` (or any
    ribbon or plate) from the viewer who needs it before blaming its colour.
- **Testing.** The `rewind_empty` arena's stone floor is at `absolutePos` y 1 with air under it: stand things at y 2. A
  test can stage a meteor anywhere in its fall (`Meteors.hurry`, `fallen`), set its `health`, and strike it through
  `Meteors.struck` or its body's `hurt`.
  - **The arena has a barrier roof about five blocks up.** An aimed answer's sight line (`BossLocks.seen`) stops at it:
    stage the meteor higher (`fallen` 0.8) and stand the player level with it over the roof.
  - **Freeze ends a field whose owner is not in the player list on the next server tick**, and a game test's player
    isn't: start it, call `Meteors.tick(m)` in the same tick, and stop it.
  - **Pigs wander out of a 4-block blast:** give test animals `setNoAi(true)`.
  - **A body over far ground is slow to appear in the full suite.** A great meteor staged at `fallen` 0.8 is over
    chunks far from the plot; `withBody` holds them, but in the busy full suite they took more than 30 ticks to tick
    creatures (the Telekinesis grip test passed alone and failed there). `MeteorGameTests.AWAIT_BODY` waits 80, and
    every test that waits for a body has 60 ticks more timeout than it needs.
  - **A listener far away:** add the player near the test, then `setPos` it out to 1,000 blocks. A fake player isn't
    ticked, so the level never loads chunks round it (`aStrikeIsHeardFarAwayAndFeltHarderNearer`).
  - **`anAimedPowerBreaksAPieceOff` can fail once** with "It has a body in the sky over loaded ground" when its ground
    isn't entity-ticking yet (a chunk-readiness race, December 2026): re-run before blaming a change.
  - **A landing test needs ground and room:** `itsRingBreaksWindowsFellsTreesAndThrowsRubble` fills `cryo_rework_arena`
    three deep with stone (its floor is one layer) and lands in its middle, so the ring's trees, glass and watcher fit
    inside its 32 by 80 blocks; its barrier lid is why tree finding looks down past everything.
  Measure a star's landing across the ground only: it lands on the tallest thing in its column, which in the suite can be
  a neighbouring test's arena, so a 3D distance can miss stars on the ring and leave them falling after cleanup.

## Reusable patterns from lasting consequences

What villages remember (`village/VillageMemory`), ground that heals (`village/Scars`) and rebuilding after a great meteor
(`village/Rebuild`), each a per-level `SavedData`. Built November 2026. What the player sees:
[lasting-consequences.md](../lasting-consequences.md).

- **Every event ends in one call.** `VillageMemory.record(level, bell, what, outcome, hero, present, alive, total)` is how a
  meltdown, a siege, an overload, a great meteor, a raid and the Company's convoy tell their village how it went;
  gratitude, the mayor's thanks, statues and ruins all follow from it. A new village event adds one call at its ending, never its
  own memory.
- **One rule for the thanks** (December 2026, Trello card 208: "make sure they're balanced"). Each event used to pay
  something of its own: Hero of the Village for 40 minutes, 20 or nothing; Mastery for a renegade (`awardRescue` per life)
  and a meteor only; nothing for a freed convoy. `village/VillageThanks.pay`, called from `record`, now pays every
  trouble the same way by `share(outcome, ended)` (saved and ended 1, saved alone or hit and ended 0.5, hit alone 0.25,
  fallen 0): `HERO_MASTERY` 120 and `PRESENT_MASTERY` 60 times the share, Hero of the Village 40 minutes for a full share
  (II for whoever ended it) and 20 for a half. **Never grant Hero of the Village or Mastery in an event's own ending**; an
  event that pays Mastery its own way (a great meteor, by each striker's share) passes `masteryPaid` to the nine-argument
  `record`. Tests: `village/AftermathGameTests`.
- **The flare says how it ended** (December 2026). `record` calls `EmergencyBand.settle(level, bell, outcome)`, which sets
  the outcome on that village's call (within `Villages.RADIUS`), live or just ended: events end their call before or
  after recording it, so `EmergencyBand.end` holds an outcome-less call in `SETTLING` for `SETTLE_TICKS` (40) before
  letting it go quietly. The last `DistressPayload` carries the outcome (Outcome ordinal + 1) only to players in range
  with a radio; `client/ClientDistress` keeps an ending flare `ENDING` (140) ticks and `VillageArt.ending` draws it:
  green with three bursting shells, amber with one, or the column sinking to ash (dark puffs in the SOFT pass, which is
  ordinary blending, so they read as smoke). Photographed by `uitest/AllClearPreview`
  (`tools/all-clear-preview.init.gradle`).
- **Vanilla raids are remembered too, once a day.** A raid ended silently before: no memory, no outcome. `GiftedRaids`
  keeps the raid's bell, its starting villager count and a kills map (`LivingDeathEvent` on a `Raider` with a current
  raid, credited to the killing `ServerPlayer`); when `isVictory()` or `isLoss()` it calls `GiftedRaids.remember` before
  ending its call, so the flare bursts. The top killer is the hero; a stopped raid (peaceful, no village, the server
  closing) is not remembered. `GiftedRaids.fresh` lets a village remember one raid per `REMEMBER_EVERY` (a day): raid
  farms bring one every minute or two, and each would otherwise pay Mastery, a memorial and Company attention.
- **Use vanilla's gossip for reputation.** `GossipType.MAJOR_POSITIVE` (lasting, not shared) for whoever ended it and
  `MINOR_POSITIVE` (spreads between villagers) for the others give real trade discounts and golem friendliness, the same
  way curing a zombie villager does, with no trade code of our own.
- **Names from the bell.** A village's name is a hash of its bell's position into two syllable lists
  (`VillageMemory.nameFor`), so it is the same every time, even before anything is saved; the emergency band asks
  `VillageMemory.name` to say who is calling.
- **Scenery placed by code goes on open, sturdy ground and never replaces anything built** (`VillageMemory.spot`): a ring
  search near the bell, room for the whole piece, not touching the last one. Standing signs turn with
  `RotationSegment.convertToSegment(yaw toward the bell)`; a skull faces the other way, so add 180. Wrap sign lines at
  fifteen characters and spill onto the back (`wrap`, `back`).
- **Ruin a place in one pass over its box,** not by sampling: 2,400 random picks in a 73-by-19-by-73 box touched about
  two blocks in a hundred, and the first fallen village looked untouched. Removing one half of a door or bed takes the
  other with it, with no drops.
- **Healing catches up.** A scar stores the game time it was made; each pass works out the days since and brings a few
  random spots that far along (`Scars.heal`), so a crater left unloaded for a week is healed on the first passes after it
  loads. Look for the ground by scanning down from the scar, never from the heightmap: a test arena's ceiling (or a tree)
  is the heightmap's top.
- **Rebuild from a note taken before the damage,** lowest first, into empty space and the damage's own leftovers only
  (`Rebuild.scorched`), so a player's later building is kept; clear the rubble round the rim when done, twice over for
  rubble on rubble. Store the note as a palette and indices (`NbtUtils.writeBlockState`).
- **Speech bubbles go through `village/Shouts`** (`say` for a shout, `talk` for calm words): it registers each display
  before it joins the level. A greeting's own bubble, added to a list only after `SpeechBubble.show` returned, was
  cancelled the moment it joined by the leftover-bubble check.
- **The mayor and golden statues replaced memorial stones and busts** (Trello #269, #273, December 2026). `record`'s
  SAVED branch commissions a statue at the hero's second save (`Statues.SAVES`; `Statues.commission`, owed, not up) or
  engraves the plaque of the one they have, then opens thanks (`Mayors.thank`): who ended it, who was there, three days
  (`WINDOW`), whether a statue waits. FALLEN topples them (`Statues.topple`), and so does `forget`. What came out
  of building it:
  - **Mark a villager with an entity tag, not its UUID alone.** MCA swaps a villager for a body with a new UUID but
    copies its tags; `Mayors.mayor` falls back to finding the tag (`Mayors.TAG`) and re-records the UUID. The client
    never sees tags, so who wears the sash goes by `MayorPayload` (on `StartTracking` and on every change) into
    `client/ClientMayors`, and `MayorSashLayer` asks it. A layer for vanilla and MCA bodies is added to every renderer
    whose type is `EntityType.VILLAGER` or in the `mca` namespace, by its model (`VillagerModel` robe depth 3.62 px,
    `HumanoidModel` clothes 2.62 px), in try/catch.
  - **A name made from a UUID isn't one of a kind.** `Mayors.nameFor` has 528 names, so now and then a dead mayor and the
    next had the same one: the town mourned Wynn Underhill as Wynn Underhill took the sash, and a full test run failed
    once in some hundreds. `newName` steps past the last mayor's name and everyone's in town.
  - **A villager with `setNoAi(true)` is an actor** (`Villagers.isActor`): appointment, the herald and gossip skip it.
    The first mayor tests made their villagers still and nobody could be chosen. Leave test villagers their AI; the
    tests call `Mayors.look` directly, so the villagers barely move.
  - **A statue is the hero's own body drawn through the player renderer** (`client/HeroStatueRenderer`): a `RemotePlayer`
    stand-in (`Body`, negative id, never added to the level) with the hero's profile and skin, frozen in their power's
    signature gesture by `ClientArmPoseState.still(id, pose, age)` (start set `age` ticks in the past, every frame), so
    the whole rig bends it. Gold is the skin read back from the GPU once (`NativeImage.downloadTexture`) and mapped by
    brightness onto a gold ramp into a `DynamicTexture` per skin; a `MultiBufferSource` swaps the skin's
    `entityCutoutNoCull` for the gold one and sends every other render type (cape, armour, held items) to a no-op
    consumer. The record (`Statues.Statue` in `VillageMemory.Village.statues`) is the truth; a `HeroStatue` whose record
    is gone discards itself, and `Statues.keep` casts a missing figure again (only where `areEntitiesLoaded`).
  - **Old saves convert once** (`Village.statued`, false only for villages saved before 1.4): `Statues.convert` takes
    down the CHISELED_STONE_BRICKS + standing-sign memorials and the POLISHED_DEEPSLATE + PLAYER_HEAD busts with their
    wall-sign plaques (only blocks still as placed), keeps POLISHED_BLACKSTONE stones for the lost, reads each bust's
    skin from its `SkullBlockEntity` profile, and raises a statue for every `busts` hero. It waits until all its
    memorials' chunks are loaded.
  - **The discount is added where vanilla prices a trade** (`mixin/StatueDiscountMixin` on
    `Villager.updateSpecialPrices`, calling `Statues.priced`): `addToSpecialPriceDiff(-max(1, round(cost × DISCOUNT)))`
    on top of gossip and Hero of the Village, reset by vanilla when trading stops. An `EntityInteract` price diff (as
    market days do for wandering traders) leaked to the next customer when MCA's menu opened instead of the trades
    ([mca.md](mca.md)).
  - **A statue's figure is a stand-in `RemotePlayer`, so anything that hides other players' bodies hides it too.** The
    dialogue box cancels `RenderPlayerEvent.Pre` for everyone but you, and the mayor unveils the statue *in* that box: the
    cloth lifted off an empty plinth until `DialogueScreen.hidePlayers` asked `HeroStatueRenderer.figure`. A new rule
    that hides players must leave statues standing the same way. Tests: `village/MayorGameTests`, `ConsequenceGameTests`; photographs:
    `uitest/MayorPreview` (`tools/mayor-preview.init.gradle`).

## Reusable patterns from the Company noticing players

An attention meter per player (`company/CompanyAttention`, overworld `SavedData`) and three operations it sets off
(`company/CompanyOps`: `Investigation`, `Convoy`, `Raid`). Built November 2026. What the player sees:
[company-notices.md](../company-notices.md).

- **Feed a meter from the two places everything already passes through.** Every successful activation ends in
  `AbilityUseService`, which now calls `CompanyAttention.seen(player, action, cost)`, and every village event ends in
  `VillageMemory.record`, which calls `CompanyAttention.deed`. "Big" is the stamina the move actually cost (30 or more),
  so the balance table decides what is loud; no list of loud actions to keep up to date. A new source of attention is a
  call to `raise`, never a second meter.
- **Seen means seen.** Witnesses are villagers awake, within 32 blocks, with `hasLineOfSight`; a hidden player
  (`CompanyAttention.hidden`: invisible, or Invisibility's cloak) has none. Only the overworld counts.
- **Decay from the last time it rose, by game time,** so offline players' files fade too and a test can age one
  (`CompanyAttention.quiet`). `set` doesn't count as being seen: a test that sets a value and waits 30 seconds sees it
  drift down, so long tests `raise` instead.
- **Agents on an errand are the same entity, with one tag.** `CompanyOps.AGENT_TAG` turns on `CompanyAgentEntity`'s
  `ErrandGoal` (walk to `walkTo`, or stand still facing `face`, with MOVE and LOOK flags so stroll and look-around goals
  can't pull him off mid-question) and sends `wouldStop` to `CompanyOps.stops`, the operation's own rule. Any fight comes
  first (the goal yields while he has a target). Errand agents get 32 blocks of follow range, or targets past 16 are
  dropped. `GunGoal.start` draws from the hip, so a holstered investigator who is attacked doesn't show two guns.
- **Operations aren't saved; their people carry tags.** An agent tagged but not in a live operation is turned away when
  it joins (a chunk, a restart); a prisoner tagged but not live is let go. Everyone an operation spawns is added to
  `CompanyOps.LIVE` before `addFreshEntity`, or the join check cancels them.
- **Operations keep their `ServerPlayer`**, not a UUID, and pending investigations too, so game-test players work.
  Scheduling that walks the player list (`consider`) takes the time of day as an argument (`consider(p, timeOfDay)`), so
  a test never has to change the world's clock.
- **A convoy is one point on a line.** Its middle moves at a fixed pace along a straight heading and waits for the
  Suppressor and the prisoner; every member walks to a slot round it (`Convoy.slot`). The prisoner is walked through
  their brain's `WALK_TARGET`, set every five ticks so their own schedule can't win. Ground for a slot comes from
  `CompanyOps.ground`: from two blocks above, down to a floor with headroom, or up out of solid ground (the heightmap
  answers a test arena's ceiling).
- **A Suppressor is a dampening field that walks.** `Dampening.dampened` asks `SuppressorField.suppresses`, so a convoy's
  prisoner (or any gifted mob near a Suppressor) has no power, with no new check in `GiftedMob`.
- **Reward from what is there:** agents' gear (`PowerWeapons.ammo` for taser cartridges and Dampener rounds,
  `PowerWeapons.gun(DAMPENER_GUN)`) is empty without TaCZ, so `CompanyOps.drop` skips empty stacks; no new items, nothing
  for JEI or Jade.

### The Company's drones (December 2026)

Trello card 208 called the Company visits dull: a man walks in, talks, walks out. Every operation now sends up drones
(`company/CompanyDrone`), and each visit has a way to play it other than a fight: shoot the investigator's drone down (he
files half as much), lift his notebook from behind (the Company File, -10), catch a convoy unawares (a stun), and stay
out of a raid's searchlights or be marked. Tests: `CompanyDroneGameTests` (`py -3 tools/test.py company`). Photographs:
`tools/company-drone-preview.init.gradle` (`uitest/CompanyDronePreview`, flag `heroes.preview.companydrone`, 13 shots
into `build/company-drone-preview/screenshots/`: close and from under by day, over the village, the file's three pages,
the raid's searchlights and a pool, caught, shot down, falling, the wreck, the convoy).

- **A drone is a flying mob drawn as shapes, and its operation owns it.** `CompanyDrone` is a `FlyingMob` (not saved,
  `NoopRenderer`) steered by a mode (`orbit`, `sweep`, `track`, `recall`); `CompanyArt` draws every drone a client has
  (`CompanyDrone.client()`, a weak set each drone joins on its client tick) in the live set-piece passes, one frame per
  drone like `Canvas.box` turns its corners. Only `Op.launch` spawns one; `Op.finish` recalls them all and
  `Op.droneDown` tells the operation one fell. Every distance lives in `CompanyGeometry`, which the art reads too (the
  pool's drawn radius is `inPool`'s).
- **What a drone sees is one question,** `CompanyDrone.sees`: within `SIGHT` and in a clear line; with its light on, only
  in its pool or within `UNDER`; never anyone `CompanyAttention.hidden`, invisible or creative. Operations ask
  `Op.eyesOn`, and an investigator's camera counts as his eyes in `powerUsed`.
- **A synced world position far from the origin needs an anchor.** The searchlight's pool was a `VECTOR3`, and at the
  game-test arena's x of 9.9 million a float rounds to whole blocks, so the pool's edge failed its test. It is now a
  `BLOCK_POS` anchor plus a small float offset (`CompanyDrone.beamTo`/`beam`), moved when the point strays 64 blocks.
  Copy it for any synced point that isn't an entity's own position.
- **A flying mob has no gravity, and vanilla removes the dead after a second,** still in the air, with its loot popping
  out there. A wreck that falls: override `travel` while `isDeadOrDying` (your own fall), override `tickDeath` to break
  up on `onGround`, in water or after a cap (`WRECK_TICKS`), and keep the source from `dropAllDeathLoot` to drop it
  then.
- **A thing in the air is a boss lock.** The drone is `BossLocks.Lockable` (`OUT_OF_REACH`), so aimed powers answer it
  through `answered`, and `factor` keeps every plain blow, shot and arrow at full: `max(1, hitFactor)`, because the
  table's `PLAIN` is 0.5 (meant for a rock in the sky, not a fragile machine).
- **Sleight of hand asks "unseen".** `Investigation.unseen`: hidden, held in stopped time, stunned (`Stun.held`) or
  behind him (his look against the line to you, under `BEHIND`). A right-click on an operation's agent goes through
  `CompanyOps.reach` (`EntityInteract`, cancelled with `SUCCESS` so nothing else answers it).
- **A convoy's "seen coming" is not its warning.** The drone spotting someone sets `spotted`, not `warned`: the warning
  ("Company business. Keep walking.") still has to come at 14 blocks, and the ambush stun needs both false.
- **Drone tests need `skyAccess = true`,** or the heightmap reads the arena's lid and the drones fly above it.
- **An operation waits for its chunks** (`CompanyOps.prepare` refuses the first call and holds a ticket while they
  load). A preview that force-loads a village and starts a convoy in the same tick gets null: start it a second later
  and retry (`CompanyDronePreview`).

## Reusable patterns from the living radio

Villages chatting on 101.10 between calls (`radio/BandChatter`) and the bunker's tuned radios
(`story/bunker/BunkerRadios`). Built November 2026. What the player sees: [living-radio.md](../living-radio.md).

- **One news board.** Anything that happened and is worth talking about calls `BandChatter.news(level, at, line,
  ticks)`; the village nearest `at` says it. State that is already queryable (a village's history, open favours,
  guardians, renegades, live Company operations, live distress calls, weather, Starfall, the Eclipse) is read when a
  beat is picked, not posted: posting a favour as news as well counted it twice, and favours drowned out everything else.
- **Weighted, newest first, never twice running.** Each beat collects every possible line with a weight (a live call
  8, posted news 6, fresh history 4, the Company 5, renegades 3, small talk 1) and drops the last 16 lines said.
- **Who hears it is Simple Radio's question.** `BandChatter.listeners` reuses `RadioLink.listeners` (a held radio's
  owner, or players within 8 blocks of a radio block), the same as distress subtitles. Chatter goes to chat (one line
  per beat), not the action bar. `beat(level, listeners)` takes the list, so tests pass their own player.
- **Background talk is rare and soft.** Chatter beat every 1 to 2 minutes with a murmur louder than a distress call
  (RMS about 6,600 against the SOS's 4,600), and a tester heard the band as never stopping. Then every 8 minutes at a
  `Voice.LEVEL` of 3,600 was still too busy and loud, and the SOS itself too loud (December 2026). Now
  `BandChatter.beatTicks` waits `villages.radioChatterEveryMinutes` (15; 0 is off; renamed so old configs take the new
  default) from three quarters to a quarter more, the SOS sits at an RMS of about 2,300 (`EmergencyBand.STATIC`,
  `TONE`, beeps ramped over `EDGE` so they don't click), and `Voice.LEVEL` (1,400) keeps the murmur under half the
  call's loudness (`LivingRadioGameTests` measures all three). A sound that only sets a scene must sit under the sounds
  that ask the player to act, and none of them should be loud: radios are heard over everything else.
- **A voice without words.** `BandChatter.Voice` synthesizes a radio murmur: a buzz at a speaking pitch through two
  vowel resonators, cut into syllables, band-limited to 300 Hz to 3 kHz, over static, with squelch clicks, softly
  limited (`tanh`) so it never clips (it did at first: a test checks the peak). Pushed through a transmitter opened at the
  bell for the line's length, like a distress call's SOS.
- **Bunker radios are counted, not rolled.** `BunkerRadios.owed(players)` is one for every two (rounded up);
  `BunkerData.counted` (with `pods`) holds who has woken or been told, `BunkerData.radios` how many went in. `stock`
  runs on each waking and every second from the bunker tick, so radios owed while the chest wasn't loaded (or from worlds
  older than the radios) arrive later. The chest is found from the room blueprints' `loot:records` marker, never in
  `BunkerBuilder.finish` (which also fills the past's bunkers). A chest gone or full leaves the radio on the floor.

## Reusable patterns from gifted villagers at work

Guardians using their powers for village work (`village/GiftedWork`) and asking favours (`village/Favours`). Built
November 2026. What the player sees: [gifted-villagers.md](../gifted-villagers.md).

- **Hook the idle path, not a new tick.** `GiftedMob.idle` calls `GiftedWork.tick` for a good gifted villager with no
  foe, so a fight, sleep, a Suppressor or a Dampener (all of which return earlier in `GiftedMob.tickInTime`) stops work
  with no checks of its own. What must happen during a fight (the lookout's shout) goes before the fight:
  `GiftedWork.alarm`, from `tickInTime`.
- **One job per power, through one `switch`.** `GiftedWork.job(power)` maps every power to a `Job` (a test checks every
  gift has one); each job is a `begin` case (find a target) and an `act` case (the power's existing effect, then a real
  change at the middle of the act). Reuse each power's own `AbilityEffects` kind or set piece; no new art.
- **Drive villagers through their brain.** Walking is `WALK_TARGET` set every tick; standing is erasing it, stopping
  navigation and setting `LOOK_TARGET`. A villager walked up to a workstation may take it as their job site (the
  smith becomes an armorer): that's vanilla, and fine.
- **Flight is the entity's own position, with AI off.** The courier flies by `setPos` each tick with `setNoAi` and
  `setNoGravity`; both are saved with the entity, so a tag (`GiftedWork.COURIER_TAG`) marks a flight and the join handler
  puts any tagged villager back on its feet. Out of sight (no player within 128 blocks) or where the way ahead isn't
  entity-ticking, the courier is parked invisible above home for a few minutes and flies back in from that direction,
  rather than walking into unloaded chunks and never coming back.
- **A preview or test holds a guardian from work** with `GiftedWork.pause(v, ticks)` and starts a job with
  `GiftedWork.now(v)`; guardians start working the moment they exist.
- **Favours live on the villager** (`persistentData`), lapse after two days, and are done through
  `PlayerInteractEvent.EntityInteract` (cancelled with `SUCCESS` so the trade screen doesn't open); without the items
  the interaction falls through to trading. Thanks go through `VillageMemory.thanked` (standing, no history entry or
  memorial) and a small vanilla gossip.

## Reusable patterns for chunks that aren't loaded

Every world event and village system was audited for unloaded and non-ticking chunks in November 2026. The rules, and
where each lives:

- **Removed is not dead.** An entity whose chunk unloads is removed with `UNLOADED_TO_CHUNK` (`shouldDestroy()` false).
  `CompanyOps.downed` once treated it as killed, which would have freed a convoy's prisoner, with rewards, when its
  escort's chunks unloaded, and recorded an unloaded prisoner as dead. Ask `CompanyOps.lost(entity)` (removed, not
  destroyed): an operation that loses track of its people is called off with no outcome. `Overloads.tick` does the same
  (an unloaded villager pauses the storm; it resumes from their saved data when they load).
  - **A whole party dying is the usual way to unload a fight** (December 2026). Everybody wakes up at home, the fight's chunks go
    within seconds, and `isRemoved()` says every foe is beaten. The new world's own fights had it too: the dungeons' rooms, the crash
    site (`reborn/Listeners`) and the first night (`nights/NightHunt`) were won, or over, with nobody there. Each now holds its place while it
    runs. A new fight does both: hold it, and never read removed as beaten.
- **Hold the place while something happens there.** `VillageTickets.hold(level, at, key[, distance])` keeps chunks
  loaded and entity-ticking (a village's worth by default, `SPOT` for one place); holding the same key elsewhere moves it,
  `releaseAll(prefix)` lets go of an operation's tickets. Overloads, sieges, raids and great meteors held one already;
  falling stars now hold their landing (moved with a push), investigations their village, convoys their village and a
  road ticket that moves every 16 blocks with them, raids the home. Release on every ending, including called off.
  - **Hold it from the first moment, not from when the trouble starts** (Trello, December 2026). `VillageIncidents`
    lets go of its load ticket as the incident begins, and a villager turning into a renegade (`Renegades.turn`, 21
    ticks) had no ticket of their own: in a village far from every player the chunks unloaded before the flash, the
    turning was dropped with the villager, and no siege ever began far away. The turning now holds
    `"turning:" + uuid` until the siege's own ticket takes over. Anything with a delay between an incident starting and
    its event holding the village needs the same. Checked in a real world by `uitest/RemoteEventsPreview`
    (`tools/remote-events-preview.init.gradle`): every kind of event started in a village 400 blocks from the player.
- **Load before you spawn.** `CompanyOps.prepare(level, at, player)` says yes only when `at` is entity-ticking;
  otherwise it holds a prep ticket (a minute) and says no, and the caller tries again (pending investigations every
  tick, `consider` every ten seconds). Spawning into an unloaded chunk puts an entity at the wrong height and outside
  everything that ticks.
- **Never touch blocks where `hasChunkAt` is false:** a read loads the chunk synchronously. Wildfire, supercell,
  blizzard, craters (`Meteors.floorUnder`), scars, rebuilding and memorials (`VillageMemory.spot`, `ruin`) all check;
  temporary snow and ice melt when their chunk next loads (`TemporaryBlocks`, recovered by `CryoEvents.chunkLoaded`).
- **To wait for a chunk you hold, ask `VillageTickets.there`,** not `hasChunkAt`: that is true from the tick the ticket is added, before the
  land is made, and reading a block of it then stops the whole server until it is (36 to 60 seconds with four people crossing).
- **Timers that catch up, not tick.** Scars and rebuilds store when they began and work out how far along they should
  be when loaded (`Scars.heal`), so a crater left alone for a week is healed on return. Attention decays by game time
  for players who are offline.
- **Gifted mobs tick only where entities tick** (`GiftedMobs.tick` checks `isPositionEntityTicking`), so guardians never
  work at the frozen edge of loaded terrain. Anything that moves an entity itself (the courier's flight) checks the
  next position is entity-ticking first, or it freezes mid-air at the border.
- **Flags saved on an entity are restored when it loads.** `NoAI`, `NoGravity` and `Invisible` are saved: the courier
  carries `GiftedWork.COURIER_TAG` while any are set, and `GiftedWork.joined` puts a tagged villager back on its feet.
  Company agents and prisoners carry tags so leftovers are turned away or let go on load (`CompanyOps.joined`).
- **Things that end up away come home.** A guardian more than `GiftedWork.HOME_REACH` from their bell walks home while
  seen and is moved home when nobody is near and home is ticking (`GiftedWork.goHome`); a freed prisoner's home is set
  to their own bell (`Renegades.guard(villager, power, bell)`), not wherever they were freed.
- **What reads only loaded things says so.** The radio's chatter reads saved state (village history, posted news) for
  any village in range, but guardians and favours only for loaded villages (`getEntitiesOfClass`); bunker radios wait
  until the Records chest is loaded (`BunkerRadios.stock`, retried every second).

## Reusable patterns for multiplayer and singleplayer

Every world event was checked for collisions, multiplayer scaling and sleep in November 2026.

- **Nothing starts for a player away from the keys (Trello #237).** `events/Afk.away(player)` is the one question:
  vanilla's `getLastActionTime` (the clock behind `player-idle-timeout`, reset by any move, turn, click or chat) older
  than `events.afkMinutes` (5; 0 turns it off); a `FakePlayer` is never away, so game tests and machines are unchanged.
  It is asked where an event *picks* a player, never mid-event: `PlayerGroups.of` leaves the away out (so village
  incidents, Eclipse awakenings and travellers never roll for them), `CompanyOps.consider` and the pending
  investigator, `SylarStalk.quiet` (sightings and the duel), Starfall's falling stars and its great meteor's pick,
  `VillagerMeltdown.awaken`, `QuietMoment.now` (the way back's pull and vision), `VibeVisions` and `Foretold.witnessed` (a painting
  waits for someone at the keys). A new event that targets a player asks it too. The admin console's player row says
  "(away: no events start for them)". Test: `events/AfkGameTests`.

- **One trouble at a time, asked in one place.** `EmergencyBand.troubled(level, at)` (a live distress call within a
  village's reach) is whether a village is already in trouble; every event that can start in a village asks it: village
  incidents (at start, after loading), Eclipse awakenings, convoys, investigators (who wait). A new village event asks it
  too, and its own call is what makes the village troubled for the others.
- **Roll by group, not by player.** `events/PlayerGroups.of(level, radius)` links players within `radius` of one another;
  village incidents and Eclipse awakenings roll once per group (256 blocks), so friends together don't multiply events
  and players apart each get the singleplayer rate. Timers kept per player share instead: when a falling star comes near
  one player, everyone within `Starfall.SHARE` has their timer pushed back with it.
- **Dedupe what players share.** One raid per home (`Raid.near` within `CompanyOps.SHARED_HOME`), with its outcome
  applied to everyone there who fought it (`Raid.settle`); one investigator per village (pending or under way). Per-player
  loops that broadcast (particles, sounds) draw each thing once (`GiftedVillagers.tick`'s `shown` set).
- **Fights scale with who is in them.** Hostile gifted mobs gain `GiftedMob.PARTY_EACH` of their health per extra
  fighter within 32 blocks, up to `PARTY_MOST`, as a transient modifier that keeps the health share and only rises
  mid-fight (`GiftedMob.party`). A convoy calls backup per extra fighter (`Convoy.backup`); a raid adds a guard per extra
  player at home. Co-operative events (calming an overload, breaking a meteor) are meant to be easier with friends: a
  great meteor's health rises with the party, but more hands still break it faster.
- **Sleep must not skip an event.** A night event either blocks sleep (`Starfall.sleep`, `CompanyOps.sleep` while a raid
  is on) or happens when the player lies down (`CompanyOps.sleep` starts a due raid), through `CanPlayerSleepEvent`
  with `OTHER_PROBLEM` and an action-bar reason, as vanilla's bed refusals read. Only act when `getProblem()` is null
  (vanilla would let them sleep).
- **Days are calendar days.** Anything a player is told lasts "days" counts on `village/Days.clock` (the overworld's
  time of day, which sleep moves on, and the clock village memories and the Eclipse use): scars, rebuild starts, quiet
  days, favours. Pacing rests (an operation's cooldown, fuses) stay in game ticks. `Days.since` never goes negative when
  an admin sets the time back.

## Reusable patterns from power traces

Marks left where powers were used (`trace/Traces`, a per-level `SavedData`). Built November 2026. What the player sees:
[power-traces.md](../power-traces.md).

- **Fed from the same place as attention:** `AbilityUseService` calls `Traces.left` after `CompanyAttention.seen`; the
  stamina a move cost decides faint (15+) or strong (30+), so the balance table decides what leaves a mark. Hostile gifted
  mobs leave trails from `GiftedMob.tickInTime` (every 100 ticks, a mark every 6 blocks, with its heading).
- **Fresh, not piled:** a mark of the same owner and kind within 5 blocks is made fresh rather than added (trails are
  never merged: each mark has its own owner id). At most 600 a level; the oldest go first.
- **Fade by the calendar** (`village/Days`), with rain adding wear; a mark's strength is worked out when asked, so an
  unloaded mark has faded by the right amount when it loads.
- **Drawn per player** (`sendParticles(player, ...)`), so a reader sees more and further than anyone else; each mark gets
  its power's particle plus a lingering coloured dust mote. The power's own particles alone (static sparks) were too
  small and short-lived to see a trail from a few blocks off.
- **Read once:** crouch-reading and a reader's passing notice are remembered per player and mark (a trail per creature),
  or every tick would repeat it. Readers are asked through `FightingStyles.hasPower`.
- **Only Vibe senses them** (Trello, November 2026: "that should be left to just Vibe"). `Traces.reader` is Vibe alone;
  the tick neither draws nor reads for anyone else, and `read` returns at once for a non-reader. The Company's sweep and
  investigators still use the marks server-side. The `draw` / `describe` non-reader paths are kept only for tests and
  admin text.
- **Reading keys include the dimension and what can be learned.** Trace ids are local to a level: global deduplication
  without the dimension silenced unrelated marks after travelling. `Traces.read` scopes both kinds of feedback by
  dimension and lets a newly gained reading power reveal the owner of a mark already examined without it.
- **Fresh evidence uses fresh witnesses.** `Traces.leave` resets `seen` to the latest use's witnesses when freshening
  a mark; OR-ing the old flag let an earlier witnessed use hide every later unseen one. `Traces.sweepNow` also checks
  the initial strength: a brand-new faint mark is exactly 0.5 strong, which once passed the strong-evidence threshold.
  `PowerTraceGameTests` covers both cases and reading across dimensions or after gaining a reading power.
- **The Company sweep** runs once a calendar day over players' unseen strong marks near villages; an investigator asks
  `Traces.fresh` before a covering village can fool him.

## Reusable patterns from travellers on the road

Parties walking between villages (`travel/Travellers`, `travel/Party` and its kinds; the Company's hunt is
`company/Pursuit`). Built November 2026. What the player sees: [travellers.md](../travellers.md).

- **One walking party, four kinds.** `Party` moves a point along a straight road at a walking pace, waiting for its
  lead, and walks each member to a slot round it (villagers through `WALK_TARGET`, a wandering trader through
  `setWanderTarget`, llamas on leads following their drover); a kind overrides `intro`, `business`, `arrive`, `fell`.
- **Travellers live where players are.** Parties hold no tickets: nobody within 160 blocks for two minutes and the party
  is gone (it reached its village unseen). Their people carry `Travellers.TAG` and are turned away on load if not live,
  as Company agents are; a family that settles is released (`Travellers.release(mob, false)`) and stays.
- **End the whole journey when a member unloads.** Treating an unloaded drover as dead dropped cargo; keeping a partial
  party left it walking against stale entity references. `Party.tick` asks `CompanyOps.lost` before checking deaths,
  ends quietly through `gone`, and `Party.over` releases every member from `Travellers.LIVE`, including dead ones.
  `Refugees.gone` cancels its pursuit too; `Pursuit.lostTrack` also checks the family, and a hunt's last capture sends
  its agents away. `TravellerLifecycleGameTests` and `PursuitLifecycleGameTests` cover unloading and every ending.
- **Rolled per group** like incidents, one party per group's roads at a time, only where there is a village to head for,
  appearing out of sight (40 to 70 blocks off, 24 from anyone) on ground that ticks.
- **Danger only with someone there.** A caravan's ambush rolls only after a player has walked with it 30 seconds;
  refugees are pursued only once a player has met them. Rewards go to whoever was within reach at the end.
- **A Company hunt that isn't about attention** is still a `CompanyOps.Op` (`Pursuit`, kind `PURSUIT`), so its agents
  get the errand rules, tickets, the leftover check and the HUD for free. Its subject is the player the family asked.
  Agents need a gap between takes and catch a player with them once a pursuit, or a huddled family went at once and the
  penalty doubled.
- **Recheck a capture target after the previous agent acts.** `Pursuit.tick` walks a snapshot of the family, but an
  earlier agent can remove someone in that same tick. Skip dead or removed targets inside the loop, or both agents
  count the same refugee as taken (`PursuitLifecycleGameTests.twoAgentsCannotTakeTheSameRefugee`).
- **A gifted traveller isn't a guardian at work:** `GiftedWork.tick` skips anyone tagged a traveller. A power run
  directly from a party's tick must still ask `Dampening.dampened`: `Healer.business` once bypassed the gifted-mob
  gate and kept mending under suppression (`TravellerLifecycleGameTests.aDampenedHealerCannotMendUntilTheirGiftReturns`).
- **Pedlars are vanilla wandering traders** with their stock replaced (`getOffers().clear()` then our `MerchantOffer`s);
  goods that need TaCZ are only offered when `PowerWeapons.ammo` returns something.

## Reusable patterns from villages that grow

Villages doing well or badly (`village/Growth`), building with `Rebuild`. Built November 2026. What the player sees:
[village-growth.md](../village-growth.md).

- **Score from what is remembered and what is there:** `VillageMemory` history (recent saves and hits, the Company), live
  guardians, kindnesses (favours done, caravans delivered: `Growth.kindness`), families taken in (`Growth.sheltered`),
  and peaceful days. Counters live on `VillageMemory.Village` and are saved with it.
- **Growth is player-fed: the notice board** (`village/Projects`). A village builds only what its board asked for and
  players filled; its mood sets how much it gathers itself (`Projects.share`: half, a quarter, nothing). Board and
  project live on `VillageMemory.Village` (`board`, `project`) and save with it. Projects are the kind's templates under
  `village/<kind>/houses/`, found by `StructureTemplateManager.listTemplates()` and named by `Projects.plan`; what one
  asks for is counted from its own blocks (`Projects.materials`: wood in planks, glass in panes, furniture and job
  blocks by what they're made of, soil, plants and snow skipped). Add a material as a `Material` branch in both
  `add` (template to need) and `worth` (item to credit).
- **Signs are black text only.** Dark green for finished lines was tried and couldn't be read on oak planks; finished
  lines say "Done (N)" instead. Lines are fitted to the sign's 90-pixel width with `Projects.width`, an estimate of the
  game's font.
- **The chest is polled and hooked.** `PlayerContainerEvent.Close` collects at once and credits the closer; the 200-tick
  pass collects hopper deliveries. Find the village by the chest that was opened (every board's chest compared with the
  menu's container, `CompoundContainer.contains` for a double chest), never by the player's nearest bell.
- **Boards go up only in real worlds.** On the game-test server every test's bell would get a board on its floor within
  ten seconds, so `Growth.tick` skips `Projects` and `discover` there (`server instanceof GameTestServer`); tests call
  `Projects.consider` themselves. Per-bell retry maps are cleared by `VillageMemory.forget` (`Projects.forgotten`):
  later batches reuse test positions, and a stale "looked recently" entry stopped the next test's board.
- **Placing a template from Java: turn the blocks, not only the positions.** `StructureTemplate.processBlockInfos`
  moves positions and runs processors but leaves every state as drawn; vanilla's `placeInWorld` then calls
  `state.mirror(...).rotate(...)` and makes a settling pass (`Block.updateFromNeighbourShapes`). `Growth.blocks` did
  neither, so every turned village house had stairs facing the wrong way and panes joined to nothing. It now rotates each
  state, `Rebuild.step` re-shapes panes, fences, walls and stairs as they're placed (`Rebuild.settles`: never doors,
  beds or tall plants, whose other half would vanish), and `Rebuild.settle` runs over a finished building.
  `VillageUpgradeGameTests` compares a turned house with vanilla's placement and checks every pane and stair.
- **A turned template grows from its origin, not its corner.** `spot`/`fits` check a footprint from a corner; with a
  rotation the template's blocks run the other way from its origin, so it was built partly on unchecked ground. Convert
  with `Growth.originFor` (the minimum of `template.getBoundingBox(settings, ZERO)`).
- **A template's floor-layer air digs trenches.** Vanilla houses carry air round their walls in layer 0; placed over
  grass it left a one-block groove beside the house. `Rebuild.step` never places air at or below a growth site's base.
- **Tiers** (`Projects.tier`): beds (`PoiTypes.HOME` within the village) plus twice what it built; hamlet under 8,
  village under 20, town from 20. Each `Plan` names the tier it needs; `Projects.grown` announces growing (never
  shrinking), remembered in `Village.tier`.
- **Rebuilding a home** (`Growth.upgrade`): homes are the village structure's own pieces
  (`structureManager().getStructureWithPieceAt(bell, StructureTags.VILLAGE)`, each `PoolElementStructurePiece`'s
  template read from `SinglePoolElement.template` by reflection, with its `toString` as a fallback) plus the ones it
  built (`Village.homes`, recorded from each growth site's `home`), less the ones torn down (`Village.replaced`), and only
  those still at least 60% standing. The new house faces the street the old one did: a vanilla house's front is its one
  jigsaw's facing (`Growth.front`), ours face north. The site clears the old house top first with no neighbour updates
  (nothing pops off; chests drop their contents), then builds (`Rebuild.replan`, `Site.clear`). **Offer only what fits
  now** (`Growth.upgradeFits`, a dry run of the same search): the preview once posted a bigger house with a neighbour in
  the way. If it no longer fits when everything's in, `Projects.start` builds the same design new.
- **Our own village buildings** are blueprints exported with `to-nbt` to `structure/village/town_house_N.nbt`, drawn in
  oak and cobblestone facing north, and recoloured per kind by `Styles` (a name swap keeping every property).
  `VillageUpgradeGameTests.theTownHouseTemplatesMatchTheirBlueprints` fails if an export is stale.
- **Villages are remembered when players come near** (`Growth.discover`, a village's own bell near them, with villagers),
  not only when something happens there, or a peaceful village would never get a board.
- **A village is not a bell: one village, one town** (`village/Towns`, December 2026). The user's pack world had one
  plains village with three bells (`plains_meeting_point_3` holds two, 8 blocks apart; Iron's Spellbooks'
  `priest_house` adds one in its tower), and each became a town with its own board, two side by side. MCA was blamed but
  had nothing to do with it (it registers no POI and places no bells): read the save first
  (`data/heroesevolved_village_memory.dat`, the `poi/` region's `minecraft:meeting` records, the chunk's structure
  starts). The one question is `Towns.same(level, a, b)`: the same village structure start
  (`getStructureWithPieceAt(bell, StructureTags.VILLAGE)`, only where the chunk is loaded), different starts are
  different villages, and otherwise bells within `Towns.NEAR` (24) blocks across the ground. `VillageMemory.of` goes
  through `find` (its own bell, a folded bell in `absorbed`, then `Towns.sibling`) before naming a town, and discovery
  asks `find`, so a second bell joins the town already there. Every caller that hands `of` a raw bell gets this for free.
- **Repairing towns made twice:** `Towns.duplicates` pairs each town with the larger one of its village (`Towns.BIGGER`:
  board, tier, built and residents, project progress), and `merge` folds it in: history, standing, homes, orders,
  owned homes; its active project becomes the kept one's if that has none, else waits in `paused`, else its gathered
  materials are credited; one still building swaps in and the kept one's waits. It waits (`Towns.waiting`) while
  either bell is unloaded or both are building. Its board comes down from the top (chest first, its things moved into
  the kept chest with `HopperBlockEntity.addItem`; leftovers drop), never a `PlayerBuilt` block, with no neighbour
  updates. `Rebuild.rekey` hands its sites to the kept bell, and `VillageMemory.absorbed` (saved) makes its bell answer
  to the kept town forever, so a site, a Company record or a stray `of` never brings it back. Growth's pass runs
  `Towns.tick` every minute; the console row "Duplicate towns" and `/heroesevolved village towns [merge]` run it now.
- **The `NEAR` rule is off on the game-test server** except inside a box a test opens with `Towns.trial`: every test's
  bell is a few blocks from the next test's, and `VillageProjectGameTests` puts a "neighbouring" bell ten blocks away on
  purpose. `TownMergeGameTests` makes the old duplicates before opening its trial, then proves both prevention and the
  merge.
- **New houses are the village's own vanilla templates** (`minecraft:village/<kind>/houses/<kind>_small_house_N`, the
  kind from the biome's `HAS_VILLAGE_*` tag), read through `StructureTemplate.palettes` by reflection and
  `processBlockInfos(..., template)` with `JigsawReplacementProcessor`, then built over two days by a growth
  `Rebuild.Site` (`Rebuild.plan`, from `Growth.grow(level, v, id)`, which tries all four turns): lowest first, over grass and flowers, its lowest layer over the soil, never over
  anything built. Drop the template's air where the world is already air, or it counts as work and the house finishes
  early (it did: at "45%" it looked done). If reflection ever fails, villages simply don't build (logged once).
- **Ground for a house:** `Growth.fits` wants natural ground within a block of level across the footprint plus a margin,
  no fluid, and nothing but air or plants up to the house's height. Paths and farmland aren't natural.
- **The donation chest identifies its village.** Choosing the player's nearest remembered bell missed contributions
  whenever another village was closer. `Projects.closed` matches the menu's real chest to a board; `donationChest`
  uses vanilla's `ChestBlock.getContainer` to collect both halves of a double chest, checking both chunks before
  reading either. `VillageProjectGameTests` covers neighbouring bells, double chests and collection without a player.
- **Decline is gentle and reversible:** a few panes, cobwebs and moss every two days, someone unseen leaving every three
  (never someone gifted, never below three), and it stops once the score climbs back to steady.

- **Ground under wild growth is the ground (December 2026).** `Growth.fits` once took the heightmap's top block as the
  ground, so a tree trunk was "not natural" and a wooded village found no room anywhere: its board said "Finding room"
  for good. `Growth.surface` walks down past `Growth.wild` (logs, leaves, saplings, flowers, bushes, cane, bamboo,
  cactus, vines; never a block with fluid, never `PlayerBuilt`), `fits` lets wild growth stand in the way, and `grade`
  digs every wild block in the footprint and its margin, top first (leaves left to decay). A village's own project that
  still finds no room for `Projects.NO_ROOM_DAYS` (1) builds one of its small houses instead
  (`Project.noRoomSince`, saved; a save from before starts counting at the next try). Test:
  `VillageGrowthGameTests.aTreeOnTheSiteIsCutDownNotInTheWay`.

## Reusable patterns from homes, markets and what players build

A home of your own (`village/Homes`), market days (`village/Markets`) and leaving players' blocks alone
(`village/PlayerBuilt`). Built November 2026. What the player sees: [village-growth.md](../village-growth.md).

- **What a player put down is one question:** `PlayerBuilt.is(level, pos)`. Marks live on the chunk (a
  `ModDataAttachments.PLAYER_BUILT` attachment, saved with it), set on `BlockEvent.EntityPlaceEvent` from any `Player`
  (fake players too). Every block write in `village/` asks it: growth sites and their footprints (`Growth.fits`, `room`),
  `Rebuild.step` (both kinds of site, and taking a house down), settling, wear, the board's footprint and mending,
  stalls, scars healing, a fallen village's ruin, memorials, guardians lighting forges and harvesting. A home with any
  mark in its box is never offered for rebuilding (`Projects.touched`). Meteors and storms are hazards, not the village,
  and don't ask.
- **Where a player lives is the other** (`village/PlayerHomes`; the user, December 27, 2026: "make sure any towns or anything from 1.0 or 2.0 don't
  build into player homes or near them"). `PlayerBuilt` answers for one block in a loaded chunk; this for a whole house, anywhere. **Whatever picks ground
  to build on asks it**, in either world: `near(level, box, r)` for one place, or `round(level, land, r)` once for a search, whose answer any thread
  may ask (`beside` leaves height out, `within` doesn't). `BESIDE` (24) for what a village or a town builds and what falls, `FAR` (64) for a whole place of
  its own, `STEP` (6) for what must stand by a bell. Asked by `Growth`, `Projects.site`, `Markets`, `Statues`, `VillageMemory`'s stones, `Paths`,
  `TownLanes`, `Camp`, `Dungeons`, `CrashSite`, `BuildGround`, `BunkerBuilder.under`, `OdessaRuins` and `LevelFive`. Not asked by what is generated with the
  land, before anybody can stand there, nor by meteors.
  - It keeps one number for each chunk players have built in (how many whole blocks, a bed, a door, a store, the box round them), saved apart from the
    chunks, so a search over a kilometre of land loads nothing. `PlayerBuilt` tells it what changed; a chunk is counted again when it is asked about, a few each
    tick, and before it unloads.
  - **Say what happens when there is nowhere left.** A search that only refuses can stop a story: `CrashSite` looks again, nearer from the fourth time
    on; a camp isn't pitched; a village's board stands at your door rather than nowhere; `Growth.spot` looks 24 blocks further out.
  - Homes a village gave away (`Homes.Owned`) are left out, or a town would stop growing round every house it sold.
  - An old house nobody marked is known by its bed, or furnace and chest, and only where it is loaded: whoever builds at a fixed
    place (`BunkerBuilder.under`, `OdessaRuins`) loads the land first. What came with a structure, a village's own houses, a camp and the bunker don't count (`ours`).
  - A test puts one down with `PlayerHomesTestSupport.house` and must take it up again (`clear`), marks and all.
- **Clear a mark when its block goes, not when someone asks to break it.** `BreakEvent` is also posted as a probe
  (`WorldMutationPolicy.canEdit`), so it can't clear marks. `BlockEvent.NeighborNotifyEvent` with an air state fires on
  real removals; `is` also drops a mark it finds on air. Without the first, a broken block's mark carried over to
  whatever stood there next (a village's wall counted as the player's).
- **A home of your own is a project with an owner and nothing to gather** (`Project.owner`, posted `READY`), queued in
  `Village.orders` ahead of the village's own projects. On finishing (`Homes.built`): every block is marked as the
  player's, each bed's POI is released from any villager (their `HOME` memory erased) and taken
  (`PoiManager.take`, saved with the POI), and the bed becomes the owner's respawn (`setRespawnPosition`), or on their
  next pass online (`Village.waking`). Work out "starts now or waits" before posting the order: posting it makes the
  board busy.
- **Board signs are buttons:** `PlayerInteractEvent.RightClickBlock` on a board sign is cancelled and answered
  (`Homes.clicked`); a second click within ten seconds says yes (`OFFERS`).
- **Market traders are vanilla wandering traders with no AI** (they stay at their stall and face the customers), tagged
  `Markets.TAG` and turned away on load if not live, like travellers. A saved market lost its traders on restart:
  `consider` takes it down and sets it up again. Prices are set when stocked (`cost`, `pays` by mood); a friend's
  discount is each offer's `setSpecialPriceDiff`, set on `EntityInteract` before the trade screen opens.
- **Stalls stand on the ground and apart.** `Markets.fit` read the first stall's canopy as ground and stacked a second
  stall on it; ground may not be a stall block (`stallBlock`), and stalls keep five blocks apart. Taking a stall down
  removes only stall blocks it recorded, top first, without neighbour updates, and never a marked one.

## Reusable patterns from villagers at work and mending

Gathering and building crews (`village/Workers`), mending what was broken (`village/Repairs`), and what real generated
villages showed (`uitest/RealVillagePreview`). Built November 2026.

- **Test on real villages, not only flat ground.** The first real-world run (`tools/real-village-preview.init.gradle`)
  found what the flat tests couldn't: ordinary villages of 13 to 17 buildings counted as hamlets (under 8 beds; now 5),
  town houses found level ground in one village of five (now `Growth.fits` takes slopes up to `SLOPE` and `grade` digs
  and lays a foundation), and a taiga square had no room for a board under its spruces (the heightmap already ignores
  leaves; the sky check is gone, and the search reaches 18 blocks).
- **A village's buildings as they were built are its structure's rigid pieces** (`Projects.pieces`: houses, meeting
  point, decor; streets follow the ground and are left out) plus `Village.homes`. `Repairs.missing` compares each with
  the world: a template block where there's now air, fire or a plant. **Baseline first** (`Village.unbuilt`): what was
  missing when a village was first looked over (generation quirks, processors) is never "repaired".
- **A hand-break is told from an explosion** by `PlayerInteractEvent.LeftClickBlock` just before the block's
  `NeighborNotifyEvent` (within 100 ticks): `PlayerBuilt.cleared` keeps the gap; a player's placement there forgets it.
- **Repairs go through the board.** `Repairs.check` turns damage into a repair project (`Projects.repair`,
  `Project.repairs`, titled `Projects.MENDING`) asking for what the missing blocks were made of (`Projects.add` over
  `Repairs.wanted`). A gathering project is parked in `Village.paused` with its progress and restored by
  `Projects.mended` the moment the last mend site finishes; a building or ready project makes repairs wait; new damage
  while gathering merges into the same project. Only once it has everything does `Projects.start` plan the mend sites
  (`Repairs.plan`, from what's missing then). A repair project's `BUILDING` stage ends when no mend site is left
  (`Repairs.mending`), not by `Growth.building`.
- **Mend sites** (`Rebuild.mend`, `Site.mend`) put template states into empty space only, start now in working hours,
  never clear rubble (that's the meteor's), and say "has mended what was broken". A struggling village needs eight
  missing blocks, so `Growth.wear` isn't undone the next minute.
- **A site needs its people:** `Rebuild.work` asks `Workers.direct`, which picks up to three members as the crew (every
  100 ticks), walks them to the next block (`WALK_TARGET`), points them at it (`LOOK_TARGET` with a `BlockPosTracker`) and
  puts the block's item in their hand (villagers draw their main hand in crossed arms; drop chance 0). No members, no
  work; nobody works while `EmergencyBand.troubled`. `Workers.placed` makes block dust (`levelEvent(2001, ...)`) and the
  odd shout through `Shouts.talk`. Hands are emptied when the site is done or the working day ends.
- **Gathering is a share a day** (`Workers.gather`): by mood and people (`rate`), catching up at most three missed days,
  carried by a villager with the material in hand (`CARRYING`, given on arrival or after `CARRY` ticks). `Project.gathered`
  saves the day; a home for a player gathers nothing.
- **A home's path is another saved construction site** (`Paths`, `Rebuild.path`, `Site.paving`), scheduled after the
  building finishes. Find the rotated lower front door and search walkable, loaded ground all the way to the bell
  square; an isolated doorstep or half-finished path must not count as a connection. Pave only natural ground,
  leaving doorsteps, crops, fluids and player marks alone, and recheck at placement. A route blocked after planning is
  retried, not marked connected. `Village.connected` remembers completed homes; `Paths.needsConnection` asks for beds,
  because `Village.homes` also records farms and workshops. Crews hold shovels and use the usual daylight/trouble rules.
  A player's finished porch may be walked across inside that owned home's footprint, but never repaved: refusing even
  to walk on the protected doorstep would leave an otherwise reachable player's home disconnected.
  Plains small house 8 has a two-block foundation and one stair: `Paths.surface` can plan one supported approach block
  over natural ground when the step down is too large. Prefer existing ground first, or the search raises every path.
- **A wall sign's back is hidden by its support.** The build schedule uses six extra wall signs on the reverse face
  (`Board.statusSign`), facing outward and numbered from that reader's left. `Projects.schedule` keeps current work,
  paving and future orders separate from the donation list; the footprint checks room on both sides. Save the next
  actual design in `Village.planned`, then promote it after paused repairs and ordered homes: choosing again when it
  posts would break what the board promised. Queue owners' names need saving even without a reputation entry
  (`VillageMemory.order_names`). `VillageProjectGameTests` covers the queue, reloads, paving and all four rotations;
  `RoadsPreview` photographs both faces and finished connections.
  The two-sided board may need a wider clearing: `Projects.BOARD_FURTHEST` reaches 28 blocks without clearing trees.
  Check a crowded taiga with `tools/real-village-preview.init.gradle -Ponly=taiga`; a flat meadow never exposed this.
- **Audit the building's own cells.** The town-house test once counted three beds in a correct two-bed home because
  its nine-block inspection radius included a neighbour. `VillageUpgradeGameTests` now checks `Site.positions` for
  beds, joined panes, stair shapes and door halves; random placement can put another building just outside a footprint.
- **An entrance tread at soil height is buried.** `Growth.buriedEntrance` compares the rotated lower door's outside
  bottom stair with the street; new construction and upgrades lift the floor one block when needed. Do not raise an
  already elevated cottage again (small house 8 needs its approach repaired instead). Keep the lifted base in
  `Rebuild.Site.base` and grade against it; the preview photographs the exposed bottom tread at eye height.
- **One shelter-or-escape decision.** `Shouts.shelterOrRun` uses the villager's loaded, roofed HOME bed, outside the
  danger and in the escape direction; blizzards allow roofs within their reach. It sets HIDING_PLACE, HIDE and a fast
  WALK_TARGET, then holds them indoors. `runFrom` clears the bell/hiding memories, or vanilla sends an evacuee back
  into the unsafe house. Both end any chat or courtship first, on both sides (`Shouts.dropEverything`): vanilla's
  gossip and trade (TradeWithVillager) and breeding walk the pair toward each other every tick, so a neighbour chatting
  with a villager in meltdown stood beside him to the end, his side of the chat pulling hers back (December 19, 2026;
  `VillagerMeltdownGameTests.aNeighbourChattingWithHimStillRuns`). Any order given through WALK_TARGET must end
  whatever else is writing it each tick. Renegades respond from the turning flash and throughout their siege; overloads keep safe
  hiding places refreshed after people leave the storm's reach. `VillagePanic` reuses the positional panic voices for
  turns, renegade distress and live storms, following nearby moving villagers rather than only the event's centre.

## Reusable patterns from chained consequences and the blackout (December 2026)

What the player sees: [gifted-mobs.md](../gifted-mobs.md) (the Mark, bringing them back), [emergency-band.md](../emergency-band.md)
(meltdown answers, guardians answering calls), [company-notices.md](../company-notices.md) (the taken),
[travellers.md](../travellers.md), [eclipse.md](../eclipse.md) (the blackout).

- **Totality silences powers only in the Overworld** (`EclipseService.arePowersSuppressed`, December 2026, the
  user's choice): it once asked only the phase, so the End fight, the Nether and the past lost every power too. Every
  power asks that one question; never test `isTotality` alone for "is this power off".
- **A threat to someone is a telegraph with answers, not a timer.** The renegade's blow on its own village lands only
  after its Mark has closed (`Renegades.mayHurt`: `prey == villager && closed`), and `tickMark` checks each answer when
  the ring closes (a player within `GUARD_REACH`, `Mercy.held`, `ESCAPE` blocks off) or at once (carried, sheltered).
  The numbers live in `gifted/SiegeGeometry`, which `GiftArt.mark` also reads. A new "save the victim" mechanic adds a
  branch to `tickMark`, not a second timer.
- **"Held" is one question.** `Mercy.held(mob)` (dampened, frozen, stopped, contained, embedded, carried, staggered) is
  asked by both the Mark and the reach; ask it, don't re-list the powers.
- **Bringing someone back restores who they were.** `Renegades.convert` saves the villager's `VillagerData` under
  `Renegades.WAS`; `Mercy.swap` makes a villager there, restores it, `Villagers.enter`s it, gives the gift back good and
  `Renegades.guard`s their home. Anything that turns a person into a mob keeps `WAS` so this works (Company assets too).
- **One shared list in saved data is shared by every test running.** `Taken` is one `SavedData`; a test that calls
  `Taken.clear` deletes the people of every other test mid-run (the asset test failed "A day later the Company brings
  them"). Tests remove only their own (`Taken.forget(level, id)`) and look their own entry up by id. The same holds for
  any static registry (`CallAnswers.recruit` takes a predicate so a test recruits only its own guardians).
- **Tag after registering, or guard the join by `loadedFromDisk`.** `Taken.joined` cancelled any tagged asset not yet in
  `ASSETS`, and `bring` tags it before `addFreshEntity`, so every new asset was refused (null from `bring`). A join guard
  that throws out stale entities checks `event.loadedFromDisk()`; `Blackout.joined` does the same.
- **Bystanders in thanks are other tests' players.** `VillageMemory.record` raises Company attention for the hero and
  everyone in `present`. With a 48-block "present" and `there.getFirst()` as the fallback hero, the refugees' arrival
  thanked a neighbouring test's player (a pursuit test read 22 attention, not 10). Pick the fallback hero by distance
  and keep "present" to who was really there (`Refugees.arrive`: 24 blocks).
- **Help from elsewhere is one class.** `CallAnswers` recruits good `GUARDIAN` gifts of other villages for calls in
  `ANSWERED` (troubles a gift can fight) after `HEARD_TICKS`, walks them while seen (`GiftedWork.seen`), and moves them to
  the edge when their time on the road is up and the edge is entity-ticking. `GiftedWork.tick` skips anyone answering.
- **"Under a roof" is read from the blocks.** `Level.canSeeSky` reads sky light, which lags a block placed or broken (a
  roof put over a test player didn't count), and the `MOTION_BLOCKING` heightmap counts glass and the barrier roof every
  game test structure is encased in (every test player read as indoors). `Blackout.roofed` walks up from the eye to the
  `WORLD_SURFACE` height and asks `propagatesSkylightDown` of each block.
- **Totality is "dark" for anyone who asks.** `Blackout.sunGone` (no sun burn, `mixin/SunlessBurnMixin`) and
  `CompanyOps.dark` (raids) both ask `EclipseService.isTotality`; a raid remembers it came at totality (`Raid.byEclipse`)
  so it ends, with its own line, when the light comes back.
- **A world event that spawns monsters** telegraphs each one at a fixed spot (`Blackout.rise`, `BLACKOUT_RISE` for
  `RISE_TICKS`), counts what is out plus what is coming against a cap (`near`), skips Peaceful and `doMobSpawning`
  false, tags what it made, keeps the live ones in a set pruned each second, and unmakes them when it ends (undead
  ignite, the rest sink with a set piece). Test-side, `clearNear` removes only one test's cracks and creatures.
- **Admin rows:** Blackout (Send a wave, Ring the bells, Light returns, Cancel = `Blackout.callOff`, which stops this
  totality's waves until the light is back); gifts (Mark now = `Renegades.hurry`, Bring back = `Mercy.bringBack`; cancel
  also `CallAnswers.clear`); company (taken count, Bring the taken). Commands: `/heroesevolved eclipse blackout [stop]`,
  `/heroesevolved company taken [bring|release]`.

## Reusable patterns from events in the wild (December 2026)

The salvage race (`company/Salvage`), holding camps (`company/Camp`), the fugitive (`travel/Fugitive`) and Isaac's
paintings (`foretold/`). What the player sees: [company-notices.md](../company-notices.md) ("Where the taken are held",
"The salvage race"), [travellers.md](../travellers.md) ("A fugitive"), [isaacs-paintings.md](../isaacs-paintings.md).

- **An operation of a place has no subject.** `CompanyOps.Op.subject` may be null (a crater, a camp): it then takes no
  player's one-operation slot, `finish` sets nobody's next operation, `subjectGone` is false, and the log says `who(op)`.
  `stops(agent, p)` decides who it fights (a salvage team: anyone within `GUARDING` of the crater while they dig; a
  camp: whoever fought it, or was seen inside). `hurtBy(p, agent)` and `holds(entity)` are the hooks for "someone hit one
  of mine" and "this villager is my prisoner" (`CompanyOps.joined` turns away a `Camp.PRISONER` loaded without its camp).
- **Scenery that must go away is `TemporaryBlocks`.** Each block remembers what was there and comes back at expiry, at
  `restore`, across a restart (chunk attachment) and at server stop. Never `setBlock` scenery an event must take down.
  A whole site goes through `TemporaryBlocks.scenery(level, pos, state, duration[, quiet])`, which builds over any
  ground (not logs, leaves, unbreakable blocks or fluids but water); `MAXIMUM_PLACED` is 12,000 so a camp fits.
- **A site is a blueprint with markers, placed as scenery (the camp, December 2026).** `company_camp.blueprint` is
  drafted by `tools/draft-company-camp.py` (change the script, never the file). `Camp.build` reads every spot the
  operation needs from markers (`@guard`, `@patrol`, `@drone`, `@prisoner`, `@suppressor`, `@cell:gate`, `@cell:bar`,
  `@lamp`, `@sign:*`) through `Blueprint.cells()`, and `CampLayout` holds the numbers the server and `CompanyArt`'s
  floodlight beams both read; `theCampsPlanMarksEverySpotItReads` fails when a marker and `CampLayout` disagree. Place
  solid cells first, then what hangs or stands on them (lanterns, signs, carpets, ladders, buttons), and restore in
  reverse order (`Camp.unbuild`), or a lantern pops off before its post comes back.
- **Level the pad, ease its edge, keep each column's soil.** `Camp.level` brings every column inside the fence to the
  camp's floor and eases the next `CampLayout.FEATHER` blocks out to the land (a rounded lerp), filling with the
  column's own soil under its own surface, or cutting from the top and putting the surface back; it skips water, logs,
  leaves and block entities, and `Camp.suitable` refuses ground rougher than `ROUGH`, a trunk in the fence, or leaves
  over the yard.
- **Find a site's floor with `Camp.land`, not `CompanyOps.ground`.** `ground` finds the first place to stand near a
  height; searched from where someone was taken, in a wood that was the canopy, and after six refused tries the camp
  was pitched there anyway, on the treetops (December 2026). `land` takes the surface without leaves and walks down
  any trunk to the soil. The automatic search and both admin commands use it; tests that place a camp on a chosen spot
  call `Camp.pitch` with that spot (`aCampStandsOnTheLandUnderTreesNotOnTheirLeaves`). Blueprint columns past the fence
  ride the eased ground, so the ruts outside the gate sit on the slope.
- **Clear plants quietly before building over them.** Flowers are `BushBlock`s, not `canBeReplaced`, so a flower left
  on a column that was cut popped as an item and was never recorded; and taking one half of tall grass away with
  neighbour updates turned the other half to air unrecorded. `Camp.clearPlant` clears both halves through
  `TemporaryBlocks.scenery(..., quiet)`, which sets `UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE` (`UPDATE_CLIENTS` alone still
  reshapes neighbours). For the same reason `TemporaryBlocks.melt` puts half of a pair (a door, tall grass) back
  without reshaping the other half: the field office's door, restored upper half first, collapsed its lower half and
  the grass under it was never put back. The camp's blocks drop nothing when broken (`Camp.drops`, a
  `BlockDropsEvent`), so a camp is never a farm for iron bars and sea lanterns.
- **Photograph a site on rolling ground with trees.** `tools/camp-preview.init.gradle` (`uitest/CampPreview`, flag
  `heroes.preview.camp`) raises hills, grass, flowers and trees far from spawn, pitches a camp with its guards,
  Suppressor, drones and prisoner, shoots it by day and night from the air, the road, the yard and the side, then
  strikes it and counts every block that differs from before (it must be 0).
- **A world event that happens far from its cause skips game tests.** A camp 96 to 160 blocks off, or a recovery team
  for a test's meteor, lands in another test's arena. `Camp.taken` and `Salvage.landed` return on a `GameTestServer`
  (as `Growth` does); tests call `Camp.pitch` and `Salvage.start` directly, where they choose the spot.
- **Who helped them is spared.** A pursuit that a player cooperated with (`Pursuit.cooperated`) never targets them; one
  that is `hold`ing (questioning) targets only who fought; a hidden fugitive (`Pursuit.HIDING`) is skipped by every
  agent; one who fights back (`Pursuit.RESISTS`) is fought down to `WORN` health before being taken. `MobMoves.foe`
  makes a good gift a foe of exactly the agents whose pursuit is `after` it, so a guardian fugitive fights back.
- **A party sets its own pace** (`Party.pace()`; the fugitive runs at `Fugitive.RUN`, stops for the dialogue and while
  hiding). A choice made in a dialogue is one method (`Fugitive.choose`) that tests call through `decide`, so a test
  never needs the dialogue screen; `Dialogue.start`'s `onEnd` makes walking away a choice too.
- **Start a conversation close by.** `Dialogue` left anyone more than `Dialogue.REACH` (10) from the
  speaker (it now holds whoever it began with where they stood), so a talk begun at a party's `TOLD` (24) shut the box at once and its `onEnd` sent the fugitive running.
  Met far off, they call out and run up first (`Fugitive.approach`, asking within `ASK`); copy it for anyone who
  starts a talk on sight. Test from across the room (`metFromFurtherThanTalkReachesTheyRunUpToYouToAsk`).
- **Light is drawn in the glow pass only.** A set piece's art runs in every `Canvas` pass; the camp's floodlight
  cones, drawn in the solid pass too, were opaque cream posts. Return unless `c.glow()` (as the drone's
  searchlight does), and fade a beam to nothing at its far end with its end circle square to it (`CompanyArt.beam`).
- **Search for footing from the floor under a roof.** `CompanyOps.ground` looks from two blocks up, so under the
  first camp's canopy it found the roof and a guard stood on it; `Camp` asks from `y - 2` for its guards, the
  Suppressor and the patrol corners (the pens and tents have roofs too).
- **A painting is a locked map.** `Painting.make` creates map data with `MapItem.create`, locks it (`data.locked()`, so
  `MapItem.inventoryTick` never redraws it), writes 128 by 128 colours raycast from the real terrain (`Land` reads
  loaded heightmaps and `MapColor`s, and a coarse generator height where nothing is loaded), and tags the stack with
  `CUSTOM_DATA` (`Painting.TAG`: id, kind, day, hours) that the server (`Foretold.carries`) and the tooltip
  (`client/PaintingTooltips`) both read. A map colour byte is `MapColor.id * 4 + brightness`.
- **Loot for our own chests is a global loot modifier keyed by table.** `IsaacLoot` (registered on
  `GLOBAL_LOOT_MODIFIER_SERIALIZERS`, listed in `data/neoforge/loot_modifiers/global_loot_modifiers.json`) reads a map
  of table id to chance and makes the item from the chest's `ORIGIN` when it is first filled, so the painting shows the
  land round that chest. The ruins' loot tables themselves stay as the generator wrote them.
- **A foretold event waits for a witness.** `Foretold.tick` fires only on its day (or up to `LAPSE_DAYS` after), in its
  hours, with a player within `WITNESS` and the spot entity-ticking; then it calls the event's own start
  (`Meteors.greatAt`, `Travellers.start`, `VillageIncidents.requestAt`), never a copy of it. Tests `hurry` their own
  prophecy and `forget` it after (the list is saved data shared by every test running).
- **Admin rows:** company (Salvage team = `CompanyCommands.salvageFor`, Holding camp = `campFor`; cancel also clears
  camps and teams waiting, through `CompanyOps.callOffAll`), travellers (one button per kind, cancel =
  `Travellers.clearAll`), foretold (Paint a meteor/fugitive/trouble, Due now; cancel = `Foretold.clear`). Commands:
  `/heroesevolved company salvage|camp [hurry]`, `/heroesevolved travel fugitive`, `/heroesevolved foretell ...`.

## Reusable patterns from door knocks (December 2026)

Two agents knock on a player's door by day and ask whether they've seen anyone doing anything odd (`company/Canvass`,
kind `CANVASS`); what the Company has written down lives in `company/CompanyRecords` (overworld `SavedData`: doors,
names given, people detained) and comes out as the lead's **Canvass Log** when he is killed. What the player sees:
[company-notices.md](../company-notices.md), "At your door". Tests: `CanvassGameTests` (14, each in its own
`company.canvass.*` batch, in a plank hut with an east door built by the test). Photographs:
`tools/canvass-preview.init.gradle` (`uitest/CanvassPreview`, 13 shots, [previews.md](previews.md)).

- **Who is asked is one question,** `Canvass.eligible`: anyone Noticed, anyone named to the Company, and anyone whose
  bed is within `NEIGHBOURS` (96) of a site the Company watches (`CompanyAttention.watchedSites`) or of an online
  Noticed player's home, power or not. Never Hunted (a raid comes instead). The admin row reads the same method.
- **A visit is scheduled on the calendar, not ticks.** `File.knockDue` is a `Days.clock` time: planned a quarter to a
  day and a half after a player first becomes eligible, then 5 to 8 days after each visit (2 to 3 after a threat, an
  unanswered door or nobody home). `consider` resets a past due time to "unplanned" while a player is ineligible, so a
  player who becomes Noticed after a month isn't knocked on that minute. Housemates within `SHARED_HOME` share a visit
  and its next date.
- **Words are capped below Watched.** What is said at a door (`TIP`, `THREAT`) goes through `CompanyAttention.hearsay`,
  which never lifts anyone past `HEARSAY_CAP` (just under Watched): a rumour can bring a knock, never a raid. Deeds
  (hurting or killing an agent, Company property found) use `raise` as before.
- **Find the front door by the roof.** `Canvass.door` scans for door lower halves near the bed; a front door has one
  side open to the sky (`Blackout.roofed`), and failing that the outside is the side farther from the bed. No door at
  all (a bed in the open, a cave) and they walk up to the player instead. The outside cell must be standable.
- **Knock with the door's own sound** (`getSoundType().getHitSound()`, three raps a cycle), so an iron or bamboo door
  sounds like itself; answering is standing within `TALK` of the lead with a clear line, or using him.
- **A choice is one method tests call.** Every answer goes through `Canvass.choose`; `decide(answer, target, story)`
  lets a test pick without the dialogue screen, and `Dialogue.start`'s `onEnd` makes walking out of the box an answer
  (`SILENT`). Claire and Sylar are `STORY_NAME`: neutral, no search, no credit.
- **A search takes only Company property** (`Canvass.contraband`: Helixite, Nullifiers and Longshots, dampener rounds
  via `PowerWeapons.isAmmo` and `TaczLink.ammoId`, books marked as Company paper). The searchers open a container's lid
  for `LOOK_TICKS`, take into `evidence`, and drop all of it when killed; the player is told what went.
- **Dress an agent before he is in the world** (`Op.spawn(role, at, yaw, dress)`). The door partner was created holding
  his Glock, then given the Nullifier and holstered in the same tick: his hand was empty on the server, but a living
  entity sends a hand only when it differs from the last tick's, and empty matched empty, so every client drew the Glock
  held out in front of him for the whole visit (it looked like aiming). Found by photographing it, not by a test: the
  preview now checks the hand the client sees.
- **Who is in a raid is one question:** `CompanyOps.kind(p)` is the subject's own operation, or RAID for anyone else
  `Raid.around(p)` finds within `REACH` of the home. The raid tells everyone within `GONE` every second and once more as
  it finishes (`tellAround`; `CompanyAttention.sync` sends only changes), and the client's ring and the raid's music
  (`client/sound/RaidMusic`, [audio.md](audio.md)) both follow it. Test players out of reach go straight up, not out to
  the side, where they stand in a neighbouring test's arena (its raid counted one and brought a fourth agent).
- **A notebook isn't a gun.** `CompanyAgentEntity.standDown` holstered whatever was in the main hand, so the lead's
  writable book went to his hip; it now holsters only a TaCZ gun with the hip empty. `carryNullifier` puts a Nullifier
  on an agent; `GunGoal` fires it first at the gifted (`CompanyAgentEntity.gifted`) until `Dampening.dampened`, then the
  Glock. `menace` draws and aims without firing.
- **Hurry for tests and admins:** `Canvass.hurry()` moves a visit to its next stage (walk → at the door; knocking →
  the last knock), as `Salvage.hurry` does.
- **Admin row:** company, button "Door knock" (`CompanyCommands.startFor("knock")`: at the bed if within 64, else where
  the player stands) and a status line from `AdminEvents.doorKnock` (a visit's stage, or the next knock in days and
  whether someone named them); cancel calls it off through `CompanyOps.callOffAll`. Command:
  `/heroesevolved company knock [player]`.

## Reusable patterns from the combat raid (December 2026)

The Hunted raid comes in waves of kitted agents who fight from cover (`company/Raid`, `Squad`, `RaidTactics`, `Cover`,
`FieldTech`, `RaidPylons`, `Breacher`, `Flashbang`; numbers in `CompanyGeometry`, "the combat raid"). What the player
sees: [company-notices.md](../company-notices.md), "The raid".

- **Waves are one raid, not four.** `Raid.WAVES` lists each wave's kits; `spawnWave(n)` brings one in from a quarter
  turn round the house (`sideFor`), at the first wave's distance, so a test's or preview's raid started with its own way
  in keeps every wave inside its arena. A wave down starts `lull`; `coming()` still checks dawn, the subject down and
  leaving during it. `lastWave()` (tests, previews) and `nextWave()` (admin, `/heroesevolved company raid wave`) skip
  ahead; tests that used to kill "every agent" call `lastWave()` first.
- **A kit is not a role.** `Role` (GUARD, SUPPRESSOR) is synced and drawn; `CompanyAgentEntity.Kit` (RIFLEMAN,
  NULLIFIER, BREACHER, FIELD_TECH) is server-only, saved, and set by `kit(...)` in `Op.spawn`'s dress step (before he
  joins the world, or clients see the Glock). `reach()` and `burst()` follow the kit.
- **Cover is pure geometry** (`Cover.find`/`holds`/`hidden`): a standable block whose crouched chest
  (`CROUCH_CHEST`) the threat's eyes can't see, with a place to shoot from (the same block if his standing eyes clear
  the wall, a neighbour otherwise). Candidates are scored cheaply first, then only the best 80 get clips. The crouching
  box is `CROUCH_HEIGHT` tall (`getDefaultDimensions`), so cover really stops bullets; the renderer sets `crouching`
  from the pose.
- **Arrive by block, not distance.** A path stops about half a block short of a block's middle, so "within .45" was
  never reached and the agent stood forever: `RaidTactics` counts him there when `blockPosition()` is the cover's
  block, and walks the last step with `MoveControl.setWantedPosition` (`walk`).
- **The squad shares one answer each:** `Squad.taken` (no two in one spot), `mayRun` (half at most), `flanker`, and
  `unseen`/`still` (counted from `Raid.coming` every tick, reset only after `Squad.FOUND` ticks of sight, so the agent
  who finds a hider has a second to throw before the count resets).
- **The gun goal asks the tactics.** `GunGoal.tick` calls `RaidTactics.tick(...)`, which moves him and says whether
  he may fire; `fired()` after a burst puts him back down; `struck()` from `hurt` drops him at once. Reloads finish
  wherever he is. Agents without a squad keep the old stand-and-shoot.
- **A job with its own reach picks its cover by that reach.** A field tech fighting from a rifleman's cover (about 11
  blocks) never came inside `PYLON_REACH` (10) to kneel, so in the preview he set no pylon at all. `RaidTactics.open`
  now gives a tech still carrying a pylon cover within `PYLON_REACH - 1` (best 7) and closes him in while strafing;
  `aFieldTechFromAfarComesNearEnoughToSetHisPylon` holds it. Give any new job (a medic, a demolitions man) its range
  the same way.
- **A placed block a raid owns** (`RaidPylons`): registered by position, removed when the raid finishes, and the block
  entity's `company` flag removes it on its own tick if no live raid owns it (a restart). Break, explosion and four
  player hits (`PowerWeapons.hitBlock` for bullets, `ProjectileImpactEvent` for arrows, bullets skipped there) all
  drain it first, so it always drops empty. Draining the RF was not enough: `fill` used to seat a full Corona Cell in
  every deployed pylon and `onRemove` dropped it, so each pylon paid out a free full cell, a player could swap a spent
  cell for it on a live one, and a Range Upgrade fitted to one vanished with the raid. A `company` dampener now gets
  no cell, drops none and refuses cells and upgrades (`AbilityDampenerBlock.refuse`): whatever the enemy's kit holds
  must be the enemy's. Test: `DampenerGameTests.aRaidPylonTakesNoCellOrUpgradeAndLeavesNothing`.
- **A thrown thing on a fixed arc:** `Flashbang` moves a no-gravity `ItemEntity` along its own parabola for
  `BANG_FLIGHT` ticks (exact for tests), then drops it; `Flashbang.clear` checks the same arc before a breacher throws.
  The ring fills by `CompanyGeometry.bangRing`.
- **Goals at priority 0 interrupt the gun goal** (`FieldTech`, `Breacher`); one at the same priority as a running goal
  never would. A goal registered in `registerGoals` runs before the subclass's field initialisers: leave the field
  holding it (`fieldTech`) without an initialiser.
- **Wait a tick for the Suppressor's quiet.** `SuppressorField.update` runs in his `aiStep`, so a test checks
  `suppresses` a tick or two after the wave that brings him.
- **Test players near other tests add men:** a wave counts every other survival player within `REACH`, and other
  tests' players can be that close in a full run. Check at least the base count.
- **Admin row:** company, button "Next raid wave"; the status line adds `Raid.describe()` for a raid the player is in.
- **Photographs:** `tools/raid-preview.init.gradle` (`uitest/RaidPreview`, flag `heroes.preview.raid`).

## Reusable patterns from keeping village troubles up to date with every power (Trello #147, December 2026)

- **What each power does for a trouble lives in one table: `village/PowerAnswers`.** `row(path, trouble)` has a case
  for every power's path; a power with nothing of its own returns `null` (it is told so, then what anyone can do), and
  the `default` returns `UNDECIDED`. `PowerAnswersGameTests.everyPowerHasDecidedWhatItDoesForAVillageInTrouble` fails
  for any registered, non-retired power still undecided, so **a new power must add its case** (a line or `null`) for
  meltdowns, the three storms and renegades. Before this, nine powers added since the events were written (Matter
  Assembly, Telekinesis, Vibe, the new Electro nodes...) had no say in any of them.
- **A lesson must not promise what the server doesn't do.** The table test ties the words to the code: a line says
  "twice as fast" exactly when `Overloads.twice(player, storm)` is true, and the meltdown shield sentence is appended
  exactly when `NuclearShields.makesShields(power)`. Change the rule there and the words follow (or the test fails).
- **Teach once per event, to whoever sees or hears it.** `PowerAnswers.teach(player, trouble, taught)` sends the
  power's line (aqua) then what anyone can do (gray) and records the UUID in the event's own `taught` set
  (`Meltdown.taught`, `Overload.taught`, `Terror.taught`). Each event calls it from its bar update for
  `EmergencyBand.sawOrHeard(...)`, so a radio listener far off learns it too and nobody is told twice.
- **"Calms twice as fast" is one question: `Overloads.twice`** (telepath, the storm's own power, a Mimic, Pyrokinesis
  against a blizzard, Hydrokinesis against a wildfire). `calm()` reads it; never write a second list.
- **A countdown that can run at a fraction of the pace keeps an accumulator,** not a rounded step: `Overload.pace`
  adds `Overloads.pace(o)` each tick (soaked wildfire 0.5, slowed time `1 / interval`) and takes one off the fuse per
  whole point, as `Meltdown.pace` already did. Slowed time is asked once, through `VillagerMeltdown.slowed(entity)`
  (`1 / TimeSlowService.mobInterval`), by both countdowns: a countdown that runs on the server tick is not slowed by
  the entity-tick skipping Between Seconds does, so it must ask.
- **A blast covers the village through `NuclearShields.cover(target, center, damage, COVER)`,** the same call meteors
  use; `brace` alone only saved the shield-maker. `NuclearFallout`'s wave uses `cover` for every nuclear blast, so a
  meltdown, a Critical Mass and the awakening all let a shield-maker cover villagers and allies within 6 blocks.
- **New holds join `Mercy.held`,** the renegade's one question for "can it act on its mark or be reached": a
  telekinetic's Grip (`TelekinesisService.isHeld`), an Earth Gauntlet pin (`Stones.pinned`), a shapeshifter's grab
  (`ShapeshiftInstinct.held`), a taser (`weapons.Stun.held`), and `Captives.bound` for everything on 2.0's kit (a Dead Short kept
  closed among them). When a power gains a hold on creatures, add its branch there.
- **A trouble that isn't the village's own still goes through the band.** Sylar's Ultimatum (Trello #241) added
  `Trouble.SYLAR` (brass flare in `VillageArt.FLARE`, by ordinal, so append): `EmergencyBand.call` while his clockwork
  or collar ticks, `PowerAnswers` rows for every power and an `anyone` line from `SylarUltimatum`'s constants, and
  `VillageMemory.record` / `Rebuild` for the ending. Its notes are in the bosses skill's built-bosses.md.
- **Tests:** `PowerAnswersGameTests` (the table, the lesson, the holds), `VillagerMeltdownGameTests`
  (`slowedTimeSlowsHisCountdown`, `aShieldCoversHisNeighboursFromTheBlast`), `OverloadGameTests`
  (`waterCalmsAWildfireTwiceAsFastAndSoakingSlowsIt`, `slowedTimeSlowsAStormsCountdown`). The meltdown tests borrow
  `radiation/MeltdownFieldGameTests.suit`, so a focused run with the structure script must include that file.

## What is a village, and how far it reaches (December 21, 2026)

The user's family, brought home with Minecraft Comes Alive, became a village with a name and a board, and a village that
had grown past 64 blocks stopped counting its own people. Both questions now live in `village/Villages`; ask there.
Player docs: [village-growth.md](../village-growth.md#only-the-world-makes-villages). Tests: `PopulationGameTests`
(`aFamilyRoundAPlayersOwnBellIsNoTown`, `aTownThatGrowsCountsEveryoneInIt`).

- **Is there a village here?** `Villages.hasBell`, `bell`, `nearestBell`, `inVillage`. They skip a bell a player put down
  (`townBell`, from `PlayerBuilt`'s marks) unless it stands in a generated village or a town is remembered there.
  **Never search `PoiTypes.MEETING` yourself:** every direct search was a way for a home to become a town.
- **How far does it reach?** `Villages.reach(level, bell)`, `within`, `members`, `belongs`, never `Villages.RADIUS`, which
  is only the least a village reaches. `measure` widens it at each count, by its generated buildings, the homes it built
  and its people's beds and work (nearest first, so a street built outward counts all the way), and never narrows it.
  Where two towns meet, `owns` gives a spot to the nearer bell.
- **A bell out of sight keeps its last answer.** `PlayerBuilt` marks live in the chunk, so `townBell` notes home bells in
  `VillageMemory` as they are placed and never loads a chunk to look.
- **Village life runs in both worlds.** Loop over `Villages.worlds(server)`, or take `Villages.world(level)` for the
  one a player means. Never write `server.overworld()` for a village system: the new world's towns stood still until
  each loop was changed. The Eclipse, Starfall, the Company and Isaac's paintings stay in the Overworld on purpose.
  What such a loop remembers from one pass to the next is kept for each world (`Settlers.ROLLED`): one "last day" for
  both let the old world's towns roll first, and nobody in the new world ever set out for another town.
- **The count is a roll of names, not a head count** (`State.roll`: each person and where they were last seen). A town
  wider than what is loaded still counts people in its unloaded end; someone missing from a part that is loaded, or who
  died or was taken (`Settlers.gone`), is struck off.
- **Someone who sets out leaves the roll.** `Settlers.travel` strikes them off the old town's list before taking away
  their mark; before that, a town counted people it had sent away. Only the big test runs caught it.
- **The board's place is one question:** `Projects.site` (the town hall's `@board` marker first, then the ground by the
  bell). A hall's board has `walls`: its signs and chest are cells along the lobby's side walls, measured from that marker,
  so ask `Board` for a cell or the way it faces (`sign`, `front`, `statusSign`, `back`, `postSign`, `postFacing`, `chest`,
  `counter`) and never work it out from `facing`. Moving a board that already stands is `Projects.toTheWalls`: the new one
  goes up first, then `Towns.takeDown` hands it the old chest's things. A town's kind is `Growth.TOWN`; `Growth.place`
  seats a new building on an empty lot first.
- **A test's bell** set with `setBlock` has no player's mark, so it is a village's. To test a home, mark it with
  `PlayerBuilt`; to keep two tests' towns apart, use `rememberApart`.

## Reusable patterns from town population (Trello #236, December 2026)

Code: `village/Settlers` (counting, moving in, a town coming back, people walking between towns), `travel/Wanderer`, the
post signs in `village/Projects` (`Board.postSign`, `posts`), coordinates and far-call time in `radio/EmergencyBand`
(`coords`, `grace`) and `radio/BandChatter` (every `Option` and `Said` carries a `where`). Player docs:
[village-growth.md](../village-growth.md#how-many-live-there), [travellers.md](../travellers.md#a-wanderer),
[emergency-band.md](../emergency-band.md#time-to-get-there), [living-radio.md](../living-radio.md). Tests:
`PopulationGameTests`.

- **Who lives where is a mark on the villager, in persistent data** (`Settlers.TOWN`, the bell's `asLong`), never a
  scoreboard tag: `Villagers.staysAsIs` reads every `heroesevolved_` tag as "a scene holds them", and MCA's swap would
  stop. Persistent data survives a save and load (walking between towns) and MCA's NBT swap. `VillageMemory.find`
  follows absorbed bells, so a mark from a town that was folded into another still finds the kept one.
- **"From elsewhere" is asked once, in `Settlers.consider`:** a mark naming another town (unless their bed is inside
  this one, `bedHere`), or no mark and a bed or job more than `ELSEWHERE` blocks off (`fromAfar`). Natives are whoever
  is unmarked at a town's first count (`State.censused`). Two traps: re-marking anyone who walks near another bell
  (a neighbour's villager who strolled over would change towns), and a dwell timer that never resets (someone who
  left and came back an hour later moved in at once). `stayed` keeps a last-seen tick and restarts after two missed
  passes.
- **Taking a bed is `PoiManager.take`, as vanilla's own `AcquirePoi` does,** then `HOME` set in the brain. Letting go
  is `Villager.releasePoi(type)` per memory (`releaseAllPois` is private), then `eraseMemory`. Check `hasMemoryValue`
  first: MCA's brain has the modules but the memory may be empty.
- **Someone between towns is saved whole off the world** (`Settlers.travel`: `Entity.save` into a `Migrant` on the
  destination's `State.incoming`, then discard) and made again with `EntityType.create(tag, level)` when the town is
  next loaded. Bring them in through `Villagers.returning`, never `addFreshEntity` alone: a plain villager must go
  through `enter` (MCA swaps it), and an MCA person is added as is. Clear `HOME`/`JOB_SITE`/`MEETING_POINT` from the
  saved brain before adding them, or they walk back to a bed in a town they left. If their old UUID is somehow still
  in the world, give them a new one. An entity already removed by unloading is saved but not discarded again.
- **Every party kind is appended to `Party.Kind`,** because the admin's Travellers buttons map to it by ordinal
  (`ForetoldGameTests` checks the count matches). A party a player leads (`Party.led`) skips the road, staying and
  leaving altogether, and moves its own `center` in `business`, or the unseen check (which measures from `center`)
  sends it away while the player is right beside it.
- **A dialogue menu that comes back to itself** is a method that adds an `ask` whose options each say their answer
  and then call the method again on `then` (`Wanderer.menu`). Options are built lazily, so the recursion only runs as
  far as the player goes; keep a set of what was asked to drop answered questions. The box shows at most 8 replies.
- **Grace for far calls is one function, `EmergencyBand.grace(level, at)`,** added to each countdown where it starts
  (meltdown and overload fuses, a renegade's first kill, a great meteor's fall). It measures to the nearest
  non-spectator player and gives nothing past the band's range (nobody would hear it).
- **Game tests never run the automatic passes** (`Settlers.tick` returns on `GameTestServer`): every test's bell is a
  few blocks from the next, and people would move between them. Tests call `Settlers.consider`, `send` and `arrivals`.

- **A town further out than the test's own ground waits for its chunks with wall-clock time.** The migration test's
  towns 35 blocks either side passed alone after a fixed 20-tick wait and failed under the full suite ("Both towns are
  loaded and ticking"): a game-test server can run many ticks before the chunk workers catch up. Force the chunks, then
  pump chunk work in `managedBlock` until every town is entity-ticking (`PopulationGameTests.ticking`, after
  `ProjectileRangeGameTests.ready`).
- **A party member in a dialogue box is turned toward the player every tick** (`Wanderer.business`: stop the
  navigation, `setLookAt`, set the body and head yaw). Setting it once when the talk starts isn't enough: the villager
  brain turned the wanderer's back to the reader within a few seconds, which the preview caught.
- **Dialogue screenshots wait for the line to finish typing** (`PopulationPreview.shotWhenTyped`, polling
  `DialogueScreen.typed()` with a cap) rather than a fixed tick: the hello and the old-days story were caught half
  typed.

## Reusable patterns from capture: downed, cuffs and a player held in a camp (December 2026)

Players: [company-notices.md](../company-notices.md), "Downed and captured". Code: `capture/` (`Downed`, `Cuffs`,
`Capture`, `CaptureCommands`), the captive mode of `company/Camp` and `company/CampDoctor`, `compat/worn/WornGear`.

- **One question each:** `Downed.downed` and `Cuffs.cuffed`, answered on both sides (the client from `DownedPayload` /
  `CuffsPayload`) so a client never shows a block it didn't place. `Dampening.dampened` and `Jamming.jammed` each gained
  a branch for them; never check cuffs anywhere else.
- **Test players for death and harm must be real `ServerPlayer`s:** a `FakePlayer` is invulnerable, its `die` skips the
  death event and it can't harm players. Copy `CaptureGameTests.player` (a real player with a packet-dropping
  connection and no spawn grace). Real test players aren't ticked by the level, so `Downed` ticks on the server tick
  and keeps each `ServerPlayer`.
- **An agent's `walkTo` only works on an errand** (`onErrand()`: the operation's tag); steer a lone agent with
  `getNavigation().moveTo` (`Capture.tick`).
- **The Company spares the downed:** `LivingIncomingDamageEvent` and `LivingChangeTargetEvent` are cancelled for agents
  and drones, or the agent who came to cuff them kills them first. The question is `Capture.secured` (down, or hooded on
  the road; `CompanyAgentEntity.wouldStop` asks it too, so the target goal picks a free player): a hooded captive once
  stayed a target, was downed and cuffed again, and queued a second camp. A camp still to be pitched is matched by UUID
  (`Camp.pendingFor` / `dropPending`), and dropped on respawn and by an operator's release.
- **A respawn keeps the entity id; client sets keyed by id must hear it.** `ServerPlayer.restoreFrom` copies only
  `PERSISTED_NBT_TAG`, so the cuffs' root tag is gone on the new body (`tag(p) != null` was false and nothing was sent),
  and a dead downed player left `Downed.CLIENT` holding the id: the respawned player crawled in cuffs. Sync on death and
  on `PlayerRespawnEvent` unconditionally (`Downed.respawn`, `Cuffs.respawn`), and on `StartTracking` send the state
  either way (a watcher who saw the death far from the respawn still holds the id); test with a recording connection
  and a body given the old id (`CaptureGameTests.dyingWhileDownAndCuffedTellsEveryClientItIsOver`).
- **Keep a mob from dying before `LivingDeathEvent`, not at it.** `Villager.die` lets go of its bed and job site and
  tells witnesses it was murdered, then posts the event; cancelling undoes none of it. `GuardianDown.struck` turns the
  killing blow at `LivingDamageEvent.Pre` (lowest priority, new damage 0) and the death event stays only a fallback.
- **Time a town was unloaded is not time it lived through.** `Mayors.Office.missing` counts only looks 200 ticks apart
  (`lookedAt`, not saved); a timestamp made a mayor in a chunk that loaded a moment after the bell's "gone a day" and
  gave the town two sashes. `Mayors.unseatOthers` keeps one; an MCA body swap is told by its name.
- **A captive's gear lives under `Player.PERSISTED_NBT_TAG`**, so it survives death, and it comes back whenever no camp
  holds them (login, respawn, the camp striking). Never write over gear already held.
- **Other mods' slots go through one guarded class,** `compat/worn/WornGear` (Curios, Accessories, Traveler's Backpack,
  Backpacked's equipped backpacks, by reflection, each with a `broken` flag). Boxes are listed in a fixed order (by slot name) so a slot index finds the
  same box when the gear goes back; anything that can't go back is given loose.
- **Iron bars stop a ray, not an eye.** A guard seeing into the cell asks only distance and facing (`Camp.seesIntoCell`);
  `hasLineOfSight` through bars fails.
- **A puzzle needs a readable window:** the Suppressor paces away from the cell (`Camp.pace`) so the captive can struggle
  while his back is turned.

## Bugs & Fixes, December 9 2026 (Trello #265, #268, #275, #276, #277, #279, #280)

- **An empty town says nothing on the radio (#265).** `BandChatter.options` puts a town in `empty` when
  `Settlers.nobodyThere` (fallen; or, loaded, no member who `counts`; or, unloaded, its last count was 0); only a
  neighbour mentions it. `Growth.tick` skips a deserted town and closes its market. **A NoAI villager is a scene's actor
  (`Villagers.isActor`) and never one of a town's people:** tests that make residents must leave their AI on.
- **A distress call can be silenced (#268).** `/radio silence` (permission 0, `radio/RadioCommands`, the chat line's
  [Silence] button) silences every live call that told the player or is in range: no more text lines for them, and the
  audio goes off the air once every listener on the band has silenced it (Simple Radio mixes one stream for everyone, so
  per-player audio is impossible). The SOS is also quieter (`STATIC` 0.06, `TONE` 0.075) and keyed only for its first
  `OPENING` rounds, then one round in `EVERY` (`EmergencyBand.burst`).
- **Cuffs after a relog (#279).** Static client timers (`CuffsClient.lastSent`, `pausedUntil`) and server timers saved
  ahead of the clock blocked the struggle after logging back in: both sides reset them when they sit in the future, on
  login, and the server re-syncs at `tickCount == 20` to beat the login race.
- **Walk up from open ground; talk only face to face (#277).** `CompanyOps.ground` takes the first standable cell in a
  column, which can be a cave, a roof or the next house. Agents (`Canvass.start`) and Sylar (`SylarDrain.approach`) now
  start from `CompanyOps.approach`: the heightmap top, under open sky, dry, loaded, within 8 of the goal's height, fanning
  round the wanted angle. Talking asks `CompanyOps.faceToFace`: eye-to-eye and body-to-body sight plus a short path
  (`createPath`, at most `reach * 2 + 3` nodes) when further than 2.5 blocks, so a wall, window or floor is never talked
  through; the no-door call needs sight, and Sylar's "stuck" step-in only lands where the player can see him.
- **Anyone caught goes to a cell (#275).** `Pursuit.take` holds every villager it catches: with a gift through
  `Taken.add` (kept, to come back as an asset), without one through `Taken.held` (a `Person` with a null power, never
  stored, so it never takes an asset's place). `Camp.freedPlain` frees them without a gift or a guard post.
- **Asked to be taken to a town (#276) and moving in at once (#280).** Freed without a gift, they ask the freer to walk
  them to `Settlers.nearestStanding` and `Settlers.escort` makes them follow (`WANTS_HOME` tag, kept `ServerPlayer`,
  `Settlers.escorts` every 10 ticks); inside any town (`Settlers.townAt`, the village radius) they `moveIn` as
  `Arrival.LED`. A carried villager set down inside a town moves in at once (`EntityCarryService.releaseCarry` calls
  `Settlers.broughtIn`; one of the town's own never counted is just settled, with no welcome). `consider` also moves in
  anyone tagged `WANTS_HOME` in its bounds, for after a restart.

