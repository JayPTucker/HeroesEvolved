# How each power moves

**Finished on the rig (December 3 to 5, 2026; every power): Quake, Sonic Resonance, Superspeed, Flight, Regeneration, Telekinesis, Cryokinesis, Electrokinesis, Invisibility, Empathic Mimicry, Vibe, Telepathy, Space-Time, Geokinesis, Hydrokinesis, Induced Radioactivity, Power Amplification, Pyrokinesis, Shapeshifting and Matter Assembly.** Their rows are now the
rules their motion was built to. A new power's row starts as a **proposal, not a decision:** show the user the row, with strips of its moves
today, before building or reworking it. When they choose something different, change the row: it becomes the power's rule.

A power's movement is as much its signature as its colours. Two powers may both throw something forward, but one
**stamps it out of the ground** and the other **lets it go with a fingertip**. Read this with the power's player doc and
its agent notes. The shapes follow [SKILL.md](../SKILL.md) (wind-up, strike, hold), and the sizes come from its table.

## The plan, weakest first

"Arms only" counts the power's gestures that move neither the legs nor the body (`py -3 tools/pose-audit.py`). The
shared fighting-style poses aren't counted: they already turn the body. They still need the rig's fold, planted feet and
blending.

| Power | Arms only | Moves like | Leads with | Wind-up → strike → hold |
| --- | --- | --- | --- | --- |
| **Quake** (pilot) | 20 of 21 | someone bracing against a force as big as they are | the **feet**: every wave comes up from the ground | sinks and coils over the back foot → drives up through the hips into the palm → pushed back half a step, braced and settling |
| Sonic Resonance | 18 of 18 | a singer: the sound comes from the chest | the **ribs**: a breath in lifts them | small, rising breath with the chin down → the chest opens and the head comes up → leans into the sound, riding its pulses |
| Regeneration | 16 of 16 | reckless, unafraid of pain | the **wound**: the body protects it, then ignores it | folds over the hurt → straightens through it → squares up, chest open |
| Telekinesis | 13 of 13 | the hand is light but the thing is heavy | the **hand**, while the body carries its weight | the hand shapes the grip and the far weight pulls the body forward → sits back against it → held, always counterbalancing |
| Cryokinesis | 11 of 12 | a skater: long lines, gliding, then perfectly still | the **shoulders**, turning like a skater's edge | a slow turn away with a trailing leg → sweeps through in one line → freezes on the last shape |
| Vibe | 21 of 21 | feeling out a frequency, then tearing it | the **hand**, until the tear catches and pulls the body | light and swaying with the hand out (`FEEL`) → wound round its middle, the sway become a fast tremor (`TUNED`) → the hips twist open and the palm goes through (`BROKE`) → knocked back with the arm still out, shivering (`RUNG`). A cast's arm never leaves the line: the off hand and the body wind up |
| Telepathy | 11 of 11 | still, with very small and exact movements | the **head** | the chin drops and the eyes close → the head lifts and fixes on the target → almost nothing moves but the breath |
| Space-Time Manipulation | 9 of 9 | a precise conductor | the **wrist**, like winding a watch | the body turns slowly against the gesture → one crisp movement stopped dead → held exactly still while the world moves |
| Shapeshifting | 9 of 9 | a body that doesn't quite fit | the **spine** | curls up, shoulders rising unevenly → unrolls through the new shape → tries the new weight from foot to foot |
| Invisibility (force fields) | 9 of 9 | careful, holding a fragile shield | the **forearms**, with the body sheltering behind them | gathers in behind crossed arms → a low step and push → leans into the field as if it pushes back |
| Power Amplification | 8 of 8 | someone nervous giving away more than they should | the **hands**: the charge comes to them and the body tries to contain it | shoulders hunch round the sparks → the hands throw it away and it pulls the body after it → left off balance, then recovers |
| Empathic Mimicry | 7 of 7 | feels first, then echoes | the **heart**: the hand there, and the body leaning toward the other person | draws in toward the chest → opens toward them, half a beat late → takes on a hint of the borrowed power's stance |
| Superspeed | 7 of 11 | still, then already somewhere else | the **toes and hips** | almost nothing (one low, forward coil) → the body has already arrived → leans hard against its own stop |
| Induced Radioactivity | 6 of 6 | holding back something that wants out | the **core**: the middle of the body | folds tight round the heat → the chest is thrown open and the head back → sags forward, spent |
| Matter Assembly | 6 of 6 | a builder judging weight and balance | the **hands**, with the knees doing the lifting | squats to frame the shape → rises with it → checks it, with one foot back and one hand out |
| Electrokinesis | 0 of 22 | playful, sharp, showing off | the **front shoulder** | an unhurried lean back with the weight on one hip and the main shoulder drawn right back → a fast snap from the shoulder through along the aim → off-centre on the hip, with a little shake-out (reworked December 10, 2026: `ElectroMotion`'s `EASY`, `LOADED`, `SNAPPED`, `OFF` silhouettes; the orb slung sidearm, the strike called with two fingers) |
| Pyrokinesis (casts) | 9 of 15 | firebending's breath and power | the **hips and breath**, as in its fighting style | sinks and breathes in → drives from the back foot → deep stance with the breath let out. Match the firebending set |
| Geokinesis | 5 of 22 | Hung Gar: rooted, with power rising from the ground | the **planted feet** | in the wide, low footing → the strike rises from the feet → back into the footing (there is no held stance now). Copy the 17 `EARTH_` gestures |
| Hydrokinesis | 1 of 17 | circles that never quite stop | the **waist** | already turns the body in most gestures; add the fold at the waist, arms that trail, and one movement flowing into the next |
| Flight | 0 of 5 | a body held up by the air | the **chest** | already moves as a whole; add the fold when braking, and let the legs trail a beat late |
| Aurora (new, December 21, 2026) | 0 of 33 | the still point the iron moves round | the **hips**, hauling against the pull before the hand closes | leans away from what she draws in, front foot braced → a turn of the waist sends it on → low and wide, breathing with the field |
| Sunborn (new, December 21, 2026) | 0 of 28 | a gunslinger with a craftsman's hands | the **hip**, turning side-on before the arm | loose and still → the arm snaps level the instant the light leaves → the recoil runs down through the back foot |
| Worldwalking (new, December 21, 2026) | 0 of 46 | a duelist whose blade is part of them | the **hip** the blade is drawn from, then the shoulders, the arm, the edge | low and side-on, the blade gathered in → the whole turn goes through the cut → long and still behind the edge. The open hand turns something heavy that isn't there; in pieces they are thrown apart and drawn in; the heart folds them round the steel and throws them open |
| Redshift (new, December 22, 2026) | 0 of 44 | a skater who has already gone past | the **hips**, turned before the shoulders and the open hand | one long line tipped into the run, the arms driving against the legs (never held behind the back) → goes past with the head still looking ahead → upright in a single tick, and everything else arrives after |
| Heavyweight (new, December 22, 2026) | 0 of 63 | somebody who has carried things all their life | the **hips**, which go under before the hands close; the load comes last | low and wide, back flat, hands behind the hips → up through the legs, or the back foot through the shoulder → everything the load was holding down springs up, and they nearly fall over after it. Loaded they stand still above and work in the feet, tipped away from it |
| Shade (new, December 22, 2026) | 0 of 57 | a shadow puppeteer, and a boxer who fights from below | the **hand near the ground**: what it does, the shadow does a tick sooner | low, one knee folded, the hand palm-up by the floor → the fingers open and the waist turns under it → a small flick shuts it. The shadow gets there first and the body follows it: `ShadeOutline.take(…, ahead)` draws the shadow a tick or two further on in the gesture |
| Overgrowth (new, December 22, 2026) | 0 of 51 | a gardener with a tree's back | the **feet**, which stay put, then the hips, the back, the arm, and the hand last of all | loose, weight on one leg, moving a little as if there were wind. Seeds go underarm from the hip; a vine is a long lean out through the open hand, and the pull comes from the back; a dodge goes over like a branch, waits one beat and comes back faster; picking closes both hands and pulls up to the chest, head back |
| Entropy (new, December 22, 2026) | 0 of 56 | somebody with all the time there is; the hand always open | the **weight** coming over the arm, never the arm by itself | loose and a little stooped, palms out → the hand arrives, and stays a moment too long → lifted off, never pulled. The knock is short and from close; the lean puts everything behind straight arms; only the dodge is quick |

Superspeed counts its `SPEED_` gestures and Wind Arms, Invisibility counts `FORCE_` and `OPTICAL_`, and Geokinesis counts
`DENSITY_` and `EARTH_`. The eight plain shared poses (such as `ONE_HAND` and `TEMPLE`) are all arms only, and many
awakenings use them. Give each of those its own gesture as its power is reworked, rather than making the plain poses
bigger. (The audit's `(plain)` row also counts the End portal's channel, which already poses the legs.)

## Contrast between similar powers

Check each pair side by side in one strip. If the silhouettes match, one of them has lost its identity.

| Pair | What must look different |
| --- | --- |
| Quake and Geokinesis | Quake is **pushed back** by her own force; Geokinesis **doesn't move**, and the ground does |
| Telekinesis and Invisibility | Telekinesis **pulls against** a far weight; Invisibility **hides behind** a near one |
| Electrokinesis and Power Amplification | an electrokinetic **enjoys** it and stays loose; an amplifier is **tense** and tries to keep it in |
| Cryokinesis and Hydrokinesis | Ice **stops dead** in a line; water **never stops** and curves |
| Telepathy and Space-Time | Telepathy is **in the head**, nearly still; Space-Time is **in the hands**, exact |
| Regeneration and Induced Radioactivity | Regeneration **opens through** pain; Radiation **shuts round** heat, then loses it |
| Superspeed and Electrokinesis's dodges | A speedster is **already there**; an electrokinetic is **pulled along** by the bolt |

## What every power shares

These belong to the rig, not to one power, so make each of them once:

- **A refused move** (no stamina or on cooldown): a small failed start, then back, matching the HUD's flash. Ask the
  user before adding it.
- **A heavy landing after a power's leap or fall:** the hips drop and take the weight, the head dips a beat late, and
  one hand touches down only for the heaviest.
- **The end of a held power:** weight comes back over both feet and the breath lets go. Let it fade as soon as the
  player moves or acts.
- **Strain** (Quake's Strain, Telepathy's Mental Strain, overexertion) shows more and more in posture before it shows
  as trembling.
