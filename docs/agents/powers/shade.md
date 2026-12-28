# Shade: notes for agents

What your shadow touches, you touch, and only lit ground counts as distance (`shade/`; art in
`client/effects/setpiece/Shade*`; the view and the crawl in `client/ClientShade`). Stealth and assassination. Built
December 22, 2026, on the kit Aurora set up. What the player sees: [shade.md](../../shade.md). What it shares:
[new-powers.md](../new-powers.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## Where things are

| Part | Class |
| --- | --- |
| Is this ground dark, which way does a shadow fall, can one get there | `Shadows` (both sides, each with its own cache) |
| Keys, damage, a blow from behind, the synced flags | `ShadeService` (`blow`, `strike`, `unseen`) |
| The shadows they cast: home, out, sliding back, the glow, Turnabout as its surge | `Umbra` (a `Reserve`), `Turnabout`, `Runaway` |
| Lights covered, carried off and set down | `Lights`, `mixin/CoveredLightMixin`; the move is `LightsOut` |
| Ground made dark by day | `Dusk` |
| The other moves | `Underhand`, `GoUnder`, `StayPut`, `HandShadows` |
| Lying flat: the state, and the mover that climbs walls and ceilings | `Under`, `Crawl`; `client/ClientShade` moves the local player |
| What a body has had done to it, for the client | `Marks` (gripped, blind, parted, sheltered, doubled) |
| The skills, the hidden techniques, what other powers' light does to it | `ShadeNodes`, `ShadeSkills`, `Scout` (Go On Ahead) |
| Signatures and Supers | `LowSun`, `CutLoose`, `ShadeUltimates` |
| Jab, cross, their own shadow; Duck; the counter | `ShadowboxingStyle` |
| Every reach and tick both sides read | `ShadeGeometry` |
| The tree with the lamp for a pointer | `gui/LampCompass` (a `CompassTree` theme) |
| Admin row | `ShadeAdmin` |

## One place looks at light: `Shadows`

- **Sky light is no help** (15 under open sky and 14 beside a wall at noon). One ray goes from the ground toward the sun
  or, after dusk, the moon; lit means it gets out, or block light is 8 or more. Rain halves what lit ground costs.
- **Lamps: climb the light, don't search for the block.** Block light grows by one a block toward its lamp, so stepping
  to the brightest neighbour ends at the lamp itself. The design's shortcut (the difference across the six neighbours)
  gave a direction but no height, and near a wall it pointed at the wall.
- **What nobody can see throws no shadow.** The ray skips every block whose `RenderShape` is INVISIBLE. Before that a
  barrier roof (every game-test arena has one) made it night underneath.
- **By moonlight bodies lie apart though the ground between is dark.** `Down the Line` asked only whether two shadows
  overlap, and stopped at the first foe on every moonlit night. Ask `Shadows.walk(...).lit()` for "is it all one shadow".
- Both sides answer from a cache a few ticks old. Whatever changes light or time at once must call `Shadows.changed(level)`.

## Lights are never touched

- **No block changes.** `Lights` keeps positions in the level's saved data with the tick each opens; the light engine is
  told 0 there. NeoForge asks `BlockState.getLightEmission(level, pos)` through an interface default, which a mixin can't
  inject into, so `CoveredLightMixin` adds the same method on the state class itself. Everything that asks how bright a
  block is goes through it, on any thread; with nothing covered it costs one read of a flag.
- **The client must hear of it before it works its light out again** (`ShadeLightPayload`), or the two sides disagree until
  the chunk is sent again.
- `Lights.made` is what stops natural spawning in a dark somebody made. `Lights.coverable` refuses beacons, portals, story
  blocks and protected ground.

## Being under

- A state (`Under.State`) with a mode: dropping, flat, riding, on a dash, rising. The hitbox is a flat box, the body and
  its armour are hidden, and only a blow with somebody behind it can hurt them. `Crawl` holds a spot on a block's **face**,
  so a floor, a wall and a ceiling are one surface to it.
- **The local player moves themselves** and says where they have got to (`ShadeCrawlPayload`); the server checks how far, and
  that the spot isn't inside something solid (`Crawl.open`).
- **Riding is a body carried by an entity id.** It follows through teleports and dimensions, and lets go when the host dies
  or is gone for good, not when it unloads.
- **A blow from behind has its own source position.** A shield is checked against `DamageSource.getSourcePosition`, which
  for a player's attack is where the player stands, so "shields face the wrong way" needs a source that says where the hand
  is (`ShadeService.strike`). Copy it for any blow that doesn't come from its owner.
- **A skill that starts another move's cast is held by its own key** (`GoUnder.Go.key`). Follow Me Down first marked Go
  Under's key as down; letting go of Follow Me Down released its own, so everyone stayed under until their breath ran out,
  and the next Underhand read as both keys together. No test named the move, so only the multiplayer check caught it: every
  active node and Super now has a test of its own in `ShadeGameTests`.

## The look: five rules

1. **Ink is your shadow, midnight blue is deep enough to go into, moonlight is the edge that faces the light.**
2. **Flat where it lies, a body where it stands.** On the ground it is as soft as a real shadow. Whatever gets up (a hand, a
   beast, a figure) is round, the light lies on it, and its foot melts into the ground. Never smoke, never an outline.
3. **Hands and people, never blobs.**
4. **Every shadow is a real one,** thrown by the body that casts it, away from the light that is there (`ShadeOutline`).
5. **The shadow moves first,** and the body a moment later.

- **The user on the first look (December 26, 2026):** "Shade's shadows just look really low quality". They were solid navy
  polygons with a cream outline: stickers, and nothing of the ground showed through. On soft but still flat ones: "blend better
  and not look like some 3d / 2d slop". So there are two ways to draw, and nothing of Shade's is a filled polygon now but
  an eye, a mark or a scrap of light.
- **What lies on the ground is a film** (`ShadeFilm`, by way of `ShadeShapes.ink`). The shape is painted into a small picture
  first, its edge blurred by `Ink.soft`, sharp at the feet and wider further out (`fallen`), then laid on the ground as a mesh.
  Blue only in the half light and where it is deep, and moonlight only **inside** the lit side, only when it is doing
  something (`rim`). A picture is never finer than the eye can see from there; a shape that stays the same is painted once (`kept`).
- **What stands is a body** (`ShadeFlesh`): `Bones` (from one end to the other, how thick and how soft at each), painted from where the
  eye is with depth and normals, on the CPU, then laid on a net bent to its front, so a foe in a pair of jaws is behind the
  near teeth and before the far ones. A new shape is a list of bones and `ShadeFlesh.dark`; give `ground` and `melt` and
  its foot comes apart into the ground, and call `seated` for the dark round its foot and the shadow it throws. Without
  those two it floats.
- **Its light is faint and its edge fainter.** A rim at half strength turned fingertips white and a hand by a lamp into
  a beige glove. The rim is for the outer edge only: where the body is thick it is taken back.
- **Bodies cost 1 to 3 ms each** on four slow cores. Bands of a picture are painted on all threads, one out of view isn't
  painted, and a frame that has had 3 ms of them goes coarser (`strain`).
- **See-through things write no depth,** so `ShadeArt.flush` keeps the order: the ground first, then what stands from far
  to near, then any veil, then what shines through one.
- **`ShadeOutline` draws the body once more into nothing** (its own renderer, pose, armour and held things) and keeps the
  corners of each box, so a raised sword is a raised sword and another mod's mob is itself. Up to eight bodies near a
  Shade, once a frame. A renderer that throws is left out for good.
- **`rows` joins overlapping polygons** before anything is filled, so an arm over a body never darkens it twice.

## What the photographs put right

- **Cut the rows at every corner and crossing** (`ShadeShapes.less`, `rows`). A shape filled in rows of fixed height has
  stairs for edges and pinprick cracks between rows; rows that begin and end at the polygon's own corners have neither.
- **A hand folds toward what it is after.** Both finger joints bend toward `dir`, the wrist comes up behind the foe and the
  arm swings over them. Folded the other way, or raised through the foe, it was a feather or a crown (`riser`).
- **What walks home walks on the ground** and stays solid. Shadows sliding back in a straight line went through the air, and
  fading them made them grey (`ShadeArt.home`, `spat`).
- **A dark on the ground by day is hardly blue** (`Ink.blue`). A blue ring round the dusk read as paint; a cloud's shadow has a wide,
  soft edge and the grass in it. Deep blue is for what can be gone into, and for what is black all through.
- **`position_tex`, not `position_tex_color`:** the second throws away whatever is fainter than a tenth, so every soft edge
  ended in a line. Under a shader pack two more things are different: [shaders.md](../shaders.md), "Dark, soft pictures".
- **A flat thing seen along its own plane is a line,** and its maker always looks along it. The beasts have bodies now, but for
  their maker `creature` still turns one a little, about the spot where it bites, so it isn't all back. A crescent turns for
  any eye it stands on edge to (`ShadeShapes.faced`): in first person every blow was a wire down the middle of the view.
- **Anything thrown near the eye fades** (`scrap`): one scrap a hand's width away covered a third of the screen.
- **A held piece must give way to the newest of its kind.** The crocodile's jaw reads the pool's synced `JAWS`, so an old
  piece still alive opened its mouth again, wherever it had been cast, with the next press.
- **A sky drawn over the real one goes on below the horizon,** or a strip of day is left between it and the land (`night`).
- **"Away from them" is no direction when it starts under their feet.** The runaway shadow stood still in open daylight and
  was caught at once; a zero vector normalizes to zero without a word. Give it a way to fall back on (`Runaway.run`).
- **Hands that cover a lamp wrap the block's real shape** (`ShadeBody.lamps`); hands of one size came up inside glowstone.

## How their body moves

`ShadeMotion`, arms in `client/ShadePoses`. Four families: **the stalk** (low, side-on, the head turned to the ground, not
the foe), **the reach** (one long line from the back heel to the fingertips; the hand stops and the shadow's goes on), **the
drop** (no jump and no dive: the knees go) and **the snap** (small and sharp; the big movement is the shadow's).

## Numbers that were moved for balance

Cut Loose's shadow strikes for `1.2 + .25` a tier every 22 ticks, and the style's counter does `.95 + .05` a Level: at their
first numbers the Signature out-damaged a Super. Hand Shadows' cost is `fixed` in `tools/balance.py`, because the fifth
key's band priced one gesture and one beat like a five-second move.

## Rules for whoever builds what comes next

- **Never hand this power to someone who had Invisibility** when the crossing gives the sets out (the plan: nobody gets
  something close to what they had). Nothing hands out a 2.0 power yet, so nothing checks it yet.
- **Keep it ours.** Never let a held foe copy the holder's movements, never raise an army out of fallen foes' shadows, and
  never let a Hand Shadow stay and fight on its own.
- **Players:** no hold over 1.5 seconds, never pulled right under, no blindness over 1 second, nothing taken from a hand.
- **An outline worked out in 3D belongs to `ShadeOutline`,** and light belongs to `Shadows`. The powers that react with it
  later should ask those, not look for lamps themselves.

## Reactions

Built: Sunborn (`Flash`, `Sunspot` and a burning glass call `ShadeNodes.flash`; `Dusk.dims(by, body)` weakens an enemy's beam, never a friend's; a hung flare can
be covered), Aurora (her Curtain calls `ShadeNodes.shown`; her glow at night counts as a light) and Worldwalking (an open
seam is a low evening light: `Shadows` asks `Seams`). `ShadeNodes.lent` tells both players when a blow used a shadow that a
friend's light threw.

Redshift, Heavyweight, Overgrowth and Entropy too: [new-powers.md](../new-powers.md), "Where the reactions between the five
live". What is dark because of another power (a grown tree, something held overhead) is a `Shadows.Patch`: add a new one in
`Shadows.patches`, and every move of Shade's can use it.

**With Duplication** nothing had to be added: its bodies are living things, so their shadows are doors already, and `Go`
only tells both players. **With Mirage** (what isn't there casts no shadow; lend one to a false one) it is
`mirage/MirageReactions`.

## Defaults waiting for the user

The list in [shade.md](../../shade.md), "Waiting for the user". Also chosen here: Turnabout costs nothing if it is laid down
while it still listens, with a warning two seconds before; covered lights are kept through a server restart.

## Not done

- **Its waking** is `ShadeWakes` ([new-powers.md](../new-powers.md), "How they wake").
- "The flare's last days" (every shadow black and sharp, and holding twice as long) from the design page: no place in the
  code says "the last days of the flare" for a power to ask yet.
- A team can't switch Lights Out off for its own base; the page leaves that question to the user.
