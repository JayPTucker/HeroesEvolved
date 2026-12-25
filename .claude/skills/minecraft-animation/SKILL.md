---
name: minecraft-animation
description: Design and build expressive body motion for the Heroes Evolved mod - the gestures, casts, strikes, stances, dodges, held poses, landings and idles players make with their powers, using the whole body (hips, torso, head, arms and legs) in third person and matching hands in first person. Use this whenever the task touches ArmPose, PowerArmPoses, FirstPersonArmGeometry, FightingStylePoseRenderer, a pose, gesture, stance, wind-up, body language, emote or how a player moves while using a power, when a move looks stiff, robotic, weightless or "just arms", when adding a new ability or fighting move that needs a pose, or when the user mentions Essential emotes, Fresh Animations, or making an ability look cooler or more expressive, even if they only say "make it look better" about a move. It is only for abilities and other mod content, never for vanilla's own walking, idling, mining or swinging.
---

# Body motion for Heroes Evolved

A power should be readable from the player's body alone, with every effect switched off. **The bar is 2.0's powers:** Aurora,
Sunborn, Redshift, Worldwalking, Heavyweight, Shade, Overgrowth, Entropy, Duplication and Mirage, each with its own way of standing,
going and striking, and the people in Volume Two's scenes. The user calls their animations great (December 24, 2026). Nothing made
for 1.6.2 or earlier is a model any more: not its gestures, not its fighting styles, not its numbers.

This skill is the body. The light, matter and shapes round it are
[docs/animation-guide.md](../../../docs/animation-guide.md), and the two are designed together: the effect starts when
the body arrives.

**Only abilities and mod content move differently.** The user said so on November 28, 2026. Vanilla's own motion
(walking, running, idling, mining, swinging, eating, bows, shields) stays exactly as it is, and we add no emotes.
(The one exception they asked for: attacks with Hiro's sword. Mining with it is still vanilla's.) With no gesture and
nothing of ours moving the player (flight, carrying, riding ice), the body must match vanilla's once the last move has
eased away (0.3 seconds). `MotionPreview` checks that and prints `MOTION FAIL vanilla` if it ever stops being true.

Read before you start:

- [references/power-movement.md](references/power-movement.md): the rule each power moves by, and what must look different
  between two of them.
- [references/shapes.md](references/shapes.md): proven numbers for every kind of move. Start every shape there.
- [references/rig.md](references/rig.md) before writing any pose code. It has how the vanilla model really works, the
  tested maths for bending at the waist, and the traps (one library call is wrong, some angles leak between players).
- [references/studied.md](references/studied.md): what was learned about motion itself, and from whom.
- The power's own notes in `docs/agents/powers/`, and [fighting-styles.md](../../../docs/agents/fighting-styles.md) for
  anything that fights.
- [docs/agents/previews.md](../../../docs/agents/previews.md) before photographing.

## How a power gets its body

A 2.0 power has one class that says how its body moves and one that places its arms, both on the same clock as its effects.
Copy that split. Nothing about a power's motion belongs in the shared classes but one line each.

| File | What it holds | Copy |
| --- | --- | --- |
| `<power>/<Power>Geometry` | every reach, place and tick, read by the server and the art | `heavyweight/HeavyweightGeometry` |
| `<power>/<Power>Motion` | a class comment that says who this person is and names three to five **families** of moves; the public beats, tied to the geometry's; one `Beats` a gesture; `body(pose, age)` | `sunborn/SunbornMotion` (plain), `heavyweight/HeavyweightMotion` (mixed by the weight held) |
| `client/<Power>Poses` | `owns(pose)`, `third(…)` and `first(…)`: the arms others see and the hands in your own view, on the same beats | `client/ShadePoses` (a case a gesture), `client/HeavyweightPoses` (a **score** a gesture: two lists of keys) |
| `motion/Gestures` | one `case` in `body`, and the held ones in `HELD` | |
| `client/PowerArmPoses`, `client/FirstPersonArmGeometry` | two lines each: `if (<Power>Poses.owns(pose)) …` | |

Then, in this order:

