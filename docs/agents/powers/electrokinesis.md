# Electrokinesis: notes for agents

Elle Bishop's current as a player power (`electro/`, `ElectroArt`). The lightning fighting style is in [fighting-styles.md](../fighting-styles.md). What the player sees: [electrokinesis.md](../../electrokinesis.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## How her body moves (December 4, 2026, on the shared rig)

- **`electro/ElectroMotion`** bends all 22 of her gestures. Elle is playful and showing off, and every strong move is
  the same three beats: an unhurried lean back with the weight on one hip, a fast snap from the front shoulder, then
  off-centre with a little shake-out (`shaken(...)`: a short `Beats.wave` on turn and tilt that dies in four ticks,
  as if the current is still in her). Dodges are pulled along by the bolt. Four families: sparks (jab, cross, clap,
  slam, step, Flashback, the two-finger flick), the bolt from the hand (draw, cast, stream, Arc Lance, calling the
  strike, the orb, the rod to the ground), current through the body (coil, release, overcharge, the palm on a
  conductor, riding the bolt, the awakening) and metal on a line (Counterweight, Winchline).
- **Her fighting style's turns moved onto the rig:** `FightingStylePoseRenderer` keeps only `ELECTRO_STEP`'s lean
  along the line of travel; the jab and cross twist, the clap's lean, the slam's drop and the Flashback's lean back are
  `ElectroMotion`'s now (both at once would double them). The arms stay in `PowerArmPoses.lightningStyle`; the rig's
  `stand` plants the legs over the ones the style sets.
- **Timings come from the server:** the draw loads over `ElectroService.TAP_TICKS` (`DRAWN`); Thunderstrike's hand is
  up by `RAISED` and snaps down at the foe on `ElectroGeometry.STRIKE_DELAY` (`CALLED`), when the bolt lands; the rod
  is driven at the ground between `DRIVE` and `DRIVEN`; the cast's arm starts early (`move(age, -.8F, 1, SNAP)`).
