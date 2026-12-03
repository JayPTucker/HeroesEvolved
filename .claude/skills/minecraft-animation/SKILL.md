---
name: minecraft-animation
description: Design and build expressive body motion for the Heroes Evolved mod - the gestures, casts, strikes, stances, dodges, held poses, landings and idles players make with their powers, using the whole body (hips, torso, head, arms and legs) in third person and matching hands in first person. Use this whenever the task touches ArmPose, PowerArmPoses, FirstPersonArmGeometry, FightingStylePoseRenderer, a pose, gesture, stance, wind-up, body language, emote or how a player moves while using a power, when a move looks stiff, robotic, weightless or "just arms", when adding a new ability or fighting move that needs a pose, or when the user mentions Essential emotes, Fresh Animations, or making an ability look cooler or more expressive, even if they only say "make it look better" about a move. It is only for abilities and other mod content, never for vanilla's own walking, idling, mining or swinging.
---

# Body motion for Heroes Evolved

A power should be readable from the player's body alone, with every effect switched off. The bar is what the user
pointed at in November 2026: **Essential's elemental emotes** (one clear performance with a wind-up, a snap and a held
pose) and **Fresh Animations** (a body that always carries its own weight). How they move, measured frame by frame, is in
[references/studied.md](references/studied.md). Our own best is firebending.

This skill is the body. The light, fire and shapes round it are
[docs/animation-guide.md](../../../docs/animation-guide.md), and the two are designed together: the effect starts when
the body arrives.

**Only abilities and mod content move differently.** The user said so on November 28, 2026. Vanilla's own motion
(walking, running, idling, mining, swinging, eating, bows, shields) stays exactly as it is, and we add no emotes. Fresh
Animations shows how good motion should feel; it is not a request to restyle everyday movement. With no gesture and
nothing of ours moving the player (flight, carrying, riding ice), the body must match vanilla's once the last move has
eased away (0.3 seconds). `MotionPreview` checks that and prints `MOTION FAIL vanilla` if it ever stops being true.

Read before you start:

- [references/rig.md](references/rig.md) before writing any pose code. It has how the vanilla model really works, the
  tested maths for bending at the waist, and the traps (one library call is wrong, some angles leak between players).
- [references/power-movement.md](references/power-movement.md) for how each power should move.
- The power's own notes in `docs/agents/powers/`, and [fighting-styles.md](../../../docs/agents/fighting-styles.md) for
  anything that fights.
- [docs/agents/previews.md](../../../docs/agents/previews.md) before photographing.

## The fast path for reworking a power (read this first)

Quake, the pilot, cost about three times what the next power should, mostly in re-deriving things now written down.
Sonic, the second, took the same steps at about half the cost. Follow this order and read nothing else unless a step
sends you there. Every tool below exists; don't write throwaway scripts for these jobs.

1. **Start the "before" strips first, in the background, before reading code:**
   `sh tools/motion-strips.sh <power>-before PREFIX [PREFIX...]` shoots every gesture with those prefixes standing and
   in first person (about 5 minutes). Read while it runs. Don't edit `PowerArmPoses` or `FirstPersonArmGeometry` until
   its first-person pass has compiled (its log shows `compileJava` a second time).