1. **Say who it is.** One sentence, in ordinary words, that a dancer could act: *somebody who has carried things all their
   life*; *a skater who has already gone past*. Name what leads (the hips, the hand near the ground, the weight coming over
   the arm) and what the body **never** does (Entropy never pulls; Redshift's arms are never behind the back). Put it in
   [power-movement.md](references/power-movement.md) as a proposal, with moving sketches of three or four moves
   ([tools/effect-sketches/README.md](../../../tools/effect-sketches/README.md)), and let the user see it before any Java.
2. **List every gesture it shows:** every key in every way of pressing it (standing, running, in the air, sneaking, held,
   after a dodge), its fighting style's strikes and dodges, its counter, its hidden techniques, its Ultimates, what it looks
   like when it has nothing left, and its awakening. Each is its own gesture: **a kick borrowed from another power made two
   of them look the same.**
3. **Get the server's tick for each.** Almost everything acts on the key press (tick 0). Those that land later take their
   constant from the geometry class.
4. **Group them into the families,** and take every shape from [shapes.md](references/shapes.md): find the row for the kind of move, copy
   its numbers, then change only what the power's sentence asks for.
5. **Write the two classes and the lines that call them.** New gestures go at the **end** of `ArmPose` with a one-line doc
   comment each; bump the protocol string in `network/ModPayloads` once. The awakening's `Spec` reads
   `<Power>Motion.AWAKENED`. On the server, show the gesture before sending its effect.
   `./gradlew compileJava -q`, then `py -3 tools/pose-audit.py --check`.
6. **Check with numbers before photographing:** `sh tools/motion-lint.sh <power>` (about 2 minutes: the game steps every
   gesture at every quarter tick and `tools/motion-lint.py` checks the hands). It flags a hand up behind the back
   (`behind`), a hand through the floor (`ground`), hands crossed in front of the face (`face`), a first-person arm that sits
   as a sliver at the edge (`sliver`), and arms covering over 55% of the view (`fills`). Fix every CHECK. One that is meant
   goes in `tools/motion-lint-expected.txt` with its reason, after you have looked at its strip. It runs again on the saved
   numbers in a second (`py -3 tools/motion-lint.py --power <power>`).
7. **Photograph every gesture as a strip and look at all of it** ("Checking it" below):
   `sh tools/motion-strips.sh <label> <PREFIX>_`, then the long ones (the awakening, held moves) with their own ages:
   `… -- -Pticks=<last> -Pages=-1,…`, **every age rounded to a quarter tick**, because the preview steps in quarters and waits
   for an exact match. `MOTION_ONLY=standing … -- -Plook=crouch` for moves that reach the ground. Fix, reshoot only what
   changed, look again.
8. **Photograph it in the power's own preview** with its effects on (`tools/new-powers-preview.init.gradle`), standing,
   running and in the air, in third and first person.
9. **Test:** `py -3 tools/test.py motion <package>`, then `py -3 tools/checks.py`.
10. **Show the user,** and put what read wrong and why into the power's agent notes ("How their body moves").

**Reworking an old power is the same work, not a repair.** Start from a new sentence and new shapes; keep only its gesture
names where a key still does the same thing, so loadouts and calls still match. Photograph it before
(`tools/motion-befores.sh LABEL:POWER`) so the user can see both side by side (`tools/motion-page.py`), and delete what no
gesture uses afterwards. `py -3 tools/pose-audit.py --powers <power>` lists what it still shows from the shared poses, and
`--done <power>` says when nothing is left. A shell script here calls `py`; in a cloud container run its Gradle and
`python3` commands yourself.

`py -3 tools/pose-audit.py` counts what is on the rig: every gesture but the plain `TWO_HANDS`, and it must stay so.

## Who poses what

Extend the system that owns the body. Never add a second one.

| Body | Posed by | Notes |
| --- | --- | --- |
| A gesture's arms (and some legs) | `ability/ArmPose`, drawn by the power's own `client/<Power>Poses`, which `client/PowerArmPoses` hands it to, sent by `ArmPosePayload.show` | `ClientArmPoseState.ageTicks` is its age, and **already runs smoothly: never add the partial tick** |
| **A gesture's waist, hips, head and feet** | `motion/Gestures.body(pose, age)`, a `BodyPose`, read by both sides | `client/BodyMotion` draws it and `motion/BodyAnchors` moves the hands' effects with it |
| Blending between gestures | `client/BodyMotion` (third person) and `client/HandMotion` (first person) | Nothing to add for a new gesture. Anything new that poses the body without one needs a bit in `PowerArmPoses.ambient` |
| First-person hands | the same `*Poses`, from `client/FirstHand`'s spots; `FirstPersonArmGeometry` hands them over | Only moves and turns (no scale or mirror): `HandMotion` splits each into a position and a rotation. Aim with pitch and yaw: a roll there swings the whole arm sideways ([rig.md](references/rig.md), "First-person hands") |
| The whole model turning (spins, flips, leans, skids) | `render/FightingStylePoseRenderer` | One rigid turn about the hip, blended by `BodyMotion.whole`. Keep it for spins and flips; lean with the rig |
| Hiro's sword: its cuts, draw and sheathe | `sword/KatanaMotion` (body, both arms, wrist, first-person path, all from one shape per age), drawn by `client/KatanaClient` and `client/SwordBackLayer` | The one weapon with swings of its own (the user asked, December 2026); every other item keeps vanilla's. The pattern to copy when a held item must turn in the hand: [formula.md](../../../docs/agents/formula.md) |
| Flight, Glacier Ride, Field Surf, carrying, the fall into the new world | `FlightPoseRenderer`, `CryoRidePoseRenderer`, `SurfPoseRenderer`, `EntityCarryPoseRenderer`, `FreefallPoseRenderer` | Driven by state, not by gestures. The freefall: [new-world.md](../../../docs/agents/new-world.md), "How the body falls" |
| Story actors | `StoryActorEntity.Pose`, moved by `story/actor/ActorMotion` (whole-body frames, blended, waist bent with `BodyMotion.bend`, knees folded with `knees`) and drawn by `StoryActorRenderer` (a folded leg is drawn as thigh and shin) | [story-and-scenes.md](../../../docs/agents/story-and-scenes.md), "Guynorman's family" |
| Sylar, Company agents, illagers | `SylarRenderer`, `CompanyAgentRenderer`, `IllagerCastPoseMixin` | the bosses skill |
| Boss bodies | their own models (`RiftWitherModel`, `DragonPose`) | [fight-design.md](../minecraft-bosses/references/fight-design.md), section 3: tells are for the **enemy** to be read; these rules are for the player's own moves |

## The rules of motion

1. **The body leads, the arm arrives last.** Every strong move starts in the hips, goes through the torso, and ends in
   the hand. The arm drags a beat behind, then snaps through. If the arm could be removed and the move still reads,
   it's right. An arm rising by itself is a puppet.
2. **Three shapes, as different as possible.** Wind-up, strike and hold must be three different silhouettes: small then
   wide, low then tall, turned away then thrown open. Contrast is what makes a move look powerful. A strike that
   starts near its wind-up has nothing to release.
3. **Slow, snap, hold.** Spend the time on the wind-up and the hold, and almost none on the strike: 1.5 ticks
   for a shot, 3 for something heavy, 4 for the greatest. An even ease into one pose, then nothing, is the look of a move
   nobody designed.
4. **Feet are planted, and weight moves between them.** Lower the hips to match the stance, push off the back foot, and
   step or lunge into a strike. A body that leans without moving its feet looks like it is falling over.
   **A runner leans from the feet, tall, and never bends at the waist:** vanilla draws a sneak as a torso folded about 29
   degrees over straight legs, so a run folded more than about 15 looks like somebody holding Shift (Jay saw it in Redshift's
   cutscenes, December 23, 2026). Tip the whole body instead, 10 to 15 degrees.
5. **The eyes stay on the target.** The torso turns and folds under a head that keeps looking at the aim. In a big move,
   the head can dip with the wind-up and whip back up on the strike. It settles a beat after the body stops.
6. **Break the mirror.** Both arms doing the same thing, reflected, is a statue. Give each side its own job and
   timing: one leads and one braces, one high and one low, one a tick behind. Keep symmetry for true two-handed
   pushes, and still turn the shoulders.
   Hands on something **drawn at a place of its own** (a blade held in a foe, a rail, a lever) are never set by angles:
   the torso's bend carries the shoulders and one fist closes on air (the user saw it in Sylar's last cut, December
   2026). Give the drawing and the hands one shared place and let `BodyMotion.hold` (`motion/Grip`) close both fists on
   it every frame after the bend; keep the pose's own angles near the result, so nothing jumps when it lets go. Leave
   a guard or an end of the thing showing past the fists, or it doesn't read as held.
