# Power combos: notes for agents

The combo engine (`combat/PowerCombos`) and one class per combo in the `combo` package. What the player sees:
[power-combos.md](../power-combos.md).

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md).

## What it is

Trello #266 (December 2026) replaced the solo finishers with two-player combos. Two players whose powers fit stand
within 8 blocks of a hostile; it glows gold; one presses C (a window of 8 s opens, a closing ring at the foe's feet),
the other presses C on the same foe, and a long move plays that hits far harder than either alone. 20 stamina each, a
shared 60 s cooldown shown as a ring in the top-left HUD row. Shift + C switches combos off. Bosses take a combo as a
big hit through their caps and are never held (the phase-finish windows of Sylar, the End fight and the Wither are
gone). The user's choices: finishers removed outright; partner is any player who isn't your foe (`Allies.spares`); the
first four combos are elemental pairs: Thousand Thunders (Space-Time + Electro), Live Water (Hydro + Electro), Thermal
Shock (Cryo + Pyro), Comet (Telekinesis + Pyro).

On 2026-12-10 the user picked 21 more and asked for the Cryo, Space-Time, Electro and Vibe pairs first. Built in the
first batch: Ice Age (Space-Time + Cryo), Ice Storm (Cryo + Electro), Snowslide (Vibe + Cryo), Elsewhen (Vibe +
Space-Time), Stormgate (Vibe + Electro). Second: Glass Choir (Cryo + Sonic), Railgun (Matter + Electro), Synapse
(Telepathy + Electro), Endless Fall (Vibe + Flight), Many Doors (Vibe + Superspeed). Third: Firewhirl (Speed + Pyro),
Eruption (Geo + Pyro), Jawbreaker (Geo + Quake; pitched as Fault Line, a Quake action's name), Drop Hammer (Matter +
Quake; pitched as Pile Driver, a Geokinesis node's name), Earthfall (Flight + Quake; pitched as Skyfall, a Telekinesis action's name). Fourth: Echo Chamber (Invisibility +
Sonic), Containment (Invisibility + Radiation), War Horn (Amplification + Sonic; pitched as Feedback, too near
Amplification's Feedback Loop). Then Ground Zero (Regen + Radiation) and, the user's own idea, Bottled Sun (Speed +
Radiation: the radioactive player goes critical beside the foe inside the speedster's funnel, which holds the blast).
Last, Worst Fear (Telepathy + Shapeshift) and Overclock (Amplification + Speed; pitched as Overdrive, an Amplification
action, and not Redline, a retired Superspeed move). Every combo agreed for Trello #266 is built. The pitch for each is
in [power-combos.md](../power-combos.md); a pair has one combo at most.

## How it is built

- **A combo is one object.** Implement `PowerCombos.Combo` in `combo/<Name>.java` (`id`, `first`, `second` powers,
  `ticks`, `landAt`, `pins`, `start`, `tick`, `land`, `end`) and add it to `PowerCombos.COMBOS`, a `combo_<id>` row to
  `COMBOS` in `tools/balance.py` and a `combo.heroesevolved.<id>` lang line. The engine does the rest: the glow, the
  window, both presses' checks and cost, the hold, breaking, the cooldown, the camera, cleanup on death, logout and
  dimension change.
- **`first` starts the move, `second` answers it, whoever pressed first.** `PowerCombos.match(a, b)` hands out the
  parts; `Run.first`/`Run.second` are always the players of those powers.
- **The beats live in the combo class**, public constants and shared path functions (`ThousandThunders.spot`,
  `LiveWater.center/radius`, `Comet.at`) that the server and every art class read, so the drawing and the blow agree.
- **Each half is drawn by its own power's art class**, one piece bound to each player (`COMBO_*` in `styles/Piece`,
  dispatched in `PieceArt`): Time's folds in `TimeArt.thunderFold`, the bolts in `ElectroArt.thunderBolts`, and so on.
  Origin is the foe's feet, scale its height, seed its entity id, target the partner's feet. A body (copies, a carried
  foe) is a `BodyCopies` plan on its own piece.
- **A carried foe is drawn on its path.** Comet moves the foe every tick with `PowerCombos.carry` and also sends
  `COMBO_COMET_BODY` bound to the foe: `BodyCopies` hides the real body and draws it at `Comet.at(t)`, so it flies
  smoothly instead of jumping from position packet to position packet.
- **Something that runs on after the blow keeps the server's clock.** Live Water's chain jumps one soaked foe every
  `HOP` ticks with `PowerCombos.later`; each hop sends its own `COMBO_WATER_CHAIN` piece and deals its blow on the same
  tick. Don't send all the hops at once and delay them in the art.
- **A broken combo stops drawing at once.** `PowerCombos.end(run, true)` sends `ULT_CUT` bound to both players and the
  foe; `SetPieceClient.add` removes every `COMBO_*` piece bound to that body (a superseded check alone would only hide
  them for the two ticks the cut lives). `Run.level()` is the world the move began in, kept on the run: it was
  `first.serverLevel()`, so when the first player changed world (which breaks the move) the cut went to the world they
  arrived in and the watchers of the move were never told.
- **Who is ready (`PowerCombos.ready`) is one question** for the starter, every partner asked and an open window. Not
  in their own Super (`Ultimates.running`; `Ultimates.canUse` refuses a Super during a combo in turn: both script the
  body and its hover) and not in a Vibe vision (`VibeVisions.watching`, from its first flicker; `PowerRules.canAct`
  asks only `ghost`, once they are out of the body).
- **A tired partner is turned away, not the window.** `join` checks the joiner's stamina, then the starter's; only a
  starter who can't pay closes it (`aTiredPartnerIsTurnedAwayAndTheWindowStaysOpen`).
- **The cooldown outlasts a logout.** `READY_AT` keeps a running cooldown when a player leaves (a relog skipped the
  minute); `tick` drops spent ones once a minute (`aLogoutBreaksItButKeepsTheCooldown`).
- **Bosses: `heroesevolved:combo_unheld`.** A foe in it is never pinned, lifted or carried and its AI stays on; the
  combo still plays round it (`Run.held` is false; `PowerCombos.holds(entity)` asks the same on either side). Comet throws a ball of fire instead (`Comet.UNHELD` added to the
  pieces' scale tells the art). `heroesevolved:no_combo` lists what can never be comboed (story actors, civilians,
  decoys).
- **The blow goes through the power's own damage** (`PowerCombos.strike(run, by, hit)` with `ElectroService.shock`,
  `CryoService.shatterHit`, `PyroService.burn`), so cross-power rules apply: a soaked foe takes 1.5× from a shock, so
  Live Water sends its blow in at two thirds, **only if the foe is wet** (`LiveWater.wet`, the question `shock` asks):
  soaking is an effect, and the Wither and the Ender Dragon refuse every effect, so they took a third off
  (`liveWaterLandsItsWholeBlowOnAWitherNoWaterSoaks`). Divide out a bonus only where the bonus will apply. A foe held
  in someone else's stopped time is released first. **A blow
  that is only one element does nothing to a foe immune to it:** Comet's was all fire (`PyroService.burn`, `IN_FIRE`),
  so the fire-immune Warden and Wither took nothing (`aBossTakesTheBlowButIsNeverHeld` caught it). Now 60% is the
  telekinetic's impact (`StyleHits.hurt`) and a fire-immune foe takes all of it as impact; give any new combo a share
  that every foe takes. **The build-up must not trigger a power's own bonus either:** Thermal Shock's chill froze the
  foe solid, and the blow then shattered it for ×1.5 + 4 (53.5 against 33). Its chill now stops a tick short of freezing
  (`getTicksRequiredToFreeze`); a foe frozen before the combo still shatters. Compare every combo's damage on the same
  foe in the preview log (`COMBO_PREVIEW ... foe`).
- **The camera stands square to the two bodies farthest apart** (`ComboClient.frame`). Square to the pair's line to the
  foe put it behind one partner whenever they flanked the foe from opposite sides, hiding the foe. A combo that lifts
  the foe says how high in `Combo.rise()` (Comet), and the view aims halfway up the climb and pulls back to fit it.
  `splash` hits up to four others within 4 blocks at 40%.
- **Who can be comboed is answered twice.** `looksComboable(viewer, target, pvp)` uses only what every client knows
  (the glow); `comboable` adds the server's friend rule and "hunting this player". Keep a new rule in `looksComboable`
  when the client can see it.
- **Client state counts its own ticks.** `network/ClientCombo` advances only when the game isn't paused, so the window
  ring and the cooldown ring pause with the game; the server resends only on a change.
- **Root the players on the client's input, never with a speed attribute** (vanilla zooms the view as walk speed
  drops): `ComboClient.hold` zeroes movement input while your combo plays, and gives up ten ticks after it should have
  ended even if the end packet is lost.
