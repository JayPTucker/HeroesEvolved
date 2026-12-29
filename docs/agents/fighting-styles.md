# Fighting styles: notes for agents

The shared melee engine (`combat/FightingStyles`, `combat/ComboStyle`, `combat/StyleHits`, `render/FightingStylePoseRenderer`)
and how a style is made on it. What the player sees: [fighting-styles.md](../fighting-styles.md).

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md).

## The bar: 2.0's ten styles

**A style is the power's own rule, done with the hands.** None of 2.0's is a set of punches in the power's colours; each
could belong to nobody else, and each has one sentence that decides every move in it. Start the next one from these, never
from the old world's styles.

| Style | Its sentence | Class |
| --- | --- | --- |
| Lodestone (Aurora) | the lead hand draws a foe onto the rear one; the field does the moving | `aurora/LodestoneStyle` |
| Sunshot (Sunborn) | a gunslinger: hand after hand from the hip, then both; whoever strikes the afterimage is shot by it | `sunborn/SunshotStyle` |
| Shard style (Worldwalking) | a swordsman's footwork with the shards as the sword; the dodge is coming apart | `worldwalking/ShardStyle` |
| Passing style (Redshift) | every strike goes past; they never stand in front of anybody | `redshift/PassingStyle` |
| Grappler style (Heavyweight) | every strike ends with your hands on somebody; loaded, it is fought with what you carry | `heavyweight/GrapplerStyle` |
| Shadowboxing (Shade) | you box with their shadow; the fist stops short and the head snaps round | `shade/ShadowboxingStyle` |
| Willow style (Overgrowth) | it bends, waits, and comes back; the feet stay where they were put | `overgrowth/WillowStyle` |
| Open Hand (Entropy) | every strike is a touch, never a fist; it steps toward the blade | `entropy/OpenHandStyle` |
| Tag (Duplication) | every blow is handed on: nobody throws two in a row, and there is one more of them for each | `duplication/TagStyle` |
| Misdirection (Mirage) | every blow comes with something that isn't there; the eye goes one way and the hand the other | `mirage/MisdirectionStyle` |
| A Second Early (Space-Time, reworked) | no wind-up and no follow-through; every strike takes a second, and the last one ends them all | `time/TimeCombat` |

What they share, and a new one needs:

- **Three strikes that are one movement:** each starts where the last one left the body. The finisher changes where the
  foe is (thrown off, on their back at your feet, off the ground), so the next move has something to do.
- **The low move is another idea,** not the same strike lower.
- **The dodge is the rule again:** Redshift was already a step away, Heavyweight goes down beneath the blow, Shade drops
  into the shadow, Entropy steps in along the arm, Mirage had more ground there than they thought. It often leaves something behind (an afterimage, a burr).
- **The counter answers whoever swung, out of the shape the dodge left the body in.** Willow's comes out of the bend
  still in the back.
- **It meets the kit.** Grappler fights with the load; a finisher of Open Hand leaves a print; right after a Sway every
  core move is aimed at whoever was dodged.
- **Its own gestures,** all of them, on the rig: strikes, low, every direction of the dodge, the counter. Never another
  power's kick ([power-movement.md](../../.claude/skills/minecraft-animation/references/power-movement.md)).

## The engine

- **A new style is one class.** Extend `combat/ComboStyle` (or, for something it can't hold, implement
  `FightingStyles.Style`: `owns`, `strike`, `dodge`, `counter`, `tick`, `forget`, `clear`), add it to
  `FightingStyles.STYLES`, and add the power to `FightingStyleClient.STYLED`. Input, payload, client settings, evasion,
  fall cushions and cleanup on death, logout and dimension change come for free.
