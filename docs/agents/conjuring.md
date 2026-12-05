# Coats on tools and conjured armour: notes for agents

Two gifts shared by the elemental powers (package `conjure`): a **coat** on the held tool (Frost, Flame, Charged and
Stone Edge, for Cryokinesis, Pyrokinesis, Electrokinesis and Geokinesis) and **conjured armour** (Rime Mail,
Bedrock Mail, for Cryokinesis and Geokinesis). Built 5 December 2026 from two feature tickets ("Cryo/Pyro and maybe
others can enhance tools by surrounding them in ice/fire, uses stamina"; "certain powers can conjure armor, e.g. Cryo
and Density"). What the player sees: [conjuring.md](../conjuring.md).

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md).

## Where things are

| Piece | Class | Notes |
| --- | --- | --- |
| Which power has which element | `conjure/Element` | `armors` says whether it also has armour; ids are `<prefix>_imbue` and `<prefix>_armor` |
| Shared timing and places | `conjure/ConjureGeometry` | `COAT` (the coat closes), `ARRIVE` (each plate lands, feet to head), `FLASH`, `REGROW`, `struck` (which piece a blow from a point hits), `hand`. The server, the art and the arms all read it |
| The coat | `conjure/Imbue` | kept in a map by UUID with its `ServerPlayer` and the very `ItemStack` it was laid on; never saved |
| The armour | `conjure/ConjuredArmor` | transient attribute modifiers per piece (`modifier(i)`), integrity per piece, regrowth |
| Actions on keys | `conjure/ConjureActions` | `SimpleAction`s; `skills/Loadout.available` lists them as gifts, `resolve` finds them before skills |
| Events | `conjure/ConjureEvents` | server tick, `LivingIncomingDamageEvent` (the coat's blow), `LivingDamageEvent.Post` (armour wear), `BreakSpeed`, `BlockDropsEvent`, tracking and logout |
| Sync | `conjure/ConjureSync`, `network/ConjurePayload`, `client/conjure/ClientConjure` | sent to the player and everyone tracking them on every change |
| Admin | `conjure/ConjureCommands` | `/heroesevolved conjure status|coat|armor|clear [targets]`; a line in `AdminEvents.diagnostics` |
| Effects | `client/effects/setpiece/ConjureArt` (pieces `CONJURE_COAT`, `CONJURE_STRIKE`, `CONJURE_FORM`, `CONJURE_BREAK`), `client/conjure/ConjurePalette` | one art class, one palette per element, taken from the powers' own arts |
| The coat on the item | `client/conjure/ImbueCoatRenderer`, `mixin/ImbueCoatMixin` | `ItemInHandRenderer.renderItem` TAIL: first person and every body in third person go through it. Every coat on a flat item is pixel art (`client/conjure/CoatSprites`, below); a coat on a 3D or custom-rendered item is the older shell |
| Pixel coats | `client/conjure/CoatSprites` (made once per sprite, cached, uploaded as a `DynamicTexture`), `ImbueCoatRenderer.pixelCoat` and `extrude` | the held item's own sprite turned into its element and extruded over it: Frost first (5 December 2026, from the user's reference ice swords), then Flame (4 frames), Charged (6 frames) and Stone the same day. Each `Coat` carries its frames, a per-pixel glow added in a second pass in the coat's light colour (`RenderType.lightning`), whether it is fullbright (fire), Frost's travelling sheen, Stone's breathing jade and its own thickness |
| The armour on the body | `client/conjure/ConjuredArmorLayer`, `tools/generate-conjured-armor-textures.py` | its own models (vanilla armour boxes plus 3D details) on 128x64 textures, a plan ghost before each piece lands, three crack stages by wear (over 8%, 35%, 65%), each adding to the last, cut to each armour's own boxes (`conjured_crack_*`, `conjured_bedrock_crack_*`); Rime Mail's eyes, core and buckle, and Bedrock Mail's eye slit, gems and jade seams, glow in a second pass (`RenderType.eyes`, `conjured_rime_glow.png`, `conjured_bedrock_glow.png`) |
| Gestures | `client/ConjurePoses` (arms), `conjure/ConjureMotion` (bodies) | `CRYO_COAT`, `FIRE_COAT`, `ELECTRO_COAT`, `EARTH_COAT`, `CRYO_MAIL`, `EARTH_MAIL`; each element moves in its power's temper |
| Balance | `tools/balance.py`, `KIT` | rows with `role: "kit"`; per-blow, per-block and regrowth costs are constants in `Imbue` and `ConjuredArmor` |
| Tests | `src/gametest/.../conjure/ConjureGameTests` | `-PtestPackages=conjure` |
| Photographs | `uitest/ConjurePreview`, `tools/conjure-preview.init.gradle` | coats in third and first person, armour forming, cracked and broken, Rime and Bedrock Mail close from the front, back and side, Rime over real leggings, Frost Edge close on four tools and in first person, Flame, Charged and Stone Edge close on three tools each and in first person (57 shots; see [previews.md](previews.md)) |

