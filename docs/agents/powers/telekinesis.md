# Telekinesis: notes for agents

The far hand (`telekinesis/`, art in `client/effects/setpiece/KineticArt`, numbers and places in
`telekinesis/KineticGeometry`, poses in `client/KineticPoses`): a hand of bent air that does at a distance what the
caster's hand does. Reworked 26 November 2026 from a particle-era kit (pale `PowerParticle` arcs, vanilla block-display
fragments) that also overlapped Matter Assembly (an orbit of fragments and volleys), Invisibility (force bubbles and
shells) and Electrokinesis (a second Remote Hand). What the player sees: [telekinesis.md](../../telekinesis.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## The idea, and what it may not do

- **Only real things move.** Creatures, items, shots, primed TNT, carts, boats, falling blocks. Telekinesis never conjures
  matter (that is Matter Assembly), never raises a wall or shell (Invisibility) and never tears up the ground (Geokinesis).
  A new move that needs "ammunition" takes it from the world or from bodies, never from nothing.
- **Every move is a hand shape.** The pose (`KineticPoses`) and the far hand (`KineticArt.hand`, `claw`) make the same
  gesture: a palm for Shove and Pin, a claw for Grip and Skyfall's haul, cupped hands for Bullet Catch, a pinch for
  Disarm, palms up for Levitate. Pick the gesture first.

## The kit, and the IDs it kept

| ID (kept) | Now | Notes |
| --- | --- | --- |
| `telekinesis_push` | **Shove** | Hits land as the drawn palm reaches each body (`KineticGeometry.shoveArrival`, a per-target countdown in `TelekinesisService.tickShoves`) |
| `telekinesis_grip` | **Grip** | Takes any loose thing too (`TelekinesisService.loose`); the hold follows the look's pitch; a fast hold bats what it sweeps (`swingInto`); a throw adds the recent swing speed (`Grip.whip`) |
| `telekinesis_bullet_stop` | Bullet Catch | Shots hang in two arcs either side of the view (`shotSlot`), eased into place |
| `telekinesis_disarm` | **Disarm + fling** | A free `followUp` flings the plucked weapon (a `Missile` hitting for `weaponDamage`); until then it hangs beside the off hand so it isn't picked up |
| `telekinesis_storm` | Telekinetic Storm | The gather touches nobody: it is the warning |
| `telekinesis_0_0` | Soft Landing | Adds the fall catch (`catchFall`, 20 s per telekinetic) |
| `telekinesis_0_1` | **Pin** (was Vector Lance) | Level drive (a slant meets the floor at once), landed at the swept position |
| `telekinesis_0_2` | Pinned Together (Pin's Rank III reward) | Carried foes are found along the body's path, with line of sight from the body. Off the tree since December 2026; `has(player, "0_2")` still asks for it and `RankPerks` answers |
| `telekinesis_flick` | **Flick** (new, in Pinned Together's slot) | `telekinesis/Flick`: lands on `KineticGeometry.flickTravel(distance)`, the ripple's own clock; head or body fixed by the aim at the cast |
| `telekinesis_remote_hand` | **Beckon** | Renamed so it no longer shares Electrokinesis's Remote Hand name |
| `telekinesis_1_0` | Bowling | The `Thrown` tracker: a moving body hurts what it hits for 70% |
| `telekinesis_1_1` | Round Up (was Gravity Well) | Same mechanics, two cupped hands |
| `telekinesis_1_2` | Carom (was Crossfire) | `TelekinesisService.rebound`, once per throw |
| `telekinesis_kinetic_volley` | **Juggle** | Pops on the server tick; `five_fragments` = Five at Once (Juggle's Rank III reward); `iron_rain` = Spike, a free `followUp` |
| `telekinesis_knock_heads` | **Knock Heads** (new, in Five at Once's slot) | `telekinesis/KnockHeads`: reach, drive and hit on `KNOCK_REACH`/`knockDrive`/`KNOCK_HIT`; Spike now hangs from it |
| `telekinesis_2_1`, `2_0`, `2_2` | Vector Step, Grounding, Second Step | Second Step is a `followUp` while airborne within 40 ticks |
| `telekinesis_force_bubble` | **Levitate** | Creative-flight attribute modifier + slow flying speed, a `StaminaDrain`, a height cap over the ground |
| `telekinesis_wider_bubble`, `bastion` | Raise the Party (Levitate's Rank III reward), Still Air | Still Air is a passive Bullet Catch (`TelekinesisService.stillAir`) that ends with the hover |
| `telekinesis_hand_over_hand` | **Hand over Hand** (new, in Raise the Party's slot) | `telekinesis/HandOverHand`: a motion packet a tick toward the grip; its spring is a free `followUp`; Still Air now hangs from it |
| `telekinesis_skyfall` | **Skyfall** (signature) | Haul, hang, drop on one curve (`KineticGeometry.skyfallLift`); the ring fills on `skyfallWarning` |
| classes `implosion`, `debris_halo`, `gathering_hand` | Clench, Warding Hands, Gathering Hand | Mechanics unchanged; drawn by `KINETIC_CLENCH`, `KINETIC_WARD`, `KINETIC_GATHER` |

## Three actives in place of three passives (December 2026)

Pinned Together, Five at Once and Raise the Party are the Rank III rewards of Pin, Juggle and Levitate (the recipe is
[kit-design.md](../kit-design.md), "More actives"; the data is `tools/rank-rewards/telekinesis.json`). Their ids are kept,
so every `has(player, "0_2" | "five_fragments" | "wider_bubble")` still works. Each new active is its own class with its
own state (keeping its `ServerPlayer`), routed by node id in `TelekinesisSkillService` (`canUse`, `activate`, and
`followUp` for the haul's spring), ticked from its `tick`, dropped in `forget`/`clear` (which `TelekinesisService.stopAll`
already reaches on death, logout, a dimension change and `release`), and listed in `status`. Numbers live in
`KineticGeometry` under `FLICK_*`, `KNOCK_*` and `HAUL_*`, with one timing function each that the art reads too.

- **`Flick`** (`KINETIC_FLICK`): a per-cast countdown of `flickTravel(distance)` ticks, the same clock the drawing's
  ripple uses (the scale carries it, +10 for a head flick), so the snap and the blow are one moment. Head or body is
  fixed at the cast by where the look ray enters the box (`head`: the top `FLICK_HEAD_SHARE`), not by where the foe
  is when it lands. Bowling makes a flicked body a thrown one.
- **`KnockHeads`** (two `KINETIC_KNOCK`s, one bound to each body, and a `KINETIC_IMPACT` at the hit): the meeting point,
  both ends and the axis are fixed at the cast; the bodies are driven from wherever they stand when the hands close
  (`KNOCK_REACH`), along `knockDrive`, and the hit step sets each down at its end through `SpeedService.swept`, so a wall
  between them keeps them apart and nothing lands. A boss is the anvil: its end is where it stands. `holds` answers
  `TelekinesisService.isHeld`, so no other controller takes either body mid-drive.
- **`HandOverHand`** (`KINETIC_HAUL`, re-sent every ten ticks while held; scale 2 is the let-go and supersedes it):
  the player is moved with `TelekinesisService.setVelocity` (a motion packet, gravity made up in the motion) at
  `haulSpeed(age)`, well under 3.9 blocks a tick, so the client's collision keeps them out of walls. Toward a top face
  the steering point rises over the lip by `.4 x` the horizontal gap (up to 1.5) or the feet run into the block's side.
  Clinging sends zero motion every tick (one packet per client tick keeps gravity from accumulating). A haul that
  outlasts `haulTicks(distance)` lets go where it is, with Slow Falling.
- **Tests** (`TelekinesisActivesGameTests`): fake players don't move from velocity, so the haul tests assert the motion
  sent, then `setPos` the player where the haul would bring it and let the next tick arrive.

## How her body moves (December 3, 2026, on the shared rig)

- **`telekinesis/KineticMotion`** bends all 21 of her gestures: the hand is light but the thing is heavy, so the body
  is pulled toward the far weight and then sits back against it (negative fold, hips back). Four families: the grip at
  a distance (hold, pin, clench, catch, levitate, storm, skyfall), the throw (fling, slam, release, swat, hammer: the
  body follows the weight through), the pull (pluck, beckon, lift) and moving herself (backstep, sidestep, juggle).
- **Her fighting style's poses are her own:** `STYLE_LIFT`, `STYLE_SWAT`, `STYLE_SWAT_OFF` and `STYLE_BACKSTEP` were
  only hers and were renamed in place to `KINETIC_…` (their arm code stays in `PowerArmPoses.fighting`); the shared
  sidestep became `KINETIC_SIDESTEP`, which draws the shared arms under her body.
  Grip, her counter, now shows `KINETIC_HOLD` instead of nothing.
- **The fling and the release land on the press now** (`KineticMotion.WHIPPED`, `ARRIVED`); they used to reach full
  stretch 3.5 and 4.5 ticks after the throw had left.
- **Her awakening is `KINETIC_AWAKEN`:** one hand up, shaking as things round her begin to rise; on
  `KineticMotion.AWAKENED` (the intro's charge) both arms are thrown up into a V and everything lifts. The intro's
  release shows the same held gesture again, so it carries on instead of restarting.
- **Matter Assembly borrows `KINETIC_GATHER`, `KINETIC_HOLD` and `KINETIC_RELEASE`;** its row moves the same way, so
  it shares the bodies too. `KINETIC_GATHER` is only Matter Assembly's and is left for its own rework.
- **Read wrong first:** the awakening's raised arms crossed in front of her face (overhead, `zRot` spreads the other
  way round, shapes.md), and Skyfall's raised arm and the shared hammer's raised fists filled the first-person view
  with sleeves (pushed out past the top corner, shapes.md's "gone above the view").

## Reusable patterns

- **Grip holds a meteor too** (December 2026). `GripAction` asks `meteor/MeteorGrips` first (`canUse`, `activate` flings
  a held one, `deactivate` lets go): the held meteor is a `ServerPlayer` to meteor map, paid with `StaminaDrain` at the
  Grip's table drain times `MeteorGeometry.gripCost`, drawn by `MeteorAnswerArt` with `KineticArt.hand` and
  `KineticArt.stroke`. Anything else in the sky Grip should take belongs there, not in `TelekinesisService`
  ([village-events.md](../village-events.md), Starfall).
- **A blow that lands when the drawing reaches it.** A cone used to hit everything at once while its palm was still
  flying. Each target now gets a countdown from `KineticGeometry.shoveArrival(distance, reach)`, the same function whose
  inverse (`shoveTravel`) places the drawn palm, ticked by the service (so tests drive it with `TelekinesisService.tick`).
  Copy this for any travelling wave whose hits should follow it.
- **Swinging what you hold.** The hold point follows yaw and pitch (`KineticGeometry.holdPoint`), the held body chases it
  at up to 2.2 blocks a tick through `SpeedService.swept`, and the last four speeds are kept: anything the swept box
  crosses above 0.55 is batted, and a throw adds `WHIP_BONUS` times the best of them. The client needs nothing extra:
  `KineticArt.grip` smears streaks from the bound body's own motion.
- **Throws aim at the crosshair's target, not along it.** A body held off to the side and thrown "along the look" flies
  parallel to the crosshair and misses close foes. `TelekinesisService.aimAt` takes the foe under the crosshair first.
- **An impact is its own blow.** A slam or wall hit right after a pop or swing lost the earlier hit's damage to vanilla
  invulnerability. `tickImpacts` zeroes `invulnerableTime` first, as `StyleHits.hurt` does.
- **A thing waiting for a second press must not be picked up.** A plucked weapon reached the caster and vanished into the
  inventory before the fling. It now keeps a pickup delay and hangs beside the off hand (`tickPlucked`) until flung or
  the window closes.
- **Old effect kinds speak the new language.** Gifted mobs still send `TK_*` kinds; `client/effects/TelekinesisEffects`
  starts the matching `KINETIC_*` piece on the client (`SetPieceClient.play`), so every telekinetic mob draws the far
  hand with no change to `MobMoves`.
- **A hand that reads at noon.** The first hand was a neon outline and looked like wireframe. `KineticArt.hand` fills a
  rounded palm with a triangle fan (plum in the soft pass, orchid brighter at the rim in the glow pass) and draws fingers
  as glass (`finger`: a dark soft body, an orchid body, a blush line, a faint core). Reuse it for any hand of light.
- **First person stays clear.** The cupped hands fade to 55% for their own caster in first person and drop the lens,
  and caught shots hang in two arcs at the edges of the view.

## Tests and photographs

- `TelekinesisBaseGameTests` (the core keys), `TelekinesisFarHandGameTests` (the tree, Skyfall, swinging and
  throwing, Disarm's fling, Levitate, the catch, cleanup) and `TelekinesisActivesGameTests` (Flick, Knock Heads, Hand
  over Hand):
  `py -3 tools/test.py telekinesis`.
  The test area is twelve blocks across: a foe placed farther out sits in ground that doesn't tick, and a thrown thing
  freezes at its edge.
- `tools/telekinesis-preview.init.gradle` (`uitest/TelekinesisPreview`, flag `heroes.preview.telekinesis`) shoots 30
  scenes with checks into `build/telekinesis-preview/screenshots/`. The first scenes after loading can show a black sky;
  the Shove is shot last for that reason.

## Admin

`/heroesevolved telekinesis status|release [targets]` (`telekinesis/KineticCommands`).