- **A style is only its moves.** `combat/ComboStyle` holds the combo (lead, rear, a finisher from level 2, crouch for
  the low move), the dodges (back is the special one from level 2), the counter that loads the next strike and marks the
  attacker, costs, cooldowns and the tired message. A subclass writes `throwMove`, `dodgeMove` and `onCounter`, and can
  override `tickFighter` (lingering things), `evadeTicks` (0 for a style that doesn't dodge) and `canFight`. The fighter
  keeps a one-second `trail`, a `stack` (a combo that grows heavier) and `banked` damage.
- **One helper class for hitting.** `combat/StyleHits` aims (`aimed`, `firstInTube`, `foes`), hurts (`hurt` resets
  `invulnerableTime` so a three-blow jab lands three times, and guards against re-entry), shoves with knockback
  resistance respected (`shove`, `away`), and places hands and chests (`hand`, `chest`). `blink` teleports with
  `absMoveTo` too, so FakePlayers move in tests.
- **Moves without keys.** An empty-handed left click (`InputEvent.InteractionKeyMappingTriggered`, cancelled when the
  crosshair isn't on a block) and the Movement key (Left Alt, `ModKeyMappings.MOVEMENT`) held with A, D or S
  (`client/KeyChord`, read in `ClientTickEvent`; it fires as the two come together, in either order) send
  `FightingStylePayload`. The server routes it through `PossessionService.actionActor` to the actor's style, which picks
  the move, pays for it and times it. Both can be switched off in `ClientVisualSettings` (`fightingStyleStrikes`,
  `fightingStyleDodges`).
- **The lunge is the dodge thrown forward (Trello #252).** `Dodge.FORWARD` (Movement + Forward, the chord's fourth key)
  runs each style's own dodge with the forward vector, so a new style gets one for free; a style whose dodge doesn't
  move dashes on `FORWARD` itself. Its cooldown is kept in one place, `FightingStyles.dodge` (`LUNGE_READY`,
  `lungeCooldown`: the balance row `style_<power>_lunge` times a level factor), on top of the style's own dodge
  cooldown, because a gap-closer with evasion must not come every 0.9 s at Level 1.
- **A click that can't strike still punches.** The payload carries the crosshair's entity; when a style's `strike`
  returns -1 (no stamina, power switched off), `FightingStyles.strikeInput` does a plain `player.attack`. A cancelled
  click must never leave a player swinging at nothing.
- **A held item stops a strike only if it is a weapon or tool (`combat/Fists`).** Styles used to need an empty hand, so
  a block, food or a torch in hand silently turned every click back into a punch. `Fists.blocksStrikes(stack)` is the
  one rule, asked by the client click (`FightingStyleClient`), `strikeInput`, `FightingStyles.handsFree` (which every
  `strike` asks) and the Guide's hint: tiered tools and swords, tridents, maces, bows and crossbows, the
  `c:tools/melee_weapon`, `ranged_weapon` and `mining_tool` tags, anything with an attack-damage modifier, a TaCZ gun,
  and our tag `#heroesevolved:blocks_style_strikes`. Never test `getMainHandItem().isEmpty()` for a style again.
  `handsFree` also passes anything while the power fights through its owner on its own (`Surge.active`): every new
  player wakes holding Guynorman's photo, and the awakening surge once threw nothing for powers woken with it in hand.
- **Fists up: the hands draw empty while fighting.** The poses were drawn for bare hands, so a strike or dodge
  (`strikeInput`, `dodge`, the surge) calls `Fists.raise`, which sends `FistsPayload` to the player and everyone
  tracking them for `Fists.HOLD` ticks (the combo window plus 12, resent only near its end). While `network/ClientFists`
  says so, a `Fists.stowed` item (not a weapon, not a shield) is not drawn: in third person (`FistsHandItemMixin` on
  `ItemInHandLayer`, `FistsArmPoseMixin` drops vanilla's lifted `ITEM` arm), and in first person
  (`FistsFirstPersonMixin` draws vanilla's bare arm between strikes). `client/FistsClient` calls `itemUsed` as the fists
  come down, so the item rises back into view. The item never leaves its slot. Photograph it with
  `fighting-preview.init.gradle -Pinput -Pheld=minecraft:torch -Ponly=cryokinesis`.
- **A combo is three numbers.** The next step, the last strike's time and when the next is allowed (`Fighter`). A click
  within `COMBO_WINDOW` carries on; the client also throttles so mashing doesn't flood the server.
- **A fighter waits on their own clock.** Gaps, combo windows, dodge cooldowns, loaded counters and every `StyleMotion`
  window go through `PlayerTimeSlow.stretch(player, ticks)`, and dashes age by the player's rate, so a fighter caught in
  slowed time strikes and dodges at the field's rate ([powers/time.md](powers/time.md)). A new timer does too; never
  `now + ticks` alone.
- **Dodges with evasion.** `StyleMotion.evade(player, ticks)` opens an evasion window; `FightingStyles` cancels blows
  with an entity source in `LivingIncomingDamageEvent` (HIGH priority, before the power's immunities) and calls the
  style's `counter(player, source)` for the first one. Never evade `BYPASSES_INVULNERABILITY`.
- **Keep the owner, not their id.** Anything a style leaves behind (an afterimage, a seam) holds the `ServerPlayer`, not
  a UUID looked up in the player list: game-test players (and other mods' fake players) aren't in the list.
- **Mimicry fights too.** `FightingStyles.of(player)` is the style of whoever an empath is being (their own, `mimicry/SameAsYou`, when they're themselves), and
  `FightingStyles.fights(player, style)` is the ownership check every style uses, so a borrowed style works with no
  per-style code. The client's `FightingStyleClient` does the same with `ClientMimicMemory`.
- **Strikes never place blocks.** Thrown many times a second they would grief; only the kit's casts change the world.
- **Cross-power rules live where the damage is dealt,** one line each, at the one place each power hurts things
  ([power-interactions.md](power-interactions.md)).
- **A helper name can shadow the base class.** A style's own cost first called `pay(p, 1)` resolved to
  `ComboStyle.pay(player, int)` (stamina) and silently cost stamina instead. Name a style's own costs differently.

## Moving the fighter

- **Ground dashes are re-sent each tick.** One velocity packet on the ground is eaten by friction within two ticks;
  `StyleMotion.dash` re-sends the push for its push ticks, working out the hop's fall the client's way (`(vy - .08) *
  .98`), and stops on `horizontalCollision`. A flip is an `impulse` (pushed once, then flies). A power that steers its
  own flight skips steering during a dodge, or cruise overwrites the dash.
- **A skid** is `StyleMotion.skid(player, push, ticks)`: it throws the real body and eases the push off as a cube, so
  most of the ground goes in the first ticks and the rest is a short slide; `skidReach(ticks)` turns a distance into a
  push. Players dislike a dodge that teleports when the power isn't about teleporting.
- **A push along the ground must press down, the first one too.** `onGround` is only true after a move with some fall in
  it, so a level push (`y = 0`) puts a standing body "in the air" for a tick, and whatever asks `onGround` that tick
  gets the wrong answer. The skid's first push was level, and on water more than half of a speedster's dodges fell in.
  It hid because the second push, one server tick later, usually covered it: whether the client ticks **between** two
  pushes depends only on when in its tick the key went down. So test a pushed move at every phase of the tick
  (`SpeedWaterPreview.skids` sends the dodge 0 to 40 ms late), not once, and in a game test move the body on the first
  push alone (`aSkidsVeryFirstPushKeepsTheRunnersFeetOnTheWater`).
- **A brace instead of a dodge.** `StyleMotion.brace(player, ticks)` and the style's `braced(player, source, amount)`
  reduce a blow rather than cancel it; `FightingStyles.incoming` checks the brace before evasion. It can bank what it
  took and call `counter` for the first blow (tracked in the fighter's `banked`). Use it for any style whose defence is
  standing firm: Heavyweight, past four weights, leans in and takes half.
- **A dash is a move, not a crash: hold ragdoll mods off it.** With Ragdoll Reactions installed, every dodge threw the
  player into a physics ragdoll (Barry, December 2026): its Impact trigger ragdolls anyone whose speed jumps or drops
  sharply within three ticks, and a dash goes from standing to over a block a tick at once, then stops dead.
  `StyleMotion.start` (every `dash` and `skid`, dodges and lunges alike) calls `compat/ragdoll/RagdollLink.ownMove` for
  the dash's length plus `StyleMotion.SETTLE_TICKS` (15, for the hop's fall, the slide and the landing). A new fast move
  that doesn't go through `StyleMotion` and throws a player on the ground should call `RagdollLink.ownMove` too.
  Flight's rolls need nothing: it flies with `abilities.flying`, which the mod already skips. Test:
  `FightingStylesGameTests.aDodgeHoldsRagdollReactionsOffUntilItSettles`.
- **A chain of moves starts from where the last one ended,** not from `p.position()`: the server's copy of a real player
  trails a glide by a tick or two ([new-powers.md](new-powers.md)).
- **Turning the whole body.** `render/FightingStylePoseRenderer` rotates the model in `RenderPlayerEvent.Pre` about the
  hip, in the body's yaw frame, keyed off the gesture and its age. Keep it for spins and flips; every lean, fold and
  planted foot is the [animation skill's](../../.claude/skills/minecraft-animation/SKILL.md) rig. The camera never
  turns.

## Drawing it

- **A strike is drawn with the power's own things,** at fighting range, on the body it hits. A stroke that is too thin
  to read there is the wrong thing to draw: use the hand, the load, the shadow, the cane.
- **What the player leaves behind is the player:** their skin, armour and pose, frozen where they were
  ([kit-design.md](kit-design.md), "Drawing it").
- **Place the effect on the hand that threw it,** lead or rear, in third and first person, from `BodyAnchors`.

## Checking

- **Photographs:** `tools/new-powers-preview.init.gradle -Ppower=redshift "-Pscenes=k0.*"` shoots a 2.0 power's strikes
  and dodges from the side (`uitest/NewPowersPreview`, scenes `k01-style`, `k02-dodge`; [previews.md](previews.md)).
- **The real keys:** `tools/fighting-preview.init.gradle -Pinput` (flag `heroes.preview.fighting`) presses the real
  attack key three times at a pillager and Movement + right, then back + Movement, then Forward + Movement (the lunge,
  which must carry the player over 2.5 blocks), and prints `INPUT <power> ... PASS/FAIL` and `INPUT_RESULT`. Game tests
  call `strike`/`dodge` directly, so only this catches a broken click or dodge key on the client. It knows the old
  world's powers; add an id to `HydroPreview.INPUT_POWERS` to run a 2.0 one through it. Each preview driver needs its
  own flag: two drivers on one flag started two worlds and photographed the dark. The preview's actors have no AI, so
  shoves don't move them; check knockback in game tests.
- `combat/FightingStylesGameTests` covers the engine; each 2.0 power's own tests cover its style. Costs are under
  `fightingStyles` in the common config; damage is reviewed in `tools/balance.py`.
