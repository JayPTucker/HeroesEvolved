# Mirage: notes for agents

Lies that come true if they are believed, and come apart if they are touched (`mirage/`; art in
`client/effects/setpiece/Mirage*` and `LieSkin`). A herder: foes keep away from what frightens them, so it decides where
they can go. Built December 24, 2026, on the kit Aurora set up. What the player sees: [mirage.md](../../mirage.md). What it
shares: [new-powers.md](../new-powers.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## Where things are

| Part | Class |
| --- | --- |
| Keys, damage, what each press does | `MirageService` |
| One thing that isn't there: place, owner, belief (0 to 3), age, how it ends | `Lie`; its kinds are `MirageGeometry.Shape` |
| Every lie that is out, what touches it, who is sent what | `Lies` |
| **Who believes what: the one question** | `Belief` |
| What each lie does while it is true, for one blow | `Truths` |
| What being fooled does to a body | `Balance` |
| What a creature does about a lie it believes; who has been set on whom | `GiveGround`, `Quarrel` |
| Shimmers, Heatstroke, Only Light | `Shimmers` (a `Reserve`), `Heatstroke` |
| The five core moves | `CryWolf`, `ComeTrue`, `FalseFront` (with `Picture`), `Turncoat`, `TallTale` |
| The tree | `MirageSkills` (its keys), `MirageNodes`, `Buildings` (Spitting Image, Vacant Lot), `FloorIsLava`, `FataMorgana` |
| Supers | `MirageUltimates` |
| Fists, Just Out of Reach, Just in Reach | `MisdirectionStyle` |
| Don't Look Down, Stairs, In your footsteps, Here All Along | `AirPath` (both sides), `AirWalk`, `HereAllAlong`, `client/ClientAirWalk` |
| Hidden techniques | `MirageFinds` |
| The other new powers | `MirageReactions` |
| Every reach and tick both sides read | `MirageGeometry` |
| The console's row | `MirageAdmin` |

## Nothing is ever there

- **A lie is not an entity and never a block.** It is a `Lie` on the server and a `ClientLies.Told` on each client, sent by
  `LiePayload`: nothing to save, push, target, count or leave behind after a crash. The design wanted unsaved entities;
  this needs no hitbox rules, no Jade exception and no cleaning up.
- **The server decides who is told it's a lie.** Only the owner and their allies get `LiePayload.OURS`; a foe's client is
  sent the same picture with nothing to say so. While the heat is on, the owner stops getting it, too.
- **Ask `Belief`, nowhere else.** Bosses, wolves going by smell, rain, the dark, mist, "fool me once" and a foe worn out by
  Entropy are all branches there.
- **Come True is one hit times the steps,** never three hits: the hurt timer would eat two. It is the owner's own damage, so
  PvP, claims, teams and boss locks all count.
- **`GiveGround` is a goal, added to a creature the first time it sees a lie.** It never moves a mob by hand. With nowhere
  to go the creature is cornered, and 30 ticks later strikes the nearest lie.
- **False walls are two mixins,** both for believers only: `FalseFrontPathMixin` (their cells count as blocked) and
  `FalseFrontSightMixin`. The few things that really stop a body are in `LieSolids`, asked by `LieCollisionMixin`.
- **A vacant lot is told to strangers as air and grass.** Their clients are sent other blocks for a minute; the world is
  not touched.
- **Never draw a person.** Every copy of somebody is Duplication's. Turncoat's false blow is one arm on the body it
  belongs to.

## The look: six rules

They are at the top of `MirageShapes`. In short: sand is a lie nobody believes, rose is belief, dawn (pale lilac) is the
nothing underneath; a lie is cut in level slices that slide in, settle from the feet up and part when it's found out; its
own side sees it stand in a pool of sky; it has no shadow until it's true; nothing false glows but its cuts; the body
points the wrong way. **Never let the three colours sit side by side as even stripes:** that is a flag.

- `MirageShapes.stand` says how each slice stands now, and `cut` draws boxes cut that way. `LieSkin` does the same to the
  game's own models and blocks by cutting every face as it is drawn (`Knife`), so a wolf has its own coat and a wall is
  made of the stone beside it.
- `MirageBody` draws what lasts (every lie, the Mirage's own slices, the ground in the air); `MirageArt` draws the moments.
- Photograph both sides of everything: scenes `n01` to `n03` of `-Ppower=mirage` show another Mirage's lies.

## How their body moves

`MirageMotion` bends every gesture; arms in `client/MiragePoses`. Four families: **the show** (one arm goes wide, the palm
turns up, the chest follows), **the look** (the head goes where the thing isn't), **the mime** (hands round something that
isn't there, with the whole back feeling its weight) and **the clap** (wide, a breath, together: the only sharp thing it
does). Never a fist, except round the handle of a hammer nobody has.

## Reusable patterns

- **Cut a real model without knowing anything about it.** Hand the renderer a `VertexConsumer` that collects each quad,
  cuts it at level heights and passes the pieces on, moved sideways (`LieSkin.Knife`). It works on any mob, player or
  block, with its own texture, and can lay the same thing upside down in a pool.
- **The cut edges of something see-through must not go in the glow pass.** Every slice of a false wall added its lid to the
  one behind it and the wall burned white. They are drawn as colour in the soft pass now, with a tenth of it as glow
  (`MirageShapes.cut`, `glass`).
- **What can be touched must be where it is drawn.** The giant's open hand hangs overhead until it is believed, but its touch
  box was on the ground, so whoever stood under it "found it out" at once. `MirageGeometry.hangs` is read by both now.
- **`Cast.stands` only remembers a piece so it can be ended early.** It doesn't send it: call `show` as well (Cock Crow ran
  for ten seconds with no dawn until it was photographed).
- **A piece of the world to draw somewhere else** (`OldLandView.model`) is hung by its snapshot's own corner, so give that
  snapshot `BlockPos.ZERO` as its origin. With the real corner, Fata Morgana's town was drawn hundreds of blocks away.
- **Give a lie room before it arrives.** The awakening's wall came up in the middle of the crowd, so the crowd found it out
  before anybody had seen it. `MirageWakes.room` moves them to their side of it first, `Lie.staged` keeps hands and shots
  off it until the scene lets go, and both shots are set square to the wall, or the camera ends up behind it.
- **Tests:** the arena's lid stops the sky, sight and anything that flies in. `StructureUtils.removeBarriers` opens it. A
  foe that is off balance is HELD, and a held foe's blows don't land: use a second foe for the next question. Awakening
  tests should look at what the *scene* did: the body fights on by itself for a moment afterwards (`intro/Surge`).

## Defaults waiting for the user

Built as the design suggested, and listed in the player's page under "Still to decide". Chosen here: all damage and costs;
Haystack at Level 1 and Out of Nowhere at Level 3 (the design had them the other way round, before there was a front to
strike from); every line of text; and all the sounds (made by `tools/generate-power-audio.py mirage`, not listened to).

## With the other nine

`MirageReactions` holds all of it. Four times a second it looks at what stands near each lie; the rest is asked from the
other power's own move. The first time, both are told by name (`Together.found`).

| With | Name | Where |
| --- | --- | --- |
| Aurora | Too Many Shadows | `lit`: her Curtain or her Storm over a lie gives it a shadow (`aurora/AuroraNodes.lights`) |
| Shade | Borrowed Shadow | `lit`: a friend's Shade within 7 blocks does the same |
| Sunborn | Drink It In | `drunk`: a foe's Sun Shield ends it and is fed. Beams are no projectiles, so they pass |
| Worldwalking | Not There | nothing to do: a seam draws the place without it. `seams` only tells them |
| Redshift | Run With It | `road`: a wolf told on a friend's road runs to its end and is believed there |
| Heavyweight | Find the Lady | `thrown`, asked by `heavyweight/Throws` |
| Overgrowth | Mind the Thorns | `fooled`: whoever walked through a false front meets the hedge behind it (`overgrowth/Garden.hedged`) |
| Entropy | Too Tired to Doubt | a branch of `Belief.rate` (`entropy/EntropyService.worn`) |
| Duplication | Ask Anybody | `leant`: one of a friend's within a step of a lie (`duplication/Selves.whose`), and it is believed at once |