7. **A held pose is alive.** Breathing, a slow shift of weight, the strain travelling from feet to hands. Trembling is
   seasoning for something truly fought against, never the whole performance.
8. **Nothing pops.** Every gesture blends in from wherever the body was (about 2 ticks for an instant move, 3 to 4 for
   a calm one) and out again (5 to 8). A new gesture takes over from the current pose, not from standing still.
9. **Overshoot, then settle.** A strike goes about a tenth past its pose and comes back within 2 to 3 ticks. Heavier
   moves overshoot less and settle slower.
10. **The effect leaves when the body arrives.** The light leaves the palm as the palm gets there, the ground gives as
    the foot lands. The gesture and the effect read their beats from the same numbers ([AGENTS.md](../../../AGENTS.md),
    "The server and the drawing share their numbers").
11. **Never slow the game down to fit the animation.** An instant move happens on its key press. Put its drama in the
    snap, overshoot, hold and follow-through. If a move needs a wind-up, that is a gameplay and balance change: ask
    the user first, and telegraph it.
12. **Moving players keep their feet.** While the player runs, jumps, swims, rides or flies, the legs belong to
    movement. Fade the gesture's leg pose by how fast they are moving, and play the rest from the waist up.
13. **It belongs to this power.** Two powers casting forward must not look alike
    ([power-movement.md](references/power-movement.md)). Never borrow another power's kick, jab or cast.
