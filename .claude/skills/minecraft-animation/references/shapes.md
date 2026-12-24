# Proven shapes: start every move from these numbers

Every number here is in the game in one of 2.0's powers and was photographed and judged. **Find the row for the kind of
move, copy its numbers, then change only what the power's row in [power-movement.md](power-movement.md) asks for** (more
fold for a heavy power, less for a quiet one). Two agents building the same move should end up within a few degrees of
each other because both started here. Invent a shape only when no row fits, and add it here once it has been
photographed. The classes named have the whole gesture, with its way in and its way out.

Read [rig.md](rig.md) for what the numbers mean. In short: `BodyPose.torso(fold, turn, tilt)` in degrees (fold
forward, turn the main shoulder forward, tip toward the main side); `.hips(side, ahead)` in pixels; `.lift(px)`;
`.stand(mainOut, mainAhead, offOut, offAhead)` plants both feet (main foot ahead is **negative**: `stand(1, -7, 1, 6)`
is a lunge with the main foot forward); `.head(nod, follow)`; `.aim(main, off)` is 1 for an arm that points along the
look. Arms are `set(arm, xRot, yRot, zRot)` in radians in the power's `client/<Power>Poses`.

## Body shapes

| Kind of move | Shape (copy it) | From |
| --- | --- | --- |
| **A shot from the hip**, on the press | `torso(2, 30, 5).hips(.9, .2).stand(.6, -5, 1.2, 4).aim(1, 0)` held to 1.2, kicked by tick 3 to `torso(-9, 20, 1).hips(.6, -1)` `SNAP`, settled by 8 at `torso(-2, 24, 4).hips(.9, 0)` | `SunbornMotion.DRAW` |
| A big blast from both hands | `torso(12, 8, 0).hips(0, 1.6).stand(1, -6, 1, 5).aim(1, 1)` held to 1.2, thrown back by 4 to `torso(-16, 4, 0).hips(0, -1.8).stand(1.6, -7.5, 1.6, 4)` | `SunbornMotion.BLAST` |
| Aiming, side-on and still | `torso(4, 44, 4).hips(.5, -.4).stand(1, -7, 1.4, 5.5).aim(1, 1)`, settled in over the charge | `SunbornMotion.AIM` |
| **A push** with both palms | `torso(10, 0, 0).hips(0, 1.8).stand(.8, -5.5, .8, 4.5).head(-8, 0).aim(1, 1)` held to 1.5, on to `torso(20, 0, 0).hips(0, 2.2).stand(1, -7, 1, 6)` by 5 | `AuroraMotion.PUSH` |
| **A haul**, drawn toward you | reached `torso(20, 24, 5).hips(0, 2).stand(1, -7.5, 1, 6).aim(1, 0)`, torn loose by `SNAP` to `torso(-16, -20, -4).hips(0, -1.8).stand(1.6, -7, 1.6, 4.5)` | `AuroraMotion.PULL` |
| Hand over hand on a rope or vine | from `torso(14, 22, 5).hips(0, 1.4)` to sat back `torso(-20, -10, -4).hips(0, -2.2).stand(2.2, -8, 2.4, 5).aim(1, 1)` `DRIVE`, and again | `OvergrowthMotion.HAUL` |
| **A throw**, cocked then through | cocked `torso(-4, -30, -5).hips(-.2, -.6).stand(1, -5, 1, 4)` held to 1, through `torso(12, 30, 6).hips(.3, 1.2).stand(1, -6.5, 1, 5).aim(1, 0)` `DRIVE` | `AuroraMotion.THROW`, `SunbornMotion.THROW` |
| Something heavy thrown | cocked `torso(-10, -42, -12)` by 1.2, through `torso(24, 34, 10).hips(.6, 2).stand(1.4, -6.6, 1.4, 5.6)` `DRIVE`, carried on by its own weight to `torso(34, 48, 12)` by 6, settled only by 16 | `HeavyweightMotion.THROW` |
| Something heavy from overhead | up and back `torso(-26, 0, 0).lift(.6)` by 3, `torso(38, 0, 0)` as it leaves, `torso(56, 0, 0)` by 9 | `HeavyweightMotion.THROW_BIG` |
| **An underarm sow or lay** | coiled `torso(18, -26, -8).hips(.6, -.6).stand(1.5, -5, 1.5, 4.8)`, opened `torso(12, 30, 5).hips(-.2, 1.7).stand(1, -7, 1, 6)` by 2 `DRIVE`, through to `torso(-3, 38, 7)` by 5 | `OvergrowthMotion.SOW_THROW`; a longer line, `AuroraMotion.CAST` |
| **A whip or a cut across** | wound `torso(-6, -26, -6).hips(-.3, -.6).stand(1.4, -4.5, 1.4, 4)`, through `torso(14, 34, 8).hips(.4, 1.6).stand(1, -7, 1, 5.5)` `DRIVE` | `AuroraMotion.WHIP`; three that run on, `WorldwalkingMotion.RISE_BODY`, `FALL_BODY`, `ACROSS_BODY` |
| Overhead and down (a crack, a great cut) | back `torso(-22, -16, 4).hips(.2, -1.8).lift(.6)`, down `torso(34, 16, -5).hips(-.2, 3).stand(2.4, 7, 2.2, -6.4)` `DRIVE`, on to `torso(46, 22, -7)` `SNAP` | `WorldwalkingMotion.HEAVY_BODY`; lighter, `AuroraMotion.CRACK` |
| Jab, then cross | jab `torso(11, -26, -4).hips(0, 1).stand(1, 5, 0, -6).aim(0, 1)`; cross `torso(13, 34, 6).hips(0, 1.3).stand(0, -5.5, 1, 6).aim(1, 0)`, each held 1.5 and loose again by 5 | `AuroraMotion.JAB`, `CROSS` |
| A forearm or shoulder driven in | `torso(16, 34, 7).hips(.4, 1.6).stand(1, -6.2, 1.2, 5.4)` by 1.5 `DRIVE`; a charge `torso(32, 58, 12).hips(1.4, 2)` | `HeavyweightMotion.FOREARM`, `RedshiftMotion.SHOULDER` |
| **A short knock from close** | drawn in `torso(6, -24, -5).hips(-.2, -1.8).stand(1.4, -4.5, 1.6, 4)`, landed `torso(10, 28, 4).hips(.3, 2.2).stand(1, -6.5, 1.2, 6).aim(1, 0)` `DRIVE` | `EntropyMotion.KNOCK` |
| **A touch that stays** | there `torso(11, 25, 4).hips(.1, 1.3).stand(.7, -6, 1.1, 5).aim(1, 0)`, three ticks later still closer `torso(14, 27, 5).hips(.1, 1.7).head(8, .15)`, lifted off by `SMOOTH` | `EntropyMotion.PRINT` |
| A long reach out through the open hand | `torso(20, 34, 8).hips(-.2, 2.4).stand(.8, -8, .8, 7.4).head(-10, .05).aim(1, 0)` | `OvergrowthMotion.REACH` |
| **A reach along the ground** | from `torso(26, -14, -4).hips(-.2, -1).stand(1.4, -4, 1.8, 6)` to `torso(46, 34, 12).hips(0, 1.8).stand(1, -8, 1.4, 8).head(-14, .1)` by 4 `SNAP` | `ShadeMotion.REACH` |
| A stance that waits, low and side-on | `torso(18, 24, 4).hips(-.3, -1).stand(1.4, -5, 1.8, 5.5).head(16, .2)` | `ShadeMotion.STALK` |
| **Hands under something on the ground** | `torso(50, 0, 0).hips(0, -2).stand(4.2, -3, 4.2, 4).head(-20, .2)`; wider and heavier `torso(76, 0, 0).hips(0, -1.6).stand(5.4, -4.6, 5.4, 5.4).head(-30, .1)` | `HeavyweightMotion.DEEP`, `SLAB` |
| Standing up under a load | `torso(3, 6, 5).hips(1, 0).stand(2.2, -2, 2.2, 2.4)`, tipped away from it, all the work in the feet | `HeavyweightMotion.SHOULDERED` |
| Pushing something that won't move | `torso(34 to 40, 0, 0).hips(0, 2.6 to 3.2).stand(1.6, -5, 1.6, 8.6)`; on two straight arms `torso(48, 6, 2).hips(0, 2.4).stand(1.8, -8, 1.8, 8).head(38, .7).aim(1, 1)` | `HeavyweightMotion.PUSH`, `EntropyMotion.LEAN` |
| **A landing** with a hand down | `torso(60, 32, 12).stand(2.4, -8.4, 2.4, 8).head(6, .3)` held to 5 | `HeavyweightMotion.LAND`; quieter, `ShadeMotion.LAND` |
| Both hands on the ground, head up | `torso(58, 12, 4).hips(0, 1).stand(2.4, -8, 2.4, 7).head(-24, .1)` | `ShadeMotion.GRAB` |
| Kneeling, one hand flat, watching | `torso(62, 30, 12).hips(0, .4).stand(2.2, -8, 2.6, 8).head(-34, .1)` | `ShadeMotion.LOW_SUN` |
| Both hands close and pull up to the chest | closed `torso(38, 0, 0).hips(0, .4).stand(3.4, -4.4, 3.4, 4.4)` by 1.5, pulled `torso(-20, 0, 0).hips(0, -1).lift(1).stand(2.4, -4.4, 2.4, 4).head(-14, 0)` by 4.5 `DRIVE` | `OvergrowthMotion.PICK` |
| **Shut tight, then flung open** | `torso(16, -10, -3).stand(2, -3.5, 2, 3).head(16, .3)` held to 2, `torso(-14, 8, 2).hips(0, .4).stand(2.4, -4, 2.4, 3.5)` `SNAP`; a great one `torso(30, 0, 0).stand(3.4, -3, 3.4, 3)` to `torso(-20, 0, 0).lift(1.2).stand(3, -3, 3, 3)` | `SunbornMotion.FLASH`, `AuroraMotion.STORM` |
| Gathering something in, held | `torso(20, -10, -4).stand(3.4, -3, 3.4, 3).head(14, .4)`, sinking to `torso(27, -14, -5).stand(4.6, -3, 4.6, 3)` as it fills | `AuroraMotion.GATHER` |
| Chest and face open to the sky | `torso(-14, 0, 0).stand(3, -3, 3, 3).head(-24, .1)`, deeper to `torso(-24, 0, 0).lift(1)` | `SunbornMotion.DRINK` |
| Holding a beam or a shield out | `torso(8, 34, 5).hips(.4, .8).stand(1.2, -7, 1.4, 6).aim(1, 0)`, turning like a turret; leaned on `torso(17, 26, 6).hips(.2, 1.8).stand(1.4, -7, 1.4, 6)` | `SunbornMotion.BEAM`, `AuroraMotion.FIELD` |
| Holding back something too strong | given way `torso(-10, 0, 0).hips(0, -1.8).stand(1.9, -6.6, 1.7, 3)`, back under it `torso(29, 0, 0).hips(0, 1.8).stand(2.1, -7.6, 1.9, 4.4).head(-19, 0)` | `RebornMotion.SHIELD` |
| **A dodge that is already gone** | from `torso(6, -38, -14).hips(-2, 0)` to `torso(-6, 28, 10).hips(1.4, -.8).stand(3, -2, 1, 2.5)` by 2 | `RedshiftMotion.LATE` |
| A dodge over backward, and back | `torso(-64, 8, 6).hips(0, 2.4).stand(2.8, -5, 2.8, 6.5).head(24, .1)` by 2, waited there to 5.5, `torso(16, 0, 0)` by 8 `DRIVE`; to the side `torso(14, 10, 62).hips(1.8, 0).stand(5.4, -1.6, 2, 1.6)` | `OvergrowthMotion.SWAY`, `SWAY_SIDE` |
| A dodge in under the arm | `torso(40, 46, 22).hips(1.2, .8).head(4, .5)` by 3 `SNAP`, out the far side `torso(4, -38, -9)` by 10 | `EntropyMotion.SLIP` |
| A slide along the ground | `torso(30, 24, 8).stand(3.4, -8, 3.4, 5).head(-22, .1)`; to the side `torso(22, 6, 16).hips(1.4, 0).stand(6.4, -2, 2.4, 2)` | `AuroraMotion.SLIDE`, `SLIDE_SIDE` |
| **Running, whatever the hands do** | fold 8 to 13, never past about 17: `torso(13, 0, 0).hips(0, 1).head(-7, 0)`, no `stand`; the whole body tipped about 14° besides | `RedshiftMotion.LINE`, `client/RedshiftRunPose` |
| A strike thrown in passing | `torso(30, -16, -4).hips(0, 1).head(-10, .1).aim(1, 0)` to `torso(22, 30, 9).hips(.6, 1.2)` by 2 `SNAP` | `RedshiftMotion.FLYBY` |
| **A dead stop** from a run | `torso(-7, 6, 0).hips(0, -.8).stand(1.8, -3.5, 1.6, 3).head(5, .1)` by 1.6 `SNAP`, upright by 6 | `RedshiftMotion.STOP` |
| Dropping where they stand | the knees go: `torso(66, 0, 0).lift(-4).stand(4, -6, 4, 6).head(30, .4)` `DRIVE` | `ShadeMotion.DROP` |
| Going up (a leap, off a branch) | torso and head only, no `stand`: gathered `torso(28, 0, 0).head(-14, .1)`, off `torso(-26, 0, 0).head(-14, .2)` by 3 `SNAP` | `OvergrowthMotion.LEAP` |
| Hanging by one hand | `torso(-16, 26, 12).head(-20, .1).aim(1, 0)` by 4, loose at `torso(-8, 18, 8)` | `OvergrowthMotion.COIL` |
| **The awakening** | folded round it `torso(24, -10, -5).stand(3, -3, 3, 3).head(20, .5)` by 12, tighter `torso(30, -12, -6).stand(3.8, -3, 3.8, 3)` until `AWAKENED - 2`, open `torso(-22, 0, 0).lift(1.4).stand(2.6, -3, 2.6, 3).head(-20, 0)` by `AWAKENED + 2`, let down by `+ 12` and `+ 30` | `AuroraMotion.AWAKEN`; every power's own has this frame and its own middle |
| The second blow of a pair | the first `.mirrored()` (`Beats.at(age).mirrored()`) | `SunbornMotion` |
| Crouching (any of the above) | nothing: `Gestures.body` halves fold, stance and hips by itself (`BodyPose.crouched`) | rig |

