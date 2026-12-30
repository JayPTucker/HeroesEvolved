# Induced Radioactivity: notes for agents

What the player sees: [induced-radioactivity.md](../../induced-radioactivity.md). The meltdown field and suits are in
[hazards-and-suits.md](../hazards-and-suits.md). Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## The rework of December 28, 2026 (read this first)

The power was made again on 2.0's kit: one rule (it won't stop building, you only choose who gets it), six presses a move, a fighting
style (Hot Hands), hidden techniques and a compass tree. The design and its reasons are
[radioactivity-rework.md](../../radioactivity-rework.md). Action and node ids were kept. It is still an **old world power**
([1.0-powers.md](../1.0-powers.md)): `newpower/Remade` lists it, and it climbs to Level 20 with three branches (Meltdown, Reactor,
Fallout). Where a section below this one speaks of the old numbers, the code wins.

| What | Where |
| --- | --- |
| The rule: the climb, what's paid, Red Line, the five seconds after | `radiation/Core`, a `Reserve` of 100 saved in the old stress attachment |
| A vent: what it's worth, who it reaches, Searing Palms, Chain Vent, Straight Through | `Vents` |
| A dose: burning, passing on, water, milk, carriers | `RadiationSickness` |
| The five moves by press | `RadiationMoves.press` to `Heat` (and `Melting`), `RadiationLeap`, `Pulses`, `Beams`, `Masses` |
| The big one, hot ground, rescues, other systems' way in | `RadiationService` (`critical`, `aboutToBlow`, `contaminate`), `NuclearFallout`, `MeltdownField` |
| The tree | `RadiationSkills`, `FuelRod`, `Quarantine`, `FissionStar` |
| Hidden techniques, two friends' reactions | `RadiationHidden`, `Partners` |
| The style, the Ultimates | `HotHandsStyle`, `RadiationUltimates` |
| Numbers | `RadiationGeometry`, read by the art too |
| Drawing | `setpiece/CoreArt` (the rule, the moves, the tree), `RadiationArt` (the blast, hot ground, what mobs and the story send) |
| The body | `RadMotion` (waist, neck), `client/RadiationPoses` (arms) |
| Tree page, HUD, Geiger, admin | `gui/RadiationCompass`, `client/ClientReserves`, `client/ClientGeiger`, `RadiationAdmin` |
| Pictures | `tools/new-powers-preview.init.gradle -Ppower=radiation`, scenes in `uitest/RadiationScenes` |
| Tests | `RadiationReworkGameTests`, `RadiationActivesGameTests`, `RadiationGameTests` (the blast, the awakening, rescues) |

- **Core is what the moves cost.** The five core moves are zero stamina in `balance.py`; `Core.pay` takes nothing while it is `pinned` (Red
  Line, Steady Hands). A `Vent` reads what it's worth before it pays.
- **Ask `Core.before(p)` for "how hot were they?" after a move has paid.** A check made after the cost turned Straight Through off for
  anybody between 81 and 90.
- **`critical` and `aboutToBlow` keep their old meaning** for every rescuer (a runner, a bubble, the cold), Red Line's last five seconds
  included. An unchosen meltdown stops under half, but not while a rescuer is holding it, or their ten seconds would end early.
- **A dose is one strain with its own `seen` list,** so nobody catches it twice and a crowd can't feed itself. It only passes between
  somebody's foes. The effect icon only mirrors it: changing an effect from inside its own tick crashes the walk, so changes wait
  for the end of the tick.
- **Dodge-key moves look 8 blocks out for whoever swung,** because the back dodge itself carries you 5 or 6.
- **A held drawing is told again every couple of ticks, and lives a little longer than that.** Two tellings in the same client tick have
  the same start, so "draw the newest" flips between them. The thrown piece takes the old one out as the new one arrives
  (`SetPieceClient`, by seed); a ray keeps the newest in `CoreArt.newest`.
- **A flat ring round a body can't be seen from the side.** Lead Skin was three of them, and photographed as nothing; it is shingles now
  (`Canvas.box`, turned by `-turn` to face outwards).