14. **What they hold or make changes how they stand.** Weight tips a body away from its load and puts all the work in the
    feet; a blade is drawn from the hip; something fought against pushes them back and they come up under it again
    (`RebornMotion.SHIELD`). Poses that depend on how much is held are mixed by the amount, never swapped.
15. **A cost shows in the body.** Somebody nearly spent stiffens, sags, goes down on a knee, and does the next move worse.

### How big, how long

Starting numbers to tune by eye. Ticks are 1/20 of a second.

| Kind of move | Wind-up | Strike | Hold | Return | Torso turn or lean | Hips |
| --- | --- | --- | --- | --- | --- | --- |
| Instant cast | none: open on the strike itself | 1 to 1.5 | recoil by 3 to 5 | settled by 8 to 13 | turn 20 to 35°, knocked back 10 to 20° | a step in, 1 to 2 px, and back |
| Cast the server delays by D | D − 2, fully coiled the other way | 2, landing on D | 3 to 6, carried on past it | 6 to 10 | from −25 to −45° through to 30 to 45° | drop, then drive 2 to 3 px |
| Charge, then release | settle in 6 to 10, then keep sinking as it builds | 2 to 3 | 6 to 10 | 8 to 12 | 20 to 35° | lowest at full charge |
| Held stream | 4 to 6 | none | alive for as long as it lasts | 5 to 8 | turn 25 to 35°, lean 8 to 20° | braced, weight forward |
| Signature, Ultimate, finisher | 15 to 30, with two different shapes | 3 to 4 | 10 or more | 10 to 15 | 35 to 60° | full drop, lunge or leap |
| Dodge | none | 2 to 3 | 0 to 3 | back by 8 to 12 | 30 to 65°, over or round | out of the way first |
| Landing, hit taken | none | 1 to 2 | 2 to 5 | 7 to 10 | fold 45 to 65° for a landing | absorbs it |

Quiet powers use the small end. Their drama is stillness broken by one precise move, not a smaller version of a punch.

## How to build one

For one new gesture in a power that already has its classes. A whole power is "How a power gets its body" above. Either
way, take the shape from [shapes.md](references/shapes.md) first.

1. **See what it does today.** Find its gesture (`tools/pose-audit.py <PREFIX>`), every place that shows it, and its
   timing on the server. **Check `effects/ArmPoseActions` doesn't list the action:** that table is applied after the
   move and replaces its gesture, which once hid three new ones for a day.
2. **Write the beat sheet** (below) before any code. Check its three silhouettes differ.
3. **Act it out in words, body part by body part, in order.** If the list starts with an arm, start again.
4. **Pose the extremes first:** wind-up, strike and hold as still poses. Photograph those three before adding timing.
5. **Add the timing:** breakdowns, overshoot, and the delay between parts. The waist, hips, head and feet go in
   the power's `<Power>Motion` (`BodyPose.torso(fold, turn, tilt).hips(...).stand(...).head(...).aim(...)`, with `to` between
   shapes) and the arms in its `<Power>Poses`. Give `aim` 1 to an arm that points along the look, or the torso
   turns it off its target. Blending in and out is already done: don't ease a gesture in from standing, or it is
   eased twice. Try shapes without touching the game through `Gestures.trial`.
6. **Match first person.** Its own gesture with the same beats, hands in view and clear of the crosshair
   ([animation-guide.md](../../../docs/animation-guide.md), section 6), from the spots in shapes.md and never lying
   across the view (rig.md, "First-person hands"). The camera never turns or bobs for a gesture.
7. **Line up the effect, sound and server hit** with the strike tick.
8. **Photograph, fix, photograph again,** then show the user (below).
9. **Update** the power's doc and agent notes, and the lessons in
   [studied.md](references/studied.md) if you learned something about motion itself.

### Beat sheet

