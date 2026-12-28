# Invisibility: notes for agents

What the player sees: [invisibility.md](../../invisibility.md). Part of the notes for coding agents: start at
[AGENTS.md](../../../AGENTS.md).

## The rework of December 28, 2026 (read this first)

The power was made again on 2.0's kit: one rule (nothing it makes can break until it's been seen, and that goes for the player too), six
presses a move, a fighting style (Force Palm), hidden techniques and a compass tree. The design and its reasons are
[invisibility-rework.md](../../invisibility-rework.md). Action and node ids were kept. It is still an **old world power**
([1.0-powers.md](../1.0-powers.md)): `newpower/Remade` lists it, and it climbs to Level 20 with three branches (Aegis, Veil, Pressure).

| What | Where |
| --- | --- |
| **The rule:** how much of a thing has been found, where, and how it's forgotten | `invisibility/Found`, on every pane, bubble and faded body |
| The panes: putting up, striking, shattering, who's told, Nobody Here | `Pane` (its kinds), `Panes` (a `Reserve`), `PanePayload`, `client/ClientPanes` |
| What a pane stops, on both sides | `PaneSolids`, asked by `mixin/PaneCollisionMixin` |
| The five moves by press | `ForceMoves.press` to `Lenses`, `Pushes`, `Bubbles` (and `ForceFieldService`), `Novas`, `Bridges`, `InvisibilityService` (Fade) |
| Fists, heads, the next blow | `Sore` |
| Hiding blocks and things, blasts thrown | `HiddenThings`, `Outside` |
| The tree, hidden techniques | `InvisibilitySkills`, `ForceSkills`, `Blindfold`, `SkippingLens`, `PressureMine`, `ForceHidden` |
| The style, the Signature, the Ultimates | `ForceStyle`, `Bastion`, `ForceUltimates` |
| Drawing | `setpiece/PaneArt` (the rule, the moves, the tree), `ForceArt` (the Ultimates, combos and what others send), `ForcePalette` |
| The body | `ForceMotion` (waist, neck), `client/ForcePoses` (arms, legs in the air) |
| Tree page, admin | `gui/InvisibilityCompass`, `ForceAdmin` |
| Pictures | `tools/new-powers-preview.init.gradle -Ppower=invisibility`, scenes in `uitest/InvisibilityScenes` |
| Tests | `InvisibilityReworkGameTests`, `InvisibilityActivesGameTests`, `InvisibilityGameTests` (bridges, blasts, hiding) |

- **Ask `Found`, never add a second guard.** `blow` takes a blow and returns what got through; `find` shows a bit of it with no blow (rain,
  sand, a nose); `share`, `cracked` and `broken` answer the rest. Forgetting is worked out from the tick it was last touched, so nothing
  ticks it. A blow on the clear one is asked about **before** it is added, or nothing ever comes out of nowhere.
- **Each side is told a different thing.** `PanePayload` carries `OURS` or `FOE` for the one it's sent to, and the patches. The art draws
  only patches for foes, and an outline as well for the owner's side. Anything only friends may see goes through
  `ForceFieldService.show(..., construct = true)`. Jade never names a barrier block (`JadeClient`).
- **A pane isn't a block,** so a mob can't plan its way round one, and that's what it's for. It stops foes on the server and on the client
  of whoever is moving; a friend's client is told it doesn't stop them.
- **`friend` and `foe` aren't opposites.** A dead body is neither. Never Here asks `!friend`, because by then the foe has died.
- **A thrown thing that can stop early needs a seed.** The plate's flight is drawn to the end of its reach; when it hits, the same piece is
  sent again with that seed and no length, and `SetPieceClient` takes the old one out.
- **A flat pane under somebody's feet must be drawn above the ground** (`ForceGeometry.carriedAt`), or the floor hides it.
- **Bastion's dome is told again until it bursts.** Re-send up to `HOLD`, or it's gone just before the best part.
- **Low fighting moves reach all round** as well as ahead: a shared test asks every style.

### How their body moves

Somebody who'd sooner you hadn't noticed: they've put a hand up, and it turns out there was a wall there. Four families: the hold (one flat
palm that gives an inch), the press (slow, off the back foot), the fold (turned edge-on until there's nothing left), and nothing. They
never throw a fist, and they never hurry.

- **In `client/ArmScores` a positive second number brings the hand in** across the chest, and a negative one takes it out. The first poses had
  it backwards: hands that should have met at the heart drifted apart. A strip from the front shows it at once; one from the side doesn't.
- **Riding something needs a held pose** (`FORCE_RIDE`), told again every 8 ticks, or the legs run on the spot.

## With Hydrokinesis (Fish Tank)

`ForceFieldService.fishTank` asks `hydro/Waters.near` every 5 ticks for a friend's water that isn't round its owner. A full bubble soaks
whoever is in it, lifts its anchor half a block and lasts `TANK_MORE` longer (not for players or bosses).

## Reusable patterns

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
  this from both sides: a camera on one side only sees half its open faces.
- **Solid constructs that are drawn, not textured.** Force Bridges and Barriers are temporary `minecraft:barrier`
  blocks placed with `cryo/TemporaryBlocks.place` (so they restore after a crash) and removed with
  `TemporaryBlocks.restore`, which skips the ice-melt particles. The client draws the panes from the same
  `ForceGeometry.bridgeCell` the server placed, so the picture is exactly the solid cells.
- **Holding a creature.** A bubble re-anchors its target every tick (`teleportTo`, or `connection.teleport` for a
  player) and cancels damage whose source is the held creature. Rolling a held creature is the same anchor
  moved by `SpeedService.swept` each tick.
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
  - If the blast's `radius()` is at most `blastHold` (2 + tier, Take It Outside one more), the handler clears the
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

## Three actives, each its own class

They read `ForceGeometry`'s `BLIND_*`, `SKIP_*` and `MINE_*`, tick on `ForceFieldService.tick`, keep their `ServerPlayer`, are dropped in
`ForceFieldService.forget` and cleared on `ServerStoppingEvent`:

- **`Blindfold`**: `cannotSee(looker, seen)` is the one question; `InvisibilityService.target` and `visibility` ask it first, so a blind
  creature can't take the caster or a friend however close. `lose` also clears `lastHurtByMob` and the brain's `ATTACK_TARGET` each tick, so
  a brain mob (piglin, warden) lets go too. The step behind (`ForceGeometry.blindSpot`) turns until the body fits on a floor in clear
  sight, and teleports with `SnapBodyPayload`.
- **`SkippingLens`** (Force Push's evolution): each leg's ticks (`ForceGeometry.skipTicks`) travel in the piece's `scale`, and the strike lands
  on that tick. Each foe once (`invulnerableTime = 0` before the hit, so a fresh i-frame never eats a leg).
- **`PressureMine`**: armed after `MINE_PLANT` (the bead's flight), tripped within `MINE_TRIGGER` across; lit, it waits `MINE_FUSE` and bursts
  where it was pressed in, so stepping out of the flare dodges it. The armed mine is hidden from foes, but `FORCE_MINE_FUSE` goes to
  everyone: the telegraph is never hidden. An unloaded spot waits instead of bursting.