- **Her awakening is `ELECTRO_AWAKEN`** (it was the shared `ARMS_WIDE`, and the release the shared `ARMS_RAISED`):
  hunched round her fists, jittering harder until `ElectroMotion.AWAKENED` (50, the intro's charge), then thrown up
  in a V at the sky on her toes and held. The intro's release shows the same held gesture.
- **Arc Lance** (`ELECTRO_LANCE`, a class skill in `skills/SkillActionService`) was missing from `pose-audit.py`'s
  lists, so it had no "before" strip; the audit now reads each `case "<power>" ->` there.
- **Read wrong, caught by the lint before any photo:** Ride the Lightning's arms swept back to `xRot` 1.35 rose up
  behind her back once the body leaned 30° into the bolt (`behind`); they now stop at 0.95. Grounding Touch's palm,
  tipped up to pitch −120, left a sliver of arm at the edge; it now stops at −102, and the other hand goes below the
  view. The awakening's hands thrown up out of the top of the view left a 1% speck of each arm in the bottom corners
  (the lint ignored specks under 3% then; it now flags any that last two ticks); they now go out under the bottom
  edge and apart, as Cryokinesis's do.

## Reusable patterns from the Electrokinesis rework

Electrokinesis (`electro/`, art in `client/effects/setpiece/ElectroArt`) is Elle Bishop's current: Charge,
Chain Lightning / Live Current, Ball Lightning, Thunderstrike, Ride the Lightning, Storm Surge, Blackout and seven
skills, each with its own arm pose and set piece (November 2026). What the player sees is in
[docs/electrokinesis.md](../../../docs/electrokinesis.md).

- **One art class, a handful of primitives.** Every piece is drawn by `ElectroArt` from `fork` (a jagged channel with
  side branches), `ring` (crackling arcs, below), `corona` (a small faint shell inside orbiting arcs), `braid`, `crawl`
  (a ground-hugging channel, light and burn) and `pulse` (crawlers racing out over the floor), all through `stroke`'s
  three layers.
- **No clean circles (Trello #218, December 2026).** The old `ring` was `Canvas.ring`'s smooth band and `pulse` a
  bright hoop over a dark band with fingers arched under it like a lampshade; players called them low quality and
  lame. `ring` now breaks the circle into a few arcs (about one per 0.85 blocks of length) that wander off it by up to
  `min(0.22 r, 0.035 + 0.05 r)`, with gaps, re-struck every two ticks, with a spur now and then; every caller (warnings,
  coronas, hit rings, Static Screen, Overcharge) changed with it, and a telegraph still reads as its radius. `pulse` has
  no ring at all: `crawl` channels (a damped zig-zag walk, hugging the floor, two or three twigs) run out to the front,
  flickering, with arcs leaping off their tips and the same paths burnt dark in the soft pass. `scorch` lost its dark
  disc for kinked, branching rays. Never draw `c.ring`/`c.disc` in this kit again.
- **A glow on the floor is cut square.** `c.glow` is a camera-facing sprite, so one centred at ground height is clipped
  by the ground into a hard-edged half square (it showed under Grounding Strike and filled a first-person Arc Step).
  Lift each floor glow by its own radius, as `pulse`'s tip glows and Grounding Strike's flare are. Palette: `10172D` shadow, `3D52B8` indigo, `5588FF` blue, `84D5FF` ion,
  `EAF5FF` core. New moves are new arrangements of these, not new primitives (Arc Lance's straight beam, Circuit
  Thread's lit block edges and Arc Lattice's sagging wire are the exceptions, and they still use the palette).
- **Effects leave the palm the player sees.** `ElectroArt.hand(c, owner, reach)` uses `ElectroGeometry.hand` in third
  person and a camera-space point in first person, so a bolt starts at the visible hand in both. Bind the piece to the
  caster (`show(..., player)`) for this to work.
- **Every move has its own pose,** in third (`PowerArmPoses`) and first person (`FirstPersonArmGeometry.electro` and
  `skills`): draw, cast, stream, call, coil, release, ride (arms flung back), cup (palms round the orb), lance (braced,
  straight arm), touch (palm on metal), overcharge (fists clenched at the sides), ground (palm driven down) and point.
- **Held constructs are re-sent short pieces.** Ground Sink's rod, Arc Lattice's anchors and wires go out every ten
  ticks as 12-tick pieces that fade in and out over two (`fade(t, ticks, 2, 2)`), so copies hand over seamlessly. The
  sink's stored charge rides in the piece's `scale` (1 + charge / 16) and brightens the rod's tip.
- **Thin a beam that passes the camera.** Arc Lance dims itself where it runs close by the camera (the front view looks
  straight down it) but not for the caster's own first-person view, where the hand is always beside the camera.
- **Telegraphs share their timing.** `ElectroGeometry.STRIKE_DELAY` and `SURGE_TICKS` drive both the server's delay and
  the warning ring's build, so the marker always fills exactly as the bolt lands.

## Reusable patterns from absorbing Technopathy (November 2026)

Technopathy was retired and its best ideas became six Electrokinesis nodes (`electro/ElectroMachines`): Remote Hand,
Kill Switch, Dead Trigger, Return to Sender, Counterweight and Winchline. They replaced the tree's six flat stat nodes
and kept their positional IDs (`electrokinesis_0_0`, `_0_2`, `_1_0`, `_1_2`, `_2_0`, `_2_2`), so saved builds still
match; Electrokinesis is now on `SkillTreeService.bonus`'s no-stat list.

- **Retiring a power is one table.** `ability/registry/RetiredPowers` maps a removed power to its successor (Technopathy
  to Electrokinesis; Precognition to none). Every loader of a saved power id asks it: a player's power
  (`PowerOwnershipEvents.retired` gives the successor when it is unclaimed, else a random unclaimed power, keeping
  awake, Evolved and Power Level), a gifted mob's `Gift.read`, Sylar's watch list (`SylarData.load`) and Mimicry's
  `Imprint` codec (`RetiredPowers.CODEC`). Removing enum constants that go over the network (`Piece`, `Kind`) means a
  protocol bump in `ModPayloads`. Shared colour lists (`MimicColors`) are indexed on both sides from code, so dropping
  an entry needs no migration.
- **Extra meanings on an existing key, not new keys.** Shift + press first runs the action's `deactivate`; when that
  returns false (nothing to stop) the normal activation runs with `modifierHeld`. Chain Lightning records Shift at press
  (`Hold.off`) for the tap's release; Ride the Lightning reads it in `activate` and tries Counterweight first. Both still
  pay their own cost and cooldown.
- **A ground move settles every step.** Ride the Lightning stepped level from where you stood, so off a ledge or
  mid-jump it ended in the air (Trello, November 2026). `ElectroService.settle` sweeps each half-block step down to the
  floor within `ElectroGeometry.RIDE_DROP` (then closes the last quarter block by bisection with `SpeedService.safe`) and
  ends the ride at a deeper drop. Copy it for any dash that should stay on the ground.
- **Work a device the way a hand would.** `ElectroMachines.permitted` checks build rights, height, border,
  `mayInteract` and posts a `RightClickBlock` (claim mods cancel it). It never posts a `BreakEvent`, which the old
  Technopathy did through `WorldMutationPolicy.canEdit` (that records echoes and mirrors snapshots). Doors are worked
  from their lower half, both halves are checked, and nothing closes on a living body.
- **Is this gun jammed: one question.** `weapons/Jamming.jammed` reads a real `MobEffect` (`ModItems.JAMMED`), so it
  syncs to the jammed player's own client. `TaczLink` cancels `GunShootEvent`, `GunFireEvent` and `GunReloadEvent` on
  **both** sides (a player's shot starts on their client); TaCZ then reports `FORGE_EVENT_CANCEL`. The Company guard's
  `GunGoal` stops while jammed, so his melee takes over.
- **A screen that returns shots needs the swept step.** `ElectroMachines.screenCatch` tests each projectile's whole
  step against every live Static Screen (`SkillActionService.screens`) in `EntityTickEvent.Pre`, `ProjectileImpactEvent`
  and `TaczLink`'s pre-hurt hook. Check the step to the screen's edge with a plain block clip: TaCZ's
  `bulletObstructed` also counts entities on the path and refused clean catches. A turned round is remembered so it is
  not caught twice, and its new course goes to clients with `TemporalProjectilePayload` (as `SylarProjectiles` does).
- **Game-test arenas are walled.** `rewind_empty` is 12 x 6 x 12 inside a barrier. A test round started outside it is
  rightly refused by the cover check; stage shots inside. Drive catch functions directly (as the Vibe and Quake tests
  do) rather than waiting for a bare TaCZ round to tick.