## Design choices

- **Gifts, not skills or a sixth slot.** Adding an `AbilitySlot` or tree nodes would have moved every power's keys
  and trees. A third kind of loadout entry (base, skill, gift) keeps every existing binding and lets players put
  either on any key or the wheel. `PowersScreen` shows them as "Gift (always yours)".
- **Unlocks:** coat at tier 2 (Power Level 3), armour at tier 3 (Level 6), from the balance table's `unlock`.
- **A coat is only ever on the stack in hand** (identity, `coat.stack == player.getMainHandItem()`), not a data
  component: nothing can be left on an item by a crash, a logout, a dupe or a chest. Swapping to an identical item ends
  it on the next tick.
- **Armour only on bare slots,** so it never stacks with real armour or hides a suit. Real armour put on over a piece
  takes the piece off. Pieces are attribute modifiers, not items, so nothing can be dropped, stored or traded.
- **The server keeps the drawing's schedule** (the Matter Assembly bar): each plate's protection goes on at the tick
  `ConjureGeometry.arrive(i)` the drawing shows it landing, and the coat closes at `COAT` as the palm reaches the tip.
- **One armour per power.** Geokinesis's Mountain Armor signature used to draw its own floating slabs (they ignored
  the limbs and read as a shell of cubes); it is now Bedrock Mail roused (`ConjuredArmor.rouse`, synced as `roused`):
  it calls the mail up without upkeep (`start(player, element, false)`) or wakes the mail worn, its glow pass blazes,
  and its blast ends the mail. The mountain's own numbers stay in `phasing/MountainArmor`. A new armour-like move
  should be a state of the power's one armour, not a second drawing.
- **Weaknesses are the elements':** fire and a Flame Edge on ice, explosions on stone; a Stone Edge wears anyone's
  conjured armour 1.5x. A same-element coat mends your own armour's most worn piece a point a blow.

## Reusable patterns (each cost a failed test or a redo)

- **`damageSources().generic()` bypasses armour** (it is in `#bypasses_armor`), so a test of armour must hit with
  `mobAttack(foe)`. `ConjuredArmor.struck` skips anything that bypasses armour on purpose.
- **Fake players don't tick their equipment,** so a real armour item set on one in a test never adds its attribute
  modifiers. Check a conjured piece through its own modifier (`ConjuredArmor.modifier(i)`), not by summing armour.
- **pose-audit only sees arms drawn in `case` labels** of a posing class listed in its `POSERS`. A pose drawn under an
  `if` reads as "no third-person pose"; switch on the gesture and hand off to a method per family (`ConjurePoses`).
- **First-person gestures hide the held item** (`FirstPersonArmEvents` cancels the hand pass). A gesture made with a
  tool keeps it where vanilla holds it: `ConjurePoses.firstTool` applies vanilla's arm transform
  (translate(side * .56, -.52, -.72)) plus a small lift, and `FirstPersonArmEvents` draws it with the first-person
  context through `ItemInHandRenderer.renderItem` (so the coat still draws on it), with no arm, as vanilla draws none.
  `HandMotion.frame` leaves vanilla's equip height alone for these gestures, so vanilla takes the tool back without a
  dip. **Don't hold the tool in the drawn arm in first person:** gripped as in third person, the tool lies in the plane
  of the forearm, so with the forearm reaching into the view it is seen edge-on or hangs out of sight below the arm
  (two rounds of photographs). `ConjurePoses.holdsTool` says which gestures do this; `ConjureArt.view` places the
  coat's pieces and flash at the palm in the hands' 70-degree view space, corrected for the player's field of view.
- **Armour reads as armour through plates, contrast and silhouette, not noise** (Rime Mail's redesign, 5 December
  2026, from the user's reference pictures of armour mods). The first Rime Mail was one noisy ice texture on vanilla
  boxes with a few small details and read as an ice-coloured skin. What every reference shared, and what the redesign
  copies: separate plates with a lit top edge and a shadowed lower edge, a dark under-layer (mail) showing between
  them, a silhouette that breaks the body's outline (horns swept back, layered pauldrons with crystals, shards on the
  back for the third-person view from behind), a hidden face with glowing eyes, and one emblem (the core). Paint it box
  by box: `RIME_BOXES` and `BEDROCK_BOXES` in the generator repeat each box of `ConjuredArmorLayer.rime` and `bedrock`,
  so every face gets the shading of its direction (tops brightest, undersides darkest). Bedrock Mail was redone the same
  way the same day: warm cut stone over deepslate tiles, a crested helm, boulders on the pauldrons, massive boots. The 64x32 layout has no room for that; a 128x64 texture keeps
  vanilla's layout in its corner, and every model that shares an overlay (the cracks) must declare the same size.
