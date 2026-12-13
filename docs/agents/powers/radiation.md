# Induced Radioactivity: notes for agents

Fission Leap, Critical Mass, the blasts and the eighteen-node tree (`radiation/`, art in `RadiationArt`). The meltdown field and suits are in [hazards-and-suits.md](../hazards-and-suits.md). What the player sees: [induced-radioactivity.md](../../induced-radioactivity.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## How the body moves (December 4, 2026, on the shared rig)

- **`radiation/RadMotion`** bends all 9 gestures: holding back something that wants out. The core sits at the chest,
  so the body folds tight round the heat (`HUNCHED`) and trembles while it holds it (cup, raise, palms); when it lets
  go the chest is thrown open and the head goes back (flare, the awakening's end), and afterwards it sags forward,
  spent (`OPEN`..`SPENT`). Families: holding (cup, raise, the awakening), letting go (palms, flare, point, grip) and
  the leap (launch, dive). The arms stay in `client/RadiationPoses` and read `RadMotion`'s beats through
  `Beats.move`; those arms leave the legs alone, so the `Beats` set `stand`.
- **Shared poses became its own.** The leap showed the shared `GROUND` for both its launch and its dive; they are now
  `RAD_LAUNCH` (palms at the blast, flung down behind as it throws the body up) and `RAD_DIVE` (folded over both
  fists along the dive), and `GROUND`, which nothing else showed, is gone from `ArmPose`. The awakening was the shared
  `ARMS_WIDE` (still Quake's and Pyrokinesis's release); it is `RAD_AWAKEN`, held: folding tighter round a core that
  will not stop and shaking harder for `RadMotion.AWAKENED` (600 ticks, the intro's charge, which the `Spec` reads),
  then thrown open, arms wide, just before it goes (`BREAKING`, 14 ticks earlier, since the release clears the pose).
- **Wide arms are a side swing on a low arm.** The awakening's first burst set the arms forward (`xRot` -1.6) and swung
  them out (`zRot`): on an arm already pointing forward the side swing only rolls it, so they read as punches. Wide
  is Flare's: `xRot` about -0.5, `zRot` about ±1.9.
- **Raise first had the fists over the face** (the body arched back under the arms, which tipped them forward). The
  arch is small now (torso -4, chin -6) and the arms go to -3.15, apart; in first person they sit high and wide so
  they cover under 60% of the view (the lint's `fills`).

## Reusable patterns from the Induced Radioactivity rework

- **One hand, read by both sides.** `RadiationGeometry` (`hand`, `offHand`, `cupped`, `core`) is where light leaves the body; the server
  (`RadiationService.hand`) and `RadiationArt` both read it, so the heat leaves the hand you see, first person
  included. The power has its own poses (`ArmPose.RAD_CUP`, `RAD_PALMS`, `RAD_FLARE`, `RAD_GRIP`, `RAD_RAISE`,
  `RAD_POINT`, drawn in `client/RadiationPoses`, dispatched from `PowerArmPoses` and `FirstPersonArmGeometry`) instead
  of borrowing Pyrokinesis's and Electrokinesis's.
- **Remove a move's old generic gesture too.** `effects/ArmPoseActions` is applied after every action, so its old rows
  for Radiant Touch, the EMP and the Meltdown Beam replaced the new `RAD_*` gestures on the same tick, and the beam's
  arms dropped after 15 ticks while it was still firing. Tests that called `RadiationService` directly never saw it.
  `RadiationGameTests.movesKeepTheirOwnGestures` presses the real keys. Photographing them from those keys then showed
  that `PowerArmPoses` never copied radiation's arms onto the sleeves: every `RAD_*` gesture had a second pair of arms.
- **Old effect kinds forward to the new pieces.** Gifted mobs, villagers, the facility and the story still send
  `RADIATION_*` and `NUCLEAR_*` kinds; `client/effects/RadiationEffects` and `NuclearEffects` start the matching
  `RAD_*` piece on the client (`RAD_HEAT`, `RAD_BEAM`, `RAD_PULSE`, `RAD_ZONE`, `RAD_DOSE`, `RAD_CHAIN`, `RAD_EMP`,
  `RAD_LEAP`, `RAD_FALLOUT`), so nothing radioactive draws particles any more. Copy this (it is `TelekinesisEffects`'
  pattern) whenever a power's art is redrawn: never leave the old kinds drawing the old way.

The radiation power (`radiation/`, art in `client/effects/setpiece/RadiationArt`) was reworked in November 2026
to be more fun: a mobility move, punchier hits, faster blasts. What the player sees is in
[docs/induced-radioactivity.md](../../../docs/induced-radioactivity.md).

- **A press-again follow-up that is free.** Fission Leap launches on the first press and slams on the second.
  The second press uses `SimpleAction.builder(...).followUp(...)`, which the use service checks *before*
  cooldown and stamina, so the slam costs nothing and isn't blocked by the launch's cooldown. Use this for any
  two-stage move: a dash then a strike, a throw then a detonation.
- **Short server-driven hops use the vanilla motion packet.** Under 3.9 blocks a tick (the leap is 1.2 up,
  the slam 2.6), `setDeltaMovement` plus `ClientboundSetEntityMotionPacket` is enough. Re-send the slam
  velocity every tick so drag doesn't slow it. Over 3.9, see Skyburst's payload in [flight.md](flight.md).
- **Land detection needs a fallback.** The slam lands on `onGround()`, `verticalCollision`, water or lava,
  *or* when its time runs out (`SLAM_MAX`). Without the timeout, a test player (or a player whose packets
  lag) would hang in the slam forever.
- **Cushion falls for a window, not an instant.** `RadiationLeap.cushioned` stays true for ten ticks after
  landing, and a `LivingFallEvent` hook zeroes the fall. The server can process the landing packet a tick
  after it ticks the move.
- **One blast helper for every size.** `RadiationLeap.blast(player, at, radius, damage, stages, throwSpeed)`
  hurts, doses and throws everything in range, harder near the middle, with knockback resistance respected.
  The launch, slam and other blasts all call it with different numbers. The art does the same:
  `RadiationArt.blast(...)` draws the launch and the slam as one shape at two sizes.
- **Keep action IDs; change names.** Fission Leap kept the old `radiation_pulse` ID, and Critical Mass kept
  `radiation_exploding_man`, so saved loadouts, `power_balance.json`, config keys and `ArmPoseActions` all
  still match. Only `en_us.json` names changed.
- **Long charges must be stoppable.** Critical Mass charges for three seconds on purpose: other players need
  time to stop it. Shift cancels it, and damage taken during a voluntary charge adds up until it breaks
  (`RadiationService.CHARGE_BREAK_DAMAGE`). An involuntary meltdown can't be stopped. Give any big ultimate a
  wind-up that opponents can see and answer.
- **Fast blast, slow cloud.** The explosion's flash, fireball and shock now arrive within a few ticks
  (`MiniBlast`: fireball time constant 3, dust and condensation 2.2), while the mushroom cloud still rises and
  rolls over at its own pace. Impact should be instant; the aftermath can linger.
- **Centre ground effects on the ground.** A caster who rose while charging still blows a crater at their
  feet's ground: `NuclearFallout.groundUnder(owner)` raycasts down a few blocks.
- **Replace the old effect when you add a new one.** The first EMP rework drew its new set piece *and* the
  old `AbilityEffects` rings, which showed up as thick grey tubes. When a set piece takes over a visual,
  remove the old `AbilityEffects.send` for it.
- **A held effect re-sent as short pieces.** The Meltdown Beam sends a four-tick `RAD_BEAM` piece every two
  ticks; each copy draws at about half strength so the two overlapping copies add up to one. Contaminated
  ground does the same with `RAD_ZONE` (twelve ticks, re-sent every ten, fading in and out over two).
- **A skill tree of interactions, not stats.** Its eighteen nodes (`radiation/RadiationSkills`) each change a move
  or tie two together: Chain Vent bursts the sick, Fallout Boots and Catastrophe turn the leap's ground into a
  combo, Breeder Reactor trades a meltdown for Overdrive. To do this for another power:
  - add the power to the no-stat-bonus list in `SkillTreeService.bonus`, or the positional nodes (`_0_0`,
    `_0_2`, …) keep granting generic cost, damage and cooldown bonuses on top of their new meaning;
  - route the three implicit branch actives (`SkillActionService.canUse/activate`) and the three named
    techniques (`AdvancedTechniques` or `ExpansionSkills`) to the power's own class;
  - keep the node IDs so purchases and prerequisites carry over, and check `name`/`description` against
    `en_us.json` with `python tools/verify-skill-content.py`.

## Three actives in place of three passives (December 2026)

Focused Beam (`radiation_0_2`), Power Transfer (`radiation_power_transfer`) and Second Leap (`radiation_2_2`) are the
Rank III rewards of Meltdown Beam, Reactor Core and Fission Leap (the recipe is [kit-design.md](../kit-design.md), "More
actives"; spec in `tools/rank-rewards/radiation.json`). Their ids are kept, so `RadiationSkills.has` in
`RadiationService`, `RadiationSkills.reactorCore` and `RadiationLeap.relaunch` answer them unchanged. Their slots hold
three actives, each its own class reading `RadiationGeometry`'s `BLOWBACK_*`, `ROD_*` and `QUARANTINE_*`, routed by
mechanic through `AdvancedTechniques` to `RadiationSkills.technique(AbilityUseContext, mechanic)` (it needs the tier),
`ExpansionSkills.canUse` to `RadiationSkills.canUse(player, mechanic)`, and one radiation line in `SkillCatalog`'s
follow-up chain to `RadiationSkills.followUp`. Each keeps its `ServerPlayer`, ticks from `RadiationSkills.tick` and is
forgotten in `RadiationSkills.forget`/`clear`:

- **`radiation/Blowback`** (Meltdown): a point-blank cone from `RadiationGeometry.palms` that burns and throws along the
  aim, and `RadiationGeometry.blowback(look)` throws the caster the other way (its lift clamped, so aiming down is a
  launch). Under 3.9 blocks a tick, so a plain motion packet does. `RadiationEvents.onFall` asks `Blowback.cushioned`
  beside `RadiationLeap.cushioned`; the cushion ends the tick after the caster has been airborne and lands (the fall
  event has run by then) or after `CUSHION` ticks.
- **`radiation/FuelRod`** (Reactor): the rod lands at `rodFlight(distance)` ticks, the same number the `RAD_ROD` drawing
  flies it over; the foe it sticks in is chosen at the throw (a sweep of the eye line clipped at the first block). It
  radiates every `PULSE` ticks at stage I only (`DOSE_CAP` 0): at stage II it priced far over its band. The recall is a
  free follow-up that returns false once the rod is on its way home, and the Core comes back the tick `RAD_ROD_HOME`
  reaches the hand. A throw at nothing is refused before it costs anything (`ACTIVATION_REJECTED` with a reason).
- **`radiation/Quarantine`** (Fallout): the spot is fixed at the press and `RAD_QUARANTINE_MARK` lives exactly
  `QUARANTINE_WINDUP` ticks, so its sweep closes as the fence stands. Each foe's side is taken at closing (or when it
  first comes within `WATCH` of the fence); a crossing puts it back just clear of the fence on its side and throws it
  away from it. A boss is burned but its side is updated, so it walks through. The inside is contaminated with
  `RadiationService.contaminate`, so Half-Life and Catastrophe read it like any patch.

What was learned:

- **Price the ground before you give it away.** Quarantine's 5-second patch is worth about what Fission Star's is (util
  6 in `balance.py`); with that and the fence's soft control its burn had to stay small (2 + tier / 2, once per foe).
- **A stuck thing follows its body, not its throw.** `RAD_ROD_HELD` is bound to the foe it is in and drawn at the body's
  middle, re-sent every 10 ticks; a newer homing rod near it (`RadiationArt.recalled`) stops the stuck one drawing, or
  two rods show for half a second after a recall.
- **First-person hands for a radiation drawing** are `ConjureArt.hand` (camera space); `RadiationArt.palm` and `chest`
  pick those in first person and `RadiationGeometry`'s in third, so a rod or blast leaves the hands the viewer sees.
- Not photographed yet (no client in this pass): `RadiationTreePreview` buys the new ids and ranks Fission Leap so its
  Second Leap shot still works, but has no shots of the three new moves.