2. **Find everything in one go.** `py -3 tools/pose-audit.py PREFIX` lists the gestures;
   `grep -rn "ArmPose.PREFIX_" src/main/java --include=*.java | grep -v "client/\|motion/"` lists every place that shows
   one, with its duration. In that list look for: **other powers borrowing a gesture** (Crush borrowed Quake's clench,
   Pyro's Hearth finisher borrows Flight's clap: reuse the body if it suits both, or give the borrower its own),
   `effects/ArmPoseActions` (replaces a gesture after the move), **effects that start at the body**
   (`grep -n "Geometry\.\(hand\|palm\|mouth\)"` in the power's package: each must use `BodyAnchors`) and **the
   renderer that already turns the body** (`FightingStylePoseRenderer` for skids and styles, `FlightPoseRenderer` in
   flight): leave what it does well and bend inside it.
3. **Get the server's tick for each hit** from those call sites. Almost every move acts on the press, so nothing winds
   up; check each old arm pose for a raise *before* the hit (Shatter Note snapped three ticks late, Lightning Throw two).
4. **Group the gestures into a few families** (Sonic's: the loud voice, the quiet head, the hand, the whole body) from
   the power's row in [power-movement.md](references/power-movement.md), one base shape each. Reuse another power's
   shape only when that row says it moves the same way; copy timings (`Beats`), not silhouettes.
5. **Copy `sonic/SonicMotion`** (the smallest complete example; `quake/QuakeMotion` is the biggest). One
   `<Power>Motion` class: beat constants tied to the server's own timing constants, one `Beats` per gesture, a
   `body(pose, age)` switch, waves from `Beats.wave` and `Beats.settled`; list the gestures in `Gestures.body`. In
   `PowerArmPoses` and `FirstPersonArmGeometry` replace each `smooth(age / n)` with `move(age, from, to, ease)` on
   those constants; an instant move starts its arm move before 0 (`move(age, -.8F, ARRIVED, SNAP)`) so it is mostly
   there on the press. Airborne gestures (flight, vaults, dives) get torso and head only: the legs are the fall's.
6. **Check with arithmetic before any photo:** legs have no knees (hips stay midway in a lunge); crouching halves the
   fold, stance and hips; **an arm raised to the front spreads with `yRot`, never `zRot`** (Quake's shell and Sonic's
   Crescendo both "spread" with z and never opened); and every first-person pose, old and new, goes through
   `py -3 tools/first-person-aim.py --file poses.txt` (fist in view, within about 20° of straight ahead, no roll;
   a clap's fists must end nearer the middle than they start). That one file caught every crooked hand in Sonic.
7. **On the server, show the gesture before sending its effect,** and redraw any effect that sits on a limb every
   tick (`QuakeFractures`).
8. **Photograph after:** `sh tools/motion-strips.sh <power>-after PREFIX...`, plus
   `... <power>-long PREFIX_HELD -- -Pticks=60 -Pages=-1,2,5,8,12,16,20,30,45,59.75,63` for charged or held moves and
   `-- -Plook=crouch` for moves that reach the ground. Read 4 to 6 frames of each strip up close with
   `java tools/strip-frames.java STRIP OUT 11 2 4 6`; open whole strips only to compare old and new.
   `-Ptrace=GESTURE` prints frame-by-frame jumps if the report flags one.
9. **Test once focused, once in full:** `-PtestPackages=motion,<package>` with
   `tools/structure-gametest.init.gradle`, then the whole suite; chain them with the last photographs in one
   background script. A focused run that fails to compile with "cannot find symbol ...GameTests" means the package's
   tests borrow another package's helpers (`speed` borrows `radiation`'s): add that package too. A power that is drawn
   only in the air also needs its own live preview (Flight: `tools/flight-preview.init.gradle`), because the strips
   stand on the ground.
10. **Show the user old and new on one page:** write a small spec and run `py -3 tools/motion-page.py SPEC.json OUT`,
    then publish `OUT/index.html` with the `files` map from `OUT/files.json`. Update "Where it stands", the power's
    agent notes and player doc, and this list if a step cost more than it should have.

## Where it stands (update this when it changes)

`py -3 tools/pose-audit.py` prints today's numbers; `py -3 tools/pose-audit.py QUAKE_` lists one group. **The shared rig
was built on November 28, 2026, and Quake, the pilot, was reworked on it the same week:** all 21 of her gestures bend
the body (`quake/QuakeMotion`, the example to copy). **Sonic Resonance followed on December 1** (`sonic/SonicMotion`:
18 gestures in four families, and the first anchor that isn't a shoulder, `BodyAnchors.neck`, for a voice that
leaves the mouth), **then Superspeed and Flight** (`speed/SpeedMotion`, `flight/FlightMotion`: Flight bends inside
`FlightPoseRenderer`'s flight pose, torso and head only; Superspeed's skids stay in `FightingStylePoseRenderer`).

- **Gestures blend** in, out and into each other, in third and first person. The biggest move of any hand or foot in
  one 12.5 ms frame, averaged over all 276 gestures, went from 11.2 px to **0.8** as they end (266 of them moved more
  than 2 px in a frame, now 1 does) and from 8.4 px to **3.6** as they start (249, now 213). A start stays quick on
  purpose, so a strike still lands on its tick.
- **Quake's 21, Sonic's 18, Superspeed's 7 and Flight's 5 gestures bend the body on the rig;** `Gestures.body` gives
  every other gesture `BodyPose.NONE`.
- **155 of the 277 gestures (56%) still move only the arms,** and outside these four powers none bends the torso or moves
  the head.
  The fighting styles turn the whole model about its middle as one rigid block, which is why they read better than the
  casts.
- **A lot of effort is drawn as trembling** (a sine on the arm) rather than as weight.
- **Stances float.** Of six checked, five spread the legs without lowering the body, so the feet hang 0.02 to 0.06
  blocks up (the fire jab, the shared style stance, two water moves and Quake's rooted stance). Earth's is lowered to
  match. `BodyPose.stand` lowers the hips by itself: use it as you rework them.
- **Even Pyrokinesis is mixed:** its firebending moves the whole body, but nine of its fifteen gestures (its casts)
  are arms only.

**Next:** the user judges Quake's old and new strips, and only then the rest, one power at a time, in the user's order.
Show them each power's strips before starting the next ([rig.md](references/rig.md), "Building the rig", has what the Quake pilot taught).

## Who poses what

Extend the system that owns the body. Never add a second one.

| Body | Posed by | Notes |
| --- | --- | --- |
| A gesture's arms (and some legs) | `ability/ArmPose`, drawn in `client/PowerArmPoses` (and `AmpPoses`, `KineticPoses`, `RadiationPoses`), sent by `ArmPosePayload.show` | `ClientArmPoseState.ageTicks` is its age, and **already runs smoothly: never add the partial tick** |
| **A gesture's waist, hips, head and feet** | `motion/Gestures.body(pose, age)`, a `BodyPose`, read by both sides | `client/BodyMotion` draws it and `motion/BodyAnchors` moves the hands' effects with it |
| Blending between gestures | `client/BodyMotion` (third person) and `client/HandMotion` (first person) | Nothing to add for a new gesture. Anything new that poses the body without one needs a bit in `PowerArmPoses.ambient` |
| First-person hands | `FirstPersonArmGeometry` | Only moves and turns (no scale or mirror): `HandMotion` splits each into a position and a rotation. Aim with pitch and yaw: a roll there swings the whole arm sideways ([rig.md](references/rig.md), "First-person hands") |
| The whole model turning (spins, flips, leans, skids) | `render/FightingStylePoseRenderer` | One rigid turn about the hip, blended by `BodyMotion.whole`. Keep it for spins and flips; lean with the rig |
| Flight, Glacier Ride, carrying | `FlightPoseRenderer`, `CryoRidePoseRenderer`, `EntityCarryPoseRenderer` | Driven by state, not by gestures |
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
3. **Slow, snap, hold.** Spend the time on the wind-up and the hold, and almost none on the strike. In both big emotes
   studied, the strike took about 4 ticks after a wind-up of 20 or more, and the pose was then held. Our casts
   mostly do the reverse: an even ease into one pose, then nothing.
4. **Feet are planted, and weight moves between them.** Lower the hips to match the stance, push off the back foot, and
   step or lunge into a strike. A body that leans without moving its feet looks like it is falling over.
5. **The eyes stay on the target.** The torso turns and folds under a head that keeps looking at the aim. In a big move,
   the head can dip with the wind-up and whip back up on the strike. It settles a beat after the body stops.
6. **Break the mirror.** Both arms doing the same thing, reflected, is a statue. Give each side its own job and
   timing: one leads and one braces, one high and one low, one a tick behind. Keep symmetry for true two-handed
   pushes, and still turn the shoulders.
7. **A held pose is alive.** Breathing, a slow shift of weight, the strain travelling from feet to hands. Trembling is
   seasoning for something truly fought against, never the whole performance.
8. **Nothing pops.** Every gesture blends in from wherever the body was (about 2 ticks for an instant move, 3 to 4 for
   a calm one) and out again (5 to 8). A new gesture takes over from the current pose, not from standing still.
9. **Overshoot, then settle.** A strike goes about a tenth past its pose and comes back within 2 to 3 ticks. Heavier
   moves overshoot less and settle slower.
10. **The effect leaves when the body arrives.** Fire leaves the palm as the palm gets there, the crack opens as the
    foot lands. The gesture and the effect read their beats from the same numbers ([AGENTS.md](../../../AGENTS.md),
    "The server and the drawing share their numbers").
11. **Never slow the game down to fit the animation.** An instant move happens on its key press. Put its drama in the
    snap, overshoot, hold and follow-through. If a move needs a wind-up, that is a gameplay and balance change: ask
    the user first, and telegraph it.
12. **Moving players keep their feet.** While the player runs, jumps, swims, rides or flies, the legs belong to
    movement. Fade the gesture's leg pose by how fast they are moving, and play the rest from the waist up.
13. **It belongs to this power.** Two powers casting forward must not look alike
    ([power-movement.md](references/power-movement.md)).

### How big, how long

Starting numbers to tune by eye. Ticks are 1/20 of a second.

| Kind of move | Wind-up | Strike | Hold | Return | Torso turn or lean | Hips |
| --- | --- | --- | --- | --- | --- | --- |
| Instant cast | none: snap past the pose | 1 to 2 | 4 to 6 | 5 to 8 | 8 to 15° | small push or step |
| Cast the server delays by D | D − 2, fully coiled | 2, landing on D | 5 to 8 | 6 to 10 | 15 to 30° | drop, then drive |
| Charge, then release | settle in 6 to 10, then keep sinking as it builds | 2 to 3 | 6 to 10 | 8 to 12 | 20 to 35° | lowest at full charge |
| Held stream | 2 to 3 | none | alive for as long as it lasts | 5 to 8 | 10 to 20°, leaning into it | braced, weight forward |
| Signature, Ultimate, finisher | 15 to 30, with two different shapes | 3 to 4 | 10 or more | 10 to 15 | 35 to 60° | full drop, lunge or leap |
| Dodge, landing, hit taken | none | 1 to 2 | 2 to 4 | 4 to 8 | 15 to 30° along the motion | absorbs it |

Quiet powers use the small end. Their drama is stillness broken by one precise move, not a smaller version of a punch.

## How to build one

1. **See what it does today.** Find its gesture (`tools/pose-audit.py <PREFIX>`), every place that shows it, and its
   timing on the server. **Check `effects/ArmPoseActions` doesn't list the action:** that table is applied after the
   move and replaces its gesture. Radiation's new poses were hidden this way for a day.
2. **Write the beat sheet** (below) before any code. Check its three silhouettes differ.
3. **Act it out in words, body part by body part, in order.** If the list starts with an arm, start again.
4. **Pose the extremes first:** wind-up, strike and hold as still poses. Photograph those three before adding timing.
5. **Add the timing:** breakdowns, overshoot, and the delay between parts. The waist, hips, head and feet go in
   `Gestures.body` (`BodyPose.torso(fold, turn, tilt).hips(...).stand(...).head(...).aim(...)`, with `to` between
   shapes) and the arms stay in `PowerArmPoses`. Give `aim` 1 to an arm that points along the look, or the torso
   turns it off its target. Blending in and out is already done: don't ease a gesture in from standing, or it is
   eased twice. Try shapes without touching the game through `Gestures.trial`.
6. **Match first person.** Its own gesture with the same beats, hands in view and clear of the crosshair
   ([animation-guide.md](../../../docs/animation-guide.md), section 5), each arm aimed with pitch and yaw and never lying
   across the view (rig.md, "First-person hands"). The camera never turns or bobs for a gesture.
7. **Line up the effect, sound and server hit** with the strike tick.
8. **Photograph, fix, photograph again,** then show the user (below).
9. **Update** the power's doc and agent notes, "Where it stands" above, and the lessons in
   [studied.md](references/studied.md) if you learned something about motion itself.

### Beat sheet

```text
Move:      Fault Line (Quake), a fist driven into the ground         Gesture: QUAKE_PUNCH_DOWN
Feels:     heavy; everything she has goes down through one arm      Server: hits at tick 3, crack travels after
Tick   Hips                 Torso                     Head              Arms                        Legs
0-1    rise 1 px, back      turned away 20°, arched   on the target     main fist up past the ear   weight on the rear foot
3      drop 5 px, forward   folded 40°, turned in     chin down, late   fist into the ground        long lunge, front knee line
4-5    1 px lower           42°, then 40°             snaps up to look  other arm flung back        planted
5-11   alive: settles       breathes                  on the crack      pressing down               planted
11-18  rises                unfolds                   follows           hand leaves the ground      step back under the body
Shapes:    tall and turned away -> low and folded -> low and open
Effect:    CRACK leaves the fist at tick 3; dust under the front foot as it lands
First person: the fist drops out of the top corner at 3, presses at the lower edge, rises at 11
While moving: no lunge or drop; the turn, fold and punch play from the waist up
```

(An example of the format, not an approved design.)

## Checking it

Motion can't be judged from one frame, and an agent can't watch video. Photograph **a strip**: the same move at set
ticks (every tick through the strike, every two or three elsewhere), one row from the side and one from three-quarters
in front, on one sheet:

```
./gradlew runClient --init-script tools/motion-preview.init.gradle -Pgestures=QUAKE_PALM,QUAKE_STOMP -Plabel=before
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
- [ ] **Another player sees it too,** not only the caster.
- [ ] `py -3 tools/pose-audit.py --check` passes; `ArmPose` changes bumped the protocol in `ModPayloads`; the focused
      tests and the full suite pass.
- [ ] **The user has seen the old and new strips.** They judge the look.

## Originality

Learn from emotes and packs; never recreate one. Take the principles (timing, weight, contrast, blending) and design
our own shapes for our powers. Don't copy a specific Essential emote, dance or signature move from another game or
show. **Don't open Essential's source to write ours, and never copy or port it:** its licence lets people read it but not
use it or build on it (reading it to fix a crash beside our mod is a separate matter,
[servers.md](../../../docs/agents/servers.md)). Fresh Animations' models and animation files are the creator's too.
Don't put them, or values copied from them, in the mod.
