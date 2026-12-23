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
(walking, running, idling, mining, swinging, eating, bows, shields) stays exactly as it is, and we add no emotes.
(The one exception they asked for: attacks with Hiro's sword, December 2026. Mining with it is still vanilla's.) Fresh
Animations shows how good motion should feel; it is not a request to restyle everyday movement. With no gesture and
nothing of ours moving the player (flight, carrying, riding ice), the body must match vanilla's once the last move has
eased away (0.3 seconds). `MotionPreview` checks that and prints `MOTION FAIL vanilla` if it ever stops being true.

Read before you start:

- [references/rig.md](references/rig.md) before writing any pose code. It has how the vanilla model really works, the
  tested maths for bending at the waist, and the traps (one library call is wrong, some angles leak between players).
- [references/power-movement.md](references/power-movement.md) for how each power should move.
- [references/shapes.md](references/shapes.md): proven numbers for every kind of move. Start every shape there.
- The power's own notes in `docs/agents/powers/`, and [fighting-styles.md](../../../docs/agents/fighting-styles.md) for
  anything that fights.
- [docs/agents/previews.md](../../../docs/agents/previews.md) before photographing.

## The fast path for reworking a power (read this first)

**Follow these steps exactly, in order, and decide with the rules written here, not by taste.** They were written so
that a run at any effort level makes the same choices and ends in the same place; every rule below was a judgment call
once and cost a redo. Read nothing else unless a step sends you there. Every tool named here exists; don't write
throwaway scripts for these jobs. Quake (the pilot) cost about three times what a power should; Regeneration, the first
done in one pass on this path, is the cost to expect.

Throughout, `<power>` is the power's id or name as `pose-audit.py --powers` prints it (`regeneration`, `telekinesis`),
`<pkg>` its package (`regeneration`, `telekinesis`) and `<P>_` its gesture prefix (`REGEN_`, `KINETIC_`).

0. **Work in a git worktree of your own** (Claude: the `EnterWorktree` tool; others: `git worktree add
   ../he-<pkg> -b motion-<pkg>`), never in the shared checkout. Other sessions edit the shared checkout, and their
   half-finished code has broken the compile in the middle of a reshoot (Cryokinesis waited on the Last Day's). Your
   branch holds only your rework; the user merges it. Every command below runs in the worktree, whose `build/` is its
   own; the first Gradle run there compiles everything once (a few minutes).
1. **Get "before".** It is usually shot already: `tools/motion-befores.sh LABEL:POWER ...` shoots the named powers' strips in
   one background run (every power is on the rig since December 5, 2026, so it has no default list) from a clean checkout (re-run it after a merge that changed gestures). If
   `build/motion-preview/screenshots/<pkg>-before` and `<pkg>-before-first` exist in the **main checkout**, copy both
   folders and `build/motion-strips-<pkg>-before.log` into the same places in your worktree, and the step-7 gate is
   already met. Otherwise shoot them, in the background, before reading any code:
   `sh tools/motion-strips.sh <pkg>-before $(py -3 tools/pose-audit.py --strip-list <power>)`. That is every gesture
   the power shows (its own, the shared poses it borrows, its awakening), standing and in first person, about 5
   minutes. Read and design while it runs, but **run no patch and no `compileJava` until
   `grep -c "=== first exit" build/motion-strips-<pkg>-before.log` prints 1**: the run compiles the code twice, and a
   patch landing before the second compile photographs the new arms as "before" (step 7 repeats this gate). Also run
   `py -3 tools/motion-lint.py --power <power>` (the numbers from the last whole-mod lint, if
   `build/motion-preview/lint/all.csv` exists): every CHECK it prints is a known fault in today's motion for the
   rework to fix.
2. **List the job:** `py -3 tools/pose-audit.py --powers <power>`. Every line under "arms only" and "whole body only",
   and a "counter shows no gesture", is work; nothing else is. Then find where each is shown:
   `grep -rn "ArmPose\.\(<P>_\|STYLE_\|ARMS_\|TWO_HANDS\|GROUND\|TEMPLE\|ONE_HAND\)" src/main/java --include=*.java | grep -v "client/\|motion/\|ability/ArmPose"`
   (the duration is the last number on each line). Also open: the power's `*Style.java` (its fighting moves and
   `onCounter`), its combos (`combo/*.java`), `*Ultimates.java`, its awakening's `Spec` and release in
   `intro/PowerIntroService.java`, and its techniques (`expansion/ExpansionSkills.java`, `AdvancedTechniques.java`).