- **The foe's mind is switched off safely.** The engine sets NoAI on a held mob and marks it; `EntityJoinLevelEvent`
  clears a marked mob saved mid-combo (the finishers' old mark too).
- **Move a player along a path with `PowerCombos.glide`**, which hands their client the next point (`GlidePayload`);
  call `still` when it ends. Hold a flying player up with `hover`, never a bare `setNoGravity` (it is saved).
- **The glow is one viewer's outline:** `ForcedGlowMixin` (`shouldEntityAppearGlowing`) and `GlowColourMixin`
  (`getTeamColor`) ask `ComboClient.outlined`; `ComboArt` draws the rising rings and the window's closing ring.
  `ClientVisualSettings.COMBO_GLOW` and `COMBO_CAMERA` switch the glow and the camera off. Space-Time's awakening vision
  reuses the same key and glow (`VisionReach`).
- **The camera** (`ComboClient.frame`) frames all three bodies from one side (the player's own unless the other has
  clearly more room, `CameraClearance`), pulled back by how far apart they stand (see the pattern below).

## True Blue (Aurora and Sunborn)

The user, December 23, 2026: "Aurora and Sunborn cannot have interactions unless they want a very powerful destructive beam
(Can destroy blocks)". So **the two powers have no reaction of any kind**: `sunborn/Light` once bent through an Aurora's
Field Lens and Curtain, and that is gone (`SunbornGameTests.lightGoesStraightThroughAnAurorasLensAndCurtain`). Never add
one back. An admin can let two players have Aurora, or Sunborn: whoever presses takes the nearest hand held out
(`TrueBlue.held`), the one their screen shows. Their combo is `combo/TrueBlue`:

- **It isn't a `PowerCombos.Combo`,** because those are played on a foe. It shares the key (`ComboPayload.HANDS`, sent only
  when no foe is under it), Shift + C, `PowerCombos.partners`, `ready`, `running` and the cooldown (`PowerCombos.rest`).
  `PowerCombos.all()` doesn't list it: the Guide, the console and `PowerBalanceGameTests` each ask for it by name.
