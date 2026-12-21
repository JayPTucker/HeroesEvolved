# The player's body: how it works and how to move it

Facts read from the decompiled 1.21.1 sources (`build/moddev/artifacts/neoforge-21.1.242-sources.jar`: `HumanoidModel`,
`PlayerModel`, `ModelPart`, `LivingEntityRenderer`, `PlayerRenderer`, `CapeLayer`, `ElytraLayer`). The maths was run
against the game's own JOML 1.10.5 on November 28, 2026. Read this before writing any pose code.

**The rig is built.** Use these, and never write a second way to bend or blend a body:

| Class | Side | What it does |
| --- | --- | --- |
| `motion/BodyPose` | both | what a gesture does with the waist, hips, head and feet, the same for either hand |
| `motion/Gestures` | both | `body(pose, age)`, `HELD` (gestures that keep their age when sent again), and `trial` for previews and tests |
| `motion/BodyRig` | both | the maths: the torso's turn, the hips, planted feet, and turns back into angles |
| `motion/BodyAnchors` | both | where the shoulders are, bent or not: where effects start |
| `client/BodyMotion` | client | after vanilla: blends the limbs, then bends the body. `before` undoes what vanilla never resets |
| `client/Blend`, `client/HandMotion` | client | one blend's timing; first-person hands |
| `client/LeaningModel` | client | how the body being drawn is bent, for capes and elytra |

## What the model is

**Seven loose boxes.** The head, hat, body, two arms and two legs are all children of the root. No part moves another:
turn the body and the arms and head stay where they were. Anything that should move with the torso must be moved by us.

Units are pixels: 16 to a block before the player's 0.9375 scale, so one pixel is 0.0586 blocks in the world. **y points
down.**

| Part | Pivot standing (x, y, z) | Pivot crouching | Reaches |
| --- | --- | --- | --- |
| head (and hat) | 0, 0, 0 | 0, 4.2, 0 | up to y −8 |
| **body (and jacket)** | **0, 0, 0: the neck, not the waist** | 0, 3.2, 0, pitched 0.5 | down to y 12 |
| right arm (sleeve) | −5, 2, 0 | −5, 5.2, 0 | hand 10 below the shoulder |
| left arm (sleeve) | 5, 2, 0 | 5, 5.2, 0 | same |
| right leg (pants) | −1.9, 12, 0 | −1.9, 12.2, 4 | foot 12 below the hip |
| left leg (pants) | 1.9, 12, 0 | 1.9, 12.2, 4 | same |

The body pivots at the **neck**. Setting `body.xRot` to 30° leaves the neck still and swings the waist 6 pixels away
from the hips, so the body comes apart. A lean has to move the body's pivot too (below). Vanilla's punch is the model
for this: `setupAttackAnimation` turns the body and works out new places for both shoulders by hand.

### Two frames with opposite signs

The same lean has different signs in the two places poses are written. Mixing them up is the easiest mistake to make.

| Positive means | On a part (`PowerArmPoses`, model space) | On the whole model (`FightingStylePoseRenderer`) |
| --- | --- | --- |
| pitch (x) | lean forward | lean forward |
| yaw (y) / `twist` | chest turns to the player's **right** | chest turns to the player's **left** |
| roll (z) / `roll` | head tips to the player's **left** | head tips to the player's **right** |

In model space, −z is forward and −x is the player's right. Most existing code handles left-handed players with `inward`
(−1 when right-handed, +1 when left-handed) or `handed` (the opposite signs). Mirror yaw, roll and sideways movement,
but never pitch or height.

### What vanilla resets, and what it doesn't

`setupAnim` runs for every player each frame. It resets every rotation of the arms and legs, the head's and body's
pitch and yaw, arm x/y/z, leg y/z, head y and body y. **It never resets head roll or head x/z, body roll or body x/z,
leg x, or any part's scale.**

