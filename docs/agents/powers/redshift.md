# Redshift: notes for agents

Speed bends light. A runner's own light arrives after them: the path they ran hangs in the air as their **road**, with
late images of them along it, and when they stop, the light comes down it through whoever is standing there now
(`redshift/`; art in `client/effects/setpiece/Redshift*`, `client/ClientRoads`, `client/RedshiftLayer`, the bent view in
`client/effects/RedshiftView`). A skirmisher. Built December 22, 2026, on the kit Aurora set up. What the player sees:
[redshift.md](../../redshift.md). What it shares: [new-powers.md](../new-powers.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## Where things are

| Part | Class |
| --- | --- |
| Keys, damage, the synced flags (`RUNNING` to `SEEING`), what others ask (`running`, `unseen`) | `RedshiftService` |
| The run itself: gathering speed, corners, laying the road, what running costs | `Run`; riding a wall is `Bank`, steered by `client/RedshiftBank` |
| The road: points, images, trimming, what is sent | `Road`, `network/RoadPayload`; on the client `client/ClientRoads` |
| The images as a gauge, Past Red, Left Behind | `LateImages` (a `Reserve`), `PastRed` |
| Bodies foes can see and strike where the images are | `LateLight` (never drawn; hidden from Jade and JEI) |
| Light coming down a road | `Arrival` |
| A body carried along a path, and the paths | `Pass`, `Paths` |
| The five core moves | `Flyby`, `Orbit` (with `Horizon`), `DeadStop` (with `SlowLight`), `Wake` (with `OpenRoads`), `BowShock` |
| The other skills | `RedshiftNodes`, `RedshiftSkills`, `LongExposure`, `LongWayRound` |
| Supers | `RedshiftUltimates` |
| The three passes, Late, the counter | `PassingStyle` |
| What Aurora's rail, Sunborn's shot and Worldwalking's seam do with it; its roads and images for Shade, Overgrowth and Entropy | `Reactions`, asked from their code |
| Every reach and tick both sides read | `RedshiftGeometry` |

## One road

- **A road is only where the server really saw them.** `Run.tick` lays it from the server's own copy of the body, or
  `Run.feed` from the path of a `Pass`. Nothing is stored on foes and nobody is marked.
- **An arrival is one sweep on one schedule** (`Arrival`, `RedshiftGeometry.go` and `when`). It is sent once, and the client draws
  from the same points. A foe is struck once for the sum of the images that will pass it: separate hits lose all but the
  first to the hurt timer.
- **A second line laid from the body folds the road.** The server's copy of a real player trails a glide by a tick or two.
  While a path is laying the road the body must not lay it too, and the next leg must start where the last one *ended*:
  `Pass.here()` and `Pass.out()`, never `p.position()`; a cast that isn't a `Pass` calls `Run.laid` each tick; and
  `Runner.catching` ignores the body running up behind. Each of these was a visible fault in the photographs (thrown
  back past the foe, a jerk between laps, hard seams across the ribbon).
- **A pass asks whether the body is still on it against where the pass has *been*, never where it is now** (`Pass.trail`, its
  last 14 ticks). "More than 4 blocks from the path's newest point" ended a held Orbit after half a lap: at 1.6 blocks a
  tick the server's copy is only three ticks late. A game-test player is moved at once, so only a photograph shows this.
- **A stop starts the wait, it doesn't finish it.** `Run.halt` once set `quiet` to 100, past the 50 ticks after which light left
  alone comes home, so every Dead Stop threw an image away before the light set off. It sets 21 now.
- **Who hid them says when they are back.** Out of Sight's timer cleared `UNSEEN` for everybody, so Long Exposure and Dark Star
  were hidden for one tick. A timer clears only a flag it set itself.
- **`Ultimates.Run.others` leaves out the foe it was opened on.** Dark Star used it for the pull and the burst, and its own target
  took nothing. Ask `StyleOps.foes` when the target is meant too.
- **A flag the server sets needs somebody to draw it.** Doppler set `SEEING` and drew its ring, and nothing on the client read
  it, so it outlined nobody and every test passed. `ClientDoppler` reads it now, through `ForcedGlowMixin` and
  `GlowColourMixin`. Photograph a skill with something for it to act on: its first scene had foes that stood still.
- **A creeper lit by hand doesn't look lit after its tick.** `ignite` turns `getSwellDir` up at the start of each tick and
  `SwellGoal` turns it down again when it has no target, so ask `isIgnited()` as well. An explosion removes a creeper as
  `DISCARDED`, the same as a despawn: `getSwelling` over 1 tells them apart.
- **A sheet seen edge on is a bright line.** The road is one, and from behind its runner that line ran down their back. It
  thins out as it turns its edge (`thin` in `RedshiftShapes.road`), and at a hairpin, where the turn was a cut edge.
- **The band on the ground needs ground.** Up a wall it was a red blade at knee height; it is drawn only where a block lies under it.
- **A dome that leaves out the side nearest the eye is for someone outside it.** From inside, Long Exposure had sky overhead.
- **One tick against their own way is the server putting the body right.** Read as a turn it flashed the whole view its other
  colour for a frame. `RedshiftBody` waits for a second tick of it, and the view sweeps from one way to the next.
- **At this speed the eye goes through people.** For a frame or two the runner's camera is inside the foe, and their coat fills
  the screen; `RedshiftView.through` leaves that one body out. The arrival's bow is thin and further off in first person too.
- **In the server check, Flyby ends where it began.** That check learns every node, *Both Ways* with them, so it measures the
  farthest point of the pass, not the last.
- **A dodge has already carried them five blocks.** A move made right after one looks for its foe `DODGED` (9) blocks out and
  steps back in first (`BowShock.StepIn`); a point-blank follow-up that only looks 5 blocks round never finds anybody.
- **The client draws its own road ahead of the server's.** `ClientRoads.laying` carries on from the last point sent to the
  drawn body, or the ribbon ends a block behind the runner's heels.

## Slow Light is one of `TimeFlow`'s fields

Its `Kind` is `LIGHT` ([time.md](time.md), "area fields"): a chain of circles along the road, all one owner's, sent again only when
the chain has grown. The interval (2, 4 or 8) follows the runner's pace and may change every half second. Friends are
guests, bosses never go past 2, and `TimeBlocks` is skipped, because a field that moves would leave blocks' clocks in
pieces. It shows and ends in the admin console's "Time fields" row like any other. Everyone inside or near it sees the
place red (`RedshiftView`), so nobody wonders why they are slow; `TimeVeil`'s own tint is left out, or things would be tinted twice.

**Red light is one thing whoever holds it** (`RedLight`: whose, where, circles, reach, one tick in how many, over yet). `SlowLight` is a runner's; `relic/OnRed` is the Red Signal Lamp's, round whoever holds it up; `SlowLight.at` and its rules (friends, bosses,
what is spared) answer for both. The Signalman's red hall isn't one: nothing is slow in it, things only don't arrive (`SignalFight.holds`); it is drawn by the same view (`TunnelRed`).

**The lamp in a run** (`item/RedSignalLampItem`): `Run` multiplies its top speed by `FASTER` while the runner has it (asked every five ticks), and standing still keeps their speed for `KEEPS` ticks, once until they have run again.

## The look

1. **Teal is coming, ember red is leaving, magenta is here.** No other colours but the runner's own.
2. **A smear, never a line:** broad bands in the runner's colours, as in a long photograph. No bolts, no gold.
3. **Rings bunch ahead and spread behind.** Areas are telegraphed by rings bunching up on the spot.
4. **What the light strikes answers:** a teal disc pressed flat on the near side, a magenta flash, then a red smear out
   of the far side, along the road.
5. **The body stops first.** Dust, wind, rings and light all get there after it.
6. **Red runs slow.** In Slow Light everything is ember red but the runner and their friends; what still moves there
   wears its own light, pressed teal in front and drawn out red behind.

Keep the red deep and cool beside Pyrokinesis's orange-red and Amplification's body red, and the teal a flat front that
moves beside Aurora's hanging curtain. The moving sketches it was approved from are `tools/effect-sketches/redshift.html`.
What cost the most to get right:

- **Three colours that never meet.** Teal, ember and magenta drawn over each other with additive light turn white, and
  white with red and blue-green is a flag. Glows are kept under a quarter strength and each part of a move has one
  colour. **Never use blue.**
- **A disc or ring drawn without `if (!c.solid())` is painted twice, once opaque.** The solid pass ignores alpha, so the slam's
  faint red warning became a flat red plate. `dring`, `bunch`, `road` and `bow` check for themselves; `c.disc`, `c.ring` and `vq` don't.
- **A road that breaks off thins out on both sides of the gap**, or a leap through a seam leaves a sheet with a cut edge.
- **A late head is their own face, a little larger, in thin red** (`RedshiftLayer`). A plain red cube the size of the head
  cut through the hat layer in stripes.
- **A tint over the whole view reads as a broken screen.** The first one turned the sky pink and the ground brown. Teal
  belongs within 30 degrees of the way ahead and red at the edge of sight; looking sideways there is only a trace.
- **A late image near the camera is a wall of skin.** They fade between 3.2 blocks and 1.
- **Something that closes over time starts hidden.** The first sliver of the Starbow looked like a glitch in the sky; it is drawn
  from 14% of the way round.
- **The smear takes its bands from the player's own skin** (`SkinColours`, averaged once a skin).

## The bent view

`RedshiftView` copies the frame after the level (and after a shader pack, whose own passes are done by then), bends it
in one core shader and draws it back, before the hand. `SceneCopy` can't be used: it has no depth and is off under a pack.
Strength is the *Speed view* setting; at zero only the colour stays. More in [shaders.md](../shaders.md).

## How their body moves

Four families in `RedshiftMotion`: **the run** (one long line from heel to head, long skater's strides; `client/RedshiftRunPose`
drives it by blocks covered, so the legs never blur), **the pass** (hips, shoulders, then the open hand), **the swing** (hung out over the turn
from one planted hand or foot) and **the stop** (upright in one tick, then everything else arrives). Every late image is posed by
the same stride as the body was, so an image is always them as they were.

**The arms run too, and are never held behind the back** (the user, December 23, 2026; they used to be drawn back and low).
`RedshiftRunPose.limbs` is the one place that sets them, for the runner, their late images and anything else that shows a
Redshift running (a cutscene too: pose its body with `limbs`, `fold` and `lean`, never with arms of its own).

- **A runner is tall: lean the whole body, never fold it at the waist** (Jay, December 23, 2026: it must not look "like the Redrun
  user is holding shift while they run"). Vanilla draws a sneak as a torso folded about 29 degrees over straight legs. The run
  folded 27 and tipped another 20, and Straight Line folded 38, so every cutscene's runner looked like somebody sneaking. Flat out it
  is now 8 of fold (`Stride.fold`) and 14 of tip (`Stride.tumble`), 13 of fold for `RS_LINE`. A pose worn while the legs stride
  (`RS_CRADLE`, `RB_SLOW`, `RB_TOO_LATE`) keeps its fold under about 17.
- **An arm goes no further back than the line of the back** (`BACK`, 6 degrees past it), and all the rest of its swing is in front.
- **Arm and leg on one side go opposite ways, and each shoulder goes with its own arm.** `BodyPose.torso`'s turn is toward the
  main hand, so the run's own turn needs the body's main side (`torso(stride, main)`).
- **A player's arm has no elbow.** What reads as a bent arm is the hand coming in toward the middle as it comes up.
- **A move made at a run borrows an arm and gives it back.** `RedshiftPoses.third` lays the run's arms down first, and
  `reach(arm, k, ...)` takes one `k` of the way from there to what it does, so the free arm keeps running and the busy one
  comes back in step. Never end one of them on angles of its own. Straight Line and The Long Way
  Round have no arms but the run's; Past Red has none once its own have opened.
- **`RS_LINE` is flat out at any pace.** The lean and the stride come from the ground covered, so in a story scene's slowed time
  (0.2 blocks a tick) the run faded to vanilla's walk under a folded torso, one arm level behind it. A runner shown `RS_LINE` now
  keeps the whole run, through any other move made at a run, until they stop (`Runner.line`).
- The previews `a15-stride` and `a16-stride-front` (`-Ppower=redshift`) photograph a whole stride flat out, side and front.

## Banking

The client starts and steers a ride along a wall (`Bank.meet`, `Bank.steer`), as Superspeed's wall run does, but **nothing is
sent**: the server sees a body off the ground going along beside a wall at speed (`Bank.seen`) and sets the lean from that.
Prefer this to a payload whenever the server can already see what it would be told.

## Defaults waiting for the user

All damage and costs, Slow Light's seconds, the 2 seconds of dark after Past Red, the view starting at half, that
everyone near Slow Light sees the red, the wall ride's length (1 to 4 seconds), every name, line of text and sound.

## Not done

- **Its waking is the story's** (Chapter One's girders, not built). Until then it is `RedshiftService.awaken`: [new-powers.md](../new-powers.md), "How they wake".
- Duplication's reaction is `Reactions.late`, asked by `duplication/Reactions.tick`; Mirage's is in `mirage/MirageReactions`. The four with Heavyweight, Shade, Overgrowth and Entropy
  are: [new-powers.md](../new-powers.md), "Where the reactions between the five live".
- "The flare's last days: your images shove as well as strike" waits for the flare's own days to be readable from a power.