**Timing.** A move that acts on the key press is mostly there on the press: the body's first beat is the strike
itself, held to about 1.5 ticks, then `SNAP` to the recoil by 3 to 5, `SMOOTH` to the settle by 8 to 13. Its
arm starts before 0: `move(age, -.8F, ARRIVED, Ease.SNAP)`. Only a move the server lands later winds up, coiled until two
ticks before it lands. **A heavy thing keeps the body going after it has left,** and settles last. Held moves settle in by
5 to 7 ticks and then breathe with `Beats.wave(age, period, size) * Beats.settled(age, from)` (period 22 to 44 ticks, size
1 to 2 degrees). Strain is a faster wave (period 2 to 4 ticks, under 1.5 degrees) that grows with the charge.

## Arms that work (third person)

| Arm | `set(…)` |
| --- | --- |
| Pointing along the look | `aimX, aimY, 0` (aim it in the body too: `.aim(1, …)`) |
| Kicked up by its own shot | `aimX - .34F * kick + .28F * calm` |
| Hanging loose off the side, used to work | `-.05, 0, .16` |
| Trailing open behind, for balance | `.32` to `.85, 0, in * .22` to `.28` |
| Hooked under something low in front | `-.92, .22, .06` |
| Up against a load on that shoulder | `-2.35, .16, .2` |
| Overhead, holding or about to slam | `-2.95, .1, .14` (as far back as `-3.5` for a throw from overhead) |
| Overhead and **spread wide** (a V) | `xRot` −2.5, then `zRot` with the sign **flipped** from a low spread, or the arms cross in front of the face |
| Swung back before a leap | `.75, 0, .35` |
| Along the ground, fingers first | `-1.62, in * -.1, 0` under a fold of about 46° |
| Flung wide, **low** (at the sides) | `xRot` −0.15 to −0.35, spread with **`zRot`** ±(0.9 to 1.3) |
| Flung wide, **raised to the front** | `xRot` −1.3 to −1.45, spread with **`yRot`** ±1.15 (zRot here only spins the arm: it never opens) |
| Clapped together in front | `-1.5, .42, 0` both |
| Pressed to the chest | `xRot` −1.0, `yRot` ±0.8 (inward) |
| Thrown back behind | `xRot` 0.6 to 0.95, `zRot` ±0.2 to 0.4 (**upright bodies only**: under a fold of 60° the torso carries it up behind the back) |
| A hand on the ground (with a ground-reaching body above) | `xRot` −0.05 to −0.16 |

