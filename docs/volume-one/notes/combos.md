# The twenty-four old combos: notes for agents

Volume One's, moved here when it was taken out (January 2027). The classes it names are in commit `73bb94f4`; how to bring
them back is in [the overview](../README.md#bringing-something-back).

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
  played on for a minute after the combo, and the next Freeze doubled it (a play-test report, December 2026). They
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
- **A combo's name is never an ability's.** The Guide lists combos beside the reader's own moves, so a geokinetic with a
  Fault Line action and a Fault Line combo can't tell which is which. Before naming one, search `en_us.json` for
  `": "<Name>"` and `skill_trees.json` for `"name": "<Name>"` (nodes are named there, not in the lang file). Three pitched names clashed and were renamed before they shipped: Fault Line (a Geokinesis move) became
  Jawbreaker, Skyfall (Telekinesis's) Earthfall and Pile Driver (a Geokinesis node) Drop Hammer. Search for the
  name inside longer names too, and the docs and `power_balance.json` notes as well: Redline looked free but was a retired
  Superspeed move, still named in a balance note and superspeed.md. Two shipped before the rule and were renamed after (Snowslide was Avalanche, a Geokinesis action; Glass
  Choir was Shatter Note, a Sonic technique): only the shown name changed (`combo.heroesevolved.<id>`), never the id
  (`avalanche`, `shatter_note`), which keys the balance table and cooldowns; the class was renamed with it.
- **A construct that closes round the foe from nowhere reads as the foe's own.** Containment's rings first swung up
  round the foe with nothing linking them to the field-maker, so the shot read as the foe's own shield. Everything a
  player makes leaves their hand: a beam from `ForceArt.palm` that throws it, then a taut line while they hold it shut
  (shaking as the strain climbs), let go at the blow. Echo Chamber's panes fly from the hand on an
  arc (`ForceArt.arc`) for the same reason.
- **A blast that spares bystanders strikes with no splash, and a test proves it.** Containment's blow goes up out of
  the sphere, so it calls `strike` alone; `containmentSendsTheBlastUpAndSparesTheFoeBesideIt` stands a second foe
  beside the sphere and checks it is untouched. A combo that does splash says so in the player doc's row.
- **Two halves that draw one line are sent the same two points,** and ask one geometry method for what lies between them, so
  one half's rings and the other half's cry meet exactly however the two players stand.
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
- **Many copies of one player at once crowd out the foe.** A speedster's run that struck from every side first showed each blow's copy for 2.5 ticks, so
  five stood round the pillager and hid it; 1.5 ticks keeps about three, and the last, harder blow holds until the
  speedster is back. Lightning from one partner to the other arcs over the foe between them (through it reads as a
  blow on the foe).
- **The Guide lists each reader's own combos.** `GuideScreen.lines` adds, at the end of the combat chapter, every
  `PowerCombos.all()` combo the reader's power is in and its partner (`guide.heroesevolved.combat.yours/combo`), so
  adding a combo needs no Guide text; only its `combo.heroesevolved.<id>` name.
- **Tests** are in `combat/PowerComboGameTests`: matching, the two presses, cost and cooldown, breaking, a logout, a
  tired partner, a Super refusing a combo, a boss not held, the admin row.
