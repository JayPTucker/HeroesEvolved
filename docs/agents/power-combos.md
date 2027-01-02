# Power combos: notes for agents

The combo engine (`combat/PowerCombos`) and one class per combo in the `combo` package. What the player sees:
[power-combos.md](../volume-one/combos.md).

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md).

**Every combo here is the old world's, except True Blue.** The engine and its lessons are live; the old combos' looks are not
a model ([1.0-powers.md](1.0-powers.md)). True Blue is the one made to 2.0's bar.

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
Eruption (Geo + Pyro), Jawbreaker (two Geokinetics, once Geo + Quake; pitched as Fault Line, a Quake action's name), Drop Hammer (Matter +
Geo; pitched as Pile Driver, a Geokinesis node's name), Earthfall (Flight + Geo; pitched as Skyfall, a Telekinesis action's name). Fourth: Echo Chamber (Invisibility +
Sonic), Containment (Invisibility + Radiation). Then Ground Zero (Regen + Radiation) and, the user's own idea, Bottled Sun (Speed +
Radiation: the radioactive player goes critical beside the foe inside the speedster's funnel, which holds the blast).
Last, Worst Fear (Telepathy + Shapeshift). (War Horn and Overclock went with Power Amplification in December 2026.) Every combo agreed for Trello #266 is built. The pitch for each is
in [power-combos.md](../volume-one/combos.md); a pair has one combo at most.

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
- **The story teaches it early** (`reborn/ColdRoom.teaches`, asked by `wields`): in the ship's last hold at any level, at a story's
  wall of force that has never been torn (`QuestWalls.teaches`), and for good for whoever has `Deed.NAVIGATOR`.
- **A force field stops it, and only it breaks one** (`forcefield/Fields.met` and `burn`, asked each tick before `bore`): the beam's reach ends at the
  wall until its last skin goes ([force-field.md](force-field.md)).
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