```text
Move:      Throw (Heavyweight), what was on the shoulder put through somebody     Gesture: HEAVY_THROW
Feels:     the load goes, and nearly takes them with it            Server: leaves the hand at tick 3 (THROWS)
Tick   Hips                 Torso                     Head              Arms                        Legs
0-1    back 1 px            turned away 34 to 42°     on the target     load up behind the ear      weight on the rear foot
3      forward 2 px         folded 24°, turned in 34° on the target     straight through            long step, main foot ahead
3-6    2.2 px               on to 34° and 48°         dips after it     swings across the body      still going
6-16   comes back           unfolds slowly            comes up          hang loose off the sides    steps under itself
Shapes:    tall, wound and loaded -> long and through -> folded over nothing
Effect:    the slab leaves the palm at tick 3; chalk off the front foot as it lands
First person: the hand goes past the top corner, drives through the middle at 3, falls across to the low edge by 7
While moving: no step or drop; the turn, fold and arm play from the waist up
```

(`HeavyweightMotion.THROW` and its score in `HeavyweightPoses`.)

## Checking it

Motion can't be judged from one frame, and an agent can't watch video. Photograph **a strip**: the same move at set
ticks (every tick through the strike, every two or three elsewhere), one row from the side and one from three-quarters
in front, on one sheet:

```
./gradlew runClient --init-script tools/motion-preview.init.gradle -Pgestures=HEAVY_THROW,HEAVY_LAND -Plabel=before
```

Shoot "before" first, then "after" with the same gestures, and compare. `-Pset=rig` bends every kind of body and gear
with strong test shapes and `-Pset=first` shows first-person hands. Every run also measures how far the hands and feet
jump. **Judge a blend by the biggest move on any frame, never by the frame where the gesture changes:** a blend starts
with all of the difference, so that frame always measures 0, however fast the next one moves. The options and lessons
are in [previews.md](../../../docs/agents/previews.md), "Body motion as strips".

- [ ] **Silhouette:** with effects off, and the body filled in black in your mind, the wind-up, strike and hold are
      three clearly different shapes, and you can tell which power it is.
- [ ] **Weight:** the hips move first, the feet touch the ground in every frame (neither hovering nor sunk), and the
      centre of the body is over or between the feet unless it's lunging, leaping or falling.
- [ ] **Order:** hips, torso, then arm, and the head settles last. No frame has every part arriving at once.
- [ ] **Timing:** count ticks on the strip. The strike is the shortest part and the hold can be seen.
- [ ] **No pops:** the first two and last two frames match what came before and after. So do a gesture interrupted
      halfway, two in a row, and a held gesture at the moment the server sends it again.
- [ ] **No breaks:** no gap at the waist, shoulder or neck, and no arm through the head or chest, at the extremes.
- [ ] **The effect starts at the hand or foot it seems to,** in third and first person.
- [ ] **Standing, running, sneaking, jumping, swimming, riding and flying,** holding nothing, a sword and a TaCZ gun.
- [ ] **Left-handed, slim arms, full armor, a cape and an elytra** (all in `-Pset=rig`).
- [ ] **Vanilla's own motion is untouched:** the preview prints `MOTION ok vanilla`.
- [ ] **What borrows the body:** afterimages, copies and ghosts, morphs, severed limbs, suits, Regrowth's veins and the
      Supercharge field.
- [ ] **Another player sees it too,** not only the caster (the hosted-world check, [servers.md](../../../docs/agents/servers.md)).
      A pose that reads speed or heading takes it from `FlightVisualGeometry.travel`, never another player's
      `getDeltaMovement()`, which is stale on your client ([powers/flight.md](../../../docs/agents/powers/flight.md)).
- [ ] `py -3 tools/pose-audit.py --check` passes; `ArmPose` changes bumped the protocol in `ModPayloads`; the focused
      tests and the full suite pass.
- [ ] **Beside the power's other gestures and its nearest neighbour's,** it is plainly this power and nobody else's.
- [ ] **The user has seen the strips.** They judge the look.

## Originality

Learn from emotes and packs; never recreate one. Take the principles (timing, weight, contrast, blending) and design
our own shapes for our powers. Don't copy a specific Essential emote, dance or signature move from another game or
show. **Don't open Essential's source to write ours, and never copy or port it:** its licence lets people read it but not
use it or build on it (reading it to fix a crash beside our mod is a separate matter,
[servers.md](../../../docs/agents/servers.md)). Fresh Animations' models and animation files are the creator's too.
Don't put them, or values copied from them, in the mod.
