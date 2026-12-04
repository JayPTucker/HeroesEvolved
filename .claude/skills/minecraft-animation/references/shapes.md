# Proven shapes: start every move from these numbers

Every number here shipped in a finished power (Quake, Sonic, Superspeed, Flight, Regeneration, Telekinesis,
Cryokinesis) and was photographed and
judged. **Pick the row for the kind of move, copy its numbers, then change only what the power's row in
[power-movement.md](power-movement.md) asks for** (more fold for a heavy power, less for a quiet one). Two agents
reworking the same move should end up within a few degrees of each other because both started here. Invent a shape only
when no row fits, and add it here once it has been photographed.

Read [rig.md](rig.md) for what the numbers mean. In short: `BodyPose.torso(fold, turn, tilt)` in degrees (fold
forward, turn the main shoulder forward, tip toward the main side); `.hips(side, ahead)` in pixels; `.lift(px)`;
`.stand(mainOut, mainAhead, offOut, offAhead)` plants both feet (main foot ahead is **negative**: `stand(1, -7, 1, 6)`
is a lunge with the main foot forward); `.head(nod, follow)`; `.aim(main, off)` is 1 for an arm that points along the
look. Arms are `set(arm, xRot, yRot, zRot)` in radians in `PowerArmPoses`.

## Body shapes