## Reusable patterns from the Induced Radioactivity rework

- **One hand, read by both sides.** `RadiationGeometry` (`hand`, `offHand`, `cupped`, `core`) is where light leaves the body; the server
  (`RadiationService.hand`) and `RadiationArt` both read it, so the heat leaves the hand you see, first person
  included. The power has its own poses (`ArmPose.RAD_CUP`, `RAD_PALMS`, `RAD_FLARE`, `RAD_GRIP`, `RAD_RAISE`,
  `RAD_POINT`, drawn in `client/RadiationPoses`, dispatched from `PowerArmPoses` and `FirstPersonArmGeometry`) instead
  of borrowing Pyrokinesis's and Electrokinesis's.
- **Remove a move's old generic gesture too.** A shared table (gone now) was applied after every action, so its old rows
  for Radiant Touch, the EMP and the Meltdown Beam replaced the new `RAD_*` gestures on the same tick, and the beam's
  arms dropped after 15 ticks while it was still firing. Tests that called `RadiationService` directly never saw it.
  A test of a gesture presses the real key (`RadiationReworkGameTests`). Photographing them from those keys then showed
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
  *or* when its time runs out (`SLAM_MOST`). Without the timeout, a test player (or a player whose packets
  lag) would hang in the slam forever.
- **Cushion falls for a window, not an instant.** `StyleMotion.cushion(p, ticks)` keeps falls from hurting until a little after they
  land. The server can process the landing packet a tick
  after it ticks the move.
- **Keep action IDs; change names.** Fission Leap kept the old `radiation_pulse` ID, and Critical Mass kept
  `radiation_exploding_man`, so saved loadouts, `power_balance.json`, config keys all
  still match. Only `en_us.json` names changed.
- **Long charges must be stoppable.** Critical Mass charges for three seconds on purpose: other players need
  time to stop it. Shift cancels it, and damage taken during a voluntary charge adds up until it breaks
  (`RadiationService.CHARGE_BREAK_DAMAGE`). An involuntary meltdown can't be stopped. Give any big ultimate a
  wind-up that opponents can see and answer.
- **Every ring has a corona.** `CoreArt.edge` draws the hard bright line, then the glare off it and thin straight rays (`flare`). The rays' width is
  a length, not a share of the circle: shared out by angle they came out as a cog's teeth on a ring 16 blocks wide.
- **A blast brighter than the day throws shadows** (`CoreArt.shadows`): a black shape on the ground behind everybody near it, away from it,
  for half a second. It's what makes the flash read as light at noon, when a glow can't.
- **Fast blast, slow cloud.** The explosion's flash, fireball and shock now arrive within a few ticks
  (`MiniBlast`: fireball time constant 3, dust and condensation 2.2), while the mushroom cloud still rises and
  rolls over at its own pace. Impact should be instant; the aftermath can linger.
- **Centre ground effects on the ground.** A caster who rose while charging still blows a crater at their
  feet's ground: `NuclearFallout.groundUnder(owner)` raycasts down a few blocks.
- **Replace the old effect when you add a new one.** The first EMP rework drew its new set piece *and* the
  old `AbilityEffects` rings, which showed up as thick grey tubes. When a set piece takes over a visual,
  remove the old `AbilityEffects.send` for it.

## Fuel Rod and Quarantine

- **`FuelRod`**: the rod lands at `rodFlight(distance)` ticks, the number the drawing flies it over; the foe it sticks in is chosen at the
  throw. The recall is a free follow-up that returns false once the rod is on its way home, and the Core comes back the tick it reaches the
  hand. A stuck rod is bound to the body it's in, not to its throw.
- **`Quarantine`**: the spot is fixed at the press, and the mark lives exactly `QUARANTINE_WINDUP` ticks. Each foe's side is taken at closing;
  a crossing puts it back on its side. A boss is burned but its side is updated, so it walks through.
- **Price the ground before you give it away.** A 5-second patch of hot ground is worth about what Fission Star's is (`balance.py`).