3. **Get the server's tick for each move** from those call sites: almost everything acts on the key press (tick 0). Note
   the few that land later (a constant like `LANCE_DELAY`, a combo's `LAND`, an Ultimate's beat ages) and the
   awakening's charge (its `Spec`'s first number). A combo that shows a strike gesture should show it two ticks
   before its land tick, not on its swing.
4. **Decide what each leftover becomes, by this table:**

   | Leftover | Do this |
   | --- | --- |
   | A shared pose **only this power shows** (the `--powers` line has no `*`) | Rename it to `<P>_NAME` in every file that names it (`patchkit.rename` over the files `grep -rlw STYLE_NAME src` lists), delete its `FightingStylePoseRenderer` case, and give it a body. **Renaming in place is enough:** its arm code stays in `fighting(...)` under the new name, and the shared dispatch lists carry the new name too (Telekinesis). Rename `STYLE_X_OFF` before `STYLE_X`. A whole-body turn in `FightingStylePoseRenderer` that the rig now does (a twist or pitch behind a strike) is removed, keeping only what the rig can't (how low the body sits, a ride's lean): it turned the legs with the torso (Geokinesis) |
   | A shared pose **other powers show too** (`*`), used by a fighting move | A new `<P>_NAME` gesture whose arms reuse the shared ones: in `PowerArmPoses`, `case <P>_NAME -> fighting(model, ArmPose.STYLE_NAME, …same arguments…)`; in `FirstPersonArmGeometry.pose`, `if (pose == ArmPose.<P>_NAME) pose = ArmPose.STYLE_NAME;` at the top; the body is the power's own (Regeneration's `REGEN_HOOK`) |
   | A plain shared pose (`ARMS_WIDE`, `ARMS_RAISED`, `TWO_HANDS`, `GROUND`, `TEMPLE`) at several call sites | **One new gesture per kind of move, not per call site** (Flight's eight became `FLIGHT_LAND`, `_CALL`, `_LIFT`, `_GATHER`). If one of the power's own gestures already is that move, use it (Double Palm is `QUAKE_RELEASE`) |
   | The awakening (`Spec`'s pose) | A new `<P>_AWAKEN`: charge, release and aftermath on one `Beats`; an `AWAKENED` constant in `<Power>Motion` equal to the old charge length, which the `Spec` now reads (`new Spec(<Power>Motion.AWAKENED, …)`); add it to `Gestures.HELD` (the intro resends every 10 ticks). Read the release first: if it flies or teleports, only the charge stands |
   | A counter showing no gesture | Show the power's own gesture that fits, with `pose(p, ArmPose.<P>_…, 6 to 10)` (Rebound: `QUAKE_PALM`; Too Slow: `SPEED_GUARD`; Payback: `REGEN_PAYBACK`) |
   | A gesture another power borrows | Leave the borrower alone unless its row moves differently; then give the borrower its own (`KINETIC_CLENCH`) |
   | A whole-body turn that already reads well (Superspeed's skids) | Leave it, and add it to `WHOLE_BY_DESIGN` in `tools/pose-audit.py` with the reason in the power's notes |

   New gestures go at the end of `ArmPose` with a one-line doc comment each; bump the protocol string in
   `network/ModPayloads` once.
5. **Group the gestures into three to five families** from the power's row in
   [power-movement.md](references/power-movement.md) (Regeneration: the wound, the giving hand, daring it, the brawler),
   and **take every shape from [shapes.md](references/shapes.md):** find the row for the kind of move and copy its
   numbers; vary them only toward what the power's row says (heavier: more fold and lower hips; quieter: smaller).
6. **Write `<pkg>/<Power>Motion.java` by copying `regeneration/RegenMotion`** (the newest, plainest example): a class
   comment naming the families; public beat constants (in ticks) tied to the server's own constants where they exist;
   one `Beats` per gesture; `body(pose, age)` switch; held moves breathe with `Beats.wave(...) * Beats.settled(...)`.
   List the gestures in `motion/Gestures.body` (one `case …, … -> <Power>Motion.body(pose, age);`).
7. **Gate: `grep -c "=== first exit" build/motion-strips-<pkg>-before.log` must print 1 first.** Then **make every
   other edit in one patch script** written with the Write tool and run with `py -3` (never a heredoc), on
   `tools/patchkit.py` (its docstring has the template): `ArmPose`, `ModPayloads`, `Gestures`, the arm method in
   `PowerArmPoses` (each `smooth(age / n)` becomes `move(age, from, to, Ease.…)` on the beat constants; an instant move
   starts its arm at −0.8), `FirstPersonArmGeometry` the same way, the call sites, the `Spec`. Anchor each edit on a
   method signature or comment; a line like `float side = …` repeats and is refused. Then
   `./gradlew compileJava -q` and `py -3 tools/pose-audit.py --check`.
8. **Check with numbers before photographing:** `sh tools/motion-lint.sh <power>` (about 2 minutes, no photographs:
   the game steps every gesture at every quarter tick and `tools/motion-lint.py` checks the hands). It flags a hand up
   behind the back (`behind`), a hand through the floor (`ground`), hands crossed in front of the face (`face`), a
   first-person arm that sits as a sliver at the edge for 2 ticks or more, down to a 1% speck in a corner (`sliver`:
   hands "gone above the view" left one in Electrokinesis's awakening; send them out under the bottom edge), and first-person arms covering
   over 55% of the view for 2 ticks or more (`fills`). **Fix every CHECK before shooting "after".** A flagged shape
   that is meant (a superhero landing's arm flung up behind) goes in `tools/motion-lint-expected.txt` with its reason,
   and only after you have looked at that strip. The script runs again on the saved numbers in a second
   (`py -3 tools/motion-lint.py --power <power>`, or gesture names), so change a rule's threshold without the game.
   Also: arms raised to the front spread with **`yRot`**, never `zRot` (this exact trap hit Quake's shell, Sonic's
   Crescendo and Regeneration's Payback); fists meant to reach the ground use the fold and stance in shapes.md;
   first-person poses go through `py -3 tools/first-person-aim.py --file poses.txt`; hands leaving the first-person
   view use shapes.md's "gone" rows. On the server, show the gesture before sending its effect.
9. **Shoot "after" and look at all of it:**
   `sh tools/motion-strips.sh <pkg>-after <P>_` (plus any renamed or new names without the prefix), then
   `sh tools/motion-strips.sh <pkg>-long <P>_AWAKEN -- -Pticks=<A+30> -Pages=-1,<.15A>,<.4A>,<.7A>,<A-4>,<A+.75>,<A+2>,<A+3.5>,<A+8>,<A+16>,<A+28>`
   with `A` = `AWAKENED` (and the same for any held move), **every age rounded to a quarter tick** (the preview steps
   in quarters and waits for an exact match: 4.2 sat in first person until the 5-minute stuck check), and `MOTION_ONLY=standing … -- -Plook=crouch` for moves that
   reach the ground. Make sheets with
   `powershell.exe -NoProfile -ExecutionPolicy Bypass -File tools\motion-sheets.ps1 -Label <pkg>-after` (and
   `-Label <pkg>-after-first`) and **read every sheet**. Sheets are half size, four strips each, which is enough to
   judge a silhouette; read at full size (`-Scale 1 -Only name,name`) only the strips the lint flagged or that look
   wrong at half size. For each strip check, in this order: the hips move before the
   arm; the feet touch the ground in every standing frame; arms that should open, open; nothing passes through the head
   or chest; the last frame matches standing (it blends back); in first person, no hand fills the middle and no sliver
   sits at an edge. Fix, reshoot only what changed (`… <pkg>-fix NAME NAME`), and look again.
10. **Test:** `py -3 tools/test.py motion <pkg>` (it compiles every helper), then in the background the whole suite
    and checks: `py -3 tools/test.py --all` and `py -3 tools/checks.py --build` (build, poses, balance, skill content,
    blueprints). A power drawn only in the air also needs
    its own live preview (Flight's `tools/flight-preview.init.gradle`). **One failure in another package:** `tools/test.py`
    re-runs failures alone once and says "PASSED on its own" for an order flake; check its message before looking;
    [testing.md](../../../docs/agents/testing.md) lists the known flaky tests (`hisneighboursscreamandrun` is one).
11. **Show the user old and new on one page:** write `SPEC.json` (see `tools/motion-page.py`'s docstring) with every
    move, a one-line "what it does now" each, and `"before_names"` for every renamed move (new name to the old one it
    was photographed under, the awakening to its old plain pose); copy any reshot strip (`<pkg>-fix`) over the one in
    `<pkg>-after` or `<pkg>-after-first` first; run `py -3 tools/motion-page.py SPEC.json OUT`; publish with the
    artifact tool's `files` set to the contents of `OUT/publish.json` (every path is already absolute) and a title.
    Run the sheet tool on its own, never piped to `Select-Object -First`, which stops it part way.
12. **Done means `py -3 tools/pose-audit.py --done <power>` prints DONE** and every box below is ticked. Then update, in
    the same change: the power's agent notes (a "How her body moves" section above "Reusable patterns": the class, the
    families, the beat constants, what was renamed, what the counter and awakening do now, anything that read wrong
    and why); "Where it stands" below (counts from `py -3 tools/pose-audit.py`); the "Finished on the rig" line in
    power-movement.md; shapes.md if a new kind of move was added; and this list if a step cost more than it should have.
    Remove the power from the list in `tools/motion-befores.sh`, and `sh tools/motion-lint.sh <power>` must end with
    "0 to look at". Commit on your worktree's branch only when the user asks, and tell them the branch to merge.

## Where it stands (update this when it changes)

`py -3 tools/pose-audit.py` prints today's numbers, and `py -3 tools/pose-audit.py --powers` what is left, power by
power. **The shared rig was built on November 28, 2026, and Quake, the pilot, was reworked on it the same week**
(`quake/QuakeMotion`, the example to copy). **Sonic Resonance followed on December 1** (`sonic/SonicMotion`: four
families, and the first anchor that isn't a shoulder, `BodyAnchors.neck`, for a voice that leaves the mouth), **then
Superspeed and Flight** (`speed/SpeedMotion`, `flight/FlightMotion`: Flight bends inside `FlightPoseRenderer`'s flight
pose, torso and head only; Superspeed's skids stay in `FightingStylePoseRenderer`), **then Regeneration**
(`regeneration/RegenMotion`, December 3: the first done in one pass on the fast path) **and Telekinesis**
(`telekinesis/KineticMotion`, December 3) **and Cryokinesis** (`cryo/CryoMotion`, December 3: holds that never
breathe, a skater's stillness). **On December 3 all seven were
finished:** every move each shows, awakening, finishers, Ultimates and counter included, is on the rig. **Electrokinesis
followed on December 4** (`electro/ElectroMotion`: lean back on a hip, snap from the front shoulder, shake it out),
the first done in its own worktree, with the lint (`tools/motion-lint.sh`) before any photograph, **and Invisibility
the same day** (`invisibility/ForceMotion`: careful, side-on behind the forearms; gather, a low step and a push, then
lean into the field). Its fighting style got gestures of its own (`FORCE_JAB` and others hand off to the shared
`STYLE_*` arms), and `pose-audit.py` counts shared arms borrowed that way as shown. **Empathic Mimicry followed**
(`mimicry/MimicMotion`: from the heart, opened toward them half a beat late), **then Vibe** (`vibe/VibeMotion`: the
hand feels it out until the tear catches and pulls the body; reworked December 11 onto four named silhouettes, feel,
tuned, broke, rung, with a tremor that climbs through the gather and a shiver after the break), **then Telepathy**
(`telepathy/TeleMotion`: in the head, nearly still; the chin drops to reach, the head fixes, then only the breath),
**then Space-Time** (`time/TimeMotion`: in the hands, exact; turned slowly against the gesture, stopped dead, held
still), **then Geokinesis** (`phasing/GeoMotion`: rooted, the strike rising from planted feet; the rig turns the torso,
the renderer only lowers the body), **then Hydrokinesis** (`hydro/HydroMotion`: in circles from the waist, wound before
the arm and following after it; held moves keep turning round the middle), **then Induced Radioactivity**
(`radiation/RadMotion`: folded tight round the core, thrown open as it lets go, then sagging, spent), **Power
Amplification** (`amplify/AmpMotion`: hunched round the sparks, pulled after them as they go, off balance, then
steady) **, Pyrokinesis** (`pyro/PyroMotion`: breathe in, drive from the back foot, let it out in a deep stance) **,
Shapeshifting** (`shapeshift/ShapeMotion`: curled up unevenly, unrolled through the new shape, rocking on the new
weight) **and Matter Assembly** (`assembly/AssemblyMotion`: squats to frame, rises with it, checks it with one foot
back). **Every power is now on the rig**, and the new world's were built on it from the start
(December 2026, one class each: `aurora/AuroraMotion`, `sunborn/SunbornMotion`, `worldwalking/WorldwalkingMotion`,
`redshift/RedshiftMotion`, `heavyweight/HeavyweightMotion`, `shade/ShadeMotion`, `overgrowth/OvergrowthMotion` and
`entropy/EntropyMotion`; Volume Two's story scenes have `reborn/RebornMotion`; 754 gestures in all).

- **Gestures blend** in, out and into each other, in third and first person. The biggest move of any hand or foot in
  one 12.5 ms frame, averaged over all 276 gestures, went from 11.2 px to **0.8** as they end (266 of them moved more
  than 2 px in a frame, now 1 does) and from 8.4 px to **3.6** as they start (249, now 213). A start stays quick on
  purpose, so a strike still lands on its tick.
- **328 gestures bend the body on the rig: Geokinesis's 26, Quake's 23, Regeneration's 22, Electrokinesis's 22,
  Telekinesis's 21, Sonic's 19, Hydrokinesis's 18, Cryokinesis's 18, Invisibility's 16, Vibe's 21, Space-Time's 16 (the way back's kneel, December 2026),
  Telepathy's 12, Superspeed's 14 (her wall run, December 2026), Flight's 11, Empathic Mimicry's 10, Pyrokinesis's 18, Shapeshifting's 10, Matter Assembly's 9, Induced Radioactivity's 9 and Power Amplification's 9;**
  `Gestures.body`
  gives every other gesture `BodyPose.NONE`.
- **Hiro's sword adds 7 `KATANA_` gestures** on the rig, belonging to the item rather than to a power.
- **1 of the 332 gestures still moves only the arms:** the plain shared `TWO_HANDS` (the flight rescue's carry).
  `ARMS_WIDE` went in December 2026, when Quake's awakening release became its own held `QUAKE_AWAKEN`. Every power's
  awakening is its own held gesture, release included; every fighting style's counter shows a gesture.
  The fighting styles turn the whole model about its middle as one rigid block, which is why they read better than the
  casts.
- **A lot of effort is drawn as trembling** (a sine on the arm) rather than as weight.
- **Stances float.** Of six checked, five spread the legs without lowering the body, so the feet hang 0.02 to 0.06
  blocks up (the fire jab, the shared style stance, two water moves and Quake's rooted stance). Earth's is lowered to
  match. `BodyPose.stand` lowers the hips by itself: use it as you rework them.
- **Even Pyrokinesis is mixed:** its firebending moves the whole body, but nine of its fifteen gestures (its casts)
  are arms only.

**Next:** the user picks the next power. Quake and Superspeed are finished (December 3, 2026): every move uses her own body,
her awakening and Pressure Palm's Double Palm, Recoil and Rebound included; Superspeed's flurry, slide, cross,
counter and awakening likewise. Every other power's awakening still uses
a plain shared pose (give each its own, held, as Quake's `QUAKE_AWAKEN`), and the shared `STYLE_` poses only tip
the whole model.

## Who poses what

Extend the system that owns the body. Never add a second one.

| Body | Posed by | Notes |
| --- | --- | --- |
| A gesture's arms (and some legs) | `ability/ArmPose`, drawn in `client/PowerArmPoses` (and `AmpPoses`, `KineticPoses`, `RadiationPoses`), sent by `ArmPosePayload.show` | `ClientArmPoseState.ageTicks` is its age, and **already runs smoothly: never add the partial tick** |
| **A gesture's waist, hips, head and feet** | `motion/Gestures.body(pose, age)`, a `BodyPose`, read by both sides | `client/BodyMotion` draws it and `motion/BodyAnchors` moves the hands' effects with it |
| Blending between gestures | `client/BodyMotion` (third person) and `client/HandMotion` (first person) | Nothing to add for a new gesture. Anything new that poses the body without one needs a bit in `PowerArmPoses.ambient` |
| First-person hands | `FirstPersonArmGeometry` | Only moves and turns (no scale or mirror): `HandMotion` splits each into a position and a rotation. Aim with pitch and yaw: a roll there swings the whole arm sideways ([rig.md](references/rig.md), "First-person hands") |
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
3. **Slow, snap, hold.** Spend the time on the wind-up and the hold, and almost none on the strike. In both big emotes
   studied, the strike took about 4 ticks after a wind-up of 20 or more, and the pose was then held. Our casts
   mostly do the reverse: an even ease into one pose, then nothing.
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

For one new gesture (a new move added to a power that is already on the rig). Reworking a whole power is the fast path
above. Either way, take the shape from [shapes.md](references/shapes.md) first.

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
- [ ] **Another player sees it too,** not only the caster (the hosted-world check, [servers.md](../../../docs/agents/servers.md)).
      A pose that reads speed or heading takes it from `FlightVisualGeometry.travel`, never another player's
      `getDeltaMovement()`, which is stale on your client ([powers/flight.md](../../../docs/agents/powers/flight.md)).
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