**One model is shared by every player with that arm width.** Whatever we set on a field vanilla doesn't reset stays
there for the next player drawn, and for everyone after that. `BodyMotion.before` (from `PlayerModelMixin`, at the
start of `setupAnim`) puts them back before **every** pose once a model has been bent. Resetting only when the last
body was bent is not enough: an afterimage loads a saved, bent pose into its model between captures. It uses each
part's `getInitialPose`, because another mod's player model may start its legs somewhere else. A pose that moves
anything else vanilla leaves alone (a part's scale) must be added there.

### Order of events in a frame

1. `RenderPlayerEvent.Pre`: the whole model can be turned here (`FightingStylePoseRenderer`, `FlightPoseRenderer`,
   `CryoRidePoseRenderer`). **Never push in `Pre` and pop in `Post`.** `Post` never comes when a later handler cancels
   the render (a shapeshifter's stand-in, a cyclone, a dialogue, another mod), and a body drawn inside its own render (a
   combo's copies) confuses any count kept by entity id. Either way the frame ends one entry deep and the game stops
   with "Pose stack not empty" (December 2026, the Wither fight in the MCA test pack). Instead:
   - call `PoseBracket.open(stack, entity, kind)` before the first transform and `PoseBracket.close` in `Post`: the bend
     goes onto the entry already on top and is written back, so nothing is left over if `Post` never comes;
   - subscribe `Pre` at `EventPriority.LOWEST`, so a handler that cancels runs first and the bend is never laid at all;
   - entity fields borrowed for the draw (body and head yaw, walk speed) are saved once per body and given back at
     `Post`, and at `RenderFrameEvent.Post` for any whose `Post` never came (`FlightPoseRenderer.Borrowed`,
     `EntityCarryPoseRenderer`);
   - a body or block an effect draws itself pushes and pops inside `try`/`finally` (`BodyCopies`, `SetPieceClient.blocks`).
2. `setupRotations` (body yaw, swimming, gliding, sleeping, dying), then a flip to y-down, then the 0.9375 scale.
3. `setupAnim`: `PlayerModelMixin` calls `BodyMotion.before` at its start and `BodyMotion.after` at its end, which
   runs `PowerArmPoses.apply`, blends, then bends the body. Poses set any earlier are overwritten.
4. The model is drawn, then the layers are.

**`PlayerRenderer.renderHand` (vanilla's first-person hand) calls `setupAnim` too.** It resets only the arm's pitch
afterwards, so a moved shoulder or any other angle moves the player's own hand on screen. It passes an age of exactly
0, which is how `BodyMotion` knows to leave it unblended and unbent. `TimeGhosts`' marker and the Time Veil's stand-in
pass 0 too, so they get the same. Our own gestures draw first-person hands separately.

## Bending at the waist

Turn everything above the waist about the hips. Read the hips from the body as vanilla left it, so crouching works too.
Tested: the waist stays put (to 0.0000 px), and the shoulders keep their exact distance from the body, both standing
and crouching. `BodyRig` has it: `hips` (the waist), `carry` (a pivot taken round the
hips) and `share` (part of the torso's turn); `BodyMotion.lean` puts them together.

`ModelPart` rotates as `rotationZYX(zRot, yRot, xRot)`: a point is pitched first, then yawed, then rolled. Every turn
back into angles must use that order.

**Who turns and who is only carried:**

| Part | Carry | Turn | Why |
| --- | --- | --- | --- |
| body | yes | yes | it's the torso |
| an arm doing its own thing (hanging, guarding, swung back) | yes | yes | it belongs to the torso |
| **an arm aiming along the look** | yes | **no** | its angles already point at the target; turning it would miss |
| **head** | yes | **no** (or a small share on purpose) | the eyes stay on the target |
| legs | no | no | they're below the waist: see below |

Afterwards, copy onto the skin's outer layer, as vanilla already did before our code ran: hat from head, jacket from
body, sleeves from arms, pants from legs. `BodyMotion.outer` does this after blending and bending. `PowerArmPoses`
still copies the sleeves and pants itself, for first-person and anything else that skips the rig. **Every way out of
it must do that:** Radiation's gestures returned early without it, so each one left the skin's sleeves hanging at the
sides like a second pair of arms, and Geokinesis's earth gestures left the outer trousers behind. Test with a skin that
has an outer layer: a plain one hides it.

### Never use `Quaternionf.getEulerAnglesZYX`

**In JOML 1.10.5, which Minecraft 1.21.1 ships, it returns a wrong pitch.** Its bytecode has `0.5 − x² + y²` where it
needs `0.5 − x² − y²`. It was wrong for 467,266 of 500,000 random rotations, and put a hand up to 20 pixels from where it
belonged. A plain pitch or a plain roll comes back right, which hides it. `Matrix3f.getEulerAnglesZYX` is correct (0 of 500,000 wrong,
tested up to 80° of yaw), but x and z can't be told apart at exactly ±90°, where an arm crossing the chest can land when
the shoulders turn. **Use `BodyRig.angles`,** which handles both: it stayed within 0.14 pixels over 2,000,000
rotations, including the poles. Near ±90° of yaw, pitch and roll turn the same way, so it gives all of it to pitch.

Blend rotations as quaternions (`slerp`), then turn them into angles once at the end. Blending the three angles
separately makes an arm swing the long way round whenever one of them passes ±180°.

## Feet on the ground

A player's legs are straight 12-pixel sticks with no knees (story actors and Sylar can fold theirs: `ActorMotion.knees`
and `entity/client/KneeLeg`, a thigh and shin cut from the skin's own leg, which a true one-knee kneel needed; players
keep vanilla's legs). A leg tilted away from straight down reaches less far, so **the hips
have to drop by exactly that much, or the feet float.** `BodyPose.stand` plants both feet and `BodyRig.drop` lowers the
hips by exactly what the longer leg needs, so to crouch deeper, set the feet wider. Five of the six older stances
checked still float; Earth's is lowered to match.

- **How far down a leg reaches:** `12 * (cos x · cos z + sin x · sin y · sin z)` pixels, which is `12 * cos x · cos z`
  when yaw is 0. Checked to 0.00001 px.
- **Lower the whole model by** `12 − that` for the leg that reaches **furthest**, so that foot touches the ground and
  neither sinks. In blocks, as `FightingStylePoseRenderer`'s `drop` uses (it's applied before the 0.9375 scale), that is
  `0.703 * (1 − cos x · cos z)`.

| Leg tilt from straight down | Foot rises (drop the hips by this) | Foot moves out |
| --- | --- | --- |
| 10° | 0.011 blocks | 0.12 blocks |
| 20° | 0.042 | 0.24 |
| 30° | 0.094 | 0.35 |
| 40° | 0.165 | 0.45 |
| 50° | 0.251 | 0.54 |
| 60° | 0.352 | 0.61 |

- **Moving the hips while a foot stays put:** aim the leg from its moved hip joint at the foot's spot. With
  `d = normalize(foot − hipJoint)` and yaw 0, `xRot = asin(d.z)` and `zRot = atan2(−d.x, d.y)`. This is exact, but the
  length is fixed: if the foot's spot isn't 12 pixels from the joint, the foot slides past or short of it. Pick spots a
  real leg can reach, or let the back foot's heel lift on purpose.
- **Deep kneels and slides** (`ELECTRO_SLAM`, the skids) also pitch the whole model about its middle, which moves the
  feet too. Judge those from photographs, not the formula alone.
- **While moving, all of this fades out by itself.** `BodyMotion` smooths `1 − limbSwingAmount` (0 in the air, in
  water, riding, gliding or asleep: `BodyRig.standing`) and `BodyPose.grounded` scales the hips, feet and lift by it.
  The fold, turn and tilt stay, so a runner still leans. Poses written straight into `PowerArmPoses` don't fade.
- **Crouching already folds the torso 28°** and moves the legs back, and a gesture's fold comes on top of that: a 48°
  fold put a crouching player's hand through the ground. `BodyPose.crouched` (which `Gestures.body(body, pose, age)`
  applies) halves a forward fold, the stance and the hips' movement, worked out on Quake's three ground moves so a fist
  that reaches the ground standing reaches it crouching and goes no deeper. Photograph big folds crouching too
  (`-Plook=crouch`).
- **The legs have no knees, so in a deep lunge keep the hips midway between the feet.** Moved toward either foot, they
  lift the other one off the ground (over 5 px for Quake's slam). Reach the ground with the fold and a longer stance.

## Blending and layering

Built in `client/Blend`, `client/BodyMotion` and `client/HandMotion`.

1. **Carry the difference, not the pose.** When the gesture changes, keep the difference between what was last drawn
   and the new target, then shrink it to nothing. The new target stays live, so a walk keeps walking and an aim keeps
   aiming. This covers a start, an end, an interrupted gesture and a held gesture giving way to a strike, because
   each starts from what is on screen. It also means nothing has to outlive the gesture: at its end, vanilla's
   pose is simply the next target.
2. **Into a gesture most of the way is covered at once** (the rest falls as `(1 − p)³`: 100 ms for a move, 150 for a held
   one), so a strike still lands on its tick. Back to vanilla it eases both ways over 300 ms.
3. **What counts as a change** is `ClientArmPoseState.key` (each showing of a gesture is different, but a held one sent
   again is the same) plus `PowerArmPoses.ambient`: bits for what else poses the body (carrying, flying, riding ice, an
   ice cast). **Keep `ambient` in step with `PowerArmPoses.apply`,** or that change will pop. Every state a pose
   reads counts, wherever it reads it: `FLIGHT_BRACE` swings both arms over 100° when a burst begins, even on the ground.
   **A carry poses the body itself,** so `Gestures.body(body, pose, age)` gives anyone carrying or held in somebody's
   arms no bend, on both sides. Ask that one, or `settled` where there is no blending, never `body(pose, age)`.
4. **Rotations blend as quaternions, the short way round.** A whole-model spin ends where it began, so
   `BodyMotion.whole` drops whole turns before blending; otherwise every spin would end by unwinding itself.
5. **State is per player, on the clock the gesture runs on** (real time for players, the mob clock for mobs), and never
   on the shared model. A body not drawn for 300 ms has nothing on screen to carry over, so it starts afresh.
6. **Only the model that draws the player changes their blending.** Afterimages, time ghosts, the Cyclone's copies and
   Optical Skin pose the same player with models of their own and strides of their own, often several times a frame. They
   are drawn from the player's blending but never change it, and nor does the player in an inventory. `BodyMotion.draws`
   tells them apart.
7. **In first person, hands rise from below** (120 ms), blend between gestures (90 ms) and drop away (150 ms), then
   vanilla's own hand or item rises (`itemUsed`). A swing or using an item ends the drop at once. A one-handed gesture
   leaves the other hand, and any hand holding an item, to vanilla.
8. **`ageTicks` is already smooth.** Adding the partial tick ran every first-person gesture twice as fast and jumped it
   back a tick twenty times a second. Vibe's art did the same.
9. **Follow values for secondary motion** (the head settling late, the arms dragging after a turn) aren't built. When
   they are: `follow += (target − follow) * (1 − exp(−rate * dt))`, where `dt` is the time since this player was last
   drawn. It is the same at any frame rate and can't overshoot. Use a spring only where overshoot is wanted, and cap `dt`.

## First-person hands

`FirstPersonArmGeometry` places each arm with a translate and three turns. The arm's cube runs along its own +Y from the
shoulder, 0.625 blocks to the fist, and pitch -90 points it along the view.

- **In the usual order (yaw, pitch, then roll), roll swings the whole arm sideways; it doesn't turn the hand.** The last
  `mulPose` acts first, about the arm's own Z axis, and at pitch -90 that is a second yaw. Quake's palms used
  `roll = -side * 70` for "palm out", and the arms pointed 62° out to the side, lying across the view: the user called
  them crooked. **Aim an arm with pitch and yaw alone.** To spin a hand about its own length, make a turn about Y the
  last `mulPose`. (`vibe`, `time` and `density` put roll between yaw and pitch instead, a turn about the view's axis,
  which is a true roll only while the arm points along the view.) About thirty other poses in `skills` still
  use a big roll (Electrokinesis, Matter Assembly, Mimicry, Regeneration, Shapeshifting, Sonic, Superspeed,
  Telepathy): check each as its power is reworked.
- **Check where the fist lands before photographing.** Project the shoulder and the fist (0.625 blocks along the arm)
  onto the screen: the hand view is 70° high whatever the player's FOV, so a point is in view while
  `|y| < 0.7 |z|` and `|x| < 0.96 |z|` (1100 by 800). Quake's first slams aimed past the bottom edge and never showed.
- **Punches and blasts drive straight out, about 10° inward** toward the crosshair, with the fist just below and beside
  it (firebending's jab, the bar, crosses to about 20°). The other hand braces low at the edge, pointing the same way,
  not up and outward.

## What follows the body

| Thing | Follows a bent body? |
| --- | --- |
| Vanilla and modded armor, our suits | Yes: `copyPropertiesTo` copies each part's position and angles |
| Items and guns in hand | Yes: they hang from the arm |
| Helmets worn as items, glasses | Yes: they follow the head |
| Cape, elytra | Yes: they hang from the root, so `CapeLayerMixin` and `ElytraLayerMixin` move them by the model's `Lean` |
| **Anything else drawn at the root** (a parrot on the shoulder, another mod's backpack) | **No,** and not checked. `LeaningModel.Lean.apply` is the fix |
| Afterimages and time ghosts (`SpeedAfterimages`, `TimeGhosts`, `ElectricalAfterimages`) | The first two save each part's position and angles after `setupAnim`, so they do. `ElectricalAfterimages` has an upright stance of its own, so it doesn't |
| Veins, glow, embers and the Supercharge field | By their code, yes: they draw or copy each part (not photographed on a bent body) |
| Morphs, severed limbs, the veil and hologram stand-ins | Not checked: photograph them when a gesture first bends |
| Where effects start | Yes, if they start at `BodyAnchors`. See below |

## Effects must still leave the hand

**`motion/BodyAnchors` is the only place that says where the shoulders are.** It replaced 21 copies of one formula, all
of which assumed the torso was upright. Each geometry class keeps its own reach and direction:
`BodyAnchors.mainShoulder(player, partial, true).add(look.scale(.66))`. **Never write the formula again.** A bend moves
the shoulder a long way:

| Forward lean | The shoulder moves forward |
| --- | --- |
| 15° | 0.15 blocks |
| 30° | 0.29 |
| 45° | 0.41 |
| 60° | 0.51 |

- **The server** works the bend out from the gesture and its age (`ArmPosePayload.gesture`). It can't see blending and
  doesn't need to. **The client** uses what it last drew, blending included, so an effect held on the hand doesn't
  drift. A body nobody is drawing, such as your own in first person, is worked out as the server does.
- **It moves the shoulder, not the arm.** The hand is still "shoulder plus a reach along the look", so it's right only
  for an arm aimed along the look. An effect on an arm doing anything else (a fist driven into the ground, say) needs its
  own anchor, built on the shoulder.
- **Known and not fixed: the heights are a little off, and always were.** 1.375, 1.17 and 0.3125 leave out the player's
  15/16 scale, and the crouching one also leaves out the eighth of a block vanilla lowers a crouching player. So on an
  upright body the anchor is **0.087 blocks from the drawn joint standing and 0.193 crouching**, mostly too high
  (`-Pset=rig` measures it). It's now one change in `BodyAnchors`, but it would move where every power's effects start,
  so ask the user first and photograph the powers afterwards.
- First-person effects start in camera space and don't change.
- **Send the gesture before the effect** on the server (`ArmPosePayload.show`, then `AbilityEffects.send`), so the
  anchor reads the new gesture's bend and not the last one's. Quake's Shockwave, palms and beam had it the other way.
- **An effect drawn once at fixed points is left behind** when the body bends under it. Quake's fracture cracks were;
  `client/effects/QuakeFractures` redraws them every tick along `BodyMotion.arm`, with the same seed so they keep
  their shape. Copy it for anything that should stay on a limb.
- **An effect that leaves the face** (a voice, a breath, a gaze) adds `BodyAnchors.neck` to where it would start on an
  upright body (`SonicGeometry.mouth`). The neck is carried round the hips like the shoulders; the head's own nod is
  left out, as the hand's reach is.
- **Hand guesses from the eyes are still there,** and fit only an upright body: `CryoCombatSkills`, `Nullifier`,
  `ForceFieldService` and `TelekinesisService.hand` (`MobMoves.hand` is for mobs, which don't bend). Move each onto
  `BodyAnchors` when its power's gestures first bend.

## Other mods

- `PlayerModelMixin` is an `@Inject` at the end of `setupAnim`. Keep it one (never `@Redirect` or `@Overwrite`,
  [servers.md](../../../../docs/agents/servers.md)). Another mod's injection can still run after ours and win.
- **Essential** poses the player for emotes, and **Entity Model Features** packs (such as the Fresh Animations Player
  Extension) replace the player model's animation. Neither has been tested with our poses. Check with
  `tools/client-mods-check.init.gradle` and jars the user supplies. If both want a part, a power the player is using now
  should win, then give the part back with a fade. Never crash or leave a part stuck.
- Don't require an animation library ([studied.md](studied.md) says why).

## Building the rig

Steps 1 to 4 were finished on November 28, 2026. No gesture's shape changed.

1. **Done: the motion preview** (`tools/motion-preview.init.gradle`, `uitest/MotionPreview`). See
   [previews.md](../../../../docs/agents/previews.md), "Body motion as strips".
2. **Done: blending,** in third and first person.
3. **Done: the waist, head, hips and feet,** tried with strong test shapes (`-Pset=rig`) on armor, a cape, an elytra,
   left-handed, slim, crouching and running players. The anchors followed the drawn shoulders within 0.0001 blocks, and
   the planted foot stayed on the ground. (Crouching, it's 0.2 px under, as vanilla's own is.)
4. **Done: one place for the shoulders.** `MotionGameTests` compares it with the old formula for both hands, standing
   and crouching, and checks where a fold, turn, tilt and hip shift take it. Hands that aren't aimed along the look, feet
   and the chest don't have shared anchors yet: add each one when a gesture first needs it.
5. **Done: Quake, the pilot** (the user said yes on November 28, 2026). `quake/QuakeMotion` holds her bodies as
   `motion/Beats` (a shape at each age and an ease between them), and `PowerArmPoses` and `FirstPersonArmGeometry` read
   the same beat constants, so the arms and the body land on the same tick. What it taught:
   - **Find the server's tick for every hit first.** Most of hers act on the key press, Seismic Lance
     `LANCE_DELAY` ticks later and the Fault Line stomp on tick 3. Only the delayed one has a wind-up.
   - **Check what else shows the gesture.** Telekinesis's Crush borrowed `QUAKE_CLENCH` and would have bent with it,
     so it got its own (`KINETIC_CLENCH`, in `KineticPoses`). Counterbeat showed `QUAKE_FEEL` (a hand on the ground)
     where its text says a palm to the chest: it shows `QUAKE_TOUCH` now. The plunge's landing showed nothing: the
     fists now hammer it (`QUAKE_AFTERSHOCK`).
   - **Photograph the strike every quarter tick** (`-Pages=`) to see whether the fist can be seen on its way. A slam
     that went straight to `DRIVE` from the first frame read as a jump cut; holding the raised shape for half a tick
     first fixed it.
   - **An arm raised to point forward doesn't open by rolling it** (`zRot`): pointing along the roll's axis, it only
     spins about its own length. Swing it out with `yRot` (the shell's flung-open arms never spread until they did).
   - **Frame deep lunges wider:** the first strips cut off her head.
6. **Then the rest, in the user's order.** [power-movement.md](power-movement.md) has a plan for each power.
   `FightingStylePoseRenderer`'s small leans and drops can move onto the rig as each style is reworked. Keep its spins
   and flips there. The four pose classes each still have their own `smooth` and `set`: share them as you go.

**Not tested yet:** Essential's emotes or an Entity Model Features pack alongside our poses, and two real players
watching each other bend.
