# Entropy: notes for agents

What it touches gets old and goes on getting old after the hand is gone; old things do no harm, and break when they are
hit (`entropy/`; art in `client/effects/setpiece/Entropy*`, the ageing itself in `client/aged/`, `client/ClientAged` and
`client/ClientAgedBlocks`). A duelist with the shortest reach in the mod. Built December 22, 2026, on the kit Aurora set
up. What the player sees: [entropy.md](../../entropy.md). What it shares: [new-powers.md](../new-powers.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## Where things are

| Part | Class |
| --- | --- |
| Keys, damage, what each press does, the synced flags | `EntropyService` |
| Where every edge has got to on every body, and the one question, `Places.old(entity, place)` | `Places`, `Place` (the four, in wire order), `Stuff` (what it is made of: pace and colour), `Wax` |
| The same for ground and walls: what is old, what falls in, holes and ways through, the Worn Road | `Surfaces` |
| Streaks, Gone Grey, giving it away | `Grey` (a `Reserve`) |
| What an old thing no longer does | `EntropyEvents`, `mixin/AgedArmorMixin`, a branch in `Jamming.jammed` |
| The five core moves | `Handprint`, `BareHand`, `GiveWay`, `HandItOn`, `OldGround`, with `GroundSteps` and `Spoils` |
| The tree | `EntropySkills` (its keys), `EntropyNodes`, `TakenApart`, `Handful`, `Remains` (What's Left) |
| Supers | `EntropyUltimates` |
| Three touches, Inside, the counter | `OpenHandStyle` |
| Straight Through, Fingerholds | `GettingAround`, `Fingerholds`, `mixin/FingerholdsMixin` |
| Hidden techniques | `HiddenHands`, `Dust` (Gather Dust) |
| Every reach and tick both sides read | `EntropyGeometry` |
| The console's row | `EntropyAdmin` |

## One edge, one question

- **An edge is a list, not a picture.** `Places.Body` holds how far each of four places has gone (`FRESH`, `GOING`,
  `OLD`, `GONE`), who did it and how long is left. The server sends a body's state when it changes (`AgedPayload`); the
  client runs the same pace from there (`ClientAged`) and works out the pixels. `Surfaces.Patch` is the same for blocks:
  each cell with the tick the edge reaches it (`AgedBlocksPayload`).
- **Ask `Places.old`, never a flag of your own.** The swing, the bow, the shield, armour, sight, the legs and
  `Jamming.jammed` all do. A new thing that should fail when it is old adds one line to `EntropyEvents`.
- **Everything broken by one blow is one hit** (`Places.breaks`), with the sum of the places: four hits in a tick would
  lose three to the hurt timer.
- **A player's item stacks are never touched.** "Snapped" and "fallen off" are states of the wearer with an end tick, at
  most `PLAYER_MOST` (10 s). The item stays in its slot, drawn as gone. `aPlayersThingsOnlyStopAndForTenSeconds` holds it.
- **A monster's gear really goes,** without a drop, unless a player gave it or a story actor needs it.
- **Blocks:** only the look changes until something falls. What falls is taken out through
  `cryo/TemporaryBlocks.hollow`, which puts it back after a crash and never on top of anyone. `Surfaces.ages` is the one
  answer to "may this block be touched": no block entities, beds or claims, and nothing a player from outside the team
  placed. On a server, a block whose placer isn't known is left alone.
- **Never on friends, animals or babies.** Act Your Age is the one exception, for baby zombies.

## The look: five rules

1. **Green is going, brown is ready, grey is done.** The green is a thin edge, never an area.
2. **The effect is the surface.** The thing's own pixels change. No auras, smoke, tendrils, beams or glow.
3. **It starts at the hand.** There is always a print to find, with five fingers.
4. **It sags before it falls.** A tilt, a gap, a pause, then all of it.
5. **Dust comes home.** Every piece that breaks sends a little grey back to the arm that touched it.

## How the ageing is painted

- **Bodies** (`AgedSkin`): a texture the size of the body's own, painted a pixel at a time by how far each pixel is from
  the hand, measured on the model (`BodyMap` finds where every pixel sits). `AgeLayer` lays it over the body, and over
  armour, whose model it draws again. Works for any mob whose model is made of cubes; one that can't be read is tinted.
- **What it holds** (`AgedItems`): the item's own quads, painted the same way (`mixin/AgedItemMixin`).
- **Blocks** (`AgedTiles`): each visible face gets a 16-pixel tile of one shared texture, and is drawn a hair above the
  block. A tile is repainted only while the edge is on it. What never changes about its pixels is kept in `Face.keep`
  until then, and past 260 busy faces each is painted every other tick.
- **Dying to ash** (`AshBodies`): the body is drawn once more with its texture eaten away, and vanilla's own dying body is
  hidden while it plays.
- **The great ones lay their own ground.** Everything Goes, Handful, Good Soil and Ashfall cover hundreds of blocks from
  numbers both sides already have (`EntropyGeometry.fanAt`, `.hand`), so the client lays them (`ClientAgedBlocks.lay`)
  and no list is sent.

## How their body moves

`EntropyMotion` bends all 56 gestures; arms in `client/EntropyPoses`. The hand is always open, and nothing is hurried but
the dodge. Four families: **the touch** (the arm goes out at its own pace, the weight comes over it, it stays a moment too
long, and is lifted off, never pulled), **the slip** (one shoulder turned in, the head under the arm), **the knock**
(short, from close, the hips and the heel of the hand) and **the lean** (head down, arms straight, everything going
forward). What it costs is a fifth: they stiffen, sag and go down on a knee.

@@PATTERNS@@
## Defaults waiting for the user

Built as the design page suggested, and listed there under "Still to decide": no damage by itself; players' gear only
stops, for 10 seconds at most, with no setting; aiming at a place, the chest if at nothing; walls come back after 20
seconds and only Weathering lasts; Gone Grey's 6 seconds Worn; honeycomb on armour; every name. Chosen here: all damage
and costs; what a player loses when a place gives way is halved; streaks go to nothing after Gone Grey; Straight Through
is only for what people made (a log only lying down or stripped); an exile comes back aged only with an Entropy ally
within 32 blocks; every line of text and all the sounds (made by `tools/generate-power-audio.py entropy`, not listened to).

## Waiting for other powers

Built: Aurora (twice the Lodes from rusted iron; rust crosses a magnetized foe), Sunborn (old things crumble in light),
Worldwalking (an exile comes back aged). **Not built, because those classes weren't on this branch:**

| With | What it should do |
| --- | --- |
| Redshift | An edge that touches its road is carried to the end of it |
| Heavyweight | A rotted wall goes over at one push, and a rotted block bursts when it hits |
| Shade | A light you've aged burns low, and throws long shadows |
| Overgrowth | Whatever you've rotted comes up again out of it, ripe |
| Duplication | Rot on one copy is shared out between them all |
| Mirage | Nothing false ever ages; a worn-out foe believes twice as fast |

## Not done

- The awakening is written but nothing in play starts it until the crossing does.
- The flare's last days and newly built towns don't change its pace yet.
- `sunborn/BurningGlass`, `Flash` and `Sunspot` don't dry old things out yet; only what goes through `sunborn/Light` does.
