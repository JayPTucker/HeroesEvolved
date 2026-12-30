# Regeneration: notes for agents

What the player sees: [regeneration.md](../../regeneration.md). Part of the notes for coding agents: start at
[AGENTS.md](../../../AGENTS.md).

## The rework of December 28, 2026 (read this first)

The power was made again on 2.0's kit: one rule (what breaks you grows back ready for it, part by part), six presses a move, its brawling
style on that rule, hidden techniques and a compass tree. The design and its reasons are
[regeneration-rework.md](../../regeneration-rework.md). Action and node ids were kept. It is still an **old world power**
([1.0-powers.md](../1.0-powers.md)): `newpower/Remade` lists it, and it climbs to Level 20 with three branches (Adaptation, Martyr,
Recovery). Regrowth, the number from 0 to 100, is gone: the body is the bar.

| What | Where |
| --- | --- |
| **The rule:** kinds, parts, what hurt them, when it shuts and sheds | `regeneration/Growth` (the five kinds, `of(DamageSource)`), `Growths` (a `Reserve`: `wound`, `grow`, `guard`, `shed`, Every Scar) |
| Every number | `RegenGeometry` |
| The five moves by press | `RegenMoves.press` to `Mends`, `Gifts`, `Strikes`, `Bonds` (and `InHarmsWay`), `Lives` |
| What a blow is made of | `RegenMoves.blow`, the one place for keys, style, thrown bits and lent growths |
| The damage hooks | `RegenBody.incoming` (guards, bonds, braces) and `hurt` (what really got through opens a part) |
| Going down | `BodyService` (the lying there, limbs, giving up) and `Recovery` (how long, what they get up made of, Martyr, Second Wind) |
| The tree, hidden techniques, two friends | `RegenSkills`, `RegenHidden`, `Partners` |
| The style, the Signature, the Ultimates | `RegenStyle`, `LastOneStanding`, `RegenUltimates` |
| Who sees what's grown on whom | `SeenGrowths`, `GrowthPayload` |
| Drawing | `client/GrowthModel` (the boxes), `client/GrowthLayer` (on a player, first person too), `client/RegrowthLayer` (a limb coming back), `setpiece/RegenArt` |
| The body | `RegenMotion` (waist, neck), `client/RegenPoses` (arms, legs in the air) |
| Tree page, admin | `gui/RegenCompass`, `RegenAdmin` |
| Pictures | `tools/new-powers-preview.init.gradle -Ppower=regeneration`, scenes in `uitest/RegenScenes` |
| Tests | `RegenReworkGameTests`, `RegenerationGameTests` (going down, limbs), `LastOneStandingGameTests` |

- **The kind comes from damage type tags, never from names** (`Growth.of`). Another mod's damage with no tag is bone. Give our own damage
  types their tags.
- **Ask `Growths`, never add a second guard.** A new thing that ought to toughen them grows a kind on a part; `guard` and `blow` do the rest.
- **A hurt they gave themselves earns nothing** (their own weapon, their own moves), and a wound that has been moved once
  (`RegenerationService.shared`, `takeFor`) is never moved again, or two of them covering each other never end.
- **Growths must be drawn wherever an arm is.** Vanilla's own first-person hand goes through `RenderArmEvent`, but a **gesture's hands are
  drawn by `events/FirstPersonArmEvents`**, which posts no such event: a layer of ours needs a `firstPersonArm` call there too. The first
  build had growths on the idle hand that vanished in every move.
- **A body laid flat is a fifth of a block across,** and the game stops drawing it 13 blocks away. `mixin/LaidFlatBoundsMixin` answers for
  anybody `BodyVisuals.downed`; a friend couldn't be found to be helped up before.
- **A thrown bit is drawn to whoever's in its way when it leaves** (`Mends.Thrown`), or it is seen to go on through them.
- **"They think that did it" is a whole-body fall** in `render/FightingStylePoseRenderer`, not a fold at the waist: a fold with the hips
  let down puts the legs through the floor.

### How their body moves

Somebody who has stopped minding: they put the part forward that can take it, go with the blow, and swing back from much too far. Four
families: the offer (a forearm, a shoulder, a shin), the give (all the way down to the back foot), the knit (drawn in round the wound,
one shudder, and the hand opens), and the swing. The head stays up and looks at them. Nothing's ever held stiff.

## Reusable patterns

- **Reuse a body state the client already draws.** Falling down dead lies the player down by the "downed" flag in `BodyStatePayload`
  (`BodyService.state`); `BodyVisuals` forces the sleeping pose on every client. A server-side `setForcedPose` alone doesn't reach the
  player's own client. Check what else the flag drives (here, only the give-up key, which the server ignores unless they are really down).
- **"Hostile" is not "not a friend".** `ExpansionSkills.hostile` is true for every creature that isn't an ally, cows included. A heal
  that should reach animals and villagers needs a friend rule (`RegenerationService.bonded`), not `!hostile`.
- **What this power leaves is matter, never a ring.** `RegenArt.crown` (blood thrown up off a blow, falling back in drops), `fracture` (bone
  come through, in splinters) and `knit` (threads drawing a wound shut) took the place of its thin gold hoops. A new hit, landing or heal takes
  one of the three.
- **For as long as they're alight there's room on every part.** `Growths.allOver` and `fits` (Walking Bonfire): the usual `grow` drops the
  oldest part when there's no room, so "head to foot" left an arm bare below Power Level 20.
- **A move made running can't ask for steady aim.** `InHarmsWay.aim` takes whoever's under the crosshair, then whoever's nearest to it
  (`RegenMoves.aimFriend`), as every other press on a friend does.
- **Watch which damage type a new hit uses.** Check the power's own `LivingIncomingDamageEvent` hooks before picking a source.
- **Old effect kinds map onto one new piece.** `RegenerationEffects` draws nothing itself: each old `AbilityEffectPayload.Kind` becomes a
  `Piece.REGEN_FX` played locally with `SetPieceClient.play`, the kind's ordinal in the seed's high bits. Cryokinesis does the same with
  `CRYO_FX`; copy it when a power's old kinds must keep working but should look new.
- **One render type at a time from a `MultiBufferSource`.** Asking it for a second render type ends the first one's batch, so writing to
  the first again throws "Not building!". Draw every solid strip, then fetch the additive buffer and draw every halo.
- **A stand that banks blows needs a testable entry point.** `LastOneStanding.braced(player, amount)` is what the damage hook calls;
  fake players in game tests don't reliably go through the event.
- **Redirecting a blow** (`InHarmsWay`): the hook is at **LOW** priority on purpose, after a dodge (`FightingStyles`, HIGH), Stopped Clock
  (HIGHEST) and `MobScaling` (NORMAL), so they take what would really have landed. Only harm with an attacker or a direct entity counts (a
  fall stays the friend's), a blow the friend's own hurt cooldown would stop is left alone, and a `taking` counter stops it being
  redirected again.
- **A chain of healing keeps the drawing's schedule** (`Gifts`, Pass It On): each run is one piece whose scale is its travel in ticks, and
  the friend heals on exactly that tick; the next is chosen on arrival.
