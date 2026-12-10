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

On 2026-12-10 the user picked 21 more and asked for the Cryo, Space-Time, Electro and Vibe pairs first. Built in that
first batch: Ice Age (Space-Time + Cryo), Ice Storm (Cryo + Electro), Avalanche (Vibe + Cryo), Elsewhen (Vibe +
Space-Time), Stormgate (Vibe + Electro). Still to build, in this order: Shatter Note (Cryo + Sonic), Railgun (Matter +
Electro), Synapse (Telepathy + Electro), Endless Fall (Vibe + Flight), Many Doors (Vibe + Superspeed); then Firewhirl
(Speed + Pyro), Eruption (Geo + Pyro), Fault Line (Geo + Quake), Pile Driver (Matter + Quake), Echo Chamber
(Invisibility + Sonic), Ground Zero (Regen + Radiation), Feedback (Amplification + Sonic), Containment (Invisibility +
Radiation), Worst Fear (Telepathy + Shapeshift: a creeper fears a cat, a skeleton a wolf, and the foe flees after),
Skyfall (Flight + Quake), Overdrive (Amplification + Speed). The pitch for each is in [power-combos.md](../power-combos.md)
once built; a pair has one combo at most.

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
  them for the two ticks the cut lives).
- **Bosses: `heroesevolved:combo_unheld`.** A foe in it is never pinned, lifted or carried and its AI stays on; the
  combo still plays round it (`Run.held` is false). Comet throws a ball of fire instead (`Comet.UNHELD` added to the
  pieces' scale tells the art). `heroesevolved:no_combo` lists what can never be comboed (story actors, civilians,
  decoys).
- **The blow goes through the power's own damage** (`PowerCombos.strike(run, by, hit)` with `ElectroService.shock`,
  `CryoService.shatterHit`, `PyroService.burn`), so cross-power rules apply: a soaked foe takes 1.5× from a shock, so
  Live Water sends its blow in at two thirds. A foe held in someone else's stopped time is released first. **A blow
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

## Reusable patterns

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
  are drawn and heard, and every point of damage is dealt at LAND.
- **A pose that drags down on a beat starts so the drag lands on it.** Rift Fall's `VIBE_RIFT` drags down
  `RiftFall.WARNING` ticks after it starts: Stormgate shows it at tick 0 so the drag is its first bolt; Avalanche at
  `POUR - WARNING`. Electro's `ELECTRO_CALL` snaps forward `ElectroGeometry.STRIKE_DELAY` after it starts, so it is
  sent at `LAND - STRIKE_DELAY`, with `ELECTRO_CUP` held until then.
- **The Guide lists each reader's own combos.** `GuideScreen.lines` adds, at the end of the combat chapter, every
  `PowerCombos.all()` combo the reader's power is in and its partner (`guide.heroesevolved.combat.yours/combo`), so
  adding a combo needs no Guide text; only its `combo.heroesevolved.<id>` name.
- **Tests** are in `combat/PowerComboGameTests`: matching, the two presses, cost and cooldown, breaking, a boss not
  held, the admin row.