- **Consent is two presses,** an `Offer` and a `take`. Nothing else starts it but the console.
- **`TrueBlueGeometry` holds the beats, the aim, the width and the strength,** read by the server (`bore`, `burn`), the
  bodies (`TrueBlueMotion`, `client/TrueBluePoses`) and the art (`TrueBlueArt`, drawn live from `ClientTrueBlue`, no
  `Piece`). Chapter One's own beam scene is the story's and separate.
- **Something can answer it in its own way** (`TrueBlue.Struck`, asked in `burn` before the hurt): the Navigator loses every
  coil and reels. Implement it on the entity; never test for the entity here.
- **The story teaches it early** (`reborn/ColdRoom.teaches`, asked by `wields`): in the ship's last hold at any level, and for
  good for whoever has `Deed.NAVIGATOR`.
- **What it may break is `TrueBlue.may`:** never `WITHER_IMMUNE`, a block entity, protected or story ground, or a stranger's
  block (`entropy/Surfaces.theirs`); `WorldMutationPolicy.canEdit` is asked last, at the real break. A refused cell is
  remembered for the run, so a claim mod is asked once. `BORES` caps a tick's work.
- **A body held in place for seconds is held by its own client** (`ComboClient.walkIn`, a velocity each client tick).
  `PowerCombos.glide` sends the gap as a velocity; a client running several ticks to a frame spends it on each of them,
  overshoots, and is then sent back further. A combo's few ticks hide it. Three seconds of it walked the Aurora out of the
  picture at 8 frames a second.
- **A `Radiance.column` looks about half as wide as it is told,** since it fades to its edge. One that has to match a hole
  is drawn at one and a half times the hole's radius. In your own view, which is inside it, it is narrowed to a shaft at
  your side, or the Aurora couldn't see what they aim at.