- **Boots and leggings need their own copies of the leg and body boxes.** Vanilla's two layers paint the leg once per
  layer; one shared texture painted to the hip makes boots worn alone (over real leggings) cover the thigh. Rime Mail's
  boots sample a leg painted only from the cuff down (texture 0,32) and the leggings a body painted only at the belt
  (16,32); the crack overlay is cleared where those are bare, or cracks hang in the air.
- **A coat that changes the item's look is drawn from the item's own pixels, not round it** (Frost Edge's redesign,
  5 December 2026). The first Frost Edge was a tinted shell a hair larger than the item with thin spikes off its edge:
  in the photographs it read as a grey sword with sparkles. The user's reference ice swords all turn the blade itself to
  ice. `CoatSprites` reads the sprite (`SpriteContents.getOriginalImage()`, public in NeoForge; the first frame only),
  works out the handle by the stick's own colours (vanilla's and most modded tools' handles are painted in them; a
  stick-coloured pixel between the blade and empty space is the blade's outline, and an item all of wood falls back to
  "the half towards the tip"), and paints ice that keeps the item's shading (its luminance picks the tone), with a lit
  rim, streaks along the blade's direction and pixel crystals off the edge. `ImbueCoatRenderer.extrude` draws each coat
  pixel as a small block, thicker than the item, so it covers the metal. The flat item is found from its model: a
  south-facing quad that covers the whole item square (`flatSprite`). The model's display transform comes from
  `ClientHooks.handleCameraTransforms`, then `translate(-.5, -.5, -.5)`, as `ItemRenderer.render` does.
- **Pixel art up close: no diagonal runs of single pixels.** An icicle stepped diagonally past the tip and diagonal
  crystals at the guard met only at their corners; in first person, where an item's pixel is a large block, they read
  as loose cubes floating off the blade. Crystals grow straight out along an axis. Nothing leaves the blade's outline
  by more than two pixels either: the first Flame Edge's long tongues and the Charged Edge's long arcs read as sticks,
  and embers drawn apart from the blade as loose cubes.
- **A coat's colours must not be another element's.** The first Charged Edge had a pale-blue rim and read as ice in
  first person; it is dark steel with an electric-blue edge and a white bolt. The first Flame Edge's palest tones went
  beige under the item's shading (items in hand are lit by their normals, even fullbright, and `entityTranslucentEmissive`
  shades the same way): fire keeps its brightest tone yellow and takes its light from the glow pass.
- **A glow drawn on both faces is wound both ways.** `RenderType.lightning` culls; the coat's back glow quad, wound like
  its front, was culled from behind, so from that side (often what third person shows) the bolt, the seam and the fire
  had no light and read grey. `ImbueCoatRenderer.glowQuad(..., back)` reverses it.
- **The handle is the largest run of stick colours joined side to side** (`CoatSprites.largestRun`). A wooden sword's
  ridge is stick-coloured but touches only at its corners; counted as handle, it left a bare stripe of wood down a
  Charged Edge.
- **Glowing seams in few, thin lines.** Bedrock Mail's first jade seams ran down every gauntlet side and tasset as
  well and read as green paint; a few (chest, back, helm, pauldron tops, gauntlet and boot fronts) read as power in the
  stone. And white crack lips, right on ice, read as a black-and-white checker on stone: Bedrock's cracks are warm dark
  lines with dim stone lips (`STONE_CRACK` in the generator).
- **Never write to two render types of an immediate buffer source in turn.** Asking `MultiBufferSource` for a second
  render type ends the first one's batch; the next vertex written to the first throws "Not building!" and crashes the
  game. Write all of one (the ice), then ask for the other (the glow) and write all of that.
- **Digging faster must be answered on both sides.** `PlayerEvent.BreakSpeed` runs on the client too; if only the
  server is faster, the block snaps back. `ClientConjure` answers for the local player from the synced coat.
- **A melee blow is `PLAYER_ATTACK` with the attacker as the direct entity.** Anything else (a power's own damage,
  thorns, an arrow) must not count as a coated blow. The Charged Edge's arcs are `shock` damage, and `Imbue`'s own
  `dealing` counter keeps them from counting as blows again.
