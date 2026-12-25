# Duplication: notes for agents

There is one of them, in more than one body: what they do they all do, and what happens to any of them happens to them
(`duplication/`; art in `client/effects/setpiece/Dup*`, the figures in `client/PaperFigure`, this screen's side in
`client/DuplicationClient`). A summoner whose summons are the player. Built December 24, 2026, on the kit Aurora set up.
What the player sees: [duplication.md](../../duplication.md). What it shares: [new-powers.md](../new-powers.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## Where things are

| Part | Class |
| --- | --- |
| Keys, damage, what each press does, the synced flags | `DuplicationService` |
| All of one player: the bodies, the hearts, stepping out, folding, falling, changing which one they are in | `Selves` |
| One of them, and what it has been told (`Job`) | `One` |
| What they do because the player did it: blows, shots, digging, building, levers, fishing | `Hands` |
| Where they walk, and the one blow they may throw by themselves | `Feet` |
| Those still folded in, Full House, Beside Yourself | `FullHouse` (a `Reserve`) |
| The five core moves | `StepOut`, `AllTogether`, `ChangePlaces`, `FoldIn`, `Scatter` |
| The tree | `DuplicationSkills` (its keys), `DuplicationNodes`, `ChainReaction`, `Doubling`, `MindElsewhere` |
| Supers | `DuplicationUltimates` |
| Tag: three blows by three of them, Either Side, Caught Between | `TagStyle` |
| Leg-Up, Ladder, Bridge, Leapfrog; the ground a bridge is | `GettingAround`, `PaperSolids`, `mixin/PaperCollisionMixin` |
| Someone at Home | `Homebody` |
| Hidden techniques | `HiddenSelves` |
| What the game asks (blows, items, sleep, thunder) | `DuplicationEvents` |
| What the owner's screen is told: who is who, whose eyes, their hearts | `Told` |
| With the other eight | `Reactions` |
| Every place and tick both sides read | `DupGeometry` |
| The console's row | `DuplicationAdmin` |

## Hearts are one number

- **The player's health is the sum, always.** Each `One.hearts` is a share of it and the body they are in has the rest
  (`Selves.own`). Splitting, folding, healing and Even Shares move hearts and never make any; max health never changes,
  so other mods' hearts and armour go on working. `DuplicationGameTests.whole` adds it up after everything.
- **A body has vanilla health only so that things may hit it.** The blow is worked out as the owner would have taken it,
  taken off the whole, and off that body's share.
- **One sum per foe, on one tick.** The player's own blow is the event. Everyone in reach lands on it, and the foe is dealt
  1 + a half for each one past the first as a single hit: five hits in a tick would lose four to the hurt timer.
- **Down is not dead** while another of them stands within 64 blocks: `LivingDeathEvent` at `HIGH`, skipping
  `BYPASSES_INVULNERABILITY`, so `BossLives` and the death rewind stay below it.
- **Changing which one they are in moves nobody.** Places, hearts, turns, motion and effects are swapped on one tick, two
  ticks after the press, when the paper screen has shut over the view. `ShapeDecoy.lerpTo` jumps anything over 2.5 blocks,
  or the one left behind would be seen gliding across the field. The one they leave stands where they stood if the one
  they took had been posted, and follows if it hadn't.

## Nothing is ever two of anything

- **A body has no inventory.** What it holds and wears is drawn from its owner; arrows, blocks, bait and wear come out of the
  owner's one stack through the owner's own use; what it picks up is `Inventory.add` on the owner; one that falls drops
  nothing. The tests go through a full pack, an empty stack, a falling body, a logout and a change of world.
- **TaCZ's guns aren't copied:** one of them holding a gun only holds it. A gun's magazine lives in the item, and firing
  one stack from five places at once is the one way there would have been more shots than bullets.
- **Fishing copies** roll their own bite and each costs the one rod its wear.

## Crowds are never entities

Full House past their own bodies, Scatter's ring, the Chain, the tide of sixty-four, Pile On and Arm in Arm are **one shape
on a schedule**, in `DupGeometry`: the server asks it whom it touches, each client asks it whom to draw. `DupCrowd` takes
every figure a drawing asks for in the solid pass and draws them together, so sixty-four are one batch, fewer on low
particle settings and none past the edge of the view.

Real bodies are capped for the whole server (48); past that everybody's limit comes down to three, then two, never to one.

## The look: five rules

1. **Every one of them is them.** Real skin, armour and held item, never tinted and never see-through.
2. **Citron goes out, coral comes home, cream is the join.** No other colours. A cream line all round is where they were cut out.
3. **Splitting unfolds and folding shuts.** Flat, hand in hand, and the last fills out. Nothing fades.
4. **Footprints first.** Where one is about to stand, its feet are on the ground before it is.
5. **A blow is a paper fan,** a leaf for each who landed. One colour, lit and shaded; never coral and white in rays.

## Reusable patterns

- **A flat person is the real model with its pose stack squeezed along the way it faces** (`PaperFigure`): 5% for a page,
  growing to whole as it fills out, and drawn again a little larger with its faces inside out in plain cream for the cut
  edge. Use it wherever a player should be a picture of themselves for a moment.
- **A figure that comes home to your own eyes fills the whole view** when it gets there. In first person `PaperFigure` folds
  your own shut inside 1.6 blocks, and their halo goes earlier.
- **Bodies hide what they surround.** Those between the camera and the foe thin to their cut edges
  (`DuplicationClient.thinned`), and their fronts keep a cream outline so nobody walks into one unseen.
- **Bodies without shadows look pasted on.** Vanilla draws a shadow for an entity, not for a drawing, so every solid figure
  asks `DupCrowd.shade` for one, and `VeiledShadowMixin` leaves out the vanilla one under a player who is drawn elsewhere.
- **A move for one person that others perform needs one clock.** `Hands` works a tick behind the owner's own hand, and the
  bodies' arms play the same `ArmPose` through `One.pose` (`PoseCastPayload`), so a new gesture needs nothing for them.
- **Action-bar lines over about 50 letters are cut off at both sides** on a small window. Keep them shorter.
- **Anything that lets somebody bounce must count the bounces.** Scatter's net pushed up whoever came down for as long as it
  lay there, so they hopped for four seconds; now once hard, once softly, then it is ground.
- **Look for the ground from where something was, not from where it is.** `StepOut.ground` looks twelve blocks down. Heave
  throws its foe twenty up, so at the top the bodies were sent to a place in the sky. It now looks from where the foe was lifted.
- **A guard that only weakens a blow lets the arrow through.** Arm in Arm cut an arrow's damage by twelve, and players still saw
  it fly between two linked bodies and hit the one in the middle. Meet a shot on the tick that would carry it through the ring.
- **Test a long throw with a hole in the lid.** A game test's arena is closed six blocks up
  (`DuplicationGameTests.whatIsHeavedUpComesDownOnThem`), and a foe made with `still` true can't be thrown at all.

## How their body moves

`DuplicationMotion` bends every gesture; arms in `client/DuplicationPoses`. Somebody always working with somebody else, who
knows exactly where they are. Four families: **the step out** (shoulder, then hip; the two push off each other), **the blow
in step** (everybody winds up on one count, big enough to be read from behind), **the hand-off** (cupped hands, a bent
back, an offered shoulder) and **the fold** (side-on, arms in, chin down, flat before it is home).

## With the other eight

`Reactions` holds all of it, and the rule is one: what is done to one of them is done to somebody who stands in more than
one place. The other power asks from its own move:

| With | Name | Who asks |
| --- | --- | --- |
| Aurora | One Each | `aurora/Fields.covering`, for whoever no field covers (`Fields.over`) |
| Sunborn | Pass It On | `sunborn/Light.leg`, a branch beside the seam's |
| Worldwalking | Hold My Place | `worldwalking/Walk.start` takes them along; `tick` puts the end off |
| Redshift | Fashionably Late | `Reactions.tick`, twice a second, asks `redshift/Reactions.late` |
| Heavyweight | On Three | `heavyweight/Load.room` |
| Shade | So Many Doors | nothing had to be added; `shade/GoUnder` only tells them |
| Overgrowth | Green Fingers | `Reactions.tick` asks `overgrowth/Finds.lookedAfter` |
| Entropy | Spread Thin | `entropy/Places.pace` |

## Waiting for Mirage

One of them leans on Mirage's false wall, or scratches its false wolf behind the ears, and it is believed at once. It
belongs in `Feet` (somebody posted beside a lie) and `Reactions`.

## Defaults waiting for the user

Every open question on the design page was built as it suggested; they are on [duplication.md](../../duplication.md),
"Still to decide". Chosen here: all damage and costs; Scatter's hearts are only spent when a ring opens; the extras of a
Full House take a blow in the place of the bodies as often as there are more of them; Someone at Home takes 2 hearts off
the most they can have until they are home, is found again with sneak and a long hold of Change Places, and only in the
same world; Plus One's other self can't be hurt and mends 2 hearts; every line of text and all the sounds (made by
`tools/generate-power-audio.py duplication`, not listened to).