| Kind of move | Shape (copy it) | From |
| --- | --- | --- |
| Palm or punch thrown on the press | strike `torso(11, 32, 5).hips(0, .8).stand(0, -5.5, 1, 6).aim(1, 0)`, knocked back by tick 3 to `torso(-13, 10, 2).hips(0, -1.6).stand(1, -8, 1, 4)`, braced by 6.5 at `torso(6, 15, 3).hips(0, -.5).stand(1, -7, 1, 5)` | `QuakeMotion.PALM` |
| A fast lunge, already through the target | `torso(18, 28, 4).hips(0, 1.6).stand(.5, -7, .5, 6).head(-6, 0).aim(1, 0)`, then at tick 4 `torso(4, 18, 2).hips(0, -.8)` | `SpeedMotion.LUNGE` |
| The second blow of a combo | the first one `.mirrored()` (`Beats.at(age).mirrored()`) | `SpeedMotion` cross, Quake's Double Tap |
| Haymaker, turned away then through | from `torso(-4, -28, -6).hips(0, -.6).stand(1.5, -5, 1.5, 4)` to `torso(24, 36, 8).hips(.4, 1.6).stand(1, -6.5, 1, 5)` by tick 1.5, `Ease.DRIVE` | `RegenMotion.HAYMAKER` |
| Hook with the off hand | from `torso(6, 18, 4)` to `torso(14, -30, -6).hips(-.6, .8)` by 1.5, `SNAP` | `RegenMotion.HOOK` |
| Headbutt | rock back `torso(-14, 0, 0).head(-10, .2)`, drive `torso(20, 0, 0).hips(0, 1.4).head(22, .6)` by tick 1 | `RegenMotion.HEADBUTT` |
| Shoulder charge (legs are the charge's) | `torso(34, -26, -6).hips(0, 1).head(-10, .1)`, no `stand` | `RegenMotion.TACKLE` |
| Throw, cocked then whipped | cocked `torso(-6, -30, -6).hips(0, -.6).stand(1, -5, 1, 4)`, whipped `torso(16, 30, 6).hips(0, 1.4)` by tick 2 | `SpeedMotion.THROW` |
| Uppercut (column, launch) | coil `torso(43, -36, 14).stand(3.5, -7, 3.5, 6)`, strike `torso(-15, 37, -6).lift(2).stand(0, -3, 0, 2)` | `QuakeMotion.UPPERCUT`, `FlightMotion.UPPERCUT` |
| **A fist on the ground** (punch down, crash, slap) | **`torso(61 to 64, 40, 14).stand(1, -8, 1, 8)`** with the arm `aim`ed and `xRot` about −0.1. Fold 60 to 64 reaches the ground; less floats, more sinks | `QuakeMotion.PUNCH_DOWN`, `FlightMotion.LAND` |
| Both fists on the ground | `torso(74 to 77, 8, 4).stand(2, -8, 2, 8)`, both arms `aim`ed, `xRot` about −0.04 | `QuakeMotion.AFTERSHOCK`, `RegenMotion.LAND` (70) |
| Kneeling over someone (CPR, tending) | `torso(56, 0, 0).stand(3, -6, 3, 6).head(12, .4)`; arms `xRot` −0.3 + push | `RegenMotion.COMPRESS` |
| Crouched to spring, a hand down | `torso(64, 10, 12).stand(3, -8, 3, 8).head(-26, .1)` (head up, looking ahead) | `FlightMotion.AWAKEN` |
| Hurt, folded over a wound | `torso(30, -10, -8).hips(0, -.5).stand(1.5, -3, 1.5, 2).head(14, .4)`; straightened through it `torso(-10, 4, 0).stand(2.5, -3, 2.5, 3).head(-8, .2)` with `SNAP` | `RegenMotion.MEND` |
| Chest open, daring | `torso(-14, 0, 0).stand(4, -2, 4, 2).head(-10, 0)` | `RegenMotion.BRACE` |
| Thrown open by a release (a scream, payback, awakening) | `torso(-16 to -24, 0, 0).hips(0, .4).stand(2 to 3, -3, 2 to 3, 3).head(-14, 0)`, often `.lift(1 to 1.6)` | `SonicMotion.RELEASE`, `RegenMotion.PAYBACK` |
| Hunched round something (a charge, the ears, the hands) | `torso(25, -10, -5).stand(3, -3, 3, 3).head(20, .5)` | `QuakeMotion.AWAKEN`, `SonicMotion.AWAKEN`, `CryoMotion.AWAKEN` |
| Both palms on the ground in one long lunge, head up | `torso(62, 30, 12).stand(1.5, -8, 2.5, 8).head(-22, .1).aim(1, 1)` by tick 1.5, `SNAP`, from `torso(20, 20, 6)`; both arms `xRot` −0.12 | `CryoMotion.GROUND` |
| **A still power** (holds never breathe) | leave out `Beats.wave` on every hold; the last shape is held dead still. Only an awakening's charge shivers | `CryoMotion` |
| A singer's breath / voice | `torso(9, 6, 0).hips(0, 1).stand(.5, -3, .5, 3).head(-10, 0)` then thrown back `torso(-12, 2, 0).hips(0, -1.2)` by tick 3 | `SonicMotion.CRY` |
| Push with both hands from the chest | `torso(7, 0, 0).hips(0, 1.6).stand(.8, -4.5, .8, 3.8).head(-8, 0).aim(1, 1)` by tick 2, `DRIVE` | `SonicMotion.SHOVE` |
| A held beam or stream, leaning in | `torso(19 to 26, 9, 2).stand(1.5, -7.5, 1.5, 7).aim(1, 1)`, with `.sway(wave(age-7, 26, 1)…)` | `QuakeMotion.BEAM`, `RegenMotion.STREAM` |
| Low wide stance, held | `torso(17, 0, 0).stand(6.2, 2, 6.2, -2).head(8, .3)` | `QuakeMotion.RUMBLE` |
| Guard, forearms up | `torso(16, 0, 0).hips(0, -.4).stand(4, -3, 4, 3).head(12, .3)` | `RegenMotion.GUARD` |
| Boxer's guard on the toes | `torso(10, -12, 0).hips(0, .4).stand(1.8, -4, 1.8, 3).head(8, 0)`, `.lift(max(0, wave(age, 7, .6)))` | `SpeedMotion.GUARD` |
| A stomp, foot raised then down | raised `torso(-12, -10, -9).hips(-1, 0).stand(0, 9.6, 0, 0)`, stomped `torso(29, 11, 7).stand(6, 4, 6, -4)` | `QuakeMotion.ROOT` |
| Reaching up, lifting (onto the toes) | `torso(-16, 0, 0).lift(1.4).stand(1.5, -3, 1.5, 3).head(-16, .3)` | `FlightMotion.LIFT` |
| A sprinter's set, then gone | set `torso(36, 0, 0).hips(0, -.6).stand(1.5, -7.5, 1.5, 5).head(-16, .15)`; gone `torso(28, 0, 0).hips(0, 2.4).stand(.5, -9, .5, 4)` in 1.5 ticks | `SpeedMotion.AWAKEN` |
| In the air (leap, dive, flight) | torso and head only, no `stand`: arched `torso(-20, 0, 0).head(-14, .2)` | `RegenMotion.LEAP`, `QuakeMotion.PLUNGE` |
| Crouching (any of the above) | nothing: `Gestures.body` halves fold, stance and hips by itself (`BodyPose.crouched`) | rig |

**Timing.** A move that acts on the key press is mostly there on the press: the body's first beat is the strike
itself, held to `ARRIVED` (1 to 1.5 ticks), then `SNAP` to the recoil by 3 to 4, `SMOOTH` to the settle by 6 to 10. Its
arm starts before 0: `move(age, -.8F, ARRIVED, Ease.SNAP)`. Only a move the server lands later winds up (Quake's
Lance: coiled until `LANCE_DELAY - 2`, struck on `LANCE_DELAY`). Held moves settle in by 5 to 7 ticks and then breathe
with `Beats.wave(age, period, size) * Beats.settled(age, from)` (period 22 to 30 ticks, size 1 to 2 degrees).

## Arms that work (third person, `PowerArmPoses`)

| Arm | `set(…)` |
| --- | --- |
| Pointing along the look | `aimX, aimY, 0` (aim it in the body too: `.aim(1, …)`) |
| Kicked up by its own blast | `aimX - .34F * kick + .28F * calm` |
| Overhead | `xRot` −2.85 (both hands up, holding), −2.95 to −3.05 (fist raised to slam), `yRot` ±0.1 to 0.2 |
| Overhead and **spread wide** (a V) | `xRot` −2.5, then `zRot` with the sign **flipped** from a low spread: main `+inward * .55`, off `-inward * .55`. With the low-spread signs the arms cross in front of the face (Telekinesis's awakening did) |
| Flung wide, **low** (at the sides) | `xRot` −0.15 to −0.35, spread with **`zRot`** ±(0.9 to 1.3) |
| Flung wide, **raised to the front** | `xRot` −1.3, spread with **`yRot`** ±1.15 (zRot here only spins the arm: it never opens) |
| Pressed to the chest / a wound | `xRot` −1.0, `yRot` ±0.8 (inward) |
| Thrown back behind | `xRot` 0.6 to 0.95, `zRot` ±0.2 to 0.4 (**upright bodies only**: under a fold of 60° and a turn of 30° the torso carries it up behind the back; aim it instead, `CRYO_GROUND`) |
| Hands over the ears | `xRot` −2.6, `zRot` ±0.35 (inward) |
| Forearms crossed in front of the face | `xRot` −1.75 to −1.85, `yRot` ±0.85 (inward) |
| A hand on the ground (with a ground-reaching body above) | `xRot` −0.05 to −0.16 |

## First-person hands (`FirstPersonArmGeometry`)

Check every pose with `py -3 tools/first-person-aim.py --file poses.txt` before photographing.

| Wanted | `spread, height, depth, pitch, yaw, roll` |
| --- | --- |
| A palm or fist forward, just off the crosshair | `.26 to .32, -.36 to -.42, -.4 to -.6, -90 to -92, 8 to 10, -side * 60 to 70` |
| Kicked up by a blast | add `height +.09 * kick, depth +.2 * kick, pitch +24 * kick` |
| Low at the edges, waiting | `.58 to .62, -.62 to -.66, (default), -50, -25` |
| **Gone below the view** (a crouch, a set, a hand on the ground) | `height -1.05`, pitch about −60 to −70 |
| **Gone above the view** (arms raised overhead) | `spread .8, height 0, pitch -165` (one arm); both arms: `spread .3 + .5 * up, height +.42 * up, pitch -165`. Rising from a pose low in the view, it left a 1% speck of each arm in the bottom corners (Electrokinesis's awakening; the lint's `sliver` finds it): send those hands out under the bottom edge instead ("gone below"). At spread .66 / height −0.05 a sliver stayed at the edge; at −0.2 / −150 the sleeves filled the screen |
| Hands to the ears, up past the top corners | `spread .68, height -.1, pitch -160, yaw 10` |
| Flung wide out of the view | `spread .8 to .85, height -.55 to -.75, pitch -30 to -40, yaw -40 to -45`. Coming from below the view, keep `height -1.05, pitch -65` and change only `spread` (any rise, even eased, left a sliver at the edges for a frame, `CRYO_AWAKEN`) |

A sliver of arm at the edge of a photograph is a bug: push it fully out, or bring it fully in.
