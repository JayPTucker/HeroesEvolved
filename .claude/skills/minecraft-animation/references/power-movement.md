# How each power moves

A power's movement is as much its signature as its colours. Two powers may both throw something forward, but one
**puts a building down through the front foot** and the other **opens a hand and lets it go**. Every row here is a rule:
each of the power's gestures was built to it, and a new one must fit it. Read this with the power's own agent notes. The
shapes follow [SKILL.md](../SKILL.md) (wind-up, strike, hold), and the sizes come from its table.

**These are 2.0's powers, and they are the standard.** The old world's powers aren't here on purpose: how they moved is
nobody's model any more ([1.0-powers.md](../../../../docs/agents/1.0-powers.md)). One that is reworked gets a new row,
written from nothing beside these (Space-Time).

**A new power's row starts as a proposal, not a decision:** show the user the row, with moving sketches of three or four of
its moves, before building it. When they choose something different, change the row: it becomes the power's rule.

| Power | Gestures | Moves like | Leads with | Wind-up → strike → hold |
| --- | --- | --- | --- | --- |
| Aurora | 33 | the still point the iron moves round | the **hips**, hauling against the pull before the hand closes | leans away from what she draws in, front foot braced → a turn of the waist sends it on → low and wide, breathing with the field |
| Sunborn | 28 | a gunslinger with a craftsman's hands | the **hip**, turning side-on before the arm | loose and still → the arm snaps level the instant the light leaves → the recoil runs down through the back foot |
| Worldwalking | 46 | a duelist whose blade is part of them | the **hip** the blade is drawn from, then the shoulders, the arm, the edge | low and side-on, the blade gathered in → the whole turn goes through the cut → long and still behind the edge. The open hand turns something heavy that isn't there; in pieces they are thrown apart and drawn in; the heart folds them round the steel and throws them open |
| Redshift | 44 | a skater who has already gone past | the **hips**, turned before the shoulders and the open hand | one long line tipped into the run, the arms driving against the legs (never held behind the back) → goes past with the head still looking ahead → upright in a single tick, and everything else arrives after |
| Heavyweight | 63 | somebody who has carried things all their life | the **hips**, which go under before the hands close; the load comes last | low and wide, back flat, hands behind the hips → up through the legs, or the back foot through the shoulder → everything the load was holding down springs up, and they nearly fall over after it. Loaded they stand still above and work in the feet, tipped away from it |
| Shade | 57 | a shadow puppeteer, and a boxer who fights from below | the **hand near the ground**: what it does, the shadow does a tick sooner | low, one knee folded, the hand palm-up by the floor → the fingers open and the waist turns under it → a small flick shuts it. The shadow gets there first and the body follows it: `ShadeOutline.take(…, ahead)` draws the shadow a tick or two further on in the gesture |
| Overgrowth | 51 | a gardener with a tree's back | the **feet**, which stay put, then the hips, the back, the arm, and the hand last of all | loose, weight on one leg, moving a little as if there were wind. Seeds go underarm from the hip; a vine is a long lean out through the open hand, and the pull comes from the back; a dodge goes over like a branch, waits one beat and comes back faster; picking closes both hands and pulls up to the chest, head back |
| Entropy | 56 | somebody with all the time there is; the hand always open | the **weight** coming over the arm, never the arm by itself | loose and a little stooped, palms out → the hand arrives, and stays a moment too long → lifted off, never pulled. The knock is short and from close; the lean puts everything behind straight arms; only the dodge is quick |
| Space-Time (reworked) | 32 | somebody with all the time in the world, who spends none of it | a **half step**, the foot under the hand, the whole side turned with it | very straight, one thumb on the other wrist → one exact movement, there within two ticks, no wind-up at all → stopped dead, the arm still out, while the world does the moving. The take is two fingers with no push in them; the turn bows the head over something small being wound; the hold draws both fists in, shaking, then dead still; the sword goes hips, arm, edge, and is put away slower than it was drawn |
| Duplication | 59 | somebody always working with somebody else, who knows exactly where they are | the **shoulder** that leaves first, then the hip; the hand that is already where the other one's will be | easy, weight on one foot, the ones folded in on the other → everybody winds up on one count, big enough to be read from behind, and lands it together → hands still on somebody: pushing off them, holding on, waiting to be taken. The fold is side-on, arms in, chin down, flat before it is home |
| Mirage | 35 | a storyteller, or a card player: open hands, and you are watching the wrong one | the **open hand**, and the head going somewhere else | weight on one leg, hands easy → the arm goes wide and the chest follows it (the show), the head snaps to where the thing isn't (the look), or both hands close round something that isn't there and the whole back takes its weight (the mime) → a breath with the arms wide, and a clap: the only sharp thing it does. Never a fist but round the handle of a hammer nobody has |

Volume Two's scenes have bodies of their own (`reborn/RebornMotion`, `client/RebornPoses`): ordinary people straining, not
a power's style. Copy how they strain, and how a body gives and comes back under a load, from there.

## Contrast between similar powers

Check each pair side by side in one strip. If the silhouettes match, one of them has lost its identity.

| Pair | What must look different |
| --- | --- |
| Aurora and Heavyweight (both haul) | Aurora sits **back and away** from what she draws, light on the hand; Heavyweight goes **under** it, back flat, and it ends on the body |
| Sunborn and Redshift (both strike side-on) | A gunslinger is **still** at the instant of the shot and takes the recoil; a skater **never is**, until the stop |
| Worldwalking and Shade (both reach low) | The duelist's line **ends at the edge**, long and held; the puppeteer's hand **stops** and the shadow's goes on |
| Overgrowth and Entropy (both open-handed) | Overgrowth **pulls**, from the back, up to the chest; Entropy **never pulls**: it arrives, stays, is lifted off |
| Shade and Entropy (both quiet) | Shade is **low**, eyes on the ground, one sharp flick; Entropy is **upright**, stooped, slow, eyes on its hand |
| Heavyweight and Entropy (both lean in) | Heavyweight drives **one shoulder** from the back foot; Entropy leans on **two straight arms** with the head down |
| Mirage and Aurora (both open their arms) | Aurora's arms **carry weight**, and she sits back from it; Mirage's **weigh nothing**, and the head looks away from the hand |
| Space-Time and Entropy (both a touch, both unhurried) | Space-Time is **upright**, side-on, and is there at once; Entropy leans its weight in slowly and stays too long |
| Space-Time and Redshift (both gone before you see it) | Redshift's body is **still travelling** when the picture stops; Space-Time's never was: it is standing, finished |
| Redshift's and Overgrowth's dodges | Redshift is **already gone**, tipped and turned; Overgrowth **bends where it stands** and comes back |
| Aurora's and Sunborn's kicks | each has its own legs: the crescent goes low across and up and out along its own arc. A borrowed kick made two powers look the same |

## What every power shares

These belong to the rig, not to one power, so make each of them once:

- **A refused move** (no stamina or on cooldown): a small failed start, then back, matching the HUD's flash. Ask the
  user before adding it.
- **A heavy landing after a power's leap or fall:** the hips drop and take the weight, the head dips a beat late, and
  one hand touches down only for the heaviest.
- **The end of a held power:** weight comes back over both feet and the breath lets go. Let it fade as soon as the
  player moves or acts.
- **What a power costs shows in posture** (Entropy greys, stiffens and goes down on a knee) before it shows as trembling.
- **The awakening** is its own held gesture: a charge in which it takes hold of them, and a release in which they take hold
  of it, until `<Power>Motion.AWAKENED`.