A gesture whose arms go through several places is a **score**: one list of keys for the body others see and one for the
hands in your own view, on the same ticks (`HeavyweightPoses.score`).

## First-person hands

`client/FirstHand` holds the proven spots, as `spread, height, depth, pitch, yaw, roll` for the hand on its own side. A
gesture is a hand going from one to another (`to`), nudged with `by(out, up, back)` and `turned(pitch, yaw)`.

| Spot | Where | Numbers |
| --- | --- | --- |
| `AHEAD` | a palm or fist out ahead, just off the crosshair | `.3, -.38, -.52, -91, 9, -65` |
| `KICKED` | the same, drawn back and kicked up by its own shot | `.31, -.29, -.32, -67, 9, -65` |
| `HIP` | levelled beside the hip | `.44, -.56, -.3, -84, 4, -40` |
| `OPEN` | both palms up in front, a little apart | `.46, -.32, -.46, -99, -12, 22` |
| `CHEST` | drawn in to the chest | `.3, -.52, -.3, -80, 32, -30` |
| `LOW` | low at the edge, waiting | `.6, -.64, -.4, -50, -25, 0` |
| `RAISED` | overhead and still seen, the forearm up the side of the view | `.5, -.3, -.38, -38, -4, 0` |
| `UP` | out past the top corner | `.8, .02, -.4, -165, 0, 0` |
| `WIDE` | flung wide out of the view | `.84, -.66, -.4, -35, -42, 0` |
| `GONE` | out under the bottom edge | `.6, -1.05, -.4, -62, 0, 0` |

- Check a new spot with `py -3 tools/first-person-aim.py --file poses.txt` before photographing. The spots above were
  photographed and judged as they are, so use them unchanged: the tool prints `AHEAD` as about 56° sideways because of its
  roll, and its 20° guide is for a spot made from nothing ([rig.md](rig.md), "First-person hands").
- **A sliver of arm at the edge of a photograph is a bug:** push it fully out, or bring it fully in. A hand rising from
  low in the view to `UP` leaves a speck in the bottom corner: send it out by `GONE` instead. Coming from below to `WIDE`,
  keep the height and change only the spread.
