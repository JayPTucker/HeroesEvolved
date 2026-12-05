# Hydrokinesis: notes for agents

The reservoir, five core moves, waterbending, the tree and three classes (`hydro/`, `HydroArt`). What the player sees: [hydrokinesis.md](../../hydrokinesis.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## How the body moves (December 4, 2026, on the shared rig)

- **`hydro/HydroMotion`** bends all 18 water gestures: in circles that never quite stop, from the waist. The waist
  winds before the arm and follows through after it, the body folds into a blow and rises out of it, and a held move
  (octopus, call, the awakening's charge) keeps turning slowly round its middle (`circling`) instead of standing still.
  Cryokinesis stops dead; water curves. Families: the whip (whip, snare, lash, backhand, daggers), the wave (heave,
  raise, push, call, burst, the awakening), the current (octopus, wheel, surf, flow, vault, leap) and healing.
- **The rig bends, the renderer turns the ride.** The whole-model twists `FightingStylePoseRenderer` gave the whip,
  snare, heave, lash, backhand, daggers and call are gone (they turned the legs with the torso); the wheel's spin, the
  vault's flip, the leap's pitch, flow's lean and surf's side-on turn stay there, because the whole body rides them.
  The legs are still `PowerArmPoses.waterbend`'s, so the `Beats` set no `stand`.
- **The arms read the same constants:** the waterbend arms' `smooth(age / n)` became `move(age, from, to, Ease)` on
  `HydroMotion`'s beats (`WOUND`/`CRACKED`, `THROWN`/`HAULING`, `SCOOPED`/`HEAVED`, `CUPPED`/`PRESSING`...).
- **The awakening is `WATER_AWAKEN`** (it was `WATER_CALL` for 30 ticks): both arms rising apart above the head and
  circling as the body sways harder round its middle until `HydroMotion.AWAKENED` (30, the intro's charge, which the
  `Spec` reads), then flung out wide and up as the water bursts round them, chest open, held. `HydroService.awaken`
  no longer sends its own `WATER_CALL`. The first shot of it brought the fists together in front of the face and the
  burst crossed the arms over the chest: on this rig a positive `inward` side swing on `main` closes the arm, so an
  arm thrown out wide takes `inward * z` on `main` and `-inward * z` on the other.

## Reusable patterns from Hydrokinesis (water)

Hydrokinesis (`hydro/`, art in `client/effects/setpiece/HydroArt`) was added in November 2026: the reservoir, five core
moves, waterbending, an eighteen-node tree and three classes. What the player sees is in
[docs/hydrokinesis.md](../../../docs/hydrokinesis.md).

- **A resource you can see on the body, and counted on the HUD.** Players asked what "Your water is full" meant
  (Trello, November 2026), so the reservoir also has a ring in the HUD row (`ClientHydroState.gauges`: FULL, WATER,
  DRY), and `HydroService.sync` sends reaching full or empty at once instead of waiting for a change of 4.
  `HydroStatePayload` (water, capacity and state
  flags, sent to the bender and everyone tracking them, on change and on `StartTracking`) feeds `ClientHydroState`, and
  `HydroArt.drawLive` draws the water flowing round the waist, longer and thicker the fuller, and fainter below a third
  (`carried`'s `presence`), so running dry reads as the water thinning away rather than a short arc popping out of
  sight. Ease the drawn value toward the server's each client tick so it never jumps.
- **A carried item that refills a resource is spent only when it is needed.** Water buckets and water bottles top the
  reservoir up (Trello, December 2026), but `HydroService.pour` runs only inside `draw` when a move needs more than is
  carried (and when Octopus Form's water runs out): a passive top-up would eat buckets a player was keeping for
  something else and waste water on a nearly full reservoir. One container at a time until the move is covered (a
  bottle first when it covers the shortfall), the empty container back, kept in creative, and a `HYDRO_POUR` piece
  from the hand into the waist so the player sees where it went. A water bottle is `Items.POTION` whose
  `POTION_CONTENTS` is `Potions.WATER` (`HydroService.waterBottle`); any other potion is left alone.
- **Where an element can't live.** `ability/service/Elements` is the one rule: Hydrokinesis is snuffed in an ultra-warm
  dimension (the Nether), Pyrokinesis under rain (`doused`: rain at the feet or head). `AbilityUseService` refuses a
  snuffed press before follow-ups, cost and cooldown (an Echo counts as the borrowed power), `FightingStyles` turns a
  strike into a plain punch and refuses dodges, `Takedowns` refuses and interrupts finishers, and the powers' own held
  gates (`HydroService.canBend`, `PyroService.canSustainFire`, the Phoenix and Flame Flight) end what is running.
  `Elements.fizzle` is the shared puff and hiss; `Elements.check` (every five ticks) empties water or Heat with a big
  fizzle as the element goes out. A new environmental weakness (cold for fire, a vacuum for sound) is one more case.
- **Never let a resource lock the kit.** `HydroService.draw` spends water if there is enough and otherwise pulls it
  "thin from the air": the move still works at 70% and costs a little stamina, and its piece gets `HydroGeometry.THIN`
  added to the scale so the art draws it paler and thinner (the same scale-flag trick as Pyrokinesis's `BLUE_SCALE`).
- **A status other powers read.** Soaked is a real `MobEffect` (`hydro/Soaked`, `ModItems.SOAKED`) so it syncs and shows an
  icon. Lightning hits it harder, fire turns to steam on it, Ice Daggers freeze it. Make cross-power hooks statuses, not
  private maps.
- **A travelling shape both sides follow over the terrain.** A wave is one packet: the server and `HydroArt.wave` both
  ask `HydroGeometry.waveFront` how far it has rolled and `HydroGeometry.waveFloor` (a block-by-block ground walk over a
  `BlockGetter`, so the client can run it on its own level) how high the ground is there. The drawn wave climbs the same
  steps the real one does.
- **Held moves tick on the server tick, not the player tick.** Octopus Form, Wave Rider and Maelstrom keep a reference to
  their `ServerPlayer` and tick from `HydroService.tick`, so they run the same for game-test players, which the level
  never ticks.
- **The shared tornado, again.** Maelstrom is the Superspeed/Tempest tornado with a new style (`SpeedCyclonePayload.HYDRO`):
  `SpeedArt.tornado` swaps the funnel to water and spray, drops the debris and the lightning, and calls
  `HydroArt.waterspout` for the whirlpool, foam bands and spray crown. The physics is `TornadoWind.blowTempest` with
  suffocation on, so a waterspout drowns. A whirlpool, sandstorm or gravity well is another style, not a second tornado.
- **Water is drawn as water.** `HydroArt.tube` and `sheet` draw lit, translucent surfaces in the SOFT pass (sea-blue
  bodies, teal where thin, more opaque at the silhouette where you look through more water), with white `foam` lips and
  falling `spray`; only thin glints go in the GLOW pass. Additive water reads as light, not water.
- **A surfer stands sideways.** `WATER_SURF` turns the model 58° in `FightingStylePoseRenderer` and rolls it against the
  turn rate (`yRot - yRotO`), while the arms hold a balance pose. The camera stays forward.
- **Continuous poses must not have a recovery.** A re-sent pose keeps its age (if it's on `Gestures.HELD`), so a
  pose whose arms lower after a few ticks (`WATER_RAISE`) will droop halfway through a long hold. Held moves use poses that
  hold (`WATER_CALL`, `WATER_OCTOPUS`, `WATER_SURF`, `WATER_PUSH`).
- **Photographs:** `tools/hydro-preview.init.gradle` (`uitest/HydroPreview`, flag `heroes.preview.hydro`) shoots every
  move, the style, the tree and the classes into `build/hydro-preview/screenshots/`; `tools/lightning-preview.init.gradle`
  (the same driver, flag `heroes.preview.lightning`) shoots Electrokinesis's style into `build/lightning-preview/`.
  - A fixed side camera (`TempestCamera.fix`) must be queued behind the scene's reset on the server thread
    (`HydroPreview.side`): the reset clears the camera, and with any server lag a clear sent in the same tick, or a few
    ticks later, lands after the fix.
  - Don't stand an actor straight ahead of the player for a front shot: the front camera ends up inside it.
- **Show nothing for someone who no longer has the power.** `HydroService.sync` sends no water and no flags unless the
  player is a hydrokinetic (or borrowing it, `MimicryService.isBorrowingHydrokinesis`), so a respec or a revoked power
  doesn't leave water drawn round them.
