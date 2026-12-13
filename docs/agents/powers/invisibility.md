# Invisibility: notes for agents

Fade and the force-field kit (`invisibility/`, `ForceArt`). What the player sees: [invisibility.md](../../invisibility.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## How the body moves (December 4, 2026, on the shared rig)

- **`invisibility/ForceMotion`** bends all 15 gestures. Careful, as if the shield could break: side-on behind the
  forearms, chin tucked, weight on the back foot (`GUARD`, which every fighting move returns to). Every strong move is
  the same three beats: gathered in behind the arms, a low step and a push with the hips behind it (`Ease.DRIVE`),
  then leaning into the field as if it pushes back (`strained(...)`: a fold-and-tilt tremble faded in with
  `Beats.settled`, growing as the field closes). Three families: the lens in a fight (jab, cross, a palm to the floor,
  the slide, the bounce), fields (shield, push, build, bubble, crush, nova, the awakening) and light (veil, split,
  disperse), where the body draws in small to be overlooked instead.
- **The fighting style has its own gestures now:** `FORCE_JAB`, `FORCE_CROSS` and `FORCE_SIDESTEP` throw the shared
  `STYLE_*` arms (one `fighting(...)` hand-off in `PowerArmPoses`, a mapping at the top of
  `FirstPersonArmGeometry.pose`) with this body; `FORCE_GROUND` (Field Slam) has its own arms, one palm on the floor
  and the other forearm up across the chest; `FORCE_FLIP` (Bounce) is the renderer's backflip spin with
  `FIRE_FLIP`'s arms and a tight tuck of its own. Nothing sends `STYLE_JAB` itself any more, so `pose-audit.py` now
  counts shared arms borrowed through `fighting(...)` as shown.
- **The counter shows a gesture:** storing Pressure raises `FORCE_SHIELD` for 8 ticks (it showed nothing before).
- **Timings are the server's:** the push is drawn by `DRAWN` and driven out by `PUSHED`; the nova gathers by
  `GATHERED` and is flung on `ForceFieldService.NOVA_WINDUP` (`FLUNG`), when the server lets it go.
- **The awakening is `FORCE_AWAKEN`** (it was the shared `ARMS_WIDE`, which left a sliver at the edge of the view):
  folded small behind crossed forearms, shaking harder until `ForceMotion.AWAKENED` (40, the intro's charge), then
  thrown open, low and wide, and held. The intro's release shows the same held gesture. In first person the hands stay
  under the bottom edge the whole way, as Cryokinesis's do.
- **Crouch with the feet, never a negative `lift`:** a lowered stance is wider feet (the rig drops the hips by what the
  stance needs); `lift(-x)` would sink the feet into the floor.

## Reusable patterns from the Invisibility rework

Invisibility (`invisibility/`, art in `client/effects/setpiece/ForceArt`) became a force-field kit in November
2026. What the player sees is in [docs/invisibility.md](../../../docs/invisibility.md).

- **The kit.** Fade (shared with friends and pets within 3 blocks), Lens Shield → Force Push, Force Bridge,
  Bubble → Crush (or a shelter for friends) and Force Nova. The two-press moves use `SimpleAction.followUp`, like
  Fission Leap. The tree is Veil, Aegis and Pressure, routed through `invisibility/InvisibilitySkills`.
  - The moves feed each other: blocked hits store Pressure for the Push, a Push sends a held bubble rolling, the Nova
    hits held foes double and breaks your own bridges and barriers into shards.
  - Action and node IDs are unchanged from the older kits.
- **One shape language.** `ForceArt` draws every field from four primitives:
  - `lens`: a bowed round sheet with a facet lattice and a three-layer rim.
  - `pane`: a flat sheet with facets and lit edges.
  - `cage`: a shell wrapped in six great circles.
  - `facet`: a tumbling triangle shard.

  Palette: `9CC8FF` field, `E8F4FF` edge, `3F6FD8` deep, `B6A2FF` sheen, `1E2A44` stress cracks (normal blending).
- **One palette for the whole power, in one place: `client/effects/setpiece/ForcePalette`.** A review found three looks
  (blue fields in `ForceArt`, silver/cyan/violet optics in `InvisibilityEffects`, a cyan cloaked body in
  `OpticalClient`). All three read `ForcePalette` now (the Fade's strokes and the cloaked body's tint, contours, hands and
  HUD ring included), the Fade's broken loops are drawn in three layers like every field, and the awakening's colour is
  the field blue. A new Invisibility visual takes its colours from `ForcePalette`, never its own constants.
- **Held fields that end at once.** Re-sent pieces (shield, bubble, disc, bridge, wall) can linger up to ten ticks
  after the server ends them. `SetPieceClient.superseded(active, pieces, now)` lets a piece stop drawing as soon as
  a later piece replaces it on the same entity (or, if unbound, at the same origin and target). For example, the
  bubble stops when its `FORCE_CRUSH` or `FORCE_SHATTER` arrives, and the shield stops when its `FORCE_PUSH` does.
  Bind the ending piece to the same entity so the match works.
- **Stairs without jumping.** Players standing on a Force Bridge get a transient `Attributes.STEP_HEIGHT`
  modifier (+0.5), removed when they leave or the bridge ends, so one-block steps walk like a ramp.
- **Eight headings, one shape function (December 2026).** Force Bridge snapped to north, south, east or west, so
  aiming between them gave no diagonal staircase (Trello). `ForceGeometry.Heading` picks the nearest of eight;
  `bridgeSlope` keeps the look's true angle (a diagonal step is 1.41 blocks long, so it rises up to 1.41), and on a
  diagonal `bridgeCell` joins each step's cell with the two that fill the corners behind it, half a step lower, so
  neighbouring cells are never more than a block apart. A diagonal of single cells touches only at corners and
  can't be walked. The piece's target is one step past the end (`bridgeEnd`/`bridgeSpan`), so even a one-step span
  says its heading; the art draws a diagonal cell by cell (`ForceArt.diagonalSteps`). The game test walks every
  heading at ±45 and ±60 degrees and checks the band is connected and walkable.
- **A shape drawn cell by cell needs every open face, not only its top.** The diagonal bridge first drew each cell's
  top, risers to lower neighbours and a rail on open edges; its zigzag outer faces were left open, so seen from the
  side every step looked like a block with a corner cut away and the riser behind showed through (Trello, December
  2026). `diagonalSteps` now draws each face with no bridge beside it as the block's whole side, but only when it
  faces the camera (`n.dot(c.camera() - point on the face) > 0`): the fills are additive, and with both sides drawn
  the near side, the far side and the risers between stacked to plain white against the sky. Photograph a shape like
  this from both sides (`19-bridge-diagonal-stairs-far-side`, `19-bridge-diagonal-level-far-side`): a camera on one
  side only sees half its open faces.
- **Shells that are worn through, not percentages (December 2026).** The Lens Shield cut frontal harm by 70% and a
  shelter halved harm from outside, so TNT still hurt and nothing could break through (Trello). Both now hold a
  `ForceFieldService.Guard` (what they can still take, like the Vanishing Act Ultimate's bubbles): a guarded blow
  (`guarded`: it has a source position and isn't tagged `BYPASSES_SHIELD` or `BYPASSES_INVULNERABILITY`) is taken
  whole until the guard is spent, then the shell shatters and the rest passes. Blasts are always guarded, whoever lit
  them; a shot stopped in flight wears by `shotWear`. `ExplosionKnockbackEvent` zeroes the throw of a blast a shell
  took whole (vanilla hurts before it throws, so a shell the blast broke is already gone). Tests:
  `theLensShieldTakesBlowsAndBlastsWholeUntilItShatters`, `aShelterSurvivesTntBesideYouAndBreaksUnderMore`.
  - Wear rides on the pieces: the shield's target `z`, a shelter's target height above its centre, drawn as
    `ForceArt.wearCracks` (seeded by the covered body, so the cracks stay put between re-sends).
  - **One send a tick.** Copies of one piece sent in the same tick supersede each other on the client
    (`SetPieceClient.superseded` lets a same-piece copy win once two ticks old, and equal starts all win), so none
    is drawn. Several blasts in one tick, each re-sending the shell, made the shelter vanish. A struck shell sets
    `worn` and the tick re-sends it once.
  - A preview player is `abilities.invulnerable`, and vanilla refuses an invulnerable player's hits before any event,
    so a preview that shows a shell being struck turns that off and gives Resistance V instead (`InvisibilityPreview.tough`).
- **Solid constructs that are drawn, not textured.** Force Bridges and Barriers are temporary `minecraft:barrier`
  blocks placed with `cryo/TemporaryBlocks.place` (so they restore after a crash) and removed with
  `TemporaryBlocks.restore`, which skips the ice-melt particles. The client draws the panes from the same
  `ForceGeometry.bridgeCell` the server placed, so the picture is exactly the solid cells.
- **Constructs only friends can see.** `ForceFieldService.show` sends a set piece to each friendly viewer instead of
  `SetPiecePayload.send` when the caster has Unseen Constructs. Use this for any private or stealthy object.
- **Holding a creature.** A bubble re-anchors its target every tick (`teleportTo`, or `connection.teleport` for a
  player) and cancels damage whose source is the held creature. Rolling a held creature is the same anchor
  moved by `SpeedService.swept` each tick.
- **Catching projectiles.** Each field scans nearby `Projectile`s every tick with its own shape test
  (`ForceGeometry.onShield`, a radius, a wall's box) and either discards them or, with Rebound, aims them back at
  their shooter and takes ownership, which stops them being caught twice.
- **Hiding things that aren't players.** `InvisibilityService.hide` sends `UnseenPayload` for any entity;
  creatures are cancelled by `UnseenClient`'s render hook and everything else by `mixin/UnseenObjectMixin`.
- **Hiding is the power's own, never a potion.** Vanishing Act once gave friends vanilla Invisibility, which hunters
  already chasing ignore, under bubbles every player could see (Trello, November 2026). It now gives players a timed
  `InvisibilityService.fade` and anything else `hide` (both make hunters lose them), draws its bubbles only for the
  caster's friends (`VanishingAct.unseenPiece`, like `ForceFieldService.show` for Unseen Constructs), and a broken
  bubble `unfade`s or `unhide`s its friend. Test: `vanishingActHidesFriendsFromHunters`.
- **Blasts held inside a bubble.** The Trello asked for bubbles that contain creepers, explosives and, at high
  tier with constant use, a nuclear blast (November 2026).
  - `ForceFieldService.blast` listens to `ExplosionEvent.Detonate` at `HIGHEST`, so village repairs and the other
    listeners never see the blocks it kept. A blast counts as inside a bubble if its direct source is the held
    creature (or sealed explosive) or its centre is within the sphere.
  - If the blast's `radius()` is at most `blastHold` (2 + tier, Tight Seal one more), the handler clears the
    affected blocks and drops every affected entity outside the sphere. A bigger blast pops the bubble first, so
    the held-attacker damage cancel no longer applies and the blast lands in full.
  - Primed TNT and TNT minecarts aren't living, so they get their own small `Seal` map rather than a `Bubble`
    (which is built around a `LivingEntity` target).
  - Reactors use the shared question `RadiationService.aboutToBlow`, `holdBack` and `defuse(t, core, by)` (both
    kinds, player and villager), which `SpeedContainment` now calls too. A bubble below `REACTOR_TIER` breaks at
    once in `contain`, so a low-tier bubble can never sit on a detonation and cancel its damage. A held reactor
    drains `REACTOR_DRAIN` a second (cost-scaled) in `holdReactor` and ends the moment it can't be paid.
  - Tests: `aBubbleHoldsACreepersBlastInUnlessItIsTooBig`, `aimingBubbleAtPrimedTntSealsItsBlastIn`,
    `onlyATierFourBubbleHoldsCriticalMassAndDefusesIt`.
- **A held cost that follows how you move.** Fade charged a flat 2 a second, so crouching cost the same as
  sprinting (Trello, November 2026). `InvisibilityService.upkeep` now takes the table's `drain` (2, walking) times
  0.5 crouched or still and 2 sprinting, plus 1 per friend sharing, and the tick drains a twentieth of it every tick
  (mastery is paid in whole points from `Fade.spent`). Movement is measured once a tick (`moving`) and both the cost
  and Exposure read it. Test: `fadeCostsLeastCrouchedAndMostSprinting`.

## Three actives in place of three passives (December 2026)

Long Vanish, Steady Disc and Tight Seal are the Rank III rewards of Vanishing Squad, Force Disc and Bubble (the recipe
is [kit-design.md](../kit-design.md), "More actives"; Tight Seal keeps `invisibility_2_2`, and `ForceFieldService.blastHold`
still asks `has(TIGHT_SEAL)`, which `RankPerks.earned` answers). Their slots hold three new actives, each its own class
reading `ForceGeometry`'s `BLIND_*`, `SKIP_*` and `MINE_*`, routed by `ExpansionSkills` to `InvisibilitySkills.technique`
and, for their free second presses, `InvisibilitySkills.followUp` (one branch in `SkillCatalog.Node.action()`). All three
tick on `ForceFieldService.tick`, keep their `ServerPlayer`, are dropped in `ForceFieldService.forget` and cleared on
`ServerStoppingEvent`:

- **`invisibility/Blindfold`** (Veil): `cannotSee(looker, seen)` is the one question; `InvisibilityService.target` and
  `visibility` ask it first, so a blind creature can't take the caster or a friend however close (the Fade's two-block
  rule doesn't apply) and looks past them. `lose` also clears `lastHurtByMob` and the brain's `ATTACK_TARGET` each tick,
  so a brain mob (piglin, warden) lets go too. The step behind (`ForceGeometry.blindSpot`, turned up to ±1.8 rad and a
  block up or down until the body fits on a floor in clear sight) teleports with `SnapBodyPayload`. A boss gets
  `BLIND_BOSS_TICKS`; a player foe also gets vanilla Blindness.
- **`invisibility/SkippingLens`** (Aegis): the server keeps the drawing's schedule: each leg's ticks
  (`ForceGeometry.skipTicks`, capped so `FORCE_SKIP`'s life covers the flight and its answer) travel in the piece's
  `scale`, and the strike lands on that tick. The first leg sends the thrower's id as the seed so the art leaves the
  visible hand. Each foe once (`invulnerableTime = 0` before the hit, so a fresh i-frame never eats a leg).
- **`invisibility/PressureMine`** (Pressure): armed after `MINE_PLANT` (the bead's flight), tripped within
  `MINE_TRIGGER` across and `MINE_TRIGGER_HEIGHT` up; lit, it waits `MINE_FUSE` and bursts where it was pressed in, so
  stepping out of the flare dodges it. The armed mine goes through `ForceFieldService.show(..., construct = true)`
  (hidden from foes with Unseen Constructs), but `FORCE_MINE_FUSE` goes to everyone: the telegraph is never hidden. An
  unloaded spot waits instead of bursting.

Their drawings are in `ForceArt` (`blindfold`, `blindStep`, `skip`, `skipHome`, `mine`, `mineFuse`), built from the same
`lens`/`pane`/`facet` shapes and palette; `fromHand` starts a piece at the caster's visible palm when the caster is near
where the server said. Not photographed yet: the build ran without a game client, so take the side shots
(`TempestCamera.fix`) with real foes before calling the art done. Tests: `InvisibilityActivesGameTests`.
