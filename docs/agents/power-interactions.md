# Powers working together: notes for agents

The first power that acts on another (a speedster containing a radioactive player's blast). Read it before making any two powers interact. What the player sees: [superspeed.md](../superspeed.md).

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md).

## Reusable patterns from powers working together (speedster containment)

A speedster can run rings round a radioactive player to cool them or hold in their blast
(`speed/SpeedContainment`; docs in [docs/superspeed.md](../../docs/superspeed.md)). It is the first power that acts
on another, and these are the patterns to reuse for the next one.

- **One key, two meanings by context.** The Cyclone key starts a containment run when a hot radioactive player is
  in reach (`SuperspeedAbility.CycloneOrArms.activate` tries `SpeedContainment.start` first), and a Cyclone
  otherwise. Its release goes to whichever is running.
- **The other power exposes a small API, not its internals.** `RadiationService.critical(player)`,
  `hold(player)` (push the warning and the charge back a tick) and `defuse(player, core)` are all the speedster
  needs; it never touches the radiation maps directly.
  - For either kind of reactor (a player or a villager in meltdown), ask `RadiationService.aboutToBlow(t)`,
    `holdBack(t)` and `defuse(t, core, by)`.
  - The speedster's run and the Invisibility bubble (`ForceFieldService.holdReactor`) both use these. A third
    containment should too.
- **Reuse the drawing.** The run is a Cyclone view with a new style (`SpeedCyclonePayload.CONTAIN`): the client's
  runner, trail and wind come for free, a faster lap is one multiplier in `SpeedCyclone.View.angle`, and
  `SpeedArt.containment` draws only what is new on top.
- **Cost that can kill, by tier.** Strain is paid in stamina first and health after
  (`staminaPerHeat` / `healthPerHeat`, kinder at tier 5), with fractional costs carried over in a debt.
  The killing blow is checked *before* it lands, so the death can be special.
- **A special death.** A custom damage type (`data/heroesevolved/damage_type/disintegrated.json`, its death
  messages in `en_us.json`, and the `bypasses_*` damage tags so armor and Resistance don't blunt it) gives the death
  its own message. The `SPEED_DISINTEGRATE` set piece draws the body breaking into cubes, and
  `SpeedArt.disintegrating(id)` hides the real body and corpse while it plays (checked in `SpeedCyclone.hide`).
- **A defence another power provides.** Shield-making powers survive a nuclear blast at tier 4+
  (`radiation/NuclearShields`): the blast asks `NuclearShields.brace(target, center, damage)` before it hurts
  anyone, and the fallout skips anyone still `shielded`. Keep the list of which powers count (a map of power ID to
  shield look) in one place, so adding a power is one line.
- **Hold a death back for its animation.** A beaten speedster isn't killed on the spot: the run enters a failing
  phase (`SpeedContainment.disintegrate` → `burning`), the runner is made invulnerable, the client is told with a
  new view style (`SpeedCyclonePayload.CONTAIN_FAIL`) so the stand-in keeps running but slows to a stop over the burn, the
  disintegration piece follows the runner's view on the ring (cubes break off where the runner was when they let go;
  the body is hidden once `SpeedArt.consumed`), and the kill lands when the animation ends. Make sure nothing (a key release) can end the phase early and leave the player invulnerable.
- **PvP gates player-caused damage.** A blast, beam or anything else a player causes can't hurt other players
  where PvP is off, and the game-test server always has PvP off (`setPvpAllowed(true)` is ignored there). Test
  player-on-player rules by calling the rule directly (as the shield test calls `NuclearShields.brace`).

## Reusable patterns from End portal offerings

What the player sees: [end-portal.md](../end-portal.md). `endportal/EndPortalRitual` owns the two offerings;
`PortalGeometry` owns the frame, hands and timings, and `client/effects/setpiece/PortalArt` draws them.

- **The End waits for the story: one question, three doors.** `EndBattle.storyReady(server)` (the way back won, in
  `WayBackData.won()`, or `EndData.completed` for worlds that already won their End) is asked by the ritual's press
  (refusal `portal.heroesevolved.story`), by `EndEvents.travel` (cancels any trip into the End: portals, breaches,
  commands, since all of them go through `changeDimension`), and by `EndEvents.early`, which once a second sends
  listed players already in the End back to their Overworld respawn. Creative and spectator are exempt, as with the
  level gate. Portal tests win the way back in their `Fixture` and restore it on close, so each needs its own batch.
- **An empty bar is not a receipt.** A held drain's `onEmpty` also runs on death/removal. Opening on that callback
  would let an interrupted or externally exhausted caster complete the ritual. `EndPortalRitual` captures a bar,
  pays exact installments with `PlayerEnergyService.drain`, and deposits only after the complete payment and a fresh
  eligibility check. A zero-rate `StaminaDrain` owns recovery and cancellation; it adds no second charge or practice
  Mastery. The world ritual's level, duration and starting threshold are generated by `tools/balance.py` into
  `end_portal_ritual.json`; ordinary ability discounts do not change a whole-bar offering.
- **Remember the contribution, not a pretend teammate.** A paid eye holds a timed imprint, and two physically touching
  frame blocks open the portal. That same rule lets two players channel together or one player recover between
  adjacent offerings on any server. A second person on the same eye and a diagonal across a missing corner do not
  count. Pending offerings are session state; successful opening is saved as native portal blocks.
- **A contextual hold remembers which input started it.** `AbilityUseService` routes slot/key presses to the frame
  before the usual cast, and routes only the matching release back. Wheel casts have no sustained key and keep their
  normal behavior. Keep the consumed input until key-up even after completion/cancellation: otherwise it releases a
  normal charged action whose press never ran. `EnderEyeRitualMixin` defers only the opening after vanilla consumes and inserts an eye, keeping
  insertion sounds and comparator updates. Ring queries check loaded chunks before touching blocks.
- **A palm aimed at the block underfoot is hidden inside the legs.** The first photographs showed almost no stream.
  `PortalGeometry.focus` lifts a receiving iris just inside
  the frame; the third-person arms and their streams share it, then the light drains down into the real eye.
  `FirstPersonArmGeometry` uses a forward palm near -94 degrees. Leave the GUI on for first-person photographs: F1
  hides the hands themselves. Copy `EndPortalPreview`: it presses real local keys,
  checks Level 15 is refused, and opens the portal both with a visible partner and after natural solo recovery.