- **A console test that stops every combo sits in a batch of its own,** or it breaks the ones its neighbours are playing.
- Photograph it: `tools/new-powers-preview.init.gradle -Ppower=together "-Pscenes=k.*"`.

## Reusable patterns

- **Big bodies are answered in one place** (December 2026, the user asked for the Warden, the Wither and the Ender
  Dragon). Reach was feet to feet, so two players at the Dragon's wing were out of reach of its middle nine blocks off,
  and the art drew round boxes: 16 by 8 for the Dragon (mostly air), 5.2 by 8.8 for the Rift Wither, so a jaw of rock
  would have been twelve blocks of teeth. Now: `PowerCombos.reach` measures from a player's middle to the nearest part
  (each of a multipart body's parts, NeoForge `getParts`), and `near`, `ComboClient.near` and the glow ask it;
  `PowerCombos.body` is what a combo aims at (the Dragon's chest part, `SealGeometry.body`); `feet`, `width` and
  `height` frame it, held to `MAX_WIDTH` 3.5 by `MAX_HEIGHT` 5 from its feet (framed round a tall body's middle
  instead, everything that stands round it, copies, frost and breaches, hung in the air above the floor). Every combo's
  server reads `run.height()`/`run.width()` and `run.anchor` (the body's feet), and every art method reads the live foe
  through `PowerCombos.feet(foe, c.partial)`, `width` and `height`, never `getBbWidth` or `getPosition` (the camera
  and `ComboArt`'s rings too). A new combo must do the same. Copies of the foe (Elsewhen's past selves) are
  skipped for a body bigger than the frame: a sixteen-block dragon out of every breach buried the move. Art that scaled
  by the foe's width over a person's (`width / .6`) grew a ten-block prism round the Dragon (Thermal Shock): add the extra
  width instead.
- **Shapes that stand on the ground root under a hovering foe.** `Run.ground` is the ground within `ROOT_GAP` (3)
  under the anchor (`PowerCombos.rooted`), and `run.tall()` the height from there to the foe's top. Jawbreaker's teeth,
  Eruption's cone, Drop Hammer's frame and Thousand Thunders' copies stand there; Earthfall's crater and Firewhirl's
  funnel only for a boss (a held foe is carried from its own feet). Higher up (a flying Dragon) the shape forms round
  the body in the air. A new combo whose shape stands on the ground passes `run.ground` and `run.tall()`.
- **Photograph a combo on a boss with `-Pfoe=`** (`warden`, `wither` for the Rift Wither, `vanilla_wither`, `dragon`
  perched with its AI off): `ComboPreview` stages it in the pillager's place and logs its reach, body, feet, ground and
  size. Game tests: `theDragonIsReachedAtItsHeadAndStruckOnItsChest`, `aHoveringWitherIsStruckAndTheJawRisesFromTheGroundUnderIt`,
  `theRiftWitherIsDrawnRoundAtMostFiveBlocksFromItsFeet`. A summoned Dragon outside the End takes vanilla's quarter on
  its body; the End's own is weighed by the Living Seal (`EndBattle.dragonHit`, part null: no body penalty). The Rift
  Wither is staged outside its fight (its `hurt` refuses everything until `beginFight`, which moves it to the Ossuary), so
  its line stays at full health: that run shows the framing only. The world's mob griefing is off, or the staged Dragon
  digs out the arena.

- **Copies of a player stand where the art says.** Thousand Thunders' copies are the electrokinetic's real model
  (BodyCopies, calm tint), placed at `ThousandThunders.spot` and stepping out of their folds; their hands are
  `ThousandThunders.hand`, the bolts' start. Keep copy positions in the combo class.
- **A local `palm` helper that knows first person** is in each art class that needs one (`PyroArt.palm`,
  `HydroArt.hand`, `ElectroArt.hand`, `KineticArt.hand`, `CryoArt.palm`): fire and water must leave the visible hand.
- **Copies of the foe work the same way.** Elsewhen's past selves are the foe's own model (`COMBO_ELSEWHEN_SELVES`,
  bound to the foe, `BodyCopies` with `hide` false) walking `Elsewhen.self(t)` from each breach to the foe by LAND.
- **Something placed in the world for the move stays where the move began.** Breaches and the storm gate sit at
  `run.anchor` (the foe's feet at the start: the piece's origin), while bolts and hits aim at the live foe; a held foe
  barely moves, but a boss is never held, and a gate that followed it would slide across the sky.
- **Only the blow may kill.** Stormgate's three small bolts before its great one only `shudder` the foe: a foe killed
  before `landAt` counts as gone and the engine breaks the combo with nothing landed. Hail, small bolts and the like
  are drawn and heard, and every point of damage is dealt at LAND. Fire nobody threw counts too: Comet sets its foe
  alight at tick 12, and two vanilla fire ticks (one each 20 ticks, before LAND at 34) killed a foe on its last heart,
  after both had paid. `PowerCombos.incoming` now cancels unattributed `IS_FIRE` damage to a held foe until the blow
  lands (`cometsFireNeverKillsItsFoeBeforeTheBlow`); no fire duration avoids a tick in a 22-tick span.
- **A pose that drags down on a beat starts so the drag lands on it.** Rift Fall's `VIBE_RIFT` drags down
  `RiftFall.WARNING` ticks after it starts: Stormgate shows it at tick 0 so the drag is its first bolt; Snowslide at
  `POUR - WARNING`. Electro's `ELECTRO_CALL` snaps forward `ElectroGeometry.STRIKE_DELAY` after it starts, so it is
  sent at `LAND - STRIKE_DELAY`, with `ELECTRO_CUP` held until then.
- **Cut a copy at its breach.** `BodyCopies.Copy.cutAt(point, facing)` draws only what has come out on `facing`'s
  side of a plane: the `Cut` wrapper holds each quad until its fourth vertex, drops a quad wholly behind the plane and
  pulls each vertex behind along an edge to where it meets the plane (texture coordinates with it). The plane is put
  through the stack's pose, so it is in the same space as the vertices. Many Doors cuts each self at its door and the
  runner at their own door, Elsewhen its selves at their breaches, Endless Fall the falling foe at the sky or floor
  breach. Before it, an arm swung back poked out of the back of a door (the user caught it in a screenshot).
- **A body the server moves fast is drawn on its schedule.** Other clients ease a remote player's moves over three
  ticks, so Endless Fall's dive (two blocks a tick) landed a body length behind the foe. The `COMBO_FALL_DIVE` plan
  hides the flier and draws them at `EndlessFall.flier(t)` until LAND + 3, and the wake follows that drawn body, not
  the real one. Comet's foe works the same way.
- **A hidden body leaves no shadow.** `BodyCopies.hidden(entity)` is set by the `pre` that hid it and read in
  `VeiledShadowMixin`, which runs just after; without it a speedster gone into a door left a shadow behind.
- **A combo's sounds are stings: check a sound's length before using it as one.** Ice Age and Elsewhen played
  `ModSounds.TIME_STOP` on their snap, but that is stopped time's 83.6 s track (`client/sound/TimeStopSound`), so it
  played on for a minute after the combo, and the next Still World doubled it (a play-test report, December 2026). They
  play `TIME_SLOW_END` and `TIME_SLOW_STOP` now. `lands` in `PowerComboGameTests` listens to every sound a combo
  broadcasts (`PlayLevelSoundEvent.AtPosition`) and fails on `TIME_STOP`; add any other long or client-only track there.
- **Two hits on one tick:** set `target.invulnerableTime = 0` between them, or hurt immunity eats most of the second
  (Ice Storm, Glass Choir, Railgun, Endless Fall split their blow between both players).
- **`shudder` once, not every tick:** it flashes the foe red, and a foe shuddered every tick stays red all move.
- **Art high over the foe needs `rise()`** (a sky breach, a hail cloud, a lifted foe), so the combo camera keeps it in
  view; and a glow sprite near the ground is lifted by its own radius, or the ground cuts it in half.
- **A shot that pierces says so itself.** Railgun has no generic splash: `Railgun.pierced` takes up to `PIERCE_COUNT`
  foes within `PIERCE_WIDTH` of the line behind the foe for `PIERCED` of the blow, and `Railgun.far` clips the same
  ray on blocks, so the drawn channel stops where the slug does.
- **Current between two players goes round the foe, not through it.** The pair stand either side of the foe, so a
  straight line between them reads as a hit on it: Railgun's charge arcs over the foe's head in three jagged legs.
- **Two powers drawing one body share its map.** Synapse's `NERVES` (in widths and heights of the foe's box) and
  `TelepathyArt.nerve` are drawn by both TelepathyArt and ElectroArt, so the bolt runs the lines the telepath lit, in
  order of `Synapse.depth` from the head.
- **A foe the server carries fast lags on other clients too.** `carry` teleports the held foe a block a tick, and other
  clients ease a mob's moves over three ticks just as they do a player's: Firewhirl's foe hung in the air a tick after
  it had landed. Keep the body plan (`COMBO_WHIRL_BODY`) drawing three ticks past the landing, at the landing spot.
  Simpler still, when the foe needn't really move, leave it pinned and draw it on its path (Earthfall, Endless Fall): it
  never hits a ceiling or takes the fall.
- **Built shapes from the ground's own blocks** (Eruption's cone, Jawbreaker's teeth) are `EarthArt.block` boxes round
  a ring: `yaw = angle + π/2` turns a block's local z inward, and a positive `pitch` leans its top in, so the rings
  close into a cone and the teeth into a jaw. Both halves read the shape from one function in the combo class
  (`Eruption.block`, `Jawbreaker.tooth`), so the fire in the seams and the cracks at the feet sit on the stone.
- **Fire or wind made of long ribbons reads as wire.** A ribbon that ends at full brightness makes a bright crown
  where it stops (Firewhirl's first funnel): fade the top half to nothing. A wall of fire needs body: stack
  `PyroArt.curtain` rings up the wall, not just more spiral ribbons.
- **Pyro fire is pixel cards now (Trello #286), 4.4 times a flame's `width` across.** A width tuned for the old
  ribbons makes a big blast a handful of giant pixels: Eruption's column at width 1.2 drew cards five blocks wide. A
  big fire is many narrow tongues (`jet` with a count of 12 at width .5–.6), and a `burst` radius past 2.5 starts to
  look crude.
- **A combo's name is never an ability's.** The Guide lists combos beside the reader's own moves, so a quaker with a
  Fault Line action and a Fault Line combo can't tell which is which. Before naming one, search `en_us.json` for
  `": "<Name>"` and `skill_trees.json` for `"name": "<Name>"` (nodes are named there, not in the lang file). Three pitched names clashed and were renamed before they shipped: Fault Line (Quake's action) became
  Jawbreaker, Skyfall (Telekinesis's) Earthfall and Pile Driver (a Geokinesis node) Drop Hammer. Search for the
  name inside longer names too: Feedback matched nothing exactly but Amplification's Ultimate is Feedback Loop, so it
  became War Horn. Search the docs and `power_balance.json` notes as well: Redline looked free but was a retired
  Superspeed move, still named in a balance note and superspeed.md, so Overdrive (Amplification's action) ships as
  Overclock. Two shipped before the rule and were renamed after (Snowslide was Avalanche, a Geokinesis action; Glass
  Choir was Shatter Note, a Sonic technique): only the shown name changed (`combo.heroesevolved.<id>`), never the id
  (`avalanche`, `shatter_note`), which keys the balance table and cooldowns; the class was renamed with it.
- **A construct that closes round the foe from nowhere fails the effects bar.** Containment's rings first swung up
  round the foe with nothing linking them to the field-maker, so the shot read as the foe's own shield. Everything a
  player makes leaves their hand: a beam from `ForceArt.palm` that throws it, then a taut line while they hold it shut
  (shaking as the strain climbs), let go at the blow. Echo Chamber's panes and War Horn's rings fly from the hand on an
  arc (`arc` in `ForceArt` and `AmpArt`) for the same reason.
- **A blast that spares bystanders strikes with no splash, and a test proves it.** Containment's blow goes up out of
  the sphere, so it calls `strike` alone; `containmentSendsTheBlastUpAndSparesTheFoeBesideIt` stands a second foe
  beside the sphere and checks it is untouched. A combo that does splash says so in the player doc's row.
- **A shell of force needs more alpha than a ward does.** Echo Chamber's dome at the ward's .36 and its plan at .22
  vanished against a daylight sky at combo distance; .5 for the hexes and .38 for the plan read. Photograph a glass
  shape against open sky before settling its alpha.
- **Two halves that draw one line are sent the same two points.** War Horn's rings (the amplifier's) and its cry (the
  sonic's) both get the foe's feet as origin and the sonic's feet as target, and both ask `WarHorn.ring` for the
  rings, so the cry flares exactly in each ring however the two players stand.
- **A second combo on a shape another one built shares its beats and its art.** Bottled Sun's funnel is
  Firewhirl's: it keeps Firewhirl's RUN, WIND, LAND and BACK, its piece `COMBO_SUN_WIND` draws with
  `SpeedArt.whirlWind` and the runner copy in `BodyCopies`, and only what differs asks for the piece (Firewhirl's wind
  fades under its fire; Bottled Sun's stays bright until its blast). Don't copy the wind into a second class.
- **A partner who must be beside the foe is glided there.** Ground Zero's regenerator and Bottled Sun's radioactive
  player run in on `PowerCombos.glide` with `hover` on (a path in the combo class: `GroundZero.regen`,
  `BottledSun.rad`), `still` and `hover(false)` on arrival, and `end` drops the hover too, so a broken combo never leaves
  them floating. Their art is bound to their body, so it follows them in.
- **A test of "the partner takes nothing" must allow the foe's own swing.** The foe has its mind back once the blow
  lands, and a vindicator next to the regenerator hits them a tick later; Ground Zero's test checks the last damage's
  source is the foe, not that health is full.
- **A heart monitor or any flat trace faces the camera.** Ground Zero's ECG on the regenerator's facing was a thin
  white tick from the side; its axis is now across the view (`c.camera()`).
- **Cloud puffs read as boulders at combo distance.** `Canvas.cloud` with a dust or smoke shade drawn low and small
  came out as grey rocks in every shot (Firewhirl's dust, Eruption's smoke before the blow). Use low sheets of dust
  (`c.ring` in the soft pass), sparks, or smoke only big and late (after the blast). The radiation `blast`'s dust ring
  does it too: Ground Zero calls `blast` in its glow pass only and draws its own fireball of glows under a cap ring.
- **A combo that changes a player's shape draws the change itself.** Worst Fear's shapeshifter pounced while
  Shapeshifting's own change (18 ticks of plates, 26 for a big body) was still rippling over them, so the shots showed
  a column of scales leaping, never the cat. `ShapeshiftService.become(player, type)` is the paid-for morph a move
  draws for itself: no stamina, every other refusal kept, and the body swapped with `animate=false` (the client then
  plays no plates). The fear figure flying into the shapeshifter is the change.
- **A creature that isn't in the world is drawn from its own model:** `BodyCopies.figure(level, type, feet, yaw, scale,
  age, r, g, b)` keeps one example per type, sets its clock so it breathes, and renders it through the copy tint in the
  solid pass (Worst Fear's fear). Never particles or a box for a creature.
- **Fright is Shapeshifting's one state.** A combo that makes a foe run calls `ShapeshiftTricks.frighten(foe, from,
  ticks)` (no target, no blows, runs every 5 ticks, and Shock Therapy calms it), not its own flee loop: a loop that
  only moved the mob every 10 ticks lost to its attack goal, which re-targeted in between.
- **`lands(h, id, after)` keeps a combo test alive past the combo.** `lands` ends the test at the combo's last tick, so a
  check scheduled later (Worst Fear's foe running) silently never ran until the test was given `after` ticks more.
- **Many copies of one player at once crowd out the foe.** Overclock first showed each blow's copy for 2.5 ticks, so
  five stood round the pillager and hid it; 1.5 ticks keeps about three, and the last, harder blow holds until the
  speedster is back. Lightning from one partner to the other arcs over the foe between them (through it reads as a
  blow on the foe).
- **The Guide lists each reader's own combos.** `GuideScreen.lines` adds, at the end of the combat chapter, every
  `PowerCombos.all()` combo the reader's power is in and its partner (`guide.heroesevolved.combat.yours/combo`), so
  adding a combo needs no Guide text; only its `combo.heroesevolved.<id>` name.
- **Tests** are in `combat/PowerComboGameTests`: matching, the two presses, cost and cooldown, breaking, a logout, a
  tired partner, a Super refusing a combo, a boss not held, the admin row.
