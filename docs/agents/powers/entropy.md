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
- **A border that goes with someone is painted on the ground too** (`ClientAgedBlocks.ring`, look `RIM`: Nothing Lands). It
  keeps only the blocks the edge is on, takes on and lets go of blocks as its bearer walks, and paints them all every
  tick (about 150). It was a curtain of falling sand first: three rounds of making it thicker only made a bead curtain
  out of it. When an effect in the air looks thin, ask what surface it could be on before adding more of it.

## How their body moves

`EntropyMotion` bends all 56 gestures; arms in `client/EntropyPoses`. The hand is always open, and nothing is hurried but
the dodge. Four families: **the touch** (the arm goes out at its own pace, the weight comes over it, it stays a moment too
long, and is lifted off, never pulled), **the slip** (one shoulder turned in, the head under the arm), **the knock**
(short, from close, the hips and the heel of the hand) and **the lean** (head down, arms straight, everything going
forward). What it costs is a fifth: they stiffen, sag and go down on a knee.

## Reusable patterns

- **To change how any mob looks, repaint its own texture over its own model.** `AgedSkin` reads the texture a renderer
  really uses, asks `BodyMap` where each pixel sits on the standing body, and paints only the pixels the edge has passed;
  `AgeLayer` draws that with the parent model in whatever pose it is in. It works on every mob there is, modded ones too,
  with nothing written per mob. A layer that knew about "arms" and "legs" would have needed a table.
- **Armour and held things need another render type than the body.** Armour is drawn pushed a hair toward the camera
  (`armorCutoutNoCull`), so `entityTranslucent` over it loses the depth test and never shows, with no error. Draw over
  something with the type it was drawn with (`AgedSkin.over`).
- **An "old" colour must keep the base's lights and darks.** The first one mapped everything to one brown with evenly
  sprinkled dark pixels: a face went blank and every mob looked like a spotted potato. `Ageing.old` now stretches the
  base's own light over the brown range, and dark spots only come where the blotch noise is already dark.
- **Never put roll in a first-person arm** (rig.md says so; `FirstHand.AHEAD` still had it): at that pitch it swings the
  arm 56 degrees sideways. `EntropyPoses` has its own `AHEAD` and `HIP` with none.
- **A texture-atlas event is a mod-bus event.** A listener for `TextureAtlasStitchedEvent` on the common bus throws the
  first time its class loads, which for `AgedTiles` was the first time anyone aged a block. No test sees that: a
  client-only class has to be photographed once.
- **Names for textures made while playing are used again** (`AgedSkin.name` / `release`): the game keeps every render
  type it was ever asked for, one per name, for good.
- **A body that turns to ash hides vanilla's death.** `AshBodies.hides` leaves the dying mob undrawn and `AshPoofMixin`
  stops its white puff; both ask the same list.
- **A villager's and a player's clothes are drawn apart from the body.** They go through the shared
  `RenderLayer.renderColoredCutoutModel`, so ageing the body alone left a clean coat on it: `AgedClothesMixin` ages both.
- **The light inside a solid block is nothing.** Rubble, chips and flakes that start in a wall came out black.
  `EntropyShapes.light` asks the brightest neighbour when the spot is inside one. Leaf textures are grey until tinted:
  a burst of leaves is drawn in the power's own dead-leaf colours, never cut out of the texture.
- **Painted ground is one shape, not many.** A ring laid in stages, or a line of footprints, drew the bright edge round
  every block of it. `ClientAgedBlocks` treats neighbouring patches as one (`joins`, `covered`), hides paint whose block
  has gone, and takes a Super's paint back as a moving edge (`sweeps`).
- **A thrown thing has to stop itself.** The server's hit reaches the client a couple of ticks late, so the clump flew on
  through whoever it hit. The drawing now stops at the first body it meets (`EntropyArt.meets`).
- **To let friends see and shoot through a wall that is still there,** send them another block in its place: a
  `BARRIER` (nothing drawn, still solid), and the real one when it's over (`EntropyNodes.Paper`). A half-clear picture
  over the real block shows nothing but the block. Jade has to be told what it really is.
- **A blow that starts a combo must not send them away.** `StyleHits.hurt` brings vanilla's knockback, so the first palm
  threw them out of reach of the second; `OpenHandStyle` puts their motion back, and only the last one pushes.
- **For the photographs:** stop the last scene's Super (`Ultimates.stop`), clear its set pieces, and melt temporary blocks
  first, or they carry on in the next scene; and `walk` only works from tick 0 on.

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
